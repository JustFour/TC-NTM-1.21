import java.awt.Color;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Random;

/**
 * Soviet four-axle freight stock of the 1970s, at the scale of the remade ВЛ10 and ЧМЭ3 (about 7 px a metre across
 * and up, lengths shortened about half as Traincraft does): a covered wagon (11-066), a gondola (12-532), a petrol tank
 * wagon (15-1443) and a timber flat (13-401). All share the welded underframe, two ЦНИИ-Х3 bogies and SA-3 couplers.
 *
 * <p>Model frame: px, y up from the rail, x along the car (symmetric), z across. Run from tools/trainmodels:
 * {@code java SovietWagons [assets root]}; writes the four models and their textures and prints each car's
 * bounds and coupling distance for vehicle_bounds.json and the entities.
 */
public class SovietWagons {
    static final Color SURIK = Kit.rgb(0x7a3122), SURIK_DARK = Kit.rgb(0x5e2519), UNDER = Kit.rgb(0x26221f),
            BOGIE = Kit.rgb(0x2d2a27), STEEL = Kit.rgb(0x6e7175), WHITE = Kit.rgb(0xe8e4d8), ROOF = Kit.rgb(0x4b4846),
            TANK = Kit.rgb(0xb7bbbd), WOOD = Kit.rgb(0x8a6844), HOSE = Kit.rgb(0x1a1a1a);

