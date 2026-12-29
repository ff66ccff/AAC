# AAC 架构

AAC 把客户端差异留在注入、映射和游戏桥接层。核心模块只操作 `GameApi`，不直接引用 Minecraft 类，也不负责识别游戏的类加载器或命名空间。

## 分层与数据流

```text
agent（HookPlan / BytecodePatcher）
  → Hooks / GameRuntime（事件分发）
  → CoreBridge（选择并缓存 adapter）
  → VanillaBridge / CbBridge（反射适配）
  → GameApi（core 游戏操作）/ HudSource（HUD 与实体快照）
  → OverlayRenderer（HUD、ClickGUI、2D ESP 绘制）
```

agent 的 hook 事件由 `GameRuntime` 接收，再经 `CoreBridge` 转给所选 bridge；bridge 向 `RootState` 提供 `GameApi` 并驱动 tick。overlay 回调也经 `CoreBridge` 到 bridge，再交给 `OverlayRenderer`。`HudSource` 是 renderer 可选的数据接口，不是 `GameApi` 的父接口；`VanillaBridge` 和 `CbBridge` 均实现两者。

### Agent hook 列表

当前 1.8.9 计划包含以下逻辑 hook 名：

| hookName | 处理路径 |
| --- | --- |
| `clientTick` | `GameRuntime.onClientTick` 保存客户端对象；首次调用 `CoreBridge.install`，每次调用 `CoreBridge.tick`。 |
| `clientRender` | `GameRuntime` 增加渲染计数并调用 `CoreBridge.overlay`，CB 的 `runGameLoop` 使用此入口。 |
| `guiRender` | `GameRuntime.onGuiRender` 增加覆盖层计数并调用 `CoreBridge.overlay`。 |
| `guiInput` | `GameRuntime` 增加 GUI 输入计数。 |
| `renderBlock` | `GameRuntime` 经 `CoreBridge.renderBlock` 调用 `Adapter.onRenderBlock`；`VanillaBridge` 统计方块渲染调用次数。 |
| `renderEntity` | `GameRuntime` 经 `CoreBridge.renderEntity` 调用 `Adapter.onRenderEntity`；`VanillaBridge` 按对象身份缓存渲染到的实体。 |
| `chatSend` | `BytecodePatcher` 在 `EntityPlayerSP.sendChatMessage(String)` 入口调用 `aac.chat`；回调返回 `true` 时直接返回，取消原消息发送。该路径不经 `aac.runtime`。 |

`renderBlock` 和 `renderEntity` 是普通通知，参数分别为方块状态和实体；`chatSend` 是返回布尔值的聊天拦截入口。

| 层 | 职责 |
| --- | --- |
| `aac-launcher` | 在独立进程中列出 JVM、选择 PID、定位 agent JAR，通过 JDK Attach API 调用 `VirtualMachine.loadAgent`。 |
| `aac-agent` | 处理 `premain` 和 `agentmain`。`HookPlan` 提供匹配规则，`GameTransformer` 与 `BytecodePatcher` 改写目标方法（方法入口内联 JDK-only 分发代码，不新增方法/字段），`Hooks` 仅供测试与同加载器调用。 |
| `aac-game` | `GameRuntime` 接收 hook 事件；`CoreBridge` 查找适配器，`VanillaBridge` 与 `CbBridge` 通过反射实现 1.8.9 游戏桥接。tick 和 HUD/ClickGUI 渲染事件均转发到相应 bridge。 |
| `aac-core` | `RootState` 持有游戏接口、模块状态、档案和 i18n；`ModuleManager` 分派模块事件；`human` 提供独立的行为数学模型。游戏侧 `OverlayRenderer` 读取核心状态并绘制 HUD/ClickGUI。 |
| `aac-mapping` | 读取并缓存 TSV，将 MCP 键解析成运行时符号；成员查询可沿类继承关系进行。 |
| `aac-api` | 定义 `Environment`、`McVersion`、`Namespace` 和 `Platform` 等共享契约。`GameApi` 接口在 core。 |

事件从 agent 流入 game，再流入 core；模块执行时经 `GameApi` 反向读取或操作游戏。mapping 同时为 hook 计划和桥接提供符号。launcher 不参与目标 JVM 内的 tick 或渲染。

## 模块、桥接与渲染

### 内置模块与 core 目录

`Modules.createAll()` 当前创建并注册 **99 个**内置模块，`ids()` 列出相同数量的稳定 ID。按分类清单统计如下：

| 分类 | 数量 |
| --- | ---: |
| Combat | 18 |
| Movement | 16 |
| Render | 25 |
| Inventory | 14 |
| World | 8 |
| HUD | 18 |
| **合计** | **99** |

英文与简体中文语言资源各有 **438 个顶层键**，键数与当前资源一致。

