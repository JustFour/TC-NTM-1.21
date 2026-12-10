import java.awt.Color;
import java.awt.geom.Rectangle2D;
import java.nio.file.Path;

/** ЧМЭ3 shunting diesel: hood unit on two three-axle bogies. Front (+x) is the long hood. */
public class Chme3 {
    static final Color GREEN = Kit.rgb(0x3d6e47), CREAM = Kit.rgb(0xe8d49a), RED = Kit.rgb(0xb3372c), BLACK = Kit.rgb(0x2c2d2f),
            ROOF = Kit.rgb(0x707477), DECK = Kit.rgb(0x55585b), YELLOW = Kit.rgb(0xe3b52c), STEEL = Kit.rgb(0x8d9297), WHITE = Kit.rgb(0xe9e9e4);

    static final double DECK_Y = 11.5, HOOD_TOP = 25, CAB_X0 = -9.6, CAB_X1 = 2.6, LONG_X1 = 27.6, SHORT_X0 = -26.6;

    public static void main(String[] args) throws Exception {
        Kit k = new Kit(5);
        Path root = Path.of(args.length > 0 ? args[0] : "../../src/main/resources/assets/tc");
        build(k);
        System.out.println("overlaps: " + k.checkOverlaps());
        k.bake(1024);
        k.write(root.resolve("vehicle_models/chme3.json"), root.resolve("textures/ported/chme3.png"));
        System.out.println("chme3: " + k.atlasW + "x" + k.atlasH + ", sheets " + k.sheets.size());
    }

    static void build(Kit k) {
        underframe(k);
        for (double c : new double[] {16.5, -16.5}) bogie(k, c);
        hood(k, CAB_X1, LONG_X1, true);
        hood(k, SHORT_X0, CAB_X0, false);
        cab(k);
        rails(k);
        lights(k);
    }

    // ------------------------------------------------------------------ painters
    static Kit.Painter paint(Color c) { return g -> g.fill(c); }

