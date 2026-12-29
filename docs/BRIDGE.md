# Minecraft 1.8.9 游戏桥接

## 1. 从 hook 到游戏接口

`GameRuntime` 以 `aac.runtime` 为键注册到 `System.getProperties()`，跨类加载器接收 `BiConsumer.accept(name, receiver)` 调用。`onHook` 按事件名分发。

- 首次 `clientTick` 用传入的 `Minecraft` 实例调用 `CoreBridge.install`。从这一次开始，每个 `clientTick` 都调用 `CoreBridge.tick`。
- `guiRender` 和 `clientRender` 分别累加 `overlays` 和 `renders`，都转交 `CoreBridge.overlay`。`guiInput` 只累加 `guiInputs`。这些计数反映回调次数，实际绘制条件见第 4 节。

在没有预先调用 `setAdapter` 的情况下，`CoreBridge` 按 `minecraft.getClass().getName()` 选择适配器，用自身的类加载器加载并缓存 `install`、`tick`、`renderOverlay` 三个方法。

| 运行时 Minecraft 类名 | 适配器 | 命名模式与环境 |
| --- | --- | --- |
| `IlIIIlIlIllIllIllIIllIlIl` | `CbBridge` | `Mode.CB`，`Environment.CHEATBREAKER` |
| 其余类名 | `VanillaBridge` | 通常为 `OBF`、`SRG` 或 `NAMED`，由 `NameResolver.forClass` 细分 |

两种适配器都实现 `CoreBridge.Adapter` 和 [GameApi](../modules/aac-core/src/main/java/dev/aac/core/game/GameApi.java)。安装时向 `RootState` 注册环境和游戏接口并调用 `start()`。核心模块通过 `GameApi` 读写玩家状态、查询按键和请求点击。渲染器另从可选的 `HudSource` 取数。

### NameResolver 的四种 Mode

输入使用 MCP 内部类名（如 `net/minecraft/client/Minecraft`）。字段按所属类和字段名查找，方法还要提供 MCP 类型的 JVM 描述符。`MappingTable` 先查所属类，再沿父类和接口查找。

| `Mode` | `detectMode` 判定 | `className` | `fieldName` / `methodName` |
| --- | --- | --- | --- |
| `NAMED` | `net.minecraft.client.Minecraft` 本类或父类声明了 `thePlayer`，或传入的类为 `null` | 原样返回 | 原样返回 MCP 名 |
| `SRG` | 同一完整类名，沿继承链找不到 `thePlayer` | 保留 MCP 类名 | 查 `mcp_to_srg.tsv`，得到 `field_*` / `func_*` |
| `OBF` | 匹配 `mcp_to_obf.tsv` 中的 `ave`，或所有已知类名均未匹配 | 查 OBF 表，缺项保留输入类名 | 查 `mcp_to_obf.tsv` |
| `CB` | 匹配 `cb_names.tsv` 中的 Minecraft 类名 | 只查 CB 类表，缺项返回 `null` | 均返回 `null`，`hasMembers()` 为 `false` |

映射文件位于 [mapping/1.8.9](../mapping/1.8.9/)。`OBF` 和 `SRG` 的成员缺项均返回 `null`。`CoreBridge` 的 CB 路由直接比较类名，更新 `cb_names.tsv` 时还要同步检查路由常量。

## 2. VanillaBridge

### Minecraft 成员

`bindMinecraft()` 在安装时绑定下表成员，并解析 `MovingObjectPosition.entityHit`。反射查找从运行时类逐级上溯。`inGame()` 检查客户端实例和类，`inWorld()` 要求玩家和世界同时存在。

| MCP 成员 | OBF | SRG | 用途 |
| --- | --- | --- | --- |
| `thePlayer` | `h` | `field_71439_g` | 本地玩家 |
| `theWorld` | `f` | `field_71441_e` | 世界与玩家列表 |
| `currentScreen` | `m` | `field_71462_r` | 当前界面，渲染器也单独绑定 |
| `gameSettings` | `t` | `field_71474_y` | 按键、亮度、视场角 |
| `objectMouseOver` | `s` | `field_71476_x` | 准星命中结果 |
| `clickMouse()` | `aw` | `func_147116_af` | 左键动作 |
| `rightClickMouse()` | `ax` | `func_147121_ag` | 右键动作 |
| `fpsCounter` | `I` | `field_71420_M` | `fps()` 直接读计数，失败返回 `0` |
| `leftClickCounter` | `ag` | `field_71429_W` | 桥接左击前清零 |
| `rightClickDelayTimer` | `ap` | `field_71467_ac` | 桥接右击前清零 |

