# 配置与档案

AAC 的运行 home 默认是 `~/.aac`；在 Windows 上通常对应 `%USERPROFILE%\.aac`。可以用 JVM 系统属性 `-Daac.home=<目录>` 覆盖整个 home，档案、HUD 布局和两类日志都会改写到该目录下。

## Home 目录与文件

| 路径 | 用途 |
| --- | --- |
| `~/.aac/profiles/<name>.json` | 名为 `<name>` 的档案。文件名去掉 `.json` 后就是档案名。 |
| `~/.aac/hud.json` | HUD 编辑器保存的控件位置。 |
| `~/.aac/logs/aac.log` | AAC 核心运行日志；启动核心时设置，父目录会自动创建。 |
| `~/.aac/logs/agent.log` | agent 启动与注入阶段的日志；agent 启动时设置，父目录会自动创建。 |

例如，下面的启动参数会把这些内容放到 `D:\AAC-data`：

```text
-Daac.home=D:\AAC-data
```

## 档案 JSON 格式

档案是 UTF-8 JSON 对象，顶层格式如下：

```json
{
  "name": "balanced",
  "description": "档案说明",
  "version": 1,
  "moduleState": {
    "enabled": {"aim_assist": true},
    "keybinds": {"aim_assist": 33},
    "settings": {
      "aim_assist": {"range": 20, "humanize": "HUMAN"}
    }
  }
}
```

- `name` 是档案名。读取时使用它；缺失时回退到文件名传入的名称。
- `description` 是给人和预设工具使用的说明，当前运行时加载状态时不读取它。
- `version` 是预设格式版本号，当前运行时加载状态时不读取它。
- `moduleState.enabled` 是模块 ID 到布尔值的映射。保存时只写入已启用模块；加载时已注册模块缺少该项会按 `false` 处理。
- `moduleState.keybinds` 是模块 ID 到整数按键码的映射。保存时只写入不是 `-1` 的绑定；缺失或不是数字时按 `-1`（无绑定）处理。
- `moduleState.settings` 是模块 ID 到设置对象的映射，设置对象再以设置 ID 为键。保存时只写入非默认设置；存在模块设置对象时，加载会先重置该模块设置，再应用其中的有效值，缺失的设置继续使用默认值。

只加载当前已注册的模块和设置，未知 ID 会被忽略。NUMBER 会按设置定义的最小值、最大值和步长钳制、对齐；缺失值或类型不符的值不会覆盖默认值。

### `Setting.Kind` 的 JSON 形式

| `Setting.Kind` | JSON 形式 | 示例 |
| --- | --- | --- |
| `BOOL` | JSON 布尔值 | `true` |
| `NUMBER` | JSON 数字 | `12`、`0.65` |
| `MODE` | 模式名称字符串；读取时也兼容数字索引 | `"HUMAN"` |
| `KEY` | 整数按键码，`-1` 表示无绑定 | `33`、`-1` |
| `COLOR` | 有符号 32 位整数 ARGB 颜色值 | `-16711936` |
| `TEXT` | JSON 字符串 | `"AAC"` |

模块按键绑定位于 `moduleState.keybinds`；`KEY` 是模块内部定义的设置类型，两者是不同的字段。

## 预设档案对比

下表直接按 `config/profiles/` 中五个 JSON 的实际值整理；`未写入` 表示该字段在对应 JSON 中没有出现，加载时使用模块默认值。 `velocity` 的 H/V 分别是 `horizontal` 和 `vertical`。

| 关键参数 | `legit` | `balanced` | `rage` | `skywars` | `bedwars` |
| --- | ---: | ---: | ---: | ---: | ---: |
| 定位 | 基础辅助、自然操作 | 战斗辅助与可视化 | 高强度战斗与自动化 | 空岛战争近战与补给 | 起床战争近战、搭桥与补给 |
| `aim_assist.range` | 10 | 20 | 60 | 12 | 12 |
| `aim_assist.speed` | 110 | 170 | 280 | 130 | 130 |
| `aim_assist.smoothness` | 0.8 | 0.65 | 0.45 | 0.7 | 0.7 |
| `auto_clicker.cps` | 10 | 12 | 16 | 11 | 11 |
| `auto_clicker.jitter` | 0.15 | 0.18 | 0.22 | 0.16 | 0.16 |
| `w_tap.chance` | 0.5 | 0.5 | 1.0 | 0.8 | 0.8 |
| `w_tap.delay` | 2 | 2 | 2 | 2 | 2 |
| `velocity.horizontal` | 85 | 80 | 60 | 80 | 75 |
| `velocity.vertical` | 100 | 100 | 100 | 100 | 100 |
| `velocity.chance` | 100 | 100 | 100 | 未写入 | 未写入 |
| `reach` | 未写入 | `range` 3.15 | `range` 3.6 | `min` 3.0，`max` 3.2 | `range` 3.15 |
| `hit_select.mode` | `DYNAMIC` | `DYNAMIC` | `ALWAYS` | `DYNAMIC` | `DYNAMIC` |
| `hit_select.wait_ticks` | 2 | 2 | 未写入 | 2 | 2 |
| `keybinds.aim_assist` | 未写入 | 未写入 | 未写入 | 33 | 33 |
| `fullbright.gamma` | 未写入 | 未写入 | 未写入 | 8 | 8 |
| `tracers.distance` | 未写入 | 未写入 | 未写入 | 96 | 96 |

