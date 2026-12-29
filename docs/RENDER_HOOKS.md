# AAC 1.8.9 渲染 Hook

当前 agent 只接入 HUD、GUI 和 CB 主循环。Xray 需要在区块生成顶点前决定是否绘制方块，Chams 需要在实体模型绘制期间控制渲染状态，其余标记可共用一个保留世界相机矩阵的绘制点。下文将已注册的入口与待实现的方案分开列出。

## 已注册的渲染入口

[HookPlan.java][plan] 定义目标，[AacAgent.buildSpecs()][agent] 同时装配 OBF、SRG、NAMED 的 GUI 候选和 CheatBreaker（CB）专用规则。以下均为 `ENTRY`，传入局部槽 0 的 `this`。

| 1.8.9 入口 | 逻辑回调 | 接收对象与用途 |
| --- | --- | --- |
| `GuiIngame#renderGameOverlay(F)V` | `Hooks.guiRender` → `guiRender` | `GuiIngame`，游戏内 HUD |
| `GuiScreen#drawScreen(IIF)V` | `Hooks.guiRender` → `guiRender` | `GuiScreen`，菜单等界面执行到基类方法时触发 |
| CB `Minecraft#runGameLoop()V` | `Hooks.clientRender` → `clientRender` | `Minecraft`，CB 每帧驱动覆盖层 |

CB 2026.11.0 的最后一项实际匹配 `IlIIIlIlIllIllIllIIllIlIl#IlIIlIIIllIIIlIllIIllIIlI()V`。前两项可能在同一帧触发，不能用回调次数推断世界帧数。

`Hooks.*` 表示同名分发入口。实际补丁内联 `((BiConsumer) System.getProperties().get("aac.runtime")).accept(hookName, this)`，游戏类无需加载 AAC 类型。[运行协议](PROTOCOL.md) 说明了 `GameRuntime` 经 `CoreBridge` 转发到各 bridge 的流程。

[OverlayRenderer][overlay] 通过反射调用 GL11 和字体，常规路径读取缩放尺寸，CB 路径自行建立正交投影。`drawEsp` 从 `HudSource` 取目标，用 `CameraMath` 和 `EspModel` 将方框投影到屏幕，再画 Tracers。此时无法改变已编译的区块网格或已画完的实体模型。

## 1.8.9 世界渲染点（待接入）

### 从常见叫法定位 MCP 方法

| 查找词 | 两张表的精确匹配结果与替代点 |
| --- | --- |
| `BlockRenderer`、`RenderBlocks`、`renderBlockByRenderType`、`renderStandardBlock` | 两个类名和两个方法名均未命中。方块分派用 `BlockRendererDispatcher#renderBlock`，普通烘焙模型用 `BlockModelRenderer#renderModel`。前者适合作为统一过滤入口。 |
| `RenderManager#renderEntity` / `doRenderEntity` | 有 `RenderManager` 和 `doRenderEntity`，没有单独的 `renderEntity`。另有 `renderEntitySimple`、`renderEntityStatic`、`renderEntityWithPosYaw`。优先选共同分派点，避免在包装方法中重复触发。 |
| `RenderGlobal#renderWorld` | 有 `RenderGlobal`，但 `renderWorld` 和 `renderWorldPass` 都属于 `EntityRenderer`。`RenderGlobal` 负责 `renderEntities`、`renderBlockLayer` 等阶段。 |

### 八个模块如何共用渲染点

建议先在 `EntityRenderer#renderWorldPass` 内定位世界几何绘制完毕、清除深度并切换到手部绘制之前的位置，下称“世界绘制点”。按实际调用顺序确认相机矩阵仍有效。方法头太早，直接在返回前绘制又可能已切换投影。只需实体阶段时，也可以评估 `RenderGlobal#renderEntities` 的正常返回点。