核心源码以 `modules/aac-core/src/main/java/dev/aac/core/` 为根。`modules/` 顶层放各功能模块及注册表 `Modules`，其 `hud/`、`render/`、`inventory/` 子目录分别放 HUD 状态模型、渲染/投影模型和背包算法模型；`ui/` 放 ClickGUI 与 HUD 布局状态，`human/` 放点击时序、旋转路径等独立行为数学，`util/` 放通用格式与颜色工具。根下另有 `game/`、`state/`、`i18n/`、`command/` 等契约和状态支撑包。这里的子目录是模型/算法分层，不代表每个文件都是可注册模块。

模型层除 HUD、渲染、背包和 UI 模型外，还包含以下纯逻辑类别：`ReachDistanceModel` 计算点距、眼位到目标距离和有效攻击距离；`CooldownTrackerModel` 按客户端 tick 跟踪每个键名的冷却；`TimerCalculationModel` 按速度调整持续时间并保留余数；`AngleMathModel` 处理角度归一化、最短差值、插值、pitch 限幅和方向换算；`FovModel` 解析基础视场角、疾跑/速度修正并换算水平视场角；`BlockReachModel` 处理方块交互距离、眼位和相邻面坐标；`RayTraceModel` 沿方块网格执行射线检测；`EntityFilterModel` 按最大距离和玩家类型筛选实体，并可按距离排序。它们由模块或渲染器调用，属于模型/算法层，不等同于 `Modules.createAll()` 注册的模块。

### VanillaBridge

`VanillaBridge` 同时实现 `CoreBridge.Adapter`、`GameApi` 和 `HudSource`，通过 `NameResolver` 绑定 MCP 字段/方法，再由缓存的反射成员服务 OBF、SRG、NAMED 客户端。安装时绑定 `Minecraft` 的 `thePlayer`、`theWorld`、`currentScreen`、`gameSettings`、`fpsCounter`、`leftClickCounter`、`rightClickDelayTimer`、`objectMouseOver`，以及 `clickMouse()`、`rightClickMouse()`；同时解析准星命中实体。玩家对象首次出现或类型变化时绑定位置/旋转/速度、`hurtTime`、health（先 `getHealth()`、再 `health` 字段）、疾跑与地面状态。按键对象延迟绑定；按键状态读 `KeyBinding.pressed`。HUD 数据来自玩家盔甲栏、活动药水、准星目标和 `world.playerEntities`。

每个 tick 的桥接执行顺序为：先保存/应用/恢复 Fullbright 的 gamma，再执行 `RootState.tick()`（事件边沿检测和启用模块 `onTick`），随后处理 TriggerBot、受伤沿触发的 Velocity、世界时间/天气/timer 修改、BridgeAssist、AntiAFK、NoJumpDelay、JumpReset、Backtrack、消耗品、ChatSpammer。这里列的是 bridge 在 core tick 之外直接驱动的附加处理；条件均受相应模块状态和游戏数据约束。桥接 `leftClick()` 还依次执行 HitSelect、NoHitDelay、Reach 门控，清空左击计时器后调用游戏点击方法并分发攻击事件；`rightClick()` 清空右击延迟计时器后调用游戏方法。

### CbBridge 字段来源与数据流

`CbBridge` 针对 CheatBreaker 1.8.9 构建 `2026.11.0` 使用硬编码混淆名；构建变化时要重新核对。下表把字节码/patch 文档确认的字段与源码当前绑定方式并列记录。来源分别为 [CB_KEYBINDING.md](CB_KEYBINDING.md)、[CB_FIELDS_WORLD.md](CB_FIELDS_WORLD.md) 和 [CB_FIELDS_MORE.md](CB_FIELDS_MORE.md)。

