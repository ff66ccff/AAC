# RiptermsGhost、Mujina-Public 与 MujinaBaseV2 源码对照

**建议 AAC 优先补齐普通通知的异常隔离、安装失败后的恢复和方法签名校验。** 这三项直接影响现有 1.8.9 调用链。最值得借鉴的是 MujinaBaseV2 在构建期检查处理器签名、按类组织变换的做法。AAC 已有跨加载器的 JDK 接口和 ASM 包重定位，保留这两项就能避免引入原生加载链的大部分成本。

本次核对的是 2026-12-29 的本地工作树。范围包括源码、构建声明、许可证和已有测试代码。未构建或加载第三方二进制，未运行游戏或测试。下文的故障场景是静态分析结果，验收用例是建议，均不代表实测结果。

## 1. 授权与复用边界

| 仓库与文件 | 原文摘录或检索结果 | 直接复用、修改与发布 |
|---|---|---|
| RiptermsGhost（66hh 镜像）`LICENSE` | MIT，`Copyright (c) 2023 Lefraudeur`。授权涵盖 “use, copy, modify, merge, publish, distribute, sublicense, and/or sell”。 | 对该许可覆盖的源码，可以直接复用和改写。副本或实质性部分须保留原版权和许可声明。镜像账号不能代替原署名。 |
| Mujina-Public `LICENSE.txt` | MIT，版权行原样为 `Copyright (c) [year] [fullname]`。保留声明的范围是 “all copies or substantial portions of the Software”。 | 文本允许复制和改写，但署名信息未填。引入前确认来源与权利人，保留原文件，不自行填入推测的年份或作者。 |
| MujinaBaseV2 根目录、`src/`、`InjectableJar/`、`File2Hex/` | 根目录未见项目 LICENSE。README、项目源码和构建声明中未找到授予复制、修改或分发权的条款，无项目授权原文可摘。 | 不能据此认定可直接复制、翻译或逐段改写。记录接口需求和测试行为，由 AAC 独立实现。如需移植源码，先取得明确许可。 |

两个参考仓库的 MIT 文件都含 “AS IS” 免责条款。AAC 的 `LICENSE` 也是 MIT，版权行为 `Copyright (c) 2026 ff66ccff`。若实际引入上游代码，应一起保留相应上游声明。本文仅作源码对照，未移入实现。

- RiptermsGhost 的 `Include/MinHook.h` 自带 Tsuda Kageyu 的版权和源代码、二进制再分发条件。第三方头文件、静态库、内嵌 JAR、游戏资源和映射需分别核对来源。
- MujinaBaseV2 的 `jdk8u442-b06/LICENSE` 载有 GPL v2 文本，`apache-maven-3.9.9/LICENSE` 载有 Apache License 2.0。它们随工具链提供，不能用来推定 `InjectableJar` 或 C++ 项目的许可。也没有依据从 Mujina-Public 继承 MIT。

## 2. 源码路径约定

前三个仓库位于 `E:\personal\Temp\opencode\refs`。表中前缀加后文相对路径即为本地文件位置。AAC 以 `E:\AAC` 为根。行号取自本次阅读，代码变动时以符号定位。

| 前缀 | 相对目录 |
|---|---|
| `R/` | `RiptermsGhost/` |
| `M/` | `Mujina-Public/libMujina/` |
| `MJ/` | `Mujina-Public/libMujina/InjectableJar/InjectableJar/src/io/github/lefraudeur/` |
| `B/` | `MujinaBaseV2/` |
| `BC/` | `MujinaBaseV2/InjectableJar/InjectableJar-commons/src/main/java/io/github/lefraudeur/internal/patcher/` |
| `BP/` | `MujinaBaseV2/InjectableJar/InjectableJar-processor/src/main/java/io/github/lefraudeur/internal/` |
| `BJ/` | `MujinaBaseV2/InjectableJar/InjectableJar/src/main/java/io/github/lefraudeur/` |
| `A/` | `modules/aac-agent/src/main/java/dev/aac/agent/` |
| `G/` | `modules/aac-game/src/main/java/dev/aac/game/` |

