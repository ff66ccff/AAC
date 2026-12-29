# 开发指南

本文面向 AAC 源码开发、模块扩展和客户端接入。分层细节见 [ARCHITECTURE.md](ARCHITECTURE.md)，桥接约定见 [BRIDGE.md](BRIDGE.md)，测试与真实客户端验证见 [TESTING.md](TESTING.md)。

## 开发环境

本机 Wrapper 缓存中的 Windows 可执行文件路径为 `%USERPROFILE%\.gradle\wrapper\dists\gradle-8.10.2-bin\<hash>\gradle-8.10.2\bin\gradle.bat`；`<hash>` 由 Gradle Wrapper 根据下载包校验值生成。

- 使用完整 **JDK 21** 构建。Gradle Wrapper 固定为 **8.10.2**，从仓库根目录运行 `./gradlew`（Windows：`.\gradlew.bat`）。Wrapper 下载并缓存 Gradle 到本机 Gradle 用户目录；Windows 默认位于 `%USERPROFILE%\.gradle\wrapper\dists\gradle-8.10.2-bin\`。若使用单独安装的本地 Gradle，请确保版本为 8.10.2。
- Java 编译任务使用 UTF-8，并以 `--release 8` 生成 Java 8 兼容字节码；launcher 为使用 JDK Attach API 的例外，采用 `-source 8 -target 8` 并显式加入 `jdk.attach`。
- 测试使用 JUnit 5 和 JUnit Platform，可运行 `./gradlew test` 或单模块任务（例如 `./gradlew :aac-core:test`）。
- `aac-core` 不依赖 Minecraft 或第三方客户端 API；游戏对象通过 `GameApi` 隔离。整个构建并非零第三方库：agent 使用 ASM，测试使用 JUnit 5。游戏客户端本身不作为 Gradle 编译依赖。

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

## 新增模块：八步

1. 在 `modules/aac-core/src/main/java/dev/aac/core/modules/` 新建类并继承 `AacModule`。通过 `category()` 返回合适的 `Category`，通过 `id()` 返回稳定且唯一的档案 ID（例如 `world_notice`）。
2. 用 `Setting.bool/number/mode/key/color/text(...)` 创建设置，并用 `add(...)` 注册，例如 `private final Setting active = add(Setting.bool("world_notice_active", true));`。`add` 会拒绝重复设置 ID；设置标签键由 `Setting.labelKey()` 生成为 `setting.<setting-id>`。
3. 按需要覆写 `onEnable`、`onDisable`、`onTick`、`onWorldJoin`、`onWorldLeave`、`onAttack` 或 `onDamage`。模块经 `GameApi` 与游戏交互，不直接引用 Minecraft 类。
4. 在 `Modules.createAll()` 按展示顺序加入新模块，并在 `Modules.ids()` 的相同位置登记同一个 ID；保持两个列表一致。
5. 在 `modules/aac-core/src/main/resources/assets/aac/lang/zh_cn.json` 和 `en_us.json` 加入 `module.<id>.name`、`module.<id>.desc`，以及每个设置对应的 `setting.<setting-id>` 翻译键。两个语言文件都要更新。
6. 在 `modules/aac-core/src/test/java/dev/aac/core/modules/` 添加 JUnit 5 测试，用现有 `FakeGame` 驱动模块和 tick，覆盖默认值、边界、开关及目标行为；不启动真实游戏。
7. 如果功能依赖尚未提供的客户端数据或动作，检查 `GameApi` 契约和 `modules/aac-game/` 桥接实现；在适当的 bridge 中实现或补齐 `GameApi` / `HudSource` 能力，并保留缺失成员时安全的默认行为。纯核心模块不需要改桥接。
8. 若新模块需要随预设启用或配置，在 `config/profiles/<name>.json` 的 `moduleState.enabled` 或 `moduleState.settings` 中加入示例，并更新该预设的说明；确认未知模块/设置的兼容处理符合预期。

## 新增游戏版本或客户端

先核实目标 JVM、Minecraft 版本、运行时类名、方法描述符和客户端构建，再按下面清单接入。新增版本或客户端可能涉及：

- 在 `mapping/<ver>/` 放入 UTF-8、Tab 分隔的映射表；需要生成 MCP/SRG/OBF 表时更新 `tools/build_mappings.py`，并确认 `Mappings` 加载该版本资源。
- 在 `modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java` 添加实际 tick / render 等 hook 目标；在 `AacAgent.buildSpecs()` 登记对应计划，并检查不同客户端规则是否会误命中。
- 在 `modules/aac-game/src/main/java/dev/aac/game/` 实现或扩展 bridge：实现 `CoreBridge.Adapter` 与核心 `GameApi`，并按可用数据提供 `HudSource`。验证玩家、世界、按键、动作和渲染绑定。
- 若命名规则不同，更新 `NameResolver.Mode` / 探测逻辑，以及需要的 `Namespace`、映射和测试。现有模式为 `NAMED`、`SRG`、`OBF`、`CB`；先判断能否复用，再添加新模式。
- 在 `CoreBridge` 中加入新 bridge 的运行时路由；若通过反射加载，检查类加载器可见性以及 `install`、`tick`、渲染回调的转发。
- 补充 `AgentCoreTest`、`NameResolverTest`、`HookPipelineTest` 等对应测试；更新 `docs/ARCHITECTURE.md`、`docs/BRIDGE.md`、`docs/TESTING.md` 和本开发文档中受影响的说明，并记录实测客户端构建与限制。

映射与 hook 描述符必须以目标客户端实际字节码为准。冷启动和热 attach 都要验证：agent 日志中的 patch / retransformation 只证明改写阶段，持续增长的 tick 统计才说明 hook 到达 runtime；渲染事件计数也不等同于实际绘制。

## 调试技巧

- 默认核心日志为 `<user.home>/.aac/logs/aac.log`，agent 日志为 `<user.home>/.aac/logs/agent.log`。启动目标 JVM 时可用 `-Daac.home=<目录>` 改变 AAC home 根目录，随后检查 `<目录>/logs/`。
- 查 `agent.log` 的 `agent start (premain)` 或 `agent start (hot-inject)`、`patched ...`；热 attach 还应查 `retransformed ... class(es)`。这些信息用于区分注入入口和改写结果。
- 游戏 stdout 的 `[AAC] ...` 行包含 `GameRuntime.summary()` 统计。观察 `started` 与 `ticks` 是否持续增长；`overlays` / `renders` 是收到对应 hook 的次数，不代表渲染成功。
- 查 `aac.log` 的 `bridge installed ...` 和 `overlay ready ...` 诊断桥接与渲染绑定。实际发生首绘后，HUD 会记录 `hud drawn first time on ...`，ClickGUI 会记录 `clickgui drawn first time on ...`；没打开相应画面时不会出现首绘日志。
- 若 hook 已命中但模块不工作，沿 `GameRuntime` → `CoreBridge` → bridge → `RootState` / `ModuleManager` 检查事件和数据；再核对 `NameResolver` 模式、运行时成员映射及 `GameApi` 默认返回值。按 [TESTING.md](TESTING.md) 区分单元测试与真实客户端证据。

## 代码规范

- 新增 Java 代码遵循 Java 8 语法和 API 基线，不使用更高版本语言特性；编译器会以 Java 8 release 设置检查主要模块。
- Java 源文件使用 ASCII 字符；用户可见的中文和英文文案放入 UTF-8 i18n JSON。映射与文档按各自格式使用 UTF-8。
- 缩进使用 4 个空格，不用 Tab；避免无关格式化和跨任务改动。
- 公共类、公共方法及非显然的核心约定添加简明 Javadoc，说明用途、参数或返回值中对调用方重要的语义。
- 测试类使用 `<被测类型>Test` 命名，测试方法使用描述行为的 lowerCamelCase 名称（现有测试也常用 `does...`、`returns...`、`...When...`）；测试应表达行为和边界，不依赖真实客户端。
