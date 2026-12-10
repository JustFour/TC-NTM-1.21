package traincraft.client.render.models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import traincraft.TestPaths;

/**
 * Puts a rider where the game would and looks at the model around them: a vertical line through the middle of the
 * car must meet the floor (or a bench) just under the rider and leave room for their head above it. It reads the seat height
 * from each work cart's source, the renderer's placement of the model from FleetRenderers, and the model itself,
 * so a rider sitting in the roof or under the floor is caught without starting the game.
 */
class SeatTest {
    /** Mirrors RollingStockRenderer.RAIL_DROP. */
    private static final double RAIL_DROP = -0.30;
    /**
     * Where the rider's seat ends up below the seat point, in blocks before the stock scale: the game puts the feet
     * 0.6 below the attachment point (the seat point less 0.4, see driverFeetOffset), a sitting player's seat is 0.625
     * above the feet, and the offset is scaled by 1.12 while the player is not.
     */
    private static final double SIT = 0.4 - 0.025 / 1.12;
    /** How far the rider's seat may sit off what it rests on: half a pixel into it to a pixel and a half above. */
    private static final double SINK = 0.5 / 16, HOVER = 1.5 / 16;
    /** The top of a sitting player's head above the seat point, unscaled: feet + 1.8. */
    private static final double HEAD_TOP = -0.4 + 1.2 / 1.12;

    private static final Path SRC = TestPaths.projectDir().resolve("src/main/java/traincraft");

