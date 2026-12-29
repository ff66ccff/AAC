# HUD 控件与布局

本文记录 `HudEditorState`、`HudWidgetRegistry` 与游戏侧 `OverlayRenderer` 当前实现。位置和尺寸使用缩放后的 GUI 像素；注册表尺寸是默认/编辑器元数据，文字控件的实际渲染边界会随内容变化。

## 渲染管线

`OverlayRenderer.drawHudInternal(w, h, editor)` 的实际绘制顺序如下：

1. `watermark`：固定绘制 `AAC`。
2. `coords`：坐标与朝向（处于游戏世界时）。
3. `arraylist`：启用模块列表，由 `TextGuiModel` 生成条目。
4. `potions`：药水效果列表。
5. `armor`：盔甲与耐久信息。
6. `target_info`：目标信息框。
7. `esp`：由 tracers 模块控制的实体框、连线和标签。
8. `radar`：附近实体小地图。
9. `keystrokes`：键盘与鼠标按键状态。

需求中列出的顺序把 `radar`、`keystrokes` 放在 `esp` 前面；当前源码调用顺序则是 `target_info → esp → radar → keystrokes`。ESP 会先画，后续雷达和按键控件可能覆盖其部分像素。ESP 没有 `HudEditorState` 控件 ID，也不在 `HudWidgetRegistry` 中，因此不可通过 HUD 编辑器拖动。

## 控件清单

下表的默认位置以左上角坐标表示。锚点换算规则由注册元数据与 `HudWidgetLayout.resolve` 实现：右锚点的 x 是 `屏幕宽 - 控件宽 + defaultX`，底锚点的 y 是 `屏幕高 - 控件高 + defaultY`。当前解析器只把 `arraylist`、`armor`、`radar` 识别为右锚点，只把 `keystrokes` 识别为底锚点；`target_info` 虽登记为 `TOP_CENTER`，渲染器以当前内容宽度动态居中。

| ID（常量） | 默认位置 / 锚点 | 注册表尺寸 | 模型及实际内容 | 相关模块（源码关系） | 翻译键 |
| --- | --- | ---: | --- | --- | --- |
| `watermark` (`WATERMARK`) | `(4, 4)`，左上 | `40×14` | 当前渲染器直接绘制 `AAC`，没有调用 `WatermarkModel` | `watermark` 模块存在，但此处没有读取其设置或启用状态 | 控件名：`hud.widget.watermark`（注册表生成；当前语言资源未定义）；模块：`module.watermark.name` / `.desc` |
| `coords` (`COORDS`) | `(4, 20)`，左上 | `120×12` | `HudFormats` 格式化坐标和朝向；运行时宽度随文字变化 | 对应功能模块 `coords_fps`，但此路径不检查模块开关，也不渲染 FPS | `hud.widget.coords`（资源未定义）；`module.coords_fps.name` / `.desc` |
| `arraylist` (`ARRAYLIST`) | `(0, 4)` 相对右上 | `80×12` | `TextGuiModel`；实际高度按条目数以 13 像素递增，宽度按最长名称计算 | `text_gui` 提供同类模型/设置；当前渲染路径直接用全部启用模块生成列表 | `hud.widget.arraylist`（资源未定义）；`module.text_gui.name` / `.desc` |
| `potions` (`POTIONS`) | `(4, 36)`，左上 | `80×12` | `PotionStatusModel`；实际边界由效果行数和最长文本决定 | `potion_status`；渲染器更新模型并调用 `lines(true)` | `hud.widget.potions`（资源未定义）；`module.potion_status.name` / `.desc` |
| `armor` (`ARMOR`) | `(0, 20)` 相对右上 | `80×12` | `ArmorStatusModel`；实际边界由盔甲行数和文字宽度决定 | `armor_status`；渲染器从游戏桥接填充模型，再调用 `lines(true, true)` | `hud.widget.armor`（资源未定义）；`module.armor_status.name` / `.desc` |
| `target_info` (`TARGET_INFO`) | `(0, 4)`，登记为上方居中；渲染器动态水平居中 | `120×28` | `TargetInfoModel`；框宽为最长行宽加 14，高为行数乘 10 再加 8 | `target_indicator` 是目标指示模块，但此框使用独立的 `TargetInfoModel`，当前绘制没有检查模块开关；不要与实体名称标签混为一谈 | `hud.widget.target_info`（资源未定义）；`module.target_indicator.name` / `.desc` |
| `radar` (`RADAR`) | `(-4, -68)` 相对右下 | `64×64` | `RadarModel` 的 `blip` / `blipPosition` 静态几何方法 | `radar` 模块存在；当前 OverlayRenderer 直接绘制雷达，没有检查模块开关或调用 `RadarModule` | `hud.widget.radar`（资源未定义）；`module.radar.name` / `.desc` |
| `keystrokes` (`KEYSTROKES`) | `(4, -80)` 相对左下 | `56×74` | `KeystrokesModel`；显示 WASD、空格、鼠标按键及 CPS | `keystrokes` 模块存在；这里使用渲染器自己的 `KeystrokesModel` 实例 | `hud.widget.keystrokes`（资源未定义）；`module.keystrokes.name` / `.desc` |

