# 发布前检查清单

按候选构建逐项验收。以下命令从仓库根目录运行。记录版本、测试日期、客户端构建、Java 版本和日志位置；每次回归使用本次构建的产物。

## 构建与测试

使用完整 JDK 21 和仓库 Gradle Wrapper 8.10.2。执行核心、游戏和 agent 单元测试，并生成自包含 agent：

```powershell
.\gradlew.bat :aac-core:test :aac-game:test :aac-agent:test :aac-agent:shadowJar
```

可用以下命令依次校验配置档案、中英文翻译和 Java 源码。只需复查翻译时，单独运行 `python tools/check_i18n.py` 即可。

```powershell
python tools/check_all.py
```

脚本默认跳过 Gradle。`python tools/check_all.py --run-gradle` 仅追加 `:aac-core:test`，使用环境变量 `GRADLE` 指定的可执行文件，未指定时调用 `gradle`。发布前仍需执行上面的三个模块测试和打包任务。

- [ ] 上述必需任务成功，报告无失败或错误；记录测试结果并保存 `modules/*/build/reports/tests/test/index.html` 与测试 XML。确认 `I18nCoverageTest` 实际通过；若为 `SKIPPED`，不能按全绿处理。
- [ ] 对照[测试类清单](TESTING.md#测试类清单)核对三个模块的 `*Test.java` 文件，共 **214 个测试类**（`aac-core` 204 个、`aac-game` 9 个、`aac-agent` 1 个）。实际执行的用例数以 Gradle 报告为准。
- [ ] 确认 `Modules.ids()` 返回 **99 个唯一模块 ID**。`ModulesTest` 应验证 ID 唯一、顺序及分类一致，所有模块均可从管理器取回。
- [ ] 确认 `en_us.json` 与 `zh_cn.json` 各有 **438 个顶层键**，键集合一致。`check_i18n.py` 应显示 **198 个必需的模块键**齐全，**133 个设置 ID** 均有翻译。
- [ ] 另查重复键、空译文及中英文占位符是否一致。抽查 AimAssist 的 `setting.switch_margin` 和 `setting.sticky_ticks`，对照[本地化文档](LOCALIZATION.md)核实中英文标签。
- [ ] 确认产物 `modules/aac-agent/build/libs/aac-agent.jar` 存在且为本次构建生成。

## 四客户端冒烟

按 [SMOKE_TEST.md](SMOKE_TEST.md) 的前置条件、命令、检查点和通过标准，分别测试 Vanilla 1.8.9、Forge + OptiFine 1.8.9、Lunar Client 1.8.9、CheatBreaker 1.8.9。每个客户端均完成 premain 冷启动和热 attach；每种方式使用独立启动并记录结果及证据路径。

- [ ] 核对 agent 注入与目标类 patch；热 attach 核对 `agent start (hot-inject)`，目标类已加载时检查 `retransformed ... class(es)`。
- [ ] 核对 AAC root、bridge 和 overlay 初始化日志；比较多条 `[AAC] started=true` 统计，确认 `ticks` 持续增长。按客户端检查 HUD/ClickGUI 首次绘制及画面表现；CB 重点看 `renders`，`overlays=0` 本身不判失败。
- [ ] 检查持续异常、崩溃及客户端专属问题；记录客户端构建号、启动方式、日志和截图/视频证据。
- [ ] 在 CB 需要排查当前构建字段绑定时，给游戏 JVM 增加诊断参数 `-Daac.cbprobe=true`，例如：

```powershell
python tools/run_cb_1889.py --seconds 40 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar --jvm-arg=-Daac.cbprobe=true
```

查看本次 `aac.log` 中的 `cbprobe` 条目；探测在安装阶段、安装后及首次 tick 各运行一次。若出现 `cbprobe no player yet`，该次运行不会在进入世界后自动补打玩家字段；按 [CB 更新指南](CB_UPDATE_GUIDE.md) 安排并复核探测时机。完成诊断后移除该参数，避免额外字段日志。

## 聊天命令手测

- [ ] 只在 Vanilla/OptiFine（OBF）和 Forge（SRG）1.8.9 的单人世界执行 [SMOKE_TEST.md 聊天命令回归](SMOKE_TEST.md#聊天命令回归vanilla--forge)：逐条测试 `.help`、`.modules`、`.toggle sprint`（连续两次确认反向切换）、`.lang zh_cn`、现存及不存在的 `.profile <name>`，再发送普通聊天文本。
- [ ] 确认本地命令产生预期反馈且命令原文未发给服务器，普通聊天正常发送；记录 `aac.log` 命令记录。若反馈文字被服务器收到，按冒烟文档判定并记录该限制。
- [ ] 不把 CB 聊天命令列为支持项；CB 当前未接入聊天 hook。其他已知能力与版本限制见[已知问题](KNOWN_ISSUES.md)。

## 文档、版本与发布附件

- [ ] 核对 README、`docs/MODULES.md`、`docs/GUI.md`、`docs/BRIDGE.md` 与本次实现、四端验证结果和已知限制一致；未实测的客户端或版本不写成已支持。
- [ ] 更新 `docs/CHANGELOG.md`，核对版本标识、发布日期、兼容性、修复及限制描述。
- [ ] 核对 `build.gradle.kts` 默认版本与 `-PaacVersion=<version>`；launcher 路径、产物文件名和文档命令一致。
- [ ] 检查待发布文件和打包内容，确认没有密钥、令牌、密码、私钥、真实账号、个人路径或不应公开的日志/崩溃转储；确认许可、依赖声明和随包文档齐全。
- [ ] 检查自包含 agent：`modules/aac-agent/build/libs/aac-agent.jar`；launcher：`modules/aac-launcher/build/libs/aac-launcher-<version>.jar`；发行 ZIP：`build/distributions/AAC-<version>.zip`。解压检查目录结构、版本号、工具、README 和 LICENSE。
- [ ] 单独核对 ZIP 中的 agent。`distZip` 收集普通 `jar` 任务产物，包内版本命名的 agent 不是自包含 JAR；若 ZIP 用于注入，先确认内容满足该用途，避免误标为 `aac-agent.jar`。
- [ ] 记录每个附件的文件名、大小和 SHA-256，并确认它们对应已通过检查的候选版本。