    /** Body paint: green with the cream band; roofs grey; hood/cab details by region. */
    static Kit.Painter body(String part) {
        return g -> {
            double ny = g.s.normal[1];
            if (ny > 0.35) {
                g.fill(part.equals("cab") ? ROOF : GREEN);
                if (part.equals("cab")) {
                    g.rect(g.w(-8.5, 0, -2.2, -3.5, 0, 2.2), Kit.shade(ROOF, 0.9));
                    g.panel(g.w(-8.5, 0, -2.2, -3.5, 0, 2.2), ROOF);
                }
                if (part.equals("long") && ny > 0.9) {
                    // radiator section: louvred top behind the fan
                    g.louvres(g.w(15.5, 0, -4.2, 20.2, 0, 4.2), GREEN, 0.6);
                    g.panel(g.w(4, 0, -4.4, 14.5, 0, 4.4), GREEN);
                    g.rect(g.w(6.5, 0, -1.2, 8.5, 0, 1.2), Kit.shade(GREEN, 0.8));
                    g.panel(g.w(6.5, 0, -1.2, 8.5, 0, 1.2), GREEN);
                }
                if (part.equals("short") && ny > 0.9) {
                    g.panel(g.w(-25.5, 0, -4.4, -18, 0, 4.4), GREEN);
                    g.panel(g.w(-17, 0, -4.4, -10.6, 0, 4.4), GREEN);
                }
                return;
            }
            g.fill(GREEN);
            Kit.Dir d = g.dir();
            boolean side = d == Kit.Dir.PZ || d == Kit.Dir.NZ;
            // cream waist band and a dark lower edge, continuous over hood and cab
            g.rect(g.w(-99, 14.2, -99, 99, 15.4, 99), CREAM);
            g.rect(g.w(-99, DECK_Y, -99, 99, DECK_Y + 0.4, 99), Kit.shade(GREEN, 0.7));
            if (side && part.equals("long")) {
                // engine room doors with small louvres, radiator louvres at the front
                double[] doors = {3.4, 6.6, 9.8, 13.0, 16.2};
                for (double x : doors) {
                    Rectangle2D r = g.w(x, 12.2, 0, x + 3, 23.8, 0);
                    g.panel(r, GREEN);
                    g.louvres(g.w(x + 0.5, 21.2, 0, x + 2.5, 23.2, 0), GREEN, 0.45);
                    g.rect(g.w(x + 2.3, 17.5, 0, x + 2.6, 18.6, 0), STEEL);
                }
                g.louvres(g.w(19.8, 13, 0, 26.6, 23.8, 0), GREEN, 0.55);
                g.rect(g.w(19.8, 14.2, 0, 26.6, 15.4, 0), CREAM);
                g.panel(g.w(19.6, 12.6, 0, 26.8, 24.2, 0), GREEN);
            }
            if (side && part.equals("short")) {
                for (double x : new double[] {-25.6, -21.8, -18.0, -14.2}) {
                    g.panel(g.w(x, 12.2, 0, x + 3.4, 23.8, 0), GREEN);
                    g.rect(g.w(x + 2.7, 17.5, 0, x + 3.0, 18.6, 0), STEEL);
                }
                g.louvres(g.w(-14.0, 20.8, 0, -11.0, 23.4, 0), GREEN, 0.45);
            }
            if (side && part.equals("cab")) {
                cabWindows(g, Kit.shade(GREEN, 0.75));
                g.rect(g.w(-9.2, 21.6, 0, 1.8, 22.0, 0), Kit.shade(GREEN, 0.6));
                double[] c = g.at(-3.5, 19.3, 0);
                g.text("ЧМЭ3", c[0], c[1] + 1.1, 1.3, CREAM, true);
                g.text("5094", c[0], c[1] - 1.0, 1.3, CREAM, true);
            }
            if (part.equals("cab") && (d == Kit.Dir.PX || d == Kit.Dir.NX)) {
                // end walls: doors on the platforms, windows over the hood
                for (double z : new double[] {-1, 1}) {
                    Rectangle2D door = g.w(0, 12, z * 6.9, 0, 29.6, z * 9.6);
                    g.panel(door, GREEN);
                    double[] h = g.at(0, 18.5, z * 7.5);
                    g.rect(h[0] - 0.15, h[1] - 0.6, h[0] + 0.15, h[1] + 0.6, STEEL);
                }
                cabWindows(g, Kit.shade(GREEN, 0.75));
            }
            if (!side && !part.equals("cab")) {
                // hood ends: yellow "whiskers", number plate
                double[] c = g.at(0, 0, 0);
                double a = c[0];
                java.awt.geom.Path2D.Double p = new java.awt.geom.Path2D.Double();
                double y0 = g.at(0, 15.6, 0)[1];
                p.moveTo(a - 6.6, y0 + 2.8);
                p.lineTo(a, y0);
                p.lineTo(a + 6.6, y0 + 2.8);
                p.lineTo(a + 6.6, y0 + 1.6);
                p.lineTo(a, y0 - 1.2);
                p.lineTo(a - 6.6, y0 + 1.6);
                p.closePath();
                g.shape(p, YELLOW);
                double yb = g.at(0, 14.8, 0)[1];
                g.rect(a - 6.6, yb - 0.6, a + 6.6, yb + 0.6, CREAM);
                Rectangle2D plate = new Rectangle2D.Double(a - 2.4, g.at(0, 18.6, 0)[1], 4.8, 1.6);
                g.rect(plate, BLACK);
                g.text("5094", a, plate.getCenterY(), 1.0, WHITE, true);
                g.louvres(new Rectangle2D.Double(a - 4.5, g.at(0, 12.4, 0)[1], 9, 1.8), GREEN, 0.45);
            }
        };
    }

    /** Window openings of the cab, shared by the outer and inner skins so the holes line up. */
    static void cabWindows(Kit.G g, Color frame) {
        Kit.Dir d = g.dir();
        if (d == Kit.Dir.PZ || d == Kit.Dir.NZ) {
            g.windowHole(g.w(-8.6, 22.4, 0, -4.4, 29.6, 0), frame);
            g.windowHole(g.w(-4.0, 22.4, 0, 0.6, 29.6, 0), frame);
        } else if (d == Kit.Dir.PX || d == Kit.Dir.NX) {
            for (double z : new double[] {-1, 1}) {
                g.windowHole(g.w(0, 23.0, z * 7.4, 0, 28.8, z * 9.1), frame);
                g.windowHole(g.w(0, 24.2, z * 0.5, 0, 31.4, z * 6.2), frame);
            }
        }
    }

    static final Color INTERIOR = Kit.rgb(0x9fb3a4), INTERIOR_LOW = Kit.rgb(0x6f8476), CEILING = Kit.rgb(0xd8d6cc);

