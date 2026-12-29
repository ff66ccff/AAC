# AAC 反检测审计

2026-12-29 按本地源码、当前 agent JAR 和仓库内的参考审计核对。**优先处理普通通知中断宿主、安装失败后仍显示已安装、命令反馈外发和日志隐私问题。** 这些问题都有明确的代码路径。GL 状态泄漏、反射耗时和客户端实际行为还需要分别验证。

本次未运行测试、未启动客户端；另已实际运行 `tools/scan_detection.py` 及其 JSON 模式。下文的“已实现”限于对应代码路径，“部分实现”注明缺失环节，“未见”限于所查材料。“计划”均为审计建议，未承诺排期。历史实测单列依据，不从源码推断反作弊、截图或录制结果。

## 1. 审计范围

| 观察位置 | 可以确认的内容 | 证据边界 |
| --- | --- | --- |
| 服务端 | 实际送达的聊天文本和游戏操作 | 本地采样参数无法证明服务器如何判定，也没有证据表明系统属性随游戏协议发送。 |
| 本地 JVM 与文件 | 共享属性、已加载类、线程、方法改写、日志和构建声明 | 要确认特定进程的实际状态、发布 JAR 的内容和签名，仍需核对对应实例或文件。 |
| 屏幕、截图与 OBS 等录制工具 | HUD、ClickGUI、编辑器、标记和聊天等可见内容 | 未见通用录制检测或自动隐藏的实现。Panic 的关闭范围限于模块。 |

## 2. 参考仓库技术与 AAC 落地对照

参考侧依据[反检测技术审计](refs/ANTI_DETECTION_TECHNIQUES.md)、[Ripterms 与 Mujina 源码对照][rm]、[DarkClient 与 OpenCommunity 源码对照][do]。下表按可核对的动作比较。功能相似不能证明移植关系，源码注释也不能证明检测效果。参考审计和部分协议文档记录的是较早的接线状态。网络监听器和实体返回通知已按当前游戏侧源码重新核对。

