# AAC 注入与运行协议

本文记录 AAC 1.8.9 agent、游戏桥接层与 core 之间的运行约定，便于维护注入目标和排查运行状态。
当前内置模块总数为 99，分类统计见[架构文档](ARCHITECTURE.md)。

## 注入入口与配置

agent 提供两种 JVM Instrumentation 入口：

- `premain(String args, Instrumentation inst)`：通过 `-javaagent:<agent.jar>[=<args>]` 在 JVM 启动时安装，后续类加载时转换目标类。
- `agentmain(String args, Instrumentation inst)`：通过 Attach API / `VirtualMachine.loadAgent` 对运行中的客户端热注入；安装后尝试重转换已经加载且可修改的目标类，尚未加载的类由 transformer 在加载时处理。

两个入口都会把 `args` 传给安装方法，但当前实现不解析、不校验也不使用它。因此没有受支持的 agent 参数格式；传入任意 args 都不会改变行为。AAC 的设置通过 JVM system properties 提供：

| 属性 | 行为 |
| --- | --- |
| `aac.home` | AAC 数据目录覆盖值。未设置或为空白时使用 `${user.home}/.aac`；设置后使用该目录。日志位于其 `logs/` 子目录，配置和 profile 也以此目录为根。 |
| `aac.extendClassPath` | 仅影响 `premain` 的 agent JAR classpath 扩展。默认值为 `true`；值严格等于字符串 `false` 时关闭。Lunar host 会跳过此步骤。 |
| `aac.debug` | 由 `Boolean.getBoolean` 读取并设置 GameRuntime 的 debug/logging 标志；因此通常设置为 `-Daac.debug=true`。 |
| `aac.nolog` | 设为 `true`（不区分大小写）时关闭 agent 与 core 文件日志；例如 `-Daac.nolog=true`。周期统计的 stdout 输出不受此属性影响。 |
| `aac.runtime` | AAC 内部运行时分发槽，不是用户启动参数。`AacAgent.install` 注册 transformer 后，由 `GameBootstrap.attachToAgent()` 发布实现 `BiConsumer<String,Object>` 的 `GameRuntime`，再尝试重转换已加载类；注入字节码从此属性取得分发对象。 |
| `aac.chat` | 独立的内部聊天回调，类型为 `Function<String, Boolean>`。首次 client tick 触发 `CoreBridge.install` 时，若属性尚未设置才注册默认回调；回调把消息交给 `RootState.handleChatMessage`。返回 `true` 时取消发送。 |

安装时先注册 transformer，再发布 `aac.runtime`，最后尝试重转换已加载的目标类。热注入会在非 Lunar 环境尝试把 agent JAR 暴露给已加载的游戏类加载器。安装过程在同一 JVM 只执行一次。

## Hook 规格

[`HookSpec`](../modules/aac-agent/src/main/java/dev/aac/agent/HookSpec.java) 描述一条方法字节码插入规则，字段如下：

| 字段 | 含义 |
| --- | --- |
| `owner` | JVM 内部类名，使用斜杠分隔包名，不含 `.class`。 |
| `method` | 目标方法的运行时名称（`HookSpec` 字段名为 `methodName`）。 |
| `descriptor` | JVM 方法描述符；也可用 `*` 匹配该名称的任意描述符。 |
| `point` | `ENTRY` 在方法入口执行；`BEFORE_RETURN` 在每个返回指令前执行。当前 1.8.9 计划使用 `ENTRY`。 |
| `hook` | 逻辑分发名（字段 `hookName`），不是游戏类中的 Java 方法调用。 |
| `hookDescriptor` | 普通通知为 `(Ljava/lang/Object;)V`，聊天拦截为 `(Ljava/lang/String;)Z`。 |
| `objectArgs` | JVM 局部变量槽位数组。补丁只读取 `objectArgs[0]`。普通通知未指定槽位时传 `null`。 |
| `chatSend`、`returnsBoolean` | `HookSpec.chatSend` 将两者都设为 `true`。`BytecodePatcher` 根据 `chatSend` 选择聊天拦截逻辑。 |

### 1.8.9 注入目标

