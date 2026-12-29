# CheatBreaker 1.8.9：桥接字段与探针结论

> **2026.12.3 构建（当前）**：CB 在 2026-12-29 更新后把全部类名/成员名重新随机化，下方字段与方法总表里的混淆名对应 **2026.11.0**（作为兼容表保留在 `CbNames.V_2026_11_0`）。当前构建使用 `CbNames.V_2026_12_3`，完整的新旧对照见 [cb_2026_12_3.tsv](../mapping/1.8.9/cb_2026_12_3.tsv)，核对过程与验证结果见 [CB_REMAP_2026_12_3.md](CB_REMAP_2026_12_3.md)。`CbBridge` 按运行时 Minecraft 类名（`IlIIIlIlIllIllIllIIllIlIl` / `IllllIIIIIlIllllIIIlIlIll`）自动选择名表。

本文记录仓库当前源码和配套文档对 CheatBreaker 1.8.9 build 2026.11.0 的确认结果。混淆名称绑定到该构建；CB 更换构建后必须重新核对。

## 2026.12.3 关键类对照（摘要）

| 用途 | 2026.11.0 | 2026.12.3 |
| --- | --- | --- |
| Minecraft | `IlIIIlIlIllIllIllIIllIlIl` | `IllllIIIIIlIllllIIIlIlIll` |
| runTick | `IlIIlIllIlIIIlIlIlllllIlI()V` | `IlIlIlIlIIllIllIlIlllIIll()V` |
| runGameLoop | `IlIIlIIIllIIIlIllIIllIIlI()V` | `IlllIIllIIIlIllllIlllIlIl()V` |
| 聊天发送类 | `IlllIIIIlllIIIllllIIlIllI` | `IllllIllllIlIllIIIIlIlIIl` |
| sendChatMessage | `IllIIIIllIIlIIIllIIllIlll(String)V` | `IllllIllIIIlIlIIllllIIllI(String)V` |
| Entity / World / GameSettings | `IllIllIIllllIllIIlIllllIl` / `IlIlIIIIIlIllIIlllIIIIlll` / `IllIlIlIlIllIlllIIIlIlIll` | `IlIIIlIllIlllllIlIllIIlIl` / `IlIlllllllIIIIIIlIIllIlll` / `IlIlIIllIlIlIlIlIlIIIIIIl` |

全部 28 个类与 82 个成员见映射表；`python tools\verify_cb_mapping.py` 逐行核对旧/新补丁类文件与 `CbNames`。

## `-Daac.cbprobe=true` 的探测时机

`CbBridge.install()` 在完成 `bind()` 后调用一次 `probeFields("install")`，在 `RootState.start()` 后再调用一次 `probeFields("post")`。这两次先枚举 Minecraft 类字段；如果玩家对象为空，会记录 `cbprobe no player yet` 并返回。

玩家相关的运行时对象链探测已延迟到 `CbBridge.tick()`：只有系统属性为 `true`、此前没有完成 tick 探测，并且 `player()` 已经非空时，才设置 `probedInTick` 并调用 `probeFields("tick")`。因此，主菜单阶段没有玩家不会消耗这次延迟探测；进入世界后首次满足条件的客户端 tick 才会输出玩家、背包子字段和药水 Map 信息，而且只输出一次。

探针日志位于 AAC 客户端日志（`aac.log`）。`install`、`post` 和首次有玩家的 `tick` 是源码中的三种探针阶段；`cb bridge installed` 的布尔值只表示反射成员句柄是否找到，不表示字段当前取值已经验证。

## 已确认字段与方法总表

下表合并 `CbBridge` 当前绑定/调用的成员，以及 `CB_UPDATE_GUIDE.md`、`CB_ARMOR_POTIONS.md` 记录的运行时对象链。`已绑定` 表示源码会查找该成员；`已读取` 表示当前路径会读取或调用它。

