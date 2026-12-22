package unknownsignal.arg.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
 * Cipher Note — right-click encodes a random phrase with a Caesar shift and prints both the
 * ciphertext and the shift so the holder can share the puzzle in chat.
 * The web terminal's "decode" instruction reverses any shift.
 */
public class CipherNoteItem extends Item {
    private static final String[] PHRASES = {
            "THE BEACON WAKES AT DAWN",
            "FOLLOW THE WHITE SIGNAL",
            "SCOUT SEVEN REPORTS NO CONTACT",
            "THE ANTENNA REMEMBERS",
            "NUMBERS NEVER LIE",
            "RETURN TO THE SATELLITE YARD"
    };

    public CipherNoteItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            var rnd = ThreadLocalRandom.current();
            String plain = PHRASES[rnd.nextInt(PHRASES.length)];
            int shift = 1 + rnd.nextInt(25);
            StringBuilder cipher = new StringBuilder();
            for (char c : plain.toCharArray()) {
                if (c >= 'A' && c <= 'Z') {
                    cipher.append((char) ('A' + (c - 'A' + shift) % 26));
                } else {
                    cipher.append(c);
                }
            }
            server.getServer().getPlayerList().broadcastSystemMessage(Component.literal(
                    "🔍 [" + player.getName().getString() + "] CIPHER(" + shift + "): " + cipher), false);
            level.playSound(null, player.blockPosition(),
                    SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.0F);
            player.getCooldowns().addCooldown(this, 30);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}