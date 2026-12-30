# AAC 反检测与性能说明

本文按 2026-12-29 的本地源码核对 Minecraft 1.8.9 相关功能。**已实现**表示能找到对应代码，**部分实现**会注明调用链停在哪里。客户端运行结果以[验证记录](VERIFICATION_LOG.md)为准。行为采样、加载器兼容和日志控制都不能证明能规避检测。请遵守所在服务器的规则。

## 当前实现一览

| 项目 | 已接入的行为 | 限制与待验证项 |
| --- | --- | --- |
| 文件日志 | `-Daac.nolog=true` 关闭 `agent.log` 和 `aac.log` 的写入。 | `AAC-Stats` 仍写标准输出，已有文件和配置保存不受影响。 |
| Panic | 按键处理已调用 `RootState.disableAllModules()`，保留绑定和设置，尝试保存当前配置。 | `TOGGLE` 首次按下可能不触发。关闭模块后，agent、聊天回调和统计线程仍在。 |
| 视角平滑与点击抖动 | [AimAssistModule][aim] 的两种模式都做输出平滑。[AutoClickerModule][click] 的两种模式都应用所选抖动。 | 每个模块单独读取设置。预设表不能代表运行时实际输出。 |
| CB 聊天 | CheatBreaker（CB）2026.11.0 已注册 `chatSend`，已有目标类插桩记录。 | 尚未在游戏聊天栏验证完整的命令处理和反馈。 |
| 方块渲染 | `renderBlockCancel` 已接到非 CB 的 Xray 判定，取消时原方法返回 `false`。 | 设置变化后主动重建区块仍待实现，地形恢复待实测。 |
| 实体渲染 | Vanilla 已接入 Chams 单次着色，正常返回时恢复颜色、纹理开关和多边形模式。 | 异常退出依赖同线程后续清理，真实 GL 上下文中的恢复效果待验证。 |
| 网络 | 非 CB 的 `CoreBridge` 注册两个可选监听器，Vanilla 统计入口次数和出站时间。 | 通知不能取消、替换或延迟发送。入口次数也不等于唯一包数。 |

五个参考仓库的实现对照、风险等级、扫描前后对比和验收优先级见[反检测审计](ANTI_DETECTION_AUDIT.md)。[参考仓库审计](refs/ANTI_DETECTION_TECHNIQUES.md)记录了第三方源码依据，AAC 的分发键以下文第 3 节为准；公开配置键见[运行协议](PROTOCOL.md)。

规模口径沿用[运行协议](PROTOCOL.md)：[`Modules.ids()`](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java)列出 **99** 个唯一模块 ID；[`en_us.json`](../modules/aac-core/src/main/resources/assets/aac/lang/en_us.json) 和 [`zh_cn.json`](../modules/aac-core/src/main/resources/assets/aac/lang/zh_cn.json)各有 **740** 个顶层翻译键。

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

每到一次预定时间，模块就调用 `game.leftClick()`，按刚用完的间隔推进 `lastClickNanos`，再由 `drawInterval()` 取下一个间隔。每个 tick 最多调用 3 次，若仍有积压，就把计时起点重置为当前时间。`HUMAN` 模式开启 `burst` 时按批取用 3 到 6 个间隔，关闭时每次新建 `CpsDistribution`。`LINEAR` 模式从基础间隔开始。两种模式最后都调用 `applyJitter`，按 `jitter` 的百分比计算偏移。`jitter_mode=UNIFORM` 使用均匀偏移，`GAUSSIAN` 使用截断高斯偏移，结果始终不低于 1 毫秒。

`clickCount()` 从本次启用开始累计点击调用次数。`lastCps()` 统计 64 个槽位的环形缓冲区中最近一秒的记录。两者都只统计模块发起的调用。

### 1.3 视角轨迹与反应延迟

`AimNoise.fractal1D` 用种子生成 `[-1, 1]` 范围的一维噪声，最多叠加 16 层，每层频率翻倍、振幅减半。`smoothStep`、`smootherStep` 和 `easeOutExpo` 分别提供三次、五次和指数缓动。`pitchWeightedError` 在水平误差绝对值不超过 0.5° 时返回 1，其余情况下按俯仰误差返回 0.6 到 1 之间的系数。它和 `fractal1D` 都不消耗传入的 `Rng`。

`RotationPath` 用最短水平转角和俯仰角差计算角距离，再除以角速度得到持续时间，最短为 0.03 秒。角速度非正时取 180°/秒。`sample` 按限制在 `[0, 1]` 内的 `smoothness` 混合线性进度与三次缓动进度，到达持续时间后返回终点。

