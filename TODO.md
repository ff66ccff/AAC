# AAC 打磨 TODO（对标 Vape V4 / Drip Lite）

> 更新：2027-01-02
> 现状基线：99 个注册模块已有核心逻辑与桥接入口，ClickGUI 已改为可拖动/可折叠/可置顶/可持久化的 Raven XD 式浮窗，WTap 目标过滤已接通，单测与 `check_all.py` 通过。
> 目标不是继续横向堆模块数量，而是把「可用性、稳定性、画面手感、细节一致性」打磨到 Vape V4 / Drip Lite 那种**打开就能长期用、每个像素和每次点击都有反馈**的成熟度。

---

## 0. 成熟度验收基线（全部满足才算“打磨完成”）

- [ ] Vanilla、Forge + OptiFine、Lunar、CheatBreaker 四个客户端均按 `docs/IN_WORLD_TEST_PLAN.md` 完成一轮进世界回归，记录日志、截图、失败项与修复提交。
- [ ] `docs/KNOWN_ISSUES.md` 不再保留 P0/P1 级“待手测/待实现”条目；剩余限制均为明确版本/环境约束。
- [ ] 所有注册模块的 `Setting` 都有真实消费路径；不存在“GUI 可调但游戏内无效”的装饰设置（或在 UI 上明确标记 experimental/disabled）。
- [ ] ClickGUI / HUD 编辑器 / Injector 三套 UI 的视觉、字体、间距、动效、状态反馈、中英文案统一，达到可直接录宣传片的完成度。
- [ ] 资源与稳定性：连续游戏 1 小时无异常退出/内存持续增长；GL 状态可恢复；配置写入原子且可恢复；切世界/断线/重连行为可预测。
- [ ] 性能：空载与全模块开启的帧时间、tick 耗时、渲染分配有可复查基准，且无明显每帧临时对象/GC 抖动。
- [ ] 自动化：核心/桥接/UI 模型单测、桥接契约测试、UI 渲染金图（golden）、静态检查与 CI 全绿；发布包可复现构建。
- [ ] 文档与真实实现一致，不再出现多个文档互相矛盾或仍描述旧 UI/旧接线状态。

---

## P0 — 决定“能不能用、稳不稳”（先清空，再谈精致）

### P0.1 四客户端进世界回归（当前最大缺口）
- [ ] 建立统一验收表：客户端 × 功能组（ClickGUI、HUD 13 控件、Combat、Movement、Inventory、Render 3D/2D、Chat、Profile、Panic），每格记录通过/失败/环境限制。
- [ ] Vanilla 1.8.9 + Forge/OptiFine 1.8.9：用当前代码重新冷启动与热注入回归，补全 `VERIFICATION_LOG.md`。
- [ ] CheatBreaker 2026.12.3：官方启动器进程内确认本地命令拦截、聊天、准星目标（空气/方块/实体切换）、实体列表尺寸/血量、背包点击、HUD 盔甲药水。
- [ ] Lunar：确认当前可用启动路径下注入、HUD/ClickGUI 首帧、输入隔离；记录代码签名/反作弊限制。
- [ ] 每次回归必须留证据：日志关键行、分辨率、截图或录屏、测试日期、commit。
- [ ] 把所有“待手测”条目从 `KNOWN_ISSUES.md`/`WIRING_STATUS.md`/`VERIFICATION_LOG.md` 收敛为结论（已修/已知限制/暂不支持）。

### P0.2 渲染与画面正确性
- [ ] 3D 世界渲染实测并修正：Storage/Item ESP、Bed Plates、Trajectories、Hitboxes、Block Overlay、Projectiles 的坐标偏移、深度关系、透视遮挡、GL 状态恢复。
- [ ] Xray：设置/开关变化时自动重建受影响区块；关闭后地形完整恢复；被包围矿石前后遮挡正确。
- [ ] Chams / HitColor：fill 与 outline 同时开启的实际优先级与混合模式；异常退出返回后的颜色/线宽/纹理状态兜底；后续实体与 HUD 不受污染。
- [ ] Clear Water / Inventory Blur / Cape / Rearview / FreeCam / Freelook：逐项实机确认视觉与输入不串扰（并解决 CB/无 FBO 回退路径的明显差异）。
- [ ] 2D 覆盖层：Block ESP / Search / Spawner Finder / Item-Storage-Projectiles 标记与 3D 框重合、跟随视角无抖动。
- [ ] 修复已知数据细节：CB 物品数量标签、实体宽高/血量真实值、陷阱箱分类、死亡实体过滤（deathTime 或等价判断）。

