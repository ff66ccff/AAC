# Minecraft 聊天命令 Hook 方案

本文基于当前仓库实现、docs/PROTOCOL.md 和 mapping/1.8.9/mcp_to_srg.tsv、mapping/1.8.9/mcp_to_obf.tsv 编写。目标是把玩家在 Minecraft 聊天栏输入的 .toggle sprint 识别为 AAC 命令，交给 CommandRegistry，显示反馈，并阻止这条命令继续发送到服务器。

## 1. 当前命令层

### 1.1 解析与分发

CommandParser.parse(input, '.') 会去掉首尾空白；如果首字符是点号就去掉前缀；按任意空白字符切分；把命令标签转为小写，参数保留原始大小写；最后返回 Parsed(label, args)。它不支持引号包裹参数。

例如：

    .toggle sprint

会得到：

    label = "toggle"
    args  = ["sprint"]

CommandRegistry.dispatch(input, '.') 负责调用解析器、按名称或别名查找命令并执行。空输入返回 null；未知命令返回 Unknown command: <label>；处理器抛出 RuntimeException 时返回 Command failed: <label>。

### 1.2 BuiltinCommands 当前支持的命令

BuiltinCommands.create(Context) 注册了以下命令：

| 命令 | 别名 | 参数和行为 |
| --- | --- | --- |
| .toggle <module> | .t <module> | 通过 Context.modules() 查找模块并切换开关；缺参数返回 Usage: .toggle <module>。 |
| .modules | .list | 按 ModuleManager.all() 的注册顺序列出模块及状态，例如 sprint(on)。 |
| .profile [name] | .p [name] | 无参数列出 profile；有参数调用 switchProfile(name)。 |
| .lang [id] | .language [id] | 无参数返回当前语言；有参数调用 setLanguage(id)。 |
| .help | .h、.? | 返回固定帮助文本：Commands: help, toggle, modules, profile, lang。 |

模块名和命令标签均按不区分大小写处理。.toggle sprint 的正常结果是 toggled sprint on 或 toggled sprint off。

### 1.3 Context 接口

BuiltinCommands.Context 的完整接口是：

    ModuleManager modules();
    List<String> profiles();
    boolean switchProfile(String name);
    Language language();
    boolean setLanguage(String languageId);

这组接口是命令层需要的最小状态抽象：

- modules() 提供模块查找、遍历和切换；
- profiles() 提供可列出的 profile 名称；
- switchProfile(name) 表示切换是否成功；
- language() 返回当前 Language；
- setLanguage(languageId) 表示语言切换是否成功。

当前 RootState 还没有直接实现这个接口：RootState.profiles() 返回 ProfileStore，RootState.switchProfile(String) 返回 void，而 RootState.setLanguage 接收 Language。所以接线时需要适配层，不能直接把 RootState 强转成 BuiltinCommands.Context。适配层还应在 RootState.start() 完成后再创建或使用，避免 ProfileStore 尚未初始化。

## 2. 从聊天栏到 CommandRegistry

目标链路是：

    聊天栏输入 ".toggle sprint"
            |
            v
    EntityPlayerSP.sendChatMessage(String)
            |
            v
    AAC chat hook 读取原始字符串
            |
            +-- 不是 "." 开头：放行原始 Minecraft 聊天流程
            |
            +-- 是 "." 开头：CommandRegistry.dispatch(text, '.')
                                          |
                                          v
                             RootState / BuiltinCommands.Context
                                          |
                                          v
                             GameApi.chat(feedback) 显示结果
                             并返回 handled=true，阻止原始发送

GameApi 已经区分两种聊天能力：

    void chat(String text);       // 显示本地聊天
    default void sendChat(String text) { chat(text); } // 向服务器发送

命令反馈应使用 chat，而不是 sendChat，否则 .toggle sprint 的结果可能再次走出站聊天路径。普通聊天继续执行原始 sendChatMessage。

### 2.1 首选 hook 点：EntityPlayerSP#sendChatMessage(String)V

