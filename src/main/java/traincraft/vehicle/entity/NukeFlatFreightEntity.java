package traincraft.vehicle.entity;

import com.hbm.blocks.bomb.ModBombBlocks;
import com.hbm.config.BombConfig;
import com.hbm.entity.effect.EntityNukeTorex;
import com.hbm.entity.logic.EntityNukeExplosionMK5;
import com.hbm.items.ModBombItems;
import com.hbm.items.ModMissileItems;
import com.hbm.sound.ModSounds;

import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

import traincraft.bootstrap.ItemRegistry;
import traincraft.vehicle.definition.VehicleDefinition;
import traincraft.vehicle.definition.VehicleDefinitions;
import traincraft.vehicle.inventory.NukeFlatMenu;

/**
 * A steel special flat that carries NTM's Gadget. The bomb is assembled on the wagon, in the same six slots the
 * Gadget block has -- the wiring, four explosive lenses, the core -- and shows on the cradle as it goes together.
 * A complete bomb goes off from the firing desk's timer, from an NTM detonator bound to the wagon, or when the wagon
 * is wrecked in a collision; the blast is the Gadget block's own, its radius from NTM's bomb config.
 */
public class NukeFlatFreightEntity extends FreightEntity {

    /** The Gadget itself comes first; the six parts go in only once it stands on the cradle. */
    public static final int GADGET = 0, WIRING = 1, CORE = 6, SLOTS = 7;
    /** Bits of {@link #parts()}: the Gadget, the wiring, the lens set (any lens or the core), and completeness. */
    public static final int HAS_GADGET = 1, HAS_WIRING = 2, HAS_BODY = 4, COMPLETE = 8;

    /** The timer's range, seconds. */
    public static final int TIMER_MIN = 0, TIMER_MAX = 600, TIMER_DEFAULT = 10;

    /** Menu buttons, sent with the vanilla container button packet. */
    public static final int BUTTON_MINUS_10 = 0, BUTTON_MINUS_1 = 1, BUTTON_PLUS_1 = 2, BUTTON_PLUS_10 = 3,
            BUTTON_START = 4, BUTTON_ABORT = 5;

    /** Where a detonator keeps the wagon it is bound to. */
    public static final String DETONATOR_TAG = "tc_nuke_wagon";

    private static final EntityDataAccessor<Integer> PARTS =
            SynchedEntityData.defineId(NukeFlatFreightEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TIMER =
            SynchedEntityData.defineId(NukeFlatFreightEntity.class, EntityDataSerializers.INT);
    /** Ticks left on a running countdown, -1 when none is running. */
    private static final EntityDataAccessor<Integer> COUNTDOWN =
            SynchedEntityData.defineId(NukeFlatFreightEntity.class, EntityDataSerializers.INT);

    private @Nullable UUID armedBy;

    public NukeFlatFreightEntity(EntityType<? extends NukeFlatFreightEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public VehicleDefinition spec() {
        return VehicleDefinitions.FREIGHT_NUKE_FLAT;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatableWithFallback("entity.tc.freight_nuke_flat", "Special flat (Gadget)");
    }

    @Override
    protected Item getDropItem() {
        return ItemRegistry.FREIGHT_NUKE_FLAT.get();
    }

    @Override
    public float optimalDistance(RollingStockEntity other) {
        return 1.32F; // the coupler heads end at 20.7 px; the other Soviet wagons share the +0.03 gap
    }

    @Override
    protected double wheelRadius() {
        return 3.3 / 16; // the ЦНИИ-Х3 bogie's wheels
    }

    @Override
    protected int cargoSlots() {
        return SLOTS;
    }

    @Override
    public int inventoryRows() {
        return 1;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PARTS, 0);
        builder.define(TIMER, TIMER_DEFAULT);
        builder.define(COUNTDOWN, -1);
    }

    // --- The bomb ------------------------------------------------------------------------------

    /** The part each slot takes, as the Gadget block has them. */
    public static boolean fits(int slot, ItemStack stack) {
        if (slot == GADGET) return isGadget(stack);
        Item item = stack.getItem();
        if (slot == WIRING) return item == ModBombItems.gadget_wireing.get();
        if (slot == CORE) return item == ModBombItems.gadget_core.get();
        return slot > WIRING && slot < CORE && item == ModBombItems.early_explosive_lenses.get();
    }

    /** Whether the stack is NTM's Gadget block, the bomb itself that the parts go into. */
    public static boolean isGadget(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ModBombBlocks.nuke_gadget.get().asItem());
    }

