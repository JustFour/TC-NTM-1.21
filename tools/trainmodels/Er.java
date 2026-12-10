import java.awt.Color;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Эр, the Soviet 0-5-0 freight engine. The smokebox leads at -x, the cab is at +x; the footprint,
 * chimney and cab of the old model are kept so the bounds, smoke and seat stay where they were.
 *
 * <p>The motion is live (see VehicleModel.Crank): the coupling rods ride the crank pins, the main rod
 * joins the middle axle's pin to the crosshead, and the crosshead and piston rod slide in the guides.
 * The right side (-z) leads the left by a quarter turn.
 */
public class Er {
    static final Color BLACK = Kit.rgb(0x1f2022), SMOKEBOX = Kit.rgb(0x2b2c2f), RED = Kit.rgb(0xa3261f), DARK_RED = Kit.rgb(0x7a1d18),
            WHITE = Kit.rgb(0xe9e7e0), STEEL = Kit.rgb(0x9aa0a6), BRASS = Kit.rgb(0xc8a24a), DECK = Kit.rgb(0x3a3b3e);

    static final double AXLE_Y = 4.4, WHEEL_R = 4.4, CRANK = 1.8, GUIDE_Y = 8.5, CYL_Z = 7.8, MAIN_LEN = 19.5;
    static final double[] AXLES = {-32, -23, -14, -5, 4};
    static final int MAIN_AXLE = 2;
    static final double BOARD_Y = 12.0, BOILER_Y = 19.6, BOILER_R = 5.9, SMOKEBOX_R = 6.2, CAB_X0 = 4, CAB_X1 = 20, FLOOR = 13.0;
    static final double FRONT = -50.5;

    public static void main(String[] args) throws Exception {
        Kit k = new Kit(5);
        Path root = Path.of(args.length > 0 ? args[0] : "../../src/main/resources/assets/tc");
        build(k);
        System.out.println("overlaps: " + k.checkOverlaps());
        k.bake(1024);
        k.write(root.resolve("vehicle_models/er_ussr.json"), root.resolve("textures/ported/locoer_ussr.png"));
        System.out.println("er_ussr: " + k.atlasW + "x" + k.atlasH + ", sheets " + k.sheets.size());
    }

    static void build(Kit k) {
        frame(k);
        wheels(k);
        motion(k);
        cylinders(k);
        boiler(k);
        cab(k);
        lights(k);
    }

    static Kit.Painter metal(Color c) { return Chme3.metal(c); }

    /** The angle of the crank pins on side z (+1 left, -1 right). */
    static double phase(int side) { return side > 0 ? 90 : 0; }

    static double pinX(double axle, int side) { return axle + CRANK * Math.cos(Math.toRadians(phase(side))); }

    static double pinY(int side) { return AXLE_Y + CRANK * Math.sin(Math.toRadians(phase(side))); }

    static String crank(String role, double axle, int side, boolean withLength) {
        return String.format(Locale.ROOT, "{\"role\":\"%s\",\"axleX\":%s,\"axleY\":%s,\"radius\":%s,\"phase\":%s%s}", role, Json.num(axle), Json.num(AXLE_Y), Json.num(CRANK), Json.num(phase(side)),
                withLength ? ",\"length\":" + Json.num(-MAIN_LEN) + ",\"guideY\":" + Json.num(GUIDE_Y) : "");
    }

    static double crossX(int side) {
        double dy = GUIDE_Y - pinY(side);
        return pinX(AXLES[MAIN_AXLE], side) - Math.sqrt(MAIN_LEN * MAIN_LEN - dy * dy);
    }

    // ------------------------------------------------------------------ painters
    static Kit.Painter redFrame() {
        return g -> {
            g.fill(RED);
            g.rect(0, g.h() - Math.min(0.35, g.h() / 3), g.w(), g.h(), Kit.shade(RED, 1.3));
            if (g.h() > 3 && g.w() > 3) g.rivets(0.6, g.w() - 0.6, g.h() - 0.9, 1.8, RED);
        };
    }

    static Kit.Painter board() {
        return g -> {
            if (g.s.normal[1] > 0.5) {
                g.fill(DECK);
                for (double a = 0; a < g.w(); a += 0.8) {
                    for (double b = 0; b < g.h(); b += 0.8) {
                        boolean o = ((int) (a / 0.8) + (int) (b / 0.8)) % 2 == 0;
                        g.line(a + 0.15, b + (o ? 0.15 : 0.55), a + 0.55, b + 0.35, Kit.shade(DECK, 1.3), 1);
                    }
                }
                return;
            }
            // the valance: black with a red lining stripe
            g.fill(BLACK);
            if (g.h() > 0.5) g.rect(0, g.h() * 0.3, g.w(), g.h() * 0.55, RED);
        };
    }

