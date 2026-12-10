import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.List;

/**
 * Builds Traincraft vehicle models from solids (boxes, extruded profiles, cylinders, beams) and paints
 * a matching texture atlas: every face gets its own texture area, so there are no shared UVs and no
 * coplanar overlaps. Coordinates are model pixels (1/16 block), y up, +x is the front of the vehicle.
 */
final class Kit {
    /** Paints one sheet. Drawing coordinates are sheet-local model units: a to the right, b up. */
    interface Painter { void paint(G g); }

    enum Dir { PX, NX, PY, NY, PZ, NZ }

    /** Chooses a painter for each side of a solid; null leaves that side out. */
    interface Skin { Painter side(Dir d); }

    static Skin all(Painter p) { return d -> p; }

    static final class Part {
        final String name, group;
        final boolean emissive;
        final double[] pivot;
        /** Raw JSON for a pantograph member (see VehicleModel.Pantograph), or null. */
        String pantograph;
        /** Raw JSON for steam motion (see VehicleModel.Crank), or null. */
        String crank;
        /** Raw JSON array of cargo stages (see VehicleModel.CargoStage), or null. */
        String cargo;
        final List<Face> faces = new ArrayList<>();
        Part(String name, String group, boolean emissive, double[] pivot) { this.name = name; this.group = group; this.emissive = emissive; this.pivot = pivot; }
    }

    static final class Face {
        double[][] p, st, n;
        Sheet sheet;
    }

    static final class Sheet {
        double w, h;
        Painter painter;
        String key;
        double[] u, v, normal;
        double minU, maxV;
        int px, py, pw, ph;
        boolean ao = true;
        double noise = 0.035;
        Sheet same;
        int index;

        /** Projects a world point onto this sheet (planar sheets only). */
        double[] local(double x, double y, double z) {
            double du = x * u[0] + y * u[1] + z * u[2];
            double dv = x * v[0] + y * v[1] + z * v[2];
            return new double[] {du - minU, maxV - dv};
        }
    }

    final double density;
    final List<Part> parts = new ArrayList<>();
    final List<Sheet> sheets = new ArrayList<>();
    Part cur;
    int atlasW, atlasH;
    BufferedImage atlas;

    Kit(double density) {
        this.density = density;
        part("body");
    }

    Part part(String name) { return part(name, "body", false, 0, 0, 0); }

    Part part(String name, String group, boolean emissive, double px, double py, double pz) {
        for (Part p : parts) if (p.name.equals(name)) { cur = p; return p; }
        cur = new Part(name, group, emissive, new double[] {px, py, pz});
        parts.add(cur);
        return cur;
    }

