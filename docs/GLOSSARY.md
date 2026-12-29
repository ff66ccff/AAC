# AAC 中英术语表 / Glossary

本表按 AAC 仓库中的用法解释术语。模块名尽量沿用界面英文；反引号中的标识可用于查找源码和配置。默认注册以 [`Modules.java`](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 为准。默认注册、存在核心模型、接入游戏桥接和通过真实客户端验证是不同的状态。

## 模块、界面与配置

| 术语 | 英文 | 解释 |
| --- | --- | --- |
| 模块 | Module | 可独立启停的功能单元，继承 `AacModule`，有稳定 ID、分类和可选设置。模块管理器向已启用的模块分发相应事件。 |
| 模块分类 | Module Category | ClickGUI 的顶层分组。`Category` 按顺序定义战斗（Combat）、移动（Movement）、渲染（Render）、世界（World）、物品栏（Inventory）和 HUD。 |
| 设置 | Setting | 模块的可配置参数，例如开关、数值和模式。`Setting` 定义类型和默认值，数值设置还可定义范围和步长。 |
| 按键绑定 | Key Binding / Keybind | 将某个键关联到一个动作。AAC 的模块 `keybind` 用于切换模块；Minecraft 的 `KeyBinding` 则对应攻击、使用物品等游戏动作。 |
| 档案 / 预设 | Profile / Preset | 档案是有名称的配置快照，可保存模块启停、设置和按键绑定；预设是预先配好的一组值，例如 `legit.json` 和 `balanced.json`。 |
| 抬头显示（HUD） | Heads-Up Display (HUD) | 叠加在游戏画面上的信息层，可显示坐标、已启用模块、按键等；盔甲、药水和准星目标等组件还需要桥接提供数据。 |
| 点击界面（ClickGUI） | ClickGUI | 游戏内可用鼠标操作的配置面板，用于按分类浏览或搜索模块、切换模块、修改设置和绑定按键。 |
| HUD 编辑器 | HUD Editor | 调整 HUD 布局的界面。游戏内可拖动组件、重置位置；布局保存在独立的 `hud.json` 中。 |

## 架构与运行时

| 术语 | 英文 | 解释 |
| --- | --- | --- |
| 命名空间 | Namespace | 运行中 JVM 使用的一套类名和成员名。相同游戏符号在 OBF、SRG、NAMED 和 CB 环境中可能有不同名称。 |
| 混淆命名（OBF） | Obfuscated Names (OBF) | 原版或独立 OptiFine 1.8.9 JAR 使用的混淆名称；AAC 通过映射表将 MCP 键换成运行时符号。 |
| SRG 命名 | SRG Names | Forge 1.8.9 的运行时命名。AAC 的桥接保留 MCP 类名，把字段和方法解析成 `field_*`、`func_*` 等名称。 |
| 具名命名（NAMED） | Named / MCP Names | 游戏运行时保留可读的 MCP 类名与成员名；解析器原样使用这些名称。仓库以 Lunar 1.8.9 为例。 |
| CheatBreaker 命名（CB） | CheatBreaker Names (CB) | CheatBreaker 自有的混淆命名，可能随构建变化。当前通用 CB 映射表只覆盖类名，部分成员由专用桥接处理。 |
| 映射表 | Mapping Table | 将 MCP 类、字段、方法查找键对应到运行时符号的数据表。AAC 使用按版本组织的 TSV；方法查找还使用描述符区分签名。 |
| 钩子（hook） | Hook | 在游戏执行到某个位置时交出事件的接入点。AAC 的 tick 和渲染 hook 会把事件转交给运行时，再由桥接分发。 |
| 启动时入口（premain） | `premain` | JVM 加载启动时指定的 Java agent 后、应用主入口运行前调用的入口。 |
| 热附加 / 热注入 | Hot Attach / Dynamic Attach / `hot-inject` | 在游戏 JVM 已运行时通过 [`agentmain`](../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java) 加载 agent，无需重启游戏；验证日志用 `hot-inject` 标记这种注入方式，见[验证记录](VERIFICATION_LOG.md)。 |
| Java 代理（agent） | Java Agent | 加载到目标 JVM 中、可使用 Java Instrumentation 的组件。`aac-agent` 负责安装字节码转换器和 hook。 |
| 字节码改写 | Bytecode Transformation | 在类加载或重转换时修改 JVM 字节码。AAC 使用 ASM 在匹配的方法中插入事件分发代码。 |
| 重转换 | Class Retransformation | 让已加载且允许修改的类重新经过转换器；热附加时可用它处理已经加载的目标类。 |
| 注入 | Injection | 本仓库中指把 AAC 加载进游戏 JVM 并接入游戏运行流程，涵盖启动时加载和热附加。字节码改写是安装 hook 的一个环节。 |
| 游戏桥接 / 游戏接口 | Game Bridge / `GameApi` | `GameApi` 是核心用来读取游戏状态或请求操作的接口；`VanillaBridge`、`CbBridge` 等适配器负责对接具体游戏客户端。 |
| 游戏刻 | Tick | 游戏逻辑的一次更新，与渲染一帧是不同的事件。AAC 在 tick 中采样状态并驱动模块回调。 |
| 事件边沿检测 | Event Edge Detection | 比较相邻 tick 的状态来推断事件，例如攻击键由未按到按下、受伤计时上升、世界状态切换。攻击键上升沿不代表实际命中。 |
| 拟真层 | Humanization Layer | `aac-core` 中的 `human` 数学模型，用于描述点击节奏、视角轨迹和抖动等行为变化。模型本身不代表通过反作弊验证。 |
| 每秒点击数（CPS） | Clicks Per Second (CPS) | 点击频率的单位。Auto Clicker 有目标 CPS，并可按最近一秒发出的点击请求估算 CPS；请求数不等于命中数。 |

## 功能与模块

| 术语 | 英文 | 解释 |
| --- | --- | --- |
| 攻击距离 | Reach | 衡量可攻击目标的距离。`reach` 在通用桥接的左击路径中检查准星已有目标的距离，不延长准星射线。 |
| 击退控制 | Velocity | `velocity` 在受伤计时上升时按配置调整水平与垂直速度分量，从而改变所受击退。 |
| 疾跑重置 | W-Tap | `w_tap` 在收到攻击事件后按条件取消一次疾跑，通过疾跑状态模拟重置，不实际松开再按下 W。 |
| 命中选择 | Hit Select | `hit_select` 根据模式和受伤后的时间窗口决定是否放行桥接左击，不拦截所有手动攻击，也不确认命中。 |
| 自动点击 | Auto Clicker | `auto_clicker` 在游戏 tick 中按配置节奏请求左键点击，可要求按住攻击键才工作。 |
| 瞄准辅助 | Aim Assist | `aim_assist` 根据目标提供者返回的角度逐步调整视角。 |
| 准星触发攻击 | Triggerbot | `triggerbot` 在准星指向符合条件的实体时请求左键攻击。 |
| 反假人 | Anti Bot | `anti_bot` 从候选目标中筛除疑似假人；模块提供过滤判断，不删除游戏实体。 |
| 取消攻击间隔 | No Hit Delay | `no_hit_delay` 按模式和 tick 间隔判断是否放行桥接左击，不等于移除目标的受伤无敌时间。 |
| 自动右键 | Right Clicker | `right_clicker` 按配置请求右键动作，例如使用手中物品。 |
| 疾跑 | Sprint | `sprint` 在条件满足且玩家尚未疾跑时请求开启疾跑。 |
| 空中转向 | Strafe | `strafe` 的核心模型调整前后和横向输入分量；模型输出与游戏内写回是两个环节。 |
| 取消跳跃间隔 | No Jump Delay | `no_jump_delay` 处理连续跳跃之间的等待。 |
| 全亮 | Fullbright | `fullbright` 提高昏暗区域的可见度；通用桥接调整 gamma，并在禁用时恢复此前保存的亮度。 |
| 追踪线 / 实体连线 | Tracers | `tracers` 为选定实体绘制指示线；AAC 也用此模块开关控制同一渲染路径上的方框与标签。 |
| 实体标记（ESP） | Entity ESP | 用方框、连线或标签突出显示实体的渲染方式。AAC 的实体投影绘制依赖 `HudSource`，并由 `tracers` 驱动；没有默认注册的独立 ESP 模块。 |
| 搭路 | Scaffold | 移动时自动在脚下铺方块的功能。`scaffold` 已注册，核心提供脚下方块位置计算和放置条件判断。 |
| 搭桥辅助 | Bridge Assist | `bridge_assist` 为手动搭桥提供辅助，例如在满足条件时请求潜行；与以自动铺路为目标的 Scaffold 不同。 |
| 模拟延迟 | Fake Lag | 指暂缓发送移动更新的功能。`fake_lag` 已注册，核心提供延迟判定与时长；这不代表已接入网络发送。 |
| 游戏刻速率调节 | Timer | 通过倍率调整客户端 tick 速率。`timer` 默认注册；通用桥接在成功绑定计时器字段后写入倍率。 |
| 自动穿甲 | Auto Armor | 按防御、耐久等条件选出更合适的盔甲。`auto_armor` 的核心提供评分和换装判断。 |
| 自动选工具 | Auto Tool | 根据挖掘场景选择工具。`auto_tool` 的核心提供快捷栏槽位评估和切换判断。 |
| 自动投药 | Throw Potion / Throw Pot | `throw_pot` 根据生命值、药水数量等条件判断是否尝试投药。`VanillaBridge` 按快捷栏中的药水类别选择物品，不细分药水效果。 |
| 自动治疗 | Auto Heal | `auto_heal` 判断何时尝试用药水或金苹果恢复生命值；`VanillaBridge` 按模式在快捷栏中查找对应类别。 |
| 自动不死图腾 | Auto Totem | `auto_totem` 判断何时把不死图腾装备到副手；实际装备依赖有相应物品和副手的游戏版本及桥接。 |
| 聊天刷屏 | Chat Spammer | `chat_spammer` 按配置间隔重复发送设定文本；实际发送依赖客户端桥接。 |
| 雷达 | Radar | 用二维标记显示附近实体相对玩家的位置。HUD 雷达使用 `RadarModel` 计算标记，依赖 `HudSource` 提供目标数据；它不是独立注册的模块。 |
| 名称标签 | Name Tags | 在目标附近显示名字、生命值等信息。仓库有 `NameTagsModel`，没有默认注册的独立 Name Tags 模块；`tracers` 的渲染路径也可绘制简单的实体标签。 |

相关文档：[架构](ARCHITECTURE.md) · [游戏桥接](BRIDGE.md) · [模块参考](MODULES.md) · [GUI 与 HUD](GUI.md) · [功能矩阵](FEATURE_MATRIX.md)

## 补充术语

| 术语 | 英文 | 解释 |
| --- | --- | --- |
| HUD 门控 | HUD Visibility Gating | `HudVisibilityModel` 将已注册控件映射到模块 ID，模块关闭时隐藏控件，编辑器模式则放行全部已注册控件。 |
| HUD 控件（13 项） | HUD Widgets (13) | `HudWidgetRegistry` 注册的可拖动控件为 `watermark`、`coords`、`arraylist`、`potions`、`armor`、`target_info`、`radar`、`keystrokes`、`clock`、`compass`、`reach_display`、`duel_info` 和 `friends`。 |
| CheatBreaker 探测开关 | CheatBreaker Probe (`aac.cbprobe`) | 以 `-Daac.cbprobe=true` 启动 CB 时启用反射探测，用于记录玩家对象字段并核对盔甲与药水数据映射，详见[运行协议](PROTOCOL.md)。 |
| 聊天函数属性 | Chat Function Property (`aac.chat`) | `CoreBridge.install` 安装的 `Function<String, Boolean>`；聊天发送 hook 将消息交给它，只有返回 `Boolean.TRUE` 才拦截原发送方法。 |
| 聊天发送 hook | Chat Send Hook | 在 OBF 或 SRG 的 `EntityPlayerSP.sendChatMessage(String)` 入口检查消息，并通过 `aac.chat` 决定是否提前返回；当前支持的 AAC 点号命令会被拦截。 |
| 方块渲染 hook | `renderBlock` Hook | `BlockRendererDispatcher#renderBlock` 的入口 hook，向运行时分发 `IBlockState`；当前已接入 Vanilla/Forge 的 OBF、SRG、NAMED 目标，绘制层过滤仍待接入。 |
| 方块渲染位置通知 | [`renderBlockPos`](PROTOCOL.md) / Block Render Position Hook | 在同一次 `BlockRendererDispatcher#renderBlock` 调用入口，经 `aac.runtime` 分发槽 2 的 `BlockPos`。 |
| 方块渲染取消 | [`renderBlockCancel`](RENDER_HOOKS.md) / Block Render Cancellation Hook | 在方块渲染入口读取 `aac.blockCancel`，回调返回 `Boolean.TRUE` 时让原方法返回 `false` 并跳过方块几何写入。 |
| 实体渲染 hook | `renderEntity` Hook | `RenderManager#doRenderEntity` 的入口 hook，向运行时分发 `Entity`；当前已接入 Vanilla/Forge 的 OBF、SRG、NAMED 目标，实体绘制功能仍待接入。 |
| 实体渲染返回通知 | [`renderEntityReturn`](RENDER_HOOKS.md) / Entity Render Return Hook | 在 `RenderManager#doRenderEntity` 每个正常 `IRETURN` 前经 `aac.runtime` 分发实体，用于配对处理渲染状态恢复。 |
| 出站包通知 | [`packetSend`](NETWORK_HOOKS.md) / Outbound Packet Hook | 在单参数 `NetworkManager#sendPacket(Packet)` 入口通知出站请求，随后才执行 `packetCancel` 判定。 |
| 入站聊天包通知 | [`packetReceive`](NETWORK_HOOKS.md) / Inbound Chat Packet Hook | 在 `NetHandlerPlayClient#handleChat(S02PacketChat)` 入口通知入站聊天包，其他入站包不触发该 hook。 |
| 出站包取消 | [`packetCancel`](NETWORK_HOOKS.md) / Outbound Packet Cancellation Hook | 在 `packetSend` 之后同步判定包，回调返回 `Boolean.TRUE` 时跳过原始 `sendPacket` 方法体。 |
| 方块渲染取消属性 | [`aac.blockCancel`](PROTOCOL.md) / Block Render Cancel Property | `System.getProperties()` 中的 `Function<Object, Boolean>`，接收 `IBlockState` 并决定是否取消方块渲染。 |
| 出站包取消属性 | [`aac.packetCancel`](NETWORK_HOOKS.md) / Packet Cancel Property | `System.getProperties()` 中的 `Function<Object, Boolean>`，接收出站包并决定是否取消原始发送。 |
| Blink 队列 | [Blink Queue](NETWORK_HOOKS.md) | `VanillaBridge` 为启用 Blink 时接管的出站包保存引用和入队时间，按等待条件和 FIFO 顺序在后续 tick 中释放。 |
| 实体着色 | [Chams](RENDER_HOOKS.md) / Entity Chams | `ChamsModule` 决定目标后，`VanillaBridge` 在 `renderEntity` 与 `renderEntityReturn` 之间保存并恢复颜色、纹理和多边形模式等渲染状态。 |
| 透视方块 | [Xray](RENDER_HOOKS.md) / Xray | `XrayModule` 按白名单和 `show_all` 设置决定可见方块，桥接通过 `aac.blockCancel` 过滤不应写入的方块几何。 |
| 关闭文件日志参数 | [`-Daac.nolog`](PROTOCOL.md) / No-File-Log JVM Flag | 将 `aac.nolog` 设为 `true` 可关闭 agent 与 core 的文件日志，但不影响周期统计的标准输出。 |
| 检测扫描工具 | [`scan_detection`](../tools/scan_detection.py) / Detection Scan | `tools/scan_detection.py` 扫描 agent JAR 的类路径、字符串常量和 manifest，也可用 `--source` 扫描 agent 与 game 源码。 |
| 核心微基准工具 | [`bench_core`](../tools/bench_core.py) / Core Microbenchmark | `tools/bench_core.py` 编译并运行 AAC core 的 Java 8 微基准，以 JSON 行输出模块 tick、HUD 格式化和 ESP 投影指标。 |
| Agent JAR 校验工具 | [`verify_agent_jar`](../tools/verify_agent_jar.py) / Agent JAR Verification | `tools/verify_agent_jar.py` 检查 shadow JAR 的 manifest、Java agent 入口和关键类文件，并拒绝明显的源文件或测试类条目。 |
| 微基准基线 | `--baseline` / Benchmark Baseline | `bench_core.py --baseline FILE` 将当前 `nsPerOp` 与已有 JSON 基线比较，超过 `--threshold` 百分比时发出警告并返回状态码 `1`，详见[工具说明](../tools/README.md)。 |
| 属性键字符串发射 | `emitKeyString` / Property-Key String Emission | [`BytecodePatcher`](../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java) 将属性键逐字符写入注入字节码，避免把完整键作为连续明文字符串常量放入目标类。 |
| 属性键重建 | `reconstruct` / Property-Key Reconstruction | [`Hooks`](../modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java) 将整数字符码数组转换回 `aac.runtime` 等 `System.getProperties()` 属性键。 |
| 按字符码生成属性键 | `keyFromCodes` / Property-Key Generation from Codes | [`GameRuntime`](../modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java) 和 [`CoreBridge`](../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java) 通过整数字符码生成跨类加载器共享的运行时属性键。 |
| 名称保护 | `NameProtect` / Name Protection | [`NameProtectModule`](../modules/aac-core/src/main/java/dev/aac/core/modules/NameProtectModule.java) 让 Overlay 将已知名称替换为别名，并用于目标信息、决斗信息、好友列表和 nametag 文本；原版聊天与 Tab 文本尚未接线。 |
| 好友 HUD 高亮 | `Friends` HUD Highlight | [`FriendsModule`](../modules/aac-core/src/main/java/dev/aac/core/modules/FriendsModule.java) 提供好友列表，开启 `highlight` 后 Overlay 只给好友的雷达点和 nametag 使用好友色；名单仍需由外部数据填充，见[接线状态](WIRING_STATUS.md)。 |
| 目标切换滞回 | Target-Switch Hysteresis | `TargetSwitchModel` 在 `sticky_ticks` 窗口内保留当前目标，除非新目标的距离优势超过 `switch_margin`，以减少频繁切换。 |
| 按键绑定冲突 | Keybind Conflict | 两个或更多不同模块共享同一正按键码时形成的冲突；`KeybindConflictModel` 可查询冲突，`BindManager.wouldConflict` 可预检新绑定。 |
| CB 盔甲 / 药水映射 | CB Armor / Potion Map | CB 探测确认背包的 `ItemStack[4]` 护甲数组按靴子、护腿、胸甲、头盔排列，药水效果存于玩家相关类的 `Map<Integer, PotionEffect>`；`CbBridge` 据此填充盔甲和药水 HUD 模型。 |
| 组合键 | KeyChord | `KeyChordModel` 保存最多四个不重复的正键码，可判断整组按键是否按下、匹配当前按键集合并格式化名称。 |
| 药水颜色映射 | PotionColor | `PotionColorModel` 按药水效果 ID 返回稳定的不透明 ARGB 颜色，并提供十六进制颜色和替换透明度的辅助方法。 |
| 方块面 | BlockFace | `BlockFaceModel` 用上下南北东西六个方向表示方块面，并计算法线对应面、相对面、面中心和相邻放置位置。 |
| 视线向量 | LookVector | `LookVectorModel` 根据偏航角和俯仰角计算单位视线向量，并提供向量运算、距离及玩家眼部位置计算。 |
| 快捷栏选择 | Hotbar Selection | `HotbarSelectionModel` 按物品名称筛选快捷栏槽位，优先保留仍可用的当前匹配，否则选择耐久比例最高的匹配项。 |
| 盔甲换装选择器 | Armor Swap Selector | `ArmorSwapSelectorModel` 按盔甲部位和最低耐久比例筛选候选槽位，再按防护值、耐久比例和槽位索引选择。 |
| 玩家列表 | Tab List | `TabListModel` 清除格式颜色并规范化玩家列表文本，可提取非空行、清理页脚和统计不区分大小写的不同名称。 |
| 聊天消息拆分 | Chat Message Split | `ChatMessageSplitModel` 将聊天文本按最大行长贪心换行，尽量保持单词完整，并拆分超长单词。 |
| 角度归一化与最短角差 | AngleMath | `AngleMathModel` 将角度归一化到 `[-180°, 180°)`，并用带符号的最短角差表示从起始角转到目标角所需的方向和角度。 |
| 触及距离 | ReachDistance | `ReachDistanceModel` 计算玩家眼睛到目标包围盒的最短距离，并据此判断目标是否在触及范围内。 |
| 计时器速度 | TimerCalculation | `TimerCalculationModel` 将基础时长与上次余量相加后除以速度倍率，返回调整后的毫秒数和供下次计算使用的余量。 |
| 视场角 | Field of View (FOV) | `FovModel` 根据疾跑和潜行状态调整基础视场角，还可按画面宽高比将垂直视场角换算为水平视场角。 |
| 方块交互距离 | BlockReach | `BlockReachModel` 根据玩家眼睛到方块的最短距离判断能否与其交互，生存模式和创造模式的距离常量分别为 4.5 格和 5 格。 |
| 冷却追踪 | CooldownTracker | `CooldownTrackerModel` 按标识分别记录上次触发的游戏刻，判断冷却是否结束并计算剩余的游戏刻数。 |
| DDA 体素射线追踪 | RayTrace | `RayTraceModel` 用 DDA 算法沿射线逐格查找首个实心方块，返回方块坐标、命中面和距离（若起点就在实心方块内，面编号为 `-1`，距离为 `0`）。 |
| 实体筛选 | EntityFilter | `EntityFilterModel` 按最大距离筛选实体，可选择只保留玩家，默认按距离从近到远排序。 |
| 瞄准角度 | AimAngle | `AimAngleModel` 根据眼睛与目标位置计算偏航角和俯仰角，并可计算方向夹角及判断目标是否在视野范围内。 |
| 方块放置求解器 | Block Placement Solver | `BlockPlacementSolverModel` 查找目标实心方块周围的空位，并按方块面顺序返回可放置位置。 |
| 物品栏补充 | Inventory Refill | `InventoryRefillModel` 在快捷栏匹配物品数量低于要求时，从背包中查找首个名称匹配的槽位。 |
| 搭路放置 | Scaffold Placement | `ScaffoldPlacementModel` 计算玩家脚下的目标方块位置、朝向该位置的偏航角，并判断是否应在边缘潜行。 |
| 速度计算 | Velocity Math | `VelocityMathModel` 按概率缩放水平与垂直速度分量；未触发时保留原速度。 |
| 跳跃重置时机 | Jump Reset Timing | `JumpResetTimingModel` 根据受伤后的等待时间、受伤计时范围和概率判断是否应跳跃。 |
| 聊天发送冷却 | Chat Cooldown | `ChatCooldownModel` 根据最短发送间隔和发送次数上限判断能否发送非空白消息，并可单独检查消息是否与上次检查的内容相同。 |
| 护甲值 | Armor Points | `ArmorPointsModel` 为 HUD 估算护甲值，只计入仍有耐久的装备，头盔、胸甲、护腿和靴子分别计 2、6、5、2 点，每点对应 4% 减伤。 |
