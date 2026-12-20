package unknownsignal.arg.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import unknownsignal.arg.ArgMod;
import unknownsignal.arg.ArgRegistries;

/**
 * Client-side wiring for ARG's GLB-rendered scout.
 *
 * <p>Rendering goes through PulseLib ({@code pulselib}): the GLB model
 * is registered through its plugin API and drawn with its {@code PEntityRenderer}. Avoids
 * compute shaders entirely, which matters because the target phone's GPU does not support them
 * (GemRender needs compute and fell back to CPU there, leaving the model invisible).</p>
 */
@EventBusSubscriber(modid = ArgMod.MODID, value = Dist.CLIENT)
public final class ArgClientEvents {
    private ArgClientEvents() {}

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ArgRegistries.SCOUT.get(), ScoutPolarisRenderer::new);
    }
}