[`AacAgent.buildSpecs()`](../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java) 按 owner 汇总候选规则，[`HookPlan`](../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java) 提供映射目标，[`BytecodePatcher`](../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java) 再匹配方法名和描述符。下表用规范名称表示映射目标，槽 0 是实例方法的 `this`，槽 1 是第一个显式参数。每个入口只传一个对象。

| 目标（owner#method） | descriptor | point | hook | 槽位与传入对象 |
| --- | --- | --- | --- | --- |
| `ave#s`（OBF） | `()V` | `ENTRY` | `clientTick` | 0 · `Minecraft` |
| `net/minecraft/client/Minecraft#func_71407_l`（SRG） | `()V` | `ENTRY` | `clientTick` | 0 · `Minecraft` |
| `net/minecraft/client/Minecraft#runTick`（Lunar） | `()V` | `ENTRY` | `clientTick` | 0 · `Minecraft` |
| `net/minecraft/client/gui/GuiScreen#handleInput`（Lunar 计划中通过 SRG 映射解析的方法） | `()V` | `ENTRY` | `guiInput` | 0 · `GuiScreen` |
| `net/minecraft/client/gui/GuiIngame#renderGameOverlay` | `(F)V` | `ENTRY` | `guiRender` | 0 · `GuiIngame` |
| `net/minecraft/client/gui/GuiScreen#drawScreen` | `(IIF)V` | `ENTRY` | `guiRender` | 0 · `GuiScreen` |
| `net/minecraft/client/renderer/BlockRendererDispatcher#renderBlock` | `(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockPos;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/WorldRenderer;)Z` | `ENTRY` | `renderBlock` | 1 · 方块状态 `IBlockState` |
| `net/minecraft/client/renderer/BlockRendererDispatcher#renderBlock` | `(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockPos;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/WorldRenderer;)Z` | `ENTRY` | `renderBlockPos` | 2 · 方块位置 `BlockPos` |
| `net/minecraft/client/renderer/entity/RenderManager#doRenderEntity` | `(Lnet/minecraft/entity/Entity;DDDFFZ)Z` | `ENTRY` | `renderEntity` | 1 · 待渲染的 `Entity` |
| `bew#e`（OBF）/ `net/minecraft/client/entity/EntityPlayerSP#func_71165_d`（SRG） | `(Ljava/lang/String;)V` | `ENTRY` | `chatSend` | 1 · 原始消息 `String` |
| `IlllIIIIlllIIIllllIIlIllI#IllIIIIllIIlIIIllIIllIlll`（CheatBreaker） | `(Ljava/lang/String;)V` | `ENTRY` | `chatSend` | 1 · 原始消息 `String` |
| `IlIIIlIlIllIllIllIIllIlIl#IlIIlIllIlIIIlIlIlllllIlI`（CB tick） | `()V` | `ENTRY` | `clientTick` | 0 · `Minecraft` |
| `IlIIIlIlIllIllIllIIllIlIl#IlIIlIIIllIIIlIllIIllIIlI`（CB runGameLoop） | `()V` | `ENTRY` | `clientRender` | 0 · `Minecraft` |

HUD、GUI 绘制和世界渲染均注册 OBF、SRG、NAMED 三套目标。`HookPlan.worldRender1889` 的 `renderBlock` 与 `renderBlockPos` 共用 `BlockRendererDispatcher#renderBlock`：分别从槽 1 传 `IBlockState`、从槽 2 传 `BlockPos`；`renderEntity` 从槽 1 传 `RenderManager#doRenderEntity` 的 `Entity`。SRG 下两个方法名分别为 `func_175018_a` 和 `func_147939_a`；OBF 完整签名分别为 `bgd#a(Lalz;Lcj;Ladq;Lbfd;)Z` 和 `biu#a(Lpk;DDDFFZ)Z`。CheatBreaker 聊天目标的依据和调用路径见[聊天 hook 调查](CB_CHAT_HOOK.md)。

## 内联分发字节码约定

[`BytecodePatcher`](../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java) 将分发逻辑直接写入游戏方法。新增指令只引用 JDK 类型，通过 `System.getProperties().get(...)` 取得回调对象。两条分发路径都不得引用 AAC 类，也不直接调用 [`Hooks`](../modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java)，这样游戏类加载器无需解析 AAC 类型。

### 普通通知（`aac.runtime`）

