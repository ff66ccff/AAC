# 场景档案与模块推荐

本文按仓库内五份 JSON 预设和 `Modules.ids()` 整理。当前共登记 **99 个模块 ID**，`en_us.json` 有 **441 个顶层本地化键**。场景建议中的模块 ID 均来自注册表；未列出的设置沿用模块默认值。开启模块数按各 JSON 中 `moduleState.enabled` 为 `true` 的条目统计。

## 预设档案定位

| 档案 | 适用场景 | 开启数量 | 关键参数（JSON 原值） |
| --- | --- | ---: | --- |
| [`legit`](../config/profiles/legit.json) | 基础辅助和 HUD，参数相对保守 | 19 | `aim_assist`: range 10、speed 110、smoothness 0.8、humanize `HUMAN`；`auto_clicker`: 10 CPS、jitter 0.15、burst `false`；`w_tap`: chance 0.5、delay 2；`velocity`: horizontal 85、vertical 100。 |
| [`balanced`](../config/profiles/balanced.json) | 中等强度战斗辅助、目标可视化和常用 HUD | 29 | `aim_assist`: range 20、speed 170、smoothness 0.65；`auto_clicker`: 12 CPS、jitter 0.18、burst `true`；`reach`: 3.15；`velocity`: horizontal 80、vertical 100；`search`: 钻石矿与绿宝石矿、distance 64。 |
| [`rage`](../config/profiles/rage.json) | 高强度战斗、自动化和本地功能验证 | 34 | `aim_assist`: range 60、speed 280、smoothness 0.45；`auto_clicker`: 16 CPS、jitter 0.22；`reach`: 3.6；`silent_aura`: range 4.5；`backtrack`: delay 100；`anti_fireball`: range 8、delay 0。 |
| [`skywars`](../config/profiles/skywars.json) | 空岛战争：近战、补给、反火球和按键 HUD | 21 | `aim_assist`: range 12、speed 130、smoothness 0.7；`auto_clicker`: 11 CPS、jitter 0.16；`reach`: `LEGIT`，min 3.0、max 3.2；`velocity`: horizontal 80；`auto_gap`: health 8、delay 3；`anti_fireball`: range 6、delay 1。 |
| [`bedwars`](../config/profiles/bedwars.json) | 起床战争：近战、补给、搭桥和反火球 | 25 | `aim_assist`: range 12、speed 130、smoothness 0.7；`auto_clicker`: 11 CPS、jitter 0.16；`reach`: `STATIC`，range 3.15；`velocity`: horizontal 75；`scaffold`: rotation `STATIC`、tower `true`；`auto_gap`: health 8、delay 3。 |

`skywars` 与 `bedwars` 还都设有 `w_tap` chance 0.8、delay 2，`hit_select` 为 `DYNAMIC` 且 wait_ticks 2，`triggerbot` range 3.2，`fullbright` gamma 8，`tracers` distance 96，`throw_pot` health 14、`auto_heal` health 12、`auto_totem` health 6；两者都给 `aim_assist` 绑定键码 33。`bedwars` 额外启用 `bridge_assist`、`scaffold` 和 `chest_stealer`（only_valuable 为 true）。

五份档案都未写入 `aim_assist.smooth_speed`、`aim_assist.max_step`、`aim_assist.switch_margin`、`aim_assist.sticky_ticks` 或 `auto_clicker.jitter_mode`，因此分别使用默认值 `0.5`、`10.0`、`1.0`、`8` 和 `UNIFORM`。档案中的 `auto_clicker.jitter` 原值依次为 `0.15`、`0.18`、`0.22`、`0.16`、`0.16`，对应 `legit`、`balanced`、`rage`、`skywars`、`bedwars`。

档案实际写入的 `settings` 模块键如下；未列出的模块没有 `settings` 对象：

