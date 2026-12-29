# AAC 反检测审计

本文按仓库当前源码和文档记录可观察面与维护建议，不承诺绕过服务端反作弊、客户端监控或录制。风险等级描述信息暴露和可识别性，不代表某种检测必然发生。代码事实来自文末列出的文件；未在这些材料中确认的行为标为“未证实”，不推断为已有能力。

## 1. 威胁模型

| 对手 / 取证来源 | 可观察内容 | AAC 侧边界 |
| --- | --- | --- |
| 服务端反作弊 | 服务端收到的移动、攻击、交互及聊天结果；时间、频率和状态变化 | 客户端源码中的随机采样和视角插值不能证明行为不可区分，也不能控制服务器采样或判定。服务端看不到本机文件路径这一事实不等于其检测结论安全。 |
| 客户端截图 / 本地监控 | 屏幕像素、进程窗口、可访问的 JVM 状态与文件 | HUD、ClickGUI、编辑器和绘制效果属于屏幕可见面；关闭 HUD 的完整开关状态未由本次审计所列源码证实。 |
| 日志取证 | AAC 日志、agent 日志、stdout 统计行、时间及线程名 | 默认日志落在用户目录下 `.aac/logs`；日志会记录启动、环境、世界事件、profile、错误等信息。 |
| 内存与线程检查 | 系统属性、已加载类、agent/Instrumentation 状态、线程和调用栈 | 分发属性名是明文；源码记录存在周期性 daemon 统计线程（协议文档称每 5 秒输出统计）。具体线程名和运行时堆内容需现场检查，不能仅凭本文断言。 |
| 类加载检测 | transformer 注册、重转换行为、类加载器、改写后的方法字节码及 JAR | 注入目标与代理 JAR 可被检查。内联代码避免让宿主类解析 AAC 类型，但不隐藏改写痕迹、代理自身或属性字符串。 |
| OBS / 录制 | 录制画面、窗口捕获内容、录制时出现的 HUD、聊天与提示 | 属于客户端截图模型的持续采样形式；本实现没有经所列源码证明的 OBS 检测或录制隐藏机制。 |

## 2. 当前实现证据表

| 项目 | 当前源码事实 | 审计含义 |
| --- | --- | --- |
| 内联分发仅依赖 JDK | `BytecodePatcher.emit` 在宿主方法内执行 `System.getProperties().get("aac.runtime")`，转为 `BiConsumer` 并调用 `accept`；聊天路径使用 JDK `Function`、`Boolean` 和 `Throwable`。新增指令不调用 `Hooks` 或 AAC 类。 | 减少跨类加载器解析依赖；不隐藏属性键或新增调用逻辑。普通分发无空值检查/异常保护，属性缺失、类型不符或回调抛错可中断宿主方法。聊天路径捕获 `Throwable` 并继续原方法。 |
| 属性 `aac.runtime` / `aac.chat` | `Hooks` 与 `BytecodePatcher` 定义 `aac.runtime`、`aac.chat`；当前工作树中的 agent/core logger 还读取 `aac.nolog`。普通事件经 `aac.runtime`；聊天拦截经 `aac.chat`，其值为 `Function<String, Boolean>`。 | 可由系统属性枚举、类常量池或字节码字符串扫描识别。它们是进程内分发槽，不是能用启动参数字符串替代的回调对象。 |
| retransform 约束 | `BytecodePatcher` 只改现有方法体，不增删字段或方法；聊天补丁会增加异常表项及显式 stack-map frame。使用 `ClassWriter.COMPUTE_MAXS`。`AacAgent.install` 注册 `addTransformer(t, true)`，对可修改的已加载目标类批量调用 `retransformClasses`；失败记录错误，不逐类重试。 | 符合不改变类 schema 的实现约束；仍可通过 instrumentation 和方法字节码观察。两个入口都尝试重转换，所列代码未显示调用前按 `isRetransformClassesSupported()` 降级判断。 |
| 无额外字段 / 方法 | 补丁器实现只注入现有匹配方法的指令；类结构不加字段、方法、签名或继承关系。 | 不应把“无新增成员”表述成“无字节码痕迹”：常量池、方法指令和聊天异常表仍改变。 |
| Lunar bake cache 跳过 | `detectLunarHost` 检查 `lunar.dataDir` 或 Genesis 资源。Lunar 下 `premain` 跳过把 agent JAR 加入 `java.class.path`；`agentmain` 跳过向游戏加载器暴露 JAR。注释说明 Genesis 会 bake/cache 可见类。 | 这是降低 AAC 类进入 Genesis 缓存的类加载器兼容措施，不等于隐藏 agent、patched class 或日志。目标方法内联代码只用 JDK 类型。 |
| CheatBreaker 混淆适配 | `HookPlan` 为 CB 1.8.9 build 2026.11.0 定义混淆 Minecraft 类、tick 与 runGameLoop 方法名；注释说明构建变化会使绑定失效。 | 专用名称本身是可搜索字符串；适配只覆盖已列目标，不能外推其他 CB 版本。 |
| 日志写入 `~/.aac` 的风险 | `AgentLog.start` 默认写 `${user.home}/.aac/logs/agent.log`；非空 `aac.home` 改为 `<aac.home>/logs/agent.log`。`RootState.start` 将 core 日志设为 `AacPaths.logsDir()/aac.log`，默认 `${user.home}/.aac/logs/aac.log`；core 日志含线程名并在超过约 1 MiB 时轮转。 | 本地文件取证可直接发现日志目录和 AAC 活动。当前工作树中 agent 与 core 文件日志可由 `aac.nolog=true`（忽略大小写）关闭；统计 stdout 不受此属性控制，因此尚非覆盖所有日志面的静默模式。 |

