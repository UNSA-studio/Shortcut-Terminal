package unknownsignal.arg;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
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
    public ArgMod(IEventBus modEventBus, ModContainer container) {
        ArgRegistries.register(modEventBus);
ArgCreativeTabs.register(modEventBus);
        ArgConfig.register(container);
        // ModConfigEvent is an IModBusEvent: it MUST be registered on the mod bus,
        // not NeoForge.EVENT_BUS (registering it there crashes the mod constructor).
        modEventBus.register(ArgConfig.class);
        // game-bus listener (server tick drives the fp elt countdown); registered manually so
        // it works on any dist without @EventBusSubscriber Dist filtering pitfalls.
        NeoForge.EVENT_BUS.register(ArgServerEvents.class);
    }

    /** Server-side game-bus events (common dist). */
    public static final class ArgServerEvents {
        @SubscribeEvent
        public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Pre event) {
            FakePlayers.tick(event.getServer());
        }
    }
}