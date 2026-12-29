# Forge / Lunar 客户端回归

从仓库根目录运行。两个包装脚本会先构建 `:aac-agent:shadowJar`，再启动对应 Python 启动器；默认运行 25 秒，等待启动器结束后检查本次新增日志。`-SkipBuild` 可跳过构建，`-Jar` 可指定 agent JAR。

```powershell
.\tools\regression\forge-1.8.9.ps1
.\tools\regression\forge-1.8.9.ps1 -Seconds 40 -Jar modules\aac-agent\build\libs\aac-agent.jar -SkipBuild
.\tools\regression\lunar-1.8.9.ps1
.\tools\regression\lunar-1.8.9.ps1 -Seconds 40 -SkipBuild
```

Forge 的 Python 启动器要求 classpath、assets、game-dir 和 natives 路径。包装脚本默认使用 `cp-forge.txt`、`D:\MC\assets`、`D:\MC\forge`、`D:\MC\forge\natives`，并启用 OptiFine；本机路径不同时可覆盖：

```powershell
.\tools\regression\forge-1.8.9.ps1 -Classpath E:\MC\cp-forge.txt -Assets E:\MC\assets -GameDir E:\MC\forge -Natives E:\MC\forge\natives
```

Lunar 子进程使用 `JAVA_HOME=D:\jdk17`，脚本结束后不会改变当前 PowerShell 的环境变量。两个脚本均传入 `--seconds` 和 `--jvm-arg=-javaagent:<JAR>`；Forge 和 Lunar 启动器的游戏输出分别写入 `%TEMP%\aac-forge-<运行ID>.game.log` 与 `%TEMP%\aac-lunar-<运行ID>.game.log`，Python 启动器自身输出另存为同前缀的 `.stdout.log`。

通过检查要求本次新增日志包含 `agent start (premain)`、`AAC agent installed (premain)`、目标类 `patched ... (...)` 行、带有 `modules=<数字>` 的 `root started:`、`bridge installed for ...`、`overlay ready ...`，以及游戏输出中的 `[AAC] started=true ticks=`。模块数用 `modules=\d+` 检查，不固定具体数量。Forge 和 Lunar 脚本还要求 `agent.log` 的 `plan:` 汇总行包含 `BlockRendererDispatcher` 与 `RenderManager`，并分别要求这两个类及 Minecraft tick 类有 `patched` 行。断言遵循 `GameTransformer` 的格式 `patched <internal-class-name> (<count> hook spec(s), loader=...)`，用宽松正则匹配类名和行结构；不锁定 loader 名称或 hook 数量。`renderBlock` 不是脚本必需断言：`plan:` 汇总包含多个命名空间的目标，方法名会随映射变化，且实际 `patched` 行只记录类名、hook 数和 loader，不记录方法名。若运行日志另外出现 `renderBlock` 可作诊断参考，不作为额外通过条件。源码的 `AacAgent.buildSpecs()` 汇总 OBF、SRG、NAMED 目标，因此 Vanilla、Forge、Lunar 的计划行都应包含这两个可读类名；Vanilla 实际 patched Minecraft 可能是混淆类名，Forge/Lunar 当前运行时则检查 `net/minecraft/client/Minecraft`。两个脚本也会检查聊天目标是否出现在 `plan:` 行中，但只给警告、不导致失败，因为目标名称随映射变化。Lunar 还要求 `detected environment: LUNAR`。脚本只匹配共享日志本次新增的行，降低旧日志造成的误报。

成功退出码为 `0`；构建失败、启动器失败、JAR 或 Forge classpath 缺失、或断言项缺失时退出码为 `1`，并打印失败项。若缺少 Minecraft patched，先确认本次启动确实加载了 agent 且 tick 类已加载；若缺少 BlockRendererDispatcher 或 RenderManager patched，检查客户端是否进入对应的渲染类加载阶段、目标类是否由当前运行时加载，以及 `agent.log` 中是否有 transformer 异常。计划行缺少这两个类时，优先核对 JAR 是否为当前构建、映射资源是否可用及 `plan:` 是否完整；该项只查类名，不要求 `renderBlock` 方法名。`patched` 证明类被改写，不等同于游戏世界渲染已经发生。若缺 root/bridge/overlay/ticks，按相应日志来源检查 agent 初始化、AAC 初始化和游戏输出；错误里会列出缺失断言。`-Seconds` 必须为 1 到 3600；避免与其他客户端回归同时运行，因为 `agent.log` 和 `aac.log` 是共享追加日志。Forge 构建期间不要并发运行其他 Gradle 构建。若 Lunar 出现旧类或 `NoSuchMethodError`，Genesis 可能复用了 bake cache；先按 `tools/README.md` / `docs/SMOKE_TEST.md` 检查并清理对应的 `multiver\cache\72c13d03`，再重跑。

这些脚本只验证 agent 注入及 tick、bridge、overlay 等关键路径，不代表全部模块通过，也不替代单元测试或实际 HUD / ClickGUI 交互验证。

## 热 attach（可选手工回归）

热 attach 不由上述 Forge / Lunar 包装脚本执行；需要时可手工运行对应的 `tools/run_*.py`，不传 `-javaagent` 并使用 `--seconds 0`，取得脚本输出的 PID 后执行 `python tools/attach_agent.py --pid <PID>`。`attach_agent.py` 默认使用 `D:\jdk17\bin\java.exe` 和默认 agent JAR；可用 `--java`、`--javac`、`--jar` 覆盖。完整的各客户端启动命令、等待和结束进程步骤见[冒烟测试热 attach 流程](SMOKE_TEST.md#热-attach-命令)。CB 在 2026-12-29 的实测记录见[验证记录](VERIFICATION_LOG.md#热-attach-实测cheatbreaker-189)。

手工检查本次新增日志：`agent.log` 应包含 `agent start (hot-inject)`，对已加载且可修改的目标类检查 `retransformed ... class(es)`；目标类在 attach 后才加载时检查其 `patched ...` 行。`aac.log` 应包含对应客户端的 `root started`（Vanilla/Forge/CB 记录可带冒号，Lunar 记录格式为 `root started env=...`）；游戏输出应有多条 `[AAC] started=true ticks=...` 且 `ticks` 递增。CB 实测还出现 `root started: env=CHEATBREAKER version=1.8.9 profile=default modules=99 enabled=7`、`cb bridge installed` 和 `cb overlay ready`。`retransformed` 与后续 `patched` 按目标类加载时机判断，不要求同一目标同时出现两种记录；launcher/attach 命令成功本身不代替 runtime 日志断言。
