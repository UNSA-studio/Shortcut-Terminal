package unknownsignal.arg;

import com.arcanc.pulselib.api.plugin.IPulseClientPlugin;
import com.arcanc.pulselib.api.plugin.PulsePlugin;
import com.arcanc.pulselib.api.registration.PModelRegistrar;
import net.minecraft.resources.ResourceLocation;

/**
 * PulseLib client plugin: registers the scout GLB model and all its texture references.
 *
 * <p>PulseLib's glTF loader resolves a model id to {@code assets/<ns>/glmodels/<id>.glb} and
 * reads each material's texture reference from the source image name. Our GLB's 37 images are
 * named e.g. {@code gray_color}, so we bind every such reference to a real PNG under
 * {@code assets/arg/textures/scout/}.</p>
 */
@PulsePlugin(PulsePlugin.Side.CLIENT)
public class ArgPulsePlugin implements IPulseClientPlugin {
    /** Canonical model id of the scout: resolves to assets/arg/glmodels/scout.glb */
    public static final ResourceLocation SCOUT_MODEL =
            ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "scout");

    @Override
    public ResourceLocation getPluginId() {
        return ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "main");
    }

    @Override
    public void registerModels(PModelRegistrar registrar) {
        registrar.model(SCOUT_MODEL)
                .texture("flank_color", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/flank_color"))
            .texture("flank_normal", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/flank_normal"))
            .texture("flank_rough", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/flank_rough"))
            .texture("gray_color", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/gray_color"))
            .texture("gray_normal", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/gray_normal"))
            .texture("gray_rough", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/gray_rough"))
            .texture("hatch_color", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/hatch_color"))
            .texture("hatch_normal", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/hatch_normal"))
            .texture("hatch_rough", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/hatch_rough"))
            .texture("hood_color", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/hood_color"))
            .texture("hood_normal", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/hood_normal"))
            .texture("hood_rough", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/hood_rough"))
            .texture("lamp_color", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/lamp_color"))
            .texture("nose_color", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/nose_color"))
            .texture("nose_normal", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/nose_normal"))
            .texture("nose_rough", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/nose_rough"))
            .texture("orange_color", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/orange_color"))
            .texture("orange_normal", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/orange_normal"))
            .texture("orange_rough", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/orange_rough"))
            .texture("rearframe_color", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/rearframe_color"))
            .texture("rearframe_normal", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/rearframe_normal"))
            .texture("rearframe_rough", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/rearframe_rough"))
            .texture("roof_color", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/roof_color"))
            .texture("roof_normal", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/roof_normal"))
            .texture("roof_rough", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/roof_rough"))
            .texture("rubber_color", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/rubber_color"))
            .texture("rubber_normal", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/rubber_normal"))
            .texture("rubber_rough", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/rubber_rough"))
            .texture("sensor_color", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/sensor_color"))
            .texture("sensor_normal", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/sensor_normal"))
            .texture("sensor_rough", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/sensor_rough"))
            .texture("skid_color", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/skid_color"))
            .texture("skid_normal", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/skid_normal"))
            .texture("skid_rough", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/skid_rough"))
            .texture("tread_color", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/tread_color"))
            .texture("tread_normal", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/tread_normal"))
            .texture("tread_rough", ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "textures/scout/tread_rough"));
    }
}
