# AAC GUI 与 HUD（Minecraft 1.8.9）

AAC 的界面分三层：

1. **纯逻辑模型。** `ClickGuiState` 管理分类、搜索、选择与滚动状态；`aac-core` 下的 HUD 模型负责格式化或整理显示数据。它们不依赖游戏窗口和 OpenGL，可独立单测。
2. **1.8.9 OpenGL 渲染层。** `GuiIngame#renderGameOverlay(float)` 和 `GuiScreen#drawScreen(int, int, float)` 两个 hook 都走 `Hooks.guiRender`，经 `GameRuntime` 和 `CoreBridge` 转交给 `OverlayRenderer`。渲染器轮询 LWJGL 输入，用 GL11 和游戏字体绘制。
3. **静态设计稿。** [ClickGUI](../web/clickgui.html) 有顶部档案、搜索、语言切换，以及分类、模块和设置三列；[HUD 编辑器](../web/hud-editor.html) 演示组件拖拽与吸附。两页可离线浏览，使用预览数据，不与游戏共享状态。操作见 [web/README.md](../web/README.md)。游戏内 ClickGUI 是 Raven XD 风格的浮窗面板（见 [CLICKGUI_STYLE.md](CLICKGUI_STYLE.md)）：顶部可拖动工具栏加六个可拖动、可折叠的分类面板，模块设置在选中行内联展开，位置写入 `config.json` 的 `clickGuiLayout`。

## 2. ClickGuiState 状态机

| 字段 | 初始值 | 用途 |
| --- | --- | --- |
| `selectedCategory` | `Category.COMBAT` | 当前分类 |
| `search` | `""` | 原始搜索文本 |
| `selectedModuleId` | `null` | 当前设置面板对应的模块 ID |
| `open`、`hudEditor` | `false` | ClickGUI 开关、HUD 编辑状态 |
| `scrollModules`、`scrollSettings` | `0` | 兼容旧接口的模块/设置滚动偏移；浮窗实际使用 `columnOffsets` 像素偏移 |
| `panelX[]`、`panelY[]` | `12 + 134*i`、`44` | 各分类面板左上角（820×470 画布坐标） |
| `toolbarX`、`toolbarY` | `12`、`6` | 可拖动工具栏左上角 |
| `draggingPanelId`、`dragMoved` | `null`、`false` | 当前拖动目标（分类 ID 或 `"toolbar"`）与是否越过 2.5 px 阈值 |