## 3. 四条调用链

### AAC 现状

- `modules/aac-launcher/src/main/java/dev/aac/launcher/AacLauncher.java` 的 `attach` 通过 Attach API 调用 `loadAgent`。`A/AacAgent.java` 的 `premain` 和 `agentmain` 汇入 `install`，分别覆盖冷启动和热加载。`modules/aac-agent/build.gradle.kts` 声明允许重转换，将 ASM 9.11.1 重定位到 `dev.aac.agent.lib.asm`。
- `A/HookPlan.java` 描述 1.8.9 的 OBF、SRG、NAMED 和特定客户端目标。`AacAgent.buildSpecs` 合并目标，`A/GameTransformer.java` 的 `transform` 按内部类名取计划，`retransformLoaded` 处理已加载且可修改的类。`A/BytecodePatcher.java` 用 ASM9 访问器和 `COMPUTE_MAXS`，保留原有帧，为新分支手写帧。
- `A/HookSpec.java` 区分 `ENTRY` 与 `BEFORE_RETURN`。改写后的方法通过进程级属性取得 JDK 的 `BiConsumer` 或 `Function`。`A/Hooks.java` 也提供直接调用入口，但内联代码不会经过 `Hooks.dispatch`。这一区别决定了异常处理要在哪一层验证。
- `G/GameBootstrap.java` 的 `attachToAgent` 发布运行时。`G/GameRuntime.java` 的 `accept → onHook → onClientTick` 在首个 tick 触发 `G/CoreBridge.java` 的 `install`。它通过自身加载器创建适配器。`G/VanillaBridge.java` 和 `G/CbBridge.java` 再从游戏实例取得定义加载器，分别执行 `bindMinecraft` 和 `bind`。

### MujinaBaseV2

1. `B/src/main.cpp` 的 `DllMain → mainThread → app → mainFrame` 在原生工作线程上取得 JVM 环境。`B/src/jvmti/jvmti.cpp` 的 `find_loaded_class` 按签名查找已加载类，`get_class_ClassLoader` 取得游戏加载器。`jvmti` 析构时释放 JVMTI 环境。
2. `B/InjectableJar/memory-jar-classloader/src/main/java/io/github/lefraudeur/internal/MemoryJarClassLoader.java` 的 `findClass` 从内存 JAR 取字节，`loadClass` 对 ASM 优先用自带版本。`BJ/internal/EventClassLoader.java` 先委派给父加载器，找不到时回到 `loadClassNoDelegation`。`B/src/main.cpp` 中的 `c_classloader_trick` 会改动宿主父加载器关系，析构时尝试恢复，兼容风险较高。
3. 构建阶段由 `BP/EventHandlerProcessor.java` 生成补丁清单。运行时 `BJ/internal/patcher/PatcherHelper.java` 将清单解析成目标类集合。`B/src/mappings.hpp` 声明 JNI 绑定，`B/src/transformer/transformer.cpp` 负责 JVMTI 回调、向 Java 传递字节数组和接收结果。事件处理器是静态方法，运行时无需遍历模块列表。
4. `BJ/Main.java` 明确标注 `onLoad/onUnload` 从 C++ 线程调用，示例直接访问聊天界面。`BJ/TestClass.java` 的两个 `sendChatMessage` 重载分别展示入口和退出协议。实际游戏状态的读取和更新应遵循宿主线程约束。

### Mujina-Public

