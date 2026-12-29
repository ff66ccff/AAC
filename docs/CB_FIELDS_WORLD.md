# CheatBreaker 1.8.9（2026.11.0）世界与实体列表

> 注：本页混淆名与行号对应 CB 2026.11.0；2026.12.3（当前构建）的新名见 [cb_2026_12_3.tsv](../mapping/1.8.9/cb_2026_12_3.tsv) 与 `CbNames`，旧名作为兼容表保留。

## 1. Minecraft 字段表

Minecraft（`IlIIIlIlIllIllIllIIllIlIl`）通过四个公开实例字段分别保存本地玩家、客户端世界、当前界面和游戏设置。下表按 `javap -p -c` 的声明和指令核对。可读名称表示根据调用行为判断的用途，数字是各方法内的字节码偏移。未启动客户端。

| 用途 | Minecraft 字段名 | 声明类型 | 字节码依据 |
| --- | --- | --- | --- |
| 本地玩家（player） | `IlllllIIlIIIlllIIIllIIIII` | `IlllIIIIlllIIIllllIIlIllI` | 切换世界时在 260 读取玩家，在 263 将其传给新世界的实体加入方法。 |
| 客户端世界（world） | `IllIIIIIIllllIlIIIIIllIIl` | `IlIIIIllIIllIlIllllIlllll`（WorldClient） | `IlIIIlIllIlIlIlIlIIIIIIll(WorldClient, String)` 在 160 将第一个参数写入此字段。 |
| 当前界面（screen） | `IllIIlIIllIIlIlIIllIlIIll` | `IlIIIllIlIIIlIIIlIIIlllIl`（GuiScreen） | `IlIIIlIllIlIlIlIlIIIIIIll(GuiScreen)` 在 195 写入界面，界面非空时在 233 调用界面方法并传入 Minecraft 和两个整数。 |
| 游戏设置（GameSettings） | `IlIIIllIIIlllIllIlIIIIlIl` | `IllIlIlIlIllIlllIIIlIlIll` | `IllIlIIlIIIlIIllIIIlIIlll()` 在 10 调用接收 Minecraft 和 File 的构造器，在 13 写入此字段。 |

## 2. World 类字段与 List 字段表

`javap -p` 显示，WorldClient（`IlIIIIllIIllIlIllllIlllll`）直接继承抽象类 World（`IlIlIIIIIlIllIIlllIIIIlll`）。WorldClient 自身声明 9 个字段，其中没有 `java.util.List`。World 声明 43 个公开实例字段，其中 9 个为 `java.util.List`。