    /** Inside of the cab: light green walls with a darker dado, pale ceiling, brown floor. */
    static Kit.Painter cabInside() {
        return g -> {
            double ny = g.s.normal[1];
            if (ny > 0.5) {
                g.fill(Kit.rgb(0x5a4a3a));
                for (double a = 0; a < g.w(); a += 1.2) g.rect(a, 0, a + 0.12, g.h(), Kit.rgb(0x4a3c2f));
                return;
            }
            if (ny < -0.3) {
                g.fill(CEILING);
                g.disc(g.w() / 2, g.h() / 2, 0.9, Kit.rgb(0xfdf6da));
                return;
            }
            g.fill(INTERIOR);
            g.rect(g.w(-99, 0, -99, 99, 19.5, 99), INTERIOR_LOW);
            g.rect(g.w(-99, 19.5, -99, 99, 19.8, 99), Kit.shade(INTERIOR_LOW, 0.7));
            Kit.Dir d = g.dir();
            if (d == Kit.Dir.PX || d == Kit.Dir.NX) {
                for (double z : new double[] {-1, 1}) {
                    g.panel(g.w(0, 12, z * 6.9, 0, 29.6, z * 9.6), INTERIOR);
                    double[] h = g.at(0, 18.5, z * 7.5);
                    g.rect(h[0] - 0.15, h[1] - 0.6, h[0] + 0.15, h[1] + 0.6, STEEL);
                }
            }
            // the openings last, so nothing painted after them closes a window (the outside does the same)
            cabWindows(g, Kit.shade(INTERIOR, 0.8));
        };
    }

    /** Driver's desk: dark panel with gauges and controller handles. */
    static Kit.Painter desk() {
        return g -> {
            g.fill(Kit.rgb(0x3f4a44));
            if (g.s.normal[1] > 0.2) {
                g.rect(0, 0, g.w(), g.h(), Kit.rgb(0x2e3632));
                for (int i = 0; i < 4; i++) {
                    double a = g.w() * (0.15 + 0.23 * i), b = g.h() * 0.55;
                    g.disc(a, b, 0.75, Kit.rgb(0x111111));
                    g.disc(a, b, 0.62, Kit.rgb(0xeae6d6));
                    g.line(a, b, a + 0.45, b + 0.3, Kit.rgb(0xb02020), 1);
                }
                g.rect(g.w() * 0.1, g.h() * 0.12, g.w() * 0.9, g.h() * 0.25, Kit.rgb(0x1c1c1c));
                for (int i = 0; i < 6; i++) g.disc(g.w() * (0.15 + 0.14 * i), g.h() * 0.185, 0.18, i % 3 == 0 ? Kit.rgb(0x2ecc40) : Kit.rgb(0xe8c33a));
            }
        };
    }

    static Kit.Painter deck() {
        return g -> {
            g.fill(DECK);
            for (double a = 0; a < g.w(); a += 0.8) {
                for (double b = 0; b < g.h(); b += 0.8) {
                    boolean o = ((int) (a / 0.8) + (int) (b / 0.8)) % 2 == 0;
                    g.line(a + 0.15, b + (o ? 0.15 : 0.55), a + 0.55, b + (o ? 0.35 : 0.35), Kit.shade(DECK, 1.25), 1);
                }
            }
        };
    }

    static Kit.Painter frameSide() {
        return g -> {
            g.fill(BLACK);
            g.rect(0, g.h() - 0.4, g.w(), g.h(), Kit.shade(BLACK, 1.5));
            g.rivets(0.6, g.w() - 0.6, g.h() - 1.0, 1.6, BLACK);
            if (g.dir() == Kit.Dir.PZ || g.dir() == Kit.Dir.NZ) {
                double[] c = g.at(-1, 9.5, 0);
                g.text("ЧМЭ3-5094", c[0], c[1], 1.0, WHITE, true);
            }
        };
    }

    static Kit.Painter beam() {
        return g -> {
            g.fill(RED);
            if (g.dir() == Kit.Dir.PX || g.dir() == Kit.Dir.NX) {
                g.chevrons(new Rectangle2D.Double(0, 0.4, 3.2, g.h() - 0.8), YELLOW, BLACK, 0.8);
                g.chevrons(new Rectangle2D.Double(g.w() - 3.2, 0.4, 3.2, g.h() - 0.8), YELLOW, BLACK, 0.8);
                g.rect(g.w() / 2 - 2, 0.6, g.w() / 2 + 2, 3.2, Kit.shade(RED, 0.45));
            }
            g.rect(0, g.h() - 0.3, g.w(), g.h(), Kit.shade(RED, 1.25));
        };
    }

    static Kit.Painter metal(Color c) {
        return g -> {
            g.fill(c);
            g.rect(0, g.h() - Math.min(0.3, g.h() / 3), g.w(), g.h(), Kit.shade(c, 1.35));
        };
    }

    static Kit.Painter wheelFace() {
        return g -> {
            double a = g.w() / 2, b = g.h() / 2, r = Math.min(a, b);
            g.fill(Kit.rgb(0x1e1e1f));
            g.disc(a, b, r, Kit.shade(STEEL, 1.1));
            g.disc(a, b, r * 0.86, Kit.rgb(0x262728));
            g.ring(a, b, r * 0.8, WHITE, 2);
            g.disc(a, b, r * 0.34, Kit.rgb(0x353638));
            for (int i = 0; i < 6; i++) {
                double t = i * Math.PI / 3;
                g.disc(a + Math.cos(t) * r * 0.25, b + Math.sin(t) * r * 0.25, 0.14, STEEL);
                g.line(a + Math.cos(t) * r * 0.36, b + Math.sin(t) * r * 0.36, a + Math.cos(t) * r * 0.7, b + Math.sin(t) * r * 0.7, Kit.rgb(0x313234), 2);
            }
            g.disc(a, b, r * 0.12, WHITE);
            g.noAo();
        };
    }

