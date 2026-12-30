# AAC 功能矩阵

Vape V4 和 Drip Lite 列中的 ✓ 表示参考资料列出了该功能，— 表示表中未记录。AAC 列中的 ✓ 表示功能已纳入项目范围，实际进度见“实现状态”列。

## 实现状态说明

下表共 **107 条功能**，其中 **106 条已实现核心逻辑、模型或配置功能**（✅），**1 条仍在规划**（OBS-Proof Visuals）。各类分别为 Combat 19 条、Movement 14 条、Render 26 条、World / Utility 12 条、Inventory 12 条、Legit / HUD 24 条。

功能分类沿用对照表。[Modules.java](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 的 `createAll()` 与 `ids()` 对应 **99 个注册模块**，按源码分为 Combat 18 个、Movement 16 个、Render 25 个、Inventory 14 个、World 8 个、HUD 18 个。

- **101 条功能**覆盖全部 99 个注册 ID。Coords 和 FPS 共用 `coords_fps`，Arrows 和 Projectiles 共用 `projectiles`。
- **Misplace** 已实现方块放置判断，尚未注册到 `Modules.java`，不计入上述 99 个模块。
- **3 条模型功能**为 Outline ESP、ESP Box 和 Target Info。另有 **1 条配置功能** Profiles，由 `RootState` 和 `ProfileStore` 提供。

## 游戏桥接说明

按[接线状态](WIRING_STATUS.md)逐个核对注册 ID，**99 个注册模块均已有游戏入口，待接线为 0**（原 13 项已补齐，含共用 `coords_fps`、`projectiles` 的对应功能）。Misplace、3 条模型功能、Profiles 和 OBS-Proof Visuals 另计。

“已接线”只说明至少一种客户端有调用或绘制入口。部分设置和数据源仍有缺口，例如坐标控件尚未显示 FPS。各项实测范围见[验证记录](VERIFICATION_LOG.md)。

- **渲染**　Vanilla、Forge、Lunar 与 CB 已接入 `worldRender` 3D 通道及 `renderBlock`/`renderEntity` 相关 Hook。Vanilla/Forge/Lunar 的 Item/Storage ESP 具备 2D 覆盖层与 3D 包围框；Hitboxes、Trajectories、Block Overlay、Projectiles 走 3D 绘制，Bed Plates 投影标签。已有[渲染单测记录](RENDER_HOOKS.md)，画面、深度、坐标偏移与 GL 状态恢复待进世界实测。
- **CheatBreaker**　[2026.12.3 重映射](CB_REMAP_2026_12_3.md)已扩展到 174 行（57 类/117 成员）并通过映射校验。CB 已接入聊天输出/发送、Refill/InventoryManager、AntiBot 事实、网络 Hook、方块/实体/世界渲染 Hook、Xray/Chams/HitColor、方块记录，以及 Item/Storage/Projectiles/Scoreboard 数据源与 CENSOR 改写映射。运行画面与联机行为待手测。
- **客户端回归**　[原生热注入](NATIVE_INJECTION.md)已在最小 JVM 和 CB 离线脚本进程验证。Lunar Home、CB 官方启动器实机回归及 Vanilla/Forge 新代码回归仍待完成。

## 功能列表

| Category | Feature | Vape V4 | Drip Lite | AAC | 实现状态 |
|---|---|:---:|:---:|:---:|:---:|
| Combat | Aim Assist | ✓ | ✓ | ✓ | ✅ 已接线（modules/aim_assist） |
| Combat | Auto Clicker | ✓ | ✓ | ✓ | ✅ 已接线（modules/auto_clicker） |
| Combat | Reach | ✓ | ✓ | ✓ | ✅ 已接线（modules/reach） |
| Combat | Velocity | ✓ | ✓ | ✓ | ✅ 已接线（modules/velocity） |
| Combat | Hit Select | ✓ | ✓ | ✓ | ✅ 已接线（modules/hit_select） |
| Combat | Sprint | ✓ | ✓ | ✓ | ✅ 已接线（modules/sprint） |
| Combat | W-Tap | ✓ | ✓ | ✓ | ✅ 已接线（modules/w_tap） |
| Combat | Sprint Reset | — | ✓ | ✓ | ✅ 已接线（modules/sprint_reset） |
| Combat | Auto Weapon | — | — | ✓ | ✅ 已接线（modules/auto_weapon） |
| Combat | Silent Aura | ✓ | — | ✓ | ✅ 已接线（modules/silent_aura） |
| Combat | Triggerbot | — | ✓ | ✓ | ✅ 已接线（modules/triggerbot） |
| Combat | Backtrack | ✓ | ✓ | ✓ | ✅ 已接线（modules/backtrack） |
| Combat | Lag Range | — | ✓ | ✓ | ✅ 已接线（modules/lag_range） |
| Combat | Jump Reset | — | — | ✓ | ✅ 已接线（modules/jump_reset） |
| Combat | Auto Block | — | — | ✓ | ✅ 已接线（modules/auto_block） |
| Combat | Hitboxes | — | ✓ | ✓ | ✅ 已接线（modules/hitboxes；3D 包围框，仅绘制，待进世界实测） |
| Render | Pitch Lock | — | — | ✓ | ✅ 已接线（modules/pitch_lock） |
| Combat | Anti-Bot | — | ✓ | ✓ | ✅ 已接线（modules/anti_bot；仅过滤 VanillaBridge 的 ESP 玩家列表） |
| Combat | No Hit Delay | — | ✓ | ✓ | ✅ 已接线（modules/no_hit_delay） |
| Combat | Right Clicker | — | ✓ | ✓ | ✅ 已接线（modules/right_clicker） |
| Movement | Strafe | — | ✓ | ✓ | ✅ 已接线（modules/strafe） |
| Movement | Fake Lag / Blink | ✓ | ✓ | ✓ | ✅ 已接线（modules/fake_lag；出站队列，联机时序待验证） |
| Movement | Blink | — | — | ✓ | ✅ 已接线（modules/blink；出站队列，联机时序待验证） |
| Movement | Timer | — | ✓ | ✓ | ✅ 已接线（modules/timer） |
| Movement | No Slow | — | — | ✓ | ✅ 已接线（modules/no_slow） |
| Movement | No Jump Delay | — | ✓ | ✓ | ✅ 已接线（modules/no_jump_delay） |
| Movement | Bridge Assist | — | ✓ | ✓ | ✅ 已接线（modules/bridge_assist） |
| Movement | Anti-Fireball | ✓ | — | ✓ | ✅ 已接线（modules/anti_fireball） |
| Movement | Anti-AFK | ✓ | — | ✓ | ✅ 已接线（modules/anti_afk） |
| Movement | Block-In | ✓ | — | ✓ | ✅ 已接线（modules/block_in） |
| Movement | Auto-Pearl | ✓ | — | ✓ | ✅ 已接线（modules/auto_pearl） |
| Movement | Anti Void | — | — | ✓ | ✅ 已接线（modules/anti_void） |
| Movement | No Fall | — | — | ✓ | ✅ 已接线（modules/no_fall） |
| Movement | Safe Walk | — | — | ✓ | ✅ 已接线（modules/safe_walk） |
| Render | Player ESP | ✓ | ✓ | ✓ | ✅ 已接线（modules/player_esp；2D 方框） |
| Render | Block ESP | — | ✓ | ✓ | ✅ 已接线（modules/block_esp；2D 方块标记） |
| Render | Outline ESP | — | ✓ | ✓ | ✅ 模型（modules/aac-core/src/main/java/dev/aac/core/modules/render/BoxOutlineModel.java） |
| Render | Search | ✓ | — | ✓ | ✅ 已接线（modules/search；2D 方块标记） |
| Render | Name Tags | ✓ | ✓ | ✓ | ✅ 已接线（modules/nametags；2D 标签） |
| Render | Tracers | ✓ | ✓ | ✓ | ✅ 已接线（modules/tracers；屏幕空间绘制） |
| Render | Storage ESP | ✓ | — | ✓ | ✅ 已接线（modules/storage_esp；2D 覆盖层与 3D 包围框，待进世界实测） |
| Render | ESP Box | ✓ | — | ✓ | ✅ 模型（modules/aac-core/src/main/java/dev/aac/core/modules/render/BoxOutlineModel.java） |
| Render | Anti-Debuff | ✓ | — | ✓ | ✅ 已接线（modules/anti_debuff；药水 HUD 过滤） |
| Render | Arrows | ✓ | — | ✓ | ✅ 已接线（modules/projectiles；2D/3D 投射物标记，Vanilla/CB 均已接线，待进世界实测） |
| Render | Chams | ✓ | ✓ | ✓ | ✅ 已接线（modules/chams；可见部分单次着色，待进世界实测） |
| Render | Fullbright | ✓ | — | ✓ | ✅ 已接线（modules/fullbright） |
| Render | X-Ray | ✓ | — | ✓ | ✅ 已接线（modules/xray；方块过滤，设置变化后尚未自动重建区块） |
| Render | Item ESP | ✓ | — | ✓ | ✅ 已接线（modules/item_esp；2D 覆盖层与 3D 包围框，待进世界实测） |
| Render | Cape | ✓ | — | ✓ | ✅ 已接线（modules/cape；`NetworkPlayerInfo.locationCape` 纹理覆写，离线/无 playerInfo 跳过） |
| Render | Projectiles | ✓ | — | ✓ | ✅ 已接线（modules/projectiles；2D/3D 投射物拖尾/框，Vanilla/CB 均已接线） |
| Render | Spawner Finder | ✓ | — | ✓ | ✅ 已接线（modules/spawner_finder；2D 方块标记） |
| Render | Trajectories | ✓ | ✓ | ✓ | ✅ 已接线（modules/trajectories；3D 预测折线或采样点，待进世界实测） |
| Render | Bed Plates | — | ✓ | ✓ | ✅ 已接线（modules/bed_plates；2D 床标签投影，待进世界实测） |
| Render | Target Indicator | — | ✓ | ✓ | ✅ 已接线（modules/target_indicator；CB 已接入目标读取，待进世界实测） |
| Render | OBS-Proof Visuals | — | ✓ | ✓ | 规划（注册表中暂无对应模块） |
| Render | Radar | ✓ | — | ✓ | ✅ 已接线（modules/radar） |
| Render | Rearview | ✓ | — | ✓ | ✅ 已接线（modules/rearview；临时相机实体后视，待进世界实测） |
| Render | Text GUI | ✓ | — | ✓ | ✅ 已接线（modules/text_gui） |
| Legit / HUD | Watermark | ✓ | — | ✓ | ✅ 已接线（modules/watermark） |
| Legit / HUD | Scoreboard | ✓ | — | ✓ | ✅ 已接线（modules/scoreboard；Vanilla/CB 侧边栏读取与 HUD 绘制） |
| Render | Target Info | ✓ | — | ✓ | ✅ 模型（modules/aac-core/src/main/java/dev/aac/core/modules/hud/TargetInfoModel.java） |
| World / Utility | Auto Tool | ✓ | — | ✓ | ✅ 已接线（modules/auto_tool） |
| World / Utility | Chest Stealer | — | ✓ | ✓ | ✅ 已接线（modules/chest_stealer） |
| World / Utility | Fast Place | — | ✓ | ✓ | ✅ 已接线（modules/fast_place） |
| World / Utility | FreeCam | ✓ | — | ✓ | ✅ 已接线（modules/freecam；临时相机实体与 WASD 移动，待进世界实测） |
| World / Utility | MLG | ✓ | — | ✓ | ✅ 已接线（modules/mlg） |
| World / Utility | Fast Break | — | ✓ | ✓ | ✅ 已接线（modules/fastbreak） |
| World / Utility | Scaffold | ✓ | — | ✓ | ✅ 已接线（modules/scaffold） |
| World / Utility | Misplace | — | ✓ | ✓ | ✅ 核心逻辑已实现，待桥接（`MisplaceModule`，ID `misplace`，类别 `WORLD`，尚未注册） |
| World / Utility | Panic | ✓ | — | ✓ | ✅ 已接线（modules/panic） |
| World / Utility | Weather Changer | — | — | ✓ | ✅ 已接线（modules/weather_changer） |
| World / Utility | Auto Respawn | — | — | ✓ | ✅ 已接线（modules/auto_respawn） |
| World / Utility | Auto Reconnect | — | — | ✓ | ✅ 已接线（modules/auto_reconnect） |
| Inventory | Auto Armor | ✓ | — | ✓ | ✅ 已接线（modules/auto_armor；CB 换甲结果待手测） |
| Inventory | Auto Heal | ✓ | — | ✓ | ✅ 已接线（modules/auto_heal） |
| Inventory | Inv Cleaner | ✓ | — | ✓ | ✅ 已接线（modules/inventory_cleaner） |
| Inventory | Throw Debuff | ✓ | — | ✓ | ✅ 已接线（modules/throw_debuff） |
| Inventory | Throw Pot | ✓ | ✓ | ✓ | ✅ 已接线（modules/throw_pot） |
| Inventory | Inventory Manager | ✓ | — | ✓ | ✅ 已接线（modules/inventory_manager；Vanilla/CB 垃圾丢弃与整理，待手测） |
| Inventory | Armor Switch | ✓ | — | ✓ | ✅ 已接线（modules/armor_switch；CB 换甲结果待手测） |
| Inventory | Refill | ✓ | ✓ | ✓ | ✅ 已接线（modules/refill；VanillaBridge 已接入，CB 尚无补货动作） |
| Inventory | Auto Totem | — | ✓ | ✓ | ✅ 已接线（modules/auto_totem；副手槽 45，1.8.9 原版无副手时跳过） |
| Inventory | Auto Eat | — | — | ✓ | ✅ 已接线（modules/auto_eat） |
| Inventory | Auto Gap | ✓ | — | ✓ | ✅ 已接线（modules/auto_gap） |
| Inventory | Auto Item | — | ✓ | ✓ | ✅ 已接线（modules/auto_item） |
| Legit / HUD | Freelook | ✓ | — | ✓ | ✅ 已接线（modules/freelook；临时相机实体独立视角，待进世界实测） |
| Legit / HUD | No Click Delay | ✓ | — | ✓ | ✅ 已接线（modules/no_click_delay；VanillaBridge 左键路径） |
| Legit / HUD | KeyStrokes | ✓ | — | ✓ | ✅ 已接线（modules/keystrokes） |
| Legit / HUD | Clock | ✓ | — | ✓ | ✅ 已接线（modules/clock） |
| Legit / HUD | Potion Status | ✓ | — | ✓ | ✅ 已接线（modules/potion_status） |
| Legit / HUD | Armor Status | ✓ | — | ✓ | ✅ 已接线（modules/armor_status） |
| Legit / HUD | Compass | ✓ | — | ✓ | ✅ 已接线（modules/compass） |
| Legit / HUD | Time Changer | ✓ | — | ✓ | ✅ 已接线（modules/time_changer） |
| Legit / HUD | Coords | ✓ | — | ✓ | ✅ 已接线（modules/coords_fps） |
| Legit / HUD | FPS | ✓ | — | ✓ | ✅ 模块已接线（modules/coords_fps；坐标控件尚未显示 FPS） |
| Legit / HUD | Reach Display | ✓ | — | ✓ | ✅ 已接线（modules/reach_display；待接入攻击距离） |
| Legit / HUD | Inventory Blur | ✓ | — | ✓ | ✅ 已接线（modules/inventory_blur；framebuffer 近似模糊/暗化回退，待进世界实测） |
| Legit / HUD | Clear Water | ✓ | — | ✓ | ✅ 已接线（modules/clear_water；水下呼吸分支+色调，密度最低原版 0.01，待实测） |
| Legit / HUD | Block Overlay | ✓ | — | ✓ | ✅ 已接线（modules/block_overlay；3D OUTLINE/FILL/BOTH，待进世界实测） |
| Legit / HUD | Hit Color | ✓ | — | ✓ | ✅ 已接线（modules/hit_color；Chams 可见着色路径共享状态恢复） |
| Legit / HUD | Chat Spammer | — | ✓ | ✓ | ✅ 已接线（modules/chat_spammer） |
| Legit / HUD | Macros | ✓ | — | ✓ | ✅ 已接线（modules/macros；键位触发与聊天展开，待手测） |
| Legit / HUD | Friends | ✓ | — | ✓ | ✅ 已接线（modules/friends；名单显示与雷达、名称标签高亮） |
| Legit / HUD | Profiles | ✓ | — | ✓ | ✅ 核心逻辑（RootState 与 ProfileStore 配置档案功能） |
| Legit / HUD | Name Protect | ✓ | — | ✓ | ✅ 已接线（modules/name_protect；HUD 和名称标签，缺本地真名输入） |
| Legit / HUD | Chat Filter | — | — | ✓ | ✅ 已接线（modules/chat_filter；Vanilla HIDE 取消；CB 支持 HIDE 与 CENSOR 组件改写） |
| Legit / HUD | Duel Info | ✓ | — | ✓ | ✅ 已接线（modules/duel_info；`DuelInfoModel`；待接入决斗数据） |

参考资料（2026 年 12 月查阅）　[Vape V4 features](https://www.vape.gg/features) · [Drip Lite products](https://neverlack.in/products)。
