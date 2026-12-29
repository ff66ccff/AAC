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

通过检查要求本次日志包含 `agent start (premain)`、`AAC agent installed (premain)`、客户端 tick hook 的 `patched ...` 行、带有 `modules=<数字>` 的 `root started:`、`bridge installed for ...`、`overlay ready ...`，以及游戏输出中的 `[AAC] started=true ticks=`。模块数使用正则 `modules=\d+` 检查，因为 `root started` 日志直接输出注册模块总数，而 `Modules.java` 是模块注册来源；此断言不固定具体数量。两个脚本也会检查 agent 的 `plan:` 行中是否出现聊天目标（`sendChatMessage` 或其字符串参数描述符），但按 `AacAgent` 的日志格式和映射命名，此项只给警告、不导致失败。Lunar 还要求 agent 诊断为 `detected environment: LUNAR`。这些标记按 `agent.log`、`aac.log` 和启动器 `--log` 文件的实际格式匹配；agent hook 使用源码定义的 Minecraft tick 类 `net/minecraft/client/Minecraft`。脚本比较共享日志的本次新增行，减少旧日志造成的误报。

成功退出码为 `0`；构建失败、启动器失败、JAR 或 Forge classpath 缺失、或断言项缺失时退出码为 `1`，并打印失败项。`-Seconds` 必须为 1 到 3600；避免与其他客户端回归同时运行，因为 `agent.log` 和 `aac.log` 是共享追加日志。Forge 构建期间不要并发运行其他 Gradle 构建。若 Lunar 出现旧类或 `NoSuchMethodError`，Genesis 可能复用了 bake cache；先按 `tools/README.md` / `docs/SMOKE_TEST.md` 检查并清理对应的 `multiver\cache\72c13d03`，再重跑。

这些脚本只验证 agent 注入及 tick、bridge、overlay 等关键路径，不代表全部模块通过，也不替代单元测试或实际 HUD / ClickGUI 交互验证。