    static Kit.Painter wheel(int side) {
        return g -> {
            double a = g.w() / 2, b = g.h() / 2, r = Math.min(a, b);
            // the sheet runs along +x on the left face and -x on the right: mirror angles to match
            double mirror = g.dir() == Kit.Dir.NZ ? -1 : 1;
            double crank = Math.toRadians(phase(side));
            g.fill(Kit.rgb(0x1a1a1b));
            g.disc(a, b, r, Kit.shade(STEEL, 1.05));
            g.disc(a, b, r * 0.9, WHITE);
            g.disc(a, b, r * 0.82, RED);
            // counterweight opposite the crank pin
            Path2D.Double cw = new Path2D.Double();
            for (int i = 0; i <= 12; i++) {
                double t = crank + Math.PI - 0.95 + 1.9 * i / 12;
                double px = Math.cos(t) * mirror, py = Math.sin(t);
                if (i == 0) cw.moveTo(a + px * r * 0.8, b + py * r * 0.8);
                else cw.lineTo(a + px * r * 0.8, b + py * r * 0.8);
            }
            for (int i = 12; i >= 0; i--) {
                double t = crank + Math.PI - 0.7 + 1.4 * i / 12;
                cw.lineTo(a + Math.cos(t) * mirror * r * 0.38, b + Math.sin(t) * r * 0.38);
            }
            cw.closePath();
            // spokes under the counterweight
            for (int i = 0; i < 14; i++) {
                double t = i * Math.PI * 2 / 14;
                g.line(a + Math.cos(t) * r * 0.3, b + Math.sin(t) * r * 0.3, a + Math.cos(t) * r * 0.8, b + Math.sin(t) * r * 0.8, DARK_RED, 2.2);
            }
            g.shape(cw, Kit.shade(RED, 0.92));
            g.ring(a, b, r * 0.82, DARK_RED, 1);
            g.disc(a, b, r * 0.3, RED);
            g.ring(a, b, r * 0.3, DARK_RED, 1);
            g.disc(a, b, r * 0.13, WHITE);
            g.noAo();
        };
    }

    static Kit.Painter boilerSkin(double from, double[] bands) {
        return g -> {
            g.fill(BLACK);
            // a soft sheen along the top of the barrel
            g.rect(0, g.h() * 0.2, g.w(), g.h() * 0.3, Kit.shade(BLACK, 1.35));
            for (double x : bands) {
                double a = Math.abs(x - from);
                g.rect(a - 0.25, 0, a + 0.25, g.h(), Kit.rgb(0x55585c));
            }
            g.noise(0.05);
        };
    }

    static Kit.Painter smokeboxDoor() {
        return g -> {
            double a = g.w() / 2, b = g.h() / 2, r = Math.min(a, b);
            g.fill(SMOKEBOX);
            g.ring(a, b, r * 0.92, Kit.shade(SMOKEBOX, 1.5), 1.5);
            g.disc(a, b, r * 0.84, Kit.shade(SMOKEBOX, 1.1));
            // red star above the number plate
            Path2D.Double star = new Path2D.Double();
            for (int i = 0; i < 10; i++) {
                double t = Math.PI / 2 + i * Math.PI / 5, q = i % 2 == 0 ? r * 0.34 : r * 0.14;
                double px = a + Math.cos(t) * q, py = b + r * 0.25 + Math.sin(t) * q;
                if (i == 0) star.moveTo(px, py);
                else star.lineTo(px, py);
            }
            star.closePath();
            g.shape(star, Kit.rgb(0xd0271d));
            Rectangle2D plate = new Rectangle2D.Double(a - r * 0.5, b - r * 0.42, r, r * 0.3);
            g.rect(plate, BLACK);
            g.outline(plate, WHITE, 1);
            g.text("Эр 774-38", a, plate.getCenterY(), r * 0.15, WHITE, true);
            // dogs round the rim
            for (int i = 0; i < 8; i++) {
                double t = i * Math.PI / 4;
                g.disc(a + Math.cos(t) * r * 0.88, b + Math.sin(t) * r * 0.88, 0.25, Kit.shade(SMOKEBOX, 1.8));
            }
        };
    }