Select-String 在 1.8.9 映射表中找到：

    M  net/minecraft/client/entity/EntityPlayerSP
       sendChatMessage
       (Ljava/lang/String;)V
       func_71165_d

类名映射为：

    SRG owner: net/minecraft/client/entity/EntityPlayerSP
    OBF owner: bew

所以目标是：

| 命名空间 | owner | method | descriptor |
| --- | --- | --- | --- |
| SRG / Forge | net/minecraft/client/entity/EntityPlayerSP | func_71165_d | (Ljava/lang/String;)V |
| OBF / vanilla、OptiFine | bew | e | (Ljava/lang/String;)V |
| NAMED | net/minecraft/client/entity/EntityPlayerSP | sendChatMessage | (Ljava/lang/String;)V |

这是最接近用户确认聊天输入的点。它是实例方法，局部变量槽位为：

    slot 0 = this / EntityPlayerSP
    slot 1 = String message

在入口插入可以同时拿到玩家对象和原始字符串，并在原方法执行前决定是否返回。只在返回前插入时，消息已经被原始方法处理，无法可靠阻止发送。

### 2.2 GUI 层：GuiScreen 的 sendChatMessage

映射表中 GuiScreen 有两个重载：

| 源方法 | SRG | OBF | descriptor |
| --- | --- | --- | --- |
| sendChatMessage(String, boolean) | func_175281_b | b | (Ljava/lang/String;Z)V |
| sendChatMessage(String) | func_175275_f | f | (Ljava/lang/String;)V |

类名映射为：

    SRG owner: net/minecraft/client/gui/GuiScreen
    OBF owner: axu

GUI 点能在聊天界面或 GUI 处理阶段较早看见输入。它不是唯一的出站聊天入口，其他代码可以直接调用 EntityPlayerSP.sendChatMessage；同时还要确认具体客户端使用哪个重载。若同时 hook GuiScreen 和 EntityPlayerSP，必须去重，否则同一命令可能执行两次。

GUI 点适合作为兼容性补充；当前 vanilla/Forge 1.8.9 计划仍应以 EntityPlayerSP#sendChatMessage(String)V 为主点。

### 2.3 NetHandlerPlayClient：没有 sendChat，实际是 addToSendQueue

本仓库的映射表中没有 NetHandlerPlayClient#sendChat。相关出站方法是：

    M  net/minecraft/client/network/NetHandlerPlayClient
       addToSendQueue
       (Lnet/minecraft/network/Packet;)V
       func_147297_a

对应目标是：

| 命名空间 | owner | method | descriptor |
| --- | --- | --- | --- |
| SRG / Forge | net/minecraft/client/network/NetHandlerPlayClient | func_147297_a | (Lnet/minecraft/network/Packet;)V |
| OBF / vanilla、OptiFine | bcy | a | (Lnet/minecraft/network/Packet;)V |

这个点收到的是任意 Packet，不是字符串。要识别聊天，必须判断参数是否为 C01PacketChatMessage，再调用 getMessage()：

    C01PacketChatMessage#getMessage()Ljava/lang/String;
    SRG: func_149439_c
    OBF: a

addToSendQueue 覆盖面较广，但需要跨 class loader 识别 packet 类型和读取字符串，而且方法返回 void。要阻止包进入网络，仍然需要在方法入口条件返回，或者跳过原始发送逻辑。只做 BEFORE_RETURN 只能在发送后观察，不能撤回网络包。

### 2.4 C01PacketChatMessage 构造点

映射表对 C01PacketChatMessage 给出：

    SRG / MCP owner: net/minecraft/network/play/client/C01PacketChatMessage
    OBF owner: ie
    constructor: <init>(Ljava/lang/String;)V
    message field: SRG field_149440_a；OBF a
    getMessage(): SRG func_149439_c；OBF a

构造器的 JVM 名称始终是 <init>，不会映射成 func_* 或单字母；本地映射表只记录了类和字段，未提供独立的构造器方法行。

构造点能拿到文本，但只负责创建 packet，不能单独决定是否发送。若在构造器标记命令，还必须在 NetHandlerPlayClient#addToSendQueue(Packet) 处识别并丢弃 packet，会引入跨方法状态、并发和实例跟踪，复杂度高于直接拦截 EntityPlayerSP.sendChatMessage。

