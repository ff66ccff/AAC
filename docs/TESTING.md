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

## aac-core 测试概览

`modules/aac-core/src/test/java/dev/aac/core/` 下共有 **14 个包、138 个测试类**。每个 `*Test.java` 文件计为一个测试类，子包单独统计。测试替身 `modules/FakeGame.java` 不计入总数。

| 包 | 测试类数量 | 代表测试类 |
| --- | ---: | --- |
| `dev.aac.core.command` | 3 | `BuiltinCommandsTest`、`CommandParserTest`、`CommandRegistryTest` |
| `dev.aac.core.game` | 1 | `EventDetectorTest` |
| `dev.aac.core.hud` | 3 | `KeystrokesLayoutTest`、`ScoreboardParserTest`、`WatermarkModelTest` |
| `dev.aac.core.human` | 9 | `ClickTimingTest`、`RotationUtilTest`、`StrafeMathTest` |
| `dev.aac.core.i18n` | 4 | `I18nCoverageTest`、`LangTest`、`MiniJsonTest` |
| `dev.aac.core.inventory` | 1 | `InventorySlotsTest` |
| `dev.aac.core.modules` | 71 | `ModulesTest`、`BacktrackModuleTest`、`NoSlowModuleTest`、`FreeLookModuleTest` |
| `dev.aac.core.modules.hud` | 15 | `CompassModelTest`、`CoordsFpsModelTest`、`ReachDisplayModelTest` |
| `dev.aac.core.modules.inventory` | 2 | `ArmorEvaluatorTest`、`InventoryCleanerModelTest` |
| `dev.aac.core.modules.render` | 13 | `ChamsModelTest`、`ItemEspModelTest`、`TrajectoryModelTest` |
| `dev.aac.core.render` | 1 | `ProjectileModelTest` |
| `dev.aac.core.state` | 9 | `BindManagerTest`、`ModuleManagerTest`、`ProfileStoreTest` |
| `dev.aac.core.ui` | 4 | `ClickGuiStateTest`、`HudEditorStateTest`、`HudWidgetLayoutTest` |
| `dev.aac.core.util` | 2 | `ChatFormatTest`、`ColorUtilTest` |
| **合计** | **138** | |

<details>
<summary>展开全部 138 个测试文件的相对路径</summary>

```text
command/BuiltinCommandsTest.java
command/CommandParserTest.java
command/CommandRegistryTest.java
game/EventDetectorTest.java
hud/KeystrokesLayoutTest.java
hud/ScoreboardParserTest.java
hud/WatermarkModelTest.java
human/AimNoiseTest.java
human/ClickTimingTest.java
human/HumanProfileTest.java
human/JitterTest.java
human/MouseSensitivityTest.java
human/RngTest.java
human/RotationPathTest.java
human/RotationUtilTest.java
human/StrafeMathTest.java
i18n/I18nCoverageTest.java
i18n/I18nTest.java
i18n/LangTest.java
i18n/MiniJsonTest.java
inventory/InventorySlotsTest.java
modules/AimAssistModuleTest.java
modules/AimTargetSelectorTest.java
modules/AntiAfkModuleTest.java
modules/AntiBotModuleTest.java
modules/AntiFireballModuleTest.java
modules/AntiVoidModuleTest.java
modules/ArmorStatusModuleTest.java
modules/AutoArmorModuleTest.java
modules/AutoBlockModuleTest.java
modules/AutoClickerModuleTest.java
modules/AutoEatModuleTest.java
modules/AutoGapModuleTest.java
modules/AutoHealModuleTest.java
modules/AutoPearlModuleTest.java
modules/AutoReconnectModuleTest.java
modules/AutoRespawnModuleTest.java
modules/AutoToolModuleTest.java
modules/AutoTotemModuleTest.java
modules/AutoWeaponModuleTest.java
modules/BacktrackModuleTest.java
modules/BedPlatesModuleTest.java
modules/BlockInModuleTest.java
modules/BlockOverlayModuleTest.java
modules/BridgeAssistModuleTest.java
modules/ChamsModuleTest.java
modules/ChatSpammerModuleTest.java
modules/ChestStealerModuleTest.java
modules/ClearWaterModuleTest.java
modules/EspTracersModuleTest.java
modules/FakeLagModuleTest.java
modules/FastBreakModuleTest.java
modules/FastPlaceModuleTest.java
modules/FreeLookModelTest.java
modules/FreeLookModuleTest.java
modules/FullbrightModuleTest.java
modules/HitboxesModuleTest.java
modules/HitColorModuleTest.java
modules/HitSelectModuleTest.java
modules/hud/ArmorStatusModelTest.java
modules/hud/CapeModelTest.java
modules/hud/CompassModelTest.java
modules/hud/CoordsFpsModelTest.java
modules/hud/HudFormatsTest.java
modules/hud/HudLayoutTest.java
modules/hud/KeystrokesModelTest.java
modules/hud/NameTagsModelTest.java
modules/hud/PotionStatusModelTest.java
modules/hud/RadarModelTest.java
modules/hud/ReachDisplayModelTest.java
modules/hud/ScoreboardModelTest.java
modules/hud/TargetIndicatorModelTest.java
modules/hud/TargetInfoModelTest.java
modules/hud/TextGuiModelTest.java
modules/inventory/ArmorEvaluatorTest.java
modules/inventory/InventoryCleanerModelTest.java
modules/InventoryBlurModuleTest.java
modules/ItemEspModuleTest.java
modules/JumpResetModuleTest.java
modules/LagRangeModuleTest.java
modules/ModulesTest.java
modules/NametagsModuleTest.java
modules/NoFallModuleTest.java
modules/NoHitDelayModuleTest.java
modules/NoJumpDelayModuleTest.java
modules/NoSlowModuleTest.java
modules/PitchLockModuleTest.java
modules/PotionStatusModuleTest.java
modules/RadarModuleTest.java
modules/ReachModuleTest.java
modules/RefillModuleTest.java
modules/render/BedPlatesModelTest.java
modules/render/BlockEspModelTest.java
modules/render/BoxOutlineModelTest.java
modules/render/CameraMathTest.java
modules/render/ChamsModelTest.java
modules/render/EspModelTest.java
modules/render/ItemEspModelTest.java
modules/render/RenderMathTest.java
modules/render/SilentAuraModelTest.java
modules/render/SkeletonModelTest.java
modules/render/StorageEspModelTest.java
modules/render/TrajectoryModelTest.java
modules/render/XrayModelTest.java
modules/RightClickerModuleTest.java
modules/SafeWalkModelTest.java
modules/ScaffoldModuleTest.java
modules/SprintModuleTest.java
modules/SprintResetModuleTest.java
modules/StorageEspModuleTest.java
modules/StrafeModuleTest.java
modules/TargetIndicatorModuleTest.java
modules/TextGuiModuleTest.java
modules/ThrowPotModuleTest.java
modules/TimeChangerModuleTest.java
modules/TimerModuleTest.java
modules/TrajectoriesModuleTest.java
modules/TriggerBotModuleTest.java
modules/VelocityModuleTest.java
modules/WeatherChangerModuleTest.java
modules/WTapModuleTest.java
modules/XrayModuleTest.java
render/ProjectileModelTest.java
state/BindManagerTest.java
state/CategoryTest.java
state/FriendsModelTest.java
state/JsonTest.java
state/KeyNamesTest.java
state/ModuleManagerTest.java
state/ProfileStoreTest.java
state/ProfileValidatorTest.java
state/SettingTest.java
ui/ClickGuiStateTest.java
ui/HudEditorStateTest.java
ui/HudWidgetLayoutTest.java
ui/HudWidgetRegistryTest.java
util/ChatFormatTest.java
util/ColorUtilTest.java
```

