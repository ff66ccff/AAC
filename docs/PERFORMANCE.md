# AAC 性能与测量

本文以 Minecraft 1.8.9 的 `VanillaBridge` 路径为例。排查性能时，先区分类改写、客户端 tick 和渲染回调三种频率。日志中的 `avgTickMs` 反映 tick 间隔，`overlays` 反映 GUI 钩子调用次数，两者都不能直接给出 AAC 的执行耗时。

## 1. 注入路径的开销

冷启动时，`GameTransformer` 在类加载时处理目标类。热注入时，`retransformLoaded()` 枚举已加载的类，对可修改的目标类请求重转换。两条路径都先按类名匹配钩子计划，跳过已含 `aac.runtime` 标记的字节码。

每次转换中，`BytecodePatcher.patch()` 在一次类改写中插入该类匹配的所有钩子。插入的指令不改变原有控制流，ASM 只用 `ClassWriter.COMPUTE_MAXS` 重算最大栈深度和局部变量槽数，保留原有栈映射帧。此开销发生在加载或重转换时，后续 tick 不再改写类。

每次触发钩子时，宿主方法用 `System.getProperties().get("aac.runtime")` 取出运行时，转为 `BiConsumer` 后调用 `accept(hookName, arg)`。注入点只引用 JDK 类型，宿主类加载器无需解析 AAC 类型。这里仍有一次属性查找和接口调用，正常路径直接进入 `GameRuntime`，绕过 `Hooks.dispatch()`。

## 2. 每个客户端 tick 做什么

首次 `clientTick` 触发 `CoreBridge.install()`，安装桥接、注册模块并加载配置。之后每个 tick 通过缓存的 `Method` 调用 `VanillaBridge.tick()`。桥接还有独立的游戏状态读写，核心模块的调用顺序如下。

1. `RootState.tick()` 递增计数。若没有 `GameApi`，直接返回。
2. `EventDetector.poll()` 清空并复用同一个 `Events` 对象。它比较前后两次的世界状态、受伤计时和攻击键状态，识别进出世界、受伤和按下攻击键。调用方须在下次轮询前读完结果。
3. `RootState` 先分发本次检测到的事件，再调用 `ModuleManager.tick()`。只有 `inGame() && inWorld()` 成立时，管理器才按注册顺序遍历模块快照，并调用已启用模块的 `onTick()`。

每次事件分发和每次进入模块遍历的 tick 都会用 `new ArrayList<>(modules)` 复制一份快照。即使只启用少数模块，复制和遍历的工作量仍随注册模块数增长。单个模块的事件回调或 `onTick()` 抛出 `RuntimeException` 时，管理器按模块 ID 累计错误并继续遍历，可通过 `ModuleManager.errors()` 查看计数。

## 3. 渲染路径

`OverlayRenderer.render()` 完成绑定后先轮询输入，再判断世界状态。这里的 `inWorld` 要求游戏接口可用且 `api.inGame() && api.inWorld()` 成立。只有满足以下条件才调用 `drawFrame()`。

```java
gui.isOpen() || (inWorld && currentScreen() == null)
```

- **HUD** 在世界中，每帧的渲染回调都会通过 `updateHudModels()` 刷新护甲、药水和目标信息。刷新发生在绘制判断之前，因此打开原版界面时仍可能刷新模型。常规 HUD 只在世界中且没有原版界面时绘制。
- **Keystrokes 和 CPS** 每次轮询读取移动键、空格和鼠标状态。鼠标左右键分别用 `ArrayDeque<Long>` 保存按下瞬间的纳秒时间戳。新增点击或查询 CPS 时，从队首移除超过一秒的记录，队列长度即为该键的 CPS。持续按住只记录一次，时间戳入队涉及装箱。
- **ESP 投影** 仅在 `tracers` 启用且目标列表非空时，`drawEsp()` 才在目标循环前各计算一次视图矩阵和透视投影矩阵。该次绘制的所有目标共用这两个矩阵，通过 `shouldDraw()` 筛选后逐个调用 `EspModel.projectBox()`。Keystrokes 直接使用屏幕坐标。

## 4. 已有的常量与缓存