    static Kit.Painter tread() {
        return g -> {
            g.fill(Kit.shade(STEEL, 1.15));
            g.rect(0, 0, g.w() * 0.25, g.h(), Kit.shade(STEEL, 0.8));
            g.noAo();
        };
    }

    static Kit.Painter spring() {
        return g -> {
            g.fill(Kit.rgb(0x2a2a2a));
            for (double a = 0; a < g.w(); a += 0.45) g.line(a, 0, a + 0.3, g.h(), Kit.rgb(0x575a5d), 1.5);
        };
    }

    static Kit.Painter axleCap() {
        return g -> {
            g.fill(WHITE);
            g.ring(g.w() / 2, g.h() / 2, Math.min(g.w(), g.h()) * 0.38, Kit.shade(WHITE, 0.7), 1);
            g.noAo();
        };
    }

    static Kit.Painter lens(Color c) {
        return g -> {
            g.fill(c);
            g.disc(g.w() * 0.4, g.h() * 0.6, Math.min(g.w(), g.h()) * 0.2, Color.WHITE);
            g.flat();
        };
    }

    // ------------------------------------------------------------------ parts
    static void underframe(Kit k) {
        Kit.Skin frame = d -> switch (d) { case PY -> deck(); case PZ, NZ -> frameSide(); case NY -> paint(Kit.shade(BLACK, 0.8)); default -> null; };
        k.box(-29, 7.8, -10.5, 29, DECK_Y, 10.5, frame);
        for (int s : new int[] {1, -1}) {
            double x0 = s * 29, x1 = s * 30.2;
            k.box(x0, 6.6, -10.5, x1, DECK_Y, 10.5, d -> d == Kit.Dir.PY ? deck() : beam());
            // SA-3 coupler: shank, head and knuckle
            k.box(s * 30.2, 7.5, -0.7, s * 31.7, 8.9, 0.7, Kit.all(metal(BLACK)), "shank");
            k.box(s * 31.7, 6.9, -1.5, s * 32.7, 9.5, 1.1, Kit.all(metal(Kit.shade(BLACK, 1.2))), "coupler");
            k.box(s * 32.7, 7.6, 0.3, s * 33.1, 8.8, 1.1, Kit.all(metal(Kit.shade(BLACK, 1.2))), "knuckle");
            // brake hoses
            for (double z : new double[] {3.2, -3.2}) {
                k.beam(Kit.v(s * 30.2, 8.6, z), Kit.v(s * 31.2, 7.0, z * 1.1), 0.45, metal(Kit.rgb(0x1b1b1b)), "hose");
                k.cylinder(0, 7.0, z * 1.1, 0.35, 0.35, s * 31.2, s * 31.7, 6, metal(STEEL), metal(STEEL), metal(STEEL), "hosehead");
            }
            // steps under the corners
            for (double z : new double[] {1, -1}) {
                double xa = s * 26.6, xb = s * 28.6;
                k.box(xa, 2.4, z * 10.05, s * 26.9, 7.8, z * 10.45, Kit.all(metal(YELLOW)), "stringer");
                k.box(s * 28.3, 2.4, z * 10.05, xb, 7.8, z * 10.45, Kit.all(metal(YELLOW)), "stringer");
                k.box(s * 26.9, 2.4, z * 9.0, s * 28.3, 2.8, z * 10.45, Kit.all(metal(Kit.rgb(0x48494b))), "rung");
                k.box(s * 26.9, 5.1, z * 9.0, s * 28.3, 5.5, z * 10.45, Kit.all(metal(Kit.rgb(0x48494b))), "rung");
            }
        }
        // fuel tank with rounded edges, filler and gauge
        double[][] tank = Kit.rounded(new double[][] {{-7, 3.4, 1.3}, {7, 3.4, 1.3}, {7, 7.8, 0}, {-7, 7.8, 0}}, 3);
        k.prism(0, -5.2, 5.2, tank, d -> d == Kit.Dir.PY ? null : g -> {
            g.fill(Kit.rgb(0x303234));
            if (g.dir() == Kit.Dir.PZ || g.dir() == Kit.Dir.NZ) {
                g.rect(0, g.h() * 0.55, g.w(), g.h() * 0.55 + 0.25, Kit.rgb(0x46494c));
                double[] c = g.at(2.5, 5.8, 0);
                g.rect(c[0] - 0.3, c[1] - 1.2, c[0] + 0.3, c[1] + 1.2, WHITE);
                g.rect(c[0] - 0.15, c[1] - 1.1, c[0] + 0.15, c[1] + 0.2, Kit.rgb(0x8a5a1a));
                double[] t = g.at(-1.5, 5.4, 0);
                g.text("ТОПЛИВО", t[0], t[1], 0.7, WHITE, true);
            }
        });
        for (double z : new double[] {7.0, -7.0}) k.cylinder(2, -3.5, 6.6, 0.6, z * 0.98, z + Math.signum(z) * 0.5, 8, metal(Kit.rgb(0x8a1f1f)), metal(Kit.rgb(0x8a1f1f)));
        // main air reservoirs
        for (double z : new double[] {8.6, -8.6}) {
            k.cylinder(0, 6.1, z, 1.15, 1.15, -4.6, 4.6, 10, metal(Kit.rgb(0x5f6366)), metal(Kit.rgb(0x5f6366)), metal(Kit.rgb(0x5f6366)), "reservoir");
            for (double x : new double[] {-3, 3}) k.box(x - 0.2, 7.2, z - 0.25, x + 0.2, 7.8, z + 0.25, Kit.all(metal(BLACK)), "strap");
        }
    }

