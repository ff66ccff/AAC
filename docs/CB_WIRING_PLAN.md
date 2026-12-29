# CheatBreaker 1.8.9 接线计划

适用于 CB 2026.11.0。本文只记录当前源码和已登记实测结果；字段静态证据见 [CB_KEYBINDING.md](CB_KEYBINDING.md)、[CB_WORLD_ENTITIES.md](CB_WORLD_ENTITIES.md)、[CB_FIELDS_WORLD.md](CB_FIELDS_WORLD.md)，盔甲与药水对象链见 [CB_ARMOR_POTIONS.md](CB_ARMOR_POTIONS.md)。

## 已接入或已确认

| 项目 | 当前源码事实 | 状态 |
| --- | --- | --- |
| 基础桥接与按键 | bind() 读取玩家、世界、Screen、GameSettings、FPS、点击方法和 Entity 坐标；bindKeys() 读取攻击、使用、前进、跳跃和潜行字段；pressed() 读取 KeyBinding 的持续按住布尔字段。 | 已接入；实际按下/松开和改键仍需进世界复测。 |
| 实体列表 | ensureWorld() 优先从 World 继承链读取 IlIIIIIlIIlIllIIIIllIIIll（List<Entity>），失败时扫描带有 X 坐标字段的非空列表；espTargets() 遍历列表并排除本地玩家，坐标用实体位置字段，尺寸固定为 0.6/1.8，血量固定为 20.0。 | 字段接线已完成；列表内容和 HUD 显示仍待进世界验证。 |
| 盔甲与药水 | fillArmor() 先清空模型；有玩家时读取背包的护甲数组，按下标映射靴子、护腿、胸甲、头盔并计算剩余耐久。fillPotions() 先清空模型；有玩家时遍历药水 Map 的 values，读取 ID、持续时间和等级增量。 | 已实现。无玩家时保留空模型并安全返回；主菜单空数据安全，进世界 HUD 实际显示仍待验证。 |
| CB 准星目标 | currentTarget() 先要求玩家和世界存在，优先绑定 IlIIllIIlllIlllIllllllIlI 及结果对象的 IllIIlIlIlllIllIlIlllIlll；精确绑定失败时扫描非静态对象字段，最高优先级候选唯一才绑定。targetName()、targetHealth()、targetDistance() 和 hasTarget() 均复用当前目标。 | t-620 best-effort 实现已在源码中；需进世界用 -Daac.cbprobe=true 并分别瞄准空气、方块、实体验证。 |
| CB 聊天 hook | HookPlan.cheatbreakerChat1889() 声明 IlllIIIIlllIIIllllIIlIllI.IllIIIIllIIlIIIllIIllIlll(String)V 的 ENTRY hook，参数槽为 1；AacAgent.buildSpecs() 将该规格加入 CB 规格。 | agent 已插桩；2026-12-29 的 patched 记录见 [VERIFICATION_LOG.md](VERIFICATION_LOG.md)。实机聊天输入、命令拦截和普通聊天行为仍待验证。 |
| CB 热 attach | 2026-12-29 的 CB 热 attach 通过：agent 识别 CB、改写聊天类和 Minecraft 类，共重转换 2 个类；桥接和 overlay 初始化，采样中的 ticks、renders 持续增长。 | 已实测通过；HUD、ClickGUI 和进世界显示不在本次验证范围。详见 [VERIFICATION_LOG.md](VERIFICATION_LOG.md)。 |
| 动作接线 | tick() 在游戏世界且无 Screen 时调用 applySafeWalk()、applyHotbar()；启用 no_slow 且条件满足时调用 setSprinting(true)；启用 anti_afk 时可转向、挥手和跳跃。leftClick() 调 CB 左击并分发攻击，rightClick() 调 CB 右击并设置 4 tick 使用冷却。 | t-635 动作接线已在源码中。 |
| 模块数量 | 实测启动日志中的 root started 报告 modules=99；当前配置样本启用数为 enabled=7。 | 仅记录日志事实。 |

## 动作接线现状

- safe_walk：通过世界碰撞查询判断脚下是否有支撑；需要时按住潜行字段，条件消失或模块停用时释放自动按下状态。
- no_slow：当玩家未疾跑且模块判断需要保持疾跑时调用玩家的设置疾跑方法。
- auto_gap、auto_heal、throw_pot、auto_eat：applyHotbar() 扫描主背包前 9 个槽位，按物品注册 ID 识别金苹果、治疗药水、喷溅药水和食物；需要使用时切换槽位、调用右击，并在 CB 下一 tick 仍在使用时保持使用键。
- auto_weapon：同一 hotbar 扫描按武器注册 ID 分类，调用模块选择结果后切换槽位。
- anti_afk：按设置执行视角旋转、挥手和跳跃。
- leftClick()、rightClick()：分别调用 CB 的左击、右击方法；左击随后分发攻击事件，右击设置 nextUseTick = tickCount() + 4。
- CbBridge.chat(String) 当前为空实现；CB 聊天命令入口由 agent hook 处理，不能把两条路径混为同一接线。

## 仍需实机验证

| 项目 | 验证内容 |
| --- | --- |
| 准星目标 | 进入世界后用 -Daac.cbprobe=true 运行，并分别瞄准空气、方块、不同实体，核对 hasTarget()、名称、生命值、距离和目标切换；退出世界或回主菜单后核对空值回退。 |
| 实体列表与 ESP | 核对列表内容、实体出现/离开、坐标、距离、玩家分类以及固定尺寸和固定血量在 HUD 中的表现。 |
| 盔甲与药水 | 穿脱装备、施加和清除药水效果，核对 HUD 槽位、名称、耐久、等级和倒计时。 |
| 聊天 hook | 在 CB 游戏聊天栏输入本地命令和普通聊天，核对 hook 命中、命令处理、聊天包是否发送以及反馈显示。 |
| 动作 | 在世界中逐项复测 safe_walk、疾跑保持、消费品使用、武器切换、左击、右击和 anti_afk 的实际行为。 |

