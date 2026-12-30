# 游戏内验证计划

适用于 Minecraft 1.8.9 的 Vanilla、Forge（历史实测为 Forge + OptiFine）、Lunar Client（Genesis）和 CheatBreaker（CB，已知构建 2026.11.0）。当前仓库核对基线为 99 个唯一模块 ID，`en_us.json` 和 `zh_cn.json` 各 740 个顶层键。[实测记录](VERIFICATION_LOG.md)已有四端注入历史；2026-12-29 的 CB、Lunar 热 attach 记录覆盖注入、桥接、覆盖层初始化和回调计数，未核验该轮进世界后的 HUD、ClickGUI 或 3D 画面。除明确引用的历史结果外，下面各项的“期望”均待本轮手测。

## 通用准备

- 用可重置的单人世界或获准的私有测试服。多人目标、聊天和收包用例只在私有环境做。记录客户端构建、Java 版本、AAC JAR、配置档和注入方式，每轮只改待测设置。
- 先进世界确认玩家、HUD 和 ClickGUI 可用；比较同一进程的多条 `[AAC]` 输出，确认 `ticks` 持续增长。CB 可同时看 `renders`，Lunar 可看 `overlays`；计数表示收到回调，首帧以画面为准。
- 默认查 `~/.aac/logs/agent.log`（注入和类改写）和 `~/.aac/logs/aac.log`（核心、桥接、HUD、命令）；非空 `-Daac.home=...` 则查该目录下的 `logs`。记录开始时间和时区，仅读取本轮新增日志。除禁日志用例外，保留文件日志。
- 结果用“通过 / 失败 / 未验证 / 未实现 / 不适用”。前置齐全且结果与期望不符才记失败；缺少场景、数据或可区分的证据记未验证；已有模块但缺端到端实现的部分记未实现；用例明确不覆盖的客户端记不适用。模块出现在列表里、单测通过或类出现 `patched`，均不能替代游戏内证据。

## P0 进世界手测（本轮新增）

以下项目优先于一般回归。每个项目都要保留开启前、开启中和关闭或退出后的对照；“已实现”表示源码存在对应路径，不表示本轮已经通过游戏内验证。

| P0 项目 | 客户端 / 场景 | 必须观察 | 当前实现边界 |
| --- | --- | --- | --- |
| NameProtect 在 ESP 名称和目标标签 | Vanilla、Forge、Lunar；准备可注入真实名的 QA 数据 | Player ESP 的名称标签、准星 `target_info` 在开启、换 `alias`、关闭时的变化 | Overlay 已处理投影名称标签和目标信息文本；真实名不会由游戏路径自动填充，原版聊天和 Tab 不在接线范围；ESP 方框本身不含名字 |
| Friends 高亮 | Vanilla、Forge、Lunar；预置好友和非好友 | Nametags 与 Radar 的好友色，关闭 `highlight` 和模块后的回退色 | 已接到名称标签和 Radar 点；不要求 ESP 方框或 Tracers 变色；好友名单不会自动填充 |
| ChatFilter 入站聊天显示 | Vanilla、Forge、Lunar；获准私有环境准备命中词与不命中消息 | `chat_filter` 开启时比较 `HIDE`、`CENSOR`、大小写设置和 `filter_own`；关闭后复测 | `chatReceive` 已接 `handleChat`，`HIDE` 匹配时会跳过原处理；CB 支持 HIDE/CENSOR 组件改写；Vanilla/Forge/Lunar 当前仍仅 HIDE（CENSOR 显示原文）。`filter_own=false` 会放行所有入站消息。CB 已接此 hook |
| AntiBot 的 ESP 过滤 | VanillaBridge 路径；安排新进玩家、稳定对照玩家 | 开启 `anti_bot` 前后 Player ESP、Nametags、Tracers、Radar 的候选变化 | `VanillaBridge.espTargets()` 会过滤；CB 的实体列表未接入 AntiBot；无稳定 bot 样本记未验证 |
| Blink / FakeLag 真实延迟与重发 | Vanilla、Forge、Lunar 私有测试服 | 服务端包时间或可核对序号：原发送取消、延迟到期后按 FIFO 重发一次、关闭模块后的释放 | 单参数 `sendPacket(Packet)`、客户端 tick 线程和最多 512 个队列项已实现；CB 没有通用 packet hook；回调次数不能代替服务端收包证据 |
| CB hotbar 动作 | CB 1.8.9 构建 2026.11.0；无 Screen 进世界 | 自动切槽、右击使用、四 tick 使用冷却，以及 `auto_gap`、`auto_heal`、`throw_pot`、`auto_eat`、`auto_item`、`throw_debuff`、`auto_pearl`、`auto_tool`、`auto_weapon` 的实际效果 | `CbBridge.applyHotbar()` 已接执行路径；字段绑定、真实按键和世界效果仍需逐项手测 |
| CB 护甲更换 / Refill | CB；预置更好护甲、低耐久护甲和低于阈值的快捷栏物品及背包候选 | 分别单独启用 `auto_armor`、`armor_switch`、`refill`；先在玩家自身容器状态观察，再打开箱子作安全对照，记录装备、背包和快捷栏变化 | `manageInventory()` 已有 `auto_armor`/`armor_switch` 的玩家容器护甲扫描和 shift-click 路径，实际绑定及更换仍待验证；其他容器不得被点击。`refill` 没有自动执行路径，预期不补货 |
| Xray / Chams 进世界 | Vanilla、Forge、Lunar 与 CB | Xray 的白名单、遮挡矿石、区块重建和关闭恢复；Chams 的颜色、模式、后续实体和 HUD 是否残留 | Xray cancel 和 Chams 单次可见 pass 已接入；Xray 不会自动重建区块，Chams 没有 `hidden_color` 第二遍，异常退出只做兜底清理 |
| Block ESP 2D 投影进世界 | Vanilla、Forge、Lunar；准备已知方块、矿石和刷怪笼 | `OUTLINE`、`FILL`、`BOTH` 或 tracer 的屏幕位置随相机移动、距离和视口裁剪变化 | `Block ESP`、Search、Spawner Finder 只根据近期 `renderBlock` 记录投影屏幕 2D 标记；没有世界空间 3D 方框；CB 没有方块数据源 |

