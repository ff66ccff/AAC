# AAC 模块参考

这里记录 Minecraft 1.8.9 中由 `Modules.createAll()` 注册的 39 个模块。模块核心通过 `GameApi` 暴露决策与操作接口；对应单元测试可用 `FakeGame` 提供游戏状态与操作替身。`RootState.start()` 在模块管理器为空时调用 `Modules.register(manager)` 注册。

## 模块总表

| 模块 id | 名称（EN / 中文） | 分类 | 一句话行为 | 关键 hook / 入口 |
| --- | --- | --- | --- | --- |
| `aim_assist` | Aim Assist / 瞄准辅助 | `COMBAT`（战斗） | 将视角逐步转向目标提供者返回的角度。 | `onTick`、`onWorldLeave` |
| `auto_clicker` | Auto Clicker / 自动点击 | `COMBAT`（战斗） | 按设定频率在 tick 内发出左键点击请求。 | `onTick` |
| `hit_select` | Hit Select / 命中选择 | `COMBAT`（战斗） | 根据模式和本地玩家受伤后的时间窗口决定是否放行攻击。 | `onDamage`、`shouldAttack`、`onWorldLeave` |
| `w_tap` | W-Tap / 疾跑重置 | `COMBAT`（战斗） | 收到攻击事件后按条件取消一次疾跑。 | `onAttack`、`onTick`、`onWorldLeave` |
| `velocity` | Velocity / 击退控制 | `COMBAT`（战斗） | 受伤计时上升时按水平、垂直比例缩放玩家运动。 | `shouldModify`、`modify`、桥接 tick |
| `no_hit_delay` | No Hit Delay / 无攻击延迟 | `COMBAT`（战斗） | 按模式和 tick 延迟决定桥接是否放行左键攻击。 | `onAttack`、`canAttack`、`onWorldLeave` |
| `reach` | Reach / 攻击距离 | `COMBAT`（战斗） | 按固定值或随机距离及概率判断目标是否在可攻击范围内。 | `canReach`、`effectiveReach`、`onWorldLeave` |
| `right_clicker` | Right Clicker / 自动右键 | `COMBAT`（战斗） | 按 CPS、使用键条件及概率定时请求右键。 | `onTick`、`onEnable`、`onDisable` |
| `triggerbot` | Triggerbot / 准星触发攻击 | `COMBAT`（战斗） | 根据桥接提供的准星目标、距离、按键、间隔和概率决定是否攻击。 | `onTarget`、`shouldAttack`、`onWorldLeave` |
| `anti_bot` | Anti Bot / 反假人 | `COMBAT`（战斗） | 按所选规则检查候选实体快照是否疑似假人。 | `isBot` |
| `anti_fireball` | Anti Fireball / 反火球 | `COMBAT`（战斗） | 根据距离、速度、tick 间隔和概率判断是否攻击火球。 | `shouldAttack`、`onWorldLeave` |
| `sprint` | Sprint / 疾跑 | `MOVEMENT`（移动） | 满足模式条件且尚未疾跑时请求开启疾跑。 | `onTick`、`onWorldLeave` |
| `strafe` | Strafe / 空中转向 | `MOVEMENT`（移动） | 按模式缩放前后、横向输入分量。 | `adjustMotion` |
| `no_jump_delay` | No Jump Delay / 取消跳跃间隔 | `MOVEMENT`（移动） | 按记录的跳跃 tick 与延迟设置判断是否放行跳跃。 | `canJump`、`onJump`、`onWorldLeave` |
| `fake_lag` | Fake Lag / 模拟延迟 | `MOVEMENT`（移动） | 提供延迟时长并按战斗条件和概率判断是否应用模拟延迟。 | `lagMillis`、`shouldLag` |
| `bridge_assist` | Bridge Assist / 搭桥辅助 | `MOVEMENT`（移动） | 根据地面、移动方向和延迟条件提供潜行/放置辅助判断。 | `shouldSneak`、`placeEnabled` |
| `scaffold` | Scaffold / 搭路 | `MOVEMENT`（移动） | 结合模式、延迟及概率提供自动放置决策和搭塔选项。 | `shouldPlace` |
| `anti_afk` | Anti AFK / 防挂机 | `MOVEMENT`（移动） | 按间隔及模式决定是否执行防挂机动作。 | `shouldAct`、`onWorldLeave` |
| `auto_pearl` | Auto Pearl / 自动珍珠 | `MOVEMENT`（移动） | 按敌人距离、下落状态、冷却及概率决定是否使用珍珠。 | `shouldThrow`、`markUsed` |
| `block_in` | Block In / 快速围方块 | `MOVEMENT`（移动） | 按模式、方块数、延迟和概率判断是否执行围护放置。 | `shouldPlace`、`onWorldLeave` |
| `timer` | Timer / 计时器 | `MOVEMENT`（移动） | 提供静态或随机游戏 tick 速度倍率。 | 设置读取接口 |
| `fullbright` | Fullbright / 夜视亮度 | `RENDER`（渲染） | 启用时提高 `GameSettings.gammaSetting`，可选夜视模式。 | `targetGamma`、`gammaToApply`、桥接 tick |
| `tracers` | Tracers / 实体连线 | `RENDER`（渲染） | 按实体类型、距离和视线条件筛选应绘制的目标。 | `shouldDraw` |
| `hitboxes` | Hitboxes / 碰撞箱 | `RENDER`（渲染） | 按实体类型、模式和视线条件提供碰撞箱绘制判断。 | `shouldDraw` |
| `auto_armor` | Auto Armor / 自动穿甲 | `INVENTORY`（物品栏） | 根据装备条件和候选防具数据判断是否穿戴或替换。 | `shouldEquip`、`shouldSwap` |
| `auto_tool` | Auto Tool / 自动选工具 | `INVENTORY`（物品栏） | 根据工具等级、耐久和挖掘状态选择/切换工具栏槽位。 | `bestSlot`、`shouldSwitch` |
| `throw_pot` | Throw Potion / 自动投药 | `INVENTORY`（物品栏） | 按生命值、治疗药水数量、间隔和概率决定是否投药。 | `shouldThrow`、`markUsed` |
| `auto_heal` | Auto Heal / 自动治疗 | `INVENTORY`（物品栏） | 按生命值、治疗物品数量、持有条件和冷却判断是否治疗。 | `shouldHeal`、`onWorldLeave` |
| `auto_totem` | Auto Totem / 自动不死图腾 | `INVENTORY`（物品栏） | 按生命值、图腾库存、模式和冷却判断是否装备图腾。 | `shouldEquipTotem`、`onWorldLeave` |
| `auto_eat` | Auto Eat / 自动进食 | `INVENTORY`（物品栏） | 按饥饿值、食物库存、持有状态和冷却判断是否进食。 | `shouldEat`、`onWorldLeave` |
| `chest_stealer` | Chest Stealer / 快速搜箱 | `INVENTORY`（物品栏） | 从候选容器槽位中选择符合价值、冷却和概率条件的物品。 | `nextSlot`、`onWorldLeave` |
| `refill` | Refill / 自动补充 | `INVENTORY`（物品栏） | 低于阈值时判断补充时机，并选择下一个非空候选槽位。 | `shouldRefill`、`nextSlot` |
| `chat_spammer` | Chat Spammer / 聊天刷屏 | `WORLD`（世界） | 按间隔从多行文本中顺序或随机返回下一条消息。 | `nextMessage`、`isReady` |
| `fast_place` | Fast Place / 快速放置 | `WORLD`（世界） | 记录使用 tick，并按模式和延迟判断是否允许放置。 | `onUse`、`canPlace` |
| `fastbreak` | Fast Break / 快速破坏 | `WORLD`（世界） | 记录挖掘 tick，并按模式和延迟判断是否允许继续破坏。 | `onMine`、`canMine` |
| `time_changer` | Time Changer / 时间调整 | `WORLD`（世界） | 提供预设或自定义世界时间及覆盖开关。 | `worldTime`、`overridesTime` |
| `weather_changer` | Weather Changer / 天气调整 | `WORLD`（世界） | 提供晴雨雷暴强度及天气覆盖开关。 | `rainStrength`、`overridesWeather` |
| `auto_respawn` | Auto Respawn / 自动重生 | `WORLD`（世界） | 按死亡界面起始 tick、延迟和概率判断是否请求重生。 | `shouldRespawn`、`onWorldLeave` |
| `auto_reconnect` | Auto Reconnect / 自动重连 | `WORLD`（世界） | 按断开/踢出条件、时间间隔和概率判断是否重连。 | `shouldReconnect`、`onReconnected` |

