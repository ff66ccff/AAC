# AAC 兼容性矩阵

本文记录 Minecraft 1.8.9 的客户端集成状态。`premain` 指通过 `-javaagent` 冷启动，`attach` 指游戏启动后通过 `agentmain` 热注入。README 和 `VERIFICATION_LOG.md` 记录的四个已实测客户端是 Vanilla、Forge + OptiFine 组合实例、Lunar Client Genesis，以及 CheatBreaker（CB）2026.11.0。四端都记录了 `premain`、热 attach 和 HUD / ClickGUI 绘制；这不等于所有模块都已逐项验证。

`Modules.ids()` 中有 **99 个**模块 ID；用 Python 统计 `en_us.json` 得到 **438 个**顶层翻译键。两项都是注册或资源规模，不能单独证明对应功能已在每个客户端中工作。

## 1.8.9 客户端 × 功能矩阵

| 客户端与构建 | `premain` | `attach` | HUD 渲染 | ClickGUI | 本地聊天命令 | CB 键位 | CB 实体列表 | CB 盔甲 / 药水 | CB 目标信息 | 世界渲染 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Vanilla（官方 1.8.9） | ✅ 已实测 | ✅ 已实测 | ✅ 已实测 | ✅ 已实测 | OBF hook 已接入，`.help`、`.toggle`、`.modules`、`.profile`、`.lang` 可由本地命令处理 | — | — | — | — | 世界渲染 hook / 回调收集已接入；3D 绘制未完成 |
| Forge + OptiFine（1.8.9 组合实例） | ✅ 已实测 | ✅ 已实测 | ✅ 已实测 | ✅ 已实测 | SRG hook 已接入，同上；结果只覆盖该组合实例 | — | — | — | — | 世界渲染 hook / 回调收集已接入；3D 绘制未完成 |
| Lunar Client（Genesis，1.8.9） | ✅ 已实测 | ✅ 已实测 | ✅ 已实测 | ✅ 已实测 | 当前实测为 NAMED；现有 OBF/SRG hook 未覆盖 NAMED 聊天入口，未验证 | — | — | — | — | `VanillaBridge` 可收集相关回调；3D 绘制未完成 |
| CheatBreaker（CB 2026.11.0） | ✅ 已实测 | ✅ 已实测 | ✅ 已实测 | ✅ 已实测；使用 CB `FontRenderer` 和自定义正交投影 | 未接入；本地聊天命令未验证 | 攻击、使用、前进、跳跃键位已通过运行时实测 | 字段已绑定；附近实体的列表内容和坐标未验证 | 已接入；盔甲槽、耐久和药水 Map 字段已通过运行时探测确认 | 未验证；`hitResult` 字段和结果类型尚未定位 | CB 世界绘制未接入 |

“已实测”表示有 README 或 `VERIFICATION_LOG.md` 的客户端级记录；“已接入”表示代码或映射已经接线，仍可能需要运行时数据验证。Forge + OptiFine 的结果不代表独立 OptiFine 实例已经单独验证。

### 已核对的入口

| 客户端 | tick 入口 | HUD / GUI 渲染入口 |
| --- | --- | --- |
| Vanilla | `ave#s()V` | `avo#a(F)V`、`axu#a(IIF)V` |
| Forge + OptiFine | `Minecraft#func_71407_l()V` | `GuiIngame#func_175180_a(F)V`、`GuiScreen#func_73863_a(IIF)V` |
| Lunar Client | `Minecraft#runTick()V` | `GuiIngame#renderGameOverlay(F)V`、`GuiScreen#drawScreen(IIF)V` |
| CheatBreaker | `Minecraft#runTick()V` | `Minecraft#runGameLoop()V` |

复测命令和逐端检查点见[发布前检查清单](RELEASE_CHECKLIST.md)；CB 的混淆名与注入记录见[CB 实测记录](CB_FINDINGS.md)。

## 回调、桥接与聊天命令边界

Vanilla 和 Forge 分别使用 OBF、SRG 映射接入 tick、HUD 和 GUI 渲染入口。Lunar 的实测构建使用 NAMED 命名空间，HUD / ClickGUI 初始化和绘制有记录，但现有聊天 hook 仍只注册 OBF/SRG 目标，因此不能把 Lunar 的聊天命令视为已接入。CB 通过 `runGameLoop` 进入绘制路径，HUD / ClickGUI 使用 CB 自身的字体和投影换算。

`VanillaBridge` 可读取盔甲、药水效果、准星目标和附近玩家，并已接入世界渲染回调收集；实际 3D 世界效果仍未完成。CB 的 `CbBridge` 已绑定玩家、世界、界面、GameSettings 和点击操作；攻击、使用、前进、跳跃键位已通过运行时检查。CB 盔甲和药水读取已按运行时字段接入 HUD。实体列表字段已经找到，但还没有在附近存在实体时核对列表内容和坐标。CB 的准星目标接口目前仍返回无目标结果，等待进入世界后探测 `hitResult`。

1.8.9 本地聊天命令只覆盖 Vanilla / OptiFine 的 OBF 路径和 Forge 的 SRG 路径。普通聊天放行，点号命令由 hook 在聊天发送方法入口判断并拦截；CB 尚无聊天 hook。详见[聊天命令 Hook](COMMAND_HOOKS.md)。

## 世界渲染状态

agent 的世界渲染 hook 管线已经接通，`VanillaBridge` 可以收集方块和实体回调，但 Xray、Chams、Block ESP、Storage ESP、Item ESP、Bed Plates、Trajectories、Hitboxes 等 3D 效果尚未完成。HUD Tracers 属于屏幕空间绘制，不能替代世界空间绘制。CB 当前没有对应的世界绘制接线。详见[已知问题](KNOWN_ISSUES.md)和[渲染 Hook](RENDER_HOOKS.md)。

## M4 / M5 规划与未验证组合

路线图中的 M4 和 M5 都是规划项，未产生可用于兼容性结论的实测记录。下列组合应标为**未验证**：

| 规划项 | 计划组合或范围 | 状态 |
| --- | --- | --- |
| M4 | Badlion Client、Feather Client、Fabric | 未验证 |
| M4 | Forge 的其他版本、CB 1.7.10、Lunar 新版 | 未验证 |
| M5 | Minecraft 1.7.10–26.x 中除已记录的 1.8.9 外的版本组合 | 未验证 |

因此，当前验证基线只有上表列出的四个 1.8.9 客户端环境。API 中存在某个版本或客户端标识，不代表该组合已经接入或通过测试。详见[路线图](ROADMAP.md)。

## 已知限制

- Lunar 可能重新生成类名、成员名或使用新的类加载器；客户端更新后需要重新验证注入、桥接成员和聊天入口。
- CheatBreaker 的类名和成员名会随构建变化；本文的 CB 结论只对应 2026.11.0。
- CB 实体列表内容、准星目标信息和聊天命令仍未验证或接入。
- Fabric、Badlion、Feather，以及 1.8.9 以外未列出的客户端和版本尚未进行真实集成测试。
