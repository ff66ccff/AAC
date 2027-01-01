# tools 脚本索引

本目录当前实际存在以下脚本：

| 路径 | 类型 |
| --- | --- |
| `tools/build_mappings.py` | Python |
| `tools/bench_core.py` | Python |
| `tools/cb_build_table.py` | Python |
| `tools/cb_map.py` | Python |
| `tools/check_all.py` | Python |
| `tools/check_i18n.py` | Python |
| `tools/check_links.py` | Python |
| `tools/mcclasspath.py` | Python |
| `tools/run_cb_1889.py` | Python |
| `tools/run_forge_1889.py` | Python |
| `tools/run_lunar_1889.py` | Python |
| `tools/run_vanilla_1889.py` | Python |
| `tools/verify_profiles.py` | Python |
| `tools/regression/forge-1.8.9.ps1` | PowerShell |
| `tools/regression/lunar-1.8.9.ps1` | PowerShell |

## Python 脚本

### `tools/bench_core.py`

将 `tools/bench/Benchmark.java` 以 Java 8 语法编译到临时目录，再运行 AAC 核心微基准。默认用 5 个独立 JVM 样本的中位数汇总结果，同时输出样本最小值、最大值和范围。要求 PATH 中可用 Python 3、`javac`、`java`，并已存在 `aac-core`、`aac-api` 的 Gradle class 输出。

```powershell
python tools/bench_core.py
python tools/bench_core.py 500000
python tools/bench_core.py --iterations 500000 --samples 7
python tools/bench_core.py --gradle
python tools/bench_core.py --output tools/bench/baseline.json
python tools/bench_core.py --baseline tools/bench/baseline.json --threshold 20
```

位置参数和 `--iterations N` 都指定每个独立 JVM 样本的模块 tick 测量次数（默认 200,000），两者不能同时使用。`--samples N` 指定独立 JVM 样本数（默认 5）。每项输出的 `nsPerOp` 是样本中位数，并附带 `minNsPerOp`、`maxNsPerOp`、`spreadPercent` 和 `sampleNsPerOp`。`--output FILE` 保存含时间戳、环境、迭代数、样本数和各指标的 JSON；`--baseline FILE` 对比之前保存的 JSON，并输出中位数 `nsPerOp` 变化百分比。变化超过 `--threshold` 百分比（默认 20%）时发出警告并以状态码 `1` 退出。`--gradle` 会先运行 `:aac-core:classes :aac-api:classes`。不传该选项时，缺少编译输出会提示先运行 Gradle，不会自动构建。`--samples 1` 可执行单样本测量。此工具是参考用微基准，并非 JMH；方法说明和实测记录见 [BENCHMARKS.md](../docs/BENCHMARKS.md)。

### `tools/mcclasspath.py`

读取 Minecraft 版本 JSON，按操作系统和 CPU 架构筛选 libraries，生成 classpath 文件；也可加入客户端 jar 和额外 jar，并用 `--strict` 在缺少 jar 时返回失败。

典型用法：

```text
python tools/mcclasspath.py --version-json <1.8.9.json> --libraries-dir <libraries> --out cp.txt --os windows --arch x86_64
python tools/mcclasspath.py --version-json <1.8.9.json> --libraries-dir <libraries> --client-jar <1.8.9.jar> --out cp.txt --extra <extra.jar> --strict
```

必需参数：`--version-json`、`--libraries-dir`、`--out`。

可选参数：`--client-jar`、`--os windows|linux|macos`、`--arch x86_64|x86`、可重复的 `--extra`、`--use-downloads-path`、`--strict`。

图形环境：否。联网：否，只读取本地 JSON 和 jar。长时间运行：否。

### `tools/build_mappings.py`

把 MCP 的 `methods.csv`、`fields.csv` 与 Forge `joined.srg` 合并为 MCP 到 SRG 和混淆名的 TSV；传入 `--jar` 时还会扫描客户端 jar 的类层级信息。

典型用法：

