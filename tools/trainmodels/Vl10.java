import java.awt.Color;
import java.awt.geom.Rectangle2D;
import java.nio.file.Path;

/**
 * ВЛ10 DC electric, one section: full-width carbody with the cab at -x (raked windscreen, headlight on the
 * brow), the gangway end at +x, two two-axle bogies and a diamond pantograph that the renderer raises to the
 * contact wire (see VehicleModel.Pantograph).
 */
public class Vl10 {
    static final Color GREEN = Kit.rgb(0x34684a), CREAM = Kit.rgb(0xe6d39a), RED = Kit.rgb(0xa8302a), BLACK = Kit.rgb(0x2a2b2d),
            ROOF = Kit.rgb(0x8a8e8c), YELLOW = Kit.rgb(0xe3b52c), STEEL = Kit.rgb(0x8d9297), WHITE = Kit.rgb(0xe9e9e4),
            PANTO = Kit.rgb(0xa23a2e), COPPER = Kit.rgb(0x9a6a3c);

    static final double FRAME_Y = 8.6, DECK = 11.5, HALF = 10.2, EAVE = 29.6, ROOF_Y = 32.9;
    static final double NOSE_X = -29.6, WS_X = -27.2, WS_Y0 = 19.8, CAB_X1 = -18.6, END_X = 29.2;
    static final double BOGIE = 14.5, AXLE = 5.0, WHEEL_R = 4.0;
    /** Pantograph: centre along the roof, hinge height, arm length, folded and raised angles (degrees). */
    static final double PANTO_X = -6.0, HINGE_Y = 35.0, ARM = 4.4, DOWN = 6.0, UP = 44.8;
    static final String NUMBER = "ВЛ10-1450";

    public static void main(String[] args) throws Exception {
        Kit k = new Kit(5);
        Path root = Path.of(args.length > 0 ? args[0] : "../../src/main/resources/assets/tc");
        build(k);
        System.out.println("overlaps: " + k.checkOverlaps());
        k.bake(1024);
        k.write(root.resolve("vehicle_models/vl10.json"), root.resolve("textures/ported/vl10.png"));
        System.out.println("vl10: " + k.atlasW + "x" + k.atlasH + ", sheets " + k.sheets.size());
    }

    static void build(Kit k) {
        underframe(k);
        for (double c : new double[] {-BOGIE, BOGIE}) bogie(k, c);
        body(k);
        cab(k);
        roof(k);
        pantograph(k);
        lights(k);
    }

    /** x of the windscreen surface at height y. */
    static double wsX(double y) {
        return NOSE_X + (y - WS_Y0) * (WS_X - NOSE_X) / (EAVE - WS_Y0);
    }

    static Kit.Painter paint(Color c) { return g -> g.fill(c); }

    static Kit.Painter metal(Color c) { return Chme3.metal(c); }

    // ------------------------------------------------------------------ body paint
    static void stripes(Kit.G g) {
        if (Math.abs(g.s.normal[1]) > 0.1) return;
        g.rect(g.w(-99, 14.2, -99, 99, 14.8, 99), RED);
        g.rect(g.w(-99, 15.0, -99, 99, 15.3, 99), CREAM);
        g.rect(g.w(-99, DECK, -99, 99, DECK + 0.35, 99), Kit.shade(GREEN, 0.65));
    }

    /** Openings of the cab, shared by the outer and inner skins so the holes line up. */
    static void cabWindows(Kit.G g, Color frame) {
        double[] n = g.s.normal;
        Kit.Dir d = g.dir();
        if (Math.abs(n[1]) > 0.1 && Math.abs(n[0]) > 0.5) {
            for (double z : new double[] {-1, 1}) {
                g.windowHole(g.w(wsX(21.0), 21.0, z * 0.55, wsX(28.8), 28.8, z * 9.0), frame);
            }
        } else if (d == Kit.Dir.PZ || d == Kit.Dir.NZ) {
            g.windowHole(g.w(-26.2, 21.4, 0, -21.4, 28.0, 0), frame);
        }
    }

