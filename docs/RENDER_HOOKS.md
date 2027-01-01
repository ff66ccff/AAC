# AAC 1.8.9 渲染 Hook

世界渲染分为相机准备和几何提交两个阶段。下文记录 1.8.9 的目标映射、实际接线与离线验证边界。四端进世界验收仍待完成。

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

## 1.8.9 世界渲染点与后续标记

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

- [BytecodePatcher][patcher] 使用 `COMPUTE_MAXS`，保留宿主的栈映射帧。方块判定的分支和实体异常处理器显式提供帧。实体处理器排在宿主处理器之后，只清理向外传播的异常，并重新抛出原异常。
- **命名空间。** `HookPlan.named1889` 目前直接沿用传入描述符。现有 GUI 签名只有基本类型，新目标包含对象，OBF 下必须同时换算 owner 和描述符。不要用 `*` 匹配多组同名的 `a`。例如 `biu#a(Lpk;DDDFF)Z` 和 `biu#a(Lpk;DDDFFZ)Z` 是不同方法。
- **Lunar。** Mixin 可能重写方法体、增加提前返回或重定向调用。按实际送入 transformer 的字节码检查调用目标、描述符、匹配次数及前后矩阵状态。无法唯一定位时停用该项，保留现有 HUD。避免依赖固定指令偏移或假定局部变量表与原版相同。
- **CB。** 混淆类名和成员名可能每个构建都变。按 [CB 核对记录](CB_FINDINGS.md) 对照对应构建的补丁和字节码重新定位。现有 `runGameLoop` 只能提供帧入口，不能据此确认 3D 相机已就绪，也不能套用原版 OBF 名。

## P0.2 渲染接线与验证边界

### 世界几何与屏幕投影

`worldRender` 在 `renderWorldPass(IFJ)V` 开头更新临时相机。`WorldFrame` 暂存绘制命令，等方法体进入 `hand` 分析区段时，通过 `worldGeometry` 传入槽 2 的 `partialTicks`。此处需要世界矩阵和地形深度仍然有效。每个 pass 最多提交一次。缺少该标记、视点字段不可用或矩阵已经正交化时跳过 3D，HUD 回退到 `CameraMath`。各客户端的实际插入位置还需核对。

- 先用双精度计算桥接眼点和插值渲染原点的差值。3D 顶点加上这个差值，HUD 使用做了同样平移的 modelview 和同帧 projection。CB 用已映射的 `prevPos` 近似上一帧位置。移动目标仍受桥接快照更新频率限制。
- Item、Storage、Projectiles 两层共用当帧目标列表和框尺寸。可见性、视口及重复容器筛选先于数量限制。Block ESP、Search、Spawner Finder 按坐标稳定抽样，同一位置采用最新记录。Bed Plates 仍为床两半中点上方的投影标签。方块记录过期后标记会消失。
- `WorldGl` 通过兼容模式属性栈保存颜色、点线、混合、深度及开关。标记不写深度。按模块切换透视，轨迹与 Xray 标记使用地形深度。顶点提交异常时配对结束图元，初始化失败也回滚已保存的属性。

### 区块过滤与重建

OBF、SRG、NAMED 的 `renderBlockCancel` 过滤方块。`Block.shouldSideBeRendered` 的 `exposeBlockSide` 只在相邻状态被同一过滤规则排除时强制显示该面。相邻矿石均保留、状态不可读、关闭或 `show_all` 时交给原方法。该路径不改方块和碰撞。自定义模型若绕过该方法，仍可能缺面。

`XrayRefresh` 在客户端 tick 比对世界身份和生效的过滤规则。开关、`show_all`、自定义列表和有效黑名单变化触发 `RenderGlobal.loadRenderers()`。过滤影响全部已编译区块，因此使用全量重载，切换时可能卡顿。纯标记样式不触发重载。调用失败后跳过 20 tick 再试。CB 目前只有方块过滤，缺少重载和相邻面判定映射，仍需手动重建。

### 实体着色与退出

单次绘制中，Chams 同开填充和描边时优先线框，使用配置线宽。HitColor 开启填充且目标通过过滤时，受伤色覆盖基础色，沿用 Chams 的几何模式。单独使用 HitColor 时也处理高位为 1 的 ARGB。半透明颜色使用源 alpha 与一减源 alpha 混合。未实现遮挡色第二遍。原版实体渲染器仍可能在绘制中改色。

正常返回及未捕获异常均触发 `renderEntityReturn`。桥接恢复纹理、颜色与多边形模式，`EntityTint` 恢复属性栈。CB 某一层恢复失败时继续清理外层。检查后续实体、手部与 HUD，尤其是嵌套渲染和模块中途关闭。

### 相机、披风与背包

