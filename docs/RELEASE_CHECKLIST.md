# 发布前检查清单

按候选构建逐项验收。以下 PowerShell 命令从仓库根目录运行。记录版本、测试日期、客户端构建、Java 版本和日志位置。每次回归使用本次构建的产物。

## 构建与测试

使用完整 JDK 21 和 Gradle Wrapper 8.10.2。先运行仓库检查工具，再运行核心与 agent 测试及全套测试，保留完整报告。

```powershell
.\gradlew.bat --version
python tools/check_all.py
.\gradlew.bat :aac-core:test :aac-agent:test --rerun-tasks
.\gradlew.bat test --rerun-tasks
```

- [ ] 按 **99 个模块** 的发布基线核对 [Modules.java](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 的 `createAll()`、`ids()` 和 `register()`。`ModulesTest` 应验证 ID 唯一、顺序一致、分类正确，且每个模块都能从管理器取回。各类数量应为战斗 18、移动 16、渲染 25、物品栏 14、世界 8、HUD 18。
- [ ] 确认 **测试全绿**，即命令返回码均为 0，预期测试套件均已执行，失败、错误和跳过均为 0。按子项目核对 `modules/*/build/reports/tests/test/index.html` 和 `modules/*/build/test-results/test/TEST-*.xml`，记录总数并保存报告。
- [ ] 单独核对 `I18nCoverageTest` 确实通过。缺少翻译键时该测试会显示 `SKIPPED`，即使 Gradle 打印 `BUILD SUCCESSFUL` 也不能勾选全绿。查看报告中的 `I18n coverage missing keys`，补齐后重新运行上述测试。

```powershell
.\gradlew.bat build :aac-agent:shadowJar distZip
```

- [ ] 构建成功，日志无未处理异常。按文末的附件清单检查自包含 agent、launcher 和发行 ZIP。若使用 `-PaacVersion=<version>`，同步替换下方的 launcher 版本号。

## Minecraft 1.8.9 四端回归

每端分别跑一次 `premain` 和一次热 attach，共 **8 次独立启动**。每次退出游戏后再跑下一项。使用本机测试实例，并按实际位置修改 Java、游戏目录、资源和 natives 路径。Vanilla 和 Forge 各准备一份每行一个绝对 JAR 路径的 classpath 文件，见 [工具说明](../tools/README.md)。Lunar 需要本机 Genesis 缓存，CB 需要启动器下载的 1.8.9 文件和配套 Java。

### 终端一 · 启动游戏

先定义各端参数。`--seconds 600` 让脚本持续收集输出，超时前请正常退出游戏。需要更长时间时调大该值。

```powershell
$agent = (Resolve-Path 'modules/aac-agent/build/libs/aac-agent.jar').Path
$cold = "--jvm-arg=-javaagent:$agent"
$vanilla = @('--java', 'D:\JDK8\bin\java.exe', '--cp', 'cp-vanilla.txt', '--assets', 'D:\MC\assets', '--game-dir', 'D:\MC\vanilla', '--natives', 'D:\MC\vanilla\natives')
$forge = @('--java', 'D:\JDK8\bin\java.exe', '--cp', 'cp-forge.txt', '--assets', 'D:\MC\assets', '--game-dir', 'D:\MC\forge', '--natives', 'D:\MC\forge\natives', '--optifine')
$lunar = @('--java', 'D:\JDK17\bin\java.exe', '--game-dir', 'D:\MC\lunar', '--assets', "$HOME\.lunarclient\shared\assets")
$cb = @('--game-dir', 'D:\MC\cb')
```

冷启动时，逐次选择对应客户端的一行执行。

```powershell
python tools/run_vanilla_1889.py @vanilla $cold --seconds 600 --log "$env:TEMP\vanilla-premain.log"
python tools/run_forge_1889.py   @forge   $cold --seconds 600 --log "$env:TEMP\forge-premain.log"
python tools/run_lunar_1889.py   @lunar   $cold --seconds 600 --log "$env:TEMP\lunar-premain.log"
python tools/run_cb_1889.py      @cb      $cold --seconds 600 --log "$env:TEMP\cb-premain.log"
```

热 attach 时，先用下面对应的一行启动不带 agent 的新进程。等主菜单出现后，在终端二执行注入命令。

```powershell
python tools/run_vanilla_1889.py @vanilla --seconds 600 --log "$env:TEMP\vanilla-attach.log"
python tools/run_forge_1889.py   @forge   --seconds 600 --log "$env:TEMP\forge-attach.log"
python tools/run_lunar_1889.py   @lunar   --seconds 600 --log "$env:TEMP\lunar-attach.log"
python tools/run_cb_1889.py      @cb      --seconds 600 --log "$env:TEMP\cb-attach.log"
```

### 终端二 · 热 attach

使用完整 JDK，按 `list` 输出核对目标游戏的 PID，替换示例中的 `1234`。

```powershell
$launcher = 'modules/aac-launcher/build/libs/aac-launcher-0.1.0-SNAPSHOT.jar'
$agent = (Resolve-Path 'modules/aac-agent/build/libs/aac-agent.jar').Path
java -cp $launcher dev.aac.launcher.AacLauncher list
java -cp $launcher dev.aac.launcher.AacLauncher attach 1234 --jar $agent
```

### 每次启动的检查点

- [ ] 冷启动时，在 `~/.aac/logs/agent.log` 核对 `agent start (premain)` 和对应目标类的 `patched` 记录。
- [ ] 热 attach 时，核对 launcher 的 `attached to … (ok)`、`agent start (hot-inject)` 和已加载目标类的 `retransformed … class(es)`。对之后才加载的目标类检查 `patched` 记录。
- [ ] 在 `~/.aac/logs/aac.log` 查找本次 `root started`，按发布基线核对 `modules=99`。`enabled` 是已启用数量。若注册数有变化，先核对候选构建和模块清单，再同步发布说明。
- [ ] 在脚本的 `--log` 文件中对比至少两条 `[AAC] started=true`，确认 `ticks` 和下表对应的渲染计数持续增长。保存本次启动的日志、热 attach 输出和画面证据。

完成上述检查和下方界面手测后，在各端对应列记录通过或失败，并附证据位置。

| 客户端 | `premain` | 热 attach | 两种方式都要核对 |
| --- | --- | --- | --- |
| Vanilla | 待测 | 待测 | `bridge installed for ave`、`mode=OBF`、`overlay ready`，`overlays` 增长 |
| Forge + OptiFine | 待测 | 待测 | 确认 `--optifine` 生效，`mode=SRG`、`env=FORGE`、`overlay ready`，`overlays` 增长 |
| Lunar Client | 待测 | 待测 | `mode=NAMED`、`env=LUNAR`、`overlay ready`，`overlays` 增长。检查 Genesis 缓存有无旧类或 `NoSuchMethodError` |
| CheatBreaker | 待测 | 待测 | 记录构建号，核对 `cb bridge installed` 和 `cb overlay ready (font=CB FontRenderer, custom ortho)`。`renders` 应增长，`overlays` 可为 0 |

## 四客户端冒烟与聊天命令手测

- [ ] 按 [Smoke Test](SMOKE_TEST.md) 对 Vanilla、Forge + OptiFine、Lunar 和 CheatBreaker 分别执行冷启动与热 attach；记录每端结果，并核对 agent 注入、tick/render 计数、bridge、overlay、HUD 与 ClickGUI。
- [ ] 在 Vanilla/OptiFine（OBF）和 Forge（SRG）进入单人世界，逐条手测 `.help`、`.modules`、`.toggle sprint`（连续两次确认反向切换）、`.lang zh_cn`、现存与不存在的 `.profile <name>`，再发送普通聊天文本。确认命令原文被拦截、普通聊天正常发送，并记录反馈可能由 VanillaBridge 发往服务器的现有限制。
- [ ] 不把 CB 或 Lunar 的聊天命令当作已支持功能：当前聊天 hook 仅注册 OBF/SRG 入口。

## HUD 与 ClickGUI 手测

- [ ] 进入世界，按右 Shift 打开 ClickGUI。核对 `hud drawn first time` 和 `clickgui drawn first time`，同时目视检查文字、位置和帧间稳定性。每端保留 HUD 和 ClickGUI 截图或短视频。
- [ ] 移动并转向，检查水印、坐标与朝向、已启用模块列表、按键与左右键 CPS。前三端再用有盔甲、药水效果和附近玩家的场景核对耐久、倒计时、准星目标、雷达及 `tracers` 方框和连线。
- [ ] CB 单独核对字体、缩放和鼠标点击位置。记录 `keys`、`health`、`hurt`、`fps` 绑定结果及雷达和 ESP 的实际表现。盔甲、药水、准星目标按 [桥接限制](COMPATIBILITY.md) 记录。
- [ ] 切换分类，搜索 `radar`，清空后检查分类列表恢复。悬停查看设置，左键开关模块、切换模式、拖动滑块，右键重置单项。
- [ ] 切换中英文，检查分类、模块和设置文案。用两个测试档案验证切换前自动保存、切回后设置恢复。绑定一个空闲键，确认界面打开时不会触发，关闭后每按一次只切换一次。
- [ ] 进入 HUD 编辑器，拖动控件后松开，确认 `~/.aac/hud.json` 已更新，重启后控件仍在新位置。用测试布局验证右键重置全部位置。
- [ ] 分别用右 Shift 和 Esc 关闭界面，确认鼠标和游戏输入恢复。离开世界、重新进入并正常退出，检查无残留绘制、卡死或崩溃。

## 中英文 i18n

- [ ] 核对简体中文和英文的键集合与数量，检查缺失键、重复键、空白译文和占位符不匹配。
- [ ] 确认新增或改名的模块、分类、设置、HUD 和 ClickGUI 文案均有对应译文。记录两种语言的键数量和测试结果。

## 文档与版本同步

- [ ] 按 99 个模块的发布基线，核对 README 中英文说明、注册表测试和四端启动日志中的模块数。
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
