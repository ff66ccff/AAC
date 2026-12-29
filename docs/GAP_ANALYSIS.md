# AAC 模块接线与功能缺口

当前注册 **99 个模块**。按 [WIRING_STATUS.md](WIRING_STATUS.md) 的口径统计：

- **VanillaBridge 显式接线：28 个**
- **OverlayRenderer 显式接线：14 个**，其中 13 个 HUD 模块和单独绘制 ESP 的 `tracers`
- **自驱动模块：5 个**
- **去重后已覆盖：46 个**；`aim_assist` 同时出现在 VanillaBridge 和自驱动模块中
- **待接线、纯配置或纯模型：53 个**

源码和资源核对结果为：`Modules.ids()` 有 **99 个唯一模块 ID**，`en_us.json` 有 **436 个顶层键**。下面的接线数量以源码 ID 去重为准，实机验证以 [KNOWN_ISSUES.md](KNOWN_ISSUES.md) 为准。

## 已完成

- ✅ **模块注册与资源核对**。[Modules.java](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 的 `createAll()` 和 `ids()` 均对应 99 个模块 ID；Python 解析 `en_us.json` 得到 436 个顶层键。
- ✅ **本地聊天命令链路**。1.8.9 Vanilla/Forge 的出站聊天 hook 已按 OBF/SRG 映射接入，将点号命令交给 `RootState.handleChatMessage()` 和 `CommandRegistry`；`.toggle sprint` 等命令会本地执行并反馈，普通聊天继续发送。该项不覆盖 CB。
- ✅ **世界渲染 hook 与采集管线**。[HookPlan.worldRender1889()](../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java) 声明 `renderBlock`、`renderEntity` 目标，参数经 `Hooks`、`GameRuntime`、`CoreBridge` 分发到 `VanillaBridge`。这项完成的是 hook 和基础采集，3D 世界效果仍单独列为开放项。
- ✅ **13 个 HUD 控件与门控模型**。[HUD 控件说明](HUD_WIDGETS.md) 中的 `HudWidgetRegistry` 注册 13 个可拖动控件，`HudVisibilityModel.allMappings()` 给出完整的控件到模块 ID 映射；正常游戏按模块开关门控，HUD 编辑器放行控件用于布局预览。
- ✅ **新增 5 个 HUD 控件**。已接入 `clock`、`compass`、`reach_display`、`duel_info`、`friends`，并纳入 13 控件的门控和编辑器布局。
- ✅ **CB 盔甲与药水 HUD 接入**。`CbBridge.fillArmor()` 已读取 4 槽护甲、名称和耐久；`fillPotions()` 已读取 active potion Map、效果 ID、等级和剩余 tick，并填充 HUD 模型。
- ✅ **CB 实体列表与名称绑定**。`CbBridge.ensureWorld()` 已优先绑定已确认的实体列表字段 `IlIIIIIlIIlIllIIIIllIIIll`，并接入实体名称方法 `f_()`。字段和读取通路已完成，附近实体列表内容及固定尺寸、生命值仍需运行时回归。
- ✅ **CB 按键绑定**。[CB 按键核对记录](CB_KEYBINDING.md) 已覆盖攻击、使用、前进和跳跃按键字段及按下状态，并有实测记录。

## P0：补齐 CB 准星目标数据

CB 的 `tick()` 已调用 `RootState.tick()`，但目标 HUD 还没有可用的命中结果数据。

| 数据或接口 | 当前源码现状 | 仍需完成 |
| --- | --- | --- |
| 准星目标与 hit-result | `targetName()` 返回 `null`，`targetHealth()` 返回 `-1.0`，`hasTarget()` 返回 `false`；`hitResult` 字段、结果类型和实体命中成员尚未定位。 | 必须进入 CB 世界后进行运行时探测，分别对准空处、方块和实体，确认 `hitResult` 及命中的实体，再接入目标查询并核对 HUD。 |
| 实体列表内容 | 实体列表字段已经绑定，`espTargets()` 能遍历非自身实体并读取坐标、名称和玩家类型；ESP 的宽高 `0.6/1.8` 与生命值 `20.0` 仍为固定值。 | 在附近有实体的 CB 世界中核对列表内容、坐标和属性读取结果。 |

详见 [CB 准星目标字段分析](CB_TARGET_FIELDS.md)、[CB 世界实体核对](CB_WORLD_ENTITIES.md) 和 [CB Armor / Potion HUD](CB_ARMOR_POTIONS.md)。

## P1：接通世界效果与 CB 命令入口

### 3D 世界渲染仍未完成

Xray、Chams、Block ESP、Storage ESP、Item ESP、Bed Plates、Trajectories 和 Hitboxes 尚未接入可执行的 3D 世界绘制。现有 agent hook、`VanillaBridge` 的方块和实体回调收集，以及 HUD Tracers 的屏幕空间投影，都不能视为 3D 世界渲染已经完成。

下一步需要按 [RENDER_HOOKS.md](RENDER_HOOKS.md) 接入实体、方块和方块实体数据，再逐项实现过滤、着色和世界空间绘制，并验证关闭模块或切换世界后渲染状态能够恢复。

### CB 聊天 hook 尚未接入

本地命令已在 1.8.9 Vanilla/Forge 的 OBF/SRG 聊天发送路径接入；CB 目前没有对应聊天 hook，因此 CB 中还不能在本地执行 `.help`、`.toggle`、`.modules`、`.profile` 和 `.lang`，也不能阻止命令文本发往服务器。需要按 [COMMAND_HOOKS.md](COMMAND_HOOKS.md) 找到 CB 入口和映射，并验证本地反馈、命令拦截及普通聊天放行。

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

其中，HUD 的 5 个开放 ID 是尚未进入游戏侧消费链路的模块；13 个已经注册并受门控的 HUD 控件不重复计入开放清单。其余缺口主要是场景数据、事件入口、物品栏操作、网络包 hook、相机控制或实际绘制消费端尚未接入。

## P2：客户端与版本覆盖

- **Forge/Lunar 1.8.9**：现有文档记录了注入目标和界面首次绘制情况，但没有可复核的 Forge/Lunar 脚本实际执行记录，不能据此视为完成回归。
- **版本扩展**：CB 1.7.10、其他 Minecraft 版本、新版 Lunar，以及 Fabric、Badlion、Feather 和更多 Forge 版本仍需逐一核对映射、hook 命中、桥接和代表性模块行为。未实测的版本组合不视为受支持。
- **构建流程**：并发 Gradle 构建偶发文件锁，仍需定位共享输出目录或缓存的锁冲突来源，并以串行重试保留具体报错。

以上开放项与 [KNOWN_ISSUES.md](KNOWN_ISSUES.md) 保持一致。