- `M/libMujina.cpp` 的 `libMain → jni_related` 创建 `JNI` 和 `LocalFrame`，以游戏加载器为父创建 `URLClassLoader`。`M/JarLoader/JarLoader.cpp` 的 `load_jar_from_archive` 解析类依赖，`ClassBytes::define` 先处理父类、接口，再定义当前类。构造和析构会切换、恢复系统加载器，批量变更线程上下文加载器的调用在这里已注释。
- `MJ/Main.java` 的 `init` 注册模块设置。`M/Transformer/Transformer.hpp` 的 `to_transform` 将八个类映射到 Java 补丁方法。`M/Transformer/Transformer.cpp` 的 `ClassFileLoadHook_callback` 跳过首次定义，按类名找到 `MJ/Patcher.java` 的接收并返回 `byte[]` 的静态方法。析构时停用回调、再次重转换并归还能力。
- `Patcher.patch_net_minecraft_client_MinecraftClient` 用 ASM9 和 `COMPUTE_FRAMES` 组织前后事件。`store_and_post_event` 通过反射创建和分发事件。`MJ/events/Event.java` 保存取消状态，`MJ/events/PreTickEvent.java` 的 `dispatch` 遍历启用模块，再处理按键。`Main.shutdown` 对 GUI 有空循环等待，退出路径可能因状态不变而停住。

### RiptermsGhost

- `R/main.cpp` 的 `DllMain` 调用 `R/Ripterms/Ripterms.cpp` 的 `Ripterms::init`。它依窗口标题选映射，用 MinHook 接入 LWJGL 的绘制调用。`detournglClear/detourglClear` 首次初始化 JNI、JVMTI、`JavaClassV2` 和 `Patcher`，后续 `mainLoop` 刷新缓存并调用 `Modules::runAll`。`R/Ripterms/GUI/GUI.cpp` 另有 `GUI::init/clean` 管理显示回调。
- `R/java/lang/ClassLoader/ClassLoader.cpp` 的 `loadJar` 解开嵌入的 `R/Ripterms/Patcher/ClassPatcherJar.h`，用 JNI 定义类。`R/Ripterms/Patcher/Patcher.cpp` 的 `ClassFileLoadHook` 按类对象分派到 Java 静态补丁方法，再把字节交回 JVMTI。`Patcher::init` 本轮重转换后停用事件，`clean` 再次请求重转换。
- `R/asm/src/main/java/io/github/lefraudeur/ClassPatcher.java` 的 `patchMethod` 在入口和六种正常返回指令处发出事件。原生端 `R/Ripterms/Event/Event.cpp` 的 `Event::dispatch` 遍历模块调用 `onEvent`。事件传输与绘制接口耦合，无法据此保证 tick 频率、线程归属或异常退出配对。

三个参考实现的上述入口均从原生库已载入进程的阶段开始。这里区分库内 JAR 加载器和外部进程注入器，未把外部注入工具归入这些源码的能力。

## 4. 按 AAC 收益排序的实现清单

排序依据是当前故障影响、覆盖的已有调用点和改动成本。表中给出可独立实现的设计和验证目标。MujinaBaseV2 条目均按未获源码移植许可处理。

