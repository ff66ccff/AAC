# AAC 使用示例

## 1. 用本地聊天命令查看状态和切换模块

建议先在单人世界打开聊天栏，试试下表中的[内置命令](../modules/aac-core/src/main/java/dev/aac/core/command/BuiltinCommands.java)。AAC 去掉首尾空白后，只处理以半角点号 `.` 开头且长度至少为两个字符的消息。正常拦截时，即使命令名拼错，AAC 也会在本地处理。单独的 `.`、`/help` 和普通聊天仍走游戏原有的发送流程。

**联机时，服务器可能收到命令反馈。** Minecraft 1.8.9 的原版、OptiFine（OBF）和 Forge（SRG）已接入聊天发送入口。`VanillaBridge` 可能把反馈作为聊天消息发出。如果拦截失效，命令原文也可能发出。

| 输入 | 简写或别名 | 预期结果 |
| --- | --- | --- |
| `.help` | `.h`、`.?` | 列出五条内置命令。 |
| `.modules` | `.list` | 按注册顺序列出模块和状态，例如 `sprint(on)` 或 `sprint(off)`。 |
| `.toggle sprint` | `.t sprint` | 切换疾跑模块。若原来为 `on`，反馈为 `toggled sprint off`。再输入一次可恢复。 |
| `.lang zh_cn` | `.language zh_cn` | 切换到简体中文。输入 `.lang` 可查看当前语言。 |
| `.profile balanced` | `.p balanced` | 加载已安装的 `balanced` 档案。若返回 `Unknown profile: balanced`，按下一节复制文件，再用 `.profile` 查看列表。 |

**CheatBreaker（CB）2026.11.0** 已有[聊天发送入口的插桩记录](CB_CHAT_HOOK.md)。当前 `CbBridge.chat(String)` 是空实现，不能依靠聊天栏反馈判断命令是否生效。试用 `.toggle sprint` 后，可按 ~（默认菜单键）打开 ClickGUI，查看疾跑开关是否变化。命令拦截、反馈显示和普通聊天发送仍待在游戏内逐项验证。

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
2. 在 `moduleState.settings` 中添加 `"clock": {"mode": "12H"}`，与相邻条目用逗号分隔。已有 `clock` 对象时，只改它的 `mode`。保留其他设置，并确认 `moduleState.enabled` 中有 `"clock": true`。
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

手改文件请在启动前完成，渲染器只加载一次布局。若 GUI 尺寸不同，按 ~（默认菜单键）打开 ClickGUI，点击 `HUD`，用左键拖动控件，松开即保存。**右键会重置并保存全部控件的位置。**

编辑器允许预览已关闭模块的控件。正常游戏中，开启 `reach_display` 和 `duel_info` 后，若没有有效的攻击距离或当前决斗，控件会分别显示 `Reach --` 和 `No duel`。好友列表为空时，`friends` 会隐藏。详见 [HUD 控件与布局](HUD_WIDGETS.md)。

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

也可在 ClickGUI 的模块设置区点击方括号，看到 `[press key...]` 后按目标键。避开当前 ClickGUI 菜单键（默认 `~`，键码 41，可在底部 `MENU` 按钮或 `config.json` 修改）和 Esc（1）。`skywars` 和 `bedwars` 已用 **F**（33）绑定 `aim_assist`。其他键码见 [KeyNames.java](../modules/aac-core/src/main/java/dev/aac/core/state/KeyNames.java) 和[按键指南](KEYBINDS.md)。

## 5. 按场景组合模块

以下从[场景档案与模块推荐](LOADOUTS.md)中选取常用组合。可在 ClickGUI 中按模块 ID 查找并调整开关。表中的 `模块 ID.设置键` 表示 `moduleState.settings` 下的两层字段，写入 JSON 时请按第 2 节的时钟示例嵌套。多人游戏请遵守服务器规则。

