# 模块接线状态（源码核对）

以 `Modules.ids()` 为注册口径，当前共有 99 个不同 ID（由源码列表实测）；`createAll()` 当前也创建 99 个模块，`MisplaceModule` 类存在但未注册。本文只做静态审计：能在游戏桥接、渲染门控或自驱动动作中找到明确调用的 ID 计为已覆盖；这不保证反射绑定在每个客户端构建都成功，也不等于所有模块设置均已实现或实机验证。

## 汇总

| 项目 | 数量 | 口径 |
| --- | ---: | --- |
| 已注册模块 | 99 | `Modules.ids()` 的列表长度与不同 ID 数均为 99；`createAll()` 也创建 99 个模块，`MisplaceModule` 类未加入注册列表。 |
| VanillaBridge 显式接线 | 55 | 在 VanillaBridge 中通过模块查找、类型化调用或显式模块路径接入的不同注册 ID。 |
| OverlayRenderer 门控 | 21 | 13 个 HUD 映射、3 个实体 ESP、3 个方块标记、`name_protect` 文字处理和 `panic` 按键门控。 |
| 其中 HUD/ESP/方块标记 | 19 | 13 个 HUD 映射、3 个实体 ESP、3 个方块标记；另有 `name_protect` 和 `panic` 两个非绘制门控。 |
| CoreBridge 方块取消 | 1 | 非 CB 路径以 `aac.blockCancel` 将 `xray` 接到方块渲染取消判定。 |
| 显式接线去重合计 | 77 | VanillaBridge、OverlayRenderer 与 CoreBridge 的模块 ID 并集；HUD 的 `friends` 等交叉引用只计一次。 |
| 自驱动模块 | 5 | 重写 `onTick(GameApi)` 并实际调用游戏动作 API 的模块。 |
| 去重后已覆盖 | 81 | 77 个显式接线 ID，加 5 个自驱动 ID，扣除已在 VanillaBridge 接线的 `aim_assist`。 |
| 待接线/纯配置或模型 | 18 | 99 个注册 ID 减去去重后的 81 个已覆盖 ID。 |

计算关系：显式接线并集 77；再加 5 个自驱动模块并扣除重复的 `aim_assist`，得到 81；待接线为 `99 - 81 = 18`。计数脚本从 `Modules.ids()`、VanillaBridge 的模块查找和调用、`HudVisibilityModel.allMappings()` 对应源码映射、OverlayRenderer 门控、CoreBridge 的 Xray 判定及各模块 `onTick(GameApi)` 实际动作调用提取 ID；OverlayRenderer 的额外文字保护与 panic 路径也纳入门控并集。

## 运行时入口、聊天命令与渲染 Hook

- **客户端 tick**　`GameRuntime.onClientTick()` 首次调用 `CoreBridge.install()`，随后每 tick 调用桥接的 `tick()`。两种 bridge 都设置 GameApi 并启动/驱动 RootState；`RootState.tick()` 轮询世界加入/离开、受伤和攻击事件，再分发启用模块的 `onTick()`。
- **聊天命令**　CoreBridge 安装 `aac.chat`；Agent 的 `chatSend` 回调把消息交给 `RootState.handleChatMessage()`。只有去空白后长度至少为 2、以 `.` 开头的消息作为本地命令；处理成功时取消原发送，解析异常或普通聊天则放行。VanillaBridge 的聊天输出有效；CbBridge 的 `chat()` 为空，因此 CB 的命令反馈、通知和 Chat Spammer 没有实际输出。
- **世界和网络回调**　GameRuntime 将 `renderBlock`、`renderBlockPos`、实体进入/返回和包通知转给 CoreBridge；CoreBridge 再调用 Adapter。方块记录由 VanillaBridge 的成对状态/位置回调采集，每 tick 清理并保留当前与上一 tick 的快照，容量上限 4096；实体对象按身份去重，每 tick 最多 128 个。CB 不实现世界方块、实体或网络 Adapter 回调。
- **HUD 转发**　VanillaBridge 与 CbBridge 都把覆盖层转给 OverlayRenderer。VanillaBridge 拒绝 null 和 Minecraft 主对象接收方，避免把 CB 每帧入口误当 HUD 或重复绘制；CB 的 `clientRender` 每帧直接绘制 Overlay。

