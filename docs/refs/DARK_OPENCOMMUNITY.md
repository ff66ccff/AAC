# DarkClient 与 OpenCommunity 源码对照

2026-12-29，静态阅读本地源码（AAC 网络入口核对至本机 20:12）。参考仓库位于 `E:/personal/Temp/opencode/refs/`，下文各节的路径相对对应仓库根目录。没有运行注入器、加载客户端或连接服务器。

**AAC 最值得先补的是回调契约和就绪状态。** 当前发包、收聊天包的入口可以发出通知，点命令另有可取消的字符串入口。把这三者混用，容易把“观察到一次调用”误判为“已经接管一次发送”。渲染侧已有共享投影，下一步可先消除同一帧对实体列表的重复读取。

## 许可与复用边界

| 仓库 | 本地依据 | 对 AAC 的影响 |
| --- | --- | --- |
| TheDarkSword/DarkClient | 根 `LICENSE` 为 GNU GPL 第 3 版，重点见第 4、5、6 节 | 分发原样源码须保留通知和许可证。分发受覆盖的修改作品须标明修改和日期，并按 GPL 授权受覆盖的整体。分发目标代码还须按第 6 节提供对应源码。独立作品的简单汇集另有规定。 |
| TesseractLiberty/OpenCommunity | 根 `LICENSE` 为 MIT，版权声明为 `Copyright (c) 2026 OpenCommunity contributors` | 允许修改、合并和分发。复制软件或其实质性部分时须保留原版权与许可声明，实际交付时保留完整 MIT 文本。 |
| AAC | 根 `LICENSE` 为 MIT，署名 `2026 ff66ccff` | 若要维持仅按 MIT 分发，按行为和测试独立实现。不要把 DarkClient 的源码、逐行翻译或编译好的处理器作为 MIT 代码引入。 |

根许可证只说明本次查到的授权文本。不从 GPL 末尾的示例推断项目另授“或更新版本”。第三方依赖和资源要分别核对，例如 DarkClient 的 `vendor/ilhook/LICENSE` 单列 MIT，OpenCommunity 的 `deps/`、字体和图标也应核对各自来源。

## AAC 路径索引

下文用表中前缀定位 Java 文件。测试路径把同一前缀中的 `src/main/` 换成 `src/test/`。

| 前缀 | AAC 仓库内目录 |
| --- | --- |
| `launcher/` | `modules/aac-launcher/src/main/java/dev/aac/launcher/` |
| `agent/` | `modules/aac-agent/src/main/java/dev/aac/agent/` |
| `game/` | `modules/aac-game/src/main/java/dev/aac/game/` |
| `core/` | `modules/aac-core/src/main/java/dev/aac/core/` |
| `mapping/` | `modules/aac-mapping/src/main/java/dev/aac/mapping/` |

## 加载、运行与宿主适配

### DarkClient 把常驻加载器和 Rust 客户端分开

1. `injector/src/inject.rs` 的 `inject` 在已知版本时默认先检查支持列表，区分首次加载和已有 agent，再由 `send_reload` 请求加载客户端。平台接口见 `injector/src/platform/mod.rs`。
2. `agent-loader/src/lib.rs` 的 `agent_onload` 启动 JVM 监视和本地 TCP 服务。`agent-loader/src/command.rs` 的 `handle_connection` 解码请求，交给 `agent-loader/src/library.rs` 的 `reload`、`load`。替换时先清理并释放旧库，新库启动失败时没有自动回滚到旧库。
3. `protocol/src/command.rs` 定义 `Command::Reload`，`protocol/src/response.rs` 区分 `Started`、`Unsupported`、`Failed`。这是加载器的控制协议，与游戏连接中的 Netty 消息分属两条链路。
4. `client/src/lib.rs` 的 `start_client` 进入 `start`，通过 `client/src/state.rs` 的 `init_runtime` 取得游戏版本并再次校验。后台线程依次初始化客户端、注册模块、恢复配置、安装 hook，再做 `self_check`。外层在线程启动后就能返回 `STARTED`，此时 hook 可能尚未就绪。
5. 正常热替换时，`cleanup_client` 卸载 hook、清理输入并停用模块，再由 `state::teardown` 释放运行时资源。JVM 退出时走的是加载器的 `library::shutdown`，直接释放库。两条清理路径的前提不同。

