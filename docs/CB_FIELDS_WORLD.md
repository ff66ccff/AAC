# CheatBreaker 1.8.9（2026.11.0）世界与实体列表

**给 `CbBridge.ensureWorld()` 的结论**：玩家列表填 `IlIIIllllIllIIIIlIlllIlll`，全部已加载实体列表填 `IlIIIIIlIIlIllIIIIllIIIll`。两者都声明在 `World` 基类。先将 `bind()` 中的 `fWorld` 指向 Minecraft 的 `IllIIIIIIllllIlIIIIIllIIl`，否则取到的是界面对象。

## 类名更正与定位

旧文档误写为 `IlIIIllIlIIIlIlIlllIlIl`。本次按更正后的 `IlIIIllIlIIIlIIIlIIIlllIl`（中段为 `IIIlIII`）反汇编，确认它声明了 21 个字段。字节码表明它承担 `GuiScreen` 的职责。两个 List 用于界面控件，均可排除为世界列表。下文的可读类名和字段名是按行为判定的语义名，数字为各方法内的字节码偏移。

在 Minecraft 类 `IlIIIlIlIllIllIllIIllIlIl` 中，同名重载 `IlIIIlIllIlIlIlIlIIIIIIll` 区分了两个入口。

| 参数类型 | Minecraft 实例字段 | 赋值和后续调用 |
|---|---|---|
| `IlIIIllIlIIIlIIIlIIIlllIl` | `IllIIlIIllIIlIlIIllIlIIll`（当前 `fWorld`） | 195 写入界面，233 调用其接收 Minecraft、宽、高的初始化方法。该类还读取 LWJGL 鼠标和键盘事件。 |
| `IlIIIIllIIllIlIllllIlllll, String` | `IllIIIIIIllllIlIIIIIllIIl`（建议的 `fWorld`） | 160 写入世界，260 读取本地玩家，263 调用世界的实体加入方法。该方法在偏移 2 用 `invokespecial` 调用父类实现。 |

## 指定类的两个 List

| 字段名 | 泛型类型 | 判定 | 置信度 | 字节码依据 |
|---|---|---|---|---|
| `IlIlllIlIllIIIlIIIllIIIlI` | `List<IlIIlIlIlIllIllIIIIlIIllI>` | 按钮列表（`buttonList`） | 高 | `IlIIIlIllIlIlIlIlIIIIIIll(int,int,int)` 在 27 取元素，32 转成按钮，45 用鼠标坐标测试命中，54 保存选中按钮，72 触发回调。 |
| `IlIIIlllIIlllIllllIIllIlI` | `List<IlllIllllIIIllIIIIllIIIll>` | 文本标签列表（`labelList`） | 高 | `IlIIIlIllIlIlIlIlIIIIIIll(int,int,float)` 在 52、64 读字段，69 取元素，74 转成标签，83 调用绘制方法。标签内部按行取出 `String`，在 133、174 两处分支调用文本绘制方法。 |

构造器用 `Lists.newArrayList()` 创建两个列表，分别在 8、15 写入。静态字段 `IlIlllllllIIIIIIlIllllllI` 是 `Set<String>`，用于检查 `URI.getScheme()` 转成小写后的值（93、126–134）。

### 按接收对象核对 add、remove 和 iterator

- **指定类自身**没有对这两个字段直接调用 `add`、`remove` 或 `iterator`。`IlIIIlIllIlIlIlIlIIIIIIll(IlIIIlIlIllIllIllIIllIlIl,int,int)` 在 32–35 清空按钮列表。`IlIIIlIllIlIlIlIlIIIIIIll(int,int,float)` 在 6–28 和 52–74 分别以 `size/get` 遍历按钮和标签。
- **排除误命中**。`IlIIIlIllIlIlIlIlIIIIIIll(List<String>,int,int)` 在 25 遍历参数。`IllIIIIllIIlIIIllIIllIlll(float,float)` 的 27 和 `IlIIIIIIlllIlIIIllIlllIIl()` 的 48 遍历另一个方法的返回值。`IlIIIlIllIlIlIlIlIIIIIIll(IllIlIlIlllIIllllllIlllII,int,int)` 在 211、322、346 的 `add` 写入局部文本列表。
- **按钮列表的子类调用实例**。在 `IlIlIllIIIlIlIIIIllIlIIll` 中，以下三个方法都显式读取父类的按钮字段。标签列表在另一子类 `IlIIllIlIllIIlIIIllIlIlll` 的 `IlIIIlIllIlIlIlIlIIIIIIll(int,int)` 也按索引遍历（47–77），未见对该字段直接调用这三种操作。

| 子类方法 | 按钮列表的访问 |
|---|---|
| `IlIIllllIIIIIlIIIIllIIIll(IlIllIllIIIllIllllIlIlllI)` | 1 读字段，5 取得按钮，8 调用 `List.add`。 |
| `IlIIIlIllIlIlIlIlIIIIIIll(IlIllIllIIIllIllllIlIlllI)` | 1 读字段，5 取得按钮，8 调用 `List.remove`。 |
| `IlIIIllIlIlIlllIlIlIIllII()` | 14 读字段，17 调用 `List.iterator`，38 转成按钮。50 的 `add` 写入新建的返回列表。 |

## 继承关系

下列箭头表示左侧直接继承右侧。前三个类共享界面绘制基类，与 `IllIllIIllllIllIIlIllllIl` 没有继承关系。