| 参考仓库与证据 | 参考实现 | AAC 已实现 | AAC 未落地或证据不足 |
| --- | --- | --- | --- |
| [RiptermsGhost][rm] · `Patcher.cpp`、`Event.cpp` | 初始化和清理会替换、恢复第三方日志库的共享对象，事件取消依赖同一状态。 | [Hooks][hooks] 定义六个独立的 JVM 属性键，通知与取消分开。[CoreBridge][bridge] 仅在相应决策键为空时设置默认值。 | 未见沿用第三方日志对象的做法。共享属性发生冲突时的归属与恢复仍未解决。 |
| [RiptermsGhost][rm] · `ClassPatcher.java`、`String.cpp` | ASM 改写选定方法中的常量加载指令。另有 JNI 字符串转换。 | [BytecodePatcher][patcher] 用 ASM 修改匹配方法体，并通过 `emitKeyString` 逐字符生成属性键；[Hooks][hooks]、[GameRuntime][runtime] 和 [CoreBridge][bridge] 也不把分发键作为明文字符串常量保存。 | 该实现降低了类文件中的键名暴露，不能证明不存在其他可观察面，也没有独立的常量池清理流程。 |
| [Mujina-Public][rm] · `Transformer.cpp`、`Patcher.java` | 原生转换器分开报告能力和回调错误，析构时停用回调并请求重转换。Java 侧计算栈帧并发出前后事件。 | [AacAgent][agent] 注册 Java transformer。[GameTransformer][transformer] 批量重转换，补丁器用 `COMPUTE_MAXS` 和显式帧。 | 未见 AAC 自行管理原生 JVMTI 环境或实现完整卸载。Panic 只负责关闭模块。 |
| [Mujina-Public][rm] · `libMujina.cpp`、`StringCleaner.cpp` | `clean_classfiles` 调用已注释，函数构造列表后直接返回。 | AAC 文件日志开关只影响后续写入。 | 参考侧不能计为已运行的类文件清理。AAC 未见相应实现，也未把它列为计划。 |
| [MujinaBaseV2][rm] · `EventHandlerProcessor`、`PatcherHelper` | 构建期校验签名并生成清单，运行时缺类可返回失败。 | [HookPlan][plan] 与 [HookSpec][spec] 描述目标、插入点和参数，`buildSpecs` 按类组织规则。 | 未见同等的构建期签名与参数槽校验。方法匹配不等于所有目标都已就绪。 |
| [MujinaBaseV2][rm] · `ReturnThrowMethodModifier` | 区分正常返回和显式 `ATHROW`。方法内的抛出指令不涵盖所有异常退出。 | [GameRuntime.onHook][runtime] 转发实体入口与正常返回，Vanilla 已接入 Chams 的状态保存与恢复。 | 异常退出不触发返回通知。同线程后续清理无法保证异常发生后立即恢复。 |
| [DarkClient][do] · `agent-loader`、`logging.rs` | 区分启动结果，关闭有重复调用保护，文件日志只初始化一次。 | AAC 有重复安装保护、文件日志开关和统计线程启动保护。 | `installed` 置位过早，尚无可靠的失败恢复。文件开关不控制标准输出。 |
| [DarkClient][do] · `DarkChannelHandler.java`、`net/mod.rs` | 双向处理可转发、替换或丢弃，异常时沿用原对象。 | [网络入口](NETWORK_HOOKS.md)对单参数发包和入站聊天发出可选通知。非 CB 的 `CoreBridge` 已用 `putIfAbsent` 注册两个监听器。 | 没有通用包取消、替换或重放。`chatSend` 是单独的字符串决策。 |
| [OpenCommunity][do] · `ModuleConfig.h`、`Bridge.cpp`、`Mapper.cpp` | 校验共享配置版本和大小，不兼容时运行层关闭映射。按环境应用名称映射。 | AAC 区分 Lunar 宿主和 CB 构建，内联分发只依赖 JDK 类型。 | 未见相同的跨进程配置协议。AAC 的共享对象仍需验证类型、定义加载器和所有者。 |
| [OpenCommunity][do] · `XorString.h`、`MemoryScrub.h` | 参考审计确认文件存在，未据此认定具体调用路径或有效性。 | AAC 的分发键由字符码数组和 `BytecodePatcher.emitKeyString` 生成，构建脚本明确声明 agent 入口。 | 未见内存清理接入。属性协议仍可从运行时属性、注入指令和公开配置推断，不能把去明文实现等同于不可检测。 |
| [OpenCommunity 与 DarkClient](RENDER_HOOKS.md) · `ItemChams.cpp`、`gl_state.rs` | 前者成对保存与恢复 GL 属性和矩阵，后者在同一线程和上下文中恢复捕获值。 | Vanilla 的 `ChamsPass` 按线程保存颜色、纹理开关及多边形模式。[OverlayRenderer.drawFrame][overlay] 在 `finally` 中执行矩阵等清理。 | **部分实现**。覆盖层未按入口值恢复混合状态。两条绘制路径都还需在真实 GL 上下文验证。 |

### AAC 当前调用链的核对结果

- **配置与关闭。** `-Daac.nolog=true` 对 [AgentLog][agentlog] 和 [AacLog][corelog] 生效，值忽略大小写。仅写 `-Daac.nolog` 不会启用该开关。[RootState.disableAllModules][root] 保留设置和绑定，尝试保存当前配置。关闭文件日志不阻止保存配置。
- **平滑与抖动。** [AimAssistModule][aim] 的 `HUMAN` 和 `NONE` 常规步进都使用 `smooth_speed` 与 `max_step`，小误差直接对齐另走 `snap`。[AutoClickerModule][click] 的 `HUMAN` 和 `LINEAR` 都经过 `applyJitter`，支持均匀和截断高斯两种模式。未见通用的全模块随机化开关。
- **CB 聊天。** `cheatbreakerChat1889` 已加入计划。[验证记录](VERIFICATION_LOG.md)确认 CB 2026.11.0 对应聊天类有插桩记录，游戏内输入、命令处理和反馈仍待端到端验证。CB 的通用网络计划为空。
- **方块渲染。** `renderBlock`（槽 1）和 `renderBlockPos`（槽 2）先通知，`renderBlockCancel` 再读取槽 1。非 CB 桥接已发布默认判定函数，只有 `Boolean.TRUE` 才跳过方法体并返回 `false`。[渲染文档](RENDER_HOOKS.md)后段的 Xray 接线与当前源码一致，设置变更后的区块重建仍待实现。
- **网络通知。** `CoreBridge.installPacketListener` 保留已有监听器。Vanilla 按方向和类型统计入口次数，最多暂存一批 512 个出站时间戳，供 tick 计算 Blink 和 FakeLag 的诊断值。没有保存包对象，也没有连接标识。入站聊天可能因跨线程调度重复计数。
- **实体渲染。** `onRenderEntity` 在收集实体后按模块条件应用可见色，`onRenderEntityReturn` 恢复状态。当前是单次绘制，未见第二次遮挡色绘制。`finishChams` 在后续 tick 或覆盖层回调中尝试清理当前线程未配对的记录。

