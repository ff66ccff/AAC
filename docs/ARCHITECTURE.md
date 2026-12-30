# AAC 架构

AAC 把 Minecraft 1.8.9 的类名、方法签名和字段差异留在 agent、映射表和游戏桥接层。核心模块通过 [GameApi][game-api] 读取或操作游戏。渲染器另从 [HudSource][hud-source] 读取护甲、药水、准星目标、实体快照和近期方块记录。

## 分层与数据流

| 层 | 职责 |
| --- | --- |
| `aac-launcher` | 在独立进程中选择目标 JVM，通过 Attach API 加载 agent JAR。 |
| `aac-agent` | [HookPlan][hook-plan] 列出目标，[AacAgent][agent] 按类汇总规则，[GameTransformer][transformer] 和 [BytecodePatcher][patcher] 改写匹配的方法。 |
| `aac-game` | [GameRuntime][runtime] 接收普通通知。[CoreBridge][core-bridge] 安装回调，选择并缓存 [VanillaBridge][vanilla-bridge] 或 [CbBridge][cb-bridge]。两者都实现 `CoreBridge.Adapter`、`GameApi` 和 `HudSource`。 |
| `aac-core` | [RootState][root] 持有游戏接口、模块、命令和档案，`ModuleManager` 分发事件。游戏侧的 [OverlayRenderer][overlay] 读取核心状态并绘制 HUD 和 ClickGUI。 |
| `aac-mapping` | 读取并缓存 TSV，将 MCP 键解析成运行时符号，供 hook 计划和游戏桥接层使用。 |
| `aac-api` | 定义 `Environment`、`McVersion`、`Namespace` 和 `Platform` 等共享契约。 |

目标方法在调用线程上同步读取 `System.getProperties()` 中的回调对象。补丁只引用 JDK 类型，游戏类无需加载 [Hooks][hooks]。`Hooks` 提供同加载器调用和测试入口。协议键的文本保持不变，但 `Hooks.reconstruct(int[])`、`CoreBridge.keyFromCodes(int[])` 和 `GameRuntime.keyFromCodes(int[])` 在运行时逐字符构造键，补丁器则用 `StringBuilder.append(char)` 生成键，所以完整的 `aac.*` key 不进入补丁类的常量池。

```text
普通通知   → aac.runtime → GameRuntime.accept → onHook
网络通知   → aac.packetSend / aac.packetReceive → CoreBridge → Adapter
聊天判定   → aac.chat → RootState.handleChatMessage
方块判定   → aac.blockCancel → CoreBridge.shouldCancelBlockRender
出站判定   → aac.packetCancel → CoreBridge.cancelPacketSend → Adapter
```

### Agent hook 列表

`AacAgent.buildSpecs()` 装配的候选目标共涉及 **13 个逻辑 hook**。下表用 MCP 名称标识通用目标，列出实际传给 game 的对象和默认处理路径。除 `renderEntityReturn` 外，插入点均为 `ENTRY`。槽 0 是 `this`，每次调用只取一个对象。

| hook | 目标方法 | 局部变量槽与参数 | 属性 | game 侧处理 |
| --- | --- | --- | --- | --- |
| `clientTick` | `Minecraft.runTick()`，含 CB | 0 · Minecraft | `aac.runtime` | 保存客户端，首次调用 `CoreBridge.install`，每次更新 `ticks` 和计时并调用 `CoreBridge.tick`。 |
| `clientRender` | CB `Minecraft.runGameLoop()` | 0 · Minecraft | `aac.runtime` | `renders` 加一，`CoreBridge.overlay → CbBridge.renderOverlay`。 |
| `guiRender` | `GuiIngame.renderGameOverlay(float)` 或 `GuiScreen.drawScreen(int,int,float)` | 0 · GuiIngame 或 GuiScreen | `aac.runtime` | `overlays` 加一，`CoreBridge.overlay → VanillaBridge.renderOverlay`。两个入口可在同一帧触发。 |
| `guiInput` | `GuiScreen.handleInput()` 的候选方法 | 0 · GuiScreen | `aac.runtime` | 只增加 `guiInputs`。ClickGUI 的键鼠输入由 `OverlayRenderer.pollInput()` 读取。 |
| `chatSend` | OBF/SRG `EntityPlayerSP.sendChatMessage(String)` 或 CB 聊天方法 | 1 · String | `aac.chat` | `RootState.handleChatMessage` 返回 `true` 时跳过原发送方法。 |
| `renderBlock` | `BlockRendererDispatcher.renderBlock` | 1 · IBlockState | `aac.runtime` | `CoreBridge.renderBlock → onRenderBlock`，计数并调用 `blocks.begin`。 |
| `renderBlockPos` | 同一次 `renderBlock` 调用 | 2 · BlockPos | `aac.runtime` | `CoreBridge.renderBlockPos → onRenderBlockPos`，调用 `blocks.finish` 配对坐标。 |
| `renderBlockCancel` | 同一次 `renderBlock` 调用 | 1 · IBlockState | `aac.blockCancel` | `CoreBridge.shouldCancelBlockRender` 返回 `true` 时使原方法返回 `false`。 |
| `renderEntity` | `RenderManager.doRenderEntity` | 1 · Entity | `aac.runtime` | `CoreBridge.renderEntity → onRenderEntity`，收集实体并按 Chams 设置处理绘制状态。 |
| `renderEntityReturn` | `doRenderEntity` 每个正常返回点前（`BEFORE_RETURN`） | 1 · Entity | `aac.runtime` | `CoreBridge.renderEntityReturn → onRenderEntityReturn`，恢复 Chams 状态，保留原布尔返回值。 |
| `packetSend` | `NetworkManager.sendPacket(Packet)` | 1 · Packet | `aac.packetSend` | `CoreBridge.packetSend → onPacketSend`，先记录发送请求。 |
| `packetCancel` | 同一次单参数 `sendPacket` 调用 | 1 · Packet | `aac.packetCancel` | `CoreBridge.cancelPacketSend → Adapter.cancelPacketSend`，返回 `true` 时跳过原方法体。 |
| `packetReceive` | `NetHandlerPlayClient.handleChat(S02PacketChat)` | 1 · S02PacketChat | `aac.packetReceive` | `CoreBridge.packetReceive → onPacketReceive`，只统计入站聊天处理。 |

