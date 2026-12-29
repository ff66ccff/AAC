# 模块接线状态（源码核对）

`Modules.ids()` 列出 99 个唯一 ID，`createAll()` 创建 99 个模块。`MisplaceModule` 未注册。下表按源码统计，每个模块只要在至少一种客户端有明确的桥接、绘制或自驱动动作入口，就计入覆盖数。各客户端的映射、设置效果和游戏内表现仍需分别验证。

## 汇总

| 项目 | 数量 | 口径 |
| --- | ---: | --- |
| 已注册模块 | 99 | `Modules.ids()` 的列表长度与不同 ID 数均为 99；`createAll()` 也创建 99 个模块，`MisplaceModule` 类未加入注册列表。 |
| VanillaBridge 显式接线 | 59 | 包括 `onWorldRender` 中的 Item ESP、Storage ESP、Hitboxes 和 Trajectories。 |
| OverlayRenderer 门控 | 24 | 13 个 HUD 控件、3 个实体标记、3 个方块标记、Item ESP、Storage ESP、Bed Plates，以及 `name_protect` 和 `panic`。 |
| CoreBridge 方块取消 | 1 | 非 CB 路径的 `xray`。 |
| 显式接线去重合计 | 82 | `59 + 24 + 1 − 2`。`item_esp` 和 `storage_esp` 各有 2D 和 3D 入口。 |
| 自驱动模块 | 5 | 在 `onTick(GameApi)` 中调用动作 API。 |
| 去重后已覆盖 | 86 | `82 + 5 − 1`。`aim_assist` 也已在 VanillaBridge 接线。 |
| 待接线或只有配置、模型 | 13 | `99 − 86`，逐项见文末。 |

统计以注册 ID 为单位。HUD 映射取自 `HudVisibilityModel`，同一模块在多个绘制位置使用也只计一次。CB 的接线是上述 ID 的子集，能力表单独列出限制。

## 运行时入口、聊天命令与渲染 Hook

- **客户端 tick**　`GameRuntime.onClientTick()` 首次调用 `CoreBridge.install()`，随后每 tick 调用桥接的 `tick()`。两种 bridge 都设置 GameApi 并启动/驱动 RootState；`RootState.tick()` 轮询世界加入/离开、受伤和攻击事件，再分发启用模块的 `onTick()`。
- **聊天命令**　CoreBridge 安装 `aac.chat`；Agent 的 `chatSend` 回调把消息交给 `RootState.handleChatMessage()`。只有去空白后长度至少为 2、以 `.` 开头的消息作为本地命令；处理成功时取消原发送，解析异常或普通聊天则放行。VanillaBridge 的聊天输出有效；CbBridge 的 `chat()` 为空，因此 CB 的命令反馈、通知和 Chat Spammer 没有实际输出。
- **世界和网络回调**　GameRuntime 将 `renderBlock`、`renderBlockPos`、实体进入/返回和包通知转给 CoreBridge；CoreBridge 再调用 Adapter。方块记录由 VanillaBridge 的成对状态/位置回调采集，每 tick 清理并保留当前与上一 tick 的快照，容量上限 4096；实体对象按身份去重，每 tick 最多 128 个。CB 不实现世界方块、实体或网络 Adapter 回调。
- **HUD 转发**　VanillaBridge 与 CbBridge 都把覆盖层转给 OverlayRenderer。VanillaBridge 拒绝 null 和 Minecraft 主对象接收方，避免把 CB 每帧入口误当 HUD 或重复绘制；CB 的 `clientRender` 每帧直接绘制 Overlay。

## Agent Hook 清单（按 Hook 名去重，15 个）

HookPlan 与 Hooks 共定义并装配 15 个不同名称；此数不按 OBF、SRG、NAMED 或客户端拆分。入站聊天包同时触发 `packetReceive` 通知和 `chatReceive` 取消判定。

| Hook | 当前注册情况 |
| --- | --- |
| `clientTick` | Vanilla/OptiFine OBF、Forge SRG、Lunar NAMED；CB 专用 runTick。 |
| `clientRender` | CB 专用 runGameLoop。 |
| `guiRender` | OBF、SRG、NAMED 的 `GuiIngame#renderGameOverlay` 与 `GuiScreen#drawScreen`。 |
| `guiInput` | Lunar NAMED 的 `GuiScreen#handleInput`。 |
| `chatSend` | Vanilla/OptiFine OBF、Forge SRG 的玩家聊天方法，以及 CB 专用聊天目标；Lunar 无目标。 |
| `renderBlock`、`renderBlockPos`、`renderBlockCancel` | OBF、SRG、NAMED 的 `BlockRendererDispatcher#renderBlock` 入口；前两者传方块状态/位置，第三者按判定结果提前返回 false。 |
| `renderEntity`、`renderEntityReturn` | OBF、SRG、NAMED 的 `RenderManager#doRenderEntity` 入口与正常返回前。异常退出不会触发返回 Hook。 |
| `worldRender` | OBF、SRG、NAMED 的 `EntityRenderer#renderWorldPass(IFJ)V` 入口。CB 没有该目标。 |
| `packetSend`、`packetCancel`、`packetReceive` | OBF、SRG、NAMED；发送通知与取消共用 NetworkManager 单参数 sendPacket 入口，`packetReceive` 在客户端聊天包 `handleChat` 上通知；CB 网络计划为空。 |
| `chatReceive` | OBF、SRG、NAMED；与 `packetReceive` 共用 `NetHandlerPlayClient#handleChat` 入口，调用独立 `aac.chatReceive` 判定，返回 true 时取消原 `handleChat`；CB 未装配网络 Hook。 |

