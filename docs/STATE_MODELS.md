# 状态模型与持久化

切换档案时，`ModuleManager` 会重新应用模块开关、快捷键和设置。ClickGUI 面板和 HUD 控件各有自己的布局文件，切换档案时位置保持不变。

下表的路径相对于 [AacPaths.home()](../modules/aac-core/src/main/java/dev/aac/core/AacPaths.java)，默认在 `~/.aac`，可用系统属性 `aac.home` 覆盖。三个文件都使用 UTF-8 JSON。用户目录与预设说明见[配置与档案](CONFIGURATION.md)。

| 文件与字段 | 写出 → 读回 | 传入空对象 `{}` 的效果 |
| --- | --- | --- |
| `config.json` 的 `clickGuiLayout` | `ClickGuiState.layoutToMap()` → `loadLayout()` | 保留现有面板和工具栏位置 |
| `hud.json` 的根对象 | `HudEditorState.toMap()` → `load()` | 清空自定义位置并结束拖动 |
| `profiles/<名称>.json` 的 `moduleState` | `ModuleManager.saveState()` → `loadState()` | 关闭所有已注册模块，解除绑定并恢复设置默认值 |

## ClickGuiState 与面板布局

[ClickGuiState.java](../modules/aac-core/src/main/java/dev/aac/core/ui/ClickGuiState.java) 把选择、输入、滚动和布局放在同一个实例中。只有坐标进入 `layoutToMap()`。

| 字段 | 初值与变化 |
| --- | --- |
| `open`、`hudEditor`、`profileMenuOpen` | 初始均为 `false`。`toggleOpen()` 通过 `setOpen()` 切换界面。`setProfileMenuOpen(false)` 会清零 `scrollProfiles`。 |
| `selectedCategory`、`selectedModuleId`、`search` | 初始为 `Category.COMBAT`、`null`、空串。`selectCategory()` 换分类时清除模块选择并重置 `scrollModules` 和 `scrollSettings`。`selectModule()` 选中新模块时清零设置滚动。 |
| `scrollModules`、`scrollSettings`、`scrollProfiles`、`columnOffsets` | 初始均为 0。滚动范围为 0 到调用方提供的非负上限。`setSearch()` 清零模块和各列滚动。 |
| `menuKeyListening`、`listeningSettingId`、`textEditingId`、`textEditingBuffer` | 初始为 `false`、`null`、`null`、空串。`beginTextEdit()` 从设置读取文本，`endTextEdit()` 清空编辑目标和缓冲区。 |
| `categoryOpen`、`panelOrder` | 各分类初始展开，按枚举顺序从后向前绘制。`bringToFront()` 将目标放在末尾，`panelOrder()` 返回副本。 |
| `panelX`、`panelY`、`toolbarX`、`toolbarY` | 分类序号 `i` 从 0 开始，面板初始位置为 `(12 + 134 × i, 44)`，工具栏为 `(12, 6)`。 |

每次调用 `setOpen()` 都会结束按键监听和文本编辑，关闭档案菜单。`setOpen(false)` 还会退出 HUD 编辑、清零模块和设置滚动及各列偏移、取消面板拖动。同一实例再次打开时仍保留搜索词、选择、展开状态、位置和层叠顺序。

`visibleModules()` 在搜索词去除首尾空白后为空时按选中分类过滤，否则跨分类匹配本地化名称或 ID，忽略大小写。`visibleSettings()` 按注册顺序返回所有通过 `Setting.isVisible()` 的设置，`rowsPerPage` 不参与截取。分页用 `visibleSettingsWindow()`。

`beginPanelDrag()` 记录 `draggingPanelId`、起点 `dragStartX`、`dragStartY` 与抓取偏移 `dragOffsetX`、`dragOffsetY`。`dragPanel()` 在任一轴位移超过 2.5 个画布单位后置 `dragMoved` 并更新位置。`endPanelDrag()` 返回是否发生拖动。`cancelPanelDrag()` 保留已移动的位置，`resetPanelPositions()` 则恢复初始位置和层叠顺序，并取消拖动。

### config.json 中的布局