    // ------------------------------------------------------------------ frame and running gear
    static void frame(Kit k) {
        // bar frames between the wheels
        for (int s : new int[] {1, -1}) {
            k.box(FRONT, 4.2, s * 3.4, CAB_X1, 11.2, s * 4.4, d -> d == Kit.Dir.PZ || d == Kit.Dir.NZ || d == Kit.Dir.PY || d == Kit.Dir.NY ? redFrame() : metal(DARK_RED), "barframe");
        }
        // front buffer beam with an SA-3 coupler, rear drawbar
        k.box(FRONT - 2, 6.5, -10.5, FRONT, BOARD_Y, 10.5, Kit.all(redFrame()), "beam");
        k.box(FRONT - 3.4, 7.5, -0.7, FRONT - 2, 8.9, 0.7, Kit.all(metal(BLACK)), "shank");
        k.box(FRONT - 4.2, 6.9, -1.5, FRONT - 3.4, 9.5, 1.1, Kit.all(metal(Kit.shade(BLACK, 1.3))), "coupler");
        for (double z : new double[] {3.2, -3.2}) k.beam(Kit.v(FRONT - 2, 9.2, z), Kit.v(FRONT - 3.0, 7.4, z * 1.1), 0.45, metal(Kit.rgb(0x1b1b1b)), "hose");
        k.box(CAB_X1, 7.6, -6, CAB_X1 + 1.6, 12.0, 6, Kit.all(redFrame()), "drawplate");
        k.box(CAB_X1 + 1.6, 8.3, -1.0, CAB_X1 + 3.0, 9.7, 1.0, Kit.all(metal(BLACK)), "drawbar");
        // running boards along both sides, from the beam to the cab
        for (int s : new int[] {1, -1}) {
            k.box(FRONT, BOARD_Y, s * 6.4, CAB_X0, BOARD_Y + 0.6, s * 10.5, d -> d == Kit.Dir.NY ? metal(BLACK) : board(), "board");
            // brackets under the board
            for (double x : new double[] {-48.8, -27.5, -18.5, -9.5, -0.5}) {
                k.box(x - 0.3, BOARD_Y - 1.6, s * 4.4, x + 0.3, BOARD_Y, s * 9.8, Kit.all(metal(BLACK)), "bracket");
            }
        }
        // front platform between the boards, under the smokebox
        k.box(FRONT, BOARD_Y, -6.4, -46.5, BOARD_Y + 0.6, 6.4, d -> d == Kit.Dir.NY ? metal(BLACK) : board(), "platform");
        // cab floor and the firebox between the frames
        k.box(CAB_X0, BOARD_Y, -10.5, CAB_X1, BOARD_Y + 0.6, 10.5, d -> d == Kit.Dir.PY ? board() : redFrame(), "cabbase");
        // the boiler rests on the frames: a plate between them along the barrel, the firebox down between the
        // rear wheels; no daylight under the boiler
        k.box(-40.4, 11.2, -3.4, -12.1, BOILER_Y - BOILER_R + 0.9, 3.4, Kit.all(metal(Kit.rgb(0x1d1d1f))), "boilerbed");
        for (double x : new double[] {-33.5, -24.5, -15.5}) k.box(x - 0.6, 11.15, -4.38, x + 0.6, BOILER_Y - BOILER_R + 1.2, 4.38, Kit.all(metal(BLACK)), "cradle");
        k.box(-12, 5.6, -3.35, 3.9, BOILER_Y - 2, 3.35, d -> g -> { g.fill(Kit.rgb(0x222224)); g.rivets(0.6, g.w() - 0.6, g.h() - 0.6, 1.2, Kit.rgb(0x222224)); }, "firebox");
        // air reservoirs under the right board, air pump on the left
        k.cylinder(0, 10.2, -8.6, 1.15, 1.15, -20, -1, 10, metal(Kit.rgb(0x2c2d30)), metal(Kit.rgb(0x2c2d30)), metal(Kit.rgb(0x2c2d30)), "reservoir");
        k.cylinder(1, -24.5, 8.6, 1.25, 1.25, BOARD_Y + 0.6, BOARD_Y + 7.4, 10, null, metal(Kit.rgb(0x3a3b3e)), metal(Kit.rgb(0x2c2d30)), "pump");
        k.cylinder(1, -24.5, 8.6, 1.5, 1.5, BOARD_Y + 7.4, BOARD_Y + 8.0, 10, metal(Kit.rgb(0x3a3b3e)), metal(Kit.rgb(0x3a3b3e)), metal(Kit.rgb(0x3a3b3e)), "pumptop");
        // steps at the front corners and up to the cab
        for (int s : new int[] {1, -1}) {
            for (double x : new double[] {FRONT + 0.5, CAB_X1 - 1.6}) {
                k.box(x, 3.4, s * 10.1, x + 0.3, BOARD_Y, s * 10.45, Kit.all(metal(BLACK)), "stringer");
                k.box(x + 1.1, 3.4, s * 10.1, x + 1.4, BOARD_Y, s * 10.45, Kit.all(metal(BLACK)), "stringer");
                k.box(x + 0.3, 3.4, s * 9.2, x + 1.1, 3.8, s * 10.45, Kit.all(metal(Kit.rgb(0x48494b))), "rung");
                k.box(x + 0.3, 7.6, s * 9.2, x + 1.1, 8.0, s * 10.45, Kit.all(metal(Kit.rgb(0x48494b))), "rung");
            }
        }
    }

