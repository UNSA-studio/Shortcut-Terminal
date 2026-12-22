package unknownsignal.arg.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Numbers Radio — right-click broadcasts an ARG-style numbers-station burst to everyone
 * in chat: an intro tone note, 5 pseudo-random digit pairs and a closing word.
 */
public class NumbersRadioItem extends Item {
    public NumbersRadioItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            var rnd = ThreadLocalRandom.current();
            StringBuilder burst = new StringBuilder("CHARLIE · ");
            for (int i = 0; i < 5; i++) {
                burst.append(String.format("%02d %02d", rnd.nextInt(100), rnd.nextInt(100)));
                if (i < 4) burst.append(" — ");
            }
            burst.append(" · OUT");
            for (ServerPlayer p : server.players()) {
                p.displayClientMessage(
                        Component.literal("📡 [" + player.getName().getString() + "] " + burst), false);
            }
            level.playSound(null, player.blockPosition(),
                    SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 1.0F, 0.6F);
            player.getCooldowns().addCooldown(this, 40);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}