### OpenCommunity 通过共享配置连接两个进程

- **启动器。** `launcher/launcher.vcxproj` 编译的入口是 `launcher/src/Main.cpp` 的 `WinMain`。它初始化 Bridge，运行界面并监视目标进程。`launcher/src/ui/Screen.cpp` 调用 `launcher/src/core/Injector.cpp` 的 `Injector::InjectFromFile` 加载 `runtime.dll`。文件加载的结果与游戏实例是否可用分开判断。
- **共享层。** `shared/common/ModuleConfig.h` 的 `ModuleConfig::IsCompatible` 同时校验标识、版本和结构大小。本地版本为 12。`launcher/src/core/Bridge.cpp` 的 `Bridge::Initialize` 对新建或不兼容的映射执行 `Reset`，`runtime/src/core/Bridge.cpp` 的同名函数遇到不兼容则关闭映射并返回失败。
- **运行层。** `runtime/src/Main.cpp` 的 `DllMain` 启动工作线程，`MainThreadImpl` 打开 Bridge，调用 `GameInstance::Attach` 与 `InitializeGame`。即使游戏初始化失败、`g_Game` 被置空，后续仍有模块注册逻辑。因此看到模块列表不能证明 JNI 已可用。
- **调度。** `runtime/src/features/ModuleRegistry.h` 的 `ModuleRegistry::RegisterAll` 集中注册模块。`shared/common/modules/ModuleManager.h` 让 `UpdateLauncher` 写配置，`UpdateRuntime` 读配置并执行普通 tick。`TickSynchronousAll` 和 `RenderOverlayAll` 分开调度。主循环还检查 `runtime/src/core/GameThreadHook.cpp` 中的 `GameThreadHook::ShouldRunFallback`，退出时先清理模块，再关闭 hook、JVM 连接和 Bridge。

### 对照 AAC 的 attach、Lunar 与 CheatBreaker

| AAC 位置与现状 | 差距与建议 |
| --- | --- |
| `launcher/AacLauncher.java` 的 `attach` 调用 `VirtualMachine.attach`、`loadAgent`，并在 `finally` 中 `detach`。捕获 `AgentLoadException` 后，`alreadyInstalled` 只看共享日志是否在最近 5 秒修改过。 | 另一个 JVM 写日志也可能满足条件。借鉴两套参考项目的状态回报与版本校验，按 PID 和请求编号关联结果，分别报告请求已受理、运行时已注册、首个 tick 已到达及失败原因。 |
| `agent/AacAgent.java` 的 `premain` 和 `agentmain` 共用 `install`。它注册 transformer，经 `game/GameBootstrap.java` 的 `attachToAgent` 发布 `aac.runtime`，再由 `agent/GameTransformer.java` 的 `retransformLoaded` 处理已加载目标。 | `installed` 在安装早期就置真，异常路径只记日志。建议区分安装中、等待类加载、就绪和失败，保留失败阶段。重试前检查已注册的 transformer，避免重复分发。 |
| `agent/AacAgent.java` 的 `detectLunarHost` 检查 Lunar 属性和 Genesis 资源，Lunar 分支跳过额外的类路径扩展或加载器暴露。`game/NameResolver.java` 的 `detectMode` 还根据运行时字段区分 NAMED 与 SRG。 | `runtime/src/game/jni/GameInstance.cpp` 的 `DetectGameVersion` 结合窗口标题与类信息，`runtime/src/game/mapping/Mapper.cpp` 的 `Mapper::Initialize` 在基础映射上应用 `ApplyLunarMappings` 或 `ApplySrgMappings`。AAC 可分别记录宿主判断和实际成员匹配结果，按功能降级。 |
| `agent/HookPlan.java` 的 `cheatbreaker1889` 与 `cheatbreakerChat1889` 有专用目标，类名注释指向 CB 2026.11.0。`game/CoreBridge.java` 的 `install` 也按具体类名选择 `game/CbBridge.java`。`mapping/Mappings.java` 另有 `forCheatBreaker`。 | OpenCommunity 的 `runtime/src/game/mapping/Mapper.h` 没有 CB 枚举。建议集中维护 CB 构建标识与映射，检查 hook 目标和适配器选择是否一致。未知构建明确报告缺失能力，避免沿用旧类名。 |

