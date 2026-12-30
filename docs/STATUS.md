# AAC 项目状态与收尾清单

> 快照时间：2026-12-29（晚间收工快照）
> 快照提交：`aad96fd`（WIP snapshot before pause）
> 目标范围：Minecraft 1.8.9（Vanilla / Forge+OptiFine / Lunar Client / CheatBreaker）热注入与 premain 注入、P0/P1 功能、正式性能基准、反检测深化。不包含 P2 的 1.7.10+ 及其他客户端适配。

## 2026-12-30 进度更新（收尾批次三：模块参数对齐 RavenXD / LiquidBounce + Injector 精修 + CB 174 行）

- **模块可调参数扩充**：5 个 DeepSeek Flash 分组完成全部 99 个注册模块 + `MisplaceModule` 的参数对齐；setting 调用 397 → **1032**，不同 setting ID 136 → **435**，每模块 5–16 个参数；新增 5 个参数扩充测试类，Gradle 全模块测试 PASS。
- **i18n**：合并五组 setting 标签片段，`en_us.json`/`zh_cn.json` 各 **740** 键（441 → 740），`check_i18n.py` 0 缺失；全部当前文档 key 数量已同步。
- **Injector 精修**：按 Astra `REVIEW.md` 落地 P0/P1（重试/已注入语义区分、固定目标摘要、单一进度标尺、选中/悬停降噪、100%/125%/150% DPI 布局），实际 GUI/CLI/截图通过；`dist/AacInjector/` 重新打包。
- **CB 剩余缺口**：映射扩至 **174 行（57 类/117 成员）**，`itemTargets/storageTargets/projectileTargets/scoreboardLines` 与 CB `CENSOR` 组件改写实现，新增 `CbBridgeEspDataTest`/`CbBridgeCensorTest`；Gradle 与 `verify_cb_mapping.py` PASS。
- **Astra 归属与设计系统**：`docs/UI_REFACTOR_2026_12_30.md` 记录 ClickGUI 由 Astra 直接重写、Injector 由 Astra 概念+评审规范主导并由 DeepSeek 实现代码的例外；`ui/design-system/` 收录 Astra 设计系统/组件库/品牌 SVG 与无头浏览器截图。
- **剩余**：仅官方启动器/进世界实机回归与画面/联机时序人工验证。

## 2026-12-30 进度更新（收尾批次二：功能闭环 + UI 大改）

- **功能接线清零**：99 个注册模块全部具备游戏入口（原 13 项待接线全部补齐：`auto_totem`、`block_overlay`、`cape`、`clear_water`、`freecam`、`freelook`、`rearview`、`inventory_blur`、`inventory_manager`、`projectiles`、`macros`、`scoreboard`，以及已在 Chams 接入的 `hit_color`）。`WIRING_STATUS.md` 已同步每项入口与限制；相机/披风/水体/模糊/投射物/计分板等单测通过，实际画面仍待进世界手测。
- **CheatBreaker 补齐**：映射扩展至 **174 行（57 类 / 117 成员）**，`verify_cb_mapping.py` PASS；新增 CB 聊天输出/发送、ChatSpammer、`refill`、`inventory_manager`、AntiBot 过滤、网络 Hook（`packetSend/packetCancel/packetReceive/chatReceive`）、方块/实体/世界渲染 Hook（`renderBlock*/renderEntity*/worldRender`）、Xray/Chams/HitColor 与方块记录。Item/Storage/Projectiles/Scoreboard 与 CB 的 `CENSOR` 组件改写均已通过 174 行映射接入；实机联机/画面行为仍待验证。
- **UI 重构**：Injector 按 Astra 7 张概念图重构为 520×578 紧凑 AAC 卡片（极光/山脉/松林、AAC logo、真实客户端立方体选择、进度/成功/空/错误状态），真实 GUI/CLI 注入验证通过；ClickGUI 采用 Astra 隔离目录重构版（左侧分类栏 + 单列模块列表 + 右侧设置检查器），Java2D 预览 `oob=0/collisions=0`，Java 0 非 ASCII；`dist/AacInjector/` 已重新打包（`aac-agent.jar` 2,667,804 bytes、`AacInjector.exe` 937,669 bytes、`aac_inject.dll` 748,685 bytes）。
- **隔离设计系统任务**：Astra `t-789` 正在 `E:\personal\Temp\opencode\aac-design-system` 产出 AAC UI Design System / 组件库 / 品牌 SVG 变体（纯视觉，不含源码）。
- **验证**：Gradle `:aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test :aac-agent:shadowJar` 全绿；`python tools/check_all.py` **PASS**（174 行映射、740 keys、99 modules、Java 静态检查、agent JAR 校验）。
- **剩余人工项**：官方启动器（CB 官方 / Lunar Home）与 Vanilla/Forge 进世界回归；3D/ESP/Xray/Chams/相机/披风/水体/模糊/CB 联机时序在真实世界的画面与手感验证。