平滑度不超过 0.8 且角距离至少为 `1e-9` 度时，每条轨迹有 20% 的概率在最后 20% 的时间内给主轴叠加一次先增后减的偏移。随机幅度参数取自 `[1°, 4°)`，实际偏移还取决于采样时刻。次轴的噪声幅度上限从 0.25° 逐渐减到 0。`isFinished`、`durationSeconds` 和 `target` 分别用于判断是否结束、读取持续时间和获取目标角度。

`AimAssistModule` 按 `game.tickCount()` 计时，每 tick 折算为 0.05 秒。开始跟踪、切换候选目标或目标任一轴的角度变化超过 3° 时，模块用 `reaction` 乘以 `1 + [-0.3, 0.3)` 内的均匀随机数。模块已接入 [AimSmoothingModel][smooth]，`smooth_speed` 和 `max_step` 会用于 `stepTowards`，水平角和开启 `vertical` 时的俯仰角都经过平滑更新。`HUMAN` 与 `NONE` 两种模式都走这层输出平滑。

等待结束后，`HUMAN` 模式按轨迹已用时间采样，`NONE` 模式按角速度线性步进。两种模式都更新水平角，仅在开启 `vertical` 时更新俯仰角。误差超过 `range` 时停止跟踪，小于 0.05° 时直接对齐并结束轨迹。目标无效或离开世界时清除跟踪状态。

### 1.4 HumanProfile 预设

[HumanProfile][profile] 定义了三套预设。上述两个模块直接读取各自的设置，未见它们自动套用该枚举。六个参数依次为 `aimSpeedDegPerSec`、`aimSmoothness`、`clickJitterPercent`、`clickMinDelayMs`、`responseSeconds` 和 `responseSpreadSeconds`，各有同名访问器。

| 预设 | 角速度（°/秒） | 平滑度 | 点击抖动比例 | 最短点击间隔（毫秒） | 反应时间（秒） | 反应时间浮动范围（秒） |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| `LEGIT` | 110 | 0.80 | 0.12 | 60 | 0.18 | 0.05 |
| `BALANCED` | 170 | 0.65 | 0.18 | 45 | 0.14 | 0.06 |
| `AGGRESSIVE` | 260 | 0.45 | 0.25 | 35 | 0.10 | 0.07 |

### 1.5 Panic 紧急关闭

[PanicModule][panic] 定义 `TOGGLE` 和 `HOLD`。[OverlayRenderer.pollModuleBinds][overlay] 在 ClickGUI 打开时跳过模块按键。它只对已启用且绑定匹配的 Panic 做判断，先计算触发结果，再让 [BindManager][bind] 处理按键，最后按结果调用 [RootState.disableAllModules][root]。

**全关动作与按键触发要分开验证。** 全关动作逐个停用已启用模块，返回停用数量，并调用 `saveActiveProfile()`。配置存储尚未初始化时跳过保存，写入失败时记录错误。它没有撤销字节码改写、移除属性或停止统计线程。

按键路径把 `!wasDown` 传给 `shouldDisableAll` 的 `keyWasPressed` 参数，并把 `panicActive` 固定为 `false`。因此首次按下时，`TOGGLE` 的判断为假，随后普通绑定还会切换模块状态。仅凭模式名不能承诺按一次必定全关。审计中的按键测试需覆盖首次按下、持续按住和释放。

## 2. Minecraft 1.8.9 的 hook 列表

[AacAgent.buildSpecs][agent] 合并 [HookPlan][plan] 中的候选规则。下表按回调名列出 8 个普通通知、2 个可选网络通知和 2 个取消决策。实例方法的槽 0 是 `this`。除 `renderEntityReturn` 外均在入口执行。实际命中取决于加载的类、方法名和描述符，详见[运行协议](PROTOCOL.md)。