| 语义 | CB 实际字段/方法名 | 当前源码行为与核对状态 |
| --- | --- | --- |
| player | Minecraft.`IlllllIIlIIIlllIIIllIIIII` | `bind()` 反射绑定；源码已用来判断 `inWorld()` 和读取玩家状态。 |
| world | Minecraft.`IllIIIIIIllllIlIIIIIllIIl` | `bind()` 反射绑定；[CB_FIELDS_WORLD.md](CB_FIELDS_WORLD.md) 通过赋值及后续调用确认其为世界字段。 |
| screen | Minecraft.`IllIIlIIllIIlIlIIllIlIIll` | `bind()` 反射绑定为当前界面字段；该字段在 [CB_FIELDS_WORLD.md](CB_FIELDS_WORLD.md) 的赋值证据中对应 `GuiScreen`。 |
| GameSettings | Minecraft.`IlIIIllIIIlllIllIlIIIIlIl` | `bind()` 反射绑定；[CB_KEYBINDING.md](CB_KEYBINDING.md) 确认此字段及其声明类型。 |
| keys | GS.attack `IlIIIlIlIIlllIllIlIIIIllI`；use `IlIIIllIIIllIlllIlIIIIIlI`；forward `IlIllIIIllIIlIIllIllIIIIl`；jump `IlIIlllIIIllIlIIIllIIIlII`；KB.pressed `IllllIIlIIIlllllIIIlIlIlI` | `bindKeys()` 按字段名绑定四个按键对象，`pressed()` 读布尔状态。与 [CB_KEYBINDING.md](CB_KEYBINDING.md) 字段表一致；当前仍保留按键码扫描作为移动键回退路径。 |
| health | 玩家基类 `IllIIllIlIllllllllIlIlIlI`：getter `IlIlIlIllIlIlllIllIIIlIlI()`；DataWatcher 字段 `IllIlllIIIIIlIIlIIIIlIlIl`，槽位 6 | `bind()` 绑定 getter 与 watcher 字段；`playerHealth()` 调 getter，失败时返回 `20f`。对应字节码证据见 [CB_FIELDS_MORE.md](CB_FIELDS_MORE.md)。 |
| hurt | 同一玩家基类字段 `IllllIIIlIIIlIllIIIIIllIl` | `bind()` 绑定，`playerHurtTime()` 读取，失败时返回 `0`；[CB_FIELDS_MORE.md](CB_FIELDS_MORE.md) 以递减路径确认其为 hurtTime。 |
| fps | Minecraft.`IlIllIIlllllIlIlIlIllIlll` | `bind()` 绑定，`fps()` 读取；[CB_FIELDS_MORE.md](CB_FIELDS_MORE.md) 以逐帧累加、约每秒发布并清零的字节码确认。 |
| inventory | 玩家字段 `IlIIllIlllIlIlIIIIIIllIIl` | `fillArmor()` 读取玩家的 `InventoryPlayer` 对象。 |
| armorInventory | `InventoryPlayer.IlIIIIlIIlIlIlIllllIlIllI` | `fillArmor()` 读取长度为 4 的 `ItemStack[]`，数组顺序为靴子、护腿、胸甲、头盔。 |
| ItemStack | `IlIlIllllIIIllIlIIlIllI()`、`IlIIllIIIIlIlIllIlIIlIlll()`、`IlIlIlIIlIIllIIIlllIIlIII()` | `fillArmor()` 分别读取显示名、最大耐久和损耗值，并按 `max - damage` 填入剩余耐久。 |
| activePotionsMap | 玩家基类字段 `IlIIIllIIIIIIIIllIIllIllI` | `fillPotions()` 遍历 `Map` 的 values，将每个 `PotionEffect` 填入药水模型。 |
| PotionEffect | `IlIIllIIIIlIlIllIlIIlIlll()`、`IlIIllllIIIIIlIIIIllIIIll()`、`IlIlIllllIIIllIlIlIIlIllI()` | `fillPotions()` 读取药水 ID、持续 tick 和 amplifier；药水名由本地 1.8.9 药水表解析。 |

CB 的 `fillArmor()` 和 `fillPotions()` 每次先清空模型，再通过上述 `InventoryPlayer`、`ItemStack`、`activePotionsMap` 和 `PotionEffect` 成员读取当前数据；空玩家、空背包、空槽位或空 Map 会安全跳过。`hasTarget()` 当前固定返回 `false`，所以 CB 目标信息没有目标数据。`espTargets()` 优先读取世界字段 `IlIIIIIlIIlIllIIIIllIIIll`，失败时扫描带实体位置字段的非空 `List`；CB 眼位和 FOV 使用固定眼高 `1.62` 与视场角 `70°`，`chat()` 为空。Vanilla 路径则将 bridge 自身作为 `HudSource` 传给 renderer。

#### CB 探测策略

只有系统属性 `-Daac.cbprobe=true` 开启时，`CbBridge` 才调用 `probeFields`。`install()` 在 `bind()` 后和 `RootState.start()` 后分别调用 `probeFields("install")` 与 `probeFields("post")`，这些调用会打印 Minecraft 声明字段；玩家对象存在时也会打印玩家字段和可探测的子对象信息。玩家字段的详细输出要求属性已开启且 `player()` 非空；安装阶段没有玩家时会记录 `cbprobe no player yet`，随后 `tick()` 在首个检测到玩家的 tick 中仅补做一次 `probeFields("tick")`。

### OverlayRenderer

`OverlayRenderer` 由 bridge 的渲染回调驱动，使用游戏字体（CB 使用其自带字体）和 GL11 正交投影绘制。`render()`/`drawFrame()` 处理绘制入口与帧状态；`drawHudInternal()` 组织常规 HUD，`drawClickGui()` 绘制 ClickGUI，`drawHudEditor()` 复用 HUD 绘制并显示可拖动边框。HUD 编辑器支持拖动和右键重置布局，布局保存在 `${user.home}/.aac/hud.json`（若设置 `aac.home`，则使用该目录下的 `hud.json`）。

#### HUD 控件与门控