`HudWidgetRegistry.Widget.translationKey` 统一由 `"hud.widget." + id` 生成。目前 `zh_cn.json` 与 `en_us.json` 没有 `hud.widget.*` 项；编辑器显示名若需本地化，应补齐两份资源。上表模块键是对应模块的真实 `module.<id>.name` / `.desc` 键，但列出模块不代表 HUD 绘制受其开关控制。

额外关联：`clock` 模块格式化时间，但 `drawHudInternal` 当前没有绘制时钟；`nametags` 的 `NameTagsModel` 用于实体名称标签路径，并非此处的 `target_info`；ESP 使用 `EspModel` 与 `CameraMath`，并受 `tracers` 模块启用状态控制。以上均不是当前注册的可拖动 HUD 控件。

## 编辑器与 `hud.json`

`HudEditorState` 保存控件 ID 到整数坐标的映射，坐标是控件左上角。主要方法：

- `position(id)` 返回坐标副本；没有自定义位置时返回 `null`。
- `place(...)` 写入位置，并限制坐标使控件至少有一部分留在屏幕内。
- `beginDrag(...)` 命中控件矩形后开始拖动；`drag(...)` 按指针位置和拖动偏移更新位置；`endDrag()` 结束拖动。
- `reset()` 清除自定义位置并结束拖动；`isEmpty()`、`isDragging()`、`dragging()` 查询状态。
- `toMap()` 序列化位置；`load(map)` 清空旧位置，加载包含数值 `x`、`y` 的有效项并跳过无效项；`snapshot()` 返回不可修改的坐标快照。

`HudWidgetLayout.resolve(...)` 优先采用并裁剪已保存位置，没有保存时按锚点和默认偏移计算；`HudWidgetLayout.resolveStored(...)` 只解析并裁剪保存值。`HudRenderLayout` 提供文字行、顶部居中、右下角和左下堆叠等纯几何辅助方法。

`OverlayRenderer.loadLayout()` 首次调用时从 `AacPaths.home()/hud.json` 读取 UTF-8 JSON，并交给 `HudEditorState.load`；`layoutLoaded` 让该读取只发生一次。`saveLayout()` 将 `layoutState.toMap()` 通过 `Json.stringify(..., true)` 写回同一路径。持久化形状为：

```json
{
  "watermark": { "x": 4, "y": 4 },
  "radar": { "x": 900, "y": 500 }
}
```

根对象的键是控件 ID，每个值包含整数 `x`、`y`。未列出的控件继续使用默认位置。保存位置会在布局解析时按当前屏幕与控件大小裁剪。

## 新增 HUD 控件

1. 在 `HudEditorState` 增加稳定的字符串 ID 常量。
2. 在 `HudWidgetRegistry.createWidgets()` 注册该 ID、翻译键、默认偏移、宽高和锚点；如需新的锚点行为，同步更新 `HudWidgetLayout` 的锚点解析逻辑。
3. 在 `OverlayRenderer.drawHudInternal` 的合适层级调用绘制逻辑；让编辑器模式绘制控件边框并为拖动提供正确边界。若需要模型，在 `modules/aac-core/src/main/java/dev/aac/core/modules/hud/` 增加或复用模型，并明确模块开关是否控制绘制。
4. 在 `assets/aac/lang/zh_cn.json` 和 `en_us.json` 添加 `hud.widget.<id>`；涉及模块名称/描述时，同时使用对应 `module.<id>.name`、`module.<id>.desc` 键。
5. 为新模型逻辑、布局解析及交互补充或更新测试，运行相关模块测试，检查默认布局、保存加载和边界裁剪。

## 屏幕角落示意

```text
(0,0) 屏幕左上                                      屏幕右上 (W,0)
┌──────────────────────────────────────────────────────────────┐
│ [watermark]                                      [arraylist]  │
│ [coords]                                            [armor]  │
│                                                              │
│                       [target_info]                          │
│                                                              │
│                                                              │
│                                                              │
│ [keystrokes]                                      [radar]     │
└──────────────────────────────────────────────────────────────┘
(0,H) 屏幕左下                                      屏幕右下 (W,H)
```

图示是默认摆放意图；`arraylist`、`armor`、`radar` 按右边缘定位，`keystrokes` 按下边缘定位，其他控件按源码中给出的初始坐标或动态居中定位。保存的自定义坐标优先于默认值。