## 模块详情

章节顺序与 `Modules.createAll()` 一致。表中的默认值来自各模块的 `Setting` 声明；新建的 `AacModule` 实例默认关闭。`NUMBER` 按范围和步长处理，`MODE` 按表中顺序列出选项；`visibleWhen(...)` 只控制设置是否显示，不会删掉或重置设置。

### 1. Aim Assist（`aim_assist`）

启用且在世界中时，`onTick` 向 `TargetProvider` 请求以度为单位的 `{yaw, pitch}`。无目标、返回数组不足两项或任一角度为 `NaN` 时清空跟踪；切换启用状态或离开世界也会清空。Yaw 使用最短角差，目标 pitch 限制在 −90° 到 90°；关闭 `vertical` 时，距离计算不计俯仰误差，也不写入 pitch。`range` 比较的是两个轴角差的欧氏长度，超过时放弃当前跟踪。

首次捕获目标，或目标相比上一 tick 的目标在任一轴变化超过 3° 时，重建跟踪并抽取反应延迟：`reaction × (1 + 均匀随机值)`，随机值约在 −0.3 到 0.3 之间。延迟和路径采样都用 `game.tickCount()` 的差值计时，固定按 1 tick = 50 ms 换算。等待期间不沿路径转动；若合成误差已小于 0.05°，则直接收尾，不必等完延迟。

- `HUMAN`：创建 `RotationPath`，每 tick 采样一次。轨迹按角距离与速度定时，结合平滑插值、`AimNoise` 提供的次轴微扰，以及可能出现的主轴过冲。小幅目标变化不会立即重建已有路径。
- `NONE`：沿当前角差直线前进，常规步进上限为每 tick `speed × 0.05` 度。剩余角差不超过一步时直接对齐；步进后也可能再加上小于 0.05° 的收尾修正。两种模式都会在误差小于该阈值时结束当前路径。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `speed` | `NUMBER` | 120 | 30–600 °/s，步长 5 | 始终 |
| `smoothness` | `NUMBER` | 0.65 | 0–1，步长 0.05 | `humanize = HUMAN` |
| `range` | `NUMBER` | 25 | 5–180°，步长 1 | 始终 |
| `vertical` | `BOOL` | `true` | `true` / `false` | 始终 |
| `humanize` | `MODE` | `HUMAN` | `HUMAN` / `NONE` | 始终 |
| `reaction` | `NUMBER` | 0.14 | 0–0.5 秒，步长 0.01 | 始终 |

测试：[`AimAssistModuleTest.java`][aim-test] 覆盖双轴收敛、角度范围、线性步进、首 tick 反应等待、关闭纵向、目标消失和重新捕获、跨 ±180°、模块关闭和默认提供者无动作。

### 2. Auto Clicker（`auto_clicker`）

`onTick` 仅在启用且在世界中时工作。按住攻击键，或关闭 `only_while_holding`，即进入活动状态。时间源默认是 `System.nanoTime()`，测试可注入虚拟时钟；没有后台线程，也不休眠。每次从不活动变为活动，先等待随机的 60–130 ms（两种模式皆如此）；若要求按住攻击键，松开后会重置计时，下一次活动重新等待。

累积器比较 `now - lastClickNanos` 与 `nextIntervalNanos`。时间足够时调用 `game.leftClick()`，并把计划时间戳推进一个已消耗的间隔，而不是直接设为当前时间，因此平时会保留剩余时间。每 tick 最多请求 3 次点击；达到上限后若仍欠至少一个间隔，就把计划时间戳设为 `now`，丢弃积压。`clickCount()` 统计自上次启用以来发出的请求，`lastCps()` 用最近一秒的请求记录估算 CPS；它们不统计实际命中。

- `LINEAR`：以 `1e9 / cps` 纳秒为基准，加上幅度由 `jitter` 指定的均匀扰动，间隔不低于 1 ms。
- `HUMAN` 且开启 `burst`：用 `ClickTiming.burst(...)` 生成一组 3–6 个间隔，逐个取用，耗尽再生成。模型可在间隔中加入短暂停顿，并避免组内相邻间隔过于接近；`burst` 不会取消每 tick 的点击上限。
- `HUMAN` 且关闭 `burst`：逐次用 `ClickTiming.CpsDistribution` 采样，模型会补偿短暂停顿对平均间隔的影响。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `cps` | `NUMBER` | 12 | 1–30 次/秒，步长 0.5 | 始终 |
| `jitter` | `NUMBER` | 0.18 | 0–0.6（比例），步长 0.01 | 始终 |
| `only_while_holding` | `BOOL` | `true` | `true` / `false` | 始终 |
| `humanize` | `MODE` | `HUMAN` | `HUMAN` / `LINEAR` | 始终 |
| `burst` | `BOOL` | `true` | `true` / `false` | `humanize = HUMAN` |

测试：[`AutoClickerModuleTest.java`][click-test] 用虚拟时钟及固定种子的 `Rng` 覆盖约定 CPS、关闭模块、按键门槛、松键后首击等待、两种间隔模式和无 burst 路径、单 tick 上限、最近一秒 CPS，以及重新启用时的状态重置。

### 3. Hit Select（`hit_select`）

核心模块不在 `onTick` 中发起或取消攻击，而是由调用方查询 `shouldAttack(game)`。模块关闭或 `game == null` 时始终返回 `true`；否则 `ALWAYS` 返回 `true`，`NEVER` 返回 `false`。只有 `DYNAMIC` 会再检查 `inWorld()`，不在世界中即放行。在世界中的规则如下：

- `only_while_hurt = true`：`hurtTime <= 0` 时放行；否则用 `10 - min(10, hurtTime)` 估算已经过去的 tick，达到 `wait_ticks` 才放行。该分支不使用 `onDamage` 的记录。
- `only_while_hurt = false`：如果 `onDamage` 记录过受伤 tick，则在 `game.tickCount() - hurtSinceTick >= wait_ticks` 时放行，即使 `hurtTime` 已经归零。如果没有记录，则在 `hurtTime > 0` 时用上面的估算公式，否则放行。关闭模块或离开世界会清掉记录。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `DYNAMIC` | `DYNAMIC` / `ALWAYS` / `NEVER` | 始终 |
| `wait_ticks` | `NUMBER` | 3 | 1–10 tick，步长 1 | `mode = DYNAMIC` |
| `only_while_hurt` | `BOOL` | `true` | `true` / `false` | `mode = DYNAMIC` |

测试：[`HitSelectModuleTest.java`][hit-test] 覆盖受伤窗口的边界、无伤放行、固定模式、`onDamage` 记时、关闭优先、设置可见性、离开世界后的清理和 `DYNAMIC` 在世界外的行为。

### 4. W-Tap（`w_tap`）