| 档案 | `settings` 模块键 |
| --- | --- |
| `legit` | `aim_assist`、`auto_clicker`、`w_tap`、`hit_select`、`velocity`、`compass`、`watermark`、`scoreboard`、`rearview`、`friends` |
| `balanced` | `aim_assist`、`auto_clicker`、`w_tap`、`hit_select`、`velocity`、`reach`、`tracers`、`watermark`、`search`、`anti_debuff`、`projectiles`、`spawner_finder`、`auto_item`、`chat_filter`、`name_protect` |
| `rage` | `aim_assist`、`auto_clicker`、`reach`、`velocity`、`w_tap`、`hit_select`、`silent_aura`、`triggerbot`、`backtrack`、`anti_bot`、`fast_place`、`chest_stealer`、`throw_pot`、`tracers`、`anti_fireball`、`anti_debuff`、`auto_gap`、`throw_debuff`、`macros`、`rearview`、`blink` |
| `skywars` | `aim_assist`、`auto_clicker`、`w_tap`、`hit_select`、`velocity`、`no_hit_delay`、`reach`、`triggerbot`、`fullbright`、`tracers`、`throw_pot`、`auto_heal`、`auto_totem`、`auto_gap`、`anti_fireball`、`keystrokes`、`projectiles`、`friends` |
| `bedwars` | `aim_assist`、`auto_clicker`、`w_tap`、`hit_select`、`velocity`、`no_hit_delay`、`reach`、`triggerbot`、`fullbright`、`tracers`、`throw_pot`、`auto_heal`、`auto_totem`、`scaffold`、`chest_stealer`、`auto_gap`、`anti_fireball`、`keystrokes`、`throw_debuff`、`auto_item`、`inventory_manager` |

## 按场景挑选模块

下列是可按需组合的建议，不要求一次全部开启。战斗类和自动化模块是否可用、是否符合服务器规则，取决于具体环境；多人服务器请遵守其规则。

游戏内 HUD 控件必须启用对应模块才会显示；HUD 编辑器会绕过这些模块门控来预览已知控件。13 个控件的实际门控关系如下：

| HUD 控件 ID | 门控模块 ID |
| --- | --- |
| `watermark` | `watermark` |
| `coords` | `coords_fps` |
| `potions` | `potion_status` |
| `armor` | `armor_status` |
| `arraylist` | `text_gui` |
| `target_info` | `target_indicator` |
| `radar` | `radar` |
| `keystrokes` | `keystrokes` |
| `clock` | `clock` |
| `compass` | `compass` |
| `reach_display` | `reach_display` |
| `duel_info` | `duel_info` |
| `friends` | `friends` |

具体布局和编辑器行为见 [HUD 控件文档](HUD_WIDGETS.md)。`duel_info` 需要已有决斗数据，`reach_display` 需要已有攻击距离记录，`friends` 需要好友名单；启用模块本身不会生成这些数据。

### CheatBreaker 1.8.9 接线边界

在 CB 1.8.9 上，`auto_armor` 和 `armor_switch` 只会在当前打开的是玩家自身容器、相关字段和点击方法成功绑定时尝试操作；它们从玩家容器背包/快捷栏候选装备中选取护甲，并通过窗口槽 shift-click，每 tick 最多执行一次。打开箱子等其他容器时不会对该容器执行点击。虽然 `refill` 会被读取并传入背包管理路径，但当前 `manageInventory()` 没有调用 refill 的选择或触发逻辑，因此单独启用它不会自动补满快捷栏。以上是源码执行边界，实际绑定和游戏内效果仍待验证；细节见 [CB 接线计划](CB_WIRING_PLAN.md)。

CB 的 `.toggle <module>`（别名 `.t`）、`.modules`（`.list`）、`.profile [name]`（`.p`）、`.lang [id]`（`.language`）和 `.help`（`.h`、`.?`）已由 1.8.9 聊天发送 hook 插桩并交给本地命令分发。插桩不等同于端到端可用：命令拦截、反馈显示及普通聊天发送路径仍待实机验证。

### 空岛战争（SkyWars）

- 近战：`sprint`、`aim_assist`、`auto_clicker`、`w_tap`、`hit_select`、`velocity`、`no_click_delay`、`reach`、`triggerbot`。
- 补给和应急：`auto_armor`、`auto_tool`、`auto_item`、`throw_pot`、`throw_debuff`、`auto_heal`、`auto_totem`、`auto_gap`、`mlg`、`panic`。
- 场景与信息：`anti_fireball`、`projectiles`、`rearview`、`friends`、`tracers`、`keystrokes`、`fullbright`、`chat_filter`、`name_protect`、`macros`。
- 理由：沿用 `skywars` 的近战、物品管理、火球处理和操作 HUD 方向；`auto_item` 可按血量条件使用配置物品，`throw_debuff` 用于投掷减益药水；`friends` 可标记队友，`chat_filter` 和 `name_protect` 分别用于过滤聊天内容和替换聊天/玩家列表中的名称，`macros` 可绑定常用命令。`projectiles` 用于观察投射物，`rearview` 适合撤退时观察身后，`mlg` 可用于坠落脱险，`panic` 适合绑定为紧急关闭键。若只想看状态，可只开 HUD/显示类模块。

### 起床战争（Bedwars，含跑图与搭桥）

