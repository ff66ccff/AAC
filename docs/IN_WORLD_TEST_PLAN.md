# 游戏内验证计划

本文是 Minecraft 1.8.9 的手测清单。清单描述待执行的验证方法，不代表这些项目已在游戏内通过。模块注册、设置可见、hook 命中或日志出现都不能单独证明游戏效果。结果统一记录为“通过 / 失败 / 未验证 / 未完成”，并附客户端构建、场景和本轮日志时间点。

## 适用范围与通用准备

目标客户端为 Vanilla、Forge、Lunar Client 和 CheatBreaker（CB）。使用可重置的单人世界或获准环境；先确认进入世界、玩家和 HUD 已就绪，AAC tick 持续增长。自动点击、攻击和聊天只在单人或明确获准的环境操作。每轮只对照本轮新追加的日志：默认位于 `~/.aac/logs/aac.log`、`~/.aac/logs/agent.log`；设置非空 `-Daac.home=...` 时改查该目录的 `logs`。启动输出可辅助确认 ticks（CB 另看 renders），不作为单个模块效果的证明。

## P0 手测

每项均需记录前置、操作、观察结果和失败排查；不要把源码路径或计划中的期望填写成实测通过。

| 项目 | 前置 | 操作 | 期望 | 失败排查 |
| --- | --- | --- | --- | --- |
| Block ESP / Search / Spawner Finder 的 2D 投影 | 1.8.9 已入世界；准备附近已加载且可确认的方块（建议单人测试区放置/定位矿石与刷怪笼），让目标在相机前方并处于各模块距离内。记录 `block_esp`、`search`、`spawner_finder` 的初始设置；Search 的 `list` 需匹配目标 ID。 | 三个模块分别单独启用，观察屏幕 Overlay；对照目标移动视角、靠近/远离，再关闭模块确认标记消失。逐项记下模式、距离、chance、目标 ID 和视角。 | OverlayRenderer 有方块候选扫描、距离/模块筛选与 2D 投影路径；满足条件且投影点在屏幕内时应按模式显示轮廓/填充/连线。Search 只标记 list 匹配项，Spawner Finder 只标记 spawner；关闭后不应绘制。此项验证屏幕空间标记，不代表世界 3D 方块绘制。尚未完成实机验证。 | 先确认目标确实已加载、ID 与 Search list 一致、距离/chance/模式允许绘制；核对 `aac.log` 中 `overlay ready`、`hud drawn first time`。若 HUD 正常但没有标记，分别记录“方块数据未采到”或“已采到但投影/屏幕裁剪无显示”，检查相机前方、视口和屏幕位置；不能仅凭开关状态判通过。 |
| Xray 白名单方块取消渲染 | 1.8.9 Vanilla、Forge 或 Lunar；准备一处可重置的矿洞/测试墙，能比较暴露与被完整包围的目标方块。CB 不在支持范围。 | Vanilla/Forge/Lunar 分别记录模块关闭时画面；打开 `xray`，保持默认 `show_all=false`，观察默认可见白名单方块与普通不透明方块；关闭模块或改回设置后观察地形恢复。若验证包围方块，再记录邻面剔除情况。 | 目标行为是取消白名单外方块的 `renderBlock` 原方法，使其不写入几何；白名单内方块仍可见，关闭后恢复正常渲染。CoreBridge 为非 CB 安装 `aac.blockCancel` 判定器，CB 跳过此回调。源码调用链不等于实测结果；此项尚未确认各客户端运行表现。 | 核对本端 `agent.log` 的 block hook `patched`/重转换和 `aac.log` 的 bridge 初始化；变更后可重进世界/触发区块重建。若无可观察过滤或回调证据，记录“未验证”，不要把 agent 入口 hook 当作取消生效。CB 直接记“未接线/不适用”；包围矿石仍缺面时另记邻面剔除因素。 |
| FPS / 渲染性能基线 | 固定客户端、分辨率、渲染距离、画质、世界位置、朝向和时间；关闭其他会改变画面的模块。准备可复现的静止观察点和至少一段固定时长（建议每轮 60 秒）。 | 记录模块关闭时 FPS 的起止值/区间及卡顿情况；同位置启用单个待测渲染模块后重复多轮；再关闭复测。记录每轮时长、平均/中位 FPS（若工具可得）、最低值和日志时间点。 | 只形成同条件的性能对比数据；不预设启用后提升或下降，也不以单次瞬时 FPS 判断。观察差异需重复出现才作为本轮结果，性能结论不替代画面功能验证。尚无本清单实测数据。 | 检查场景和画质是否一致、后台负载是否变化、FPS 是否受上限/垂直同步限制；确认 ticks 持续增长并记录异常日志。环境波动太大或无法重复时标“未验证”，附原始数值，不归因于模块。 |
| Panic 键一键关闭全部模块 | HUD/Overlay 正常运行；已启用数个易观察模块并确认 `panic` 自身启用且绑定键已设置；先记录启用列表。 | 在游戏正常画面按一次 Panic 绑定键；检查 ClickGUI/`.modules`（适用客户端）或各模块可见效果，再尝试一个原绑定模块，最后重新手动启用少量模块确认可恢复。 | OverlayRenderer 的 HUD 键轮询命中已启用的 Panic 绑定时调用 `disableAllModules()`，应一次关闭全部模块（包括 Panic），而不是仅切换 Panic 自身。操作后模块开关应全关。此项待实机验证。 | Panic 只在 OverlayRenderer 键轮询时触发：确认 HUD render hook 正常、游戏未被其他界面/输入状态阻断、绑定键可识别且无冲突。核对切换前后开关；若只有 HUD 未显示但键轮询未运行，先检查 overlay 初始化日志，不要据此判定 panic 逻辑失败。 |
| `-Daac.nolog` 禁止 AAC 日志 | 使用独立测试启动配置；记下日志目录并备份/移走旧文件或记录文件长度，避免把旧内容误认成本轮新写入。确认启动参数能传给目标 JVM。 | 启动时添加 `-Daac.nolog=true`，完成一次入世界冒烟；分别检查 `~/.aac/logs/aac.log` 与 `~/.aac/logs/agent.log`（或 `aac.home` 指定目录）是否新建/增长。随后移除该参数再启动一次作对照。 | 参数为字符串 `true`（忽略大小写）时，AAC logger 与 AgentLog 各自抑制写文件；两份日志都不应产生本轮新增内容。此项待验证，不把控制台/游戏启动输出混同为这两份文件。 | 两套 logger 独立读取 `System.getProperty("aac.nolog")`；确认参数传入的是游戏 JVM、值为 `true`，并检查 `aac.home` 是否改变目标路径。检查前记录文件基线；若任一日志增长，分别记下文件和时间，避免只凭一份文件得出结论。 |
| AimAssist `smooth_speed` / `max_step` 平滑 | VanillaBridge 可提供准星目标；在安全单人场景准备稳定、近距离、可见的静止目标，避免攻击操作。确认 `aim_assist` 可调设置，先记录基线；其范围为 `smooth_speed` 0.05–1.0（默认 0.5）、`max_step` 0.5–180°（默认 10°）。 | 设 `humanize=NONE`，对目标造成小角度偏差后启用 AimAssist，录制每 tick/短时间内视角变化；分别把 `smooth_speed` 调低/调高、把 `max_step` 调小/调大重复。另设 `humanize=HUMAN` 做对照并记录 RotationPath 表现。关闭模块复测。 | NONE 路径进入 `moveLinear`，并通过平滑 setter 使用 `smooth_speed` 与 `max_step` 控制每步响应/上限；HUMAN 路径按 `RotationPath` 采样，但采样目标也经平滑 setter。应是逐步转向而非一帧跳转，参数变化应可观察到步进差异；若目标不可用则无转向。源码预期，尚未实测。 | 确认目标提供器实际返回目标、在角度 `range` 内且反应延迟已过；CB 没有相同准星目标接线，不能据 CB 无转向判此项失败。检查是否选中 HUMANIZE=NONE、参数确有保存；若画面难分辨，记录“接线观察到、参数效果未验证”，不要用单次主观印象判通过。 |
| AutoClicker `jitter` / `jitter_mode` | 仅单人/获准环境，空旷安全位置；确认模块 `only_while_holding=true`（默认），并准备能观察点击次数的场景/计数方式。设置 `jitter` 默认 10%，范围 0–50%；`jitter_mode` 为 UNIFORM（默认）或 GAUSSIAN。 | 持续按住物理鼠标左键进行固定时长多轮计数；分别设 jitter=0、较高值，并切换 UNIFORM/GAUSSIAN，各轮只改一个变量。每轮停止后核对模块关闭时点击是否停止。 | 默认仅在按住攻击键时运行；VanillaBridge 的 `GameApi.attackKeyDown()` 读取 `keyBindAttack.pressed`；默认绑定下用物理鼠标左键持续按住来触发，不假设源码直接调用 `isMouseButtonDown(0)`。`jitter` 调整间隔扰动幅度，`jitter_mode` 选择均匀或截断高斯扰动。用固定时长多轮点击计数的离散/方差比较，不承诺某个 CPS 或仅凭肉眼区分分布。源码预期，尚未实测。 | 一定持续按住物理左键，不依赖改绑后的攻击键假设；确认 `only_while_holding`、模块开关、游戏在世界中且当前没有 GUI。记录设置和每轮计数；若点击不可观察，或各轮差异不足以识别参数路径，标“未验证”，不声称 jitter 生效。 |
| CheatBreaker 聊天命令与目标信息（best-effort） | CB 1.8.9；先确认 `agent.log` 本轮是否出现 `HookPlan.cheatbreakerChat1889` 对应目标类 patched。单人/获准环境。目标信息测试另需可稳定准星指向的实体。 | 先输入 `.help`，再发送普通聊天文本，观察本地命令反馈、普通聊天放行情况；记录是否有重复发送或发往服务器。单独把准星移到实体上，观察 `target_info` / 目标名称与生命值显示，再移开比较。 | CB 专用聊天 hook 已加入 Agent 计划，但 `CbBridge.chat` 为空，AAC 聊天反馈可能不可见；因此 `.help` 是否消费、普通聊天是否正常只能 best-effort 观察，不预设通过。CB 目标方法会读当前准星实体并尝试取名称/血量，但字段仍需游戏内核验；无目标时/字段读失败时可能为空或 -1。不得用 bridge 初始化代替结果。 | 无 patched 记录先标 hook 未确认；有 patched 但 `.help` 没反馈或行为含糊时记“未验证”，不要断言命令不可用或已成功。目标信息无内容时核实准星实体和 CB 当前构建字段；对字段绑定不确定或无法稳定复现的情况保留“best-effort/未验证”。 |
| 热 attach：`tools/attach_agent.py` | 目标客户端 JVM 已启动；准备与客户端匹配的 AAC agent JAR、目标 PID，以及该 JVM 对应的 Java/JDK（脚本需 `java` 和 `javac`，默认 Java 路径为 `D:\jdk17\bin\java.exe`）。记录启动前日志基线。 | 从仓库根目录运行：`python tools/attach_agent.py --pid <PID> --jar modules/aac-agent/build/libs/aac-agent.jar --java <匹配的JDK目录>/bin/java.exe`。脚本会按需编译 Attach helper 并执行 attach；之后进世界，检查 HUD/tick 和 `agent.log` patched/重转换记录。 | 工具执行成功且日志显示 hot-inject/目标 patched 后，再按对应模块项观察行为；attach 返回成功本身不证明游戏 hook 或功能已通过。记录实际 PID、JDK、JAR 和本轮日志。具体流程见 [Attach Agent 工具](../tools/attach_agent.py)。 | 非零退出时先核对进程 PID 存在、JAR 路径正确、目标 Java/JDK 与 `javac` 可用及版本匹配，再看 helper 输出和 `agent.log`。缺少 JDK、JAR/PID 错误或没有目标 patched 时标“未验证/失败（attach）”，不能跳过后续 hook 证据。 |

