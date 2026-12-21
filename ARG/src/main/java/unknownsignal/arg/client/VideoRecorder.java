package unknownsignal.arg.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import unknownsignal.arg.ArgMod;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;

/**
 * Real screen recording: GL back-buffer readback -> FFmpeg subprocess (stdin rawvideo pipe).
 *
 * <p>Encoder selection: prefers AV1 (libsvtav1, libaom-av1, av1_nvenc); falls back to
 * libx264 when the device's ffmpeg has no AV1 support. The actual encoder used is reported
 * via {@link #encoderLabel()}. Files land in {@code <game dir>/ARG/rec_<timestamp>.mp4} —
 * in FCL layouts the game dir contains versions/ and saves/.</p>
 *
 * <p>Frame pacing: the game runs at the device refresh rate, but we feed ffmpeg at ~30 fps
 * (one frame every other tick boundary) to keep the encode load sane on a phone.</p>
 */
final class VideoRecorder {
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final int TARGET_FPS = 30;
    /** Feed a frame every N ms (1000 / 30). */
    private static final long FRAME_INTERVAL_MS = 1000 / TARGET_FPS;

    private Process proc;
    private OutputStream ffmpegIn;
    private Thread drainThread;
    private Path outFile;
    private long startMs;
    private long lastFeedMs;
    private long frames;
    private boolean av1 = false;
    private int w, h;
    private ByteBuffer pixelBuf;

    private static String encoderLabelText = "no-encoder";

    /** Label shown in the REC overlay. */
    static String encoderLabel() {
        return encoderLabelText;
    }

    /** Starts a recording. Returns null when no usable ffmpeg was found. */
    static VideoRecorder start() {
        VideoRecorder r = new VideoRecorder();
        if (!r.launch()) return null;
        return r;
    }

    private boolean launch() {
        Minecraft mc = Minecraft.getInstance();
        Path gameDir = mc.gameDirectory.toPath();
        Path outDir = gameDir.resolve("ARG");
        try {
            Files.createDirectories(outDir);
        } catch (IOException e) {
            ArgMod.LOGGER.error("ARG REC: cannot create {}", outDir, e);
            return false;
        }
        outFile = outDir.resolve("rec_" + LocalDateTime.now().format(TS) + ".mp4");

        String ffmpeg = findFfmpeg();
        if (ffmpeg == null) {
            ArgMod.LOGGER.error("ARG REC: no ffmpeg executable found on PATH or game dir");
            return false;
        }

        w = mc.getWindow().getWidth() & ~1;
        h = mc.getWindow().getHeight() & ~1;
        pixelBuf = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder());

        av1 = supportsAv1(ffmpeg);
        String encoder = av1 ? "libsvtav1" : "libx264";
        encoderLabelText = av1 ? "AV1" : "H.264";

        var args = new java.util.ArrayList<String>();
        args.add(ffmpeg);
        args.add("-y");
        args.add("-f"); args.add("rawvideo");
        args.add("-pix_fmt"); args.add("bgra");
        args.add("-s"); args.add(w + "x" + h);
        args.add("-r"); args.add(String.valueOf(TARGET_FPS));
        args.add("-i"); args.add("pipe:0");
        args.add("-c:v"); args.add(encoder);
        if (av1) {
            args.add("-preset"); args.add("7");
            args.add("-crf"); args.add("34");
        } else {
            args.add("-preset"); args.add("veryfast");
            args.add("-crf"); args.add("23");
        }
        args.add("-pix_fmt"); args.add("yuv420p");
        args.add("-movflags"); args.add("+faststart");
        args.add(outFile.toString());

