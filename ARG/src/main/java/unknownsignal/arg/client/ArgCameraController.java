package unknownsignal.arg.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.fml.common.EventBusSubscriber;
import unknownsignal.arg.ArgMod;
import unknownsignal.arg.entity.ScoutEntity;

/**
 * In-vehicle first-person camera + "control panel" HUD for the ARG scout.
 *
 * <p>While the local player rides a {@link ScoutEntity} the player looks around freely in yaw (the
 * turret head follows the look direction, full 360°), but pitch is limited: the turret has no
 * elevation axis, so looking up/down is done by the lens's inner drum and the barrel's rim starts
 * to block the view at extreme angles. We clamp the camera pitch and draw a "lens barrel" vignette
 * that grows as the look angle approaches the limit.</p>
 */
@EventBusSubscriber(modid = ArgMod.MODID, value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class ArgCameraController {
    public static final ResourceLocation CONTROL_PANEL_LAYER =
            ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "control_panel");

    /**
     * Max look up/down (degrees) inside the turret — derived from the model.
     *
     * <p>Measured on the main lens (GLB node 11, front lens = lens4): the aperture is
     * 0.137 wide x 0.190 tall (model units = blocks) with a 0.062-deep bezel. The geometric
     * limit before the view cone clips the bezel is atan(0.095 / 0.062) = 57 deg vertically;
     * keeping it to ~60% of that avoids heavy vignetting from the barrel rim, which gives
     * 34 deg. The aperture is vertically symmetric (0.095 above and below the lens axis), so the
     * up and down limits are identical.</p>
     */
    private static final float MAX_PITCH = 34.0F;

    private ArgCameraController() {}

    /** True when the local player is driving a scout. */
    public static ScoutEntity currentScout() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !(p.getVehicle() instanceof ScoutEntity scout)) return null;
        return scout;
    }

    /** Clamp the pitch while driving: the turret has no elevation axis, only the lens drum. */
    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (currentScout() == null) return;
        event.setPitch(Mth.clamp(event.getPitch(), -MAX_PITCH, MAX_PITCH));
    }

    /**
     * Stop the mouse from accumulating beyond the lens limit (otherwise the camera would sit
     * clamped at 28° while the player's xRot runs on to ±90°, giving a dead zone on the way back).
     */
    @SubscribeEvent
    public static void onClientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        if (currentScout() == null) return;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        float clamped = Mth.clamp(p.getXRot(), -MAX_PITCH, MAX_PITCH);
        if (clamped != p.getXRot()) {
            p.setXRot(clamped);
            p.xRotO = clamped;
        }
    }

    /** Slight FOV boost when driving, for a "cockpit" feel. */
    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) {
        if (currentScout() == null) return;
        event.setFOV(event.getFOV() + 4.0d);
    }

    /** Register the small "control panel" HUD + lens barrel vignette drawn while driving. */
    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, CONTROL_PANEL_LAYER, (guiGraphics, deltaTracker) -> {
            ScoutEntity scout = currentScout();
            if (scout == null) return;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            int w = guiGraphics.guiWidth();
            int h = guiGraphics.guiHeight();

            // ---- lens barrel vignette: dark bars at top/bottom grow as pitch approaches the limit ----
            float pitch = p == null ? 0.0F : p.getXRot();
            float t = Mth.clamp(Math.abs(pitch) / MAX_PITCH, 0.0F, 1.0F); // 0 = centred, 1 = at limit
            if (t > 0.05F) {
                int bar = (int) (h * 0.28F * t * t); // quadratic: subtle in the middle, heavy near limit
                if (bar > 0) {
                    int a = (int) (255 * Mth.clamp(t * 1.2F, 0.0F, 1.0F)) << 24;
                    int col = a | 0x000000;
                    if (pitch < 0) { // looking up -> barrel rim blocks the TOP of the view
                        guiGraphics.fill(0, 0, w, bar, col);
                    } else {         // looking down -> rim blocks the BOTTOM
                        guiGraphics.fill(0, h - bar, w, h, col);
                    }
                }
            }

            // ---- control panel ----
            guiGraphics.drawCenteredString(mc.font, "SCOUT CONTROL", w / 2, 14, 0x7CE8FF);
            guiGraphics.drawCenteredString(mc.font,
                    "HP " + (int) scout.getHealth() + " / " + (int) scout.getMaxHealth(),
                    w / 2, 26, 0xFFFFFF);
            guiGraphics.drawCenteredString(mc.font,
                    "Shift: exit    W/S: drive    A/D: steer    Look: aim turret",
                    w / 2, h - 40, 0xAAAAAA);
        });
    }
}