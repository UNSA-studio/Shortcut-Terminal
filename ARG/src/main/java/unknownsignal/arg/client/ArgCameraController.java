package unknownsignal.arg.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.fml.common.EventBusSubscriber;
import unknownsignal.arg.ArgMod;
import unknownsignal.arg.entity.ScoutEntity;

/**
 * In-vehicle first-person camera + HUD for the ARG scout.
 *
 * <p>Lens modes (M to cycle): NORMAL, THERMAL, UV — applied as a full-screen tint/blend on the
 * HUD overlay (cheap, no post-chains), plus a per-pixel film-grain noise and a REC indicator so
 * the view reads like a surveillance camera.</p>
 *
 * <p>Sonar sweeps 360° with block raycasts: walls show up as bright hits and occlude everything
 * behind them (you can't see through walls, exactly like a real radar).</p>
 */
@EventBusSubscriber(modid = ArgMod.MODID, value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class ArgCameraController {
    public static final ResourceLocation CONTROL_PANEL_LAYER =
            ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "control_panel");

    /** Max look up/down (degrees) inside the turret — derived from the model (see notes). */
    private static final float MAX_PITCH = 34.0F;

    /** Sonar range (blocks). */
    private static final float SONAR_RANGE = 24.0F;
    /** How many rays to cast for the full 360° wall sweep. */
    private static final int SONAR_RAYS = 90;

    /** GLB clip name for the antenna mast deploying (node 0 rotation channel). */
    private static final String ANTENNA_CLIP = "Antenna \u2022 deploy from stowed position";

    public enum LensMode { NORMAL, THERMAL, UV }

    private static LensMode lensMode = LensMode.NORMAL;

    // ---- keybinds -----------------------------------------------------------
    public static final KeyMapping KEY_LENS = new KeyMapping(
            "key.arg.lens_mode",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_M,
            "key.categories.arg");

    /** Power on/off: raises the antenna and enables the advanced systems (sonar, lens modes). */
    public static final KeyMapping KEY_POWER = new KeyMapping(
            "key.arg.power",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_O,
            "key.categories.arg");

    private ArgCameraController() {}

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY_LENS);
        event.register(KEY_POWER);
        event.register(unknownsignal.arg.client.RecMode.KEY_REC);
    }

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

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        ScoutEntity scout = currentScout();
        if (KEY_POWER.consumeClick() && scout != null) {
            boolean on = !scout.isPowered();
            scout.setPowered(on);
            // booting deploys the antenna; powering off plays the same clip in reverse
            if (on) {
                ScoutModelBake.deployAntenna(ANTENNA_CLIP);
            } else {
                ScoutModelBake.stowAntenna(ANTENNA_CLIP);
            }
        }
        if (KEY_LENS.consumeClick() && scout != null && scout.isPowered()) {
            lensMode = LensMode.values()[(lensMode.ordinal() + 1) % LensMode.values().length];
        }
        if (scout == null) return;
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
        // FIXED camera: no dynamic FOV pumping. A real CCTV/lens has a constant field of
        // view; vanilla's speed-based FOV wobble reads as fake "perspective pumping".
        // Pin the FOV to a fixed value slightly wider than default for the cockpit feel.
        event.setFOV(75.0d);
    }

    // ------------------------------------------------------------ HUD layers

    /** Hide vanilla HUD layers while driving. */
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

    /** The SCOUT CONTROL overlay: mode filter + noise + REC + vignette + sonar + heading. */
    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CHAT, CONTROL_PANEL_LAYER, (gg, deltaTracker) -> {
            ScoutEntity scout = currentScout();
            if (scout == null) return;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            int w = gg.guiWidth();
            int h = gg.guiHeight();
            boolean powered = scout.isPowered();

            // ---- 1) lens mode filter (only when powered) -----------------------------
            if (powered) applyLensFilter(mc, gg, w, h, p);

            // ---- 2) camera noise (per-pixel film grain, cheap hash) ------------------
            // thermal already reads as a sensor image; the film grain is the visible-camera look
            if (powered && lensMode != LensMode.THERMAL) drawNoise(gg, w, h);

            // ---- 3) REC indicator + mode label (top-left) ----------------------------
            drawRecBadge(gg, mc, w, powered);

            // ---- 4) lens-barrel occlusion --------------------------------------------
            // Two sources: (a) looking too far up/down (pitch near the drum limit), (b) the
            // turret still swinging after a flick — while the head lags the view, you see
            // through the barrel wall, so a rim intrudes from that side and decays as it settles.
            if (powered) {
                float pitch = p == null ? 0.0F : p.getXRot();
                drawBarrelOcclusion(gg, w, h, pitch, p, scout);
            }

            // ---- 5) SCOUT CONTROL header ---------------------------------------------
            gg.drawCenteredString(mc.font, "SCOUT CONTROL", w / 2, 10, 0x7CE8FF);
            gg.drawCenteredString(mc.font,
                    "HP " + (int) scout.getHealth() + " / " + (int) scout.getMaxHealth(),
                    w / 2, 22, 0xFFFFFF);
            gg.drawCenteredString(mc.font,
                    powered ? "POWER ON   antenna up" : "POWER OFF   press O to boot systems",
                    w / 2, 34, powered ? 0xFF66E8 : 0xAAAAAA);

            if (powered) {
                // ---- 6) wall-scanning sonar (bottom-right) ---------------------------
                int r = Math.min(64, h / 5);
                int cx = w - r - 24;
                int cy = h - r - 52;
                drawSonarWallScan(gg, mc, cx, cy, r, scout);

                // ---- 7) vehicle heading indicator -------------------------------------
                drawHeadingIndicator(gg, mc, cx, cy + r + 16, p, scout);
            }

            // ---- 8) key hints ---------------------------------------------------------
            gg.drawCenteredString(mc.font,
                    powered
                            ? "Shift: exit   W/S: drive   A/D: steer   M: lens   O: power off"
                            : "Shift: exit   W/S: drive   A/D: steer   O: power on",
                    w / 2, h - 20, 0xAAAAAA);
        });
    }

    // ================================================================ filters

    /** Lens filters: NORMAL = nothing, THERMAL = real heat-image scanner, UV = violet haze. */
    private static void applyLensFilter(Minecraft mc, net.minecraft.client.gui.GuiGraphics gg,
                                        int w, int h, LocalPlayer p) {
        switch (lensMode) {
            case THERMAL -> ThermalScanner.render(mc, gg, w, h, 0.0F);
            case UV -> {
                // ultraviolet: violet/purple haze
                gg.fill(0, 0, w, h, 0x55AA22FF);
            }
            default -> {
                // NORMAL: nothing
            }
        }
    }

    /** Per-pixel film grain, using a cheap hash that varies per frame (tickCount). */
    private static void drawNoise(net.minecraft.client.gui.GuiGraphics gg, int w, int h) {
        long seed = (System.nanoTime() >> 3) & 0xFFFF;
        java.util.Random rng = new java.util.Random(seed);
        int grains = w * h / 700; // about 1 grain per 700 px -> visible but not blinding
        for (int i = 0; i < grains; i++) {
            int x = rng.nextInt(w);
            int y = rng.nextInt(h);
            int a = 24 + rng.nextInt(30);
            int shade = rng.nextInt(2) == 0 ? 0xFFFFFF : 0x000000;
            gg.fill(x, y, x + 1, y + 1, (a << 24) | shade);
        }
    }

    /** Top-left "● REC" + current mode, like a CCTV overlay. */
    private static void drawRecBadge(net.minecraft.client.gui.GuiGraphics gg, Minecraft mc, int w,
                                     boolean powered) {
        if (!powered) {
            gg.drawString(mc.font, "SYSTEM OFF", 12, 14, 0xFF666666, false);
            return;
        }
        boolean blink = (Minecraft.getInstance().level != null)
                && ((Minecraft.getInstance().level.getGameTime() / 10) % 2 == 0);
        int red = blink ? 0xFFFF2A2A : 0xFFAA0000;
        gg.fill(12, 12, 22, 22, red);                       // REC dot
        gg.drawString(mc.font, "REC  " + lensMode.name(), 28, 14, 0xFFFFFFFF, false);
    }

    // ------------------------------------------------------------ lens occlusion

    /**
     * Turret lag: how far the head still has to swing to catch up with the rider's view, in
     * degrees. While > 0 the barrel wall is intruding into the view.
     */
    private static float turretLagDegrees(LocalPlayer p, ScoutEntity scout) {
        float target = Mth.wrapDegrees(p.getYRot() - scout.getYRot());
        return Math.abs(Mth.wrapDegrees(target - scout.getTurretYaw()));
    }

    /**
     * Lens-barrel occlusion — what you see when your eye is outside the aperture:
     * <ul>
     *   <li><b>Idle:</b> a faint permanent rim on all four edges (you are always looking
     *   through a tube; there is never a clean full frame).</li>
     *   <li><b>Pitch:</b> looking up/down presses the drum rim into the frame — a rounded
     *   "well edge" that is DEEPEST at the horizontal centre and tapers to the sides (the
     *   bottom/top of a cylinder seen from inside), NOT a corner-heavy aperture.</li>
     *   <li><b>Yaw lag:</b> after a fast flick the head is still swinging; the same rim
     *   intrudes from the side you flicked towards, proportional to the lag angle.</li>
     * </ul>
     */
    private static void drawBarrelOcclusion(net.minecraft.client.gui.GuiGraphics gg,
                                            int w, int h, float pitch, LocalPlayer p,
                                            ScoutEntity scout) {
        // ---- baseline: permanent soft rim on all four edges -------------------------
        int base = h / 40;
        drawRim(gg, w, h, base, 150);

        // ---- pitch-driven drum rim (top when looking up, bottom when looking down) --
        // PHYSICS: the aperture is a 3D circle. When you tilt the view, the blocked band
        // is the area OUTSIDE the projected aperture circle: it is thin at the centre of
        // the screen and swallows the corners/edges. So the band's LOW point is at the
        // screen edges, and the visible aperture bulges toward the tilt direction at the
        // centre — a "smile" from the top when looking up (previous version had the arc
        // backwards: deepest at centre, tapering to the edges).
        float pt = Mth.clamp(Math.abs(pitch) / MAX_PITCH, 0.0F, 1.0F);
        if (pt > 0.01F) {
            float depthMax = h * 0.30F * (float) Math.pow(pt, 1.5);
            int alpha = (int) (200 * Mth.clamp(pt * 1.6F, 0.12F, 1.0F)) << 24;
            boolean up = pitch < 0;
            drawWellEdge(gg, w, h, up, depthMax, alpha);
        }

        // ---- yaw-lag rim (side intrusion while the head is still swinging) ----------
        // same geometry as the pitch rim, rotated 90°: band deepest at screen corners
        // (top/bottom), thinning toward the horizontal centre — not a sideways "well".
        float gap = Mth.wrapDegrees(Mth.wrapDegrees(p.getYRot() - scout.getYRot())
                - scout.getTurretYaw());
        float lag = Math.abs(gap);
        float lt = Mth.clamp(lag / 30.0F, 0.0F, 1.0F); // full intrusion at 30° of lag
        if (lt > 0.01F) {
            float depthMax = w * 0.22F * (float) Math.pow(lt, 1.2);
            int alpha = (int) (190 * Mth.clamp(lt * 1.6F, 0.10F, 1.0F)) << 24;
            boolean wallFromLeft = gap > 0;
            drawSideWell(gg, w, h, wallFromLeft, depthMax, alpha);
        }
    }

    /** Soft rim on all four edges (constant barrel wall visibility). */
    private static void drawRim(net.minecraft.client.gui.GuiGraphics gg, int w, int h,
                                int thickness, int alphaBase) {
        int a = alphaBase << 24;
        // vertical edges with a slight gradient feel: two nested fills
        gg.fill(0, 0, Math.max(1, thickness / 2), h, a | 0x000000);
        gg.fill(Math.max(1, thickness / 2), 0, thickness, h, (alphaBase / 2) << 24 | 0x000000);
        gg.fill(w - thickness, 0, w - Math.max(1, thickness / 2), h, (alphaBase / 2) << 24 | 0x000000);
        gg.fill(w - Math.max(1, thickness / 2), 0, w, h, a | 0x000000);
        // top & bottom
        gg.fill(0, 0, w, thickness, a | 0x000000);
        gg.fill(0, h - thickness, w, h, a | 0x000000);
    }

    /**
     * A rounded aperture rim from the top (looking up) or bottom (looking down): the blocked
     * band is THIN at the horizontal centre and DEEPEST at the screen edges — the visible
     * aperture is a circle, so its boundary bulges toward the tilt direction at the centre
     * (a "smile" arc when looking up). Drawn column-by-column with the mirrored arc.
     */
    private static void drawWellEdge(net.minecraft.client.gui.GuiGraphics gg,
                                     int w, int h, boolean fromTop, float depthMax, int alpha) {
        if (depthMax < 1) return;
        int col = alpha | 0x000000;
        int cols = 48;
        float halfW = w * 0.5F;
        for (int i = 0; i < cols; i++) {
            float x = (i + 0.5F) * w / cols;
            float u = (x - halfW) / halfW;                     // -1..+1 across the screen
            // mirrored arc: thin at centre (u=0), deepest at the edges (|u|=1)
            float depth = depthMax * (1.0F - (float) Math.sqrt(Math.max(0.0, 1.0 - (double) u * u)));
            int x1 = (int) (i * (float) w / cols);
            int x2 = Math.min(w, (int) ((i + 1) * (float) w / cols) + 1);
            if (fromTop) {
                gg.fill(x1, 0, x2, (int) depth, col);
            } else {
                gg.fill(x1, h - (int) depth, x2, h, col);
            }
        }
    }

    /** Same mirrored arc, intruding from the left or right (yaw lag). */
    private static void drawSideWell(net.minecraft.client.gui.GuiGraphics gg,
                                     int w, int h, boolean fromLeft, float depthMax, int alpha) {
        if (depthMax < 1) return;
        int col = alpha | 0x000000;
        int rows = 48;
        float halfH = h * 0.5F;
        for (int i = 0; i < rows; i++) {
            float y = (i + 0.5F) * h / rows;
            float v = (y - halfH) / halfH;
            // mirrored arc: thin at centre, deepest at top/bottom screen edges
            float depth = depthMax * (1.0F - (float) Math.sqrt(Math.max(0.0, 1.0 - (double) v * v)));
            int y1 = (int) (i * (float) h / rows);
            int y2 = Math.min(h, (int) ((i + 1) * (float) h / rows) + 1);
            if (fromLeft) {
                gg.fill(0, y1, (int) depth, y2, col);
            } else {
                gg.fill(w - (int) depth, y1, w, y2, col);
            }
        }
    }

    // ------------------------------------------------------------ wall sonar

    /**
     * 360° wall sonar: each ray is a {@link ClipContext} block raycast; the first block hit is
     * drawn as a bright dot at its range, and the ray stops there — so walls show their outline
     * and occlude whatever is behind them (you cannot see through walls).
     */
    private static void drawSonarWallScan(net.minecraft.client.gui.GuiGraphics gg, Minecraft mc,
                                          int cx, int cy, int r, ScoutEntity scout) {
        // ---- circular dial: outer ring + 1/3 ring + cross-hair (drawn as pixel arcs) ----
        drawCircleRing(gg, cx, cy, r, 0xFF1E88E5);              // outer circle
        drawCircleRing(gg, cx, cy, r * 2 / 3, 0x801E88E5);      // inner ring
        gg.fill(cx - r, cy, cx + r, cy + 1, 0x601E88E5);         // horizontal axis
        gg.fill(cx, cy - r, cx + 1, cy + r, 0x601E88E5);         // vertical axis
        // faint radar sweep wedge (forward)
        gg.fill(cx - 1, cy - r, cx + 1, cy, 0x8021C4E8);

        Vec3 center = scout.getEyePosition();
        float yaw = scout.getYRot();
        double baseRad = Math.toRadians(yaw);

        for (int i = 0; i < SONAR_RAYS; i++) {
            double ang = Math.toRadians(360.0 * i / SONAR_RAYS);
            // ray direction in world space (yaw 0 = +Z in MC)
            double dx = Math.sin(ang) * SONAR_RANGE;
            double dz = Math.cos(ang) * SONAR_RANGE;
            Vec3 start = center;
            Vec3 end = center.add(dx, 0.2, dz);
            ClipContext ctx = new ClipContext(
                    start, end,
                    ClipContext.Block.OUTLINE,
                    ClipContext.Fluid.NONE,
                    scout);
            HitResult hit = scout.level().clip(ctx);
            double dist;
            if (hit.getType() == HitResult.Type.BLOCK) {
                dist = start.distanceTo(hit.getLocation());
            } else {
                continue; // nothing in this ray's path (open air)
            }
            if (dist > SONAR_RANGE || dist < 0.3) continue;

            // rotate into the sonar frame (relative to the hull heading)
            double rel = Math.atan2(dx, dz) - baseRad + Math.PI;
            double rr = dist / SONAR_RANGE * r;
            int bx = cx + (int) Math.round(Math.sin(rel) * rr);
            int by = cy - (int) Math.round(Math.cos(rel) * rr);
            int bright = (int) (255 * (1.0 - dist / SONAR_RANGE));
            gg.fill(bx, by, bx + 2, by + 2, (bright << 24) | 0x40FF40);
        }

        // ---- entity blips: green = friendly, purple = neutral, red = enemy -------------
        drawEntityBlips(gg, cx, cy, r, scout);

        gg.drawCenteredString(mc.font, "SONAR", cx, cy - r - 12, 0x7CE8FF);
    }

    /** Draws a thin circular ring (pixel arc) — the sonar dial is round, not a square grid. */
    private static void drawCircleRing(net.minecraft.client.gui.GuiGraphics gg,
                                       int cx, int cy, int radius, int color) {
        if (radius <= 0) return;
        int steps = Math.max(48, radius * 6);
        for (int i = 0; i < steps; i++) {
            double a = 2 * Math.PI * i / steps;
            int x = cx + (int) Math.round(Math.cos(a) * radius);
            int y = cy + (int) Math.round(Math.sin(a) * radius);
            gg.fill(x, y, x + 2, y + 2, color);
        }
    }

    /**
     * Entity blips with faction colours:
     * <ul>
     *   <li><b>green</b>  — friendly (players, tamed animals, same-team).</li>
     *   <li><b>purple</b> — neutral (passive mobs, villagers, creatures not hostile).</li>
     *   <li><b>red</b>    — hostile ({@link net.minecraft.world.entity.monster.Enemy}).</li>
     * </ul>
     * Blips are culled when a wall is between the scout and the entity: the sonar ran a full
     * 360° wall scan first, so we simply test a line-of-sight ray per entity.
     */
    private static void drawEntityBlips(net.minecraft.client.gui.GuiGraphics gg,
                                        int cx, int cy, int r, ScoutEntity scout) {
        var box = scout.getBoundingBox().inflate(SONAR_RANGE);
        for (var e : scout.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box,
                ent -> ent != scout)) {
            double dx = e.getX() - scout.getX();
            double dz = e.getZ() - scout.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > SONAR_RANGE || dist < 0.5) continue;
            // line-of-sight: is a wall in the way?
            Vec3 from = scout.getEyePosition();
            Vec3 to = e.getEyePosition();
            ClipContext ctx = new ClipContext(from, to,
                    ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, scout);
            HitResult los = scout.level().clip(ctx);
            if (los.getType() == HitResult.Type.BLOCK) continue; // hidden behind a wall

            // faction: hostile / friendly / neutral
            int col;
            if (e instanceof net.minecraft.world.entity.monster.Enemy) {
                col = 0xCCFF3B3B; // red — hostile
            } else if (isFriendly(e, scout)) {
                col = 0xCC33FF4A; // green — friendly
            } else {
                col = 0xCCB23BFF; // purple — neutral
            }

            // relative bearing inside the sonar frame (hull heading = up)
            double ang = Math.toDegrees(Math.atan2(dx, dz)) - scout.getYRot();
            double rad = Math.toRadians(ang);
            double rr = dist / SONAR_RANGE * r;
            int bx = cx + (int) Math.round(Math.sin(rad) * rr);
            int by = cy - (int) Math.round(Math.cos(rad) * rr);
            gg.fill(bx - 1, by - 1, bx + 2, by + 2, col);
        }
    }

    /** Friendly: the local player, other players, tamed mobs (has an owner), same-team. */
    private static boolean isFriendly(net.minecraft.world.entity.LivingEntity e, ScoutEntity scout) {
        if (e instanceof net.minecraft.world.entity.player.Player) return true;
        if (e.isAlliedTo(scout)) return true;
        // TamableAnimal: 1.21.1 has no isTamed(); use the owner getter instead
        if (e instanceof net.minecraft.world.entity.TamableAnimal ta && ta.getOwner() != null) return true;
        return false;
    }

    // ------------------------------------------------------------ heading

    private static void drawHeadingIndicator(net.minecraft.client.gui.GuiGraphics gg, Minecraft mc,
                                             int cx, int cy, LocalPlayer p, ScoutEntity scout) {
        float rel = 0.0F;
        if (p != null) {
            rel = Mth.wrapDegrees(scout.getYRot() - p.getYRot());
        }
        gg.fill(cx - 1, cy - 22, cx + 1, cy - 8, 0x6621C4E8);
        gg.fill(cx - 4, cy - 10, cx + 4, cy - 8, 0x6621C4E8);

        double rad = Math.toRadians(rel);
        double sin = Math.sin(rad), cos = Math.cos(rad);
        int[] bx = new int[4], by = new int[4];
        double[][] pts = { {0, -9}, {5, 8}, {0, 5}, {-5, 8} };
        for (int i = 0; i < 4; i++) {
            double x = pts[i][0] * cos - pts[i][1] * sin;
            double y = pts[i][0] * sin + pts[i][1] * cos;
            bx[i] = cx + (int) Math.round(x);
            by[i] = cy + (int) Math.round(y);
        }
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