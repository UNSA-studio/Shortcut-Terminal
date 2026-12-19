package unknownsignal.arg.client;

import dev.engine_room.flywheel.lib.visualization.SimpleEntityVisualizer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import unknownsignal.arg.ArgMod;
import unknownsignal.arg.ArgRegistries;

/** Client-side wiring for ARG's GLB-rendered scout. */
@EventBusSubscriber(modid = ArgMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ArgClientEvents {
    private ArgClientEvents() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> SimpleEntityVisualizer.builder(ArgRegistries.SCOUT.get())
                .factory(ScoutVisual::new)
                // GemRender draws the whole GLB body; the vanilla renderer must not.
                .skipVanillaRender(entity -> true)
                .apply());
    }
}