package unsa.st.com.config;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
public final class STConfig {
    private STConfig() {}
    private static final ModConfigSpec.Builder CLIENT_BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec.IntValue PANEL_WIDTH = CLIENT_BUILDER.translation("config.shortcutterminal.appearance").push("appearance").comment("保存后生效；尺寸下次打开终端生效。颜色是 RGB 十进制值，不修改专属色码输出。不透明度 0 透明/255 不透明。 默认：600。").translation("config.shortcutterminal.appearance.panelWidth").defineInRange("panelWidth", 600, 120, 4096);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue PANEL_HEIGHT = CLIENT_BUILDER.translation("config.shortcutterminal.appearance").push("appearance").comment("保存后生效；尺寸下次打开终端生效。颜色是 RGB 十进制值，不修改专属色码输出。不透明度 0 透明/255 不透明。 默认：340。").translation("config.shortcutterminal.appearance.panelHeight").defineInRange("panelHeight", 340, 100, 2160);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue LINE_GAP = CLIENT_BUILDER.translation("config.shortcutterminal.appearance").push("appearance").comment("保存后生效；尺寸下次打开终端生效。颜色是 RGB 十进制值，不修改专属色码输出。不透明度 0 透明/255 不透明。 默认：1。").translation("config.shortcutterminal.appearance.lineGap").defineInRange("lineGap", 1, 0, 8);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue SCROLL_PIXELS = CLIENT_BUILDER.translation("config.shortcutterminal.appearance").push("appearance").comment("保存后生效；尺寸下次打开终端生效。颜色是 RGB 十进制值，不修改专属色码输出。不透明度 0 透明/255 不透明。 默认：30。").translation("config.shortcutterminal.appearance.scrollPixels").defineInRange("scrollPixels", 30, 1, 200);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue BACKGROUND_ALPHA = CLIENT_BUILDER.translation("config.shortcutterminal.appearance").push("appearance").comment("保存后生效；尺寸下次打开终端生效。颜色是 RGB 十进制值，不修改专属色码输出。不透明度 0 透明/255 不透明。 默认：255。").translation("config.shortcutterminal.appearance.backgroundAlpha").defineInRange("backgroundAlpha", 255, 0, 255);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue DIM_ALPHA = CLIENT_BUILDER.translation("config.shortcutterminal.appearance").push("appearance").comment("保存后生效；尺寸下次打开终端生效。颜色是 RGB 十进制值，不修改专属色码输出。不透明度 0 透明/255 不透明。 默认：136。").translation("config.shortcutterminal.appearance.dimAlpha").defineInRange("dimAlpha", 136, 0, 255);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue TEXT_COLOR = CLIENT_BUILDER.translation("config.shortcutterminal.appearance").push("appearance").comment("保存后生效；尺寸下次打开终端生效。颜色是 RGB 十进制值，不修改专属色码输出。不透明度 0 透明/255 不透明。 默认：7855513。").translation("config.shortcutterminal.appearance.textColor").defineInRange("textColor", 7855513, 0, 16777215);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue INPUT_COLOR = CLIENT_BUILDER.translation("config.shortcutterminal.appearance").push("appearance").comment("保存后生效；尺寸下次打开终端生效。颜色是 RGB 十进制值，不修改专属色码输出。不透明度 0 透明/255 不透明。 默认：8973994。").translation("config.shortcutterminal.appearance.inputColor").defineInRange("inputColor", 8973994, 0, 16777215);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue HEADER_COLOR = CLIENT_BUILDER.translation("config.shortcutterminal.appearance").push("appearance").comment("保存后生效；尺寸下次打开终端生效。颜色是 RGB 十进制值，不修改专属色码输出。不透明度 0 透明/255 不透明。 默认：10070715。").translation("config.shortcutterminal.appearance.headerColor").defineInRange("headerColor", 10070715, 0, 16777215);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue MUTED_COLOR = CLIENT_BUILDER.translation("config.shortcutterminal.appearance").push("appearance").comment("保存后生效；尺寸下次打开终端生效。颜色是 RGB 十进制值，不修改专属色码输出。不透明度 0 透明/255 不透明。 默认：10070715。").translation("config.shortcutterminal.appearance.mutedColor").defineInRange("mutedColor", 10070715, 0, 16777215);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.BooleanValue FOLLOW_OUTPUT = CLIENT_BUILDER.translation("config.shortcutterminal.terminal").push("terminal").comment("仅影响本地显示与操作。开机动画在新会话生效；间隔倍率越小越快；历史上限 0 不额外限制。 默认：true。").translation("config.shortcutterminal.terminal.followOutput").define("followOutput", true);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.BooleanValue SHOW_STATUS = CLIENT_BUILDER.translation("config.shortcutterminal.terminal").push("terminal").comment("仅影响本地显示与操作。开机动画在新会话生效；间隔倍率越小越快；历史上限 0 不额外限制。 默认：true。").translation("config.shortcutterminal.terminal.showStatus").define("showStatus", true);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.BooleanValue BOOT_ANIMATION = CLIENT_BUILDER.translation("config.shortcutterminal.terminal").push("terminal").comment("仅影响本地显示与操作。开机动画在新会话生效；间隔倍率越小越快；历史上限 0 不额外限制。 默认：true。").translation("config.shortcutterminal.terminal.bootAnimation").define("bootAnimation", true);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.DoubleValue BOOT_DELAY_MULTIPLIER = CLIENT_BUILDER.translation("config.shortcutterminal.terminal").push("terminal").comment("仅影响本地显示与操作。开机动画在新会话生效；间隔倍率越小越快；历史上限 0 不额外限制。 默认：1.0。").translation("config.shortcutterminal.terminal.bootDelayMultiplier").defineInRange("bootDelayMultiplier", 1.0, 0.1, 10.0);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue HISTORY_LIMIT = CLIENT_BUILDER.translation("config.shortcutterminal.terminal").push("terminal").comment("仅影响本地显示与操作。开机动画在新会话生效；间隔倍率越小越快；历史上限 0 不额外限制。 默认：256。").translation("config.shortcutterminal.terminal.historyLimit").defineInRange("historyLimit", 256, 0, 100000);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.BooleanValue SAVE_SESSIONS = CLIENT_BUILDER.translation("config.shortcutterminal.sessions").push("sessions").comment("保存对下次保存生效；恢复对下次登录/启动读取生效。不删除旧文件，不清空当前内存中的会话。 默认：true。").translation("config.shortcutterminal.sessions.saveSessions").define("saveSessions", true);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.BooleanValue RESTORE_SESSIONS = CLIENT_BUILDER.translation("config.shortcutterminal.sessions").push("sessions").comment("保存对下次保存生效；恢复对下次登录/启动读取生效。不删除旧文件，不清空当前内存中的会话。 默认：true。").translation("config.shortcutterminal.sessions.restoreSessions").define("restoreSessions", true);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.BooleanValue SYNC_MESSAGES = CLIENT_BUILDER.translation("config.shortcutterminal.notifications").push("notifications").comment("只控制提示，不关闭功能；同步在单人/内置服务端始终不可用。 默认：true。").translation("config.shortcutterminal.notifications.syncMessages").define("syncMessages", true);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec.BooleanValue SCREENSHOT_MESSAGES = CLIENT_BUILDER.translation("config.shortcutterminal.notifications").push("notifications").comment("只控制提示，不关闭功能；同步在单人/内置服务端始终不可用。 默认：true。").translation("config.shortcutterminal.notifications.screenshotMessages").define("screenshotMessages", true);
    static { CLIENT_BUILDER.pop(); }
    public static final ModConfigSpec CLIENT_SPEC = CLIENT_BUILDER.build();
    private static final ModConfigSpec.Builder SERVER_BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec.IntValue BARE_CHARS_PER_SECOND = SERVER_BUILDER.translation("config.shortcutterminal.compute").push("compute").comment("服务器决定并同步客户端；只调整 STOS 模拟硬件，不绕过 OP/系统安全权限。高阶门槛不会低于前一档。 默认：4。").translation("config.shortcutterminal.compute.bareCharsPerSecond").defineInRange("bareCharsPerSecond", 4, 1, 4096);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue L1_CHARS_PER_SECOND = SERVER_BUILDER.translation("config.shortcutterminal.compute").push("compute").comment("服务器决定并同步客户端；只调整 STOS 模拟硬件，不绕过 OP/系统安全权限。高阶门槛不会低于前一档。 默认：16。").translation("config.shortcutterminal.compute.l1CharsPerSecond").defineInRange("l1CharsPerSecond", 16, 1, 65536);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue MAX_OUTPUT_DELAY_MS = SERVER_BUILDER.translation("config.shortcutterminal.compute").push("compute").comment("服务器决定并同步客户端；只调整 STOS 模拟硬件，不绕过 OP/系统安全权限。高阶门槛不会低于前一档。 默认：4000。").translation("config.shortcutterminal.compute.maxOutputDelayMs").defineInRange("maxOutputDelayMs", 4000, 0, 60000);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue GATE_COOLDOWN_MS = SERVER_BUILDER.translation("config.shortcutterminal.compute").push("compute").comment("服务器决定并同步客户端；只调整 STOS 模拟硬件，不绕过 OP/系统安全权限。高阶门槛不会低于前一档。 默认：3000。").translation("config.shortcutterminal.compute.gateCooldownMs").defineInRange("gateCooldownMs", 3000, 0, 60000);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue PANIC_PERCENT = SERVER_BUILDER.translation("config.shortcutterminal.compute").push("compute").comment("服务器决定并同步客户端；只调整 STOS 模拟硬件，不绕过 OP/系统安全权限。高阶门槛不会低于前一档。 默认：12。").translation("config.shortcutterminal.compute.panicPercent").defineInRange("panicPercent", 12, 0, 100);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue TIER1_LEVEL = SERVER_BUILDER.translation("config.shortcutterminal.compute").push("compute").comment("服务器决定并同步客户端；只调整 STOS 模拟硬件，不绕过 OP/系统安全权限。高阶门槛不会低于前一档。 默认：1。").translation("config.shortcutterminal.compute.tier1Level").defineInRange("tier1Level", 1, 0, 9);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue TIER2_LEVEL = SERVER_BUILDER.translation("config.shortcutterminal.compute").push("compute").comment("服务器决定并同步客户端；只调整 STOS 模拟硬件，不绕过 OP/系统安全权限。高阶门槛不会低于前一档。 默认：4。").translation("config.shortcutterminal.compute.tier2Level").defineInRange("tier2Level", 4, 0, 9);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue TIER3_LEVEL = SERVER_BUILDER.translation("config.shortcutterminal.compute").push("compute").comment("服务器决定并同步客户端；只调整 STOS 模拟硬件，不绕过 OP/系统安全权限。高阶门槛不会低于前一档。 默认：7。").translation("config.shortcutterminal.compute.tier3Level").defineInRange("tier3Level", 7, 0, 9);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue ADDON_LEVEL = SERVER_BUILDER.translation("config.shortcutterminal.compute").push("compute").comment("服务器决定并同步客户端；只调整 STOS 模拟硬件，不绕过 OP/系统安全权限。高阶门槛不会低于前一档。 默认：1。").translation("config.shortcutterminal.compute.addonLevel").defineInRange("addonLevel", 1, 0, 9);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue BARE_SCROLLBACK = SERVER_BUILDER.translation("config.shortcutterminal.memory").push("memory").comment("STOS 虚拟内存，不是 Minecraft 真实内存。下次输出/新建窗口按新值判断，已有窗口不会被强制关闭。 默认：200。").translation("config.shortcutterminal.memory.bareScrollback").defineInRange("bareScrollback", 200, 32, 1048576);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue RAM1_SCROLLBACK = SERVER_BUILDER.translation("config.shortcutterminal.memory").push("memory").comment("STOS 虚拟内存，不是 Minecraft 真实内存。下次输出/新建窗口按新值判断，已有窗口不会被强制关闭。 默认：512。").translation("config.shortcutterminal.memory.ram1Scrollback").defineInRange("ram1Scrollback", 512, 32, 1048576);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue RAM4_SCROLLBACK = SERVER_BUILDER.translation("config.shortcutterminal.memory").push("memory").comment("STOS 虚拟内存，不是 Minecraft 真实内存。下次输出/新建窗口按新值判断，已有窗口不会被强制关闭。 默认：2048。").translation("config.shortcutterminal.memory.ram4Scrollback").defineInRange("ram4Scrollback", 2048, 32, 1048576);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue RAM16_SCROLLBACK = SERVER_BUILDER.translation("config.shortcutterminal.memory").push("memory").comment("STOS 虚拟内存，不是 Minecraft 真实内存。下次输出/新建窗口按新值判断，已有窗口不会被强制关闭。 默认：8192。").translation("config.shortcutterminal.memory.ram16Scrollback").defineInRange("ram16Scrollback", 8192, 32, 1048576);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue RAM64_SCROLLBACK = SERVER_BUILDER.translation("config.shortcutterminal.memory").push("memory").comment("STOS 虚拟内存，不是 Minecraft 真实内存。下次输出/新建窗口按新值判断，已有窗口不会被强制关闭。 默认：32768。").translation("config.shortcutterminal.memory.ram64Scrollback").defineInRange("ram64Scrollback", 32768, 32, 1048576);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue RAM256_SCROLLBACK = SERVER_BUILDER.translation("config.shortcutterminal.memory").push("memory").comment("STOS 虚拟内存，不是 Minecraft 真实内存。下次输出/新建窗口按新值判断，已有窗口不会被强制关闭。 默认：131072。").translation("config.shortcutterminal.memory.ram256Scrollback").defineInRange("ram256Scrollback", 131072, 32, 1048576);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue WINDOW_OVERHEAD = SERVER_BUILDER.translation("config.shortcutterminal.memory").push("memory").comment("STOS 虚拟内存，不是 Minecraft 真实内存。下次输出/新建窗口按新值判断，已有窗口不会被强制关闭。 默认：10。").translation("config.shortcutterminal.memory.windowOverhead").defineInRange("windowOverhead", 10, 1, 4096);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue RAM_PRESSURE_PERCENT = SERVER_BUILDER.translation("config.shortcutterminal.memory").push("memory").comment("STOS 虚拟内存，不是 Minecraft 真实内存。下次输出/新建窗口按新值判断，已有窗口不会被强制关闭。 默认：80。").translation("config.shortcutterminal.memory.ramPressurePercent").defineInRange("ramPressurePercent", 80, 1, 100);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue BARE_QUOTA_CHARS = SERVER_BUILDER.translation("config.shortcutterminal.storage").push("storage").comment("只作用于 STOS 文本存储，调低不删除旧文件，只限制后续写入。 默认：4096。").translation("config.shortcutterminal.storage.bareQuotaChars").defineInRange("bareQuotaChars", 4096, 128, 16777216);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue CHARS_PER_SSD_GB = SERVER_BUILDER.translation("config.shortcutterminal.storage").push("storage").comment("只作用于 STOS 文本存储，调低不删除旧文件，只限制后续写入。 默认：1024。").translation("config.shortcutterminal.storage.charsPerSsdGb").defineInRange("charsPerSsdGb", 1024, 1, 1048576);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue PROCESS_TICKS = SERVER_BUILDER.translation("config.shortcutterminal.manufacturing").push("manufacturing").comment("20 tick 约一秒；新线圈按新批次，旧燃料不改。产量最多 64；失败保底 L1，L1 固定 100% 良品率。 默认：400。").translation("config.shortcutterminal.manufacturing.processTicks").defineInRange("processTicks", 400, 1, 30000);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue COIL_BATCHES = SERVER_BUILDER.translation("config.shortcutterminal.manufacturing").push("manufacturing").comment("20 tick 约一秒；新线圈按新批次，旧燃料不改。产量最多 64；失败保底 L1，L1 固定 100% 良品率。 默认：2。").translation("config.shortcutterminal.manufacturing.coilBatches").defineInRange("coilBatches", 2, 1, 64);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue BATCH_SIZE = SERVER_BUILDER.translation("config.shortcutterminal.manufacturing").push("manufacturing").comment("20 tick 约一秒；新线圈按新批次，旧燃料不改。产量最多 64；失败保底 L1，L1 固定 100% 良品率。 默认：10。").translation("config.shortcutterminal.manufacturing.batchSize").defineInRange("batchSize", 10, 1, 64);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue ONE_LEVEL_DOWNGRADE_PERCENT = SERVER_BUILDER.translation("config.shortcutterminal.manufacturing").push("manufacturing").comment("20 tick 约一秒；新线圈按新批次，旧燃料不改。产量最多 64；失败保底 L1，L1 固定 100% 良品率。 默认：70。").translation("config.shortcutterminal.manufacturing.oneLevelDowngradePercent").defineInRange("oneLevelDowngradePercent", 70, 0, 100);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.BooleanValue AUTO_SYNC = SERVER_BUILDER.translation("config.shortcutterminal.multiplayer").push("multiplayer").comment("仅专用服务器；单人和内置服务端始终禁用。下次调度检查生效，最短 30 秒。 默认：true。").translation("config.shortcutterminal.multiplayer.autoSync").define("autoSync", true);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue SYNC_INTERVAL_SECONDS = SERVER_BUILDER.translation("config.shortcutterminal.multiplayer").push("multiplayer").comment("仅专用服务器；单人和内置服务端始终禁用。下次调度检查生效，最短 30 秒。 默认：300。").translation("config.shortcutterminal.multiplayer.syncIntervalSeconds").defineInRange("syncIntervalSeconds", 300, 30, 86400);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.BooleanValue GIVE_GUIDE = SERVER_BUILDER.translation("config.shortcutterminal.guide").push("guide").comment("每位玩家仍只发一次，不删除旧书和已发放标记。 默认：true。").translation("config.shortcutterminal.guide.giveGuide").define("giveGuide", true);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue YIELD_L2 = SERVER_BUILDER.translation("config.shortcutterminal.manufacturing").push("manufacturing").comment("20 tick 约一秒；新线圈按新批次，旧燃料不改。产量最多 64；失败保底 L1，L1 固定 100% 良品率。 默认：92。").translation("config.shortcutterminal.manufacturing.yieldL2").defineInRange("yieldL2", 92, 0, 100);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue YIELD_L3 = SERVER_BUILDER.translation("config.shortcutterminal.manufacturing").push("manufacturing").comment("20 tick 约一秒；新线圈按新批次，旧燃料不改。产量最多 64；失败保底 L1，L1 固定 100% 良品率。 默认：86。").translation("config.shortcutterminal.manufacturing.yieldL3").defineInRange("yieldL3", 86, 0, 100);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue YIELD_L4 = SERVER_BUILDER.translation("config.shortcutterminal.manufacturing").push("manufacturing").comment("20 tick 约一秒；新线圈按新批次，旧燃料不改。产量最多 64；失败保底 L1，L1 固定 100% 良品率。 默认：80。").translation("config.shortcutterminal.manufacturing.yieldL4").defineInRange("yieldL4", 80, 0, 100);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue YIELD_L5 = SERVER_BUILDER.translation("config.shortcutterminal.manufacturing").push("manufacturing").comment("20 tick 约一秒；新线圈按新批次，旧燃料不改。产量最多 64；失败保底 L1，L1 固定 100% 良品率。 默认：72。").translation("config.shortcutterminal.manufacturing.yieldL5").defineInRange("yieldL5", 72, 0, 100);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue YIELD_L6 = SERVER_BUILDER.translation("config.shortcutterminal.manufacturing").push("manufacturing").comment("20 tick 约一秒；新线圈按新批次，旧燃料不改。产量最多 64；失败保底 L1，L1 固定 100% 良品率。 默认：62。").translation("config.shortcutterminal.manufacturing.yieldL6").defineInRange("yieldL6", 62, 0, 100);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue YIELD_L7 = SERVER_BUILDER.translation("config.shortcutterminal.manufacturing").push("manufacturing").comment("20 tick 约一秒；新线圈按新批次，旧燃料不改。产量最多 64；失败保底 L1，L1 固定 100% 良品率。 默认：50。").translation("config.shortcutterminal.manufacturing.yieldL7").defineInRange("yieldL7", 50, 0, 100);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue YIELD_L8 = SERVER_BUILDER.translation("config.shortcutterminal.manufacturing").push("manufacturing").comment("20 tick 约一秒；新线圈按新批次，旧燃料不改。产量最多 64；失败保底 L1，L1 固定 100% 良品率。 默认：36。").translation("config.shortcutterminal.manufacturing.yieldL8").defineInRange("yieldL8", 36, 0, 100);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue YIELD_L9 = SERVER_BUILDER.translation("config.shortcutterminal.manufacturing").push("manufacturing").comment("20 tick 约一秒；新线圈按新批次，旧燃料不改。产量最多 64；失败保底 L1，L1 固定 100% 良品率。 默认：22。").translation("config.shortcutterminal.manufacturing.yieldL9").defineInRange("yieldL9", 22, 0, 100);
    static { SERVER_BUILDER.pop(); }
    public static final ModConfigSpec SERVER_SPEC = SERVER_BUILDER.build();
    private static final ModConfigSpec.Builder COMMON_BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec.IntValue PKG_INDEX_CONNECT_MS = COMMON_BUILDER.translation("config.shortcutterminal.network").push("network").comment("本机网络参数，下一次请求生效，不改变下载来源和安装权限。 默认：8000。").translation("config.shortcutterminal.network.pkgIndexConnectMs").defineInRange("pkgIndexConnectMs", 8000, 1000, 300000);
    static { COMMON_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue PKG_INDEX_READ_MS = COMMON_BUILDER.translation("config.shortcutterminal.network").push("network").comment("本机网络参数，下一次请求生效，不改变下载来源和安装权限。 默认：15000。").translation("config.shortcutterminal.network.pkgIndexReadMs").defineInRange("pkgIndexReadMs", 15000, 1000, 300000);
    static { COMMON_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue PKG_DOWNLOAD_CONNECT_MS = COMMON_BUILDER.translation("config.shortcutterminal.network").push("network").comment("本机网络参数，下一次请求生效，不改变下载来源和安装权限。 默认：10000。").translation("config.shortcutterminal.network.pkgDownloadConnectMs").defineInRange("pkgDownloadConnectMs", 10000, 1000, 300000);
    static { COMMON_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue PKG_DOWNLOAD_READ_MS = COMMON_BUILDER.translation("config.shortcutterminal.network").push("network").comment("本机网络参数，下一次请求生效，不改变下载来源和安装权限。 默认：30000。").translation("config.shortcutterminal.network.pkgDownloadReadMs").defineInRange("pkgDownloadReadMs", 30000, 1000, 300000);
    static { COMMON_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue WINGET_CONNECT_MS = COMMON_BUILDER.translation("config.shortcutterminal.network").push("network").comment("本机网络参数，下一次请求生效，不改变下载来源和安装权限。 默认：8000。").translation("config.shortcutterminal.network.wingetConnectMs").defineInRange("wingetConnectMs", 8000, 1000, 300000);
    static { COMMON_BUILDER.pop(); }
    public static final ModConfigSpec.IntValue WINGET_READ_MS = COMMON_BUILDER.translation("config.shortcutterminal.network").push("network").comment("本机网络参数，下一次请求生效，不改变下载来源和安装权限。 默认：20000。").translation("config.shortcutterminal.network.wingetReadMs").defineInRange("wingetReadMs", 20000, 1000, 300000);
    static { COMMON_BUILDER.pop(); }
    public static final ModConfigSpec COMMON_SPEC = COMMON_BUILDER.build();
    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, CLIENT_SPEC);
        container.registerConfig(ModConfig.Type.SERVER, SERVER_SPEC);
        container.registerConfig(ModConfig.Type.COMMON, COMMON_SPEC);
    }
    public static <T> T client(ModConfigSpec.ConfigValue<T> value) { return CLIENT_SPEC.isLoaded() ? value.get() : value.getDefault(); }
    public static <T> T server(ModConfigSpec.ConfigValue<T> value) { return SERVER_SPEC.isLoaded() ? value.get() : value.getDefault(); }
    public static <T> T common(ModConfigSpec.ConfigValue<T> value) { return COMMON_SPEC.isLoaded() ? value.get() : value.getDefault(); }
}