### 玩家、实体与按键

`ensurePlayer()` 首次看到玩家或玩家运行时类变化时重新缓存成员。目标实体的尺寸、眼高和名称在使用时按实际类型查找。

| 所属类 | 成员 | 读写方式 |
| --- | --- | --- |
| `Entity` | `posX`、`posY`、`posZ` | 读取位置，用于坐标、距离与投影 |
| `Entity` | `rotationYaw`、`rotationPitch` | 读写视角，也用作相机朝向 |
| `Entity` | `motionX`、`motionY`、`motionZ` | `velocity` 读取并写回速度 |
| `EntityLivingBase` | `hurtTime`、`getHealth()`、`health` | 读取受伤计时。自身生命值优先调用方法，再尝试字段，均不可用时返回 `0` |
| `Entity` | `isSprinting()`、`setSprinting(boolean)` | 查询和设置疾跑 |
| `Entity` | `width`、`height`、`getEyeHeight()`、`getName()` | 目标包围盒、眼位和显示名 |
| `Entity` | `onGround`、`fallDistance` | 已缓存，当前 `GameApi` 未暴露 |

`ensureKeys()` 等到 `gameSettings` 可用后缓存四个 `KeyBinding` 对象。各查询读取同一个布尔字段 `KeyBinding.pressed`，绑定缺失或读取失败返回 `false`。

| 动作 | 攻击 | 使用物品 | 前进 | 跳跃 |
| --- | --- | --- | --- | --- |
| `GameSettings` 字段 | `keyBindAttack` | `keyBindUseItem` | `keyBindForward` | `keyBindJump` |
| `GameApi` 查询 | `attackKeyDown()` | `useKeyDown()` | `forwardKeyDown()` | `jumpKeyDown()` |

### HudSource 数据流

`VanillaBridge` 将自身作为 `HudSource` 传入 `OverlayRenderer`。进入世界后，`updateHudModels()` 随渲染回调刷新盔甲、药水和准星目标。`drawEsp()` 在 `tracers` 启用时另取实体快照。

| 接口 | 来源与处理 |
| --- | --- |
| `fillArmor()` | 先清空模型，再读 `thePlayer.inventory.armorInventory[0..3]`。下标依次为 `0 boots`、`1 leggings`、`2 chestplate`、`3 helmet`。跳过空槽，按 `getMaxDamage()` 与 `itemDamage` 计算剩余耐久，最低为 `0`。 |
| `fillPotions()` | 先清空模型，遍历 `activePotionsMap.values()`，读取 `potionID`、`amplifier`、`duration`、`isAmbient`。名称取自 `Potion.potionTypes[id].getName()`，失败时用 `Potion <id>`。 |
| `hasTarget()`、`targetName()`、`targetHealth()` | 看 `objectMouseOver.entityHit` 是否非空。有实体时调用 `getName()` 和 `getHealth()`，名称读取失败退回简单类名。无实体时名称为 `null`，生命值未知时返回 `-1`。 |
| `espTargets()` | 遍历 `world.playerEntities`，跳过自身和空项。每个 `EspTarget` 保存位置、宽高、名字、生命值、`player=true` 和到本地玩家的距离。尺寸无效时分别用 `0.6`、`1.8`，生命值读取失败用 `1.0`。 |
| `eyeX/Y/Z()`、`cameraYaw()`、`cameraPitch()`、`fovDegrees()` | 眼位取玩家位置加眼高，眼高缺失用 `1.62`。视角取玩家朝向。`GameSettings.fovSetting` 大于 `1` 时使用该值，否则用 `70°`。 |

`CameraMath` 用眼位、朝向、视场角和宽高比生成视图与投影矩阵。`EspModel.projectBox` 投影有效且通过模块过滤后，渲染器绘制方框、连线和可用的名称标签。

### 每个 tick 的执行顺序与点击门控