## Agent Hook 清单（按 Hook 名去重，13 个）

HookPlan 与 Hooks 共定义并实际装配 13 个不同名称；此数不按 OBF、SRG、NAMED 或客户端拆分。入站聊天包同时触发 `packetReceive` 通知和 `chatReceive` 取消判定。

| Hook | 当前注册情况 |
| --- | --- |
| `clientTick` | Vanilla/OptiFine OBF、Forge SRG、Lunar NAMED；CB 专用 runTick。 |
| `clientRender` | CB 专用 runGameLoop。 |
| `guiRender` | OBF、SRG、NAMED 的 `GuiIngame#renderGameOverlay` 与 `GuiScreen#drawScreen`。 |
| `guiInput` | Lunar NAMED 的 `GuiScreen#handleInput`。 |
| `chatSend` | Vanilla/OptiFine OBF、Forge SRG 的玩家聊天方法，以及 CB 专用聊天目标；Lunar 无目标。 |
| `renderBlock`、`renderBlockPos`、`renderBlockCancel` | OBF、SRG、NAMED 的 `BlockRendererDispatcher#renderBlock` 入口；前两者传方块状态/位置，第三者按判定结果提前返回 false。 |
| `renderEntity`、`renderEntityReturn` | OBF、SRG、NAMED 的 `RenderManager#doRenderEntity` 入口与正常返回前。异常退出不会触发返回 Hook。 |
| `packetSend`、`packetCancel`、`packetReceive` | OBF、SRG、NAMED；发送通知与取消共用 NetworkManager 单参数 sendPacket 入口，`packetReceive` 在客户端聊天包 `handleChat` 上通知；CB 网络计划为空。 |
| `chatReceive` | OBF、SRG、NAMED；与 `packetReceive` 共用 `NetHandlerPlayClient#handleChat` 入口，调用独立 `aac.chatReceive` 判定，返回 true 时取消原 `handleChat`；CB 未装配网络 Hook。 |

## A. VanillaBridge 显式接线（55）

下表 ID 在 VanillaBridge 的模块访问、调用路径或类型化查找中去重。对 OverlayRenderer / CoreBridge 的额外接线另见后文。

| ID | 接线方法或路径 |
| --- | --- |
| `aim_assist` | `wireModules` 设置准星目标提供器；目标选择/转向由模块 tick 驱动。未设置候选目标提供器。 |
| `hit_select` | `attackAllowed` 与左键攻击门控。 |
| `auto_respawn`、`auto_reconnect` | `applyScreenActions`。 |
| `anti_fireball`、`silent_aura` | `applyCrosshairCombat`。 |
| `blink`、`fake_lag` | 出站包取消判定、FIFO 暂存与 tick 重发；详见“新通路”。 |
| `safe_walk` | `applySafeWalk`。 |
| `scaffold`、`block_in`、`fast_place`、`fastbreak` | 方块动作和左右键放置/挖掘节奏。 |
| `pitch_lock`、`no_slow`、`no_fall`、`anti_void` | 对应 tick 应用路径。 |
| `strafe`、`mlg` | tick 中读取移动状态并应用空中移动修正；MLG 检查下落、落点和水桶后执行使用。 |
| `auto_weapon`、`auto_tool`、`jump_reset`、`backtrack` | 热栏/工具选择、受击跳跃、准星实体位置采样等对应路径。 |
| `sprint_reset`、`auto_block` | 攻击后冲刺重置与战斗格挡路径。 |
| `auto_gap`、`auto_heal`、`throw_pot`、`auto_eat` | 消耗品检测和使用。 |
| `auto_item`、`throw_debuff`、`auto_pearl`、`auto_armor`、`armor_switch`、`chest_stealer`、`refill`、`inventory_cleaner` | 快捷栏、物品栏与容器动作。 |
| `timer`、`time_changer`、`weather_changer` | 游戏刻速率、时间和天气应用。 |
| `bridge_assist`、`anti_afk`、`no_jump_delay` | 对应辅助、周期动作和跳跃延迟路径。 |
| `chat_spammer` | tick 中生成并通过 VanillaBridge 聊天发送文本。 |
| `triggerbot`、`fullbright`、`velocity` | 准星攻击、亮度及击退路径。 |
| `no_click_delay`、`no_hit_delay`、`reach`、`lag_range` | 左键路径分别应用点击节奏、攻击冷却、距离和命中距离门控。 |
| `anti_debuff` | 读取药水 HUD 时按设置隐藏效果。 |
| `chat_filter` | `filterReceivedChat` 读取入站聊天包组件；启用 `filter_own` 且匹配 HIDE 规则时，由 CoreBridge 安装的 `chatReceive` 判定取消原 `handleChat`。 |
| `anti_bot` | ESP 玩家快照采集 ticks、ping/护甲/UUID 等事实，再调用 `AntiBotModule.isBot` 过滤目标。 |
| `chams` | 实体进入/正常返回 Hook 成对保存、应用并恢复单次可见模型着色状态；异常退出另在 tick/HUD 前兜底清理。 |