| 顺位 | 参考文件和符号 | 解决的问题、需要避开的缺口 | AAC 对应文件与建议 |
|---|---|---|---|
| 1 | `BC/EntryMethodModifier.java` 的 `onMethodEnter`、`BC/ReturnThrowMethodModifier.java` 的 `onMethodExit` | 分开处理继续执行、提前返回、正常返回和显式抛出。处理器本身失败仍需另行隔离。 | `A/BytecodePatcher.java` 的 `emit/emitAccept/emitDecision`、`A/Hooks.java`。补齐普通通知失败时保留原控制流的测试，尤其是有返回值的方法。 |
| 2 | `B/src/transformer/transformer.cpp` 的 `transformer::init/shutdown`、`M/Transformer/Transformer.cpp` 的 `~Transformer` | 注册、重转换、停止和资源释放有明确边界。两者都不能证明中途失败能完整恢复。 | `A/AacAgent.java` 的 `install`、`A/GameTransformer.java` 的 `retransformLoaded`、`G/GameBootstrap.java`。将准备、启用、提交和失败清理分开，允许可控重试。 |
| 3 | `BP/EventHandler.java`、`BP/EventHandlerProcessor.java` 的 `checkAnnotationValidity/processRound/writePatcherClass` | 构建时发现错误签名，统一映射类名、方法名和描述符。 | `A/HookPlan.java`、`A/HookSpec.java`、`A/AacAgent.java` 的 `buildSpecs` 和 `modules/aac-mapping/src/main/java/dev/aac/mapping/MappingTable.java`。先增加离线计划检查，保留手写映射例外。 |
| 4 | `BC/MethodModifier.java` 的 `getMinAvailableIndex/pushParametersAndCallEventHandler`、`MJ/Patcher.java` 的 `MethodBasicInfoClassVisitor.getMaxLocals` | 区分参数个数、槽宽和整个方法的局部变量上界。 | `A/HookSpec.java` 的 `objectArgs`、`A/BytecodePatcher.java` 的 `visitMethod/emitAccept`。第一步只校验单个引用槽，新增临时变量时再引入统一分配器。 |
| 5 | `BJ/internal/patcher/PatcherHelper.java` 的 `init/getClassModifier`、`B/src/jvmti/jvmti.cpp` 的 `find_loaded_class` | 已解析目标可以按 `Class<?>` 区分，按名字做首次查找仍可能选错加载器。 | `A/GameTransformer.java` 的 `loadedTargets/transform`、`G/CoreBridge.java` 的 `install`。限定目标加载器并验证同名异类，冷启动保留延迟识别。 |
| 6 | `BC/ClassModifier.java` 的 `patch`、`MJ/Patcher.java` 的 `MethodClassTransformer.visitMethod` | 前者按静态性和签名串联访问器，后者命中一个分支即返回。多个修改命中同一方法时顺序会影响行为。 | `A/AacAgent.java` 的 `add`、`A/HookPlan.java` 的 `worldRender1889`。定义通知、决策、返回顺序。去重考虑插入点和参数槽，冲突时报告两条来源。 |
| 7 | `R/Ripterms/JavaClass/JavaClassV2.cpp` 的 `init/getJClass/findClass/JClass::clear` | 预解析成员并管理类引用。按逻辑名存成员 ID 会丢失区分重载所需的信息。 | `G/VanillaBridge.java` 的 `bindMinecraft/findMethod`、`G/CbBridge.java` 的 `bind/bindActions`。启动时核对声明类、描述符、静态性，按能力报告缺失项。 |
| 8 | `M/JNI/JNI.cpp` 的 `JNI::~JNI/LocalFrame::~LocalFrame`、`B/src/meta_jni.hpp` 的 `set_thread_env/frame` | 区分线程私有环境、借用的回调环境及持有资源的生命周期。 | `G/GameRuntime.java`、`G/CoreBridge.java`、`G/StatsThread.java`。写明每种回调允许访问的状态和停止条件，避免工作线程持有过期游戏对象。 |
| 9 | `MJ/events/PreTickEvent.java` 的 `dispatch`、`R/Ripterms/Event/Event.cpp` 的 `dispatch`、`R/asm/src/main/java/io/github/lefraudeur/ClassPatcher.java` 的 `patchMethod` | 对照事件的产生、订阅、取消和退出时机，区分每个正常返回与最后一条返回指令。 | `A/Hooks.java`、`G/GameRuntime.java` 的 `onHook`、`G/CoreBridge.java` 的 `Adapter`。对每个事件验证从补丁到最终消费者的完整路径。 |
| 10 | `BC/LDCConstantModifier.java` 的 `visitLdcInsn`、`R/asm/src/main/java/io/github/lefraudeur/ClassPatcher.java` 的 `patchEntityRenderer`、`M/ClassFileParser/ClassFileParser.cpp` 的 `get_cp_strings` | 指令改写、运行时替换和常量池读取分别作用于不同层次。 | `A/BytecodePatcher.java` 的 `isPatched`。先解决同名字符串导致整类跳过的误判，现有事件无需通用常量替换器。 |
| 11 | `R/Ripterms/Patcher/Patcher.cpp` 的 `init/clean`、`M/StringCleaner/StringCleaner.cpp` 的 `clean_classfiles` | 区分真实宿主副作用、清理意图和未启用代码。 | `docs/ANTI_DETECTION.md`、`docs/ANTI_DETECTION_AUDIT.md`、`A/AgentLog.java`。记录可观察行为、数据归属和关闭后的残留，避免篡改宿主共享状态。 |

## 5. MujinaBaseV2 的补丁协议与边界