P0 项目的具体操作、失败排查和证据要求见下文对应章节。已实现的接线、未完成的端到端行为和明确的未实现项必须分别填写，不能把 `patched`、回调计数或模块注册数写成游戏功能通过。

## 渲染与 Overlay

### Xray：白名单、cancel 和地形恢复

- **前置：** Vanilla、Forge 或 Lunar；关闭其他渲染模块。做一面含石头和裸露钻石矿的测试墙，另放一块被完全包住的矿石；记录方块坐标、ID、初始画面和碰撞。CB 已接入 `aac.blockCancel`（实际效果待实测）。
- **操作：** 先在关闭状态截图。打开 `xray`，设 `show_all=false`，手动重载区块（如客户端支持可用 F3+A，否则重进测试世界），回原位对照石头和裸露矿石。再设 `show_all=true` 后重建，随后将其改回 `false` 并关闭 Xray、重建区块，复核画面、同坐标方块及碰撞。包围矿石另记。
- **期望：** `show_all=false` 时白名单外的测试石头不再写入渲染几何，白名单内的裸露矿石仍显示；`show_all=true` 时取消过滤，关闭并重建后恢复原有地形外观。取消的是 `renderBlock`，并不修改世界方块状态：ID、坐标、原有碰撞应始终不变。完全包住的矿石仍可能因原版邻面剔除而缺面。
- **失败排查：** 核对 [Xray 接线](RENDER_HOOKS.md)、`agent.log` 中方块类改写和本轮 bridge 初始化。开关或设置改变**不会自动重建区块**；先排除旧网格，再核对方块 ID、`show_all` 和捕获的状态。只有通知 hook 命中，不能认定 cancel 生效。

### Chams：颜色、实体返回和退出恢复

- **前置：** Vanilla、Forge 或 Lunar；安排一个可直视的测试玩家和一个非玩家实体，关闭其他染色模块。对照 [VanillaBridge](../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java) 的实现；[渲染 Hook 记录](RENDER_HOOKS.md)中的设计段也保留了较早的接入状态。
- **操作：** 在 `players_only=true` 下先跑 `FLAT`，将 `visible_color` 从一种高对比色换成另一种，再分别对照 `TEXTURED`、`WIREFRAME`；检查非玩家、手部和 HUD。关闭模块观察下一帧；再启用后退出到菜单，关闭模块并重进世界，对比原始纹理和颜色。
- **期望：** 符合筛选条件的实体在单次绘制中应用可见色及模式。正常 `renderEntityReturn` 恢复颜色、纹理开关和正反面多边形模式；后续实体、HUD、菜单以及关闭模块后重进的画面无残留。`hidden_color` 双通道、穿墙着色未实现，且异常退出不触发正常返回回调；tick / Overlay 处有兜底清理，不能据此宣称异常路径已实测。
- **失败排查：** 对照 `renderEntity` 与 `renderEntityReturn` 的目标和 GL 日志，确认玩家类型可识别、`visible_color` 的 alpha 非零；部分实体渲染器可能覆盖颜色。若出现染色或线框污染，记下首次受影响的实体、HUD 或退出步骤，查 `Chams disabled for this bridge`。