    /** Whether the Gadget itself stands on the cradle; the parts go in only after it. */
    public boolean gadgetInstalled() {
        return (parts() & HAS_GADGET) != 0;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (countdown() >= 0 || !fits(slot, stack)) {
            return false;
        }
        // the parts belong in a Gadget that is already on the wagon
        return slot == GADGET || gadgetInstalled();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        updateParts();
    }

    private void updateParts() {
        if (level().isClientSide()) {
            return;
        }
        int parts = 0;
        boolean complete = true;
        for (int slot = 0; slot < SLOTS; slot++) {
            boolean in = fits(slot, getItem(slot));
            complete &= in;
            if (!in) {
                continue;
            }
            if (slot == GADGET) parts |= HAS_GADGET;
            else if (slot == WIRING) parts |= HAS_WIRING;
            else parts |= HAS_BODY;
        }
        if (complete) parts |= COMPLETE;
        entityData.set(PARTS, parts);
        if (!complete && countdown() >= 0) {
            abort(null);
        }
    }

    public int parts() {
        return entityData.get(PARTS);
    }

    public boolean isComplete() {
        return (parts() & COMPLETE) != 0;
    }

    public int timerSeconds() {
        return entityData.get(TIMER);
    }

    public int countdown() {
        return entityData.get(COUNTDOWN);
    }

