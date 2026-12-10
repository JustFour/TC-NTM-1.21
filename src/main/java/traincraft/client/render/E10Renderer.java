package traincraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

import traincraft.client.render.models.VehicleModels;
import traincraft.client.render.state.RollingStockRenderState;
import traincraft.vehicle.entity.E10LocomotiveEntity;

import java.util.Locale;

public final class E10Renderer extends StockEntityRenderer<E10LocomotiveEntity> {
    public E10Renderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(E10LocomotiveEntity entity) {
        return RollingStockRenderer.texture("locoe10_db_" + entity.getColour().toLowerCase(Locale.ROOT));
    }

    @Override
    public void render(E10LocomotiveEntity entity, float yaw, float partialTicks, PoseStack stack,
            MultiBufferSource buffers, int light) {
        RollingStockRenderState state = RollingStockRenderState.capture(entity, partialTicks);
        stack.pushPose();
        RollingStockRenderer.applyStockPose(stack, state);
        stack.translate(-1.7, 0.05, 0);
        stack.mulPose(Axis.ZP.rotationDegrees(180));
        stack.scale(0.9F, 0.9F, 0.9F);
        draw("e10", "locoe10_db_" + state.colour.toLowerCase(Locale.ROOT), light, stack, buffers);

        stack.pushPose();
        stack.translate(-1.6, 0.15, -0.375);
        draw("e10_bogie", "e10_bogie", light, stack, buffers);
        stack.translate(3.3, 0, 0);
        draw("e10_bogie", "e10_bogie", light, stack, buffers);
        stack.popPose();
        stack.popPose();
        super.render(entity, yaw, partialTicks, stack, buffers, light);
    }

    private static void draw(String modelName, String texture, int light, PoseStack stack, MultiBufferSource buffers) {
        VehicleModels.INSTANCE.get(modelName).render(stack,
                buffers.getBuffer(RenderType.entityCutout(RollingStockRenderer.texture(texture))), light, 0, 0);
    }
}
