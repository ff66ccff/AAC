# CheatBreaker 1.8.9 更新指南

## 何时需要更新

- CheatBreaker（CB）更新后，即使 Minecraft 仍是 1.8.9，类名、方法名和字段名也可能重新随机化。先确认本机使用的补丁，再核对映射。
- CB 启动并开始计时后，若本次运行的 `aac.log` 没有 `cb bridge installed`，或进入本地世界后仍没有 `world joined`，先按第 4 节检查日志。停在主菜单时没有 `world joined` 属于正常现象。

下文命令从 `E:\AAC` 的 **Windows CMD** 执行。PowerShell 中把 `%APPDATA%`、`%TEMP%` 分别换成 `$env:APPDATA`、`$env:TEMP`。旧名称均来自 [CB_FINDINGS.md](CB_FINDINGS.md) 记录的 CB 2026.11.0，仅用于对照。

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
2. 对设置候选类执行同样的 `javap -c -p` 命令。GameSettings 通常持有大量同一类型的 KeyBinding 字段，构造器会反复创建并用 `putfield` 写入这些对象。旧笔记中有 53 个同类型字段、28 处构造赋值，这些数量只用于识别候选类。
3. 进入 KeyBinding 类，核对键码 `int` 和按下状态 `boolean` 的读写。回到 `runTick`，根据按键判断后调用的左右键方法区分 attack 和 use。`CbBridge.bindMovementKeys()` 按默认键码找前进（W = 17）和跳跃（空格 = 57）。旧笔记中的设置类和按键类候选与当前 `CbBridge` 常量不同，以实际访问链为准。
4. 从 Minecraft 的玩家、世界和当前界面字段核对各自类型。从玩家类沿 `extends` 逐级查看父类，结合位置更新和视角读写区分三个坐标（`double`）与 yaw、pitch（`float`）。同类型字段很多，需核对具体用途和声明类。

## 3. 同步映射并重新构建

| 位置 | 更新内容 |
| --- | --- |
| [HookPlan.java](../modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java) | 将 `CB_MC_CLASS`、`CB_MC_RUN_TICK`、`CB_MC_RUN_GAME_LOOP` 分别设为 Minecraft 类名、tick 方法名和每帧方法名。方法常量只填名称，`cheatbreaker1889()` 单独指定 `()V`。同步检查 `detectEnvironment()` 中的类名字面量。 |
| [CoreBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java) | `install()` 按 Minecraft 实例的类名选择 `CbBridge`。同步更新这里的判断，否则 tick 可能正常增长却进入 `VanillaBridge`。 |
| [CbBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) | 核对 `CB_MC`、`CB_ENTITY`、`CB_SETTINGS`、`CB_KEYBIND`。同步更新 `bind()` 中玩家、世界、界面、设置、左右键方法、坐标、视角、疾跑和 `fPressed` 的名称，以及 `bindKeys()` 中 `fAttackKey`、`fUseKey` 的名称。 |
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
| `~/.aac/logs/aac.log` | 查 `cb bridge installed` 及各字段的绑定结果，渲染初始化后查 `cb overlay ready`，进入本地世界后查 `world joined at tick ...`。 |
| 游戏 stdout | 比较至少两条 `[AAC] started=true ticks=... renders=...`，确认 `ticks`、`renders` 持续增长，`mc=` 对应新类名。统计约每 5 秒输出一次。 |

Windows 上 `~` 通常对应 `%USERPROFILE%`。若设置了 `-Daac.home`，改查该目录下的 `logs`。两种启动方式都要确认统计增长，实际进入世界并检查 HUD，单凭 launcher 的 `(ok)` 无法确认回调和绘制成功。

## 5. CB 更新后的快速核对

完成当前补丁的映射并重新构建后，在 CB 的 JVM 参数中加入 `-Daac.cbprobe=true` 启动。沿用前面的启动脚本时，例如：

```bat
python tools/run_cb_1889.py --seconds 0 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar --jvm-arg=-Daac.cbprobe=true
```

查本次运行的 `aac.log`（默认位于 `%USERPROFILE%\.aac\logs\aac.log`；设置了 `-Daac.home` 时改查该目录下的 `logs\aac.log`）。日志还包含其他 AAC 信息，可用以下命令只筛出探针行：

```bat
findstr /C:"cbprobe" "%USERPROFILE%\.aac\logs\aac.log"
```

PowerShell 可用 `Select-String -Path "$env:USERPROFILE\.aac\logs\aac.log" -Pattern 'cbprobe'`。探针会在桥接安装时立即输出 `install` 和 `post` 两轮，并在首次 `player()` 非空的 tick 输出一轮 `tick`。每轮都会列 Minecraft 字段；若该时刻玩家非空，也会列玩家字段、背包子字段及药水 Map 信息。主菜单没有玩家时，安装阶段会输出 `cbprobe no player yet`；这不会消耗延迟探测机会，进入世界后首次玩家非空的 tick 仍会补打。探针输出字段名、声明类型、可读取对象的运行时类以及部分集合规模，不会替代构建映射；下表列出当前源码实际使用的成员和应核对的结果。

