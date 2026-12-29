# CheatBreaker 1.8.9 字段补充分析

> 注：本页混淆名与行号对应 CB 2026.11.0；2026.12.3（当前构建）的新名见 [cb_2026_12_3.tsv](../mapping/1.8.9/cb_2026_12_3.tsv) 与 `CbNames`，旧名作为兼容表保留。

目标补丁：`C:\Users\66ccff\AppData\Roaming\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch`；分析目录：`E:\personal\Temp\opencode\cb_patch`。本次只使用 `javap` 读取已解包类，没有运行游戏、构建项目或执行 Git 命令。

## 搜索过程摘要

沿已知继承链用 `javap -p` 查看类头、字段和公开方法：

```powershell
javap -p -cp "E:\personal\Temp\opencode\cb_patch" IllIIllIlIllllllllIlIlIlI
javap -p -cp "E:\personal\Temp\opencode\cb_patch" IllIllIIllllIllIIlIllllIl
javap -p -cp "E:\personal\Temp\opencode\cb_patch" IlIIIlIlIllIllIllIIllIlIl
javap -p -cp "E:\personal\Temp\opencode\cb_patch" IlIlIIlllIlIIllIlIllIIlII
```

用 `javap -c -p` 查看 getter、受击计时器和帧循环的具体指令，并筛选 `getfield`、`putfield`、`freturn`、`iadd`、`isub`：

```powershell
javap -c -p -cp "E:\personal\Temp\opencode\cb_patch" IllIIllIlIllllllllIlIlIlI
javap -c -p -cp "E:\personal\Temp\opencode\cb_patch" IlIIIlIlIllIllIllIIllIlIl
javap -c -p -cp "E:\personal\Temp\opencode\cb_patch" IlIlIIlllIlIIllIlIllIIlII
```

实体链中，`IllIIllIlIllllllllIlIlIlI` 直接继承 `IllIllIIllllIllIIlIllllIl`。健康与受击计时器的实际字节码落在这个中间类；`IllIllIIllllIllIIlIllllIl` 本身主要保存位置、旋转、运动等基础字段。

## 结论表

