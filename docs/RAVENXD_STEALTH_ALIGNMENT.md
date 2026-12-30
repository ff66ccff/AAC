# RavenXD 隐蔽性对齐审计（2026-12-30）

参考源：`E:\personal\Temp\opencode\refs\RavenXD`（`openraven.ravenxd`，2026-12-30 本地工作树）。
对照范围：`modules/aac-core` 模块逻辑 + `modules/aac-game` 的 `VanillaBridge` / `CbBridge` 接线，重点看「隐蔽性（humanization / randomization / silent / packet ordering / 条件门控）」而不是单纯堆参数。

## 结论摘要

AAC 已有较完整的人性化基础设施（`AimNoise`、`ClickTiming`、`RotationPath`、`Rng`、`MouseSensitivity`、`RotationUtil`），但桥接与部分模块只使用了其中一部分。按 RavenXD 的隐蔽性标准，当前优先缺口如下：

| 优先级 | 项目 | RavenXD 做法 | AAC 现状 | 结论 |
| --- | --- | --- | --- | --- |
| P0 | 鼠标灵敏度 / GCD 对齐 | `RotationUtils.fixSensitivity` 把每次 yaw/pitch 增量量化到 `mouseSensitivity` 对应的最小步长，并可加 jitter | 已接入 `RotationUtil.fixYaw/fixPitch`；`GameApi.mouseSensitivity()` 由 Vanilla/CB 桥读取 GameSettings；用于 AimAssist 与 SilentAura 可见旋转 | 已对齐基础量化；仍缺 RavenXD 的随机 jitter 步进 |
| P0 | Reach | `ReachModule` 重写 `getMouseOver`/`rayTrace(min,max)`，按 `weaponOnly`/`movingOnly`/`sprintOnly`/`hitThroughBlocks` 扩展准星并随机采样距离 | 已补 Vanilla/Forge/Lunar/CB `getMouseOver` BEFORE_RETURN 钩子、`ReachTrace` 实体射线与 `objectMouseOver`/`pointedEntity` 覆写；`rayReach` 接入 min/max、概率、移动/冲刺/仅武器门控，保留 `canReach` 自动点击门控 | 已对齐核心射线扩展；仍缺 `getCollisionBorderSize` 动态值与物品展示框等非 Living 目标细节 |
| P0 | KillAura / SilentAura | RavenXD KillAura 1482 行：静默旋转、瞄准点选择、命中概率/延迟、自动格挡、目标过滤、发包顺序、随机化 | 已补目标预过滤、随机步进/抖动/灵敏度量化、AutoBlock 静默目标联动、swing→attack 顺序；本轮新增 `SilentRotationPacket`：SILENT 模式下攻击前发送 C05PacketPlayerLook（yaw/pitch 为 aimRotation 结果）到服务端，客户端视角不变；CB 映射新增 C03PacketPlayer/C05PacketPlayerLook | 核心隐蔽链路已补齐；仍缺攻击前 rotation 与 C02 的严格同 tick 多包队列、以及 Interact/Swap/Dual 的完整状态机细节 |
| P1 | AutoClicker 长周期节奏 | RavenXD 增加 0.7-2.2s 慢速阶段（80% 概率、1.1-1.25x 慢化）与 50-90ms 额外延迟（75% 概率），并随机 min/max CPS | 已加入 HUMAN+burst 模式的 0.7-2.2s 慢速相位与 50-90ms 额外延迟段；保留 LINEAR 模式的确定性 | 已对齐长周期波形 |
| P1 | Velocity | RavenXD 17 种模式（Normal/Standard/Jump/AAC5/AACZero/Buffer/Cancel/Reverse/Intave/Matrix/...），支持包级取消、buffer、jump、reverse、boost | 已补 CANCEL/REVERSE/JUMP 模式与 Vanilla `only_while_targeting` 门控；仍缺包级 Buffer/AACZero/Intave/Matrix 等 | 部分对齐 |
| P1 | WTap | RavenXD 支持 `silent` 模式（拦截 `C0BPacketEntityAction.START_SPRINTING`）与复位延迟、之间延迟、chance | 已新增 `SILENT` 模式（复用 mode 设置，保持 435 setting ID 不变）；`WtapSilentPacket` 在 `NetworkManager.sendPacket` 入口将客户端首个 START_SPRINTING 重写为 STOP_SPRINTING，并清/恢复 `EntityPlayerSP.serverSprintState` 让下一 tick 自然重发 START_SPRINTING；客户端保持疾跑不闪烁；复位延迟/between-reset/概率门控沿用既有逻辑；CB 映射新增 `C0BPacketEntityAction` 与 `serverSprintState` | 已对齐 silent 包级重置；仍缺 `players_only`/`disable_while_chasing` 目标过滤接线 |
| P1 | NoSlow | RavenXD VANILLA/NCP/INTERACT 模式 + bow/edibles/potions/sword 分类 + slow 百分比 | 已补 mode 选项 `NCP`/`INTERACT` 与 `slow_amount` 写入：`MovementInputFromOptions#updatePlayerMoveState` RETURN 钩子按 `(100-slow)/100 / 0.2` 预补偿原版物品使用减速；NCP 模式每 tick 发送 C07 RELEASE_USE_ITEM + C08 空 use 包；INTERACT 模式拦截准星指向方块时的 C08 use-item 包并重发真实方块放置 C08；CB 映射新增 MovementInputFromOptions/updatePlayerMoveState/C07/C08 | 已对齐核心减速写入与 NCP/INTERACT 基础帧；仍缺 RavenXD INTERACT 无方块时的静默旋转搜索与 placedOnBlock 多 tick 流程 |
| P1 | Timer | RavenXD 有 disableChatMenu、disableOnTeleport、resetOnInput、strafeOnly、随机 multiplier | AAC 有 LEGIT/STATIC、pulse/chance/onlyMoving/onlyCombat/pauseOnUse，但缺 chat/menu/teleport 保护 | 部分对齐，需补 stealth guard |
| P2 | Scaffold / BlockIn | RavenXD Scaffold 1301 行：rotation/tower/autoSwap/onlyMoving/放置校验/发包细节；BlockIn 也有顺序/rotation/filter | 桥接已接通 scaffold `mode/rotation/tower/swing/auto_switch/timer/expand/delay/chance/only_while_moving/allow_air`：rotation 写 pitch、tower 门控、auto_switch=false 要求当前手持方块、swing 显式挥臂、timer 乘入 Timer 速度；BlockIn 也遵守 auto_switch | 主要设置已接通；仍缺 RavenXD 完整放置校验/发包顺序细节 |
| P2 | FastPlace / FastBreak | RavenXD FastPlace 用 delay/minHoldTime/blocksOnly/pitchCheck/allowLadders/autoSwap；FastMine 用 breakDelay/breakSpeed/ignoreShears | 桥接已接通 FastPlace `item_filter/apply_to/blocks_only/pitch_check/only_while_holding/min_hold_time/start_delay/delay/chance`（Vanilla/CB 共享判定）；FastBreak 已接通 `only_while_mining/only_while_holding/tool_filter/block_filter/start_delay/break_damage`（break_damage<1 时清零 blockHitDelay） | 主要设置已接通；break_damage 语义与 RavenXD 有差异 |
| P2 | MLG / WaterBucket | RavenXD WaterBucket 有 silentAim（aimPitch 随机 81-84）、pickupWater、switchToItem | 已接通 `min_fall/delay/chance/auto_switch/aim_pitch/silent_aim/restore_rotation/pickup_water`：auto_switch 控制换槽、aimPitch 写入与恢复、pickup_water 落地后右键拾水；still mode 字段未区分 LEGIT/STATIC | 大部分已接通；仍缺随机 81-84 pitch 与 packet 级静默瞄准 |
| P2 | AntiAFK | RavenXD 有随机间隔/随机 pitch/delta、随机方向、随机点击/切槽、碰撞检测跳跃 | 已接通 `interval/max_interval/chance/jump/swing/rotate/pitch_range/swap_slot/move`：`nextYaw`+`nextPitch` 写入、切槽、一 tick 前进键脉冲；mode 在 nextYaw/nextPitch 生效 | 主要设置已接通；仍缺碰撞检测跳跃与完整路径巡逻 |
| P2 | 缺失 stealth/disabler 模块 | RavenXD 有 `Disabler`（254 行）、`AntiCheat`（465 行）、`GhostHand`、`InvMove`、`Criticals`、`NoRotate` 等 | AAC 99 模块中无对应注册模块 | 结构缺口，需评估是否引入（尤其 Disabler/AntiCheat 的版本依赖很强） |

