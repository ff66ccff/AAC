# AAC 按键指南

## 1. 全局按键与 ClickGUI

| 按键 | 键码 | 操作 |
| --- | ---: | --- |
| `RSHIFT`（右 Shift） | `54` | 在主菜单或游戏中没有其他界面阻挡时，按下沿切换 ClickGUI；ClickGUI 打开时再次按下会关闭它。 |
| `ESC` | `1` | 关闭 ClickGUI。它的全局处理优先于搜索输入和按键绑定监听，因此在这两种状态下按 `ESC` 也会关闭整个界面。 |

有其他游戏界面阻挡时，ClickGUI 不会打开；如果已经打开，检测到阻挡界面后会关闭。ClickGUI 关闭时会保存当前档案。

### 搜索输入

左键点击 ClickGUI 顶部的 `Search...` 搜索框开始输入。输入采用按键沿检测，按住一个键不会重复追加字符。

| 按键 | 操作 |
| --- | --- |
| `A`–`Z` | 追加对应的小写字母。 |
| `0`–`9` | 追加数字。 |
| `SPACE` | 追加空格。 |
| `MINUS` | 追加连字符 `-`。 |
| `BACKSPACE` | 删除搜索内容的最后一个字符。 |
| `ENTER` | 结束输入并保留当前搜索条件。 |
| `ESC` | 由全局输入处理关闭 ClickGUI。 |

点击搜索框以外的空白区域会结束搜索输入。搜索条件仍保留在 ClickGUI 状态中。

### 设置模块按键

1. 左键点击模块行选择模块；直接点击模块行本身会切换模块开关。
2. 在右侧设置区点击显示当前键名的按钮，例如 `[NONE]` 或 `[F]`。按钮变为 `[press key...]` 后进入监听状态。
3. 按下要绑定的键盘按键即可写入绑定。当前监听只读取键盘键码 `2`–`255`，不读取鼠标按钮；`RSHIFT` 和 `ESC` 是全局按键，应避免用它们作模块绑定。
4. 再次点击绑定按钮，或点击空白区域，会取消监听并保留原来的绑定。关闭 ClickGUI 时，当前档案会保存。

按键绑定按钮接收的是一次新的按键沿。若同一个键已经绑定给多个模块，关闭 ClickGUI 后按下该键会按模块注册顺序切换所有匹配模块。

## 2. 模块按键

ClickGUI 打开时暂停模块快捷键检测。关闭后，`pollModuleBinds` 会读取当前档案中的绑定，并跳过全局保留键 `RSHIFT`（`54`）和 `ESC`（`1`）。

`BindManager` 对按键做防抖：第一次 `onKeyDown` 会切换所有绑定到该键的模块，每个模块只切换一次；按住不放不会重复触发。对应的 `onKeyUp` 清除记录，下一次按下才能再次切换。多个模块使用同一键时，切换顺序是模块注册顺序。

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

模块 ID 必须是已注册模块，值必须是整数且不小于 `-1`。缺少某个模块的条目，或值为 `-1`，都表示未绑定。保存状态时会省略所有未绑定模块，所以实际保存的 `keybinds` 通常只包含已绑定条目；没有绑定时为 `{}`。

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

## 3. 预设档案中的绑定

以下内容来自当前 `config/profiles/*.json` 的 `moduleState.keybinds`：

| 档案 | `keybinds` 原值 | 效果 |
| --- | --- | --- |
| `config/profiles/balanced.json` | `{}` | 无模块按键。 |
| `config/profiles/bedwars.json` | `{"aim_assist":33}` | 按 `F`（键码 `33`）切换 `aim_assist`。 |
| `config/profiles/legit.json` | `{}` | 无模块按键。 |
| `config/profiles/rage.json` | `{}` | 无模块按键。 |
| `config/profiles/skywars.json` | `{"aim_assist":33}` | 按 `F`（键码 `33`）切换 `aim_assist`。 |

## 4. HUD 编辑器

1. 打开 ClickGUI，左键点击顶部的 `HUD` 按钮进入 HUD 编辑器。
2. 编辑器会给可编辑控件绘制轮廓。左键按下控件后保持按住并移动鼠标，即可拖动控件；松开左键结束拖动并保存布局。
3. 单击鼠标右键会清除全部自定义位置，恢复渲染器默认位置，并立即将空布局 `{}` 保存到文件。
4. 按 `RSHIFT` 或 `ESC` 会关闭 HUD 编辑器和 ClickGUI。

坐标使用缩放后的 GUI 坐标，表示控件左上角相对屏幕左上角的位置；拖动时坐标会按屏幕边界限制。布局默认保存在 `~/.aac/hud.json`，文件内容是扁平对象，格式为 `{"id":{"x":int,"y":int}}`。例如：

```json
{
  "watermark": {"x": 12, "y": 8},
  "radar": {"x": 320, "y": 180}
}
```

布局只保存已经自定义过的位置；未出现在文件中的控件继续使用默认位置。HUD 编辑器会显示全部可编辑控件，包括当前关闭的模块对应控件。拖动释放或右键重置时写入文件；首次绘制 HUD（包括编辑器预览）时从该文件读取。

### 控件 ID

可拖动控件及 ID 以 `HudWidgetRegistry` 注册表为准，共 13 个：

| 常量 | JSON ID | 控件 |
| --- | --- | --- |
| `WATERMARK` | `watermark` | AAC 水印。 |
| `COORDS` | `coords` | 坐标与朝向。 |
| `POTIONS` | `potions` | 药水效果。 |
| `ARMOR` | `armor` | 护甲状态。 |
| `ARRAYLIST` | `arraylist` | 已启用模块列表。 |
| `KEYSTROKES` | `keystrokes` | WASD、空格和鼠标点击统计。 |
| `TARGET_INFO` | `target_info` | 目标信息。 |
| `RADAR` | `radar` | 雷达。 |
| `CLOCK` | `clock` | 当前时间。 |
| `COMPASS` | `compass` | 当前朝向。 |
| `REACH_DISPLAY` | `reach_display` | 最近的攻击距离显示。 |
| `DUEL_INFO` | `duel_info` | 对战信息。 |
| `FRIENDS` | `friends` | 好友列表。 |