    static void wheels(Kit k) {
        for (int i = 0; i < AXLES.length; i++) {
            double ax = AXLES[i];
            k.part("wheels_" + i, "wheels", false, ax, AXLE_Y, 0);
            for (int s : new int[] {1, -1}) {
                k.cylinder(2, ax, AXLE_Y, WHEEL_R, WHEEL_R, s * 4.6, s * 5.8, 20, wheel(s), wheel(s), Chme3.tread(), "wheel" + s);
                // the crank pin on the outer face: longer on the main axle, where the main rod rides it
                double reach = i == MAIN_AXLE ? 7.8 : 6.9;
                k.cylinder(2, pinX(ax, s), pinY(s), 0.42, 0.42, s * 5.8, s * reach, 8, metal(STEEL), metal(STEEL), metal(STEEL), "pin");
            }
            k.cylinder(2, ax, AXLE_Y, 0.75, 0.75, -4.6, 4.6, 8, null, null, metal(Kit.rgb(0x3a3b3d)), "axle");
            k.part("body");
            for (int s : new int[] {1, -1}) {
                // axle box in the frame with its spring above, brake shoe behind the wheel
                k.box(ax - 1.1, AXLE_Y - 1.2, s * 2.6, ax + 1.1, AXLE_Y + 1.4, s * 3.4, Kit.all(metal(Kit.rgb(0x333436))), "axlebox");
                k.box(ax - 2.4, 9.4, s * 2.6, ax + 2.4, 10.2, s * 3.4, Kit.all(Chme3.spring()), "leaf");
            }
        }
        // sand pipes ahead of the leading wheels
        for (int s : new int[] {1, -1}) k.beam(Kit.v(-37.2, BOARD_Y, s * 5.3), Kit.v(-36.8, 1.0, s * 5.3), 0.3, metal(Kit.rgb(0x2d2d2d)), "sand");
    }

    static void motion(Kit k) {
        for (int s : new int[] {1, -1}) {
            String side = s > 0 ? "l" : "r";
            double py = pinY(s);
            // coupling rod over all five pins, with bosses
            k.part("rod_" + side, "body", false, 0, AXLE_Y, 0).crank = crank("rod", AXLES[MAIN_AXLE], s, false);
            double first = pinX(AXLES[0], s), last = pinX(AXLES[AXLES.length - 1], s);
            k.box(first, py - 0.45, s * 6.0, last, py + 0.45, s * 6.6, Kit.all(metal(Kit.rgb(0x6d7378))), "rodbar");
            for (double ax : AXLES) {
                double x = pinX(ax, s);
                k.box(x - 0.8, py - 0.8, s * 5.95, x + 0.8, py + 0.8, s * 6.65, Kit.all(metal(Kit.rgb(0x5c6267))), "boss");
            }
            // main rod from the middle pin to the crosshead
            double pin = pinX(AXLES[MAIN_AXLE], s), cross = crossX(s);
            k.part("mainrod_" + side, "body", false, pin, py, 0).crank = crank("main", AXLES[MAIN_AXLE], s, true);
            k.beam(Kit.v(pin, py, s * 7.2), Kit.v(cross, GUIDE_Y, s * 7.2), 0.7, metal(Kit.rgb(0x7c8288)), "mainrod");
            k.box(pin - 0.9, py - 0.9, s * 6.8, pin + 0.9, py + 0.9, s * 7.6, Kit.all(metal(Kit.rgb(0x5c6267))), "bigend");
            // crosshead and piston rod, sliding in the guides
            k.part("crosshead_" + side, "body", false, 0, GUIDE_Y, 0).crank = crank("slide", AXLES[MAIN_AXLE], s, true);
            k.box(cross - 1.0, GUIDE_Y - 1.0, s * 7.1, cross + 1.0, GUIDE_Y + 1.0, s * 8.5, Kit.all(metal(Kit.rgb(0x6d7378))), "crosshead");
            k.cylinder(0, GUIDE_Y, s * CYL_Z, 0.35, 0.35, -40.2, cross - 1.0, 8, null, metal(STEEL), metal(Kit.shade(STEEL, 1.1)), "pistonrod");
            k.part("body");
            // the guides the crosshead runs in, held by the motion bracket
            for (double y : new double[] {GUIDE_Y - 1.4, GUIDE_Y + 1.0}) {
                k.box(-39, y, s * 7.3, -29.6, y + 0.4, s * 8.3, Kit.all(metal(Kit.rgb(0x8a9096))), "guide");
            }
            k.box(-30.2, GUIDE_Y + 1.4, s * 4.4, -29.6, BOARD_Y, s * 8.3, Kit.all(metal(BLACK)), "motionbracket");
        }
    }

