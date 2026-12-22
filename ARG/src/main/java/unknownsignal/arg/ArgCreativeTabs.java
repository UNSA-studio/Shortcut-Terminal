package unknownsignal.arg;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Puts ARG's items (spawn egg) into a dedicated creative tab. */
public final class ArgCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ArgMod.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ARG_TAB = TABS.register("arg",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.arg"))
                    .icon(() -> new ItemStack(ArgRegistries.SCOUT_SPAWN_EGG.get()))
                    .displayItems((params, output) -> {
                        output.accept(ArgRegistries.SCOUT_SPAWN_EGG.get());
                        output.accept(ArgRegistries.VHS_TAPE.get());
                        output.accept(ArgRegistries.NUMBERS_RADIO.get());
                        output.accept(ArgRegistries.CIPHER_NOTE.get());
                    })
                    .build());

    private ArgCreativeTabs() {}

    public static void register(net.neoforged.bus.api.IEventBus modEventBus) {
        TABS.register(modEventBus);
    }
}