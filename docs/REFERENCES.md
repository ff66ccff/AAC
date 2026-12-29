# 参考项目

本文记录 AAC 对本地参考仓库的阅读结果。URL、许可证和目录信息以本地克隆内容为准；“设计对照”不等于代码复制或已经完成的移植。

## 参考项目清单

| 项目 | 原始 URL | 镜像/本次克隆远端 URL | 语言与用途 | 许可证 | 克隆本地路径 |
| --- | --- | --- | --- | --- | --- |
| RiptermsGhost | <https://github.com/Lefraudeur/RiptermsGhost> | <https://github.com/66hh/RiptermsGhost> | C++ 为主，配合 JNI/JVMTI、Java ASM 和 Minecraft 类封装；面向 Windows 的可注入 Minecraft 客户端示例。 | MIT（仓库根目录 `LICENSE`），版权行署名 Lefraudeur，2023。 | `E:\personal\Temp\opencode\refs\RiptermsGhost` |
| Mujina-Public | <https://github.com/Lefraudeur/Mujina-Public> | <https://github.com/Lefraudeur/Mujina-Public>（未发现单独镜像） | C++/CMake 为主；将 Java 客户端打包进原生 DLL 或共享库，通过 JNI 加载，并提供类文件解析、转换和示例模块。 | MIT（`LICENSE.txt`；版权字段仍是模板占位符）。 | `E:\personal\Temp\opencode\refs\Mujina-Public` |
| MujinaBaseV2 | <https://github.com/Lefraudeur/MujinaBaseV2> | <https://github.com/Lefraudeur/MujinaBaseV2>（未发现单独镜像） | C++/CMake、Maven/Java 8；Windows-only 的 Minecraft 1.7.10 可注入 Java 客户端基础，支持事件式方法改写和 vanilla/Forge/Lunar 映射。 | 仓库根目录未发现项目级 `LICENSE`、`LICENSE.txt` 或 `COPYING`；随附 Maven/JDK/CMake 文件的许可证不能当作本项目许可证。 | `E:\personal\Temp\opencode\refs\MujinaBaseV2` |
| DarkClient | <https://github.com/TheDarkSword/DarkClient> | <https://github.com/TheDarkSword/DarkClient>（未发现单独镜像） | Rust workspace；包含 injector、agent-loader、JNI 客户端、协议、模块系统、按版本生成的 Minecraft bindings，支持 Windows/Linux。 | GNU GPL v3（仓库根目录 `LICENSE`）。`vendor/ilhook` 另有自己的上游许可证，使用时必须单独核对。 | `E:\personal\Temp\opencode\refs\DarkClient` |
| OpenCommunity | <https://github.com/TesseractLiberty/OpenCommunity> | <https://github.com/TesseractLiberty/OpenCommunity>（未发现单独镜像） | C++20/Visual Studio；Windows x64 的 JNI/JVMTI 注入框架，拆分 launcher、runtime、shared，提供映射、模块管理和覆盖层。 | MIT（仓库根目录 `LICENSE`，版权行署名 OpenCommunity contributors，2026）。 | `E:\personal\Temp\opencode\refs\OpenCommunity` |

## AAC 与参考项目的关系

### RiptermsGhost

本地 README 明确描述了 JNI/JVMTI 注入、Java ASM 字节码编辑、模块和自毁流程；关键目录包括 `Ripterms/`、`asm/`、`java/`、`net/` 和 `Include/`。

- **已确认的代码借鉴：** 未在 AAC 源码、README 或现有文档中找到直接复制、改名移植或来源声明，因此不能声称 AAC 复制了其代码。
- **设计对照：** JNI/JVMTI 注入、原生层与 Java 字节码层协作，以及按游戏类和方法改写的思路，可作为 AAC agent/transformer 的背景对照；AAC 自己采用 Java agent 和 ASM，具体实现应以 AAC 的 `modules/aac-agent/` 为准。
- **状态：** 原生注入部分不适用于 AAC；字节码变换的通用思路为评估中，未建立代码依赖。