### Block ESP / Search / Spawner Finder：屏幕 2D 投影

共同前置：在 Vanilla、Forge 或 Lunar 的测试区准备已知矿石、非匹配方块和刷怪笼，目标近且在相机前方。关 Xray 和另外两个方块标记模块，`chance=100`，必要时重载附近区块。数据来自 `renderBlock` / `renderBlockPos` 的近期记录（覆盖当前及前一 tick，最多 4096 条），并非遍历全部已加载区块；CB 没有这个方块数据源。

| 项目 | 前置 | 操作 | 期望 | 失败排查 |
| --- | --- | --- | --- | --- |
| Block ESP（`block_esp`） | 测试方块近且能触发重新编译，记下 `distance` 和 `limit`。 | 分别试 `OUTLINE`、`FILL`、`BOTH`，转向、移近/移远；关闭后重载作对照。 | 屏幕标记跟随投影位置；按模式画轮廓、填充或两者，关闭后不画；无世界 3D 框。 | 先确认 HUD 和方块记录存在，再查距离、限额及屏幕裁剪；区块稳定后标记消失可能是近期记录已过期。 |
| Search（`search`） | `list` 先仅设 `minecraft:diamond_ore`，同时放一个非匹配矿石。 | 逐个试 `BOX`、`TRACER`、`BOTH`；换成另一目标 ID 再重载，最后关闭。 | 只标记匹配查询的候选；框、连线与模式对应，关闭后不画。 | 检查 `list`、实际捕获到的方块 ID、`distance`、`chance` 和视口；Overlay 的查询由 `SearchQueryModel` 解析。 |
| Spawner Finder（`spawner_finder`） | 刷怪笼与普通方块处在同一视野内。 | 在范围内试 `BOX`、`TRACER`、`BOTH`，移出距离、转到屏幕后方，最后关闭。 | 只标记刷怪笼，按模式画框或连线；离开范围或视口、关闭后不画。 | 核对是否收到刷怪笼的渲染记录及其 ID；若只看到原版刷怪笼却没有记录，先查采集路径，再查投影。 |

### AntiBot：ESP 候选过滤

- **前置：** 使用 VanillaBridge 的私有 1.8.9 环境，准备两个可区分的测试玩家或测试替身，确认两者在关闭 `anti_bot` 时都出现在 Player ESP 或 Nametags 中。可用 `CUSTOM`、`only_ground=false` 和 `ticks` 阈值，安排一个新进世界的玩家与一个已停留足够久的对照玩家；保持两者位置、视野和距离可比。
- **操作：** 开启 `anti_bot` 后让新玩家加入，记录阈值前后的两个标记；关闭模块重新做一轮。若开启 Radar，另记共享数据源的点位变化。
- **期望：** 符合当前判定条件的玩家从 `espTargets()` 候选中滤掉，对照玩家保留；新玩家到达阈值或关闭过滤后应能显示。Radar、Tracers、Nametags 等共用该列表；此用例不验证攻击目标过滤或实体是否仍存在。CB 已接入。
- **失败排查：** 先看关闭过滤时两者是否都能投影，再核对模式、实体在客户端存在的 tick 和其他判定字段；没有可稳定复现的过滤样本就记未验证。

### NameProtect 与 Friends：别名和好友高亮

当前游戏路径不自动给 `NameProtectModule.setRealName(...)` 提供真实名，也不调用 `FriendsModule.addFriend(...)` 填充名单。没有预置这些数据的 QA 测试环境时，只能测空数据回退，其余记未验证；开启模块或修改 `alias` 不会自动造出数据。控件映射见 [HUD 控件与布局](HUD_WIDGETS.md)。

