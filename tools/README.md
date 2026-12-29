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
