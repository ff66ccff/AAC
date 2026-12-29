# AAC 功能矩阵

Vape V4 和 Drip Lite 两列中的 ✓ 表示参考资料列出了该功能，— 表示表中未记录。AAC 列中的 ✓ 表示该功能已纳入项目范围，具体进度见“实现状态”列。

## 实现状态说明

[Modules.java](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 列出的 39 个内置模块均已实现核心逻辑，可用 FakeGame 测试。表中 `modules/<id>` 对应模块 ID。HUD 组件和配置档案的进度另见[路线图中的 M2](ROADMAP.md)。

## 游戏桥接说明

[README「当前状态」](../README.md#当前状态)明确列出 11 个**已接入游戏桥接**的模块，包括 `aim_assist`、`auto_clicker`、`hit_select`、`w_tap`、`velocity`、`no_hit_delay`、`reach`、`triggerbot`、`sprint`、`fullbright` 和 `tracers`。各模块在真机上的可用范围取决于对应客户端的桥接能力。

- `right_clicker` 在模块自身的 `onTick` 中调用 `GameApi.rightClick()`。`anti_bot` 只负责过滤。
- README 尚未明确说明 `bridge_assist`、`anti_afk`、`no_jump_delay`、`time_changer`、`weather_changer`、`timer`、`chat_spammer` 和 `auto_heal` 的桥接状态，本表仅标记其核心逻辑进度。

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
| Combat | Sprint Reset | — | ✓ | ✓ | 规划 |
| Combat | Silent Aura | ✓ | — | ✓ | 规划 |
| Combat | Triggerbot | — | ✓ | ✓ | ✅ 核心逻辑（modules/triggerbot） |
| Combat | Backtrack | ✓ | ✓ | ✓ | 规划 |
| Combat | Lag Range | — | ✓ | ✓ | 规划 |
| Combat | Hitboxes | — | ✓ | ✓ | ✅ 核心逻辑（modules/hitboxes） |
| Combat | Anti-Bot | — | ✓ | ✓ | ✅ 核心逻辑（modules/anti_bot） |
| Combat | No Hit Delay | — | ✓ | ✓ | ✅ 核心逻辑（modules/no_hit_delay） |
| Combat | Right Clicker | — | ✓ | ✓ | ✅ 核心逻辑（modules/right_clicker） |
| Movement | Strafe | — | ✓ | ✓ | ✅ 核心逻辑（modules/strafe） |
| Movement | Fake Lag / Blink | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/fake_lag） |
| Movement | Timer | — | ✓ | ✓ | ✅ 核心逻辑（modules/timer） |
| Movement | No Jump Delay | — | ✓ | ✓ | ✅ 核心逻辑（modules/no_jump_delay） |
| Movement | Bridge Assist | — | ✓ | ✓ | ✅ 核心逻辑（modules/bridge_assist） |
| Movement | Anti-Fireball | ✓ | — | ✓ | ✅ 核心逻辑（modules/anti_fireball） |
| Movement | Anti-AFK | ✓ | — | ✓ | ✅ 核心逻辑（modules/anti_afk） |
| Movement | Block-In | ✓ | — | ✓ | ✅ 核心逻辑（modules/block_in） |
| Movement | Auto-Pearl | ✓ | — | ✓ | ✅ 核心逻辑（modules/auto_pearl） |
| Render | Player ESP | ✓ | ✓ | ✓ | 规划 |
| Render | Block ESP | — | ✓ | ✓ | 规划 |
| Render | Outline ESP | — | ✓ | ✓ | 规划 |
| Render | Search | ✓ | — | ✓ | 规划 |
| Render | Name Tags | ✓ | ✓ | ✓ | 规划 |
| Render | Tracers | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/tracers） |
| Render | Storage ESP | ✓ | — | ✓ | 规划 |
| Render | ESP Box | ✓ | — | ✓ | 规划 |
| Render | Anti-Debuff | ✓ | — | ✓ | 规划 |
| Render | Arrows | ✓ | — | ✓ | 规划 |
| Render | Chams | ✓ | ✓ | ✓ | 规划 |
| Render | Fullbright | ✓ | — | ✓ | ✅ 核心逻辑（modules/fullbright） |
| Render | Item ESP | ✓ | — | ✓ | 规划 |
| Render | Projectiles | ✓ | — | ✓ | 规划 |
| Render | Spawner Finder | ✓ | — | ✓ | 规划 |
| Render | Trajectories | ✓ | ✓ | ✓ | 规划 |
| Render | Bed Plates | — | ✓ | ✓ | 规划 |
| Render | Target Indicator | — | ✓ | ✓ | 规划 |
| Render | OBS-Proof Visuals | — | ✓ | ✓ | 规划 |
| Render | Radar | ✓ | — | ✓ | 规划 |
| Render | Rearview | ✓ | — | ✓ | 规划 |
| Render | Text GUI | ✓ | — | ✓ | 规划 |
| Render | Target Info | ✓ | — | ✓ | 规划 |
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
| Inventory | Inv Cleaner | ✓ | — | ✓ | 规划 |
| Inventory | Throw Debuff | ✓ | — | ✓ | 规划 |
| Inventory | Throw Pot | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/throw_pot） |
| Inventory | Inventory Manager | ✓ | — | ✓ | 规划 |
| Inventory | Armor Switch | ✓ | — | ✓ | 规划 |
| Inventory | Refill | ✓ | ✓ | ✓ | ✅ 核心逻辑（modules/refill） |
| Inventory | Auto Totem | — | ✓ | ✓ | ✅ 核心逻辑（modules/auto_totem） |
| Inventory | Auto Eat | — | — | ✓ | ✅ 核心逻辑（modules/auto_eat） |
| Inventory | Auto Item | — | ✓ | ✓ | 规划 |
| Legit / HUD | Freelook | ✓ | — | ✓ | 规划 |
| Legit / HUD | NoClickDelay | ✓ | — | ✓ | 规划 |
| Legit / HUD | KeyStrokes | ✓ | — | ✓ | 规划 |
| Legit / HUD | Clock | ✓ | — | ✓ | 规划 |
| Legit / HUD | Potion Status | ✓ | — | ✓ | 规划 |
| Legit / HUD | Armor Status | ✓ | — | ✓ | 规划 |
| Legit / HUD | Compass | ✓ | — | ✓ | 规划 |
| Legit / HUD | Time Changer | ✓ | — | ✓ | ✅ 核心逻辑（modules/time_changer） |
| Legit / HUD | Coords | ✓ | — | ✓ | 规划 |
| Legit / HUD | FPS | ✓ | — | ✓ | 规划 |
| Legit / HUD | Reach Display | ✓ | — | ✓ | 规划 |
| Legit / HUD | Inventory Blur | ✓ | — | ✓ | 规划 |
| Legit / HUD | Clear Water | ✓ | — | ✓ | 规划 |
| Legit / HUD | Block Overlay | ✓ | — | ✓ | 规划 |
| Legit / HUD | Hit Color | ✓ | — | ✓ | 规划 |
| Legit / HUD | Chat Spammer | — | ✓ | ✓ | ✅ 核心逻辑（modules/chat_spammer） |
| Legit / HUD | Macros | ✓ | — | ✓ | 规划 |
| Legit / HUD | Friends | ✓ | — | ✓ | 规划 |
| Legit / HUD | Profiles | ✓ | — | ✓ | 规划 |
| Legit / HUD | Name Protect | ✓ | — | ✓ | 规划 |
| Legit / HUD | Duel Info | ✓ | — | ✓ | 规划 |

参考资料（2026 年 12 月查阅）　[Vape V4 features](https://www.vape.gg/features) · [Drip Lite products](https://neverlack.in/products)。