`onAttack` 仅在模块启用、在世界中、前进键按住、已在疾跑且没有待处理窗口时尝试，抽中 `chance` 后设置倒计时。`SPRINT_RESET` 固定为 1 tick，`WTAP` 使用 `delay`。第一次处理窗口的 `onTick` 调用一次 `setSprinting(false)`，包括这一次在内，每次处理都将倒计时减一。窗口内不会重复取消疾跑，也不接受新的重置；窗口结束时不会主动开启疾跑。启用、关闭及离开世界时清空待处理窗口。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `SPRINT_RESET` | `WTAP` / `SPRINT_RESET` | 始终 |
| `delay` | `NUMBER` | 2 | 1–5 tick，步长 1 | `mode = WTAP` |
| `chance` | `NUMBER` | 0.8 | 0–1（概率），步长 0.05 | 始终 |

测试：[`WTapModuleTest.java`][wtap-test] 覆盖触发条件、两种模式的窗口长度、窗口后可再次疾跑、零概率、关闭与离开世界，以及每次窗口只调用一次 `setSprinting(false)`。

### 5. Velocity（`velocity`）

模块关闭、游戏对象为空或不在世界中时，`shouldModify(game)` 返回 `false`。启用且在世界中时按 `chance` 抽样；只有抽中才允许桥接应用缩放。`modify(motionX, motionZ, motionY)` 返回新的 `{x, z, y}` 数组，不直接修改输入。水平运动同时缩放 X、Z，垂直运动缩放 Y。

`STATIC` 使用固定的 `horizontal / 100`；`LEGIT` 在该比例上加入 −0.03 到 0.03 的随机扰动，再限制到 `[0, 1]`。垂直比例始终为 `vertical / 100`。离开世界时重新播种随机源。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `horizontal` | `NUMBER` | 75 | 0–100%，步长 5 | 始终 |
| `vertical` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |
| `mode` | `MODE` | `LEGIT` | `LEGIT` / `STATIC` | 始终 |

测试：[`VelocityModuleTest.java`][velocity-test] 覆盖关闭或空游戏、零概率和满概率、静态模式的三轴缩放、`LEGIT` 的随机水平范围、两种模式的差异，以及离开世界时重新播种不抛异常。

### 6. No Hit Delay（`no_hit_delay`）

模块关闭、游戏对象为空或不在世界中时，`canAttack(game)` 返回 `true`。`ALWAYS` 始终放行；`LEGIT` 记录启用模块收到的 `onAttack` 所在 tick，只有距离上次记录达到 `delay_ticks` 才放行。尚未记录攻击时直接放行，并将 `ticksSinceAttack` 报为 `Long.MAX_VALUE`。关闭模块或离开世界会清除记录。

该模块本身只提供门控判断。`VanillaBridge.leftClick()` 在调用原版 `clickMouse` 前查询它；不允许时直接返回，允许时才继续左键调用和攻击事件分发。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `LEGIT` | `LEGIT` / `ALWAYS` | 始终 |
| `delay_ticks` | `NUMBER` | 0 | 0–4 tick，步长 1 | `mode = LEGIT` |

测试：[`NoHitDelayModuleTest.java`][no-hit-delay-test] 覆盖 `ALWAYS`、零延迟、两 tick 延迟、没有攻击记录、tick 计时、关闭或世界外放行，以及关闭和离开世界后的状态清理。

### 7. Sprint（`sprint`）

`onTick` 在启用且处于世界中时检查前进键和疾跑状态。`LEGIT` 在按住前进键时请求疾跑；`keep_on_slow` 开启时，松开前进键后若仍在疾跑，就仍视为想疾跑。这里没有读取移动速度，也没有延时窗口。`ALWAYS` 在按住前进键或 `only_forward` 已关闭时请求疾跑。

只有想疾跑且当前未疾跑才调用 `setSprinting(true)`。模块只请求开启，不会因松键、条件不满足或模块关闭而主动取消疾跑。`sprintRequests()` 统计请求次数。`onWorldLeave` 将计数清零；若离开世界时模块已关闭，就不会收到该事件，计数会保留。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `LEGIT` | `LEGIT` / `ALWAYS` | 始终 |
| `keep_on_slow` | `BOOL` | `false` | `true` / `false` | `mode = LEGIT` |
| `only_forward` | `BOOL` | `true` | `true` / `false` | `mode = ALWAYS` |

测试：[`SprintModuleTest.java`][sprint-test] 覆盖两种模式的前进键条件、`keep_on_slow`、已疾跑时不重复请求、请求计数和离开世界后的清零，以及关闭或世界外不请求疾跑。

### 8. Strafe（`strafe`）

`adjustMotion(forwardPressed, strafePressed)` 是输入变换。记原始前后分量为 `F`、横向分量为 `S`、`factor` 为 `f`；每次都返回新的 `{forward, strafe}` 数组：

- 模块关闭：`{F, S}`。
- `NORMAL`，或 `ADAPTIVE` 但至少一个分量为零：`{F × f, S × f}`。
- `ADAPTIVE` 且两个分量都非零：`{F × f, S × (1 + 0.25 × f)}`；横向用后一条公式替代普通缩放，保留原输入的正负号。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `ADAPTIVE` | `NORMAL` / `ADAPTIVE` | 始终 |
| `factor` | `NUMBER` | 1.0 | 0.5–1.5，步长 0.05 | 始终 |

测试：[`StrafeModuleTest.java`][strafe-test] 直接测试输入与输出，覆盖双轴增强及其系数、零分量、`NORMAL`、关闭时原样返回和负值分量。

### 9. Fullbright（`fullbright`）

启用时，`targetGamma()` 返回当前模式要求的亮度；关闭时返回 `1.0`。`GAMMA` 返回 `gamma`，`NIGHT_VISION` 返回 `16.0`。`gammaToApply(originalGamma)` 在关闭时原样返回；启用的 `GAMMA` 模式返回原亮度与设置值中的较大者，`NIGHT_VISION` 直接返回 `16.0`。夜视请求只有在模块启用、模式为 `NIGHT_VISION` 且 `night_vision` 为真时成立。

`VanillaBridge` 在 tick 中绑定 `GameSettings.gammaSetting`，首次读取时保存原始亮度；模块启用时写入 `gammaToApply(originalGamma)`，关闭后若当前值不同则恢复原始亮度。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `GAMMA` | `GAMMA` / `NIGHT_VISION` | 始终 |
| `gamma` | `NUMBER` | 10 | 1–16，步长 0.5 | `mode = GAMMA` |
| `night_vision` | `BOOL` | `true` | `true` / `false` | `mode = NIGHT_VISION` |

测试：[`FullbrightModuleTest.java`][fullbright-test] 覆盖关闭时原亮度、GAMMA 与 NIGHT_VISION 的目标亮度和应用亮度、模式切换，以及夜视设置和可见性条件。

### 10. Tracers（`tracers`）

`shouldDraw(...)` 只有在模块启用、距离为有限正数且不超过 `distance` 时才可能返回 `true`。`players_only` 开启时拒绝非玩家；`through_walls` 关闭时拒绝没有视线的目标。颜色由 `color` 直接作为 ARGB 值返回。模块源码只负责筛选条件和保存绘制选项，当前章节没有对应的游戏实体绘制调用。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `color` | `COLOR` | `0xFF00FF00` | ARGB 颜色 | 始终 |
| `players_only` | `BOOL` | `true` | `true` / `false` | 始终 |
| `through_walls` | `BOOL` | `false` | `true` / `false` | 始终 |
| `distance` | `NUMBER` | 64 | 8–256 blocks，步长 4 | 始终 |
| `width` | `NUMBER` | 1.5 | 0.5–4，步长 0.5 | 始终 |

测试：[`EspTracersModuleTest.java`][tracers-test] 覆盖默认颜色和各设置边界，以及启用状态、距离、玩家类型、视线和穿墙选项对筛选结果的影响。

### 11. Reach（`reach`）

