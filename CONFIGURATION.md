# ST 配置页 / Configuration

入口：游戏「模组 → Shortcut Terminal → 配置」。NeoForge 原生界面，保存后生效，可恢复默认。

CLIENT 仅本机偏好；SERVER 由世界/服务器决定并同步，远程玩家不可修改；COMMON 为本机网络参数。
进入本地世界后可编辑 SERVER 配置；主菜单不伪造未加载的世界配置。
不开放单人同步、OP 权限、安全路径和协议大小上限。ARG 独立配置不混进 ST。包源仍由已有 pkg 命令管理。

| 设置 | 范围 | 键 | 默认 | 有效范围 |
|---|---|---|---|---|
|终端最大宽度（GUI 像素）|CLIENT|`appearance.panelWidth`|600|120～4096|
|终端最大高度（GUI 像素）|CLIENT|`appearance.panelHeight`|340|100～2160|
|输出行间距|CLIENT|`appearance.lineGap`|1|0～8|
|滚轮滚动距离|CLIENT|`appearance.scrollPixels`|30|1～200|
|终端背景不透明度|CLIENT|`appearance.backgroundAlpha`|255|0～255|
|界面外遮罩不透明度|CLIENT|`appearance.dimAlpha`|136|0～255|
|输出文字颜色（RGB）|CLIENT|`appearance.textColor`|7855513|0～16777215|
|输入文字颜色（RGB）|CLIENT|`appearance.inputColor`|8973994|0～16777215|
|标题文字颜色（RGB）|CLIENT|`appearance.headerColor`|10070715|0～16777215|
|辅助文字颜色（RGB）|CLIENT|`appearance.mutedColor`|10070715|0～16777215|
|自动跟随新输出|CLIENT|`terminal.followOutput`|true|开/关|
|显示硬件状态栏|CLIENT|`terminal.showStatus`|true|开/关|
|逐行播放开机日志|CLIENT|`terminal.bootAnimation`|true|开/关|
|开机日志间隔倍率|CLIENT|`terminal.bootDelayMultiplier`|1.0|0.1～10.0|
|命令历史上限（0 不额外限制）|CLIENT|`terminal.historyLimit`|256|0～100000|
|保存终端会话到磁盘|CLIENT|`sessions.saveSessions`|true|开/关|
|恢复磁盘中的会话|CLIENT|`sessions.restoreSessions`|true|开/关|
|同步聊天提示|CLIENT|`notifications.syncMessages`|true|开/关|
|截图完成提示|CLIENT|`notifications.screenshotMessages`|true|开/关|
|无处理器字符速度|SERVER|`compute.bareCharsPerSecond`|4|1～4096|
|L1 字符速度（逐级翻倍）|SERVER|`compute.l1CharsPerSecond`|16|1～65536|
|输出延迟上限（毫秒）|SERVER|`compute.maxOutputDelayMs`|4000|0～60000|
|算力不足冷却（毫秒）|SERVER|`compute.gateCooldownMs`|3000|0～60000|
|低配强跑文字警告概率（百分比）|SERVER|`compute.panicPercent`|12|0～100|
|基础命令最低等级|SERVER|`compute.tier1Level`|1|0～9|
|中阶命令最低等级|SERVER|`compute.tier2Level`|4|0～9|
|高阶命令最低等级|SERVER|`compute.tier3Level`|7|0～9|
|附属命令默认最低等级|SERVER|`compute.addonLevel`|1|0～9|
|无 RAM 历史缓冲行数|SERVER|`memory.bareScrollback`|200|32～1048576|
|1 GB RAM 历史缓冲行数|SERVER|`memory.ram1Scrollback`|512|32～1048576|
|4 GB RAM 历史缓冲行数|SERVER|`memory.ram4Scrollback`|2048|32～1048576|
|16 GB RAM 历史缓冲行数|SERVER|`memory.ram16Scrollback`|8192|32～1048576|
|64 GB RAM 历史缓冲行数|SERVER|`memory.ram64Scrollback`|32768|32～1048576|
|256 GB RAM 历史缓冲行数|SERVER|`memory.ram256Scrollback`|131072|32～1048576|
|每窗口虚拟内存开销（KiB）|SERVER|`memory.windowOverhead`|10|1～4096|
|内存压力阈值（百分比）|SERVER|`memory.ramPressurePercent`|80|1～100|
|无 SSD 存储配额（字符）|SERVER|`storage.bareQuotaChars`|4096|128～16777216|
|每 GB SSD 对应字符数|SERVER|`storage.charsPerSsdGb`|1024|1～1048576|
|光刻加工时长（tick）|SERVER|`manufacturing.processTicks`|400|1～30000|
|每线圈支持批次|SERVER|`manufacturing.coilBatches`|2|1～64|
|每片晶圆 CPU 产量|SERVER|`manufacturing.batchSize`|10|1～64|
|不良品只降一级概率（百分比）|SERVER|`manufacturing.oneLevelDowngradePercent`|70|0～100|
|多人自动文件同步|SERVER|`multiplayer.autoSync`|true|开/关|
|多人自动同步间隔（秒）|SERVER|`multiplayer.syncIntervalSeconds`|300|30～86400|
|首次登录发放指南书|SERVER|`guide.giveGuide`|true|开/关|
|pkg 索引连接超时（毫秒）|COMMON|`network.pkgIndexConnectMs`|8000|1000～300000|
|pkg 索引读取超时（毫秒）|COMMON|`network.pkgIndexReadMs`|15000|1000～300000|
|pkg 下载连接超时（毫秒）|COMMON|`network.pkgDownloadConnectMs`|10000|1000～300000|
|pkg 下载读取超时（毫秒）|COMMON|`network.pkgDownloadReadMs`|30000|1000～300000|
|winget 连接超时（毫秒）|COMMON|`network.wingetConnectMs`|8000|1000～300000|
|winget 读取超时（毫秒）|COMMON|`network.wingetReadMs`|20000|1000～300000|
|L2 目标等级良品率（百分比）|SERVER|`manufacturing.yieldL2`|92|0～100|
|L3 目标等级良品率（百分比）|SERVER|`manufacturing.yieldL3`|86|0～100|
|L4 目标等级良品率（百分比）|SERVER|`manufacturing.yieldL4`|80|0～100|
|L5 目标等级良品率（百分比）|SERVER|`manufacturing.yieldL5`|72|0～100|
|L6 目标等级良品率（百分比）|SERVER|`manufacturing.yieldL6`|62|0～100|
|L7 目标等级良品率（百分比）|SERVER|`manufacturing.yieldL7`|50|0～100|
|L8 目标等级良品率（百分比）|SERVER|`manufacturing.yieldL8`|36|0～100|
|L9 目标等级良品率（百分比）|SERVER|`manufacturing.yieldL9`|22|0～100|