## A. VanillaBridge 显式接线（59）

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
| `item_esp`、`storage_esp` | `onWorldRender` 读取物品和容器快照，交给 `WorldGl` 绘制 3D 包围框。 |
| `hitboxes`、`trajectories` | 同一入口绘制实体包围框和预测轨迹的折线或采样点。Hitboxes 只扩展绘制框，轨迹设置 `only_while_holding` 只检查手中是否有物品。 |

Chams 只对可见部分着色一次，没有遮挡后的第二次绘制。Xray 的取消判定在 CoreBridge 中单独计数。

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

### OverlayRenderer 门控（24）

| ID | 接线点 |
| --- | --- |
| `watermark`、`coords_fps`、`potion_status`、`armor_status`、`text_gui`、`target_indicator`、`radar`、`keystrokes`、`clock`、`compass`、`reach_display`、`duel_info`、`friends` | 由 `HudVisibilityModel` 的 13 项控件映射门控；编辑器模式放行已知控件，实际内容仍取决于对应数据。 |
| `tracers`、`player_esp`、`nametags` | `drawEsp` 直接检查启用状态，投影目标并绘制二维框、线或名称/血量。 |
| `block_esp`、`search`、`spawner_finder` | 从 VanillaBridge 方块快照构造二维标记，按距离、查询词、概率及各模块绘制设置筛选。CB 不提供该记录来源。 |
| `item_esp`、`storage_esp` | `itemStorageMarkers` 过滤并投影掉落物和容器快照，由 `drawEsp` 绘制 2D 框、标签和可选连线。 |
| `bed_plates` | `bedMarkers` 从近期方块记录识别床并投影 `Bed` 标签，仅在 2D 覆盖层绘制。 |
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

### 世界渲染验证范围

Vanilla、Forge 和 Lunar 的 `renderWorldPass` 入口通过 `worldRender` 回调转到 `VanillaBridge.onWorldRender`。Item/Storage ESP 的 2D 投影与 3D 包围框各有独立绘制路径。Bed Plates 依赖方块记录，走 2D 投影。已有[单元测试记录](VERIFICATION_LOG.md)覆盖 Hook 目标、采集、筛选和投影。实际画面、相机移动时的位置、深度关系及 GL 状态恢复都待进世界实测，详见[渲染记录](RENDER_HOOKS.md)。

### CoreBridge 方块取消接线（1）

非 CB 安装时，CoreBridge 在 `aac.blockCancel` 空缺时发布判定函数。Agent 在 `renderBlock` 通知和位置通知后同步调用判定；仅返回 Boolean.TRUE 才让原方法提前返回 false。CoreBridge 要求 Xray 已启用、玩家在世界中并成功解析方块 ID，再调用白名单模型；失败默认继续原渲染。切换设置后的区块重建仍未接入，实际可见效果未作客户端验证。

## 新通路（按当前源码）

| 通路 | 当前实现与范围 |
| --- | --- |
| `packetCancel` | HookPlan 在 NetworkManager 单参数 `sendPacket(Packet)` 入口先通知 `packetSend`，再同步调用 `aac.packetCancel`。CoreBridge 安装函数并委托 Adapter；VanillaBridge 客户端线程上按连接和队列状态判定，入队成功才取消原方法。CB 的网络 Hook 计划为空。 |
| `blink` | VanillaBridge 暂存真实包引用并在客户端 tick FIFO 重发；模型到期/最大包数释放前缀。关闭、换世界或连接失效时清队列。 |
| `fake_lag` | 以受伤或准星目标且攻击键/本 tick 攻击判定 combat，再按 FakeLag 设置采样延迟；与 Blink 同时启用时一包只入队一次，必须同时解除等待才重发。队列容量 512，满时新包放行；仅静态源码确认，实机线程和联机时序未验证。 |
| `chams` | VanillaBridge 在实体渲染进入时收集实体并保存颜色、纹理开关和 polygon mode，按模块可见颜色/样式应用单次 pass；实体正常返回时恢复，异常退出在后续 tick/HUD 入口兜底。CB 没有世界实体 Hook。 |
| `xray` | CoreBridge 的 `aac.blockCancel` 解析方块注册名（回退旧版名称）并调用白名单；不可见时取消该方块渲染。配置变化没有触发区块重建。 |
| `anti_bot` | 只在 VanillaBridge 的玩家 ESP 快照上收集规则事实并过滤目标；不会取消实体渲染、网络包或聊天。CB ESP 枚举没有 AntiBot 过滤。 |
| `name_protect` | OverlayRenderer 对已知名称的 HUD/nametag 文本做替换；缺少设置本地真名的桥接调用，因此默认可能无替换结果。聊天与 Tab 不接线。 |
| `friends` | OverlayRenderer 绘制好友 HUD，并在雷达/nametag 颜色路径按名单高亮；无游戏事件警报接线。 |

