# AAC 收尾实施计划（2026-12-30 起）

> 基线：`docs/STATUS.md`（约 80% 完成）。
> 范围：Minecraft 1.8.9（Vanilla / Forge+OptiFine / Lunar Client / CheatBreaker）热注入与 premain 注入、P0/P1 功能、正式性能基准、反检测深化。P2（1.7.10+、Badlion/Feather/Fabric、JMH 级基准、更深对抗）本轮不做。

## 已确认决策

1. **Lunar 以 Lunar Home 官方启动器为准**：实机回归与原生注入测试均走官方启动器启动的游戏 JVM（带 `-XX:+DisableAttachMechanism`）；离线脚本仅作快速诊断。
2. **CB 以官方启动器为准**：`CheatBreaker.exe` 启动 → 进入 1.8.9 → 原生热注入；`run_cb_1889.py` 仅作映射阶段快速冒烟，验收以官方启动器实机为准。
3. **反检测采用「静态审计 + 低风险修复」**：不接真实反作弊服务端，逐项标注「已验证 / 仅静态分析 / 接受风险」。
4. **3D 渲染全部制作**：Storage/Item ESP 3D、BedPlates、Trajectories、Hitboxes 全部进世界可见。

## 本机环境事实（已核对，2026-12-30）

- **Lunar Home**：`C:\Users\66ccff\AppData\Local\Programs\Lunar Client\Lunar Client.exe`（Launcher 3.8.13-ow）。
  - JRE：`C:\Users\66ccff\.lunarclient\jre\c4515e20...\zulu17.70.201-ca-jre17.0.21.1-win_x64\bin\javaw.exe`（Java 17.0.21.1）。
  - 配置 `~\.lunarclient\settings\launcher.json`：Lunar 1.8.9、branch master、profile `b8396065-74d2-4033-b3f9-406d54f062d2`、`allocatedMemory=12912`（12.6 GB）、`gameDirectory=C:\Users\66ccff\AppData\Roaming\.minecraft`。
  - **注意**：`launcher.json` 的 `gameDirectory` 字段与启动日志不一致；`~\.lunarclient\logs\launcher\main.log` 每次启动的 `[Launch] Directory` 均为 `D:\Minecraft\.minecraft`。**以实际启动日志为准**，游戏目录是 `D:\Minecraft\.minecraft`；测试前记录本次启动日志的目录。
  - 日志：`~\.lunarclient\logs\launcher\main.log`（`[Launch]` 参数、PID）、`gameipc.log`。
  - 风险：STATUS 记录 8–10 GB 可用内存时 12.6 GB 分配会 OOM；本机物理 32 GB，测试前确认可用内存或先在启动器调低内存并记录最终值。
