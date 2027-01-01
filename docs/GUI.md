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

**HUD。** 仅在 `GameApi.inGame()`、`GameApi.inWorld()` 都为真且 `currentScreen() == null` 时绘制。左上 `(4, 4)` 画高 `14` 的 `"AAC"` 水印背景和强调条；坐标与朝向显示在其下方。HUD 还绘制以下组件：

- **TextGui 模块列表：** 使用 `TextGuiModel.entries(...)` 整理启用模块，并从右上角 `y = 4` 开始按注册顺序逐行画本地化名称；每行高 `12`、纵向步长 `13`，背景宽为文字宽加 `8`。
- **PotionStatus：** 使用 `HudSource.fillPotions(...)` 填充药水模型，在左上坐标区下方开始逐行绘制药水名称、等级和剩余时间。
- **ArmorStatus：** 使用 `HudSource.fillArmor(...)` 填充盔甲模型，在右上区域逐行绘制装备信息和耐久。
- **TargetInfo：** 仅当 `HudSource.hasTarget()` 表示准星下有生物目标时，在顶部居中绘制目标名称、生命值及目标统计行；没有准星目标时不绘制。
- **Keystrokes：** 在左下绘制 `W/A/S/D`、空格、`LMB` 和 `RMB` 方块；左右键行还显示最近一秒的点击数。

ClickGUI 打开时，符合条件的 HUD 先画，ClickGUI 后画。`CbBridge` 没有 `HudSource`，所以 CB 上盔甲、药水和准星目标组件没有桥接数据；TextGui 与 Keystrokes 仍由 OverlayRenderer 自己采样和绘制。

### 只读设置

ClickGUI 对[设置审计](SETTINGS_AUDIT.md)中未接入、未知或当前客户端不支持的设置显示灰色名称和中英文原因。此类行没有编辑或右键重置入口，切换客户端时仍保留档案值。没有副手槽时，Auto Totem 模块行只允许展开收起，隐藏绑定控件。面板滚动与其他设置的操作保持原样。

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

- 游戏内尚无 HUD 拖拽编辑。`hudEditor` 是模型状态，拖拽和吸附只在网页设计稿提供。
- `hudEditor` 仍只是模型状态，游戏内没有 HUD 拖拽编辑；拖拽和吸附只在网页设计稿提供。
- CheatBreaker（CB）没有实现 `HudSource`，因此盔甲、药水和准星目标组件缺少桥接数据；已有的 tick/render hook 实测不代表这些数据已可用。
- 搜索框只接受 `OverlayRenderer` 中的有限键码映射（字母、数字、空格和连字符），没有通用文本输入或鼠标滚轮滚动。模块与设置列从列表开头画到窗口边界，不使用 `ClickGuiState` 的滚动偏移。

## 8. 游戏内 HUD 编辑器

> 第 7 节中关于游戏内尚无 HUD 拖拽编辑的两条说明已过时。当前版本支持拖动和重置，网页设计稿中的吸附功能尚未接入游戏。

在 ClickGUI 头部左键点击搜索框与档案按钮之间的 **HUD** 按钮，进入编辑模式。`drawHudEditor` 清空命中表，调用 `drawHudInternal(w, h, true)` 重绘 HUD，并在屏幕底部居中叠加提示 `HUD editor: drag widgets  |  RMB reset  |  <当前菜单键> close`（默认显示 `~ close`）。

- **左键拖动。** `widgetOutline` 给控件画 1 像素宽的强调色外框，并登记 `HIT_HUD` 命中区。按住左键拖动框内的控件，鼠标与控件左上角的偏移保持不变。多个控件重叠时，优先选中最后登记的控件。松开左键时，`handleHudEditorMouse` 结束拖动并调用 `saveLayout()`。
- **右键重置。** 在编辑器任意位置按下右键，立即取消拖动、清除所有控件的自定义位置并保存空布局 `{}`。
- **退出。** 按当前菜单键（默认 `~`）或 `Esc` 关闭 ClickGUI，同时退出编辑模式。

布局默认保存在 `~/.aac/hud.json`。设置 `-Daac.home=...` 后，文件位于指定目录下。文件使用 UTF-8，结构为 `{"id":{"x":int,"y":int}}`，只记录自定义的左上角坐标，例如 `{"watermark":{"x":12,"y":34}}`。首次执行 `drawHudInternal` 时，`loadLayout()` 尝试读取一次。缺少数值型 `x` 或 `y` 的条目会跳过，未保存位置的控件由 `posOr` 取默认值。

拖动时，`HudEditorState.place` 按拖动开始时的命中区宽高 `widgetW`、`widgetH` 和屏幕宽高 `w`、`h` 分别限制两轴坐标：

- `x ∈ [0, max(0, w - max(8, widgetW))]`
- `y ∈ [0, max(0, h - max(8, widgetH))]`

