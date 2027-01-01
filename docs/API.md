# AAC Core API

本文根据 `modules/aac-core` 源码整理。下面的 Java 签名保留源码中的类型、名称与参数顺序；省略实现体，不代表这些 API 都由 core 自身实现。

## 内置模块注册表

`dev.aac.core.modules.Modules.createAll()` 按固定顺序创建 99 个内置模块。`ids()` 按相同顺序返回模块 ID，`register(ModuleManager)` 将这些模块注册到管理器。`en_us.json` 与 `zh_cn.json` 各有 784 个顶层本地化键，键名完全一致。下表按 `createAll()` 的注册顺序分组，`no_click_delay` 归入 HUD。

| 分类 | 数量 | ID（注册顺序） |
|---|---:|---|
| COMBAT | 18 | `aim_assist`, `auto_clicker`, `hit_select`, `w_tap`, `velocity`, `no_hit_delay`, `reach`, `right_clicker`, `triggerbot`, `anti_bot`, `anti_fireball`, `backtrack`, `lag_range`, `jump_reset`, `auto_block`, `sprint_reset`, `auto_weapon`, `silent_aura` |
| MOVEMENT | 16 | `sprint`, `strafe`, `no_jump_delay`, `fake_lag`, `bridge_assist`, `scaffold`, `anti_afk`, `auto_pearl`, `block_in`, `timer`, `no_slow`, `anti_void`, `no_fall`, `safe_walk`, `blink`, `mlg` |
| RENDER | 25 | `fullbright`, `tracers`, `hitboxes`, `pitch_lock`, `chams`, `xray`, `storage_esp`, `item_esp`, `bed_plates`, `trajectories`, `freelook`, `nametags`, `clear_water`, `block_overlay`, `hit_color`, `inventory_blur`, `player_esp`, `block_esp`, `cape`, `search`, `anti_debuff`, `freecam`, `projectiles`, `spawner_finder`, `rearview` |
| INVENTORY | 14 | `auto_armor`, `auto_tool`, `throw_pot`, `auto_heal`, `auto_totem`, `auto_eat`, `chest_stealer`, `refill`, `auto_gap`, `inventory_cleaner`, `armor_switch`, `throw_debuff`, `auto_item`, `inventory_manager` |
| WORLD | 8 | `chat_spammer`, `fast_place`, `fastbreak`, `time_changer`, `weather_changer`, `auto_respawn`, `auto_reconnect`, `panic` |
| HUD | 18 | `target_indicator`, `potion_status`, `armor_status`, `text_gui`, `radar`, `compass`, `keystrokes`, `clock`, `coords_fps`, `reach_display`, `watermark`, `scoreboard`, `chat_filter`, `name_protect`, `friends`, `macros`, `duel_info`, `no_click_delay` |

## GameApi

`dev.aac.core.game.GameApi` 是模块访问客户端状态与执行少量操作的窄接口。普通抽象方法由游戏桥接实现；标为默认方法的能力可以由桥接覆盖，也可以沿用兼容性默认值。

| 方法 | 返回 | 说明 | 默认实现/桥接实现 |
|---|---|---|---|
| `boolean inGame()` | `boolean` | 客户端是否处于游戏中 | 无默认实现；桥接查询客户端状态 |
| `boolean inWorld()` | `boolean` | 玩家是否处于世界中 | 无默认实现；桥接查询世界/玩家状态 |
| `double playerX()` | `double` | 玩家 X 坐标 | 无默认实现；桥接读取玩家坐标 |
| `double playerY()` | `double` | 玩家 Y 坐标 | 无默认实现；桥接读取玩家坐标 |
| `double playerZ()` | `double` | 玩家 Z 坐标 | 无默认实现；桥接读取玩家坐标 |
| `float yaw()` | `float` | 当前 yaw | 无默认实现；桥接读写玩家旋转 |
| `float pitch()` | `float` | 当前 pitch | 无默认实现；桥接读写玩家旋转 |
| `void setYaw(float yaw)` | `void` | 设置 yaw | 无默认实现；桥接修改玩家旋转 |
| `void setPitch(float pitch)` | `void` | 设置 pitch | 无默认实现；桥接修改玩家旋转 |
| `float playerHealth()` | `float` | 玩家生命值 | 无默认实现；桥接读取玩家属性 |
| `int playerHurtTime()` | `int` | 玩家受伤计时，用于检测伤害边沿 | 无默认实现；桥接读取玩家状态 |
| `boolean isSprinting()` | `boolean` | 是否疾跑 | 无默认实现；桥接读取移动状态 |
| `void setSprinting(boolean sprinting)` | `void` | 设置疾跑状态 | 无默认实现；桥接写入移动状态 |
| `boolean attackKeyDown()` | `boolean` | 攻击键当前是否按下 | 无默认实现；桥接读取按键状态 |
| `boolean useKeyDown()` | `boolean` | 使用键当前是否按下 | 无默认实现；桥接读取按键状态 |
| `boolean forwardKeyDown()` | `boolean` | 前进键当前是否按下 | 无默认实现；桥接读取按键状态 |
| `boolean jumpKeyDown()` | `boolean` | 跳跃键当前是否按下 | 无默认实现；桥接读取按键状态 |
| `void leftClick()` | `void` | 执行左键点击 | 无默认实现；桥接发送点击 |
| `void rightClick()` | `void` | 执行右键点击 | 无默认实现；桥接发送点击 |
| `int fps()` | `int` | 当前 FPS | 无默认实现；桥接读取客户端帧率 |
| `long tickCount()` | `long` | 客户端 tick 计数 | 无默认实现；桥接读取计数 |
| `void chat(String text)` | `void` | 向本地聊天显示文本 | 无默认实现；测试环境可不操作 |
| `void notify(String text)` | `void` | 显示短暂屏幕通知 | 无默认实现；测试环境可不操作 |
| `default boolean isSneaking()` | `boolean` | 玩家是否潜行 | 默认 `false`；桥接可覆盖 |
| `default void setSneaking(boolean sneaking)` | `void` | 设置潜行 | 默认空操作；桥接可覆盖 |
| `default int selectedSlot()` | `int` | 当前快捷栏槽位（0..8） | 默认 `0`；桥接可覆盖 |
| `default void setSelectedSlot(int slot)` | `void` | 设置快捷栏槽位（0..8） | 默认空操作；桥接可覆盖 |
| `default void swing()` | `void` | 播放手臂挥动动画 | 默认空操作；桥接可覆盖 |
| `default void sendChat(String text)` | `void` | 向服务器发送聊天行 | 默认调用 `chat(text)`；桥接可覆盖 |
| `default long worldTime()` | `long` | 世界时间 tick；不可用时为 `-1` | 默认 `-1L`；桥接可覆盖 |
| `default void setWorldTime(long time)` | `void` | 设置客户端侧世界时间 | 默认空操作；桥接可覆盖 |
| `default int playerLevel()` | `int` | 玩家经验等级；不可用时为 `0` | 默认 `0`；桥接可覆盖 |
| `default boolean backKeyDown()` | `boolean` | 后退键当前是否按下 | 默认 `false`；桥接可覆盖 |
| `default void jump()` | `void` | 执行一次跳跃 | 默认空操作；桥接可覆盖 |

## AacModule 生命周期与钩子

`AacModule` 是模块基类。子类必须实现 `public abstract Category category()` 和 `public abstract String id()`；`nameKey()` / `descKey()` 分别按 `module.` + id + `.name`、`module.` + id + `.desc` 生成翻译键。

- `protected void onEnable()`：状态由关闭变为开启后调用，默认空实现。
- `protected void onDisable()`：状态由开启变为关闭后调用，默认空实现。
- `public void onTick(GameApi game)`：模块启用且玩家在世界中时的每客户端 tick 钩子。
- `public void onWorldJoin(GameApi game)`、`public void onWorldLeave(GameApi game)`：进入/离开世界钩子。
- `public void onAttack(GameApi game)`、`public void onDamage(GameApi game)`：检测到攻击/受伤事件时的钩子。
- `public final void setEnabled(boolean value)`：值未变化时直接返回；变化时先更新状态，再调用对应 enable/disable 钩子。`public final void toggle()` 反转状态。
- `public final int keybind()` / `public final void setKeybind(int key)`：读取/设置按键码；小于 `-1` 的输入归一为 `-1`。
- `protected final <T extends Setting> T add(T s)` 注册设置并返回原对象；同一模块内重复 id 或 null 会抛出 `IllegalArgumentException`。`setting(String settingId)` 查找设置，`settings()` 与 `settingsById()` 返回不可修改视图。
- `public final boolean showInHud()` / `public final void setShowInHud(boolean show)` 控制 HUD 显示标志；`public final void resetSettings()` 将所有已注册设置恢复默认值。

## Setting 工厂与类型

`Setting` 的 `Kind` 为 `BOOL`、`NUMBER`、`MODE`、`KEY`、`COLOR`、`TEXT`。工厂及实际签名如下：

