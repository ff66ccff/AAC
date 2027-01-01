# 参考项目

本文对照五个参考项目，说明 AAC 在 Minecraft 1.8.9 上已采用哪些设计、哪些建议仍在评估。相似的设计不能证明源码移植关系。各篇审计记录的是不同阶段的实现，遇到差异时，以下文链接的 AAC 源码为准。

2026-12-29 核对时，AAC 已注册 **99 个模块**，[中文](../modules/aac-core/src/main/resources/assets/aac/lang/zh_cn.json)和[英文](../modules/aac-core/src/main/resources/assets/aac/lang/en_us.json)语言文件各有 **784 个键**。模块数取自 [Modules.ids()](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java)，两种语言的键集合经 [check_i18n.py](../tools/check_i18n.py) 核对一致。

## 本地审计与专题文档

`docs/refs/` 下有三份源码对照文档。

| 文档 | 内容摘要 |
| --- | --- |
| [RiptermsGhost、Mujina-Public 与 MujinaBaseV2 源码对照](refs/RIPTERMS_MUJINA.md) | 追踪类加载、字节码改写和事件分发，比较手写规则与构建期生成的补丁清单，说明提前返回和异常退出对回调的影响。 |
| [DarkClient 与 OpenCommunity 源码对照](refs/DARK_OPENCOMMUNITY.md) | 比较加载器与运行时的分工、Netty 双向消息处理、实体采集和投影，列出连接切换与渲染状态恢复的测试建议。 |
| [反检测相关源码核对与工程风险](refs/ANTI_DETECTION_TECHNIQUES.md) | 逐项列出五个项目的源码位置、许可依据和可确认的行为，区分源码中已启用的逻辑与注释中的意图，提出安装、共享状态和日志隐私的离线验收方案。 |

查阅 AAC 的实现和实测范围时，可对照以下四份文档。

| 文档 | 可核对的内容 |
| --- | --- |
| [反检测审计](ANTI_DETECTION_AUDIT.md) | 安装状态、共享属性归属、日志输出和 JAR 扫描结果。静态扫描无法说明实际检测效果。 |
| [网络 Hook](NETWORK_HOOKS.md) | 单参数发包的通知与取消顺序、入站聊天的重复计数、Vanilla 出站队列的生命周期。 |
| [渲染 Hook](RENDER_HOOKS.md) | HUD 和世界渲染的入口、方块过滤、实体渲染前后的状态恢复，以及尚待接入的世界标记。 |
| [客户端验证记录](VERIFICATION_LOG.md) | 各次冷启动和热加载的环境、日志与采样范围。早期自动化校验中的语言键数仅对应当时的版本。 |

## 参考项目清单

下表链接指向本次核对的 GitHub 仓库。许可说明以各仓库根目录的文件为据。

