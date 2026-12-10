import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Lists the surfaces a vertical line through the model crosses: {@code Probe model.json x z}, all in model px.
 * Used to find the floor, seats and roof under a rider's seat.
 */
public class Probe {
    public static void main(String[] args) throws Exception {
        @SuppressWarnings("unchecked")
        Map<String, Object> root = (Map<String, Object>) Json.parse(Files.readString(Path.of(args[0])));
        double x = Double.parseDouble(args[1]), z = Double.parseDouble(args[2]);
        List<Double> ys = new ArrayList<>();
        for (Preview.Tri t : Preview.triangles(root)) {
            double[] a = t.p()[0], b = t.p()[1], c = t.p()[2];
            double d = (b[0] - a[0]) * (c[2] - a[2]) - (c[0] - a[0]) * (b[2] - a[2]);
            if (Math.abs(d) < 1e-9) continue;
            double u = ((x - a[0]) * (c[2] - a[2]) - (c[0] - a[0]) * (z - a[2])) / d;
            double v = ((b[0] - a[0]) * (z - a[2]) - (x - a[0]) * (b[2] - a[2])) / d;
            if (u < 0 || v < 0 || u + v > 1) continue;
            ys.add(a[1] + u * (b[1] - a[1]) + v * (c[1] - a[1]));
        }
        ys.sort(null);
        StringBuilder s = new StringBuilder();
        double last = Double.NaN;
        for (double y : ys) {
            if (Math.abs(y - last) > 0.01) s.append(String.format(java.util.Locale.ROOT, "%.2f ", y));
            last = y;
        }
        System.out.println(s.toString().trim());
    }
}
