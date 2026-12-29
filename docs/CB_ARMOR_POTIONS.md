# CheatBreaker 1.8.9：Armor / Potion HUD 与库存动作

> 注：本页混淆名与行号对应 CB 2026.11.0；2026.12.3（当前构建）的新名见 [cb_2026_12_3.tsv](../mapping/1.8.9/cb_2026_12_3.tsv) 与 `CbNames`，旧名作为兼容表保留。

## 范围与结论

本文合并 CB 2026.11.0 的静态分析、运行时 `cbprobe` 记录和当前 `CbBridge` 实现。早期静态分析曾将背包与药水成员标记为未确认；之后的运行时探针已确认下列字段映射。字段绑定和代码路径已实现，进入世界后的 HUD 实际显示仍待实机核对。

给定的 `IlIIIlIlIllIllIllIIllIlIl` 是大型客户端类：`javap -p -c` 输出有 102 个字段，且其字段中有 `IllIllIIllllIllIIlIllllIl` 类型引用（`javap` 字段表，非语义映射）。给定的 `IllIIllIlIllllllllIlIlIlI` 是另一个含 60 字段的类；字段包含 `Map` 以及两个指向 `IllIIllIlIllllllllIlIlIlI` 的类型引用（同样仅为结构证据）。这些现象不能单独证明哪一类是 MCP `EntityPlayer`、`EntityLivingBase` 或 `InventoryPlayer`。补丁类名不等于 vanilla obf 名，仓库的 MCP→vanilla obf 表也不能直接充当 CheatBreaker 类映射。

## AAC 侧契约

- `CbBridge.fillArmor(ArmorStatusModel)` 与 `fillPotions(PotionStatusModel)` 每次先清空模型，再按已确认对象链读取装备和药水效果；玩家/字段缺失时安全返回。HUD 每次更新调用两者（`OverlayRenderer.java:973-977`）。这证明数据读取路径存在，不证明游戏内 HUD 已通过实测。
- Armor 输入为 `ArmorStatusModel.Piece(Slot slot, String name, int durability, int maxDurability)`；槽位顺序 `HELMET, CHESTPLATE, LEGGINGS, BOOTS`，模型百分比按 `durability / maxDurability` 计算（`ArmorStatusModel.java`）。
- Potion 输入为 `PotionStatusModel.Effect(String name, int amplifier, int durationTicks, boolean ambient)`；amp 为从零开始的等级增量，duration 单位为游戏 tick（`PotionStatusModel.java`）。
- 渲染端分别消费 `armor.lines(true, true)` 与 `potions.lines(true)`（`OverlayRenderer.java:818,832`）。因此桥接只需填模型，不应在桥接侧预格式化 HUD 文本。

## 已确认的运行时对象链

| 目标 | CB 2026.11.0 映射 | 当前用途 |
|---|---|---|
| 本地玩家与背包 | 玩家类 `IlIIIlIlIIlllIIlIlllIlIlI`；玩家字段 `IlIIllIlllIlIlIIIIIIllIIl` 指向 `IllIIIlIIlIlllllIlIllIIlI` | 运行时探针确认对象类型；`bindInventory()` 绑定玩家 inventory 字段。 |
| 主背包与护甲数组 | `IlIIllIIIIlIlIllIlIIlIlll` 为 `ItemStack[36]`；`IlIIIIlIIlIlIlIllllIlIllI` 为 `ItemStack[4]`，下标依次为靴子、护腿、胸甲、头盔 | HUD 读取护甲数组；库存管理扫描 36 格主背包。 |
| ItemStack | 类 `IllllIIlIlIIIIIIIIIIIIIlI`；显示名 `IlIlIllllIIIllIlIIlIllI()String`；最大耐久 `IlIIllIIIIlIlIllIlIIlIlll()int`；损耗 `IlIlIlIIlIIllIIIlllIIlIII()int` | 剩余耐久按 max 减 damage 计算；装备评分使用物品 ID、类型、防御与耐久。 |
| 药水效果 | 玩家父类 `IllIIllIlIllllllllIlIlIlI` 的 `IlIIIllIIIIIIIIllIIllIllI` 为 active-effects Map；值类型 `IlllIllIIlIlIllIIIlIIllIl` | `fillPotions()` 遍历 values 并读取 ID、持续时间和 amplifier，再用 1.8.9 ID 名称表生成模型数据。 |

## 背包护甲动作：代码边界

`applyHotbar()` 会读取 `auto_armor`、`armor_switch` 和 `refill` 并调用 `manageInventory()`。该方法只有在至少启用 `auto_armor` 或 `armor_switch` 时才继续；**仅启用 `refill` 不会补货**，当前方法没有调用 refill 的决策/触发逻辑。

