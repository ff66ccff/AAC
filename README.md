![AAC — Aether Assist Client 横幅](assets/branding/banner.svg)

# AAC — Aether Assist Client

![里程碑：M0 完成](https://img.shields.io/badge/milestone-M0%20complete-blue) ![Minecraft：已实测 1.8.9](https://img.shields.io/badge/tested%20Minecraft-1.8.9-green) ![许可：MIT](https://img.shields.io/badge/license-MIT-lightgrey)

AAC 是面向 Java 版 Minecraft 的跨版本热注入层，以 ghost client 风格提供模块化客户端增强，通过 Java agent 在客户端启动时加载，或注入运行中的 JVM。

[English](#english) · [路线图](docs/ROADMAP.md) · [功能矩阵](docs/FEATURE_MATRIX.md) · [架构文档](docs/ARCHITECTURE.md)

| 特性 | 说明 |
| --- | --- |
| 跨版本 | 从 1.8.9 开始验证，规划逐步覆盖 1.7.10–26.x。 |
| 多客户端 | 面向 Vanilla（官方）、Forge、Lunar Client、CheatBreaker 和 Fabric；实测范围见下表。 |
| 功能并集 | 以 Vape V4 与 Drip Lite 的功能并集为对齐目标。 |
| 中英双语 | 内置简体中文和英文资源，模块通过 i18n 键提供文本。 |
| 反检测性 | 关注行为拟真与最小字节码改动，不保证规避反作弊检测。 |
| 性能 | Hook 入口只做常数时间的基础判断，限制热路径上的工作量和分配。 |

## 当前状态

M0 工程骨架已完成。源码注册 **99 个内置模块**（含 `duel_info` 和新增的 `no_click_delay`），分为六类：战斗 18 个、移动 16 个、渲染 25 个、物品栏 14 个、世界 8 个、HUD 18 个；中英文语言文件各有 **436 个 i18n 键**，99 个模块的名称和说明键均齐全。模块注册数不代表所有模块都已接入游戏行为。开发版启动时注册的模块以 [Modules.java](modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 为准。

Minecraft 1.8.9 的四个客户端均已实测冷启动（`premain`）、热 attach 和 HUD / ClickGUI 绘制。各模块能否正常工作，还取决于客户端桥接提供的数据和操作。

| 客户端 | 1.8.9 实测范围 | 其他版本 |
| --- | --- | --- |
| Vanilla（官方） | ✅ `premain`、热 attach | 规划中，未实测 |
| Forge + OptiFine | ✅ `premain`、热 attach（组合实例） | 规划中，未实测 |
| Lunar Client | ✅ `premain`、热 attach（Genesis） | 规划中，未实测 |
| CheatBreaker（CB） | ✅ `premain`、热 attach（构建 2026.11.0），用 CB 自带的 `FontRenderer` 和自定义正交投影绘制 HUD 与 ClickGUI | 规划中，未实测 |
| Fabric | 未验证 | 规划中，未实测 |

CB 的攻击、使用、前进和跳跃键位已实测通过，world、screen、GameSettings 字段绑定也已完成；实体列表已改为精确字段绑定，但运行时列表内容仍待实测，实体属性与部分 HUD 数据也有桥接限制。Minecraft 1.8.9 的 OBF/SRG 聊天 hook 已接入，本地命令 `.help`、`.toggle`、`.modules`、`.profile`、`.lang` 可端到端使用；该聊天入口目前覆盖 Vanilla/OptiFine 与 Forge，CB 尚未接入。HUD 控件会按对应模块开关门控，编辑器模式仍显示全部控件。世界渲染的 agent hook 管线与 `VanillaBridge` 收集已就绪，但 3D 世界绘制尚未完成。其他版本按 [路线图](docs/ROADMAP.md) 分阶段接入，规划范围为 1.7.10–26.x。各端实测构建与限制见 [兼容性矩阵](docs/COMPATIBILITY.md) 和[已知问题](docs/KNOWN_ISSUES.md)。

### HUD 与 ClickGUI

HUD 编辑器提供 **8 个可拖动控件**。有些控件需要进入世界或取得相应数据才会显示内容。

- **基础信息**包括 AAC 水印、坐标与朝向、已启用模块列表（TextGUI）和按键显示（Keystrokes）。按键控件显示 WASD、空格和鼠标左右键的状态，左右键分别统计每秒点击次数（CPS）。
- **状态与目标**包括药水效果、盔甲耐久、准星目标信息和雷达（Radar，半径 32 格）。另可开启 `tracers`，在游戏画面上绘制 ESP 方框和连线。

Vanilla、Forge + OptiFine 和 Lunar 通过 `VanillaBridge` 读取盔甲、药水、准星目标和附近玩家。CB 已接入基础 HUD；键位已实测通过，world、screen、GameSettings 字段绑定已完成，实体列表使用精确字段绑定但其运行时内容仍待实测。盔甲、药水和准星目标数据仍不完整，实体目标属性也有近似值。

进入世界后，按 **右 Shift** 开关 ClickGUI，按 **Esc** 也能关闭。悬停在模块上查看设置，左键切换模块，右键点击开关、模式或滑块可恢复该项的默认值。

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

Lunar 1.8.9 已验证 Genesis 冷启动。复用本机 Genesis 命令的 Java、classpath、主类和参数，只加上绝对路径的 agent JVM 参数：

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
- **运行测试：** `./gradlew test`（Windows：`.\gradlew.bat test`）。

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
- **最小字节码改动：** ASM 只在匹配的位置插入 hook，使用 `COMPUTE_MAXS` 保留原有栈映射帧，不改变控制流。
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
|   |-- ARCHITECTURE.md
|   |-- FEATURE_MATRIX.md
|   |-- LAUNCHER.md
|   +-- ROADMAP.md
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

- [架构](docs/ARCHITECTURE.md) · [桥接](docs/BRIDGE.md) · [模块](docs/MODULES.md) · [GUI](docs/GUI.md) · [配置](docs/CONFIGURATION.md)
- [反检测](docs/ANTI_DETECTION.md) · [测试](docs/TESTING.md) · [CheatBreaker 实测](docs/CB_FINDINGS.md) · [变更记录](docs/CHANGELOG.md) · [兼容性](docs/COMPATIBILITY.md)
- [常见问题](docs/FAQ.md) · [术语表](docs/GLOSSARY.md) · [API](docs/API.md) · [开发](docs/DEVELOPMENT.md) · [按键绑定](docs/KEYBINDS.md)
- [性能](docs/PERFORMANCE.md) · [路线图](docs/ROADMAP.md) · [功能矩阵](docs/FEATURE_MATRIX.md)

## 贡献与许可

提交改动前请阅读 [贡献指南](CONTRIBUTING.md) 和 [行为准则](CODE_OF_CONDUCT.md)。项目采用 [MIT 许可](LICENSE)。

**免责声明：** AAC 仅用于学习与个人使用，请遵守各服务器的规则。

## English

AAC (Aether Assist Client) is a modular enhancement layer for Minecraft: Java Edition, designed for cross-version injection in the style of a ghost client. Its Java agent can load at startup or attach to an existing JVM. AAC targets the combined feature sets of Vape V4 and Drip Lite and ships English and Simplified Chinese locale files.

### Status

The M0 foundation is complete. The source registers **99 built-in modules**, including `duel_info` and the new `no_click_delay`, across six categories (18 Combat, 16 Movement, 25 Render, 14 Inventory, 8 World, and 18 HUD). Each locale has **436 i18n keys**, and all 99 modules have complete name and description keys. Registration does not mean every module is wired to in-game behavior. See [Modules.java](modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) for the development build registry.

Four Minecraft 1.8.9 clients have been tested with `premain`, hot attach, and HUD / ClickGUI rendering. Individual modules depend on the data and actions available through each client bridge.

| Client | Tested on 1.8.9 | Other versions |
| --- | --- | --- |
| Vanilla | ✅ `premain` and hot attach | Planned, untested |
| Forge + OptiFine | ✅ `premain` and hot attach with both installed | Planned, untested |
| Lunar Client | ✅ `premain` and hot attach via Genesis | Planned, untested |
| CheatBreaker (CB) | ✅ `premain` and hot attach on build 2026.11.0. The HUD and ClickGUI use CB’s own `FontRenderer` and a custom orthographic projection. | Planned, untested |
| Fabric | Unverified | Planned, untested |

CB bindings for attack, use, forward, and jump have passed runtime testing, and its world, screen, and GameSettings fields are bound. Its entity list now uses the exact field binding, though runtime contents remain unverified; entity attributes and some HUD data are still limited. Local chat commands (`.help`, `.toggle`, `.modules`, `.profile`, and `.lang`) are wired end to end through the Minecraft 1.8.9 OBF/SRG hook for Vanilla/OptiFine and Forge; CB has no chat hook yet. HUD widgets are gated by their corresponding module toggles, while the editor shows all widgets. The agent world-render hook pipeline and `VanillaBridge` collection are ready, but 3D world drawing is not implemented. See the [roadmap](docs/ROADMAP.md), [compatibility matrix](docs/COMPATIBILITY.md), and [known issues](docs/KNOWN_ISSUES.md) for coverage and limitations.

### HUD and ClickGUI

The HUD editor has **eight draggable widgets**. Some need an active world or a target to display data.

- **Basics** include the AAC watermark, coordinates and facing direction, the enabled module list (TextGUI), and Keystrokes (WASD, space, mouse buttons, and CPS for each button).
- **Status and targets** include potion effects, armor durability, crosshair target info, and Radar (32-block radius). Enable `tracers` to draw ESP boxes and tracer lines over the game.

Vanilla, Forge + OptiFine, and Lunar use `VanillaBridge` to read armor, potion effects, crosshair targets, and nearby players. CB supports the basic HUD; its key bindings have passed runtime testing, and its world, screen, and GameSettings fields are bound. Its entity list uses the exact field binding, but runtime contents remain unverified. Armor, potion, and crosshair target data remain incomplete, and some entity attributes are approximate.

In a world, press **Right Shift** to toggle ClickGUI or **Esc** to close it. Hover over a module to see its settings and left-click to toggle it. Right-click a switch, mode, or slider to reset that setting.

| Feature | How to use it |
| --- | --- |
| Search | Click `Search...` and enter part of a module name or ID, such as `radar`, to search across categories. Backspace deletes a character and Enter ends text input. The field accepts English letters, digits, spaces, and hyphens. |
| Language | Click the language code in the upper right to switch between Simplified Chinese and English. |
| Profiles | Click the profile name next to `P:` to save the current profile and load the next saved one. Closing ClickGUI also saves the active profile. |
| Key bindings | Click the bracketed key in the settings pane and press a key. With ClickGUI closed, press it to toggle the module. |
| HUD editor | Click `HUD` and drag an outlined widget with the left mouse button. Release to save the layout to `~/.aac/hud.json`. Right-click to reset the entire layout. |

### Quick Start

Build with JDK 21 and `./gradlew build` (Gradle 8.10.2; use `.\gradlew.bat build` on Windows). The build produces the launcher under `modules/aac-launcher/build/libs/` and the ZIP under `build/distributions/`. For injection, use the standalone `modules/aac-agent/build/libs/aac-agent.jar` from `./gradlew :aac-agent:shadowJar`. The current ZIP packages the thin agent.

Run the launcher with a full JDK: `java -cp modules/aac-launcher/build/libs/aac-launcher-0.1.0-SNAPSHOT.jar dev.aac.launcher.AacLauncher list`. Replace `list` with `attach <pid> --jar <path>` or `auto --jar <path>`; see the [launcher guide](docs/LAUNCHER.md). For a cold start, add `"-javaagent:/absolute/path/aac-agent.jar"` to the game's JVM arguments. Run unit tests with `./gradlew test`.

### Architecture

The launcher calls the JDK Attach API. The agent uses ASM to patch matching methods while preserving existing stack map frames, and retransforms relevant classes that are already loaded. Hooks send events to a game bridge. The shared core owns modules, settings, profiles, localization, and humanization. The HUD and ClickGUI read this shared state. See the [architecture guide](docs/ARCHITECTURE.md) for adapters and mappings.

### License

[MIT](LICENSE). See [Contributing](CONTRIBUTING.md) and the [Code of Conduct](CODE_OF_CONDUCT.md). AAC is intended for learning and personal use only. Follow the rules of any server you use.
