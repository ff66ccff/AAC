# HUD 控件与布局

`HudWidgetRegistry` 共注册了 13 个可拖动的 HUD 控件。位置和尺寸以缩放后的 GUI 像素为单位。注册表记录默认尺寸，文字控件的实际绘制范围和编辑器拖动区域会随内容变化。

## 模块门控

正常游戏中，`OverlayRenderer.visibleWidgets` 使用 `HudVisibilityModel` 按模块启用状态控制控件；进入 HUD 编辑器后，模型对映射表中的已知控件放行，不要求对应模块启用。映射表之外的未知控件始终不可见，即使处于编辑器模式也不会放行。编辑器能否显示实际内容仍取决于数据源和游戏状态，例如坐标需要玩家处于游戏世界中，目标信息需要渲染器提供目标数据。下表按控件 ID 列出 `HudVisibilityModel.allMappings()` 的全部 13 项；这 13 个 ID 与 `HudWidgetRegistry` 注册的控件完全一致。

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
| `clock` | `clock` |
| `compass` | `compass` |
| `reach_display` | `reach_display` |
| `duel_info` | `duel_info` |
| `friends` | `friends` |

开启模块后，显示内容取决于模块已收到的数据。游戏内没有有效攻击距离、没有进行中的决斗或好友列表为空时，相应控件不绘制内容；编辑器会分别使用 `Reach --`、`No duel` 和 `Friends: --` 作为预览占位。

## 渲染管线

`OverlayRenderer.drawHudInternal(w, h, editor)` 在坐标之后、启用模块列表之前调用 `drawExtraHudWidgets`，依次绘制第 3 至 7 项。完整绘制顺序如下。

1. `watermark` 固定绘制 `AAC`。
2. `coords` 在玩家处于游戏世界时显示坐标与朝向。
3. `clock` 显示本地时间。
4. `compass` 显示玩家朝向。
5. `reach_display` 显示最近一次记录的攻击距离。
6. `duel_info` 显示模块记录的决斗信息。
7. `friends` 列出最多 8 名好友。
8. `arraylist` 显示由 `TextGuiModel` 生成的启用模块列表。
9. `potions` 列出药水效果。
10. `armor` 显示盔甲与耐久信息。
11. `target_info` 绘制目标信息框。
12. `esp` 绘制实体框、连线和标签。
13. `radar` 在小地图上显示附近实体。
14. `keystrokes` 显示键盘与鼠标按键状态。

这 14 步包括 13 个注册控件和独立绘制的 ESP。后绘制的雷达和按键控件可能覆盖部分 ESP 内容。

## ESP 实体框、连线与名称标签

ESP 不在 `HudWidgetRegistry` 和 `HudVisibilityModel.allMappings()` 中，无法拖动。即使在编辑器中，`OverlayRenderer.drawEsp` 也只使用已启用的模块。`tracers`、`player_esp` 和 `nametags` 全部关闭时，渲染器跳过整个 ESP 步骤。

`drawEsp` 用 `CameraMath` 构建视图和投影矩阵，再由 `espVisible` 调用 `RenderCullingModel`，只保留距视点不超过 64 格、在相机前方且达到近裁剪距离（0.05 格）的目标。对每个目标，`espGeometry` 按以下优先级决定是否画框和连线，`nametagColor` 独立决定是否显示标签。三者共用一次 `EspModel.projectBox(...)` 的投影结果，投影无效时全部跳过。

1. **`tracers` 优先绘制实体框和连线。** 若 `tracers.shouldDraw(t.distance, t.player, true)` 通过，就用 `tracers.color()` 画框，并从屏幕底边中点连到框中心。筛选会检查 `distance` 和 `players_only`，视线参数固定为 `true`。
2. **`player_esp` 可单独绘制实体框。** 若 `tracers` 未启用或未选中该目标，且 `players.shouldDraw(t.player, t.distance)` 和 `players.drawBox()` 均通过，就用 `players.color()` 画框。该分支按自身的 `distance` 和 `players_only` 筛选，仅在 `BOX` 或 `BOTH` 模式下画框。`OUTLINE` 模式没有单独的绘制逻辑，模块内的 `tracers` 设置也不会触发连线。

**`nametags` 可以单独显示名称标签。** 目标名称非空且距离大于 0 时，渲染器在投影框上方居中显示名称，生命值大于 0 时追加血量和 `hp`。这里直接拼接文本，没有调用 `NametagsModule.lines(...)` 或 `NameTagsModel`，因此 `show_health` 和 `show_distance` 不影响这行文字。顶部的 `target_info` 控件另用 `TargetInfoModel`。