| 工厂 | 类型与行为 |
|---|---|
| `public static Setting bool(String id, boolean def)` | 布尔值，默认 `def`。 |
| `public static Setting number(String id, double def, double min, double max, double step)` | 数值限制在 `[min, max]` 并按 `step` 对齐；`min > max` 抛出 `IllegalArgumentException`，非正 step 按 0 处理。 |
| `public static Setting mode(String id, int defIndex, String... modeNames)` | 模式索引；默认索引限制到有效范围，模式列表为空时索引为 0。 |
| `public static Setting key(String id, int defKey)` | LWJGL 按键码；`-1` 表示未绑定，小于 `-1` 归一为 `-1`。 |
| `public static Setting color(String id, int defArgb)` | ARGB 整数颜色。 |
| `public static Setting text(String id, String defText)` | 文本；null 默认值变为空字符串。 |

`public Setting visibleWhen(BooleanSupplier cond)` 设置可见条件并返回当前设置；`public boolean isVisible()` 在未设置条件时为 `true`，否则调用条件。类型化访问器/设值器为 `asBool()` / `setBool(boolean value)`、`asNumber()` / `setNumber(double value)`、`asInt()`、`asMode()` / `setMode(int index)` / `setMode(String modeName)` / `asModeName()`、`asKey()` / `setKey(int value)`、`asColor()` / `setColor(int argb)`、`asText()` / `setText(String value)`。模式索引和数字由 setter 限制到合法值；未知模式名不改当前值。

`public void writeTo(Map<String, Object> out)` 以 setting id 为键写出当前值：BOOL 写 `Boolean`、NUMBER 写 `Double`、MODE 写模式名字符串、KEY/COLOR 写 `Integer`、TEXT 写字符串。`public void readFrom(Map<String, Object> in)` 容忍 null map、缺失键和不匹配类型；MODE 接受字符串或数字索引，其他类型只接受对应的布尔/数字/字符串。`public void reset()` 恢复默认值；`public Setting copy()` 复制当前值与可见条件。

`Category` 枚举包含 `COMBAT`、`MOVEMENT`、`RENDER`、`WORLD`、`INVENTORY`、`HUD`；`id()` 返回稳定小写 id，`labelKey()` 返回 `category.` + id，`byId(String id)` 不区分大小写解析（未知或 null 返回 null），`ordered()` 返回声明顺序的不可修改列表。

## EventDetector 边沿事件

`public Events poll(GameApi game)` 每 tick 清空并更新同一个可变 `Events` 实例。`game == null` 时返回全 false；判断世界活动状态使用 `game.inGame() && game.inWorld()`，运行时异常按非活动处理。`inWorld` 从 false→true 产生 `worldJoin`，true→false 产生 `worldLeave`；活动世界内 `playerHurtTime()` 增大产生 `damaged`，`attackKeyDown()` 从 false→true 产生 `attacked`。离开世界会重置 hurt/attack 记忆；返回的事件对象在下一次 poll 时复用，调用方应及时读取字段。

`Events` 的公开字段是 `worldJoin`、`worldLeave`、`damaged`、`attacked`，`public boolean any()` 判断是否任一事件触发。`public boolean inWorld()` 返回上次 poll 记录的状态；`public void reset()` 清状态且不发事件。

## human 包

| 类 | 用途与关键方法签名 |
|---|---|
| `Rng` | 可复现随机源。`public Rng(long seed)`、`public Rng()`；`public double nextDouble()`、`public float nextFloat()`、`public long nextLong(long bound)`、`public double range(double min, double max)`、`public int rangeInt(int min, int max)`、`public double gaussian()`、`public double truncatedGaussian(double mean, double sd, double min, double max)`、`public boolean chance(double probability)`。 |
| `ClickTiming` | 生成带抖动与偶发微停顿的点击间隔。`public static long nextDelayNanos(long baseDelayNanos, double jitterPercent, Rng rng)`、`public static long[] burst(Rng rng, long baseDelayNanos, double jitterPercent, int count)`；嵌套 `CpsDistribution` 提供 `public CpsDistribution(double targetCps, double jitterPercent)`、`public long nextIntervalNanos(Rng rng)`、`public long nextIntervalNanos(Rng rng, double targetCps, double jitterPercent)`、`public double mean()`。 |
| `AimNoise` | 平滑分形噪声、缓动、反应延迟和 yaw/pitch 权重辅助。`public static double fractal1D(Rng rng, int seed, double t, int octaves)`、`public static double smoothStep(double from, double to, double t)`、`public static double smootherStep(double from, double to, double t)`、`public static double easeOutExpo(double t)`、`public static double humanResponseDelaySeconds(Rng rng, double baseSeconds, double spreadSeconds)`、`public static double pitchWeightedError(Rng rng, double yawError, double pitchError)`。 |
| `RotationPath` | 从起始到目标角度生成带缓动、轻微噪声/可能过冲的单段旋转轨迹。`public RotationPath(Rng rng, double yaw0, double pitch0, double yaw1, double pitch1, double speedDegPerSec, double smoothness)`、`public double[] sample(double secondsElapsed)`、`public boolean isFinished(double secondsElapsed)`、`public double durationSeconds()`、`public double[] target()`。 |
| `Jitter` | 随机扰动、角度环绕与数值限幅工具。`public static double gaussianJitter(Rng rng, double sigma, double maxAbs)`、`public static double randomSign(Rng rng)`、`public static double wrapDegrees(double deg)`、`public static double wrapAngleDifference(double from, double to)`、`public static double clamp(double v, double min, double max)`、`public static float clamp(float v, float min, float max)`。 |
| `MouseSensitivity` | 按 Minecraft 1.8.9 灵敏度曲线换算鼠标移动与旋转角度。`public static double fovScale(float sensitivity)`、`public static double degreesPerPixel(float sensitivity, int guiScale)`、`public static double pixelsForAngle(float sensitivity, int guiScale, double degrees)`、`public static float clampSensitivity(float s)`。 |
| `HumanProfile` | 预设 `LEGIT`、`BALANCED`、`AGGRESSIVE` 的瞄准速度/平滑度、点击抖动/最小间隔与反应延迟参数。getter：`public double aimSpeedDegPerSec()`、`public double aimSmoothness()`、`public double clickJitterPercent()`、`public double clickMinDelayMs()`、`public double responseSeconds()`、`public double responseSpreadSeconds()`。 |

## HUD 模型

| 类 | 用途与关键方法签名 |
|---|---|
| `HudFormats` | 纯格式化与限幅工具：`public static String formatCoords(double x, double y, double z)`、`public static String formatCoordsInteger(double x, double y, double z)`、`public static String formatFps(int fps)`、`public static String formatHours(long totalSeconds)`、`public static String formatClock(long epochMillis, String timeZoneId)`、`public static String direction(float yaw)`、`public static String formatDistance(double blocks)`、`public static String formatHealth(double hp)`、`public static String formatCps(double cps)`、`public static double clamp(double value, double min, double max)`。 |
| `KeystrokesModel` | 记录按键按下状态并按一秒窗口统计鼠标 CPS。`public KeystrokesModel()`、`public void press(Key key, boolean isDown, long nanoTime)`、`public void click(Key key, long nanoTime)`、`public void release(Key key)`、`public boolean isDown(Key key)`、`public double cps(Key key, long nanoTime)`、`public void reset()`；`Key` 为 `W`、`A`、`S`、`D`、`SPACE`、`LMB`、`RMB`。 |
| `TextGuiModel` | 把启用模块组织成文本 HUD 条目，并提供数量与宽度计算。`public TextGuiModel(boolean showCategory, boolean showCount, boolean reverse)`、`public void setShowCategory(boolean value)`、`public void setShowCount(boolean value)`、`public void setReverse(boolean value)`、`public List<Entry> entries(List<ModuleView> enabledModules)`、`public int count(List<Entry> entries)`、`public int width(List<Entry> entries, TextMeasurer measurer, int pad)`。 |
| `TargetInfoModel` | 跟踪目标命中、连击、受击与一秒 CPS，并构造显示行。`public void begin(String name)`、`public void onHit(long nanoTime)`、`public void onTakenDamage(long nanoTime)`、`public void end()`、`public Snapshot snapshot(long nanoTime)`、`public List<String> lines(Snapshot snapshot)`、`public void setTargetHealth(double hp)`；可用 `setShowHealth(boolean)`、`setShowArmor(boolean)`、`setShowDistance(boolean)`、`setShowCps(boolean)`、`setScale(double)` 调整显示。 |
| `ArmorStatusModel` | 按装备槽存储耐久并生成文本行。`public void set(Piece piece)`、`public void clear(Slot slot)`、`public void clearAll()`、`public int durability(Slot slot)`、`public int percent(Slot slot)`、`public int colorArgb(Slot slot)`、`public List<String> lines(boolean showPercent, boolean showBars)`；槽为 `HELMET`、`CHESTPLATE`、`LEGGINGS`、`BOOTS`。 |
| `PotionStatusModel` | 追踪药水效果、递减有限持续时间并生成按名称排序的行。`public void set(Effect effect)`、`public void tick(int ticks)`、`public void clear()`、`public List<String> lines(boolean showDuration)`、`public int count()`。 |
| `PotionColorModel` | 按药水效果 ID 提供稳定的不透明 ARGB 显示色，并支持十六进制文本及替换 alpha。`public static int colorFor(int potionId)`、`public static String colorHex(int potionId)`、`public static int withAlpha(int color, int alpha)`。 |
| `HudLayout` | 提供屏幕锚点放置、垂直堆叠与 GUI 像素吸附几何函数。`public static Box place(Anchor anchor, int screenW, int screenH, int width, int height, int offsetX, int offsetY)`、`public static Box center(int screenW, int screenH, int width, int height)`、`public static List<Box> stack(Anchor anchor, int screenW, int screenH, List<int[]> sizes, int gap, int offsetX, int offsetY)`、`public static double snapToPixel(double scaled, int guiScale)`；`Box` 提供 `right()`、`bottom()`、`contains(int px, int py)`。 |
| `NameTagsModel` | 生成名称及可选生命值/距离标签行。`public static List<String> tagLines(String name, double health, double maxHealth, double distance, boolean showHealth, boolean showDistance, double scale)`。 |
| `RadarModel` | 将世界坐标转换为雷达 blip 与屏幕圆内坐标。`public static Blip blip(String name, double playerX, double playerY, double playerZ, float playerYaw, double x, double y, double z, double maxRange, boolean player)`、`public static float[] blipPosition(Blip blip, float centerX, float centerY, float radius)`；超范围或无效输入的 blip 为 null。 |

