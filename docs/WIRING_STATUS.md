# 模块接线状态（源码核对）

以 `Modules.ids()` 为注册口径，当前共有 99 个模块。本文只做静态审计：源码中存在模块专用调用、绘制入口或输入路径时计为“已覆盖”；这不代表反射成员在每个客户端版本都能绑定成功，也不代表游戏内数据已经完整。

## 汇总

| 项目 | 数量 | 口径 |
| --- | ---: | --- |
| 已注册模块 | 99 | `Modules.ids()` 返回的不同 ID；`createAll()` 中另有 `misplace` 类，但未注册，不计入本表。 |
| VanillaBridge 显式接线 | 49 | `VanillaBridge` 中 `RootState.get().modules().get("...")` 命中的不同 ID。 |
| OverlayRenderer 显式接线 | 17 | 13 个 `HudVisibilityModel` 映射、3 个 ESP 模块，以及按键路径中的 `panic`。 |
| 其中 HUD/ESP 接线 | 16 | 13 个 HUD 控件映射，加上 `tracers`、`player_esp`、`nametags`。 |
| 显式接线合计 | 66 | VanillaBridge 的 49 个 ID 与 OverlayRenderer 的 17 个 ID 无重复。 |
| 自驱动模块 | 5 | 模块自身的 `onTick(GameApi)` 实际调用游戏动作方法。 |
| 去重后已覆盖 | 70 | 66 个显式接线，加上 `auto_clicker`、`w_tap`、`right_clicker`、`sprint`；`aim_assist` 已在 VanillaBridge 中，故只补 4 个。 |
| 待接线/纯配置或模型 | 29 | 99 个注册 ID 减去上述去重后的 70 个 ID。 |

计算关系为：显式接线 (49+17=66)，再加 5 个自驱动并扣除与 VanillaBridge 重叠的 `aim_assist`，得到 `(66+5-1=70)`；待接线为 (99-70=29)。

## 运行时入口、聊天命令与渲染 Hook

