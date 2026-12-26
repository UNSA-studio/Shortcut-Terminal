package unsa.st.com;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;
import unsa.st.com.command.ModCommands;
import unsa.st.com.event.ClientEventHandler;
import unsa.st.com.event.PlayerJoinHandler;
import unsa.st.com.registry.ModItems;
import unsa.st.com.registry.ModBlocks;
import unsa.st.com.registry.ModBlockEntities;
import unsa.st.com.registry.ModCreativeTabs;
import unsa.st.com.plugin.BinaryPluginManager;
import unsa.st.com.util.OfflineTeleportManager;
import unsa.st.com.network.ModNetwork;
import unsa.st.com.network.ModPackets;
import unsa.st.com.remote.RemoteControlManager;
import unsa.st.com.terminal.TerminalIdManager;

@Mod(ShortcutTerminal.MODID)
public class ShortcutTerminal {
    public static final String MODID = "shortcutterminal";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ShortcutTerminal(IEventBus modEventBus, net.neoforged.fml.ModContainer container) {
        unsa.st.com.config.STConfig.register(container);
        LOGGER.info("Shortcut Terminal Mod initializing...");

        ModItems.ITEMS.register(modEventBus);
        unsa.st.com.system.STSystem.register(modEventBus);
        ModBlocks.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        
        // —— dist 安全：以下初始化全部只用服务端/common API，专用服务器可安全执行 ——
        BinaryPluginManager.init();
        OfflineTeleportManager.init();
        RemoteControlManager.init();
        TerminalIdManager.init();

        // 客户端专属初始化必须放在 dist 检查里（专用服务器不得加载 net.minecraft.client.*）
        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT) {
            unsa.st.com.event.ClientGuiHandler.register(modEventBus, container);
            LOGGER.info("Shortcut Terminal: client dist detected, client-only systems enabled");
        } else {
            LOGGER.info("Shortcut Terminal: dedicated server dist, client-only systems skipped");
        }

        NeoForge.EVENT_BUS.register(this);
        NeoForge.EVENT_BUS.register(new PlayerJoinHandler());
        NeoForge.EVENT_BUS.register(new OfflineTeleportManager());
        NeoForge.EVENT_BUS.register(ModCommands.class);
        modEventBus.register(ModNetwork.class);
        modEventBus.register(ModPackets.class);
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        ModCommands.register(event.getDispatcher());
        LOGGER.info("Shortcut Terminal commands registered");
    }
}