| 模块 | 候选入口或数据来源 | 最小职责 |
| --- | --- | --- |
| Xray | `RenderChunk#rebuildChunk` 期间的 `BlockRendererDispatcher#renderBlock` | 在写入顶点前过滤方块。按层提交的 `RenderGlobal#renderBlockLayer` 已拿不到逐块判断所需的状态。 |
| Chams | `RenderManager#doRenderEntity` → `Render#doRender`，必要时下沉至 `RendererLivingEntity#renderModel` | 在实体分派时筛选目标，在模型绘制范围内应用颜色与渲染模式。 |
| Block ESP | 限距扫描已加载方块，或在 `renderBlock` 收集位置 | 在世界绘制点按缓存画轮廓或填充。区块重建时替换旧记录，卸载时删除。 |
| Storage ESP | 已加载的方块实体，或 `TileEntityRendererDispatcher#renderTileEntity` | 按容器类型和距离过滤，在世界绘制点画盒子。仅观察渲染调用会漏掉被裁剪的容器。 |
| Item ESP | 已加载的 `EntityItem`，或 `doRenderEntity` 的实体参数 | 按物品 ID 和距离过滤，插值后在世界绘制点画框。 |
| Bed Plates | 与 Block ESP 共用床方块位置缓存 | 合并床头与床尾，在世界绘制点确定锚点。文字可投影后交给现有 2D 层。 |
| Trajectories | `renderWorldPass` 的 `partialTicks`、出手位置与初速度 | 调用 `TrajectoriesModule.sample`，在世界绘制点画折线或采样点。 |
| Hitboxes | 实体包围盒，参考 `RenderManager#renderDebugBoundingBox` | 在世界绘制点画包围盒副本，避免依赖原版调试开关。 |

## 在仓库根目录复查映射

以下 PowerShell 命令读取 [SRG 表][srg] 和 [OBF 表][obf]。用 Tab 限定完整列，因此搜 `renderEntity` 不会误把 `renderEntityStatic` 算作命中。

```powershell
$tables = 'mapping/1.8.9/mcp_to_srg.tsv', 'mapping/1.8.9/mcp_to_obf.tsv'
$classes = 'BlockRenderer|RenderBlocks|BlockRendererDispatcher|BlockModelRenderer|RenderChunk|RenderManager|Render|RendererLivingEntity|EntityRenderer|RenderGlobal|TileEntityRendererDispatcher|GuiIngame|GuiScreen'
$methods = 'renderBlockByRenderType|renderStandardBlock|renderBlock|renderModel|rebuildChunk|renderEntity|renderEntitySimple|renderEntityStatic|renderEntityWithPosYaw|doRenderEntity|doRender|renderDebugBoundingBox|renderWorld|renderWorldPass|renderEntities|renderBlockLayer|loadRenderers|drawOutlinedBoundingBox|renderTileEntity|renderGameOverlay|drawScreen'
$patterns = "^C\t[^\t]*/($classes)\t", "^M\t[^\t]*/($classes)\t($methods)\t"
Select-String -LiteralPath $tables -CaseSensitive -Pattern $patterns |
    ForEach-Object { "$($_.Filename) $($_.Line)" }
```

`C` 行按 MCP 内部类名查找。两表的 `C` 行末列都存放打包时的混淆类名。Forge SRG 运行时保留 MCP 包名和类名，例如 `net/minecraft/client/renderer/entity/RenderManager`，只有方法名换成 `func_*`。`M` 行按 **MCP owner、方法名、完整描述符** 三列配对，分别读取两表末列。

### 实查结果（MCP → SRG → OBF）

下表的 MCP 类名均省略 `net/minecraft/client/`。GUI 两类位于 `gui/`，其余位于 `renderer/`，其中 `RenderChunk` 在 `chunk/`，`RenderManager`、`Render`、`RendererLivingEntity` 在 `entity/`，`TileEntityRendererDispatcher` 在 `tileentity/`。SRG 列沿用左侧类名。为便于阅读，第二列省略对象包路径，最后一列用 OBF 的 `C` 行逐个换算参数类型，给出完整运行时签名。