## 2026-12-30 进度更新（收尾批次一）

- **CB 2026.12.3 重映射**：`mapping/1.8.9/cb_2026_12_3.tsv`（110 行） + `CbNames` 双构建表 + `verify_cb_mapping.py`（已接入 `check_all.py`）；离线脚本实机冒烟 `root started env=CHEATBREAKER`、`cb bridge installed` 全 true、`cb overlay ready`、`[AAC] started=true ticks/renders` 递增（`VERIFICATION_LOG.md`）。官方启动器进世界功能手测待做。
- **原生热注入**：`tools/native_injector/` + `tools/native_inject.py` + `attach_agent.py --native`/自动回退；在 `-XX:+DisableAttachMechanism` 最小 JVM 与真实 CB 2026.12.3（Java 25，离线脚本进程，进世界后）均通过（`docs/NATIVE_INJECTION.md`、`VERIFICATION_LOG.md`）。Lunar Home 与 CB 官方启动器实机待做。
- **Item/Storage ESP 2D Overlay**：`OverlayRenderer.itemStorageMarkers` + `EspTarget.id` + 注册表 id 提取 + 单测通过；世界画面待实测。
- **worldRender 3D 通道**：`EntityRenderer#renderWorldPass` hook → `WorldGl` → Storage/Item ESP 3D、Hitboxes、Trajectories、BedPlates 投影标签已实现并补单测；GL 画面/深度/坐标待进世界实测。
- **反作弊对照审计**：`docs/ANTICHEAT_CHECKLIST.md`（11 项目）；统计线程名 `AAC-Stats` → `Common-Cleaner`。
- **验证**：gradle 各模块测试全绿、`python tools/check_all.py` 全 PASS、`bench_core` 复测（617.83 / 3219.84 / 485.44 ns/op）。
- **剩余**：官方启动器（Lunar Home / CB 官方）注入与进世界全量回归、Vanilla/Forge 回归、ESP/3D 画面手测、CB 功能手测（`docs/PLAN.md` 的 M5 与 Phase 7 剩余）。

## 一、收尾状态

- 所有未完成的 Astra 任务已取消（pending=0，active=0，最后三次取消：`t-690`、`t-743`、`t-750`）。
- 15 分钟进度巡检自动化 `aut_2c044796a001n7v23uDEMMrpoW` 已删除。
- Codex orchestrator 已暂停（`running=false`），保留历史任务与状态文件 `.codex-orchestrator/state.json`。
- 当前工作区已提交并推送（`aad96fd`）；`git status` 干净。
- 最近一次完整验证（收工前）：
  - `gradle :aac-core:test :aac-game:test :aac-agent:test :aac-api:test` 全绿。
  - `python tools/check_all.py` 全 PASS：Python 语法、`test_tools.py`、`verify_profiles.py`、`check_i18n.py`、`check_links.py`、`check_docs.py`、Java 源码 ASCII 静态检查、`scan_detection.py` 非严格报告、`verify_agent_jar.py`。
  - 模块注册数 **99**；中英翻译键各 **740**（含 435 个设置键），`check_i18n` PASS。

## 二、总体完成度

- **约 80%**（P0 + P1 + 性能基准 + 反检测深化范围）
- **剩余约 20%**，主要是：
  - 已运行游戏 JVM 的原生热注入（绕过 Lunar 启动器传入的 `-XX:+DisableAttachMechanism`）；
  - CheatBreaker 最新构建 2026.12.3 的全量混淆重映射应用与实机验证；
  - 物品/方块实体 ESP 的 Overlay 绘制与进世界实测；
  - Storage/Item ESP/BedPlates/Trajectories/Hitboxes 的完整 3D 渲染、CB 目标/聊天端到端实测；
  - 最终基准/反检测复核与部分文档状态同步。

## 三、已完成并可用

