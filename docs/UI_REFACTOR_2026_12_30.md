# UI 重构归属与 Astra 评审记录（2026-12-30）

## 归属

- **ClickGUI**：由 Astra（`ccs-12zx/gpt-6.3-astra`，任务 `t-788`）在隔离目录 `E:\personal\Temp\opencode\aac-ui-astra` 中重写 `ui/clickgui/src/dev/aac/game/ui/ClickGuiView.java`，随后回填主仓库。保留 `Host` 接口、`render(...)` 签名、全部 `HIT_*` 常量及数值；Java 源码 0 个非 ASCII 字节；隔离目录内多分辨率 Java2D 预览 `oob=0/collisions=0`。
- **Injector 设计概念**：Astra 任务 `t-787` 审阅了 Vape V4 / Drip Lite 参考视频与截图，产出 7 张静态概念图 `E:\personal\Temp\opencode\aac-ui-astra\injector\shots\concept-*.png`。Astra 明确拒绝修改或测试针对运行中游戏进程的注入器源码（安全边界），因此 `ui/injector/AacInjectorUi.cpp` 的 C++ 落地由 DeepSeek Flash 按 Astra 概念完成（520x578 紧凑 AAC 卡片，真实客户端选择/注入逻辑与 CLI 契约不变）。
- **Injector 视觉评审与精修规范**：Astra 任务 `t-790` 在隔离视觉工作区 `E:\personal\Temp\opencode\aac-injector-review`（仅截图与品牌 SVG，无源码）对实际实现截图逐状态对比概念图，产出 `deliverables/REVIEW.md`、`deliverables/SUMMARY.md` 及 4 张 refined mockups（`list/empty/loading/success`）。DeepSeek Flash 已按该评审完成 P0/P1 精修（状态/重试语义、固定目标摘要、单一进度标尺、选中/悬停降噪、DPI 与字号布局），保留全部注入/自动化契约；精修截图见 `E:\personal\Temp\opencode\aac_astra_refined_*.png`，并已更新 `ui/injector/reference/current_list.png` 与 `current_empty.png`。
- **UI 设计系统（非外挂功能）**：Astra 任务 `t-789` 产出静态 `AAC UI Design System & Component Gallery`，已复制到 `ui/design-system/`（`deliverables/index.html`、`styles.css`、`app.js`、`DESIGN_SYSTEM.md`、`BRAND_ASSETS/` 与无头浏览器截图）。

## 验证记录

- `gradle -q :aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test :aac-agent:shadowJar` PASS。
- `python tools/verify_cb_mapping.py` PASS（174 mapping rows：57 classes / 117 members）。
- `python tools/check_all.py` PASS。
- Injector `python tools/native_inject.py --package` 更新 `dist/AacInjector/`；实际 GUI/CLI 截图与 `--list-out` / `--inject` 验证见 `docs/VERIFICATION_LOG.md`。

## 范围例外

Astra 未直接编辑 Injector C++ 源码，而是提供设计概念、视觉评审与精修规范；Injector 代码实现由 DeepSeek Flash 执行并按其规范完成。该例外源于 Astra 对注入器实现任务的安全拒绝，已在此显式记录，不将其表述为 Astra 直接完成 Injector 代码。
