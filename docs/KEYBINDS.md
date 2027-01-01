# AAC 按键指南

## 1. 全局按键与 ClickGUI

| 按键 | 键码 | 操作 |
| --- | ---: | --- |
| `~`（波浪号/反引号，默认菜单键，可改） | `41`（默认） | 在主菜单或游戏中没有其他界面阻挡时，按下沿切换 ClickGUI；ClickGUI 打开时再次按下会关闭它。默认键码 `41` 对应 `GRAVE`。 |
| `ESC` | `1` | 在非搜索、非按键捕获状态下关闭已打开的 ClickGUI；搜索时结束搜索，模块绑定监听时取消监听并保留原绑定。 |

有其他游戏界面阻挡时，ClickGUI 不会打开；如果已经打开，检测到阻挡界面后会关闭。ClickGUI 关闭时会保存当前档案。

### 修改 ClickGUI 菜单键

1. ClickGUI 底部右侧有 `MENU: <键名>` 按钮（默认显示 `MENU: ~`）。
2. 左键点击该按钮进入监听状态（显示 `Press key...`），按任意键盘键（键码 `2`–`255`）即可设为新的菜单键并立即保存。
3. 按 `ESC` 取消监听并保留原键；按 `DELETE` 恢复默认 `~`；右键点击 `MENU` 按钮也恢复默认。
4. 配置保存在 `~/.aac/config.json`，字段为 `"menuKey": 41`（整数键码）。也可以关闭游戏后手动编辑该字段；非法值会回退到默认 `~`（`41`）。
5. 模块按键绑定、宏和 FreeCam/FreeLook/Rearview 等功能键会跳过当前菜单键和 `ESC`；`HOME` 不再保留，可作为普通模块键。

### 搜索输入

左键点击 ClickGUI 顶部的 `Search...` 搜索框开始输入。搜索输入按键沿处理，按住一个键不会重复追加字符。

| 按键 | 操作 |
| --- | --- |
| `A`–`Z` | 追加对应的小写字母。 |
| `0`–`9` | 追加数字。 |
| `SPACE` | 追加空格。 |
| `MINUS` | 追加连字符 `-`。 |
| `BACKSPACE` | 删除搜索内容的最后一个字符。 |
| `ENTER` | 结束输入并保留当前搜索条件。 |
| `ESC` | 由全局输入处理关闭 ClickGUI。 |

点击搜索框以外的空白区域会结束搜索输入；搜索条件仍保留在 ClickGUI 状态中。

### 设置模块按键

1. 左键点击模块行选择模块；直接点击模块行本身会切换模块开关。
2. 在右侧设置区点击显示当前键名的按钮，例如 `[NONE]` 或 `[F]`。按钮变为 `[press key...]` 后进入监听状态。
3. 按下要绑定的键盘按键即可写入绑定。录入监听扫描键盘键码 `2`–`255`，不读取鼠标按钮；按 `ESC` 或 `DELETE` 会把该模块绑定清空为 `NONE`（不写入按键），当前 ClickGUI 菜单键（默认 `~`，键码 `41`）监听时会被忽略。
4. 右键绑定按钮可直接清空为 `NONE`；再次点击绑定按钮或点击空白区域会取消监听并保留原来的绑定。关闭 ClickGUI 时，当前档案会保存。

## 2. 模块按键

普通模块按键由 `OverlayRenderer` 在每次更新输入时轮询。ClickGUI 打开时跳过轮询；关闭后读取当前档案里的绑定，并跳过当前 ClickGUI 菜单键（默认 `~`，`41`，可在 `config.json` 中配置）和 `ESC`（`1`）。未绑定的模块不会进入轮询。

### 防抖与触发顺序

`BindManager.onKeyDown(keyCode)` 会记录已经按下的键。第一次检测到按下时，它调用 `onKey(keyCode)`，切换所有使用该键的模块；同一个键保持按住期间的后续轮询返回空列表，不会重复切换。`onKeyUp(keyCode)` 清除记录，松开后下一次按下才会再次触发；需要整体清除状态时可以调用 `releaseAll()`。

同一个键可以绑定给多个模块。`onKey` 按 `ModuleManager.all()` 的模块注册顺序逐个切换，因此共享按键的触发顺序是注册顺序，而不是模块 ID 的字典序。

### 冲突检测

绑定不会因为多个模块共用一个键而自动失效。`BindManager` 提供两个查询接口：

- `conflicts()` 返回当前所有冲突。只有至少两个不同模块使用同一个正键码时才算冲突；结果按键码升序排列，每条冲突中的模块 ID 按字典序排列。未绑定值 `-1` 和键码 `0` 不参与冲突统计。
- `wouldConflict(moduleId, keyCode)` 检查把 `keyCode` 分配给 `moduleId` 是否会撞上另一个模块当前使用的同一键码。它只查询，不修改任何绑定；空模块 ID、非正键码和当前模块自身都不会报告冲突。

