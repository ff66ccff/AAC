# CB 1.8.9 World / Entity 字段检查

检查目标为 CB 1.8.9（标记 2026.11.0），本报告基于当前可访问的解包目录与补丁 JAR。结论边界：`E:\personal\Temp\opencode\cb_patch` 有 3643 个根级 `.class`；给出的 WorldClient 类 `IlIIIllIlIIIlIlIlllIlIl` 在该目录中不存在，且 `1.8.9.patch` 的 JAR 条目中也不存在。对该类执行 `javap -p` 返回“找不到类”。因此目前不能从所给材料确认 WorldClient 的 List 字段，也不能给 loadedEntityList / playerEntities 指定混淆字段名。需要补齐相同版本的基础 Minecraft 类文件或提供包含该类的 JAR 后再跑下列命令。

## 可复现搜索命令

PowerShell 示例（路径按本机环境调整）：

```powershell
$cp = 'E:\personal\Temp\opencode\cb_patch;C:\Users\66ccff\AppData\Roaming\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch'
# 先确认目标类是否实际在 classpath 可见
javap -p -classpath $cp IlIIIllIlIIIlIlIlllIlIl
# 字段签名；筛出 java.util.List 字段
javap -p -classpath $cp IlIIIllIlIIIlIlIlllIlIl | Select-String 'java.util.List'
# 方法体及 List 的典型操作调用点
javap -c -p -classpath $cp IlIIIllIlIIIlIlIlllIlIl | Select-String -Context 5,8 'java/util/List\.(add|remove|iterator)|java/util/Iterator\.(hasNext|next)'
# Entity 与 player 的字段和方法签名/实现
javap -p -classpath $cp IllIllIIllllIllIIlIllllIl
javap -c -p -classpath $cp IllIllIIllllIllIIlIllllIl
javap -p -classpath $cp IllIIllIlIllllllllIlIlIlI
javap -c -p -classpath $cp IllIIllIlIllllllllIlIlIlI
# 检查 JAR 是否包含目标类（斜杠路径形式）
jar tf 'C:\Users\66ccff\AppData\Roaming\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch' | Select-String 'IlIIIllIlIIIlIlIlllIlIl.class'
```

判读时应把 `putfield/getfield` 的字段描述符与对应调用方法一并记录；对 List 的 `add/remove/iterator` 使用点可帮助区分全实体列表和玩家子集，但仅凭字段类型或单个调用不能定名。当前目标 WorldClient 未加载，故没有可报告的 List 调用点。

## 候选字段 / 访问器

| 类 | 字段 | 类型 | 依据 | 置信度 |
|---|---|---|---|---|
| `IlIIIllIlIIIlIlIlllIlIl`（给出的 WorldClient） | 未确认 | `java.util.List` 候选未能读取 | 类不在指定解包目录/JAR；无法运行该类的 `javap -p/-c -p` | 未确定 |
| `IllIllIIllllIllIIlIllllIl`（Entity） | `IlllllIIIlIlIlIIlIlIIlIll` | `java.util.UUID` | `javap -p` 字段签名；`IlIIlllIIIIllllIIIlIIlllI()` 字节码直接读取该字段并返回 UUID | 高（UUID） |
| `IllIllIIllllIllIIlIllllIl`（Entity） | `IllIllllIIIIIlIIlIllllllI()` | `java.lang.String` 返回值（方法，非字段） | `javap -c -p` 显示该方法调用 `IlIIIlIIlIlIIIlllIIlIlllI.IlIIIlIllIlIlIlIlIIIIIIll(Entity)` 并返回字符串；适合作为实体名候选访问器，语义需运行时确认 | 中 |
| `IllIllIIllllIllIIlIllllIl`（Entity） | `IlIIlllIIIllIlIIIllIIIlII()` | `int` 返回值（方法，非字段） | `javap -c -p` 显示此基类实现恒返回 0；不能据此当作可靠 entityId，也未找到确认的 entityId 字段 | 低（不建议用作 ID） |
| `IllIIllIlIllllllllIlIlIlI`（player 子类） | `IlIIIllIIIIIIIIllIIllIllI` | `java.util.Map<Integer, IlllIllIIlIlIllIIIlIIllIl>` | `javap -p` 字段签名；该类可见的字段列表中未发现 `java.util.List`。这是 Map，不是 world 的实体/玩家列表 | 高（类型）；用途未确定 |
| `IllIIllIlIllllllllIlIlIlI`（player 子类） | `IlIIIIIlIllIIlllIlllllIIl()`、`IlIlIlllIlIllIIIlIIlIIlII()` | `java.lang.String` 返回值（方法） | 两方法字节码均从静态字符串表取值返回；仅凭混淆实现无法判定哪个对应 HUD 名称，需运行时验证 | 低 |
| `IllIIllIlIllllllllIlIlIlI`（player 子类） | `IlIIlIllllIIIlIlIlIIlllII`、`IlIIIIIlIllIIlllIlllllIIl`、`IllllIIIlIIIlIllIIIIIllIl` 等 | `int` 字段 | `javap -p` 可见多个 int 字段，但没有可靠字段语义或与 entityId 对应的赋值/读取证据 | 未确定 |

## CbBridge / espTargets 建议

现阶段不要把混淆字段名硬编码为 `loadedEntityList` 或 `playerEntities`：这两个逻辑字段的实际名称尚未从 WorldClient 字节码确认。补齐 WorldClient 后，分别检查每个 List 的 `add/remove/iterator` 使用点及元素类型，再定映射；若有多个候选，建议运行时核对世界实体数与玩家数。

HUD 目标建议先以 `IllIllIIllllIllIIlIllllIl.IllIllllIIIIIlIIlIllllllI()` 作为名字访问器候选，以 `IlllllIIIlIlIlIIlIlIIlIll` UUID 字段作为稳定身份候选。`IlIIlllIIIllIlIIIllIIIlII()` 在当前 Entity 基类返回常量 0，不应直接用于目标 ID。上述名称/身份语义仍建议在运行时对照已知玩家验证；当前材料不足以给出可靠的 entityId 字段名。
