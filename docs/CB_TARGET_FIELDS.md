# CheatBreaker 1.8.9 准星目标字段分析

分析对象：CheatBreaker 1.8.9 build `2026.11.0`，解包类目录 `E:\personal\Temp\opencode\cb_patch`。结论来自 `javap` 静态检查；未运行游戏或构建项目。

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