    static void cylinders(Kit k) {
        for (int s : new int[] {1, -1}) {
            k.cylinder(0, GUIDE_Y, s * CYL_Z, 2.3, 2.3, -47, -39, 16, metal(Kit.rgb(0x2a2b2e)), metal(Kit.rgb(0x2a2b2e)), g -> {
                g.fill(BLACK);
                g.rect(0, 0, 0.5, g.h(), Kit.rgb(0x4a4c50));
                g.rect(g.w() - 0.5, 0, g.w(), g.h(), Kit.rgb(0x4a4c50));
            }, "cyl");
            // steam chest above, drain cocks below
            k.box(-46.5, 10.6, s * 6.0, -39.5, BOARD_Y, s * 9.6, Kit.all(metal(Kit.shade(BLACK, 1.2))), "chest");
            k.box(-46.2, 5.4, s * 7.4, -45.6, 6.3, s * 8.2, Kit.all(metal(BRASS)), "cock");
            k.box(-40.4, 5.4, s * 7.4, -39.8, 6.3, s * 8.2, Kit.all(metal(BRASS)), "cock");
            // steam pipe from the smokebox down to the chest
            k.beam(Kit.v(-42.5, BOARD_Y + 0.6, s * 5.6), Kit.v(-43, 16.5, s * 4.6), 1.1, metal(BLACK), "steampipe");
        }
        // saddle carrying the smokebox
        k.box(-49.8, BOARD_Y + 0.6, -4.4, -40.5, BOILER_Y - SMOKEBOX_R + 1.0, 4.4, Kit.all(metal(SMOKEBOX)), "saddle");
    }

    // ------------------------------------------------------------------ boiler
    static void boiler(Kit k) {
        // smokebox with its door
        k.cylinder(0, BOILER_Y, 0, SMOKEBOX_R, SMOKEBOX_R, -50, -40, 24, smokeboxDoor(), metal(SMOKEBOX), g -> {
            g.fill(SMOKEBOX);
            g.rect(0, 0, g.w(), g.h(), Kit.shade(SMOKEBOX, 1.0));
            g.noise(0.06);
        }, "smokebox");
        k.cylinder(0, BOILER_Y, 0, SMOKEBOX_R * 0.88, SMOKEBOX_R * 0.88, -50.4, -50, 24, smokeboxDoor(), null, metal(SMOKEBOX), "door");
        // hinges and the door handle
        for (double y : new double[] {BOILER_Y + 2.6, BOILER_Y - 2.6}) k.box(-50.6, y - 0.3, -SMOKEBOX_R * 0.7, -50.3, y + 0.3, 0, Kit.all(metal(Kit.shade(SMOKEBOX, 1.6))), "hinge");
        k.cylinder(0, BOILER_Y, 0, 0.5, 0.5, -51.1, -50.4, 8, metal(STEEL), metal(STEEL), metal(STEEL), "handle");
        // the barrel, banded
        double[] bands = {-34, -26, -12, -4, 2};
        k.cylinder(0, BOILER_Y, 0, BOILER_R, BOILER_R, -40, CAB_X0, 24, metal(BLACK), null, boilerSkin(-40, bands), "barrel");
        // chimney, sand dome, steam dome, safety valves and whistle
        k.cylinder(1, -43.5, 0, 1.55, 1.55, BOILER_Y + 4.6, 35.6, 14, null, null, g -> { g.fill(BLACK); g.rect(0, g.h() * 0.2, g.w(), g.h() * 0.3, Kit.shade(BLACK, 1.4)); }, "chimney");
        k.cylinder(1, -43.5, 0, 1.95, 1.95, 35.6, 36.8, 14, metal(BLACK), g -> { g.fill(Kit.rgb(0x0c0c0c)); g.ring(g.w() / 2, g.h() / 2, 1.5, Kit.rgb(0x333333), 2); }, metal(BLACK), "lip");
        dome(k, -30, 2.3, 29.8);
        dome(k, -17, 2.7, 30.6);
        k.cylinder(1, -3.5, -0.9, 0.45, 0.45, BOILER_Y + 5.4, 28.4, 8, null, metal(BRASS), metal(BRASS), "valve");
        k.cylinder(1, -3.5, 0.9, 0.45, 0.45, BOILER_Y + 5.4, 28.4, 8, null, metal(BRASS), metal(BRASS), "valve");
        k.cylinder(1, -1.0, 0, 0.35, 0.35, BOILER_Y + 5.6, 29.6, 8, null, null, metal(BRASS), "whistle");
        k.cylinder(1, -1.0, 0, 0.6, 0.6, 29.6, 30.8, 8, metal(BRASS), metal(BRASS), metal(BRASS), "whistlebell");
        // handrails along the barrel on stanchions, a feed pipe below each
        for (int s : new int[] {1, -1}) {
            double z = s * (BOILER_R + 0.6);
            k.cylinder(0, BOILER_Y + 2.4, z, 0.16, 0.16, -48.5, CAB_X0 - 0.2, 6, metal(STEEL), metal(STEEL), metal(STEEL), "handrail");
            for (double x : new double[] {-47, -36, -24, -12, 0}) {
                k.box(x - 0.15, BOILER_Y + 2.25, s * (BOILER_R - 0.4), x + 0.15, BOILER_Y + 2.55, z, Kit.all(metal(STEEL)), "stanchion");
            }
            k.cylinder(0, BOILER_Y - 3.6, s * (BOILER_R - 0.6), 0.3, 0.3, -38, CAB_X0 - 0.2, 6, metal(Kit.rgb(0x3b3c3f)), metal(Kit.rgb(0x3b3c3f)), metal(Kit.rgb(0x3b3c3f)), "feedpipe");
        }
    }