1. `applyFullbright()` 首次成功读取 `GameSettings.gammaSetting` 时保存 `originalGamma`。启用 `fullbright` 后每 tick 写入 `gammaToApply(originalGamma)`。禁用期间若当前值不同，写回首次保存的值。
2. `RootState.tick()` 增加计数，检测进出世界、受伤和攻击键上升沿，随后驱动模块的 `onTick`。
3. `applyTriggerBot()` 调用 `triggerbot.onTarget`，传入有无准星实体、眼位到目标中心的距离和当前 tick。无目标时距离为 `0`。模块启用且 `shouldAttack(this)` 通过时自动调用 `leftClick()`。
4. `applyVelocity()` 比较本次和上次的 `hurtTime`。只有计时上升且大于 `0`、`velocity` 已启用且 `shouldModify(this)` 通过时，才缩放并写回三个速度分量。`modify` 的传参和返回顺序均为 `motionX`、`motionZ`、`motionY`。玩家消失时清零上次计时。

**桥接左击**依次检查 `hit_select.shouldAttack`、`no_hit_delay.canAttack`，最后在 `reach` 已启用且准星有实体时检查 `reach.canReach`。任一检查拒绝就返回。`reach` 检查已有目标的距离，不改变准星射线。

`clickMouse()` 已绑定时，`leftClick()` 先将可用的 `leftClickCounter` 清零，再调用 `clickMouse()`。调用正常返回后执行 `dispatchAttack(this)`。攻击键上升沿也可独立触发该事件，两条路径都不能证明实际命中。`rightClick()` 在右键方法已绑定时清零可用的 `rightClickDelayTimer`，再调用 `rightClickMouse()`。

## 3. CbBridge

以下名称对应 CheatBreaker 1.8.9 构建 `2026.11.0`。不同构建可能重新混淆。[CB_FINDINGS.md](CB_FINDINGS.md) 记录了主循环、冷启动和热 attach 的 hook 实测，以及部分候选类。下表按 [CbBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) 的实际查找参数列出，绑定结果仍需在目标构建核实。

| 角色 | 代码查找的类、字段或方法 | 用途 |
| --- | --- | --- |
| `Minecraft` | `IlIIIlIlIllIllIllIIllIlIl` | 路由和 hook 的目标类 |
| `Minecraft.player` | `IlllllIIlIIIlllIIIllIIIII` | 本地玩家 |
| `Minecraft.world` | `IllIIlIIllIIlIlIIllIlIIll` | 与玩家共同判断 `inWorld()` |
| `Minecraft.screen` | `IllIllIllIIllllIIlIIIIIlI` | 桥接缓存 `fScreen` |
| `Minecraft.clickMouse()` | `IlllllIIlIIIlllIIIllIIIII()` | 与 `player` 字段同名，按无参方法查找 |
| `Minecraft.rightClick()` | `IlllIlIIIlIIllIIllIllIllI()` | 右键动作 |
| `Minecraft.settings` | `IlIIIllIIIlllIllIlIIIIlIl` | 取得设置对象，按实例类型查找按键 |
| `KeyBinding` | `IlIlIIlllIlIIllIlIllIIlII` | 按键绑定类 |
| `KeyBinding.pressed` | `IllllIIlIIIlllllIIIlIlIlI` | 读取按下状态 |
| `GameSettings.keyBindAttack` | `IlIIIlIlIIlllIllIlIIIIllI` | 攻击键 |
| `GameSettings.keyBindUseItem` | `IlllIIllIlIllIlIllIIllIIl` | 使用键 |
| `Entity` | `IllIllIIllllIllIIlIllllIl` | 绑定玩家继承的实体成员 |
| `Entity.posX` | `IlIIIlIlIIlllIllIlIIIIllI` | 读取 X |
| `Entity.posY` | `IlllllIIllIIllIIIIIllIIIl` | 读取 Y |
| `Entity.posZ` | `IllllIlIlIIlIIlIlllIIIIIl` | 读取 Z |
| `Entity.yaw` | `IlIlIIIIlIIIIIllllIlIIIII` | 读写水平朝向 |
| `Entity.pitch` | `IlIIIlllIIlllIllllIIllIlI` | 读写俯仰角 |
| `Entity.sprint` | `IlIIlIllIllllIlIIIIlIllIl` | 读取疾跑布尔值 |
| `Entity.setSprinting(boolean)` | `IlIIIllIlIlIlllIlIlIIllII(boolean)` | 优先调用方法，方法缺失时直接写布尔字段 |