    static void bogie(Kit k, double c) {
        int n = c > 0 ? 1 : 2;
        double[] axles = {c - 7.2, c, c + 7.2};
        for (int i = 0; i < 3; i++) {
            double ax = axles[i];
            k.part("wheels_" + n + "_" + i, "wheels", false, ax, 3.5, 0);
            for (double z : new double[] {1, -1}) {
                k.cylinder(2, ax, 3.5, 3.5, 3.5, z * 4.6, z * 5.8, 16, wheelFace(), wheelFace(), tread(), "wheel");
            }
            k.cylinder(2, ax, 3.5, 0.6, 0.6, -4.6, 4.6, 8, null, null, metal(Kit.rgb(0x3a3b3d)), "axle");
            k.part("body");
            for (double z : new double[] {1, -1}) {
                // axle box with white cover, coil spring and spring cap
                k.box(ax - 1.2, 2.3, z * 7.8, ax + 1.2, 4.7, z * 9.0, Kit.all(metal(Kit.rgb(0x333436))), "axlebox");
                k.cylinder(2, ax, 3.5, 0.8, 0.8, z * 8.9, z * 9.3, 10, axleCap(), axleCap(), metal(WHITE), "axlecap");
                k.cylinder(1, ax, z * 8.4, 0.7, 0.7, 4.7, 6.0, 8, null, null, spring(), "spring");
                k.box(ax - 1.4, 6.0, z * 7.8, ax + 1.4, 6.5, z * 9.0, Kit.all(metal(Kit.rgb(0x333436))), "springcap");
                // pedestal guides around the axle box
                for (double s : new double[] {-1, 1}) k.box(ax + s * 1.2, 2.0, z * 7.0, ax + s * 1.9, 5.8, z * 7.8, Kit.all(metal(BLACK)), "pedestal");
                // brake shoes on the outer side of each wheel
                if (i == 1) continue;
                double bx = ax + (i == 0 ? -1 : 1) * 3.95;
                k.box(bx - 0.25, 1.6, z * 4.7, bx + 0.25, 5.2, z * 5.7, Kit.all(metal(Kit.rgb(0x3e3324))), "shoe");
            }
        }
        for (double z : new double[] {1, -1}) {
            // side frame: top chord and lower tie bar
            k.box(c - 11, 5.8, z * 7.0, c + 11, 7.4, z * 7.8, Kit.all(metal(BLACK)), "chord");
            k.box(c - 9.5, 2.1, z * 7.1, c + 9.5, 2.6, z * 7.7, Kit.all(metal(BLACK)), "tie");
            // brake cylinders
            k.cylinder(0, 4.4, z * 7.4, 0.9, 0.9, c - 11.8, c - 10.4, 10, metal(Kit.rgb(0x404244)), metal(Kit.rgb(0x404244)), metal(Kit.rgb(0x404244)), "brakecyl");
            // sand pipes in front of the outer wheels
            for (double s : new double[] {-1, 1}) {
                double x = c + s * 11.35;
                k.beam(Kit.v(x, 7.6, z * 5.3), Kit.v(c + s * 11.1, 0.8, z * 5.3), 0.3, metal(Kit.rgb(0x2d2d2d)), "sand");
            }
        }
        k.box(c - 1.6, 5.2, -4.4, c + 1.6, 7.7, 4.4, Kit.all(metal(BLACK)), "bolster");
        for (double s : new double[] {-1, 1}) k.box(c + s * 10.4, 5.4, -7.0, c + s * 11.0, 7.0, 7.0, Kit.all(metal(BLACK)), "endbeam");
    }