```text
python tools/build_mappings.py --mcp <mcp-dir> --srg <joined.srg> --out mapping/1.8.9
python tools/build_mappings.py --mcp <mcp-dir> --srg <joined.srg> --jar <1.8.9.jar> --out mapping/1.8.9
```

必需参数：`--mcp`、`--srg`、`--out`。其中 `--mcp` 目录中应有 `methods.csv` 和 `fields.csv`；`--jar` 可选。

图形环境：否。联网：否。长时间运行：否，耗时主要取决于输入 jar 大小。

### `tools/cb_map.py`

从 CheatBreaker 补丁 jar 生成 MCP 类名到 CheatBreaker 类文件名的 `cb_names.tsv`。

典型用法：

```text
python tools/cb_map.py --patch <1.8.9.patch> --out mapping/1.8.9/cb_names.tsv
```

必需参数：`--patch`、`--out`。

图形环境：否。联网：否。长时间运行：否。

### `tools/cb_build_table.py`

从 CheatBreaker 补丁 jar 解析结构信息，生成 AAC 使用的 CheatBreaker 结构化表目录。

典型用法：

```text
python tools/cb_build_table.py --patch <1.8.9.patch> --out mapping/1.8.9
```

必需参数：`--patch`、`--out`。

图形环境：否。联网：否。长时间运行：否。

### `tools/check_i18n.py`

检查 AAC 的英文和中文语言文件是否互相覆盖，并检查模块 ID、模块名称/描述键以及 Java 源码中声明的设置键是否有对应英文翻译。

典型用法：

```text
python tools/check_i18n.py
```

没有命令行参数。脚本从仓库根目录定位 `en_us.json`、`zh_cn.json`、`Modules.java` 和模块 Java 源码。它要求英文和中文语言文件的键集合一致，并检查英文文件是否包含每个模块的 `module.<id>.name`、`module.<id>.desc`，以及源码中声明的 `setting.<id>`。

输出以 `AAC i18n check` 开头，分别报告语言键、模块键和设置键的数量；缺失或多余的键会逐项列出，最后输出 `result: PASS` 或 `result: FAIL`。文件读取、JSON 解析或源码解析失败时输出 `ERROR: ...`。通过时退出码为 `0`，发现问题时退出码为 `1`。

图形环境：否。联网：否。长时间运行：否。

### `tools/verify_profiles.py`

读取 `Modules.java` 和各模块 Java 源码，验证 `config/profiles/*.json` 中的模块 ID、设置 ID 和 profile 结构是否有效。

典型用法：

```text
python tools/verify_profiles.py
```

没有命令行参数。脚本固定扫描仓库内的 `config/profiles/*.json`，验证档案顶层、`moduleState`、`enabled`、`keybinds`、`settings` 的结构，并检查模块 ID 和设置 ID 是否存在于 Java 源码注册表中。

输出会为每个档案打印 `文件名：通过`，或打印错误数量及逐项错误；最后输出全部通过或失败汇总。找不到模块注册表、模块源码或任何 profile 时会将错误写到标准错误并以 `1` 退出；发现 profile 错误时也以 `1` 退出，全部通过时退出码为 `0`。

图形环境：否。联网：否。长时间运行：否。

### `tools/run_vanilla_1889.py`

直接启动原版 Minecraft 1.8.9 客户端，也可用 `--optifine` 启用 OptiFine tweaker；支持重复传入 `--jvm-arg`，并可把输出写入 `--log`。

典型用法：

```text
python tools/run_vanilla_1889.py --cp <cp.txt> --assets <assets> --game-dir <game-dir> --natives <natives> --jvm-arg="-javaagent:<path-to-aac-agent.jar>" --seconds 60
```

必需参数：`--cp`、`--assets`、`--game-dir`、`--natives`。

可选参数：`--java`、`--seconds`（默认 60，`<= 0` 时打印 PID 后保持游戏运行）、`--log`、`--version`（默认 `1.8.9`）、`--main-class`（默认 `net.minecraft.client.main.Main`）、`--optifine`、可重复的 `--jvm-arg`。