每轴至少预留 8 像素。控件在某一轴上比屏幕大时，该轴坐标固定为 0。例如 `HudEditorStateTest` 中，在 `400 × 240` 的屏幕上把 `40 × 20` 的控件放到 `(390, 230)`，实际位置为 `(360, 220)`。加载布局时直接将数值转为整数，屏幕尺寸变化时也不会自动重新限幅。

## 9. HUD 控件与默认位置

`HudEditorState` 定义了 8 个控件 ID。下表列出 `drawHudInternal` 及其绘制方法使用的默认左上角坐标，单位为逻辑像素。只有当前已登记命中区的控件才能拖动。

| 控件 | ID | 默认位置 | 显示与编辑条件 |
| --- | --- | --- | --- |
| 水印 | `watermark` | 左上 `(4, 4)` | 显示 `AAC`，宽为文字宽加 16，高为 14。 |
| 坐标与朝向 | `coords` | 左上 `(4, 20)` | 仅当游戏接口可用且 `inWorld()` 为真时绘制。 |
| 药水效果 | `potions` | 左上 `(4, 36)` | 逐行显示药水效果和剩余时间。 |
| 盔甲状态 | `armor` | 右上 `(w - armorMaxW, 20)` | `armorMaxW` 为最宽装备行的文字宽加 8。 |
| 启用模块列表 | `arraylist` | 右上 `(w - listMaxW, 4)` | `listMaxW` 为最宽模块名的文字宽加 12，各行右对齐。 |
| 目标信息 | `target_info` | 顶部居中 `((w - boxW) / 2, 4)` | `boxW` 为最宽文字行的宽度加 14。需要 `HudSource`，普通模式下须有目标，编辑模式下无目标时显示 `No target`。 |
| 按键与点击数 | `keystrokes` | 左下 `(4, h - 80)` | 编辑命中区为 `56 × 74`。 |
| 雷达 | `radar` | 右下 `(w - 68, h - 68)` | 面板为 `64 × 64`，距右边和下边各 4 像素。 |

药水、盔甲和模块列表每行高 12 像素，纵向步长为 13 像素。编辑时，命中区宽度至少为 40，高度为 `max(12, 行数 × 13)`。空列表的内容宽度为 0，因此空的盔甲或模块列表在默认位置的命中区从 `x = w` 开始，向屏幕右侧延伸。

## 10. ESP 与 Tracers 渲染

`drawEsp(w, h)` 需要有效的 `HudSource`、正的屏幕宽高和已启用的 `tracers` 模块。它从 `source.espTargets()` 读取候选目标，按以下步骤绘制：

1. `CameraMath.viewMatrix` 用相机眼位、偏航角和俯仰角构造视图矩阵。`CameraMath.perspective` 用视场角、宽高比 `w / h`、近裁剪面 `0.05` 和远裁剪面 `1000` 构造投影矩阵。
2. `shouldDraw(t.distance, t.player, true)` 默认仅接受距离在 `(0, 64]` 格内的玩家。距离上限和仅玩家选项可配置。此处视线参数固定为 `true`，未检查遮挡。
3. `EspModel.projectBox` 根据目标脚底中心、宽度和高度构造包围盒，将可见角点投影为屏幕矩形。跳过无效矩形，用四条线描边，再从屏幕底边中点 `(w / 2, h)` 向矩形中心画一条 tracer 线。
4. 边框和连线共用模块颜色。`EspModel.colorForDistance(t.distance, base, base & 0x00FFFFFF, 64.0)` 的远近两色只有透明度不同，绘制前又恢复了 `base` 的透明度，因此最终颜色不随距离变化。
5. 名字非空时，在矩形顶边上方 10 像素处居中显示名字。血量大于 0 时追加空格、`HudFormats.formatHealth` 格式化的一位小数和 `hp`，例如 `Alex 17.5hp`。

## 11. Radar 雷达

`drawRadar` 先绘制半透明底板、1 像素边框和中心的 `2 × 2` 自身标记，再独立读取 `source.espTargets()`，无需开启 Tracers。没有数据源或目标时仍保留面板和自身标记。

- **范围与方向。** `RadarModel.blip` 以相机眼位为原点，用目标的水平偏移计算 `d = sqrt(dx² + dz²)`。半径为 **32 格**，包含边界，高度差不计入距离。相对角度为 `degrees(atan2(dx, dz)) - cameraYaw`，归一化到 `(-180°, 180°]`。
- **落点与颜色。** `RadarModel.blipPosition` 将 `d / 32` 映射到半径为 `64 / 2 - 4 = 28` 像素的圆内。相对角度为 0° 时，目标点沿中心向上排列。每个目标画成 `3 × 3` 的方点，玩家用 `C_ON`，其他目标用 `C_MUTED`。

## 12. HUD 边界情况与回归检查

