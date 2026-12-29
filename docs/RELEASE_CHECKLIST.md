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

`check_all.py` 当前依次检查 `tools/` 下 Python 语法、`test_tools.py` 回归测试、档案、i18n、Markdown 链接、文档数字和 Java 源码静态规则，再对已生成的 agent JAR 执行 `scan_detection.py --json` 报告扫描和 `verify_agent_jar.py`；默认跳过 Gradle。扫描结果以 `PASS-INFO` 汇报，须审阅报告而不是把它当作零发现检查。JAR 不存在时，扫描和 JAR 校验会显示 `SKIP`，因此发布验收应先生成 JAR 再运行。`check_links.py` 检查 README 与 `docs/*.md` 的相对 Markdown 链接，`check_docs.py` 核对文档数字。自动检查不能替代 Gradle 模块测试和客户端冒烟。

- [ ] 三个 Gradle 测试任务和 `:aac-agent:shadowJar` 均成功；确认 `I18nCoverageTest` 没有被跳过。保存测试报告及本次执行结果。
- [ ] 在生成候选 JAR 后运行 `python tools/check_all.py`，确认 Python 语法、档案、i18n、链接、文档数字和 Java 源码静态检查均为 PASS；检查扫描报告并确认 `verify_agent_jar.py` 为 PASS，不能只看汇总退出码。若扫描或 JAR 校验显示 `SKIP`，先构建 `:aac-agent:shadowJar` 后重跑。该脚本默认跳过 Gradle 测试，不能替代上方的 Gradle 测试任务。
- [ ] 单独运行 `python tools/test_tools.py`，确认工具回归测试通过；运行 `python tools/scan_detection.py --json` 审阅当前候选 JAR 的 JSON 报告。`check_all.py` 会运行这两类检查（扫描仅在 JAR 存在时运行），但扫描是报告模式，`PASS-INFO` 不表示没有发现项。
- [ ] 直接运行 `python tools/check_links.py`，确认 README 与 `docs/*.md` 的相对链接均存在。
- [ ] 运行 `python tools/check_docs.py`，确认 `Modules.ids()` 为 **99 个唯一模块 ID**，英文和中文语言文件各有 **441 个顶层键**且键集合一致。
- [ ] 确认本次产物 `modules/aac-agent/build/libs/aac-agent.jar` 存在，并用于后续冒烟。

对本次 agent JAR 生成检测特征报告，并保存输出供发布审阅。默认扫描覆盖 JAR；另运行源码模式以便交叉核对：

```powershell
python tools/scan_detection.py
python tools/scan_detection.py --source
```

默认模式是报告扫描，发现项仍以退出码 `0` 结束；`--source` 是额外源码扫描，不替代 JAR 扫描。报告中的 `property keys` 验收数为 **7 条**，逐项核对并在候选发布记录中作为已接受配置项登记；该类属性键无需清零。扫描器会把它们标为“需处理”，所以应保留原始报告并明确记录接受处置，不得把扫描器标签改述为工具判定已接受。其他类路径、日志字符串和 manifest 属性逐项确认接受依据。`--strict` 遇到明文属性键会按设计以退出码 `1` 结束，不应把它当作普通报告的通过条件。该扫描只列出明显特征，不证明不存在其他可检测面。

- [ ] 对本次 JAR 运行 `python tools/scan_detection.py` 和 `python tools/scan_detection.py --json`，保存完整报告；确认 `property keys` 为 7 条并逐项登记为已接受配置项，不要求为 0。另运行 `python tools/scan_detection.py --source`，保存源码扫描结果并核对差异；逐项记录其余风险的接受或处理结论。