## 逐类对照要点

### Combat
- `AimAssistModule`（AAC）：已有 reaction、平滑路径、humanize、FOV/range/clickAim/invisible/team/throughWalls/weaponOnly；缺少 sensitivity/GCD 量化与 silent aim override。
- `AutoClickerModule`（AAC）：已有 CPS/jitter/Gaussian/burst/hesitation/chance/blockHit/clickOnDamage/breakBlocks/weaponOnly；缺少 RavenXD 慢速相位与 50-90ms 额外停顿。
- `ReachModule`（AAC）：只有 `canReach` 判定；`through_walls`/`weapon_only` 等条件只被 bridge 用于门控自动点击。RavenXD 是真正扩展射线并随机 min/max 距离。
- `VelocityModule`（AAC）：仅缩放 motion，不支持包级模式；CB/Vanilla 目前基于 hurtTime 增长触发。本次修复 Vanilla `only_while_targeting` 缺失检查。
- `WTapModule`：已有 chance/delay/reset_delay/delay_between_reset/playersOnly/disableWhileChasing；本轮以 `SILENT` 模式补齐 RavenXD 静默 sprint 包重写，`players_only`/`disable_while_chasing` 仍未接入桥接目标判断。
- `HitSelectModule`/`JumpResetModule`/`AutoBlockModule`：AutoBlock mode 扩展为 `LEGIT/STATIC/INTERACT/SWAP/DUAL`；SWAP 自动切剑槽、INTERACT/DUAL 追加挥臂、DUAL 允许按住右键触发；其余包级交互仍可继续深化。

