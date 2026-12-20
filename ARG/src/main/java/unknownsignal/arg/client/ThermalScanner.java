package unknownsignal.arg.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Real thermal-imaging presentational layer for the scout's THERMAL lens mode.
 *
 * <p>Not a flat tint. This emulates a thermal camera looking at the world:</p>
 * <ul>
 *   <li><b>Cold things are black.</b> Air, sky and inert terrain have no heat signature, so the
 *       frame is cleared to near-black and only heat sources show up.</li>
 *   <li><b>Living things glow.</b> Each visible living entity emits a heat blob whose colour
 *       and size come from its body temperature (players 37°C, animals 38.5°C, hostile mobs
 *       36°C, undead 25°C — undead are cold on a thermal camera).</li>
 *   <li><b>Heat attenuates with distance and through walls.</b> A raycast between camera and
 *       target cuts the signal sharply when a solid block is in the way.</li>
 * </ul>
 *
 * <p>Screen-space projection is done by hand from the player's eye position and look angles
 * (yaw/pitch basis → perspective divide), so it needs no renderer matrix APIs. Palette follows
 * a real thermographic ramp: black → violet → red → orange → yellow → white.</p>
 */
public final class ThermalScanner {
    /** Max detection range (blocks). */
    private static final float RANGE = 64.0F;
    /** Assumed vertical FOV (degrees) for the hand-rolled perspective projection. */
    private static final float FOV_DEG = 70.0F;

    /** Thermographic palette, low heat → high. 0xRRGGBB (alpha added per pixel). */
    private static final int[] PALETTE = {
            0x000000, // black — cold
            0x1A001A, // deep violet-black
            0x4B0B5B, // violet
            0x8A1267, // magenta
            0xB81F33, // deep red
            0xE63A1D, // red
            0xFF6B14, // orange
            0xFFA21B, // amber
            0xFFD54A, // yellow
            0xFFF2B0, // pale yellow
            0xFFFFFF, // white — hottest
    };

    private ThermalScanner() {}

    /** Draws the full-frame thermal view while the THERMAL lens mode is active. */
    public static void render(Minecraft mc, net.minecraft.client.gui.GuiGraphics gg,
                              int w, int h, float partialTick) {
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null) return;

        // ---- 1) cold background: everything without heat is black/dark -----------------
        gg.fill(0, 0, w, h, 0xEB000000);
        // faint cold-blue lift at the horizon band so the frame doesn't look dead
        gg.fill(0, h / 2 - h / 14, w, h / 2 + h / 14, 0x10001A2A);

        // ---- 2) camera basis from the player's eyes and look angles --------------------
        Vec3 camPos = me.getEyePosition();
        double yaw = Math.toRadians(me.getYRot());
        double pitch = Math.toRadians(me.getXRot());
        double fx = -Math.sin(yaw) * Math.cos(pitch);
        double fy = -Math.sin(pitch);
        double fz = Math.cos(yaw) * Math.cos(pitch);
        double rx = Math.cos(yaw);
        double ry = 0.0;
        double rz = Math.sin(yaw);
        // up = right × forward
        double ux = ry * fz - rz * fy;
        double uy = rz * fx - rx * fz;
        double uz = rx * fy - ry * fx;

        double tanHalfFov = Math.tan(Math.toRadians(FOV_DEG) * 0.5);
        double aspect = (double) w / (double) h;

        // ---- 3) collect living entities in range ----------------------------------------
        var box = me.getBoundingBox().inflate(RANGE);
        for (LivingEntity le : mc.level.getEntitiesOfClass(LivingEntity.class, box,
                ent -> ent != me)) {
            double dist = le.getEyePosition().distanceTo(camPos);
            if (dist > RANGE) continue;

            float heat = bodyHeat(le) * (float) Math.exp(-dist / 28.0);

            // through-wall attenuation
            HitResult los = mc.level.clip(new ClipContext(
                    camPos, le.getEyePosition(),
                    ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, me));
            if (los.getType() == HitResult.Type.BLOCK) {
                heat *= 0.28f;
            }
            if (heat < 0.05f) continue;

            // ---- project the entity centre into view space ----------------------------
            double dx = le.getX() - camPos.x;
            double dy = le.getY() + le.getBbHeight() * 0.5 - camPos.y;
            double dz = le.getZ() - camPos.z;

            double cz = dx * fx + dy * fy + dz * fz;          // forward depth
            if (cz <= 0.1) continue;                           // behind the camera
            double cx = dx * rx + dy * ry + dz * rz;
            double cy = dx * ux + dy * uy + dz * uz;

            double ndcX = (cx / cz) / (tanHalfFov * aspect);
            double ndcY = (cy / cz) / tanHalfFov;
            if (Math.abs(ndcX) > 1.3 || Math.abs(ndcY) > 1.3) continue;

            int sx = (int) ((ndcX * 0.5 + 0.5) * w);
            int sy = (int) ((1.0 - (ndcY * 0.5 + 0.5)) * h);   // NDC +y up → GUI y down

            // blob radius: closer + hotter = bigger
            float radius = Math.max(4.0f,
                    (90.0f / (float) (dist + 1.0)) * (float) Math.min(1.2, heat * 1.6f));
            int rgb = heatColor(heat);
            drawHeatBlob(gg, sx, sy, radius, rgb, heat, w, h);
        }

