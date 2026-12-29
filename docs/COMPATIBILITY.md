# AAC 兼容性矩阵

本文记录 AAC 在真实客户端上的注入与桥接兼容性。除特别说明外，范围是 Minecraft 1.8.9；“premain”表示使用 `-javaagent` 冷启动，“热 attach”表示游戏启动后通过 `agentmain` 注入。✅ 表示注入、目标方法改写以及持续 tick/渲染回调已实测，不表示所有模块在所有游戏场景中都可用。

## 1.8.9 兼容矩阵

| 客户端 | premain / 热 attach 实测状态 | 命名空间 | Hook 目标 | 桥接类 | HUD 渲染方式 |
| --- | --- | --- | --- | --- | --- |
| Vanilla（官方） | ✅ 已实测 / ✅ 已实测 | OBF | `ave#s()V`（tick）；`GuiIngame` 的 `avo#a(F)V`（`renderGameOverlay`）；`GuiScreen` 的 `axu#a(IIF)V`（`drawScreen`） | `VanillaBridge` | `ScaledResolution` + 游戏 `FontRenderer` + GL11 |
| Forge | ✅ 已实测（Forge+OptiFine 组合实例） / ✅ 已实测（同一组合实例热 attach） | SRG | `Minecraft#func_71407_l()V`（tick）；`GuiIngame#func_175180_a(F)V`（`renderGameOverlay`）；`GuiScreen#func_73863_a(IIF)V`（`drawScreen`） | `VanillaBridge` | `ScaledResolution` + 游戏 `FontRenderer` + GL11 |
| OptiFine（独立） | 未单独实测；其 premain/热 attach 路径随 Forge+OptiFine 1.8.9 组合验证 | OBF（独立 OptiFine）；与 Forge 组合时按 SRG 处理 | 独立 OBF 路径同 Vanilla：`ave#s()V`、`avo#a(F)V`、`axu#a(IIF)V` | `VanillaBridge` | `ScaledResolution` + 游戏 `FontRenderer` + GL11 |
| Lunar Client | ✅ 已实测 / ✅ 已实测 | NAMED | `Minecraft#runTick()V`（tick）；`GuiIngame#renderGameOverlay(F)V`；`GuiScreen#drawScreen(IIF)V` | `VanillaBridge` | `ScaledResolution` + 游戏 `FontRenderer` + GL11 |
| CheatBreaker | ✅ 已实测 / ✅ 已实测 | CB | `Minecraft#runTick()V`：`IlIIIlIlIllIllIllIIllIlIl#IlIIlIllIlIIIlIlIlllllIlI()V`；`Minecraft#runGameLoop()V`：`IlIIIlIlIllIllIllIIllIlIl#IlIIlIIIllIIIlIllIIllIIlI()V` | `CbBridge` | CB 自带 `FontRenderer` + `GL11.glOrtho` 自定义正交投影 |

Vanilla、Forge+OptiFine 和 Lunar 的渲染 hook 同时覆盖游戏内的 `GuiIngame` overlay 与界面类 `GuiScreen#drawScreen`。CheatBreaker 使用每帧的 `runGameLoop` 作为渲染入口，不依赖通用的 `GuiIngame` / `GuiScreen` 名称。

## 测试过的客户端构建

| 客户端 | 测试构建或缓存 | 记录 |
| --- | --- | --- |
| Vanilla | 官方 Minecraft 1.8.9 | premain 与热 attach 均验证 |
| Forge + OptiFine | Forge + OptiFine 1.8.9 | premain 与热 attach 均验证；运行时按 Forge 的 SRG 命名处理 |
| Lunar Client | Lunar 1.8.9，2026-12 缓存 | Genesis 冷启动和热 attach 均验证；使用 `VanillaBridge` 的 NAMED 路径 |
| CheatBreaker | Minecraft 1.8.9，CB build 2026.11.0（Java 25） | premain 与热 attach 均验证；CB 类和成员名来自该构建的 patch |

CheatBreaker 的实测记录、类名和主循环分析见 [CB_FINDINGS.md](CB_FINDINGS.md)。Forge 与 OptiFine 的组合实例不能替代独立 OptiFine 客户端的单独验收。

## 其他版本规划状态

当前规划覆盖 Minecraft 1.7.10–26.x，但 1.8.9 之外尚无真实客户端集成实测。

| 版本范围 | 规划状态 | 后续工作 |
| --- | --- | --- |
| 1.7.10–1.12.x | 规划中，未实测 | 生成对应 OBF/SRG 映射，确认 tick 与渲染入口，复用或扩展游戏桥接 |
| 1.13–26.x | 规划中，未实测 | 按新版本的命名、加载器和渲染 API 建立映射、HookPlan 与桥接实现 |

`McVersion` 将 1.x 的低版本归为 legacy，并支持继续解析更高版本号；API 中存在某个客户端或版本标识，不代表该版本已经接入。

## 已知限制

- Lunar 可能重新随机化类名、成员名和自定义类加载器。每次客户端更新都需要重新验证 premain、热 attach 和桥接成员绑定。
- Lunar 的 Genesis 类加载器会把加载到的类烘焙进 `cache/<hash>/bake.zip` 并跨次复用。旧缓存可能带来旧版 AAC 类或 `NoSuchMethodError`；当前路径会避免把 agent 放入 Genesis 的类路径或直接加入其 URL。
- CheatBreaker 的类名和成员名会随构建重新混淆。当前 CB 常量对应 build 2026.11.0，新构建需要重新分析 patch 并更新 hook 与映射。
- CB 尚未定位真实的 `health`、`hurtTime` 和 `fps` 成员，当前桥接分别返回默认生命值 `20`、受伤计时 `0` 和帧率 `0`。
- `CbBridge` 没有提供完整的 `HudSource`，因此 CB 上的盔甲、药水、准星目标和 ESP 数据不可用；基础水印、坐标、朝向、模块列表和按键 HUD 仍可绘制。
- Fabric、Badlion、Feather 以及其他未列出的加载器或客户端尚未进行真实集成测试。
- Hook 命中和回调计数持续增长只证明注入链路与目标入口工作；具体模块仍取决于对应桥接能否解析玩家、世界、按键、实体和渲染数据。
