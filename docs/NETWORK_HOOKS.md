# AAC 1.8.9 网络 Hook

在 `NetworkManager.sendPacket(Packet)` 入口，agent 先发出 `packetSend` 通知，再同步调用 `packetCancel`。只有判定返回 `Boolean.TRUE` 才直接执行 `RETURN`，跳过原方法体。入站在 `NetHandlerPlayClient.handleChat(S02PacketChat)` 入口先发出 `packetReceive` 通知，再调用 `chatReceive` 过滤判定；后者返回 `Boolean.TRUE` 时跳过原方法体。四个网络 hook 都传入局部变量槽 1 的原包对象。

## 1.8.9 映射与选点

[HookPlan.network1889][plan] 按下表生成目标，[AacAgent.buildSpecs][agent] 同时装配三套候选。匹配时检查完整的 owner、方法名和 JVM 描述符。NAMED 是 Lunar 使用 MCP 名称时的候选，实际命中取决于加载器交给 transformer 的类。

| 命名空间 | `packetSend` 和 `packetCancel` 共用的目标 | `packetReceive` 和 `chatReceive` 共用的目标 |
| --- | --- | --- |
| Vanilla · OBF | `ek#a(Lff;)V` | `bcy#a(Lfy;)V` |
| Forge · SRG | `net/minecraft/network/NetworkManager#func_179290_a(Lnet/minecraft/network/Packet;)V` | `net/minecraft/client/network/NetHandlerPlayClient#func_147251_a(Lnet/minecraft/network/play/server/S02PacketChat;)V` |
| NAMED | `net/minecraft/network/NetworkManager#sendPacket(Lnet/minecraft/network/Packet;)V` | `net/minecraft/client/network/NetHandlerPlayClient#handleChat(Lnet/minecraft/network/play/server/S02PacketChat;)V` |

在 [mcp_to_srg.tsv][srg] 和 [mcp_to_obf.tsv][obf] 中，用 MCP owner、方法名和完整描述符查询 `M` 行。两表第 19957 行是单参数 `sendPacket`，第 17397 行是 `handleChat`。两表的 `C` 行末列均为混淆类名，分别可查到 `NetHandlerPlayClient → bcy`（586）、`NetworkManager → ek`（1729）、`Packet → ff`（1745）和 `S02PacketChat → fy`（1802）。构造 OBF 目标时同时换算 owner 和参数类型，SRG 保留 MCP 类名。

在仓库根目录用 PowerShell 复查这两组签名及相邻候选。

```powershell
$tables = 'mapping/1.8.9/mcp_to_srg.tsv', 'mapping/1.8.9/mcp_to_obf.tsv'
$patterns = '^C\t.*/(NetworkManager|NetHandlerPlayClient|Packet|S02PacketChat)\t',
            '^M\t.*/(NetworkManager|NetHandlerPlayClient)\t(sendPacket|addToSendQueue|dispatchPacket|channelRead0|handleChat)\t'
Select-String -LiteralPath $tables -CaseSensitive -Pattern $patterns |
    ForEach-Object { "$($_.Filename) $($_.LineNumber) $($_.Line)" }
```

### 一次通知代表什么

- **出站** 记录一次发送请求。1.8.9 的 `NetHandlerPlayClient` 对应方法叫 `addToSendQueue(Packet)`（第 17381 行，SRG `func_147297_a`）。本地 Vanilla JAR 中 `bcy#a(Lff;)V` 在偏移 5 转调 `ek#a(Lff;)V`，只挂后者可避免同一条调用链重复通知。此时包可能稍后才入队或写出。带 `GenericFutureListener` 的重载（第 19958 行）和 `dispatchPacket`（第 19959 行）均未注册。
- **入站** 记录一次聊天处理方法调用。两表未给出 `NetworkManager#channelRead0` 的完整映射。选用有明确映射的聊天入口，其他入站包不触发。原版 `bcy#a(Lfy;)V` 在偏移 6 调用 `fh#a(Lff;Lep;Lod;)V`（`PacketThreadUtil.checkThreadAndEnqueue`）。跨线程时 `fh$1.run` 会让同一个包重新进入处理流程。一次聊天包可能在网络线程和客户端线程各通知一次。若需按包计数，可只消费客户端线程上的通知。

