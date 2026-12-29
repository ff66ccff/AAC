# CheatBreaker 1.8.9：Armor / Potion HUD 静态分析

## 范围与结论

分析对象是 `E:\personal\Temp\opencode\cb_patch` 中解包的类文件，并对照 AAC 的 `CbBridge`、`HudSource`、HUD 模型和渲染调用。当前静态证据**不足以把背包、ItemStack、药水效果及 PotionEffect 的 CheatBreaker 混淆类成员名可靠地映射出来**；因此这里不把相似字段形状冒充成已确认映射。已确认的 AAC 输入输出形状和可执行探测路径列在下文，所有未确认项标记“需运行时验证”。

给定的 `IlIIIlIlIllIllIllIIllIlIl` 是大型客户端类：`javap -p -c` 输出有 102 个字段，且其字段中有 `IllIllIIllllIllIIlIllllIl` 类型引用（`javap` 字段表，非语义映射）。给定的 `IllIIllIlIllllllllIlIlIlI` 是另一个含 60 字段的类；字段包含 `Map` 以及两个指向 `IllIIllIlIllllllllIlIlIlI` 的类型引用（同样仅为结构证据）。这些现象不能单独证明哪一类是 MCP `EntityPlayer`、`EntityLivingBase` 或 `InventoryPlayer`。补丁类名不等于 vanilla obf 名，仓库的 MCP→vanilla obf 表也不能直接充当 CheatBreaker 类映射。

## AAC 侧契约

- `CbBridge.fillArmor(ArmorStatusModel)` 与 `fillPotions(PotionStatusModel)` 当前只清空模型（`CbBridge.java:305-311`）。HUD 每次更新调用两者（`OverlayRenderer.java:973-977`）。
- Armor 输入为 `ArmorStatusModel.Piece(Slot slot, String name, int durability, int maxDurability)`；槽位顺序 `HELMET, CHESTPLATE, LEGGINGS, BOOTS`，模型百分比按 `durability / maxDurability` 计算（`ArmorStatusModel.java`）。
- Potion 输入为 `PotionStatusModel.Effect(String name, int amplifier, int durationTicks, boolean ambient)`；amp 为从零开始的等级增量，duration 单位为游戏 tick（`PotionStatusModel.java`）。
- 渲染端分别消费 `armor.lines(true, true)` 与 `potions.lines(true)`（`OverlayRenderer.java:818,832`）。因此桥接只需填模型，不应在桥接侧预格式化 HUD 文本。

## 当前证据表

| 目标 | 静态确认 | 证据 / 偏移 | 结论 |
|---|---|---|---|
| 指定客户端类 | `IlIIIlIlIllIllIllIIllIlIl` 有 102 个字段；声明字段 `IlIIIllllIllIIIIlIlll` 的类型为 `IllIllIIllllIllIIlIllllIl` | `javap -p -c IlIIIlIlIllIllIllIIllIlIl` 字段声明；客户端方法片段在 bytecode offset `0-4` 读取另一个字段，不能据此确定该字段是玩家 | 需运行时验证对象链 |
| 指定玩家相关类 | `IllIIllIlIllllllllIlIlIlI` 有 `Map` 字段 `IlIIIllIIIIIIIIllIIllIllI`；并有两个同类自引用字段 | `javap -p -c IllIIllIlIllllllllIlIlIlI` 字段表；`javap` 本身不提供 MCP 语义 | Map 是否为 activePotionsMap、同类字段是否背包均需运行时验证 |
| EntityPlayer.inventory / InventoryPlayer | 未确认 | 当前提供的类名和结构输出未给出可校验的 MCP→CB 映射及对应构造器访问链 | 需运行时验证字段名、字段类型及对象身份 |
| armorInventory / armorItemStack | 未确认 | 未找到可归属到 InventoryPlayer 的 `[ItemStack` 字段证据 | 需运行时验证数组字段及数组顺序 |
| ItemStack item id / displayName / damage / maxDamage | 未确认 | 未建立 CB ItemStack 类映射；不能把 vanilla 方法名直接套到补丁类 | 需运行时验证字段或方法 |
| activePotionsMap / PotionEffect | 未确认 | 虽有 Map 结构，但尚未证明其宿主类、泛型值类和迭代值结构 | 需运行时验证 Map 与 effect 类 |
| `PotionEffect` 的 id / amplifier / duration | 未确认 | 未建立 effect 类映射 | 需运行时验证 getter / 字段 |

## CbBridge 实现建议

1. 先从运行中的 Minecraft 对象取得当前玩家，检查其运行时类名和字段类型，再沿对象引用追踪背包对象。不要仅凭字段在大型客户端类中的引用把对象当作 `thePlayer`。
2. 在确认背包类后读取装备数组。Minecraft 1.8.9 常见逻辑槽序为 `0=boots, 1=leggings, 2=chestplate, 3=helmet`；AAC 展示槽序相反，为 `helmet, chestplate, leggings, boots`。**CheatBreaker 中数组下标约定需运行时验证**：以实际穿戴一件物品逐格观察数组，建立 `AAC Slot -> runtime array index` 映射，不要直接假定 `3-i`。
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

\r\n