# 测试与集成验证

## 原则

所有单元测试都不依赖真实 Minecraft：测试通过纯 Java 逻辑、测试替身和构造的字节码验证模块行为。真实客户端集成由 `tools/run_*_1889.py` 启动并结合运行日志判定；单独看到 launcher 成功或类被 patch，不能证明 hook 持续工作。

| 证据 | 默认路径或格式 | 含义 |
| --- | --- | --- |
| Agent 日志 | `~/.aac/logs/agent.log` | `agent start (premain)` / `agent start (hot-inject)` 表示入口方式；`patched ...` 表示目标类已改写；热注入还应有 `retransformed ... class(es)`。 |
| AAC 游戏日志 | `~/.aac/logs/aac.log` | `bridge installed ...` 表示游戏桥接安装；`overlay ready ...` 表示 overlay 反射绑定就绪。它们各自证明初始化阶段，不代表 HUD/ClickGUI 已实际绘制。可用 `-Daac.home=...` 更改日志根目录。 |
| 游戏 stdout | `[AAC] started=true ticks=...` | 多条统计行中的 `ticks` 持续增长，表示 tick hook 到达 runtime。`overlays` 只计 `guiRender` hook 收到次数，不等同于实际绘制次数。 |

## 运行测试

在仓库根目录运行轻量检查。第一条命令检查配置档案、翻译、文档中的统计数字和 Java 源码，默认跳过 Gradle。只想核对文档中的模块总数和语言键总数时，单独运行第二条即可。

```sh
python tools/check_all.py
python tools/check_docs.py
```

这两条命令都不会统计测试类。更新下方清单时，需按包重新清点测试源码。

项目使用 JDK 21 工具链，编译目标为 Java 8。在仓库根目录用 Gradle Wrapper 运行三个模块的单元测试。

Windows（PowerShell）

```powershell
.\gradlew.bat :aac-core:test :aac-game:test :aac-agent:test
```

Linux / macOS

```sh
./gradlew :aac-core:test :aac-game:test :aac-agent:test
```

只想复查最近的改动时，可以用 `--tests` 指定测试类。以下命令适用于 PowerShell。在 Linux 或 macOS 上，将 `.\gradlew.bat` 换成 `./gradlew` 即可。

```powershell
.\gradlew.bat :aac-core:test --tests '*KeyChordModelTest' --tests '*PotionColorModelTest' --tests '*BlockFaceModelTest' --tests '*LookVectorModelTest'
.\gradlew.bat :aac-game:test --tests '*OverlayRendererTest'
.\gradlew.bat :aac-core:test --tests '*TabListModelTest' --tests '*ChatMessageSplitModelTest' --tests '*ArmorSwapSelectorModelTest'
.\gradlew.bat :aac-core:test --tests '*AimSmoothingModelTest' --tests '*TargetSwitchModelTest'
.\gradlew.bat :aac-core:test --tests '*BuiltinCommandsTest' --tests '*ModulesTest' --tests '*I18nCoverageTest'
```

也可以使用本地安装的 Gradle 8.10.2 执行相同的任务。要测试映射和启动器模块，或为集成验证打包 Agent 和启动器，可分别运行以下命令。

```sh
./gradlew :aac-mapping:test :aac-launcher:test
./gradlew :aac-agent:shadowJar :aac-launcher:jar
```

## 测试类清单

三个模块的 20 个包共有 **232 个测试类**，其中 `aac-core` 222 个，`aac-game` 9 个，`aac-agent` 1 个。

统计范围为各模块的 `src/test/java` 目录。每个 `*Test.java` 文件计为一个测试类，按源码中的 `package` 声明分组。父包的数量不含子包，`FakeGame.java` 等辅助源码不计入总数。

`Modules.ids()` 按注册顺序列出 **99 个互不重复的模块 ID**。英文语言文件 `modules/aac-core/src/main/resources/assets/aac/lang/en_us.json` 有 **438 个顶层键**。`I18nCoverageTest` 比较中英文语言文件的键集合，并逐个检查模块名称、描述和设置的翻译键。

