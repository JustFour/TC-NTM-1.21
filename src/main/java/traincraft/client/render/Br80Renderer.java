package traincraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

import traincraft.client.render.models.VehicleModels;
import traincraft.client.render.state.RollingStockRenderState;
import traincraft.vehicle.entity.Br80LocomotiveEntity;

import java.util.Locale;

public class Br80Renderer extends StockEntityRenderer<Br80LocomotiveEntity> {
    private static final ResourceLocation WINTER_TEXTURE = RollingStockRenderer.texture("locobr80_db_winter");
    private static final float[] WREATH = {-1.4F, 1.2F, 0.0F};

    public Br80Renderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(Br80LocomotiveEntity entity) {
        return texture(entity.getColour(), Holiday.isHoliday());
    }

    private static ResourceLocation texture(String colour, boolean holiday) {
        return holiday ? WINTER_TEXTURE : RollingStockRenderer.texture("locobr80_db_" + colour.toLowerCase(Locale.ROOT));
    }

    @Override
    public void render(Br80LocomotiveEntity entity, float yaw, float partialTicks, PoseStack poseStack,
            MultiBufferSource buffers, int light) {
        RollingStockRenderState state = RollingStockRenderState.capture(entity, partialTicks);
        boolean holiday = Holiday.isHoliday();
        poseStack.pushPose();
        RollingStockRenderer.applyStockPose(poseStack, state);
        poseStack.translate(-0.75F, -0.44F, 0.0F);
        VehicleModels.INSTANCE.get("br80").render(poseStack,
                buffers.getBuffer(RenderType.entityCutout(texture(state.colour, holiday))), light, state.wheelAngle, 0);
        if (holiday) {
            Holiday.renderWreath(poseStack, buffers, light, WREATH);
        }
        poseStack.popPose();
        super.render(entity, yaw, partialTicks, poseStack, buffers, light);
    }
}