`runTick`、两个 GUI 绘制方法、世界渲染和网络方法都有 OBF、SRG、NAMED 候选。`guiInput` 由 `lunar1889()` 从 SRG 表同时取类名和方法名，实际组合为 `axu#func_146269_k()V`。CB 专用计划只有 tick、主循环和聊天。候选能否命中取决于运行时类名、方法名和完整描述符。

#### 聊天入口与本地命令

`addChat` 用 [HookSpec.chatSend][hook-spec] 固定读取槽 1。三个签名共用同一个判定函数，计划中没有单独的 NAMED 聊天目标。

| 命名空间 | `chatSend` 运行时签名 |
| --- | --- |
| OBF | `bew#e(Ljava/lang/String;)V` |
| SRG | `net/minecraft/client/entity/EntityPlayerSP#func_71165_d(Ljava/lang/String;)V` |
| [CB 2026.11.0](CB_CHAT_HOOK.md) | `IlllIIIIlllIIIllllIIlIllI#IllIIIIllIIlIIIllIIllIlll(Ljava/lang/String;)V` |

`RootState.handleChatMessage` 对消息执行 `trim()`。只有以 `.` 开头且长度至少为 2 的文本才交给 `CommandRegistry.dispatch(trimmed, '.')`。分发正常结束就拦截原文，包括未知命令。空消息、单独的 `.`、普通聊天、重入和处理异常均放行。

有反馈且游戏接口可用时，核心调用 `GameApi.sendChat(feedback)`。`VanillaBridge` 反射调用玩家的聊天发送方法，`chatHandling` 防止再次分发命令。CB 沿用 `GameApi.sendChat` 的默认实现，最终调用空的 `CbBridge.chat`。

### aac.* 属性协议

以下 **6 个逻辑键**保存 Java 对象。通知调用 `accept(hookName, arg)`，判定调用 `apply(arg)`。`-D` 提供的字符串不能替代这些对象。键名和协议语义不变；Java 侧通过字符码重建键，补丁字节码通过 `new StringBuilder()`、逐个 `append(char)` 和 `toString()` 生成键，常量池中没有完整 `aac.*` key 字面量。

| 属性 | 回调类型 | 默认发布者与时机 |
| --- | --- | --- |
| `aac.runtime` | `BiConsumer<String, Object>` | `GameBootstrap.attachToAgent()` 在重转换前发布 `GameRuntime`，接收表中的 8 种普通通知。 |
| `aac.chat` | `Function<String, Boolean>` | 首次 tick 时，`CoreBridge.install` 为所有客户端安装本地命令判定。 |
| `aac.blockCancel` | `Function<Object, Boolean>` | 非 CB 首次 tick 时安装 Xray 判定。 |
| `aac.packetSend` | `BiConsumer<String, Object>` | 非 CB 首次 tick 时安装出站监听器，只接受 `packetSend`。 |
| `aac.packetReceive` | `BiConsumer<String, Object>` | 非 CB 首次 tick 时安装入站监听器，只接受 `packetReceive`。 |
| `aac.packetCancel` | `Function<Object, Boolean>` | 非 CB 首次 tick 时安装出站判定，调用当前适配器。 |

`CoreBridge.install` 在安装适配器前检查属性。聊天和方块判定只在键缺失时写入，三个网络键用 `putIfAbsent` 保留已有值。`Hooks.attach` 和 `detach` 只操作 `aac.runtime`。直接调用判定的测试入口分别为 `Hooks.chatSend`、`Hooks.blockCancel` 和 `Hooks.packetCancel`。

这些属性位于 JVM 共享的 `System.getProperties()` 中，是不同游戏 loader 之间的通信边界。补丁代码只依赖 JDK 的 `BiConsumer`、`Function` 和属性 API，不引用 AAC 类；各 loader 必须用完全相同的字符序列构造键，发布方也必须把回调对象放入同一个 JVM 属性表。`CoreBridge` 使用 `CoreBridge.class.getClassLoader()` 加载 bridge，并缓存其反射方法，从而不依赖 Minecraft loader 对 AAC bridge 的可见性或缓存副本。

- **普通通知**直接把 `aac.runtime` 转成 `BiConsumer` 并调用。内联代码不检查空值，也不捕获调用异常。
- **网络通知**各自检查监听器类型。属性缺失、类型不符或读取和调用抛出异常时继续后续步骤。`GameRuntime.onHook` 也能转发两个网络事件名，但插桩不会回退到 `aac.runtime`。
- **取消判定**仅在 `Boolean.TRUE.equals(result)` 时提前返回。聊天和出站发送执行 `RETURN`，方块渲染执行 `ICONST_0`、`IRETURN`。属性缺失、类型不符、回调异常或其他结果均放行。异常处理只覆盖注入代码，原方法自身的异常照常传播。

[运行协议](PROTOCOL.md) 还列出了启动配置。`aac.home` 指定数据目录，空白或未设置时使用 `${user.home}/.aac`。`aac.nolog=true` 关闭 agent 和 core 的文件日志，周期统计仍写标准输出。`aac.debug` 设置 `GameRuntime` 的 logging 标志，`Hooks.setLogging` 单独控制内存事件记录。`aac.extendClassPath` 只影响冷启动，`aac.cbprobe` 控制 CB 字段探测。

## 模块、桥接与渲染

### 内置模块与 core 目录

[Modules.createAll()][modules] 创建 **99 个内置模块**，`Modules.ids()` 按相同顺序列出 99 个唯一 ID。`Modules.register(manager)` 将实例逐个注册到模块管理器。下表按 `createAll()` 中的分组统计。

| 分类 | 数量 |
| --- | ---: |
| Combat | 18 |
| Movement | 16 |
| Render | 25 |
| Inventory | 14 |
| World | 8 |
| HUD | 18 |
| **合计** | **99** |

[英文](../modules/aac-core/src/main/resources/assets/aac/lang/en_us.json)与[简体中文](../modules/aac-core/src/main/resources/assets/aac/lang/zh_cn.json)语言资源各有 **740 个顶层键**，两份文件的键名集合相同。