| 模块 | 包 | 测试类数量 |
| --- | --- | ---: |
| aac-core | `dev.aac.core` | 2 |
| aac-core | `dev.aac.core.command` | 4 |
| aac-core | `dev.aac.core.game` | 2 |
| aac-core | `dev.aac.core.hud` | 3 |
| aac-core | `dev.aac.core.human` | 9 |
| aac-core | `dev.aac.core.i18n` | 5 |
| aac-core | `dev.aac.core.inventory` | 1 |
| aac-core | `dev.aac.core.modules` | 108 |
| aac-core | `dev.aac.core.modules.combat` | 3 |
| aac-core | `dev.aac.core.modules.hud` | 29 |
| aac-core | `dev.aac.core.modules.inventory` | 6 |
| aac-core | `dev.aac.core.modules.movement` | 2 |
| aac-core | `dev.aac.core.modules.render` | 23 |
| aac-core | `dev.aac.core.modules.world` | 1 |
| aac-core | `dev.aac.core.render` | 1 |
| aac-core | `dev.aac.core.state` | 13 |
| aac-core | `dev.aac.core.ui` | 8 |
| aac-core | `dev.aac.core.util` | 2 |
| **aac-core 小计** | | **222** |
| aac-game | `dev.aac.game` | 9 |
| **aac-game 小计** | | **9** |
| aac-agent | `dev.aac.agent` | 1 |
| **aac-agent 小计** | | **1** |
| **合计** | | **232** |

<details>
<summary>展开全部 232 个测试文件的路径</summary>

每行以模块名开头，后面是相对于该模块 `src/test/java/` 的路径。