    static Kit.Painter outer(String part) {
        return g -> {
            double ny = g.s.normal[1];
            if (ny > 0.35) {
                g.fill(ROOF);
                if (ny > 0.9 && part.equals("room")) {
                    // walkway plates beside the roof equipment
                    for (double z : new double[] {-4.95, 4.95}) g.rect(g.w(-18, 0, z - 0.3, 29, 0, z + 0.3), Kit.shade(ROOF, 0.82));
                }
                return;
            }
            g.fill(GREEN);
            stripes(g);
            Kit.Dir d = g.dir();
            boolean side = d == Kit.Dir.PZ || d == Kit.Dir.NZ;
            Color frame = Kit.shade(GREEN, 0.72);
            if (part.equals("cab")) {
                cabWindows(g, frame);
                if (side) {
                    double[] c = g.at(-23.6, 18.2, 0);
                    g.text(NUMBER, c[0], c[1], 1.1, CREAM, true);
                    g.rect(g.w(-27.0, 29.0, 0, CAB_X1, 29.3, 0), Kit.shade(GREEN, 0.6));
                }
                if (d == Kit.Dir.NX && Math.abs(g.s.normal[1]) < 0.1) {
                    // the nose under the windscreen: number, grab plates
                    double[] c = g.at(NOSE_X, 17.6, 0);
                    g.text(NUMBER, c[0], c[1], 1.2, CREAM, true);
                    g.rect(g.w(NOSE_X, 19.3, -HALF, NOSE_X, 19.8, HALF), Kit.shade(GREEN, 0.55));
                }
                return;
            }
            if (part.equals("brow")) {
                g.rect(g.w(WS_X, 29.6, -HALF, WS_X, 29.95, HALF), Kit.shade(GREEN, 0.55));
                return;
            }
            if (side) {
                // seams between the body panels
                for (double x = -10.6; x < 28; x += 9.6) g.rect(g.w(x - 0.06, DECK, 0, x + 0.06, 29.4, 0), Kit.shade(GREEN, 0.82));
                // entrance door behind the cab
                Rectangle2D door = g.w(-18.2, 11.9, 0, -15.6, 28.2, 0);
                g.rect(door, GREEN);
                g.panel(door, GREEN);
                g.window(g.w(-17.7, 22.4, 0, -16.1, 26.8, 0), frame);
                double[] h = g.at(-15.95, 18.4, 0);
                g.rect(h[0] - 0.15, h[1] - 0.6, h[0] + 0.15, h[1] + 0.6, STEEL);
                // machine room: windows and louvres along the top
                double[][] row = {{-13.6, -8.4, 1}, {-7.4, -4.6, 0}, {-3.6, 1.6, 1}, {2.6, 5.4, 0}, {6.4, 11.6, 1}, {12.6, 15.4, 0}, {16.4, 21.6, 1}, {22.6, 27.8, 1}};
                for (double[] r : row) {
                    Rectangle2D area = g.w(r[0], 22.4, 0, r[1], 27.6, 0);
                    if (r[2] > 0) {
                        g.rect(area, Kit.shade(GREEN, 0.9));
                        g.louvres(area, GREEN, 0.5);
                        g.outline(area, Kit.shade(GREEN, 0.6), 1);
                    } else {
                        g.window(area, frame);
                    }
                }
                // filters low on the side and the builder's plate
                for (double x : new double[] {-8.4, 6.4}) g.grille(g.w(x, 16.2, 0, x + 5.2, 19.6, 0), GREEN, 0.45);
                g.rect(g.w(0.4, 17.0, 0, 2.6, 18.4, 0), Kit.rgb(0xb8a050));
                return;
            }
            if (d == Kit.Dir.PX) {
                // gangway end: door, two small windows, plates
                Rectangle2D door = g.w(END_X, 11.9, -2.5, END_X, 27.6, 2.5);
                g.panel(door, GREEN);
                g.window(g.w(END_X, 22.0, -1.6, END_X, 26.4, 1.6), frame);
                for (double z : new double[] {-1, 1}) g.window(g.w(END_X, 22.6, z * 5.2, END_X, 26.4, z * 8.4), frame);
            }
        };
    }

