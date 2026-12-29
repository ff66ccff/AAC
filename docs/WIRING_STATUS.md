# 模块接线状态（源码核对）

核对范围：`Modules.java` 的注册 ID、`VanillaBridge.java` 与 `OverlayRenderer.java` 的 `RootState.get().modules().get("...")`、各模块自身 `onTick` 中的 `GameApi` 动作调用，以及 `CbBridge.java`。数字按这些源码的静态检索结果统计；“显式接线”表示存在对应 ID 的查找，不代表运行时功能已在所有场景验证。

## 汇总

| 项目 | 数量 | 口径 |
| --- | ---: | --- |
| 已注册模块 | 97 | `Modules.ids()` 中的 ID 数 |
| VanillaBridge 显式接线 | 28 | 28 个不同 ID 查找点；其中 `auto_gap` 等复用同一方法也各按 ID 计一次 |
| OverlayRenderer 显式接线 | 9 | 8 个 HUD `hudVisible` 门控映射，另有 `tracers` → `drawEsp` |
| 自驱动模块 | 5 | 自身覆盖 `onTick`，且方法体调用列出的改变游戏状态/动作的 `GameApi` 方法 |
| 纯配置/模型/待接线 | 56 | 97 个注册 ID 中，排除 28 个 VanillaBridge ID、9 个 OverlayRenderer ID 与 4 个额外自驱动 ID；另有 4 个未列入 C 表的注册 ID |

交叉计数：`aim_assist` 同时属于 VanillaBridge 显式接线与自驱动；`auto_clicker`、`w_tap`、`right_clicker`、`sprint` 自驱动但没有 VanillaBridge ID 查找。OverlayRenderer 的 8 个 HUD 门控 ID 为 `watermark`、`coords_fps`、`text_gui`、`potion_status`、`armor_status`、`target_indicator`、`radar`、`keystrokes`，另有 `tracers` → `drawEsp`。按 97 个注册 ID 去重覆盖：28 个 VanillaBridge ID、9 个 OverlayRenderer ID、4 个额外自驱动 ID、56 个纯配置/模型/待接线 ID；另有 4 个注册 ID 未列入 C 表。自驱动总数为 5（含重叠的 `aim_assist`）。

## A. VanillaBridge 显式接线

以下 ID 均由 `VanillaBridge` 中的 `RootState.get().modules().get(...)` 命中；方法名按所在方法体归属。

| id | 方法 |
| --- | --- |
| `aim_assist` | `wireModules` |
| `hit_select` | `attackAllowed` |
| `pitch_lock` | `applyPitchLock` |
| `no_slow` | `applyNoSlow` |
| `no_fall` | `applyNoFall` |
| `anti_void` | `applyAntiVoid` |
| `auto_weapon` | `applyAutoWeapon` |
| `jump_reset` | `applyJumpReset` |
| `backtrack` | `applyBacktrack` |
| `sprint_reset` | `applySprintReset` |
| `auto_block` | `applyAutoBlock` |
| `auto_gap` | `applyConsumables` |
| `auto_heal` | `applyConsumables` |
| `throw_pot` | `applyConsumables` |
| `auto_eat` | `applyConsumables` |
| `timer` | `applyWorldTweaks` |
| `time_changer` | `applyWorldTweaks` |
| `weather_changer` | `applyWorldTweaks` |
| `bridge_assist` | `applyBridgeAssist` |
| `anti_afk` | `applyAntiAfk` |
| `no_jump_delay` | `applyNoJumpDelay` |
| `chat_spammer` | `applyChatSpammer` |
| `triggerbot` | `applyTriggerBot` |
| `fullbright` | `applyFullbright` |
| `velocity` | `applyVelocity` |
| `no_hit_delay` | `leftClick` |
| `reach` | `leftClick` |
| `lag_range` | `leftClick` |

OverlayRenderer 另有 `tracers` → `drawEsp`（见 C 表，标为已有 Overlay 接线）。

## B. 自驱动模块与 HUD 接线

判断自驱动模块的条件是自身 `onTick` 内实际调用 `GameApi` 动作方法；仅有决策方法、事件处理器或读取 tick 不计入。HUD 行记录 OverlayRenderer 的可见性门控映射：模块启用或处于 HUD 编辑状态时才绘制。

| id | 接线点 |
| --- | --- |
| `aim_assist` | `game.setYaw、game.setPitch` |
| `auto_clicker` | `game.leftClick` |
| `w_tap` | `game.setSprinting` |
| `right_clicker` | `game.rightClick` |
| `sprint` | `game.setSprinting` |
| `watermark` | OverlayRenderer `hudVisible(state, "watermark", editor)` |
| `coords_fps` | OverlayRenderer `hudVisible(state, "coords_fps", editor)` |
| `text_gui` | OverlayRenderer `hudVisible(state, "text_gui", editor)` |
| `potion_status` | OverlayRenderer `hudVisible(state, "potion_status", editor)` |
| `armor_status` | OverlayRenderer `hudVisible(state, "armor_status", editor)` |
| `target_indicator` | OverlayRenderer `hudVisible(state, "target_indicator", editor)` |
| `radar` | OverlayRenderer `hudVisible(state, "radar", editor)` |
| `keystrokes` | OverlayRenderer `hudVisible(state, "keystrokes", editor)` |

