# 已知问题

本文记录当前实现中仍存在的限制。经 Python 核对，`Modules.ids()` 包含 99 个唯一模块 ID，HUD 编辑器支持 13 个可拖动控件。本次核对时，工作目录中共有 219 个测试类（提交 `0b2c185` 中为 215 个），统计方法见 [README](../README.md#开发)。

`en_us.json` 和 `zh_cn.json` 各有 438 个顶层键，其中包括 AimAssist 新增的两个设置键 `setting.switch_margin` 和 `setting.sticky_ticks`。

## 3D 世界渲染尚未完成

- **影响范围：** Xray、Chams、Block ESP、Storage ESP、Item ESP、Bed Plates、Trajectories 和 Hitboxes 尚未接入可执行的 3D 世界绘制。agent hook 管线和 `VanillaBridge` 的块/实体回调收集已经就绪，但不能据此认为这些效果已经在游戏世界中绘制。
- **现状：** HUD Tracers 属于屏幕空间绘制，不代表 3D 世界绘制已完成。
- **跟踪方向：** 完成稳定的世界绘制入口及实体、方块和方块实体数据接线，再逐项实现绘制与过滤；见 [RENDER_HOOKS.md](RENDER_HOOKS.md) 和 [GAP_ANALYSIS.md](GAP_ANALYSIS.md) 的 P1 清单。

## CB 准星目标尚未接入，实体列表内容待验证

- **准星目标**目前无法显示。`CbBridge` 尚未定位 `hitResult` 字段及其结果类型，`hasTarget()` 始终返回 `false`，`targetName()` 返回 `null`，`targetHealth()` 返回 `-1.0`。
- **运行时探测**需要在进入 CB 世界后进行。现有探测只在安装阶段和首次 tick 运行，主菜单中的结果不足以确认目标字段。按[准星目标探测方案](CB_TARGET_FIELDS.md)对比准星指向空处、方块和实体时的结果，确认 `hitResult` 字段和命中的实体，再接入目标查询。
- **实体列表**已在 `CbBridge.ensureWorld()` 中绑定到字段 `IlIIIIIlIIlIllIIIIllIIIll`。仍需在附近有实体时核对列表内容和坐标。ESP 目前使用固定的实体尺寸和生命值。详见[实体列表分析](CB_WORLD_ENTITIES.md)。

## CB 聊天 hook 尚未接入

Minecraft 1.8.9 的 Vanilla/OptiFine 和 Forge 已通过 OBF/SRG 聊天 hook 支持 `.help`、`.toggle`、`.modules`、`.profile` 和 `.lang`。CB 目前无法通过聊天栏执行这些本地命令。

CB 和其他未覆盖的客户端还需分别确认聊天入口及映射，接入后验证本地命令不会发往服务器、普通聊天能正常发送。详见[聊天命令 Hook](COMMAND_HOOKS.md)。

## 客户端与游戏版本覆盖未完整验证

- **影响范围：** CB 1.7.10、其他 Minecraft 版本以及 Lunar 新版尚未验证；映射、hook 命中、桥接和实际模块行为可能不兼容。这不表示这些目标已通过或必然失败。
- **临时办法：** 以已有记录的 1.8.9 客户端构建作为当前验证基线；未实测的版本组合不视为受支持。
- **跟踪方向：** 按目标构建核对映射、名称解析和 hook，并记录启动、HUD 与代表性功能的运行结果；见 [ROADMAP.md](ROADMAP.md) 的 M4/M5、[GAP_ANALYSIS.md](GAP_ANALYSIS.md) 的版本与客户端覆盖，以及 [RENDER_HOOKS.md](RENDER_HOOKS.md) 的入口映射。

## 并发 Gradle 构建偶发文件锁

- **影响范围：** 多个 Gradle 构建并发访问构建输出或缓存时，偶尔会因文件锁导致构建失败或无法继续；这是构建流程问题，不代表模块运行时故障。
- **临时办法：** 等待正在运行的构建结束，再串行重试失败任务，并保留具体报错以便定位锁定对象。
- **跟踪方向：** 复查并发构建任务对共享输出目录及 Gradle 缓存的访问，确认锁冲突来源后再决定是否隔离输出或调整任务调度；项目构建入口见 [DEVELOPMENT.md](DEVELOPMENT.md)。