    static final Color INTERIOR = Kit.rgb(0xa9b8a6), INTERIOR_LOW = Kit.rgb(0x72857a), CEILING = Kit.rgb(0xdcdad0);

    static Kit.Painter inside() {
        return g -> {
            double ny = g.s.normal[1];
            if (ny > 0.5) {
                g.fill(Kit.rgb(0x5a4a3a));
                for (double a = 0; a < g.w(); a += 1.2) g.rect(a, 0, a + 0.12, g.h(), Kit.rgb(0x4a3c2f));
                return;
            }
            if (ny < -0.5) {
                g.fill(CEILING);
                g.disc(g.w() / 2, g.h() / 2, 0.9, Kit.rgb(0xfdf6da));
                return;
            }
            g.fill(INTERIOR);
            if (Math.abs(ny) < 0.1) {
                g.rect(g.w(-99, 0, -99, 99, 19.5, 99), INTERIOR_LOW);
                g.rect(g.w(-99, 19.5, -99, 99, 19.8, 99), Kit.shade(INTERIOR_LOW, 0.7));
            }
            cabWindows(g, Kit.shade(INTERIOR, 0.8));
            if (g.dir() == Kit.Dir.NX) {
                // door through to the machine room
                Rectangle2D door = g.w(CAB_X1, 12.0, -2.4, CAB_X1, 27.4, 2.4);
                g.panel(door, INTERIOR);
                g.window(g.w(CAB_X1, 22.0, -1.4, CAB_X1, 25.6, 1.4), Kit.shade(INTERIOR, 0.7));
                double[] h = g.at(CAB_X1, 18.5, 1.9);
                g.rect(h[0] - 0.6, h[1] - 0.15, h[0] + 0.6, h[1] + 0.15, STEEL);
            }
        };
    }

    static Kit.Painter frameSide() {
        return g -> {
            g.fill(BLACK);
            g.rect(0, g.h() - 0.4, g.w(), g.h(), Kit.shade(BLACK, 1.5));
            g.rivets(0.6, g.w() - 0.6, g.h() - 1.0, 1.6, BLACK);
        };
    }

    static Kit.Painter beam() {
        return g -> {
            g.fill(RED);
            g.rect(0, g.h() - 0.3, g.w(), g.h(), Kit.shade(RED, 1.25));
            if (g.dir() == Kit.Dir.PX || g.dir() == Kit.Dir.NX) g.rect(g.w() / 2 - 2, 0.6, g.w() / 2 + 2, 3.2, Kit.shade(RED, 0.45));
        };
    }

    static Kit.Painter insulator() {
        return g -> {
            g.fill(Kit.rgb(0xd8d4c8));
            for (double a = 0.15; a < g.w(); a += 0.32) g.rect(a, 0, a + 0.12, g.h(), Kit.rgb(0xa9a497));
            g.noAo();
        };
    }

