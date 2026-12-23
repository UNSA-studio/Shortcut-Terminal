package unknownsignal.arg.client;

import net.minecraft.client.Minecraft;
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
 * Real screen recording with FFmpegKit natives bundled INSIDE the mod jar.
 *
 * <p>Pipeline: GL back-buffer readback -> raw BGRA frames dumped to a temp file at ~30 fps ->
 * one in-process FFmpegKit encode pass at stop() (rawvideo -> libaom-av1) -> mp4.</p>
 *
 * <p>No external ffmpeg required: the full-gpl ffmpeg-kit AAR (arm64-v8a + x86_64) ships in
 * {@code assets/ffmpegkit/} and is extracted + loaded by {@link NativeLibs} on first use.
 * FFmpegKit runs commands in-process via its JNI bridge — no exec(), works under FCL.</p>
 */
final class VideoRecorder {
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final int TARGET_FPS = 30;
    /** Feed a frame every N ms (1000 / 30). */
    private static final long FRAME_INTERVAL_MS = 1000 / TARGET_FPS;

    static {
        // NOTE: deliberately NOT loading natives here. A throw inside <clinit> poisons the
        // class forever (NoClassDefFoundError on every later touch). Loading is retried
        // lazily in start() instead.
    }

    private Path outFile;
    private Path rawFile;
    private OutputStream rawOut;
    private long startMs;
    private long lastFeedMs;
    private long frames;
    private int w, h;
    private ByteBuffer pixelBuf;
    private String statusText = "AV1";

    private static String encoderLabelText = "AV1";

    /** Label shown in the REC overlay. */
    static String encoderLabel() {
        return encoderLabelText;
    }

    /** Starts a recording. Returns null when the native libs are unavailable. */
    static VideoRecorder start() {
        if (!NativeLibs.loaded()) {
            // lazy retry: extraction may now succeed (e.g. after a fix / storage change)
            try {
                NativeLibs.ensureExtracted();
            } catch (Throwable t) {
                ArgMod.LOGGER.error("ARG REC: native extraction failed", t);
            }
        }
        if (!NativeLibs.loaded()) {
            ArgMod.LOGGER.error("ARG REC: ffmpeg-kit natives unavailable on this device");
            return null;
        }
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
        String ts = LocalDateTime.now().format(TS);
        outFile = outDir.resolve("rec_" + ts + ".mp4");
        rawFile = outDir.resolve("rec_" + ts + ".raw");

        w = mc.getWindow().getWidth() & ~1;
        h = mc.getWindow().getHeight() & ~1;
        pixelBuf = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder());

