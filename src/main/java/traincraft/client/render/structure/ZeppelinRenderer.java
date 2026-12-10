package traincraft.client.render.structure;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

import traincraft.vehicle.entity.ZeppelinEntity;

public class ZeppelinRenderer extends EntityRenderer<ZeppelinEntity> {
    public ZeppelinRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 1.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(ZeppelinEntity entity) {
        return StructurePose.texture(entity.twoBalloons() ? "zeppelin_two_balloons" : "zeppelin_one_balloon");
    }

    private static String modelName(ZeppelinEntity entity) {
        return entity.twoBalloons() ? "airship" : "zeppelin";
    }

    @Override
    public void render(ZeppelinEntity entity, float yaw, float partialTicks, PoseStack poseStack,
            MultiBufferSource buffers, int light) {
        float hurtTime = entity.getHurtTime() - partialTicks;
        float damage = entity.getDamage() - partialTicks;
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(90.0F - entity.getYRot()));
        if (hurtTime > 0.0F && damage > 0.0F) {
            poseStack.mulPose(Axis.XP.rotationDegrees((float) Math.sin(hurtTime) * hurtTime * damage / 10.0F * entity.getHurtDir()));
        }
        StructureRenderer.renderModel(modelName(entity), "south", "default", -1, 0.0F, 0.0F,
                light, OverlayTexture.NO_OVERLAY, poseStack, buffers);
        poseStack.popPose();
        super.render(entity, yaw, partialTicks, poseStack, buffers, light);
    }
}
