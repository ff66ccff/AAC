# Minecraft 1.8.9 游戏桥接

## 1. 从 hook 到游戏接口

[GameRuntime](../modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java) 通过 `System.getProperties()` 中的 `aac.runtime` 接收 `BiConsumer<String, Object>.accept(name, arg)` 调用。`onHook` 按名称分发。下表中的计数只表示收到了回调。

| hook | `arg` | 计数与转发 |
| --- | --- | --- |
| `clientTick` | `Minecraft` 实例 | `onClientTick` 保存实例，首次调用 `CoreBridge.install(mc)`。包括首次在内，每次都递增 `ticks` 并调用 `CoreBridge.tick(mc)`。 |
| `clientRender` | `Minecraft` 实例 | 递增 `renders`，调用 `CoreBridge.overlay(arg)`。CB 从此入口绘制。 |
| `guiRender` | `GuiIngame` 或 `GuiScreen` 实例 | `onGuiRender` 递增 `overlays`，调用 `CoreBridge.overlay(arg)`。 |
| `guiInput` | GUI 接收者 | 只递增 `guiInputs`。ClickGUI 从渲染回调处理输入，CB 还在 `runTick` 入口处理。 |
| `renderBlock` | 槽位 1 的 `IBlockState` | `CoreBridge.renderBlock(arg)` → `Adapter.onRenderBlock`。Vanilla 累加 `blockRenderCalls`，没有方块坐标。 |
| `renderEntity` | 槽位 1 的 `Entity` | `CoreBridge.renderEntity(arg)` → `Adapter.onRenderEntity`。Vanilla 按对象身份去重，依渲染顺序保留最多 128 个实体，下次 tick 开始时清空。 |

两个世界渲染回调遇到空参数或适配器未实现 `Adapter` 时直接返回。`CoreBridge` 直接调用接口，`CbBridge` 沿用空实现。Vanilla 的 `renderedEntitiesSnapshot()` 与 HUD 的 `espTargets()` 各有数据来源，后者仍从世界列表取数。

### CoreBridge.install 与本地聊天命令

[CoreBridge.install](../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java) 首次进入就设置 `installed`，后续调用直接返回。它在安装适配器前检查 `System.getProperties().get("aac.chat")`，仅在槽位为空时写入 `Function<String, Boolean>`。已有值保留。`installed()` 为真只表示已尝试安装。

- `apply(message)` 调用 [RootState.handleChatMessage](../modules/aac-core/src/main/java/dev/aac/core/RootState.java)，异常时返回 `Boolean.FALSE`。去掉首尾空白后，消息须以 `.` 开头且长度至少为 2。单独的 `.`、重入调用或命令分发器未就绪时均放行。
- 聊天 hook 独立于 `aac.runtime`。只有回调返回 `Boolean.TRUE` 才提前返回并取消发送原消息。回调缺失、返回 `false` 或抛异常时继续原方法。`AacAgent.buildSpecs()` 仅为 OBF、SRG 的 `EntityPlayerSP.sendChatMessage(String)` 注册聊天入口，CB 没有专用入口。
- 命令反馈的可见范围**待验证**。当前非空反馈走 `GameApi.sendChat`，Vanilla 会调用游戏的发送方法，不能保证反馈只在本地显示。

在没有预先调用 `setAdapter` 的情况下，`CoreBridge` 按 `minecraft.getClass().getName()` 选择适配器，用自身的类加载器加载并缓存 `install`、`tick`、`renderOverlay` 三个方法。

| 运行时 Minecraft 类名 | 适配器 | 命名模式与环境 |
| --- | --- | --- |
| `IlIIIlIlIllIllIllIIllIlIl` | `CbBridge` | `Mode.CB`，`Environment.CHEATBREAKER` |
| 其余类名 | `VanillaBridge` | 通常为 `OBF`、`SRG` 或 `NAMED`，由 `NameResolver.forClass` 细分 |

### VanillaBridge 与 CbBridge 的能力对照

[VanillaBridge](../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java) 与 [CbBridge](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) 都实现 `CoreBridge.Adapter`、[GameApi](../modules/aac-core/src/main/java/dev/aac/core/game/GameApi.java) 和 [HudSource](../modules/aac-game/src/main/java/dev/aac/game/HudSource.java)。两者都向 `RootState` 注册环境和游戏接口、调用 `start()`，并将自身作为 `HudSource` 传给 `OverlayRenderer`。下表的“已接”表示源码已有读取或写入路径，实际绑定结果取决于客户端构建。