核心源码位于 `modules/aac-core/src/main/java/dev/aac/core/`。`modules/` 顶层包含模块和注册表，子目录按功能组织模型与算法。`ui/` 管理 ClickGUI 和 HUD 布局，`human/` 提供点击时序和旋转路径等计算，`util/` 提供格式与颜色工具。

### VanillaBridge

`VanillaBridge` 通过 `NameResolver` 解析 OBF、SRG、NAMED 成员并缓存反射结果。安装时绑定玩家、世界、当前界面、游戏设置、帧率、点击计时器、准星命中结果和左右点击方法。玩家首次出现或类型变化时，`ensurePlayer` 绑定位置、朝向、速度、受伤时间、生命值、疾跑与地面状态。生命值优先从 `getHealth()` 读取，失败时读取 `health` 字段。按键对象延迟绑定，按键状态读取 `KeyBinding.pressed`。

`VanillaBridge.tick` 先记录客户端线程，调用 `finishChams()`，推进方块记录的 tick 并清空实体缓存。应用 Fullbright 后执行 `RootState.tick()`。随后处理界面操作、TriggerBot 和准星战斗逻辑，再调用 `flushPackets()`。速度、世界时间和天气、移动、物品栏、方块操作及聊天等处理排在刷新队列之后。

### 世界渲染数据流

[渲染 hook 文档](RENDER_HOOKS.md) 列出了方法映射。同一次方块渲染按 `renderBlock → renderBlockPos → renderBlockCancel` 的顺序执行，先记录状态和位置，再决定是否绘制。实体绘制有独立的入口和返回通知。

#### Xray 方块过滤

1. `renderBlockCancel` 通过 `aac.blockCancel` 调用 `CoreBridge.shouldCancelBlockRender(state)`。方块状态非空、[XrayModule][xray] 已启用且 `game.inWorld()` 为真时才继续。
2. 桥接反射调用 `state.getBlock()`，优先取带命名空间的 `getRegistryName()`。取不到时尝试 `getUnlocalizedName()`，去掉 `tile.` 前缀并转换旧矿石名，例如 `oreDiamond` 对应 `minecraft:diamond_ore`。反射方法按运行时类缓存。
3. 对解析出的 ID 调用 `xray.shouldShow(id, true)`。开启 `show_all` 时全部保留，否则按 `XrayModel.DEFAULT_VISIBLE` 的七种矿石过滤。只有判定为不显示时，补丁才跳过方法体并返回 `false`。解析失败或发生异常时放行。

这条路径只影响进入 `renderBlock` 的调用。当前没有在 Xray 开关或设置变化时主动重建区块的逻辑。

#### Block ESP 方块标记

1. `renderBlock → VanillaBridge.onRenderBlock` 增加计数。`BlockRecords.begin` 用 `ThreadLocal` 暂存当前 tick 和状态文本。优先使用带命名空间或含 `spawner` 的状态描述，否则使用类名。
2. `renderBlockPos → onRenderBlockPos → BlockRecords.finish` 在同一线程取出暂存值，立即读取坐标，生成 `BlockRecord(x, y, z, state)`。跨 tick、缺少状态或无法读取坐标时丢弃。队列只保留当前和上一 tick 的记录，最多 **4096** 条，满时淘汰最旧记录。即使 Xray 随后取消绘制，本次记录仍可进入快照。
3. 常规 HUD 的 `drawHudInternal` 在绘制控件前调用 `drawBlocks`。`blockMarkers` 从 `HudSource.blockRecords()` 读取快照，按从新到旧的顺序检查方块中心。`block_esp`、`search`、`spawner_finder` 都关闭时直接返回。启用 Search 时使用它的距离、查询条件和概率。刷怪笼命中时采用专用颜色和样式，其他方块在 Block ESP 启用时还要通过 [BlockEspModule.shouldDraw][block-esp]。
4. `CameraMath` 提供视图和投影矩阵，`RenderCullingModel` 检查距离与相机方向，`RenderMath.project` 将中心投影到屏幕。只保留视口内的可见点，每次最多 **256** 个，启用 Block ESP 时还受 `limit` 限制。`drawBlocks` 按设置画二维轮廓、填充、连线和距离文字。HUD 编辑器的预览分支跳过 `drawBlocks`，CB 沿用空的 `blockRecords()` 默认实现。

#### Chams 实体绘制与恢复

`renderEntity` 先把实体按对象身份去重，每个 tick 最多缓存 **128** 个。`VanillaBridge.onRenderEntity` 再根据 [ChamsModule][chams] 的开关、`players_only` 和运行时玩家类型决定是否着色。HUD 的实体 ESP 另从 `espTargets()` 取数。

- `ChamsPass.enter` 按线程维护最多 16 层的栈。命中的实体保存当前颜色、二维纹理开关和正反面多边形模式。嵌套调用即使未命中也保留占位，超出深度的调用单独计数。
- 绘制使用 `visibleColor()` 和 `FLAT`、`TEXTURED` 或 `WIREFRAME` 模式。只有 `TEXTURED` 启用纹理，`WIREFRAME` 使用线框。当前只处理一次可见绘制，深度测试、深度写入和混合由游戏控制，没有使用 `hiddenColor()` 再画一遍。
- `renderEntityReturn` 在每条 `IRETURN` 前触发，包括提前返回 `false` 的路径。`ChamsPass.exit` 按实体身份找到对应栈帧并恢复状态，能解析 `GlStateManager` 时也同步颜色和纹理缓存。
- 异常退出不触发 `BEFORE_RETURN`。同线程后续的 `tick` 或 `renderOverlay` 会调用 `finishChams()` 尝试清理残留状态。Chams 自身处理失败时，桥接实例停用后续着色并记录一次警告。

### Network、Blink 与 FakeLag 数据流

[网络 hook 文档](NETWORK_HOOKS.md) 给出了三套运行时签名。`VanillaBridge.PacketObservations` 按方向和包的运行时类名统计方法进入次数。出站包括随后被取消的请求和重发。入站只覆盖聊天处理，同一聊天包可能多次进入 `handleChat`。这些计数不能用来推算实际写出的包数或唯一收包数。