    // ------------------------------------------------------------------ underframe and bogies
    static void underframe(Kit k) {
        Kit.Skin frame = d -> switch (d) { case PZ, NZ -> frameSide(); case NY -> paint(Kit.shade(BLACK, 0.8)); case PY -> paint(BLACK); default -> null; };
        k.box(-29, FRAME_Y, -10.25, 29, DECK, 10.25, frame);
        for (int s : new int[] {1, -1}) {
            k.box(s * 29, 6.6, -10.25, s * 30.2, DECK, 10.25, Kit.all(beam()));
            // SA-3 coupler, brake hoses
            k.box(s * 30.2, 7.5, -0.7, s * 31.7, 8.9, 0.7, Kit.all(metal(BLACK)), "shank");
            k.box(s * 31.7, 6.9, -1.5, s * 32.7, 9.5, 1.1, Kit.all(metal(Kit.shade(BLACK, 1.2))), "coupler");
            k.box(s * 32.7, 7.6, 0.3, s * 33.1, 8.8, 1.1, Kit.all(metal(Kit.shade(BLACK, 1.2))), "knuckle");
            for (double z : new double[] {3.2, -3.2}) {
                k.beam(Kit.v(s * 30.2, 8.6, z), Kit.v(s * 31.2, 7.0, z * 1.1), 0.45, metal(Kit.rgb(0x1b1b1b)), "hose");
                k.cylinder(0, 7.0, z * 1.1, 0.35, 0.35, s * 31.2, s * 31.7, 6, metal(STEEL), metal(STEEL), metal(STEEL), "hosehead");
            }
        }
        // ladders under the entrance doors
        for (double z : new double[] {1, -1}) {
            k.box(-18.2, 2.4, z * 10.05, -17.9, FRAME_Y, z * 10.45, Kit.all(metal(YELLOW)), "stringer");
            k.box(-15.9, 2.4, z * 10.05, -15.6, FRAME_Y, z * 10.45, Kit.all(metal(YELLOW)), "stringer");
            k.box(-17.9, 2.4, z * 9.2, -15.9, 2.8, z * 10.45, Kit.all(metal(Kit.rgb(0x48494b))), "rung");
            k.box(-17.9, 5.4, z * 9.2, -15.9, 5.8, z * 10.45, Kit.all(metal(Kit.rgb(0x48494b))), "rung");
        }
        // main reservoirs and the battery box between the bogies
        for (double z : new double[] {8.4, -8.4}) {
            k.cylinder(0, 6.6, z, 1.15, 1.15, -3.4, 3.4, 10, metal(Kit.rgb(0x5f6366)), metal(Kit.rgb(0x5f6366)), metal(Kit.rgb(0x5f6366)), "reservoir");
            for (double x : new double[] {-2.2, 2.2}) k.box(x - 0.2, 7.7, z - 0.25, x + 0.2, FRAME_Y, z + 0.25, Kit.all(metal(BLACK)), "strap");
        }
        k.box(-3.2, 4.6, -5.6, 3.2, FRAME_Y, 5.6, d -> d == Kit.Dir.PY ? null : g -> {
            g.fill(Kit.rgb(0x323436));
            if (g.dir() == Kit.Dir.PZ || g.dir() == Kit.Dir.NZ) {
                for (double a = 0.8; a < g.w(); a += 1.6) g.rect(a, 0.4, a + 0.12, g.h() - 0.4, Kit.rgb(0x26282a));
                g.louvres(new Rectangle2D.Double(0.6, 0.5, g.w() - 1.2, 1.2), Kit.rgb(0x323436), 0.4);
            }
        });
    }

    static void bogie(Kit k, double c) {
        int n = c < 0 ? 1 : 2;
        double[] axles = {c - AXLE, c + AXLE};
        Color dark = Kit.rgb(0x333436);
        for (int i = 0; i < 2; i++) {
            double ax = axles[i];
            k.part("wheels_" + n + "_" + i, "wheels", false, ax, WHEEL_R, 0);
            for (double z : new double[] {1, -1}) {
                k.cylinder(2, ax, WHEEL_R, WHEEL_R, WHEEL_R, z * 4.6, z * 5.8, 18, Chme3.wheelFace(), Chme3.wheelFace(), Chme3.tread(), "wheel");
            }
            k.cylinder(2, ax, WHEEL_R, 0.6, 0.6, -4.6, 4.6, 8, null, null, metal(Kit.rgb(0x3a3b3d)), "axle");
            k.part("body");
            for (double z : new double[] {1, -1}) {
                k.box(ax - 1.2, 2.8, z * 7.8, ax + 1.2, 5.2, z * 9.0, Kit.all(metal(dark)), "axlebox");
                k.cylinder(2, ax, WHEEL_R, 0.8, 0.8, z * 8.9, z * 9.3, 10, Chme3.axleCap(), Chme3.axleCap(), metal(WHITE), "axlecap");
                k.cylinder(1, ax, z * 8.4, 0.7, 0.7, 5.2, 6.4, 8, null, null, Chme3.spring(), "spring");
                k.box(ax - 1.4, 6.4, z * 7.8, ax + 1.4, 6.9, z * 9.0, Kit.all(metal(dark)), "springcap");
                for (double s : new double[] {-1, 1}) k.box(ax + s * 1.2, 2.4, z * 7.0, ax + s * 1.9, 5.8, z * 7.8, Kit.all(metal(BLACK)), "pedestal");
                // brake shoes on both sides of every wheel
                for (double s : new double[] {-1, 1}) {
                    double bx = ax + s * 4.45;
                    k.box(bx - 0.25, 2.0, z * 4.7, bx + 0.25, 6.0, z * 5.7, Kit.all(metal(Kit.rgb(0x3e3324))), "shoe");
                }
            }
        }
        for (double z : new double[] {1, -1}) {
            k.box(c - 10.2, 5.8, z * 7.0, c + 10.2, 7.6, z * 7.8, Kit.all(metal(BLACK)), "chord");
            k.box(c - 8.4, 2.1, z * 7.1, c + 8.4, 2.6, z * 7.7, Kit.all(metal(BLACK)), "tie");
            k.cylinder(0, 4.6, z * 7.4, 0.8, 0.8, c - 1.2, c + 1.2, 10, metal(Kit.rgb(0x404244)), metal(Kit.rgb(0x404244)), metal(Kit.rgb(0x404244)), "brakecyl");
        }
        k.box(c - 1.6, 5.2, -4.4, c + 1.6, 7.7, 4.4, Kit.all(metal(BLACK)), "bolster");
        for (double s : new double[] {-1, 1}) k.box(c + s * 9.9, 5.4, -7.0, c + s * 10.5, 7.2, 7.0, Kit.all(metal(BLACK)), "endbeam");
    }

