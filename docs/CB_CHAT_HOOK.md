# CheatBreaker 1.8.9 聊天发送 Hook 调查

## 结论

**本版补丁可静态定位聊天发送入口。** 普通聊天框和它的一个子类在回车时都调用本地玩家直接父类的同一实例方法。该方法把收到的字符串传给聊天包构造器，再把包交给网络处理器。建议只在这个方法入口拦截一次。

| HookSpec 字段 | 本版取值 | 依据 |
| --- | --- | --- |
| `owner` | `IlllIIIIlllIIIllllIIlIllI` | 声明方法的类，也是 Minecraft 玩家字段的声明类型 |
| `method` | `IllIIIIllIIlIIIllIIllIlll` | 两处 GUI 的 `invokevirtual` 指向同一个方法 |
| `descriptor` | `(Ljava/lang/String;)V` | `javap -p -s` 显示为 `public void` 实例方法 |
| `argumentSlot` | `1` | 槽 0 为 `this`，偏移 4 和 34 均执行 `aload_1` |
| `point` | `ENTRY` | 位于 CB 自身的事件分发和构包之前 |

```java
HookSpec.chatSend("IlllIIIIlllIIIllllIIlIllI", "IllIIIIllIIlIIIllIIllIlll")
```

旧文档查询的 `IlIIIlIlIIlllIIlIllllIlIlI` 多了一个小写 `l`。正确的运行时类名 `IlIIIlIlIIlllIIlIlllIlIlI` 长 25 个字符，解包目录和补丁中都有。它直接继承上述 `owner`，自身没有声明 `(Ljava/lang/String;)V` 方法。此前检查的 `IllIIllIlIllllllllIlIlIlI` 在继承链更上层。

**已接入 CB 聊天 hook（2026-12-29）：** AacAgent.buildSpecs() 已加入 HookPlan.cheatbreakerChat1889()（owner IlllIIIIlllIIIllllIIlIllI，method IllIIIIllIIlIIIllIIllIlll，descriptor (Ljava/lang/String;)V，argumentSlot 1，ENTRY，chatSend）；CB 1.8.9 实测 agent.log 显示 patched IlllIIIIlllIIIllllIIlIllI (1 hook spec(s))。发送 .help 等本地命令时由 aac.chat Function 拦截并阻止聊天包；普通聊天放行。 `AacAgent.buildSpecs()` 目前只对 OBF、SRG 调用 `addChat`，`HookPlan.cheatbreaker1889()` 仅列出 tick 和游戏循环。本次未修改 agent，未启动 CB 验证。

## 从键盘到玩家的证据

下表偏移均为对应方法内的十进制字节码偏移。类的角色依据调用关系判断，混淆名可用文末命令复核。