| 方法 | 行为 | 边界 |
| --- | --- | --- |
| `isOpen()` | 读取 ClickGUI 开关。 | 初始关闭。 |
| `setOpen(boolean open)`、`toggleOpen()` | 设置或翻转开关；关闭时清除 `hudEditor` 和两列滚动。 | 保留分类、搜索和模块选择。 |
| `isHudEditor()`、`setHudEditor(boolean on)` | 读取或设置 HUD 编辑状态。 | setter 不检查 GUI 是否已打开。 |
| `selectedCategory()`、`selectCategory(Category c)` | 读取或切换分类；切到不同分类时把 `selectedModuleId` 设为 `null`，两列滚动清零。 | `null` 或当前分类不改变状态。 |
| `cycleCategory(int delta)` | 按 `Category.ordered()` 循环移动，再调用 `selectCategory`。 | 支持正负步长；绕回原分类时不重置选择。 |
| `search()`、`setSearch(String q)` | 读取或设置原始查询；每次设置都把 `scrollModules` 清零。 | `null` 存为 `""`；不会清除模块选择或设置列滚动。 |
| `selectedModuleId()`、`selectModule(String moduleId)` | 读取或设置 ID；切到不同且非 `null` 的 ID 时把 `scrollSettings` 清零。 | 不校验 ID；重复选择同一 ID 或用 `null` 清除选择时不重置设置列滚动。 |
| `scrollModules()`、`scrollSettings()` | 读取对应的滚动偏移。 | 初始均为 `0`。 |
| `scrollModulesBy(int delta, int max)`、`scrollSettingsBy(int delta, int max)` | 把对应偏移加上 `delta`，再限制在 `[0, Math.max(0, max)]`。 | `max` 为负数时结果为 `0`。 |
| `visibleModules(List<AacModule> all)` | 按分类或查询过滤，保持输入顺序。 | `all == null` 时返回空列表。 |
| `visibleSettings(AacModule module, int rowsPerPage)` | 按设置注册顺序仅保留 `Setting.isVisible()` 为真的项。 | `module == null` 时返回空列表；`rowsPerPage` 当前未使用，不分页。 |
| `selectedIndex(List<AacModule> list)` | 按 ID 查找模块在给定列表中的索引。 | 列表为 `null`、无选择或未找到时返回 `-1`。 |
| `cycleModule(List<AacModule> list, int delta)` | 在给定列表中循环移动，调用 `selectModule` 并返回选中的模块。 | 列表为 `null` 或空时返回 `null`，不改变选择；当前选择不在列表中时，`delta >= 0` 选首项，`delta < 0` 选末项。 |
| `panelX/panelY(Category)`、`setPanelPosition(Category, float, float)` | 读取或设置分类面板位置，限制在画布内（头部始终可见）。 | `null` 分类忽略或返回 `0`。 |
| `toolbarX()/toolbarY()`、`setToolbarPosition(float, float)` | 读取或设置工具栏位置，限制在 `canvasWidth - 344`、`canvasHeight - 26` 内。 | 非法浮点值由调用方过滤（`loadLayout`）。 |
| `beginPanelDrag(id, px, py)`、`dragPanel(px, py)`、`endPanelDrag()`、`cancelPanelDrag()` | 开始/继续/结束/取消拖动。px/py 为画布坐标；先用抓取偏移求新位置，移动超过 2.5 px 才生效。`endPanelDrag` 返回本次是否实际移动；`setOpen(false)` 会取消拖动但保留位置。 | 未知 ID 不进入拖动；工具栏使用 `TOOLBAR_ID`（`"toolbar"`）。 |
| `resetPanelPositions()` | 把六个分类面板与工具栏恢复到默认位置并取消拖动。 | 不改变折叠/展开、搜索和模块选择状态。 |
| `layoutToMap()`、`loadLayout(Map<String,Object>)` | 导出/载入 `{"toolbar":[x,y],"combat":[x,y],...}`；载入时忽略未知键、非数值、NaN/Infinity 并强制限幅，可接受 `Json.parse` 还原后的 `Number`。 | `null` 或格式错误不抛异常。 |
| `scrollColumn(Category)`、`scrollColumnBy(Category, int delta, int max)` | 读取或累加分类面板的像素滚动（内联列表共用），限制在 `[0, max]`。 | 兼容旧接口的 `scrollModules/scrollSettings` 仍保留。 |

分类顺序为 `COMBAT → MOVEMENT → RENDER → WORLD → INVENTORY → HUD`。分类轮转与已有有效选择时的模块轮转都用 `((idx + delta) % n + n) % n` 计算新索引，其中 `n` 是相应列表长度。例如从 `HUD` 按 `+1` 回到 `COMBAT`，从 `COMBAT` 按 `-1` 回到 `HUD`。轮转索引与滚动偏移均用 `int` 相加，极端的 `delta` 可能溢出，不能保证按数学上的取模或限幅结果移动。

过滤模块时，先把查询 `trim()` 并用 `Locale.ROOT` 转小写。查询为空时只看当前分类；否则忽略分类，用子串匹配模块的本地化名称 `I18n.get().tr(m.nameKey())` 或模块 ID，两者也用 `Locale.ROOT` 转小写。`I18n` 查不到当前语言的译文时先回退到 `EN_US`，再回退到翻译键本身。

`ClickGuiStateTest` 覆盖了开关清理、分类和模块轮转、跨分类搜索、滚动限幅、切模块时重置设置滚动，以及 `visibleWhen(...)` 条件变化后设置列表的变化。

