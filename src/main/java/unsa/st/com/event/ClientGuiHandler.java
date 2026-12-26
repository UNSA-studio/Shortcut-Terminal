package unsa.st.com.event;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import unsa.st.com.client.AssemblyBenchRenderer;
import unsa.st.com.client.AssemblyBenchScreen;
import unsa.st.com.client.LithographyMachineScreen;
import unsa.st.com.registry.ModBlockEntities;
public final class ClientGuiHandler {
    private ClientGuiHandler() {}
    public static void register(IEventBus bus, net.neoforged.fml.ModContainer container) {
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                (net.neoforged.neoforge.client.gui.IConfigScreenFactory) net.neoforged.neoforge.client.gui.ConfigurationScreen::new);
        bus.addListener(ClientGuiHandler::registerScreens);
        bus.addListener(ClientGuiHandler::registerBlockEntityRenderers);
    }
    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(unsa.st.com.system.STSystem.MENU.get(), unsa.st.com.client.StationScreen::new);
        event.register(ModBlockEntities.LITHOGRAPHY_MACHINE_MENU.get(), LithographyMachineScreen::new);
        event.register(ModBlockEntities.ASSEMBLY_BENCH_MENU.get(), AssemblyBenchScreen::new);
    }
    /** 组装台世界内 3D GLB 渲染（方块实体的 BlockEntityRenderer）。 */
    private static void registerBlockEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.ASSEMBLY_BENCH.get(), AssemblyBenchRenderer::new);
    }
}
