# AAC 模块接线与功能缺口

[Modules.java](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 的 `createAll()` 与 `ids()` 对应 **99 个唯一模块 ID**。[en_us.json](../modules/aac-core/src/main/resources/assets/aac/lang/en_us.json) 有 **784 个顶层键**。

按[接线状态](WIRING_STATUS.md)统计，**46 个模块已接线，53 个待接线（含仅有配置或模型的模块）**。`VanillaBridge` 接入 28 个，`OverlayRenderer` 接入 14 个（13 个 HUD 控件和单独绘制的 `tracers`）。5 个自驱动模块通过自身的 `onTick` 执行动作，其中 `aim_assist` 也由 `VanillaBridge` 接入，统计时只计一次。

## 已完成

- ✅ **CB 盔甲和药水 HUD**　`CbBridge.fillArmor()` 已从四个装备槽读取盔甲名称和耐久。`fillPotions()` 已读取有效药水效果的名称、等级和剩余 tick 数。两者都已将数据写入对应的 [HUD 模型](CB_ARMOR_POTIONS.md)。
- ✅ **CB 实体列表与名称绑定**　`CbBridge.ensureWorld()` 已绑定实体列表字段 `IlIIIIIlIIlIllIIIIllIIIll`，并通过 `f_()` 读取实体名称。列表内容仍需在游戏中验证，见下方 P0。
- ✅ **CB 按键绑定**　已绑定攻击、使用、前进和跳跃键，详见[按键核对记录](CB_KEYBINDING.md)。
- ✅ **1.8.9 Vanilla/OptiFine 和 Forge 本地命令**　OBF/SRG 聊天 hook 将点号命令交给 `RootState.handleChatMessage()` 和 `CommandRegistry`，普通聊天照常发送。
- ✅ **13 个 HUD 控件的绘制与布局**　[HUD 控件](HUD_WIDGETS.md)在游戏中随对应模块开关显示，编辑器可预览布局。`clock`、`compass`、`reach_display`、`duel_info` 和 `friends` 均已计入这 13 个控件。
- ✅ **世界渲染回调与基础采集**　[HookPlan.worldRender1889()](../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java) 声明的 `renderBlock`、`renderEntity` 回调已通过 `Hooks`、`GameRuntime` 和 `CoreBridge` 传到 `VanillaBridge`。目前只统计方块回调次数并缓存实体，3D 绘制仍列在 P1。

## P0：CB 准星目标尚未接入，实体列表待验证

CB 已能读取盔甲和药水信息，目标 HUD 仍缺少准星命中数据。

| 数据或接口 | 当前源码现状 | 仍需完成 |
| --- | --- | --- |
| 准星命中结果 | `targetName()` 返回 `null`，`targetHealth()` 返回 `-1.0`，`hasTarget()` 返回 `false`；`hitResult` 字段、结果类型和实体命中成员尚未定位。 | 必须进入 CB 世界后进行运行时探测，分别对准空处、方块和实体，确认 `hitResult` 及命中的实体，再接入目标查询并核对 HUD。 |
| 实体列表内容 | 实体列表字段已经绑定，`espTargets()` 能遍历非自身实体并读取坐标、名称和玩家类型；ESP 的宽高 `0.6/1.8` 与生命值 `20.0` 仍为固定值。 | 在附近有实体的 CB 世界中核对列表内容、坐标和属性读取结果。 |

详见 [CB 准星目标字段分析](CB_TARGET_FIELDS.md)和[实体列表核对记录](CB_WORLD_ENTITIES.md)。

## P1：3D 世界渲染、CB 聊天和模块接线

### 3D 世界渲染仍未完成

Xray、Chams、Block ESP、Storage ESP、Item ESP、Bed Plates、Trajectories 和 Hitboxes 尚未接入可执行的 3D 世界绘制。Tracers 只在 HUD 上绘制投影后的方框和追踪线。

下一步需要按 [RENDER_HOOKS.md](RENDER_HOOKS.md) 接入实体、方块和方块实体数据，再逐项实现过滤、着色和世界空间绘制，并验证关闭模块或切换世界后渲染状态能够恢复。

### CB 聊天 hook 尚未接入

CB 目前无法通过聊天栏执行 `.help`、`.toggle`、`.modules`、`.profile` 和 `.lang`。需要按[聊天命令说明](COMMAND_HOOKS.md)确认 CB 的聊天入口和映射，接入后验证本地命令只在客户端执行并显示反馈，普通聊天仍能正常发送。

### 待接线清单（53 个）

下表按 `Modules.java` 的源码分类列出全部待接线、纯配置或纯模型 ID。每个 ID 只列一次。

| 分类 | 注册数 | 待接线数 | 待接线 ID |
| --- | ---: | ---: | --- |
| 战斗 | 18 | 3 | `anti_bot`、`anti_fireball`、`silent_aura` |
| 移动 | 16 | 8 | `strafe`、`fake_lag`、`scaffold`、`auto_pearl`、`block_in`、`safe_walk`、`blink`、`mlg` |
| 渲染 | 25 | 22 | `hitboxes`、`chams`、`xray`、`storage_esp`、`item_esp`、`bed_plates`、`trajectories`、`freelook`、`nametags`、`clear_water`、`block_overlay`、`hit_color`、`inventory_blur`、`player_esp`、`block_esp`、`cape`、`search`、`anti_debuff`、`freecam`、`projectiles`、`spawner_finder`、`rearview` |
| 物品栏 | 14 | 10 | `auto_armor`、`auto_tool`、`auto_totem`、`chest_stealer`、`refill`、`inventory_cleaner`、`armor_switch`、`throw_debuff`、`auto_item`、`inventory_manager` |
| 世界 | 8 | 5 | `fast_place`、`fastbreak`、`auto_respawn`、`auto_reconnect`、`panic` |
| HUD | 18 | 5 | `scoreboard`、`chat_filter`、`name_protect`、`macros`、`no_click_delay` |
| **合计** | **99** | **53** | |

HUD 类别共 18 个模块，其中 5 个待接线，另有 13 个已接入绘制。已接入的 `reach_display` 仍缺少实测攻击距离，`duel_info` 仍缺少决斗双方的名称和生命值。这两个模块不重复计入上表。

## P2：客户端与版本覆盖、构建稳定性

- **Forge/Lunar 1.8.9**：现有文档记录了注入目标和界面首次绘制情况，但没有可复核的 Forge/Lunar 脚本实际执行记录，不能据此视为完成回归。
- **版本扩展**：CB 1.7.10、其他 Minecraft 版本、新版 Lunar，以及 Fabric、Badlion、Feather 和更多 Forge 版本仍需逐一核对映射、hook 命中、桥接和代表性模块行为。未实测的版本组合不视为受支持。
- **构建流程**：并发 Gradle 构建偶发文件锁，仍需定位共享输出目录或缓存的锁冲突来源，并以串行重试保留具体报错。

各项限制的影响范围和验证方法见[已知问题](KNOWN_ISSUES.md)。
