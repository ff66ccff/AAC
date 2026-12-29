# AAC 反检测相关源码核对与工程风险

本次对照以本地源码为准。最需要先处理的是安装失败后内部标志仍为已安装，以及共享属性的所有权不清。两者都会使后续诊断失真。文件日志、标准输出和内存事件记录也有不同的控制范围。

仅做静态审阅，未运行参考项目、加载代理或测试检测效果。下文记录可验证的行为、许可线索、故障边界和离线验收方案，不提供隐藏注入、伪装身份或规避检测的操作方案。表中“未见”限于列出的文件及本次检索范围。

## 1. 参考项目逐项核对

参考根目录为 `E:\personal\Temp\opencode\refs`。将表中仓库名和文件路径依次接在该目录后即可定位。行号取自本地副本，优先用类名或函数名复查。许可栏只记录项目级声明，第三方依赖、内嵌二进制和生成文件需单独核对。

| 仓库 | 文件与符号 | 源码行为与证据边界 | 许可 | AAC 适用性与风险 |
| --- | --- | --- | --- | --- |
| RiptermsGhost | `main.cpp`、`Ripterms/Ripterms.cpp`，`Ripterms::init`、`Ripterms::clean` | 原生入口初始化控制台和 GUI，原生钩子初始化失败有错误输出。退出路径包含模块和 GUI 清理。 | MIT | 可参考分阶段错误报告。接管宿主标准流可能影响其他组件。 |
| RiptermsGhost | `Ripterms/Patcher/Patcher.cpp`，`Ripterms::Patcher::init`、`clean`、`errCheck` | JVMTI 操作有错误名输出。初始化附近的注释明确提及隐藏数据的意图，注释本身无法证明实际效果。 | MIT | 只借鉴错误分类。借用宿主状态会混淆数据所有权，增加冲突和恢复风险。 |
| RiptermsGhost | `java/lang/String/String.cpp`，`String::size`、`String::toStdString` | 这是 JNI 字符串转换封装。长度与区域读取使用不同的计量单位，非 ASCII 输入需要专门测试。 | MIT | AAC 保留 Java 字符串处理。不能把编码转换当作保密机制。 |
| RiptermsGhost | `asm/src/main/java/io/github/lefraudeur/ClassPatcher.java`，`ClassPatcher` | 可确认 ASM 读取和写出类文件。未在已核对的项目源码中证实独立的常量池清理流程。 | MIT | 可对照字节码验证测试。类文件重新序列化不足以证明某种清理效果。 |
| RiptermsGhost | `Ripterms/JavaClass/JavaClassV2.cpp`、`Ripterms/Ripterms.cpp` | 前者处理名称映射，后者调用模块清理。未找到足以证明原生模块隐藏的实现证据。 | MIT | 映射兼容、资源释放、模块隐藏是三个独立判断，不能相互推定。 |
| MujinaBaseV2 | `InjectableJar/InjectableJar/src/main/java/io/github/lefraudeur/internal/patcher/PatcherHelper.java`，`PatcherHelper.init` | 构建类与修改器的对应表，缺类时返回失败。表在遍历期间逐项更新。 | 未确认 | 可参考缺类测试。中途失败时应检查是否遗留部分状态。 |
| MujinaBaseV2 | `src/transformer/transformer.cpp`、`src/jvmti/jvmti.cpp`，`transformer::shutdown`、`jvmti::~jvmti` | 转换器与 JVMTI 环境分别管理回调、跨线程引用和环境的生命周期。 | 未确认 | 可参考资源归属划分。原生资源释放时序不能直接套用到 Java 对象。 |
| MujinaBaseV2 | `InjectableJar/InjectableJar/src/main/java/io/github/lefraudeur/Main.java`，`Main.onUnload` | 注释说明回调来自 C++ 线程，方法访问游戏聊天界面。 | 未确认 | 涉及界面访问时应核对线程归属，避免关闭期间操作已销毁对象。 |
| Mujina-Public | `libMujina/Transformer/Transformer.cpp`、`libMujina/InjectableJar/InjectableJar/src/io/github/lefraudeur/Patcher.java` | `Transformer` 对能力不足和回调设置失败分别报错。Java 端 `Patcher` 使用 ASM 并计算栈帧。 | MIT，署名待核 | 可参考能力不足时的错误分类。不能据此断言所有宿主都能解析所需类型。 |
| Mujina-Public | `libMujina/libMujina.cpp`、`libMujina/InjectableJar/InjectableJar/src/io/github/lefraudeur/Main.java` | `libMain` 中清理类文件的调用是注释。Java 的 `Main.shutdown` 对 GUI 使用空循环等待。 | MIT，署名待核 | 注释不计作启用功能。空循环可能占满 CPU 或阻塞关闭。 |
| DarkClient | `injector/src/inject.rs`，`inject` | 已知版本且未强制执行时会拒绝不支持的版本。连接、写入、应答有各自的超时设置。 | GPL v3 文本 | 可参考分阶段超时诊断。版本未知与版本受支持需要分开报告。 |
| DarkClient | `agent-loader/src/lib.rs`、`agent-loader/src/logging.rs`，`shutdown`、`init` | 原子状态避免重复关闭。文件日志只初始化一次，初始化失败向标准错误报告。 | GPL v3 文本 | 可参考重复关闭测试。一次性初始化失败后，后续调用没有自动重试机会。 |
| OpenCommunity | `launcher/src/core/Injector.cpp`，`Injector` | 启动器包含 Windows 原生映像加载逻辑，若干检查失败直接返回布尔值。 | MIT | 不引入此加载路径。单一失败值很难区分输入问题和系统资源不足。 |
| OpenCommunity | `runtime/src/Main.cpp`、`runtime/src/core/Bridge.cpp`，`Bridge::Initialize`、`Bridge::Shutdown` | 运行时检查共享配置兼容性，不兼容时释放映射并返回失败。正常关闭时各组件分别释放资源。 | MIT | 适合借鉴配置契约和失败清理测试。共享内存与系统句柄会引入额外生命周期。 |