| 项目 | 前置 | 操作 | 期望 | 失败排查 |
| --- | --- | --- | --- | --- |
| NameProtect（`name_protect`） | QA 环境已预置待替换真实名，`alias` 非空；打开有该名字的 Nametags、Target Info 或 Friends 控件，另留一个不匹配名字。 | 比较关闭、开启及换别名时的同一行，最后关闭恢复对照。 | 经过 AAC Overlay 文本处理的匹配名字替换为别名，不匹配名字不变；关闭或缺真实名时原样显示。原版聊天和 Tab 不在已接线范围。 | 查真实名是否注入、当前文本是否匹配、别名是否只含空白、控件是否有真实数据；不以原版名字变化作判据。 |
| Friends（`friends`） | QA 名单预置一个好友、另有一名非好友；启用 Nametags 与 Radar，将 `color` 调为易区分的颜色，先关闭 NameProtect。 | 比较 `highlight` 开/关，再关闭 Friends；同时核对好友列表。 | Friends 开且 `highlight=true` 时，只对命中的玩家名称标签和雷达点使用好友色；关闭高亮或模块则回到默认色。好友列表最多显示 8 名；不要求 ESP 框或连线变色。 | 核对名单、实际目标名、雷达距离和标签淡出；名单为空时游戏内不画列表，编辑器的占位不是名单。 |

### ChatFilter 入站显示（HIDE 已接，CENSOR 未接）

`HookPlan.network1889` 会在 Vanilla、Forge 和 Lunar 的入站 `handleChat(S02PacketChat)` 上分别安装 `packetReceive` 通知和 `chatReceive` 判定。`VanillaBridge.filterReceivedChat()` 读取组件文本并调用 `ChatFilterModule`；匹配且模式为 `HIDE` 时跳过原处理。由于当前没有安全的组件改写路径，`CENSOR` 不会遮盖词语，消息仍原样显示。桥接无法区分本地回显与其他玩家消息：`filter_own=false` 会直接放行所有收到的消息；为 true 时按词表处理入站内容。CB 的 `network1889(CB)` 返回空计划，没有 `chatReceive`。

| 项目 | 前置 | 操作 | 当前源码预期 | 失败排查 |
| --- | --- | --- | --- | --- |
| ChatFilter（`chat_filter`） | Vanilla、Forge 或 Lunar；准备含配置词、不同大小写及不含配置词的入站消息；确认 `words`、`case_sensitive`、`mode` 和 `filter_own` 设置。 | 模块关闭时记基线；开启后用 `HIDE` 测命中/未命中、大小写和 `filter_own` 开关，再用 `CENSOR` 对照；最后关闭模块复测。 | `HIDE` 且 `filter_own=true` 时，匹配消息应被跳过，不匹配消息正常显示；`filter_own=false` 时全部放行。`CENSOR` 在 Vanilla/Forge/Lunar 当前仍显示原文，CB 已通过组件改写实现，记录各客户端实际显示。 | 核对 `chatReceive` 目标改写、`VanillaBridge.filterReceivedChat()` 的组件读取和模块设置；区分消息未到达、Hook 放行/拦截与 UI 实际显示。入站包可能因线程切换进入 `handleChat` 两次。 |

## Blink / FakeLag：出站取消与重发

以[网络包 Hook](NETWORK_HOOKS.md)为准：已接线并有 fixture / 模拟连接测试，**未见实际入世界的联机收包、时序或重连验证**。CB 未接通用包 hook。Vanilla、Forge、Lunar 须分别确认单参数 `NetworkManager.sendPacket(Packet)` 入口和客户端 tick 线程；Lunar 的 NAMED 只是候选映射。带监听器的重载不在测试范围。入站聊天包有 `packetReceive` 通知和 `chatReceive` 判定，后者只在 ChatFilter 的 HIDE 条件满足时跳过聊天处理，不延迟入站包。