- **客户端 tick**　`GameRuntime.onClientTick()` 首次调用 `CoreBridge.install()`，之后每 tick 调用 `CoreBridge.tick()`。`CoreBridge.install()` 先注册 `aac.chat`，再选择 `CbBridge` 或 `VanillaBridge`。两种桥接都调用 `RootState.tick()`；它轮询世界加入/离开、受伤和攻击事件，再分发已启用模块的 `onTick()`。
- **聊天命令判定**　`RootState.handleChatMessage()` 先防止重入，再去掉首尾空白；只有长度至少为 2 且以 `.` 开头的文本才交给 `CommandRegistry.dispatch(trimmed, '.')`。命令被处理时返回 `true`，原聊天发送应被取消；非点号文本、单独的 `.`、空文本或异常路径返回 `false`。
- **聊天发送 Hook**　Agent 为 Vanilla/OptiFine OBF、Forge SRG 的 `EntityPlayerSP.sendChatMessage(String)` 注册 `chatSend)，并为 CheatBreaker 1.8.9 注册 `IlllIIIIlllIIIllllIIlIllI.IllIIIIllIIlIIIllIIllIlll(String)`。Lunar 的当前 HookPlan 没有 `chatSend` 目标。Hook 通过 `aac.chat` 调用 `RootState.handleChatMessage()`；回调失败时放行原聊天。CB 的 Hook 已存在，但 `CbBridge.chat()` 仍为空，因此 CB 上命令反馈和 `GameApi.sendChat()` 没有实际输出。
- **命令反馈**　命令返回非空反馈时，RootState 调用 `GameApi.sendChat()`。VanillaBridge 反射调用玩家的 `sendChatMessage`；CB 走空的 `chat()` 实现。
- **渲染转发**　`GameRuntime.onHook()` 将 `renderBlock`、`renderBlockPos`、`renderEntity` 转给 `CoreBridge`；`clientRender` 和 `guiRender` 转发 Overlay。VanillaBridge 每 tick 清空实体缓存，按对象身份缓存最多 128 个实体；方块 Hook 记录方块状态和位置，快照保留当前 tick 与上一 tick 的记录，容量上限为 4096。CB 没有覆盖 `onRenderBlock`、`onRenderBlockPos` 或 `onRenderEntity`，因此不采集这些世界渲染数据。

## A. VanillaBridge 显式接线（49）

下面按调用方法归组；表内 ID 合计 49 个，按源码中的 `get("...")` 去重统计。

| ID | 接线方法或路径 |
| --- | --- |
| `aim_assist` | `wireModules` 安装准星目标提供器 |
| `hit_select` | `attackAllowed`；`leftClick` 的攻击门控 |
| `auto_respawn`、`auto_reconnect` | `applyScreenActions` |
| `anti_fireball`、`silent_aura` | `applyCrosshairCombat` |
| `blink`、`fake_lag` | `updatePacketDecisions`；只产生待处理数量/建议延迟，不拦截或延迟网络包 |
| `safe_walk` | `applySafeWalk` |
| `scaffold`、`block_in`、`fast_place`、`fastbreak` | `applyBlockActions`，并在左右键路径应用放置/挖掘节奏 |
| `pitch_lock` | `applyPitchLock` |
| `no_slow` | `applyNoSlow` |
| `no_fall` | `applyNoFall` |
| `anti_void` | `applyAntiVoid` |
| `auto_weapon` | `applyAutoWeapon` |
| `jump_reset` | `applyJumpReset` |
| `backtrack` | `applyBacktrack` 记录准星实体位置 |
| `sprint_reset` | `applySprintReset` |
| `auto_block` | `applyAutoBlock` |
| `auto_gap`、`auto_heal`、`throw_pot`、`auto_eat` | `applyConsumables` |
| `auto_tool` | `applyAutoTool` |
| `auto_item`、`throw_debuff`、`auto_pearl`、`auto_armor`、`armor_switch`、`chest_stealer`、`refill`、`inventory_cleaner` | `applyInventoryActions` |
| `timer`、`time_changer`、`weather_changer` | `applyWorldTweaks` |
| `bridge_assist` | `applyBridgeAssist` |
| `anti_afk` | `applyAntiAfk` |
| `no_jump_delay` | `applyNoJumpDelay` |
| `chat_spammer` | `applyChatSpammer` |
| `triggerbot` | `applyTriggerBot` |
| `fullbright` | `applyFullbright` |
| `velocity` | `applyVelocity` |
| `no_hit_delay`、`reach`、`lag_range` | `leftClick` 的攻击冷却、距离和命中距离门控 |
| `anti_debuff` | `fillPotions` 读取药水 HUD 时的隐藏过滤 |

`wireModules()` 只给 `aim_assist` 设置了基于准星的 `TargetProvider`。它没有设置 `setCandidateProvider()`，因此 `TargetSwitchModel` 的候选目标切换逻辑仍未接入游戏侧。CB 也没有安装 AimAssist 的目标提供器。

## B. 自驱动模块与 OverlayRenderer 接线

### 自驱动模块（5）

源码中有 6 个模块重写 `onTick(GameApi)`；`inventory_cleaner` 只读取 `game.tickCount()`，不执行游戏动作，所以自驱动统计为 5 个。

| ID | 接线点 |
| --- | --- |
| `aim_assist` | `onTick` 通过平滑路径调用 `game.setYaw`，垂直跟踪时还调用 `game.setPitch`。 |
| `auto_clicker` | `onTick` 按节奏调用 `game.leftClick`。 |
| `right_clicker` | `onTick` 按节奏调用 `game.rightClick`。 |
| `sprint` | `onTick` 按条件调用 `game.setSprinting(true)`。 |
| `w_tap` | 攻击事件建立窗口后，`onTick` 按条件调用 `game.setSprinting(false)`。 |

### OverlayRenderer 显式接线（17）

`HudVisibilityModel.allMappings()` 当前有 13 项，和 `HudWidgetRegistry` 的 13 个可拖动控件一一对应。OverlayRenderer 另外直接门控 3 个 ESP 模块，并在按键轮询中读取 `panic`。

| ID | 接线点 |
| --- | --- |
| `watermark`、`coords_fps`、`potion_status`、`armor_status`、`text_gui`、`target_indicator`、`radar`、`keystrokes`、`clock`、`compass`、`reach_display`、`duel_info`、`friends` | 通过 `HudVisibilityModel` 映射到对应 HUD 控件；游戏内按模块启用状态显示，编辑模式放行已知控件。 |
| `tracers`、`player_esp`、`nametags` | `drawEsp` 直接检查模块类型和启用状态。 |
| `panic` | 按键轮询时检查绑定键，触发后调用 `RootState.disableAllModules()`。 |

ESP 的当前行为如下：

| 模块 | 当前绘制行为 |
| --- | --- |
| `tracers` | 通过距离、玩家筛选和固定的可见性参数后，绘制二维框和从屏幕底部指向框中心的线；它在 ESP 几何选择中优先于 `player_esp`。 |
| `player_esp` | 通过玩家/距离筛选后，在 `BOX` 或 `BOTH` 模式绘制二维框；当前没有独立的 `OUTLINE` 绘制。 |
| `nametags` | 对非空名称和正距离目标绘制名称，生命值大于 0 时追加血量；当前不读取 `show_health`、`show_distance` 或距离字号设置。 |

ESP 统一先做 64 格距离和相机前方剔除，再调用投影框计算；`tracers` 的可见性参数固定为 `true`，没有方块遮挡检测。雷达独立读取 `HudSource.espTargets()`。

### HUD 映射表（13）

| HUD 控件 ID | 门控模块 ID |
| --- | --- |
| `watermark` | `watermark` |
| `coords` | `coords_fps` |
| `potions` | `potion_status` |
| `armor` | `armor_status` |
| `arraylist` | `text_gui` |
| `keystrokes` | `keystrokes` |
| `target_info` | `target_indicator` |
| `radar` | `radar` |
| `clock` | `clock` |
| `compass` | `compass` |
| `reach_display` | `reach_display` |
| `duel_info` | `duel_info` |
| `friends` | `friends` |

这 13 项与 `docs/HUD_WIDGETS.md` 记录的注册控件一致。编辑模式只绕过模块启用门控，坐标、目标数据、攻击距离、决斗信息和好友名单仍取决于数据源。当前游戏侧仍没有把攻击距离写入 `ReachDisplayModule.onAttack(double, long))，也没有调用 `DuelInfoModule.begin()/setHealth()` 更新决斗数据。