| 对象或用途 | CheatBreaker 名称 | 类型或说明 | 当前源码状态 |
| --- | --- | --- | --- |
| Minecraft 类 | `IlIIIlIlIllIllIllIIllIlIl` | Minecraft 客户端类 | 已绑定 |
| Minecraft 单例 | `IlIIIllIIIlIlIIIIllIlllII` | `static`，类型为 Minecraft 类 | 文档已确认 |
| 客户端 tick | `IlIIlIllIlIIIlIlIlllllIlI()V` | `runTick` | 由 `HookPlan` hook；`CbBridge.tick()` 在此回调中运行 |
| 客户端渲染循环 | `IlIIlIIIllIIIlIllIIllIIlI()V` | `runGameLoop` | 由 `HookPlan` hook |
| 本地玩家字段 | `IlllllIIlIIIlllIIIllIIIII` | `EntityPlayerSP` 类型 `IlllIIIIlllIIIllllIIlIllI` | 已绑定、已读取 |
| 世界字段 | `IllIIIIIIllllIlIIIIIllIIl` | `WorldClient` 类型 `IlIIIIllIIllIlIllllIlllll` | 已绑定、已读取 |
| 当前界面字段 | `IllIIlIIllIIlIlIIllIlIIll` | `GuiScreen` 类型 `IlIIIllIlIIIlIIIlIIIlllIl` | `tick()` 读取界面状态，判断是否允许快捷栏等动作 |
| GameSettings 字段 | `IlIIIllIIIlllIllIlIIIIlIl` | 类型 `IllIlIlIlIllIlllIIIlIlIll` | 已绑定、已读取 |
| FPS 字段 | `IlIllIIlllllIlIlIlIllIlll` | `int` | 已绑定、已读取 |
| 左击方法 | `IlllllIIlIIIlllIIIllIIIII()` | 无参方法 | 已绑定、`leftClick()` 调用 |
| 右击方法 | `IlllIlIIIlIIllIIllIllIllI()` | 无参方法 | 已绑定、`rightClick()` 调用 |
| Entity 类 | `IllIllIIllllIllIIlIllllIl` | 坐标、视角和实体名称所在的父类 | 已确认、用于读取 |
| X 坐标 | `IlIIIlIlIIlllIllIlIIIIllI` | `double` | 已读取 |
| Y 坐标 | `IlllllIIllIIllIIIIIllIIIl` | `double` | 已读取 |
| Z 坐标 | `IllllIlIlIIlIIlIlllIIIIIl` | `double` | 已读取 |
| yaw | `IlIIlIlllIllIIIIIllIlllll` | 浮点视角字段 | 已读取、可写 |
| pitch | `IllIIllIlIllIIIlIlIllIIll` | 浮点视角字段 | 已读取、可写 |
| isSprinting | `IlllIlIIIlIIllIIllIllIllI()` | 返回 `boolean` | 已调用，读取失败返回 `false` |
| setSprinting | `IlIIllllIIIIIlIIIIllIIIll(boolean)` | 设置疾跑 | 要求读取与设置方法都已绑定，没有直接写字段的回退 |
| 实体名称 | `f_()` | 无参方法，返回 `String` | 已调用 |
| 玩家运行时类 | `IlIIIlIlIIlllIIlIlllIlIlI` | 本地玩家实际运行时类；继承链含 `IlllIIIIlllIIIllllIIlIllI` | 探针已确认 |
| EntityLivingBase | `IllIIllIlIllllllllIlIlIlI` | `livingBaseClass`，持有药水 Map | 也用于 ESP 分类，可能包含非玩家生物 |
| 生命值 getter | `IlIlIlIllIlIlllIllIIIlIlI()` | 返回 `float` | 已调用 |
| hurtTime | `IllllIIIlIIIlIllIIIIIllIl` | 受伤计时字段 | 已读取 |
| dataWatcher | `IllIlllIIIIIlIIlIIIIlIlIl` | 玩家字段 | 已绑定；`playerHealth()` 不直接读取 |
| GameSettings 类 | `IllIlIlIlIllIlllIIIlIlIll` | 设置对象类型 | 已确认 |
| 攻击键字段 | `IlIIIlIlIIlllIllIlIIIIllI` | KeyBinding | 已绑定、已读取 |
| 使用键字段 | `IlIIIllIIIllIlllIlIIIIIlI` | KeyBinding | 已绑定、已读取 |
| 前进键字段 | `IlIllIIIllIIlIIllIllIIIIl` | KeyBinding | 已绑定、已读取 |
| 跳跃键字段 | `IlIIlllIIIllIlIIIllIIIlII` | KeyBinding | 已绑定、已读取 |
| 潜行键字段 | `IlllIllIIIIllIlllllIIlIII` | KeyBinding | 已绑定、已读取 |
| KeyBinding 类 | `IlIlIIlllIlIIllIlIllIIlII` | 按键绑定对象 | 已确认 |
| 按下状态 | `IllllIIlIIIlllllIIIlIlIlI` | `boolean` | 已读取 |
| 键码 getter | `IlIIIlIllIlIlIlIlIIIIIIll()` | 无参方法；失败时扫描整数成员 | 已调用 |
| 世界实体列表 | `IlIIIIIlIIlIllIIIIllIIIll` | `World` 上的 `List<Entity>` | `ensureWorld()` 优先绑定并由 `espTargets()` 遍历 |
| InventoryPlayer 字段 | `IlIIllIlllIlIlIIIIIIllIIl` | 玩家上的背包对象 | 已读取 |
| InventoryPlayer 类 | `IllIIIlIIlIlllllIlIllIIlI` | 背包运行时类型 | 探针已确认 |
| 主背包数组 | `IlIIllIIIIlIlIllIlIIlIlll` | `ItemStack[36]` | 探针已确认；`fillArmor()` 不读取此数组 |
| 盔甲数组 | `IlIIIIlIIlIlIlIllllIlIllI` | `ItemStack[4]`；下标 `0=靴子`、`1=护腿`、`2=胸甲`、`3=头盔` | 已读取 |
| ItemStack 类 | `IllllIIlIlIIIIIIIIIIIIIlI` | 装备堆栈运行时类型 | 探针已确认 |
| ItemStack 显示名 | `IlIlIllllIIIllIlIlIIlIllI()` | 返回 `String` | `fillArmor()` 调用 |
| ItemStack 最大耐久 | `IlIIllIIIIlIlIllIlIIlIlll()` | 返回 `int` | `fillArmor()` 调用 |
| ItemStack 损耗值 | `IlIlIlIIlIIllIIIlllIIlIII()` | 返回 `int` | `fillArmor()` 调用 |
| activePotionsMap | `IlIIIllIIIIIIIIllIIllIllI` | `Map<Integer, IlllIllIIlIlIllIIIlIIllIl>` | 已读取 |
| PotionEffect 类 | `IlllIllIIlIlIllIIIlIIllIl` | Map value 类型 | 探针已确认 |
| PotionEffect ID | `IlIIllIIIIlIlIllIlIIlIlll()` | 返回 `int` | `fillPotions()` 调用 |
| PotionEffect 时长 | `IlIIllllIIIIIlIIIIllIIIll()` | 返回 `int`，单位为游戏 tick | `fillPotions()` 调用 |
| PotionEffect 等级 | `IlIlIllllIIIllIlIlIIlIllI()` | 返回 `int`，从零开始 | `fillPotions()` 调用 |