`NametagScaleModel` 分别提供距离缩放和淡出。**当前渲染器只应用淡出，字号不随距离变化。**

- `scale(distance)` 默认在 4 格以内返回 1.5 倍，4 到 32 格之间线性降至 0.5 倍，之后保持 0.5 倍。`drawEsp` 未调用此方法，也未读取 `nametags` 的 `scale` 设置。
- `nametagColor` 调用 `NAMETAG_SCALE.alpha(t.distance, ESP_RANGE / 2, ESP_RANGE)`。淡出系数在 32 格以内为 255，随后线性降至 64 格处的 0。渲染器将 `tags.color()` 的原始 Alpha 值与淡出系数相乘后除以 255 并四舍五入，保留原有 RGB。结果小于 4 时跳过标签，避免字体渲染器将其当作不透明文字。

## 控件清单

下表列出 `HudWidgetRegistry` 中的默认偏移、锚点和尺寸。左上锚点（`TOP_LEFT`）的偏移就是控件左上角的默认坐标。其他锚点的实际位置由渲染器根据屏幕和内容尺寸计算。

| ID（常量） | 默认位置 / 锚点 | 注册表尺寸 | 数据源与显示内容 | 相关模块（源码关系） | 翻译键 |
| --- | --- | ---: | --- | --- | --- |
| `watermark` (`WATERMARK`) | `(4, 4)`，左上 | `40×14` | 当前渲染器直接绘制 `AAC`，没有调用 `WatermarkModel` | `watermark` | 控件名：`hud.widget.watermark`（注册表生成；当前语言资源未定义）；模块：`module.watermark.name` / `.desc` |
| `coords` (`COORDS`) | `(4, 20)`，左上 | `120×12` | `HudFormats` 格式化坐标和朝向；运行时宽度随文字变化 | `coords_fps` 门控；此路径显示坐标和朝向，不显示 FPS | `hud.widget.coords`（资源未定义）；`module.coords_fps.name` / `.desc` |
| `arraylist` (`ARRAYLIST`) | `(0, 4)` 相对右上 | `80×12` | `TextGuiModel`；实际高度按条目数以 13 像素递增，宽度按最长名称计算 | `text_gui` 门控；启用模块列表作为模型输入 | `hud.widget.arraylist`（资源未定义）；`module.text_gui.name` / `.desc` |
| `potions` (`POTIONS`) | `(4, 36)`，左上 | `80×12` | `PotionStatusModel`；实际边界由效果行数和最长文本决定 | `potion_status` 门控；渲染器更新模型并调用 `lines(true)` | `hud.widget.potions`（资源未定义）；`module.potion_status.name` / `.desc` |
| `armor` (`ARMOR`) | `(0, 20)` 相对右上 | `80×12` | `ArmorStatusModel`；实际边界由盔甲行数和文字宽度决定 | `armor_status` 门控；渲染器从游戏桥接填充模型，再调用 `lines(true, true)` | `hud.widget.armor`（资源未定义）；`module.armor_status.name` / `.desc` |
| `target_info` (`TARGET_INFO`) | `(0, 4)`，登记为上方居中；渲染器动态水平居中 | `120×28` | `TargetInfoModel`；框宽为最长行宽加 14，高为行数乘 10 再加 8 | `target_indicator` 门控；无目标时游戏内不画内容，编辑器仍绕过模块门控 | `hud.widget.target_info`（资源未定义）；`module.target_indicator.name` / `.desc` |
| `radar` (`RADAR`) | `(-4, -68)` 相对右下 | `64×64` | `RadarModule.blip(...)` 筛选目标，`RadarModel.blipPosition(...)` 计算标记位置 | `radar`（`RadarModule`）控制开关、形状、探测范围、目标类型和尺寸 | `hud.widget.radar`（资源未定义）；`module.radar.name` / `.desc` |
| `keystrokes` (`KEYSTROKES`) | `(4, -80)` 相对左下 | `56×74` | `KeystrokesModel`；显示 WASD、空格、鼠标按键及 CPS | `keystrokes` 门控；这里使用渲染器自己的 `KeystrokesModel` 实例 | `hud.widget.keystrokes`（资源未定义）；`module.keystrokes.name` / `.desc` |
| `clock` (`CLOCK`) | `(140, 20)`，左上 `TOP_LEFT` | `48×12` | `OverlayRenderer.clockText(...)` 创建 `HudClockModel`，按 `ClockModule.mode` 设置格式并调用 `format(epochMillis)`：`24H` 为 `HH:mm:ss`，`12H` 为带秒及 AM/PM 的 12 小时制，`INTERVAL` 为 `HH:mm`；渲染器将系统默认时区在该时刻的 UTC 偏移传给模型 | `clock`（`ClockModule`）控制开关并提供格式模式；渲染器不调用 `ClockModule.line`，也不采用模块的 `timezone` 设置 | `hud.widget.clock`、`module.clock.name` / `.desc` |
| `compass` (`COMPASS`) | `(4, 52)`，左上 `TOP_LEFT` | `64×12` | `HudFormats.direction(game.yaw())` 将玩家偏航角转换为八个方位之一 | `compass`（`CompassModule`）控制开关，渲染器未调用 `header` 或 `marker` | `hud.widget.compass`、`module.compass.name` / `.desc` |
| `reach_display` (`REACH_DISPLAY`) | `(140, 36)`，左上 `TOP_LEFT` | `72×12` | `ReachDisplayModule.line(System.nanoTime())` 读取 `onAttack` 记录的最近攻击距离，可附带距今秒数 | `reach_display`（`ReachDisplayModule`） | `hud.widget.reach_display`、`module.reach_display.name` / `.desc` |
| `duel_info` (`DUEL_INFO`) | `(140, 52)`，左上 `TOP_LEFT` | `120×38` | `DuelInfoModule.lines()` 读取 `DuelInfoModel` 中的双方名称，按 `show_health` 设置显示双方血量 | `duel_info`（`DuelInfoModule`） | `hud.widget.duel_info`、`module.duel_info.name` / `.desc` |
| `friends` (`FRIENDS`) | `(140, 96)`，左上 `TOP_LEFT` | `100×104` | `FriendsModule.friends()` 按添加顺序返回好友名单，渲染器取前 8 个名字，每行一个 | `friends`（`FriendsModule`） | `hud.widget.friends`、`module.friends.name` / `.desc` |

