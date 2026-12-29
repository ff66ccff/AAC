# AAC 反检测与性能说明

本文说明 Minecraft 1.8.9 客户端中 AAC 如何生成点击间隔和视角轨迹、哪些游戏方法会触发回调，以及这些回调会带来哪些开销。行为拟真无法保证规避反作弊检测。请遵守所在服务器的规则。

相关审计见[反检测审计](ANTI_DETECTION_AUDIT.md)，注入描述符与运行约束见[注入与运行协议](PROTOCOL.md)。当前 `Modules.ids()` 列出 **99 个唯一模块 ID**，`en_us.json` 和 `zh_cn.json` 各有 **441 个顶层键**，两份文件的键名完全一致。这些数字只反映模块清单和语言资源的规模。客户端实测范围见[验证记录](VERIFICATION_LOG.md)。

## 1. 行为拟真模型

`aac-core` 的 `dev.aac.core.human` 包提供随机采样、点击计时和视角插值工具。模块自行决定何时采样、何时把结果写入游戏。

### 1.1 随机采样与角度计算

`Rng(long seed)` 在种子和调用顺序相同时可复现采样序列。`Rng()` 用 `System.nanoTime()` 作为种子。实例锁保护底层的 `SplittableRandom` 和缓存的高斯样本。

| 方法 | 行为 |
| --- | --- |
| `nextDouble()`、`nextFloat()` | 前者在 `[0, 1)` 内均匀采样，后者把双精度样本转为 `float`，舍入后可能得到 `1.0f`。 |
| `nextLong(bound)` | 在 `[0, bound)` 内取整数。`bound <= 0` 时返回 0。 |
| `range(min, max)`、`rangeInt(min, max)` | 浮点采样区间为 `[min, max)`，整数采样包含两端。`max <= min` 时均返回 `min`。 |
| `gaussian()` | 用 Box–Muller 变换生成一对标准正态样本，缓存其中一个供下次使用。 |
| `truncatedGaussian(mean, sd, min, max)` | 先按大小排列边界。区间宽度不超过 `1e-12` 时返回下界。最多尝试 64 次，采样失败或标准差非正时，将均值限制在区间内返回。 |
| `chance(probability)` | 概率不大于 0 时返回 `false`，不小于 1 时返回 `true`，其余按给定概率采样。 |

`Jitter.wrapDegrees` 把角度归入 `[-180°, 180°)`，`wrapAngleDifference(from, to)` 对 `to - from` 做同样的处理，得到带符号的最短转角。`gaussianJitter` 在 `±maxAbs` 内采样，`sigma` 或 `maxAbs` 非正时返回 0。`randomSign` 等概率返回 ±1，`clamp` 提供 `float` 和 `double` 两种重载。

### 1.2 点击间隔与实际点击次数

`ClickTiming` 用纳秒表示间隔，下限为 1 毫秒（`MIN_DELAY_NANOS`）。抖动比例限制在 `[0, 0.9]`，`NaN` 按 0 处理。

- `nextDelayNanos` 先把基础间隔提高到至少 1 毫秒，再按给定比例加入均匀抖动。每次有 15% 的概率再停顿一小段时间，时长约为基础间隔的 5% 到 15%。
- `burst` 每次新建一个数组，数量非正时返回空数组。同一批内，相邻间隔的差值在有抖动时至少为基础间隔的 10%，无抖动时至少为 1 毫秒。最多重抽 32 次，仍不满足时取上一间隔加最小差值再加 1 毫秒。
- `CpsDistribution.nextIntervalNanos` 使用实例配置或调用时指定的参数，以 `1e9 / targetCps` 纳秒为基准，扣除微停顿的期望增量。目标 CPS 非正或为 `NaN` 时取 1，上限为 1000。`mean()` 返回实例配置的目标 CPS，实际点击频率还受间隔下限和 tick 调度影响。

`AutoClickerModule` 在启用且处于世界中时，由 `onTick` 读取纳秒时钟，无需单独的线程或休眠。默认要求按住攻击键。未满足按键条件的每个 tick，以及刚开始连续点击的那个 tick，都会重新设置计时起点，并从 60 到 130 毫秒之间抽取整数作为起始等待时间。

