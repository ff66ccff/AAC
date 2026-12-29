# CheatBreaker 1.8.9 准星目标字段分析

分析对象为 CheatBreaker 1.8.9 build `2026.11.0`，解包类目录为 `E:\personal\Temp\opencode\cb_patch`。前文保留最初对 tick 和渲染循环的分析。后续已从左右键处理方法确认字段，详见文末「实现状态」。

## 结论

对已知 Minecraft 类 `IlIIIlIlIllIllIllIIllIlIl` 的 `runTick()`（`IlIIlIllIlIIIlIlIlllllIlI()V`）及 `runGameLoop()`（`IlIIlIIIllIIIlIlIllIIllIIlI()V`）检查后，**尚不能从这两个方法静态确认准星 hit-result 字段、hit-result 类型的 `entityHit` 字段或 `typeOfHit` 枚举字段**。本次可见的 `runTick()` 指令主要执行输入、世界/实体更新和 tick 计数；目标相关字段访问没有在可核对证据中出现。Minecraft 类中虽然有多个其他自定义对象字段，不能仅凭类型或名字猜作 `objectMouseOver`。

因此下表中的 hit-result 成员均标注“需运行时验证”。现有 `CbBridge` 可以先复用已核实的 Entity 名称及位置读取路径；从 hit-result 取出的对象应额外确认其类型确为目标实体，并通过 `f_()` 取得显示名。距离建议按玩家与目标实体坐标的三维欧氏距离计算。若要恢复精确的混淆字段名，按下文探测方案在游戏内读取真实准星对象并打印结构信息。

## 静态证据

| 检查点 | javap 观察 | 判定 |
| --- | --- | --- |
| Minecraft `runTick()` | 方法声明为 `IlIIlIllIlIIIlIlIlllllIlI()V`。其字节码中可见玩家 `IlllllIIlIIIlllIIIllIIIII:LIlllIIIIlllIIIllllIIlIllI;`、世界 `IllIIIIIIllllIlIIIIIllIIl:LIlIIIIllIIllIlIllllIlllll;` 等访问；没有确认到指向 hit-result 类型的字段读写或命中结果构造。 | 未确认；需运行时验证 |
| Minecraft `runGameLoop()` | 方法声明为 `IlIIlIIIllIIIlIllIIllIIlI()V`。本次对整类反汇编筛查没有得到可归属到准星结果字段的访问证据；帧循环中的其他字段/调用不能据此认定为 hit-result。 | 未确认；需运行时验证 |
| hit-result 字段及类型 | 没有从上述两方法得到 `getfield/putfield` 描述符，可据此可靠填写 Minecraft 字段名与结果类名。 | 未确认；需运行时验证 |
| `entityHit` / `typeOfHit` | 未确认结果类，因而不能给出其成员名或枚举常量映射。不能把 Entity、Enum 类型字段按字段顺序直接命名。 | 未确认；需运行时验证 |

证据偏移说明：`javap` 的偏移是**各方法 Code 属性内的字节码偏移**，每个方法从 `0` 重新计数；不是 class 文件偏移。本次没有确认到目标字段指令，故不虚构 hit-result 偏移。用于复核的命令如下：

```powershell
$root = 'E:\personal\Temp\opencode\cb_patch'
javap -p -s -classpath $root IlIIIlIlIllIllIllIIllIlIl
javap -p -c -classpath $root IlIIIlIlIllIllIllIIllIlIl
javap -p -c -classpath $root IllIllIIllllIllIIlIllllIl
javap -p -c -classpath $root IllIIllIlIllllllllIlIlIlI
```

复核时应在 Minecraft 完整反汇编中先定位 `IlIIlIllIlIIIlIlIlllllIlI()V` 和 `IlIIlIIIllIIIlIlIllIIllIIlI()V` 的方法范围，再检查其 `getfield`、`putfield`、`invokevirtual`、`invokespecial` 及目标对象的构造调用。若运行时命中更新发生在 `EntityRenderer#getMouseOver` 一类被调用方法中，还需要沿该调用进入 renderer/辅助类，而不能把 loop 方法本身未出现字段访问误解为客户端没有准星目标。

## CbBridge 接入建议

