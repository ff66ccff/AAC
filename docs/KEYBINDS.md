# AAC 按键指南

## 1. 全局按键与 ClickGUI

| 按键 | 操作 |
| --- | --- |
| `RSHIFT`（右 Shift） | 在主菜单或世界中没有其他界面阻挡时，按一次打开 ClickGUI，再按一次关闭。 |
| `ESC` | 关闭 ClickGUI。搜索或等待绑定时也会关闭整个界面。 |

### 搜索模块

左键点击 ClickGUI 顶部的搜索框即可输入。

| 按键 | 操作 |
| --- | --- |
| `A`–`Z`、`0`–`9`、空格、`-` | 追加字符，字母按小写输入。 |
| `Backspace` | 删除最后一个字符。 |
| `Enter` | 结束输入，保留搜索条件。 |
| `ESC` | 关闭 ClickGUI。 |

### 设置模块按键

1. 将鼠标悬停在目标模块上，再移到右侧设置区，左键点击显示当前键名的按钮，如 `[NONE]`。直接左键点击模块行会切换模块开关。
2. 看到 `[press key...]` 后，按下要绑定的键盘按键（避开 `RSHIFT` 和 `ESC`）。绑定值以 LWJGL 整数键码保存，关闭 ClickGUI 时会保存当前档案。
3. 要取消绑定操作并保留原键，再次点击绑定按钮或点击空白处。确认按钮恢复显示原键名后，即可按 `ESC` 关闭界面。

**等待绑定时直接按 `ESC` 会先关闭界面，取消监听的代码不会执行。** 下次用 `RSHIFT` 打开时，模块可能误绑到这个保留键。若按钮显示 `[RSHIFT]`，请重新绑定所需按键。

## 2. 模块按键

ClickGUI 打开时暂停检测模块快捷键。关闭后，`pollModuleBinds` 会跳过全局保留键 `RSHIFT` 和 `ESC`。

`BindManager` 对按键做防抖。首次调用 `onKeyDown` 时，按注册顺序切换所有绑定到该键的模块，每个模块只切换一次。按住不放不会重复触发，松开后由 `onKeyUp` 清除记录，下次按下才能再次切换。

### 档案格式

档案中的 `moduleState.keybinds` 格式为 `{"模块id": keyCode}`。加载时，键码为 `-1` 或未列出的模块均视为未绑定。保存时会省略未绑定的模块。以下示例将 `sprint` 绑定到 `G`，将 `coords` 设为未绑定。

```json
{
  "moduleState": {
    "keybinds": {
      "sprint": 34,
      "coords": -1
    }
  }
}
```

### KeyNames 键码速查

`KeyNames.name` 将键码转换为显示名称。字母键码不连续，可按下表查找。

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
| 未绑定 | `NONE` = -1 |
| 鼠标 | `LMB` 左键 = 1000，`RMB` 右键 = 1001，`MMB` 中键 = 1002 |
| 数字行 | `1`–`9` 依次为 2–10，`0` = 11 |
| 功能键 | `F1`–`F10` 依次为 59–68，`F11` = 87，`F12` = 88 |
| 常用键 | `ESCAPE` = 1，`BACKSPACE` = 14，`TAB` = 15，`ENTER` = 28，`SPACE` = 57，`CAPITAL` = 58 |
| 修饰键 | `LCONTROL` = 29，`RCONTROL` = 157，`LSHIFT` = 42，`RSHIFT` = 54，`LALT` = 56，`RALT` = 184 |
| 方向键 | `UP` = 200，`DOWN` = 208，`LEFT` = 203，`RIGHT` = 205 |
| 导航与编辑 | `HOME` = 199，`END` = 207，`PAGEUP` = 201，`PAGEDOWN` = 209，`INSERT` = 210，`DELETE` = 211 |
| 常用符号 | `MINUS` = 12，`EQUALS` = 13，`GRAVE` = 41，`COMMA` = 51，`PERIOD` = 52，`SLASH` = 53 |

`KeyNames` 未列出的键盘键码显示为 `KEY_<code>`。键码从 1003 起显示为 `MOUSE_<键码减去1000>`，例如 1003 显示为 `MOUSE_3`。当前 ClickGUI 的绑定按钮和模块快捷键检测只读取键盘，鼠标键名仅供识别。

## 3. 预设档案中的绑定

| 档案 | `moduleState.keybinds` | 已绑定的模块按键 |
| --- | --- | --- |
| `config/profiles/balanced.json` | `{}` | 无 |
| `config/profiles/bedwars.json` | `{"aim_assist":33}` | `F` 切换 `aim_assist` |
| `config/profiles/legit.json` | `{}` | 无 |
| `config/profiles/rage.json` | `{}` | 无 |
| `config/profiles/skywars.json` | `{"aim_assist":33}` | `F` 切换 `aim_assist` |

## 4. HUD 编辑器

1. 打开 ClickGUI，左键点击顶部的 `HUD` 进入编辑器。
2. 按住鼠标左键拖动控件，松开即保存位置。
3. 如需重置整个布局，单击鼠标右键。所有控件恢复默认位置，布局立即保存。
4. 按 `RSHIFT` 关闭编辑器和 ClickGUI。

布局默认保存在 `~/.aac/hud.json`。每个控件 ID 对应一组整数坐标，`x` 和 `y` 分别表示控件左上角距屏幕左边和上边的距离。例如，以下布局将水印放在距左边 12、距上边 8 的位置。

```json
{"watermark":{"x":12,"y":8}}
```
