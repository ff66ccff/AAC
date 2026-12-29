# 已知问题

本文记录当前实现中仍存在的限制。模块注册表当前有 99 个模块（含 `duel_info` 和新增的 `no_click_delay`）；`en_us.json` 经 Python 解析实测有 436 个顶层 key，中英文资源均覆盖全部模块的名称和说明键。

## 世界 3D 绘制尚未完成

- **影响范围：** Xray、Chams、Block ESP、Storage ESP、Item ESP、Bed Plates、Trajectories 和 Hitboxes 尚未接入可执行的 3D 世界绘制。agent hook 管线和 `VanillaBridge` 的块/实体回调收集已经就绪，但不能据此认为这些效果已经在游戏世界中绘制。
- **现状：** HUD Tracers 属于屏幕空间绘制，不代表 3D 世界绘制已完成。
- **跟踪方向：** 完成稳定的世界绘制入口及实体、方块和方块实体数据接线，再逐项实现绘制与过滤；见 [RENDER_HOOKS.md](RENDER_HOOKS.md) 和 [GAP_ANALYSIS.md](GAP_ANALYSIS.md) 的 P1 清单。

## CB HUD 数据仍不完整，实体列表运行时内容待验证

- **已解决：** CB 的攻击、使用、前进和跳跃键位已实测通过；`CbBridge.ensureWorld()` 已将实体列表绑定到 `IlIIIIIlIIlIllIIIIllIIIll`，字段的静态依据见 [CB_WORLD_ENTITIES.md](CB_WORLD_ENTITIES.md)。
- **剩余风险：** 运行时实体列表可能为空，列表内容是否符合 ESP 所需语义，以及坐标和名称数据是否可用，仍需在 CB 中进入世界实测。`CbBridge` 的 armor、potions 数据目前会被清空；`targetName()` 返回 `null`、`targetHealth()` 返回 `-1.0`，`hasTarget()` 返回 `false`，因此对应 HUD 数据仍不可用。
- **临时办法：** CB 上暂不依赖 armor、potions、target 或 ESP 实体数据。
- **跟踪方向：** 在目标 CB 构建进入世界后检查列表是否为空及实体数据，再补齐 armor、potions 与目标查询。

## 本地聊天命令已可用，其他客户端仍有范围风险

- **已解决：** Minecraft 1.8.9 的 OBF/SRG 聊天 hook 已端到端执行本地 AAC 命令并拦截命令文本；`.help`、`.toggle`、`.modules`、`.profile` 和 `.lang` 均在该入口可用，普通聊天照常发送。
- **剩余风险：** CB 尚无聊天拦截接线，其他命名空间或客户端构建也未由此获得支持。
- **跟踪方向：** 为 CB 及其他目标分别确认聊天入口、映射和取消发送行为，并在对应客户端实测；实现细节见 [COMMAND_HOOKS.md](COMMAND_HOOKS.md)。

## 客户端与游戏版本覆盖未完整验证

- **影响范围：** CB 1.7.10、其他 Minecraft 版本以及 Lunar 新版尚未验证；映射、hook 命中、桥接和实际模块行为可能不兼容。这不表示这些目标已通过或必然失败。
- **临时办法：** 以已有记录的 1.8.9 客户端构建作为当前验证基线；未实测的版本组合不视为受支持。
- **跟踪方向：** 按目标构建核对映射、名称解析和 hook，并记录启动、HUD 与代表性功能的运行结果；见 [ROADMAP.md](ROADMAP.md) 的 M4/M5、[GAP_ANALYSIS.md](GAP_ANALYSIS.md) 的版本与客户端覆盖，以及 [RENDER_HOOKS.md](RENDER_HOOKS.md) 的入口映射。

## 并发 Gradle 构建偶发文件锁

- **影响范围：** 多个 Gradle 构建并发访问构建输出或缓存时，偶尔会因文件锁导致构建失败或无法继续；这是构建流程问题，不代表模块运行时故障。
- **临时办法：** 等待正在运行的构建结束，再串行重试失败任务，并保留具体报错以便定位锁定对象。
- **跟踪方向：** 复查并发构建任务对共享输出目录及 Gradle 缓存的访问，确认锁冲突来源后再决定是否隔离输出或调整任务调度；项目构建入口见 [DEVELOPMENT.md](DEVELOPMENT.md)。
