# AAC 性能与测量

## 2026-12-29 客户端实测

下表对照了两款 Minecraft 1.8.9 客户端在 2026-12-29 两轮[冷启动冒烟测试](SMOKE_TEST.md)中的累计统计。19:28–19:31 的最新 JAR 冷启动记录作为基线列，17:58 记录作为较早采样列。数据来自游戏标准输出的 `[AAC] started=true` 行；采样窗口和累计 tick 数不同，未列出的字段不代表数值为零。

| 客户端 | 最新冷启动基线时间 | 基线累计统计 | 较早的 17:58 累计统计 |
| --- | --- | --- | --- |
| CheatBreaker（CB，构建 2026.11.0） | 19:28 | `ticks=36 renders=156 avgTickMs=48.75` | `ticks=141 renders=674 overlays=0 guiInputs=0 avgTickMs=53.43` |
| Lunar Client（JDK 17） | 19:30 | `ticks=393 avgTickMs=53.71` | `ticks=65 renders=0 overlays=666 guiInputs=0 avgTickMs=56.28` |

[验证记录](VERIFICATION_LOG.md)显示，19:28–19:31 的 CB 与 Lunar 冷启动均完成核心、桥接和 overlay 初始化，两个客户端各注册 99 个模块；CB 明确记录启用 7 个模块，Lunar 该条摘录未列启用数量。当前版本的中英文语言文件各有 441 个顶层翻译键。表内数据是不同采样窗口的累计统计，不能据此对客户端性能作横向排名。

**`avgTickMs` 反映客户端主循环的平均 tick 间隔。** `GameRuntime` 用相邻两次 `clientTick` 入口的时间差计算累计平均值，单位为毫秒。只计入大于 0 且小于 5 秒的间隔，无有效样本时返回 0。间隔包含游戏逻辑、渲染和等待时间，无法从中分离出 AAC 单次 tick 的耗时。

`ticks`、`renders`、`overlays` 分别累计 `clientTick`、`clientRender`、`guiRender` 的回调次数。CB 在 19:28 记录了 156 次主循环渲染回调，Lunar 在 17:58 记录了 666 次 GUI 渲染回调。`GameRuntime` 在调用 `CoreBridge.overlay()` 前就已计数，因此无法据此推算 HUD 实际绘制了多少帧。

较早 17:58 采样与 19:28–19:31 最新冷启动采样相比，CB 的 `avgTickMs` 从 53.43 ms 到 48.75 ms，Lunar 从 56.28 ms 到 53.71 ms。采样覆盖的 tick 数、窗口和客户端状态不同，不能据此比较客户端快慢或量化优化收益。这些数值用于核对回调计数与客户端主循环间隔，不是 AAC 自身耗时。agent 注入、游戏桥接和渲染初始化需结合启动日志确认；进入世界后的 3D 绘制和 CB 的准星目标信息仍待验证。

### 热 attach 客户端统计

2026-12-29 的热 attach 实测在未带 `-javaagent` 启动的客户端进程中完成。CB 使用 Java 25 目标进程和 JDK 17 attach helper，重转换 2 个类；Lunar 使用 JDK 17，重转换 8 个类。两端 attach 均成功，核心、对应客户端桥接和 overlay 均初始化，统计中的 ticks 持续增长。

| 客户端 | 热 attach 后 `avgTickMs` 实测 | 其他统计 | 解释限制 |
| --- | --- | --- | --- |
| CheatBreaker（构建 2026.11.0） | 53.33、52.19、51.57 ms | `ticks` 92→190→289；`renders` 435→885→1335；`overlays=0` | 证明 tick 与 render 回调增长；本次未验证世界内 HUD 或 ClickGUI 实际绘制。 |
| Lunar Client 1.8.9（JDK 17.0.19） | 49.82、49.91、49.94 ms | `ticks` 97→197→297；`renders=0`；`overlays` 1147→2377→3607 | 证明 tick 与 GUI overlay 回调增长；不能由回调计数证明 HUD/ClickGUI 首帧实际绘制，也不能证明 3D 绘制。 |

热 attach 的 `avgTickMs` 同样是主循环相邻 tick 入口的累计平均间隔；各条读数是 AAC 运行时开始统计后累计得到的均值，累计样本长度各不相同。它不是 attach 操作耗时，也不是 AAC 单次 tick 的独占耗时；不能与冷启动表中的读数直接比较来断言 attach 开销。原始日志和 attach 环境见[验证记录](VERIFICATION_LOG.md)。

