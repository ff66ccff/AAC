# P1.4 设置审计与回归

[审计工具](../tools/audit_settings.py)通过 [JDK 编译器助手](../tools/SettingReads.java)读取生产源码。使用 PATH 上的 JDK 21 和 Python 3.10+，不需要先构建 Gradle 项目。Windows 开工先加载 E 盘缓存环境。

```powershell
. E:\DevCache\env.ps1
python tools/audit_settings.py --summary --check
python tools/audit_settings.py --pending
python tools/audit_settings.py --json
python -m unittest discover -s tools -p test_audit_settings.py
```

默认输出逐项列出模块与设置 ID、状态、声明位置、值读取位置、显隐判断和调用入口。位置相对仓库根目录，行号从 1 开始。`--pending` 只列注册模块中缺少消费入口的设置。`--json` 把统计写入标准错误，方便单独保存 JSON。

## 审计结果

| 范围 | 接线前 | 本次结果 | 处理 |
| --- | ---: | ---: | --- |
| read | 854 | 868 | 找到模块事件、桥接或渲染调用路径。仍需检查运行条件 |
| unreached | 137 | 125 | 方法内有值读取，未追到运行入口。撤下调节控件 |
| unread | 30 | 28 | 没有值读取。撤下调节控件 |
| unregistered | 11 | 11 | MisplaceModule 未加入注册表，单列且不生成控件 |

[逐项清单](../modules/aac-core/src/main/resources/assets/aac/setting-readers.properties)覆盖 99 个注册模块的 1,021 个设置。每行按模块列出设置 ID。前缀 `-` 标记全部 153 个无消费入口项，`v:` 标记仅 VanillaBridge 的 48 项，`c:` 标记仅 CbBridge 的 20 项。其余 800 项有共享入口或两侧均有读取。改动后先审阅 `--pending` 和逐项输出，再执行 `python tools/audit_settings.py --write-manifest --summary` 并审查清单差异。`--check` 在清单缺失或过期时返回非零，可单独接入 CI。

### 判断边界

- 用 javac 解析字段、构造器赋值、重载、方法引用和 `setting("id").as…()`。识别直接的字符串 ID 和三元表达式两支。调用关系逆向追到模块生命周期、CoreBridge、VanillaBridge、CbBridge 或 OverlayRenderer。测试、序列化、普通控件读取和 `visibleWhen` 不算消费入口。
- 这是静态候选路径。桥接内部方法自身是否被调用、固定参数、条件分支、反射成功与否和最终画面需要单独验证。通过局部变量转存 Setting、动态分派或新增工厂模式时要扩展扫描器和测试。运行时注册数量与清单逐模块比对由 `SettingAvailabilityTest` 覆盖。
- [可用性判断](../modules/aac-core/src/main/java/dev/aac/core/state/SettingAvailability.java)还会排除没有副手的 Auto Totem、1.8.9 鞘翅、他人披风、CB 缺少的帧缓冲参数、缺少本地名称或决斗数据的相关项。未知键、缺失清单或不匹配的桥接保持只读。已保存值与原有显隐条件保留。

## 已接入与待实机核验

| 路径 | 离线证据 | 进世界核验步骤 |
| --- | --- | --- |
| HUD | ClockModuleTest、ReachDisplayModuleTest、OverlayRendererTest | INTERVAL 分别设为 15、300 秒，核对秒和五分钟边界。攻击产生有效距离时，DISTANCE 模式从 3 格起变红，过期恢复占位和默认色。核对已有锚点、偏移、字号、背景、阴影和编辑器保存位置优先级 |
| 标签与淡出 | NametagsModuleTest、OverlayRendererTest、SettingEffectsTest | MINIMAL 只保留名称，简单床牌省去距离。开关背包并中途反向，核对 DIM 与 BLUR 的渐变、速度及 CB 暗化回退。检查原有描边和数量上限 |
| Cape | CbBridgeCapeTest、SettingEffectsTest | 两桥接切换保留原披风和覆盖模式，白色保留原像素，改变颜色应基于原图重新染色。检查关闭恢复及多次换色时的显存 |
| FreeCam | CbBridgeCameraTest、SettingEffectsTest | 开启引导线，玩家身体在视野内才显示。CB 的 GameApi 左右键、聊天遵循交互、放置和聊天开关。原生键鼠和网络包不在此门控范围内 |
| 附魔 | EnchantmentPreferenceTest、AutoToolModuleTest | Vanilla 系列在可采掘的最快档内按所选效率、精准采集、时运等级和耐久排序。盔甲在合格升级或替换候选间可优先保护等级。缺少映射时沿用基础排序 |
| ClickGUI | SettingAvailabilityTest、ClickGuiInputTest、SettingEffectsTest | 切换中英文，确认灰色行显示原因且点击、拖动、右键无效。普通 45 槽玩家容器不开放 Auto Totem，只有经确认的 46 槽玩家容器可开放对应控件 |

## 仍需接线

- `cape.scale`、`cape.sway` 需要独立披风层的几何和动画入口。验证缩放、摆动与原模型恢复，避免对整个人物模型应用变换。
- `freecam.show_hand` 只有 Vanilla 路径，CB 需确认手部渲染能力。附魔扫描也需 CB 对应成员映射，覆盖无附魔、同级和映射缺失情况。
- 背包操作仍有 `auto_tool.check_inventory`、`throw_pot.swap_mode`、`auto_totem.swap_mode`、多个 `allow_inventory` / `swap_to_hotbar` 及 `inventory_manager.mode` 等未接。逐项用假容器验证源槽、目标槽、光标和窗口切换，确认无误后再开放控件。
- 全部未接项以 `--pending` 为准。尚未在 Vanilla、Forge + OptiFine、Lunar、CheatBreaker 进世界核对图形、实际附魔数据及输入时序，无实机截图。
