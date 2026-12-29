# CheatBreaker 1.8.9 聊天发送 Hook 调查

> 注：本页混淆名与行号对应 CB 2026.11.0；2026.12.3（当前构建）的新名见 [cb_2026_12_3.tsv](../mapping/1.8.9/cb_2026_12_3.tsv) 与 `CbNames`，旧名作为兼容表保留。

## 结论

`HookPlan.cheatbreakerChat1889()` 已包含 CB 2026.11.0 和 2026.12.3 的 `chatSend` 目标。两版均有目标类插桩记录。2026.11.0 的静态分析显示，普通聊天框和子类最终调用同一个玩家实例方法。两个构建的游戏内输入和命令处理都待手测。

| HookSpec 字段 | 2026.11.0 取值 | 依据 |
| --- | --- | --- |
| owner | IlllIIIIlllIIIllllIIlIllI | 玩家直接父类声明该方法。 |
| method | IllIIIIllIIlIIIllIIllIlll | 聊天框路径调用同一玩家方法。 |
| descriptor | (Ljava/lang/String;)V | 方法接收一个 String，返回 void。 |
| argumentSlot | 1 | 槽 0 是 this，字符串参数位于槽 1。 |
| point | ENTRY | hook 位于玩家发送方法入口。 |
| hook | chatSend | HookPlan.cheatbreakerChat1889() 使用的 hook 名称。 |

~~~java
new Target("IlllIIIIlllIIIllllIIlIllI",
        "IllIIIIllIIlIIIllIIllIlll",
        "(Ljava/lang/String;)V",
        HookSpec.Point.ENTRY,
        "chatSend");
~~~

## agent 接线状态

HookPlan.cheatbreakerChat1889() 已声明上述目标；[AacAgent.buildSpecs()](../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java) 已调用 addChat(specs, HookPlan.cheatbreakerChat1889())。因此 CB 规格包含 tick、游戏循环和聊天发送三类入口。

[2026.12.3 离线冷启动](CB_REMAP_2026_12_3.md)与[原生热注入](NATIVE_INJECTION.md)均记录了聊天目标类的 `patched`。这些记录没有覆盖官方启动器或实际聊天输入。CB 也没有通用的入站 `chatReceive` 回调。

2026-12-29 的 CB 2026.11.0 实测日志记录如下。

~~~text
agent.log: patched IlllIIIIlllIIIllllIIlIllI (1 hook spec(s))
~~~

该行证明目标类应用了一个 hook spec。2026-12-29 CB 热 attach 记录也包含同一聊天类 `patched`、Minecraft 类 `patched`、`retransformed 2 class(es)`，以及桥接/overlay ready 和增长中的 ticks/renders。它们证明插桩和初始化，不证明 hook 因实际键盘输入而命中，也不能证明命令拦截、普通聊天发送或反馈显示已端到端通过。完整记录见 [VERIFICATION_LOG.md](VERIFICATION_LOG.md)。

## 从键盘到玩家的静态路径

| 类与方法 | 观察 |
| --- | --- |
| Minecraft IlIIIlIlIllIllIllIIllIlIl.IlIIlIllIlIIIlIlIlllllIlI()V | 创建聊天框并调用其显示方法。 |
| 聊天框 IlIIIlIllIlIlIlIlIIIIIIll(CI)V | 回车时取得输入框文本、去首尾空白、跳过空串，再调用继承的发送方法。 |
| GUI 基类发送方法 | 读取 Minecraft 的玩家字段并调用玩家发送方法。 |
| 聊天框子类 IlIlllIlIIIllIlIIllIlIIII.IlIIIlIllIlIlIlIlIIIIIIll(CI)V | 也直接取得玩家并调用同一玩家发送方法，因此只在 GUI 基类入口拦截会漏掉该路径。 |
| 玩家 IlllIIIIlllIIIllllIIlIllI.IllIIIIllIIlIIIllIIllIlll(String)V | 先分发本地前置对象，再在放行路径构造聊天包并交给网络处理器。 |

## 运行时验证边界

进入 CB 世界后，在聊天栏分别输入普通文本和本地命令，核对以下事实：

1. agent hook 是否命中玩家发送方法。
2. 本地命令是否进入 AAC 命令处理。
3. 被处理的本地命令是否继续进入原始聊天包构造路径。
4. 普通聊天是否按原方法继续发送。
5. AAC 反馈是否在 CB 内显示。

当前 CbBridge.chat(String) 为空实现；聊天发送入口由 agent 的 chatSend hook 提供，不能用 CbBridge.chat(String) 的空实现判断 agent 是否插桩。实机输入记录仍未完成。

