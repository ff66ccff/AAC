# AAC 路线图

里程碑在达到对应验收条件后标记为完成。路线图用于说明项目方向，不代表日期或发行承诺。

## M0 — 工程基础（✅ 已完成）

- 已建立多模块 Gradle 工程，统一构建约定，明确平台接入、功能模块、GUI/HUD、配置和本地化的职责边界。
- [CI 工作流](../.github/workflows/ci.yml) 在推送和拉取请求时运行。它先在 Ubuntu 上配置 Temurin JDK 21 和 Gradle，执行 `./gradlew build`，再配置 Python 3.13，执行 `python tools/check_all.py`。
- [Python 校验脚本](../tools/README.md)依次检查配置档案（`verify_profiles.py`）、本地化（`check_i18n.py`）、Markdown 相对链接（`check_links.py`）和文档中的总数（`check_docs.py`），最后对 Java 源码做静态检查，核对模块 ID、注册顺序和类别。

**验收范围**涵盖工程结构、本地构建入口和 CI 流程。Gradle 测试由构建步骤执行，`check_all.py` 默认跳过自身的 Gradle 测试步骤。

## M1 — Minecraft 1.8.9 注入（✅ 四种客户端已实测）

[历史实测记录](VERIFICATION_LOG.md#四客户端注入实测历史)覆盖 Vanilla、Forge + OptiFine 组合、Lunar Client（Genesis）和 CheatBreaker（CB，构建 2026.11.0）。四种环境均已完成 `premain` 冷启动和热 attach 注入链路实测；HUD 和 ClickGUI 的验收按客户端记录分别核对。CB 另有[热 attach 实测记录](VERIFICATION_LOG.md#热-attach-实测cheatbreaker-189)：在未带 `-javaagent` 的进程上重新转换 2 个已加载类，核心、桥接和 overlay 初始化成功，`ticks` 与 `renders` 持续增长；该记录不等同于进世界后的 HUD、ClickGUI 或 3D 实际绘制。

[2026-12-29 17:58 的复测](VERIFICATION_LOG.md#2026-12-29-1758-cheatbreaker-与-lunar-client-实测记录)仅确认了 CB 和 Lunar 的注入、游戏桥接、tick 回调和渲染初始化。此次记录未验证 HUD、ClickGUI 或 3D 世界的实际绘制效果。CB 日志中的 `keys=true/true` 仅表示已找到攻击键和前进键字段，逐键按下和释放的验证方法见 [CB 按键桥接文档](CB_KEYBINDING.md)。

## M2 — 核心模块、界面、配置档案与本地化（基础实现已完成，模块功能待逐项验证）

- [Modules.java](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 中的 `Modules.createAll()` 创建 99 个模块，`Modules.ids()` 列出 99 个唯一 ID。各模块的实现和游戏桥接进度见[功能矩阵](FEATURE_MATRIX.md)和[接线状态](WIRING_STATUS.md)。
- ClickGUI 支持分类浏览、搜索、启停模块、调整和重置设置、绑定快捷键，以及切换语言和配置档案。
- HUD 提供 13 个可拖动控件，包括 Clock、Compass、ReachDisplay、DuelInfo 和 Friends。编辑器支持拖动和重置布局，布局保存在 `hud.json`。
- 配置档案可保存和加载模块开关、设置与按键绑定。切换档案前会自动保存当前档案。
- [en_us.json](../modules/aac-core/src/main/resources/assets/aac/lang/en_us.json) 和 [zh_cn.json](../modules/aac-core/src/main/resources/assets/aac/lang/zh_cn.json) 各有 441 个顶层键，键名完全一致。99 个模块的 198 个名称和说明键、源码中声明的 136 个设置键均无缺失。

[本地校验记录](VERIFICATION_LOG.md#自动化校验)显示，5 个预设档案、本地化和文档数字校验均通过。模块注册和静态校验无法确认各模块在游戏中的表现，仍需按客户端逐项验证。

## M3 — 渲染、HUD 与客户端桥接（进行中）

[2026-12-29 17:58 的复测](VERIFICATION_LOG.md#2026-12-29-1758-cheatbreaker-与-lunar-client-实测记录)记录了 CB 的 674 次 `clientRender` 回调和 Lunar 的 666 次 `guiRender` 回调。这些计数只能确认收到回调，无法确认 HUD、ClickGUI 或 3D 世界是否实际绘制。核对 HUD 和 ClickGUI 首次绘制时，需对照[首帧日志](VERIFICATION_LOG.md#日志位置与核对方法)和游戏画面。

| 项目 | 当前进展 | 待完成或验证的部分 |
| --- | --- | --- |
| [HUD 控件](HUD_WIDGETS.md) | 13 个控件随模块开关显示或隐藏。编辑器可预览已关闭模块的控件。CB 已接入[盔甲耐久和药水效果](CB_ARMOR_POTIONS.md#运行时实测补充已接入-cbbridge)。 | 逐项核对游戏中的显示内容、开关效果和编辑器预览。 |
| [世界渲染](RENDER_HOOKS.md) | Vanilla/Forge 1.8.9 已有方块/实体入口；方块位置（`BlockPos`）通知和独立 `renderBlockCancel` agent 协议已接入。OverlayRenderer 有 Block ESP、Search 和 Spawner Finder 的二维屏幕投影路径，实体 ESP/Tracers 有二维投影框和追踪线。Chams 的 agent 侧已有 `renderEntity` / `renderEntityReturn`。 | VanillaBridge 目前采集方块/实体记录，但世界渲染缓存尚未由世界效果消费；Xray 的 `renderBlockCancel` 还缺游戏侧区块重建和关闭后的地形恢复，Chams 还缺着色与渲染状态恢复。3D 世界渲染尚未完整替代 2D 标记，进入世界后的实际效果仍待实测。 |
| [网络包 Hook](NETWORK_HOOKS.md) | Agent 已提供 `packetSend` / `packetReceive` 同步通知；出站是单参数 `sendPacket(Packet)`，入站是聊天包 `handleChat(S02PacketChat)`。 | 尚未接入取消、缓存、替换、重发或实际延迟；`blink` / `fake_lag` 仍只计算决策值，CB 和 Lunar 也未完成网络包实机验证。 |
| [CB 实体列表](CB_WORLD_ENTITIES.md) | `CbBridge.ensureWorld()` 已绑定实体列表字段；ESP 读取实体坐标、名称并估算距离。 | 需在附近有实体时核对列表内容和坐标；实体尺寸和生命值仍使用固定回退值。 |
| [CB 准星目标](CB_TARGET_FIELDS.md) | 已实现 best-effort 目标绑定/读取，含精确字段绑定、反射候选扫描及纯 Java 单元测试。 | 实际准星字段、命中类型及空气/方块/实体切换尚未在 CB 世界中验证；目标名称、生命、距离和离开世界后的清理仍需实测。 |
| [聊天命令](COMMAND_HOOKS.md) | Vanilla/OptiFine、Forge 和 CB 1.8.9 的聊天发送入口均已有 hook 插桩；CB 命令回调可进入本地处理器。 | CB 的 `chat()` 仍为空，反馈/通知无法实际发送；命令拦截与普通聊天放行均未在 CB 游戏内端到端验证。插桩记录不等于功能实测。 |
| [客户端回归](CLIENT_REGRESSION.md) | [Forge](../tools/regression/forge-1.8.9.ps1) 和 [Lunar](../tools/regression/lunar-1.8.9.ps1) 有注入、桥接、tick 和渲染初始化检查脚本。 | 尚缺进世界后的回归实测；也需运行脚本并留存完整结果，核实模块关闭和切换世界后的绘制状态。 |

### P0/P1 进展

| 项目 | 当前进展 | 剩余工作或边界 |
| --- | --- | --- |
| P0 聊天命令 hook | Vanilla/Forge/CB 的 1.8.9 发送入口已接入；最新 CB JAR 日志确认聊天目标已插桩。 | CB `chat()` 为空，命令反馈没有游戏侧输出；CB 命令拦截和普通聊天放行仍需端到端实测。Vanilla 反馈可能发送到服务器；没有通用聊天或名字保护证据。 |
| P1 Panic | 已有 panic 触发路径，可关闭已启用模块并保存配置。 | 不会撤销注入 hook，也未证明聊天及所有回调都停止。 |
| P1 平滑与抖动 | AimAssist 已有平滑旋转路径；AutoClicker 已实现可配置间隔抖动。 | 仍需按客户端验证实际效果；这些实现不代表不可检测或能规避服务端判定。 |
| P1 反检测扫描、审计与日志控制 | [反检测审计](ANTI_DETECTION_AUDIT.md)、[参考项目审计与许可记录](REFERENCES.md)、[反检测技术核对](refs/ANTI_DETECTION_TECHNIQUES.md)、[DarkClient 与 OpenCommunity 对照](refs/DARK_OPENCOMMUNITY.md)和[Ripterms/Mujina 对照](refs/RIPTERMS_MUJINA.md)已存在；`tools/scan_detection.py` 可扫描 agent JAR，`--source` 可附加扫描源码；`aac.nolog=true` 可关闭 agent/core 文件日志。 | 普通扫描是报告模式，`--strict` 会因明文 `aac.*` 属性键按设计返回失败；扫描不证明不存在其他可检测面。周期统计仍写 stdout，尚无覆盖全部输出的静默模式；最终发布 JAR 审计仍需执行。 |
| P1 基准 | [核心微基准](BENCHMARKS.md)已有脚本及 2026-12-29 两次采样记录，覆盖模块 tick、HUD 格式化和 ESP 方框投影。 | 单 JVM 单轮简易微基准，不是游戏内帧时间或完整客户端性能结论；需固定环境并多次独立采样。 |

**验收条件**包括逐项验证上述功能，在 Vanilla、Forge 和 Lunar 1.8.9 中核对世界 hook 匹配，并确认关闭模块或切换世界后没有绘制残留。仍未完成：Xray 游戏侧取消判定与区块重建接线、Chams 3D 着色、blink/fake_lag 的实际网络包取消/缓存/延迟接线、CB 目标进世界实测、各客户端进世界回归，以及 M4/M5 的客户端和版本扩展。CB 聊天端到端验证及其余模块接线也仍待完成。客户端和版本范围见[已知问题](KNOWN_ISSUES.md)。

## M4 — 更多客户端与加载器（规划中，未实测）

计划适配 Badlion Client 和 Feather Client，验证 Fabric，并扩展 Forge 的版本覆盖；CB 1.7.10、其他 Minecraft 版本以及 Lunar 新版尚未验证。上述新增组合均未实测。验收时按客户端、加载器和游戏版本记录启动、界面、档案及代表性模块的测试结果。

## M5 — Minecraft 版本扩展（规划中，未实测）

计划逐步覆盖 1.7.10 至 26.x，目前仅实测过 1.8.9；CB 1.7.10 和其他未记录的版本组合不视为已支持。后续将逐版适配共用模块和界面，验证启动与代表性功能，并记录兼容性限制。

## M6 — 检测韧性与性能

- 持续改善已支持环境中的兼容性、运行稳定性和性能。
- 对启动、渲染和模块更新负载进行分析，并处理已测得的瓶颈。
- [核心微基准](BENCHMARKS.md)已实现并记录一次采样；它覆盖模块 tick、HUD 格式化和 ESP 方框投影，不替代游戏内帧时间测量。
- [2026-12-29 实测记录](VERIFICATION_LOG.md)中，Lunar 和 CB 的 `avgTickMs` 在当天较早的采样中分别为 60.46 ms 和 52.66 ms，在 17:58 复测时分别为 56.28 ms 和 53.43 ms。该指标反映相邻 tick 回调的平均间隔，无法据此推算 AAC 的执行耗时。帧时间和模块开销仍需按[性能测量方法](PERFORMANCE.md)在相同场景下对比。

**验收：** 已支持目标的兼容性矩阵有记录并通过；没有已知的严重重复性帧时间或启动回归；矩阵中发现的问题均有修复或明确限制。
