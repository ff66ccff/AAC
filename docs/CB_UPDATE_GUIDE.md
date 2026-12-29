# CheatBreaker 1.8.9 更新指南

## 何时需要更新

- CheatBreaker（CB）更新后，即使 Minecraft 仍是 1.8.9，类名、方法名和字段名也可能重新随机化。先确认本机使用的补丁，再核对映射。
- CB 启动并开始计时后，若本次运行的 `aac.log` 没有 `cb bridge installed`，或进入本地世界后仍没有 `world joined`，先按第 4 节检查日志。停在主菜单时没有 `world joined` 属于正常现象。

下文命令从 `E:\AAC` 的 **Windows CMD** 执行。PowerShell 中把 `%APPDATA%`、`%TEMP%` 分别换成 `$env:APPDATA`、`$env:TEMP`。混淆名以 CB 1.8.9 构建 `2026.11.0` 为对照，参见[桥接字段与探针结论](CB_FINDINGS.md)。每次更新都要用当前补丁重新核对。

## 1. 生成结构表并解包

先用 CB 启动器下载完整的 1.8.9 版本。记录构建号和补丁哈希，给本次解包选一个空目录，避免混入旧版 class 文件。

```bat
python tools/cb_build_table.py --patch "%APPDATA%\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch" --out mapping/1.8.9
set "CB_DIR=%TEMP%\cb-1889-%RANDOM%"
python -m zipfile -e "%APPDATA%\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch" "%CB_DIR%"
```

[cb_build_table.py](../tools/cb_build_table.py) 只扫描补丁根目录中命中 `KNOWN_CLASSES` 的类。`cb_classes.tsv` 列出字段数、方法数和按字节码长度排序的前四个非静态 `()V` 方法。只匹配到 `Start` 或只剩表头时，继续手工定位。

**该脚本不会生成 `cb_names.tsv`。** 它还按旧工具类 `IllIlIIllIIIlllIlIlIlIlll` 筛选 `cb_tick_candidates.tsv`，未命中时旧文件可能保留。不要据此选定 tick 方法。[cb_map.py](../tools/cb_map.py) 的 `KNOWN` 也把该工具类列为 Minecraft，即使补丁中没有此类仍会写出该行。直接运行它会覆盖已校正的映射。

## 2. 从入口反查类、方法和字段

使用能读取当前补丁的 JDK，命令格式为 `javap -c -p -cp <解包目录> <类>`。类名不带 `.class`。先查看入口，再把示例最后一行的旧类名换成新补丁中找到的类名。

```bat
javap -c -p -cp "%CB_DIR%" Start
javap -c -p -cp "%CB_DIR%" net.minecraft.client.main.Main
javap -c -p -cp "%CB_DIR%" IlIIIlIlIllIllIllIIllIlIl
```

### 区分 run、runGameLoop 和 runTick

| 从哪里查 | 字节码中的判断依据 | 2026.11.0 对照 |
| --- | --- | --- |
| `Main.main` | 找 `new`、构造调用和随后在该对象上调用的 `run()V`。用同类型静态单例字段交叉核对 Minecraft 类 | `IlIIIlIlIllIllIllIIllIlIl` |
| `Minecraft.run` | 从主循环的回跳指令往前找每帧调用的实例方法 | `run` 本身为 `IlllIIlIIlIIlIllIllllllII()V` |
| `runGameLoop` | 每帧进入一次，更新计时器，按 `timer.elapsedTicks` 控制内部循环 | `IlIIlIIIllIIIlIllIIllIIlI()V` |
| `runTick` | 内部循环每次迭代调用一次，正常约 20 次/秒，一帧可能调用零次或多次 | `IlIIlIllIlIIIlIlIlllllIlI()V` |

两个 hook 的目标都是无参、返回 `void` 的实例方法。沿调用关系确认它们各自的位置，方法长度只能用于缩小范围。复制混淆名时注意大写 `I` 和小写 `l`。

### 定位 GameSettings、KeyBinding 和实体字段

