## 2027-01-01 ClickGUI 浮窗细化：置顶层级、搜索自动展开、悬停反馈与底部限幅

- **层级置顶**：`ClickGuiState` 新增 `panelOrder()` / `bringToFront(Category)`；拖动面板时立即提到绘制/命中顺序最前，重叠时被拖动/点击的面板接收后续点击；复位恢复默认分类顺序。`ClickGuiView` 按该顺序渲染并注册命中。
- **搜索自动展开**：搜索文本非空时，含匹配模块的分类面板忽略折叠状态自动展开；清空搜索恢复原折叠状态。
- **悬停反馈**：`ClickGuiView.Host` 新增带默认实现的 `hasPointer/pointerX/pointerY`；`OverlayRenderer` 用画布坐标覆写。标题栏、折叠箭头、工具栏芯片、模块行、内联设置行、档案行悬停时提亮底色/描边/文字，旧预览宿主无需改动。
- **底部限幅**：面板 Y 坐标额外保留 `PANEL_BOTTOM_RESERVE = 48 px`，展开面板不再溢出 820×470 画布底部；配置载入同样受限。
- **测试**：`ClickGuiStateTest` 增加置顶顺序与复位恢复顺序；`ClickGuiInputTest` 增加拖动置顶后重叠命中、搜索自动展开折叠面板；原有拖动/折叠/滚动/持久化与全部模块测试通过，`check_all.py` PASS。

## 2027-01-01 接通 WTap 目标过滤（players_only / disable_while_chasing）

- **GameApi 目标谓词**：新增带默认实现的 `targetIsPlayer()`、`targetIsLiving()`、`targetHurtTime()`、`targetDistanceSq()`、`targetFacingPlayer(float fov)`；默认值保持旧测试桩与旧桥接兼容（`targetIsLiving` 默认 `true`，其余保守）。
- **WTap**：`onAttack` 在原有疾跑/前进/延迟/概率门控之前应用 Raven XD 目标判定——`players_only` 要求目标是玩家且 `hurtTime <= 3`；`disable_while_chasing` 在 `distanceSq > 1.0` 且目标未在 90° 内面向玩家时跳过；非 `players_only` 时非生物目标（含空挥）跳过。未新增 setting ID。
- **桥接**：`VanillaBridge`（`crosshairEntity()` + 运行时 `EntityPlayer`/`EntityLivingBase` 类型与 `posX/posZ/rotationYaw/hurtTime`）和 `CbBridge`（`currentTarget()` + `entityPlayerType`/`fHurtTime`/`fPosX/fPosZ/fYaw`）实现上述谓词；读取失败时回退为不拦截。
- **测试**：`WTapModuleTest` 新增 `playersOnlyRequiresHittablePlayerTarget` 与 `disableWhileChasingSkipsFarTargetsNotFacingPlayer`；`FakeGame` 补齐谓词字段；全模块测试、`check_all.py` 通过。

## 2026-12-31 ClickGUI 改为 Raven XD 式可拖动、可折叠浮窗面板

- **浮窗布局**：`ClickGuiView` 重写为独立分类面板 + 可拖动顶部工具栏。每个面板头部可拖动（按抓取偏移移动并限制在 820×470 画布内），点击头部左侧箭头或右键头部折叠/展开；默认按 `COMBAT → HUD` 顺序平铺，`R` 按钮一键复位全部位置。模块选中后在行内展开按键绑定与设置，不再依赖固定右侧设置栏。
- **交互**：左键模块行切换启停，右侧 `>` 箭头仅选中/取消；右键模块选中。设置行按类型内联渲染（开关、模式胶囊、滑块、按键捕获、颜色循环、文本输入），仅完整可见的行注册命中。滚轮按面板独立像素滚动；设置面板主体遮挡其后的其它面板，重叠时后绘制者优先。档案下拉最多显示 8 项并可滚动，点击外部只关闭下拉不穿透。
- **持久化与输入**：`ClickGuiState` 新增面板/工具栏位置、拖动状态与 `layoutToMap/loadLayout`；`OverlayRenderer` 把坐标写入 `<aac.home>/config.json` 的 `clickGuiLayout`（拖动后 600ms 防抖、关闭菜单立即保存，保留其它字段），拖动坐标从屏幕空间换算到画布空间，保证分数缩放下命中与绘制一致。
- **测试**：`ClickGuiStateTest` 新增位置限幅、拖动阈值/偏移、工具栏限幅、复位与 JSON 往返；`ClickGuiInputTest` 防重写覆盖分数缩放拖动/点击、头部拖动与折叠（箭头与右键）、面板重叠优先级、内联文本/按键/滑块/颜色、独立滚动、复位和配置持久化。`oob=0` Java2D 预览覆盖 300×170–1280×747 与中文/搜索/展开状态。

## 2026-12-30 补齐 CB ClickGUI 输入隔离与面板交互

- 保留两版 CB 的回焦钩子。菜单在 tick 入口和绘制前消费键鼠事件，清除残留按键，避免点击、滚轮和编辑键同时触发游戏操作。仅在鼠标被抓取时释放，避免 LWJGL 2 清空事件缓冲。
- 绑定 CB 当前界面与主菜单。聊天、背包等界面优先，关闭菜单时不抢其他界面或非活动窗口的焦点。关闭时仍按住的快捷键需松开后再按才会激活。
- 逐帧重建命中区域，修复折叠后旧行可点、浮层空白处点透和长列表越界。分类列、设置与档案按光标所在面板独立滚动，支持同一帧内的按下与释放、跨帧拖动以及键盘字符事件。
- 新增无窗口交互回归测试和无参回焦钩子测试。映射校验覆盖两版 `setIngameFocus` 常量、`unPressAllKeys` 和 `GuiMainMenu`。

## 2026-12-30 深化 SilentAura/AutoBlock 攻击间隔与连续交互节奏

- **SilentAura 攻击间隔**：新增 `AttackIntervalGate`，在模块 delay 基础上以 35% 概率追加 1 tick 抖动，避免完全周期化攻击；Vanilla/CB 的 `shouldAttack` 通过后在队列发送前应用该门控。
- **AutoBlock 连续交互**：新增 `AutoBlockPulseState`，INTERACT/DUAL 激活后安排 3 次、间隔 2 tick 的挥臂脉冲；`tickAutoBlockState` 在到期时通过 `PacketBurstQueue` 执行 `swing()`，模块不在交互模式/失效时清理状态；SWAP 槽位恢复逻辑保留。
- **测试**：新增 `AttackIntervalGateTest`（基础 delay/抖动/重置）与 `AutoBlockPulseStateTest`（脉冲节奏/失效清理）；全模块测试、映射校验、`check_all.py`、打包通过。

## 2026-12-30 补齐 MLG 90° 非前进分支与 SilentAura/AutoBlock 多包队列

- **MLG**：`MLGModule.nextAimPitch(boolean straightForward)` 增加 RavenXD 非前进分支：LEGIT + `silent_aim` 且非直线前进时返回 90°；直线前进时保持 81–84° 随机；STATIC 仍固定 `aim_pitch`。Vanilla/CB 传入 `forwardKeyDown && !backKeyDown`。
- **SilentAura 同 tick 队列**：新增 `PacketBurstQueue`，`applySilentAura` 通过队列依次执行 `C05 look packet → mAttackEntity(C02)`，保证同 tick 发包顺序并可测试。
- **AutoBlock 状态机队列**：Vanilla/CB `applyAutoBlockDecision` 使用 `autoBlockBurst` 依次执行 `SWAP 切槽 → rightClick → INTERACT/DUAL swing`；SWAP 槽位恢复继续由 tick 状态机维护。
- **测试**：新增 `PacketBurstQueueTest`（顺序/延迟/清理）；`MovementSettingsExtensionTest` 增加非前进 90° 与前进 81–84° 断言；全模块测试、映射校验、`check_all.py`、打包通过。

## 2026-12-30 补齐 MLG 81-84 随机静默瞄准与 AutoBlock 状态收尾

- **MLG 81–84 区间**：`MLGModule.nextAimPitch` 在 LEGIT + `silent_aim` 时采样 RavenXD 的 `81–84°` 专用 pitch 区间；非静默 LEGIT 仍在 `aim_pitch ± 3` 随机，STATIC 固定配置值。
- **MLG packet 级静默瞄准**：`silent_aim` 开启时 Vanilla/CB 不再修改客户端 pitch，改为在落水前发送 `C05PacketPlayerLook(yaw, aimPitch, onGround)`，客户端视角保持不变；非静默路径写入 pitch 并按 LEGIT/STATIC 规则恢复。
- **AutoBlock 状态机**：`INTERACT/DUAL` 在格挡后追加挥臂；`SWAP` 记录切换前槽位与 10 tick 保护期，在 `applyAutoBlock` tick 中到期恢复槽位并清理状态；Vanilla/CB 对称实现。
- **测试**：`MovementSettingsExtensionTest` 新增 LEGIT `silent_aim` 81–84 与非静默 `aim_pitch ± 3` 断言；`CbBridgeMlgTest` 新增 `silent_aim` 不改本地 pitch 的桥接测试；全模块测试、映射校验、`check_all.py`、打包通过。

## 2026-12-30 对齐 MLG mode/随机静默瞄准与 FastBreak break_damage

- **MLG**：`MLGModule` 新增 `staticMode()` 与 `nextAimPitch()`；LEGIT 在 `aim_pitch ± 3` 区间随机采样并始终恢复相机，STATIC 使用固定 `aim_pitch` 且只在 `restore_rotation/silent_aim` 开启时恢复。Vanilla/CB `useWaterBucket`/`applyMLG` 改用 `nextAimPitch` 与对应恢复规则。
- **FastBreak**：`break_damage` 语义改为进度写入：`blockHitDelay` 清零后若 `curBlockDamageMP` 在 (0, breakDamage) 区间则提升到 `break_damage`；CB 新增映射 `PlayerControllerMP.curBlockDamageMP` 并同步 `CbNames.fieldCurBlockDamage`。
- **测试**：`MovementSettingsExtensionTest` 新增 MLG 随机/固定 pitch 与 mode 断言；`CbBridgeMlgTest` 验证 LEGIT pitch 恢复与 STATIC 固定/不恢复；`CbBridgeFastPlaceBreakTest` 验证 break_damage 推进 `curBlockDamageMP`；全模块测试、映射校验、`check_all.py`、打包通过。

## 2026-12-30 吸收 RavenXD SilentAura 服务端旋转包注入与 AutoBlock 多模式