```text
aac-agent/dev/aac/agent/AgentCoreTest.java
aac-core/dev/aac/core/AacLogTest.java
aac-core/dev/aac/core/AacPathsTest.java
aac-core/dev/aac/core/command/BuiltinCommandsTest.java
aac-core/dev/aac/core/command/CommandParserTest.java
aac-core/dev/aac/core/command/CommandRegistryTest.java
aac-core/dev/aac/core/command/CommandSuggestionModelTest.java
aac-core/dev/aac/core/game/EventDetectorTest.java
aac-core/dev/aac/core/game/GameApiDefaultsTest.java
aac-core/dev/aac/core/hud/KeystrokesLayoutTest.java
aac-core/dev/aac/core/hud/ScoreboardParserTest.java
aac-core/dev/aac/core/hud/WatermarkModelTest.java
aac-core/dev/aac/core/human/AimNoiseTest.java
aac-core/dev/aac/core/human/ClickTimingTest.java
aac-core/dev/aac/core/human/HumanProfileTest.java
aac-core/dev/aac/core/human/JitterTest.java
aac-core/dev/aac/core/human/MouseSensitivityTest.java
aac-core/dev/aac/core/human/RngTest.java
aac-core/dev/aac/core/human/RotationPathTest.java
aac-core/dev/aac/core/human/RotationUtilTest.java
aac-core/dev/aac/core/human/StrafeMathTest.java
aac-core/dev/aac/core/i18n/I18nCoverageTest.java
aac-core/dev/aac/core/i18n/I18nTest.java
aac-core/dev/aac/core/i18n/LangTest.java
aac-core/dev/aac/core/i18n/LanguageTest.java
aac-core/dev/aac/core/i18n/MiniJsonTest.java
aac-core/dev/aac/core/inventory/InventorySlotsTest.java
aac-core/dev/aac/core/modules/AimAssistModuleTest.java
aac-core/dev/aac/core/modules/AimSmoothingModelTest.java
aac-core/dev/aac/core/modules/AimTargetSelectorTest.java
aac-core/dev/aac/core/modules/AntiAfkModuleTest.java
aac-core/dev/aac/core/modules/AntiBotModelTest.java
aac-core/dev/aac/core/modules/AntiBotModuleTest.java
aac-core/dev/aac/core/modules/AntiDebuffModuleTest.java
aac-core/dev/aac/core/modules/AntiFireballModuleTest.java
aac-core/dev/aac/core/modules/AntiVoidModuleTest.java
aac-core/dev/aac/core/modules/ArmorStatusModuleTest.java
aac-core/dev/aac/core/modules/ArmorSwitchModuleTest.java
aac-core/dev/aac/core/modules/AutoArmorModuleTest.java
aac-core/dev/aac/core/modules/AutoBlockModuleTest.java
aac-core/dev/aac/core/modules/AutoClickerModuleTest.java
aac-core/dev/aac/core/modules/AutoEatModuleTest.java
aac-core/dev/aac/core/modules/AutoGapModuleTest.java
aac-core/dev/aac/core/modules/AutoHealModuleTest.java
aac-core/dev/aac/core/modules/AutoItemModuleTest.java
aac-core/dev/aac/core/modules/AutoPearlModuleTest.java
aac-core/dev/aac/core/modules/AutoReconnectModuleTest.java
aac-core/dev/aac/core/modules/AutoRespawnModuleTest.java
aac-core/dev/aac/core/modules/AutoToolModuleTest.java
aac-core/dev/aac/core/modules/AutoTotemModuleTest.java
aac-core/dev/aac/core/modules/AutoWeaponModuleTest.java
aac-core/dev/aac/core/modules/BacktrackModuleTest.java
aac-core/dev/aac/core/modules/BedPlatesModuleTest.java
aac-core/dev/aac/core/modules/BlinkModuleTest.java
aac-core/dev/aac/core/modules/BlockEspModuleTest.java
aac-core/dev/aac/core/modules/BlockInModuleTest.java
aac-core/dev/aac/core/modules/BlockOverlayModuleTest.java
aac-core/dev/aac/core/modules/BridgeAssistModuleTest.java
aac-core/dev/aac/core/modules/CapeModuleTest.java
aac-core/dev/aac/core/modules/ChamsModuleTest.java
aac-core/dev/aac/core/modules/ChatFilterModuleTest.java
aac-core/dev/aac/core/modules/ChatSpammerModuleTest.java
aac-core/dev/aac/core/modules/ChestStealerModuleTest.java
aac-core/dev/aac/core/modules/ClearWaterModuleTest.java
aac-core/dev/aac/core/modules/ClockModuleTest.java
aac-core/dev/aac/core/modules/CompassModuleTest.java
aac-core/dev/aac/core/modules/CooldownTrackerModelTest.java
aac-core/dev/aac/core/modules/CoordsFpsModuleTest.java
aac-core/dev/aac/core/modules/DuelInfoModuleTest.java
aac-core/dev/aac/core/modules/EspTracersModuleTest.java
aac-core/dev/aac/core/modules/FakeLagModuleTest.java
aac-core/dev/aac/core/modules/FastBreakModuleTest.java
aac-core/dev/aac/core/modules/FastPlaceModuleTest.java
aac-core/dev/aac/core/modules/FreeCamModuleTest.java
aac-core/dev/aac/core/modules/FreeLookModelTest.java
aac-core/dev/aac/core/modules/FreeLookModuleTest.java
aac-core/dev/aac/core/modules/FriendsModuleTest.java
aac-core/dev/aac/core/modules/FullbrightModuleTest.java
aac-core/dev/aac/core/modules/HitColorModuleTest.java
aac-core/dev/aac/core/modules/HitSelectModuleTest.java
aac-core/dev/aac/core/modules/HitboxesModuleTest.java
aac-core/dev/aac/core/modules/InventoryBlurModuleTest.java
aac-core/dev/aac/core/modules/InventoryCleanerModuleTest.java
aac-core/dev/aac/core/modules/InventoryManagerModuleTest.java
aac-core/dev/aac/core/modules/ItemEspModuleTest.java
aac-core/dev/aac/core/modules/JumpResetModuleTest.java
aac-core/dev/aac/core/modules/KeystrokesModuleTest.java
aac-core/dev/aac/core/modules/LagRangeModuleTest.java
aac-core/dev/aac/core/modules/MLGModuleTest.java
aac-core/dev/aac/core/modules/MacrosModuleTest.java
aac-core/dev/aac/core/modules/MisplaceModuleTest.java
aac-core/dev/aac/core/modules/ModuleSettingsSanityTest.java
aac-core/dev/aac/core/modules/ModulesTest.java
aac-core/dev/aac/core/modules/NameProtectModuleTest.java
aac-core/dev/aac/core/modules/NametagsModuleTest.java
aac-core/dev/aac/core/modules/NoClickDelayModuleTest.java
aac-core/dev/aac/core/modules/NoFallModuleTest.java
aac-core/dev/aac/core/modules/NoHitDelayModuleTest.java
aac-core/dev/aac/core/modules/NoJumpDelayModuleTest.java
aac-core/dev/aac/core/modules/NoSlowModuleTest.java
aac-core/dev/aac/core/modules/PanicModuleTest.java
aac-core/dev/aac/core/modules/PitchLockModuleTest.java
aac-core/dev/aac/core/modules/PlayerEspModuleTest.java
aac-core/dev/aac/core/modules/PotionStatusModuleTest.java
aac-core/dev/aac/core/modules/ProjectilesModuleTest.java
aac-core/dev/aac/core/modules/RadarModuleTest.java
aac-core/dev/aac/core/modules/ReachDisplayModuleTest.java
aac-core/dev/aac/core/modules/ReachModuleTest.java
aac-core/dev/aac/core/modules/RearviewModuleTest.java
aac-core/dev/aac/core/modules/RefillModuleTest.java
aac-core/dev/aac/core/modules/RightClickerModuleTest.java
aac-core/dev/aac/core/modules/SafeWalkModelTest.java
aac-core/dev/aac/core/modules/SafeWalkModuleTest.java
aac-core/dev/aac/core/modules/ScaffoldModuleTest.java
aac-core/dev/aac/core/modules/ScoreboardModuleTest.java
aac-core/dev/aac/core/modules/SearchModuleTest.java
aac-core/dev/aac/core/modules/SilentAuraModuleTest.java
aac-core/dev/aac/core/modules/SpawnerFinderModuleTest.java
aac-core/dev/aac/core/modules/SprintModuleTest.java
aac-core/dev/aac/core/modules/SprintResetModuleTest.java
aac-core/dev/aac/core/modules/StorageEspModuleTest.java
aac-core/dev/aac/core/modules/StrafeModuleTest.java
aac-core/dev/aac/core/modules/TargetIndicatorModuleTest.java
aac-core/dev/aac/core/modules/TextGuiModuleTest.java
aac-core/dev/aac/core/modules/ThrowDebuffModuleTest.java
aac-core/dev/aac/core/modules/ThrowPotModuleTest.java
aac-core/dev/aac/core/modules/TimeChangerModuleTest.java
aac-core/dev/aac/core/modules/TimerModuleTest.java
aac-core/dev/aac/core/modules/TrajectoriesModuleTest.java
aac-core/dev/aac/core/modules/TriggerBotModuleTest.java
aac-core/dev/aac/core/modules/VelocityModuleTest.java
aac-core/dev/aac/core/modules/WTapModuleTest.java
aac-core/dev/aac/core/modules/WatermarkModuleTest.java
aac-core/dev/aac/core/modules/WeatherChangerModuleTest.java
aac-core/dev/aac/core/modules/XrayModuleTest.java
aac-core/dev/aac/core/modules/combat/ClickDelayModelTest.java
aac-core/dev/aac/core/modules/combat/ReachDistanceModelTest.java
aac-core/dev/aac/core/modules/combat/TargetSwitchModelTest.java
aac-core/dev/aac/core/modules/hud/ArmorStatusModelTest.java
aac-core/dev/aac/core/modules/hud/CapeModelTest.java
aac-core/dev/aac/core/modules/hud/ChatFilterModelTest.java
aac-core/dev/aac/core/modules/hud/ChatMessageSplitModelTest.java
aac-core/dev/aac/core/modules/hud/CompassModelTest.java
aac-core/dev/aac/core/modules/hud/CoordsFpsModelTest.java
aac-core/dev/aac/core/modules/hud/CrosshairSpreadModelTest.java
aac-core/dev/aac/core/modules/hud/DuelInfoModelTest.java
aac-core/dev/aac/core/modules/hud/HudClockModelTest.java
aac-core/dev/aac/core/modules/hud/HudFormatsTest.java
aac-core/dev/aac/core/modules/hud/HudLayoutTest.java
aac-core/dev/aac/core/modules/hud/HudSnapshotTest.java
aac-core/dev/aac/core/modules/hud/KeystrokesModelTest.java
aac-core/dev/aac/core/modules/hud/MacroModelTest.java
aac-core/dev/aac/core/modules/hud/NameProtectModelTest.java
aac-core/dev/aac/core/modules/hud/NameTagsModelTest.java
aac-core/dev/aac/core/modules/hud/NametagScaleModelTest.java
aac-core/dev/aac/core/modules/hud/NotificationsModelTest.java
aac-core/dev/aac/core/modules/hud/PotionColorModelTest.java
aac-core/dev/aac/core/modules/hud/PotionStatusModelTest.java
aac-core/dev/aac/core/modules/hud/PotionTimingModelTest.java
aac-core/dev/aac/core/modules/hud/RadarModelTest.java
aac-core/dev/aac/core/modules/hud/ReachDisplayModelTest.java
aac-core/dev/aac/core/modules/hud/ScoreboardModelTest.java
aac-core/dev/aac/core/modules/hud/ScoreboardParserModelTest.java
aac-core/dev/aac/core/modules/hud/TabListModelTest.java
aac-core/dev/aac/core/modules/hud/TargetIndicatorModelTest.java
aac-core/dev/aac/core/modules/hud/TargetInfoModelTest.java
aac-core/dev/aac/core/modules/hud/TextGuiModelTest.java
aac-core/dev/aac/core/modules/inventory/ArmorEvaluatorTest.java
aac-core/dev/aac/core/modules/inventory/ArmorSwapSelectorModelTest.java
aac-core/dev/aac/core/modules/inventory/ChestLootModelTest.java
aac-core/dev/aac/core/modules/inventory/HotbarSelectionModelTest.java
aac-core/dev/aac/core/modules/inventory/InventoryCleanerModelTest.java
aac-core/dev/aac/core/modules/inventory/InventorySortModelTest.java
aac-core/dev/aac/core/modules/movement/BlinkModelTest.java
aac-core/dev/aac/core/modules/movement/TimerCalculationModelTest.java
aac-core/dev/aac/core/modules/render/AngleMathModelTest.java
aac-core/dev/aac/core/modules/render/BedPlatesModelTest.java
aac-core/dev/aac/core/modules/render/BlockEspCollectModelTest.java
aac-core/dev/aac/core/modules/render/BlockEspModelTest.java
aac-core/dev/aac/core/modules/render/BlockFaceModelTest.java
aac-core/dev/aac/core/modules/render/BlockReachModelTest.java
aac-core/dev/aac/core/modules/render/BoxOutlineModelTest.java
aac-core/dev/aac/core/modules/render/CameraMathTest.java
aac-core/dev/aac/core/modules/render/ChamsModelTest.java
aac-core/dev/aac/core/modules/render/EntityFilterModelTest.java
aac-core/dev/aac/core/modules/render/EspModelTest.java
aac-core/dev/aac/core/modules/render/EspRenderTest.java
aac-core/dev/aac/core/modules/render/FovModelTest.java
aac-core/dev/aac/core/modules/render/ItemEspModelTest.java
aac-core/dev/aac/core/modules/render/LookVectorModelTest.java
aac-core/dev/aac/core/modules/render/RayTraceModelTest.java
aac-core/dev/aac/core/modules/render/RenderCullingModelTest.java
aac-core/dev/aac/core/modules/render/RenderMathTest.java
aac-core/dev/aac/core/modules/render/SilentAuraModelTest.java
aac-core/dev/aac/core/modules/render/SkeletonModelTest.java
aac-core/dev/aac/core/modules/render/StorageEspModelTest.java
aac-core/dev/aac/core/modules/render/TrajectoryModelTest.java
aac-core/dev/aac/core/modules/render/XrayModelTest.java
aac-core/dev/aac/core/modules/world/DeathScreenModelTest.java
aac-core/dev/aac/core/render/ProjectileModelTest.java
aac-core/dev/aac/core/state/AacModuleTest.java
aac-core/dev/aac/core/state/BindManagerTest.java
aac-core/dev/aac/core/state/CategoryTest.java
aac-core/dev/aac/core/state/FriendsModelTest.java
aac-core/dev/aac/core/state/JsonTest.java
aac-core/dev/aac/core/state/KeyChordModelTest.java
aac-core/dev/aac/core/state/KeyNamesTest.java
aac-core/dev/aac/core/state/KeybindConflictModelTest.java
aac-core/dev/aac/core/state/ModuleManagerTest.java
aac-core/dev/aac/core/state/ProfileStoreTest.java
aac-core/dev/aac/core/state/ProfileTest.java
aac-core/dev/aac/core/state/ProfileValidatorTest.java
aac-core/dev/aac/core/state/SettingTest.java
aac-core/dev/aac/core/ui/ClickGuiStateTest.java
aac-core/dev/aac/core/ui/HudDragModelTest.java
aac-core/dev/aac/core/ui/HudEditorStateTest.java
aac-core/dev/aac/core/ui/HudRenderLayoutTest.java
aac-core/dev/aac/core/ui/HudSnapModelTest.java
aac-core/dev/aac/core/ui/HudVisibilityModelTest.java
aac-core/dev/aac/core/ui/HudWidgetLayoutTest.java
aac-core/dev/aac/core/ui/HudWidgetRegistryTest.java
aac-core/dev/aac/core/util/ChatFormatTest.java
aac-core/dev/aac/core/util/ColorUtilTest.java
aac-game/dev/aac/game/BridgeContractTest.java
aac-game/dev/aac/game/CbBridgeWorldBindingTest.java
aac-game/dev/aac/game/CbRoutingTest.java
aac-game/dev/aac/game/ChatCommandHookTest.java
aac-game/dev/aac/game/HookPipelineTest.java
aac-game/dev/aac/game/NameResolverTest.java
aac-game/dev/aac/game/OverlayRendererTest.java
aac-game/dev/aac/game/RenderHookWiringTest.java
aac-game/dev/aac/game/WorldRenderCollectionTest.java
```