| 语义 | 类 | 字段/方法 | 依据的字节码证据 |
|---|---|---|---|
| health（逻辑生命值） | `IllIIllIlIllllllllIlIlIlI` | 字段 `IllIlllIIIIIlIIlIIIIlIlIl`（`DataWatcher`）；getter `IlIlIlIllIlIlllIllIIIlIlI()`；槽位 `6` | `IlIlIlIllIlIlllIllIIIlIlI()`：`aload_0` → `getfield IllIlllIIIIIlIIlIIIIlIlIl:LIlllllIIIIIlIIllIlIlIlIII;` → `bipush 6` → `invokevirtual IlllllIIIIIlIIllIlIlIlIII.IlIlIlIIlIIllIIIlllIIlIII:(I)F` → `freturn`。setter `IlllIlIlIllIIIlIIllllIIll(float)` 也写入同一 `DataWatcher` 的索引 `6`。这表明 1.8.9 的 health 由同步槽位维护，而不是一个直接 `float` 成员。 |
| health（直接 float 字段） | `IllIIllIlIllllllllIlIlIlI` / `IllIllIIllllIllIIlIllllIl` | **未确定** | 在目标实体类和父类中未找到“只读取一个直接 `float` 字段后立即 `freturn`”且与生命值路径一致的成员；可确认的生命值来源是上行的 `DataWatcher` 索引 `6`。 |
| hurtTime | `IllIIllIlIllllllllIlIlIlI` | `IllllIIIlIIIlIllIIIIIllIl`（`int`） | `b_()` 中：`getfield IllllIIIlIIIlIllIIIIIllIl:I` → `if_le`；随后 `getfield` → `iconst_1` → `isub` → `putfield IllllIIIlIIIlIllIIIIIllIl:I`，符合每 tick 衰减到 0 的受击计时器。受击状态方法 `IlIIIlIllIlIlIlIlIIIIIIll(byte)` 中，`bipush 10` 通过 `dup_x1` 写入 `IllIlIlIlllIIlIIlIIIlIIIl:I` 和 `IllllIIIlIIIlIllIIIIIllIl:I`；前者是 maxHurtTime 候选，后者与 `b_()` 的衰减路径对应 hurtTime。 |
| maxHurtTime（交叉核对） | `IllIIllIlIllllllllIlIlIlI` | `IllIlIlIlllIIlIIlIIIlIIIl`（`int`） | 同一 `IlIIIlIllIlIlIlIlIIIIIIll(byte)` 中与 `IllllIIIlIIIlIllIIIIIllIl` 连续接收常量 `10`；`b_()` 只对后者做倒计时，故将前者区分为 maxHurtTime。 |
| fpsCounter | `IlIIIlIlIllIllIllIIllIlIl` | `IlIllIIlllllIlIlIlIllIlll`（`int`） | `IlIIlIIIllIIIlIllIIllIIlI()`（每帧循环）中：`getfield IlIllIIlllllIlIlIlIllIlll:I` → `iconst_1` → `iadd` → `putfield ...:I`。约 1000 ms 后：`getfield ...:I` → `putstatic IllIIIlIllIIIIlllIIllIIll:I`，随后更新时间戳并 `iconst_0` → `putfield ...:I`。该“逐帧累加、每秒发布并清零”的模式确定其为 `fpsCounter`。 |
| KeyBinding 键码 | `IlIlIIlllIlIIllIlIllIIlII` | 字段 `IllIIIIllIIlIIIllIIllIlll`；方法 `IlIIIlIllIlIlIlIlIIIIIIll()` | `IlIIIlIllIlIlIlIlIIIIIIll()`：`aload_0` → `getfield IllIIIIllIIlIIIllIIllIlll:I` → `ireturn`。它是当前键码 getter（可作为 `getKeyCode`）。另有 `IllIIlIlIlllIllIlIlllIlll()` 返回字段 `IlIIlIlIlIIlIIIIlIlIIIlll:I`，对应默认/初始键码。 |
| KeyBinding 按下状态 | `IlIlIIlllIlIIllIlIllIIlII` | 字段 `IllllIIlIIIlllllIIIlIlIlI`；方法 `IlIlIllllIIIllIlIlIIlIllI()` | `IlIlIllllIIIllIlIlIIlIllI()`：`aload_0` → `getfield IllllIIlIIIlllllIIIlIlIlI:Z` → `ireturn`。这是 `isKeyDown` 一类的公开混淆方法；字段与 `docs/CB_FINDINGS.md` 中记录的按压 bool 一致。 |

## 备注

用户指定的 `IlIlIIlllIlIIllIlIllIIlII` 在补丁中实际存在，并且本身就是包含键码和按下状态的 KeyBinding 相关类。现有 `docs/CB_FINDINGS.md` 还列出了 `IlllllIlIIllIlIIIIIIIIIIl` 作为 KeyBinding 候选；本次按用户给定字段 `IllllIIlIIIlllllIIIlIlIlI` 反查后，公开 getter 明确落在 `IlIlIIlllIlIIllIlIllIIlII`。

报告行数：68

## 2026-12 补充：GameSettings 与按键

已在 `E:\personal\Temp\opencode\cb_patch` 的解包类中用 `javap` 核对字段声明。Minecraft 类 `IlIIIlIlIllIllIllIIllIlIl` 的 GameSettings 实例字段为 `IlIIIllIIIlllIllIlIIIIlIl`，类型是 `IllIlIlIlIllIlllIIIlIlIll`。该字段名中第 9 个字符为大写 `I`。

GameSettings（GS）中的四个动作绑定字段类型均为 KeyBinding（KB，`IlIlIIlllIlIIllIlIllIIlII`）：

| 动作 | GS 字段 |
|---|---|
| attack | `IlIIIlIlIIlllIllIlIIIIllI` |
| use | `IlIIIllIIIllIlllIlIIIIIlI` |
| forward | `IlIllIIIllIIlIIllIllIIIIl` |
| jump | `IlIIlllIIIllIlIIIllIIIlII` |

KB 的按下状态 bool 字段准确名称为 `IllllIIlIIIlllllIIIlIlIlI`。`javap -p` 会同时显示同名的无参方法；字段行以 `boolean` 后直接跟名称为准。实测日志记录 `keys=true/true`，即按键状态读取结果为真。

