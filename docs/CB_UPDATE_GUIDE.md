# CheatBreaker 1.8.9 更新指南

## 何时需要更新

CheatBreaker 更新后，即使 Minecraft 仍是 1.8.9，类名、方法名和字段名也可能重新随机化。先确认当前补丁和构建号，再按本指南重新核对映射。本文命令从 E:\AAC 的 Windows CMD 执行；PowerShell 中把 %APPDATA%、%TEMP% 换成对应的 $env: 表达式。混淆名以 CB 1.8.9 build 2026.11.0 为当前对照，字段静态记录见 [CB_FINDINGS.md](CB_FINDINGS.md)。

## 1. 生成结构表并解包

~~~bat
python tools/cb_build_table.py --patch "%APPDATA%\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch" --out mapping/1.8.9
set "CB_DIR=%TEMP%\cb-1889-%RANDOM%"
python -m zipfile -e "%APPDATA%\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch" "%CB_DIR%"
~~~

[cb_build_table.py](../tools/cb_build_table.py) 只扫描补丁根目录中命中 KNOWN_CLASSES 的类。不要用旧的 cb_tick_candidates.tsv 或直接运行会覆盖映射的旧工具结果代替当前补丁核对。

## 2. 从入口反查类、方法和字段

使用 javap -c -p -cp <解包目录> <类> 查看入口和调用关系。当前 CB 对照如下：

| 项目 | 2026.11.0 对照 |
| --- | --- |
| Minecraft 类 | IlIIIlIlIllIllIllIIllIlIl |
| run() | IlllIIlIIlIIlIllIllllllII()V |
| runGameLoop() | IlIIlIIIllIIIlIlIllIIllIIlI()V |
| runTick() | IlIIlIllIlIIIlIlIlllllIlI()V |

从 runTick() 的连续 getfield 核对 GameSettings、KeyBinding、玩家、世界和 Screen；从左右键处理方法核对准星结果字段。按住状态读取 KeyBinding 的布尔字段，避免把键码或事件计数当作持续按键状态。实体位置字段、名称方法、世界实体列表、盔甲和药水对象链分别见 [CB_KEYBINDING.md](CB_KEYBINDING.md)、[CB_WORLD_ENTITIES.md](CB_WORLD_ENTITIES.md)、[CB_ARMOR_POTIONS.md](CB_ARMOR_POTIONS.md)。

## 3. 同步映射并重新构建

| 位置 | 更新内容 |
| --- | --- |
| [HookPlan.java](../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java) | 更新 CB Minecraft 类、tick、游戏循环和聊天发送入口。聊天入口是 IlllIIIIlllIIIllllIIlIllI.IllIIIIllIIlIIIllIIllIlll(String)V，参数槽为 1。 |
| [AacAgent.java](../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java) | 确认 buildSpecs() 同时加入 cheatbreaker1889() 和 cheatbreakerChat1889()。 |
| [CoreBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java) | 确认 CB Minecraft 类名判断仍选择 CbBridge。 |
| [CbBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) | 核对实体、玩家、设置、按键和动作字段；同步准星目标、世界实体列表、盔甲、药水及 hotbar 接线。 |
| [CB_WIRING_PLAN.md](CB_WIRING_PLAN.md) | 更新接入状态和待实机验证项。 |

当前仓库的模块注册日志为 modules=99；这只是启动日志中的数量，不能替代各模块行为验证。

构建 agent 和 launcher：

~~~bat
.\gradlew.bat :aac-agent:shadowJar :aac-launcher:jar
~~~

## 4. 分别验证冷启动和热 attach

### 冷启动

~~~bat
python tools/run_cb_1889.py --seconds 25 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar
~~~

核对 agent.log 中 agent start (premain)、CB 目标类的 patched，以及 aac.log 中 cb bridge installed、cb overlay ready 和启动统计。桥接行的 true 只表示字段或方法绑定成功。

### 热 attach

