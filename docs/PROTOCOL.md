# AAC 注入与运行协议

本文记录 AAC 1.8.9 agent、游戏桥接层与 core 之间的运行约定。各层职责见[架构文档](ARCHITECTURE.md)。

[`Modules.ids()`](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 列出 99 个唯一模块 ID。[`en_us.json`](../modules/aac-core/src/main/resources/assets/aac/lang/en_us.json) 和 [`zh_cn.json`](../modules/aac-core/src/main/resources/assets/aac/lang/zh_cn.json) 各有 740 个顶层翻译键，键名完全一致。

## 注入入口与配置

agent 通过两个 JVM Instrumentation 入口安装。

- JVM 启动时，`-javaagent:<agent.jar>[=<args>]` 触发 `premain(String args, Instrumentation inst)`。安装后，transformer 在目标类加载时执行转换。
- 对运行中的客户端调用 Attach API 的 `VirtualMachine.loadAgent` 会触发 `agentmain(String args, Instrumentation inst)`。安装后尝试重转换已经加载且可修改的目标类，尚未加载的类由 transformer 在加载时处理。

两个入口都将 `args` 传给 `install`，当前实现未读取该参数。以下配置通过 JVM 系统属性提供。

| 属性 | 行为 |
| --- | --- |
| `aac.home` | AAC 数据目录覆盖值。未设置或为空白时使用 `${user.home}/.aac`，否则使用去掉首尾空白后的路径。日志位于其 `logs/` 子目录，配置和 profile 也以此目录为根。 |
| `aac.extendClassPath` | 仅影响 `premain` 的 agent JAR classpath 扩展。默认值为 `true`，值严格等于字符串 `false` 时关闭。Lunar host 会跳过此步骤。 |
| `aac.debug` | 由 `Boolean.getBoolean` 读取并设置 GameRuntime 的 debug/logging 标志，可设置为 `-Daac.debug=true`。 |
| `aac.nolog` | 设为 `true`（不区分大小写）时关闭 agent 与 core 文件日志，例如 `-Daac.nolog=true`。周期统计的 stdout 输出不受此属性影响。 |
| `aac.cbprobe` | 设为 `true` 时，`CbBridge` 在安装期间以及首次检测到玩家对象的 tick 中调用 `probeFields`，将字段信息写入日志。 |

安装时，[`AacAgent.install`](../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java) 先注册 transformer，再由 [`GameBootstrap.attachToAgent()`](../modules/aac-game/src/main/java/dev/aac/game/GameBootstrap.java) 发布 `aac.runtime`（键名在运行时重建），最后尝试重转换已加载的目标类。`installed` 标记防止重复安装。非 Lunar 环境下，`agentmain` 还会尝试把 agent JAR 加入已加载的游戏类加载器。

## Hook 回调属性协议

以下六个逻辑键在 `System.getProperties()` 中保存回调对象。协议中的键名和调用语义不变，但 Java 源码和注入字节码都不把完整 `aac.*` 键作为常量池字符串保存：[`Hooks`](../modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java) 通过 `reconstruct(int[])`，[`CoreBridge`](../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java) 和 [`GameRuntime`](../modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java) 通过 `keyFromCodes(int[])` 逐字符构造键。`-D` 设置的字符串不能充当回调。注入代码在目标方法的调用线程上同步读取属性并调用回调。

| 属性 | 对象类型 | 调用 | 对原方法的影响与异常处理 |
| --- | --- | --- | --- |
| `aac.runtime` | `BiConsumer<String, Object>` | `accept(hookName, arg)` | 普通通知，无取消结果。必须提供有效回调，内联代码不捕获属性读取、类型转换或调用异常。 |
| `aac.packetSend` | `BiConsumer<String, Object>` | `accept("packetSend", packet)` | 仅通知出站请求。属性缺失、类型不符或读取、调用抛出 `Throwable` 时放行。 |
| `aac.packetCancel` | `Function<Object, Boolean>` | `apply(packet)` | `true` 时在 `sendPacket` 入口直接 `RETURN`，不执行原方法体；缺失、类型不符、非 `true` 结果或读取/调用抛出 `Throwable` 时放行。 |
| `aac.packetReceive` | `BiConsumer<String, Object>` | `accept("packetReceive", chatPacket)` | 仅通知入站聊天处理。属性缺失、类型不符或读取、调用抛出 `Throwable` 时放行。 |
| `aac.chat` | `Function<String, Boolean>` | `apply(message)` | 返回 `Boolean.TRUE` 时取消发送，直接执行 `RETURN`。属性缺失、类型错误、其他结果或异常均放行。 |
| `aac.blockCancel` | `Function<Object, Boolean>` | `apply(blockState)` | 返回 `Boolean.TRUE` 时跳过方块渲染，执行 `ICONST_0`、`IRETURN` 使原方法返回 `false`。属性缺失、类型错误、其他结果或异常均放行。 |

首次收到 `clientTick` 时，`GameRuntime` 调用 [`CoreBridge.install`](../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java)。非 CheatBreaker（CB）客户端先用 `putIfAbsent` 安装三个网络属性：`aac.packetSend`、`aac.packetReceive` 和 `aac.packetCancel`；随后桥接层保留已有的聊天和方块判定值。
- 若 `aac.chat` 缺失，就注册调用 `RootState.handleChatMessage` 的函数。
- 若 `aac.blockCancel` 缺失且客户端未被识别为 CB，就注册 `CoreBridge::shouldCancelBlockRender`。后者仅在 Xray 已启用、玩家处于世界中、能解析方块 ID 且 `xray.shouldShow(id, true)` 为 `false` 时取消渲染。

## Hook 规格

[`HookPlan`](../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java) 定义候选目标。`AacAgent.buildSpecs()` 按 owner 分组，生成 [`HookSpec`](../modules/aac-agent/src/main/java/dev/aac/agent/HookSpec.java)。`AacAgent.add` 在同一 owner 下按方法名、描述符和 hook 名去重，因此同一方法可以保留多个不同的 hook。

| 字段 | 含义 |
| --- | --- |
| `owner`、`methodName`、`descriptor` | JVM 内部类名、运行时方法名和方法描述符。补丁器允许用 `*` 匹配同名方法的任意描述符，当前计划使用完整描述符。 |
| `point` | `ENTRY` 在方法入口执行，`BEFORE_RETURN` 在每条正常返回指令前执行，不覆盖 `ATHROW`。 |
| `hookName`、`hookDescriptor` | 逻辑名称和回调描述符。通知为 `(Ljava/lang/Object;)V`，`chatSend` 为 `(Ljava/lang/String;)Z`，`renderBlockCancel` 为 `(Ljava/lang/Object;)Z`。 |
| `objectArgs` | JVM 局部变量槽数组。补丁器只用 `ALOAD` 读取 `objectArgs[0]`。通知未指定槽时传 `null`。 |
| `notificationKey`、`cancelFunctionKey` | `HookSpec` 构造时，通知键由 `Hooks.notificationKey(hookName)` 选择；入口判定则使用对应的 `cancelFunctionKey`，另一字段为 `null`。当前映射为普通通知 `aac.runtime`、`packetSend`/`packetReceive` 各自的 `aac.packetSend`/`aac.packetReceive`，判定为 `aac.chat`、`aac.blockCancel`、`aac.packetCancel`。这些字段保存的是运行时构造出的字符串。 |
| `returnsBoolean`、`chatSend` | `chatSend`、`packetCancel`、`renderBlockCancel` 判定规则的 `returnsBoolean` 均为 `true`；只有聊天规则的 `chatSend` 为 `true`。补丁器按目标方法返回类型选择取消指令：`V` 用 `RETURN`，布尔方法用 `ICONST_0`、`IRETURN`。 |

### 1.8.9 注入目标

当前计划共有 13 个逻辑 hook 名。`guiRender` 对应两个方法。下表用游戏中的类名和方法名标识目标，槽 0 是实例方法的 `this`，槽 1、2 按 JVM 局部变量编号。每次回调只读取一个对象。

| hook 名 | 目标方法 | 插入点 | 槽位与对象 | 属性 |
| --- | --- | --- | --- | --- |
| `clientTick` | `Minecraft#runTick` | `ENTRY` | 0 · `Minecraft` | `aac.runtime` |
| `clientRender` | CB `Minecraft#runGameLoop` | `ENTRY` | 0 · `Minecraft` | `aac.runtime` |
| `guiInput` | `GuiScreen#handleInput` | `ENTRY` | 0 · `GuiScreen` | `aac.runtime` |
| `guiRender` | `GuiIngame#renderGameOverlay` | `ENTRY` | 0 · `GuiIngame` | `aac.runtime` |
| `guiRender` | `GuiScreen#drawScreen` | `ENTRY` | 0 · `GuiScreen` | `aac.runtime` |
| `renderBlock` | `BlockRendererDispatcher#renderBlock` | `ENTRY` | 1 · `IBlockState` | `aac.runtime` |
| `renderBlockPos` | `BlockRendererDispatcher#renderBlock` | `ENTRY` | 2 · `BlockPos` | `aac.runtime` |
| `renderBlockCancel` | `BlockRendererDispatcher#renderBlock` | `ENTRY` | 1 · `IBlockState` | `aac.blockCancel` |
| `renderEntity` | `RenderManager#doRenderEntity` | `ENTRY` | 1 · `Entity` | `aac.runtime` |
| `renderEntityReturn` | `RenderManager#doRenderEntity` | `BEFORE_RETURN` | 1 · `Entity` | `aac.runtime` |
| `packetSend` | `NetworkManager#sendPacket` | `ENTRY` | 1 · `Packet` | `aac.packetSend` |
| `packetCancel` | `NetworkManager#sendPacket` | `ENTRY` | 1 · `Packet` | `aac.packetCancel` |
| `packetReceive` | `NetHandlerPlayClient#handleChat` | `ENTRY` | 1 · `S02PacketChat` | `aac.packetReceive` |
| `chatSend` | `EntityPlayerSP#sendChatMessage` 或 CB 玩家聊天方法 | `ENTRY` | 1 · 原始消息 `String` | `aac.chat` |

### 运行时签名

`buildSpecs()` 同时装配下表中的候选目标。NAMED 列给出完整的 `owner#method` 和描述符，SRG 沿用该列的类名和描述符，只替换方法名。OBF 列中的对象参数也使用混淆名。映射见 [SRG 表](../mapping/1.8.9/mcp_to_srg.tsv) 和 [OBF 表](../mapping/1.8.9/mcp_to_obf.tsv)。

| NAMED 签名 | SRG 方法名 | OBF 签名 |
| --- | --- | --- |
| `net/minecraft/client/Minecraft#runTick()V` | `func_71407_l` | `ave#s()V` |
| `net/minecraft/client/gui/GuiIngame#renderGameOverlay(F)V` | `func_175180_a` | `avo#a(F)V` |
| `net/minecraft/client/gui/GuiScreen#drawScreen(IIF)V` | `func_73863_a` | `axu#a(IIF)V` |
| `net/minecraft/client/renderer/BlockRendererDispatcher#renderBlock(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockPos;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/WorldRenderer;)Z` | `func_175018_a` | `bgd#a(Lalz;Lcj;Ladq;Lbfd;)Z` |
| `net/minecraft/client/renderer/entity/RenderManager#doRenderEntity(Lnet/minecraft/entity/Entity;DDDFFZ)Z` | `func_147939_a` | `biu#a(Lpk;DDDFFZ)Z` |
| `net/minecraft/network/NetworkManager#sendPacket(Lnet/minecraft/network/Packet;)V` | `func_179290_a` | `ek#a(Lff;)V` |
| `net/minecraft/client/network/NetHandlerPlayClient#handleChat(Lnet/minecraft/network/play/server/S02PacketChat;)V` | `func_147251_a` | `bcy#a(Lfy;)V` |

`HookPlan.lunar1889()` 直接指定 `Minecraft#runTick`，但对 `GuiScreen#handleInput()V` 同时调用 SRG 表的 `className` 和 `methodName`。该表的 `C` 行末列存放混淆名，因此 `guiInput` 的实际候选为 `axu#func_146269_k()V`。

聊天和 CB 专用目标按以下签名匹配。

| hook 名 | 来源 | 运行时签名 |
| --- | --- | --- |
| `chatSend` | OBF | `bew#e(Ljava/lang/String;)V` |
| `chatSend` | SRG | `net/minecraft/client/entity/EntityPlayerSP#func_71165_d(Ljava/lang/String;)V` |
| `chatSend` | CB | `IlllIIIIlllIIIllllIIlIllI#IllIIIIllIIlIIIllIIllIlll(Ljava/lang/String;)V` |
| `clientTick` | CB | `IlIIIlIlIllIllIllIIllIlIl#IlIIlIllIlIIIlIlIlllllIlI()V` |
| `clientRender` | CB | `IlIIIlIlIllIllIllIIllIlIl#IlIIlIIIllIIIlIllIIllIIlI()V` |

`HookPlan.cheatbreakerChat1889()` 提供 [CB 聊天目标](CB_CHAT_HOOK.md)。三个 `chatSend` 目标都由 `AacAgent.addChat` 调用 `HookSpec.chatSend(owner, methodName)` 创建规则。该工厂固定读取槽 1，不使用 `Target.argumentSlot` 的默认值 0。

## 内联分发字节码约定

[`BytecodePatcher`](../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java) 将分发代码直接写入目标方法，只引用 JDK 类型。游戏类无需解析 AAC 类，也不会直接调用 [`Hooks`](../modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java)。补丁器使用 ASM 的 `COMPUTE_MAXS`，保留原有栈映射帧，为新增分支和异常处理器显式写帧，不新增字段或方法。

`loadProperty` 先创建 `StringBuilder`，再对键的每个字符发出 `append(char)`，最后调用 `toString()`，随后执行 `System.getProperties().get(key)`。因此补丁类的常量池没有完整的 `aac.*` 键字面量；六个键的协议文本仍由字符序列重建。`isPatched` 会用 ASM 识别 `StringBuilder` 的构造、逐字符 `BIPUSH`/`SIPUSH`、`append(char)`、`toString()` 序列，并将字符序列与六个运行时 key 比对；同时保留完整 key 的 ASCII 扫描作为兼容性检查。命中任一路径时，`patch` 就跳过整个类。

属性表是 JVM 进程级共享边界。宿主 loader 定义的补丁代码只解析 `System`、`Properties`、`StringBuilder` 以及 bootstrap loader 提供的 `BiConsumer`/`Function`，不解析 AAC 类；因此不同游戏 loader 只要用相同字符序列构造相同键，就能访问同一属性槽。发布方必须把对象放入同一个 JVM 的 `System.getProperties()`，并保证键的字符完全一致。`CoreBridge` 通过自身的 class loader 反射加载并缓存 `VanillaBridge` 或 `CbBridge`，避免依赖 Minecraft loader 中可能隐藏、缓存或重复定义的 bridge 副本。

- **普通通知**走 `emit`，直接将属性值转换为 `BiConsumer` 并调用 `accept(hookName, arg)`。这里没有 `Hooks.dispatch` 中的 `instanceof` 检查和异常保护。
- **网络通知**走 `emitOptionalNotification`，用 `instanceof BiConsumer` 检查各自的监听器。两个键互相独立，不回退到 `aac.runtime`，也不经过 `aac.chat`。出站只覆盖单参数 `sendPacket(Packet)`，入站只覆盖 `handleChat(S02PacketChat)`。这两个通知都不能取消或替换包。`network1889(CB)` 返回空列表；Vanilla/Forge/NAMED 的 `sendPacket(Packet)` 同时注册 `packetSend` 通知和 `packetCancel` 判定。详见[网络 Hook](NETWORK_HOOKS.md)。
- **入口判定**走 `emitDecision`，仅当 `Boolean.TRUE.equals(function.apply(arg))` 成立时提前返回。属性缺失、类型错误、结果为 `false` 或 `null`、读取或调用抛出 `Throwable` 时，原方法继续执行。网络通知和入口判定的异常处理只包围注入代码，原方法自身的异常照常传播。

### 世界渲染的调用顺序

`HookPlan.worldRender1889` 为同一次 `BlockRendererDispatcher#renderBlock` 调用依次安排 `renderBlock`、`renderBlockPos` 和 `renderBlockCancel`。前两次通知分别传入方块状态和位置。第三步只用方块状态判定，即使取消，前两次通知也已发出。直接测试该判定的入口是 `Hooks.blockCancel(state)`。

`RenderManager#doRenderEntity` 在入口发出 `renderEntity`，在每个正常返回点的 `IRETURN` 前发出 `renderEntityReturn`，包括提前返回 `false` 的路径。两次通知都从槽 1 读取实体。原布尔值留在操作数栈上，由原指令返回。异常退出不会触发返回通知。相关映射见[渲染 Hook](RENDER_HOOKS.md)。

## 本地命令

[`RootState.handleChatMessage`](../modules/aac-core/src/main/java/dev/aac/core/RootState.java) 在消息为 `null`、命令注册表缺失或正在处理另一条命令时直接返回 `false`。它对其余消息调用 `trim()` 去掉首尾空白。只有以 `.` 开头且长度至少为 2 的文本才会交给 `CommandRegistry.dispatch(trimmed, '.')`。普通聊天和单独的 `.` 都按原样放行。

| 命令 | 别名 | 行为 |
| --- | --- | --- |
| `.help` | `.h`、`.?` | 列出内置命令。 |
| `.toggle <module>` | `.t` | 切换指定模块的开关。 |
| `.modules` | `.list` | 列出模块及其开关状态。 |
| `.profile [name]` | `.p` | 无参数时列出配置，指定名称时切换到已有配置。 |
| `.lang [id]` | `.language` | 无参数时显示当前语言 ID，指定 ID 时切换语言。 |

分发前，`RootState` 将 `chatHandling` 设为 `true`。如果反馈非空且已绑定游戏 API，就调用 `GameApi.sendChat(feedback)`。该调用可能再次进入聊天 hook，此时重入保护直接返回 `false`，让反馈按正常路径继续发送，避免重复执行命令。`finally` 负责清除标记。

处理正常结束时返回 `true`，即使是未知命令也会拦截原文。如果 `handleChatMessage` 捕获到分发或发送反馈时抛出的异常，也会返回 `false`。

## GameRuntime → CoreBridge → RootState 事件流

[`GameRuntime`](../modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java) 通过 `GameBootstrap.attachToAgent()` 注册到 `aac.runtime`。`GameRuntime.accept(name, arg)` 将八种普通通知交给 `onHook`，八种均有对应的处理分支。

| hookName | 作用 |
| --- | --- |
| `clientTick` | `onClientTick` 记录 Minecraft 实例，首次 tick 调用 `CoreBridge.install(mc)`，每次 tick 都调用 `CoreBridge.tick(mc)`。 |
| `clientRender` | 增加 `renders` 计数并调用 `CoreBridge.overlay(arg)`。 |
| `guiRender` | 增加 `overlays` 计数并调用 `CoreBridge.overlay(arg)`。 |
| `guiInput` | 增加 `guiInputs` 计数。 |
| `renderBlock` | `CoreBridge.renderBlock` 将方块状态传给 `Adapter.onRenderBlock`。 |
| `renderBlockPos` | `CoreBridge.renderBlockPos` 将同一 `renderBlock` 调用的 `BlockPos` 参数传给 `Adapter.onRenderBlockPos`。 |
| `renderEntity` | `CoreBridge.renderEntity` 将实体传给 `Adapter.onRenderEntity`。 |
| `renderEntityReturn` | `CoreBridge.renderEntityReturn` 将实体传给适配器的 `onRenderEntityReturn`；VanillaBridge 用它结束对应 Chams 状态帧。 |

三个世界渲染入口通知直接传递原对象。参数为 `null` 或没有可用的 `Adapter` 时，`CoreBridge` 跳过回调。[`VanillaBridge`](../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java) 统计方块渲染调用次数，通过 `blocks.begin(blockState)` 和 `blocks.finish(blockPos)` 记录状态与位置，并按对象身份去重收集实体。

`CoreBridge` 根据 Minecraft 对象的类名选择 `VanillaBridge` 或 `CbBridge`，通过反射加载并缓存适配器。适配器在安装时设置 `RootState` 的 `GameApi` 和运行环境，调用 `RootState.start()`。每个客户端 tick 由桥接层驱动 `RootState.tick()`，在 `GameApi` 可用时检测事件并分发给模块。

[`EventDetector.poll`](../modules/aac-core/src/main/java/dev/aac/core/game/EventDetector.java) 按以下规则检测状态变化。

- `active = game.inGame() && game.inWorld()`。`active` 从 `false` 变 `true` 发出一次 `worldJoin`。从 `true` 变 `false` 发出一次 `worldLeave`。首次有效 poll 若已在世界内也会产生 join。`game == null` 时不产生事件。读取 in-game/world 状态抛出 `RuntimeException` 时视为不在世界。
- 仅在 `active` 时检查伤害和攻击。`playerHurtTime()` 大于上一 tick 记录值时发出 `damaged`。随后更新记录值。它检测数值上升，不要求从零开始。
- `attackKeyDown()` 从上一 tick 的 `false` 变为当前 `true` 时发出一次 `attacked`。按住期间不重复，释放后再次按下可再触发。
- 离开世界时将 hurt time 和攻击键历史重置为 `0/false`。读取 hurt time 或攻击键若抛出 `RuntimeException`，本轮不继续处理并同样重置两项历史。`reset()` 清空所有历史且不发事件。

每轮 `poll()` 复用同一个 `Events` 对象，先清空再填写。调用者须在下一次 poll 前读取字段。`RootState.tick()` 先处理 world join/leave（两者互斥分支），再分别处理 damage、attack，最后调用模块 tick。

## 日志与统计

agent 日志写入 UTF-8 的 `agent.log`，运行时/core 日志写入 `aac.log`。默认路径分别为 `~/.aac/logs/agent.log` 和 `~/.aac/logs/aac.log`。设置非空 `aac.home` 后分别为 `<aac.home>/logs/agent.log` 与 `<aac.home>/logs/aac.log`。agent 日志包含时间戳、级别和安装/转换消息。core 日志包含时间、线程名和级别，文件超过约 1 MiB 时滚动到 `aac.log.1`。

`GameBootstrap` 通过 `GameRuntime.startStats()` 启动守护线程 [`StatsThread`](../modules/aac-game/src/main/java/dev/aac/game/StatsThread.java)，每 5 秒向标准输出打印一行以 `[AAC]` 开头的统计信息。

| 字段 | 含义 |
| --- | --- |
| `started` | 首次 client tick 是否已触发 runtime 初始化。 |
| `ticks` | 已分发到 GameRuntime 的 client tick 次数。 |
| `renders` | `clientRender` hook 次数。 |
| `overlays` | `guiRender` hook 次数。 |
| `guiInputs` | `guiInput` hook 次数。 |
| `avgTickMs` | 只统计大于 0 且小于 5 秒的相邻 tick 间隔。平均值以毫秒计，保留两位小数，无样本时为 `0.00`。 |
| `mc` | 最近一次 tick 收到的 Minecraft 对象运行时类名。尚无对象时为 `null`。 |