1. 在 `runTick` 中跟踪连续的 `getfield`，记录 Minecraft 上的设置字段、设置对象上被读取的按键字段，以及后续检查按键状态的调用。必要时用 `javap -p -s` 核对字段描述符。
2. 从 GameSettings 构造器的 `putfield` 找到各个 KeyBinding。回到 `runTick`，根据左右键调用区分攻击和使用，再从移动输入方法定位前进和跳跃。详见[四个动作的访问路径](CB_KEYBINDING.md)。
3. 在 KeyBinding 中区分按住状态（`boolean`）、键码和待处理的按键次数（均为 `int`）。`pressed()` 只读按住状态。核对改键行为时，以动作字段为准，避免调用会消耗按键次数的方法。
4. 从 Minecraft 的玩家、世界和当前界面字段核对各自类型。从玩家类沿 `extends` 逐级查看父类，结合位置更新和视角读写区分三个坐标（`double`）与 yaw、pitch（`float`）。同类型字段很多，需核对具体用途和声明类。

## 3. 同步映射并重新构建

| 位置 | 更新内容 |
| --- | --- |
| [HookPlan.java](../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java) | 将 `CB_MC_CLASS`、`CB_MC_RUN_TICK`、`CB_MC_RUN_GAME_LOOP` 分别设为 Minecraft 类名、tick 方法名和每帧方法名。方法常量只填名称，`cheatbreaker1889()` 单独指定 `()V`。同步检查 `detectEnvironment()` 中的类名字面量。 |
| [CoreBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java) | `install()` 按 Minecraft 实例的类名选择 `CbBridge`。同步更新这里的判断，否则 tick 可能正常增长却进入 `VanillaBridge`。 |
| [CbBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) | 核对 `CB_MC`、`CB_ENTITY`、`CB_PLAYER`、`CB_SETTINGS`、`CB_KEYBIND`。按第 5 节清单更新 `bind()`、`bindKeys()`、`ensureWorld()`、`fillArmor()` 和 `fillPotions()`。位置 X 的名称也用于实体列表回退查找，药水 Map 的名称还要同步到 `probeFields()`。 |
| [cb_names.tsv](../mapping/1.8.9/cb_names.tsv) | 更新表头的构建号和哈希，逐行核实 Minecraft、EntityRenderer。每行三列为 `C`、MCP 内部类名、CB 类名，用实际 Tab 分隔，省略 `.class`。成员名保留在 Java 代码中。 |

用完整 JDK 21 构建。映射作为资源打包，修改后要重新生成 agent 和热 attach 用的 launcher。

```bat
.\gradlew.bat :aac-agent:shadowJar :aac-launcher:jar
```

## 4. 分别验证冷启动和热 attach

[run_cb_1889.py](../tools/run_cb_1889.py) 默认使用 `D:\Minecraft\.minecraft`。若本机目录不同，给两条启动命令都加上 `--game-dir "已有的游戏目录"`。游戏 stdout 和 stderr 默认合并写入 `%TEMP%\cb_run.out`，下次启动会覆盖它。每次测试后先检查该文件，或用 `--log` 指定不同文件。

### 冷启动

```bat
python tools/run_cb_1889.py --seconds 25 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar
```

脚本到 25 秒会强制结束游戏。先看主菜单下的 tick 和渲染统计。验证进出世界时把 `--seconds 25` 换成 `--seconds 0`，进入本地测试世界后正常保存退出。

### 热 attach

另起一个不带 `-javaagent` 的游戏进程。第一条命令打印 `pid=...` 后返回，游戏继续运行。等主菜单出现，再把第二条命令中的 `1234` 替换为本次游戏 JVM 的 PID。若项目版本有变，按构建产物调整 launcher 文件名。

```bat
python tools/run_cb_1889.py --seconds 0
java -cp modules/aac-launcher/build/libs/aac-launcher-0.1.0-SNAPSHOT.jar dev.aac.launcher.AacLauncher attach 1234 --jar modules/aac-agent/build/libs/aac-agent.jar
```

### 按本次运行的时间核对日志

