# AAC 路线图

里程碑在达到对应验收条件后标记为完成。路线图用于说明项目方向，不代表日期或发行承诺。

## M0 — 工程基础（✅ 已完成）

- 已建立多模块 Gradle 工程，统一构建约定，明确平台接入、功能模块、GUI/HUD、配置和本地化的职责边界。
- [CI 工作流](../.github/workflows/ci.yml) 在推送和拉取请求时运行。它先在 Ubuntu 上配置 Temurin JDK 21 和 Gradle，执行 `./gradlew build`，再配置 Python 3.13，执行 `python tools/check_all.py`。
- [汇总校验](../tools/check_all.py)检查 Python 语法和工具测试、预设档案、CB 映射、本地化、Markdown 链接、文档总数和 Java 注册表。有 agent JAR 时还会生成扫描报告并校验 JAR。缺少新旧补丁之一时，CB 校验保留源码检查，跳过类文件比对。

**验收范围**涵盖工程结构、本地构建入口和 CI 流程。Gradle 测试由构建步骤执行，`check_all.py` 默认跳过自身的 Gradle 测试步骤。

## M1 — Minecraft 1.8.9 注入（已有历史与离线记录，官方启动器待回归）

Vanilla（官方）与 Forge + OptiFine 组合的 `premain` 和热 attach 均沿用 [README](../README.md#当前状态) 的[历史记录](VERIFICATION_LOG.md#四客户端注入实测历史)，未记录测试日期。CB 2026.11.0 与 Lunar Genesis 离线脚本进程在 2026-12-29 均有冷启动和 JDK 热 attach 通过记录。下表为当天两次热 attach 的记录，时间为 UTC+8。

| 客户端 | 时间与进程 | 日志与回调采样 |
| --- | --- | --- |
| [CheatBreaker 2026.11.0](VERIFICATION_LOG.md#热-attach-实测cheatbreaker-189) | 20:15–20:16，PID 73844 | `retransformed 2 class(es)`，`cb overlay ready`，`ticks` 92 → 289，`renders` 435 → 1335 |
| [Lunar Client（Genesis）](VERIFICATION_LOG.md#热-attach-实测lunar-client-189) | 20:31–20:32，PID 20080 | `retransformed 8 class(es)`，`overlay ready`（NAMED），`ticks` 97 → 297，`overlays` 1147 → 3607，`renders=0` |

两次 attach 均返回 0，日志均有 `AAC agent installed (hot-inject)`，核心和桥接初始化成功。以上记录仅覆盖当时的构建和启动方式。

- **CB 2026.12.3**　[重映射](CB_REMAP_2026_12_3.md)已完成。`CbNames` 保留两套名表，[映射校验](../tools/verify_cb_mapping.py)已核对 [110 条映射](../mapping/1.8.9/cb_2026_12_3.tsv)（28 个类、82 个成员）。离线脚本冷启动记录确认了桥接、Overlay 初始化和持续增长的 `ticks`、`renders`。
- **[原生热注入](NATIVE_INJECTION.md)**　JVMTI 路径已在最小 Java 17 JVM 和 CB 2026.12.3 离线脚本启动的 Java 25 进程验证。后者在进入单人世界后注入，仅核对了注入与运行日志。Lunar 离线脚本修复后的[冷启动复测](VERIFICATION_LOG.md)已到达菜单，未进世界，未验证 Lunar Home 原生注入。
- **待回归**　按[收尾计划](PLAN.md)用 Lunar Home 和 CB 官方启动器分别验证游戏进程，另用当前代码复测 Vanilla 与 Forge + OptiFine。画面和操作归入下方 M3。

## M2 — 核心模块、界面、配置档案与本地化（基础实现已完成，模块功能待逐项验证）

- [Modules.java](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 中的 `Modules.createAll()` 创建 99 个模块，`Modules.ids()` 列出 99 个唯一 ID。各模块的实现和游戏桥接进度见[功能矩阵](FEATURE_MATRIX.md)和[接线状态](WIRING_STATUS.md)。
- ClickGUI 支持分类浏览、搜索、启停模块、调整和重置设置、绑定快捷键，以及切换语言和配置档案。
- HUD 提供 13 个可拖动控件，包括 Clock、Compass、ReachDisplay、DuelInfo 和 Friends。编辑器支持拖动和重置布局，布局保存在 `hud.json`。
- 配置档案可保存和加载模块开关、设置与按键绑定。切换档案前会自动保存当前档案。
- [en_us.json](../modules/aac-core/src/main/resources/assets/aac/lang/en_us.json) 和 [zh_cn.json](../modules/aac-core/src/main/resources/assets/aac/lang/zh_cn.json) 各有 740 个顶层键，键名完全一致。99 个模块的 198 个名称和说明键、源码中声明的 435 个设置键均无缺失。

[本地校验记录](VERIFICATION_LOG.md#自动化校验)显示，5 个预设档案、本地化和文档数字校验均通过。模块注册和静态校验无法确认各模块在游戏中的表现，仍需按客户端逐项验证。

## M3 — 渲染、HUD 与客户端桥接（进行中）

CB 的 `renders` 统计 `clientRender` 回调，Lunar 的 `overlays` 统计 `guiRender` 回调。验收 HUD 与 ClickGUI 时仍需核对[首帧日志](VERIFICATION_LOG.md#日志位置与核对方法)和游戏画面。CB 的 `keys=true/true` 只确认找到攻击键和前进键字段，逐键验证见[按键桥接文档](CB_KEYBINDING.md)。

| 项目 | 当前进展 | 待完成或验证的部分 |
| --- | --- | --- |
| [HUD 控件](HUD_WIDGETS.md) | 13 个控件随模块开关显示或隐藏。编辑器可预览已关闭模块的控件。CB 已接入[盔甲耐久和药水效果](CB_ARMOR_POTIONS.md#运行时实测补充已接入-cbbridge)。 | 逐项核对游戏中的显示内容、开关效果和编辑器预览。 |
| [Xray](RENDER_HOOKS.md) | Vanilla、Forge、Lunar 的 `renderBlockCancel` 已通过 `CoreBridge` 接入游戏侧白名单判定。 | 补齐开关或设置变化后的区块重建，实测被包围矿石的显示和关闭后的地形恢复。 |
| [Chams](../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java) | `VanillaBridge` 在 `renderEntity` 时着色，在 `renderEntityReturn` 时恢复颜色、纹理开关和多边形模式。 | 进世界检查后续实体及 HUD 是否受影响。异常退出不会触发返回通知，后续清理可能延迟。 |
| 2D 标记与 AntiBot | Block ESP、Search、Spawner Finder 和 Bed Plates 使用方块记录投影。Bed Plates 绘制床标签。AntiBot 过滤 `VanillaBridge.espTargets()` 的玩家列表。 | 检查筛选结果、标记位置及视角移动时的跟随效果。 |
| Item / Storage ESP | `OverlayRenderer.itemStorageMarkers` 已实现物品、容器的 2D 框、标签和可选连线，采集、过滤与投影有单测记录。 | 进世界核对物品和容器标记，检查与 3D 框的位置是否一致。 |
| [3D 世界渲染](RENDER_HOOKS.md) | Vanilla、Forge、Lunar 的 `renderWorldPass` 已接入 `worldRender`。`WorldGl` 绘制 Item/Storage ESP 和 Hitboxes 包围框、Trajectories 折线或采样点。Hook 目标已有单测。 | 实测各端映射命中、坐标偏移、深度关系、轨迹条件和 GL 状态恢复。 |
| [网络包 Hook](NETWORK_HOOKS.md) | 单参数 `sendPacket` 先通知 `packetSend`，再调用 `packetCancel`。Blink 和 FakeLag 共用最多容纳 512 个包的队列，入队成功才取消原发送，到期后按队列顺序重发。`packetReceive` 仅覆盖 `handleChat`。 | 联机核对映射、发送时序、断线与重连。Lunar 的 NAMED 候选仍需确认实际命中。 |
| CB 网络与世界渲染 | 已接入聊天输出/发送、通用网络包、方块/实体/`worldRender` Hook、AntiBot 过滤，以及 174 行映射支持的 Item/Storage/Projectiles/Scoreboard 数据源。 | 实机进世界的画面、GL 状态、网络时序与 CENSOR 显示仍待手测。 |
| [CB 实体列表](CB_WORLD_ENTITIES.md) | `CbBridge.ensureWorld()` 按构建查找实体列表字段；ESP 读取实体坐标、名称并估算距离。 | 需在附近有实体时核对列表内容和坐标；实体尺寸和生命值仍使用固定回退值。 |
| [CB 准星目标](CB_TARGET_FIELDS.md) | 已实现准星目标读取，优先绑定指定字段，失败时扫描候选字段。已有纯 Java 单元测试。 | 实际准星字段、命中类型及空气/方块/实体切换尚未在 CB 世界中验证；目标名称、生命、距离和离开世界后的清理仍需实测。 |
| [聊天命令](COMMAND_HOOKS.md) | Vanilla/OptiFine、Forge 和 CB 已接入聊天发送入口；CB `chat()`/`sendChat()` 已实现，ChatSpammer/chatReceive 已接入。 | 仍需验证命令拦截、反馈和普通聊天放行。Lunar 暂无对应入口。 |
| [客户端回归](CLIENT_REGRESSION.md) | [Forge](../tools/regression/forge-1.8.9.ps1) 和 [Lunar](../tools/regression/lunar-1.8.9.ps1) 有注入、桥接、tick 和渲染初始化检查脚本。 | 尚缺进世界后的回归实测；也需运行脚本并留存完整结果，核实模块关闭和切换世界后的绘制状态。 |

**M3 验收**按[游戏内验证计划](IN_WORLD_TEST_PLAN.md)逐端记录实际画面与操作结果，检查关闭模块或切换世界后是否有绘制残留。CB 还需手测按键、盔甲和药水 HUD、目标信息、聊天、快捷栏与换甲动作。[CB 接线表](CB_WIRING_PLAN.md)列出了逐项边界，Refill 在 CB 仍缺补货逻辑。具体限制见[已知问题](KNOWN_ISSUES.md)。

## M4 — 更多客户端与加载器（规划中，未实测）

计划适配 Badlion Client 和 Feather Client，验证 Fabric，并扩展 Forge 的版本覆盖；CB 1.7.10、其他 Minecraft 版本以及 Lunar 新版尚未验证。上述新增组合均未实测。验收时按客户端、加载器和游戏版本记录启动、界面、档案及代表性模块的测试结果。

## M5 — Minecraft 版本扩展（规划中，未实测）

计划逐步覆盖 1.7.10 至 26.x，目前仅实测过 1.8.9；CB 1.7.10 和其他未记录的版本组合不视为已支持。后续将逐版适配共用模块和界面，验证启动与代表性功能，并记录兼容性限制。

## M6 — 检测韧性与性能

- Panic 已能关闭已启用模块并保存配置，已安装的 hook 仍会保留。AimAssist 已接入转向平滑，AutoClicker 已接入点击间隔抖动，各端实际表现待验证。
- [参考项目审计](REFERENCES.md)记录五个仓库的设计和许可边界。专题包括 [RiptermsGhost 与 Mujina 系列](refs/RIPTERMS_MUJINA.md)、[DarkClient 与 OpenCommunity](refs/DARK_OPENCOMMUNITY.md)和[反检测技术核对](refs/ANTI_DETECTION_TECHNIQUES.md)。
- [反作弊对照清单](ANTICHEAT_CHECKLIST.md)已完成静态审计，统计线程名已改为 `Common-Cleaner`。[扫描报告](ANTI_DETECTION_AUDIT.md#7-agent-jar-扫描结果2026-12-29)记录的 7 条属性键命中来自配置和诊断项，严格扫描返回 1。`check_all.py` 只运行报告模式。以上结果不能证明任何反作弊环境下的实际表现。
- [核心微基准](BENCHMARKS.md)的 2026-12-30（UTC+8）复测中，全模块 tick、HUD 格式化、ESP 投影分别为 617.83、3219.84、485.44 ns/op。此前有过模块 tick 回归警告，仍需在固定环境多次采样。

- [2026-12-29 实测记录](VERIFICATION_LOG.md)中，Lunar 和 CB 的 `avgTickMs` 在当天较早的采样中分别为 60.46 ms 和 52.66 ms，在 17:58 复测时分别为 56.28 ms 和 53.43 ms。该指标反映相邻 tick 回调的平均间隔，无法据此推算 AAC 的执行耗时。帧时间和模块开销仍需按[性能测量方法](PERFORMANCE.md)在相同场景下对比。

**验收条件**包括逐项核对兼容性矩阵，排查可重复的帧时间和启动性能回归，为发现的问题提供修复或明确记录限制。


## 2026-12-30 收尾状态补充

- 99 个注册模块均已具备游戏入口；原 13 项待接线已清零，逐项限制见[接线状态](WIRING_STATUS.md)。
- CB 2026.12.3 映射扩至 174 行并补齐聊天、背包动作、AntiBot、网络与方块/实体/世界渲染 Hook；Item/Storage/Projectiles/Scoreboard 与 CB CENSOR 已接入，仍待实机验证。
- Injector 与 ClickGUI 已完成重构与校验；尚待 M5 官方启动器/进世界回归及实机画面手测。
