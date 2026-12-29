# AAC 功能接线缺口分析

本报告按源码现状核对，重点区分“已注册/有模型”“桥接读取或操作游戏状态”和“渲染器实际绘制”。模块注册不代表功能已在游戏内接通。

## 注册模块清单（57 个）

以下分组与 `Modules.createAll()` 注释顺序一致；ID 取 `Modules.ids()`，分类依据对应模块的 `category()`。计数为战斗 16、移动 11、渲染 11、物品栏 8、世界 7、HUD 4，共 57。

| 分类 | 注册 ID（顺序与源码一致） |
| --- | --- |
| 战斗 | `aim_assist`, `auto_clicker`, `hit_select`, `w_tap`, `velocity`, `no_hit_delay`, `reach`, `right_clicker`, `triggerbot`, `anti_bot`, `anti_fireball`, `backtrack`, `lag_range`, `jump_reset`, `auto_block`, `sprint_reset` |
| 移动 | `sprint`, `strafe`, `no_jump_delay`, `fake_lag`, `bridge_assist`, `scaffold`, `anti_afk`, `auto_pearl`, `block_in`, `timer`, `no_slow` |
| 渲染 | `fullbright`, `tracers`, `hitboxes`, `pitch_lock`, `chams`, `xray`, `storage_esp`, `item_esp`, `bed_plates`, `trajectories`, `freelook` |
| 物品栏 | `auto_armor`, `auto_tool`, `throw_pot`, `auto_heal`, `auto_totem`, `auto_eat`, `chest_stealer`, `refill` |
| 世界 | `chat_spammer`, `fast_place`, `fastbreak`, `time_changer`, `weather_changer`, `auto_respawn`, `auto_reconnect` |
| HUD | `target_indicator`, `potion_status`, `armor_status`, `text_gui` |

### VanillaBridge 实际接线

`VanillaBridge` 中可见的模块专用读取、调用或判断如下（按 ID 去重）：`aim_assist`（注入目标提供者）、`hit_select`、`jump_reset`、`backtrack`、`auto_heal`、`throw_pot`、`auto_eat`、`timer`、`time_changer`、`weather_changer`、`bridge_assist`、`anti_afk`、`no_jump_delay`、`chat_spammer`、`triggerbot`、`fullbright`、`velocity`、`no_hit_delay`、`reach`、`lag_range`。这些接线分别覆盖目标/攻击判定、tick 操作或游戏字段写入；出现模块名不等于完整实现其所有设置和行为。`VanillaBridge` 还实现 `GameApi`，包含位置、朝向、生命值/受伤时间、按键、点击、聊天等 API 的反射绑定。

`OverlayRenderer` 实际使用 `EspModel` 与 `CameraMath` 绘制 `tracers` 的 2D ESP 框和连线；HUD 渲染路径直接使用 `KeystrokesModel`、`TextGuiModel`、`ArmorStatusModel`、`PotionStatusModel`、`TargetInfoModel`、`RadarModel`。其中装备、药水和准星目标快照由 `VanillaBridge` 的 `HudSource` 提供，`OverlayRenderer.updateHudModels()` 读取并刷新；按键 HUD 从按键状态更新。目标信息、雷达和文本 GUI 的渲染代码存在，但不能据此推断每项都有独立注册开关或完整数据源。源码中 `NameTagsModel` 等其它 HUD 模型未见由该渲染器调用。

## 已有模型或模块文件、但渲染/桥接未接通

已检查 `modules/aac-core/src/main/java/dev/aac/core/modules/` 下 `*Model.java`。以下模型未见在 `OverlayRenderer`、`VanillaBridge` 或 `CbBridge` 中接入相应的实际数据/绘制路径；模型可提供纯计算或状态结构，不代表游戏功能已实现：

