# CheatBreaker 1.8.9 接线计划

本文覆盖 CB 2026.12.3 和兼容构建 2026.11.0。`CbNames` 按运行时 Minecraft 类名选表，`HookPlan` 保留两套 tick、游戏循环和聊天发送目标。新旧名称见[映射表](../mapping/1.8.9/cb_2026_12_3.tsv)。下列功能以源码为准，游戏行为需逐项手测。

[按键](CB_KEYBINDING.md)、[实体列表](CB_WORLD_ENTITIES.md)、[世界字段](CB_FIELDS_WORLD.md)和[盔甲与药水](CB_ARMOR_POTIONS.md)中的原始字节码与探针记录来自 2026.11.0。

## 总体状态

| 范围 | 当前事实 | 状态 |
| --- | --- | --- |
| 基础桥接与按键 | `bind()` 读取玩家、世界、Screen、GameSettings、FPS、点击方法和 Entity 坐标；`bindKeys()` 读取攻击、使用、前进、跳跃和潜行字段；`pressed()` 读取 KeyBinding 的持续按住布尔字段。 | 字段接线已实现；按键实际按下/松开、改键仍需进世界复测。 |
| 实体列表与 ESP 数据 | `ensureWorld()` 优先绑定 `CbNames.fieldEntityList`（`List<Entity>`），失败时扫描符合实体坐标特征的非空列表；`espTargets()` 排除本地玩家，使用实体坐标、固定 0.6/1.8 尺寸和固定 20.0 血量。 | 数据接线已实现；列表内容、按 `livingBaseClass` 推断的玩家分类和 HUD 表现仍待进世界核对。 |
| 盔甲与药水 HUD 数据 | `fillArmor()` 读取背包护甲数组并映射靴子、护腿、胸甲、头盔及剩余耐久；`fillPotions()` 遍历药水 Map 的 values，读取 ID、持续时间和等级增量。 | 数据读取已实现；游戏内显示仍待验证。 |
| 准星目标 | `currentTarget()` 要求玩家和世界存在，先按构建绑定 `fieldHitResult` 与结果对象的 `fieldEntityHit`，失败时扫描非静态对象字段，最高优先级候选唯一才绑定。目标名称、血量、距离及 `hasTarget()` 复用该目标。 | best-effort 读取已实现；需用 `-Daac.cbprobe=true` 进世界分别瞄准空气、方块和实体验证。 |
| 聊天 hook | `HookPlan.cheatbreakerChat1889()` 声明玩家发送方法 ENTRY hook，参数槽 1；`AacAgent.buildSpecs()` 加入 CB 聊天规格。`CbBridge.chat(String)` 为空实现。 | agent hook 已插桩；实机输入、命令处理、聊天发送及反馈仍待验证，不能以桥接空方法代替 hook 状态。 |
| [2026.12.3 重映射](CB_REMAP_2026_12_3.md) | 110 条映射（28 个类、82 个成员）已通过校验。离线脚本冷启动时桥接、Overlay 初始化成功，`ticks` 和 `renders` 递增。 | 已验证初始化。官方启动器及游戏内功能仍待回归。 |
| [2026.12.3 原生热注入](NATIVE_INJECTION.md) | Java 25 离线脚本进程已进入单人世界。JVMTI 日志记录两类重转换，桥接和 Overlay 完成初始化。 | 仅验证注入和初始化，未验收 HUD 画面和模块动作。 |
| 2026.11.0 JDK 热 attach | 2026-12-29 CB 热 attach 识别环境并改写聊天类、Minecraft 类，重转换 2 个类；桥接和 overlay 初始化，采样 ticks/renders 增长。 | attach 与运行循环实测通过；进世界后的 HUD、ClickGUI 实际绘制未在该次记录中验证。见 [VERIFICATION_LOG.md](VERIFICATION_LOG.md)。 |
| 模块数 | 实测启动日志报告 `modules=99`、`enabled=7`。 | 仅为注册/启用数量，不代表模块逐项行为已验证。 |

## 模块逐项接线

`CbBridge.tick()` 用 `inWorld()` 和当前界面判断是否允许动作。打开界面或离开世界后，`applySafeWalk` 和 `applyHotbar` 负责释放自动按住的按键。以下“已接”表示源码执行路径存在，不表示已完成 CB 游戏内行为实测。

