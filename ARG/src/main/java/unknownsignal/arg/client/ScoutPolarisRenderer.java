package unknownsignal.arg.client;

import com.levodoubt.objuilder.client.DomainModelCache;
import com.levodoubt.objuilder.client.StaticModelBuffer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import unknownsignal.arg.ArgMod;
import unknownsignal.arg.entity.ScoutEntity;

/**
 * Renders the scout GLB body through Polaris Obj Importer's baked vanilla-vertex buffer.
 *
 * <p>This is a plain {@link EntityRenderer} that draws a {@link StaticModelBuffer} (built from
 * {@code DefaultVertexFormat.NEW_ENTITY} + vanilla RenderType shaders). No compute shaders, no
 * Flywheel — it runs on the low-end mobile GPU where GemRender failed.</p>
 */
public class ScoutPolarisRenderer extends EntityRenderer<ScoutEntity> {
    private static final ResourceLocation TEXTURE_FALLBACK =
            ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/entity/scout.png");

    public ScoutPolarisRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F; // Polaris draws its own shading; avoid a double blob
    }

    @Override
    public void render(ScoutEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        ScoutModelBake.bakeIfNeeded();
        int modelId = ScoutModelBake.modelId();
        if (modelId < 0) return;

        poseStack.pushPose();

        // The model's forward axis is +Z (matching the GLB's wheel/back layout): rotate the hull
        // by its yaw so the nose points where the entity faces. Minecraft yaw grows clockwise
        // (Axis.YP positive rotation), matching the GLB's right-handed +Z-forward convention.
        poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));

        // Polaris places the model with its pivot at the entity origin; the GLB's origin sits at
        // wheel-centre height, so lift the model so the wheels rest on the ground block.
        poseStack.translate(0.0D, 0.0D, 0.0D);

        StaticModelBuffer buf = DomainModelCache.getStaticBuffer(modelId, false, packedLight);
        if (buf != null) {
            buf.draw(poseStack.last());
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(ScoutEntity entity) {
        return TEXTURE_FALLBACK;
    }
}