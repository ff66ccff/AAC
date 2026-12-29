# 参考项目

本文汇总五个参考项目的本地审计记录，并列出 AAC 1.8.9 源码中可以核对的设计。设计相似本身不能证明代码来源。文中的实现状态来自静态核对，客户端运行结果需另行验证。

## 本地审计与专题文档

| 文档 | 内容摘要 |
| --- | --- |
| [RiptermsGhost、Mujina-Public 与 MujinaBaseV2 源码对照](refs/RIPTERMS_MUJINA.md) | 追踪三个项目从加载到事件分发的调用链，重点比较 MujinaBaseV2 的补丁清单、方法签名校验和不同退出路径。 |
| [DarkClient 与 OpenCommunity 源码对照](refs/DARK_OPENCOMMUNITY.md) | 比较加载器与运行时的分工、Netty 双向处理器和渲染状态管理，并列出 AAC 的适配风险与测试建议。 |
| [反检测技术清单与工程风险](refs/ANTI_DETECTION_TECHNIQUES.md) | 按项目列出源码可确认的行为、许可依据和工程风险，区分已启用的逻辑、注释中的意图与待验证的效果。 |
| [AAC 反检测审计](ANTI_DETECTION_AUDIT.md) | 沿 AAC 调用链复查安装状态、共享属性、日志隐私和渲染状态恢复，按风险列出验收条件。 |
| [网络 Hook](NETWORK_HOOKS.md) | 核对单参数发包和入站聊天的三套映射，说明通知的触发时机及同一聊天包可能被重复计数的原因。 |
| [渲染 Hook](RENDER_HOOKS.md) | 对照 HUD、方块和实体的渲染入口，说明方块取消条件与实体正常返回时的通知顺序。 |

## 参考项目清单