当前明文属性键仍是 `scan_detection.py` 标出的“需处理”项；普通报告模式返回成功不代表风险已消除，`--strict` 遇到这些键会按设计返回状态码 `1`。验收按审阅后的风险处置记录进行：7 条配置项逐项接受并记录，类路径、日志标记和 manifest 属性也注明接受依据。该扫描只覆盖明显特征，不能证明不存在其他检测面。审计背景见[反检测审计](ANTI_DETECTION_AUDIT.md#7-agent-jar-扫描结果2026-12-29)。

按[核心微基准记录](BENCHMARKS.md)建立并比较同环境基线：

```powershell
python tools/bench_core.py --iterations 20000 --baseline tools/bench/baseline.json --threshold 20
```

- [ ] 确认 `tools/bench/baseline.json` 是候选版本之前在相同环境保存的基线；固定并记录 JDK、CPU 和电源模式，保存候选与基线的比较输出。当前基线记录环境为 Windows 11（10.0.26100，AMD64）、AMD Ryzen 9 8945HX、Zulu OpenJDK 21.0.11 LTS；脚本也记录 Python/JDK/操作次数，比较前核对环境与指标。当前基线相对旧读数的模块 tick 耗时下降 41.30%，超出 ±20% 区间；两轮复测分别为 +28.33% 和 +86.29%，第二轮触发状态码 `1`，因此不得将基线变化宣称为稳定提升。有越阈时独立复测并调查；该单轮微基准用于同环境回归参考，不代表客户端帧率。基线方法与现有复测见[基准记录](BENCHMARKS.md)。

## 四客户端冒烟

严格按 [SMOKE_TEST.md](SMOKE_TEST.md) 的前置条件、各客户端命令、检查点和通过标准，分别覆盖 Vanilla 1.8.9、Forge + OptiFine 1.8.9、Lunar Client 1.8.9、CheatBreaker 1.8.9。每端分别进行 `premain` 冷启动和热 attach；当前 2026-12-29 冷启动摘录及四端历史实测矩阵见[验证记录](VERIFICATION_LOG.md#2026-12-29-冷启动-premain-日志摘录)和[四客户端注入实测历史](VERIFICATION_LOG.md#四客户端注入实测历史)。CB 构建 2026.11.0 与 Lunar Genesis 的冷启动日志在验证记录中；两端热 attach 记录分别见[CB 热 attach](VERIFICATION_LOG.md#热-attach-实测cheatbreaker-189)和[Lunar 热 attach](VERIFICATION_LOG.md#热-attach-实测lunar-client-189)。Vanilla 官方客户端和 Forge + OptiFine 组合实例也有冷启动与热 attach 历史记录。既有实测不代替对候选版本的验收。

Forge 和 Lunar 可运行仓库内回归脚本；脚本会先构建 agent（除非传 `-SkipBuild`），启动客户端并检查日志证据：

```powershell
powershell -ExecutionPolicy Bypass -File tools/regression/forge-1.8.9.ps1
powershell -ExecutionPolicy Bypass -File tools/regression/lunar-1.8.9.ps1
```

Vanilla 和 CB 按 `SMOKE_TEST.md` 使用 `tools/run_vanilla_1889.py`、`tools/run_cb_1889.py`；热 attach 时用 `--seconds 0` 启动并记下脚本输出的 PID，再运行 `python tools/attach_agent.py --pid <PID> --jar modules/aac-agent/build/libs/aac-agent.jar`。CB 与 Lunar 已分别完成冷启动和热 attach 实测；CB 热 attach 重转换 2 个类，Lunar 重转换 8 个类，两端均完成桥接和 overlay 初始化。证据见[CB 热 attach](VERIFICATION_LOG.md#热-attach-实测cheatbreaker-189)、[Lunar 热 attach](VERIFICATION_LOG.md#热-attach-实测lunar-client-189)及[冷启动记录](VERIFICATION_LOG.md#2026-12-29-冷启动-premain-日志摘录)。这些记录只证明注入、初始化及回调运行，不证明背包动作、聊天命令或进世界画面通过；候选版本仍须验收。

- [ ] 每种冷/热注入方式核对 `agent start (premain)` 或 `agent start (hot-inject)` 及目标类 `patched ...`；热 attach 时，目标类已加载且可重转换的情况核对 `retransformed ... class(es)`。当前 CB 与 Lunar 热 attach 实测均通过，但本次候选仍须留存自己的结果。
- [ ] 核对 root、bridge、overlay 初始化日志；比较同次运行多条 `[AAC] started=true`，确认 `ticks` 增长。检查 HUD 与 ClickGUI 首帧日志及实际画面；CB 同时观察 `renders`，`overlays=0` 不单独判失败。
- [ ] 记录四端候选版本的通过/失败结果、客户端构建和证据路径，并检查崩溃及持续异常。

## 聊天命令与已知限制

按 [SMOKE_TEST.md 聊天命令回归](SMOKE_TEST.md#聊天命令回归vanilla--forge)，只在 Vanilla/OptiFine（OBF）和 Forge（SRG）1.8.9 单人世界手测 `.help`、`.modules`、`.toggle sprint`（两次）、`.lang zh_cn`、存在/不存在的 `.profile <name>` 及普通聊天。核实命令拦截、反馈和普通聊天行为，并记录 `aac.log`。CB 聊天发送目标已有 hook 插桩记录，但 `CbBridge.chat()` 为空，命令反馈及聊天发送/放行仍未端到端验证，不得据此宣称 CB 聊天命令可用。`packetReceive` 只接入入站 `handleChat` 通知，不等同于聊天命令接收或过滤功能。

- [ ] 按[验证记录](VERIFICATION_LOG.md)核对本次冒烟证据，并在发布说明和功能描述中引用[仍开放项](KNOWN_ISSUES.md)：世界空间 3D 绘制尚未完成；CB 准星目标 `hitResult`、实体列表内容、聊天命令端到端行为及背包护甲动作效果待验证；CB `refill` 尚无自动补货动作；Xray/Chams 等进世界表现仍待验证；除已测的 Minecraft 1.8.9 客户端外，其他 Minecraft 版本与 Fabric 未验证。
- [ ] 只声明已验证的 Minecraft 1.8.9 客户端范围；1.7.10 及其他版本、Fabric 和未验证的客户端构建不得写成已支持。按 KNOWN_ISSUES.md 同步说明版本扩展尚未完成验证。

## 版本、变更记录与发布产物

- [ ] 核对 `build.gradle.kts` 默认版本及 `-PaacVersion=<version>` 覆盖值；确认候选版本号与 launcher 文件名、发行文件名及文档命令一致。
- [ ] 更新并检查 `docs/CHANGELOG.md`：版本号、发布日期、兼容性、变更和已知限制均与候选构建相符。
- [ ] 核对候选产物：`modules/aac-agent/build/libs/aac-agent.jar`、`modules/aac-launcher/build/libs/aac-launcher-<version>.jar`、`build/distributions/AAC-<version>.zip`。确认 ZIP 中版本命名的 agent 是普通 JAR；需要注入时使用 `:aac-agent:shadowJar` 生成的自包含 `aac-agent.jar`。
- [ ] 检查发布附件及 ZIP 内容，确认版本、目录结构、README、LICENSE 和工具齐全；记录文件名、大小与 SHA-256。