| 项目 | 前置 | 操作 | 期望 | 失败排查 |
| --- | --- | --- | --- | --- |
| Blink（`blink`） | 私有测试服，客户端和服务端可记录同一批出站包的类型、序号/时间；先关 FakeLag，设 `mode=STATIC`，记录 `window` 和 `max_packets`。 | 先不开模块采样，再开启后重复短距离移动，分别观察超过时间窗、超过包数上限，以及未到期时关闭 Blink 的三组收包。 | 成功入队后原发送被取消；超过 `max_packets` 的队首项或等待严格超过时间窗的项释放；关闭后下一 tick 解除 Blink 等待，接管包按队列顺序重发一次。 | 确认发送走单参数入口且发生在客户端 tick 所在线程；核对连接、实际队列和服务端到达记录。旁观画面卡顿只能作辅助。 |
| FakeLag（`fake_lag`） | 同一测试服和记录方式，先关 Blink；用 `mode=STATIC`、固定 `delay`、`chance=100`、`only_while_combat=false` 建立可比条件。 | 对照关闭与开启后的发送、收包时间；再试 `chance=0`，并单独试只在战斗时的非战斗/战斗对照；查未到期时关模块。 | 命中时原发送取消，每包只采样一次延迟，满足延迟条件在 tick 中按队列顺序重发；未命中则放行。关闭后下一 tick 解除 FakeLag 等待。 | 核对战斗判定输入（受伤，或瞄准目标并按攻击键）、`delay`、`chance`、线程和连接；无可比时钟或无服务端证据，标未验证。 |
| 双开、队列上限和重连 | 单模块接管已能观察；准备同一私有测试服的断线重连对照。 | 两模块同时开，比较只关闭一个与都关闭；有可控条件再核对队列满；在仍有待发包时断线，重连后用新动作对照。 | 同一个包只入队一次，须满足两项等待条件，由队首开始按 FIFO 重发；512 包的共用队列满时新包放行，可先于队列到达。断线或世界/连接变化时丢弃旧队列，不向新连接重发。 | 看是否是直放包超前、队首未到期、连接变化或反射故障；重发抛错时该包不重试。没有确实达到 512 包的证据，不判容量用例通过。 |

`packetSend` 通知先于取消判定，重发也会再次命中通知；两次通知不代表发出两次。对照取消/放行判定、客户端重发请求和服务端实际收包三个时间点。反射绑定不可用、连接已关或其他线程发送时默认放行。无法观测到原发送被取消且之后仅重发一次时，注明缺哪段证据。

## 输入、开关与日志

| 项目 | 前置 | 操作 | 期望 | 失败排查 |
| --- | --- | --- | --- | --- |
| Panic 一键全关 | 启用 `panic` 和几个可见模块，记录开关、设置和绑定；选无冲突的非 Home、非 Esc 键，关闭 ClickGUI。 | 先以 `HOLD` 测一次按下即全关；复位后用 `TOGGLE` 单做一次。按下、短暂保持、释放分别观察，再开 ClickGUI 核对全部状态并手动恢复测试配置。 | `disableAllModules()` 关闭全部模块（含 Panic），保留绑定和设置，并保存当前配置档；松键不恢复。两种模式各自留结果。 | 查 HUD 键轮询、窗口焦点及绑定冲突。`TOGGLE` 路径目前向判定传入 `!wasDown`，可能首次按下仅切换 Panic 自身；如复现，记录按下/持续/释放三阶段和前后开关，不能以 `HOLD` 通过代替。 |
| AimAssist 平滑 | VanillaBridge；安全单人场景准备近处静止实体，确保小角度偏差下准星仍命中它；不攻击，记录 `speed`、`range`、`reaction` 和 `vertical`。 | 设 `humanize=NONE`，可将 `reaction` 设为 0。固定同一偏差与 `speed`，在较宽松的 `max_step` 下比较低/高 `smooth_speed`；再固定较高 `smooth_speed`，比较能约束转向的低 `max_step` 与高值。记录每 tick 的 yaw/pitch；补测 `HUMAN` 和关闭对照。 | `smooth_speed`（0.05–1.0，默认 0.5）改变平滑响应；`max_step`（0.5–180°，默认 10°）限制平滑步进的单轴变化。`NONE` 另受 `speed` 的每 tick 步进限制，`HUMAN` 的路径采样也经过平滑；无目标不应转向。 | 查准星目标、角度范围、反应延迟和玩家手动输入；若步长本来低于两个上限，缩小低值重测。留意末端小角度归位；CB 未接同一 AimAssist 目标提供路径。 |
| AutoClicker 间隔抖动 | 安全单人场景，默认攻击键绑定，`only_while_holding=true`，无 GUI；准备记录游戏点击调用或点击次数的手段。 | 固定 `cps`，设 `humanize=LINEAR`，每轮持续按住物理左键同样时长。比较 `jitter=0` 与较高值，再在同一非零值比较 `UNIFORM`、`GAUSSIAN`；重复多轮，记录点击间隔或计数、松键及关闭后的行为。 | 默认只在按住攻击键时运行；`jitter`（0–50%，默认 10%）改变间隔扰动幅度，模式切换均匀或截断高斯扰动。松开或关闭后不继续产生模块点击；不要求精确 CPS。 | 核对攻击键状态（VanillaBridge 读取 `keyBindAttack.pressed`）、tick 和实际点击路径。tick 量化或只看总数可能无法区分分布；证据不足时分别标记幅度或分布未验证。 |
| `-Daac.nolog` | 记下两个日志文件是否存在及原始长度，确保参数能传给游戏 JVM；如用独立 `aac.home`，确保对照轮路径相同。 | 带 `-Daac.nolog=true` 启动并进世界做冒烟；检查两个文件是否新建或增长。移除该参数重启，重复同样动作。 | 两套 logger 都接受忽略大小写的 `true`；开启时 `agent.log` 和 `aac.log` 都无本轮新增，移除参数后可正常写入。控制台 `[AAC]` 输出不属于这个断言。 | 核对目标 JVM 参数、日志实际位置及其他游戏 JVM 是否在同目录写日志；任一文件增长都要单独记录，不以只看一份日志判通过。 |