- 近战：`sprint`、`aim_assist`、`auto_clicker`、`w_tap`、`hit_select`、`velocity`、`no_click_delay`、`reach`、`triggerbot`。
- 跑图和搭桥：`bridge_assist`、`scaffold`、`rearview`、`mlg`。
- 补给和防守：`auto_armor`、`auto_tool`、`auto_item`、`chest_stealer`、`auto_gap`、`throw_debuff`、`anti_fireball`、`projectiles`。
- 信息与应急：`friends`、`tracers`、`keystrokes`、`fullbright`、`chat_filter`、`name_protect`、`macros`、`panic`。
- 理由：与 `bedwars` 预设一致，重点是桥接、搭塔选项、贵重物品筛选、投射物观察及火球应对；`auto_item` 可按条件使用配置物品，`throw_debuff` 用于向附近敌人投掷减益药水；`friends` 便于区分队友，聊天过滤、名称保护和宏命令用于个人界面与常用操作。`rearview` 适合搭桥和撤退，`mlg` 可应对意外坠落，`panic` 可绑定为紧急关闭键。若服务器禁用自动搭建或战斗辅助，应关闭相应模块。

### Bedwars PvP（专注交战）

- 建议组合：`sprint`、`aim_assist`、`auto_clicker`、`w_tap`、`hit_select`、`velocity`、`no_click_delay`、`reach`、`triggerbot`、`duel_info`、`auto_gap`、`auto_item`、`throw_debuff`、`projectiles`、`rearview`、`friends`、`keystrokes`、`reach_display`、`chat_filter`、`name_protect`、`macros`。
- 理由：从 `bedwars` 预设中取交战、续航和按键 HUD 模块；`auto_item` 可按条件使用配置物品，`throw_debuff` 用于向附近敌人投掷减益药水，`friends` 便于识别队友，`projectiles` 和 `rearview` 分别补充投射物与身后信息，`reach_display` 可补充最近攻击距离的 HUD 反馈，`chat_filter`、`name_protect` 和 `macros` 可按个人需要启用。专注 PvP 时可不启用 `scaffold`、`bridge_assist` 和 `chest_stealer`；`blink` 仅适合本地测试或明确允许的环境，`panic` 可作为紧急关闭键。

### SMP（生存多人）

- 建议组合：`sprint`、`auto_eat`、`auto_armor`、`auto_tool`、`auto_item`、`inventory_manager`、`auto_heal`、`auto_totem`、`anti_void`、`safe_walk`、`mlg`、`fullbright`、`projectiles`、`rearview`、`spawner_finder`、`friends`、`coords_fps`、`armor_status`、`potion_status`、`compass`、`scoreboard`、`chat_filter`、`name_protect`、`macros`、`panic`。
- 理由：偏向生存状态、装备和环境信息；`auto_item` 可按血量使用配置物品，`inventory_manager` 可整理背包并按规则识别杂物；`anti_void`、`safe_walk`、`mlg` 可提供坠落边缘相关辅助，`spawner_finder` 适合探索地牢或刷怪区域，`projectiles` 和 `rearview` 便于应对远程威胁与身后动静。`friends` 适合标记同伴，聊天过滤、名称保护和宏命令可按需开启。若 SMP 服务器限制自动操作，保留显示类模块并关闭自动化模块。

### 生存挂机（单人或获准挂机环境）

- 建议组合：`anti_afk`、`auto_eat`、`auto_reconnect`、`auto_respawn`、`inventory_manager`、`fullbright`、`coords_fps`、`clock`、`watermark`、`armor_status`、`potion_status`、`chat_filter`、`name_protect`、`macros`、`panic`。
- 理由：前四项分别面向防挂机动作、进食、断线重连和死亡后重生；`inventory_manager` 可用于背包整理，其余用于查看状态或个人聊天体验，`panic` 可在需要时快速关闭自动化模块。自动挂机行为可能违反服务器规则，只在单人或明确允许的环境使用。

## 现有预设可补充项

五份 `config/profiles/*.json` 都未启用 `no_click_delay` 或 `duel_info`；可分别在近战场景和需要查看决斗信息的场景按需加入。HUD 模块的启用情况各不相同：`legit` 已启用 `clock`、`compass`、`friends` 等，`skywars` 已启用 `friends` 和 `keystrokes`，`balanced` 已启用 `clock`、`keystrokes`、`reach_display` 等；其余控件可按个人布局补充。`auto_item` 已在 `balanced` 与 `bedwars` 启用，`inventory_manager` 和 `throw_debuff` 已在 `bedwars` 启用，`chat_filter`、`name_protect` 已在 `balanced` 启用，`macros` 与 `rearview` 已在 `rage` 启用。这里仅作配置建议，本次不改 JSON；启用前应结合具体服务器规则和个人偏好决定。

