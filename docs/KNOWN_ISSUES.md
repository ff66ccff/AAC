# 已知问题

本文记录当前源码与跟踪文档中的限制，并注明相关现状；各问题项均未标记为已修复。渲染与 HUD 状态按 `OverlayRenderer.java`、`CbBridge.java` 及相关 hook 文档核对。英文语言文件当前有 431 个顶层 key，模块注册表当前有 97 个模块。

## 世界空间渲染尚未接入

- **影响范围：** Xray、Chams、Block ESP、Storage ESP、Item ESP、Bed Plates、Trajectories 和 Hitboxes 尚无世界渲染 hook，因而不能在 3D 世界中实现各自的绘制或过滤效果；目前只有核心逻辑/模型，尚无对应的游戏侧世界渲染接线。现有可用的相关绘制限于 HUD 侧 ESP：`tracers` 从实体目标数据做 2D 投影并绘制屏幕线条；这不等于世界空间渲染已接通。
- **临时办法：** 需要实体提示时可启用现有 HUD Tracers；其余上述效果目前没有等价的临时启用方式。
- **跟踪方向：** 按 [RENDER_HOOKS.md](RENDER_HOOKS.md) 建立稳定的世界绘制点及所需实体、方块和方块实体数据入口，再逐个接入模块；优先级和模块清单见 [GAP_ANALYSIS.md](GAP_ANALYSIS.md) 的 P1。

## HUD 显示门控现状

- **现状：** `OverlayRenderer.hudVisible` 在非编辑器模式按对应模块开关门控 HUD 组件；模块关闭时不绘制，启用时按对应组件逻辑绘制。HUD 编辑器模式始终显示全部组件，便于拖动和布局，这是设计行为。

## CB HUD 与目标数据不完整，实体列表字段待确认

- **影响范围：** `CbBridge` 的 `espTargets()` 依赖反射枚举实体列表，列表字段及运行时返回内容仍待实机确认；列表为空或绑定失败会影响 CB 上的 HUD Tracers。CB 的 armor、potions 模型会被清空，目标名称和生命值返回空值/无效值，`hasTarget()` 返回 `false`，所以对应盔甲、药水和目标 HUD 数据不可用。这里描述的是 CB 桥；不能据此推断 Vanilla 桥也返回空。
- **临时办法：** 在 CB 上暂不依赖盔甲、药水、准星目标信息或基于实体列表的 ESP 数据；可在已验证的其他环境核对这些 HUD 项。
- **跟踪方向：** 在目标 CB 构建上确认实体列表字段、枚举结果和目标属性读取，再补齐 `CbBridge` 的 `fillArmor`、`fillPotions` 与目标查询；任务方向见 [GAP_ANALYSIS.md](GAP_ANALYSIS.md) 的 CB/P0 清单。

## 聊天命令拦截仍在方案阶段

- **影响范围：** `.toggle` 等 AAC 命令尚未从聊天发送路径拦截并分发；不能依赖在游戏聊天栏输入命令时执行 AAC 操作并阻止文本发往服务器。
- **临时办法：** 使用 ClickGUI 或现有按键绑定切换模块，不要把聊天输入当作已接通的命令入口。
- **跟踪方向：** 按 [COMMAND_HOOKS.md](COMMAND_HOOKS.md) 完成 `sendChatMessage` 入口的参数传递、条件返回及运行时分发，然后验证普通聊天放行和 AAC 命令拦截。

## 客户端与游戏版本覆盖未完整验证

- **影响范围：** CB 1.7.10、其他 Minecraft 版本以及 Lunar 新版尚未验证；映射、hook 命中、桥接和实际模块行为可能不兼容。该限制不表示这些目标已通过或必然失败。
- **临时办法：** 将 1.8.9 已记录的客户端构建作为当前验证基线；在未完成目标环境实测前，不依赖上述版本组合运行功能。
- **跟踪方向：** 按目标构建核对映射、名称解析和 hook，并记录启动、HUD 与代表性功能的运行结果；见 [ROADMAP.md](ROADMAP.md) 的 M4/M5、[GAP_ANALYSIS.md](GAP_ANALYSIS.md) 的版本与客户端覆盖，以及 [RENDER_HOOKS.md](RENDER_HOOKS.md) 的入口映射。

## 并发 Gradle 构建偶发文件锁

- **影响范围：** 多个 Gradle 构建并发访问构建输出或缓存时，偶尔会因文件锁导致构建失败或无法继续；这是构建流程问题，不代表模块运行时故障。
- **临时办法：** 先等待正在运行的构建结束，再串行重试失败任务；保留具体报错以判断锁定对象和来源。
- **跟踪方向：** 复查并发构建任务对共享输出目录及 Gradle 缓存的访问，确认锁冲突来源后再决定是否隔离输出或调整任务调度；项目构建入口见 [DEVELOPMENT.md](DEVELOPMENT.md)。