    static double[][] hoodProfile() {
        return Kit.rounded(new double[][] {{-6.5, DECK_Y, 0}, {6.5, DECK_Y, 0}, {6.5, HOOD_TOP, 1.8}, {-6.5, HOOD_TOP, 1.8}}, 3);
    }

    static void hood(Kit k, double x0, double x1, boolean longHood) {
        String name = longHood ? "long" : "short";
        Kit.Painter p = body(name);
        // the end against the cab is closed too: it shows through the cab's windows
        k.prism(0, x0, x1, hoodProfile(), d -> d == Kit.Dir.NY ? null : (longHood ? d == Kit.Dir.NX : d == Kit.Dir.PX) ? metal(Kit.shade(GREEN, 0.6)) : p);
        double end = longHood ? x1 : x0, s = longHood ? 1 : -1;
        // headlight with visor
        k.cylinder(0, 22.6, 0, 1.45, 1.45, end - s * 0.1, end + s * 1.1, 12, metal(Kit.shade(GREEN, 0.8)), metal(Kit.shade(GREEN, 0.8)), metal(Kit.shade(GREEN, 0.8)), "lamp");
        k.box(end, 24.0, -1.7, end + s * 1.6, 24.3, 1.7, Kit.all(metal(Kit.shade(GREEN, 0.75))), "visor");
        // grab handles beside the lamp
        for (double z : new double[] {-4.2, 4.2}) {
            k.box(end, 16.5, z - 0.15, end + s * 0.55, 16.8, z + 0.15, Kit.all(metal(YELLOW)), "grab");
            k.box(end, 21.0, z - 0.15, end + s * 0.55, 21.3, z + 0.15, Kit.all(metal(YELLOW)), "grab");
            k.box(end + s * 0.35, 16.45, z - 0.13, end + s * 0.65, 21.35, z + 0.13, Kit.all(metal(YELLOW)), "grabbar");
        }
        if (longHood) {
            // radiator fan, exhaust stack, sand box lids
            k.cylinder(1, 23.4, 0, 3.0, 3.0, HOOD_TOP, HOOD_TOP + 0.45, 16, null, g -> {
                double a = g.w() / 2, b = g.h() / 2, r = Math.min(a, b);
                g.fill(Kit.rgb(0x1e1f20));
                g.disc(a, b, r, Kit.rgb(0x2a2b2d));
                for (double q = r * 0.2; q < r; q += 0.4) g.ring(a, b, q, Kit.rgb(0x5c5f62), 1);
                for (int i = 0; i < 8; i++) {
                    double t = i * Math.PI / 4;
                    g.line(a, b, a + Math.cos(t) * r, b + Math.sin(t) * r, Kit.rgb(0x5c5f62), 1.5);
                }
                g.ring(a, b, r - 0.15, Kit.shade(GREEN, 0.7), 2);
            }, metal(Kit.shade(GREEN, 0.85)), null);
            k.cylinder(1, 11.0, 1.6, 0.95, 0.95, HOOD_TOP, HOOD_TOP + 1.7, 10, null, g -> {
                g.fill(Kit.rgb(0x111111));
                g.ring(g.w() / 2, g.h() / 2, 0.8, Kit.rgb(0x3a3a3a), 2);
            }, metal(Kit.rgb(0x2c2c2c)), null);
            k.cylinder(1, 11.0, 1.6, 1.15, 1.15, HOOD_TOP + 1.7, HOOD_TOP + 1.95, 10, metal(Kit.rgb(0x2c2c2c)), g -> {
                g.fill(Kit.rgb(0x0d0d0d));
                g.ring(g.w() / 2, g.h() / 2, 0.95, Kit.rgb(0x3a3a3a), 2);
            }, metal(Kit.rgb(0x2c2c2c)), null);
        }
        for (double z : new double[] {-3.6, 3.6}) {
            double x = longHood ? 26.2 : -25.2;
            k.box(x - 0.8, HOOD_TOP, z - 0.8, x + 0.8, HOOD_TOP + 0.35, z + 0.8, Kit.all(metal(Kit.shade(GREEN, 0.9))), "sandlid");
        }
    }

