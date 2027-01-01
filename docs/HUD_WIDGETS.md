# HUD 控件与布局

AAC 的 99 个内置模块中，有 14 个分别控制一个 HUD 控件。P1.2 列出的 13 个控件包括计分板，编辑器还保留原有的坐标与 FPS。完整列表见[模块清单](MODULES.md)。

[HudWidgetRegistry](../modules/aac-core/src/main/java/dev/aac/core/ui/HudWidgetRegistry.java) 记录控件 ID、默认位置、锚点和参考尺寸。[HudCanvas](../modules/aac-game/src/main/java/dev/aac/game/HudCanvas.java) 使用缩放后的 GUI 像素测量内容，绘制与编辑器共享实际边界。

## 模块门控

[OverlayRenderer](../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java) 通过 `visibleWidgets` 调用 [HudVisibilityModel](../modules/aac-core/src/main/java/dev/aac/core/ui/HudVisibilityModel.java) 的 `visible` 方法。游戏内要求模块存在、已启用且控件未隐藏。HUD 编辑器允许预览表内的全部控件，未知 ID 在两种模式下都不可见。下表按 `HudVisibilityModel.allMappings()` 的顺序列出全部 14 项。

| HUD 控件 ID | 门控模块 ID |
| --- | --- |
| `watermark` | `watermark` |
| `coords` | `coords_fps` |
| `potions` | `potion_status` |
| `armor` | `armor_status` |
| `arraylist` | `text_gui` |
| `keystrokes` | `keystrokes` |
| `target_info` | `target_indicator` |
| `radar` | `radar` |
| `clock` | `clock` |
| `compass` | `compass` |
| `reach_display` | `reach_display` |
| `duel_info` | `duel_info` |
| `friends` | `friends` |
| `scoreboard` | `scoreboard` |

## 渲染管线

[OverlayRenderer](../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java) 把 HUD 数据交给 [HudWidgets](../modules/aac-game/src/main/java/dev/aac/game/HudWidgets.java)。游戏中先画独立方块标记，再画文字列表和指南针。实体叠加层位于这些控件和雷达、按键之间。HUD 编辑器跳过独立方块与实体叠加层，先按游戏布局绘制可见控件，再补齐其余预览，不会临时启用模块或把同一 HUD 重画两遍。

- 共享文字面板使用 6 像素左右内边距、2 像素上下内边距和统一基线。默认字号对应 9 像素，行高随字号增加。过长文字按 Unicode 码点截断，过长列表末行用 `+N` 显示未展开数量。
- 未定位控件使用注册表起点。默认锚点、零偏移且空间足够时，重叠控件沿列向下避让，必要时尝试相邻列。自选锚点以屏幕边缘为基准，偏移朝内，水平居中锚点支持横向偏移。手动摆放和显式偏移允许重叠。
- 渲染时按当前窗口大小裁剪左上角，窗口缩小不会覆盖原始坐标。单轴尺寸超过窗口时，该轴固定在零点，极端字号和缩放下仍可能有内容超出视口。
- 编辑器中的全局样式覆盖同名模块显示设置。颜色覆盖替换 RGB，保留源颜色的 Alpha，再应用不透明度与淡出。隐藏控件仍有淡化预览和命中框。文字缩放复用基准字体图集，避免为拖动中每个百分比创建纹理。

## NameProtect 与 Friends

### 名称替换

[NameProtectModule](../modules/aac-core/src/main/java/dev/aac/core/modules/NameProtectModule.java) 的 `alias` 默认为 `You`。启用 `name_protect` 且别名去掉首尾空白后非空时，`protectText` 才调用 `NameProtectModule.protect`。[NameProtectModel](../modules/aac-core/src/main/java/dev/aac/core/modules/hud/NameProtectModel.java) 忽略大小写，替换文本中每一处匹配的原名。HUD 和 ESP 都不检查 `protect_chat` 或 `protect_tab`。

**原名需要先通过 `setRealName` 设置。** `GameApi` 没有提供本地玩家名，渲染器会保留模块已有的原名。未设置原名或原名为空时，即使启用了模块，显示文本也保持原样。

