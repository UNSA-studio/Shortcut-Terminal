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
 * <p>Rendering goes through Polaris Obj Importer (modid {@code obj_importer}): we bake the GLB
 * into its vanilla-vertex cache and draw it with a normal {@code EntityRenderer}. That avoids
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