`ModuleManager` 分发攻击事件时调用 `onAttack(GameApi)`。`ReachDisplayModule` 记录距离和时间用的是另一个重载 `onAttack(double, long)`。当前游戏代码尚未调用这个重载，也未调用 `DuelInfoModule.begin` 和 `setHealth` 更新决斗信息，或调用 `FriendsModule.addFriend` 填充好友名单。因此，仅开启这三个模块不会自动产生相应数据。

`HudWidgetRegistry.Widget.translationKey` 统一由 `"hud.widget." + id` 生成。目前 `zh_cn.json` 与 `en_us.json` 没有 `hud.widget.*` 项；编辑器显示名若需本地化，应补齐两份资源。上表模块键是对应模块的真实 `module.<id>.name` / `.desc` 键，且模块启用状态确实控制对应控件的游戏内显示。

### 雷达（`radar`）

`drawRadar` 从 `source.espTargets()` 取得候选目标，显示与否由 `RadarModule` 控制，无需开启 ESP 模块。雷达的探测范围以格为单位，控件尺寸和标记半径以 GUI 像素为单位。

- **探测范围与目标类型**由 `range`、`players` 和 `mobs` 控制。模块启用时，`radarBlip` 调用 `RadarModule.blip(...)`，默认显示玩家、隐藏非玩家实体。`RadarModel.blip(...)` 按 XZ 平面的水平距离筛选目标，包含范围边界。`range` 默认为 32 格，可设为 8–128 格。开启 `mobs` 也只能显示数据源提供的非玩家实体，`VanillaBridge.espTargets()` 只返回其他玩家。
- **控件尺寸**由 `radarSize` 读取 `radar.setting("scale").asNumber()` 后计算。边长为 `(int) Math.round(RADAR_BASE_SIZE * scale)`，其中 `RADAR_BASE_SIZE` 取注册表默认宽度 64，`scale` 默认为 1.0，可设为 0.5–2.0。编辑器的拖动区域随边长变化。未保存位置时，左上角为 `(W - size - 4, H - size - 4)`。
- **外形和标记位置**由 `drawRadar` 分别计算。`radar.circle()` 根据 `mode` 选择圆形（默认 `CIRCLE`）或方形（`SQUARE`）。圆形背景半径为 `size / 2f`。两种外形都用 `RadarModel.blipPosition(...)` 将相对相机朝向的方位角和归一化距离映射到屏幕，标记的最大半径为 `size / 2f - 4f`，默认 28 像素。

编辑器预览已关闭的雷达时，`radarBlip` 仍通过 `setting("players")` 或 `setting("mobs")` 筛选目标，并将 `setting("range").asNumber()` 传给 `RadarModel.blip(...)`，无需临时开启模块。若找不到模块，预览使用边长 64 像素的方形背景和默认 32 格范围，跳过类型筛选。