    // ------------------------------------------------------------------ body
    static double[][] arch(double bottom) {
        return new double[][] {{-HALF, bottom}, {HALF, bottom}, {HALF, EAVE}, {9.4, 31.2}, {7.6, 32.3}, {5.0, ROOF_Y}, {-5.0, ROOF_Y}, {-7.6, 32.3}, {-9.4, 31.2}, {-HALF, EAVE}};
    }

    static double[][] roofArch() {
        return new double[][] {{-HALF, EAVE}, {HALF, EAVE}, {9.4, 31.2}, {7.6, 32.3}, {5.0, ROOF_Y}, {-5.0, ROOF_Y}, {-7.6, 32.3}, {-9.4, 31.2}};
    }

    static void body(Kit k) {
        Kit.Painter room = outer("room");
        k.prism(0, CAB_X1, END_X, arch(DECK), d -> d == Kit.Dir.NY || d == Kit.Dir.NX ? null : room);
        // rain gutters, door handrails
        for (double z : new double[] {1, -1}) {
            k.box(WS_X, 29.25, z * HALF, END_X, 29.55, z * (HALF + 0.25), Kit.all(metal(Kit.shade(GREEN, 0.8))), "gutter");
            for (double x : new double[] {-18.6, -15.2}) k.box(x - 0.15, 12.6, z * HALF, x + 0.15, 27.0, z * (HALF + 0.3), Kit.all(metal(YELLOW)), "doorgrab");
        }
        // gangway diaphragm and end handrails
        k.box(END_X, 12.0, -3.3, END_X + 1.1, 27.8, 3.3, d -> d == Kit.Dir.NX ? null : g -> {
            g.fill(Kit.rgb(0x1f2021));
            for (double b = 0.4; b < g.h(); b += 0.7) g.rect(0, b, g.w(), b + 0.12, Kit.rgb(0x353637));
            if (g.dir() == Kit.Dir.PX) g.rect(g.w(0, 12.8, -2.2, 0, 26.8, 2.2), Kit.rgb(0x101010));
        }, "diaphragm");
        for (double z : new double[] {5.0, -5.0}) {
            k.box(END_X, 13.0, z - 0.15, END_X + 0.5, 26.0, z + 0.15, Kit.all(metal(YELLOW)), "endgrab");
            k.box(END_X, 16.0, z * 1.6 - 0.5, END_X + 0.6, 17.0, z * 1.6 + 0.5, Kit.all(metal(BLACK)), "jumper");
        }
    }

