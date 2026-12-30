# 进世界人工验收清单（2026-12-30）

本清单用于收尾阶段无法自动化的真实客户端验证；离线校验与模拟进程测试不能替代以下项目。核对时按 [验证记录](VERIFICATION_LOG.md) 的格式记录客户端、构建、时间、PID、操作与截图。

## 1. 注入器与热注入链路

- [ ] 官方 CB 启动器 `CheatBreaker.exe` 进入 1.8.9 世界后，启动 `dist/AacInjector/AacInjector.exe`，确认识别到 CB 进程、注入成功状态、窗口焦点回到游戏。
- [ ] 官方 Lunar Home 启动 Lunar 1.8.9（带 `-XX:+DisableAttachMechanism`）后重复注入，确认原生 JVMTI attach 成功且游戏稳定。
- [ ] Vanilla 1.8.9 与 Forge + OptiFine 各完成一次注入/进世界冒烟。
- [ ] 保存 `aac_inject.log`/agent 日志中的阶段输出，确认无悬挂线程、错误弹窗或重复注入副作用。

## 2. Injector UI 与游戏内 UI 一致性

- [ ] 100% / 125% / 150% DPI 下检查 Injector 列表/空状态/滚动/注入中/成功/失败/重试条无裁剪；键盘 ↑/↓/Enter/F5/Esc 与鼠标滚轮/聚焦正常。
- [ ] 按 `~`（默认菜单键）打开 ClickGUI：确认分类栏、模块列表（滚轮）、右侧设置面板（滚轮分页 + “+N more”）正常；原有 10 个公共 `HIT_*` 交互区域无偏移。点击底部 `MENU: ~` 改键、右键/Delete 恢复默认并重启游戏确认持久化。
- [ ] 搜索、语言切换、Profile 切换、HUD 编辑模式、keybind 捕获（`ESC`/`Delete` 清为 `NONE`）正常；打开 ClickGUI 时角色不移动、镜头不转动。
- [ ] 对照 `ui/injector/reference/current_*.png`、`ui/clickgui/reference/current_smooth.png`、`ui/design-system/deliverables/index.html` 检查字体/间距/配色/AAC 品牌一致性。

## 3. 新增参数与渲染/HUD 接线

重点核对已接入桥接/渲染的高影响参数，并区分仍为 accessor-only 的项：

- [ ] ESP 系列：Player/Item/Storage/Block/Tracers/Projectiles/BedPlates/Nametags 的 color mode、far color、fade、distance/limit、through-walls/visibility、health/name/count/armor/border 等；核对 2D overlay 与 3D `WorldGl` 位置/深度一致。
- [ ] Chams/HitColor/Xray/BlockOverlay/ClearWater/InventoryBlur/Cape/FreeCam/FreeLook/Rearview/Trajectories 的模式、颜色、透明度、描边/填充、距离/范围/步进、相机手感与状态恢复。
- [ ] HUD 控件：Watermark、Coords/FPS/Ping、Clock、Compass、Armor/Potion、TextGui/ArrayList、Scoreboard（CUSTOM/custom title/max lines）、Keystrokes、Radar、TargetIndicator、ReachDisplay、DuelInfo、Friends 的 scale/font/offset/background/shadow/color mode 与内容更新。
- [ ] 模块深功能：AimAssist/SilentAura 目标过滤/旋转、AutoClicker/RightClicker 条件、AutoTool/AutoArmor/AutoTotem/Refill/InventoryManager/ChestStealer、Scaffold/BridgeAssist/MLG、ChatSpammer/Macros/ChatFilter（HIDE/CENSOR/REPLACE）/NameProtect/Friends。
- [ ] 记录仍只暴露 accessor 而未在画面生效的参数，避免把可调 UI 值误报为已生效行为。

## 4. CheatBreaker 186 行映射专项

- [ ] CB 聊天输出/发送、`.help` 等本地命令拦截、ChatFilter HIDE/CENSOR 显示。
- [ ] CB 护甲/药水/准星目标/HUD；`auto_armor`/`armor_switch`/`refill`/`inventory_manager` 窗口动作；AntiBot 过滤。
- [ ] CB 玩家/物品/容器/投射物/计分板数据源与 2D/3D ESP；Xray/Chams/HitColor；Blink/FakeLag 包队列与顺序。
- [ ] 记录 186 行映射中任何字段缺失时的安全降级行为（不崩溃、不误操作）。

## 5. 网络与稳定性

- [ ] 私有测试环境验证 `packetSend`/`packetCancel`/`packetReceive`/`chatReceive`、Blink/FakeLag 队列上限/释放/断线清空、重连/切世界行为。
- [ ] 长时运行（至少 10 分钟）检查 tick/帧时间、GL 状态残留、无日志暴涨或线程泄漏。
- [ ] 各端退出/禁用模块/切换世界后确认相机、Chams 状态、Xray 地形、披风/模糊/水体效果恢复原样。

## 6. 记录要求

每项填写：日期时间、客户端与构建、注入方式/日志路径、操作步骤、预期/实际、截图路径、问题单或备注。无法完成的项目明确标为“未验证”，不要以离线单测或模拟进程结果替代真实世界画面/操作结论。