| 接口与能力 | VanillaBridge | CbBridge |
| --- | --- | --- |
| `GameApi` 客户端与世界 | `inGame()` 检查实例和类，`inWorld()` 检查世界和玩家 | `inGame()` 检查实例，`world` 和 `player` 已接，二者非空时 `inWorld()` 为真 |
| 界面与设置（桥接内部） | 绑定 `currentScreen`、`gameSettings` | `screen`、`GameSettings` 已接，渲染器另有界面字段，见第 4 节 |
| 坐标、朝向与疾跑 | 读位置，读写 yaw、pitch 和疾跑状态 | 同左，疾跑 setter 缺失时写布尔字段 |
| 生命与受伤 | `playerHealth()` 先调 getter，再读字段。`playerHurtTime()` 读倒计时 | health、hurt 已接。无玩家时生命为 `0f`，有玩家但 getter 失败时为 `20f`，受伤计时读取失败为 `0` |
| 帧数与 tick | `fps()` 读 `fpsCounter`，失败为 `0`。`tickCount()` 取 `RootState` 的 ticks | 同左，fps 已接 |
| 按键与点击 | 攻击、使用、前进、跳跃、后退均可查询，点击有门控和计时器处理 | 前四个按键已接，`backKeyDown()` 默认 `false`。直接调用左右键方法，左击正常返回后分发攻击事件 |
| 可选操作 | 实现潜行、快捷栏切换、挥手、跳跃和世界时间读写 | 沿用默认实现，潜行为 `false`，槽位为 `0`，时间为 `-1L`，写入和动作无效果。两端 `playerLevel()` 均默认 `0` |
| 聊天与通知 | `chat()`、`notify()` 本地显示，`sendChat()` 调用 `sendChatMessage` | `chat()` 为空，`notify()` 和默认 `sendChat()` 均委托给它 |
| `HudSource` 盔甲与药水 | `fillArmor()` 读四个盔甲槽，`fillPotions()` 读活动效果 | 两者先清空，再尝试读取装备和效果。无玩家或集合不可用时模型为空 |
| 准星目标 | 读取 `objectMouseOver.entityHit`，提供名称与生命值 | 目标为空。`hasTarget()` 为 `false`，`targetName()` 为 `null`，`targetHealth()` 为 `-1.0` |
| `espTargets()` | `World.playerEntities`，每项标记为玩家 | 实体列表已接，优先读 `World.IlIIIIIlIIlIllIIIIllIIIll`，名称取 `f_()`，可包含非玩家实体 |
| 眼位、朝向与视场角 | 取玩家眼高、朝向和设置中的 FOV | 朝向取玩家值，眼高固定 `1.62`，FOV 固定 `70°` |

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
| `theWorld` | `f` | `field_71740_e` | 世界与玩家列表 |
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

`ensureKeys()` 在 `gameSettings` 可用时缓存六个 `KeyBinding` 对象。按键查询读取 `KeyBinding.pressed`，绑定缺失或读取失败返回 `false`。潜行状态另由 `isSneaking()` 查询。

| 动作 | 攻击 | 使用物品 | 前进 | 跳跃 | 后退 | 潜行 |
| --- | --- | --- | --- | --- | --- | --- |
| `GameSettings` 字段 | `keyBindAttack` | `keyBindUseItem` | `keyBindForward` | `keyBindJump` | `keyBindBack` | `keyBindSneak` |
| `GameApi` 按键查询 | `attackKeyDown()` | `useKeyDown()` | `forwardKeyDown()` | `jumpKeyDown()` | `backKeyDown()` | 无 |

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

`tick()` 先清空上轮的 `renderedEntities`，再依次执行以下处理。