这段示例仅列出工具栏和两个分类。`layoutToMap()` 实际会写出 `TOOLBAR_ID`（`"toolbar"`）和 [Category.ordered()](../modules/aac-core/src/main/java/dev/aac/core/state/Category.java) 中的每个 `id()`。调用 `loadLayout()` 时传入 `clickGuiLayout` 的值。

```json
{
  "clickGuiLayout": {
    "toolbar": [12, 6],
    "render": [280.5, 44],
    "hud": [500, 300]
  }
}
```

`loadLayout()` 只更新能识别的条目。坐标数组前两项必须是转为 `float` 后仍有限的数字，多余项忽略。分类 ID 由 `Category.byId()` 忽略大小写匹配。未知分类、无效坐标或 `null` 输入都不会覆盖原位置。

画布尺寸 `CANVAS_WIDTH` × `CANVAS_HEIGHT` 为 820 × 470。`setPanelPosition()` 将坐标限制在 `[0, 696] × [0, 400]`，纵向上限扣除了 22 的标题栏高度和 `PANEL_BOTTOM_RESERVE` 预留的 48。`setToolbarPosition()` 则按工具栏尺寸将坐标限制在 `[0, 476] × [0, 444]`。

[OverlayRenderer.java](../modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java) 在首次打开时调用 `loadClickGuiLayout()`。面板移位并松开后，界面会在经过至少 600 毫秒的下一次绘制时保存。重置后下一次绘制即可保存，关闭时也会保存待写入的改动。`saveClickGuiLayout()` 更新 `clickGuiLayout`，保留能正常解析的原 JSON 对象的其他字段。

## HudEditorState 与控件布局

[HudEditorState.java](../modules/aac-core/src/main/java/dev/aac/core/ui/HudEditorState.java) 用 `positions` 保存控件 ID 到 `int[]{x, y}` 的映射。坐标是缩放后 GUI 中控件的左上角。初始映射为空，`position(id)` 返回 `null` 时由绘制方提供默认位置。`position()` 和 `snapshot()` 都复制坐标数组，后者还返回不可修改的映射。

1. `beginDrag()` 用已有位置或传入的默认位置判断是否命中控件矩形，命中后记录 `dragging`、`dragOffsetX` 和 `dragOffsetY`。
2. `drag()` 从指针坐标减去偏移并调用 `place()`。横坐标下限为 0，上限为 `max(0, screenW - max(8, widgetW))`，纵坐标按高度同理。
3. `endDrag()` 清除拖动目标。`reset()` 还会清空全部自定义位置。`OverlayRenderer` 首次绘制 HUD 时尝试加载布局，结束拖动或重置后调用 `saveLayout()`。

### hud.json 的完整示例

```json
{
  "clock": {"x": 10, "y": 12},
  "compass": {"x": 24, "y": 36}
}
```

`toMap()` 只写自定义位置。`load()` **先清空位置并结束拖动**，即使输入为 `null` 也会清空。它接受任意非 `null` 的控件 ID，要求 `x` 和 `y` 都是数字，按 `intValue()` 读入，跳过无效条目。加载时没有屏幕尺寸，也不会调用 `place()` 限制范围。

## AacModule 和 Setting 如何进入档案

[AacModule.java](../modules/aac-core/src/main/java/dev/aac/core/state/AacModule.java) 由子类提供 `id()` 和 `category()`。`ModuleManager.register()` 要求模块 ID 非空且唯一。`nameKey()` 和 `descKey()` 由 ID 派生，`equals()` 与 `hashCode()` 也只依赖 ID。

`ModuleManager` 只向已启用的模块分派事件。`tick()` 还要求 `inGame()` 和 `inWorld()` 均为真才调用 `onTick()`。进入和离开时的回调分别为 `onWorldJoin()` 和 `onWorldLeave()`。

| 字段 | 生命周期 | 在 `moduleState` 中的位置 |
| --- | --- | --- |
| `enabled` | 初始 `false`。`toggle()` 调用 `setEnabled()`。只有值变化时才先更新字段，再调用 `onEnable()` 或 `onDisable()`。 | `enabled.<模块ID>` 仅写入 `true` |
| `keybind` | 初始 `-1` 表示未绑定。`setKeybind()` 把小于 `-1` 的值改为 `-1`。 | `keybinds.<模块ID>` 仅写入已绑定的键码 |
| `showInHud` | 初始 `true`，由 `setShowInHud()` 更新。 | `saveState()` 和 `loadState()` 都不处理此字段 |
| `settings` | 初始为空。`add()` 拒绝 `null` 和模块内重复的 ID。`setting(id)` 按 ID 查找，`settings()` 按注册顺序返回只读视图。`resetSettings()` 逐项调用 `reset()`。 | `settings.<模块ID>.<设置ID>` 保存偏离默认值的设置 |

