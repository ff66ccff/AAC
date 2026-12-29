# AAC 路线图

里程碑在达到对应验收条件后标记为完成。路线图用于说明项目方向，不代表日期或发行承诺。

## M0 — 工程基础

- 建立多模块 Gradle 项目结构和共享约定。
- 提供可复现的本地构建和基础 CI 流程。
- 明确平台接入、功能模块、GUI/HUD、配置和本地化的模块边界。

**验收：** 干净检出后可按文档命令完成构建；CI 执行同一构建；模块职责和 Java/工具链要求已有文档说明。

## M1 — Minecraft 1.8.9 注入（✅ 已完成）

- ✅ Vanilla、Forge + OptiFine、Lunar Client 和 CheatBreaker 四种客户端均通过 `premain` 冷启动和热 attach 注入实测，并实测 HUD 与 ClickGUI 渲染。
- ✅ CheatBreaker（CB）2026.11.0 桥接安装及自带 `FontRenderer`、自定义正交投影的 HUD 与 ClickGUI 首次绘制已验证。详见 [README 实测记录](../README.md#当前状态)。
- ✅ CB 攻击、使用、前进、跳跃按键绑定已修复；字段核对记录见 [CB 按键桥接文档](CB_KEYBINDING.md)。

**验收：** 四客户端注入和界面首次绘制实测通过。各模块在四种客户端上的逐项可用性仍待验证。

## M2 — 核心模块、界面、配置档案与本地化（✅ 基础阶段已完成）

- ✅ 核心注册表含 97 个模块；`Modules.createAll()` 与 `Modules.ids()` 数量一致。模块清单见 [Modules.java](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 和[功能矩阵](FEATURE_MATRIX.md)。注册数量不等同于 97 个模块都已完成游戏桥接。
- ✅ ClickGUI 提供分类浏览、搜索、模块启停、设置调整与重置、快捷键绑定、语言和配置档案切换。
- ✅ HUD 提供按键、坐标、朝向和模块列表等组件；编辑器支持拖动和重置布局，布局保存在 `hud.json`。
- ✅ 配置档案支持保存、加载和校验模块开关、设置与按键绑定；切换档案时先保存当前档案。
- ✅ 简体中文和英文资源已覆盖 431 个一致的翻译键。
- ✅ 已整理桥接与缺口文档：[接线状态](WIRING_STATUS.md)、[缺口分析](GAP_ANALYSIS.md)、[渲染 Hook](RENDER_HOOKS.md)、[聊天命令 Hook](COMMAND_HOOKS.md) 和 [CB 按键桥接](CB_KEYBINDING.md)。这些文档记录的待接线项仍按下一阶段处理。

**验收：** 以上基础实现与文档已具备；模块逐项接线及跨客户端回归属于后续工作。

## M3 — 渲染、HUD 与客户端桥接（下一阶段）

| 待办 | 涉及文件 | 验收标准 |
| --- | --- | --- |
| 实现世界渲染 hook，先接 Xray 方块过滤、Chams 实体着色和方块 ESP 绘制。 | `modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java`、`AacAgent.java`、`BytecodePatcher.java`；`modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java`、`OverlayRenderer.java`、`VanillaBridge.java`；`modules/aac-core/src/main/java/dev/aac/core/modules/XrayModule.java`、`ChamsModule.java`、`BlockEspModule.java`；`docs/RENDER_HOOKS.md` | 1.8.9 映射目标能在 Vanilla/Forge 与 Lunar 实际字节码中唯一命中；Xray 开关与白名单能过滤并恢复方块，Chams 能按设置绘制且渲染状态恢复，方块 ESP 能随世界位置绘制；切换世界或关闭模块后无残留。为 hook 增加匹配和行为测试，并记录客户端结果。 |
| ✅ 已完成：`OverlayRenderer.hudVisible` 让 HUD 绘制按对应模块开关门控；编辑器模式仍显示全部组件供布局。 | `modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java`、`VanillaBridge.java`、`CbBridge.java`；`modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java`；`docs/WIRING_STATUS.md` | 非编辑器模式下对应模块关闭时不绘制，开启时按配置绘制；编辑器模式始终显示全部组件供布局。 |
| 将 CB `espTargets` 的读取改为经实测确认的精确字段绑定，替代猜测或 best-effort 取值。 | `modules/aac-game/src/main/java/dev/aac/game/CbBridge.java`；`docs/CB_FINDINGS.md`、`docs/CB_FIELDS_WORLD.md` | 对目标 CB 构建核对字段声明类、类型及访问路径；运行时读出的实体与坐标和游戏内目标一致，空值/字段不可用时安全回退；记录构建版本和实测结果。 |
| 接入聊天命令 hook，执行本地 AAC 命令并拦截命令文本发送；普通聊天照常发送。 | `modules/aac-agent/src/main/java/dev/aac/agent/HookSpec.java`、`BytecodePatcher.java`、`HookPlan.java`、`AacAgent.java`、`Hooks.java`；`modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java`、`CoreBridge.java`、`VanillaBridge.java`；`modules/aac-core/src/main/java/dev/aac/core/RootState.java`、`command/`；`docs/COMMAND_HOOKS.md` | `.toggle sprint` 等命令只在本地执行并显示反馈，不发送到服务器；普通聊天不被拦截；覆盖 hook 参数、布尔分支、反馈不递归及无玩家/世界时安全路径的测试，并实测 1.8.9 客户端。 |
| 增加 Forge 与 Lunar 的自动回归脚本，检查注入、hook 匹配和关键界面路径。 | 新增 `tools/regression/forge-1.8.9.ps1`、`tools/regression/lunar-1.8.9.ps1` 和 `docs/CLIENT_REGRESSION.md`；`modules/aac-agent/src/test/java/dev/aac/agent/` | 脚本能在目标环境启动测试实例、收集注入日志并对必需 hook 做匹配断言；非零退出能报告失败原因；Forge 与 Lunar 均有可重复的通过记录，且不把 HUD 首次绘制通过误报为所有模块通过。 |

## M4 — 更多客户端与加载器（规划中，未实测）

计划适配 Badlion Client 和 Feather Client，验证 Fabric，并扩展 Forge 的版本覆盖。上述新增组合均未实测。验收时按客户端、加载器和游戏版本记录启动、界面、档案及代表性模块的测试结果。

## M5 — Minecraft 版本扩展（规划中，未实测）

计划逐步覆盖 1.7.10 至 26.x，目前仅实测过 1.8.9。后续将逐版适配共用模块和界面，验证启动与代表性功能，并记录兼容性限制。

## M6 — 检测韧性与性能

- 持续改善已支持环境中的兼容性、运行稳定性和性能。
- 对启动、渲染和模块更新负载进行分析，并处理已测得的瓶颈。

**验收：** 已支持目标的兼容性矩阵有记录并通过；没有已知的严重重复性帧时间或启动回归；矩阵中发现的问题均有修复或明确限制。