    // ---------------------------------------------------------------- vector helpers
    static double[] sub(double[] a, double[] b) { return new double[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    static double[] add(double[] a, double[] b) { return new double[] {a[0] + b[0], a[1] + b[1], a[2] + b[2]}; }
    static double[] mul(double[] a, double s) { return new double[] {a[0] * s, a[1] * s, a[2] * s}; }
    static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    static double[] cross(double[] a, double[] b) { return new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    static double[] norm(double[] a) { double l = Math.sqrt(dot(a, a)); return l < 1e-12 ? a : mul(a, 1 / l); }
    static double[] v(double x, double y, double z) { return new double[] {x, y, z}; }

    // ---------------------------------------------------------------- faces
    /** A flat polygon with its own sheet, wound to face {@code outward}. */
    Sheet planar(double[][] pts, double[] outward, Painter painter, String key) {
        double[] n = norm(cross(sub(pts[1], pts[0]), sub(pts[2], pts[0])));
        if (dot(n, outward) < 0) {
            double[][] r = new double[pts.length][];
            for (int i = 0; i < pts.length; i++) r[i] = pts[pts.length - 1 - i];
            pts = r;
            n = mul(n, -1);
        }
        double[] u, vv;
        if (Math.abs(n[1]) > 0.9) {
            u = norm(sub(v(1, 0, 0), mul(n, n[0])));
            vv = norm(cross(n, u));
            if (n[1] < 0) vv = mul(vv, -1);
            // top: down in the image is +z; bottom: down is -z
            if (n[1] > 0 && vv[2] < 0) vv = mul(vv, -1);
            if (n[1] < 0 && vv[2] > 0) vv = mul(vv, -1);
        } else {
            double[] down = norm(sub(v(0, -1, 0), mul(n, -n[1])));
            vv = down;
            u = norm(cross(n, down));
        }
        Sheet s = new Sheet();
        s.u = u;
        s.v = vv;
        s.normal = n;
        double minU = 1e18, maxU = -1e18, minV = 1e18, maxV = -1e18;
        for (double[] p : pts) {
            minU = Math.min(minU, dot(p, u)); maxU = Math.max(maxU, dot(p, u));
            minV = Math.min(minV, dot(p, vv)); maxV = Math.max(maxV, dot(p, vv));
        }
        s.minU = minU;
        s.maxV = maxV;
        s.w = maxU - minU;
        s.h = maxV - minV;
        s.painter = painter;
        s.key = key;
        Face f = new Face();
        f.p = pts;
        f.st = new double[pts.length][];
        f.n = new double[pts.length][];
        for (int i = 0; i < pts.length; i++) {
            f.st[i] = s.local(pts[i][0], pts[i][1], pts[i][2]);
            f.n[i] = n;
        }
        f.sheet = s;
        addSheet(s);
        cur.faces.add(f);
        return s;
    }

    void addSheet(Sheet s) {
        s.index = sheets.size();
        sheets.add(s);
    }

    static Dir dirOf(double[] n) {
        double ax = Math.abs(n[0]), ay = Math.abs(n[1]), az = Math.abs(n[2]);
        if (ax >= ay && ax >= az) return n[0] > 0 ? Dir.PX : Dir.NX;
        if (ay >= az) return n[1] > 0 ? Dir.PY : Dir.NY;
        return n[2] > 0 ? Dir.PZ : Dir.NZ;
    }

    // ---------------------------------------------------------------- solids
    void box(double x0, double y0, double z0, double x1, double y1, double z1, Skin skin) { box(x0, y0, z0, x1, y1, z1, skin, null); }

    void box(double x0, double y0, double z0, double x1, double y1, double z1, Skin skin, String key) {
        double ax = Math.min(x0, x1), bx = Math.max(x0, x1), ay = Math.min(y0, y1), by = Math.max(y0, y1), az = Math.min(z0, z1), bz = Math.max(z0, z1);
        face(skin, Dir.PX, key, v(bx, ay, az), v(bx, by, az), v(bx, by, bz), v(bx, ay, bz));
        face(skin, Dir.NX, key, v(ax, ay, az), v(ax, ay, bz), v(ax, by, bz), v(ax, by, az));
        face(skin, Dir.PY, key, v(ax, by, az), v(ax, by, bz), v(bx, by, bz), v(bx, by, az));
        face(skin, Dir.NY, key, v(ax, ay, az), v(bx, ay, az), v(bx, ay, bz), v(ax, ay, bz));
        face(skin, Dir.PZ, key, v(ax, ay, bz), v(bx, ay, bz), v(bx, by, bz), v(ax, by, bz));
        face(skin, Dir.NZ, key, v(ax, ay, az), v(ax, by, az), v(bx, by, az), v(bx, ay, az));
    }

    private void face(Skin skin, Dir d, String key, double[]... pts) {
        Painter p = skin.side(d);
        if (p == null) return;
        double[] out = switch (d) { case PX -> v(1, 0, 0); case NX -> v(-1, 0, 0); case PY -> v(0, 1, 0); case NY -> v(0, -1, 0); case PZ -> v(0, 0, 1); case NZ -> v(0, 0, -1); };
        planar(pts, out, p, key == null ? null : key + d);
    }

    /**
     * Extrudes a convex profile along an axis. axis 0: profile (z,y) from x0..x1; axis 1: profile
     * (x,z) from y0..y1; axis 2: profile (x,y) from z0..z1.
     */
    void prism(int axis, double from, double to, double[][] profile, Skin skin) {
        double[] c = new double[2];
        for (double[] q : profile) { c[0] += q[0] / profile.length; c[1] += q[1] / profile.length; }
        double[][] a = new double[profile.length][], b = new double[profile.length][];
        for (int i = 0; i < profile.length; i++) { a[i] = lift(axis, profile[i], from); b[i] = lift(axis, profile[i], to); }
        double[] axisV = axis == 0 ? v(1, 0, 0) : axis == 1 ? v(0, 1, 0) : v(0, 0, 1);
        Painter pa = skin.side(dirOf(mul(axisV, -1))), pb = skin.side(dirOf(axisV));
        if (pa != null) planar(a, mul(axisV, -1), pa, null);
        if (pb != null) planar(b, axisV, pb, null);
        double[] cc = lift(axis, c, 0);
        for (int i = 0; i < profile.length; i++) {
            int j = (i + 1) % profile.length;
            double[] mid = mul(add(a[i], a[j]), 0.5);
            double[] out = sub(mid, cc);
            out[axis] = 0;
            Painter p = skin.side(dirOf(out));
            if (p == null) continue;
            planar(new double[][] {a[i], a[j], b[j], b[i]}, out, p, null);
        }
    }

    /**
     * A hollow prism: the outer skin plus an inner skin {@code thickness} inside, facing inwards, so
     * the inside of a cab can be seen through window holes. {@code inner} paints the inner faces.
     */
    void shell(int axis, double from, double to, double[][] profile, double thickness, Skin outer, Skin inner) {
        prism(axis, from, to, profile, outer);
        double[][] in = offsetConvex(profile, thickness);
        double lo = Math.min(from, to) + thickness, hi = Math.max(from, to) - thickness;
        double[] axisV = axis == 0 ? v(1, 0, 0) : axis == 1 ? v(0, 1, 0) : v(0, 0, 1);
        double[][] a = new double[in.length][], b = new double[in.length][];
        for (int i = 0; i < in.length; i++) { a[i] = lift(axis, in[i], lo); b[i] = lift(axis, in[i], hi); }
        double[] c = new double[2];
        for (double[] q : in) { c[0] += q[0] / in.length; c[1] += q[1] / in.length; }
        double[] cc = lift(axis, c, 0);
        // inner caps face into the cab
        Painter pa = inner.side(dirOf(axisV)), pb = inner.side(dirOf(mul(axisV, -1)));
        if (pa != null) planar(a, axisV, pa, null);
        if (pb != null) planar(b, mul(axisV, -1), pb, null);
        for (int i = 0; i < in.length; i++) {
            int j = (i + 1) % in.length;
            double[] mid = mul(add(a[i], a[j]), 0.5);
            double[] into = sub(cc, mid);
            into[axis] = 0;
            Painter p = inner.side(dirOf(into));
            if (p == null) continue;
            planar(new double[][] {a[i], a[j], b[j], b[i]}, into, p, null);
        }
    }

    /** Moves every edge of a convex polygon inwards by t. */
    static double[][] offsetConvex(double[][] poly, double t) {
        int n = poly.length;
        double area = 0;
        for (int i = 0; i < n; i++) { double[] p = poly[i], q = poly[(i + 1) % n]; area += p[0] * q[1] - q[0] * p[1]; }
        double sign = area > 0 ? 1 : -1;
        double[][] lines = new double[n][];
        for (int i = 0; i < n; i++) {
            double[] p = poly[i], q = poly[(i + 1) % n];
            double[] d = norm2(q[0] - p[0], q[1] - p[1]);
            double nx = -d[1] * sign, ny = d[0] * sign; // inward normal
            lines[i] = new double[] {p[0] + nx * t, p[1] + ny * t, d[0], d[1]};
        }
        double[][] out = new double[n][];
        for (int i = 0; i < n; i++) {
            double[] l1 = lines[(i + n - 1) % n], l2 = lines[i];
            double den = l1[2] * l2[3] - l1[3] * l2[2];
            if (Math.abs(den) < 1e-9) { out[i] = new double[] {l2[0], l2[1]}; continue; }
            double s = ((l2[0] - l1[0]) * l2[3] - (l2[1] - l1[1]) * l2[2]) / den;
            out[i] = new double[] {l1[0] + l1[2] * s, l1[1] + l1[3] * s};
        }
        return out;
    }

    static double[] lift(int axis, double[] q, double t) {
        return switch (axis) { case 0 -> v(t, q[1], q[0]); case 1 -> v(q[0], t, q[1]); default -> v(q[0], q[1], t); };
    }

    /** A rounded-corner profile (for roofs, hoods, tanks). Corners: list of x,y,radius going CCW. */
    static double[][] rounded(double[][] corners, int seg) {
        List<double[]> out = new ArrayList<>();
        int n = corners.length;
        for (int i = 0; i < n; i++) {
            double[] p = corners[i], prev = corners[(i + n - 1) % n], next = corners[(i + 1) % n];
            double r = p.length > 2 ? p[2] : 0;
            if (r <= 0) { out.add(new double[] {p[0], p[1]}); continue; }
            double[] d1 = norm2(p[0] - prev[0], p[1] - prev[1]), d2 = norm2(next[0] - p[0], next[1] - p[1]);
            double[] s = {p[0] - d1[0] * r, p[1] - d1[1] * r}, e = {p[0] + d2[0] * r, p[1] + d2[1] * r};
            for (int k = 0; k <= seg; k++) {
                double t = k / (double) seg;
                // quadratic bezier through the corner
                double x = (1 - t) * (1 - t) * s[0] + 2 * (1 - t) * t * p[0] + t * t * e[0];
                double y = (1 - t) * (1 - t) * s[1] + 2 * (1 - t) * t * p[1] + t * t * e[1];
                out.add(new double[] {x, y});
            }
        }
        return out.toArray(new double[0][]);
    }

    static double[] norm2(double x, double y) { double l = Math.hypot(x, y); return new double[] {x / l, y / l}; }

    /**
     * A cylinder along an axis (0 x, 1 y, 2 z) centred on (c1,c2) in the other two axes (in xyz order),
     * from..to along the axis. The band is one sheet (a along the axis, b around), smooth-shaded.
     */
    void cylinder(int axis, double c1, double c2, double r, double from, double to, int seg, Painter cap, Painter band) {
        cylinder(axis, c1, c2, r, r, from, to, seg, cap, cap, band, null);
    }

    void cylinder(int axis, double c1, double c2, double r0, double r1, double from, double to, int seg, Painter capFrom, Painter capTo, Painter band, String key) {
        double[][] a = new double[seg][], b = new double[seg][], na = new double[seg][];
        for (int i = 0; i < seg; i++) {
            double t = 2 * Math.PI * i / seg + Math.PI / seg;
            double cs = Math.cos(t), sn = Math.sin(t);
            a[i] = ring(axis, c1 + cs * r0, c2 + sn * r0, from);
            b[i] = ring(axis, c1 + cs * r1, c2 + sn * r1, to);
            na[i] = ring(axis, cs, sn, 0);
        }
        double[] ax = axis == 0 ? v(1, 0, 0) : axis == 1 ? v(0, 1, 0) : v(0, 0, 1);
        // the caps face away from each other whichever way the cylinder runs
        double dir = to < from ? -1 : 1;
        if (capFrom != null && r0 > 0) planar(a, mul(ax, -dir), capFrom, key == null ? null : key + "capA");
        if (capTo != null && r1 > 0) planar(b, mul(ax, dir), capTo, key == null ? null : key + "capB");
        if (band == null) return;
        Sheet s = new Sheet();
        s.w = Math.abs(to - from);
        s.h = Math.PI * (r0 + r1);
        s.painter = band;
        s.key = key == null ? null : key + "band";
        s.normal = null;
        addSheet(s);
        double step = s.h / seg;
        for (int i = 0; i < seg; i++) {
            int j = (i + 1) % seg;
            Face f = new Face();
            double[] out = na[i];
            double[][] pts = {a[i], a[j], b[j], b[i]};
            double[][] st = {{0, i * step}, {0, (i + 1) * step}, {s.w, (i + 1) * step}, {s.w, i * step}};
            double[][] ns = {na[i], na[j], na[j], na[i]};
            double[] gn = cross(sub(pts[1], pts[0]), sub(pts[2], pts[0]));
            if (dot(gn, out) < 0) {
                pts = new double[][] {pts[3], pts[2], pts[1], pts[0]};
                st = new double[][] {st[3], st[2], st[1], st[0]};
                ns = new double[][] {ns[3], ns[2], ns[1], ns[0]};
            }
            if (to < from) {
                for (double[] q : st) q[0] = s.w - q[0];
            }
            f.p = pts;
            f.st = st;
            f.n = ns;
            f.sheet = s;
            cur.faces.add(f);
        }
    }

    static double[] ring(int axis, double p, double q, double t) {
        return switch (axis) { case 0 -> v(t, p, q); case 1 -> v(p, t, q); default -> v(p, q, t); };
    }

    /**
     * Lines a window cut through a double-skinned wall: four strips round the opening, from the outer surface
     * {@code depth} inwards, each facing into the opening, so the gap between the skins cannot be seen through.
     * {@code c} is the opening's centre on the outer surface, {@code u} and {@code v} unit vectors along its sides
     * with half lengths {@code hu} and {@code hv}, {@code in} the unit vector into the wall.
     */
    void reveal(double[] c, double[] u, double[] v, double hu, double hv, double[] in, double depth, Painter painter) {
        double[] d = mul(in, depth);
        for (int s : new int[] {1, -1}) {
            double[] eu = add(c, mul(u, s * hu)), ev = add(c, mul(v, s * hv));
            double[] a = add(eu, mul(v, hv)), b = add(eu, mul(v, -hv));
            planar(new double[][] {a, b, add(b, d), add(a, d)}, mul(u, -s), painter, null);
            double[] p = add(ev, mul(u, hu)), q = add(ev, mul(u, -hu));
            planar(new double[][] {p, q, add(q, d), add(p, d)}, mul(v, -s), painter, null);
        }
    }

    /** The frame width {@code G.windowHole} leaves round the glass of a window w by h. */
    double windowFrame(double w, double h) { return Math.max(1.5 / density, Math.min(w, h) * 0.07); }

    /** {@link #reveal} for the glass of an axis-aligned {@code G.windowHole}: the wall lies across {@code axis} at {@code outer}, {@code in} = ±1 into it; the rectangle spans a0..a1 and b0..b1 on the two other axes in order (x, y, z without the wall's). */
    void windowReveal(int axis, double outer, int in, double a0, double a1, double b0, double b1, double depth, boolean framed, Painter painter) {
        double t = framed ? windowFrame(Math.abs(a1 - a0), Math.abs(b1 - b0)) : 0;
        int ia = axis == 0 ? 1 : 0, ib = axis == 2 ? 1 : 2;
        double[] c = new double[3], u = new double[3], v = new double[3], n = new double[3];
        c[axis] = outer;
        c[ia] = (a0 + a1) / 2;
        c[ib] = (b0 + b1) / 2;
        u[ia] = 1;
        v[ib] = 1;
        n[axis] = in;
        reveal(c, u, v, Math.abs(a1 - a0) / 2 - t, Math.abs(b1 - b0) / 2 - t, n, depth, painter);
    }

    /** A square-section bar between two points. */
    void beam(double[] p0, double[] p1, double size, Painter painter, String key) {
        double[] d = norm(sub(p1, p0));
        double[] ref = Math.abs(d[1]) < 0.9 ? v(0, 1, 0) : v(1, 0, 0);
        double[] s1 = mul(norm(cross(d, ref)), size / 2), s2 = mul(norm(cross(d, s1)), size / 2);
        double[][] c0 = {add(add(p0, s1), s2), add(sub(p0, s1), s2), sub(sub(p0, s1), s2), sub(add(p0, s1), s2)};
        double[][] c1 = {add(add(p1, s1), s2), add(sub(p1, s1), s2), sub(sub(p1, s1), s2), sub(add(p1, s1), s2)};
        double[] mid = mul(add(p0, p1), 0.5);
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            double[][] q = {c0[i], c0[j], c1[j], c1[i]};
            double[] out = sub(mul(add(add(q[0], q[1]), add(q[2], q[3])), 0.25), mid);
            planar(q, out, painter, key == null ? null : key + i);
        }
        planar(c0, mul(d, -1), painter, key == null ? null : key + "a");
        planar(c1, d, painter, key == null ? null : key + "b");
    }

    /**
     * Reports faces that share a plane, face the same way and overlap (z-fighting), and faces whose
     * plane cuts through a wheel's swept disc. Prints one line per problem; returns the count.
     */
    int checkOverlaps() {
        record F(Part part, Face f, int axis, double off, double sign, double[] min, double[] max) {}
        List<F> list = new ArrayList<>();
        for (Part p : parts) {
            if (p.pantograph != null) continue; // moving members, modelled lying flat on top of each other
            if (p.cargo != null) continue; // load stages, drawn one at a time
            for (Face f : p.faces) {
                double[] n = norm(cross(sub(f.p[1], f.p[0]), sub(f.p[2], f.p[0])));
                int axis = -1;
                for (int i = 0; i < 3; i++) if (Math.abs(n[i]) > 0.9999) axis = i;
                if (axis < 0) continue;
                double[] mn = {1e9, 1e9, 1e9}, mx = {-1e9, -1e9, -1e9};
                for (double[] q : f.p) for (int i = 0; i < 3; i++) { mn[i] = Math.min(mn[i], q[i]); mx[i] = Math.max(mx[i], q[i]); }
                list.add(new F(p, f, axis, f.p[0][axis], Math.signum(n[axis]), mn, mx));
            }
        }
        int count = 0;
        for (int i = 0; i < list.size(); i++) {
            for (int j = i + 1; j < list.size(); j++) {
                F a = list.get(i), b = list.get(j);
                if (a.axis != b.axis || a.sign != b.sign || Math.abs(a.off - b.off) > 1e-4) continue;
                double area = 1;
                for (int k = 0; k < 3; k++) {
                    if (k == a.axis) continue;
                    double o = Math.min(a.max[k], b.max[k]) - Math.max(a.min[k], b.min[k]);
                    area *= Math.max(0, o);
                }
                if (area > 1e-4) {
                    count++;
                    System.out.printf(Locale.ROOT, "  overlap: %s/%s and %s/%s on %s=%.2f (%.2f sq px)%n", a.part.name, a.f.sheet.key, b.part.name, b.f.sheet.key, "xyz".charAt(a.axis), a.off, area);
                }
            }
        }
        return count;
    }

    // ---------------------------------------------------------------- atlas
    void bake(int maxWidth) {
        Map<String, Sheet> shared = new HashMap<>();
        List<Sheet> own = new ArrayList<>();
        for (Sheet s : sheets) {
            s.pw = (int) Math.ceil(s.w * density - 1e-6) + 2;
            s.ph = (int) Math.ceil(s.h * density - 1e-6) + 2;
            s.pw = Math.max(s.pw, 3);
            s.ph = Math.max(s.ph, 3);
            if (s.key != null) {
                String k = s.key + "@" + s.pw + "x" + s.ph;
                Sheet o = shared.get(k);
                if (o != null) { s.same = o; continue; }
                shared.put(k, s);
            }
            own.add(s);
        }
        own.sort((a, b) -> b.ph != a.ph ? b.ph - a.ph : b.pw - a.pw);
        int width = 256;
        while (true) {
            int x = 0, y = 0, row = 0;
            for (Sheet s : own) {
                if (s.pw > width) { x = Integer.MAX_VALUE; break; }
                if (x + s.pw > width) { x = 0; y += row; row = 0; }
                s.px = x;
                s.py = y;
                x += s.pw;
                row = Math.max(row, s.ph);
            }
            int height = y + row;
            if (x != Integer.MAX_VALUE && (height <= width || width >= maxWidth)) {
                atlasW = width;
                atlasH = Integer.highestOneBit(Math.max(height - 1, 1)) * 2;
                if (atlasH < height) atlasH *= 2;
                break;
            }
            width *= 2;
        }
        for (Sheet s : sheets) if (s.same != null) { s.px = s.same.px; s.py = s.same.py; }
        atlas = new BufferedImage(atlasW, atlasH, BufferedImage.TYPE_INT_ARGB);
        for (Sheet s : own) paint(s);
    }

    private void paint(Sheet s) {
        Graphics2D g2 = atlas.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        int ix = s.px + 1, iy = s.py + 1, iw = s.pw - 2, ih = s.ph - 2;
        g2.setClip(ix, iy, iw, ih);
        g2.translate(ix, iy + s.h * density);
        g2.scale(density, -density);
        G g = new G(g2, s, this);
        s.painter.paint(g);
        g2.dispose();
        // grain and edge shading
        Random rnd = new Random(s.index * 7919L + 13);
        for (int y = 0; y < ih; y++) {
            for (int x = 0; x < iw; x++) {
                int argb = atlas.getRGB(ix + x, iy + y);
                if ((argb >>> 24) == 0) continue;
                double f = 1 + (rnd.nextDouble() * 2 - 1) * s.noise;
                if (s.ao) {
                    int e = Math.min(Math.min(x, iw - 1 - x), Math.min(y, ih - 1 - y));
                    if (iw > 3 && ih > 3) f *= e == 0 ? 0.84 : e == 1 ? 0.93 : 1;
                }
                atlas.setRGB(ix + x, iy + y, scale(argb, f));
            }
        }
        // bleed the border one texel outwards
        for (int x = -1; x <= iw; x++) {
            int cx = Math.max(0, Math.min(iw - 1, x));
            atlas.setRGB(ix + x, iy - 1, atlas.getRGB(ix + cx, iy));
            atlas.setRGB(ix + x, iy + ih, atlas.getRGB(ix + cx, iy + ih - 1));
        }
        for (int y = 0; y < ih; y++) {
            atlas.setRGB(ix - 1, iy + y, atlas.getRGB(ix, iy + y));
            atlas.setRGB(ix + iw, iy + y, atlas.getRGB(ix + iw - 1, iy + y));
        }
    }

    static int scale(int argb, double f) {
        int a = argb >>> 24;
        int r = (int) Math.max(0, Math.min(255, ((argb >> 16) & 255) * f));
        int gg = (int) Math.max(0, Math.min(255, ((argb >> 8) & 255) * f));
        int b = (int) Math.max(0, Math.min(255, (argb & 255) * f));
        return (a << 24) | (r << 16) | (gg << 8) | b;
    }

    // ---------------------------------------------------------------- output
    void write(Path modelJson, Path texturePng) throws Exception {
        StringBuilder sb = new StringBuilder("{\"parts\":[");
        boolean firstPart = true;
        for (Part p : parts) {
            if (p.faces.isEmpty()) continue;
            if (!firstPart) sb.append(',');
            firstPart = false;
            sb.append("{\"name\":\"").append(p.name).append("\",\"group\":\"").append(p.group).append("\",\"emissive\":").append(p.emissive)
                    .append(",\"rotationOrder\":\"ZYX\",\"pivot\":[").append(Json.num(p.pivot[0])).append(',').append(Json.num(p.pivot[1])).append(',').append(Json.num(p.pivot[2]))
                    .append(']').append(p.pantograph == null ? "" : ",\"pantograph\":" + p.pantograph)
                    .append(p.crank == null ? "" : ",\"crank\":" + p.crank)
                    .append(p.cargo == null ? "" : ",\"cargo\":" + p.cargo)
                    .append(",\"rotation\":[0.0,0.0,0.0],\"faces\":[");
            for (int fi = 0; fi < p.faces.size(); fi++) {
                Face f = p.faces.get(fi);
                if (fi > 0) sb.append(',');
                sb.append('[');
                Sheet s = f.sheet;
                for (int k = 0; k < f.p.length; k++) {
                    if (k > 0) sb.append(',');
                    double u = (s.px + 1 + f.st[k][0] * density) / atlasW;
                    double vv = (s.py + 1 + (s.h - f.st[k][1]) * density) / atlasH;
                    double[] n = f.n[k];
                    sb.append('[').append(Json.num(f.p[k][0] - p.pivot[0])).append(',').append(Json.num(f.p[k][1] - p.pivot[1])).append(',').append(Json.num(f.p[k][2] - p.pivot[2]))
                            .append(',').append(Json.num(u)).append(',').append(Json.num(vv))
                            .append(',').append(Json.num(n[0])).append(',').append(Json.num(n[1])).append(',').append(Json.num(n[2])).append(']');
                }
                sb.append(']');
            }
            sb.append("]}");
        }
        sb.append("]}");
        Files.writeString(modelJson, sb.toString());
        ImageIO.write(atlas, "png", texturePng.toFile());
    }

    // ---------------------------------------------------------------- painting helpers
    static Color rgb(int c) { return new Color(c); }

    static Color shade(Color c, double f) {
        return new Color((int) Math.max(0, Math.min(255, c.getRed() * f)), (int) Math.max(0, Math.min(255, c.getGreen() * f)), (int) Math.max(0, Math.min(255, c.getBlue() * f)), c.getAlpha());
    }

    /** Drawing context for one sheet; coordinates are model units, b up. */
    static final class G {
        final Graphics2D g;
        final Sheet s;
        final Kit kit;
        final double px;

        G(Graphics2D g, Sheet s, Kit kit) { this.g = g; this.s = s; this.kit = kit; this.px = 1 / kit.density; }

        double w() { return s.w; }
        double h() { return s.h; }
        Kit.Dir dir() { return s.normal == null ? null : dirOf(s.normal); }
        void flat() { s.noise = 0; s.ao = false; }
        void noise(double n) { s.noise = n; }
        void noAo() { s.ao = false; }

        /** Sheet-local rectangle covering two world points (planar sheets). */
        Rectangle2D w(double x0, double y0, double z0, double x1, double y1, double z1) {
            double[] a = s.local(x0, y0, z0), b = s.local(x1, y1, z1);
            return new Rectangle2D.Double(Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.abs(a[0] - b[0]), Math.abs(a[1] - b[1]));
        }

        /** Sheet-local position of a world point. */
        double[] at(double x, double y, double z) { return s.local(x, y, z); }

        void fill(Color c) { rect(new Rectangle2D.Double(-1, -1, s.w + 2, s.h + 2), c); }

        void rect(Rectangle2D r, Color c) { g.setColor(c); g.fill(r); }

        void rect(double a0, double b0, double a1, double b1, Color c) { rect(new Rectangle2D.Double(Math.min(a0, a1), Math.min(b0, b1), Math.abs(a1 - a0), Math.abs(b1 - b0)), c); }

        void line(double a0, double b0, double a1, double b1, Color c, double pixels) {
            g.setColor(c);
            g.setStroke(new BasicStroke((float) (pixels * px), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
            g.draw(new java.awt.geom.Line2D.Double(a0, b0, a1, b1));
        }

        void outline(Rectangle2D r, Color c, double pixels) {
            double t = pixels * px;
            rect(r.getMinX(), r.getMinY(), r.getMaxX(), r.getMinY() + t, c);
            rect(r.getMinX(), r.getMaxY() - t, r.getMaxX(), r.getMaxY(), c);
            rect(r.getMinX(), r.getMinY(), r.getMinX() + t, r.getMaxY(), c);
            rect(r.getMaxX() - t, r.getMinY(), r.getMaxX(), r.getMaxY(), c);
        }

        /** A recessed seam: dark line above-left, light line below-right. */
        void panel(Rectangle2D r, Color base) {
            Color dark = shade(base, 0.62), light = shade(base, 1.18);
            double t = px;
            rect(r.getMinX(), r.getMaxY() - t, r.getMaxX(), r.getMaxY(), dark);
            rect(r.getMinX(), r.getMinY(), r.getMinX() + t, r.getMaxY(), dark);
            rect(r.getMinX(), r.getMinY(), r.getMaxX(), r.getMinY() + t, light);
            rect(r.getMaxX() - t, r.getMinY(), r.getMaxX(), r.getMaxY(), light);
        }

        /** Horizontal louvre slats. */
        void louvres(Rectangle2D r, Color base, double pitch) {
            rect(r, shade(base, 0.55));
            for (double b = r.getMaxY() - pitch; b >= r.getMinY() - 1e-6; b -= pitch) {
                rect(r.getMinX(), b + pitch * 0.35, r.getMaxX(), b + pitch, shade(base, 0.95));
                rect(r.getMinX(), b + pitch - px, r.getMaxX(), b + pitch, shade(base, 1.2));
            }
            outline(r, shade(base, 0.45), 1);
        }

        /** A square mesh grille. */
        void grille(Rectangle2D r, Color base, double pitch) {
            rect(r, new Color(25, 25, 25));
            g.setColor(shade(base, 0.9));
            g.setStroke(new BasicStroke((float) px));
            for (double a = r.getMinX(); a <= r.getMaxX() + 1e-6; a += pitch) g.draw(new java.awt.geom.Line2D.Double(a, r.getMinY(), a, r.getMaxY()));
            for (double b = r.getMinY(); b <= r.getMaxY() + 1e-6; b += pitch) g.draw(new java.awt.geom.Line2D.Double(r.getMinX(), b, r.getMaxX(), b));
            outline(r, shade(base, 0.6), 1);
        }

        /** Glass with a rubber gasket and a soft reflection. */
        void window(Rectangle2D r, Color frame) {
            rect(r, frame);
            double t = Math.max(px * 1.5, Math.min(r.getWidth(), r.getHeight()) * 0.08);
            Rectangle2D gl = new Rectangle2D.Double(r.getMinX() + t, r.getMinY() + t, r.getWidth() - 2 * t, r.getHeight() - 2 * t);
            g.setPaint(new GradientPaint((float) gl.getMinX(), (float) gl.getMaxY(), new Color(58, 78, 96), (float) gl.getMinX(), (float) gl.getMinY(), new Color(24, 34, 46)));
            g.fill(gl);
            Shape old = g.getClip();
            g.clip(gl);
            g.setColor(new Color(255, 255, 255, 42));
            double w = gl.getWidth(), hh = gl.getHeight();
            java.awt.geom.Path2D.Double p = new java.awt.geom.Path2D.Double();
            p.moveTo(gl.getMinX() + w * 0.15, gl.getMaxY());
            p.lineTo(gl.getMinX() + w * 0.45, gl.getMaxY());
            p.lineTo(gl.getMinX() + w * 0.15, gl.getMinY());
            p.lineTo(gl.getMinX() - w * 0.15, gl.getMinY());
            p.closePath();
            g.fill(p);
            g.setColor(new Color(255, 255, 255, 25));
            g.fill(new Rectangle2D.Double(gl.getMinX() + w * 0.55, gl.getMinY(), w * 0.08, hh));
            g.setClip(old);
            outline(r, new Color(20, 20, 20), 1);
        }

        /** Makes an area fully transparent (a real opening). */
        void clear(Rectangle2D r) {
            Composite old = g.getComposite();
            g.setComposite(AlphaComposite.Clear);
            g.fill(r);
            g.setComposite(old);
        }

        /** An open window: rubber gasket and frame around a see-through hole. */
        void windowHole(Rectangle2D r, Color frame) {
            rect(r, frame);
            double t = Math.max(px * 1.5, Math.min(r.getWidth(), r.getHeight()) * 0.07);
            Rectangle2D gl = new Rectangle2D.Double(r.getMinX() + t, r.getMinY() + t, r.getWidth() - 2 * t, r.getHeight() - 2 * t);
            outline(new Rectangle2D.Double(gl.getMinX() - px, gl.getMinY() - px, gl.getWidth() + 2 * px, gl.getHeight() + 2 * px), new Color(22, 22, 22), 1);
            outline(r, shade(frame, 0.6), 1);
            clear(gl);
        }

        void rivets(double a0, double a1, double b, double step, Color base) {
            for (double a = a0; a <= a1 + 1e-6; a += step) {
                rect(a, b, a + px, b + px, shade(base, 1.25));
                rect(a + px, b - px, a + 2 * px, b, shade(base, 0.7));
            }
        }

        void disc(double a, double b, double r, Color c) { g.setColor(c); g.fill(new java.awt.geom.Ellipse2D.Double(a - r, b - r, 2 * r, 2 * r)); }

        void ring(double a, double b, double r, Color c, double pixels) {
            g.setColor(c);
            g.setStroke(new BasicStroke((float) (pixels * px)));
            g.draw(new java.awt.geom.Ellipse2D.Double(a - r, b - r, 2 * r, 2 * r));
        }

        /** Text centred at (a,b) with the given cap height in model units. */
        void text(String str, double a, double b, double height, Color c, boolean bold) {
            Font f = new Font("Arial", bold ? Font.BOLD : Font.PLAIN, 100);
            FontMetrics fm = g.getFontMetrics(f);
            double k = height / (fm.getAscent() * 0.72);
            AffineTransform old = g.getTransform();
            g.translate(a, b);
            g.scale(k, -k);
            g.setFont(f);
            g.setColor(c);
            g.drawString(str, (float) (-fm.stringWidth(str) / 2.0), (float) (fm.getAscent() * 0.72 / 2));
            g.setTransform(old);
        }

        /** Diagonal warning stripes. */
        void chevrons(Rectangle2D r, Color a, Color b, double width) {
            rect(r, a);
            Shape old = g.getClip();
            g.clip(r);
            g.setColor(b);
            for (double x = r.getMinX() - r.getHeight(); x < r.getMaxX(); x += width * 2) {
                java.awt.geom.Path2D.Double p = new java.awt.geom.Path2D.Double();
                p.moveTo(x, r.getMinY());
                p.lineTo(x + width, r.getMinY());
                p.lineTo(x + width + r.getHeight(), r.getMaxY());
                p.lineTo(x + r.getHeight(), r.getMaxY());
                p.closePath();
                g.fill(p);
            }
            g.setClip(old);
        }

        void shape(Shape sh, Color c) { g.setColor(c); g.fill(sh); }
    }
}
