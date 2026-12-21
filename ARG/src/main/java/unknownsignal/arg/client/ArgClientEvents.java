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
        for (net.minecraft.client.resources.PlayerSkin.Model model : event.getSkins()) {
            var renderer = event.getSkin(model);
            if (renderer instanceof PlayerRenderer pr) {
                @SuppressWarnings({"unchecked", "rawtypes"})
                FakeSkinLayer layer = new FakeSkinLayer((RenderLayerParentRaw) pr);
                pr.addLayer(layer);
            }
        }
    }

    /** Bridge type to keep the generic layer plumbing out of the loop body. */
    private interface RenderLayerParentRaw
            extends net.minecraft.client.renderer.entity.RenderLayerParent<
                net.minecraft.client.player.RemotePlayer,
                net.minecraft.client.model.PlayerModel<net.minecraft.client.player.RemotePlayer>> {}
}