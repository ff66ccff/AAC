# 测试与集成验证

## 原则

所有单元测试都不依赖真实 Minecraft：测试通过纯 Java 逻辑、测试替身和构造的字节码验证模块行为。真实客户端集成由 `tools/run_*_1889.py` 启动并结合运行日志判定；单独看到 launcher 成功或类被 patch，不能证明 hook 持续工作。

| 证据 | 默认路径或格式 | 含义 |
| --- | --- | --- |
| Agent 日志 | `~/.aac/logs/agent.log` | `agent start (premain)` / `agent start (hot-inject)` 表示入口方式；`patched ...` 表示目标类已改写；热注入还应有 `retransformed ... class(es)`。 |
| AAC 游戏日志 | `~/.aac/logs/aac.log` | `bridge installed ...` 表示游戏桥接安装；`overlay ready ...` 表示 overlay 反射绑定就绪。它们各自证明初始化阶段，不代表 HUD/ClickGUI 已实际绘制。可用 `-Daac.home=...` 更改日志根目录。 |
| 游戏 stdout | `[AAC] started=true ticks=...` | 多条统计行中的 `ticks` 持续增长，表示 tick hook 到达 runtime。`overlays` 只计 `guiRender` hook 收到次数，不等同于实际绘制次数。 |

## 运行测试

从仓库根目录运行全部单测：

```sh
./gradlew test
```

Windows 使用 `.\gradlew.bat test`，或使用本地 Gradle **8.10.2** 执行 `gradle test`。可按模块运行：

```sh
./gradlew :aac-core:test
./gradlew :aac-agent:test
./gradlew :aac-game:test
./gradlew :aac-mapping:test
./gradlew :aac-launcher:test
```

Windows 的模块任务同样可使用 Gradle Wrapper 8.10.2 运行。

```sh
./gradlew :aac-agent:shadowJar
```

以下是当前测试源码概况，统计范围为 `modules/aac-core/src/test/java/dev/aac/core/` 下实际存在的 `*Test.java` 文件；数量是测试类文件数，不是通过数。本页没有运行测试，也不据此声称测试通过。按当前 `Modules.java` 的实际内容，`createAll()` 与 `ids()` 各列出 **42** 个内置模块。

| 包 | 主题 | 测试类文件数 |
| --- | --- | ---: |
| `dev.aac.core.human` | 随机数、点击时序、抖动、旋转路径、human profile 与鼠标灵敏度 | 7 |
| `dev.aac.core.state` | 分类、设置、模块管理、profile 校验与存储、JSON、按键绑定和按键名称 | 8 |
| `dev.aac.core.i18n` | 语言资源、JSON、语言切换与已注册模块及设置的翻译覆盖 | 4 |
| `dev.aac.core.modules` | 内置模块行为、模块注册顺序与分类，以及战斗、移动、世界和模型逻辑 | 50 |
| `dev.aac.core.modules.hud` | HUD 格式与布局、Armor、Keystrokes、NameTags、Potion、Radar、Scoreboard、TargetInfo、TargetIndicator 和 TextGUI 模型 | 11 |
| `dev.aac.core.modules.render` | Block/Entity/Item/Storage ESP、方框轮廓、相机与渲染数学、Chams、SilentAura、轨迹和 Xray 模型 | 12 |
| `dev.aac.core.modules.inventory` | 护甲评估与库存清理决策 | 2 |
| `dev.aac.core.ui` | ClickGUI 状态、HUD 编辑状态、HUD widget 注册表与 widget 布局 | 4 |
| `dev.aac.core.game` | 世界、攻击和受伤事件的边沿检测 | 1 |
| `dev.aac.core.util` | 颜色打包、解析、插值、格式化与透明度处理 | 1 |
| `dev.aac.core.command` | 内置命令、命令解析与命令注册 | 3 |
| **总计** |  | **103** |

## 近期新增测试覆盖

按当前测试文件名，近期新增或扩展的覆盖主要包括：

