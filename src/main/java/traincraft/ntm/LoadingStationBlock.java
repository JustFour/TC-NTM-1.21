package traincraft.ntm;

import com.hbm.inventory.fluid.Fluids;
import com.hbm.uninos.graph.LevelNodeGraph;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import org.jspecify.annotations.Nullable;

/**
 * Click toggles fill and drain; sneak-click shows what the buffer holds and, if it holds a fluid,
 * throws it away so the station can serve a car of another type.
 */
public class LoadingStationBlock extends Block implements EntityBlock {

    public LoadingStationBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LoadingStationBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : (world, pos, blockState, entity) -> {
            if (entity instanceof LoadingStationBlockEntity station) {
                station.tickServer();
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof LoadingStationBlockEntity station)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown()) {
            var buffer = station.buffer();
            if (buffer.getFill() > 0) {
                player.displayClientMessage(Component.translatable("tc.loading_station.dumped",
                                buffer.getFill(), buffer.getTankType().getDisplayName())
                        .withStyle(ChatFormatting.YELLOW), true);
                station.dumpBuffer();
            } else {
                player.displayClientMessage(Component.translatable("tc.loading_station.empty",
                                buffer.getTankType() == Fluids.NONE ? Component.literal("-") : buffer.getTankType().getDisplayName())
                        .withStyle(ChatFormatting.GRAY), true);
            }
            return InteractionResult.CONSUME;
        }
        station.setDraining(!station.isDraining());
        player.displayClientMessage(Component.translatable(station.isDraining()
                        ? "tc.loading_station.mode.drain" : "tc.loading_station.mode.fill")
                .withStyle(ChatFormatting.AQUA), true);
        level.updateNeighborsAt(pos, this);
        return InteractionResult.CONSUME;
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof LoadingStationBlockEntity station && station.signal() ? 15 : 0;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos neighbor, boolean moving) {
        super.neighborChanged(state, level, pos, block, neighbor, moving);
        if (level instanceof ServerLevel server) {
            LevelNodeGraph.invalidateEndpointsAt(server, pos);
        }
    }
}