| 类与方法 | 偏移与观察 |
| --- | --- |
| Minecraft `IlIIIlIlIllIllIllIIllIlIl.IlIIlIllIlIIIlIlIlllllIlI()V` | 1977、1981 创建无参聊天框，2015、2030 创建带 String 参数的同一类。1984、2033 均调用参数类型为 `IlIIIllIlIIIlIIIlIIIlllIl` 的显示方法。 |
| GUI 基类 `IlIIIllIlIIIlIIIlIIIlllIl.IlllllIIlIIIlllIIIllIIIII()V` | 0、4、8 读取 LWJGL 的字符、键码及按键状态，27 虚调用 `IlIIIlIllIlIlIlIlIIIIIIll(CI)V`。 |
| 聊天框 `IlllIllIIlIllIllIllllIIll`，直接继承该 GUI 基类 | `<init>(Ljava/lang/String;)V` 在 47–48 把参数写入 String 字段 `IlIIIIlIIlIlIlIllllIlIllI`。`IllIIlIlIlllIllIlIlllIlll()V` 在 27–55 创建并保存输入框 `IllIlIlIIlIllllIIIlIIllII`，88–91 将初始文本传给它。 |
| 聊天框 `IlIIIlIllIlIlIlIlIIIIIIll(CI)V` | 89–98 比较键码 28、156，匹配时跳到 221。225 取输入框文本，228 调 `trim()`，231 存入槽 3。233–236 跳过空串，240–241 把非空文本传给继承的 `IlIlIllllIIIllIlIlIIlIllI(Ljava/lang/String;)V`。 |
| GUI 基类 `IlIlIllllIIIllIlIlIIlIllI(Ljava/lang/String;)V` | 1–3 转交原字符串和 `true`，调用 `IlIIllllIIIIIlIIIIllIIIll(Ljava/lang/String;Z)V`。 |
| GUI 基类 `IlIIllllIIIIIlIIIIllIIIll(Ljava/lang/String;Z)V` | 0–15 按布尔参数更新历史。22 从 Minecraft 读取字段 `IlllllIIlIIIlllIIIllIIIII:LIlllIIIIlllIIIllllIIlIllI;`，25 加载字符串，26 调用表中的玩家发送方法。 |
| 聊天框子类 `IlIlllIlIIIllIlIIllIlIIII.IlIIIlIllIlIlIlIlIIIIIIll(CI)V` | 13–22 同样比较 28、156。38–49 取文本、去首尾空白并判空，56 取玩家，59–60 直接调用同一玩家方法。只拦截 GUI 基类的单参数方法会漏掉这条路径。 |

## 从玩家到发送队列的证据

| 类与方法 | 偏移与观察 |
| --- | --- |
| `IlllIIIIlllIIIllllIIlIllI.IllIIIIllIIlIIIllIIllIlll(Ljava/lang/String;)V` | 0–5 用槽 1 创建 `IlIllIllIllllIlllIllIllII`，16 分发该对象。20 调布尔方法，23 的 `ifne 41` 在结果为真时直接返回。这个对象只参与前置判断。 |
| 同一玩家方法的放行分支 | 27 取网络处理器，30 `new IllIllIllllIIllIllIIlllIl`，34 `aload_1`，35 `invokespecial <init>:(Ljava/lang/String;)V`，38 `invokevirtual IlIllIIIIIIlIIIIIIIIlllIl.IlIIIlIllIlIlIlIlIIIIIIll:(LIllllllIIlIllIIIIlIlIIllI;)V`，41 返回。 |
| 聊天包 `IllIllIllllIIllIllIIlllIl` | 实现包接口 `IllllllIIlIllIIIIlIlIIllI`。String 构造器在 5–20 检查长度，超过 100 时取 `substring(0, 100)`，23 写入字段。以 `IlIIlIIlIllllIIIIlIlllllI` 为参数的 `IlIIIlIllIlIlIlIlIIIIIIll` 在 2、5 取字段并写入缓冲区，`IlIIllllIIIIIlIIIIllIIIll` 在 2–7 按上限 100 读回该字段。 |
| 网络处理器 `IlIllIIIIIIlIIIIIIIIlllIl.IlIIIlIllIlIlIlIlIIIIIIll(LIllllllIIlIllIIIIlIlIIllI;)V` | 6–14 构造并分发另一个事件。18 取网络管理器，21–22 把原包传给其同名同签名方法。 |
| 网络管理器 `IlllIllllIlllllIIIlllIIlI.IlIIIlIllIlIlIlIlIIIIIIll(LIllllllIIlIllIIIIlIlIIllI;)V` | 1–4 调用 `IlIlIlIIlIIllIIIlllIIlIII()Z` 并分支，该检查在 11 调用 `Channel.isOpen`。通道可用时 8 处理积压队列，17 调度当前包。否则 34 取队列，41–46 将原包封装，49 调用 `Queue.add`。 |
| 网络管理器的出队与写入 | `IlIlllIIIlllllllIIIIlIllI()V` 在 45 调用 `Queue.poll`，63 调用上述调度方法。`IlIIIlIllIlIlIlIlIIIIIIll(Packet, GenericFutureListener[])` 在 77–82 判断事件循环，101 调 `Channel.writeAndFlush`，另一分支在 157 调 `EventLoop.execute`，对应 `IlIIlIllIlIllIIlIlllIlIlI.run()V` 在 33 写出。 |