玩家进入世界后，`render()` 先调用 `updateHudModels()` 从 `HudSource` 更新护甲、药水和目标信息，再判断是否调用 `drawFrame()`。`drawHudInternal()` 通过 `visibleWidgets()` 调用 `HudVisibilityModel.visible()`，按下表检查 13 个注册控件。正常模式要求对应模块已启用。编辑器允许预览和拖动已知控件，实际内容仍取决于游戏状态和数据源。两种模式都隐藏未知 ID。

| 控件 ID | 门控模块 ID |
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

绘制时钟时，`drawExtraHudWidgets()` 调用 `clockText()` 获取时间文本。`clockText()` 使用 `HudClockModel`，按 `ClockModule` 的 `mode` 设置和系统默认时区格式化时间。

#### ESP 渲染流程

`drawHudInternal()` 在目标信息之后、雷达之前调用 `drawEsp()`。ESP 独立于 13 个 HUD 控件，编辑器也不会绕过 ESP 模块开关。`tracers`、`player_esp` 和 `nametags` 都关闭时，`drawEsp()` 直接返回。

1. `drawEsp()` 从 `HudSource.espTargets()` 取得 `EspTarget` 快照列表。列表非空时，`CameraMath` 根据眼位、相机朝向、视场角和画面宽高比构造视图矩阵和透视投影矩阵。
2. 对每个目标，`espVisible()` 调用 `RenderCullingModel.inRange()` 和 `inFront()`，剔除距眼位超过 64 格、位于相机后方或未达到近裁剪面（0.05 格）的目标。
3. `espGeometry()` 决定是否画框和连线，`nametagColor()` 独立决定标签颜色和透明度。只要有内容要画，`EspModel.projectBox()` 就用上述矩阵将实体包围盒投影到屏幕。每个目标只投影一次，框、连线和标签共用结果，投影框无效时全部跳过。

- `tracers` 按距离和 `players_only` 筛选目标，画框并从屏幕底部中央连线到框中心。`shouldDraw()` 的视线参数固定为 `true`，因此 `through_walls` 不影响这条路径。
- `player_esp` 在 `tracers` 未选中该目标时按自身的距离和 `players_only` 设置筛选。默认只为玩家画框。`drawBox()` 在 `BOX` 和 `BOTH` 模式下返回 `true`，此时才画框。该路径未绘制轮廓，也未读取 `player_esp` 的 `tracers` 和 `scale` 设置。
- `nametags` 可独立显示标签。目标名称非空且距离大于 0 时，标签在投影框上方居中显示名称，生命值大于 0 时追加血量。`drawEsp()` 直接拼接文字，未调用 `NametagsModule.lines()`。

`NametagScaleModel.scale()` 默认在 4 至 32 格间将缩放比例从 1.5 线性降至 0.5。当前渲染器只调用该模型的 `alpha()`，标签字号不随距离变化。`nametagColor()` 将 32 至 64 格间的线性淡出系数与模块颜色的 alpha 相乘，结果低于 4 时跳过标签。

#### Radar 控件

`drawRadar()` 读取 `RadarModule` 的设置。`radarSize()` 将注册表中的默认宽度 64 像素乘以 `scale`，四舍五入得到控件边长。`mode` 决定背景和边框为圆形（`CIRCLE`）或方形（`SQUARE`）。

雷达单独调用 `HudSource.espTargets()`，无需 ESP 的屏幕投影。模块启用时，`RadarModule.blip()` 按 `players` 和 `mobs` 筛选玩家与非玩家目标。`RadarModel.blip()` 按水平距离和 `range` 过滤目标，并根据相机偏航角计算相对方位。`RadarModel.blipPosition()` 将方位和归一化距离换算为雷达上的点位，正前方朝上。模块关闭时，编辑器仍按这些设置预览雷达，模块开关保持不变。

### 目标选择与按键冲突模型

`AimAssistModule` 在接入 `CandidateProvider` 时将候选 ID 和距离交给 `TargetSwitchModel`。模型默认保留期为 8 tick、切换距离优势为 1 格；当前目标仍在候选中且距离不比最近候选远出超过该优势时，在保留期内继续选当前目标。无效候选会跳过；候选列表为空或没有有效项时返回当前 ID。`AimAssistModule` 通过 `switch_margin`、`sticky_ticks` 设置更新模型参数，目标提供器替换、禁用、启用清理和离开世界时重置相关状态。

`BindManager` 汇总模块键位并调用 `KeybindConflictModel`。键码小于等于 0 不参与冲突；同一正键码分配给至少两个不同模块时形成冲突。冲突结果按键码排序，冲突中的模块 ID 按字典序排列；`wouldConflict` 可在不改键位时检查候选分配。按键按下分发按模块注册顺序切换所有匹配模块，重复 key-down 在收到 key-up 前只处理一次。

