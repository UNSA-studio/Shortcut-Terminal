package unknownsignal.arg.client;

import com.arcanc.pulselib.content.renderer.PEntityRenderer;
import com.arcanc.pulselib.content.renderer.modelData.PModelData;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import unknownsignal.arg.ArgPulsePlugin;
import unknownsignal.arg.entity.ScoutEntity;

/**
 * Renders the scout GLB through PulseLib ({@code pulselib}, model id {@code arg:scout}).
 *
 * <p>PulseLib draws with vanilla vertex buffers + its own vsh/fsh (no compute shaders), so it
 * works on the low-end mobile GPU where GemRender (which required OpenGL compute) failed.</p>
 */
public class ScoutPulseRenderer extends PEntityRenderer<ScoutEntity> {
    public ScoutPulseRenderer(EntityRendererProvider.Context context) {
        super(context,
                PModelData.direct(ArgPulsePlugin.SCOUT_MODEL),
                net.minecraft.client.renderer.RenderType::entityCutoutNoCull);
    }

    @Override
    public ResourceLocation getTextureLocation(ScoutEntity entity) {
        return ResourceLocation.fromNamespaceAndPath("arg", "textures/scout/gray_color.png");
    }
}