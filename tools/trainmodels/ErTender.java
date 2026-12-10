import java.awt.Color;
import java.awt.geom.Rectangle2D;
import java.nio.file.Path;
import java.util.Locale;

/**
 * The Эр's four-axle tender: a riveted water tank on two bogies with the coal space over its front
 * half. The front (to the engine) is -x. The coal heap sinks as the fuel slots empty: it is a cargo
 * part (see VehicleModel.CargoStage) moved down by the number of filled fuel slots, and hidden when
 * the tender carries none.
 */
public class ErTender {
    static final Color BLACK = Er.BLACK, RED = Er.RED, WHITE = Er.WHITE, STEEL = Er.STEEL, COAL = Kit.rgb(0x18181a);

    static final double DECK = 9.5, TANK_TOP = 20.0, RIM = 25.4, X0 = -21.6, X1 = 25.0, BUNKER_X1 = 11.8, W = 10.0;
    static final double WHEEL_R = 3.3, AXLE_Y = 3.3;
    /** Fuel slots a tender has, and how far the heap sinks between a full tender and the last slot. */
    static final int SLOTS = 15;
    static final double SINK = 4.6;

    public static void main(String[] args) throws Exception {
        Kit k = new Kit(5);
        Path root = Path.of(args.length > 0 ? args[0] : "../../src/main/resources/assets/tc");
        build(k);
        System.out.println("overlaps: " + k.checkOverlaps());
        k.bake(1024);
        k.write(root.resolve("vehicle_models/tender_er_ussr.json"), root.resolve("textures/ported/tenderer_ussr.png"));
        System.out.println("tender_er_ussr: " + k.atlasW + "x" + k.atlasH + ", sheets " + k.sheets.size());
    }

    static void build(Kit k) {
        underframe(k);
        for (double c : new double[] {-13.5, 15.0}) bogie(k, c, c < 0 ? 1 : 2);
        tank(k);
        coal(k);
    }

    static Kit.Painter metal(Color c) { return Chme3.metal(c); }

    static Kit.Painter tankSide() {
        return g -> {
            g.fill(BLACK);
            g.rect(0, g.h() - 0.35, g.w(), g.h(), Kit.shade(BLACK, 1.5));
            // riveted seams
            for (double b = 1.2; b < g.h(); b += 3.6) g.rivets(0.6, g.w() - 0.6, b, 1.4, BLACK);
            Kit.Dir d = g.dir();
            if ((d == Kit.Dir.PZ || d == Kit.Dir.NZ) && g.h() > 8) {
                double[] c = g.at(4, 15.4, 0);
                g.text("Эр 774-38", c[0], c[1], 1.6, WHITE, true);
                g.rect(g.w(-99, DECK + 0.2, -99, 99, DECK + 0.8, 99), RED);
            }
            if (d == Kit.Dir.PX && g.h() > 8) {
                // ladder rails painted on the back, with the water level gauge
                double[] c = g.at(X1, 14, 0);
                g.rect(c[0] - 4.5, c[1] - 3.5, c[0] - 3.8, c[1] + 4.5, Kit.rgb(0x2e2f32));
                g.text("ЛЮК", c[0] + 2.5, c[1] + 4, 0.8, WHITE, true);
            }
        };
    }

    static Kit.Painter coalTop() {
        return g -> {
            // lumps of coal: near-black with a glint of light on their tops and a shadow under them
            g.fill(Kit.rgb(0x0e0e10));
            java.util.Random r = new java.util.Random(7);
            for (int i = 0; i < (int) (g.w() * g.h() * 0.9); i++) {
                double a = r.nextDouble() * g.w(), b = r.nextDouble() * g.h(), s = 0.45 + r.nextDouble() * 0.7;
                g.rect(a, b, a + s, b + s, Kit.rgb(0x050506));
                g.rect(a, b, a + s - 0.18, b + s - 0.18, Kit.shade(Kit.rgb(0x1a1b1f), 0.8 + r.nextDouble() * 0.6));
                if (r.nextInt(4) == 0) g.rect(a + 0.1, b + 0.1, a + 0.3, b + 0.25, Kit.rgb(0x5a6070));
            }
            g.noAo();
        };
    }