## 3. 可检测面与风险等级

等级：高 = 直接、稳定、成本低的识别线索；中 = 需访问进程/文件或结合上下文；低 = 间接或依赖具体使用状态。等级不表示服务器一定能访问客户端本地信息。

| 可检测面 | 风险 | 依据与限制 |
| --- | --- | --- |
| `aac.runtime`、`aac.chat`、`aac.nolog` 属性名 | 高（本地 JVM 检查） | 分发键在补丁逻辑中明文存在；agent/core logger 读取 `aac.nolog`。服务端网络协议本身是否暴露这些键，源码没有证据。 |
| JAR / 类常量池中的属性键、hook 名和 AAC 包名 | 高（本地文件/进程检查） | JAR 内的类资源及常量可由 `jar tf`、`strings`、`javap` 检查；实际产物是否含特定资源或签名须针对构建产物确认。 |
| 线程名和周期统计 stdout | 中 | `docs/PROTOCOL.md` 记录 GameBootstrap daemon 统计线程每 5 秒输出 `[AAC] ...`，包括计数、平均 tick 间隔和 MC 类名。线程实际名称未从本审计指定源文件中确认，需运行时检查。 |
| `~/.aac/logs/agent.log`、`aac.log` | 高（本地文件检查） | 路径与写入行为由 `AgentLog`、`AacPaths`、`RootState` 明确。日志内容可包含安装、环境、world/profile、命令反馈和错误栈帧。 |
| JAR 元数据、manifest、文件名与签名 | 中（本地文件检查） | 可作为检查项目；本审计限定读取的源码不能证明实际构建产物的 manifest 字段、签名状态或文件名，须对最终 JAR 检查。 |
| transformer / retransform 及目标方法字节码 | 高（本地 JVM 检查） | 安装注册可重转换 transformer；补丁写入属性读取和分发调用。重转换不新增成员不代表方法体不可检测。 |
| HUD、ClickGUI、编辑器、绘制框线 | 高（截图 / OBS） | 架构与反检测说明记录有 HUD、ClickGUI 和 2D ESP 绘制路径。屏幕捕获会记录当时可见内容；本次材料未证明有录制检测或自动隐藏。 |
| 名字、聊天文本与服务器可见行为 | 中至高（取决于具体模块和服务器） | `RootState.handleChatMessage` 对点号命令做本地处理；非空反馈会通过 `GameApi.sendChat` 发出并重入放行。其他模块对名字/聊天的具体修改不在审计指定源码中，不能声称已有保护或列出未核实输出。服务器可观察到实际送达的消息和游戏行为。 |
| 内存中的类名 / AAC 类型 | 中（本地进程检查） | Core bridge 和 agent 类可存在于进程中；Lunar 路径只处理缓存/加载兼容。具体加载器内类分布需对运行实例核验。 |

## 4. 缓解措施与优先级

以下是降低可观察面或误暴露的维护建议，不是绕过检测保证。状态仅依据当前仓库事实标为“已实现”“部分实现”或“待做”。

