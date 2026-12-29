# AAC 性能与测量

## 2026-12-29 冷启动实测

以下两条统计来自 Minecraft 1.8.9 客户端的标准输出，原始摘录见[实测记录](VERIFICATION_LOG.md)和[冒烟测试](SMOKE_TEST.md)。两次冷启动（`premain`）均注册了 99 个模块，启用 7 个。

| 客户端 | 采样时的累计统计 |
| --- | --- |
| Lunar Client 1.8.9（JDK 17） | `ticks=126 renders=0 overlays=1614 guiInputs=0 avgTickMs=60.46` |
| CheatBreaker（CB）1.8.9（构建 2026.11.0） | `ticks=54 renders=252 avgTickMs=52.66` |

**`avgTickMs` 只能近似反映客户端主循环的 tick 节奏。** `GameRuntime` 用相邻两次 `clientTick` 入口的时间差计算累计平均值，单位为毫秒。只计入大于 0 且小于 5 秒的间隔，无有效样本时返回 0。间隔包含游戏逻辑、渲染和等待时间，无法从中分离出 AAC 单次 tick 的耗时。

`ticks`、`renders`、`overlays` 分别累计 `clientTick`、`clientRender`、`guiRender` 的回调次数。Lunar 的 1614 次 GUI 回调和 CB 的 252 次渲染回调来自不同入口，都不能当作 HUD 实际绘制帧数。CB 摘录未列出 `overlays`，不能按 0 处理。

**目前尚未做正式性能基准测试。** 每个客户端只摘录了一条冷启动统计，采样时的 tick 数也不同。这两条记录可用于核对回调是否触发，不能据此比较客户端快慢或量化优化收益。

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

### ESP 距离与背面剔除

`drawEsp()` 仅在 Tracers 启用时向桥接层请求目标列表。列表为空就返回，否则所有目标共用本次调用计算的视图矩阵和透视投影矩阵。每个目标按以下顺序处理。

1. `tracers.shouldDraw()` 按模块设置检查距离和目标类型。调用时视线参数固定为 `true`，这里没有检测墙体遮挡。
2. `espVisible()` 先用 `RenderCullingModel.inRange()` 比较目标到相机眼位的距离平方与 `64²`。即使模块距离设得更远，超过 64 格的目标也会被剔除。
3. 再用视图矩阵旋转部分的 Z 行计算目标深度。`inFront()` 只保留 `viewZ <= -ESP_NEAR`（`ESP_NEAR = 0.05f`）的目标，剔除相机背后的目标以及位于相机与近裁剪面之间的目标。
4. 只有通过筛选的目标才调用 `EspModel.projectBox()`。投影矩形有效时才绘制方框、连线和标签。这是 HUD 上的二维投影，世界 3D 绘制进展见[已知问题](KNOWN_ISSUES.md)。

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
- **ESP 的采集成本取决于玩家数。** `VanillaBridge.espTargets()` 只遍历 `World.playerEntities`，跳过空项和本地玩家。它逐人查找位置、尺寸、生命值和名称等成员并创建目标对象。距离筛选发生在列表构建之后，缩短绘制距离仍需遍历玩家列表。

## 6. 如何复核统计

1. 在默认的 `~/.aac/logs/agent.log` 中查找 `patched` 或 `retransformed`，确认目标类已改写。
2. 在游戏标准输出中查找 `[AAC] started=true`。`StatsThread` 约每 5 秒打印一条 `GameRuntime.summary()`。比较同次运行中至少两条记录，用计数差除以实际间隔秒数得到回调频率。`avgTickMs` 是累计均值，两次均值相减无法得到这段时间的平均 tick 间隔。
3. 用[测试与集成验证](TESTING.md)中的单元测试检查行为回归。帧时间和分配量需要在实际客户端中测量。

## 7. 正式基准测试计划（待开展）

1. **建立对照组。** 每个客户端单独测试，固定硬件、JDK、客户端构建、世界、视角、玩家数、分辨率和帧率上限。先测未加载 AAC 的基线，再分别测加载 AAC 后关闭模块、显示普通 HUD、打开 ClickGUI 和启用 Tracers 的场景。
2. **分别测量启动和稳定运行。** 单独记录冷启动和热注入耗时。进入世界并预热后，按相同时长重复采样，报告各场景的帧时间中位数、P95 和 P99，保留原始样本及模块配置。
3. **定位耗时与分配。** 用 JVM 分析器检查桥接层的 tick 和 `OverlayRenderer.render()`。改变目标数量、距离和朝向，分别统计目标采集、投影及绘制耗时，核对剔除前后的目标数，再评估是否需要扩展反射缓存或减少临时对象。
