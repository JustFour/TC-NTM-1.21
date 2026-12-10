import java.nio.file.*;
import java.util.*;

/** Prints each part's name, group, pivot, face count and x/y/z extents: java Extents model.json */
public class Extents {
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Map<String, Object> m = (Map<String, Object>) Json.parse(Files.readString(Path.of(args[0])));
        double[] all = {1e9, -1e9, 1e9, -1e9, 1e9, -1e9};
        for (Object po : (List<Object>) m.get("parts")) {
            Map<String, Object> p = (Map<String, Object>) po;
            double[] e = {1e9, -1e9, 1e9, -1e9, 1e9, -1e9};
            List<Object> faces = (List<Object>) p.get("faces");
            for (Object f : faces) for (Object vo : (List<Object>) f) {
                List<Object> v = (List<Object>) vo;
                for (int i = 0; i < 3; i++) {
                    double c = ((Number) v.get(i)).doubleValue();
                    e[2 * i] = Math.min(e[2 * i], c); e[2 * i + 1] = Math.max(e[2 * i + 1], c);
                    all[2 * i] = Math.min(all[2 * i], c); all[2 * i + 1] = Math.max(all[2 * i + 1], c);
                }
            }
            System.out.printf("%-24s %-7s pivot=%s faces=%d x[%.1f,%.1f] y[%.1f,%.1f] z[%.1f,%.1f]%n",
                    p.get("name"), p.get("group"), p.get("pivot"), faces.size(), e[0], e[1], e[2], e[3], e[4], e[5]);
        }
        System.out.printf("ALL x[%.1f,%.1f] y[%.1f,%.1f] z[%.1f,%.1f]%n", all[0], all[1], all[2], all[3], all[4], all[5]);
    }
}
