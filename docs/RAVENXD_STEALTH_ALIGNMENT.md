# RavenXD 隐蔽性对齐审计（2026-12-30）

参考源：`E:\personal\Temp\opencode\refs\RavenXD`（`openraven.ravenxd`，2026-12-30 本地工作树）。
对照范围：`modules/aac-core` 模块逻辑 + `modules/aac-game` 的 `VanillaBridge` / `CbBridge` 接线，重点看「隐蔽性（humanization / randomization / silent / packet ordering / 条件门控）」而不是单纯堆参数。

## 结论摘要

AAC 已有较完整的人性化基础设施（`AimNoise`、`ClickTiming`、`RotationPath`、`Rng`、`MouseSensitivity`、`RotationUtil`），但桥接与部分模块只使用了其中一部分。按 RavenXD 的隐蔽性标准，当前优先缺口如下：

| 优先级 | 项目 | RavenXD 做法 | AAC 现状 | 结论 |
| --- | --- | --- | --- | --- |
| P0 | 鼠标灵敏度 / GCD 对齐 | `RotationUtils.fixSensitivity` 把每次 yaw/pitch 增量量化到 `mouseSensitivity` 对应的最小步长，并可加 jitter | 已接入 `RotationUtil.fixYaw/fixPitch`；`GameApi.mouseSensitivity()` 由 Vanilla/CB 桥读取 GameSettings；用于 AimAssist 与 SilentAura 可见旋转 | 已对齐基础量化；仍缺 RavenXD 的随机 jitter 步进 |
| P0 | Reach | `ReachModule` 重写 `getMouseOver`/`rayTrace(min,max)`，按 `weaponOnly`/`movingOnly`/`sprintOnly`/`hitThroughBlocks` 扩展准星并随机采样距离 | 已补 Vanilla/Forge/Lunar/CB `getMouseOver` BEFORE_RETURN 钩子、`ReachTrace` 实体射线与 `objectMouseOver`/`pointedEntity` 覆写；`rayReach` 接入 min/max、概率、移动/冲刺/仅武器门控，保留 `canReach` 自动点击门控 | 已对齐核心射线扩展；仍缺 `getCollisionBorderSize` 动态值与物品展示框等非 Living 目标细节 |
| P0 | KillAura / SilentAura | RavenXD KillAura 1482 行：静默旋转、瞄准点选择、命中概率/延迟、自动格挡、目标过滤、发包顺序、随机化 | 已补目标预过滤（`isTargetEligible` 在进入 view pick 前过滤玩家/血量，避免最近无效目标阻塞次优目标）、随机旋转步进（目标点高斯抖动 + 7–16° 每步上限 + 0.45–0.80 比例 + 灵敏度量化）、AutoBlock 静默目标联动、swing→attack 发包顺序（移除 Vanilla 攻击后重复挥臂）；`SilentAuraModule` 现有 chance/delay/health/FOV/invisible/throughWalls 门控保留 | 部分对齐；仍缺显式服务端旋转包注入、自动格挡多模式（Interact/Swap/Dual）与目标排序/切换延迟 |
| P1 | AutoClicker 长周期节奏 | RavenXD 增加 0.7-2.2s 慢速阶段（80% 概率、1.1-1.25x 慢化）与 50-90ms 额外延迟（75% 概率），并随机 min/max CPS | 已加入 HUMAN+burst 模式的 0.7-2.2s 慢速相位与 50-90ms 额外延迟段；保留 LINEAR 模式的确定性 | 已对齐长周期波形 |
| P1 | Velocity | RavenXD 17 种模式（Normal/Standard/Jump/AAC5/AACZero/Buffer/Cancel/Reverse/Intave/Matrix/...），支持包级取消、buffer、jump、reverse、boost | 已补 CANCEL/REVERSE/JUMP 模式与 Vanilla `only_while_targeting` 门控；仍缺包级 Buffer/AACZero/Intave/Matrix 等 | 部分对齐 |
| P1 | WTap | RavenXD 支持 `silent` 模式（拦截 `C0BPacketEntityAction.START_SPRINTING`）与复位延迟、之间延迟、chance | 已新增 `SILENT` 模式（复用 mode 设置，保持 435 setting ID 不变）；`WtapSilentPacket` 在 `NetworkManager.sendPacket` 入口将客户端首个 START_SPRINTING 重写为 STOP_SPRINTING，并清/恢复 `EntityPlayerSP.serverSprintState` 让下一 tick 自然重发 START_SPRINTING；客户端保持疾跑不闪烁；复位延迟/between-reset/概率门控沿用既有逻辑；CB 映射新增 `C0BPacketEntityAction` 与 `serverSprintState` | 已对齐 silent 包级重置；仍缺 `players_only`/`disable_while_chasing` 目标过滤接线 |
| P1 | NoSlow | RavenXD VANILLA/NCP/INTERACT 模式 + bow/edibles/potions/sword 分类 + slow 百分比 | 已补 mode 选项 `NCP`/`INTERACT` 与 `slow_amount` 写入：`MovementInputFromOptions#updatePlayerMoveState` RETURN 钩子按 `(100-slow)/100 / 0.2` 预补偿原版物品使用减速；NCP 模式每 tick 发送 C07 RELEASE_USE_ITEM + C08 空 use 包；INTERACT 模式拦截准星指向方块时的 C08 use-item 包并重发真实方块放置 C08；CB 映射新增 MovementInputFromOptions/updatePlayerMoveState/C07/C08 | 已对齐核心减速写入与 NCP/INTERACT 基础帧；仍缺 RavenXD INTERACT 无方块时的静默旋转搜索与 placedOnBlock 多 tick 流程 |
| P1 | Timer | RavenXD 有 disableChatMenu、disableOnTeleport、resetOnInput、strafeOnly、随机 multiplier | AAC 有 LEGIT/STATIC、pulse/chance/onlyMoving/onlyCombat/pauseOnUse，但缺 chat/menu/teleport 保护 | 部分对齐，需补 stealth guard |
| P2 | Scaffold / BlockIn | RavenXD Scaffold 1301 行：rotation/tower/autoSwap/onlyMoving/放置校验/发包细节；BlockIn 也有顺序/rotation/filter | AAC 简化实现：只校验目标偏移后右键；`delay`/`tower`/`only_while_moving`/`auto_switch`/`block_filter`/`swing` 等在 CB/Vanilla 桥接中未完整使用 | 明显简化，隐蔽性与稳定性不足 |
| P2 | FastPlace / FastBreak | RavenXD FastPlace 用 delay/minHoldTime/blocksOnly/pitchCheck/allowLadders/autoSwap；FastMine 用 breakDelay/breakSpeed/ignoreShears | AAC 桥接只使用部分字段（blocksOnly/canPlace/canMine）；`min_hold_time`/`start_delay`/`apply_to`/`item_filter`/`tool_filter`/`break_damage` 等未完整接入 | 参数多但行为未对齐 |
| P2 | MLG / WaterBucket | RavenXD WaterBucket 有 silentAim（aimPitch 随机 81-84）、pickupWater、switchToItem | AAC 有 silent_aim/aim_pitch/restore_rotation/pickup_water 设置；CB/Vanilla 桥接目前只在已瞄准脚下时右键 | 设置与桥接未对齐 |
| P2 | AntiAFK | RavenXD 有随机间隔/随机 pitch/delta、随机方向、随机点击/切槽、碰撞检测跳跃 | AAC `AntiAfkModule` 有 interval/chance/pitch_range/swap_slot/move 等；CB/Vanilla 桥接主要只用 `shouldAct` + yaw/swing/jump | 部分设置闲置 |
| P2 | 缺失 stealth/disabler 模块 | RavenXD 有 `Disabler`（254 行）、`AntiCheat`（465 行）、`GhostHand`、`InvMove`、`Criticals`、`NoRotate` 等 | AAC 99 模块中无对应注册模块 | 结构缺口，需评估是否引入（尤其 Disabler/AntiCheat 的版本依赖很强） |

