# 故障排查

本文按症状整理 AAC 1.8.9 的注入、桥接、HUD 和开发检查问题。先对照本次运行的日志判断故障发生在哪一层；launcher 报 `(ok)` 只表示 agent 加载请求成功，不代表 tick、bridge 或 HUD 已工作。

## 1. 注入失败或找不到 agent JAR

1. 从仓库根目录确认构建产物存在：`modules/aac-agent/build/libs/aac-agent.jar`。若尚未构建，运行 `.\gradlew.bat :aac-agent:shadowJar`。
2. 冷启动使用 `-javaagent:<agent.jar 的绝对路径>`，并确认路径指向该文件；热 attach 使用完整 JDK 的 `AacLauncher attach <pid> --jar <agent.jar>`，检查 PID 是目标游戏 JVM，`--jar` 路径正确。`auto` 只接受恰好一个疑似 Minecraft JVM。
3. 查看 `agent.log` 是否有 `agent start (premain)` 或 `agent start (hot-inject)`、`AAC agent installed`、目标类的 `patched ...` 或 `retransformed ... class(es)`。热 attach 时目标类尚未加载，之后首次加载出现 `patched` 也符合机制。
4. 没有入口日志时先核对 JVM 参数或 attach 命令及目标进程；有 `agent install failed`、loader 注册警告或类转换错误时，按日志中的具体异常继续定位。launcher 的 `(ok)` 本身不能证明 hook 已命中。

## 2. `bridge not installed` 或 overlay 未 ready

1. 在 `aac.log` 确认首次客户端 tick 后有 `root started` 和桥接安装行：Vanilla/Forge/Lunar 为 `bridge installed for ...`，CB 为 `cb bridge installed: ...`。同时检查游戏输出中的 `[AAC] started=true ticks=...` 是否持续增长；不增长时先回到注入目标类与 `patched` 检查。
2. Vanilla 系列桥接行中的 `player`、`world`、`settings`、`click` 表示对应字段/方法是否绑定。CB 行里的 `world`、`screen` 等也表示绑定情况；字段找到不等于运行时取值一定正确。已进入世界却没有 `world joined at tick ...` 时，检查玩家和世界对象是否实际非空。
3. 普通 overlay 应出现 `overlay ready (... drawStringWithShadow=true, scaledResolution=true)`。若出现 `overlay disabled: font/scaled resolution not resolved`，检查日志列出的 font、shadow、scaled 绑定；若出现 `overlay bind failed (lwjgl not available)`，按异常检查运行时 LWJGL 可见性。
4. CB overlay 应出现 `cb overlay ready (font=CB FontRenderer, custom ortho)`。若看到 `cb overlay disabled: FontRenderer not found` 或 `cb overlay bind failed`，检查当前 CB 构建的字体类及绑定异常。`overlay ready` 是初始化证据；进入世界并实际走过 HUD 绘制路径后才会有 `hud drawn first time ...`。

## 3. Lunar bake cache 中旧类导致 `NoSuchMethodError`

1. 检查 `agent.log` 中 Lunar 诊断应为 `detected environment: LUNAR`，并确认目标类有 `patched`、tick 计数持续增加。
2. 不要把 agent JAR 加进 Lunar Genesis 的 classpath，也不要手动扩展 `java.class.path`。agent 会在检测到 Lunar host 时跳过 classpath 扩展；Genesis 会把可见类烘焙进持久 bake cache，缓存旧 AAC 类可能导致 `NoSuchMethodError`。
3. 关闭游戏后清理对应 Genesis 缓存目录 `%USERPROFILE%\.lunarclient\offline\multiver\cache\72c13d03`，再用当前构建的 agent JAR 重启。若缓存根目录由启动器或脚本改过，按该实际目录定位对应的 `multiver\cache\72c13d03`。
4. 重启后复查 `env=LUNAR`、`patched` 和持续增长的 `ticks`，并确认异常不再出现。

## 4. CB 字段变化或 `keys=false`

CB 更新后类、字段和方法名可能重新混淆。按 [CB 更新指南](CB_UPDATE_GUIDE.md) 核对当前 patch，不要直接照搬旧构建映射。

1. 以 `-Daac.cbprobe=true` 作为 CB JVM 参数启动，并在本次 `aac.log` 搜索 `cbprobe`。探测会在 bridge 安装前后输出 Minecraft 字段及当时可访问的对象；tick 中会等到玩家对象非空后再探测玩家字段和子对象。若安装阶段尚未进入世界，Minecraft 世界字段值可能为空，玩家相关信息会在进入世界后的 tick 输出；结合当前 patch 的 `javap` 结果核对名称、类型和对象链。
2. `cb bridge installed` 的 `keys=x/y` 依次表示攻击键字段和前进键字段是否绑定成功。`keys=false/false` 表示这两个字段句柄没有找到；它不表示所有按键都失效，也不表示 KeyBinding 的 pressed 状态值。使用键、跳跃键和实际按下状态需分别核对。
3. 若 `cbprobe no player yet`，该条来自 bridge 安装阶段，当时玩家尚不存在；安装探测不会输出玩家字段。启用 `aac.cbprobe` 后，tick 会持续等待玩家非空，并在玩家可用时输出玩家、背包和药水字段，因此进入世界后检查后续 `cbprobe tick` 日志即可，无需仅因这条提示重启。
4. 字段绑定为 `true` 仍需验证取值：进入世界检查 `world joined`、坐标/视角和实际按键行为。改过 CB 按键绑定时，按键码扫描也可能需要重新核对。