- 渲染模型：`SilentAuraModel`、`ChamsModel`、`BlockEspModel`、`BoxOutlineModel`、`StorageEspModel`、`ItemEspModel`、`BedPlatesModel`、`TrajectoryModel`、`XrayModel`。其中 `ChamsModule`、`StorageEspModule`、`ItemEspModule`、`BedPlatesModule`、`TrajectoriesModule` 已注册，但在所查桥接/渲染代码中没有对应接线；`SilentAuraModel` 没有注册模块。
- 其它渲染几何/规则：除已由 Tracers 绘制使用的 `EspModel` 外，`CameraMath` 仅配合上述 Tracers 路径；没有发现它驱动其它 ESP 模型。`HitboxesModule` 虽注册，未见 `OverlayRenderer` 绘制碰撞箱。
- HUD 模型：`CompassModel`、`CoordsFpsModel`、`NameTagsModel`、`ReachDisplayModel`、`ScoreboardModel`、`TargetIndicatorModel`。`TargetIndicatorModule` 已注册，但注册和模型存在本身不构成游戏 HUD 接线。`InventoryCleanerModel` 位于 inventory 包，也未见对应的注册模块或游戏物品栏接线。
- 其它独立模型：`FreeLookModel`、`SafeWalkModel`。`FreeLookModule` 已注册，但检查到的桥接没有模型驱动的相机视角接线；`SafeWalkModel` 也没有相应注册项或游戏侧方块查询接线。

已有模型文件清单可直接对照本节及 `modules/aac-core/src/main/java/dev/aac/core/modules/`；实现接线前应先确认模块行为、输入数据来源和绘制入口，不应把纯模型测试通过当成游戏内功能完成。

## CheatBreaker（CB）桥接缺口

`CbBridge` 目前是独立桥接，安装 `OverlayRenderer` 时传入的 `HudSource` 为 `null`；tick 路径主要调用 `RootState.get().tick()`。依据 `docs/CB_FIELDS_MORE.md` 与 `docs/CB_WIRING_PLAN.md`，当前待接项目如下：

| 项目 | 已知依据/缺口 |
| --- | --- |
| `playerHealth()` | 仍回默认值 `20`。计划从玩家 DataWatcher 的索引 6 读取，并以已确认的 health getter 交叉验证。 |
| `playerHurtTime()` | 仍回 `0`；需绑定玩家继承链中的 hurtTime 字段。 |
| `fps()` | 仍回 `0`；需绑定 Minecraft 实例的 `fpsCounter`。该字段是逐帧累加、周期发布并清零的计数。 |
| `espTargets()` | 尚未定位并接入世界玩家实体列表；需核实 WorldClient 实际类名/字段、排除本地玩家，并提供空列表回退。 |
| 盔甲 HUD | `fillArmor()` 尚无 CB 物品栏/盔甲槽/耐久数据读取。 |
| 药水 HUD | `fillPotions()` 尚无活动效果集合及效果名称、等级、持续时间读取。 |
| 准星目标 HUD | CB 尚未实现 `HudSource` 的 `targetName()`、`targetHealth()`、`hasTarget()`；计划中的未知值分别为 `null`、`-1`、`false`。 |
| 输入绑定 | 当前键码 getter、按下状态 getter，以及按动作字段定位前进/跳跃键的计划未完成；固定键码在用户重绑后可能失准。 |
| 其它 tick 模块 | 计划指出 Jump Reset 还需前进键、着地状态和跳跃方法；消耗品模块还需快捷栏物品识别、选槽和使用操作。仅接入生命值/受伤时间不会自动完成这些能力。 |

字段名来自特定 CB 2026.11.0 分析，更新 CB 后必须重新核对。详细依据、未决名称差异和验证步骤见 `docs/CB_FIELDS_MORE.md`、`docs/CB_WIRING_PLAN.md`；这里不把计划项描述成已实现。

## 版本与客户端覆盖

