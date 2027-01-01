# 配置与档案

[AacPaths.home()](../modules/aac-core/src/main/java/dev/aac/core/AacPaths.java) 默认使用 `<user.home>/.aac`（通常为 `~/.aac`），Windows 上一般为 `%USERPROFILE%\.aac`。非空 JVM 系统属性 `aac.home` 覆盖整个目录。例如，`-Daac.home=E:\AAC-data` 会把下面的相对路径都放到 `E:\AAC-data` 下。

## Home 目录与文件

| 相对路径 | 保存内容 | 写入或查看时机 |
| --- | --- | --- |
| `config.json` | 菜单键 `menuKey`、工具栏和分类浮窗位置 `clickGuiLayout` | 更改菜单键、移动或复位浮窗 |
| `hud.json` | HUD 控件的自定义位置 | 拖动结束或在 HUD 编辑器中右键重置 |
| `profiles/<name>.json` | 单个档案的模块开关、模块按键绑定和设置 | 在 ClickGUI 中切换或新建档案、关闭菜单 |
| `logs/aac.log` | 核心运行日志 | 排查菜单打开、绘制和档案保存问题时查看 |

这三类 JSON 文件都使用 UTF-8。手动编辑前先退出客户端并备份原文件。切换档案会沿用同一目录下的菜单键和两套布局。语言由运行中的 [I18n](LOCALIZATION.md) 管理。

## 菜单键和浮窗布局