### 从注解到目标类

- `BP/EventHandler.java` 只保留到源码阶段。`EventHandlerProcessor.init` 读 Tiny v2 映射、源和目标命名空间。`processRound` 跳过非静态处理器并给出警告，`getExpectedDescriptor` 推导期望签名。签名不符会抛错。目标为实例方法时，处理器参数中还要有接收者。
- `processRound` 在映射后构造 `MethodModifierInfo`，按目标类聚合。`writePatcherClass` 在处理结束时生成 `io.github.lefraudeur.internal.patcher.Patcher.classModifiers`。因此在源码目录里定位生成逻辑应看处理器，手写入口是 `BJ/internal/patcher/PatcherHelper.java`。Public 版的 `MJ/Patcher.java` 则是手写的另一个类。
- `PatcherHelper.init` 只要有一个目标类未找到就返回 `false`。这对多套互斥命名空间不合适。AAC 应按实际环境区分必选和可选目标，报告哪套映射缺失，允许其他命名空间没有命中。对描述符的校验可用 ASM 类型信息完成，避免像 `getExpectedDescriptor` 那样在处理器加载器中调用 `Class.forName` 解析游戏类。
- `BC/ClassModifier.java:25–51` 在方法名、描述符、`ACC_STATIC` 都相符时依次包装访问器，读取时跳过帧并重算。外层访问器先收到原事件，内层还可能收到外层新发出的指令。需要测试多处理器顺序以及新产生的返回指令是否触发其他处理器。

### 三种方法修改器

| 类型 | 源码实际行为 | 边界和反例 |
|---|---|---|
| `BC/EntryMethodModifier.java:26–65` | `AdviceAdapter.onMethodEnter` 创建 `Canceler`，依次传入取消对象、可选接收者和参数。取消时按目标返回类型返回处理器结果，继续时由 `popReturnValueBasedOnReturnType` 丢弃结果。 | `void` 无结果，`long/double` 要用 `POP2`。`USE_REFLECTION` 为假，`reflectionImplementation` 为空。构造器的初始化时机与提前返回是否合法需要分别约束。 |
| `BC/ReturnThrowMethodModifier.java:27–90` | 正常返回时处理器接收原返回值（如有）、`Thrower`、可选接收者和参数，处理器结果成为返回值。遇到 `ATHROW` 则保存异常，按目标返回类型补默认值，调用后丢弃结果，再取回 `thrown`。 | 默认值分支漏了 `VOID`。若 `void` 方法中有显式 `ATHROW`，访问该指令时会进入 `default` 抛出异常。被调用方法抛出并直接逸出的异常可能没有本地 `ATHROW`。本地 `ATHROW` 也可能被本方法捕获。 |
| `BC/LDCConstantModifier.java:31–119` | 先发出原 `LDC`，再把支持的值交给 `Object → Object` 处理器。数值装箱后拆箱，类型常量和句柄按对应引用类型强转。 | `String` 进入处理器后没有恢复到 `String` 的强转，紧接着需要字符串类型的指令可能无法通过验证。`Long/Double` 临时槽只递增 1。`ConstantDynamic` 不在支持列表里，立即数指令也不会经过此回调。 |

`BC/MethodModifier.java:75–156` 对宽参数及已经访问到的 `LSTORE/DSTORE` 会多计一槽。但 `AvailableIndexMethodVisitor` 只看已访问的存储，不能证明还没访问到的分支中没有活跃局部变量。`availableVarIndex` 又是修改器实例的可变字段，重用同一清单时可能跨转换累积。AAC 若扩展，应让每次方法访问独占临时槽状态。

### JVMTI 与线程

`B/src/transformer/transformer.cpp:6–72,75–150` 的 `ClassFileLoadHook_callback` 在回调线程登记 JNI 环境，用局部引用帧包住本次工作，按 `class_being_redefined` 查找修改器。Java 返回字节后由 JVMTI 分配输出缓冲。`retransform_classes` 检查批量重转换状态。`shutdown` 先停事件、清回调，再请求重转换、释放全局引用并归还能力。