| 回调 | 目标与参数 | 实际消费方式 |
| --- | --- | --- |
| `clientTick` | `Minecraft.runTick`，OBF、SRG、Lunar、CB，槽 0 | 首次进入时安装桥接层，每次调用 `CoreBridge.tick`。 |
| `clientRender` | CB `Minecraft.runGameLoop`，槽 0 | 计入 `renders` 并调用 `CoreBridge.overlay`。 |
| `guiInput` | Lunar 计划中的 `GuiScreen.handleInput`，槽 0 | 只累计 `guiInputs`。 |
| `guiRender` | `GuiIngame.renderGameOverlay` 或 `GuiScreen.drawScreen`，槽 0 | 计入 `overlays` 并调用 `CoreBridge.overlay`。 |
| `chatSend` | OBF、SRG 的 `sendChatMessage(String)` 和 [CB 对应入口](CB_CHAT_HOOK.md)，槽 1 | 仅当决策返回 `Boolean.TRUE` 时提前结束发送方法。 |
| `renderBlock` | `BlockRendererDispatcher.renderBlock`，槽 1 的 `IBlockState` | Vanilla 计数并暂存状态。 |
| `renderBlockPos` | 同一次 `renderBlock`，槽 **2** 的 `BlockPos` | Vanilla 将位置与本线程暂存的状态配对。 |
| `renderBlockCancel` | 同一次 `renderBlock`，槽 1 的 `IBlockState` | 两条通知之后才做决策。取消时跳过原方法体并返回 `false`。 |
| `renderEntity` | `RenderManager.doRenderEntity`，槽 1 的实体 | Vanilla 按对象身份去重收集，另按 Chams 的筛选结果决定是否着色。 |
| `renderEntityReturn` | 同一方法各正常返回指令前，槽 1 的实体 | 保留原布尔结果。`GameRuntime` 转交 `CoreBridge`，Vanilla 尝试恢复本次绘制状态。 |
| `packetSend` | 单参数 `NetworkManager.sendPacket(Packet)`，槽 1 | 通知一次发送请求，无法确认包已写出。 |
| `packetReceive` | `NetHandlerPlayClient.handleChat(S02PacketChat)`，槽 1 | 只通知入站聊天处理。跨线程重新进入时，同一包可能被通知多次。 |

GUI 绘制、世界渲染和网络入口均有 OBF、SRG、NAMED 三套候选。CB 专用计划只列 tick、主循环和聊天字符串入口。`buildSpecs` 未为 NAMED 单独添加 `chatSend`。详见[网络入口](NETWORK_HOOKS.md)与[渲染入口](RENDER_HOOKS.md)。

## 3. 分发属性与字节码改写

[Hooks][hooks]、[GameRuntime][runtime] 和 [CoreBridge][bridge] 按字符码数组恢复六个内部属性键；[HookSpec][spec] 选择分发方式，[BytecodePatcher][patcher] 把属性读取和 JDK 接口调用写入宿主方法。属性值必须是回调对象，`-D` 传入的字符串无法代替它们。`aac.extendClassPath`、`aac.home`、`aac.nolog`、`aac.cbprobe` 和 `aac.debug` 是公开配置键，是否进入扫描器的“需处理”类别与它们的协议用途无关。

### 3.1 分发键的去明文实现

`BytecodePatcher.emitKeyString` 不向目标类写入属性键的明文字符串。它为键的每个字符发出 `BIPUSH` 或 `SIPUSH`，调用 `StringBuilder.append(char)`，最后调用 `toString()`；因此注入点在运行时生成键。`isPatched` 仍使用同一键值检查已经注入的类，以及检查内部构造器签名标记。

`Hooks.reconstruct` 从字符码数组恢复六个键。`GameRuntime.keyFromCodes` 恢复运行时共享键；`CoreBridge.keyFromCodes` 恢复取消键、聊天键和 `aac.` 前缀，并用前缀拼接网络监听键。2026-12-29 重建后的 JAR 扫描命中 7 条 `property keys`，均为公开配置或诊断键；另有 3,449 条 `class paths`、1 条 `log strings` 和 4 条 `manifest attrs`。普通扫描退出码为 0；`--strict` 因这 7 条属性键命中返回 1。分类口径、完整逐项结果与已接受项见[反检测审计](ANTI_DETECTION_AUDIT.md)。

| 共享键 | 值与发布方 | 属性缺失、类型错误或回调抛错时 |
| --- | --- | --- |
| `aac.runtime` | [GameBootstrap][bootstrap] 发布实现 `BiConsumer<String, Object>` 的 [GameRuntime][runtime]。键由字符码恢复。 | 普通内联通知直接强转并调用，异常可能中断宿主方法。 |
| `aac.chat` | [CoreBridge.install][bridge] 在键为空时发布 `Function<String, Boolean>`。键由 `keyFromCodes` 恢复。 | 继续原发送方法，原文可能发出。 |
| `aac.blockCancel` | 非 CB 且键为空时，`CoreBridge.install` 发布 `Function<Object, Boolean>`；键由 `keyFromCodes` 恢复。 | 若已到达决策点，继续原渲染方法并保留其结果。 |
| `aac.packetSend` | 非 CB 的 `CoreBridge` 用 `putIfAbsent` 发布出站 `BiConsumer`；键由 `aac.` 前缀和 hook 名拼接。 | 跳过本次通知，原发送方法照常执行。 |
| `aac.packetReceive` | 非 CB 的 `CoreBridge` 用 `putIfAbsent` 发布入站 `BiConsumer`；键由 `aac.` 前缀和 hook 名拼接。 | 跳过本次通知，原聊天处理方法照常执行。 |