图形环境：是，启动游戏客户端。联网：否，脚本只使用传入的本地 classpath、资源、游戏目录和 natives；OptiFine 模式还要求相应的 launchwrapper 和 OptiFine jar 已在 classpath 中。默认 Java 为 `D:\JDK8\bin\java.exe`，可用 `--java` 覆盖。长时间运行：可，`--seconds <= 0` 时脚本打印 PID 后立即返回，游戏继续运行。

### `tools/run_forge_1889.py`

直接启动 Forge 1.8.9 客户端；可用 `--optifine` 加入 OptiFine tweaker，支持重复传入 `--jvm-arg` 和 `--log`。

典型用法：

```text
python tools/run_forge_1889.py --cp <cp.txt> --assets <assets> --game-dir <game-dir> --natives <natives> --optifine --jvm-arg="-javaagent:<path-to-aac-agent.jar>" --seconds 60
```

必需参数：`--cp`、`--assets`、`--game-dir`、`--natives`。

可选参数：`--java`、`--seconds`（默认 60，`<= 0` 时打印 PID 后保持游戏运行）、`--log`、可重复的 `--jvm-arg`、`--optifine`。

图形环境：是，启动游戏客户端。联网：否，脚本只使用传入的本地 classpath、资源、游戏目录和 natives。默认 Java 为 `D:\JDK8\bin\java.exe`，可用 `--java` 覆盖。长时间运行：可，`--seconds <= 0` 时脚本打印 PID 后立即返回，游戏继续运行。

### `tools/run_lunar_1889.py`

直接启动 Lunar Client 1.8.9 的离线 Genesis 缓存，用于 AAC 的 premain 和热 attach 测试。默认缓存目录是 `%USERPROFILE%\.lunarclient\offline\multiver`；默认 Java 是 `%JAVA_HOME%\bin\java.exe`，未设置 `JAVA_HOME` 时使用 `D:\jdk17\bin\java.exe`。默认游戏目录是 `D:\Minecraft\.minecraft`，默认资源目录是 `C:\Users\66ccff\.lunarclient\shared\assets`；`--natives` 为空时自动选择缓存中 `natives` 下的第一个目录。

典型用法：

```text
python tools/run_lunar_1889.py --jvm-arg="-javaagent:<path-to-aac-agent.jar>" --seconds 40
python tools/run_lunar_1889.py --dir <multiver-dir> --java <java.exe> --seconds 0
```

没有必需命令行参数。可覆盖的参数包括 `--dir`、`--java`、`--version`、`--username`、`--game-dir`、`--assets`、`--asset-index`、`--natives`、可重复的 `--jvm-arg`、`--seconds`（默认 40，`<= 0` 时保持游戏运行）和 `--log`。

图形环境：是，启动游戏客户端。联网：否，脚本启动本地离线缓存，不负责下载，因此缓存、资源、游戏目录和 Java 必须事先准备好。长时间运行：可，`--seconds <= 0` 时脚本打印 PID 后立即返回，游戏继续运行。

### `tools/run_cb_1889.py`

绕过 CheatBreaker Electron 启动器，直接用本地下载内容启动 1.8.9 游戏 JVM，便于测试 premain 和热 attach。脚本从 `%APPDATA%\CheatBreaker\downloads` 的版本 JSON、libraries、patch、assets 和 natives 重建 classpath，并从 CheatBreaker 设置或 JRE 目录寻找 Java。

典型用法：

```text
python tools/run_cb_1889.py --jvm-arg="-javaagent:<path-to-aac-agent.jar>" --seconds 30
python tools/run_cb_1889.py --game-dir <game-dir> --username Dev --seconds 0
```

没有必需命令行参数。可覆盖的参数包括 `--version`（默认 `1.8.9`）、`--username`、`--game-dir`（默认 `D:\Minecraft\.minecraft`）、可重复的 `--jvm-arg`、`--seconds`（默认 30，`<= 0` 时保持游戏运行）和 `--log`。脚本要求 `%APPDATA%\CheatBreaker\downloads\versions\<version>\<version>.json`、对应的 patch 文件和本地 libraries 已存在；它不下载文件。Java 优先从 CheatBreaker 设置或 `%APPDATA%\CheatBreaker\jres` 查找，找不到时使用 PATH 中的 `java`。

