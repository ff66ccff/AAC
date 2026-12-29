# AAC Launcher

`aac-launcher` 是给用户使用的命令行热注入工具。它通过 JDK 自带的
`com.sun.tools.attach.VirtualMachine` 把 AAC agent 加载到已经运行的 Minecraft Java 进程。
目标机器需要使用完整 JDK；精简 JRE 可能没有 attach API。

## 用法

列出当前 JVM，并标记名称看起来像 Minecraft 的进程：

```text
java -jar aac-launcher.jar list
1234	java ... net.minecraft.client.main.Main	[Minecraft candidate]
5678	GradleDaemon
```

向指定进程注入：

```text
java -jar aac-launcher.jar attach 1234 --jar ../agent/aac-agent-0.1.0.jar --agent-args aac.agent
attached to 1234 -> C:\AAC\agent\aac-agent-0.1.0.jar (ok)
```

自动注入唯一的疑似 Minecraft 进程：

```text
java -jar aac-launcher.jar auto
```

省略 `--jar` 时依次检查系统属性 `aac.agent.jar`、环境变量 `AAC_AGENT_JAR`、
launcher 上级目录的 `agent/aac-agent-*.jar`，以及 launcher 同目录的 `agent/*.jar`。
显式 `--jar` 优先；`*-sources.jar` 和 `*-javadoc.jar` 会被排除。

## 退出码

| 退出码 | 含义 |
| ---: | --- |
| 0 | 命令成功 |
| 1 | 命令或参数错误 |
| 2 | 指定 PID 不存在于 JVM 列表 |
| 3 | JDK attach API 不可用或 attach/load 失败 |
| 4 | 没有找到 agent jar |
| 5 | `auto` 找到 0 个或多个候选进程 |

热注入只作用于已经运行的 JVM，游戏通常不需要重启。重启器或冷启动方式会
在启动命令中加入 `-javaagent:...`，由 `premain` 在 JVM 启动阶段加载；它适合
需要从最早类加载阶段开始工作的场景，但必须重新启动游戏。launcher 使用的入口
是 agent 的 `agentmain`，参数原样传给 agent。

## 原生注入与官方启动器

Lunar Home 启动器传入 `-XX:+DisableAttachMechanism` 且不可改启动参数时，先由启动器进入游戏，再用 `python tools\native_inject.py --pid <游戏 JVM PID>`（或 `attach_agent.py --pid <PID>` 自动回退）完成注入；不要把 Electron 启动器进程 PID 当成游戏 JVM。实现与验证见 [NATIVE_INJECTION.md](NATIVE_INJECTION.md)。