- **SilentAura 静默旋转**：新增 `SilentRotationPacket`，在 SILENT 模式下攻击前构造并发送 `C05PacketPlayerLook`（`aimRotation` 计算出的 yaw/pitch/onGround），客户端视角不改变；VISIBLE 模式仍走本地旋转。Vanilla 通过 `C03PacketPlayer$C05PacketPlayerLook`，CB 通过新增映射 `C03PacketPlayer`/`C05PacketPlayerLook`。
- **发包顺序**：静默旋转包在 `mAttackEntity` 之前发送，保持 swing→server-rotation→C02 attack 的隐蔽顺序。
- **AutoBlock 多模式**：`AutoBlockModule.mode` 扩展为 `LEGIT/STATIC/INTERACT/SWAP/DUAL`；SWAP 自动查找并切换到剑槽，INTERACT/DUAL 触发额外 swing，DUAL 允许 useKeyDown 时触发；Vanilla/CB 的 `applyAutoBlock` 与 SilentAura 联动路径共用 `applyAutoBlockDecision`。
- **测试**：新增 `SilentRotationPacketTest`、`AutoBlockModuleTest` 多模式/DUAL 门控；扩展 `RemainingFeatureMappingTest`（三命名空间 C03/C05 解析）、`SilentAuraBridgeTest`（Vanilla/CB SWAP 切剑槽与格挡）；全模块测试、映射校验、`check_all.py`、打包通过。

## 2026-12-30 接通 Scaffold/FastPlace/FastBreak/MLG/AntiAFK 桥接设置

- **Scaffold**：新增核心访问器；Vanilla/CB 接通 `rotation`（STATIC 写 pitch）、`tower`/`mode` 门控、`auto_switch`（关闭时要求当前槽为方块）、`swing` 显式挥臂、`timer` 乘入 Timer 速度；BlockIn 也遵守 `auto_switch`。
- **FastPlace**：Vanilla/CB 新增共享 `fastPlaceAllows` 与计时器，接通 `item_filter`、`apply_to`（BLOCKS/PROJECTILES/BOTH）、`blocks_only`、`pitch_check`、`only_while_holding`、`min_hold_time`、`start_delay`、`delay/chance`。
- **FastBreak**：接通 `only_while_mining`、`only_while_holding`、`tool_filter`、`block_filter`（CB 新增目标方块 id 查询）、`start_delay` 与 `break_damage`（<1 时清零 blockHitDelay）。
- **MLG**：`auto_switch` 控制是否自动换水桶槽；`aim_pitch` 写入并在 `silent_aim/restore_rotation` 时恢复；`pickup_water` 触发落地后右键拾水并保留空桶槽。
- **AntiAFK**：桥接改为 `nextYaw + nextPitch`、`swap_slot` 循环切槽、`move` 一 tick 前进键脉冲；interval/max/chance 继续由 `shouldAct` 管理。
- **测试**：新增/更新 `CbBridgeBlockPlaceTest`（auto_switch/tower）、`CbBridgeMlgTest`/`VanillaBridgeActionTest`（auto_switch 门控）、`CbBridgeFastPlaceBreakTest`（min_hold_time/start_delay 时钟门控）；全模块测试、映射校验、`check_all.py`、打包均通过。

## 2026-12-30 吸收 RavenXD SilentAura 目标过滤随机步进与自动格挡

- **目标过滤**：`SilentAuraModule.isTargetEligible` 统一检查启用/世界/playersOnly/血量上下限；Vanilla/CB 在 `SilentAuraModel.pick` 前预过滤候选，避免最近但不合格目标阻断其他可攻击目标。
- **随机旋转步进**：新增 `SilentAuraModule.aimRotation`，在目标点加入高斯抖动（水平 ±0.12、竖直 ±0.45），每次攻击按随机最大步长 7–16° 与 0.45–0.80 比例移动，再叠加小幅 yaw/pitch 抖动并经过鼠标灵敏度网格量化；VISIBLE 模式使用该步进而非瞬间吸附。
- **自动格挡**：Vanilla/CB `applySilentAura` 命中后以选中目标距离调用 `AutoBlockModule.shouldBlock`，满足条件时执行 `rightClick()`（保持自动格挡模块门控/概率/延迟）。
- **发包时序**：保留模块 `swing` 设置先于 bridge `mAttackEntity` 执行，移除 Vanilla 攻击后无条件重复 `mSwingItem`，避免双挥臂包。
- **测试**：更新旧 VISIBLE 断言为有界随机步进；新增 `isTargetEligible`、`aimRotation` 有界/确定性/灵敏度量化、`swing` 触发用例及 `SilentAuraBridgeTest`（Vanilla/CB 自动格挡联动）。

## 2026-12-30 吸收 RavenXD NoSlow NCP/INTERACT 与 slow_amount 写入

- **核心**：`NoSlowModule.mode` 新增 `NCP` 与 `INTERACT` 选项（复用 mode 设置，不新增 setting ID/i18n 键）；新增 `slowdownFactor`（`(100-slow_amount)/100`，受物品分类、moving-only、sneak 门控）、`shouldSendNcp`、`shouldInterceptInteract`。
- **减速写入**：新增 `MovementInputFromOptions#updatePlayerMoveState()V` RETURN 钩子（Vanilla/Forge/Lunar/CB）；钩子中按 `factor / 0.2` 预补偿原版物品使用减速，使客户端最终移动系数等于配置的 `slow_amount`。
- **NCP 模式**：每 tick 通过 `NoSlowPacketTool` 构造并发送 `C07PacketPlayerDigging(RELEASE_USE_ITEM)` 与空 `C08PacketPlayerBlockPlacement`（direction 255、空 stack、-1/-1/-1），与 RavenXD 的 NCP refresh 一致。
- **INTERACT 模式**：`cancelPacketSend` 拦截 C08 use-item 包；当准星命中方块时发送指向该方块与面的真实 C08 放置包并取消原 use-item 包；未命中方块时放行。
- **桥接/映射**：`VanillaBridge`/`CbBridge` 接入 `onMoveInput`、NCP 发包与 INTERACT 拦截；CB 映射新增 `MovementInputFromOptions`、`updatePlayerMoveState`、`C07PacketPlayerDigging`、`C08PacketPlayerBlockPlacement` 并同步 `CbNames`。
- **测试**：`NoSlowModuleTest` 增加模式/减速因子/门控用例；新增 `NoSlowPacketToolTest` 与 `NoSlowBridgeTest`（Vanilla/CB 移动输入缩放与 INTERACT 拦截）；`AgentCoreTest` 扩展 movementInput 钩子目标断言。

## 2026-12-30 吸收 RavenXD WTap silent 发包重置

- **核心**：`WTapModule.mode` 新增 `SILENT` 选项（复用现有 mode 设置，不新增 setting ID/i18n 键）；`onTick` 在复位点设置 `silentReset` 标志而不调用 `setSprinting(false)`，由桥接 `consumeSilentReset()` 消费，仍受 `chance`、`reset_delay`、`delay_between_reset` 与 sprint/forward 门控约束。
- **包级隐蔽**：新增 `WtapSilentPacket`：清空 `EntityPlayerSP.serverSprintState` 让原版生成 START_SPRINTING，在 `NetworkManager.sendPacket` 钩子入口把该 C0B 包 action 重写为 STOP_SPRINTING，下一 tick 再清 `serverSprintState` 由原版自然发送 START_SPRINTING；客户端始终 `isSprinting=true`，不产生疾跑视觉抖动，服务端仍收到标准 STOP→START 序列。
- **桥接**：`VanillaBridge` 与 `CbBridge` 在 `onPacketSend` 接入重写，并在 tick 中消费 `WTapModule` 静默请求；CB 映射新增 `C0BPacketEntityAction` 与 `EntityPlayerSP.serverSprintState` 两行并同步 `CbNames`。
- **测试**：`WTapModuleTest` 新增 SILENT 不翻转客户端疾跑与 chance/reset_delay 门控用例；新增 `WtapSilentPacketTest` 与 `WtapSilentBridgeTest`（Vanilla/CB `onPacketSend` 拦截重写）；`RemainingFeatureMappingTest` 增加三命名空间解析校验。

## 2026-12-30 吸收 RavenXD Reach 真实射线扩展

- **核心**：`ReachModule.rayReach` 复用 min/max/概率与 sprint/moving/weapon 门控采样扩展距离；保留 `canReach` 作为自动点击附加门控。
- **桥接**：Vanilla/Forge/Lunar/CB 均新增 `EntityRenderer#getMouseOver(float)` BEFORE_RETURN 钩子；新增 `ReachTrace` 射线-AABB 相交并覆写 `objectMouseOver` / CB `objectHitResult`（Vanilla 同时更新 `pointedEntity`），非 `through_walls` 时遇到方块命中不覆盖。
- **映射**：CB 映射新增 `getMouseOver` 与 `Entity.width` 行，并同步 `CbNames.fieldWidth`；`verify_cb_mapping.py` 增加 `width` 角色校验。
- **测试**：新增 `ReachTraceTest` 与 `ReachModuleTest.rayReachHonorsConditionsAndSamplesLegitRange`，扩展 `AgentCoreTest` 覆盖 Vanilla/Forge/Lunar/CB 钩子目标。

## 2026-12-30 吸收 RavenXD Velocity CANCEL/REVERSE/JUMP 模式

- **模式**：`VelocityModule` 新增 `CANCEL`（清零击退）、`REVERSE`（反转水平击退）、`JUMP`（调用跳跃并清零垂直击退）模式，保留 `LEGIT`/`STATIC` 与既有竖直/水平缩放逻辑。
- **隐蔽性**：`JUMP` 模式复用 `jump_chance`/`jump_cooldown` 控制跳跃概率与冷却；`only_while_targeting` 已在 Vanilla/CB 桥接门控。
- **测试**：新增 `VelocityStealthModesTest` 覆盖三种模式对 motion 的变换与 `shouldModify` 行为；全模块测试与 `check_all.py` 通过；重新打包 `dist/AacInjector/`。

## 2026-12-30 吸收 RavenXD 旋转灵敏度量化与 AutoClicker 慢速相位

- **旋转**：`RotationUtil` 新增 `fixYaw/fixPitch/fixSensitivity`，按 Minecraft `mouseSensitivity` 网格量化旋转；`GameApi.mouseSensitivity()` 默认 `-1`（测试桩不量化），`VanillaBridge` 与 `CbBridge` 读取实际 `GameSettings.mouseSensitivity`；`AimAssistModule` 平滑/吸附旋转与 `SilentAuraModule` 可见旋转使用量化。新增 CB 映射 `mouseSensitivity` 字段。
- **AutoClicker**：HUMAN+burst 模式加入 RavenXD 风格的 0.7-2.2s 慢速相位（约 80% 触发、1.1-1.25x）与 50-90ms 额外延迟（约 75% 触发）；LINEAR 模式保持原有确定性。
- **测试**：`RotationUtilTest` 覆盖灵敏度网格与未知灵敏度回退；`AutoClickerModuleTest` 调整 HUMAN 模式点击区间以容纳慢速相位；全模块 Gradle、`verify_cb_mapping.py`（212 行 / 65 类 / 147 成员）、`check_all.py`、重新打包均通过。

