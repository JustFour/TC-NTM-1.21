import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * Crops the atlas region of every face whose normal is near (nx,ny,nz) and writes them side by side, scaled up:
 * java FaceTex model.json tex.png out.png nx ny nz
 */
public class FaceTex {
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Map<String, Object> m = (Map<String, Object>) Json.parse(Files.readString(Path.of(args[0])));
        BufferedImage tex = ImageIO.read(new File(args[1]));
        double[] want = {Double.parseDouble(args[3]), Double.parseDouble(args[4]), Double.parseDouble(args[5])};
        List<BufferedImage> crops = new ArrayList<>();
        for (Object po : (List<Object>) m.get("parts")) {
            for (Object fo : (List<Object>) ((Map<String, Object>) po).get("faces")) {
                List<Object> f = (List<Object>) fo;
                List<Object> q0 = (List<Object>) f.get(0);
                double nx = ((Number) q0.get(5)).doubleValue(), ny = ((Number) q0.get(6)).doubleValue(), nz = ((Number) q0.get(7)).doubleValue();
                if (Math.abs(nx - want[0]) > 0.05 || Math.abs(ny - want[1]) > 0.05 || Math.abs(nz - want[2]) > 0.05) continue;
                double u0 = 1, u1 = 0, v0 = 1, v1 = 0;
                for (Object qo : f) {
                    List<Object> q = (List<Object>) qo;
                    double u = ((Number) q.get(3)).doubleValue(), v = ((Number) q.get(4)).doubleValue();
                    u0 = Math.min(u0, u); u1 = Math.max(u1, u); v0 = Math.min(v0, v); v1 = Math.max(v1, v);
                }
                int x0 = (int) (u0 * tex.getWidth()), x1 = (int) Math.ceil(u1 * tex.getWidth()), y0 = (int) (v0 * tex.getHeight()), y1 = (int) Math.ceil(v1 * tex.getHeight());
                System.out.printf(Locale.ROOT, "face at (%.2f %.2f %.2f): atlas %d,%d %dx%d%n", ((Number) q0.get(0)).doubleValue(), ((Number) q0.get(1)).doubleValue(), ((Number) q0.get(2)).doubleValue(), x0, y0, x1 - x0, y1 - y0);
                crops.add(tex.getSubimage(x0, y0, Math.max(1, x1 - x0), Math.max(1, y1 - y0)));
            }
        }
        int s = 4, w = 0, h = 0;
        for (BufferedImage c : crops) { w += c.getWidth() * s + 8; h = Math.max(h, c.getHeight() * s); }
        BufferedImage out = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_RGB);
        int x = 0;
        for (BufferedImage c : crops) {
            for (int i = 0; i < c.getWidth() * s; i++) for (int j = 0; j < c.getHeight() * s; j++) {
                int argb = c.getRGB(i / s, j / s);
                out.setRGB(x + i, j, (argb >>> 24) < 26 ? 0xff00ff : argb & 0xffffff);
            }
            x += c.getWidth() * s + 8;
        }
        ImageIO.write(out, "png", new File(args[2]));
    }
}