    @Test
    void workCartRidersSitOnTheFloorUnderTheRoof() throws IOException {
        Map<String, Double> seats = workCartSeats();
        assertEquals(8, seats.size(), "work carts found: " + seats.keySet());
        String renderers = Files.readString(SRC.resolve("client/render/FleetRenderers.java"));
        List<String> problems = new ArrayList<>();
        for (var seat : seats.entrySet()) check(renderers, seat.getKey(), seat.getValue(), 0.0, 0.0, problems);
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    /** The remade locomotives' drivers, with the seat read from driverSeat(passenger, distance, height).add(side). */
    @Test
    void driversSitOnTheirSeatsUnderTheCabRoof() throws IOException {
        String renderers = Files.readString(SRC.resolve("client/render/FleetRenderers.java"));
        Pattern seat = Pattern.compile(
                "driverSeat\\(passenger, (-?[0-9.]+), (-?[0-9.]+)\\)\\.add\\((-?)Math\\.cos\\(side\\) \\* (-?[0-9.]+)");
        Map<String, String> locos = Map.of(
                "er_ussr", "ErUssrLocomotiveEntity", "chme3", "Chme3LocomotiveEntity", "vl10", "Vl10LocomotiveEntity");
        List<String> problems = new ArrayList<>();
        for (var loco : locos.entrySet()) {
            Matcher m = seat.matcher(Files.readString(SRC.resolve("vehicle/entity/" + loco.getValue() + ".java")));
            assertTrue(m.find(), loco.getValue() + " seats its driver with driverSeat(...).add(...)");
            // driverSeat's distance runs along the heading + 90 degrees, which is the model's -x; the side offset
            // along (cos yaw, sin yaw) is the model's +z
            double x = -Double.parseDouble(m.group(1));
            double z = (m.group(3).isEmpty() ? 1 : -1) * Double.parseDouble(m.group(4));
            check(renderers, loco.getKey(), Double.parseDouble(m.group(2)), x, z, problems);
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    /** A rider at seat height h over the column (x, z) in the model's axes; all in blocks from the entity. */
    private static void check(String renderers, String name, double h, double x, double z, List<String> problems)
            throws IOException {
        Matcher m = Pattern.compile("RollingStockRenderer<>\\(context, \"" + name
                + "\", [^\\n]*\\n\\s*new float\\[\\] \\{([^}]*)\\}, new float\\[\\] \\{([^}]*)\\}, new float\\[\\] \\{([^}]*)\\}")
                .matcher(renderers);
        assertTrue(m.find(), "renderer for " + name);
        List<Double> hits = crossings(name, floats(m.group(1)), floats(m.group(2)), floats(m.group(3)), x, z);
        double bottom = h - SIT;
        double below = hits.stream().filter(y -> y <= bottom + SINK).max(Double::compare).orElse(Double.NaN);
        double above = hits.stream().filter(y -> y > below + 1e-6).min(Double::compare).orElse(Double.POSITIVE_INFINITY);
        if (Double.isNaN(below)) {
            problems.add(String.format("%s: nothing under the rider, who is below the floor (seat %.3f, surfaces %s)",
                    name, h, hits));
        } else if (bottom - below > HOVER) {
            problems.add(String.format("%s: the rider sits %.1f px above the floor at %.3f (seat %.3f, surfaces %s)",
                    name, (bottom - below) * 16, below, h, hits));
        }
        if (above < h + HEAD_TOP) {
            problems.add(String.format("%s: the roof at %.3f is %.1f px into the rider's head (seat %.3f)",
                    name, above, (h + HEAD_TOP - above) * 16, h));
        }
    }

    /** Entity id to seat height, for every work cart that declares one. */
    private static Map<String, Double> workCartSeats() throws IOException {
        String registry = Files.readString(SRC.resolve("bootstrap/EntityRegistry.java"));
        Matcher ids = Pattern.compile("stock\\(\"(\\w+)\", (\\w+WorkCartEntity)::new\\)").matcher(registry);
        Map<String, Double> seats = new TreeMap<>();
        Pattern height = Pattern.compile("double seatHeight\\(\\) \\{\\s*return (-?[0-9.]+);");
        while (ids.find()) {
            String source = Files.readString(SRC.resolve("vehicle/entity/" + ids.group(2) + ".java"));
            Matcher h = height.matcher(source);
            assertTrue(h.find(), ids.group(2) + " declares its seat height");
            seats.put(ids.group(1), Double.parseDouble(h.group(1)));
        }
        return seats;
    }

    private static double[] floats(String list) {
        String[] parts = list.split(",");
        double[] out = new double[parts.length];
        for (int i = 0; i < parts.length; i++) out[i] = Double.parseDouble(parts[i].trim().replace("F", ""));
        return out;
    }

    /** Heights, in blocks above the entity before the stock scale, where the model crosses the vertical line at (x, z). */
    private static List<Double> crossings(String name, double[] t, double[] r, double[] s, double x, double z) throws IOException {
        VehicleModel model;
        try (var reader = Files.newBufferedReader(TestPaths.mainResource("assets/tc/vehicle_models/" + name + ".json"))) {
            model = VehicleModel.read(reader);
        }
        List<Double> ys = new ArrayList<>();
        for (VehicleModel.Part part : model.parts()) {
            List<double[]> quad = new ArrayList<>();
            for (VehicleModel.Vertex v : part.vertices()) {
                double[] p = place(part, v, t, r, s);
                quad.add(new double[] {p[0] - x, p[1], p[2] - z});
                if (quad.size() == 4) {
                    hit(quad.get(0), quad.get(1), quad.get(2), ys);
                    hit(quad.get(0), quad.get(2), quad.get(3), ys);
                    quad.clear();
                }
            }
        }
        ys.sort(null);
        List<Double> distinct = new ArrayList<>();
        for (double y : ys) if (distinct.isEmpty() || y - distinct.get(distinct.size() - 1) > 1e-4) distinct.add(y);
        return distinct;
    }

    /** As VehicleModel.render and RollingStockRenderer.render place a vertex, in blocks. */
    private static double[] place(VehicleModel.Part part, VehicleModel.Vertex v, double[] t, double[] r, double[] s) {
        double[] p = {v.x() / 16.0, v.y() / 16.0, v.z() / 16.0};
        var rot = part.rotation();
        p = rx(p, rot.x());
        if (part.rotationOrder() == VehicleModel.RotationOrder.ZYX) {
            p = rz(ry(p, rot.y()), rot.z());
        } else {
            p = ry(rz(p, rot.z()), rot.y());
        }
        p = new double[] {p[0] + part.pivot().x() / 16.0, p[1] + part.pivot().y() / 16.0, p[2] + part.pivot().z() / 16.0};
        p = new double[] {p[0] * s[0], p[1] * s[1], p[2] * s[2]};
        p = rx(ry(rz(p, Math.toRadians(r[2])), Math.toRadians(r[1])), Math.toRadians(r[0]));
        return new double[] {p[0] + t[0], p[1] + t[1] + RAIL_DROP, p[2] + t[2]};
    }

    private static void hit(double[] a, double[] b, double[] c, List<Double> ys) {
        double d = (b[0] - a[0]) * (c[2] - a[2]) - (c[0] - a[0]) * (b[2] - a[2]);
        if (Math.abs(d) < 1e-12) return;
        double u = (-a[0] * (c[2] - a[2]) + (c[0] - a[0]) * a[2]) / d;
        double w = (-(b[0] - a[0]) * a[2] + a[0] * (b[2] - a[2])) / d;
        if (u < 0 || w < 0 || u + w > 1) return;
        ys.add(a[1] + u * (b[1] - a[1]) + w * (c[1] - a[1]));
    }

    private static double[] rx(double[] p, double a) {
        double c = Math.cos(a), s = Math.sin(a);
        return new double[] {p[0], p[1] * c - p[2] * s, p[1] * s + p[2] * c};
    }

    private static double[] ry(double[] p, double a) {
        double c = Math.cos(a), s = Math.sin(a);
        return new double[] {p[0] * c + p[2] * s, p[1], -p[0] * s + p[2] * c};
    }

    private static double[] rz(double[] p, double a) {
        double c = Math.cos(a), s = Math.sin(a);
        return new double[] {p[0] * c - p[1] * s, p[0] * s + p[1] * c, p[2]};
    }
}