    static void dome(Kit k, double x, double r, double top) {
        k.cylinder(1, x, 0, r, r, BOILER_Y + 3.6, top - 0.6, 16, null, metal(BLACK), g -> { g.fill(BLACK); g.rect(0, g.h() * 0.2, g.w(), g.h() * 0.32, Kit.shade(BLACK, 1.4)); }, "dome");
        k.cylinder(1, x, 0, r * 0.9, r * 0.55, top - 0.6, top, 16, null, metal(BLACK), metal(BLACK), "domecap");
        k.cylinder(1, x, 0, r + 0.5, r + 0.5, BOILER_Y + 3.6, BOILER_Y + 5.4, 16, null, metal(BLACK), metal(BLACK), "domefoot");
    }

    // ------------------------------------------------------------------ cab
    static void cabWindows(Kit.G g, Color frame, boolean inside) {
        Kit.Dir d = g.dir();
        // the inner caps face into the cab: the front wall's inner face points +x, the back's -x
        if (inside && d == Kit.Dir.PX) d = Kit.Dir.NX;
        else if (inside && d == Kit.Dir.NX) d = Kit.Dir.PX;
        if (d == Kit.Dir.PZ || d == Kit.Dir.NZ) {
            g.windowHole(g.w(5.6, 23.2, 0, 10.4, 29.8, 0), frame);
            g.windowHole(g.w(11.4, 23.2, 0, 16.2, 29.8, 0), frame);
        } else if (d == Kit.Dir.NX) {
            // spectacle windows each side of the boiler
            for (double z : new double[] {-1, 1}) g.windowHole(g.w(0, 22.6, z * 5.0, 0, 30.8, z * 9.0), frame);
        } else if (d == Kit.Dir.PX) {
            // the back is open to the tender, with a lintel over the opening
            g.clear(g.w(0, FLOOR, -8.6, 0, 29.4, 8.6));
            g.outline(g.w(0, FLOOR, -8.6, 0, 29.4, 8.6), Kit.shade(frame, 0.7), 1);
        }
    }

    static Kit.Painter cabOutside() {
        return g -> {
            double ny = g.s.normal[1];
            if (ny > 0.35) {
                g.fill(Kit.rgb(0x2a2b2d));
                g.rect(g.w(6, 0, -2, 12, 0, 2), Kit.rgb(0x232426));
                g.panel(g.w(6, 0, -2, 12, 0, 2), Kit.rgb(0x2a2b2d));
                return;
            }
            g.fill(BLACK);
            Kit.Dir d = g.dir();
            g.rect(g.w(-99, FLOOR - 0.6, -99, 99, FLOOR + 0.2, 99), RED);
            if (d == Kit.Dir.PZ || d == Kit.Dir.NZ) {
                g.rect(g.w(4.4, 31.0, 0, 19.6, 31.3, 0), RED);
                double[] c = g.at(11, 18.2, 0);
                g.text("Эр 774-38", c[0], c[1], 1.5, WHITE, true);
                Rectangle2D plate = g.w(8.2, 14.6, 0, 13.8, 16.4, 0);
                g.rect(plate, Kit.shade(RED, 0.9));
                g.outline(plate, BRASS, 1);
                g.text("НКПС", plate.getCenterX(), plate.getCenterY(), 0.9, BRASS, true);
            }
            cabWindows(g, Kit.shade(BLACK, 1.6), false);
        };
    }