| MCP 类与方法 | MCP 描述符（简写） | SRG 方法 | OBF 类、方法与描述符 |
| --- | --- | --- | --- |
| `GuiIngame#renderGameOverlay` | `(F)V` | `func_175180_a` | `avo#a(F)V` |
| `GuiScreen#drawScreen` | `(IIF)V` | `func_73863_a` | `axu#a(IIF)V` |
| `RenderChunk#rebuildChunk` | `(FFFLChunkCompileTaskGenerator;)V` | `func_178581_b` | `bht#b(FFFLbhn;)V` |
| `BlockRendererDispatcher#renderBlock` | `(LIBlockState;LBlockPos;LIBlockAccess;LWorldRenderer;)Z` | `func_175018_a` | `bgd#a(Lalz;Lcj;Ladq;Lbfd;)Z` |
| `BlockModelRenderer#renderModel` | `(LIBlockAccess;LIBakedModel;LIBlockState;LBlockPos;LWorldRenderer;)Z` | `func_178259_a` | `bgf#a(Ladq;Lboq;Lalz;Lcj;Lbfd;)Z` |
| `BlockModelRenderer#renderModel` | `(LIBlockAccess;LIBakedModel;LIBlockState;LBlockPos;LWorldRenderer;Z)Z` | `func_178267_a` | `bgf#a(Ladq;Lboq;Lalz;Lcj;Lbfd;Z)Z` |
| `RenderManager#renderEntitySimple` | `(LEntity;F)Z` | `func_147937_a` | `biu#a(Lpk;F)Z` |
| `RenderManager#renderEntityStatic` | `(LEntity;FZ)Z` | `func_147936_a` | `biu#a(Lpk;FZ)Z` |
| `RenderManager#renderEntityWithPosYaw` | `(LEntity;DDDFF)Z` | `func_147940_a` | `biu#a(Lpk;DDDFF)Z` |
| `RenderManager#doRenderEntity` | `(LEntity;DDDFFZ)Z` | `func_147939_a` | `biu#a(Lpk;DDDFFZ)Z` |
| `Render#doRender` | `(LEntity;DDDFF)V` | `func_76986_a` | `biv#a(Lpk;DDDFF)V` |
| `RendererLivingEntity#doRender` | `(LEntity;DDDFF)V` | `func_76986_a` | `bjl#a(Lpk;DDDFF)V` |
| `RendererLivingEntity#doRender` | `(LEntityLivingBase;DDDFF)V` | `func_76986_a` | `bjl#a(Lpr;DDDFF)V` |
| `RendererLivingEntity#renderModel` | `(LEntityLivingBase;FFFFFF)V` | `func_77036_a` | `bjl#a(Lpr;FFFFFF)V` |
| `RenderManager#renderDebugBoundingBox` | `(LEntity;DDDFF)V` | `func_85094_b` | `biu#b(Lpk;DDDFF)V` |
| `TileEntityRendererDispatcher#renderTileEntity` | `(LTileEntity;FI)V` | `func_180546_a` | `bhc#a(Lakw;FI)V` |
| `EntityRenderer#renderWorld` | `(FJ)V` | `func_78471_a` | `bfk#b(FJ)V` |
| `EntityRenderer#renderWorldPass` | `(IFJ)V` | `func_175068_a` | `bfk#a(IFJ)V` |
| `RenderGlobal#renderEntities` | `(LEntity;LICamera;F)V` | `func_180446_a` | `bfr#a(Lpk;Lbia;F)V` |
| `RenderGlobal#renderBlockLayer` | `(LEnumWorldBlockLayer;DILEntity;)I` | `func_174977_a` | `bfr#a(Ladf;DILpk;)I` |
| `RenderGlobal#renderBlockLayer` | `(LEnumWorldBlockLayer;)V` | `func_174982_a` | `bfr#a(Ladf;)V` |
| `RenderGlobal#loadRenderers` | `()V` | `func_72712_a` | `bfr#a()V` |
| `RenderGlobal#drawOutlinedBoundingBox` | `(LAxisAlignedBB;IIII)V` | `func_181563_a` | `bfr#a(Laug;IIII)V` |

例如 P0 在两张表中都使用以下 MCP 描述符查询，只有构造 OBF 的 `HookSpec` 时才换成 `(Lalz;Lcj;Ladq;Lbfd;)Z`。

```text
(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockPos;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/WorldRenderer;)Z
```

若目标客户端确有表外类或方法，先从对应版本的客户端 JAR 核对并补采 owner、方法名和描述符，再结合匹配的 `joined.srg`、`methods.csv` 和 `fields.csv` 用 [build_mappings.py][mapping] 补充生成映射。现有 `--jar` 只补类层次 `T` 行，无法单独恢复 MCP 成员名。上文已定位到替代方法的旧名称无需造表补齐。