    /** A red disc wheel with a white tyre line, as the engine's. */
    static Kit.Painter wheel() {
        return g -> {
            double a = g.w() / 2, b = g.h() / 2, r = Math.min(a, b);
            g.fill(Kit.rgb(0x1a1a1b));
            g.disc(a, b, r, Kit.shade(STEEL, 1.05));
            g.disc(a, b, r * 0.88, WHITE);
            g.disc(a, b, r * 0.8, RED);
            g.ring(a, b, r * 0.55, Er.DARK_RED, 1);
            g.disc(a, b, r * 0.3, Er.DARK_RED);
            g.disc(a, b, r * 0.14, WHITE);
            g.noAo();
        };
    }

    // ------------------------------------------------------------------ parts
    static void underframe(Kit k) {
        k.box(-25.6, 7.0, -W + 0.2, 25.6, DECK, W - 0.2, d -> switch (d) {
            case PY, NY -> metal(Kit.shade(BLACK, 0.8));
            default -> Er.redFrame();
        }, "sole");
        // drawbar to the engine at the front, buffer beam and coupler at the back
        k.box(-27.2, 7.6, -1.0, -25.6, 9.0, 1.0, Kit.all(metal(BLACK)), "drawbar");
        k.box(25.6, 6.4, -W, 27.0, DECK, W, Kit.all(Er.redFrame()), "beam");
        k.box(27.0, 7.5, -0.7, 28.2, 8.9, 0.7, Kit.all(metal(BLACK)), "shank");
        k.box(28.2, 6.9, -1.5, 29.0, 9.5, 1.1, Kit.all(metal(Kit.shade(BLACK, 1.3))), "coupler");
        for (double z : new double[] {3.2, -3.2}) k.beam(Kit.v(27.0, 9.0, z), Kit.v(28.0, 7.2, z * 1.1), 0.45, metal(Kit.rgb(0x1b1b1b)), "hose");
        // footplate at the front, level with the engine's cab floor
        k.box(-25.6, DECK, -W, X0, DECK + 0.6, W, d -> d == Kit.Dir.NY ? metal(Kit.shade(BLACK, 0.8)) : Er.board(), "footplate");
        // brake cylinder and reservoir between the bogies
        k.cylinder(0, 5.6, 0, 1.3, 1.3, -4, 4, 12, metal(Kit.rgb(0x2c2d30)), metal(Kit.rgb(0x2c2d30)), metal(Kit.rgb(0x2c2d30)), "reservoir");
        for (double x : new double[] {-2.8, 2.8}) k.box(x - 0.25, 6.9, -1.4, x + 0.25, 7.0, 1.4, Kit.all(metal(BLACK)), "strap");
        // steps at the four corners
        for (int s : new int[] {1, -1}) {
            for (double x : new double[] {-25.2, 24.0}) {
                k.box(x, 2.6, s * (W + 0.1), x + 0.3, DECK, s * (W + 0.45), Kit.all(metal(BLACK)), "stringer");
                k.box(x + 1.1, 2.6, s * (W + 0.1), x + 1.4, DECK, s * (W + 0.45), Kit.all(metal(BLACK)), "stringer");
                k.box(x + 0.3, 2.6, s * (W - 0.8), x + 1.1, 3.0, s * (W + 0.45), Kit.all(metal(Kit.rgb(0x48494b))), "rung");
                k.box(x + 0.3, 5.6, s * (W - 0.8), x + 1.1, 6.0, s * (W + 0.45), Kit.all(metal(Kit.rgb(0x48494b))), "rung");
            }
        }
    }

