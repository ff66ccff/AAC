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
