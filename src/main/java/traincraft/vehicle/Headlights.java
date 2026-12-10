package traincraft.vehicle;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import traincraft.structure.HeadlightGlowBlock;
import traincraft.structure.StructureRegistry;
import traincraft.vehicle.entity.LocomotiveEntity;

/**
 * Server side: lights the line ahead of a locomotive whose headlight is on, by keeping a few
 * {@link HeadlightGlowBlock}s in the air over the track in front of its leading end.
 */
public final class Headlights {

    /**
     * The light at each block ahead of the leading buffer beam, one source a block. A chain rather than
     * a couple of bright points: as the locomotive runs on, only the cells at its two ends change, so the
     * line in the middle stays evenly lit instead of the whole patch stepping a level at every block.
     */
    static final int[] LEVELS = {14, 14, 14, 14, 14, 14, 14, 14, 13, 12, 11};

    private final List<BlockPos> placed = new ArrayList<>();

    public boolean owns(BlockPos pos) {
        return placed.contains(pos);
    }

    public void tick(LocomotiveEntity loco) {
        Level level = loco.level();
        List<BlockPos> wanted = new ArrayList<>();
        List<Integer> levels = new ArrayList<>();
        if (loco.lightsOn()) {
            Vec3 axis = loco.bodyAxis();
            Vec3 ahead = loco.leadsPlusX() ? axis : axis.scale(-1.0);
            Vec3 end = loco.endFacing(ahead);
            for (int i = 0; i < LEVELS.length; i++) {
                Vec3 at = end.add(ahead.scale(i + 1.0));
                // the cell just above the rails, or the one over it when that is taken
                BlockPos pos = BlockPos.containing(at.x, loco.getY() + 0.3, at.z);
                for (int up = 0; up < 2; up++, pos = pos.above()) {
                    if (wanted.contains(pos)) break;
                    if (free(level, pos)) {
                        wanted.add(pos);
                        levels.add(LEVELS[i]);
                        break;
                    }
                }
            }
        }
        for (BlockPos pos : List.copyOf(placed)) {
            if (!wanted.contains(pos)) {
                if (level.getBlockState(pos).getBlock() instanceof HeadlightGlowBlock) level.removeBlock(pos, false);
                placed.remove(pos);
            }
        }
        for (int i = 0; i < wanted.size(); i++) {
            BlockPos pos = wanted.get(i);
            BlockState glow = StructureRegistry.HEADLIGHT_GLOW.get().defaultBlockState().setValue(HeadlightGlowBlock.LEVEL, levels.get(i));
            if (placed.contains(pos) && level.getBlockState(pos) == glow) continue;
            level.setBlock(pos, glow, Block.UPDATE_CLIENTS);
            if (!placed.contains(pos)) placed.add(pos);
        }
    }

    /** Air, or a glow already there (this locomotive's or another's). */
    private static boolean free(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.getBlock() instanceof HeadlightGlowBlock;
    }

    /** Takes all the light away, when the headlight goes off or the locomotive goes. */
    public void clear(Level level) {
        for (BlockPos pos : placed) {
            if (level.getBlockState(pos).getBlock() instanceof HeadlightGlowBlock) level.removeBlock(pos, false);
        }
        placed.clear();
    }
}