        var pb = new ProcessBuilder(args);
        pb.redirectErrorStream(true);
        try {
            proc = pb.start();
        } catch (IOException e) {
            ArgMod.LOGGER.error("ARG REC: ffmpeg failed to start", e);
            return false;
        }
        ffmpegIn = proc.getOutputStream();
        final Process p = proc;
        drainThread = new Thread(() -> {
            byte[] buf = new byte[4096];
            try (var in = p.getInputStream()) {
                while (in.read(buf) != -1) { /* drain */ }
            } catch (IOException ignored) {
            }
        }, "arg-rec-drain");
        drainThread.setDaemon(true);
        drainThread.start();
        startMs = System.currentTimeMillis();
        lastFeedMs = 0;
        frames = 0;
        ArgMod.LOGGER.info("ARG REC: recording {} ({} {}x{})", outFile, encoderLabelText, w, h);
        return true;
    }

    /** Feeds the latest back-buffer frame at ~30 fps. Called from ClientTickEvent (render thread). */
    void tick() {
        if (proc == null || ffmpegIn == null) return;
        long now = System.currentTimeMillis();
        if (now - lastFeedMs < FRAME_INTERVAL_MS) return;
        lastFeedMs = now;

        RenderTarget fbo = Minecraft.getInstance().getMainRenderTarget();
        if (fbo == null) return;
        fbo.bindRead();
        pixelBuf.clear();
        GL11.glReadPixels(0, 0, w, h, org.lwjgl.opengl.GL12.GL_BGRA, GL11.GL_UNSIGNED_BYTE, pixelBuf);
        // GL origin is bottom-left; ffmpeg wants top-down. Flip rows in place.
        flipRows(pixelBuf, w, h);
        try {
            byte[] out;
            if (pixelBuf.hasArray()) {
                out = pixelBuf.array();
            } else {
                out = new byte[pixelBuf.remaining()];
                pixelBuf.get(out);
                pixelBuf.position(0);
            }
            ffmpegIn.write(out);
            frames++;
        } catch (IOException e) {
            ArgMod.LOGGER.warn("ARG REC: pipe write failed (encoder died?)", e);
        }
    }

    /** In-place vertical flip of a BGRA raster (GL bottom-up -> ffmpeg top-down). */
    private static void flipRows(ByteBuffer buf, int w, int h) {
        int rowLen = w * 4;
        byte[] tmp = new byte[rowLen];
        for (int yTop = 0, yBot = h - 1; yTop < yBot; yTop++, yBot--) {
            int a = yTop * rowLen, b = yBot * rowLen;
            buf.position(a);
            buf.get(tmp);
            buf.position(b);
            byte[] rowB = new byte[rowLen];
            buf.get(rowB);
            buf.position(a);
            buf.put(rowB);
            buf.position(b);
            buf.put(tmp);
        }
        buf.position(0);
    }

    /** Stops the recording and finalizes the mp4. */
    void stop() {
        try {
            if (ffmpegIn != null) {
                ffmpegIn.flush();
                ffmpegIn.close();
            }
        } catch (IOException ignored) {
        }
        if (proc != null) {
            try {
                proc.waitFor(10, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            proc.destroyForcibly();
        }
        ArgMod.LOGGER.info("ARG REC: saved {} ({} frames, {}s, {})", outFile, frames,
                (System.currentTimeMillis() - startMs) / 1000, encoderLabelText);
    }

    /** Human elapsed "mm:ss". */
    String elapsedString() {
        long s = (System.currentTimeMillis() - startMs) / 1000;
        return String.format("%02d:%02d", s / 60, s % 60);
    }

    /** Locates an ffmpeg binary: game dir "ARG/ffmpeg", then PATH. */
    private static String findFfmpeg() {
        Minecraft mc = Minecraft.getInstance();
        Path local = mc.gameDirectory.toPath().resolve("ARG").resolve("ffmpeg");
        if (Files.isExecutable(local)) return local.toString();
        // PATH probe
        for (String dir : System.getenv("PATH").split(":")) {
            Path p = Path.of(dir, "ffmpeg");
            if (Files.isExecutable(p)) return p.toString();
        }
        return null;
    }

    /** True when the ffmpeg build advertises an AV1 encoder. */
    private static boolean supportsAv1(String ffmpeg) {
        try {
            Process p = new ProcessBuilder(ffmpeg, "-hide_banner", "-encoders")
                    .redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes());
            p.waitFor(5, TimeUnit.SECONDS);
            return out.contains("libsvtav1") || out.contains("libaom-av1") || out.contains("av1_nvenc");
        } catch (Exception e) {
            return false;
        }
    }
}