**两处拼写差异。** [MODULES.md](MODULES.md) 的字段表将 `Minecraft.settings` 记为 `IlIIIllIlIlllIllIlIIIIlIl`，将 `Entity.posZ` 记为 `IllllIlIlIIlIlIlllIIIIIl`。当前 `bind()` 只查上表中的拼写。若设置对象缺失，四个按键查询都返回 `false`。若 Z 坐标字段缺失，`playerZ()` 返回 `0.0`。

### 按键与能力边界

- 安装时 `bindKeys()` 按固定字段名取攻击和使用键。`bindMovementKeys()` 遍历 `GameSettings` 及父类中的 `KeyBinding` 字段，扫描每个绑定对象的 `int` 字段。`keyCodeOf()` 返回首个匹配 `17/57/30/31/32` 的值，桥接只保留首个 `17`（W，前进）和 `57`（空格，跳跃）。改键或多个整数匹配时可能误判。四个查询都读取 `pressed` 布尔值。
- `playerHealth()`、`playerHurtTime()`、`fps()` 尚未定位真实成员，固定返回 `20f`、`0`、`0`。`chat()` 和委托给它的 `notify()` 无输出。
- `CbBridge` 没有实现 `HudSource`。传给渲染器的 `source` 为 `null`，盔甲和药水模型为空，准星目标信息与 ESP 绘制被跳过。类内的 `espTargets()` 返回空列表，固定眼高偏移 `1.62` 和 `70°` 视场角也未接入渲染器。
- `tick()` 只调用 `RootState.tick()`。`aim_assist` 的目标提供器固定返回 `null`。左右键直接调用对应方法，左键调用正常返回后仍会 `dispatchAttack(this)`。

## 4. 三个通用桥接客户端与 CheatBreaker 的一致性对照

下表按 [HookPlan](../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java)、`AacAgent.buildSpecs()` 和 [OverlayRenderer](../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java) 的代码路径比较。各列描述绑定成功后的能力。独立 OptiFine 走 `OBF`，与 Forge 一起运行时按 Forge 的 `SRG` 列查看。

| 能力 | Vanilla | Forge + OptiFine | Lunar | CheatBreaker |
| --- | --- | --- | --- | --- |
| 桥接与模式 | `VanillaBridge` / `OBF` | `VanillaBridge` / `SRG` | `VanillaBridge` / `NAMED` | `CbBridge` / `CB` |
| tick hook → `clientTick` | `ave.s()V` | `Minecraft.func_71407_l()V` | `Minecraft.runTick()V` | `IlIIlIllIlIIIlIlIlllllIlI()V` |
| 渲染 hook | `avo.a(F)V`、`axu.a(IIF)V` | `GuiIngame.func_175180_a`、`GuiScreen.func_73863_a` | `GuiIngame.renderGameOverlay`、`GuiScreen.drawScreen` | `IlIIlIIIllIIIlIllIIllIIlI()V`（`runGameLoop`） |
| 渲染分发 | `guiRender` | `guiRender` | `guiRender` | `clientRender` |
| 字体 | 游戏 `FontRenderer` | 游戏 `FontRenderer` | 游戏 `FontRenderer` | CB 自带 `FontRenderer`，按字段类型和方法签名绑定 |
| HUD 绘制 | `ScaledResolution` + GL11 | `ScaledResolution` + GL11 | `ScaledResolution` + GL11 | `Display` 宽高各减半，自建 GL11 正交投影 |
| HUD 数据 | 基础组件、盔甲、药水、目标、ESP | 同 Vanilla | 同 Vanilla | 基础组件（水印、坐标与朝向、模块列表、按键） |
| ClickGUI | 右 Shift 切换，Esc 关闭 | 同 Vanilla | 同 Vanilla | 同一套输入和面板，缺少界面阻挡判断 |
| 按键与点击 | 四个具名绑定，点击前清计时器 | 同 Vanilla | 同 Vanilla | 攻击与使用按字段，移动按键码扫描，直接点击 |
| `hit_select` / `no_hit_delay` / `reach` | 左击门控 | 同 Vanilla | 同 Vanilla | 左击路径未接入 |
| `fullbright` / `velocity` | 写回亮度与受伤速度 | 同 Vanilla | 同 Vanilla | 无对应字段写入 |
| `triggerbot` / `aim_assist` | 准星目标驱动，辅助瞄准另可搜索附近玩家 | 同 Vanilla | 同 Vanilla | 未提供目标 |