## 其他已接线项目的基本检查

以下项目仍需逐客户端记录开关前后现象；没有可用游戏数据时记“未验证”，不要用模块列表或 hook 日志替代画面证据。

| 项目 | 前置 | 操作 | 期望 | 失败排查 |
| --- | --- | --- | --- | --- |
| 13 个 HUD 控件及编辑器预览 | 已进世界；按控件准备坐标、药水、护甲、实体等数据。映射见 [HUD 控件与布局](HUD_WIDGETS.md)。 | 对应模块逐个开/关观察正常 HUD；关闭模块时进入 HUD 编辑器对照预览，再退出编辑器。 | 正常 HUD 按模块门控；编辑器为 13 个已知控件放行预览。无目标/数据时内容可能为空或占位；ESP 另按上面的 2D 投影项检查。 | 查 `overlay ready`、`hud drawn first time` 和 `cb overlay ready`（CB）；CB `overlays=0` 不是单独失败证据。分别排除数据缺失、模块关闭和渲染入口未运行。 |
| `tracers` / `player_esp` / `nametags` | 目标实体在 64 格内且位于相机前方；VanillaBridge 有附近玩家数据。 | 每次启用一个模块观察 2D 框、线或名称，再关闭比较。 | 走 Overlay 投影路径，不等同于世界 3D 模型效果；CB 实体列表内容需单独核实。 | 检查目标过滤、投影范围和数据源；无候选目标时记“未验证”。 |
| Vanilla/Forge 聊天命令 | OBF（Vanilla/OptiFine）或 SRG（Forge）1.8.9；单人/获准环境。 | 输入 `.help`、`.modules`、`.toggle sprint` 两次、`.lang zh_cn`，再发普通聊天。 | 已安装的 OBF/SRG 入口应拦截本地点号命令并放行普通聊天；检查 `aac.log` 命令反馈。反馈可能经游戏聊天接口发送。 | `agent.log` 先确认 OBF/SRG 聊天目标 patched；无 patched 时先标 hook 未确认。详见 [聊天命令 Hook](COMMAND_HOOKS.md)。 |