### 许可依据

- AAC 的 `LICENSE`、`RiptermsGhost/LICENSE` 和 `OpenCommunity/LICENSE` 均标注 MIT。各自的署名为 ff66ccff、Lefraudeur 和 OpenCommunity contributors。
- `Mujina-Public/LICENSE.txt` 是 MIT 文本，版权行仍有 `[year] [fullname]` 占位符。复用前核实权利人和署名。
- `MujinaBaseV2` 根目录未见项目级许可证，`README.md` 未找到明确授权。随附工具链的许可证不能证明项目代码的许可。本文不移植其源码。
- `DarkClient/LICENSE` 为 GNU GPL 第 3 版文本，`DarkClient/README.md` 指向该文件。未据此推断是否允许后续版本。本次仅比较行为，未复制实现。

## 2. AAC 当前状态

对照 `docs/ANTI_DETECTION.md` 第 3、4、6、7 节和 `docs/ANTI_DETECTION_AUDIT.md` 第 2 至 5 节。以下路径均相对 `E:\AAC`，后文用文件名简写。

| 目录 | 核对文件 |
| --- | --- |
| `modules/aac-agent/src/main/java/dev/aac/agent/` | `AacAgent.java`、`BytecodePatcher.java`、`Hooks.java`、`AgentLog.java`、`GameTransformer.java` |
| `modules/aac-core/src/main/java/dev/aac/core/` | `AacLog.java`、`AacPaths.java` |
| `modules/aac-game/src/main/java/dev/aac/game/` | `GameBootstrap.java`、`GameRuntime.java`、`StatsThread.java` |
| `modules/aac-agent/src/test/java/dev/aac/agent/` | `AgentCoreTest.java` |

| 项目 | 已实现 | 未实现或尚不能确认 |
| --- | --- | --- |
| 安装状态 | `AacAgent.install` 同步执行，已有重复调用保护。 | 第 124 行起先置 `installed = true`，后续抛错时外层捕获只记日志。未见失败状态或该标志的回滚。 |
| JAR 与类型身份 | `AacAgent.appendToBootstrap` 在来源为 JAR 文件时尝试追加到引导类加载器搜索路径，失败时有警告。 | 仅凭追加操作无法确认跨加载器类型一致。相同类名不能证明是同一份类定义。 |
| 共享属性 | `Hooks` 定义普通通知、聊天决策、方块决策三种键。普通通知用 `BiConsumer`，决策用 `Function`。 | 旧审计的属性收敛条目只列两种键，遗漏方块决策。`Hooks.detach` 仅移除普通通知项，未核对当前值的所有者，不能视为整体卸载。 |
| ASM 与 JVMTI | `GameTransformer` 实现 `ClassFileTransformer`，`BytecodePatcher.patch` 使用 ASM。转换异常在 `GameTransformer.transform` 中有保护。 | 所列 AAC 入口未见自行管理原生 JVMTI 环境。`isPatched` 是整类字节匹配，不能逐方法证明已完成改写。 |
| 反射 | `Hooks.wrap` 直接接受 `BiConsumer`，`GameRuntime` 实现该接口。 | 兼容其他对象时每次调用查找 `onHook`。未测得该分支在实际运行中的占比。 |
| 日志与目录 | `AgentLog`、`AacLog` 都检查文件日志开关。`AacPaths.home` 和 `AgentLog.start` 分别解析根目录。 | `AacLog` 写入前检查已有文件是否大于 1 MiB，只保留一个轮转副本。`AgentLog` 未见同类上限。两个错误方法均可包含异常消息及部分栈帧。 |
| 统计线程 | `GameBootstrap.attachToAgent` 调用 `GameRuntime.startStats`，后者有重复启动保护。`StatsThread.run` 每隔约 5 秒写标准输出，收到睡眠中断时退出。 | 此路径未检查文件日志开关。`AacAgent.startStatsThread` 另有写文件的实现，但在所查 Java 源码未找到调用点，不能据此认定同时启动两个线程。 |
| 内存诊断 | `Hooks.dispatch` 在启用记录时保存事件名及参数类型，超过 4096 项后移除首项。`logSnapshot` 返回副本。 | 该记录与文件日志分开控制。添加、判断长度和移除为多次操作，尚未验证并发下的容量约束。 |