</details>

## 最近新增测试覆盖

### 战斗与移动

- `BacktrackModuleTest` 检查按延迟回查历史位置的结果，以及历史记录不足时如何选取样本。`LagRangeModuleTest` 检查固定距离的边界、随机距离的取值范围和命中概率。
- `AutoBlockModuleTest` 检查持剑、目标距离和使用键状态对格挡的影响，以及格挡成功后的冷却时间。
- `JumpResetModuleTest`、`NoSlowModuleTest` 和 `SprintResetModuleTest` 分别检查落地移动、使用物品时按下疾跑键、向前疾跑时攻击等触发条件。三者都验证概率判定失败时不会开始冷却。

### 视角与渲染

- `PitchLockModuleTest` 检查俯仰角锁定和范围限制，包括上下限颠倒或相等的情况。`FreeLookModuleTest` 检查按住与切换两种模式、鼠标灵敏度和视角恢复。
- `ChamsModuleTest` 检查渲染对象筛选和颜色透明度。`XrayModuleTest` 检查矿石列表与“显示全部”选项如何影响方块可见性。
- `StorageEspModuleTest`、`ItemEspModuleTest` 和 `BedPlatesModuleTest` 都检查显示距离的边界，还分别检查储物方块识别、贵重物品筛选和床位标签的文字开关。
- `TrajectoriesModuleTest` 检查线条与采样点的显示模式，以及步长和最大刻数是否传给轨迹模型。`ProjectileModelTest` 检查重力、水平阻力和越过世界下界时的采样终止条件。

### HUD 与界面

- `TargetIndicatorModuleTest` 检查目标指示器的模型和颜色能否随设置同步更新。`TextGuiModuleTest` 检查分类、排序、数量显示和紧凑模式。
- `PotionStatusModuleTest` 和 `ArmorStatusModuleTest` 分别检查药水效果时长和护甲信息的显示选项，也检查模块停用或模型为空时是否隐藏所有行。
- `CompassModelTest` 检查八个方位及刻度位置。`CoordsFpsModelTest` 和 `WatermarkModelTest` 检查切换显示选项后，坐标、朝向、帧率和水印各行的内容与顺序。
- `ReachDisplayModelTest` 检查命中距离是否保留两位小数，以及淡出后是否清除记录。`ScoreboardParserTest` 检查空行过滤、格式码处理、分数提取和 15 行上限。
- `KeystrokesLayoutTest` 检查按键排列、坐标和按下状态。`HudWidgetLayoutTest` 检查组件锚点和已保存的位置，确保组件不会超出屏幕边界。

### 计算、物品栏与本地化

- `RotationUtilTest` 检查角度归一化、最短转向角和俯仰角限制。`StrafeMathTest` 检查斜向移动归一化、摩擦减速和空中水平速度上限。
- `InventorySlotsTest` 检查槽位范围、快捷栏索引与容器槽位的对应关系，以及快捷栏在屏幕上的位置。
- `ChatFormatTest` 检查去除格式码和提取颜色的结果。`ColorUtilTest` 检查 ARGB 通道、十六进制颜色解析、插值和透明度调整。
- `I18nCoverageTest` 逐一检查已注册模块及其设置在 `en_us` 和 `zh_cn` 中是否都有对应的翻译键。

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