## C. 纯配置、模型或待接线模块（29）

以下 ID 在 VanillaBridge、OverlayRenderer、HUD 映射和 5 个自驱动模块之外没有可计入的游戏动作或绘制入口。

| ID | 当前缺口 |
| --- | --- |
| `anti_bot` | 缺实体识别和目标事件调用方。 |
| `strafe` | 缺运动输入或速度读写接线。 |
| `mlg` | 缺下落状态、水桶槽位和放置/使用动作接线。 |
| `hitboxes` | 已缓存实体对象，但没有绘制实体包围盒。 |
| `chams` | 没有在实体模型渲染阶段应用着色或渲染状态。 |
| `xray` | 已有方块状态/位置采集，但没有按模块规则取消方块渲染或触发区块重建。 |
| `storage_esp` | 缺方块实体发现和世界绘制入口。 |
| `item_esp` | 缺掉落物枚举和世界绘制入口。 |
| `bed_plates` | 缺床方块位置和标记绘制入口。 |
| `trajectories` | 缺投掷物状态采样和轨迹绘制入口。 |
| `freelook` | 缺鼠标/按键接线及视角恢复调用。 |
| `clear_water` | 缺水体或水雾渲染参数应用入口。 |
| `block_overlay` | 缺选中方块轮廓绘制接线。 |
| `hit_color` | 缺受击实体颜色应用入口。 |
| `inventory_blur` | 缺 GUI 背景模糊绘制入口。 |
| `block_esp` | 已有方块记录快照，但缺筛选、投影和世界绘制。 |
| `cape` | 缺披风纹理加载和玩家渲染接线。 |
| `search` | 缺方块/实体匹配数据和标记绘制入口。 |
| `freecam` | 缺按键、独立相机更新和相机渲染接线。 |
| `projectiles` | 缺投射物枚举和模型/线条绘制调用。 |
| `spawner_finder` | 缺刷怪笼扫描和方框/指示线绘制调用。 |
| `rearview` | 缺后视相机按键、偏移和 FOV 应用接线。 |
| `auto_totem` | 缺生命/物品栏输入和自动交换执行。 |
| `inventory_manager` | 只有排序/垃圾判断，缺容器枚举和执行调用。 |
| `scoreboard` | 缺计分板文本输入和 HUD 绘制调用。 |
| `chat_filter` | 缺入站或本地聊天消息过滤调用。 |
| `name_protect` | 缺玩家名输入及聊天/玩家列表文本替换接线。 |
| `macros` | 支持宏存储、按键查询和文本展开，但尚未接入按键事件和聊天发送。 |
| `no_click_delay` | 游戏侧没有调用其 `canClick()` 或 `onClick()`；`leftClick()` 使用的是 `no_hit_delay`。 |

