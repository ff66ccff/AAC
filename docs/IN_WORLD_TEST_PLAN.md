# 游戏内验证计划

本文用于在 **Minecraft 1.8.9** 单人世界或获准的服务器测试环境中，按客户端检查 AAC 目前已有的游戏内接线。注册表共 99 个模块 ID；注册或配置成功不等于游戏行为已接线。下文只把源码中存在调用路径的行为列为可执行验证，纯模型、占位配置和缺少游戏数据的模块记录为未完成，不据此判定通过。

## 适用客户端与前置

适用目标为 Vanilla、Forge（含当前验证的 Forge + OptiFine）、Lunar Client、CheatBreaker（CB）。四端都先完成各自的 1.8.9 注入/启动冒烟检查，进入单人世界或服务器测试环境，等玩家、世界和 HUD 已就绪；确认 AAC tick 持续增长且没有持续异常。优先用可随时重置的单人世界。涉及攻击、自动点击、自动使用物品或聊天的步骤，只在单人世界或明确获准的环境执行。

- Vanilla、Forge、Lunar：检查 `~/.aac/logs/aac.log` 和 `~/.aac/logs/agent.log`。若启动时设置了非空 `-Daac.home=...`，改查该目录下的 `logs`。Vanilla/Forge 启动输出通常在终端；Lunar 默认在 `%TEMP%/lunar_run.out`。
- CB：同样检查两份 AAC 日志；启动统计输出默认在 `%TEMP%/cb_run.out`。CB 的 `overlays=0` 不单独表示 HUD 失败，应看 `renders`、`hud drawn first time` 和实际画面。
- 每轮记录前记下客户端、游戏版本、构建/模组组合及开始时间。日志是追加写入的，只核对本轮新增行。`agent.log` 用于确认目标类 hook 的 `patched`/重转换；`aac.log` 用于确认 root、bridge、overlay、入世界和命令反馈。
- ClickGUI/HUD 编辑器可用于查看控件预览和模块开关；关闭编辑器后，在正常游戏 HUD 下判断门控。需要切换模块时可用 GUI；聊天命令只按下文指定客户端验证。

## 最小验证步骤与日志核对

### 每项日志核对口径

以下各步骤都按同一轮的 AAC 日志时间点核对：每个模块切换前后记录 `aac.log` 与 `agent.log` 的时间/最近行，并观察游戏画面或状态。当前源码没有逐模块的运行效果日志，因此不能期待 `aac.log` 为每个模块输出“已生效”；`.modules`、ClickGUI 或 `.toggle` 反馈只能证明开关状态。`agent.log` 的 `patched` 只证明 hook 安装，不证明游戏效果。

- Combat、Movement、Inventory/World 表中的 VanillaBridge 项：先在 `aac.log` 确认本端 bridge 已安装且 tick 增长；`agent.log` 用于确认本轮目标 hook 已改写。逐项的开关效果以操作前后可观察状态记录；聊天 `.toggle` 时另查 `aac.log` 的 `command .toggle <id> -> toggled <id> on/off`。CB 没有这些 VanillaBridge 专用调用，必须把行为记为本端未验证，不能用初始化日志替代。
- Render/HUD：在 `aac.log` 查 `overlay ready`、`hud drawn first time`；逐项以正常 HUD 开/关画面和编辑器预览画面记录门控。HUD 行数据不具备时记录数据缺失，不要求额外模块运行日志。CB 同时查 `cb overlay ready` 并看实际画面；`overlays=0` 不作单独失败证据。
- 聊天命令：`agent.log` 查 OBF/SRG 聊天目标 `patched`；`aac.log` 查每条有反馈命令的 `command ... -> ...`。普通聊天应放行，通常没有命令反馈日志。CB 与当前未接入聊天 hook 的 Lunar 不执行该项。

### Combat（战斗）

