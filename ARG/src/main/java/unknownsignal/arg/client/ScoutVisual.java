package unknownsignal.arg.client;

import com.wf.gemrender.asset.GemRenderModels;
import com.wf.gemrender.asset.ModelCache;
import com.wf.gemrender.entity.GemRenderEntityVisual;
import com.wf.gemrender.gltf.AnimationPhase;
import com.wf.gemrender.gltf.GemRenderGltfModel;
import com.wf.gemrender.gltf.GltfAnimation;
import com.wf.gemrender.gltf.GltfPaletteLayout;
import com.wf.gemrender.gltf.NodeRotation;
import com.wf.gemrender.gltf.NodeTable;
import com.wf.gemrender.gltf.PoseDriver;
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
 *   <li>layer 1 — the <b>player-aimed turret</b>: the "Turret | faceted multi-camera optical
 *       head" node (GLB node 11, pivot at (0, 2.377, 0.52)) is rotated about Y so it points
 *       wherever the rider is looking, relative to the hull. It is a full 360° rotation with no
 *       clamp — {@code times[1]} carries the angle (in radians) rather than a time.</li>
 * </ul>
 *
 * <p>Why stuffing the angle into the time slot works: GemRender keys its pose cache on
 * {@code (clip, bucket(time), lod)}. The time is quantised to 1/128 s, which for our angle-as-time
 * trick means ~0.45° granularity — plenty for aiming, and it buys us the pose sharing for free:
 * two scouts at the same relative angle share one evaluated pose.</p>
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

    private AnimationPhase phase;
    private GltfAnimation turretClip;
    private boolean turretResolved;

    public ScoutVisual(VisualizationContext ctx, ScoutEntity entity, float partialTick) {
        super(ctx, entity, partialTick, MODEL_HANDLE);
        addComponent(new ShadowComponent(ctx, entity).radius(1.4f));
    }

    @Override
    protected int layers() {
        return 2; // antenna clip + player-aimed turret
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

        // ---- layer 1: turret aims at the rider's view (angle carried in the time slot) ----
        if (!turretResolved) {
            turretResolved = true; // only try once per visual
            try {
                turretClip = buildTurretClip(model);
            } catch (Throwable t) {
                ArgMod.LOGGER.warn("ARG: turret aim animation unavailable", t);
            }
        }
        if (turretClip != null) {
            clips[1] = turretClip;
            times[1] = (float) Math.toRadians(entity.getTurretYaw());
        }
    }

    /** Builds a 1-driver clip whose driver reads the "time" argument as a Y-rotation in radians. */
    private static GltfAnimation buildTurretClip(GemRenderGltfModel model) {
        GltfPaletteLayout layout = model.layout();
        NodeTable table = layout.nodeTable();
        int slot = table.slotOfName(TURRET_NODE);
        if (slot < 0 || !table.isPosable(slot)) return null;
        return GltfAnimation.procedural("arg_turret_aim", new TurretAngleDriver(table, slot));
    }

    /** Rotates the turret node about +Y by exactly {@code t} radians (t = the time argument). */
    private record TurretAngleDriver(int offset) implements PoseDriver {
        private TurretAngleDriver(NodeTable table, int slot) {
            this(NodeRotation.offsetOf(table, slot));
        }

        @Override
        public void apply(float t, float[] state) {
            NodeRotation.compose(state, offset, 0.0F, 1.0F, 0.0F, t);
        }

        @Override
        public float cycleSeconds() {
            // Non-repeating: the driver is a pure function of t (the angle), not a cycle.
            return 0.0F;
        }
    }
}