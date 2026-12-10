package traincraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

import traincraft.client.render.obj.ObjMeshRenderer;
import traincraft.client.render.obj.TrackMeshRegistry;
import traincraft.track.block.TrackBlock;
import traincraft.track.block.TrackBlockEntity;

public class TrackRenderer implements BlockEntityRenderer<TrackBlockEntity> {

    public TrackRenderer(BlockEntityRendererProvider.Context context) {
        // Geometry comes from TrackMeshRegistry.
    }

    @Override
    public AABB getRenderBoundingBox(TrackBlockEntity blockEntity) {
        // The whole piece, not the one block that owns the assembly.
        return blockEntity.pieceRenderBounds();
    }

    @Override
    public boolean shouldRenderOffScreen(TrackBlockEntity blockEntity) {
        // The owner may be in a section outside the frustum. NeoForge still tests the piece bounds.
        return true;
    }

    @Override
    public void render(TrackBlockEntity blockEntity, float partialTicks, PoseStack poseStack,
            MultiBufferSource buffers, int light, int overlay) {
        if (!blockEntity.hasModel()) {
            return;
        }
        int facing = TrackBlock.metaFromFacing(blockEntity.getBlockState().getValue(TrackBlock.FACING));
        var parts = TrackMeshRegistry.get(blockEntity.getTrackType(), facing, blockEntity.isSwitchActive());
        if (parts.isEmpty()) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        for (TrackMeshRegistry.Part part : parts) {
            ObjMeshRenderer.render(part.mesh(), poseStack.last(),
                    buffers.getBuffer(RenderType.entityCutoutNoCull(part.texture())), light, overlay, -1);
        }
        poseStack.popPose();
    }
}
