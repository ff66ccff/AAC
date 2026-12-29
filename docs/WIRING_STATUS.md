# 模块接线状态（源码核对）

核对范围：`modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java` 的 `Modules.ids()`、`VanillaBridge.java`、`OverlayRenderer.java`、各模块自身的 `onTick`、`CbBridge.java`，以及 agent/runtime 的聊天和世界渲染 hook。模块数字按源码 grep 的 ID 去重统计；“自驱动”只统计模块自身 `onTick` 方法体实际调用 `GameApi` 动作方法的情况。

## 汇总

| 项目 | 数量 | 口径 |
| --- | ---: | --- |
| 已注册模块 | 97 | `Modules.ids()` 中的 ID 数。 |
| VanillaBridge 显式接线 | 28 | `VanillaBridge` 中 `RootState.get().modules().get("...")` 命中的不同 ID。 |
| OverlayRenderer 显式接线 | 9 | 8 个 HUD `hudVisible` 门控映射，另有 `tracers` → `drawEsp`。 |
| 显式接线合计 | 37 | 28 个 VanillaBridge ID 与 9 个 OverlayRenderer ID；两组之间无重复。 |
| 自驱动模块 | 5 | 自身 `onTick` 实际调用 `GameApi` 动作方法的模块；`aim_assist` 与 VanillaBridge 显式接线重叠。 |
| 待接线/纯配置或模型 | 56 | 97 个注册 ID 去除 28 个 VanillaBridge ID、9 个 OverlayRenderer ID，以及 4 个不在前两组中的自驱动 ID。 |

覆盖关系：`aim_assist` 同时属于 VanillaBridge 显式接线和自驱动；`auto_clicker`、`w_tap`、`right_clicker`、`sprint` 是额外的 4 个自驱动模块。按注册 ID 去重后，已覆盖 41 个，待接线/纯配置或模型 56 个。

## 新接入通路

- **本地聊天命令**：`agent chatSend hook → aac.chat Function → RootState.handleChatMessage → CommandRegistry.dispatch → GameApi.sendChat`。`HookPlan.chat1889` 生成 OBF/SRG 的 `EntityPlayerSP.sendChatMessage` 入口，`AacAgent.buildSpecs()` 注册聊天 hook；`Hooks.chatSend()` 调用 `aac.chat`，`CoreBridge.install()` 发布该 Function；`RootState.handleChatMessage()` 只拦截以 `.` 开头的本地命令，经 `CommandRegistry` 分发后把反馈交给 `GameApi.sendChat()`。这条通路已闭合。
- **世界渲染 hook**：预期链为 `renderBlock/renderEntity agent → GameRuntime → CoreBridge.onRenderBlock/onRenderEntity → VanillaBridge`。当前源码中，`Hooks.renderBlock()`、`Hooks.renderEntity()` 和 `HookPlan.worldRender1889()` 已存在；但 `GameRuntime.onHook()` 没有这两个分支，`CoreBridge` 没有 `onRenderBlock/onRenderEntity`，`VanillaBridge` 也没有对应处理方法。因此 agent 入口已定义，后续 runtime/bridge 通路尚未闭合，不能计入已接线模块。

## A. VanillaBridge 显式接线（28）

以下 ID 均由 `VanillaBridge` 中的 `RootState.get().modules().get(...)` 命中；方法名按所在方法体归属。

| id | 接线方法 |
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

## B. 自驱动模块与 OverlayRenderer 接线

自驱动模块的判据是自身 `onTick` 内实际调用 `GameApi` 动作方法；HUD 行记录 `OverlayRenderer` 的可见性门控或绘制映射。

