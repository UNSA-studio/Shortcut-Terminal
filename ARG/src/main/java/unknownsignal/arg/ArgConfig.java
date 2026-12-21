package unknownsignal.arg;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * ARG config (config/arg-common.toml).
 *
 * <pre>
 * [fakeplayers]
 * # Skin texture applied to fake players. Empty = vanilla default (steve/alex split by UUID).
 * # Any ResourceLocation works, e.g. "arg:textures/entity/scout.png" or another mod's texture.
 * skin = ""
 * </pre>
 */
public final class ArgConfig {
    private ArgConfig() {}

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    private static final ModConfigSpec.ConfigValue<String> SKIN =
            BUILDER.comment("Skin texture for fake players. Empty = vanilla default (steve/alex).",
                            "Example: arg:textures/entity/scout.png")
                    .define("skin", "");

    public static final ModConfigSpec SPEC = BUILDER.build();

    /** Resolved skin ResourceLocation, or null for the vanilla default. */
    private static volatile net.minecraft.resources.ResourceLocation skinLocation;

    public static net.minecraft.resources.ResourceLocation fakePlayerSkin() {
        return skinLocation;
    }

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC);
    }

    @SubscribeEvent
    static void onLoad(ModConfigEvent event) {
        if (event.getConfig().getSpec() == SPEC) {
            String raw = SKIN.get().trim();
            if (raw.isEmpty()) {
                skinLocation = null;
            } else {
                try {
                    skinLocation = net.minecraft.resources.ResourceLocation.parse(raw);
                } catch (Exception e) {
                    unknownsignal.arg.ArgMod.LOGGER.warn("ARG config: bad skin location '{}', using default", raw);
                    skinLocation = null;
                }
            }
        }
    }
}