# 开发指南

本文面向 AAC 源码开发、模块扩展和客户端接入。分层细节见 [ARCHITECTURE.md](ARCHITECTURE.md)，桥接约定见 [BRIDGE.md](BRIDGE.md)，测试与真实客户端验证见 [TESTING.md](TESTING.md)。

## 开发环境

- 使用完整 **JDK 21** 构建；Gradle Wrapper 固定为 **8.10.2**。从仓库根目录运行 `./gradlew`，Windows 使用 `.\gradlew.bat`。
- Java 编译任务使用 UTF-8，并以 `--release 8` 生成 Java 8 兼容字节码；launcher 因使用 JDK Attach API，采用 `-source 8 -target 8` 并显式加入 `jdk.attach`。
- `aac-core` 不依赖 Minecraft 或第三方客户端 API，游戏对象通过 `GameApi` 隔离；agent 使用 ASM，测试使用 JUnit 5。

## 构建与测试命令

### 运行单元测试

在仓库根目录运行以下命令。四个模块的单元测试都可以在本地运行，无需启动游戏。

```powershell
.\gradlew.bat :aac-core:test :aac-game:test :aac-agent:test
```

Linux 和 macOS 使用 `./gradlew :aac-core:test :aac-game:test :aac-agent:test :aac-api:test`。

