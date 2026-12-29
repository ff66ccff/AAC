# AAC 模块接线与功能缺口

**当前源码共注册 89 个模块。** `Modules.createAll()` 有 89 次添加，`Modules.ids()` 有 89 个唯一 ID，逐项核对模块的 `id()`、`category()` 和 `ModulesTest.SPEC`，顺序与分类一致。按 81 项统计会少计 8 项。

## 注册清单与接线状态

按模块的主要执行入口计数，每个 ID 只计一次。以下是静态源码核对结果，尚未在游戏内验证反射绑定、绘制效果或全部设置。

| 分类 | 注册序号 | 总数 | VanillaBridge | 仅自驱动 | OverlayRenderer 直接读取 | 未接模块功能 |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| 战斗 | 1–18 | 18 | 12 | 3 | 0 | 3 |
| 移动 | 19–34 | 16 | 7 | 1 | 0 | 8 |
| 渲染 | 35–58 | 24 | 2 | 0 | 1 | 21 |
| 物品栏 | 59–69 | 11 | 4 | 0 | 0 | 7 |
| 世界 | 70–77 | 8 | 3 | 0 | 0 | 5 |
| HUD | 78–89 | 12 | 0 | 0 | 0 | 12 |
| **合计** | | **89** | **28** | **4** | **1** | **56** |

- **桥接**按 `VanillaBridge.java` 中 `RootState.get().modules().get(` 的字面量 ID 去重。只要有专用调用就计入，部分接线的范围见下表。
- **自驱动**指模块在 `onTick(GameApi)` 中执行游戏操作。`RootState.tick()` 分发事件后调用 `ModuleManager.tick()`，后者只在游戏和世界均有效时调度已启用模块。6 个模块重写了 `onTick()`，其中 4 个仅靠通用接口执行，`aim_assist` 还依赖桥接提供目标，`inventory_cleaner` 只读取 tick 计数。
- **绘制**指 `OverlayRenderer` 直接读取模块开关和配置后绘制。ClickGUI 的通用开关、按键绑定、模块列表和 HUD 编辑器的位置记录均不算专用接线。
- **未接**指未见 `VanillaBridge`、`CbBridge` 或渲染器使用该模块的配置、模型或决策来实现对应功能。56 项中有 8 项已有相近的独立 HUD 画面，表中标为“独立绘制”。

注册源为 [Modules.java](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java)，顺序与分类可对照 [ModulesTest.java](../modules/aac-core/src/test/java/dev/aac/core/modules/ModulesTest.java)。下表从上到下保留注册顺序。

### 战斗（COMBAT，18 项）

| 序号 | 模块 ID | 状态 | 已有调用或缺口 |
| ---: | --- | --- | --- |
| 1 | `aim_assist` | 桥接＋自驱动 | `wireModules()` 注入目标提供者，模块在 tick 中调整 yaw 和 pitch。 |
| 2 | `auto_clicker` | 自驱动 | 读取攻击键，按计时调用 `leftClick()`。 |
| 3 | `hit_select` | 桥接 | `onDamage()` 记录受伤状态，`attackAllowed()` 调用 `shouldAttack()`。 |
| 4 | `w_tap` | 自驱动 | `onAttack()` 触发，随后在 tick 中调用 `setSprinting(false)`。 |
| 5 | `velocity` | 桥接 | `applyVelocity()` 在受伤时间增加时调整运动分量。 |
| 6 | `no_hit_delay` | 桥接 | `onAttack()` 记录时刻，桥接左键路径检查 `canAttack()`。 |
| 7 | `reach` | 桥接 | 对已有准星实体检查 `canReach()`，未见扩展准星拾取范围。 |
| 8 | `right_clicker` | 自驱动 | 按使用键设置和计时调用 `rightClick()`。 |
| 9 | `triggerbot` | 桥接 | `applyTriggerBot()` 传入准星目标与距离，按判断调用左键。 |
| 10 | `anti_bot` | 未接 | 有 `isBot()` 规则，未见构造候选快照或用于目标过滤。 |
| 11 | `anti_fireball` | 未接 | 未向 `shouldAttack()` 提供火球距离、速度或执行判断结果。 |
| 12 | `backtrack` | 桥接 | `applyBacktrack()` 只调用 `record()` 记录准星实体位置，未见读取 `delayedPosition()`。 |
| 13 | `lag_range` | 桥接 | 左键路径对已有准星实体调用 `canHit()`。 |
| 14 | `jump_reset` | 桥接 | `applyJumpReset()` 根据受伤、前进和着地状态请求跳跃。 |
| 15 | `auto_block` | 桥接 | `applyAutoBlock()` 检查持剑、距离和使用键，按判断调用右键。 |
| 16 | `sprint_reset` | 桥接 | 桥接左键调用后执行 `applySprintReset()`，按判断取消疾跑。 |
| 17 | `auto_weapon` | 桥接 | `applyAutoWeapon()` 按物品名称估算武器类型和伤害，选择快捷栏槽位。 |
| 18 | `silent_aura` | 未接 | 已注册并使用 `SilentAuraModel`，未见桥接传入候选或执行判断结果。 |

