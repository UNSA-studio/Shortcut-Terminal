package unknownsignal.arg.client;

import net.minecraft.client.Minecraft;
import unknownsignal.arg.ArgMod;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Extracts the bundled ffmpeg-kit natives from the mod jar into {@code <game dir>/ARG/native/}
 * and loads them with System.load() in the right dependency order.
 *
 * <p>Jar layout (packed by the CI from the ffmpeg-kit full-gpl AAR):
 * {@code assets/ffmpegkit/<abi>/libavcodec.so} etc. plus
 * {@code assets/ffmpegkit/classes/…} for the FFmpegKit Java API (loaded via the same
 * classloader through a bundled jar).</p>
 */
final class NativeLibs {
    private NativeLibs() {}

    private static boolean loaded = false;
    private static Path nativeDir;

    /** True when all required libs were extracted and System.load()ed. */
    static synchronized boolean loaded() {
        return loaded;
    }

    static synchronized void ensureExtracted() throws Exception {
        if (loaded) return;
        Minecraft mc = Minecraft.getInstance();
        Path gameDir = mc.gameDirectory.toPath();
        nativeDir = gameDir.resolve("ARG").resolve("native");
        Files.createDirectories(nativeDir);

        String abi = currentAbi();
        String base = "assets/ffmpegkit/" + abi + "/";
        List<String> order = List.of(
                "libavutil.so", "libavdevice.so", "libc++_shared.so", "libswresample.so",
                "libswscale.so", "libavformat.so", "libavcodec.so", "libavfilter.so",
                "libffmpegkit.so");

        List<Path> toLoad = new ArrayList<>();
        boolean any = false;
        for (String lib : order) {
            try (InputStream in = NativeLibs.class.getResourceAsStream("/" + base + lib)) {
                if (in == null) {
                    continue; // not shipped in this build
                }
                any = true;
                Path dst = nativeDir.resolve(lib);
                if (Files.notExists(dst) || Files.size(dst) == 0) {
                    try (OutputStream out = Files.newOutputStream(dst)) {
                        in.transferTo(out);
                    }
                }
                toLoad.add(dst);
            }
        }
        if (!any) {
            ArgMod.LOGGER.warn("ARG REC: no bundled ffmpeg-kit natives for abi {}", abi);
            return;
        }
        for (Path p : toLoad) {
            System.load(p.toAbsolutePath().toString());
        }
        loaded = true;
        ArgMod.LOGGER.info("ARG REC: ffmpeg-kit natives loaded from {}", nativeDir);
    }

    private static String currentAbi() {
        String arch = System.getProperty("os.arch", "").toLowerCase();
        if (arch.contains("x86")) return "x86_64";
        return "arm64-v8a"; // phones are aarch64; default to arm64
    }
}