package unsa.st.com.event;
import unsa.st.com.config.STConfig;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import unsa.st.com.ShortcutTerminal;
import unsa.st.com.network.TriggerSyncPayload;


import java.util.Map;
import java.util.UUID;


public class PlayerJoinHandler {
    // 帕秋莉模组 ID 和我们的指南书 ID
    private static final String PATCHOULI_MOD_ID = "patchouli";
    private static final ResourceLocation OUR_BOOK_ID = ResourceLocation.fromNamespaceAndPath(ShortcutTerminal.MODID, "st_guide");
    private static final String BOOK_GIVEN_TAG = "shortcutterminal_book_given";

    // 定时同步相关
    // Server-thread tick timestamps; no background thread accesses players or config.
    private final java.util.Map<java.util.UUID, Long> lastSync = new java.util.HashMap<>();

    @SubscribeEvent
    public void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            // 1. 发放帕秋莉指南书（终身只发一本）
            giveGuideBook(player);

            if (player.getServer() != null && player.getServer().isDedicatedServer()) {
                lastSync.put(player.getUUID(), player.getServer().overworld().getGameTime());
            }
        }
    }

    @SubscribeEvent
    public void onPlayerLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        lastSync.remove(event.getEntity().getUUID());
    }

    /** World rules are read live, only on the authoritative dedicated-server thread. */
    @SubscribeEvent
    public void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        var server = event.getServer();
        if (!server.isDedicatedServer()) { lastSync.clear(); return; }
        long now = server.overworld().getGameTime();
        if (now % 20 != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            long previous = lastSync.computeIfAbsent(player.getUUID(), k -> now);
            if (!STConfig.server(STConfig.AUTO_SYNC)) { lastSync.put(player.getUUID(), now); continue; }
            long interval = 20L * STConfig.server(STConfig.SYNC_INTERVAL_SECONDS);
            if (now < previous || now - previous >= interval) {
                lastSync.put(player.getUUID(), now);
                PacketDistributor.sendToPlayer(player, new TriggerSyncPayload(true));
            }
        }
    }

    @SubscribeEvent
    public void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        lastSync.clear();
    }

    private void giveGuideBook(ServerPlayer player) {
        // 检测帕秋莉是否已加载
        if (!STConfig.server(STConfig.GIVE_GUIDE) || !ModList.get().isLoaded(PATCHOULI_MOD_ID)) return;

        // 如果玩家已经被标记过"已发放"，跳过
        if (hasReceivedBook(player)) return;

        // 检查玩家身上是否已经有一本我们的指南书
        boolean hasOurBookInInventory = player.getInventory().items.stream().anyMatch(stack -> {
            var tag = stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, 
                    net.minecraft.world.item.component.CustomData.EMPTY);
            return OUR_BOOK_ID.toString().equals(tag.copyTag().getString("patchouli:book"));
        });

        if (!hasOurBookInInventory) {
            // 通过反射安全获取 Patchouli 的书籍物品
            ItemStack book = getPatchouliBookSafely(OUR_BOOK_ID);
            if (!book.isEmpty()) {
                if (!player.getInventory().add(book)) {
                    player.drop(book, false);
                }
            }
        }

        // 标记玩家已领过书
        markBookReceived(player);
    }

    private boolean hasReceivedBook(ServerPlayer player) {
        return player.getPersistentData().contains(BOOK_GIVEN_TAG);
    }

    private void markBookReceived(ServerPlayer player) {
        player.getPersistentData().putBoolean(BOOK_GIVEN_TAG, true);
    }

    private ItemStack getPatchouliBookSafely(ResourceLocation bookId) {
        try {
            // Patchouli is a REQUIRED dependency (mods.toml) — call the real API directly,
            // no reflection (the reflection lookup previously threw NoSuchMethodException).
            ItemStack stack = vazkii.patchouli.api.PatchouliAPI.get().getBookStack(bookId);
            return stack == null ? ItemStack.EMPTY : stack;
        } catch (Throwable e) {
            ShortcutTerminal.LOGGER.error("Failed to create Patchouli book", e);
        }
        return ItemStack.EMPTY;
    }
}