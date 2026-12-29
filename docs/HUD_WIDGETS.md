# HUD 控件与布局

本文记录 HUD 控件、编辑器布局和相关纯逻辑模型的当前实现。位置和尺寸使用缩放后的 GUI 像素；注册表尺寸是默认/编辑器元数据，文字控件的实际渲染边界会随内容变化。

## 模块门控

游戏内 HUD 控件由 `OverlayRenderer.hudVisible` 按下表对应的模块启用状态控制。进入 HUD 编辑器时会绕过模块开关，因此控件不会因所属模块关闭而被隐藏；仍有部分内容受数据源或游戏状态影响，例如坐标需要处于游戏世界，目标信息需要渲染器数据源，编辑器边框则按控件绘制路径显示。

| HUD 控件 ID | 门控模块 ID |
| --- | --- |
| `watermark` | `watermark` |
| `coords` | `coords_fps` |
| `arraylist` | `text_gui` |
| `potions` | `potion_status` |
| `armor` | `armor_status` |
| `target_info` | `target_indicator` |
| `radar` | `radar` |
| `keystrokes` | `keystrokes` |

当默认模块状态或当前档案未启用这些 HUD 模块时，正常游戏画面中的这组 HUD 控件为空；启用某个对应模块后才会绘制该控件。编辑器预览绕过这些模块开关。ESP 是独立路径，由 `tracers` 模块控制，不属于上述可拖动 HUD 控件。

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
| `watermark` (`WATERMARK`) | `(4, 4)`，左上 | `40×14` | 当前渲染器直接绘制 `AAC`，没有调用 `WatermarkModel` | `watermark` | 控件名：`hud.widget.watermark`（注册表生成；当前语言资源未定义）；模块：`module.watermark.name` / `.desc` |
| `coords` (`COORDS`) | `(4, 20)`，左上 | `120×12` | `HudFormats` 格式化坐标和朝向；运行时宽度随文字变化 | `coords_fps` 门控；此路径显示坐标和朝向，不显示 FPS | `hud.widget.coords`（资源未定义）；`module.coords_fps.name` / `.desc` |
| `arraylist` (`ARRAYLIST`) | `(0, 4)` 相对右上 | `80×12` | `TextGuiModel`；实际高度按条目数以 13 像素递增，宽度按最长名称计算 | `text_gui` 门控；启用模块列表作为模型输入 | `hud.widget.arraylist`（资源未定义）；`module.text_gui.name` / `.desc` |
| `potions` (`POTIONS`) | `(4, 36)`，左上 | `80×12` | `PotionStatusModel`；实际边界由效果行数和最长文本决定 | `potion_status` 门控；渲染器更新模型并调用 `lines(true)` | `hud.widget.potions`（资源未定义）；`module.potion_status.name` / `.desc` |
| `armor` (`ARMOR`) | `(0, 20)` 相对右上 | `80×12` | `ArmorStatusModel`；实际边界由盔甲行数和文字宽度决定 | `armor_status` 门控；渲染器从游戏桥接填充模型，再调用 `lines(true, true)` | `hud.widget.armor`（资源未定义）；`module.armor_status.name` / `.desc` |
| `target_info` (`TARGET_INFO`) | `(0, 4)`，登记为上方居中；渲染器动态水平居中 | `120×28` | `TargetInfoModel`；框宽为最长行宽加 14，高为行数乘 10 再加 8 | `target_indicator` 门控；无目标时游戏内不画内容，编辑器仍绕过模块门控 | `hud.widget.target_info`（资源未定义）；`module.target_indicator.name` / `.desc` |
| `radar` (`RADAR`) | `(-4, -68)` 相对右下 | `64×64` | `RadarModel` 的 `blip` / `blipPosition` 静态几何方法 | `radar` 门控 | `hud.widget.radar`（资源未定义）；`module.radar.name` / `.desc` |
| `keystrokes` (`KEYSTROKES`) | `(4, -80)` 相对左下 | `56×74` | `KeystrokesModel`；显示 WASD、空格、鼠标按键及 CPS | `keystrokes` 门控；这里使用渲染器自己的 `KeystrokesModel` 实例 | `hud.widget.keystrokes`（资源未定义）；`module.keystrokes.name` / `.desc` |

`HudWidgetRegistry.Widget.translationKey` 统一由 `"hud.widget." + id` 生成。目前 `zh_cn.json` 与 `en_us.json` 没有 `hud.widget.*` 项；编辑器显示名若需本地化，应补齐两份资源。上表模块键是对应模块的真实 `module.<id>.name` / `.desc` 键，且模块启用状态确实控制对应控件的游戏内显示。

