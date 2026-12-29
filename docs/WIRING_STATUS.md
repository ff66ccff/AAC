# 模块接线状态（源码核对）

以 `Modules.ids()` 为准，逐项核对 `Modules.createAll()` 中的模块及其 `id()`。本文只做静态审计。“已覆盖”表示能在源码中找到模块专用的调用或绘制入口，部分入口仍缺游戏数据。CB 的适配能力单列，未做客户端实测。

## 汇总

| 项目 | 数量 | 口径 |
| --- | ---: | --- |
| 已注册模块 | 99 | `Modules.ids()` 中的 ID 数。 |
| VanillaBridge 显式接线 | 28 | `VanillaBridge` 中 `RootState.get().modules().get("...")` 命中的不同 ID。 |
| OverlayRenderer 显式接线 | 16 | `HudVisibilityModel` 的 13 个 HUD 控件映射，加上 `drawEsp` 对 `tracers`、`player_esp`、`nametags` 的类型与启用状态门控。 |
| 显式接线合计 | 44 | VanillaBridge 的 28 个 ID 与 OverlayRenderer 的 16 个 ID 无重复。 |
| 自驱动模块 | 5 | 模块自身的 `onTick` 实际调用了 `GameApi` 动作方法。 |
| 去重后已覆盖 | 48 | 44 个显式接线模块，加上 `auto_clicker`、`w_tap`、`right_clicker` 和 `sprint`。 |
| 待接线/纯配置或模型 | 51 | 99 个注册 ID 中尚未覆盖的部分。 |

只有 `aim_assist` 同时属于显式接线和自驱动模块。按 ID 去重后，`28 + 16 + 5 − 1 = 48`，连同待接线的 51 个模块共 99 个。通用的模块开关、设置、按键分发和辅助模型均不单独计数；这些数字由当前源码的 grep/Python 结果重算。

## 运行时入口

- **客户端 tick**　`GameRuntime.onClientTick()` 在首次调用时执行 `CoreBridge.install()`，随后每 tick 调用 `CoreBridge.tick()`。未预设适配器时，`CoreBridge` 按 Minecraft 类名选择 `CbBridge` 或 `VanillaBridge`，并先安装 `aac.chat` 处理器。两种桥接都调用 `RootState.tick()`；它轮询世界加入/离开、受伤和攻击事件，再调用 `ModuleManager.tick()` 分发已启用模块的 `onTick()`。
- **聊天命令**　`aac.chat` 调用 `RootState.handleChatMessage()`。去掉首尾空白后，以 `.` 开头且长度至少为 2 的消息交给 `CommandRegistry.dispatch()`。非空反馈走 `GameApi.sendChat()`，Vanilla 端调用玩家的 `sendChatMessage`，CB 端回落到空的 `chat()`。
- **渲染转发**　`GameRuntime.onHook()` 将 `renderBlock` 和 `renderEntity` 经 `CoreBridge` 转给适配器；`clientRender` 和 `guiRender` 都转发 Overlay。Vanilla 端的 `onRenderBlock()` 只计数，`onRenderEntity()` 每个 tick 最多缓存 128 个不同的实体对象。CB 未覆盖这两个默认空实现，因此不采集世界渲染回调。

## A. VanillaBridge 显式接线（28）

按 `RootState.get().modules().get("...")` 的字面量 ID 统计，表中列出直接查找模块的方法。`install()` 在 `RootState.start()` 后调用 `wireModules()`，目前只给 `aim_assist` 安装目标提供器。`tick()` 调用其余 `apply…` 方法；`leftClick()` 依次经过 `hit_select`、`no_hit_delay`、目标距离相关的 `reach`/`lag_range` 检查，成功点击后分发攻击事件并应用 `sprint_reset`。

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

### 自驱动模块（5）

99 个注册模块中，6 个重写了 `onTick(GameApi)`；按函数体内是否实际调用游戏动作方法统计，5 个属于自驱动模块。其中 `inventory_cleaner` 只读取 `game.tickCount()`，不执行游戏动作，归入 C 表。

| id | 接线点 |
| --- | --- |
| `aim_assist` | `onTick` 调用 `game.setYaw`，开启垂直跟踪时还调用 `game.setPitch`。 |
| `auto_clicker` | 自身 `onTick` 调用 `game.leftClick`。 |
| `w_tap` | `onAttack` 触发后，`onTick` 按条件调用 `game.setSprinting(false)`。 |
| `right_clicker` | 自身 `onTick` 调用 `game.rightClick`。 |
| `sprint` | 自身 `onTick` 按条件调用 `game.setSprinting(true)`。 |