## 3. 风险清单

风险按可能造成的宿主中断、信息误发、数据暴露或显示异常评估。高风险项有直接影响路径，中风险项还取决于运行环境、负载或特定构建。等级不代表被检测的概率。

| 风险 | 等级 | 当前证据与可能影响 |
| --- | --- | --- |
| 安装与就绪状态不一致 | 高 | `install` 在注册前设 `installed = true`，失败未复位。注册 transformer 后才经 [GameBootstrap][bootstrap] 发布运行时，并发类加载可能提前触发普通通知。批量重转换失败后外层仍可能记录安装完成。 |
| 属性键与共享对象归属 | 中 | 六个分发键在源码和注入字节码中已改为字符码重建：`BytecodePatcher.emitKeyString` 逐字符发出 `StringBuilder.append(char)`，`Hooks.reconstruct`、`GameRuntime.keyFromCodes`、`CoreBridge.keyFromCodes` 按实际源码恢复键。当前 JAR 扫描不再命中这些分发键；运行时属性仍可读，`GameRuntime.get` 可覆盖其他类型的现有值，`Hooks.detach` 只删除运行时键，未核对当前对象归属。 |
| 普通通知中断原方法 | 高 | 内联 `emitAccept` 直接强转并调用。属性为空、类型错误或回调抛错时，普通通知可能中断 tick 或绘制。网络和决策分支的异常保护不覆盖前置普通通知。 |
| 命令原文、反馈与文件日志 | 高 | `handleChatMessage` 异常时放行原文。反馈重入可经 [VanillaBridge.sendChat][vanilla] 发出，而 [CbBridge][cb] 的 `chat` 为空实现。有非空反馈时命令和反馈可能写入 `aac.log`。两个日志类还会记录异常信息和部分栈帧。 |
| Panic 按键语义 | 高 | `pollModuleBinds` 向 [PanicModule][panic] 传入 `!wasDown` 和固定的 `false`。首次按下时 `TOGGLE` 判断为假，[BindManager][bind] 随后还会切换绑定模块。全关方法的单测不能覆盖这个顺序。 |
| 日志文件、内存与统计线程 | 中 | 默认 `~/.aac/logs`，可由 `aac.home` 改根目录。`aac.log` 写入前超过 1 MiB 才尝试轮转，`agent.log` 未见上限。[AAC-Stats][stats] 约每 5 秒写标准输出。`Hooks.setLogging` 单独控制直接调用的内存记录。 |
| 常量池与整类跳过 | 中 | `isPatched` 匹配五个键中的任意字节串就跳过整类。普通文本碰撞或只有部分方法改写时，其他目标可能漏掉。无新增字段或方法仍会改变方法体和常量池。 |
| JAR 元数据与类型身份 | 中 | [构建脚本](../modules/aac-agent/build.gradle.kts)声明两个入口均为 `dev.aac.agent.AacAgent`，允许重转换，禁用重定义，Shadow 任务继承清单并重定位 ASM。实际文件名、清单、资源、签名和加载器身份仍待核对。 |
| 反射热点与重复采集 | 中 | 正常运行时直接实现 `BiConsumer`。只有 `Hooks.wrap` 的兼容分支每次查找 `onHook`。桥接已缓存部分方法，`VanillaBridge.espTargets` 仍逐实体查字段，ESP 与雷达可能在同帧重复采集。耗时尚未测量。 |
| GL 状态泄漏 | 中 | `drawFrame` 在进入 `try` 前已压栈并修改混合状态，退出时固定关闭混合，未读回进入时的混合开关和因子。初始化或清理中途抛错可能留下矩阵或纹理状态。Chams 的异常退出到同线程清理之间也可能影响后续绘制。尚无实测泄漏结论。 |
| HUD 与录制画面 | 中 | 界面和标记可出现在截图或录制画面中。模块关闭、覆盖层停止绘制和界面关闭需分别核验。 |