    static final double WHEEL_R = 3.3, AXLE_Y = 3.3, FLOOR = 9.0, WHEELBASE = 8.0;
    static final double COUPLER_Y = 8.2;

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args.length > 0 ? args[0] : "../../src/main/resources/assets/tc");
        make(root, "freight_closed_red_brown", "ussr_covered_wagon", SovietWagons::covered);
        make(root, "freight_open_red_brown", "ussr_gondola", SovietWagons::gondola);
        make(root, "tank_tank_wagon_grey", "ussr_tank_wagon", SovietWagons::tank);
        make(root, "freight_flat_cart_wood_logs", "ussr_timber_flat", SovietWagons::timber);
        make(root, "freight_nuke_flat", "ussr_nuke_flat", SovietWagons::nukeFlat);
    }

    /** What a car builder returns: its size, for the bounds and the coupling distance. */
    record Size(double couplerX, double halfWidth, double top) {}

    interface Builder { Size build(Kit k); }

    static void make(Path root, String model, String texture, Builder builder) throws Exception {
        Kit k = new Kit(5);
        frame = SURIK;
        frameDark = SURIK_DARK;
        Size size = builder.build(k);
        System.out.println(model + " overlaps: " + k.checkOverlaps());
        k.bake(1024);
        k.write(root.resolve("vehicle_models/" + model + ".json"), root.resolve("textures/ported/" + texture + ".png"));
        // the bounds in blocks before the stock scale, the rail at -0.74 (RollingStockRenderer.RAIL_DROP - 0.44)
        System.out.printf(Locale.ROOT, "  %s: bounds back %.3f front %.3f bottom -0.74 top %.3f width %.3f; optimalDistance %.2f; atlas %dx%d%n",
                model, -size.couplerX() / 16, size.couplerX() / 16, -0.74 + size.top() / 16, size.halfWidth() / 8,
                size.couplerX() / 16 - 0.025, k.atlasW, k.atlasH);
    }

    static Kit.Painter metal(Color c) { return Chme3.metal(c); }

    // ================================================================== shared running gear and frame

    /**
     * The underframe from end beam to end beam, the two bogies at ±{@code bogie}, SA-3 couplers whose heads end at
     * ±{@code coupler}, steps at the corners. {@code half} is the body's half length, {@code w} the frame's half width.
     */
    static void underframe(Kit k, double half, double w, double bogie, double coupler, boolean steps) {
        k.part("body");
        Kit.Skin sill = d -> d == Kit.Dir.PY ? null : metal(UNDER); // the top lies under the floor
        // centre sill (a pair of Z sections) and the side sills under the walls
        k.box(-half, 6.4, -1.3, half, FLOOR, 1.3, sill, "centresill");
        for (int s : new int[] {1, -1}) k.box(-half, 7.4, s > 0 ? w - 0.9 : -w, half, FLOOR, s > 0 ? w : -w + 0.9, sill, "sidesill");
        // bolsters over the bogies and two cross bearers between them
        for (double x : new double[] {-bogie, bogie}) {
            k.box(x - 1.2, 6.2, -w + 0.9, x + 1.2, FLOOR, w - 0.9, d -> d == Kit.Dir.PY ? null : metal(UNDER), "bolsterbeam");
        }
        for (double x : new double[] {-bogie / 3, bogie / 3}) {
            k.box(x - 0.5, 7.4, -w + 0.9, x + 0.5, FLOOR, w - 0.9, d -> d == Kit.Dir.PY ? null : metal(UNDER), "crossbearer");
        }
        // end beams with the coupler, hoses and the uncoupling lever
        for (int e : new int[] {1, -1}) {
            double x0 = e > 0 ? half : -half - 0.7, x1 = e > 0 ? half + 0.7 : -half;
            k.box(x0, 6.4, -w, x1, FLOOR, w, d -> d == Kit.Dir.PY ? metal(frameDark) : endBeam(), "endbeam");
            double face = e > 0 ? half + 0.7 : -half - 0.7;
            coupler(k, face, e, coupler);
            k.beam(Kit.v(face + e * 0.15, 8.6, 3.0), Kit.v(face + e * 1.1, 6.4, 3.4), 0.45, metal(HOSE), "hose");
            k.cylinder(2, face + e * 0.35, 8.9, 0.12, 0.12, -w + 0.6, 1.0, 6, metal(STEEL), metal(STEEL), metal(Kit.rgb(0x8d9094)), "lever");
            k.box(e > 0 ? face : face - 0.3, 8.7, -w + 0.4, e > 0 ? face + 0.3 : face, 9.1, -w + 0.7, Kit.all(metal(STEEL)), "leverbracket");
        }
        // air brake: reservoir, brake cylinder, distributor
        k.cylinder(0, 6.2, -4.8, 1.1, 1.1, -6.5, -1.5, 10, metal(UNDER), metal(UNDER), metal(Kit.rgb(0x33302d)), "reservoir");
        k.cylinder(0, 6.4, 3.8, 1.0, 1.0, 2.0, 4.6, 10, metal(UNDER), metal(UNDER), metal(Kit.rgb(0x33302d)), "brakecyl");
        k.box(5.4, 5.6, 2.8, 6.8, 7.4, 4.8, Kit.all(metal(Kit.rgb(0x33302d))), "distributor");
        k.beam(Kit.v(-half + 1, 7.0, 1.6), Kit.v(half - 1, 7.0, 1.6), 0.25, metal(Kit.rgb(0x3a3735)), "trainpipe");
        // steps and grab irons at the corners
        if (steps) {
            for (int e : new int[] {1, -1}) for (int s : new int[] {1, -1}) {
                double x = e * (half - 2.0), z = s * (w + 0.05), z1 = s * (w + 0.4);
                k.box(x - 1.1, 3.6, Math.min(z, z1), x - 0.85, FLOOR, Math.max(z, z1), Kit.all(metal(UNDER)), "stirrup");
                k.box(x + 0.85, 3.6, Math.min(z, z1), x + 1.1, FLOOR, Math.max(z, z1), Kit.all(metal(UNDER)), "stirrup");
                double zr0 = s * (w - 0.6), zr1 = s * (w + 0.4);
                k.box(x - 0.85, 3.6, Math.min(zr0, zr1), x + 0.85, 3.95, Math.max(zr0, zr1), Kit.all(metal(Kit.rgb(0x4a4744))), "step");
            }
        }
        for (int n = 0; n < 2; n++) bogie(k, n == 0 ? -bogie : bogie, n + 1);
        k.part("body");
    }

    /** The paint of the frame's end beams: red-brown, but the special flat's are olive. */
    static Color frame = SURIK, frameDark = SURIK_DARK;

    static Kit.Painter endBeam() {
        Color c = frame, dark = frameDark;
        return g -> {
            g.fill(c);
            g.rect(0, 0, g.w(), 0.35, dark);
            g.noise(0.04);
        };
    }

    /** An SA-3 automatic coupler: draft gear housing, shank and the knuckle head, ending at x = ±{@code head}. */
    static void coupler(Kit k, double face, int e, double head) {
        double s0 = face, s1 = e * (head - 1.4);
        k.box(Math.min(s0, s1), COUPLER_Y - 0.6, -0.6, Math.max(s0, s1), COUPLER_Y + 0.6, 0.6, Kit.all(metal(Kit.rgb(0x2b2b2b))), "shank");
        double h0 = e * (head - 1.4), h1 = e * head;
        k.box(Math.min(h0, h1), COUPLER_Y - 1.3, -1.5, Math.max(h0, h1), COUPLER_Y + 1.3, 1.1, Kit.all(metal(Kit.rgb(0x333333))), "knuckle");
        k.box(Math.min(h0, h1) + 0.3, COUPLER_Y + 1.3, -0.3, Math.max(h0, h1) - 0.3, COUPLER_Y + 1.7, 0.3, Kit.all(metal(Kit.rgb(0x333333))), "lock");
    }

    /** A ЦНИИ-Х3 bogie: two wheelsets, cast side frames with the spring set in the middle window, the bolster. */
    static void bogie(Kit k, double c, int n) {
        double[] axles = {c - WHEELBASE / 2, c + WHEELBASE / 2};
        for (int i = 0; i < 2; i++) {
            double ax = axles[i];
            k.part("wheels_" + n + "_" + i, "wheels", false, ax, AXLE_Y, 0);
            for (int s : new int[] {1, -1}) k.cylinder(2, ax, AXLE_Y, WHEEL_R, WHEEL_R, Math.min(s * 4.6, s * 5.8), Math.max(s * 4.6, s * 5.8), 16, Chme3.wheelFace(), Chme3.wheelFace(), Chme3.tread(), "wheel");
            k.cylinder(2, ax, AXLE_Y, 0.6, 0.6, -4.6, 4.6, 8, null, null, metal(Kit.rgb(0x3a3b3d)), "axle");
            k.part("body");
            for (int s : new int[] {1, -1}) {
                k.box(ax - 1.2, AXLE_Y - 1.2, Math.min(s * 6.0, s * 7.5), ax + 1.2, AXLE_Y + 1.3, Math.max(s * 6.0, s * 7.5), Kit.all(metal(BOGIE)), "axlebox");
                k.cylinder(2, ax, AXLE_Y, 0.75, 0.75, Math.min(s * 7.5, s * 7.8), Math.max(s * 7.5, s * 7.8), 10, Chme3.axleCap(), Chme3.axleCap(), metal(STEEL), "axlecap");
            }
        }
        // the side frames: top chord over the boxes, sloping arms down past the spring window to the tension member
        for (int s : new int[] {1, -1}) {
            double z0 = Math.min(s * 6.2, s * 7.3), z1 = Math.max(s * 6.2, s * 7.3), zm = s * 6.75;
            k.box(c - 5.4, 4.6, z0, c + 5.4, 5.6, z1, Kit.all(metal(BOGIE)), "chord");
            k.box(c - 2.0, 0.9, z0, c + 2.0, 1.7, z1, Kit.all(metal(BOGIE)), "tension");
            for (int e : new int[] {-1, 1}) {
                k.beam(Kit.v(c + e * 2.0, 1.3, zm), Kit.v(c + e * 4.2, 4.6, zm), 0.9, metal(BOGIE), "arm");
                k.box(c + e * 2.3 - 0.4, 1.7, z0, c + e * 2.3 + 0.4, 4.6, z1, Kit.all(metal(BOGIE)), "column");
            }
            // the spring set: five coils seen through the window
            k.box(c - 1.85, 1.7, Math.min(s * 6.35, s * 7.15), c + 1.85, 4.6, Math.max(s * 6.35, s * 7.15), Kit.all(Chme3.spring()), "springs");
            // brake shoes on the wheel treads
            for (double ax : axles) {
                double bx = ax + (ax < c ? 1 : -1) * (WHEEL_R + 0.25);
                k.box(bx - 0.25, AXLE_Y - 1.4, Math.min(s * 4.7, s * 5.7), bx + 0.25, AXLE_Y + 1.4, Math.max(s * 4.7, s * 5.7), Kit.all(metal(Kit.rgb(0x3a3735))), "shoe");
            }
        }
        k.box(c - 1.4, 4.4, -6.2, c + 1.4, 6.2, 6.2, Kit.all(metal(BOGIE)), "bolster");
    }

    // ================================================================== painters shared by the bodies

    /** Stencilling: the car number, and the data table (load, tare, volume) to its side. */
    static void stencil(Kit.G g, double x, double y, double z, String number, String[] table, Color c) {
        double[] at = g.at(x, y, z);
        g.text(number, at[0], at[1], 0.95, c, true);
        if (table != null) {
            for (int i = 0; i < table.length; i++) g.text(table[i], at[0], at[1] - 1.9 - i * 1.3, 0.85, c, false);
        }
    }

    static Kit.Painter paintedSteel(Color base) {
        return g -> {
            g.fill(base);
            g.noise(0.05);
        };
    }

    // ================================================================== 11-066 covered wagon

    static Size covered(Kit k) {
        double half = 25.2, w = 11.0, wall = 28.8, roofTop = 32.6, bogie = 15.0, coupler = 27.4;
        underframe(k, half, w - 0.5, bogie, coupler, true);
        // body: a steel box on the frame, the roof arched over it
        k.box(-half, FLOOR, -w, half, wall, w, d -> d == Kit.Dir.PY ? null : d == Kit.Dir.NY ? metal(UNDER) : coveredSide(half, w, wall), "body");
        double[][] roof = {{-w - 0.35, wall}, {w + 0.35, wall}, {w + 0.35, wall + 0.6}, {w - 2.5, roofTop - 0.9}, {w - 6.5, roofTop}, {-w + 6.5, roofTop}, {-w + 2.5, roofTop - 0.9}, {-w - 0.35, wall + 0.6}};
        k.prism(0, -half - 0.35, half + 0.35, roof, d -> d == Kit.Dir.NY ? metal(Kit.shade(ROOF, 0.6)) : roofPaint());
        // outside posts down the sides, the sliding door on its rails
        for (int s : new int[] {1, -1}) {
            for (double x = -half + 1.6; x < half - 1.0; x += 3.35) {
                if (Math.abs(x) < 5.6 || Math.abs(x + 12.5) < 3.6) continue;
                post(k, x, FLOOR, wall - 0.2, s, w, 0.35, 0.5);
            }
            double z0 = s > 0 ? w + 0.4 : -w - 0.8, z1 = s > 0 ? w + 0.8 : -w - 0.4;
            k.box(-3.9, FLOOR + 0.4, z0, 3.9, wall - 1.6, z1, Kit.all(doorPaint()), "door");
            double r0 = s > 0 ? w : -w - 1.0, r1 = s > 0 ? w + 1.0 : -w;
            k.box(-8.6, wall - 1.4, r0, 8.6, wall - 0.8, r1, d -> d == (s > 0 ? Kit.Dir.NZ : Kit.Dir.PZ) ? null : metal(SURIK_DARK), "doorrail");
            k.box(-8.6, FLOOR - 0.3, r0, 8.6, FLOOR + 0.2, r1, d -> d == (s > 0 ? Kit.Dir.NZ : Kit.Dir.PZ) ? null : metal(SURIK_DARK), "doorsill");
            k.box(-0.2, FLOOR + 6.0, s > 0 ? w + 0.8 : -w - 1.1, 0.2, FLOOR + 9.0, s > 0 ? w + 1.1 : -w - 0.8, Kit.all(metal(STEEL)), "doorhandle");
        }
        // the hand brake wheel on one end wall, ladder rungs on the other
        k.cylinder(0, 20.5, -6.0, 1.6, 1.6, half + 0.3, half + 0.55, 14, null, g -> { g.fill(Kit.rgb(0x1c1c1c)); g.ring(g.w() / 2, g.h() / 2, 1.35, Kit.rgb(0x3d3d3d), 3); }, metal(Kit.rgb(0x1c1c1c)), "brakewheel");
        k.box(half, 19.8, -6.3, half + 0.3, 21.2, -5.7, Kit.all(metal(UNDER)), "brakehub");
        for (double y = 11.5; y < wall - 1; y += 2.4) k.box(-half - 0.6, y, 6.6, -half, y + 0.3, 8.6, d -> d == Kit.Dir.PX ? null : metal(UNDER), "rung");
        return new Size(coupler, w + 1.1, roofTop);
    }

    static Kit.Painter coveredSide(double half, double w, double wall) {
        return g -> {
            g.fill(SURIK);
            Kit.Dir d = g.dir();
            g.rect(g.w(-99, FLOOR, -99, 99, FLOOR + 0.6, 99), SURIK_DARK);
            if (d == Kit.Dir.PZ || d == Kit.Dir.NZ) {
                double z = d == Kit.Dir.PZ ? w : -w;
                // the loading hatches high up near each end, then the stencilling
                for (double x : new double[] {-half + 4.5, half - 4.5}) {
                    Rectangle2D hatch = g.w(x - 1.6, wall - 4.2, z, x + 1.6, wall - 1.4, z);
                    g.rect(hatch, SURIK_DARK);
                    g.outline(hatch, Kit.shade(SURIK, 0.6), 1);
                }
                stencil(g, -12.5, 19.5, z, "24151687", new String[] {"68т  22,7т", "120м³"}, WHITE);
                Rectangle2D plate = g.w(9.5, 13.2, z, 15.5, 14.8, z);
                g.rect(plate, Kit.shade(SURIK, 0.85));
                g.text("ЗАКРЫТЬ ЛЮКИ", plate.getCenterX(), plate.getCenterY(), 0.55, WHITE, false);
            } else {
                // corrugated end walls
                for (double y = FLOOR + 1.8; y < wall - 1; y += 2.2) {
                    double[] a = g.at(0, y, -w + 1), b = g.at(0, y + 1.1, w - 1);
                    g.rect(a[0], a[1], b[0], b[1], Kit.shade(SURIK, 1.12));
                    g.rect(a[0], a[1], b[0], a[1] + 0.25, Kit.shade(SURIK, 0.75));
                }
            }
            g.noise(0.05);
        };
    }

    static Kit.Painter doorPaint() {
        return g -> {
            g.fill(SURIK);
            // pressed ribs on the door
            for (double b = 2.0; b < g.h() - 1; b += 3.2) {
                g.rect(0.4, b, g.w() - 0.4, b + 0.8, Kit.shade(SURIK, 1.1));
                g.rect(0.4, b, g.w() - 0.4, b + 0.18, Kit.shade(SURIK, 0.75));
            }
            g.outline(new Rectangle2D.Double(0, 0, g.w(), g.h()), SURIK_DARK, 1);
            g.noise(0.05);
        };
    }

    static Kit.Painter roofPaint() {
        return g -> {
            g.fill(ROOF);
            // the roof sheets' seams across the car
            for (double a = 1.5; a < g.w(); a += 3.35) g.rect(a, 0, a + 0.25, g.h(), Kit.shade(ROOF, 0.8));
            g.noise(0.06);
        };
    }

    /** A pressed post outside a side wall at ±z = {@code w}; {@code depth} out from it, {@code width} along it. */
    static void post(Kit k, double x, double y0, double y1, int s, double w, double depth, double width) {
        double z0 = s > 0 ? w : -w - depth, z1 = s > 0 ? w + depth : -w;
        k.box(x - width / 2, y0, z0, x + width / 2, y1, z1, Kit.all(metal(Kit.shade(SURIK, 0.92))), "post");
    }

    // ================================================================== 12-532 gondola

    static Size gondola(Kit k) {
        double half = 24.2, w = 11.0, top = 24.4, bogie = 14.2, coupler = 26.4, t = 0.5;
        underframe(k, half, w - 0.5, bogie, coupler, true);
        Kit.Painter inner = g -> { g.fill(Kit.shade(SURIK, 0.72)); g.noise(0.08); };
        // side walls, then the end doors between them, the floor
        for (int s : new int[] {1, -1}) {
            double z0 = s > 0 ? w - t : -w, z1 = s > 0 ? w : -w + t;
            Kit.Dir out = s > 0 ? Kit.Dir.PZ : Kit.Dir.NZ;
            k.box(-half, FLOOR, z0, half, top, z1, d -> d == Kit.Dir.NY ? metal(UNDER) : d == out ? gondolaSide(half, s * w, top) : d == Kit.Dir.PY ? metal(SURIK_DARK) : d == Kit.Dir.PX || d == Kit.Dir.NX ? paintedSteel(SURIK) : inner, "side");
            // the stanchions outside, under the top chord
            for (double x = -half + 3.0; x <= half - 2.9; x += (2 * half - 6.0) / 7) post(k, x, FLOOR - 0.6, top - 0.9, s, w, 0.45, 0.7);
            double c0 = s > 0 ? w : -w - 0.5, c1 = s > 0 ? w + 0.5 : -w;
            k.box(-half, top - 0.9, c0, half, top, c1, Kit.all(metal(SURIK_DARK)), "topchord");
            // the ladder at the right-hand end
            for (double y = FLOOR + 1.8; y < top - 1.5; y += 2.3) k.box(half - 3.0, y, s > 0 ? w + 0.5 : -w - 1.0, half - 1.2, y + 0.3, s > 0 ? w + 1.0 : -w - 0.5, Kit.all(metal(UNDER)), "rung");
        }
        for (int e : new int[] {1, -1}) {
            double x0 = e > 0 ? half - t : -half, x1 = e > 0 ? half : -half + t;
            Kit.Dir out = e > 0 ? Kit.Dir.PX : Kit.Dir.NX;
            k.box(x0, FLOOR, -w + t, x1, top, w - t, d -> d == Kit.Dir.NY ? metal(UNDER) : d == out ? gondolaEnd() : d == Kit.Dir.PY ? metal(SURIK_DARK) : inner, "enddoor");
        }
        k.box(-half + t, FLOOR, -w + t, half - t, FLOOR + 0.5, w - t, d -> d == Kit.Dir.PY ? g -> { g.fill(Kit.shade(SURIK, 0.55)); for (double a = 0; a < g.w(); a += 1.6) g.rect(a, 0, a + 0.12, g.h(), Kit.shade(SURIK, 0.45)); g.noise(0.1); } : d == Kit.Dir.NY ? metal(UNDER) : null, "floor");
        // the load: a heap that rises with the filled slots (see VehicleModel.CargoStage)
        heap(k, half - t - 0.1, w - t - 0.1, FLOOR + 0.5, top - 0.7, 21);
        return new Size(coupler, w + 0.5, top);
    }

    static Kit.Painter gondolaSide(double half, double z, double top) {
        return g -> {
            g.fill(SURIK);
            // the fourteen floor hatches along the bottom, hinged at the top
            for (int i = 0; i < 7; i++) {
                double x0 = -half + 3.0 + i * (2 * half - 6.0) / 7;
                double x1 = x0 + (2 * half - 6.0) / 7;
                Rectangle2D h = g.w(x0 + 0.5, FLOOR, z, x1 - 0.5, FLOOR + 2.2, z);
                g.rect(h, Kit.shade(SURIK, 0.88));
                g.outline(h, SURIK_DARK, 1);
            }
            stencil(g, -half + 3.0 + (2 * half - 6.0) / 14, 18.6, z, "60231577", new String[] {"69т  22,0т", "73м³"}, WHITE);
            g.noise(0.06);
        };
    }

    static Kit.Painter gondolaEnd() {
        return g -> {
            g.fill(SURIK);
            for (double b = 2.6; b < g.h() - 1.5; b += 3.0) {
                g.rect(0.3, b, g.w() - 0.3, b + 0.7, Kit.shade(SURIK, 1.12));
                g.rect(0.3, b, g.w() - 0.3, b + 0.18, SURIK_DARK);
            }
            g.noise(0.05);
        };
    }

    /**
     * A heap of loose load filling the body from {@code floor} to {@code full}, raised by the filled slot count from
     * one slot (a thin layer) to {@code slots} (heaped above the walls) and hidden when empty.
     */
    static void heap(Kit k, double hx, double hz, double floor, double full, int slots) {
        Kit.Part heap = k.part("load", "body", false, 0, 0, 0);
        double sink = full - floor - 0.6, step = sink / (slots - 1) / 16.0, base = -sink / 16.0;
        heap.cargo = String.format(Locale.ROOT, "[[1,%d,[1,0,0,0,0,1,0,0,0,0,1,0,0,%s,0,1],[0,0,0,0,0,0,0,0,0,0,0,0,0,%s,0,0]]]", slots, Json.num(base), Json.num(step));
        k.box(-hx, full - 1.0, -hz, hx, full, hz, d -> d == Kit.Dir.PY ? ErTender.coalTop() : d == Kit.Dir.NY ? null : g -> g.fill(Kit.rgb(0x141416)), "slab");
        double[][] crown = {{-hx + 0.4, full}, {hx - 0.4, full}, {hx - 5.0, full + 1.8}, {-hx + 5.0, full + 1.8}};
        k.prism(2, -hz + 0.8, hz - 0.8, crown, d -> d == Kit.Dir.NY ? null : ErTender.coalTop());
        double[][] ridge = {{-hx + 6.0, full + 1.8}, {hx - 6.0, full + 1.8}, {hx - 9.5, full + 2.9}, {-hx + 9.5, full + 2.9}};
        k.prism(2, -hz + 3.2, hz - 3.2, ridge, d -> d == Kit.Dir.NY ? null : ErTender.coalTop());
        k.part("body");
    }

    // ================================================================== 15-1443 petrol tank wagon

    static Size tank(Kit k) {
        // 15% larger than the stock car and then 12% longer, on the same bogies: the barrel still rests on the deck
        double half = 25.5, w = 11.2, bogie = 16.2, coupler = 27.9, r = 11.5, cy = FLOOR + 0.4 + r, barrel = 23.4;
        underframe(k, half, w - 0.6, bogie, coupler, true);
        // the frame deck the tank lies on, with its cradles and hold-down bands
        k.box(-half, FLOOR, -w + 0.6, half, FLOOR + 0.4, w - 0.6, d -> d == Kit.Dir.NY ? metal(UNDER) : metal(UNDER), "deck");
        for (double x : new double[] {-14.8, 14.8}) {
            k.box(x - 1.0, FLOOR + 0.4, -7.4, x + 1.0, cy - r + 2.4, 7.4, d -> d == Kit.Dir.NY ? null : metal(UNDER), "cradle");
            k.cylinder(0, cy, 0, r + 0.12, r + 0.12, x - 0.3, x + 0.3, 28, metal(Kit.rgb(0x3a3b3d)), metal(Kit.rgb(0x3a3b3d)), metal(Kit.rgb(0x3a3b3d)), "band");
        }
        // the barrel with dished heads
        k.cylinder(0, cy, 0, r, r, -barrel, barrel, 28, null, null, tankBarrel(barrel, r), "barrel");
        for (int e : new int[] {1, -1}) {
            double x0 = e * barrel, x1 = e * (barrel + 1.6);
            k.cylinder(0, cy, 0, e > 0 ? r : r * 0.72, e > 0 ? r * 0.72 : r, Math.min(x0, x1), Math.max(x0, x1), 28, e < 0 ? tankHead() : null, e > 0 ? tankHead() : null, paintedSteel(TANK), "head");
        }
        // the dome with its filler hatch, the walkway and railings round it, ladders up both sides
        double top = cy + r;
        k.cylinder(1, 0, 0, 3.2, 3.2, top - 0.8, top + 2.4, 20, null, g -> { g.fill(Kit.shade(TANK, 0.95)); g.ring(g.w() / 2, g.h() / 2, 2.2, Kit.shade(TANK, 0.7), 2); g.disc(g.w() / 2, g.h() / 2, 1.2, Kit.shade(TANK, 0.85)); }, paintedSteel(TANK), "dome");
        k.box(-5.0, top - 0.3, -3.4, 5.0, top + 0.05, 3.4, d -> d == Kit.Dir.NY ? metal(Kit.rgb(0x2f3133)) : g -> { g.fill(Kit.rgb(0x4a4c4e)); for (double a = 0; a < g.w(); a += 0.6) g.rect(a, 0, a + 0.2, g.h(), Kit.rgb(0x2f3133)); g.noAo(); }, "walkway");
        for (int s : new int[] {1, -1}) {
            k.cylinder(0, top + 3.4, s * 3.3, 0.14, 0.14, -5.0, 5.0, 6, metal(STEEL), metal(STEEL), metal(STEEL), "rail");
            for (double x : new double[] {-5.0, 0.0, 5.0}) k.box(x - 0.12, top + 0.05, s * 3.3 - 0.12, x + 0.12, top + 3.4, s * 3.3 + 0.12, Kit.all(metal(STEEL)), "stanchion");
            // ladder from the frame up the barrel's side to the walkway
            double zl = s * (r + 0.4);
            k.beam(Kit.v(-1.0, FLOOR + 0.4, zl), Kit.v(-1.0, top + 0.05, s * 3.4), 0.22, metal(STEEL), "ladderside");
            k.beam(Kit.v(1.0, FLOOR + 0.4, zl), Kit.v(1.0, top + 0.05, s * 3.4), 0.22, metal(STEEL), "ladderside");
            for (double y = FLOOR + 2.0; y < top - 0.5; y += 2.2) {
                double zz = s * ladderZ(y, cy, r);
                k.cylinder(0, y, zz, 0.12, 0.12, -1.0, 1.0, 6, metal(STEEL), metal(STEEL), metal(STEEL), "ladderrung");
            }
        }
        return new Size(coupler, w, top + 3.4);
    }

    /** Where the ladder (a straight line from the frame edge to the walkway) is across the car at height y. */
    static double ladderZ(double y, double cy, double r) {
        double y0 = FLOOR + 0.4, z0 = r + 0.4, y1 = cy + r + 0.05, z1 = 3.4;
        return z0 + (z1 - z0) * (y - y0) / (y1 - y0);
    }

    static Kit.Painter tankBarrel(double barrel, double r) {
        return g -> {
            g.fill(TANK);
            // the band shading towards the bottom, the seams round the barrel
            for (double a : new double[] {-11.6, 0.0, 11.6}) {
                double u = a + barrel;
                g.rect(u - 0.12, 0, u + 0.12, g.h(), Kit.shade(TANK, 0.85));
            }
            // the number and the volume across the barrel's middle on both sides; the band runs round from
            // the top (b = 0) towards +z, so the +z side is flipped top to bottom and the -z side end to end
            double quarter = g.h() / 4;
            for (int side = 0; side < 2; side++) {
                double b = side == 0 ? quarter : 3 * quarter;
                double a = g.w() / 2;
                AffineTransform old = g.g.getTransform();
                g.g.translate(a, b);
                g.g.scale(side == 0 ? 1 : -1, side == 0 ? -1 : 1);
                g.g.translate(-a, -b);
                // no cargo name: the car carries any fluid. Its volume is the tankCapacity in vehicles.json, 120000 mB =
                // 120 buckets = 120 m³; the ladder runs up between the number and the volume
                g.text("74034411", a - 8.0, b, 1.4, Kit.rgb(0x1a1a1a), true);
                g.text("ОБЪЁМ", a + 8.0, b + 0.9, 0.9, Kit.rgb(0x1a1a1a), false);
                g.text("120 м³", a + 8.0, b - 0.9, 1.4, Kit.rgb(0x1a1a1a), true);
                g.g.setTransform(old);
            }
            g.noise(0.04);
        };
    }

    static Kit.Painter tankHead() {
        return g -> {
            double a = g.w() / 2, b = g.h() / 2, r = Math.min(a, b);
            g.fill(TANK);
            g.ring(a, b, r * 0.7, Kit.shade(TANK, 0.86), 2);
            g.disc(a, b, r * 0.18, Kit.shade(TANK, 0.8));
            g.noise(0.04);
        };
    }

    // ================================================================== 13-401 flat wagon for timber

    static Size timber(Kit k) {
        double half = 25.0, w = 10.0, bogie = 14.6, coupler = 27.2, deck = FLOOR + 0.6, board = deck + 3.2, stake = deck + 16.0;
        underframe(k, half, w - 0.6, bogie, coupler, true);
        // the planked deck, the low steel side boards and end boards, folded up
        k.box(-half, FLOOR, -w + 0.4, half, deck, w - 0.4, d -> d == Kit.Dir.NY ? metal(UNDER) : d == Kit.Dir.PY ? deckPaint() : endBeam(), "deck");
        for (int s : new int[] {1, -1}) {
            double z0 = s > 0 ? w - 0.4 : -w, z1 = s > 0 ? w : -w + 0.4;
            k.box(-half, FLOOR, z0, half, board, z1, d -> d == Kit.Dir.NY ? metal(UNDER) : d == (s > 0 ? Kit.Dir.PZ : Kit.Dir.NZ) ? flatSide(half, s * w) : metal(SURIK), "sideboard");
            // stakes in their pockets along the sides, for the timber
            for (int i = 0; i < 7; i++) {
                double x = -half + 2.0 + i * (2 * half - 4.0) / 6;
                double p0 = s > 0 ? w : -w - 0.8, p1 = s > 0 ? w + 0.8 : -w;
                k.box(x - 0.6, FLOOR - 0.8, p0, x + 0.6, FLOOR + 0.6, p1, Kit.all(metal(UNDER)), "pocket");
                k.box(x - 0.35, FLOOR + 0.6, s > 0 ? w + 0.1 : -w - 0.7, x + 0.35, stake, s > 0 ? w + 0.7 : -w - 0.1, Kit.all(stakePaint()), "stake");
            }
        }
        for (int e : new int[] {1, -1}) {
            double x0 = e > 0 ? half - 0.4 : -half, x1 = e > 0 ? half : -half + 0.4;
            k.box(x0, deck, -w + 0.4, x1, board, w - 0.4, Kit.all(metal(SURIK)), "endboard");
        }
        // the load: four layers of logs in two bunches, each layer appearing as the slots fill
        int[] from = {1, 6, 11, 15};
        double rLog = 1.2;
        for (int layer = 0; layer < 4; layer++) {
            Kit.Part logs = k.part("logs_" + layer, "body", false, 0, 0, 0);
            logs.cargo = "[[" + from[layer] + ",18,[1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1],[0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0]]]";
            double y = deck + rLog + layer * rLog * 1.75;
            int across = layer % 2 == 0 ? 7 : 6;
            double z0 = -(across - 1) * rLog;
            Random rnd = new Random(31 + layer);
            for (int bunch = 0; bunch < 2; bunch++) {
                double x0 = bunch == 0 ? -half + 0.8 : 0.4, x1 = bunch == 0 ? -0.4 : half - 0.8;
                for (int i = 0; i < across; i++) {
                    double r = rLog * (0.88 + rnd.nextDouble() * 0.1), jitter = (rnd.nextDouble() - 0.5) * 0.6;
                    k.cylinder(0, y + r - rLog, z0 + i * 2 * rLog, r, r, x0 + jitter, x1 + jitter, 8, logEnd(), logEnd(), bark(rnd.nextLong()), "log");
                }
            }
        }
        k.part("body");
        return new Size(coupler, w + 0.7, stake);
    }

    static Kit.Painter deckPaint() {
        return g -> {
            g.fill(WOOD);
            for (double b = 0; b < g.h(); b += 1.25) g.rect(0, b, g.w(), b + 0.12, Kit.shade(WOOD, 0.65));
            Random r = new Random(5);
            for (int i = 0; i < 60; i++) {
                double a = r.nextDouble() * g.w(), b = r.nextDouble() * g.h();
                g.rect(a, b, a + 0.8 + r.nextDouble() * 2, b + 0.1, Kit.shade(WOOD, 0.85));
            }
            g.noise(0.08);
        };
    }

    static Kit.Painter flatSide(double half, double z) {
        return g -> {
            g.fill(SURIK);
            for (double x = -half + 6.0; x < half - 4; x += 8.0) {
                double[] a = g.at(x, FLOOR + 1.6, z);
                g.rect(a[0] - 0.4, a[1] - 0.9, a[0] + 0.4, a[1] + 0.9, SURIK_DARK);
            }
            double gap = (2 * half - 4.0) / 6;
            double[] at = g.at(-half + 2.0 + gap / 2, FLOOR + 1.9, z);
            g.text("43067220", at[0], at[1], 1.0, WHITE, true);
            double[] at2 = g.at(half - 2.0 - gap / 2, FLOOR + 1.9, z);
            g.text("70т  21,4т", at2[0], at2[1], 0.9, WHITE, false);
            g.noise(0.05);
        };
    }

    static Kit.Painter stakePaint() {
        return g -> {
            g.fill(Kit.rgb(0x2c2826));
            g.noise(0.06);
        };
    }

    static Kit.Painter bark(long seed) {
        return g -> {
            Random r = new Random(seed);
            g.fill(Kit.rgb(0x5a4330));
            for (int i = 0; i < 40; i++) {
                double a = r.nextDouble() * g.w(), b = r.nextDouble() * g.h();
                g.rect(a, b, a + 1.0 + r.nextDouble() * 3, b + 0.15, r.nextBoolean() ? Kit.rgb(0x3e2e21) : Kit.rgb(0x6e5640));
            }
            g.noise(0.1);
        };
    }

    static Kit.Painter logEnd() {
        return g -> {
            double a = g.w() / 2, b = g.h() / 2, r = Math.min(a, b);
            g.fill(Kit.rgb(0x5a4330));
            g.disc(a, b, r * 0.86, Kit.rgb(0xc9a46e));
            g.ring(a, b, r * 0.55, Kit.rgb(0xa9844f), 1);
            g.ring(a, b, r * 0.3, Kit.rgb(0xa9844f), 1);
            g.disc(a, b, r * 0.1, Kit.rgb(0x8a6a3e));
            g.noAo();
        };
    }

    // ================================================================== special flat for the Gadget

    static final Color OLIVE = Kit.rgb(0x4d5638), OLIVE_DARK = Kit.rgb(0x3a412a), PLATE = Kit.rgb(0x5f6265),
            YELLOW = Kit.rgb(0xd9b21f), DISPLAY = Kit.rgb(0x140d0b), LED = Kit.rgb(0xff3b24);

    /** Where the bomb stands: its stand's centre along the car, and the top of its cradle. NukeFlatRenderer uses both. */
    static final double BOMB_X = 2.5, CRADLE_TOP = FLOOR + 0.6 + 0.8;

    /**
     * An all-steel special flat for NTM's Gadget: a short four-axle frame in olive, a chequer-plate deck, a steel
     * cradle the bomb's stand sits in, and the firing desk at one end with the timer display. The bomb itself is
     * NTM's model, drawn by the renderer as it is assembled; the tie-downs appear with its first part.
     */
    static Size nukeFlat(Kit k) {
        double half = 18.5, w = 10.6, bogie = 11.0, coupler = 20.7, deck = FLOOR + 0.6, lip = deck + 0.9;
        frame = OLIVE;
        frameDark = OLIVE_DARK;
        underframe(k, half, w - 0.6, bogie, coupler, true);
        k.box(-half, FLOOR, -w + 0.4, half, deck, w - 0.4, d -> d == Kit.Dir.NY ? metal(UNDER) : d == Kit.Dir.PY ? chequer() : endBeam(), "deck");
        // side channels with a low lip, stencilled
        for (int s : new int[] {1, -1}) {
            double z0 = s > 0 ? w - 0.4 : -w, z1 = s > 0 ? w : -w + 0.4;
            Kit.Dir out = s > 0 ? Kit.Dir.PZ : Kit.Dir.NZ;
            k.box(-half, FLOOR, z0, half, lip, z1, d -> d == Kit.Dir.NY ? metal(UNDER) : d == out ? nukeSide(half, s * w) : d == Kit.Dir.PY ? metal(OLIVE_DARK) : paintedSteel(OLIVE), "sidechannel");
            // tie-down lugs inside the channel
            for (double x : new double[] {BOMB_X - 9.5, BOMB_X + 9.5}) {
                double l0 = s > 0 ? w - 1.4 : -w + 0.4, l1 = s > 0 ? w - 0.4 : -w + 1.4;
                k.box(x - 0.5, deck, l0, x + 0.5, deck + 1.4, l1, d -> d == Kit.Dir.NY ? null : metal(STEEL), "lug");
            }
        }
        for (int e : new int[] {1, -1}) {
            double x0 = e > 0 ? half - 0.4 : -half, x1 = e > 0 ? half : -half + 0.4;
            Kit.Dir out = e > 0 ? Kit.Dir.PX : Kit.Dir.NX;
            k.box(x0, deck, -w + 0.4, x1, lip, w - 0.4, d -> d == out ? hazard() : d == Kit.Dir.NY ? null : metal(OLIVE_DARK), "endlip");
        }
        // the cradle: a steel pallet with chocks along the stand's feet
        k.box(BOMB_X - 9.0, deck, -6.0, BOMB_X + 9.0, CRADLE_TOP, 6.0, d -> d == Kit.Dir.NY ? null : d == Kit.Dir.PY ? metal(Kit.shade(PLATE, 0.8)) : metal(Kit.rgb(0x44474a)), "cradle");
        for (int s : new int[] {1, -1}) {
            double c0 = s > 0 ? 4.7 : -5.7, c1 = s > 0 ? 5.7 : -4.7;
            k.box(BOMB_X - 8.4, CRADLE_TOP, c0, BOMB_X + 8.4, CRADLE_TOP + 1.0, c1, d -> d == Kit.Dir.NY ? null : metal(Kit.rgb(0x3b3e41)), "chock");
        }
        for (int e : new int[] {1, -1}) {
            double x0 = e > 0 ? BOMB_X + 8.4 : BOMB_X - 9.0, x1 = e > 0 ? BOMB_X + 9.0 : BOMB_X - 8.4;
            k.box(x0, CRADLE_TOP, -5.7, x1, CRADLE_TOP + 1.0, 5.7, d -> d == Kit.Dir.NY ? null : metal(Kit.rgb(0x3b3e41)), "endchock");
        }
        // the firing desk: a steel cabinet with its panel to both sides
        double c0 = -half + 0.6, c1 = -half + 5.6, top = deck + 11.0;
        k.box(c0, deck, -6.4, c1, top, 6.4, d -> d == Kit.Dir.PZ || d == Kit.Dir.NZ ? firingPanel() : d == Kit.Dir.PY ? metal(OLIVE_DARK) : d == Kit.Dir.NY ? null : cabinetFace(), "desk");
        k.box(c0 - 0.3, top, -6.7, c1 + 0.3, top + 0.6, 6.7, d -> d == Kit.Dir.NY ? metal(UNDER) : metal(OLIVE_DARK), "desktop");
        k.box(c1 - 1.5, top + 0.6, -4.2, c1 - 0.3, top + 0.9, -3.0, d -> d == Kit.Dir.NY ? null : metal(UNDER), "beaconbase");
        k.cylinder(1, (c1 - 0.9), -3.6, 0.45, 0.45, top + 0.9, top + 1.9, 8, metal(Kit.rgb(0x8a1d14)), metal(Kit.rgb(0xe0402a)), metal(Kit.rgb(0xc4271b)), "beacon");
        // the firing cable from the desk to the cradle, laid along the deck
        k.box(c1, deck, -0.25, BOMB_X - 9.0, deck + 0.4, 0.25, d -> d == Kit.Dir.NY || d == Kit.Dir.NX || d == Kit.Dir.PX ? null : metal(HOSE), "cable");
        // a low end rail at the far end
        for (int s : new int[] {1, -1}) k.box(half - 1.2, lip, s * 8.4 - 0.35, half - 0.5, deck + 6.0, s * 8.4 + 0.35, d -> d == Kit.Dir.NY ? null : metal(OLIVE_DARK), "railpost");
        k.box(half - 1.2, deck + 6.0, -8.75, half - 0.5, deck + 6.6, 8.75, Kit.all(metal(YELLOW)), "endrail");
        // the tie-down straps over the stand, there as soon as the first part of the bomb is in
        Kit.Part straps = k.part("straps", "body", false, 0, 0, 0);
        straps.cargo = "[[1,6,[1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1],[0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0]]]";
        for (int s : new int[] {1, -1}) for (int e : new int[] {1, -1}) {
            k.beam(Kit.v(BOMB_X + e * 9.5, deck + 1.0, s * (w - 0.9)), Kit.v(BOMB_X + e * 7.4, CRADLE_TOP + 1.6, s * 5.0), 0.3, metal(Kit.rgb(0xb08a2a)), "strap");
        }
        k.part("body");
        return new Size(coupler, w + 0.4, top + 1.9);
    }

    static Kit.Painter chequer() {
        return g -> {
            g.fill(PLATE);
            for (double a = 0; a < g.w(); a += 1.0) {
                for (double b = 0; b < g.h(); b += 1.0) {
                    boolean flip = ((int) Math.round(a) + (int) Math.round(b)) % 2 == 0;
                    if (flip) g.rect(a + 0.2, b + 0.42, a + 0.8, b + 0.58, Kit.shade(PLATE, 1.25));
                    else g.rect(a + 0.42, b + 0.2, a + 0.58, b + 0.8, Kit.shade(PLATE, 1.25));
                }
            }
            g.noise(0.07);
        };
    }

    static Kit.Painter nukeSide(double half, double z) {
        return g -> {
            g.fill(OLIVE);
            double[] at = g.at(-half + 7.0, FLOOR + 0.75, z);
            g.text("59407715", at[0], at[1], 0.85, WHITE, true);
            double[] at2 = g.at(half - 8.0, FLOOR + 0.75, z);
            g.text("С ГОРКИ НЕ СПУСКАТЬ", at2[0], at2[1], 0.7, YELLOW, true);
            g.noise(0.05);
        };
    }

    static Kit.Painter hazard() {
        return g -> {
            g.chevrons(new Rectangle2D.Double(-1, -1, g.w() + 2, g.h() + 2), YELLOW, Kit.rgb(0x1b1b1b), 0.9);
            g.noise(0.04);
        };
    }

    static Kit.Painter cabinetFace() {
        return g -> {
            g.fill(OLIVE);
            g.rect(0.4, 0.4, g.w() - 0.4, g.h() - 0.4, Kit.shade(OLIVE, 0.9));
            g.noise(0.05);
        };
    }

    /** The desk's panel: the timer display, the arming key and lamps, the red firing button, the warning stripe. */
    static Kit.Painter firingPanel() {
        return g -> {
            double W = g.w(), H = g.h();
            g.fill(OLIVE);
            g.rect(0.5, 0.5, W - 0.5, H - 0.5, Kit.shade(OLIVE, 0.85));
            g.rect(W * 0.12, H * 0.62, W * 0.88, H * 0.84, Kit.rgb(0x2a2a2a));
            g.rect(W * 0.16, H * 0.65, W * 0.84, H * 0.81, DISPLAY);
            g.text("00:10", W * 0.5, H * 0.73, H * 0.1, LED, true);
            g.disc(W * 0.25, H * 0.46, 0.6, Kit.rgb(0x9a9a9a));
            g.rect(W * 0.25 - 0.1, H * 0.46 - 0.45, W * 0.25 + 0.1, H * 0.46 + 0.45, Kit.rgb(0x333333));
            g.disc(W * 0.45, H * 0.51, 0.3, Kit.rgb(0x3cd23c));
            g.disc(W * 0.45, H * 0.41, 0.3, Kit.rgb(0xe8a020));
            g.rect(W * 0.6, H * 0.34, W * 0.86, H * 0.56, YELLOW);
            g.disc(W * 0.73, H * 0.45, 0.8, Kit.rgb(0xc4271b));
            g.chevrons(new Rectangle2D.Double(0.5, 0.5, W - 1.0, H * 0.14), YELLOW, Kit.rgb(0x1b1b1b), 0.6);
            g.text("ПОДРЫВ", W * 0.5, H * 0.93, H * 0.05, WHITE, true);
            g.noise(0.04);
        };
    }
}
