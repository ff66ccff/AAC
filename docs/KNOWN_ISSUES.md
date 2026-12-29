# 已知问题

经 Python 核对，`Modules.ids()` 列出 99 个唯一模块 ID，`en_us.json` 和 `zh_cn.json` 各有 441 个顶层键，键名一致。

## 热 attach 已通过，进世界后的画面仍待验证

Vanilla 与 Forge + OptiFine 的冷启动和热 attach 沿用 [README 历史记录](../README.md#当前状态)。2026-12-29（UTC+8）的两次热 attach 均通过，日志确认核心、桥接及 overlay 已初始化。

- [CB 2026.11.0](VERIFICATION_LOG.md#热-attach-实测cheatbreaker-189) 在 20:15–20:16（PID 73844）记录了 `retransformed 2 class(es)`，`ticks` 从 92 增至 289，`renders` 从 435 增至 1335。
- [Lunar](VERIFICATION_LOG.md#热-attach-实测lunar-client-189) 在 20:31–20:32（PID 20080）记录了 `retransformed 8 class(es)`，`ticks` 从 97 增至 297，`overlays` 从 1147 增至 3607，`renders=0`。

两次采样只确认了对应回调在运行。HUD、ClickGUI 首帧和 3D 画面仍需按[游戏内验证计划](IN_WORLD_TEST_PLAN.md)逐项核对。

## Xray 和 Chams 仍需进世界实测

- **[Xray](RENDER_HOOKS.md#xray-接线实现状态)** 的 agent 侧已加入 `renderBlockCancel`，游戏侧由 `CoreBridge` 通过 `aac.blockCancel` 接入方块白名单判断。切换开关或修改设置后尚未自动重建区块。需在 Vanilla、Forge 和 Lunar 中分别检查白名单过滤、被包围矿石的显示，以及关闭后地形能否恢复。
- **Chams** 已在 [VanillaBridge](../modules/aac-game/src/main/java/dev/aac/game/VanillaBridge.java) 接入 `renderEntity` 着色和 `renderEntityReturn` 清理。正常返回时按嵌套层级恢复颜色、纹理开关和多边形模式。异常退出不会触发返回通知，`finishChams` 只能在同线程后续 tick 或覆盖层回调中尝试清理。仍需检查后续实体和 HUD 是否残留着色。

## 3D 世界渲染尚未完整替代 2D 标记

`OverlayRenderer` 已实现 Block ESP（方块 ESP）、Search 和 Spawner Finder 的方块筛选与 2D 屏幕投影，标记位置和跟随效果仍待实测。要用 3D 世界渲染完整替代这些屏幕标记，还需在世界坐标中绘制轮廓和填充。Storage ESP、Item ESP、Bed Plates、Trajectories 和 Hitboxes 的 3D 绘制也尚未完成。

启用 AntiBot 后，`VanillaBridge.espTargets()` 会从 ESP 玩家列表中排除判定为机器人的目标。误判和漏判仍需进世界核对。CB 的实体列表未接入这项过滤。

## Blink 和 FakeLag 已接入出站队列，联机行为待验证

[网络包 hook](NETWORK_HOOKS.md) 在单参数 `sendPacket(Packet)` 入口先通知 `packetSend`，再执行 `packetCancel`。`packetReceive` 仅覆盖入站聊天 `handleChat`，同一聊天包跨线程处理时可能触发两次通知。

- `VanillaBridge` 只在客户端线程、连接有效且成功入队时取消原发送。Blink 与 FakeLag 共用一个最多容纳 512 个包的队列，同时命中时只排一次。队首满足两项释放条件后才按顺序重发。
- 队列已满时新包直接放行，可能比队内的包先发出。断线、切换世界或更换连接会清空旧队列。重发失败的包不会重试。
- 模拟连接测试无法确认真实客户端的调用线程、发包顺序或重连行为。Lunar 的 NAMED 候选是否命中也待联机核对。

## CheatBreaker（CB）1.8.9 仍需验证目标和聊天命令，补齐网络与渲染 hook

- `CbBridge` 已实现[准星目标字段](CB_TARGET_FIELDS.md)的绑定和读取。进世界后，需将准星依次对准空气、方块和不同实体，核对目标名称、生命值和距离是否正确更新或清空，并对照附近实体检查[实体列表](CB_WORLD_ENTITIES.md)及坐标。
- [CB 聊天 hook](CB_CHAT_HOOK.md) 已接入，实测日志确认了目标类插桩。`CbBridge.chat()` 仍为空，无法通过该方法显示命令反馈。仍需在聊天栏验证 `.help` 等本地命令是否被拦截、普通消息能否正常发送。
- CB 已有聊天发送入口和 HUD 回调，尚未接入通用网络包 hook 和方块、实体的世界渲染 hook。CB 也未安装 Xray 的方块取消回调。

## 其他版本和客户端尚未完成适配

现有实测限于 Minecraft 1.8.9 的 Vanilla、Forge + OptiFine、Lunar Client 和 CB 指定构建。CB 1.7.10、其他 Minecraft 版本、Fabric、Badlion、Feather 及其他 Lunar 和 Forge 构建仍需逐一核对映射、适配 hook 并实测。

## 并发 Gradle 构建偶发文件锁

多个构建同时访问共享输出目录或缓存时，偶尔会因文件锁而阻塞或失败。可等待当前构建结束，再按[开发指南](DEVELOPMENT.md)串行重试失败任务。若再次发生，保留报错中的锁文件路径和任务名，便于定位冲突。

## 属性键仍为明文，微基准复测有波动

- [反检测审计](ANTI_DETECTION_AUDIT.md#7-agent-jar-扫描结果2026-12-29)记录的 JAR 扫描发现 8 个不同的明文属性键，共 20 处命中。默认模式返回 0，`--strict` 返回 1。当前[源码](../modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java)仍含明文属性键，混淆尚未完成。该次计数只适用于受检 JAR，无法据此判断反作弊检测效果。
- [核心微基准](BENCHMARKS.md)的模块 tick 耗时在两次复测中均比基线高出 20% 以上，启用阈值检查时脚本返回 1。单轮测量波动较大，游戏内帧时间仍需另测。
- 五个参考仓库的静态审计和许可记录见[参考项目](REFERENCES.md)与[专题文档](refs/)，客户端表现仍以实测为准。

## 仅经源码核对的功能

- [Panic 按键处理](WIRING_STATUS.md)已调用 `disableAllModules()` 关闭全部模块。
- AimAssist 的转向平滑逻辑已读取 `smooth_speed` 和 `max_step`。AutoClicker 的点击间隔抖动逻辑已读取 `jitter` 和 `jitter_mode`。
- `AacLog` 和 `AgentLog` 均检查 `aac.nolog` 文件日志开关。标准输出和内存事件记录另行控制，详见[日志范围核对](refs/ANTI_DETECTION_TECHNIQUES.md)。