| 项目 | 前置 | 操作 | 期望（启用/关闭及 HUD 门控） |
| --- | --- | --- | --- |
| `sprint` | 平坦安全区域，能观察冲刺状态；VanillaBridge 自驱动模块 | 站立/移动时分别启用、关闭模块，观察冲刺键状态或游戏表现；重复一次确认切换 | 启用时模块按条件请求冲刺，关闭后不再由该模块请求冲刺。无对应 HUD 控件；以 ClickGUI/`.modules` 状态和日志为准，不把网络或服务器限制造成的差异当作模块通过证据。 |
| `aim_assist` | 有可选目标的单人测试场景；不对其他玩家测试 | 面向附近实体，启用后缓慢改变视角观察；关闭后重复相同观察 | VanillaBridge 为其设置准星目标提供器，模块启用时可调用转向；关闭后该模块不应继续转向。仅验证接线/视角变化，不验证目标黏着切换模型（游戏侧未调用候选目标切换）。CB 尚无准星目标接线；其他端须以实际 bridge/映射为准。无 HUD 门控。 |
| `auto_clicker` / `right_clicker` | 单人世界、空旷安全位置；先确认游戏允许且可观察点击动作 | 单独启用一个模块，观察左键/右键交互；关闭后保持按键不动再观察。不要同时启用两者 | 启用时各自 `onTick` 请求对应点击，关闭后停止。未接线客户端可能没有动作；无 HUD 门控，按本端适配器是否支持点击解释结果。 |
| `hit_select` / `reach` / `lag_range` / `no_hit_delay` | 可重复进行近距离攻击的单人测试目标 | 分别记录关闭与开启时攻击；对 `reach`/`lag_range` 只观察 `leftClick` 的距离门控，对 `hit_select` 观察允许/拒绝路径；`no_hit_delay` 只核对开关状态 | VanillaBridge 的点击路径查找 `hit_select`、`reach`、`lag_range` 和 `no_hit_delay`。开关只影响各自门控；`no_click_delay` 是另一个模块，目前其 `canClick/onClick` 未被游戏侧调用，不应与 `no_hit_delay` 混为一谈。无 HUD 门控。 |
| `velocity` | 单人测试目标可造成一次可控击退；避免高处/危险区域 | 记录模块关闭时受击位移，再开启后在相同条件观察；完成后关闭 | VanillaBridge 的 `applyVelocity` 在启用时应用设置，关闭后不应用。伤害来源、碰撞和服务器同步会影响位移；无 HUD 门控。 |

### Movement（移动）

| 项目 | 前置 | 操作 | 期望（启用/关闭及 HUD 门控） |
| --- | --- | --- | --- |
| `no_slow` | 有食物或可使用物品；平地 | 启用时边移动边使用物品，关闭后重复 | VanillaBridge 有 `applyNoSlow` 调用；启用与关闭应分别进入/退出该模块逻辑。只以实际可观察移动差异和模块状态记录；无 HUD 门控。 |
| `no_fall` / `anti_void` | 单人测试世界的低处安全落差/可恢复平台；不要在服务器边缘测试 | 每次只开一个模块，做一次可控下落或靠近安全边缘；关闭后在同一场景比较 | VanillaBridge 存在对应 `applyNoFall`、`applyAntiVoid` 调用。按模块开启状态观察其处理；无法安全复现时填“未验证”，不要以开关成功代替效果通过。无 HUD 门控。 |
| `no_jump_delay` / `pitch_lock` / `jump_reset` / `backtrack` / `sprint_reset` | 可重复移动或攻击的单人测试场景 | 各模块单独启用再关闭，按其名称对应的跳跃、视角、受击/攻击或冲刺重置时机观察；记录日志和可见状态 | VanillaBridge 有对应调用入口（`sprint_reset` 在成功点击后处理）。模块关闭时不应应用该模块逻辑。难以从画面区分的细节记为“接线已观察、效果未确认”；无 HUD 门控。 |
| `bridge_assist` | 单人世界、平整且安全的方块边缘；准备可放置方块 | 单独开关模块并尝试常规走到边缘/放置操作；不使用自动搭建类待接线模块 | VanillaBridge 有 `applyBridgeAssist`，但以源码实际可读输入/动作及场景结果记录；若本次没有合适输入或可见差异，记“未验证”。`scaffold`、`safe_walk`、`strafe`、`blink` 等没有相应游戏接线，不能作为已实现移动效果测试。无 HUD 门控。 |

### Render 与 HUD（渲染）

