# CheatBreaker 1.8.9（2026.11.0）键位访问与轮询

> 注：本页混淆名与行号对应 CB 2026.11.0；2026.12.3（当前构建）的新名见 [cb_2026_12_3.tsv](../mapping/1.8.9/cb_2026_12_3.tsv) 与 `CbNames`，旧名作为兼容表保留。

从 Minecraft 实例读取 **`IlIIIllIIIlllIllIlIIIIlIl`** 即可取得 GameSettings。该字段为公开实例字段，声明类型为 `IllIlIlIlIllIlllIIIlIlIll`。四个动作都有独立的公开字段，建议 CbBridge 按字段取绑定，再读按住状态。无需静态单例或按默认键码搜索。

本次用 `javap -p -c` 检查解包类，并将下文涉及的 12 个类文件与 `C:\Users\66ccff\AppData\Roaming\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch` 内同名根级条目逐字节比对，均一致。下文数字为各方法内的字节码偏移，数组下标从 0 开始。未启动客户端。

## 四个动作的字段与下标

下表的字段均属于 GameSettings（下称 GS），类型均为 KeyBinding（`IlIlIIlllIlIIllIlIllIIlII`，下称 KB）。下标对应 GS 的总数组 `IlllllIIIlIlIlIIlIlIIlIll`。构造证据取自 `GS(Minecraft, java.io.File)`。

| 动作 | GS 实例字段 | 下标 | 默认键码 | 键码入栈 → 调用 KB 构造器 → 写字段 | 数组下标入栈 → 读字段 → aastore |
| --- | --- | ---: | --- | --- | --- |
| attack 攻击 | `IlIIIlIlIIlllIllIlIIIIllI` | 0 | -100 鼠标左键 | 621 → 634 → 637 | 1646 → 1648 → 1651 |
| use 使用 | `IlIIIllIIIllIlllIlIIIIIlI` | 1 | -99 鼠标右键 | 551 → 564 → 567 | 1653 → 1655 → 1658 |
| forward 前进 | `IlIllIIIllIIlIIllIllIIIIl` | 2 | 17 W | 271 → 284 → 287 | 1660 → 1662 → 1665 |
| jump 跳跃 | `IlIIlllIIIllIlIIIllIIIlII` | 6 | 57 空格 | 411 → 424 → 427 | 1688 → 1691 → 1694 |

GS 在 1640–1642 创建 20 项数组，1800–1809 用 `ArrayUtils.addAll` 将 9 项快捷栏数组接到末尾，2066–2085 再追加一项。无参构造器的四个下标相同。快捷栏数组名为 `IllllIIlIIIlllllIIIlIlIlI`，在 954–956 分配、1264 写入，`runTick` 在 1747–1764 循环读取其 0–8 项。两组数组用途不同。

## Minecraft 到按键的访问证据

Minecraft（下称 MC）为 `IlIIIlIlIllIllIllIIllIlIl`，`runTick` 为 `IlIIlIllIlIIIlIlIlllllIlI()V`。该方法有 34 条 `getfield` 读取同一个 GS 字段。下表区分按住轮询与单次按键事件。

