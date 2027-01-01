# 配置与档案

AAC 的运行 home 默认是 `~/.aac`；在 Windows 上通常对应 `%USERPROFILE%\.aac`。可以用 JVM 系统属性 `-Daac.home=<目录>` 覆盖整个 home，档案、HUD 布局和两类日志都会写入该目录。

## Home 目录与文件

| 路径 | 用途 |
| --- | --- |
| `~/.aac/profiles/<name>.json` | 名为 `<name>` 的档案。文件名去掉 `.json` 后就是档案名。 |
| `~/.aac/hud.json` | HUD 编辑器保存的控件位置。 |
| `~/.aac/config.json` | 客户端配置；`menuKey` 为 ClickGUI 菜单键码（默认 `41`，即 `~`）。 |
| `~/.aac/logs/aac.log` | AAC 核心运行日志；启动核心时设置，父目录会自动创建。 |
| `~/.aac/logs/agent.log` | agent 启动与注入阶段的日志；agent 启动时设置，父目录会自动创建。 |

例如，下面的启动参数会把这些内容放到 `D:\AAC-data`：

```text
-Daac.home=D:\AAC-data
```

ClickGUI 菜单键保存在 `~/.aac/config.json`（或 `-Daac.home` 指定目录下的 `config.json`）：

```json
{
  "menuKey": 41
}
```

`41` 是 LWJGL `Keyboard.KEY_GRAVE`（`~` / 反引号键）。合法范围为键盘键码 `2`–`255`；没有配置或没有可恢复的有效值时使用默认 `41`。可在 ClickGUI 底部点击 `MENU: ~` 按钮后按新键直接修改（按 `Delete` 或右键按钮恢复默认）。

## 保存、备份与恢复

`menuKey` 和 `clickGuiLayout` 共用 `config.json`。两个入口都在锁内读取最新内容，只改自己的字段，保留其它顶层字段。HUD 与单个档案各自按完整快照保存。同一个字段或快照被多个客户端修改时，以最后一次成功提交为准。

`AtomicJsonFile` 在 JVM 内串行执行，并用同目录 `.lock` 文件协调多个进程。锁文件可以长期存在。先校验 JSON 结构，再把上一个有效版本写到 `.bak`，最后把新数据写入同目录临时文件、刷盘并原子替换。初次创建没有旧版本，内容未变时不轮换备份。文件系统不支持原子替换或备份写入失败时，保存失败，保留原文件。

读取时，主文件丢失、UTF-8 损坏、JSON 解析失败或结构不合法都会触发备份校验。可用的备份会自动恢复到原路径。如果两份都损坏，请退出客户端，先复制保留原件，再修复文件或移走两份文件并重新配置。删除档案会同时删除备份。每份文件独立提交，跨文件操作没有统一事务。

## 档案 JSON 格式

档案是 UTF-8 JSON 对象，顶层格式如下：

```json
{
  "name": "balanced",
  "description": "档案说明",
  "schemaVersion": 1,
  "moduleState": {
    "enabled": {"aim_assist": true},
    "keybinds": {"aim_assist": 33},
    "settings": {
      "aim_assist": {
        "range": 20,
        "humanize": "HUMAN",
        "smooth_speed": 0.5,
        "max_step": 10,
        "switch_margin": 1.5,
        "sticky_ticks": 8
      },
      "auto_clicker": {
        "cps": 12,
        "jitter": 10,
        "jitter_mode": "UNIFORM"
      }
    }
  }
}
```

- `name` 是档案名。读取时使用它；缺失时回退到文件名传入的名称。
- `description` 是给人和预设工具看的说明，运行时加载模块状态时不读取它。
- `schemaVersion` 当前为 `1`。无版本的旧档案按 v0 读取，兼容仓库预设的 `version: 1`。三者共用 `moduleState` 结构，在下次保存或导出时写入 `schemaVersion: 1`。原地保存会保留顶层说明等元数据。
- 更高或无法识别的版本拒绝加载、导入和覆盖，也不会用旧备份降级。后续版本须先定义逐版本转换并补回归，再提高支持版本。导出码是 UTF-8 JSON 的 Base64 编码，含名称、版本及模块快照。导入先校验，不自动落盘。
- `moduleState.enabled` 是模块 ID 到布尔值的映射。`ModuleManager.saveState()` 只写入值为 `true` 的模块；加载时没有该项的已注册模块按 `false` 处理。
- `moduleState.keybinds` 是模块 ID 到整数按键码的映射。保存时只写入不是 `-1` 的绑定；缺失或不是数字时按 `-1`（无绑定）处理。
- `moduleState.settings` 是模块 ID 到设置对象的映射，设置对象再以设置 ID 为键。保存时设置对象只包含非默认设置；模块已启用时，即使没有非默认设置，也会写入该模块的空对象。加载存在的设置对象前会先重置该模块设置，再应用其中的有效值。

