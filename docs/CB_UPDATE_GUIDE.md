# CheatBreaker 1.8.9 更新指南

## 何时需要更新

CheatBreaker 更新后，即使 Minecraft 仍是 1.8.9，类名、方法名和字段名也可能重新随机化。先确认当前补丁和构建号，再按本指南重新核对映射。本文命令从 E:\AAC 的 Windows CMD 执行；PowerShell 中把 %APPDATA%、%TEMP% 换成对应的 $env: 表达式。当前对照构建为 2026.12.3，2026.11.0 仅作兼容性对照，字段静态记录见 [CB_FINDINGS.md](CB_FINDINGS.md)。

## 2026.12.3 更新（当前构建）

2026-12-29 CB 启动器下载的新构建把全部混淆名重新随机化。现在的映射与工具：

- 名表：`mapping/1.8.9/cb_2026_12_3.tsv`（110 行：28 类 + 82 成员；列为 `role kind old_owner old_name old_desc new_owner new_name new_desc confidence note`）。
- 代码：`dev.aac.game.CbNames` 同时保存 `V_2026_11_0` 与 `V_2026_12_3`，`CbBridge`/`OverlayRenderer` 按 Minecraft 类名（`IlIIIlIlIllIllIllIIllIlIl` / `IllllIIIIIlIllllIIIlIlIll`）自动选择；`HookPlan.cheatbreaker1889()`/`cheatbreakerChat1889()` 同时包含两套 hook 目标；`cb_names.tsv` 更新为 2026.12.3 的 Minecraft/EntityRenderer。
- 核对命令：`python tools\verify_cb_mapping.py`（逐行核对旧/新补丁类文件、`CbNames` 数组、`HookPlan` 常量、`cb_names.tsv`；旧类目录缺省为 `E:\personal\Temp\opencode\cb_patch`，可用 `CB_OLD_DIR`/`CB_NEW_DIR` 覆盖；已接入 `check_all.py`）。
- 过程记录与验证：见 [CB_REMAP_2026_12_3.md](CB_REMAP_2026_12_3.md)。
- 下一节及之后的 2026.11.0 类名表格仅作历史对照；新构建请以 `CbNames.V_2026_12_3` 和映射表为准。

## 1. 生成结构表并解包

~~~bat
python tools/cb_build_table.py --patch "%APPDATA%\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch" --out mapping/1.8.9
set "CB_DIR=%TEMP%\cb-1889-%RANDOM%"
python -m zipfile -e "%APPDATA%\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch" "%CB_DIR%"
~~~

[cb_build_table.py](../tools/cb_build_table.py) 只扫描补丁根目录中命中 KNOWN_CLASSES 的类。不要用旧的 cb_tick_candidates.tsv 或直接运行会覆盖映射的旧工具结果代替当前补丁核对。

## 2. 从入口反查类、方法和字段

使用 javap -c -p -cp <解包目录> <类> 查看入口和调用关系。下表保留 2026.11.0 的历史名称。

| 项目 | 2026.11.0 对照 |
| --- | --- |
| Minecraft 类 | IlIIIlIlIllIllIllIIllIlIl |
| run() | IlllIIlIIlIIlIllIllllllII()V |
| runGameLoop() | IlIIlIIIllIIIlIllIIllIIlI()V |
| runTick() | IlIIlIllIlIIIlIlIlllllIlI()V |

从 runTick() 的连续 getfield 核对 GameSettings、KeyBinding、玩家、世界和 Screen；从左右键处理方法核对准星结果字段。按住状态读取 KeyBinding 的布尔字段，避免把键码或事件计数当作持续按键状态。实体位置字段、名称方法、世界实体列表、盔甲和药水对象链分别见 [CB_KEYBINDING.md](CB_KEYBINDING.md)、[CB_WORLD_ENTITIES.md](CB_WORLD_ENTITIES.md)、[CB_ARMOR_POTIONS.md](CB_ARMOR_POTIONS.md)。

## 3. 同步映射并重新构建

| 位置 | 更新内容 |
| --- | --- |
| [HookPlan.java](../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java) | 更新 CB Minecraft 类、tick、游戏循环和聊天发送入口。按映射表的 `sendChatMessage` 行区分两个构建，字符串参数槽均为 1。 |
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

[2026.12.3 离线冷启动](CB_REMAP_2026_12_3.md)与[原生热注入](NATIVE_INJECTION.md)已有记录。下文 JDK Attach API 的历史结果来自 2026.11.0。CB 官方启动器路径和进世界功能仍待回归。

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

2026-12-29 20:15–20:16（UTC+8）的 CB 1.8.9 build 2026.11.0 热 attach 已实测通过：在未带 `-javaagent` 启动的进程上 attach，agent 识别 CHEATBREAKER，改写聊天类和 Minecraft 类并重转换 2 个已加载类；CB 桥接、overlay 初始化，三次采样的 ticks 从 92 增至 289、renders 从 435 增至 1335。该次未验证进世界后的 HUD/ClickGUI 实际绘制、模块动作或聊天输入。启动日志报告 `modules=99 enabled=7`，数量不代表逐项行为通过。完整命令和日志见 [VERIFICATION_LOG.md](VERIFICATION_LOG.md)。

## 5. 用 cbprobe 复核字段

给游戏 JVM 加 -Daac.cbprobe=true：