## 4. 下一步优先级

以下均为计划。P0 先保障宿主正常运行、用户能停用模块以及消息不会意外外发。P1 处理状态恢复和诊断边界。P2 侧重性能测量和发布复核。排序综合了[参考审计](refs/ANTI_DETECTION_TECHNIQUES.md)与当前调用链。

| 优先级 | 工作 | 验收条件 |
| --- | --- | --- |
| P0 | 区分安装中、等待加载、就绪与失败，明确六个共享键的写入和释放责任。 | 模拟注册失败、重转换失败、同名异类和重复安装。失败不得报就绪，不重复注册，也不覆盖或删除外部对象。 |
| P0 | 隔离普通通知的异常，单独验证入口和返回点。 | 缺值、错类型、回调抛错时，原方法仍执行一次。原返回值及原方法自身抛出的异常保持不变。 |
| P0 | 将本地反馈与对外发送分开，限制命令、个人路径和异常文本写入日志。 | 用模拟游戏接口分别统计原文和反馈。普通消息只发一次，本地命令无额外出站反馈。日志保留错误类别和阶段，虚构敏感文本与换行不会进入记录。 |
| P0 | 核实 Panic 两种模式的输入顺序和保存结果。 | 覆盖初始启用与停用、首次按下、长按、释放、同键冲突和 ClickGUI。触发后核对启用数、绑定、设置与重新载入的配置，单独报告保存失败。 |
| P1 | 核对 GL 状态恢复、方块缓存和区块刷新。 | 对比绘制前后矩阵栈深度、矩阵模式、混合因子、纹理、颜色和深度状态。覆盖嵌套、早退和异常，检查下一实体与 HUD。切换设置后核对地形恢复。 |
| P1 | 明确文件保留上限、统计线程的停止条件和内存记录边界。 | 分别断言文件、标准输出和内存行为。覆盖空白根目录、不可写目录、轮转阈值与重复启动。线程停止后不再输出。 |
| P1 | 校验目标签名、插入点、槽位与方法匹配结果。 | 测试同类多目标、无关字符串碰撞、重复转换和不同加载器下的同名类。未匹配输入保持原状，确认方法与字段签名不变。 |
| P2 | 测量反射和每帧重复采集，验证平滑与抖动的数值边界。 | 分开记录直接接口、兼容反射和实体字段查询的次数及耗时。用固定种子和可控时钟复核两种模式、零抖动、角度跨界与离开世界后的状态。 |
| P2 | 核对最终 JAR 和界面可见范围。 | 将发布文件、版本、清单、资源和签名检查结果与构建声明逐项比对。分别记录 HUD、编辑器和 ClickGUI 的可见条件。 |

## 5. 复核方法与已有测试

下表列出可以复用的测试源码和需要补查的边界。测试文件存在不代表已在本次审计中通过。

| 现有测试 | 复核重点 |
| --- | --- |
| [AgentCoreTest][agenttest]、[InlineDispatchIsolationTest][isolation] | 区分 CB 规则生成、样例类改写和客户端实测。复核网络可选回调、方块通知顺序、取消条件与实体多出口，补测普通通知故障。 |
| [HookPipelineTest][pipeline]、[ChatCommandHookTest][chattest] | 从运行时到适配器逐层统计调用次数，分别检查点命令、未知命令、异常和反馈重入。 |
| [PanicModuleTest][panictest]、[RootStateTest][roottest] | 前者验证按键判断，后者验证关闭模块与保留配置。还需把实际轮询与普通绑定切换放入同一次测试。 |
| [AgentLogTest][agentlogtest]、[AacLogTest][corelogtest] | 用临时目录检查文件开关，再分别捕获标准输出和内存事件，避免只凭目录为空判定所有输出都已关闭。 |
| [PacketRenderHookWiringTest][wiring] | 检查监听器保留、并发计数、时间戳容量、嵌套绘制、漏掉返回通知以及部分 GL 调用失败后的清理。这里使用模拟 GL。 |
| [XrayBlockCancelTest][xraytest]、[OverlayRendererTest][overlaytest] | 分开检查桥接决策、方块投影和真实 GL 上下文。模拟对象无法证明客户端的矩阵栈已经恢复。 |
| [AimSmoothingModelTest][smoothtest]、[AutoClickerModuleTest][clicktest] | 核对模型参数与模块实际调用，记录角度和时间边界。不要把模块调用次数当成服务端收到的操作次数。 |

