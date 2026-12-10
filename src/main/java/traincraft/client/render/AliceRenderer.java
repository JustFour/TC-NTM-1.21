package traincraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

import traincraft.client.render.models.VehicleModels;
import traincraft.client.render.state.RollingStockRenderState;
import traincraft.vehicle.entity.AliceLocomotiveEntity;

public class AliceRenderer extends StockEntityRenderer<AliceLocomotiveEntity> {
    private static final ResourceLocation TEXTURE = RollingStockRenderer.texture("0-4-0-loco-alice");

    public AliceRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(AliceLocomotiveEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(AliceLocomotiveEntity entity, float yaw, float partialTicks, PoseStack poseStack,
            MultiBufferSource buffers, int light) {
        RollingStockRenderState state = RollingStockRenderState.capture(entity, partialTicks);
        poseStack.pushPose();
        RollingStockRenderer.applyStockPose(poseStack, state);
        poseStack.translate(0.0F, 0.15F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
        poseStack.scale(0.9F, 1.0F, 0.9F);
        VehicleModels.INSTANCE.get("alice").render(poseStack,
                buffers.getBuffer(RenderType.entityCutout(TEXTURE)), light, state.wheelAngle, 0);
        poseStack.popPose();
        super.render(entity, yaw, partialTicks, poseStack, buffers, light);
    }
}
