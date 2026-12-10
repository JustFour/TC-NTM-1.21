package traincraft.structure;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import traincraft.vehicle.entity.LocomotiveEntity;

/**
 * Light thrown on the line ahead by a locomotive's headlight: an invisible, intangible, replaceable block
 * that only gives light. The locomotive places and clears these as it goes; one that no locomotive claims
 * any more (left by a crash, an unloaded chunk) removes itself within a second.
 */
public class HeadlightGlowBlock extends Block {

    public static final MapCodec<HeadlightGlowBlock> CODEC = simpleCodec(HeadlightGlowBlock::new);
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 1, 15);
    private static final int CHECK_TICKS = 20;
    /** How far from a glow the locomotive that owns it can be. */
    private static final double OWNER_REACH = 16.0;

    public HeadlightGlowBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LEVEL, 15));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        level.scheduleTick(pos, this, CHECK_TICKS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean owned = !level.getEntitiesOfClass(LocomotiveEntity.class, new AABB(pos).inflate(OWNER_REACH),
                loco -> loco.headlights().owns(pos)).isEmpty();
        if (owned) {
            level.scheduleTick(pos, this, CHECK_TICKS);
        } else {
            level.removeBlock(pos, false);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}