护甲路径扫描 `mainInventory` 的 36 格，按护甲槽匹配候选，并分别调用 `AutoArmorModule.shouldEquip()` 或 `ArmorSwitchModule.shouldSwitch()`。当条件满足时，它通过 CB controller 反射方法调用 `windowClick(windowId, slot, 0, 1, player)`，即请求 mode 1 的窗口槽点击（shift-click）；每个 tick 至多调用一次。点击的实际游戏结果、旧装备如何处理以及 CB 服务器/容器是否接受，尚无实机验证，不能据此断言护甲一定成功更换。

动作还要求相关背包、ItemStack、controller、open/player container、window ID 和窗口点击成员均成功绑定；当前打开容器必须与玩家自己的 container 对象相同。打开箱子等其他容器时会提前返回，不对其发窗口点击。上述限制只描述源码分支，不代表已实机验证所有边界。

## 当前证据表

| 目标 | 静态确认 | 证据 / 偏移 | 结论 |
|---|---|---|---|
| 指定客户端类 | `IlIIIlIlIllIllIllIIllIlIl` 有 102 个字段；单看字段表无法确认语义 | `javap` 结构分析只提供候选线索；后续运行时对象探针确认玩家与背包链 | 早期静态结论已由运行时探针补足，见上表 |
| 指定玩家相关类 | `IllIIllIlIllllllllIlIlIlI` 有 Map 字段 `IlIIIllIIIIIIIIllIIllIllI` | 运行时探针确认该字段是当前玩家父类上的 active-effects Map，值为 `IlllIllIIlIlIllIIIlIIllIl` | Map 宿主和值类型已确认 |
| EntityPlayer.inventory / InventoryPlayer | 玩家字段及运行时对象类型已确认 | `IlIIllIlllIlIlIIIIIIllIIl` → `IllIIIlIIlIlllllIlIllIIlI` | `cbprobe` 已确认；代码已绑定 |
| armorInventory / mainInventory | 护甲数组长度 4、主背包数组长度 36；护甲顺序为靴子至头盔 | `IlIIIIlIIlIlIlIllllIlIllI` / `IlIIllIIIIlIlIllIlIIlIlll` | 映射已确认；HUD/动作实机效果待验证 |
| ItemStack 显示名与耐久 | 显示名、最大耐久、损耗 getter 已确认 | 见上方映射表 | `fillArmor()` 与库存候选逻辑已接入 |
| activePotionsMap / PotionEffect | Map 宿主、值类型及 id/duration/amplifier getter 已确认 | 见下方运行时实测补充 | `fillPotions()` 已接入；游戏内显示待验证 |

## 实现与复核注意事项

1. 当前映射来自运行时对象探针：本地玩家类为 `IlIIIlIlIIlllIIlIlllIlIlI`，其背包字段指向 `IllIIIlIIlIlllllIlIllIIlI`。CB 更新后应重新探测对象身份和字段类型，不要只凭大型客户端类的字段引用判断语义。
2. 当前已确认护甲数组下标 `0=boots, 1=leggings, 2=chestplate, 3=helmet`；AAC 展示槽序相反，为 `helmet, chestplate, leggings, boots`。CB 更新后再用已知装备复核数组顺序。
3. 对每个非空 ItemStack，取得显示名、当前 damage 和 maxDamage。AAC 的 `Piece.durability` 表示剩余耐久；若 runtime 值是“已损伤量”，转换为 `maxDamage - damage`，并 clamp 到 `[0,maxDamage]`。无耐久物品如何展示由产品选择决定；模型在 `maxDurability <= 0` 时按 100% 处理。
4. 对每帧重新清空模型，再读取当前装备和效果，避免玩家切换、死亡或世界卸载时残留上一帧数据。已知 OverlayRenderer 每帧都会调用 fill 方法。
5. 遍历 active effects Map 的 values。对每个 effect 取得 potion id、amplifier、duration ticks；若 `ambient` 可读则填入，否则保守填 `false` 并注明运行时确认。用 potion id 解析本地化显示名；具体 CB 名称解析入口也需运行时确认。不要用 Map key 假设代替 effect 自身的 id，除非运行时探测证实两者相同。
6. 反射句柄应按运行时 Class 缓存；在对象/类名不匹配或成员缺失时安全清空模型并记录一次诊断，避免渲染帧持续刷日志。

## 最小运行时探测

在游戏主线程、存在玩家时执行一次只读探测：