图形环境：是，启动游戏客户端。联网：否，脚本直接使用 CheatBreaker 的本地下载内容，不经过 Electron 登录界面。长时间运行：可，`--seconds <= 0` 时脚本打印 PID 后立即返回，游戏继续运行。

## 回归脚本

### `tools/regression/forge-1.8.9.ps1`

运行 Forge 1.8.9 AAC 回归检查。默认先执行 `gradlew.bat :aac-agent:shadowJar`，再调用 `tools/run_forge_1889.py`；随后检查 agent、AAC 和游戏输出日志中的启动、桥接、overlay、tick 证据。

典型用法：

```powershell
powershell -ExecutionPolicy Bypass -File tools/regression/forge-1.8.9.ps1
powershell -ExecutionPolicy Bypass -File tools/regression/forge-1.8.9.ps1 -SkipBuild -Seconds 60 -Classpath cp-forge.txt -Assets <assets> -GameDir <game-dir> -Natives <natives>
```

参数：`-Seconds`（默认 25，`ValidateRange(1, 3600)`）、`-Jar`（默认 `modules\aac-agent\build\libs\aac-agent.jar`）、`-SkipBuild`、`-Classpath`（默认 `cp-forge.txt`）、`-Assets`（默认 `D:\MC\assets`）、`-GameDir`（默认 `D:\MC\forge`）、`-Natives`（默认 `D:\MC\forge\natives`）。

运行前需要 Python、可执行的 `gradlew.bat`（除非使用 `-SkipBuild`）、agent JAR、Forge classpath 文件，以及已准备好的 assets、游戏目录和 natives。脚本通过 `python` 调用 `tools/run_forge_1889.py`，并把 `-Jar` 作为 `-javaagent` 传入。未使用 `-SkipBuild` 时 Gradle 依赖未缓存可能访问网络；脚本会检查 agent、AAC 和游戏日志中的启动、Forge hook、bridge、overlay、tick 证据，日志位于 `%USERPROFILE%\.aac\logs` 和 `%TEMP%`。图形环境：是，启动 Forge 客户端。长时间运行：可，默认运行 25 秒，`-Seconds` 最大 3600 秒。

### `tools/regression/lunar-1.8.9.ps1`

运行 Lunar Client 1.8.9 AAC 回归检查。默认先执行 `gradlew.bat :aac-agent:shadowJar`，再调用 `tools/run_lunar_1889.py`，并检查 agent、AAC 和游戏输出日志中的 Lunar 环境、桥接、overlay、tick 证据。

典型用法：

```powershell
powershell -ExecutionPolicy Bypass -File tools/regression/lunar-1.8.9.ps1
powershell -ExecutionPolicy Bypass -File tools/regression/lunar-1.8.9.ps1 -SkipBuild -Seconds 60 -Jar <aac-agent.jar>
```

参数：`-Seconds`（默认 25，`ValidateRange(1, 3600)`）、`-Jar`（默认 `modules\aac-agent\build\libs\aac-agent.jar`）、`-SkipBuild`。该脚本没有 `-Classpath`、`-Assets`、`-GameDir`、`-Natives` 或 Java 路径参数；它固定把进程 `JAVA_HOME` 临时设为 `D:\jdk17`，因此需要 `D:\jdk17\bin\java.exe`，并使用 `tools/run_lunar_1889.py` 的默认 Lunar 缓存、游戏目录和资源目录。

运行前需要 Python、可执行的 `gradlew.bat`（除非使用 `-SkipBuild`）、agent JAR、Lunar 离线缓存以及默认游戏目录和资源目录。未使用 `-SkipBuild` 时 Gradle 依赖未缓存可能访问网络；脚本会检查 agent、Lunar 环境、AAC 和游戏日志中的启动、hook、bridge、overlay、tick 证据，日志位于 `%USERPROFILE%\.aac\logs` 和 `%TEMP%`。图形环境：是，启动 Lunar 客户端。长时间运行：可，默认运行 25 秒，`-Seconds` 最大 3600 秒。

