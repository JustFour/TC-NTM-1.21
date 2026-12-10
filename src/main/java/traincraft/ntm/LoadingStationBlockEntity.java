package traincraft.ntm;

import java.util.Comparator;
import java.util.List;

import com.hbm.api.fluidmk2.IFluidStandardTransceiverMK2;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTankNTM;
import com.hbm.lib.ForgeDirection;
import com.hbm.tileentity.TileEntityLoadedBase;
import com.hbm.tileentity.TilePort.PortDef;
import com.hbm.tileentity.TilePortShapes;
import com.hbm.uninos.graph.LevelNodeGraph;

import dev.golem.core.data.DataIn;
import dev.golem.core.data.DataOut;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import org.jspecify.annotations.Nullable;

import traincraft.track.TrackMovement;
import traincraft.vehicle.entity.RollingStockEntity;

/**
 * The fluid loading station: a block under the track (serves tank cars, tenders and locomotives) with NTM duct ports on its sides. It keeps a
 * small buffer that takes the type of the car standing above it and, in fill mode, pumps the
 * network's fluid into the car; in drain mode, the car's fluid out into the network. It only works
 * on a car that has stopped, and gives a redstone signal once the car is full (fill) or empty
 * (drain).
 */
public class LoadingStationBlockEntity extends TileEntityLoadedBase implements IFluidStandardTransceiverMK2 {

    public static final int BUFFER = 16_000;
    /** Per tick between the buffer and the car. */
    public static final int RATE = 1_000;
    /** A car slower than this, in blocks a tick, counts as standing. */
    public static final double STOPPED = 0.01;

    private final FluidTankNTM buffer = new FluidTankNTM(Fluids.NONE, BUFFER);
    private boolean drain;
    private boolean signal;
    private PortDef @Nullable [] ports;

    public LoadingStationBlockEntity(BlockPos pos, BlockState state) {
        super(traincraft.structure.StructureRegistry.LOADING_STATION_TYPE.get(), pos, state);
    }

    public FluidTankNTM buffer() {
        return buffer;
    }

    public boolean isDraining() {
        return drain;
    }

    public void setDraining(boolean draining) {
        drain = draining;
        setChanged();
    }

    public boolean signal() {
        return signal;
    }

    /** Throws the buffer away, for a station left holding a fluid the next car does not take. */
    public void dumpBuffer() {
        buffer.resetTank();
        invalidateNetwork();
        setChanged();
    }

    // --- Ticking --------------------------------------------------------------------------------

    public void tickServer() {
        if (level instanceof ServerLevel server) {
            serve(carAbove(server));
        }
    }

    /** One tick of work for {@code car}, the car above or none. */
    public void serve(@Nullable FluidCar car) {
        if (ports == null) {
            ports = TilePortShapes.around(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
        }
        setupFluidPorts(ports);

        if (car != null) {
            adoptType(car.ntmTank().getTankType());
        }
        updatePortFIFO();
        if (car != null) {
            pump(car);
        }

        boolean ready = car != null
                && (drain ? car.ntmTank().getFill() == 0 : car.ntmTank().getFill() >= car.ntmTank().getMaxFill());
        if (ready != signal) {
            signal = ready;
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
            setChanged();
        }
    }

    /**
     * The nearest standing, unwrecked stock with an NTM tank (tank car, tender, steam or diesel locomotive) whose
     * wheels are on the track right above.
     */
    public @Nullable FluidCar carAbove(ServerLevel server) {
        AABB area = new AABB(worldPosition.above()).expandTowards(0.0, 2.0, 0.0).inflate(0.2, 0.0, 0.2);
        List<RollingStockEntity> cars = server.getEntitiesOfClass(RollingStockEntity.class, area,
                car -> car instanceof FluidCar && car.isAlive() && !car.isWrecked() && TrackMovement.planarSpeed(car) < STOPPED);
        return cars.stream()
                .min(Comparator.comparingDouble(car -> car.distanceToSqr(worldPosition.getCenter())))
                .map(car -> (FluidCar) car)
                .orElse(null);
    }

    /** An empty buffer takes the type of the car it serves, so the network knows what to send. */
    private void adoptType(FluidType type) {
        if (type == Fluids.NONE || buffer.getTankType() == type || buffer.getFill() > 0) {
            return;
        }
        buffer.setTankType(type);
        invalidateNetwork();
        setChanged();
    }

    private void pump(FluidCar car) {
        FluidType type = buffer.getTankType();
        if (type == Fluids.NONE) {
            return;
        }
        if (drain) {
            if (car.ntmTank().getTankType() != type) {
                return;
            }
            int room = buffer.getMaxFill() - buffer.getFill();
            int moved = car.drain(Math.min(RATE, room));
            if (moved > 0) {
                buffer.setFill(buffer.getFill() + moved);
                setChanged();
            }
        } else {
            int moved = car.fill(type, Math.min(RATE, buffer.getFill()));
            if (moved > 0) {
                buffer.setFill(buffer.getFill() - moved);
                setChanged();
            }
        }
    }

    private void invalidateNetwork() {
        if (level instanceof ServerLevel server) {
            LevelNodeGraph.invalidateEndpointsAt(server, worldPosition);
        }
    }

    // --- NTM duct network ----------------------------------------------------------------------

    @Override
    public FluidTankNTM[] getSendingTanks() {
        return new FluidTankNTM[] {buffer};
    }

    @Override
    public FluidTankNTM[] getReceivingTanks() {
        return new FluidTankNTM[] {buffer};
    }

    @Override
    public FluidTankNTM[] getAllTanks() {
        return new FluidTankNTM[] {buffer};
    }

    @Override
    public long getDemand(FluidType type, int pressure) {
        if (drain || buffer.getPressure() != pressure) {
            return 0;
        }
        return buffer.accepts(type) ? buffer.getMaxFill() - buffer.getFill() : 0;
    }

    @Override
    public long getFluidAvailable(FluidType type, int pressure) {
        if (!drain || buffer.getPressure() != pressure) {
            return 0;
        }
        return buffer.provides(type) ? buffer.getFill() : 0;
    }

    @Override
    public boolean canConnect(FluidType fluid, ForgeDirection dir) {
        return dir != ForgeDirection.UP && buffer.joins(fluid);
    }

    // --- Saving ---------------------------------------------------------------------------------

    @Override
    protected void saveData(DataOut output) {
        super.saveData(output);
        output.putBoolean("drain", drain);
        output.putBoolean("signal", signal);
        buffer.writeToNBT(output, "buffer");
    }

    @Override
    protected void loadData(DataIn input) {
        super.loadData(input);
        drain = input.getBooleanOr("drain", false);
        signal = input.getBooleanOr("signal", false);
        buffer.readFromNBT(input, "buffer");
    }
}