| 信息 | 建议路径 | 已有静态依据 / 待核对项 |
| --- | --- | --- |
| 当前准星结果 | 反射读取 Minecraft 上经运行时探测确认的 hit-result 字段；为空时无目标。 | 字段名和描述符需运行时验证。先打印 MC 声明字段的名称、类型，以及每帧结果对象的实际类名。 |
| 命中实体 | 从结果对象上经运行时确认的 Entity-typed 字段读取对象；只在命中类型对应实体命中时返回。 | `entityHit` 字段名及 `typeOfHit` 的枚举名/常量需运行时验证；不要把方块命中误认为实体目标。 |
| 目标名称 | 将命中对象传给已绑定的 Entity 无参 `f_(): String`（`mGetEntityName`）。 | 现有 `CbBridge.bind()` 已按此名称绑定；仓库 `CB_WORLD_ENTITIES.md` 记录该方法为实体显示名。空值应有安全回退。 |
| 距离 | 对目标和本地玩家读取 `fPosX/fPosY/fPosZ`，计算 `sqrt(dx*dx + dy*dy + dz*dz)`。 | Entity 坐标字段已在 `CbBridge` 绑定，并在 ESP 遍历中采用相同三维距离公式。距离语义（眼位置或实体位置）可按 HUD/API 约定决定；默认实体位置到实体位置。 |
| `hasTarget()` / `targetName()` | 两者复用一个内部 `currentTarget()` 解析结果，避免字段读取/命中类型逻辑分叉；目标实体非空且属于实体命中时返回 true/name。 | 现状两方法返回空/false；本任务不修改源码，仅给出接线建议。 |

## 运行时探测方案

在游戏已启动且完成一次准星更新后，以 `minecraft.getClass()` 为起点遍历声明字段（含父类），对每个非静态对象字段执行 `setAccessible(true)` 并读取值。记录字段名、声明类型、值的实际类名；重点观察鼠标指向空气、方块和实体时哪个字段随准星结果变化。对变化对象再遍历其类及父类字段，记录每个字段的名称、描述符/类型和值类型；Entity-typed 字段在实体命中时应指向准星下实体。检查 enum 字段的 `getDeclaringClass()` 与 `name()`，分别记录实体、方块、空命中时的枚举值。

为把字段和偏移关联到字节码：从运行时确认的字段名/描述符返回 MC 的 `javap -p -s` 输出定位声明，再用 `javap -p -c` 查找完全匹配的 `getfield`/`putfield` 指令；将该指令所在方法及其 Code 偏移记录下来。若目标字段只在 renderer/helper 中更新，则对调用链涉及的类逐一执行同样核对。还可在单步暂停或临时诊断日志中连续采样该字段，确认它在无目标、方块、实体三种状态间分别如何变化。完成这些验证后再把真实名称、枚举映射及偏移补入文档。

建议只记录类名、字段名、类型、枚举常量和偏移；不要输出账号、会话或其他敏感运行时对象内容。

## 运行时探测状态

`CbBridge.probeFields()` 已补充 Minecraft 顶层字段探测。仅在 JVM 参数包含 `-Daac.cbprobe=true` 时，探测调用才会输出 `cbprobe mc` 字段信息、非原始且非 `String` 字段当前非空值的运行时类（`cbprobe mcv`），以及这些候选对象中声明类型为 Entity 的字段位置（`cbprobe mcv-entityfield`）；探测会在安装阶段运行，并在参数开启时于首次 tick 再运行一次。这些输出用于缩小候选范围；它们尚未确认哪个字段就是准星 hit-result，也没有确认候选 Entity 字段在不同瞄准情形下的实际值。

主菜单时通常没有正在运行的世界，`objectMouseOver` 一类准星结果对象可能为空，因此启动时没有对应 `mcv`/`mcv-entityfield` 输出并不能排除该对象。进入世界并让准星更新后，查看 `aac.log` 中的 `cbprobe mcv-entityfield` 行，按其前缀定位持有 Entity 字段的 MC 对象候选；再在无目标、指向方块、指向实体时检查候选对象及其字段值，确认实际 hit-result 与命中实体的对应关系。当前日志只列候选字段位置，不应据此直接填写未经验证的混淆字段名或命中类型枚举名。