相关独立模型包括：`HudVisibilityModel`（13 个 HUD 控件到模块 ID 的映射与可见性）、`TargetSwitchModel`（AimAssist 目标滞回）、`KeybindConflictModel`（键位冲突分组与查询）、`NametagScaleModel`（距离缩放和透明度；当前 ESP 只调用 `alpha()`）、`RenderCullingModel`（距离与相机前方剔除）、`EspModel`/`CameraMath`（实体框投影与相机矩阵），以及 HUD 数据/布局模型 `ArmorStatusModel`、`PotionStatusModel`、`TargetInfoModel`、`HudClockModel`、`HudEditorState`、`HudWidgetRegistry` 和 `HudWidgetLayout`。

`renderBlock`/`renderEntity` 的 agent → `GameRuntime` → `CoreBridge` → bridge 分发链已接入；`VanillaBridge` 只统计方块调用并缓存实体，当前没有在这些回调中执行世界效果绘制。聊天命令链路为 OBF/SRG 下的 `EntityPlayerSP.sendChatMessage(String)` → `chatSend` → `aac.chat` 的 `Function<String, Boolean>` → `RootState.handleChatMessage` → `CommandRegistry.dispatch(trimmed, '.')` → `GameApi.sendChat(feedback)`。`handleChatMessage` 只对去除首尾空白后以 `.` 开头且长度至少为 2 的消息进行分发；普通聊天、空消息和单独的 `.` 放行，正常处理完成时拦截原消息，异常时返回 `false` 并继续原方法。

## 热注入时序

1. **Launcher → `agentmain`。** launcher 调用 `VirtualMachine.attach(pid)` 和 `loadAgent`；目标 JVM 进入 `AacAgent.agentmain`，由 `install` 执行安装。
2. **Bootstrap → 探测 → 计划。** `appendToBootstrap` 把自包含 agent JAR 加入 bootstrap 搜索路径。`HookPlan.detectEnvironment` 根据已加载类给出环境诊断；`AacAgent.buildSpecs` 当前并列装配已知 1.8.9 候选，不按早期诊断筛选。
3. **注册 → 重转换。** `addTransformer(transformer, true)` 启用重转换，`retransformLoaded` 只将已加载且可修改的计划目标交给 `retransformClasses`；未加载目标在加载时经过同一 transformer。随后 `GameBootstrap.attachToAgent` 发布 runtime，`agentmain` 再尝试补充自定义加载器的搜索路径。
4. **补丁方法 → 内联 JDK-only 分发。** 热注入仍以目标方法入口直接内联 `((BiConsumer) System.getProperties().get("aac.runtime")).accept("<hook>", this)` 为准：`INVOKESTATIC System.getProperties`、`LDC "aac.runtime"`、`INVOKEVIRTUAL Properties.get`、`CHECKCAST java/util/function/BiConsumer`、`LDC "<hook>"`、`ALOAD 0`、`INVOKEINTERFACE accept`。补丁只匹配对应的类、方法名和描述符，不向目标类引入任何 AAC 类型引用，也不新增方法/字段/分支/异常表，因此既能用于 ClassFileTransformer，也能用于热 attach 的 `retransformClasses`（HotSpot 拒绝在重定义时增加方法）。
5. **内联分发 → `GameRuntime`。** `GameRuntime` 实现 `BiConsumer<String,Object>`，`"aac.runtime"` 槽位在 `retransformLoaded` 之前由 `GameBootstrap.attachToAgent()` 写入，因此补丁代码执行时该属性必然存在；`Hooks.attach` 也会把非 `BiConsumer` 对象包装成 `BiConsumer`。`Hooks` 自身的 `dispatch` 与日志缓存仍用于测试与同加载器调用。
6. **`GameRuntime` → `CoreBridge` → `VanillaBridge` → `RootState.tick` → `ModuleManager.tick`。** 首个 tick 安装桥接器并向 core 提供 `GameApi`。随后每次 tick 经桥接进入模块管理器；只有在游戏内且已进入世界时，管理器才调用已启用的模块。

冷启动从 `premain` 进入同一安装流程；目标类通常尚未加载，因而主要走首次加载时改写。ASM 使用 `COMPUTE_MAXS`，保留原有栈映射帧，不改变控制流。

## 类加载器：陷阱与对策

