# AAC 使用示例

## 1. 在聊天栏查看状态和切换模块

Minecraft 1.8.9 的聊天命令支持 OBF（原版、OptiFine）和 SRG（Forge）。CheatBreaker 尚未接入聊天命令，可按右 Shift 打开 ClickGUI 操作。

在聊天栏逐条输入，开头用半角点号 `.`。建议先在单人世界试用。正常拦截时 AAC 会处理原命令，但 `VanillaBridge` 可能把反馈发到服务器。拦截失效时，原文也可能发出。详见[聊天命令说明](COMMAND_HOOKS.md)。

| 输入 | 预期结果 |
| --- | --- |
| `.help` | 列出五条内置命令。输入 `/help` 会走游戏原有的聊天流程。 |
| `.modules` | 按注册顺序列出模块和状态，例如 `sprint(on)` 或 `sprint(off)`。 |
| `.toggle sprint` | 切换疾跑模块。若原来为 `on`，反馈为 `toggled sprint off`。再输入一次可恢复。 |
| `.lang zh_cn` | 切换到简体中文。输入 `.lang` 可查看当前语言。 |
| `.profile balanced` | 加载已安装的 `balanced` 档案。若返回 `Unknown profile: balanced`，按下一节复制文件，再用 `.profile` 查看列表。 |

**需要保留当前改动时，先打开再关闭 ClickGUI。** 关闭界面和点击顶部的 `P:` 切换档案都会先保存当前档案。直接输入 `.profile balanced` 会加载目标档案，跳过保存步骤。

## 2. 选择预设并创建个人档案

下表按[仓库预设](../config/profiles/)中 `moduleState.enabled` 为 `true` 的条目统计。模块能否在游戏里执行相应操作，还取决于客户端提供的数据和接口。

| 档案 | 已启用 | 适合的需求 |
| --- | ---: | --- |
| [legit](../config/profiles/legit.json) | 19 | 想保留时钟、指南针与按键显示，使用较低强度的辅助。仍启用了 `aim_assist` 和 `auto_clicker`。 |
| [balanced](../config/profiles/balanced.json) | 29 | 兼顾战斗、探索和补给，包含 `radar`、`search` 和 `auto_item`。 |
| [rage](../config/profiles/rage.json) | 34 | 在本地做高强度功能测试，包含 `silent_aura`、`backtrack` 和 `blink`。 |
| [skywars](../config/profiles/skywars.json) | 21 | 空岛近战和换装，另有 `projectiles`、`anti_fireball` 和 `friends`。 |
| [bedwars](../config/profiles/bedwars.json) | 25 | 起床战争跑图、搭桥和整理背包，包含 `bridge_assist`、`scaffold` 和 `inventory_manager`。 |

默认档案目录是 `~/.aac/profiles/`。下面的 PowerShell 示例从仓库根目录安装 `balanced`，再复制一份供自定义。已存在的文件会跳过。

```powershell
$dir = Join-Path $HOME '.aac\profiles'
New-Item -ItemType Directory -Force -Path $dir | Out-Null
foreach ($name in 'balanced', 'my-balanced') {
    $file = Join-Path $dir "$name.json"
    if (-not (Test-Path -LiteralPath $file)) {
        Copy-Item -LiteralPath '.\config\profiles\balanced.json' -Destination $file
    }
}
```

1. 用 UTF-8 打开 `~/.aac/profiles/my-balanced.json`，把顶层 `name` 改为 `"my-balanced"`。档案列表使用去掉 `.json` 的文件名。
2. 在已有的 `moduleState.settings` 对象中追加 `"clock": {"mode": "12H"}`，和相邻条目用逗号分隔。保留其他设置以及 `moduleState.enabled` 中的 `"clock": true`。
3. 保存后输入 `.profile my-balanced`，或在 ClickGUI 顶部点击 `P:` 后的档案名循环切换。时钟应以 12 小时制显示本地时间，带秒和 AM/PM。

如果设置了 `-Daac.home`，请将示例中的 `~/.aac` 换成指定目录。更多字段见[配置与档案](CONFIGURATION.md)。

## 3. 布置 13 个 HUD 控件

各档案共用 `~/.aac/hud.json`。下面按缩放后的 **960 × 540** GUI 排布，左下放按键，右下放雷达，顶部中央留给目标信息。整数 `x`、`y` 表示控件左上角距屏幕左边、上边的像素数。只想移动几个控件时，保留对应条目即可，其余控件采用默认位置。

```json
{
  "watermark":     {"x": 8,   "y": 8},
  "coords":        {"x": 8,   "y": 26},
  "compass":       {"x": 8,   "y": 44},
  "clock":         {"x": 8,   "y": 62},
  "armor":         {"x": 8,   "y": 88},
  "potions":       {"x": 8,   "y": 156},
  "keystrokes":    {"x": 8,   "y": 458},
  "reach_display": {"x": 208, "y": 8},
  "duel_info":     {"x": 208, "y": 26},
  "friends":       {"x": 208, "y": 80},
  "target_info":   {"x": 420, "y": 8},
  "arraylist":     {"x": 792, "y": 8},
  "radar":         {"x": 888, "y": 468}
}
```

布局只保存位置。游戏中还要在档案里开启对应模块。以下五组的控件 ID 与模块 ID 不同，其余八组同名。

| `hud.json` 控件 | `coords` | `potions` | `armor` | `arraylist` | `target_info` |
| --- | --- | --- | --- | --- | --- |
| `moduleState.enabled` 模块 | `coords_fps` | `potion_status` | `armor_status` | `text_gui` | `target_indicator` |