1. `applyFullbright()` 首次成功读取 `GameSettings.gammaSetting` 时保存 `originalGamma`。启用 `fullbright` 后每 tick 写入 `gammaToApply(originalGamma)`。禁用期间若当前值不同，写回首次保存的值。
2. `RootState.tick()` 增加计数，检测进出世界、受伤和攻击键上升沿，随后驱动模块的 `onTick`。
3. `applyTriggerBot()` 调用 `triggerbot.onTarget`，传入有无准星实体、眼位到目标中心的距离和当前 tick。无目标时距离为 `0`。模块启用且 `shouldAttack(this)` 通过时自动调用 `leftClick()`。
4. `applyVelocity()` 比较本次和上次的 `hurtTime`。只有计时上升且大于 `0`、`velocity` 已启用且 `shouldModify(this)` 通过时，才缩放并写回三个速度分量。`modify` 的传参和返回顺序均为 `motionX`、`motionZ`、`motionY`。玩家消失时清零上次计时。
5. 后续依次调用 `applyWorldTweaks`、`applyBridgeAssist`、`applyAntiAfk`、`applyNoJumpDelay`、`applyJumpReset`、`applyBacktrack`、`applyPitchLock`、`applyNoSlow`、`applyNoFall`、`applyAntiVoid`、`applyAutoWeapon`、`applyAutoBlock`、`applyConsumables`、`applyChatSpammer`。各方法自行检查执行条件。

**桥接左击**依次检查 `hit_select.shouldAttack`、`no_hit_delay.canAttack`。准星有实体时再按启用状态检查 `reach.canReach` 与 `lag_range.canHit`。任一检查拒绝就返回。距离检查只针对已有目标。

`clickMouse()` 已绑定时，`leftClick()` 先将可用的 `leftClickCounter` 清零，再调用 `clickMouse()`。调用正常返回后依次执行 `dispatchAttack(this)` 和 `applySprintReset()`。攻击键上升沿也可独立触发该事件，两条路径都不能证明实际命中。`rightClick()` 在右键方法已绑定时清零可用的 `rightClickDelayTimer`，再调用 `rightClickMouse()`。

## 3. CbBridge

### CB 字段与方法表

以下为 CheatBreaker 1.8.9 构建 `2026.11.0` 的源码查找名。混淆名区分大写 `I` 和小写 `l`。`bind()` 从运行时类开始沿父类查找成员，`bindKeys()` 解析按键，`ensureWorld()` 延迟绑定实体列表。不同构建的对应关系待验证。字段依据见 [世界与界面](CB_FIELDS_WORLD.md)、[按键](CB_KEYBINDING.md) 和 [生命值、受伤与帧计数](CB_FIELDS_MORE.md)。

| 类别 | 类名 |
| --- | --- |
| `CB_MC` | `IlIIIlIlIllIllIllIIllIlIl` |
| `CB_ENTITY` | `IllIllIIllllIllIIlIllllIl` |
| `CB_PLAYER` | `IllIIllIlIllllllllIlIlIlI` |
| `CB_SETTINGS` | `IllIlIlIlIllIlllIIIlIlIll` |
| `CB_KEYBIND` | `IlIlIIlllIlIIllIlIllIIlII` |