上述调用链可用 `javap -classpath <1.8.9.jar> -p -c -s bcy ek fh 'fh$1' fy` 复核。入口通知发生在原方法的线程检查和业务判断之前。

## 运行时契约

| `System.getProperties()` 键 | 类型 | 同步调用 |
| --- | --- | --- |
| `aac.packetSend` | `BiConsumer<String, Object>` | `accept("packetSend", packet)` |
| `aac.packetCancel` | `Function<Object, Boolean>` | `apply(packet)` |
| `aac.packetReceive` | `BiConsumer<String, Object>` | `accept("packetReceive", chatPacket)` |
| `aac.chatReceive` | `Function<Object, Boolean>` | `apply(chatPacket)`；返回 `Boolean.TRUE` 时 `handleChat` 入口直接 `RETURN` |

[BytecodePatcher][patcher] 内联分发只引用 JDK 类型。四个属性相互独立，属性键也用作类级重复插桩标记。通知失败仍会执行后续判定。判定属性缺失、类型错误、读取或回调抛出 `Throwable`，以及返回 `false`、`null` 或非布尔值时均放行。原方法自身的异常正常传播。可用 [Hooks][hooks] 的同名方法直接测试。

[CoreBridge.install][coreBridge] 在非 CheatBreaker 客户端用 `putIfAbsent` 安装四个回调，保留已有监听器。出站取消函数调用当前 `Adapter.cancelPacketSend`；入站过滤函数调用 `Adapter.filterReceivedChat`。两者都不经过 `GameRuntime`、`aac.runtime` 或 [聊天命令协议](PROTOCOL.md) 的 `aac.chat`。适配器缺失、未实现、抛出异常或包为空时默认放行。外部函数若返回 `true`，须自行处理被取消的发送或聊天包。

### ChatFilterModule 接线

`VanillaBridge.filterReceivedChat` 已将 `chat_filter` 的启用状态、`filterOwn()`、`matches()` 和 `apply()` 接到 `aac.chatReceive`。桥接层通过 `NameResolver` 读取 `S02PacketChat.getChatComponent()`，必要时回退到 `chatComponent` 字段，再从聊天组件读取 `getUnformattedText()` 或 `getFormattedText()`。

`HIDE` 模式在匹配时取消入站包：`apply(text)` 结果为空时返回 `true`。CB 的 `CENSOR` 通过覆写 `S02PacketChat.chatComponent` 字段为新的 `ChatComponentText` 实现（安全写入失败时回退取消/HIDE）；Vanilla/Forge/Lunar 的取消型入口仍仅支持 `HIDE`。`filter_own=false` 时整个入站过滤判定放行，因为该入口无法可靠区分本地玩家回显和其他玩家消息。接线覆盖 Vanilla、Forge、NAMED/Lunar 与 CB。

运行时应发布对象，不能用字符串启动参数代替。以下示例只统计方法进入次数。每个属性只容纳一个监听器，由安装方保存引用并在卸载时移除自己的实例。

```java
java.util.Properties properties = System.getProperties();
java.util.concurrent.atomic.AtomicLong sends = new java.util.concurrent.atomic.AtomicLong();
java.util.concurrent.atomic.AtomicLong chats = new java.util.concurrent.atomic.AtomicLong();
java.util.function.BiConsumer<String, Object> onSend = (name, packet) -> sends.incrementAndGet();
java.util.function.BiConsumer<String, Object> onReceive = (name, packet) -> chats.incrementAndGet();
properties.putIfAbsent("aac.packetSend", onSend);
properties.putIfAbsent("aac.packetReceive", onReceive);

// 卸载时
properties.remove("aac.packetSend", onSend);
properties.remove("aac.packetReceive", onReceive);
```