## 可行性与风险

- **当前 ASM 能力。** [BytecodePatcher][patcher] 使用 `COMPUTE_MAXS` 保留原栈映射帧。现有计划只在方法头加无返回值调用。补丁器也支持 `BEFORE_RETURN`，但它只覆盖正常返回，不覆盖异常退出。只传 `objectArgs[0]`，即使多填槽位也不会传出多个值。`AacAgent.add` 按同一 owner 下的方法名和描述符去重，注册一对入口和出口前还要把插入点纳入去重条件。
- **条件返回与方法内部插入。** P0 要增加布尔结果和分支，P1 的异常清理可能增加异常处理器，P2 需要传出浮点参数。单靠 `COMPUTE_MAXS` 不会生成新分支目标所需的帧。应显式维护帧，或用能解析目标加载器类层次的方案重算帧。热重转换仍须保持类结构，避免新增字段、方法和对 AAC 类的直接引用。
- **命名空间。** `HookPlan.named1889` 目前直接沿用传入描述符。现有 GUI 签名只有基本类型，新目标包含对象，OBF 下必须同时换算 owner 和描述符。不要用 `*` 匹配多组同名的 `a`。例如 `biu#a(Lpk;DDDFF)Z` 和 `biu#a(Lpk;DDDFFZ)Z` 是不同方法。
- **Lunar。** Mixin 可能重写方法体、增加提前返回或重定向调用。按实际送入 transformer 的字节码检查调用目标、描述符、匹配次数及前后矩阵状态。无法唯一定位时停用该项，保留现有 HUD。避免依赖固定指令偏移或假定局部变量表与原版相同。
- **CB。** 混淆类名和成员名可能每个构建都变。按 [CB 核对记录](CB_FINDINGS.md) 对照对应构建的补丁和字节码重新定位。现有 `runGameLoop` 只能提供帧入口，不能据此确认 3D 相机已就绪，也不能套用原版 OBF 名。

## 建议接入顺序与最小实现

在 `HookPlan` 定义目标，由 `AacAgent.buildSpecs` 装配。保留现有 `aac.runtime` 通知协议，在 agent 中单独处理需要返回值或多个参数的调用。按[架构分层](ARCHITECTURE.md)，由 game 桥接解析游戏对象和绘制，core 只负责模块决策。以下为实现建议，尚未做客户端实测。

### P0 · Xray 方块白名单

1. 在 `BlockRendererDispatcher#renderBlock` 入口读取槽 1 的 `IBlockState`。建议另用 JDK `Predicate<Object>` 传递“是否跳过”，由 bridge 将状态解析为注册 ID。判定器缺失、解析失败或模块关闭时走原方法。
2. 判定语义为 `xray.isEnabled() && !xray.shouldShow(blockId, isOpaqueBlock)`。只有命中时才提前返回 `false`，表示未写入几何。必须先检查开关，因为 `XrayModule.shouldShow` 在关闭时也返回 `false`。启用时沿用 `show_all` 和 `XrayModel.DEFAULT_VISIBLE`。
3. 区块可能在工作线程编译。发布不可变的过滤配置快照，缓存状态到 ID 的解析结果，避免逐块反射查找、分配对象或调用 GL。切换开关或白名单后，在客户端线程安排区块重建，首版可评估 `RenderGlobal#loadRenderers` 的全量刷新成本。
4. 分别检查暴露矿石、完全包围的矿石与关闭后的地形恢复。过滤邻块不会自动取消面剔除，若包围矿石仍缺面，再核对带末尾布尔参数的 `BlockModelRenderer#renderModel` 的侧面检查，仅处理白名单方块。

### P1 · Chams 实体着色

在 `RenderManager#doRenderEntity` 的实体绘制前读取槽 1 的 `Entity`，用 `ChamsModule.shouldRender` 筛选。先实现单次绘制，按 `visibleColor()` 和 `renderType()` 设置颜色与平面、纹理或线框模式。渲染器若重新绑定纹理或重置颜色，将应用范围收紧到 `RendererLivingEntity#renderModel`。这里的渲染类型来自 AAC 模块。

