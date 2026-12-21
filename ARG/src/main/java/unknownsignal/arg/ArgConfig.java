package unknownsignal.arg;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
/**
 * ARG config (config/arg-common.toml) — editable in the mods config screen too
 * (NeoForge auto-generates entries for ModConfigSpec values).
 *
 * <pre>
 * [fakeplayers]
 * # Skin for fake players. Three forms:
 * #   ""                  = vanilla default (steve/alex split by UUID)
 * #   "arg:textures/..."  = a ResourceLocation inside any mod/jar
 * #   "https://...png"    = a direct image URL, downloaded once and cached in ARG/skins/
 * skin = ""
 * </pre>
 */
public final class ArgConfig {
    private ArgConfig() {}

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    private static final ModConfigSpec.ConfigValue<String> SKIN =
            BUILDER.comment("Skin for fake players.",
                            "Empty = vanilla default (steve/alex).",
                            "'modid:path' = texture inside a jar.",
                            "'https://...' = direct image URL (cached in ARG/skins/).")
                    .define("skin", "");

    public static final ModConfigSpec SPEC = BUILDER.build();

    /** Resolved skin: null = vanilla default, else a local file or ResourceLocation. */
    private static volatile String skinValue = "";

    public static String skinSetting() {
        return skinValue;
    }

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC);
    }

    @SubscribeEvent
    static void onLoad(ModConfigEvent event) {
        if (event.getConfig().getSpec() == SPEC) {
            skinValue = SKIN.get().trim();
            unknownsignal.arg.ArgMod.LOGGER.info("ARG config: fake player skin = '{}'", skinValue);
        }
    }
}