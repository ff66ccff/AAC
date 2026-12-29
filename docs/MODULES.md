# AAC 模块参考

这里记录 Minecraft 1.8.9 首批 6 个真实模块：它们的核心逻辑不直接依赖 Minecraft 类，均可脱离客户端测试（`FakeGame` 提供游戏状态与操作替身），由 `RootState.start()` 在模块管理器为空时调用 `Modules.register(manager)` 注册。

## 模块总表

| 模块 id | 名称（EN / 中文） | 分类 | 一句话行为 | 关键 hook / 入口 |
| --- | --- | --- | --- | --- |
| `aim_assist` | Aim Assist / 瞄准辅助 | `COMBAT`（战斗） | 将视角逐步转向目标提供者返回的角度。 | `onTick`、`onWorldLeave` |
| `auto_clicker` | Auto Clicker / 自动点击 | `COMBAT`（战斗） | 按设定频率在 tick 内发出左键点击请求。 | `onTick` |
| `hit_select` | Hit Select / 命中选择 | `COMBAT`（战斗） | 根据模式和本地玩家受伤后的时间窗口决定是否放行攻击。 | `onDamage`、`shouldAttack`、`onWorldLeave` |
| `w_tap` | W-Tap / 疾跑重置 | `COMBAT`（战斗） | 收到攻击事件后按条件取消一次疾跑。 | `onAttack`、`onTick`、`onWorldLeave` |
| `sprint` | Sprint / 疾跑 | `MOVEMENT`（移动） | 满足模式条件且尚未疾跑时请求开启疾跑。 | `onTick`、`onWorldLeave` |
| `strafe` | Strafe / 空中转向 | `MOVEMENT`（移动） | 按模式缩放前后、横向输入分量。 | `adjustMotion` |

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

### 5. Sprint（`sprint`）

`onTick` 在启用且处于世界中时检查前进键和疾跑状态。`LEGIT` 在按住前进键时请求疾跑；`keep_on_slow` 开启时，松开前进键后若仍在疾跑，就仍视为想疾跑。这里没有读取移动速度，也没有延时窗口。`ALWAYS` 在按住前进键或 `only_forward` 已关闭时请求疾跑。

只有想疾跑且当前未疾跑才调用 `setSprinting(true)`。模块只请求开启，不会因松键、条件不满足或模块关闭而主动取消疾跑。`sprintRequests()` 统计请求次数。`onWorldLeave` 将计数清零；若离开世界时模块已关闭，就不会收到该事件，计数会保留。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `LEGIT` | `LEGIT` / `ALWAYS` | 始终 |
| `keep_on_slow` | `BOOL` | `false` | `true` / `false` | `mode = LEGIT` |
| `only_forward` | `BOOL` | `true` | `true` / `false` | `mode = ALWAYS` |

测试：[`SprintModuleTest.java`][sprint-test] 覆盖两种模式的前进键条件、`keep_on_slow`、已疾跑时不重复请求、请求计数和离开世界后的清零，以及关闭或世界外不请求疾跑。

### 6. Strafe（`strafe`）

`adjustMotion(forwardPressed, strafePressed)` 是输入变换。记原始前后分量为 `F`、横向分量为 `S`、`factor` 为 `f`；每次都返回新的 `{forward, strafe}` 数组：

- 模块关闭：`{F, S}`。
- `NORMAL`，或 `ADAPTIVE` 但至少一个分量为零：`{F × f, S × f}`。
- `ADAPTIVE` 且两个分量都非零：`{F × f, S × (1 + 0.25 × f)}`；横向用后一条公式替代普通缩放，保留原输入的正负号。

| id | 类型 | 默认值 | 范围/可选值 | 可见性条件 |
| --- | --- | --- | --- | --- |
| `mode` | `MODE` | `ADAPTIVE` | `NORMAL` / `ADAPTIVE` | 始终 |
| `factor` | `NUMBER` | 1.0 | 0.5–1.5，步长 0.05 | 始终 |

测试：[`StrafeModuleTest.java`][strafe-test] 直接测试输入与输出，覆盖双轴增强及其系数、零分量、`NORMAL`、关闭时原样返回和负值分量。

### 预设与源码默认值

[`legit.json`][legit] 和 [`balanced.json`][balanced] 都启用上述六个模块中的前五个，未启用 Strafe；其中 Aim Assist 的 `range / speed / smoothness` 分别设为 `10 / 110 / 0.8` 和 `20 / 170 / 0.65`，Auto Clicker 的 `cps / jitter / burst` 分别为 `10 / 0.15 / false` 和 `12 / 0.18 / true`。两个预设都将 W-Tap 设为 `SPRINT_RESET`、`chance = 0.5`，将 Hit Select 设为 `DYNAMIC`、`wait_ticks = 2`。Aim Assist 和 Auto Clicker 在两份 JSON 中还留有 `mode` 项，实际读取的是 `humanize`；`ModuleManager.loadState()` 只读取已注册的模块及设置。`human/HumanProfile` 是独立的参数枚举，这六个模块的设置声明未从它读取默认值。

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
[sprint-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/SprintModuleTest.java
[strafe-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/StrafeModuleTest.java
[modules-test]: ../modules/aac-core/src/test/java/dev/aac/core/modules/ModulesTest.java
[fake]: ../modules/aac-core/src/test/java/dev/aac/core/modules/FakeGame.java
[legit]: ../config/profiles/legit.json
[balanced]: ../config/profiles/balanced.json
[bridge]: ../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java
[resolver]: ../modules/aac-game/src/main/java/dev/aac/game/NameResolver.java