### AimAssist 的目标切换

`AimAssistModule.setCandidateProvider()` 将候选 ID、距离和当前 tick 交给 `selectTargetSticky()`。该方法先设置 `switch_margin`（默认 1.0）和 `sticky_ticks`（默认 8），再调用 `TargetSwitchModel.select()`。若当前目标仍有效、比最近候选多出的距离不超过阈值，且距上次切换还不到指定 tick 数，就保留当前目标。否则选最近的有效候选。目标丢失、模块启停或离开世界时，`clearTarget()` 会重置选择状态。

目前 `VanillaBridge.wireModules()` 调用的是 `setTargetProvider()`，由 `crosshairTarget()` 返回一组 yaw 和 pitch。CB 未注入目标提供器。两端都没有调用 `setCandidateProvider()`，因此游戏侧尚未使用上述切换逻辑。

### OverlayRenderer 显式接线（16）

`HudWidgetRegistry` 注册的 13 个控件与 `HudVisibilityModel.allMappings()` 一一对应：`watermark`、`coords`、`potions`、`armor`、`arraylist`、`target_info`、`radar`、`keystrokes`、`clock`、`compass`、`reach_display`、`duel_info`、`friends`。`drawHudInternal()` 通过 `visibleWidgets()` 调用 `HudVisibilityModel.visible()`；该谓词把控件映射到模块 ID，再从 `ModuleManager` 查模块并要求存在且启用。编辑模式对已映射控件绕过启用检查，未知控件仍不可见。绘制内容仍取决于数据是否可用。除 13 个控件外，`drawEsp()` 通过 `enabledModule()` 单独查找并门控 `tracers`、`player_esp` 和 `nametags`。`tracers` 通过 `EspTracersModule.shouldDraw(distance, isPlayer, true)` 后在 `espGeometry()` 中产生方框和追踪线；否则 `player_esp` 通过距离和玩家筛选，只有 `drawBox()` 为真时产生方框。`nametags` 独立检查启用状态、非空名称和正距离，并复用投影框绘制名称与可用生命值。

`drawHudInternal()` 直接检查表中前 8 个控件。`drawExtraHudWidgets()` 检查从 `clock` 到 `friends` 的 5 个新增控件，再交给 `drawHudLines()` 绘制。其中时钟、攻击距离、决斗信息和好友列表通过 `widgetModule()` 按同一映射取模块实例，指南针直接读取游戏视角。

| 模块 ID | HUD 控件 ID | 绘制内容与数据来源 |
| --- | --- | --- |
| `watermark` | `watermark` | 绘制固定文字 `AAC`。 |
| `coords_fps` | `coords` | 进入世界后显示坐标和朝向，这里没有绘制 FPS。 |
| `text_gui` | `arraylist` | `TextGuiModel` 根据已启用模块生成列表。 |
| `potion_status` | `potions` | `potions.lines(true)` 显示效果和剩余时间。 |
| `armor_status` | `armor` | `armor.lines(true, true)` 显示护甲耐久百分比和进度条。 |
| `target_indicator` | `target_info` | `drawTargetInfo()` 读取目标快照，正常模式下无目标时跳过。 |
| `radar` | `radar` | `drawRadar()` 将 `espTargets()` 中的实体交给 `RadarModel`，显示水平距离不超过 32 格的标记。 |
| `keystrokes` | `keystrokes` | `drawKeystrokes()` 显示 WASD、空格、鼠标左右键和每秒点击次数。 |
| `clock` | `clock` | `clockText()` 用 `HudClockModel` 和系统时区显示时间。读取 `mode`，`12H` 用十二小时制，`INTERVAL` 隐藏秒数。未读取 `timezone` 和 `interval` 设置。 |
| `compass` | `compass` | `HudFormats.direction(game.yaw())` 生成朝向，编辑时空值显示 `S`。 |
| `reach_display` | `reach_display` | `reach.line(System.nanoTime())` 读取攻击距离，无测量值时显示 `Reach --`。 |
| `duel_info` | `duel_info` | `duel.lines()` 读取双方信息，未开始决斗时显示 `No duel`。 |
| `friends` | `friends` | 取 `friends.friends()` 的前 8 个名字，空列表仅在编辑时显示 `Friends: --`。 |
| `tracers` | — | `enabledModule()` 检查类型和启用状态；通过 `shouldDraw()` 后由 `espGeometry()` 选择二维方框与追踪线。 |
| `player_esp` | — | `enabledModule()` 检查类型和启用状态；按玩家/距离筛选，且 `drawBox()` 为真时绘制二维方框。若 tracers 对该目标通过筛选，则采用 tracers 几何；`drawOutline()` 在当前 OverlayRenderer 中没有调用。 |
| `nametags` | — | 独立按启用状态、非空名称和正距离筛选；共用 ESP 投影框，在标签颜色有效时显示名称与可用生命值。 |