## VanillaBridge 与 CbBridge 延迟及重发

[VanillaBridge][bridge] 和 [CbBridge](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) 都为 Blink 和 FakeLag 暂存真实出站包。通知仅统计方法进入次数，包括取消的请求和反射重发。判定只在客户端 tick 所在线程访问游戏对象和模块。其他线程的发送直接放行。

1. 桥接层按当前命名空间解析 `Minecraft.getNetHandler().getNetworkManager()`、`isChannelOpen()` 和单参数 `sendPacket(Packet)`，用游戏类加载器解析 `Packet`。无玩家或世界、连接关闭、反射绑定不可用或包类型不符时放行。
2. [Blink][blink] 启用时，每个接管的包调用一次 `onPacket(now)`。每个客户端 tick 调用 `due(now)`，按模型剩余的 `pending()` 数量释放队首对应的 Blink 等待项。模型优先释放超过 `max_packets` 的部分，随后释放等待时间**严格大于**当前窗口的部分。相同时间戳也按入队顺序处理。
3. [FakeLag][lag] 启用时调用 `shouldLag(inCombat, game)`，沿用受伤或瞄准目标并攻击的战斗判定。命中时仅采样一次 `lagMillis()`，转换成纳秒与入队时间比较。若 Blink 未启用且 FakeLag 未命中，立即放行。
4. 队列最多保存 **512** 个包引用及各自的入队时间。成功入队后才取消原发送。满时放行新包，已接管的包保留。两模块同时命中时只排队一次，等两项条件都满足后按 FIFO 重发。关闭某模块后，下一次 tick 解除该模块的等待条件。若队首的包迟迟未到期，后面的包也要等待。直接放行的包可能先发出。
5. 重发前核对世界和连接，反射调用同一 `NetworkManager.sendPacket(packet)`。重发期间 `flushing` 使取消回调放行，`finally` 恢复标志。世界或连接变化、断线、无法确认连接时清空旧队列。重发抛错时移除该包，不重试，以免重复写出。反射或重发故障每个桥接实例只警告一次。

Panic 会直接丢弃待发队列。入队检查抛错时会清空旧队列并放行当前包。Backtrack 独立保存最近 64 个位置样本，满时覆盖最旧样本，没有重发步骤。断线或世界对象直接替换时，核心先派发离开事件清空历史，再按需派发加入事件。

### 验证范围和限制

运行 `.\gradlew.bat :aac-agent:test :aac-game:test`。`PacketCancelQueueTest`、`PacketRenderHookWiringTest` 和 `CbBridgeHooksTest` 使用可控时钟和模拟连接验证断线、换世界、重连、满队列放行与失败包不重试。`StabilityTest` 检查历史满载、切世界和断线后的样本隔离。仍需实机验证映射、实际线程、联机时序和重连。回调仅携带包对象，无法判别同一客户端线程上其他 `NetworkManager` 发出的请求。队列保留原引用，入队后对象内容仍可能变化。

- **CheatBreaker** 的[聊天调用链](CB_CHAT_HOOK.md)只提供特定构建的线索。通用 `network1889(CB)` 返回空计划，CB 有单独的构建映射和 CbBridge 回调。模拟连接只覆盖桥接行为。
- **Lunar** 的类加载器、Mixin 和反射可见的成员名可能有差异。需检查实际类名、方法描述符、调用路径和回调次数，并用游戏类加载器解析包类型。当前已核对 Vanilla 字节码及三套映射计划，尚未做客户端联机验证。

[plan]: ../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java
[agent]: ../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java
[patcher]: ../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java
[hooks]: ../modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java
[coreBridge]: ../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java
[srg]: ../mapping/1.8.9/mcp_to_srg.tsv
[obf]: ../mapping/1.8.9/mcp_to_obf.tsv
[bridge]: ../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java
[blink]: ../modules/aac-core/src/main/java/dev/aac/core/modules/BlinkModule.java
[lag]: ../modules/aac-core/src/main/java/dev/aac/core/modules/FakeLagModule.java
