# 本地化

## 切换语言与档案

打开 [ClickGUI](GUI.md)，点击工具栏中当前档案和 `HUD` 之间的 `EN` / `ZH` 按钮切换语言。清空搜索框后可以直接观察提示文字在“Search modules...” 和“搜索模块……”之间切换。输入 `clock` 后，两种语言都能通过模块 ID 找到时钟。

语言切换调用 `I18n.get().cycle()`，按 [Language](../modules/aac-core/src/main/java/dev/aac/core/i18n/Language.java) 的声明顺序循环。切换[档案](CONFIGURATION.md)不会切换语言。档案和 `config.json` 都不保存当前语言，新进程默认从 `EN_US` 开始。

## 语言资源路径

| 工具栏 | 枚举值 | 资源 ID | 源文件 |
| --- | --- | --- | --- |
| `EN` | `EN_US` | `en_us` | [en_us.json](../modules/aac-core/src/main/resources/assets/aac/lang/en_us.json) |
| `ZH` | `ZH_CN` | `zh_cn` | [zh_cn.json](../modules/aac-core/src/main/resources/assets/aac/lang/zh_cn.json) |

源码目录为 `modules/aac-core/src/main/resources/assets/aac/lang/`。[I18n](../modules/aac-core/src/main/java/dev/aac/core/i18n/I18n.java) 初始化时一次性从类路径 `/assets/aac/lang/<id>.json` 读取所有枚举语言，按 UTF-8 解码。修改源文件后，需重新构建资源并重启使用它们的进程。

`Language.byId` 去掉首尾空白，将连字符替换为下划线并忽略大小写。例如 `zh-CN` 和 `ZH_CN` 都解析为 `ZH_CN`。未知值和 `null` 回退到 `EN_US`。工具栏的缩写 `ZH` 不能直接用作资源 ID。

## 翻译键约定

`en_us.json` 和 `zh_cn.json` 各有 **740 个顶层键**，键集合一致。`Modules.ids()` 列出 **99 个模块**，名称和说明合计需要 198 个模块键。`check_i18n.py` 还从源码中提取了 435 个不同的设置 ID。

| 键 | 对应内容 | 英文 | 简体中文 |
| --- | --- | --- | --- |
| `gui.search` | 搜索框提示 | Search modules... | 搜索模块…… |
| `gui.profile.new` | 档案下拉操作 | New Profile | 新建档案 |
| `category.hud` | 分类标题 | HUD | HUD |
| `module.clock.name` | 模块名称 | Clock | 时钟 |
| `module.clock.desc` | 模块说明 | Displays the current world time. | 显示当前世界时间。 |
| `setting.keybind` | 设置标签 | Keybind | 按键绑定 |
| `hud.no_modules` | 空列表提示 | No modules | 暂无模块 |

模块使用 `module.<id>.name` 和 `module.<id>.desc`，设置使用 `setting.<id>`。翻译显示文本时保留键和 ID，多个模块使用相同设置 ID 时共用一个标签。分类标题由 `Category.labelKey()` 生成 `category.<id>`，修改 `gui.category.*` 不会改变浮窗标题。

## 查询 API 与回退

`I18n.get()` 返回全局单例。`tr(key, args...)` 先查当前语言，再查英文，都没有时返回键本身。键为 `null` 时返回 `null`。`tr(language, key, args...)` 可以指定语言查询，不改变全局选择。

```java
I18n text = I18n.get();
text.tr(Language.ZH_CN, "module.clock.name"); // "\u65f6\u949f"
text.tr(Language.EN_US, "gui.profile.new");   // "New Profile"
text.tr(Language.ZH_CN, "missing.key");       // "missing.key"
```

- `has(key)` 只检查当前语言是否直接包含该键。`keyCount(language)` 只统计该资源自身的键。
- [ClickGuiView](../ui/clickgui/src/dev/aac/game/ui/ClickGuiView.java) 直接用 `I18n.tr` 查询模块和分类名称。它的 `tr(key, fallback)` 辅助方法先检查 `has`，缺键时直接使用调用方提供的提示文字或设置 ID。因此部分标签缺译时可能显示原始 ID。
- `setLanguage(language)` 设置语言并通知 `addListener` 注册的监听器。传入 `null` 不做修改。
- [Lang](../modules/aac-core/src/main/java/dev/aac/core/i18n/Lang.java) 提供 `Lang.tr(key)` 和 `Lang.trf(key, args...)`。格式化按参数序号逐个替换 `{0}`、`{1}` 等标记，未提供参数的标记保留原样。例如 `Lang.trf("{1} / {0} / {1}", "A", 7)` 返回 `"7 / A / 7"`。`app.version` 使用具名标记 `{version}`，传入位置参数不会替换它。

## 新增语言或翻译键

1. 在两个 JSON 文件中添加相同的键，分别写入对应译文。只改文案时直接修改已有值。新增模块时补齐名称、说明和相关设置标签。
2. 语言文件使用 UTF-8，中文译文直接写在 JSON 中。Java 源文件保持 ASCII，代码中使用翻译键。[MiniJson](../modules/aac-core/src/main/java/dev/aac/core/i18n/MiniJson.java) 要求最外层为扁平对象，键和值均为字符串。保留点号作为键的一部分，避免重复键、嵌套对象、数组、数字、布尔值和 `null`。例如，英文资源里的 `"gui.search": "Search modules..."` 对应中文资源里的 `"gui.search": "搜索模块……"`。
3. 新增语言时，在 `Language` 中声明唯一资源 ID，并放入同名 JSON。同步完整键集，并检查 `ClickGuiView.languageCode()`。目前以 `zh` 开头的 ID 显示 `ZH`，其余显示 `EN`。
4. 在仓库根目录运行下列校验。新增或删除键时也要更新文档中的键数。

```powershell
python tools/check_i18n.py
python tools/check_docs.py
python tools/check_links.py
python tools/check_all.py
.\gradlew.bat --no-daemon --offline :aac-core:test
```

`check_i18n.py` 比较中英文键集合，并核对英文资源中的模块和设置必需键。新增语言需单独比较键集。`check_all.py` 默认跳过 Gradle。`I18nTest` 检查键集合、回退和参数替换，`LangFormatTest` 检查编号替换。`I18nCoverageTest` 核对注册项，部分缺键情况会导致用例跳过，需同时查看跳过数。

## 排障

| 现象 | 检查方法 |
| --- | --- |
| 出现 `Missing language resource` | 核对异常中的类路径、文件名大小写和打包后的资源。缺少整份文件会导致初始化失败，单个键的英文回退无法解决。 |
| 校验报 `missing in zh_cn` 或 `extra in zh_cn` | 逐字比较两份文件中的键，检查下划线、点号和大小写。键数相同也可能存在不同的键。 |
| 页面仍显示英文、键名或设置 ID | 先确认当前语言，再用 `has` 检查是否直接命中。核对调用点使用的键及其默认文字，最后检查是否启动了包含新资源的构建。 |
| 切换语言后搜索结果变少 | 原有查询会保留，本地化名称随语言变化。清空查询或改用稳定的模块 ID。 |
