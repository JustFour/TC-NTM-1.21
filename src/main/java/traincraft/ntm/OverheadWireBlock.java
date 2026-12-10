package traincraft.ntm;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import traincraft.structure.StructureBlock;

/**
 * An overhead line mast, live: see {@link OverheadWireBlockEntity}. String it to the next mast, or to an NTM
 * substation, with NTM's wiring coil.
 */
public class OverheadWireBlock extends StructureBlock {

    public static final MapCodec<OverheadWireBlock> CODEC = simpleCodec(OverheadWireBlock::new);

    public OverheadWireBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends StructureBlock> codec() {
        return CODEC;
    }

    /** The pole gets its solid body above the block; see MastPoleBlock. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !oldState.is(state.getBlock())) {
            MastPoleBlock.raise(level, pos, traincraft.structure.StructureRegistry.MAST_POLE.get().defaultBlockState());
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OverheadWireBlockEntity(pos, state);
    }
}