~~~bat
python tools/run_cb_1889.py --seconds 0
java -cp modules/aac-launcher/build/libs/aac-launcher-0.1.0-SNAPSHOT.jar dev.aac.launcher.AacLauncher attach 1234 --jar modules/aac-agent/build/libs/aac-agent.jar
~~~

2026-12-29 的 CB 1.8.9 build 2026.11.0 热 attach 已实测通过：agent 识别 CHEATBREAKER，对聊天类和 Minecraft 类执行 patched，重转换 2 个已加载类；CB 桥接和 overlay 初始化，采样中的 ticks 与 renders 持续增长。该次未验证进世界后的 HUD、ClickGUI 或聊天输入。完整命令和日志见 [VERIFICATION_LOG.md](VERIFICATION_LOG.md)。

## 5. 用 cbprobe 复核字段

给游戏 JVM 加 -Daac.cbprobe=true：

~~~bat
python tools/run_cb_1889.py --seconds 0 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar --jvm-arg=-Daac.cbprobe=true
~~~

主菜单阶段可能只有 cbprobe no player yet。进入世界后等待首次有玩家的 tick，再筛选 cbprobe。探针输出 Minecraft 字段、非空对象类型、玩家字段以及背包数组和药水 Map 的大小；它不输出准星候选字段当前值，也不直接证明命中状态。

~~~bat
findstr /C:"cbprobe" "%USERPROFILE%\.aac\logs\aac.log"
~~~

目标验证需要分别瞄准空气、方块和实体，核对 hasTarget()、targetName()、targetHealth() 和 targetDistance()。盔甲与药水验证需要在世界中穿脱装备、施加和清除效果。具体接线见 [CB_TARGET_FIELDS.md](CB_TARGET_FIELDS.md) 和 [CB_ARMOR_POTIONS.md](CB_ARMOR_POTIONS.md)。

## 6. 动作接线核对

当前 CbBridge.tick() 在世界中且没有 Screen 时执行：

- safe_walk 的支撑碰撞查询和自动潜行。
- no_slow 条件满足时的疾跑保持。
- auto_gap、auto_heal、throw_pot、auto_eat 的物品扫描、槽位切换和右击使用。
- auto_weapon 的 hotbar 武器分类和槽位切换。
- anti_afk 的视角旋转、挥手和跳跃。

leftClick() 调用 CB 左击并分发攻击事件；rightClick() 调用 CB 右击并设置 4 tick 使用冷却。进入本地世界后逐项按下、释放相关按键，并核对动作是否按当前模块条件执行。

## 7. 聊天 hook 核对

HookPlan.cheatbreakerChat1889() 和 AacAgent.buildSpecs() 已完成源码接线。2026-12-29 的 agent 日志已有 patched IlllIIIIlllIIIllllIIlIllI (1 hook spec(s))；这只证明 agent 已插桩。还要在 CB 游戏聊天栏实机输入本地命令和普通聊天，核对 hook 命中、命令处理、聊天包发送和反馈显示。详见 [CB_CHAT_HOOK.md](CB_CHAT_HOOK.md)。

## 常见问题

| 现象 | 排查方法 |
| --- | --- |
| patched 存在但没有 cb bridge installed | 先看 ticks 是否增长，再检查 CB Minecraft 类名判断和 CbBridge.install() 异常。 |
| 已进入世界却没有 world joined | 检查玩家和世界字段取值；inWorld() 要求玩家和世界同时非空。 |
| keys=false/false 或按键无响应 | 核对 GameSettings、KeyBinding、按住字段和当前键码；改键后要在游戏中复测。 |
| pos=false、yaw=false 或读数为零 | 核对 Entity 父类和坐标、视角字段，分别验证 X、Y、Z、yaw 和 pitch。 |
| 目标字段候选不唯一 | 保持无目标返回，进入世界用 cbprobe 和实际瞄准状态核对；不要按字段顺序猜测。 |