**反检测边界。** 类加载器隔离、名称映射和资源清理解决的是兼容性与生命周期问题。OpenCommunity 另有 `shared/common/security/XorString.h`、`shared/common/security/MemoryScrub.h`。仅凭这些文件不能证明能规避检测，也不能推出宿主允许加载。AAC 应保留可诊断的标准加载路径，宿主明确拒绝时停止并报告原因。

## 网络与聊天

### DarkClient 的 Netty 边界

| 源文件与入口 | 实际行为及意义 |
| --- | --- |
| `client/java/DarkChannelHandler.java` 的 `write`、`channelRead` | 这个 `ChannelDuplexHandler` 把对象交给 `onOutbound` 或 `onInbound`。返回原对象就原样传递，返回新对象就替换，返回 `null` 则不继续传递。native 回调抛错时沿用原对象。 |
| `client/java/stub/io/netty/channel/ChannelHandlerContext.java`、`ChannelPromise.java`（同目录） | stub 只提供编译签名。运行时由游戏提供 Netty 类型。`client/src/net/mod.rs` 内嵌 `client/java/DarkChannelHandler.class`，`define_handler` 尝试复用游戏加载器中已有的类并重新绑定 native 方法，避免重载后仍指向旧库。 |
| `client/src/graphic/hook.rs` 的 `check_tick` 与 `client/src/net/mod.rs` 的 `ensure_installed_inner`、`install_on`、`teardown` | 活跃玩家的 tick 变化时检查连接身份，同一连接跳过重复安装。新连接检查同名处理器，在 `packet_handler` 前注册。卸载时尝试移除所记录连接上的处理器并注销 native 方法。 |
| `client/src/net/packet/mod.rs` 的 `Packet::from_outbound`、`from_inbound` | 当前识别出站移动、入站实体运动和玩家信息更新三类。未识别类型直接透传。这个枚举没有聊天变体，不能把它当作 AAC 的聊天包实现。 |
| `client/src/module/registry.rs` 的 `handle_packet` 与 `client/src/net/mod.rs` 的 `dispatch`、`forward` | Netty 线程只调用活跃状态下启用的模块，首个 `PacketAction::Cancel` 终止遍历。放行时比较包装值，变更才重建对象。桥接层用 `Dispatch` 区分转发、替换、丢弃，错误或 panic 时回传原包。 |
| `client/src/module/player/freecam.rs` 的 `handle_packet`、`on_stop` | 模块自行保存玩家信息更新，在停用且仍能取得玩家时按序回放。这里的暂存是特定模块的行为，公共 `PacketAction` 只有 `Forward` 和 `Cancel`。 |

有一个容易漏掉的边界。Java 的 `write` 在结果为空时没有显式完成传入的 `ChannelPromise`。这段代码本身无法保证等待方收到终态。AAC 若设计延迟写入，必须明确由谁完成、取消或报告失败，不能仅约定一个空返回值。

### AAC 已有的三个入口

| 入口 | 源码证据 | 能力边界 |
| --- | --- | --- |
| 发送包通知 | `agent/AacAgent.java` 的 `buildSpecs` 注册 `agent/HookPlan.java` 的 `network1889`，目标为 `NetworkManager.sendPacket(Packet)` | 仅列单参数重载。OBF、SRG、NAMED 各自解析目标，CB 返回空列表。 |
| 入站聊天通知 | 同一计划的 `NetHandlerPlayClient.handleChat(S02PacketChat)` | 只看到该处理方法的入参，不能据此统计所有入站包，也不能假定一次方法进入就等于一条唯一网络消息。 |
| 发送前的本地命令 | `HookPlan.chat1889` 指向 `EntityPlayerSP.sendChatMessage(String)`，CB 走 `cheatbreakerChat1889`。`game/CoreBridge.java` 的 `install` 发布 `aac.chat`，转交 `core/RootState.java` 的 `handleChatMessage` | `Function<String, Boolean>` 返回真时原方法提前返回。普通文本放行，点命令由本地解析。当前 `buildSpecs` 为 OBF、SRG 和 CB 添加该目标，Lunar 的 NAMED 网络计划不能补上字符串入口。 |

