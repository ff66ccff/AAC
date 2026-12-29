# AAC 反检测与性能说明

AAC 关注行为拟真与最小侵入，但不承诺规避任何反作弊系统。本文件仅用于学习与个人使用，请遵守所连接服务器的规则。

## 1. 行为拟真层：humanization 数学层

行为拟真代码位于 aac-core 的 dev.aac.core.human 包中，模块使用这些独立的数学和状态模型。

### 1.1 Rng

Rng 封装受实例监视器保护的 SplittableRandom。Rng(long seed) 使用确定性种子，相同种子会产生相同序列；Rng() 使用 System.nanoTime() 作为种子。

实际公开 API：

- nextDouble()：返回 [0, 1) 的均匀 double。
- nextFloat()：返回 [0, 1) 的均匀 float。
- nextLong(long bound)：返回 [0, bound)；bound <= 0 时返回 0。
- range(double min, double max)：返回 [min, max)；max <= min 时返回 min。
- rangeInt(int min, int max)：返回包含两端的整数区间 [min, max]；max <= min 时返回 min。
- gaussian()：通过带缓存样本的 Box–Muller 变换生成标准正态样本。
- truncatedGaussian(double mean, double sd, double min, double max)：拒绝采样生成 [min, max] 内的高斯值，最多尝试 64 次，失败后返回被夹紧的 mean。
- chance(double probability)：按概率返回布尔结果；不大于 0 总是 false，不小于 1 总是 true。

### 1.2 ClickTiming

ClickTiming 生成纳秒级点击间隔，结果至少为 MIN_DELAY_NANOS，即 1 ms。

nextDelayNanos(long baseDelayNanos, double jitterPercent, Rng rng) 以基础间隔为中心加入 +/- jitterPercent * base 的均匀抖动，并以 15% 概率加入 [0.5, 1.5] * base * 0.10 的额外微停顿。基础间隔至少为 1 ms。

burst(Rng rng, long baseDelayNanos, double jitterPercent, int count) 返回 max(0, count) 个间隔。相邻值不会相同；jitterPercent > 0 时，相邻值至少相差基础间隔的 10%，最多重抽 32 次，仍不满足时使用后备值。非正 count 返回空数组。

CpsDistribution(double targetCps, double jitterPercent) 保存目标 CPS 和抖动比例；targetCps 被限制为正数且最多为 1000，jitterPercent 被限制到 [0, 0.9]。它提供 nextIntervalNanos(Rng rng)、nextIntervalNanos(Rng rng, double targetCps, double jitterPercent) 和 mean()。采样以 1e9 / targetCps 为平均间隔，在均匀抖动上加入低概率右偏微停顿，并用 PAUSE_COMPENSATION 抵消平均值。

### 1.3 AimNoise

AimNoise 提供平滑噪声、缓动和反应延迟：

- fractal1D(Rng rng, int seed, double t, int octaves)：返回 [-1, 1] 的一维分形 value noise；频率逐 octave 翻倍，振幅减半，最多 16 个 octave；rng 为对称 API 参数，实际不会消耗。
- smoothStep(double from, double to, double t)：三次 smoothstep。
- smootherStep(double from, double to, double t)：五次 smootherstep，两端的一阶和二阶导数为零。
- easeOutExpo(double t)：指数 ease-out。
- humanResponseDelaySeconds(Rng rng, double baseSeconds, double spreadSeconds)：以 spreadSeconds / 2 为标准差生成有界高斯反应延迟，结果不小于 0。
- pitchWeightedError(Rng rng, double yawError, double pitchError)：按 pitch 误差将 yaw 修正因子限制在 [0.6, 1.0]；yaw 误差不超过 0.5 度时返回 1.0，rng 未使用。

### 1.4 RotationPath

RotationPath(Rng rng, double yaw0, double pitch0, double yaw1, double pitch1, double speedDegPerSec, double smoothness) 创建一次旋转。yaw 差值使用 Jitter.wrapAngleDifference(yaw0, yaw1)，pitch 使用直接差值；持续时间为角距离除以角速度，最短 0.03 秒，非正 speedDegPerSec 使用 180.0。

sample(double secondsElapsed) 先计算 t，再用 AimNoise.smoothStep(0.0, 1.0, t) 与线性 t 按 smoothness 混合。smoothness 被限制到 [0, 1]。当 smoothness 不超过 0.8 且角距离非零时，有 20% 概率在后 20% 时间对主轴加入 1 至 4 度 overshoot；次轴加入振幅为 0.25 度且随时间衰减的 AimNoise.fractal1D wobble。secondsElapsed <= 0 返回起点，达到 duration 返回终点。

其他 API 是 isFinished(double secondsElapsed)、durationSeconds() 和 target()。前者按总持续时间判断完成，后两者分别返回持续时间和新建的目标 {yaw, pitch} 数组。

