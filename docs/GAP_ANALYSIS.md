# AAC 模块接线与功能缺口

当前注册 **99 个模块**。按 [WIRING_STATUS.md](WIRING_STATUS.md) 的口径去重，**41 个**已有桥接调用、绘制入口或自驱动动作，**58 个**待桥接。以下按源码统计，实机验证范围以 [路线图](ROADMAP.md) 和 [已知问题](KNOWN_ISSUES.md) 为准。

## 已完成

- ✅ **模块注册**。[Modules.java](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 的 `createAll()` 创建 99 个模块，`ids()` 列出 99 个唯一 ID，包括 `duel_info` 和 `no_click_delay`。
- ✅ **本地聊天命令链路**。1.8.9 Vanilla/Forge 的出站聊天 hook 已按 OBF/SRG 映射接入，将点号命令交给 `RootState.handleChatMessage()` 和 `CommandRegistry`；例如 `.toggle sprint` 会本地执行并反馈，普通聊天继续发送。CB 尚未接入这条聊天 hook。
- ✅ **世界渲染 hook 与采集管线**。[HookPlan.worldRender1889()](../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java) 声明 `renderBlock`、`renderEntity` 目标，参数已由 `Hooks` 经 `GameRuntime`、`CoreBridge` 分发到 `VanillaBridge`；桥接回调累计方块调用并缓存实体。实际世界效果过滤和 3D 绘制仍是开放项。
- ✅ **CB 实体列表与名称绑定**。[CbBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) 已绑定世界实体列表字段 `IlIIIIIlIIlIllIIIIllIIIll` 和实体显示名方法 `f_()`；这表示字段与方法已接入，不代表 Xray、Chams 等世界效果已经实现。
- ✅ **HUD 开关门控与编辑器显示**。[OverlayRenderer.java](../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java) 在正常显示时按模块开关门控 HUD 组件；HUD 编辑器始终显示组件以便布局，这是设计行为。
- ✅ **CB 按键绑定**。[CbBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) 已读取攻击、使用、前进和跳跃按键绑定及按下状态，并有实测记录，详见 [CB 按键核对记录](CB_KEYBINDING.md)。
- ✅ **模块与资源键核对**。用 Python 解析 [Modules.ids()](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 得到 **99 个唯一模块 ID**；解析 [en_us.json](../modules/aac-core/src/main/resources/assets/aac/lang/en_us.json) 得到 **436 个顶层键**。中英文资源键名集合一致，并覆盖模块名称和说明键。

## P0：补齐 CB 准星目标 HUD 数据

以 Minecraft 1.8.9、CB 2026.11.0 为核对基线。CB 的 `tick()` 调用 `RootState.tick()`，没有执行 [VanillaBridge.java](../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java) 的专用接线。以下未完成项仅针对 CB。

| 数据或接口 | 源码现状 | 待补齐 |
| --- | --- | --- |
| 盔甲 `fillArmor()` | 已按运行时探测结果读取玩家背包对象、4 槽护甲数组及 ItemStack 名称/耐久方法；将损耗值换算为剩余耐久。每次先清空模型，空玩家、空槽或字段不可用时安全返回。 | CB 实机核对穿戴、换装和卸下后的显示。 |
| 药水 `fillPotions()` | 已按运行时探测结果读取 active potions Map 和 effect 的 id、duration、amplifier；使用 1.8.9 原版 id→名称表。每次先清空模型，空 Map/空效果或字段不可用时安全返回。 | CB 实机核对效果名称、等级、倒计时及到期消失。 |
| 准星目标与 hit-result | `targetName()` 返回 `null`、`targetHealth()` 返回 `-1.0`、`hasTarget()` 返回 `false`；准星 hit-result 字段、类型和实体命中成员尚未定位。 | 在无目标、方块命中和实体命中时运行时探测 hit-result，再接入目标查询并核对 HUD。 |

armor/potions 的字段映射及实测补充见 [CB Armor / Potion HUD](CB_ARMOR_POTIONS.md)；实体列表字段和名称方法已绑定，实体枚举及属性的运行时表现仍需回归核对，详见 [CB 世界实体核对](CB_WORLD_ENTITIES.md)。准星静态检查与运行时探测方案见 [CB 准星目标字段分析](CB_TARGET_FIELDS.md)。

## P1：接通世界效果与 CB 命令入口

### 世界效果过滤与 3D 绘制仍待实现

Agent 到 VanillaBridge 的方块和实体 render hook 管线及基础采集已就绪，但游戏侧还没有把这些回调用于实际世界过滤或绘制。`tracers` 目前仍是 HUD 上的二维投影框和连线，不等于世界空间效果已完成；3D 绘制仍在计划中。

按 [渲染方案](RENDER_HOOKS.md) 接入 `xray` 方块过滤、`chams` 实体着色和 `block_esp` 世界空间绘制，并检查关闭模块或切换世界后渲染状态能否恢复。Storage ESP、Item ESP、Bed Plates、Trajectories、Hitboxes 等世界效果也仍需逐项接入。

### CB 聊天命令 hook 尚未接入

`.toggle` 等本地命令已接入 1.8.9 Vanilla/Forge 的 OBF/SRG 聊天发送路径；CB 目前没有对应的聊天 hook 接线，因此 CB 中尚不能由此实现本地执行和阻止命令文本发往服务器。按 [聊天命令方案](COMMAND_HOOKS.md) 为 CB 接通入口，并分别验证本地反馈、命令拦截和普通聊天放行。

### 待桥接清单（58 个）

[接线状态](WIRING_STATUS.md) A 表列出 28 个 Vanilla 桥接 ID。Overlay 共接入 9 个 ID，包含 8 个 HUD 门控和单独由 `drawEsp()` 读取的 `tracers`。5 个自驱动模块中，`aim_assist` 已计入 Vanilla，另计 `auto_clicker`、`w_tap`、`right_clicker`、`sprint` 4 个。因此待桥接数为 **99 − 28 − 9 − 4 = 58**。`duel_info` 和 `no_click_delay` 均已注册，但没有对应 HUD 绘制或游戏侧消费接线，计入开放项。

C 表共列 58 个待桥接 ID。下表按模块的 `category()` 归类，每个 ID 只列一次；HUD 项包括 `duel_info` 和 `no_click_delay`。

| 分类 | 注册数 | 待桥接数 | 待桥接 ID |
| --- | ---: | ---: | --- |
| 战斗 | 18 | 3 | `anti_bot`、`anti_fireball`、`silent_aura` |
| 移动 | 16 | 8 | `strafe`、`fake_lag`、`scaffold`、`auto_pearl`、`block_in`、`safe_walk`、`blink`、`mlg` |
| 渲染 | 25 | 22 | `hitboxes`、`chams`、`xray`、`storage_esp`、`item_esp`、`bed_plates`、`trajectories`、`freelook`、`nametags`、`clear_water`、`block_overlay`、`hit_color`、`inventory_blur`、`player_esp`、`block_esp`、`cape`、`search`、`anti_debuff`、`freecam`、`projectiles`、`spawner_finder`、`rearview` |
| 物品栏 | 14 | 10 | `auto_armor`、`auto_tool`、`auto_totem`、`chest_stealer`、`refill`、`inventory_cleaner`、`armor_switch`、`throw_debuff`、`auto_item`、`inventory_manager` |
| 世界 | 8 | 5 | `fast_place`、`fastbreak`、`auto_respawn`、`auto_reconnect`、`panic` |
| HUD | 18 | 10 | `compass`、`clock`、`reach_display`、`scoreboard`、`chat_filter`、`name_protect`、`friends`、`macros`、`duel_info`、`no_click_delay` |
| **合计** | **99** | **58** | |

- **渲染与 HUD** 还缺实体和方块数据、相机控制、界面效果及部分组件的绘制入口。已接入开关的组件仍需逐项核对设置，例如雷达范围固定为 32 格，坐标行只显示坐标和朝向，未显示 FPS。
- **战斗、移动与世界** 需要把场景数据和事件传给模块，并执行模块返回的决策。断线重连还需要世界外的界面事件。
- **物品栏** 需要读取槽位并执行选取、交换、整理和使用操作。`inventory_cleaner` 的 `onTick()` 只读取计数，不计为自驱动。
- **聊天、好友与宏** 还缺消息过滤、名称替换、好友提示和高亮，以及按键触发与聊天文本展开。

## P2：客户端与版本覆盖

- **1.8.9 回归**。路线图记录了 Vanilla、Forge + OptiFine、Lunar 和 CB 的注入与界面首次绘制结果。按 [客户端回归说明](CLIENT_REGRESSION.md) 复查 Forge 和 Lunar，并按构建记录各模块开关、数据缺失和切换世界时的表现。
- **1.7.10 及扩展覆盖**。CB 1.7.10 尚未适配；其他游戏版本及新版 Lunar 也仍需验证。按路线图 M4/M5 分别核对 Fabric、Badlion、Feather 和更多 Forge 版本的映射、入口与代表性模块行为。
