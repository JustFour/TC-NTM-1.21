import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import javax.imageio.ImageIO;

/**
 * Finds holes: places where, from some ordinary viewpoint, the nearest thing you would see is the back of a face.
 * Minecraft culls back faces, so there you look straight through the model (a box missing its top, the underside of
 * an overhang). Renders the model orthographically from many directions with an alpha-tested depth buffer, as the
 * game does, and reports the back-facing spots grouped on a 1 px grid with how many views see them.
 *
 * <p>{@code Holes model.json texture.png [minViews]}. Model px; x along, y up, z across.
 */
public class Holes {
    static final double RES = 0.2;

    public static void main(String[] a) throws Exception {
        @SuppressWarnings("unchecked")
        Map<String, Object> root = (Map<String, Object>) Json.parse(Files.readString(Path.of(a[0])));
        BufferedImage tex = ImageIO.read(Path.of(a[1]).toFile());
        int minViews = a.length > 2 ? Integer.parseInt(a[2]) : 2;
        List<Preview.Tri> tris = Preview.triangles(root);
        double[] lo = {1e9, 1e9, 1e9}, hi = {-1e9, -1e9, -1e9};
        for (Preview.Tri t : tris) for (double[] p : t.p()) for (int i = 0; i < 3; i++) { lo[i] = Math.min(lo[i], p[i]); hi[i] = Math.max(hi[i], p[i]); }
        double[] c = {(lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2, (lo[2] + hi[2]) / 2};
        double radius = Math.sqrt(Math.pow(hi[0] - lo[0], 2) + Math.pow(hi[1] - lo[1], 2) + Math.pow(hi[2] - lo[2], 2)) / 2 + 1;
        int size = (int) Math.ceil(2 * radius / RES);
        Map<String, int[]> spots = new TreeMap<>();
        long throughWindows = 0;
        // from slightly below (a car on an embankment) to straight above, all the way round
        for (int elev : new int[] {-20, -8, 0, 12, 25, 40, 60, 80}) {
            for (int az = 0; az < 360; az += 15) {
                double e = Math.toRadians(elev), z = Math.toRadians(az);
                double[] view = {Math.cos(e) * Math.sin(z), Math.sin(e), Math.cos(e) * Math.cos(z)}; // towards the eye
                double[] right = norm(cross(new double[] {0, 1, 0}, view));
                if (Double.isNaN(right[0])) right = new double[] {1, 0, 0};
                double[] up = cross(view, right);
                double[] depth = new double[size * size];
                int[] owner = new int[size * size];
                double[] clear = new double[size * size]; // the nearest window cut-out on each pixel
                java.util.Arrays.fill(clear, -1e18);
                java.util.Arrays.fill(depth, -1e18);
                java.util.Arrays.fill(owner, -1);
                for (int ti = 0; ti < tris.size(); ti++) {
                    Preview.Tri t = tris.get(ti);
                    double[][] s = new double[3][];
                    for (int k = 0; k < 3; k++) {
                        double[] p = sub(t.p()[k], c);
                        s[k] = new double[] {(dot(p, right) + radius) / RES, (dot(p, up) + radius) / RES, dot(p, view)};
                    }
                    double[] tn = cross(sub(t.p()[1], t.p()[0]), sub(t.p()[2], t.p()[0]));
                    boolean front = dot(tn, view) > 0;
                    double area = (s[1][0] - s[0][0]) * (s[2][1] - s[0][1]) - (s[2][0] - s[0][0]) * (s[1][1] - s[0][1]);
                    if (Math.abs(area) < 1e-9) continue;
                    int x0 = Math.max(0, (int) Math.floor(Math.min(s[0][0], Math.min(s[1][0], s[2][0])))), x1 = Math.min(size - 1, (int) Math.ceil(Math.max(s[0][0], Math.max(s[1][0], s[2][0]))));
                    int y0 = Math.max(0, (int) Math.floor(Math.min(s[0][1], Math.min(s[1][1], s[2][1])))), y1 = Math.min(size - 1, (int) Math.ceil(Math.max(s[0][1], Math.max(s[1][1], s[2][1]))));
                    for (int y = y0; y <= y1; y++) {
                        for (int x = x0; x <= x1; x++) {
                            double px = x + 0.5, py = y + 0.5;
                            double w0 = ((s[1][0] - px) * (s[2][1] - py) - (s[2][0] - px) * (s[1][1] - py)) / area;
                            double w1 = ((s[2][0] - px) * (s[0][1] - py) - (s[0][0] - px) * (s[2][1] - py)) / area;
                            double w2 = 1 - w0 - w1;
                            if (w0 < 0 || w1 < 0 || w2 < 0) continue;
                            double d = w0 * s[0][2] + w1 * s[1][2] + w2 * s[2][2];
                            int i = y * size + x;
                            // two faces back to back in one plane: the game culls the one facing away, so the front one wins
                            if (d < depth[i] - 1e-4 || d <= depth[i] + 1e-4 && !front) continue;
                            double u = w0 * t.uv()[0][0] + w1 * t.uv()[1][0] + w2 * t.uv()[2][0];
                            double v = w0 * t.uv()[0][1] + w1 * t.uv()[1][1] + w2 * t.uv()[2][1];
                            int tx = Math.min(tex.getWidth() - 1, Math.max(0, (int) (u * tex.getWidth()))), ty = Math.min(tex.getHeight() - 1, Math.max(0, (int) (v * tex.getHeight())));
                            if ((tex.getRGB(tx, ty) >>> 24) < 128) { clear[i] = Math.max(clear[i], d); continue; }
                            depth[i] = d;
                            owner[i] = ti;
                        }
                    }
                }
                // a visible triangle whose winding faces away from the eye is a hole in this view
                java.util.Set<String> seen = new java.util.HashSet<>();
                for (int i = 0; i < owner.length; i++) {
                    if (owner[i] < 0) continue;
                    // seen through a window: the gap in the wall's thickness round the cut-out, not a hole in the shape
                    boolean through = clear[i] > depth[i];
                    if (through) throughWindows++;
                    if (through != Boolean.getBoolean("reveal")) continue;
                    Preview.Tri t = tris.get(owner[i]);
                    double[] n = cross(sub(t.p()[1], t.p()[0]), sub(t.p()[2], t.p()[0]));
                    if (dot(n, view) >= 0) continue;
                    int x = i % size, y = i / size;
                    double[] p = add(c, add(scale(right, (x + 0.5) * RES - radius), add(scale(up, (y + 0.5) * RES - radius), scale(view, depth[i]))));
                    // the missing face looks towards the eye, against the winding of the one seen from behind
                    double ax = Math.abs(n[0]), ay = Math.abs(n[1]), az2 = Math.abs(n[2]);
                    String miss = ax >= ay && ax >= az2 ? (n[0] < 0 ? "+x" : "-x") : ay >= az2 ? (n[1] < 0 ? "+y" : "-y") : (n[2] < 0 ? "+z" : "-z");
                    String key = String.format(Locale.ROOT, "x %4.0f..%-4.0f y %3.0f..%-3.0f |z| %3.0f..%-3.0f missing %s", Math.floor(p[0] / 3) * 3, Math.floor(p[0] / 3) * 3 + 3, Math.floor(p[1] / 2) * 2, Math.floor(p[1] / 2) * 2 + 2, Math.floor(Math.abs(p[2]) / 3) * 3, Math.floor(Math.abs(p[2]) / 3) * 3 + 3, miss);
                    if (Boolean.getBoolean("pts")) key = String.format(Locale.ROOT, "view %d/%d at x %.1f y %.1f z %.1f tri x %.2f..%.2f", elev, az, p[0], p[1], p[2], Math.min(t.p()[0][0], Math.min(t.p()[1][0], t.p()[2][0])), Math.max(t.p()[0][0], Math.max(t.p()[1][0], t.p()[2][0])));
                    else if (Boolean.getBoolean("tris")) {
                        double[] lo2 = {1e9, 1e9, 1e9}, hi2 = {-1e9, -1e9, -1e9};
                        for (double[] q : t.p()) for (int m = 0; m < 3; m++) { lo2[m] = Math.min(lo2[m], q[m]); hi2[m] = Math.max(hi2[m], q[m]); }
                        key = String.format(Locale.ROOT, "seen from behind: tri x %.2f..%.2f y %.2f..%.2f z %.2f..%.2f (missing face looks %s)", lo2[0], hi2[0], lo2[1], hi2[1], lo2[2], hi2[2], miss);
                    }
                    int[] cnt = spots.computeIfAbsent(key, k -> new int[2]);
                    cnt[1]++;
                    if (seen.add(key)) cnt[0]++;
                }
            }
        }
        int n = 0;
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, int[]> en : spots.entrySet()) {
            if (en.getValue()[0] < minViews || en.getValue()[1] < Integer.getInteger("minPixels", 30)) continue;
            lines.add(en.getKey() + "   views " + en.getValue()[0] + ", pixels " + en.getValue()[1]);
            n++;
        }
        lines.forEach(System.out::println);
        System.out.println("hole spots: " + n + " (window-reveal pixels, not counted: " + throughWindows + ")");
    }

    static double[] sub(double[] a, double[] b) { return new double[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    static double[] add(double[] a, double[] b) { return new double[] {a[0] + b[0], a[1] + b[1], a[2] + b[2]}; }
    static double[] scale(double[] a, double k) { return new double[] {a[0] * k, a[1] * k, a[2] * k}; }
    static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    static double[] cross(double[] a, double[] b) { return new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    static double[] norm(double[] a) { double l = Math.sqrt(dot(a, a)); return new double[] {a[0] / l, a[1] / l, a[2] / l}; }
}