| 日志 | 通过条件 |
| --- | --- |
| `~/.aac/logs/agent.log` 冷启动 | `agent start (premain)` 后有 `patched <新 Minecraft 类名>`，通常显示 `2 hook spec(s)`。此时环境探测可能早于 CB 类加载，首次加载目标类也无需 `retransformed`。 |
| `~/.aac/logs/agent.log` 热 attach | 主菜单加载完成后应看到 `agent start (hot-inject)`、`detected environment: CHEATBREAKER`、目标类 `patched` 和 `retransformed 1 class(es)`。若附加过早，等目标类加载再看 `patched`，另开进程复测主菜单附加。 |
| `~/.aac/logs/aac.log` | 核对核心启动、桥接绑定和渲染初始化。进入本地世界后查 `world joined at tick ...`，退出世界后查 `world left at tick ...`。 |
| 游戏 stdout | 比较同一次运行的至少两条 `[AAC] started=true ticks=... renders=...`，确认 `ticks` 和 `renders` 都在增长，完整统计行的 `mc=` 对应新类名。 |

Windows 上 `~` 通常对应 `%USERPROFILE%`。若设置了 `-Daac.home`，改查该目录下的 `logs`。日志会追加写入，按本次启动时间筛选。冷启动和热 attach 分开核对，launcher 的 `(ok)` 只能说明附加操作成功。

### 对照实测记录

[验证日志](VERIFICATION_LOG.md) 中 2026-12-29 17:58 的 CB 2026.11.0 冷启动摘录如下。前三行来自 `aac.log`，最后一行来自游戏标准输出。

```text
root started: env=CHEATBREAKER version=1.8.9 profile=default modules=99 enabled=7
cb bridge installed: player=true world=true screen=true click=true pos=true yaw=true keys=true/true health=true hurt=true fps=true
cb overlay ready (font=CB FontRenderer, custom ortho)
[AAC] started=true ticks=141 renders=674 overlays=0 guiInputs=0 avgTickMs=53.43
```

- **启动与绑定**　核对环境 `CHEATBREAKER`、版本 `1.8.9` 和注册模块数 `99`。`enabled=7` 是当次配置的启用数。桥接行的 `true` 只表示找到了对应字段或方法，具体覆盖范围见第 5 节。
- **回调与画面**　`141` 和 `674` 是一次采样的 tick 和渲染回调次数，复测时只比较增长趋势。`cb overlay ready` 表示渲染器已初始化。进世界查看 HUD，再打开 ClickGUI，分别查 `hud drawn first time` 和 `clickgui drawn first time` 并对照画面。上述摘录无法证明世界中的 3D 绘制或各个 HUD 控件已通过验证。

## 5. 用 cbprobe 复核字段

将 `-Daac.cbprobe=true` 加到**游戏 JVM** 的启动参数。冷启动可直接运行下面的命令。热 attach 时，在第 4 节启动游戏的 Python 命令后追加 `--jvm-arg=-Daac.cbprobe=true`，再按原步骤附加。

```bat
python tools/run_cb_1889.py --seconds 0 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar --jvm-arg=-Daac.cbprobe=true
```

先停在主菜单，再进入本地世界。用以下命令筛选默认路径下的 `aac.log`。若日志已轮转，也检查同目录的 `aac.log.1`。

```bat
findstr /C:"cbprobe" "%USERPROFILE%\.aac\logs\aac.log"
```

PowerShell 可用 `Select-String -Path "$env:USERPROFILE\.aac\logs\aac.log" -Pattern 'cbprobe'`。复核完毕后移除该参数。

### 什么时候会调用探针

| 阶段 | `CbBridge` 中的调用时机 | 如何判断 |
| --- | --- | --- |
| `cbprobe install mc=...` | `install()` 中的 `bind()` 完成后，创建渲染器之前 | [RootState.start()](../modules/aac-core/src/main/java/dev/aac/core/RootState.java) 才设置日志文件。[AacLog](../modules/aac-core/src/main/java/dev/aac/core/AacLog.java) 在文件未设置时跳过写入，因此首次启动可能看不到这一轮。 |
| `cbprobe post mc=...` | `RootState.get().start()` 返回后，记录 `cb bridge installed` 之前 | 若还在主菜单，通常会看到 `cbprobe no player yet`。若已有玩家，这一轮也会列出玩家字段。 |
| `cbprobe tick mc=...` | 开启探针后首次满足 `!probedInTick && player() != null` 的客户端 tick，在 `RootState.get().tick()` 之前 | 调用前就将 `probedInTick` 设为 `true`。安装阶段不消耗这次机会。同一桥接实例只执行一轮 tick 探测，切换世界不会重置。 |

