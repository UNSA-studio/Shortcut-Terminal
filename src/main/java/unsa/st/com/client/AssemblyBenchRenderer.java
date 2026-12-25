package unsa.st.com.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.joml.Matrix4f;
import unsa.st.com.ShortcutTerminal;
import unsa.st.com.block.AssemblyBenchBlockEntity;

import java.io.InputStream;
import java.util.*;

/**
 * Renders the assembly bench GLB model in the world.
 *
 * <p>Geometry is parsed once from {@code assets/shortcutterminal/models/assembly_bench/assembly_bench.glb}
 * and uploaded into static {@link VertexBuffer}s (one per material / texture), exactly the
 * technique Polaris' DomainModelCache uses for glTF entity models. Each part is drawn with
 * {@link VertexBuffer#drawWithShader(Matrix4f, Matrix4f, ShaderInstance)} so the active pose
 * (facing the player, block position, shading) is applied by Minecraft's own model-view matrix.</p>
 *
 * <p>Scale & centering: GLB coordinates are in arbitrary units (here roughly [-0.63..0.76]
 * on X/Z, -0.018..1.01 on Y). The model is normalized to fit a 1×1×1 block volume sitting on
 * the block floor.</p>
 */
public class AssemblyBenchRenderer implements BlockEntityRenderer<AssemblyBenchBlockEntity> {

    public AssemblyBenchRenderer(BlockEntityRendererProvider.Context ctx) {}

    private static final ResourceLocation GLB =
            ResourceLocation.fromNamespaceAndPath(ShortcutTerminal.MODID,
                    "models/assembly_bench/assembly_bench.glb");

    /** Cached GPU buffers (built on first render, world-independent). */
    private record Part(VertexBuffer vbo, RenderType rt, ResourceLocation tex) {}
    private static List<Part> PARTS;
    private static float modelScale, modelOffX, modelOffY, modelOffZ;
    private static boolean failed;

    @Override
    public void render(AssemblyBenchBlockEntity be, float partialTick, PoseStack poseStack,
                       net.minecraft.client.renderer.MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (failed) return;
        ensureBuilt();
        if (PARTS == null || PARTS.isEmpty()) return;

        poseStack.pushPose();
        // Normalize model into block space: center XZ, bottom at y=0, fit 1 block tall.
        poseStack.translate(modelOffX, modelOffY, modelOffZ);
        poseStack.scale(modelScale, modelScale, modelScale);

        Matrix4f proj = RenderSystem.getProjectionMatrix();
        Matrix4f mv = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(poseStack.last().pose());

        for (Part part : PARTS) {
            ShaderInstance shader = net.minecraft.client.renderer.GameRenderer.getRendertypeEntitySolidShader();
            if (shader == null) continue;
            part.rt.setupRenderState();
            RenderSystem.setupShaderLights(shader);
            part.vbo.bind();
            ShaderInstance active = RenderSystem.getShader();
            part.vbo.drawWithShader(mv, proj, active != null ? active : shader);
            VertexBuffer.unbind();
            part.rt.clearRenderState();
        }
        poseStack.popPose();
    }

