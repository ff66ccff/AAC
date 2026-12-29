# AAC GUI 与 HUD（Minecraft 1.8.9）

AAC 的界面分三层：

1. **纯逻辑模型。** `ClickGuiState` 管理分类、搜索、选择与滚动状态；`aac-core` 下的 HUD 模型负责格式化或整理显示数据。它们不依赖游戏窗口和 OpenGL，可独立单测。
2. **1.8.9 OpenGL 渲染层。** `GuiIngame#renderGameOverlay(float)` 和 `GuiScreen#drawScreen(int, int, float)` 两个 hook 都走 `Hooks.guiRender`，经 `GameRuntime` 和 `CoreBridge` 转交给 `OverlayRenderer`。渲染器轮询 LWJGL 输入，用 GL11 和游戏字体绘制。
3. **静态设计稿。** [ClickGUI](../web/clickgui.html) 有顶部档案、搜索、语言切换，以及分类、模块和设置三列；[HUD 编辑器](../web/hud-editor.html) 演示组件拖拽与吸附。两页可离线浏览，使用预览数据，不与游戏共享状态。操作见 [web/README.md](../web/README.md)。游戏内 ClickGUI 的头部也绘制搜索框、语言按钮和档案按钮，设置区右上角另有模块按键绑定按钮。

## 2. ClickGuiState 状态机

| 字段 | 初始值 | 用途 |
| --- | --- | --- |
| `selectedCategory` | `Category.COMBAT` | 当前分类 |
| `search` | `""` | 原始搜索文本 |
| `selectedModuleId` | `null` | 当前设置面板对应的模块 ID |
| `open`、`hudEditor` | `false` | ClickGUI 开关、HUD 编辑状态 |
| `scrollModules`、`scrollSettings` | `0` | 模块列、设置列的滚动偏移 |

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

分类顺序为 `COMBAT → MOVEMENT → RENDER → WORLD → INVENTORY → HUD`。分类轮转与已有有效选择时的模块轮转都用 `((idx + delta) % n + n) % n` 计算新索引，其中 `n` 是相应列表长度。例如从 `HUD` 按 `+1` 回到 `COMBAT`，从 `COMBAT` 按 `-1` 回到 `HUD`。轮转索引与滚动偏移均用 `int` 相加，极端的 `delta` 可能溢出，不能保证按数学上的取模或限幅结果移动。

过滤模块时，先把查询 `trim()` 并用 `Locale.ROOT` 转小写。查询为空时只看当前分类；否则忽略分类，用子串匹配模块的本地化名称 `I18n.get().tr(m.nameKey())` 或模块 ID，两者也用 `Locale.ROOT` 转小写。`I18n` 查不到当前语言的译文时先回退到 `EN_US`，再回退到翻译键本身。

`ClickGuiStateTest` 覆盖了开关清理、分类和模块轮转、跨分类搜索、滚动限幅、切模块时重置设置滚动，以及 `visibleWhen(...)` 条件变化后设置列表的变化。

## 3. OverlayRenderer 渲染布局

以下坐标与尺寸使用 `ScaledResolution` 的逻辑像素，屏幕尺寸记为 `w`、`h`。

- **窗口与标题栏：** `pw = min(500, w - 8)`，`ph = min(330, h - 8)`；左上角为 `((w - pw) / 2, (h - ph) / 2)`，按整数运算居中。先铺全屏半透明遮罩，再画窗口背景及顶部 `2` 像素强调线。标题 `"AAC"` 位于 `(x0 + 12, y0 + 10)`，后面隔 `6` 像素写 `"ClickGUI"`。底部用 `1` 像素分隔线和本地化的 `hud.gui_hint` 显示操作提示。
- **分类列：** 从 `(x0 + 6, y0 + 30)` 开始，宽 `92`，每行高 `18`、间距 `2`。分类名通过 `Category.labelKey()` 本地化；选中行画背景和左侧 `2` 像素强调条。
- **模块列：** 从 `(x0 + 6 + 92 + 8, y0 + 30)` 开始，宽 `150`，每行高 `16`、间距 `2`，仅当 `rowY + 18 < y0 + ph - 10` 时继续画行。行底色区分启用、选中和普通状态，左侧 `2` 像素色条显示启停；模块名本地化。列表为空时显示 `hud.no_modules`。悬停选中模块以查看设置，左键点击整行则切换模块启停。
- **设置列：** 起点 `setX = modX + modW + 10`，宽 `setW = x0 + pw - setX - 10`。在 `y0 + 30` 和 `y0 + 42` 写本地化的模块名称与描述；设置从 `sy = y0 + 60` 开始，仅当 `sy + 22 < y0 + ph - 16` 时继续画行。当前列表找不到选中的 ID 时回查完整模块注册表；没有选中模块时显示 `hud.select_module`。设置标签有当前语言的译文才调用 `tr`，否则直接显示设置 ID。