**废弃字段名更正**：旧 MC 字段名 `IlIIIllIlIlllIllIlIIIIlIl` 已废弃，应使用 `IlIIIllIIIlllIllIlIIIIlIl`。旧 GS `use` 字段名 `IlllIIllIlIllIlIllIIllIIl` 已废弃，应使用 `IlIIIllIIIllIlllIlIIIIIlI`。这两个旧名均不可作为当前字段反射查找名。

PowerShell 下的 `javap` 验证命令：

```powershell
$root = 'E:\personal\Temp\opencode\cb_patch'
javap -p -classpath $root IlIIIlIlIllIllIllIIllIlIl | Select-String -CaseSensitive 'IlIIIllIIIlllIllIlIIIIlIl'
javap -p -classpath $root IllIlIlIlIllIlllIIIlIlIll | Select-String -CaseSensitive 'IlIIIlIlIIlllIllIlIIIIllI|IlIIIllIIIllIlllIlIIIIIlI|IlIllIIIllIIlIIllIllIIIIl|IlIIlllIIIllIlIIIllIIIlII'
javap -p -classpath $root IlIlIIlllIlIIllIlIllIIlII | Select-String -CaseSensitive 'IllllIIlIIIlllllIIIlIlIlI'
```

## 运行时探测确认（cbprobe）

以下内容由 `docs/CB_ARMOR_POTIONS.md` 的 CB 1.8.9（2026.11.0）运行时探测记录，并与 `CbBridge.java` 的读取代码及 `docs/CB_WORLD_ENTITIES.md` 核对：

- 玩家运行时类为 `IlIIIlIlIIlllIIlIlllIlIlI`。其背包字段 `IlIIllIlllIlIlIIIIIIllIIl` 指向 `IllIIIlIIlIlllllIlIllIIlI`（InventoryPlayer）。背包字段 `IlIIllIIIIlIlIllIlIIlIlll` 是 `ItemStack[36]` 主背包；`IlIIIIlIIlIlIlIllllIlIllI` 是 `ItemStack[4]` 护甲数组，索引依次为靴子、护腿、胸甲、头盔。
- ItemStack 运行时类为 `IllllIIlIlIIIIIIIIIIIIIlI`。显示名 getter 为 `IlIlIllllIIIllIlIIlIllI()String`，最大耐久 getter 为 `IlIIllIIIIlIlIllIlIIlIlll()int`，损耗值 getter 为 `IlIlIlIIlIIllIIIlllIIlIII()int`；剩余耐久按最大耐久减损耗值计算。
- `activePotionsMap` 是 `IllIIllIlIllllllllIlIlIlI.IlIIIllIIIIIIIIllIIllIllI`，类型为 `Map<Integer, IlllIllIIlIlIllIIIlIIllIl>`。PotionEffect 的 id、持续时间和 amplifier getter 依次为 `IlIIllIIIIlIlIllIlIIlIlll()int`、`IlIIllllIIIIIlIIIIllIIIll()int`、`IlIlIllllIIIllIlIlIIlIllI()int`。
- World 实体列表字段为 `IlIIIIIlIIlIllIIIIllIIIll`（`List<Entity>`）；Entity 显示名称由无参 `String f_()` 返回。`CbBridge` 分别以该字段遍历实体、调用 `f_()` 读取名称。
- 添加 JVM 参数 `-Daac.cbprobe=true` 可在游戏启动后的 tick 中重新在日志中输出字段清单。探测需在玩家对象可用时执行。

**废弃字段名**：本文前文所列旧 MC 字段名 `IlIIIllIlIlllIllIlIIIIlIl` 和旧 GS `use` 字段名 `IlllIIllIlIllIlIllIIllIIl` 已核对为错误名称，均不可用于反射查找；对应正确名称分别为 `IlIIIllIIIlllIllIlIIIIlIl` 和 `IlIIIllIIIllIlllIlIIIIIlI`。本文早期静态分析中对玩家类、背包、装备数组及药水 Map 标为“未确认”的结论也由本节运行时结果更新。

报告行数：82