    static void cab(Kit k) {
        double[][] profile = {{-10, DECK_Y}, {10, DECK_Y}, {10, 30.4}, {9.1, 32.2}, {7.4, 33.2}, {4.8, 33.7}, {-4.8, 33.7}, {-7.4, 33.2}, {-9.1, 32.2}, {-10, 30.4}};
        Kit.Painter p = body("cab");
        Kit.Painter in = cabInside();
        k.shell(0, CAB_X0, CAB_X1, profile, 0.35, d -> d == Kit.Dir.NY ? null : p, d -> in);
        // line the window cut-outs (see cabWindows) through the double skin
        Kit.Painter rubber = metal(Kit.rgb(0x262626));
        for (int s : new int[] {1, -1}) {
            for (double[] w : new double[][] {{-8.6, -4.4}, {-4.0, 0.6}}) k.windowReveal(2, s * 10, -s, w[0], w[1], 22.4, 29.6, 0.35, true, rubber);
            for (double[] end : new double[][] {{CAB_X0, 1}, {CAB_X1, -1}}) {
                k.windowReveal(0, end[0], (int) end[1], 23.0, 28.8, s * 7.4, s * 9.1, 0.35, true, rubber);
                k.windowReveal(0, end[0], (int) end[1], 24.2, 31.4, s * 0.5, s * 6.2, 0.35, true, rubber);
            }
        }
        // interior: the driving desk at the front wall, two crew seats
        double floor = DECK_Y + 0.35;
        for (int s : new int[] {1}) {
            double wall = (s > 0 ? CAB_X1 : CAB_X0) - s * 0.35;
            double[][] deskProfile = {{wall - s * 2.4, floor}, {wall, floor}, {wall, floor + 6.6}, {wall - s * 2.2, floor + 5.3}};
            if (s < 0) deskProfile = new double[][] {deskProfile[1], deskProfile[0], deskProfile[3], deskProfile[2]};
            k.prism(2, -6.5, 6.5, deskProfile, d -> d == Kit.Dir.NY ? null : desk());
            // controller and brake handles on the desk
            k.beam(Kit.v(wall - s * 1.6, floor + 5.8, -2.5), Kit.v(wall - s * 2.0, floor + 7.2, -2.5), 0.22, metal(Kit.rgb(0x222222)), "lever");
            k.box(wall - s * 2.2, floor + 7.1, -2.75, wall - s * 1.8, floor + 7.5, -2.25, Kit.all(metal(RED)), "knob");
            k.beam(Kit.v(wall - s * 1.6, floor + 5.8, 2.5), Kit.v(wall - s * 2.1, floor + 6.9, 3.0), 0.22, metal(Kit.rgb(0x222222)), "lever");
            k.box(wall - s * 2.3, floor + 6.8, 2.8, wall - s * 1.9, floor + 7.2, 3.2, Kit.all(metal(Kit.rgb(0x111111))), "knob");
        }
        // crew seats: low, because a sitting player's eye is about 14 model px over the seat and the head 17;
        // pushed back to the rear wall so the legs, stretched forward, end under the desk
        Kit.Painter seat = g -> {
            g.fill(Kit.rgb(0x6b3a2a));
            if (g.s.normal[1] > 0.5) {
                for (double a = 0.8; a < g.w(); a += 1.4) g.rect(a, 0.3, a + 0.15, g.h() - 0.3, Kit.rgb(0x55291c));
            }
            g.rect(0, g.h() - 0.3, g.w(), g.h(), Kit.rgb(0x8a5040));
        };
        Kit.Painter frame = metal(Kit.rgb(0x2b2b2b));
        for (double z : new double[] {-4.6, 4.6}) {
            k.box(-7.4, floor, z - 1.0, -5.4, floor + 1.9, z + 1.0, Kit.all(frame), "seatpost");
            k.box(-8.4, floor + 1.9, z - 3.1, -4.4, floor + 2.85, z + 3.1, Kit.all(seat), "seat");
            k.box(-9.2, floor + 1.9, z - 3.1, -8.4, floor + 9.5, z + 3.1, Kit.all(seat), "seatback");
            for (double s : new double[] {-1, 1}) k.box(-8.4, floor + 4.6, z + s * 3.1, -5.0, floor + 5.1, z + s * 2.6, Kit.all(frame), "armrest");
        }
        for (int s : new int[] {1, -1}) {
            double x = s > 0 ? CAB_X1 : CAB_X0;
            // sun visors over the end windows, wipers
            for (double z : new double[] {-3.35, 3.35}) {
                k.box(x, 31.5, z - 2.9, x + s * 0.9, 31.75, z + 2.9, Kit.all(metal(Kit.shade(GREEN, 0.8))), "sunvisor");
                k.beam(Kit.v(x + s * 0.12, 26.6, z - 1.5), Kit.v(x + s * 0.12, 29.4, z + 0.2), 0.18, metal(Kit.rgb(0x151515)), "wiper");
            }
            // horns on the roof
            k.cylinder(0, 34.25, s * 2.0, 0.3, 0.75, s * -1.0, s * 2.2, 8, metal(BLACK), g -> g.fill(Kit.rgb(0x0b0b0b)), metal(Kit.rgb(0x9a9ea2)), "horn");
        }
        k.box(-1.5, 33.7, -2.4, -0.5, 34.0, 2.4, Kit.all(metal(BLACK)), "hornbase");
        // roof hatch and aerial
        k.box(-8.2, 33.7, -2.0, -3.8, 34.1, 2.0, Kit.all(metal(Kit.shade(ROOF, 0.92))), "hatch");
        k.cylinder(1, -6.0, -4.0, 0.12, 0.12, 33.6, 36.0, 6, null, metal(Kit.rgb(0x222222)), metal(Kit.rgb(0x222222)), null);
        // rain gutters along the roof edge
        for (double z : new double[] {1, -1}) k.box(CAB_X0 - 0.15, 30.3, z * 10.0, CAB_X1 + 0.15, 30.6, z * 10.25, Kit.all(metal(Kit.shade(GREEN, 0.8))), "gutter");
        // cab side handrails by the doors
        for (double x : new double[] {CAB_X1 + 0.5, CAB_X0 - 0.5}) {
            for (double z : new double[] {1, -1}) k.box(x - 0.15, 13.0, z * 9.9, x + 0.15, 28.0, z * 10.25, Kit.all(metal(YELLOW)), "cabgrab");
        }
    }