## VanillaBridge 能力表

| 能力 | 当前源码行为 |
| --- | --- |
| 安装与模块接线 | 绑定 Minecraft、玩家、世界、屏幕、设置、点击和目标字段；启动 RootState 后执行 `wireModules()`。 |
| 输入与动作 | 读取攻击、使用、前进、跳跃、后退和潜行键；支持左右键点击、跳跃、挥手、潜行、冲刺状态及快捷栏读写。 |
| 攻击与方块动作 | `leftClick()` 依次应用 `hit_select`、`no_hit_delay`、`reach`、`lag_range` 和 `fastbreak` 门控；右键路径应用 `fast_place`；tick 路径处理 `scaffold`、`block_in`、`auto_tool`、`auto_block` 和物品栏动作。 |
| 目标数据 | 读取准星实体、名称、生命和距离；`aim_assist` 使用准星目标提供器；ESP 数据源枚举其他玩家。 |
| HUD 数据 | 读取护甲、药水、目标名称/生命和目标状态；药水 HUD 可应用 `anti_debuff` 的隐藏模式。 |
| 世界与网络相关 | 支持世界时间、天气和 timer；`blink`、`fake_lag` 目前只计算决策值，没有网络包 hook。 |
| 世界渲染采集 | 方块 Hook 记录方块状态和位置，实体 Hook 按对象身份缓存每 tick 最多 128 个实体；这些缓存尚未被世界效果模块消费。 |
| 聊天与通知 | `sendChat()` 反射调用玩家 `sendChatMessage`；命令反馈和 Chat Spammer 可发送文本，`notify()` 回落到聊天。 |

## CheatBreaker（CbBridge）能力表

| 能力 | 当前源码行为 |
| --- | --- |
| 安装与探针 | 绑定 CB 1.8.9 的混淆字段和方法；`aac.cbprobe=true` 时在 install、post 和首次出现玩家的 tick 阶段记录字段探针。 |
| 游戏、视角与目标 | 读取 Minecraft、世界、玩家、坐标、偏航/俯仰、生命、受击时间和当前界面；通过动态目标绑定读取准星实体、目标名称、生命和距离。 |
| 输入与动作 | 结构扫描绑定攻击、使用、前进、跳跃和潜行键；支持左右键、冲刺、潜行、跳跃、挥手和快捷栏读写。 |
| CB 专用模块路径 | 直接处理 `safe_walk`、`auto_gap`、`auto_heal`、`throw_pot`、`auto_eat`、`auto_weapon`、`no_slow` 和 `anti_afk`；RootState 自驱动模块仍按 GameApi 能力运行。 |
| 攻击事件 | `leftClick()` 成功调用 CB 点击方法后分发 `dispatchAttack`；没有复用 VanillaBridge 的 `hit_select`、`no_hit_delay`、`reach` 或 `lag_range` 门控。 |
| HUD 数据 | `fillArmor()` 读取 4 个护甲槽；`fillPotions()` 读取活动效果并过滤非正时长；目标 HUD 可读准星实体数据。 |
| ESP 数据 | 尝试绑定世界实体列表，跳过自身并读取位置、名称、距离和玩家类型；宽度、高度和生命值有固定回退值。 |
| Overlay 与世界渲染 | `renderOverlay()` 转发给 OverlayRenderer；没有覆盖世界方块/实体回调，故不提供 VanillaBridge 的方块记录和实体渲染缓存。 |
| 聊天与通知 | Agent 已有 CB `chatSend` Hook，命令可以进入 `RootState.handleChatMessage()`；但 `chat()` 为空，命令反馈、通知和 Chat Spammer 文本不会显示或发送。 |

## 当前结论

VanillaBridge 已从 28 个显式模块 ID 扩展到 49 个，主要新增屏幕动作、准星战斗、方块动作、物品栏动作、SafeWalk、药水过滤和网络决策路径。OverlayRenderer 的 HUD 映射仍是 13 个控件，但新增的 `panic` 按键消费使其直接接线总数为 17。按注册表的 99 个模块去重后，70 个已有游戏侧入口或自驱动动作，29 个仍是模型、配置或待接入世界/GUI/网络 Hook 的模块。