## CheatBreaker（CbBridge）能力表

[CB 2026.12.3 重映射](CB_REMAP_2026_12_3.md)保留 2026.11.0 兼容表。`CbNames` 按运行时类名选表，`HookPlan` 包含两套 tick、主循环和聊天发送目标。2026.12.3 的离线冷启动和[原生热注入](NATIVE_INJECTION.md)有初始化记录。官方启动器回归及下列功能的游戏内手测仍待完成。

| 能力 | 当前源码行为 |
| --- | --- |
| 安装与探针 | 绑定 CB 1.8.9 混淆字段/方法；`aac.cbprobe=true` 时在 install、post 和首次出现玩家的 tick 阶段记录探针。安装后设置 GameApi 并启动 RootState。 |
| 游戏、视角与目标 | 读取 Minecraft、世界、玩家、坐标、偏航/俯仰、生命、受击时间和界面；动态目标绑定读取准星实体名称、生命、距离及目标状态。 |
| 输入与动作 | 按构建名表绑定攻击、使用、前进、跳跃和潜行键，跳跃字段缺失时才尝试按键码补查前进和跳跃；支持左右键点击、冲刺、潜行、跳跃、挥手和快捷栏读写。点击后分发攻击事件。 |
| CB 专用模块路径 | `tick()` 在 `RootState.tick()` 后显式处理 `safe_walk`、`no_slow`、`anti_afk`，并由 `applyHotbar` 处理 `auto_gap`、`auto_heal`、`throw_pot`、`auto_eat`、`auto_item`、`throw_debuff`、`auto_pearl`、`auto_tool`、`auto_weapon`；消耗品按热栏物品和玩家状态选槽并按住使用键，工具/武器路径可切槽。`manageInventory(...)` 先确认当前打开的是玩家自身容器，再按盔甲评分和模块条件每 tick 至多执行一次盔甲槽 shift-click；`auto_armor`、`armor_switch` 因此有动作路径，缺少反射绑定时会放弃操作。`refill` 虽参与 `manage` 门控并传入该方法，但方法没有补货逻辑，而且仅启用 `refill` 时会被 `(armor == null && swap == null)` 拦下，不会执行整理动作。RootState 自驱动模块也可调用 CB 的 GameApi。 |
| 点击 | `leftClick()` 调用左击方法并分发攻击事件，`rightClick()` 设置 4 tick 使用冷却。CB 没有复用 VanillaBridge 的攻击距离、延迟和挖掘、放置门控。 |
| HUD 数据 | 读取四个护甲槽、活动药水效果、准星目标数据；不正的药水时长被过滤。 |
| ESP 数据 | 尝试遍历世界实体，跳过自身，读取坐标和名称，按 `livingBaseClass` 继承链估计玩家标记，可能包含非玩家生物；尺寸固定为 0.6×1.8、生命值固定为 20，没有 VanillaBridge 的 AntiBot 事实采样。 |
| Overlay 与世界渲染 | `clientRender` 驱动覆盖层，可读取实体列表。CB 缺少物品、容器快照及方块记录，不能提供 Item/Storage ESP 和 Bed Plates 等 2D 标记。未接入世界方块、实体和 `worldRender` 回调，Chams、Xray 和上述 3D 绘制均未接入。 |
| 聊天与网络 | Agent 有 CB `chatSend` 目标，但 CbBridge 的 `chat()` 为空；网络计划返回空列表，也没有 packetCancel/Blink/FakeLag 包通路。 |

## 待接线、纯配置或尚无游戏入口（13）

| ID | 当前缺口 |
| --- | --- |
| `auto_totem` | 无生命/物品栏判定与自动交换执行。 |
| `block_overlay` | 无选中方块轮廓应用入口。 |
| `cape` | 无披风纹理加载与玩家渲染接线。 |
| `clear_water` | 无水体渲染参数应用。 |
| `freecam`、`freelook`、`rearview` | 无相应按键/相机偏移、更新与恢复接线。 |
| `hit_color` | 无受击颜色应用入口。 |
| `inventory_blur` | 无 GUI 背景模糊绘制入口。 |
| `inventory_manager` | 无容器枚举和整理执行；现有 inventory cleaner 不等于该模块。 |
| `projectiles` | 尚未接入在途投射物和箭的标记。`trajectories` 绘制的是预测轨迹。 |
| `macros` | 宏存储和展开模型没有接到按键事件或聊天发送。 |
| `scoreboard` | 无计分板输入和 HUD 绘制调用。 |

[功能矩阵](FEATURE_MATRIX.md)按功能行列出同一批模块。进世界后的画面与操作应按[游戏内验证计划](IN_WORLD_TEST_PLAN.md)单独记录。
