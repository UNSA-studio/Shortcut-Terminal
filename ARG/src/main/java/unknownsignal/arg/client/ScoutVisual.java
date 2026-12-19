package unknownsignal.arg.client;

import com.wf.gemrender.asset.GemRenderModels;
import com.wf.gemrender.asset.ModelCache;
import com.wf.gemrender.entity.GemRenderEntityVisual;
import com.wf.gemrender.gltf.AnimationPhase;
import com.wf.gemrender.gltf.GemRenderGltfModel;
import com.wf.gemrender.gltf.GltfAnimation;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.visual.component.ShadowComponent;
import net.minecraft.resources.ResourceLocation;
import unknownsignal.arg.ArgMod;
import unknownsignal.arg.entity.ScoutEntity;

/**
 * Draws the scout GLB body through GemRender.
 *
 * <p>The model has no skeleton: GemRender imports each node as a rigid part and keeps the bundled
 * "Antenna deploy" node-rotation animation as a playable clip. The handle is cached so it survives
 * resource reloads; {@code model()} may return null on the first frames, and the base class delays
 * acquiring the instance until the model answers.</p>
 */
public final class ScoutVisual extends GemRenderEntityVisual<ScoutEntity> {
    public static final ResourceLocation MODEL_LOCATION =
            ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "models/scout/scout.glb");
    private static final ModelCache.Handle<GemRenderGltfModel> MODEL_HANDLE =
            GemRenderModels.handle(MODEL_LOCATION);

    /** Clip name in the GLB; falls back to whichever animation the importer found. */
    private static final String ANTENNA = "Antenna \u2022 deploy from stowed position";

    private AnimationPhase phase;

    public ScoutVisual(VisualizationContext ctx, ScoutEntity entity, float partialTick) {
        super(ctx, entity, partialTick, MODEL_HANDLE);
        addComponent(new ShadowComponent(ctx, entity).radius(1.4f));
    }

    @Override
    protected void animate(float partialTick, GltfAnimation[] clips, float[] times) {
        GemRenderGltfModel model = model();
        if (model == null) return;
        if (phase == null) {
            GltfAnimation clip = model.animation(ANTENNA);
            if (clip == null && !model.animations().isEmpty()) {
                clip = model.animations().values().iterator().next();
            }
            phase = AnimationPhase.scattered(clip, entity.getId());
        }
        clips[0] = phase.clip();
        times[0] = phase.timeAt((entity.tickCount + partialTick) / 20.0f);
    }
}