## 3. 两种拦截方案

### A. BEFORE_RETURN 之后调用 Hooks.chat(Object, String)

设想是在 EntityPlayerSP.sendChatMessage(String)V 的每个返回指令前调用：

    Hooks.chat(player, text);

这要求 hook 能得到 slot 0 的 player 和 slot 1 的 text。当前 HookSpec 做不到。它虽然有 hookDescriptor 和 int[] objectArgs，但 HookSpec.env、HookSpec.ret 固定生成 (Ljava/lang/Object;)V，BytecodePatcher.emit 只读取 objectArgs[0]，而实际注入始终是：

    BiConsumer.accept(Object hookName, Object arg)

所以现在只能传一个对象槽位，不能同时传 receiver 和 String。

若保留 Hooks.chat(Object, String) 这种直接静态调用，至少需要：

1. **修改 HookSpec.java**
   - 增加参数类型和局部变量槽位描述，例如 Argument(kind, slot)；
   - 允许 hook 描述为 (Ljava/lang/Object;Ljava/lang/String;)V；
   - 保留或重载现有单参数构造函数；
   - 为 slot 0 和 slot 1 分别声明 OBJECT、STRING。

2. **修改 BytecodePatcher.java**
   - emit 按参数描述逐项加载局部变量；
   - 对 String 参数使用 ALOAD 1，并按新签名调用；
   - 若直接调用 AAC 类，生成 INVOKESTATIC dev/aac/agent/Hooks.chat (Ljava/lang/Object;Ljava/lang/String;)V；
   - 若继续保持当前补丁类不引用 AAC 类的 class-loader 隔离设计，则不能直接调用 Hooks，应扩展 aac.runtime 的事件载荷协议，例如封装为 Object[] 后由 GameRuntime 解包。

3. **修改 Hooks.java**
   - 增加 chat(Object player, String text) 入口，或增加 chatSend 分发名；
   - 该入口只把事件交给运行时，不在 agent 层直接依赖 CommandRegistry。

4. **修改 GameRuntime.java / CoreBridge.java**
   - 若继续使用 BiConsumer<String,Object>，约定 arg 是包含 player 和 text 的载荷；
   - 若采用真正的多参数或返回值协议，则新增明确的运行时接口并将聊天事件转给 core/bridge。

A 的根本问题是时机：BEFORE_RETURN 发生在原始 sendChatMessage 已经运行之后。即使 Hooks.chat 正确拿到文本，也只能观察、执行本地命令或显示反馈，不能阻止这条命令已经发送给服务器。因此 A 不是完整拦截方案，只适合日志、补偿处理或已有取消机制的下游旁路处理。

### B. 入口插入静态调用，命中命令后直接 return

正确的拦截语义等价于：

    if (Hooks.chatSend(this, text)) {
        return;
    }

对于 sendChatMessage(String)V，true 表示 AAC 命令，原始方法不再继续；false 表示普通聊天，继续执行原方法。

需要的改动是：

1. **HookSpec.java**
   - 使用 (Ljava/lang/Object;Ljava/lang/String;)Z 描述两个输入参数和布尔返回值；
   - returnsBoolean 表示入口 hook 的返回值用于控制原方法；
   - 限制为 ENTRY，因为 BEFORE_RETURN 没有跳过原方法的意义。

2. **BytecodePatcher.java**
   - 生成两个参数的调用；
   - 获取布尔结果后生成 IFEQ continueLabel、RETURN、continueLabel；
   - 对 void 方法使用 RETURN；
   - 未来若支持非 void 方法，还要按原 descriptor 选择 IRETURN、ARETURN 等返回指令；
   - 当前源码虽然已有 HookSpec.returnsBoolean 字段，但 emit 完全没有消费它，因此现在不会生成条件返回。