</details>

## 最近新增覆盖

### 模型与模块

| 测试类 | 覆盖内容 |
| --- | --- |
| `KeyChordModelTest` | 组合键最多保留 4 个不同的正键码。检查移除、清空和同时按下所有按键的判定。匹配时忽略顺序和重复键。标签按添加顺序显示，`format` 按键码排序，缺少键名时回退到 `KEY_29` 等名称。 |
| `PotionColorModelTest` | 核对常用药水效果的颜色和未知 ID 的默认色 `#9A9AA0`，检查 ID 1 至 27 的颜色均不透明。验证十六进制格式为大写 `#RRGGBB`，调整透明度时将值限制在 0 至 255，保持 RGB 不变。 |
| `BlockFaceModelTest` | 逐面核对方块六个面的偏移量、中心坐标、相邻放置位置和相对面。按法向量中绝对值最大的分量选面，并列时依次优先选 X、Y、Z 轴。另检查零向量和无效面编号。 |
| `LookVectorModelTest` | 核对四个水平方向和俯仰角为 ±90° 时的单位向量，验证向量加法、负数缩放、`null` 参数和欧氏距离。站立和潜行时的视点分别比脚下坐标高 1.62 和 1.54 格。 |
| `CooldownTrackerModelTest` | 检查冷却到期的临界 tick、剩余时间、单项重置和全部清空，覆盖无效键、非正冷却时间、时钟回退和时间差溢出。 |
| `TimerCalculationModelTest` | 检查常见速度下的时长换算、速度范围钳制、零/负时长和 NaN 默认处理，以及连续调整时余数的传递。 |
| `ReachDistanceModelTest` | 检查三维距离、目标盒最近点、触及边界、无效几何数据、有效距离钳制和线性距离衰减。 |
| `AngleMathModelTest` | 检查角度区间归一化、跨边界最短角差与插值、俯仰钳制，以及四个方向的边界映射。 |
| `BlockReachModelTest` | 检查生存与创造模式触及范围、方块边界最近点、站立/潜行视点和方块距离计算。 |
| `FovModelTest` | 检查基础 FOV、疾跑/潜行增量、配置钳制、速度倍率，以及横纵 FOV 换算和无效输入处理。 |
| `EntityFilterModelTest` | 按距离和玩家身份筛选目标，检查等距时保持原顺序、关闭排序后保留输入顺序，以及空条目、距离上下限、玩家计数和最近距离。 |
| `RayTraceModelTest` | 核对六个方向的射线进入方块时命中的面和沿轴命中的距离。另检查起点在实心方块内、超过距离或步数上限，以及方向向量无效或缺少方块查询函数的情况。 |
| `TabListModelTest` | 清理颜色码和空行，限制玩家列表长度，检查返回列表不可修改。统计人数时忽略大小写去重，清理页脚时合并连续空白。 |
| `ChatMessageSplitModelTest` | 优先在空格处分段，合并多余空格。消息恰好达到长度上限时保持完整，单词过长时按上限切分并保留后续文字。另检查空输入、无效长度、默认上限和分段数。 |
| `ArmorSwapSelectorModelTest` | 按护甲类型和最低耐久筛选，优先保留符合条件的当前槽位。否则依次比较防护值和耐久，两者相同时选索引较小的槽位。另检查空候选列表和耐久比例对评分的影响。 |
| `AimSmoothingModelTest` | 验证跨越 ±180° 时沿最短路径转动，恰好相差半圈时取正方向。另检查大角度归一化、速度和单步转角限制、俯仰角范围及到达目标的容差边界。 |
| `TargetSwitchModelTest` | 检查目标保留窗口的到期与重置、等距时的选择顺序和当前目标消失后的处理。排除负数、无穷大和 `NaN` 距离，没有可用候选时保留当前 ID。 |
| `GameApiDefaultsTest` | 用最小实现检查 `GameApi` 的默认返回值，验证切换快捷栏、跳跃和调用 `sendChat(null)` 等操作不会抛出异常。 |
| `ModuleSettingsSanityTest` | 遍历内置模块，检查模块 ID 格式和唯一性、分类、翻译键及模块内设置 ID 的唯一性，验证数值范围、步长和默认值，以及模式默认选项是否有效。 |
| `HotbarSelectionModelTest` | 验证 `HotbarSelectionModel` 优先保留当前匹配的槽位，按剩余耐久比例选取物品，比例相同时选索引较小的槽位。另检查无可用物品和查找首个空槽的情况。 |