| 位置 | 字节码证据 | 含义 |
| --- | --- | --- |
| MC.`IllIlIIlIIIlIIllIIIlIIlll()V` | 1 `new` GS，10 调用 `GS(MC, File)`，13 `putfield IlIIIllIIIlllIllIlIIIIlIl:LIllIlIlIlIllIlllIIIlIlIll;` | GS 由 MC 创建并存入自身 |
| `runTick` 鼠标与键盘 | 486–497 将 `Mouse.getEventButton() - 100` 和按钮状态传给 KB 的 `(IZ)V` 方法，965–968 传入键码和键盘状态。540、978 调用 `(I)V` 重载 | 按钮 0、1 对应 -100、-99。状态与次数分开更新 |
| `runTick` 攻击 | 2219 读 GS，2222 读 attack，2225 调用按住 getter，结合界面与焦点条件后在 2243 传入布尔值 | 持续攻击的输入判断 |
| `runTick` 使用 | 2047 → 2050 → 2053 和 2177 → 2180 → 2183 均为 MC → GS → use → 按住 getter。后一路通过条件检查后在 2207 调用 `IlllIlIIIlIIllIIllIllIllI()V` | 使用键释放判断及持续使用 |
| `runTick` 单次事件 | 2116 读 attack，2119 消费次数，2126 调用 `IlllllIIlIIIlllIIIllIIIII()V`。2140 读 use，2143 消费次数，2150 调用 `IlllIlIIIlIIllIIllIllIllI()V` | 两个点击方法在 11 和 4 分别向同一事件类的构造器传入 0 和 1 |
| MC.`IlIIIlIllIlIlIlIlIIIIIIll(int)` | 178 创建移动输入对象 `IlllIIllIllllIIllIIllIIlI`，183 读 GS，186 调用其构造器。构造器在 6 保存 GS | 移动输入沿用 MC 的 GS |
| 移动输入.`IlIIllllIIIIIlIIIIllIIIll()V` | 11 → 14 → 17 读 GS、forward、按住状态，28–30 给纵向分量加 1。37–53 的反向键对同一分量减 1 | 前进按住轮询 |
| 同一移动输入方法 | 104 → 107 → 110 读 GS、jump、按住状态，113 写入 `IlllIllIlIIIIIIIIlIllllII:Z`。121–127 将另一键写入不同布尔字段 | 跳跃按住轮询 |
| `IlIIIllllllIllllllIIIlIlI` 的静态方法 `IlIIIlIllIlIlIlIlIIIIIIll(MC, 移动输入, 玩家)` | 11 从 MC 读 GS，16 → 19 和 170 → 173 分别轮询 forward 与 jump，32、176 写回同一组移动字段 | 第二条移动输入证据 |
| `IllIlIIllllIlIlIIlIlllIIl.IlIlIIIIlllIlIIIlIIllIlll()V` | 59 → 62 → 65 轮询 attack，85 → 88 → 91 轮询 use | 另一处直接访问 MC → GS → KB 的调用点 |

## KeyBinding 的状态与键码

| KB 方法及 JVM 描述符 | 字节码证据 | CbBridge 用法 |
| --- | --- | --- |
| `IlIlIllllIIIllIlIlIIlIllI()Z` | 1 `getfield IllllIIlIIIlllllIIIlIlIlI:Z`，4 `ireturn` | 无副作用。可直接沿用 `fPressed.getBoolean(kb)` |
| `IlIIIlIllIlIlIlIlIIIIIIll(IZ)V` | 33–37 比较当前键码，42 写上述布尔字段 | 解释按下和释放如何更新 |
| `IlIIIlIllIlIlIlIlIIIIIIll(I)V` 与 `IlIIIllIlIlIlllIlIlIIllII()Z` | 前者 42–47 将 `IlIIllIIIIlIlIllIlIIlIlll:I` 加 1。后者计数为 0 时返回假，否则 11–16 减 1 再返回真 | 轮询时调用后者会消耗游戏的按键事件 |
| `IlIIIlIllIlIlIlIlIIIIIIll()I` | 1 读 `IllIIIIllIIlIIIllIIllIlll:I`，改键方法 `IlIIllllIIIIIlIIIIllIIIll(I)V` 在 2 写同一字段 | 获取当前键码 |
| `IllIIlIlIlllIllIlIlllIlll()I` | 1 读 `IlIIlIlIlIIlIIIIlIlIIIlll:I`。三参数构造器在 11 和 16 把同一键码分别写入当前值和初始值 | 仅用于核对默认值 |

反射名区分大小写。按住 getter 以表中 25 字符的方法名为准，较短的 `IlIlIllllIIIllIlIIlIllI` 在本版 KB 中没有声明。KB 上的状态字段与 GS 上的快捷栏数组同名，查找时应同时核对声明类和类型。

## 两个候选类的判定

| 类 | 证据 | 判定 |
| --- | --- | --- |
| `IllIlIlIlIllIlllIIIlIlIll` | 192 个字段，其中 21 个 KB、2 个 KB 数组。MC 初始化、点击分支和移动输入都读取该类型 | 主 GameSettings |
| `IllIlIIlIlIllIIIlllIIIIII` | 107 个字段中 53 个为 `IlllllIlIIllIlIIIIIIIIIIl`，与 KB 类型不同。该类反汇编中未见 KB，MC 反汇编中也未见此候选类 | 排除为本访问链的 GS |
| `IlIllIlIIIlIIllIlIIllllll` | 52 个字段，含 6 个独立 KB。构造器 441–442 把自身写入静态字段 `IllIllIllIIllllIIlIIIIIlI`，446–449 反向保存 MC，453–492 将 5 个绑定装入 `IlIlIllllIIIllIlIlIIlIllI`，默认码依次为 50、48、44、45、0 | 额外设置和键位的持有者，排除为主 GS |