## 场景参数建议

这些值直接取自对应 JSON 中存在的设置项；某档案没有为某模块写入设置时，使用模块默认值，不在这里臆造参数。AimAssist 的 `smooth_speed`、`max_step`、`switch_margin` 和 `sticky_ticks`，以及 AutoClicker 的 `jitter_mode`，都可以在对应的 `settings.aim_assist` 或 `settings.auto_clicker` 中覆盖。例如：

```json
{
  "settings": {
    "aim_assist": {"smooth_speed": 0.5, "max_step": 10},
    "auto_clicker": {"jitter": 10, "jitter_mode": "UNIFORM"}
  }
}
```

| 场景 | 参考参数 |
| --- | --- |
| 空岛战争 | 参考 `skywars.json`：`aim_assist` range 12 / speed 130 / smoothness 0.7；`auto_clicker` cps 11 / jitter 0.16；`reach` mode `LEGIT` / min 3.0 / max 3.2；`velocity` horizontal 80 / vertical 100；`anti_fireball` range 6 / delay 1。 |
| 起床战争 | 参考 `bedwars.json`：`aim_assist` 12 / 130 / 0.7；`auto_clicker` 11 / 0.16；`reach` mode `STATIC` / range 3.15；`scaffold` rotation `STATIC` / tower `true`；`chest_stealer.only_valuable` 为 `true`。 |
| Bedwars PvP | 参考 `bedwars.json` 的交战项：`aim_assist` 12 / 130 / 0.7；`auto_clicker` 11 / 0.16；`w_tap` chance 0.8 / delay 2；`hit_select` `DYNAMIC` / wait_ticks 2；`velocity` horizontal 75 / vertical 100。 |
| SMP | 参考 `legit.json` 的温和辅助与显示参数：`aim_assist` 10 / 110 / 0.8；`auto_clicker` cps 10 / jitter 0.15 / burst `false`；`velocity` horizontal 85 / vertical 100；`watermark` mode `MINIMAL`。生存模块未在这些预设中设置时保留其模块默认值。 |
| 生存挂机 | 对于 `anti_afk`、`auto_eat`、`auto_reconnect`、`auto_respawn`，五份预设均未提供场景参数，使用模块默认值；显示项可沿用 `legit.json` 的 `watermark` `MINIMAL`、显示 FPS 和 ping。 |

## 自定义、安装与导入

1. 复制一个预设到用户档案目录，并用新的文件名保存。例如 PowerShell：

   ```powershell
   New-Item -ItemType Directory -Force "$HOME\.aac\profiles" | Out-Null
   Copy-Item .\config\profiles\bedwars.json "$HOME\.aac\profiles\my-bedwars.json"
   ```

2. 编辑 JSON 的 `name`、`description` 和 `moduleState`。`enabled` 用模块 ID 映射布尔值，`keybinds` 用模块 ID 映射整数键码，`settings` 按模块 ID 再嵌套各设置名和值。可参考 `config/profiles/*.json`。模块 ID 必须与 `Modules.ids()` 一致；未列出的 ID 会被忽略，省略的设置会恢复该模块默认值。
3. 启动 AAC，在 ClickGUI 顶部点击 `P: <当前档案名>`，循环切换到已安装的档案。切换时会自动保存当前档案。文件名不含 `.json` 的部分就是档案名。
4. `ProfileStore` 将档案保存为 UTF-8 JSON。存储文件的核心格式为 `{"name":"档案名","moduleState":{"enabled":{},"keybinds":{},"settings":{}}}`；它也支持把只含 `name` 和 `moduleState` 的 JSON 编成 Base64 导入码。导出/导入码由 `ProfileStore.export()` 与 `importFrom()` 处理。`ProfileStore` 的保存会写入并覆盖同名 `.json` 文件；导入成功后仍需将档案保存到档案目录，才能在列表中切换。

## 反检测与使用边界

`legit` 档位的数值更保守，例如较低的 Aim Assist range/speed、10 CPS、较低 jitter、关闭 burst，以及较弱的 Velocity 水平缩放。`balanced` 和 `rage` 参数更激进，模块也更多。保守参数不代表不可检测，也不保证符合任何服务器规则；多人环境应优先遵守服务器规定，避免使用被禁止的自动战斗、透视或自动化功能。

报告行数：125