1. **先通知，再判定。** 单参数 `sendPacket(Packet)` 依次触发 `packetSend`、`packetCancel`。通知失败仍执行判定。带监听器的重载和 `dispatchPacket` 没有注册。入站没有取消判定，`network1889(CB)` 返回空计划。
2. **检查线程与连接。** `VanillaBridge.cancelPacketSend` 只在执行客户端 tick 的线程上接管包。重发中、两个模块都关闭、玩家或世界缺失、包类型不匹配、队列已满时放行。`PacketAccess` 通过 `getNetHandler().getNetworkManager()` 取得当前连接并检查 `isChannelOpen()`。无法绑定方法或确认连接时放行。回调只携带包对象，无法区分同线程上不同的发送方实例。
3. **计算等待条件。** [FakeLag][fake-lag] 调用 `shouldLag(combat, this)` 检查战斗条件和概率。战斗条件为 `playerHurtTime() > 0`，或准星有目标且满足“按住攻击键、本 tick 已左击”中的任一项。命中后只取一次 `lagMillis()`，换算为纳秒。若 [Blink][blink] 未启用且延迟为零，直接放行。Blink 启用时调用 `onPacket(now)` 记录时间戳。
4. **入队后取消。** `delayed` 最多保存 **512** 个 `DelayedPacket`。每项包含原包引用、入队时间、FakeLag 延迟和 Blink 等待标志。两个模块同时命中也只入队一次。成功加入队尾后返回 `true`，跳过原发送。直接放行的包可能先于队列中的包发出。
5. **按 tick 释放。** `flushPackets → releasePacketHolds` 调用 `blink.due(now)`，先移除超过 `max_packets` 的时间戳，再移除等待时间严格大于当前窗口的项。桥接按 `pending()` 的剩余数量，从前往后解除对应的 Blink 等待。关闭某个模块后，下一次刷新解除它的等待条件。只有队首的 Blink 等待已解除且 FakeLag 延迟已到，才能按 FIFO 顺序重发。
6. **重发与清理。** 先移除队首，再反射调用同一连接的 `sendPacket`。`flushing` 让重入判定放行，`finally` 复位。重发抛错时该包不再重试。发现世界或连接变化、断线，或刷新时无法确认连接，就清空旧队列。网络故障每个桥接实例只警告一次。

### CbBridge 字段来源与数据流

[CbBridge][cb-bridge] 按 CheatBreaker 1.8.9 构建 `2026.11.0` 的混淆名绑定成员。按键、世界和玩家字段的核对记录见 [CB_KEYBINDING.md](CB_KEYBINDING.md)、[CB_FIELDS_WORLD.md](CB_FIELDS_WORLD.md) 和 [CB_FIELDS_MORE.md](CB_FIELDS_MORE.md)。

| 数据 | CB 字段或方法 | 读取方式 |
| --- | --- | --- |
| player | `Minecraft.IlllllIIlIIIlllIIIllIIIII` | `player()` 读取当前玩家。 |
| world | `Minecraft.IllIIIIIIllllIlIIIIIllIIl` | `inWorld()` 要求世界和玩家均非空。 |
| screen | `Minecraft.IllIIlIIllIIlIlIIllIlIIll` | `tick()` 在世界内且没有打开界面时将 `active` 设为真。 |
| GameSettings | `Minecraft.IlIIIllIIIlllIllIlIIIIlIl` | `bindKeys()` 从设置对象取得各个按键字段。 |
| keys | 攻击 `IlIIIlIlIIlllIllIlIIIIllI`、使用 `IlIIIllIIIllIlllIlIIIIIlI`、前进 `IlIllIIIllIIlIIllIllIIIIl`、跳跃 `IlIIlllIIIllIlIIIllIIIlII`、潜行 `IlllIllIIIIllIlllllIIlIII` | `pressed()` 读取 `KeyBinding` 的 `IllllIIlIIIlllllIIIlIlIlI` 字段。找不到跳跃键字段时，`bindMovementKeys()` 按键码补查前进和跳跃键。 |
| health | 玩家基类 `IllIIllIlIllllllllIlIlIlI` 的 `IlIlIlIllIlIlllIllIIIlIlI()` | `playerHealth()` 无玩家时返回 `0f`，有玩家时调用 getter，读取失败时返回 `20f`。 |
| hurt | 玩家基类字段 `IllllIIIlIIIlIllIIIIIllIl` | `playerHurtTime()` 读取整数，失败时返回 0。 |
| fps | `Minecraft.IlIllIIlllllIlIlIlIllIlll` | `fps()` 读取整数，失败时返回 0。 |
| InventoryPlayer | 玩家字段 `IlIIllIlllIlIlIIIIIIllIIl` | `bindActions → bindInventory` 缓存背包字段。`fillArmor()` 按当前玩家类型查找同名字段。 |
| mainInventory / currentItem | `IlIIllIIIIlIlIllIlIIlIlll` / `IllIIlIlIlllIllIlIlllIlll` | 主背包数组有 36 格。`applyHotbar()` 从当前槽起循环检查前 9 格，`setSelectedSlot()` 只接受 0 至 8。 |
| armorInventory | `InventoryPlayer.IlIIIIlIIlIlIlIllllIlIllI` | `fillArmor()` 按数组下标 0 至 3 映射到靴子、护腿、胸甲、头盔。 |
| ItemStack | `IlIlIllllIIIllIlIIlIllI()`、`IlIIllIIIIlIlIllIlIIlIlll()`、`IlIlIlIIlIIllIIIlllIIlIII()` | `fillArmor()` 依次用这三个返回值作为显示名、最大耐久和损耗。 |
| activePotionsMap | 玩家基类字段 `IlIIIllIIIIIIIIllIIllIllI` | `fillPotions()` 遍历 `Map.values()` 中的非空效果。 |
| PotionEffect | `IlIIllIIIIlIlIllIlIIlIlll()`、`IlIIllllIIIIIlIIIIllIIIll()`、`IlIlIllllIIIllIlIlIIlIllI()` | 依次读取药水 ID、剩余 tick 和效果放大值（amplifier）。 |

#### InventoryPlayer 与药水数据

`CbBridge` 将自身作为 `HudSource` 传给渲染器。进世界后，`OverlayRenderer.updateHudModels()` 调用 `fillArmor()` 和 `fillPotions()`。两者先清空各自的模型，缺少玩家、字段或容器时提前返回。字段核对见 [CB 护甲和药水](CB_ARMOR_POTIONS.md)。