这条链有三个失败窗口。`Allocate` 的结果在复制前没有检查。`init` 创建全局引用后有多处直接返回，`mainFrame` 初始化失败即退出，未走正常 `shutdown`。`shutdown` 也没有把恢复失败传回调用者。AAC 可借鉴的是每步记录资源归属和结果，成功触发重转换也不应等同于每个补丁都已命中。

## 6. 常量池、原生引用与反检测审计

### 三种容易混淆的常量操作

1. **RiptermsGhost 改写的是指令。** `R/asm/src/main/java/io/github/lefraudeur/ClassPatcher.java:8–78` 的 `patchEntityRenderer` 与 `patchEntityRenderer1_16_5` 在选中的方法内匹配 `Double` 类型的 `LDC`，命中时发出替代指令，其余值照常转发。这里方法筛选仅比较名称，同值出现多次也会多次命中。由 `ClassWriter` 写出新类文件。本次未在该镜像的项目源码中找到按常量池索引原位编辑的独立实现。
2. **MujinaBaseV2 让处理器在运行时接收常量。** `LDCConstantModifier` 保留原加载指令，额外调用处理器。Public 版 `MJ/Patcher.java:681–696` 的 `MethodConstantModifier` 则先比较值再决定是否发出原指令。这些操作只影响选中的使用点，不应推断同一常量池项的其他引用也会改变。
3. **Mujina-Public 有原生常量池读取器。** `M/ClassFileParser/ClassFileParser.cpp` 的 `get_cp_strings/get_cp_bytes` 读取 UTF-8 项或原始区间。`JarLoader` 实际使用类名、父类与接口信息。`get_cp_strings` 和 `ClassFile::Part1::get_cp_info_at` 中的 `Long/Double` 分支移动字节指针，却未额外跳过一个逻辑索引，后续定位有偏移风险。常量池双索引与局部变量双槽是两套独立规则。

AAC 的 `BytecodePatcher.isPatched` 在全类字节里搜索属性键。只要无关业务字符串里出现同一段文本，或某个方法已有旧补丁，整个类都可能被跳过。建议将字节搜索仅作预筛，按方法和插入点确认实际分发指令，区分完全命中、部分命中和冲突。遇到冲突应报告并保持输入不变。测试要包含普通字符串碰撞、重复改写和同一类新增第二个目标方法。

### JNI 引用和宿主副作用

- `R/Ripterms/JavaClass/JavaClassV2.cpp:134–145,255–276,291–313,352–356` 中，`getJClass` 按 `JNIEnv*` 与类路径缓存，`findClass` 枚举已加载类并释放局部引用及 JVMTI 缓冲。`JClass` 将类转为全局引用，`clear` 负责释放。同名类由不同加载器定义时，循环会保留最后匹配者。线程环境也不能充当类加载器身份。
- `R/java/lang/ClassLoader/ClassLoader.cpp` 的 `loadJar` 未使用 `defineClass` 的布尔返回值。`R/Ripterms/Patcher/Patcher.cpp` 部分路径在 JNI 静态调用后直接读取返回数组长度。单个类定义或回调失败可能被延后暴露。`R/Ripterms/Ripterms.cpp` 的全局 `p_env` 与异步清理也不能作为线程安全范例。
- **隐藏特征的证据限于可观察副作用。** `R/Ripterms/Patcher/Patcher.cpp` 的 `init/clean` 会替换和恢复第三方日志库的共享静态对象，`R/Ripterms/Event/Event.cpp` 的 `cancel` 依赖同一份状态。源码注释说明了隐藏意图，无法证明有效性。共享对象的语义、并发访问和异常退出后的恢复均有风险，AAC 不应沿用。
- `M/libMujina.cpp:116` 的清理调用已注释，`M/StringCleaner/StringCleaner.cpp:20–36` 的 `clean_classfiles` 构造列表后直接返回。把它记成已运行的清理机制会误导审计。强制 GC 也不能证明所有类、回调或外部引用都已释放。
- 对照 `docs/ANTI_DETECTION.md` 和 `docs/ANTI_DETECTION_AUDIT.md`，AAC 应把加载器隔离、日志开关、运行时属性和线程寿命分别验收。`G/StatsThread.java` 直接向标准输出写统计，`A/AgentLog.java` 管理文件日志。两者是不同输出路径。审计应保留故障可追溯性，记录进程级状态由谁创建、何时撤销、失败时如何告知用户。