### 移动（MOVEMENT，16 项）

| 序号 | 模块 ID | 状态 | 已有调用或缺口 |
| ---: | --- | --- | --- |
| 19 | `sprint` | 自驱动 | 读取前进键和疾跑状态，按条件调用 `setSprinting(true)`。 |
| 20 | `strafe` | 未接 | `adjustMotion()` 只返回调整后的输入，未见游戏读写路径。 |
| 21 | `no_jump_delay` | 桥接 | 跳跃键按下时检查 `canJump()` 并调用 `jump()`。 |
| 22 | `fake_lag` | 未接 | 已有 `shouldLag()` 和 `lagMillis()`，未见桥接使用结果。 |
| 23 | `bridge_assist` | 桥接 | 根据着地和方向键调用 `setSneaking(true)`，未见该路径查询边缘方块或主动解除潜行。 |
| 24 | `scaffold` | 未接 | 有方块坐标、朝向和放置判断，未接世界查询与放置操作。 |
| 25 | `anti_afk` | 桥接 | 按时机更新 yaw，可选挥手或跳跃。 |
| 26 | `auto_pearl` | 未接 | `itemKind()` 能识别末影珍珠，但 `applyConsumables()` 未调用此模块。 |
| 27 | `block_in` | 未接 | 有周围方块偏移和放置判断，未接放置操作。 |
| 28 | `timer` | 桥接 | `applyWorldTweaks()` 写入 `timerSpeed`，禁用时写入 1。 |
| 29 | `no_slow` | 桥接 | 使用物品并前进时按判断维持疾跑。 |
| 30 | `anti_void` | 桥接 | 根据着地状态、高度和垂直速度判断是否请求跳跃。 |
| 31 | `no_fall` | 桥接 | `applyNoFall()` 按判断尝试清零 `fallDistance`，字段写入效果待验证。 |
| 32 | `safe_walk` | 未接 | `SafeWalkModel` 所需的 `SolidCheck` 方块查询和潜行操作未接。 |
| 33 | `blink` | 未接 | `BlinkModel` 记录时间戳，未见桥接调用 `onPacket()` 或 `due()`。 |
| 34 | `mlg` | 未接 | 有坠落和持有水桶的判断，未接水桶检测与使用操作。 |

### 渲染（RENDER，24 项）

