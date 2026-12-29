# 模块接线状态（源码核对）

核对范围：`Modules.java` 的注册 ID、`VanillaBridge.java` 与 `OverlayRenderer.java` 的 `RootState.get().modules().get("...")`、各模块自身 `onTick` 中的 `GameApi` 动作调用，以及 `CbBridge.java`。数字按这些源码的静态检索结果统计；“显式接线”表示存在对应 ID 的查找，不代表运行时功能已在所有场景验证。

## 汇总

| 项目 | 数量 | 口径 |
| --- | ---: | --- |
| 已注册模块 | 83 | `Modules.ids()` 中的 ID 数 |
| VanillaBridge 显式接线 | 28 | 28 个不同 ID 查找点；其中 `auto_gap` 等复用同一方法也各按 ID 计一次 |
| OverlayRenderer 显式接线 | 1 | `tracers`，位于 `drawEsp` |
| 自驱动模块 | 5 | 自身覆盖 `onTick`，且方法体调用列出的改变游戏状态/动作的 `GameApi` 方法 |
| 纯配置/模型/待接线 | 50 | 排除上述 29 个显式接线 ID 与 4 个未显式接线的自驱动 ID；不含 OverlayRenderer 已接的 `tracers` |

交叉计数：`aim_assist` 同时属于 VanillaBridge 显式接线与自驱动；`auto_clicker`、`w_tap`、`right_clicker`、`sprint` 自驱动但没有 VanillaBridge ID 查找。29 个显式接线 ID（28 个 VanillaBridge + 1 个 OverlayRenderer）与 4 个额外自驱动 ID、50 个待接线 ID 合计 83。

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

## B. 自驱动模块

判断条件是模块自己的 `onTick` 内实际调用 `GameApi` 动作方法；仅有决策方法、事件处理器或读取 tick 不计入。

| id | `onTick` 中的 GameApi 调用 |
| --- | --- |
| `aim_assist` | `game.setYaw、game.setPitch` |
| `auto_clicker` | `game.leftClick` |
| `w_tap` | `game.setSprinting` |
| `right_clicker` | `game.rightClick` |
| `sprint` | `game.setSprinting` |

## C. 纯配置/模型/待接线

下列 50 个 ID 没有上述两处渲染桥的显式查找，也未命中本次自驱动判据。`tracers` 单列在表内说明 OverlayRenderer 已接，因此不计入 49。分类按模块暴露的源码职责归纳，缺口描述为缺少的消费端或游戏侧入口。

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
| `target_indicator` | HUD 模型 | 缺目标数据源与 HUD 绘制调用。 |
| `potion_status` | HUD 模型 | 缺药水效果数据源与 HUD 绘制调用。 |
| `armor_status` | HUD 模型 | 缺装备槽数据源与 HUD 绘制调用。 |
| `text_gui` | HUD 模型 | 缺模块列表数据与 HUD 绘制调用。 |
| `radar` | HUD 模型 | 缺实体位置数据源与 HUD 绘制调用。 |
| `compass` | HUD 模型 | 缺方向/标记数据源与 HUD 绘制调用。 |
| `keystrokes` | HUD 模型 | 缺键位状态/CPS 数据源与 HUD 绘制调用。 |
| `clock` | HUD 模型 | 缺 HUD 绘制调用。 |
| `coords_fps` | HUD 模型 | 缺坐标/FPS 数据源与 HUD 绘制调用。 |
| `reach_display` | HUD 模型 | 缺攻击距离事件输入与 HUD 绘制调用。 |
| `watermark` | HUD 模型 | 缺 HUD 绘制调用。 |
| `scoreboard` | HUD 模型 | 缺计分板文本输入与 HUD 绘制调用。 |

## CheatBreaker（CbBridge.java）状态

已接能力（源码中有对应绑定/实现）：反射绑定 Minecraft、玩家、世界、屏幕和设置对象；读取玩家坐标、yaw/pitch、生命值、受击时间、冲刺状态和实体名；读写 yaw/pitch 与冲刺；读取攻击、使用、前进、跳跃键状态；左键/右键反射调用；FPS 与 AAC tick 计数；尽力枚举世界实体并为 ESP 构造 `EspTarget`；调用 OverlayRenderer 绘制 overlay。绑定字段/方法缺失时多处回退默认值或静默忽略。

缺失或仅占位的能力（以 `CbBridge.java` 实现为准）：`chat` 是空方法，`notify` 只转调 `chat`；`fillArmor` 清空模型、`fillPotions` 清空模型；`targetName()` 返回 `null`、`targetHealth()` 返回 `-1.0`、`hasTarget()` 返回 `false`；FOV 固定返回 `70f`，眼睛位置用玩家位置加固定高度近似。该桥没有本次源码中可见的世界 3D 渲染 hook，也没有通用方块、物品栏/容器读写接线；实体列表绑定是 best-effort。

## 下一步建议

优先按 [docs/RENDER_HOOKS.md](RENDER_HOOKS.md) 中的 1.8.9 世界绘制点与模块候选入口，补实体/方块/方块实体的数据采集和世界渲染接线：先建立稳定的世界绘制 hook，再接 `hitboxes`、`chams`、`xray`、`block_esp`、`storage_esp`、`item_esp`、`bed_plates` 与 `trajectories`。HUD/GUI 模块则补齐 OverlayRenderer 的数据源和绘制调用；动作模型按其缺口补事件入口与执行 API。对 CB 先补齐空实现和 HUD/目标数据源，再核对其对应构建中的世界渲染入口；此处不推断未在 `CbBridge.java` 中出现的能力。
