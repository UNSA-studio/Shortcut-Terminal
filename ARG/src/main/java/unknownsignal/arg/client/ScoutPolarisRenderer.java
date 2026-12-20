package unknownsignal.arg.client;

import com.levodoubt.objuilder.animation.GlbAnimationController;
import com.levodoubt.objuilder.client.CustomRenderTypes;
import com.levodoubt.objuilder.core.GlbModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import unknownsignal.arg.ArgMod;
import unknownsignal.arg.entity.ScoutEntity;

/**
 * Live node-animation renderer for the scout GLB (no per-frame re-bake).
 *
 * <p>Instead of flattening the whole model into a voxel/StaticModelBuffer every frame (Polaris'
 * GlbAnimationManager does that — 36k vertices re-baked per frame, which melts this phone), we
 * walk the GLB node tree <b>at render time</b>, compose each node's world matrix (rest TRS +
 * animation channel overrides from Polaris' {@link GlbAnimationController}), transform the
 * primitive vertices on the CPU and push them straight into a vanilla {@link VertexConsumer}.</p>
 *
 * <p>The matrix / primitive-transform math is ported from Polaris Obj Importer's
 * {@code GlbModel} source; the animation state machine comes from its
 * {@code GlbAnimationController}.</p>
 */
public class ScoutPolarisRenderer extends EntityRenderer<ScoutEntity> {
    private static final ResourceLocation TEXTURE_FALLBACK =
            ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/entity/scout.png");