### 1. 注入与桥接
- `premain`（`-javaagent`）与热 attach（Attach API）：
  - Vanilla、Forge+OptiFine、Lunar（离线脚本 `tools/run_lunar_1889.py`）、CheatBreaker 2026.11.0 均已实测注入、桥接、HUD 首帧。
  - `tools/attach_agent.py` + `tools/attach/Attach.java`：CB 1.8.9 与 Lunar 离线脚本启动进程热 attach 实测通过（记录见 `docs/VERIFICATION_LOG.md`）。
  - 注意：通过 **Lunar Home 启动器** 启动的游戏 JVM 带 `-XX:+DisableAttachMechanism`，Attach API 会被拒绝；原生注入方案尚未完成（见待办）。
- Agent hook 管线（内联分发只用 JDK 类；属性键已去明文）：`clientTick`、`clientRender`、`guiRender`、`guiInput`、`chatSend`（OBF/SRG + CB chat）、`renderBlock`、`renderBlockPos`、`renderBlockCancel`、`renderEntity`、`renderEntityReturn`、`packetSend`、`packetReceive`、`packetCancel`（+ 入站 `chatReceive` 见 `docs/NETWORK_HOOKS.md` 与源码状态）。
- 本地聊天命令 `.help/.toggle/.modules/.profile/.lang`：`RootState.handleChatMessage` + `aac.chat` Function，1.8.9 OBF/SRG 路径可用；CB 聊天 hook 已按 2026.11.0 定位并插桩验证。

### 2. 核心模块与界面
- **99 个已注册模块**（Combat/Movement/Render/Inventory/World/HUD），`Modules.createAll()` 与 `Modules.ids()` 一致。
- ClickGUI、搜索、语言切换、档案切换、模块按键绑定、冲突检测（`BindManager.conflicts()`）。
- HUD **13 个可拖拽控件**（watermark/coords/arraylist/potions/armor/target_info/radar/keystrokes/clock/compass/reach_display/duel_info/friends）+ 按模块门控 + HUD 编辑器 + `~/.aac/hud.json`。
- 5 个预设档案（legit/balanced/rage/skywars/bedwars），`python tools/verify_profiles.py` 全部通过。
- 新模型与测试：AimSmoothing/TargetSwitch/ClickDelay/Cooldown/Begin 等 60+ 纯模型与大量单元测试（详见 `docs/TESTING.md`、`docs/API.md`）。

### 3. P0/P1 功能进展
- VanillaBridge 显式接线约 72/99（含背包/容器/移动/战斗/恢复批次）、自驱动模块 5 个；`docs/WIRING_STATUS.md` 有静态审计。
- 世界渲染：`renderBlock`/`renderBlockPos` 配对采集 `BlockRecord`；`renderBlockCancel`（Xray 白名单）已 agent+游戏侧接线；`renderEntity`/`renderEntityReturn` + ChamsModule GL 保存/恢复接线；Block ESP/Search/Spawner 的 2D 投影叠加已实现；Entity 物品/方块实体 ESP 数据采集已加入快照（Overlay 绘制待接）。
- 网络：`packetSend`/`packetReceive`/`packetCancel` + VanillaBridge Blink/FakeLag 队列（到期反射重发，flushing 防重入）；`chatReceive` 入站过滤在最新快照中（需按 `ChatReceiveHookTest` 确认完整范围）。
- AntiBot ESP 过滤；OverlayRenderer 接入 `NameProtectModule` 与 `FriendsModule` 高亮。
- CbBridge（2026.11.0 字段）：player/world/screen/GameSettings/keys（实测 keys=true/true）/health/hurt/fps/实体列表/背包/药水 Map；`fillArmor`/`fillPotions`；hotbar 动作（auto_gap/auto_heal/throw_pot/auto_eat/auto_item/throw_debuff/auto_pearl/auto_tool/auto_weapon）；`manageInventory` 基于 CB 窗口点击字段实现（`CbBridgeInventoryTest` 通过）；CB 目标 best-effort 扫描；CB chat hook 已插桩。

