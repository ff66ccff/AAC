# CheatBreaker 1.8.9（2026.11.0）：World 实体集合静态核查

> 注：本页混淆名与行号对应 CB 2026.11.0；2026.12.3（当前构建）的新名见 [cb_2026_12_3.tsv](../mapping/1.8.9/cb_2026_12_3.tsv) 与 `CbNames`，旧名作为兼容表保留。

## 结论

`WorldClient`（`IlIIIIllIIllIlIllllIlllll`）直接继承 `World`（`IlIlIIIIIlIllIIlllIIIIlll`）；`World` 直接继承 `java.lang.Object`。`WorldClient` 本身没有声明 `List<Entity>`，它声明了三个 Set，其中两个是 `Set<Entity>`，另一个的元素类型是 `IlIIlIlIlIllIlIlIllIlllIl`。父类有三个 `List<Entity>` 字段和一个玩家列表。

若 `CbBridge.espTargets()` 需要遍历当前世界全部已登记实体，静态证据最强的候选是父类字段 `IlIIIIIlIIlIllIIIIllIIIll`（`List<IllIllIIllllIllIIlIllllIl>`，元素类型为 Entity）。加入、移除、筛选遍历和 getter 都指向该字段。但本次没有找到足以证明游戏 tick 循环对该字段每项调用 Entity tick 的证据；因此“加载实体集合”与“本帧正在 tick 的集合”不可直接画等号。tick 专用候选 `IllIlIIIIlllIlIIllllIIllI` 的实际角色也未静态确认。**需运行时验证** tick 语义及 CbBridge 适用字段。

Entity 坐标在该 class 中是公开字段，不是 `getPosX/Y/Z()` 形式的 getter：X=`IlIIIlIlIIlllIllIlIIIIllI`、Y=`IlllllIIllIIllIIIIIllIIIl`、Z=`IllllIlIlIIlIIlIlllIIIIIl`，三者在 `javap -p -v` 中的 descriptor 都是 `D`。可读实体名称对应公开无参 `String f_()`：`javap -p -c` 显示它在 0–11 按条件返回自定义名，在 12–74 取得/格式化实体名。`IllIllllIIIIIlIIlIllllllI()` 虽也返回 String，但偏移 0–4 只是调用静态 helper 并直接返回，不能据返回类型将它当作 `getName()`。Minecraft 的 `IllIIIIIIllllIlIIIIIllIIl` 是 `WorldClient` 实例字段；方法链中的 `getfield` 已确认它的类型。

## 字段清单与证据

以下签名来自 `javap -p -v` 的 `Signature` 属性；偏移是 `javap -p -c` 中各方法自己的字节码偏移。这里的 “Entity” 指 `IllIllIIllllIllIIlIllllIl`，“Player” 指 `IlIIlllIIIIlIllllIIlIIllI`。

| 声明类 | 字段 | 声明类型/泛型 | 静态证据与判断 |
|---|---|---|---|
| World | `IlIIIIIlIIlIllIIIIllIIIll` | `List<Entity>` | `IlIIllllIIIIIlIIIIllIIIll(Entity)` 在 97 取字段、101 `List.add`；移除方法 `IlIlIllllIIIllIlIlIIlIllI(Entity)` 在 64 取字段、68 `List.remove`。`IlIlIllIIllIIlIllIIlIllII()` 在 1 取字段并返回。`IlIIllllIIIIIlIIIIllIIIll(Class, Predicate)` 在 5 取字段、8 调 `iterator`，遍历实体并构造筛选结果。是全部已登记实体列表的最强候选。**未由这些证据证明是 tick 专用列表。** |
| World | `IlIIIllllIllIIIIlIlllIlll` | `List<Player>` | `IlIIllllIIIIIlIIIIllIIIll(Entity)` 中 57 判断 `instanceof Player`，仅分支成立时在 70 取字段、76 `add`；实体移除方法在 44 取字段、48 `remove`。玩家子集，不适合作为全部 ESP 目标源。 |
| World | `IllIlIIIIlllIlIIllllIIllI` | `List<Entity>` | `IlIIllIIIIlIlIllIlIIlIlll(Entity)` 在 1 取字段、4 `add`；`IlIIIIIIlllIlIIIllIlllIIl()` 在 40 取字段、43 `size`、52 取字段、56 `get` 并将元素转为 Entity，之后在 176、183 按索引移除。它是被逐项处理的实体列表候选，但当前证据没有证明这段循环调用了 Entity tick，语义需运行时验证。 |
| World | `IlllIlIIlIlIlIllIlIlIIlll` | `List<Entity>` | `IllIIlIlIlllIllIlIlllIlll(Collection)` 在 1 取字段、5 `addAll`。`IllIIIIllIIlIIIllIIllIlll()` 在 1 用它对主列表 `removeAll`，随后按索引遍历并移除实体，最后 `clear`（偏移 214、218、231–252、341、344）。这是待卸载/移除队列，不应作为 ESP 列表。 |
| World | `IlIlIllIlllIIlIIIlllIllll` | `List<IlllIlllIlllIllllIIllIIII>` | `IlIIIlIllIlIlIlIlIIIIIIll(Entity)` 在 2–34 按索引遍历并调用列表元素的 Entity 参数方法；不是 `List<Entity>`，更像实体监听器集合，不作为 ESP 候选。 |
| World | `IlIIlIIIllIIIlIllIIllIIlI` | `List<IllllIIIIllIIlIIIlIIIlIII>` | 不是 Entity 泛型。 |
| World | `IlIIlIlIIllIIlllIIllIlIII` | `List<IllllIIIIllIIlIIIlIIIlIII>` | 不是 Entity 泛型。 |
| World | `IlIIlllIIIllIlIIIllIIIlII` | `List<IllllIIIIllIIlIIIlIIIlIII>` | 不是 Entity 泛型。 |
| World | `IlllllIIlIIIlllIIIllIIIII` | `List<IllllIIIIllIIlIIIlIIIlIII>` | 不是 Entity 泛型。 |
| World | `IlllIIlIIlIIlIllIllllllII` | `Set<IlIIlIlIlIllIlIlIllIlllIl>` | 不是 Entity 泛型。 |
| WorldClient | `IlIIIIlIIlIlIlIllllIlIllI` | `Set<Entity>` | `IlIIIlIllIlIlIlIlIIIIIIll(Entity)` 在 7 取字段、11 `Set.add`；Entity 移除路径在 6、9 `contains`，18、23 `remove`。是实体集合，但没有证据表明它包含全部已加载实体。 |
| WorldClient | `IllllIIlIIIlllllIIIlIlIlI` | `Set<Entity>` | 同一加入方法在检查结果为 false 的分支于 22 取字段、26 `add`。`IllIIlIlIlllIllIlIlllIlll()` 在 71–97 遍历该集合，101–111 移除元素，并在 113–130 检查主实体列表后重新登记。符合待处理集合行为，不是首选实体快照。 |
| WorldClient | `IllIIlIlIlllIllIlIlllIlll` | `Set<IlIIlIlIlIllIlIlIllIlllIl>` | 泛型不是 Entity。WorldClient 的 `IlIIIlIllIlIlIlIlIIIIIIll()` 在 4–43 对该集合执行 `retainAll/size/clear`，无实体 tick 证明。 |