## 3. OverlayRenderer 渲染布局

以下坐标与尺寸使用 `ScaledResolution` 的逻辑像素，屏幕尺寸记为 `w`、`h`。

- **画布与缩放：** 画布为 `820 × 470`，缩放 `min(2, (w - 8) / 820, (h - 8) / 470)` 后居中；全屏先铺 `0x66050709` 遮罩。所有浮窗坐标都是画布坐标，命中区与绘制共用同一变换。
- **浮窗工具栏：** 默认 `(12, 6, 344, 26)`，可从空白/头部拖动，限制在画布内。依次包含 AAC 标志与 `AAC`、搜索框 `(x+48, y+4, 86, 18)`、档案芯片 `(x+138, 4, 74, 18)`、语言芯片 `(x+216, 4, 26, 18)`、`HUD` 芯片 `(x+246, 4, 30, 18)`、菜单键芯片 `(x+280, 4, 30, 18)` 和 `R` 复位芯片 `(x+314, 4, 14, 18)`。档案下拉在芯片下方（越界时夹回画布），最多显示 8 个排序档案并可滚动，随后是 `+ New Profile` 与 `MENU: <key>` 行。
- **分类浮窗：** 默认左上角 `(12 + 134 * 分类序号, 44)`，宽 `124`，头部高 `22`。展开时面板高 `22 + min(内容高, 470 - y - 34) + 8`，折叠后仅保留头部。头部自左向右为折叠箭头 `px+10`、分类图标 `px+20`、本地化名称 `px+35` 与右侧 `启用/总数` 计数。点击箭头区域 `px+2..px+20` 折叠/展开，右键头部同样切换；拖动头部超过 2.5 px 后面板按抓取偏移移动并夹在画布内。折叠分类会清除该分类下的模块选择。
- **层级、搜索与悬停：** 面板绘制顺序由 `ClickGuiState.panelOrder()` 决定，拖动任意面板会把它置顶（排在最后绘制并优先接收点击），复位时恢复分类默认顺序。搜索框有内容时，含匹配模块的面板会忽略折叠状态自动展开，仅显示匹配模块；清空搜索后恢复原折叠状态。指针悬停在标题栏、工具栏芯片、模块行、内联设置行或档案行时，对应底色/描边/文字会变亮（通过 `Host.hasPointer()/pointerX()/pointerY()` 可选默认方法提供）。面板位置限制保证标题栏下方始终保留 `48 px` 空间，展开的面板不会溢出画布底部。
- **模块与内联设置：** 内容从 `y+26` 开始、左右各缩进 5 px（行宽 `114`）。模块行高 `17`、间距 `2`：启用时显示绿色圆点与底色，选中时使用 `selected` 底色并加 2 px 渐变轨；有按键绑定的模块在右侧箭头前显示按键徽章。左键模块行切换启停；点击右侧 `>` 区域（`x+w-15..x+w`）仅选中/取消选中；右键模块选中。当前选中模块在行下方依次内联绘制：按键绑定行（高 `18`）、所有可见设置（注册顺序）、4 px 间隔。设置行高：布尔/模式/按键/颜色 `17`，文本 `25`，数值 `27`。滚轮在光标所在面板按 16 px 步长滚动并限制在 `ceil(内容高 - 视口高)`，右侧 1 px 强调色滑块指示进度；仅完整落在视口内的行注册命中。后绘制的面板覆盖先绘制的面板，重叠时上层优先。

