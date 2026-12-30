# Minecraft 1.8.9 客户端实测记录

## 2026-12-29 冷启动（`premain`）日志摘录

两次启动均注册了 99 个模块，启用了其中 7 个。注册和启用数量无法说明每个模块在游戏中的表现。以下保留实测摘录的写法，部分日志行省略了字段。核对原始日志时可按字段和值查找。

### Lunar Client 1.8.9（JDK 17）

```text
root started: env=LUNAR version=1.8.9 profile=default modules=99 enabled=7
bridge installed for net.minecraft.client.Minecraft mode=NAMED env=LUNAR player=true world=true settings=true click=true target=true
overlay ready (mode=NAMED, receiverMc=true, drawStringWithShadow=true, scaledResolution=true)
[AAC] started=true ticks=126 renders=0 overlays=1614 guiInputs=0 avgTickMs=60.46
```

Lunar 在 `NAMED` 模式下完成了游戏桥接和 overlay 初始化。采样时 `renders=0`，`overlays=1614` 表示收到了 1614 次 `guiRender` 回调。实际绘制了多少帧 HUD 或 ClickGUI，无法从这个计数得出。

### CheatBreaker 1.8.9（构建 2026.11.0）

```text
root started env=CHEATBREAKER modules=99 enabled=7
cb bridge installed: player=true world=true screen=true click=true pos=true yaw=true keys=true/true health=true hurt=true fps=true
[AAC] started=true ticks=54 renders=252 avgTickMs=52.66
```

CB 桥接已绑定玩家、世界和当前界面等字段。`keys=true/true` 依次表示已找到攻击键和前进键字段。采样时已收到 54 次 `clientTick` 回调和 252 次 `clientRender` 回调，后者无法证明已在世界中绘制 3D 图形。

## 四客户端注入实测历史

