# 发布前检查清单

适用于 AAC 发布候选版本。每项完成后勾选；失败项应修复或明确记录为本次发布不支持的范围。真实客户端测试需记录客户端构建号、Minecraft 版本、premain/attach 方式及日志证据位置。

## 构建与测试

- [ ] 使用 JDK 21 和 Gradle Wrapper 8.10.2（或本地 Gradle 8.10.2）从仓库根目录运行 `gradle test`；所有测试通过，并保存任务结果。
- [ ] 运行 `gradle build`；构建成功，确认根项目构建包含 `distZip`。
- [ ] 运行 `gradle :aac-agent:shadowJar`；确认自包含 agent 已生成：`modules/aac-agent/build/libs/aac-agent.jar`。
- [ ] 运行 `gradle distZip`；确认发行包生成于 `build/distributions/AAC-<version>.zip`。
- [ ] 检查构建日志无未处理异常、测试失败或意外跳过；记录 JDK、Gradle 和版本参数。

## Minecraft 1.8.9 四端冒烟

每端分别完成冷启动 `premain` 与游戏运行后的热 attach。Vanilla / Forge 可用 `tools/run_vanilla_1889.py`、`tools/run_forge_1889.py`；Lunar / CheatBreaker 可用 `tools/run_lunar_1889.py`、`tools/run_cb_1889.py`。冷启动将 `-javaagent:<aac-agent.jar>` 传给对应脚本；热注入先以 `--seconds 0` 启动并取得 PID，再执行：

```powershell
java -cp modules/aac-launcher/build/libs/aac-launcher-<version>.jar dev.aac.launcher.AacLauncher attach <PID> --jar modules/aac-agent/build/libs/aac-agent.jar
```

- [ ] **Vanilla 1.8.9 — premain：** `agent.log` 有 `agent start (premain)` 和 Vanilla 目标类 `patched ...`；游戏 stdout 多条 `[AAC] started=true ticks=...` 中 ticks 持续增长。保存日志片段。
- [ ] **Vanilla 1.8.9 — 热 attach：** launcher 显示 attach 成功；`agent.log` 有 `agent start (hot-inject)`、目标类 `retransformed ... class(es)`（若目标类当时已加载）及/或后续 `patched ...`；ticks 持续增长。保存 launcher、agent 与 stdout 证据。
- [ ] **Forge + OptiFine 1.8.9 — premain：** 使用 Forge 脚本的 `--optifine`；核对 premain、正确目标类 patch、ticks 增长，并记录 `bridge installed ...`（若桥接成功）。保存日志片段。
- [ ] **Forge + OptiFine 1.8.9 — 热 attach：** 核对 launcher 成功、`agent start (hot-inject)`、已加载目标类的 retransform 证据及 ticks 增长。保存 launcher、agent 与 stdout 证据。
- [ ] **Lunar 1.8.9 — premain：** 核对 `env=LUNAR`、Lunar tick 目标类 `patched ...`、脚本输出日志中的 ticks 增长；检查桥接/overlay 日志（若本次验证其可用）。保存日志片段。
- [ ] **Lunar 1.8.9 — 热 attach：** 核对 launcher 成功、`agent start (hot-inject)`、已加载目标类的 retransform 证据及 ticks 增长；保存 launcher、agent 与游戏输出日志。确认未把 agent JAR 加入 `java.class.path`。
- [ ] **CheatBreaker 1.8.9 — premain：** 记录 CB 构建号；核对 CB 目标类 `patched ...` 与 ticks 增长。CB 当前不以 `bridge installed` 或 `overlay ready` 作为通过条件。保存脚本/游戏输出与 agent 日志。
- [ ] **CheatBreaker 1.8.9 — 热 attach：** 核对 launcher 成功、`agent start (hot-inject)`、`retransformed ... class(es)` 与 ticks 增长；记录 CB 构建号并保存 launcher、agent 和游戏输出证据。
- [ ] 对每端确认日志来自本次启动，覆盖正常进入/退出或断开；不能只凭 launcher 成功或单条 `patched` 判定通过。记录 `~/.aac/logs/agent.log`、`~/.aac/logs/aac.log`（如适用）和 stdout/脚本日志位置。

## HUD 与 ClickGUI 手测