## 7. AAC 的优先改进与验收

### P0　保证宿主行为与安装状态一致

**普通通知要单独验证。** `A/BytecodePatcher.java` 中，`emitDecision` 对取消回调设有异常处理，`emitOptionalNotification` 也检查可选监听器类型。普通 `emit → emitAccept` 会直接强转并调用 `accept`。若属性缺失、类型错误或回调抛错，异常可能进入宿主。`Hooks.detach` 会移除运行时属性，直接测试 `Hooks.dispatch` 无法覆盖这个场景。

建议只隔离插入的通知代码，原方法的异常仍由原控制流处理。返回点尤其不能直接套用入口处的空栈帧。异常处理器接管时操作数栈只留下异常对象，需保证原返回值已安全保存，并按原类型恢复。用正常、缺失、错误类型和抛错四种监听器跑同一测试类，核对方法体执行次数、原返回值和原异常对象身份。

**安装需要明确的完成条件。** `A/AacAgent.java:124–157` 在准备工作前写入 `installed = true`，注册已激活的 transformer 后才发布运行时。显式重转换前已发布，但并发首次加载可能落在二者之间。`GameTransformer.retransformLoaded` 捕获批量失败后仅记日志，外层仍可能记录安装完成。

建议先发布安全的分发入口，确认重转换能力，再激活计划。区分等待类加载、已生效、部分失败和安装失败。失败时撤销本次注册，按所有权恢复属性，保留已改写方法仍可安全调用的入口。对无法撤销的 bootstrap 搜索路径追加要如实记录。用模拟的 `Instrumentation` 覆盖注册失败、批量失败、无已加载目标和第二次安装。

**首个 tick 失败后可能无法重试。** `G/GameRuntime.java` 在调用 `CoreBridge.install` 前置位 `started`，`G/CoreBridge.java` 也在反射绑定前置位 `installed`。两个适配器的 `install` 都会自行捕获错误。建议由适配器明确报告绑定结果，区分核心字段缺失和非必需功能未就绪。仅对可恢复错误限次重试，不能重复启动已经运行的模块。

### P1　收紧字节码契约

- **参数槽。** `HookSpec.objectArgs` 是数组，`emitAccept` 只读取首项并使用 `ALOAD`。对于实例方法 `(JDLjava/lang/Object;)V`，接收者占槽 0，`long` 占 1–2，`double` 占 3–4，对象在 5。静态版本的对象在 4。现有 `doRenderEntity` 的实体在宽参数之前，槽 1 合理。风险在新增目标或通配符匹配时。按静态性和描述符计算槽位，拒绝基本类型、宽值第二槽和未支持的多参数配置。
- **方法边界。** `BytecodePatcher.patch` 匹配名称和描述符，允许 `*`，在访问方法时就置 `changed`。建议仅在实际发出改写后计数，跳过抽象与原生方法，单独审查桥接和合成方法。`AacAgent.add` 的去重条件目前只比较方法、描述符和事件名，同名事件的不同插入点或槽位可能被合并。
- **构造器。** 当前 `visitCode` 会立刻发出入口通知。建议默认拒绝 `<init>` 和 `<clinit>`。若将来确有构造器观察需求，仅在接收者初始化完成后通知，禁止提前取消。覆盖 `this(...)` 委托、`super(...)` 参数中先构造其他对象和父构造器抛错，避免把第一条任意构造调用误认成当前对象初始化。
- **控制流与帧。** `BEFORE_RETURN` 覆盖六种正常返回，未承诺异常退出。Public 的 `MethodClassTransformer` 按指令顺序计数，`atTail` 只命中最后一条返回，早退可能遗漏。若需要成对清理，先定义正常返回、显式抛出、内部捕获、隐式异常和取消分别触发几次。保留 AAC 现有帧策略时应对新增分支逐一做类加载验证。直接改用 `COMPUTE_FRAMES` 还会引入解析宿主类层次的加载器问题。