### 1.5 Jitter

Jitter 的实际静态 API 是 gaussianJitter(Rng rng, double sigma, double maxAbs)、randomSign(Rng rng)、wrapDegrees(double deg)、wrapAngleDifference(double from, double to)、clamp(double v, double min, double max) 和 clamp(float v, float min, float max)。其中 wrapDegrees 将角度放入 [-180, 180)，wrapAngleDifference 返回最短有符号旋转；非正高斯参数返回 0.0。

### 1.6 HumanProfile

HumanProfile 有三个预设：

- LEGIT(110.0, 0.80, 0.12, 60.0, 0.18, 0.05)
- BALANCED(170.0, 0.65, 0.18, 45.0, 0.14, 0.06)
- AGGRESSIVE(260.0, 0.45, 0.25, 35.0, 0.10, 0.07)

六个构造参数依次是 aimSpeedDegPerSec、aimSmoothness、clickJitterPercent、clickMinDelayMs、responseSeconds 和 responseSpreadSeconds。访问器是 aimSpeedDegPerSec()、aimSmoothness()、clickJitterPercent()、clickMinDelayMs()、responseSeconds() 和 responseSpreadSeconds()。它们是模块默认取值，模块仍可单独调整设置。

### 1.7 AutoClickerModule 与 AimAssistModule

AutoClickerModule 不创建线程，也不 sleep。onTick(GameApi game) 使用 nanoClock.getAsLong()、lastClickNanos 和 nextIntervalNanos 累加纳秒时间；达到间隔时调用 game.leftClick()，执行 lastClickNanos += nextIntervalNanos，并通过 drawInterval() 为每次点击重新抽取间隔，每 tick 最多发出 3 次点击。停止按键后和刚开始按住时，drawHesitation() 从 60 ms 到 130 ms 抽取犹豫间隔。

HUMAN 模式的 burst 开启时按 3 到 6 个间隔调用 ClickTiming.burst，关闭时创建 ClickTiming.CpsDistribution；LINEAR 模式使用基础间隔和均匀抖动。模块还用固定的 recentClicks[64] 支持 clickCount() 和最近一秒的 lastCps()。

AimAssistModule 按 game.tickCount() 计时，每 tick 为 0.05 秒。新目标或目标变化超过 3 度时，围绕 reaction 生成随机反应延迟；延迟结束后，HUMAN 模式创建 RotationPath，用 path.sample((tick - pathTick) * TICK_SECONDS) 取样，并调用 game.setYaw(float) 和可选的 game.setPitch(float)。目标超出 range、目标无效、世界离开或误差小于 STOP_ERROR_DEG 时清理或完成轨迹；NONE 模式使用 moveLinear 的匀速步进。

## 2. 字节码注入的最小侵入策略

BytecodePatcher.patch(byte[] bytes, List<HookSpec> specs) 只在匹配方法中插入静态 INVOKESTATIC：

- visitCode() 在入口插入 HookSpec.Point.ENTRY。
- visitInsn(int opcode) 在 IRETURN 到 RETURN 的返回指令前插入 HookSpec.Point.BEFORE_RETURN。
- 常规 hook 将 objectArgs 指定的局部变量槽位用 ALOAD 取出，传给 `aac.runtime` 中的 `BiConsumer`；聊天 hook 通过独立的 `aac.chat` 函数处理消息。

写入器是 `new ClassWriter(reader, ClassWriter.COMPUTE_MAXS)`。常规 hook 的分发调用不改变原方法控制流；聊天 hook 会增加条件返回分支和捕获 `Throwable` 后继续执行的异常路径。写入器不重算 frames，保留原有栈映射帧，并由聊天 hook 为新增路径写入对应帧。

BytecodePatcher.isPatched(byte[] bytes) 扫描 `aac.runtime` 和 `aac.chat` 属性键。GameTransformer.transform 看到任一标记就跳过改写，避免重复 patch。没有匹配方法时 patch 返回 null。

冷启动由 `AacAgent.premain(String, Instrumentation)` 安装 transformer；尚未加载的目标类在首次加载时进入 `transform`。热注入由 `agentmain` 安装同一 transformer，并调用 `GameTransformer.retransformLoaded`，只对已加载且可重转换的计划类调用 `retransformClasses`；当时尚未加载的目标类仍由之后的正常加载路径处理。

安装时先把 agent JAR 追加到 bootstrap 搜索路径、注册可重转换的 transformer，并在执行已加载类重转换前发布 `aac.runtime`。补丁不增加方法或字段，使用 `COMPUTE_MAXS`。普通 hook 在入口插入 JDK 类型分发调用；聊天 hook 另有条件返回和捕获 `Throwable` 后放行的分支。被改写的方法不引用 AAC 类。