`BytecodePatcher.emit` 通过常量属性键 `aac.runtime` 取出分发对象，将逻辑名称和表中指定的对象传给 `BiConsumer`，等价于以下调用。当前源码直接使用明文键，没有字符拆分或运行时拼接机制。

```java
((BiConsumer) System.getProperties().get("aac.runtime")).accept(hookName, arg);
```

此路径要求 `aac.runtime` 已注册且类型正确。世界渲染分发为 `accept("renderBlock", blockState)`、`accept("renderBlockPos", blockPos)` 和 `accept("renderEntity", entity)`；前两个通知由同一个 `renderBlock` 方法的两个入口插入点产生。通知没有返回值，原方法继续执行并自行返回布尔值。

### 聊天拦截（`aac.chat`）

[`AacAgent.buildSpecs()`](../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java) 为 vanilla/Forge 的 `EntityPlayerSP#sendChatMessage(String)V` 注册 OBF（`bew#e`）和 SRG（`net/minecraft/client/entity/EntityPlayerSP#func_71165_d`）目标，也为 CheatBreaker 注册 `IlllIIIIlllIIIllllIIlIllI#IllIIIIllIIlIIIllIIllIlll(Ljava/lang/String;)V`（owner、method、descriptor 与槽位见上表）。CB 目标由[聊天 hook 调查](CB_CHAT_HOOK.md)中的字节码调用链定位。首次客户端 tick 时，[`CoreBridge.install`](../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java) 在安装适配器前检查明文属性键 `aac.chat`。若该属性为空，就注册一个 `Function<String, Boolean>`，将消息交给 [`RootState.handleChatMessage`](../modules/aac-core/src/main/java/dev/aac/core/RootState.java)；已有属性会保留。

`BytecodePatcher.emitChat` 在原方法入口生成条件返回。它从槽 1 读取原始字符串，使用明文键 `aac.chat` 取得 `Function` 并调用 `apply(message)`；仅当结果为 `Boolean.TRUE` 时执行 `RETURN`，取消本次发送。属性缺失、返回 `false` 或 `null`，以及读取属性或调用回调时抛出 `Throwable`，都会继续执行原方法。属性值若不是 `Function`，强制类型转换抛出的异常也由注入代码捕获，原方法照常继续。

### 本地命令

[`RootState.handleChatMessage`](../modules/aac-core/src/main/java/dev/aac/core/RootState.java) 在消息为 `null`、命令注册表缺失或正在处理另一条命令时直接返回 `false`。它对其余消息调用 `trim()` 去掉首尾空白。只有以 `.` 开头且长度至少为 2 的文本才会交给 `CommandRegistry.dispatch(trimmed, '.')`；普通聊天和单独的 `.` 都按原样放行。

| 命令 | 别名 | 行为 |
| --- | --- | --- |
| `.help` | `.h`、`.?` | 列出内置命令。 |
| `.toggle <module>` | `.t` | 切换指定模块的开关。 |
| `.modules` | `.list` | 列出模块及其开关状态。 |
| `.profile [name]` | `.p` | 无参数时列出配置，指定名称时切换到已有配置。 |
| `.lang [id]` | `.language` | 无参数时显示当前语言 ID，指定 ID 时切换语言。 |

分发前，`RootState` 将 `chatHandling` 设为 `true`。如果反馈非空且已绑定游戏 API，就调用 `GameApi.sendChat(feedback)`；该调用可能再次进入聊天 hook，此时重入保护直接返回 `false`，让反馈按正常路径继续发送，避免重复执行命令。`finally` 负责清除标记。

处理正常结束时返回 `true`，即使是未知命令也会拦截原文。如果 `handleChatMessage` 捕获到分发或发送反馈时抛出的异常，也会返回 `false`。

## GameRuntime → CoreBridge → RootState 事件流

[`GameRuntime`](../modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java) 通过 `GameBootstrap.attachToAgent()` 注册到 `aac.runtime`。`GameRuntime.accept(name, arg)` 把普通通知交给 `onHook`，当前处理以下七个普通通知 hook：

