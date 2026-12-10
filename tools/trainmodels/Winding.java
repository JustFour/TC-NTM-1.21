import java.nio.file.*;
import java.util.*;

/** Lists faces whose winding (what the game culls by) disagrees with their stored normal: java Winding model.json */
public class Winding {
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Map<String, Object> m = (Map<String, Object>) Json.parse(Files.readString(Path.of(args[0])));
        int bad = 0;
        for (Object po : (List<Object>) m.get("parts")) {
            Map<String, Object> p = (Map<String, Object>) po;
            for (Object fo : (List<Object>) p.get("faces")) {
                List<Object> f = (List<Object>) fo;
                double[][] v = new double[f.size()][];
                for (int i = 0; i < v.length; i++) {
                    List<Object> q = (List<Object>) f.get(i);
                    v[i] = new double[8];
                    for (int k = 0; k < 8; k++) v[i][k] = ((Number) q.get(k)).doubleValue();
                }
                // Newell's normal of the whole polygon
                double nx = 0, ny = 0, nz = 0;
                for (int i = 0; i < v.length; i++) {
                    double[] a = v[i], b = v[(i + 1) % v.length];
                    nx += (a[1] - b[1]) * (a[2] + b[2]);
                    ny += (a[2] - b[2]) * (a[0] + b[0]);
                    nz += (a[0] - b[0]) * (a[1] + b[1]);
                }
                double sx = 0, sy = 0, sz = 0;
                for (double[] a : v) { sx += a[5]; sy += a[6]; sz += a[7]; }
                if (nx * sx + ny * sy + nz * sz < 0) {
                    if (bad++ < 12) System.out.printf(Locale.ROOT, "%s: %d verts, first (%.2f %.2f %.2f) normal (%.2f %.2f %.2f)%n",
                            p.get("name"), v.length, v[0][0], v[0][1], v[0][2], sx / v.length, sy / v.length, sz / v.length);
                }
            }
        }
        System.out.println("reversed faces: " + bad);
    }
}
