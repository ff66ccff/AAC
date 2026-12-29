# Minecraft 聊天命令 Hook 方案

## 实现状态（已完成）

已采用 P0 方案，在玩家发送聊天消息时判断是否执行 AAC 命令。例如，输入 `.toggle sprint` 后，AAC 切换模块并拦截原命令。当前支持 `.help`、`.toggle`、`.modules`、`.profile` 和 `.lang`，用法和别名见第 1 节。

- **接入范围**仅限 Minecraft 1.8.9 的 OBF（原版、OptiFine）和 SRG（Forge）方法名。当前未注册 NAMED 聊天目标，CheatBreaker（CB）也暂未接入聊天 hook。
- **入口拦截**由 `HookSpec.chatSend` 声明。`BytecodePatcher` 在方法入口读取消息字符串，调用 `aac.chat` 对应的 `Function<String, Boolean>`。只有结果为 `Boolean.TRUE` 时才提前 `RETURN`，阻止原消息发送。
- **命令分发**由 `CoreBridge.install` 安装的函数转交给 `RootState.handleChatMessage`。消息经 `trim()` 去掉首尾空白后，长度至少为 2 且以半角点号 `.` 开头才会进入命令分发。未知命令也会被拦截。
- **普通聊天直接放行**。`/help`、空消息、`null` 和单独的 `.` 也会放行。若 `aac.chat` 缺失、类型不符或调用时抛出异常，原方法会继续执行，点号命令也可能发到服务器。
- **命令反馈**在游戏接口可用时通过 `GameApi.sendChat(feedback)` 发送，空反馈会跳过。`chatHandling` 防止反馈再次触发命令。使用 `VanillaBridge` 时，反馈文本可能发往服务器。

## 1. 当前命令层

### 1.1 解析与分发

`RootState` 先检查聊天前缀，再调用 `commands.dispatch(trimmed, '.')`。解析器本身允许省略前缀，但在聊天栏输入 `toggle sprint` 只会发送普通聊天。

`CommandParser.parse` 去掉一个前缀和首尾空白，按空白字符分词，将命令名转为小写，保留参数的原始大小写。它不支持用引号把多个词合成一个参数。例如，`.toggle sprint` 会解析为 `label = "toggle"` 和 `args = ["sprint"]`。

`CommandRegistry.dispatch` 按名称或别名查找命令并执行。空输入返回 `null`，未知命令返回 `Unknown command: <label>`。如果命令层已将 `RuntimeException` 转为 `Command failed: <label>` 等反馈，原命令仍会被拦截。只有异常传到外层处理逻辑时，才会按异常路径放行。

### 1.2 内置命令

| 命令 | 别名 | 行为 |
| --- | --- | --- |
| `.help` | `.h`、`.?` | 列出可用命令。 |
| `.toggle <module>` | `.t <module>` | 切换模块开关，缺少模块名时提示用法。 |
| `.modules` | `.list` | 按注册顺序列出模块及状态，例如 `sprint(on)`。 |
| `.profile [name]` | `.p [name]` | 无参数时列出配置，指定名称时切换到已有配置。 |
| `.lang [id]` | `.language [id]` | 无参数时显示当前语言，指定语言 ID 时切换语言。 |

命令名和模块名均不区分大小写。`.toggle sprint` 成功时返回 `toggled sprint on` 或 `toggled sprint off`。

### 1.3 RootState 如何提供命令上下文

`RootState` 在构造时通过 `BuiltinCommands.create` 创建并持有 `CommandRegistry`。它用匿名类实现 `BuiltinCommands.Context`，将命令操作接到现有状态上。

- `modules()` 返回模块管理器，供命令查找、遍历和切换模块。
- `profiles()` 调用 `ProfileStore.list()`。`start()` 初始化配置存储前，列表为空，`switchProfile(name)` 返回 `false`。初始化后，只有列表中存在的名称才能切换。
- `language()` 读取当前语言。`setLanguage(id)` 忽略大小写匹配 `Language` 的 ID，匹配成功后通过 `I18n` 切换语言。

