# AAC 兼容性矩阵

下表记录 Minecraft 1.8.9 的真实客户端测试结果。`premain` 指通过 `-javaagent` 冷启动，热 attach 指游戏启动后通过 `agentmain` 加载。四端均已实测冷启动、热 attach，以及 HUD 和 ClickGUI 的实际绘制。✅ 表示对应项有实测记录；功能列描述已接入范围，不代表所有模块均已逐项实测。

`Modules.ids()` 中有 99 个模块 ID；Python 解析 `en_us.json` 得到 438 个顶层翻译键。这些数量表示注册规模和语言文件规模，不代表每个模块都已接线或实测。

## 1.8.9 兼容矩阵

| 客户端与实测构建 | `premain` | 热 attach | 命名空间与桥接 | HUD / ClickGUI | 本地聊天命令 | 盔甲 / 药水 HUD | 目标信息 HUD | 世界空间渲染 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Vanilla（官方 1.8.9） | ✅ 已实测 | ✅ 已实测 | OBF · `VanillaBridge` | HUD、ClickGUI 均实测绘制；游戏 `FontRenderer` + `ScaledResolution` | ✅ OBF hook 已接入 | — | — | ❌ 未完成 |
| Forge + OptiFine（1.8.9 组合实例） | ✅ 已实测 | ✅ 已实测 | SRG · `VanillaBridge` | HUD、ClickGUI 均实测绘制；游戏 `FontRenderer` + `ScaledResolution` | ✅ SRG hook 已接入 | — | — | ❌ 未完成 |
| Lunar Client（Genesis，2026-12 缓存） | ✅ 已实测 | ✅ 已实测 | NAMED · `VanillaBridge` | HUD、ClickGUI 均实测绘制；游戏 `FontRenderer` + `ScaledResolution` | OBF/SRG hook 已接入；当前 NAMED 构建未覆盖 | — | — | ❌ 未完成 |
| CheatBreaker（CB 2026.11.0，Java 25） | ✅ 已实测 | ✅ 已实测 | CB · `CbBridge` | HUD、ClickGUI 均实测绘制；CB `FontRenderer` + `GL11.glOrtho` 自定义正交投影 | ❌ 尚未接入 | ✅ 已接入（`InventoryPlayer` / `Map` 字段） | ❌ 尚未接入，目标字段待定位 | ❌ 未完成 |

Forge + OptiFine 的结果只覆盖组合实例。独立 OptiFine 预期沿用 Vanilla 的 OBF 路径，尚未单独验证。复测命令和逐端检查点见 [发布前检查清单](RELEASE_CHECKLIST.md)。

### 回调与绘制

| 客户端 | tick 入口 | 渲染入口 | 观察计数 |
| --- | --- | --- | --- |
| Vanilla | `ave#s()V` | `avo#a(F)V`、`axu#a(IIF)V` | `ticks`、`overlays` |
| Forge + OptiFine | `Minecraft#func_71407_l()V` | `GuiIngame#func_175180_a(F)V`、`GuiScreen#func_73863_a(IIF)V` | `ticks`、`overlays` |
| Lunar Client | `Minecraft#runTick()V` | `GuiIngame#renderGameOverlay(F)V`、`GuiScreen#drawScreen(IIF)V` | `ticks`、`overlays` |
| CheatBreaker | `Minecraft#runTick()V` | `Minecraft#runGameLoop()V` | `ticks`、`renders` |

前三端通过 `GuiIngame` 和 `GuiScreen` 绘制。`VanillaBridge` 从物品栏、药水效果、准星命中对象和世界玩家列表中读取 HUD 数据。OBF/SRG 本地命令 hook 在聊天发送方法入口执行；普通聊天放行，已处理的点号命令拦截。Lunar 当前实测构建是 NAMED，聊天 hook 注册范围仍为 OBF/SRG，不能据此认定 NAMED 聊天入口已接入。

CB 通过每帧的 `runGameLoop` 绘制。`OverlayRenderer` 用 CB 字体测量并绘制文字，按窗口宽高的一半建立正交投影，鼠标坐标也按同一比例换算。`CbBridge` 通过玩家的 `InventoryPlayer` 装备数组读取盔甲，并从玩家的药水 `Map` 读取效果；目标 hit-result 尚未定位。CB 的 `overlays` 可以为 0，验收时要检查实际画面。混淆名和注入记录见 [CB 实测记录](CB_FINDINGS.md)。

HUD 常规绘制受对应模块的启用状态控制；模块关闭时，其组件内容不显示。打开 HUD 编辑器时，组件仍会显示轮廓并可拖动，即使对应模块关闭；部分没有数据的组件会显示编辑占位内容。编辑器说明和可见性逻辑见 `OverlayRenderer.hudVisible()` 与 `drawHudEditor()`。

## CheatBreaker 桥接能力