    static Kit.Painter cabInside() {
        return g -> {
            double ny = g.s.normal[1];
            if (ny > 0.5) {
                g.fill(Kit.rgb(0x4a3e33));
                for (double a = 0; a < g.w(); a += 1.2) g.rect(a, 0, a + 0.12, g.h(), Kit.rgb(0x3b3129));
                return;
            }
            if (ny < -0.3) {
                g.fill(Kit.rgb(0x6f6a5e));
                return;
            }
            g.fill(Kit.rgb(0x5d6b5f));
            g.rect(g.w(-99, 0, -99, 99, 20.5, 99), Kit.rgb(0x3e4a40));
            cabWindows(g, Kit.rgb(0x2f3530), true);
        };
    }

    static Kit.Painter backhead() {
        return g -> {
            double a = g.w() / 2, b = g.h() / 2, r = Math.min(a, b);
            g.fill(Kit.rgb(0x2e2f31));
            g.disc(a, b, r, Kit.rgb(0x35363a));
            // firebox door with the glow showing round it
            Rectangle2D door = new Rectangle2D.Double(a - 1.6, b - r * 0.7, 3.2, 2.4);
            g.rect(door.getMinX() - 0.3, door.getMinY() - 0.3, door.getMaxX() + 0.3, door.getMaxY() + 0.3, Kit.rgb(0xff8a1f));
            g.rect(door, Kit.rgb(0x1a1a1a));
            g.rect(door.getMinX() + 0.4, door.getCenterY() - 0.15, door.getMaxX() - 0.4, door.getCenterY() + 0.15, Kit.rgb(0x5a5a5a));
            // two pressure gauges and the water gauge glasses
            for (double s : new double[] {-1, 1}) {
                g.disc(a + s * 2.4, b + r * 0.55, 0.95, BRASS);
                g.disc(a + s * 2.4, b + r * 0.55, 0.78, Kit.rgb(0xeee8d6));
                g.line(a + s * 2.4, b + r * 0.55, a + s * 2.4 + 0.5, b + r * 0.55 + 0.35, Kit.rgb(0x101010), 1);
                g.rect(a + s * 3.9 - 0.25, b - 0.4, a + s * 3.9 + 0.25, b + 2.2, Kit.rgb(0x9fc7d6));
                g.outline(new Rectangle2D.Double(a + s * 3.9 - 0.35, b - 0.5, 0.7, 2.8), BRASS, 1);
            }
            // pipes and valve wheels
            for (int i = 0; i < 4; i++) g.ring(a - 1.5 + i, b + r * 0.25, 0.4, Kit.rgb(0xb02020), 1.5);
            g.noAo();
        };
    }