| 语义 | 源码查找名 | 桥接缓存 | 用途 |
| --- | --- | --- | --- |
| `Minecraft.player` | `IlllllIIlIIIlllIIIllIIIII` | `fPlayer` | 本地玩家 |
| `Minecraft.world` | `IllIIIIIIllllIlIIIIIllIIl` | `fWorld` | WorldClient，供世界检查和实体遍历使用 |
| `Minecraft.screen` | `IllIIlIIllIIlIlIIllIlIIll` | `fScreen` | 桥接和覆盖层各自绑定当前界面 |
| `Minecraft.gameSettings` | `IlIIIllIIIlllIllIlIIIIlIl` | `fSettings` | 按实际设置对象的类型绑定按键 |
| `Minecraft.fpsCounter` | `IlIllIIlllllIlIlIlIllIlll` | `fFpsCounter` | 直接读帧计数 |
| `Minecraft.clickMouse` | `IlllllIIlIIIlllIIIllIIIII()` | `mClickMouse` | 左击，与玩家字段同名 |
| `Minecraft.rightClickMouse` | `IlllIlIIIlIIllIIllIllIllI()` | `mRightClickMouse` | 右击 |
| `GameSettings.keyBindAttack` | `IlIIIlIlIIlllIllIlIIIIllI` | `fAttackKey` | 攻击 |
| `GameSettings.keyBindUseItem` | `IlIIIllIIIllIlllIlIIIIIlI` | `fUseKey` | 使用物品 |
| `GameSettings.keyBindForward` | `IlIllIIIllIIlIIllIllIIIIl` | `fForwardKey` | 前进 |
| `GameSettings.keyBindJump` | `IlIIlllIIIllIlIIIllIIIlII` | `fJumpKey` | 跳跃 |
| `KeyBinding.pressed` | `IllllIIlIIIlllllIIIlIlIlI` | `fPressed` | 按下状态 |
| `KeyBinding.getKeyCode` | `IlIIIlIllIlIlIlIlIIIIIIll()` | `mKeyCode` | 移动键回退查找 |
| `Entity.posX` | `IlIIIlIlIIlllIllIlIIIIllI` | `fPosX` | X 坐标 |
| `Entity.posY` | `IlllllIIllIIllIIIIIllIIIl` | `fPosY` | Y 坐标 |
| `Entity.posZ` | `IllllIlIlIIlIIlIlllIIIIIl` | `fPosZ` | Z 坐标 |
| `Entity.yaw` | `IlIlIIIIlIIIIIllllIlIIIII` | `fYaw` | 水平朝向 |
| `Entity.pitch` | `IlIIIlllIIlllIllllIIllIlI` | `fPitch` | 俯仰角 |
| `Entity.sprinting` | `IlIIlIllIllllIlIIIIlIllIl` | `fSprinting` | 疾跑状态 |
| `Entity.setSprinting` | `IlIIIllIlIlIlllIlIlIIllII(boolean)` | `mSetSprinting` | 设置疾跑 |
| `Entity.getName` | `f_()` | `mGetEntityName` | 读取实体显示名 |
| `CB_PLAYER.getHealth` | `IlIlIlIllIlIlllIllIIIlIlI()` | `mHealthGetter` | 读取本地玩家生命值 |
| `CB_PLAYER.dataWatcher` | `IllIlllIIIIIlIIlIIIIlIlIl` | `fHealthData` | 已绑定，`playerHealth()` 未直接读取 |
| `CB_PLAYER.hurtTime` | `IllllIIIlIIIlIllIIIIIllIl` | `fHurtTime` | 读取受伤倒计时 |
| `World.loadedEntityList` | `IlIIIIIlIIlIllIIIIllIIIll` | `fWorldEntities` | 优先绑定的实体列表 |

**按键回退**仅在 `fJumpKey == null` 时触发。`bindMovementKeys()` 尝试用键码 17（W）和 57（空格）补缺失的前进和跳跃字段。`keyCodeOf()` 优先调用 getter，失败再扫描整数成员。只缺前进键时不会触发扫描。改键后的回退结果待验证。四个状态查询都读 `fPressed`，读取失败返回 `false`。

### 实体快照与准星目标

1. `espTargets()` 要求本地玩家存在。`ensureWorld()` 优先沿 `WorldClient` 的继承链查找 `World` 的 `IlIIIIIlIIlIllIIIIllIIIll`，并检查声明类型能否赋给 `List`。找不到合适字段时，选择首个非空且首元素具有 `posX` 字段的列表。未找到时保留空缓存，下次调用可重试。
2. 从当前世界读取该字段，跳过空项和自身。每项记录位置、三维距离和 `Entity.f_()` 返回的名称，取名失败保留 `null`。包围盒宽高固定为 `0.6 × 1.8`，快照生命值固定为 `20.0`。本地玩家的 `playerHealth()` 另走真实 getter。
3. `player` 标记依据实体继承链是否包含 `CB_PLAYER`。该判断能否准确区分玩家与其他生物、回退列表是否完整，均**待验证**。参见 [CB_WORLD_ENTITIES.md](CB_WORLD_ENTITIES.md)。ESP 和雷达可以读取这些快照，准星目标仍为空。

### 盔甲与药水

`1978e53` 之前的 `fillArmor()`、`fillPotions()` 只清空模型。该提交增加了以下反射读取。两者仍先清空模型，缺少玩家或找不到对应容器时直接返回。

