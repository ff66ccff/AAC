# AAC 兼容性矩阵

本文记录 Minecraft 1.8.9 客户端的兼容性。`premain` 指通过 `-javaagent` 冷启动，`attach` 指游戏启动后通过 `agentmain` 热注入。

`Modules.ids()` 包含 **99 个唯一模块 ID**，`en_us.json` 包含 **441 个顶层翻译键**。HUD 注册表包含 **13 个控件**：`watermark`、`coords`、`arraylist`、`potions`、`armor`、`target_info`、`radar`、`keystrokes`、`clock`、`compass`、`reach_display`、`duel_info`、`friends`。这些数量说明代码与资源的规模，不代表每项功能都已在各客户端逐项验证。

## 1.8.9 客户端 × 功能矩阵

“最近验证”列引用[实测记录](VERIFICATION_LOG.md)中该客户端最新一轮记录。注明“历史实测”的项目有较早的实际绘制记录；“已接入”表示代码或映射已就绪，不等于该客户端上的效果已经验证。

| 客户端与构建 | 最近验证（日期、方式与范围） | `premain` | `attach` | HUD（13 控件） | ClickGUI | 本地聊天命令 | CB 键位 | CB 实体列表 | CB 盔甲 / 药水 | CB 目标信息 | 世界 3D 渲染 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Vanilla（官方 1.8.9） | 日期未记录；历史记录覆盖冷启动、热注入及 HUD / ClickGUI 实际绘制 | ✅ 历史实测 | ✅ 历史实测 | ✅ 有 HUD 实际绘制记录；13 个控件未逐项验收 | ✅ 有实际绘制记录 | OBF hook 已接入：`.help`、`.toggle`、`.modules`、`.profile`、`.lang` | — | — | — | — | 世界渲染 hook 已接入并收集回调；3D 绘制未完成 |
| Forge + OptiFine（1.8.9 组合实例） | 日期未记录；历史记录覆盖冷启动、热注入及 HUD / ClickGUI 实际绘制 | ✅ 历史实测 | ✅ 历史实测 | ✅ 有 HUD 实际绘制记录；13 个控件未逐项验收 | ✅ 有实际绘制记录 | SRG hook 已接入，支持与 Vanilla 相同的命令 | — | — | — | — | 世界渲染 hook 已接入并收集回调；3D 绘制未完成 |
| Lunar Client（Genesis，1.8.9） | 2026-12-29 17:58 `premain`；验证注入、桥接、渲染初始化和 tick 循环 | ✅ 本轮实测 | ✅ 历史实测 | 渲染回调 / overlay 初始化已验证；实际绘制及 13 个控件未验证 | 初始化已验证；实际绘制未验证 | NAMED 聊天入口未覆盖，命令未验证 | — | — | — | — | `VanillaBridge` 可收集回调；3D 绘制未完成 |
| CheatBreaker（CB 2026.11.0） | 2026-12-29 17:58 `premain`；验证注入、桥接、渲染初始化和 tick 循环；聊天 hook 另有 patched 日志记录 | ✅ 本轮实测 | ✅ 历史实测 | overlay 初始化已验证；实际绘制及 13 个控件未验证 | 使用 CB 字体和自定义正交投影的初始化已验证；实际绘制未验证 | `HookPlan.cheatbreakerChat1889` 已接入；`agent.log` 有 patched 记录，`.help` 等命令待进世界和聊天界面手测 | 攻击、使用、前进、跳跃键位字段已接入读取；文档记录为静态分析确认 | 列表字段已绑定；附近实体列表内容和坐标待验证 | 已接入 HUD；盔甲槽、耐久及药水 Map 字段已运行时确认 | 未接入；`hitResult` 字段和结果类型尚未定位 | CB 世界绘制尚未接入 |

**目前没有证据证明 Lunar 或 CB 在 2026-12-29 17:58 这轮实际画出了 HUD 或 ClickGUI。** 该轮的初始化日志和回调计数不能代替画面核验。CB 聊天 hook 的 patched 日志只证明目标类被改写，不能证明 `.help` 已在游戏内拦截成功；仍需进入世界和聊天界面手测。Vanilla 与 Forge + OptiFine 的历史绘制记录不代表 13 个 HUD 控件都已逐个验收。

