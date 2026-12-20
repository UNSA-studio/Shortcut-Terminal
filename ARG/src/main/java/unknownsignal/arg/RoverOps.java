package unknownsignal.arg;

import java.util.List;

/**
 * Server-side remote control instructions for the deployed rover (rc / stc / rtl verbs).
 *
 * <p>Instructions run on the server thread. Movement works in block-grid steps ("go forward 3
 * blocks"), turning defaults to 90°; camera pitch (stc) and lens rotation (rtl) map onto the
 * rover's look angles.</p>
 */
public final class RoverOps {
    private RoverOps() {}

    /** Blocks per forward/backward step. */
    private static final double STEP_BLOCKS = 1.0;
    /** Default turn, degrees (rtl/stc without a number). */
    private static final float DEFAULT_TURN = 90.0F;
    /** Camera pitch clamp — mirrors the in-vehicle lens drum limits. */
    private static final float MAX_PITCH = 34.0F;

    /**
     * Executes one instruction.
     *
     * @param rover the scout entity
     * @param instruction raw text after "rc", e.g. "forward 3", "stc +15", "rtl -90", "sonar on"
     * @param out output lines (errors / info)
     * @return true when the instruction was recognised and applied
     */
    public static boolean execute(net.minecraft.world.entity.Entity rover,
                                  String instruction, List<String> out) {
        if (!(rover instanceof unknownsignal.arg.entity.ScoutEntity scout)) {
            out.add("ERR: rover not found");
            return false;
        }
        String[] tok = instruction.trim().toLowerCase().split("\\s+");
        if (tok.length == 0 || tok[0].isEmpty()) {
            out.add("ERR: empty instruction");
            return false;
        }
        switch (tok[0]) {
            case "forward", "f", "w" -> { return drive(scout, parseCount(tok), out); }
            case "back", "b", "s" -> { return drive(scout, -parseCount(tok), out); }
            // MC yaw grows clockwise (0 = +Z): yaw+ = right, yaw- = left.
            case "left", "l" -> { return turn(scout, -parseAngle(tok, DEFAULT_TURN), out); }
            case "right", "r" -> { return turn(scout, +parseAngle(tok, DEFAULT_TURN), out); }
            case "stop" -> {
                scout.remoteStop();
                return ack(out);
            }
            case "stc" -> { return pitchLens(scout, parseSigned(tok), out); }
            case "rtl" -> { return rotateLens(scout, parseSigned(tok), out); }
            case "lens", "mode" -> { return cycleLens(scout, out); }
            case "thermal" -> { return setLens(scout, "THERMAL", out); }
            case "uv" -> { return setLens(scout, "UV", out); }
            case "normal" -> { return setLens(scout, "NORMAL", out); }
            case "sonar" -> { return toggleSonar(scout, tok.length > 1 ? tok[1] : "", out); }
            case "power", "boot" -> { return togglePower(scout, tok.length > 1 ? tok[1] : "", out); }
            case "status" -> { return status(scout, out); }
            default -> {
                out.add("ERR: unknown rc instruction '" + tok[0] + "'");
                return false;
            }
        }
    }

    // ------------------------------------------------------------ movement

    private static boolean drive(unknownsignal.arg.entity.ScoutEntity scout, int blocks,
                                 List<String> out) {
        if (blocks == 0) { out.add("ERR: step count must be non-zero"); return false; }
        // queued on the entity's remote autopilot: replayed tick-by-tick at DRIVE_SPEED,
        // the exact speed a rider gets — so remote movement matches the in-seat feel.
        scout.remoteDrive(blocks);
        out.add("[INTO]RC:moving " + Math.abs(blocks) + (blocks > 0 ? " forward" : " back"));
        return true;
    }

    private static boolean turn(unknownsignal.arg.entity.ScoutEntity scout, float degrees,
                                List<String> out) {
        // queued on the autopilot: stationary steer rate STEER_RATE*0.45 deg/tick, exactly
        // what a rider gets pressing A/D without W — a 90° turn takes ~13 ticks (~0.65 s).
        scout.remoteTurn(degrees);
        out.add("[INTO]RC:turning " + (degrees > 0 ? "right " : "left ") + Math.abs((int) degrees) + "°");
        return true;
    }

    // ------------------------------------------------------------ lens / camera

    private static boolean pitchLens(unknownsignal.arg.entity.ScoutEntity scout, float delta,
                                     List<String> out) {
        float current = pitchOf(scout);
        float next = Math.max(-MAX_PITCH, Math.min(MAX_PITCH, current + delta));
        applyPitch(scout, next);
        out.add("[INTO]STC:lens pitch " + (int) next + "°");
        return true;
    }