| hookName | 作用 |
| --- | --- |
| `clientTick` | `onClientTick` 记录 Minecraft 实例，首次 tick 调用 `CoreBridge.install(mc)`，每次 tick 都调用 `CoreBridge.tick(mc)`。 |
| `clientRender` | 增加 `renders` 计数并调用 `CoreBridge.overlay(arg)`。 |
| `guiRender` | 增加 `overlays` 计数并调用 `CoreBridge.overlay(arg)`。 |
| `guiInput` | 增加 `guiInputs` 计数。 |
| `renderBlock` | `CoreBridge.renderBlock` 将方块状态传给 `Adapter.onRenderBlock`。 |
| `renderBlockPos` | `CoreBridge.renderBlockPos` 将同一 `renderBlock` 调用的 `BlockPos` 参数传给 `Adapter.onRenderBlockPos`。 |
| `renderEntity` | `CoreBridge.renderEntity` 将实体传给 `Adapter.onRenderEntity`。 |

`chatSend` 是独立的第八个逻辑 hook 名，走 `aac.chat` 函数协议，不进入 `GameRuntime.onHook`；回调返回 `true` 才取消原发送。

世界渲染回调直接传递原对象。参数为 `null` 或没有可用的 `Adapter` 时，`CoreBridge` 跳过回调。`VanillaBridge` 统计方块渲染调用次数，并按对象身份去重收集实体。

`CoreBridge` 通过 Minecraft 对象的类名选择 `VanillaBridge` 或 `CbBridge`，反射加载并缓存 adapter。adapter 安装时创建/绑定游戏 API，设置 `RootState` 的 `GameApi`、环境并启动 root；每个客户端 tick 则由桥接层更新游戏快照并驱动 `RootState.tick()`。Core 在每 tick 对 `GameApi` 调用 `EventDetector.poll()`，根据状态变化产生事件，再分发给模块。

`EventDetector` 的规则是：

- `active = game.inGame() && game.inWorld()`。`active` 从 `false` 变 `true` 发出一次 `worldJoin`；从 `true` 变 `false` 发出一次 `worldLeave`。首次有效 poll 若已在世界内也会产生 join。`game == null` 时不产生事件；读取 in-game/world 状态抛出 `RuntimeException` 时视为不在世界。
- 仅在 `active` 时检查伤害和攻击。`playerHurtTime()` 大于上一 tick 记录值时发出 `damaged`；随后更新记录值。它检测数值上升，不要求从零开始。
- `attackKeyDown()` 从上一 tick 的 `false` 变为当前 `true` 时发出一次 `attacked`；按住期间不重复，释放后再次按下可再触发。
- 离开世界时将 hurt time 和攻击键历史重置为 `0/false`。读取 hurt time 或攻击键若抛出 `RuntimeException`，本轮不继续处理并同样重置两项历史。`reset()` 清空所有历史且不发事件。

每轮 `poll()` 复用同一个 `Events` 对象，先清空再填写；调用者须在下一次 poll 前读取字段。`RootState.tick()` 先处理 world join/leave（两者互斥分支），再分别处理 damage、attack，最后调用模块 tick。

## 日志与统计

agent 日志写入 UTF-8 的 `agent.log`，运行时/core 日志写入 `aac.log`。默认目录分别为 `~/.aac/logs/agent.log` 和 `~/.aac/logs/aac.log`；设置非空 `aac.home` 后分别为 `<aac.home>/logs/agent.log` 与 `<aac.home>/logs/aac.log`。agent 日志包含时间戳、级别和安装/转换消息；core 日志包含时间、线程名和级别，文件超过约 1 MiB 时滚动到 `aac.log.1`。

`GameBootstrap` 启动 daemon 统计线程；线程每 5 秒向 stdout 打印一行 `[AAC] ...`。字段含义：

| 字段 | 含义 |
| --- | --- |
| `started` | 首次 client tick 是否已触发 runtime 初始化。 |
| `ticks` | 已分发到 GameRuntime 的 client tick 次数。 |
| `renders` | `clientRender` hook 次数。 |
| `overlays` | `guiRender` hook 次数。 |
| `guiInputs` | `guiInput` hook 次数。 |
| `avgTickMs` | 有效相邻 tick 间隔的平均毫秒数，保留两位小数；无样本时为 `0.00`。 |
| `mc` | 最近一次 tick 收到的 Minecraft 对象运行时类名；尚无对象时为 `null`。 |

例如：

```text
[AAC] started=true ticks=120 renders=360 overlays=120 guiInputs=0 avgTickMs=50.00 mc=net.minecraft.client.Minecraft
```
