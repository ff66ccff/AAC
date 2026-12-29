# 发布前检查清单

从仓库根目录按候选版本逐项验收。记录候选版本、日期、JDK、客户端构建、运行方式及日志/证据位置；所有测试和冒烟均使用本次生成的产物。四客户端既有实测状态见[验证记录](VERIFICATION_LOG.md)，本次候选仍须按[冒烟测试](SMOKE_TEST.md)复核。

## 构建与自动检查

使用完整 JDK 21 和仓库 Gradle Wrapper 8.10.2。运行三个模块测试并生成自包含 agent：

```powershell
.\gradlew.bat :aac-core:test :aac-game:test :aac-agent:test :aac-agent:shadowJar
```

运行仓库现有的档案、翻译、Java 源码和文档数字检查：

```powershell
python tools/check_all.py
python tools/verify_profiles.py
python tools/check_i18n.py
python tools/check_docs.py
```

`check_all.py` 会运行 `verify_profiles.py`、`check_i18n.py` 和源码静态检查，默认跳过 Gradle；`check_docs.py` 核对文档中的模块数与翻译键数。两者均不能替代上面的三个模块测试。若候选仓库没有 `tools/check_docs.py`，跳过该命令。

- [ ] 三个 Gradle 测试任务和 `:aac-agent:shadowJar` 均成功；确认 `I18nCoverageTest` 没有被跳过。保存测试报告及本次执行结果。
- [ ] `Modules.ids()` 为 **99 个唯一模块 ID**；英文 `en_us.json` 和中文 `zh_cn.json` 各有 **438 个顶层键**且键集合一致。确认 `check_all.py` 中档案、i18n、源码检查均为 PASS，存在时 `check_docs.py` 也为 PASS。
- [ ] 确认本次产物 `modules/aac-agent/build/libs/aac-agent.jar` 存在，并用于后续冒烟。

## 四客户端冒烟

严格按 [SMOKE_TEST.md](SMOKE_TEST.md) 的前置条件、各客户端命令、检查点和通过标准，分别覆盖 Vanilla 1.8.9、Forge + OptiFine 1.8.9、Lunar Client 1.8.9、CheatBreaker 1.8.9。每端分别进行 `premain` 冷启动和热 attach；实际日志核对方法见[验证记录](VERIFICATION_LOG.md)。该记录当前记载四端冷启动、热 attach 均已实测：Vanilla 官方客户端、Forge 与 OptiFine 组合实例、Lunar Genesis、CheatBreaker 构建 2026.11.0。它记录的是既有实测，不代替对候选版本的验收。

Forge 和 Lunar 可运行仓库内回归脚本；脚本会先构建 agent（除非传 `-SkipBuild`），启动客户端并检查日志证据：

```powershell
powershell -ExecutionPolicy Bypass -File tools/regression/forge-1.8.9.ps1
powershell -ExecutionPolicy Bypass -File tools/regression/lunar-1.8.9.ps1
```

Vanilla 和 CB 按 `SMOKE_TEST.md` 直接调用 `tools/run_vanilla_1889.py`、`tools/run_cb_1889.py`；热 attach 对应 `--seconds 0` 启动及文档中的 launcher `attach` 命令。按文档使用本机实际路径和客户端环境。

- [ ] 每种冷/热注入方式核对 `agent start (premain)` 或 `agent start (hot-inject)` 及目标类 `patched ...`；热 attach 时，目标类已加载且可重转换的情况核对 `retransformed ... class(es)`。
- [ ] 核对 root、bridge、overlay 初始化日志；比较同次运行多条 `[AAC] started=true`，确认 `ticks` 增长。检查 HUD 与 ClickGUI 首帧日志及实际画面；CB 同时观察 `renders`，`overlays=0` 不单独判失败。
- [ ] 记录四端候选版本的通过/失败结果、客户端构建和证据路径，并检查崩溃及持续异常。

## 聊天命令与已知限制

按 [SMOKE_TEST.md 聊天命令回归](SMOKE_TEST.md#聊天命令回归vanilla--forge)，只在 Vanilla/OptiFine（OBF）和 Forge（SRG）1.8.9 单人世界手测 `.help`、`.modules`、`.toggle sprint`（两次）、`.lang zh_cn`、存在/不存在的 `.profile <name>` 及普通聊天。核实命令拦截、反馈和普通聊天行为，并记录 `aac.log`。CB 没有聊天 hook，不列为支持项。

- [ ] 发布说明和功能描述引用[已知问题](KNOWN_ISSUES.md)，明确世界 3D 渲染尚未完成、CB 准星目标 `hitResult` 与实体列表内容待验证、CB 聊天 hook 未接入。
- [ ] 只声明已验证的 Minecraft 1.8.9 客户端范围；1.7.10 及其他版本、Fabric 和未验证的客户端构建不得写成已支持。按 KNOWN_ISSUES.md 同步说明版本扩展尚未完成验证。

## 版本、变更记录与发布产物

- [ ] 核对 `build.gradle.kts` 默认版本及 `-PaacVersion=<version>` 覆盖值；确认候选版本号与 launcher 文件名、发行文件名及文档命令一致。
- [ ] 更新并检查 `docs/CHANGELOG.md`：版本号、发布日期、兼容性、变更和已知限制均与候选构建相符。
- [ ] 核对候选产物：`modules/aac-agent/build/libs/aac-agent.jar`、`modules/aac-launcher/build/libs/aac-launcher-<version>.jar`、`build/distributions/AAC-<version>.zip`。确认 ZIP 中版本命名的 agent 是普通 JAR；需要注入时使用 `:aac-agent:shadowJar` 生成的自包含 `aac-agent.jar`。
- [ ] 检查发布附件及 ZIP 内容，确认版本、目录结构、README、LICENSE 和工具齐全；记录文件名、大小与 SHA-256。
