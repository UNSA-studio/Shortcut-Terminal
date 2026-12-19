package unknownsignal.arg.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.fml.common.EventBusSubscriber;
import unknownsignal.arg.ArgMod;
import unknownsignal.arg.entity.ScoutEntity;

/**
 * In-vehicle first-person camera + HUD for the ARG scout.
 *
 * <p>While the local player rides a {@link ScoutEntity}: yaw is free (the turret head follows the
 * look, 360°), pitch is clamped to the lens aperture limit, and a curved "lens barrel" vignette
 * eats into the view as the look angle approaches that limit — drawn as a soft arc, not a flat
 * bar, so it reads like the rim of a real lens barrel wrapping around the image.</p>
 *
 * <p>Also: hides the vanilla HUD (hearts/hotbar) while driving, and draws the sonar panel plus
 * a vehicle-heading indicator in the bottom-right corner.</p>
 */
@EventBusSubscriber(modid = ArgMod.MODID, value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class ArgCameraController {
    public static final ResourceLocation CONTROL_PANEL_LAYER =
            ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "control_panel");

    /**
     * Max look up/down (degrees) inside the turret — derived from the model.
     *
     * <p>Measured on the main lens (GLB node 11, front lens = lens4): aperture 0.137 wide x
     * 0.190 tall (model units = blocks), bezel depth 0.062. Geometric limit atan(0.095/0.062)
     * = 57°; using ~60% of it (34°) keeps vignetting from the barrel rim tolerable. The
     * aperture is vertically symmetric, so up and down limits are identical.</p>
     */
    private static final float MAX_PITCH = 34.0F;

    /** Sonar range (blocks) drawn in the bottom-right panel. */
    private static final float SONAR_RANGE = 24.0F;
    /** Half-angle of the sonar sweep wedge (degrees). */
    private static final float SONAR_FOV = 60.0F;

    private ArgCameraController() {}

    /** True when the local player is driving a scout. */
    public static ScoutEntity currentScout() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !(p.getVehicle() instanceof ScoutEntity scout)) return null;
        return scout;
    }

    // ---------------------------------------------------------------- camera

    /** Clamp the pitch while driving: the turret has no elevation axis, only the lens drum. */
    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (currentScout() == null) return;
        event.setPitch(Mth.clamp(event.getPitch(), -MAX_PITCH, MAX_PITCH));
    }

    /**
     * Stop the mouse from accumulating beyond the lens limit (otherwise the camera sits clamped at
     * 34° while the player's xRot runs on to ±90°, giving a dead zone on the way back).
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        if (currentScout() == null) return;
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

    // ------------------------------------------------------------ HUD layers

    /**
     * Hide the vanilla HUD while driving: hearts/hotbar/food etc. are "immersion breakers" here.
     * The player's entire HUD is replaced by our SCOUT CONTROL layer.
     */
    @SubscribeEvent
    public static void onHideVanillaHud(RenderGuiLayerEvent.Pre event) {
        if (currentScout() == null) return;
        ResourceLocation n = event.getName();
        if (n.equals(VanillaGuiLayers.HOTBAR)
                || n.equals(VanillaGuiLayers.PLAYER_HEALTH)
                || n.equals(VanillaGuiLayers.ARMOR_LEVEL)
                || n.equals(VanillaGuiLayers.FOOD_LEVEL)
                || n.equals(VanillaGuiLayers.EXPERIENCE_BAR)
                || n.equals(VanillaGuiLayers.EXPERIENCE_LEVEL)
                || n.equals(VanillaGuiLayers.VEHICLE_HEALTH)
                || n.equals(VanillaGuiLayers.SELECTED_ITEM_NAME)
                || n.equals(VanillaGuiLayers.AIR_LEVEL)
                || n.equals(VanillaGuiLayers.CROSSHAIR)) {
            event.setCanceled(true);
        }
    }

    /** Register the SCOUT CONTROL layer (lens vignette + sonar + heading + status). */
    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, CONTROL_PANEL_LAYER, (gg, deltaTracker) -> {
            ScoutEntity scout = currentScout();
            if (scout == null) return;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            int w = gg.guiWidth();
            int h = gg.guiHeight();

            // ---- 1) curved lens-barrel vignette ----------------------------------------
            float pitch = p == null ? 0.0F : p.getXRot();
            float t = Mth.clamp(Math.abs(pitch) / MAX_PITCH, 0.0F, 1.0F);
            if (t > 0.03F) {
                drawBarrelVignette(gg, w, h, pitch, t);
            }

            // ---- 2) SCOUT CONTROL header ----------------------------------------------
            gg.drawCenteredString(mc.font, "SCOUT CONTROL", w / 2, 10, 0x7CE8FF);
            gg.drawCenteredString(mc.font,
                    "HP " + (int) scout.getHealth() + " / " + (int) scout.getMaxHealth(),
                    w / 2, 22, 0xFFFFFF);

            // ---- 3) sonar dial (bottom-right) ------------------------------------------
            int r = Math.min(64, h / 5);
            int cx = w - r - 24;
            int cy = h - r - 52;
            drawSonar(gg, mc, cx, cy, r, p, scout);

            // ---- 4) vehicle heading indicator (below the sonar) -----------------------
            drawHeadingIndicator(gg, mc, cx, cy + r + 16, p, scout);

            // ---- 5) key hints ---------------------------------------------------------
            gg.drawCenteredString(mc.font,
                    "Shift: exit   W/S: drive   A/D: steer   Look: aim turret",
                    w / 2, h - 20, 0xAAAAAA);
        });
    }

    /**
     * Curved lens barrel vignette.
     *
     * <p>A flat bar looks fake; a real lens barrel presents a circular rim, so the mask is an
     * arc: it is deepest at the screen centre (x = w/2) and tapers off toward the sides.
     * Drawn as a stack of horizontal strips (cheap, no shaders).</p>
     */
    private static void drawBarrelVignette(net.minecraft.client.gui.GuiGraphics gg,
                                           int w, int h, float pitch, float t) {
        boolean up = pitch < 0;                     // looking up -> rim closes in from the top
        float depthMax = h * 0.34F * t * t;          // deepest point of the arc
        if (depthMax < 1) return;
        int alpha = (int) (230 * Mth.clamp(t * 1.25F, 0.0F, 1.0F)) << 24;
        int col = alpha | 0x000000;

        int strips = 24;
        for (int i = 0; i < strips; i++) {
            float f = (float) i / (strips - 1);        // 0 = screen edge, 1 = centre
            float y = depthMax * f;                    // depth of this strip
            float bandH = depthMax / strips;
            // arc: mask depth shrinks toward the left/right edges — circle-ish profile
            double half = Math.sqrt(Math.max(0.0, 1.0 - (double) f * f)); // 1 at centre
            int inset = (int) (w * 0.5 * (1.0 - half)); // how much to pull in from the sides
            int x1 = Math.min(w, inset);
            int x2 = Math.max(0, w - inset);
            if (x2 <= x1) continue;
            if (up) {
                int yy = (int) (depthMax - y - bandH);
                gg.fill(x1, Math.max(0, yy), x2, Math.max(0, yy + (int) bandH + 1), col);
            } else {
                int yy = (int) (h - depthMax + y);
                gg.fill(x1, Math.min(h, yy), x2, Math.min(h, yy + (int) bandH + 1), col);
            }
        }
    }

    /** Simple sonar: a circular dial with concentric rings, a boresight wedge and blips. */
    private static void drawSonar(net.minecraft.client.gui.GuiGraphics gg,
                                  Minecraft mc, int cx, int cy, int r,
                                  LocalPlayer p, ScoutEntity scout) {
        int ringCol = 0x401E88E5;   // faint blue rings
        int lineCol = 0x8021C4E8;
        int bgCol = 0x66101820;

        // background disc (approximate with horizontal strips)
        gg.fill(cx - r, cy - r, cx + r, cy + r, 0x50101820);
        // concentric rings (square-ish is fine at this size) + axes
        for (int i = 1; i <= 3; i++) {
            int rr = r * i / 3;
            gg.fill(cx - rr, cy - 1, cx + rr, cy + 1, ringCol);       // horizontal axis
            gg.fill(cx - 1, cy - rr, cx + 1, cy + rr, ringCol);       // vertical axis
            gg.fill(cx - rr, cy - rr, cx + rr, cy - rr + 1, ringCol); // top of ring
            gg.fill(cx - rr, cy + rr, cx + rr, cy + rr + 1, ringCol); // bottom
            gg.fill(cx - rr, cy - rr, cx - rr + 1, cy + rr, ringCol); // left
            gg.fill(cx + rr, cy - rr, cx + rr + 1, cy + rr, ringCol); // right
        }

        // forward wedge (where the hull points) — a thin upward "V" from centre
        gg.fill(cx - 1, cy - r, cx + 1, cy, lineCol);

        // blips: nearby entities within range
        if (p != null) {
            var box = scout.getBoundingBox().inflate(SONAR_RANGE);
            for (var e : scout.level().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, box,
                    ent -> ent != scout && ent != p)) {
                double dx = e.getX() - scout.getX();
                double dz = e.getZ() - scout.getZ();
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > SONAR_RANGE || dist < 0.5) continue;
                // rotate into the scout's heading frame (yaw 0 = +Z south in MC)
                double ang = Math.atan2(dx, dz) - Math.toRadians(scout.getYRot());
                double rr = dist / SONAR_RANGE * r;
                int bx = cx + (int) Math.round(Math.sin(ang) * rr);
                int by = cy - (int) Math.round(Math.cos(ang) * rr);
                gg.fill(bx - 1, by - 1, bx + 2, by + 2, 0xCCFF3B3B);
            }
        }

        // label
        gg.drawCenteredString(mc.font, "SONAR", cx, cy - r - 12, 0x7CE8FF);
    }

    /** A little top-down car glyph whose rotation shows where the hull is pointing (vs your view). */
    private static void drawHeadingIndicator(net.minecraft.client.gui.GuiGraphics gg, Minecraft mc,
                                             int cx, int cy, LocalPlayer p, ScoutEntity scout) {
        float rel = 0.0F; // hull heading relative to the player's view
        if (p != null) {
            rel = Mth.wrapDegrees(scout.getYRot() - p.getYRot());
        }
        // "view forward" marker (static, at the top of the widget)
        gg.fill(cx - 1, cy - 22, cx + 1, cy - 8, 0x6621C4E8);
        gg.fill(cx - 4, cy - 10, cx + 4, cy - 8, 0x6621C4E8);

        // car glyph: body rectangle + nose triangle, rotated by `rel`
        double rad = Math.toRadians(rel);
        double sin = Math.sin(rad), cos = Math.cos(rad);
        // body: three points (front, rear-left, rear-right) — draw as short strokes
        int[] bx = new int[4], by = new int[4];
        double[][] pts = { {0, -9}, {5, 8}, {0, 5}, {-5, 8} }; // nose, rear-right, tail, rear-left
        for (int i = 0; i < 4; i++) {
            double x = pts[i][0] * cos - pts[i][1] * sin;
            double y = pts[i][0] * sin + pts[i][1] * cos;
            bx[i] = cx + (int) Math.round(x);
            by[i] = cy + (int) Math.round(y);
        }
        // draw outline (approximate with axis-aligned bars between consecutive points)
        for (int i = 0; i < 4; i++) {
            int x1 = bx[i], y1 = by[i], x2 = bx[(i + 1) % 4], y2 = by[(i + 1) % 4];
            int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1)) + 1;
            for (int s = 0; s <= steps; s++) {
                float f = (float) s / steps;
                int x = Math.round(x1 + (x2 - x1) * f);
                int y = Math.round(y1 + (y2 - y1) * f);
                gg.fill(x, y, x + 1, y + 1, 0xCCFFFFFF);
            }
        }
        gg.drawCenteredString(mc.font, "HEADING", cx, cy + 28, 0x7CE8FF);
    }
}