### P2　核对事件消费者与加载器寿命

- `HookPlan.worldRender1889` 已安排 `renderEntity` 和 `renderEntityReturn`，`Hooks` 也有对应直接入口。本次读取的 `GameRuntime.onHook` 在这对事件中只处理了实体入口。若返回通知要驱动适配器，应核对最终消费和回调次数。若只对外部订阅者开放，则明确记录范围，不能从字节码测试推断游戏侧已处理。
- `HookPlan.network1889` 的接收目标是 `handleChat`，覆盖范围限于该消息处理方法。可选回调按调用线程执行。应区分可同步读取的数据与需交回主线程的状态变更。`GameRuntime` 的 `volatile` 计数器做自增时不保证多线程原子性，先验证线程归属，再决定是否需要并发计数。
- `GameTransformer.loadedTargets` 和 `transform` 用类名匹配，加载器目前主要用于日志。用两个隔离加载器定义同名测试类，验证只选择有效目标。`CoreBridge` 的静态 `Class<?> → Method` 缓存需随适配器生命周期释放，可评估 `ClassValue`。`VanillaBridge` 与 `CbBridge` 继续以真实游戏对象的加载器解析宿主类型，避免改写宿主加载器关系。

## 8. 测试落点与不适用项

| 已有测试文件 | 值得补充的断言 |
|---|---|
| `modules/aac-agent/src/test/java/dev/aac/agent/AgentCoreTest.java` | 在 `packetEntryUsesItsOwnOptionalConsumer`、`pairedEntityHooksPreserveBothBooleanReturnPaths` 基础上，覆盖普通通知异常、宽返回值、错误槽位、构造器拒绝和多出口。 |
| `modules/aac-agent/src/test/java/dev/aac/agent/InlineDispatchIsolationTest.java` | 沿用无父加载器的测试类，加入同名异类和无关字符串碰撞。验证输入字节不变、重复应用不叠加、原方法结果不变。 |
| `modules/aac-game/src/test/java/dev/aac/game/HookPipelineTest.java` | 将测试延伸到 `GameRuntime.onHook` 和真实适配器接口，覆盖首次安装失败、恢复和关闭后重入。 |
| `modules/aac-game/src/test/java/dev/aac/game/CbBridgeWorldBindingTest.java`、`modules/aac-game/src/test/java/dev/aac/game/CbBridgeTargetBindingTest.java` | 同名重载、缺失字段和加载器更换后，旧反射句柄不能继续操作新实例。 |

**版本和平台限制**

- RiptermsGhost 的 `Ripterms::init` 依赖 Windows、窗口标题与不同 LWJGL 导出。部分 1.17.1、1.18.2 标题复用 1.16.5 分支，不能据此认定成员签名兼容。`R/asm/pom.xml` 依赖 ASM 9.5，部分访问器传入 `ASM5`。依赖版本与访问器 API 级别需要分别核对。
- Mujina-Public 的根 `README.md` 以 Fabric 1.20.4 为默认目标。`M/mappings.hpp`、`MJ/Patcher.java` 使用该项目的运行时名称，`M/libMujina.cpp` 含 Windows 与 Linux/X11 分支。Java 代码使用箭头式 switch 和模式变量，不可直接作为 AAC 的 Java 8 源码编译。
- MujinaBaseV2 的 `B/InjectableJar/pom.xml` 声明 Minecraft 1.7.10、ASM 9.9 和对应 Tiny 映射。根 README 声明只支持 Windows。`B/src/main.cpp` 虽有 Linux 条件分支，未验证可构建或运行。项目源码授权仍待确认。
- AAC 的 `build.gradle.kts` 使用 JDK 21 工具链并配置 Java 8 发布目标。优先保留现有 Java agent、映射模块和接口分层。原生绘制回调、全局替换系统加载器、依赖强制 GC 的卸载及未经授权的源码移植均不纳入建议。