普通模块共享按键时会联动。需要避免联动时，可在保存或录入绑定前使用上述接口检查。

### Panic 紧急关闭

先启用 `panic`，设置模块键或 `emergency_keys`。菜单键和 Esc 保留。游戏内没有其它界面阻挡时，Panic 优先于同键的模块、宏和相机操作。在 ClickGUI 或 HUD 编辑器中也能触发，录入按键或编辑文本时暂停。`TOGGLE` 和 `HOLD` 均在首次按下时全关，持续按住和松开都不会恢复模块，同时按下的普通绑定需要松开后重新按下。

触发时保留设置与绑定，关闭所有模块，清理自动输入、待发队列和计时器倍率，尝试保存当前档案。默认关闭 AAC 界面。Vanilla 会等按键和鼠标按键释放后再恢复游戏焦点。模拟事件队列覆盖了这条路径，实际窗口、物理按键和鼠标抓取仍需按[进世界测试计划](IN_WORLD_TEST_PLAN.md)验证。

### 档案中的 `keybinds` 格式

档案的 `moduleState.keybinds` 是一个“模块 ID 到整数键码”的 JSON 对象：

```json
{
  "moduleState": {
    "keybinds": {
      "aim_assist": 33
    }
  }
}
```

模块 ID 必须是已注册模块，值必须是整数且不小于 `-1`。缺少某个模块的条目或值为 `-1` 都表示未绑定。保存状态时会省略所有未绑定模块，所以没有绑定时通常保存为 `{}`。

### `KeyNames` 键码规则

`KeyNames.name` 将键码转换为界面显示名称。有效值由 `KeyNames.isValid` 定义为 `-1`、键盘范围 `0`–`255`，以及鼠标范围 `1000`–`1002`。

| 键名 | 键码 | 键名 | 键码 | 键名 | 键码 |
| --- | ---: | --- | ---: | --- | ---: |
| A | 30 | J | 36 | S | 31 |
| B | 48 | K | 37 | T | 20 |
| C | 46 | L | 38 | U | 22 |
| D | 32 | M | 50 | V | 47 |
| E | 18 | N | 49 | W | 17 |
| F | 33 | O | 24 | X | 45 |
| G | 34 | P | 25 | Y | 21 |
| H | 35 | Q | 16 | Z | 44 |
| I | 23 | R | 19 | | |

| 类别 | 键名与键码 |
| --- | --- |
| 未绑定 | `NONE` = `-1` |
| 鼠标 | `LMB` = `1000`，`RMB` = `1001`，`MMB` = `1002` |
| 数字行 | `1`–`9` 依次为 `2`–`10`，`0` = `11` |
| 功能键 | `F1`–`F10` 依次为 `59`–`68`，`F11` = `87`，`F12` = `88` |
| 常用键 | `ESCAPE` = `1`，`BACKSPACE` = `14`，`TAB` = `15`，`ENTER` = `28`，`SPACE` = `57`，`CAPITAL` = `58` |
| 修饰键 | `LCONTROL` = `29`，`RCONTROL` = `157`，`LSHIFT` = `42`，`RSHIFT` = `54`，`LALT` = `56`，`RALT` = `184` |
| 方向键 | `UP` = `200`，`DOWN` = `208`，`LEFT` = `203`，`RIGHT` = `205` |
| 导航与编辑 | `HOME` = `199`，`END` = `207`，`PAGEUP` = `201`，`PAGEDOWN` = `209`，`INSERT` = `210`，`DELETE` = `211` |
| 符号键 | `GRAVE` = `41`，`MINUS` = `12`，`EQUALS` = `13`，`LBRACKET` = `26`，`RBRACKET` = `27`，`BACKSLASH` = `43`，`SEMICOLON` = `39`，`APOSTROPHE` = `40`，`COMMA` = `51`，`PERIOD` = `52`，`SLASH` = `53` |
| 小键盘 | `NUMPAD_MINUS` = `74`，`NUMPAD_PLUS` = `78`，`NUMPAD0` = `82`，`NUMPAD1` = `83`，`NUMPAD2` = `84`，`NUMPAD3` = `85`，`NUMPAD4` = `86`，`NUMPAD7` = `89`，`NUMPAD8` = `90`，`NUMPAD9` = `91` |

未在 `KeyNames` 中列出的键盘键码显示为 `KEY_<code>`。键码 `1003` 及以上显示为 `MOUSE_<code-1000>`，例如 `1003` 显示为 `MOUSE_3`。当前 ClickGUI 绑定监听和模块快捷键轮询只使用键盘输入；鼠标名称只用于名称转换与识别。

## 3. 本地聊天命令与聊天 Hook