- **同名类可能是不同类型。** 类的身份还取决于定义它的加载器。补丁后的游戏类不再引用任何 AAC 类型，只通过 JDK 的 `BiConsumer` 接口与 `"aac.runtime"` 槽位通信，因此不受宿主加载器委派策略影响；跨加载器入口传 `Object`，`CoreBridge` 用自身所在的加载器（bootstrap/system，agent JAR 所在处）加载 `VanillaBridge`，避免宿主加载器隐藏或缓存旧版 AAC 类。
- **改 `java.class.path` 不会重建已有加载器。** 冷启动时 `premain` 对非 Lunar 宿主默认把 agent JAR 追加到该属性，可用 `-Daac.extendClassPath=false` 关闭。Lunar 宿主（检测到 `lunar.dataDir` 系统属性或 Genesis 类资源）跳过该步骤。
- **Lunar 的 GenesisClassLoader 会烘焙缓存它加载到的类。** 之前把 agent JAR 放进 `java.class.path`（或热注入时 `addURL` 到 Genesis 加载器）后，Genesis 会把 `dev.aac.*`（包括旧版 `Hooks` / `RootState`）连同游戏类一起写进 `cache/<hash>/bake.zip` 并跨次复用，导致 `NoSuchMethodError` 或运行旧代码。现在 Lunar 宿主（`lunar.dataDir` 系统属性或 Genesis 类资源）不再扩展 `java.class.path`、也不对 Genesis 加载器 `addURL`；被改写类不引用任何 AAC 类，`CoreBridge` 通过自身（bootstrap/system）加载器加载桥接。Lunar 1.8.9 的 `premain` 与热 attach 均已实测：`env=LUNAR`、桥接与 HUD 绘制就绪、`ticks` 与 `overlays` 增长，`retransformed 3 class(es)`。
- **CheatBreaker 的启动链是 `Start → Main`。** `Start` 是引导入口；不能用它或启动命令里的 `Main` 代替实际持有 tick 的游戏类。CB 2026.11.0 构建中真正的 `Minecraft` 类是 `IlIIIlIlIllIllIllIIllIlIl`（系统类加载器），`runTick` 为 `IlIIlIllIlIIIlIlIlllllIlI()V`，`runGameLoop` 为 `IlIIlIIIllIIIlIllIIllIIlI()V`；完整核对过程与字段表见 [CB_FINDINGS.md][cb-findings]。CB 的探测、tick/render hook、`premain` 与热 attach 均已实测。`CoreBridge` 将 `clientRender` 转发给 `CbBridge.renderOverlay`；`CbBridge` 实现 `CoreBridge.Adapter`、`GameApi` 和 `HudSource`，并创建 CB 模式的 `OverlayRenderer`，将自身作为数据源传入。该模式反射取得 CheatBreaker 自带的 `IlllllIllIIlIllIIlIIllIll` FontRenderer 的 `drawString(String,float,float,int)` 与 `getStringWidth(String)`，通过 `GL11.glOrtho` 临时建立 GUI 正交投影绘制 HUD/ClickGUI。CB 的盔甲和药水数据已由 `InventoryPlayer`、`ItemStack`、`activePotionsMap` 与 `PotionEffect` 读取；准星目标仍无目标数据，实体快照的列表选择详见上文。

## 命名空间与映射

AAC 使用 MCP 类名、成员名和描述符作为查找键，面向 SRG、OBF 和 CB 三套运行时命名。当前 `MappingTable` 的查询方向是 **MCP → 运行时**。

| 运行时命名 | 表与注意点 |
| --- | --- |
| SRG（Forge 1.8.9） | `mapping/1.8.9/mcp_to_srg.tsv` 提供 `func_*` / `field_*` 成员。其 `C` 行仍记录打包时的混淆类名；`HookPlan` 对 Forge 明确使用运行时的 `net/minecraft/client/Minecraft`。 |
| OBF（Vanilla / OptiFine） | `mapping/1.8.9/mcp_to_obf.tsv` 提供打包时的类、方法与字段名，例如 1.8.9 的 `ave#s()V`。 |
| CB（CheatBreaker） | `mapping/1.8.9/cb_names.tsv` 当前只提供类映射，由 `Mappings.forCheatBreaker` 显式加载；`cb_classes.tsv` 和 `cb_tick_candidates.tsv` 是离线诊断表，运行时不会自动将其作为成员映射使用。 |
| Lunar 的具名 tick | `HookPlan.lunar1889` 另列 `net/minecraft/client/Minecraft#runTick()V`。命中 tick 不代表桥接能解析所有 Lunar 成员。 |

TSV 使用 UTF-8 和 Tab 分隔，`#` 开头为注释。类名使用斜杠分隔的 JVM internal name。`M` 行的描述符使用 MCP 一侧的类型；如果目标运行时的签名不同，构造 `HookSpec` 时要另行换算。

| 行型 | 列（从左到右） |
| --- | --- |
| `C` | `C → MCP 类 → 运行时类` |
| `T` | `T → MCP 类 → MCP 父类（可空）→ MCP 接口列表（逗号分隔，可空）` |
| `M` | `M → MCP owner → MCP 方法名 → MCP 方法描述符 → 运行时方法名` |
| `F` | `F → MCP owner → MCP 字段名 → 字段描述符或 * → 运行时字段名`；当前解析器按 owner 和字段名查找。 |

[`tools/build_mappings.py`][mapping-tool] 从 `methods.csv`、`fields.csv`、`joined.srg` 生成 SRG/OBF 表；传入 `--jar` 时从本地客户端 JAR 补 `T` 行。CB 用 [`tools/cb_map.py`][cb-map] 和 [`tools/cb_build_table.py`][cb-table] 生成类名表和结构诊断表。[`modules/aac-mapping/build.gradle.kts`][mapping-build] 将映射资源打包到 `aac/mapping/<ver>/`。