VanillaBridge 表内 55 个字面/类型化模块 ID 已含 `aim_assist`、`blink`、`fake_lag`、`strafe`、`mlg` 和 `no_click_delay`。Xray 不在该桥的模块 ID 查找表内，另由 CoreBridge 的取消回调接入。Chams 的可见单次 pass 读颜色和渲染类型设置；当前没有遮挡后的第二次绘制。方块取消生效与否依赖 Xray 启用、世界和方块 ID 解析，失败时放行。

## B. 自驱动模块与 OverlayRenderer 门控

### 自驱动模块（5）

按模块 `onTick(GameApi)` 的函数体静态搜索，其中 6 个重写者里 `inventory_cleaner` 只读 tickCount、不调用游戏动作；其余 5 个直接写转向或调用点击/冲刺 API。

| ID | 自驱动动作 |
| --- | --- |
| `aim_assist` | 平滑调用 `game.setYaw`；垂直跟踪时调用 `game.setPitch`。 |
| `auto_clicker` | 按节奏调用 `game.leftClick`。 |
| `right_clicker` | 按节奏调用 `game.rightClick`。 |
| `sprint` | 按条件调用 `game.setSprinting(true)`。 |
| `w_tap` | 攻击事件建立窗口后调用 `game.setSprinting(false)`。 |

### OverlayRenderer 门控（21）

| ID | 接线点 |
| --- | --- |
| `watermark`、`coords_fps`、`potion_status`、`armor_status`、`text_gui`、`target_indicator`、`radar`、`keystrokes`、`clock`、`compass`、`reach_display`、`duel_info`、`friends` | 由 `HudVisibilityModel` 的 13 项控件映射门控；编辑器模式放行已知控件，实际内容仍取决于对应数据。 |
| `tracers`、`player_esp`、`nametags` | `drawEsp` 直接检查启用状态，投影目标并绘制二维框、线或名称/血量。 |
| `block_esp`、`search`、`spawner_finder` | 从 VanillaBridge 方块快照构造二维标记，按距离、查询词、概率及各模块绘制设置筛选。CB 不提供该记录来源。 |
| `name_protect` | 对目标信息、决斗信息、好友列表和 nametag 标签文字调用替换逻辑；本地玩家真名未由 GameApi 提供，聊天/Tab 文本也没有接线。 |
| `panic` | Overlay 的按键轮询检查绑定并调用 `RootState.disableAllModules()`。 |

HUD 映射与注册控件逐一对应：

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

`friends` 会显示名单，并在启用高亮时给雷达 blip 和 nametag 着色。`name_protect` 只替换模块已知真名的文本，当前没有游戏侧设置该真名的调用；其 `protect_chat`、`protect_tab` 配置尚未用于聊天或 Tab Hook。ReachDisplay 和 DuelInfo 可以绘制模块模型数据，但游戏侧没有把攻击距离写入 `ReachDisplayModule.onAttack(double, long)`，也没有更新 DuelInfo 的对战数据。

