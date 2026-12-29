# 发布前检查清单

从仓库根目录按候选版本逐项验收。记录候选版本、日期、JDK、客户端构建、运行方式及日志/证据位置；所有测试和冒烟均使用本次生成的产物。当前实测快照见[验证记录](VERIFICATION_LOG.md)，Vanilla/Forge 的历史记录见仓库 [README](../README.md#当前状态)，本次候选仍须按[冒烟测试](SMOKE_TEST.md)复核。

## 构建与自动检查

使用完整 JDK 21 和仓库 Gradle Wrapper 8.10.2。运行三个模块测试并生成自包含 agent：

```powershell
.\gradlew.bat :aac-core:test :aac-game:test :aac-agent:test :aac-agent:shadowJar
```

CI workflow（`.github/workflows/ci.yml`）使用 Java 21，实际运行完整构建和 Python 汇总检查：

```bash
./gradlew build
python tools/check_all.py
```

- [ ] 确认本次候选对应的 CI workflow 运行成功；其中 `./gradlew build` 和 `python tools/check_all.py` 均通过，并保存运行结果或链接。

本地可复核仓库现有的档案、翻译、Java 源码和文档数字检查：

```powershell
python tools/check_all.py
python tools/check_links.py
python tools/check_docs.py
```

`check_all.py` 会检查 `tools/` 下所有 Python 文件的语法，然后运行 `verify_profiles.py`、`check_i18n.py`、`check_links.py`、`check_docs.py`、Java 源码静态检查，并在 agent JAR 存在时运行 `verify_agent_jar.py`；默认跳过 Gradle。JAR 不存在时校验会显示 `SKIP`，因此发布验收应先生成 JAR。`check_links.py` 检查 README 与 `docs/*.md` 的相对 Markdown 链接，`check_docs.py` 核对文档数字。自动检查不能替代 Gradle 模块测试和客户端冒烟。

- [ ] 三个 Gradle 测试任务和 `:aac-agent:shadowJar` 均成功；确认 `I18nCoverageTest` 没有被跳过。保存测试报告及本次执行结果。
- [ ] 运行 `python tools/check_all.py`，确认档案、翻译、链接、`check_docs.py` 和 Java 源码静态检查均为 PASS。
- [ ] 确认 `check_all.py` 的 Python 语法检查和 JAR 校验均通过；若 JAR 项显示 `SKIP`，先构建 `:aac-agent:shadowJar` 后重跑。
- [ ] 直接运行 `python tools/check_links.py`，确认 README 与 `docs/*.md` 的相对链接均存在。
- [ ] 运行 `python tools/check_docs.py`，确认 `Modules.ids()` 为 **99 个唯一模块 ID**，英文和中文语言文件各有 **441 个顶层键**且键集合一致。
- [ ] 确认本次产物 `modules/aac-agent/build/libs/aac-agent.jar` 存在，并用于后续冒烟。

对本次 agent JAR 生成检测特征报告，并保存输出供发布审阅：

```powershell
python tools/scan_detection.py
python tools/scan_detection.py --source
```

默认模式是报告扫描，发现项仍以退出码 `0` 结束；逐项记录明文属性键等“需处理”项和已接受风险。`--strict` 遇到明文属性键会按设计以退出码 `1` 结束，不应把它当作普通报告的通过条件。该扫描只列出明显特征，不证明不存在其他可检测面。

- [ ] 对本次 JAR 运行上述报告扫描，保存结果并确认每项风险均有处理或接受记录；如需机器可读完整清单，可使用 `python tools/scan_detection.py --json`。

按[核心微基准记录](BENCHMARKS.md)建立并比较同环境基线：

```powershell
python tools/bench_core.py --iterations 20000 --baseline tools/bench/baseline.json --threshold 20
```

- [ ] 确认 `tools/bench/baseline.json` 是候选版本之前在相同环境保存的基线；固定并记录 JDK、CPU 和电源模式，保存比较输出。确认三项指标的变化未超过 20% 阈值；若单次越阈，进行多次独立复测并保存结果，再调查是否稳定复现及其原因。该单轮微基准用于同环境回归参考，不代表客户端帧率。

## 四客户端冒烟

严格按 [SMOKE_TEST.md](SMOKE_TEST.md) 的前置条件、各客户端命令、检查点和通过标准，分别覆盖 Vanilla 1.8.9、Forge + OptiFine 1.8.9、Lunar Client 1.8.9、CheatBreaker 1.8.9。每端分别进行 `premain` 冷启动和热 attach；实际日志核对方法见[验证记录](VERIFICATION_LOG.md)。当前记录已实测 Lunar Genesis 和 CheatBreaker 构建 2026.11.0；Vanilla 官方客户端、Forge 与 OptiFine 组合实例的既有冷启动、热 attach 及 HUD/ClickGUI 记录见仓库 README。既有实测不代替对候选版本的验收。

Forge 和 Lunar 可运行仓库内回归脚本；脚本会先构建 agent（除非传 `-SkipBuild`），启动客户端并检查日志证据：

```powershell
powershell -ExecutionPolicy Bypass -File tools/regression/forge-1.8.9.ps1
powershell -ExecutionPolicy Bypass -File tools/regression/lunar-1.8.9.ps1
```

Vanilla 和 CB 按 `SMOKE_TEST.md` 使用 `tools/run_vanilla_1889.py`、`tools/run_cb_1889.py`；热 attach 时用 `--seconds 0` 启动并记下脚本输出的 PID，再运行 `python tools/attach_agent.py --pid <PID> --jar modules/aac-agent/build/libs/aac-agent.jar`。按冒烟文档使用本机实际路径和客户端环境。CB 热 attach 的已完成实测（含 `retransformed 2 class(es)`、桥接/overlay 初始化和持续增长的 ticks/renders）见[验证记录](VERIFICATION_LOG.md)；Lunar 与其他客户端按本节的四客户端冒烟流程和[SMOKE_TEST.md](SMOKE_TEST.md)逐端复核，既有实测不代替候选版本验收。

- [ ] 每种冷/热注入方式核对 `agent start (premain)` 或 `agent start (hot-inject)` 及目标类 `patched ...`；热 attach 时，目标类已加载且可重转换的情况核对 `retransformed ... class(es)`。
- [ ] 核对 root、bridge、overlay 初始化日志；比较同次运行多条 `[AAC] started=true`，确认 `ticks` 增长。检查 HUD 与 ClickGUI 首帧日志及实际画面；CB 同时观察 `renders`，`overlays=0` 不单独判失败。
- [ ] 记录四端候选版本的通过/失败结果、客户端构建和证据路径，并检查崩溃及持续异常。

## 聊天命令与已知限制

按 [SMOKE_TEST.md 聊天命令回归](SMOKE_TEST.md#聊天命令回归vanilla--forge)，只在 Vanilla/OptiFine（OBF）和 Forge（SRG）1.8.9 单人世界手测 `.help`、`.modules`、`.toggle sprint`（两次）、`.lang zh_cn`、存在/不存在的 `.profile <name>` 及普通聊天。核实命令拦截、反馈和普通聊天行为，并记录 `aac.log`。CB 聊天发送目标已有 hook 插桩记录，但聊天命令端到端行为仍未验证，不得据此宣称 CB 聊天命令可用。

- [ ] 按[验证记录](VERIFICATION_LOG.md)核对本次冒烟证据，并在发布说明和功能描述中引用[已知问题](KNOWN_ISSUES.md)：世界 3D 绘制尚未完成；CB 准星目标 `hitResult`、实体列表内容和聊天命令端到端行为待验证；Xray/Chams 等进世界表现仍待验证；其他 Minecraft 版本与 Fabric 未验证。
- [ ] 只声明已验证的 Minecraft 1.8.9 客户端范围；1.7.10 及其他版本、Fabric 和未验证的客户端构建不得写成已支持。按 KNOWN_ISSUES.md 同步说明版本扩展尚未完成验证。

## 版本、变更记录与发布产物

- [ ] 核对 `build.gradle.kts` 默认版本及 `-PaacVersion=<version>` 覆盖值；确认候选版本号与 launcher 文件名、发行文件名及文档命令一致。
- [ ] 更新并检查 `docs/CHANGELOG.md`：版本号、发布日期、兼容性、变更和已知限制均与候选构建相符。
- [ ] 核对候选产物：`modules/aac-agent/build/libs/aac-agent.jar`、`modules/aac-launcher/build/libs/aac-launcher-<version>.jar`、`build/distributions/AAC-<version>.zip`。确认 ZIP 中版本命名的 agent 是普通 JAR；需要注入时使用 `:aac-agent:shadowJar` 生成的自包含 `aac-agent.jar`。
- [ ] 检查发布附件及 ZIP 内容，确认版本、目录结构、README、LICENSE 和工具齐全；记录文件名、大小与 SHA-256。
