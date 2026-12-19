package unknownsignal.arg;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * ARG — a small client-focused mod.
 *
 * <p>Features: a LAN HTTP server ({@code /arg start}) and a scout entity whose 3D body is a GLB
 * rendered by the GemRender library (declared dependency).</p>
 */
@Mod(ArgMod.MODID)
public final class ArgMod {
    public static final String MODID = "arg";
    public static final Logger LOGGER = LoggerFactory.getLogger("ARG");

    public ArgMod(IEventBus modEventBus) {
        ArgRegistries.register(modEventBus);
        ArgCreativeTabs.register(modEventBus);
    }
}