### 3.1 普通通知与可选通知

普通通知走 `emit → emitAccept`，只读取 `objectArgs[0]` 指定的对象。直接调用 `Hooks.dispatch` 时有类型检查和异常保护，实际插桩不经过该方法。`Hooks.detach()` 仅删除 `aac.runtime`，仍在执行的普通通知可能因此失败。

网络通知走 `emitOptionalNotification`，仅保护新增的通知代码，原方法自身的异常仍会传播。两个监听器互不替代，也不回退到 `aac.runtime`。`CoreBridge.installPacketListener` 保留已有监听器。默认监听器直接转发给适配器。`GameRuntime.onHook` 也能按事件名转发，内联网络通知只走独立的属性键。

`VanillaBridge.PacketObservations` 按方向和包类型计数，每批最多保存 512 个出站时间戳，超量时累计丢弃的时间戳数。`updatePacketDecisions` 在 tick 中取走时间戳，供 Blink 和 FakeLag 更新诊断值。切换世界会舍弃本批时间戳。这里没有保存、重发或延迟写出包对象。

### 3.3 聊天与命令反馈

`cheatbreakerChat1889()` 的目标是 `IlllIIIIlllIIIllllIIlIllI.IllIIIIllIIlIIIllIIllIlll(Ljava/lang/String;)V`。与 OBF、SRG 一样，`emitDecision` 把原始字符串传给回调。默认处理器在首个 tick 安装，调用 `RootState.handleChatMessage`。

普通消息、单独的 `.` 和重入调用放行。去除首尾空白后，以半角句点开头且长度至少为 2 的文本才交给命令表。处理正常结束时，即使命令未知也会取消原文。处理抛错时则放行。

**原文和反馈分别判断。** 有非空反馈时，`RootState` 尝试通过 `GameApi.sendChat` 发送，并记录命令和反馈。[VanillaBridge][vanilla] 会尝试调用玩家发送方法，重入保护会放行反馈。[CbBridge][cb] 沿用 [GameApi][api] 的默认实现，所调用的 `chat` 为空方法。不能据此推断 CB 已显示反馈。另见[聊天命令说明](COMMAND_HOOKS.md)。

### 3.4 方块取消与实体返回

`renderBlock → renderBlockPos → renderBlockCancel` 在同一次方法调用中依次执行。取消不会撤回已发出的通知。前两次普通通知如果失败，可能根本到不了受保护的决策点。

`CoreBridge.shouldCancelBlockRender` 要求 Xray 已启用且玩家在世界中。它先读取注册名，必要时回退到旧版名称，再取 [XrayModule.shouldShow][xray] 的反值。传给 `shouldShow(id, true)` 的不透明参数固定为真。缺少状态、模块、世界或可用名称时保留原方法。以这里的桥接实现为准，[渲染文档](RENDER_HOOKS.md)中“仅完成 agent 侧”描述的是早期阶段。

实体的 `BEFORE_RETURN` 只覆盖正常返回，包括提前返回 `false`。`GameRuntime.onHook` 将入口与返回分别转交 `CoreBridge`。Vanilla 的 `ChamsPass` 按线程保存嵌套绘制状态。对符合条件的实体，它在单次绘制中使用可见色，返回时恢复颜色、纹理开关及正反面的多边形模式。深度测试、深度写入和混合仍由游戏控制。

异常退出不触发返回通知。`finishChams` 在同线程后续 tick 或覆盖层回调中尝试清理遗留状态，清理前的绘制仍可能受影响。GL 调用失败时，桥接会停用本实例的 Chams。客户端上的实际恢复效果尚待验证。

### 3.5 匹配与重转换限制