- **模块行为**：**BacktrackModuleTest** 覆盖历史位置、STATIC/LEGIT 延迟范围及清理；**LagRangeModuleTest** 覆盖模式、距离边界、随机范围和命中概率；**JumpResetModuleTest** 覆盖落地移动条件、延迟、概率和状态重置；**SafeWalkModelTest** 覆盖边缘检测、朝向邻格、负坐标和空中行为；**FreeLookModelTest** 覆盖视角保存、增量应用、角度归一化、俯仰限制和恢复；**ModulesTest** 覆盖 42 个模块的稳定顺序、唯一 ID、分类、类型、注册和设置 ID。当前清单还包含 **AutoBlockModuleTest**、**NoSlowModuleTest**、**PitchLockModuleTest** 和 **SprintResetModuleTest**。
- **渲染模型**：**XrayModelTest** 覆盖矿石 ID 默认集合、规范化、大小写和可见性；**BoxOutlineModelTest** 覆盖方框角点、12 条边、线段和正交投影；**ChamsModelTest** 覆盖可见/隐藏颜色、纹理、叠加层和颜色渐变；**ItemEspModelTest**、**SilentAuraModelTest** 和 **StorageEspModelTest** 覆盖物品、静默光环和储物方块模型；**BedPlatesModelTest** 以及现有的 **RenderMathTest**、**CameraMathTest**、**TrajectoryModelTest**、**BlockEspModelTest** 和 **EspModelTest** 覆盖对应渲染计算与模型决策。
- **HUD 与界面**：**HudWidgetRegistryTest** 覆盖 widget 稳定顺序、翻译键、默认位置尺寸和不可变列表；**HudWidgetLayoutTest** 与 **HudLayoutTest** 覆盖锚点布局、堆叠、边界、像素网格和几何值对象；**ScoreboardModelTest** 覆盖行复制、15 行上限、快照、测量宽度和清空；**HudEditorStateTest** 覆盖放置、屏幕内限制、拖拽、重置和序列化；**TargetIndicatorModelTest** 覆盖目标指示模型。
- **辅助逻辑与资源**：**MouseSensitivityTest** 覆盖灵敏度曲线、GUI 缩放及像素与角度换算；**ColorUtilTest** 覆盖 ARGB 通道、十六进制解析、插值、格式化和透明度；**InventoryCleanerModelTest** 覆盖按名称保留堆叠和清理顺序；**I18nCoverageTest** 检查所有已注册模块与设置在 **en_us**、**zh_cn** 两种语言中的翻译键覆盖。

## 测试基础设施

`modules/aac-core/src/test/java/dev/aac/core/modules/FakeGame.java` 是测试用 `GameApi` 替身。模块测试直接改它的字段并调用 tick，不启动游戏或读取真实按键：`inGame`、`inWorld` 控制游戏/世界状态，`yaw`、`pitch` 表示视角，`attackKey`、`forwardKey` 等表示按键，`nanoTime` 与 `nanoStepPerClick` 提供虚拟时钟，`autoTick` 控制每次左键点击后是否按 `nanoStepPerClick` 推进时钟。`tick()` 增加 `ticks` 并将 `nanoTime` 推进 50 ms。它还记录点击次数和时间、疾跑设置调用及聊天消息等测试结果。

`AgentCoreTest.minimalRunTickClass` 用 ASM 生成只有构造器和 `tick()` 的小型 `test.Fake` 类，作为 patch 输入。`patchedClassDispatchesToRuntimeWithoutReferencingAgentClasses` 检查改写后的字节中没有 `dev/aac/agent/Hooks` 或 `dev/aac/game/GameRuntime` 引用，再用父加载器为 `null` 的隔离 `ClassLoader` 定义并运行该类；连续调用两次 `tick()`，验证它通过 JDK `BiConsumer` 将 hook 名和对象分发给 `aac.runtime` runtime。

`NameResolverTest` 覆盖四种模式：OBF 检查混淆类、字段和方法名转换；SRG 检查类名保留及 SRG 成员名；NAMED 检查名称恒等映射；CB 检查当前已知类名解析及尚未提供成员映射时返回空值。

## 真实集成验证

先按本机环境准备 Java、classpath、assets、game-dir、natives 和 agent JAR 路径。Vanilla / Forge 脚本会把子进程 stdout 输出到终端；Lunar 和 CB 脚本把 stdout、stderr 写入其 `--log` 文件。`--seconds 0` 会让游戏持续运行并返回 PID，适合随后热 attach；冷启动示例使用 `--seconds 40` 收集一段运行证据。下列命令从仓库根目录执行，路径需替换为本机实际值。

### Vanilla 1.8.9

```powershell
python tools/run_vanilla_1889.py --java D:\JDK8\bin\java.exe --cp cp-vanilla.txt --assets D:\MC\assets --game-dir D:\MC\vanilla --natives D:\MC\vanilla\natives --seconds 40 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar
```

通过标准：`agent.log` 出现 `agent start (premain)` 及 Vanilla 目标类的 `patched ...`；游戏 stdout 的 `[AAC] started=true ticks=...` 随时间增长。若检查 overlay，还应在 `aac.log` 看到 `overlay ready`；只有发生 GUI 渲染时才期待 HUD / ClickGUI 首绘日志。

### Forge + OptiFine 1.8.9

```powershell
python tools/run_forge_1889.py --java D:\JDK8\bin\java.exe --cp cp-forge.txt --assets D:\MC\assets --game-dir D:\MC\forge --natives D:\MC\forge\natives --optifine --seconds 40 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar
```

