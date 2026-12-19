package unknownsignal.arg.client;

import dev.engine_room.flywheel.lib.visualization.SimpleEntityVisualizer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import unknownsignal.arg.ArgMod;
import unknownsignal.arg.ArgRegistries;

/** Client-side wiring for ARG's GLB-rendered scout. */
@EventBusSubscriber(modid = ArgMod.MODID, value = Dist.CLIENT)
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

    /**
     * Register a (no-op) vanilla renderer for the scout.
     *
     * <p>Even though the scout's body is drawn by GemRender via a Flywheel visual, a vanilla
     * renderer MUST exist for the entity type: EntityRenderDispatcher.shouldRender() does a
     * map lookup and NPEs ("entityrenderer is null") the moment the scout enters the view
     * frustum if none is registered.</p>
     */
    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ArgRegistries.SCOUT.get(), ScoutDummyRenderer::new);
    }
}