## 5. 本地聊天命令无效

1. 当前聊天命令 Hook 只覆盖 Minecraft 1.8.9 的 Vanilla/OptiFine 与 Forge OBF、SRG 目标。聊天栏输入需以句点 `.` 开头，例如 `.help`、`.toggle sprint`、`.modules`、`.profile` 或 `.lang`；只有 `.` 开头且长度至少为 2 的文本会分发。
2. 普通聊天、其他前缀或单独的 `.` 会按原路径发送。未知的点前缀命令也会被本地拦截，因此检查拼写和命令参数。
3. CheatBreaker 尚未接入聊天命令 Hook；在 CB 聊天栏输入这些命令不会由 AAC 处理。不要据此判断 CB 的 tick 或 HUD 桥接失败。
4. VanillaBridge 发送命令反馈时会尝试调用游戏的 `sendChatMessage`，反馈文本可能发往服务器；本地命令原文的拦截与反馈发送是两条不同路径。

## 6. HUD 控件不显示

1. HUD 控件受对应模块开关门控。打开 ClickGUI，启用对应模块，或切换到已保存且启用了这些模块的 profile。常见对应关系：`watermark`、`coords_fps`、`text_gui`、`keystrokes`、`potion_status`、`armor_status`、`target_indicator`、`radar` 等；Tracers 由 `tracers` 控制。
2. HUD 编辑器会显示 13 个控件的边框，便于调整位置，但预览内容仍取决于游戏状态和数据。主菜单没有玩家坐标；CB 的准星目标桥接尚未接通，因此目标信息可能为空。
3. 检查 `aac.log` 是否有 `overlay ready`（CB 为 `cb overlay ready`），并在实际 HUD 绘制路径经过后查找 `hud drawn first time ...`。该日志证明绘制路径已运行，不保证每个控件都启用或有内容。

## 7. 配置或语言校验失败

从仓库根目录依次运行需要的检查：

```text
python tools/verify_profiles.py
python tools/check_i18n.py
python tools/check_all.py
```

`verify_profiles.py` 检查 profile 结构以及模块、设置 ID；`check_i18n.py` 检查中英文资源键集合及模块/设置的英文翻译覆盖；`check_docs.py` 将 `docs/*.md` 中声明的注册模块数和语言键数与源码、英文资源文件的当前数量对照。`check_all.py` 汇总运行以上三项和 Java 源码静态检查，默认跳过 Gradle；需一并运行核心测试时使用 `python tools/check_all.py --run-gradle`。

若 `check_docs.py` 报告数量不符，按 `expected` 所示的当前源码数量更新对应文档中的过时数字；如果文档是在描述历史数字，明确标注其为历史数据（校验会跳过标注了“历史数字”“旧文档”“旧版本”“曾经”或“此前”的语句）。不要为消除错误而改动脚本或源码计数。profile、语言或 Java 检查失败时，分别修正报告指出的 profile ID/结构、资源键/翻译覆盖或源码注册问题，再运行 `python tools/check_all.py` 复查。

## 8. 并发 Gradle 构建遇到文件锁

多个 Gradle 构建并发访问构建输出或缓存时，可能因文件锁失败或无法继续。这属于构建流程问题，不代表 AAC 运行时故障。等待正在运行的构建结束，再串行重试失败任务，并保留完整报错以便定位锁定对象；Forge 回归构建期间不要并发运行其他 Gradle 构建。

## 9. 日志位置

默认日志目录是 `~/.aac/logs/`：`aac.log` 记录 root、bridge、overlay 和运行时信息，`agent.log` 记录 agent 安装与类转换信息。Windows 上 `~` 通常对应 `%USERPROFILE%`。如果启动参数设置了非空的 `-Daac.home=...`，两个文件改在该目录的 `logs/` 子目录。优先检查本次运行追加的日志行，并结合游戏 stdout 中约每 5 秒输出一次的 `[AAC] started=... ticks=...` 判断 tick 是否持续增长。

## 已运行 JVM 且启用了 DisableAttachMechanism

Attach API 会被拒绝（`AttachNotSupportedException: The VM does not support the attach mechanism`）。使用原生注入：`python tools\attach_agent.py --pid <PID> --jar modules\aac-agent\build\libs\aac-agent.jar`（自动回退）或 `python tools\native_inject.py --pid <PID>`；详见 [NATIVE_INJECTION.md](NATIVE_INJECTION.md)。诊断日志在 `tools/native_injector/build/aac_inject.log`；首次运行会用 MinGW g++ 构建 DLL/EXE（需要 `AAC_GXX`/`AAC_JDK_INCLUDE` 可找到）。
