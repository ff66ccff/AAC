# AAC 兼容性矩阵

本文记录 Minecraft 1.8.9 客户端的兼容性。`premain` 指通过 `-javaagent` 冷启动，`attach` 指游戏启动后通过 `agentmain` 热注入。

[`Modules.ids()`](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 包含 **99 个唯一模块 ID**，[`en_us.json`](../modules/aac-core/src/main/resources/assets/aac/lang/en_us.json) 包含 **441 个顶层翻译键**。HUD 注册表包含 **13 个控件**：`watermark`、`coords`、`arraylist`、`potions`、`armor`、`target_info`、`radar`、`keystrokes`、`clock`、`compass`、`reach_display`、`duel_info`、`friends`。这些数量说明代码与资源的规模，不代表每项功能都已在各客户端逐项验证。

## 1.8.9 客户端 × 功能矩阵

**CB 和 Lunar 在 2026-12-29 均通过冷启动和热 attach 实测。** Vanilla 和 Forge + OptiFine 沿用 [README](../README.md#当前状态) 中的[历史实测记录](VERIFICATION_LOG.md#四客户端注入实测历史)，原记录未注明日期。

| 客户端与构建 | `premain` | 热 attach | HUD 与 ClickGUI | 本地聊天命令 |
| --- | --- | --- | --- | --- |
| Vanilla（官方） | 历史实测通过 | 历史实测通过 | 有绘制记录，13 个控件未逐项验收 | OBF 入口已接入 |
| Forge + OptiFine | 历史实测通过 | 历史实测通过 | 有绘制记录，13 个控件未逐项验收 | SRG 入口已接入 |
| CheatBreaker（CB 2026.11.0） | 实测通过 | 实测通过 | CB 字体与自定义正交投影初始化成功，本轮未核验画面 | 已插桩，输入与反馈待实测 |
| Lunar Client（Genesis） | 实测通过 | 实测通过 | NAMED 覆盖层初始化成功，本轮未核验画面 | 暂无 NAMED 聊天发送入口 |

Forge + OptiFine 的结果只适用于组合实例。单独安装 OptiFine 的环境尚未验证。

### 2026-12-29 冷启动与热 attach 记录（UTC+8）

**冷启动。** [17:58 的采样](VERIFICATION_LOG.md#2026-12-29-1758-cheatbreaker-与-lunar-client-实测记录)显示，两端均完成桥接和覆盖层初始化。CB 记录了 `ticks=141`、`renders=674`，Lunar 记录了 `ticks=65`、`overlays=666`。[19:28–19:31 的复测](VERIFICATION_LOG.md#2026-12-29-19281931-最新-jar-实测)还确认 CB 聊天发送目标类已插桩。

**热 attach。** 两端均在未带 `-javaagent` 启动的进程上用 JDK 17 执行 attach，退出码均为 0。两份日志均有 `agent start (hot-inject)` 和 `AAC agent installed (hot-inject)`。

| 客户端与进程 | 时间 | 重转换和初始化日志 | 三次采样 |
| --- | --- | --- | --- |
| [CB，PID 73844](VERIFICATION_LOG.md#热-attach-实测cheatbreaker-189)（Java 25） | 20:15–20:16 | `retransformed 2 class(es)`，`cb bridge installed`，`cb overlay ready` | `ticks` 92 → 190 → 289，`renders` 435 → 885 → 1335 |
| [Lunar，PID 20080](VERIFICATION_LOG.md#热-attach-实测lunar-client-189)（JDK 17.0.19） | 20:31–20:32 | `retransformed 8 class(es)`，`mode=NAMED env=LUNAR`，`overlay ready` | `ticks` 97 → 197 → 297，`overlays` 1147 → 2377 → 3607，`renders=0` |

CB 的 `renders` 统计 `clientRender`，Lunar 的 `overlays` 统计 `guiRender`。两端的 tick 和对应渲染回调都在持续运行。进世界后的 HUD、ClickGUI 首帧和 3D 绘制仍待核验。

### 功能 Hook 接线矩阵

下表按源码列出各端的接线范围。“已接入”表示已有对应代码路径，游戏内效果仍需实测。“NAMED 候选”表示已注册目标，尚未确认 Lunar 实际加载的方法能否匹配。

| 功能 | Vanilla | Forge | Lunar | CheatBreaker | 当前边界 |
| --- | --- | --- | --- | --- | --- |
| NameProtect | Overlay | Overlay | Overlay | Overlay | 只在 AAC 名称标签、目标信息、决斗信息和好友列表中替换与已配置真名匹配的文本；不会自动从游戏读取真名，原版聊天和 Tab 列表未接入。各客户端复用同一 OverlayRenderer，实际画面仍需验证。 |
| Friends | Overlay | Overlay | Overlay | Overlay | 好友列表最多显示 8 名；启用 `highlight` 后，好友名称标签和雷达点使用好友色。名单需由用户配置，游戏侧不会自动填充；空名单不显示好友列表。实际画面仍需验证。 |
| AntiBot 的 ESP 过滤 | 已接入 | 已接入 | 已接入 | 未接入 | 启用后，`VanillaBridge.espTargets()` 从 ESP 目标列表中排除判定为机器人的玩家。过滤准确性待实测。 |
| 快捷栏（hotbar）动作 | 已接入 | 已接入 | 已接入 | 源码已接，未实测 | CB 的 `applyHotbar()` 有选槽和使用路径：自动工具/武器切换，以及若干物品模块选槽后尝试使用；需在世界内核验动作和按键释放。 |
| 背包护甲动作 | 已接入 | 已接入 | 已接入 | 源码已接，未实测 | CB `manageInventory()` 仅在玩家自己的容器及绑定完整时，对候选护甲尝试一次 Shift-click；装备/替换效果未实测。当前无先卸下旧护甲步骤。 |
| Refill | 已接入 | 已接入 | 已接入 | 未实现自动动作 | CB 会读取 `refill` 并进入管理路径，但 `manageInventory()` 没有调用补货选择或执行逻辑，需手动补货。 |
| `packetSend` / `packetReceive` | 已接入 | 已接入 | NAMED 候选 | 未接入 | 出站仅覆盖单参数 `sendPacket`；`packetReceive` 仅在入站聊天处理方法 `handleChat` 入口通知，不是通用收包 hook。CB 的 `network1889(CB)` 返回空计划。 |
| 入站聊天过滤（`chatReceive`） | 未接入 | 未接入 | 未接入 | 未接入 | 当前没有 `chatReceive` hook。Vanilla/Forge/Lunar 的 `handleChat` 只触发 `packetReceive` 通知，未调用 ChatFilter；CB 没有通用网络 hook。过滤模块和规则设置存在不代表游戏聊天已过滤。 |
| Blink / FakeLag 与 `packetCancel` | 已接入 | 已接入 | NAMED 候选 | 未接入 | 两模块共用真实出站包队列。`VanillaBridge` 成功入队后才取消原发送，联机时序待实测。 |
| Xray | 已接入 | 已接入 | 已接入 | 未接入 | agent 调用 `renderBlockCancel`，由 [CoreBridge](../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java) 按方块白名单判定。设置变化后不会自动重建区块。 |
| Chams | 已接入 | 已接入 | 已接入 | 未接入 | agent 发出 `renderEntity` 和 `renderEntityReturn` 通知，[VanillaBridge](../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java) 负责单次可见着色和正常返回时的 GL 状态恢复。 |
| CB 聊天发送 hook | — | — | — | 已插桩，未实机输入 | `patched` 日志确认目标类已改写；`.help` 等命令及普通聊天行为仍待进世界实测，见[CB 聊天 Hook 调查](CB_CHAT_HOOK.md)。 |
| 内部回调属性键 | 共用 | 共用 | 共用 | 共用 | agent 和游戏侧的内部回调键在运行时构造；扫描仍报告 7 条 `property keys` 命中，来自 5 个不同配置/诊断键（同一键可在多个类重复计数）。扫描器将其列为需处理项；项目发布审阅可逐项记录接受处置，不能表述为扫描器已判定无风险。 |

四端共用 [OverlayRenderer](../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java)。验证 NameProtect 和 Friends 时需预先提供真名和好友名单。只设置别名而未提供真名时，名称仍按原文显示。名单为空时，游戏内不显示好友列表。

### 已核对的入口

| 客户端 | tick 入口 | HUD / GUI 渲染入口 |
| --- | --- | --- |
| Vanilla | `ave#s()V` | `avo#a(F)V`、`axu#a(IIF)V` |
| Forge + OptiFine | `Minecraft#func_71407_l()V` | `GuiIngame#func_175180_a(F)V`、`GuiScreen#func_73863_a(IIF)V` |
| Lunar Client | `Minecraft#runTick()V` | `GuiIngame#renderGameOverlay(F)V`、`GuiScreen#drawScreen(IIF)V` |
| CheatBreaker | `Minecraft#runTick()V` | `Minecraft#runGameLoop()V` |

复测命令和逐端检查点见[发布前检查清单](RELEASE_CHECKLIST.md)；CB 的混淆名与注入记录见[CB 实测记录](CB_FINDINGS.md)。

## 回调、桥接与聊天命令边界

Vanilla、Forge 和 Lunar 分别使用 OBF、SRG 和 NAMED 映射。`VanillaBridge` 可读取盔甲、药水效果、准星目标和附近玩家。Lunar 的网络入口仍需核对实际加载的类和方法，热 attach 成功不能确认所有候选都已命中。

| CB 2026.11.0 桥接项 | [CbBridge](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) 中的实现 | 限制与待验证项 |
| --- | --- | --- |
| [按键](CB_KEYBINDING.md) | 已绑定玩家、世界、界面和 GameSettings，支持读取攻击、使用、前进和跳跃键。 | `keys=true/true` 只确认攻击键和前进键字段，四个动作仍需逐键核对。 |
| [盔甲与药水](CB_ARMOR_POTIONS.md) | 已按运行时确认的字段读取盔甲槽、耐久和药水效果并接入 HUD。 | 对照游戏画面逐项核验。 |
| 快捷栏选槽与使用 | `applyHotbar()` 为 `auto_gap`、`auto_heal`、`throw_pot`、`auto_eat`、`auto_item`、`throw_debuff`、`auto_pearl` 选择快捷栏物品并尝试使用。`auto_tool` 和 `auto_weapon` 可切换槽位。 | 只在世界中且没有打开界面时执行。九个槽位的选择、物品使用和按键释放仍待实测。 |
| 背包护甲与补货 | `manageInventory()` 在玩家自身容器且必要字段/方法均绑定时，根据 `auto_armor` 或 `armor_switch` 选择候选，每次最多尝试一次 Shift-click。 | 这是源码执行路径，不是实机验证结论；装备/替换效果待测，且没有先卸下旧护甲的独立步骤。`refill` 只参与入口判断，当前没有自动补货动作。 |
| [实体列表](CB_WORLD_ENTITIES.md) | 已绑定列表字段。 | 核对附近实体和坐标。 |
| [准星目标](CB_TARGET_FIELDS.md) | `CbBridge` 已实现指定字段绑定，失败时扫描候选，并尝试读取目标名称、生命与距离。 | 进世界确认实际命中字段、目标切换和无目标时的清空行为。 |

Vanilla 和 Forge + OptiFine 的[聊天命令](COMMAND_HOOKS.md)包括 `.help`、`.toggle`、`.modules`、`.profile`、`.lang`；入口已接线，游戏内行为仍按冒烟步骤验证。CB 的[聊天发送 hook](CB_CHAT_HOOK.md)已有 `patched` 日志，但 `CbBridge.chat()` 为空，命令拦截、反馈和普通聊天放行均未端到端实测。`packetReceive` 只在 `handleChat` 入口发出回调通知，不负责过滤或处理聊天内容；CB 没有通用网络 hook 计划。

### 出站队列的适用条件

[网络 Hook](NETWORK_HOOKS.md) 在单参数 `sendPacket(Packet)` 入口先通知 `packetSend`，再同步调用 `packetCancel`。只有返回 `Boolean.TRUE` 才跳过原发送。`VanillaBridge` 仅在客户端线程、当前连接有效且成功入队时返回该值。

Blink 和 FakeLag 共用一个最多保存 **512 个真实出站包引用**的队列。两者同时命中时只入队一次，队首的两项等待条件都解除后才按入队顺序重发。队满时新包直接放行，可能先于队内的包发出。断线、切换世界或更换连接会清空旧队列，重发失败的包不重试。实际联机时序和重连行为仍待验证。

## 世界渲染状态

Vanilla、Forge 和 Lunar 共用以下[渲染 Hook](RENDER_HOOKS.md)。CB 尚未接入这些世界渲染入口。Xray 和 Chams 的画面效果均待进世界实测。

- **Xray** 由 agent 先通知方块状态和位置（`renderBlock`、`renderBlockPos`），再调用 `renderBlockCancel`。在使用 `VanillaBridge` 的客户端上，`CoreBridge` 注册白名单判定函数。无法解析方块 ID 时保留原渲染。切换开关或修改设置后，区块刷新和关闭后的地形恢复仍待核验。
- **Chams** 的实体入口与正常返回通知经 `GameRuntime` 和 `CoreBridge` 转给 `VanillaBridge`。目前只对可见模型着色一次，没有额外绘制遮挡色。异常退出时不会触发返回通知，后续同线程的 tick 或覆盖层回调只能尝试恢复遗留的 GL 状态。
- **其他标记** 仍有绘制限制。Block ESP、Search 和 Spawner Finder 目前只在屏幕上绘制 2D 投影，HUD Tracers 也只绘制投影后的方框和追踪线。Storage ESP、Item ESP、Bed Plates、Trajectories 和 Hitboxes 的世界空间 3D 绘制尚未完成。详见[已知问题](KNOWN_ISSUES.md)。

## M4 / M5 规划与未验证组合

路线图中的 M4 和 M5 都是规划项，尚无可用于兼容性结论的实测记录。下列组合均未验证：

| 规划项 | 计划组合或范围 | 状态 |
| --- | --- | --- |
| M4 | Badlion Client、Feather Client、Fabric | 未验证 |
| M4 | Forge 的其他版本、CB 1.7.10、Lunar 新版 | 未验证 |
| M5 | Minecraft 1.7.10 及其他除已记录 1.8.9 外的版本组合（至 26.x） | 未验证 |

实测范围仅限本文开头列出的四种 1.8.9 客户端环境。API 中存在某个版本或客户端标识，不代表该组合已经接入或通过测试。详见[路线图](ROADMAP.md)。

## 已知限制

- Lunar 可能重新生成类名、成员名或使用新的类加载器；客户端更新后需要重新验证注入、桥接成员和聊天入口。
- CheatBreaker 的类名和成员名会随构建变化；本文的 CB 结论只对应 2026.11.0。
- CB 与 Lunar 的热 attach 记录仅覆盖注入、初始化和回调。各项游戏内验证步骤见[游戏内验证计划](IN_WORLD_TEST_PLAN.md)。
- Fabric、Badlion、Feather、单独安装的 OptiFine，以及 1.8.9 以外未列出的客户端和版本尚未进行真实集成测试。

Panic 触发后可关闭模块，已安装的 hook 仍会保留。`aac.nolog=true` 可关闭 agent/core 文件日志，周期统计仍写入标准输出。

**属性键去明文。** `Hooks`、`BytecodePatcher`、`GameRuntime` 和 `CoreBridge` 已改为在运行时构造内部回调属性键。[JAR 扫描记录](ANTI_DETECTION_AUDIT.md#7-agent-jar-扫描结果2026-12-29)中的 `property keys` 从 20 条降至 7 条，剩余命中来自 5 个不同的配置与诊断键，同一键在不同类中会分别计数。扫描结果仅适用于受检 JAR，不能据此推断客户端或服务端的检测结果。

[核心微基准](BENCHMARKS.md)记录了模块 tick、HUD 格式化与 ESP 方框投影的测量结果，无法据此推算各客户端帧率。[参考项目审计](REFERENCES.md)和[专题文档](refs/)用于核对设计与许可，兼容性结论以各客户端实测为准。
