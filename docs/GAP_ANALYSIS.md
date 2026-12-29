# AAC 模块接线与功能缺口

当前注册 **97 个模块**。按 [WIRING_STATUS.md](WIRING_STATUS.md) 的口径去重，**41 个**已有桥接调用、绘制入口或自驱动动作，**56 个**待桥接。以下按源码统计，实机验证范围以 [路线图](ROADMAP.md) 和 [已知问题](KNOWN_ISSUES.md) 为准。

## 已完成

- ✅ **模块注册**。[Modules.java](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 的 `createAll()` 创建 97 个模块，`ids()` 列出 97 个唯一 ID。
- ✅ **HUD 开关门控**。[OverlayRenderer.java](../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java) 通过 `hudVisible` 控制 8 个组件的显示。涉及的模块有 `watermark`、`coords_fps`、`text_gui`、`potion_status`、`armor_status`、`target_indicator`、`radar`、`keystrokes`。正常游戏中只绘制已启用的组件，编辑器允许预览关闭的组件，方便调整布局。
- ✅ **CB 按键绑定**。[CbBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) 已按 `GameSettings` 字段绑定攻击、使用、前进和跳跃，并读取按下状态。只有找不到跳跃字段时，才按键码查找缺失的移动键绑定。详见 [CB 按键核对记录](CB_KEYBINDING.md)。
- ✅ **i18n 键名对齐**。用 Python 的 `json.load` 读取 [en_us.json](../modules/aac-core/src/main/resources/assets/aac/lang/en_us.json) 和 [zh_cn.json](../modules/aac-core/src/main/resources/assets/aac/lang/zh_cn.json)，两份文件各有 **431 个顶层键**，键名集合完全一致。

## P0 核实 CheatBreaker 数据源

以 Minecraft 1.8.9、CB 2026.11.0 为核对基线。CB 的 `tick()` 调用 `RootState.tick()`，没有执行 [VanillaBridge.java](../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java) 的专用接线。下列限制仅针对 CB。

| 数据或接口 | 源码现状 | 待确认或补齐 |
| --- | --- | --- |
| `espTargets()` | `ensureWorld()` 检查列表首个元素的坐标字段，据此推测哪个列表存放实体，首次查找失败后不会重试。目标宽、高和生命值固定为 0.6、1.8 和 20。 | [实体集合静态核查](CB_WORLD_ENTITIES.md) 已列出候选字段。需实机核对实体、玩家类型、坐标和属性，覆盖首次列表为空和切换世界时的雷达与连线显示。 |
| 盔甲 `fillArmor()` | 只调用 `clearAll()`。 | 确认装备槽与耐久字段，验证穿戴、换装和卸下后的显示。 |
| 药水 `fillPotions()` | 只调用 `clear()`。 | 确认效果列表、名称、等级和剩余时间，验证效果到期后及时消失。 |
| 准星目标 | `hasTarget()`、`targetName()`、`targetHealth()` 固定返回 `false`、`null`、`-1.0`。 | 接入准星实体，核对切换目标和移开准星时的 HUD。 |
| 聊天反馈 | `chat()` 为空，`notify()` 只转调它。 | 补齐本地提示，分别验证命令反馈和普通聊天。 |

## P1 补齐游戏入口与模块桥接

### 世界渲染 hook 已有入口，游戏侧绘制与过滤尚未实现

[HookPlan.worldRender1889()](../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java) 已声明方块和实体渲染入口，[AacAgent](../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java) 已注册这些目标。[GameRuntime.onHook()](../modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java) 尚未处理 `renderBlock` 和 `renderEntity`。现有 `tracers` 只在 HUD 上投影并绘制二维框和连线。

按 [渲染方案](RENDER_HOOKS.md)，优先接入 `xray` 的方块过滤、`chams` 的实体着色和 `block_esp` 的世界空间绘制。验收时检查关闭模块或切换世界后，方块显示和渲染状态能否恢复。

### 聊天命令 hook 已有拦截方案，本地命令分发尚未接通

`HookPlan.chat1889()` 已声明 Vanilla / Forge 的 `sendChatMessage` 入口，[BytecodePatcher](../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java) 已有条件返回逻辑。游戏侧尚未注册 `aac.chat` 命令处理函数，缺少处理函数时消息会继续发送。当前不能依赖聊天栏拦截 AAC 命令。

按 [聊天命令方案](COMMAND_HOOKS.md) 验证 `.toggle sprint` 只在本地执行并显示反馈，命令文本不发往服务器，普通消息照常发送，反馈不会再次触发命令。

### 待桥接清单（56 个）

[接线状态](WIRING_STATUS.md) A 表列出 28 个 Vanilla 桥接 ID。Overlay 共接入 9 个 ID，包含 8 个 HUD 门控和单独由 `drawEsp()` 读取的 `tracers`。5 个自驱动模块中，`aim_assist` 已计入 Vanilla，另计 `auto_clicker`、`w_tap`、`right_clicker`、`sprint` 4 个。因此待桥接数为 **97 − 28 − 9 − 4 = 56**。

C 表中扣除已接入的 `tracers` 后有 52 个待桥接 ID。对照注册表补入 `auto_item`、`inventory_manager`、`friends`、`macros` 共 4 个。下表按模块的 `category()` 归类，每个 ID 只列一次。

| 分类 | 注册数 | 待桥接数 | 待桥接 ID |
| --- | ---: | ---: | --- |
| 战斗 | 18 | 3 | `anti_bot`、`anti_fireball`、`silent_aura` |
| 移动 | 16 | 8 | `strafe`、`fake_lag`、`scaffold`、`auto_pearl`、`block_in`、`safe_walk`、`blink`、`mlg` |
| 渲染 | 25 | 22 | `hitboxes`、`chams`、`xray`、`storage_esp`、`item_esp`、`bed_plates`、`trajectories`、`freelook`、`nametags`、`clear_water`、`block_overlay`、`hit_color`、`inventory_blur`、`player_esp`、`block_esp`、`cape`、`search`、`anti_debuff`、`freecam`、`projectiles`、`spawner_finder`、`rearview` |
| 物品栏 | 14 | 10 | `auto_armor`、`auto_tool`、`auto_totem`、`chest_stealer`、`refill`、`inventory_cleaner`、`armor_switch`、`throw_debuff`、`auto_item`、`inventory_manager` |
| 世界 | 8 | 5 | `fast_place`、`fastbreak`、`auto_respawn`、`auto_reconnect`、`panic` |
| HUD | 16 | 8 | `compass`、`clock`、`reach_display`、`scoreboard`、`chat_filter`、`name_protect`、`friends`、`macros` |
| **合计** | **97** | **56** | |

- **渲染与 HUD** 还缺实体和方块数据、相机控制、界面效果及部分组件的绘制入口。已接入开关的组件仍需逐项核对设置，例如雷达范围固定为 32 格，坐标行只显示坐标和朝向，未显示 FPS。
- **战斗、移动与世界** 需要把场景数据和事件传给模块，并执行模块返回的决策。断线重连还需要世界外的界面事件。
- **物品栏** 需要读取槽位并执行选取、交换、整理和使用操作。`inventory_cleaner` 的 `onTick()` 只读取计数，不计为自驱动。
- **聊天、好友与宏** 还缺消息过滤、名称替换、好友提示和高亮，以及按键触发与聊天文本展开。

## P2 客户端回归与版本覆盖

- **1.8.9 回归**。路线图记录了 Vanilla、Forge + OptiFine、Lunar 和 CB 的注入与界面首次绘制结果。按 [客户端回归说明](CLIENT_REGRESSION.md) 复查 Forge 和 Lunar，并按构建记录各模块开关、数据缺失和切换世界时的表现。
- **扩展覆盖**。CB 1.7.10、其他游戏版本及新版 Lunar 仍需验证。按路线图 M4/M5 分别核对 Fabric、Badlion、Feather 和更多 Forge 版本的映射、入口与代表性模块行为。
