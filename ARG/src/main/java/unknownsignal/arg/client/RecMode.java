package unknownsignal.arg.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import unknownsignal.arg.ArgMod;

/**
 * REC screen-record mode (clean cockpit footage without HUD clutter).
 *
 * <ul>
 *   <li><b>K (default)</b> toggles REC mode.</li>
 *   <li>While on, every vanilla HUD layer is hidden — hotbar, health, food, XP, crosshair,
 *   chat, scoreboard, boss bars, effects icons — a clean frame.</li>
 *   <li>The pause menu (Escape) is swallowed while REC is armed so nothing breaks the take;
 *   the game keeps running underneath (single-player pause is skipped because a screen open
 *   is what normally triggers it).</li>
 *   <li>A minimal blinking REC dot stays so you know it is armed.</li>
 * </ul>
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = ArgMod.MODID,
        value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class RecMode {
    private RecMode() {}

    public static final KeyMapping KEY_REC = new KeyMapping(
            "key.arg.rec",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_K,
            "key.categories.arg");

    private static boolean recOn = false;

    public static boolean isOn() {
        return recOn;
    }

    public static void toggle() {
        recOn = !recOn;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (KEY_REC.consumeClick()) toggle();
    }

    /** Hides EVERY vanilla HUD layer while recording. */
    @SubscribeEvent
    public static void onHideHud(RenderGuiLayerEvent.Pre event) {
        if (!recOn) return;
        event.setCanceled(true);
    }

    /** Swallows the pause menu and inventory so the take is never interrupted. */
    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (!recOn) return;
        if (event.getScreen() instanceof net.minecraft.client.gui.screens.PauseScreen
                || event.getScreen() instanceof net.minecraft.client.gui.screens.InventoryScreen) {
            event.setCanceled(true);
        }
    }

    /** Minimal REC dot, drawn above the (hidden) HUD stack. */
    @SubscribeEvent
    public static void onRegisterGuiLayers(net.neoforged.neoforge.client.event.RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CHAT,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "rec_dot"),
                (gg, delta) -> {
                    if (!recOn) return;
                    var mc = Minecraft.getInstance();
                    boolean blink = mc.level != null && (mc.level.getGameTime() / 10) % 2 == 0;
                    int red = blink ? 0xFFFF2A2A : 0x88AA0000;
                    gg.fill(8, 8, 16, 16, red);
                });
    }
}