只看探针输出时可用 `findstr /C:"cbprobe"`（PowerShell 用 `Select-String -Pattern 'cbprobe'`）过滤。预期在进入世界且首次有玩家的 tick 看到 `cbprobe tick mc=...`、Minecraft 字段 `cbprobe mc ...`，以及当前非空对象的 `cbprobe mcv ...`；对象含声明类型为 `CB_ENTITY` 的字段时还会有 `cbprobe mcv-entityfield ...`。这些行是字段位置和类型候选，不包含候选字段当前值，也不证明它就是准星结果。主菜单可能只有 `cbprobe no player yet`，空字段不会产生 `mcv` 行。探针的 tick 轮次每个桥接实例只执行一次。

有玩家时，从 `cbprobe player class=` 开始看。`cbprobe pf` 列出玩家及父类字段，`cbprobe childf` 列出子对象中的数组和集合等字段。核对背包数组看 `len=`，核对药水 Map 大小看 `pf` 的 `size=`。`cbprobe map field holder=... type=... value=...` 单独给出药水 Map 的声明类、声明类型和实际类型或 `null`。探针不会调用装备或药水的 getter。

### 字段与方法清单（2026.11.0）

同一个混淆名可能出现在不同类上，也可能同时用作字段名和方法名。核对时一起看所属类、名称和签名。

