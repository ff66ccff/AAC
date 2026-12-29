# 已知问题

经 Python 核对，`Modules.ids()` 列出 99 个唯一模块 ID，`en_us.json` 和 `zh_cn.json` 各有 441 个顶层键，键名一致。

[客户端实测记录](VERIFICATION_LOG.md)覆盖启动、桥接和界面绘制。[核心微基准](BENCHMARKS.md)在独立 JVM 中运行。下列功能的游戏内表现仍需按[游戏内验证计划](IN_WORLD_TEST_PLAN.md)逐项确认。

## Xray 和 Chams 仍需进世界实测

- **Xray** 的 agent 侧已加入 `renderBlockCancel`，游戏侧由 `CoreBridge` 通过 `aac.blockCancel` 接入方块白名单判断。切换开关或修改设置后尚未自动重建区块。需在 Vanilla、Forge 和 Lunar 中分别检查白名单过滤、被包围矿石的显示，以及关闭后地形能否恢复。
- **Chams** 的 agent 侧已有实体渲染入口 `renderEntity` 和正常返回前的 `renderEntityReturn`。异常退出时不会触发返回通知。游戏侧仍需接入着色和渲染状态恢复，再进世界检查目标实体的颜色及后续实体和 HUD 是否受影响。详见[渲染 hook 记录](RENDER_HOOKS.md)。

## 3D 世界渲染尚未完整替代 2D 标记

`OverlayRenderer` 已实现 Block ESP（方块 ESP）、Search 和 Spawner Finder 的方块筛选与 2D 屏幕投影，标记位置和跟随效果仍待实测。要用 3D 世界渲染完整替代这些屏幕标记，还需在世界坐标中绘制轮廓和填充。Storage ESP、Item ESP、Bed Plates、Trajectories 和 Hitboxes 的 3D 绘制也尚未完成。

## 网络 hook 仅发送通知，数据包延迟尚未生效

Agent 已实现 [`packetSend` 和 `packetReceive`](NETWORK_HOOKS.md)。出站仅覆盖单参数 `sendPacket`，入站仅覆盖聊天包处理方法 `handleChat`。两处都只发出同步通知。`VanillaBridge` 只计算 Blink 的待处理数量和 FakeLag 的建议延迟，没有拦截、缓存或延后发送实际数据包。

## CheatBreaker（CB）1.8.9 仍需验证目标和聊天命令，补齐网络与渲染 hook

- `CbBridge` 已实现[准星目标字段](CB_TARGET_FIELDS.md)的绑定和读取。进世界后，需将准星依次对准空气、方块和不同实体，核对目标名称、生命值和距离是否正确更新或清空，并对照附近实体检查[实体列表](CB_WORLD_ENTITIES.md)及坐标。
- [CB 聊天 hook](CB_CHAT_HOOK.md) 已接入，实测日志确认了目标类插桩。`CbBridge.chat()` 仍为空，无法通过该方法显示命令反馈。仍需在聊天栏验证 `.help` 等本地命令是否被拦截、普通消息能否正常发送。
- CB 已有聊天发送入口和 HUD 回调，尚未接入通用网络包 hook 和方块、实体的世界渲染 hook。CB 也未安装 Xray 的方块取消回调。

## 其他版本和客户端尚未完成适配

现有实测限于 Minecraft 1.8.9 的 Vanilla、Forge + OptiFine、Lunar Client 和 CB 指定构建。CB 1.7.10、其他 Minecraft 版本、Fabric、Badlion、Feather 及其他 Lunar 和 Forge 构建仍需逐一核对映射、适配 hook 并实测。

## 并发 Gradle 构建偶发文件锁

多个构建同时访问共享输出目录或缓存时，偶尔会因文件锁而阻塞或失败。可等待当前构建结束，再按[开发指南](DEVELOPMENT.md)串行重试失败任务。若再次发生，保留报错中的锁文件路径和任务名，便于定位冲突。

## 仅经源码核对的功能

- [Panic 按键处理](WIRING_STATUS.md)已调用 `disableAllModules()` 关闭全部模块。
- AimAssist 的转向平滑逻辑已读取 `smooth_speed` 和 `max_step`。AutoClicker 的点击间隔抖动逻辑已读取 `jitter` 和 `jitter_mode`。
- `AacLog` 和 `AgentLog` 均检查 `aac.nolog` 文件日志开关。标准输出和内存事件记录另行控制，详见[日志范围核对](refs/ANTI_DETECTION_TECHNIQUES.md)。