## 2026-12-30 RavenXD 隐蔽性对照审计与 Velocity 目标门控修复

- **对照**：新增 `docs/RAVENXD_STEALTH_ALIGNMENT.md`，按 RavenXD 参考源逐类对照 AAX 功能实现与隐蔽性差距，列出优先级（旋转灵敏度/GCD、Reach 真实射线、KillAura/SilentAura、AutoClicker 慢速相位、Velocity/WTap/NoSlow 包级、Scaffold/FastPlace/MLG/AntiAFK 设置接通等）。
- **修复**：`VanillaBridge.applyVelocity()` 补上 `only_while_targeting` 门控（`crosshairEntity() == null` 时不改 motion），与 `CbBridge` 对齐。

## 2026-12-30 接入 CB freecam / freelook / rearview 相机路径

- **问题**：`CbBridge` 未实现相机实体与 `renderViewEntity` 切换，CB 上 `freecam`、`freelook`（及 `rearview`）无视觉效果。
- **修复**：新增 CB 映射 `EntityOtherPlayerMP` 类、`Minecraft.renderViewEntity` 字段，以及 Entity 的 `prevPosX/Y/Z`、`prevRotationYaw/Pitch` 字段；`CbBridge` 绑定相机实体构造器与姿态字段，tick 及 worldRender 中调用 `updateCameraFeatures()`：支持 freecam 移动与按键冻结、freelook 视角累计与还原、rearview 偏移，并通过 `renderViewEntity` 安装相机、tick 开始时恢复玩家视图。
- **测试**：新增 `CbBridgeCameraTest`，覆盖 freecam 相机姿态/renderViewEntity 切换与恢复、freelook 临时视角与玩家旋转还原；`verify_cb_mapping.py` 211 行（65 类 / 146 成员）通过；全模块测试与 `check_all.py` 通过；重新打包 `dist/AacInjector/`。

## 2026-12-30 接入 CB cape 纹理覆盖路径

- **问题**：`CbBridge` 未接入 `cape` 模块，CB 上自定义披风/保留原披风/关闭恢复均无效果。
- **修复**：新增 CB 映射 `ResourceLocation`、`DynamicTexture`、`TextureManager` 类，`NetworkPlayerInfo.locationCape` 字段，`Minecraft.getTextureManager` 与 `TextureManager.loadTexture` 方法；`CbBridge` 通过现有 `playerInfoMap` + UUID 结构定位本地 NetworkPlayerInfo，在 tick 中 `applyCape()` 应用缓存纹理/下载纹理、保留原披风并在关闭/离世界时恢复原值。
- **测试**：新增 `CbBridgeCapeTest`，验证缓存纹理写入 `locationCape` 与关闭模块恢复原值；`verify_cb_mapping.py` 204 行（64 类 / 140 成员）通过；全模块测试与 `check_all.py` 通过；重新打包 `dist/AacInjector/`。

## 2026-12-30 合入 Astra 注入器进度条微调（t-810）

- **来源**：Astra `t-810` 在隔离副本中完成的桌面工具 UI 精修（18 轮 qualified）。
- **改动**：`ui/injector/AacInjectorUi.cpp` 的进度条在填充区增加柔和移动高光（`sheen`），保持填充宽度严格对应百分比，其余 UI 与全部 CLI/自动化契约保持不变。
- **验证**：`native_inject.py --package` 编译打包成功；`check_all.py` PASS。

## 2026-12-30 接入 CB chest_stealer 路径

- **问题**：`CbBridge` 未接入 `chest_stealer`，CB 上打开箱子时不会自动拿取物品。
- **修复**：tick 中新增 `applyChestStealer()`：通过结构扫描找到 `GuiChest`/容器 screen 持有的 Container，读取 container 的 slots 列表与 Slot 的 `getStack` 方法，按 Slot 引用是否为玩家 inventory 区分箱子槽位与玩家槽位；按 `ChestStealerModule.nextSlot` 选择目标并用 `mWindowClick` 执行 shift-click（mode 1）。新增 `screenContainer`、`containerSlots`、`slotStackMethod`、`slotReferences` 辅助。
- **测试**：新增 `CbBridgeChestStealerTest`，验证只对箱子槽位执行 shift-click、windowId 与槽位号正确；全模块测试与 `check_all.py` 通过；重新打包 `dist/AacInjector/`。

## 2026-12-30 合入 Astra ClickGUI 视觉精修（t-809）

- **来源**：Astra `t-809` 在隔离副本中对当前 Vape 风格 `ClickGuiView` 做的视觉精修（24 轮完成）。
- **改动**：重做深蓝/午夜配色与 emerald->cyan->violet 品牌渐变，新增画布外框/内阴影、动态品牌强调线（`motionPulse` + `accentLine`）、搜索光标脉冲、选中/激活/监听状态层次；保留全部 18 个 `HIT_*` 常量、`Host` 契约与 `addHit` 语义。
- **验证**：Java2D 预览 11 个状态/尺寸全部渲染成功且 `oob=0`；`ui/clickgui/reference/current_vape.png` 已更新；全模块 Gradle 测试与 `check_all.py` 通过；`dist/AacInjector/` 重新打包。

## 2026-12-30 接入 CB scaffold / block_in 放置路径

- **问题**：`CbBridge` 未接入 `scaffold` 与 `block_in`，CB 上这两个模块完全没有放置动作。
- **修复**：`CbBridge` 通过运行时枚举结构识别 `MovingObjectPosition` 的朝向字段（UP/DOWN 枚举），计算点击方块面的目标放置坐标；tick 中新增 `applyBlockPlace(active)`：按 `scaffold` 的脚下/扩展偏移与 `block_in` 的环绕偏移校验目标位置，调用模块 `shouldPlace`，查找快捷栏 `ItemBlock` 槽位并右键放置。新增 `matchesOffset` 与快捷栏方块槽位扫描。
- **测试**：新增 `CbBridgeBlockPlaceTest`，覆盖 scaffold 脚下放置与 block_in 侧方放置、槽位切换与右键触发；全模块测试与 `check_all.py` 通过；重新打包 `dist/AacInjector/`。

## 2026-12-30 接入 CB MLG 模块路径

- **问题**：`CbBridge` 未调用 `MLGModule`，也没有水桶切换/放置逻辑，CB 上 `mlg` 模块完全无效果。
- **修复**：`CbBridge` tick 中新增 `applyMLG(active)`：检查下落状态、`min_fall`、速度与目标方块在脚下；在快捷栏查找水桶（id 326），调用 `shouldMLG` 后临时切换槽位并 `rightClick()` 放置水，随后恢复原槽位。
- **测试**：新增 `CbBridgeMlgTest`，覆盖切换水桶、触发右键、清零右键延迟与恢复原槽位；全模块测试与 `check_all.py` 通过；重新打包 `dist/AacInjector/`。

## 2026-12-30 接入 CB timer 模块路径

- **问题**：`CbBridge` 未映射/绑定 `Minecraft.timer` 与 `Timer.timerSpeed`，`timer` 模块在 CB 上无任何效果。
- **修复**：新增 CB 映射 `Timer` 类（旧 `IlllIlIIllIIlIIlIIlIIIlIl` / 新 `IlllIlIlllllllIIlIIlIlIIl`）、`Minecraft.timer` 字段与 `Timer.timerSpeed` 字段；`CbBridge` 绑定字段，在 `applyWorldTweaks()` 中按 `TimerModule` 的启用状态与 `speedMultiplier()` 写入速度倍率，关闭时恢复 1.0。
- **测试**：新增 `CbBridgeTimerTest`，覆盖 STATIC 2.0 生效与关闭恢复 1.0；`verify_cb_mapping.py` 198 行（61 类 / 137 成员）通过；全模块测试与 `check_all.py` 通过；重新打包 `dist/AacInjector/`。

## 2026-12-30 修复 CB anti_debuff HUD 过滤缺失

- **问题**：默认档案启用 `anti_debuff` 与 `potion_status`，但 `CbBridge.fillPotions()` 未应用 `AntiDebuffModule` 的 HIDE 过滤，CB 上负面药水仍显示在 HUD。
- **修复**：`CbBridge.fillPotions()` 读取玩家 activePotionsMap 时按 `anti_debuff` 的 HIDE 模式与 `shouldHide(name, isPositive)` 过滤；补充与 VanillaBridge 一致的负面效果分类，保持不修改玩家原始药水 map。
- **测试**：新增 `CbBridgePotionHudTest`，覆盖 HIDE 隐藏 Slowness、保留 Strength/Speed，以及关闭模块后恢复显示；全模块测试与 `check_all.py` 通过；重新打包 `dist/AacInjector/`。

## 2026-12-30 补齐 CB fast_place / fastbreak 并清除原版点击延迟

- **问题**：`CbBridge` 未绑定 `Minecraft.leftClickCounter` / `rightClickDelayTimer` 与 `PlayerControllerMP.blockHitDelay`，`leftClick()`/`rightClick()` 调用原版点击方法前也未清零计数器。CB 上自动点击可能被原版 10 tick 计数器压制，`fast_place`/`fastbreak` 完全未接入。
- **修复**：新增 CB 映射 `leftClickCounter`、`rightClickDelayTimer`、`blockHitDelay`（旧/新字段均已核对）；`CbBridge` 绑定三个字段，`leftClick()` 前置零 `leftClickCounter`，`rightClick()` 前置零 `rightClickDelayTimer` 并记录 `lastRightClickTick`；tick 中接入 `applyBlockDelays()`，按 `fast_place` / `fastbreak` 配置清零右键/挖掘延迟。
- **测试**：新增 `CbBridgeFastPlaceBreakTest`，覆盖 fast_place/fastbreak 延迟清零与左右键清零原版计数器；`verify_cb_mapping.py` 195 行（60 类 / 135 成员）通过；全模块测试与 `check_all.py` 通过；重新打包 `dist/AacInjector/`。

## 2026-12-30 补齐 CB GameApi 缺失项 holdingBlock/breakingBlock/containerOpen

- **问题**：`CbBridge` 实现了 `GameApi`，但缺少 `holdingBlock()`、`breakingBlock()`、`containerOpen()` 三个覆写，落到接口默认 `false`。CB 上 `right_clicker` 的 `blocks_only` 永远认为没拿方块、`auto_clicker` 的 `break_blocks=false` 无法在挖方块时暂停、`right_clicker` 在打开容器/背包时不会切到 `inventory_cps`。
- **修复**：新增 CB 映射 `ItemBlock`（旧 `IllllllIllIIIIlIIIllIlIIl` / 新 `IlIIllIlIllIIllIlIIllIlII`）与 `PlayerControllerMP.isHittingBlock`（旧 `IlIIIllIlIlIlllIlIlIIllII` / 新 `IlIllIllIlIIlIIIIIlIllIll`，Z）；`CbBridge` 绑定 `blockItemClass` / `fIsHittingBlock` 并实现三个 GameApi 覆写：按选中快捷栏物品是否 `ItemBlock` 且数量 > 0 判定 `holdingBlock`，读取控制器 `isHittingBlock`，通过当前 screen 是否持有 `openContainer` 判定 `containerOpen`。
- **测试**：新增 `CbBridgeGameApiTest` 覆盖上述三项；`verify_cb_mapping.py` 192 行（60 类 / 132 成员）通过；全模块测试与 `check_all.py` 通过；重新打包 `dist/AacInjector/`。

