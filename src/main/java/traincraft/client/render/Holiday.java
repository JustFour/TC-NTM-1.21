package traincraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

import traincraft.Traincraft;
import traincraft.TraincraftConfig;
import traincraft.client.render.obj.ObjMesh;
import traincraft.client.render.obj.ObjMeshManager;
import traincraft.client.render.obj.ObjMeshRenderer;

import java.util.Calendar;

public final class Holiday {

    private static final ResourceLocation RING_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Traincraft.MODID, "textures/models/ring.png");

    private static final String RING_MODEL = "ring.obj";

    private Holiday() {}

    public static boolean isHoliday() {
        String skins = TraincraftConfig.HOLIDAY_SKINS.get();
        if (skins.equalsIgnoreCase("force")) {
            return true;
        }
        if (skins.equalsIgnoreCase("false")) {
            return false;
        }
        Calendar calendar = Calendar.getInstance();
        int month = calendar.get(Calendar.MONTH);
        return month == Calendar.DECEMBER
                || (month == Calendar.JANUARY && calendar.get(Calendar.DAY_OF_MONTH) < 7);
    }

    public static void renderWreath(
            PoseStack poseStack, MultiBufferSource buffers, int light, float[] translation) {
        ObjMesh ring = ObjMeshManager.INSTANCE.get(RING_MODEL);
        if (ring == null) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(translation[0], translation[1], translation[2]);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.scale(0.7F, 0.7F, 0.7F);
        ObjMeshRenderer.render(ring, poseStack.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(RING_TEXTURE)),
                light, OverlayTexture.NO_OVERLAY, -1);
        poseStack.popPose();
    }
}