额外关联：`clock` 模块格式化时间，但 `drawHudInternal` 当前没有绘制时钟；`nametags` 的 `NameTagsModel` 用于实体名称标签路径，并非此处的 `target_info`；ESP 使用 `EspModel` 与 `CameraMath`，并受 `tracers` 模块启用状态控制。以上均不是当前注册的可拖动 HUD 控件。

## 编辑器与 `hud.json`

`HudEditorState` 保存控件 ID 到整数坐标的映射，坐标是控件左上角。主要方法：

- `position(id)` 返回坐标副本；没有自定义位置时返回 `null`。
- `place(...)` 写入位置，并限制坐标使控件至少有一部分留在屏幕内。
- `beginDrag(...)` 命中控件矩形后开始拖动；`drag(...)` 按指针位置和拖动偏移更新位置；`endDrag()` 结束拖动。
- `reset()` 清除自定义位置并结束拖动；`isEmpty()`、`isDragging()`、`dragging()` 查询状态。
- `toMap()` 序列化位置；`load(map)` 清空旧位置，加载包含数值 `x`、`y` 的有效项并跳过无效项；`snapshot()` 返回不可修改的坐标快照。

`HudWidgetLayout.resolve(...)` 优先采用并裁剪已保存位置，没有保存时按锚点和默认偏移计算；`HudWidgetLayout.resolveStored(...)` 只解析并裁剪保存值。`HudRenderLayout` 提供不可变矩形 `Slot`，以及 `textLine`（文字行加水平留白）、`centeredTop`（顶部居中）、`bottomRight`（右下角留边）和 `listAboveBottomLeft`（从左下基准向上堆叠）等纯几何辅助方法。

### 新增纯逻辑模型

- `HudSnapModel` 是静态吸附辅助类，默认阈值 `THRESHOLD` 为 6。`snap(value, target, threshold)` 在阈值内返回目标；`snapX`、`snapY` 先把坐标限制在屏幕可见范围，再对齐相应轴的两侧边缘或中心；`position` 同时处理两轴，返回 `{x, y}`。这些方法返回单元素数组（或双元素位置数组），便于调用方取值。
- `HudDragModel` 保存一次拖动的控件 ID、起点和鼠标相对偏移。`begin(widgetId, widgetX, widgetY, mouseX, mouseY)` 开始拖动；`drag(mouseX, mouseY, widgetW, widgetH, screenW, screenH, snapThreshold)` 保留抓取偏移、限制在屏幕内并执行边缘/中心吸附，返回含 `x`、`y` 和 `moved` 的 `Result`；空闲时返回 `(0, 0, false)`。`end()` 结束拖动，`activeId()` 与 `dragging()` 查询状态。`HudSnapModel` 和 `HudDragModel` 是独立逻辑类；当前 OverlayRenderer 的交互仍由自身代码处理。
- `PotionTimingModel` 以 `(效果名, amplifier)` 为键，用毫秒绝对过期时间追踪最多 16 种效果。`add(name, amplifier, nowMillis, durationTicks)` 添加或延长效果（非正时长会移除该键）；`remainingTicks(...)` 返回向上取整的剩余 tick 数，缺失或过期时为 0；`lines(nowMillis, showDuration)` 清理过期项并按名称/等级排序生成文本行；`formatDuration(remainingMillis)` 格式化为 `分:秒`；另有按名称移除的 `remove`、`clear` 和 `size`。它是独立的计时/格式化模型。
- `NametagScaleModel` 根据实体距离计算名称标签比例和透明度。默认比例范围为 0.5–1.5、距离范围为 4–32；`setRange` 与 `setDistances` 会限制并排序端点，`scale(distance)` 在距离范围内线性插值（近处取最大比例，远处取最小比例），`alpha(distance, farFadeStart, farFadeEnd)` 返回 0–255 的远距离淡出透明度。
- `HudSnapshot` 是可变的 HUD 数据快照，公开坐标、朝向、FPS、生命值、目标信息，以及启用模块、盔甲和药水文本列表。`setPosition` 更新坐标；`coordsLine`、`directionLine`、`fpsLine` 使用 `HudFormats` 格式化单项；`toLines(includeCoords, includeFps)` 按选项生成不可修改的显示行列表。它提供数据整理能力，不代表 OverlayRenderer 当前通过该类绘制所有控件。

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