| 对象 | 字段或方法 | 核对要点 |
| --- | --- | --- |
| Minecraft `IlIIIlIlIllIllIllIIllIlIl` | 玩家 `IlllllIIlIIIlllIIIllIIIII`、世界 `IllIIIIIIllllIlIIIIIllIIl`、界面 `IllIIlIIllIIlIlIIllIlIIll` | `player`、`world`、`screen` 分别对应这三个字段。界面类型为 `IlIIIllIlIIIlIIIlIIIlllIl`。`inWorld()` 要求玩家和世界同时非空。 |
| Minecraft 设置与 FPS | 设置 `IlIIIllIIIlllIllIlIIIIlIl`、帧率 `IlIllIIlllllIlIlIlIllIlll` | `fps` 只检查帧率字段。用 `mcv` 核对设置对象的运行时类。 |
| Minecraft 点击方法 | 左击 `IlllllIIlIIIlllIIIllIIIII()V`、右击 `IlllIlIIIlIIllIIllIllIllI()V` | `click` 只检查左击方法。 |
| Minecraft 准星目标 | 准星结果 `IlIIllIIlllIlllIllllllIlI`（`IlIIIIIlllllIIIIIllIIIllI`）；其中 Entity 字段 `IllIIlIlIlllIllIlIlllIlll` | `CbBridge` 先按精确名称和类型绑定；失败时 best-effort 扫描对象字段，候选唯一才绑定，歧义则无目标。进入世界后分别对准空气、方块和实体，核对 `hasTarget()`、`targetName()`、`targetHealth()` 与 `targetDistance()`，并检查切换目标/离开世界后不残留；探针候选日志本身不能代替值变化核对。详见[准星目标字段分析](CB_TARGET_FIELDS.md)。 |
| CB 聊天发送 hook | owner `IlllIIIIlllIIIllllIIlIllI`，method `IllIIIIllIIlIIIllIIllIlll`，descriptor `(Ljava/lang/String;)V` | `HookPlan.cheatbreakerChat1889()` 设为 `ENTRY`、`chatSend`，参数槽为 1；`AacAgent.buildSpecs()` 将该 target 加入 CB 规格。更新后确认 agent 日志中该 owner 被 patched，随后在游戏内分别发送本地命令和普通聊天核对拦截/放行。详见[聊天发送 hook 调查](CB_CHAT_HOOK.md)。 |
| GameSettings `IllIlIlIlIllIlllIIIlIlIll` | 攻击 `IlIIIlIlIIlllIllIlIIIIllI`、使用 `IlIIIllIIIllIlllIlIIIIIlI`、前进 `IlIllIIIllIIlIIllIllIIIIl`、跳跃 `IlIIlllIIIllIlIIIllIIIlII` | `bindKeys()` 按字段名查找四个动作。`keys=true/true` 依次只表示找到攻击和前进字段。 |
| KeyBinding `IlIlIIlllIlIIllIlIllIIlII` | 按住状态 `IllllIIlIIIlllllIIIlIlIlI`（`boolean`）、当前键码 `IlIIIlIllIlIlIlIlIIIIIIll()I` | 只有找不到跳跃字段时才调用 `bindMovementKeys()`，尝试按 17、57 补齐缺失的前进、跳跃字段。 |
| Entity `IllIllIIllllIllIIlIllllIl` | X `IlIIIlIlIIlllIllIlIIIIllI`、Y `IlllllIIllIIllIIIIIllIIIl`、Z `IllllIlIlIIlIIlIlllIIIIIl`（`double`），yaw `IlIlIIIIlIIIIIllllIlIIIII`、pitch `IlIIIlllIIlllIllllIIllIlI`（`float`） | `pos` 和 `yaw` 只检查 X 和 yaw。移动并转动视角，逐项核对五个读数。 |
| Entity 状态与名称 | 疾跑 `IlIIlIllIllllIlIIIIlIllIl`、设置疾跑 `IlIIIllIlIlIlllIlIlIIllII(boolean)`、显示名 `f_()` | 设置疾跑时优先调用方法，缺失时写字段。`espTargets()` 用 `f_()` 读取名称。 |
| 本地玩家 `IlIIIlIlIIlllIIlIlllIlIlI`，父类链中的 `CB_PLAYER` 为 `IllIIllIlIllllllllIlIlIlI` | 生命值 `IlIlIlIllIlIlllIllIIIlIlI()`、受伤计时 `IllllIIIlIIIlIllIIIIIllIl`、`fHealthData` 对应 `IllIlllIIIIIlIIlIIIIlIlIl` | `health` 检查生命值方法，`hurt` 检查受伤计时字段。`playerHealth()` 不读 `fHealthData`，有玩家但取值失败时返回 `20`。 |
| WorldClient `IlIIIIllIIllIlIllllIlllll` → World `IlIlIIIIIlIllIIlllIIIIlll` | 父类的 `IlIIIIIlIIlIllIIIIllIIIll`（`List<Entity>`） | `ensureWorld()` 优先按名查找，失败时查找首项有 X 坐标字段的非空列表。`world=true` 只覆盖 Minecraft 的世界字段。 |

进入本地世界后，逐一按下、释放四个动作键，再交换前进与跳跃的键位复测。测试结束后恢复原键位。

根据[世界实体集合分析](CB_WORLD_ENTITIES.md)，World 父类中的列表最可能包含全部已登记实体，尚无证据表明它是 tick 专用列表。列表内容和坐标仍待实测。观察实体出现、移动和离开时 `espTargets()` 返回的名称、坐标、距离及玩家分类。该方法跳过本地玩家，给每个目标填入固定生命值 `20.0`。

### 护甲和药水

[护甲与药水的运行时实测补充](CB_ARMOR_POTIONS.md) 已确认对象链。`fillArmor()` 和 `fillPotions()` 都已接入，收到非空模型后先清空，缺少玩家时直接返回。进世界后的 HUD 显示仍需单独验证。