每到一次预定时间，模块就调用 `game.leftClick()`，按刚用完的间隔推进 `lastClickNanos`，再由 `drawInterval()` 取下一个间隔。每个 tick 最多调用 3 次，若仍有积压，就把计时起点重置为当前时间。`HUMAN` 模式开启 `burst` 时按批取用 3 到 6 个间隔，关闭时每次新建 `CpsDistribution`；`LINEAR` 模式从基础间隔开始。两种模式都会应用 `jitter` 设置：`jitter_mode=UNIFORM` 使用均匀偏移，`GAUSSIAN` 使用截断高斯偏移，结果始终不低于 1 毫秒。

`clickCount()` 从本次启用开始累计点击调用次数。`lastCps()` 统计 64 个槽位的环形缓冲区中最近一秒的记录。两者都只统计模块发起的调用。

### 1.3 视角轨迹与反应延迟

`AimNoise.fractal1D` 用种子生成 `[-1, 1]` 范围的一维噪声，最多叠加 16 层，每层频率翻倍、振幅减半。`smoothStep`、`smootherStep` 和 `easeOutExpo` 分别提供三次、五次和指数缓动。`pitchWeightedError` 在水平误差绝对值不超过 0.5° 时返回 1，其余情况下按俯仰误差返回 0.6 到 1 之间的系数。它和 `fractal1D` 都不消耗传入的 `Rng`。

`RotationPath` 用最短水平转角和俯仰角差计算角距离，再除以角速度得到持续时间，最短为 0.03 秒。角速度非正时取 180°/秒。`sample` 按限制在 `[0, 1]` 内的 `smoothness` 混合线性进度与三次缓动进度，到达持续时间后返回终点。

平滑度不超过 0.8 且角距离至少为 `1e-9` 度时，每条轨迹有 20% 的概率在最后 20% 的时间内给主轴叠加一次先增后减的偏移。随机幅度参数取自 `[1°, 4°)`，实际偏移还取决于采样时刻。次轴的噪声幅度上限从 0.25° 逐渐减到 0。`isFinished`、`durationSeconds` 和 `target` 分别用于判断是否结束、读取持续时间和获取目标角度。

`AimAssistModule` 按 `game.tickCount()` 计时，每 tick 折算为 0.05 秒。开始跟踪、切换候选目标或目标任一轴的角度变化超过 3° 时，模块用 `reaction` 乘以 `1 + [-0.3, 0.3)` 内的均匀随机数。模块已接入 `AimSmoothingModel`：`smooth_speed` 和 `max_step` 会用于 `stepTowards`，水平角和开启 `vertical` 时的俯仰角都经过平滑更新；`HUMAN` 与 `NONE` 两种模式都走这层输出平滑。

等待结束后，`HUMAN` 模式按轨迹已用时间采样，`NONE` 模式按角速度线性步进。两种模式都更新水平角，仅在开启 `vertical` 时更新俯仰角。误差超过 `range` 时停止跟踪，小于 0.05° 时直接对齐并结束轨迹。目标无效或离开世界时清除跟踪状态。

### 1.4 HumanProfile 预设

`HumanProfile` 的六个参数依次为 `aimSpeedDegPerSec`、`aimSmoothness`、`clickJitterPercent`、`clickMinDelayMs`、`responseSeconds` 和 `responseSpreadSeconds`，各有同名访问器。

| 预设 | 角速度（°/秒） | 平滑度 | 点击抖动比例 | 最短点击间隔（毫秒） | 反应时间（秒） | 反应时间浮动范围（秒） |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| `LEGIT` | 110 | 0.80 | 0.12 | 60 | 0.18 | 0.05 |
| `BALANCED` | 170 | 0.65 | 0.18 | 45 | 0.14 | 0.06 |
| `AGGRESSIVE` | 260 | 0.45 | 0.25 | 35 | 0.10 | 0.07 |