- **护甲**按槽读取并跳过空物品，名称缺失时用空串。最大耐久大于零时，剩余耐久取 `max(0, max - damage)`，否则剩余和最大耐久都取 1。结果按槽写入 `ArmorStatusModel.Piece`。这里的 `max` 来自 `IlIIllIIIIlIlIllIlIIlIlll()`。工具选择路径的 `bindInventory()` 优先将 `IllIIIIllIIlIIIllIIllIlll()` 绑定为 `mMaxDamage`，两处取值方法有差异。
- **生效中的药水**只保留剩余 tick 大于零的效果。`potionName(id)` 查本地名称表，未知 ID 显示为 `Potion <id>`。放大值下限为 0，`ambient` 固定为 `false`。`PotionStatusModel` 按名称保存效果。渲染器还按每 50 毫秒一 tick 推进模型，每次最多推进 20 tick。
- **快捷栏药水**来自主背包的物品栈。`applyHotbar()` 按物品 ID 识别药水，`singleEffect()` 只接受恰好一种效果的物品，ID 为 6 时归入治疗药水。喷溅标志取自物品损耗字段的 `0x4000` 位。

#### 准星目标与实体快照

`hasTarget()` 检查 `currentTarget()`。`findTargetBinding` 优先绑定 `Minecraft.IlIIllIIlllIlllIllllllIlI` 及其中的 `IllIIlIlIlllIllIlIlllIlll`。精确匹配失败时按字段类型寻找候选，优先选择含枚举字段的结果类型，仅在候选唯一时绑定。缓存的是字段，每次读取当前命中对象，排除玩家自身。缺少玩家、世界或有效命中时返回无目标。详见 [CB 目标字段](CB_TARGET_FIELDS.md)。

`espTargets()` 优先读取世界的 `IlIIIIIlIIlIllIIIIllIIIll` 列表，找不到时扫描首个元素带位置字段的非空列表。快照使用固定宽高 `0.6 × 1.8` 和生命值 `20.0`，相机眼高偏移为 `1.62`，视场角为 `70°`。该列表与准星目标分别读取，字段来源见 [CB 世界实体](CB_WORLD_ENTITIES.md)。

#### CB 探测策略

启用 `-Daac.cbprobe=true` 后，`CbBridge.install` 在 `bind()` 后和 `RootState.start()` 后分别调用 `probeFields("install")`、`probeFields("post")`。探测记录 Minecraft 字段，以及可读取的玩家字段和子对象信息。玩家为空时记录 `cbprobe no player yet`。启用探测且首次在 tick 中读到玩家时，还会执行一次 `probeFields("tick")`。

### OverlayRenderer

`VanillaBridge.renderOverlay` 跳过空对象和 Minecraft 实例，向 `OverlayRenderer.render` 传入 GUI 对象。常规路径读取 `ScaledResolution` 和游戏字体。CB 的 `clientRender` 直接传入 Minecraft 实例，渲染器绑定 CB 字体，按窗口宽高的一半设置 `GL11.glOrtho` 正交投影。

`render()` 轮询输入，在游戏和世界均可用时更新 HUD 模型。ClickGUI 打开，或已在世界内且 `currentScreen()` 返回空值时，才进入 `drawFrame()`。后者按条件绘制常规 HUD、ClickGUI 或 HUD 编辑器。编辑器支持拖动和右键重置布局，布局保存在 `AacPaths.home()` 下的 `hud.json`。

#### HUD 控件与门控

`drawHudInternal()` 通过 `visibleWidgets()` 调用 `HudVisibilityModel.visible()`，按下表检查 13 个注册控件。正常模式要求对应模块已启用。编辑器允许预览和拖动已知控件，实际内容仍取决于游戏状态和数据源。两种模式都隐藏未知 ID。

| 控件 ID | 门控模块 ID |
| --- | --- |
| `watermark` | `watermark` |
| `coords` | `coords_fps` |
| `arraylist` | `text_gui` |
| `potions` | `potion_status` |
| `armor` | `armor_status` |
| `target_info` | `target_indicator` |
| `radar` | `radar` |
| `keystrokes` | `keystrokes` |
| `clock` | `clock` |
| `compass` | `compass` |
| `reach_display` | `reach_display` |
| `duel_info` | `duel_info` |
| `friends` | `friends` |

绘制时钟时，`drawExtraHudWidgets()` 调用 `clockText()` 获取时间文本。`clockText()` 使用 `HudClockModel`，按 `ClockModule` 的 `mode` 设置和系统默认时区格式化时间。

#### ESP 渲染流程

`drawHudInternal()` 在目标信息之后、雷达之前调用 `drawEsp()`。ESP 独立于 13 个 HUD 控件，编辑器也不会绕过 ESP 模块开关。`tracers`、`player_esp` 和 `nametags` 都关闭时，`drawEsp()` 直接返回。

1. `drawEsp()` 从 `HudSource.espTargets()` 取得 `EspTarget` 快照列表。列表非空时，`CameraMath` 根据眼位、相机朝向、视场角和画面宽高比构造视图矩阵和透视投影矩阵。
2. 对每个目标，`espVisible()` 调用 `RenderCullingModel.inRange()` 和 `inFront()`，剔除距眼位超过 64 格、位于相机后方或未达到近裁剪面（0.05 格）的目标。
3. `espGeometry()` 决定是否画框和连线，`nametagColor()` 独立决定标签颜色和透明度。只要有内容要画，`EspModel.projectBox()` 就用上述矩阵将实体包围盒投影到屏幕。每个目标只投影一次，框、连线和标签共用结果，投影框无效时全部跳过。

- `tracers` 按距离和 `players_only` 筛选目标，画框并从屏幕底部中央连线到框中心。`shouldDraw()` 的视线参数固定为 `true`，因此 `through_walls` 不影响这条路径。
- `player_esp` 在 `tracers` 未选中该目标时按自身的距离和 `players_only` 设置筛选。默认只为玩家画框。`drawBox()` 在 `BOX` 和 `BOTH` 模式下返回 `true`，此时才画框。该路径未绘制轮廓，也未读取 `player_esp` 的 `tracers` 和 `scale` 设置。
- `nametags` 可独立显示标签。目标名称非空且距离大于 0 时，标签在投影框上方居中显示名称，生命值大于 0 时追加血量。`nametagLabel()` 通过 `protectText` 处理名称。好友高亮开启时，`friendColor()` 可为好友玩家选用好友颜色。