### 只读核对发布 JAR

在 PowerShell 中将 `$jar` 指向要核对的实际产物。下面的命令只读取条目和清单，不向工作目录解包。签名状态需要单独核验，不能从清单字段推断。

```powershell
$jar = Read-Host '输入待核对的 JAR 路径'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [System.IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $jar).Path)
try {
    $archive.Entries.FullName
    $manifest = $archive.GetEntry('META-INF/MANIFEST.MF')
    if ($null -eq $manifest) { throw '缺少 MANIFEST.MF' }
    $reader = [System.IO.StreamReader]::new($manifest.Open())
    try { $reader.ReadToEnd() } finally { $reader.Dispose() }
} finally {
    $archive.Dispose()
}
```

## 6. 交叉核对

- [AAC 反检测与性能说明](ANTI_DETECTION.md)汇总了模块行为、六个共享键和各类日志输出。[运行协议](PROTOCOL.md)补充加载器和桥接流程。
- [CB 聊天入口](CB_CHAT_HOOK.md)、[命令处理](COMMAND_HOOKS.md)与[网络入口](NETWORK_HOOKS.md)分别说明字符串发送、命令解析与包通知。
- [渲染入口](RENDER_HOOKS.md)记录了不同阶段的方案和接线状态。[性能测量](PERFORMANCE.md)和[验证记录](VERIFICATION_LOG.md)可用于区分计数、耗时和历史客户端观察。

[rm]: refs/RIPTERMS_MUJINA.md
[do]: refs/DARK_OPENCOMMUNITY.md
[agent]: ../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java
[plan]: ../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java
[spec]: ../modules/aac-agent/src/main/java/dev/aac/agent/HookSpec.java
[hooks]: ../modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java
[patcher]: ../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java
[transformer]: ../modules/aac-agent/src/main/java/dev/aac/agent/GameTransformer.java
[agentlog]: ../modules/aac-agent/src/main/java/dev/aac/agent/AgentLog.java
[root]: ../modules/aac-core/src/main/java/dev/aac/core/RootState.java
[corelog]: ../modules/aac-core/src/main/java/dev/aac/core/AacLog.java
[bind]: ../modules/aac-core/src/main/java/dev/aac/core/state/BindManager.java
[panic]: ../modules/aac-core/src/main/java/dev/aac/core/modules/PanicModule.java
[aim]: ../modules/aac-core/src/main/java/dev/aac/core/modules/AimAssistModule.java
[click]: ../modules/aac-core/src/main/java/dev/aac/core/modules/AutoClickerModule.java
[bootstrap]: ../modules/aac-game/src/main/java/dev/aac/game/GameBootstrap.java
[runtime]: ../modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java
[stats]: ../modules/aac-game/src/main/java/dev/aac/game/StatsThread.java
[bridge]: ../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java
[vanilla]: ../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java
[cb]: ../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java
[overlay]: ../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java
[agenttest]: ../modules/aac-agent/src/test/java/dev/aac/agent/AgentCoreTest.java
[isolation]: ../modules/aac-agent/src/test/java/dev/aac/agent/InlineDispatchIsolationTest.java
[pipeline]: ../modules/aac-game/src/test/java/dev/aac/game/HookPipelineTest.java
[chattest]: ../modules/aac-game/src/test/java/dev/aac/game/ChatCommandHookTest.java
[panictest]: ../modules/aac-core/src/test/java/dev/aac/core/modules/PanicModuleTest.java
[roottest]: ../modules/aac-core/src/test/java/dev/aac/core/RootStateTest.java
[agentlogtest]: ../modules/aac-agent/src/test/java/dev/aac/agent/AgentLogTest.java
[corelogtest]: ../modules/aac-core/src/test/java/dev/aac/core/AacLogTest.java
[wiring]: ../modules/aac-game/src/test/java/dev/aac/game/PacketRenderHookWiringTest.java
[xraytest]: ../modules/aac-game/src/test/java/dev/aac/game/XrayBlockCancelTest.java
[overlaytest]: ../modules/aac-game/src/test/java/dev/aac/game/OverlayRendererTest.java
[smoothtest]: ../modules/aac-core/src/test/java/dev/aac/core/modules/AimSmoothingModelTest.java
[clicktest]: ../modules/aac-core/src/test/java/dev/aac/core/modules/AutoClickerModuleTest.java