| 模块 | 当前源码事实 | 状态 |
| --- | --- | --- |
| `auto_gap` | 扫描 hotbar 金苹果，调用 `shouldEat()` 后选槽并右击使用。 | 已接入执行路径。 |
| `auto_heal` | 扫描治疗药水/金苹果，按 mode 和 `shouldHeal()` 选择槽位并使用。 | 已接入执行路径。 |
| `throw_pot` | 扫描可投掷治疗药水，满足 `shouldThrow()` 后切槽并使用。 | 已接入执行路径。 |
| `auto_eat` | 扫描食物，依据饥饿值、数量和当前槽位调用 `shouldEat()`，再切槽使用。 | 已接入执行路径。 |
| `auto_item` | 获取 hotbar 物品名，按设置关键词找槽，并调用 `shouldUse()` 后切槽使用。 | 已接入执行路径。 |
| `throw_debuff` | 扫描带可识别负面效果的喷溅药水；结合准星目标、距离、生命值和效果状态判断，再切槽使用。 | 已接入执行路径；目标/效果运行时条件仍待实测。 |
| `auto_pearl` | 统计 hotbar 末影珍珠，并依据其他玩家距离、落地和潜行状态判断，再切槽使用。 | 已接入执行路径；世界内行为仍待实测。 |
| `auto_tool` | 调用 `selectTool()` 按当前选择结果切换 hotbar 槽位。 | 已接入执行路径；工具选择效果仍待实测。 |
| `auto_weapon` | 按物品 ID 分类 hotbar 武器，调用 `bestSlot()` / `shouldSwitch()` 后切换槽位。 | 已接入执行路径；切换效果仍待实测。 |
| `safe_walk` | 通过碰撞查询检查脚下支撑，必要时按住潜行字段；条件消失或停用时释放自动按下状态。 | 已接入执行路径；需进世界复测。 |
| `no_slow` | 条件满足且当前未疾跑时调用玩家设置疾跑方法。 | 已接入执行路径；需进世界复测。 |
| `anti_afk` | 按设置执行视角旋转、挥手和跳跃。 | 已接入执行路径；需进世界复测。 |
| `auto_armor` | `manageInventory()` 扫描主背包 36 格的护甲候选并调用 `shouldEquip()`；满足条件时调用 CB controller 的 `windowClick(windowId, slot, 0, 1, player)`，请求一次 mode 1（shift-click）窗口槽动作。要求反射成员绑定有效且当前 openContainer 与 playerContainer 是同一对象；每 tick 至多调用一次。 | 源码调用路径已接；实际点击是否成功装备、旧装备如何处理均待实机验证。 |
| `armor_switch` | 与 `auto_armor` 共用候选扫描和窗口点击路径，依据 `shouldSwitch()` 判断是否请求 mode 1 窗口槽点击；受相同玩家容器及反射绑定限制。 | 源码调用路径已接；实际切换结果待实机验证。 |
| `refill` | 模块会被读取并传入 `manageInventory()`，但方法没有调用 refill 决策/触发逻辑；且该方法在 `auto_armor` 与 `armor_switch` 都未启用时直接返回。 | 未接入自动补货；单独启用不会补货。 |
| 世界渲染和网络 | CB 已接入方块/实体/`worldRender` 与通用网络 Hook，并通过 174 行映射提供方块、物品、容器、投射物和计分板数据。 | Xray、Chams、Item/Storage ESP、Bed Plates、Hitboxes 和 Trajectories 等绘制路径已具备 CB 入口，实际画面与联机时序待进世界验证。 |

## 其他动作与目标/聊天边界

- `leftClick()` 调用 CB 左击方法，并分发攻击事件；`rightClick()` 调用 CB 右击方法并设置 `nextUseTick = tickCount() + 4`。
- `applyHotbar()` 在未启用或不可操作时释放自动使用状态；消费类按模块判断依次选择，成功后切槽并右击。实际输入和游戏效果仍待复测。
- 准星读取是 best-effort：精确字段绑定失败时只接受唯一的最高优先级候选；没有有效目标时返回空/默认值。`cbprobe` 输出字段与候选信息，不直接证明命中目标值。
- CB 聊天发送路径由 agent 的 `chatSend` hook 处理；`CbBridge.chat(String)` 与 `notify(String)` 当前为空/转调空方法，不构成 CB 聊天输出实现。
- 已登记 CB 热 attach 仅证明 agent 注入、类改写、桥接/overlay 初始化和 tick/render 统计增长；不证明模块动作、聊天端到端或实际 HUD 绘制通过。启动日志 `modules=99`、`enabled=7` 只是注册/启用数量，不代表逐项行为通过。

## 待实机确认清单

以下项目需在 CB 官方启动器启动的游戏中核对。离线脚本记录只供对照。

| 项目 | 验证内容 |
| --- | --- |
| 准星目标 | 带 `-Daac.cbprobe=true` 进世界，分别瞄准空气、方块、不同实体，核对 `hasTarget()`、名称、血量、距离、切换和无目标回退。 |
| 消耗与工具/武器 | 逐项启用 `auto_gap`、`auto_heal`、`throw_pot`、`auto_eat`、`auto_item`、`throw_debuff`、`auto_pearl`、`auto_tool`、`auto_weapon`，核对槽位选择、右击/切换及冷却。 |
| 盔甲库存动作 | 在没有打开 GUI 且当前容器为玩家自身容器时核对反射绑定、候选护甲和 controller mode 1 窗口槽调用的实际结果；验证每 tick 最多一次，以及打开其他容器时提前返回。源码发出调用不等于实机装备成功。 |
| refill | 当前源码没有调用 refill 决策逻辑；单独启用不会补货。实现接线后再验证阈值、槽位选择和点击行为。 |
| safe_walk、疾跑与 anti_afk | 在世界内逐项验证支撑判断、潜行释放、疾跑条件、视角旋转、挥手和跳跃。 |
| 盔甲与药水 | 穿脱装备、施加和清除药水效果，核对 HUD 槽位、名称、耐久、等级和倒计时。 |
| 聊天 hook | 输入本地命令和普通聊天，核对 hook 命中、命令处理、聊天包路径及反馈显示。 |
| xray/chams/packet | 已接入 CB 映射、Hook 与消费端；离线单测通过，实际画面/联机时序待进世界验证。 |
| HUD / ClickGUI | 热 attach 记录未验证进世界后的首帧和画面显示，需按实机画面确认。 |