| 位置 | 复用内容与范围 |
| --- | --- |
| `CoreBridge` 和 `VanillaBridge` | 桥接方法和 Minecraft 常用成员在安装时解析。首次见到玩家或玩家运行时类变化时，`ensurePlayer()` 绑定玩家成员。按键等成员按需绑定。每个 tick 直接使用字段中缓存的 `Method` 和 `Field` 做反射调用和读写。`VanillaBridge` 只保留当前玩家类的这组成员，用实例字段缓存即可，未使用 `ClassValue` 按类存储。 |
| `OverlayRenderer` | GL 常量、颜色和键码使用静态常量。字体、LWJGL 输入和绘制方法在绑定后复用。HUD 模型实例跨帧保留，显示内容逐帧更新。 |
| `Rng` | 每个实例复用一个 `SplittableRandom`，在实例锁内访问随机源。高斯采样缓存 Box–Muller 生成的另一个样本，供下次调用使用。 |
| `ClickTiming` | 延迟下限和重试上限为常量。复用传入的 `Rng` 时，`nextDelayNanos()` 和 `CpsDistribution.nextIntervalNanos()` 用基本类型计算，单次采样没有显式对象分配。`burst()` 会按请求数量分配 `long[]`。 |

缓存只覆盖部分成员。例如 `targetDistance()`、`fillArmor()` 和 `fillPotions()` 仍会查找反射成员。绘制 HUD 时还会构建已启用模块的显示列表和文本。

## 5. 已知性能注意点

- **Lunar 的 `overlays` 可能偏高。** `GuiIngame.renderGameOverlay` 和 `GuiScreen.drawScreen` 都触发 `guiRender`。`GameRuntime` 在判断能否绘制之前就递增计数，同一帧可能计数多次。`overlay ready` 表示绑定成功，之后每个满足绘制条件的游戏帧都会绘制 HUD。首次绘制可查 `aac.log` 中的 `hud drawn first time`。
- **ClickGUI 打开时每帧重建命中区域。** `drawClickGui()` 清空并复用 `hits` 列表，为可见控件重新创建 `Hit` 对象。HUD 编辑器也会重建命中区域。普通 HUD 和编辑器预览可能在同一帧先后调用 `drawHudInternal()`，因此矩阵的复用范围是单次 `drawEsp()`。
- **ESP 的采集成本取决于玩家数。** `VanillaBridge.espTargets()` 只遍历 `World.playerEntities`，跳过空项和本地玩家。它逐人查找位置、尺寸、生命值和名称等成员并创建目标对象。距离筛选发生在列表构建之后，缩短绘制距离仍需遍历玩家列表。

## 6. 如何测量

1. **确认注入和统计来源。** 默认在 `~/.aac/logs/agent.log` 中查找 `patched` 或 `retransformed`。若有 `stats:` 行，可直接读取其中的 `avgTickMs`。当前安装流程没有调用写入该行的 `AacAgent.startStatsThread()`，而由 `GameBootstrap` 启动 `StatsThread`，约每 5 秒向游戏标准输出打印一行以 `[AAC]` 开头的 `GameRuntime.summary()`。
2. **解读间隔和计数。** `avgTickMs` 是从启动以来相邻 `clientTick` 入口时间差的累计平均值，只计入大于 0 且小于 5 秒的间隔，无有效样本时为 0。约 50 ms 对应约 20 次 tick/秒。该值包含两次回调之间的游戏运行和等待时间，无法据此推算单次 `RootState.tick()` 耗时。
3. **对比相同场景。** 固定客户端、分辨率、帧率上限和玩家数，预热后分别记录普通 HUD、打开 ClickGUI、启用 ESP 时等长时间内的帧时间及统计行。用首尾 `ticks`、`renders`、`overlays` 的差值比较各类回调频率。要定位耗时和分配，可用 JVM 分析器分别查看 `VanillaBridge.tick()` 和 `OverlayRenderer.render()` 的调用栈及分配记录。
4. **验证行为回归。** 在仓库根目录执行 `gradle test`，Windows 也可用 `.\gradlew.bat test`。单元测试覆盖逻辑行为，客户端帧时间和分配量需要在实际游戏中测量。更多测试入口见[测试与集成验证](TESTING.md)。