### 4. 反检测与性能
- 内联分发属性键去明文：`BytecodePatcher.emitKeyString` + `Hooks.reconstruct` + `GameRuntime/CoreBridge.keyFromCodes`；`scan_detection.py` property keys 从 20 降到 7（剩余为配置开关：`aac.extendClassPath`、`aac.home`、`aac.nolog`、`aac.cbprobe`、`aac.debug` 等，已作为已接受风险记录）。
- 反检测能力：`-Daac.nolog=true` 静默日志、Panic 一键关闭全部模块、AimAssist 平滑（`smooth_speed`/`max_step`）、AutoClicker 人类化抖动（`jitter`/`jitter_mode`）、`docs/ANTI_DETECTION.md`、`docs/ANTI_DETECTION_AUDIT.md`、`docs/refs/ANTI_DETECTION_TECHNIQUES.md`。
- 性能基准：`tools/bench_core.py` + `tools/bench/Benchmark.java` + `tools/bench/baseline.json` + `docs/BENCHMARKS.md`；收工前实测约：全 99 模块 tick 542.8 ns/op、HUD 格式化 2720.8 ns/op、ESP 投影 740.0 ns/op；CB 冷启动 avgTickMs≈51.7、Lunar avgTickMs≈54.9（非正式基准）。
- 校验工具链：`tools/check_all.py`、`check_docs.py`、`check_i18n.py`、`check_links.py`、`verify_profiles.py`、`verify_agent_jar.py`、`scan_detection.py`、`test_tools.py`（13 用例）、`tools/attach_agent.py`、`tools/bench_core.py`。
- 参考仓库审计（本地 clone 路径 `E:\personal\Temp\opencode\refs`）：`docs/REFERENCES.md`、`docs/refs/RIPTERMS_MUJINA.md`、`docs/refs/DARK_OPENCOMMUNITY.md`、`docs/refs/ANTI_DETECTION_TECHNIQUES.md`。

## 四、待完成任务（剩余约 20%）

### P0（必须先做）
- [ ] **CheatBreaker 2026.12.3 全量重映射落地与实测**（原 `t-743`，取消时只完成候选映射）：
  - 事实：CB 最新启动器下载的 patch（2026-12-29T01:21:26Z）把全部混淆类/成员名重新随机化；旧常量在游戏内 `no planned hook targets`、`[AAC] started=false`。
  - 现有材料：`tools/cb_remap.py`、`mapping/1.8.9/cb_remap.{tsv,json}`、`cb_remap_members.tsv`；初步新类候选（详见 `tools/cb_remap.tsv`/任务历史）。
  - 待做：用 javap/结构匹配核对全部所需 CB 成员（Minecraft/Player/World/WorldClient/GuiScreen/GameSettings/KeyBinding/Entity/InventoryPlayer/ItemStack/PotionEffect 以及 CbBridge 新字段）；更新 `HookPlan.cheatbreaker1889()/cheatbreakerChat1889()`、`CbBridge`、`OverlayRenderer`、`mapping/1.8.9/cb_*.tsv`；更新 CB 文档（CB_FINDINGS/CB_KEYBINDING/CB_ARMOR_POTIONS/CB_WORLD_ENTITIES/CB_CHAT_HOOK/CB_WIRING_PLAN/CB_UPDATE_GUIDE）；补测试；用新 jar 对 `CheatBreaker 1.8.9 (2026.12.3)` 实机验证（启动器启动 → 热注入/原生注入 → 进入世界）。
- [ ] **已运行 Minecraft 游戏 JVM 的原生热注入**（原 `t-750`，取消时未产出代码）：
  - 约束：不能改启动器参数/配置；玩家先打开游戏并进入世界/服务器后，再运行 AAC 注入器；目标 JVM 可能带 `-XX:+DisableAttachMechanism`（Lunar Home 启动器实测带此参数，Attach API 报 `AttachNotSupportedException: The VM does not support the attach mechanism`）。
  - 待做：按参考仓库（`RiptermsGhost`、`MujinaBaseV2`、`Mujina-Public`、`OpenCommunity`、`DarkClient`）实现 Windows 注入器：`OpenProcess/VirtualAllocEx/CreateRemoteThread(LoadLibraryW)` 注入 helper DLL → 目标进程内 `JNI_GetCreatedJavaVMs`/`AttachCurrentThread`/`JVMTI GetEnv` → 加载 AAC agent 并 retransform 已加载游戏类；可用 `D:\mingw64\bin\g++`/Rust 构建；新增 `tools/native_injector/`、`docs/NATIVE_INJECTION.md`，接入 `tools/native_inject.py`/`attach_agent.py` 诊断；用带 `-XX:+DisableAttachMechanism` 的测试 Java 进程与真实 Lunar/CB 游戏实测。
- [ ] **物品/方块实体 ESP Overlay 绘制**：
  - 已入快照：`HudSource.itemTargets()/storageTargets()` 默认方法 + `VanillaBridge` 反射采集数据（测试 `EspTargetCollectionTest` 通过）；待做：`OverlayRenderer` 根据 `item_esp` / `storage_esp` 模块投影绘制标签/方框，进世界实测。