## 2026-12-30 修复 CB fullbright 缺失路径

- **问题**：CB 默认档案启用了 `fullbright`，但 `CbBridge` 没有绑定 `GameSettings.gammaSetting` 也没有应用亮度逻辑，导致开启后无效果。
- **修复**：从旧/新 CB GameSettings 反查 `gammaSetting` 字段（旧 `IllIlIlIIIIlllIlllIlIllIl` / 新 `IlIlIlIlIllIlIIlllIllIIlI`，对应 vanilla `aJ`），加入 `cb_2026_12_3.tsv` 与 `CbNames.fieldGammaSetting`；`CbBridge` 绑定该字段并在 tick 中应用 `FullbrightModule` 的 GAMMA/NIGHT_VISION、smooth 过渡与关闭恢复原亮度逻辑。
- **测试**：新增 `CbBridgeFullbrightTest`，覆盖启用写入 gamma、关闭恢复原值、再次启用；`verify_cb_mapping.py` 190 行（59 类 / 131 成员）通过；全模块测试与 `check_all.py` PASS；`dist/AacInjector/` 重新打包。

## 2026-12-30 修复 CB ClickGUI 左键后焦点/光标被游戏抢回

- **根因**：CB `Minecraft.runTick()` 在 `currentScreen == null && !inGameHasFocus && Mouse.getEventButtonState()` 时会调用 `setIngameFocus()`，重新 `grabMouseCursor()` 并把 `inGameHasFocus=true`；因此首次左键点击 ClickGUI 后光标消失、视角恢复跟随鼠标。
- **修复**：
  - 新增 `focusCancel` 钩子：`BytecodePatcher` 支持无参 void 取消函数（`HookSpec.cancelFocus`），`HookPlan.cheatbreaker1889()` 对旧/新 CB 构建的 `Minecraft.setIngameFocus()` 挂钩，属性 `aac.focus` 由 `CoreBridge` 安装为 `OverlayRenderer.menuOpen`；ClickGUI 打开时直接跳过 `setIngameFocus()`。
  - `OverlayRenderer.pollInput()` 在菜单打开期间每帧执行 `keepMenuFocus()`：强制 `inGameHasFocus=false` 并 `Mouse.setGrabbed(false)`。
  - 映射表新增 `setIngameFocus` 行，`verify_cb_mapping.py` 187 行（58 类 / 129 成员）通过。
- **验证**：Gradle 全模块测试 + shadowJar、`check_all.py`、`native_inject.py --package` 通过；离线 CB 原生注入日志显示 Minecraft 类 `3 hook spec(s)`、7/7 类 retransform OK、`[AAC] started=true ticks=99`。

## 2026-12-30 ClickGUI Vape V4 风格重写 + CB 菜单鼠标视角修复 + 交互补齐

- **CB 打开 ClickGUI 时视角/准星仍随鼠标转动**：`OverlayRenderer.bindCheatBreaker()` 之前未绑定 `fInGameHasFocus`，`setOpen()` 写不到 CB 的焦点字段；现按 `CbNames.fieldInGameHasFocus` 绑定，并在 `CbBridge.tick()` 的 `menuOpen` 分支每 tick 强制 `inGameHasFocus=false`，同时继续释放潜行/使用键；打开时释放鼠标抓取，关闭时恢复。
- **ClickGUI 彻底重写为 Vape V4 风格**：`ClickGuiView` 改为深色浮动面板布局——左侧固定侧栏（AAC 品牌、搜索框、6 分类开关、Profile 下拉、HUD/语言/MENU 键按钮），右侧 6 个分类模块列（自适应高度、启用高亮、键位徽章、独立的设置展开按钮 `>`），选中模块在右侧显示浮动设置面板；`ui/clickgui/reference/current_vape.png` 为 1280×747 Java2D 预览，命中区域 `oob=0`。
- **交互补齐**：
  - Profile 从“只循环单档案导致 default 点了没反应”改为可下拉列表切换、显示当前档案并支持 `+ New Profile`（`RootState.createProfile`）。
  - 分类栏点击可折叠/展开对应分类列；搜索跨列过滤；语言、HUD 编辑器、菜单键胶囊仍可用。
  - 设置面板支持 BOOL/MODE/NUMBER 拖条，并新增 COLOR 点击轮换调色板、KEY 键位捕获、TEXT 输入编辑（`HIT_COLOR/HIT_TEXT/HIT_SETTING_KEY/HIT_EXPAND` 新命中类型，原 `HIT_*` 0..10 值不变）。
  - 点击模块行切换开关并选中设置；点击 `>` 仅展开/收起设置不切换模块；右键设置可重置，右键模块可选中。
- **验证**：Gradle 全模块测试 + shadowJar PASS；`verify_cb_mapping.py` 186 行 PASS；`check_all.py` PASS（99 modules / 740 keys / 435 setting IDs）；`native_inject.py --package` 重新打包并离线 CB 冷启动原生注入验证 `7/7 retransform OK`、`[AAC] started=true ticks=99`；`ClickGuiStateTest` 新增 Vape 状态/编辑/重置测试。

## 2026-12-30 修复 CB 原生热注入后 ClickGUI 不响应

- **根因**：原生 JVMTI 把 7 个已加载 CB 目标类一次性 `RetransformClasses`；其中 `RenderManager`/`doRenderEntity` 的 BEFORE_RETURN 注入落在被 ProGuard 剥离 locals 的返回汇合 frame 上，校验报 `JVMTI_ERROR_FAILS_VERIFICATION (62)`，整批回滚，导致 Minecraft tick/render 实际未打上 hook（统计 `started=false mc=null`），所以注入后按菜单键无反应。
- **修复**：
  - `aac_inject.cpp` 改为逐类 `RetransformClasses(1)` 并逐类记录 OK/error，避免单个类校验失败阻塞 Minecraft 核心 hook；全部失败才返回错误码。
  - `BytecodePatcher` 对含 BEFORE_RETURN hook 的方法缓冲 StackMap frame；返回点 `F_FULL` frame 缺失参数 locals 时自动补回方法参数类型，再插入 return hook，修复 `RenderManager.doRenderEntity` 的字节码校验。
  - 新增 `AgentCoreTest.beforeReturnHookRestoresStrippedArgumentLocalsInFullFrame` 回归测试。
- **验证**：离线 CB 2026.12.3 冷启动后原生注入 7/7 目标类 `RetransformClasses` 全部 OK，`[AAC] started=true ticks` 增长，`root started`/`cb bridge installed`/`cb overlay ready` 写入 `aac.log`；Gradle 全模块测试、`check_all.py`、`native_inject.py --package` 全部通过。

## 2026-12-30 ClickGUI 菜单键默认 `~` 且可配置

- **默认菜单键改为 `~`**：`MenuKeyConfig.DEFAULT_KEY = 41`（LWJGL `Keyboard.KEY_GRAVE`，波浪号/反引号），不再硬编码 `Home`；`OverlayRenderer` 从 `RootState.menuKey()` 读取当前菜单键，宏/模块/FreeCam/FreeLook/Rearview 输入跳过当前菜单键与 `Esc`，`HOME` 可作为普通模块键。
- **ClickGUI 内改键**：底部状态栏新增可点击 `MENU: ~` 胶囊（`HIT_MENUKEY = 11`，保留原 `HIT_*` 0..10 契约）；左键进入监听后按任意键盘键保存，`Delete`/右键恢复默认，`Esc` 取消。监听/搜索/改键期间不会误触发菜单开关。
- **持久化**：配置写入 `~/.aac/config.json` 的 `menuKey` 字段，保留其它 JSON 字段，非法/越界值回退默认；增删改键测试在 `MenuKeyConfigTest`、`KeyNamesTest`、`ClickGuiStateTest`。
- **同步**：注入器成功/状态文案与 `使用说明.txt`、README/docs/FAQ/KEYBINDS/GUI/EXAMPLES/UPGRADING/BRIDGE 等文档更新为 `~` 并说明改键方式；`en_us.json`/`zh_cn.json` 仍各 740 键。
- **验证**：Gradle 全模块测试 + `:aac-agent:shadowJar` PASS；`verify_cb_mapping.py` 186 行 PASS；`check_all.py` PASS；`python tools/native_inject.py --package` 重新打包 `dist/AacInjector/`。

## 2026-12-30 模块参数对齐 RavenXD / LiquidBounce（参数扩充）

- **全模块参数扩充**：99 个注册模块 + 未注册 `MisplaceModule` 全部按 RavenXD / LiquidBounce 参考模块补足可调参数；setting 调用从约 397 提升到 **1032**，覆盖 **435 个不同 setting ID**（原 136），每个模块最少 5 个参数（`freelook`）、最多 16 个（`text_gui`）。
- **分组实现**：Combat（18 模块：瞄准目标过滤/穿墙/隐身/队伍、点击器 block-hit/burst/chance、Velocity 跳跃/受伤窗口、Backtrack 插值/暂停、AntiBot 检查项、SilentAura rotation/health/click-only 等）；Movement（16：Sprint 暂停条件、Strafe 自适应/地面空中强度、FakeLag 包上限/脉冲、BlockIn 顺序/旋转、NoSlow 物品分类、SafeWalk/Blink/MLG 等）；Render（25：ESP 颜色模式/远色/淡出/上限/过滤/显示项、Chams/Xray/BlockOverlay/ClearWater/InventoryBlur/HitColor、FreeCam/FreeLook/Rearview、Nametags/Trajectories/Cape/Projectiles 等）；Inventory+World（23：护甲/工具/消耗品/Refill/InventoryManager/ChestStealer、ChatSpammer/FastPlace/FastBreak/Time/Weather/AutoRespawn/AutoReconnect/Panic 等）；HUD（18：各 HUD 控件 anchor/offset/scale/color/background/shadow/font 与 Potion/Armor/Target/TextGui/Scoreboard/ChatFilter/NameProtect/Friends/Macros/NoClickDelay 等）。
- **i18n**：合并五组片段，`en_us.json` / `zh_cn.json` 各从 441 增至 **740** 个顶层键（新增 299 个 setting 标签，中英键集合一致）；`check_i18n.py` 0 缺失。
- **测试**：新增 `CombatSettingsExpansionTest`、`MovementSettingsExtensionTest`、`RenderSettingsExpansionTest`、`InventoryWorldSettingsExpansionTest`、`HudSettingsExpansionTest` 等；Gradle 全模块测试 + `:aac-agent:shadowJar` PASS；`check_all.py` PASS。
- **Injector 精修 / CB 174 行 / Design System**：已按 Astra `REVIEW.md` 完成 Injector P0/P1 精修并重新打包；CB 剩余 Item/Storage/Projectiles/Scoreboard 与 `CENSOR` 映射闭环（174 行）；Astra `t-789` 设计系统交付物复制到 `ui/design-system/`；归属记录见 `docs/UI_REFACTOR_2026_12_30.md`。