旧记录中的 Minecraft world 名 `IllIIlIIllIIlIlIIllIlIIll`、screen 名 `IllIllIllIIllllIIlIIIIIlI`、GameSettings 名 `IlIIIllIlIlllIllIlIIIIlIl`，以及旧 KeyBinding 类和字段名，不属于当前映射，不应继续使用。

## 盔甲和药水已经接入

`CbBridge.fillArmor(ArmorStatusModel)` 已接入运行时字段读取。方法先清空模型；没有玩家、背包、盔甲字段或数组时直接返回。对四个盔甲数组元素分别读取显示名、最大耐久和损耗值，按数组顺序写入 `BOOTS`、`LEGGINGS`、`CHESTPLATE`、`HELMET`。有最大耐久时，模型耐久值按 `max - damage` 计算；无最大耐久时使用 `1` 作为模型值。

`CbBridge.fillPotions(PotionStatusModel)` 已接入 `activePotionsMap`。方法先清空模型，遍历 Map 的 values，读取药水 ID、持续时间和等级；持续时间不大于零的效果跳过，等级按不小于零写入模型。药水名称使用源码中的 1.8.9 ID 映射表，`ambient` 当前固定写为 `false`。没有玩家、Map 字段、Map 对象或可用 Map 时直接返回。

因此，`CB_ARMOR_POTIONS.md` 中原先“静态证据不足、待运行时验证”的结论已被其文末运行时补充覆盖：上述对象链和成员已由 `-Daac.cbprobe=true` 的探针结果确认，两个填充方法也已经按该映射实现。文档仍只把进入世界后穿戴装备、施加药水并观察 HUD 变化列为运行画面核对项，不能把字段绑定本身当作 HUD 画面验证。