### 1.5 Panic 紧急关闭

`PanicModule` 的 `mode` 支持 `TOGGLE` 和 `HOLD` 两种触发方式。触发 Panic 动作后，`RootState.disableAllModules()` 遍历模块管理器中的全部模块，关闭所有已启用模块，保留绑定和设置，并保存当前配置。

## 2. Minecraft 1.8.9 的 hook 列表

`AacAgent.buildSpecs()` 汇总所有候选规则，按目标类分组。环境识别结果不会把规则筛成某一种映射。入口通知使用方法入口（`ENTRY`）；补丁器也定义了普通返回指令前的通知点（`BEFORE_RETURN`）。

下表按逻辑名称列出七种普通通知、一个聊天拦截和一个方块渲染取消决策，CB 指 CheatBreaker。槽 0 是实例方法的 `this`，槽 1 是第一个显式参数。完整方法描述符见[注入与运行协议](PROTOCOL.md)。

| hook | 目标方法与映射 | 传入对象 | 回调行为 |
| --- | --- | --- | --- |
| `clientTick` | `Minecraft.runTick()`，覆盖 OBF 的 `ave#s`、SRG 的 `func_71407_l`、Lunar 的 `runTick` 和 CB 的 `CB_MC_RUN_TICK` | 槽 0，Minecraft | 首次调用时安装桥接层，每次都调用 `CoreBridge.tick`。 |
| `clientRender` | 仅 CB 的 `Minecraft.runGameLoop()`（`CB_MC_RUN_GAME_LOOP`） | 槽 0，Minecraft | 增加 `renders` 计数，调用 `CoreBridge.overlay`。 |
| `guiInput` | Lunar 的 `GuiScreen.handleInput()`，类名和方法名均查 SRG 表 | 槽 0，GuiScreen | 只增加 `guiInputs` 计数。 |
| `guiRender` | `GuiIngame.renderGameOverlay(float)` 和 `GuiScreen.drawScreen(int, int, float)`，均覆盖 OBF、SRG、NAMED | 槽 0，GuiIngame 或 GuiScreen | 增加 `overlays` 计数，调用 `CoreBridge.overlay`。 |
| `renderBlock` | `BlockRendererDispatcher.renderBlock`，覆盖 OBF、SRG、NAMED | 槽 1，方块状态 `IBlockState` | 转交 `Adapter.onRenderBlock`，不传方块坐标。 |
| `renderBlockPos` | `BlockRendererDispatcher.renderBlock` 的方块位置入口 | 槽 1，`BlockPos` | 通过运行时分发槽转交方块位置对象。 |
| `renderEntity` | `RenderManager.doRenderEntity`，覆盖 OBF、SRG、NAMED | 槽 1，实体 `Entity` | 转交 `Adapter.onRenderEntity`。 |
| `chatSend` | `EntityPlayerSP.sendChatMessage(String)` 的 OBF `bew#e`、SRG `func_71165_d`，以及 CB `IlllIIIIlllIIIllllIIlIllI.IllIIIIllIIlIIIllIIllIlll(Ljava/lang/String;)V` | 槽 1，原始消息字符串 | 由 `aac.chat` 的 `Function<String, Boolean>` 决定是否取消发送；返回 `Boolean.TRUE` 时在原方法入口直接返回。 |
| `renderBlockCancel` | `BlockRendererDispatcher.renderBlock` 的方块状态入口 | 槽 1，方块状态 `IBlockState` | 由 `aac.blockCancel` 的 `Function` 决定是否在入口返回 `false`，跳过原方块渲染方法体。 |

`HookPlan.lunar1889()` 对 `runTick` 直接使用具名方法，对 `handleInput` 则读取映射。仓库中 1.8.9 的 SRG 表把 `GuiScreen` 映射为 `axu`，因此 `guiInput` 实际匹配 `axu#func_146269_k()V`。

## 3. 分发属性与字节码改写