`NametagScaleModel.scale()` 默认在 4 至 32 格间将缩放比例从 1.5 线性降至 0.5。当前渲染器只调用该模型的 `alpha()`，标签字号不随距离变化。`nametagColor()` 将 32 至 64 格间的线性淡出系数与模块颜色的 alpha 相乘，结果低于 4 时跳过标签。

#### Radar 控件

`drawRadar()` 读取 `RadarModule` 的设置。`radarSize()` 将注册表中的默认宽度 64 像素乘以 `scale`，四舍五入得到控件边长。`mode` 决定背景和边框为圆形（`CIRCLE`）或方形（`SQUARE`）。

雷达单独调用 `HudSource.espTargets()`，无需 ESP 的屏幕投影。模块启用时，`RadarModule.blip()` 按 `players` 和 `mobs` 筛选玩家与非玩家目标。`RadarModel.blip()` 按水平距离和 `range` 过滤目标，并根据相机偏航角计算相对方位。`RadarModel.blipPosition()` 将方位和归一化距离换算为雷达上的点位，正前方朝上。模块关闭时，编辑器仍按这些设置预览雷达，模块开关保持不变。

### 目标选择与按键冲突模型

`AimAssistModule` 在接入 `CandidateProvider` 时将候选 ID 和距离交给 `TargetSwitchModel`。模型默认保留期为 8 tick、切换距离优势为 1 格。当前目标仍在候选中且距离不比最近候选远出超过该优势时，在保留期内继续选当前目标。无效候选会跳过。候选列表为空或没有有效项时返回当前 ID。`AimAssistModule` 通过 `switch_margin`、`sticky_ticks` 设置更新模型参数，目标提供器替换、禁用、启用清理和离开世界时重置相关状态。

`BindManager` 汇总模块键位并调用 `KeybindConflictModel`。键码小于等于 0 不参与冲突。同一正键码分配给至少两个不同模块时形成冲突。冲突结果按键码排序，冲突中的模块 ID 按字典序排列。`wouldConflict` 可在不改键位时检查候选分配。按键按下分发按模块注册顺序切换所有匹配模块，重复 key-down 在收到 key-up 前只处理一次。

## 热注入时序

1. **进入目标 JVM。** launcher 通过 `VirtualMachine.attach(pid)` 和 `loadAgent` 触发 [AacAgent.agentmain][agent]，后者调用 `install(inst, args, "hot-inject")`。`install` 同步执行，开始时设置 `installed`，重复调用会直接返回。当前实现没有解析 `args`，安装异常时也没有重置标记。
2. **识别宿主并构建计划。** 检查 `lunar.dataDir` 和 Genesis 类资源，启动 agent 日志，尝试把 agent JAR 加入 bootstrap 搜索路径。`HookPlan.detectEnvironment` 根据已加载类给出诊断，Lunar 宿主优先。`buildSpecs` 并列装配各套 1.8.9 候选，按 owner 分组。`add` 在组内按方法名、描述符和 hook 名去重。
3. **注册转换器，发布 runtime。** `GameTransformer.setSpecs` 后调用 `inst.addTransformer(t, true)`。接着 [GameBootstrap.attachToAgent][bootstrap] 用运行时重建的 `aac.runtime` 键发布 `GameRuntime` 并启动守护线程 `StatsThread`，每 5 秒向标准输出写一次统计。其他回调由首次 tick 负责安装。
4. **重转换已加载的目标。** `retransformLoaded` 选出计划内已加载且可修改的类，跳过数组、基本类型和接口，批量调用 `retransformClasses`。尚未加载的目标由同一转换器在类加载时处理。没有已加载目标时记录等待日志。
5. **补充加载器搜索路径。** `install` 返回后，非 Lunar 宿主的 `agentmain` 调用 `exposeToGameLoaders`，对符合条件的自定义 `URLClassLoader` 尝试调用公开的 `addURL`。此步骤不负责发布回调。

### 首次 tick 与核心启动

首次 `clientTick` 到来时，`GameRuntime` 保存 Minecraft 实例，设置 `started`，调用 `CoreBridge.install`。这一步由游戏线程触发，可能与 `agentmain` 余下的工作交错。`CoreBridge` 先安装判定和监听器，再用自身的类加载器加载适配器。客户端类名等于 `IlIIIlIlIllIllIllIIllIlIl` 时选择 `CbBridge`，其余走 `VanillaBridge`。

桥接器绑定游戏成员，创建 `OverlayRenderer`，为 `RootState` 设置环境和 `GameApi` 并调用 `start()`。模块表为空时，`start()` 先执行 `Modules.register(modules)`，再加载当前档案。包括首次 tick 在内，每次 `CoreBridge.tick` 都通过适配器驱动 `RootState.tick()`。核心依次处理进出世界、受伤和攻击事件，再调用 `ModuleManager.tick`。模块的 `onTick` 要求游戏和世界均可用且模块已启用。

### 类加载器与补丁边界

- 冷启动从 `premain` 进入同一 `install` 流程。非 Lunar 宿主默认尝试把 agent JAR 追加到 `java.class.path`，仅当 `aac.extendClassPath` 严格等于字符串 `false` 时关闭。Lunar 宿主跳过冷启动的属性扩展和热 attach 的 `addURL`，避免 Genesis 缓存 AAC 类。
- `BytecodePatcher.isPatched` 按类检查重复插桩，补丁器用 `StringBuilder` 构造 key，因此用 ASM 校验 `NEW`/构造器、逐字符 `BIPUSH`/`SIPUSH`、`append(char)` 和 `toString()` 序列，并把字符序列与六个运行时 key 比对；同时保留完整 key 的 ASCII 兼容性扫描。命中后跳过整类。ASM 使用 `COMPUTE_MAXS`，保留原有栈映射帧，为网络通知和入口判定新增的分支及异常处理器显式写帧。补丁不新增字段或方法。
- [CB 入口核对记录][cb-findings] 对应构建 `2026.11.0`。`HookPlan.cheatbreaker1889()` 在上述 CB 客户端类上匹配 `IlIIlIllIlIIIlIlIlllllIlI()V` 和 `IlIIlIIIllIIIlIllIIllIIlI()V`，分别触发 `clientTick` 和 `clientRender`。