`reach_display` 和 `duel_info` 已有绘制入口，游戏数据仍有缺口。`ModuleManager` 分发攻击事件时调用 `onAttack(GameApi)`，没有把距离和时间传给 `ReachDisplayModule.onAttack(double, long)`。游戏侧也未调用 `DuelInfoModule.begin()` 和 `setHealth()` 更新双方名称与生命值。

### ESP 投影前的剔除

`drawEsp()` 先调用 `tracers.shouldDraw(t.distance, t.player, true)` 筛选距离和实体类型；第三个可见性参数固定为 `true`，这里没有检测方块遮挡。随后 `espVisible()` 对目标相对相机眼位的偏移做两次检查。

1. `RenderCullingModel.inRange()` 要求三维距离的平方不超过 `64²`。即使模块的距离设置高于 64 格，这一步仍会剔除更远的目标。
2. 用视图矩阵的旋转部分计算 `viewZ = view[2] * dx + view[6] * dy + view[10] * dz`。`RenderCullingModel.inFront()` 要求 `viewZ <= -ESP_NEAR`（`ESP_NEAR = 0.05f`）。位于近裁剪面上的目标可以通过，离相机更近或位于相机后方的目标会被剔除。

通过两项检查后才调用 `EspModel.projectBox()`，投影无效时跳过绘制。雷达走独立的 `RadarModel` 路径。

### ClickGUI 控件与按键冲突

`drawClickGui()` 提供语言切换、配置切换、搜索、HUD 编辑和按键录入。`handleMouse()` 处理分类、模块开关、布尔开关、模式切换和数值滑块，右键可重置这三类设置。HUD 编辑器支持拖动控件，松开后保存布局，右键重置整个布局。

`BindManager` 从模块注册表读取当前绑定，交给 `KeybindConflictModel` 检查。`conflicts()` 只列出至少两个不同模块共用的正键码，按键码升序排列，组内模块 ID 按字典序排列。`wouldConflict(moduleId, keyCode)` 调用 `hasConflict()` 检查其他模块是否占用了拟绑定的键，忽略自身和非正键码，不修改绑定。

`pollTextInput()` 录入按键时直接调用 `setKeybind()`，没有查询冲突或阻止重复绑定。ClickGUI 关闭时，`pollModuleBinds()` 按 `bindings()` 轮询，跳过右 Shift 和 Esc。`onKeyDown()` 在松键前只触发一次，`onKey()` 按注册顺序切换同键的所有模块，`onKeyUp()` 清除按下状态。

## C. 纯配置/模型/待接线（51）