    static void bogie(Kit k, double c, int n) {
        double[] axles = {c - 3.8, c + 3.8};
        for (int i = 0; i < 2; i++) {
            double ax = axles[i];
            k.part("wheels_" + n + "_" + i, "wheels", false, ax, AXLE_Y, 0);
            for (int s : new int[] {1, -1}) k.cylinder(2, ax, AXLE_Y, WHEEL_R, WHEEL_R, s * 4.6, s * 5.8, 16, wheel(), wheel(), Chme3.tread(), "wheel");
            k.cylinder(2, ax, AXLE_Y, 0.6, 0.6, -4.6, 4.6, 8, null, null, metal(Kit.rgb(0x3a3b3d)), "axle");
            k.part("body");
            for (int s : new int[] {1, -1}) {
                k.box(ax - 1.1, AXLE_Y - 1.1, s * 6.0, ax + 1.1, AXLE_Y + 1.3, s * 7.4, Kit.all(metal(Kit.rgb(0x333436))), "axlebox");
                k.cylinder(2, ax, AXLE_Y, 0.7, 0.7, Math.min(s * 7.4, s * 7.7), Math.max(s * 7.4, s * 7.7), 10, Chme3.axleCap(), Chme3.axleCap(), metal(WHITE), "axlecap");
            }
        }
        // diamond side frames: top chord over the boxes, arch bars down to them, the bolster spring between
        for (int s : new int[] {1, -1}) {
            k.box(c - 6.2, 5.6, s * 6.2, c + 6.2, 6.4, s * 7.2, Kit.all(metal(BLACK)), "chord");
            k.box(c - 1.6, 1.6, s * 6.2, c + 1.6, 2.2, s * 7.2, Kit.all(metal(BLACK)), "tie");
            for (int e : new int[] {-1, 1}) k.beam(Kit.v(c + e * 1.6, 1.9, s * 6.7), Kit.v(axles[e < 0 ? 0 : 1] - e * 1.2, AXLE_Y - 1.0, s * 6.7), 0.6, metal(BLACK), "arch");
            k.box(c - 1.5, 2.2, s * 6.3, c + 1.5, 5.6, s * 7.1, Kit.all(Chme3.spring()), "bolsterspring");
        }
        k.box(c - 1.4, 5.4, -6.2, c + 1.4, 7.0, 6.2, Kit.all(metal(BLACK)), "bolster");
    }

    static void tank(Kit k) {
        // the water tank: closed, its top the floor of the coal space at the front
        k.box(X0, DECK, -W, X1, TANK_TOP, W, d -> d == Kit.Dir.NY ? metal(Kit.shade(BLACK, 0.8)) : d == Kit.Dir.PY ? metal(Kit.rgb(0x2a2b2d)) : tankSide(), "tank");
        // coal space: raised side boards, the back board, and the front bulkhead with its chute
        for (int s : new int[] {1, -1}) {
            k.box(X0, TANK_TOP, s * (W - 0.5), BUNKER_X1, RIM, s * W, Kit.all(tankSide()), "coalboard");
            k.box(X0 - 0.2, RIM, s * (W - 0.7), BUNKER_X1 + 0.2, RIM + 0.4, s * (W + 0.2), Kit.all(metal(BLACK)), "coping");
        }
        k.box(BUNKER_X1 - 0.5, TANK_TOP, -W + 0.5, BUNKER_X1, RIM, W - 0.5, Kit.all(tankSide()), "coalback");
        k.box(X0, TANK_TOP, -W + 0.5, X0 + 0.5, TANK_TOP + 2.6, W - 0.5, Kit.all(tankSide()), "chute");
        // tool lockers on the front corners
        for (int s : new int[] {1, -1}) {
            k.box(X0 - 2.8, DECK + 0.6, s * 6.0, X0, 17.6, s * (W - 0.2), d -> d == Kit.Dir.NY ? metal(BLACK) : g -> {
                g.fill(BLACK);
                g.panel(new Rectangle2D.Double(0.4, 0.4, g.w() - 0.8, g.h() - 0.8), BLACK);
                if (g.dir() == Kit.Dir.NX) g.rect(g.w() / 2 - 0.15, g.h() * 0.5, g.w() / 2 + 0.15, g.h() * 0.5 + 1, STEEL);
            }, "locker");
        }
        // the back of the tank: filler hatch, ladder, handrails
        k.cylinder(1, 19.0, 0, 2.2, 2.2, TANK_TOP, TANK_TOP + 0.9, 14, null, g -> {
            g.fill(Kit.rgb(0x2a2b2d));
            g.ring(g.w() / 2, g.h() / 2, 1.8, Kit.rgb(0x46484b), 2);
            g.rect(g.w() / 2 - 1.2, g.h() / 2 - 0.15, g.w() / 2 + 1.2, g.h() / 2 + 0.15, Kit.rgb(0x46484b));
        }, metal(BLACK), "hatch");
        for (double z : new double[] {-2.4, 2.4}) {
            k.box(X1, 10.5, z - 0.2, X1 + 0.6, TANK_TOP + 1.6, z + 0.2, Kit.all(metal(STEEL)), "ladder");
        }
        for (double y = 11.5; y < TANK_TOP; y += 2.2) k.box(X1 + 0.15, y, -2.4, X1 + 0.5, y + 0.3, 2.4, Kit.all(metal(STEEL)), "rung");
        for (int s : new int[] {1, -1}) {
            for (double x : new double[] {X0 - 0.6, X1 + 0.3}) k.box(x, DECK + 1.0, s * (W + 0.05), x + 0.3, TANK_TOP - 0.5, s * (W + 0.35), Kit.all(metal(STEEL)), "grab");
        }
        // the tender's lamp brackets at the back
        for (double z : new double[] {7.6, -7.6}) k.cylinder(0, 17.6, z, 0.8, 0.8, X1, X1 + 0.6, 10, null, Chme3.lens(Kit.rgb(0xd42a1f)), metal(BLACK), "taillamp");
    }