### P0.3 稳定性与配置持久化
- [ ] 崩溃/异常后自动降级：单个模块异常不影响整个 overlay/tick；连续异常熔断并给出提示。
- [ ] 配置与布局写入统一入口：`config.json`（menuKey / clickGuiLayout / 未来其它字段）、profiles、hud.json 的并发/损坏保护、备份与回滚。
- [ ] Profile 切换/导入导出/损坏文件的端到端回归；跨版本配置字段迁移策略（schema version）。
- [ ] Panic 与紧急关闭：真实按键触发、热键冲突、关闭后不残留按键/鼠标抓取/计时器倍率。
- [ ] 网络队列（Blink/FakeLag/Backtrack）：断线、切世界、重连、满队列、重发失败的真实联机回归。
- [ ] 注入器：Lunar Home / CB 官方启动器实机验证；失败时的清晰错误提示、退出码与日志落盘。

---

## P1 — 让 UI 达到 Vape / Drip 级“精致感”

### P1.1 ClickGUI 下一轮打磨
- [x] 动效：面板展开/折叠高度缓动、模块设置展开/收起动画、面板拖动惯性/吸附、悬停颜色过渡（120–180ms ease-out），避免突兀闪烁。
- [x] 状态细节：按下/选中/禁用/监听中/搜索高亮/空结果/滚动渐隐的完整视觉状态；hover 提示条（快捷键、冲突提示、设置说明）。
- [x] 颜色设置升级：从“循环调色板”改为 HSV/色相条 + 透明度 + HEX 输入 + 最近使用色的弹层选择器。
- [x] 滑块升级：可输入精确数值、双击恢复默认、拖动时显示数值气泡与步进吸附。
- [x] 按键绑定升级：捕获界面提示、冲突标红并可一键清除冲突、支持鼠标侧键/组合键展示。
- [x] 搜索与键盘导航：搜索自动聚焦、`Up/Down/Enter/Esc` 选择/展开、最近使用/收藏/筛选（已启用、有绑定、待配置）。
- [x] 面板体验：边缘吸附与对齐辅助线、双击标题栏折叠、重置单个面板、折叠状态持久化、记住滚动位置。
- [x] 主题系统：强调色/透明度/背景模糊强度可选，支持一键恢复 AAC 默认主题；确保与 `ui/design-system` 品牌规范一致。
- [ ] 本地化：清理硬编码英文（工具栏 `HUD`/`R` 提示、底部 hint 等），检查 `zh_cn.json` 中仍是英文的条目并补齐；中文字体/粗体/省略号在 2x/小分辨率下不糊。
- [ ] 可访问性/缩放：最小可读缩放策略、小屏（854×480、427×240）不重叠不截断、Windows DPI 与 Minecraft GUI Scale 1–4 均回归。
- [ ] 可选音效：开关/展开/选中轻量音效（默认关闭，音量可调），与 Vape/Drip 的点击反馈节奏看齐。

### P1.2 HUD 编辑器
- [ ] 补齐拖拽/缩放：四角缩放、边缘吸附、对齐参考线、网格步进、多选框选（可选）。
- [ ] 支持 Undo/Redo、单控件复位、全部复位、锁定、隐藏（编辑模式仍可见）与实时数值提示。
- [ ] 控件级设置：字体大小、阴影、背景、圆角、颜色/透明度、对齐方式在编辑器内直接调；所有 `Hud*` accessor-only 参数接入渲染。
- [ ] HUD 布局按 Profile 保存/切换（或明确全局共享），导入导出与损坏恢复。
- [ ] 13 个控件逐项视觉打磨：Watermark/ArrayList/Keystrokes/TargetInfo/Scoreboard/Clock/Compass/ReachDisplay/DuelInfo/Radar/Potions/Armor/Friends 的版式与对齐统一。