源码和功能矩阵的目标是 Minecraft 1.8.9。`VanillaBridge`/`NameResolver` 有 OBF、SRG、NAMED 命名解析路径，文档描述 Vanilla/OptiFine、Forge、保留 MCP 名称的 Lunar，以及单独的 CB 桥接；这是 1.8.9 运行环境的适配说明，不等于对其它游戏版本或客户端完成验证。

在本次检查的源码中，未发现 Minecraft 1.7.10 至 26.x 的版本专用桥接，也未发现 Fabric、Badlion、Feather 的专用桥接或适配实现。因此这些版本/客户端当前应标记为未实现（也未据此声称兼容）。相关边界以 `modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java`、`CbBridge.java` 和 `NameResolver.java` 为准。

## 下一步优先级

### P0：补齐现有目标环境的可用数据与核心接线

1. 按 CB 字段计划接入 health、hurtTime、fps 和可变按键绑定；对缺失成员保留安全回退，并验证玩家重生/世界切换后绑定仍指向当前对象。文件：`modules/aac-game/src/main/java/dev/aac/game/CbBridge.java`、`docs/CB_FIELDS_MORE.md`、`docs/CB_WIRING_PLAN.md`。
2. 为 CB 实现 `HudSource`，接入玩家列表、盔甲、药水和准星目标数据，再把 `this` 传给 `OverlayRenderer`；覆盖世界退出清空和目标缺失情形。文件：`modules/aac-game/src/main/java/dev/aac/game/CbBridge.java`、`modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java`、`modules/aac-game/src/main/java/dev/aac/game/HudSource.java`。
3. 根据现有反射能力逐项验证已接线模块的真机读写效果和失败回退，优先检查 `VanillaBridge` 中已出现的模块以及其 tick/点击调用路径。文件：`modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java`、`modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java`。

### P1：把已注册但无游戏侧实现的功能变成可验证的功能

1. 先为每个已注册但未见接线的模块定义游戏数据入口、操作入口和缺失能力，再分批实现；优先处理已声明模型/模块的 `chams`、`storage_esp`、`item_esp`、`bed_plates`、`trajectories`、`hitboxes`、`xray`。文件：`modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java`、`modules/aac-core/src/main/java/dev/aac/core/modules/render/`、`modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java`、`OverlayRenderer.java`。
2. 完成已有 HUD 模型到界面的数据和绘制接线，并明确注册/开关语义；包括坐标/FPS、指南针、名字标签、距离显示、目标指示等当前未见接入的模型。文件：`modules/aac-core/src/main/java/dev/aac/core/modules/hud/`、`modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java`、`VanillaBridge.java`。
3. 为模型和桥接建立对应测试/真机验收，避免将默认值或空数据误判为成功。文件：`modules/aac-core/src/test/java/dev/aac/core/modules/`、`modules/aac-game/src/test/`（若该测试目录尚不存在，按项目结构补建）。

### P2：扩展版本与客户端覆盖

1. 先确定目标版本及加载器矩阵，再按版本建立隔离的名称映射和桥接，不复用 1.8.9 字段假设；当前 1.7.10–26.x 尚未实现。文件：`modules/aac-game/src/main/java/dev/aac/game/NameResolver.java`、`modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java`，以及新增的版本适配代码。
2. 对 Fabric、Badlion、Feather 分别确认注入入口、类映射和 HUD/输入接口后再实现、验证；当前没有对应专用适配。文件：`modules/aac-game/src/main/java/dev/aac/game/`（新增客户端适配类与入口）及对应构建配置。

## 核对文件

- `docs/FEATURE_MATRIX.md`
- `docs/MODULES.md`
- `modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java`
- `modules/aac-core/src/main/java/dev/aac/core/modules/**/*Model.java`
- `modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java`
- `modules/aac-game/src/main/java/dev/aac/game/CbBridge.java`
- `modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java`
- `docs/CB_FIELDS_MORE.md`
- `docs/CB_WIRING_PLAN.md`