`aac.runtime`、`aac.chat` 和 `aac.blockCancel` 都是 JVM 内部共享的对象。补丁通过 `System.getProperties().get(...)` 读取它们，不能用 `-D` 传入的字符串代替回调。新增指令直接写入目标方法，只引用 JDK 类型，不调用 `Hooks.*`，也不向宿主类添加分发方法。

### 3.1 普通通知使用 `aac.runtime`

`GameBootstrap.attachToAgent()` 和 `Hooks.attach()` 把运行时对象作为 JVM `System.getProperties()` 中的对象值写入 `aac.runtime`；`Hooks.attach()` 对非 `BiConsumer` 对象包装一个反射调用 `onHook(String, Object)` 的 `BiConsumer`。注入指令每次从该属性取值并调用 `BiConsumer.accept(hookName, arg)`，补丁只读取 `objectArgs[0]` 指定的对象，未指定槽位时传 `null`。`aac.runtime` 是进程内对象槽，不是可由 `-Daac.runtime=...` 字符串替代的回调配置。

**普通通知没有空值检查或异常保护。** 如果属性缺失、类型不符或回调抛出异常，目标方法可能中断。`Hooks` 供测试和共享类加载器的调用方直接使用。它的 `dispatch` 会检查类型并捕获回调异常，这层保护不适用于内联指令。

### 3.2 聊天拦截使用 `aac.chat`

首次 `clientTick` 触发 `CoreBridge.install`。在安装适配器前，只有当 `aac.chat` 为空时，桥接层才会写入默认的 `Function<String, Boolean>`，把原始消息交给 `RootState.handleChatMessage`。CB 1.8.9 的聊天发送入口也已接入：owner 为 `IlllIIIIlllIIIllllIIlIllI`，方法为 `IllIIIIllIIlIIIllIIllIlll(Ljava/lang/String;)V`，参数槽为 1，位置为 `ENTRY`。

`Hooks.chatSend` 和内联的 `emitChat` 都把 `aac.chat` 当作 `Function<String, ?>` 读取。补丁只在 `Boolean.TRUE.equals(result)` 成立时提前返回，取消本次发送；属性缺失、类型不符、结果为 `false` 或 `null`，以及读取属性或执行回调时抛出 `Throwable`，都会继续执行原发送方法。

默认处理器先排除空引用、命令表尚未初始化和重入的情况，再对消息调用 `trim()`。只有以半角句点 `.` 开头且长度至少为 2 的文本才会交给命令表。普通聊天和单独的 `.` 原样放行。分发正常结束时，即使命令未知也会拦截原文。

**点号命令和反馈都有可能发往服务器。** 缺少匹配入口或处理失败时，原文可能照常发送。即使拦截成功，非空反馈也可能经 `GameApi.sendChat` 调用玩家的发送方法，重入保护会放行这条反馈。详见[聊天命令说明](COMMAND_HOOKS.md)。

### 3.3 方块取消使用 `aac.blockCancel`

`Hooks.blockCancel` 从 `aac.blockCancel` 读取 `Function`，把方块状态作为参数调用；只有 `Boolean.TRUE` 才返回取消结果。`BytecodePatcher.emitDecision` 在目标方法入口内联同样的读取、类型转换、函数调用和 `Boolean.TRUE.equals` 判断，返回值为真时对布尔返回方法写入 `false` 并跳过原方法体。属性为空、类型不符或回调抛出 `Throwable` 时，异常处理路径继续执行原方法。

### 3.4 BlockPos 与 renderEntity 的内联约束

`renderBlockPos` 和 `renderEntity` 与其他普通通知遵循同一条内联规则：目标方法内直接读取 `System.getProperties().get("aac.runtime")`，转换为 JDK 的 `BiConsumer`，再以 hook 名称和一个对象参数调用 `accept`。注入点不调用 `Hooks.renderBlockPos`、`Hooks.renderEntity` 或其他 AAC 类，不向宿主类增加字段、方法、签名或继承关系；`BlockPos` 和实体对象只作为 `Object` 参数进入运行时分发。

### 3.5 匹配与重转换限制