据 [README「当前状态」](../README.md#当前状态)，以下四种客户端环境均已实测冷启动、热 attach 以及 HUD 和 ClickGUI 绘制。上面的两组日志仅摘录了 2026-12-29 的冷启动记录。

| 客户端（Minecraft 1.8.9） | 冷启动（`premain`） | 热 attach | 实测环境 |
| --- | --- | --- | --- |
| Vanilla | 已实测 | 已实测 | 官方客户端 |
| Forge + OptiFine | 已实测 | 已实测 | 两者同时安装的组合实例 |
| Lunar Client | 已实测 | 已实测 | Genesis |
| CheatBreaker（CB） | 已实测 | 已实测 | 构建 2026.11.0 |

## 日志位置与核对方法

四个客户端默认共用以下两份追加日志。核对某次运行时，只看该次新增的记录。如果通过 `-Daac.home` 指定了目录，请在该目录的 `logs` 子目录查找。参数值为空或仅含空白字符时，仍使用默认路径。

- `~/.aac/logs/agent.log` 记录注入方式和目标类改写。冷启动看 `agent start (premain)` 和 `patched ...`。热 attach 看 `agent start (hot-inject)`，已加载且可修改的目标类看 `retransformed ... class(es)`，之后才加载的类看 `patched ...`。
- `~/.aac/logs/aac.log` 记录核心、桥接和 overlay 初始化。核对实际首帧绘制时，查找 `hud drawn first time` 和 `clickgui drawn first time`，并对照游戏画面。

`[AAC] started=true` 统计行来自游戏标准输出。直接运行启动脚本时，Vanilla 和 Forge 默认输出到终端，Lunar 和 CB 分别写入 `%TEMP%\lunar_run.out` 和 `%TEMP%\cb_run.out`。两组摘录各保留了一条统计行，确认 `ticks` 持续增长需比较同次运行的多条记录。

核对步骤见[冒烟测试](SMOKE_TEST.md)、[Forge / Lunar 客户端回归](CLIENT_REGRESSION.md)和[测试与集成验证](TESTING.md)。

## 尚未验证

| 项目 | 当前进展 |
| --- | --- |
| 世界 3D 渲染 | 世界渲染 hook 已接入，`VanillaBridge` 已能收集方块和实体回调。实际的 3D 绘制仍未完成。 |
| CB 准星目标信息 | 仍需进入世界确认 `hitResult` 字段。实体列表字段已绑定，列表内容也待实测。 |
| CB 聊天命令 hook | CB 聊天发送目标已由 hook 插桩；游戏内聊天命令输入和端到端处理仍未验证。 |
| Minecraft 1.7.10+ 的其他版本 | 目前仅有 1.8.9 的实测记录，1.7.10 及其余版本均未实测。 |
| Fabric | 尚未验证。 |

## 2026-12-29 17:58 CheatBreaker 与 Lunar Client 实测记录

本次仅验证了 agent 注入、游戏桥接、渲染初始化和 tick 循环。进入世界后的 3D 渲染和 CB 的准星目标信息仍待验证。

### CheatBreaker 1.8.9（构建 2026.11.0）

本次通过 `premain` 冷启动，使用的 `aac-agent.jar` 包含 ESP、Radar 和 HUD 的最新改动。

```text
root started: env=CHEATBREAKER version=1.8.9 profile=default modules=99 enabled=7
cb bridge installed: player=true world=true screen=true click=true pos=true yaw=true keys=true/true health=true hurt=true fps=true
cb overlay ready (font=CB FontRenderer, custom ortho)
[AAC] started=true ticks=141 renders=674 overlays=0 guiInputs=0 avgTickMs=53.43
```

### Lunar Client 1.8.9（JDK 17）

```text
root started env=LUNAR modules=99
bridge installed ... player=true world=true settings=true click=true target=true
overlay ready (mode=NAMED, receiverMc=true, drawStringWithShadow=true, scaledResolution=true)
[AAC] started=true ticks=65 renders=0 overlays=666 guiInputs=0 avgTickMs=56.28
```

## 自动化校验

2026-12-29 在仓库根目录完成最近一次本地校验，未启动游戏客户端。`python tools/check_all.py` 默认跳过 Gradle 测试，以下结果均为实际运行结果。

| 命令 | 本地结果 |
| --- | --- |
| `python tools/check_all.py` | **PASS**。`verify_profiles.py`、`check_i18n.py`、`check_links.py`、`check_docs.py` 和 Java 源码静态检查全部通过；静态检查报告 3 行非 ASCII 字符警告。 |
| `python tools/check_links.py` | **PASS**。扫描 367 个本地 Markdown 链接，缺失 0 个，链接均有效。 |
| `python tools/check_docs.py` | **PASS**。检查 42 份文档，0 个问题；源码中的 99 个模块和 438 个语言键与文档校验结果一致。 |
| `python tools/verify_profiles.py` | **PASS**。5 个预设档案的结构、模块 ID 和设置 ID 均通过校验。 |
| `python tools/check_i18n.py` | **PASS**。中英文语言文件各有 438 个键；99 个模块的 198 个名称和说明键、133 个设置键均无缺失。 |

## 2026-12-29 19:28–19:31 最新 JAR 实测

本次使用最新 `aac-agent.jar` 冷启动 CB 与 Lunar。CB 运行日志和 `agent.log` 表明 CB 聊天发送目标已插桩；该结果不代表已在游戏里输入并验证聊天命令。

### CheatBreaker 1.8.9（premain）

```text
root started: env=CHEATBREAKER version=1.8.9 profile=default modules=99
cb bridge installed: ... keys=true/true health=true hurt=true fps=true
cb overlay ready
[AAC] started=true ticks=52 renders=241 avgTickMs=52.37
agent.log: patched IlllIIIIlllIIIllllIIlIllI (1 hook spec(s))
```

`HookPlan.cheatbreakerChat1889()` 将 `IlllIIIIlllIIIllllIIlIllI.IllIIIIllIIlIIIllIIllIlll(String)` 注册为 `chatSend`；上述 `patched` 行证明最新 agent 对该类应用了 hook spec。桥接字段与 overlay 初始化成功，ticks 和 renders 均有增长。

### Lunar Client 1.8.9（JDK 17，40 秒采样窗口）

```text
root started: env=LUNAR version=1.8.9 profile=default modules=99
bridge installed ... player=true world=true settings=true click=true target=true
overlay ready
[AAC] started=true ticks=393 avgTickMs=53.71
```

Lunar 启动较慢；上述数据来自 40 秒窗口。bridge 与 overlay 初始化成功，tick 持续运行。

### JAR 与核心基准

`python tools/verify_agent_jar.py`：**PASS**（JAR 1,267,263 bytes，455 entries）。`bench_core` 结果见[性能基准记录](BENCHMARKS.md)。客户端启动与采样步骤见[冒烟测试](SMOKE_TEST.md)。

### 仍未验证

进入世界后实际绘制 3D 方块、CB 准星目标信息，以及在游戏聊天栏实机输入聊天命令，均尚未验证。CB 聊天类已被 hook 插桩不等于命令端到端可用。

## 热 attach 实测（CheatBreaker 1.8.9）

**通过。** 2026-12-29 20:15–20:16（UTC+8），在未带 `-javaagent` 启动的 CB 进程（PID 73844，Java 25）上，用 JDK 17.0.19 执行热 attach。Agent 重新转换了 2 个已加载的类。核心、CB 桥接和 overlay 均完成初始化，三次采样中 `ticks` 和 `renders` 持续增长。本次未验证进入世界后的 HUD 或 ClickGUI 实际绘制。

### 实测命令

在 `E:\AAC` 下执行，核对标准见[冒烟测试](SMOKE_TEST.md)。下列命令中的 `73844` 是本次启动脚本打印的 PID，复测时两处都要换成新 PID。

```powershell
$logs = "$env:USERPROFILE\.aac\logs"
Clear-Content -LiteralPath "$logs\aac.log","$logs\agent.log"
& 'E:\personal\Temp\opencode\gradle-8.10.2\gradle-8.10.2\bin\gradle.bat' -q :aac-agent:shadowJar
python tools\run_cb_1889.py --seconds 0 --log E:\personal\Temp\opencode\cb_attach.out
Start-Sleep -Seconds 10
python tools\attach_agent.py --pid 73844 --jar E:\AAC\modules\aac-agent\build\libs\aac-agent.jar
Start-Sleep -Seconds 15
Get-Content -LiteralPath "$logs\agent.log","$logs\aac.log" -Encoding UTF8
Select-String -LiteralPath 'E:\personal\Temp\opencode\cb_attach.out' -Pattern '\[AAC\]'
taskkill /PID 73844 /F
```

构建、attach 和 `taskkill` 的退出码均为 0。启动脚本打印 `pid=73844` 后立即返回，游戏继续在后台运行。采样结束后已确认该进程退出。

### 日志摘录

`agent.log` 中的 `hot-inject` 对应 [AacAgent.agentmain](../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java) 入口。

```text
[2026-12-29 20:15:58.732] [INFO] ---- agent start (hot-inject) on Java 25 ----
[2026-12-29 20:15:58.752] [INFO] detected environment: CHEATBREAKER (java 25)
[2026-12-29 20:15:58.875] [INFO] patched IlllIIIIlllIIIllllIIlIllI (1 hook spec(s), loader=jdk.internal.loader.ClassLoaders$AppClassLoader)
[2026-12-29 20:15:58.900] [INFO] patched IlIIIlIlIllIllIllIIllIlIl (2 hook spec(s), loader=jdk.internal.loader.ClassLoaders$AppClassLoader)
[2026-12-29 20:15:58.968] [INFO] retransformed 2 class(es)
[2026-12-29 20:15:58.971] [INFO] AAC agent installed (hot-inject), retransformable=true
```

`aac.log` 同期还有 `[Test worker]` 写入的记录，其中桥接字段均为 `false`。以下只摘录本次 attach 后的 `[Client thread]` 记录。

```text
[20:15:59.032] [Client thread] [INFO] root started: env=CHEATBREAKER version=1.8.9 profile=default modules=99 enabled=7
[20:15:59.033] [Client thread] [INFO] cb bridge installed: player=true world=true screen=true click=true pos=true yaw=true keys=true/true health=true hurt=true fps=true
[20:15:59.045] [Client thread] [INFO] cb overlay ready (font=CB FontRenderer, custom ortho)
```

`cb_attach.out` 在加载 agent 前出现一次日期解析异常（`java.text.ParseException`）。之后 JVM 提示已动态加载 agent，游戏继续输出以下统计。

```text
[AAC] started=true ticks=92 renders=435 overlays=0 guiInputs=0 avgTickMs=53.33 mc=IlIIIlIlIllIllIllIIllIlIl
[AAC] started=true ticks=190 renders=885 overlays=0 guiInputs=0 avgTickMs=52.19 mc=IlIIIlIlIllIllIllIIllIlIl
[AAC] started=true ticks=289 renders=1335 overlays=0 guiInputs=0 avgTickMs=51.57 mc=IlIIIlIlIllIllIllIIllIlIl
```

## 热 attach 实测（Lunar Client 1.8.9）

**通过。** 2026-12-29 20:31–20:32（UTC+8），在未带 `-javaagent` 启动的 Lunar Client 1.8.9 进程（PID 20080，JDK 17.0.19）上，用 JDK 17 执行热 attach。Lunar 在等待 40 秒后已出现 `LUNARCLIENT_STATUS_STARTED` 和 `Finished Lunar initialization`。attach 返回 0，agent 重新转换了 8 个已加载的类。核心、Lunar 桥接和 overlay 均完成初始化，三次采样中 `ticks` 从 97 增至 297，确认 tick 持续运行。采样结束后已用 `taskkill /PID 20080 /F` 结束进程，进程已退出。本次未验证进入世界后的 HUD 或 ClickGUI 实际绘制。

### 实测命令

在 `E:\AAC` 下执行，核对标准见[冒烟测试](SMOKE_TEST.md)，agent 入口见 [AacAgent.agentmain](../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java)。下列命令中的 `20080` 是本次启动脚本打印的 PID，复测时应换成新 PID。

```powershell
$logs = "$env:USERPROFILE\.aac\logs"
[System.IO.File]::WriteAllText("$logs\aac.log", '')
[System.IO.File]::WriteAllText("$logs\agent.log", '')
& 'E:\personal\Temp\opencode\gradle-8.10.2\gradle-8.10.2\bin\gradle.bat' -q :aac-agent:shadowJar
$env:JAVA_HOME = 'D:\jdk17'
python tools\run_lunar_1889.py --java D:\jdk17\bin\java.exe --seconds 0 --log E:\personal\Temp\opencode\lunar_attach.out
Start-Sleep -Seconds 40
python tools\attach_agent.py --pid 20080 --jar E:\AAC\modules\aac-agent\build\libs\aac-agent.jar
Start-Sleep -Seconds 18
Get-Content -LiteralPath "$logs\agent.log","$logs\aac.log" -Encoding UTF8
Select-String -LiteralPath 'E:\personal\Temp\opencode\lunar_attach.out' -Pattern '\[AAC\]'
taskkill /PID 20080 /F
```

构建、attach 和 `taskkill` 的退出码均为 0。构建产物为 `E:\AAC\modules\aac-agent\build\libs\aac-agent.jar`，文件大小 1,300,311 bytes。启动脚本打印 `pid=20080` 后立即返回，游戏继续在后台运行。`lunar_attach.out` 中还出现了连接认证服务失败提示，但不影响本次离线游戏初始化、attach 和 AAC 运行统计。

### 日志摘录

`agent.log` 证明热注入入口、Lunar 环境识别、目标类改写和重转换均成功：

```text
[2026-12-29 20:32:35.323] [INFO] ---- agent start (hot-inject) on Java 17.0.19 ----
[2026-12-29 20:32:35.370] [INFO] detected environment: LUNAR (lunar host) (java 17.0.19)
[2026-12-29 20:32:35.599] [INFO] patched net/minecraft/client/renderer/BlockRendererDispatcher (6 hook spec(s), loader=com.moonsworth.lunar.genesis.xoekejxxxqavvq)
[2026-12-29 20:32:35.622] [INFO] patched net/minecraft/client/gui/GuiIngame (2 hook spec(s), loader=com.moonsworth.lunar.genesis.xoekejxxxqavvq)
[2026-12-29 20:32:35.661] [INFO] patched net/minecraft/client/Minecraft (2 hook spec(s), loader=com.moonsworth.lunar.genesis.xoekejxxxqavvq)
[2026-12-29 20:32:35.749] [INFO] retransformed 8 class(es)
[2026-12-29 20:32:35.752] [INFO] AAC agent installed (hot-inject), retransformable=true
```

`aac.log` 中的 Client thread 记录证明 Lunar 的核心桥接字段和 overlay 已安装：

```text
[20:32:35.849] [Client thread] [INFO] root started: env=LUNAR version=1.8.9 profile=default modules=99 enabled=7
[20:32:35.851] [Client thread] [INFO] bridge installed for net.minecraft.client.Minecraft mode=NAMED env=LUNAR player=true world=true settings=true click=true target=true
[20:32:35.873] [Client thread] [INFO] overlay ready (mode=NAMED, receiverMc=true, drawStringWithShadow=true, scaledResolution=true)
```

`lunar_attach.out` 中的统计持续增长，`renders=0` 表示本次采样没有收到 render 回调，`overlays` 表示收到了 `guiRender` 回调：

```text
[AAC] started=true ticks=97 renders=0 overlays=1147 guiInputs=0 avgTickMs=49.82 mc=net.minecraft.client.Minecraft
[AAC] started=true ticks=197 renders=0 overlays=2377 guiInputs=0 avgTickMs=49.91 mc=net.minecraft.client.Minecraft
[AAC] started=true ticks=297 renders=0 overlays=3607 guiInputs=0 avgTickMs=49.94 mc=net.minecraft.client.Minecraft
```

### 与 CB 热 attach 结果对比

两次热 attach 都使用 JDK 17 的 attach helper，均返回 0，并在 `agent.log` 中出现 `agent start (hot-inject)`、目标类改写、`retransformed ... class(es)` 和 `AAC agent installed (hot-inject)`。CB 实测重转换了 2 个类，Lunar 本次重转换了 8 个类。两端都完成了核心初始化和客户端特有桥接。CB 输出中的 `renders` 从 435 增至 1335，Lunar 本次 `renders` 保持 0，但 Lunar 的 `overlays` 从 1147 增至 3607，因此 Lunar 的本次日志只证明 tick 和 GUI overlay 回调持续运行，不能据此证明 3D 或 HUD 首帧实际绘制。

## 2026-12-29 最新 jar 冷启动复测（属性键混淆+CbBridge 背包改动后）

本次先用当前源码构建最新 agent JAR，再分别执行 CB 16 秒和 Lunar 40 秒 `premain` 冷启动。命令和核对标准见[冒烟测试](SMOKE_TEST.md)，启动器脚本为 [run_cb_1889.py](../tools/run_cb_1889.py) 与 [run_lunar_1889.py](../tools/run_lunar_1889.py)。两次启动前均清空 `%USERPROFILE%\.aac\logs\aac.log` 与 `agent.log`。

### 构建

```powershell
& 'E:\personal\Temp\opencode\gradle-8.10.2\gradle-8.10.2\bin\gradle.bat' -q :aac-agent:shadowJar
# exit code: 0
```

### CheatBreaker 1.8.9 冷启动（16 秒，Java 25）

```powershell
python tools\run_cb_1889.py --seconds 16 --log E:\personal\Temp\opencode\cb_latest.out --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar
# exit code: 0，脚本报告 pid=69240
```

`aac.log`：

```text
[22:00:07.791] [Client thread] [INFO] root started: env=CHEATBREAKER version=1.8.9 profile=default modules=99 enabled=7
[22:00:07.792] [Client thread] [INFO] cb bridge installed: player=true world=true screen=true click=true pos=true yaw=true keys=true/true health=true hurt=true fps=true
[22:00:07.800] [Client thread] [INFO] cb overlay ready (font=CB FontRenderer, custom ortho)
```

`agent.log` 有 `agent start (premain) on Java 25`、`AAC agent installed (premain), retransformable=true`，并改写 `IlIIIlIlIllIllIllIIllIlIl`（2 个 hook spec）和 `IlllIIIIlllIIIllllIIlIllI`（1 个 hook spec）。未发现 `ERROR` 或 `Exception`。

`cb_latest.out`：

```text
[AAC] started=false ticks=0 renders=0 overlays=0 guiInputs=0 avgTickMs=0.00 mc=null
[AAC] started=true ticks=33 renders=140 overlays=0 guiInputs=0 avgTickMs=47.83 mc=IlIIIlIlIllIllIllIIllIlIl
[AAC] started=true ticks=123 renders=590 overlays=0 guiInputs=0 avgTickMs=53.53 mc=IlIIIlIlIllIllIllIIllIlIl
```

CB 冷启动**通过**。模块数为 99，桥接字段全部为 true（包括 `keys=true/true`），overlay 初始化完成，started 后 ticks 与 renders 均增长。`overlays=0` 符合 CB 的渲染路径说明，不能单独用来判定 HUD 实际绘制。

### Lunar Client 1.8.9 冷启动（40 秒，JDK 17）

```powershell
$env:JAVA_HOME = 'D:\jdk17'
python tools\run_lunar_1889.py --java D:\jdk17\bin\java.exe --seconds 40 --log E:\personal\Temp\opencode\lunar_latest.out --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar
# exit code: 0，脚本报告 pid=37980
```

`aac.log`：

```text
[22:02:15.778] [Client thread] [INFO] root started: env=LUNAR version=1.8.9 profile=default modules=99 enabled=7
[22:02:15.779] [Client thread] [INFO] bridge installed for net.minecraft.client.Minecraft mode=NAMED env=LUNAR player=true world=true settings=true click=true target=true
[22:02:16.538] [Client thread] [INFO] overlay ready (mode=NAMED, receiverMc=true, drawStringWithShadow=true, scaledResolution=true)
```

`agent.log` 记录了 Java 17.0.19 下的 `agent start (premain)`、LUNAR 环境识别、`AAC agent installed (premain), retransformable=true`，以及多个 Lunar Minecraft 类的 `patched` 行。未发现 `ERROR` 或 `Exception`。

`lunar_latest.out` 中 AAC 统计如下：

```text
[AAC] started=false ticks=0 renders=0 overlays=0 guiInputs=0 avgTickMs=0.00 mc=null
[AAC] started=true ticks=29 renders=0 overlays=21 guiInputs=0 avgTickMs=49.00 mc=net.minecraft.client.Minecraft
[AAC] started=true ticks=119 renders=0 overlays=171 guiInputs=0 avgTickMs=54.28 mc=net.minecraft.client.Minecraft
[AAC] started=true ticks=215 renders=0 overlays=321 guiInputs=0 avgTickMs=53.30 mc=net.minecraft.client.Minecraft
[AAC] started=true ticks=314 renders=0 overlays=471 guiInputs=0 avgTickMs=52.41 mc=net.minecraft.client.Minecraft
[AAC] started=true ticks=414 renders=0 overlays=621 guiInputs=0 avgTickMs=51.83 mc=net.minecraft.client.Minecraft
```

Lunar AAC 冷启动**通过**。40 秒窗口内完成核心、bridge 和 overlay 初始化，started 后 ticks 与 overlays 持续增长。本次 `renders=0`，所以不能据此声称收到 3D render 回调或实际绘制了 HUD。

stdout 另有 Lunar 客户端自身的 `[Client thread/ERROR] Couldn't initialize twitch stream`、Ultralight Resource Directory 缺失和 `Managers#loadProviders failed`，并伴随 `RuntimeException: Did not find Ultralight Resource Directory`。这些错误来自 Lunar 的可选 UI/provider 初始化路径；在本次记录中，之后 AAC 的 root、bridge、overlay 均成功启动且统计持续增长。它们不属于 AAC agent.log 异常，但应作为本次客户端 stdout 错误保留。

### 总结

构建及 CB、Lunar 两次冷启动命令均返回 0。CB 和 Lunar 的 AAC 初始化判据通过，未在 `agent.log` 发现 `ERROR`/`Exception`。Lunar stdout 存在上述客户端初始化错误，但未阻止 AAC 启动。两次均为启动采样，未进入世界核验 HUD/ClickGUI 首帧绘制；Lunar 本次也没有 render 回调。

## 2026-12-30 01:46（UTC+8）CB 2026.12.3 重映射离线冒烟

| 项目 | 结果 |
| --- | --- |
| 构建 | CheatBreaker 1.8.9 2026.12.3（`%APPDATA%\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch`，2026-12-29 22:05 更新，解包目录 `E:\personal\Temp\opencode\cb_patch_new` 共 3661 个 class） |
| 启动方式 | `python tools/run_cb_1889.py --seconds 35 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar`（离线脚本，CB Java 25；**官方启动器**验收见后续实机回归） |
| 静态校验 | `python tools/verify_cb_mapping.py` → `PASS: 110 mapping rows (28 classes, 82 members) verified against old and new CB classes` |
| 单元测试 | `gradle :aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test` 全绿（新增 2026.12.3 路由、名表与桥接绑定用例） |
| 注入日志 | `agent.log`：`detected environment: VANILLA (java 25)`（premain 阶段 CB 类尚未加载）；随后 `patched IllllIIIIIlIllllIIIlIlIll (2 hook spec(s))`、`patched IllllIllllIlIllIIIIlIlIIl (1 hook spec(s))` |
| 桥接日志 | `aac.log`：`root started: env=CHEATBREAKER version=1.8.9 profile=default modules=99 enabled=7`；`cb bridge installed: player=true world=true screen=true click=true pos=true yaw=true keys=true/true health=true hurt=true fps=true`；`cb overlay ready (font=CB FontRenderer, custom ortho)` |
| 回调计数 | stdout：`[AAC] started=true ticks=45 renders=202 ... avgTickMs=50.34 mc=IllllIIIIIlIllllIIIlIlIll`；`ticks=136 renders=652`；`ticks=233 renders=1102`（持续增长） |
| 结论 | **通过（离线脚本注入/桥接/Overlay 初始化/回调）**；进世界功能项（hotbar、护甲/Refill、HUD 控件、聊天、目标）与官方启动器路径待 Phase 5 手测；本轮未见 HUD 首帧画面证据 |

注意：premain 阶段环境检测因 CB 类尚未加载会先打印 `VANILLA`，进入客户端后由 `CbBridge.install` 切换为 `CHEATBREAKER`；不以该行单独判环境。离线冒烟的单人世界在过去 35 秒内已使 `player=true world=true`。

## 2026-12-30 02:06–02:08（UTC+8）原生热注入（JVMTI，绕过 DisableAttachMechanism）

| 项目 | 结果 |
| --- | --- |
| 工具 | `tools/native_inject.py` + `tools/native_injector/`（`aac_inject.dll` + `Injector.exe`，MinGW g++ 静态链接；`tools/attach_agent.py` 支持 `--native` 并在 `AttachNotSupportedException` 时自动回退） |
| 测试 1：最小 JVM（`-XX:+DisableAttachMechanism`，Java 17.0.19） | `attach_agent.py --pid <pid>` 先报 Attach 被拒绝并自动回退 native：`nativeAttach -> true (loaded classes=702)`、`target owners=20 loaded=1`、`hook enter net/minecraft/client/Minecraft len=439`、`RetransformClasses(1) -> 0`；`agent.log`：`agent start (native-inject)`、`native warmup done: 1822 bytes`、`patched net/minecraft/client/Minecraft (native JVMTI, 2 hook spec(s))`；注入后调用 `runTick` 触发 `aac.log` `root started: env=FORGE` 与 `bridge installed`（补丁字节码确实执行）。**通过** |
| 测试 2：真实 CheatBreaker 2026.12.3（Java 25，离线脚本启动并进入世界后注入，无 `-javaagent`） | `aac_inject.log`：`nativeAttach -> true (loaded classes=9724)`、`target loaded: IllllIIIIIlIllllIIIlIlIll`、`target loaded: IllllIllllIlIllIIIIlIlIIl`、`RetransformClasses(2) -> 0`、`done`；`agent.log`：`detected environment: CHEATBREAKER (java 25)`、`patched IllllIIIIIlIllllIIIlIlIll (native JVMTI, 2 hook spec(s))`、`patched IllllIllllIlIllIIIIlIlIIl (native JVMTI, 1 hook spec(s))`；`aac.log`：`root started: env=CHEATBREAKER ... modules=99 enabled=7`、`cb bridge installed: player=true world=true screen=true click=true pos=true yaw=true keys=true/true health=true hurt=true fps=true`、`cb overlay ready (font=CB FontRenderer, custom ortho)`；stdout：`[AAC] started=true ticks=97 renders=445 ... avgTickMs=51.51 mc=IllllIIIIIlIllllIIIlIlIll`。**通过（离线脚本 JVM）** |
| 已知失败/待验证 | `run_lunar_1889.py` 离线 multiver 当前启动即因 Lunar 缓存 Mixin 目标缺失崩溃（`@Mixin target net.kyori.adventure.text.AbstractComponent was not found`，与 AAC 无关），未用于本轮原生注入验证；**Lunar Home 官方启动器**与 **CB 官方启动器** 实机路径待 Phase 5 手测。注入伴随 JVM 警告 `Sharing is only supported for boot loader classes because bootstrap classpath has been appended`（见反检测审计）。 |
| 文档 | 新增 `docs/NATIVE_INJECTION.md`（架构、坑、用法、验证记录）。 |

## 2026-12-30（UTC+8）Item/Storage ESP Overlay 与 3D 渲染实现（待进世界实测）

| 项目 | 结果 |
| --- | --- |
| Item/Storage ESP 2D Overlay | `OverlayRenderer.itemStorageMarkers` 已接入 `item_esp`/`storage_esp`；`EspTarget` 新增 `id`，`VanillaBridge.itemTargetsFrom` 通过 Item 注册表取 id（失败回退 `ItemEspModel.key(显示名)`），`storageTargetsFrom` 生成 `minecraft:*` 方块 id；`ItemEspModel.shouldShow` 兼容裸 id 与 `minecraft:` 前缀。新增 `OverlayRendererTest`、`ItemEspModelTest`、`ItemEspModuleTest`、`EspTargetCollectionTest` 用例全绿。**实机画面未验证** |
| worldRender 3D 通道 | `HookPlan.worldRender1889` 新增 `EntityRenderer#renderWorldPass(IFJ)V`（OBF/SRG/NAMED，`Hooks.WORLD_RENDER` → `GameRuntime` → `CoreBridge.worldRender` → `VanillaBridge.onWorldRender`）；`WorldGl` 反射 GL11 保存/恢复状态并绘制相机相对坐标；实现 Storage/Item ESP 3D AABB、Hitboxes AABB、Trajectories 折线/点、BedPlates 投影标签（`OverlayRenderer.bedMarkers`）。`AgentCoreTest` 新增 HookPlan 目标断言（worldRender 目标数 5→6），`OverlayRendererTest` 新增 BedPlates 用例，单测全绿。**进世界 GL 画面/深度/坐标偏移未实测** |
| 已知风险 | 世界通道中相机相对坐标假设（1.8.9 `renderWorldPass` modelview 仅旋转不含平移）、深度测试关闭后的透视次序、`only_while_holding` 的物品判定、Lunar/Forge 命名空间下的映射与自定义加载器行为均需实机确认；CB 无 worldRender 3D。 |

## 2026-12-30 03:04（UTC+8）Lunar 1.8.9 离线启动修复

- 失败原因与修复：旧脚本的 `-cp *` 加载了 29 个 jar，残留的 `legacy-0.1.0-SNAPSHOT-all.jar` 中的 Mixin 仍引用 `net.kyori.adventure.text.AbstractComponent`。`tools/run_lunar_1889.py` 按 `profiles/1.8/logs/ichor-boot.log` 为 JVM 与 Ichor 选取相同的 7 个 jar，单独传入 OptiFine、外部数据、UI 和原生库路径，未改安装包。
- 实测通过：`--seconds 0` 和 AAC `-javaagent` 配合 `--seconds 40` 均显示单人及多人游戏菜单。`agent.log` 确认 premain 安装及 `net/minecraft/client/Minecraft` 补丁，`aac.log` 确认 `env=LUNAR` 与 NAMED 桥接，ticks 从 47 增至 335。测试进程均已停止，未进世界。

## 2026-12-30 03:48–03:54（UTC+8）ClickGUI 可见性/字体修复与 Home 键、注入器 GUI 实机截图（离线 CB）

| 项目 | 结果 |
| --- | --- |
| CB ClickGUI 可见性 | `tools/run_cb_1889.py --seconds 0` 启动 CB 2026.12.3 离线进程，等待 14s 后用 `dist/AacInjector/AacInjector.exe --inject <pid>` 注入；`aac.log`：`root started: env=CHEATBREAKER ...`、`cb overlay ready (font=CB FontRenderer, custom ortho)`；发送 Home 后：`clickgui opened (mode=CB)`、`clickgui drawn first time on 427x240`。截图 `E:\personal\Temp\opencode\clickgui_style5.png`（紧凑布局）与 `clickgui_settings.png`（悬浮 Aim Assist 显示设置/滑条/开关）可见且文字可读。**通过（离线 CB 脚本进程）**；官方 CB 启动器进程待用户重启后复测。 |
| CB 主字体修复 | 发现 CB 有两个 FontRenderer（ASCII 主字体 / galactic）；`CbNames.fieldFont` + TSV `fontRenderer` 行指向主字体，`verify_cb_mapping.py` PASS 112 行；修复前截图 `clickgui_style4.png` 之前的文字为乱码，修复后 `clickgui_style5.png` 文字正常。 |
| 注入器 GUI | 启动 `dist/AacInjector/AacInjector.exe` 截图 `E:\personal\Temp\opencode\injector_new.png`（空状态）；运行离线 CB 后截图 `injector_new_list.png`（识别 CheatBreaker 1.8.9，PID/状态/渐变按钮可见）。`--inject` 最小 Java 17 JVM 成功：`OK`、`agent.log patched net/minecraft/client/Minecraft (native JVMTI, 2 hook spec(s))`；`--list-out` 输出表头并退出 0。 |
| 自动化检查 | `gradle :aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test :aac-agent:shadowJar` 通过；`python tools/check_all.py` 全 PASS。 |

## 2026-12-30 03:59（UTC+8）ClickGUI 平滑字体与自适应缩放（离线 CB）

- `tools/run_cb_1889.py --seconds 0` 启动 CB 2026.12.3 离线进程，14s 后 `AacInjector.exe --inject` 注入，发送 Home。`aac.log`：`root started: env=CHEATBREAKER`、`cb overlay ready (font=CB FontRenderer, custom ortho)`、`clickgui opened (mode=CB)`、`clickgui drawn first time on 427x240`。
- 截图 `E:\personal\Temp\opencode\clickgui_smooth.png`（876×536）：620×400 虚拟画布按 k≈0.58 缩放到 427×240 逻辑分辨率；AWT 平滑字体正常渲染（不再使用像素字体），模块列表/设置面板/滑条/开关/中文提示清晰可读；未出现 ERROR/异常日志。
- 光源：`SmoothFont` 以反射调用 GL11 纹理接口；CB 与 vanilla 的 OpenGL 线程均可用；AWT 不可用时回退旧字体。

## 2026-12-30 UI 路径隔离、idle 与 SilentAura 更新（静态/构建验证）

- UI 干净路径：`ui/injector/`（`AacInjectorUi.cpp`、`USAGE.txt`、`PROMPT.md`、`reference/`）与 `ui/clickgui/`（`src/dev/aac/game/ui/ClickGuiView.java`、`PROMPT.md`、`reference/`）；`tools/native_inject.py --package` 成功；ClickGuiView ASCII-only 检查通过。
- CB `inGameHasFocus` 映射新增并验证（`verify_cb_mapping.py`: PASS 113 rows）；`OverlayRenderer.menuOpen` 在 Vanilla/CB tick 中暂停模块并清零移动输入（**官方客户端内手感待手测**）。
- 键位绑定 ESC/DELETE → NONE 逻辑已改（单测/手测入口待补）；SilentAura 改为从世界实体列表选最近 FOV 内目标并调用 `attackEntity`（**进世界联机/单人实测待做**）。
- `gradle :aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test :aac-agent:shadowJar` 通过；`python tools/check_all.py` 全 PASS。


## 2026-12-30 功能闭环与 UI 重构校验

在仓库根目录实际执行：

| 命令/项 | 结果 |
| --- | --- |
| `gradle -q :aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test :aac-agent:shadowJar` | **PASS**（exit 0；仅既有 javac source/target 8 过时警告） |
| `python tools/verify_cb_mapping.py` | **PASS**：174 mapping rows（57 classes, 117 members）old/new CB verified |
| `python tools/check_all.py` | **PASS**（Python 语法、test_tools 30 tests、profiles、CB mapping、i18n 441 keys/99 modules、links/docs、Java 静态检查、scan_detection PASS-INFO、agent JAR 校验） |
| `python tools/native_inject.py --package` | **PASS**：`dist/AacInjector/` 更新为 `AacInjector.exe` 937,669 bytes、`aac_inject.dll` 748,685 bytes、`aac-agent.jar` 2,667,804 bytes、`使用说明.txt` 2,815 bytes |
| Injector GUI/CLI | 真实 `--list-out`（header + 5 dummy clients 与空列表）、`--inject` SmokeSleep 成功、缺失 jar/超时/错误状态、100%/125%/150% DPI 截图通过；截图 `E:\personal\Temp\opencode\aac_astra_impl_*.png` |
| ClickGUI 预览 | Astra 隔离重写版 Java2D 预览多分辨率 `oob=0`、`collisions=0`；预览 `E:\personal\Temp\opencode\aac-ui-astra\clickgui\preview\*.png` |
| 进世界实机 | **未做**：官方 CB/Lunar Home/Vanilla/Forge 交互进世界与画面/相机/联机时序仍待人工验证 |


## 2026-12-30 模块参数扩充与最终复验

| 项目 | 结果 |
| --- | --- |
| 模块 setting 统计 | 99 注册模块 + Misplace：**1032** 次 `Setting.*` 调用、**435** 个不同 setting ID；每模块最少 5（freelook）、最多 16（text_gui） |
| i18n | `en_us.json` 740 keys / `zh_cn.json` 740 keys；`check_i18n.py`：setting ids 435，missing 0，PASS |
| Gradle | `:aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test :aac-agent:shadowJar` exit 0 |
| CB mapping | `verify_cb_mapping.py` PASS：174 mapping rows（57 classes / 117 members） |
| 综合检查 | `python tools/check_all.py` PASS（含 test_tools 30 tests、check_docs 0 issues、check_links、Java ASCII、scan_detection PASS-INFO、verify_agent_jar） |
| Injector | Astra REVIEW.md P0/P1 精修后实际 GUI 截图 `aac_astra_refined_*.png`（100%/125%/150%）；CLI `--list-out` / `--inject` 通过与 `dist/AacInjector/` 打包通过 |
| 实机 | **仍待人工**：官方 CB/Lunar Home/Vanilla/Forge 进世界回归、参数实际渲染/操作效果与联机时序手测 |


## 2026-12-30 ClickGUI 输入修复与打包复验

- 合并 ClickGUI 交互修复：`Mouse.getDWheel()` 驱动模块/设置列表滚动、`visibleSettingsWindow` 设置分页窗口（保序与边界 clamp）、ESC 仅在非搜索/非 keybind 捕获时关闭、`pollTextInput` 从 key code 1 开始以支持 ESC/Delete 清空 keybind；保留原 10 个公共 `HIT_*` 常量。
- 验证：Gradle `:aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test :aac-agent:shadowJar` PASS；`verify_cb_mapping.py` PASS（186 行 / 58 类 / 128 成员）；`check_all.py` PASS；`python tools/native_inject.py --package` 更新 `dist/AacInjector/`（`aac-agent.jar` 2,809,361 bytes）。
- 注入器 `--list-out` 空列表实测 exit 0，输出表头 `name\tpid\tstatus\tdetail`。


## 2026-12-30 主仓 Injector 5 客户端与 CB 离线注入冒烟

### Injector CLI（主仓 `dist/AacInjector/`）

- 启动 5 个带客户端标识的 Java 测试进程后运行 `AacInjector.exe --list-out E:\personal\Temp\opencode\aac_main_list5.tsv`：exit 0，输出表头 `name\tpid\tstatus\tdetail` 与 5 行真实分类结果：`CheatBreaker 1.8.9`、`Lunar Client 1.8.9`、`Minecraft 1.8.9`、`Minecraft 1.8.9 (Forge)`、`Minecraft 1.8.9 (OptiFine)`，PID/命令行完整，状态为 `未注入`。
- 对第一个目标运行 `AacInjector.exe --inject <pid> --result-out <file>`：exit 0，结果文件以 `OK` 开头；测试进程全部结束后确认已清理。
- 空列表运行同样 exit 0，仅输出 23 字节表头。

### CB 2026.12.3 离线进程诊断（非官方启动器验收）

- 使用 `tools/run_cb_1889.py --seconds 0` 启动离线进程后以 `AacInjector.exe --inject <pid>` 注入：exit 0、结果 `OK`；`~/.aac/logs/agent.log` 记录 `detected environment: CHEATBREAKER (java 25)`、native agent installed、patched CB 渲染/网络类。
- 该离线脚本进程在启动阶段出现既有 `SocketTimeoutException`/`NullPointerException` 且统计行 `started=false mc=null`，**不能作为进世界验收**；官方 CB 启动器 + 原生注入进世界回归仍按 [人工验收清单](MANUAL_IN_WORLD_CHECKLIST_2026_12_30.md) 待做。


## 2026-12-30 合并验证：native 稳定性、ClickGUI 溢出修复、渲染快照/过滤器

| 提交 | 内容 | 验证 |
| --- | --- | --- |
| `a72ed1d` | 合并 t-797：native launcher 超时缓冲/目标退出检测、`result=OK/FAIL` 终止标记与线程句柄清理；Injector UI 空闲 1.5s 重绘、焦点状态与错误处理 | `python tools/native_inject.py --package` 成功；`--list-out` 空/单客户端 exit 0；`--inject` 模拟进程 exit 0 且结果 `OK`；`check_all.py` PASS |
| `49f6f3e` | 合并 t-798：ClickGUI 滚动/切换分类和模块使用 long 索引防溢出、`visibleSettingsWindow` 防整数溢出、页范围指示 `start-end / count` 与极端 delta 测试 | Gradle 全模块测试 + shadowJar PASS；`check_all.py` PASS |
| `585e6fa` | 合并 t-796 增量 1-2：RenderFacts/RenderRequest/WorldMarkers，EspTarget/HudSource 扩展，共享 Vanilla/CB 世界 pass，Item/Storage/Projectile/Bed/BlockESP/Tracers/Nametags/Hitboxes 参数接线与对应测试 | Gradle 全模块测试 + shadowJar PASS；`verify_cb_mapping.py` PASS（186 行 / 58 类 / 128 成员）；`check_all.py` PASS；`dist/AacInjector/` 重打包（`aac-agent.jar` 2,820,511 bytes） |
| `1a2dab8` | 文档记录已接线/仍 accessor-only 参数范围 | `check_all.py` PASS |

说明：以上验证均为离线单测、映射校验、文档/静态检查与模拟进程 CLI 冒烟；真实官方启动器与进世界画面/操作/联机时序仍按 [人工验收清单](MANUAL_IN_WORLD_CHECKLIST_2026_12_30.md) 待人工完成。


## 2026-12-30 最终增量与 Injector 对齐复核

| 项 | 结果 |
| --- | --- |
| `55448f8`（t-796 增量 3） | HUD anchor 共享定位（HUD 编辑器保存位置优先）、指南针条/刻度/目标标记、TargetIndicator 小数/方向、Armor 耐久着色已接入并测试 |
| `8db80f2`（t-798 最终） | ClickGUI `visibleSettingCount`/窗口一致性、避免每帧复制设置列表、footer 范围与溢出安全测试 |
| `d7ec744`（Injector 对齐） | logo/wordmark 垂直居中（Astra 实测中心误差 1–1.5px）、行/摘要/CTA 统一列、滚动条内居中、Hero +1.3 logical / CTA -1.3 logical 光学居中 |
| Astra 对齐复核 | `E:\personal\Temp\opencode\aac-injector-align-review\deliverables\ALIGNMENT_REVIEW.md` 确认主要修复生效；残余 1–3px 光学偏移已按建议应用 |
| 最终打包 | `dist/AacInjector/`：`AacInjector.exe` 945,746 bytes、`aac_inject.dll` 748,754 bytes、`aac-agent.jar` 2,823,454 bytes、`使用说明.txt` 3,397 bytes |
| 最终校验 | Gradle 全模块测试 + shadowJar PASS；`verify_cb_mapping.py` PASS（186 行 / 58 类 / 128 成员）；`check_all.py` PASS（99 modules / 740 keys / 435 setting IDs） |

仍需用户/桌面人工完成：按 [人工验收清单](MANUAL_IN_WORLD_CHECKLIST_2026_12_30.md) 在官方 CB / Lunar Home / Vanilla / Forge 启动器上进入世界验证真实画面、操作、相机/GL 状态恢复与联机网络时序；这些不能由离线脚本或模拟进程替代。

## 2026-12-30 ClickGUI 菜单键默认 `~` 与可配置

| 项 | 结果 |
| --- | --- |
| 默认菜单键 | `MenuKeyConfig.DEFAULT_KEY = 41`（`Keyboard.KEY_GRAVE`，显示 `~`）；`KeyNames.menuName(41) == "~"`；旧 `HOME`（199）释放为普通模块键 |
| 配置持久化 | `~/.aac/config.json` 的 `menuKey`；`MenuKeyConfigTest` 验证默认/保存/重载/重置/非法值回退/保留其它 JSON 字段；`ClickGuiStateTest` 验证关闭界面重置监听状态 |
| UI 改键 | ClickGUI footer `MENU: ~` 胶囊（`HIT_MENUKEY = 11`）；左键监听、任意键盘键保存、`Delete`/右键恢复默认、`Esc` 取消；`HIT_*` 0..10 原值不变 |
| 输入互斥 | 菜单键监听/搜索/模块绑定监听期间不触发菜单开关；模块绑定跳过当前菜单键与 `Esc`；`pollMacros`/`pollFeatureKey`/`pollModuleBinds` 跳过当前菜单键 |
| 文案 | Injector 成功与状态文案、`使用说明.txt`、README/docs/FAQ/KEYBINDS/GUI/EXAMPLES/UPGRADING/BRIDGE/STYLE 同步为 `~` 与改键说明；i18n 仍 740 键 |
| 校验 | Gradle `:aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test :aac-agent:shadowJar` PASS；`verify_cb_mapping.py` PASS（186 行 / 58 类 / 128 成员）；`check_all.py` PASS（99 modules / 740 keys / 435 setting IDs）；`native_inject.py --package` 成功（`aac-agent.jar` 2,830,010 bytes、`AacInjector.exe` 945,746 bytes、`aac_inject.dll` 748,754 bytes、`使用说明.txt` 3,526 bytes） |
| 实机 | 仍待人工：官方 CB / Lunar Home / Vanilla / Forge 进世界后按 `~` 打开 ClickGUI、改键并重启确认持久化 |

## 2026-12-30 修复 CB 官方/离线进程原生注入后 `started=false`（`~` 无响应根因）

| 项 | 结果 |
| --- | --- |
| 现场证据 | 官方 CB 10:55 注入日志：`RetransformClasses(7) -> 62`（`JVMTI_ERROR_FAILS_VERIFICATION`）；`renderer.log` 统计持续 `[AAC] started=false ticks=0 ... mc=null`，`aac.log` 无新 `root started`；因此不是 `~` 键码问题 |
| 根因 1 | 一次性 retransform 7 个已加载 CB 目标类；`IlIlIllIlIIIlIIIIIlllIlIl`（`RenderManager.doRenderEntity`）的 BEFORE_RETURN hook 使用 `aload_1`，但原类在返回汇合点有 ProGuard 剥离 locals 的 `F_FULL` frame，校验失败导致整批 7 个类回滚 |
| 根因 2 | `aac_inject.cpp` 把 `RetransformClasses` 非零错误只写日志，注入仍返回 `OK`，Injector UI 显示成功但游戏侧未安装核心 hook |
| 修复 | `aac_inject.cpp` 逐类 `RetransformClasses(1)` 并记录每个类 OK/error（全部失败返回 code 13）；`BytecodePatcher` 缓冲 return-hook 方法的 StackMap frame，返回点缺失参数 locals 时补全为 `F_FULL`；新增 `AgentCoreTest.beforeReturnHookRestoresStrippedArgumentLocalsInFullFrame` |
| 验证 | 离线 CB 2026.12.3 冷启动 + `dist/AacInjector/AacInjector.exe --inject`：`RetransformClasses summary: ok=7 failed=0 total=7`，`result=OK code=0`；游戏输出 `[AAC] started=true ticks=98 renders=412 ... mc=IllllIIIIIlIllllIIIlIlIll`；`aac.log` 新增 `root started: env=CHEATBREAKER`、`cb bridge installed`、`cb overlay ready`；Gradle 全模块测试 + shadowJar、`verify_cb_mapping.py`、`check_all.py`、`native_inject.py --package` PASS |
| 仍需实机 | 用户重启 CB 后用新版 `dist/AacInjector/AacInjector.exe` 重新注入，进入世界按 `~` 打开 ClickGUI 并确认改键持久化 |

## 2026-12-30 ClickGUI Vape V4 风格重写与 CB 菜单鼠标视角修复

| 项 | 结果 |
| --- | --- |
| 鼠标视角 | `bindCheatBreaker()` 绑定 `CbNames.fieldInGameHasFocus`；`CbBridge.tick()` 在 `menuOpen` 时每 tick 强制 `inGameHasFocus=false` 并释放潜行/使用键；`setOpen()` 仍调用 `Mouse.setGrabbed(false/true)` 切换光标抓取 |
| ClickGUI 视觉 | `ui/clickgui/src/dev/aac/game/ui/ClickGuiView.java` 全面重写：左侧固定深色侧栏（AAC 标志、搜索、分类折叠、Profile 下拉、HUD/语言/MENU 键）＋ 6 个分类模块列 ＋ 右侧浮动设置面板；Java2D 多分辨率预览 `hits` 合法、`oob=0`，参考图 `ui/clickgui/reference/current_vape.png` |
| Profile / 分类 / 搜索 | Profile 下拉列出档案并可切换，`+ New Profile` 通过 `RootState.createProfile()` 新建并切换；分类点击折叠/展开列；搜索跨所有列过滤；语言/HUD 编辑器/菜单键胶囊保留 |
| 设置编辑 | BOOL/MODE/NUMBER 拖条；COLOR 点击轮换调色板、右键重置；KEY 捕获并显示 `Press key...`；TEXT 点击后键盘输入、Backspace、Enter/Esc 提交，右键重置；新增 `HIT_EXPAND/HIT_SETTING_KEY/HIT_PROFILE_NEW/HIT_COLOR/HIT_TEXT`，原 `HIT_*` 0..10 常量值不变 |
| 校验 | Gradle `:aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test :aac-agent:shadowJar` PASS；`verify_cb_mapping.py` PASS（186 行 / 58 类 / 128 成员）；`check_all.py` PASS（99 modules / 740 keys / 435 setting IDs）；`native_inject.py --package` 成功；离线 CB 2026.12.3 冷启动原生注入 `RetransformClasses summary: ok=7 failed=0 total=7`、`[AAC] started=true ticks=99 renders=420` |
| 仍需实机 | 重启 CB 并用新 `dist/AacInjector/AacInjector.exe` 注入后，确认移动鼠标不再转动视角、Profile 下拉/新建档案、分类折叠、设置编辑和 Vape 风格面板在官方 CB 中的实际显示与手感 |

## 2026-12-30 修复 CB ClickGUI 左键后焦点/光标被游戏抢回

| 项 | 结果 |
| --- | --- |
| 现场现象 | 仅移动鼠标不再转动视角；在 ClickGUI 内左键后光标消失、焦点回到游戏，视角重新跟随鼠标 |
| 根因（CB 字节码确认） | CB `Minecraft.runTick()` 中存在 `if (currentScreen == null && !inGameHasFocus && Mouse.getEventButtonState()) setIngameFocus()`；`setIngameFocus()` 会设置 `inGameHasFocus=true` 并调用 `MouseHelper.grabMouseCursor()` |
| 修复 | `HookPlan.cheatbreaker1889()` 为旧/新 CB 的 `Minecraft.setIngameFocus()` 增加 `focusCancel` 入口钩子（`HookSpec.cancelFocus` + `Hooks.FOCUS_KEY="aac.focus"`）；`CoreBridge` 安装 `Function`，ClickGUI 打开时返回 `true` 直接跳过 `setIngameFocus`；`OverlayRenderer.keepMenuFocus()` 每帧在菜单打开时强制 `inGameHasFocus=false` 且 `Mouse.setGrabbed(false)` |
| 映射 | `mapping/1.8.9/cb_2026_12_3.tsv` 新增 `setIngameFocus`（旧 `IlIIIIIIIllIllIIIllIIlIll` / 新 `IlIlllllIlIIIllIlIIIIlIIl`）；`verify_cb_mapping.py` PASS（187 行 / 58 类 / 129 成员） |
| 校验 | Gradle `:aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test :aac-agent:shadowJar` PASS；`check_all.py` PASS；离线 CB 2026.12.3 冷启动原生注入 `Minecraft` 类显示 `3 hook spec(s)`，`RetransformClasses summary: ok=7 failed=0 total=7`，`[AAC] started=true ticks=99 renders=430` |
| 仍需实机 | 重启 CB 后用更新后的 `dist/AacInjector` 重新注入，在 ClickGUI 内多次左键/拖动滑块/编辑设置，确认焦点与光标不再被游戏抢回 |

## 2026-12-30 SilentAura/AutoBlock 攻击间隔与连续交互节奏

| 项 | 结果 |
| --- | --- |
| 实现 | `AttackIntervalGate` 偶发 +1 tick 攻击抖动；`AutoBlockPulseState` 3 次/2 tick 间隔挥臂脉冲；Vanilla/CB 接入队列与 tick 状态机 |
| 测试 | `AttackIntervalGateTest`、`AutoBlockPulseStateTest`；全模块 Gradle PASS；`verify_cb_mapping.py` PASS（223 行 / 71 类 / 152 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 官方四端进世界验证 SilentAura 节奏、AutoBlock INTERACT/DUAL 连续挥臂与 SWAP 槽位恢复 |

## 2026-12-30 MLG 90° 非前进分支与 SilentAura/AutoBlock 多包队列

| 项 | 结果 |
| --- | --- |
| 实现 | MLG `nextAimPitch(straightForward)` 非前进 90°；`PacketBurstQueue` 驱动 SilentAura C05→C02 与 AutoBlock swap→rightClick→swing 同 tick 队列 |
| 测试 | 新增 `PacketBurstQueueTest`、MLG 非前进分支断言；全模块 Gradle PASS；`verify_cb_mapping.py` PASS（223 行 / 71 类 / 152 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 官方四端进世界验证 MLG 90°/81–84 分支、SilentAura 发包顺序与 AutoBlock 多模式手感 |

## 2026-12-30 MLG 81-84 随机静默瞄准与 AutoBlock 状态收尾

| 项 | 结果 |
| --- | --- |
| 实现 | MLG `silent_aim` 81–84 pitch + C05 服务端旋转；AutoBlock SWAP 恢复槽位状态机与 INTERACT/DUAL 挥臂；C05→C02 同 tick 顺序 |
| 测试 | `MovementSettingsExtensionTest` MLG 区间断言、`CbBridgeMlgTest` silent_aim 视角保持；全模块 Gradle PASS；`verify_cb_mapping.py` PASS（223 行 / 71 类 / 152 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 四端进世界验证 MLG silent_aim 81–84 服务端接受率、AutoBlock SWAP/INTERACT/DUAL 手感与槽位恢复 |

## 2026-12-30 MLG mode/随机静默瞄准与 FastBreak break_damage

| 项 | 结果 |
| --- | --- |
| 实现 | MLG `nextAimPitch` LEGIT 随机/STATIC 固定、LEGIT 恢复相机；FastBreak `break_damage` 提升 `curBlockDamageMP`；CB 映射新增 curBlockDamageMP |
| 测试 | `MovementSettingsExtensionTest`、`CbBridgeMlgTest`、`CbBridgeFastPlaceBreakTest` 新增用例；全模块 Gradle PASS；`verify_cb_mapping.py` PASS（223 行 / 71 类 / 152 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 四端进世界验证 MLG LEGIT 随机 pitch/落地水恢复、FastBreak 进度提升手感与服务端表现 |

## 2026-12-30 RavenXD SilentAura 服务端旋转包注入与 AutoBlock 多模式

| 项 | 结果 |
| --- | --- |
| 实现 | `SilentRotationPacket` 构造 C05 look 包并在 SILENT 攻击前发送；CB 映射新增 C03/C05；`AutoBlockModule` LEGIT/STATIC/INTERACT/SWAP/DUAL 与 Vanilla/CB `applyAutoBlockDecision` |
| 映射 | `verify_cb_mapping.py` PASS（222 行 / 71 类 / 151 成员） |
| 测试 | `SilentRotationPacketTest`、`AutoBlockModuleTest` 新用例、`RemainingFeatureMappingTest` C03/C05、`SilentAuraBridgeTest` SWAP 联动；全模块 Gradle PASS；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 四端进世界验证 C05 旋转包服务端接受率/发包时序、AutoBlock SWAP/INTERACT/DUAL 手感 |

## 2026-12-30 Scaffold/FastPlace/FastBreak/MLG/AntiAFK 桥接设置接通

| 项 | 结果 |
| --- | --- |
| 实现 | Scaffold 访问器 + rotation/tower/auto_switch/swing/timer；FastPlace fastPlaceAllows+计时器；FastBreak 过滤/start_delay/break_damage；MLG auto_switch/aim_pitch/restore_rotation/pickup_water；AntiAFK yaw+pitch/swap_slot/move |
| 测试 | 更新 `CbBridgeBlockPlaceTest`、`CbBridgeFastPlaceBreakTest`、`CbBridgeMlgTest`、`VanillaBridgeActionTest`；全模块 Gradle PASS；`verify_cb_mapping.py` PASS（220 行 / 69 类 / 151 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 四端进世界验证 Scaffold 放置/tower/autoSwitch、FastPlace 手感、FastBreak 过滤、MLG 拾水与实际瞄准、AntiAFK 移动脉冲 |

## 2026-12-30 RavenXD SilentAura 目标过滤随机步进与自动格挡

| 项 | 结果 |
| --- | --- |
| 实现 | `SilentAuraModule.isTargetEligible` 预过滤；`aimRotation` 随机步进+抖动+灵敏度量化；Vanilla/CB 选中目标后 AutoBlock 联动；swing 先于 attack，移除重复挥臂 |
| 测试 | `SilentAuraModuleTest` 新增目标资格、随机步进确定性/量化、swing；`CombatSettingsExpansionTest`/`ModuleRobustnessTest` 更新有界步进断言；新增 `SilentAuraBridgeTest`；全模块 Gradle PASS；`verify_cb_mapping.py` PASS（220 行 / 69 类 / 151 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 四端进世界验证 VISIBLE 步进手感、静默攻击服务端接受率、AutoBlock 联动；Interact/Swap/Dual 自动格挡模式与显式服务端旋转包仍待后续 |

## 2026-12-30 RavenXD NoSlow NCP/INTERACT 与 slow_amount 写入

| 项 | 结果 |
| --- | --- |
| 实现 | `NoSlowModule` NCP/INTERACT；MovementInput RETURN 钩子补偿 `slow_amount`；`NoSlowPacketTool` C07/C08；Vanilla/CB NCP 发包与 INTERACT C08 重定向 |
| 映射 | CB 映射新增 MovementInputFromOptions/updatePlayerMoveState/C07/C08；`verify_cb_mapping.py` PASS（220 行 / 69 类 / 151 成员） |
| 测试 | `NoSlowModuleTest`、`NoSlowPacketToolTest`、`NoSlowBridgeTest`、`AgentCoreTest` 钩子断言；全模块 Gradle PASS；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 四端进世界验证 0/30/80 slow_amount 手感、NCP 发包是否被服务端接受、INTERACT 看向方块时右键行为；无方块瞄准的静默旋转搜索仍待后续 |

## 2026-12-30 RavenXD WTap silent 发包重置

| 项 | 结果 |
| --- | --- |
| 实现 | `WTapModule` SILENT 模式；`WtapSilentPacket` 重写 START→STOP 并协调 `serverSprintState`；Vanilla/CB `onPacketSend` 接入 |
| 映射 | CB 映射新增 `C0BPacketEntityAction`、`serverSprintState`；`verify_cb_mapping.py` PASS（216 行 / 66 类 / 150 成员） |
| 测试 | `WTapModuleTest` SILENT 门控、`WtapSilentPacketTest`、`WtapSilentBridgeTest`、`RemainingFeatureMappingTest`；全模块 Gradle PASS；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 四端进世界测试 SILENT W-Tap 击退手感与发包顺序（STOP→START 各一 tick、客户端无 FOV/疾跑闪烁） |

## 2026-12-30 RavenXD Reach 真实射线扩展

| 项 | 结果 |
| --- | --- |
| 实现 | `ReachModule.rayReach` + `ReachTrace`；Vanilla/Forge/Lunar/CB `getMouseOver` BEFORE_RETURN 钩子；CB `getMouseOver`/`width` 映射 |
| 测试 | 新增 `ReachTraceTest`、`ReachModuleTest` rayReach 门控；`AgentCoreTest` 钩子目标断言；全模块 Gradle 测试 PASS；`verify_cb_mapping.py` PASS（214 行 / 65 类 / 149 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 四端进世界验证 Reach 手动攻击/准星扩展、穿墙开关与 `weapon_only` 手感，确认 CB 两个构建钩子注入成功 |

## 2026-12-30 RavenXD Velocity CANCEL/REVERSE/JUMP 模式

| 项 | 结果 |
| --- | --- |
| 实现 | `VelocityModule` 新增 CANCEL/REVERSE/JUMP 模式；JUMP 复用 jumpChance/jumpCooldown |
| 测试 | 新增 `VelocityStealthModesTest`；全模块 Gradle 测试 PASS；`verify_cb_mapping.py` PASS（212 行 / 65 类 / 147 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 四端进世界验证不同 Velocity 模式的击退手感与服务端表现 |

## 2026-12-30 RavenXD 旋转灵敏度量化与 AutoClicker 慢速相位

| 项 | 结果 |
| --- | --- |
| 旋转量化 | `RotationUtil.fixYaw/fixPitch/fixSensitivity`；`GameApi.mouseSensitivity()` 默认 -1，Vanilla/CB 读取 `GameSettings.mouseSensitivity`；接入 AimAssist/SilentAura |
| AutoClicker | HUMAN+burst 增加 0.7-2.2s 慢速相位与 50-90ms 额外停顿；LINEAR 不变 |
| 映射 | 新增 CB `mouseSensitivity` 字段（旧 `IllIllllIIlllIlIIIlllIlII` / 新 `IlIlllIIlIlIlllIIIIllllII`） |
| 校验 | 全模块 Gradle PASS；`verify_cb_mapping.py` PASS（212 行 / 65 类 / 147 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 官方四端验证旋转手感/灵敏度量化与自动点击节奏 |

## 2026-12-30 RavenXD 隐蔽性对照审计与 Velocity 目标门控

| 项 | 结果 |
| --- | --- |
| 对照文档 | 新增 `docs/RAVENXD_STEALTH_ALIGNMENT.md`，覆盖 AimAssist/AutoClicker/Reach/SilentAura/Velocity/WTap/NoSlow/Timer/Scaffold/BlockIn/FastPlace/FastBreak/MLG/AntiAFK/Backtrack 等及缺失模块 |
| 修复 | `VanillaBridge.applyVelocity` 增加 `velocity.isOnlyWhileTargeting() && crosshairEntity() == null` 提前返回，与 CB 桥一致 |
| 校验 | 全模块 Gradle 测试 PASS；`verify_cb_mapping.py` PASS（211 行 / 65 类 / 146 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 官方四端进世界验证 Velocity only_while_targeting 与后续隐蔽性改动 |

## 2026-12-30 CB freecam / freelook / rearview 相机路径接入

| 项 | 结果 |
| --- | --- |
| 根因 | `CbBridge` 未接入相机实体与 `renderViewEntity`，CB 上 freecam/freelook/rearview 无视觉变化 |
| 映射 | 新增 `EntityOtherPlayerMP`、`renderViewEntity`、`prevPosX/Y/Z`、`prevRotationYaw/Pitch` 映射 |
| 实现 | `CbBridge` 绑定相机构造器与姿态字段；`updateCameraFeatures` 处理 freecam 移动/冻结、freelook 鼠标累计与玩家旋转还原、rearview 偏移；worldRender 安装相机视图、tick 恢复 |
| 测试 | 新增 `CbBridgeCameraTest`；全模块 Gradle 测试 PASS；`verify_cb_mapping.py` PASS（211 行 / 65 类 / 146 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 官方 CB 进世界验证 freecam/freelook/rearview 视角、输入与恢复；其余四端实机与最终视觉验收仍待用户手动完成 |

## 2026-12-30 CB cape 模块路径接入

| 项 | 结果 |
| --- | --- |
| 根因 | `CbBridge` 未映射/接入披风纹理路径，`cape` 模块在 CB 上无效果 |
| 映射 | 新增 `ResourceLocation` / `DynamicTexture` / `TextureManager` 类，`locationCape` 字段，`getTextureManager` / `loadTexture` 方法 |
| 实现 | 复用 `playerInfoMap` + UUID 查找本地 NetworkPlayerInfo；`applyCape()` 支持缓存/下载纹理、替换 locationCape、保留原披风、关闭及离世界恢复 |
| 测试 | 新增 `CbBridgeCapeTest`；全模块 Gradle 测试 PASS；`verify_cb_mapping.py` PASS（204 行 / 64 类 / 140 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 官方 CB 进世界验证自定义披风 URL 下载/纹理显示/关闭恢复；freecam/freelook 等仍待接入 |

## 2026-12-30 CB chest_stealer 路径接入

| 项 | 结果 |
| --- | --- |
| 根因 | `CbBridge` 未接入 `chest_stealer`，CB 上打开容器无法自动拿取物品 |
| 实现 | tick 中 `applyChestStealer()`：结构化获取 screen 的 Container、推理 slots 列表与 Slot.getStack；按 Slot 是否引用玩家 inventory 区分箱子槽位，调用 `ChestStealerModule.nextSlot` 后执行 `mWindowClick` shift-click |
| 测试 | 新增 `CbBridgeChestStealerTest`；全模块 Gradle 测试 PASS；`verify_cb_mapping.py` PASS（198 行 / 61 类 / 137 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 官方 CB 进世界开箱验证 ChestStealer 拿取节奏、过滤与 auto_close；cape/freecam/freelook 等仍待接入 |

## 2026-12-30 合入 Astra ClickGUI 视觉精修（t-809）

| 项 | 结果 |
| --- | --- |
| 来源 | Astra `t-809` 隔离副本（24 轮 qualified） |
| 改动 | `ui/clickgui/src/dev/aac/game/ui/ClickGuiView.java` 午夜蓝配色、品牌渐变强调线、画布边框/内阴影、搜索/选中/监听状态动效；共享 `motionPulse`/`accentLine`/`alpha` 辅助，保留 HIT 0..17 与 Host 契约 |
| 预览 | Java2D 预览 11 张（combat/render/zh/search/small/empty/movement/nomatch/inventory/scrolled/tiny），全部 oob=0；更新 `ui/clickgui/reference/current_vape.png` |
| 校验 | 全模块 Gradle 测试 PASS；`verify_cb_mapping.py` PASS（198 行 / 61 类 / 137 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 官方四端进世界验证点击/滚动/焦点与新版配色观感；t-810（注入器）与 t-811（ClickGUI QA）仍在运行，定稿后再审阅合入 |

## 2026-12-30 CB scaffold / block_in 放置路径接入

| 项 | 结果 |
| --- | --- |
| 根因 | `CbBridge` 未接入 `scaffold` / `block_in`，两个模块在 CB 上无放置动作 |
| 实现 | 结构识别 MOP 朝向枚举字段并计算点击面目标坐标；tick 中 `applyBlockPlace(active)` 校验 scaffold 脚下/扩展与 block_in 环绕偏移、调用 `shouldPlace`、查找快捷栏 ItemBlock 槽位并右键放置 |
| 测试 | 新增 `CbBridgeBlockPlaceTest`（scaffold 与 block_in 各一例）；全模块 Gradle 测试 PASS；`verify_cb_mapping.py` PASS（198 行 / 61 类 / 137 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 官方 CB 进世界验证 scaffold/block_in 实际放置、朝向与槽位行为；cape/freecam/freelook/chest_stealer 等仍待接入 |

## 2026-12-30 CB MLG 模块路径接入

| 项 | 结果 |
| --- | --- |
| 根因 | `CbBridge` 没有 MLG 处理逻辑，`mlg` 在 CB 上无效果 |
| 实现 | tick 中调用 `applyMLG(active)`：校验下落距离/速度/脚下目标方块，遍历快捷栏找到水桶（326），通过 `MLGModule.shouldMLG` 后临时切换槽位并 `rightClick()`，finally 恢复原槽位 |
| 测试 | 新增 `CbBridgeMlgTest`；全模块 Gradle 测试 PASS；`verify_cb_mapping.py` PASS（198 行 / 61 类 / 137 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 官方 CB 进世界验证下落时自动放水与槽位恢复；`cape`、`freecam/freelook`、`block_in`、`scaffold`、`chest_stealer` 等仍待接入 |

## 2026-12-30 CB timer 模块路径接入

| 项 | 结果 |
| --- | --- |
| 根因 | `CbBridge` 未映射 `Minecraft.timer` / `Timer.timerSpeed`，`timer` 模块在 CB 上无效果 |
| 映射 | 新增 `Timer` 类、`timer` 字段（旧 `IlIIlIIIllIIIlIllIIllIIlI` / 新 `IlIIllIlllIIllIllIIIIlIll`）、`timerSpeed` 字段（旧 `IllllIIlIIIlllllIIIlIlIlI` / 新 `IlIllIIlIIIlIIIIIIIIllllI`，F） |
| 实现 | `CbBridge` 绑定 `fTimer` / `fTimerSpeed`，在 `applyWorldTweaks()` 按 `TimerModule.speedMultiplier(this)` 写入速度，关闭恢复 1.0 |
| 测试 | 新增 `CbBridgeTimerTest`；全模块 Gradle 测试 PASS；`verify_cb_mapping.py` PASS（198 行 / 61 类 / 137 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 官方 CB 进世界验证 timer 倍率与关闭恢复；其他缺失模块路径仍待继续接入 |

## 2026-12-30 CB anti_debuff HUD 过滤修复

| 项 | 结果 |
| --- | --- |
| 根因 | `CbBridge.fillPotions()` 直接写入所有 activePotionsMap 效果，未调用 `AntiDebuffModule.shouldHide`，默认档案的 anti_debuff 在 CB 上无效果 |
| 实现 | 在 `fillPotions()` 中读取 anti_debuff（HIDE 模式）并过滤负面效果；新增 negativeEffect 分类，沿用已有 debuffName 辅助；不修改玩家原始药水 map |
| 测试 | 新增 `CbBridgePotionHudTest`（HIDE 下 Slowness 被过滤、Strength/Speed 保留、关闭模块后恢复显示）；全模块 Gradle 测试 PASS；`verify_cb_mapping.py` PASS（195 行 / 60 类 / 135 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 官方 CB 进世界验证 AntiDebuff HIDE 对药水 HUD 的显示过滤；TINT 模式仍待渲染层支持 |

## 2026-12-30 CB fast_place/fastbreak 与点击延迟清零修复

| 项 | 结果 |
| --- | --- |
| 根因 | `CbBridge` 未映射/绑定 `leftClickCounter`、`rightClickDelayTimer`、`blockHitDelay`；`leftClick`/`rightClick` 未清零原版计数器；`fast_place`/`fastbreak` 完全未接线 |
| 映射 | 新增 `leftClickCounter`（旧 `IlIIIIIllIlIIlIIIlIlllIlI` / 新 `IlIlIIllllllIIlIlIllllIII`）、`rightClickDelayTimer`（旧 `IllIIlIIIIIlllIIlllllIlll` / 新 `IlIlllIIIlIlIllIIllllIIlI`）、`blockHitDelay`（旧 `IlIIllIIIIlIlIllIlIIlIlll` / 新 `IlIIIIIIIIllllllIIlIllIll`），均为 I |
| 实现 | `CbBridge` 绑定字段并在 `leftClick`/`rightClick` 前清零计数器；tick 中 `applyBlockDelays()` 对 `fast_place`/`fastbreak` 按配置清零延迟并记录 onUse/onMine |
| 测试 | 新增 `CbBridgeFastPlaceBreakTest`；全模块 Gradle 测试 PASS；`verify_cb_mapping.py` PASS（195 行 / 60 类 / 135 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 官方 CB 进世界验证自动点击频率提升、快速放置、快速破坏及模块开关恢复；界面视觉对齐仍待人工确认 |

## 2026-12-30 CB GameApi 缺失项修复（holdingBlock / breakingBlock / containerOpen）

| 项 | 结果 |
| --- | --- |
| 根因 | `CbBridge` 未覆写三个可选 `GameApi` 方法，默认返回 false，导致 right_clicker blocks_only、auto_clicker break_blocks、容器内 right_clicker CPS 在 CB 上静默失效 |
| 映射 | 新增 `ItemBlock` 类映射（旧 `IllllllIllIIIIlIIIllIlIIl` / 新 `IlIIllIlIllIIllIlIIllIlII`）与 `isHittingBlock` 字段映射（旧 `IlIIIllIlIlIlllIlIlIIllII` / 新 `IlIllIllIlIIlIIIIIlIllIll`，Z） |
| 实现 | `CbBridge` 绑定 `blockItemClass` / `fIsHittingBlock`，实现 `holdingBlock()`（选中栏 ItemBlock 且数量 >0）、`breakingBlock()`（读取控制器字段）、`containerOpen()`（当前 screen 持有 openContainer） |
| 测试 | 新增 `CbBridgeGameApiTest`；Gradle `:aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test :aac-agent:shadowJar` PASS；`verify_cb_mapping.py` PASS（192 行 / 60 类 / 132 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 官方 CB 进世界验证 right_clicker blocks_only、auto_clicker 挖方块暂停、打开背包/箱子时 right_clicker 的 inventory_cps 生效 |

## 2026-12-30 CB fullbright 缺失路径修复

| 项 | 结果 |
| --- | --- |
| 根因 | `CbBridge` 未绑定 `GameSettings.gammaSetting`、无 `applyFullbright()`；默认档案启用 fullbright 仍无效果 |
| 映射 | 用 vanilla 1.8.9 `GameSettings`（`avh`）字段 `aJ` 对照旧/新 CB 类，确认 `gammaSetting`：旧 `IllIlIlIIIIlllIlllIlIllIl` / 新 `IlIlIlIlIllIlIIlllIllIIlI`（F）；加入 `cb_2026_12_3.tsv` 与 `CbNames.fieldGammaSetting` |
| 实现 | `CbBridge` 绑定 `fGammaSetting`，`tick()` 每 tick 执行 `applyFullbright()`：读取原始 gamma、启用时应用 GAMMA/NIGHT_VISION、smooth 过渡、关闭恢复原始值 |
| 测试 | 新增 `CbBridgeFullbrightTest`（gamma=10 写入、关闭恢复 1、重新启用）；Gradle `:aac-core:test :aac-game:test :aac-agent:test` PASS；`verify_cb_mapping.py` PASS（190 行 / 59 类 / 131 成员）；`check_all.py` PASS；`native_inject.py --package` 成功 |
| 仍需实机 | 官方 CB 进世界开启/关闭 fullbright，确认亮度切换、夜视模式与恢复 gamma；cape 等其余 CB 缺失路径仍待后续审计 |

## 2026-12-30 CB ClickGUI 输入隔离与交互复核

| 项目 | 验证结果 |
| --- | --- |
| 旧版 2026.11.0 / 新版 2026.12.3 | 本地 `javap -c -p` 核对两版 `runTick`。鼠标写键状态位于偏移 497 / 501，按下计数在 540 / 544，滚轮在 622 / 626，回焦在 867 / 871，键盘循环在 938 / 942。新版 Minecraft、KeyBinding、GuiScreen 与官方 patch 内同名类逐字节一致。 |
| 其他输入路径 | 两版 `setIngameNotInFocus` 仅在已有焦点时重置按键并解除抓取。移动输入读取六个 KeyBinding 状态。EntityRenderer 的窗口外重抓和转向均检查焦点。随 CB 安装的 LWJGL 2.9.4 在 `setGrabbed` 末尾调用 `resetMouse`，清空滚轮和待读事件。 |
| JVM 离线校验 | 使用构建的 `aac-agent.jar`、两版 class 目录与本地 CB 依赖，以 `java -Xverify:all` 定义修改后的 Minecraft 类并解析回焦方法。每版 3 个 spec，旧版 66185 → 66801 字节，新版 66196 → 66812 字节，均为 `()V`，重复 patch 返回空。未启动客户端。 |
| 输入与界面 | `ClickGuiInputTest` 10 项通过。模拟 LWJGL 事件，使用实际视图、奇数分辨率 1657×957 和 1280×720 缩放坐标、临时档案目录。覆盖队列消费和放行、真实界面与失活窗口、跨帧拖动、按键释放、档案创建与切换、折叠与遮挡、长列表末行、文本编辑、键捕获、颜色与右键重置。 |
| 钩子 | `InlineDispatchIsolationTest` 3 项通过。初次共用计数样本使原有测试读到 3 个方法，已分开样本并保留原断言。新增两版入口决策检查及无参方法运行测试，只有返回 true 才取消，回调缺失、类型错误、返回 false 或抛异常时原方法继续。 |
| 构建 | `.\gradlew.bat :aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test :aac-agent:shadowJar --rerun-tasks --console=plain` 成功，23 个任务全部执行。JUnit XML 合计 1842 项，core 1537、game 246、agent 43、api 11、mapping 5，失败、错误、跳过均为 0。 |
| 仓库校验 | `python tools/verify_cb_mapping.py` 和指定旧目录及官方 patch 的 `--strict` 校验均通过，189 行（59 类、130 成员）。`python tools/check_all.py` 首次因 GBK 解码子进程输出失败，设置 `PYTHONUTF8=1` 后通过。30 项工具测试、99 个模块、740 个翻译键、435 个设置 ID。报告模式仍列出 7 项待处理，`EventDetector.java` 第 9–11 行已有非 ASCII 注释未修改。 |
| 实机待验 | 官方 CB 内连续点按、拖动、滚动、编辑与关闭时观察光标、视角、攻击、使用、移动、快捷栏和暂停菜单。核对切换窗口、真实界面抢占、主菜单与不同分辨率下的显示和手感。本次未重打包原生启动器或执行实机注入。 |