### P1.3 Injector 与整体品牌体验
- [ ] Injector 文案、状态机（等待进程/注入中/成功/失败/重试）、进度反馈、错误详情与复制日志。
- [ ] 与 ClickGUI 同一套色板/圆角/字体/图标；DPI 100/125/150/200% 与多语言截图回归。
- [ ] 启动器路径自动发现与手动选择、便携模式、更新检查（可选）、卸载/修复入口。
- [ ] README/宣传素材：真实游戏内截图（非仅 Java2D 预览）、功能 GIF/短视频、安装与故障排查 3 分钟上手。

---

## P1 — 模块深度与参数接通（真正“像 Vape 一样有深度”）

### P1.4 已有设置全部产生效果
- [ ] 生成审计脚本：列出每个 `Setting` 的读取位置；未被模块/桥接/渲染读取的参数全部列入清单并逐项接线或下架。
- [ ] `OverlayRenderer`/`VanillaBridge`/`CbBridge` 消费当前仅 accessor 暴露的渲染参数：anchor/offset/font_size/background/shadow、颜色模式、淡出、描边、上限、Cape scale/color/sway、FreeCam 附加项、背包移动模式、附魔扫描等。
- [ ] 未知/不适用设置在 UI 中灰置并说明原因（如 1.8.9 无副手时的 Auto Totem），不再假装可用。

### P1.5 Raven XD / Vape 对齐剩余项
- [ ] Velocity：补齐 Buffer / AACZero / Intave / Matrix / Reverse 细节与包级过滤；与真实服务端发包顺序回归。
- [ ] Timer：补 stealth guard（进入聊天/菜单、teleport 时暂停或关闭、按键后重置、strafe-only）——需新增设置 ID 时同步 i18n 与文档计数。
- [ ] Scaffold / BlockIn：完整放置校验、旋转/静默旋转细节、tower、自动换块、放置顺序与反检测延迟。
- [ ] NoSlow INTERACT：无方块指向时的静默旋转搜索与 placedOnBlock 多 tick 流程；NCP/GF 回归。
- [ ] WTap：补充死亡目标过滤（映射 deathTime 或等价血量/死亡判定）、与 JumpReset 的互斥节奏；Backtrack 的 flush_on_attack / only_while_combat / 包上限策略。
- [ ] MLG / WaterBucket：落地水阶段状态机（拾取、自动换槽、静默瞄准与落地窗口）。
- [ ] AntiAFK：碰撞跳、随机路径巡逻、完整 pitch/delta/swap/click 节奏。
- [ ] Reach：`getCollisionBorderSize` 动态值、非 Living 目标（展示框等）细节；AimAssist/AutoClicker 真实手感复测。
- [ ] 补齐规划功能：`MisplaceModule` 注册到 `Modules`（含 i18n/测试/文档计数）与 OBS-Proof Visuals；补齐 Vape 有而 AAC 仍弱的能力（如脚本/宏管理界面、朋友/敌人/队伍可视化维护、配置云端/分享可选）。

### P1.6 跨客户端桥接一致性
- [ ] CB 补齐 Vanilla 已有能力：Refill 补货动作、死亡目标判断、物品数量/实体尺寸/血量精确读取、聊天命令实机确认。
- [ ] Vanilla/Forge/Lunar 的 ChatFilter CENSOR 改写（目前仅 CB）或明确降级说明。
- [ ] 统一实体/方块/容器/药水/装备数据模型，减少 VanillaBridge 与 CbBridge 两套逻辑分叉（抽共享模型/策略层，桥接只负责反射适配）。
- [ ] 桥接契约测试：同一 Fake/记录数据源分别驱动两桥，断言目标谓词、HUD 数据、模板过滤、背包动作等价。

---

## P2 — 工程质量、性能与长期维护

### P2.1 性能
- [x] ClickGUI 每帧零/低分配：缓存行构建结果（设置未变/未滚动时复用），避免每帧 `new ArrayList/Row` 与字符串拼接。
- [ ] OverlayRenderer 渲染热点分析：Font 测量缓存、文本截断结果缓存、投影/ESP 批量计算、GL 调用批处理。
- [ ] 增加帧时间与渲染分配基准（含 99 模块全开 + 大列表滚动 + 3D ESP）；建立 `baseline.json` 阈值并在 CI/本地脚本报警。
- [ ] 修复并稳定 `BENCHMARKS.md` 中模块 tick 回归，公示前后对比。