### Movement
- `SprintModule`/`NoSlowModule`/`StrafeModule`/`SafeWalkModule`：AAC 核心判定较完整；NoSlow 已写入 `slow_amount` 并提供 NCP/INTERACT 包路径；SilentAura 已补随机步进与自动格挡联动但静默服务端旋转仍待加强。
- `ScaffoldModule`/`BlockInModule`：rotation/tower/onlyMoving/autoSwitch/timer/swing 已接入 Vanilla/CB；BlockIn 仍只有基础偏移/放置。
- `TimerModule`：AAC 有随机范围与脉冲，缺 chat/menu/teleport/input 防护；CB/Vanilla 均只写 Timer.timerSpeed。

### Player / Network
- `FastPlaceModule`/`FastBreakModule`：min_hold_time/start_delay/apply_to/item_filter/pitch_check/tool_filter/block_filter/break_damage 已接入桥接判定。
- `MLGModule`：已接入 auto_switch/aim_pitch/silent_aim/restore_rotation/pickup_water；随机 pitch 与 packet 级静默瞄准仍待后续。
- `BacktrackModule`/`BlinkModule`/`FakeLagModule`/`LagRangeModule`：AAC 已有包队列/暂停/概率等基础设施，但 RavenXD 的 `only_while_combat`/`flush_on_attack`/`pulse`/`max_packets` 等有部分未在桥接完整使用；需要逐项核对包级时序。

### 视觉 / HUD / UI
- RavenXD 的视觉模块更偏基础 ESP/Nametags/HUD；AAC 的 HUD/Vape ClickGUI/注入器面板已明显更完整。隐蔽性重点是：ESP/Chams/StorageESP 的 `through_walls`/`show_invisible`/颜色淡出等参数以及默认配置是否过于显眼。
- AAC 之前已补齐 ClickGUI/注入器视觉（t-809/t-810 合并），本审计不重复评价 UI。

## 建议的隐蔽性对齐顺序

1. **旋转层**：给 `GameApi` 增加 `mouseSensitivity()`，在 `AimAssistModule` 输出 yaw/pitch 前调用 `RotationUtil.fixSensitivity`（带可配置 jitter），同时复用到 SilentAura 的可见/静默旋转。
2. **Reach 真实化**：为 Vanilla/Forge/Lunar/CB 增加 `EntityRenderer.getMouseOver` / 射线覆盖钩子，按 RavenXD 的随机 `min..max` 与条件门控扩展瞄准目标；保留当前 `canReach` 作为附加门控。
3. **自动点击节奏**：给 `AutoClickerModule` 增加 RavenXD 风格的慢速相位和 occasionally extra pause（保持现有 burst/jitter 兼容）。
4. **Velocity / WTap / NoSlow 包级隐蔽**：已补 Velocity Cancel/Reverse/Jump、WTap silent 包重写、NoSlow NCP/INTERACT 与 slow_amount；下一步继续补齐其余桥接参数与目标过滤。
5. **设置接通审计**：以 `docs/RAVENXD_STEALTH_ALIGNMENT.md` 为清单，逐个消除“有 setting 但桥接未使用”的路径（Scaffold/FastPlace/FastBreak/MLG/AntiAFK/Backtrack 等）。
6. **缺失模块**：评估 `Disabler`、`AntiCheat`、`GhostHand`、`InvMove`、`Criticals`、`NoRotate` 是否纳入；其中 Disabler/AntiCheat 与具体服务端/反作弊版本强相关，需单独按版本实现并避免影响已有模块。

## 本次已同步的确定性修复

- `VanillaBridge.applyVelocity` 补上 `velocity.isOnlyWhileTargeting() && crosshairEntity() == null` 门控，与 `CbBridge` 对齐，避免开启 `only_while_targeting` 时非目标受伤也改动 motion。