    private static void ensureBuilt() {
        if (PARTS != null) return;
        try {
            byte[] glb = loadGlbBytes();
            if (glb == null) { failed = true; return; }
            GlbModel model = GlbModel.parse(glb);
            if (model.parts.isEmpty()) { failed = true; return; }

            // normalize to block: height→0.95, center on XZ, sit bottom at y=0.02
            float sx = model.maxX - model.minX, sy = model.maxY - model.minY, sz = model.maxZ - model.minZ;
            float maxDim = Math.max(sx, Math.max(sy, sz));
            if (maxDim < 1e-4f) { failed = true; return; }
            modelScale = 0.95f / maxDim;
            modelOffX = -(model.minX + sx * 0.5f);
            modelOffY = -model.minY + 0.02f / modelScale;
            modelOffZ = -(model.minZ + sz * 0.5f);

            TextureManager tm = Minecraft.getInstance().getTextureManager();
            Map<Integer, ResourceLocation> texRl = new HashMap<>();
            // texture per material/image
            for (int mi = 0; mi < model.materials.size(); mi++) {
                int img = model.materials.get(mi).imageIndex;
                if (img < 0 || img >= model.images.size()) continue;
                byte[] png = model.images.get(img);
                if (png == null || png.length == 0) continue;
                ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(ShortcutTerminal.MODID,
                        "assembly_bench_dyn_" + img);
                texRl.put(img, rl);
                    try {
                        NativeImage ni = NativeImage.read(new java.io.ByteArrayInputStream(png));
                        tm.register(rl, new DynamicTex(ni));
                    } catch (Exception e) {
                        ShortcutTerminal.LOGGER.warn("assembly bench texture {} failed", img, e);
                    }
            }

            List<Part> built = new ArrayList<>();
            for (GlbModel.MeshPart mp : model.parts) {
                int matIdx = mp.materialIndex;
                ResourceLocation rl = null;
                if (matIdx >= 0 && matIdx < model.materials.size()) {
                    int img = model.materials.get(matIdx).imageIndex;
                    rl = texRl.get(img);
                }
                if (rl == null) continue;
                RenderType rt = TriRenderTypes.ENTITY_TRIANGLES.apply(rl);

                // Build vertex buffer: 8 floats/vertex; indices → triangle list
                int vc = mp.indices.length;
                int bytes = vc * 4 * DefaultVertexFormat.NEW_ENTITY.getVertexSize();
                ByteBufferBuilder bbb = new ByteBufferBuilder(bytes);
                var builder = new com.mojang.blaze3d.vertex.BufferBuilder(bbb, VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.NEW_ENTITY);
                for (int k = 0; k < vc; k++) {
                    int vi = mp.indices[k] * GlbModel.STRIDE;
                    float x = mp.vertices[vi], y = mp.vertices[vi + 1], z = mp.vertices[vi + 2];
                    float nx = mp.vertices[vi + 3], ny = mp.vertices[vi + 4], nz = mp.vertices[vi + 5];
                    float u = mp.vertices[vi + 6], v = mp.vertices[vi + 7];
                    builder.addVertex(x, y, z).setColor(255, 255, 255, 255)
                            .setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(0xF000F0).setNormal(nx, ny, nz);
                }
                MeshData data = builder.buildOrThrow();
                VertexBuffer vbo = new VertexBuffer(VertexBuffer.Usage.STATIC);
                vbo.bind();
                vbo.upload(data);
                VertexBuffer.unbind();
                data.close();
                bbb.close();
                built.add(new Part(vbo, rt, rl));
            }
            PARTS = built;
            ShortcutTerminal.LOGGER.info("assembly bench 3D: {} parts, {} materials, scale {}", built.size(), model.materials.size(), modelScale);
        } catch (Throwable t) {
            failed = true;
            ShortcutTerminal.LOGGER.warn("assembly bench 3D model load failed", t);
        }
    }

    private static byte[] loadGlbBytes() {
        try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(GLB);
            if (res.isEmpty()) return null;
            try (InputStream in = res.get().open()) { return in.readAllBytes(); }
        } catch (Exception e) {
            ShortcutTerminal.LOGGER.warn("assembly bench GLB resource missing", e);
            return null;
        }
    }

    /** Simple dynamic texture holding a NativeImage (uploaded once, with mipmaps). */
    private static final class DynamicTex extends AbstractTexture {
        DynamicTex(NativeImage img) {
            int w = img.getWidth(), h = img.getHeight();
            int levels = (int) (Math.log(Math.max(w, h)) / Math.log(2)) + 1;
            com.mojang.blaze3d.platform.TextureUtil.prepareImage(getId(), levels, w, h);
            img.upload(0, 0, 0, 0, 0, w, h, false, false, false, true);
            com.mojang.blaze3d.systems.RenderSystem.texParameter(3553, 10241, 9987); // LINEAR_MIPMAP_LINEAR
            com.mojang.blaze3d.systems.RenderSystem.texParameter(3553, 10240, 9729);  // LINEAR
            com.mojang.blaze3d.systems.RenderSystem.texParameter(3553, 10242, 10497); // REPEAT
            com.mojang.blaze3d.systems.RenderSystem.texParameter(3553, 10243, 10497);
            org.lwjgl.opengl.GL30.glGenerateMipmap(3553);
        }

        /** Dynamic: not rebuilt on resource-pack reload. */
        @Override
        public void load(net.minecraft.server.packs.resources.ResourceManager rm) { }
    }
}