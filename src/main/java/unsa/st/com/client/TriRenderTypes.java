package unsa.st.com.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Function;

/**
 * RenderType for raw triangle-list geometry (glTF/GLB meshes).
 *
 * <p>Vanilla {@code entitySolid} uses QUADS mode, which mangles a triangle list (MC
 * groups every 4 vertices into a quad). We need {@link VertexFormat.Mode#TRIANGLES}.</p>
 *
 * <p>Extends {@link RenderType} so the protected state shards ({@code NO_TRANSPARENCY},
 * {@code LIGHTMAP}, {@code OVERLAY}, ...) are reachable — same trick Polaris uses.</p>
 */
public final class TriRenderTypes extends RenderType {
    private TriRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                           boolean affectsCrumbling, boolean sortOnUpload,
                           Runnable setupState, Runnable clearState) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
    }

    /** Triangle-list entity solid: lit, cutout-free, double sided (glTF materials here are doubleSided). */
    public static final Function<ResourceLocation, RenderType> ENTITY_TRIANGLES = Util.memoize(
            location -> create("shortcutterminal_entity_triangles", DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.TRIANGLES, 1536, false, false,
                    CompositeState.builder()
                            .setShaderState(new ShaderStateShard(GameRenderer::getRendertypeEntitySolidShader))
                            .setTextureState(new RenderStateShard.TextureStateShard(location, false, false))
                            .setTransparencyState(NO_TRANSPARENCY)
                            .setLightmapState(LIGHTMAP)
                            .setOverlayState(OVERLAY)
                            .setCullState(NO_CULL)
                            .createCompositeState(false)));
}