`canReach(distance, game)` 仅在启用、处于世界中、距离为正且通过 `chance` 抽样后才比较有效距离。`STATIC` 使用 `range`；`LEGIT` 每次调用 `effectiveReach()` 都从 `min` 到 `max` 均匀抽样。离开世界会重置随机源。此类提供桥接决策，不自行查找目标或发送攻击。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `LEGIT` | `LEGIT` / `STATIC` | 始终 |
| `range` | `NUMBER` | 3.1 | 3.0–4.0 格，步长 0.05 | `mode = STATIC` |
| `min` | `NUMBER` | 3.0 | 3.0–3.5 格，步长 0.05 | `mode = LEGIT` |
| `max` | `NUMBER` | 3.2 | 3.0–4.0 格，步长 0.05 | `mode = LEGIT` |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |

测试：[`ReachModuleTest.java`][reach-test] 覆盖模式范围、距离边界、概率、世界状态和随机范围。

### 12. Right Clicker（`right_clicker`）

启用且在世界中时，按住使用键（或关闭 `only_while_use`）才进入点击计时。首次满足条件只初始化时间和间隔；之后以 `cps` 为基准、乘以 0.8–1.2 的随机系数累计间隔，每 tick 最多处理两次到期机会，每次再按 `chance` 决定是否调用 `rightClick()`。`delay_ticks` 当前虽注册并可配置，但模块判断未读取它。启停或离开世界会清空计时。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `cps` | `NUMBER` | 10 | 1–20 次/秒，步长 0.5 | 始终 |
| `only_while_use` | `BOOL` | `true` | `true` / `false` | 始终 |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |
| `delay_ticks` | `NUMBER` | 0 | 0–5 tick，步长 1 | 始终 |

测试：[`RightClickerModuleTest.java`][right-clicker-test] 覆盖使用键门槛、计时/CPS、概率及状态重置。

### 13. Triggerbot（`triggerbot`）

桥接先用 `onTarget` 提交单个准星目标快照及 tick；目标存在且距离不超过 `range` 才保留。`shouldAttack` 再检查启用状态、世界、可选使用键、距上次获准攻击的 tick 延迟和概率；获准后记录 tick。`SINGLE` 与 `MULTI` 在核心判断中相同，因为输入一次只有一个目标快照。关闭或离开世界清除状态。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `SINGLE` | `SINGLE` / `MULTI` | 始终 |
| `range` | `NUMBER` | 3.2 | 1–5 格，步长 0.1 | 始终 |
| `delay` | `NUMBER` | 0 | 0–5 tick，步长 1 | 始终 |
| `only_while_holding` | `BOOL` | `false` | `true` / `false` | 始终 |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |

测试：[`TriggerBotModuleTest.java`][triggerbot-test] 覆盖目标快照、距离、按键、攻击间隔、概率及清理。

### 14. Anti Bot（`anti_bot`）

`isBot` 接收桥接整理出的候选事实，不自行枚举实体。未启用、候选为空或不在世界中时不标记。所有模式先排除名称格式无效者；`HYPIXEL` 还检查 ping 与存在 tick（少于 10）；`HYPIXEL_2` 再检查盔甲和异 UUID 重名；`CUSTOM` 检查存在 tick 是否小于 `ticks`，并可按 `only_ground` 检查 `movesErratically` 这一桥接近似事实。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `HYPIXEL` | `HYPIXEL` / `HYPIXEL_2` / `CUSTOM` | 始终 |
| `only_ground` | `BOOL` | `false` | `true` / `false` | `mode = CUSTOM` |
| `ticks` | `NUMBER` | 20 | 0–200 tick，步长 5 | `mode = CUSTOM` |

测试：[`AntiBotModuleTest.java`][anti-bot-test] 覆盖三种规则、候选字段、启用状态和世界条件。

### 15. Anti Fireball（`anti_fireball`）

`shouldAttack` 要求模块启用、处于世界中、火球距离为正且不超过 `range`、速度为正；距上次获准攻击至少 `delay` tick 后，再按 `chance` 抽样并记录当前 tick。`mode` 当前未参与判断，`LEGIT` 与 `AGGRESSIVE` 的核心行为相同。关闭或离开世界清除攻击计时。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `LEGIT` | `LEGIT` / `AGGRESSIVE` | 始终 |
| `range` | `NUMBER` | 6 | 2–16 格，步长 0.5 | 始终 |
| `delay` | `NUMBER` | 1 | 0–10 tick，步长 1 | 始终 |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |

测试：[`AntiFireballModuleTest.java`][anti-fireball-test] 覆盖距离、速度、间隔、概率、模式设置及状态重置。

### 16. No Jump Delay（`no_jump_delay`）

`canJump` 在模块关闭、游戏不可用/不在世界或跳跃键未按下时放行；否则要求距上次记录跳跃达到 `delay`。放行时即记录当前 tick；`onJump` 可记录桥接确认的跳跃。未记录时 `ticksSinceJump` 返回 `Long.MAX_VALUE`。关闭或离开世界清除记录。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `delay` | `NUMBER` | 0 | 0–10 tick，步长 1 | 始终 |

测试：[`NoJumpDelayModuleTest.java`][no-jump-delay-test] 覆盖键位门槛、延迟边界、首次跳跃和记录清理。

### 17. Fake Lag（`fake_lag`）

`shouldLag` 只检查启用状态、世界状态、可选战斗条件和概率；`lagMillis` 单独返回延迟时长。`STATIC` 返回 `delay`，`DYNAMIC` 在 `min` 与 `max` 排序后的闭区间内抽取整数毫秒。此模块不自行延迟网络包。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `DYNAMIC` | `STATIC` / `DYNAMIC` | 始终 |
| `delay` | `NUMBER` | 300 | 50–1000 ms，步长 50 | `mode = STATIC` |
| `min` | `NUMBER` | 200 | 50–1000 ms，步长 50 | `mode = DYNAMIC` |
| `max` | `NUMBER` | 600 | 50–1000 ms，步长 50 | `mode = DYNAMIC` |
| `only_while_combat` | `BOOL` | `false` | `true` / `false` | 始终 |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |

测试：[`FakeLagModuleTest.java`][fake-lag-test] 覆盖两种时长模式、战斗门槛、概率和未启用/世界外行为。

### 18. Bridge Assist（`bridge_assist`）

`shouldSneak` 仅在模块启用、世界有效、`sneak` 开启且玩家在地面时工作。`NORMAL` 要求只向后移动，`REVERSE` 要求只向前移动；满足方向且距上次触发达到 `delay` 后返回真并记录 tick。`placeEnabled` 提供基础可用性判断。关闭会清除延迟记录。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `NORMAL` | `NORMAL` / `REVERSE` | 始终 |
| `sneak` | `BOOL` | `true` | `true` / `false` | 始终 |
| `delay` | `NUMBER` | 0 | 0–5 tick，步长 1 | 始终 |

测试：[`BridgeAssistModuleTest.java`][bridge-assist-test] 覆盖地面、方向、延迟、启用和潜行开关。

### 19. Scaffold（`scaffold`）

`shouldPlace` 要求模块启用、处于世界中且玩家 Y 坐标有限并近似整数（核心以此判断在地面），随后检查概率和 tick 延迟。静态工具方法计算脚下方块、朝向方块中心的 yaw/pitch，以及扩展放置的方形偏移。`rotation`、`expand`、`swing`、`tower` 是选项数据；本模块的 `shouldPlace` 本身不读取这些选项，也不执行放置。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `NORMAL` | `NORMAL` / `TOWER` | 始终 |
| `rotation` | `MODE` | `STATIC` | `NONE` / `STATIC` | 始终 |
| `expand` | `NUMBER` | 0 | 0–2，步长 1 | 始终 |
| `delay` | `NUMBER` | 0 | 0–5 tick，步长 1 | 始终 |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |
| `swing` | `BOOL` | `true` | `true` / `false` | 始终 |
| `tower` | `BOOL` | `true` | `true` / `false` | 始终 |

