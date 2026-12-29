# 已知问题

CB 和 Lunar 在 [2026-12-29 17:58 的复测](VERIFICATION_LOG.md#2026-12-29-1758-cheatbreaker-与-lunar-client-实测记录)中仅验证了注入、桥接、tick 回调和渲染初始化。以下五项问题仍待解决。

经 Python 核对，`Modules.ids()` 列出 99 个唯一模块 ID，`en_us.json` 和 `zh_cn.json` 各有 441 个顶层键，键名完全一致。

## 3D 世界渲染尚未完成

- **影响范围：** Xray、Chams、Block ESP、Storage ESP、Item ESP、Bed Plates、Trajectories 和 Hitboxes 尚未在 3D 世界中绘制相应效果。
- **现状：** 世界渲染 hook 已接入，`VanillaBridge` 目前只统计方块回调次数并缓存实体。Tracers 仅在 HUD 上绘制投影后的方框和追踪线。
- **跟踪方向：** 完成稳定的世界绘制入口及实体、方块和方块实体数据接线，再逐项实现绘制与过滤；见 [RENDER_HOOKS.md](RENDER_HOOKS.md) 和 [GAP_ANALYSIS.md](GAP_ANALYSIS.md) 的 P1 清单。

## CB 准星目标尚未接入，实体列表内容待验证

- **准星目标**目前无法显示。`CbBridge` 尚未定位 `hitResult` 字段及其结果类型，`hasTarget()` 始终返回 `false`，`targetName()` 返回 `null`，`targetHealth()` 返回 `-1.0`。
- **运行时探测**需要在进入 CB 世界后进行。现有探测只在安装阶段和首次 tick 运行，主菜单中的结果不足以确认目标字段。按[准星目标探测方案](CB_TARGET_FIELDS.md)对比准星指向空处、方块和实体时的结果，确认 `hitResult` 字段和命中的实体，再接入目标查询。
- **实体列表**已在 `CbBridge.ensureWorld()` 中绑定到字段 `IlIIIIIlIIlIllIIIIllIIIll`。仍需在附近有实体时核对列表内容和坐标。ESP 目前使用固定的实体尺寸和生命值。详见[实体列表分析](CB_WORLD_ENTITIES.md)。

## CB 聊天 hook 尚未接入

Minecraft 1.8.9 的 Vanilla/OptiFine 和 Forge 已通过 OBF/SRG 聊天 hook 支持 `.help`、`.toggle`、`.modules`、`.profile` 和 `.lang`。CB 目前无法通过聊天栏执行这些本地命令。

CB 和其他未覆盖的客户端还需分别确认聊天入口及映射，接入后验证本地命令不会发往服务器、普通聊天能正常发送。详见[聊天命令 Hook](COMMAND_HOOKS.md)。

## 客户端与游戏版本覆盖未完整验证

- **影响范围：** 目前仅有 Minecraft 1.8.9 的实测记录。CB 1.7.10、其他 Minecraft 版本、新版 Lunar、Fabric、Badlion、Feather 和更多 Forge 版本仍待逐一验证。
- **临时办法：** 以已有记录的 1.8.9 客户端构建作为当前验证基线；未实测的版本组合不视为受支持。
- **跟踪方向：** 按目标构建核对映射、名称解析和 hook，并记录启动、HUD 与代表性功能的运行结果；见 [ROADMAP.md](ROADMAP.md) 的 M4/M5、[GAP_ANALYSIS.md](GAP_ANALYSIS.md) 的版本与客户端覆盖，以及 [RENDER_HOOKS.md](RENDER_HOOKS.md) 的入口映射。

## 并发 Gradle 构建偶发文件锁

- **影响范围：** 多个 Gradle 构建并发访问构建输出或缓存时，偶尔会因文件锁导致构建失败或无法继续；这是构建流程问题，不代表模块运行时故障。
- **临时办法：** 等待正在运行的构建结束，再串行重试失败任务，并保留具体报错以便定位锁定对象。
- **跟踪方向：** 复查并发构建任务对共享输出目录及 Gradle 缓存的访问，确认锁冲突来源后再决定是否隔离输出或调整任务调度；项目构建入口见 [DEVELOPMENT.md](DEVELOPMENT.md)。
