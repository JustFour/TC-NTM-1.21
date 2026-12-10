package traincraft.client.render.models;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.texture.OverlayTexture;

import org.joml.Matrix4f;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * Immutable model geometry; animation is supplied separately for each draw. Coordinates use model
 * pixels.
 */
public record VehicleModel(List<Part> parts) {
    public enum Group {
        BODY,
        WHEELS,
        ROTOR
    }

    public enum RotationOrder {
        ZYX,
        YZX
    }

    public record Vector(float x, float y, float z) {}

    public record Vertex(
            float x, float y, float z, float u, float v, float nx, float ny, float nz) {}

    /** One run of filled slot counts over which the part is drawn at {@code base + step * (cargo - from)}. */
    public record CargoStage(int from, int to, float[] base, float[] step) {}

    /** Lamp flags for {@link #render}: the lamps are switched on; the model's +x end leads. */
    public static final int LAMPS_ON = 1, LEADS_PLUS_X = 2;
    /** A switched-off lamp: its emissive part drawn in the ordinary light, darkened. */
    private static final int LAMP_OFF_TINT = 0xFF606060;

    public enum ArmRole { LOWER, UPPER, HEAD }

    /**
     * A member of a diamond pantograph. The lower arms turn about the hinge on the base (the part's pivot); the
     * upper arms meet them at the knee and turn about the head, which rises {@code 2 * arm * sin(angle)} above
     * the hinge. Parts are modelled with their arm lying along +x from the pivot; {@code side} -1 mirrors it.
     * Angles are radians from the horizontal, {@code down} folded and {@code up} at the contact wire.
     */
    public record Pantograph(ArmRole role, int side, float arm, float down, float up) {
        public float angle(float raise) {
            return down + (up - down) * Math.clamp(raise, 0.0F, 1.0F);
        }

        /** How far above the hinge the head is. */
        public float lift(float raise) {
            return role == ArmRole.LOWER ? 0.0F : 2.0F * arm * (float) Math.sin(angle(raise));
        }

        /** The part's turn about Z. */
        public float turn(float raise) {
            float a = angle(raise);
            return switch (role) {
                case LOWER -> side > 0 ? a : (float) Math.PI - a;
                case UPPER -> side > 0 ? -a : (float) Math.PI + a;
                case HEAD -> 0.0F;
            };
        }
    }

    public enum CrankRole { ROD, MAIN, SLIDE }

    /**
     * Steam-engine motion driven by the wheels. A crank pin turns with the wheel on axle {@code (axleX, axleY)} at
     * {@code radius}, starting {@code phase} radians round from +x; the wheels turn by the wheel angle. A {@link
     * CrankRole#ROD} (coupling rod) follows the pin without turning. A {@link CrankRole#SLIDE} (crosshead, piston rod)
     * slides along x at height {@code guideY}, held {@code length} from the pin -- negative when it lies on the -x
     * side. A {@link CrankRole#MAIN} rod joins the two: it rides the pin and turns to keep pointing at the crosshead.
     * Parts are modelled where they sit at wheel angle 0; a main rod's pivot is its pin.
     */
    public record Crank(CrankRole role, float axleX, float axleY, float radius, float phase, float length, float guideY) {
        public float pinX(float wheel) {
            return axleX + radius * (float) Math.cos(phase + wheel);
        }

        public float pinY(float wheel) {
            return axleY + radius * (float) Math.sin(phase + wheel);
        }

        public float crossX(float wheel) {
            float dy = guideY - pinY(wheel);
            float reach = (float) Math.sqrt(Math.max(0.0F, length * length - dy * dy));
            return pinX(wheel) + Math.signum(length) * reach;
        }

        /** How far the part is moved from where it was modelled, in model pixels. */
        public float shiftX(float wheel) {
            return switch (role) {
                case ROD, MAIN -> pinX(wheel) - pinX(0.0F);
                case SLIDE -> crossX(wheel) - crossX(0.0F);
            };
        }

        public float shiftY(float wheel) {
            return role == CrankRole.SLIDE ? 0.0F : pinY(wheel) - pinY(0.0F);
        }

        /** How far a main rod turns about its pin from where it was modelled. */
        public float turn(float wheel) {
            return role == CrankRole.MAIN ? angle(wheel) - angle(0.0F) : 0.0F;
        }

        private float angle(float wheel) {
            return (float) Math.atan2(guideY - pinY(wheel), crossX(wheel) - pinX(wheel));
        }
    }

