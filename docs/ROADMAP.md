# AAC 路线图

里程碑在达到对应验收条件后标记为完成。路线图用于说明项目方向，不代表日期或发行承诺。

## M0 — 工程基础

- 建立多模块 Gradle 项目结构和共享约定。
- 提供可复现的本地构建和基础 CI 流程。本次按各子项目 `src/test/java` 下的 `*Test.java` 文件统计，工作目录中共有 219 个测试类（提交 `0b2c185` 中为 215 个）。
- 明确平台接入、功能模块、GUI/HUD、配置和本地化的模块边界。

**验收：** 干净检出后可按文档命令完成构建；CI 执行同一构建；模块职责和 Java/工具链要求已有文档说明。

## M1 — Minecraft 1.8.9 注入（✅ 已完成）

- ✅ Vanilla、Forge + OptiFine、Lunar Client 和 CheatBreaker 四种客户端均通过 `premain` 冷启动和热 attach 注入实测，并实测 HUD 与 ClickGUI 渲染。
- ✅ CheatBreaker（CB）2026.11.0 桥接安装及自带 `FontRenderer`、自定义正交投影的 HUD 与 ClickGUI 首次绘制已验证。详见 [README 实测记录](../README.md#当前状态)。
- ✅ CB 攻击、使用、前进、跳跃键位已实测通过；字段核对记录见 [CB 按键桥接文档](CB_KEYBINDING.md)。

**验收：** 四客户端注入和界面首次绘制实测通过。各模块在四种客户端上的逐项可用性仍待验证。

## M2 — 核心模块、界面、配置档案与本地化（✅ 基础阶段已完成）

- ✅ 核心注册表含 99 个模块（含 `duel_info` 和新增的 `no_click_delay`）；`Modules.createAll()` 与 `Modules.ids()` 数量一致。模块清单见 [Modules.java](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 和[功能矩阵](FEATURE_MATRIX.md)。注册数量不等同于 99 个模块都已完成游戏桥接。
- ✅ ClickGUI 提供分类浏览、搜索、模块启停、设置调整与重置、快捷键绑定、语言和配置档案切换。
- ✅ HUD 现有 13 个可拖动控件，新增 Clock（本地时钟）、Compass（指南针）、ReachDisplay（最近命中距离）、DuelInfo（决斗信息）和 Friends（好友列表）。编辑器支持拖动和重置布局，布局保存在 `hud.json`。
- ✅ 配置档案支持保存、加载和校验模块开关、设置与按键绑定；切换档案时先保存当前档案。
- ✅ 经 Python 核对，`Modules.ids()` 中的 99 个模块 ID 互不重复。`en_us.json` 和 `zh_cn.json` 各有 438 个顶层键，键名完全一致，涵盖所有模块的名称和说明，以及 AimAssist 新增的 `setting.switch_margin` 和 `setting.sticky_ticks`。
- ✅ 已整理[接线状态](WIRING_STATUS.md)、[缺口分析](GAP_ANALYSIS.md)、[渲染 Hook](RENDER_HOOKS.md)、[聊天命令 Hook](COMMAND_HOOKS.md) 和 [CB 按键桥接](CB_KEYBINDING.md)文档。

**验收：** 以上基础实现与文档已具备；模块逐项接线及跨客户端回归属于后续工作。

## M3 — 渲染、HUD 与客户端桥接（进行中）

| 进展 | 涉及文件 | 验收标准 |
| --- | --- | --- |
| 3D 世界渲染尚未完成。agent 的世界渲染 hook 和 `VanillaBridge` 的方块、实体回调收集已就绪。Xray、Chams、Block ESP、Storage ESP、Item ESP、Bed Plates、Trajectories 和 Hitboxes 仍需实现 3D 绘制。 | `modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java`、`AacAgent.java`、`BytecodePatcher.java`；`modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java`、`OverlayRenderer.java`、`VanillaBridge.java`；`modules/aac-core/src/main/java/dev/aac/core/modules/`；`docs/RENDER_HOOKS.md`、`docs/KNOWN_ISSUES.md` | 1.8.9 映射目标在 Vanilla/Forge 与 Lunar 实际字节码中唯一命中；上述效果完成世界绘制、过滤或着色，切换世界或关闭模块后无残留。HUD Tracers 属于屏幕空间绘制，不能替代这项验收；当前剩余验收是完成 3D 绘制并记录客户端结果。 |
| ✅ 13 个 HUD 控件均由 `OverlayRenderer.hudVisible` 按对应模块开关控制。 | `OverlayRenderer.java`、`Modules.java` | 游戏中关闭模块即隐藏对应控件。开启后若没有命中记录或决斗数据，ReachDisplay 和 DuelInfo 分别显示 `Reach --` 和 `No duel`。编辑器绕过模块开关，新增的 5 个控件均可借助占位文本调整布局。 |
| ✅ CB 盔甲和药水数据已接入 HUD。 | `CbBridge.java`、[CB 运行时探测记录](CB_ARMOR_POTIONS.md#运行时实测补充已接入-cbbridge) | `fillArmor()` 从 `InventoryPlayer` 的四个盔甲槽读取装备和剩余耐久。`fillPotions()` 从玩家的药水 `Map` 字段读取效果、等级和剩余时间。两个方法都先清空对应模型，读取时跳过空槽、空条目和已过期的效果。 |
| CB 准星目标尚未接入，实体列表内容待验证。 | `CbBridge.java`、[准星目标](CB_TARGET_FIELDS.md)、[世界字段](CB_FIELDS_WORLD.md) | 进入世界后，在运行时对比未命中、命中方块和命中实体时的 `hitResult`，确认字段和结果类型，再接入 `hasTarget()`、`targetName()` 和 `targetHealth()`。另需核对实体列表中的对象和坐标。 |
| Minecraft 1.8.9 的 Vanilla/OptiFine 和 Forge 已通过 OBF/SRG 聊天 hook 支持本地命令。CB 聊天 hook 尚未接入。 | `modules/aac-agent/src/main/java/dev/aac/agent/HookSpec.java`、`BytecodePatcher.java`、`HookPlan.java`、`AacAgent.java`、`Hooks.java`；`modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java`、`CoreBridge.java`、`VanillaBridge.java`；`modules/aac-core/src/main/java/dev/aac/core/RootState.java`、`command/`；`docs/COMMAND_HOOKS.md` | `.toggle sprint` 等命令在 1.8.9 OBF/SRG 入口执行并拦截原消息，普通聊天照常发送；已覆盖 hook 参数、布尔分支、反馈不递归及无玩家/世界时安全路径。CB 和其他客户端仍需分别接入并实测。 |
| 增加 Forge 与 Lunar 的自动回归脚本，检查注入、hook 匹配和关键界面路径。 | 新增 `tools/regression/forge-1.8.9.ps1`、`tools/regression/lunar-1.8.9.ps1` 和 `docs/CLIENT_REGRESSION.md`；`modules/aac-agent/src/test/java/dev/aac/agent/` | 脚本能在目标环境启动测试实例、收集注入日志并对必需 hook 做匹配断言；非零退出能报告失败原因；Forge 与 Lunar 均有可重复的通过记录，且不把 HUD 首次绘制通过误报为所有模块通过。 |

## M4 — 更多客户端与加载器（规划中，未实测）

计划适配 Badlion Client 和 Feather Client，验证 Fabric，并扩展 Forge 的版本覆盖；CB 1.7.10、其他 Minecraft 版本以及 Lunar 新版尚未验证。上述新增组合均未实测。验收时按客户端、加载器和游戏版本记录启动、界面、档案及代表性模块的测试结果。

## M5 — Minecraft 版本扩展（规划中，未实测）

计划逐步覆盖 1.7.10 至 26.x，目前仅实测过 1.8.9；CB 1.7.10 和其他未记录的版本组合不视为已支持。后续将逐版适配共用模块和界面，验证启动与代表性功能，并记录兼容性限制。

## M6 — 检测韧性与性能

- 持续改善已支持环境中的兼容性、运行稳定性和性能。
- 对启动、渲染和模块更新负载进行分析，并处理已测得的瓶颈。

**验收：** 已支持目标的兼容性矩阵有记录并通过；没有已知的严重重复性帧时间或启动回归；矩阵中发现的问题均有修复或明确限制。