两份文档对日志的描述可以同时成立。`docs/ANTI_DETECTION.md` 第 7 节的结论适用于两个文件日志类，`docs/ANTI_DETECTION_AUDIT.md` 所述的统计输出来自另一个类。`StatsThread.java` 的类注释提到两个输出目的地，但 `run` 方法中只看到了标准输出调用。

## 3. 可立即安排的改进与验收

优先级按宿主稳定性、数据完整性和诊断价值排列。以下均为待实施建议。验收使用隔离 JVM、临时目录、模拟对象和自制样例类，不依赖真实游戏或检测系统。

| 优先级 | 涉及文件 | 建议 | 验收条件 |
| --- | --- | --- | --- |
| P0 | `AacAgent.java`、`GameTransformer.java` | 区分安装中、就绪和失败。记录失败阶段，区分可恢复与不可恢复的副作用。 | 模拟不支持重转换、注册失败和注册后失败。三者均不得报告就绪，重复调用不重复注册，失败原因可查。 |
| P0 | `Hooks.java`、`GameBootstrap.java`、`GameRuntime.java` | 明确各共享项的写入者、值类型和释放责任。遇到已有外部值时报告冲突，禁止误删或覆盖。 | 预置外部对象、模拟注册后被替换、重复执行释放。每次按对象身份确认外部值保留，测试结束恢复原始属性。 |
| P0 | `AgentLog.java`、`AacLog.java` | 给异常消息设隐私边界，保留错误类型和阶段，防止原始聊天内容、个人路径或换行进入诊断记录。 | 用含虚构消息、用户目录、换行的异常做测试。保留可定位的错误分类，原文不泄露，单条错误不伪造额外记录。 |
| P1 | `AgentLog.java`、`AacLog.java`、`AacPaths.java` | 统一记录目录和容量策略，给 agent 日志设置明确的保留上限。单独记录文件日志、标准输出、内存记录各自的控制范围。 | 临时目录覆盖默认路径、空白覆盖值、自定义目录和不可写路径。在阈值前后及超长单行场景核对轮转，写入故障不影响业务返回值。 |
| P1 | `GameRuntime.java`、`StatsThread.java`、`AacAgent.java` | 明确实际统计线程的所有者、停止条件和重启语义，校正与实现不符的注释，保留可辨识的线程身份。 | 并发调用启动入口只产生一个统计任务。发出停止请求后在约定时限内结束，无后续输出。单独断言文件和标准输出行为。 |
| P1 | `BytecodePatcher.java`、`GameTransformer.java`、`AgentCoreTest.java` | 补充类文件兼容性与保守跳过测试，对无关字符串、无匹配方法和损坏输入分别记录结果。 | 验证不应修改的输入保持原状。合法样例在独立 JVM 中通过验证，字段和方法签名不变，回调异常时仍保留原方法应有行为。 |
| P1 | `AacAgent.java`、`Hooks.java` | 为 JAR 来源和类加载器隔离建立兼容性测试，诊断中区分类型名称、定义加载器与实际实例。 | 用两个独立加载器加载同名测试类。能明确报告身份冲突，错误类型不导致宿主出现未捕获的类型转换异常。 |
| P2 | `Hooks.java`、`GameRuntime.java` | 分开测量直接接口与反射兼容分支，确认兼容对象的使用频率，再决定是否值得调整。 | 同一输入分别运行两条分支，记录次数、耗时分布和异常数。覆盖缺少方法、目标抛错及对象替换，确保旧对象不再收到事件。 |

现有测试可从 `AgentCoreTest.directChatHookFailsOpenForInvalidRuntimeValues`、`blockCancelPatchIsIsolatedAndIdempotent` 和 `blockCancelOnlySkipsTheBodyForTrueAndOtherwisePreservesItsResult` 开始复核。这里只确认了测试源码存在，未运行测试。

## 4. 不建议照搬的做法

- **属性键去明文化或改写常量池。** 共享键承担跨组件协议职责。编码变化无法约束同进程访问权限，还会增加版本错配和诊断成本。敏感数据应避免写入共享属性。
- **全面压制日志或伪装 JAR、类名、线程名。** 排查安装失败、重复加载和线程泄漏需要可追溯的身份。用明确的隐私与保留策略控制数据，保留用户可查的故障信息。
- **借用宿主内部存储、修改加载器关系或隐藏原生模块。** 这些做法可能破坏状态归属和故障隔离。尤其不能从名称映射、清理函数或已注释代码推出隐藏能力。
- **为改变可见特征而迁移到原生 JVMTI、原生钩子或自定义加载器。** 新增平台依赖、跨线程引用和崩溃风险。现有兼容性问题尚不足以支持这类迁移。
- **复制来源不清或许可未核实的实现。** 当前可直接采用的是测试场景、错误分类和审阅结论。源码复用应另行核对适用文件的许可及分发条件。