### 纯模型测试审计（t-516）

以下测试类已列在原清单中，按功能列出审计涉及的边界用例。

- `CompassModelTest` 和 `HudFormatsTest` 检查八个方位的分界、角度归一化和时区回退。`HudLayoutTest` 和 `TextGuiModelTest` 检查锚点定位、堆叠方向、像素对齐、分类顺序和空列表宽度。
- `ArmorEvaluatorTest` 检查耐久边界、各护甲槽位的最佳装备和升级顺序。`InventoryCleanerModelTest` 检查同名物品分组、保留上限和空条目，并确认分析过程保留原始输入。
- `ChatFilterModelTest` 检查过滤词去重、忽略大小写的匹配与替换，以及空消息和空词表。`FreeLookModelTest` 检查视角保存与恢复、偏航角归一化和俯仰角限制。`SafeWalkModelTest` 检查方块边界、负坐标取整和腾空时跳过方块查询的行为。

### 已有测试类的扩展

- `BuiltinCommandsTest` 检查命令别名、空输入、连续空白和带引号的参数。当前解析器仍按空白分词，`.profile "my profile"` 会得到两个参数。测试还验证 `.to` 只建议 `.toggle`，传入空上下文会被拒绝，上下文抛出异常时命令会返回失败提示，帮助命令仍可用。
- `ModulesTest` 逐项比对 `Modules.ids()`、`createAll()` 和注册结果的顺序，核对分类数量和设置 ID 的唯一性。测试还检查列表不可修改、拒绝空管理器，以及两次注册产生独立实例。在一个管理器中注销模块不会影响另一个管理器。

