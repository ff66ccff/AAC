# Feature Matrix

This matrix compares the planned AAC feature set with the features listed by Vape V4 and Drip Lite. In the reference product columns, ✓ means the product lists the feature; in the AAC column, ✓ means aligned or planned and does not imply implementation is complete.

## 实现状态说明

本表只描述功能覆盖规划。
“✅ 核心逻辑”表示该模块已有纯逻辑实现与单测（`dev.aac.core.modules`），可在 FakeGame 下测试，并不表示已在真实客户端完整可用。
1.8.9 的注入与桥接状态见 `README.md` 与 `docs/ARCHITECTURE.md`。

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
| Combat | Hitboxes | — | ✓ | ✓ | 规划 |
| Combat | Anti-Bot | — | ✓ | ✓ | ✅ 核心逻辑（modules/anti_bot） |
| Combat | No Hit Delay | — | ✓ | ✓ | ✅ 核心逻辑（modules/no_hit_delay） |
| Combat | Right Clicker | — | ✓ | ✓ | ✅ 核心逻辑（modules/right_clicker） |
| Movement | Strafe | — | ✓ | ✓ | ✅ 核心逻辑（modules/strafe） |
| Movement | Fake Lag / Blink | ✓ | ✓ | ✓ | 规划 |
| Movement | Timer | — | ✓ | ✓ | 规划 |
| Movement | No Jump Delay | — | ✓ | ✓ | 规划 |
| Movement | Bridge Assist | — | ✓ | ✓ | 规划 |
| Movement | Anti-Fireball | ✓ | — | ✓ | 规划 |
| Movement | Anti-AFK | ✓ | — | ✓ | 规划 |
| Movement | Block-In | ✓ | — | ✓ | 规划 |
| Movement | Auto-Pearl | ✓ | — | ✓ | 规划 |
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
| World / Utility | Auto Tool | ✓ | — | ✓ | 规划 |
| World / Utility | Chest Stealer | — | ✓ | ✓ | 规划 |
| World / Utility | Fast Place | — | ✓ | ✓ | 规划 |
| World / Utility | FreeCam | ✓ | — | ✓ | 规划 |
| World / Utility | MLG | ✓ | — | ✓ | 规划 |
| World / Utility | Fast Break | — | ✓ | ✓ | 规划 |
| World / Utility | Scaffold | ✓ | — | ✓ | 规划 |
| World / Utility | Misplace | — | ✓ | ✓ | 规划 |
| World / Utility | Panic | ✓ | — | ✓ | 规划 |
| Inventory | Auto Armor | ✓ | — | ✓ | 规划 |
| Inventory | Auto Heal | ✓ | — | ✓ | 规划 |
| Inventory | Inv Cleaner | ✓ | — | ✓ | 规划 |
| Inventory | Throw Debuff | ✓ | — | ✓ | 规划 |
| Inventory | Throw Pot | ✓ | ✓ | ✓ | 规划 |
| Inventory | Inventory Manager | ✓ | — | ✓ | 规划 |
| Inventory | Armor Switch | ✓ | — | ✓ | 规划 |
| Inventory | Refill | ✓ | ✓ | ✓ | 规划 |
| Inventory | Auto Totem | — | ✓ | ✓ | 规划 |
| Inventory | Auto Item | — | ✓ | ✓ | 规划 |
| Legit / HUD | Freelook | ✓ | — | ✓ | 规划 |
| Legit / HUD | NoClickDelay | ✓ | — | ✓ | 规划 |
| Legit / HUD | KeyStrokes | ✓ | — | ✓ | 规划 |
| Legit / HUD | Clock | ✓ | — | ✓ | 规划 |
| Legit / HUD | Potion Status | ✓ | — | ✓ | 规划 |
| Legit / HUD | Armor Status | ✓ | — | ✓ | 规划 |
| Legit / HUD | Compass | ✓ | — | ✓ | 规划 |
| Legit / HUD | Time Changer | ✓ | — | ✓ | 规划 |
| Legit / HUD | Coords | ✓ | — | ✓ | 规划 |
| Legit / HUD | FPS | ✓ | — | ✓ | 规划 |
| Legit / HUD | Reach Display | ✓ | — | ✓ | 规划 |
| Legit / HUD | Inventory Blur | ✓ | — | ✓ | 规划 |
| Legit / HUD | Clear Water | ✓ | — | ✓ | 规划 |
| Legit / HUD | Block Overlay | ✓ | — | ✓ | 规划 |
| Legit / HUD | Hit Color | ✓ | — | ✓ | 规划 |
| Legit / HUD | Chat Spammer | — | ✓ | ✓ | 规划 |
| Legit / HUD | Macros | ✓ | — | ✓ | 规划 |
| Legit / HUD | Friends | ✓ | — | ✓ | 规划 |
| Legit / HUD | Profiles | ✓ | — | ✓ | 规划 |
| Legit / HUD | Name Protect | ✓ | — | ✓ | 规划 |
| Legit / HUD | Duel Info | ✓ | — | ✓ | 规划 |

**Legend:** In the Vape V4 and Drip Lite columns, ✓ means the product lists the feature and — means it does not. In the AAC column, ✓ means aligned or planned, not necessarily implemented. Feature alignment does not mean code is copied.

**References (accessed December 2026):** [Vape V4 features](https://www.vape.gg/features) · [Drip Lite products](https://neverlack.in/products).