### 同日核心微基准

2026-12-29 12:30:22 UTC 在 Windows 11（10.0.26100，AMD64）、AMD Ryzen 9 8945HX、Python 3.13.14、Zulu OpenJDK 21.0.11 LTS（`javac` 21.0.11）上运行 `python tools/bench_core.py --output tools/bench/baseline.json`。[基准脚本](../tools/bench_core.py)在独立 JVM 中使用模拟游戏状态，启用全部 99 个模块。预热后用 `System.nanoTime()` 对每项循环计时，按操作次数求平均。下表对比同日 12:03:32 UTC 的旧基线与本次保存的[新基线](../tools/bench/baseline.json)。

| 测试项 | `ops` | 旧基线 `nsPerOp` | 新基线 `nsPerOp` | 耗时变化 | 在 ±20% 内 |
| --- | ---: | ---: | ---: | ---: | :---: |
| `modules.tick_all_enabled` | 20000 | 1474.435 | 865.540 | -41.30% | 否 |
| `hud.coords_and_direction` | 100000 | 6636.982 | 5849.131 | -11.87% | 是 |
| `esp.project_box` | 100000 | 1368.277 | 1459.685 | +6.68% | 是 |

新旧基线相比，仅模块 tick 超出 ±20% 范围，耗时下降 41.30%。HUD 和 ESP 均在范围内，三项均未变慢超过 20%。