## 桥接扩展方式

在游戏模块实现 `dev.aac.game.CoreBridge.Adapter`、`dev.aac.core.game.GameApi`，并在需要为 HUD 提供游戏数据时实现包级接口 `dev.aac.game.HudSource`。`CoreBridge.Adapter` 的方法为 `void install(Object minecraft)`、`void tick(Object minecraft)`、`default void renderOverlay(Object guiIngame)`、`default void onRenderBlock(Object blockState)`、`default void onRenderEntity(Object entity)`。`CoreBridge.install(Object)` 安装时在系统属性 `aac.chat`（`Function<String, Boolean>`）中注册本地命令处理器：它转调 `RootState.get().handleChatMessage(message)`，返回 true 时拦截该聊天消息；`GameRuntime.onHook(String, Object)` 将 `renderBlock` 和 `renderEntity` 分别转发到 `CoreBridge.renderBlock` / `renderEntity`，后两者对非空对象调用 Adapter 对应 hook。运行时还将 tick、clientRender 与 guiRender 转发给 bridge。

`GameApi` 的抽象方法应映射到对应客户端状态与操作；可选能力可覆盖默认实现。`HudSource` 提供 `void fillArmor(ArmorStatusModel model)`、`void fillPotions(PotionStatusModel model)`、`String targetName()`、`double targetHealth()`、`boolean hasTarget()`、`java.util.List<EspTarget> espTargets()`、`double eyeX()`、`double eyeY()`、`double eyeZ()`、`float cameraYaw()`、`float cameraPitch()`、`float fovDegrees()`。它在 `dev.aac.game` 中没有 `public` 修饰符，属于包级接口，因此实现类需位于同包。

`VanillaBridge` 与 `CbBridge` 均实现 `HudSource.fillArmor(ArmorStatusModel)` 和 `fillPotions(PotionStatusModel)`：对非 null 模型先清空已有数据，再从当前玩家装备和有效药水效果填充；玩家或底层数据不可用时保留空模型。`HudSource` 在 `dev.aac.game` 中没有 `public` 修饰符，属于包级接口，因此实现类需位于同包。

`CbBridge.fillArmor(ArmorStatusModel)` 已通过反射读取当前玩家的护甲数组，按 `BOOTS`、`LEGGINGS`、`CHESTPLATE`、`HELMET` 顺序写入 `ArmorStatusModel.Piece`，耐久值按最大耐久减损耗计算。`CbBridge.fillPotions(PotionStatusModel)` 已读取当前玩家的有效药水效果，只写入持续时间大于 0 的 `PotionStatusModel.Effect`，并将药水 id 映射为内置英文名称；传入 null、玩家不可用或字段读取失败时直接返回，模型保持已清空状态。

### 游戏侧 API

- **`dev.aac.game.CbBridge`**：CheatBreaker 1.8.9 的 `CoreBridge.Adapter`、`GameApi` 和 `HudSource` 实现。`public void install(Object minecraft)` 绑定客户端成员、设置 `CHEATBREAKER` 环境并安装根状态；`public void tick(Object minecraft)` 驱动 `RootState.tick()`；`public void renderOverlay(Object receiver)` 委托给 `OverlayRenderer`。除 `GameApi` 方法外，还实现 `fillArmor(ArmorStatusModel)`、`fillPotions(PotionStatusModel)`、`targetName()`、`targetHealth()`、`hasTarget()`、`espTargets()`、`eyeX()`、`eyeY()`、`eyeZ()`、`cameraYaw()`、`cameraPitch()`、`fovDegrees()`；当前实现无目标（`targetName()` 为 null、`targetHealth()` 为 `-1.0`、`hasTarget()` 为 false），`espTargets()` 从世界实体列表生成目标，视场角固定为 `70f`。
- **`dev.aac.game.GameRuntime`**：进程级游戏 hook 运行时，实现 `BiConsumer<String, Object>`。常量 `RUNTIME_KEY` 为 `aac.runtime`；`public static GameRuntime get()` 返回并注册进程级实例；`started()`、`ticks()`、`renders()`、`guiInputs()`、`overlays()`、`minecraft()`、`averageTickIntervalMs()`、`firstTickAtNanos()`、`lastTickAtNanos()` 提供运行统计；`setLogging(boolean)` 设置日志开关；`accept(String, Object)` 转调 `onHook(String, Object)`；`onHook` 处理 `renderBlock`、`renderEntity`、`clientTick`、`clientRender`、`guiInput`、`guiRender`；`startStats()` 幂等启动统计线程；`summary()` 返回单行运行摘要。
- **`dev.aac.game.OverlayRenderer`**：包级 HUD/ClickGUI 渲染器。包级构造器接收 Minecraft 对象、客户端类、类加载器、`NameResolver` 与 `HudSource`；包级 `void render(Object receiver)` 延迟绑定渲染成员、轮询输入、在世界中更新 HUD 模型并绘制界面。包级静态辅助方法包括 `static Predicate<String> visibleWidgets(ModuleManager modules, boolean editor)`、`static String clockText(long epochMillis)`、`static String clockText(long epochMillis, ClockModule clock)`、`static int radarSize(RadarModule radar)`、`static RadarModel.Blip radarBlip(RadarModule radar, boolean editor, EspTarget t, double px, double py, double pz, float yaw)`、`static boolean espVisible(float[] view, double dx, double dy, double dz)`、`static EspGeometry espGeometry(EspTracersModule tracers, PlayerEspModule players, EspTarget t)` 和 `static int nametagColor(NametagsModule tags, EspTarget t)`；这些成员无 `public` 修饰符，属于包级可见。`clockText` 按系统时区格式化时间；雷达方法计算尺寸与目标 blip；ESP 方法判断视野可见性及绘制类型；`nametagColor` 返回含距离渐隐 alpha 的颜色，无效或不可显示目标返回 0。`CbBridge.renderOverlay` 是它的游戏侧调用入口。

## 新增模型与工具（按包）

以下仅列出源码中存在的类；签名摘录公开关键方法，包名按实际源码位置标注。

### `dev.aac.core.human`

- **RotationUtil**：提供 yaw/pitch 角度规范化、坐标转视角及角差计算。`wrapYaw(float yaw)`、`wrapYawDelta(float delta)`、`clampPitch(float pitch)`、`yawForPosition(double fromX, double fromZ, double toX, double toZ)`、`pitchForPosition(double fromY, double toY, double horizontal)`、`angleGcd(float a, float b)`、`shortestDelta(float from, float to)`。
- **StrafeMath**：按 Minecraft yaw 约定计算水平加速度及带上限的空中移动。`accelerate(double motionX, double motionZ, double forward, double strafe, float yaw, double friction, double acceleration)`、`airAccelerate(double motionX, double motionZ, double forward, double strafe, float yaw, double speedCap)`。
- **MouseSensitivity**：按 1.8.9 灵敏度曲线换算每像素角度与目标角度所需像素数。`fovScale(float sensitivity)`、`degreesPerPixel(float sensitivity, int guiScale)`、`pixelsForAngle(float sensitivity, int guiScale, double degrees)`、`clampSensitivity(float s)`。

### `dev.aac.core.util`

- **ChatFormat**：处理 Minecraft 聊天格式码，支持剥除格式/颜色并读取颜色。`stripFormatting(String s)`、`stripColor(String s)`、`codeColor(char code)`、`lastColorHex(String s)`。
- **ColorUtil**：打包、解析、格式化及插值 ARGB 颜色。`argb(int a, int r, int g, int b)`、`red(int argb)`、`green(int argb)`、`blue(int argb)`、`alpha(int argb)`、`withAlpha(int argb, int alpha)`、`lerp(int fromArgb, int toArgb, float t)`、`parseHex(String hex)`、`toHex(int argb)`、`multiplyAlpha(int argb, float factor)`。