| 项目 | 前置 | 操作 | 期望（启用/关闭及 HUD 门控） |
| --- | --- | --- | --- |
| 13 个 HUD 控件：`watermark`、`coords_fps`、`text_gui`、`potion_status`、`armor_status`、`target_indicator`、`radar`、`keystrokes`、`clock`、`compass`、`reach_display`、`duel_info`、`friends` | 已进世界并有 HUD；准备可显示的数据（如药水效果、护甲、附近实体） | 对照每个控件对应模块逐项启用、关闭；关闭时进入 HUD 编辑器查看预览，再退出编辑器观察正常 HUD。对应关系见下表 | 正常 HUD 中模块开启才允许绘制，关闭后隐藏；HUD 编辑器对已注册的 13 个控件绕过开关显示预览。文本内容仍需数据：无目标/决斗/好友/攻击距离时可能为空或占位。 |
| `fullbright` | 有明暗差异的区域，保持同一地点与画面设置 | 记录关闭时亮度；启用后观察；关闭并确认恢复 | VanillaBridge 有 `applyFullbright`。启用时按模块设置应用亮度，关闭后不再应用。无独立 HUD 控件；不把其他画面增强设置造成的亮度变化算作通过。 |
| `tracers` / `player_esp` / `nametags`（二维 Overlay 路径） | VanillaBridge 能提供附近其他玩家实体数据；优先单人测试中使用可见目标，目标在 64 格内且位于视野前方 | 逐个启用并观察 Overlay 方框/线/名称，再关闭；不要同时开多个以免混淆 | 这些模块有 OverlayRenderer 的启用门控和投影绘制入口；目标筛选、投影和数据可用时才绘制。此处验证的是屏幕 Overlay，不是世界 3D 模型效果。CB 实体列表内容仍待核实。 |
| `xray` / `chams` / `hitboxes` 及其他世界 3D 效果 | 仅记录当前状态，不做“通过”测试 | 可切换模块确认配置状态，但不以画面无变化作为客户端故障 | **已知未实现：**方块/实体回调尚未应用 Xray 过滤、Chams 着色或 Hitboxes 等世界绘制；世界 3D 渲染未完成。启用开关不代表效果可用；没有对应 HUD 门控。 |

13 个 HUD 控件的真实门控映射：

| 控件 | 门控模块 |
| --- | --- |
| `watermark` | `watermark` |
| `coords` | `coords_fps` |
| `arraylist` | `text_gui` |
| `potions` | `potion_status` |
| `armor` | `armor_status` |
| `target_info` | `target_indicator` |
| `radar` | `radar` |
| `keystrokes` | `keystrokes` |
| `clock` | `clock` |
| `compass` | `compass` |
| `reach_display` | `reach_display` |
| `duel_info` | `duel_info` |
| `friends` | `friends` |

### Inventory / World（物品栏与世界）

| 项目 | 前置 | 操作 | 期望（启用/关闭及 HUD 门控） |
| --- | --- | --- | --- |
| `auto_weapon` / `auto_block` | 单人世界，快捷栏内有合适物品 | 各自单独启用并触发一次对应攻击/防御场景，再关闭重做 | VanillaBridge 有相应调用。只核对已存在的选槽/动作路径与开关差异；若物品或场景不满足，记“未验证”。无 HUD 门控。 |
| `auto_gap` / `auto_heal` / `throw_pot` / `auto_eat` | 单人世界，物品在快捷栏，按模块条件准备生命值/食物；避免消耗重要物资 | 单独启用一个模块，满足其触发条件并观察使用；关闭后在可恢复条件下复测 | VanillaBridge 的 consumables 路径查找这些模块。只有确实满足触发条件才记录效果；未准备条件不能判通过。无 HUD 门控。 |
| `timer` / `time_changer` / `weather_changer` | 可修改时间/天气的单人世界 | 记录当前时间/天气，逐个启用、关闭并观察世界状态；结束后恢复存档状态 | VanillaBridge 存在 `applyWorldTweaks` 调用。启用时按模块设置尝试应用，关闭后停止该模块应用；权限或世界规则可能限制结果。无 HUD 门控。 |
| 其他 Inventory/World 注册项 | 无需逐个操作 | `scaffold`、`block_in`、`auto_armor`、`auto_tool`、`chest_stealer`、`refill`、`inventory_cleaner`、`armor_switch`、`auto_totem`、`auto_item`、`inventory_manager`、`fast_place`、`fastbreak`、`mlg`、`storage_esp`、`item_esp`、`bed_plates`、`block_esp`、`search`、`spawner_finder`、`projectiles` 等先核对模块状态和本计划已知限制，不把模型/配置存在当成实际游戏功能 | 多数缺少槽位、方块/实体数据或执行/绘制 hook；具体缺口以 `docs/WIRING_STATUS.md` 为准。未接线项标记“未完成”，无 HUD 门控，除前述 ESP/HUD 映射外不期待控件显示。 |

### 聊天命令