    static void coal(Kit k) {
        // one heap, drawn at the level for the number of filled fuel slots
        Kit.Part heap = k.part("coal", "body", false, 0, 0, 0);
        double step = SINK / (SLOTS - 1) / 16.0, base = -SINK / 16.0;
        heap.cargo = String.format(Locale.ROOT, "[[1,%d,[1,0,0,0,0,1,0,0,0,0,1,0,0,%s,0,1],[0,0,0,0,0,0,0,0,0,0,0,0,0,%s,0,0]]]", SLOTS, Json.num(base), Json.num(step));
        double x0 = X0 + 0.5, x1 = BUNKER_X1 - 0.5, z = W - 0.5, top = RIM - 0.6;
        k.box(x0, TANK_TOP - SINK + 0.4, -z, x1, top, z, d -> d == Kit.Dir.PY ? coalTop() : d == Kit.Dir.NY ? null : g -> g.fill(COAL), "heapbox");
        // the heaped crown above the boards: two ridges, with loose lumps lying about
        double[][] crown = {{x0 + 0.6, top}, {x1 - 0.6, top}, {x1 - 4.0, top + 1.5}, {x0 + 4.0, top + 1.5}};
        k.prism(2, -z + 0.8, z - 0.8, crown, d -> d == Kit.Dir.NY ? null : coalTop());
        double[][] ridge = {{x0 + 4.4, top + 1.5}, {x1 - 4.4, top + 1.5}, {x1 - 7.5, top + 2.6}, {x0 + 7.5, top + 2.6}};
        k.prism(2, -z + 3.0, z - 3.0, ridge, d -> d == Kit.Dir.NY ? null : coalTop());
        java.util.Random r = new java.util.Random(11);
        for (int i = 0; i < 26; i++) {
            double s = 0.8 + r.nextDouble() * 0.9, h = s * (0.5 + r.nextDouble() * 0.4);
            double lx, lz, ly;
            if (i % 2 == 0) { lx = x0 + 0.3 + r.nextDouble() * (x1 - x0 - 0.6 - s); lz = (r.nextBoolean() ? 1 : -1) * (z - 0.4 - s - r.nextDouble() * 0.8); ly = top; }
            else { lx = x0 + 4.6 + r.nextDouble() * (x1 - x0 - 9.2 - s); lz = -z + 3.2 + r.nextDouble() * (2 * z - 6.4 - s); ly = top + 1.5 - h * 0.4; }
            if (i % 2 == 0 && lz < 0) lz = -lz - s;
            if (i % 2 == 0 && r.nextBoolean()) lz = -lz - s;
            k.box(lx, ly - 0.2, lz, lx + s, ly + h, lz + s * (0.7 + r.nextDouble() * 0.3), d -> d == Kit.Dir.NY ? null : coalTop(), "lump");
        }
        k.part("body");
    }
}