## 2026-12-30 功能闭环 + UI 大改（Astra 概念 + ClickGUI 重构）

- **Injector UI 重构**：按 Astra 隔离目录产出的 7 张概念图将 `ui/injector/AacInjectorUi.cpp` 改为 520×578 紧凑 AAC 卡片：程序化极光/山脉/松林、AAC logo 与字标、真实客户端立方体选择行（CheatBreaker/Lunar/Minecraft/Forge/OptiFine）、滚动条、AAC 渐变主按钮、聚焦注入进度/成功/错误/空状态；保留真实进程识别、注入线程、焦点返回与 `--list-out`/`--inject` CLI 契约。`dist/AacInjector/` 重新打包（`AacInjector.exe` 937,669 bytes、`aac_inject.dll` 748,685 bytes、`aac-agent.jar` 2,667,804 bytes）。
- **ClickGUI 重构**：采用 Astra 在 `E:\personal\Temp\opencode\aac-ui-astra` 隔离目录重写的 `ClickGuiView.java`：持久左侧分类栏 + 单列模块列表 + 右侧设置检查器、AAC 品牌头和矢量图标、分组设置控件、小屏紧凑布局；保留 `Host`/`render`/`HIT_*` 契约，Java2D 多分辨率预览 `oob=0/collisions=0`，Java 0 非 ASCII。
- **原 13 项待接线模块全部补齐**：`projectiles`（2D/3D）、`scoreboard` HUD、`macros` 键位/聊天展开、`auto_totem`、`inventory_manager`、`block_overlay` 3D、`inventory_blur`（framebuffer 近似模糊/暗化回退）、`clear_water`（水下呼吸分支+色调）、`freecam`/`freelook`/`rearview`（临时相机实体与恢复）、`cape`（`NetworkPlayerInfo.locationCape` 纹理覆写）；`hit_color` 既有 Chams 接线保持。新增 `RemainingWiringTest`、`RenderCameraFeatureTest`、`RemainingFeatureMappingTest` 等测试。
- **CheatBreaker 缺口补齐**：映射扩展至 174 行（57 类/117 成员）；新增 CB 聊天输出/发送、ChatSpammer、`refill`、`inventory_manager`、AntiBot（ticks/ping/armor/uuid/ground）过滤、网络 Hook（packetSend/packetCancel/packetReceive/chatReceive + Blink/FakeLag/ChatFilter HIDE）、方块/实体/世界渲染 Hook（Xray/Chams/HitColor/方块记录/WorldGl 3D）及对应测试。
- **验证**：Gradle 全模块测试 + `:aac-agent:shadowJar` PASS；`verify_cb_mapping.py` 174 行 PASS；`python tools/check_all.py` PASS；Injector 真实 GUI/CLI/超时/缺失 jar/错误状态与多 DPI 截图通过。剩余项为官方启动器/进世界人工验证、进世界人工验证与 CB 实机画面/联机时序。

## 2026-12-30 UI 参考资料升级（视频/图片 + AAC 品牌 Prompt）

- 为 `ui/injector/reference/external/` 下载并保存了 Vape V4 加载器/注入进度截图与短片、Drip Lite 注入控制台/流程截图与短片、视频封面及社区 Vape Loader 重制参考图。
- 为 `ui/clickgui/reference/external/` 下载并保存了 Vape V4 游戏内 ClickGUI 多帧截图与片段、Drip Lite 控制面板/网页 ClickGUI 截图与片段、Drip Lite 游戏内 HUD 风格图与封面；各目录 `reference/branding/` 放入 AAC 官方 logo/banner SVG。
- 两个 `README.md`/`REFERENCES.md` 增加素材索引与来源链接；`ui/injector/PROMPT.md` 与 `ui/clickgui/PROMPT.md` 重写为以 **AAC / Aether Assist Client** 名称与 logo（midnight-blue 底、角形 A + 菱形、emerald→cyan→violet 渐变）为准，要求仿照参考视频/截图的布局与气质但重绘为适合 AAC 的原创设计，不复制第三方商标/logo。

## 2026-12-30 收尾批次四：UI 路径隔离与 Prompt、ClickGUI idle/键位修复、SilentAura 目标选择

- **UI 代码独立路径与交接材料**：注入器 UI 移到 `ui/injector/AacInjectorUi.cpp`（`tools/native_inject.py` 同步），ClickGUI 视图移到 `ui/clickgui/src/dev/aac/game/ui/ClickGuiView.java`，由 `modules/aac-game/build.gradle.kts` 添加源码目录、`OverlayRenderer` 通过 `ClickGuiView.Host` 提供绘制原语与命中注册；两个路径下各有 `README.md`、`PROMPT.md` 以及 `reference/`（当前截图、设计说明、`REFERENCES.md`，已克隆 LiquidBounce 参考仓库到本地临时目录）。
- **ClickGUI 打开期间玩家进入 idle**：CB 补绑 `CbNames.fieldInGameHasFocus`（TSV `inGameHasFocus` 行，`verify_cb_mapping` 113 行 PASS），`setOpen` 同步设置 CB/vanilla `inGameHasFocus`；新增 `OverlayRenderer.menuOpen`，Vanilla/CB tick 在菜单打开时暂停模块动作并清零移动输入，修复移动鼠标仍转动视角/操作角色的问题。
- **模块键位绑定**：监听键位时按 `ESC` 或 `DELETE` 清空绑定为 `NONE`（不写入按键），忽略 `HOME`；右键键位按钮也可清空。
- **SilentAura 目标选择**：VanillaBridge 按 `SilentAuraModel` 从玩家/实体列表按范围/FOV 选出最近目标，经 `PlayerControllerMP.attackEntity` 直接攻击并挥手，不再只依赖准星下的实体；`players_only`/延迟/概率仍由 `SilentAuraModule` 控制。
- **Hit Color 接线**：VanillaBridge 的实体渲染 pass（与 Chams 共用状态保存/恢复）读取 `HitColorModule.colorFor(hurtTime>0)`，启用自定义配色时按受击状态给实体着色。
- **验证**：Gradle 全模块测试通过，`python tools/check_all.py` 全 PASS，`python tools/native_inject.py --package` 成功。

## 2026-12-30 收尾批次三：ClickGUI 平滑字体与自适应缩放

- **平滑字体**：新增 `modules/aac-game/src/main/java/dev/aac/game/SmoothFont.java`：AWT 抗锯齿字形栅格化到 512×512 RGBA 纹理图集，经反射调用 LWJGL GL11（`glTexImage2D`/`glTexSubImage2D`/线性过滤）绘制，支持中文/英文与字号/粗体变化；AWT 或 GL 不可用时自动回退到 CB/vanilla `FontRenderer`。`OverlayRenderer.text/textWidth` 统一走平滑字体（新增可指定字号/粗体的重载）。
- **自适应缩放**：`OverlayRenderer.drawClickGui` 改用 620×400 虚拟画布，按当前 GUI 分辨率计算统一缩放 `k=clamp(min((w-12)/620,(h-12)/400),0.42,1.38)` 并居中；所有面板/卡片/圆角/字体/命中区域随 `k` 等比缩放（427×240 紧凑窗口与 1280×747 大窗口均适配）。关闭状态的开关轨道提亮为 `#52525B` 以提升可见性。
- **验证**：离线 CB 2026.12.3 进程注入后按 Home 打开 ClickGUI，截图 `E:\personal\Temp\opencode\clickgui_smooth.png` 显示平滑抗锯齿文字、自适应布局与完整设置面板；`gradle` 全模块测试通过，`python tools/check_all.py` 待最终复跑。

## 2026-12-30 收尾批次二：ClickGUI 重绘与 CB 可见性修复、Home 键、注入器 GUI 重做

- **CB ClickGUI 不可见修复**：根因有二：CB 的 `clientRender` hook 原来挂在 `runGameLoop` 入口，随后 `glClear` 会清掉绘制；且 CB 路径的 `glOrtho` near/far 让 `z=0` 落在裁剪体外。现将 CB `clientRender` hook 迁到 `Minecraft.updateDisplay()` 入口（`Display.update()` 调用者，2026.11.0/2026.12.3 双构建映射），`glOrtho` 改为对称深度范围并保存/恢复 CB 的深度/裁剪/Alpha/光照/雾/混合/纹理状态。离线 CB 实机验证 ClickGUI 可见：`clickgui opened (mode=CB)`、`clickgui drawn first time`，截图见 `VERIFICATION_LOG.md`。
- **CB 主字体修复**：CB 有两个 `FontRenderer` 实例（ASCII 主字体 + galactic 附魔字体）；`OverlayRenderer.bindCheatBreaker` 之前取到声明靠前的 galactic 渲染器导致文字显示为乱码。新增 `CbNames.fieldFont` / TSV `fontRenderer` 行（`verify_cb_mapping.py` 112 行 PASS），改用主字体后文字正常可读。
- **默认 ClickGUI 键改为 Home**：`OverlayRenderer` 使用 `KEY_HOME=199`，i18n `hud.gui_hint` 与 README/docs/使用说明同步；模块绑定保留键改为 Home + Esc。
- **ClickGUI 视觉重绘**：`OverlayRenderer.drawClickGui` 改为 shadcn/ui 风格深色界面（zinc 背景、圆角卡片、紫色渐变强调、胶囊开关/模式/滑条、搜索与状态徽章、悬浮显示设置），支持小分辨率紧凑布局；新增 `roundRect`/`card` 等 GL11 即时模式绘制辅助。
- **注入器 GUI 重做**：`tools/native_injector/aac_injector_gui.cpp` 重写为 GDI+ 双缓冲无边框深色界面（AAC 渐变 Logo、状态点、自动识别客户端卡片、状态胶囊、渐变主按钮、注入进度动画、成功自动切回游戏、DPI 缩放）；保留 `--list-out`/`--inject` 自动化接口与 DLL/CLI 工具；`python tools/native_inject.py --package` 重新生成 `dist/AacInjector/`。
- **验证**：Gradle 全模块测试通过；`python tools/check_all.py` 全 PASS（`verify_cb_mapping` 112 行、agent jar 校验通过）；离线 CB 注入 + Home 打开 ClickGUI 截图正常；最小 JVM 与 CB 离线进程 GUI `--inject` 成功。

## 2026-12-30 收尾批次一：CB 2026.12.3 重映射、原生热注入、ESP Overlay 与 3D 渲染、反作弊对照审计

