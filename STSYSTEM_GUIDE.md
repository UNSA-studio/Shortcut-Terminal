# STSystem 与 Server 使用指南

## 获取图形系统

1. 探索原版及兼容模组的战利品箱，收集 **01～60 号 STSystem 系统代码包**。当前对 `chests/` 路径的战利品表生效；每次生成有 65% 概率额外给出 1～2 个不同编号，同编号的重复包不能替代缺失编号。已经生成过内容的箱子不会重新补货。
2. 合成并放下**系统编译器**，按编号将 60 种代码包放入对应槽位。材料齐全且输出槽为空时自动开始，耗时 **6 小时现实时间**；完成后每种消耗 1 份，输出一个系统数据包。工作时物品槽锁定；若外部异常改动导致材料不完整，当前进度会取消。
3. 合成**数据刷入台**，左槽放系统数据包，中槽放尚未刷入的终端面板，右槽留空。自动刷入 **10～15 分钟现实时间**。
4. 从输出槽取走刷入后的终端；**数据包不消耗，可以永久重复刷入其他终端**。
5. 终端装好 **L2 或更高处理器、至少 4 GB RAM、至少 64 GB SSD**，右键打开 STSystem 桌面。硬件不足仍可刷入，但打开时会提示并回退纯命令行；升级硬件后无需重刷。

编译和刷入使用现实时间截止点：关服期间仍计时，区块重新加载后结算。正在工作的机器被拆掉会掉落物品，但进度不会作为物品保留。请勿用拆机方式搬运进度。改变系统时钟也会影响这两类任务。

### 当前桌面

- 半透明面板、居中任务栏，提供主页、文件、硬件信息和终端入口。
- 文件应用支持新建文件、目录导航、删除确认和**最多 1024 字符的多行文本编辑**，可编写下面的 Server 脚本。
- 超过编辑长度或含格式控制码的文件只读；不是大文件代码编辑器。
- 应用切换采用单面板，**尚不是真正的多窗口窗口管理器**。
- 文件应用与原终端共享客户端虚拟文件系统，保存提示只表示写入该客户端 VFS，**不代表收到服务端落盘确认**。旧的文件同步可靠性问题未在本功能中重构，重要内容请另行备份。

## Server：跨终端会话运行任务

这里的 Server 是游戏内可放置的服务器方块，不是 Minecraft 服务端进程。

1. 合成并放置 **Server**。拥有者或 OP 可以管理任务，其他玩家不能打开管理菜单。
2. 右键打开管理面板。前四个插槽放 **GPU**，后四个插槽放原有 **RAM**；可堆叠的是多个硬件插槽，并非同一槽塞一叠物品。
3. 用 `<`、`>` 选择 **1～16 号任务槽**。输入脚本后点击“部署”，或在输入框填客户端文件绝对路径并点击“从文件导入”。
4. 关闭终端或退出服务器不影响任务。脚本状态由世界存档保存；正常保存并重启后继续。崩溃或断电仍可能丢失最近一次世界保存之后的进度，不是外部数据库事务。
5. 可暂停、继续、重置或删除任务。删除需要连续确认；**部署有效新脚本或重置会从头开始并清除该槽缓存**，不会自动合并旧断点。无效脚本不会覆盖原任务。

### 运行与离线规则

| 情况 | 行为 |
|---|---|
| 玩家关掉终端界面、退出游戏 | 已部署任务继续运行 |
| Server 所在区块正常加载 | 刷新硬件，推进任务并更新红石 |
| 已部署后区块卸载 | 使用最后记录的硬件继续确定性计算；不强制加载区块，红石世界状态在重新加载后刷新 |
| Minecraft 服务端关闭、整合单人游戏暂停 tick | 不执行，不追补关机期间的脚本轮次 |
| 失败指令 | 指数退避重试该指令，不重放此前已经完成的指令；不阻塞其他任务 |
| 异常存档断点 | 暂停并显示 `CHECKPOINT`，避免无限卡住或自动重放；“继续”跳过受损轮次剩余部分，“重置”从头运行 |
| 拆掉 Server | 删除它的任务并掉落硬件；重新放置是一台新机器 |

这是一台**有界、确定性的游戏内虚拟机**，不是任意 Java/Python/Shell 环境，也不能直接执行完整 STOS 命令。当前没有访问宿主机文件、进程或网络的指令。

### 脚本语法

- 最多 1024 字符；以换行或分号分隔，忽略空行。第一行为 `every 秒数`，随后 1～64 条指令。不支持注释、条件跳转或字符串变量。
- `every` 的范围为 1～86400 秒，表示一轮完成后的等待时间，不是固定墙钟启动频率。`wait` 会额外增加本轮执行时间。
- 运行时间按游戏 tick 计，20 tick = 1 秒；低 TPS、负载与轮转调度会使实际墙钟时间更长。
- 每个任务有一个独立的 64 位有符号整数累加器 `$`，初始为 0。加减乘按 Java long 溢出回绕。缓存按任务隔离，以 0 为起始地址。