只包围目标模型的绘制调用，按 `try/finally` 语义恢复颜色、纹理、混合、深度测试、深度写入和多边形模式，保持游戏 GL 状态缓存同步。检查异常退出、下一实体、阴影和 HUD 均无残留着色后，再考虑遮挡色的第二次绘制。

### P2 · 实体盒子与命中箱

先在世界绘制点画一个已知实体的轴对齐包围盒（AABB）。取 `renderWorldPass` 的 `partialTicks` 插值实体位置，将当前 AABB 平移到插值位置，再减去同帧渲染原点一次。可复用 `RenderGlobal#drawOutlinedBoundingBox` 绘制。按世界渲染 pass 区分视图，避免每个实体回调都重画整批盒子。

接入 `HitboxesModule.shouldDraw` 和 `expandAmount()` 时只扩展绘制副本，保持游戏碰撞与命中判定不变。移动相机和目标检查框体是否跟随，再复用同一绘制点接入 Item ESP、Block ESP、Storage ESP、Bed Plates 和 Trajectories。离开世界时清空缓存，确认重进世界后无旧标记。

[plan]: ../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java
[agent]: ../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java
[patcher]: ../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java
[overlay]: ../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java
[srg]: ../mapping/1.8.9/mcp_to_srg.tsv
[obf]: ../mapping/1.8.9/mcp_to_obf.tsv
[mapping]: ../tools/build_mappings.py

## Agent 侧实现状态

`aac-agent` 已为 1.8.9 Vanilla/Forge 增加 `renderBlock`（`BlockRendererDispatcher#renderBlock`）和 `renderEntity`（`RenderManager#doRenderEntity`）两个 `ENTRY` hook，并按 OBF、SRG、NAMED 映射选择运行时 owner、方法名和描述符。内联分发分别传入 `IBlockState` 与 `Entity` 参数；绘制层尚未接入，Xray 过滤、Chams 状态控制及各类世界标记仍待后续实现。

### `renderBlock` / `renderBlockPos` / `renderEntity`

OBF、SRG、NAMED 三套计划现均注册以下三个 `ENTRY` hook。每次进入 `BlockRendererDispatcher#renderBlock`，Agent 在原方法体执行前依次向 `aac.runtime` 分发两次通知。

| Hook | 目标方法 | 局部变量槽与参数 |
| --- | --- | --- |
| `renderBlock` | `BlockRendererDispatcher#renderBlock` | 槽 1，`IBlockState` |
| `renderBlockPos` | 同一次 `BlockRendererDispatcher#renderBlock` 调用 | 槽 2，`BlockPos` |
| `renderEntity` | `RenderManager#doRenderEntity` | 槽 1，`Entity` |

`AacAgent.add` 现按 owner、方法名、描述符和 hook 名去重。`BytecodePatcher.visitCode` 按注册顺序逐个分发，每次仍只传一个对象。区块重建可能并行执行，状态和位置的先后顺序只对同一线程上的同一次调用成立。这些通知不改变原方法的返回值。

### renderBlockCancel 协议与示例（匹配方块状态 -> 取消渲染）

**本次仅完成 agent 侧。** OBF、SRG、NAMED 均在同一个 `BlockRendererDispatcher#renderBlock(IBlockState, BlockPos, IBlockAccess, WorldRenderer)Z` 入口依次执行 `renderBlock`、`renderBlockPos` 和 `renderBlockCancel`。即使取消渲染，前两条通知也已发出。第三个 hook 从 `System.getProperties()` 读取独立的 `aac.blockCancel` 属性（`Hooks.BLOCK_CANCEL_KEY`），调用 `Function<Object, Boolean>.apply`，传入槽 1 的 `IBlockState`。

- 只有 `Boolean.TRUE.equals(result)` 成立时才跳过整个原方法体，执行 `ICONST_0`、`IRETURN` 返回 `false`，表示未写入几何。
- 属性缺失、类型错误、返回 `false` 或 `null`、读取或调用抛出异常时，继续执行原方法并保留其返回值。