[Setting.java](../modules/aac-core/src/main/java/dev/aac/core/state/Setting.java) 的工厂方法要求 `id` 非空，并确定 `kind` 和默认值。构造器调用 `reset()`，将当前值设为默认值。`writeTo(out)` 将当前值直接写在 `id` 下。`readFrom(in)` 遇到缺失、`null` 或类型不符的值时保留当前值。

| `Setting.Kind` 与工厂 | 当前值 / 默认值字段 | 写出的 JSON 值与读取规则 |
| --- | --- | --- |
| `BOOL` · `bool()` | `bool` / `defaultBool` | 布尔值，只接受 `Boolean` |
| `NUMBER` · `number()` | `number` / `defaultNumber` | 数字。`min` 不得大于 `max`。默认值和 `setNumber()` 都经 `snap()` 限幅，正 `step` 启用步进取整，非正步长按 0 处理。 |
| `MODE` · `mode()` | `modeIndex` / `defaultMode` | 写出 `asModeName()` 的字符串。读取也接受数字索引并限制到 `modes` 范围，未知名称忽略。空列表的索引为 0，名称为空串。 |
| `KEY` · `key()` | `key` / `defaultKey` | 整数键码。数字按 `intValue()` 读取，最低为 `-1`，独立于模块的 `keybind`。 |
| `COLOR` · `color()` | `color` / `defaultColor` | 有符号 ARGB 整数。数字按 `intValue()` 读取。 |
| `TEXT` · `text()` | `text` / `defaultText` | JSON 字符串。工厂和 `setText(null)` 将空引用转为空串。 |

`visibleWhen()` 设置 `visibility` 条件，`isVisible()` 在没有条件时返回 `true`。`copy()` 复制当前值和模式数组，共用同一个条件对象。可见性只影响界面筛选，隐藏设置的非默认值仍会写入档案。

### profiles/sample.json 示例

假设已注册两个示例模块 `demo` 和 `aux`。`demo` 的六项设置都改过，`aux` 已启用且设置均为默认值。`shortcut` 是一项 `KEY` 设置，和 `keybinds.demo` 可以取不同的值。

```json
{
  "name": "sample",
  "moduleState": {
    "enabled": {"demo": true, "aux": true},
    "keybinds": {"demo": 42},
    "settings": {
      "demo": {
        "flag": true,
        "size": 1.5,
        "style": "compact",
        "shortcut": 32,
        "tint": -16711936,
        "caption": "Sample"
      },
      "aux": {}
    }
  }
}
```

[ModuleManager.java](../modules/aac-core/src/main/java/dev/aac/core/state/ModuleManager.java) 的 `saveState()` 总是返回 `enabled`、`keybinds`、`settings` 三个对象。它将每项设置的写出值与其副本 `reset()` 后的写出值比较。已启用模块即使没有改动也会留下空设置对象。未启用模块有非默认设置时同样保留这些设置。

`loadState(null)` 直接返回。对任何非 `null` 的映射，管理器按注册顺序逐个处理已知模块，忽略未知模块和设置 ID。

1. 调用 `setEnabled()`，缺失或类型错误时取 `false`。此时启停回调可能读到加载前的键码和设置。
2. 调用 `setKeybind()`，缺失或非数字时取 `-1`。
3. 调用 `resetSettings()`，再对设置对象中可用的值调用 `readFrom()`。因此，单独读取一个缺失的设置会保留当前值，加载整份档案时缺失的设置会回到默认值。

## Profile 和 ProfileStore 的读写边界

