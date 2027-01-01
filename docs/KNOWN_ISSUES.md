# 已知问题

`Modules.ids()` 列出 99 个唯一模块 ID；`en_us.json` 和 `zh_cn.json` 各有 784 个顶层键，键名集合一致。接线以当前源码为准，客户端实测以验证记录为准。

## 注入已有通过记录，游戏内验证仍待完成

2026-12-29（UTC+8），以下两次热 attach 均通过，日志确认核心、桥接和 overlay 已初始化：

- [CheatBreaker（CB）1.8.9，构建 2026.11.0](VERIFICATION_LOG.md#热-attach-实测cheatbreaker-189)：20:15–20:16 重转换 2 个类，`ticks` 从 92 增至 289，`renders` 从 435 增至 1335。
- [Lunar Client 1.8.9](VERIFICATION_LOG.md#热-attach-实测lunar-client-189)：20:31–20:32 重转换 8 个类，`ticks` 从 97 增至 297，`overlays` 从 1147 增至 3607，`renders` 为 0。

回调计数不能确认画面。进世界后的 HUD、ClickGUI 首帧和 3D 渲染仍待按[游戏内验证计划](IN_WORLD_TEST_PLAN.md)核对。Vanilla 和 Forge + OptiFine 的冷启动与热 attach 已有[历史通过记录](VERIFICATION_LOG.md#四客户端注入实测历史)，当前代码仍需用新构建回归这两条路径。

## 渲染接线与剩余缺口

- **[Xray](RENDER_HOOKS.md)**：Vanilla、Forge、Lunar 与 CB 已有 `renderBlockCancel` 接线，按方块白名单决定是否跳过原渲染。切换开关或修改设置后尚不会自动重建区块；白名单过滤、被包围矿石的显示和关闭后的地形恢复均待进世界核对。
- **Chams / HitColor**：`VanillaBridge` 与 CB 的 `renderEntity` 入口保存并应用单次可见着色，在 `renderEntityReturn` 正常返回时恢复颜色、纹理开关和多边形模式；异常退出依赖后续 tick/覆盖层兜底。仍需实测后续实体与 HUD 是否受影响。
- **方块标记**：Block ESP、Search 和 Spawner Finder 已在 `OverlayRenderer` 中筛选方块并投影为 2D 屏幕标记；CB 已接入方块记录数据源。位置跟随与 CB 数据完整性待实测。
- **3D 渲染**：Storage/Item ESP、Bed Plates、Trajectories、Hitboxes、Block Overlay、Projectiles 的世界空间绘制已通过 `renderWorldPass` + `WorldGl` 实现；**画面、深度关系、坐标偏移和 GL 状态恢复仍待进世界实测**。CB 已通过 174 行映射接入 Item/Storage/Projectiles/Scoreboard 数据源，但同样待进世界实测画面。
- **AntiBot**：启用后 Vanilla 与 CB ESP 都会按已收集事实过滤玩家；CB 已接入 `ticksExisted` 与玩家列表 ping，缺失字段使用安全默认值。过滤结果待实测。
- **相机与后期类模块**：`freecam`/`freelook`/`rearview` 已用临时相机实体切换 `renderViewEntity` 并恢复，但未拦截出站包；`clear_water` 依赖临时相机实体获得水下呼吸分支，雾密度最低为原版 0.01；`inventory_blur` 使用 framebuffer 降采样近似模糊，CB/无 FBO 时回退暗化；`cape` 依赖本地玩家 `NetworkPlayerInfo`（离线/本地世界可能为空）。以上均待进世界手测。

## 网络包队列已接线，联机行为待验证

[网络 Hook](NETWORK_HOOKS.md) 在单参数 `sendPacket(Packet)` 入口先通知 `packetSend`，再执行 `packetCancel`。`packetReceive` 覆盖入站聊天 `handleChat`，同一聊天包跨线程处理时可能触发两次通知。Vanilla/Forge/Lunar 与 CB 均已有对应 Hook 与映射。

`VanillaBridge` 与 `CbBridge` 只在客户端线程、连接有效且成功入队时取消原发送。Blink 和 FakeLag 共用最多 512 个包的队列；同时命中只入队一次，队首的等待条件全部解除后才按顺序重发。满队列会放行新包，可能先于队内的包发出。断线、切换世界或更换连接会清空旧队列，重发失败的包不重试。真实客户端的调用线程、发包顺序、重连行为和 Lunar 的 NAMED 目标是否命中仍待联机验证。

## CheatBreaker 1.8.9 的游戏内验证与接线缺口

- **准星目标**：2026.11.0/12.3 的 [hitResult 字段](CB_TARGET_FIELDS.md#实现状态)已有静态映射，`CbBridge` 已接入字段绑定和读取。仍需进世界确认瞄准空气、方块和实体时的实际命中结果，以及目标名称、生命值和距离能否正确更新或清空。[实体列表](CB_WORLD_ENTITIES.md)及坐标也待核对。
- **聊天**：[聊天发送 Hook](CB_CHAT_HOOK.md) 已有目标类插桩记录；`CbBridge.chat()` 已通过 `EntityPlayerSP#addChatMessage` 输出，`sendChat()` 通过 `sendChatMessage` 发送，ChatSpammer 已接线。仍需从聊天栏端到端确认 `.help` 等本地命令是否被处理并拦截、普通消息是否正常发送。
- **盔甲和药水**：[`CbBridge` 已接入 HUD 数据读取](CB_ARMOR_POTIONS.md#运行时实测补充已接入-cbbridge)，填入装备及剩余耐久、药水效果及剩余时间；进世界后的 HUD 显示和更新待实测。
- **背包、护甲更换和 Refill**：`manageInventory()` 已绑定 CB 窗口点击方法；`auto_armor`/`armor_switch` 选择更优盔甲 shift-click，`refill` 已实现从主背包到快捷栏的补货，`inventory_manager` 已实现垃圾丢弃与整理；所有点击都校验屏幕/容器一致、光标为空与槽位身份。窗口槽映射、实际装备交换/冷却和物品安全仍需进世界验证。
- **ChatFilter 入站过滤**：核心 `ChatFilterModule` 支持 `HIDE` 和 `CENSOR`；Vanilla/Forge/Lunar 与 CB 已接入 `chatReceive`。CB 的 `CENSOR` 已通过 `S02PacketChat.chatComponent` 改写为 `ChatComponentText` 实现（失败回退取消/HIDE）；Vanilla/Forge/Lunar 当前仍仅支持 `HIDE` 取消。CB 聊天输入、本地命令拦截、普通消息发送与 CENSOR 显示仍需端到端验证。
- **网络与世界渲染**：CB 已接入网络 `packetSend/packetCancel/packetReceive/chatReceive`、`renderBlock`/`renderBlockPos`/`renderBlockCancel`、`renderEntity`/`renderEntityReturn`、`worldRender` Hook，以及 `EntityItem`/`ItemStack`/注册表、`loadedTileEntityList`/容器 TileEntity、投射物类、`worldScoreboard`/Score/Objective 映射，支持 Item/Storage/Projectiles/Scoreboard 数据与方块记录/Xray/Chams/3D 消费端。Item 数量未追加到标签（`EspTarget` 无 count 字段）、尺寸用安全回退值、陷阱箱按普通箱分类；均待进世界实测。

## 其他版本、属性键和构建问题

- 现有客户端实测限于 1.8.9 的 Vanilla、Forge + OptiFine、Lunar 和 CB 2026.11.0。CB 1.7.10、其他 Minecraft 版本、Fabric、Badlion、Feather 以及其他 Lunar、Forge 或 CB 构建仍需单独核对映射和验证。
- [Hooks](../modules/aac-agent/src/main/java/dev/aac/agent/Hooks.java) 和 [BytecodePatcher](../modules/aac-agent/src/main/java/dev/aac/agent/BytecodePatcher.java) 的内部回调属性键去明文已完成，改为运行时构造。扫描记录中的 7 条配置属性命中（含重复使用的键）均按已接受项处理，不再作为待解决项；不再把内部回调键列为未解决的明文问题。配置属性为 `aac.home`（2 处）、`aac.nolog`（2 处）、`aac.extendClassPath`、`aac.cbprobe` 和 `aac.debug`；链接的[审计记录](ANTI_DETECTION_AUDIT.md#7-agent-jar-扫描结果2026-12-29)保留扫描明细和历史数字。
- 并发 Gradle 构建偶发文件锁。遇到锁冲突时，等正在运行的构建结束后串行重试，并保留锁文件路径和失败任务名，见[排障说明](TROUBLESHOOTING.md#8-并发-gradle-构建遇到文件锁)。

## 已实现或已有记录的辅助项

- `-Daac.nolog=true` 已接入 `AgentLog` 和 `AacLog`，只控制文件日志；Panic 按键判定触发后已调用 `disableAllModules()`，实际按键行为仍待验证。
- AimAssist 的转向平滑已读取 `smooth_speed` 和 `max_step`，AutoClicker 的点击间隔抖动已读取 `jitter` 和 `jitter_mode`，见[源码审计](ANTI_DETECTION_AUDIT.md#aac-当前调用链的核对结果)。
- [核心微基准](BENCHMARKS.md)已有基线和两轮复测记录。模块 tick 耗时分别比新基线高 28.33% 和 86.29%，启用阈值检查的第二轮返回 1；游戏内帧时间未由该基准测量。
- 五个参考仓库已有[静态审计和许可记录](REFERENCES.md#参考项目清单)。

## 原生热注入现状（2026-12-30）

- `tools/native_inject.py` / `tools/native_injector/` 已实现 JNI+JVMTI 原生注入（`AacAgent.nativeAttach/nativeWarmup/nativeTransform`），在 `-XX:+DisableAttachMechanism` 最小 JVM 与真实 CB 2026.12.3（Java 25，离线脚本进程）验证通过；`attach_agent.py` 在 Attach 被拒绝时自动回退。
- 尚待验证：Lunar Home 官方启动器（Java 17 + Genesis 自定义加载器）与 CB 官方启动器进程实机；离线 `run_lunar_1889.py` 当前因 Lunar 缓存 Mixin 目标缺失无法启动（非 AAC 问题）。
- 可观察痕迹：追加 bootstrap 会触发 JVM 的 `Sharing is only supported for boot loader classes...` 警告，DLL 常驻目标进程。详见 [NATIVE_INJECTION.md](NATIVE_INJECTION.md)。

## Item/Storage ESP Overlay（2026-12-30）

`OverlayRenderer.itemStorageMarkers` 已接入 `item_esp` / `storage_esp` 的 2D 投影、标签与 tracer；`ItemEspModel.shouldShow` 现同时接受 `minecraft:diamond` 与 `diamond`（`ItemEspModel.key`）。CB 已通过 174 行映射提供 Item/Storage/Projectiles/Scoreboard 数据源。**进世界画面实测未完成**。

## worldRender 3D 通道（2026-12-30）

`renderWorldPass` hook 与 `WorldGl` 已实现 Storage/Item ESP 3D、Hitboxes、Trajectories、Block Overlay、Projectiles 的 3D 绘制及 BedPlates 投影标签，单测覆盖 HookPlan 目标与投影逻辑；CB 也已接入 `renderWorldPass`/`renderEntity`/`renderBlock` Hook。**进世界 GL 画面、区块重建后的 Xray、Chams/HitColor 实际着色、相机模块手感与 GL 状态恢复均未实机验证**，Offscreen/透视深度与坐标偏移需实机确认。

## 渲染快照与可见性接线进展（2026-12-30，12zx 增量 1-2）

- 新增 `RenderFacts`/`RenderRequest`/`EspTarget`/`HudSource` 元数据与 `WorldMarkers` 共享世界绘制路径；Vanilla 与 CB 现共用深度/limit/颜色/淡出/tracer 逻辑。
- 已接入：Item/Storage 的 stack count/name 与容器打开判定、BedPlates 距离/缩放/透明度/描边、BlockESP 方块列表（含 block state）、Projectiles fireball/命名 trident 过滤、Tracers/PlayerESP 玩家过滤与 health ratio、Nametags 血量/护甲/物品/边框/描边、Hitbox 深度/填充、2D overlay 可选 LOS/可见性读取；Vanilla 自玩家仅在 FreeCam/Rearview 分离相机时显示，CB 未知血量/护甲值不编造。
- 已继续接入 HUD anchors（保留 HUD 编辑器保存位置优先）、指南针条/刻度/目标标记、TargetIndicator 小数与方向格式化、Armor 耐久着色（12zx 增量 3）。PotionStatus 现支持 ICON 模式（颜色色块+文字）、POTION/RAINBOW/STATIC 配色（Potion 液体色来自 `Potion.getLiquidColor`，未知效果按名称回退）；Chams 支持 `fill=false`/`outline` 线框模式、`outline_width` 线宽与 GL 线宽恢复（单次 pass 下 fill 与 outline 同时开启时以线框优先，受现有 renderEntity 单入口限制）。AutoClicker `weapon_only`/`break_blocks` 与 RightClicker `blocks_only`/`inventory_cps` 已通过 `GameApi` 上下文能力接入（Vanilla 读取手持剑/斧/方块、`PlayerControllerMP.isHittingBlock` 与容器界面；CB 读取武器/物品栏）。仍待配合渲染实现或数据的参数：Cape scale/color/sway、FreeCam 附加项、背包移动模式、附魔扫描等。详见后续 HANDOFF/人工进世界清单。

## 模块参数扩充后的接线范围（2026-12-30）

- 99 个注册模块 + `MisplaceModule` 的参数已按 RavenXD/LiquidBounce 扩充到 1032 次 `Setting.*` 调用、435 个不同 setting ID，均有中英文 `setting.<id>` 标签与单测/默认值保护。
- Combat/Movement/Inventory/World/HUD 的核心判定参数（范围、延迟、概率、阈值、过滤、条件、冷却、目标/物品筛选等）多数已直接接入模块决策；部分 HUD/渲染的布局样式参数（anchor/offset/font_size/background/shadow、颜色模式、淡出/上限/描边等）当前以 accessor 暴露，需由 `VanillaBridge`/`OverlayRenderer`/`CbBridge` 后续消费；这些参数可在 ClickGUI 调整并保存，但实际渲染效果仍以已接线部分为准，需进世界逐项确认。

## UI 与功能收尾状态（2026-12-30）

- 注入器 UI 已按 Astra 概念完成 520x578 紧凑 AAC 卡片改造并通过真实 GUI/CLI/截图验证；ClickGUI 已采用 Astra 隔离目录重构版（左侧分类栏 + 单列模块列表 + 设置检查器），Gradle 与 `check_all.py` 通过。
- 99 个注册模块均已有入口；完整限制与待手测项见 [WIRING_STATUS](WIRING_STATUS.md) 与 [IN_WORLD_TEST_PLAN](IN_WORLD_TEST_PLAN.md)。