`aac-game` 的 `OverlayRendererTest` 覆盖了 HUD 预览、时钟、雷达、ESP 和名称标签。

| 场景 | 检查内容 |
| --- | --- |
| HUD 与时钟 | 组件可见性随模块开关变化，编辑器在缺少模块时仍能预览已知组件。核对本地时间、12 小时制、24 小时制和 `INTERVAL` 模式下的显示格式。 |
| 雷达 | 检查缩放后的像素取整和 32 至 128 像素的尺寸限制。雷达按水平距离和方位定位目标，探测范围限制在 8 至 128 格。模块未启用时，编辑器预览仍按范围和玩家、生物筛选设置显示目标。 |
| ESP | 检查方框和追踪线各自的显示条件、三维距离上限、相机朝向与近裁剪面，确认计算相对坐标时只扣除一次相机位移。另检查数据源缺失或相机读取失败时的处理。 |
| 名称标签 | 目标没有名称时隐藏标签。标签随距离淡出时保留 RGB，透明度降到 3 时隐藏，避免字体渲染器将其显示为不透明。 |

这些用例验证渲染前的计算和显示条件。确认 HUD 和 ClickGUI 是否实际绘制时，请按[客户端实测记录](VERIFICATION_LOG.md)中的说明对照首帧日志和游戏画面。