## CheatBreaker：hotbar、盔甲、药水、准星目标、聊天输入

用 CB 1.8.9（优先已核对字段的 2026.11.0）进入世界。hotbar、盔甲和药水已有字段或执行路径，目标有静态映射和纯 Java 绑定测试，聊天有类改写记录；这些项目仍需以下端到端手测。`-Daac.cbprobe=true` 可在单独的诊断轮启用，保持文件日志开启。

| 项目 | 前置 | 操作 | 期望 | 失败排查 |
| --- | --- | --- | --- | --- |
| hotbar 动作 | 关闭所有会抢占使用键的模块，进入无 Screen 的世界；按项目准备金苹果、药水、食物、关键词物品、末影珍珠、工具和剑/斧，记录初始槽位与数量。 | 逐项只开启一个模块，设置 `chance=100`、足够长的冷却对照；制造低血、低饥饿、目标距离、挖掘或武器优劣等触发条件，记录切槽、右击/投掷、数量变化和 4 tick 冷却。随后关闭模块并重复。 | `CbBridge.applyHotbar()` 已实现自动扫描、切换快捷栏和右击使用；符合条件时应发生一次动作，使用状态应在下一 tick 维护，关闭或离开世界应释放自动按键。没有触发条件时不应自行动作。 | 查 `aac.log` 中 `hotbar` / `right click` 警告、当前槽位字段和实际物品数量；CB 的字段接线或世界效果未确认时分别记为“接线已实现”和“游戏内未验证”，不以 tick 增长代替动作证据。 |
| CB 护甲更换 / Refill | 预置可比较的护甲及 Refill 补货候选；分别单开 `auto_armor`、`armor_switch`、`refill`。 | 在自身容器可用时观察多 tick，再打开箱子重复；记录护甲槽、背包和快捷栏每次变化。 | `auto_armor`/`armor_switch` 有源码 shift-click 路径，确认仅点玩家容器且每 tick 至多一次；核对实际换装。`refill` 没有自动动作，快捷栏不应变化。 | 如果自身容器未触发，核对反射字段/窗口点击绑定、候选条件和冷却；若箱子被点击，记为安全边界回归。参见 [CB 接线计划](CB_WIRING_PLAN.md)。 |
| 盔甲 HUD（`armor_status` → `armor`） | 带几件名称、耐久已知的可损耗盔甲，留一个空槽。 | 空装进入，再逐件穿戴；替换为同类不同损耗的盔甲，脱下全部后关闭模块。 | 只列非空槽，名称和剩余耐久随装备更新，剩余值等于最大耐久减损耗；脱下或关闭后无旧条目。 | 先退出编辑器并确认控件门控和位置，再对照背包中的装备；用 [CB 盔甲与药水](CB_ARMOR_POTIONS.md) 的探针核实盔甲数组与耐久绑定。 |
| 药水 HUD（`potion_status` → `potions`） | 准备已知等级和时长的短效药水，先无效果。 | 使用一种药水并对照原版效果界面；观察计时，等待自然过期，再施加一次并主动清除。 | 显示效果名、等级和递减时间；同时有效的不同效果可分别显示，过期或清除后对应条目消失。 | 比较原版效果仍有效时的 HUD，查看药水 Map、ID、amplifier 和 duration；空 Map 不应被判绑定失败。 |
| 准星目标 HUD（`target_indicator` → `target_info`） | 准备两个名称或血量可区分的实体，关闭会替换名称的模块。 | 依次瞄准空气、方块、实体 A、实体 B；改变存活目标血量，随后移开并退出世界。 | 只有有效实体命中才显示目标框；名称和可读血量随目标切换、数值变化而更新，移开后清除。距离是 bridge 诊断项，非 HUD 通过条件。 | 参考 [CB 准星目标字段](CB_TARGET_FIELDS.md)，查当前构建和两级绑定；未知血量回退为 `-1`，无目标时不应沿用旧数据。仅有 `cbprobe` 候选不代表绑定或命中已确认。 |
| 游戏聊天栏输入 / 接收显示 | 私有测试环境；确认本轮 CB `chatSend` 目标插桩。Vanilla、Forge、Lunar 各准备可控聊天消息。 | CB 发送 `.help` 和普通文本；其他三端分别用 `HIDE`、`CENSOR` 收取命中词和不命中消息，并试 `filter_own=false`。 | CB 发送路径和反馈仍待端到端确认，`CbBridge.chat()` 为空且没有 `chatReceive` hook。其他三端 `HIDE` 命中消息应被跳过；`CENSOR` 目前仍原样显示；关闭模块后均按原路径显示。 | 发送侧参考 [CB 聊天 Hook 调查](CB_CHAT_HOOK.md)，入站边界见[网络 Hook 记录](NETWORK_HOOKS.md)。分别记录发送、服务端接收、Hook 判定和 UI 显示证据。 |

