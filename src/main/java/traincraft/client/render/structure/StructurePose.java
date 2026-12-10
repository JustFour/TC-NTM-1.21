package traincraft.client.render.structure;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import org.joml.Vector3f;

import traincraft.Traincraft;
import traincraft.client.render.models.VehicleModels;
import traincraft.client.render.obj.ObjMesh;
import traincraft.client.render.obj.ObjMeshManager;
import traincraft.client.render.obj.ObjMeshRenderer;

public final class StructurePose {

    private StructurePose() {}

    public static void apply(PoseStack poseStack, List<List<Object>> operations) {
        for (List<Object> operation : operations) {
            String kind = (String) operation.get(0);
            float a = ((Number) operation.get(1)).floatValue();
            float b = ((Number) operation.get(2)).floatValue();
            float c = ((Number) operation.get(3)).floatValue();
            switch (kind) {
                case "translate" -> poseStack.translate(a, b, c);
                case "scale" -> poseStack.scale(a, b, c);
                case "rotate" -> {
                    float d = ((Number) operation.get(4)).floatValue();
                    if (a != 0.0F) {
                        poseStack.mulPose(new org.joml.Quaternionf().rotateAxis((float) Math.toRadians(a), new Vector3f(b, c, d).normalize()));
                    }
                }
                default -> throw new IllegalArgumentException(kind);
            }
        }
    }

    public static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Traincraft.MODID, "textures/structure/" + name + ".png");
    }

    static void model(PoseStack poseStack, MultiBufferSource buffers, String model, String texture, int light, int overlay) {
        VehicleModels.INSTANCE.get(model).render(poseStack,
                buffers.getBuffer(RenderType.entityCutout(texture(texture))), light, overlay, 0.0F, 0);
    }

    static void obj(PoseStack poseStack, MultiBufferSource buffers, String obj, String texture, int light, int overlay, int colour) {
        ObjMesh mesh = ObjMeshManager.INSTANCE.get(obj + ".obj");
        if (mesh != null) {
            ObjMeshRenderer.render(mesh, poseStack.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(texture(texture))),
                    light, overlay, colour);
        }
    }
}
