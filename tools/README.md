# mcclasspath

用 Python 3.13（Windows）运行：

```text
python tools/mcclasspath.py --version-json <path/to/1.8.9.json> --libraries-dir <.../libraries> --client-jar <.../1.8.9.jar> --out <classpath.txt> --os windows --arch x86_64
python tools/mcclasspath.py --version-json <path/to/1.8.9.json> --libraries-dir <.../libraries> --out <classpath.txt> --use-downloads-path --extra <extra.jar>
python tools/mcclasspath.py --version-json <path/to/1.8.9.json> --libraries-dir <.../libraries> --client-jar <.../1.8.9.jar> --out <classpath.txt> --strict
```

输出示例：

```text
C:\\minecraft\\libraries\\com\\example\\demo\\1.0\\demo-1.0.jar
# natives C:\\minecraft\\libraries\\com\\example\\native\\1.0\\native-1.0-natives-windows-64.jar
C:\\minecraft\\versions\\1.8.9\\1.8.9.jar
C:\\minecraft\\extra.jar
```

测试命令：

```text
python -m unittest tests/test_mcclasspath.py
```

## 工具一览

### `mcclasspath.py`

读取 Minecraft 版本 JSON，解析 libraries，并生成供启动脚本使用的 classpath 文件。可选加入客户端 jar、额外 jar，或用 `--strict` 在缺少 jar 时返回失败：

```text
python tools/mcclasspath.py --version-json <1.8.9.json> --libraries-dir <libraries> --client-jar <1.8.9.jar> --out cp.txt --os windows --arch x86_64
```

### `build_mappings.py`

把 MCP CSV、Forge SRG 文件和可选的客户端 jar 合并为 mapping TSV。`--jar` 用于扫描类层级信息：

```text
python tools/build_mappings.py --mcp <mcp-dir> --srg <joined.srg> --jar <1.8.9.jar> --out mapping/1.8.9
```

### `cb_map.py` / `cb_build_table.py`

这两个脚本用于生成 CheatBreaker 映射表。`cb_map.py` 从补丁 jar 生成 MCP 类名到 CheatBreaker 类名的 TSV；`cb_build_table.py` 从同一个补丁 jar 生成 AAC 使用的结构化表目录：

```text
python tools/cb_map.py --patch <1.8.9.patch> --out mapping/1.8.9/cb_names.tsv
python tools/cb_build_table.py --patch <1.8.9.patch> --out mapping/1.8.9
```

### `run_cb_1889.py`

绕过 CheatBreaker 的 Electron 启动器（它需要登录与界面点击），直接用其自带的 Java 25 JRE 启动 1.8.9 游戏 JVM（入口 `Start`），便于自动化测试 `premain` 与热 attach。脚本会从 `%APPDATA%\CheatBreaker\downloads\versions\1.8.9\1.8.9.json` 重建 classpath，并补齐 CB 需要的 `--installationID` / `--websocketToken` / `--launcherVersion` 参数：

```text
python tools/run_cb_1889.py --seconds 30 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar
python tools/run_cb_1889.py --seconds 0
```

（注意：若当前 shell 继承了 `ELECTRON_RUN_AS_NODE=1`，CheatBreaker.exe 会以 node 模式启动并立刻退出；脚本内的 `clean_env()` 会移除该变量。）

### `run_lunar_1889.py`

用 JDK 17 直接启动 Lunar Client 1.8.9 的离线缓存（Genesis 入口，默认目录 `%USERPROFILE%\.lunarclient\offline\multiver`），用于自动化测试 `premain` 与热 attach：

```text
python tools/run_lunar_1889.py --seconds 40 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar
python tools/run_lunar_1889.py --seconds 0
```

脚本默认使用 `%JAVA_HOME%\bin\java.exe`（可用 `--java` 覆盖），并自动选择 `natives` 下第一个目录。注意：Lunar 的 Genesis 加载器会把其 classpath 上的类烘焙进 `cache/*/bake.zip` 复用，因此 AAC 在 Lunar 宿主上不会把 agent JAR 加入 `java.class.path`；如果更新 agent 后仍看到旧版类被加载，可删除 `multiver\cache\72c13d03` 后重试。

### `run_vanilla_1889.py` / `run_forge_1889.py`

这两个脚本用于本地启动 Minecraft 1.8.9。前者启动原版客户端，后者启动 Forge；两者都支持重复传入 `--jvm-arg`，也支持 `--optifine`。传入 `--seconds 0` 时脚本会打印游戏 PID 后立即返回，让游戏继续常驻：

