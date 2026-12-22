package unknownsignal.arg.item;

import unknownsignal.arg.ArgBridge;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Terminal "radio" instruction: broadcast a numbers-station burst into chat. */
public final class NumbersRadioTerminal {
    private NumbersRadioTerminal() {}

    private static final String[] CALLSIGNS = {"CHARLIE", "ECHO", "UNIFORM", "OSCAR", "KILO", "SIERRA"};

    public static ArgBridge.Result broadcast() {
        var rnd = ThreadLocalRandom.current();
        String callsign = CALLSIGNS[rnd.nextInt(CALLSIGNS.length)];
        StringBuilder burst = new StringBuilder(callsign + " · ");
        for (int i = 0; i < 5; i++) {
            burst.append(String.format("%02d %02d", rnd.nextInt(100), rnd.nextInt(100)));
            if (i < 4) burst.append(" — ");
        }
        burst.append(" · OUT");
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return new ArgBridge.Result(false, List.of("ERR: no server is running"));
        server.getPlayerList().broadcastSystemMessage(
                net.minecraft.network.chat.Component.literal("📡 [TERMINAL] " + burst), false);
        return new ArgBridge.Result(true, List.of("[INTO]RADIO:burst broadcast — " + callsign));
    }
}