测试：[`ScaffoldModuleTest.java`][scaffold-test] 覆盖放置门槛、概率/延迟、脚下坐标、朝向和扩展偏移。

### 20. Anti AFK（`anti_afk`）

`shouldAct` 首次调用只启动单调时钟计时；经过 `interval` 秒后才返回真并推进时间。启用且在世界中才工作。`nextYaw` 在 `LEGIT` 下于当前 yaw 上加 `−rotate` 到 `+rotate` 的随机偏移，在 `STATIC` 下固定加 `rotate`，并归一化到 −180° 到 180°。`jump` 与 `swing` 是设置项，核心不执行这两种动作。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `LEGIT` | `LEGIT` / `STATIC` | 始终 |
| `interval` | `NUMBER` | 20 | 5–60 秒，步长 1 | 始终 |
| `jump` | `BOOL` | `true` | `true` / `false` | 始终 |
| `swing` | `BOOL` | `true` | `true` / `false` | 始终 |
| `rotate` | `NUMBER` | 15 | 0–45°，步长 5 | 始终 |

测试：[`AntiAfkModuleTest.java`][anti-afk-test] 覆盖首次等待、间隔、世界条件、旋转模式与角度归一化。

### 21. Auto Pearl（`auto_pearl`）

`shouldThrow` 要求启用、世界有效、有珍珠、最近敌人距离为正且达到设置的最小距离（源码条件为距离不得小于 `distance`）、可选的下落条件通过、冷却结束且概率命中。成功时记录当前 tick。`mode` 与 `sneaking` 参数目前未参与核心判断。启停及离开世界会清除冷却。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `SMART` | `LEGIT` / `SMART` | 始终 |
| `distance` | `NUMBER` | 8 | 1–32 格，步长 0.5 | 始终 |
| `delay` | `NUMBER` | 2 | 0–10 tick，步长 1 | 始终 |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |
| `only_while_falling` | `BOOL` | `false` | `true` / `false` | 始终 |

测试：[`AutoPearlModuleTest.java`][auto-pearl-test] 覆盖库存、距离、下落门槛、概率、延迟与状态重置。

### 22. Block In（`block_in`）

`shouldPlace` 要求启用并处于世界中，检查距上次成功判断的 tick 是否达到 `delay`，再按 `chance` 抽样；成功才更新计时。`offsetOffsets(blocks)` 返回固定顺序的周边 `dx,dz` 偏移对，最多八个。`mode` 当前未参与决策；`blocks` 用于偏移辅助方法的参数，并非该方法自动读取设置。关闭或离开世界清除计时。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `SURROUND` | `SURROUND` / `OP` | 始终 |
| `delay` | `NUMBER` | 0 | 0–5 tick，步长 1 | 始终 |
| `blocks` | `NUMBER` | 2 | 1–4，步长 1 | 始终 |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |

测试：[`BlockInModuleTest.java`][block-in-test] 覆盖偏移顺序、模式设置、概率、延迟及状态清理。

### 23. Timer（`timer`）

`speedMultiplier(game)` 在模块关闭、游戏为空或不在世界时返回 `1.0`；启用时先按 `chance` 抽样，未命中也返回 `1.0`。`STATIC` 返回 `speed`；`LEGIT` 在 `min` 与 `max` 排序后的范围内随机取倍率。核心仅提供倍率决策。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `LEGIT` | `LEGIT` / `STATIC` | 始终 |
| `speed` | `NUMBER` | 1.05 | 1.0–2.0×，步长 0.05 | `mode = STATIC` |
| `min` | `NUMBER` | 1.0 | 0.5–1.5×，步长 0.05 | `mode = LEGIT` |
| `max` | `NUMBER` | 1.1 | 0.5–2.0×，步长 0.05 | `mode = LEGIT` |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |

测试：[`TimerModuleTest.java`][timer-test] 覆盖关闭/世界外倍率、概率、静态倍率及随机区间。

### 24. Hitboxes（`hitboxes`）

`shouldDraw(isPlayer, hasLineOfSight)` 要求模块启用；`players_only` 开启时只允许玩家，`NORMAL` 不扩大碰撞箱、`EXPAND` 使用 `expand` 扩大量。`color` 保存绘制颜色。该类提供绘制选项和筛选判断，本身不执行实体渲染。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `EXPAND` | `NORMAL` / `EXPAND` | 始终 |
| `expand` | `NUMBER` | 0.1 | 0–0.5，步长 0.01 | `mode = EXPAND` |
| `players_only` | `BOOL` | `true` | `true` / `false` | 始终 |
| `color` | `COLOR` | `0xFFFF0000` | ARGB 颜色 | 始终 |

测试：[`HitboxesModuleTest.java`][hitboxes-test] 覆盖模式、玩家筛选、扩展量及颜色设置。

### 25. Auto Armor（`auto_armor`）

`shouldEquip` 可选地要求玩家生命值低于 10，再比较候选与当前装备评分；评分由防御点、材料等级、耐久比例和不可破坏属性组成。`shouldSwap` 只在启用、世界有效、候选分数严格更高且冷却结束时允许，并记录 tick。关闭或离开世界重置冷却。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `LEGIT` | `LEGIT` / `SWAP` | 始终 |
| `delay` | `NUMBER` | 2 | 0–10 tick，步长 1 | 始终 |
| `only_while_low` | `BOOL` | `false` | `true` / `false` | 始终 |

测试：[`AutoArmorModuleTest.java`][auto-armor-test] 覆盖评分、低血量限制、优劣比较、延迟和世界状态。

### 26. Auto Tool（`auto_tool`）

`bestSlot` 在启用且数组有效时，从达到所需工具等级且耐久大于零的槽位中选择耐久最高者；并列保留先遇到的槽位。`shouldSwitch` 要求启用、世界有效、目标槽位不同且切换冷却结束。`mode` 与 `only_while_mining` 当前未被这两个核心方法读取。关闭或离开世界清除冷却。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `LEGIT` | `LEGIT` / `ALWAYS` | 始终 |
| `only_while_mining` | `BOOL` | `true` | `true` / `false` | 始终 |
| `delay` | `NUMBER` | 1 | 0–5 tick，步长 1 | 始终 |

测试：[`AutoToolModuleTest.java`][auto-tool-test] 覆盖工具等级/耐久选择、切换条件、延迟及重置。

### 27. Throw Potion（`throw_pot`）

`shouldThrow` 要求启用、处于世界中、生命值大于零且不高于 `health`、槽位有治疗药水、冷却完成并通过概率；成功后记录使用 tick。启用时重置冷却并在未固定测试随机源时重置随机源；关闭和离开世界清空记录。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `SMART` | `PREDICT` / `SMART` | 始终 |
| `health` | `NUMBER` | 14 | 1–20 点，步长 0.5 | 始终 |
| `delay` | `NUMBER` | 2 | 0–10 tick，步长 1 | 始终 |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |

测试：[`ThrowPotModuleTest.java`][throw-pot-test] 覆盖生命值、药水库存、概率、冷却、模式和记录重置。

### 28. Auto Heal（`auto_heal`）

`shouldHeal` 要求启用、处于世界中、生命值大于零且不高于 `health`、冷却结束，并且所选模式对应物品库存大于零。成功记录 tick。`only_when_holding` 标注为展示用途，因为 `GameApi` 不提供手持物品信息；核心决策未读取该设置。关闭或离开世界清除计时。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `health` | `NUMBER` | 12 | 1–20 点，步长 0.5 | 始终 |
| `mode` | `MODE` | `POTION` | `POTION` / `GAPPLE` | 始终 |
| `delay` | `NUMBER` | 4 | 0–20 tick，步长 1 | 始终 |
| `only_when_holding` | `BOOL` | `false` | `true` / `false` | 始终（展示项） |