## 接入新版本（9 步）

1. **确定版本边界。** 在 [`McVersion.java`][mc-version] 核对版本 ID 的解析和排序；现有规则不适用时再修改。用实际启动命令确认目标 JVM 与 loader。
2. **生成表。** 用 [`tools/build_mappings.py`][mapping-tool] 的 `--mcp`、`--srg`、可选的 `--jar` 和 `--out "mapping/<ver>"` 生成 TSV。若上游映射不再使用 CSV/SRG，在此工具中补充格式转换。
3. **登记并校验资源。** 在 [`Mappings.java`][mappings] 更新 `bundledVersions()`；在 [`MappingsTest.java`][mapping-test] 覆盖目标符号、重载描述符和继承查找。
4. **定义 hook 目标。** 在 [`HookPlan.java`][hook-plan] 增加该版本的 owner、方法名、运行时描述符和插入点；先确定一个可靠的客户端 tick。
5. **装配版本计划。** 在 [`AacAgent.java`][agent] 的 `buildSpecs` 接入新计划。若多个版本使用相同类名，明确版本与命名空间的选择条件，避免误用 1.8.9 候选。
6. **实现游戏接口。** 在 `modules/aac-game/src/main/java/dev/aac/game/` 新增版本桥接类，或扩展 [`VanillaBridge.java`][vanilla-bridge]，实现 [`GameApi.java`][game-api] 和 `CoreBridge.Adapter`；用游戏加载器解析成员和参数类。
7. **选择并初始化桥接器。** 在 [`CoreBridge.java`][core-bridge] 扩展当前固定的适配器查找；所选 bridge 先设置 `RootState` 的版本、环境与 `GameApi`，再调用 `start()`。
8. **补自动测试。** 在 [`AgentCoreTest.java`][agent-test] 增加字节码匹配与不匹配用例，在 [`HookPipelineTest.java`][pipeline-test] 验证转发；必要时在同目录添加桥接测试。
9. **跑真实客户端验收。** 在 `tools/run_<client>_<ver>.py` 记录启动入口（参考 [`tools/run_forge_1889.py`][forge-tool]）。验证补丁、连续 tick、进出本地世界和退出后，再更新 [`README.md`][readme] 的实测矩阵。

## 接入新客户端（7 步）

1. **记录真实入口与进程特征。** 在 [`Environment.java`][environment] 补环境标识；若 attach 候选识别需要调整，在 [`ProcessClassifier.java`][classifier] 补规则和单测。区分启动器 JVM 与游戏 JVM。
2. **识别命名空间并准备表。** 在 [`Namespace.java`][namespace]、[`Mappings.java`][mappings] 接入必要的新命名，更新 `mapping/<ver>/`。用 [`tools/build_mappings.py`][mapping-tool] 生成基础表；CB 等分支需维护专用生成器与构建对应关系。
3. **更新探测与 hook 计划。** 在 [`HookPlan.java`][hook-plan] 增加可验证的环境特征、实际 owner 和方法描述符。冷启动时不要依赖目标游戏类已加载。
4. **接入 agent 并检查加载器可见性。** 在 [`AacAgent.java`][agent] 的 `buildSpecs` 登记计划，按需调整冷启动 classpath 扩展或热注入 `exposeToGameLoaders`。分别确认补丁类能解析 `Hooks`，已加载类允许重转换。
5. **适配游戏对象。** 在 `modules/aac-game/src/main/java/dev/aac/game/` 新增该客户端的 [`GameApi.java`][game-api] 实现，或改 [`VanillaBridge.java`][vanilla-bridge]；在 [`CoreBridge.java`][core-bridge] 选择适配器。用客户端实际类验证成员绑定。
6. **覆盖兼容性回归。** 在 [`AgentCoreTest.java`][agent-test] 测 hook 匹配和重复补丁判断，在 [`HookPipelineTest.java`][pipeline-test] 测 runtime 转发和桥接；同时确认已有客户端不会误命中新规则。
7. **按启动方式验收。** 在 `tools/run_<client>_<ver>.py` 或本页记录启动命令和日志判定条件，分别记录 `premain`、热 attach 的测试结果，再更新 [`README.md`][readme]。

## 新增模块

下面的示例在模块启用并进入世界后发出一次提示。将它放入 `modules/aac-core/src/main/java/dev/aac/core/modules/WorldNoticeModule.java`：

```java
package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.i18n.I18n;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

public final class WorldNoticeModule extends AacModule {
    private final Setting announce = add(Setting.bool("announce", true));
    private boolean announced;

    @Override public String id() { return "world_notice"; }
    @Override public Category category() { return Category.HUD; }

    @Override
    protected void onEnable() { announced = false; }

    @Override
    public void onTick(GameApi game) {
        if (!announce.asBool() || announced) return;
        announced = true;
        game.notify(I18n.get().tr("module.world_notice.message"));
    }
}
```