- 打印 `minecraft.getClass().getName()`、玩家对象 `getClass().getName()`；遍历玩家类及父类的 declared fields，输出字段名、类型名和数组 component type。
- 对每个非空对象字段只读取一层并打印运行时类；找到候选 inventory 对象后列出其数组字段长度及每个非空元素的类名。装备一件已知 armor 物品，逐件切换穿戴并记录变化下标，以验证 4 槽映射。
- 找到 `Map` 字段后仅在有已知药水效果时检查 `size()`、entry key/value 运行时类；打印 value 类的字段和无参方法签名。分别观察药水等级/剩余时间变化，识别 amplifier 与 duration getter；确认 Map 宿主确为当前玩家或其父类。
- 对候选 ItemStack 的字段和无参方法做签名清单；在已知装备上对比 display name、damage、max damage 的返回值。避免调用会修改状态的方法。

探测结果应记录“运行时类名、成员签名、测试状态、对应模型字段”。得到这些结果后再把上表的“需运行时验证”替换为实际映射。

## 重现用命令

在补丁解包根目录运行（`javap` 需要 JDK）：

```powershell
javap -classpath . -p -c IlIIIlIlIllIllIllIIllIlIl
javap -classpath . -p -c IllIIllIlIllllllllIlIlIlI
javap -classpath . -p -c IllIllIIllllIllIIlIllllIl
```

辅助脚本可读取原补丁 jar 中指定类的字段名和 JVM descriptor（它不解码方法访问链，也不提供 MCP 语义映射）：

```powershell
python E:\personal\Temp\opencode\cb_fields.py C:\Users\66ccff\AppData\Roaming\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch <混淆类名>
```

## 报告行数

使用 `(Get-Content -LiteralPath docs/CB_ARMOR_POTIONS.md).Count` 取得本文件行数。


## 运行时实测补充（已接入 CbBridge）

通过 -Daac.cbprobe=true 在 CB 1.8.9 (2026.11.0) 启动后反射打印玩家对象字段，已确认：

- 实际本地玩家类：IlIIIlIlIIlllIIlIlllIlIlI（继承链含 IlllIIIIlllIIIllllIIlIllI → IlIIIIlIlllIlIlIlIlllIIII → 拥有 IlIIIllIIIIIIIIllIIllIllI 字段的 IllIIllIlIllllllllIlIlIlI）。
- 背包对象：玩家字段 IlIIllIlllIlIlIIIIIIllIIl，运行时类型 IllIIIlIIlIlllllIlIllIIlI；IlIIllIIIIlIlIllIlIIlIlll = ItemStack[36]（主背包），IlIIIIlIIlIlIlIllllIlIllI = ItemStack[4]（护甲，0=靴子、1=护腿、2=胸甲、3=头盔）。
- ItemStack 类 IllllIIlIlIIIIIIIIIIIIIlI：显示名 IlIlIllllIIIllIlIIlIllI()String、最大耐久 IlIIllIIIIlIlIllIlIIlIlll()int、损耗值 IlIlIlIIlIIllIIIlllIIlIII()int、剩余耐久 = max - damage。
- 药水 Map：IllIIllIlIllllllllIlIlIlI.IlIIIllIIIIIIIIllIIllIllI 为 Map<Integer, IlllIllIIlIlIllIIIlIIllIl>；PotionEffect 构造器 (int potionId, int duration, int amplifier, boolean, boolean) 对应字段 #24/#21/#20，getter 分别为 IlIIllIIIIlIlIllIlIIlIlll()（id）、IlIIllllIIIIIlIIIIllIIIll()（duration）、IlIlIllllIIIllIlIlIIlIllI()（amplifier）。

CbBridge.fillArmor/fillPotions 已按以上字段实现（药水名使用 1.8.9 原版 id→名称表；空 Map/空槽位安全跳过）。

## 验证状态

- 护甲与药水字段映射已由运行时探针确认，`CbBridge.fillArmor` 和 `fillPotions` 已按该映射实现填充模型。
- 主菜单启动时没有玩家对象时，两种填充方法都会先清空对应模型，再安全返回；空护甲槽位或空药水 Map 也会跳过，不会因这些空值抛出异常。这是代码路径的空安全行为，不代表已验证进入世界后的 HUD 显示。
- 尚待进入世界后，穿戴护甲并使用药水，确认 HUD 中的实际显示内容和变化。可配合 `-Daac.cbprobe=true` 复查运行时对象与字段。

再次验证步骤：

1. 使用 CB 1.8.9 启动 AAC，并添加 JVM 参数 `-Daac.cbprobe=true`；确认主菜单启动过程正常。
2. 进入世界，分别穿戴已知护甲，检查 HUD 槽位、名称和耐久显示是否与装备一致。
3. 使用一种已知药水效果，检查 HUD 名称、等级和持续时间；观察持续时间是否递减。若条件允许，再切换或清除装备与效果，确认 HUD 随状态更新。
4. 查看本次运行的 AAC 日志中的 `cbprobe` 输出，复核玩家、背包、护甲数组及药水 Map 的运行时信息；记录 HUD 实测结果和任何差异。