测试：[`AutoHealModuleTest.java`][auto-heal-test] 覆盖生命值、模式库存、冷却、世界条件和展示设置。

### 29. Auto Totem（`auto_totem`）

`shouldEquipTotem` 要求启用、处于世界中、有库存且副手尚无图腾、冷却结束。`SMART` 还要求生命值大于零且不高于 `health`；`ALWAYS` 不检查生命值。成功记录 tick。`only_while_holding` 是因 `GameApi` 无手持物品信息而保留的展示设置，核心未读取。关闭或离开世界清除计时。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `health` | `NUMBER` | 6 | 1–20 点，步长 0.5 | 始终 |
| `mode` | `MODE` | `SMART` | `ALWAYS` / `SMART` | 始终 |
| `delay` | `NUMBER` | 1 | 0–10 tick，步长 1 | 始终 |
| `only_while_holding` | `BOOL` | `false` | `true` / `false` | 始终（展示项） |

测试：[`AutoTotemModuleTest.java`][auto-totem-test] 覆盖模式、生命值、库存、副手状态、冷却和重置。

### 30. Auto Eat（`auto_eat`）

`shouldEat` 要求启用、处于世界中、饥饿值大于零且不高于 `hunger`、食物库存大于零、冷却结束并通过概率；成功记录 tick。调用方应在玩家持有食物时调用，但 `holdingFood` 参数在两种模式中都不影响判断。关闭或离开世界清除冷却。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `SMART` | `LEGIT` / `SMART` | 始终 |
| `hunger` | `NUMBER` | 14 | 1–20，步长 1 | 始终 |
| `delay` | `NUMBER` | 4 | 0–20 tick，步长 1 | 始终 |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |

测试：[`AutoEatModuleTest.java`][auto-eat-test] 覆盖饥饿阈值、库存、持有参数、概率、冷却与清理。

### 31. Chest Stealer（`chest_stealer`）

`nextSlot` 要求模块启用、数组非空且游戏对象存在；从起始槽开始循环查找首个正价值候选。`only_valuable` 开启时价值至少为 10；还需冷却结束并通过概率，成功返回槽位并记录当前 tick，否则返回 −1。`mode` 当前未参与核心选择。关闭或离开世界清除冷却。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `LEGIT` | `LEGIT` / `FAST` | 始终 |
| `delay` | `NUMBER` | 2 | 0–20 tick，步长 1 | 始终 |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |
| `only_valuable` | `BOOL` | `false` | `true` / `false` | 始终 |

测试：[`ChestStealerModuleTest.java`][chest-stealer-test] 覆盖循环选槽、价值门槛、概率、冷却及状态清理。

### 32. Refill（`refill`）

`shouldRefill` 要求启用、处于世界中、总物品数低于 `threshold` 且距上次记录达到 `delay`，成功时记录 tick。`nextSlot` 从指定索引循环返回首个非空槽；找到后若提供游戏对象也会记录当前 tick。`mode` 由 `mode()` 暴露，但当前不改变这两种判断。关闭或离开世界重置计时。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `SMART` | `LEGIT` / `SMART` | 始终 |
| `threshold` | `NUMBER` | 8 | 1–64 个，步长 1 | 始终 |
| `delay` | `NUMBER` | 2 | 0–20 tick，步长 1 | 始终 |

测试：[`RefillModuleTest.java`][refill-test] 覆盖阈值、冷却、循环选槽及模式设置。

### 33. Chat Spammer（`chat_spammer`）

`nextMessage(nanoTime)` 仅在启用时工作。首次调用启动计时但不返回消息；经过 `delay` 秒后，从 `lines` 按换行拆分并返回一条。`ORDER` 循环顺序取行，`RANDOM` 随机选行且尽量不与上一条相同；空文本不发消息。每次只推进一个间隔。该模块返回文本，不直接调用聊天发送接口。启停及离开世界重置状态。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `ORDER` | `ORDER` / `RANDOM` | 始终 |
| `delay` | `NUMBER` | 2 | 0.5–10 秒，步长 0.5 | 始终 |
| `lines` | `TEXT` | `AAC` | 多行文本 | 始终 |

测试：[`ChatSpammerModuleTest.java`][chat-spammer-test] 覆盖首条等待、间隔、顺序/随机、空文本和状态重置。

### 34. Fast Place（`fast_place`）

`onUse` 在启用且游戏对象存在时记录当前 tick。`canPlace` 在模块关闭、游戏为空或世界外时放行；启用时 `STATIC` 直接放行，`LEGIT` 要求距记录的使用 tick 达到 `delay`。`chance` 当前未被判断读取。关闭或离开世界清除记录。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `LEGIT` | `LEGIT` / `STATIC` | 始终 |
| `delay` | `NUMBER` | 0 | 0–4 tick，步长 1 | `mode = LEGIT` |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |

测试：[`FastPlaceModuleTest.java`][fast-place-test] 覆盖模式、记录 tick、延迟、启用状态和世界外放行。

### 35. Fast Break（`fastbreak`）

`onMine` 在启用且游戏对象存在时记录当前 tick。`canMine` 在模块关闭、游戏为空或世界外时放行；启用时 `STATIC` 直接放行，`LEGIT` 要求距记录的挖掘 tick 达到 `delay`。`chance` 当前未被判断读取。关闭或离开世界清除记录。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `LEGIT` | `LEGIT` / `STATIC` | 始终 |
| `delay` | `NUMBER` | 0 | 0–4 tick，步长 1 | `mode = LEGIT` |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |

测试：[`FastBreakModuleTest.java`][fastbreak-test] 覆盖模式、记录 tick、延迟、启用状态和世界外放行。

### 36. Time Changer（`time_changer`）

启用时 `worldTime()` 返回 `DAY`=1000、`SUNSET`=12000、`NIGHT`=18000，或 `CUSTOM` 的 `time`；关闭时返回 −1。`overridesTime()` 还要求 `override` 开启。实际写入世界时间由游戏桥接负责。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `DAY` | `DAY` / `SUNSET` / `NIGHT` / `CUSTOM` | 始终 |
| `time` | `NUMBER` | 6000 | 0–24000 tick，步长 500 | `mode = CUSTOM` |
| `override` | `BOOL` | `true` | `true` / `false` | 始终 |

测试：[`TimeChangerModuleTest.java`][time-changer-test] 覆盖预设/自定义时间、关闭状态和覆盖开关。

### 37. Weather Changer（`weather_changer`）

启用时 `rainStrength()` 对 `CLEAR` 返回 0、`RAIN` 返回 10、`THUNDER` 返回 20；关闭时返回 −1。`overridesWeather()` 还要求 `override` 开启。桥接负责应用该近似天气强度。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `CLEAR` | `CLEAR` / `RAIN` / `THUNDER` | 始终 |
| `override` | `BOOL` | `true` | `true` / `false` | 始终 |

测试：[`WeatherChangerModuleTest.java`][weather-changer-test] 覆盖天气强度、关闭状态和覆盖开关。

### 38. Auto Respawn（`auto_respawn`）

`shouldRespawn` 要求启用、游戏和世界有效、死亡界面打开且其起始 tick 非负；当前 tick 与起始 tick 的差达到 `delay` 后按 `chance` 抽样。`mode` 当前不影响判断，`LEGIT` 与 `INSTANT` 都遵循同一延迟。关闭或离开世界重新初始化随机源。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `LEGIT` | `LEGIT` / `INSTANT` | 始终 |
| `delay` | `NUMBER` | 1 | 0–20 tick，步长 1 | 始终 |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |

测试：[`AutoRespawnModuleTest.java`][auto-respawn-test] 覆盖死亡界面、起始 tick、延迟、概率及世界条件。

