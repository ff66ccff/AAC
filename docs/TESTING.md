# 测试与集成验证

## 原则

所有单元测试都不依赖真实 Minecraft：测试通过纯 Java 逻辑、测试替身和构造的字节码验证模块行为。真实客户端集成由 `tools/run_*_1889.py` 启动并结合运行日志判定；单独看到 launcher 成功或类被 patch，不能证明 hook 持续工作。

| 证据 | 默认路径或格式 | 含义 |
| --- | --- | --- |
| Agent 日志 | `~/.aac/logs/agent.log` | `agent start (premain)` / `agent start (hot-inject)` 表示入口方式；`patched ...` 表示目标类已改写；热注入还应有 `retransformed ... class(es)`。 |
| AAC 游戏日志 | `~/.aac/logs/aac.log` | `bridge installed ...` 表示游戏桥接安装；`overlay ready ...` 表示 overlay 反射绑定就绪。它们各自证明初始化阶段，不代表 HUD/ClickGUI 已实际绘制。可用 `-Daac.home=...` 更改日志根目录。 |
| 游戏 stdout | `[AAC] started=true ticks=...` | 多条统计行中的 `ticks` 持续增长，表示 tick hook 到达 runtime。`overlays` 只计 `guiRender` hook 收到次数，不等同于实际绘制次数。 |

## 运行测试

从仓库根目录运行 core、game、agent 三个模块的测试：

```sh
./gradlew :aac-core:test :aac-game:test :aac-agent:test
```

Windows 可运行 `.\gradlew.bat :aac-core:test :aac-game:test :aac-agent:test`，或使用本地 Gradle **8.10.2** 执行同样的任务。其余模块可按需运行，例如：

```sh
./gradlew :aac-mapping:test :aac-launcher:test
./gradlew :aac-agent:shadowJar
```

## 测试类清单

以下数量按本次指定的 `modules/aac-core/src/test` 与 `modules/aac-game/src/test` 下实际存在的 `*Test.java` 文件统计，每个文件计为一个测试类；不计 `FakeGame.java` 和不以 `Test.java` 结尾的辅助源码。core 有 189 个，game 有 6 个，合计 **195 个测试类**。其中包括 `DuelInfoModuleTest`、`PotionTimingModelTest`、`ChatCommandHookTest` 和 `CbBridgeWorldBindingTest`。

| 模块 | 包 | 测试类数量 |
| --- | --- | ---: |
| aac-core | `dev.aac.core.command` | 3 |
| aac-core | `dev.aac.core.game` | 1 |
| aac-core | `dev.aac.core.hud` | 3 |
| aac-core | `dev.aac.core.human` | 9 |
| aac-core | `dev.aac.core.i18n` | 4 |
| aac-core | `dev.aac.core.inventory` | 1 |
| aac-core | `dev.aac.core.modules` | 105 |
| aac-core | `dev.aac.core.modules.combat` | 1 |
| aac-core | `dev.aac.core.modules.hud` | 23 |
| aac-core | `dev.aac.core.modules.inventory` | 4 |
| aac-core | `dev.aac.core.modules.movement` | 1 |
| aac-core | `dev.aac.core.modules.render` | 14 |
| aac-core | `dev.aac.core.modules.world` | 1 |
| aac-core | `dev.aac.core.render` | 1 |
| aac-core | `dev.aac.core.state` | 9 |
| aac-core | `dev.aac.core.ui` | 7 |
| aac-core | `dev.aac.core.util` | 2 |
| **aac-core 小计** | | **189** |
| aac-game | `dev.aac.game` | 6 |
| **aac-game 小计** | | **6** |
| **合计** | | **195** |

测试命令仍覆盖 core、game、agent 三个 Gradle 模块；上表按本次指定的 core 与 game 测试目录统计，不含 agent 测试类数量。
## 最近新增覆盖

以下覆盖按当前源码目录中实际存在的测试类列出：

- 模块行为：ArmorSwitchModuleTest、ChatFilterModuleTest、FreeCamModuleTest、MLGModuleTest、NameProtectModuleTest、PanicModuleTest、ProjectilesModuleTest、RearviewModuleTest、SpawnerFinderModuleTest、ThrowDebuffModuleTest。
- HUD 与模型：ChatFilterModelTest、DuelInfoModelTest、MacroModelTest、NotificationsModelTest、DeathScreenModelTest。
- 背包与操作模型：ChestLootModelTest、InventorySortModelTest、ClickDelayModelTest，覆盖箱子拾取与背包排序决策、点击延迟模型行为。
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