| 显示位置 | 替换范围 |
| --- | --- |
| ESP 名称标签 | `nametagLabel` 先处理 `t.name`，仅在生命值大于 0 时追加血量和 `hp`。`drawEsp` 按整行文本的宽度居中。 |
| 目标信息 `target_info` | 先对目标名调用 `protectText`，再生成信息行、测量宽度。血量和命中统计保持原样。 |
| 决斗信息 `duel_info` | `protectHeading` 只处理首行第一个冒号和空格（`: `）之后的文本，涵盖 `Duel: ` 后的双方名称。双方血量行和 `No duel` 保持原样。 |
| 好友列表 `friends` | 按添加顺序取前 8 个名字，逐个调用 `protectText`。名单中保存的原名不变。 |

### 好友高亮

`friendColor` 仅在 [FriendsModule](../modules/aac-core/src/main/java/dev/aac/core/modules/FriendsModule.java) 已启用、模式包含颜色、`highlight` 已开启且目标是名单中的玩家时返回 `friends.color()`。高亮默认开启，`color` 默认为亮绿色（ARGB `0xFF55FF55`）。`isFriend(t.name)` 按原名查找，忽略大小写和首尾空白。列表的 8 人显示上限不影响查找。名称标签和雷达各自检查显示开关；启用 `only_visible` 后，隐藏或不在视线内的目标使用普通色。

| 显示位置 | 普通颜色 | 好友高亮生效时 |
| --- | --- | --- |
| ESP 名称标签 | `tags.color()`，默认白色（`0xFFFFFFFF`） | 先选好友色，再按距离淡出整行标签。 |
| 雷达标记 | 玩家用 `C_ON`（`0xFF6FCF97`），非玩家用 `C_MUTED`（`0xFF8A93A8`） | 直接使用好友色，不叠加 ESP 的距离淡出。 |

例如，好友名单里有 `Alex`，NameProtect 将其显示为 `Guest`。开启高亮并保留默认好友色时，标签会显示为亮绿色的 `Guest 20.0hp`，雷达上对应的点也是亮绿色。实体框和连线仍用各自模块的颜色，好友列表也使用高亮色，控件自选颜色可覆盖列表文字。

关闭 `friends` 后，编辑器仍可预览已有的好友名单，ESP 标签和雷达标记则恢复普通颜色。

## ESP 实体框、连线与名称标签

ESP 不在 `HudWidgetRegistry` 和 `HudVisibilityModel.allMappings()` 中，无法拖动。编辑器中跳过独立 ESP 绘制。`tracers`、`player_esp` 和 `nametags` 全部关闭时，渲染器跳过整个 ESP 步骤。

`drawEsp` 从 `source.espTargets()` 读取候选目标，用 `CameraMath` 构建视图和投影矩阵。`espVisible` 先按三维距离和相机朝向筛选，只保留距视点不超过 64 格、在相机前方且达到近裁剪距离（0.05 格）的目标。即使模块的 `distance` 设得更远，仍受 64 格上限约束。

`espGeometry` 按以下优先级决定是否画框和连线，`nametagColor` 独立决定是否显示标签。三者共用一次 `EspModel.projectBox(...)` 的投影结果，投影无效时全部跳过。

1. **`tracers` 优先绘制实体框和连线。** 若 `tracers.shouldDraw(t.distance, t.player, true)` 通过，就用 `tracers.color()` 画框，并从屏幕底边中点连到框中心。筛选会检查 `distance` 和 `players_only`，视线参数固定为 `true`。
2. **`player_esp` 可单独绘制实体框。** 若 `tracers` 未启用或未选中该目标，且 `players.shouldDraw(t.player, t.distance)` 和 `players.drawBox()` 均通过，就用 `players.color()` 画框。该分支按自身的 `distance` 和 `players_only` 筛选，仅在 `BOX` 或 `BOTH` 模式下画框。`OUTLINE` 模式没有单独的绘制逻辑，模块内的 `tracers` 设置也不会触发连线。