| 优先级 | 措施 | 状态与依据 |
| --- | --- | --- |
| P0 | 日志降噪 / 静默模式：提供明确配置，控制 agent、core、stdout 三条路径；敏感诊断默认不落盘，并保留必要错误信息的显式诊断模式。 | **部分实现（当前工作树）。** `aac.nolog=true` 可关闭 agent/core 文件日志；统计线程仍定期写 stdout，尚无覆盖所有路径的统一静默模式。 |
| P0 | 聊天与名字保护：梳理每个模块产生的可见名称/文本/消息，给发送入口设清晰的本地预览、禁发和来源审计；核实反馈重入和异常路径。 | **部分实现。** 聊天 hook 对 `.命令` 可取消原消息，反馈重入会放行；反馈本身会发送到游戏聊天。没有由所列代码证明的通用名字保护或所有聊天路径覆盖。 |
| P1 | 属性名 / 分发通道收敛：减少固定明文键和额外共享通道，避免不必要的属性重复读取；如变更协议，保证安装顺序、类加载器可见性和失败行为有测试。 | **待做。** 当前明文使用 `aac.runtime` 与 `aac.chat` 两个属性；尚未收敛。改名只能降低简单字符串扫描命中，不能视为安全边界。 |
| P1 | panic 快速全关：提供单一、低开销的停止标志，在 tick、render、聊天等入口快速阻止 AAC 逻辑；明确是否仅停模块还是也卸载/撤销 hooks。 | **部分实现（当前工作树）。** `RootState.disableAllModules()` 关闭启用模块并保存配置，OverlayRenderer 有 panic 触发路径；它不撤销已注入 hooks，也不证明聊天/所有回调都停止。 |
| P1 | 日志最小化与路径控制：允许关闭常规日志、避免记录原始聊天文本/命令反馈，并使诊断文件位置和保留周期清楚可控。 | **部分实现（当前工作树）。** `aac.home` 可改日志根目录，`aac.nolog=true` 可关闭 agent/core 文件日志，core 日志约 1 MiB 后轮转；agent 日志无对应轮转逻辑，stdout 统计仍可见。 |
| P2 | 参数随机化 / 人类化：只用于产品行为参数的合理变化与用户控制；避免把固定阈值包装成可规避检测承诺，并用离线测试验证分布和边界。 | **部分实现。** core 有 `Rng`、点击间隔和旋转轨迹工具，模块可自行采样；现有文档明确采样不能保证规避反作弊。需按模块逐项审计实际接线和设置，不能推断所有参数都启用随机化。 |
| P2 | 避免反射热点：缓存反射成员，优先在初始化阶段绑定，避免每 tick/render 反复查找。 | **部分实现。** 文档记录 CoreBridge 缓存部分方法/成员，但 VanillaBridge 仍有字段查找，`Hooks.wrap` 的非 `BiConsumer` 路径每次调用反射查 `onHook`。正常 GameRuntime 实现 `BiConsumer`。这是性能与行为稳定性建议，不等于反检测措施。 |
| P2 | 录屏与 HUD 可见性：提供清楚的 HUD/绘制总开关，并明确录屏时由用户控制画面显示。 | **待核实 / 待做。** 当前材料确认存在绘制路径；未证明有 OBS 检测、录制状态响应或总开关。不得声称可以隐藏录制内容。 |
| P2 | 产物审计：对发布 JAR 的 manifest、文件名、资源列表、字符串和类字节码建立可复现检查。 | **待做（流程项）。** 源码中没有发布产物检查记录；可按下一节手动执行。 |

## 5. 自检命令与测试思路

先选定实际构建产物，例如 `$jar = 'path\to\aac-agent.jar'`，并对 agent、core 和最终打包 JAR 分别检查。以下命令只检查文件，不代表检测结果安全。

```powershell
# 列出 jar 条目及 manifest；确认命名、包路径和额外资源
jar tf $jar
jar xf $jar META-INF/MANIFEST.MF
Get-Content META-INF/MANIFEST.MF

# 搜索 UTF-8 常量与明显标记（Windows strings 工具若已安装）
strings -n 4 $jar | Select-String 'aac\.runtime|aac\.chat|dev/aac|AAC|Premain-Class|Agent-Class'

# javap 查看 agent 入口、属性常量、安装调用与目标类方法
javap -classpath $jar -p -c -verbose dev.aac.agent.AacAgent
javap -classpath $jar -p -c -verbose dev.aac.agent.BytecodePatcher

# 直接查看被改写后的目标 class（需先从 jar 中提取目标 class）
javap -p -c -v path\to\patched\Target.class
```

Windows `strings` 不一定随系统提供；若不可用，可用 `javap -verbose` 检查 class 常量池，或对解包后的 class/JAR 使用已安装的二进制字符串工具。检查 `jar tf` / manifest 只能看到条目和元数据，不能证明没有运行时注入或外部加载。

ASM 测试思路：构造最小目标类字节码，分别覆盖普通入口通知、聊天入口、无匹配方法、`aac.runtime` / `aac.chat` 标记命中和重复转换；执行 `BytecodePatcher.patch` 后，用 `ClassReader` 检查方法列表、字段列表、方法描述符、调用指令、异常表和 stack-map frame。加载测试类并调用方法，验证普通 callback 收到 hook 名与指定参数；验证聊天回调返回 `TRUE` 时原方法主体不执行，返回 `false`、`null`、属性缺失、错误类型或抛异常时原方法继续。另用支持 retransform 的测试 instrumentation 检查类 schema 不变，并验证重复扫描标记会跳过整个 class。测试结果只适用于对应字节码样本和 JVM。

## 6. 依据文件

- `docs/ANTI_DETECTION.md`：hook 计划、分发语义、Lunar 处理、性能与行为可观察面。
- `docs/ARCHITECTURE.md`：agent 到 bridge、core、overlay 的数据流。
- `docs/PROTOCOL.md`：属性协议、hook 目标、日志和周期统计说明。
- `modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java`
- `modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java`
- `modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java`
- `modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java`
- `modules/aac-agent/src/main/java/dev/aac/agent/AgentLog.java`
- `modules/aac-core/src/main/java/dev/aac/core/AacLog.java`
- `modules/aac-core/src/main/java/dev/aac/core/AacPaths.java`
- `modules/aac-core/src/main/java/dev/aac/core/RootState.java`