[CbBridge.java](../modules/aac-game/src/main/java/dev/aac/game/CbBridge.java) 已实现 `GameApi` 和 `HudSource`。下表区分代码已接入的能力、依赖运行时查找的能力和仍待接入的部分。客户端更新后需重新核对成员绑定。

| 状态 | 能力 | 实现与限制 |
| --- | --- | --- |
| 已接入 | 游戏状态和视角 | 绑定玩家、世界、当前界面和设置。玩家与世界都存在时 `inWorld()` 才返回真。可读坐标和 tick 数，可读写偏航角、俯仰角和疾跑状态。 |
| 已验证 | 按键绑定与状态 | CB 实测按键绑定诊断为 `keys=true`；攻击键、使用键状态读取分别为 `true/true`。前进和跳跃绑定可按 W、空格键码 17/57 查找，改键后需复核。 |
| 已接入 | 输入和点击 | 可调用左右键点击，左键调用成功后分发攻击事件。 |
| 已接入，有回退值 | 本人生命值、受伤计时、FPS | 分别尝试读取生命值方法、`hurtTime` 和帧率计数器。无玩家时生命值为 `0`，有玩家但读取失败时为 `20`。受伤计时和 FPS 读取失败时均为 `0`。 |
| 已接入 | 基础 HUD 与相机 | 可绘制水印、坐标与朝向、已启用模块列表和按键 / CPS。相机使用玩家视角，眼高固定为 `1.62` 格，视场角固定为 `70°`。 |
| 部分接入 | 雷达、ESP 与连线 | `espTargets()` 尝试从世界列表读取其他实体的位置、距离和名称。首次查找未匹配时列表可能一直为空。实体宽高固定为 `0.6 × 1.8`，生命值固定为 `20`，不能据此判断目标实际血量。 |
| 已接入 | 盔甲与药水 HUD | `fillArmor()` 沿玩家的 `InventoryPlayer` 装备数组读取盔甲；`fillPotions()` 遍历玩家的药水 `Map` 读取效果。数据映射和 CB 运行时探测记录见 [盔甲与药水 HUD 分析](CB_ARMOR_POTIONS.md)。 |
| 待运行时定位 | 准星目标 | `hasTarget()` 返回 `false`，`targetName()` 返回 `null`，`targetHealth()` 返回 `-1`；CB hit-result 字段及结果类型尚未定位。 |
| 未接入 | 世界空间渲染 | CB 尚无对应的世界空间绘制接线；HUD Tracers 等屏幕空间绘制不代表 3D 世界效果已接入。 |
| 待接入 | 消息和其他操作 | 聊天、通知和发送消息尚无实际输出。潜行、切换快捷栏、挥手、主动跳跃、后退键、世界时间和经验等级仍沿用 `GameApi` 默认实现。 |

1.8.9 本地聊天命令 hook 已按 OBF/SRG 映射接入，分别覆盖 Vanilla 和 Forge 路径；Lunar 当前实测构建为 NAMED，不在现有 hook 映射范围内。CheatBreaker 尚未接入聊天 hook。具体入口和边界见 [聊天命令 Hook](COMMAND_HOOKS.md)。

排查时先看 `cb bridge installed` 中的 `player`、`world`、`screen`、`click`、`pos`、`yaw`、`keys`、`health`、`hurt` 和 `fps`。这些标志只反映成员是否找到，实际读数还要结合游戏状态核对。

## 其他版本规划状态

当前规划方向覆盖 Minecraft 1.7.10 及之后的版本，但除 1.8.9 外均无真实客户端集成实测。Badlion、Feather 和 Fabric 也属于后续规划目标，尚未验证注入、桥接或 HUD；规划不代表当前兼容。

| 版本范围 | 规划状态 | 后续工作 |
| --- | --- | --- |
| 1.7.10–1.12.x（除 1.8.9） | 规划中，未实测 | 生成对应 OBF/SRG 映射，确认 tick 与渲染入口，复用或扩展游戏桥接 |
| 1.13–26.x | 规划中，未实测 | 按新版本的命名、加载器和渲染 API 建立映射、HookPlan 与桥接实现 |

`McVersion` 将 1.x 的低版本归为 legacy，并支持继续解析更高版本号；API 中存在某个客户端或版本标识，不代表该版本已经接入。

## 已知限制

- Lunar 可能重新随机化类名、成员名和自定义类加载器。每次客户端更新都需要重新验证 premain、热 attach 和桥接成员绑定。
- Lunar 的 Genesis 类加载器会把加载到的类烘焙进 `cache/<hash>/bake.zip` 并跨次复用。旧缓存可能带来旧版 AAC 类或 `NoSuchMethodError`；当前路径会避免把 agent 放入 Genesis 的类路径或直接加入其 URL。
- CheatBreaker 的类名和成员名会随构建重新混淆。当前 CB 常量对应 build 2026.11.0，新构建需要重新分析 patch 并更新 hook 与映射。
- Fabric、Badlion、Feather 以及其他未列出的加载器或客户端尚未进行真实集成测试。