```text
IlIIIllIlIIIlIIIlIIIlllIl (GuiScreen) → IlllIIlIlllIllIllllIlIlII → Object
IlIIlIlIlIllIllIIIIlIIllI (按钮)      → IlllIIlIlllIllIllllIlIlII → Object
IlllIllllIIIllIIIIllIIIll (标签)      → IlllIIlIlllIllIllllIlIlII → Object
IlIIIIllIIllIlIllllIlllll (WorldClient) → IlIlIIIIIlIllIIlllIIIIlll (World) → Object

IlllIIIIlllIIIllllIIlIllI (本地玩家)
  → IlIIIIlIlllIlIlIlIlllIIII
  → IlIIlllIIIIlIllllIIlIIllI (玩家基类，持有 GameProfile)
  → IllIIllIlIllllllllIlIlIlI (当前 CB_PLAYER，抽象父类)
  → IllIllIIllllIllIIlIllllIl (Entity，抽象基类)
  → Object
```

## World 基类中的实际映射

`WorldClient` 继承以下两个公开字段。表中 `Entity` 指 `IllIllIIllllIllIIlIllllIl`，`Player` 指 `IlIIlllIIIIlIllllIIlIIllI`。后者的构造器接收 `World` 和 `com.mojang.authlib.GameProfile`。

| 字段名 | 泛型类型 | 判定 | 置信度 | 字节码依据 |
|---|---|---|---|---|
| `IlIIIllllIllIIIIlIlllIlll` | `List<IlIIlllIIIIlIllllIIlIIllI>` | `playerEntities` | 高 | 加入时 58 检查 `instanceof Player`，61 不匹配则跳至 86，匹配才在 71 读字段、76 添加。移除时 5 做同一检查，12 读字段、16 移除。 |
| `IlIIIIIlIIlIllIIIIllIIIll` | `List<IllIllIIllllIllIIlIllllIl>` | `loadedEntityList` | 高 | 成功加入的玩家和非玩家都到达 97 读字段、101 添加。移除路径汇合后在 64 读字段、68 移除。客户端清理方法还从此列表批量移除待卸载实体。 |

- **加入与移除**分别见 `World.IlIIllllIIIIIlIIIIllIIIll(Entity)` 和 `World.IlIlIllllIIIllIlIlIIlIllI(Entity)`。另一路 `World.IllIIlIlIlllIllIlIlllIlll(Entity)` 在 38 判断玩家类型、49 从玩家列表移除。
- **遍历**见 `World.IlIIIlIllIlIlIlIlIIIIIIll(Class,Predicate)`（玩家）与 `World.IlIIllllIIIIIlIIIIllIIIll(Class,Predicate)`（全部已加载实体）。两者都在 5 读各自字段、8 调用 `List.iterator`。63 的 `add` 写入筛选结果。
- **区分其他实体列表**。`WorldClient.IllIIIIllIIlIIIllIIllIlll()` 在 1 读取已加载实体列表，5 读取 `IlllIlIIlIlIlIllIlIlIIlll`，8 调用 `removeAll`，131 清空后者。后者是待卸载列表。

## CbBridge.ensureWorld 建议

1. 在 `bind()` 用 `field(mcClass, "IllIIIIIIllllIlIIIIIllIIl")` 取得世界字段。现有 `field` 会沿父类查找。
2. 只需要玩家时，用 `field(w.getClass(), "IlIIIllllIllIIIIlIlllIlll")` 绑定 `fWorldEntities`。需要包含非玩家时，改用 `field(w.getClass(), "IlIIIIIlIIlIllIIIIllIIIll")`。可在世界非空且字段绑定成功后再设置 `worldBound`，允许首次查找失败后重试。
3. `ensureWorld()` 和 `espTargets()` 目前按具体类名与抽象基类名做相等比较，会漏掉子类。按字段名绑定可避免依赖首元素和列表非空。需要判断玩家时，建议用 `IlIIlllIIIIlIllllIIlIIllI` 对应的 `Class.isInstance(e)`。

**待运行时验证**：本次仅做静态分析。进世界后可核对两个列表是否都含本地玩家，并检查已加载的非玩家实体是否只出现在 `loadedEntityList`。以上建议未修改 Java 源码。

## 复查命令（PowerShell）

相关类的解包文件与补丁 JAR 中同名条目逐字节一致。以下命令仅反汇编，按方法内偏移核对时保留完整输出。

```powershell
$cp = 'E:\personal\Temp\opencode\cb_patch'
$patch = 'C:\Users\66ccff\AppData\Roaming\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch'
javap -p -c -cp "E:\personal\Temp\opencode\cb_patch" IlIIIllIlIIIlIIIlIIIlllIl
javap -p -c -cp $cp IlllIIlIlllIllIllllIlIlII IlIIlIlIlIllIllIIIIlIIllI IlllIllllIIIllIIIIllIIIll
javap -p -c -cp $cp IlIlIllIIIlIlIIIIllIlIIll IlIIllIlIllIIlIIIllIlIlll
javap -p -cp $cp IlllIIIIlllIIIllllIIlIllI IlIIIIlIlllIlIlIlIlllIIII IlIIlllIIIIlIllllIIlIIllI IllIIllIlIllllllllIlIlIlI IllIllIIllllIllIIlIllllIl
javap -p -c -cp $cp IlIIIlIlIllIllIllIIllIlIl
javap -p -c -cp $cp IlIIIIllIIllIlIllllIlllll
javap -p -c -cp $cp IlIlIIIIIlIllIIlllIIIIlll
javap -p -c -cp $patch IlIIIllIlIIIlIIIlIIIlllIl
```