| 控件 | 画法 | 交互 |
| --- | --- | --- |
| `BOOL` | 左侧标签，右侧 `18 × 9` 胶囊开关。 | 整行命中；左键翻转，右键恢复默认。 |
| `MODE` | 左侧标签，右侧 `40` 宽模式胶囊，右端小箭头。 | 整行命中；左键按 `(asMode() + 1) % modes.length` 轮转，右键恢复默认。 |
| `NUMBER` | 标签与右对齐数值，下方 `w-12` 宽 `3` px 滑轨与圆点。 | 滑轨命中区高 14；左键按下/拖动映射到 `[min, max]` 并按步长写入，松开结束；右键恢复默认。 |
| `KEY` | 标签与右侧按键胶囊，监听时显示 `Press key...`。 | 整行命中；左键进入按键监听，捕获键码；右键清除。 |
| `COLOR` | 标签、十六进制文本与右侧色块。 | 整行命中；左键在 `COLOR_PALETTE` 循环，右键恢复默认。 |
| `TEXT` | 标签与下方输入框，编辑时显示 `|` 光标。 | 整行命中；左键进入文本编辑，`Enter`/`Esc` 提交，右键恢复默认。 |

`OverlayRenderer` 通过 `config.json` 的 `clickGuiLayout` 持久化面板/工具栏位置：拖拽结束后 600 ms 防抖保存（打开期间）并在关闭菜单时立即写入，其它配置字段（如 `menuKey`）保留。复位芯片立即生效并在下一帧保存。点 `R` 以外区域的外部点击会先关闭档案下拉，不会穿透触发下层控件。

**HUD。** 游戏中需同时满足 `inGame()`、`inWorld()` 且 `currentScreen() == null`。普通 ClickGUI 覆盖在 HUD 上方；进入 HUD 编辑器后只绘制一遍可编辑的 HUD。VanillaBridge 和 CbBridge 都实现了 `HudSource`。控件数据来源及无数据行为见 [HUD 控件与布局](HUD_WIDGETS.md)。

## 4. 输入映射

| 输入或条件 | 行为 |
| --- | --- |
| 当前菜单键（默认 `~`，`41`）按下沿 | 仅在没有阻塞游戏界面、且不在搜索/按键捕获状态时切换 ClickGUI 开关；`GuiMainMenu` 是允许切换的例外。打开时清空命中表及拖动状态，释放鼠标并让游戏失去输入焦点；关闭时尝试恢复焦点、抓回鼠标并调用 `RootState.get().saveActiveProfile()`。档案保存在关闭分支，打开时不保存。 |
| `ESC`（`1`）按下沿 | 在非搜索、非按键捕获状态下关闭已经打开的 ClickGUI；搜索时结束搜索，模块绑定监听时取消监听。 |
| `currentScreen() != null` | 轮询发现非 `GuiMainMenu` 的原版或其他游戏界面打开时，自动关闭 ClickGUI；主菜单不阻塞 ClickGUI。 |
| 头部搜索框 | 点击后进入搜索输入状态；按映射到的键追加字符，`Backspace` 删除最后一个字符，`Enter` 或 `Esc` 结束搜索输入状态。搜索文本写入 `ClickGuiState`，留空显示全部分类面板，否则只显示含匹配模块的面板。 |
| 语言/档案/`HUD` 芯片 | 左键切换语言、展开档案下拉（按住下拉可滚动并切换/新建档案）或进入 HUD 编辑。档案下拉打开时点击外部只关闭下拉，不触发下层控件。 |
| 工具栏与头部拖动 | 左键按下 `HIT_DRAG`（工具栏或面板头）后以抓取偏移拖动，移动超过 2.5 px 才生效并限制在画布内；松开时写回布局。未移动的按下不改变位置。 |
| 面板折叠与复位 | 左键点击分类头部箭头区域或右键头部切换该分类的折叠/展开，折叠时清除其选中模块；工具栏 `R` 芯片把全部面板与工具栏复位到默认坐标。 |
| 模块行与内联设置 | 左键模块行切换启停并选中；点击右侧 `>` 仅选中/取消；右键模块选中。设置/按键行直接内联在下方面板中并随面板滚轮滚动。 |
| `RMB`（鼠标按钮 `1`） | 命中设置控件时恢复默认；命中模块时选中；命中面板头部时切换折叠；命中按键绑定行时清除绑定；命中工具栏菜单键芯片时恢复默认菜单键 `~`。 |
| 滚轮 | 光标所在的面板主体或档案下拉独立滚动；光标本下的 `HIT_PANEL` / `HIT_PROFILE_MENU` 消费滚轮，拖动面板时不滚动。 |