- **CB 2026.12.3 重映射**：新增 `mapping/1.8.9/cb_2026_12_3.tsv`（110 行：28 类 + 82 成员）与 `dev.aac.game.CbNames`（`V_2026_11_0`/`V_2026_12_3` 双表）；`CbBridge`/`OverlayRenderer` 按 Minecraft 类名自动选表，`HookPlan.cheatbreaker1889()/cheatbreakerChat1889()` 同时挂旧/新 hook；`CoreBridge`/`NameResolver`/`cb_names.tsv` 识别两种 CB 类名。新增 `tools/verify_cb_mapping.py`（表↔类文件、CbNames↔表、HookPlan 常量、字面量覆盖）并接入 `check_all.py`；离线脚本冒烟：`started=true ticks` 递增、`cb bridge installed` 全 true、`cb overlay ready`。记录见 `docs/CB_REMAP_2026_12_3.md`、`VERIFICATION_LOG.md`。
- **原生热注入**：新增 `tools/native_injector/`（`aac_inject.cpp` DLL + `injector.cpp` EXE，MinGW 静态构建）、`tools/native_inject.py`；`attach_agent.py --native` 及 Attach 被拒自动回退；`run_cb_1889.py`/`run_lunar_1889.py` 加 `--native`。`AacAgent` 新增 `nativeSetJar`/`nativeWarmup`（预加载 ASM 补丁路径，避免在 JVMTI 回调内类加载导致 `ClassCircularityError`）；`Resources` 提供 bootstrapped agent 资源兜底；`Mappings`/`I18n` 改用 `Resources.open`。已通过 `-XX:+DisableAttachMechanism` 最小 JVM 自动回退与真实 CB 2026.12.3（Java 25，离线脚本进程）原生注入验证。文档 `docs/NATIVE_INJECTION.md`。
- **Item/Storage ESP 2D Overlay**：`OverlayRenderer.itemStorageMarkers` 接入 `item_esp`/`storage_esp`；`EspTarget` 新增 `id`，`VanillaBridge.itemTargetsFrom` 取 Item 注册表 id（回退 `ItemEspModel.key(显示名)`），`storageTargetsFrom` 生成 `minecraft:*` id；`ItemEspModel.shouldShow` 兼容裸 id；`ItemEspModule.tracers()/distance()`、`StorageEspModule.drawOutline()/drawFill()/tracers()` 新增。
- **worldRender 3D 通道**：`HookPlan.worldRender1889` 新增 `EntityRenderer#renderWorldPass(IFJ)V`（OBF/SRG/NAMED）→ `Hooks.WORLD_RENDER` → `GameRuntime` → `CoreBridge.worldRender` → `VanillaBridge.onWorldRender`；新增反射 `WorldGl`（保存/恢复 GL 状态）；实现 Storage/Item ESP 3D、Hitboxes、Trajectories 的 3D 绘制与 BedPlates 投影标签（`OverlayRenderer.bedMarkers`）。**GL 画面/深度/坐标偏移待进世界实测**。
- **反作弊对照审计**：新增 `docs/ANTICHEAT_CHECKLIST.md`（11 个反作弊项目检测向量 + AAC 状态），`References` 追加 11 个仓库；低风险修复：统计线程名 `AAC-Stats` → `Common-Cleaner`。
- **测试**：`gradle :aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test` 全绿；`python tools/check_all.py` 全 PASS（含新 `verify_cb_mapping.py`）；`bench_core.py` 复测 tick 617.83 ns/op、HUD 3219.84 ns/op、ESP 485.44 ns/op（与基线差异属机器噪声，基线未改）。
- **仍待实机**：官方启动器（Lunar Home / CB 官方）进程注入与进世界回归、CB hotbar/护甲/Refill/聊天/目标手测、Item/Storage ESP 与 3D 渲染画面验证、Vanilla/Forge 回归（详见 `docs/PLAN.md` 与 `KNOWN_ISSUES.md`）。

## 最新一期 · 属性键、CB 接线与检测工具

- **属性键去明文**　`BytecodePatcher` 按字符逐个构造注入分发键，`Hooks`、`GameRuntime` 和 `CoreBridge` 也以字符码恢复或拼接键名。`scan_detection.py` 的 `property keys` 命中由 20 条降至 7 条；剩余命中是配置/诊断键，审计中 `aac.home`、`aac.nolog`、`aac.extendClassPath` 已接受，`aac.cbprobe` 与 `aac.debug` 仍列待处理。
- **CbBridge**　接入 `auto_armor` 与 `armor_switch`：仅在玩家自身容器及相关字段、方法绑定成功时扫描护甲并最多执行一次 shift-click。`refill` 虽传入库存管理方法，但没有补货选择或触发逻辑，仍未接入自动执行。盔甲与药水 HUD 数据读取已实现，游戏内显示仍待验证。
- **OverlayRenderer**　接入 NameProtect 的名称保护，以及 Friends 列表、雷达标记和 ESP 名牌高亮；这些接线不代表各客户端的画面效果均已实测。
- **VanillaBridge 与 AntiBot**　补充模块状态读取和执行接线；ESP 目标路径按所选 AntiBot 模式过滤疑似机器人，`HYPIXEL_2` 还检查整批玩家中的同名异 UUID 情况。
- **ChatFilter**　agent 为 Vanilla/Forge 的入站 `handleChat` 接入 `chatReceive` 取消 hook；`VanillaBridge` 在 `chat_filter` 启用、`filter_own` 开启且消息匹配时，按 `HIDE` 结果跳过该消息处理。`CENSOR` 尚未接入组件修改，CB 不在此网络 hook 覆盖范围内。
- **工具与文档**　`tools/check_all.py` 已纳入 `test_tools.py` 回归测试和 `scan_detection.py` 报告扫描；测试结果单独报告，扫描命中作为 `PASS-INFO`。同步更新工具说明、测试清单、检测审计和 CB 接线计划。

## 最新一期 · 渲染与网络回调、CB 与 Lunar 热 attach 实测

- **参考仓库审计**　[参考项目](REFERENCES.md)补充了事件分发、网络处理和渲染状态管理的源码对照及许可说明。RiptermsGhost 镜像、Mujina-Public 和 OpenCommunity 采用 MIT 许可，复用时须保留适用的版权和许可声明。DarkClient 主项目采用 GPL v3，需单独核对兼容性和分发义务。MujinaBaseV2 未找到项目级许可证，取得明确授权前仅作设计对照。
- **Xray**　agent 在 `renderBlock` 入口调用 [`renderBlockCancel`](RENDER_HOOKS.md)。在非 CB 客户端，游戏侧的 `CoreBridge` 会在 `aac.blockCancel` 未设置时注册判定函数。进入世界并启用 Xray 后，桥接层按矿石白名单和 `show_all` 判断是否跳过方块。无法取得方块名称时保留原版渲染。更改设置后尚不会自动重建区块。
- **Chams**　`VanillaBridge` 在 `renderEntity` 时为选中的实体应用着色，在 `renderEntityReturn` 时按嵌套顺序恢复颜色、纹理开关和多边形模式。异常退出不会触发返回回调，桥接层会在同一线程后续的 tick 或覆盖层回调中尝试恢复。
- **AntiBot**　启用后，`VanillaBridge.espTargets()` 按所选模式从 ESP 目标中滤除疑似机器人。`HYPIXEL_2` 模式还会检查整批玩家中是否存在同名但 UUID 不同的目标。
- **[网络回调](NETWORK_HOOKS.md)**　单参数 `sendPacket` 先发出 `packetSend` 通知，再由 `packetCancel` 判定是否取消发送。`packetReceive` 目前只在处理入站聊天包时触发。CB 尚未接入这三项回调。
- **Blink 与 FakeLag**　`VanillaBridge` 仅暂存客户端主线程发出的包，队列上限为 512 个，队满时直接放行新包。两个模块同时命中一次发送请求时只入队一次，成功入队才取消原发送。两项等待条件都满足后按入队顺序重发，断线或切换世界时清空队列。
- **[热 attach 实测](VERIFICATION_LOG.md)**　2026-12-29，CheatBreaker（CB）和 Lunar Client 1.8.9 均通过热 attach 复测。CB 重转换了 2 个类，`ticks` 从 92 增至 289，`renders` 从 435 增至 1335。Lunar 重转换了 8 个类，`ticks` 从 97 增至 297，`overlays` 从 1147 增至 3607，`renders` 始终为 0。两端均未验证进入世界后的实际绘制效果。
- **[核心微基准](BENCHMARKS.md)**　记录了 99 个模块全部启用时的 tick 分发、HUD 坐标与朝向格式化、ESP 方框投影三项[基线](../tools/bench/baseline.json)。`bench_core.py` 可用 `--output` 保存结果。用 `--baseline` 比较时，默认在耗时增幅超过 20% 时报告回归。
- **静态检查**　新增 [`tools/scan_detection.py`](../tools/scan_detection.py)，汇总 agent JAR 中的 AAC 标记，也可检查 agent 和游戏侧的 Java 源码。
- **本地化**　经 Python 核对，`en_us.json` 与 `zh_cn.json` 各含 **441 个顶层翻译键**，两份文件的键集合一致。

## 最新一期 · M28/M29 模型与测试、档案和文档链接校验

`aac-core` 新增四个模型，配套的四个测试类共包含 31 个测试用例。

| 模型 | 对应测试 | 主要验证内容 |
| --- | --- | --- |
| `VelocityMathModel` | `VelocityMathModelTest` | 水平速度（X、Z）和垂直速度（Y）分别按比例缩放，三个分量共用一次概率判定。测试还覆盖百分比越界和 `NaN` 输入。 |
| `JumpResetTimingModel` | `JumpResetTimingModelTest` | 受伤后先检查延迟和 `hurtTime` 范围，再按概率决定是否起跳。测试覆盖默认延迟的 100 毫秒临界值、区间端点和时钟回退。 |
| `ChatCooldownModel` | `ChatCooldownModelTest` | 检查发送间隔、消息条数上限和空白消息处理，验证重复消息判断与发送计数相互独立，重置后两者的记录都会清空。 |
| `ArmorPointsModel` | `ArmorPointsModelTest` | HUD 按部位估算护甲值，只计入仍有耐久的护甲。测试覆盖未穿戴、穿戴部分和穿戴全套护甲时的总分，以及减伤上限（80%）和显示格式。 |

- [`tools/verify_profiles.py`](../tools/verify_profiles.py) 新增档案设置值的类型校验。开关须为布尔值，文本须为字符串，按键和颜色须为整数，数值须为有限数字，模式可用名称或整数索引指定。脚本还会根据从 Java 源码中解析出的上下限和选项检查数值与模式，并核对模块绑定的键码是否在 `KeyNames` 支持的范围内。
- 新增 [`tools/check_links.py`](../tools/check_links.py)，检查根目录 `README.md` 和 `docs/*.md` 中的相对链接及图片路径。脚本跳过用三个反引号围起的代码块、行内代码、HTTP(S) 链接、邮件链接、绝对路径和纯锚点。发现目标缺失时，脚本会列出所在文件、行号和链接目标，并以状态码 1 退出。

