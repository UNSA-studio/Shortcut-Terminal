package unknownsignal.arg.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.fml.common.EventBusSubscriber;
import unknownsignal.arg.ArgMod;
import unknownsignal.arg.entity.ScoutEntity;

/**
 * In-vehicle first-person camera + "control panel" HUD for the ARG scout.
 *
 * <p>While the local player rides a {@link ScoutEntity} the player looks around freely (vanilla
 * camera ahead); the turret head follows the look direction (see {@link ScoutVisual}), and the
 * rider's eye sits at the turret pivot (see {@code ScoutEntity.positionRider}) so the view reads
 * as "being the camera head". Shift dismounts (vanilla).</p>
 */
@EventBusSubscriber(modid = ArgMod.MODID, value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class ArgCameraController {
    public static final ResourceLocation CONTROL_PANEL_LAYER =
            ResourceLocation.fromNamespaceAndPath(ArgMod.MODID, "control_panel");

    private ArgCameraController() {}

    /** True when the local player is driving a scout. */
    public static ScoutEntity currentScout() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !(p.getVehicle() instanceof ScoutEntity scout)) return null;
        return scout;
    }

    /** Slight FOV boost when driving, for a "cockpit" feel. */
    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) {
        if (currentScout() == null) return;
        event.setFOV(event.getFOV() + 4.0d);
    }

    /** Register the small "control panel" HUD drawn while driving. */
    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, CONTROL_PANEL_LAYER, (guiGraphics, deltaTracker) -> {
            ScoutEntity scout = currentScout();
            if (scout == null) return;
            Minecraft mc = Minecraft.getInstance();
            int w = guiGraphics.guiWidth();
            int h = guiGraphics.guiHeight();

            // Header
            guiGraphics.drawCenteredString(mc.font, "SCOUT CONTROL", w / 2, 14, 0x7CE8FF);
            guiGraphics.drawCenteredString(mc.font,
                    "HP " + (int) scout.getHealth() + " / " + (int) scout.getMaxHealth(),
                    w / 2, 26, 0xFFFFFF);
            guiGraphics.drawCenteredString(mc.font,
                    "Shift: exit    W/S: drive    A/D: steer    Look: aim turret",
                    w / 2, h - 40, 0xAAAAAA);
        });
    }
}