3. **返回值运行时协议**
   - 当前注入器调用 BiConsumer.accept，它没有返回值，不能支持 returnsBoolean；
   - 直接调用可见的布尔静态方法最简单，但会破坏当前 host class loader 不解析 AAC 类的设计；
   - 更稳妥的做法是为 aac.runtime 增加返回值通道，例如使用 JDK BiFunction 或新增双方都可见的 JDK 接口；
   - GameRuntime.onChatSend(player, text) 应返回是否已处理，并把反馈通过 RootState.get().game().chat(feedback) 或 bridge 的本地聊天能力显示出来。

B 的成本比 A 高，但它能在原始发送前完成命令分流，也不会把 .toggle sprint 发给服务器。

## 4. P0 方案评估：只接收 player，再读取最近消息

一个看似很小的 P0 方案是：

1. 在 AacAgent.buildSpecs() 中加入 1.8.9 的 EntityPlayerSP#func_71165_d(String)V 和 bew#e(String)V；
2. 使用 HookSpec 接收 slot 0 的 player；
3. 在 Hooks.chatSend 中根据 player 读取最近一次聊天消息；
4. 判断它是否以点号开头，再执行 CommandRegistry。

这个方案不可行：

- 当前 HookSpec 只传 receiver，slot 1 的原始 String 没有进入 hook；
- BEFORE_RETURN 时，HookSpec 也没有保存方法参数快照；
- 映射表没有稳定的 EntityPlayerSP 最近出站聊天消息字段；
- VanillaBridge.sendChat(String) 只是反射调用 mSendChatMessage.invoke(p, text)，没有缓存最近消息；
- 读取 player 的某个自定义字段，无法证明它就是本次调用参数；
- 在 GUI 或 packet 构造处另行缓存，会引入重复路径、时序和跨线程问题。

因此，P0 不能按“只传 player，事后读取最近消息”落地。最小可工作的方案必须满足以下之一：

- 入口 hook 同时传入 slot 0 的 player 和 slot 1 的 String，并支持布尔条件返回；
- 在 GUI 或 addToSendQueue 入口直接传入或提取字符串，并实现可证明的跳过原逻辑。

建议把 P0 定义为 B 的窄化版本：只支持 EntityPlayerSP#sendChatMessage(String)V，只处理 void 返回，只接受 (Object, String) -> boolean。

## 5. 分步实施清单

### 第一步：接好 core 命令服务

需要修改或新增：

- modules/aac-core/src/main/java/dev/aac/core/RootState.java
  - 暴露或持有 CommandRegistry；
  - 提供基于 RootState 的 BuiltinCommands.Context 适配；
  - 将 ProfileStore.list() 转为 List<String>；
  - 让 profile 切换适配为 boolean；
  - 让语言切换适配 Language.byId 或等价解析。
- modules/aac-core/src/main/java/dev/aac/core/command/BuiltinCommands.java
  - 只有需要更明确错误或本地化反馈时才改；当前命令实现已支持 .toggle sprint。
- 可新增 modules/aac-core/src/main/java/dev/aac/core/command/CommandService.java
  - 集中保存 registry、前缀和 dispatch；
  - 统一处理命令反馈，避免 agent 或 bridge 依赖具体内置命令。

测试：

- 继续覆盖 CommandParserTest、CommandRegistryTest、BuiltinCommandsTest；
- 增加 service 测试，验证 .toggle sprint 返回反馈且只调用一次模块切换；
- 增加 RootState 适配测试，验证 profile 和 language 的成功、失败路径。

### 第二步：扩展 hook 参数模型

需要修改：

- modules/aac-agent/src/main/java/dev/aac/agent/HookSpec.java
  - 增加多参数和参数类型描述；
  - 支持 (Object, String)V 与 (Object, String)Z；
  - 明确 returnsBoolean 只在 ENTRY 使用。
- modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java
  - 按参数描述加载多个局部变量；
  - 增加布尔返回和条件跳转；
  - 保持已有单参数 hook 的字节码输出不变；
  - 若继续使用 class-loader 独立协议，扩展 runtime payload/return contract，而不是硬编码 dev/aac/agent/Hooks。

测试：