在 [`Modules.java`][modules] 的 `createAll()` 中加入工厂条目，并在 `ids()` 中登记同一个稳定 ID；`Modules.register(manager)` 会批量注册。在 [语言资源目录][lang] 的两个 JSON 中补模块名、描述、设置和消息。用 [`FakeGame.java`][fake] 或测试替身验证开关行为。该示例每次启用后最多提示一次，不依赖尚未接通的世界加入事件。默认桥接启动目前不会调用内置注册表；接通时应先注册模块，再加载档案。

## 测试策略

- **单测：** `./gradlew test` 运行各模块的 JUnit 测试，覆盖映射查询、i18n、模块状态与档案、humanization 数学、launcher 参数和进程识别，以及 agent/game 的 hook 组件。单测不启动真实 Minecraft。
- **`FakeGame`：** 在 core 测试中作为 `GameApi` 替身，直接驱动模块 tick，检查行为与设置边界，不依赖游戏进程、实际按键或窗口。
- **真实集成：** 用 [`tools/run_forge_1889.py`][forge-tool] 启动本地 Forge + OptiFine 1.8.9 实例，按 [README 的示例][readme] 分别做冷启动和进主界面后的热 attach。查看 `<user.home>/.aac/logs/agent.log`（若配置 `-Daac.home=…`，则看 `<aac.home>/logs/agent.log`）。同一次运行应记录对应的 `agent start (premain)` 或 `agent start (hot-inject)`，随后有 `patched net/minecraft/client/Minecraft`；热 attach 还应有 `retransformed … class(es)`。同时在游戏 stdout 中确认 `[AAC] started=true ticks=…` 持续增长，并检查进出本地世界与退出。launcher 的成功提示或 `patched` 记录只能证明加载或改写，不能单独证明 hook 持续运行。记录客户端构建号与启动方式，保留对应的日志片段。

## 已知限制

- 1.8.9 之外没有真实集成实测；API 枚举里有某个客户端名称，并不表示已接入。
- CheatBreaker 的混淆类名随构建变化。更新时先核对本地补丁（见 [CB_FINDINGS.md][cb-findings]），再更新 `HookPlan` 中的 CB 常量与 `mapping/1.8.9/cb_names.tsv`。CB 使用独立的 `CbBridge`，并非由 `VanillaBridge` 处理；当前 `fillArmor()` 和 `fillPotions()` 已读取护甲、药水数据，`hasTarget()` 仍返回无目标，`chat()` 仍为空。
- Lunar 更新可能重新随机化类名（包括自定义 loader），也可能改变运行时成员。每次更新都应重测 `premain` 和桥接绑定。
- `VanillaBridge` 已通过 `NameResolver` 覆盖 1.8.9 的 OBF（Vanilla/OptiFine）、SRG（Forge）与 NAMED（Lunar）命名，能解析玩家、世界、GameSettings 按键与点击方法；Vanilla、Forge + OptiFine、Lunar 和 CB 均有 HUD/ClickGUI 渲染路径。攻击/受伤仍缺少字节码级 hook（目前靠每 tick 的状态边沿推断），`renderBlock`/`renderEntity` 当前只做数据采集，未执行世界效果绘制。hook 已命中、模块拥有单测，都不代表所有模块在完整游戏场景中均可用。

[readme]: ../README.md
[agent]: ../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java
[hook-plan]: ../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java
[agent-test]: ../modules/aac-agent/src/test/java/dev/aac/agent/AgentCoreTest.java
[mc-version]: ../modules/aac-api/src/main/java/dev/aac/api/McVersion.java
[environment]: ../modules/aac-api/src/main/java/dev/aac/api/Environment.java
[namespace]: ../modules/aac-api/src/main/java/dev/aac/api/Namespace.java
[core-bridge]: ../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java
[vanilla-bridge]: ../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java
[pipeline-test]: ../modules/aac-game/src/test/java/dev/aac/game/HookPipelineTest.java
[game-api]: ../modules/aac-core/src/main/java/dev/aac/core/game/GameApi.java
[modules]: ../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java
[lang]: ../modules/aac-core/src/main/resources/assets/aac/lang/
[fake]: ../modules/aac-core/src/test/java/dev/aac/core/modules/FakeGame.java
[classifier]: ../modules/aac-launcher/src/main/java/dev/aac/launcher/ProcessClassifier.java
[mappings]: ../modules/aac-mapping/src/main/java/dev/aac/mapping/Mappings.java
[mapping-build]: ../modules/aac-mapping/build.gradle.kts
[mapping-test]: ../modules/aac-mapping/src/test/java/dev/aac/mapping/MappingsTest.java
[mapping-tool]: ../tools/build_mappings.py
[cb-map]: ../tools/cb_map.py
[cb-table]: ../tools/cb_build_table.py
[forge-tool]: ../tools/run_forge_1889.py
[cb-findings]: CB_FINDINGS.md