## C. 纯配置/模型/待接线

下列 53 行中，`tracers` 单列说明 OverlayRenderer 已接；其余 52 个 ID 没有上述桥接查找，也未命中本次自驱动判据。OverlayRenderer 已接的 8 个 HUD ID 已列在 B 表。另有 4 个注册 ID 不列入本表，故本表不是对全部注册 ID 的逐行展开。分类按模块暴露的源码职责归纳，缺口描述为缺少的消费端或游戏侧入口。

| id | 分类 | 缺什么 |
| --- | --- | --- |
| `anti_bot` | 决策模型 | 缺实体识别/目标事件调用方。 |
| `anti_fireball` | 决策模型 | 缺攻击判定调用方（VanillaBridge 中未按该 ID 查找）。 |
| `silent_aura` | 决策模型 | 缺目标、转向与攻击执行接线。 |
| `strafe` | 移动模型 | 缺运动输入/速度读写接线。 |
| `fake_lag` | 网络/时序模型 | 缺网络包拦截或延迟队列 hook。 |
| `scaffold` | 放置模型 | 缺方块、物品栏、朝向与放置动作接线。 |
| `auto_pearl` | 物品动作模型 | 缺珍珠槽位选择与投掷调用。 |
| `block_in` | 放置模型 | 缺方块状态、位置与放置调用。 |
| `safe_walk` | 移动模型 | 缺边缘检测与潜行/移动输入接线。 |
| `blink` | 网络模型 | 缺网络包拦截 hook，以记录并按策略延迟释放队列中的包。 |
| `tracers` | Overlay 已接线 | `OverlayRenderer.drawEsp` 有模块查找；本表记录其为现有 2D ESP 接线，不计待接线。 |
| `hitboxes` | 世界渲染模型 | 缺实体 AABB 的世界渲染 hook。 |
| `chams` | 世界渲染模型 | 缺实体模型渲染 hook 与渲染状态接线。 |
| `xray` | 世界渲染模型 | 缺方块模型分派/区块重建 hook。 |
| `storage_esp` | 世界渲染模型 | 缺方块实体发现与世界绘制 hook。 |
| `item_esp` | 世界渲染模型 | 缺掉落物数据与世界绘制 hook。 |
| `bed_plates` | 世界渲染模型 | 缺床方块位置与世界绘制 hook。 |
| `trajectories` | 世界渲染模型 | 缺投掷物状态采样入口与世界绘制 hook。 |
| `freelook` | 视角模型 | 缺按键/鼠标事件接线及视角恢复调用。 |
| `nametags` | 世界渲染模型 | 缺实体标签绘制 hook。 |
| `clear_water` | 渲染配置模型 | 缺水雾/水体渲染参数应用 hook。 |
| `block_overlay` | 世界渲染模型 | 缺选中方块轮廓绘制接线。 |
| `hit_color` | 渲染配置模型 | 缺受击实体颜色应用 hook。 |
| `inventory_blur` | GUI 渲染模型 | 缺界面背景模糊绘制 hook。 |
| `player_esp` | 世界渲染模型 | 缺玩家枚举/筛选调用与世界绘制 hook。 |
| `block_esp` | 世界渲染模型 | 缺方块扫描/缓存与世界绘制 hook。 |
| `cape` | 外观配置模型 | 缺披风纹理加载及玩家渲染接线。 |
| `search` | 世界渲染模型 | 缺方块/实体匹配数据入口与标记绘制 hook。 |
| `anti_debuff` | 效果配置模型 | 缺药水效果隐藏/着色应用 hook。 |
| `auto_armor` | 物品栏决策模型 | 缺装备评分输入、槽位交换执行接线。 |
| `auto_tool` | 物品栏决策模型 | 缺目标方块/物品栏输入与选槽调用。 |
| `auto_totem` | 物品栏决策模型 | 缺生命/物品栏输入与交换执行接线。 |
| `chest_stealer` | 物品栏决策模型 | 缺容器槽位读取与点击接线。 |
| `refill` | 物品栏决策模型 | 缺容器/快捷栏数据及移动物品调用。 |
| `inventory_cleaner` | 物品栏决策模型 | onTick 只读取 tickCount；缺槽位枚举与丢弃动作调用。 |
| `fast_place` | 动作策略模型 | 缺使用物品事件入口及放置节奏应用。 |
| `fastbreak` | 动作策略模型 | 缺挖掘事件入口及破坏节奏应用。 |
| `auto_respawn` | 生命周期模型 | 缺死亡状态输入与重生调用。 |
| `auto_reconnect` | 生命周期模型 | 缺断线检测、重连动作及 onReconnected 事件来源。 |
| `compass` | HUD 模型 | 缺方向/标记数据源与 HUD 绘制调用。 |
| `clock` | HUD 模型 | 缺 HUD 绘制调用。 |
| `reach_display` | HUD 模型 | 缺攻击距离事件输入与 HUD 绘制调用。 |
| `scoreboard` | HUD 模型 | 缺计分板文本输入与 HUD 绘制调用。 |
| `mlg` | 动作决策模型 | 缺下落/落地状态、快捷栏水桶与放置/使用动作接线。 |
| `freecam` | 相机模型 | 缺按键、独立相机位置更新及相机渲染接线。 |
| `projectiles` | 世界渲染模型 | 缺投射物枚举与模型/线条绘制调用。 |
| `spawner_finder` | 世界渲染模型 | 缺刷怪笼方块扫描与方框/指示线绘制调用。 |
| `rearview` | 相机模型 | 缺按键事件与后视相机偏移/FOV 应用接线。 |
| `armor_switch` | 物品栏决策模型 | 缺装备耐久读取、候选装备枚举与交换调用。 |
| `throw_debuff` | 物品动作决策模型 | 缺目标/药水效果数据、物品选择与投掷调用。 |
| `panic` | 按键/生命周期模型 | 缺按键事件及禁用模块集合的消费调用。 |
| `chat_filter` | 聊天模型 | 缺入站/本地聊天消息过滤调用。 |
| `name_protect` | 文本模型 | 缺真实玩家名输入及聊天/玩家列表文本替换接线。 |

