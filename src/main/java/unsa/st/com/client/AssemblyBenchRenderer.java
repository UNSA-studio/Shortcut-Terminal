package unsa.st.com.client;

import com.levodoubt.objuilder.client.DomainModelCache;
import com.levodoubt.objuilder.client.StaticModelBuffer;
import com.levodoubt.objuilder.command.ObjImportCommand;
import com.levodoubt.objuilder.core.GlbModel;
import com.levodoubt.objuilder.core.GlbParser;
import com.levodoubt.objuilder.core.ObjMesh;
import com.levodoubt.objuilder.core.Voxelizer;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import unsa.st.com.ShortcutTerminal;
import unsa.st.com.block.AssemblyBenchBlockEntity;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * World 3D rendering for the assembly bench, built entirely on Polaris Obj Importer's
 * public API (the same path the ARG scout uses — already proven on this device).
 *
 * <p>Pipeline: Polaris {@code GlbParser.parse} → {@code flatten} → {@code DomainModelCache.bake}
 * → {@code StaticModelBuffer.draw} (GPU-resident VBO, one bind+draw per frame).</p>
 */
public class AssemblyBenchRenderer implements BlockEntityRenderer<AssemblyBenchBlockEntity> {

    private static final ResourceLocation MODEL_RES =
            ResourceLocation.fromNamespaceAndPath(ShortcutTerminal.MODID,
                    "models/assembly_bench/assembly_bench.glb");
    /** Target height in blocks (bench matches roughly one block tall). */
    private static final float TARGET_H = 0.95f;

    private static int modelId = -1;
    private static boolean failed;
    private static float scale, offX, offY, offZ;

    public AssemblyBenchRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(AssemblyBenchBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        bakeIfNeeded();
        if (modelId < 0) return;

        pose.pushPose();
        pose.translate(offX, offY, offZ);
        pose.scale(scale, scale, scale);

        StaticModelBuffer buf = DomainModelCache.getStaticBuffer(modelId, false, packedLight);
        if (buf != null) {
            buf.draw(pose.last());
        }
        pose.popPose();
    }

    private static void bakeIfNeeded() {
        if (modelId >= 0 || failed) return;
        try {
            byte[] bytes = loadGlb();
            if (bytes == null) { failed = true; return; }
            GlbModel model = GlbParser.parse(bytes, "assembly_bench.glb");

            // 归一化：量测原始 bounds，算 scale / 平移量
            // first flatten at 1.0 to know bounds
            GlbModel.FlattenResult probe = model.flatten(1.0f);
            if (probe.triangles().isEmpty()) {
                ShortcutTerminal.LOGGER.error("assembly bench GLB flattened to zero triangles");
                failed = true; return;
            }
            float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
            float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
            for (Voxelizer.Triangle t : probe.triangles()) {
                for (int i = 0; i < 3; i++) {
                    ObjMesh.Vec3 p = t.p(i);
                    minX = Math.min(minX, p.x()); maxX = Math.max(maxX, p.x());
                    minY = Math.min(minY, p.y()); maxY = Math.max(maxY, p.y());
                    minZ = Math.min(minZ, p.z()); maxZ = Math.max(maxZ, p.z());
                }
            }
            float sy = maxY - minY;
            scale = sy > 1e-4f ? TARGET_H / sy : 1.0f;
            // after scale, place bottom at y=0.02 and center XZ
            offX = -((minX + maxX) * 0.5f) * scale;
            offZ = -((minZ + maxZ) * 0.5f) * scale;
            offY = -minY * scale + 0.02f;

            GlbModel.FlattenResult flat = model.flatten(scale);
            List<Voxelizer.Triangle> tris = new ArrayList<>(flat.triangles());

            // 材质 / 贴图（照 ScoutModelBake 同流程）
            Minecraft mc = Minecraft.getInstance();
            TextureAtlasSprite sprite = mc.getTextureAtlas(
                    net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS)
                    .apply(ResourceLocation.fromNamespaceAndPath("minecraft", "block/white_concrete"));

            List<NativeImage> baseImgs = ObjImportCommand.glbMaterialTextures(model);
            List<NativeImage> normImgs = ObjImportCommand.glbMaterialNormalImages(model);
            List<NativeImage> specImgs = ObjImportCommand.glbMaterialSpecularImages(model);
            ObjImportCommand.fillBaseColorsForGlbPbr(baseImgs, normImgs, specImgs, model);
            ObjImportCommand.binarizeGlbMaskAlphas(baseImgs, model);
            Set<Integer> translucent = ObjImportCommand.glbTexturedTranslucentMaterials(model, baseImgs);
            Map<Integer, ResourceLocation> texMap =
                    DomainModelCache.registerPbrTextures(baseImgs, normImgs, specImgs);

            int id = DomainModelCache.nextModelId();
            DomainModelCache.setMaterialColors(id, ObjImportCommand.glbMaterialColors(model));
            DomainModelCache.setMaterialEmissive(id, ObjImportCommand.glbMaterialEmissive(model));
            DomainModelCache.setMaterialAlpha(id, ObjImportCommand.glbMaterialAlphas(model));
            DomainModelCache.setDoubleSided(id, ObjImportCommand.glbDoubleSidedMaterials(model));
            DomainModelCache.setMaterialMasked(id, ObjImportCommand.glbMaskedMaterials(model));
            DomainModelCache.setMaterialTranslucent(id, translucent);

            Voxelizer.Domain dom = new Voxelizer.Domain(0, flat.ox(), flat.oy(), flat.oz(),
                    new ObjMesh.Vec3(0f, 1f, 0f), tris);
            List<Voxelizer.Domain> domains = List.of(dom);
            DomainModelCache.bake(id, domains, sprite, texMap);

            modelId = id;
            ShortcutTerminal.LOGGER.info("assembly bench 3D baked via Polaris: id={} tris={} scale={}",
                    id, tris.size(), scale);
        } catch (Throwable t) {
            failed = true;
            ShortcutTerminal.LOGGER.error("assembly bench 3D bake failed", t);
        }
    }

    private static byte[] loadGlb() {
        try {
            // resource location → assets/<ns>/<path>
            String path = "assets/" + MODEL_RES.getNamespace() + "/" + MODEL_RES.getPath();
            ClassLoader cl = AssemblyBenchRenderer.class.getClassLoader();
            try (InputStream in = cl.getResourceAsStream(path)) {
                if (in == null) {
                    ShortcutTerminal.LOGGER.error("assembly bench GLB missing: {}", path);
                    return null;
                }
                return in.readAllBytes();
            }
        } catch (IOException e) {
            ShortcutTerminal.LOGGER.error("assembly bench GLB read fail", e);
            return null;
        }
    }
}
