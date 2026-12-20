package unknownsignal.arg;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

/**
 * Command execution bridge between the web terminal and the running Minecraft server.
 *
 * <p>Everything here runs on the server thread (via {@link MinecraftServer#execute(Runnable)}) —
 * the HTTP threads never touch world state directly.</p>
 */
public final class ArgBridge {
    private ArgBridge() {}

    /** Result of one terminal command: success flag + text lines to show. */
    public record Result(boolean ok, java.util.List<String> lines) {}

    /**
     * Runs a vanilla command from the terminal.
     *
     * @param command  command text without the leading slash
     * @param permLevel 0 = system (server console), 1 = admin (permission level 2 source),
     *                  2 = player-level source (permission 0)
     */
    public static Result runVanillaCommand(String command, int permLevel) {
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return new Result(false, List.of("ERR: no server is running (single player world not loaded?)"));
        }
        final CommandSourceStack base;
        switch (permLevel) {
            case 0 -> base = server.createCommandSourceStack();
            case 1 -> base = server.createCommandSourceStack().withPermission(2);
            default -> base = server.createCommandSourceStack().withPermission(0);
        }
        final java.util.List<String> captured = new java.util.ArrayList<>();
        final boolean[] success = {false};
        Runnable task = () -> {
            CommandSourceStack source = base
                    .withSource(new CapturingSource(base.source, captured))
                    .withSuppressedOutput();
            try {
                int code = server.getCommands().performTypedCommand(source, command);
                success[0] = code > 0;
            } catch (Exception e) {
                captured.add("ERR: " + e.getMessage());
            }
        };
        server.execute(task);
        // the server executes queued tasks at the start of the next tick; poll briefly
        for (int i = 0; i < 100 && captured.isEmpty() && !success[0]; i++) {
            try { Thread.sleep(10); } catch (InterruptedException ignored) { break; }
        }
        java.util.List<String> lines = new java.util.ArrayList<>(captured);
        if (lines.isEmpty()) {
            lines.add(success[0] ? "[INTO]MSW:The instruction ran successfully"
                    : "[INTO]MSW:command failed or produced no output");
        }
        return new Result(success[0], lines);
    }

    /** A command source that captures feedback messages instead of chatting them. */
    private record CapturingSource(Object delegate, java.util.List<String> sink)
            implements net.minecraft.commands.CommandSource {
        @Override
        public void sendSystemMessage(Component message) {
            sink.add(message.getString());
        }

        @Override
        public boolean acceptsSuccess() { return true; }

        @Override
        public boolean acceptsFailure() { return true; }

        @Override
        public boolean shouldInformAdmins() { return false; }
    }

    /**
     * Deploys a fresh scout at the world spawn point. First run prints the "position recovery"
     * error the ARG narrative expects, then drops the rover.
     */
    public static Result deployRover() {
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return new Result(false, List.of("ERR: no server is running"));
        }
        final ServerLevel level = server.overworld();
        if (level == null) return new Result(false, List.of("ERR: no overworld"));

        final java.util.List<String> out = new java.util.ArrayList<>();
        out.add("错误:无法从系统记录中恢复上次的位置,已重置");
        final boolean[] ok = {false};
        server.execute(() -> {
            try {
                Vec3 spawn = Vec3.atCenterOf(level.getSharedSpawnPos());
                Entity rover = EntityType.loadEntityRecursive(
                        "arg:scout", level, e -> {
                            e.moveTo(spawn.x, spawn.y, spawn.z, level.getRandom().nextFloat() * 360.0F, 0.0F);
                            return e;
                        });
                if (rover != null) {
                    level.addFreshEntity(rover);
                    ok[0] = true;
                    out.add("[INTO]RD:Rover deployed at spawn "
                            + String.format("(%.0f, %.0f, %.0f)", spawn.x, spawn.y, spawn.z));
                } else {
                    out.add("ERR: rover entity failed to construct");
                }
            } catch (Exception e) {
                out.add("ERR: " + e.getMessage());
            }
        });
        for (int i = 0; i < 100 && !ok[0] && out.size() < 2; i++) {
            try { Thread.sleep(10); } catch (InterruptedException ignored) { break; }
        }
        return new Result(ok[0], out);
    }

    /** Sends a remote-control instruction to the most recently deployed rover. */
    public static Result remoteControl(String instruction) {
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return new Result(false, List.of("ERR: no server is running"));
        final java.util.List<String> out = new java.util.ArrayList<>();
        final boolean[] ok = {false};
        server.execute(() -> {
            try {
                ServerLevel level = server.overworld();
                Entity rover = findRover(level);
                if (rover == null) {
                    out.add("ERR: no rover deployed — run rd <name> first");
                    return;
                }
                ok[0] = RoverOps.execute(rover, instruction, out);
                if (!ok[0] && out.isEmpty()) out.add("ERR: unknown rc instruction");
            } catch (Exception e) {
                out.add("ERR: " + e.getMessage());
            }
        });
        for (int i = 0; i < 100 && out.isEmpty(); i++) {
            try { Thread.sleep(10); } catch (InterruptedException ignored) { break; }
        }
        if (ok[0] && out.isEmpty()) out.add("[INTO]RC:The instruction ran successfully");
        return new Result(ok[0], out);
    }

    /** Finds the closest loaded arg:scout (the "rover"). */
    private static Entity findRover(ServerLevel level) {
        Entity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof unknownsignal.arg.entity.ScoutEntity s && s.isAlive()) {
                double d = e.position().lengthSqr();
                if (d < bestDist) { bestDist = d; best = e; }
            }
        }
        return best;
    }

    /**
     * One-line rover status for the terminal page (no side effects, safe to call from HTTP
     * threads; reads sync flags only). Format mirrors RoverOps.status().
     */
    public static String roverStatusJson() {
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.overworld() == null) return "null";
        final String[] holder = {null};
        server.execute(() -> {
            Entity rover = findRover(server.overworld());
            if (rover == null) { holder[0] = "null"; return; }
            if (rover instanceof unknownsignal.arg.entity.ScoutEntity s) {
                var p = rover.position();
                String lens = switch (RoverOps.lensHint()) {
                    case 2 -> "THERMAL";
                    case 3 -> "UV";
                    default -> "NORMAL";
                };
                holder[0] = "{\"rover\":\"" + s.getName().getString() + "\""
                        + ",\"powered\":" + s.isPowered()
                        + ",\"x\":" + Math.round(p.x)
                        + ",\"y\":" + Math.round(p.y)
                        + ",\"z\":" + Math.round(p.z)
                        + ",\"heading\":" + Math.round(Mth.wrapDegrees(s.getYRot()))
                        + ",\"lens\":\"" + lens + "\""
                        + ",\"lensPitch\":" + Math.round(s.getXRot())
                        + "}";
            } else {
                holder[0] = "null";
            }
        });
        for (int i = 0; i < 50 && holder[0] == null; i++) {
            try { Thread.sleep(10); } catch (InterruptedException ignored) { break; }
        }
        return holder[0] == null ? "null" : holder[0];
    }

    private static final class List {
        private List() {}

        static java.util.List<String> of(String... items) {
            return java.util.Arrays.asList(items);
        }
    }
}