最后一个候选类由 `IlIIIIIlIIlIlIIIIlllIlIIl(boolean, boolean)` 在 55–62 创建并保存。`IlIlIllIllIIIllIIIlIllIIl.a_()V` 在 0 读取其静态实例。构造器每次都会写入静态引用，仅凭此处无法证明全程只有一个实例。

直接区分两个设置对象的证据在 `IlIlIIIlIlllIIlllIIIIlIll` 的构造器中。854–863 先加入 MC 的 GS 总数组，869–878 再加入候选类的 5 项数组，886–903 转回 KB 数组并写回 GS。`IlIllIllIllIlIlllllIlllIl()` 在 12286–12325 也会追加 5 项并替换 GS 总数组。由此可见数组引用可能变化，宜缓存字段。

## 给 CbBridge 的建议

对照 [CbBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) 的 `bind()`、`bindKeys()`、`bindMovementKeys()` 和 `pressed()`，本次只记录建议。

1. 保留 `CB_SETTINGS` 和 `CB_KEYBIND`。将 `fSettings` 的查找名从 `IlIIIllIlIlllIllIlIIIIlIl` 改为 `IlIIIllIIIlllIllIlIIIIlIl`。从 1 开始数，第 9 个字符应为大写 `I`。旧名无法命中 MC 的声明，`fSettings == null` 会让 `bindKeys()` 直接退出。
2. 用 `gs = fSettings.get(minecraft)` 取实例。保留 `fAttackKey`，将 `fUseKey` 改为 `IlIIIllIIIllIlllIlIIIIIlI`。旧字段 `IlllIIllIlIllIlIllIIllIIl` 对应总数组下标 10，构造器 516–532 写入默认码 18（E），`runTick` 在 1849–1907 走打开界面的分支。
3. 按表绑定 `fForwardKey` 和 `fJumpKey`，取消依赖当前键码 17、57 的扫描。可缓存四个 `Field`，每次按 `bindingField.get(gs)` 取得 KB，沿用 `pressed()`。若初始化时 GS 为空，待 GS 可用后重试绑定。
4. **待运行时验证**的项目包括客户端实际加载的 GS 类型，以及四个字段与总数组的对应元素是否指向同一对象。逐键按下和释放，检查状态从假变真再变假。交换前进与跳跃的键码后，确认动作仍跟随各自字段。静态分析未验证加载时修改或用户配置的影响。

## 复查命令（PowerShell）

以下命令只读取解包类。使用 `-CaseSensitive` 区分混淆名中的大写 `I` 与小写 `l`，偏移应在所属方法内查找。

```powershell
$root = 'E:\personal\Temp\opencode\cb_patch'
$mc = 'IlIIIlIlIllIllIllIIllIlIl'
$gs = 'IllIlIlIlIllIlllIIIlIlIll'
$kb = 'IlIlIIlllIlIIllIlIllIIlII'
$move = 'IlllIIllIllllIIllIIllIIlI'
$extra = 'IlIllIlIIIlIIllIlIIllllll'
$mcDump = javap -p -c -classpath $root $mc
$mcDump | Select-String -CaseSensitive -Pattern "putfield.*:L$gs;" -Context 6,0
$tick = ($mcDump -join "`n") -csplit '(?m)^  public void IlIIlIllIlIIIlIlIlllllIlI\(\);' | Select-Object -Last 1
$tickLines = (($tick -csplit '(?m)^  \S')[0] -split "`n")
($tickLines | Select-String -CaseSensitive -Pattern "getfield.*:L$gs;").Count
$tickLines | Select-String -CaseSensitive -SimpleMatch "$kb.IlIlIllllIIIllIlIlIIlIllI:()Z", "$kb.IlIIIllIlIlIlllIlIlIIllII:()Z" -Context 3,3
javap -p -c -classpath $root $gs | Select-String -CaseSensitive -SimpleMatch "L$kb;", 'ArrayUtils.add' -Context 7,1
javap -p -c -classpath $root $kb
javap -p -c -classpath $root $move IlIIIllllllIllllllIIIlIlI | Select-String -CaseSensitive -SimpleMatch "$kb.IlIlIllllIIIllIlIlIIlIllI:()Z" -Context 3,6
javap -p -c -classpath $root $extra IllIlIIlIlIllIIIlllIIIIII
javap -p -c -classpath $root IlIlIIIlIlllIIlllIIIIlIll | Select-String -CaseSensitive -SimpleMatch ":[L$kb;" -Context 3,5
```
