package traincraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import traincraft.client.render.models.VehicleModels;
import traincraft.client.render.state.RollingStockRenderState;
import traincraft.vehicle.entity.RollingStockEntity;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Draws a piece of rolling stock that is nothing but its model: no smoke, no moving rods.
 *
 * <p>The transform chain is the one the locomotives use -- drop to the rail, turn to the heading,
 * lean to the pitch, then the render row's own translation, rotation and scale.
 */
public class RollingStockRenderer<T extends RollingStockEntity>
        extends StockEntityRenderer<T> {

    private static final float RAIL_DROP = -0.30F;

    public record Attachment(String modelName, ResourceLocation texture, Matrix4f transform) {}

    private final @Nullable String modelName;
    private final Function<RollingStockRenderState, ResourceLocation> texture;
    private final float[] translation;
    private final float[] rotation;
    private final float[] scale;
    private final Function<RollingStockRenderState, List<Attachment>> attachments;
    private final float @Nullable [] wreath;

    public RollingStockRenderer(
            EntityRendererProvider.Context context,
            String modelName,
            ResourceLocation texture,
            float[] translation,
            float[] rotation,
            float[] scale) {
        this(context, modelName, state -> texture, translation, rotation, scale);
    }

    /** Liveried stock: the texture is {@code textures/ported/<prefix><colour>.png}. */
    public RollingStockRenderer(
            EntityRendererProvider.Context context,
            String modelName,
            String liveryPrefix,
            float[] translation,
            float[] rotation,
            float[] scale) {
        this(context, modelName, liveried(liveryPrefix), translation, rotation, scale);
    }

    private RollingStockRenderer(
            EntityRendererProvider.Context context,
            String modelName,
            Function<RollingStockRenderState, ResourceLocation> texture,
            float[] translation,
            float[] rotation,
            float[] scale) {
        this(context, modelName, texture, translation, rotation, scale, attachments(List.of()), null);
    }

    public RollingStockRenderer(
            EntityRendererProvider.Context context,
            @Nullable String modelName,
            Function<RollingStockRenderState, ResourceLocation> texture,
            float[] translation,
            float[] rotation,
            float[] scale,
            Function<RollingStockRenderState, List<Attachment>> attachments,
            float @Nullable [] wreath) {
        super(context);
        this.modelName = modelName;
        this.texture = texture;
        this.translation = translation;
        this.rotation = rotation;
        this.scale = scale;
        this.attachments = attachments;
        this.wreath = wreath;
    }

    public static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(
                traincraft.Traincraft.MODID, "textures/ported/" + name + ".png");
    }

    public static Matrix4f transform(float... columnMajor) {
        return new Matrix4f().set(columnMajor);
    }

    public static Function<RollingStockRenderState, List<Attachment>> attachments(
            List<Attachment> fixed) {
        return state -> fixed;
    }

    public static Function<RollingStockRenderState, List<Attachment>> byColour(
            Map<String, List<Attachment>> byColour, List<Attachment> otherwise) {
        return state -> byColour.getOrDefault(state.colour, otherwise);
    }

    public static Function<RollingStockRenderState, ResourceLocation> ported(String name) {
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(
                traincraft.Traincraft.MODID, "textures/ported/" + name + ".png");
        return state -> texture;
    }

    /** CE's builder swaps its whole skin while it digs; the idle skin is the same sheet with the lights off. */
    public static Function<RollingStockRenderState, ResourceLocation> working(String workingName, String idleName) {
        ResourceLocation working = texture(workingName);
        ResourceLocation idle = texture(idleName);
        return state -> state.working ? working : idle;
    }

    public static Function<RollingStockRenderState, ResourceLocation> liveried(String prefix) {
        return state -> ResourceLocation.fromNamespaceAndPath(
                traincraft.Traincraft.MODID,
                "textures/ported/" + prefix + state.colour.toLowerCase(java.util.Locale.ROOT) + ".png");
    }

    public static Function<RollingStockRenderState, ResourceLocation> winter(
            String winterName, Function<RollingStockRenderState, ResourceLocation> otherwise) {
        Function<RollingStockRenderState, ResourceLocation> winter = ported(winterName);
        return state -> Holiday.isHoliday() ? winter.apply(state) : otherwise.apply(state);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return texture.apply(RollingStockRenderState.capture(entity, 0.0F));
    }

    /** Drop to the rail, align to the stock, then rock once in either direction after a hit. */
    static void applyStockPose(PoseStack poseStack, RollingStockRenderState state) {
        // grow the stock about the rail head (see StockScale)
        float scale = (float) traincraft.vehicle.StockScale.SCALE, rail = (float) traincraft.vehicle.StockScale.RAIL;
        poseStack.translate(0.0F, rail, 0.0F);
        poseStack.scale(scale, scale, scale);
        poseStack.translate(0.0F, -rail, 0.0F);
        poseStack.translate(0.0F, RAIL_DROP, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(90.0F - state.yaw));
        poseStack.mulPose(Axis.ZP.rotationDegrees(-state.pitch));

        float time = state.hurtTime - state.partialTicks;
        if (time <= 0.0F || state.damage <= 0.0F) {
            return;
        }
        float amplitude = Math.min(state.damage, 40.0F) / 40.0F * 4.0F;
        float angle = amplitude * (float) Math.sin((10.0F - time) * Math.PI / 5.0) * time / 10.0F;
        poseStack.mulPose(Axis.XP.rotationDegrees(angle * state.hurtDir));
    }

    @Override
    public void render(T entity, float yaw, float partialTicks, PoseStack poseStack,
            MultiBufferSource buffers, int light) {
        RollingStockRenderState state = RollingStockRenderState.capture(entity, partialTicks);
        poseStack.pushPose();
        applyStockPose(poseStack, state);

        poseStack.translate(translation[0], translation[1], translation[2]);
        poseStack.mulPose(Axis.XP.rotationDegrees(rotation[0]));
        poseStack.mulPose(Axis.YP.rotationDegrees(rotation[1]));
        poseStack.mulPose(Axis.ZP.rotationDegrees(rotation[2]));
        poseStack.scale(scale[0], scale[1], scale[2]);

        if (modelName != null) {
            ResourceLocation skin = texture.apply(state);
            var model = VehicleModels.INSTANCE.get(modelName);
            model.render(poseStack, buffers.getBuffer(RenderType.entityCutout(skin)), light,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, state.wheelAngle, state.cargo, state.pantograph, state.lamps);
            var load = VehicleModels.INSTANCE.find(modelName + "_cargo");
            if (load != null) {
                load.render(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(skin)), light, 0.0F, state.cargo);
            }
        }
        for (Attachment attachment : attachments.apply(state)) {
            var attached = VehicleModels.INSTANCE.get(attachment.modelName());
            poseStack.pushPose();
            poseStack.mulPose(attachment.transform());
            RenderType type = attachment.transform().determinant3x3() < 0.0F
                    ? RenderType.entityCutoutNoCull(attachment.texture())
                    : RenderType.entityCutout(attachment.texture());
            attached.render(poseStack, buffers.getBuffer(type), light, state.spin, 0);
            poseStack.popPose();
        }
        if (wreath != null && Holiday.isHoliday()) {
            Holiday.renderWreath(poseStack, buffers, light, wreath);
        }

        poseStack.popPose();
        super.render(entity, yaw, partialTicks, poseStack, buffers, light);
    }
}