| 指令 | 含义 |
|---|---|
| `set N` | 将累加器设为 N |
| `add N` / `sub N` / `mul N` | 整数加、减、乘 |
| `div N` / `mod N` | 整数除法、取余；除零会失败重试 |
| `store A` / `load A` | 把累加器写入缓存地址 A / 从 A 读取；地址必须为非负整数，超出当前硬件容量会失败 |
| `signal N` / `signal $` | 输出 0～15 的红石强度；`$` 按模 16 循环（例如 16→0、-1→15） |
| `echo 文本` / `echo $` | 更新该任务的状态文本；文本中的 `$` 会替换为累加器值 |
| `wait N` | 等待 1～86400 秒后执行下一条指令 |

数字参数写整数字面值；除 `signal`、`echo` 外不接受 `$`。单条参数最多 90 字符。红石输出是整台 Server 共享的，多个任务写信号时以最后执行者为准。

**例一：每轮累计计数并保存**

```text
every 5
add 1
store 0
echo count=$
```

**例二：不断重复的红石脉冲**

```text
every 1
signal 15
wait 2
signal 0
```

**例三：演示扩容后从失败指令继续**

```text
every 5
add 1
store 20
echo recovered=$
```

不装硬件时缓存只有 8 个单元，例三会停在 `store 20` 并自动重试。装入足够 RAM/GPU 后会从 `store 20` 继续，之前那条 `add 1` 不会因为重试重复执行。

### GPU / RAM 实际影响

- GPU 只装在 Server 的 GPU 槽，**当前不能直接装进终端面板**。
- 每台 Server 16 个任务槽；硬件提高每次调度可运行的通道数与每通道指令预算，不增加槽数。它们是**虚拟并发通道，不会为每个任务创建宿主机线程**。
- 设 GPU 数为 `G`、总 RAM（GB）为 `R`，`T = floor(log2(R))+1`（R 为 0 时 T 为 0）：
  - 每轮通道数：`min(16, 1 + 2G + T)`；
  - 每通道指令预算：`2 + 4G + T`；
  - 每个任务缓存单元数：`8 + 2R + 16G`。
- 当前硬件上限为 4 GPU、4 条 RAM（最多 1024 GB 总 RAM），单任务缓存上限 2120 个 long 单元。
- 维度调度器每 5 tick 公平轮转最多 64 台已登记 Server，规模很大时执行间隔会增加。

## 合成表

三行图案按工作台 3×3 从左到右填写。

| 物品 | 第一行 | 第二行 | 第三行 |
|---|---|---|---|
| 系统编译器 | C D C | R B R | M S M |
| 数据刷入台 | C H C | A B A | M I M |
| Server | G C G | R B R | M S M |
| GPU | I F I | C W C | I A I |

`C` 高级电路板、`D` 显示屏、`R` 4 GB 内存、`B` 终端主板、`M` 机器外壳、`S` 64 GB SSD、`G` GPU、`H` 重质测重压力板、`A` 紫水晶碎片、`I` 铁锭、`F` 烈焰棒、`W` 逻辑晶圆。

## 开发验证

```sh
python3 tools/check_config_bindings.py
python3 tools/check_stsystem_assets.py
python3 tools/test_rack_vm.py
./gradlew build runGameTestServer --no-daemon
```

独立 VM 测试直接编译生产 `RackVM.java`，要求 JDK 21+，无需启动 Minecraft。GameTest 覆盖完整 NBT 往返、刷入复用、现实时间结算、硬件门槛、失败隔离、异常断点隔离、调度游标与替换机器身份。客户端实际画面、触控与多人交互仍需要游戏内验收，不能由这些测试代替。

### Server thermal protection

Running jobs add heat to the shared rack. Install a crafted Server Heatsink via the rack screen to dissipate it. An overheat trip disables jobs and redstone output and stays latched after the rack cools. High-load trips can damage the controller; after cooling, use Repair with an Advanced Circuit. Then press Cold boot to start a ten-minute real-time deep self-test. Jobs preserve their checkpoints; invalid saved cursors or caches larger than the installed hardware are paused after POST. The trip, damage and wall-clock POST deadline persist in the world save. Background heat processing does not keep chunks loaded.

### 机器外壳

机器外壳是不能直接放置的合成材料，用于制造光刻机、服务器、系统编译台、数据刷入台和组装台。光刻机配方消耗四件外壳，成品放下即可使用，无需额外安装。旧版已投入光刻机的外壳会在拆除机器时返还；旧外壳方块可拆下取回物品。
