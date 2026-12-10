package traincraft.item;

import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import traincraft.bootstrap.SoundRegistry;

public class WhistleItem extends Item {

    public WhistleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        level.playSound(player, player.blockPosition(), SoundRegistry.WHISTLE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        return InteractionResultHolder.success(player.getItemInHand(hand));
    }
}