## 最新一期 · M27 模型与核心边界测试

新增并覆盖四个模型：

| 模型 | 测试覆盖 |
| --- | --- |
| `AimAngleModel` | 基本方向与垂直俯仰、零距离、视向向量往返还原、球面夹角，以及 FOV 半角和上下限。 |
| `BlockPlacementSolverModel` | 六面相邻空位与面顺序、首个可放置位置、目标无效或世界为空、无可用位置及结果不可修改。 |
| `InventoryRefillModel` | 热栏数量门槛、库存首个匹配槽位、大小写不敏感匹配，以及空名称、空关键词和非正门槛处理。 |
| `ScaffoldPlacementModel` | 正负坐标取整、悬空边缘潜行条件与速度临界值，以及朝向四个水平坐标方向。 |

补充 `RootStateTest`，覆盖模块目录去重与副本隔离、聊天命令处理及运行时环境和版本设置；`GameApiTest` 检查可选能力的安全默认值与聊天委派；`TextGuiModelEdgeTest` 覆盖空值和空集合、宽度测量、分类前缀、反转顺序及非法测量器。相关模型测试分别为 `AimAngleModelTest`、`BlockPlacementSolverModelTest`、`InventoryRefillModelTest` 和 `ScaffoldPlacementModelTest`。

## 最新一期 · M26 八个模型、测试覆盖率审计与 CB 字段探测

`aac-core` 新增 8 个模型及对应的单元测试，详见[测试清单](TESTING.md)。

| 新增模型 | 对应测试 | 主要验证内容 |
| --- | --- | --- |
| `RayTraceModel` | `RayTraceModelTest` | 从六个方向追踪射线，核对首个实心方块的命中面和距离，检查距离与步数上限。 |
| `EntityFilterModel` | `EntityFilterModelTest` | 按距离和玩家身份筛选实体，按距离排序时保留等距目标的原有顺序。 |
| `CooldownTrackerModel` | `CooldownTrackerModelTest` | 分别跟踪各项冷却，检查到期的临界 tick、剩余时间和时钟回退时的处理。 |
| `AngleMathModel` | `AngleMathModelTest` | 角度归一化、跨越 ±180° 时的最短角差与插值，以及俯仰角限制。 |
| `ReachDistanceModel` | `ReachDistanceModelTest` | 视点到目标包围盒的最短距离、触及范围上限和随距离增加的线性衰减。 |
| `TimerCalculationModel` | `TimerCalculationModelTest` | 按速度倍率换算时长，并将本次计算的余数带入下一次计算。 |
| `FovModel` | `FovModelTest` | 疾跑和潜行对视野角的影响，以及按宽高比将垂直视野角换算为水平视野角的结果。 |
| `BlockReachModel` | `BlockReachModelTest` | 按视点到方块最近点的距离判断能否交互，覆盖生存模式 4.5 格和创造模式 5 格的边界。 |

- 根据覆盖率审计结果补充了 5 个测试类。`AacLogTest` 检查日志写入和末尾几行的读取，`AacPathsTest` 检查自定义目录和默认路径回退，`LanguageTest` 检查语言 ID 解析、默认语言和循环切换。`AacModuleTest` 验证模块启停回调与设置重置，`ProfileTest` 验证档案状态的深拷贝和改名复制。
- 开启 `-Daac.cbprobe=true` 后，`CbBridge` 会等到首次能获取玩家对象的 tick 才执行一次字段探测。安装时和启动后的探测仍照常执行。

## 最新一期 · ESP 分项显示、Radar 设置与文档校验

- ESP 按模块分别控制显示。符合 `tracers` 条件的目标会显示方框和追踪线，其余目标可由 `player_esp` 在 `BOX` 或 `BOTH` 模式下单独绘制方框。`nametags` 可独立显示名称，血量大于零时附上血量值。同一目标只需投影一次。
- `NametagScaleModel` 根据距离计算标签的缩放比例和透明度。`OverlayRenderer` 目前只使用透明度，标签在 32 到 64 格之间逐渐淡出。
- Radar 读取模块设置，可切换圆形或方形（`mode`）、调整大小（`scale`）和探测范围（`range`），并分别控制玩家（`players`）和其他生物（`mobs`）的显示。
- 新增三个模型。`KeyChordModel` 支持匹配和格式化最多四个键的组合。`PotionColorModel` 按药水效果 ID 提供显示颜色。`BlockFaceModel` 根据法向量识别方块面，并计算该面的中心点和相邻方块的放置坐标。
- 新增 [`tools/check_docs.py`](../tools/check_docs.py)，对照 `Modules.ids()` 和 `en_us.json` 校验文档中的模块总数和翻译键数，默认跳过更新日志和验证记录。
- 新增[使用示例](EXAMPLES.md)，介绍档案切换、HUD 布局和按键绑定。[故障排查](TROUBLESHOOTING.md) 按症状列出注入失败、HUD 不显示和配置校验失败等问题的排查步骤。

## 最新一期 · 四项模型、注册测试与实测记录

- 新增并测试 `TabListModel`（`modules/aac-core/src/main/java/dev/aac/core/modules/hud/TabListModel.java`）、`ChatMessageSplitModel`（`modules/aac-core/src/main/java/dev/aac/core/modules/hud/ChatMessageSplitModel.java`）、`ArmorSwapSelectorModel`（`modules/aac-core/src/main/java/dev/aac/core/modules/inventory/ArmorSwapSelectorModel.java`）和 `AimSmoothingModel`（`modules/aac-core/src/main/java/dev/aac/core/modules/AimSmoothingModel.java`），覆盖对应的清理、分段、选择与平滑边界。
- 补充 `BuiltinCommandsTest` 与 `ModulesTest`，覆盖内置命令注册、模块注册顺序及 `Modules.ids()` 的 99 个唯一 ID。
- 刷新文档中的 `en_us.json` 统计，Python 实测为 **438 个键**；Lunar/CB 2026-12-29 冷启动实测记录见[验证记录](VERIFICATION_LOG.md)。

## 最新一期 · 目标切换、按键冲突与 HUD 模型

- Aim Assist 接入 `TargetSwitchModel`，通过 `sticky_ticks` 与 `switch_margin` 设置控制目标保持和切换阈值；补齐对应中英文设置文案。
- `BindManager` 提供 `conflicts()` 查询当前按键冲突，并以 `wouldConflict(moduleId, keyCode)` 预检绑定且不修改现有绑定。
- `OverlayRenderer` 使用 `HudVisibilityModel` 管理控件可见性、`HudClockModel` 生成时钟文本，并用 `RenderCullingModel` 筛除范围外或位于视野后的 ESP 目标。

# AAC 更新日志

## 最新一期 · HUD 控件、模型与回归覆盖

- HUD 注册表现有 **13 个可拖动控件**；本期接入 Clock、Compass、ReachDisplay、DuelInfo、Friends 五项，并按对应模块开关控制显示，编辑器保留预览和布局拖动。布局、默认位置、显示内容与模块门控已同步记录在 [HUD 控件与布局](HUD_WIDGETS.md)。
- 本期新增命令建议、时钟格式和 HUD 可见性模型；相关模型测试还覆盖渲染剔除、方块 ESP 收集、准星扩散、计分板解析、按键冲突、目标切换、背包排序和箱子拾取等逻辑，检查匹配规则、边界、排序与解析行为。
- `TESTING.md` 记录 **208 个测试类**（`aac-core` 198、`aac-game` 9、`aac-agent` 1），近期清单新增 7 个 `aac-core` 和 3 个 `aac-game` 测试文件，并列明渲染 hook、世界收集及 HUD 时钟覆盖。
- Forge 与 Lunar 回归脚本要求日志包含 Minecraft hook patch、带模块数的 `root started`、bridge 与 overlay 就绪，以及游戏输出中的 AAC 启动和 tick 统计；聊天 hook 目标只作诊断警告，不阻断回归通过。
- 同步 HUD 控件与布局、测试清单和回归验证说明；内置模块仍为 **99 个唯一 ID**，以 `Modules.ids()` 为准。

## 上一期 · CB HUD、模块与本地化

- CheatBreaker 盔甲与药水 HUD 已接入：按运行时探测确认的护甲数组、ItemStack 方法及药水效果 Map 填充 HUD 模型。
- CB 字段诊断可用 `-Daac.cbprobe=true` 开启，安装、启动后和首次 tick 会输出探测信息。
- 内置模块现为 **99 个**；按 `Modules.ids()` 实测 99 个唯一 ID，包含 `no_click_delay`。
- `en_us.json` 经 Python 统计为 **436 个键**。
- 上期索引：CB 世界实体列表绑定与 ESP 目标读取；Vanilla/Forge 本地聊天命令 `.help`、`.toggle`、`.modules`、`.profile`、`.lang`。

本文按阶段记录截至 `ef26ba1` 的变更，模块清单和文档索引以该提交为准。

## M0 · 工程骨架

- 建立 Gradle 多模块工程，统一使用 Gradle Wrapper，配置基于 JDK 21 的 GitHub Actions 持续集成。
- 拆分六个子项目。`aac-api` 定义平台契约，`aac-mapping` 加载符号映射，`aac-core` 管理模块、设置、档案和语言资源，`aac-game` 适配游戏客户端，`aac-agent` 负责注入与字节码改写，`aac-launcher` 负责查找和附加 JVM。

## Minecraft 1.8.9 · 注入实测与兼容性修复

| 客户端 | 冷启动 · `premain` | 热 attach · `agentmain` |
| --- | --- | --- |
| Vanilla（官方原版） | 已实测 | 已实测 |
| Forge + OptiFine | 已实测 | 已实测 |
| Lunar Client（Genesis） | 已实测 | 已实测 |
| CheatBreaker（2026.11.0） | 已实测 | 已实测 |

实测范围为两种注入路径。各模块的可用性仍取决于对应客户端的桥接实现。

- **热 attach 修复**（`6365d26`）将仅依赖 JDK 的 hook 分发逻辑内联到目标方法中，通过 `BiConsumer` 调用运行时，解决了 `retransformClasses` 因向已加载的类新增方法而报错的问题。
- **Lunar 缓存修复**（`84906dd`、`6365d26`）在冷启动时不再把 agent JAR 加入 `java.class.path`，热 attach 时也不再将它暴露给游戏类加载器，避免 Genesis 的 `bake.zip` 缓存复用旧版 AAC 类。
- **CheatBreaker 实测**（`0193795`）接入 `runTick` 和 `runGameLoop`。冷启动与热 attach 后均观察到 tick 和渲染计数持续增长，详见[实测记录](CB_FINDINGS.md)。

## 1.8.9 游戏桥接