后续在 `CbBridge` 实现 `target()` / `hasTarget()` 时，按以下步骤验收：

1. 在世界中分别将准星对准空气、方块和实体，记录候选对象及其字段值变化；确认哪个结果对象对应当前准星，并确认只有实体命中状态会提供目标 Entity。由此核实字段名、类型和命中判定，不以字段顺序或单次快照推断。
2. 让 `target()` 从同一处解析当前准星结果：无实体命中（包括空气、方块、世界或玩家尚未就绪）时返回空；命中实体时返回该实体。`hasTarget()` 与该解析结果保持一致，空结果为 `false`，有效实体目标为 `true`。
3. 在游戏内逐项验证上述三种准星状态，并检查切换目标、离开世界或返回主菜单后不会残留上一目标。确认 `hasTarget()` 与 `target()` 的空/非空结果一致后，再将实测字段和命中判定补入本文静态证据表；字段名和枚举值仅记录实测结果。

## 实现状态

### 2026.11.0 的静态映射

用 `javap -p -c` 复查 Minecraft 左右键处理方法和命中结果构造器，确认了以下字段。偏移均相对于各自的方法起点。

| 用途 | 字段及声明类型 | 字节码依据 |
| --- | --- | --- |
| Minecraft 的准星结果 | `IlIIllIIlllIlllIllllllIlI`，类型 `IlIIIIIlllllIIIIIllIIIllI` | 左键 `IlllllIIlIIIlllIIIllIIIII()` 在 75 读取后判空，在 123、169 再次读取。右键 `IlllIlIIIlIIllIIllIllIllI()` 在 72、104、149 读取同一字段。 |
| 结果的命中实体 | `IllIIlIlIlllIllIlIlllIlll`，类型 `IllIllIIllllIllIIlIllllIl` | 左键在 172、右键在 152 和 182 读取该字段，并传入实体交互方法。结果类接收 Entity 和位置向量的构造器在 13 将 Entity 参数写入该字段。 |
| 结果的命中类型 | `IllIIIIllIIlIIIllIIllIlll`，枚举类型 `IlIllllllIllIllIIllIlllll` | 左键在 126 读取，在 129 调用 `ordinal()`。上述实体构造器在 5 读取枚举常量 `IlIIIlIllIlIlIlIlIIIIIIll`，在 8 写入命中类型。带方块坐标的四参数构造器没有写入命中实体。 |

### CbBridge 的 best-effort 读取

- `currentTarget()` 在玩家和世界均可用时才调用 `ensureTargetBinding()`。优先按上表精确绑定两级实例字段，校验内层字段类型。即使准星结果暂时为 null，也能按声明类型绑定。已绑定的字段为空时直接返回无目标，避免误读其他实体引用。
- 精确绑定失败后，扫描 Minecraft 及父类的实例对象字段，跳过基本类型、String 和实体自身。结果对象非空时检查运行时类，否则检查声明类，沿继承链查找 Entity 或其子类型的实例字段。优先选择包含枚举实例字段的候选。若最高优先级有多个候选或找不到候选，则返回无目标，查询期间最多每秒重试一次。枚举仅用于辅助筛选，不依赖常量顺序。
- 缓存仅保留反射字段。每次读取当前结果和实体，排除本地玩家自身。无世界、无玩家、无结果或无有效实体时，`hasTarget()` 返回 `false`。现有 `probeFields()` 行为保持不变。
- `targetName()` 使用 Entity 的 `f_()`，不可读时返回空串。`targetHealth()` 复用已绑定的生命值 getter，未知时返回 `-1`。`targetDistance()` 计算双方实体坐标的三维欧氏距离，无目标或坐标读取失败时返回 `0.0`。距离方法仅在 `CbBridge` 提供，`HudSource` 未声明它。

### 验证范围

`CbBridgeTargetBindingTest` 用纯 Java 伪对象覆盖精确绑定、按声明类型和运行时类型扫描、候选冲突、空值与自身过滤、目标切换、退出世界及属性读取。仍需进入游戏验证。可开启 `-Daac.cbprobe=true` 核对字段，依次瞄准空气、方块、不同实体，再退出世界。检查只有实体命中时出现目标，名称、生命值和距离随目标更新，移开准星或回到主菜单后不残留上一个目标。