    static void cab(Kit k) {
        double[][] profile = {{-10, BOARD_Y + 0.6}, {10, BOARD_Y + 0.6}, {10, 30.4}, {9.1, 32.1}, {7.4, 33.0}, {4.8, 33.5}, {-4.8, 33.5}, {-7.4, 33.0}, {-9.1, 32.1}, {-10, 30.4}};
        k.shell(0, CAB_X0, CAB_X1, profile, 0.35, d -> d == Kit.Dir.NY ? metal(BLACK) : cabOutside(), d -> cabInside());
        // line the window cut-outs (see cabWindows) through the double skin
        Kit.Painter rubber = metal(Kit.rgb(0x262626));
        for (int s : new int[] {1, -1}) {
            for (double[] w : new double[][] {{5.6, 10.4}, {11.4, 16.2}}) k.windowReveal(2, s * 10, -s, w[0], w[1], 23.2, 29.8, 0.35, true, rubber);
            k.windowReveal(0, CAB_X0, 1, 22.6, 30.8, s * 5.0, s * 9.0, 0.35, true, rubber);
        }
        k.windowReveal(0, CAB_X1, -1, FLOOR, 29.4, -8.6, 8.6, 0.35, false, rubber);
        // the boiler backhead inside the front wall
        double wall = CAB_X0 + 0.35;
        k.cylinder(0, BOILER_Y, 0, BOILER_R, BOILER_R, wall, wall + 0.6, 24, null, backhead(), metal(Kit.rgb(0x2e2f31)), "backhead");
        // regulator handle across the backhead, reverser on the driver's (right) side
        k.beam(Kit.v(wall + 0.7, BOILER_Y + 4.2, -0.5), Kit.v(wall + 1.6, BOILER_Y + 3.0, -4.6), 0.3, metal(STEEL), "regulator");
        k.cylinder(2, wall + 1.6, BOILER_Y + 3.0, 0.3, 0.3, -4.8, -4.2, 8, metal(Kit.rgb(0xb02020)), metal(Kit.rgb(0xb02020)), metal(Kit.rgb(0xb02020)), "knob");
        k.box(7.6, FLOOR, -8.8, 8.6, 20.2, -7.8, Kit.all(metal(Kit.rgb(0x3a3b3e))), "reverserstand");
        k.cylinder(0, 20.6, -8.3, 1.1, 1.1, 7.4, 7.8, 12, g -> { g.fill(Kit.rgb(0x1c1c1c)); g.ring(g.w() / 2, g.h() / 2, 0.9, Kit.rgb(0xb02020), 2); }, g -> { g.fill(Kit.rgb(0x1c1c1c)); g.ring(g.w() / 2, g.h() / 2, 0.9, Kit.rgb(0xb02020), 2); }, metal(Kit.rgb(0xb02020)), "reverser");
        // the crew seats by the side windows: driver on the right, fireman on the left
        Kit.Painter seat = g -> {
            g.fill(Kit.rgb(0x5a3726));
            g.rect(0, g.h() - 0.3, g.w(), g.h(), Kit.rgb(0x77503c));
        };
        Kit.Painter post = metal(Kit.rgb(0x2b2b2b));
        for (double z : new double[] {-6.0, 6.0}) {
            // low stools at the back of the cab: a sitting player's eye is about 14 model px over the seat, so this
            // puts it in the windows, and the legs stretched forward stop short of the front wall
            k.box(14.5, BOARD_Y + 0.6, z - 0.8, 16.1, FLOOR + 1.2, z + 0.8, d -> d == Kit.Dir.NY ? null : post, "seatpost");
            k.box(13.1, FLOOR + 1.2, z - 2.4, 17.5, FLOOR + 2.0, z + 2.4, Kit.all(seat), "seat");
            k.box(17.5, FLOOR + 1.2, z - 2.4, 18.5, FLOOR + 8.0, z + 2.4, Kit.all(seat), "seatback");
        }
        // roof vent, rain gutters, the cab handrails by the open back
        k.box(9, 33.5, -2.2, 14, 34.1, 2.2, Kit.all(metal(Kit.rgb(0x2a2b2d))), "vent");
        for (int s : new int[] {1, -1}) {
            k.box(CAB_X0 - 0.15, 30.3, s * 10.0, CAB_X1 + 0.15, 30.6, s * 10.25, Kit.all(metal(BLACK)), "gutter");
            k.box(CAB_X1 - 0.6, FLOOR + 0.6, s * 10.0, CAB_X1 - 0.3, 28.0, s * 10.3, Kit.all(metal(STEEL)), "cabgrab");
            // window visor over the spectacle glasses
            k.box(CAB_X0 - 1.0, 31.0, s * 5.0, CAB_X0, 31.3, s * 9.0, Kit.all(metal(BLACK)), "visor");
        }
    }

    // ------------------------------------------------------------------ lamps
    static void lights(Kit k) {
        // the big headlight on top of the smokebox, two small ones on the buffer beam
        k.part("body");
        k.box(-49.4, BOILER_Y + SMOKEBOX_R - 0.6, -1.6, -46.4, 29.6, 1.6, Kit.all(metal(BLACK)), "lamphouse");
        for (double z : new double[] {7.6, -7.6}) k.cylinder(0, 10.2, z, 0.8, 0.8, FRONT - 2.4, FRONT - 2.0, 10, metal(BLACK), metal(BLACK), metal(BLACK), "lampring");
        k.part("lamp_head_nx", "body", true, 0, 0, 0);
        k.cylinder(0, 27.7, 0, 1.25, 1.25, -49.55, -49.4, 12, Chme3.lens(Kit.rgb(0xfff3c4)), null, null, null);
        for (double z : new double[] {7.6, -7.6}) k.cylinder(0, 10.2, z, 0.62, 0.62, FRONT - 2.5, FRONT - 2.4, 10, Chme3.lens(Kit.rgb(0xfff8e0)), null, metal(BLACK), null);
        k.part("body");
    }
}
