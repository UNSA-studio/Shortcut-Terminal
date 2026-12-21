package unknownsignal.arg.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import unknownsignal.arg.ArgMod;

import java.util.Set;

/**
 * REC screen-record mode — real video capture with a clean, curated frame.
 *
 * <p><b>What stays visible</b> (whitelist): chat, player health, food level — the survival
 * essentials. Everything else (hotbar, XP, crosshair, effects, boss bars, scoreboard, titles,
 * tab list) is hidden. A small "player marks" overlay draws name-tag style markers for nearby
 * players (bearing + name) so you can see who is in the shot.</p>
 *
 * <p><b>What it records</b>: real video. Frames are captured from the OpenGL back buffer and fed
 * to FFmpeg over stdin. Encoding prefers AV1 (libaom-av1 / libsvtav1) and falls back to
 * H.264 when the device has no AV1-enabled ffmpeg. Files land in
 * {@code <game dir>/ARG/rec_YYYYMMDD_HHMMSS.mp4} (game dir = where versions/ saves/ live in
 * FCL layouts). The REC overlay shows the actual encoder in use.</p>
 *
 * <p><b>Pause blocking</b>: Escape is swallowed (PauseScreen cancelled) so the take is never
 * interrupted.</p>
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = ArgMod.MODID,
        value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class RecMode {
    private RecMode() {}

    public static final KeyMapping KEY_REC = new KeyMapping(
            "key.arg.rec",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_K,
            "key.categories.arg");

    private static boolean recOn = false;

    /** HUD layers that STAY while recording (chat + survival bars). */
    private static final Set<String> KEEP = Set.of(
            "minecraft:chat",
            "minecraft:player_health",
            "minecraft:food_level");

    private static VideoRecorder recorder;

    public static boolean isOn() {
        return recOn;
    }

    public static String encoderName() {
        return VideoRecorder.encoderLabel();
    }

    public static void toggle() {
        recOn = !recOn;
        if (recOn) {
            recorder = VideoRecorder.start();
            if (recorder == null) recOn = false; // no encoder available
        } else if (recorder != null) {
            recorder.stop();
            recorder = null;
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (KEY_REC.consumeClick()) toggle();
        if (recOn && recorder != null) recorder.tick();
    }

    /** Whitelist-based HUD hiding. */
    @SubscribeEvent
    public static void onHideHud(RenderGuiLayerEvent.Pre event) {
        if (!recOn) return;
        String id = event.getName().toString();
        if (KEEP.contains(id)) return; // chat / health / food stay
        event.setCanceled(true);
    }

    /** Swallows the pause menu so the take is never interrupted. */
    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (!recOn) return;
        if (event.getScreen() instanceof net.minecraft.client.gui.screens.PauseScreen) {
            event.setCanceled(true);
        }
    }

    /** REC overlay: dot + encoder + elapsed time + player marks. */
    @SubscribeEvent
    public static void onRegisterGuiLayers(net.neoforged.neoforge.client.event.RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CHAT,
                ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "rec_overlay"),
                (gg, delta) -> {
                    if (!recOn) return;
                    Minecraft mc = Minecraft.getInstance();
                    int w = gg.guiWidth(), h = gg.guiHeight();
                    boolean blink = mc.level != null && (mc.level.getGameTime() / 10) % 2 == 0;
                    int red = blink ? 0xFFFF2A2A : 0x88AA0000;
                    gg.fill(8, 8, 16, 16, red);
                    gg.drawString(mc.font, "REC " + encoderName()
                            + (recorder != null ? "  " + recorder.elapsedString() : ""),
                            22, 10, 0xFFFFFFFF, true);

                    // ---- player marks: name + bearing for players in view --------------
                    LocalPlayer self = mc.player;
                    if (self != null && mc.level != null) {
                        for (Entity e : mc.level.entitiesForRendering()) {
                            if (!(e instanceof net.minecraft.client.player.RemotePlayer rp)) continue;
                            if (rp.getId() == self.getId() || rp.isInvisible()) continue;
                            double dx = rp.getX() - self.getX();
                            double dz = rp.getZ() - self.getZ();
                            double dist = Math.sqrt(dx * dx + dz * dz);
                            if (dist > 48 || dist < 1) continue;
                            double bearing = Math.toDegrees(Math.atan2(dx, dz)) - self.getYRot();
                            // on-screen marker: project bearing onto a compass strip at top
                            double x = w / 2.0 + Mth.wrapDegrees((float) bearing) / 90.0 * (w / 2.0);
                            if (x < 20 || x > w - 20) continue;
                            gg.drawCenteredString(mc.font, rp.getName().getString()
                                    + String.format(" %.0fm", dist), (int) x, h - 40, 0xFFFFFF00);
                        }
                    }
                });
    }
}