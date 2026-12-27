package unsa.st.com.system;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.loading.FMLPaths;
import unsa.st.com.ShortcutTerminal;

/** Built-in ST language preference; never calls the package manager or the network. */
public final class STLanguage {
    private static final String EN = "en_us", CN = "zh_cn";
    private static final Map<UUID, String> LANGUAGES = new ConcurrentHashMap<>();
    private static final Map<String, Map<String, String>> LABELS = new ConcurrentHashMap<>();
    private STLanguage() {}

    public static boolean isLanguageCommand(String[] args) {
        return args.length > 0 && args[0].equalsIgnoreCase("language");
    }

    public static String execute(UUID player, String[] args) {
        if (args.length != 3 || !args[1].equalsIgnoreCase("install")) {
            return "Usage: pkg Language install UTF-8&CN | UTF-8&EN";
        }
        String locale = switch (args[2].toUpperCase(Locale.ROOT)) {
            case "UTF-8&CN" -> CN;
            case "UTF-8&EN" -> EN;
            default -> null;
        };
        if (locale == null) return "Unknown built-in language. Use UTF-8&CN or UTF-8&EN.";
        if (player == null) return "A player session is required.";
        Path path = preference(player);
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, locale, StandardCharsets.UTF_8);
        } catch (IOException e) {
            ShortcutTerminal.LOGGER.warn("Could not save Shortcut Terminal language preference", e);
            return "Could not save the ST language preference.";
        }
        LANGUAGES.put(player, locale);
        return locale.equals(CN) ? "已启用内置简体中文（无需下载）。" : "Built-in English enabled (no download).";
    }

    private static Path preference(UUID player) {
        return FMLPaths.CONFIGDIR.get().resolve("shortcutterminal-languages").resolve(player + ".txt");
    }
    private static String locale(UUID player) {
        return player == null ? EN : LANGUAGES.computeIfAbsent(player, id -> {
            try {
                return Files.readString(preference(id), StandardCharsets.UTF_8).strip().equals(CN) ? CN : EN;
            } catch (IOException e) { return EN; }
        });
    }
    private static Map<String, String> labels(String locale) {
        return LABELS.computeIfAbsent(locale, id -> {
            var result = new HashMap<String, String>();
            try (var stream = STLanguage.class.getResourceAsStream("/assets/shortcutterminal/lang/" + id + ".json")) {
                if (stream == null) return Map.of();
                try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                    JsonParser.parseReader(reader).getAsJsonObject().entrySet().forEach(e -> result.put(e.getKey(), e.getValue().getAsString()));
                }
            } catch (IOException | RuntimeException e) {
                ShortcutTerminal.LOGGER.warn("Could not read bundled ST language {}", id, e);
                return Map.of();
            }
            return Map.copyOf(result);
        });
    }
    public static Component label(UUID player, String key) {
        var local = labels(locale(player));
        return Component.literal(local.getOrDefault(key, labels(EN).getOrDefault(key, key)));
    }
}