| 序号 | 模块 ID | 状态 | 已有调用或缺口 |
| ---: | --- | --- | --- |
| 35 | `fullbright` | 桥接 | `applyFullbright()` 写入并恢复 gamma，夜视模式也通过 gamma 实现。 |
| 36 | `tracers` | 绘制 | `drawEsp()` 读取开关、颜色与过滤条件，用 `CameraMath` 和 `EspModel` 投影，画二维框、连线及可用的名称和血量。 |
| 37 | `hitboxes` | 未接 | 有碰撞箱筛选与扩大量，未见专用绘制。 |
| 38 | `pitch_lock` | 桥接 | `applyPitchLock()` 计算并写回 pitch。 |
| 39 | `chams` | 未接 | 模型渲染未使用可见色、遮挡色和渲染模式。 |
| 40 | `xray` | 未接 | 方块绘制未调用 `shouldShow()`。 |
| 41 | `storage_esp` | 未接 | 缺容器方块数据与标记绘制。 |
| 42 | `item_esp` | 未接 | 缺掉落物列表与标记绘制。 |
| 43 | `bed_plates` | 未接 | 缺床及防御方块数据与标签绘制。 |
| 44 | `trajectories` | 未接 | 有轨迹采样模型，缺投射物参数和线、点绘制。 |
| 45 | `freelook` | 未接 | 有 `FreeLookModel`，缺按键、鼠标增量与相机视角切换。 |
| 46 | `nametags` | 未接 | `tracers` 自行生成标签，未调用该模块的文本和颜色逻辑。 |
| 47 | `clear_water` | 未接 | 水下渲染未使用雾密度和着色设置。 |
| 48 | `block_overlay` | 未接 | 缺目标方块轮廓与填充绘制。 |
| 49 | `hit_color` | 未接 | 实体绘制未按受击状态调用 `colorFor()`。 |
| 50 | `inventory_blur` | 未接 | 背包界面未使用模糊半径或背景暗化设置。 |
| 51 | `player_esp` | 未接 | `drawEsp()` 只查 `tracers`，未读取本模块的框线设置。 |
| 52 | `block_esp` | 未接 | 缺方块数据及轮廓、填充绘制。 |
| 53 | `cape` | 未接 | 有纹理地址与显示判断，未接披风渲染。 |
| 54 | `search` | 未接 | 有方块 ID 匹配规则，缺方块搜索与标记。ClickGUI 搜索框只筛选模块。 |
| 55 | `anti_debuff` | 未接 | 已有隐藏和着色规则，未见效果显示路径调用 `shouldHide()` 或 `tint()`。 |
| 56 | `freecam` | 未接 | 有独立相机位置与按键状态，未接游戏相机和移动输入。 |
| 57 | `projectiles` | 未接 | 有投射物类型与距离筛选，缺实体数据和框线绘制。 |
| 58 | `spawner_finder` | 未接 | 有刷怪笼筛选和显示设置，缺方块数据、框线与生物类型绘制。 |

### 物品栏（INVENTORY，11 项）

| 序号 | 模块 ID | 状态 | 已有调用或缺口 |
| ---: | --- | --- | --- |
| 59 | `auto_armor` | 未接 | 有盔甲评分和换装判断，缺候选物品输入与换装操作。 |
| 60 | `auto_tool` | 未接 | 有工具等级、耐久和切槽判断，缺挖掘场景输入与切换调用。 |
| 61 | `throw_pot` | 桥接 | `applyConsumables()` 按血量和药水槽位判断，选槽后右键。按名称分类时未区分治疗药水和其他药水。 |
| 62 | `auto_heal` | 桥接 | 根据血量及模式选择药水或金苹果，选槽后右键。 |
| 63 | `auto_totem` | 未接 | 只有副手图腾装备判断，当前桥接无对应副手操作。 |
| 64 | `auto_eat` | 桥接 | 根据饥饿值和快捷栏食物判断，选槽后右键。 |
| 65 | `chest_stealer` | 未接 | `nextSlot()` 缺容器槽位输入与取物操作。 |
| 66 | `refill` | 未接 | 有阈值与选槽判断，未接物品转移。 |
| 67 | `auto_gap` | 桥接 | 根据血量和金苹果槽位判断，选槽后右键。 |
| 68 | `inventory_cleaner` | 未接 | `onTick()` 只缓存 `game.tickCount()`，未见桥接向 `slotsToDrop()` 传入物品列表或执行丢弃。 |
| 69 | `armor_switch` | 未接 | 有耐久比较规则，缺候选装备输入与换装操作。 |

### 世界（WORLD，8 项）

| 序号 | 模块 ID | 状态 | 已有调用或缺口 |
| ---: | --- | --- | --- |
| 70 | `chat_spammer` | 桥接 | `applyChatSpammer()` 取到期消息并调用 `sendChat()`。 |
| 71 | `fast_place` | 未接 | 未见调用 `onUse()` 或 `canPlace()`。桥接右键清零延迟没有读取该开关。 |
| 72 | `fastbreak` | 未接 | 未见挖掘路径调用 `onMine()` 或 `canMine()`。 |
| 73 | `time_changer` | 桥接 | `applyWorldTweaks()` 按设置调用世界时间写入方法。 |
| 74 | `weather_changer` | 桥接 | `applyWorldTweaks()` 按设置调整雨和雷暴强度。 |
| 75 | `auto_respawn` | 未接 | 缺死亡界面状态、打开时刻与重生操作。 |
| 76 | `auto_reconnect` | 未接 | 缺断线原因、重连操作与成功回调。离开世界后常规模块 tick 不运行。 |
| 77 | `panic` | 未接 | 有 `shouldDisableAll()` 判断，未见按键路径将它与 `ModuleManager.panic()` 相连。 |

### HUD（12 项）