[GameTransformer][transformer] 按类名取规则。`isPatched` 在整类字节中搜索上述六个键，任意一个命中就跳过整类；这些键由补丁器在检查时按字符码恢复。无关字符串也可能触发跳过，因此该检查不能证明每个目标都已改写。其余输入按方法名和描述符匹配，支持描述符 `*`。无匹配时 `patch` 返回 `null`。

补丁只改现有方法体，保留字段、方法签名和继承关系。ASM 使用 `COMPUTE_MAXS`，为可选通知和取消决策显式写入异常表及 `F_SAME1`、`F_SAME` 帧。常量池和方法指令仍有变化。

## 4. 安装顺序与类加载器

冷启动的 `premain` 和热注入的 `agentmain` 共用 `AacAgent.install`。安装方法首次执行时就设置 `installed`，后续调用会直接返回。正常安装按以下顺序执行。

1. 识别 Lunar 宿主。能定位到 agent JAR 时，尝试用 `appendToBootstrapClassLoaderSearch` 把它加入引导类加载器的搜索路径。Lunar 也执行这一步。
2. 检查已加载的类，记录环境，构建全部候选规则，通过 `addTransformer(t, true)` 注册支持重转换的 `GameTransformer`。
3. 调用 `GameBootstrap.attachToAgent()` 发布 `aac.runtime`，再调用 `retransformLoaded`。这个顺序保证主动请求重转换前已发布运行时，但注册与发布之间仍可能有其他线程加载目标类。
4. 从已加载的类中排除数组、基本类型和接口，只保留类名在计划内且通过 `isModifiableClass` 检查的类。若有目标，就一次性调用 `retransformClasses`。若没有，就等待后续类加载。

两种入口都会尝试重转换。源码只在最后记录 `isRetransformClassesSupported()` 的结果，没有事先检查。注册 transformer 失败会中断本次安装，没有降级注册或自动重试。`installed` 在注册前就已置为 `true`，失败后也没有复位。批量重转换失败时会记录错误，不会逐类重试，已注册的 transformer 仍可处理后续加载的类。由于 `retransformLoaded` 在内部捕获错误，外层仍可能记录安装完成。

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

探测会尝试记录类名、字段名、运行时类型以及部分集合和数组的大小。首次安装的 `install` 探测早于 `RootState.start()` 设置日志文件，因此不一定留下记录。关闭探测后仍有常规安装日志。

## 6. 性能与可观察行为

- **反射调用。** `CoreBridge` 缓存适配器的 `install`、`tick` 和 `renderOverlay` 方法。`VanillaBridge` 缓存部分游戏和玩家成员，但计算实体角度、读取装备和药水效果时仍会查找字段。`Hooks.wrap` 包装非 `BiConsumer` 对象时，每次调用都反射查找 `onHook`。正常的 `GameRuntime` 直接实现了 `BiConsumer`。
- **世界渲染。** 对象为空或适配器未实现 `CoreBridge.Adapter` 时跳过通知，否则直接调用接口。`VanillaBridge` 累计方块回调次数，按线程配对状态与位置，保留本 tick 和上个 tick 最多 4096 条记录。实体列表按对象身份去重，最多 128 个，每次 tick 开始时清空。ESP 和雷达可能在同一帧分别调用 `espTargets()`。详见[渲染入口](RENDER_HOOKS.md)。
- **界面绘制。** `OverlayRenderer.render` 成功绑定且未因异常停用时才轮询输入。在世界中时更新 HUD 模型。只有处于世界中且 `currentScreen() == null` 时才绘制 HUD。打开 AAC 界面也会触发绘制，此时按状态显示 HUD 编辑器或 ClickGUI。
- **对象分配。** `RotationPath.sample(secondsElapsed)`、`RotationPath.target()` 和 `AimAssistModule.currentError()` 都返回新数组。ClickGUI 复用 `hits` 列表，每次绘制会清空并重新添加命中区域。`visibleModules` 和 `visibleSettings` 会创建结果列表。
- **统计口径。** `avgTickMs` 统计相邻两次客户端 tick 入口之间的平均间隔，只计入大于 0 且小于 5 秒的样本，无法单独衡量 AAC 的耗时。`renders` 和 `overlays` 在实际绘制前计数，不能据此推算 HUD 帧数。测量方法见[性能与测量](PERFORMANCE.md)。

类加载器隔离解决的是类型解析和缓存兼容问题。已加载的 agent、改写后的字节码、共享属性和日志仍可检查，输入轮询、点击调用以及视角写入也都是可观察的客户端行为。

## 7. 文件日志、标准输出与内存记录