通过标准：`agent.log` 出现 `agent start (premain)`、目标类 `patched ...`，并且 stdout 的 `ticks` 增长。桥接成功时 `aac.log` 有 `bridge installed ...`；overlay 绑定成功时有 `overlay ready ...`。热 attach 检查时，目标类已加载的情况下还应看到 `retransformed ... class(es)`。

### Lunar Client 1.8.9

```powershell
python tools/run_lunar_1889.py --java D:\jdk17\bin\java.exe --seconds 40 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar
```

通过标准：`agent.log` 的诊断为 `env=LUNAR`，出现 Lunar tick 目标类 `patched ...`，游戏输出日志（默认 `%TEMP%\lunar_run.out`）中的 `[AAC] started=true ticks=...` 持续增长；桥接 / overlay 可用时分别检查 `aac.log` 的 `bridge installed ...` / `overlay ready ...`。Lunar 的 Genesis 会从 `java.class.path` 建立自己的类路径并缓存类，AAC 必须避免扩展 `java.class.path`；不要为 Lunar 测试另行把 agent JAR 塞进该属性。若出现旧类或 `NoSuchMethodError`，清理对应 bake 缓存后重测，具体见下方排查项。

### CheatBreaker 1.8.9

使用仓库脚本直接启动 CB 自带 Java 25 JRE：

```powershell
python tools/run_cb_1889.py --seconds 40 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar
```

通过标准：`agent.log` 出现 CB 目标类 `patched ...`，游戏 stdout / 脚本日志有 `[AAC] started=true ticks=...` 且 tick 增长。热 attach 时应看到 `retransformed ... class(es)`。当前 CB 已验证 tick/render hook，但 CB 玩家与世界字段的 bridge 尚未接入，因此不以 `bridge installed` 或 `overlay ready` 作为 CB 通过条件。

对 Vanilla、Forge、Lunar、CB 的冷启动，`retransformed` 不是必需项；它是热 attach 对已加载且可修改目标类成功重转换的证据。不同命名空间的 `patched` 行类名可能不同，应核对该客户端实际 hook 目标。

## 热注入（attach）验证

先用对应 `tools/run_*_1889.py` 命令启动游戏，并使用 `--seconds 0` 让游戏常驻。构建 launcher 后，从仓库根目录运行（将 PID 替换为脚本打印的实际 PID）：

```powershell
java -cp modules/aac-launcher/build/libs/aac-launcher-0.1.0-SNAPSHOT.jar dev.aac.launcher.AacLauncher attach 1234 --jar modules/aac-agent/build/libs/aac-agent.jar
```

成功标志是 launcher 输出 `attached to 1234 -> <agent 路径> (ok)`；`agent.log` 随后有 `agent start (hot-inject)` 和目标类 `retransformed ... class(es)`。若目标类尚未加载，后续首次加载时可出现 `patched ...`，不应要求它在 attach 当下已经重转换。游戏 stdout 的 tick 统计仍需持续增长，以确认 runtime 收到 tick。

## 排查清单

| 现象 | 检查点 |
| --- | --- |
| `NoSuchMethodError` 或仍加载旧 AAC 类 | Lunar Genesis 可能复用了旧 `bake.zip`。检查 `java.class.path` 未被 AAC 扩展；按 `tools/README.md` 的说明清理 `%USERPROFILE%\.lunarclient\offline\multiver\cache\72c13d03` 后重新启动并确认 `env=LUNAR`。 |
| `NoClassDefFoundError` | 检查目标加载器的可见性、agent 是否正确 bootstrap / loader 可见，以及 patched 类是否仅通过 JDK 类型分发；查看 `agent.log` 中的 loader 与异常。不要假定把 JAR 加入 `java.class.path` 会改变已经创建的加载器。 |
| `overlays=0` | 检查 `GuiIngame` 的渲染 hook 是否命中、是否已进入会渲染 GUI 的界面，以及 `GuiScreen` / overlay 是否实际走到渲染路径。`overlays` 代表 `guiRender` hook 计数，不是实际绘制数。 |
| `ticks` 不增长 | 查看 `agent.log` 是否有正确客户端类的 `patched ...`；检查 `HookPlan` 的 owner、方法名、描述符是否匹配当前客户端构建，并确认 runtime 已安装及游戏 stdout 日志来自目标进程。 |
| CheatBreaker 更新后类名变化或不再 patch | CB 混淆名随构建变化。根据新补丁 jar 重新核实目标类和方法，更新 `HookPlan` 常量（以及适用的 CB 映射表），再通过 `tools/run_cb_1889.py` 重测冷启动和热 attach。 |
| launcher 输出成功但无 tick | launcher 的 `(ok)` 只表明 agent 加载请求成功；继续检查 `agent.log` 的启动、patch / retransform 记录和游戏 stdout 的 tick 增长。 |