[Profile.java](../modules/aac-core/src/main/java/dev/aac/core/state/Profile.java) 保存 `name` 和 `moduleState`，分别通过 `name()` 和 `state()` 读取。构造器拒绝 `null` 名称，将 `null` 状态视为空对象。构造器和 `state()` 都通过 `Json.stringify()` 与 `Json.parse()` 深拷贝数据。修改输入或返回的嵌套集合不会改变档案。`copy(newName)` 创建独立快照。

[ProfileStore.java](../modules/aac-core/src/main/java/dev/aac/core/state/ProfileStore.java) 接收非 `null` 的 `directory`。`fileFor()` 拒绝 `null` 名称，其他名称经 `sanitizeName()` 处理后加 `.json` 后缀。`sanitizeName()` 仅保留 ASCII 字母、数字、下划线、连字符和空格，收集满 32 个字符即停止，随后去掉首尾空格。直接传入 `null` 或处理后为空时返回 `default`。文件内的 `name` 保留传入档案的原名，例如 `a/b` 和 `ab` 会写到同一个 `ab.json`，后一次保存会覆盖前一次。

| 操作 | 行为与失败处理 |
| --- | --- |
| `save(p)` | 按需创建目录，将 `name` 和 `moduleState` 格式化写入同目录临时文件，以 `REPLACE_EXISTING` 移动到目标，最后清理临时文件。代码没有请求 `ATOMIC_MOVE`。 |
| `list()`、`delete(name)` | 只列出以 `.json` 结尾的普通文件，去掉后缀后排序并返回只读列表，目录不存在时为空。删除成功返回 `true`，文件不存在或出现 I/O 异常时返回 `false`。 |
| `load(name)` | 文件不存在时抛出 `IllegalArgumentException`。优先使用文件内的字符串 `name`，否则用请求名。`moduleState` 缺失或不是对象时按 `{}` 处理。 |
| `loadOrDefault(name)` | 捕获 `IOException` 或 `IllegalArgumentException` 后返回空快照，沿用请求名，`null` 名称改用 `default`。该方法本身不会写文件。 |
| `export(p)`、`importFrom(code)` | 导出同一结构的紧凑 UTF-8 JSON，再做 Base64 编码。导入用 MIME 解码器，要求 `name` 为非空字符串。导入仅返回 `Profile`，由调用方决定是否保存或应用。 |

### 启动、保存与切换

- [RootState.start()](../modules/aac-core/src/main/java/dev/aac/core/RootState.java) 初始化档案仓库，`activeProfile` 初始为 `default`。当前档案不存在时尝试以空 `moduleState` 创建，再通过 `loadOrDefault()` 和 `modules.loadState(p.state())` 应用。
- `saveActiveProfile()` 将 `modules.saveState()` 包装成 `Profile` 并保存。`createProfile(name)` 先规范化名称并拒绝重名，再尝试保存当前档案，按当前模块状态创建新档案，写入成功后切换。
- `RootState.switchProfile(name)` 直接加载并应用目标档案，再更新 `activeProfile`。界面的 `OverlayRenderer.switchProfile()` 会先保存当前档案，选中同名档案时只保存。直接调用底层切换方法时，调用方应自行决定是否先保存。加载失败回退到空快照时，`loadState()` 会关闭模块、解除绑定并重置设置。

## 回归测试

在仓库根目录执行 `.\gradlew.bat --no-daemon --offline :aac-core:test` 可运行以下测试。

- 布局与交互见 [ClickGuiStateTest](../modules/aac-core/src/test/java/dev/aac/core/ui/ClickGuiStateTest.java) 和 [HudEditorStateTest](../modules/aac-core/src/test/java/dev/aac/core/ui/HudEditorStateTest.java)。
- 启停、值转换与状态恢复见 [AacModuleTest](../modules/aac-core/src/test/java/dev/aac/core/state/AacModuleTest.java)、[SettingTest](../modules/aac-core/src/test/java/dev/aac/core/state/SettingTest.java) 和 [ModuleManagerTest](../modules/aac-core/src/test/java/dev/aac/core/state/ModuleManagerTest.java)。
- 快照隔离、文件读写与导入导出见 [ProfileTest](../modules/aac-core/src/test/java/dev/aac/core/state/ProfileTest.java) 和 [ProfileStoreTest](../modules/aac-core/src/test/java/dev/aac/core/state/ProfileStoreTest.java)。
