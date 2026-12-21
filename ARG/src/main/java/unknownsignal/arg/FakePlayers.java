package unknownsignal.arg;

import com.mojang.authlib.GameProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;

/**
 * Fake players ("fp" terminal instruction).
 *
 * <p>How NPC mods make a fake player show up — reproduced with the vanilla packet channel:</p>
 * <ol>
 *   <li><b>Tab list entry</b>: send {@link ClientboundPlayerInfoUpdatePacket} with
 *   {@code ADD_PLAYER} + {@code UPDATE_LISTED} carrying a {@link GameProfile} that does NOT
 *   need a real account (skin falls back to default if the name is unknown).</li>
 *   <li><b>Entity</b>: with {@code ey:YES} also spawn a real {@link ServerPlayer} and broadcast
 *   {@link ClientboundAddEntityPacket} (vanilla wraps it in a bundle with the list packet),
 *   so the client creates a RemotePlayer with the profile above.</li>
 *   <li><b>Removal</b>: {@link ClientboundPlayerInfoRemovePacket} for list entries; despawn +
 *   remove packet for entities.</li>
 * </ol>
 *
 * <p><b>Skin policy:</b> the UUID is a synthetic v3-style name-UUID ({@code nameUUIDFromBytes},
 * namespaced by "arg-fake:"). Session-server skin lookup is keyed by UUID, and a synthetic UUID
 * never matches a real account — so even a name colliding with a real player still renders the
 * VANILLA DEFAULT skin. To give fakes a custom skin, set {@code skin} in config/arg-common.toml.
 * (Client support for that override lives in FakeSkinLayer; empty config = vanilla default.)</p>
 *
 * <p>Terminal grammar:
 * {@code fp nm:<name> ey:NO|YES [elt:<n>s|m]}</p>
 */
public final class FakePlayers {
    private FakePlayers() {}

    /** One spawned fake player: list-only or full entity. */
    public static final class Fake {
        public final UUID id;
        public final String name;
        public final boolean entity;
        public ServerPlayer player; // null for list-only
        public int ticksLeft;       // -1 = forever

        public Fake(UUID id, String name, boolean entity, int ticksLeft) {
            this.id = id;
            this.name = name;
            this.entity = entity;
            this.ticksLeft = ticksLeft;
        }
    }

    private static final Map<UUID, Fake> ACTIVE = new HashMap<>();

    public static Map<UUID, Fake> active() {
        return ACTIVE;
    }

