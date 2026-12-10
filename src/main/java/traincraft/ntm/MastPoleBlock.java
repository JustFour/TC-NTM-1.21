package traincraft.ntm;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The solid upper part of an overhead line mast. The mast block is one block; its pole is drawn four blocks
 * high, and Minecraft only collides with a shape about a block above its own cell. So the mast stacks these
 * invisible blocks on itself: they give the pole its body, go when the mast goes, and take the mast with them
 * when broken.
 */
public class MastPoleBlock extends Block {

    public static final MapCodec<MastPoleBlock> CODEC = simpleCodec(MastPoleBlock::new);
    /** Cells of pole above the mast block; the pole tops out at {@link MastGeometry#POLE_TOP}. */
    public static final int HEIGHT = 3;
    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 16, 11);

    public MastPoleBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    /** Stacks the pole on a mast at {@code mast}, as far up as the cells are free. */
    public static void raise(Level level, BlockPos mast, BlockState pole) {
        for (int i = 1; i <= HEIGHT; i++) {
            BlockPos at = mast.above(i);
            BlockState there = level.getBlockState(at);
            if (there.is(pole.getBlock())) continue;
            if (!there.canBeReplaced()) return;
            level.setBlock(at, pole, Block.UPDATE_ALL);
        }
    }

    /** The mast this pole stands on, or null. */
    private static @Nullable BlockPos mastBelow(BlockGetter level, BlockPos pos) {
        BlockPos at = pos.below();
        for (int i = 0; i < HEIGHT && level.getBlockState(at).getBlock() instanceof MastPoleBlock; i++) at = at.below();
        return level.getBlockState(at).getBlock() instanceof OverheadWireBlock ? at : null;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (direction == Direction.DOWN && !(neighbour.getBlock() instanceof MastPoleBlock) && !(neighbour.getBlock() instanceof OverheadWireBlock)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos mast = mastBelow(level, pos);
        if (mast != null && !level.isClientSide()) {
            level.destroyBlock(mast, !player.isCreative(), player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        BlockPos mast = mastBelow(level, pos);
        return mast == null ? ItemStack.EMPTY : new ItemStack(level.getBlockState(mast).getBlock());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }
}