查找字段时要同时核对声明类、字段名和类型。例如，`IllIIIIIIllllIlIIIIIllIIl` 在 Minecraft 中指向 WorldClient，在 World 中则是 `java.util.Calendar`。本仓库的运行时探测记录见 [CB_ARMOR_POTIONS.md 的实测补充](CB_ARMOR_POTIONS.md#运行时实测补充已接入-cbbridge)；实体列表的运行时核对也记于 [CB_FIELDS_MORE.md](CB_FIELDS_MORE.md#运行时探测确认cbprobe)。

### World 声明的 9 个 List

`playerEntities` 只收录玩家，`loadedEntityList` 同时收录玩家和非玩家。这里的“已加载”指已加入世界的实体，静态分析无法确认它们是否每刻都执行更新。有三个列表的元素类型都是 Entity（`IllIllIIllllIllIIlIllllIl`），仅凭泛型无法区分它们。

| 用途 | World 字段名 | 声明类型 | 字节码依据 |
| --- | --- | --- | --- |
| 玩家列表 `playerEntities` | `IlIIIllllIllIIIIlIlllIlll` | `List<IlIIlllIIIIlIllllIIlIIllI>` | 加入时仅玩家分支执行 `add`（76），移除时也检查玩家类型（5）。 |
| 已加载实体列表 `loadedEntityList` | `IlIIIIIlIIlIllIIIIllIIIll` | `List<IllIllIIllllIllIIlIllllIl>` | 玩家和非玩家通过加入检查后都执行 `add`（101），移除时共用 `remove`（68）。 |
| 待卸载实体 | `IlllIlIIlIlIlIllIlIlIIlll` | `List<IllIllIIllllIllIIlIllllIl>` | 客户端清理时将此列表传给已加载实体列表的 `removeAll`（8），随后清空此列表（131）。 |
| 单独遍历的实体 | `IllIlIIIIlllIlIIllllIIllI` | `List<IllIllIIllllIllIIlIllllIl>` | 更新时按索引取元素（52–61），调用 `b_()`（76）。仅据此无法确定具体实体种类。 |
| 按位置登记的对象（主列表） | `IlIIlIlIIllIIlllIIllIlIII` | `List<IllllIIIIllIIlIIIlIIIlIII>` | 登记时先向此列表添加对象（1–5），再检查对象是否实现更新接口（16）。 |
| 需要更新的对象 | `IlIIlllIIIllIlIIIllIIIlII` | `List<IllllIIIIllIIlIIIlIIIlIII>` | 登记时通过接口检查才加入（23–27）。更新时取迭代器（653–656），满足条件后调用接口方法（720–723）。 |
| 待加入的对象 | `IlllllIIlIIIlllIIIllIIIII` | `List<IllllIIIIllIIlIIIlIIIlIII>` | 更新时取元素（938–947），检查主列表是否已包含它（959–963），按需登记（973），最后清空（1022）。 |
| 待移除的对象 | `IlIIlIIIllIIIlIllIIllIIlI` | `List<IllllIIIIllIIlIIIlIIIlIII>` | 更新时从需要更新的列表和主列表中批量移除这些对象（863、877），再清空此列表（887）。 |
| 世界事件监听器 | `IlIlIllIlllIIlIIIlllIllll` | `List<IlllIlllIlllIllllIIllIIII>` | `IlIIIlIllIlIlIlIlIIIIIIll(double, double, double, String, float, float)` 逐项读取（18–28），再调用接口方法（41）。 |

### 核对列表用途的方法

- **加入与移除**。WorldClient 的 `IlIIllllIIIIIlIIIIllIIIll(Entity)` 在 2 调用父类实现。World 在 58 检查 `instanceof IlIIlllIIIIlIllllIIlIIllI`，非玩家跳到 86，越过玩家列表的写入。移除方法为 `World.IlIlIllllIIIllIlIlIIlIllI(Entity)`，玩家分支在 16 调用 `remove`。
- **遍历**。World 的 `IlIIIlIllIlIlIlIlIIIIIIll(Class, Predicate)` 读取玩家列表，`IlIIllllIIIIIlIIIIllIIIll(Class, Predicate)` 读取已加载实体列表。两者都在 5 读字段，在 8 调用 `iterator()`。
- **清理与更新**。表中的客户端清理指 `WorldClient.IllIIIIllIIlIIIllIIllIlll()`，更新指 `World.IlIIlIIIllIIIlIllIIllIIlI()`。清理方法在 1 读取已加载实体列表，在 5 读取待卸载列表，两个列表分别是 `removeAll` 的接收者和参数。
- **按位置登记的对象**。更新方法在 989–1001 根据对象的位置取得区块，并将位置和对象传给区块方法。表中的登记指 `World.IlIIIlIllIlIlIlIlIIIIIIll(IllllIIIIllIIlIIIlIIIlIII)`，检查的更新接口为 `IlIIlIllllllIlllIIIIlIllI`。

<details>
<summary>World 的其余 34 个字段（仅列声明）</summary>

| World 字段名 | 声明类型 |
| --- | --- |
| `IlllIlIlIllIIIlIIllllIIll` | `float` |
| `IlIlllIIIlllllllIIIIlIllI` | `int` |
| `IlIllIllIllIlIlllllIlllIl` | `float` |
| `IlIIIllIIIllIlllIlIIIIIlI` | `long` |
| `IlIIlIlIlIIlIIIIlIlIIIlll` | `boolean` |
| `IlllIlllIlIIIIIIlIlIIlllI` | `int` |
| `IlllIIIIIIIlIlIllIIIlIIIl` | `int` |
| `IllIIIIIIllllIlIIIIIllIIl` | `java.util.Calendar` |
| `IlllIllIlIIIIIIIIlIllllII` | `boolean` |
| `IlllIlIIIIlIlIIllIIllllII` | `boolean` |
| `IlIllIlIIllIIIllllllIIlIl` | `IlIIIIIlIllIllIIIIlIlIIlI<IllIllIIllllIllIIlIllllIl>` |
| `IllIllIllIIllllIIlIIIIIlI` | `IllllIlIllIIIlllllIlIlIlI` |
| `IlllIIlIIlIIlIllIllllllII` | `java.util.Set<IlIIlIlIlIllIlIlIllIlllIl>` |
| `IllIIIlIllIIIIlllIIllIIll` | `boolean` |
| `IlIIllllllIlIlIlIllIIllII` | `IlIIlIlIIIllllIIIllllIlll` |
| `IlIIlIllIlIIIlIlIlllllIlI` | `int[]` |
| `IlIIIIIIIllIllIIIllIIlIll` | `IlIlIllIllIlIIlIIlIIlllII` |
| `IllIIlIIllIIlIlIIllIlIIll` | `IlIlIllIllIllIIIlIIllIllI` |
| `IlllIlllIlIlIIIllIllIlIlI` | `IlIlIlllIlIllllIllIIIllll` |
| `IllllIlIIIIllIIllllIIlIII` | `boolean` |
| `IllIllIIlIIIlIlIlIlIIIIll` | `int` |
| `IllIIIIIllIllIIlIIIllIlII` | `float` |
| `IlIlIIIIIlIIlIlIlIlllllll` | `IllIIlIIIIllIlIllIIllIlII` |
| `IlIIIIIIlllIlIIIllIlllIIl` | `IllIlllllIIlIIlIIIlIIIIIl` |
| `IlllIlIIIlIIllIIllIllIllI` | `float` |
| `IlIlIllIIllIIlIllIIlIllII` | `boolean` |
| `IllIlIIIllIllllllllIIIIlI` | `IlIlIlIlIllllIIIIIlIIIIII` |
| `IllIIIlIlIIIlIlIllIIllllI` | `int` |
| `IlIllIIlllllIlIlIlIllIlll` | `int` |
| `IlIIIllIIIlllIllIlIIIIlIl` | `IlllIIIIlIllIIllIlIllllII` |
| `IlIIllIIlllIlllIllllllIlI` | `IlIlIIIIlIIIIlIIllllIlIIl` |
| `IlIlIIIIlllIlIIIlIIllIlll` | `IllIlllIIIIlIlIllllIllllI` |
| `IlIlIIIIIllllIlllIlIlllII` | `IllIIlllIllIIIIIIIIlllIlI` |
| `IllIIIIIIIllIIlIIlIlIIlII` | `java.util.Random` |

</details>

## 3. 与 CbBridge 当前实现对照

[CbBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) 的 `bind()` 通过 `CbNames` 查找四个字段。第 1 节列出的名称仅适用于 2026.11.0。下表区分源码中的绑定和实际读取位置。

| 字段或逻辑 | 当前状态 | 源码中的用法 |
| --- | --- | --- |
| `fPlayer` | 已使用 | `player()` 读取本地玩家，供 `inWorld()`、坐标读取和 `espTargets()` 等使用。 |
| `fWorld` | 已使用 | `inWorld()` 检查世界和玩家是否都非空，`ensureWorld()` 和 `espTargets()` 读取世界对象。 |
| `fScreen` | 已使用 | `tick()` 读取界面对象，结合 `inWorld()` 判断是否允许快捷栏等动作。`screen=true` 仅表示找到字段。 |
| `fSettings` | 已使用 | `bindKeys()` 按字段名查找攻击、使用、前进、跳跃和潜行键，`pressed()` 读取按住状态。 |
| `fWorldEntities` | 已接入按需查找 | `ensureWorld()` 按 `CbNames.fieldEntityList` 查找 `List` 字段。名称或类型不匹配时尝试通过首个元素的坐标字段识别非空列表。 |

`espTargets()` 遍历列表并排除自身，以 `livingBaseClass` 继承关系估计玩家标记，可能把其他生物也计入。实体列表中的成员是否每 tick 更新、分类是否正确以及坐标是否匹配都需进世界核对。[2026.12.3 冒烟日志](CB_REMAP_2026_12_3.md)中的 `world=true` 只证明世界字段已绑定。

## 4. 相关文档与复查

- [CB_KEYBINDING.md](CB_KEYBINDING.md) 记录四个动作的字节码证据和当前五个动作键的绑定与复测范围。
- [CB_WORLD_ENTITIES.md](CB_WORLD_ENTITIES.md) 讨论了实体集合与每刻更新的区别。核对玩家列表时请以第 2 节的完整字段名 `IlIIIllllIllIIIIlIlllIlll` 为准。`javap` 显示加入方法在 58 判断玩家类型，在 71 读取该字段，在 76 调用 `add`。
- [CB_ARMOR_POTIONS.md](CB_ARMOR_POTIONS.md#运行时实测补充已接入-cbbridge) 记录 `-Daac.cbprobe=true` 的运行时探测结果；[CB_FIELDS_MORE.md](CB_FIELDS_MORE.md#运行时探测确认cbprobe) 汇总运行时字段核对。运行时记录支持实体列表字段映射，但 tick 专用语义仍待单独验证。

在 PowerShell 中运行以下命令可复查类声明、泛型和方法内偏移。

```powershell
$cp = 'E:\personal\Temp\opencode\cb_patch'
javap -p -c -cp $cp IlIIIlIlIllIllIllIIllIlIl
javap -p -c -cp $cp IlIIIIllIIllIlIllllIlllll IlIlIIIIIlIllIIlllIIIIlll
javap -p -cp $cp IlllIIIIlllIIIllllIIlIllI IlIIIIlIlllIlIlIlIlllIIII IlIIlllIIIIlIllllIIlIIllI IllIIllIlIllllllllIlIlIlI IllIllIIllllIllIIlIllllIl
```