### HUD（`dev.aac.core.modules.hud` 与 `dev.aac.core.hud`）

- **`dev.aac.core.modules.hud.ScoreboardModel`**：保存至多 15 条记分板文本并提供只读行快照及宽度计算。`setLines(List<String> values)`、`lines()`、`size()`、`isEmpty()`、`lineAt(int index)`、`width(TextGuiModel.TextMeasurer measurer)`、`clear()`。
- **`dev.aac.core.hud.ScoreboardParser`**：将原始记分板行解析为模型，并可提取行侧边数字。`parse(List<String> rawLines, boolean stripColors)`、`sideNumber(String line)`。
- **`dev.aac.core.modules.hud.CompassModel`**：计算八方位标签、相对 yaw、罗盘标记位置和朝向标题。`cardinal(float yaw)`、`relativeYaw(float playerYaw, float targetYaw)`、`markerPosition(float playerYaw, float targetYaw, float width)`、`header(float yaw)`。
- **`dev.aac.core.modules.hud.CoordsFpsModel`**：按坐标、朝向和 FPS 显示选项生成 HUD 文本行。`setShowCoords(boolean value)`、`setShowFps(boolean value)`、`setShowDirection(boolean value)`、`lines(double x, double y, double z, float yaw, int fps)`。
- **`dev.aac.core.modules.hud.ReachDisplayModel`**：记录最近攻击距离并生成可淡出的距离行。`onAttack(double distance, long nanoTime)`、`tick(long nanoTime)`、`line(long nanoTime)`、`reset()`、`setShowSeconds(boolean value)`、`setFadeSeconds(double value)`。
- **`dev.aac.core.hud.WatermarkModel`**：按显示选项生成客户端名称、FPS、延迟和时间行。`setShowName(boolean value)`、`setShowFps(boolean value)`、`setShowPing(boolean value)`、`setShowTime(boolean value)`、`lines(String clientName, int fps, int ping, long epochMillis, String timeZoneId)`。
- **`dev.aac.core.hud.KeystrokesLayout`**：生成按键方框布局并查询按键是否按下。`boxes(int originX, int originY, int keySize, int gap)`、`isPressed(KeystrokesModel.Key key, KeystrokesModel model)`；嵌套 `KeyBox` 的构造器为 `KeyBox(String label, int x, int y, int width, int height)`。
- **`dev.aac.core.modules.hud.CapeModel`**：根据披风枚举、自定义地址及鞘翅状态决定贴图地址和启用状态。`textureUrl(Cape cape, String customUrl)`、`isEnabled(Cape cape, boolean elytra)`。

### inventory（`dev.aac.core.inventory` 与 `dev.aac.core.modules.inventory`）

- **`dev.aac.core.inventory.InventorySlots`**：提供容器槽位分类、快捷栏容器槽映射、位置及距离计算。`isHotbar(int slot)`、`isMainInventory(int slot)`、`isArmor(int slot)`、`containerSlotForHotbar(int hotbarIndex)`、`hotbarCenter(int index, double screenX, double screenY, double slotPx)`、`distanceToSlot(int slot, int currentSlot)`。
- **`dev.aac.core.modules.inventory.InventoryCleanerModel`**：分析物品条目并按每类保留数量计算待丢弃槽位。`slotsToDrop(List<Entry> entries, int keepCountPerType)`、`analyze(List<Entry> entries, int keepCountPerType)`；嵌套 `Entry` 构造器为 `Entry(int slot, String name, int count, boolean keep, boolean trash)`。
- **`dev.aac.core.modules.inventory.ArmorEvaluator`**：为护甲评分、比较候选装备并生成最佳套装或升级计划。`score(Item item)`、`isBetter(Item candidate, Item current)`、`compare(Item a, Item b)`、`bestLoadout(List<Item> items)`、`upgradePlan(Map<Slot, Item> equipped, List<Item> inventory)`。

### render（`dev.aac.core.modules.render` 与 `dev.aac.core.render`）

- **`dev.aac.core.modules.render.CameraMath`**：构造视线向量、视图/透视矩阵并执行矩阵向量变换。`lookVector(float yaw, float pitch)`、`viewMatrix(double eyeX, double eyeY, double eyeZ, float yaw, float pitch)`、`perspective(float fovDegrees, float aspect, float near, float far)`、`multiply(float[] a, float[] b)`、`transform(float[] m, double x, double y, double z)`。
- **`dev.aac.core.modules.render.EspModel`**：构造实体包围盒并投影为屏幕矩形，也支持示踪线和距离着色。`entityBox(double x, double y, double z, double width, double height)`、`projectBox(double x, double y, double z, double width, double height, float[] modelView, float[] projection, int screenW, int screenH)`、`tracerLine(float screenW, float screenH, int targetX, int targetY)`、`colorForDistance(double distance, int nearColor, int farColor, double maxDistance)`。
- **`dev.aac.core.modules.render.BlockEspModel`**：从候选方块中查找最近目标、投影方块并判断矩形可见性。`nearest(int playerBlockX, int playerBlockY, int playerBlockZ, List<Block> candidates, double maxDistance)`、`projectBlock(int x, int y, int z, float[] modelView, float[] projection, int screenW, int screenH)`、`colorForBlock(double distance, int nearColor, int farColor, double maxDistance)`、`isVisible(EspModel.ScreenRect rectangle, int screenW, int screenH)`。
- **`dev.aac.core.modules.render.XrayModel`**：规范化方块 id，并根据透视开关和方块透明性判断是否显示。`isVisible(String blockName, boolean isOpaqueBlock, boolean xrayEnabled)`、`normalizeId(String raw)`。
- **`dev.aac.core.modules.render.BoxOutlineModel`**：从实体盒生成角点、边线段及投影线段。`corners(EspModel.EntityBox box)`、`edges()`、`edgeSegments(EspModel.EntityBox box)`、`projectEdgeSegments(EspModel.EntityBox box, float[] modelView, float[] projection, int screenW, int screenH)`。
- **`dev.aac.core.render.ProjectileModel`**：按初始位置、速度及步进参数模拟箭矢轨迹。`arrow(double x, double y, double z, double vx, double vy, double vz, int maxTicks, double step)`。
- **`dev.aac.core.modules.render.TrajectoryModel`**：按给定重力模拟抛射物轨迹。`simulate(double x, double y, double z, double vx, double vy, double vz, double gravity, int maxTicks, double step)`。
- **`dev.aac.core.modules.render.RenderMath`**：提供向量插值、投影、包围盒扩展、距离和视锥判断。`interpolate(Vec3 prev, Vec3 cur, float partialTicks)`、`project(Vec3 point, float[] modelView, float[] projection, int viewportX, int viewportY, int viewportWidth, int viewportHeight)`、`projectIdentity(Vec3 point, int viewportWidth, int viewportHeight)`、`expandBox(float minX, float minY, float minZ, float maxX, float maxY, float maxZ, float amount)`、`distance(Vec3 a, Vec3 b)`、`inFrustum(float[] clip)`。

### `dev.aac.core.modules.render`

- **SilentAuraModel**：按视角、距离和视场角从目标中选择候选，并判断是否满足攻击距离。`pick(Target[] targets, double eyeX, double eyeY, double eyeZ, float yaw, float pitch, double range, double fovDegrees)`、`shouldAttack(Target target, double distance, double range)`。
- **ChamsModel**：根据渲染类型决定可见/遮挡颜色、纹理和叠加通道，并生成渐变色。`visibilityColor(RenderType type, boolean visible, int visibleColor, int hiddenColor)`、`useTexture(RenderType type)`、`overlayPass(RenderType type)`、`gradient(int fromArgb, int toArgb, int count)`。
- **StorageEspModel**：匹配允许显示的储物方块 id，并提供示踪颜色和默认距离。`matches(String blockId, Set<String> allowed)`、`tracerColor(String blockId)`、`defaultDistance()`。
- **ItemEspModel**：规范化物品 id，并依据显示选项及珍贵物品集合决定是否显示。`shouldShow(String itemId, boolean showAllItems, boolean onlyValuable)`、`normalize(String raw)`。
- **BedPlatesModel**：统计床附近防御材料并生成床位摘要。`analyze(List<Bed> beds, List<String> nearbyBlockNames)`、`summary(Defense d)`；嵌套 `Defense` 提供 `total()`。

### `dev.aac.core.ui`