## 编辑器与 `hud.json`

### 新增控件的预览与拖动

五个新增控件都以屏幕左上角为锚点。指南针默认位于左列的 `(4, 52)`。时钟、攻击距离、决斗信息和好友列表排在第二列（`x = 140`），纵坐标依次为 20、36、52 和 96。各控件的起点固定。例如，第二行药水效果从 `y = 49` 开始，可能遮住指南针。重叠时，`hitAt` 优先选中后绘制的控件，可以先拖开药水列表再移动指南针。

编辑器优先显示可用内容。`drawExtraHudWidgets` 在内容为空时补上以下文字，让五个控件始终有可拖动的预览框。

| 控件 | 使用占位文字的条件 | 占位文字 |
| --- | --- | --- |
| `clock` | 时钟模块缺失或未启用 | `00:00` |
| `compass` | 无法取得 `GameApi`。只要能读取朝向，模块关闭时也会预览实际方位 | `S` |
| `reach_display` | 模块缺失或 `line(...)` 返回空字符串 | `Reach --` |
| `duel_info` | 模块缺失或 `lines()` 返回空列表 | `No duel` |
| `friends` | 模块缺失或好友列表为空。模块关闭时仍可预览已有好友 | `Friends: --` |

`drawHudLines` 按内容计算边框和鼠标命中区域。宽度取最长一行的文字宽度加 8 像素与最小宽度中的较大值。时钟、指南针和攻击距离的最小宽度均为 12 像素，决斗信息为 120 像素，好友列表为 100 像素。高度为 `max(12, 行数 × 13)`，因此单行预览高 13 像素，三行决斗信息高 39 像素。

`widgetOutline` 绘制边框并登记 `HIT_HUD` 命中区域。在框内按住鼠标左键拖动，松开后保存到 `hud.json`。单击右键会重置**所有控件**的位置并立即保存。当前拖动使用 `HudEditorState`，没有接入 `HudDragModel` 和 `HudSnapModel` 的吸附逻辑。

### 布局状态与持久化

`HudEditorState` 按控件 ID 保存左上角的整数坐标，主要方法如下。

- `position(id)` 返回坐标副本；没有自定义位置时返回 `null`。
- `place(...)` 写入位置，并限制坐标使控件至少有一部分留在屏幕内。
- `beginDrag(...)` 命中控件矩形后开始拖动；`drag(...)` 按指针位置和拖动偏移更新位置；`endDrag()` 结束拖动。
- `reset()` 清除自定义位置并结束拖动；`isEmpty()`、`isDragging()`、`dragging()` 查询状态。
- `toMap()` 序列化位置；`load(map)` 清空旧位置，加载包含数值 `x`、`y` 的有效项并跳过无效项；`snapshot()` 返回不可修改的坐标快照。

`OverlayRenderer.loadLayout()` 首次调用时从 `AacPaths.home()/hud.json` 读取 UTF-8 JSON，并交给 `HudEditorState.load`。`layoutLoaded` 保证只读取一次。`saveLayout()` 将 `layoutState.toMap()` 通过 `Json.stringify(..., true)` 写回同一路径。下面的示例保存了水印、时钟和雷达的位置。

```json
{
  "watermark": { "x": 4, "y": 4 },
  "clock": { "x": 160, "y": 20 },
  "radar": { "x": 900, "y": 500 }
}
```

拖动时，`HudEditorState.place` 根据控件大小和屏幕尺寸限制坐标。绘制时，`OverlayRenderer.posOr` 直接使用已保存的 `x`、`y`，缺少对应 ID 时才采用默认位置。屏幕尺寸变化后，`posOr` 不会重新裁剪保存值。

独立的布局辅助方法 `HudWidgetLayout.resolveStored(...)` 只解析并裁剪保存值。`resolve(...)` 优先采用该结果。没有保存值时，它对 `arraylist`、`armor`、`radar` 按 `屏幕宽 - 控件宽 + defaultX` 计算横坐标，仅对 `keystrokes` 按 `屏幕高 - 控件高 + defaultY` 计算纵坐标，其余坐标直接取默认值，最后统一裁剪。实际绘制使用前述 `posOr`，因此底部控件的位置以文末示意图下的说明为准。

`HudRenderLayout` 提供不可变矩形 `Slot`，以及 `textLine`（文字行加水平留白）、`centeredTop`（顶部居中）、`bottomRight`（右下角留边）和 `listAboveBottomLeft`（从左下基准向上堆叠）等纯几何辅助方法。

