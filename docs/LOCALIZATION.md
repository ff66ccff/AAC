# 本地化

AAC 的本地化由 `dev.aac.core.i18n.I18n` 统一加载和查询。当前支持的语言由 `Language` 枚举定义：`EN_US` 的资源 ID 是 `en_us`，`ZH_CN` 的资源 ID 是 `zh_cn`。对应文件位于 `modules/aac-core/src/main/resources/assets/aac/lang/<lang>.json`，运行时按 `/assets/aac/lang/<lang>.json` 从类路径读取。

`en_us.json` 和 `zh_cn.json` 各有 **441 个顶层键**，键集合一致。`Modules.ids()` 列出 **99 个模块**，每个模块需要名称和说明两个键，共 **198 个必需的模块键**。检查脚本从模块源码中提取到 **136 个不同的设置 ID**，两种语言都提供了对应的 `setting.<id>` 翻译。

AimAssist 新增的两个设置键已补齐中英文翻译。

| 设置键 | 英文（`en_us`） | 简体中文（`zh_cn`） |
| --- | --- | --- |
| `setting.switch_margin` | Switch Margin | 切换余量 |
| `setting.sticky_ticks` | Sticky Ticks | 粘性帧数 |

## 翻译键约定

键使用带点号的稳定标识；键名表达用途，翻译文本放在 JSON 字符串值中。现有资源主要按以下前缀组织：

| 前缀 | 用途 | 例子 |
| --- | --- | --- |
| `app.*` | 客户端标题、版本等应用文案 | `app.title`、`app.version` |
| `category.*` | ClickGUI 分类名称 | `category.combat`、`category.hud` |
| `module.<id>.name` / `module.<id>.desc` | 模块显示名称与说明；`<id>` 使用模块 ID | `module.aim_assist.name`、`module.aim_assist.desc` |
| `setting.<id>` | 设置标签 | `setting.enabled`、`setting.keybind` |
| `hud.*` | HUD、ClickGUI 的通用提示和状态文案 | `hud.no_modules`、`hud.gui_hint` |

新增键沿用现有前缀和模块 ID，避免同一用途出现多套命名。资源文件中的格式占位符按 `{0}`、`{1}` 等编号书写；调用 `tr` 时传入的参数会按编号替换。注意，`app.version` 当前文本使用 `{version}`，而 `I18n.tr` 只替换编号占位符，因此该命名占位符不会由此 API 替换。

## 查询 API 与回退

`I18n.get()` 返回全局单例。常用方法如下：

- `tr(key, args...)`：按当前语言取文本，并替换 `{0}`、`{1}` 等占位符。也可用 `tr(language, key, args...)` 指定语言查询。
- `has(key)`：检查当前语言文件是否直接包含该键；它不把英文回退结果算作存在。
- `keyCount(language)`：返回指定语言文件中的键数，不包含回退键。
- `cycle()`：切到枚举中的下一种语言并通知监听器；到末尾后循环回第一种。
- `addListener(listener)`：注册语言变更监听器，语言变化时收到新的 `Language`。
- `setLanguage(language)`：设置当前语言；传入 `null` 时不做修改。

翻译查找顺序是：所选语言中的键、`EN_US` 中的同名键、键名本身。传给 `tr` 的键若为 `null`，结果也是 `null`。当前语言初始为 `EN_US`。

## 切换语言与档案

ClickGUI 头部显示当前语言 ID（如 `EN_US`、`ZH_CN`）；点击该按钮会调用 `I18n.get().cycle()`。核心的 `Profile` 仅保存档案名和模块状态，`RootState.saveActiveProfile()` 保存的也是这两项；当前语言不随档案持久化。重启后会回到 `EN_US`，除非运行期间另有代码调用 `setLanguage`。

## 新增语言或翻译键

1. 在 `Language` 中添加枚举值，并指定唯一的小写下划线资源 ID。
2. 在 `assets/aac/lang/` 下新增与该 ID 同名的 JSON 文件。文件应包含现有完整键集合；当前测试要求两种现有语言键集合相同，新语言也应同步所有键。
3. 为新增键在每个语言文件中提供字符串值，并按上面的前缀约定命名。添加模块文案时同时加入 `.name` 和 `.desc`。
4. 在仓库根目录运行以下命令，检查中英文资源。新增语言时，需另行核对新文件的键集合。

   ```powershell
   python tools/check_i18n.py
   ```

   脚本先比较中英文键集合，再检查英文资源是否包含所有必需的模块键和设置键。键集合不一致或缺少必需键时，脚本返回非零退出码。运行 `python tools/check_all.py` 也会执行这项检查，默认跳过 Gradle 测试。

`I18nTest` 检查中英文键集合是否一致、英文键数是否至少为 260，并覆盖回退、参数替换、监听器和语言 ID 解析。`I18nCoverageTest` 会逐一核对实际注册的模块及其设置。发现缺键时，该用例可能标记为 `SKIPPED`，发布前需确认它已通过。

## 已知限制

语言文件由 `MiniJson` 解析，它只接受一个扁平 JSON 对象，键和值都必须是字符串。不支持嵌套对象、数组、数字、布尔值或 `null` 作为翻译值；重复键和无效 JSON 会报错。解析器支持标准字符串转义（包括 Unicode 转义）。
