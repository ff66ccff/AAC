# AAC 功能矩阵

Vape V4 和 Drip Lite 列中的 ✓ 表示参考资料列出了该功能，— 表示表中未记录。AAC 列中的 ✓ 表示功能已纳入项目范围，实际进度见“实现状态”列。

## 实现状态说明

下表共 **107 条功能**，其中 **106 条已实现核心逻辑、模型或配置功能**（✅），**1 条仍在规划**（OBS-Proof Visuals）。各类分别为 Combat 19 条、Movement 14 条、Render 26 条、World / Utility 12 条、Inventory 12 条、Legit / HUD 24 条。

功能分类沿用对照表。[Modules.java](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 的 `createAll()` 与 `ids()` 对应 **99 个注册模块**，按源码分为 Combat 18 个、Movement 16 个、Render 25 个、Inventory 14 个、World 8 个、HUD 18 个。

- **101 条功能**覆盖全部 99 个注册 ID。Coords 和 FPS 共用 `coords_fps`，Arrows 和 Projectiles 共用 `projectiles`。
- **Misplace** 已实现方块放置判断，尚未注册到 `Modules.java`，不计入上述 99 个模块。
- **3 条模型功能**为 Outline ESP、ESP Box 和 Target Info。另有 **1 条配置功能** Profiles，由 `RootState` 和 `ProfileStore` 提供。

## 游戏桥接说明

按[接线状态](WIRING_STATUS.md)统计，99 个注册模块中有 **46 个已接线**（含自驱动模块），**53 个待桥接**。按功能行统计，**47 条**对应已接线模块，**55 条**待桥接（已注册模块对应 54 条，另有 Misplace 1 条）。

“已接线”表示模块已有游戏侧调用或绘制入口，具体功能仍取决于客户端和数据来源。例如，[坐标控件](HUD_WIDGETS.md)已显示坐标和朝向，尚未显示 FPS。CB 已接入盔甲和药水 HUD，尚未读取准星目标数据，也未接入聊天 hook。Tracers 在屏幕上绘制，3D 世界渲染仍未完成。详见[已知问题](KNOWN_ISSUES.md)。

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
| Combat | Silent Aura | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/silent_aura） |
| Combat | Triggerbot | — | ✓ | ✓ | ✅ 已接线（modules/triggerbot） |
| Combat | Backtrack | ✓ | ✓ | ✓ | ✅ 已接线（modules/backtrack） |
| Combat | Lag Range | — | ✓ | ✓ | ✅ 已接线（modules/lag_range） |
| Combat | Jump Reset | — | — | ✓ | ✅ 已接线（modules/jump_reset） |
| Combat | Auto Block | — | — | ✓ | ✅ 已接线（modules/auto_block） |
| Combat | Hitboxes | — | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/hitboxes） |
| Render | Pitch Lock | — | — | ✓ | ✅ 已接线（modules/pitch_lock） |
| Combat | Anti-Bot | — | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/anti_bot） |
| Combat | No Hit Delay | — | ✓ | ✓ | ✅ 已接线（modules/no_hit_delay） |
| Combat | Right Clicker | — | ✓ | ✓ | ✅ 已接线（modules/right_clicker） |
| Movement | Strafe | — | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/strafe） |
| Movement | Fake Lag / Blink | ✓ | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/fake_lag） |
| Movement | Blink | — | — | ✓ | ✅ 核心逻辑（待桥接；modules/blink；`BlinkModule`；缺少网络包拦截 hook） |
| Movement | Timer | — | ✓ | ✓ | ✅ 已接线（modules/timer） |
| Movement | No Slow | — | — | ✓ | ✅ 已接线（modules/no_slow） |
| Movement | No Jump Delay | — | ✓ | ✓ | ✅ 已接线（modules/no_jump_delay） |
| Movement | Bridge Assist | — | ✓ | ✓ | ✅ 已接线（modules/bridge_assist） |
| Movement | Anti-Fireball | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/anti_fireball） |
| Movement | Anti-AFK | ✓ | — | ✓ | ✅ 已接线（modules/anti_afk） |
| Movement | Block-In | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/block_in） |
| Movement | Auto-Pearl | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/auto_pearl） |
| Movement | Anti Void | — | — | ✓ | ✅ 已接线（modules/anti_void） |
| Movement | No Fall | — | — | ✓ | ✅ 已接线（modules/no_fall） |
| Movement | Safe Walk | — | — | ✓ | ✅ 核心逻辑（待桥接；modules/safe_walk） |
| Render | Player ESP | ✓ | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/player_esp） |
| Render | Block ESP | — | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/block_esp） |
| Render | Outline ESP | — | ✓ | ✓ | ✅ 模型（modules/aac-core/src/main/java/dev/aac/core/modules/render/BoxOutlineModel.java） |
| Render | Search | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/search） |
| Render | Name Tags | ✓ | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/nametags） |
| Render | Tracers | ✓ | ✓ | ✓ | ✅ 已接线（modules/tracers；屏幕空间绘制） |
| Render | Storage ESP | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/storage_esp） |
| Render | ESP Box | ✓ | — | ✓ | ✅ 模型（modules/aac-core/src/main/java/dev/aac/core/modules/render/BoxOutlineModel.java） |
| Render | Anti-Debuff | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/anti_debuff） |
| Render | Arrows | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/projectiles；`ProjectilesModule` 的 Arrows 设置） |
| Render | Chams | ✓ | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/chams） |
| Render | Fullbright | ✓ | — | ✓ | ✅ 已接线（modules/fullbright） |
| Render | X-Ray | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/xray） |
| Render | Item ESP | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/item_esp） |
| Render | Cape | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/cape） |
| Render | Projectiles | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/projectiles；`ProjectilesModule`） |
| Render | Spawner Finder | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/spawner_finder；`SpawnerFinderModule`） |
| Render | Trajectories | ✓ | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/trajectories） |
| Render | Bed Plates | — | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/bed_plates） |
| Render | Target Indicator | — | ✓ | ✓ | ✅ 已接线（modules/target_indicator；CB 缺少目标数据） |
| Render | OBS-Proof Visuals | — | ✓ | ✓ | 规划（注册表中暂无对应模块） |
| Render | Radar | ✓ | — | ✓ | ✅ 已接线（modules/radar） |
| Render | Rearview | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/rearview；`RearviewModule`） |
| Render | Text GUI | ✓ | — | ✓ | ✅ 已接线（modules/text_gui） |
| Legit / HUD | Watermark | ✓ | — | ✓ | ✅ 已接线（modules/watermark） |
| Legit / HUD | Scoreboard | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/scoreboard） |
| Render | Target Info | ✓ | — | ✓ | ✅ 模型（modules/aac-core/src/main/java/dev/aac/core/modules/hud/TargetInfoModel.java） |
| World / Utility | Auto Tool | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/auto_tool） |
| World / Utility | Chest Stealer | — | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/chest_stealer） |
| World / Utility | Fast Place | — | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/fast_place） |
| World / Utility | FreeCam | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/freecam；`FreeCamModule`） |
| World / Utility | MLG | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/mlg；`MLGModule`） |
| World / Utility | Fast Break | — | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/fastbreak） |
| World / Utility | Scaffold | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/scaffold） |
| World / Utility | Misplace | — | ✓ | ✓ | ✅ 核心逻辑已实现，待桥接（`MisplaceModule`，ID `misplace`，类别 `WORLD`，尚未注册） |
| World / Utility | Panic | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/panic；`PanicModule`） |
| World / Utility | Weather Changer | — | — | ✓ | ✅ 已接线（modules/weather_changer） |
| World / Utility | Auto Respawn | — | — | ✓ | ✅ 核心逻辑（待桥接；modules/auto_respawn） |
| World / Utility | Auto Reconnect | — | — | ✓ | ✅ 核心逻辑（待桥接；modules/auto_reconnect） |
| Inventory | Auto Armor | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/auto_armor） |
| Inventory | Auto Heal | ✓ | — | ✓ | ✅ 已接线（modules/auto_heal） |
| Inventory | Inv Cleaner | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/inventory_cleaner） |
| Inventory | Throw Debuff | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/throw_debuff；`ThrowDebuffModule`） |
| Inventory | Throw Pot | ✓ | ✓ | ✓ | ✅ 已接线（modules/throw_pot） |
| Inventory | Inventory Manager | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/inventory_manager；`InventoryManagerModule`） |
| Inventory | Armor Switch | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/armor_switch；`ArmorSwitchModule`） |
| Inventory | Refill | ✓ | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/refill） |
| Inventory | Auto Totem | — | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/auto_totem） |
| Inventory | Auto Eat | — | — | ✓ | ✅ 已接线（modules/auto_eat） |
| Inventory | Auto Gap | ✓ | — | ✓ | ✅ 已接线（modules/auto_gap） |
| Inventory | Auto Item | — | ✓ | ✓ | ✅ 核心逻辑（待桥接；modules/auto_item；`AutoItemModule`） |
| Legit / HUD | Freelook | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/freelook） |
| Legit / HUD | No Click Delay | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/no_click_delay；封装 `combat/ClickDelayModel`） |
| Legit / HUD | KeyStrokes | ✓ | — | ✓ | ✅ 已接线（modules/keystrokes） |
| Legit / HUD | Clock | ✓ | — | ✓ | ✅ 已接线（modules/clock） |
| Legit / HUD | Potion Status | ✓ | — | ✓ | ✅ 已接线（modules/potion_status） |
| Legit / HUD | Armor Status | ✓ | — | ✓ | ✅ 已接线（modules/armor_status） |
| Legit / HUD | Compass | ✓ | — | ✓ | ✅ 已接线（modules/compass） |
| Legit / HUD | Time Changer | ✓ | — | ✓ | ✅ 已接线（modules/time_changer） |
| Legit / HUD | Coords | ✓ | — | ✓ | ✅ 已接线（modules/coords_fps） |
| Legit / HUD | FPS | ✓ | — | ✓ | ✅ 模块已接线（modules/coords_fps；坐标控件尚未显示 FPS） |
| Legit / HUD | Reach Display | ✓ | — | ✓ | ✅ 已接线（modules/reach_display；待接入攻击距离） |
| Legit / HUD | Inventory Blur | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/inventory_blur） |
| Legit / HUD | Clear Water | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/clear_water） |
| Legit / HUD | Block Overlay | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/block_overlay） |
| Legit / HUD | Hit Color | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/hit_color） |
| Legit / HUD | Chat Spammer | — | ✓ | ✓ | ✅ 已接线（modules/chat_spammer） |
| Legit / HUD | Macros | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/macros；`MacrosModule`） |
| Legit / HUD | Friends | ✓ | — | ✓ | ✅ 已接线（modules/friends；`FriendsModule`；待接入好友名单数据） |
| Legit / HUD | Profiles | ✓ | — | ✓ | ✅ 核心逻辑（RootState 与 ProfileStore 配置档案功能） |
| Legit / HUD | Name Protect | ✓ | — | ✓ | ✅ 核心逻辑（待桥接；modules/name_protect；`NameProtectModule`、`NameProtectModel`） |
| Legit / HUD | Chat Filter | — | — | ✓ | ✅ 核心逻辑（待桥接；modules/chat_filter；`ChatFilterModule`、`ChatFilterModel`） |
| Legit / HUD | Duel Info | ✓ | — | ✓ | ✅ 已接线（modules/duel_info；`DuelInfoModel`；待接入决斗数据） |

参考资料（2026 年 12 月查阅）　[Vape V4 features](https://www.vape.gg/features) · [Drip Lite products](https://neverlack.in/products)。