### Mujina-Public

本地 README 将其定位为跨平台可注入基础，`libMujina/` 下可见 JNI、JarLoader、ClassFileParser、Transformer 和 InjectableJar 等部分，构建产物由 C++ 承载 Java 代码。

- **已确认的代码借鉴：** 未确认 AAC 直接复制其 C++、JNI 或类文件解析代码。
- **设计对照：** Java 功能层与注入/加载层分离、通过转换器让游戏方法调用客户端逻辑、以及把映射和示例模块作为基础设施管理，适合用于 AAC 的模块、映射和 agent 边界设计。
- **状态：** 这些内容仅作设计对照；AAC 的纯 Java agent 方案与其原生加载流程不同，具体移植列为评估中。

### MujinaBaseV2

本地 README 描述了 `src/transformer/`、`src/jvmti/` 和 `InjectableJar/` 组成的 Windows 注入基础，并以 `@EventHandler`、目标类、方法名和 JVM 描述符定义入口、返回/抛出和常量加载事件。

- **已确认的代码借鉴：** 未确认 AAC 复制其事件处理器、注解处理器、C++ JVMTI 封装或 Maven 工程代码。
- **设计对照：** “按目标类、方法名和描述符选择插入点”的契约，与 AAC 现有 `HookSpec`、`HookPlan`、`GameTransformer` 和 `BytecodePatcher` 的职责划分相近；这只能说明设计可比，不能证明代码来源。
- **状态：** 事件类型和校验规则仍应按 AAC 的 Java agent 约束重新设计；直接采用其实现列为计划借鉴，前提是先完成许可证和版本核查。

### DarkClient

本地 README 和目录将项目拆为 `protocol/`、`injector/`、`agent-loader/`、`client/`、`mc-runtime/`、`mc-bindings/`、`mc-data/` 等部分，重点是 Rust、JNI、动态库注入、模块系统和多版本生成绑定。

- **已确认的代码借鉴：** 未确认 AAC 复制 Rust crate、协议、绑定生成器或 `vendor/ilhook` 代码。
- **设计对照：** injector/agent/runtime 分层、模块生命周期、持久化设置、版本适配数据与运行时桥接的边界，可用于检查 AAC 的 launcher、agent、core、game 和 mapping 模块是否保持清晰职责。
- **状态：** 分层与版本适配的文档经验为评估中；Rust 实现、JNI 线程模型、动态库加载和 GPLv3 代码不能直接并入 AAC。

### OpenCommunity

本地 README 将项目拆为 `runtime/`、`launcher/`、`shared/` 和 `deps/`，说明了 C++20、JNI/JVMTI、进程注入、映射、模块注册、配置选项与覆盖层的组织方式，主要面向 Windows 1.8.x 客户端组合。

- **已确认的代码借鉴：** 未确认 AAC 复制其 C++ 头文件、注入器、ModuleManager、映射器或 ImGui 代码。
- **设计对照：** launcher/runtime/shared 的边界、集中式模块注册、模块选项与配置同步、以及按客户端维护映射的方式，可作为 AAC launcher/agent/core/mapping 设计的检查清单。
- **状态：** 仅作结构和接口设计对照；C++/JVMTI/Windows 实现不直接适用于 AAC，具体复用列为评估中。

## 未采用或不能直接使用的内容

1. **语言和运行时边界不同。** RiptermsGhost、Mujina-Public、MujinaBaseV2 和 OpenCommunity 主要依赖 C++、JNI/JVMTI、DLL 注入或原生钩子；DarkClient 依赖 Rust、动态库和 JNI。AAC 的运行主体是纯 Java agent，使用 `premain/agentmain`、Java Attach API、`java.lang.instrument.ClassFileTransformer` 和 ASM。原生注入器、JVMTI 回调、C++/Rust ABI、线程和生命周期代码不能直接作为 AAC 实现。