## 热 attach：`tools/attach_agent.py`

- **准备：** 在仓库根目录构建本轮 JAR，清空或备份 `~/.aac/logs/agent.log`、`~/.aac/logs/aac.log`，记录文件长度、客户端构建、目标 Java、helper JDK、配置档和测试世界。四端的无 agent 启动命令见[冒烟测试的热 attach 命令](SMOKE_TEST.md)。

```powershell
.\gradlew.bat -q :aac-agent:shadowJar
```

- **启动目标：** 不带 `-javaagent` 启动 Vanilla、Forge、Lunar 或 CB，使用对应启动脚本的 `--seconds 0`，等待脚本打印 `pid=<PID>` 后确认进程仍在。Vanilla / Forge 先等待进入主菜单或测试世界；Lunar 等待客户端初始化完成；CB 等待目标 1.8.9 进程稳定。不要把 launcher PID 当成游戏 JVM PID。
- **执行 attach：** 从仓库根目录执行以下命令，把 PID、JAR 和 JDK 换成实际值。`--java` 默认 `D:\jdk17\bin\java.exe`，`--javac` 默认取同目录，必要时显式传入；[脚本](../tools/attach_agent.py)按需编译 helper，再调用 `loadAgent`。

```powershell
python tools\attach_agent.py --pid 12345 --jar .\modules\aac-agent\build\libs\aac-agent.jar --java "D:\jdk17\bin\java.exe"
```

- **注入检查：** helper 退出码为 0；`agent.log` 出现 `agent start (hot-inject)` 和 `AAC agent installed (hot-inject)`。已加载且可修改的目标类看 `retransformed ... class(es)`，attach 后才加载的类看 `patched`。`aac.log` 应有对应客户端的 `root started`、bridge 和 overlay 初始化；游戏输出至少比较两条 `[AAC] started=true ticks=...` 并确认 `ticks` 递增。
- **进世界复测：** attach 后回到测试世界，先核对 `hud drawn first time` / `clickgui drawn first time` 和画面，再按本计划 P0 顺序做 HUD、ClickGUI、NameProtect、Friends、AntiBot、渲染、网络或 CB hotbar。Lunar 的 `overlays` 只说明收到 GUI 回调，CB 的 `renders` 只说明收到 render 回调；二者都不能替代首帧或功能画面证据。
- **记录与结束：** 将“attach 注入”“bridge / overlay 初始化”“进入世界首帧”“各功能手测”分别记行；有 hook 日志但没有画面、收包或动作证据时记“未验证”。完成每端后用 `taskkill /PID <PID> /F` 结束目标进程，再为下一端重新清理日志和构建产物。
- **失败排查：** 先核对 PID 是否仍在、是否选错 launcher 进程、JAR 路径、`java` / `javac`、进程权限和目标 JVM 的动态 attach / agent 加载支持。若 helper 已编译但报字节码版本不匹配，核对 helper 编译 JDK 与执行 JDK；二者不必与目标 JVM 主版本相同（CB 历史记录用 JDK 17 helper 附加 Java 25 JVM）。若退出码为 0 但目标类、bridge、首帧或 P0 功能未确认，记录相应阶段，不能把注入成功写成模块通过。已有热 attach 记录见[验证记录](VERIFICATION_LOG.md)，其中 CB 和 Lunar 仍未完成本轮进世界功能复测。