- [ ] **其余 3D 世界渲染**：
  - Storage/Item ESP 的完整 3D 绘制、BedPlates、Trajectories、Hitboxes 尚未实现；
  - Xray 取消渲染、Chams GL 着色、Block ESP/Search 2D 投影需进入世界实机调试验证（内存/展示异常时以实际为准）。
- [ ] **进世界实机回归**：按 `docs/IN_WORLD_TEST_PLAN.md` 在 CB（2026.12.3 重映射后）与 Lunar（启动器 + 原生注入）轮流测试：HUD 13 控件、聊天命令、Xray/Chams/Block ESP/Search/Spawner、NameProtect/Friends、AntiBot、Panic、AimAssist 平滑、AutoClicker 抖动、`-Daac.nolog`、CB 盔甲/药水/目标/聊天输入/背包动作。

### P1（可与 P0 并行/收尾）
- [ ] Vanilla/Forge 新代码回归（本机缺 1.8.9 Forge natives/game dir；已有脚本和 CP 文件，需补齐环境跑一次并写 `VERIFICATION_LOG`）。
- [ ] CB 2026.12.3 重映射后的文档/测试全部同步（`FEATURE_MATRIX`/`ROADMAP`/`WIRING_STATUS`/`CB_*`/`KNOWN_ISSUES`）。
- [ ] Lunar 启动器内存配置（12.6 GB 分配在 8–10 GB 可用内存下 `OutOfMemoryError` 崩溃；可在 Lunar Home 调低内存或关闭其他程序后重测；非 AAC 问题）。
- [ ] 复测 `bench_core`/`scan_detection`/`verify_agent_jar`/`check_all` 并更新 `BENCHMARKS`/`ANTI_DETECTION_AUDIT`/`VERIFICATION_LOG`。
- [ ] 处理剩余 7 条配置属性键（按接受风险保留或进一步混淆）与最终反检测审计。
- [ ] 文档状态最终清理：`docs/ROADMAP.md`/`REFERENCE`/`FAQ` 与 `STATUS.md` 对齐；`docs/CHANGELOG.md` 记收尾快照。

### P2（本轮明确不做）
- 1.7.10 至最新版本适配、Badlion/Feather/Fabric 适配、正式 JMH 级基准与更深反检测对抗。

## 五、收工时取消的任务

| 任务 ID | 标题 | 取消时状态/产出 |
| --- | --- | --- |
| `t-690` | P1-doc-feature-status：FEATURE_MATRIX/ROADMAP 精确标注 P0 半成品 | 取消（文档更新未完） |
| `t-743` | P0-cb-2026.12.3-remap：CheatBreaker 2026.12.3 混淆重映射 | 取消；已产出 `tools/cb_remap.py`、`mapping/1.8.9/cb_remap*.{tsv,json}` 候选（已入快照 `aad96fd`），未应用到 `HookPlan`/`CbBridge` |
| `t-750` | P0-native-hot-inject：已运行 MC 游戏 JVM 原生热注入 | 取消；设计/实现未开始 |

更早的巡检自动化任务 `aut_2c044796a001n7v23uDEMMrpoW` 已删除；`.codex-orchestrator/state.json` 保留历史（qualified 713、cancelled 23）。

## 六、恢复工作建议

1. 先读本文件、`README.md`、`docs/IN_WORLD_TEST_PLAN.md`、`docs/KNOWN_ISSUES.md`、`docs/CB_FINDINGS.md`、`docs/NETWORK_HOOKS.md`、`docs/RENDER_HOOKS.md`、`docs/NATIVE_INJECTION.md`（待创建）。
2. 重新启动编排器（`codex_orch_start`）或手动启动子代理，优先做 P0 三项：CB 2026.12.3 重映射、原生热注入、物品/方块实体 ESP Overlay 绘制。
3. 每次改动后运行：
   ```powershell
   cd E:\AAC
   E:\personal\Temp\opencode\gradle-8.10.2\gradle-8.10.2\bin\gradle.bat -q :aac-core:test :aac-game:test :aac-agent:test :aac-api:test
   python tools\check_all.py
   ```
4. 参考仓库在 `E:\personal\Temp\opencode\refs`（本地临时目录，不属于仓库；`RiptermsGhost` 为 `66hh/RiptermsGhost` 镜像）。CB 旧/新 patch 分析目录在 `E:\personal\Temp\opencode\cb_patch` 与临时目录（新 patch 路径 `%APPDATA%\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch`）。
