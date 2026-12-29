# AAC Core API

本文根据 `modules/aac-core` 源码整理。下面的 Java 签名保留源码中的类型、名称与参数顺序；省略实现体，不代表这些 API 都由 core 自身实现。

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
| `HudLayout` | 提供屏幕锚点放置、垂直堆叠与 GUI 像素吸附几何函数。`public static Box place(Anchor anchor, int screenW, int screenH, int width, int height, int offsetX, int offsetY)`、`public static Box center(int screenW, int screenH, int width, int height)`、`public static List<Box> stack(Anchor anchor, int screenW, int screenH, List<int[]> sizes, int gap, int offsetX, int offsetY)`、`public static double snapToPixel(double scaled, int guiScale)`；`Box` 提供 `right()`、`bottom()`、`contains(int px, int py)`。 |
| `NameTagsModel` | 生成名称及可选生命值/距离标签行。`public static List<String> tagLines(String name, double health, double maxHealth, double distance, boolean showHealth, boolean showDistance, double scale)`。 |
| `RadarModel` | 将世界坐标转换为雷达 blip 与屏幕圆内坐标。`public static Blip blip(String name, double playerX, double playerY, double playerZ, float playerYaw, double x, double y, double z, double maxRange, boolean player)`、`public static float[] blipPosition(Blip blip, float centerX, float centerY, float radius)`；超范围或无效输入的 blip 为 null。 |

## 桥接扩展方式

在游戏模块实现 `dev.aac.game.CoreBridge.Adapter`、`dev.aac.core.game.GameApi`，并在需要为 HUD 提供游戏数据时实现包级接口 `dev.aac.game.HudSource`。`CoreBridge.Adapter` 的准确签名为 `void install(Object minecraft)`、`void tick(Object minecraft)`、`default void renderOverlay(Object guiIngame)`；core/game 分离加载场景中由 `CoreBridge.install(Object minecraft)` 懒加载并转发 tick/overlay，测试或共享类加载器场景可用 `CoreBridge.setAdapter(Adapter a)` 注册。

`GameApi` 的抽象方法应映射到对应客户端状态与操作；可选能力可覆盖默认实现。`HudSource` 提供 `void fillArmor(ArmorStatusModel model)`、`void fillPotions(PotionStatusModel model)`、`String targetName()`、`double targetHealth()`、`boolean hasTarget()`、`java.util.List<EspTarget> espTargets()`、`double eyeX()`、`double eyeY()`、`double eyeZ()`、`float cameraYaw()`、`float cameraPitch()`、`float fovDegrees()`。它在 `dev.aac.game` 中没有 `public` 修饰符，属于包级接口，因此实现类需位于同包；没有 HUD 数据映射时，桥接可按当前实现约定提供空数据/未知值。