设 `dw`、`dh` 为 `Display` 像素尺寸，`sw`、`sh` 为缩放后的尺寸，`mx`、`my` 为 LWJGL 鼠标坐标。`dw <= 0` 或 `dh <= 0` 时跳过更新；否则用以下计算把鼠标坐标转成逻辑像素，其中 `y` 轴翻转为从上向下：

```java
mouseX = (int) (mx * sw / (float) dw);
mouseY = (int) (sh - my * sh / (float) dh - 1);
```

绘制 ClickGUI 时重建 `Hit` 列表；下一次输入轮询与绘制前的悬停判断使用已有的命中表。`hitAt(...)` 从列表末尾向前查找，先返回最后绘制的命中项；矩形四边均计入命中。

## 5. 渲染管线细节

`OverlayRenderer` 通过 `NameResolver` 解析运行时名称并缓存反射成员。绑定时从 hook 接收对象中寻找 `Minecraft` 字段，找不到则用 bridge 提供的实例。鼠标更新和绘制分别通过 `ctScaled.newInstance(...)` 反射构造 `ScaledResolution`，读取 `scaledWidth` 和 `scaledHeight`。

每帧用 `glPushMatrix()` 保存矩阵，启用 `GL_BLEND`，调用 `glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)`。`rect(...)` 在非正宽高时跳过，否则切到无纹理模式，把 ARGB 分量归一化后用 `glColor4f` 和 `GL_QUADS` 绘制；`text(...)` 切回纹理模式。`textMode` 用于避免重复切换 `GL_TEXTURE_2D`。绘制结束的 `finally` 中切回文字模式，禁用混合并调用 `glPopMatrix()`。

字体使用游戏的 `FontRenderer`，反射绑定的是 `drawStringWithShadow(String, float, float, int)`。`text(...)` 也有 `drawString(String, int, int, int)` 的兜底分支，但启动绑定检查要求带阴影的方法可用。`getStringWidth(String)` 用于对齐文字；字符串为空或宽度方法未绑定时宽度为 `0`，调用异常时用 `s.length() * 6` 估算。

| 常量 | ARGB | 用途 |
| --- | --- | --- |
| `C_ACCENT` | `0xFF7C8CFF` | 强调线、控件高亮和水印 |
| `C_ACCENT_DIM` | `0xFF4A56A8` | 已定义，目前未使用 |
| `C_BG` | `0xE8121620` | ClickGUI 窗口背景 |
| `C_BG_DIM` | `0x99121620` | HUD 背景 |
| `C_ROW` | `0xFF1A1F2E` | 选中行底色 |
| `C_TEXT` | `0xFFF2F4FA` | 主文字 |
| `C_MUTED` | `0xFF8A93A8` | 次要文字与提示 |
| `C_ON` | `0xFF6FCF97` | 模块启用色条 |
| `C_OFF` | `0xFF555C6E` | 模块停用色条、关闭的布尔色块 |
| `C_SEP` | `0xFF2A3145` | 分隔线、滑块轨道 |

源码直接使用的颜色还有 `0x40000000`（全屏遮罩）、`0xFF232B45`（启用模块行背景）和 `0x661A1F2E`（未启用且未选中的模块行背景）。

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

## 7. 已实测情况与限制

[仓库 README](../README.md) 记录了 Vanilla 与 Forge + OptiFine 1.8.9 的 `premain` 和热 attach 实测。查验界面时，应分别在 Vanilla（`OBF`）和 Forge（`SRG`）的 `aac.log` 中找以下字段。此次能从本机日志确认 Forge 的 `overlay ready`，未找到可核实的两客户端 HUD / ClickGUI 首绘日志，因此下表记录源码的输出格式，不填入未经核实的分辨率、坐标或计数。