## 2. 从聊天栏到 CommandRegistry

### 2.1 已接入的 1.8.9 聊天入口

`AacAgent.buildSpecs()` 通过 `HookPlan.chat1889` 查找以下两个目标，再由 `addChat` 为它们创建 `HookSpec.chatSend`。源码中的 `EntityPlayerSP.sendChatMessage(String)` 用于查映射，运行时只匹配表中的方法名和描述符。

| 命名空间 | owner | 方法名 | 描述符 |
| --- | --- | --- | --- |
| OBF（原版、OptiFine） | `bew` | `e` | `(Ljava/lang/String;)V` |
| SRG（Forge） | `net/minecraft/client/entity/EntityPlayerSP` | `func_71165_d` | `(Ljava/lang/String;)V` |

`HookPlan.cheatbreaker1889()` 目前只注册客户端 tick 和游戏循环。`ChatCommandHookTest` 通过 `CoreBridge.install(null)` 验证公共函数的安装和调用，未经过 CB 的聊天发送方法。CB 仍缺少调用该函数的聊天入口。

### 2.2 安装与调用

1. `CoreBridge.install` 首次执行时，先检查 `System.getProperties()` 中的 `aac.chat`。如果该键为空，就在安装游戏适配器之前写入一个 `Function<String, Boolean>`，已有值会保留。
2. `BytecodePatcher.emitChat` 在目标方法入口用 `ALOAD 1` 读取本次调用的消息。槽位 0 是玩家对象，当前 hook 只传槽位 1 的字符串。
3. 注入代码调用 `Function.apply(message)`。默认安装的函数调用 `RootState.get().handleChatMessage(message)`，由它检查前缀、分发命令并处理反馈。
4. 注入代码用 `Boolean.TRUE.equals(result)` 判断是否提前返回。结果为 `false` 或 `null`、函数不可用，或入口捕获到 `Throwable` 时，都继续执行原方法，原始文本保持不变。

这段注入代码只引用 JDK 类型，游戏类加载器无需解析 AAC 类。`Hooks.chatSend(String)` 为测试和能直接访问 AAC 类的调用方提供相同的判断逻辑。游戏方法直接读取 `aac.chat`，常规 hook 仍通过 `aac.runtime` 的 `BiConsumer` 分发。

### 2.3 反馈与重入

`RootState.handleChatMessage` 在分发前将 `chatHandling` 设为 `true`，在 `finally` 中复位。发送反馈期间如果再次进入该方法，内层调用会直接返回 `false`，让反馈继续走原发送流程，避免递归执行命令。

`GameApi.sendChat` 默认调用 `chat` 在本地显示消息。`VanillaBridge.sendChat` 则会尝试调用玩家的 `sendChatMessage`，所以服务器可能收到反馈文本。即使游戏接口尚未就绪或命令没有返回反馈，只要分发正常结束，外层调用仍返回 `true`，拦截原命令。

## 3. 拦截方案对比（历史）

### A. 在返回前观察消息（未采用）

原方案考虑在 `sendChatMessage` 的每条返回指令前调用 `Hooks.chat(player, text)`。要同时传递玩家对象和消息，需扩展原有的单参数 hook，或把两者封装后交给 `aac.runtime`。

即使拿到两个参数，`BEFORE_RETURN` 执行时，原方法也可能已经把消息交给网络层。这个位置适合记录消息，无法可靠地取消发送。

### B. 在方法入口按处理结果返回（已采用）

最初设想在方法入口执行下面的判断。

```java
// 历史方案的伪代码
if (Hooks.chatSend(this, text)) {
    return;
}
```

入口判断可以在原方法发送消息前结束调用。原设计需要双参数的静态方法，还要求游戏类加载器能访问 AAC 类。原有的 `BiConsumer.accept` 没有返回值，也无法直接告诉调用方是否应当拦截。

实际落地的 P0 保留了入口条件返回，只将消息传给独立的 `aac.chat` 函数。`BytecodePatcher` 根据 `HookSpec.chatSend` 标记生成专用分支，用 `IFEQ` 跳回原方法或执行 `RETURN`，无需为所有 hook 增加多参数和返回值支持。