    /**
     * Spawns a fake player.
     *
     * @param name      profile name (does not need to be a real account)
     * @param entity    true = spawn a visible entity, false = tab list entry only
     * @param lifetime  ticks to live (-1 = forever)
     */
    public static List<String> spawn(MinecraftServer server, String name, boolean entity, int lifetime) {
        ServerLevel level = server.overworld();
        if (level == null) return List.of("ERR: no overworld");
        List<String> out = new ArrayList<>();
        var spawnPos = level.getSharedSpawnPos();
        double x = spawnPos.getX() + 0.5 + (level.random.nextFloat() - 0.5F) * 4.0;
        double y = spawnPos.getY() + 1;
        double z = spawnPos.getZ() + 0.5 + (level.random.nextFloat() - 0.5F) * 4.0;

        UUID id = UUID.nameUUIDFromBytes(("arg-fake:" + name).getBytes());
        Fake fake = new Fake(id, name, entity, lifetime);

        GameProfile profile = new GameProfile(id, name);
        // 1.21.1: ServerPlayer(MinecraftServer, ServerLevel, GameProfile, ClientInformation)
        ServerPlayer player = new ServerPlayer(server, level, profile,
                net.minecraft.server.level.ClientInformation.createDefault());
        player.moveTo(x, y, z, level.random.nextFloat() * 360.0F, 0.0F);
        player.setHealth(20.0F);
        fake.player = entity ? player : null;

        if (entity) {
            // vanilla login path: PlayerList.addNewPlayer broadcasts the ADD_PLAYER list entry
            // AND the entity spawn bundle — the exact packets NPC mods rely on.
            player.unRide();
            level.addNewPlayer(player);
        } else {
            // list-only: the packet constructor takes a Collection<ServerPlayer> and builds the
            // ADD_PLAYER + UPDATE_LISTED entries from the player's profile.
            server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(
                    java.util.EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER,
                            ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LISTED),
                    List.of(player)));
        }

        ACTIVE.put(fake.id, fake);
        out.add("[INTO]FP:fake player '" + name + "' "
                + (entity ? "materialized" : "listed (no entity)")
                + (lifetime > 0 ? " for " + (lifetime >= 20 ? (lifetime / 20) + "s" : lifetime + "t") : " indefinitely"));
        return out;
    }

    /** Removes one fake (by uuid). Returns false when unknown. */
    public static boolean remove(MinecraftServer server, UUID id) {
        Fake fake = ACTIVE.remove(id);
        if (fake == null) return false;
        if (fake.player != null) {
            fake.player.discard();
            server.getPlayerList().broadcastAll(
                    new net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket(fake.player.getId()));
        }
        server.getPlayerList().broadcastAll(
                new ClientboundPlayerInfoRemovePacket(List.of(fake.id)));
        return true;
    }

    /** True when the uuid belongs to one of ours (synthetic arg-fake namespace). */
    public static boolean isFake(UUID uuid) {
        return ACTIVE.containsKey(uuid);
    }

    /** Tick upkeep: lifetimes (elt). Called from ArgEvents every server tick. */
    public static void tick(MinecraftServer server) {
        if (ACTIVE.isEmpty()) return;
        List<UUID> expired = null;
        for (Fake f : ACTIVE.values()) {
            if (f.ticksLeft > 0 && --f.ticksLeft == 0) {
                if (expired == null) expired = new ArrayList<>();
                expired.add(f.id);
            }
        }
        if (expired != null) for (UUID id : expired) remove(server, id);
    }

    /** Clear everything (server stopping / terminal cleanup). */
    public static void clearAll(MinecraftServer server) {
        for (UUID id : List.copyOf(ACTIVE.keySet())) remove(server, id);
    }

    /**
     * Parses and runs an fp instruction:
     * {@code nm:<name> ey:NO|YES [elt:<n>s|m]}
     *
     * <p>elt units: "30s" = 30 seconds, "2m" = 2 minutes; bare "100" = 100 ticks. Absent = forever.</p>
     */
    public static ArgBridge.Result parse(String rest) {
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return new ArgBridge.Result(false, List.of("ERR: no server is running"));
        String name = null;
        boolean entity = false;
        int lifetime = -1;
        for (String tok : rest.split("\\s+")) {
            if (tok.startsWith("nm:")) {
                name = tok.substring(3).trim();
            } else if (tok.startsWith("ey:")) {
                String v = tok.substring(3).trim();
                entity = v.equalsIgnoreCase("YES") || v.equalsIgnoreCase("Y") || v.equals("1");
            } else if (tok.startsWith("elt:")) {
                String v = tok.substring(4).trim().toLowerCase();
                try {
                    if (v.endsWith("s")) lifetime = (int) (Double.parseDouble(v.substring(0, v.length() - 1)) * 20.0);
                    else if (v.endsWith("m")) lifetime = (int) (Double.parseDouble(v.substring(0, v.length() - 1)) * 1200.0);
                    else lifetime = Integer.parseInt(v);
                } catch (NumberFormatException e) {
                    return new ArgBridge.Result(false, List.of("ERR: elt must be like 30s, 2m or 100"));
                }
            }
        }
        if (name == null || name.isEmpty()) {
            return new ArgBridge.Result(false, List.of("ERR: fp needs nm:<name> — fp nm:Alex ey:YES elt:30s"));
        }
        if (name.length() > 16) {
            return new ArgBridge.Result(false, List.of("ERR: name longer than 16 chars (vanilla profile limit)"));
        }
        var lines = spawn(server, name, entity, lifetime);
        return new ArgBridge.Result(true, lines);
    }

}