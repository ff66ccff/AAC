# AAC 反作弊对照审计清单（静态审计 + 低风险修复）

> 日期：2026-12-30。范围：11 个公开反作弊项目（仅做源码/文档级静态对照，不连接任何线上反作弊服，不对对抗效果作验证承诺）。
> 状态标注：**已缓解**（当前源码有对应处理，需实机/脚本验证）、**仅静态分析**（只完成审计）、**接受风险**（保留并记录）、**未覆盖**（本轮不做）。

## 参考项目与可读出的检测向量

| 项目 | 可读出的主要检测向量（用于对照） | 许可证/复用边界 |
| --- | --- | --- |
| GrimAnticheat/Grim | 移动预测（prediction/setback/timer）、旋转与发包时序、reach 与碰撞、速度/飞行 | 仅作思路对照，不复制源码 |
| Axionize/LightningGrim | 基于异步预测的移动/战斗校验、延迟补偿 | 同上 |
| HawkAnticheat/Hawk | 客户端环境与进程/注入痕迹、模组列表、数据包频率 | 同上 |
| GladUrBad/Nova | 包时序与事件顺序（combat/inventory）、异常点击 | 同上 |
| infinitesm/Medusa | 作弊行为启发式（aim/autoclicker/velocity） | 同上 |
| artemisac/artemis-minecraft-anticheat | 聊天/命令与包结构校验 | 同上 |
| Beaness/Acid | 客户端类/字段/线程扫描、环境指纹 | 同上 |
| Updated-NoCheatPlus/NoCheatPlus | 经典移动/战斗/背包（inventory move）校验 | 同上 |
| Photon-GitHub/AntiCheatAddition | 背包动作/时序（inventory 包顺序、槽位点击） | 同上 |
| dw1e/Axiom | 旋转/交互与反混淆类校验 | 同上 |
| Eimer-Archive/Vulhain-Anticheat | prediction 引擎、setback 与回弹检测 | 同上 |

> 以上仓库均为第三方参考，**本轮未复制其源码**；若后续复用需逐个核对 LICENSE（GPL/AGPL 项目须隔离）。

## AAC 检测向量对照与状态

| 类别 | 检测向量 | AAC 当前行为/位置 | 状态 |
| --- | --- | --- | --- |
| 旋转/瞄准 | 每 tick 转向步长、反应时间、抖动分布、`max_step` 是否被绕过 | AimAssist `smooth_speed`/`max_step`、AimSmoothing/HumanProfile 模型、AutoClicker `jitter`/`jitter_mode`（`docs/ANTI_DETECTION.md`） | 已缓解（模型 + 单测；实机对照未做） |
| 点击时序 | CPS 间隔分布、松键后是否继续点击 | AutoClicker `only_while_holding`、抖动/截断高斯；tick 量化限制已记录 | 已缓解（tick 级粒度） |
| Reach/交互 | 实际命中距离 vs 准星目标距离 | `ReachDisplay` 数据源仍缺游戏侧供数；`AimAssist` 不改命中距离 | 未覆盖（见 KNOWN_ISSUES） |
| 包时序/战斗 | 取消/延迟重发造成包顺序异常、双发/重复包 | Blink/FakeLag 共用 512 队列、FIFO、切连接/世界清空、到期 tick 重发；`packetSend` 通知先于 cancel | 已缓解（单测 + 模拟；进世界服务端证据未做） |
| 背包动作 | `windowClick` 频率与顺序 | CB `manageInventory` 每 tick 至多一次 mode 1，仅自身容器；Vanilla 背包动作可用 | 已缓解（CB 部分待 `cbprobe` 实机） |
| 聊天/命令 | 本地命令是否发包、入站过滤 | `aac.chat` Function 本地消费；ChatFilter `HIDE`/`CENSOR` 边界 | 已缓解（CB 已支持 CENSOR；Vanilla 仅 HIDE） |
| 类/环境指纹 | 额外类、Agent/Instrumentation/manifest、`aac.*` 属性、日志文件、线程名 | 内联分发只用 JDK 类；属性键 7 条保留（`scan_detection.py` 报告 7）；`-Daac.nolog=true` 静默两套日志；`StatsThread` 线程名已由 `AAC-Stats` 改为 `Common-Cleaner`（本轮） | 已缓解 + 接受风险（7 条配置键） |
| 注入痕迹 | bootstrap 追加告警、DLL 模块、JVMTI retransform、`aac_inject.log`、`aac_inject.cfg` | 原生注入必需代价：JVM 会打印 `Sharing is only supported for boot loader classes...`；`aac_inject.dll`/`Injector.exe` 常驻、构建目录日志与配置；Attach/premain 路径同样可被类扫描发现 | 接受风险（记录于 `NATIVE_INJECTION.md` §关键实现细节 6） |
| 进程/外部 | 外部注入器进程、命令行 | `native_inject.py` / `Injector.exe` 为独立进程，运行后退出 | 接受风险 |
| 日志/统计 | 控制台 `[AAC] started=...` 周期输出 | StatsThread 默认每 5 秒 stdout 输出（`[AAC]`）；`-Daac.nolog` 仅静默文件日志，不静默 stdout | 接受风险（已记录；实机可关闭/去掉打印需权衡调试） |

## 本轮已落地的低风险修复

1. **线程名中性化**：`StatsThread` 与 `AacAgent.startStatsThread` 的线程名由 `AAC-Stats` 改为 JDK 常见名 `Common-Cleaner`（`StatsThread.java`、`AacAgent.java`），并把 `docs/ANTI_DETECTION.md`/`ANTI_DETECTION_AUDIT.md` 的说明同步。
2. **资源加载兜底**：`Resources.open` 从 bootstrapped agent JAR 的 CodeSource/注册路径读取映射与语言文件，不新增属性键（`scan_detection` 仍为 7 条）。
3. **原生注入只对 `nativeTargets()` 的 owner 调用 Java**，避免无关类进入 Java 回调与额外类加载（见 `NATIVE_INJECTION.md`）。

## 仍需实机/脚本验证的项

- `scan_detection.py --strict` 对 7 条属性键的输出（预期 exit 1，`--json` 列出 7 条）。
- `bench_core.py` 复测（待 Phase 7）。
- Grim/Vulhain 风格的旋转预测与包时序：没有本地服务端环境，保持“仅静态分析”，不做通过声明。
- 官方启动器（Lunar Home / CB 官方）实机进程的注入痕迹与反作弊表现：待 Phase 5。

## 参考与边界

- 许可证与来源记录见 `docs/REFERENCES.md`（本轮追加 11 个反作弊参考项目）。
- 本清单不修改任何外部反作弊项目，也不对第三方项目的行为作保证。