只加载当前已注册的模块和设置，未知 ID 会被忽略。NUMBER 会按设置定义的最小值、最大值和步长钳制并对齐；缺失值或类型不符的值不会覆盖默认值。

### `Setting.Kind` 的 JSON 形式

`Setting.writeTo()` 按设置类型写入以下 JSON 值：

| `Setting.Kind` | JSON 形式 | 示例 |
| --- | --- | --- |
| `BOOL` | JSON 布尔值 | `true` |
| `NUMBER` | JSON 数字；Java 端保存为 `Double` | `12`、`0.65` |
| `MODE` | 当前模式名称字符串；读取时也兼容数字索引 | `"HUMAN"` |
| `KEY` | 整数按键码，`-1` 表示无绑定 | `33`、`-1` |
| `COLOR` | 有符号 32 位整数 ARGB 颜色值 | `-16711936` |
| `TEXT` | JSON 字符串 | `"AAC"` |

模块按键绑定位于 `moduleState.keybinds`；`KEY` 是模块内部定义的设置类型，两者是不同的字段。手写档案中的整数 JSON 数字也能读取为 NUMBER，因为读取端接受所有 `Number`。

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

`~/.aac/hud.json` 是一个扁平 JSON 对象，键是控件 ID，值是带整数坐标的对象：

```json
{
  "watermark": {"x": 4, "y": 4},
  "keystrokes": {"x": 4, "y": 300}
}
```

当前 HUD 注册表支持 13 个可拖动控件 ID：

```text
watermark, coords, potions, armor, arraylist, target_info, radar,
keystrokes, clock, compass, reach_display, duel_info, friends
```

每个条目的格式是 `{"id":{"x":int,"y":int}}`。文件中有坐标缺失或非整数时，先尝试恢复上一份布局。没有可用布局时使用渲染器默认位置。拖动结束或右键重置全部控件后立即保存。

## 安装与切换档案

将仓库中的预设复制到 AAC home 的 `profiles` 目录即可使用：

```powershell
New-Item -ItemType Directory -Force "$HOME\.aac\profiles" | Out-Null
Copy-Item .\config\profiles\balanced.json "$HOME\.aac\profiles\balanced.json"
```

把 `balanced.json` 换成 `legit.json`、`rage.json`、`skywars.json` 或 `bedwars.json` 即可安装其它预设。启动后通过 ClickGUI 或 `.profile` 切换。先读取目标档案，确认可用后保存当前档案，再应用目标。目标缺失或损坏且无法恢复、保存当前档案失败时，保留当前名称和内存状态。关闭 ClickGUI 也会保存活动档案。启动时若默认档案无法加载，使用临时默认值，不覆盖原件，仍可切换到有效档案或另存为新档案。

## 校验配置与本地化

当前 `Modules.ids()` 有 **99 个模块 ID**，`en_us.json` 有 **740 个顶层本地化键**；文档校验会将这两个数字与仓库实际内容比较。

在仓库根目录运行以下工具：

```powershell
python tools/verify_profiles.py
python tools/check_i18n.py
python tools/check_docs.py
python tools/check_all.py
```

- `verify_profiles.py` 读取 `config/profiles/*.json`，检查模块 ID 和设置 ID 是否存在于 Java 模块注册表与源码中，并逐个输出档案结果。所有档案通过时返回退出码 `0`。
- `check_i18n.py` 检查 `en_us.json` 与 `zh_cn.json` 的键集合、模块名称和说明键，以及 Java 源码中定义的设置所需本地化键。
- `check_docs.py` 将文档中声明的模块总数和本地化键数与 `Modules.ids()`、`en_us.json` 的实际数量核对。
- `check_all.py` 汇总运行预设、本地化、文档校验和 Java 源码静态检查。它默认跳过 Gradle 测试；需要同时运行 `:aac-core:test` 时使用 `python tools/check_all.py --run-gradle`。

报告行数：216
