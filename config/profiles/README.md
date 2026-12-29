# AAC 档案预设

AAC 档案是 JSON 文件，默认保存在 `~/.aac/profiles/<name>.json`。仓库中的预设可以复制到该目录后使用。`~` 在 Windows 上通常指向当前用户目录，例如 `C:\Users\<用户名>`。

## 安装与选择

在仓库根目录打开 PowerShell，复制要使用的预设。

```powershell
New-Item -ItemType Directory -Force "$HOME\.aac\profiles" | Out-Null
Copy-Item .\config\profiles\legit.json "$HOME\.aac\profiles\legit.json"
```

把 `legit.json` 换成 `balanced.json`、`rage.json`、`skywars.json` 或 `bedwars.json` 即可安装其它预设。启动 AAC 后，点击 ClickGUI 顶部的 `P: <当前档案名>` 循环切换，切换前会自动保存当前档案。如果启动器支持档案参数，也可以在启动时指定档案。

```text
--profile legit
```

## 如何选择预设

下表按 JSON 中 `moduleState.enabled` 为 `true` 的条目计数。实际效果取决于客户端对各模块的接入情况。多人游戏请遵守服务器规则。

| 预设 | 启用数 | 主要用途与设置 |
| --- | ---: | --- |
| `legit` | 19 | 保留 `watermark` 简洁模式，仅显示 AAC。`rearview` 设为按住查看（`HOLD`），`friends` 只高亮好友，关闭提醒。 |
| `balanced` | 29 | `projectiles` 和 `spawner_finder` 分别标记 48 格内的投射物和 64 格内的刷怪笼，均只画框。`auto_item` 在生命值 ≤ 10 时尝试使用金苹果。 |
| `rage` | 34 | 用于本地测试。`throw_debuff` 要求自身生命值 ≥ 15，冷却 2 tick。`rearview` 采用切换模式，`macros` 关闭聊天展开，`blink` 固定窗口为 300 毫秒，队列上限为 20。 |
| `skywars` | 21 | `projectiles` 用方框和连线标记 64 格内的箭、雪球、鸡蛋和末影珍珠。`friends` 同时开启高亮和提醒。 |
| `bedwars` | 25 | `throw_debuff` 要求自身生命值 ≥ 16，冷却 6 tick。`auto_item` 在生命值 ≤ 10 时尝试使用熟牛肉（`cooked_beef`），金苹果仍由 `auto_gap` 处理。`inventory_manager` 开启整理并关闭自动丢弃，保留搭桥材料。 |

`balanced` 还启用两项聊天设置。`chat_filter` 默认遮盖 `bad,toxic`，忽略大小写，跳过自己的消息。可用英文逗号分隔 `words` 中的词条。`name_protect` 在聊天和玩家列表中用 `You` 替换自己的名称。

档案不包含好友名单、宏命令或后视快捷键。需要时请根据客户端支持情况单独配置。

## 三种战斗预设

| 预设 | 定位 | CPS | Reach 的 `range` 配置值 | Velocity | Aim 参数 |
| --- | --- | --- | --- | --- | --- |
| `legit` | 低强度、偏自然操作，带基础 HUD、指南针和简洁水印 | 10，jitter 0.15 | 未覆盖 | H 85 / V 100 / chance 100 | range 10 / speed 110 / smoothness 0.80 |
| `balanced` | 中等强度战斗辅助、可视化与常用 HUD | 12，jitter 0.18 | 3.15 | H 80 / V 100 / chance 100 | range 20 / speed 170 / smoothness 0.65 |
| `rage` | 高强度战斗、自动化与本地测试 | 16，jitter 0.22 | 3.6 | H 60 / V 100 / chance 100 | range 60 / speed 280 / smoothness 0.45 |

`balanced` 和 `rage` 沿用 `reach` 的默认 `LEGIT` 模式，实际范围在 3.0 至 3.2 格之间随机取值。表中的 `range` 仅在 `STATIC` 模式下生效。

三个档案都使用 `aim_assist` 的 `humanize: HUMAN` 和垂直瞄准。`balanced` 增加玩家 ESP、透视相关显示、目标指示、雷达、搜索高亮和减益处理。`rage` 进一步启用 Silent Aura、Triggerbot、Backtrack、Scaffold、容器与物品自动化、反火球和自动金苹果。

## 空岛战争与起床战争预设

两者都启用疾跑、自动换装和工具切换，瞄准辅助的键码为 `33`，连点速度为 11 CPS（jitter 0.16），并加入自动金苹果、反火球和按键 HUD。投掷药水、自动治疗和自动图腾的生命值阈值分别为 14、12 和 6。两者都使用 Gamma 8 和最远 96 格的绿色追踪线。

| 对比项 | `skywars`（空岛战争） | `bedwars`（起床战争） |
| --- | --- | --- |
| 侧重点 | 近战、换装、补给、反火球与按键 HUD | 近战、补给、搭桥、反火球与按键 HUD |
| Reach | `LEGIT`，在 3.0 至 3.2 格之间随机取值 | `STATIC`，固定 3.15 格 |
| Velocity | 水平 80%，垂直 100% | 水平 75%，垂直 100% |
| 搭桥 | 未启用 | 启用 `bridge_assist` 和 `scaffold`，后者使用 `STATIC` 转向并开启 `tower` |
| 箱子拾取 | 未启用 | 配置了 `chest_stealer`，仅拾取贵重物品（`only_valuable: true`） |

追踪线使用绿色 ARGB 色值 `-16711936`（无符号表示为 `4278255360`，即 `0xFF00FF00`），可直接通过有符号 32 位整数校验。

## 编辑与校验

档案顶层包含 `name`、`description`、`version` 和 `moduleState`。`moduleState` 下的 `enabled`、`keybinds` 和 `settings` 都以 [Modules.ids()](../../modules/aac-core/src/main/java/dev/aac/core/modules/Modules.java) 中的模块 ID 为键。加载时，省略的模块默认关闭，未指定的按键解除绑定，未指定的设置恢复为模块默认值。

`settings` 的下一层键使用对应模块源码中 `Setting.*` 声明的设置 ID。修改后，在仓库根目录运行以下命令检查所有预设的 JSON 语法、模块 ID 和设置 ID。设置值的类型、取值范围和模式名需另行对照模块源码。

```powershell
python tools\verify_profiles.py
```