| 序号 | 模块 ID | 状态 | 已有调用或缺口 |
| ---: | --- | --- | --- |
| 78 | `target_indicator` | 独立绘制 | `drawTargetInfo()` 使用 `TargetInfoModel`，未接 `TargetIndicatorModel` 的方向、距离等设置。 |
| 79 | `potion_status` | 独立绘制 | 渲染器持有 `PotionStatusModel`，直接调用 `potions.lines(true)`。 |
| 80 | `armor_status` | 独立绘制 | 渲染器持有 `ArmorStatusModel`，直接调用 `armor.lines(true, true)`。 |
| 81 | `text_gui` | 独立绘制 | 用渲染器自己的 `TextGuiModel` 列出已启用模块。 |
| 82 | `radar` | 独立绘制 | `drawRadar()` 用 `espTargets()` 和 `RadarModel` 绘制，范围固定为 32 格。 |
| 83 | `compass` | 未接 | 坐标旁有朝向文字，未调用指南针标题和标记逻辑。 |
| 84 | `keystrokes` | 独立绘制 | 直接轮询 LWJGL 键鼠，由 `KeystrokesModel` 记录按键与 CPS。 |
| 85 | `clock` | 未接 | 未见调用时钟格式化和绘制逻辑。 |
| 86 | `coords_fps` | 独立绘制 | `HudFormats` 直接格式化坐标和方向，该行未显示 FPS。 |
| 87 | `reach_display` | 未接 | `onAttack(double, long)` 与分发的 `onAttack(GameApi)` 签名不同，未见传入距离或绘制。 |
| 88 | `watermark` | 独立绘制 | 固定显示 `AAC`，未读取水印模块的名称、FPS、延迟或时间设置。 |
| 89 | `scoreboard` | 未接 | 已有 `parse()` 和记分板模型，未见读取原始行或绘制。 |

## 未接线模块汇总

- **世界渲染、相机与界面共 21 项**。渲染类中只有 `fullbright`、`pitch_lock` 写入游戏状态，`tracers` 在 HUD 上投影。其余 21 项的缺口见渲染表，涉及实体和方块数据、场景绘制、相机输入或界面效果。
- **背包与容器共 7 项**。现有快捷栏读取、选槽、右键和盔甲 HUD 快照没有调用另外 7 个模块的装备、选工具、取物、补货或清理逻辑。
- **战斗、移动和世界决策共 16 项**。三类分别有 3、8、5 项未接。即使判断方法接受 `GameApi` 参数，也需要调用方传入场景数据并处理返回值。
- **HUD 共 12 项**。`updateHudModels()` 从 `HudSource` 刷新盔甲、药水和准星目标，`drawHudInternal()` 及其子方法自行决定显示内容。8 项已有相关画面，另 4 项缺专用绘制。未见按这 12 个注册模块各自的开关与设置控制对应组件。

## CheatBreaker（CB）桥接

[CbBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) 面向 1.8.9，源码标注的构建为 `2026.11.0`。它已实现 `GameApi` 和 `HudSource`，安装时把 `this` 传给 `OverlayRenderer`。`tick()` 只调用 `RootState.get().tick()`，没有执行 Vanilla 的 `wireModules()` 和各项 `apply…` 逻辑。上表中 28 项 Vanilla 专用接线不能直接计入 CB。

### 已绑定的能力与限制

| 能力 | 当前实现 |
| --- | --- |
| player / world / screen | `bind()` 查找玩家、世界和当前界面字段。`inWorld()` 同时检查世界和玩家。CB 绑定了 `fScreen`，但 `bindCheatBreaker()` 未给渲染器自己的 `fScreen` 赋值。 |
| click / rightClick | `leftClick()` 和 `rightClick()` 调用客户端方法。左键调用成功后分发攻击事件，未执行 Vanilla 左键路径的模块判断。 |
| pos / yaw / pitch / sprint | 读取三轴坐标，读写 yaw、pitch 和疾跑状态。设置疾跑优先调用方法，方法缺失时尝试写字段。 |
| keys | 攻击、使用按字段定位，前进、跳跃按键码 17、57 查找，读取按下标记。改键后可能定位失败或匹配到其他动作。 |
| health / hurtTime / fps | `playerHealth()` 调用 getter，无玩家时返回 0，读取失败时返回 20。`playerHurtTime()` 和 `fps()` 分别读取受伤时间和帧计数字段，失败时返回 0。 |

### 待补的数据与操作

