package unknownsignal.arg;

import net.neoforged.fml.common.Mod;

/**
 * ARG — a tiny local network HTTP server for Minecraft.
 *
 * <p>Feature scope: a player opens a LAN HTTP server on their own machine, and a device on the
 * same network can visit the example page it serves at {@code http://<host>:<port>/}.</p>
 */
@Mod("arg")
public final class ArgMod {
    public static final String MODID = "arg";

    public ArgMod() {
        // nothing heavy here: the HTTP server is started/stopped by the client command
    }
}