    /** A button in the wagon's screen: the timer, starting the countdown, stopping it. */
    public boolean pressButton(Player player, int button) {
        if (refusesLocked(player, ItemStack.EMPTY)) {
            return false;
        }
        switch (button) {
            case BUTTON_MINUS_10, BUTTON_MINUS_1, BUTTON_PLUS_1, BUTTON_PLUS_10 -> {
                if (countdown() >= 0) return false;
                int step = switch (button) {
                    case BUTTON_MINUS_10 -> -10;
                    case BUTTON_MINUS_1 -> -1;
                    case BUTTON_PLUS_1 -> 1;
                    default -> 10;
                };
                entityData.set(TIMER, Math.clamp(timerSeconds() + step, TIMER_MIN, TIMER_MAX));
                return true;
            }
            case BUTTON_START -> {
                return start(player);
            }
            case BUTTON_ABORT -> {
                abort(player);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private boolean start(Player player) {
        if (!isComplete()) {
            player.sendSystemMessage(Component.translatableWithFallback(
                    "tc.nuke.incomplete", "The bomb is not assembled").withStyle(ChatFormatting.RED));
            return false;
        }
        if (countdown() >= 0) {
            return false;
        }
        armedBy = player.getUUID();
        if (timerSeconds() <= 0) {
            detonate(player.getUUID());
            return true;
        }
        entityData.set(COUNTDOWN, timerSeconds() * 20);
        level().playSound(null, getX(), getY(), getZ(), ModSounds.TECH_BOOP.get(), SoundSource.BLOCKS, 2.0F, 1.0F);
        return true;
    }

    private void abort(@Nullable Player player) {
        if (countdown() < 0) {
            return;
        }
        entityData.set(COUNTDOWN, -1);
        armedBy = null;
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1.0F, 0.6F);
        if (player != null) {
            player.sendSystemMessage(Component.translatableWithFallback("tc.nuke.aborted", "Countdown stopped"));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide() || isRemoved()) {
            return;
        }
        int left = countdown();
        if (left < 0) {
            return;
        }
        if (left == 0) {
            detonate(armedBy);
            return;
        }
        // a beep every second, every quarter second in the last five
        if (left % 20 == 0 || (left <= 100 && left % 5 == 0)) {
            level().playSound(null, getX(), getY(), getZ(), ModSounds.TECH_BOOP.get(), SoundSource.BLOCKS,
                    2.0F, left <= 100 ? 1.6F : 1.0F);
        }
        entityData.set(COUNTDOWN, left - 1);
    }

    /** A collision that throws the wagon off the rails sets off a complete bomb. */
    @Override
    protected void onWrecked() {
        super.onWrecked();
        if (isComplete()) {
            detonate(armedBy);
        }
    }

    /**
     * The Gadget block's blast, where the bomb stands: the wagon and the bomb's parts go with it. Nothing happens
     * unless the bomb is complete.
     */
    public boolean detonate(@Nullable UUID detonator) {
        if (!(level() instanceof ServerLevel level) || isRemoved() || !isComplete()) {
            return false;
        }
        Vec3 at = bodyMiddle().add(0.0, 1.0, 0.0);
        int radius = BombConfig.gadgetRadius;
        clearContent();
        entityData.set(COUNTDOWN, -1);
        ejectPassengers();
        discard();
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS,
                1.0F, level.getRandom().nextFloat() * 0.1F + 0.9F);
        EntityNukeExplosionMK5 blast = EntityNukeExplosionMK5.statFac(level, radius, at.x, at.y, at.z);
        if (blast != null) {
            blast.detonator = detonator;
            if (level.addFreshEntity(blast)) {
                blast.startChunkLoading();
            }
        }
        if (BombConfig.enableNukeClouds) {
            EntityNukeTorex cloud = EntityNukeTorex.statFac(level, at.x, at.y, at.z, radius);
            if (cloud != null && level.addFreshEntity(cloud)) {
                cloud.startChunkLoading();
            }
        }
        return true;
    }

    // --- The NTM detonator ---------------------------------------------------------------------

    /** Whether the stack is NTM's plain detonator. */
    public static boolean isDetonator(ItemStack stack) {
        return stack.getItem() == ModMissileItems.detonator.get();
    }

    /** The wagon a detonator was bound to, if it was. */
    public static @Nullable UUID boundWagon(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return null;
        }
        CompoundTag tag = data.copyTag();
        return tag.hasUUID(DETONATOR_TAG) ? tag.getUUID(DETONATOR_TAG) : null;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && isDetonator(held)) {
            if (level().isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            if (refusesLocked(player, held)) {
                return InteractionResult.SUCCESS;
            }
            UUID id = getUUID();
            CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putUUID(DETONATOR_TAG, id));
            player.sendSystemMessage(Component.translatableWithFallback(
                    "tc.nuke.bound", "Detonator bound to the special flat").withStyle(ChatFormatting.GREEN));
            level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.TECH_BOOP.get(),
                    SoundSource.PLAYERS, 1.0F, 1.0F);
            return InteractionResult.SUCCESS;
        }
        return super.interact(player, hand);
    }

    // --- Menu and saving -----------------------------------------------------------------------

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new NukeFlatMenu(containerId, inventory, this);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag input) {
        super.readAdditionalSaveData(input);
        migrateLegacyParts();
        entityData.set(TIMER, input.contains("nukeTimer") ? Math.clamp(input.getInt("nukeTimer"), TIMER_MIN, TIMER_MAX) : TIMER_DEFAULT);
        entityData.set(COUNTDOWN, input.contains("nukeCountdown") ? input.getInt("nukeCountdown") : -1);
        armedBy = input.hasUUID("nukeArmedBy") ? input.getUUID("nukeArmedBy") : null;
        updateParts();
    }

    /**
     * A wagon saved before the Gadget slot existed kept its six parts from slot 0. When slot 0 holds a part that
     * only fits a later slot and the later slots are empty, the six move up one.
     */
    private void migrateLegacyParts() {
        if (getItem(GADGET).isEmpty() || fits(GADGET, getItem(GADGET))) {
            return;
        }
        for (int slot = WIRING; slot < SLOTS; slot++) {
            if (!getItem(slot).isEmpty()) {
                return;
            }
        }
        for (int slot = CORE; slot >= WIRING; slot--) {
            setItem(slot, getItem(slot - 1));
        }
        setItem(GADGET, ItemStack.EMPTY);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag output) {
        super.addAdditionalSaveData(output);
        output.putInt("nukeTimer", timerSeconds());
        output.putInt("nukeCountdown", countdown());
        if (armedBy != null) {
            output.putUUID("nukeArmedBy", armedBy);
        }
    }
}