- **ClickGuiState**：维护 ClickGUI 的开关、分类、搜索、选中模块及滚动状态，并计算可见模块/设置。`setOpen(boolean open)`、`toggleOpen()`、`selectCategory(Category c)`、`cycleCategory(int delta)`、`setSearch(String q)`、`visibleModules(List<AacModule> all)`、`visibleSettings(AacModule module, int rowsPerPage)`、`cycleModule(List<AacModule> list, int delta)`。
- **HudEditorState**：维护 HUD 组件位置、拖拽状态，并支持位置序列化与加载。`position(String widgetId)`、`place(String widgetId, int x, int y, int widgetW, int widgetH, int screenW, int screenH)`、`beginDrag(String widgetId, int px, int py, int defX, int defY, int widgetW, int widgetH)`、`drag(int px, int py, int widgetW, int widgetH, int screenW, int screenH)`、`endDrag()`、`toMap()`、`load(Map<String, Object> in)`、`snapshot()`。
- **HudWidgetRegistry**：按稳定顺序提供 HUD 组件定义、id 查找和 id 列表。`all()`、`byId(String id)`、`ids()`。
- **HudWidgetLayout**：解析已保存或锚点默认的组件坐标，并将位置限制在屏幕范围。`resolve(String widgetId, int defaultX, int defaultY, int width, int height, int screenW, int screenH, HudEditorState stored)`、`resolveStored(HudEditorState stored, String widgetId, int width, int height, int screenW, int screenH)`。

## 其他新增模块与模型

### `dev.aac.core.modules`

- **`PlayerEspModule`**：按实体类型和距离筛选 ESP 绘制目标，并提供方框、轮廓与颜色设置。 `public boolean shouldDraw(boolean isPlayer, double distance)`、`public boolean drawBox()`、`public boolean drawOutline()`、`public int color()`、`public double distance()`。
- **`BlockEspModule`**：按距离和概率筛选方块，并提供轮廓、填充、颜色与绘制数量上限。 `public boolean shouldDraw(double distance)`、`public int maxBlocks()`、`public boolean drawOutline()`、`public boolean drawFill()`、`public int color()`、`public void setRngForTests(Rng rng)`。
- **`SilentAuraModule`**：在不改变玩家视角的情况下，按目标类型、距离、视场角、冷却与概率判断是否可攻击单个候选目标。 `public boolean shouldAttack(String name, double x, double y, double z, double health, boolean isPlayer, double eyeX, double eyeY, double eyeZ, float yaw, float pitch, GameApi game)`、`public void onWorldLeave(GameApi game)`、`public void setRngForTests(Rng rng)`。
- **`CompassModule`**：为 HUD 罗盘生成朝向标题和目标标记位置，并提供条形模式与标记显示选项。 `public String header(float yaw)`、`public float[] marker(float playerYaw, float targetYaw, float width)`、`public boolean isBar()`、`public boolean showMarkers()`。
- **`KeystrokesModule`**：为按键 HUD 提供可省略空格键的布局、颜色和 CPS 显示选项。 `public List<KeystrokesLayout.KeyBox> boxes(int originX, int originY, int keySize, int gap)`、`public int color()`、`public boolean showCps()`。
- **`ClockModule`**：按配置的时区和显示格式生成 HUD 时钟文本，并提供显示缩放值。 `public String line(long epochMillis)`、`public double scale()`。
- **`CoordsFpsModule`**：按设置生成坐标、朝向和 FPS 的 HUD 文本行，并提供文字颜色。 `public List<String> lines(double x, double y, double z, float yaw, int fps)`、`public int color()`。
- **`ReachDisplayModule`**：记录最近一次攻击距离并生成可附带经过时间的 HUD 文本，调用 line() 不会自动清除超时记录。 `public void onAttack(double distance, long nanoTime)`、`public String line(long nanoTime)`、`public int color()`。
- **`InventoryCleanerModule`**：按每类保留数量、丢弃概率和冷却筛选待丢弃的背包槽位。 `public int[] slotsToDrop(List<InventoryCleanerModel.Entry> entries)`、`public void onTick(GameApi game)`、`public void onWorldLeave(GameApi game)`、`public void setRngForTests(Rng rng)`。
- **`WatermarkModule`**：按完整或精简模式生成水印文本，精简模式只显示客户端名称。 `public List<String> lines(int fps, int ping, long epochMillis, String timeZoneId)`。
- **`ScoreboardModule`**：启用时按颜色处理设置解析原始记分板行，禁用时返回空模型。 `public ScoreboardModel parse(List<String> rawLines)`。
- **`SafeWalkModule`**：玩家在地面时，沿传入的 yaw 探测前方落脚点下方是否有支撑，以判断是否应潜行。 `public boolean shouldSneak(boolean onGround, double x, double y, double z, float yaw, SafeWalkModel.SolidCheck check, GameApi game)`。
- **`CapeModule`**：根据披风来源和鞘翅状态决定是否显示披风并提供贴图地址。 `public String textureUrl(boolean elytra)`、`public boolean isEnabled(boolean elytra)`。
- **`SearchModule`**：按方块 ID 列表、距离和概率筛选高亮目标，并提供方框与示踪线模式。 `public boolean matches(String blockId)`、`public boolean shouldShow(String blockId, double blockDistance)`、`public boolean drawBox()`、`public boolean drawTracer()`、`public void setRngForTests(Rng source)`。
- **`AntiDebuffModule`**：判断负面状态效果是否应隐藏，并提供配置的着色值。 `public boolean shouldHide(String effectName, boolean isPositive)`、`public int tint()`。
- **`AntiBotModel`**：按指定模式和实体观测属性判断目标是否为机器人。 `public static boolean isBot(EntityInfo e, String mode, boolean requireArmor, boolean requirePing, boolean requireValidName)`、`public EntityInfo(String name, double x, double y, double z, int ticksExisted, boolean hasArmor, boolean hasPing, boolean validName, boolean duplicateName)`。

### `dev.aac.core.modules.hud`

- **`HudSnapshot`**：保存可变的 HUD 状态，并按选项输出坐标、朝向与 FPS 文本。 `public void setPosition(double x, double y, double z)`、`public String coordsLine()`、`public String directionLine()`、`public String fpsLine()`、`public List<String> toLines(boolean includeCoords, boolean includeFps)`。

### `dev.aac.core.modules.render`

- **`EspRender`**：根据屏幕矩形计算 ESP 边框、示踪线和血条的屏幕坐标。 `public static List<Line> boxLines(EspModel.ScreenRect r)`、`public static Line tracer(float screenW, float screenH, EspModel.ScreenRect r)`、`public static float[] healthBar(EspModel.ScreenRect r, double health, double maxHealth, float offset)`、`public Line(float x1, float y1, float x2, float y2)`。

### `dev.aac.core.ui`

- **`HudRenderLayout`**：为单行文本、顶部居中项、右下角项和左下角向上堆叠的列表计算 HUD 矩形。 `public static Slot textLine(int x, int y, int textWidth, int lineHeight)`、`public static Slot centeredTop(int screenW, int width, int height, int y)`、`public static Slot bottomRight(int screenW, int screenH, int width, int height, int margin)`、`public static List<Slot> listAboveBottomLeft(int x, int bottomY, int width, int height, int gap, int count)`、`public Slot(int x, int y, int width, int height)`。

### `dev.aac.core.hud`

- **`WatermarkModel`**：按显示选项生成包含客户端名称、FPS、延迟和时间的只读水印文本列表。 `public void setShowName(boolean value)`、`public void setShowFps(boolean value)`、`public void setShowPing(boolean value)`、`public void setShowTime(boolean value)`、`public List<String> lines(String clientName, int fps, int ping, long epochMillis, String timeZoneId)`。
- **`KeystrokesLayout`**：计算 HUD 中键盘与鼠标按键的矩形布局，并从模型查询按下状态。 `public static List<KeyBox> boxes(int originX, int originY, int keySize, int gap)`、`public static boolean isPressed(KeystrokesModel.Key key, KeystrokesModel model)`、`public KeyBox(String label, int x, int y, int width, int height)`。
- **`ScoreboardParser`**：保留至多 15 条非空记分板行，可去除格式码并提取末尾冒号后的数字。 `public static ScoreboardModel parse(List<String> rawLines, boolean stripColors)`、`public static String sideNumber(String line)`。

## 新增注册模块与模型

以下清单按源码目录列出模块和模型；仅记录源码确实存在的公开能力。