```text
python tools/run_vanilla_1889.py --cp cp.txt --assets <assets> --game-dir <game-dir> --natives <natives> --jvm-arg='-javaagent:<path-to-aac-agent.jar>' --seconds 0
python tools/run_forge_1889.py --cp cp.txt --assets <assets> --game-dir <game-dir> --natives <natives> --optifine --seconds 0
```

需要在启动阶段加载 agent 时，把 `-javaagent:...` 作为 `--jvm-arg` 传入；如果要对已经运行的本机 MC 进程热注入，可以先用脚本输出的 PID，再使用 launcher：

```text
java -jar aac-launcher.jar attach <PID> --jar <path-to-aac-agent.jar> --agent-args aac.agent
```

也可以先运行 `java -jar aac-launcher.jar list` 查找 Minecraft PID，或使用 `java -jar aac-launcher.jar auto` 自动注入唯一的候选进程。launcher 需要完整 JDK 提供的 Attach API。

## 快速命令速查

生成 1.8.9 映射（`--mcp` 指向含 `methods.csv` 和 `fields.csv` 的目录）：

```text
python tools/build_mappings.py --mcp <mcp-dir> --srg <joined.srg> --jar <1.8.9.jar> --out mapping/1.8.9
```

启动 Vanilla 或 Forge 1.8.9，并在启动时加载 AAC agent。`--seconds 0` 会打印 PID 后返回，游戏继续运行：

```text
python tools/run_vanilla_1889.py --cp <cp.txt> --assets <assets> --game-dir <game-dir> --natives <natives> --jvm-arg='-javaagent:<path-to-aac-agent.jar>' --seconds 0
python tools/run_forge_1889.py --cp <cp.txt> --assets <assets> --game-dir <game-dir> --natives <natives> --jvm-arg='-javaagent:<path-to-aac-agent.jar>' --seconds 0
```

启动 Lunar 1.8.9 离线缓存：

```text
$env:JAVA_HOME = 'D:\jdk17'
python tools/run_lunar_1889.py --jvm-arg='-javaagent:<path-to-aac-agent.jar>' --seconds 0
```

默认缓存目录是 `%USERPROFILE%\.lunarclient\offline\multiver`。Genesis 会把 classpath 类烘焙进缓存；不要扩展 Lunar 的 classpath 来加入 agent，使用 `-javaagent` 参数即可。更新后若仍加载旧类，可删除对应的 `multiver\cache\...` 缓存再启动。

启动 CheatBreaker 1.8.9 直连（`--seconds 0` 打印 PID 后让游戏继续运行）：

```text
python tools/run_cb_1889.py --jvm-arg=-javaagent:<path-to-aac-agent.jar> --seconds 0
```

脚本直接启动游戏 JVM，不经过 Electron 界面；它会清除环境变量 `ELECTRON_RUN_AS_NODE`，并从 CheatBreaker `settings.json` 读取 `installation_id` 传为 `--installationID`（设置缺失时使用脚本内的测试默认值）。

对已运行的游戏进程热 attach：

```text
java -jar modules/aac-launcher/build/libs/aac-launcher-0.1.0-SNAPSHOT.jar attach <pid> --jar <path-to-aac-agent.jar> --agent-args aac.agent
```

执行 launcher 的 Java 必须来自完整 JDK，以提供 Attach API。

查看运行日志与启动状态：

```text
%USERPROFILE%\.aac\logs\agent.log
%USERPROFILE%\.aac\logs\aac.log
```

前两项分别是 agent 和 AAC 日志；游戏 stdout 中出现 `[AAC] started=true ticks=...` 表示 AAC 已启动且 tick 计数在增长。各启动脚本也会把进程 stdout 写入自身 `--log` 指定的文件（CheatBreaker 和 Lunar 默认写入临时目录）。

### `verify_profiles.py`

校验 `config/profiles/*.json` 中引用的模块 id 和设置 id 是否存在于 AAC 核心模块源码。脚本按 `Modules.ids()` 与 `createAll()` 的顺序关联模块，并为每个档案列出未知模块或未知设置；全部通过时返回 0，否则返回 1：

```text
python tools/verify_profiles.py
```

### check_i18n.py

检查 AAC 的中英文语言文件、模块注册列表和模块设置的本地化覆盖情况。脚本会比较 en_us.json 与 zh_cn.json 的完整键集合，读取 Modules.ids() 中的模块 ID，并扫描模块源码中的 Setting.bool/number/mode/key/color/text 调用；设置 ID 按语言文件中的 setting.<id> 键规则检查。发现缺失或多余键时返回退出码 1，全部通过时返回 0：

```text
python tools/check_i18n.py
```
