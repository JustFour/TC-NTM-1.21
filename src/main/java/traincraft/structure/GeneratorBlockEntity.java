package traincraft.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;

import traincraft.TraincraftConfig;

public class GeneratorBlockEntity extends StructureBlockEntity {

    public enum Kind {
        WATER_WHEEL(80, 80),
        WIND_MILL(240, 80),
        DIESEL(320, 80);

        final int capacity;
        final int transfer;

        Kind(int capacity, int transfer) {
            this.capacity = capacity;
            this.transfer = transfer;
        }
    }

    private final Kind kind;
    private final GeneratorStorage handler;
    private int ticks;
    private boolean sheltered;
    private int spinDirection = -1;

    public GeneratorBlockEntity(Kind kind, BlockPos pos, BlockState blockState) {
        super(StructureRegistry.GENERATOR.get(), pos, blockState);
        this.kind = kind;
        this.handler = new GeneratorStorage(kind.capacity, kind.transfer);
    }

    public Kind kind() {
        return kind;
    }

    public int stored() {
        return handler.getEnergyStored();
    }

    public boolean spinning() {
        return state() > 0;
    }

    protected void receive(int amount) {
        handler.set(Math.min(kind.capacity, stored() + amount));
        setChanged();
    }

    public void tick() {
        ticks++;
        produce();
        push();
    }

    protected void produce() {
        if (kind == Kind.WATER_WHEEL) {
            boolean turning = false;
            for (Direction side : Direction.values()) {
                var fluid = level.getFluidState(worldPosition.relative(side));
                if (!fluid.isEmpty() && fluid.getType() != Fluids.LAVA && fluid.getType() != Fluids.FLOWING_LAVA && !fluid.isSource()) {
                    turning = true;
                    break;
                }
            }
            if (turning) {
                receive(5);
            }
            if (turning != spinning()) {
                setState(turning ? 1 : 0);
            }
        } else if (kind == Kind.WIND_MILL) {
            if (ticks % 120 == 0) {
                sheltered = false;
                int radius = TraincraftConfig.WINDMILL_CHECK_RADIUS.get();
                for (int x = -radius; x <= radius && !sheltered; x++) {
                    for (int z = -radius; z <= radius; z++) {
                        if (!level.canSeeSky(worldPosition.offset(x, 1, z))) {
                            sheltered = true;
                            break;
                        }
                    }
                }
                if (spinning() == sheltered) {
                    setState(sheltered ? 0 : 1);
                }
            }
            if (!sheltered && ticks % 4 == 0) {
                receive(Math.max(0, 10 + Math.round(worldPosition.getY() * 0.25F) * 10));
                if (level.isThundering()) {
                    receive(Math.round(stored() * 3.5F));
                } else if (level.isRaining()) {
                    receive(Math.round(stored() * 2.2F));
                }
            }
        }
    }

    private void push() {
        if (stored() == 0) {
            return;
        }
        for (Direction side : Direction.values()) {
            IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, worldPosition.relative(side), side.getOpposite());
            if (target == null) {
                continue;
            }
            int accepted = target.receiveEnergy(Math.min(stored(), kind.transfer), false);
            if (accepted > 0) handler.set(stored() - accepted);
        }
    }

    public IEnergyStorage handler() {
        return handler;
    }

    @Override
    protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
        super.loadAdditional(input, registries);
        handler.set(input.getInt("energy"));
    }

    @Override
    protected void saveAdditional(CompoundTag output, HolderLookup.Provider registries) {
        super.saveAdditional(output, registries);
        output.putInt("energy", stored());
    }

    private final class GeneratorStorage extends EnergyStorage {
        GeneratorStorage(int capacity, int transfer) {
            super(capacity, 0, transfer);
        }

        void set(int amount) {
            energy = Math.clamp(amount, 0, capacity);
            setChanged();
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            int extracted = super.extractEnergy(maxExtract, simulate);
            if (!simulate && extracted > 0) setChanged();
            return extracted;
        }
    }
}