| 包与类 | 源码行为 / 公开接口 |
|---|---|
| `dev.aac.core.modules.AimAssistModule` | 注册 ID `aim_assist`；目标选择设置 `switch_margin` 默认 1.0（范围 0..10，步长 0.5）和 `sticky_ticks` 默认 8（范围 0..100，步长 1）。候选目标模式下，若当前目标仍在候选中、距离不超过最近候选距离加切换余量，且距上次切换的 tick 数小于粘滞 tick 数，则保留当前目标；否则选择最近的有效候选。候选列表为空、ID/距离列表长度不一致或没有有效候选时，`selectTargetSticky` 返回当前 ID；有效候选要求 ID 非空白且距离为非负有限值。提供 `setTargetProvider(TargetProvider)`、`setCandidateProvider(CandidateProvider)`、`selectTargetSticky(String, double, List<String>, List<Double>, long)`、`currentError()`。 |
| `dev.aac.core.modules.NoClickDelayModule` | 注册 ID `no_click_delay`，分类为 `Category.HUD`；配置点击 CPS 范围和延迟开关。`setRngForTests(Rng)`、`canClick(long nanoTime)`、`onClick(long nanoTime)`、`clicksUntilNext(long nanoTime)`。 |
| `dev.aac.core.modules.DuelInfoModule` | 注册 ID `duel_info`，分类为 HUD；`begin(String youName, String enemyName)`、`setHealth(double you, double enemy)`、`lines()`、`reset()`。 |
| `dev.aac.core.modules.CooldownTrackerModel` | 按字符串键分别跟踪冷却时间，单位为客户端 tick。`public boolean ready(String key, long nowTick, int cooldownTicks)` 检查是否可用，返回 `true` 时记录当前 tick。`public boolean isOnCooldown(String key, long nowTick, int cooldownTicks)` 和 `public long remaining(String key, long nowTick, int cooldownTicks)` 只查询冷却状态和剩余 tick 数。`public void reset(String key)` 清除一个键的记录，`public void clear()` 清除全部记录，`public int size()` 返回已记录的键数。 |
| `dev.aac.core.modules.combat.ClickDelayModel` | 在配置的 CPS 范围内记录并判断随机点击冷却。`setRange(int, int)`、`min()`、`max()`、`setEnabled(boolean)`、`enabled()`、`setRngForTests(Rng)`、`reset()`、`clicksUntilNext(long)`、`canClick(long)`、`onClick(long)`。 |
| `dev.aac.core.modules.combat.AimAngleModel` | `public static double[] anglesTo(double eyeX, double eyeY, double eyeZ, double targetX, double targetY, double targetZ)` 根据眼部和目标坐标返回 `[yaw, pitch]`，两点重合时返回 `[0, 0]`。`public static double angleTo(double fromYaw, double fromPitch, double toYaw, double toPitch)` 计算两个视线方向的夹角，单位为度。`public static boolean inFov(double fromYaw, double fromPitch, double toYaw, double toPitch, double fovDegrees)` 接收完整视场角，夹角不超过其一半时目标在视野内。视场角小于等于 0 时返回 `false`，达到 360 度时返回 `true`。 |
| `dev.aac.core.modules.combat.ReachDistanceModel` | 计算攻击距离与有效范围。`public static double distance(double x1, double y1, double z1, double x2, double y2, double z2)` 计算两点间的直线距离，`public static double eyeToTarget(double eyeX, double eyeY, double eyeZ, double targetX, double targetY, double targetZ, double targetWidth, double targetHeight)` 计算眼睛到目标包围盒最近点的距离。`public static boolean inReach(double distance, double reach)` 判断距离是否在范围内。`public static double effectiveReach(double baseReach, double extra)` 将基础距离限制在 `[1.5, 8]`，额外距离限制在 `[0, 3]`，总距离最多为 8。`public static double scaleByDistance(double baseReach, double distance, double falloffStart, double minReach)` 在超过 `falloffStart` 后线性缩短有效距离，最低值由 `minReach` 限定。 |
| `dev.aac.core.modules.combat.TargetSwitchModel` | 按距离选择目标，并在切换后短暂保留新目标。`public void setStickyTicks(int ticks)` 设置保留时长，`public void setSwitchMargin(double margin)` 设置距离余量。`public String select(String currentId, double currentDistance, List<String> candidateIds, List<Double> candidateDistances, long tick)` 在保留期内仍会检查当前目标。若它仍在有效候选中，且 `currentDistance` 不超过最近候选的距离加上余量，就继续保留它。其他情况下选择最近的有效候选，若没有有效候选则返回 `currentId`。`public void reset()` 只清除上次切换时间。 |
| `dev.aac.core.modules.hud.PotionTimingModel` | 按到期时间跟踪药水效果并生成排序后的文本行。`add(String, int, long, int)`、`remainingTicks(String, int, long)`、`formatDuration(long)`、`lines(long, boolean)`、`remove(String)`、`clear()`、`size()`。 |
| `dev.aac.core.modules.hud.NametagScaleModel` | 根据距离计算名称标签缩放和渐隐透明度。`setRange(double, double)`、`setDistances(double, double)`、`scale(double)`、`alpha(double, int, int)`。 |
| `dev.aac.core.modules.inventory.InventorySortModel` | 按物品类别、名称、数量和耐久排序，并计划超出保留数量的重复物品。`priority(Item)`、`sort(List<Item>)`、`dropPlan(List<Item>, int)`；嵌套 `Item` 保存名称、类别、数量和耐久百分比。 |
| `dev.aac.core.modules.inventory.ChestLootModel` | 按价值、垃圾物品选项、空槽和数量上限判断是否收取物品。`setTakeJunk(boolean)`、`setMinValue(int)`、`setMaxSlots(int)`、`shouldTake(String, int, int, int)`、`taken()`、`reset()`。 |
| `dev.aac.core.modules.render.BlockEspCollectModel` | 按方块白名单、距离和数量上限，以最近优先顺序收集方块命中。`public void setWhitelist(String commaSeparated)`、`public void setMaxBlocks(int n)`、`public void setMaxDistance(double d)`、`public boolean matches(String blockId)`、`public List<Hit> collect(List<Block> blocks, double px, double py, double pz)`；嵌套 `Block(String id, int x, int y, int z)` 保存方块坐标与 id，`Hit(Block block, double distance)` 保存方块和距离。 |
| `dev.aac.core.modules.render.RenderCullingModel` | 提供欧氏距离范围、相机视空间和前向判断，以及数量限幅。`public static boolean inRange(double dx, double dy, double dz, double maxDistance)`、`public static double[] viewSpace(float[] view, double x, double y, double z, double cx, double cy, double cz)`、`public static boolean inFront(double vz, double near)`、`public static boolean visible(float[] view, float[] proj, double x, double y, double z, double cx, double cy, double cz, double near, double maxDistance)`、`public static int cap(int requested, int max)`；`visible` 当前只使用 `view`、距离和 `near` 判断，不读取 `proj`。 |
| `dev.aac.core.modules.render.SkeletonModel` | 生成简化人形骨骼段及骨骼颜色。`humanoid(double, double, double, double)`、`boneColor(String)`；嵌套 `Bone` 表示线段。 |
| `dev.aac.core.modules.hud.CrosshairSpreadModel` | 按移动、潜行和攻击冷却计算准星扩散及线段偏移。`setBase(double)`、`setMoveFactor(double)`、`setAttackPenalty(double)`、`setMax(double)`、`spread(boolean, boolean, int)`、`lineOffsets(double)`。 |
| `dev.aac.core.modules.hud.DuelInfoModel` | 保存双方名称、生命值与显示选项并生成对战文本行。`begin(String, String)`、`setHealth(double, double)`、`setShowHealth(boolean)`、`lines()`。 |
| `dev.aac.core.modules.hud.ChatFilterModel` | 管理过滤词并判断或替换匹配消息。`setWords(List<String>)`、`words()`、`addWord(String)`、`matches(String)`、`filter(String)`。 |
| `dev.aac.core.modules.hud.MacroModel` | 管理名称、命令和按键码组成的宏，支持按键查找与文本展开。`add(String, String, int)`、`all()`、`byKey(int)`、`remove(String)`、`expand(String)`、`clear()`。 |
| `dev.aac.core.modules.hud.NameProtectModel` | 将真实名称替换为别名，支持单行和多行文本。`setRealName(String)`、`setAlias(String)`、`protect(String)`、`protectAll(List<String>)`、`realName()`、`alias()`。 |
| `dev.aac.core.modules.hud.NotificationsModel` | 管理带持续时间的通知条目。`setDurationMillis(long)`、`push(String, long)`、`active(long)`、`size()`、`clear()`；嵌套 `Toast` 表示通知。 |
| `dev.aac.core.modules.hud.ScoreboardParserModel` | 清理颜色码、解析至多 15 条非空记分板行、提取末尾冒号后的整数，并按字符数截取文本。`public static String stripColor(String text)`、`public static List<String> parseLines(String rawScoreboardText)`、`public static int parseScore(String line)`、`public static String trimToWidth(String text, int maxChars)`；解析失败的分数返回 `Integer.MIN_VALUE`。 |
| `dev.aac.core.modules.hud.TargetIndicatorModel` | 配置目标生命值、距离、方向显示与缩放，并构造指示器数据。`setShowHealth(boolean)`、`setShowDistance(boolean)`、`setShowDirection(boolean)`、`setScale(double)`、`build(String, double, double, double)`。 |
| `dev.aac.core.modules.movement.BlinkModel` | 管理限时、限量的待发送包时间队列。`setWindowMillis(int)`、`setMaxPackets(int)`、`windowMillis()`、`maxPackets()`、`onPacket(long)`、`due(long)`、`isFlushing()`、`pending()`、`clear()`。 |
| `dev.aac.core.modules.movement.TimerCalculationModel` | 按速度倍率换算毫秒数。`public void setRange(double minimum, double maximum)` 设置倍率范围，上下限均限制在 `[0.1, 20]`。`public void setSpeed(double value)` 和 `public double speed()` 分别设置和读取倍率。`public int[] adjust(int baseMillis, int remainder)` 将上次的余数加到基础时长后除以倍率，返回 `[调整后的毫秒数, 新余数]`，余数由调用方传入下一次计算。`public int adjustedMillis(int baseMillis, int accumulatedRemainder)` 只返回调整后的毫秒数。 |
| `dev.aac.core.state.BindManager` | `conflicts()` 返回当前冲突，按按键码升序排列；每项的模块 ID 按字典序排列且不可修改。`wouldConflict(String moduleId, int keyCode)` 检查是否有另一个模块已使用该正按键码，不修改绑定；按键码非正、模块 ID 为 null 或空白时返回 false。 |
| `dev.aac.core.state.KeybindConflictModel` | 从模块 ID 到按键码的映射计算冲突，忽略 null、空 ID、null 按键和非正按键码。`public List<Conflict> conflicts(Map<String, Integer> keybinds)`、`public List<String> conflictingModules(Map<String, Integer> keybinds)`、`public boolean hasConflict(Map<String, Integer> keybinds, String moduleId, int keyCode)`；嵌套 `Conflict(int keyCode, List<String> moduleIds)` 暴露按键码与按字典序排序的不可修改 `moduleIds`。 |
| `dev.aac.core.state.KeyChordModel` | 保存最多四个不重复的正按键码，判断组合键状态、匹配当前按键集合并格式化标签。`public void addKey(int keyCode)`、`public void removeKey(int keyCode)`、`public void clear()`、`public List<Integer> keys()`、`public boolean isPressed(IntPredicate keyDown)`、`public boolean matches(int[] currentKeys)`、`public String label(IntFunction<String> keyName)`、`public static String format(int[] keyCodes, IntFunction<String> keyName)`；`MAX_KEYS` 为 `public static final int` 常量。 |
| `dev.aac.core.modules.render.AngleMathModel` | 处理角度和插值，角度单位为度。`public static double wrapDegrees(double degrees)` 和 `public static double wrapYaw360(double yaw)` 分别将角度归一化到 `[-180, 180)` 和 `[0, 360)`。`public static double clampPitch(double pitch)` 将俯仰角限制在 `[-90, 90]`。`public static double shortestDelta(double from, double to)` 返回带符号的最短角差。`public static double lerpAngle(double from, double to, double t)` 沿最短路径插值，`public static double lerp(double a, double b, double t)` 对普通数值做线性插值，二者都将 `t` 限制在 `[0, 1]`。`public static int toDirection(double yaw)` 返回最近的方位，`0..3` 依次对应南、西、北、东。 |
| `dev.aac.core.modules.render.BlockFaceModel` | 提供六个方块面的方向常量、偏移、相对面、法线映射、面中心及相邻放置坐标。`public static int[] faceOffset(int face)`、`public static int opposite(int face)`、`public static int faceFromNormal(double x, double y, double z)`、`public static double[] faceCenter(int blockX, int blockY, int blockZ, int face)`、`public static int[] placeAgainst(int targetX, int targetY, int targetZ, int face)`；`DOWN`、`UP`、`NORTH`、`SOUTH`、`WEST`、`EAST` 均为 `public static final int`。 |
| `dev.aac.core.modules.render.LookVectorModel` | 按 Minecraft yaw/pitch 约定计算单位视线向量，并提供向量加法、缩放、点间距离和站立/潜行眼部坐标。`public static double[] look(float yawDegrees, float pitchDegrees)`、`public static double[] add(double[] a, double[] b)`、`public static double[] scale(double[] v, double f)`、`public static double distance(double x1, double y1, double z1, double x2, double y2, double z2)`、`public static double[] eyePos(double playerX, double playerY, double playerZ, boolean sneaking)`。 |
| `dev.aac.core.modules.render.FovModel` | `public void setBaseFov(float f)` 设置基础视场角，`public float normalizeFovSetting(float raw)` 将设置值限制在 `[30, 110]` 度。`public void setSprintBonus(float f)` 设置疾跑加成。`public float resolve(boolean sprinting, boolean sneaking, float speedPercent)` 在疾跑时加上该值，潜行时减去该值的一半，结果限制在 `[30, 130]` 度。当前速度系数为 0，`speedPercent` 不影响结果。`public double horizontalFovDegrees(float verticalFov, double aspect)` 按宽高比将垂直视场角换算为水平视场角。 |
| `dev.aac.core.modules.render.RayTraceModel` | `public static Hit trace(double startX, double startY, double startZ, double dirX, double dirY, double dirZ, double maxDistance, BlockTester tester)` 先将方向向量归一化，再沿射线逐格调用 `BlockTester.isSolid(int x, int y, int z)`，最多前进 1024 步，返回距离上限内首次命中的实心方块，未命中时返回 `null`。`public Hit(int x, int y, int z, int face, double distance)` 保存方块坐标、命中面和距离。若起点就在实心方块内，`face` 为 `-1`，`distance` 为 `0`。 |
| `dev.aac.core.modules.render.BlockReachModel` | 生存和创造模式的交互距离常量分别为 `SURVIVAL_REACH = 4.5` 和 `CREATIVE_REACH = 5.0`。`public static boolean canInteract(double eyeX, double eyeY, double eyeZ, int blockX, int blockY, int blockZ, double maxReach)` 按眼睛到方块最近点的距离判断能否交互。`public static double distanceToBlock(double eyeX, double eyeY, double eyeZ, int bx, int by, int bz)` 计算眼睛到方块中心的距离。`public static double[] eyePosition(double playerY, boolean sneaking)` 返回仅含眼部 Y 坐标的数组，站立时为 `playerY + 1.62`，潜行时为 `playerY + 1.54`。`public static int[] faceToPlace(int targetX, int targetY, int targetZ, int hitFace)` 返回命中面外侧的相邻方块坐标，面编号无效时返回 `null`。 |
| `dev.aac.core.modules.render.BlockPlacementSolverModel` | 查找实心方块周围可放置方块的位置。`public static List<Placement> candidates(int targetX, int targetY, int targetZ, WorldView world)` 通过 `WorldView.isSolid(int x, int y, int z)` 判断方块是否为实心，依次检查下方、上方、北侧、南侧、西侧和东侧，返回所有非实心的相邻位置。`world` 为 `null` 或目标方块不是实心时返回空列表。`public Placement(int x, int y, int z, int face)` 保存候选坐标和对应的目标面。`public static Placement first(int targetX, int targetY, int targetZ, WorldView world)` 返回首个候选，没有候选时返回 `null`。 |
| `dev.aac.core.modules.render.EntityFilterModel` | 按距离和实体类型筛选渲染目标。`public Target(String name, boolean player, double distance, double x, double y, double z)` 保存名称、玩家标记、距离和坐标。`public void setMaxDistance(double distance)`、`public void setPlayersOnly(boolean value)` 和 `public void setSortByDistance(boolean value)` 分别设置距离上限、是否只保留玩家和是否按距离排序。`public List<Target> filter(List<Target> targets)` 返回只读列表，默认由近到远排列，距离相同的目标保留原顺序。`public int countPlayers(List<Target> targets)` 统计传入列表中的玩家数。`public double nearestDistance(List<Target> targets)` 返回传入列表中的最近距离，列表中没有非空目标时返回 `-1`。 |
| `dev.aac.core.state.FriendsModel` | 管理好友名称集合并支持 Map 序列化。`add(String)`、`remove(String)`、`isFriend(String)`、`all()`、`size()`、`clear()`、`toMap()`、`fromMap(Map<String, Object>)`。 |
| `dev.aac.core.ui.HudSnapModel` | 将 HUD 坐标限制在屏幕内，并在阈值内吸附到边缘或中心。常量 `public static final int THRESHOLD = 6`；`public static int snap(int value, int target, int threshold)`、`public static int[] snapX(int x, int width, int screenWidth, int threshold)`、`public static int[] snapY(int y, int height, int screenHeight, int threshold)`、`public static int[] position(int x, int y, int width, int height, int screenWidth, int screenHeight, int threshold)`。 |
| `dev.aac.core.ui.HudDragModel` | 跟踪单个 HUD 组件拖动，保留鼠标偏移，并在更新时限幅、吸附。`public void begin(String widgetId, int widgetX, int widgetY, int mouseX, int mouseY)`、`public Result drag(int mouseX, int mouseY, int widgetW, int widgetH, int screenW, int screenH, int snapThreshold)`、`public void end()`、`public String activeId()`、`public boolean dragging()`；嵌套 `Result(int x, int y, boolean moved)` 暴露新坐标和是否移动。 |
| `dev.aac.core.ui.HudVisibilityModel` | 将 HUD widget id 映射到 backing module，并根据编辑器状态或模块启用状态判断可见性。`public static String moduleFor(String widgetId)`、`public static boolean visible(String widgetId, boolean editor, Predicate<String> moduleEnabled)`、`public static Map<String, String> allMappings()`；映射表为不可修改视图，未知 widget 返回 null，编辑器模式下已知 widget 均可见。 |
| `dev.aac.core.command.CommandSuggestionModel` | 为聊天输入提供命令补全，最多返回 8 个带 `.` 前缀的候选。`public CommandSuggestionModel(CommandRegistry registry)`、`public List<String> suggest(String input)`、`public boolean isComplete(String input)`、`public String apply(String input)`、`public String commonPrefix(List<String> values)`；构造器拒绝 null registry，含空白的输入不生成候选，唯一候选可补成带尾随空格的命令。 |
| `dev.aac.core.modules.hud.TabListModel` | 清理颜色码、拆分非空玩家名、规范页脚文本并统计不区分大小写的去重名称。`public static String stripColor(String text)`、`public static List<String> players(String headerAndFooterAndNames, int maxCount)`、`public static String cleanFooter(String footer)`、`public static int countPlayers(String... rawNames)`。 |
| `dev.aac.core.modules.hud.ChatMessageSplitModel` | 将聊天消息按单词贪心换行；超长单词会按最大长度切段，默认最大长度为 `public static final int MAX_LENGTH = 256`。`public static List<String> split(String message)`、`public static List<String> split(String message, int maxLength)`、`public static int partCount(String message, int maxLength)`。 |
| `dev.aac.core.modules.inventory.ArmorSwapSelectorModel` | 在满足护甲类型和最低耐久百分比的候选中选择防护值、耐久度更高的槽位；当前槽位仍合格时优先保留。`public static int select(List<Candidate> candidates, String slotType, int minDurabilityPercent, int currentSlotIndex)`、`public static double score(Candidate candidate)`；嵌套 `Candidate(int slotIndex, String slotType, double protection, int durability, int maxDurability)` 暴露候选数据。 |
| `dev.aac.core.modules.AimSmoothingModel` | 按速度和最大步进平滑 yaw/pitch 朝目标旋转，并处理角度环绕和 pitch 限幅。`public void setSpeed(double speed)`、`public void setMaxStepDegrees(double max)`、`public double stepTowards(double current, double target)`、`public double[] step(double yaw, double pitch, double targetYaw, double targetPitch)`、`public boolean reached(double current, double target, double toleranceDegrees)`。 |
| `dev.aac.core.modules.hud.HudClockModel` | 以固定 UTC 偏移格式化 HUD 时钟，支持 24/12 小时制和秒显示。`public void setFormat24(boolean format24)`、`public void setShowSeconds(boolean showSeconds)`、`public void setTimezoneOffsetMinutes(int minutes)`、`public String format(long epochMillis)`、`public String formatNow()`；偏移分钟限制在 `[-720, 840]`。 |
| `dev.aac.core.modules.FreeLookModel` | 保存启用自由视角前的 yaw/pitch，应用视角增量并在退出时恢复。`public void enable(float realYaw, float realPitch)`、`public boolean isActive()`、`public void disable()`、`public float savedYaw()`、`public float savedPitch()`、`public float[] applyLook(float currentYaw, float currentPitch, float deltaYaw, float deltaPitch)`、`public float[] restore()`、`public void reset()`。 |
| `dev.aac.core.modules.combat.JumpResetTimingModel` | 按受伤延迟、受伤计时范围和概率判断是否触发跳跃重置。`public JumpResetTimingModel()`、`public void setDelayMs(int ms)`、`public void setHurtRange(int min, int max)`、`public void setChance(double pct)`、`public boolean shouldJump(long damageMillis, long nowMillis, int hurtTime, Rng rng)`、`public void reset()`。 |
| `dev.aac.core.modules.combat.VelocityMathModel` | 设置水平/垂直击退比例与应用概率，并据此缩放运动向量。`public void setHorizontal(double pct)`、`public void setVertical(double pct)`、`public void setChance(double pct)`、`public double horizontal()`、`public double vertical()`、`public double chance()`、`public boolean shouldApply(Rng rng)`、`public double[] apply(double motionX, double motionY, double motionZ, Rng rng)`。 |
| `dev.aac.core.modules.inventory.HotbarSelectionModel` | 在快捷栏槽位中按名称关键词选择匹配物品、空槽或耐久较高的物品。`public static int find(List<Slot> slots, String keyword, int currentSlot)`、`public static int emptySlot(List<Slot> slots)`、`public static int bestDurability(List<Slot> slots, String keyword)`；嵌套 `public Slot(String name, int count, int durability, int maxDurability)` 保存槽位物品信息。 |
| `dev.aac.core.modules.inventory.InventoryRefillModel` | 当快捷栏中关键词匹配物品数量低于下限时，查找背包内首个匹配槽位。`public static int findInventorySlot(List<String> inventorySlots, List<String> hotbarSlots, String keyword, int minHotbarCount)`、`public static boolean needsRefill(List<String> inventorySlots, List<String> hotbarSlots, String keyword, int minHotbarCount)`、`public static int countMatching(List<String> slots, String keyword)`；匹配不区分大小写，未找到时槽位索引为 `-1`。 |
| `dev.aac.core.modules.movement.ScaffoldPlacementModel` | 计算玩家脚下目标方块、无支撑边缘的潜行条件及朝向目标方块的 yaw。`public static int[] targetBelow(double playerX, double playerY, double playerZ, boolean onGround)`、`public static boolean shouldSneak(double playerX, double playerY, double playerZ, double velocityY, boolean onGround, boolean hasBlockBelow)`、`public static double yawToPlacement(double playerX, double playerZ, int targetX, int targetZ)`。 |
| `dev.aac.core.modules.world.DeathScreenModel` | 按屏幕类名识别死亡/断开连接界面，并计算经过的 tick 数。`public static boolean isDeathScreen(String screenClassName)`、`public static boolean isDisconnectScreen(String screenClassName)`、`public static long ticksSince(long nowTick, long sinceTick)`。 |
| `dev.aac.core.modules.ChatCooldownModel` | 控制聊天消息的发送频率和总次数。`public void setMinIntervalMs(long ms)` 设置最短发送间隔，`public void setMaxMessages(int n)` 设置次数上限（0 表示不限）。`public boolean canSend(long nowMillis, String message)` 拒绝 `null` 或经 `trim()` 处理后为空的消息，返回 `true` 时立即记录时间并计数。`public int sent()` 返回累计次数。`public boolean isDuplicate(String message)` 独立检查消息是否与上次检查的非 `null` 消息完全相同。`public void reset()` 清空发送和查重记录，保留限制设置。 |
| `dev.aac.core.modules.hud.ArmorPointsModel` | 为 HUD 估算护甲点数和减伤比例。`public static int pointsFor(ArmorStatusModel.Slot slot)` 返回单个槽位的点数，头盔、胸甲、护腿、靴子分别为 2、6、5、2 点。`public static int total(ArmorStatusModel model)` 只累加剩余耐久大于 0 的护甲，`public static int maxTotal()` 返回全套点数 15。`public static double armorReductionPercent(int points)` 按每点 4% 计算减伤，结果限制在 0% 到 80% 之间。`public static String format(int points)` 将点数和减伤比例合并显示，例如 `15/15 (60%)`。 |