### 快捷键冲突与 AimAssist 滞回

- `KeyNamesTest` 验证常用按键名称、未知键码的回退名称、键盘和鼠标键码的边界及鼠标按钮编号转换。
- `KeybindConflictModelTest` 检查 `KeybindConflictModel` 按键码分组并排序，忽略无效键码和空模块 ID。预查冲突时，模块自身的原绑定不算冲突。
- `BindManagerTest` 验证两个模块绑定同一按键时能查出冲突，改绑后冲突消失。调用 `wouldConflict` 预查新按键不会改变现有绑定。
- `AimAssistModuleTest` 验证目标切换的滞回逻辑。在默认的 8 个 tick 内，若新目标的距离优势未超过 `switch_margin`，就保留当前目标。测试还覆盖窗口到期、自定义 `switch_margin` 和 `sticky_ticks`，以及离开世界或禁用模块后重置窗口。

### 命令、HUD 与渲染

| 模块 | 测试文件 | 覆盖内容 |
| --- | --- | --- |
| aac-core | `CommandSuggestionModelTest.java` | 检查命令前缀匹配、大小写处理和 8 条建议的上限，验证仅在匹配结果唯一时自动补全。 |
| aac-core | `CrosshairSpreadModelTest.java` | 检查移动、潜行和攻击冷却对准星扩散的影响，以及扩散上限和线段端点的排列顺序。 |
| aac-core | `HudClockModelTest.java` | 检查 12 小时制和 24 小时制、秒数显示、时区偏移上限和下限，以及跨日时的时间换算。 |
| aac-core | `ScoreboardParserModelTest.java` | 去除格式码和空行，最多保留 15 行，解析最后一个冒号后的整数，并按指定宽度截断文本。 |
| aac-core | `RenderCullingModelTest.java` | 检查视图空间坐标转换、距离边界和近裁剪面，验证只有在范围内且位于相机前方的目标才可见。 |
| aac-core | `BlockEspCollectModelTest.java` | 按白名单和距离筛选方块，限制返回数量，并验证距离相同时按坐标和方块 ID 排序。 |
| aac-core | `HudVisibilityModelTest.java` | 检查 HUD 组件与模块的对应关系，验证编辑器显示所有已注册组件，正常游戏时则按模块开关决定是否显示。 |
| aac-game | `RenderHookWiringTest.java` | 验证渲染 hook 将原始实体和方块状态传给适配器，并检查空参数、缺少适配器、未知 hook 和回调异常的处理。 |
| aac-game | `WorldRenderCollectionTest.java` | 验证同一实体只记录一次且保留渲染顺序，确认 tick 清空缓存后旧快照不变，并检查多线程下的方块计数与重置。 |