## 参考项目与实现边界

[参考仓库审计](REFERENCES.md) 记录了以下设计对照。AAC 的运行时实现见本仓库的 Java 源码，参考项目的原生加载器和工具链不参与运行。

| 参考仓库 | AAC 中对应的实现 |
| --- | --- |
| RiptermsGhost、Mujina-Public、MujinaBaseV2 | `HookPlan` 和 `HookSpec` 描述目标及插入点，`buildSpecs` 在运行时按类汇总。实体返回通知覆盖多个正常出口，不覆盖 `ATHROW`。 |
| DarkClient | 网络按方向分发，监听器异常时继续执行。AAC 只挂单参数发送和入站聊天，出站取消另用独立函数。 |
| OpenCommunity、DarkClient | `ChamsPass` 按线程和嵌套层级保存、恢复 GL 状态，异常退出后的清理依赖同线程后续回调。 |

## 命名空间与映射

AAC 使用 MCP 类名、成员名和描述符作为查找键。`MappingTable` 的查询方向是 **MCP → 运行时**。NAMED 直接使用具名成员，CB 的专用 hook 和桥接字段使用构建对应的混淆名。

| 运行时命名 | 表与注意点 |
| --- | --- |
| SRG（Forge 1.8.9） | `mapping/1.8.9/mcp_to_srg.tsv` 提供 `func_*` / `field_*` 成员。其 `C` 行仍记录打包时的混淆类名。`HookPlan` 对 Forge 明确使用运行时的 `net/minecraft/client/Minecraft`。 |
| OBF（Vanilla / OptiFine） | `mapping/1.8.9/mcp_to_obf.tsv` 提供打包时的类、方法与字段名，例如 1.8.9 的 `ave#s()V`。 |
| CB（CheatBreaker） | `mapping/1.8.9/cb_names.tsv` 当前只提供类映射，由 `Mappings.forCheatBreaker` 显式加载。`cb_classes.tsv` 和 `cb_tick_candidates.tsv` 是离线诊断表，运行时不会自动将其作为成员映射使用。 |
| NAMED（Lunar 具名候选） | `HookPlan.lunar1889` 列出 `net/minecraft/client/Minecraft#runTick()V`。GUI 绘制、世界渲染和网络计划分别添加 NAMED 候选。 |

TSV 使用 UTF-8 和 Tab 分隔，`#` 开头为注释。类名使用斜杠分隔的 JVM internal name。`M` 行的描述符使用 MCP 一侧的类型。如果目标运行时的签名不同，构造 `HookSpec` 时要另行换算。

| 行型 | 列（从左到右） |
| --- | --- |
| `C` | `C → MCP 类 → 运行时类` |
| `T` | `T → MCP 类 → MCP 父类（可空）→ MCP 接口列表（逗号分隔，可空）` |
| `M` | `M → MCP owner → MCP 方法名 → MCP 方法描述符 → 运行时方法名` |
| `F` | `F → MCP owner → MCP 字段名 → 字段描述符或 * → 运行时字段名`。当前解析器按 owner 和字段名查找。 |

[`tools/build_mappings.py`][mapping-tool] 从 `methods.csv`、`fields.csv`、`joined.srg` 生成 SRG/OBF 表。传入 `--jar` 时从本地客户端 JAR 补 `T` 行。CB 用 [`tools/cb_map.py`][cb-map] 和 [`tools/cb_build_table.py`][cb-table] 生成类名表和结构诊断表。[`modules/aac-mapping/build.gradle.kts`][mapping-build] 将映射资源打包到 `aac/mapping/<ver>/`。

## 接入新版本（9 步）

1. **确定版本边界。** 在 [`McVersion.java`][mc-version] 核对版本 ID 的解析和排序。现有规则不适用时再修改。用实际启动命令确认目标 JVM 与 loader。
2. **生成表。** 用 [`tools/build_mappings.py`][mapping-tool] 的 `--mcp`、`--srg`、可选的 `--jar` 和 `--out "mapping/<ver>"` 生成 TSV。若上游映射不再使用 CSV/SRG，在此工具中补充格式转换。
3. **登记并校验资源。** 在 [`Mappings.java`][mappings] 更新 `bundledVersions()`。在 [`MappingsTest.java`][mapping-test] 覆盖目标符号、重载描述符和继承查找。
4. **定义 hook 目标。** 在 [`HookPlan.java`][hook-plan] 增加该版本的 owner、方法名、运行时描述符和插入点。先确定一个可靠的客户端 tick。
5. **装配版本计划。** 在 [`AacAgent.java`][agent] 的 `buildSpecs` 接入新计划。若多个版本使用相同类名，明确版本与命名空间的选择条件，避免误用 1.8.9 候选。
6. **实现游戏接口。** 在 `modules/aac-game/src/main/java/dev/aac/game/` 新增版本桥接类，或扩展 [`VanillaBridge.java`][vanilla-bridge]，实现 [`GameApi.java`][game-api] 和 `CoreBridge.Adapter`。用游戏加载器解析成员和参数类。
7. **选择并初始化桥接器。** 在 [`CoreBridge.java`][core-bridge] 扩展当前固定的适配器查找。所选 bridge 先设置 `RootState` 的环境与 `GameApi`，再调用 `start()`。
8. **补自动测试。** 在 [`AgentCoreTest.java`][agent-test] 增加字节码匹配与不匹配用例，在 [`HookPipelineTest.java`][pipeline-test] 验证转发。必要时在同目录添加桥接测试。
9. **跑真实客户端验收。** 在 `tools/run_<client>_<ver>.py` 记录启动入口（参考 [`tools/run_forge_1889.py`][forge-tool]）。验证补丁、连续 tick、进出本地世界和退出后，再更新 [`README.md`][readme] 的实测矩阵。

## 接入新客户端（7 步）