    static void cab(Kit k) {
        double[][] side = {{NOSE_X, DECK}, {CAB_X1, DECK}, {CAB_X1, EAVE}, {WS_X, EAVE}, {NOSE_X, WS_Y0}};
        Kit.Painter p = outer("cab");
        Kit.Painter in = inside();
        // Prism faces are sorted by the direction from the profile centre, which puts the raked windscreen
        // under PY: leave PY in (the flat top under the cab roof is hidden anyway).
        k.shell(2, -HALF, HALF, side, 0.35, d -> d == Kit.Dir.NY || d == Kit.Dir.PX ? null : p, d -> in);
        // line the window cut-outs (see cabWindows) through the double skin: the side windows, then the raked
        // windscreen, whose glass runs up the slope from y 21 to 28.8 each side of the centre post
        Kit.Painter rubber = metal(Kit.rgb(0x262626));
        double sx = WS_X - NOSE_X, sy = EAVE - WS_Y0, sl = Math.hypot(sx, sy);
        double[] up = {sx / sl, sy / sl, 0}, into = {sy / sl, -sx / sl, 0}, across = {0, 0, 1};
        double run = Math.hypot(wsX(28.8) - wsX(21.0), 28.8 - 21.0);
        double glassFrame = k.windowFrame(9.0 - 0.55, run);
        for (int s : new int[] {1, -1}) {
            k.windowReveal(2, s * HALF, -s, -26.2, -21.4, 21.4, 28.0, 0.35, true, rubber);
            k.reveal(new double[] {wsX(24.9), 24.9, s * (0.55 + 9.0) / 2}, across, up, (9.0 - 0.55) / 2 - glassFrame, run / 2 - glassFrame, into, 0.35, rubber);
        }
        // roof over the cab with the brow at the front
        Kit.Painter brow = outer("brow");
        Kit.Painter roofPaint = outer("roof");
        k.prism(0, WS_X, CAB_X1, roofArch(), d -> d == Kit.Dir.NY || d == Kit.Dir.PX ? null : d == Kit.Dir.NX ? brow : roofPaint);

        double floor = DECK + 0.35, wall = NOSE_X + 0.35;
        // driver's desk across the front under the windscreen
        double[][] deskProfile = {{wall, floor}, {wall + 2.4, floor}, {wall + 2.2, floor + 5.3}, {wall, floor + 6.6}};
        k.prism(2, -9.4, 9.4, deskProfile, d -> d == Kit.Dir.NY || d == Kit.Dir.NX ? null : Chme3.desk());
        for (double z : new double[] {-1, 1}) {
            k.beam(Kit.v(wall + 1.6, floor + 5.8, z * 2.5), Kit.v(wall + 2.0, floor + 7.2, z * 2.5), 0.22, metal(Kit.rgb(0x222222)), "lever");
            k.box(wall + 1.8, floor + 7.1, z * 2.5 - 0.25, wall + 2.2, floor + 7.5, z * 2.5 + 0.25, Kit.all(metal(z < 0 ? RED : Kit.rgb(0x111111))), "knob");
        }
        // two crew seats; the driver's is on the right (-z, facing -x). The roof is low for a seated player (eye
        // about 14 model px over the seat, head 17), so they are cushions on the floor against the back bulkhead;
        // that also keeps the stretched-out legs inside the nose
        Kit.Painter seat = g -> {
            g.fill(Kit.rgb(0x6b3a2a));
            if (g.s.normal[1] > 0.5) for (double a = 0.8; a < g.w(); a += 1.4) g.rect(a, 0.3, a + 0.15, g.h() - 0.3, Kit.rgb(0x55291c));
            g.rect(0, g.h() - 0.3, g.w(), g.h(), Kit.rgb(0x8a5040));
        };
        Kit.Painter frame = metal(Kit.rgb(0x2b2b2b));
        for (double z : new double[] {-4.6, 4.6}) {
            k.box(-22.6, floor, z - 3.1, -19.6, floor + 0.3, z + 3.1, d -> d == Kit.Dir.NY ? null : seat, "seat");
            k.box(-19.6, floor, z - 3.1, -19.0, floor + 7.0, z + 3.1, d -> d == Kit.Dir.NY ? null : seat, "seatback");
        }
        // wipers on the windscreen, grab handles on the nose
        for (double z : new double[] {-4.8, 4.8}) {
            k.beam(Kit.v(wsX(21.6) - 0.15, 21.6, z - 1.6), Kit.v(wsX(25.4) - 0.15, 25.4, z + 0.4), 0.18, metal(Kit.rgb(0x151515)), "wiper");
        }
        for (double z : new double[] {-3.6, 3.6}) {
            k.box(NOSE_X - 0.6, 12.45, z - 0.13, NOSE_X - 0.3, 16.15, z + 0.13, Kit.all(metal(YELLOW)), "grabbar");
            for (double y : new double[] {12.6, 15.7}) k.box(NOSE_X - 0.55, y, z - 0.15, NOSE_X, y + 0.3, z + 0.15, Kit.all(metal(YELLOW)), "grab");
        }
        // horns on the cab roof
        k.box(-24.6, ROOF_Y, -2.4, -22.4, ROOF_Y + 0.3, 2.4, Kit.all(metal(BLACK)), "hornbase");
        for (double z : new double[] {-1.4, 1.4}) {
            k.cylinder(0, ROOF_Y + 0.75, z, 0.3, 0.7, -22.6, -25.6, 8, metal(BLACK), g -> g.fill(Kit.rgb(0x0b0b0b)), metal(Kit.rgb(0x9a9ea2)), "horn");
        }
    }

