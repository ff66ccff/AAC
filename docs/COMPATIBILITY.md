# AAC 兼容性矩阵

本文记录 Minecraft 1.8.9 客户端的兼容性。`premain` 指通过 `-javaagent` 冷启动，`attach` 指游戏启动后通过 `agentmain` 热注入。

`Modules.ids()` 包含 **99 个唯一模块 ID**，`en_us.json` 包含 **441 个顶层翻译键**。HUD 注册表包含 **13 个控件**：`watermark`、`coords`、`arraylist`、`potions`、`armor`、`target_info`、`radar`、`keystrokes`、`clock`、`compass`、`reach_display`、`duel_info`、`friends`。这些数量说明代码与资源的规模，不代表每项功能都已在各客户端逐项验证。

## 1.8.9 客户端 × 功能矩阵

Vanilla 和 Forge + OptiFine 的冷启动、热 attach 和界面绘制沿用 [README](../README.md#当前状态) 与[历史记录](VERIFICATION_LOG.md#四客户端注入实测历史)，没有新测试日期。CB 与 Lunar 的[冷启动](VERIFICATION_LOG.md#2026-12-29-1758-cheatbreaker-与-lunar-client-实测记录)和热 attach 均在 2026-12-29 有独立日志。

| 客户端与构建 | `premain` | 热 attach | HUD 与 ClickGUI | 本地聊天命令 |
| --- | --- | --- | --- | --- |
| Vanilla（官方） | 历史实测通过 | 历史实测通过 | 有绘制记录，13 个控件未逐项验收 | OBF 入口已接入 |
| Forge + OptiFine | 历史实测通过 | 历史实测通过 | 有绘制记录，13 个控件未逐项验收 | SRG 入口已接入 |
| CheatBreaker（CB 2026.11.0） | 通过 | 通过 | CB 字体与自定义正交投影初始化成功，本轮未核验画面 | 已插桩，输入与反馈待实测 |
| Lunar Client（Genesis） | 通过 | 通过 | NAMED 覆盖层初始化成功，本轮未核验画面 | 暂无 NAMED 聊天发送入口 |

Forge + OptiFine 的结果只适用于组合实例。单独安装 OptiFine 的环境尚未验证。

### 2026-12-29 热 attach 记录（UTC+8）

两端都在未带 `-javaagent` 启动的进程上测试，attach 返回 0。两份日志均有 `agent start (hot-inject)` 和 `AAC agent installed (hot-inject)`。

| 客户端与进程 | 时间 | 重转换和初始化日志 | 三次采样 |
| --- | --- | --- | --- |
| [CB，PID 73844](VERIFICATION_LOG.md#热-attach-实测cheatbreaker-189)（Java 25） | 20:15–20:16 | `retransformed 2 class(es)`，`cb bridge installed`，`cb overlay ready` | `ticks` 92 → 190 → 289，`renders` 435 → 885 → 1335 |
| [Lunar，PID 20080](VERIFICATION_LOG.md#热-attach-实测lunar-client-189)（JDK 17.0.19） | 20:31–20:32 | `retransformed 8 class(es)`，`mode=NAMED env=LUNAR`，`overlay ready` | `ticks` 97 → 197 → 297，`overlays` 1147 → 2377 → 3607，`renders=0` |

CB 的 `renders` 统计 `clientRender`，Lunar 的 `overlays` 统计 `guiRender`。两次采样均未验证进世界后的 HUD、ClickGUI 或 3D 实际绘制。

### 功能 Hook 接线矩阵

下表描述源码中的接线范围，不代表对应客户端上的游戏内效果已通过实测。

| 功能 | Vanilla | Forge | Lunar | CheatBreaker | 当前边界 |
| --- | --- | --- | --- | --- | --- |
| Xray `renderBlockCancel` | 已接入 | 已接入 | 已接入 | 未接入 | [CoreBridge](../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java) 已接入白名单判定。设置变化后尚未自动重建区块，关闭后地形恢复待验证。 |
| Chams `renderEntity` / `renderEntityReturn` | 已接入 | 已接入 | 已接入 | 未接入 | [VanillaBridge](../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java) 已接入实体着色和正常返回时的 GL 状态恢复。异常退出后只能尝试延后清理。 |
| AntiBot 的 ESP 过滤 | 已接入 | 已接入 | 已接入 | 未接入 | `VanillaBridge.espTargets()` 启用过滤后排除判定为机器人的玩家，准确性待验证。 |
| `packetSend` / `packetReceive` | 已接入 | 已接入 | NAMED 候选 | 未接入 | 出站只覆盖单参数 `sendPacket`，入站只通知聊天处理方法 `handleChat`。 |
| `packetCancel` 与 Blink / FakeLag | 已接入 | 已接入 | NAMED 候选 | 未接入 | `packetSend` 通知后才判定取消。两模块共用出站队列，联机行为待实测。见[网络包 Hook](NETWORK_HOOKS.md)。 |
| CB 聊天发送 hook | — | — | — | 已插桩，未实机输入 | `patched` 日志确认目标类已改写；`.help` 等命令及普通聊天行为仍待进世界实测，见[CB 聊天 Hook 调查](CB_CHAT_HOOK.md)。 |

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

| CB 2026.11.0 桥接项 | 已接入 | 待验证 |
| --- | --- | --- |
| [按键](CB_KEYBINDING.md) | 已绑定玩家、世界、界面和 GameSettings，支持读取攻击、使用、前进和跳跃键。 | `keys=true/true` 只确认攻击键和前进键字段，四个动作仍需逐键核对。 |
| [盔甲与药水](CB_ARMOR_POTIONS.md) | 已按运行时确认的字段读取盔甲槽、耐久和药水效果并接入 HUD。 | 对照游戏画面逐项核验。 |
| [实体列表](CB_WORLD_ENTITIES.md) | 已绑定列表字段。 | 核对附近实体和坐标。 |
| [准星目标](CB_TARGET_FIELDS.md) | `CbBridge` 已实现指定字段绑定，失败时扫描候选，并尝试读取目标名称、生命与距离。 | 进世界确认实际命中字段、目标切换和无目标时的清空行为。 |

Vanilla/OptiFine 和 Forge 的[聊天命令](COMMAND_HOOKS.md)包括 `.help`、`.toggle`、`.modules`、`.profile`、`.lang`。CB 的[聊天发送 hook](CB_CHAT_HOOK.md)已有 `patched` 日志，`CbBridge.chat()` 仍为空。命令拦截、反馈和普通聊天放行待实测。CB 的独立聊天入口和主循环回调不覆盖通用网络包或世界渲染。

### 出站队列的适用条件

`VanillaBridge` 仅在客户端线程、当前连接有效且成功入队后取消原发送。队列最多保存 512 个出站包，Blink 与 FakeLag 同时命中时只入队一次，满足两项释放条件后按入队顺序重发。队满时放行新包，断线、切换世界或更换连接时清空旧队列。实际联机时序和重连行为仍待验证。

## 世界渲染状态

agent 已接入世界渲染 hook，方块渲染入口包含 `BlockPos` 参数 hook。Xray 的 `renderBlockCancel` 已由 `CoreBridge` 接线，适用于 Vanilla、Forge 和 Lunar；Chams 的实体入口与正常返回通知也已接入 `VanillaBridge`。两者都还没有完成进世界实测。Block ESP、Storage ESP、Item ESP、Bed Plates、Trajectories、Hitboxes 等 3D 绘制尚未完成。HUD Tracers 只在屏幕上绘制投影后的方框和追踪线，不代表世界 3D 渲染已完成。CB 尚未接入世界绘制。详见[已知问题](KNOWN_ISSUES.md)和[渲染 Hook](RENDER_HOOKS.md)。

## M4 / M5 规划与未验证组合

路线图中的 M4 和 M5 都是规划项，尚无可用于兼容性结论的实测记录。下列组合均未验证：

| 规划项 | 计划组合或范围 | 状态 |
| --- | --- | --- |
| M4 | Badlion Client、Feather Client、Fabric | 未验证 |
| M4 | Forge 的其他版本、CB 1.7.10、Lunar 新版 | 未验证 |
| M5 | Minecraft 1.7.10 及其他除已记录 1.8.9 外的版本组合（至 26.x） | 未验证 |

当前验证基线仅包括上表所列的四种 1.8.9 客户端环境。API 中存在某个版本或客户端标识，不代表该组合已经接入或通过测试。详见[路线图](ROADMAP.md)。

## 已知限制

- Lunar 可能重新生成类名、成员名或使用新的类加载器；客户端更新后需要重新验证注入、桥接成员和聊天入口。
- CheatBreaker 的类名和成员名会随构建变化；本文的 CB 结论只对应 2026.11.0。
- CB 与 Lunar 的热 attach 记录仅覆盖注入、初始化和回调。各项游戏内验证步骤见[游戏内验证计划](IN_WORLD_TEST_PLAN.md)。
- Fabric、Badlion、Feather、单独安装的 OptiFine，以及 1.8.9 以外未列出的客户端和版本尚未进行真实集成测试。

Panic 可以关闭模块，已安装的 hook 仍会保留。`aac.nolog=true` 可关闭 agent/core 文件日志，周期统计仍写入标准输出。

[核心微基准](BENCHMARKS.md)记录了模块 tick、HUD 格式化与 ESP 方框投影的测量结果，无法据此推算各客户端帧率。[反检测审计](ANTI_DETECTION_AUDIT.md#7-agent-jar-扫描结果2026-12-29)中的 JAR 严格扫描因明文属性键返回 1，源码中的属性键混淆尚未完成。[参考项目审计](REFERENCES.md)和[专题文档](refs/)用于核对设计与许可，兼容性结论以各客户端实测为准。
