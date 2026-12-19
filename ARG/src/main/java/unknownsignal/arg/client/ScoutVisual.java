package unknownsignal.arg.client;

import com.wf.gemrender.asset.GemRenderModels;
import com.wf.gemrender.asset.ModelCache;
import com.wf.gemrender.entity.GemRenderEntityVisual;
import com.wf.gemrender.gltf.AnimationPhase;
import com.wf.gemrender.gltf.GemRenderGltfModel;
import com.wf.gemrender.gltf.GltfAnimation;
import com.wf.gemrender.gltf.GltfPaletteLayout;
import com.wf.gemrender.gltf.NodeOscillate;
import com.wf.gemrender.gltf.NodeTable;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.visual.component.ShadowComponent;
import net.minecraft.resources.ResourceLocation;
import unknownsignal.arg.ArgMod;
import unknownsignal.arg.entity.ScoutEntity;

/**
 * Draws the scout GLB body through GemRender.
 *
 * <p>Two animation layers:</p>
 * <ul>
 *   <li>layer 0 — the bundled "Antenna · deploy from stowed position" node-rotation clip;</li>
 *   <li>layer 1 — a <b>procedural turret scan</b>: the "Turret | faceted multi-camera optical
 *       head" node (GLB node 11, pivot at (0, 2.377, 0.52)) is oscillated about Y with a small
 *       base bias, so the camera head slowly sweeps left/right like a surveillance turret.</li>
 * </ul>
 *
 * <p>The GLB has no skin — GemRender imports each node as a rigid part, so a node rotation driver
 * on the turret slot rotates just that node (and any children) around its own pivot.</p>
 */
public final class ScoutVisual extends GemRenderEntityVisual<ScoutEntity> {
    public static final ResourceLocation MODEL_LOCATION =
            ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "models/scout/scout.glb");
    private static final ModelCache.Handle<GemRenderGltfModel> MODEL_HANDLE =
            GemRenderModels.handle(MODEL_LOCATION);

    /** Clip name in the GLB; falls back to whichever animation the importer found. */
    private static final String ANTENNA = "Antenna \u2022 deploy from stowed position";
    /** Exact glTF node name of the multi-camera turret head (node 11). */
    private static final String TURRET_NODE = "Turret | faceted multi-camera optical head";

    /** Half-sweep of the turret scan, in radians (~35°). */
    private static final float SCAN_AMPLITUDE = (float) Math.toRadians(35.0);
    /** One full left→right→left sweep. */
    private static final float SCAN_PERIOD_SECONDS = 6.0f;
    /** Constant heading bias: where the turret sits when it "rests". */
    private static final float SCAN_BASE = (float) Math.toRadians(-15.0);

    private AnimationPhase phase;
    private GltfAnimation scanClip;
    private boolean scanResolved;

    public ScoutVisual(VisualizationContext ctx, ScoutEntity entity, float partialTick) {
        super(ctx, entity, partialTick, MODEL_HANDLE);
        addComponent(new ShadowComponent(ctx, entity).radius(1.4f));
    }

    @Override
    protected int layers() {
        return 2; // antenna clip + procedural turret scan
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

        // ---- layer 1: procedural turret scan -------------------------------------------
        if (!scanResolved) {
            scanResolved = true; // only try once per visual
            try {
                GltfPaletteLayout layout = model.layout();
                NodeTable table = layout.nodeTable();
                int slot = table.slotOfName(TURRET_NODE);
                if (slot >= 0 && table.isPosable(slot)) {
                    NodeOscillate sweep = NodeOscillate.about(table, slot,
                            0f, 1f, 0f,                 // rotate about +Y
                            SCAN_BASE, SCAN_AMPLITUDE,  // base + amplitude
                            SCAN_PERIOD_SECONDS,
                            0.0f);                      // phase turns
                    scanClip = GltfAnimation.procedural("arg_turret_scan", sweep);
                }
            } catch (Throwable t) {
                ArgMod.LOGGER.warn("ARG: turret scan animation unavailable", t);
            }
        }
        if (scanClip != null) {
            clips[1] = scanClip;
            times[1] = (entity.tickCount + partialTick) / 20.0f;
        }
    }
}