**`nametags` 可以单独显示名称标签。** 原始名称非空且距离大于 0 时，渲染器用原名判断好友颜色，用 `nametagLabel` 生成经过 NameProtect 处理的显示名及可选血量，在投影框上方居中绘制。这里没有调用 `NametagsModule.lines(...)` 或 `NameTagsModel`，因此 `show_health` 和 `show_distance` 不影响这行文字。顶部的 `target_info` 由 `target_indicator` 独立控制。

`NametagScaleModel` 分别提供距离缩放和淡出。**当前渲染器只应用淡出，字号不随距离变化。**

- `scale(distance)` 默认在 4 格以内返回 1.5 倍，4 到 32 格之间线性降至 0.5 倍，之后保持 0.5 倍。`drawEsp` 未调用此方法，也未读取 `nametags` 的 `scale` 设置。
- `nametagColor` 先用 `friendColor(friends, t, tags.color())` 选色，再调用 `NAMETAG_SCALE.alpha(t.distance, ESP_RANGE / 2, ESP_RANGE)`。淡出系数在 32 格以内为 255，随后线性降至 64 格处的 0。最终透明度按 `(原色 Alpha × 淡出系数 + 127) / 255` 做整数除法，RGB 保持不变。结果小于 4 时跳过标签，避免字体渲染器将其当作不透明文字。

## 控件清单

下表给出未手动摆放时的起点。右侧距离按实际控件宽度计算，底部距离按实际高度计算。

| 控件 | 默认起点 | 显示与设置 |
| --- | --- | --- |
| Watermark | 左上 (4, 4) | 客户端名、版本、FPS、延迟、时间可叠放或按分隔符单行显示。 |
| Coords / FPS | 左上 (4, 20) | 游戏坐标、朝向、FPS 与可选延迟，支持整数、小数和标签。没有世界数据时仅编辑器显示占位。 |
| ArrayList | 右上，距顶 4 | 仅列启用且允许在 HUD 列表中显示的模块。支持分类、计数、排序、倒序、小写、紧凑单行、逐行彩虹与 160 ms 入场淡入。 |
| Keystrokes | 左下，距左 4、距底 6 | 按实际键宽和可见行定位。隐藏空格会收起该行。鼠标格可显示键名、键名加 CPS 或只显示 CPS。支持描边与松开淡出。 |
| TargetInfo | 顶部居中，距顶 4 | 目标名、血量、距离、方向、小数位和血量色或彩虹色由模块控制。命中后附统计行。无目标时仅编辑器预览。 |
| Scoreboard | 右上，距右 4、距顶 84 | 沿用模块解析、标题、净化和 1–15 行上限。右键可以单独调计分板样式。 |
| Clock | 左上 (140, 20) | 编辑与运行共用时区、日期和时制。间隔模式按设定秒数向下取整，小于一分钟时可显示秒。 |
| Compass | 左上 (4, 52) | 文字或条形。刻度、角度、目标标记及标记颜色按模块设置绘制，刻度与标题分行。 |
| ReachDisplay | 左上 (140, 36) | 收到攻击事件且桥接提供有效目标距离后，显示距离与可选计时。距离模式从 3 格起变色，按淡出时长渐隐，过期恢复占位。事件本身不能证明服务器判定命中。 |
| DuelInfo | 左上 (140, 52) | LEGIT 只在有对局时显示，STATIC 保留空闲面板。按模块设置显示标题、名称、血条、差值。真实对局数据仍依赖调用方提供。 |
| Radar | 右下，距两边各 4 | 详见下节。 |
| Potions | 左上 (4, 36) | 文字或颜色图标，支持持续时间、等级、环境效果、排序、上限、药水本色或彩虹。 |
| Armor | 右上，距顶 20 | 按装备槽对齐，支持耐久文字、百分比、条形和分段耐久色。 |
| Friends | 左上 (140, 96) | 受 `show_tab` 控制，按名单顺序显示前 8 人。空名单只在编辑器预览。 |

## 雷达（`radar`）