Forge + OptiFine 的实测仅适用于该组合实例；单独安装 OptiFine 的环境尚未验证。

### 已核对的入口

| 客户端 | tick 入口 | HUD / GUI 渲染入口 |
| --- | --- | --- |
| Vanilla | `ave#s()V` | `avo#a(F)V`、`axu#a(IIF)V` |
| Forge + OptiFine | `Minecraft#func_71407_l()V` | `GuiIngame#func_175180_a(F)V`、`GuiScreen#func_73863_a(IIF)V` |
| Lunar Client | `Minecraft#runTick()V` | `GuiIngame#renderGameOverlay(F)V`、`GuiScreen#drawScreen(IIF)V` |
| CheatBreaker | `Minecraft#runTick()V` | `Minecraft#runGameLoop()V` |

复测命令和逐端检查点见[发布前检查清单](RELEASE_CHECKLIST.md)；CB 的混淆名与注入记录见[CB 实测记录](CB_FINDINGS.md)。

## 回调、桥接与聊天命令边界

Vanilla 和 Forge 分别通过 OBF、SRG 映射接入 tick、HUD 和 GUI 渲染入口。Lunar 当前实测构建使用 NAMED 命名空间；有 overlay 初始化和回调记录，但实际绘制尚未验证。现有聊天 hook 只注册 OBF / SRG 目标，因此 Lunar 聊天命令未接入。CB 通过 `runGameLoop` 进入绘制路径，overlay 初始化使用 CB 自身的字体和投影换算；这不构成实际绘制验证。

HUD 注册表和渲染器定义了上述 13 个控件。`VanillaBridge` 可读取盔甲、药水效果、准星目标和附近玩家，并已接入世界渲染回调收集；方块渲染入口也已接入 `BlockPos` 参数 hook。CB 的 `CbBridge` 已绑定玩家、世界、界面、GameSettings 和点击操作。CB 的攻击、使用、前进、跳跃键位字段已接入读取；文档记录为静态分析确认；盔甲与药水读取已按运行时字段接入 HUD。CB 实体列表字段已绑定，但附近实体列表内容和坐标尚未核实。CB 准星目标仍未接入，接口目前返回无目标结果，`hitResult` 仍待在游戏世界中探测。

1.8.9 本地聊天命令已接入 Vanilla / OptiFine 的 OBF 路径、Forge 的 SRG 路径，以及 CB 2026.11.0 的 `HookPlan.cheatbreakerChat1889` 入口。hook 在聊天发送方法入口判断并拦截点号命令，普通聊天放行；CB 的 patched 日志已确认，实际输入 `.help` 等命令仍待进世界和聊天界面手测。Lunar 尚未接入对应聊天入口。详见[聊天命令 Hook](COMMAND_HOOKS.md)和[CB 聊天 Hook 调查](CB_CHAT_HOOK.md)。

## 世界渲染状态

agent 已接入世界渲染 hook，方块渲染入口包含 `BlockPos` 参数 hook；`VanillaBridge` 目前只统计方块渲染回调次数并缓存实体。Xray、Chams、Block ESP、Storage ESP、Item ESP、Bed Plates、Trajectories、Hitboxes 等 3D 效果尚未完成。HUD Tracers 只在屏幕上绘制投影后的方框和追踪线，不代表世界 3D 渲染已完成。CB 尚未接入世界绘制。详见[已知问题](KNOWN_ISSUES.md)和[渲染 Hook](RENDER_HOOKS.md)。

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
- CB 实体列表字段虽已绑定，但内容和坐标仍待实测；准星目标和世界绘制尚未接入。聊天 hook 已接入且有 patched 日志记录，`.help` 等命令的实际行为仍待手测。
- Fabric、Badlion、Feather、单独安装的 OptiFine，以及 1.8.9 以外未列出的客户端和版本尚未进行真实集成测试。

Panic 模块和按键触发路径已实现，但不能据此认定所有 hook 都会卸载或每条回调都停止。平滑与抖动能力包含在核心模型和模块设置中，不代表各客户端的游戏内效果均已验证。`aac.nolog=true` 可关闭 agent/core 文件日志；标准输出统计不受此设置控制。