| `aac.log` 消息格式 | 含义 |
| --- | --- |
| `overlay ready (mode=<mode>, receiverMc=<boolean>, drawStringWithShadow=true, scaledResolution=true)` | 反射绑定通过；`mode` 为名称解析模式，`receiverMc` 表示最终选用的 Minecraft 实例非空。 |
| `hud drawn first time on <w>x<h>` | 本渲染器首次进入 HUD 绘制；`w` 和 `h` 是缩放后的尺寸。 |
| `clickgui drawn first time on <w>x<h> at mouse <mouseX>,<mouseY>` | 本渲染器首次进入 ClickGUI 绘制；同时记录缩放后的鼠标坐标。 |

默认日志路径为 `<user.home>/.aac/logs/aac.log`；设置 `-Daac.home=...` 后从对应目录的 `logs/aac.log` 查找。另可查看游戏 stdout 的 `[AAC]` 统计行：其中 `overlays=...` 来自 `GameRuntime.summary()`，每次收到 `guiRender` 都在转交 bridge 之前加一。这个数用来判断 hook 是否到达运行时，不能当作 HUD 或 ClickGUI 实际绘制次数。

- HUD 编辑器的无头测试覆盖状态、文件和绘制指令。未完成客户端画面与输入实测，回归步骤见第 12 节。
- 搜索框只接受 `OverlayRenderer` 中的有限键码映射（字母、数字、空格和连字符），没有通用文本输入或鼠标滚轮滚动。模块与设置列从列表开头画到窗口边界，不使用 `ClickGuiState` 的滚动偏移。

## 8. 游戏内 HUD 编辑器

单击 ClickGUI 的 **HUD** 按钮。左键选中控件，右键打开设置面板。提示条在鼠标靠近底部时移到顶部，显示网格、选中数量、控件坐标、实际宽高、缩放和锁定或隐藏状态。按菜单键或 Esc 退出。退出时尚未松开的拖动也会保存。

| 操作 | 效果 |
| --- | --- |
| 左键拖动，或在空白处按住拖出矩形 | 移动控件，或框选与矩形相交的控件。Shift 单击增减选择，Shift 框选追加。拖动选中成员可整体移动，锁定成员留在原位。 |
| 单选后拖动任意角，或悬停滚轮 | 固定对角等比缩放，或每次调 5 个百分点。编辑器范围 50%–250%。 |
| G、方向键、Alt 拖动 | G 循环切换 1、4、8 像素步进。方向键逐步移动。拖动显示边缘和居中辅助线，Alt 暂停吸附与网格，仍限制在屏幕内。 |
| Tab | 循环选择，包括重叠和隐藏控件。选中后可用方向键挪开。 |
| 右键控件 | 打开设置面板。左键增加、右键减少或切换选项；Shift 单击样式项清除覆盖。单击面板外关闭，不透传。右键空白处可操作历史、网格、导入导出和全部复位。 |
| L、H | 锁定或解锁，隐藏或显示。锁定后不可移动、缩放或改样式，仍允许显式复位。隐藏只影响普通 HUD，编辑器保留淡化预览。 |
| Delete、Ctrl+Shift+Delete | 复位所选控件或全部控件，清除全局位置和样式覆盖。 |
| Ctrl+Z、Ctrl+Y 或 Ctrl+Shift+Z | 撤销或重做，包括导入和复位。一次拖动只占一笔历史。 |
| Ctrl+E、Ctrl+I | 导出到 `hud-layout.json` 或从该文件导入。导出会替换交换文件，导入失败时保留原布局。 |

