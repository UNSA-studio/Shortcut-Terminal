package unknownsignal.arg.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import unknownsignal.arg.ArgConfig;
import unknownsignal.arg.ArgMod;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side skin management for fake players.
 *
 * <p>Three modes (from {@code skin} in config/arg-common.toml, editable in the mods config
 * screen):</p>
 * <ul>
 *   <li>"" — vanilla default (steve/alex by UUID parity)</li>
 *   <li>{@code modid:path} — a texture shipped in a jar</li>
 *   <li>{@code https://...} — a direct image URL; downloaded once to {@code ARG/skins/} and
 *   registered as a dynamic texture, shared by all fakes</li>
 * </ul>
 *
 * <p>The texture is applied to RemotePlayer rendering via a player render layer
 * ({@link FakeSkinLayer}) registered in ArgClientEvents.</p>
 */
public final class FakeSkins {
    private FakeSkins() {}

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private static final Map<String, ResourceLocation> CACHE = new ConcurrentHashMap<>();

    /**
     * Returns the skin texture for fake players (client side), or null for vanilla default.
     * URL-based skins are downloaded once and cached both on disk and in memory.
     */
    public static ResourceLocation skinTexture() {
        String setting = ArgConfig.skinSetting();
        if (setting == null || setting.isEmpty()) return null;
        return CACHE.computeIfAbsent(setting, FakeSkins::resolve);
    }

    private static ResourceLocation resolve(String setting) {
        try {
            if (setting.startsWith("http://") || setting.startsWith("https://")) {
                return downloadUrl(setting);
            }
            // modid:path form — parsed as-is; a missing texture shows the checkerboard
            return ResourceLocation.parse(setting);
        } catch (Exception e) {
            ArgMod.LOGGER.warn("ARG skins: failed to resolve skin '{}' — using default", setting, e);
            return null;
        }
    }

    private static ResourceLocation downloadUrl(String url) throws IOException {
        Minecraft mc = Minecraft.getInstance();
        Path dir = mc.gameDirectory.toPath().resolve("ARG").resolve("skins");
        Files.createDirectories(dir);
        // stable cache name: hash of the URL
        String name = Integer.toHexString(url.hashCode()) + ".png";
        Path file = dir.resolve(name);
        if (!Files.exists(file)) {
            ArgMod.LOGGER.info("ARG skins: downloading {}", url);
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).GET().build();
            HttpResponse<Path> resp;
            try {
                resp = HTTP.send(req, HttpResponse.BodyHandlers.ofFile(file));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted while downloading skin", e);
            }
            if (resp.statusCode() / 100 != 2) {
                Files.deleteIfExists(file);
                throw new IOException("HTTP " + resp.statusCode());
            }
        }
        // load as dynamic texture
        try (InputStream in = Files.newInputStream(file)) {
            NativeImage img = NativeImage.read(in);
            DynamicTexture tex = new DynamicTexture(img);
            ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(ArgMod.MODID,
                    "skins/dynamic_" + name.replace(".png", ""));
            Minecraft.getInstance().getTextureManager().register(rl, tex);
            return rl;
        }
    }
}