| 场景 | 建议组合 | 调整示例 |
| --- | --- | --- |
| PvP 练习 | `sprint`、`w_tap`、`hit_select`、`keystrokes` | 从 `balanced` 开始，保留 `hit_select.mode = "DYNAMIC"` 和 `hit_select.wait_ticks = 2`，用按键显示观察操作节奏。 |
| 空岛战争 | `auto_armor`、`auto_tool`、`anti_fireball`、`projectiles` | `skywars` 已启用这四项，投射物设置为 `projectiles.mode = "BOTH"`、`projectiles.distance = 64`。 |
| 起床战争 | `bridge_assist`、`scaffold`、`auto_tool`、`inventory_manager` | `bedwars` 中 `scaffold.rotation = "STATIC"`、`scaffold.tower = true`。只练交战时可关闭前两项。 |
| SMP 挂机 | `coords_fps`、`clock`、`armor_status`、`potion_status` | 在个人档案中保留这四项查看状态。仅在明确允许自动挂机的环境按需加入 `anti_afk`、`auto_eat`。五份预设均未开启这两项。 |

在 CB 上，`auto_armor` 和 `armor_switch` 只在玩家自身容器中尝试换装，打开箱子时会跳过。单独开启 `refill` 也不会自动补充快捷栏。具体限制见 [CB 接线计划](CB_WIRING_PLAN.md)。

## 6. 校验仓库预设、语言文件和工具

当前 [`Modules.ids()`](../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 登记了 99 个模块 ID，简体中文和英文语言文件各有 784 个顶层键，键名集合相同。在仓库根目录运行一次综合检查即可。

```sh
python tools/check_all.py
```

`check_all.py` 先检查 Python 语法并运行 `test_tools.py` 回归测试，再检查档案、翻译、Markdown 相对链接、文档统计和 Java 源码。默认跳过 Gradle 测试。

若已构建 `modules/aac-agent/build/libs/aac-agent.jar`，还会运行 `scan_detection.py` 和 `verify_agent_jar.py`。扫描采用报告模式，`PASS-INFO` 表示报告生成成功，仍可能有命中项。缺少 JAR 时，这两项均显示 `SKIP`。

只想复查某一项时，可单独运行下表中的命令。

| 命令 | 检查内容 |
| --- | --- |
| `python tools/test_tools.py` | 运行工具回归测试，覆盖模块和设置 ID 解析、翻译键差异、链接处理、档案、文档统计及扫描报告格式。 |
| `python tools/verify_profiles.py` | 检查 `config/profiles/*.json` 的模块 ID、键码、设置键和值。检查范围不含个人档案目录和 `hud.json`。 |
| `python tools/check_i18n.py` | 对比中英文键名，并检查模块名称、说明和设置的翻译键是否齐全。 |

完整参数和测试范围见[工具说明](../tools/README.md)和[测试指南](TESTING.md)。

## 7. 理解当前渲染与网络功能边界

- `xray` 已在 Vanilla、Forge 和 Lunar 接入方块绘制判定，默认使用内置白名单（`xray.show_all = false`）。修改设置后不会自动重建区块。被遮挡的矿石能否显示、关闭后地形能否恢复，仍待实测。
- `chams` 在实体绘制前着色，正常返回时恢复颜色、纹理和多边形状态。绘制异常退出后的画面仍待检查。
- `block_esp`、`search` 和 `spawner_finder` 支持方块筛选与 2D 屏幕投影。标记跟随效果、3D 轮廓和填充请按[游戏内验证计划](IN_WORLD_TEST_PLAN.md)分别核实。

`blink` 与 `fake_lag` 在 `VanillaBridge` 中共用一个先进先出的队列，最多暂存 512 个出站包。两者同时命中时，包只入队一次，等两项释放条件都满足后才重发。队列满时新包直接放行，连接或世界变化会清空队列。CB 尚未接入通用网络包回调。自动化测试使用模拟连接，实际联机顺序和重连行为仍待验证，详见[网络 Hook 记录](NETWORK_HOOKS.md)。

CB 2026.11.0 与 Lunar 1.8.9 的[热注入验证记录](VERIFICATION_LOG.md)显示，注入后 tick 计数持续增长。进入世界后的 HUD、ClickGUI、渲染效果和目标数据仍需单独验证。

从源码看，触发 `panic` 后，`OverlayRenderer` 会调用 `disableAllModules()`。实际停用效果、`-Daac.nolog=true` 对两类文件日志的影响，以及 `aim_assist.smooth_speed`、`aim_assist.max_step`、`auto_clicker.jitter` 和 `auto_clicker.jitter_mode` 的表现仍待实测。

参考仓库、用途和许可见[参考项目记录](REFERENCES.md)。