### NameResolver 与 VanillaBridge

- `NameResolver` 识别 OBF、SRG、NAMED 和 CB 命名模式。`VanillaBridge` 通过前三种模式解析并缓存类、字段和方法，供 Vanilla、Forge + OptiFine 和 Lunar 共用（`3305279`）。
- 将 `GameApi` 接入 `RootState`，提供位置、视角、按键、点击和疾跑等读写能力。接入准星目标和 Hit Select 攻击判定，Aim Assist 在准星无目标时可回退到附近玩家（`6d6a85f`、`2967fbd`）。

### CbBridge

- 针对 CheatBreaker 2026.11.0 单独绑定玩家、世界、当前界面及按键，接入坐标、视角、左右键点击和疾跑控制（`c70f1bd`、`381a967`）。
- 使用 CB 自带的 `FontRenderer` 和自定义正交投影绘制 HUD 与 ClickGUI。当前 `CbBridge` 未向渲染器提供 `HudSource`，药水、盔甲、目标信息和 ESP 缺少对应数据。

## OverlayRenderer · HUD 与 ClickGUI

- **HUD 模型**（`898aa23`、`2967fbd`、`c70f1bd`）接入已启用模块列表、Keystrokes 按键与鼠标状态、坐标和朝向。通过 `HudSource` 更新药水效果、盔甲耐久和目标信息。
- **ESP 投影**（`381a967`）启用 `tracers` 后，使用 `CameraMath` 和 `EspModel` 将附近玩家的包围盒投影到屏幕，绘制二维方框和追踪线。
- **ClickGUI**（`c70f1bd`、`c0362fb`）支持按分类浏览、搜索和开关模块，切换中英文、轮换已保存的档案及设置模块按键绑定。标题主菜单也可打开面板。
- **HUD 编辑器**（`b9c8d4c`）支持拖动组件调整位置、右键重置布局，并通过 `hud.json` 保存和恢复布局。
- **雷达**（`3c9eca8`）根据玩家朝向和附近目标的相对位置绘制标记。没有 `HudSource` 时仅绘制底框和中心点。

## 内置模块 · 39 个

首批注册了 6 个模块（`3233ff2`），随后扩充至 10 个（`c70f1bd`）、14 个（`381a967`）和 24 个（`4a0d1a6`）。`123610d` 又注册了 15 个模块，合计 39 个。

下表按 [`Modules.createAll()`](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 的顺序列出模块 ID，分类取自各模块的 `category()`。

| 分类 | 数量 | 模块 ID |
| --- | ---: | --- |
| 战斗 | 11 | `aim_assist`、`auto_clicker`、`hit_select`、`w_tap`、`velocity`、`no_hit_delay`、`reach`、`right_clicker`、`triggerbot`、`anti_bot`、`anti_fireball` |
| 移动 | 10 | `sprint`、`strafe`、`no_jump_delay`、`fake_lag`、`bridge_assist`、`scaffold`、`anti_afk`、`auto_pearl`、`block_in`、`timer` |
| 渲染 | 3 | `fullbright`、`tracers`、`hitboxes` |
| 物品栏 | 8 | `auto_armor`、`auto_tool`、`throw_pot`、`auto_heal`、`auto_totem`、`auto_eat`、`chest_stealer`、`refill` |
| 世界 | 7 | `chat_spammer`、`fast_place`、`fastbreak`、`time_changer`、`weather_changer`、`auto_respawn`、`auto_reconnect` |

## 工具脚本与文档

### 1.8.9 启动脚本

- [run_lunar_1889.py](../tools/run_lunar_1889.py) 通过 Genesis 启动本机 Lunar 离线缓存，支持冷启动测试，也可保留游戏进程供热 attach。
- [run_cb_1889.py](../tools/run_cb_1889.py) 从本机 CheatBreaker 安装文件重建类路径，使用其自带的 Java 25 运行时启动游戏，供两种注入方式测试。

### 文档索引

- **项目概览** · [README](../README.md)、[路线图](ROADMAP.md)、[功能矩阵](FEATURE_MATRIX.md)
- **架构与兼容性** · [架构](ARCHITECTURE.md)、[游戏桥接](BRIDGE.md)、[兼容性矩阵](COMPATIBILITY.md)、[CheatBreaker 调研与实测](CB_FINDINGS.md)
- **使用指南** · [模块参考](MODULES.md)、[GUI 与 HUD](GUI.md)、[按键指南](KEYBINDS.md)、[配置与档案](CONFIGURATION.md)、[常见问题](FAQ.md)
- **开发与性能** · [开发指南](DEVELOPMENT.md)、[核心 API](API.md)、[反检测与性能说明](ANTI_DETECTION.md)、[性能与测量](PERFORMANCE.md)
- **启动与验证** · [Launcher](LAUNCHER.md)、[工具说明](../tools/README.md)、[测试与集成验证](TESTING.md)
- **维护与发布** · [CheatBreaker 更新指南](CB_UPDATE_GUIDE.md)、[本地化](LOCALIZATION.md)、[中英术语表](GLOSSARY.md)、[发布检查清单](RELEASE_CHECKLIST.md)

## 阶段记录（82 个模块时）· 模块扩展、HUD 与桥接

- 内置模块由 14 个扩展至 82 个。按 `Modules.createAll()` 当前分类统计：战斗 18 个（新增 `velocity`、`no_hit_delay`、`reach`、`right_clicker`、`triggerbot`、`anti_bot`、`anti_fireball`、`backtrack`、`lag_range`、`jump_reset`、`auto_block`、`sprint_reset`、`auto_weapon`、`silent_aura`）；移动 14 个（新增 `no_jump_delay`、`fake_lag`、`bridge_assist`、`scaffold`、`anti_afk`、`auto_pearl`、`block_in`、`timer`、`no_slow`、`anti_void`、`no_fall`、`safe_walk`）；渲染 21 个（新增 `hitboxes`、`pitch_lock`、`chams`、`xray`、`storage_esp`、`item_esp`、`bed_plates`、`trajectories`、`freelook`、`nametags`、`clear_water`、`block_overlay`、`hit_color`、`inventory_blur`、`player_esp`、`block_esp`、`cape`、`search`、`anti_debuff`）；物品栏 10 个（新增 `auto_armor`、`auto_tool`、`throw_pot`、`auto_heal`、`auto_totem`、`auto_eat`、`chest_stealer`、`refill`、`auto_gap`、`inventory_cleaner`）；世界 7 个（新增 `chat_spammer`、`fast_place`、`fastbreak`、`time_changer`、`weather_changer`、`auto_respawn`、`auto_reconnect`）；HUD 12 个（新增 `target_indicator`、`potion_status`、`armor_status`、`text_gui`、`radar`、`compass`、`keystrokes`、`clock`、`coords_fps`、`reach_display`、`watermark`、`scoreboard`）。
- **HUD 模型**：扩充 ArmorStatus、PotionStatus、TextGui、TargetInfo、HudLayout、Radar、Nametags、Compass、CoordsFps、ReachDisplay、Watermark、KeystrokesLayout、ScoreboardModel、ScoreboardParser、HudWidgetRegistry、HudWidgetLayout、HudRenderLayout、EspRender、CameraMath 等模型与布局、解析和投影逻辑。
- **OverlayRenderer 与 ClickGUI**：OverlayRenderer 接入 HUD 模型和 HUD 编辑器，布局保存于 `~/.aac/hud.json`；ClickGUI 支持搜索、语言切换、档案轮换和模块按键绑定。
- **CbBridge**：补充玩家生命值（从 `DataWatcher` 槽位 6 读取）、`hurtTime`、FPS 与 KeyBinding getter，并实现 `HudSource` 数据接入。
- **VanillaBridge 模块接线**：按源码中 `RootState.get().modules().get(...)` 的直接读取结果，接线 ID 为 `aim_assist`、`hit_select`、`pitch_lock`、`no_slow`、`no_fall`、`anti_void`、`auto_weapon`、`jump_reset`、`backtrack`、`sprint_reset`、`auto_block`、`auto_gap`、`auto_heal`、`throw_pot`、`auto_eat`、`timer`、`time_changer`、`weather_changer`、`bridge_assist`、`anti_afk`、`no_jump_delay`、`chat_spammer`、`triggerbot`、`fullbright`、`velocity`、`no_hit_delay`、`reach`、`lag_range`。此清单只统计 `VanillaBridge.java` 中该读取表达式的实际匹配项；`tracers` 的读取位于 `OverlayRenderer.java`，不计入此处。
- **文档与维护**：新增或扩充 BRIDGE、CB_FIELDS_MORE、CB_WIRING_PLAN、PROTOCOL、API、PERFORMANCE、COMPATIBILITY、DEVELOPMENT、GLOSSARY、FAQ、KEYBINDS、LOCALIZATION、RELEASE_CHECKLIST、UPGRADING、CHANGELOG、GAP_ANALYSIS 等文档；定时巡检与 orchestrator state 迁移至 `E:\AAC\.codex-orchestrator\state.json`，并禁用 `keyruo`、`xingchi`。

## 最新一期 · 模块、命令与客户端桥接

- 内置模块增至 **99 个**，`Modules.createAll()` 与 `Modules.ids()` 对应。新增 `blink`、`mlg`、`freecam`、`projectiles`、`spawner_finder`、`rearview`、`armor_switch`、`throw_debuff`、`auto_item`、`inventory_manager`、`panic`、`chat_filter`、`name_protect`、`friends`、`macros`、`duel_info` 和 `no_click_delay`。
- 为 Minecraft 1.8.9 Vanilla/OptiFine（OBF）与 Forge（SRG）接入本地聊天命令 `.help`、`.toggle`、`.modules`、`.profile`、`.lang`；命令入口在发送前拦截，普通聊天放行。CB 尚未接入聊天 hook，VanillaBridge 的命令反馈仍可能发送到服务器。
- 修复 CheatBreaker 键位绑定读取，并为 CB 世界实体列表和实体字段整理、修正桥接依据；`espTargets` 采用已核对的实体列表字段。该列表是否为每帧 tick 专用仍待运行时验证。
- 增加 HUD 模块门控：普通显示按对应模块开关绘制，HUD 编辑器仍显示全部组件以便布局。
- agent 增加世界渲染 hook 管线，收集块和实体回调供游戏层处理；Xray 过滤、Chams 着色和方块 ESP 的完整 3D 绘制仍在后续验收范围。
- 扩展 HUD、渲染和实体相关模型及解析/投影逻辑，包括 Scoreboard、ESP 渲染与相机数学等。
- 增补维护工具与回归入口：`tools/check_all.py` 汇总 profile、i18n 和源码静态检查；另有 `check_i18n.py`、CheatBreaker 映射/结构表工具，以及 Forge、Lunar 回归脚本。
- 英文与简体中文资源各含 **438 个**翻译键；键集合由 `tools/check_i18n.py` 检查。
