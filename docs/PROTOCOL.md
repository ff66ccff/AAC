# AAC 注入与运行协议

本文记录 AAC 1.8.9 agent、游戏桥接层与 core 之间的运行约定，便于维护注入目标和排查运行状态。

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
| `aac.runtime` | AAC 内部运行时分发槽，不是用户启动参数。安装时写入实现 `BiConsumer<String,Object>` 的 `GameRuntime`；注入字节码从此属性取得分发对象。 |

`premain` 会先安装 transformer，再注册 runtime，最后重转换已加载目标；新加载的目标类也只会在安装完成后进入转换流程。热注入会在非 Lunar 环境尝试把 agent JAR 暴露给已加载的游戏类加载器。安装过程在同一 JVM 只执行一次。

## Hook 规格

`HookSpec` 描述一条方法字节码插入规则，字段如下：

| 字段 | 含义 |
| --- | --- |
| `owner` | JVM 内部类名，使用斜杠分隔包名，不含 `.class`。 |
| `method` | 目标方法的运行时名称（`HookSpec` 字段名为 `methodName`）。 |
| `descriptor` | JVM 方法描述符；也可用 `*` 匹配该名称的任意描述符。 |
| `point` | `ENTRY` 在方法入口执行；`BEFORE_RETURN` 在每个返回指令前执行。当前 1.8.9 计划使用 `ENTRY`。 |
| `hook` | 逻辑分发名（字段 `hookName`），不是游戏类中的 Java 方法调用。 |
| `hookDescriptor` | hook 目标签名描述。当前生成的规格为 `(Ljava/lang/Object;)V`；内联分发器实际统一调用 `BiConsumer.accept(Object,Object)`。 |
| `objectArgs` | 要作为 `Object` 传给 hook 的 JVM 局部变量槽位数组。实例方法接收者是槽位 `0`；当前规格均为 `{0}`。若为空则传 `null`。 |

当前 1.8.9 逻辑目标如下。规范名称列便于识别 API；实际 owner/method 会随 OBF、SRG 或 NAMED 命名空间映射。CB 使用其专用混淆名。下表各项 descriptor 均为 JVM descriptor。

| 目标（owner#method） | descriptor | point | hook |
| --- | --- | --- | --- |
| `ave#s`（Minecraft，OBF） | `()V` | `ENTRY` | `clientTick` |
| `net/minecraft/client/Minecraft#func_71407_l`（Minecraft，SRG） | `()V` | `ENTRY` | `clientTick` |
| `net/minecraft/client/Minecraft#runTick`（Minecraft，NAMED/Lunar） | `()V` | `ENTRY` | `clientTick` |
| `net/minecraft/client/gui/GuiScreen#handleInput`（Lunar 计划中的 SRG 映射目标） | `()V` | `ENTRY` | `guiInput` |
| `net/minecraft/client/gui/GuiIngame#renderGameOverlay`（OBF/SRG/NAMED 映射目标） | `(F)V` | `ENTRY` | `guiRender` |
| `net/minecraft/client/gui/GuiScreen#drawScreen`（OBF/SRG/NAMED 映射目标） | `(IIF)V` | `ENTRY` | `guiRender` |
| `IlIIIlIlIllIllIllIIllIlIl#IlIIlIllIlIIIlIlIlllllIlI`（CheatBreaker Minecraft tick） | `()V` | `ENTRY` | `clientTick` |
| `IlIIIlIlIllIllIllIIllIlIl#IlIIlIIIllIIIlIllIIllIIlI`（CheatBreaker Minecraft runGameLoop） | `()V` | `ENTRY` | `clientRender` |

`ave#s()V` 是 vanilla/OptiFine 的 obfuscated 形式；Forge 运行时目标是 `net/minecraft/client/Minecraft#func_71407_l()V`；Lunar 计划额外包含 `runTick` 和 `handleInput`。overlay 与 GUI draw 目标按 OBF、SRG、NAMED 映射生成。HookPlan 对 owner、方法名和 descriptor 精确匹配后才改写；同一个类中目标方法不匹配时不会注入。

## 内联分发字节码约定

补丁后的游戏方法不调用 AAC 的类，避免不同或自定义 classloader 无法解析 AAC 类型。每个注入点内联等价于以下分发逻辑：

```java
((BiConsumer) System.getProperties().get("aac.runtime")).accept(hookName, arg);
```

字节码通过 `System.getProperties()` 取 `aac.runtime`，将其强转为 `java.util.function.BiConsumer`，再调用 `accept(Object,Object)`。`hookName` 是字符串常量；当前 `arg` 是 `objectArgs[0]` 对应的接收对象（局部槽位 0），不存在参数时为 `null`。AAC 在目标类执行前发布 runtime，因此运行时属性必须存在且值必须是 `BiConsumer`。

当前分发名为：

| hookName | 作用 |
| --- | --- |
| `clientTick` | 客户端 tick；记录 Minecraft 实例并驱动桥接层安装及每 tick 更新。 |
| `clientRender` | 客户端主渲染帧；增加 render 计数并转发 overlay 渲染。 |
| `guiRender` | HUD overlay 或 GUI screen 绘制入口；增加 overlay 计数并转发 overlay 渲染。 |
| `guiInput` | GUI 输入处理入口；增加输入 hook 计数。 |

## GameRuntime → CoreBridge → RootState 事件流

agent 调用 `GameBootstrap.attachToAgent()`，将 `GameRuntime` 注册到 `aac.runtime`。注入点调用其 `accept(name,arg)`，再由 `onHook` 按 hook 名分派：`clientTick` 进入 `onClientTick`；首次 tick 记录 Minecraft 对象并调用 `CoreBridge.install(mc)`，之后每次 tick 调用 `CoreBridge.tick(mc)`。render 类 hook 调用 `CoreBridge.overlay(...)`。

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