前三列的两个渲染入口依次对应 `GuiIngame.renderGameOverlay(float)` 与 `GuiScreen.drawScreen(int,int,float)`。`VanillaBridge.renderOverlay` 忽略 `null` 和客户端自身，避免再从 `Minecraft` 接收者绘制。CB 直接转交客户端渲染回调，`overlays=0` 时应查看 `renders` 是否增长。

**界面与输入。** `OverlayRenderer` 在渲染回调中轮询 LWJGL 键鼠。常规 HUD 要求 `inGame()`、`inWorld()` 且 `currentScreen() == null`。ClickGUI 打开时画在 HUD 上方，也可单独绘制。通用路径遇到非空界面会阻止打开并关闭已有面板，简单类名恰为 `GuiMainMenu` 时例外。CB 的 `bindCheatBreaker()` 没有绑定渲染器自己的 `fScreen`，因此其 `currentScreen()` 始终返回 `null`，即使 `CbBridge` 已找到 `screen` 字段。

## 5. 新增客户端检查清单

- [ ] 记录客户端构建、Minecraft 版本、运行时类名和命名方式。用 `thePlayer` 等代表性成员核对 `NameResolver.detectMode`。能复用已有模式时，先验证对应映射表。
- [ ] 在 `HookPlan` 核对环境识别和 tick、渲染方法的所属类、名称、描述符与入口。检查 `AacAgent.buildSpecs()` 是否已包含这些目标，并确认传入的接收者类型。
- [ ] 核对 `CoreBridge.install` 的类名路由。若需专用桥接，实现 `CoreBridge.Adapter` 和 `GameApi`，注册 `Environment`、游戏接口并启动 `RootState`。若新增命名模式，同步检查 `Namespace`、`NameResolver` 和映射资源。
- [ ] 逐项验证玩家、世界、界面、按键、点击和疾跑绑定。记录成员缺失时的默认值。确认模块的目标来源、点击门控、攻击事件、亮度恢复和受伤计时上升沿。
- [ ] 选择 GUI 或客户端渲染入口，核对字体、投影、鼠标坐标与焦点恢复。按可用数据接入 `HudSource`，分别检查进出世界、打开菜单、切换 ClickGUI 和缺失数据时的显示。
- [ ] 补充 `NameResolverTest` 和 `HookPipelineTest` 的覆盖。参照 [TESTING.md](TESTING.md) 分别核验冷启动与热 attach，检查 `ticks` 和对应渲染计数持续增长，再对照 `overlay ready`、`hud drawn first time`、`clickgui drawn first time` 日志与实际画面，记录构建和验证范围。

## CB 最新字段研究（2026.11.0）

第 3 节中“尚未定位真实成员”的说法已过时。[CB_FIELDS_MORE.md](CB_FIELDS_MORE.md) 已定位生命值、受击计时和帧计数的读取路径，`CbBridge` 仍返回占位值。混淆名区分大写 `I` 和小写 `l`。

- `health` 通过 `IlIlIlIllIlIlllIllIIIlIlI()` 读取 `DataWatcher` 的 id `6`，返回 `float`。
- `hurtTime` 的候选名为 `IllIIllIlIllllllllIlIlIlI.lllllIIIlIIIlIllIIIIIllIl`（`int`）。字节码记录的字段名以大写 `I` 开头，即 `IllllIIIlIIIlIllIIIIIllIl`。可按每 tick 递减至 0 的行为核对。
- `maxHurtTime` 是同一类的 `IllIlIlIlllIIlIIlIIIlIIIl`（`int`）。受击时两个计时字段都置为 10，只有 `hurtTime` 逐 tick 递减。
- `fpsCounter` 为 `IlIIIlIlIllIllIllIIllIlIl.IlIllIIlllllIlIlIlIllIlll`（`int`），每帧加 1，约每秒发布结果并清零。
- `KeyBinding` 的键码 getter 为 `IlIIIlIllIlIlIlIlIIIIIIll()`，返回当前键码（`int`）。
- `KeyBinding` 的按下状态 getter 候选名为 `IlIlIllllIIIllIlIIlIllI()`，字节码记录为 `IlIlIllllIIIllIlIlIIlIllI()`。接入前核对无参、返回 `boolean` 且读取 `fPressed` 所指字段的方法。

### CbBridge 接入对照

“已接”表示 [CbBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) 已有绑定逻辑，运行时结果仍需验证。四个按键目前都通过 `pressed()` 读取 `fPressed`。

