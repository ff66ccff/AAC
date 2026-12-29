# AAC 档案预设

AAC 档案是 JSON 文件，默认保存在 `~/.aac/profiles/<name>.json`。仓库中的预设可以复制到该目录后使用；`~` 在 Windows 上通常指向当前用户目录，例如 `C:\Users\<用户名>`。

## 安装与选择

在 PowerShell 中复制一个预设：

```powershell
New-Item -ItemType Directory -Force "$HOME\.aac\profiles" | Out-Null
Copy-Item .\config\profiles\legit.json "$HOME\.aac\profiles\legit.json"
```

把 `legit.json` 换成 `balanced.json` 或 `rage.json` 即可安装其它预设。启动 AAC 后，在 GUI 的“配置档案”中选择对应名称；支持命令行档案参数的启动方式可以使用：

```text
--profile legit
```

档案顶层包含 `name`、`description`、`version` 和 `moduleState`。`moduleState` 使用 ModuleManager 的 `enabled`、`keybinds`、`settings` 三个部分；未列出的模块或设置保持当前实现的默认值。

## 三种预设

| 预设 | 定位 | CPS | Reach | Velocity | Aim 参数 |
| --- | --- | --- | --- | --- | --- |
| `legit` | 低强度、偏自然操作，带基础 HUD | 10，jitter 0.15 | 未覆盖 | H 85 / V 100 / chance 100 | range 10 / speed 110 / smoothness 0.80 |
| `balanced` | 中等强度战斗辅助与可视化 | 12，jitter 0.18 | 3.15 | H 80 / V 100 / chance 100 | range 20 / speed 170 / smoothness 0.65 |
| `rage` | 高强度战斗、自动化与测试 | 16，jitter 0.22 | 3.6 | H 60 / V 100 / chance 100 | range 60 / speed 280 / smoothness 0.45 |

三个档案都使用 `aim_assist` 的 `HUMAN` 模式和垂直瞄准；`balanced` 增加玩家 ESP、透视相关显示、目标信息和雷达，`rage` 进一步启用 Silent Aura、Triggerbot、Backtrack、Scaffold、容器与物品自动化等功能。

## 空岛战争与起床战争预设

按上面的安装步骤，将复制命令中的两处 `legit.json` 都换成 `skywars.json` 或 `bedwars.json`。启动 AAC 后，点击 ClickGUI 顶部的 `P: <当前档案名>`，循环切换到 `skywars` 或 `bedwars`。切换前会自动保存当前档案。

两者都启用疾跑、自动换装和工具切换，瞄准辅助的键码为 `33`，连点速度为 11 CPS（jitter 0.16）。投掷药水、自动治疗和自动图腾的生命值阈值分别为 14、12 和 6。两者都使用 Gamma 8 和最远 96 格的绿色追踪线。

| 对比项 | `skywars`（空岛战争） | `bedwars`（起床战争） |
| --- | --- | --- |
| 侧重点 | 近战、换装与补给 | 近战、补给与搭桥 |
| Reach | `LEGIT`，在 3.0 至 3.2 格之间随机取值 | `STATIC`，固定 3.15 格 |
| Velocity | 水平 80%，垂直 100% | 水平 75%，垂直 100% |
| 搭桥 | 未启用 | 启用 `bridge_assist` 和 `scaffold`，后者使用 `STATIC` 转向并开启 `tower` |
| 箱子拾取 | 未启用 | 配置了 `chest_stealer`，仅拾取贵重物品（`only_valuable: true`） |

### 兼容性说明

- 如果 `aac-core` 的 `Modules.java` 未注册 `chest_stealer`，加载 `bedwars` 时会跳过箱子拾取。自动保存时也会丢弃该模块及其设置。
- 两份档案沿用现有预设的绿色追踪线色值 `4278255360`（`0xFF00FF00`）。直接加载时颜色正确。单独运行 `ProfileValidator` 时，色值超出有符号 32 位整数范围，会报告 `expected COLOR`。如需通过该项校验，可在本地副本中将色值改为等价的 `-16711936`。
