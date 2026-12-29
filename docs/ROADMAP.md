# AAC 路线图

里程碑在达到对应验收条件后标记为完成。路线图用于说明项目方向，不代表日期或发行承诺。

## M0 — 工程基础

- 建立多模块 Gradle 项目结构和共享约定。
- 提供可复现的本地构建和基础 CI 流程。按各子项目 `src/test/java` 下的 `*Test.java` 文件统计，提交 `681ee25` 中有 226 个测试类（提交 `0b2c185` 中为 215 个）。
- 明确平台接入、功能模块、GUI/HUD、配置和本地化的模块边界。

**验收：** 干净检出后可按文档命令完成构建；CI 执行同一构建；模块职责和 Java/工具链要求已有文档说明。

## M1 — Minecraft 1.8.9 注入（✅ 已完成）

2026-12-29 17:58，CheatBreaker（CB）和 Lunar Client 的 1.8.9 复测通过。本次仅验证了注入、桥接、tick 回调和渲染初始化，详见[实测记录](VERIFICATION_LOG.md#2026-12-29-1758-cheatbreaker-与-lunar-client-实测记录)。

**历史实测记录**

- ✅ Vanilla、Forge + OptiFine、Lunar Client 和 CheatBreaker 四种客户端均通过 `premain` 冷启动和热 attach 注入实测，并实测 HUD 与 ClickGUI 渲染。
- ✅ CheatBreaker（CB）2026.11.0 桥接安装及自带 `FontRenderer`、自定义正交投影的 HUD 与 ClickGUI 首次绘制已验证。详见 [README 实测记录](../README.md#当前状态)。
- ✅ CB 攻击、使用、前进、跳跃键位已实测通过；字段核对记录见 [CB 按键桥接文档](CB_KEYBINDING.md)。

**验收：** 四客户端注入和界面首次绘制实测通过。各模块在四种客户端上的逐项可用性仍待验证。

## M2 — 核心模块、界面、配置档案与本地化（✅ 基础阶段已完成）

- ✅ [Modules.java](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 中的 `Modules.createAll()` 创建 99 个模块，`Modules.ids()` 列出 99 个唯一 ID。各模块的游戏桥接进度见[功能矩阵](FEATURE_MATRIX.md)。
- ✅ ClickGUI 提供分类浏览、搜索、模块启停、设置调整与重置、快捷键绑定、语言和配置档案切换。
- ✅ HUD 现有 13 个可拖动控件，新增 Clock（本地时钟）、Compass（指南针）、ReachDisplay（最近命中距离）、DuelInfo（决斗信息）和 Friends（好友列表）。编辑器支持拖动和重置布局，布局保存在 `hud.json`。
- ✅ 配置档案支持保存、加载和校验模块开关、设置与按键绑定；切换档案时先保存当前档案。
- ✅ [en_us.json](../modules/aac-core/src/main/resources/assets/aac/lang/en_us.json) 和 [zh_cn.json](../modules/aac-core/src/main/resources/assets/aac/lang/zh_cn.json) 各有 438 个顶层键，键名完全一致，涵盖所有模块的名称和说明，以及 AimAssist 的 `setting.switch_margin` 和 `setting.sticky_ticks`。
- ✅ 已整理[接线状态](WIRING_STATUS.md)、[缺口分析](GAP_ANALYSIS.md)、[渲染 Hook](RENDER_HOOKS.md)、[聊天命令 Hook](COMMAND_HOOKS.md) 和 [CB 按键桥接](CB_KEYBINDING.md)文档。

**验收：** 以上基础实现与文档已具备；模块逐项接线及跨客户端回归属于后续工作。

## M3 — 渲染、HUD 与客户端桥接（进行中）

2026-12-29 17:58，CB 和 Lunar 复测通过，范围仅限注入、桥接、tick 回调和渲染初始化。[日志](VERIFICATION_LOG.md#2026-12-29-1758-cheatbreaker-与-lunar-client-实测记录)记录了 CB 的 674 次 `clientRender` 回调和 Lunar 的 666 次 `guiRender` 回调。仅凭这些计数无法确认 HUD、ClickGUI 或 3D 世界的实际绘制效果。

| 项目与状态 | 实现范围与待验证事项 | 相关文件 |
| --- | --- | --- |
| ✅ HUD 显示门控 | `OverlayRenderer.visibleWidgets` 通过 `HudVisibilityModel.visible` 按模块开关控制 13 个控件。编辑器允许预览已关闭模块的控件，未知控件始终隐藏。实际显示内容仍取决于游戏数据。 | `OverlayRenderer.java`、[HUD 控件](HUD_WIDGETS.md) |
| ✅ CB 实体列表绑定 | `CbBridge.ensureWorld()` 已绑定实体列表字段，可通过 `f_()` 读取实体名称。仍需在附近有实体时核对列表内容和坐标。 | `CbBridge.java`、[实体列表分析](CB_WORLD_ENTITIES.md) |
| ✅ CB 盔甲和药水 HUD | `fillArmor()` 读取四个盔甲槽的装备和剩余耐久，`fillPotions()` 读取有效药水效果的名称、等级和剩余时间。 | `CbBridge.java`、[运行时探测记录](CB_ARMOR_POTIONS.md#运行时实测补充已接入-cbbridge) |
| ✅ 聊天命令 hook（1.8.9 OBF/SRG） | Vanilla/OptiFine 和 Forge 已接入本地命令。`.toggle sprint` 等命令由客户端拦截并执行，普通聊天照常发送。CB 尚未接入。 | [聊天命令 Hook](COMMAND_HOOKS.md) |
| ✅ Forge / Lunar 1.8.9 回归脚本已创建 | 脚本检查注入、tick hook、桥接和 overlay 初始化。尚无 Forge 脚本实测记录。Lunar 和 CB 已有[冷启动实测记录](VERIFICATION_LOG.md)，Lunar 脚本回归结果仍待核实。 | [Forge 脚本](../tools/regression/forge-1.8.9.ps1)、[Lunar 脚本](../tools/regression/lunar-1.8.9.ps1)、[回归说明](CLIENT_REGRESSION.md) |
| ❌ 3D 世界绘制 | 目前仅接通 agent 的世界渲染 hook 管线，`VanillaBridge` 统计方块回调次数并缓存实体。Xray、Chams、Block ESP、Storage ESP、Item ESP、Bed Plates、Trajectories 和 Hitboxes 均待实现 3D 绘制。HUD Tracers 只在屏幕空间绘制。 | [渲染 Hook](RENDER_HOOKS.md)、[缺口分析](GAP_ANALYSIS.md) |
| ❌ CB 准星目标信息 | 尚未定位 `hitResult` 字段。需进入世界，分别对准空处、方块和实体，确认字段及结果类型，再接入目标名称和生命值显示。 | `CbBridge.java`、[准星目标探测方案](CB_TARGET_FIELDS.md) |

**验收：** 逐项核对 HUD、准星目标和本地命令，确认普通聊天正常发送。在 Vanilla、Forge 和 Lunar 的 1.8.9 字节码中核对世界渲染 hook 的唯一匹配，逐项验证 3D 效果，确认关闭模块或切换世界后无绘制残留。分别保留 Forge 和 Lunar 可复核的脚本回归记录。

## M4 — 更多客户端与加载器（规划中，未实测）

计划适配 Badlion Client 和 Feather Client，验证 Fabric，并扩展 Forge 的版本覆盖；CB 1.7.10、其他 Minecraft 版本以及 Lunar 新版尚未验证。上述新增组合均未实测。验收时按客户端、加载器和游戏版本记录启动、界面、档案及代表性模块的测试结果。

## M5 — Minecraft 版本扩展（规划中，未实测）

计划逐步覆盖 1.7.10 至 26.x，目前仅实测过 1.8.9；CB 1.7.10 和其他未记录的版本组合不视为已支持。后续将逐版适配共用模块和界面，验证启动与代表性功能，并记录兼容性限制。

## M6 — 检测韧性与性能

- 持续改善已支持环境中的兼容性、运行稳定性和性能。
- 对启动、渲染和模块更新负载进行分析，并处理已测得的瓶颈。
- [2026-12-29 实测记录](VERIFICATION_LOG.md)中，Lunar 和 CB 的 `avgTickMs` 在当天较早的采样中分别为 60.46 ms 和 52.66 ms，在 17:58 复测时分别为 56.28 ms 和 53.43 ms。该指标反映相邻 tick 回调的平均间隔，无法据此推算 AAC 的执行耗时。帧时间和模块开销仍需按[性能测量方法](PERFORMANCE.md)在相同场景下对比。

**验收：** 已支持目标的兼容性矩阵有记录并通过；没有已知的严重重复性帧时间或启动回归；矩阵中发现的问题均有修复或明确限制。
