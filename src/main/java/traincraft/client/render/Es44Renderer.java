package traincraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import traincraft.client.render.models.VehicleModels;
import traincraft.client.render.state.RollingStockRenderState;
import traincraft.vehicle.entity.Es44LocomotiveEntity;

import java.util.Locale;

public final class Es44Renderer extends StockEntityRenderer<Es44LocomotiveEntity> {
    public Es44Renderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(Es44LocomotiveEntity entity) {
        return RollingStockRenderer.texture("es44_" + entity.getColour().toLowerCase(Locale.ROOT));
    }

    @Override
    public void render(Es44LocomotiveEntity entity, float yaw, float partialTicks, PoseStack stack,
            MultiBufferSource buffers, int light) {
        RollingStockRenderState state = RollingStockRenderState.capture(entity, partialTicks);
        stack.pushPose();
        RollingStockRenderer.applyStockPose(stack, state);
        stack.translate(-2.2, 0.15, 0);
        stack.mulPose(Axis.YP.rotationDegrees(180));
        stack.mulPose(Axis.ZP.rotationDegrees(180));
        draw("es44", "es44_" + state.colour.toLowerCase(Locale.ROOT), light, stack, buffers);
        drawEngineNumber(entity.getEngineNumber(), stack, buffers, light);

        // CE gives the Orange livery light grey trucks and every other livery black ones.
        String truck = state.colour.equals("Orange") ? "newgevotruck_lightgrey" : "newgevotruck_black";
        stack.pushPose();
        stack.translate(-1.8, 0, 0);
        draw("es44_truck", truck, light, stack, buffers);
        stack.mulPose(Axis.YP.rotationDegrees(180));
        stack.translate(-3.65, 0, 0);
        draw("es44_truck", truck, light, stack, buffers);
        stack.popPose();
        stack.popPose();
        super.render(entity, yaw, partialTicks, stack, buffers, light);
    }

    private void drawEngineNumber(String number, PoseStack stack, MultiBufferSource buffers, int light) {
        if (number.isEmpty()) return;
        var text = Component.literal(number).getVisualOrderText();
        for (int side = -1; side <= 1; side += 2) {
            stack.pushPose();
            stack.translate(0.35F, -1.55F, side * 0.571F);
            if (side > 0) stack.mulPose(Axis.YP.rotationDegrees(180));
            stack.scale(0.0125F, -0.0125F, 0.0125F);
            getFont().drawInBatch(text, -3.0F * number.length(), 0, 0xFFFFFFFF, false,
                    stack.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, light);
            stack.popPose();
        }
    }

    private static void draw(String modelName, String texture, int light, PoseStack stack, MultiBufferSource buffers) {
        VehicleModels.INSTANCE.get(modelName).render(stack,
                buffers.getBuffer(RenderType.entityCutout(RollingStockRenderer.texture(texture))), light, 0, 0);
    }
}