    public record Part(
            String name,
            Group group,
            boolean emissive,
            RotationOrder rotationOrder,
            Vector pivot,
            Vector rotation,
            List<Vertex> vertices,
            List<CargoStage> cargo,
            Pantograph pantograph,
            Crank crank) {
        public Part {
            vertices = List.copyOf(vertices);
            cargo = List.copyOf(cargo);
        }

        public Part(String name, Group group, boolean emissive, RotationOrder rotationOrder, Vector pivot,
                Vector rotation, List<Vertex> vertices, List<CargoStage> cargo) {
            this(name, group, emissive, rotationOrder, pivot, rotation, vertices, cargo, null, null);
        }

        /** The pose for this many filled slots, or null when the part is not drawn at that count. */
        public Matrix4f cargoPose(int filled) {
            int count = Math.min(filled, cargo.getLast().to());
            for (CargoStage stage : cargo) {
                if (count < stage.from() || count > stage.to()) {
                    continue;
                }
                float[] values = new float[16];
                for (int i = 0; i < 16; i++) {
                    values[i] = stage.base()[i] + stage.step()[i] * (count - stage.from());
                }
                return new Matrix4f().set(values);
            }
            return null;
        }
    }

    public VehicleModel {
        parts = List.copyOf(parts);
    }

    public static VehicleModel read(Reader reader) {
        var root = JsonParser.parseReader(reader).getAsJsonObject();
        List<Part> parts = new ArrayList<>();
        var names = new HashSet<String>();
        for (var element : root.getAsJsonArray("parts")) {
            var part = element.getAsJsonObject();
            String name = part.get("name").getAsString();
            if (!names.add(name))
                throw new IllegalArgumentException("Duplicate model part: " + name);
            List<Vertex> vertices = new ArrayList<>();
            for (var faceElement : part.getAsJsonArray("faces")) {
                var face = faceElement.getAsJsonArray();
                if (face.size() < 3)
                    throw new IllegalArgumentException("A face needs at least three vertices");
                if (face.size() == 4) {
                    for (var value : face) vertices.add(vertex(value.getAsJsonArray()));
                } else {
                    for (int i = 1; i + 1 < face.size(); i++) {
                        vertices.add(vertex(face.get(0).getAsJsonArray()));
                        vertices.add(vertex(face.get(i).getAsJsonArray()));
                        Vertex last = vertex(face.get(i + 1).getAsJsonArray());
                        vertices.add(last);
                        vertices.add(last);
                    }
                }
            }
            List<CargoStage> cargo = new ArrayList<>();
            if (part.has("cargo")) {
                for (var stageElement : part.getAsJsonArray("cargo")) {
                    var stage = stageElement.getAsJsonArray();
                    cargo.add(new CargoStage(stage.get(0).getAsInt(), stage.get(1).getAsInt(), matrix(stage.get(2).getAsJsonArray()), matrix(stage.get(3).getAsJsonArray())));
                }
            }
            Crank crank = null;
            if (part.has("crank")) {
                var c = part.getAsJsonObject("crank");
                crank = new Crank(
                        CrankRole.valueOf(c.get("role").getAsString().toUpperCase(java.util.Locale.ROOT)),
                        c.get("axleX").getAsFloat(),
                        c.get("axleY").getAsFloat(),
                        c.get("radius").getAsFloat(),
                        (float) Math.toRadians(c.get("phase").getAsFloat()),
                        c.has("length") ? c.get("length").getAsFloat() : 0.0F,
                        c.has("guideY") ? c.get("guideY").getAsFloat() : 0.0F);
            }
            Pantograph pantograph = null;
            if (part.has("pantograph")) {
                var p = part.getAsJsonObject("pantograph");
                pantograph = new Pantograph(
                        ArmRole.valueOf(p.get("role").getAsString().toUpperCase(java.util.Locale.ROOT)),
                        p.get("side").getAsInt(),
                        p.get("arm").getAsFloat(),
                        (float) Math.toRadians(p.get("down").getAsFloat()),
                        (float) Math.toRadians(p.get("up").getAsFloat()));
            }
            parts.add(
                    new Part(
                            name,
                            Group.valueOf(
                                    part.get("group")
                                            .getAsString()
                                            .toUpperCase(java.util.Locale.ROOT)),
                            part.get("emissive").getAsBoolean(),
                            RotationOrder.valueOf(part.get("rotationOrder").getAsString()),
                            vector(part.getAsJsonArray("pivot")),
                            vector(part.getAsJsonArray("rotation")),
                            vertices,
                            cargo,
                            pantograph,
                            crank));
        }
        if (parts.isEmpty()) throw new IllegalArgumentException("Empty vehicle model");
        return new VehicleModel(parts);
    }

    private static float[] matrix(JsonArray values) {
        if (values.size() != 16)
            throw new IllegalArgumentException("Expected a sixteen-component matrix");
        float[] result = new float[16];
        for (int i = 0; i < 16; i++) result[i] = number(values, i);
        return result;
    }

    private static Vector vector(JsonArray values) {
        if (values.size() != 3)
            throw new IllegalArgumentException("Expected a three-component vector");
        return new Vector(number(values, 0), number(values, 1), number(values, 2));
    }