        try {
            rawOut = Files.newOutputStream(rawFile);
        } catch (IOException e) {
            ArgMod.LOGGER.error("ARG REC: cannot open raw frame sink", e);
            return false;
        }
        startMs = System.currentTimeMillis();
        lastFeedMs = 0;
        frames = 0;
        ArgMod.LOGGER.info("ARG REC: capturing {} ({} {}x{})", rawFile, encoderLabelText, w, h);
        return true;
    }

    /** Feeds the latest back-buffer frame at ~30 fps. Called from ClientTickEvent (render thread). */
    void tick() {
        if (rawOut == null) return;
        long now = System.currentTimeMillis();
        if (now - lastFeedMs < FRAME_INTERVAL_MS) return;
        lastFeedMs = now;

        var fbo = Minecraft.getInstance().getMainRenderTarget();
        if (fbo == null) return;
        fbo.bindRead();
        pixelBuf.clear();
        org.lwjgl.opengl.GL11.glReadPixels(0, 0, w, h,
                org.lwjgl.opengl.GL12.GL_BGRA, org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE, pixelBuf);
        flipRows(pixelBuf, w, h);
        try {
            byte[] out = new byte[pixelBuf.remaining()];
            pixelBuf.get(out);
            pixelBuf.position(0);
            rawOut.write(out);
            frames++;
        } catch (IOException e) {
            ArgMod.LOGGER.warn("ARG REC: frame write failed", e);
        }
    }

    /** In-place vertical flip (GL bottom-up -> ffmpeg top-down). */
    private static void flipRows(ByteBuffer buf, int w, int h) {
        int rowLen = w * 4;
        byte[] a = new byte[rowLen];
        byte[] b = new byte[rowLen];
        for (int yTop = 0, yBot = h - 1; yTop < yBot; yTop++, yBot--) {
            int offTop = yTop * rowLen, offBot = yBot * rowLen;
            buf.position(offTop).get(a);
            buf.position(offBot).get(b);
            buf.position(offBot).put(a);
            buf.position(offTop).put(b);
        }
        buf.position(0);
    }

    /** Stops capture and runs the in-process FFmpegKit encode (blocking). */
    void stop() {
        try {
            rawOut.flush();
            rawOut.close();
        } catch (IOException ignored) {
        }
        if (frames == 0) {
            ArgMod.LOGGER.warn("ARG REC: no frames captured, nothing to encode");
            return;
        }
        double fps = frames / Math.max(1.0, (System.currentTimeMillis() - startMs) / 1000.0);
        String rateArg = String.format("%.3f", Math.min(fps, 60.0));
        int crf = unknownsignal.arg.ArgConfig.recCrf();

        // codec selection honours the config screen (AUTO / AV1 / H264)
        var choice = unknownsignal.arg.ArgConfig.recCodec();
        boolean wantAv1 = choice == unknownsignal.arg.ArgConfig.VideoCodec.AV1
                || (choice == unknownsignal.arg.ArgConfig.VideoCodec.AUTO);
        int crfAv1 = crf > 0 ? crf : 34;
        int crfH264 = crf > 0 ? crf : 23;

        String[] args = {
                "-y",
                "-f", "rawvideo",
                "-pix_fmt", "bgra",
                "-s", w + "x" + h,
                "-r", rateArg,
                "-i", rawFile.toString(),
                "-c:v", wantAv1 ? "libaom-av1" : "libx264",
                wantAv1 ? "-cpu-used" : "-preset", wantAv1 ? "8" : "veryfast",
                "-crf", String.valueOf(wantAv1 ? crfAv1 : crfH264),
                "-pix_fmt", "yuv420p",
                "-movflags", "+faststart",
                outFile.toString()
        };
        ArgMod.LOGGER.info("ARG REC: encoding {} frames -> {} ({})", frames, outFile,
                wantAv1 ? "libaom-av1" : "libx264");
        var session = com.arthenica.ffmpegkit.FFmpegKit.executeWithArguments(args);
        boolean ok = session.getReturnCode().isValueSuccess();
        encoderLabelText = wantAv1 ? "AV1" : "H.264";
        if (!ok && wantAv1) {
            // AV1 encode failed (too slow for the device?) — retry once with x264
            ArgMod.LOGGER.warn("ARG REC: AV1 encode failed (rc={}), retrying with libx264",
                    session.getReturnCode());
            String[] h264 = {
                    "-y",
                    "-f", "rawvideo",
                    "-pix_fmt", "bgra",
                    "-s", w + "x" + h,
                    "-r", rateArg,
                    "-i", rawFile.toString(),
                    "-c:v", "libx264",
                    "-preset", "veryfast",
                    "-crf", String.valueOf(crfH264),
                    "-pix_fmt", "yuv420p",
                    "-movflags", "+faststart",
                    outFile.toString()
            };
            var s2 = com.arthenica.ffmpegkit.FFmpegKit.executeWithArguments(h264);
            ok = s2.getReturnCode().isValueSuccess();
            encoderLabelText = ok ? "H.264" : "FAILED";
        }
        try {
            Files.deleteIfExists(rawFile);
        } catch (IOException ignored) {
        }
        ArgMod.LOGGER.info("ARG REC: saved {} ({} frames, {}s) ok={}", outFile, frames,
                (System.currentTimeMillis() - startMs) / 1000, ok);
    }

    /** Human elapsed "mm:ss". */
    String elapsedString() {
        long s = (System.currentTimeMillis() - startMs) / 1000;
        return String.format("%02d:%02d", s / 60, s % 60);
    }
}