## 逐类对照要点

### Combat
- `AimAssistModule`（AAC）：已有 reaction、平滑路径、humanize、FOV/range/clickAim/invisible/team/throughWalls/weaponOnly；缺少 sensitivity/GCD 量化与 silent aim override。
- `AutoClickerModule`（AAC）：已有 CPS/jitter/Gaussian/burst/hesitation/chance/blockHit/clickOnDamage/breakBlocks/weaponOnly；缺少 RavenXD 慢速相位与 50-90ms 额外停顿。
- `ReachModule`（AAC）：只有 `canReach` 判定；`through_walls`/`weapon_only` 等条件只被 bridge 用于门控自动点击。RavenXD 是真正扩展射线并随机 min/max 距离。
- `VelocityModule`（AAC）：仅缩放 motion，不支持包级模式；CB/Vanilla 目前基于 hurtTime 增长触发。本次修复 Vanilla `only_while_targeting` 缺失检查。
- `WTapModule`：已有 chance/delay/reset_delay/delay_between_reset/playersOnly/disableWhileChasing；本轮以 `SILENT` 模式补齐 RavenXD 静默 sprint 包重写，`players_only`/`disable_while_chasing` 仍未接入桥接目标判断。
- `HitSelectModule`/`JumpResetModule`/`AutoBlockModule`：有基础门控与概率，但 RavenXD 的 packet 级重置/组合计数/自动格挡状态机更完善，需按隐蔽性逐个补包级行为。

### Movement
- `SprintModule`/`NoSlowModule`/`StrafeModule`/`SafeWalkModule`：AAC 核心判定较完整；NoSlow 已写入 `slow_amount` 并提供 NCP/INTERACT 包路径；SilentAura 已补随机步进与自动格挡联动但静默服务端旋转仍待加强。
- `ScaffoldModule`/`BlockInModule`：CB 已有目标偏移校验与右键放置，Vanilla 有更多世界方块检查；但 rotation/tower/onlyMoving/autoSwitch/timer/blockFilter/swing 未完整接通。
- `TimerModule`：AAC 有随机范围与脉冲，缺 chat/menu/teleport/input 防护；CB/Vanilla 均只写 Timer.timerSpeed。

### Player / Network
- `FastPlaceModule`/`FastBreakModule`：桥接只清零右键/方块延迟，未按 RavenXD 的 minHoldTime/startDelay/applyTo/blockFilter/toolFilter/breakDamage 限定。
- `MLGModule`：AAC 设置丰富，桥接简化；RavenXD 的 silent aim 瞄准角度与拾水流程未对齐。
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
