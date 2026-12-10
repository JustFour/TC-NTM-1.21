package traincraft.vehicle.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.nbt.CompoundTag;

import traincraft.vehicle.inventory.WorkCartMenu;

public abstract class WorkCartEntity extends FreightEntity {

    public static final int INPUT_SLOT = 0;
    public static final int FUEL_SLOT = 1;
    public static final int OUTPUT_SLOT = 2;
    public static final int COOK_TIME = 200;

    private static final EntityDataAccessor<Integer> COOK =
            SynchedEntityData.defineId(WorkCartEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BURN =
            SynchedEntityData.defineId(WorkCartEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BURN_TOTAL =
            SynchedEntityData.defineId(WorkCartEntity.class, EntityDataSerializers.INT);

    protected WorkCartEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected int cargoSlots() {
        return 3;
    }

    /** A work cart is a crew car: there is room aboard for someone to ride along. */
    @Override
    protected boolean seatsRider() {
        return true;
    }

    /**
     * The seat point, in blocks above the cart's origin before the stock scale: the top of the floor (or bench)
     * under the middle of the car plus 0.38. The game puts the rider's feet 0.6 below the attachment point, which is
     * the seat point less 0.4, and a sitting player's seat is 0.625 above their feet. Without it the
     * rider would sit on top of the hitbox, in the roof. SeatTest checks it against each model.
     */
    protected abstract double seatHeight();

    @Override
    protected net.minecraft.world.phys.Vec3 getPassengerAttachmentPoint(
            net.minecraft.world.entity.Entity passenger, net.minecraft.world.entity.EntityDimensions dimensions, float scale) {
        return new net.minecraft.world.phys.Vec3(0.0, driverFeetOffset(passenger, seatHeight()), 0.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COOK, 0);
        builder.define(BURN, 0);
        builder.define(BURN_TOTAL, 0);
    }

    public int cookProgress(int pixels) {
        return entityData.get(COOK) * pixels / COOK_TIME;
    }

    public int burnRemaining(int pixels) {
        int total = entityData.get(BURN_TOTAL);
        return total == 0 ? 0 : entityData.get(BURN) * pixels / total;
    }

    public boolean isBurning() {
        return entityData.get(BURN) > 0;
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new WorkCartMenu(containerId, inventory, this);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        int burn = entityData.get(BURN);
        if (burn > 0) {
            burn--;
        }
        ItemStack result = smeltingResult(server);
        if (burn == 0 && !result.isEmpty() && fits(result)) {
            ItemStack fuel = getItem(FUEL_SLOT);
            int ticks = fuel.getBurnTime(null);
            if (ticks > 0) {
                burn = ticks;
                entityData.set(BURN_TOTAL, ticks);
                var remainder = fuel.getCraftingRemainingItem();
                fuel.shrink(1);
                if (fuel.isEmpty() && !remainder.isEmpty()) {
                    setItem(FUEL_SLOT, remainder);
                }
            }
        }
        int cook = entityData.get(COOK);
        if (burn > 0 && !result.isEmpty() && fits(result)) {
            cook++;
            if (cook >= COOK_TIME) {
                cook = 0;
                ItemStack output = getItem(OUTPUT_SLOT);
                if (output.isEmpty()) {
                    setItem(OUTPUT_SLOT, result.copy());
                } else {
                    output.grow(result.getCount());
                }
                getItem(INPUT_SLOT).shrink(1);
                setChanged();
            }
        } else {
            cook = 0;
        }
        entityData.set(BURN, burn);
        entityData.set(COOK, cook);
    }

    private ItemStack smeltingResult(ServerLevel server) {
        ItemStack input = getItem(INPUT_SLOT);
        if (input.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return server.getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(input), server)
                .map(holder -> holder.value().assemble(new SingleRecipeInput(input), server.registryAccess()))
                .orElse(ItemStack.EMPTY);
    }

    private boolean fits(ItemStack result) {
        ItemStack output = getItem(OUTPUT_SLOT);
        return output.isEmpty()
                || ItemStack.isSameItemSameComponents(output, result)
                        && output.getCount() + result.getCount() <= output.getMaxStackSize();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag input) {
        super.readAdditionalSaveData(input);
        entityData.set(BURN, input.getInt("furnaceBurnTime"));
        entityData.set(BURN_TOTAL, input.getInt("currentItemBurnTime"));
        entityData.set(COOK, input.getInt("furnaceCookTime"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag output) {
        super.addAdditionalSaveData(output);
        output.putInt("furnaceBurnTime", entityData.get(BURN));
        output.putInt("currentItemBurnTime", entityData.get(BURN_TOTAL));
        output.putInt("furnaceCookTime", entityData.get(COOK));
    }
}
