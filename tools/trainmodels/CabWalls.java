import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

/**
 * Finds faces that cross a cab's side walls, i.e. something inside poking out through them (or the reverse):
 * {@code CabWalls model.json x0 x1 y0 y1 inner outer}, in model px; the walls lie between |z| = inner and outer.
 * For the Эр: {@code CabWalls er_ussr.json 4.4 19.6 13 30.3 9.65 10}.
 */
public class CabWalls {
    public static void main(String[] a) throws Exception {
        @SuppressWarnings("unchecked")
        Map<String, Object> root = (Map<String, Object>) Json.parse(Files.readString(Path.of(a[0])));
        double x0 = Double.parseDouble(a[1]), x1 = Double.parseDouble(a[2]), y0 = Double.parseDouble(a[3]), y1 = Double.parseDouble(a[4]);
        double inner = Double.parseDouble(a[5]), outer = Double.parseDouble(a[6]);
        int n = 0;
        for (Preview.Tri t : Preview.triangles(root)) {
            double lo = Double.MAX_VALUE, hi = -1, x = 0, y = 0;
            for (double[] p : t.p()) {
                lo = Math.min(lo, Math.abs(p[2]));
                hi = Math.max(hi, Math.abs(p[2]));
                x += p[0] / 3;
                y += p[1] / 3;
            }
            if (x > x0 && x < x1 && y > y0 && y < y1 && lo < inner - 0.05 && hi > outer + 0.01) {
                System.out.printf(Locale.ROOT, "crosses at x %.1f y %.1f, |z| %.2f..%.2f%n", x, y, lo, hi);
                n++;
            }
        }
        System.out.println("faces through the walls: " + n);
    }
}