### 只传玩家对象，再读取最近消息（早期 P0 设想，未采用）

早期设想复用槽位 0 的玩家对象，从中读取最近一次出站消息。1.8.9 映射表没有提供可靠的对应字段，`VanillaBridge.sendChat` 也不缓存最近消息。若在 GUI 或数据包构造时另行缓存，还要处理调用顺序、跨线程访问和重复执行。直接读取槽位 1 就能得到本次调用的确切文本。

## 4. 其他候选入口（历史，均未接入）

下列映射来自 `mapping/1.8.9/mcp_to_srg.tsv` 和 `mapping/1.8.9/mcp_to_obf.tsv`。如果某个客户端绕过玩家的聊天发送方法，可据此排查调用路径。多个入口同时生效时，需要避免同一条命令被执行两次。

### 4.1 GuiScreen.sendChatMessage

`GuiScreen` 的 SRG 类名为 `net/minecraft/client/gui/GuiScreen`，OBF 类名为 `axu`。

| 源方法 | SRG | OBF | 描述符 |
| --- | --- | --- | --- |
| `sendChatMessage(String, boolean)` | `func_175281_b` | `b` | `(Ljava/lang/String;Z)V` |
| `sendChatMessage(String)` | `func_175275_f` | `f` | `(Ljava/lang/String;)V` |

GUI 层能较早读到聊天输入，但要确认客户端使用哪个重载。其他代码还可以直接调用 `EntityPlayerSP.sendChatMessage`，绕过这两个入口。

### 4.2 NetHandlerPlayClient.addToSendQueue

1.8.9 映射表中，`NetHandlerPlayClient` 的出站方法是 `addToSendQueue`，没有单独的 `sendChat`。

| 命名空间 | owner | 方法名 | 运行时描述符 |
| --- | --- | --- | --- |
| SRG | `net/minecraft/client/network/NetHandlerPlayClient` | `func_147297_a` | `(Lnet/minecraft/network/Packet;)V` |
| OBF | `bcy` | `a` | `(Lff;)V` |

这里接收所有类型的数据包。需要跨类加载器识别 `C01PacketChatMessage`，再调用 `getMessage()` 读取文本。要取消发送，必须在数据包入队前跳过原逻辑。

### 4.3 C01PacketChatMessage 构造器

| 项目 | SRG | OBF |
| --- | --- | --- |
| 类名 | `net/minecraft/network/play/client/C01PacketChatMessage` | `ie` |
| 消息字段 | `field_149440_a` | `a` |
| `getMessage()Ljava/lang/String;` | `func_149439_c` | `a` |

构造器 `<init>(Ljava/lang/String;)V` 可以读到文本，但构造数据包和发送数据包是两个步骤。若在构造时标记命令，仍需在入队时识别并丢弃对应实例，额外维护跨方法的状态。

## 5. 现有测试覆盖

- `ChatCommandHookTest` 检查普通聊天、空字符串、`null`、单独的 `.` 和 `/help` 放行，`.help` 与未知命令被拦截。它还检查 `CoreBridge.install(null)` 安装的函数和 `.toggle sprint` 的解析结果。
- `AgentCoreTest` 检查 1.8.9 的 OBF、SRG 目标及重载匹配，用测试类验证入口能拦截或放行消息，函数缺失或抛出异常时继续执行原方法。它还检查注入后的类不引用 AAC 类，以及 `Hooks.chatSend(String)` 遵循同一函数的返回值。

**反馈异常的回归检查**可以用一个在 `sendChat` 中抛出异常的 `GameApi` 测试替身完成。当前语言为 `en_us` 时，调用 `handleChatMessage(".lang zh_cn")` 会先切换到中文，再因反馈异常返回 `false`。这时原命令可能发往服务器，语言切换不会回滚。移除测试替身后，再输入 `.help` 应返回 `true`，表明防递归标记已复位。

报告行数：141
