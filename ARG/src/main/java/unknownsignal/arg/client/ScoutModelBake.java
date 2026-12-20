package unknownsignal.arg.client;

import com.levodoubt.objuilder.client.DomainModelCache;
import com.levodoubt.objuilder.command.ObjImportCommand;
import com.levodoubt.objuilder.core.GlbModel;
import com.levodoubt.objuilder.core.GlbParser;
import com.levodoubt.objuilder.core.ObjMesh;
import com.levodoubt.objuilder.core.Voxelizer;
import com.levodoubt.objuilder.animation.GlbAnimationController;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import unknownsignal.arg.ArgMod;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loads the scout GLB from our jar's assets and bakes it into Polaris Obj Importer's vanilla
 * vertex cache ({@link DomainModelCache}).
 *
 * <p>Everything here uses Polaris's public API and the plain RenderType / VertexConsumer path —
 * no compute shaders, no Flywheel. That is the whole point: the test device's GPU cannot run
 * compute shaders (GemRender failed there with GL_INVALID_ENUM on glCreateShader(GL_COMPUTE_SHADER)).</p>
 */
public final class ScoutModelBake {
    /** Resource path of the GLB inside our mod jar. */
    public static final ResourceLocation MODEL_RESOURCE =
            ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "models/scout/scout.glb");

    /** Scale factor applied to the GLB while flattening (1.0 = model units are blocks). */
    private static final float GLB_SCALE = 1.0f;

    /** Model id in the Polaris cache; -1 until the bake succeeds. */
    private static int modelId = -1;
    private static boolean failed;

    // ---- live node-animation state (used by ScoutPolarisRenderer) ---------------
    /** Parsed GLB model (nodes/meshes/primitives/animation channels). */
    private static GlbModel glbModel;
    /** Material index -> registered texture ResourceLocation. */
    private static Map<Integer, ResourceLocation> textureMap;
    /** Polaris' clip player: update(t) writes per-node TRS overrides. */
    private static GlbAnimationController animController;

    private ScoutModelBake() {}

    /** The baked model id, or -1 if the bake has not run (yet) or failed. */
    public static int modelId() {
        return modelId;
    }

    public static boolean isBaked() {
        return modelId >= 0;
    }

    /**
     * Loads the GLB (from the jar) and bakes it into Polaris's {@link DomainModelCache}.
     * Safe to call more than once — it no-ops after the first successful bake.
     */
    public static void bakeIfNeeded() {
        if (modelId >= 0 || failed) return;
        try {
            GlbModel model = loadGlb();
            if (model == null) {
                failed = true;
                return;
            }
            GlbModel.FlattenResult flat = model.flatten(GLB_SCALE);
            if (flat.triangles().isEmpty()) {
                ArgMod.LOGGER.error("ARG scout GLB flattened to zero triangles");
                failed = true;
                return;
            }

            Minecraft mc = Minecraft.getInstance();
            // fallback sprite used for material slots without a texture
            TextureAtlasSprite sprite = mc.getTextureAtlas(
                    net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS)
                    .apply(ResourceLocation.fromNamespaceAndPath("minecraft", "block/white_concrete"));

            // --- texture + material tables (same steps Polaris' own loader performs) -------
            List<NativeImage> baseImgs = ObjImportCommand.glbMaterialTextures(model);
            List<NativeImage> normalImgs = ObjImportCommand.glbMaterialNormalImages(model);
            List<NativeImage> specImgs = ObjImportCommand.glbMaterialSpecularImages(model);

            ObjImportCommand.fillBaseColorsForGlbPbr(baseImgs, normalImgs, specImgs, model);
            ObjImportCommand.binarizeGlbMaskAlphas(baseImgs, model);
            Set<Integer> translucent =
                    ObjImportCommand.glbTexturedTranslucentMaterials(model, baseImgs);

            Map<Integer, ResourceLocation> texMap =
                    DomainModelCache.registerPbrTextures(baseImgs, normalImgs, specImgs);

            int id = DomainModelCache.nextModelId();

            DomainModelCache.setMaterialColors(id, ObjImportCommand.glbMaterialColors(model));
            DomainModelCache.setMaterialEmissive(id, ObjImportCommand.glbMaterialEmissive(model));
            DomainModelCache.setMaterialAlpha(id, ObjImportCommand.glbMaterialAlphas(model));
            DomainModelCache.setDoubleSided(id, ObjImportCommand.glbDoubleSidedMaterials(model));
            DomainModelCache.setMaterialMasked(id, ObjImportCommand.glbMaskedMaterials(model));
            DomainModelCache.setMaterialTranslucent(id, translucent);

            // --- geometry: single Domain holding the flattened GLB triangles --------------
            Voxelizer.Domain domain = new Voxelizer.Domain(
                    0, flat.ox(), flat.oy(), flat.oz(),
                    new ObjMesh.Vec3(0f, 1f, 0f),
                    flat.triangles());
            List<Voxelizer.Domain> domains = new ArrayList<>();
            domains.add(domain);

            DomainModelCache.bake(id, domains, sprite, texMap);
            modelId = id;
            // keep the live references for the node-animation renderer
            glbModel = model;
            textureMap = texMap;
            animController = new GlbAnimationController(model);
            animController.pauseAll(); // start at rest pose; clip is triggered on power-on
            ArgMod.LOGGER.info("ARG scout GLB baked into Polaris domain cache, modelId={}", id);
        } catch (Throwable t) {
            failed = true;
            ArgMod.LOGGER.error("ARG scout GLB bake failed", t);
        }
    }

    // ---- live animation API -----------------------------------------------------------

    public static GlbModel glbModel() { return glbModel; }
    public static Map<Integer, ResourceLocation> textureMap() { return textureMap; }
    public static GlbAnimationController anim() { return animController; }
    public static float glbScale() { return GLB_SCALE; }

    /**
     * Plays one of the GLB's animation clips (e.g. the antenna deploy).
     *
     * <p>The controller is driven directly by the renderer each frame
     * ({@code anim.update(t)}), then node TRS overrides are applied while walking the node tree
     * and vertices are pushed to a VertexConsumer — no per-frame re-bake.</p>
     *
     * @param clipName name of the clip inside the GLB
     * @param loop     true = loop, false = play once (stops on the last frame)
     */
    public static void playClip(String clipName, boolean loop) {
        if (animController == null) return;
        float now = currentTimeSeconds();
        animController.play(clipName,
                loop ? GlbAnimationController.PlayMode.LOOP : GlbAnimationController.PlayMode.ONCE,
                now, 1.0F);
    }

    /** Clears the clip's channel outputs so the model returns to its rest pose. */
    public static void resetClip(String clipName) {
        if (animController == null) return;
        animController.reset(clipName);
    }

    /** The animation clock Polaris uses: (gameTime + partial) / 20. */
    public static float currentTimeSeconds() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return 0.0F;
        return mc.level.getGameTime() / 20.0F;
    }

    // ---- antenna play state (seamless forward/reverse playback) ----------------------
    /** +1 = deploying, -1 = retracting, 0 = at rest. */
    private static int antennaDir = 0;
    /** Game-clock anchor of the last play() call (see {@link #currentTimeSeconds()}). */
    private static float antennaClockAnchor;

    /** Current antenna clip position in seconds, clamped to [0, clip duration]. */
    public static float antennaProgress() {
        if (animController == null || antennaDir == 0) return 0.0F;
        float d = animController.duration();
        float now = currentTimeSeconds();
        float p = antennaDir > 0 ? now - antennaClockAnchor : antennaClockAnchor - now;
        return Math.max(0.0F, Math.min(d, p));
    }

    /**
     * Deploys the antenna, resuming from the current pose (mid-retract continues upward).
     * Polaris ONCE mode: clip position = now - startTime, so anchor = now - progress.
     */
    public static void deployAntenna(String clipName) {
        if (animController == null) return;
        float now = currentTimeSeconds();
        float p = antennaProgress();
        antennaDir = 1;
        antennaClockAnchor = now - p;
        animController.play(clipName, GlbAnimationController.PlayMode.ONCE, antennaClockAnchor, 1.0F);
    }

    /**
     * Stows the antenna by playing the same clip in reverse (speed -1.0).
     * Polaris ONCE mode: position = startTime - now, decreasing to the first frame.
     * Resumes from the current pose so it never snaps.
     */
    public static void stowAntenna(String clipName) {
        if (animController == null) return;
        float d = animController.duration();
        if (d <= 0.0F) { // no clips in the GLB: fall back to snapping to rest
            animController.reset(clipName);
            antennaDir = 0;
            return;
        }
        float now = currentTimeSeconds();
        float p = antennaProgress();
        antennaDir = -1;
        // Polaris pins ONCE clips at the last frame once lt >= duration. Starting the reverse
        // exactly at p == d would trip done=true on the first update and freeze the pose, so
        // back the anchor off by 1 ms (visually identical, but lt < d so playback actually runs).
        antennaClockAnchor = now + Math.min(p, d - 1.0e-3F);
        animController.play(clipName, GlbAnimationController.PlayMode.ONCE, antennaClockAnchor, -1.0F);
    }

    /** Reads the GLB bytes straight out of the mod jar and parses them with Polaris. */
    private static GlbModel loadGlb() throws Exception {
        try (InputStream in = ScoutModelBake.class.getClassLoader()
                .getResourceAsStream("assets/arg/models/scout/scout.glb")) {
            if (in == null) {
                ArgMod.LOGGER.error("ARG scout GLB resource missing from jar");
                return null;
            }
            byte[] bytes = in.readAllBytes();
            return GlbParser.parse(bytes, "scout.glb");
        }
    }
}