`agent/Hooks.java` 与 `agent/HookSpec.java` 分别选用 `aac.packetSend` 和 `aac.packetReceive`。`agent/BytecodePatcher.java` 的 `emitOptionalNotification` 调用可选的 `BiConsumer`，缺失、类型不符或回调抛错都继续原方法。在本次核对的 AAC 主源码中，未见游戏层向这两个属性注册监听器。即使注册，`BiConsumer` 也没有返回决策的通道。可取消的聊天则走 `emitDecision`。

OpenCommunity 的 `runtime/src/core/GameThreadHook.cpp` 在多个聊天入口调用 `runtime/src/features/settings/GameChatCommands.h` 的 `TryHandle` 或 `TryHandleText`，最终由 `runtime/src/features/settings/CommandManager.h` 的 `TryHandleText` 检查开关、前缀并解析。AAC 可借鉴统一解析入口，避免字符串和包两层各执行一次命令。

### 从诊断值到可验证的协议（建议，尚未实现）

`core/modules/BlinkModule.java` 的 `onPacket` 和 `due` 委托给 `core/modules/movement/BlinkModel.java`。队列只存纳秒时间戳，`due` 先移出超量项，再移出年龄**严格大于**窗口的项。禁用和离开世界时清空。相同时刻可有多个包，时间戳不足以充当唯一标识。

`core/modules/FakeLagModule.java` 的 `shouldLag` 和 `lagMillis` 给出条件判断与毫秒值。`game/VanillaBridge.java` 的 `updatePacketDecisions` 只更新 `blinkPending`、`suggestedLagMillis`。这里没有持有真实包，也没有执行延迟写入。

1. **分开观察和决策。** 保留现有通知接口。先用离线模拟连接验证独立的决策接口，输入包含连接代次、方向、序号、单调时间和消息类别。未知类型、缺少适配或决策异常时默认放行。序号只在本次连接内有效。
2. **明确所有权。** 建议用 `PASS`、`REPLACE`、`DROP`、`DEFER` 四种互斥结果。只有能接管写入生命周期的适配器才声明支持延迟。模块只给建议，由一个队列管理原消息、完成通知及资源释放。两个模块同时建议延迟时只入队一次，避免重复计时或重放。
3. **把时间和线程约束写入测试。** 游戏线程发布不可变配置快照，连接线程按序维护队列，统一时间单位。限制队列大小和最长等待时间，禁止在游戏或网络线程休眠。断线后结束旧请求，重连不继承旧消息。回放不应再次触发同一延迟决策。
4. **隔离命令反馈。** `RootState.handleChatMessage` 当前调用 `core/game/GameApi.java` 的 `sendChat`，而 `VanillaBridge.sendChat` 会调用玩家发送方法，`VanillaBridge.chat` 才走本地显示。`game/CbBridge.java` 的 `chat` 仍为空。建议用明确的本地输出接口，验证一次命令只产生一次本地反馈，且没有额外出站文本。

## 渲染、ESP 与 Chams

### 采集和投影应各做几次

- **DarkClient。** `client/src/module/render/player_esp.rs` 的 `PlayerEspModule` 提供模块设置。真正的采集和绘制在 `client/src/graphic/esp.rs`。`draw` 比较 `gathered_tick` 与 `last_tick()`，变化时才调用 `gather`。每帧读取视图和 `read_partial_tick`，`draw_entity` 在旧位置和当前位置间插值。这样能减少跨 JNI 的实体查询，又能在两次 tick 之间平滑移动。
- **OpenCommunity。** `runtime/src/core/RenderHook.cpp` 的 `CaptureRenderMatricesFromGame` 在 `TryCaptureMatricesFromCameraState` 和 `TryCaptureMatricesFromActiveRenderInfo` 间选择。Lunar 第一人称优先采用相机状态，失败后尝试另一来源。`StoreRenderMatrices` 同步保存矩阵与视口，供绘制阶段读取。
- **AAC。** `game/VanillaBridge.java` 的 `espTargets` 遍历玩家并反射读取坐标、尺寸等字段。`game/OverlayRenderer.java` 的 `drawEsp` 用 `core/modules/render/CameraMath.java` 构造视图与透视矩阵，用 `core/modules/render/EspModel.java` 的 `projectBox` 为方框、连线和名字共享一次投影。不过 `drawRadar` 也会调用 `source.espTargets()`，两者同时启用时可能重复遍历。
- **建议。** 由 `game/HudSource.java` 暴露每 tick 一份只读目标快照，在 `game/EspTarget.java` 现有坐标之外保留上次位置。ESP 和雷达共用快照，每帧只更新相机、视口和插值。切换世界、适配器或失去玩家时丢弃旧快照。CB 的 `CbBridge.espTargets` 和 `OverlayRenderer.bindCheatBreaker` 走独立路径，应单测其坐标与自建正交投影的缩放关系。