| 项 | 当前 CbBridge 状态（已接/待接） | 来源 |
| --- | --- | --- |
| `player` | 已接 | `player()` 通过 `fPlayer` 读取本地玩家 |
| `world` | 已接 | `inWorld()` 检查 `fWorld` 和本地玩家 |
| `screen` | 已接 | `bind()` 缓存 `fScreen`，渲染器尚未使用 |
| `click` | 已接 | `leftClick()` 调用 `mClickMouse` |
| `rightClick` | 已接 | `rightClick()` 调用 `mRightClickMouse` |
| `pos` | 已接 | `playerX/Y/Z()` 读取 `fPosX`、`fPosY`、`fPosZ` |
| `yaw` | 已接 | `yaw()` 和 `setYaw()` 读写 `fYaw` |
| `pitch` | 已接 | `pitch()` 和 `setPitch()` 读写 `fPitch` |
| `sprint` | 已接 | 读取 `fSprinting`，写入时优先调用 `mSetSprinting` |
| `attackKey` | 已接 | `bindKeys()` 按字段名绑定 `fAttackKey` |
| `useKey` | 已接 | `bindKeys()` 按字段名绑定 `fUseKey` |
| `forwardKey` | 已接 | `bindMovementKeys()` 按键码 17（W）绑定 `fForwardKey` |
| `jumpKey` | 已接 | `bindMovementKeys()` 按键码 57（空格）绑定 `fJumpKey` |
| `health` | 待接 | 玩家 `DataWatcher` 的 id `6`，`playerHealth()` 现返回 `20f` |
| `hurtTime` | 待接 | 玩家受击倒计时，`playerHurtTime()` 现返回 `0` |
| `fps` | 待接 | `Minecraft.fpsCounter`，`fps()` 现返回 `0` |
| `espTargets` | 待接 | 世界玩家列表尚未定位，`espTargets()` 现返回空列表 |
| `armor` | 待接 | 玩家物品栏的盔甲槽，参照 `VanillaBridge.fillArmor()` |
| `potions` | 待接 | 玩家当前药水效果集合，参照 `VanillaBridge.fillPotions()` |

**按键复核。** 交换 W 和空格后，按键码识别前进和跳跃可能把动作认反。改用 getter 时，应先按 `GameSettings` 的动作字段定位绑定，再读取当前键码。`pressed()` 应先尝试状态 getter，即使 `fPressed` 缺失也要允许调用。正常返回 `false` 表示松开，仅在方法缺失或调用失败时回退到字段。

### 待接项的接入方案

按 [CB_WIRING_PLAN.md](CB_WIRING_PLAN.md) 在 `bind()` 中缓存反射成员，每次读取时获取当前玩家和世界。生命值和受击计时从玩家继承链上的 `IllIIllIlIllllllllIlIlIlI` 开始查找，从其父类 `CB_ENTITY` 起查会漏掉这些成员。

- `health` 在 `playerHealth()` 中读取玩家的 `DataWatcher`，调用 `IlIlIlIIlIIllIIIlllIIlIII(6)`，用上列生命值 getter 交叉验证。读取失败时返回 `20f`。
- `hurtTime` 在 `playerHurtTime()` 中读取核实后的倒计时字段，失败时返回 `0`。`maxHurtTime` 仅用于核对受击时长。
- `fps` 在 `fps()` 中读取 `minecraft` 实例的 `fpsCounter`，失败时返回 `0`。显示值会随本轮累计帧数周期性回落。

以下三项共用 `HudSource`。参照 [VanillaBridge.java](../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java)，让 `CbBridge` 实现该接口，补齐准星目标方法，并在创建 `OverlayRenderer` 时将 `this` 作为数据源传入。

- `espTargets` 先核对 `fWorld` 的实际类型，在该类及父类中按玩家进出时的列表变化定位 `playerEntities`。`espTargets()` 跳过空项和本地玩家，为其余玩家生成 `EspTarget`。未进入世界或绑定失败时返回空列表。
- `armor` 定位物品栏、四个盔甲槽和耐久字段。`fillArmor()` 先清空模型，再按靴子、护腿、胸甲、头盔的顺序填入装备和剩余耐久。
- `potions` 定位 `activePotionsMap` 对应的效果集合。`fillPotions()` 先清空模型，再逐项读取效果类型、等级、剩余时间和环境标记。退出世界时清空盔甲和药水模型。