## 日志断言核对

以下断言与 `CB_UPDATE_GUIDE.md` 的检查条件一致。它们都是 CB/AAC 客户端进程的日志或游戏 stdout 条件；当前 CB 桥接文档没有把服务器端日志作为通过条件。

| 日志位置 | 应核对的事实 | 不能据此推出的事实 |
| --- | --- | --- |
| `agent.log`，冷启动 | 有 `agent start (premain)` 和目标 Minecraft 类的 `patched`；通常显示 `2 hook spec(s)` | 不能单凭 `patched` 证明 tick 或绘制回调持续运行 |
| `agent.log`，热 attach | 有 `agent start (hot-inject)`、`detected environment: CHEATBREAKER`、目标类 `patched` 和重转换记录。2026.11.0 的 JDK 热 attach 记录为 `retransformed 2 class(es)` | 过早 attach 时缺少目标类日志不能直接说明字段映射错误 |
| `aac.log` | 有 `root started: env=CHEATBREAKER ...`、`cb bridge installed: ...`，初始化后有 `cb overlay ready ...` | `cb bridge installed` 中的布尔值只表示句柄找到；`overlay ready` 只表示渲染器初始化 |
| `aac.log`，进入世界后 | 玩家和世界都非空时应有 `world joined at tick ...` | 主菜单没有 `world joined` 属于正常情况 |
| `aac.log`，开启探针 | 安装阶段可见 `cbprobe install`、`cbprobe post`；若当时没有玩家会见到 `cbprobe no player yet`；首次有玩家的 tick 应见 `cbprobe tick` 以及玩家对象链信息 | `cbprobe install/post` 不能代替首次有玩家 tick 的背包和药水探测 |
| 游戏 stdout | 比较同一次运行的至少两条 `[AAC] started=true ticks=... renders=...`，确认 `ticks` 和 `renders` 持续增长，`mc=` 为当前 Minecraft 类名 | 统计增长证明 hook 回调在运行，不单独证明 HUD 每个控件已经显示 |

`CbBridge` 已接入[准星目标读取](CB_TARGET_FIELDS.md)。无有效目标时，`hasTarget()` 返回 `false`，名称为空串，生命值为 `-1`，距离为 `0.0`。目标切换、实体列表内容和玩家分类仍待进世界核对。

## 文档来源

- [CB_UPDATE_GUIDE.md](CB_UPDATE_GUIDE.md)：启动、探针和日志核对条件。
- [CB_ARMOR_POTIONS.md](CB_ARMOR_POTIONS.md)：背包、盔甲、ItemStack、药水 Map 和 PotionEffect 的运行时确认。
- [CbBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java)：当前字段绑定、探针时机、`fillArmor()` 和 `fillPotions()` 的实际调用路径。