    public ScoutPolarisRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.4F;
    }

    @Override
    public void render(ScoutEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        ScoutModelBake.bakeIfNeeded();
        GlbModel model = ScoutModelBake.glbModel();
        if (model == null) return;

        GlbAnimationController anim = ScoutModelBake.anim();
        if (anim != null) {
            float t = (entity.level().getGameTime() + partialTick) / 20.0F;
            anim.update(t);
        }

        poseStack.pushPose();
        // GLB +Z is the vehicle's forward. Minecraft yaw 0 = +Z (south) and grows clockwise,
        // so rotate the model by -yaw around Y to face the entity's look direction.
        poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));

        float scale = ScoutModelBake.glbScale();
        for (int root : model.sceneRoots) {
            walk(model, root, null, scale, anim, poseStack, buffer, packedLight);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    /** Recursive node walk: compose world matrix, draw this node's meshes, then children. */
    private static void walk(GlbModel model, int nodeIdx, float[] parent, float scale,
                             GlbAnimationController anim, PoseStack poseStack,
                             MultiBufferSource buffer, int packedLight) {
        if (nodeIdx < 0 || nodeIdx >= model.nodes.size()) return;
        GlbModel.Node node = model.nodes.get(nodeIdx);

        float[] world = composeWorld(node, nodeIdx, parent, scale, anim);

        for (int mi : node.meshes) {
            if (mi < 0 || mi >= model.meshes.size()) continue;
            GlbModel.Mesh mesh = model.meshes.get(mi);
            for (GlbModel.Primitive prim : mesh.primitives) {
                if (prim.mode != 4) continue; // TRIANGLES only
                drawPrimitive(model, prim, world, poseStack, buffer, packedLight);
            }
        }
        for (int c : node.children) {
            walk(model, c, world, scale, anim, poseStack, buffer, packedLight);
        }
    }

    /** Transforms + emits one primitive using the node's world matrix. */
    private static void drawPrimitive(GlbModel model, GlbModel.Primitive prim, float[] world,
                                      PoseStack poseStack, MultiBufferSource buffer,
                                      int packedLight) {
        ResourceLocation tex = texFor(prim.materialIndex);
        // GLB submits three vertices per face; vanilla entity types group them as QUADS.
        RenderType rt = CustomRenderTypes.ENTITY_TRIANGLES_CUTOUT_DOUBLE_SIDED.apply(tex);
        VertexConsumer vc = buffer.getBuffer(rt);

        int count = prim.vertexCount();
        int[] idx = prim.indices;
        int triCount = (idx != null ? idx.length : count) / 3;

        for (int t = 0; t < triCount; t++) {
            for (int k = 0; k < 3; k++) {
                int i = idx != null ? idx[t * 3 + k] : t * 3 + k;
                if (i < 0 || i >= count) continue;
                float x = prim.positions[i * 3], y = prim.positions[i * 3 + 1], z = prim.positions[i * 3 + 2];
                float wx = world[0] * x + world[4] * y + world[8] * z + world[12];
                float wy = world[1] * x + world[5] * y + world[9] * z + world[13];
                float wz = world[2] * x + world[6] * y + world[10] * z + world[14];

                float nx = 0f, ny = 1f, nz = 0f;
                if (prim.normals != null) {
                    float nX = prim.normals[i * 3], nY = prim.normals[i * 3 + 1], nZ = prim.normals[i * 3 + 2];
                    nx = world[0] * nX + world[4] * nY + world[8] * nZ;
                    ny = world[1] * nX + world[5] * nY + world[9] * nZ;
                    nz = world[2] * nX + world[6] * nY + world[10] * nZ;
                    float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                    if (len > 1e-6f) { nx /= len; ny /= len; nz /= len; }
                    else { nx = 0f; ny = 1f; nz = 0f; }
                }
                float u = 0f, v = 0f;
                if (prim.uvs != null) {
                    u = prim.uvs[i * 2];
                    // Direct texture sampling: Polaris static path also has no net V flip.
                    v = prim.uvs[i * 2 + 1];
                }

                vc.addVertex(poseStack.last(), wx, wy, wz)
                        .setColor(255, 255, 255, 255)
                        .setUv(u, v)
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(packedLight)
                        .setNormal(poseStack.last(), nx, ny, nz);
            }
        }
    }

    /** material index -> texture ResourceLocation (registered by ScoutModelBake). */
    private static ResourceLocation texFor(int materialIndex) {
        var map = ScoutModelBake.textureMap();
        if (map != null) {
            ResourceLocation rl = map.get(materialIndex);
            if (rl != null) return rl;
        }
        return TEXTURE_FALLBACK;
    }

    // =============================================================== matrices
    // Ported from Polaris GlbModel.composeWorld / translate / scale / quaternion / mul4.

    private static float[] composeWorld(GlbModel.Node n, int nodeIdx, float[] parent,
                                        float scale, GlbAnimationController anim) {
        float[] animT = anim != null ? anim.translation(nodeIdx) : null;
        float[] animR = anim != null ? anim.rotation(nodeIdx) : null;
        float[] animS = anim != null ? anim.scale(nodeIdx) : null;

        if (n.matrix != null && animT == null && animR == null && animS == null) {
            float[] local = n.matrix.clone();
            local[0] *= scale; local[1] *= scale; local[2] *= scale;
            local[4] *= scale; local[5] *= scale; local[6] *= scale;
            local[8] *= scale; local[9] *= scale; local[10] *= scale;
            local[12] *= scale; local[13] *= scale; local[14] *= scale;
            return parent == null ? local : mul4(parent, local);
        }

        float[] t = animT != null ? animT : n.translation != null ? n.translation : new float[]{0, 0, 0};
        float[] r = animR != null ? animR : n.rotation != null ? n.rotation : new float[]{0, 0, 0, 1};
        float[] s = animS != null ? animS : n.scale != null ? n.scale : new float[]{1, 1, 1};

        float[] local = mul4(mul4(translate4(t, scale), quaternionMatrix(r[0], r[1], r[2], r[3])),
                scale4(s, scale));
        return parent == null ? local : mul4(parent, local);
    }

    private static float[] translate4(float[] t, float scale) {
        return new float[]{1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0,
                t[0] * scale, t[1] * scale, t[2] * scale, 1};
    }

    private static float[] scale4(float[] s, float scale) {
        return new float[]{s[0] * scale, 0, 0, 0, 0, s[1] * scale, 0, 0, 0, 0, s[2] * scale, 0,
                0, 0, 0, 1};
    }

    private static float[] quaternionMatrix(float x, float y, float z, float w) {
        return new float[]{
                1 - 2 * (y * y + z * z), 2 * (x * y + z * w), 2 * (x * z - y * w), 0,
                2 * (x * y - z * w), 1 - 2 * (x * x + z * z), 2 * (y * z + x * w), 0,
                2 * (x * z + y * w), 2 * (y * z - x * w), 1 - 2 * (x * x + y * y), 0,
                0, 0, 0, 1};
    }

    private static float[] mul4(float[] a, float[] b) {
        float[] r = new float[16];
        for (int col = 0; col < 4; col++) {
            for (int row = 0; row < 4; row++) {
                float s = 0;
                for (int k = 0; k < 4; k++) {
                    s += a[k * 4 + row] * b[col * 4 + k];
                }
                r[col * 4 + row] = s;
            }
        }
        return r;
    }

    @Override
    public ResourceLocation getTextureLocation(ScoutEntity entity) {
        return TEXTURE_FALLBACK;
    }
}