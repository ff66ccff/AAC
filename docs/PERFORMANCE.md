# AAC 性能与测量

## 2026-12-29 客户端实测

### 最新冷启动（premain）

**本轮冷启动仅用于冒烟测试，不能作为性能基准。** 据[验证记录](VERIFICATION_LOG.md)，本轮使用同一份新构建的 agent JAR。两款 Minecraft 1.8.9 客户端都完成了核心、桥接和 overlay 初始化，各注册 99 个模块、启用 7 个。当前中英文语言文件各有 441 个顶层翻译键。

表中的时间取自 `aac.log` 的 `root started` 行。统计取自各客户端标准输出中最后一条 `[AAC] started=true` 记录。窗口长度是启动脚本的运行时长，包含首次 tick 之前的等待。

| 客户端 | 核心启动时间 | 采样窗口 | 末次累计统计 |
| --- | --- | ---: | --- |
| CheatBreaker（CB，Java 25） | 22:00:07 | 16 秒 | `ticks=123 renders=590 overlays=0 guiInputs=0 avgTickMs=53.53` |
| Lunar Client（JDK 17.0.19） | 22:02:15 | 40 秒 | `ticks=414 renders=0 overlays=621 guiInputs=0 avgTickMs=51.83` |

**启动阶段的累计均值会波动。** CB 从第 33 个 tick 的 47.83 ms 升至第 123 个 tick 的 53.53 ms。Lunar 的五次读数依次为 49.00、54.28、53.30、52.41 和 51.83 ms。两端的采样窗口、初始化进度和有效样本数不同，不能据此比较客户端快慢或估算某项改动的收益。

Lunar 标准输出还记录了 Twitch、Ultralight 资源目录和 provider 初始化错误。AAC 随后完成启动，回调计数继续增长。两次测试都未进入世界核验 HUD 或 ClickGUI 首帧。

### 如何理解统计行

- **`avgTickMs`** 是相邻两次 `clientTick` 入口的累计平均间隔，包含游戏逻辑、渲染和等待时间。[GameRuntime](../modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java) 只计入大于 0 且小于 5 秒的间隔。首次 tick 没有前一个时间点，无有效样本时显示 `0.00`。该指标无法分离 AAC 单次 tick 的耗时，也不表示启动耗时。
- **`ticks`、`renders`、`overlays`** 分别累计 `clientTick`、`clientRender`、`guiRender` 回调次数。后两者都在调用 `CoreBridge.overlay()` 前计数。本轮 CB 虽然 `overlays=0`，但收到了 590 次 `clientRender` 回调。Lunar 虽然 `renders=0`，但收到了 621 次 `guiRender` 回调。两种计数都不能换算成实际绘制帧数。

作为历史对照，17:58 的 CB 记录为 `ticks=141 renders=674 avgTickMs=53.43`，Lunar 为 `ticks=65 overlays=666 avgTickMs=56.28`。这些读数来自另外两次启动。

### 热 attach 客户端统计

2026-12-29 的热 attach 实测在未带 `-javaagent` 启动的客户端进程中完成。CB 使用 Java 25 目标进程和 JDK 17 attach helper，重转换 2 个类；Lunar 使用 JDK 17，重转换 8 个类。两端 attach 均成功，核心、对应客户端桥接和 overlay 均初始化，统计中的 `ticks` 持续增长。

| 客户端 | 热 attach 后 `avgTickMs` 实测 | 其他统计 | 解释限制 |
| --- | --- | --- | --- |
| CheatBreaker（构建 2026.11.0） | 53.33、52.19、51.57 ms | `ticks` 92→190→289；`renders` 435→885→1335；`overlays=0` | 证明 tick 与 render 回调增长；本次未验证世界内 HUD 或 ClickGUI 实际绘制。 |
| Lunar Client 1.8.9（JDK 17.0.19） | 49.82、49.91、49.94 ms | `ticks` 97→197→297；`renders=0`；`overlays` 1147→2377→3607 | 证明 tick 与 GUI overlay 回调增长；不能由回调计数证明 HUD/ClickGUI 首帧实际绘制，也不能证明 3D 绘制。 |

热 attach 后的读数也是从运行时开始统计的累计均值。各次采样覆盖的 tick 数不同，无法用它们与冷启动读数的差值推算 attach 耗时。环境和原始日志见[验证记录](VERIFICATION_LOG.md)。