| 对象 | 字段或方法 | 读取方式 |
| --- | --- | --- |
| 玩家 → InventoryPlayer `IllIIIlIIlIlllllIlIllIIlI` | 背包 `IlIIllIlllIlIlIIIIIIllIIl`、主背包 `IlIIllIIIIlIlIllIlIIlIlll`、护甲 `IlIIIIlIIlIlIlIllllIlIllI` | 用 `pf` 确认背包类型，用 `childf` 区分主背包 `ItemStack[36]` 和护甲 `ItemStack[4]`。`fillArmor()` 只读护甲数组，跳过空槽。 |
| ItemStack `IllllIIlIlIIIIIIIIIIIIIlI` | 显示名 `IlIlIllllIIIllIlIIlIllI()`、最大耐久 `IlIIllIIIIlIlIllIlIIlIlll()`、损耗 `IlIlIlIIlIIllIIIlllIIlIII()` | 下标 0–3 依次为靴子、护腿、胸甲、头盔。剩余耐久取 `max(0, 最大耐久 - 损耗)`。最大耐久不大于零时填 `1/1`。 |
| `CB_PLAYER` → `activePotionsMap` | `IlIIIllIIIIIIIIllIIllIllI`（`Map<Integer, PotionEffect>`） | `fillPotions()` 遍历 `values()`，跳过空值。空 Map 不产生效果条目。 |
| PotionEffect `IlllIllIIlIlIllIIIlIIllIl` | ID `IlIIllIIIIlIlIllIlIIlIlll()`、持续时间 `IlIIllllIIIIIlIIIIllIIIll()`、等级增量 `IlIlIllllIIIllIlIlIIlIllI()` | 按 ID 查名称，跳过剩余时间不大于零的效果。时长单位为 tick，等级增量最低为 0，`ambient` 固定为 `false`。 |

逐件穿脱护甲，核对 HUD 的槽位、名称和剩余耐久。施加已知药水效果，核对名称、等级和倒计时，再清除效果，确认对应条目消失。

### 目标字段与聊天 hook 核对

- **准星目标字段**　`CbBridge` 已提供 `hasTarget()`、`targetName()`、`targetHealth()` 和 `targetDistance()`。前两者复用 `currentTarget()`；目标字段优先精确绑定，失败时才扫描，候选不唯一则按无目标处理。执行上方表格的进世界核对，并按[准星目标字段分析](CB_TARGET_FIELDS.md)理解 `-Daac.cbprobe=true` 输出的范围。
- **聊天发送 hook**　`cheatbreaker1889()` 提供 tick 与渲染 hook，`cheatbreakerChat1889()` 单独提供聊天发送入口；`AacAgent.buildSpecs()` 将两者都加入 CB 规格。需按上方表格核对 patched 日志与游戏内本地命令/普通聊天行为；`CbBridge.chat(String)` 为空实现不代表 agent 的 `chatSend` hook 未配置。

## 6. 常见问题

| 现象 | 排查方法 |
| --- | --- |
| 官方启动器立即退出，退出码为 0 | 检查当前终端是否继承了 `ELECTRON_RUN_AS_NODE=1`。在 CMD 执行 `set "ELECTRON_RUN_AS_NODE="` 后重开启动器。测试脚本会自动从子进程环境中移除此变量。 |
| 启动时报缺少 `--installationID` | 检查 `%APPDATA%\CheatBreaker\launcher\settings.json` 的 `installation_id`。脚本的 `installation_id()` 会读取它并传入游戏，缺失时使用测试默认值。手工启动时保留参数原有大小写，避免把它放进 `--jvm-arg`。 |
| `patched` 存在但缺少 `cb bridge installed` | 先看 `ticks` 是否增长。若不增长，复核 `runTick` 名称和描述符。若增长，检查 `CoreBridge.install()` 的类名判断及 `cb bridge install failed` 异常。 |
| 已进入世界却没有 `world joined` | 查 `player=` 和 `world=`。字段查找成功后还要确认取值正确，`inWorld()` 要求玩家和世界对象同时非空。 |
| `pos=false`、`yaw=false` 或读数始终为零 | 核对 `CB_ENTITY` 是否仍为当前玩家的父类，检查字段名和类型。日志中的 `pos` 只检查 `fPosX`，`yaw` 只检查 `fYaw`。即使两者为真，也要分别验证 Y、Z 和 pitch。 |
| `keys=false/false` 或按键无响应 | 两个标志依次表示 attack、forward 字段是否找到。复查设置对象、`CB_KEYBIND`、`fPressed` 的布尔类型和实际键码。改键后按默认键码扫描可能失效。 |
| `renders` 增长但没有 `cb overlay ready` | 查 `cb overlay disabled: FontRenderer not found` 或 `cb overlay bind failed`。核对 [OverlayRenderer.java](../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java) 中 CB 字体类及绘制、测宽方法的名称与签名。 |