premain 默认会把 agent JAR 加入 `java.class.path`，可用 `-Daac.extendClassPath=false` 关闭。检测到 Lunar（`lunar.dataDir` 系统属性或 Genesis 类资源）时会跳过这一步。热注入的 `exposeToGameLoaders` 也只在非 Lunar 宿主执行；Lunar 的 Genesis 会把可见类烘焙进缓存，因此不向它的加载器追加 agent JAR。该隔离依赖补丁内联的 JDK-only 分发，以及 `CoreBridge` 通过自身加载器加载桥接类。

## 3. 类加载器隔离与运行时共享

AacAgent.install 会尝试通过 `appendToBootstrapClassLoaderSearch` 追加 agent JAR。非 Lunar 热注入还会检查已加载类的 `URLClassLoader`，并对符合条件的 Lunar/LaunchWrapper/游戏类加载器候选尝试反射调用 `addURL(URL)`；Lunar 宿主明确跳过 `exposeToGameLoaders`，避免 Genesis 烘焙缓存混入 agent 类。

`aac.runtime` 是常规 hook 使用的 JVM 全局属性，保存实现 `BiConsumer` 的运行时对象。另有独立的 `aac.chat` 属性，保存 `Function<String, Boolean>`；聊天入口只调用此函数，不经过 `aac.runtime`。`CoreBridge.install` 在该键为空时安装默认函数，已有值会保留。两条分发路径都让被改写的游戏方法不需要解析 AAC 类型。

## 4. 性能设计

VanillaBridge 在绑定阶段解析 Minecraft 和玩家的 Field/Method，并把句柄保存在字段中；CoreBridge 缓存 installMethod、tickMethod、overlayMethod；Hooks 缓存 cachedRuntime 和 cachedOnHook。因此已完成绑定的主路径调用的是已缓存句柄，不会每 tick 重新查找这些主句柄。

范围需要说清：源码仍会在目标实体角度计算中按实体类查找位置字段，在部分延迟绑定或 HUD 初始化路径中执行查找，反射调用本身也仍存在。因此不能把当前实现描述为整个 tick 完全没有反射开销。

OverlayRenderer.render(Object receiver) 每次 overlay hook 会轮询输入，但只有 gui.isOpen()，或玩家在世界中且 currentScreen() == null 时才调用 drawFrame()；drawHud 只在游戏内场景绘制，drawClickGui 只在 GUI 打开时绘制。绘制和 LWJGL 句柄在 bind 阶段保存。

分配控制包括 AutoClickerModule 的 fixed recentClicks[64]、按需生成并复用的 ClickTiming.burst long[]，以及单例和缓存字段。源码也明确存在 API 需要的分配：RotationPath.sample、RotationPath.target、AimAssistModule.currentError 返回新数组；ClickGUI 每次绘制重建 hits，ClickGuiState.visibleModules 和 visibleSettings 创建结果列表。

## 5. 已实现注意点与仍有限制

这些实现细节描述工程行为，不代表规避检测的保证：

- 普通 hook 在目标方法入口内联 JDK-only 分发，不新增 AAC 方法调用引用；聊天 hook 则单独读取 `aac.chat` 并调用 `Function.apply`。聊天 hook 仅为 OBF/SRG 的 1.8.9 `EntityPlayerSP.sendChatMessage(String)` 注册：去除首尾空白后，只有以半角 `.` 开头且长度至少为 2 的消息才进入命令处理。普通聊天直接放行；回调缺失、返回非 `Boolean.TRUE` 或抛出异常时也继续原方法，因此异常时点号命令可能照常发出。当前没有 CB 聊天 hook。
- Lunar 宿主跳过 `java.class.path` 扩展和热注入 `exposeToGameLoaders`，以避开 Genesis 对可见类的 bake cache；内联分发和桥接类加载路径不要求被改写的类引用 AAC 类。这减少加载器耦合，但不隐藏 agent 或运行时属性。
- CB bridge 使用特定 CheatBreaker 构建的混淆类名和字段/方法名，并通过反射绑定；`-Daac.cbprobe=true` 会在安装后及首次 tick 输出字段探测日志。构建变化可能使绑定失效，防御式查找失败时会退化为默认值；探针也会暴露运行时结构信息。
- `VanillaBridge` 的 yaw/pitch 写入、点击调用及 OverlayRenderer 的输入轮询仍是可观察的客户端行为。它们可能被客户端监控或完整性检查发现；行为拟真不能消除这类信号。
- `renderBlock` 和 `renderEntity` hook 当前用于回调/数据采集，没有实现无世界 3D 绘制。HUD Tracers 等屏幕空间绘制不等同于世界内 3D 效果。
- 当前实现没有混淆层或加密通信机制。注入 agent、系统属性分发、反射绑定及游戏状态变化仍可能留下可检查特征。