    static void post(Kit k, double x, double z) {
        k.box(x - 0.18, DECK_Y, z - 0.18, x + 0.18, 18.0, z + 0.18, Kit.all(metal(YELLOW)), "post");
    }

    static void rails(Kit k) {
        double top0 = 17.6, top1 = 18.1;
        for (double s : new double[] {1, -1}) {
            double z = s * 10.25;
            // along the long hood
            for (double x : new double[] {3.6, 9.6, 15.6, 21.6, 27.4}) post(k, x, z);
            k.box(3.4, top0, z - 0.22, 27.6, top1, z + 0.22, Kit.all(metal(YELLOW)), "toprail");
            k.box(3.4, 14.6, z - 0.15, 27.6, 14.95, z + 0.15, Kit.all(metal(YELLOW)), "midrail");
            // along the short hood
            for (double x : new double[] {-28.6, -22.6, -16.6, -10.6}) post(k, x, z);
            k.box(-28.8, top0, z - 0.22, -10.4, top1, z + 0.22, Kit.all(metal(YELLOW)), "toprail");
            k.box(-28.8, 14.6, z - 0.15, -10.4, 14.95, z + 0.15, Kit.all(metal(YELLOW)), "midrail");
        }
        // end railing across the front platform (with an opening in the middle) and the rear platform
        for (double x : new double[] {28.7, -28.75}) {
            for (double s : new double[] {1, -1}) {
                if (x > 0) post(k, x, s * 10.25);
                post(k, x, s * 4.2);
                k.box(x - 0.2, top0 + 0.02, s * 4.0, x + 0.2, top1 - 0.02, s * 10.45, Kit.all(metal(YELLOW)), "endrail");
                k.box(x - 0.16, 14.62, s * 4.0, x + 0.16, 14.93, s * 10.45, Kit.all(metal(YELLOW)), "endmid");
            }
        }
    }

    static void lights(Kit k) {
        // lamps the headlight switch works, by end (see VehicleModel.lampLit)
        k.part("lamp_head_nx", "body", true, 0, 0, 0);
        k.cylinder(0, 22.6, 0, 1.15, 1.15, SHORT_X0 - 1.2, SHORT_X0 - 1.1, 12, lens(Kit.rgb(0xfff3c4)), null, null, null);
        k.part("lamp_tail_nx", "body", true, 0, 0, 0);
        for (double z : new double[] {7.6, -7.6}) k.cylinder(0, 9.6, z, 0.65, 0.65, -30.8, -30.75, 10, lens(Kit.rgb(0xd42a1f)), null, metal(BLACK), null);
        k.part("lamp_head_px", "body", true, 0, 0, 0);
        k.cylinder(0, 22.6, 0, 1.15, 1.15, LONG_X1 + 1.1, LONG_X1 + 1.2, 12, null, lens(Kit.rgb(0xfff3c4)), null, null);
        for (double z : new double[] {7.6, -7.6}) {
            k.cylinder(0, 9.6, z, 0.65, 0.65, 30.2, 30.75, 10, null, lens(Kit.rgb(0xfff8e0)), null, null);
        }
        k.part("body");
        for (double z : new double[] {7.6, -7.6}) {
            k.cylinder(0, 9.6, z, 0.65, 0.65, -30.75, -30.2, 10, null, null, metal(BLACK), "tail");
            k.cylinder(0, 9.6, z, 0.85, 0.85, 30.2, 30.6, 10, metal(BLACK), metal(BLACK), metal(BLACK), "lampring");
        }
    }
}
