package unknownsignal.arg.client;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import unknownsignal.arg.ArgMod;
import unknownsignal.arg.entity.ScoutEntity;

/**
 * Dummy vanilla renderer for the scout.
 *
 * <p>The actual 3D body is drawn by GemRender through a Flywheel visual. But a vanilla renderer
 * MUST still be registered for the entity type, otherwise EntityRenderDispatcher returns null and
 * the game NPEs ("entityrenderer is null") the moment the scout enters the view frustum. This
 * renderer draws nothing (shadow disabled too) and simply satisfies the dispatcher lookup.</p>
 */
public class ScoutDummyRenderer extends EntityRenderer<ScoutEntity> {
    public ScoutDummyRenderer(EntityRendererProvider.Context context) {
        super(context);
        // GemRender draws its own shadow via the visual; avoid a double shadow.
        this.shadowRadius = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(ScoutEntity entity) {
        // Never actually rendered; just needs to be non-null.
        return ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/entity/scout.png");
    }
}