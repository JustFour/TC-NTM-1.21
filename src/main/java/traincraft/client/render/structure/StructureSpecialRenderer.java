package traincraft.client.render.structure;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/** Client extension for structure items whose model inherits {@code minecraft:builtin/entity}. */
public final class StructureSpecialRenderer implements IClientItemExtensions {
    public static final StructureSpecialRenderer INSTANCE = new StructureSpecialRenderer();

    private BlockEntityWithoutLevelRenderer renderer;

    private StructureSpecialRenderer() {}

    @Override
    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
        if (renderer == null) {
            Minecraft minecraft = Minecraft.getInstance();
            renderer = new BlockEntityWithoutLevelRenderer(minecraft.getBlockEntityRenderDispatcher(), minecraft.getEntityModels()) {
                @Override
                public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
                        MultiBufferSource buffers, int light, int overlay) {
                    renderStructureItem(stack, poseStack, buffers, light, overlay);
                }
            };
        }
        return renderer;
    }

    private static void renderStructureItem(ItemStack stack, PoseStack poseStack, MultiBufferSource buffers,
            int light, int overlay) {
        String name = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (name.equals("overhead_wire") || name.equals("overhead_wire_double")) {
            MastRenderer.renderItem(poseStack, buffers, name.endsWith("double"), light, overlay);
            return;
        }
        // Preserve the display variants of the original special item models.
        String key = switch (name) {
            case "signal", "k_signal", "spanish_signal" -> "red";
            case "auto_switch_stand", "circle_switch_stand", "milw_switch_stand", "overhead_wire",
                    "owo_switch_stand", "owo_yard_switch_stand", "switch_stand", "wig_wag" -> "on";
            default -> "default";
        };

        poseStack.pushPose();
        var item = StructureTransforms.INSTANCE.get(name).item();
        if (item != null) {
            StructurePose.apply(poseStack, item);
        }
        StructureRenderer.renderModel(name, "south", key, -1, 0.0F, 0.0F, light, overlay, poseStack, buffers);
        poseStack.popPose();
    }
}
