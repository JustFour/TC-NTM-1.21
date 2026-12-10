package traincraft.ntm;

import com.hbm.sound.ModSounds;

import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import traincraft.Traincraft;
import traincraft.vehicle.entity.NukeFlatFreightEntity;

/**
 * NTM's detonator, for the special flat. A sneaking click on the wagon binds the detonator to it (the wagon does
 * that itself); a plain click with a bound detonator then sets the bomb off wherever the wagon is, as long as the
 * wagon is loaded. Binding the detonator to a block again, as NTM does, forgets the wagon.
 */
@EventBusSubscriber(modid = Traincraft.MODID)
public final class NukeDetonatorHook {

    private NukeDetonatorHook() {}

    @SubscribeEvent
    static void onUse(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        Player player = event.getEntity();
        if (!NukeFlatFreightEntity.isDetonator(stack) || player.isShiftKeyDown()) {
            return;
        }
        UUID wagonId = NukeFlatFreightEntity.boundWagon(stack);
        if (wagonId == null) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(player.level() instanceof ServerLevel here)) {
            return;
        }
        NukeFlatFreightEntity wagon = null;
        for (ServerLevel level : here.getServer().getAllLevels()) {
            if (level.getEntity(wagonId) instanceof NukeFlatFreightEntity found) {
                wagon = found;
                break;
            }
        }
        if (wagon == null) {
            player.sendSystemMessage(Component.translatableWithFallback(
                    "tc.nuke.no_signal", "No signal: the special flat is out of reach").withStyle(ChatFormatting.RED));
            return;
        }
        if (!wagon.isComplete()) {
            player.sendSystemMessage(Component.translatableWithFallback(
                    "tc.nuke.incomplete", "The bomb is not assembled").withStyle(ChatFormatting.RED));
            return;
        }
        here.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.TECH_BLEEP.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        wagon.detonate(player.getUUID());
    }

    @SubscribeEvent
    static void onBindToBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (event.getEntity().isShiftKeyDown()
                && NukeFlatFreightEntity.isDetonator(stack)
                && NukeFlatFreightEntity.boundWagon(stack) != null) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(NukeFlatFreightEntity.DETONATOR_TAG));
        }
    }
}
