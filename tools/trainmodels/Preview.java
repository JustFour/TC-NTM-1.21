import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Software renderer for Traincraft vehicle_models JSON. Draws the model with its texture from four
 * views into one PNG so models can be checked without starting the game.
 *
 * <p>Usage: java Preview.java model.json texture.png out.png [size]
 */
public class Preview {
    record Tri(double[][] p, double[][] uv, double shade) {}

    public static void main(String[] args) throws Exception {
        @SuppressWarnings("unchecked")
        Map<String, Object> root = (Map<String, Object>) Json.parse(Files.readString(Path.of(args[0])));
        BufferedImage tex = ImageIO.read(new File(args[1]));
        int size = args.length > 3 ? Integer.parseInt(args[3]) : 360;
        if (args.length > 5) {
            List<Tri> t0 = triangles(root);
            ImageIO.write(render(t0, tex, size, Double.parseDouble(args[4]), Double.parseDouble(args[5])), "png", new File(args[2]));
            return;
        }
        List<Tri> tris = triangles(root);
        double[][] views = {{35, 25}, {215, 25}, {90, 0}, {0, 0}, {35, -25}, {0, 89}};
        String[] names = {"front 3/4", "rear 3/4", "side", "end", "below", "top"};
        BufferedImage out = new BufferedImage(size * 3, size * 2, BufferedImage.TYPE_INT_RGB);
        for (int v = 0; v < views.length; v++) {
            BufferedImage img = render(tris, tex, size, views[v][0], views[v][1]);
            out.getGraphics().drawImage(img, (v % 3) * size, (v / 3) * size, null);
            out.getGraphics().drawString(names[v], (v % 3) * size + 4, (v / 3) * size + 12);
        }
        ImageIO.write(out, "png", new File(args[2]));
    }