ESP 先做距离（至多 64 格）和相机前方剔除，再投影包围框。Tracers 的可见性参数固定为 true，没有方块遮挡检测；`player_esp` 当前绘制二维框，Nametags 根据目标名称、正距离和生命值绘制标签。方块记录是渲染调用采样，不是区块完整扫描；CB 因缺记录无法显示方块标记。

### CoreBridge 方块取消接线（1）

非 CB 安装时，CoreBridge 在 `aac.blockCancel` 空缺时发布判定函数。Agent 在 `renderBlock` 通知和位置通知后同步调用判定；仅返回 Boolean.TRUE 才让原方法提前返回 false。CoreBridge 要求 Xray 已启用、玩家在世界中并成功解析方块 ID，再调用白名单模型；失败默认继续原渲染。切换设置后的区块重建仍未接入，实际可见效果未作客户端验证。

## 新通路（按当前源码）

| 通路 | 当前实现与范围 |
| --- | --- |
| `packetCancel` | HookPlan 在 NetworkManager 单参数 `sendPacket(Packet)` 入口先通知 `packetSend`，再同步调用 `aac.packetCancel`。CoreBridge 安装函数并委托 Adapter；VanillaBridge 客户端线程上按连接和队列状态判定，入队成功才取消原方法。CB 的网络 Hook 计划为空。 |
| `blink` | VanillaBridge 暂存真实包引用并在客户端 tick FIFO 重发；模型到期/最大包数释放前缀。关闭、换世界或连接失效时清队列。 |
| `fakelag` | 以受伤或准星目标且攻击键/本 tick 攻击判定 combat，再按 FakeLag 设置采样延迟；与 Blink 同时启用时一包只入队一次，必须同时解除等待才重发。队列容量 512，满时新包放行；仅静态源码确认，实机线程和联机时序未验证。 |
| `chams` | VanillaBridge 在实体渲染进入时收集实体并保存颜色、纹理开关和 polygon mode，按模块可见颜色/样式应用单次 pass；实体正常返回时恢复，异常退出在后续 tick/HUD 入口兜底。CB 没有世界实体 Hook。 |
| `xray` | CoreBridge 的 `aac.blockCancel` 解析方块注册名（回退旧版名称）并调用白名单；不可见时取消该方块渲染。配置变化没有触发区块重建。 |
| `anti_bot` | 只在 VanillaBridge 的玩家 ESP 快照上收集规则事实并过滤目标；不会取消实体渲染、网络包或聊天。CB ESP 枚举没有 AntiBot 过滤。 |
| `name_protect` | OverlayRenderer 对已知名称的 HUD/nametag 文本做替换；缺少设置本地真名的桥接调用，因此默认可能无替换结果。聊天与 Tab 不接线。 |
| `friends` | OverlayRenderer 绘制好友 HUD，并在雷达/nametag 颜色路径按名单高亮；无游戏事件警报接线。 |

## CheatBreaker（CbBridge）能力表

