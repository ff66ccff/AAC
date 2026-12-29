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
- objectArgs 指定的局部变量槽位用 ALOAD 取出，作为参数传给 Hooks 静态方法。

写入器是 new ClassWriter(reader, ClassWriter.COMPUTE_MAXS)。这些调用不改变控制流，因此保留原有 StackMapTable 帧，不重新计算 frames；这也减少对混淆类和 Mixin 类的改动范围。

BytecodePatcher.isPatched(byte[] bytes) 扫描 dev/aac/agent/Hooks owner 字符串。GameTransformer.transform 看到该标记就跳过改写，避免重复 patch。没有匹配方法时 patch 返回 null。

冷启动路径是 AacAgent.premain(String args, Instrumentation inst)：注册 transformer，目标类加载时进入 transform。热注入路径是 AacAgent.agentmain(String args, Instrumentation inst)：安装 transformer 后由 GameTransformer.retransformLoaded(Instrumentation inst) 对已经加载且可修改的计划类调用 retransformClasses，尚未加载的类等待正常加载。

-Daac.extendClassPath=false 可以关闭 premain 中的 java.class.path 扩展。默认情况下，JAR 运行时 extendClassPathProperty() 会把 agent JAR 加入 java.class.path，以适配启动后由宿主重新构造 classpath 的情况。

## 3. 类加载器隔离与运行时共享

AacAgent.install 通过 appendToBootstrapClassLoaderSearch 追加 agent JAR。热注入还会执行 exposeToGameLoaders：检查已加载的 URLClassLoader，并针对 Lunar Genesis/Ichor、LaunchClassLoader 及游戏类加载器候选反射调用 addURL(URL)。源码判断包含 com.moonsworth.lunar.、net.minecraft.launchwrapper.、net.minecraft. 和 com.cheatbreaker. 前缀，最终是否能注册取决于目标加载器实现。

Hooks.RUNTIME_KEY 和 GameRuntime.RUNTIME_KEY 都是 "aac.runtime"，对象放在 JVM 全局的 System.getProperties() 中。Hooks.attach(Object runtimeObject) 写入该键并更新 cachedRuntime；detach() 删除它。GameRuntime.get() 读取该键，在没有合适对象时把进程级 FALLBACK 单例放入其中。

Hooks.dispatch(String name, Object arg) 使用 cachedRuntime，并将反射得到的 onHook(String, Object) 保存到 cachedOnHook；只有缓存为空或声明类变化时才重新查找。该机制共享运行时对象，但不意味着所有游戏类由同一个加载器定义。

## 4. 性能设计

VanillaBridge 在绑定阶段解析 Minecraft 和玩家的 Field/Method，并把句柄保存在字段中；CoreBridge 缓存 installMethod、tickMethod、overlayMethod；Hooks 缓存 cachedRuntime 和 cachedOnHook。因此已完成绑定的主路径调用的是已缓存句柄，不会每 tick 重新查找这些主句柄。

范围需要说清：源码仍会在目标实体角度计算中按实体类查找位置字段，在部分延迟绑定或 HUD 初始化路径中执行查找，反射调用本身也仍存在。因此不能把当前实现描述为整个 tick 完全没有反射开销。

OverlayRenderer.render(Object receiver) 每次 overlay hook 会轮询输入，但只有 gui.isOpen()，或玩家在世界中且 currentScreen() == null 时才调用 drawFrame()；drawHud 只在游戏内场景绘制，drawClickGui 只在 GUI 打开时绘制。绘制和 LWJGL 句柄在 bind 阶段保存。

分配控制包括 AutoClickerModule 的 fixed recentClicks[64]、按需生成并复用的 ClickTiming.burst long[]，以及单例和缓存字段。源码也明确存在 API 需要的分配：RotationPath.sample、RotationPath.target、AimAssistModule.currentError 返回新数组；ClickGUI 每次绘制重建 hits，ClickGuiState.visibleModules 和 visibleSettings 创建结果列表。

## 5. 检测面与已知风险

行为拟真和最小字节码改写不能消除可观察行为：

- OverlayRenderer 直接轮询 LWJGL 的 Keyboard.isKeyDown、Mouse.isButtonDown、Mouse.getX、Mouse.getY 和 Mouse.setGrabbed；客户端侧监控、完整性检查或输入分析都可能观察到这些路径。
- VanillaBridge.setYaw(float) 与 setPitch(float) 直接改写玩家 yaw/pitch。Aim Assist 的连续旋转可能成为客户端或服务端统计信号。
- VanillaBridge.leftClick() 在调用 clickMouse() 前把 leftClickCounter 置为 0，再反射调用 clickMouse()；调用链、间隔、攻击结果和冷却字段变化都可能被客户端或服务端反作弊观察。
- CheatBreaker 的类名和目标方法依赖运行时解析，构建版本变化会改变混淆类名或可解析目标，CB 类名不能视为稳定接口。
- 当前仓库没有混淆层，也没有加密通信机制；Hooks owner、agent 行为、反射调用和 aac.runtime 系统属性仍可能留下可检查的运行时特征。

未来方向可以包括更克制的输入注入边界，以及对反应延迟和事件延迟分布的校准，并继续验证不同客户端构建中的映射和类加载器路径。这些方向只能改善工程行为，不能形成规避检测的保证。