    @SuppressWarnings("unchecked")
    static List<Tri> triangles(Map<String, Object> root) {
        List<Tri> tris = new java.util.ArrayList<>();
        for (Object po : (List<Object>) root.get("parts")) {
            Map<String, Object> part = (Map<String, Object>) po;
            double[] pivot = vec(part.get("pivot"));
            double[] rot = vec(part.get("rotation"));
            if (part.get("pantograph") instanceof Map<?, ?> pm) {
                // same kinematics as VehicleModel.Pantograph, raised by -Draise=0..1
                double raise = Double.parseDouble(System.getProperty("raise", "1"));
                String role = (String) pm.get("role");
                int side = ((Number) pm.get("side")).intValue();
                double arm = ((Number) pm.get("arm")).doubleValue();
                double a = Math.toRadians(((Number) pm.get("down")).doubleValue() + (((Number) pm.get("up")).doubleValue() - ((Number) pm.get("down")).doubleValue()) * raise);
                double turn = switch (role) { case "lower" -> side > 0 ? a : Math.PI - a; case "upper" -> side > 0 ? -a : Math.PI + a; default -> 0; };
                rot = new double[] {rot[0], rot[1], turn};
                if (!role.equals("lower")) pivot = new double[] {pivot[0], pivot[1] + 2 * arm * Math.sin(a), pivot[2]};
            }
            // wheels and steam motion at -Dwheel=degrees, as VehicleModel.render
            double wheel = Math.toRadians(Double.parseDouble(System.getProperty("wheel", "0")));
            if ("wheels".equals(part.get("group"))) rot = new double[] {rot[0], rot[1], wheel};
            if (part.get("crank") instanceof Map<?, ?> cm) {
                double[] m = crank(cm, wheel);
                pivot = new double[] {pivot[0] + m[0], pivot[1] + m[1], pivot[2]};
                rot = new double[] {rot[0], rot[1], rot[2] + m[2]};
            }
            // cargo stages at -Dcargo=filled slots (default: the fullest stage)
            double[] pose = null;
            if (part.get("cargo") instanceof List<?> stages) {
                pose = cargoPose((List<Object>) stages, Integer.parseInt(System.getProperty("cargo", "99999")));
                if (pose == null) continue;
            }
            boolean zyx = "ZYX".equals(part.get("rotationOrder"));
            for (Object fo : (List<Object>) part.get("faces")) {
                List<Object> face = (List<Object>) fo;
                double[][] pts = new double[face.size()][];
                double[][] uvs = new double[face.size()][];
                double[] n = null;
                for (int k = 0; k < face.size(); k++) {
                    List<Object> vv = (List<Object>) face.get(k);
                    double[] p = {d(vv, 0), d(vv, 1), d(vv, 2)};
                    double[] nn = {d(vv, 5), d(vv, 6), d(vv, 7)};
                    p = rotate(p, rot, zyx);
                    nn = rotate(nn, rot, zyx);
                    pts[k] = new double[] {p[0] + pivot[0], p[1] + pivot[1], p[2] + pivot[2]};
                    if (pose != null) {
                        double[] q = pts[k];
                        pts[k] = new double[] {pose[0] * q[0] + pose[4] * q[1] + pose[8] * q[2] + pose[12] * 16, pose[1] * q[0] + pose[5] * q[1] + pose[9] * q[2] + pose[13] * 16, pose[2] * q[0] + pose[6] * q[1] + pose[10] * q[2] + pose[14] * 16};
                    }
                    uvs[k] = new double[] {d(vv, 3), d(vv, 4)};
                    n = nn;
                }
                // Same light as Minecraft entities: brighter from above, darker sides.
                double len = Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]);
                double shade = 0.75;
                if (len > 0) {
                    double ny = n[1] / len, nx = n[0] / len, nz = n[2] / len;
                    shade = 0.62 + 0.38 * Math.max(0, ny) + 0.12 * Math.abs(nz) - 0.15 * Math.max(0, -ny) + 0.04 * Math.abs(nx);
                }
                for (int k = 1; k + 1 < pts.length; k++) {
                    tris.add(new Tri(new double[][] {pts[0], pts[k], pts[k + 1]}, new double[][] {uvs[0], uvs[k], uvs[k + 1]}, shade));
                }
            }
        }
        return tris;
    }

    /** Shift x, shift y and extra turn of a crank-driven part (see VehicleModel.Crank). */
    static double[] crank(Map<?, ?> c, double wheel) {
        String role = (String) c.get("role");
        double ax = num(c, "axleX"), ay = num(c, "axleY"), r = num(c, "radius"), phase = Math.toRadians(num(c, "phase")), len = num(c, "length"), gy = num(c, "guideY");
        java.util.function.DoubleFunction<double[]> at = w -> {
            double px = ax + r * Math.cos(phase + w), py = ay + r * Math.sin(phase + w);
            double dy = gy - py;
            double cx = px + Math.signum(len) * Math.sqrt(Math.max(0, len * len - dy * dy));
            return new double[] {px, py, cx, Math.atan2(dy, cx - px)};
        };
        double[] a = at.apply(wheel), b = at.apply(0);
        return switch (role) {
            case "slide" -> new double[] {a[2] - b[2], 0, 0};
            case "main" -> new double[] {a[0] - b[0], a[1] - b[1], a[3] - b[3]};
            default -> new double[] {a[0] - b[0], a[1] - b[1], 0};
        };
    }

    static double num(Map<?, ?> m, String k) { return m.get(k) instanceof Number n ? n.doubleValue() : 0; }

    /** The column-major pose for this many filled slots, as VehicleModel.Part.cargoPose; null when not drawn. */
    @SuppressWarnings("unchecked")
    static double[] cargoPose(List<Object> stages, int filled) {
        int last = ((Number) ((List<Object>) stages.get(stages.size() - 1)).get(1)).intValue();
        int count = Math.min(filled, last);
        for (Object so : stages) {
            List<Object> s = (List<Object>) so;
            int from = ((Number) s.get(0)).intValue(), to = ((Number) s.get(1)).intValue();
            if (count < from || count > to) continue;
            List<Object> base = (List<Object>) s.get(2), step = (List<Object>) s.get(3);
            double[] m = new double[16];
            for (int i = 0; i < 16; i++) m[i] = d(base, i) + d(step, i) * (count - from);
            return m;
        }
        return null;
    }

    static double[] rotate(double[] p, double[] r, boolean zyx) {
        // Matches VehicleModel.render: (Z then Y) or (Y then Z), then X, applied to the vertex.
        double[] q = rx(p, r[0]);
        if (zyx) { q = ry(q, r[1]); q = rz(q, r[2]); }
        else { q = rz(q, r[2]); q = ry(q, r[1]); }
        return q;
    }

    static double[] rx(double[] p, double a) { double c = Math.cos(a), s = Math.sin(a); return new double[] {p[0], p[1] * c - p[2] * s, p[1] * s + p[2] * c}; }
    static double[] ry(double[] p, double a) { double c = Math.cos(a), s = Math.sin(a); return new double[] {p[0] * c + p[2] * s, p[1], -p[0] * s + p[2] * c}; }
    static double[] rz(double[] p, double a) { double c = Math.cos(a), s = Math.sin(a); return new double[] {p[0] * c - p[1] * s, p[0] * s + p[1] * c, p[2]}; }

    static double d(List<Object> l, int i) { return ((Number) l.get(i)).doubleValue(); }

    @SuppressWarnings("unchecked")
    static double[] vec(Object o) { List<Object> l = (List<Object>) o; return new double[] {d(l, 0), d(l, 1), d(l, 2)}; }

    static BufferedImage render(List<Tri> tris, BufferedImage tex, int size, double yawDeg, double pitchDeg) {
        double yaw = Math.toRadians(yawDeg), pitch = Math.toRadians(pitchDeg);
        double[] mn = {1e9, 1e9, 1e9}, mx = {-1e9, -1e9, -1e9};
        for (Tri t : tris) for (double[] p : t.p) for (int i = 0; i < 3; i++) { mn[i] = Math.min(mn[i], p[i]); mx[i] = Math.max(mx[i], p[i]); }
        double[] c = {(mn[0] + mx[0]) / 2, (mn[1] + mx[1]) / 2, (mn[2] + mx[2]) / 2};
        double ext = 0;
        for (int i = 0; i < 3; i++) ext = Math.max(ext, mx[i] - mn[i]);
        double scale = size * 0.9 / ext;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        double[] z = new double[size * size];
        java.util.Arrays.fill(z, -1e18);
        for (int i = 0; i < size * size; i++) img.setRGB(i % size, i / size, ((i / size) / 12 + (i % size) / 12) % 2 == 0 ? 0x9aa6b2 : 0x8e9aa6);
        // back faces are culled as in the game (entityCutout): a face shows only from the side its winding faces
        boolean cull = !"0".equals(System.getProperty("cull", "1"));
        double[] toCamera = {Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)};
        int tw = tex.getWidth(), th = tex.getHeight();
        for (Tri t : tris) {
            if (cull) {
                double[] e1 = {t.p[1][0] - t.p[0][0], t.p[1][1] - t.p[0][1], t.p[1][2] - t.p[0][2]};
                double[] e2 = {t.p[2][0] - t.p[0][0], t.p[2][1] - t.p[0][1], t.p[2][2] - t.p[0][2]};
                double gx = e1[1] * e2[2] - e1[2] * e2[1], gy = e1[2] * e2[0] - e1[0] * e2[2], gz = e1[0] * e2[1] - e1[1] * e2[0];
                if (gx * toCamera[0] + gy * toCamera[1] + gz * toCamera[2] <= 0) continue;
            }
            double[][] s = new double[3][];
            for (int k = 0; k < 3; k++) {
                double[] p = {t.p[k][0] - c[0], t.p[k][1] - c[1], t.p[k][2] - c[2]};
                double x = p[0] * Math.cos(yaw) - p[2] * Math.sin(yaw);
                double zz = p[0] * Math.sin(yaw) + p[2] * Math.cos(yaw);
                double y = p[1] * Math.cos(pitch) - zz * Math.sin(pitch);
                double depth = p[1] * Math.sin(pitch) + zz * Math.cos(pitch);
                s[k] = new double[] {size / 2.0 + x * scale, size / 2.0 - y * scale, depth};
            }
            int x0 = (int) Math.max(0, Math.floor(Math.min(s[0][0], Math.min(s[1][0], s[2][0]))));
            int x1 = (int) Math.min(size - 1, Math.ceil(Math.max(s[0][0], Math.max(s[1][0], s[2][0]))));
            int y0 = (int) Math.max(0, Math.floor(Math.min(s[0][1], Math.min(s[1][1], s[2][1]))));
            int y1 = (int) Math.min(size - 1, Math.ceil(Math.max(s[0][1], Math.max(s[1][1], s[2][1]))));
            double area = (s[1][0] - s[0][0]) * (s[2][1] - s[0][1]) - (s[2][0] - s[0][0]) * (s[1][1] - s[0][1]);
            if (Math.abs(area) < 1e-9) continue;
            for (int py = y0; py <= y1; py++) {
                for (int px = x0; px <= x1; px++) {
                    double fx = px + 0.5, fy = py + 0.5;
                    double w0 = ((s[1][0] - fx) * (s[2][1] - fy) - (s[2][0] - fx) * (s[1][1] - fy)) / area;
                    double w1 = ((s[2][0] - fx) * (s[0][1] - fy) - (s[0][0] - fx) * (s[2][1] - fy)) / area;
                    double w2 = 1 - w0 - w1;
                    if (w0 < 0 || w1 < 0 || w2 < 0) continue;
                    double dep = w0 * s[0][2] + w1 * s[1][2] + w2 * s[2][2];
                    int idx = py * size + px;
                    if (dep <= z[idx]) continue;
                    double u = w0 * t.uv[0][0] + w1 * t.uv[1][0] + w2 * t.uv[2][0];
                    double v = w0 * t.uv[0][1] + w1 * t.uv[1][1] + w2 * t.uv[2][1];
                    int tx = Math.floorMod((int) Math.floor(u * tw), tw), ty = Math.floorMod((int) Math.floor(v * th), th);
                    int argb = tex.getRGB(tx, ty);
                    if ((argb >>> 24) < 26) continue; // cutout
                    z[idx] = dep;
                    double sh = t.shade;
                    int r = (int) Math.min(255, ((argb >> 16) & 255) * sh), g = (int) Math.min(255, ((argb >> 8) & 255) * sh), b = (int) Math.min(255, (argb & 255) * sh);
                    img.setRGB(px, py, (r << 16) | (g << 8) | b);
                }
            }
        }
        return img;
    }
}
