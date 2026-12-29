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
| CB 聊天命令 hook | CB 尚未接入聊天 hook，本地聊天命令未验证。 |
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

2026-12-29 在本地 Windows 开发环境中使用 Python 3.13.14、JDK 21.0.11 和 Gradle 8.10.2 完成校验。以下命令均可在仓库根目录重复执行。本次 Gradle 测试在仓库外的临时源码副本中运行，未启动游戏客户端。

| 命令 | 本地结果 |
| --- | --- |
| `python tools/check_all.py` | 首次通过。复查时 `docs/CB_FINDINGS.md` 缺失，361 处相对链接中有 10 处指向该文件，导致 `check_links.py` 和总检查失败。其余检查通过，Java 静态检查提示 `EventDetector.java` 第 9–11 行含非 ASCII 字符。默认跳过 Gradle 测试。 |
| `python tools/check_docs.py` | 首次检查 42 份文档，复查 41 份，均通过。文档中的模块总数（99）和翻译键总数（438）与源码一致。默认跳过 `CHANGELOG.md` 和 `VERIFICATION_LOG.md`。 |
| `python tools/verify_profiles.py` | 5 个预设档案的结构、模块 ID 和设置 ID 均通过校验。 |
| `python tools/check_i18n.py` | 中英文语言文件各有 438 个键，键集合一致。99 个模块的 198 个名称和说明键、133 个设置键均无缺失。 |
| `gradle :aac-core:test :aac-game:test :aac-agent:test` | `BUILD SUCCESSFUL`。三个模块分别通过 1301、47、14 个测试用例，共 1362 个，无失败、错误或跳过。 |
