# AAC 升级指南

**本次升级无需修改配置。** 旧档案、按键绑定和 HUD 布局可以继续使用。升级前请退出游戏，备份旧版 `aac-agent.jar` 和 AAC 数据目录。

## 升级步骤

1. 确认数据目录。默认位置是用户主目录下的 `.aac`，Windows 通常为 `%USERPROFILE%\.aac`。如果原来指定了 `-Daac.home=<目录>`，请沿用原路径。参数为空或只有空格时使用默认目录。更换路径不会自动迁移文件。
2. 将启动参数或热 attach 命令指向新版 `aac-agent.jar`，检查启动脚本和自定义 classpath，移除对旧版 JAR 的重复引用。
3. 如果使用 Lunar Genesis，先备份并清理 `multiver\cache` 下对应客户端版本的旧缓存。旧的 `bake.zip` 可能包含旧版 AAC 类，导致启动时加载旧代码或出现链接错误。
4. 重新启动游戏，按原来的方式加载 agent。只看本次运行新增的日志。在 `logs/agent.log` 中核对启动方式，在 `logs/aac.log` 中核对 `root started`、桥接和 overlay 初始化记录。再比较游戏标准输出中连续几条 `[AAC]` 统计，确认 `ticks` 持续增长。

## 旧档案和按键

当前 `Modules.ids()` 列出 **99 个唯一模块 ID**。[英文](../modules/aac-core/src/main/resources/assets/aac/lang/en_us.json)和[简体中文](../modules/aac-core/src/main/resources/assets/aac/lang/zh_cn.json)语言文件各有 **740 个顶层翻译键**，两份文件的键名集合一致。

`profiles/<name>.json` 仍使用 `name` 和 `moduleState`。加载旧档案时，AAC 忽略未知的模块和设置 ID，按下表处理缺失项。

| `moduleState` 字段 | 旧档案中没有对应条目时 |
| --- | --- |
| `enabled` | 模块保持关闭。 |
| `keybinds` | 模块未绑定按键，等同于键码 `-1`。 |
| `settings` | 使用模块的默认设置。 |

切换档案前或关闭 ClickGUI 时，AAC 会保存当前档案。保存时会省略未绑定的按键和默认设置，已启用模块的设置对象可能是 `{}`。要保留自己的修改，复制仓库预设前请先检查是否有同名档案。详见[配置与档案](CONFIGURATION.md)和[按键指南](KEYBINDS.md)。

## HUD 布局

`hud.json` 仍按控件 ID 保存整数坐标，例如 `{"watermark":{"x":12,"y":8}}`。以下 **13 个可拖动控件**按 `HudWidgetRegistry.ids()` 的注册顺序排列。

| 控件 | 写入 `hud.json` 的 ID |
| --- | --- |
| 原有控件 | `watermark`、`coords`、`potions`、`armor`、`arraylist`、`target_info`、`radar`、`keystrokes` |
| 新增控件 | `clock`、`compass`、`reach_display`、`duel_info`、`friends` |

已有的有效坐标会保留，无需手动补齐新增控件。若某项缺少 `x` 或 `y`，或任一坐标不是数字，AAC 会跳过该项。没有有效坐标的控件使用默认位置，未知 ID 对应的控件不会显示。

按 ~（默认菜单键）打开 ClickGUI，点击 `HUD` 即可预览所有控件。游戏中还需启用对应模块，有些控件需要游戏数据才会显示。拖动后松开左键即可保存位置。**右键会重置全部控件并立即保存**，请勿用它重置单个控件。详见 [HUD 控件与布局](HUD_WIDGETS.md)。

## CheatBreaker 兼容性

根据 [2026-12-29 的验证记录](VERIFICATION_LOG.md)，CheatBreaker（CB）1.8.9 构建 2026.11.0 通过了热 attach 测试。agent 重新转换了 2 个已加载的类，核心、桥接和 overlay 均完成初始化。三次采样中，`ticks` 从 92 增至 289，`renders` 从 435 增至 1335，`overlays` 始终为 0。CB 使用 `clientRender` 回调，单看 `overlays=0` 无法判断 HUD 是否正常。