## 聊天命令与游戏 hook

`BuiltinCommands.create(Context context)` 创建内置命令注册表；`Context` 提供 `modules()`、`profiles()`、`switchProfile(String name)`、`language()`、`setLanguage(String languageId)`。注册的命令为 `toggle`（别名 `t`）、`modules`（别名 `list`）、`profile`（别名 `p`）、`lang`（别名 `language`）和 `help`（别名 `h`、`?`）。`toggle` 切换模块并返回状态，`modules` 按注册顺序列出模块状态，`profile` 查询或切换配置，`lang` 查询或设置语言，`help` 返回命令列表；上下文运行时异常分别转换为 `Command failed: toggle/modules/profile/lang`，null 上下文会抛出 `IllegalArgumentException`。

`RootState.handleChatMessage(String text)` 处理 agent hook 拦截的聊天文本：仅以 `.` 开头且长度至少为 2 的文本会进入 `CommandRegistry.dispatch(text.trim(), '.')`；命令文本会返回 `true`，表示不发往服务器。非命令、空值、重入或命令处理异常返回 `false`。若命令返回非空反馈且已设置 `GameApi`，会通过 `sendChat(feedback)` 输出反馈。

`CoreBridge.install(Object minecraft)` 在系统属性 `aac.chat` 尚无值时放入 `Function<String, Boolean>`，其调用转发到上述 `RootState` 方法。`CoreBridge.Adapter` 新增的默认 hook 是 `onRenderBlock(Object blockState)` 和 `onRenderEntity(Object entity)`；`GameRuntime.onHook(String name, Object arg)` 对 `renderBlock` / `renderEntity` 分别调用 `CoreBridge.renderBlock` / `renderEntity`，再由 bridge 对非 null 参数转发给已注册的 Adapter。`VanillaBridge` 实现这两个 hook；Adapter 默认实现为空操作。

`HudSource` 是 `dev.aac.game` 包级接口，包含 `fillArmor(ArmorStatusModel)` 和 `fillPotions(PotionStatusModel)`。`VanillaBridge`、`CbBridge` 在模型非 null 时先清理旧模型数据，再从当前玩家数据填充；当前玩家或数据不可用时模型保持为空。
