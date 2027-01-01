![AAC — Aether Assist Client 横幅](assets/branding/banner.svg)

# AAC — Aether Assist Client

[![CI](https://github.com/ff66ccff/AAC/actions/workflows/ci.yml/badge.svg)](https://github.com/ff66ccff/AAC/actions/workflows/ci.yml) ![里程碑：M0 完成](https://img.shields.io/badge/milestone-M0%20complete-blue) ![Minecraft：已实测 1.8.9](https://img.shields.io/badge/tested%20Minecraft-1.8.9-green) ![许可：MIT](https://img.shields.io/badge/license-MIT-lightgrey)

AAC 是面向 Java 版 Minecraft 的跨版本热注入层，以 ghost client 风格提供模块化客户端增强，通过 Java agent 在客户端启动时加载，或注入运行中的 JVM。

[English](#english) · [文档索引](#文档) · [路线图](docs/ROADMAP.md) · [功能矩阵](docs/FEATURE_MATRIX.md) · [架构文档](docs/ARCHITECTURE.md)

| 特性 | 说明 |
| --- | --- |
| 跨版本 | 从 1.8.9 开始验证，规划逐步覆盖 1.7.10–26.x。 |
| 多客户端 | 面向 Vanilla（官方）、Forge、Lunar Client、CheatBreaker 和 Fabric；实测范围见下表。 |
| 功能并集 | 以 Vape V4 与 Drip Lite 的功能并集为对齐目标。 |
| 中英双语 | 内置简体中文和英文资源，模块通过 i18n 键提供文本。 |
| 反检测性 | 关注行为拟真与最小字节码改动，不保证规避反作弊检测。 |
| 性能 | Hook 入口只做常数时间的基础判断，限制热路径上的工作量和分配。 |

## 快速开始（普通用户）

1. 打开 Minecraft 1.8.9（Vanilla / Forge + OptiFine / Lunar Client / CheatBreaker），进入世界。
2. 运行 `python tools/native_inject.py --package` 生成 `dist/AacInjector/`，然后双击 `dist/AacInjector/AacInjector.exe`（`AacInjector.exe`、`aac_inject.dll`、`aac-agent.jar` 需在同一目录）。
3. 注入器会自动识别正在运行的游戏客户端；在列表里选中它，点击 **注入所选客户端**。注入成功后会自动切回游戏。
4. 回到游戏按 **~**（波浪号/反引号，默认菜单键）打开 ClickGUI：点击模块开关功能，鼠标悬停在模块上即可在右侧调整具体参数；`Esc` 或再次按菜单键关闭。菜单底部的 `MENU: ~` 按钮可点击后按任意键修改菜单键（右键或 Delete 恢复默认）。

> 界面采用深色 shadcn/ui 风格（注入器与游戏内 ClickGUI），ClickGUI 使用平滑字体并按分辨率自适应缩放；无需手动查找 PID、无需命令行、无需重启游戏。

## 当前状态

M0 工程骨架已完成。源码注册 **99 个内置模块**（含 `duel_info` 和新增的 `no_click_delay`），分为六类：战斗 18 个、移动 16 个、渲染 25 个、物品栏 14 个、世界 8 个、HUD 18 个。按[源码接线表](docs/WIRING_STATUS.md)去重，86 个模块至少在一种客户端有游戏入口，13 个仍待接线。开发版启动时注册的模块以 [Modules.java](modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 为准。

简体中文和英文语言文件各有 **740 个 i18n 键**，两份文件的键完全一致，涵盖全部 99 个模块的名称和说明，以及设置等界面文本。键名约定和校验方法见[本地化指南](docs/LOCALIZATION.md)。

下表汇总 Minecraft 1.8.9 的冷启动（`premain`）和 JDK Attach API 历史记录。Vanilla 和 Forge + OptiFine 沿用[历史实测记录](docs/VERIFICATION_LOG.md#四客户端注入实测历史)，未记录日期。2026-12-29 的两次热 attach 均在未带 `-javaagent` 启动的进程上完成，时间为 UTC+8。

| 客户端 | 1.8.9 注入验证 | 热 attach 记录 |
| --- | --- | --- |
| Vanilla（官方） | 冷启动、热 attach 通过 | 历史实测 |
| Forge + OptiFine | 冷启动、热 attach 通过 | 历史实测，仅限组合实例 |
| CheatBreaker（CB 2026.11.0） | 冷启动、热 attach 通过 | [20:15–20:16，PID 73844](docs/VERIFICATION_LOG.md#热-attach-实测cheatbreaker-189)，`retransformed 2 class(es)`，`ticks` 92 → 289，`renders` 435 → 1335 |
| Lunar Client（Genesis 离线脚本） | 冷启动、热 attach 通过 | [20:31–20:32，PID 20080](docs/VERIFICATION_LOG.md#热-attach-实测lunar-client-189)，`retransformed 8 class(es)`，`ticks` 97 → 297，`overlays` 1147 → 3607，`renders=0` |

两次日志均有 `AAC agent installed (hot-inject)`，核心、桥接和 overlay 初始化成功。Lunar 的 `overlays` 统计 `guiRender` 回调。两次测试都未核验进世界后的 HUD、ClickGUI 或 3D 画面。Fabric、Badlion、Feather 和 1.8.9 以外的版本尚未验证，详见[兼容性矩阵](docs/COMPATIBILITY.md)。

**CB 2026.12.3 与原生热注入**　[重映射](docs/CB_REMAP_2026_12_3.md)已完成，`CbNames` 保留 2026.11.0 和 2026.12.3 两套名表。新构建的离线脚本冷启动记录确认桥接和 Overlay 初始化，`ticks`、`renders` 持续增长。[JVMTI 原生热注入](docs/NATIVE_INJECTION.md)已在最小 Java 17 JVM 和 CB 2026.12.3 离线脚本启动的 Java 25 进程验证。后者在进入单人世界后注入，未核验画面和模块操作。

**待验证**　Lunar Home 和 CB 官方启动器实机回归、Vanilla 与 Forge + OptiFine 新代码回归、进世界画面及 CB 功能手测仍待完成。

### 功能接入与验证范围

- **世界渲染**　Vanilla、Forge 和 Lunar 的 [Xray](docs/RENDER_HOOKS.md) 已通过 `CoreBridge` 接入 `renderBlockCancel` 白名单判定。开关或设置变化后尚不会自动重建区块。Chams 在 [VanillaBridge](modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java) 的 `renderEntity` 入口着色，在 `renderEntityReturn` 正常返回时恢复 GL 状态。两者均待进世界实测。
- **[ESP 与世界标记](docs/RENDER_HOOKS.md)**　上述三端已实现 Item/Storage ESP 的 2D 框、标签和连线。`renderWorldPass` 入口通过 `worldRender` 回调接入 `WorldGl`，绘制 Item/Storage ESP、Hitboxes 的 3D 包围框和 Trajectories 的预测轨迹。Bed Plates 在覆盖层投影 2D 床标签。已有 Hook 目标和投影等单测，实际画面、深度和坐标偏移待进世界验证。
- **AntiBot**　启用后，`VanillaBridge.espTargets()` 与 `CbBridge` ESP 都会过滤判定为机器人的玩家（CB 已接入 ticksExisted/玩家列表 ping/盔甲/UUID/onGround 事实）；实际过滤结果待实测。
- **[网络包 Hook](docs/NETWORK_HOOKS.md)**　单参数 `sendPacket(Packet)` 先发出 `packetSend` 通知，再调用 `packetCancel`。Blink 和 FakeLag 共用最多容纳 512 个出站包的队列，成功入队后取消原发送，满足释放条件后按入队顺序重发。`packetReceive` 仅通知入站聊天处理。联机时序和重连行为待验证。
- **[聊天命令](docs/COMMAND_HOOKS.md)**　Vanilla/OptiFine 和 Forge 的 OBF/SRG 入口支持 `.help`、`.toggle`、`.modules`、`.profile` 和 `.lang`。CB 日志确认聊天发送方法已插桩，本地命令拦截与普通聊天放行待实测。Lunar 暂无对应的 NAMED 入口。
- **CheatBreaker**　桥接按构建查找世界、界面、游戏设置和五个动作键，盔甲、药水、聊天、背包动作、AntiBot、通用网络 Hook、方块/实体/世界渲染 Hook 与 Item/Storage/Projectiles/Scoreboard 数据源均已接入（174 行映射）；实体列表内容和[准星目标信息](docs/CB_TARGET_FIELDS.md)及实际画面/联机时序仍需进世界核对。

[核心微基准](docs/BENCHMARKS.md)覆盖模块 tick、HUD 格式化和 ESP 方框投影，游戏帧时间仍需单独测量。[反作弊静态审计](docs/ANTICHEAT_CHECKLIST.md)已完成，统计线程名已改为 `Common-Cleaner`。[JAR 扫描记录](docs/ANTI_DETECTION_AUDIT.md#7-agent-jar-扫描结果2026-12-29)中剩余 7 条配置和诊断属性键命中，严格扫描返回 1。静态审计无法验证实际反作弊表现。Panic 全关、视角平滑和点击间隔抖动已实现。`aac.nolog` 可关闭文件日志，周期统计仍写入标准输出。

[参考项目审计](docs/REFERENCES.md)汇总五个仓库的设计对照与许可记录，三篇专题见 [docs/refs](docs/refs/)。其余限制与计划见[已知问题](docs/KNOWN_ISSUES.md)和[路线图](docs/ROADMAP.md)。

完整收尾状态、已完成/待办清单见 [项目状态](docs/STATUS.md)。

### HUD 与 ClickGUI

HUD 编辑器支持 **13 个可拖动控件**。游戏中需要开启对应模块才能看到控件，编辑时可以直接预览并调整布局。坐标、准星目标等内容仍需相应的游戏数据。控件与模块的对应关系见 [HUD 控件与布局](docs/HUD_WIDGETS.md)。

- **基础信息**包括 AAC 水印、坐标与朝向、已启用模块列表（TextGUI）和按键显示（Keystrokes）。按键控件显示 WASD、空格和鼠标左右键的状态，左右键分别统计每秒点击次数（CPS）。
- **状态与目标**包括药水效果、盔甲耐久、准星目标信息和雷达（Radar，默认半径 32 格）。
- **新增的 5 个控件**分别是本地时钟（Clock）、指南针（Compass）、最近命中距离（ReachDisplay）、决斗信息（DuelInfo）和好友列表（Friends，最多显示 8 人）。

ReachDisplay 和 DuelInfo 需要相应的命中记录和决斗数据。即使模块已开启，缺少数据时也只会显示 `Reach --` 或 `No duel`。

实体方框、连线和名称由 `player_esp`、`tracers`、`nametags` 等模块控制，均不计入这 13 个控件。

Vanilla、Forge + OptiFine 和 Lunar 通过 `VanillaBridge` 读取盔甲、药水、准星目标和附近玩家。CB 通过 `CbBridge` 从 `InventoryPlayer` 的四个盔甲槽读取装备和剩余耐久，从玩家的药水 `Map` 字段读取效果、等级和剩余时间。`CbBridge` 每次读取前都会先清空对应模型，再跳过空槽、空条目和已过期的效果。若读取时缺少玩家、背包或药水数据，对应模型会保持为空。

进入世界后，按 **~** 开关 ClickGUI，按 **Esc** 也能关闭。悬停在模块上查看设置，左键切换模块，右键点击开关、模式或滑块可恢复该项的默认值。菜单底部的 `MENU: ~` 按钮可点击后按任意键修改菜单键（右键或 Delete 恢复默认）。

| 功能 | 操作 |
| --- | --- |
| 搜索 | 点击 `Search...`，输入模块名称或 ID 的一部分（如 `radar`），可跨分类搜索。退格键删除字符，回车结束输入。输入框支持英文字母、数字、空格和连字符。 |
| 语言 | 点击右上角的语言代码，在简体中文与英文之间切换。 |
| 档案 | 点击 `P:` 后的档案名，先保存当前档案，再切换到下一个已有档案。关闭界面时也会保存当前档案。 |
| 按键绑定 | 点击设置栏中的方括号，按下要绑定的键。关闭 ClickGUI 后，按该键即可切换模块。 |
| HUD 编辑器 | 点击 `HUD`，用左键拖动带边框的控件。松开后布局保存到 `~/.aac/hud.json`，右键重置整个布局。 |

## 架构

```text
JVM startup (-javaagent) ------------------------> agent / premain
launcher -> Attach API -> loadAgent -------------> agent / agentmain
                                                        |
                                                        v
                           mapping + HookPlan -> transformer / Hooks
                                                        |
                                                        v
                                    game bridge / GameApi
                                                        |
                                                        v
                                    core (modules, state, i18n, human)
                                                        |
                                                        v
                                    GUI / HUD (OverlayRenderer)
```

## 快速开始

### 构建与产物

使用完整 JDK 21 构建。Gradle Wrapper 固定为 **8.10.2**；使用本地 Gradle 时也用 8.10.2。从仓库根目录运行：

```sh
./gradlew build
```

Windows 可用 `.\gradlew.bat build`。默认版本为 `0.1.0-SNAPSHOT`，可通过 `-PaacVersion=...` 覆盖。

| 产物 | 位置 |
| --- | --- |
| 自包含 agent（用于注入） | `modules/aac-agent/build/libs/aac-agent.jar`，由 `:aac-agent:shadowJar` 生成 |
| Launcher | `modules/aac-launcher/build/libs/aac-launcher-<version>.jar` |
| 发行 ZIP（`distZip`） | `build/distributions/AAC-<version>.zip`，根项目 `build` 会触发 `distZip` |

当前 `distZip` 从普通 `jar` 任务收集 agent，包内带版本号的 agent 并非自包含 JAR。本地注入请明确指定上表的 `aac-agent.jar`；若它尚未生成，可单独运行 `./gradlew :aac-agent:shadowJar`。

### 热注入与冷启动

热注入前先启动目标游戏；使用完整 JDK 运行 launcher。以下命令在仓库根目录运行，将 `1234` 替换为实际 PID。仓库构建的 launcher JAR 没有 `Main-Class`，因此用 `-cp` 指定入口类。

```sh
java -cp modules/aac-launcher/build/libs/aac-launcher-0.1.0-SNAPSHOT.jar dev.aac.launcher.AacLauncher list
java -cp modules/aac-launcher/build/libs/aac-launcher-0.1.0-SNAPSHOT.jar dev.aac.launcher.AacLauncher attach 1234 --jar modules/aac-agent/build/libs/aac-agent.jar
java -cp modules/aac-launcher/build/libs/aac-launcher-0.1.0-SNAPSHOT.jar dev.aac.launcher.AacLauncher auto --jar modules/aac-agent/build/libs/aac-agent.jar
```

`list` 列出 JVM 并标记疑似 Minecraft 进程；`attach <pid>` 注入指定进程；`auto` 只在候选进程恰好为一个时注入。更多选项与退出码见 [Launcher 文档](docs/LAUNCHER.md)。

冷启动时，在客户端的 **JVM 参数**中加入 `"-javaagent:/absolute/path/aac-agent.jar"`，放在主类或 `-jar` 之前。重启游戏后，JVM 会在启动时调用 `premain`。使用绝对路径可避免启动器切换工作目录带来的问题。

### 1.8.9 本机实测路径

下面三行是实测启动方式的可替换示例（PowerShell）：Vanilla 冷启动、Forge + OptiFine 冷启动、Forge + OptiFine 无 agent 启动后热 attach。把 Java 8、资源、实例及 natives 路径换成本机路径；先为两个实例准备每行一个 JAR 路径的 classpath 文件，可参考 [mcclasspath 用法](tools/README.md)。运行第三行后，在另一个终端执行上面的 `list` 和 `attach <pid>`。

```powershell
python tools/run_vanilla_1889.py --java D:\JDK8\bin\java.exe --cp cp-vanilla.txt --assets D:\MC\assets --game-dir D:\MC\vanilla --natives D:\MC\vanilla\natives --jvm-arg="-javaagent:$PWD/modules/aac-agent/build/libs/aac-agent.jar"
python tools/run_forge_1889.py --java D:\JDK8\bin\java.exe --cp cp-forge.txt --assets D:\MC\assets --game-dir D:\MC\forge --natives D:\MC\forge\natives --optifine --jvm-arg="-javaagent:$PWD/modules/aac-agent/build/libs/aac-agent.jar"
python tools/run_forge_1889.py --java D:\JDK8\bin\java.exe --cp cp-forge.txt --assets D:\MC\assets --game-dir D:\MC\forge --natives D:\MC\forge\natives --optifine --seconds 120
```

Lunar 1.8.9 的 Genesis 离线脚本曾通过冷启动和热 attach。[离线启动脚本修复后的复测](docs/VERIFICATION_LOG.md)已到达菜单，未进世界。Lunar Home 官方启动器仍待回归。以下示例用于冷启动。复用本机 Genesis 命令的 Java、classpath、主类和参数，只加上绝对路径的 agent JVM 参数：

```powershell
& $java "-javaagent:$agent" @genesisJvmArgs -cp $genesisCp $genesisMain @genesisGameArgs
```

## 开发

| 模块 | 职责 | 主要生产依赖 |
| --- | --- | --- |
| `aac-api` | 版本、运行环境、命名空间和平台契约 | 无 |
| `aac-mapping` | 加载 TSV、查询运行时符号及类继承关系 | `aac-api` |
| `aac-core` | 模块、设置、档案、i18n、humanization 和 `GameApi` 接口 | `aac-api`、`aac-mapping` |
| `aac-game` | 运行时事件、反射桥接、版本及客户端适配 | `aac-api`、`aac-mapping`、`aac-core` |
| `aac-agent` | Java agent 入口、hook 计划、ASM 改写与重转换 | `aac-api`、`aac-mapping`、`aac-core`、`aac-game`、ASM |
| `aac-launcher` | 进程识别、定位 agent、JDK attach CLI | JDK Attach API；无仓库模块依赖 |

- **新增模块：** 继承 `AacModule`，用 `Setting` 定义可保存的配置，把工厂条目和 ID 加入 `Modules`，让 `Modules.register(ModuleManager)` 注册该模块；补齐中英文资源和单测。`RootState.start()` 会在模块管理器为空时注册内置模块。
- **新增版本或客户端：** 用 [`tools/build_mappings.py`](tools/build_mappings.py) 生成 `mapping/<ver>/` 中的映射，更新 `HookPlan` 和 agent 的计划，再实现或扩展 `GameApi` 的桥接层。客户端专用的映射、加载器和验收步骤见 [架构文档](docs/ARCHITECTURE.md)。

### 本地校验与 CI

推送代码或发起、更新拉取请求时，[CI](.github/workflows/ci.yml) 会先运行 `./gradlew build`，再运行 `python tools/check_all.py`。在本地，从仓库根目录运行以下两条命令，即可分别执行快速检查和三个模块的单元测试。

```sh
python tools/check_all.py
gradle :aac-core:test :aac-game:test :aac-agent:test
```

`check_all.py` 按以下顺序执行检查，默认跳过 Gradle。加上 `--run-gradle` 只会额外运行 `:aac-core:test`。

| 检查项 | 检查范围 |
| --- | --- |
| Python 语法与 `test_tools.py` | 检查工具脚本语法并运行工具测试。 |
| `verify_profiles.py` | 校验预设档案的结构、模块 ID 和设置 ID。 |
| `verify_cb_mapping.py` | 核对 CB 映射与源码。缺少旧版或新版补丁时跳过类文件比对。 |
| `check_i18n.py` | 比对中英文语言文件的键集合，检查模块名称、说明和设置所需的翻译键是否齐全。 |
| `check_links.py` | 检查 README 和 `docs/*.md` 中的相对链接，包括图片链接。 |
| `check_docs.py` | 核对 `docs/*.md` 中的模块总数和语言键数，默认跳过 `CHANGELOG.md` 和 `VERIFICATION_LOG.md`。 |
| Java 源码静态检查 | 检查模块 ID 是否重复，核对注册顺序和分类。对 `modules/aac-core/src/main/java` 下 Java 文件中的非 ASCII 字符仅发出警告。 |
| `scan_detection.py` 与 `verify_agent_jar.py` | 有自包含 agent JAR 时运行报告模式扫描和 JAR 校验，缺少 JAR 时跳过。 |

使用 Gradle Wrapper 时，将第二条命令中的 `gradle` 换成 `./gradlew`（Windows 下用 `.\gradlew.bat`）。要运行全部测试，可用 `./gradlew test`。

修改 README 后，可另行运行 `python tools/check_docs.py --readme` 核对中英文段落中的模块总数。README 中的语言键数和 HUD 控件数需单独核对。

要统计各子项目的测试类文件数，可在仓库根目录运行以下命令。

```sh
python -c "from pathlib import Path; print(len(list(Path('modules').glob('*/src/test/java/**/*Test.java'))))"
```

## 功能范围

[功能矩阵](docs/FEATURE_MATRIX.md) 记录与 Vape V4、Drip Lite 的对齐目标。下表列出各类的代表功能，不代表已交付。

| 类别 | 代表功能 |
| --- | --- |
| 战斗 / Combat | Aim Assist、Auto Clicker、Hit Select、W-Tap |
| 移动 / Movement | Strafe、Bridge Assist、No Jump Delay |
| 渲染 / Render | Player ESP、Name Tags、Fullbright |
| 世界与工具 / World & Utility | Auto Tool、Fast Place、Panic |
| 物品栏 / Inventory | Auto Armor、Inventory Manager、Refill |
| 常规辅助与 HUD / Legit & HUD | Freelook、KeyStrokes、FPS、Profiles |

## 反检测与性能设计

- **Humanization 数学层：** 将点击节奏、视角轨迹与抖动模型放在独立、可测试的核心层；这些模型不代表通过任何反作弊验证。
- **字节码改写**　ASM 在匹配的方法中插入 hook。普通通知保留原有控制流，取消判定可使方法提前返回。
- **冷、热共用入口：** 将 agent JAR 挂载到 bootstrap class loader 的搜索路径；热注入对已加载且可修改的目标类调用 `retransformClasses`，其余目标等到加载时处理。
- **热路径预算：** 每 tick 的入口判断保持 O(1)，模块分派的开销随注册数量增长。避免每帧分配是设计目标；当前进入世界后模块调度仍会建立快照，反射转发也仍在热路径上。

## 目录结构

```text
AAC/
|-- README.md
|-- settings.gradle.kts
|-- build.gradle.kts
|-- gradle/wrapper/
|-- assets/branding/
|   +-- banner.svg
|-- docs/
|-- mapping/
|   +-- 1.8.9/
|-- modules/
|   |-- aac-api/
|   |-- aac-mapping/
|   |-- aac-core/
|   |-- aac-game/
|   |-- aac-agent/
|   +-- aac-launcher/
|-- tools/
|-- CONTRIBUTING.md
|-- CODE_OF_CONDUCT.md
+-- LICENSE
```

## 文档

### 使用与配置

| 文档 | 内容 |
| --- | --- |
| [使用示例](docs/EXAMPLES.md) | 演示如何切换模块、创建个人档案、布置 HUD 和绑定按键。 |
| [启动器](docs/LAUNCHER.md) | 列出启动器的命令、参数和退出码。 |
| [原生热注入](docs/NATIVE_INJECTION.md) | 区分最小 JVM、CB 离线脚本进程与官方启动器的验证范围。 |
| [配置与档案](docs/CONFIGURATION.md) | 说明用户文件的位置、档案 JSON 字段和预设内容。 |
| [场景与预设](docs/LOADOUTS.md) | 按游戏场景比较预设档案和模块组合。 |
| [模块参考](docs/MODULES.md) | 按模块查阅功能、设置和默认值。 |
| [按键指南](docs/KEYBINDS.md) | 介绍全局快捷键、模块按键绑定和键码。 |
| [ClickGUI 与 HUD](docs/GUI.md) | 说明界面布局、鼠标操作和键盘输入。 |
| [HUD 控件与布局](docs/HUD_WIDGETS.md) | 列出各控件对应的模块、显示条件和布局规则。 |
| [升级指南](docs/UPGRADING.md) | 说明升级前如何备份用户数据，以及升级后如何检查档案兼容性。 |
| [常见问题](docs/FAQ.md) | 解答安装、使用和兼容性方面的常见疑问。 |
| [故障排查](docs/TROUBLESHOOTING.md) | 按症状查找启动失败、命令无效或 HUD 不显示的原因及相关日志。 |
| [中英术语表](docs/GLOSSARY.md) | 对照查询模块、界面和运行时术语的中英文名称与含义。 |

### 功能与版本

| 文档 | 内容 |
| --- | --- |
| [兼容性矩阵](docs/COMPATIBILITY.md) | 按客户端列出 Minecraft 1.8.9 各项功能的支持情况。 |
| [功能矩阵](docs/FEATURE_MATRIX.md) | 对照列出目标功能及其实现进度。 |
| [模块接入状态](docs/WIRING_STATUS.md) | 按源码列出模块已接入的游戏接口和回调。 |
| [功能缺口](docs/GAP_ANALYSIS.md) | 按优先级梳理待接入的功能和待验证的行为。 |
| [已知问题](docs/KNOWN_ISSUES.md) | 汇总当前版本的功能限制和未解决的问题。 |
| [游戏内验证计划](docs/IN_WORLD_TEST_PLAN.md) | 按客户端列出已有接线的游戏内验证步骤与判定边界。 |
| [路线图](docs/ROADMAP.md) | 介绍各阶段的开发目标和里程碑进度。 |
| [变更记录](docs/CHANGELOG.md) | 按更新批次记录功能、修复和测试变化。 |

### 开发与验证

| 文档 | 内容 |
| --- | --- |
| [开发指南](docs/DEVELOPMENT.md) | 介绍开发环境、项目结构、构建和测试命令。 |
| [架构](docs/ARCHITECTURE.md) | 说明各层职责及事件从游戏传到模块和界面的过程。 |
| [核心 API](docs/API.md) | 提供模块注册、生命周期和游戏接口的参考说明。 |
| [状态模型与持久化](docs/STATE_MODELS.md) | 对照 JSON 示例说明界面布局、模块设置与档案的保存和恢复规则。 |
| [游戏桥接](docs/BRIDGE.md) | 说明各客户端如何向核心模块提供游戏数据和操作。 |
| [运行协议](docs/PROTOCOL.md) | 说明 agent 入口、配置和运行时事件分发约定。 |
| [聊天命令](docs/COMMAND_HOOKS.md) | 说明聊天命令的处理流程、反馈去向和客户端支持范围。 |
| [渲染回调](docs/RENDER_HOOKS.md) | 区分已接入的渲染回调和计划中的世界渲染功能。 |
| [本地化](docs/LOCALIZATION.md) | 介绍翻译键命名、语言切换和缺失翻译的回退规则。 |
| [反检测设计](docs/ANTI_DETECTION.md) | 说明行为拟真模型的设计和验证范围。 |
| [反检测审计](docs/ANTI_DETECTION_AUDIT.md) | 记录源码核对、[静态扫描脚本](tools/scan_detection.py)的 JAR 扫描结果和未解决的问题。 |
| [网络包 Hook](docs/NETWORK_HOOKS.md) | 说明出入站通知、出站取消判定及 Blink / FakeLag 的排队和重发条件。 |
| [参考项目审计](docs/REFERENCES.md) | 记录参考仓库、许可证、设计对照和代码借鉴边界。 |
| [反检测技术核对](docs/refs/ANTI_DETECTION_TECHNIQUES.md) | 记录参考项目源码核对、可验证行为和工程风险。 |
| [DarkClient 与 OpenCommunity 源码对照](docs/refs/DARK_OPENCOMMUNITY.md) | 对照网络入口、回调契约、就绪状态和许可证边界。 |
| [RiptermsGhost、Mujina 源码对照](docs/refs/RIPTERMS_MUJINA.md) | 对照注入、转换器、签名校验和复用许可边界。 |
| [性能与测量](docs/PERFORMANCE.md) | 解释 tick 间隔和渲染回调计数的含义，并列出基准测试计划。 |
| [核心微基准](docs/BENCHMARKS.md) | 说明三项独立 JVM 微基准的测量方法、局限和当前结果。 |
| [测试与集成验证](docs/TESTING.md) | 列出测试覆盖范围和集成验证步骤。 |
| [冒烟测试](docs/SMOKE_TEST.md) | 说明如何核对冷启动、热 attach 和界面绘制结果。 |
| [客户端回归](docs/CLIENT_REGRESSION.md) | 说明如何运行 Forge 和 Lunar 的回归脚本并检查日志。 |
| [实测记录](docs/VERIFICATION_LOG.md) | 汇总四种环境的历史记录，附 CB 和 Lunar 的冷启动、热 attach 日志及采样结果。 |
| [发布前检查清单](docs/RELEASE_CHECKLIST.md) | 列出发布前需要完成的构建、自动检查和客户端验证。 |

### CheatBreaker 1.8.9

| 文档 | 内容 |
| --- | --- |
| [CB 2026.12.3 重映射](docs/CB_REMAP_2026_12_3.md) | 记录两套构建名表、校验方法和离线冒烟结果。 |
| [适配调查汇总](docs/CB_FINDINGS.md) | 汇总已确认的字段、游戏入口和主循环信息。 |
| [接入计划](docs/CB_WIRING_PLAN.md) | 列出已完成的桥接工作、待办事项和验收顺序。 |
| [更新指南](docs/CB_UPDATE_GUIDE.md) | 说明客户端更新后需要复核的映射和适配项。 |
| [按键状态](docs/CB_KEYBINDING.md) | 说明五个动作键的绑定范围和待验证的按键状态。 |
| [玩家状态与帧率](docs/CB_FIELDS_MORE.md) | 整理生命值、受击计时和帧率等字段的分析结果。 |
| [世界与实体列表](docs/CB_FIELDS_WORLD.md) | 对照世界对象和实体列表字段检查当前桥接实现。 |
| [实体集合核查](docs/CB_WORLD_ENTITIES.md) | 汇总各实体集合的静态分析结果和待实测项。 |
| [盔甲与药水](docs/CB_ARMOR_POTIONS.md) | 说明 HUD 显示装备耐久和药水效果所需的数据。 |
| [准星目标](docs/CB_TARGET_FIELDS.md) | 列出准星目标的候选字段和仍需在游戏中确认的内容。 |
| [聊天发送调查](docs/CB_CHAT_HOOK.md) | 记录 CB 聊天 hook 的接入依据，以及本地命令和普通聊天仍待完成的实机验证。 |

## 贡献与许可

提交改动前请阅读 [贡献指南](CONTRIBUTING.md) 和 [行为准则](CODE_OF_CONDUCT.md)。项目采用 [MIT 许可](LICENSE)。

**免责声明：** AAC 仅用于学习与个人使用，请遵守各服务器的规则。

## English

AAC (Aether Assist Client) is a modular enhancement layer for Minecraft: Java Edition, designed for cross-version injection in the style of a ghost client. Its Java agent can load at startup or attach to an existing JVM. AAC targets the combined feature sets of Vape V4 and Drip Lite and ships English and Simplified Chinese locale files.

### Status

The M0 foundation is complete. The source registers **99 built-in modules**, including `duel_info` and the new `no_click_delay`, across six categories (18 Combat, 16 Movement, 25 Render, 14 Inventory, 8 World, and 18 HUD). The [wiring review](docs/WIRING_STATUS.md) found game entry points for 86 modules on at least one client. The remaining 13 still need integration. See [Modules.java](modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) for the development build registry.

Each locale has **740 i18n keys**, including names and descriptions for all 99 modules and the remaining interface settings and text.

Four Minecraft 1.8.9 setups have historical records for cold start (`premain`) and JDK Attach API tests. Vanilla and Forge + OptiFine are covered by [undated historical records](docs/VERIFICATION_LOG.md#四客户端注入实测历史). Two hot-attach tests passed on December 29, 2026 (UTC+8).

| Client | Time and PID | Hot-attach evidence |
| --- | --- | --- |
| [CheatBreaker 2026.11.0](docs/VERIFICATION_LOG.md#热-attach-实测cheatbreaker-189) | 20:15–20:16, PID 73844 | `retransformed 2 class(es)`, `ticks` 92 → 289, `renders` 435 → 1335 |
| [Lunar Client (Genesis)](docs/VERIFICATION_LOG.md#热-attach-实测lunar-client-189) | 20:31–20:32, PID 20080 | `retransformed 8 class(es)`, `ticks` 97 → 297, `overlays` 1147 → 3607, `renders=0` |

Both clients initialized the core, bridge, and overlay. Lunar’s `overlays` count tracks GUI callbacks. Neither run verified in-world HUD, ClickGUI, or 3D rendering. See [Compatibility](docs/COMPATIBILITY.md) for untested clients and versions.

The [CB 2026.12.3 remap](docs/CB_REMAP_2026_12_3.md) retains the 2026.11.0 mapping. An offline cold start on 2026.12.3 confirmed bridge and overlay initialization and increasing callback counts. [Native JVMTI injection](docs/NATIVE_INJECTION.md) was verified on a minimal Java 17 JVM and a Java 25 CB 2026.12.3 process started by the offline script. The CB process was already in a single-player world when injected. A separate Lunar offline retest reached the menu. In-world visual and functional checks remain open, along with regression tests on Lunar Home, the official CB launcher, Vanilla, and Forge + OptiFine.

- **Rendering** on Vanilla, Forge, and Lunar includes [Xray filtering](docs/RENDER_HOOKS.md) via `renderBlockCancel` and Chams coloring via `renderEntity` with GL state restoration on normal `renderEntityReturn`. Automatic chunk rebuilds after Xray settings change are pending. AntiBot filters the ESP player list in `VanillaBridge`.
- **[ESP and world markers](docs/RENDER_HOOKS.md)** include 2D overlays for Item and Storage ESP. The `worldRender` callback at `renderWorldPass` draws 3D boxes for both modules and Hitboxes, plus predicted paths for Trajectories. Bed Plates projects 2D labels. Unit tests cover hook targets and projection logic. In-world visuals, depth, and alignment remain unverified.
- **[Network hooks](docs/NETWORK_HOOKS.md)** notify `packetSend` before `packetCancel` for single-argument sends. Blink and FakeLag share a 512-packet outbound queue. Only queued requests are canceled by the bridge and replayed in FIFO order when ready. `packetReceive` covers inbound chat only. Live network behavior remains unverified.
- **Chat and CB support** include local commands on Vanilla/OptiFine and Forge. Lunar lacks the corresponding chat hook. CB’s chat hook was patched, with command handling still unverified. CB reads key bindings, armor, and potions. Entity lists and crosshair targets need in-world checks. CB lacks general packet hooks and world rendering hooks.

[Core benchmarks](docs/BENCHMARKS.md) cover module ticks, HUD formatting, and ESP projection. A repeat run triggered a module tick warning. The [static review](docs/ANTICHEAT_CHECKLIST.md) records the statistics thread rename to `Common-Cleaner`. The [strict scan](docs/ANTI_DETECTION_AUDIT.md) flagged seven configuration and diagnostic property occurrences. These checks do not establish anti-cheat compatibility. Panic, smoothing, and jitter are implemented. `aac.nolog` disables file logs while periodic statistics continue on stdout. See [reference audits](docs/REFERENCES.md), [project comparisons](docs/refs/), and [known issues](docs/KNOWN_ISSUES.md).

### HUD and ClickGUI

The HUD editor supports **13 draggable widgets**. Each widget requires its module to be enabled in play. The editor bypasses these toggles for layout previews. Coordinates and crosshair target details still depend on game data.

- **Basics** include the AAC watermark, coordinates and facing direction, the enabled module list (TextGUI), and Keystrokes (WASD, space, mouse buttons, and CPS for each button).
- **Status and targets** include potion effects, armor durability, crosshair target info, and Radar (default radius of 32 blocks).
- **Five new widgets** show local time (Clock), facing direction (Compass), recent hit distance (ReachDisplay), duel information (DuelInfo), and up to eight friend names (Friends).

Even when enabled, ReachDisplay shows `Reach --` until it receives a hit measurement, and DuelInfo shows `No duel` until it receives duel data.

Entity boxes, lines, and names use separate module controls (`player_esp`, `tracers`, and `nametags`) outside the 13 draggable widgets.

Vanilla, Forge + OptiFine, and Lunar use `VanillaBridge` to read armor, potion effects, crosshair targets, and nearby players. On CB, `CbBridge` reads equipment and remaining durability from the four armor slots in `InventoryPlayer`, and active effects, levels, and remaining time from the player’s potion `Map` field. Each read clears the corresponding model first, then skips empty slots, null entries, and expired effects. If the player, inventory, or potion data is unavailable at read time, the corresponding model stays empty.

In a world, press **~** (tilde/grave, the default menu key) to toggle ClickGUI or **Esc** to close it. Hover over a module to see its settings and left-click to toggle it. Right-click a switch, mode, or slider to reset that setting.

| Feature | How to use it |
| --- | --- |
| Search | Click `Search...` and enter part of a module name or ID, such as `radar`, to search across categories. Backspace deletes a character and Enter ends text input. The field accepts English letters, digits, spaces, and hyphens. |
| Language | Click the language code in the upper right to switch between Simplified Chinese and English. |
| Profiles | Click the profile name next to `P:` to save the current profile and load the next saved one. Closing ClickGUI also saves the active profile. |
| Menu key | Click `MENU: ~` in the footer and press a key to change the ClickGUI toggle key. Right-click or Delete resets it to `~`. |
| Key bindings | Click the bracketed key in the settings pane and press a key. With ClickGUI closed, press it to toggle the module. |
| HUD editor | Click `HUD` and drag an outlined widget with the left mouse button. Release to save the layout to `~/.aac/hud.json`. Right-click to reset the entire layout. |

### Quick Start

Build with JDK 21 and `./gradlew build` (Gradle 8.10.2; use `.\gradlew.bat build` on Windows). The build produces the launcher under `modules/aac-launcher/build/libs/` and the ZIP under `build/distributions/`. For injection, use the standalone `modules/aac-agent/build/libs/aac-agent.jar` from `./gradlew :aac-agent:shadowJar`. The current ZIP packages the thin agent.

Run the launcher with a full JDK: `java -cp modules/aac-launcher/build/libs/aac-launcher-0.1.0-SNAPSHOT.jar dev.aac.launcher.AacLauncher list`. Replace `list` with `attach <pid> --jar <path>` or `auto --jar <path>`; see the [launcher guide](docs/LAUNCHER.md). For a cold start, add `"-javaagent:/absolute/path/aac-agent.jar"` to the game's JVM arguments.

Run the tests with `./gradlew test`. For a quick check without Gradle, run `python tools/check_all.py`. Use `python tools/check_docs.py --readme` to include the module totals in this README.

### Architecture

The launcher calls the JDK Attach API. The agent uses ASM to patch matching methods while preserving existing stack map frames, and retransforms relevant classes that are already loaded. Hooks send events to a game bridge. The shared core owns modules, settings, profiles, localization, and humanization. The HUD and ClickGUI read this shared state. See the [architecture guide](docs/ARCHITECTURE.md) for adapters and mappings.

### License

[MIT](LICENSE). See [Contributing](CONTRIBUTING.md) and the [Code of Conduct](CODE_OF_CONDUCT.md). AAC is intended for learning and personal use only. Follow the rules of any server you use.