### 39. Auto Reconnect（`auto_reconnect`）

`shouldReconnect` 要求模块启用、处于断开状态，并在 `only_kicked` 开启时要求断开原因为被踢。首次符合条件时立即尝试；之后至少间隔 `delay` 毫秒。每次符合条件的尝试都会更新时间戳，即使 `chance` 未通过；首次尝试不做概率抽样。`mode` 当前不改变判断；连接成功后调用 `onReconnected()` 清除计时。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `LEGIT` | `LEGIT` / `FAST` | 始终 |
| `delay` | `NUMBER` | 2000 | 500–10000 ms，步长 500 | 始终 |
| `chance` | `NUMBER` | 100 | 0–100%，步长 5 | 始终 |
| `only_kicked` | `BOOL` | `true` | `true` / `false` | 始终 |

测试：[`AutoReconnectModuleTest.java`][auto-reconnect-test] 覆盖首次尝试、断开原因、间隔、概率和成功重连后的重置。

### 预设与源码默认值

[`legit.json`][legit] 和 [`balanced.json`][balanced] 都启用当前注册模块中的前五个战斗/移动模块，未启用 Strafe；其中 Aim Assist 的 `range / speed / smoothness` 分别设为 `10 / 110 / 0.8` 和 `20 / 170 / 0.65`，Auto Clicker 的 `cps / jitter / burst` 分别为 `10 / 0.15 / false` 和 `12 / 0.18 / true`。两个预设都将 W-Tap 设为 `SPRINT_RESET`、`chance = 0.5`，将 Hit Select 设为 `DYNAMIC`、`wait_ticks = 2`，并配置了 Velocity 与 Fullbright。Aim Assist 和 Auto Clicker 在两份 JSON 中还留有 `mode` 项，实际读取的是 `humanize`；预设里还可能保留 `reach` 等未在当前 `Modules.java` 注册的历史键，`ModuleManager.loadState()` 只读取已注册的模块及设置。`human/HumanProfile` 是独立的参数枚举，模块的设置声明未从它读取默认值。

## 模块与游戏桥接

### `GameApi` 能力

| 方法 | 含义 |
| --- | --- |
| `inGame()` | 游戏客户端实例是否可用。 |
| `inWorld()` | 是否处于游戏世界；`VanillaBridge` 同时检查世界和本地玩家对象。 |
| `playerX()` | 读取玩家 X 坐标。 |
| `playerY()` | 读取玩家 Y 坐标。 |
| `playerZ()` | 读取玩家 Z 坐标。 |
| `yaw()` | 读取玩家水平朝向（度）。 |
| `pitch()` | 读取玩家俯仰角（度）。 |
| `setYaw(float yaw)` | 写入玩家水平朝向。 |
| `setPitch(float pitch)` | 写入玩家俯仰角。 |
| `playerHealth()` | 读取本地玩家生命值。 |
| `playerHurtTime()` | 读取本地玩家剩余的受伤计时（tick）。 |
| `isSprinting()` | 读取玩家是否在疾跑。 |
| `setSprinting(boolean sprinting)` | 设置玩家的疾跑状态。 |
| `attackKeyDown()` | 读取攻击绑定键是否按下。 |
| `useKeyDown()` | 读取使用物品绑定键是否按下。 |
| `forwardKeyDown()` | 读取前进绑定键是否按下。 |
| `jumpKeyDown()` | 读取跳跃绑定键是否按下。 |
| `leftClick()` | 请求执行一次客户端左键点击。 |
| `rightClick()` | 请求执行一次客户端右键点击。 |
| `fps()` | 读取客户端帧率。 |
| `tickCount()` | 读取 tick 计数，`VanillaBridge` 返回 `RootState` 的累计值。 |
| `chat(String text)` | 向玩家的聊天栏发送本地消息。 |
| `notify(String text)` | 请求显示短通知，`VanillaBridge` 目前用聊天栏代替。 |

### 1.8.9 命名解析

[`VanillaBridge`][bridge] 安装时用运行时 `Minecraft` 类创建 [`NameResolver`][resolver]，以 MCP 类名、字段名和方法名（含描述符）查找运行时成员。桥接用反射绑定 Minecraft 成员，按需绑定玩家、按键和聊天成员；找不到成员时，相关读取可能返回默认值，调用可能无动作。

| 模式 | 环境 | 解析方式 |
| --- | --- | --- |
| `OBF` | Vanilla / OptiFine | 用 1.8.9 OBF 映射解析类、字段和方法，例如 Minecraft 类为 `ave`；类名无映射时回退到原名。 |
| `SRG` | Forge 运行环境 | 保留 `net.minecraft.*` 类名，成员通过 1.8.9 SRG 映射解析为 `field_*` / `func_*`。 |
| `NAMED` | Lunar 等保留 MCP 名称的环境 | 类名和成员名原样使用，无需映射。 |

运行时类名为 `net.minecraft.client.Minecraft` 时，若其类层次中有 `thePlayer` 字段，选择 `NAMED`，否则选择 `SRG`。其他类名先匹配 OBF、再匹配 CheatBreaker 的 Minecraft 类名，都不匹配时回退到 `OBF`。CheatBreaker 有 tick/render hook 和部分 `CB` 类名映射，但 `NameResolver` 不解析其字段和方法，尚未接入模块所需的游戏成员。

### HUD 与游戏桥接

`VanillaBridge` 实现 `HudSource`，由 `OverlayRenderer` 在游戏内每帧读取三类数据：`fillArmor(...)` 从玩家装备栏填充盔甲槽位和耐久，`fillPotions(...)` 从玩家的活动药水效果填充名称、等级、持续时间和环境效果，`targetName()`、`targetHealth()` 与 `hasTarget()` 从准星指向的实体提供目标名称和生命值。没有玩家、世界或对应反射成员时，模型会被清空或返回空目标。

同一个桥接还在 tick 中处理三个模块的游戏侧动作：

- `fullbright`：绑定 `GameSettings.gammaSetting`，保存首次读取的原始亮度；启用时写入 Fullbright 的 `gammaToApply(...)`，关闭后恢复原值。
- `velocity`：比较当前 `hurtTime` 与上次值，只有受伤计时上升且模块允许修改时，才按配置缩放玩家的 `motionX`、`motionY`、`motionZ`。
- `no_hit_delay`：`leftClick()` 在调用原版 `clickMouse` 之前查询 `canAttack(...)`；门控不通过时直接返回，允许时才继续左键调用和攻击事件分发。

CheatBreaker 使用单独的 `CbBridge`。`docs/CB_FINDINGS.md` 是下面字段表的来源；字段名与具体 CB 构建绑定，缺失时桥接采用默认值或不执行对应操作：

| 角色 | CB 字段或方法 | 当前限制 |
| --- | --- | --- |
| `Minecraft.player` | `IlllllIIlIIIlllIIIllIIIII` | 可用于读取玩家对象；构建变化时可能失效。 |
| `Minecraft.world` | `IllIIlIIllIIlIlIIllIlIIll` | 可用于判断世界对象是否存在。 |
| `Minecraft.screen` | `IllIllIllIIllllIIlIIIIIlI` | 用于当前界面判断。 |
| `Minecraft.clickMouse()` | `IlllllIIlIIIlllIIIllIIIII()` | 用于左键调用；缺失时无动作。 |
| `Minecraft.settings` | `IlIIIllIlIlllIllIlIIIIlIl` | 用于查找按键设置；按键字段仍按结构扫描，可能无法定位。 |
| `KeyBinding` | `IlIlIIlllIlIIllIlIllIIlII` | 用于识别按键绑定对象；按下字段和具体键位映射依赖 CB 构建。 |
| `Entity` | `IllIllIIllllIllIIlIllllIl` | 作为玩家实体基类查找坐标和朝向字段。 |
| `posX / posY / posZ` | `IlIIIlIlIIlllIllIlIIIIllI` / `IlllllIIllIIllIIIIIllIIIl` / `IllllIlIlIIlIlIlllIIIIIl` | 坐标读取依赖字段仍匹配当前构建。 |
| `yaw / pitch` | `IlIlIIIIlIIIIIllllIlIIIII` / `IlIIIlllIIlllIllllIIllIlI` | 可读写朝向；缺失时使用 `0` 或不产生写入。 |