## 已知范围与统一记录

- Xray 白名单过滤入口见 [渲染 Hook 记录](RENDER_HOOKS.md)：CB 不安装 `aac.blockCancel`；其他客户端也要用本计划的运行时画面对照确认。
- CB 目标信息和聊天命令都只做 best-effort；命令回调有目标不代表 `CbBridge.chat` 已能显示反馈。参见 [CB 聊天 Hook 调查](CB_CHAT_HOOK.md) 与 [CB 桥接记录](CB_FINDINGS.md)，并以本轮实际构建日志为准。
- Lunar 当前未注册 NAMED 聊天目标；不要把 Vanilla/Forge 的命令预期套用到 Lunar。1.7.10 及其他版本不在本计划验证范围。
- 日志入口、tick 增长、HUD 初始化和 patched 行是诊断证据，不等于每个功能通过。没有满足前置、没有数据源或无法区分现象时，明确填“未验证”。

每个模块/项目、每个客户端各记一行；附版本/构建、前置、设置、操作时长、开关前后现象、结果、日志路径/时间点和失败排查结论。

| 客户端 | 项目 | 结果 | 备注 |
| --- | --- | --- | --- |
| Vanilla / Forge / Lunar / CB |  | 未验证 | 场景、前置、设置、观察及日志时间点 |
|  |  |  |  |

**报告行数：49 行。**
