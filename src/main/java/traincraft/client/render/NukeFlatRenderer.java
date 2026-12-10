package traincraft.client.render;

import com.hbm.client.model.WavefrontObj;
import com.mojang.blaze3d.vertex.PoseStack;

import java.util.List;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

import org.jspecify.annotations.Nullable;

import traincraft.Traincraft;
import traincraft.client.render.state.RollingStockRenderState;
import traincraft.vehicle.entity.NukeFlatFreightEntity;

/**
 * The special flat, and on its cradle NTM's own Gadget model as soon as the Gadget itself is installed: the sphere
 * and its stand at once, the wiring harness once the wiring is. The bomb is drawn at half NTM's size,
 * which brings its two and a half blocks down to the wagon's loading gauge.
 */
public class NukeFlatRenderer extends RollingStockRenderer<NukeFlatFreightEntity> {

    private static final ResourceLocation GADGET_OBJ = ResourceLocation.fromNamespaceAndPath("hbm", "models/bombs/gadget.obj");
    private static final ResourceLocation GADGET_TEXTURE = ResourceLocation.fromNamespaceAndPath("hbm", "textures/models/bombs/gadget.png");

    /** From SovietWagons.nukeFlat: the stand's centre along the car and the cradle's top, model px. */
    private static final float BOMB_X = 2.5F, CRADLE_TOP = 10.4F;
    private static final float BOMB_SCALE = 0.5F;
    private static final float[] TRANSLATION = {0.0F, -0.44F, 0.0F};

    private static @Nullable WavefrontObj gadget;
    private static boolean failed;

    public NukeFlatRenderer(EntityRendererProvider.Context context) {
        super(context, "freight_nuke_flat", RollingStockRenderer.ported("ussr_nuke_flat"),
                TRANSLATION, new float[] {0.0F, 0.0F, 0.0F}, new float[] {1.0F, 1.0F, 1.0F},
                RollingStockRenderer.attachments(List.of()), null);
    }

    private static @Nullable WavefrontObj gadget() {
        if (gadget == null && !failed) {
            try {
                gadget = WavefrontObj.load(GADGET_OBJ);
            } catch (RuntimeException e) {
                failed = true;
                Traincraft.LOGGER.error("Could not load NTM's Gadget model for the special flat", e);
            }
        }
        return gadget;
    }

    @Override
    public void render(NukeFlatFreightEntity entity, float yaw, float partialTicks, PoseStack poseStack,
            MultiBufferSource buffers, int light) {
        super.render(entity, yaw, partialTicks, poseStack, buffers, light);
        int parts = entity.parts();
        // nothing stands on the cradle until the Gadget itself is in
        if ((parts & NukeFlatFreightEntity.HAS_GADGET) == 0) {
            return;
        }
        WavefrontObj model = gadget();
        if (model == null) {
            return;
        }
        RollingStockRenderState state = RollingStockRenderState.capture(entity, partialTicks);
        poseStack.pushPose();
        applyStockPose(poseStack, state);
        poseStack.translate(TRANSLATION[0] + BOMB_X / 16.0F, TRANSLATION[1] + CRADLE_TOP / 16.0F, TRANSLATION[2]);
        poseStack.scale(BOMB_SCALE, BOMB_SCALE, BOMB_SCALE);
        var buffer = buffers.getBuffer(RenderType.entityCutout(GADGET_TEXTURE));
        {
            model.renderPart("Body", poseStack.last(), buffer, light, OverlayTexture.NO_OVERLAY);
        }
        if ((parts & NukeFlatFreightEntity.HAS_WIRING) != 0) {
            model.renderPart("Wires", poseStack.last(), buffer, light, OverlayTexture.NO_OVERLAY);
        }
        poseStack.popPose();
    }
}