| id | 接线点 |
| --- | --- |
| `aim_assist` | 自身 `onTick` 调用 `game.setYaw`、`game.setPitch`；另有 VanillaBridge `wireModules`。 |
| `auto_clicker` | 自身 `onTick` 调用 `game.leftClick`。 |
| `w_tap` | 自身 `onTick` 调用 `game.setSprinting`。 |
| `right_clicker` | 自身 `onTick` 调用 `game.rightClick`。 |
| `sprint` | 自身 `onTick` 调用 `game.setSprinting`。 |
| `watermark` | `OverlayRenderer.hudVisible(state, "watermark", editor)`。 |
| `coords_fps` | `OverlayRenderer.hudVisible(state, "coords_fps", editor)`。 |
| `text_gui` | `OverlayRenderer.hudVisible(state, "text_gui", editor)`。 |
| `potion_status` | `OverlayRenderer.hudVisible(state, "potion_status", editor)`。 |
| `armor_status` | `OverlayRenderer.hudVisible(state, "armor_status", editor)`。 |
| `target_indicator` | `OverlayRenderer.hudVisible(state, "target_indicator", editor)`。 |
| `radar` | `OverlayRenderer.hudVisible(state, "radar", editor)`。 |
| `keystrokes` | `OverlayRenderer.hudVisible(state, "keystrokes", editor)`。 |
| `tracers` | `OverlayRenderer.drawEsp` 中查找模块并绘制 ESP。 |

## C. 纯配置/模型/待接线（56）

这些注册 ID 没有出现在 A、B 的已接线集合中，也没有命中本次自驱动判据。分类只描述模块源码暴露的职责，缺口写成当前源码中缺少的消费端或游戏侧入口。

| id | 分类 | 当前缺口 |
| --- | --- | --- |
| `anti_bot` | 决策模型 | 缺实体识别/目标事件调用方。 |
| `anti_fireball` | 决策模型 | 缺攻击判定调用方。 |
| `silent_aura` | 决策模型 | 缺目标、转向与攻击执行接线。 |
| `strafe` | 移动模型 | 缺运动输入/速度读写接线。 |
| `fake_lag` | 网络/时序模型 | 缺网络包拦截或延迟队列 hook。 |
| `scaffold` | 放置模型 | 缺方块、物品栏、朝向与放置动作接线。 |
| `auto_pearl` | 物品动作模型 | 缺珍珠槽位选择与投掷调用。 |
| `block_in` | 放置模型 | 缺方块状态、位置与放置调用。 |
| `safe_walk` | 移动模型 | 缺边缘检测与潜行/移动输入接线。 |
| `blink` | 网络模型 | 缺网络包拦截 hook，以记录并按策略延迟释放队列中的包。 |
| `mlg` | 动作决策模型 | 缺下落/落地状态、快捷栏水桶与放置/使用动作接线。 |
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
| `freecam` | 相机模型 | 缺按键、独立相机位置更新及相机渲染接线。 |
| `projectiles` | 世界渲染模型 | 缺投射物枚举与模型/线条绘制调用。 |
| `spawner_finder` | 世界渲染模型 | 缺刷怪笼方块扫描与方框/指示线绘制调用。 |
| `rearview` | 相机模型 | 缺按键事件与后视相机偏移/FOV 应用接线。 |
| `auto_armor` | 物品栏决策模型 | 缺装备评分输入、槽位交换执行接线。 |
| `auto_tool` | 物品栏决策模型 | 缺目标方块/物品栏输入与选槽调用。 |
| `auto_totem` | 物品栏决策模型 | 缺生命/物品栏输入与交换执行接线。 |
| `chest_stealer` | 物品栏决策模型 | 缺容器槽位读取与点击接线。 |
| `refill` | 物品栏决策模型 | 缺容器/快捷栏数据及移动物品调用。 |
| `inventory_cleaner` | 物品栏决策模型 | `onTick` 只读取 `tickCount`；缺槽位枚举与丢弃动作调用。 |
| `armor_switch` | 物品栏决策模型 | 缺装备耐久读取、候选装备枚举与交换调用。 |
| `throw_debuff` | 物品动作决策模型 | 缺目标/药水效果数据、物品选择与投掷调用。 |
| `auto_item` | 物品动作决策模型 | 只有物品使用决策；缺物品栏/快捷栏数据与实际使用调用。 |
| `inventory_manager` | 物品栏决策模型 | 只有排序/垃圾判断；缺容器枚举、排序和丢弃执行调用。 |
| `fast_place` | 动作策略模型 | 缺使用物品事件入口及放置节奏应用。 |
| `fastbreak` | 动作策略模型 | 缺挖掘事件入口及破坏节奏应用。 |
| `auto_respawn` | 生命周期模型 | 缺死亡状态输入与重生调用。 |
| `auto_reconnect` | 生命周期模型 | 缺断线检测、重连动作及 `onReconnected` 事件来源。 |
| `panic` | 按键/生命周期模型 | 缺按键事件及禁用模块集合的消费调用。 |
| `compass` | HUD 模型 | 缺方向/标记数据源与 HUD 绘制调用。 |
| `clock` | HUD 模型 | 缺 HUD 绘制调用。 |
| `reach_display` | HUD 模型 | 缺攻击距离事件输入与 HUD 绘制调用。 |
| `scoreboard` | HUD 模型 | 缺计分板文本输入与 HUD 绘制调用。 |
| `chat_filter` | 聊天模型 | 缺入站/本地聊天消息过滤调用。 |
| `name_protect` | 文本模型 | 缺真实玩家名输入及聊天/玩家列表文本替换接线。 |
| `friends` | HUD/状态模型 | 只有好友集合与颜色/提示设置；缺目标、名称列表和 HUD/渲染消费端。 |
| `macros` | HUD/命令模型 | 只有宏存储、按键查询与文本展开；缺按键事件和聊天发送消费端。 |

