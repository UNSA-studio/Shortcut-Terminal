package unknownsignal.arg.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import unknownsignal.arg.ArgMod;
import unknownsignal.arg.FakePlayers;

/**
 * Applies the configured fake-player skin to every RemotePlayer whose UUID is a synthetic
 * arg-fake UUID. Registered as a player render layer; vanilla default when no skin is set.
 */
public class FakeSkinLayer extends RenderLayer<RemotePlayer, PlayerModel<RemotePlayer>> {
    public FakeSkinLayer(RenderLayerParent<RemotePlayer, PlayerModel<RemotePlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int light,
                       RemotePlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!FakePlayers.isFake(player.getUUID())) return;
        ResourceLocation tex = FakeSkins.skinTexture();
        if (tex == null) return; // vanilla default
        PlayerModel<RemotePlayer> model = getParentModel();
        model.renderToBuffer(poseStack,
                buffer.getBuffer(RenderType.entityTranslucent(tex)),
                light, OverlayTexture.NO_OVERLAY, -1);
    }
}