CB 侧 `health`、`hurtTime`、`sprint` 和 `fps` 目前仍分别返回默认生命值 `20`、受伤计时 `0`、疾跑状态 `false` 和帧率 `0`；`setSprinting` 也没有实际写入。`CbBridge` 不实现 `HudSource`，因此 OverlayRenderer 在 CB 上没有盔甲、药水和准星目标的游戏数据源；仅能绘制不依赖该数据源的 HUD 内容。字段重命名、按键设置定位和 HUD 数据接入都受 CB 构建限制。

### Tick 与事件分发

1. `RootState.tick()` 先增加累计 tick 计数；未设置 `GameApi` 时直接返回。
2. 用 `api.inGame() && api.inWorld()` 与上一次结果比较：从假到真分发 `onWorldJoin`，从真到假分发 `onWorldLeave`。这是布尔状态的切换检测，不比较世界对象。
3. 在世界中，先比较当前与上次的 `playerHurtTime()`，只在数值增加时分发 `onDamage`；再检测 `attackKeyDown()` 从假到真的上升沿，分发 `onAttack`。这两个事件来自状态采样，攻击键上升沿不代表命中。世界外把上次的受伤计时和按键状态分别清为 `0` 和 `false`。
4. 最后调用 `ModuleManager.tick(api)`。管理器按注册顺序只向已启用的模块分发进出世界、受伤、攻击和 tick 回调，`onTick` 还要求客户端和世界均可用。`onEnable` 和 `onDisable` 由 `AacModule.setEnabled()` 在状态切换时直接调用。

桥接另有一条左键路径：`VanillaBridge.leftClick()` 在调用原版 `clickMouse` 前查询 Hit Select；放行且成功调用后，再分发 `onAttack`。因此一个 tick 内既可能收到攻击键上升沿事件，也可能收到桥接点击事件；后者也不表示命中实体。

## 新增一个模块

1. 在 `modules/aac-core/src/main/java/dev/aac/core/modules/` 下继承 `AacModule`，实现唯一的 `id()` 和 `category()`，并按需覆盖 `onTick`、`onAttack`、`onDamage` 等 hook。
2. 用 `add(Setting.bool(...))` 等写法声明模块设置，明确默认值、范围和步长；需要按模式显示的设置可用 `visibleWhen(...)`。游戏操作通过 `GameApi` 发起。
3. 把新实例加入 `Modules.createAll()`，同步更新 `Modules.ids()` 的顺序和 [`ModulesTest.java`][modules-test] 的注册断言。
4. 在 `modules/aac-core/src/main/resources/assets/aac/lang/` 的 `en_us.json` 和 `zh_cn.json` 中添加 `module.<id>.name` 与 `module.<id>.desc`。
5. 在 `modules/aac-core/src/test/java/dev/aac/core/modules/` 下用 JUnit 编写测试。需要游戏状态时用 [`FakeGame.java`][fake] 驱动 tick 和输入，断言启用条件、设置边界及状态重置；纯计算可直接验证输入输出。

示例骨架：

```java
package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

public final class ExampleModule extends AacModule {
    private final Setting showFps = add(Setting.bool("show_fps", true));

    @Override public String id() { return "example"; }
    @Override public Category category() { return Category.HUD; }

    @Override
    public void onWorldJoin(GameApi game) {
        if (showFps.asBool()) game.notify("FPS: " + game.fps());
    }
}
```

## 已知限制

- **Aim Assist**：核心默认的 `TargetProvider` 返回 `null`，需要外部接入。当前 `VanillaBridge.wireModules()` 接入的提供者只读取准星已经指到的实体，并按玩家眼睛到目标眼睛的方向取角度；它不会扫描附近实体或在丢失目标后继续锁定。
- **Auto Clicker**：纳秒计时只在客户端 tick 到来时处理，补发的点击可能集中在同一 tick。无世界时直接返回，模块没有实现 `onWorldLeave` 来重置累积器。
- **Hit Select**：查询结果只对主动调用它的路径有效；桥接的 `leftClick()` 会查询它，现有逻辑不会拦截原版所有手动攻击，也不会排队重放未放行的点击。
- **W-Tap**：`GameApi` 没有按键写入接口，只能用一次 `setSprinting(false)` 模拟重置，不会真的松开再按下 W。`delay` 限制下一次重置的触发时间，不保证疾跑持续关闭；`Sprint` 不查询待处理窗口，可能在同一 tick 恢复疾跑。
- **Strafe**：只返回调整后的输入向量；目前没有移动输入写回接入，也不检查是否在空中。
- **按键读取**：`VanillaBridge` 延迟绑定按键，先将当前按键引用传给 `keyDown(...)`，再在该方法内绑定。因此若调用时引用尚为空，即使绑定成功，首次完成绑定的那次读取仍会返回 `false`。

[aim-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/AimAssistModuleTest.java
[click-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/AutoClickerModuleTest.java
[hit-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/HitSelectModuleTest.java
[wtap-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/WTapModuleTest.java
[velocity-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/VelocityModuleTest.java
[no-hit-delay-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/NoHitDelayModuleTest.java
[sprint-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/SprintModuleTest.java
[strafe-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/StrafeModuleTest.java
[fullbright-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/FullbrightModuleTest.java
[tracers-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/EspTracersModuleTest.java
[reach-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/ReachModuleTest.java
[right-clicker-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/RightClickerModuleTest.java
[triggerbot-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/TriggerBotModuleTest.java
[anti-bot-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/AntiBotModuleTest.java
[anti-fireball-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/AntiFireballModuleTest.java
[no-jump-delay-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/NoJumpDelayModuleTest.java
[fake-lag-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/FakeLagModuleTest.java
[bridge-assist-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/BridgeAssistModuleTest.java
[scaffold-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/ScaffoldModuleTest.java
[anti-afk-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/AntiAfkModuleTest.java
[auto-pearl-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/AutoPearlModuleTest.java
[block-in-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/BlockInModuleTest.java
[timer-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/TimerModuleTest.java
[hitboxes-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/HitboxesModuleTest.java
[auto-armor-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/AutoArmorModuleTest.java
[auto-tool-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/AutoToolModuleTest.java
[throw-pot-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/ThrowPotModuleTest.java
[auto-heal-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/AutoHealModuleTest.java
[auto-totem-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/AutoTotemModuleTest.java
[auto-eat-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/AutoEatModuleTest.java
[chest-stealer-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/ChestStealerModuleTest.java
[refill-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/RefillModuleTest.java
[chat-spammer-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/ChatSpammerModuleTest.java
[fast-place-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/FastPlaceModuleTest.java
[fastbreak-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/FastBreakModuleTest.java
[time-changer-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/TimeChangerModuleTest.java
[weather-changer-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/WeatherChangerModuleTest.java
[auto-respawn-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/AutoRespawnModuleTest.java
[auto-reconnect-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/AutoReconnectModuleTest.java
[modules-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/ModulesTest.java
[fake]: ../modules/aac-core/src/test/java/dev/aac/core/modules/FakeGame.java
[legit]: ../config/profiles/legit.json
[balanced]: ../config/profiles/balanced.json
[bridge]: ../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java
[resolver]: ../modules/aac-game/src/main/java/dev/aac/game/NameResolver.java