| 仓库 | 主要对照内容 | 许可与署名 |
| --- | --- | --- |
| [66hh/RiptermsGhost](https://github.com/66hh/RiptermsGhost)（镜像） | C++ 与 Java ASM 的入口和返回事件 | `LICENSE` 为 MIT，署名 Lefraudeur（2023）。 |
| [Lefraudeur/Mujina-Public](https://github.com/Lefraudeur/Mujina-Public) | C++ 类转换器与 Java 事件分发 | `LICENSE.txt` 为 MIT，版权行仍为 `Copyright (c) [year] [fullname]`，复用前需核实权利人。 |
| [Lefraudeur/MujinaBaseV2](https://github.com/Lefraudeur/MujinaBaseV2) | 1.7.10 的注解处理器与补丁清单 | 根目录和 README 未见项目级授权。随附工具链的许可及 Mujina-Public 的 MIT 许可都不能作为本项目的授权依据。 |
| [TheDarkSword/DarkClient](https://github.com/TheDarkSword/DarkClient) | Rust 与 Java 的网络处理、渲染状态管理 | README 指向根目录的 GPL v3 `LICENSE`，未确认是否允许采用后续版本。`vendor/ilhook` 单列 MIT 许可。 |
| [TesseractLiberty/OpenCommunity](https://github.com/TesseractLiberty/OpenCommunity) | C++ 启动器与运行时的分工、环境映射和渲染 | `LICENSE` 为 MIT，署名 OpenCommunity contributors（2026）。 |

RiptermsGhost 镜像的 README 仍引用原仓库 `Lefraudeur/RiptermsGhost`。2026-12-29 核对时原地址返回 HTTP 404，表中采用可访问的 `66hh` 镜像。

AAC 的 [LICENSE](../LICENSE) 为 MIT，署名 ff66ccff（2026）。引入上游代码或资源时应记录版本、路径和来源。复制 MIT 许可覆盖的软件或其实质性部分时须保留版权和许可声明。复用 DarkClient 代码前需单独核对 GPL v3 的分发条件。MujinaBaseV2 在取得明确授权前仅作设计对照。第三方库、工具和资源按各自的许可核对。

## AAC 已采用的设计与参考依据

### 按类组织补丁，区分入口和正常返回

MujinaBaseV2 的 `EventHandlerProcessor` 在构建时检查处理器签名并按类生成清单。AAC 也按类组织规则，由 [HookPlan](../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java) 列出各命名空间的目标，[HookSpec](../modules/aac-agent/src/main/java/dev/aac/agent/HookSpec.java) 描述方法签名、插入点和参数槽位。[AacAgent.buildSpecs](../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java) 在运行时汇总规则，[GameTransformer](../modules/aac-agent/src/main/java/dev/aac/agent/GameTransformer.java) 按类名取出规则并交给 [BytecodePatcher](../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java) 用 ASM 改写方法。

RiptermsGhost 的 `ClassPatcher.patchMethod` 覆盖每个正常返回点。Mujina-Public 的 `Patcher` 则提供了只匹配最后一条返回指令的 `atTail` 选项。AAC 的 `ENTRY` 在方法入口触发，`BEFORE_RETURN` 覆盖所有正常返回点，因此提前返回也会发出通知，异常退出时则不会。

### 网络通知与取消判定

DarkClient 的 `DarkChannelHandler` 分别处理出站和入站消息。AAC 用 `BiConsumer` 接收通知，用独立的 `Function` 判定是否取消发送。 [CoreBridge.install](../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java) 在非 CheatBreaker（CB）环境下注册这三个回调，保留已有监听器。

- 单参数 `sendPacket(Packet)` 先发出 `packetSend` 通知，再调用 `packetCancel`。通知失败仍会执行判定，只有判定返回 `Boolean.TRUE` 才跳过原方法体。
- 早期审计只记录了时间戳队列。当前 Blink 和 FakeLag 共用 [VanillaBridge](../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java) 的出站队列，最多保存 512 个包引用。桥接层按入队顺序重发满足释放条件的包，世界或连接变化时清空旧队列。相关测试见 [PacketCancelQueueTest](../modules/aac-game/src/test/java/dev/aac/game/PacketCancelQueueTest.java)。
- `packetReceive` 只观察入站聊天方法 `handleChat`。同一聊天包可能因跨线程调度多次进入该方法。收发统计反映方法调用次数，无法据此计算唯一消息数或实际送达量。CB 的通用网络计划为空。

### 在绘制结束后恢复渲染状态

OpenCommunity 的 `ItemChams.cpp` 成对保存和恢复 OpenGL 状态，DarkClient 的 `gl_state.rs` 在同一线程和上下文中恢复状态。AAC 的 [GameRuntime.onHook](../modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java) 经 `CoreBridge` 转发实体绘制的入口通知 `renderEntity` 和正常返回通知 `renderEntityReturn`。`VanillaBridge.ChamsPass` 按线程和嵌套层级保存颜色、纹理开关及多边形模式，正常返回时恢复。异常退出后，`finishChams` 会在同一线程后续的 tick 或覆盖层回调中尝试清理，无法保证立即恢复。

Chams 目前只在一次绘制中应用可见颜色。Xray 通过独立的 `renderBlockCancel` 判定过滤方块。两条路径都有对应的测试源码，见 [PacketRenderHookWiringTest](../modules/aac-game/src/test/java/dev/aac/game/PacketRenderHookWiringTest.java) 和 [XrayBlockCancelTest](../modules/aac-game/src/test/java/dev/aac/game/XrayBlockCancelTest.java)。

### 分开管理日志与运行统计

[AgentLog](../modules/aac-agent/src/main/java/dev/aac/agent/AgentLog.java) 和 [AacLog](../modules/aac-core/src/main/java/dev/aac/core/AacLog.java) 都检查文件日志开关。[StatsThread](../modules/aac-game/src/main/java/dev/aac/game/StatsThread.java) 向标准输出写入统计，[Hooks.setLogging](../modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java) 单独控制内存事件记录。关闭文件日志后，其他两类输出仍需分别核对。

## 仍在评估的建议

| 建议来源 | 当前边界与待核对事项 |
| --- | --- |
| MujinaBaseV2 的签名校验 | AAC 在运行时匹配目标方法。构建期检查方法描述符、静态性和参数槽位仍是建议。 |
| RiptermsGhost 与 Mujina 的事件对照 | 可选网络通知已有异常保护。普通通知仍需单独验证监听器缺失、类型错误或抛错时，原方法的返回值和异常能否保持不变。 |
| DarkClient 与 OpenCommunity 的初始化流程 | `AacAgent.install` 有重复安装保护，但在注册转换器前就设置了安装标志。审计建议区分安装中、就绪和失败，并核对失败后共享属性的归属与清理。 |
| DarkClient 的实体采集与 OpenCommunity 的渲染状态管理 | [OverlayRenderer](../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java) 中的 ESP 和雷达仍可分别读取目标。每个 tick 共用一份目标快照、异常退出后立即恢复绘制状态，均有待评估。 |

[验证记录](VERIFICATION_LOG.md)中的 Lunar 和 CB 冷启动复测确认了核心、桥接与覆盖层初始化，并记录了回调计数。该轮采样没有进入世界，无法据此确认实际绘制效果。出站队列的联机时序、重连行为和真实 OpenGL 上下文中的状态恢复仍需实机验证。

## 反作弊参考项目（2026-12-30 追加，仅静态对照）

以下 11 个公开反作弊仓库用于对照检测向量（见 [ANTICHEAT_CHECKLIST.md](ANTICHEAT_CHECKLIST.md)）。本轮**未复制其源码**，仅记录名称/用途；如后续复用代码，必须逐个核对各仓库 LICENSE（存在 GPL/AGPL 的项目，须隔离分发）。

| 仓库 | 用途 |
| --- | --- |
| https://github.com/GrimAnticheat/Grim | 移动预测/旋转/包时序检测 |
| https://github.com/Axionize/LightningGrim | 异步预测与战斗校验 |
| https://github.com/HawkAnticheat/Hawk | 客户端环境/注入痕迹、包频率 |
| https://github.com/GladUrBad/Nova | 包事件顺序、点击与背包 | 
| https://github.com/infinitesm/Medusa | 行为启发式（aim/clicker/velocity） |
| https://github.com/artemisac/artemis-minecraft-anticheat | 聊天/命令与包结构 |
| https://github.com/Beaness/Acid | 类/线程/环境扫描 |
| https://github.com/Updated-NoCheatPlus/NoCheatPlus | 移动/战斗/背包经典校验 |
| https://github.com/Photon-GitHub/AntiCheatAddition | 背包动作/时序 |
| https://github.com/dw1e/Axiom | 旋转/交互与类校验 |
| https://github.com/Eimer-Archive/Vulhain-Anticheat | prediction/setback |