| 控件 | 画法 | 交互 |
| --- | --- | --- |
| `BOOL` | 左边标签，右边 `12 × 12` 色块；开启用 `C_ACCENT`，关闭用 `C_OFF`。行推进 `18`。 | 整行命中区高 `16`；左键翻转布尔值。 |
| `MODE` | 左边标签，右对齐显示 `asModeName()`；行推进 `18 + 4`。 | 整行命中区高 `16`；左键按 `(asMode() + 1) % modes.length` 轮转，模式数组为空时不改。 |
| `NUMBER` | 左边标签，右对齐显示数值；与最近整数的差小于 `0.001` 时显示整数，否则显示两位小数。在 `sy + 14` 画高 `3` 的轨道和强调色填充，填充比例限制在 `[0, 1]`；`max <= min` 时比例为 `0`。行推进 `18 + 10`。 | 滑块命中区从 `sy + 10` 开始，高 `12`。左键按下立即更新，按住持续拖动；横向位置映射到 `[min, max]`，再由 `Setting.setNumber(...)` 按设置的步长处理。 |

`KEY`、`COLOR`、`TEXT` 只绘制设置标签，不显示可操作的控件，也不注册命中区域。

**HUD。** 仅在 `GameApi.inGame()`、`GameApi.inWorld()` 都为真且 `currentScreen() == null` 时绘制。左上 `(4, 4)` 画高 `14` 的 `"AAC"` 水印背景和强调条；坐标与朝向显示在其下方。HUD 还绘制以下组件：

- **TextGui 模块列表：** 使用 `TextGuiModel.entries(...)` 整理启用模块，并从右上角 `y = 4` 开始按注册顺序逐行画本地化名称；每行高 `12`、纵向步长 `13`，背景宽为文字宽加 `8`。
- **PotionStatus：** 使用 `HudSource.fillPotions(...)` 填充药水模型，在左上坐标区下方开始逐行绘制药水名称、等级和剩余时间。
- **ArmorStatus：** 使用 `HudSource.fillArmor(...)` 填充盔甲模型，在右上区域逐行绘制装备信息和耐久。
- **TargetInfo：** 仅当 `HudSource.hasTarget()` 表示准星下有生物目标时，在顶部居中绘制目标名称、生命值及目标统计行；没有准星目标时不绘制。
- **Keystrokes：** 在左下绘制 `W/A/S/D`、空格、`LMB` 和 `RMB` 方块；左右键行还显示最近一秒的点击数。

ClickGUI 打开时，符合条件的 HUD 先画，ClickGUI 后画。`CbBridge` 没有 `HudSource`，所以 CB 上盔甲、药水和准星目标组件没有桥接数据；TextGui 与 Keystrokes 仍由 OverlayRenderer 自己采样和绘制。

## 4. 输入映射

| 输入或条件 | 行为 |
| --- | --- |
| `RSHIFT`（`54`）按下沿 | 仅在没有阻塞游戏界面时切换 ClickGUI 开关；`GuiMainMenu` 是允许切换的例外。打开时清空命中表及拖动状态，释放鼠标并让游戏失去输入焦点；关闭时尝试恢复焦点、抓回鼠标并调用 `RootState.get().saveActiveProfile()`。档案保存在关闭分支，打开时不保存。 |
| `ESC`（`1`）按下沿 | 关闭已经打开的 ClickGUI。 |
| `currentScreen() != null` | 轮询发现非 `GuiMainMenu` 的原版或其他游戏界面打开时，自动关闭 ClickGUI；主菜单不阻塞 ClickGUI。 |
| ClickGUI 头部搜索框 | 点击后进入搜索输入状态；按映射到的键追加字符，`Backspace` 删除最后一个字符，`Enter` 或 `Esc` 结束搜索输入状态。搜索文本直接写入 `ClickGuiState`，过滤模块列表；全局 `Esc` 处理还会关闭已打开的 ClickGUI。 |
| 语言按钮 | 点击后调用 `I18n.get().cycle()`，切换到下一种语言。 |
| 档案按钮 `P: <name>` | 点击后按保存档案列表的顺序切换到下一档案；先保存当前活动档案，再调用 `switchProfile(...)`。没有档案或列表为空时不切换。 |
| 设置区按键绑定按钮 | 点击后进入等待按键状态；下一次捕获到的键码写入所选模块的 `keybind`。按 `Esc` 取消等待；由于全局 `Esc` 分支先执行，当前源码中该键也会关闭已打开的 ClickGUI。 |
| 鼠标悬停 | 绘制前，若命中模块行，则选择对应模块；移开鼠标不清除选择。 |
| `LMB`（鼠标按钮 `0`） | 按下沿命中分类则切换分类并清空命中表；命中模块则切换启停；命中 `BOOL` 则翻转；命中 `MODE` 则轮转；命中 `NUMBER` 滑块则更新值并开始拖动。按住左键继续更新滑块，松开结束拖动。 |
| `RMB`（鼠标按钮 `1`） | 按下沿命中 `BOOL`、`MODE` 或 `NUMBER` 的命中区时调用 `Setting.reset()`，恢复默认值。 |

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
