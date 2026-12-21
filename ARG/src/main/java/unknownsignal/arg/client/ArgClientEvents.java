package unknownsignal.arg.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import unknownsignal.arg.ArgMod;
import unknownsignal.arg.ArgRegistries;

/**
 * Client-side wiring for ARG: the GLB scout renderer and the fake-player skin layer.
 */
@EventBusSubscriber(modid = ArgMod.MODID, value = Dist.CLIENT)
public final class ArgClientEvents {
    private ArgClientEvents() {}

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ArgRegistries.SCOUT.get(), ScoutPolarisRenderer::new);
    }

    /** Adds the fake-player skin layer to every vanilla player renderer variant. */
    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer pr) {
                pr.addLayer(new FakeSkinLayer(pr));
            }
        }
    }
}