| 项目 | 前置 | 操作 | 期望（启用/关闭及 HUD 门控） |
| --- | --- | --- | --- |
| 1.8.9 OBF / SRG 命令 hook | Vanilla/OptiFine 的 OBF，或 Forge 的 SRG；单人世界；至少一个已存在档案可用于 profile 测试 | 依次输入 `.help`、`.modules`、`.toggle sprint` 两次、`.lang zh_cn`、一个有效 `.profile <name>`；再发送普通聊天文本 | 点号命令由本地处理，`.modules` 与 99 个注册 ID 对应，toggle 两次状态反转，语言/档案有反馈；普通聊天照常发送。`sprint` 状态可在命令或 GUI 中开关；聊天命令自身无 HUD 门控。查看 `aac.log` 的 `command ... -> ...` 反馈。VanillaBridge 的命令反馈可能也发往服务器。 |
| hook 未覆盖客户端 | Lunar 当前为 NAMED 路径，未注册 NAMED 聊天目标；CB 没有聊天 hook | 不以 `.help` 是否生效作为四端共同要求；只在 OBF/SRG 两类执行上项 | OBF 目标 `bew.e(String)`；SRG 目标 `EntityPlayerSP.func_71165_d(String)`。Lunar/CB 聊天 hook 当前不应判通过；CB `chat()` 为空且不拦截聊天。 |

## 日志核对速查

- `~/.aac/logs/agent.log`：本轮应能找到 agent 启动方式（premain/hot-inject）及对应目标类 `patched` 或重转换记录。聊天命令项重点确认 OBF/SRG 聊天目标已改写。没有目标 `patched` 时先记 hook 未确认，不要把游戏内命令失败直接归因于命令解析。
- `~/.aac/logs/aac.log`：查 `root started`（应为 `modules=99`）、bridge 安装、`overlay ready`、`world joined at tick`、`hud drawn first time`；命令反馈查 `command ... -> ...`。这些行证明初始化/入口发生，不单独证明某个模块效果正确。
- 游戏启动输出：比较同次运行至少两条 `[AAC] started=true ticks=...`，确认 ticks 增长；CB 同时看 renders。Vanilla/Forge 常在终端，Lunar/CB 通常在各自 `%TEMP%` 输出文件。
- 失败或无法复现时保存客户端版本、模块初始/结束状态、场景、时间点和相邻日志行。没有合适目标、条件或数据源时填写“未验证”，不要推断为通过。

## 当前已知未完成 / 未验证

- **CB 目标信息：**`CbBridge` 尚未接入准星命中结果；`hasTarget()` 固定返回 false、名称为空、生命值为 -1。CB 附近实体列表字段虽已绑定，其实际内容与坐标仍待在世界中核实。
- **CB 聊天 hook：**未接入，CB 聊天命令不可用；`CbBridge.chat` 为空。
- **聊天覆盖：**现有 hook 仅注册 1.8.9 OBF（Vanilla/OptiFine）和 SRG（Forge）。Lunar 的 NAMED 聊天目标未注册，故不把 Lunar 命令列为已支持。
- **世界 3D 渲染：**Xray、Chams、Hitboxes、Block ESP、Storage ESP、Item ESP、Bed Plates、Trajectories 等世界绘制未完成。Vanilla 的世界回调当前只计数/缓存；CB 未覆盖相同回调。`tracers`、`player_esp`、`nametags` 的 Overlay 路径应与 3D 世界效果分开记录。
- **客户端/版本：**现有实测以 Minecraft 1.8.9 为范围；1.7.10 及其他版本/客户端构建未验证。四客户端的注入、tick、HUD 初始化记录不等同于每个模块均已在四端实测。
- **其余注册模块：**`docs/WIRING_STATUS.md` 标为纯配置、模型或待接线的模块不属于本次可执行功能通过项；HUD 控件即使已接线，也可能因缺目标、决斗、好友或其他游戏数据而无内容。

## 记录表模板

每个模块/控件、每个客户端单独一行；“结果”使用通过、失败、未验证、未完成之一。注明启用与关闭两种状态是否都观察到；适用 HUD 项时记录正常 HUD 和编辑器预览两种门控表现。

| 客户端 | 模块 | 结果 | 备注 |
| --- | --- | --- | --- |
| Vanilla / Forge / Lunar / CB |  |  | 版本/场景、前置是否满足、启用与关闭现象、HUD 门控、日志文件与时间点/关键行、未验证原因 |
|  |  |  |  |
|  |  |  |  |

**报告行数：112 行。**