[同日两轮复测](BENCHMARKS.md#同日复测)中，模块 tick 耗时相对新基线分别上升 28.33% 和 86.29%。第二轮启用了阈值检查，脚本发出回归警告并以状态码 `1` 退出。首次采样的降幅未能稳定复现。

2026-12-29 13:14 UTC 再运行 `python tools/bench_core.py --baseline tools/bench/baseline.json`，退出码为 `0`。三项 `nsPerOp` / `msPerOp` 及相对基线变化如下：模块 tick `646.395` / `0.000646395`（-25.32%），HUD `3279.579` / `0.003279579`（-43.93%），ESP `522.966` / `0.000522966`（-64.17%）。均未超过 +20% 回归阈值。本轮 checksum 与基线相同；结果仍是单 JVM 单轮采样，和此前复测的波动一起说明单次结果不稳定，复测方法见[核心微基准记录](BENCHMARKS.md#同日复测)。

随后运行 `python tools/bench_core.py --gradle --baseline tools/bench/baseline.json`，Gradle 类任务成功，基准退出码为 `0`。模块 tick、HUD、ESP 分别为 `532.130` / `0.000532130`、`2757.874` / `0.002757874`、`308.220` / `0.000308220` ns/op / ms/op；相对基线变化为 -38.52%、-52.85%、-78.88%，没有触发 +20% 阈值。Gradle 报告部分任务 `UP-TO-DATE`，因此此处表述为通过 Gradle 类任务后的复跑；三项仍是单 JVM 单轮读数。详见[基准记录](BENCHMARKS.md#gradle-编译后的最新源码复跑)。

当前 clean HEAD `0de655845b7b69751f6b77962d35a06162f64d5d` 上再次运行该命令时，4 项 Gradle 任务均为 `UP-TO-DATE`，基准退出码 `0`。模块 tick、HUD、ESP 为 `606.565` / `0.000606565`、`2578.025` / `0.002578025`、`333.264` / `0.000333264` ns/op / ms/op，相对基线变化 -29.92%、-55.92%、-77.17%。三项均未触发阈值，读数波动仍需按单轮采样限制解释。

这里的 `nsPerOp` 只覆盖单项核心操作，不能与客户端的 `avgTickMs` 直接比较。脚本未使用 JMH，每项只计时一轮，没有多进程采样或置信区间。JIT 编译、垃圾回收和系统负载都可能影响两轮差值。预热次数、输入和复测方法见[核心微基准](BENCHMARKS.md)。

## 1. 注入路径的开销

冷启动时，`GameTransformer` 在类加载时处理目标类。热注入时，`retransformLoaded()` 枚举已加载的类，对可修改的目标类请求重转换。两条路径都先按类名匹配钩子计划，跳过已含 `aac.runtime` 或 `aac.chat` 标记的字节码。

`BytecodePatcher.patch()` 在一次类改写中插入该类匹配的所有钩子。ASM 只用 `ClassWriter.COMPUTE_MAXS` 重算最大栈深度和局部变量槽数，保留原有栈映射帧。此开销发生在加载或重转换时，后续 tick 不再改写类。

**普通钩子采用内联分发。** tick 和渲染等钩子直接在宿主方法中通过 `System.getProperties().get("aac.runtime")` 取出运行时，再调用 `BiConsumer.accept(hookName, arg)`。这条路径只引用 JDK 类型，绕过 `Hooks.dispatch()`，每次仍需查找属性并调用接口。聊天拦截单独走 `aac.chat`，由 `emitChat()` 为新增的分支和异常处理显式写入栈映射帧。

## 2. 每个客户端 tick 做什么

首次 `clientTick` 触发 `CoreBridge.install()`。CB 使用 `CbBridge`，其余已验证的 1.8.9 客户端使用 `VanillaBridge`。此后，`CoreBridge` 在每个 tick 通过缓存的 `Method` 调用相应桥接器的 `tick()`。以 `VanillaBridge` 为例，除桥接层自身的游戏状态读写外，核心模块还会依次执行以下操作。

1. `RootState.tick()` 递增计数。若没有 `GameApi`，直接返回。
2. `EventDetector.poll()` 清空并复用同一个 `Events` 对象。它比较前后两次的世界状态、受伤计时和攻击键状态，识别进出世界、受伤和按下攻击键。调用方须在下次轮询前读完结果。
3. `RootState` 先分发本次检测到的事件，再调用 `ModuleManager.tick()`。只有 `inGame() && inWorld()` 成立时，管理器才按注册顺序遍历模块快照，并调用已启用模块的 `onTick()`。

每次事件分发和每次进入模块遍历的 tick 都会用 `new ArrayList<>(modules)` 复制一份快照。即使只启用少数模块，复制和遍历的工作量仍随注册模块数增长。单个模块的事件回调或 `onTick()` 抛出 `RuntimeException` 时，管理器按模块 ID 累计错误并继续遍历，可通过 `ModuleManager.errors()` 查看计数。

## 3. 渲染路径

`OverlayRenderer.render()` 完成绑定后先轮询输入，再判断世界状态。这里的 `inWorld` 要求游戏接口可用且 `api.inGame() && api.inWorld()` 成立。只有满足以下条件才调用 `drawFrame()`。

```java
gui.isOpen() || (inWorld && currentScreen() == null)
```

- **HUD 门控** 常规 HUD 只在世界中且没有原版界面时绘制。`visibleWidgets()` 通过 `HudVisibilityModel.visible()` 按模块开关筛选控件。例如，关闭药水和护甲控件后会跳过对应的文本生成与绘制。HUD 编辑器允许预览已关闭的控件。
- **模型刷新** 进入世界后，`render()` 在判断是否绘制前就会调用 `updateHudModels()`。即使关闭控件或打开原版界面，仍可能读取护甲、药水和目标数据。
- **Keystrokes 和 CPS** 每次轮询读取移动键、空格和鼠标状态。鼠标左右键分别用 `ArrayDeque<Long>` 保存按下瞬间的纳秒时间戳。新增点击或查询 CPS 时，从队首移除超过一秒的记录，队列长度即为该键的 CPS。持续按住只记录一次，时间戳入队涉及装箱。

### ESP 目标筛选与投影复用

`drawEsp()` 在 Tracers、Player ESP 和 Nametags 都关闭时直接返回。只要启用其中一个模块，且数据源和画面尺寸有效，就会向桥接层请求目标列表。列表为空时跳过矩阵计算，否则本次调用中的所有目标共用一组视图矩阵和透视投影矩阵。

1. `espVisible()` 先用 `RenderCullingModel.inRange()` 比较目标到相机眼位的距离平方与 `64²`，剔除超过 64 格的目标。再用视图矩阵旋转部分的 Z 行计算深度，只保留 `viewZ <= -0.05f` 的目标。
2. `espGeometry()` 优先检查 Tracers 的距离和目标类型条件。符合条件时绘制方框和连线，否则由 Player ESP 决定是否只画方框。传给 `tracers.shouldDraw()` 的视线参数固定为 `true`，这里没有检测墙体遮挡。
3. `nametagColor()` 独立判断是否显示名称标签，并按距离调整透明度。目标既不需要方框也不需要标签时，跳过投影。
4. 对每个剩余目标，`EspModel.projectBox()` 只调用一次。方框、连线和标签共用投影矩形，矩形无效时全部跳过。这里绘制的是 HUD 上的二维投影，世界 3D 绘制进展见[已知问题](KNOWN_ISSUES.md)。

## 4. 已有的常量与缓存

| 位置 | 复用内容与范围 |
| --- | --- |
| `CoreBridge` | 安装时缓存 `install`、`tick` 和 `renderOverlay` 的反射方法（`Method`）。方块和实体渲染回调直接调用 `Adapter` 接口，避免逐个反射调用。 |
| `VanillaBridge` | 缓存 Minecraft 常用字段和方法。首次见到玩家或玩家运行时类变化时，`ensurePlayer()` 才绑定位置、朝向、生命值等成员。后续读写复用缓存的 `Field` 和 `Method`，省去重复查找。 |
| `OverlayRenderer` | GL 常量、颜色和键码使用静态常量。字体、LWJGL 输入和绘制方法在绑定后复用。HUD 模型实例跨帧保留，显示内容逐帧更新。 |
| `Rng` | 每个实例复用一个 `SplittableRandom`，在实例锁内访问随机源。高斯采样缓存 Box–Muller 生成的另一个样本，供下次调用使用。 |
| `ClickTiming` | 延迟下限和重试上限为常量。复用传入的 `Rng` 时，`nextDelayNanos()` 和 `CpsDistribution.nextIntervalNanos()` 用基本类型计算，单次采样没有显式对象分配。`burst()` 会按请求数量分配 `long[]`。 |

缓存只覆盖部分成员。例如 `VanillaBridge` 的 `targetDistance()`、`fillArmor()` 和 `fillPotions()` 仍会查找反射成员。模块列表控件可见时，渲染器还会逐个为已启用的模块构建显示条目。

## 5. 已知性能注意点

- **Lunar 同一帧可能多次计数。** `GuiIngame.renderGameOverlay` 和 `GuiScreen.drawScreen` 都触发 `guiRender`。`GameRuntime` 在判断能否绘制之前就递增 `overlays`。`overlay ready` 表示绑定成功，确认首次进入 HUD 绘制路径可查 `aac.log` 中的 `hud drawn first time`。
- **ClickGUI 打开时每帧重建命中区域。** `drawClickGui()` 清空并复用 `hits` 列表，为可见控件重新创建 `Hit` 对象。HUD 编辑器也会重建命中区域。普通 HUD 和编辑器预览可能在同一帧先后调用 `drawHudInternal()`，因此矩阵的复用范围是单次 `drawEsp()`。
- **ESP 和 Radar 分别采集目标。** `drawEsp()` 和 `drawRadar()` 各自调用 `espTargets()`，同时绘制时可能在一帧内重复构建目标列表。`VanillaBridge` 遍历 `World.playerEntities`，逐人查找位置、尺寸、生命值和名称等成员。`CbBridge` 尝试遍历绑定的世界实体列表，列表内容仍待实测。两条路径都在构建列表后才筛选绘制距离，缩短距离无法减少采集时的遍历次数。

## 6. 如何复核统计

1. 在默认的 `~/.aac/logs/agent.log` 中查找 `patched` 或 `retransformed`，确认目标类已改写。
2. 在游戏标准输出中查找 `[AAC] started=true`。`StatsThread` 约每 5 秒打印一条 `GameRuntime.summary()`。比较同次运行中至少两条记录，用计数差除以实际间隔秒数得到回调频率。`avgTickMs` 是累计均值，两次均值相减无法得到这段时间的平均 tick 间隔。
3. 用[测试与集成验证](TESTING.md)中的单元测试检查行为回归。帧时间和分配量需要在实际客户端中测量。

## 7. 正式基准测试计划（待开展）

1. **建立对照组。** 每个客户端单独测试，固定硬件、JDK、客户端构建、世界、视角、玩家数、分辨率和帧率上限。先测未加载 AAC 的基线，再分别测加载 AAC 后关闭模块、显示普通 HUD、打开 ClickGUI 和启用 Tracers 的场景。
2. **分别测量启动和稳定运行。** 单独记录冷启动和热注入耗时。进入世界并预热后，按相同时长重复采样，报告各场景的帧时间中位数、P95 和 P99，保留原始样本及模块配置。
3. **定位耗时与分配。** 用 JVM 分析器检查桥接层的 tick 和 `OverlayRenderer.render()`。改变目标数量、距离和朝向，分别统计目标采集、投影及绘制耗时，核对剔除前后的目标数，再评估是否需要扩展反射缓存或减少临时对象。