## 基本回归与未实现范围

| 项目 | 前置 | 操作 | 期望 | 失败排查 |
| --- | --- | --- | --- | --- |
| 13 个 HUD 控件 | 按 [控件映射](HUD_WIDGETS.md)准备可用数据。 | 逐个切换对应模块，再打开并退出 HUD 编辑器。 | 游戏内按模块和数据绘制；编辑器放行 13 个已知控件预览，无数据的控件可为空或显示占位。 | 查 `overlay ready` / `cb overlay ready` 及 `hud drawn first time`，区分模块门控、数据源和绘制入口。 |
| Tracers / Player ESP / Nametags | 目标玩家在 64 格内、相机前方；先关 AntiBot。 | 逐个切换模块，转向及移动后对照框、线、标签。 | 屏幕 2D 标记跟随目标，不代表有世界 3D 框；CB 目标列表内容单独记录。 | 先查世界玩家数据，再查距离、投影裁剪和标签淡出。 |
| Vanilla / Forge 本地聊天命令 | OBF / SRG 目标、获准聊天环境。 | 输入 `.help`、`.modules`、`.toggle sprint` 两次，再发普通聊天；可用 `.lang zh_cn` 验证语言切换并还原。 | 可识别点号命令本地消费，普通文本放行；检查开关和命令日志。 | 查本轮聊天类改写及[聊天命令 Hook](COMMAND_HOOKS.md)。Lunar 无 NAMED 聊天目标，不套用此结果。 |
| FPS 基线 | 固定客户端、画质、分辨率、视距、站位、朝向、FPS 上限和场景。 | 模块关闭、单开、再关闭各测多轮，同样时长（例如每轮 60 秒）。 | 记录 FPS 区间及可取得的中位数、最低值或卡顿，只有可复现的差异才写入结果。 | 排除后台负载、区块重建、垂直同步和场景变化；性能数据不代表功能通过。 |

- **已接线待实机：** Item/Storage ESP 的 2D Overlay（`OverlayRenderer.itemStorageMarkers`）、3D 世界通道（`renderWorldPass` → `WorldGl`：Storage/Item ESP 3D、Hitboxes、Trajectories）与 BedPlates 投影标签（`OverlayRenderer.bedMarkers`）均已实现，进世界画面尚未实测；Block ESP / Search / Spawner Finder 目前只走屏幕 2D。注册、设置、纯逻辑模型或世界渲染回调存在，不等于已经有绘制结果。见 [渲染 Hook 记录](RENDER_HOOKS.md)。
- **局部未实现：** Xray 自动重建区块、Chams 遮挡色双通道、NameProtect 原版聊天/Tab 接线与真实名自动填充、Friends 名单自动填充、ChatFilter 的 CENSOR 组件改写和 CB Refill 动作。CB `auto_armor`/`armor_switch` 已有源码动作路径，但实际槽位绑定和游戏内更换结果仍待验证；CB 已接 `chatReceive`（含 CENSOR 组件改写）。Reach Display 的实际命中距离和 Duel Info 的对决数据也尚无游戏侧供数。CB 已接通用网络及上述世界渲染 hook；不从其他客户端的结果外推。
- 1.7.10、Fabric 和其它未列客户端或版本不纳入本轮计划。

## 验证记录模板

同一用例按客户端、构建、模式或子场景分行。实际现象填开关前、开启时、关闭或退出后的可比记录。没有游戏内证据时保留“未验证”或“未实现”，不要用历史注入成绩填功能结果。

| 日期时间（含时区）/ 执行人 | 客户端 / 构建 / Java / JAR / 注入方式 | 项目 / 子场景 | 前置 / 设置 | 操作 / 时长 | 期望 | 实际现象（前 / 中 / 后） | 证据（截图、收包或日志路径及时间点） | 结果 | 失败排查 / 限制 / 复测 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
|  |  |  |  |  |  |  |  | 未验证 |  |

**报告行数：146 行（含空行与本行）。**