    private static Vertex vertex(JsonArray values) {
        if (values.size() != 8)
            throw new IllegalArgumentException("Expected position, UV and normal");
        return new Vertex(
                number(values, 0),
                number(values, 1),
                number(values, 2),
                number(values, 3),
                number(values, 4),
                number(values, 5),
                number(values, 6),
                number(values, 7));
    }

    private static float number(JsonArray values, int index) {
        float value = values.get(index).getAsFloat();
        if (!Float.isFinite(value))
            throw new IllegalArgumentException("Non-finite model coordinate");
        return value;
    }

    public void render(PoseStack stack, VertexConsumer buffer, int light, float wheelAngle, int cargo) {
        render(stack, buffer, light, OverlayTexture.NO_OVERLAY, wheelAngle, cargo);
    }

    public void render(PoseStack stack, VertexConsumer buffer, int light, int overlay, float wheelAngle, int cargo) {
        render(stack, buffer, light, overlay, wheelAngle, cargo, 0.0F, LAMPS_ON);
    }

    /** {@code pantograph}: 0 folded, 1 raised to the contact wire. */
    public void render(PoseStack stack, VertexConsumer buffer, int light, int overlay, float wheelAngle, int cargo, float pantograph) {
        render(stack, buffer, light, overlay, wheelAngle, cargo, pantograph, LAMPS_ON);
    }

    /**
     * {@code lamps}: {@link #LAMPS_ON} and {@link #LEADS_PLUS_X}. Emissive parts are lamps: those named
     * {@code lamp_head_px/nx} light at the leading end, {@code lamp_tail_px/nx} at the trailing one, the rest
     * whenever the lamps are on.
     */
    public void render(PoseStack stack, VertexConsumer buffer, int light, int overlay, float wheelAngle, int cargo, float pantograph, int lamps) {
        for (Part part : parts) {
            Matrix4f cargoPose = part.cargo().isEmpty() ? null : part.cargoPose(cargo);
            if (!part.cargo().isEmpty() && cargoPose == null) {
                continue;
            }
            stack.pushPose();
            if (cargoPose != null) {
                stack.mulPose(cargoPose);
            }
            Pantograph arm = part.pantograph();
            float lift = arm == null ? 0.0F : arm.lift(pantograph);
            Crank crank = part.crank();
            float dx = crank == null ? 0.0F : crank.shiftX(wheelAngle);
            float dy = crank == null ? 0.0F : crank.shiftY(wheelAngle);
            stack.translate((part.pivot().x() + dx) / 16, (part.pivot().y() + lift + dy) / 16, part.pivot().z() / 16);
            float z = arm != null ? arm.turn(pantograph) : part.group() == Group.WHEELS ? wheelAngle : part.rotation().z();
            if (crank != null) z += crank.turn(wheelAngle);
            float x = part.group() == Group.ROTOR ? part.rotation().x() + wheelAngle : part.rotation().x();
            if (part.rotationOrder() == RotationOrder.ZYX) {
                stack.mulPose(Axis.ZP.rotationDegrees(z * 57.29578F));
                stack.mulPose(Axis.YP.rotationDegrees(part.rotation().y() * 57.29578F));
            } else {
                stack.mulPose(Axis.YP.rotationDegrees(part.rotation().y() * 57.29578F));
                stack.mulPose(Axis.ZP.rotationDegrees(z * 57.29578F));
            }
            stack.mulPose(Axis.XP.rotationDegrees(x * 57.29578F));
            boolean lit = part.emissive() && lampLit(part.name(), lamps);
            int partLight = lit ? 15728880 : light;
            int colour = part.emissive() && !lit ? LAMP_OFF_TINT : -1;
            for (Vertex vertex : part.vertices()) {
                var output = buffer.addVertex(stack.last(), vertex.x() / 16, vertex.y() / 16, vertex.z() / 16)
                        .setColor(colour)
                        .setUv(vertex.u(), vertex.v())
                        .setOverlay(overlay)
                        .setLight(partLight);
                if (vertex.nx() == 0.0F && vertex.ny() == 0.0F && vertex.nz() == 0.0F) {
                    // Some legacy faces have no normal. Do not normalize a zero vector.
                    output.setNormal(0.0F, 0.0F, 0.0F);
                } else {
                    output.setNormal(stack.last(), vertex.nx(), vertex.ny(), vertex.nz());
                }
            }
            stack.popPose();
        }
    }

    static boolean lampLit(String name, int lamps) {
        if ((lamps & LAMPS_ON) == 0) return false;
        boolean plusLeads = (lamps & LEADS_PLUS_X) != 0;
        return switch (name) {
            case "lamp_head_px", "lamp_tail_nx" -> plusLeads;
            case "lamp_head_nx", "lamp_tail_px" -> !plusLeads;
            default -> true;
        };
    }
}