当晚更新属性键和背包逻辑后，新版 JAR 仅复测了冷启动（`premain`），结果通过。两次测试均未进入世界，无法凭回调计数确认实际绘制效果。

- **画面与目标信息**　CB 已能读取盔甲和药水数据。HUD、ClickGUI 和世界 3D 绘制效果，以及准星目标信息，仍需进入游戏世界验证。
- **聊天**　聊天发送入口与 CB `chat()`/`sendChat()` 已接入，CB 已接入 `packetSend`、`packetCancel`、`packetReceive`、`chatReceive`；尚未在游戏聊天栏验证本地命令完整流程与实际显示。
- **背包**　`auto_armor` 和 `armor_switch` 只处理玩家自己的物品栏，且依赖相关字段和方法成功绑定。每次检查最多执行一次 Shift + 左键单击。`refill` 尚未实现自动补货。

### CB 更新后的诊断

需要诊断时，可在游戏 JVM 启动参数中临时加入 `-Daac.cbprobe=true`。桥接安装时和初始化后各探测一次，首次能取得玩家对象的 tick 再探测一次。请在 `logs/aac.log` 查看结果，诊断后移除该参数。

CB 构建更新后，混淆类名可能变化。维护者可参照 [CB 更新指南](CB_UPDATE_GUIDE.md) 和 [CB 实测记录](CB_FINDINGS.md)，用新构建的 patch 重建结构表，再复核类名和方法映射。

```powershell
python tools/cb_build_table.py --patch "<CheatBreaker 1.8.9 patch 文件路径>" --out "mapping/1.8.9"
```

## 开发者注意事项

### 属性键去明文

当前版本将 hook 分发逻辑内联到目标方法中，通过 JDK 的 `BiConsumer` 调用运行时。游戏类加载器无需加载 AAC 的 `Hooks` 类，热重转换也无需向目标类新增字段或方法。

本次[更新](CHANGELOG.md)改变了 `BytecodePatcher`、`Hooks`、`GameRuntime` 和 `CoreBridge` 构造内部分发键的方式。`aac.runtime` 等键在运行时的名称和用途保持不变。依赖源码或 JAR 中完整字符串常量的测试可能失效，维护者应核对运行时分发结果。用户无需调整 JVM 参数、档案或 `hud.json`。

### 仓库校验

在仓库根目录运行 `python tools/check_all.py`。脚本会检查 Python 语法、运行工具回归测试，再核对预设、本地化、相对链接、文档数字和 Java 源码一致性。默认跳过 Gradle 测试，需要运行 `:aac-core:test` 时使用 `python tools/check_all.py --run-gradle`。该选项与 `--skip-gradle` 互斥。

| 单独运行的命令 | 检查内容 |
| --- | --- |
| `python tools/test_tools.py` | 校验工具的回归测试。 |
| `python tools/verify_profiles.py` | 仓库 `config/profiles/` 下预设的 JSON 结构、模块和设置 ID、设置值及键码。不会检查用户目录中的档案。 |
| `python tools/check_i18n.py` | 中英文键名集合及必需的模块和设置翻译键。 |
| `python tools/check_docs.py` | 对照 `Modules.ids()` 和 `en_us.json` 检查文档数字，默认跳过更新日志和验证记录。 |
| `python tools/check_links.py` | README 和 `docs/*.md` 中的相对链接与图片路径。 |
| `python tools/scan_detection.py --json` | 输出 agent JAR 的静态扫描报告。 |

如果已有 `modules/aac-agent/build/libs/aac-agent.jar`，汇总脚本还会运行扫描和 `verify_agent_jar.py`。扫描成功时显示 `PASS-INFO`，报告有命中也不会因此判失败。缺少 JAR 时，汇总脚本将这两项标为 `SKIP`。详见[工具说明](../tools/README.md)。

## 回滚

退出游戏，将启动参数或热 attach 命令改回备份的旧版 JAR，并沿用原数据目录。如果新版已保存过档案或布局，需要恢复升级前的状态时，从备份中还原相应的 `profiles/<name>.json` 或 `hud.json`。使用 Lunar Genesis 时，请同时检查对应版本的缓存，必要时恢复升级前的缓存副本。