面板可调整字号、缩放、阴影、背景、圆角、颜色预设、不透明度和左中右对齐。`Auto` 或“自动”表示继承。多选时以首个控件的值为基准，修改应用到未锁定成员。布局在所有 Profile 间共享，模块配置仍按各档案读取。文件、备份与恢复格式见 [HUD 布局状态与持久化](HUD_WIDGETS.md#布局状态与持久化)。

## 9. HUD 控件与默认位置

编辑器支持 14 个控件，含原有坐标和计分板。在没有世界数据或模块关闭时仍可选中每一项。实际尺寸随字体、文字行数、按键可见性和缩放变化。自动布局先安排游戏中的可见控件，再填充其余预览。详见[控件清单](HUD_WIDGETS.md#控件清单)。

## 10. ESP 与 Tracers 渲染

`drawEsp(w, h)` 需要有效的 `HudSource`、正的屏幕宽高和已启用的 `tracers` 模块。它从 `source.espTargets()` 读取候选目标，按以下步骤绘制：

1. `CameraMath.viewMatrix` 用相机眼位、偏航角和俯仰角构造视图矩阵。`CameraMath.perspective` 用视场角、宽高比 `w / h`、近裁剪面 `0.05` 和远裁剪面 `1000` 构造投影矩阵。
2. `shouldDraw(t.distance, t.player, true)` 默认仅接受距离在 `(0, 64]` 格内的玩家。距离上限和仅玩家选项可配置。此处视线参数固定为 `true`，未检查遮挡。
3. `EspModel.projectBox` 根据目标脚底中心、宽度和高度构造包围盒，将可见角点投影为屏幕矩形。跳过无效矩形，用四条线描边，再从屏幕底边中点 `(w / 2, h)` 向矩形中心画一条 tracer 线。
4. 边框和连线共用模块颜色。`EspModel.colorForDistance(t.distance, base, base & 0x00FFFFFF, 64.0)` 的远近两色只有透明度不同，绘制前又恢复了 `base` 的透明度，因此最终颜色不随距离变化。
5. 名字非空时，在矩形顶边上方 10 像素处居中显示名字。血量大于 0 时追加空格、`HudFormats.formatHealth` 格式化的一位小数和 `hp`，例如 `Alex 17.5hp`。

## 11. Radar 雷达

雷达可选择圆形或方形，默认边长 64 像素、范围 32 格。数据源为空时保留静态面板。控件缩放、目标过滤、标记与名称行为见 [HUD 控件与布局](HUD_WIDGETS.md)。

## 12. HUD 边界情况与回归检查

| 检查场景 | 预期结果 |
| --- | --- |
| 多种 GUI 缩放下把按键控件拖到右下角 | 键位区域按实际宽高限幅，调整鼠标行、空格行及字号后仍能用四角缩放。 |
| 控件带偏移，多次松手并重新拖动 | 指针相对位置稳定，无反复叠加偏移。框选后触边保持相对间距，锁定项不动。 |
| 关闭模块、隐藏控件、进入编辑器 | 游戏中隐藏，编辑器能选中；预览不启用模块。核对明暗背景、颜色、阴影和极小窗口的裁剪。 |
| 导出布局、复位、导入、切换 Profile 后重启 | 恢复全局布局，未覆盖的显示设置跟随档案。用测试目录损坏主文件，验证回退备份和坏导入提示。 |
| 用 `400 × 240` 的视口、70° 视场角、眼位 `(0, 1.62, 0)` 和均为 0° 的偏航角、俯仰角投影宽 0.6、高 1.8 的目标 | 脚底中心在 `(0, 0, -5)` 时投影无效，在 `(100, 0, 5)` 时矩形虽完全在屏外，`projectBox` 仍返回 `valid = true`。第 10 节的“可见”指通过 `RenderMath.project` 的深度检查，该方法未按视口边界裁剪。 |
| 雷达中心为 `(32, 32)`，偏航角为 0°，目标相对眼位的偏移为 `(0, 100, 32)` | 目标点落在 `(32, 4)`。把水平距离增至 32.01 格后，`RadarModel.blip` 返回 `null`。 |

以上为实机检查步骤。当前仅有模型、文件与记录绘制指令的自动化验证，尚无本轮客户端截图。
