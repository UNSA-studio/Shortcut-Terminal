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
        // Android linker-namespace rule (see log: "not accessible for the namespace
        // classloader-namespace"): dlopen from public storage (/storage/emulated/0, where
        // the game dir lives under FCL) is FORBIDDEN. Only app-private paths work —
        // libjvm.so itself is loaded from /data/data/<pkg>/app_runtime/... so that tree
        // is dlopen-able. Derive <pkg>/files/ARG-native from java.home by walking up.
        nativeDir = dlopenSafeDir(gameDir);
        Files.createDirectories(nativeDir);

        String abi = currentAbi();
        String base = "assets/ffmpegkit/" + abi + "/";
        // Verified by parsing DT_NEEDED tables of the shipped .so files (ELF parse):
        //   libavcodec    NEEDS libc++_shared, swresample, avutil
        //   libavformat   NEEDS libc++_shared, avcodec, avutil
        //   libavfilter   NEEDS libc++_shared, swscale, avformat, avcodec, swresample, avutil
        //   libavdevice   NEEDS libc++_shared, avfilter, avformat, avcodec, avutil
        //   libffmpegkit  NEEDS all of the above
        // Android's linker resolves DT_NEEDED at dlopen time, so every dependency must be
        // loaded BEFORE its dependent — this is the exact topological order of that graph.
        List<String> order = List.of(
                "libc++_shared.so", "libavutil.so", "libswresample.so", "libavcodec.so",
                "libswscale.so", "libavformat.so", "libavfilter.so", "libavdevice.so",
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

    /**
     * Picks a directory the Android linker will actually let us dlopen from.
     *
     * <p>Under FCL the JVM runs from {@code /data/data/com.tungsten.fcl/app_runtime/java/…};
     * walking up from {@code java.home} and dropping {@code files} after a
     * {@code /data/data/<pkg>} (or {@code /data/user/0/<pkg>}) prefix yields
     * {@code /data/data/<pkg>/files/ARG-native} — app-private, dlopen-allowed.
     * On desktop or proot environments there is no such prefix, so we fall back to
     * {@code <gameDir>/ARG/native} (public storage is fine there).</p>
     */
    private static Path dlopenSafeDir(Path gameDir) {
        try {
            Path javaHome = Path.of(System.getProperty("java.home", ""));
            for (Path p = javaHome; p != null; p = p.getParent()) {
                String s = p.toString();
                java.util.regex.Matcher m = java.util.regex.Pattern
                        .compile("^(/data/(?:data|user/\\d+)/[^/]+)").matcher(s);
                if (m.find()) {
                    Path pkg = Path.of(m.group(1));
                    Path candidate = pkg.resolve("files").resolve("ARG-native");
                    // writable? (FCL owns its own data dir, so yes)
                    try {
                        Files.createDirectories(candidate);
                        return candidate;
                    } catch (Exception ignored) {
                        // fall through to next match / fallback
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return gameDir.resolve("ARG").resolve("native");
    }
}