## CheatBreaker（CbBridge.java）能力表

| 能力 | 当前源码结论 |
| --- | --- |
| 游戏/世界状态 | `inGame()` 检查 Minecraft 实例；`inWorld()` 检查 world 与 player。 |
| 玩家坐标与视角 | `playerX/Y/Z()`、`yaw()`、`pitch()` 从绑定字段读取；`setYaw()`、`setPitch()` 写回字段。 |
| 冲刺 | `isSprinting()` 读取字段；`setSprinting()` 优先调用反射方法，失败时回退写字段。 |
| 生命与受击 | `playerHealth()` 优先调用生命值 getter，失败回退 `20f`；`playerHurtTime()` 失败回退 `0`。 |
| 按键状态 | 攻击、使用、前进、跳跃按键字段已绑定；前进和跳跃可按键码 17/57 结构化寻找。运行实测攻击键、使用键状态读取分别为 `true/true`。 |
| 点击动作 | `leftClick()`、`rightClick()` 调用绑定的 Minecraft 方法；左键成功后分发 `RootState.get().modules().dispatchAttack(this)`。 |
| FPS/tick | `fps()` 读取 FPS 字段，失败回退 `0`；`tickCount()` 返回 `RootState` tick 计数。 |
| 聊天/通知 | `chat()` 当前为空；`notify()` 只转调空的 `chat()`。 |
| 护甲/药水 HUD | `fillArmor()` 清空护甲模型；`fillPotions()` 清空药水模型，当前没有数据填充。 |
| 目标 HUD | `targetName()` 返回 `null`，`targetHealth()` 返回 `-1.0`，`hasTarget()` 返回 `false`。 |
| 实体列表/ESP | `ensureWorld()` 优先绑定已确认的精确实体列表字段 `IlIIIIIlIIlIllIIIIllIIIll`；找不到时才按 `List` 类型和 `posX` 字段做结构化回退。`espTargets()` 遍历非自身实体，读取坐标和名称，并按 CB 玩家类判断 `isPlayer`。`EspTarget` 的宽高 `0.6/1.8` 与生命值 `20.0` 仍是固定值。 |
| 相机辅助 | `eyeX/Z()` 使用玩家坐标，`eyeY()` 为玩家 Y 加 `1.62`；`cameraYaw/Pitch()` 返回玩家角度；`fovDegrees()` 固定 `70`。 |

## 下一步建议

先闭合 `renderBlock/renderEntity` 的 runtime/bridge 下游：在 `GameRuntime` 接收两个 hook，补齐 `CoreBridge.onRenderBlock/onRenderEntity` 的转发，并在 `VanillaBridge` 提供对应处理入口。通路闭合后，再按世界渲染模块补实体、方块和方块实体的数据采集与绘制接线。HUD/GUI 模块继续补齐 OverlayRenderer 的数据源和绘制调用；CB 侧优先补齐空的聊天、护甲、药水和目标数据实现。