- **CB 官方启动器**：`C:\Users\66ccff\AppData\Local\Programs\cheatbreaker\CheatBreaker.exe`。
  - `%APPDATA%\CheatBreaker\launcher\settings.json`：version 1.8.9、ram 4096、jre 25u36（`jres\26738921646a110b\bin\javaw.exe`）、jvm_args default、`game_dir=D:\Minecraft\.minecraft`。
  - patch：`%APPDATA%\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch`（2026-12-29 22:05 更新，即 2026.12.3 构建）。
  - 日志：`%APPDATA%\CheatBreaker\logs\`。
- **工具链**：Gradle `E:\personal\Temp\opencode\gradle-8.10.2\gradle-8.10.2\bin\gradle.bat`；`D:\jdk17`；`D:\mingw64\bin\g++.exe`；参考仓库 `E:\personal\Temp\opencode\refs`；CB 旧/新 patch 解包目录 `E:\personal\Temp\opencode\cb_patch`、`cb_patch_new`。

## 里程碑

| 里程碑 | 内容 | 预计 | 验收 | 状态 |
| --- | --- | --- | --- | --- |
| M0 准备 | 基线测试全绿、证据矩阵、环境确认 | 0.5 天 | 环境清单 | 完成（`check_all` PASS） |
| M1 CB 重映射 | 映射单一来源 + 校验工具 + 源码同步 + CB 文档 + 离线 `started=true` | 1–2 天 | `verify_cb_mapping.py` PASS；离线 `started=true` | 完成（静态 + 离线冒烟通过；官方启动器验收并入 M5） |
| M2 原生注入 | DLL + 注入器 + `native_inject.py` + `attach_agent.py --native` | 3–4 天 | 带 DisableAttachMechanism 的测试 JVM 注入成功 | 完成（最小 JVM + CB 离线进程已过；Lunar Home/CB 官方启动器待 M5） |
| M3 ESP Overlay | Item/Storage ESP Overlay 绘制 + 进世界实测 | 1–2 天 | 游戏中可见标签/方框 | 实现+单测完成；进世界未做 |
| M4 全部 3D 渲染 | Storage/Item 3D、BedPlates、Trajectories、Hitboxes | 2–3 天 | 四模块进世界可见且 GL 无残留 | 实现+单测完成；进世界 GL 未验证 |
| M5 实机回归 | CB 官方启动器 + Lunar Home（含原生注入）+ Vanilla/Forge | 2–3 天 | `VERIFICATION_LOG` 逐行记录 | 待做（需人工/桌面启动器交互与进世界） |
| M6 反检测审计 | 11 个反作弊项目对照 + 低风险修复 | 1–2 天 | 全部有状态标注 | 完成（静态；线程名中性化） |
| M7 收尾 | 基准/扫描复测、文档/STATUS/CHANGELOG/REFERENCES 同步 | 1 天 | `check_all` 全 PASS | 完成本轮文档同步与全量校验；基准为既有记录 |

---

## Phase 1 — CB 2026.12.3 全量重映射落地（P0）— 已完成离线部分

- 数据表：`mapping/1.8.9/cb_2026_12_3.tsv`（110 行：28 类 + 82 成员），格式 `role kind old_owner old_name old_desc new_owner new_name new_desc confidence note`。
- 双构建名表：`dev.aac.game.CbNames`（2026.11.0 + 2026.12.3），`CbBridge`/`OverlayRenderer` 按 Minecraft 类名选择；`HookPlan` 同时挂两套 CB hook；`CoreBridge`/`NameResolver` 识别两种 CB 类名。
- 校验工具：`tools/verify_cb_mapping.py`（表↔类文件、CbNames↔表、HookPlan 常量、Java 字面量覆盖），已接入 `tools/check_all.py`。
- 文档：`docs/CB_REMAP_2026_12_3.md`；`CB_FINDINGS`/`CB_UPDATE_GUIDE` 与其他 CB 文档增加 2026.12.3 指引。
- 实机冒烟：`run_cb_1889.py` + premain agent → `root started env=CHEATBREAKER`、`cb bridge installed` 全 true、`cb overlay ready`、`[AAC] started=true ticks=...` 递增（见 `VERIFICATION_LOG.md`）。
- 待办（并入 M5）：官方启动器启动 + 进世界功能手测（hotbar、护甲/Refill、HUD 控件、聊天、目标）。

## Phase 2 — 已运行游戏 JVM 原生热注入（P0，下一步）

**目标**：不改启动器参数，目标 JVM 带 `-XX:+DisableAttachMechanism`，玩家进世界后运行 AAC 注入器即可完成安装。

- `AacAgent` 已有 `nativeAttach(String[])` / `nativeTargets()` / `nativeTransform(owner, bytes)` 预留（日志 `native-inject`）。
- 新增 `tools/native_injector/`（C++ / MinGW g++ 或 Rust）：`Injector.exe` + `aac_inject.dll`；`OpenProcess` / `VirtualAllocEx` / `WriteProcessMemory` / `CreateRemoteThread(LoadLibraryW)`；DLL 内独立线程 → `JNI_GetCreatedJavaVMs` / `AttachCurrentThread` → JVMTI `GetEnv` → `AddCapabilities(can_retransform_classes)` → `SetEventCallbacks(ClassFileLoadHook)` → 通过正确类加载器加载 agent 并调用 `nativeAttach` → `nativeTargets` → `RetransformClasses`；回调调 `nativeTransform`。
- 关键风险：agent 类在 bootstrap 上的可见性、`aac.runtime` 发布先于 retransform、线程安全、重复注入幂等、目标 Java 17（Lunar）/ Java 25（CB）差异。
- 新增 `tools/native_inject.py`；`tools/attach_agent.py --native` 并在 `AttachNotSupportedException` 时自动回退；`run_lunar_1889.py` / `run_cb_1889.py` 加 `--native`。
- 测试：`-XX:+DisableAttachMechanism` 最小 Java 进程验证；Lunar Home 与 CB 官方启动器实机各一次。
- 文档：`docs/NATIVE_INJECTION.md`；同步 `SMOKE_TEST`、`LAUNCHER`、`TROUBLESHOOTING`、`KNOWN_ISSUES`、`VERIFICATION_LOG`。

## Phase 3 — 物品/方块实体 ESP Overlay 绘制（P0）
- `OverlayRenderer.drawEsp` 接入 `item_esp` / `storage_esp`：用 `itemTargets()` / `storageTargets()` 快照 + `CameraMath` / `EspModel` / `RenderCullingModel` 屏幕投影、视口裁剪、距离过滤、标签淡出、数量上限；按 `ItemEspModel` / `StorageEspModel` 着色与名称/数量显示。
- 补齐 `EspTarget` 所需字段与 core 纯模型测试；实机放箱子/熔炉/掉落物，开关对照。

## Phase 4 — 其余 3D 世界渲染（P0，全部制作）
- `HookPlan.worldRender1889` 的 `renderWorldPass` 入口接入世界通道绘制；用 `partialTicks` 与相机插值。
- Storage/Item ESP 3D AABB、BedPlates、Trajectories、Hitboxes 全部实现；GL 状态保存恢复、异常 tick 兜底；补模型与测试；实机逐项验证。

## Phase 5 — 进世界实机回归（P0/P1）
- **CB（官方启动器 + 原生注入）**：hotbar、护甲/Refill、盔甲/药水 HUD、准星目标、聊天输入/接收、`cbprobe`。
- **Lunar（Lunar Home 启动器 + 原生注入）**：13 个 HUD 控件、聊天命令、Xray/Chams/Block ESP/Search/Spawner、Item/Storage ESP、3D 渲染、NameProtect/Friends、AntiBot、Panic、AimAssist 平滑、AutoClicker 抖动、`-Daac.nolog`、Blink/FakeLag（私有服）、FPS 基线。
- **Vanilla/Forge**：补齐 1.8.9 Forge natives/game dir，现有脚本/CP 跑一次进世界回归。
- 按 `IN_WORLD_TEST_PLAN.md` 模板逐行填写；缺陷即时修复复跑。

## Phase 6 — 反检测静态审计（P1）
- 新增 `docs/ANTICHEAT_CHECKLIST.md`（或扩展 `ANTI_DETECTION_AUDIT.md`），对照 11 个项目：Grim、LightningGrim、Hawk、Nova、Medusa、Artemis、Acid、NoCheatPlus、AntiCheatAddition、Axiom、Vulhain；补 `REFERENCES.md` 条目与许可证说明。
- 检测向量：移动/旋转/预测；包时序/事件；客户端指纹（注入 DLL/线程名、JVMTI retransform 痕迹、bootstrap agent jar、字符串常量、剩余 `aac.*` 属性键、日志落地、`AAC-Stats` 线程名）。
- 只做低风险修复，每项标注「已验证/仅静态分析/接受风险」。

## Phase 7 — 基准与文档收尾（P1）
- 全量复测：gradle tests + `python tools/check_all.py`；复跑 `bench_core` / `scan_detection` / `verify_agent_jar`，更新 `BENCHMARKS` / `ANTI_DETECTION_AUDIT` / `VERIFICATION_LOG`。
- 文档对齐：`FEATURE_MATRIX` / `ROADMAP` / `WIRING_STATUS` / `KNOWN_ISSUES` / `CB_*` / `REFERENCES` / `STATUS` / `CHANGELOG` / `FAQ`；更新计数与 CB 2026.12.3 构建号。

## 测试前检查
1. Lunar Home 启动前确认可用内存（`allocatedMemory=12912 MB`，建议先在启动器调低到 4–6 GB 或确认可用内存）；记录 `main.log` 中本次 PID、JVM 参数、`[Launch] Directory`。
2. CB 官方启动器启动后从进程列表 / 启动器日志确认 1.8.9 游戏 JVM PID（不是 Electron 主进程）；确认 patch 为 2026-12-29 新构建。
3. 测试用单人世界/私有服、备份或清空 `~/.aac/logs`、`-Daac.cbprobe=true` 仅诊断轮开启。


## 2026-12-30 收尾批次二更新

- 原 13 项待接线模块已全部补齐入口（含 `hit_color` 既有 Chams 接线）；`WIRING_STATUS.md`、`KNOWN_ISSUES.md`、`FEATURE_MATRIX.md`、`STATUS.md`、`VERIFICATION_LOG.md`、`CHANGELOG.md` 已同步。
- CB 映射扩展至 174 行（57 类 / 117 成员），补齐聊天、Refill/InventoryManager、AntiBot、网络与方块/实体/世界渲染 Hook；Item/Storage/Projectiles/Scoreboard 与 CB CENSOR 已接入，仍待实机验证。
- UI：Injector 按 Astra 概念重构并经真实 GUI/CLI 验证；ClickGUI 采用 Astra 隔离目录重构版；`dist/AacInjector/` 已重新打包。
- 仍需人工完成 M5：CB 官方启动器、Lunar Home、Vanilla/Forge 实机进世界回归，以及 3D/ESP/Xray/Chams/相机/披风/水体/模糊/CB 联机时序实测。