## 终端外观
保存后生效；尺寸下次打开终端生效。颜色是 RGB 十进制值，不修改专属色码输出。不透明度 0 透明/255 不透明。

## 终端操作
仅影响本地显示与操作。开机动画在新会话生效；间隔倍率越小越快；历史上限 0 不额外限制。

## 会话保存与恢复
保存对下次保存生效；恢复对下次登录/启动读取生效。不删除旧文件，不清空当前内存中的会话。

## 提示消息
只控制提示，不关闭功能；同步在单人/内置服务端始终不可用。

## STOS 算力与门槛
服务器决定并同步客户端；只调整 STOS 模拟硬件，不绕过 OP/系统安全权限。高阶门槛不会低于前一档。

## 虚拟内存与窗口
STOS 虚拟内存，不是 Minecraft 真实内存。下次输出/新建窗口按新值判断，已有窗口不会被强制关闭。

## 虚拟存储配额
只作用于 STOS 文本存储，调低不删除旧文件，只限制后续写入。

## 光刻加工与良品率
20 tick 约一秒；新线圈按新批次，旧燃料不改。产量最多 64；失败保底 L1，L1 固定 100% 良品率。

## 多人文件同步（单人始终禁用）
仅专用服务器；单人和内置服务端始终禁用。下次调度检查生效，最短 30 秒。

## 指南书
每位玩家仍只发一次，不删除旧书和已发放标记。

## 网络超时
本机网络参数，下一次请求生效，不改变下载来源和安装权限。