注意：`WorldClient` 构造代码把 `IlIIIIlIIlIlIlIllllIlIllI` 和 `IllllIIlIIIlllllIIIlIlIlI` 初始化为 HashSet；字段的泛型只证明声明元素类型，不代表其运行时集合在所有生命周期阶段都非空或语义相同。

## tick 判定与桥接建议

WorldClient 的无参 `IlIIIlIllIlIlIlIlIIIIIIll()` 在偏移 1 调父类同名无参方法，然后处理自己的集合；这能证明该方法属于世界更新路径，但没有在这段 WorldClient 方法里出现对 Entity 列表执行 `Entity.tick()` 的证据。父类实体主列表的注册、删除和筛选遍历证据很完整；而另一个 Entity 列表 `IllIlIIIIlllIlIIllllIIllI` 有按索引逐项处理的循环。仅凭这些片段不能断定哪个集合正是游戏循环每 tick 调用的列表。

建议 `CbBridge.ensureWorld` 先从 Minecraft 字段 `IllIIIIIIllllIlIIIIIllIIl` 取得 WorldClient。对 `espTargets`，优先把 `IlIIIIIlIIlIllIIIIllIIIll` 作为全体已登记 Entity 候选；在确认前将其标记为静态候选。不要把玩家专用 `IlIIIllllIllIIIIlIlllIlll`、待卸载 `IlllIlIIlIlIlIllIlIlIIlll` 或未确认的 tick 候选 `IllIlIIIIlllIlIIllllIIllI` 混为同一语义。

运行时探测建议在进入世界后、主线程上以低频率（例如每秒一次）记录：主实体列表、tick 候选列表、待卸载列表的字段名、size、前几个元素的运行时类名、是否含本地玩家，以及各列表是否随实体出现/离开而变化；玩家列表可单独记录。若需证明 tick 归属，再对候选循环/Entity tick 方法做临时探针，记录本帧被调用的实体 identity，并与候选列表成员比对。不要在每帧完整打印实体，以免刷屏和改变时序。桥接读取坐标字段 `IlIIIlIlIIlllIllIlIIIIllI` / `IlllllIIllIIllIIIIIllIIIl` / `IllllIlIlIIlIIlIlllIIIIIl`，读取名称时调用 `f_()`；不应把 `IllIllllIIIIIlIIlIllllllI()` 当成 getName。

## 复查命令

以下命令仅读取补丁 JAR 或已解包 class，不构建项目，也不改源码：

```powershell
$cp = 'E:\personal\Temp\opencode\cb_patch'
$patch = 'C:\Users\66ccff\AppData\Roaming\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch'

# 继承链、字段描述符及 Signature（泛型）
javap -p -v -cp $cp IlIIIIllIIllIlIllllIlllll
javap -p -v -cp $cp IlIlIIIIIlIllIIlllIIIIlll

# WorldClient 更新/实体注册与 World 父类实体列表的 add/remove/遍历
javap -p -c -cp $cp IlIIIIllIIllIlIllllIlllll
javap -p -c -cp $cp IlIlIIIIIlIllIIlllIIIIlll

# 实际 Minecraft 方法以及 Entity 可见方法/字段
javap -p -c -cp $cp IlIIIlIlIllIllIllIIllIlIl
javap -p -v -cp $cp IllIllIIllllIllIIlIllllIl
javap -p -c -cp $cp IllIllIIllllIllIIlIllllIl
```

`javap -p -v` 输出中的 `descriptor: Ljava/util/List;` 只说明擦除后的类型；必须同时核对其后 `Signature:` 行才能得到泛型类型。上述静态分析没有运行游戏，tick 列表语义仍需运行时验证。