### `tools/check_all.py`

依次检查 `tools/` 下所有 `.py` 文件的 Python 语法，运行 `test_tools.py`、`verify_profiles.py`、`check_i18n.py`、`check_links.py`、`check_docs.py`、轻量 Java 源码静态检查、`scan_detection.py` 报告扫描，以及 agent JAR 校验。Python 语法检查使用当前 Python 解释器，不检查 `.ps1` 文件。`test_tools.py` 使用当前 Python 解释器运行 unittest 回归测试；成功时汇报测试数量和结果，失败时显示测试输出并标记为 `FAIL`。若 `modules/aac-agent/build/libs/aac-agent.jar` 存在，会以非严格 JSON 报告模式运行 `scan_detection.py`，只显示各类别和总数摘要；发现特征记为 `PASS-INFO`，不因此判失败。JAR 不存在时该扫描记为 `SKIP`。同一 JAR 存在时还会运行 `verify_agent_jar.py`；若不存在则记为 `SKIP` 并提示先构建 `:aac-agent:shadowJar`。静态检查会报告 `modules/aac-core/src/main/java` 中含非 ASCII 字符的文件与行号（最多 20 条，作为警告），检查 `Modules.ids()` 无重复 ID，并按 `ModulesTest.SPEC` 核对 `createAll()` 模块构造顺序、模块 ID、`ids()` 顺序和各模块源码中的类别。默认跳过 Gradle 测试。

用法：

```powershell
python tools/check_all.py
python tools/check_all.py --skip-gradle
python tools/check_all.py --run-gradle
```

`--skip-gradle` 和 `--run-gradle` 是互斥参数；不传参数时也是跳过 Gradle。`--run-gradle` 会查找 PATH 中的 `gradle`，或使用 `GRADLE` 环境变量指定的可执行文件，然后运行 `:aac-core:test`。所有已运行步骤成功且没有 FAIL 时退出码为 `0`；任一步骤失败时为 `1`。JAR 不存在的 `SKIP` 不会导致失败。

### `tools/check_links.py`

扫描仓库根目录的 `README.md` 和 `docs/*.md`，检查 Markdown 相对链接（包括图片链接）指向的文件或目录是否存在。脚本忽略三反引号代码块、行内代码、HTTP(S)、`mailto:`、纯锚点和绝对路径；解析相对路径时会去掉 `#anchor`。输出缺失项的 `文件:行号 -> target` 和本地链接总数，全部通过时退出码为 `0`，发现缺失时为 `1`。

```powershell
python tools/check_links.py
```

### check_docs.py

用 Python 3 读取 `Modules.java` 中 `ids()` 的模块数量和 `en_us.json` 的顶层键数，逐行核对 `docs/*.md` 中明确写出的当前总数。脚本只读文件，默认跳过历史记录 `CHANGELOG.md` 和 `VERIFICATION_LOG.md`。

```powershell
python tools/check_docs.py
python tools/check_docs.py --readme
python tools/check_docs.py --exclude FAQ.md --exclude ROADMAP.md
```

`--readme` 额外核对仓库根目录 `README.md` 中的中英文模块总数。可重复使用 `--exclude 文件名` 跳过其他文档。检查规则聚焦注册总数、模块分类表合计和语言键总数，避免把预设启用数或待接线数当成模块总数。

通过时输出 `PASS`，退出码为 `0`。发现可疑数字时按 `文件:行号: 原文` 列出位置，并注明文档值和实际值。发现不一致或读取、解析失败时输出 `FAIL`，退出码为 `1`。

### `tools/verify_agent_jar.py`

验证 AAC agent 的 shadow JAR 是否可以作为 Java agent 使用。默认检查 `modules/aac-agent/build/libs/aac-agent.jar`，也可以用 `--jar` 指定其他 JAR：

```powershell
python tools/verify_agent_jar.py
python tools/verify_agent_jar.py --jar <aac-agent.jar>
```