## 7. Agent JAR 扫描结果（2026-12-29）

本次先用指定 Gradle 8.10.2 执行 `:aac-agent:shadowJar`（退出码 **0**），再扫描生成的 `modules/aac-agent/build/libs/aac-agent.jar`；未加 `--source`，未启动客户端。普通扫描标准输出 **89 行**（含空行）；`--strict` 标准输出也是 **89 行**；JSON 输出 **20,783 行**（含结尾换行）。

| 命令 | 退出码 | 标准输出行数（含空行） | 结果 |
| --- | ---: | ---: | --- |
| `python tools\scan_detection.py` | 0 | 89 | `property keys` 7 条、`class paths` 3,449 条、`log strings` 1 条、`manifest attrs` 4 条；共 **3,461** 条，其中脚本标记“已接受风险” **3,454** 条、“需处理” **7** 条。扫描 JAR 含 **467** 个条目。 |
| `python tools\scan_detection.py --strict` | 1 | 89 | 分类及汇总与普通扫描相同。脚本发现 7 条 `property keys` 后按 `--strict` 设计返回 1；这是扫描结果，不是构建或扫描器异常。 |
| `python tools\scan_detection.py --json` | 0 | 20,783 | JSON 的 `total=3461`、`accepted_risk=3454`、`needs_processing=7`，分类计数与普通扫描相同。 |

### 属性键去明文实现与扫描前后对比

此前扫描记录为 **20 条 `property keys`**，其中包含 `aac.runtime`、`aac.chat`、`aac.blockCancel` 等分发键。当前源码已按实现路径去掉分发键的明文常量：

- [`BytecodePatcher.emitKeyString`][patcher] 不把键作为 `LDC` 字符串写入目标类，而是逐字符发出 `StringBuilder.append(char)` 指令，再调用 `toString()` 得到属性键。
- [`Hooks.reconstruct`][hooks] 用 `int[]` 字符码恢复 `RUNTIME_KEY`、`PACKET_SEND_KEY`、`PACKET_CANCEL_KEY`、`PACKET_RECEIVE_KEY`、`CHAT_KEY` 和 `BLOCK_CANCEL_KEY`。
- [`GameRuntime.keyFromCodes`][runtime] 按字符码恢复 `RUNTIME_KEY`，用于跨类加载器共享运行时对象。
- [`CoreBridge.keyFromCodes`][bridge] 按字符码恢复取消键、聊天键和 `aac.` 前缀；网络监听键由该前缀与 hook 名拼接。

因此当前扫描从之前的 **20 条** 降为 **7 条** `property keys`。扫描器仍会把这些配置键统一标为“需处理”，但它们不是注入分发键：