    static void roof(Kit k) {
        // covers over the starting resistors, with louvres
        k.box(5.0, ROOF_Y, -4.6, 27.0, ROOF_Y + 1.1, 4.6, d -> d == Kit.Dir.NY ? null : g -> {
            g.fill(Kit.shade(ROOF, 0.92));
            if (g.s.normal[1] > 0.5) {
                for (double x = 5.6; x < 26.5; x += 3.6) g.louvres(g.w(x, 0, -3.8, x + 2.8, 0, 3.8), Kit.shade(ROOF, 0.92), 0.45);
            } else {
                g.louvres(new Rectangle2D.Double(0.4, 0.25, g.w() - 0.8, g.h() - 0.5), Kit.shade(ROOF, 0.92), 0.4);
            }
        }, "covers");
        // the roof line from the pantograph to the main breaker
        for (double x : new double[] {-0.6, 3.2}) k.cylinder(1, x, 0, 0.42, 0.42, ROOF_Y, 34.2, 10, null, metal(Kit.rgb(0x9a958a)), insulator(), "lineins");
        k.beam(Kit.v(-1.6, 34.4, 0), Kit.v(4.6, 34.4, 0), 0.3, metal(COPPER), "busbar");
        k.box(4.6, ROOF_Y + 1.1, -1.6, 7.6, ROOF_Y + 2.6, 1.6, Kit.all(metal(Kit.rgb(0x5d6062))), "breaker");
        // pantograph base on four insulators
        double c = PANTO_X;
        for (double x : new double[] {c - 3.4, c + 3.4}) {
            for (double z : new double[] {-3.25, 3.25}) k.cylinder(1, x, z, 0.5, 0.5, ROOF_Y, 34.2, 10, null, null, insulator(), "pantoins");
        }
        Kit.Painter base = metal(Kit.rgb(0x3b3d40));
        for (double z : new double[] {-1, 1}) k.box(c - 4.2, 34.2, z * 3.0, c + 4.2, 34.6, z * 3.5, Kit.all(base), "pantobar");
        for (double x : new double[] {c - 3.4, c, c + 3.4}) k.box(x - 0.25, 34.2, -3.0, x + 0.25, 34.6, 3.0, Kit.all(base), "pantocross");
        for (double z : new double[] {-2.6, 2.6}) k.box(c - 0.4, 34.6, z - 0.3, c + 0.4, 35.2, z + 0.3, Kit.all(base), "pantohinge");
    }

    /** One member of the diamond, modelled lying along +x from the hinge; the renderer swings it up. */
    static void member(Kit k, String name, String role, int side) {
        k.part(name, "body", false, PANTO_X, HINGE_Y, 0).pantograph =
                "{\"role\":\"" + role + "\",\"side\":" + side + ",\"arm\":" + ARM + ",\"down\":" + DOWN + ",\"up\":" + UP + "}";
    }