下面的 `config.json` 示例保留默认菜单键，将工具栏和 HUD 分类面板移到指定位置。这里的 `hud` 指 ClickGUI 的分类面板。时钟等控件的位置保存在 [HUD 布局](#hud-布局)文件中。

```json
{
  "menuKey": 41,
  "clickGuiLayout": {
    "toolbar": [20, 8],
    "hud": [640, 72]
  }
}
```

### 菜单键

[MenuKeyConfig](../modules/aac-core/src/main/java/dev/aac/core/state/MenuKeyConfig.java) 接受 `2` 到 `255` 的 LWJGL 键码。请用 JSON 数字。文件缺失、解析失败、值不是数字或转为整数后越界时，使用 `41`（`KEY_GRAVE`，反引号键，界面显示 `~`）。例如，`37` 对应 `K`，`"37"` 会回退到 `41`。

点击[工具栏](GUI.md)上 `HUD` 右侧的当前菜单键，或点击档案下拉底部的 `MENU` 行，然后按新键。`Esc` 取消监听，`Delete` 恢复默认。下拉关闭时也可以右键点击工具栏菜单键恢复默认。修改后立即尝试保存，保留可解析的其他顶层字段。

### 浮窗布局

- `clickGuiLayout` 使用 `820 × 470` 画布上的左上角坐标。可用键为 `toolbar`、`combat`、`movement`、`render`、`world`、`inventory`、`hud`。每项为 `[x, y]`，可使用小数。
- 首次打开菜单时读取布局。缺项沿用初始位置，未知键、坐标不足两项或前两项不是有限数值的条目会跳过。工具栏的 `x`、`y` 分别限制在 `0–476`、`0–444`，分类面板分别限制在 `0–696`、`0–400`。
- 拖动结束约 600 ms 后写入，提前关闭菜单时也会保存待写入的位置。点击 `R` 恢复初始位置和面板顺序。`clickGuiLayout` 只记录坐标，搜索、层级、折叠和滚动状态都不写入。

## 档案 JSON 格式

把下例保存为 `profiles/desk.json`，再从档案下拉选择 `desk`。这个示例只启用时钟，将模块按键设为 `K`，时钟设置使用默认值。使用示例时请为菜单键和模块绑定选择不同的键。

```json
{
  "name": "desk",
  "moduleState": {
    "enabled": {"clock": true},
    "keybinds": {"clock": 37},
    "settings": {"clock": {}}
  }
}
```

[ProfileStore](../modules/aac-core/src/main/java/dev/aac/core/state/ProfileStore.java) 从文件名生成档案列表。读取时 `name` 缺失会回退到请求的名称。建议保持 `name` 与文件名去掉 `.json` 后一致。运行时保存只写 `name` 和 `moduleState`，预设附带的 `description`、`version` 等字段不会随之写回。

[ModuleManager](../modules/aac-core/src/main/java/dev/aac/core/state/ModuleManager.java) 加载档案时遍历所有已注册模块，忽略未知的模块和设置 ID。切换到上例后，其他模块也会按缺省规则更新。

| `moduleState` 字段 | 保存规则 | 加载时缺项或类型错误 |
| --- | --- | --- |
| `enabled` | 只写已启用模块，值为 `true` | 关闭模块 |
| `keybinds` | 只写键码不等于 `-1` 的绑定 | 设为 `-1`，即无绑定 |
| `settings` | 只写偏离默认值的设置，已启用模块可有空对象 | 每个模块先恢复默认，再应用有效值。未列出的模块也会重置设置。 |

### `Setting.Kind` 的 JSON 形式

下表列出 `Setting.writeTo()` 写入的 JSON 类型，以及读取时兼容的表示方式。

| `Setting.Kind` | JSON 形式 | 示例 |
| --- | --- | --- |
| `BOOL` | JSON 布尔值 | `true` |
| `NUMBER` | JSON 数字，Java 端保存为 `Double` | `12`、`0.65` |
| `MODE` | 当前模式名，区分大小写。也接受从 0 开始的数字索引并限制在有效范围内。 | `0` 表示第一项 |
| `KEY` | 整数按键码，`-1` 表示无绑定 | `33`、`-1` |
| `COLOR` | 有符号 32 位整数 ARGB 颜色值 | `-16711936` |
| `TEXT` | JSON 字符串 | `"AAC"` |

`moduleState.keybinds` 控制模块绑定，`KEY` 则属于 `settings` 中的独立设置。前者右键清除，后者右键恢复默认值。[Setting](../modules/aac-core/src/main/java/dev/aac/core/state/Setting.java) 的 `NUMBER` 接受整数或小数，按最小值、最大值和步长调整。模式名拼写不匹配时保留默认值。

### AimAssist 设置

AimAssist 的旋转平滑和目标选择设置如下。`smooth_speed` 与 `max_step` 是线性平滑路径使用的新增设置；`smoothness` 只在 `humanize` 为 `HUMAN` 时显示。

| 设置 | 默认值 | 范围 / 步长 | 作用 |
| --- | ---: | --- | --- |
| `speed` | `120` | `30`–`600` / `5` | 旋转速度。 |
| `smooth_speed` | `0.5` | `0.05`–`1` / `0.05` | 线性平滑每次朝目标移动的比例。 |
| `max_step` | `10.0` | `0.5`–`180` / `0.5` | 单次旋转允许的最大角度步长。 |
| `smoothness` | `0.65` | `0`–`1` / `0.05` | HUMAN 路径的平滑程度；`humanize` 为 `NONE` 时不显示。 |
| `range` | `25` | `5`–`180` / `1` | 允许处理的视角误差范围。 |
| `vertical` | `true` | 布尔值 | 是否同时调整俯仰角。 |
| `humanize` | `HUMAN` | `HUMAN`、`NONE` | 选择人性化路径或线性路径。 |
| `reaction` | `0.14` | `0`–`0.5` / `0.01` | 获得目标后的反应延迟，单位为秒。 |
| `switch_margin` | `1.0` | `0`–`10` / `0.5` | 当前目标与最佳候选的距离差不超过该值时，优先保留当前目标。值越大，越不容易因为小幅距离变化切换目标。 |
| `sticky_ticks` | `8` | `0`–`100` / `1` | 目标切换后的保持窗口，单位是 tick。窗口内满足 `switch_margin` 条件时保留当前目标；设为 `0` 可关闭保持窗口。 |

这些设置在保存时遵循普通 NUMBER 规则。当前仓库的五个预设都没有显式写入 `smooth_speed`、`max_step`、`switch_margin` 或 `sticky_ticks`，因此加载这些预设时使用上述默认值。

### AutoClicker 设置

AutoClicker 的相关设置如下。`jitter` 按设置的 JSON 原值保存，运行时会按百分比换算；例如 `10` 表示基准点击间隔的 ±10% 抖动范围。

| 设置 | 默认值 | 范围 / 选项 | 作用 |
| --- | ---: | --- | --- |
| `cps` | `12` | `1`–`30` / `0.5` | 目标每秒点击次数。 |
| `jitter` | `10` | `0`–`50` / `1` | 点击间隔的抖动幅度，按百分比原值填写。 |
| `jitter_mode` | `UNIFORM` | `UNIFORM`、`GAUSSIAN` | 选择均匀分布或截断高斯分布的抖动。 |
| `only_while_holding` | `true` | 布尔值 | 是否只在按住攻击键时点击。 |
| `humanize` | `HUMAN` | `HUMAN`、`LINEAR` | 选择人性化或线性点击间隔。 |
| `burst` | `true` | 布尔值 | HUMAN 模式下是否使用短时点击间隔组。 |

`burst` 只在 `humanize` 为 `HUMAN` 时显示。五个预设都没有显式写入 `jitter_mode`，加载时使用默认值 `UNIFORM`；各档案的 `jitter` 原值见下表。

## 预设档案概要

下面的描述、启用模块数量、按键绑定和 `settings` 的模块键均按 `config/profiles/` 中五个 JSON 整理。`未写入` 表示该字段在对应 JSON 中没有出现；加载时使用模块默认值。

- `legit`：描述为“低强度预设，保留基础 HUD、指南针和简洁水印，按住查看后方，好友仅用颜色标记。”启用 19 个模块，没有模块按键绑定；`settings` 包含 `aim_assist`、`auto_clicker`、`w_tap`、`hit_select`、`velocity`、`compass`、`watermark`、`scoreboard`、`rearview`、`friends`。
- `balanced`：描述为“中等强度预设，兼顾战斗、探索与补给，标记投射物和刷怪笼，并提供聊天过滤与名称保护。”启用 29 个模块，没有模块按键绑定；`settings` 包含 `aim_assist`、`auto_clicker`、`w_tap`、`hit_select`、`velocity`、`reach`、`tracers`、`watermark`、`search`、`anti_debuff`、`projectiles`、`spawner_finder`、`auto_item`、`chat_filter`、`name_protect`。
- `rage`：描述为“高强度本地测试预设，结合 Silent Aura、减益药水投掷、按键宏、切换式后视与固定窗口 Blink。”启用 34 个模块，没有模块按键绑定；`settings` 包含 `aim_assist`、`auto_clicker`、`reach`、`velocity`、`w_tap`、`hit_select`、`silent_aura`、`triggerbot`、`backtrack`、`anti_bot`、`fast_place`、`chest_stealer`、`throw_pot`、`tracers`、`anti_fireball`、`anti_debuff`、`auto_gap`、`throw_debuff`、`macros`、`rearview`、`blink`。
- `skywars`：描述为“空岛战争预设，侧重近战、换装与反火球，配合远距离投射物标记和好友提醒。”启用 21 个模块，`aim_assist` 绑定键码 `33`；`settings` 包含 `aim_assist`、`auto_clicker`、`w_tap`、`hit_select`、`velocity`、`no_hit_delay`、`reach`、`triggerbot`、`fullbright`、`tracers`、`throw_pot`、`auto_heal`、`auto_totem`、`auto_gap`、`anti_fireball`、`keystrokes`、`projectiles`、`friends`。
- `bedwars`：描述为“起床战争预设，侧重搭桥、搭塔与反火球，补充减益药水投掷、快捷栏补给和背包整理。”启用 25 个模块，`aim_assist` 绑定键码 `33`；`settings` 包含 `aim_assist`、`auto_clicker`、`w_tap`、`hit_select`、`velocity`、`no_hit_delay`、`reach`、`triggerbot`、`fullbright`、`tracers`、`throw_pot`、`auto_heal`、`auto_totem`、`scaffold`、`chest_stealer`、`auto_gap`、`anti_fireball`、`keystrokes`、`throw_debuff`、`auto_item`、`inventory_manager`。

关键数值如下，仍以 JSON 中实际写入的值为准：

| 关键参数 | `legit` | `balanced` | `rage` | `skywars` | `bedwars` |
| --- | ---: | ---: | ---: | ---: | ---: |
| `aim_assist.range` | 10 | 20 | 60 | 12 | 12 |
| `aim_assist.speed` | 110 | 170 | 280 | 130 | 130 |
| `aim_assist.smoothness` | 0.8 | 0.65 | 0.45 | 0.7 | 0.7 |
| `aim_assist.smooth_speed` | 未写入 | 未写入 | 未写入 | 未写入 | 未写入 |
| `aim_assist.max_step` | 未写入 | 未写入 | 未写入 | 未写入 | 未写入 |
| `aim_assist.switch_margin` | 未写入 | 未写入 | 未写入 | 未写入 | 未写入 |
| `aim_assist.sticky_ticks` | 未写入 | 未写入 | 未写入 | 未写入 | 未写入 |
| `auto_clicker.cps` | 10 | 12 | 16 | 11 | 11 |
| `auto_clicker.jitter` | 0.15 | 0.18 | 0.22 | 0.16 | 0.16 |
| `auto_clicker.jitter_mode` | 未写入 | 未写入 | 未写入 | 未写入 | 未写入 |
| `w_tap.chance` | 0.5 | 0.5 | 1.0 | 0.8 | 0.8 |
| `w_tap.delay` | 2 | 2 | 2 | 2 | 2 |
| `velocity.horizontal` | 85 | 80 | 60 | 80 | 75 |
| `velocity.vertical` | 100 | 100 | 100 | 100 | 100 |
| `velocity.chance` | 100 | 100 | 100 | 未写入 | 未写入 |
| `reach` | 未写入 | `range` 3.15 | `range` 3.6 | `min` 3.0、`max` 3.2 | `range` 3.15 |
| `hit_select.mode` | `DYNAMIC` | `DYNAMIC` | `ALWAYS` | `DYNAMIC` | `DYNAMIC` |
| `hit_select.wait_ticks` | 2 | 2 | 未写入 | 2 | 2 |
| `keybinds.aim_assist` | 未写入 | 未写入 | 未写入 | 33 | 33 |
| `fullbright.gamma` | 未写入 | 未写入 | 未写入 | 8 | 8 |
| `tracers.distance` | 未写入 | 未写入 | 未写入 | 96 | 96 |

五个档案中，相关 `tracers.color` 都是 `-16711936`，即 ARGB `0xFF00FF00`。`bedwars` 还将 `scaffold.rotation` 设为 `STATIC`、`scaffold.tower` 设为 `true`；`skywars` 和 `bedwars` 的 AimAssist 绑定键码都是 `33`。

## HUD 布局

首次绘制 HUD 或打开编辑器时，渲染器读取一次 `hud.json`。键是控件 ID，值为带 `x`、`y` 的对象，单位为逻辑屏幕像素。下例将时钟和模块列表的基准位置分别设为 `(140, 32)` 和 `(240, 8)`。

```json
{
  "clock": {"x": 140, "y": 32},
  "arraylist": {"x": 240, "y": 8}
}
```

13 个控件的 ID 和模块对应关系见 [HUD 控件表](GUI.md#9-hud-控件与默认位置)。例如，布局中使用 `arraylist`，控制显示的模块 ID 是 `text_gui`。保存坐标优先于锚点，绘制时还会加上控件偏移。

缺少数值型 `x` 或 `y` 的条目会跳过，坐标转为整数后不会随屏幕尺寸自动调整。没有自定义坐标时使用模块锚点或绘制方法的默认位置。右键点击 HUD 编辑器任意位置会保存空对象 `{}`。若只想重置时钟，退出客户端后备份文件，只删除 `clock` 条目并保持 JSON 有效。

## 安装与切换档案

首次启动使用 `default`，缺少该档案时会尝试创建。安装现有预设时，将文件复制到当前主目录下的 `profiles`，保留仓库原件。下面的 PowerShell 示例适用于默认主目录，在仓库根目录执行，目标已存在时跳过复制。

```powershell
$profiles = Join-Path $HOME '.aac\profiles'
New-Item -ItemType Directory -Force -Path $profiles | Out-Null
$destination = Join-Path $profiles 'balanced.json'
if (-not (Test-Path -LiteralPath $destination)) {
    Copy-Item -LiteralPath '.\config\profiles\balanced.json' -Destination $destination
}
```

- 文件名使用小写扩展名 `.json`。读写时档案名最多保留 32 个英文字母、数字、下划线、连字符或空格，去掉首尾空白，清理后为空则使用 `default`。命名时避免多个文件归到同一个名称。
- 点击工具栏的当前档案名，滚动下拉列表并选择目标。列表按名称排序，一次最多显示 8 个。选中其他档案前会保存当前档案。再次点击当前档案只保存，不从磁盘重载。
- 点击“新建档案”会保存当前状态，复制一份并切到新档案。名称从 `profile-2` 开始，跳过已占用的编号。关闭 ClickGUI 时保存当前档案。下次启动仍从 `default` 开始。

## 排障

| 现象 | 检查与恢复 |
| --- | --- |
| 改键后无法打开菜单 | 退出客户端，备份 `config.json`，仅将 `menuKey` 改为数字 `41`，保留 `clickGuiLayout`。重启后按反引号键。 |
| 手改布局没有生效 | 核对实际 `aac.home`，区分浮窗的 `[x, y]` 和 HUD 的 `{"x": 0, "y": 0}`。两套布局各自在首次使用时读取，改完文件需重启。 |
| 档案出现在列表中，载入后设置却恢复默认 | 检查文件名清理后的结果及 JSON 语法。读取失败时 `loadOrDefault` 会返回空状态。先备份原档案，避免后续保存覆盖它。 |
| 当次改键有效，重启后恢复原值 | 确认主目录可写，检查 `config.json` 中实际保存的值。菜单键在内存中生效后才尝试写盘。 |

## 校验配置与本地化

`Modules.ids()` 列出 **99 个模块**，`en_us.json` 有 **740 个顶层本地化键**。

在仓库根目录运行以下命令即可核对预设、翻译键、文档计数和链接。

```powershell
python tools/verify_profiles.py
python tools/check_i18n.py
python tools/check_docs.py
python tools/check_links.py
python tools/check_all.py
```

- `verify_profiles.py` 读取 `config/profiles/*.json`，检查模块 ID 和设置 ID 是否存在于 Java 模块注册表与源码中，并逐个输出档案结果。所有档案通过时返回退出码 `0`。
- `check_i18n.py` 检查 `en_us.json` 与 `zh_cn.json` 的键集合、模块名称和说明键，以及 Java 源码中定义的设置所需本地化键。
- `check_docs.py` 将文档中声明的模块总数和本地化键数与 `Modules.ids()`、`en_us.json` 的实际数量核对。
- `check_links.py` 检查 Markdown 相对链接的目标路径。章节锚点需另外核对。
- `check_all.py` 汇总上述检查、工具测试和 Java 源码静态检查等结果。默认跳过 Gradle 测试，可用 `python tools/check_all.py --run-gradle` 加跑 `:aac-core:test`。