- [ ] 在 Vanilla、Forge + OptiFine、Lunar、CheatBreaker 中分别打开实际游戏界面，确认 HUD/ClickGUI 有真实绘制；`overlay ready` 或 `overlays` 计数单独不能证明已绘制。
- [ ] 检查 HUD 首次绘制、文字清晰度、屏幕边缘布局及帧间稳定性；进入/离开世界和切换 GUI 后确认无崩溃或残留绘制。
- [ ] 打开 ClickGUI，检查窗口/分类/模块列表可见，点击、滚动和开关模块交互正常；修改代表性设置并确认显示值更新。
- [ ] 验证按键打开/关闭 ClickGUI、Esc 关闭及游戏输入焦点恢复；检查模块切换和设置变化不会卡住游戏。
- [ ] 若客户端提供限制，记录差异。CheatBreaker 当前 HUD 数据源为空，护甲、药水、实体等依赖数据的 HUD 项按已知限制记录。
- [ ] 保存每端至少一份 HUD 与 ClickGUI 截图或短视频，并附客户端版本、测试日期及结果。

## 中英文 i18n

- [ ] 运行 `gradle :aac-core:test --tests '*I18nCoverageTest'`；测试必须实际执行并通过，零跳过。SKIPPED 不算通过；检查报告中的缺失键并补齐中英文资源后重跑。
- [ ] 核对简体中文与英文资源的键集合完全一致、键数量一致；检查缺失键、重复键、空白译文和占位符不匹配。
- [ ] 检查新增/改名模块、分类、设置、HUD 和 ClickGUI 文案均有中英文资源；在界面中切换语言抽查排版与回退行为。
- [ ] 记录两种语言的键数量、检查方式和测试结果。

## 文档与版本同步

- [ ] 核对 README 中英文的内置模块数量与 `Modules.createAll()` 实际注册数一致；当前 README 记录为 39 个，发布前按代码现状复核并同步状态说明。
- [ ] 检查 `docs/MODULES.md` 的模块清单、ID、设置与实际实现一致。
- [ ] 检查 `docs/GUI.md` 的按键、交互、HUD/ClickGUI 能力和限制与当前行为一致。
- [ ] 检查 `docs/BRIDGE.md` 的客户端桥接能力、可用数据、命名映射和已知限制与实现一致。
- [ ] 更新并核对 `docs/CHANGELOG.md`：本版本新增、修复、限制和兼容性条目准确，发布日期及版本标识一致。
- [ ] 核对 `build.gradle.kts` 的默认版本与发布版本参数 `-PaacVersion=<version>`；产物文件名、README 命令、launcher JAR 路径及 changelog 版本一致，不残留错误的 `SNAPSHOT`。
- [ ] README、测试文档、架构/兼容性说明对 1.8.9 四端支持状态一致；未验证的版本或能力没有写成已支持。

## 仓库与敏感信息

- [ ] 用 `git status` 检查工作区；确认本次发布只包含预期改动，未遗漏必要文件或混入临时产物。
- [ ] 检查待提交/发布的 diff 与新增文件，确认没有密钥、令牌、密码、私钥、个人路径、真实账号信息或不应公开的日志/崩溃转储。
- [ ] 扫描配置、脚本、文档和打包内容中的凭据及本机绝对路径；清理或脱敏后再次检查。
- [ ] 确认许可、第三方依赖声明和随包文档齐全，日志证据不包含个人信息或秘密。

## 发布附件

- [ ] 附上自包含 agent：`modules/aac-agent/build/libs/aac-agent.jar`（由 `:aac-agent:shadowJar` 生成）；确认可作为本地注入所用 agent。
- [ ] 附上 launcher JAR：`modules/aac-launcher/build/libs/aac-launcher-<version>.jar`；确认随包运行依赖齐全或说明依赖位置。
- [ ] 附上发行 ZIP：`build/distributions/AAC-<version>.zip`；解压检查目录结构、版本号、launcher、工具、README 与 LICENSE。
- [ ] 明确核对 ZIP 中的 agent：当前 `distZip` 收集普通 `jar` 任务产物，包内版本命名的 agent 不是自包含 JAR；如果发布 ZIP 要用于注入，先确认其内容满足该用途，避免将它误标为 `aac-agent.jar`。
- [ ] 记录每个附件的文件名、大小和 SHA-256，并确认附件对应本次通过检查的版本。