`GameTransformer.transform` 先按类名查找规则。`BytecodePatcher.isPatched` 在输入字节中扫描 `aac.runtime`、`aac.chat` 和 `aac.blockCancel` 三个 ASCII 字符串，命中任意一个就跳过整个类。这项检查无法判断每个方法是否都已改写。其余类按方法名和描述符匹配，描述符也支持通配符 `*`。没有匹配的方法时，`patch` 返回 `null`。

重转换（`retransformClasses`）受 JVM 类结构限制。补丁只修改现有方法体，不增删字段或方法，不改变方法签名和继承关系。ASM 使用 `ClassWriter.COMPUTE_MAXS` 计算最大栈深度和局部变量槽数，保留原有栈映射帧。普通通知不增加分支。聊天拦截需要条件返回和捕获 `Throwable` 的异常表项，补丁为异常处理入口和继续执行原方法的位置显式写入 `F_SAME1` 和 `F_SAME` 帧。

## 4. 安装顺序与类加载器

冷启动的 `premain` 和热注入的 `agentmain` 共用 `AacAgent.install`。安装方法首次执行时就设置 `installed`，后续调用会直接返回。正常安装按以下顺序执行。

1. 识别 Lunar 宿主。能定位到 agent JAR 时，尝试用 `appendToBootstrapClassLoaderSearch` 把它加入引导类加载器的搜索路径。Lunar 也执行这一步。
2. 检查已加载的类，记录环境，构建全部候选规则，通过 `addTransformer(t, true)` 注册支持重转换的 `GameTransformer`。
3. 调用 `GameBootstrap.attachToAgent()` 发布 `aac.runtime`，再调用 `retransformLoaded`。这个顺序保证主动请求重转换前已发布运行时，但注册与发布之间仍可能有其他线程加载目标类。
4. 从已加载的类中排除数组、基本类型和接口，只保留类名在计划内且通过 `isModifiableClass` 检查的类。若有目标，就一次性调用 `retransformClasses`。若没有，就等待后续类加载。

两种入口都会尝试重转换。源码只在最后记录 `isRetransformClassesSupported()` 的结果，没有事先检查。注册 transformer 失败会中断本次安装，没有降级注册或自动重试。批量重转换失败时会记录错误，不会逐类重试，已注册的 transformer 仍可处理后续加载的类。

### Lunar 与其他宿主的区别

`detectLunarHost()` 检查 `lunar.dataDir` 属性是否存在（空字符串也算），或系统类加载器能否找到 `com/moonsworth/lunar/genesis/Genesis.class`。任一条件满足就设置 `lunarHost`。仅由 `HookPlan.detectEnvironment` 从已加载类名推断出 Lunar，不会设置这个标志。

| 入口 | 非 Lunar 宿主在 `install` 返回后的操作 | Lunar 宿主 |
| --- | --- | --- |
| `premain` | 默认尝试把 agent JAR 路径追加到 `java.class.path`，已有该路径则跳过。仅当 `aac.extendClassPath` 的值严格等于小写 `false` 时关闭。 | 跳过路径扩展。 |
| `agentmain` | 调用 `exposeToGameLoaders`，尝试通过公开的 `addURL(URL)` 向符合条件的 `URLClassLoader` 注册 JAR。 | 跳过 `exposeToGameLoaders`。 |

热注入会排除引导类加载器和系统类加载器，按加载器实例去重。候选加载器的类名须以 `com.moonsworth.lunar.` 或 `net.minecraft.launchwrapper.` 开头，或者它已加载过 `net.minecraft.` 或 `com.cheatbreaker.` 下的类。

Lunar 的 Genesis 会缓存它加载的类。跳过上述两项操作可减少缓存中残留旧版 AAC 类的风险。游戏方法内联的指令无需解析 AAC 类型。`CoreBridge` 在没有预设适配器且 Minecraft 对象非空时，用 `CoreBridge.class.getClassLoader()` 加载桥接类。对象类名与 CB 的混淆类名完全相同时选择 `CbBridge`，其他情况选择 `VanillaBridge`。

## 5. CheatBreaker 字段探测