五个预设的最新描述和启用模块保存在各自 JSON 的 `description` 与 `moduleState.enabled` 中：

- `legit`（19 个模块）：轻度基础辅助，包含基础 HUD、指南针、计分板、后视和好友提示。
- `balanced`（29 个模块）：中等强度战斗、探索与补给，包含目标指示、雷达、搜索高亮、减益处理、投射物和刷怪笼标记，以及聊天过滤和名称保护。
- `rage`（34 个模块）：高强度战斗与自动化，包含 Silent Aura、Backtrack、Scaffold、容器与物品自动化、后视和 Blink。
- `skywars`（21 个模块）：空岛战争预设，包含近战、自动换装、工具切换、药水与金苹果处理、投射物、反火球、按键 HUD 和好友功能。
- `bedwars`（25 个模块）：起床战争预设，包含近战、搭桥、自动换装、工具切换、补给、药水投掷、反火球和按键 HUD；它还启用了 `bridge_assist`，并将 `scaffold.rotation` 设为 `STATIC`、`scaffold.tower` 设为 `true`。

追踪线颜色在相关预设中是 `-16711936`，即 ARGB `0xFF00FF00`。 `skywars` 与 `bedwars` 的瞄准辅助绑定键码都是 `33`。

## HUD 布局

`~/.aac/hud.json` 是一个扁平 JSON 对象，键是 HUD 控件 ID，值是带整数坐标的对象：

```json
{
  "watermark": {"x": 4, "y": 4},
  "keystrokes": {"x": 4, "y": 300}
}
```

格式为 `{"id":{"x":int,"y":int}}`。当前布局控件 ID 包括 `watermark`、`coords`、`potions`、`armor`、`arraylist`、`keystrokes`、`target_info`、`radar`、`clock`、`compass`、`reach_display`、`duel_info` 和 `friends`。其中后五个是新增的可编辑控件，也会按相同格式保存到 `hud.json`；无效或缺少 `x`、`y` 的条目会跳过，未保存位置的控件使用渲染器默认位置。

HUD 首次绘制时调用 `loadLayout()`，从 home 下的 `hud.json` 加载一次；文件不存在或解析失败时继续使用默认位置。进入 HUD 编辑器后，拖动控件并在松开鼠标时调用 `saveLayout()`；在编辑器中点击右键重置全部控件后也会立即保存。因此，布局保存时机是“拖动结束”和“右键重置”两种情况。

## 安装与切换档案

将仓库中的预设复制到 AAC home 的 `profiles` 目录即可使用：

```powershell
New-Item -ItemType Directory -Force "$HOME\.aac\profiles" | Out-Null
Copy-Item .\config\profiles\balanced.json "$HOME\.aac\profiles\balanced.json"
```

把 `balanced.json` 换成 `legit.json`、`rage.json`、`skywars.json` 或 `bedwars.json` 即可安装其它预设。启动后在 ClickGUI 的档案按钮中循环切换；切换前会保存当前活动档案。关闭 ClickGUI 时游戏端也会保存当前活动档案。

## 校验配置与本地化

可以分别运行以下工具：

```powershell
python tools/verify_profiles.py
python tools/check_i18n.py
python tools/check_all.py
```

`verify_profiles.py` 会检查 `config/profiles/*.json` 中的模块 ID 和设置 ID 是否与 Java 模块源码一致，逐个输出档案结果；所有档案通过时返回退出码 `0`，发现未知模块、未知设置或 JSON 错误时返回非零退出码。`check_i18n.py` 会检查两种语言的键集合、99 个模块对应的 198 个模块键和 131 个设置键。`check_all.py` 会依次执行预设校验、本地化校验和轻量 Java 源码静态检查，默认跳过 Gradle；需要时可运行 `python tools/check_all.py --run-gradle`，附加 `:aac-core:test`。