| 检查场景 | 预期结果 |
| --- | --- |
| 在宽 400 像素的屏幕上把 `keystrokes` 拖到最右侧 | `place` 按 56 像素宽的命中区限幅，左上角最多移到 `x = 344`。右键方块从相对偏移 56 开始，宽 32，整个方块会落在屏幕外。要保留完整方块，需让 `x ≤ 312`。 |
| 用 `400 × 240` 的视口、70° 视场角、眼位 `(0, 1.62, 0)` 和均为 0° 的偏航角、俯仰角投影宽 0.6、高 1.8 的目标 | 脚底中心在 `(0, 0, -5)` 时投影无效，在 `(100, 0, 5)` 时矩形虽完全在屏外，`projectBox` 仍返回 `valid = true`。第 10 节的“可见”指通过 `RenderMath.project` 的深度检查，该方法未按视口边界裁剪。 |
| 雷达中心为 `(32, 32)`，偏航角为 0°，目标相对眼位的偏移为 `(0, 100, 32)` | 目标点落在 `(32, 4)`。把水平距离增至 32.01 格后，`RadarModel.blip` 返回 `null`。 |

第 5 节将 `C_ACCENT_DIM` 标为未使用的说明已过时。当前渲染器用它绘制雷达边框和药水行左侧的色条。

## HUD 编辑器与渲染行为补充

源码核对补充：`HudEditorState` 定义的是 **8 个**可布局 ID（`watermark`、`coords`、`potions`、`armor`、`arraylist`、`target_info`、`keystrokes`、`radar`）。ClickGUI 头部 HUD 按钮进入编辑模式；`drawHudEditor` 清空命中表、按编辑模式重绘 HUD，并在底部显示拖动、右键重置和当前菜单键（默认 `~`）关闭提示。左键按下只会从已登记的控件命中区开始拖动；松开左键结束拖动并保存。右键按下不要求命中控件，会重置所有自定义坐标并保存空对象。布局文件为 UTF-8 的 `~/.aac/hud.json`（`AacPaths.home()` 下的 `hud.json`），每项形如 `{"id":{"x":int,"y":int}}`。拖动时 `HudEditorState.place` 将坐标限制到 `x ∈ [0, max(0, w - max(8, widgetW))]`、`y ∈ [0, max(0, h - max(8, widgetH))]`；控件大于屏幕时该轴归零。读取时数值会转为整数，但不会按当前屏幕尺寸重新 clamp。

默认坐标以控件绘制区域左上角为准：`watermark` `(4,4)`，`coords` `(4,20)`，`potions` `(4,36)`，`armor` `(w-armorMaxW,20)`，`arraylist` `(w-listMaxW,4)`，`target_info` `((w-boxW)/2,4)`，`keystrokes` `(4,h-80)`，`radar` `(w-68,h-68)`。列表宽度来自实际文本宽度计算；目标框宽度是最宽行宽度加 14。编辑模式中的空药水、盔甲和模块列表仍有至少 40 像素宽、至少 12 像素高的命中框。目标信息在无准星目标时只于编辑模式显示；但若 `HudSource` 本身为空，目标信息方法会直接返回。

`drawEsp` 仅在存在 `HudSource`、屏幕宽高为正、`tracers` 模块存在且启用时继续。视图矩阵由眼位、相机 yaw/pitch 生成；透视矩阵使用数据源 FOV、宽高比、近面 `0.05`、远面 `1000`。候选目标通过 `EspTracersModule.shouldDraw(distance, player, true)` 过滤：距离必须大于 0 且不超过设置值（默认 64 格，可设 8–256，步长 4）；`players_only` 默认开启；传入的 `true` 被当作视线检查通过，因此即使 `through_walls` 默认关闭，此调用也不会基于遮挡过滤目标。`EspModel.projectBox` 投影目标包围盒，矩形无效则跳过；有效时绘制矩形四边及从屏幕底边中心到框中心的 tracer 线。颜色调用 `colorForDistance(distance, base, base & 0x00FFFFFF, 64.0)` 后，会把结果 alpha 替换回 `base` 的 alpha；near/far 两色 RGB 相同，所以最终绘制颜色仍等于 `base`。目标名称非空时绘制居中标签；生命值大于 0 时追加一位小数的血量和 `hp`。

`drawRadar` 固定绘制 `64 × 64` 面板、边框和中心自身标记；数据源为空时在此返回，因此面板仍在但不取目标。数据源存在时读取 `espTargets()`，`RadarModel.blip` 以眼位和目标的水平 `dx/dz` 计算距离，范围含 32 格边界且忽略高度；角度为 `degrees(atan2(dx,dz)) - yaw` 并归一化到 `(-180°,180°]`。`blipPosition` 将归一化距离限制在 `[0,1]`，再映射到半径 28 像素的圆内，朝向前方（相对角度 0°）落在中心上方。目标点为 `3 × 3` 像素，玩家和非玩家分别使用 `C_ON` 与 `C_MUTED`；雷达不依赖 Tracers 模块启用状态。