相机键按 FreeCam、Rearview、Freelook 顺序互斥。失焦、打开界面或重绑时退出，持续按住的键须释放后再按。FreeCam 在可解析移动字段时清空玩家最终移动采样。CB 仍使用已有按键释放逻辑。未验证鼠标边缘点击。关闭 `affect_fog` 后不再请求水雾相机效果。缺失有效玩家名的 OptiFine 披风和无效自定义地址回退到原披风。CB 使用容器身份判定背包，和无 FBO 的路径一样回退为暗化。实际颜色、暗化层次、在线纹理与水下雾效均待实机确认。

### 离线证据与手测

`RenderLifecycleTest` 执行改写后的测试类，覆盖手部阶段、原方法自行捕获和向外抛出的异常、相邻面判定与回退。`WorldFrameTest` 使用模拟 GL 验证插值原点、远坐标投影、遮挡筛选、颜色混合和失败清理。`XrayRefreshTest` 与 `XrayBlockCancelTest` 验证重载请求和邻面规则。`RenderFallbackTest` 与 `RenderBoundariesTest` 覆盖输入与降级条件。上述测试没有创建真实 GL 上下文。按[进世界计划](IN_WORLD_TEST_PLAN.md)分别记录四个客户端的版本、同机位开关前后截图、移动录像、失败步骤及恢复情况。

[plan]: ../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java
[agent]: ../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java
[patcher]: ../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java
[overlay]: ../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java
[srg]: ../mapping/1.8.9/mcp_to_srg.tsv
[obf]: ../mapping/1.8.9/mcp_to_obf.tsv
[mapping]: ../tools/build_mappings.py

## 历史接线记录

以下保留最初的模块接线范围。当前提交时机、深度和异常处理见上文 P0.2。

## 2026-12-30：Item/Storage## 2026-12-30：Item/Storage ESP Overlay 已接线

`OverlayRenderer.itemStorageMarkers()` 从 `HudSource.itemTargets()/storageTargets()` 取数据并投影为 2D 屏幕框/标签/tracer；`VanillaBridge.itemTargetsFrom()` 通过 Item 注册表补充物品 id（回退为显示名归一化），`storageTargetsFrom()` 补充 `minecraft:*` 方块 id。Item ESP 按 `item_esp` 的 mode/distance/color/tracers 过滤；Storage ESP 按 `storage_esp` 的 BOX/OUTLINE/BOTH、distance/chance、颜色与 tracers 绘制。`OverlayRendererTest` 覆盖投影、过滤与容错；进世界画面实测仍待 Phase 5。

## 2026-12-30：worldRender 3D 渲染通道

- Hook：`HookPlan.worldRender1889` 新增 `EntityRenderer#renderWorldPass(IFJ)V`（OBF `bfk#a(IFJ)V`、SRG `func_175068_a(IFJ)V`、NAMED `renderWorldPass(IFJ)V`），参数槽 0（`this`）作为 Object 传入，hook 名 `worldRender`；CB 已接入 `EntityRenderer#renderWorldPass(IFJ)V` 对应目标。
- 分发：`Hooks.worldRender` → `GameRuntime.onHook("worldRender")` → `CoreBridge.worldRender` → `Adapter.onWorldRender`。
- 绘制：`VanillaBridge.onWorldRender` 经新增 `WorldGl`（反射 GL11，保存/恢复 texture/blend/depth/lineWidth/pointSize，关闭深度测试以便透视）绘制相机相对坐标：
  - **Storage ESP 3D**：方块中心 ±0.5 的 AABB，`storage_esp` 的 BOX/OUTLINE/BOTH 决定填充/轮廓，颜色按 `StorageEspModel.tracerColor`；
  - **Item ESP 3D**：掉落物 0.25 方框，颜色 `item_esp.color()`，按 mode/distance 过滤；
  - **Hitboxes**：`espTargets()` 按 `HitboxesModule.shouldDraw(player, true)` 与 `expandAmount()` 绘制实体 AABB（`HitboxesModule.color()` 新增读取）；
  - **Trajectories**：`only_while_holding` 检查主手非空后，按 `CameraMath.lookVector(yaw,pitch)*1.5`、重力 0.03 调用 `TrajectoriesModule.sample`，按 LINE/DOTS/LINE_DOTS 绘制折线/点；
  - **BedPlates**：`OverlayRenderer.bedMarkers` 从近期 `blockRecords` 中识别 `minecraft:bed[...]`，按 `bed_plates` 的 text/distance 投影显示 "Bed" 标签（2D 屏幕投影）。
- 失败隔离：`worldGlFailed` 首次异常后记录一次 `3D world render disabled for this bridge: ...` 并停用，不再逐帧报错。世界通道的 GL 状态假设与进世界画面**尚未实机验证**（见 `VERIFICATION_LOG.md`）。