2. **游戏版本不同。** 参考项目覆盖 1.7.10、1.8.x、1.20.4 和 26.x 等不同版本；AAC 当前文档和映射重点是 Minecraft 1.8.9 及其 Forge、Vanilla/OptiFine、Lunar、CheatBreaker 适配。类名、方法描述符、类加载器、渲染路径和映射格式的差异，要求重新验证，不能按目录或类名直接移植。

3. **平台和构建链不同。** 多个参考项目依赖 Visual Studio、CMake、Maven、Cargo、Windows DLL 或 Linux so；AAC 使用 Gradle 多模块 Java 构建。参考项目的构建脚本、预编译库、JNI 头文件和平台工具不应加入 AAC 的 Java agent 产物。

4. **许可证和来源要求不同。** MIT 项目允许在满足许可证条件的前提下使用，但仍须保留版权和许可证声明并记录来源；DarkClient 的 GPLv3 具有 copyleft 要求，不能把其代码直接混入 AAC 而不先完成兼容性和分发方式审查；MujinaBaseV2 没有发现项目级许可证，不能把未授权代码当作可复用代码。参考仓库中随附的第三方依赖还要按各自许可证单独处理。

## 合规说明

- 目前 AAC 只把这些仓库作为设计和实现对照，未将其源码、预编译库、JNI 头文件或资源复制进 AAC。
- 若后续确需采用代码，先记录具体仓库、文件路径、版本或提交标识、原作者和许可证，再决定是重新实现、局部改写还是引入依赖。
- 任何实际采用的 MIT 代码都要保留原版权和许可证文本；GPLv3 代码要先完成许可证兼容性审查并履行对应的源代码和许可证义务；没有明确许可证的代码默认不复制。
- AAC 自己的许可证和现有第三方依赖声明仍以仓库根目录 `LICENSE`、构建文件和发布材料为准。参考项目的许可证不会自动替代 AAC 的许可证。
- 参考仓库不构成 AAC 的运行时依赖。设计相似、目录相似或功能名称相同，均不能单独证明存在代码复制。

## 给后续开发者的使用建议

实现或扩展功能前，先阅读对应参考仓库的 README、许可证和关键目录，再回到 AAC 的现有边界：

1. 做 **agent 注入、类转换或 hook** 时，先读 MujinaBaseV2 的事件/描述符说明、Mujina-Public 的 Transformer/JarLoader、RiptermsGhost 的 ASM/JNI 组织，再实现或修改 `modules/aac-agent/` 的 `HookPlan`、`HookSpec`、`GameTransformer` 和 `BytecodePatcher`。所有目标都要用 AAC 的 1.8.9 类名、描述符和类加载器重新验证。
2. 做 **launcher 和 attach** 时，先读 OpenCommunity 的 launcher/runtime 边界、DarkClient 的 protocol/injector/agent-loader 分层，再修改 `modules/aac-launcher/` 或 agent 启动流程；不要引入原生 DLL、Rust crate 或 JVMTI 注入链。
3. 做 **模块、设置、配置和 GUI** 时，先读 DarkClient 的 client/module/config 组织和 OpenCommunity 的 Module/ModuleOption/ModuleManager 说明，再使用 AAC 的 `modules/aac-core/`、`modules/aac-game/`、profiles、HUD 和 ClickGUI 模型。先确认状态、设置、生命周期和渲染数据属于哪个 AAC 模块。
4. 做 **版本适配和映射** 时，先读 MujinaBaseV2 的重映射流程、DarkClient 的版本数据/绑定生成方式以及 OpenCommunity 的客户端映射表，再更新 `mapping/`、`modules/aac-mapping/` 和对应 bridge；不要把其他版本的类名、字段名或描述符直接带入 1.8.9。
5. 做 **许可证相关改动** 时，先核对该文件的上游许可证和第三方依赖声明；没有明确许可证或来源记录的代码只允许作为行为和架构参考，重新实现后再提交。

报告行数：86。