雷达独立读取 `HudSource.espTargets()`。模块按水平距离、玩家及生物开关筛选，默认范围为 32 格，包含边界。开启跟随朝向时正前方朝上，关闭时使用固定朝向。默认面板为 64 像素，模块缩放与编辑器缩放相乘。圆形和方形都保留 4 像素标记边距。背景、中心十字、点大小、连线、名称均可切换。名称先执行 NameProtect 再限制在面板矩形内，好友高亮使用原名。圆形模式保持正圆，方形模式的底板使用控件圆角。

## 编辑器与 `hud.json`

[操作说明](GUI.md#8-游戏内-hud-编辑器)列出了鼠标和快捷键。[HudEditor](../modules/aac-core/src/main/java/dev/aac/core/ui/HudEditor.java) 使用一次按下时的边界快照执行拖动或等比缩放，多选以整体外框为准。默认吸附屏幕边缘及中心的阈值为 6 像素，其他控件的边线与中线为 3 像素；优先级依次为屏幕、控件、网格。拖动过程中绘制实际吸附线，释放才提交一笔历史记录。历史最多 64 笔，重新启动后清空。

### 布局状态与持久化

**所有 Profile 共享同一布局**。切换档案保留控件位置、锁定、隐藏、编辑器缩放与样式覆盖。模块开关、数据格式、未覆盖样式和模块偏移使用当前档案的设置。复位可清除覆盖，不改模块参数。

[HudLayoutStore](../modules/aac-core/src/main/java/dev/aac/core/ui/HudLayoutStore.java) 在 `AacPaths.home()` 下使用以下 UTF-8 文件，默认目录为 `~/.aac`。

| 文件 | 用途 |
| --- | --- |
| `hud.json` | 自动读取与保存。保存时在同目录写临时文件并原子替换，文件系统不支持时回退到普通替换。 |
| `hud.json.bak` | 上一份可解析布局，首次保存时也会建立备份。主文件损坏或丢失时优先恢复备份到内存，下次编辑写回。两份均不可用则使用默认布局。 |
| `hud-layout.json` | 显式导入和导出的交换文件。导出会替换此文件。导入前完整校验，失败保留当前状态和历史；成功后可撤销。 |

兼容仅有 `x`、`y` 的旧布局。坐标是加上档案偏移之前的基准值，拖动时扣除偏移，防止反复拖动累加。允许仅保存样式，此时位置继续跟随锚点。

```json
{
  "watermark": {"x": 24, "y": 16},
  "clock": {"style": {"FONT": 12, "ALIGN": 1, "SHADOW": 0}},
  "scoreboard": {"x": 220, "y": 90, "style": {"SCALE": 125, "LOCKED": 1}}
}
```

样式字段都是整数。缩放 `SCALE` 为 50–250%，字号 `FONT` 为 6–32，圆角 `RADIUS` 为 0–16，`RGB` 为 0–16777215，`OPACITY` 为 0–100%，`ALIGN` 的 0、1、2 分别为左、中、右。开关 `SHADOW`、`BACKGROUND`、`LOCKED`、`HIDDEN` 用 0 或 1。文件限制 64 KiB，未知 ID、未知字段、越界值或残缺坐标会使整份文件失效。空对象表示全部复位。

## 新增 HUD 控件

1. 在 `HudEditorState` 增加 ID，在 `HudWidgetRegistry` 和 `HudVisibilityModel` 登记参考尺寸、锚点与模块映射。
2. 在 `HudWidgets` 使用共享 `HudCanvas` 测量和绘制控件，同时提供无世界数据的编辑器预览。预览名称复用模块的中英文名称键。
3. 更新注册表和门控测试，补充绘制、交互、保存和恢复用例。

## 验证边界

`HudEditorTest`、`HudLayoutStoreTest` 和 `HudWidgetsTest` 覆盖手势、历史、磁盘往返、损坏恢复、记录绘制指令以及无数据预览。这些测试没有启动客户端或生成实机截图。仍需在游戏中检查字体清晰度、GL 状态、输入手感、极小分辨率和动态长列表，步骤见 [GUI 回归检查](GUI.md#12-hud-边界情况与回归检查)。