    private static boolean rotateLens(unknownsignal.arg.entity.ScoutEntity scout, float delta,
                                      List<String> out) {
        scout.setTurretYaw(scout.getTurretYaw() + delta);
        out.add("[INTO]RTL:lens yaw " + (int) scout.getTurretYaw() + "° rel. hull");
        return true;
    }

    /** The rover's stored pitch: we reuse the entity's xRot (the driver's camera pitch). */
    private static float pitchOf(net.minecraft.world.entity.Entity e) {
        return e.getXRot();
    }

    private static void applyPitch(net.minecraft.world.entity.Entity e, float pitch) {
        e.setXRot(pitch);
    }

    private static boolean cycleLens(unknownsignal.arg.entity.ScoutEntity scout, List<String> out) {
        String[] modes = {"NORMAL", "THERMAL", "UV"};
        String next = modes[(currentLensIndex(scout) + 1) % modes.length];
        return setLens(scout, next, out);
    }

    private static int currentLensIndex(unknownsignal.arg.entity.ScoutEntity scout) {
        // lens mode lives on the client HUD; approximate server-side from the powered state
        return scout.isPowered() ? (lensHint % 3) : 0;
    }

    /** Cheap server-side hint of the last lens mode set over the terminal. */
    private static int lensHint = 0;

    private static boolean setLens(unknownsignal.arg.entity.ScoutEntity scout, String mode,
                                   List<String> out) {
        if (!scout.isPowered()) {
            out.add("ERR: rover is powered off — run rc power on first");
            return false;
        }
        for (int i = 0; i < 3; i++) {
            if (modes()[i].equalsIgnoreCase(mode)) {
                lensHint = i + 1; // 1 = NORMAL, 2 = THERMAL, 3 = UV
                out.add("[INTO]RC:lens mode " + modes()[i]);
                return true;
            }
        }
        out.add("ERR: unknown lens mode");
        return false;
    }

    private static String[] modes() { return new String[]{"NORMAL", "THERMAL", "UV"}; }

    /** Server-side hint of the last lens mode set over the terminal (0 default, 2 thermal, 3 uv). */
    public static int lensHint() {
        return lensHint;
    }

    private static boolean toggleSonar(unknownsignal.arg.entity.ScoutEntity scout, String arg,
                                       List<String> out) {
        boolean on = "on".equalsIgnoreCase(arg) || arg.isEmpty();
        scout.setTurretAim(on); // sonar shares the turret-aim sync flag for remote visibility
        out.add("[INTO]RC:sonar " + (on ? "on" : "off"));
        return true;
    }

    private static boolean togglePower(unknownsignal.arg.entity.ScoutEntity scout, String arg,
                                       List<String> out) {
        boolean on = "on".equalsIgnoreCase(arg) || arg.isEmpty();
        scout.setPowered(on);
        out.add("[INTO]RC:power " + (on ? "on" : "off"));
        return true;
    }

    private static boolean status(unknownsignal.arg.entity.ScoutEntity scout, List<String> out) {
        var p = scout.position();
        out.add("[INTO]RC:rover " + (scout.isPowered() ? "ONLINE" : "OFFLINE")
                + " at (" + String.format("%.0f, %.0f, %.0f", p.x, p.y, p.z) + ")"
                + " heading " + (int) scout.getYRot() + "°"
                + " lens yaw " + (int) scout.getTurretYaw() + "°");
        return true;
    }

    private static boolean ack(List<String> out) {
        out.add("[INTO]RC:The instruction ran successfully");
        return true;
    }

    // ------------------------------------------------------------ parsing

    /** "forward 3" → 3; bare "forward" → 1. */
    private static int parseCount(String[] tok) {
        if (tok.length < 2) return 1;
        try { return Integer.parseInt(tok[1]); } catch (NumberFormatException ignored) { return 1; }
    }

    /** "rtl 90" → 90; bare "rtl" → 90 (default). */
    private static float parseAngle(String[] tok, float fallback) {
        if (tok.length < 2) return fallback;
        try { return Float.parseFloat(tok[1]); } catch (NumberFormatException ignored) { return fallback; }
    }

    /** "stc +15" / "stc -15" → ±15; bare "stc" → +15 by convention. */
    private static float parseSigned(String[] tok) {
        if (tok.length < 2) return DEFAULT_TURN;
        try { return Float.parseFloat(tok[1]); } catch (NumberFormatException ignored) { return DEFAULT_TURN; }
    }
}