`-Daac.nolog=true` 只关闭下表前两行的文件写入。两个写入器都用 `"true".equalsIgnoreCase(...)` 判断，省略值的 `-Daac.nolog` 不生效。默认日志目录为 `${user.home}/.aac/logs`，设置 `aac.home` 时会先去掉首尾空白，若结果非空，日志就写入该目录的 `logs` 子目录。见 [AacPaths][paths] 和 [AgentLog][agentlog]。

| 输出 | 何时产生 | 容量与关闭边界 |
| --- | --- | --- |
| `agent.log` | `AgentLog.start` 设置路径，记录安装、转换和错误。异常最多附 5 帧。 | 写入前检查开关，未见轮转上限。 |
| `aac.log` | `RootState.start` 设置 [AacLog][corelog] 的文件。可含线程名、配置名、命令、反馈和异常，异常最多附 6 帧。 | 追加前若已有文件严格大于 1 MiB，尝试轮转为 `aac.log.1`，覆盖上一份。 |
| 标准输出 | `GameBootstrap.attachToAgent → GameRuntime.startStats` 启动 [StatsThread][stats]。守护线程 `AAC-Stats` 每次睡眠约 5 秒后输出 `[AAC]` 和运行摘要。 | 睡眠被中断时退出。未见 `aac.nolog` 检查。`AacAgent.startStatsThread` 另有文件统计代码，未找到调用点。 |
| 内存事件 | `Hooks.setLogging(true)` 开启直接调用路径的记录，内容为事件名和参数类型。 | `dispatch` 添加后若超过 4096 条就移除首条。内联通知不经过该列表。 |

关闭文件写入不会清除旧日志，`AacLog.tail` 仍可读已有文件。配置存储独立于日志，Panic 仍会尝试保存配置。

[agent]: ../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java
[plan]: ../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java
[spec]: ../modules/aac-agent/src/main/java/dev/aac/agent/HookSpec.java
[hooks]: ../modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java
[patcher]: ../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java
[transformer]: ../modules/aac-agent/src/main/java/dev/aac/agent/GameTransformer.java
[agentlog]: ../modules/aac-agent/src/main/java/dev/aac/agent/AgentLog.java
[root]: ../modules/aac-core/src/main/java/dev/aac/core/RootState.java
[corelog]: ../modules/aac-core/src/main/java/dev/aac/core/AacLog.java
[paths]: ../modules/aac-core/src/main/java/dev/aac/core/AacPaths.java
[api]: ../modules/aac-core/src/main/java/dev/aac/core/game/GameApi.java
[bind]: ../modules/aac-core/src/main/java/dev/aac/core/state/BindManager.java
[panic]: ../modules/aac-core/src/main/java/dev/aac/core/modules/PanicModule.java
[aim]: ../modules/aac-core/src/main/java/dev/aac/core/modules/AimAssistModule.java
[smooth]: ../modules/aac-core/src/main/java/dev/aac/core/modules/AimSmoothingModel.java
[click]: ../modules/aac-core/src/main/java/dev/aac/core/modules/AutoClickerModule.java
[profile]: ../modules/aac-core/src/main/java/dev/aac/core/human/HumanProfile.java
[xray]: ../modules/aac-core/src/main/java/dev/aac/core/modules/XrayModule.java
[bootstrap]: ../modules/aac-game/src/main/java/dev/aac/game/GameBootstrap.java
[runtime]: ../modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java
[stats]: ../modules/aac-game/src/main/java/dev/aac/game/StatsThread.java
[bridge]: ../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java
[vanilla]: ../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java
[cb]: ../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java
[overlay]: ../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java

## 2026-12-30 补充：统计线程名中性化与原生注入痕迹

- `StatsThread`/`AacAgent.startStatsThread` 的线程名由 `AAC-Stats` 改为 `Common-Cleaner`（JDK 常见线程名），减少线程列表指纹；控制台 `[AAC]` 周期输出仍保留（`-Daac.nolog` 只静默文件日志，见上表）。
- 原生注入（`docs/NATIVE_INJECTION.md`）会追加 bootstrap 并触发 JVM 警告 `Sharing is only supported for boot loader classes because bootstrap classpath has been appended`，目标进程内常驻 `aac_inject.dll`，构建目录保留 `aac_inject.log`/`aac_inject.cfg`；`scan_detection.py` 属性键仍为 7 条（未新增）。见 [ANTICHEAT_CHECKLIST.md](ANTICHEAT_CHECKLIST.md)。
