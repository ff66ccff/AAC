# 配置与档案

AAC 的运行数据默认位于 `~/.aac`：`profiles/<name>.json` 保存命名档案，`logs/aac.log` 是核心日志。`StatsThread` 的注释提到 `logs/agent.log`，但当前实现只向标准输出打印，不会创建该文件。可用 JVM 系统属性 `-Daac.home=<目录>` 覆盖整个 AAC home 目录。Windows 上默认 home 通常是 `%USERPROFILE%\.aac`。

## 档案文件格式

档案文件是 UTF-8 JSON。运行时读取的顶层字段为 `name`（档案名）和 `moduleState`（模块状态）；预设 JSON 里额外的 `description`、`version` 字段不会被 `ProfileStore` 用于加载状态。`moduleState` 有三块：

- `enabled`：模块 ID 到布尔值的映射。保存时只写出已启用模块；加载时每个已注册模块都按对应布尔值设置，缺失或类型不符就视为关闭。
- `keybinds`：模块 ID 到整数按键码的映射。保存时只写出非默认的按键绑定；缺少或非数字的值会设为 `-1`。
- `settings`：模块 ID 到设置对象的映射。每个设置对象以设置 ID 为键；只保存非默认值。模块对应的设置对象缺失时，该模块的设置会重置为默认值。

设置值使用以下 JSON 类型与形式：

| `Setting.Kind` | JSON 表示 | 例子 |
| --- | --- | --- |
| `BOOL` | 布尔值 | `true` |
| `NUMBER` | 数字 | `12` 或 `0.65` |
| `MODE` | 模式名称字符串 | `"HUMAN"` |
| `KEY` | 整数按键码（`-1` 表示无绑定） | `-1` |
| `COLOR` | 整数 ARGB 颜色值 | `4278255360` |
| `TEXT` | 字符串 | `"示例"` |

## 值校验与容错

`ModuleManager.loadState` 只遍历当前已注册模块，因此未知模块 ID 不会应用；未知设置也不会被读取。`Setting.readFrom` 对缺失值或类型不符的值保持该设置当前值；但加载模块设置对象前会先重置该模块的所有设置，所以最终通常是默认值。NUMBER 接受 JSON 数字，并由设置器按定义的最小值、最大值和步长钳制、对齐；MODE 接受匹配的模式名称（实现也兼容数字索引），无效名称不改变重置后的默认模式。KEY 小于 `-1` 时归为 `-1`；COLOR 接受数字并转为整数。JSON 语法错误会由解析器报错。

若调用方需要预先检查通用状态映射，可用 `ProfileValidator.validate(state, modules)` 获取 `Issue` 列表；每项的 `path` 指向出错位置，`message` 说明问题，例如 `unknown module`、`unknown setting`、`expected object`、`expected boolean`、`expected integer`、`must be >= -1`，或 `expected <Kind>`。`isValid` 在没有 issue 时返回 `true`。`sanitize` 返回只保留已知模块、已知设置及类型有效值的新映射；NUMBER 只检查是否为数字，并不检查其范围或步长。正常的 `ModuleManager.loadState` 不会自动调用 Validator，使用者需显式调用。

## 预设档案对比

下表的数值按仓库预设 JSON 原样列出。要注意，预设文件含有与当前实现不匹配的遗留字段：`aim_assist` 和 `auto_clicker` 的 `mode` 不是已注册设置 ID，因此会被忽略；`aim_assist.humanize`、`auto_clicker.humanize` 才是当前模式设置。当前实现也没有 `sprint.speed`。表中标为“忽略”的值不会改变运行状态；未提供的当前设置使用模块默认值。

| 参数 | `legit` | `balanced` | `rage` |
| --- | ---: | ---: | ---: |
| 定位（按预设描述） | 低强度、偏自然操作 | 中等强度战斗辅助与可视化 | 高强度战斗与自动化、本地测试 |
| `aim_assist.range` | 10 | 20 | 60 |
| `aim_assist.speed` | 110 | 170 | 280 |
| `aim_assist.smoothness` | 0.8 | 0.65 | 0.45 |
| `aim_assist.mode` | `HUMAN`（忽略） | `HUMAN`（忽略） | `HUMAN`（忽略） |
| `aim_assist.humanize` | `HUMAN` | `HUMAN` | `HUMAN` |
| `auto_clicker.cps` | 10 | 12 | 16 |
| `auto_clicker.jitter` | 0.15 | 0.18 | 0.22 |
| `auto_clicker.burst` | `false` | `true` | `true` |
| `auto_clicker.mode` | `HUMAN`（忽略） | `HUMAN`（忽略） | `HUMAN`（忽略） |
| `auto_clicker.humanize` | `HUMAN` | `HUMAN` | `HUMAN` |
| `w_tap.mode` | `SPRINT_RESET` | `SPRINT_RESET` | 未提供（默认 `SPRINT_RESET`） |
| `w_tap.chance` | 0.5 | 0.5 | 1.0 |
| `w_tap.delay` | 2 | 2 | 2 |
| `hit_select.mode` | `DYNAMIC` | `DYNAMIC` | `ALWAYS` |
| `hit_select.wait_ticks` | 2 | 2 | 未提供（默认 3） |

以上 aim、click 数值在当前设置定义范围内；`w_tap` 的 chance 按 0.05 步长对齐，1.0 合法。三个预设都启用 `sprint`，但没有速度设置。`rage` 未写 `w_tap.mode`，因此仍使用默认的 `SPRINT_RESET`；它的 `hit_select.wait_ticks` 未写入，且 `ALWAYS` 模式下该设置不参与决策。

## 创建与切换档案

将预设复制到 AAC home 的档案目录，文件名（不含 `.json`）就是档案名。例如 PowerShell：

```powershell
New-Item -ItemType Directory -Force "$HOME\.aac\profiles" | Out-Null
Copy-Item .\config\profiles\balanced.json "$HOME\.aac\profiles\balanced.json"
```

运行时 `RootState` 的 `activeProfile` 初始为 `default`；启动时注册模块，确保 `default.json` 存在（不存在则创建空档案），再加载该活动档案。调用 `RootState.switchProfile(name)` 会加载该名字对应档案；文件缺失时 `loadOrDefault` 给出空状态档案，所以模块状态会回到默认状态，并将活动名切换为传入名称。关闭 ClickGUI（RSHIFT）时，游戏端调用 `saveActiveProfile()`，把当前模块状态写入活动档案。也可在需要持久化当前活动档案时显式调用该方法。

## 最小示例

`sprint` 当前没有 `speed` 设置；它支持 `mode`、`keep_on_slow` 和 `only_forward`。下面是合法的最小状态示例：启用 sprint，并指定其合法默认模式 `LEGIT`。

```json
{
  "name": "my-sprint",
  "moduleState": {"enabled": {"sprint": true}, "keybinds": {}, "settings": {"sprint": {"mode": "LEGIT"}}}
}
```