~~~bat
python tools/run_cb_1889.py --seconds 0 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar --jvm-arg=-Daac.cbprobe=true
~~~

主菜单阶段可能只有 `cbprobe no player yet`。进入世界后等待首次有玩家的 tick，再筛选 cbprobe。探针输出 Minecraft 字段、非空对象类型、玩家字段以及背包数组和药水 Map 的大小；它不输出准星候选字段当前值，也不直接证明命中状态。准星读取为 best-effort：精确字段失败时只接受唯一的最高优先级候选。

~~~bat
findstr /C:"cbprobe" "%USERPROFILE%\.aac\logs\aac.log"
~~~

确认清单：分别瞄准空气、方块和不同实体，核对 `hasTarget()`、`targetName()`、`targetHealth()`、`targetDistance()`、目标切换及回菜单后的空值回退；穿脱装备、施加/清除药水效果并核对 HUD；逐项验证消耗、工具、武器、safe_walk、疾跑和 anti_afk。当前 `auto_armor`/`armor_switch` 路径在模块判定通过且反射绑定有效时，调用 CB controller 的 `windowClick(windowId, slot, 0, 1, player)`，请求一次 mode 1 窗口槽点击；每 tick 至多一次，并且只在当前打开容器就是玩家自身容器时继续。需实机核对点击结果、装备/切换效果，以及其他容器打开时是否按源码限制提前返回。`refill` 虽被读取并传入 `manageInventory()`，但没有补货决策调用，单独启用也不会自动补货。CB 的 xray、chams、packet hook 当前未接。具体准星接线见 [CB_TARGET_FIELDS.md](CB_TARGET_FIELDS.md)，模块状态见 [CB_WIRING_PLAN.md](CB_WIRING_PLAN.md)，盔甲与药水字段见 [CB_ARMOR_POTIONS.md](CB_ARMOR_POTIONS.md)。

## 6. 动作接线核对

当前 `CbBridge.tick()` 在世界中且没有 Screen 时执行：

- `safe_walk`：支撑碰撞查询和自动潜行。
- `no_slow`：条件满足时调用疾跑设置。
- `auto_gap`、`auto_heal`、`throw_pot`、`auto_eat`、`auto_item`、`throw_debuff`、`auto_pearl`：扫描 hotbar 并按模块条件切槽右击使用。
- `auto_tool`：调用工具选择逻辑后切换 hotbar 槽。
- `auto_weapon`：分类 hotbar 武器并按选择结果切槽。
- `anti_afk`：按设置旋转视角、挥手和跳跃。
- `auto_armor`、`armor_switch`：`manageInventory()` 在玩家自身容器打开且反射绑定有效时扫描候选护甲，按模块条件调用 CB controller `windowClick(windowId, slot, 0, 1, player)` 请求 mode 1（shift-click）动作；每 tick 至多一次。源码调用已接，实际装备/切换结果尚未验证。其他容器打开时该路径提前返回。
- `refill`：虽被读取并传入 `manageInventory()`，当前没有调用 refill 决策逻辑；该方法要求 `auto_armor` 或 `armor_switch` 至少启用其一，单独启用 refill 不会补货。
- `xray`、`chams` 和 packet hook：CB 当前未接对应 hook。

`leftClick()` 调用 CB 左击并分发攻击事件；`rightClick()` 调用 CB 右击并设置 4 tick 使用冷却。以上是源码接线状态，不等于各模块已实机验证。进入本地世界后逐项核对触发条件、按键释放、槽位选择和动作效果。整体状态见 [CB_WIRING_PLAN.md](CB_WIRING_PLAN.md)。

## 7. 聊天 hook 核对

HookPlan.cheatbreakerChat1889() 和 AacAgent.buildSpecs() 已完成源码接线。2026-12-29 的 2026.11.0 冷启动与热 attach 日志均有聊天类 `patched ... (1 hook spec(s))`；热 attach 还记录 Minecraft 类 patched、`retransformed 2 class(es)`、桥接/overlay ready 及增长中的 ticks/renders。这只证明 agent 已插桩和运行初始化，不证明聊天端到端。还要在 CB 游戏聊天栏实机输入本地命令和普通聊天，核对 hook 命中、命令处理、聊天包发送和反馈显示。`CbBridge.chat(String)` 当前为空实现。详见 [CB_CHAT_HOOK.md](CB_CHAT_HOOK.md) 与 [VERIFICATION_LOG.md](VERIFICATION_LOG.md)。

## 常见问题

| 现象 | 排查方法 |
| --- | --- |
| patched 存在但没有 cb bridge installed | 先看 ticks 是否增长，再检查 CB Minecraft 类名判断和 CbBridge.install() 异常。 |
| 已进入世界却没有 world joined | 检查玩家和世界字段取值；inWorld() 要求玩家和世界同时非空。 |
| keys=false/false 或按键无响应 | 核对 GameSettings、KeyBinding、按住字段和当前键码；改键后要在游戏中复测。 |
| pos=false、yaw=false 或读数为零 | 核对 Entity 父类和坐标、视角字段，分别验证 X、Y、Z、yaw 和 pitch。 |
| 目标字段候选不唯一 | 保持无目标返回，进入世界用 cbprobe 和实际瞄准状态核对；不要按字段顺序猜测。 |