聊天命令与模块按键无关，可以直接在 Minecraft 聊天栏输入，作为切换模块、查看状态和切换配置的替代入口。命令必须以半角点号 `.` 开头；输入普通聊天、`/help` 或不带点号的文本不会调用这些本地命令。

| 命令 | 别名 | 行为 |
| --- | --- | --- |
| `.help` | `.h`、`.?` | 列出可用命令。 |
| `.toggle <module>` | `.t <module>` | 切换指定模块；模块名不区分大小写。 |
| `.modules` | `.list` | 按注册顺序列出模块及状态，例如 `sprint(on)`。 |
| `.profile [name]` | `.p [name]` | 无参数时列出配置；指定名称时切换到已有配置。 |
| `.lang [id]` | `.language [id]` | 无参数时显示当前语言；指定语言 ID 时切换语言。 |

例如，`.toggle sprint` 会切换 `sprint`，成功时反馈 `toggled sprint on` 或 `toggled sprint off`。这些命令不需要为模块设置键位，也不受 ClickGUI 打开时暂停模块按键轮询的影响。命令解析会忽略命令名大小写，参数保留原始大小写；未知的点号命令也会被本地命令入口消费并反馈 `Unknown command: <name>`。

聊天 Hook 在发送入口读取消息，只有本地命令被处理时才阻止原聊天发送。原版/OptiFine 的 OBF 入口和 Forge 的 SRG 入口已经接入；CheatBreaker（CB）的聊天 Hook 也已加入 `HookPlan.cheatbreakerChat1889()` 并完成入口插桩，当前仍待实际 CB 客户端端到端验证，详情见 [CB 聊天 Hook 调查](CB_CHAT_HOOK.md)。普通聊天、`/help`、空消息和单独的 `.` 会放行。

## 4. 预设档案中的绑定

以下内容与当前 `config/profiles/*.json` 的 `moduleState.keybinds` 保持一致：

| 档案 | `keybinds` 原值 | 效果 |
| --- | --- | --- |
| `config/profiles/balanced.json` | `{}` | 无模块按键。 |
| `config/profiles/bedwars.json` | `{"aim_assist":33}` | 按 `F`（键码 `33`）切换 `aim_assist`。 |
| `config/profiles/legit.json` | `{}` | 无模块按键。 |
| `config/profiles/rage.json` | `{}` | 无模块按键。 |
| `config/profiles/skywars.json` | `{"aim_assist":33}` | 按 `F`（键码 `33`）切换 `aim_assist`。 |

## 5. HUD 编辑器

1. 打开 ClickGUI，左键点击顶部的 `HUD` 按钮进入 HUD 编辑器。
2. 编辑器会给可编辑控件绘制轮廓。左键按下控件后保持按住并移动鼠标，即可拖动控件；松开左键结束拖动并保存布局。
3. 单击鼠标右键会清除全部自定义位置，恢复渲染器默认位置，并立即将空布局 `{}` 保存到文件。
4. 按当前菜单键（默认 `~`）或 `ESC` 会关闭 HUD 编辑器和 ClickGUI。

坐标使用缩放后的 GUI 坐标，表示控件左上角相对屏幕左上角的位置；拖动时坐标会按屏幕边界限制。布局默认保存在 `~/.aac/hud.json`，文件内容是扁平对象，格式为 `{"id":{"x":int,"y":int}}`。例如：

```json
{
  "watermark": {"x": 12, "y": 8},
  "radar": {"x": 320, "y": 180}
}
```

布局只保存已经自定义过的位置；未出现在文件中的控件继续使用默认位置。HUD 编辑器会显示全部可编辑控件，包括当前关闭的模块对应控件。拖动释放或右键重置时写入文件；首次绘制 HUD（包括编辑器预览）时从该文件读取。

### 控件 ID

可拖动控件及 ID 以 `HudWidgetRegistry` 的稳定注册顺序为准，共 13 个：

| 常量 | JSON ID | 控件 |
| --- | --- | --- |
| `WATERMARK` | `watermark` | AAC 水印。 |
| `COORDS` | `coords` | 坐标与朝向。 |
| `POTIONS` | `potions` | 药水效果。 |
| `ARMOR` | `armor` | 护甲状态。 |
| `ARRAYLIST` | `arraylist` | 已启用模块列表。 |
| `TARGET_INFO` | `target_info` | 目标信息。 |
| `RADAR` | `radar` | 雷达。 |
| `KEYSTROKES` | `keystrokes` | WASD、空格和鼠标点击统计。 |
| `CLOCK` | `clock` | 当前时间。 |
| `COMPASS` | `compass` | 当前朝向。 |
| `REACH_DISPLAY` | `reach_display` | 最近的攻击距离显示。 |
| `DUEL_INFO` | `duel_info` | 对战信息。 |
| `FRIENDS` | `friends` | 好友列表。 |

报告行数：181