## CheatBreaker（CbBridge.java）状态

已接能力（按 `CbBridge` 的 `GameApi` 实现核对）：`inGame()` 在 Minecraft 实例已绑定时为真；`inWorld()` 检查已绑定的 world 与 player；`playerX/Y/Z()`、`yaw()`、`pitch()` 从玩家字段读取，`setYaw()`、`setPitch()` 写回对应字段；`isSprinting()` 读取冲刺字段，`setSprinting()` 调反射方法或回退写字段；`attackKeyDown()`、`useKeyDown()`、`forwardKeyDown()`、`jumpKeyDown()` 读取 GameSettings 中对应按键的 pressed 状态；`leftClick()`、`rightClick()` 调用绑定的游戏方法，左键成功调用后还分发攻击事件；`tickCount()` 返回 AAC tick 计数。`playerHealth()` 优先调用玩家生命值 getter，失败或不可用时回退为 `20f`；`playerHurtTime()` 读取受击时间，失败回退为 `0`；`fps()` 读取 FPS 字段，失败回退为 `0`。world、screen、GameSettings 均已有反射绑定，按键绑定已修复；运行实测攻击键与使用键状态分别为 true/true，world/screen 字段也已修正。`espTargets()` 会尽力遍历世界实体列表并读取坐标和名称，但它不是可靠的精确实体列表：实体列表字段是 best-effort 探测，目标高度/宽度和生命值被固定填入近似值，实体类型判断也依赖类名。`eyeX/Z()` 使用玩家坐标，`eyeY()` 是玩家 Y 加固定 1.62，`cameraYaw/Pitch()` 返回玩家角度，`fovDegrees()` 固定返回 70。反射成员缺失时会回退默认值或忽略写入。

仍缺失或占位（按源码返回/执行）：`chat()` 为空，`notify()` 只转调空的 `chat()`；`fillArmor()` 清空护甲模型，`fillPotions()` 清空药水模型；`targetName()` 返回 `null`、`targetHealth()` 返回 `-1.0`、`hasTarget()` 返回 `false`。因此 `espTargets` 仅为 best-effort 实体枚举与近似属性，但可供 `tracers` 的 `drawEsp` 消费；armor、potions、target HUD 数据仍不可用或未实现；此桥接类也未提供通用方块、物品栏/容器读写接线。

## 下一步建议

优先按 [docs/RENDER_HOOKS.md](RENDER_HOOKS.md) 中的 1.8.9 世界绘制点与模块候选入口，补实体/方块/方块实体的数据采集和世界渲染接线：先建立稳定的世界绘制 hook，再接 `hitboxes`、`chams`、`xray`、`block_esp`、`storage_esp`、`item_esp`、`bed_plates` 与 `trajectories`。HUD/GUI 模块则补齐 OverlayRenderer 的数据源和绘制调用；动作模型按其缺口补事件入口与执行 API。对 CB 先补齐空实现和 HUD/目标数据源，再核对其对应构建中的世界渲染入口；此处不推断未在 `CbBridge.java` 中出现的能力。
