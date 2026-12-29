# AAC 功能矩阵

Vape V4 和 Drip Lite 两列中的 ✓ 表示参考资料列出了该功能，— 表示表中未记录。AAC 列中的 ✓ 表示该功能已纳入项目范围，具体进度见“实现状态”列。

## 实现状态说明

表中标为「核心逻辑」的 83 行对应已注册模块；另有 3 行对应纯模型文件。状态栏中 `modules/<id>` 的 `<id>` 对应模块注册时使用的 ID。HUD 组件和配置档案的进度见[路线图中的 M2](ROADMAP.md#m2--核心模块界面配置档案与本地化进行中)。

[README「当前状态」](../README.md#当前状态)仍记录 39 个内置模块；[Modules.java](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 的 `createAll()` 和 `ids()` 各列出 82 项。

## 游戏桥接说明

以下说明仅依据 [README「当前状态」](../README.md#当前状态)。模块在真机上能否使用，仍取决于相应客户端的桥接能力。

- **已接入游戏桥接（11 个）**　`aim_assist`、`auto_clicker`、`hit_select`、`w_tap`、`velocity`、`no_hit_delay`、`reach`、`triggerbot`、`sprint`、`fullbright`、`tracers`。
- **单独说明的两项**　`right_clicker` 在自身的 `onTick` 中调用 `GameApi.rightClick()`。`anti_bot` 仅负责过滤。两者均未计入上述 11 个模块。
- **README 未明确说明**　`bridge_assist`、`anti_afk`、`no_jump_delay`、`time_changer`、`weather_changer`、`timer`、`chat_spammer` 和 `auto_heal` 等模块仅标注核心逻辑进度，桥接状态待确认。

## 功能列表

| Category | Feature | Vape V4 | Drip Lite | AAC | 实现状态 |
|---|---|:---:|:---:|:---:|:---:|
| Combat | Aim Assist | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/aim_assist） |
| Combat | Auto Clicker | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/auto_clicker） |
| Combat | Reach | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/reach） |
| Combat | Velocity | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/velocity） |
| Combat | Hit Select | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/hit_select） |
| Combat | Sprint | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/sprint） |
| Combat | W-Tap | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/w_tap） |
| Combat | Sprint Reset | — | ✓ | ✓ | ✅ 核心逻辑（modules/sprint_reset） |
| Combat | Auto Weapon | — | — | ✓ | ✅ 核心逻辑（modules/auto_weapon） |
| Combat | Silent Aura | ✓ | — | ✓ | ✅ 核心逻辑（modules/silent_aura） |
| Combat | Triggerbot | — | ✓ | ✓ | ✅ 核心逻辑（modules/triggerbot） |
| Combat | Backtrack | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/backtrack） |
| Combat | Lag Range | — | ✓ | ✓ | ✅ 核心逻辑（modules/lag_range） |
| Combat | Jump Reset | — | — | ✓ | ✅ 核心逻辑（modules/jump_reset） |
| Combat | Auto Block | — | — | ✓ | ✅ 核心逻辑（modules/auto_block） |
| Combat | Hitboxes | — | ✓ | ✓ | ✅ 核心逻辑（modules/hitboxes） |
| Render | Pitch Lock | — | — | ✓ | ✅ 核心逻辑（modules/pitch_lock） |
| Combat | Anti-Bot | — | ✓ | ✓ | ✅ 核心逻辑（modules/anti_bot） |
| Combat | No Hit Delay | — | ✓ | ✓ | ✅ 核心逻辑（modules/no_hit_delay） |
| Combat | Right Clicker | — | ✓ | ✓ | ✅ 核心逻辑（modules/right_clicker） |
| Movement | Strafe | — | ✓ | ✓ | ✅ 核心逻辑（modules/strafe） |
| Movement | Fake Lag / Blink | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/fake_lag） |
| Movement | Timer | — | ✓ | ✓ | ✅ 核心逻辑（modules/timer） |
| Movement | No Slow | — | — | ✓ | ✅ 核心逻辑（modules/no_slow） |
| Movement | No Jump Delay | — | ✓ | ✓ | ✅ 核心逻辑（modules/no_jump_delay） |
| Movement | Bridge Assist | — | ✓ | ✓ | ✅ 核心逻辑（modules/bridge_assist） |
| Movement | Anti-Fireball | ✓ | — | ✓ | ✅ 核心逻辑（modules/anti_fireball） |
| Movement | Anti-AFK | ✓ | — | ✓ | ✅ 核心逻辑（modules/anti_afk） |
| Movement | Block-In | ✓ | — | ✓ | ✅ 核心逻辑（modules/block_in） |
| Movement | Auto-Pearl | ✓ | — | ✓ | ✅ 核心逻辑（modules/auto_pearl） |
| Movement | Anti Void | — | — | ✓ | ✅ 核心逻辑（modules/anti_void） |
| Movement | No Fall | — | — | ✓ | ✅ 核心逻辑（modules/no_fall） |
| Movement | Safe Walk | — | — | ✓ | ✅ 核心逻辑（modules/safe_walk） |
| Render | Player ESP | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/player_esp） |
| Render | Block ESP | — | ✓ | ✓ | ✅ 核心逻辑（modules/block_esp） |
| Render | Outline ESP | — | ✓ | ✓ | ✅ 模型（modules/aac-core/src/main/java/dev/aac/core/modules/render/BoxOutlineModel.java） |
| Render | Search | ✓ | — | ✓ | ✅ 核心逻辑（modules/search） |
| Render | Name Tags | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/nametags） |
| Render | Tracers | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/tracers） |
| Render | Storage ESP | ✓ | — | ✓ | ✅ 核心逻辑（modules/storage_esp） |
| Render | ESP Box | ✓ | — | ✓ | ✅ 模型（modules/aac-core/src/main/java/dev/aac/core/modules/render/BoxOutlineModel.java） |
| Render | Anti-Debuff | ✓ | — | ✓ | ✅ 核心逻辑（modules/anti_debuff） |
| Render | Arrows | ✓ | — | ✓ | 规划 |
| Render | Chams | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/chams） |
| Render | Fullbright | ✓ | — | ✓ | ✅ 核心逻辑（modules/fullbright） |
| Render | X-Ray | ✓ | — | ✓ | ✅ 核心逻辑（modules/xray） |
| Render | Item ESP | ✓ | — | ✓ | ✅ 核心逻辑（modules/item_esp） |
| Render | Cape | ✓ | — | ✓ | ✅ 核心逻辑（modules/cape） |
| Render | Projectiles | ✓ | — | ✓ | 规划 |
| Render | Spawner Finder | ✓ | — | ✓ | 规划 |
| Render | Trajectories | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/trajectories） |
| Render | Bed Plates | — | ✓ | ✓ | ✅ 核心逻辑（modules/bed_plates） |
| Render | Target Indicator | — | ✓ | ✓ | ✅ 核心逻辑（modules/target_indicator） |
| Render | OBS-Proof Visuals | — | ✓ | ✓ | 规划 |
| Render | Radar | ✓ | — | ✓ | ✅ 核心逻辑（modules/radar） |
| Render | Rearview | ✓ | — | ✓ | 规划 |
| Render | Text GUI | ✓ | — | ✓ | ✅ 核心逻辑（modules/text_gui） |
| Legit / HUD | Watermark | ✓ | — | ✓ | ✅ 核心逻辑（modules/watermark） |
| Legit / HUD | Scoreboard | ✓ | — | ✓ | ✅ 核心逻辑（modules/scoreboard） |
| Render | Target Info | ✓ | — | ✓ | ✅ 模型（modules/aac-core/src/main/java/dev/aac/core/modules/hud/TargetInfoModel.java） |
| World / Utility | Auto Tool | ✓ | — | ✓ | ✅ 核心逻辑（modules/auto_tool） |
| World / Utility | Chest Stealer | — | ✓ | ✓ | ✅ 核心逻辑（modules/chest_stealer） |
| World / Utility | Fast Place | — | ✓ | ✓ | ✅ 核心逻辑（modules/fast_place） |
| World / Utility | FreeCam | ✓ | — | ✓ | 规划 |
| World / Utility | MLG | ✓ | — | ✓ | 规划 |
| World / Utility | Fast Break | — | ✓ | ✓ | ✅ 核心逻辑（modules/fastbreak） |
| World / Utility | Scaffold | ✓ | — | ✓ | ✅ 核心逻辑（modules/scaffold） |
| World / Utility | Misplace | — | ✓ | ✓ | 规划 |
| World / Utility | Panic | ✓ | — | ✓ | 规划 |
| World / Utility | Weather Changer | — | — | ✓ | ✅ 核心逻辑（modules/weather_changer） |
| World / Utility | Auto Respawn | — | — | ✓ | ✅ 核心逻辑（modules/auto_respawn） |
| World / Utility | Auto Reconnect | — | — | ✓ | ✅ 核心逻辑（modules/auto_reconnect） |
| Inventory | Auto Armor | ✓ | — | ✓ | ✅ 核心逻辑（modules/auto_armor） |
| Inventory | Auto Heal | ✓ | — | ✓ | ✅ 核心逻辑（modules/auto_heal） |
| Inventory | Inv Cleaner | ✓ | — | ✓ | ✅ 核心逻辑（modules/inventory_cleaner） |
| Inventory | Throw Debuff | ✓ | — | ✓ | 规划 |
| Inventory | Throw Pot | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/throw_pot） |
| Inventory | Inventory Manager | ✓ | — | ✓ | 规划 |
| Inventory | Armor Switch | ✓ | — | ✓ | 规划 |
| Inventory | Refill | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/refill） |
| Inventory | Auto Totem | — | ✓ | ✓ | ✅ 核心逻辑（modules/auto_totem） |
| Inventory | Auto Eat | — | — | ✓ | ✅ 核心逻辑（modules/auto_eat） |
| Inventory | Auto Gap | ✓ | — | ✓ | ✅ 核心逻辑（modules/auto_gap） |
| Inventory | Auto Item | — | ✓ | ✓ | 规划 |
| Legit / HUD | Freelook | ✓ | — | ✓ | ✅ 核心逻辑（modules/freelook） |
| Legit / HUD | NoClickDelay | ✓ | — | ✓ | 规划 |
| Legit / HUD | KeyStrokes | ✓ | — | ✓ | ✅ 核心逻辑（modules/keystrokes） |
| Legit / HUD | Clock | ✓ | — | ✓ | ✅ 核心逻辑（modules/clock） |
| Legit / HUD | Potion Status | ✓ | — | ✓ | ✅ 核心逻辑（modules/potion_status） |
| Legit / HUD | Armor Status | ✓ | — | ✓ | ✅ 核心逻辑（modules/armor_status） |
| Legit / HUD | Compass | ✓ | — | ✓ | ✅ 核心逻辑（modules/compass） |
| Legit / HUD | Time Changer | ✓ | — | ✓ | ✅ 核心逻辑（modules/time_changer） |
| Legit / HUD | Coords | ✓ | — | ✓ | ✅ 核心逻辑（modules/coords_fps） |
| Legit / HUD | FPS | ✓ | — | ✓ | ✅ 核心逻辑（modules/coords_fps） |
| Legit / HUD | Reach Display | ✓ | — | ✓ | ✅ 核心逻辑（modules/reach_display） |
| Legit / HUD | Inventory Blur | ✓ | — | ✓ | ✅ 核心逻辑（modules/inventory_blur） |
| Legit / HUD | Clear Water | ✓ | — | ✓ | ✅ 核心逻辑（modules/clear_water） |
| Legit / HUD | Block Overlay | ✓ | — | ✓ | ✅ 核心逻辑（modules/block_overlay） |
| Legit / HUD | Hit Color | ✓ | — | ✓ | ✅ 核心逻辑（modules/hit_color） |
| Legit / HUD | Chat Spammer | — | ✓ | ✓ | ✅ 核心逻辑（modules/chat_spammer） |
| Legit / HUD | Macros | ✓ | — | ✓ | 规划 |
| Legit / HUD | Friends | ✓ | — | ✓ | 规划 |
| Legit / HUD | Profiles | ✓ | — | ✓ | 规划 |
| Legit / HUD | Name Protect | ✓ | — | ✓ | 规划 |
| Legit / HUD | Duel Info | ✓ | — | ✓ | 规划 |

参考资料（2026 年 12 月查阅）　[Vape V4 features](https://www.vape.gg/features) · [Drip Lite products](https://neverlack.in/products)。