`CbBridge` 按 CB 1.8.9 构建 2026.11.0 的混淆名称反射绑定字段和方法。换用其他构建后，绑定可能失效，部分查询会返回默认值。字段探测由 `Boolean.getBoolean("aac.cbprobe")` 控制，**默认关闭**。设置 `-Daac.cbprobe=true` 后，正常安装和运行期间有三个探测时机。

| 日志标记 | 触发时机 |
| --- | --- |
| `cbprobe install` | `bind()` 完成后、创建 `OverlayRenderer` 前。 |
| `cbprobe post` | 设置环境和游戏 API、调用 `RootState.start()` 后，仍在 `CbBridge.install` 内。 |
| `cbprobe tick` | 首次同时满足开关开启、`probedInTick` 为假且 `player() != null` 的 tick，在 `RootState.tick()` 前执行。 |

前两次探测不要求玩家对象存在，可能在记录 Minecraft 字段后输出 `cbprobe no player yet`。第三次会先把 `probedInTick` 设为真，因此同一桥接实例只尝试一次，切换世界不会重置。玩家对象若已就绪，三次探测可能发生在同一个客户端 tick 内。

探测会记录类名、字段名、运行时类型以及部分集合和数组的大小。关闭探测后仍有常规安装日志。

## 6. 性能与可观察行为

- **反射调用。** `CoreBridge` 缓存适配器的 `install`、`tick` 和 `renderOverlay` 方法。`VanillaBridge` 缓存部分游戏和玩家成员，但计算实体角度、读取装备和药水效果时仍会查找字段。`Hooks.wrap` 包装非 `BiConsumer` 对象时，每次调用都反射查找 `onHook`。正常的 `GameRuntime` 直接实现了 `BiConsumer`。
- **世界渲染。** 对象为空或适配器未实现 `CoreBridge.Adapter` 时跳过通知，否则直接调用接口。`VanillaBridge` 只累计方块回调次数，并按对象身份去重缓存最多 128 个实体，每次 tick 开始时清空实体列表。Tracers 在 HUD 上绘制投影框和连线。详见[渲染入口](RENDER_HOOKS.md)。
- **界面绘制。** `OverlayRenderer.render` 成功绑定且未因异常停用时才轮询输入。在世界中时更新 HUD 模型。只有处于世界中且 `currentScreen() == null` 时才绘制 HUD。打开 AAC 界面也会触发绘制，此时按状态显示 HUD 编辑器或 ClickGUI。
- **对象分配。** `RotationPath.sample(secondsElapsed)`、`RotationPath.target()` 和 `AimAssistModule.currentError()` 都返回新数组。ClickGUI 复用 `hits` 列表，每次绘制会清空并重新添加命中区域。`visibleModules` 和 `visibleSettings` 会创建结果列表。
- **统计口径。** `avgTickMs` 统计相邻两次客户端 tick 入口之间的平均间隔，只计入大于 0 且小于 5 秒的样本，无法单独衡量 AAC 的耗时。`renders` 和 `overlays` 在实际绘制前计数，不能据此推算 HUD 帧数。测量方法见[性能与测量](PERFORMANCE.md)。

类加载器隔离解决的是类型解析和缓存兼容问题。已加载的 agent、改写后的字节码、共享属性和日志仍可检查，输入轮询、点击调用以及视角写入也都是可观察的客户端行为。

## 7. 静默日志

启动参数中加入 `-Daac.nolog=true` 可静默 AAC core 与 agent 的日志。`AacLog` 和 `AgentLog` 都用 `equalsIgnoreCase("true")` 检查该属性；启用后，info、warn、error 在进入文件创建、目录创建和追加写入前直接返回，因此不会写入 `aac.log` 或 `agent.log`。这两个 logger 的源码也没有把这些消息输出到标准输出或标准错误。关闭该属性或省略它时，日志照常写入，便于排查启动和运行问题。此设置只控制日志，不会移除 `aac.runtime`、`aac.chat`、`aac.blockCancel`、已加载的 agent 或字节码改写。