手改文件请在启动前完成，渲染器只加载一次布局。若 GUI 尺寸不同，按右 Shift 打开 ClickGUI，点击 `HUD`，用左键拖动控件，松开即保存。**右键会重置并保存全部控件的位置。**

编辑器允许预览已关闭模块的控件。正常游戏中，`reach_display`、`duel_info` 和 `friends` 分别需要命中记录、决斗数据和好友名单。详见 [HUD 控件与布局](HUD_WIDGETS.md)。

## 4. 给模块绑定按键

把下列绑定合并到个人档案已有的 `moduleState.keybinds` 中，保留原有的 `enabled` 和 `settings`。键使用模块 ID，值使用整数键码。

```json
{
  "moduleState": {
    "keybinds": {
      "sprint": 34,
      "clock": 35,
      "keystrokes": 37
    }
  }
}
```

加载档案并关闭 ClickGUI 后，按 **G**（34）切换疾跑，按 **H**（35）切换时钟，按 **K**（37）切换按键显示。按住只切换一次。多个模块共用一键时会一起切换。删除条目或写入 `-1` 可解除绑定。

也可在 ClickGUI 的模块设置区点击方括号，看到 `[press key...]` 后按目标键。避开全局键右 Shift（54）和 Esc（1）。`skywars` 和 `bedwars` 已用 **F**（33）绑定 `aim_assist`。其他键码见 [KeyNames.java](../modules/aac-core/src/main/java/dev/aac/core/state/KeyNames.java) 和[按键指南](KEYBINDS.md)。

## 5. 按场景组合模块

以下从[场景档案与模块推荐](LOADOUTS.md)中选取常用组合。可在 ClickGUI 中按模块 ID 查找并调整开关。多人游戏请遵守服务器规则。

| 场景 | 建议组合 | 调整示例 |
| --- | --- | --- |
| PvP 练习 | `sprint`、`w_tap`、`hit_select`、`keystrokes` | 从 `balanced` 开始，保留 `hit_select.mode` 为 `DYNAMIC`、`hit_select.wait_ticks` 为 `2`，用按键显示观察操作节奏。 |
| 空岛战争 | `auto_armor`、`auto_tool`、`anti_fireball`、`projectiles` | `skywars` 已启用这四项，投射物设置为 `projectiles.mode = "BOTH"`、`projectiles.distance = 64`。 |
| 起床战争 | `bridge_assist`、`scaffold`、`auto_tool`、`inventory_manager` | `bedwars` 中 `scaffold.rotation = "STATIC"`、`scaffold.tower = true`。只练交战时可关闭前两项。 |
| SMP 挂机 | `coords_fps`、`clock`、`armor_status`、`potion_status` | 在个人档案中保留这四项查看状态。仅在明确允许自动挂机的环境按需加入 `anti_afk`、`auto_eat`。五份预设均未开启这两项。 |

## 6. 校验仓库预设和语言文件

当前 `Modules.ids()` 登记 99 个模块 ID，中英文语言文件各有 441 个顶层键。在仓库根目录按需运行。只想做一次综合检查时，直接执行第三条即可。

```sh
python tools/verify_profiles.py
python tools/check_i18n.py
python tools/check_all.py
```

- `verify_profiles.py` 检查 `config/profiles/*.json` 中的模块和设置 ID。它不会扫描 `~/.aac/profiles/` 或 `hud.json`。
- `check_i18n.py` 对比中英文语言键，并检查模块名称、说明和设置键是否齐全。
- `check_all.py` 汇总档案、i18n、文档、Markdown 相对链接和 Java 源码静态检查，默认跳过 Gradle 测试。当前预设分别启用 legit 19、balanced 29、rage 34、skywars 21、bedwars 25 个模块；这些计数仅表示档案开关，不代表游戏功能已验收。

## 7. 理解当前渲染与网络功能边界

`xray` 已接入 Vanilla、Forge 和 Lunar 的方块绘制取消判定，默认 `show_all=false` 并使用内置白名单；设置变化后的区块重建、包围矿石显示和关闭后的地形恢复尚未进世界验证。`chams` 已接入实体绘制前着色和正常返回时的颜色、纹理及多边形状态恢复；异常退出的兜底清理和后续画面状态仍待实测。`block_esp`、`search`、`spawner_finder` 当前提供方块筛选与 2D 屏幕投影，标记跟随效果待测，不能当作 3D 世界轮廓或填充已完成。按[游戏内验证计划](IN_WORLD_TEST_PLAN.md)逐项记录结果。

`blink` 与 `fakelag` 在 VanillaBridge 中共用最多 512 个出站包的 FIFO 暂存队列：Blink 按包数/等待时间释放，FakeLag 按战斗判定和延迟释放；同时命中只入队一次。队列满时新包放行，连接或世界变化会清空队列，CB 尚无通用网络包 hook。自动化测试覆盖模拟连接，真实客户端线程、联机顺序和重连仍需验证，详见[网络 Hook 记录](NETWORK_HOOKS.md)。

CB 2026.11.0 与 Lunar 1.8.9 的热 attach 均有实测记录，tick 持续增长；这证明注入和对应回调运行，不证明进入世界后的 HUD、ClickGUI、渲染模块或目标数据正确。具体采样与限制见[验证记录](VERIFICATION_LOG.md)。Panic 的 `disableAllModules()`、AimAssist 的 `smooth_speed` / `max_step`、AutoClicker 的 `jitter` / `jitter_mode`，以及 `-Daac.nolog=true` 对两类文件日志的抑制，目前属于源码核对，游戏内行为仍待验证。参考仓库、用途和许可对照见[参考项目记录](REFERENCES.md)。