### 世界绑定与 Agent 测试

- `CbBridgeWorldBindingTest.java` 验证首次绑定时若世界对象尚未就绪，桥接层会在对象就绪后重试。即使其他列表已有数据，桥接层也会优先选择父类中字段名精确匹配的实体列表。
- `aac-agent` 的 `AgentCoreTest.java` 覆盖客户端环境识别、不同命名空间下的 hook 映射、聊天拦截与放行，以及字节码改写后的事件分发。

### 其他已有覆盖

- 模块行为：ArmorSwitchModuleTest、ChatFilterModuleTest、FreeCamModuleTest、MLGModuleTest、NameProtectModuleTest、PanicModuleTest、ProjectilesModuleTest、RearviewModuleTest、SpawnerFinderModuleTest、ThrowDebuffModuleTest。
- HUD 与模型：ChatFilterModelTest、DuelInfoModelTest、MacroModelTest、NotificationsModelTest、DeathScreenModelTest、NametagScaleModelTest、HudDragModelTest。
- 背包与操作模型：ChestLootModelTest、InventorySortModelTest、ClickDelayModelTest、NoClickDelayModuleTest，覆盖箱子拾取与背包排序决策、点击延迟模型及模块行为。
- 聊天命令 hook：ChatCommandHookTest 覆盖普通聊天放行、点号命令拦截（包括未知命令）、CoreBridge 安装聊天函数及命令解析。
- Agent 聊天拦截：`AgentCoreTest.chatPlanTargetsObfuscatedVanillaAndSrgForge` 检查 Vanilla/Forge 目标映射；`chatEntryCanCancelOrContinueAndRuntimeFailuresAreIgnored`、`chatHookDoesNotMatchNumericOverload`、`directChatHookEntryUsesSameRuntimeDecision` 验证拦截/放行、重载筛选及 runtime 异常处理。
- 世界渲染 hook：`AgentCoreTest.worldRenderPlanMapsBlockAndEntityHooksAcrossNamespaces` 检查跨命名空间的方块与实体 hook 映射；`patchedWorldEntryDispatchesTheRenderHookName` 验证改写后的世界入口分发渲染 hook 名称。
- 游戏桥接与路由：CbRoutingTest、BridgeContractTest。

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

通过标准：`agent.log` 出现 CB 目标类 `patched ...`，游戏 stdout / 脚本日志有 `[AAC] started=true ticks=...` 且 tick 增长。热 attach 时应看到 `retransformed ... class(es)`。验证 CB 玩家和世界字段的绑定时，另查 `aac.log` 中 `cb bridge installed` 的 `player` 和 `world` 是否均为 `true`。这两项与 `overlay ready` 均不作为 tick/render hook 的通过条件。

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