| 能力 | 当前源码行为 |
| --- | --- |
| 安装与探针 | 绑定 CB 1.8.9 混淆字段/方法；`aac.cbprobe=true` 时在 install、post 和首次出现玩家的 tick 阶段记录探针。安装后设置 GameApi 并启动 RootState。 |
| 游戏、视角与目标 | 读取 Minecraft、世界、玩家、坐标、偏航/俯仰、生命、受击时间和界面；动态目标绑定读取准星实体名称、生命、距离及目标状态。 |
| 输入与动作 | 结构扫描绑定攻击、使用、前进、跳跃、潜行键；支持左右键点击、冲刺、潜行、跳跃、挥手和快捷栏读写。点击后分发攻击事件。 |
| CB 专用模块路径 | `tick()` 在 `RootState.tick()` 后显式处理 `safe_walk`、`no_slow`、`anti_afk`，并由 `applyHotbar` 处理 `auto_gap`、`auto_heal`、`throw_pot`、`auto_eat`、`auto_item`、`throw_debuff`、`auto_pearl`、`auto_tool`、`auto_weapon`；消耗品按热栏物品和玩家状态选槽并按住使用键，工具/武器路径可切槽。`manageInventory(...)` 先确认当前打开的是玩家自身容器，再按盔甲评分和模块条件每 tick 至多执行一次盔甲槽 shift-click；`auto_armor`、`armor_switch` 因此有动作路径，缺少反射绑定时会放弃操作。`refill` 虽参与 `manage` 门控并传入该方法，但方法没有补货逻辑，而且仅启用 `refill` 时会被 `(armor == null && swap == null)` 拦下，不会执行整理动作。RootState 自驱动模块也可调用 CB 的 GameApi。 |
| 攻击门控 | 点击前应用 `no_hit_delay`、`reach`、`lag_range` 和 `fastbreak`；没有 Vanilla 的 `hit_select` 路径，且未接入 `no_click_delay`。右键使用 `fast_place`。 |
| HUD 数据 | 读取四个护甲槽、活动药水效果、准星目标数据；不正的药水时长被过滤。 |
| ESP 数据 | 尝试遍历世界实体，跳过自身，读取坐标/名称并识别玩家类型；尺寸固定为 0.6×1.8、生命值固定为 20，没有 VanillaBridge 的 AntiBot 事实采样。 |
| Overlay 与世界渲染 | CB `runGameLoop` 驱动 OverlayRenderer；没有实现 Adapter 的方块/实体回调，没有方块记录，也不运行 Chams/Xray 世界 Hook。Overlay 的实体 ESP 可用其目标枚举；`block_esp`、`search`、`spawner_finder` 因缺少方块记录来源而无标记。 |
| 聊天与网络 | Agent 有 CB `chatSend` 目标，但 CbBridge 的 `chat()` 为空；网络计划返回空列表，也没有 packetCancel/Blink/FakeLag 包通路。 |

## 待接线、纯配置或尚无游戏入口（19）

以下 ID 不在 VanillaBridge 的 54 个显式 ID、OverlayRenderer 的 21 个门控 ID、CoreBridge 的 Xray ID 或自驱动动作之外形成额外覆盖：

| ID | 当前缺口 |
| --- | --- |
| `auto_totem` | 无生命/物品栏判定与自动交换执行。 |
| `bed_plates` | 无床位置采样及标记绘制。 |
| `block_overlay` | 无选中方块轮廓应用入口。 |
| `cape` | 无披风纹理加载与玩家渲染接线。 |
| `clear_water` | 无水体渲染参数应用。 |
| `freecam`、`freelook`、`rearview` | 无相应按键/相机偏移、更新与恢复接线。 |
| `hit_color`、`hitboxes` | 无受击颜色应用或实体包围盒绘制；实体缓存不等于这些渲染功能。 |
| `inventory_blur` | 无 GUI 背景模糊绘制入口。 |
| `inventory_manager` | 无容器枚举和整理执行；现有 inventory cleaner 不等于该模块。 |
| `item_esp`、`projectiles`、`storage_esp`、`trajectories` | 无对应实体/容器/投掷状态采样及世界绘制入口。 |
| `macros` | 宏存储和展开模型没有接到按键事件或聊天发送。 |
| `scoreboard` | 无计分板输入和 HUD 绘制调用。 |

## 当前结论

按当前源码与 `Modules.ids()` 实测，注册 ID 为 99 个；VanillaBridge 显式接线 55 个，OverlayRenderer 门控 21 个（13 个 HUD 控件、3 个实体 ESP、3 个方块标记、`name_protect` 和 `panic`），CoreBridge 另接 Xray 1 个；去重显式并集为 77。Agent 当前有 13 个 Hook 名称；入站聊天同时有 `packetReceive` 通知和 `chatReceive` 取消判定。五个自驱动模块中 `aim_assist` 已在 VanillaBridge 并集内，故已有入口/动作共 81 个，99 个注册模块中 18 个仍待接线或只有配置/模型。PacketCancel、Blink、FakeLag、Chams、Xray、AntiBot、NameProtect、Friends 的实际范围分别见“新通路”；统计不代表客户端运行验证。