以下 51 个注册模块没有 A、B 两节所列的调用入口。表中按模块职责列出游戏侧仍缺少的数据或动作。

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
| `hitboxes` | 世界渲染模型 | 实体缓存尚未用于绘制实体包围盒。 |
| `chams` | 世界渲染模型 | 实体回调未应用模型着色或修改渲染状态。 |
| `xray` | 世界渲染模型 | 方块回调只计数，尚未按模块规则过滤方块或触发区块重建。 |
| `storage_esp` | 世界渲染模型 | 缺方块实体发现与世界绘制 hook。 |
| `item_esp` | 世界渲染模型 | 缺掉落物数据与世界绘制 hook。 |
| `bed_plates` | 世界渲染模型 | 缺床方块位置与世界绘制 hook。 |
| `trajectories` | 世界渲染模型 | 缺投掷物状态采样入口与世界绘制 hook。 |
| `freelook` | 视角模型 | 缺按键/鼠标事件接线及视角恢复调用。 |
| `clear_water` | 渲染配置模型 | 缺水雾/水体渲染参数应用 hook。 |
| `block_overlay` | 世界渲染模型 | 缺选中方块轮廓绘制接线。 |
| `hit_color` | 渲染配置模型 | 缺受击实体颜色应用 hook。 |
| `inventory_blur` | GUI 渲染模型 | 缺界面背景模糊绘制 hook。 |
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
| `inventory_cleaner` | 物品栏决策模型 | `onTick` 只读取 `tickCount`。缺槽位枚举与丢弃动作调用。 |
| `armor_switch` | 物品栏决策模型 | 缺装备耐久读取、候选装备枚举与交换调用。 |
| `throw_debuff` | 物品动作决策模型 | 缺目标/药水效果数据、物品选择与投掷调用。 |
| `auto_item` | 物品动作决策模型 | 只有物品使用决策。缺物品栏/快捷栏数据与实际使用调用。 |
| `inventory_manager` | 物品栏决策模型 | 只有排序/垃圾判断。缺容器枚举、排序和丢弃执行调用。 |
| `fast_place` | 动作策略模型 | 缺使用物品事件入口及放置节奏应用。 |
| `fastbreak` | 动作策略模型 | 缺挖掘事件入口及破坏节奏应用。 |
| `auto_respawn` | 生命周期模型 | 缺死亡状态输入与重生调用。 |
| `auto_reconnect` | 生命周期模型 | 缺断线检测、重连动作及 `onReconnected` 事件来源。 |
| `panic` | 按键/生命周期模型 | 缺按键事件及禁用模块集合的消费调用。 |
| `scoreboard` | HUD 模型 | 缺计分板文本输入与 HUD 绘制调用。 |
| `chat_filter` | 聊天模型 | 缺入站/本地聊天消息过滤调用。 |
| `name_protect` | 文本模型 | 缺真实玩家名输入及聊天/玩家列表文本替换接线。 |
| `macros` | HUD/命令模型 | 支持存储宏、按键查询和文本展开，尚未接入按键事件和聊天发送。 |
| `no_click_delay` | HUD 模型 | 游戏侧没有调用该模块的 `canClick()` 或 `onClick()`。`leftClick()` 查的是 `no_hit_delay`。 |

## Vanilla（VanillaBridge.java）能力表

`VanillaBridge.install()` 通过 `NameResolver` 绑定运行时成员，创建 `OverlayRenderer`，设置环境和 `GameApi`，启动核心后调用 `wireModules()`。成员查找按 OBF、SRG、具名命名空间处理；具体能力取决于当前客户端成员是否成功绑定。

| 能力 | 当前源码行为 |
| --- | --- |
| 游戏/世界与基础状态 | 反射绑定 Minecraft 玩家、世界、屏幕、设置和 FPS；读取玩家坐标、朝向、受伤时间、生命、坠落距离及运动量。 |
| 输入与动作 | 读取攻击、使用、前进、跳跃、后退和潜行键；支持左右键点击、挥手、跳跃、潜行状态及快捷栏槽位读写。 |
| 攻击门控 | `leftClick()` 先经 `attackAllowed()` 检查 `hit_select`；执行成功后分发攻击事件，并应用 `sprint_reset`。 |
| 聊天与通知 | 通过玩家 `sendChatMessage` 发送文本；聊天命令反馈可用。 |
| 世界时间与天气 | 支持世界时间读写；在可绑定时应用 timer、time_changer、weather_changer。 |
| HUD/实体数据 | 提供护甲、药水、目标名称/生命和目标状态；实体渲染回调缓存每 tick 最多 128 个不同实体，方块回调计数。当前两个渲染回调未调用世界效果模块。 |
| 模块专用逻辑 | `wireModules()` 为 `aim_assist` 安装基于准星目标的目标提供器；其余表 A 中模块在 VanillaBridge 内按 tick 或点击路径查找和应用。 |

## CheatBreaker（CbBridge.java）能力表

`CbBridge.install()` 绑定字段和方法，把自身注册为 `GameApi`，同时作为 `HudSource` 传给 `OverlayRenderer`，再启动核心。`tick()` 先处理一次性探针条件，再调用 `RootState.tick()`，没有运行 A 表中的 Vanilla 专用逻辑。每次 Overlay 渲染在确认已进入世界后，`OverlayRenderer.updateHudModels()` 都调用 `fillArmor()` 和 `fillPotions()`，然后更新目标快照与药水倒计时。以下结论基于反射绑定和回退分支，具体字段能否匹配取决于客户端版本。