- modules/aac-agent/src/test/java/dev/aac/agent/AgentCoreTest.java
  - 验证 (Object, String) 参数顺序；
  - 验证普通消息走 continueLabel；
  - 验证命令消息命中后生成 RETURN；
  - 验证 patched class 仍不引用 AAC 类（如果保留当前隔离设计）；
  - 验证现有 tick/render hook 回归。
- 必要时新增 BytecodePatcherChatTest，用一个 void send(String) 的最小 ASM 类测试入口拦截。

### 第三步：加入 1.8.9 聊天目标

需要修改：

- modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java
  - 新增 chat1889(Namespace)；
  - SRG 目标为 net/minecraft/client/entity/EntityPlayerSP#func_71165_d(Ljava/lang/String;)V；
  - OBF 目标为 bew#e(Ljava/lang/String;)V；
  - 若支持 NAMED，再加入 sendChatMessage。
- modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java
  - 在 buildSpecs() 加入 chat target；
  - 生成两个参数的入口 HookSpec，不复用当前只传 slot 0 的构造。
- modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java
  - 增加 chatSend 入口或布尔分发适配；
  - 不在 agent 层直接创建 CommandRegistry。

测试：

- 在 AgentCoreTest 中断言 SRG/OBF owner、方法名和 descriptor；
- 断言 AacAgent.buildSpecs() 同时包含 bew#e 和 Forge 的 SRG 目标；
- 验证 GUI 和网络补充目标没有被默认重复加入，除非明确启用兼容模式。

### 第四步：把 chat hook 接到游戏运行时和 core

需要修改：

- modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java
  - 接收 chat hook；
  - 调用 core command service；
  - 返回 handled；
  - 将反馈交给本地 GameApi.chat。
- modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java
  - 如果运行时不能直接访问 core，增加安全的 dispatchChat 转发；
  - 保持现有反射隔离和异常保护。
- modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java
  - 提供当前玩家和本地聊天显示所需的桥接；
  - 不把命令文本再次交给 sendChat；
  - 保持现有 sendChat(String) 仅用于真正需要发送到服务器的功能。
- modules/aac-core/src/main/java/dev/aac/core/game/GameApi.java
  - 现有 chat(String) 已足够显示反馈；只有桥接需要额外 dispatchCommand 能力时才扩展接口。

测试：

- modules/aac-game/src/test/java/dev/aac/game/HookPipelineTest.java
  - 增加 chat hook 的 handled=true/false 路径；
  - 验证反馈走 chat，普通消息走原始发送。
- BridgeContractTest 或新的 bridge 测试：
  - 验证没有 player、没有 world、bridge 尚未安装时不会抛异常；
  - 验证命令反馈不会递归进入 chat hook。
- 先做单元和字节码测试，再做真实 1.8.9 客户端手工验证；本报告阶段不执行构建或客户端运行。

### 第五步：再考虑 GUI、网络和 packet 兼容点

只有在发现某些客户端绕过 EntityPlayerSP#sendChatMessage 时，才增加：

- GuiScreen#func_175275_f / f；
- GuiScreen#func_175281_b / b；
- NetHandlerPlayClient#func_147297_a / a；
- 或 C01PacketChatMessage 的构造与 getMessage 路径。

这些点要先做调用路径确认，并建立去重策略。不能把 BEFORE_RETURN 观察点当成取消发送点；网络层若要丢包，必须在 addToSendQueue 入口实现明确的条件返回或跳过原发送逻辑。

## 结论

当前代码可以直接支持命令解析和内置命令执行，但还没有聊天入口、RootState 到 BuiltinCommands.Context 的适配，也没有多参数和布尔条件返回的字节码能力。

EntityPlayerSP#sendChatMessage(String)V 是 1.8.9 的首选主 hook 点，SRG 名为 func_71165_d，OBF 名为 e，OBF owner 为 bew。A 方案只能在原始发送之后观察，不能完成真正拦截；“只传 player，再读取最近消息”的 P0 也不可行。要正确实现 .toggle sprint，最小可靠路线是：入口读取 slot 0 和 slot 1，调用布尔型 chatSend，命令命中时直接 RETURN，否则继续原方法。

报告行数：382