# AAC GUI 与 HUD（Minecraft 1.8.9）

## 1. 打开菜单并调整界面

在主菜单或游戏内没有其他界面时，按一次反引号键（工具栏显示 `~`，默认键码 `41`）打开 ClickGUI。工具栏从左到右有搜索框、当前档案、语言（`EN` / `ZH`）、`HUD`、当前菜单键和 `R`。下方是六个独立的分类浮窗。

[输入映射](#4-输入映射) · [常见问题](#7-常见问题) · [HUD 编辑器](#8-游戏内-hud-编辑器) · [控件与模块对照](#9-hud-控件与默认位置)

### 调整时钟位置

1. 点击搜索框，输入 `clock`，按 `Enter` 结束输入。搜索同时匹配模块 ID 和当前语言的名称，切到中文后仍能用 `clock` 找到“时钟”。
2. 点击模块行右侧的箭头查看内联设置。左键点击名称会切换启用状态。只想查看设置时，也可以右键点击名称。
3. 点击工具栏的 `HUD`，拖动时钟外框到目标位置，松开左键保存。按菜单键退出编辑器。普通 HUD 只显示已启用且满足显示条件的控件。
4. 再打开菜单，点回搜索框，用 `Backspace` 删空查询即可看到全部分类。`Esc` 结束输入时会保留查询。

**重置前先确认操作区域。** 工具栏的 `R` 恢复浮窗和工具栏位置。在 HUD 编辑器内，右键点击任何位置都会清除**所有**控件的自定义位置。两套布局的保存位置见[配置与档案](CONFIGURATION.md)。

[网页 ClickGUI](../web/clickgui.html) 和 [HUD 编辑器](../web/hud-editor.html) 使用预览数据，操作见 [web/README.md](../web/README.md)。游戏内浮窗的样式说明见 [CLICKGUI_STYLE.md](CLICKGUI_STYLE.md)。

## 2. ClickGuiState 状态机

| 字段 | 初始值 | 用途 |
| --- | --- | --- |
| `selectedCategory` | `Category.COMBAT` | 当前分类 |
| `search` | `""` | 原始搜索文本 |
| `selectedModuleId` | `null` | 当前展开内联设置的模块 ID |
| `open`、`hudEditor` | `false` | ClickGUI 开关、HUD 编辑状态 |
| `scrollModules`、`scrollSettings` | `0` | 兼容接口的滚动偏移。浮窗使用 `columnOffsets` 独立滚动 |
| `panelX[]`、`panelY[]` | `12 + 134*i`、`44` | 各分类面板左上角（820×470 画布坐标） |
| `toolbarX`、`toolbarY` | `12`、`6` | 可拖动工具栏左上角 |
| `draggingPanelId`、`dragMoved` | `null`、`false` | 当前拖动目标（分类 ID 或 `"toolbar"`）与是否越过 2.5 px 阈值 |

| 方法 | 行为 | 边界 |
| --- | --- | --- |
| `isOpen()` | 读取 ClickGUI 开关。 | 初始关闭。 |
| `setOpen(boolean open)`、`toggleOpen()` | 开关时结束编辑和菜单键监听、收起档案下拉。关闭时还会退出 HUD 编辑、停止面板拖动并清零分类与列表滚动。 | 保留搜索、模块选择、折叠状态和面板位置。 |
| `isHudEditor()`、`setHudEditor(boolean on)` | 读取或设置 HUD 编辑状态。 | setter 不检查 GUI 是否已打开。 |
| `selectedCategory()`、`selectCategory(Category c)` | 切换分类时清除模块选择，重置 `scrollModules` 和 `scrollSettings`。 | `null` 或当前分类不改变状态。 |
| `cycleCategory(int delta)` | 按 `Category.ordered()` 循环移动，再调用 `selectCategory`。 | 支持正负步长；绕回原分类时不重置选择。 |
| `search()`、`setSearch(String q)` | 设置查询时将各面板的 `columnOffsets` 和 `scrollModules` 清零。 | `null` 存为 `""`，保留模块选择。 |
| `selectedModuleId()`、`selectModule(String moduleId)` | 切到不同且非 `null` 的 ID 时将 `scrollSettings` 清零。 | 重复选择或清除选择时保留原偏移。 |
| `scrollModules()`、`scrollSettings()` | 读取对应的滚动偏移。 | 初始均为 `0`。 |
| `scrollModulesBy(int delta, int max)`、`scrollSettingsBy(int delta, int max)` | 把对应偏移加上 `delta`，再限制在 `[0, Math.max(0, max)]`。 | `max` 为负数时结果为 `0`。 |
| `visibleModules(List<AacModule> all)` | 按分类或查询过滤，保持输入顺序。 | `all == null` 时返回空列表。 |
| `visibleSettings(module, rowsPerPage)` | 按注册顺序返回 `isVisible()` 为真的设置，忽略 `rowsPerPage`。 | `visibleSettingCount` 统计可见项，`visibleSettingsWindow(module, first, limit)` 返回限幅后的窗口。 |
| `selectedIndex(List<AacModule> list)` | 按 ID 查找模块在给定列表中的索引。 | 列表为 `null`、无选择或未找到时返回 `-1`。 |
| `cycleModule(List<AacModule> list, int delta)` | 在给定列表中循环移动，调用 `selectModule` 并返回选中的模块。 | 列表为 `null` 或空时返回 `null`，不改变选择；当前选择不在列表中时，`delta >= 0` 选首项，`delta < 0` 选末项。 |
| `panelX/panelY(Category)`、`setPanelPosition(Category, float, float)` | 读取或设置分类面板位置，限制在画布内（头部始终可见）。 | `null` 分类忽略或返回 `0`。 |
| `toolbarX()/toolbarY()`、`setToolbarPosition(float, float)` | 读取或设置工具栏位置，限制在 `canvasWidth - 344`、`canvasHeight - 26` 内。 | 非法浮点值由调用方过滤（`loadLayout`）。 |
| `beginPanelDrag(id, px, py)`、`dragPanel(px, py)`、`endPanelDrag()`、`cancelPanelDrag()` | 开始/继续/结束/取消拖动。px/py 为画布坐标；先用抓取偏移求新位置，移动超过 2.5 px 才生效。`endPanelDrag` 返回本次是否实际移动；`setOpen(false)` 会取消拖动但保留位置。 | 未知 ID 不进入拖动；工具栏使用 `TOOLBAR_ID`（`"toolbar"`）。 |
| `resetPanelPositions()` | 恢复默认坐标与面板顺序，结束拖动。 | 保留折叠状态、搜索和模块选择。 |
| `layoutToMap()`、`loadLayout(map)` | 以工具栏和分类 ID 为键，读写 `[x, y]` 数组。 | 忽略未知 ID、格式错误和非有限坐标，合法位置限制在画布内。 |
| `scrollColumn(Category)`、`scrollColumnBy(Category, int delta, int max)` | 读取或改变分类面板的滚动偏移，模块与内联设置共用该值。 | `max` 为负数时结果为 `0`。 |

[ClickGuiState](../modules/aac-core/src/main/java/dev/aac/core/ui/ClickGuiState.java) 的分类轮转顺序为 `COMBAT → MOVEMENT → RENDER → WORLD → INVENTORY → HUD`。轮转和滚动先用 `long` 做加法，再分别循环取值或限制范围。

空查询时，`visibleModules` 只返回当前分类的模块。游戏内的 [ClickGuiView](../ui/clickgui/src/dev/aac/game/ui/ClickGuiView.java) 会逐个分类构建浮窗。它对查询去掉首尾空白，以 `Locale.ROOT` 转小写并做子串匹配。查询非空时隐藏无匹配的面板，临时展开有匹配的面板。清空查询后重新按各面板的折叠状态显示。

## 3. OverlayRenderer 渲染布局

[OverlayRenderer](../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java) 处理输入、保存布局并提供绘图接口。`ClickGuiView` 负责绘制浮窗和登记可点击区域。工具栏覆盖分类面板，档案下拉在最上层。

| 区域 | 初始位置和尺寸（画布单位） | 操作 |
| --- | --- | --- |
| 工具栏 | 左上角 `(12, 6)`，大小 `344 × 26` | 按住标志或空白处拖动。点击 `R` 还原位置和面板顺序。 |
| 分类标题 | 第 `i` 个面板从 `(12 + 134 × i, 44)` 开始，`i` 从 0 起。宽 124，标题高 22。 | 拖动标题将面板置顶。左键点折叠箭头或右键点标题文字可折叠或展开。折叠时清除该分类内的模块选择。 |
| 面板正文 | 高度随可见行和画布剩余空间变化。 | 松开鼠标键，在正文上滚动滚轮，每步移动 16 个画布单位。模块和内联设置一起滚动，只有完整进入视口的行可点击。 |
| 档案下拉 | 跟随工具栏，最多显示 8 个按名称排序的档案。 | 在下拉内滚动浏览，点击名称切换，点击“新建档案”复制当前状态。点击外部只收起下拉。 |

横向或纵向移动超过 2.5 个画布单位才会拖动浮窗。标题下至少预留 48 个单位。松开鼠标后，渲染器等约 600 ms 再保存改动，提前关闭菜单会立即写入待保存的位置。具体字段见 [`clickGuiLayout` 配置](CONFIGURATION.md)。

## 4. 输入映射

| 操作位置 | 左键或键盘 | 右键 |
| --- | --- | --- |
| 工具栏菜单键 | 点击后显示 `...`，按新键保存。`Delete` 恢复默认，`Esc` 取消。也可点击档案下拉底部的 `MENU` 行开始监听。 | 下拉关闭时，右键点击工具栏菜单键恢复 `~`。 |
| 模块名称 | 切换启用状态并选中模块。右侧箭头只展开或收起设置。 | 选中模块，保留启用状态。 |
| 模块的“按键绑定”行 | 点击后按新键。`Delete` 清除绑定，`Esc` 或当前菜单键取消。 | 清除绑定（`-1`）。 |
| 设置中的 `KEY` 控件 | 点击后按新键。忽略单独的 `Shift` 和 `Ctrl`，`Delete` 恢复设置默认值，`Esc` 取消。 | 恢复设置默认值。 |
| `BOOL` / `MODE` / `COLOR` | 切换布尔值、循环模式或切换到调色板下一种颜色。 | 恢复默认值。 |
| `NUMBER` | 点击或拖动滑轨，在允许范围内按步长调整。 | 右键点滑轨恢复默认值。 |
| `TEXT` | 点击编辑，输入即时生效。`Backspace` 删除末尾字符，`Enter` 或 `Esc` 结束并保留修改。 | 恢复默认值。 |

搜索和文本编辑读取键盘事件提供的字符。输入或监听按键时，按键优先交给当前控件处理。其余情况下，`Esc` 会先结束正在进行的面板拖动或收起档案下拉，没有这两种状态时才关闭菜单。按当前菜单键也能关闭菜单。关闭时保存活动档案。

点击 `EN` / `ZH` 立即切换显示语言。已有查询会按新语言重新匹配，语言选择的作用范围见[本地化](LOCALIZATION.md)。

## 5. 渲染管线细节

- **坐标转换。** `mouseSample` 将窗口中的鼠标位置从左下原点换为左上原点。设窗口尺寸为 `dw × dh`，逻辑屏幕尺寸为 `w × h`，则 `x = mx × w / dw`、`y = h - 1 - my × h / dh`，使用整数除法。
- **画布缩放。** ClickGUI 将 `820 × 470` 画布按 `min(2, (w - 8) / 820, (h - 8) / 470)` 等比缩放后居中。拖动时减去画布原点再除以缩放系数。HUD 编辑直接使用逻辑屏幕坐标。
- **绘制与命中。** `hitAt` 从最后登记的区域往前查找，重叠时上层优先。正常 HUD 要求 `inGame()` 和 `inWorld()` 成立且没有其他游戏界面。ClickGUI 开启时在 HUD 之后绘制，进入编辑器后则由 `drawHudEditor` 重建控件命中区。

## 6. HUD 模型 API 速查

`HudFormats` 的公开方法均为 `static`：

| 签名 | 示例 |
| --- | --- |
| `String formatCoords(double x, double y, double z)` | `formatCoords(12.5, 64, -7.25)` → `"XYZ: 12.5 / 64.0 / -7.3"` |
| `String formatCoordsInteger(double x, double y, double z)` | `formatCoordsInteger(12.6, 64, -7.2)` → `"XYZ: 13, 64, -7"`（`Math.round`） |
| `String formatFps(int fps)` | `formatFps(144)` → `"FPS: 144"` |
| `String formatHours(long totalSeconds)` | `formatHours(3661)` → `"01:01:01"` |
| `String formatClock(long epochMillis, String timeZoneId)` | `formatClock(0L, "Asia/Shanghai")` → `"08:00:00"`；时区为 `null` 或无效时用 `UTC` |
| `String direction(float yaw)` | `direction(0f)` → `"S"`；`direction(90f)` → `"W"`；非有限值返回 `"S"` |
| `String formatDistance(double blocks)` | `formatDistance(4.25)` → `"4.3m"` |
| `String formatHealth(double hp)` | `formatHealth(17.5)` → `"17.5"` |
| `String formatCps(double cps)` | `formatCps(8)` → `"8.0"` |
| `double clamp(double value, double min, double max)` | `clamp(12, 0, 10)` → `10.0` |

- `KeystrokesModel`：记录 `W`、`A`、`S`、`D`、`SPACE`、`LMB`、`RMB` 的按下状态和最近一秒的鼠标点击数。用 `press(Key, boolean, long)`、`release(Key)`、`click(Key, long)` 更新，用 `isDown(Key)`、`cps(Key, long)` 查询；`reset()` 清空状态和历史，CPS 仅统计左右键。
- `TextGuiModel`：把启用模块整理成按分类首次出现顺序分组的显示条目，可加分类前缀或反转条目顺序。`entries(List<ModuleView>)` 生成条目，`count(List<Entry>)` 返回条目数，`width(List<Entry>, TextMeasurer, int)` 用传入的测量器计算最宽一行加左右内边距。
- `TargetInfoModel`：记录目标、命中数、连击、受击数和最近一秒的 CPS。用 `begin(String)`、`end()` 管理目标，`onHit(long)`、`onTakenDamage(long)`、`setTargetHealth(double)` 更新数据，`snapshot(long)` 读取统计快照，`lines(Snapshot)` 生成显示文本。护甲和距离目前是占位文本 `"Armor: --"`、`"Distance: --"`。

## 7. 常见问题

| 现象 | 检查方法 |
| --- | --- |
| 按菜单键没有反应 | 确认窗口有焦点，先关闭聊天、背包等界面，松开按键后再按一次。忘记改过的键时，退出客户端并按[配置说明](CONFIGURATION.md)检查 `menuKey`。 |
| 面板消失或无法收起 | 清空搜索。搜索期间只显示匹配面板并自动展开。若面板互相遮挡，拖开顶层面板或点击工具栏 `R`。 |
| 设置找不到或点不到 | 点击模块右侧箭头，确认设置的显示条件成立。把光标移到对应面板正文上滚动，直到整行可见。面板太靠下时先把标题向上拖。 |
| 编辑时有外框，退出后控件消失 | 先查[控件对应模块](#9-hud-控件与默认位置)的启用状态，再检查数据和显示条件。编辑模式可以预览未启用的控件。 |
| 调整分辨率后控件在屏幕外 | 已保存的 HUD 坐标不会随分辨率自动换算。先备份 `hud.json`，再按下一节重置或单独移除对应条目。 |

开发时可在 AAC 主目录下的 `logs/aac.log` 查找 `clickgui opened`、`clickgui drawn first time` 和 `hud drawn first time`，分别确认打开菜单、首次进入菜单绘制和首次进入 HUD 绘制。

## 8. 游戏内 HUD 编辑器

点击工具栏的 `HUD` 进入编辑模式，底部提示会显示当前菜单键。编辑器按下列方式处理鼠标。

- **移动单个控件。** 在有外框的控件内按住左键，拖到新位置后松开。控件会保留抓取点与左上角之间的距离，松开时保存。重叠时优先选中最后绘制的控件。
- **重置全部控件。** 右键点击任意位置会取消拖动，清空自定义坐标并立即把 `{}` 写入 `hud.json`。只想恢复一个控件时，退出客户端后备份文件，仅删除该控件条目。
- **退出。** 松开鼠标后按菜单键或 `Esc`，编辑器与 ClickGUI 一同关闭。游戏内编辑器支持移动和重置，滚轮不会缩放控件。

[HudEditorState](../modules/aac-core/src/main/java/dev/aac/core/ui/HudEditorState.java) 拖动时按命中框尺寸限制坐标。每轴下限是 0，上限是 `max(0, 屏幕长度 - max(8, 控件长度))`。在 `400 × 240` 的屏幕上把 `40 × 20` 的控件拖到 `(390, 230)`，保存的左上角为 `(360, 220)`。读取文件时只把数值转成整数，不会按当前屏幕重新限制范围。

## 9. HUD 控件与默认位置

[HudWidgetRegistry](../modules/aac-core/src/main/java/dev/aac/core/ui/HudWidgetRegistry.java) 登记了 13 个控件。[HudVisibilityModel](../modules/aac-core/src/main/java/dev/aac/core/ui/HudVisibilityModel.java) 将控件 ID 映射到控制显示的模块。编辑器中的外框取决于实际绘制结果，例如进入世界后才能显示坐标，目标信息需要可用的数据源。

| `hud.json` 控件 ID | 档案中的模块 ID | 注册表参考锚点 |
| --- | --- | --- |
| `watermark` | `watermark` | 左上 |
| `coords` | `coords_fps` | 左上 |
| `potions` | `potion_status` | 左上 |
| `armor` | `armor_status` | 右上 |
| `arraylist` | `text_gui` | 右上 |
| `target_info` | `target_indicator` | 顶部居中 |
| `radar` | `radar` | 右下 |
| `keystrokes` | `keystrokes` | 左下 |
| `clock` | `clock` | 左上 |
| `compass` | `compass` | 左上 |
| `reach_display` | `reach_display` | 左上 |
| `duel_info` | `duel_info` | 左上 |
| `friends` | `friends` | 左上 |

显示位置由 `OverlayRenderer.placeWidget` 决定。先查 `hud.json`，有自定义坐标时用该坐标加绘制偏移。未保存时按模块锚点、控件尺寸和偏移定位。没有锚点时才用绘制方法提供的默认坐标加偏移。

例如，`OverlayRendererTest` 在 `800 × 600` 的屏幕上放置一个 `100 × 20` 的右上锚定控件，偏移为 `(8, 12)`。未保存位置时左上角是 `(692, 12)`。将基准坐标保存为 `(37, 49)` 后，绘制位置变为 `(45, 61)`。如果切换锚点没有效果，先检查[自定义位置](CONFIGURATION.md)是否仍在。

## 10. ESP 与 Tracers 渲染

`drawEsp(w, h)` 需要有效的 `HudSource`、正的屏幕宽高和已启用的 `tracers` 模块。它从 `source.espTargets()` 读取候选目标，按以下步骤绘制：

1. `CameraMath.viewMatrix` 用相机眼位、偏航角和俯仰角构造视图矩阵。`CameraMath.perspective` 用视场角、宽高比 `w / h`、近裁剪面 `0.05` 和远裁剪面 `1000` 构造投影矩阵。
2. `shouldDraw(t.distance, t.player, true)` 默认仅接受距离在 `(0, 64]` 格内的玩家。距离上限和仅玩家选项可配置。此处视线参数固定为 `true`，未检查遮挡。
3. `EspModel.projectBox` 根据目标脚底中心、宽度和高度构造包围盒，将可见角点投影为屏幕矩形。跳过无效矩形，用四条线描边，再从屏幕底边中点 `(w / 2, h)` 向矩形中心画一条 tracer 线。
4. 边框和连线共用模块颜色。`EspModel.colorForDistance(t.distance, base, base & 0x00FFFFFF, 64.0)` 的远近两色只有透明度不同，绘制前又恢复了 `base` 的透明度，因此最终颜色不随距离变化。
5. 名字非空时，在矩形顶边上方 10 像素处居中显示名字。血量大于 0 时追加空格、`HudFormats.formatHealth` 格式化的一位小数和 `hp`，例如 `Alex 17.5hp`。

## 11. Radar 雷达

该控件的注册表基准尺寸为 `64 × 64`。绘制时 `drawRadar` 用 `radarSize` 计算实际边长，并将相同尺寸传给定位和编辑器外框。无自定义位置且无锚点时，默认左上角为 `(w - 边长 - 4, h - 边长 - 4)`。

## 12. HUD 边界情况与回归检查

| 检查场景 | 预期结果 |
| --- | --- |
| 拖动分类面板，松开鼠标后立即关闭菜单 | 关闭时写入待保存的位置。重新启动后打开菜单，面板应出现在保存的位置。 |
| 搜索 `clock` 后点击工具栏 `R` | 面板位置和顺序恢复，查询保留。删空查询后重新显示所有分类。 |
| 把 HUD 控件拖到屏幕右下角 | 拖动坐标按命中框宽高限制。重开编辑器时检查自定义位置和绘制偏移。 |
| 备份 `hud.json` 后，在 HUD 编辑器中右键点击空白处 | `hud.json` 变为 `{}`，ClickGUI 面板位置不变。 |
| 用 `400 × 240` 的视口、70° 视场角、眼位 `(0, 1.62, 0)` 和均为 0° 的偏航角、俯仰角投影宽 0.6、高 1.8 的目标 | 脚底中心在 `(0, 0, -5)` 时投影无效，在 `(100, 0, 5)` 时矩形虽完全在屏外，`projectBox` 仍返回 `valid = true`。第 10 节的“可见”指通过 `RenderMath.project` 的深度检查，该方法未按视口边界裁剪。 |
| 雷达中心为 `(32, 32)`，偏航角为 0°，目标相对眼位的偏移为 `(0, 100, 32)` | 目标点落在 `(32, 4)`。把水平距离增至 32.01 格后，`RadarModel.blip` 返回 `null`。 |

输入回归见 [ClickGuiInputTest](../modules/aac-game/src/test/java/dev/aac/game/ClickGuiInputTest.java)，布局回归见 [HudEditorStateTest](../modules/aac-core/src/test/java/dev/aac/core/ui/HudEditorStateTest.java) 和 [OverlayRendererTest](../modules/aac-game/src/test/java/dev/aac/game/OverlayRendererTest.java)。