| 扫描位置 | 键 | 审计处置 | 说明 |
| --- | --- | --- | --- |
| `dev/aac/agent/AacAgent.class` | `aac.extendClassPath` | 已接受 | agent classpath 扩展的公开兼容开关，行为见[运行协议](PROTOCOL.md)。 |
| `dev/aac/agent/AgentLog.class` | `aac.home` | 已接受 | 公开的数据目录配置；与 core 的同名配置保持一致。 |
| `dev/aac/agent/AgentLog.class` | `aac.nolog` | 已接受 | 公开的 agent 文件日志开关。 |
| `dev/aac/core/AacLog.class` | `aac.nolog` | 已接受 | 与 agent 共用的公开文件日志开关，重复命中是不同类中的两个实现。 |
| `dev/aac/core/AacPaths.class` | `aac.home` | 已接受 | 公开的数据目录配置，重复命中是 agent/core 两个路径消费者。 |
| `dev/aac/game/CbBridge.class` | `aac.cbprobe` | 待处理 | 诊断字段探测开关；保留公开开关有兼容价值，但仍暴露 CB 探测能力，发布前应单独决定是否继续公开。 |
| `dev/aac/game/GameBootstrap.class` | `aac.debug` | 待处理 | debug/logging 配置键；需要明确发布构建是否仍需该开关，再决定保留或改为内部诊断入口。 |

“已接受”仅表示该键是有文档、有用途的配置项，不表示扫描器的规则会把它排除；“待处理”表示仍需发布策略决定。脚本仍把全部 7 条 `property keys` 标为“需处理”；审计侧对 5 条有明确用途的配置命中接受其可见性，`aac.cbprobe` 与 `aac.debug` 保留为发布决策项。`class paths`、`log strings` 和 `manifest attrs` 分别为 3,449、1、4 条，均由脚本标为已接受风险。

### 分类与典型条目

扫描按“类别、匹配值、位置”去重。同一键出现在不同类中会分别计数。默认输出每类最多展示 60 条，下表已用 `--json` 完整结果复核。

| 类别 | 命中数 | 脚本标记 | 实际匹配内容 |
| --- | ---: | --- | --- |
| `property keys` | 7 | 需处理（审计处置见上表） | 仅剩配置与诊断键：`aac.home`（2）、`aac.nolog`（2）、`aac.extendClassPath`（1）、`aac.cbprobe`（1）、`aac.debug`（1）。分发键已改为字符码重建。 |
| `class paths` | 3,449 | 已接受风险 | 包括 JAR 条目名和类文件内的匹配字符串，因此命中数超过 JAR 条目数。 |
| `log strings` | 1 | 已接受风险 | `dev/aac/game/StatsThread.class` 中的 `[AAC]`。该计数不表示运行时的日志行数。 |
| `manifest attrs` | 4 | 已接受风险 | `Premain-Class: dev.aac.agent.AacAgent`、`Agent-Class: dev.aac.agent.AacAgent`、`Can-Retransform-Classes: true`、`Implementation-Title: AAC Agent`。 |

**网络键不再出现在当前 `property keys` 结果中。** `aac.packetSend`、`aac.packetReceive` 以及其他内部分发键由字符码恢复或由 `aac.` 前缀拼接；当前扫描没有把它们列为属性键命中。脚本的“已接受风险”是分类标签，第 3 节关于共享对象归属和日志隐私的风险仍需独立评估。

### 后续复核建议

后续若修改网络回调或公开配置，先按[运行协议](PROTOCOL.md)核对共享键清单，再重建并复扫。发布评审应把内部实现与公开配置分开：分发键继续保持去明文生成，`aac.cbprobe` 与 `aac.debug` 另行决定是否保留。用第 5 节的测试核对回调分发、重复安装和异常处理，并单独验证清单入口与反射加载。去明文实现不能解决共享对象冲突，也不能用扫描结果推断客户端或服务端的检测行为。

## 2026-12-30 补充：统计线程名中性化与原生注入痕迹

- `StatsThread`/`AacAgent.startStatsThread` 的线程名由 `AAC-Stats` 改为 `Common-Cleaner`（JDK 常见线程名），减少线程列表指纹；控制台 `[AAC]` 周期输出仍保留（`-Daac.nolog` 只静默文件日志，见上表）。
- 原生注入（`docs/NATIVE_INJECTION.md`）会追加 bootstrap 并触发 JVM 警告 `Sharing is only supported for boot loader classes because bootstrap classpath has been appended`，目标进程内常驻 `aac_inject.dll`，构建目录保留 `aac_inject.log`/`aac_inject.cfg`；`scan_detection.py` 属性键仍为 7 条（未新增）。见 [ANTICHEAT_CHECKLIST.md](ANTICHEAT_CHECKLIST.md)。
