# CheatBreaker 1.8.9 准星目标字段分析

> 注：本页混淆名与行号对应 CB 2026.11.0；2026.12.3（当前构建）的新名见 [cb_2026_12_3.tsv](../mapping/1.8.9/cb_2026_12_3.tsv) 与 `CbNames`，旧名作为兼容表保留。

分析对象为 CheatBreaker 1.8.9 build 2026.11.0，解包类目录为 E:\personal\Temp\opencode\cb_patch。静态字段证据和当前 CbBridge 接线状态如下。

## 结论

已从 Minecraft 左右键处理方法和命中结果构造器确认准星结果字段、结果对象的 Entity 字段以及命中类型字段。CbBridge 已按确认名称进行两级精确绑定；精确绑定失败时，对 Minecraft 及父类的非静态对象字段执行 best-effort 扫描，优先含枚举字段的候选，只有最高优先级候选唯一时才绑定。

[2026.12.3 离线冒烟](CB_REMAP_2026_12_3.md)确认了桥接初始化。目标读取已实现，实际命中、目标切换和 HUD 表现待进世界实测。应进入世界启用 -Daac.cbprobe=true，分别瞄准空气、方块和实体核对结果变化。probeFields() 输出字段类型和候选位置，不输出候选字段当前值，不能单独证明准星命中状态。

## 静态字段证据

| 用途 | 字段及声明类型 | 字节码依据 |
| --- | --- | --- |
| Minecraft 的准星结果 | IlIIllIIlllIlllIllllllIlI，类型 IlIIIIIlllllIIIIIllIIIllI | 左键 IlllllIIlIIIlllIIIllIIIII() 在 75 读取后判空，在 123、169 再次读取；右键 IlllIlIIIlIIllIIllIllIllI() 在 72、104、149 读取。 |
| 结果的命中实体 | IllIIlIlIlllIllIlIlllIlll，类型 IllIllIIllllIllIIlIllllIl | 左键在 172、右键在 152 和 182 读取，并传入实体交互方法；实体结果构造器把 Entity 参数写入该字段。 |
| 结果的命中类型 | IllIIIIllIIlIIIllIIllIlll，枚举类型 IlIllllllIllIllIIllIlllll | 左键读取后调用 ordinal()；实体结果构造器写入枚举常量 IlIIIlIllIlIlIlIlIIIIIIll。带方块坐标的构造器不写入命中实体。 |

偏移均是对应方法 Code 属性内的字节码偏移，不是 class 文件偏移。

## CbBridge 当前实现

- currentTarget() 要求玩家和世界同时存在。
- `ensureTargetBinding()` 通过 `findTargetBinding()` 使用当前构建的 `CbNames.fieldHitResult` 和 `fieldEntityHit`，检查实例字段和 Entity 类型是否兼容。上表只列出 2026.11.0 的原始证据。
- 精确绑定失败后，扫描 Minecraft 及父类的非静态对象字段；非空字段按运行时类、空字段按声明类检查 Entity 类型字段。包含枚举实例字段的候选优先级更高，候选不唯一或不存在时不绑定，每秒最多重试一次。
- 当前结果为空、读取失败、结果运行时类型变化或命中对象是本地玩家时，返回无目标。
- `targetName()` 调用 `CbNames.methodEntityName` 对应的无参方法，失败时返回空串；targetHealth() 复用生命值 getter，失败时返回 -1；targetDistance() 用双方实体坐标计算三维欧氏距离，无目标或读取失败时返回 0.0；hasTarget() 在有有效实体时返回 true。
- probeFields() 只在 -Daac.cbprobe=true 时运行，安装阶段记录 install 和 post，首次发现玩家的 tick 记录 tick；同一桥接实例不会重复执行 tick 探测。

## 进世界验证步骤

1. 启动 CB 并加入 -Daac.cbprobe=true，等待进入世界后的首次有玩家 tick。
2. 分别瞄准空气、方块、不同实体，记录候选结果对象和 Entity 字段的变化。
3. 同时核对 hasTarget()、targetName()、targetHealth()、targetDistance()，再移开准星、切换目标、退出世界和回到主菜单。
4. 以源码空值回退为准检查：名称为空串、生命值为 -1、距离为 0.0、无有效目标时 hasTarget() 为 false。

cbprobe 日志中的候选行只表明字段位置和类型；实际字段值变化与 HUD 显示仍需在游戏内确认。

## 复核命令

~~~powershell
$root = 'E:\personal\Temp\opencode\cb_patch'
javap -p -s -classpath $root IlIIIlIlIllIllIllIIllIlIl
javap -p -c -classpath $root IlIIIlIlIllIllIllIIllIlIl
javap -p -c -classpath $root IllIllIIllllIllIIlIllllIl
javap -p -c -classpath $root IllIIllIlIllllllllIlIlIlI
~~~

实现与实测边界见 [CB_WIRING_PLAN.md](CB_WIRING_PLAN.md) 和 [VERIFICATION_LOG.md](VERIFICATION_LOG.md)。

