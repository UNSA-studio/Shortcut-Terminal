package unknownsignal.arg.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import unknownsignal.arg.client.RecMode;

/**
 * VHS Tape — right-click toggles the REC screen-record mode from your hand.
 * The recorder lives on the render thread, so the toggle happens client-side.
 */
public class VhsTapeItem extends Item {
    public VhsTapeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            RecMode.toggle();
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }
}