| 对象 | 当前绑定的字段或方法 | 日志/运行核对 |
| --- | --- | --- |
| Minecraft `IlIIIlIlIllIllIllIIllIlIl` | `player=IlllllIIlIIIlllIIIllIIIII`、`world=IllIIIIIIllllIlIIIIIllIIl`、`screen=IllIIlIIllIIlIlIIllIlIIll`、`settings=IlIIIllIIIlllIllIlIIIIlIl`、`fps=IlIllIIlllllIlIlIlIllIlll` | 安装时有 `cbprobe install mc=...`、`cbprobe post mc=...`；玩家出现后另有 `cbprobe tick mc=...`。`cb bridge installed` 的布尔值只说明反射成员是否找到，不代表字段运行值已验证。进入世界后应有 `world joined at tick ...`。 |
| World / WorldClient `IlIIIIllIIllIlIllllIlllll` | Minecraft 世界字段 `IllIIIIIIllllIlIIIIIllIIl`；World 父类主实体列表 `IlIIIIIlIIlIllIIIIllIIIll`（`List<Entity>`） | 有世界对象时，`cbprobe mcv IllIIIIIIllllIlIIIIIllIIl ... -> IlIIIIllIIllIlIllllIlllll` 才会出现。该列表用于 `espTargets()`，静态资料将其识别为已登记实体列表候选；实体内容和坐标仍需进世界实测，不能据此称为 tick 专用列表。 |
| GameSettings `IllIlIlIlIllIlllIIIlIlIll` / KeyBinding `IlIlIIlllIlIIllIlIllIIlII` | Minecraft 上的设置字段 `IlIIIllIIIlllIllIlIIIIlIl`；攻击、使用、前进、跳跃绑定分别为 `IlIIIlIlIIlllIllIlIIIIllI`、`IlIIIllIIIllIlllIlIIIIIlI`、`IlIllIIIllIIlIIllIllIIIIl`、`IlIIlllIIIllIlIIIllIIIlII`；按下状态 `IllllIIlIIIlllllIIIlIlIlI` | 四种按键均已由 `bindKeys()` 绑定并由输入接口读取；`cb bridge installed` 的 `keys=true/true` 只汇报攻击键和前进键字段是否找到。逐一按下/释放四键验证行为；键码读取方法 `IlIIIlIllIlIlIlIlIIIIIIll()` 用于核验/回退扫描。 |
| Entity `IllIllIIllllIllIIlIllllIl` | 坐标 `IlIIIlIlIIlllIllIlIIIIllI`、`IlllllIIllIIllIIIIIllIIIl`、`IllllIlIlIIlIIlIlllIIIIIl`；视角 `IlIlIIIIlIIIIIllllIlIIIII`、`IlIIIlllIIlllIllllIIllIlI`；疾跑 `IlIIlIllIllllIlIIIIlIllIl` | `cb bridge installed` 中 `pos=true yaw=true`；这两个标志只覆盖 X 和 yaw 的句柄，进入世界后还要实际核对 Y、Z、pitch 读数。 |
| InventoryPlayer `IllIIIlIIlIlllllIlIllIIlI` | 玩家上的背包字段 `IlIIllIlllIlIlIIIIIIllIIl`；主背包 `IlIIllIIIIlIlIllIlIIlIlll`（`ItemStack[36]`）；护甲 `IlIIIIlIIlIlIlIllllIlIllI`（`ItemStack[4]`） | `cbprobe player class=...` 后应有 `cbprobe pf IlIIllIlllIlIlIIIIIIllIIl ... -> IllIIIlIIlIlllllIlIllIIlI`，并在 `cbprobe childf ...` 中看到两个数组及长度 `36`、`4`。 |
| ItemStack `IllllIIlIlIIIIIIIIIIIIIlI` | 显示名 `IlIlIllllIIIllIlIIlIllI()String`；最大耐久 `IlIIllIIIIlIlIllIlIIlIlll()int`；损耗值 `IlIlIlIIlIIllIIIlllIIlIII()int` | 这些方法由 `fillArmor()` 调用，但探针不会调用它们；穿戴有耐久物品后核对 HUD 名称与剩余耐久。 |
| PotionEffect `IlllIllIIlIlIllIIIlIIllIl` | 玩家父类上的 Map 字段 `IlIIIllIIIIIIIIllIIllIllI`；药水 ID `IlIIllIIIIlIlIllIlIIlIlll()`、时长 `IlIIllllIIIIIlIIIIllIIIll()`、等级 `IlIlIllllIIIllIlIlIIlIllI()` | `cbprobe map field holder=... type=java.util.Map value=...` 会报告 Map 字段持有者和运行时类型；方法由 `fillPotions()` 调用但探针不会调用。药水效果与护甲读取已接入，进入世界后仍应核对 HUD 显示和变化。 |

主菜单没有运行中的世界，玩家和世界字段通常为空；此时准星 `hitResult` 也没有可用的世界命中结果对象，所以没有相关运行时字段输出是正常的。CB 目前尚未定位或接入 `hitResult`，`hasTarget()` 固定返回 `false`、`targetName()` 返回 `null`、`targetHealth()` 返回 `-1`；即使进入世界，也需按 [准星目标探测方案](CB_TARGET_FIELDS.md) 分别测试空处、方块和实体后再判断字段。实体列表绑定已实现，但列表内容/坐标仍待实测；护甲、药水和四种按键已接入，按键有运行时核验记录。

同时核对初始化和运行状态：

- `root started: env=CHEATBREAKER version=1.8.9 profile=default modules=99 enabled=...`
- `cb bridge installed: ... keys=true/true ...`
- `cb overlay ready (font=CB FontRenderer, custom ortho)`
- 进入本地世界后有 `world joined at tick ...`，游戏输出中的 `[AAC] started=true ticks=... renders=...` 持续增长。

字段、方法和继承关系会随 CB 构建重新混淆。每次更新都要对当前 patch 重新执行 `javap`，并用 `-Daac.cbprobe=true` 复核运行时对象链；不要直接沿用上一构建的名称。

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