### 新增纯逻辑模型

- `HudSnapModel` 是静态吸附辅助类，默认阈值 `THRESHOLD` 为 6。`snap(value, target, threshold)` 在阈值内返回目标；`snapX`、`snapY` 先把坐标限制在屏幕可见范围，再对齐相应轴的两侧边缘或中心；`position` 同时处理两轴，返回 `{x, y}`。这些方法返回单元素数组（或双元素位置数组），便于调用方取值。
- `HudDragModel` 保存一次拖动的控件 ID、起点和鼠标相对偏移。`begin(widgetId, widgetX, widgetY, mouseX, mouseY)` 开始拖动；`drag(mouseX, mouseY, widgetW, widgetH, screenW, screenH, snapThreshold)` 保留抓取偏移、限制在屏幕内并执行边缘/中心吸附，返回含 `x`、`y` 和 `moved` 的 `Result`；空闲时返回 `(0, 0, false)`。`end()` 结束拖动，`activeId()` 与 `dragging()` 查询状态。`HudSnapModel` 和 `HudDragModel` 是独立逻辑类；当前 OverlayRenderer 的交互仍由自身代码处理。
- `PotionTimingModel` 以 `(效果名, amplifier)` 为键，用毫秒绝对过期时间追踪最多 16 种效果。`add(name, amplifier, nowMillis, durationTicks)` 添加或延长效果（非正时长会移除该键）；`remainingTicks(...)` 返回向上取整的剩余 tick 数，缺失或过期时为 0；`lines(nowMillis, showDuration)` 清理过期项并按名称/等级排序生成文本行；`formatDuration(remainingMillis)` 格式化为 `分:秒`；另有按名称移除的 `remove`、`clear` 和 `size`。它是独立的计时/格式化模型。
- `NametagScaleModel` 的 `setRange` 和 `setDistances` 分别限制并排序缩放比例和距离的端点。ESP 绘制名称标签时只使用 `alpha(...)` 计算淡出系数。
- `HudSnapshot` 是可变的 HUD 数据快照，公开坐标、朝向、FPS、生命值、目标信息，以及启用模块、盔甲和药水文本列表。`setPosition` 更新坐标；`coordsLine`、`directionLine`、`fpsLine` 使用 `HudFormats` 格式化单项；`toLines(includeCoords, includeFps)` 按选项生成不可修改的显示行列表。它提供数据整理能力，不代表 OverlayRenderer 当前通过该类绘制所有控件。
- `HudVisibilityModel` 以不可修改的映射表维护 13 个 HUD 控件 ID 与门控模块 ID 的对应关系，并提供 `moduleFor`、`visible` 和 `allMappings` 查询。`OverlayRenderer.visibleWidgets` 使用 `visible` 统一生成控件可见性判断；游戏内模块关闭时隐藏对应控件，编辑器模式放行映射表中全部已知控件。映射表之外的未知控件在任何模式下均不可见。
- `HudClockModel` 可设置 12 小时制或 24 小时制、是否显示秒数，以及固定 UTC 偏移。`OverlayRenderer.clockText` 根据 `ClockModule` 的 `mode` 设置格式选项，并传入系统默认时区在该时刻的 UTC 偏移；`24H` 为 `HH:mm:ss`，`12H` 为带秒及 AM/PM 的 12 小时格式，`INTERVAL` 为 `HH:mm`。`ClockModule` 自身的 `timezone` 文本设置目前没有被渲染器采用。
- `RenderCullingModel` 提供距离范围和相机前方判断。`OverlayRenderer.espVisible` 在 `drawEsp` 中调用它，剔除超过 `ESP_RANGE`（64 格）或不在相机前方/近裁剪面以外的实体；之后仍由 `EspModel.projectBox` 判断投影框是否有效。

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
│ [watermark]              [target_info]           [arraylist] │
│ [coords]      [clock]                                [armor] │
│ [potions]     [reach_display]                                │
│ [compass]     [duel_info]                                    │
│               [friends]                                      │
│                                                              │
│ [keystrokes]                                         [radar] │
└──────────────────────────────────────────────────────────────┘
(0,H) 屏幕左下                                      屏幕右下 (W,H)
```

图示仅表示默认相对位置。`arraylist` 和 `armor` 按内容宽度靠右对齐，`target_info` 在顶部水平居中。`radar` 距右边和下边各 4 像素，`keystrokes` 的左上角位于 `(4, H - 80)`。保存的自定义坐标优先于默认值。