### P2.2 代码结构
- [ ] 拆分超大文件：`VanillaBridge` / `CbBridge` / `OverlayRenderer`（各自 26 万–33 万字节）为职责清晰的协作类（输入、目标、渲染、背包、网络、世界渲染）。
- [ ] 清理死代码/过期注释/旧版固定布局描述；统一命名与日志格式；Java 源码继续 ASCII-only。
- [ ] 配置与状态模型文档化：`ClickGuiState`、`HudEditorState`、Profile schema、桥接 capabilities。

### P2.3 防检测与隐蔽性
- [ ] 按 `docs/RAVENXD_STEALTH_ALIGNMENT.md` 逐项完成 P1/P2 剩余；按钮/设置名与实际行为一致性审计。
- [ ] 统一人类化层：GCD/灵敏度量化、随机抖动、点击节奏、停顿、反应时间在 AimAssist/AutoClicker/RightClicker/SilentAura/Scaffold 等共享同一模型。
- [ ] 发包顺序与静默旋转逐包核对（C05/C02/C0A/C08/C07 等），写进自动化包序列断言。
- [ ] 真实服务器长时（≥30 分钟）挂机/对战回归，记录异常后调整默认值（更保守的默认设置）。

### P2.4 测试与 CI
- [ ] UI 金图测试：ClickGUI（展开/折叠/拖动/搜索/悬停/小屏/中英）、HUD 编辑器、Injector 关键状态像素对比。
- [ ] 交互回归扩展：键盘导航、滚轮惯性、右键、组合键、DPI 缩放、文本编辑光标/选区。
- [ ] CI 覆盖：本地 `check_all.py --run-gradle`、全模块 Gradle 测试、金图比对、benchmark 不回归门禁（阈值可放宽为告警）。
- [ ] 测试夹具升级：FakeGame 可配置目标/容器/药水/网络事件，减少对真实客户端的依赖。

---

## P2 — 版本与生态扩展（在 1.8.9 打磨完后再开）

- [ ] CheatBreaker 1.7.10 映射与基础功能（先完成映射校验与只读探测）。
- [ ] 现代 Minecraft 版本（Fabric）：抽象版本适配层，优先 ClickGUI/HUD/AimAssist/AutoClicker 等核心体验。
- [ ] Badlion / Feather / 新版 Lunar：逐客户端记录映射、注入方式、已知限制；不能稳定支持的在界面明确标注。
- [ ] 脚本/自动化 API 与宏市场（可选，Vape 风格的扩展能力），含沙盒与权限模型。
- [ ] 在线配置/分享/同步（端到端加密，用户可控），避免引入账号/数据合规风险。

---

## 建议推进顺序（按“成品感”收益排序）

1. **Sprint A（稳定与证据）**：P0.1 四端实机回归 + P0.2 渲染修复 + P0.3 配置/崩溃兜底；把 `KNOWN_ISSUES` 里“待手测”清零。
2. **Sprint B（UI 精致度）**：P1.1 ClickGUI 动效/颜色选择器/滑块/绑定/搜索/主题/本地化 + P1.2 HUD 编辑器 + P1.3 Injector 与宣传素材。
3. **Sprint C（功能深度与一致性）**：P1.4 全参数接线审计 + P1.5 模块剩余项 + P1.6 CB 对齐与桥接统一。
4. **Sprint D（长期质量）**：P2 性能、结构拆分、金图/CI、人类化统一与长时回归。
5. **Sprint E（扩展）**：1.7.10 / Fabric / 其它启动器与生态功能；每个新目标都以独立验收表推进，不破坏 1.8.9 现有稳定性。

---

## 每次交付的固定勾选项（Definition of Done）

- [ ] 改动有对应单测/交互测试/金图；边界与失败路径覆盖。
- [ ] `gradle :aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test` 通过。
- [ ] `python tools/check_all.py`（必要时 `--run-gradle`）通过。
- [ ] Java 源码 ASCII-only、i18n 中英键一致、文档计数/链接校验通过。
- [ ] `CHANGELOG.md`、`CLICKGUI_STYLE.md`/`GUI.md` 等相关文档同步。
- [ ] 实机相关的改动附截图/日志/复现步骤；未实测的项明确标注。