    static void pantograph(Kit k) {
        double c = PANTO_X, y = HINGE_Y;
        Kit.Painter arm = metal(PANTO);
        for (int side : new int[] {1, -1}) {
            member(k, "panto_lower_" + (side > 0 ? "a" : "b"), "lower", side);
            for (double z : new double[] {-2.6, 2.6}) k.beam(Kit.v(c, y, z), Kit.v(c + ARM, y, z), 0.32, arm, "lowerarm");
            k.beam(Kit.v(c + ARM, y, -2.75), Kit.v(c + ARM, y, 2.75), 0.24, arm, "knee");
            member(k, "panto_upper_" + (side > 0 ? "a" : "b"), "upper", side);
            for (double z : new double[] {-2.6, 2.6}) k.beam(Kit.v(c, y, z), Kit.v(c + ARM, y, z), 0.24, arm, "upperarm");
        }
        member(k, "panto_head", "head", 1);
        k.beam(Kit.v(c, y, -2.8), Kit.v(c, y, 2.8), 0.26, arm, "headtube");
        for (double z : new double[] {-2.0, 2.0}) {
            k.box(c - 0.12, y + 0.13, z - 0.12, c + 0.12, y + 0.3, z + 0.12, Kit.all(arm), "headpost");
            k.box(c - 1.0, y + 0.3, z - 0.15, c + 1.0, y + 0.6, z + 0.15, Kit.all(arm), "headcarrier");
        }
        for (double x : new double[] {c - 0.75, c + 0.75}) {
            k.box(x - 0.25, y + 0.6, -4.4, x + 0.25, y + 1.0, 4.4, Kit.all(g -> {
                g.fill(Kit.rgb(0x4a4c4f));
                if (g.s.normal[1] > 0.5) g.rect(0, 0, g.w(), g.h(), COPPER);
            }), "strip");
            for (double s : new double[] {-1, 1}) k.beam(Kit.v(x, y + 0.8, s * 4.4), Kit.v(x, y + 0.15, s * 5.6), 0.2, metal(Kit.rgb(0x4a4c4f)), "horn");
        }
        k.part("body");
    }

    static void lights(Kit k) {
        // lamps the headlight switch works: the cab end's headlight and white lamps lead, its red ones trail
        k.part("lamp_head_nx", "body", true, 0, 0, 0);
        k.cylinder(0, 31.2, 0, 0.95, 0.95, -28.35, -28.25, 12, Chme3.lens(Kit.rgb(0xfff3c4)), null, null, null);
        for (double z : new double[] {7.4, -7.4}) k.cylinder(0, 17.4, z, 0.6, 0.6, NOSE_X - 0.6, NOSE_X - 0.5, 10, Chme3.lens(Kit.rgb(0xfff8e0)), null, metal(BLACK), null);
        k.part("lamp_tail_nx", "body", true, 0, 0, 0);
        for (double z : new double[] {7.4, -7.4}) k.cylinder(0, 17.4, z * 0.75, 0.55, 0.55, NOSE_X - 0.6, NOSE_X - 0.55, 10, Chme3.lens(Kit.rgb(0xd42a1f)), null, metal(BLACK), null);
        k.part("body");
        k.cylinder(0, 31.2, 0, 1.25, 1.25, -28.3, WS_X, 12, metal(Kit.shade(GREEN, 0.8)), null, metal(Kit.shade(GREEN, 0.8)), "headlamp");
        k.box(-28.6, 32.45, -1.5, WS_X, 32.7, 1.5, Kit.all(metal(Kit.shade(GREEN, 0.75))), "visor");
        for (double z : new double[] {7.4, -7.4}) {
            k.cylinder(0, 17.4, z, 0.8, 0.8, NOSE_X - 0.55, NOSE_X, 10, metal(BLACK), null, metal(BLACK), "lampring");
            k.cylinder(0, 17.4, z * 0.75, 0.55, 0.55, NOSE_X - 0.55, NOSE_X, 10, null, null, metal(BLACK), "tail");
        }
    }
}