因此 `IllIllIllllIIllIllIIlllIl` 具备 `C01PacketChatMessage` 的发送语义，`IlIllIIIIIIlIIIIIIIIlllIl` 对应客户端网络处理器。这里只确认这条调用链，未根据混淆名推定协议编号。

## 筛选范围和排除依据

- 用 Python 读取根级 3643 个 class 的常量池、父类、接口、字段和方法表，逐个与补丁同名条目比较，字节全部一致。直接继承上述 GUI 基类、声明非静态 String 字段并声明 `(CI)V` 的类有 15 个，其中仅上述聊天框还声明了 `<init>(Ljava/lang/String;)V`。
- 直接实现上述包接口且声明 String 单参构造器的类有 3 个。根级常量池中，只有上述玩家父类引用了所选聊天包的 String 构造器。选择依据是回车文本到发包的连续指令，不能仅凭构造器签名判断。
- 玩家父类另有两个同签名方法。`IllIIlIlIlllIllIlIlllIlll` 在 2 写字段、5 返回。`IlIIllllIIIIIlIIIIllIIIll` 在 79、121 构造文本组件，141 交给 `IlllIlllIIIllllllIlllIllI`。该类处理历史的方法 `IlIIIlIllIlIlIlIlIIIIIIll(Ljava/lang/String;)V` 在 36 比较末项、47 调用 `List.add`。这些调用均不构造上述聊天包。

## 只读复核命令

本次 `1.8.9.patch` 的 SHA-256 为 `c2c093e3988307bb631b7fcd1d0e4491a59ecb55e524102eb2b39f99de0e2ba8`。以下 PowerShell 命令按调用顺序输出声明、描述符和指令。补丁更新后应重新核对类名和偏移。

```powershell
$root = 'E:\personal\Temp\opencode\cb_patch'
$patch = 'C:\Users\66ccff\AppData\Roaming\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch'
Get-FileHash -LiteralPath $patch -Algorithm SHA256
(Get-ChildItem -LiteralPath $root -Filter '*.class' -File).Count
$playerClass = 'IlIIIlIlIIlllIIlIlllIlIlI'
javap -classpath $patch -p -s $playerClass
javap -classpath $root -p -s $playerClass
javap -classpath $root -p -c -s IlIIIlIlIllIllIllIIllIlIl
javap -classpath $root -p -c -s IlIIIllIlIIIlIIIlIIIlllIl IlllIllIIlIllIllIllllIIll IlIlllIlIIIllIlIIllIlIIII
javap -classpath $root -p -c -s IllIlIlIIlIllllIIIlIIllII IlllIlllIIIllllllIlllIllI
javap -classpath $root -p -c -s IlllIIIIlllIIIllllIIlIllI IlIllIllIllllIlllIllIllII
javap -classpath $root -p -c -s IllIllIllllIIllIllIIlllIl IllllllIIlIllIIIIlIlIIllI
javap -classpath $root -p -c -s IlIllIIIIIIlIIIIIIIIlllIl IlllIllllIlllllIIIlllIIlI IlIIlIllIlIllIIlIlllIlIlI
```

## 运行时验证边界

`HookSpec.chatSend` 把参数槽固定为 `objectArgs[0] = 1`。`BytecodePatcher.emitChat` 仅在 `aac.chat` 返回 `Boolean.TRUE` 时提前 `RETURN`。函数缺失或抛出异常时继续原方法，点号命令可能外发。普通聊天框在玩家方法之前已经处理历史，入口返回不会撤销该记录。

后续接入后，可在隔离测试环境分别输入普通文本和 `.help`，只记录方法命中次数、回调结果及本次调用是否到达偏移 35、38，不记录正文。普通文本在 CB 前置判断放行时应构包并提交一次。`.help` 在回调返回真时应在原方法第一条指令前返回，原消息不进入构包分支。反馈消息若另行发送，应按调用栈单独计数。