        // ---- 4) cold reticle so the view reads as a camera ------------------------------
        int cx0 = w / 2, cy0 = h / 2;
        gg.fill(cx0 - 8, cy0, cx0 - 2, cy0 + 1, 0x80FFFFFF);
        gg.fill(cx0 + 2, cy0, cx0 + 8, cy0 + 1, 0x80FFFFFF);
        gg.fill(cx0, cy0 - 8, cx0 + 1, cy0 - 2, 0x80FFFFFF);
        gg.fill(cx0, cy0 + 2, cx0 + 1, cy0 + 8, 0x80FFFFFF);
    }

    /** Heat colour on the thermographic ramp (black → violet → red → orange → white). */
    private static int heatColor(float heat) {
        float t = Mth.clamp(heat, 0.0F, 1.0F);
        float idx = t * (PALETTE.length - 1);
        int i0 = (int) Math.floor(idx);
        int i1 = Math.min(PALETTE.length - 1, i0 + 1);
        float f = idx - i0;
        int a = PALETTE[i0], b = PALETTE[i1];
        int r = (int) (((a >> 16 & 0xFF) * (1 - f)) + ((b >> 16 & 0xFF) * f));
        int g = (int) (((a >> 8 & 0xFF) * (1 - f)) + ((b >> 8 & 0xFF) * f));
        int bl = (int) (((a & 0xFF) * (1 - f)) + ((b & 0xFF) * f));
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** Soft radial heat blob: nested squares with decreasing alpha (cheap gaussian-ish look). */
    private static void drawHeatBlob(net.minecraft.client.gui.GuiGraphics gg,
                                     int cx, int cy, float radius, int rgb, float heat,
                                     int w, int h) {
        int steps = 14;
        for (int i = steps; i >= 1; i--) {
            float f = (float) i / steps;
            float rr = radius * f;
            int alpha = (int) (255 * (1.0F - f) * (1.0F - f) * Mth.clamp(heat * 1.5F, 0F, 1F));
            if (alpha <= 3) continue;
            int col = (alpha << 24) | (rgb & 0xFFFFFF);
            int x1 = Math.max(0, (int) (cx - rr));
            int x2 = Math.min(w, (int) (cx + rr));
            int y1 = Math.max(0, (int) (cy - rr));
            int y2 = Math.min(h, (int) (cy + rr));
            gg.fill(x1, y1, x2, y2, col);
        }
    }

    /**
     * Body-temperature model of a living entity, normalised to 0..1 (1 = hottest).
     *
     * <p>Values follow what a real thermal camera sees: players 37°C, animals 38.5°C, hostile
     * mobs 36°C, undead 25°C (cold), others 30°C.</p>
     */
    private static float bodyHeat(LivingEntity le) {
        EntityType<?> type = le.getType();
        float celsius;
        if (le instanceof Player) {
            celsius = 37.0F;
        } else if (le instanceof Animal) {
            celsius = 38.5F;
        } else if (type == EntityType.ZOMBIE || type == EntityType.SKELETON
                || type == EntityType.ZOMBIE_VILLAGER || type == EntityType.DROWNED
                || type == EntityType.HUSK || type == EntityType.STRAY
                || type == EntityType.WITHER_SKELETON || type == EntityType.ZOMBIFIED_PIGLIN) {
            celsius = 25.0F;   // undead run cold on a thermal camera
        } else if (le instanceof Enemy) {
            celsius = 36.0F;
        } else {
            celsius = 30.0F;
        }
        // map 20..40°C to 0..1
        return Mth.clamp((celsius - 20.0F) / 20.0F, 0.0F, 1.0F);
    }
}