| 数据 | 字段或无参方法（按调用顺序） | 处理 |
| --- | --- | --- |
| 玩家背包 → 盔甲数组 | `IlIIllIlllIlIlIIIIIIllIIl` → `IlIIIIlIIlIlIlIllllIlIllI` | 最多四槽，依次为靴子、护腿、胸甲、头盔，跳过空槽 |
| 物品名称、最大耐久、损伤 | `IlIlIllllIIIllIlIIlIllI()`、`IlIIllIIIIlIlIllIlIIlIlll()`、`IlIlIlIIlIIllIIIlllIIlIII()` | 名称缺失时用空串，最大耐久非正时用 `1/1` |
| 活动药水效果 | `IlIIIllIIIIIIIIllIIllIllI` | 遍历 `Map.values()`，跳过空项 |
| 效果 ID、持续时间、等级增量 | `IlIIllIIIIlIlIllIlIIlIlll()`、`IlIIllllIIIIIlIIIIllIIIll()`、`IlIlIllllIIIllIlIlIIlIllI()` | 跳过持续时间非正的效果，等级增量最低为 0，`ambient` 固定为 `false` |

**待验证**的项目包括实际装备名称、损耗后的耐久，以及药水等级和剩余时间与游戏界面的对应关系。`CbBridge.tick()` 可在 `aac.cbprobe` 开启时执行一次字段探测，常规更新调用 `RootState.tick()`。

## 4. OverlayRenderer 的入口与 HUD 门控

下表按 [HookPlan](../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java)、`AacAgent.buildSpecs()` 和 [OverlayRenderer](../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java) 的代码路径比较。各列描述绑定成功后的能力。独立 OptiFine 走 `OBF`，与 Forge 一起运行时按 Forge 的 `SRG` 列查看。

| 能力 | Vanilla | Forge + OptiFine | Lunar | CheatBreaker |
| --- | --- | --- | --- | --- |
| 桥接与模式 | `VanillaBridge` / `OBF` | `VanillaBridge` / `SRG` | `VanillaBridge` / `NAMED` | `CbBridge` / `CB` |
| tick hook → `clientTick` | `ave.s()V` | `Minecraft.func_71407_l()V` | `Minecraft.runTick()V` | `IlIIlIllIlIIIlIlIlllllIlI()V` |
| 覆盖层 hook | `avo.a(F)V`、`axu.a(IIF)V` | `GuiIngame.func_175180_a`、`GuiScreen.func_73863_a` | `GuiIngame.renderGameOverlay`、`GuiScreen.drawScreen` | `IlIIlIIIllIIIlIllIIllIIlI()V`（`runGameLoop`） |
| 渲染分发 | `guiRender` | `guiRender` | `guiRender` | `clientRender` |
| 字体 | 游戏 `FontRenderer` | 游戏 `FontRenderer` | 游戏 `FontRenderer` | CB 自带 `FontRenderer`，按字段类型和方法签名绑定 |
| HUD 绘制 | `ScaledResolution` + GL11 | `ScaledResolution` + GL11 | `ScaledResolution` + GL11 | `Display` 宽高各减半，自建 GL11 正交投影 |
| ClickGUI | 菜单键（默认 ~）切换，Esc 关闭 | 同 Vanilla | 同 Vanilla | 同一套面板，真实界面优先，主菜单例外 |
| `hit_select` / `no_hit_delay` / `reach` / `lag_range` | 左击门控 | 同 Vanilla | 同 Vanilla | 左击路径未接入 |
| `fullbright` / `velocity` | 写回亮度与受伤速度 | 同 Vanilla | 同 Vanilla | 无对应字段写入 |
| `triggerbot` / `aim_assist` | 准星目标驱动，辅助瞄准另可搜索附近玩家 | 同 Vanilla | 同 Vanilla | 未提供目标 |

前三列的两个渲染入口依次对应 `GuiIngame.renderGameOverlay(float)` 与 `GuiScreen.drawScreen(int,int,float)`。`VanillaBridge.renderOverlay` 忽略 `null` 和客户端自身，避免再从 `Minecraft` 接收者绘制。CB 直接转交客户端渲染回调，`overlays=0` 时应查看 `renders` 是否增长。

**界面与输入。** 常规 HUD 要求 `inGame()`、`inWorld()` 且 `currentScreen() == null`。ClickGUI 是覆盖层。聊天、背包等真实界面会阻止打开并关闭已有面板，标题画面 `GuiMainMenu` 例外。CB 按版本绑定 `currentScreen`、主菜单类名与 `inGameHasFocus`。关闭菜单时仅在没有其他界面且 CB 窗口处于活动状态时恢复游戏焦点与抓取。