1. **记录真实入口与进程特征。** 在 [`Environment.java`][environment] 补环境标识。若 attach 候选识别需要调整，在 [`ProcessClassifier.java`][classifier] 补规则和单测。区分启动器 JVM 与游戏 JVM。
2. **识别命名空间并准备表。** 在 [`Namespace.java`][namespace]、[`Mappings.java`][mappings] 接入必要的新命名，更新 `mapping/<ver>/`。用 [`tools/build_mappings.py`][mapping-tool] 生成基础表。CB 等分支需维护专用生成器与构建对应关系。
3. **更新探测与 hook 计划。** 在 [`HookPlan.java`][hook-plan] 增加可验证的环境特征、实际 owner 和方法描述符。冷启动时不要依赖目标游戏类已加载。
4. **接入 agent 并检查加载器可见性。** 在 [`AacAgent.java`][agent] 的 `buildSpecs` 登记计划，按需调整冷启动 classpath 扩展或热注入 `exposeToGameLoaders`。核对内联回调使用的 JDK 类型与属性，确认已加载目标可重转换。
5. **适配游戏对象。** 在 `modules/aac-game/src/main/java/dev/aac/game/` 新增该客户端的 [`GameApi.java`][game-api] 实现，或改 [`VanillaBridge.java`][vanilla-bridge]。在 [`CoreBridge.java`][core-bridge] 选择适配器。用客户端实际类验证成员绑定。
6. **覆盖兼容性回归。** 在 [`AgentCoreTest.java`][agent-test] 测 hook 匹配和重复补丁判断，在 [`HookPipelineTest.java`][pipeline-test] 测 runtime 转发和桥接。同时确认已有客户端不会误命中新规则。
7. **按启动方式验收。** 在 `tools/run_<client>_<ver>.py` 或本页记录启动命令和日志判定条件，分别记录 `premain`、热 attach 的测试结果，再更新 [`README.md`][readme]。

## 新增模块

[Modules.java][modules] 同时维护 `createAll()` 中的构造列表和 `ids()` 中的稳定 ID。模块名、描述、设置和消息来自[语言资源目录][lang]中的两个 JSON 文件。`RootState.start()` 负责注册内置模块和读取档案，桥接器负责连接依赖游戏对象的功能。例如 `VanillaBridge.wireModules()` 在核心启动后为 `aim_assist` 设置 `TargetProvider`。

## 测试策略

- [AgentCoreTest][agent-test] 和 [HookPipelineTest][pipeline-test] 覆盖字节码改写和事件转发。core 测试可用 [FakeGame][fake] 代替游戏接口。
- `logs/agent.log` 记录安装模式、目标类改写和重转换。`patched` 表示该类有匹配的改写，日志中的 `hook spec(s)` 是该类候选规则数。`retransformed` 统计提交并完成重转换的类数。
- `logs/aac.log` 记录核心、桥接器和覆盖层初始化。`[AAC]` 统计行中的 `ticks`、`renders`、`overlays` 分别对应 `clientTick`、`clientRender` 和 `guiRender`。这些计数只说明回调次数。`hud drawn first time` 和 `clickgui drawn first time` 分别记录首次进入相应绘制路径。历史采样见[验证日志](VERIFICATION_LOG.md)。

## 已知限制

- `buildSpecs()` 组装的是 1.8.9 计划。CB 的混淆名绑定到特定构建，Lunar 的具名候选依赖加载器提交的实际类和方法签名。
- CB 没有专用的世界渲染或网络计划。CB 聊天入口可分发本地命令，当前桥接器没有实现聊天反馈输出。
- 当前计划没有单独的攻击和受伤 hook。`EventDetector` 在 tick 中检测攻击键按下沿和 `hurtTime` 增长。`VanillaBridge.leftClick()` 调用游戏点击方法后也会分发攻击事件。

[hooks]: ../modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java
[hook-spec]: ../modules/aac-agent/src/main/java/dev/aac/agent/HookSpec.java
[patcher]: ../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java
[transformer]: ../modules/aac-agent/src/main/java/dev/aac/agent/GameTransformer.java
[bootstrap]: ../modules/aac-game/src/main/java/dev/aac/game/GameBootstrap.java
[runtime]: ../modules/aac-game/src/main/java/dev/aac/game/GameRuntime.java
[cb-bridge]: ../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java
[overlay]: ../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java
[hud-source]: ../modules/aac-game/src/main/java/dev/aac/game/HudSource.java
[root]: ../modules/aac-core/src/main/java/dev/aac/core/RootState.java
[xray]: ../modules/aac-core/src/main/java/dev/aac/core/modules/XrayModule.java
[chams]: ../modules/aac-core/src/main/java/dev/aac/core/modules/ChamsModule.java
[block-esp]: ../modules/aac-core/src/main/java/dev/aac/core/modules/BlockEspModule.java
[blink]: ../modules/aac-core/src/main/java/dev/aac/core/modules/BlinkModule.java
[fake-lag]: ../modules/aac-core/src/main/java/dev/aac/core/modules/FakeLagModule.java
[readme]: ../README.md
[agent]: ../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java
[hook-plan]: ../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java
[agent-test]: ../modules/aac-agent/src/test/java/dev/aac/agent/AgentCoreTest.java
[mc-version]: ../modules/aac-api/src/main/java/dev/aac/api/McVersion.java
[environment]: ../modules/aac-api/src/main/java/dev/aac/api/Environment.java
[namespace]: ../modules/aac-api/src/main/java/dev/aac/api/Namespace.java
[core-bridge]: ../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java
[vanilla-bridge]: ../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java
[pipeline-test]: ../modules/aac-game/src/test/java/dev/aac/game/HookPipelineTest.java
[game-api]: ../modules/aac-core/src/main/java/dev/aac/core/game/GameApi.java
[modules]: ../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java
[lang]: ../modules/aac-core/src/main/resources/assets/aac/lang/
[fake]: ../modules/aac-core/src/test/java/dev/aac/core/modules/FakeGame.java
[classifier]: ../modules/aac-launcher/src/main/java/dev/aac/launcher/ProcessClassifier.java
[mappings]: ../modules/aac-mapping/src/main/java/dev/aac/mapping/Mappings.java
[mapping-build]: ../modules/aac-mapping/build.gradle.kts
[mapping-test]: ../modules/aac-mapping/src/test/java/dev/aac/mapping/MappingsTest.java
[mapping-tool]: ../tools/build_mappings.py
[cb-map]: ../tools/cb_map.py
[cb-table]: ../tools/cb_build_table.py
[forge-tool]: ../tools/run_forge_1889.py
[cb-findings]: CB_FINDINGS.md