| 缺口 | 当前行为及影响 |
| --- | --- |
| `espTargets()` 的准确字段 | `ensureWorld()` 查找首个非空且首元素含指定 X 坐标字段的 `List`，尚未精确绑定实体或玩家列表。扫描前已将 `worldBound` 置为真，首次无结果后不会重试。雷达和 `tracers` 都可能拿到空列表。 |
| 目标属性与视角 | 已跳过自身，尝试读取坐标、名称并计算距离。玩家判断使用类名精确匹配，宽、高、血量固定为 0.6、1.8、20，眼高偏移和视场角固定为 1.62、70°。需核实真实字段及子类识别。 |
| 盔甲、药水 | `fillArmor()` 和 `fillPotions()` 只清空模型，未填入装备槽、耐久或效果名称、等级和剩余时间。 |
| 准星目标 | `hasTarget()`、`targetName()`、`targetHealth()` 固定返回 `false`、`null`、`-1.0`。未接准星实体，也未给 `aim_assist` 注入目标提供者。 |
| chat | `chat()` 为空，`notify()` 调用它，继承的 `GameApi.sendChat()` 也回退到它。本地显示和向服务器发送均未实现。 |

## 版本与客户端覆盖

- **当前以 Minecraft 1.8.9 为目标**。`Mappings.bundledVersions()` 仅列出该版本。`HookPlan` 与 `NameResolver` 包含 Vanilla / OptiFine（OBF）、Forge（SRG）、Lunar（NAMED）和 CB 的处理路径。`CoreBridge.install()` 按客户端类名选择 `CbBridge` 或 `VanillaBridge`。这些路径尚需按客户端构建验证。
- **1.7.10–26.x 范围内除 1.8.9 外的版本适配未实现**。`McVersion` 可以解析版本号，未见其他版本配套的映射、挂钩和游戏桥接。
- **Fabric、Badlion、Feather 专用适配未实现**。`Environment` 已定义这三项，启动器的 `ProcessClassifier` 也包含 Fabric 关键字。当前未见对应的专用挂钩和桥接分支。

## 下一步清单

### P0 补齐 CB 数据并验证现有接线

- [ ] 核实 CB 实体列表和目标属性，覆盖首次空列表、切换世界、玩家子类及排除自身。核对改键、界面状态和生命值等读取失败时的回退。涉及 `modules/aac-game/src/main/java/dev/aac/game/CbBridge.java`、`modules/aac-game/src/main/java/dev/aac/game/EspTarget.java`。
- [ ] 补齐盔甲、药水、准星快照和聊天接口，分别验证有数据、数据消失和离开世界的表现。涉及 `modules/aac-game/src/main/java/dev/aac/game/CbBridge.java`、`modules/aac-game/src/main/java/dev/aac/game/HudSource.java`、`modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java`。
- [ ] 验证 Vanilla 的字段写入、快捷栏物品识别和点击事件，重点检查 `fallDistance` 写入类型、药水分类和禁用后的状态。涉及 `modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java`、`modules/aac-game/src/test/java/dev/aac/game/BridgeContractTest.java`。

### P1 接入已注册的模块

- [ ] 先让现有 HUD 组件读取各自的开关与设置，再补指南针、时钟、攻击距离和记分板。涉及 `modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java`、`modules/aac-core/src/main/java/dev/aac/core/modules/hud/`。
- [ ] 分开处理屏幕投影、实体与方块渲染、相机控制及界面效果，逐项验证渲染表中 21 个未接模块的开关。涉及 `modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java`、`modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java`、`modules/aac-core/src/main/java/dev/aac/core/modules/render/`。
- [ ] 按客户端能力补齐背包与容器输入、槽位操作和决策调用。区分世界内 tick 与断线界面事件，并测试数据缺失时不执行操作。涉及 `modules/aac-core/src/main/java/dev/aac/core/game/GameApi.java`、`modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java`、`modules/aac-core/src/test/java/dev/aac/core/modules/`。

### P2 扩展版本和客户端

- [ ] 按目标版本分别核对映射表、名称解析和挂钩，逐版验证 tick、输入和 HUD。涉及 `modules/aac-mapping/src/main/java/dev/aac/mapping/Mappings.java`、`modules/aac-game/src/main/java/dev/aac/game/NameResolver.java`、`modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java`。
- [ ] 分别验证 Fabric、Badlion、Feather 的环境识别、桥接选择和渲染入口，再更新兼容性说明。涉及 `modules/aac-api/src/main/java/dev/aac/api/Environment.java`、`modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java`、`docs/COMPATIBILITY.md`。