脚本检查 JAR 是否存在、`META-INF/MANIFEST.MF` 中的 `Premain-Class` 和 `Agent-Class`、可选的 `Can-Retransform-Classes`，以及 `AacAgent`、`Hooks`、`GameRuntime`、`CoreBridge`、`VanillaBridge` 和 `CbBridge` 类文件。它还会拒绝 `.java` 源文件和明显的 `*Test.class`。JAR 不存在时会提示先运行 `.\gradlew.bat :aac-agent:shadowJar`；检查失败退出码为 `1`，通过时退出码为 `0`，并打印 JAR 大小和条目数。

## 热 attach 工具

### `tools/attach_agent.py`

用 JDK 17 的 Attach API 把 AAC agent 加载到已运行的 Java 客户端。脚本会在 `tools/attach/build` 中自动编译 `tools/attach/Attach.java`；源文件更新或类文件缺失时重新编译。默认使用 `D:\jdk17\bin\java.exe` 和同目录的 `javac.exe`，agent 默认是 `modules/aac-agent/build/libs/aac-agent.jar`。

先用任一个 `run_*.py` 启动客户端，不传 `-javaagent`，并把 `--seconds` 设为 `0`，脚本会打印 PID 并让进程继续运行：

```powershell
python tools/run_vanilla_1889.py --java D:\JDK8\bin\java.exe --cp E:\AAC\cp-vanilla.txt --assets D:\MC\assets --game-dir D:\MC\vanilla --natives D:\MC\vanilla\natives --seconds 0
python tools/run_forge_1889.py --java D:\JDK8\bin\java.exe --cp E:\AAC\cp-forge.txt --assets D:\MC\assets --game-dir D:\MC\forge --natives D:\MC\forge\natives --optifine --seconds 0
python tools/run_lunar_1889.py --java D:\jdk17\bin\java.exe --seconds 0
python tools/run_cb_1889.py --seconds 0
```

使用输出的 PID attach：

```powershell
python tools/attach_agent.py --pid <PID>
python tools/attach_agent.py --pid <PID> --jar <agent.jar> --args "optional-agent-args"
```

`Attach.java` 底层执行 `VirtualMachine.attach(pid).loadAgent(jar, args)`，成功或失败时都会打印消息和退出码。JDK 17 可以 attach 同用户权限下的 JDK 8 或 JDK 17 目标进程；JDK 8 需使用完整 JDK 并提供 `tools.jar`，JDK 17 则自带 `jdk.attach`。也可用 `--java` 和 `--javac` 覆盖默认路径。

失败时先确认目标 PID 仍在运行、agent JAR 已通过 `.gradlew.bat :aac-agent:shadowJar` 生成，以及当前命令使用的是完整 JDK。`Unable to open socket file` 或权限错误通常表示 attach 者与目标进程不是同一用户；`AttachNotSupportedException` 则需确认 PID 对应 Java 客户端且进程尚未退出。

### `tools/scan_detection.py`

扫描 agent JAR 中的类路径、class 文件 ASCII 字符串常量和 manifest，并可用 `--source` 额外扫描 `aac-agent` 与 `aac-game` 的 Java 主源码。结果按 property keys、class paths、log strings、manifest attrs 分类；已知明文属性键标为“需处理”，其余明显特征标为“已接受风险”。默认是报告模式，发现特征仍返回 `0`；`--strict` 在发现明文 AAC 属性键时返回 `1`，读取错误或 JAR 不存在返回 `2`。源码模式不替代 JAR 扫描，仍要求目标 JAR 存在。

```powershell
python tools/scan_detection.py
python tools/scan_detection.py --source
python tools/scan_detection.py --jar <aac-agent.jar> --json
python tools/scan_detection.py --strict
```

默认 JAR 为 `modules/aac-agent/build/libs/aac-agent.jar`；若缺失，先运行 `.\gradlew.bat :aac-agent:shadowJar`。当前产物仍包含 `aac.runtime` 等明文属性键，因此 `--strict` 会按设计报告 FAIL/退出码 `1`；这属于待处理风险记录，不表示普通报告扫描失败。类路径、日志标记和 agent manifest 属性按审计记录列为已接受的可观察风险。该脚本是明显标记清单，不证明产物没有其他可检测面。