CB 的 `runTick` 在点击回焦前已经写入 `KeyBinding` 并处理滚轮。保留 `setIngameFocus` 入口的 `aac.focus` 取消判断，同时从 `CbBridge.tick` 入口和绘制前调用 `OverlayRenderer.pollCbInput()`。菜单打开期间按顺序读取 LWJGL 的鼠标和键盘队列，关闭按键也由菜单消费。打开时和菜单内每 tick 释放潜行及使用键，再调用 `KeyBinding.unPressAllKeys()` 清空按住状态和待处理次数。LWJGL 2 的 `Mouse.setGrabbed` 会重置事件缓冲区，因此只在 `Mouse.isGrabbed()` 为真时解除抓取。菜单关闭期间不读取 CB 的事件队列。

### hudVisible 映射

`render()` 在游戏内且已进入世界时先调用 `updateHudModels()`，再检查绘制条件。`drawHudInternal()` 通过 `hudVisible(state, moduleId, editor)` 控制各组件。常规模式要求 `state.modules().get(moduleId)` 返回非空且已启用的模块。编辑模式直接返回 `true`，但数据条件仍然生效，例如坐标要求已进入世界，目标信息要求模型有可显示的行。

| `moduleId` | `HudEditorState` 布局键 | 内容与额外条件 |
| --- | --- | --- |
| `watermark` | `watermark` | AAC 水印 |
| `coords_fps` | `coords` | 坐标和朝向，当前绘制代码没有拼接 FPS |
| `text_gui` | `arraylist` | 已启用模块的名称列表 |
| `potion_status` | `potions` | 药水效果行 |
| `armor_status` | `armor` | 盔甲状态行 |
| `target_indicator` | `target_info` | 准星目标信息，常规模式要求 `source.hasTarget()` |
| `radar` | `radar` | 雷达框和中心点，附近点取自 `espTargets()` |
| `keystrokes` | `keystrokes` | LWJGL 轮询的 WASD、空格、鼠标左右键与 CPS |

若所用版本包含 `drawExtraHudWidgets()`，下列五项还会经 `drawHudLines()` 复用同一门控。它们的模块 ID 与布局键相同。

| `moduleId` / 布局键 | 内容 |
| --- | --- |
| `clock` | 系统本地时间 |
| `compass` | 根据 yaw 计算的朝向 |
| `reach_display` | 距离显示行 |
| `duel_info` | 对决信息 |
| `friends` | 最多八个好友名称 |

`drawEsp()` 独立检查 `tracers` 是否为已启用的 `EspTracersModule`，还要求数据源、有效屏幕尺寸和非空快照。编辑模式也不会绕过这些检查。雷达与 ESP 分别调用 `espTargets()`，彼此的开关互不依赖。

## 5. 新增客户端检查清单

- [ ] 记录客户端构建、Minecraft 版本、运行时类名和命名方式。用 `thePlayer` 等代表性成员核对 `NameResolver.detectMode`。能复用已有模式时，先验证对应映射表。
- [ ] 在 `HookPlan` 核对环境识别和 tick、渲染方法的所属类、名称、描述符与入口。检查 `AacAgent.buildSpecs()` 是否已包含这些目标，并确认传入的接收者类型。
- [ ] 核对 `CoreBridge.install` 的类名路由。若需专用桥接，实现 `CoreBridge.Adapter` 和 `GameApi`，注册 `Environment`、游戏接口并启动 `RootState`。若新增命名模式，同步检查 `Namespace`、`NameResolver` 和映射资源。
- [ ] 逐项验证玩家、世界、界面、按键、点击和疾跑绑定。记录成员缺失时的默认值。确认模块的目标来源、点击门控、攻击事件、亮度恢复和受伤计时上升沿。
- [ ] 选择 GUI 或客户端渲染入口，核对字体、投影、鼠标坐标与焦点恢复。按可用数据接入 `HudSource`，分别检查进出世界、打开菜单、切换 ClickGUI 和缺失数据时的显示。
- [ ] 补充 `NameResolverTest` 和 `HookPipelineTest` 的覆盖。参照 [TESTING.md](TESTING.md) 分别核验冷启动与热 attach，检查 `ticks` 和对应渲染计数持续增长，再对照 `overlay ready`、`hud drawn first time`、`clickgui drawn first time` 日志与实际画面，记录构建和验证范围。