## bench_core 基线与复测

[基准文件](../tools/bench/baseline.json)保存的是 2026-12-29 12:30:22 UTC 的读数，采样环境为 Windows 11、AMD Ryzen 9 8945HX、Python 3.13.14 和 Zulu OpenJDK 21.0.11。[基准记录](BENCHMARKS.md)中最近一次复测在同日 13:34 UTC 进行，使用提交 `0de6558` 的代码，命令为 `python tools/bench_core.py --gradle --baseline tools/bench/baseline.json`。复测没有覆盖基线。

| 测试项 | 计时次数 | 基线（ns/op） | 13:34 UTC 复测（ns/op） | 相对基线 |
| --- | ---: | ---: | ---: | ---: |
| `modules.tick_all_enabled` | 20000 | 865.540 | 606.565 | -29.92% |
| `hud.coords_and_direction` | 100000 | 5849.131 | 2578.025 | -55.92% |
| `esp.project_box` | 100000 | 1459.685 | 333.264 | -77.17% |

本轮 4 项 Gradle 任务均为 `UP-TO-DATE`，三项 `checksum` 与基线一致，脚本退出码为 `0`。[bench_core.py](../tools/bench_core.py) 默认在耗时增幅大于 20% 时报警，恰好增加 20% 不触发警告。[同日较早的两轮复测](BENCHMARKS.md#同日复测)中，模块 tick 分别比基线慢 28.33% 和 86.29%，第二轮启用阈值检查后返回 `1`。单轮下降不足以证明优化效果稳定。

[Benchmark.java](../tools/bench/Benchmark.java) 在独立 JVM 中用模拟游戏状态测量全部 99 个模块启用时的 tick 分发、坐标与朝向文本格式化、使用预计算矩阵的单次方框投影。每项预热后只计时一轮，`nsPerOp` 是循环总耗时除以操作次数，单位为纳秒。JIT 编译、垃圾回收和系统负载都会影响结果。测试不覆盖客户端钩子、桥接层取数或实际绘制，无法据此推算帧率或解释冷启动的 `avgTickMs`。

## 1. 注入与回调分发

`GameTransformer` 在冷启动时按类名匹配目标，热 attach 时还会枚举已加载的类并请求重转换可修改的目标类。`BytecodePatcher.isPatched()` 能识别内联的属性键构造指令和旧版属性键标记，避免重复插桩。匹配的钩子在一次类改写中插入，ASM 用 `COMPUTE_MAXS` 重算最大栈深度和局部变量槽数。类改写只发生在加载或重转换时。

**属性键有两种构造时机。** [Hooks](../modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java) 在类初始化时用 `reconstruct(int[])` 重建内部回调键并保存为静态字段。[BytecodePatcher](../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java) 的 `emitKeyString()` 则把构造属性键的指令写入宿主方法。每次执行到相应钩子时，宿主都会用 `StringBuilder` 逐字符重建键，再通过 `System.getProperties().get(key)` 查找回调。

**内联分发** 让插入宿主方法的代码只依赖 JDK 类型。tick 和渲染通知直接调用 `BiConsumer.accept(hookName, arg)`，跳过 `Hooks.dispatch()`。聊天、发包和方块渲染的取消判断分别调用独立的 `Function.apply()`。高频回调仍有构造属性键、属性查找和接口调用的成本，实际分配量需在客户端测量。

## 2. 每个客户端 tick 做什么

首次 `clientTick` 触发 `CoreBridge.install()`。CB 使用 `CbBridge`，其余已验证的 1.8.9 客户端使用 `VanillaBridge`。此后，`CoreBridge` 在每个 tick 通过缓存的 `Method` 调用相应桥接器的 `tick()`。以 `VanillaBridge` 为例，除桥接层自身的游戏状态读写外，核心模块还会依次执行以下操作。

1. `RootState.tick()` 递增计数。若没有 `GameApi`，直接返回。
2. `EventDetector.poll()` 清空并复用同一个 `Events` 对象。它比较前后两次的世界状态、受伤计时和攻击键状态，识别进出世界、受伤和按下攻击键。调用方须在下次轮询前读完结果。
3. `RootState` 先分发本次检测到的事件，再调用 `ModuleManager.tick()`。只有 `inGame() && inWorld()` 成立时，管理器才按注册顺序遍历模块快照，并调用已启用模块的 `onTick()`。

每次事件分发和每次进入模块遍历的 tick 都会用 `new ArrayList<>(modules)` 复制一份快照。即使只启用少数模块，复制和遍历的工作量仍随注册模块数增长。单个模块的事件回调或 `onTick()` 抛出 `RuntimeException` 时，管理器按模块 ID 累计错误并继续遍历，可通过 `ModuleManager.errors()` 查看计数。

## 3. 渲染路径

[OverlayRenderer](../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java) 完成绑定后先轮询输入，再检查游戏状态。`inWorld` 要求游戏接口可用且 `api.inGame() && api.inWorld()` 成立。`render()` 仅在以下条件满足时调用 `drawFrame()`。

```java
gui.isOpen() || (inWorld && currentScreen() == null)
```

- **HUD 门控**决定是否绘制普通 HUD。玩家必须在世界中，且没有打开原版界面。ClickGUI 打开时可以独立绘制。`visibleWidgets()` 通过 `HudVisibilityModel.visible()` 按模块开关筛选控件。例如，关闭坐标控件后，普通 HUD 会跳过坐标和朝向的格式化、文本测宽与绘制。HUD 编辑器允许预览已关闭的控件。
- **模型刷新早于绘制判断。** 进入世界后，`render()` 会先调用 `updateHudModels()`。即使关闭控件或打开原版界面，仍可能读取护甲、药水和目标数据。
- **Keystrokes 和 CPS** 共用输入轮询。每次轮询读取移动键、空格和鼠标状态。鼠标左右键分别用 `ArrayDeque<Long>` 保存按下瞬间的纳秒时间戳。新增点击或查询 CPS 时，从队首移除超过一秒的记录，队列长度即为该键的 CPS。持续按住只记录一次，时间戳入队涉及装箱。

### ESP 目标筛选与投影复用

`drawEsp()` 在 Tracers、Player ESP 和 Nametags 都关闭时直接返回。只要启用其中一个模块，且数据源和画面尺寸有效，就会向桥接层请求目标列表。列表为空时跳过矩阵计算，否则本次调用中的所有目标共用一组视图矩阵和透视投影矩阵。

1. `espVisible()` 先用 [RenderCullingModel.inRange()](../modules/aac-core/src/main/java/dev/aac/core/modules/render/RenderCullingModel.java) 比较目标到相机眼位的距离平方与 `64²`，剔除超过 64 格的目标。再用视图矩阵旋转部分的 Z 行计算深度，只保留 `viewZ <= -0.05f` 的目标。
2. `espGeometry()` 优先检查 Tracers 的距离和目标类型条件。符合条件时绘制方框和连线，否则由 Player ESP 决定是否只画方框。传给 `tracers.shouldDraw()` 的视线参数固定为 `true`，这里没有检测墙体遮挡。
3. `nametagColor()` 独立判断是否显示名称标签，并按距离调整透明度。目标既不需要方框也不需要标签时，跳过投影。
4. 对每个剩余目标，`EspModel.projectBox()` 只调用一次。方框、连线和标签共用投影矩形，矩形无效时全部跳过。这里绘制的是 HUD 上的二维投影，世界 3D 绘制进展见[已知问题](KNOWN_ISSUES.md)。

方块标记走单独的 `drawBlocks()` 路径。Block ESP、Search 和 Spawner Finder 都关闭时直接返回，不向数据源请求方块记录。启用后从最新记录开始检查，剔除超出距离范围或位于近裁剪面后方的方块，再判断投影点是否落在视口内。每次最多保留 256 个屏幕标记，未通过筛选的记录不占名额。这个上限约束绘制数量，遍历的记录可能更多。

## 4. 反射缓存与对象复用

| 位置 | 复用内容与范围 |
| --- | --- |
| [CoreBridge](../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java) | 安装时缓存 `install`、`tick` 和 `renderOverlay` 的 `Method`。后两者仍通过 `Method.invoke()` 调用。方块和实体渲染通知直接交给 `Adapter` 接口，方块查询则按运行时类缓存成功找到的方法。 |
| [VanillaBridge](../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java) | `ensurePlayer()` 首次见到玩家或玩家运行时类变化时才绑定位置、朝向、生命值等成员。`POSITION_READERS` 用 `ClassValue` 按类型复用方块坐标读取器，查找失败时也缓存空实现。 |
| [CbBridge](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) | 准星目标绑定只缓存字段，每次读取当前命中结果。若未找到字段，`ensureTargetBinding()` 至少间隔 1 秒才重新扫描。 |
| `OverlayRenderer` | 字体、LWJGL 输入和绘制方法在绑定后复用。HUD 模型实例跨帧保留，显示内容逐帧更新。 |
| `Rng` | 每个实例复用一个 `SplittableRandom`，在实例锁内访问随机源。高斯采样缓存 Box–Muller 生成的另一个样本，供下次调用使用。 |
| `ClickTiming` | 延迟下限和重试上限为常量。复用传入的 `Rng` 时，`nextDelayNanos()` 和 `CpsDistribution.nextIntervalNanos()` 用基本类型计算，单次采样没有显式对象分配。`burst()` 会按请求数量分配 `long[]`。 |

缓存只覆盖部分成员。例如 `VanillaBridge` 的 `targetDistance()`、`fillArmor()` 和 `fillPotions()` 仍会查找反射成员。模块列表控件可见时，渲染器还会逐个为已启用的模块构建显示条目。

## 5. 已知性能注意点

- **Lunar 同一帧可能多次计数。** `GuiIngame.renderGameOverlay` 和 `GuiScreen.drawScreen` 都可触发 `guiRender`。`GameRuntime` 在判断能否绘制之前就递增 `overlays`。`overlay ready` 表示绑定成功，确认首次进入 HUD 绘制路径可查 `aac.log` 中的 `hud drawn first time`。
- **ClickGUI 打开时每帧重建命中区域。** `drawClickGui()` 清空并复用 `hits` 列表，为可见控件重新创建 `Hit` 对象。HUD 编辑器也会重建命中区域。普通 HUD 和编辑器预览可能在同一帧先后调用 `drawHudInternal()`，因此矩阵的复用范围是单次 `drawEsp()`。
- **ESP 和 Radar 分别采集目标。** `drawEsp()` 和 `drawRadar()` 各自调用 `espTargets()`，同时绘制时可能在一帧内重复构建目标列表。`VanillaBridge` 遍历 `World.playerEntities`，逐人查找位置、尺寸、生命值和名称等成员。`CbBridge` 尝试遍历绑定的世界实体列表，列表内容仍待实测。两条路径都在构建列表后才筛选绘制距离，缩短距离无法减少采集时的遍历次数。
- **游戏内验证仍有缺口。** CB 的准星目标和实体列表已接入读取，实际内容与更新情况仍待进世界核对。二维投影无法验证世界空间的 3D 绘制，具体进展见[已知问题](KNOWN_ISSUES.md)和[游戏内验证计划](IN_WORLD_TEST_PLAN.md)。

## 6. 如何复核统计

1. 按[冒烟测试](SMOKE_TEST.md)启动客户端。在默认的 `~/.aac/logs/agent.log` 中查找 `patched` 或 `retransformed`，确认目标类已改写。
2. 在游戏标准输出中查找 `[AAC] started=true`。`StatsThread` 约每 5 秒打印一条 `GameRuntime.summary()`。比较同次运行中至少两条记录，用计数差除以实际间隔秒数得到回调频率。`avgTickMs` 是累计均值，两次均值相减无法得到这段时间的平均 tick 间隔。
3. 在 `aac.log` 中查找 `hud drawn first time` 和 `clickgui drawn first time`，对照游戏画面核实首帧。
4. 用[测试与集成验证](TESTING.md)中的单元测试检查行为回归。帧时间和分配量需要在实际客户端中测量。

## 7. 客户端基准测试计划（待开展）

1. **建立对照组。** 每个客户端单独测试，固定硬件、JDK、客户端构建、世界、视角、玩家数、分辨率和帧率上限。先测未加载 AAC 的基线，再分别测加载 AAC 后关闭模块、显示普通 HUD、打开 ClickGUI 和启用 Tracers 的场景。
2. **分别测量启动和稳定运行。** 单独记录冷启动和热注入耗时。进入世界并预热后，按相同时长重复采样，报告各场景的帧时间中位数、P95 和 P99，保留原始样本及模块配置。
3. **定位耗时与分配。** 用 JVM 分析器检查桥接层的 tick 和 `OverlayRenderer.render()`。改变目标数量、距离和朝向，分别统计目标采集、投影及绘制耗时，核对剔除前后的目标数，再评估是否需要扩展反射缓存或减少临时对象。
