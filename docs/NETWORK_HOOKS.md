# AAC 1.8.9 网络 Hook

当前 agent 提供两个同步 `ENTRY` 通知。出站覆盖 `NetworkManager.sendPacket(Packet)`，入站只覆盖 `NetHandlerPlayClient.handleChat(S02PacketChat)`。两者都传入局部变量槽 1 的原包对象。**本版仅通知**，没有注册 `aac.packetCancel`，也不缓存、替换或重发包。

## 1.8.9 映射与选点

[HookPlan.network1889][plan] 按下表生成目标，[AacAgent.buildSpecs][agent] 同时装配三套候选。匹配时检查完整的 owner、方法名和 JVM 描述符。NAMED 是 Lunar 使用 MCP 名称时的候选，实际命中取决于加载器交给 transformer 的类。

| 命名空间 | `packetSend` | `packetReceive` |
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
| `aac.packetReceive` | `BiConsumer<String, Object>` | `accept("packetReceive", chatPacket)` |

[BytecodePatcher][patcher] 内联读取属性、检查类型并调用 JDK 接口。新增指令无需解析 AAC 类。属性缺失、类型错误、读取或回调抛出 `Throwable` 时继续原方法，原方法自己的异常仍正常传播。两个属性各自独立，不回退到 `aac.runtime`，也不经过 [聊天命令协议](PROTOCOL.md) 的 `aac.chat`。可用 [Hooks.packetSend / packetReceive][hooks] 直接测试监听器。两条属性键同时用作类级重复插桩标记。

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

## 参考实现与后续接入

DarkClient 的 `client/src/net/mod.rs` 在当前连接的 Netty `packet_handler` 前安装 `dark_handler`，重连时重新绑定。其 `client/java/DarkChannelHandler.java` 将 `write` 和 `channelRead` 分别交给 native 回调。Rust 层通过 `client/src/net/packet/mod.rs` 识别关心的包，由已启用模块处理，返回原对象、重建对象或 `null`（丢弃）。异常时保留原包。AAC 借鉴双向分发和异常放行，当前协议没有返回值。

OpenCommunity 的 `runtime/src/game/classes/Player.cpp` 中，`Player::SendPacket` 通过 `Mapper` 解析 `sendQueue`、`Packet` 描述符与 `addToSendQueue`。可借鉴它按命名空间查找成员的做法，把游戏对象解析留给桥接层。

### 下一步接入 VanillaBridge

1. 在 [VanillaBridge.install][bridge] 绑定游戏对象后发布两个监听器。属性为 JVM 全局共享，回调在调用方线程执行，参数不含连接或 `NetworkManager`。仅处理能确认属于当前客户端会话的目标包。网络线程只采集必要信息，通过有界队列交给客户端 tick，避免阻塞或跨线程读取游戏状态。
2. 现有 `updatePacketDecisions()` 只做诊断。可先按真实出站通知记录 `System.nanoTime()`，在客户端线程把时间戳交给启用的 [BlinkModule.onPacket][blink]。由 [FakeLagModule.shouldLag][lag] 和 `lagMillis()` 评估延迟，注意毫秒和纳秒的换算。仅通知阶段不要重发已放行的包。
3. 真正延迟或过滤发送需要另行实现同步取消判定，并在确认能接管本次发送后才取消。届时由桥接层维护按连接隔离的有界包队列，将 `BlinkModule.due(now)` 的时间戳与队列对应，按序释放，防止重发再次入队。关闭模块、切换世界或断线时清理状态，禁止跨连接重放。

### 尚未验证的客户端

- **CheatBreaker** 的[聊天调用链](CB_CHAT_HOOK.md)只提供特定构建的线索。通用网络入口仍待单独映射，`network1889(CB)` 返回空计划。
- **Lunar** 的类加载器、Mixin 和反射可见的成员名可能有差异。需检查实际类名、方法描述符、调用路径和回调次数，并用游戏类加载器解析包类型。当前已核对 Vanilla 字节码及三套映射计划，尚未做客户端联机验证。

[plan]: ../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java
[agent]: ../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java
[patcher]: ../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java
[hooks]: ../modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java
[srg]: ../mapping/1.8.9/mcp_to_srg.tsv
[obf]: ../mapping/1.8.9/mcp_to_obf.tsv
[bridge]: ../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java
[blink]: ../modules/aac-core/src/main/java/dev/aac/core/modules/BlinkModule.java
[lag]: ../modules/aac-core/src/main/java/dev/aac/core/modules/FakeLagModule.java
