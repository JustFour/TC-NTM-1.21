package traincraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

import traincraft.client.render.models.VehicleModels;
import traincraft.client.render.state.RollingStockRenderState;
import traincraft.vehicle.entity.Br185LocomotiveEntity;

import java.util.Locale;

public final class Br185Renderer extends StockEntityRenderer<Br185LocomotiveEntity> {
    public Br185Renderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(Br185LocomotiveEntity entity) {
        return RollingStockRenderer.texture("br185_engine_" + entity.getColour().toLowerCase(Locale.ROOT));
    }

    @Override
    public void render(Br185LocomotiveEntity entity, float yaw, float partialTicks, PoseStack stack,
            MultiBufferSource buffers, int light) {
        RollingStockRenderState state = RollingStockRenderState.capture(entity, partialTicks);
        stack.pushPose();
        RollingStockRenderer.applyStockPose(stack, state);
        stack.translate(-2, 0.1, 0);
        stack.mulPose(Axis.YP.rotationDegrees(180));
        stack.mulPose(Axis.ZP.rotationDegrees(180));
        draw("br185", "br185_engine_" + state.colour.toLowerCase(Locale.ROOT), light, stack, buffers);
        for (double x : new double[] {-1.5, 0.7}) {
            stack.pushPose();
            stack.translate(x, 0.27, 0);
            stack.scale(0.9F, 0.9F, 0.8F);
            draw("br185_bogie", "br185_bogie", light, stack, buffers);
            stack.popPose();
        }
        stack.popPose();
        super.render(entity, yaw, partialTicks, stack, buffers, light);
    }

    private static void draw(String modelName, String texture, int light, PoseStack stack, MultiBufferSource buffers) {
        VehicleModels.INSTANCE.get(modelName).render(stack,
                buffers.getBuffer(RenderType.entityCutout(RollingStockRenderer.texture(texture))), light, 0, 0);
    }
}