示例中，`hiddenState` 是调用方已选定的方块状态。使用 `put` 注册函数对象，停止过滤时移除自己注册的函数。

```java
java.util.function.Function<Object, Boolean> cancel =
        state -> state != null && state.equals(hiddenState);
System.getProperties().put("aac.blockCancel", cancel);

// 关闭过滤时
System.getProperties().remove("aac.blockCancel", cancel);
```

`Hooks.blockCancel(state)` 可直接测试取消判定，返回 `true` 表示应跳过渲染。实际插桩内联 JDK 调用，不引用 AAC 类。属性名沿用 `aac.runtime` 和 `aac.chat` 的字面量写法，兼作类级重复插桩标记。三个协议的属性相互独立。

游戏侧接线留待后续任务完成，包括解析方块状态、结合 Xray 开关和白名单发布线程安全的判定函数，以及在配置变化时触发区块重建。当前 agent 不会自行启用过滤。

## Xray 接线实现状态

`CoreBridge.install` 在 `aac.blockCancel` 尚未设置时发布 `Function<Object, Boolean>`。参数是 `IBlockState`，仅当返回 `Boolean.TRUE` 时，Agent 才让 `BlockRendererDispatcher#renderBlock` 提前返回 `false`。判定要求 Xray 已启用且玩家处于世界中。桥接读取方块注册名，必要时回退到旧版 unlocalized name，再复用 `XrayModule.shouldShow` 的内置矿石白名单和 `show_all` 设置。无法取得状态、模块、世界或方块名称时返回 `false`，保留原版渲染路径。

此接线适用于 Vanilla/Forge/Lunar 的 OBF、SRG、NAMED 命名环境。CB 暂未接入方块渲染取消 hook。当前实现尚未处理设置变化后的区块重建，仍待进世界实测白名单显示、遮挡矿石和关闭 Xray 后的地形恢复。

### `renderEntity` / `renderEntityReturn` 成对通知

Agent 已为 1.8.9 的 OBF、SRG、NAMED 三套映射注册同一对 hook，目标为上表中的 `RenderManager#doRenderEntity`。SRG 和 NAMED 的方法描述符为 `(Lnet/minecraft/entity/Entity;DDDFFZ)Z`，OBF 为 `(Lpk;DDDFFZ)Z`。两次通知都从局部变量槽 1 读取实体，经 `aac.runtime` 分发，回调描述符均为 `(Ljava/lang/Object;)V`。

| 插入点 | 回调 | 时机 |
| --- | --- | --- |
| `ENTRY` | `Hooks.renderEntity(Object entity)` | 进入原方法体前 |
| `BEFORE_RETURN` | `Hooks.renderEntityReturn(Object entity)` | 每个正常返回点的 `IRETURN` 前，包括提前返回 `false` 的路径 |

返回通知只接收实体。原布尔结果保留在操作数栈上，通知结束后由原指令返回。两处插桩都不增加控制流分支，沿用原栈映射帧和 `COMPUTE_MAXS`。

后续游戏侧接入 Chams 时，建议在渲染线程按调用层级配对处理。

1. 进入时筛选实体，保存即将修改的 GL 状态和当前颜色，再设置目标颜色及渲染模式。嵌套绘制时每次调用都压栈，跳过的实体也压入空操作标记，避免提前恢复外层状态。
2. 正常返回时弹出本次记录，按保存值恢复颜色、纹理、混合、深度测试、深度写入及多边形模式，并保持游戏的 GL 状态缓存同步。恢复时以入口记录为准，避免模块开关变化导致漏恢复。

**异常退出不会触发 `BEFORE_RETURN`。** 游戏侧还需为异常路径安排兜底清理。当前仅完成 Agent 通知，尚未接入 Chams 着色或在客户端验证 GL 状态恢复。

参考实现中，Mujina-Public 的 `Patcher.java` 分开发送渲染前后事件，MujinaBaseV2 的 `ReturnThrowMethodModifier.java` 单独处理 `ATHROW`。状态恢复可参考 OpenCommunity 的 `ItemChams.cpp` 对 GL 属性和矩阵的成对压栈与出栈，以及 DarkClient 的 `gl_state.rs` 在同一线程和 GL 上下文中恢复捕获值的做法。
