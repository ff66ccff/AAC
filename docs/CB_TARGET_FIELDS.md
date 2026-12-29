# CheatBreaker 1.8.9 准星目标字段分析

分析对象为 CheatBreaker 1.8.9 build `2026.11.0`，解包类目录为 `E:\personal\Temp\opencode\cb_patch`。前文保留最初对 tick 和渲染循环的分析。后续已从左右键处理方法确认字段，详见文末「实现状态」。

## 结论

对已知 Minecraft 类 `IlIIIlIlIllIllIllIIllIlIl` 的 `runTick()`（`IlIIlIllIlIIIlIlIlllllIlI()V`）及 `runGameLoop()`（`IlIIlIIIllIIIlIlIllIIllIIlI()V`）检查后，**尚不能从这两个方法静态确认准星 hit-result 字段、hit-result 类型的 `entityHit` 字段或 `typeOfHit` 枚举字段**。本次可见的 `runTick()` 指令主要执行输入、世界/实体更新和 tick 计数；目标相关字段访问没有在可核对证据中出现。Minecraft 类中虽然有多个其他自定义对象字段，不能仅凭类型或名字猜作 `objectMouseOver`。

上表是对 tick 与渲染循环的静态检查；左右键处理方法另有可核实证据，见文末「实现状态」。`CbBridge` 先按已确认的准星结果字段和 Entity 字段绑定，失败时再 best-effort 扫描。运行时字段探针只列候选结构，不会单独证明当前准星命中状态。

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
| 当前准星结果 | 反射读取准星结果字段；为空时无目标。 | 2026.11.0 精确字段及类型见文末映射表；绑定失败时会扫描候选。 |
| 命中实体 | 从结果对象上经运行时确认的 Entity-typed 字段读取对象；只在命中类型对应实体命中时返回。 | `entityHit` 字段名及 `typeOfHit` 的枚举名/常量需运行时验证；不要把方块命中误认为实体目标。 |
| 目标名称 | 将命中对象传给已绑定的 Entity 无参 `f_(): String`（`mGetEntityName`）。 | 现有 `CbBridge.bind()` 已按此名称绑定；仓库 `CB_WORLD_ENTITIES.md` 记录该方法为实体显示名。空值应有安全回退。 |
| 距离 | 对目标和本地玩家读取 `fPosX/fPosY/fPosZ`，计算 `sqrt(dx*dx + dy*dy + dz*dz)`。 | Entity 坐标字段已在 `CbBridge` 绑定，并在 ESP 遍历中采用相同三维距离公式。距离语义（眼位置或实体位置）可按 HUD/API 约定决定；默认实体位置到实体位置。 |
| `hasTarget()` / `targetName()` | 两者复用 `currentTarget()`；有效目标为 true，并通过 `f_()` 取名。 | 当前实现已接入；无目标时 `hasTarget()` 为 `false`、`targetName()` 为空串。 |

## 运行时探测方案

在游戏已启动且完成一次准星更新后，以 `minecraft.getClass()` 为起点遍历声明字段（含父类），对每个非静态对象字段执行 `setAccessible(true)` 并读取值。记录字段名、声明类型、值的实际类名；重点观察鼠标指向空气、方块和实体时哪个字段随准星结果变化。对变化对象再遍历其类及父类字段，记录每个字段的名称、描述符/类型和值类型；Entity-typed 字段在实体命中时应指向准星下实体。检查 enum 字段的 `getDeclaringClass()` 与 `name()`，分别记录实体、方块、空命中时的枚举值。

为把字段和偏移关联到字节码：从运行时确认的字段名/描述符返回 MC 的 `javap -p -s` 输出定位声明，再用 `javap -p -c` 查找完全匹配的 `getfield`/`putfield` 指令；将该指令所在方法及其 Code 偏移记录下来。若目标字段只在 renderer/helper 中更新，则对调用链涉及的类逐一执行同样核对。还可在单步暂停或临时诊断日志中连续采样该字段，确认它在无目标、方块、实体三种状态间分别如何变化。完成这些验证后再把真实名称、枚举映射及偏移补入文档。

建议只记录类名、字段名、类型、枚举常量和偏移；不要输出账号、会话或其他敏感运行时对象内容。

## 运行时探测状态

`CbBridge.probeFields()` 仅在 JVM 参数包含 `-Daac.cbprobe=true` 时输出诊断信息：`cbprobe mc` 是 Minecraft 声明字段及类型；`cbprobe mcv` 是当前非空、非基本类型且非 `String` 字段值的运行时类；`cbprobe mcv-entityfield` 是这些对象中声明类型名等于 CB Entity 类名的字段位置。探测在 install、post 阶段调用，并在首次有玩家的 tick 再调用一次。它不输出这些字段的当前值，也不直接判定准星命中。

在游戏 JVM 参数中加入 `-Daac.cbprobe=true`，进入世界并让客户端运行 tick；在 `%USERPROFILE%\.aac\logs\aac.log`（或 `-Daac.home` 指定目录的 `logs\aac.log`）筛选 `cbprobe`。预期可见 `cbprobe tick mc=<Minecraft类名>`，随后有 `cbprobe mc ...`；非空对象对应 `cbprobe mcv ...`，其含 Entity 字段时会有 `cbprobe mcv-entityfield ...`。主菜单或对象为空时缺少后两类行是正常的。逐次瞄准空气、方块、实体并检查候选字段的实际变化；现有探针日志自身不打印候选字段值，因此需用调试器/临时诊断读取值。不能只凭候选行认定 hit-result。

当前 `CbBridge` 的 best-effort 实现与游戏内核对步骤如下：

1. 在世界中分别将准星对准空气、方块和实体，记录候选对象及其字段值变化；确认哪个结果对象对应当前准星，并确认只有实体命中状态会提供目标 Entity。由此核实字段名、类型和命中判定，不以字段顺序或单次快照推断。
2. `currentTarget()` 要求玩家和世界均非空；读取当前结果及其 Entity 字段，排除 null、非 Entity 值和本地玩家自身。读取异常或结果运行时类型变化时返回无目标；类型变化会清除缓存以便后续重扫。
3. `ensureTargetBinding()` 首先按精确字段名绑定 Minecraft 的准星结果字段和结果类中的 Entity 字段，并校验两者均为实例字段及 Entity 类型兼容。精确绑定失败时，扫描 Minecraft 与父类的非静态对象字段；对非空对象按运行时类、空对象按声明类检查 Entity 类型字段。优先保留含枚举实例字段的候选；候选唯一才绑定，歧义或无候选时返回无目标，每秒最多重试一次。扫描不依赖枚举常量顺序。
4. 进入世界后用 `-Daac.cbprobe=true` 启动，按上文过滤 `cbprobe` 日志，并分别瞄准空气、方块、不同实体，再移开准星、退出世界或回主菜单。核对 `hasTarget()`、名称、生命值和距离的变化；距离是双方实体坐标的三维欧氏距离。源码层面的空值回退为：名称空串、生命值 `-1`、距离 `0.0`、`hasTarget()` 为 `false`。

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

`CbBridgeTargetBindingTest` 用纯 Java 伪对象覆盖精确绑定、按声明类型和运行时类型扫描、候选冲突、空值与自身过滤、目标切换、退出世界及属性读取。仍需进入游戏验证实际补丁上的候选字段对应关系及 HUD 表现。使用 `-Daac.cbprobe=true` 时按上述过滤步骤查看日志；源码单测不能替代游戏内瞄准状态核对。