### ItemChams 能借鉴什么

OpenCommunity 的 `runtime/src/features/visuals/ItemChams.h` 提供 ESP 与 Draw 两种模式。`runtime/src/features/visuals/ItemChams.cpp` 的 `ItemChams::RenderOverlay` 面向符合条件的掉落护甲。ESP 通过 `TryBuildProjectedItemBox` 投影包围盒并绘制图标，Draw 通过 `RenderEntityWithGameRenderer` 绘制物品。`TryProjectPoint` 检查非有限数、过小的齐次分量和深度范围。`TickSynchronous` 处理世界变化与禁用，`ShutdownRuntime` 尝试恢复隐藏物品并释放引用。

AAC 的 `core/modules/ChamsModule.java` 负责筛选、颜色和样式，`core/modules/render/ChamsModel.java` 负责纹理与覆盖层决策。`HookPlan.worldRender1889` 已列出 `RenderManager.doRenderEntity` 的入口和正常返回点。沿 `game/GameRuntime.java` 的 `onHook`、`CoreBridge.renderEntity` 到 `VanillaBridge.onRenderEntity`，可见的是去重收集实体。当前这条链路中未见完整的模型着色与恢复逻辑。

建议让 `OverlayRenderer` 继续处理二维图元，把模型绘制状态的保存和恢复留在能覆盖完整绘制周期的适配层。`BytecodePatcher.patch` 对正常返回指令发出 `BEFORE_RETURN` 通知，异常退出不保证经过该点。验证异常、嵌套绘制和模块停用后状态仍一致，再声明支持相应模式。

## 移植风险与验证顺序

- **版本。** DarkClient 的 `mc-versions/src/supported.rs` 列出 26.1、26.1.1、26.1.2、26.2、26.3。AAC 的 `HookPlan` 针对 1.8.9。包类型、成员描述符和类加载器都要重新核实。DarkClient 的处理器重编译说明使用 Java 17，AAC 根 `build.gradle.kts` 设置 `options.release.set(8)`，不能假设字节码兼容。
- **平台与语言。** DarkClient 的 injector 有 Windows 和 Linux 实现，`injector/src/platform/macos.rs` 是占位实现。OpenCommunity 的 `runtime/runtime.vcxproj` 构建 Windows x64 DLL。Rust 的 JNI 引用、C++ 共享结构与 Java 对象有不同的布局、所有权和线程约束。AAC 可复用接口语义与测试场景，不宜照搬本地库或二进制布局。
- **许可与交付。** 新增实现应记录参考路径、独立设计和测试依据。若实际引入代码或素材，逐项核对来源与分发义务。本次只记录静态观察，没有验证具体宿主、帧率或网络行为。

| 顺序 | 可扩展的 AAC 测试 | 建议验收条件 |
| --- | --- | --- |
| 1 | `agent/AgentCoreTest.java`、`agent/InlineDispatchIsolationTest.java` | 分开验证计划生成、方法匹配和回调发生。错误 PID 的日志不能确认成功，缺少监听器或监听器抛错时原方法仍执行一次。 |
| 2 | `game/ChatCommandHookTest.java`、`core/modules/movement/BlinkModelTest.java`、`core/modules/FakeLagModuleTest.java` | 普通聊天不被消费，点命令不重复执行。模拟同时间戳、恰好到期、超量、断线和重连，每次写入只有一个终态，旧连接消息不跨界。 |
| 3 | `game/OverlayRendererTest.java`、`core/modules/render/EspModelTest.java`、`core/modules/render/ChamsModelTest.java` | 同一 tick 内多帧、ESP 与雷达同时开启时只采集一次。切换世界不残留目标，投影无效时跳过绘制，异常退出后下一次绘制状态正常。 |
