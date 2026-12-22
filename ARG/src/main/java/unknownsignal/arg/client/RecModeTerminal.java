package unknownsignal.arg.client;

import unknownsignal.arg.ArgBridge;

import java.util.List;

/**
 * Terminal bridge for the REC recorder ("rec on|off|status").
 *
 * <p>The recorder lives on the render thread; the terminal runs on HTTP threads, so the
 * toggle is marshalled onto the client thread via Minecraft.getInstance().execute().</p>
 */
public final class RecModeTerminal {
    private RecModeTerminal() {}

    public static ArgBridge.Result parse(String rest) {
        String[] out = {null};
        Runnable action;
        if (rest.startsWith("on")) {
            action = () -> {
                if (!RecMode.isOn()) RecMode.toggle();
                out[0] = "[INTO]REC:recording " + (RecMode.isOn() ? "STARTED (" + RecMode.encoderName() + ")" : "FAILED");
            };
        } else if (rest.startsWith("off") || rest.startsWith("stop")) {
            action = () -> {
                if (RecMode.isOn()) RecMode.toggle();
                out[0] = "[INTO]REC:recording STOPPED (file in gameDir/ARG)";
            };
        } else { // status
            action = () -> out[0] = "[INTO]REC:" + (RecMode.isOn()
                    ? "recording (" + RecMode.encoderName() + ")"
                    : "idle");
        }
        // REC runs on the render thread — hop over there and wait briefly for the result
        Runnable wrapped = action;
        final Object lock = new Object();
        net.minecraft.client.Minecraft.getInstance().execute(() -> {
            wrapped.run();
            synchronized (lock) { lock.notifyAll(); }
        });
        synchronized (lock) {
            try { lock.wait(3000); } catch (InterruptedException ignored) { }
        }
        if (out[0] == null) {
            return new ArgBridge.Result(false, List.of("ERR: client did not answer (single player only)"));
        }
        return new ArgBridge.Result(true, List.of(out[0]));
    }
}