| 能力 | 当前源码行为 |
| --- | --- |
| 安装与探针 | `install()` 绑定完成后，系统属性 `aac.cbprobe=true` 时立即执行 `probeFields("install")`；创建 Overlay、设置环境和 GameApi、调用 `RootState.start()` 后再执行 `probeFields("post")`。`tick()` 中仅在该属性为真、尚未探针且玩家对象已出现时执行一次 `probeFields("tick")`，随后才调用 `RootState.tick()`。 |
| 游戏与世界 | `inGame()` 检查 Minecraft 实例，`inWorld()` 要求世界和玩家对象都存在。 |
| 坐标与视角 | `playerX/Y/Z()`、`yaw()`、`pitch()` 读取字段，失败返回 0。`setYaw()`、`setPitch()` 写回角度。 |
| 冲刺 | `isSprinting()` 读取字段。`setSprinting()` 优先调用反射方法，仅在方法未绑定时尝试写字段。方法抛出异常时不会再写字段。 |
| 生命与受击 | `playerHealth()` 在没有玩家时返回 `0f`，玩家存在但读取失败时返回 `20f`。`playerHurtTime()` 读取失败时返回 `0`。 |
| 按键 | `bindKeys()` 按字段名查找攻击、使用、前进和跳跃键。仅当跳跃键字段缺失时，`bindMovementKeys()` 才按键码 17 和 57 补查前进与跳跃键。`pressed()` 读取失败返回 `false`。 |
| 点击 | `leftClick()`、`rightClick()` 反射调用 Minecraft 方法。左键方法成功返回后调用 `modules().dispatchAttack(this)`。 |
| FPS 与 tick | `fps()` 从字段读取，失败返回 `0`。`tickCount()` 返回 `RootState` 的 tick 计数。 |
| 聊天与通知 | `chat()` 为空。`notify()` 和继承的 `GameApi.sendChat()` 都调用 `chat()`，没有实际输出。 |
| 其他可选接口 | 沿用 `GameApi` 默认实现。潜行和后退键返回 `false`，快捷栏槽位和等级返回 `0`，世界时间返回 `-1`。设置潜行、切槽、挥手、设置世界时间和跳跃均为空操作。 |
| 护甲 HUD | `fillArmor()` 先调用 `clearAll()`，从玩家的 `InventoryPlayer.armorInventory` 按靴子、护腿、胸甲、头盔的顺序最多读取 4 槽，跳过空槽。通过反射方法读取名称、最大耐久和伤害，写入剩余耐久与最大耐久；最大耐久读取失败或非正时回退为 `1/1`。 |
| 药水 HUD | `fillPotions()` 先调用 `clear()`，遍历玩家 `activePotionsMap` 的非空值，只保留剩余 tick 数大于 0 的效果。读取 ID、时长和强度，强度最低为 0，`ambient` 固定为 `false`；`potionName(id)` 对未映射 ID 回退为 `Potion <id>`。 |
| 目标 HUD | `targetName()`、`targetHealth()`、`hasTarget()` 固定返回 `null`、`-1.0`、`false`。普通 HUD 不显示目标面板。 |
| 实体列表与 ESP | `ensureWorld()` 优先绑定 `IlIIIIIlIIlIllIIIIllIIIll`，否则查找首个元素带位置字段的非空 `List`。`espTargets()` 跳过自身和空对象，读取坐标与名称，计算距离并按类继承关系判断玩家。宽、高和生命值固定为 `0.6`、`1.8` 和 `20.0`。 |
| 相机 | `eyeX/Z()` 使用玩家坐标，`eyeY()` 为玩家 Y 加 `1.62`。`cameraYaw/Pitch()` 使用玩家角度，`fovDegrees()` 固定为 `70`。 |

> 本文数量及接线结论来自对当前源码的静态检索（grep/Python）和逐处核对；未做游戏内运行验证。

## 下一步建议

基于现有的 `renderBlock/renderEntity` 分发链和 VanillaBridge 实体缓存，为世界渲染模块补齐实体、方块和方块实体的数据采集、过滤及 3D 绘制。HUD 侧可继续接入 `scoreboard` 的计分板文本和绘制逻辑。CB 侧优先补齐聊天和目标数据读取。