下表按测试源码统计，递归查找各目录下的 `*Test.java` 文件，每个文件计一个测试类。`FakeGame.java` 等辅助文件不计入。按包查找测试时可参考 [TESTING.md](TESTING.md#测试类清单)。

| 测试目录 | 测试类数量 |
| --- | ---: |
| `modules/aac-core/src/test/java` | 243 |
| `modules/aac-game/src/test/java` | 17 |
| `modules/aac-agent/src/test/java` | 3 |
| `modules/aac-api/src/test/java` | 4 |
| **合计** | **267** |

新增或删除测试类后，可在仓库根目录用 Python 重新统计。

```powershell
python -c "from pathlib import Path; counts = {m: len(list(Path('modules', m, 'src/test/java').rglob('*Test.java'))) for m in ('aac-core', 'aac-game', 'aac-agent', 'aac-api')}; print(counts, 'total', sum(counts.values()))"
```

只复查某几个模型时，可以用 `--tests` 指定测试类。例如，修改方块放置逻辑后，可以一起检查方块朝向、触及范围和候选位置。当前也覆盖了 agent 日志关闭与 inline dispatch 隔离、CB 世界字段绑定、packet cancel 队列和 world render collection，可分别运行 `AgentLogTest` / `InlineDispatchIsolationTest`、`CbBridgeWorldBindingTest`、`PacketCancelQueueTest` / `WorldRenderCollectionTest`。

```powershell
.\gradlew.bat :aac-core:test --tests '*BlockFaceModelTest' --tests '*BlockReachModelTest' --tests '*BlockPlacementSolverModelTest'
```

下方第一条命令单独运行映射和启动器的测试，这两项不计入上表。第二条命令为客户端验证打包 agent 和启动器。

```powershell
.\gradlew.bat :aac-mapping:test :aac-launcher:test
.\gradlew.bat :aac-agent:shadowJar :aac-launcher:jar
```

### 提交前校验

在仓库根目录运行以下命令。脚本先检查 Python 语法，再依次执行表中的六项检查；前四个 Python 检查也可以单独复查。

```powershell
python tools/check_all.py
```

| 顺序 | 命令或步骤 | 检查内容 |
| --- | --- | --- |
| 1 | `python tools/test_tools.py` | 运行 Python 工具回归测试，覆盖检查器解析、翻译键、链接、档案、文档统计和 `scan_detection.py` JSON 输出。 |
| 2 | `python tools/verify_profiles.py` | 检查 `config/profiles/*.json` 的结构，以及档案引用的模块 ID 和设置 ID。 |
| 3 | `python tools/check_i18n.py` | 比较中英文键集合，检查模块名称、描述和设置的翻译键。 |
| 4 | `python tools/check_links.py` | 检查根目录 `README.md` 和 `docs/*.md` 中的相对链接（含图片）指向的文件或目录是否存在，跳过外部链接和锚点。 |
| 5 | `python tools/check_docs.py` | 对照 `Modules.ids()` 和 `en_us.json`，核对 `docs/*.md` 中的模块总数和语言键总数。 |
| 6 | Java 源码静态检查 | 检查模块 ID 是否重复，按 `ModulesTest.SPEC` 核对 `createAll()`、`ids()` 的顺序和模块分类。core 源码中的非 ASCII 行只触发警告。 |
| 7 | `scan_detection.py` 报告扫描和 Agent JAR 校验 | JAR 存在时，扫描以 JSON 报告模式运行，发现特征只作提示；同时校验 manifest 和关键类。JAR 不存在时两项均为 `SKIP`。 |

`Modules.ids()` 列出 99 个互不重复的模块 ID。`en_us.json` 和 `zh_cn.json` 的键集合相同，各有 441 个顶层键。`check_docs.py` 默认跳过 `CHANGELOG.md` 和 `VERIFICATION_LOG.md`。要同时核对根目录 `README.md` 中的模块总数，可运行 `python tools/check_docs.py --readme`。测试类数量需用[运行单元测试](#运行单元测试)中的 Python 命令另行统计。

`check_all.py` 先检查 tools Python 语法并运行 `test_tools.py`，再依次运行 `verify_profiles.py`、`check_i18n.py`、`check_links.py`、`check_docs.py`、Java 源码静态检查、`scan_detection.py` 报告扫描和 agent JAR 校验；JAR 不存在时扫描与校验显示 `SKIP`。默认跳过 Gradle，等同于 `python tools/check_all.py --skip-gradle`。要额外运行 `:aac-core:test`，使用 `python tools/check_all.py --run-gradle`。脚本优先使用环境变量 `GRADLE` 指定的可执行文件，未设置时在 `PATH` 中查找 `gradle`。两个选项互斥。该选项只运行 core 测试；要测试全部四个模块，请运行上面的 Gradle Wrapper 命令。

### 持续集成（CI）

推送代码或发起拉取请求时，[CI 工作流](../.github/workflows/ci.yml) 在 `ubuntu-latest` 上使用 Temurin JDK 21 运行 `./gradlew build`，构建通过后再配置 Python 3.13，运行 `python tools/check_all.py`。这一步已包含 `check_links.py` 和 `check_docs.py`，无需再加 `--run-gradle`。任一检查失败，脚本都会在汇总后以状态码 1 退出，CI 随之失败。

## 目录结构速览

| 路径 | 内容 |
| --- | --- |
| `modules/aac-api/` | 版本、环境、命名空间和平台等共享契约 |
| `modules/aac-core/` | `GameApi`、模块与设置、档案、i18n、HUD/GUI 状态和核心逻辑 |
| `modules/aac-mapping/` | TSV 映射加载与查询 |
| `modules/aac-agent/` | Java agent、环境探测、hook 计划和字节码改写 |
| `modules/aac-game/` | `GameRuntime`、客户端桥接、名称解析及 HUD/ClickGUI 渲染 |
| `modules/aac-launcher/` | JVM 发现、Attach API 和启动参数 |
| `mapping/<ver>/` | 各版本的 MCP 到运行时名称映射及客户端专用表 |
| `config/profiles/` | 可复制使用的 JSON 档案预设 |
| `tools/` | 映射生成、客户端启动和诊断脚本 |
| `docs/` | 架构、桥接、测试、配置和开发说明 |

core 源码按职责分布在 `game/`、`modules/`、`state/`、`hud/`、`inventory/`、`ui/`、`render/`、`human/`、`command/`、`i18n/` 和 `util/`。模块实现按分类放在 `modules/combat/`、`modules/inventory/`、`modules/hud/`、`modules/movement/`、`modules/render/` 与 `modules/world/`；模型既有 core 通用目录，也有跟随模块分类的 `modules/*/` 目录。新增代码应放入最贴近职责的现有目录，不要把通用模型误放进具体客户端 bridge。

## Core 模型和工具包

`modules/aac-core/src/main/java/dev/aac/core/` 下的模型和工具包按职责分开；它们为模块、HUD 或桥接提供可测试的纯 Java 数据与算法，不会自动成为注册模块。

| 包 | 目录说明 |
| --- | --- |
| `human/` | 点击时序、抖动、鼠标灵敏度、旋转路径和移动数学等行为模型，用于让输入决策保持可控的时序与变化。 |
| `util/` | 聊天格式化、颜色转换等通用工具。 |
| `hud/` | core 通用 HUD 模型；当前为 `WatermarkModel`。模块 HUD 模型位于 `modules/hud/`。 |
| `modules/` 及子目录 | 与模块决策或数据处理绑定的模型，例如战斗、HUD、背包、渲染和世界模型。 |
| `inventory/` | 背包槽位和物品栏算法，例如槽位遍历、选择与整理所需的数据结构。 |
| `render/` | 渲染计算模型，例如投射物轨迹所需的几何数据。 |
| `ui/` | ClickGUI、HUD 编辑器、控件注册表和控件布局状态。 |

### 常用模型与职责

下表按用途列举部分模型，完整路径见[模型文件清单](#模型文件清单)。对应的单元测试放在 `modules/aac-core/src/test/java` 下的同名包中，测试类名在模型名后加 `Test`。

| 用途 | 模型与职责 |
| --- | --- |
| 按键与计时 | `KeyChordModel` 匹配和格式化组合键。`CooldownTrackerModel` 按 tick 跟踪各项冷却时间。`TimerCalculationModel` 按速度换算时长，并保留毫秒取整后的余数。 |
| 聊天消息 | `ChatMessageSplitModel` 尽量按单词分段。`ChatCooldownModel` 根据最短发送间隔和次数上限判断能否发送，也可单独检查消息是否重复。 |
| HUD 显示 | `TabListModel` 清理玩家列表文本，`PotionColorModel` 根据药水效果 ID 选取显示颜色。`ArmorPointsModel` 根据仍有耐久的护甲部位估算护甲值和减伤比例。 |
| 背包与快捷栏 | `ArmorSwapSelectorModel` 按防护值和耐久选择护甲，`HotbarSelectionModel` 按物品名称和剩余耐久选择快捷栏槽位。`InventoryRefillModel` 在快捷栏中匹配的槽位不足时查找可补充物品的背包槽位。 |
| 目标与距离 | `EntityFilterModel` 筛选并排序实体，`TargetSwitchModel` 判断是否保留当前目标，`ReachDistanceModel` 计算到目标包围盒的最近距离。 |
| 视角与方向 | `AimAngleModel` 根据视点和目标坐标计算偏航角与俯仰角，`AimSmoothingModel` 平滑调整视角，`AngleMathModel` 计算最短角差和角度插值。 |
| 视野与射线 | `FovModel` 换算水平与垂直视野角，`LookVectorModel` 计算视点和视线方向，`RayTraceModel` 沿射线查找命中的方块和面。 |
| 方块搜索 | `SearchQueryModel` 解析搜索词，按包含和排除条件匹配方块 ID。`BlockScanModel` 在指定半径的球形范围内查找符合条件的坐标，并限制返回数量。 |
| 方块交互 | `BlockReachModel` 判断方块是否在触及范围内，`BlockFaceModel` 计算面中心和相邻方块坐标。 |
| 方块放置 | `BlockPlacementSolverModel` 逐面查找实心方块周围的空位。`ScaffoldPlacementModel` 计算玩家脚下的方块坐标和朝向放置点的偏航角，并判断何时需要潜行。 |

### 模型文件清单

以下 81 个 `*Model.java` 文件按目录列出，路径相对于 `modules/aac-core/src/main/java/dev/aac/core/`。

```text
command/
  CommandSuggestionModel.java
hud/
  WatermarkModel.java
modules/
  AimSmoothingModel.java
  AntiBotModel.java
  ChatCooldownModel.java
  CooldownTrackerModel.java
  FreeLookModel.java
  SafeWalkModel.java
  SearchQueryModel.java
modules/combat/
  AimAngleModel.java
  ClickDelayModel.java
  JumpResetTimingModel.java
  ReachDistanceModel.java
  TargetSwitchModel.java
  VelocityMathModel.java
modules/hud/
  ArmorPointsModel.java
  ArmorStatusModel.java
  CapeModel.java
  ChatFilterModel.java
  ChatMessageSplitModel.java
  CompassModel.java
  CoordsFpsModel.java
  CrosshairSpreadModel.java
  DuelInfoModel.java
  HudClockModel.java
  KeystrokesModel.java
  MacroModel.java
  NameProtectModel.java
  NametagScaleModel.java
  NameTagsModel.java
  NotificationsModel.java
  PotionColorModel.java
  PotionStatusModel.java
  PotionTimingModel.java
  RadarModel.java
  ReachDisplayModel.java
  ScoreboardModel.java
  ScoreboardParserModel.java
  TabListModel.java
  TargetIndicatorModel.java
  TargetInfoModel.java
  TextGuiModel.java
modules/inventory/
  ArmorSwapSelectorModel.java
  ChestLootModel.java
  HotbarSelectionModel.java
  InventoryCleanerModel.java
  InventoryRefillModel.java
  InventorySortModel.java
modules/movement/
  BlinkModel.java
  ScaffoldPlacementModel.java
  TimerCalculationModel.java
modules/render/
  AngleMathModel.java
  BedPlatesModel.java
  BlockEspCollectModel.java
  BlockEspModel.java
  BlockFaceModel.java
  BlockPlacementSolverModel.java
  BlockReachModel.java
  BoxOutlineModel.java
  ChamsModel.java
  EntityFilterModel.java
  EspModel.java
  FovModel.java
  ItemEspModel.java
  LookVectorModel.java
  RayTraceModel.java
  RenderCullingModel.java
  SilentAuraModel.java
  SkeletonModel.java
  StorageEspModel.java
  TrajectoryModel.java
  XrayModel.java
modules/world/
  BlockScanModel.java
  DeathScreenModel.java
render/
  ProjectileModel.java
state/
  FriendsModel.java
  KeybindConflictModel.java
  KeyChordModel.java
ui/
  HudDragModel.java
  HudSnapModel.java
  HudVisibilityModel.java
```

新增模型时，按职责选择目录。通用模型放在 `command/`、`hud/`、`render/`、`state/` 或 `ui/`，与模块决策相关的模型放在 `modules/` 或对应的分类目录。客户端反射逻辑留在 bridge 中。

## 模块注册

内置模块由 `modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java` 的 `createAll()` 按稳定展示顺序创建，顺序是 Combat、Movement、Render、Inventory、World、HUD。`RootState.start()` 在 `ModuleManager` 为空时调用 `Modules.register(modules)`；`register` 会遍历 `createAll()` 的结果逐个注册。`ids()` 保存相同顺序的稳定 ID，新增或移动模块时必须同步维护两个列表。

按当前源码逐项核对，`createAll()` 与 `ids()` 顺序对应，共注册 99 个模块：

| 分类 | 数量 |
| --- | ---: |
| Combat | 18 |
| Movement | 16 |
| Render | 25 |
| Inventory | 14 |
| World | 8 |
| HUD | 18 |
| **合计** | **99** |

分类注释就是注册边界；不要只根据类名或界面显示数量推断分类。模块 ID 是档案、命令和桥接查找使用的稳定键，例如 `aim_assist`、`hit_select`、`fullbright` 和 `coords_fps`。

## 新增模块：八步

1. 在 `modules/aac-core/src/main/java/dev/aac/core/modules/` 新建类并继承 `AacModule`，通过 `category()` 返回分类，通过 `id()` 返回稳定且唯一的档案 ID。
2. 用 `Setting.bool/number/mode/key/color/text(...)` 创建设置，并用 `add(...)` 注册；设置 ID 必须唯一，标签键由 `Setting.labelKey()` 生成为 `setting.<setting-id>`。
3. 按需要覆写 `onEnable`、`onDisable`、`onTick`、`onWorldJoin`、`onWorldLeave`、`onAttack` 或 `onDamage`；模块通过 `GameApi` 与游戏交互，不直接引用 Minecraft 类。
4. 在 `Modules.createAll()` 的对应分类中按展示顺序加入新模块，并在 `Modules.ids()` 的相同位置登记同一个 ID，保持两个列表一一对应。
5. 在 `modules/aac-core/src/main/resources/assets/aac/lang/zh_cn.json` 和 `en_us.json` 中加入 `module.<id>.name`、`module.<id>.desc`，以及每个设置对应的 `setting.<setting-id>` 翻译键。
6. 在 `modules/aac-core/src/test/java/dev/aac/core/modules/` 添加 JUnit 5 测试，用 `FakeGame` 驱动模块和 tick，覆盖默认值、边界、开关及目标行为，不启动真实游戏。
7. 如果功能依赖尚未提供的客户端数据或动作，检查 `GameApi` 和 `modules/aac-game/` 的 bridge；在适当的 bridge 中补齐能力，并保留缺失成员时安全的默认行为。纯核心模块不需要修改 bridge。
8. 如果模块需要随预设启用或配置，在 `config/profiles/<name>.json` 的 `moduleState.enabled` 或 `moduleState.settings` 中加入示例，并确认未知模块和设置的兼容处理。

一个完整的新增模块改动应同时具备模块源码、稳定 ID 注册、设置翻译、行为测试和必要的 profile 素材。若逻辑可以脱离客户端反射独立计算，应把它提取为 `*Model.java`，放入上面的职责目录并添加对应模型测试；若需要游戏字段或动作，则补充 `GameApi`/bridge 接线和缺失成员的安全默认值。新增模块不应只提交界面开关而没有 `Modules.java` 注册、i18n 键或测试覆盖。

## 桥接接入与模块接线

`VanillaBridge` 和 `CbBridge` 都先绑定客户端对象，再调用 `RootState.get().setGameApi(this)`、`RootState.get().start()`，之后模块通过 `RootState.get().modules()` 取得。桥接代码按稳定 ID 查找模块，典型形式如下：

```java
AacModule module = RootState.get().modules().get("module_id");
if (module instanceof SomeModule && module.isEnabled()) {
    SomeModule typed = (SomeModule) module;
    // 使用 typed 的决策方法，并通过 GameApi 执行动作
}
```

`VanillaBridge` 的 `wireModules()` 在启动后为 `aim_assist` 注入目标提供器；tick、点击和游戏状态修改路径还会用同样的 `RootState.get().modules().get("id")` 方式接入 `hit_select`、`pitch_lock`、`no_slow`、`timer`、`fullbright` 等模块。查找失败、类型不符或成员不可用时应直接返回安全默认值。

`CbBridge` 使用同一个 `RootState` 和 `ModuleManager`，例如左键处理后调用 `RootState.get().modules().dispatchAttack(this)`；当前没有 VanillaBridge 那样的额外 `wireModules()` 目标提供器。为 CB 增加依赖客户端字段的模块时，在 `CbBridge` 中按稳定 ID 查找模块，使用 CB 的反射数据，并对缺失字段保留默认行为。

模块本身的通用决策放在 `aac-core`，客户端字段查找、动作调用和 HUD 数据填充放在对应 bridge；不要把 Minecraft 或 CheatBreaker 类型泄漏到 core。

## 新增游戏版本或客户端

先核实目标 JVM、Minecraft 版本、运行时类名、方法描述符和客户端构建，再按下面清单接入：

- 在 `mapping/<ver>/` 放入 UTF-8、Tab 分隔的映射表；需要生成 MCP/SRG/OBF 表时更新 `tools/build_mappings.py`，并确认 `Mappings` 加载该版本资源。
- 在 `modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java` 添加实际 tick/render 等 hook 目标；在 `AacAgent.buildSpecs()` 登记对应计划，并检查不同客户端规则是否会误命中。
- 在 `modules/aac-game/src/main/java/dev/aac/game/` 实现或扩展 bridge：实现 `CoreBridge.Adapter` 与核心 `GameApi`，并按可用数据提供 `HudSource`；验证玩家、世界、按键、动作和渲染绑定。
- 若命名规则不同，更新 `NameResolver.Mode`、探测逻辑、映射和测试。现有模式为 `NAMED`、`SRG`、`OBF`、`CB`，先判断能否复用。
- 在 `CoreBridge` 中加入新 bridge 的运行时路由；若通过反射加载，检查类加载器可见性以及 `install`、`tick`、渲染回调的转发。
- 补充 `AgentCoreTest`、`NameResolverTest`、`HookPipelineTest` 等对应测试，并更新受影响的架构、桥接、测试和开发说明。

映射与 hook 描述符必须以目标客户端实际字节码为准。冷启动和热 attach 都要验证：agent 日志中的 patch/retransformation 只证明改写阶段，持续增长的 tick 统计才说明 hook 到达 runtime；渲染事件计数也不等同于实际绘制。

## 调试技巧

- 默认核心日志为 `<user.home>/.aac/logs/aac.log`，agent 日志由启动方式和实现配置决定；启动目标 JVM 时可用 `-Daac.home=<目录>` 改变 AAC home 根目录，随后检查 `<目录>/logs/`。
- 临时关闭 AAC 和 agent 文件日志时，可在目标 JVM 参数中加入 `-Daac.nolog=true`；这会跳过日志写入和日志目录创建。排查问题时不要同时启用它，否则 `aac.log` 与 `agent.log` 都不会留下证据。
- 查 agent 输出中的 `agent start (premain)` 或 `agent start (hot-inject)`、`patched ...`；热 attach 还应查 `retransformed ... class(es)`。
- 游戏 stdout 的 `[AAC] ...` 行包含 `GameRuntime.summary()` 统计。观察 `started` 与 `ticks` 是否持续增长；`overlays` 和 `renders` 是收到 hook 的次数，不代表渲染成功。
- 查 `aac.log` 的 `bridge installed ...`、`cb bridge installed ...` 和 `overlay ready ...`，确认桥接与渲染绑定；实际发生首绘后再检查 HUD 或 ClickGUI 的首绘日志。
- 若 hook 已命中但模块不工作，沿 `GameRuntime` → `CoreBridge` → bridge → `RootState` / `ModuleManager` 检查事件和数据，再核对 `NameResolver` 模式、运行时成员映射及 `GameApi` 默认返回值。单元测试与真实客户端证据的区别见 [TESTING.md](TESTING.md)。
- 调试聊天命令时，在已接入的 1.8.9 客户端聊天栏输入 `.help`、`.modules`、`.toggle sprint`、`.profile` 或 `.lang en_us`，观察点号命令是否被拦截且没有作为普通消息发出。普通聊天（例如 `/help`）照常发送，未知点号命令也会被拦截并返回错误。开发时可运行 `:aac-core:test :aac-game:test :aac-agent:test :aac-api:test`，重点检查 `BuiltinCommandsTest`、`ChatCommandHookTest` 和 `AgentCoreTest` 的聊天入口用例。注意 VanillaBridge 的 `sendChat` 可能调用游戏的 `sendChatMessage`，反馈不保证只在本地显示；CB 的 `CbBridge.chat()` 当前为空，需把命令识别/拦截和反馈显示分开排查。入口及限制见 [COMMAND_HOOKS.md](COMMAND_HOOKS.md)。

### 进入世界后用 cbprobe 排查 CB 字段

要核对玩家、背包或药水字段，启动 CheatBreaker 时给游戏 JVM 加上 `-Daac.cbprobe=true`。下面的命令使用已构建的 agent，`--seconds 0` 让游戏保持运行，方便手动进入世界。

```powershell
python tools/run_cb_1889.py --seconds 0 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar --jvm-arg=-Daac.cbprobe=true
```

在本次运行的 `%USERPROFILE%\.aac\logs\aac.log` 中搜索 `cbprobe`。若设置了 `-Daac.home=<目录>`，请查看 `<目录>\logs\aac.log`。

1. `CbBridge` 绑定字段后记录 `cbprobe install`，在 `RootState.start()` 返回后记录 `cbprobe post`。主菜单里看到 `cbprobe no player yet` 很常见，此时玩家对象可能还没创建。
2. 进入世界后，`CbBridge.tick()` 在首次满足 `player() != null` 时执行一次探测，记录 `cbprobe tick`。此前玩家为空的 tick 不会用掉这次机会。同一桥接实例再次进入世界时不会重复探测。
3. 从 `cbprobe player class=` 开始查看玩家字段（`pf`）、背包等子对象字段（`childf`）和药水效果表（`map field`）。若探测抛出异常，查找 `cbprobe failed`。穿戴护甲或使用药水后，还需在游戏中核对 HUD 显示。诊断结束后移除该 JVM 参数。

### Lunar/CB 1.8.9 冒烟

Lunar 和 CheatBreaker 的前置条件、冷启动、热 attach、日志检查点和通过标准统一以 [SMOKE_TEST.md](SMOKE_TEST.md) 为准。构建 agent 后，两个常用冷启动命令如下：

```powershell
python tools/run_lunar_1889.py --java D:\jdk17\bin\java.exe --seconds 40 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar
python tools/run_cb_1889.py --seconds 40 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar
```

需要热 attach 时，按 [SMOKE_TEST.md 的热 attach 命令](SMOKE_TEST.md#热-attach-命令) 先用 `--seconds 0` 启动，再使用文档中的 launcher 命令注入 agent。检查 Lunar 的 `env=LUNAR`、bridge/overlay 和持续增长的 `ticks`；检查 CB 的 `cb bridge installed`、`cb overlay ready` 以及 stdout 中持续增长的 `ticks` 和 `renders`。这些冒烟命令只验证注入、hook、bridge、overlay 和运行时统计，不替代单元测试或 HUD/ClickGUI 的实际画面检查。

## 开发工具

`tools/` 中当前脚本按用途分组如下；参数细节见 [tools/README.md](../tools/README.md)。

| 路径 | 用途 |
| --- | --- |
| `tools/check_all.py` | 检查 Python 语法、`test_tools.py` 回归测试、档案、翻译、相对链接、文档统计、Java 源码、`scan_detection.py` 报告和已构建的 agent JAR，参数见[提交前校验](#提交前校验)。 |
| `tools/test_tools.py` | 用 unittest 回归验证工具脚本的 ID/翻译/链接解析、档案和文档检查及 detection JSON 输出；由 `check_all.py` 自动调用。 |
| `tools/verify_profiles.py` | 校验 `config/profiles/*.json` 中的模块 ID、设置 ID 和结构。 |
| `tools/check_i18n.py` | 检查中英文资源覆盖、模块文案和设置翻译键。 |
| `tools/check_links.py` | 检查根目录 `README.md` 和 `docs/*.md` 中的相对链接，列出目标缺失的链接及其行号。 |
| `tools/check_docs.py` | 核对文档中的 99 个模块 ID 和 441 个英文语言顶层键。 |
| `tools/verify_agent_jar.py` | 检查 agent JAR 的 manifest、关键类及测试源码是否误打包。 |
| `tools/attach_agent.py` | 使用 JDK Attach API 将 agent 加载到已运行的 Java 客户端；适合复现热注入问题。 |
| `tools/scan_detection.py` | 扫描 agent JAR 的类路径、字符串常量和 manifest；`--source` 可附加扫描 agent/game 源码，`--strict` 对明文属性键返回失败。 |
| `tools/bench_core.py` | 测量全模块 tick、HUD 格式化和 ESP 投影的微基准，可保存或对比 `tools/bench/baseline.json`；阈值超出时返回失败状态。测量受 JDK、机器负载和编译输出影响，不作为 JMH 或跨机器结论；方法和限制见 [BENCHMARKS.md](BENCHMARKS.md)。 |
| `tools/run_vanilla_1889.py`、`run_forge_1889.py`、`run_lunar_1889.py`、`run_cb_1889.py` | 用本机已有文件启动相应的 1.8.9 客户端，支持 JVM 参数及日志输出，供集成验证使用。 |
| `tools/regression/forge-1.8.9.ps1`、`lunar-1.8.9.ps1` | 构建并启动客户端回归流程，检查 agent、桥接、overlay 和 tick 日志；环境已准备时可用 `-SkipBuild`。 |
| `docs/SMOKE_TEST.md` | 记录 Vanilla、Forge、Lunar、CheatBreaker 的冷启动/热 attach 命令、日志证据和通过标准。 |
| `tools/build_mappings.py`、`cb_map.py`、`cb_build_table.py` | 从本地映射/补丁材料生成运行时映射或结构诊断表。 |
| `tools/mcclasspath.py` | 从本地版本 JSON 与 libraries 生成 classpath。 |
| `tools/README.md` | 收录 `tools/` 脚本参数、前置条件、运行方式和回归流程的完整说明。 |

Lunar/CB 冒烟按 [SMOKE_TEST.md](SMOKE_TEST.md) 执行，Forge/Lunar 回归脚本和参数见 [tools/README.md](../tools/README.md)。完整脚本清单与参数说明也见 [tools/README.md](../tools/README.md)。参考仓库来源、许可和逐项对照记录见 [REFERENCES.md](REFERENCES.md) 及其中的 `refs/` 分析文档。

## 代码规范

- 新增 Java 代码遵循 Java 8 语法和 API 基线，不使用更高版本语言特性；编译器会以 Java 8 release 设置检查主要模块。
- Java 源文件使用 ASCII 字符；用户可见的中文和英文文案放入 UTF-8 i18n JSON。映射与文档按各自格式使用 UTF-8。
- 缩进使用 4 个空格，不用 Tab；避免无关格式化和跨任务改动。
- 公共类、公共方法及非显然的核心约定添加简明 Javadoc，说明用途、参数或返回值中对调用方重要的语义。
- 测试类使用 `<被测类型>Test` 命名，测试方法使用描述行为的 lowerCamelCase 名称；测试应表达行为和边界，不依赖真实客户端。

## 文档索引

下表只列出当前 `docs/` 目录中实际存在的 Markdown 文件。

| 文件 | 说明 |
| --- | --- |
| [ANTI_DETECTION.md](ANTI_DETECTION.md) | 说明行为拟真、最小侵入和反检测相关的边界与性能注意事项。 |
| [API.md](API.md) | 按 core 源码整理公开 API 的类型、方法和参数约定。 |
| [ARCHITECTURE.md](ARCHITECTURE.md) | 介绍 AAC 的分层、数据流、模块、桥接、渲染和类加载器策略。 |
| [BRIDGE.md](BRIDGE.md) | 记录 `GameRuntime`、`CoreBridge` 及 1.8.9 游戏桥接的接入方式。 |
| [CB_FIELDS_MORE.md](CB_FIELDS_MORE.md) | 记录 CheatBreaker 健康、受击计时和 FPS 等字段的补充分析。 |
| [CB_FIELDS_WORLD.md](CB_FIELDS_WORLD.md) | 记录 CB World/Entity 字段检查结果及当前证据缺口。 |
| [CB_FINDINGS.md](CB_FINDINGS.md) | 汇总 CheatBreaker 1.8.9 的 hook 目标、继承链和运行时发现。 |
| [CB_UPDATE_GUIDE.md](CB_UPDATE_GUIDE.md) | 说明 CB 更新后重新核对补丁、类名、字段和 hook 的步骤。 |
| [CB_WIRING_PLAN.md](CB_WIRING_PLAN.md) | 列出 CB bridge 后续字段接入和 HUD 数据源补齐计划。 |
| [CHANGELOG.md](CHANGELOG.md) | 按阶段记录仓库的功能、修复和文档变更。 |
| [COMPATIBILITY.md](COMPATIBILITY.md) | 汇总不同客户端、注入方式和桥接路径的兼容性实测状态。 |
| [CONFIGURATION.md](CONFIGURATION.md) | 说明 AAC home、日志、档案、JVM 属性和配置文件的用法。 |
| [DEVELOPMENT.md](DEVELOPMENT.md) | 说明开发环境、模块扩展、桥接接线、构建测试和文档位置。 |
| [FAQ.md](FAQ.md) | 回答 AAC 的定位、使用和常见运行问题。 |
| [FEATURE_MATRIX.md](FEATURE_MATRIX.md) | 对照参考客户端功能并标注 AAC 的实现范围和状态。 |
| [GAP_ANALYSIS.md](GAP_ANALYSIS.md) | 区分模块注册、核心模型、桥接能力和实际渲染之间的接线缺口。 |
| [GLOSSARY.md](GLOSSARY.md) | 解释 AAC 中英文术语、模块名和源码配置标识。 |
| [GUI.md](GUI.md) | 说明 ClickGUI、HUD、HUD 编辑器和渲染层的界面行为。 |
| [KEYBINDS.md](KEYBINDS.md) | 列出默认按键及其对应操作。 |
| [LAUNCHER.md](LAUNCHER.md) | 说明 `aac-launcher` 如何发现 JVM、选择进程并执行热注入。 |
| [LOCALIZATION.md](LOCALIZATION.md) | 说明语言枚举、JSON 资源、翻译键和运行时本地化流程。 |
| [MODULES.md](MODULES.md) | 介绍内置模块、设置、`GameApi` 决策接口和模块测试替身。 |
| [PERFORMANCE.md](PERFORMANCE.md) | 说明 tick、渲染回调、日志统计和性能排查方法。 |
| [PROTOCOL.md](PROTOCOL.md) | 记录 agent 注入入口、hook 规格、内联分发和 core 事件协议。 |
| [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md) | 提供发布候选版本的构建、测试、兼容性和证据检查清单。 |
| [RENDER_HOOKS.md](RENDER_HOOKS.md) | 说明渲染 hook 的目标、调用链和排查要点。 |
| [ROADMAP.md](ROADMAP.md) | 描述项目里程碑、验收条件和后续方向。 |
| [TESTING.md](TESTING.md) | 说明单元测试、字节码验证、真实客户端集成和日志判定方法。 |
| [UPGRADING.md](UPGRADING.md) | 说明升级前备份、注入缓存和用户数据迁移注意事项。