2026-12-29 核对了 `E:\personal\Temp\opencode\refs\` 下的五个本地副本。下表的链接与各自的 `origin` 地址一致，目录名与仓库名相同。

| 本地副本对应的仓库 | 语言与对照重点 | 本地许可记录 |
| --- | --- | --- |
| [66hh/RiptermsGhost](https://github.com/66hh/RiptermsGhost)（镜像） | C++、Java ASM，方法入口和返回事件 | `LICENSE` 为 MIT，署名 Lefraudeur（2023）。 |
| [Lefraudeur/Mujina-Public](https://github.com/Lefraudeur/Mujina-Public) | C++、Java，类转换与事件分发 | `LICENSE.txt` 为 MIT，版权行仍有 `[year] [fullname]` 占位符。 |
| [Lefraudeur/MujinaBaseV2](https://github.com/Lefraudeur/MujinaBaseV2) | C++、Java 8，1.7.10 的注解处理器和补丁清单 | 未找到项目级许可证，随附工具链的许可仅适用于相应工具。 |
| [TheDarkSword/DarkClient](https://github.com/TheDarkSword/DarkClient) | Rust、Java，Netty 处理器与渲染状态管理 | 根目录 `LICENSE` 为 GPL v3，`vendor/ilhook` 另有许可。 |
| [TesseractLiberty/OpenCommunity](https://github.com/TesseractLiberty/OpenCommunity) | C++20，启动器与运行时分工、映射和渲染 | `LICENSE` 为 MIT，署名 OpenCommunity contributors（2026）。 |

RiptermsGhost 的 README 仍指向原仓库 `Lefraudeur/RiptermsGhost`。核对时该页面返回 HTTP 404，表中链接指向本次实际审阅的镜像，版权署名沿用原许可文件。

## AAC 已采用的设计与参考依据

各文档记录的开发阶段不同。网络和渲染文档中仍有早期接入方案，下面按当前源码区分已接入的回调和仍待验证的行为。

### 方法补丁与事件分发

MujinaBaseV2 的 patcher 由 `EventHandlerProcessor` 在构建时校验处理器签名并生成按类分组的清单，运行时由 `PatcherHelper` 查找目标类。AAC 也按类组织补丁，具体分工如下。

1. [HookPlan](../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java) 列出不同命名空间的目标，[HookSpec](../modules/aac-agent/src/main/java/dev/aac/agent/HookSpec.java) 记录类名、方法名、JVM 描述符、插入点和参数槽位。
2. [AacAgent.buildSpecs](../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java) 在运行时按类汇总规则，[GameTransformer](../modules/aac-agent/src/main/java/dev/aac/agent/GameTransformer.java) 取出当前类的规则并交给 [BytecodePatcher](../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java) 用 ASM 改写匹配的方法。
3. `ENTRY` 在方法入口触发，`BEFORE_RETURN` 覆盖每个正常返回点，包括提前返回。可对照 RiptermsGhost 的 `ClassPatcher.patchMethod` 和 Mujina-Public 的 `Patcher.java`，比较多条返回路径上的事件次数。

AAC 的返回通知不覆盖异常退出。MujinaBaseV2 对显式 `ATHROW` 的处理和构建期签名校验仍属对照项。

### DarkClient 网络处理器

DarkClient 的 `client/java/DarkChannelHandler.java` 分别在 `write` 和 `channelRead` 处理出站与入站消息，回调失败时保留原对象。AAC 借鉴了按方向分发和监听器异常时继续执行原方法的设计。

- `HookPlan.network1889` 在单参数 `NetworkManager.sendPacket(Packet)` 入口发出 `packetSend`，在 `NetHandlerPlayClient.handleChat(S02PacketChat)` 入口发出 `packetReceive`。入站只覆盖聊天处理，统计值表示方法进入次数。
- [CoreBridge.install](../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java) 在非 CheatBreaker 环境用 `putIfAbsent` 注册两个可选监听器，保留已有监听器。`BytecodePatcher.emitOptionalNotification` 在监听器缺失、类型错误或抛出异常时继续原调用。
- 两个通知均使用无返回值的 `BiConsumer`。源码另有独立的出站判定 `aac.packetCancel`，由 `HookSpec.packetCancel` 定义。仅凭这两个通知无法推断 AAC 具备 DarkClient 的通用包替换能力。

### 实体渲染与状态恢复

OpenCommunity 的 `ItemChams.cpp` 成对保存和恢复 OpenGL 状态，DarkClient 的 `gl_state.rs` 强调在同一线程和上下文中恢复。AAC 在 `RenderManager.doRenderEntity` 入口和正常返回前分别发出 `renderEntity` 与 `renderEntityReturn`。

[GameRuntime.onHook](../modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java) 经 `CoreBridge` 转发这对通知。[VanillaBridge.ChamsPass](../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java) 按线程和嵌套层级保存颜色、纹理开关与多边形模式，正常返回时恢复。异常退出后，`finishChams` 会在同线程后续的 tick 或覆盖层回调中尝试清理，无法保证立即恢复。

### 反检测技术清单在 AAC 中的核对结果

清单把共享状态、输出渠道和资源生命周期分开审查。以下结论只说明可观察的工程行为，无法据此判断检测效果。

- **回调与共享状态**　[Hooks](../modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java) 分开定义通知和布尔判定，跨类加载器调用使用 JDK 接口。审计仍需核对共享属性的写入者和清理责任。
- **日志与统计**　[AgentLog](../modules/aac-agent/src/main/java/dev/aac/agent/AgentLog.java) 和 [AacLog](../modules/aac-core/src/main/java/dev/aac/core/AacLog.java) 都检查文件日志开关。[StatsThread](../modules/aac-game/src/main/java/dev/aac/game/StatsThread.java) 写入标准输出，`Hooks.setLogging` 单独控制内存事件记录。
- **安装与恢复**　`AacAgent.install` 已有重复安装保护。审计将安装失败后的状态恢复列为待验收项，不能仅凭安装标志判断所有目标已生效。

## 版本与许可边界

AAC 使用 Java agent 和 ASM。对照其他版本时，需按 AAC 的 1.8.9 映射重新核实类名、方法描述符和加载器。参考项目的原生加载器、动态库和工具链不属于 AAC 的运行时依赖。

AAC 的许可见根目录 [LICENSE](../LICENSE)。如需引入上游代码或资源，应记录仓库、版本、文件路径、作者和许可证，逐项核对第三方依赖。保留适用的 MIT 版权与许可声明，单独审查 GPL v3 的兼容性和分发义务。MujinaBaseV2 在取得明确授权前仅作设计对照。
