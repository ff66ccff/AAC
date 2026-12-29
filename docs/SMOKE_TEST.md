# 1.8.9 客户端 Smoke Test

本文从仓库根目录 E:\AAC 执行。测试目标是确认 AAC agent 已通过 premain 或热 attach 注入，tick/render hook 持续工作，游戏桥接和 HUD 渲染完成初始化。

相关文档：[验证记录](VERIFICATION_LOG.md) · [故障排查](TROUBLESHOOTING.md) · [使用示例](EXAMPLES.md) · [客户端回归](CLIENT_REGRESSION.md) · [已知问题](KNOWN_ISSUES.md) · [HUD 控件与布局](HUD_WIDGETS.md) · [聊天命令 Hook](COMMAND_HOOKS.md)。

## 前置条件

- Windows、Python 3.13，以及本机已安装的 Minecraft 1.8.9 客户端文件。
- JDK 8：D:\JDK8\bin\java.exe。run_vanilla_1889.py 和 run_forge_1889.py 的默认 Java 路径就是该路径；也可以用 --java 覆盖。
- JDK 17：D:\jdk17\bin\java.exe。Lunar 脚本默认使用 %JAVA_HOME%\bin\java.exe，未设置 JAVA_HOME 时回退到该路径。热 attach 使用完整 JDK，以提供 Attach API。
- 先构建 agent：

    .\gradlew.bat :aac-agent:shadowJar

  产物应为 modules\aac-agent\build\libs\aac-agent.jar。本文命令使用绝对路径 E:\AAC\modules\aac-agent\build\libs\aac-agent.jar。
- Vanilla 和 Forge 需要一个由 tools/mcclasspath.py 生成的 classpath 文件，以及对应的 assets、game-dir、natives 目录。示例安装目录为：
  - Vanilla：D:\MC\vanilla，classpath：E:\AAC\cp-vanilla.txt，资源目录：D:\MC\assets，原生库：D:\MC\vanilla\natives。
  - Forge + OptiFine：D:\MC\forge，classpath：E:\AAC\cp-forge.txt，资源目录：D:\MC\assets，原生库：D:\MC\forge\natives。
- Lunar 的离线 Genesis 缓存默认是 %USERPROFILE%\.lunarclient\offline\multiver，也可用 --dir 指定。脚本默认游戏目录为 D:\Minecraft\.minecraft，默认资源目录为 C:\Users\66ccff\.lunarclient\shared\assets，原生库自动取缓存目录下 natives 的第一个子目录。
- CheatBreaker 的下载目录由 %APPDATA%\CheatBreaker\downloads 确定，其中版本元数据为 %APPDATA%\CheatBreaker\downloads\versions\1.8.9\1.8.9.json，补丁为同目录下的 1.8.9.patch，libraries、assets、natives 也从该 downloads 目录读取。Java 由 launcher\settings.json 或 %APPDATA%\CheatBreaker\jres\*\bin\java.exe 自动发现；CB 脚本默认游戏目录为 D:\Minecraft\.minecraft。
- 默认 AAC 日志目录是 %USERPROFILE%\.aac\logs，包括 agent.log 和 aac.log。若启动参数设置了非空的 -Daac.home=...，改查该目录下的 logs。

## 冷启动命令

--jvm-arg 是可重复参数。冷启动都把 -javaagent 作为一个 --jvm-arg=-javaagent:... 参数传给脚本。--seconds N 运行 N 秒后结束游戏；--seconds 0 打印 PID 后立即返回，让游戏继续运行，适合热 attach。

### 1. Vanilla 1.8.9

1. 确认 cp-vanilla.txt 中的 jar 路径存在，并确认 D:\MC\vanilla、D:\MC\assets、D:\MC\vanilla\natives 与本机一致。
2. 执行：

    python tools/run_vanilla_1889.py --java D:\JDK8\bin\java.exe --cp E:\AAC\cp-vanilla.txt --assets D:\MC\assets --game-dir D:\MC\vanilla --natives D:\MC\vanilla\natives --seconds 40 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar

3. Vanilla/Forge 脚本默认把 stdout/stderr 合并输出到终端；需要保存时可额外传入脚本已有的 --log <文件> 参数。

### 2. Forge + OptiFine 1.8.9

1. 确认 cp-forge.txt 是本地 Forge 1.8.9 实例的 classpath。
2. 执行：

    python tools/run_forge_1889.py --java D:\JDK8\bin\java.exe --cp E:\AAC\cp-forge.txt --assets D:\MC\assets --game-dir D:\MC\forge --natives D:\MC\forge\natives --optifine --seconds 40 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar

3. --optifine 会让脚本追加 optifine.OptiFineTweaker；如果测试的是不带 OptiFine 的 Forge classpath，去掉该参数。

### 3. Lunar Client 1.8.9

1. 确认 %USERPROFILE%\.lunarclient\offline\multiver 已有完整离线缓存；需要其他缓存目录时使用 --dir <目录>。
2. 执行：

    python tools/run_lunar_1889.py --java D:\jdk17\bin\java.exe --seconds 40 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar

3. Lunar stdout/stderr 默认写入 %TEMP%\lunar_run.out；可用已有的 --log <文件> 覆盖。不要把 agent JAR 另行加入 java.class.path 或 Genesis classpath。若游戏目录或资源目录不是脚本默认值，可用已有的 --game-dir、--assets 覆盖。

### 4. CheatBreaker 1.8.9

1. 先让 CheatBreaker 启动器下载完整的 1.8.9 版本，使 %APPDATA%\CheatBreaker\downloads 下存在版本 JSON、patch、libraries、assets 和 natives。
2. 执行：

    python tools/run_cb_1889.py --seconds 40 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar

3. CB stdout/stderr 默认写入 %TEMP%\cb_run.out；可用已有的 --log <文件> 覆盖。需要指定游戏目录时加 --game-dir <已有的游戏目录>。脚本会自动补齐 --installationID、--websocketToken 和 --launcherVersion，不要把这些游戏参数写进 --jvm-arg。

## 热 attach 命令

推荐使用 [tools/attach_agent.py](../tools/attach_agent.py) 执行热 attach。先运行对应客户端脚本，不传 `-javaagent`，将 `--seconds` 设为 `0`；脚本打印 `pid=<PID>` 后会立即返回，游戏继续运行：

    python tools/run_vanilla_1889.py --java D:\JDK8\bin\java.exe --cp E:\AAC\cp-vanilla.txt --assets D:\MC\assets --game-dir D:\MC\vanilla --natives D:\MC\vanilla\natives --seconds 0
    python tools/run_forge_1889.py --java D:\JDK8\bin\java.exe --cp E:\AAC\cp-forge.txt --assets D:\MC\assets --game-dir D:\MC\forge --natives D:\MC\forge\natives --optifine --seconds 0
    python tools/run_lunar_1889.py --java D:\jdk17\bin\java.exe --seconds 0
    python tools/run_cb_1889.py --seconds 0

把脚本输出的 PID 传给 attach 工具（JDK 17 默认路径为 `D:\jdk17\bin\java.exe`，也可用 `--java` / `--javac` 覆盖）：

    python tools/attach_agent.py --pid <PID>

attach 后等待初始化，再检查 `%USERPROFILE%\.aac\logs\agent.log` 和 `%USERPROFILE%\.aac\logs\aac.log`（若设置了非空 `-Daac.home`，则检查对应目录的 `logs`）。`agent.log` 应有 `agent start (hot-inject)`；已加载且可修改的目标类应有 `retransformed ... class(es)`，之后才加载的目标类则应在首次加载时出现 `patched ...`。`aac.log` 应有本次客户端对应的 `root started`。确认后用 `taskkill /PID <PID> /F` 结束目标进程。CB 按此流程完成的实测记录见[验证记录：2026-12-29 CB 热 attach](VERIFICATION_LOG.md#热-attach-实测cheatbreaker-189)。

## 期望日志

先清楚区分三类证据：

- agent.log：确认入口和目标类改写。冷启动看 agent start (premain) 与 patched ...；热 attach 看 agent start (hot-inject)、retransformed ... class(es)，并在目标类之后加载时看 patched ...。
- %USERPROFILE%\.aac\logs\aac.log：确认 root、bridge、overlay 初始化。root started 中当前源码的内置模块数应为 modules=99；enabled= 取决于 profile。
- 游戏 stdout 或脚本的 --log 文件：每 5 秒左右打印一行 [AAC] started=true ticks=... renders=... overlays=... guiInputs=... avgTickMs=... mc=...。至少比较两行，确认 ticks 持续增长；overlays 只表示 guiRender hook 次数，不等于实际绘制次数。

### Vanilla、Forge、Lunar

这三端由 VanillaBridge 接入，aac.log 依次关注：

    root started: env=... version=1.8.9 profile=default modules=99 enabled=...
    bridge installed for ... mode=... env=... player=true world=... settings=true click=true target=...
    overlay ready (mode=..., receiverMc=true, drawStringWithShadow=true, scaledResolution=true)
    world joined at tick ...
    hud drawn first time on <宽>x<高>
    clickgui drawn first time on <宽>x<高> at mouse <x>,<y>

root started、bridge installed 和 overlay ready 是初始化证据；hud drawn first time 只有在进入世界并实际经过 HUD 绘制路径时出现；clickgui drawn first time 只有打开 ClickGUI 并完成首帧绘制时出现。主菜单没有 world joined 属于正常情况。

- Vanilla：stdout 的 mc= 应为 Vanilla 运行时类名，ticks 持续增长；aac.log 的 mode 为 OBF 路径。
- Forge + OptiFine：stdout 的 ticks 持续增长；aac.log 仍是 VanillaBridge 的 bridge installed for ...，overlay 为 scaledResolution=true。
- Lunar：默认 stdout 文件为 %TEMP%\lunar_run.out；agent.log 还应能看到 env=LUNAR 的诊断和 Lunar 目标类的 patched ...。aac.log 的 bridge/overlay 行按实际绑定结果检查。

### CheatBreaker

CB 使用独立的 CbBridge 和 CB 字体、自建正交投影。aac.log 关注源码中的实际文本：

    root started: env=CHEATBREAKER version=1.8.9 profile=default modules=99 enabled=...
    cb bridge installed: player=... world=... screen=... click=... pos=... yaw=... keys=.../... health=... hurt=... fps=...
    cb overlay ready (font=CB FontRenderer, custom ortho)
    world joined at tick ...
    hud drawn first time on <宽>x<高>
    clickgui drawn first time on <宽>x<高> at mouse <x>,<y>

cb bridge installed 中 keys= 的两个布尔值依次是攻击键字段和前进键字段是否找到；world、screen、pos、yaw 只表示对应成员是否绑定成功。CB 的渲染观察重点是 stdout/%TEMP%\cb_run.out 中 ticks、renders 持续增长，以及画面中的 HUD；CB 的 overlays 可能为 0，因为 CB 通过 runGameLoop 的 render hook 绘制。

## 检查清单

| 检查项 | Vanilla | Forge | Lunar | CB |
| --- | --- | --- | --- | --- |
| premain 冷启动 | agent start (premain)、目标类 patched | 同左 | env=LUNAR、目标类 patched | CB 目标类 patched |
| attach 热注入 | agent start (hot-inject)；已加载目标类时 retransformed ... | 同左 | 同左 | 同左 |
| root 与模块 | root started，modules=99，enabled= 可读取 | 同左 | 同左 | env=CHEATBREAKER，modules=99 |
| bridge | bridge installed for ...，检查 player/world/settings/click | 同左 | 同左 | cb bridge installed，检查 world/screen/pos/yaw/keys |
| overlay 绑定 | overlay ready ... scaledResolution=true | 同左 | 同左 | cb overlay ready ... custom ortho |
| HUD 实际绘制 | hud drawn first time...，画面可见 HUD | 同左 | 同左 | 同左 |
| ClickGUI/按键 | 打开 ClickGUI，检查 clickgui drawn first time...；按键状态/CPS 可变化 | 同左 | 同左 | 同左；CB 前进键绑定失败时先看 keys= |
| tick/render 统计 | stdout 多行 [AAC] started=true，ticks 增长 | 同左 | %TEMP%\lunar_run.out 中 ticks 增长 | %TEMP%\cb_run.out 中 ticks、renders 增长 |
| 无异常 | 无持续 Exception、Error、NoClassDefFoundError、NoSuchMethodError | 同左 | 同左，并确认没有旧 bake 类 | 同左；CB 更新后重点确认混淆名仍匹配 |

## 常见失败对照

| 现象 | 处理 |
| --- | --- |
| Lunar 报 NoSuchMethodError，或日志仍显示旧 AAC 类 | Genesis 复用了旧的 bake.zip。确认没有把 agent 加入 java.class.path 或 Genesis classpath，删除对应缓存目录（当前文档和工具说明指向 %USERPROFILE%\.lunarclient\offline\multiver\cache\72c13d03），再用当前 aac-agent.jar 重启并检查 env=LUNAR、patched、持续增长的 ticks。 |
| cb bridge installed 中 world=false 或 screen=false | CB 更新后字段名或字段类型变化，或仍使用了旧构建的映射。按 docs/CB_UPDATE_GUIDE.md 重新核对当前 patch；进入本地世界后还要确认 world joined at tick ...。 |
| cb bridge installed 中 keys=false/false，或 HUD 按键状态无响应 | keys= 的第一项是攻击键字段，第二项是前进键字段。检查 CB 设置类、KeyBinding 类、字段名和布尔 pressed 字段；前进和跳跃按 W=17、空格=57 查找，改过游戏按键后需要重新核对。 |
| 没有 root started | 检查 agent.log 是否有 premain/hot-inject 和目标类 patched，以及 stdout 的 ticks 是否增长；只看到 launcher 的 (ok) 不足以证明 runtime 已收到 tick。 |
| 有 patched，但 ticks 不增长 | 核对目标 owner、方法名和 ()V 描述符是否对应当前客户端构建；确认 stdout/--log 文件来自本次目标 JVM。 |
| 有 ticks，没有普通 bridge installed 或 overlay ready | 检查 player/world/settings/click 绑定和 aac.log 中的失败异常。overlay ready 只证明反射绑定，进入世界后还要看 hud drawn first time...。 |
| 有 ticks，没有 cb overlay ready | 检查 cb overlay bind failed 或 cb overlay disabled: FontRenderer not found；CB overlay 依赖 CB 自带 FontRenderer 和 GL11。 |
| overlays=0 | 该字段只计 guiRender hook。检查是否经过对应 GUI/render 路径；CB 主要看 renders 和实际画面，不要单凭 overlays=0 判定 CB HUD 失败。 |
| NoClassDefFoundError 或持续异常 | 检查目标类加载器的可见性、agent 是否按当前启动方式加载，以及 agent.log 中的 loader/异常信息。

## 聊天命令回归（Vanilla / Forge）

本项仅适用于 Vanilla/OptiFine（OBF）和 Forge（SRG）1.8.9。当前聊天入口 hook 只注册这两种映射；CheatBreaker（CB）目前没有聊天 hook，不能用本项判定 CB 聊天命令可用。进入单人世界并等待 AAC 启动后，在聊天栏逐条输入：

1. `.help`：应显示内置命令帮助。
2. `.modules`：应显示模块列表，列表对应当前 99 个注册模块。
3. `.toggle sprint`：应提示 sprint 已开启/关闭；再执行一次应反向切换。
4. `.lang zh_cn`：应反馈 `Language: zh_cn`，后续本地化界面切换为中文。
5. `.profile <name>`：将 `<name>` 替换为本机档案目录中已有的档案名；应反馈切换成功。不存在的名称应返回 `Unknown profile: <name>`，这也应被拦截而不发给服务器。
6. 输入普通聊天文本（例如 `smoke ordinary chat`）：应照常发送并由服务器正常接收。

**通过：**点号命令被本地处理，命令原文没有作为普通聊天发出；模块/语言/档案状态符合预期，普通聊天正常发送。对产生反馈的命令，`aac.log` 应出现对应的 `command <命令> -> <反馈>` 行；没有反馈的命令不要求有该日志。当前 `VanillaBridge.sendChat` 的反馈可能也会发到服务器，这是已知行为，不作为入口拦截失败。**失败：**命令原文作为普通聊天发出、命令无预期状态变化，或普通聊天被吞。排查 `agent.log` 是否有对应聊天目标的 `patched`，核对 OBF/SRG owner、方法名和 `(Ljava/lang/String;)V` 描述符；检查 `CoreBridge.install` 是否安装 `aac.chat`、`RootState.handleChatMessage` 的结果，以及 `aac.log` 中的 `chat command failed`。profile 切换失败先确认档案名确实存在。

CB 的 `CbBridge.chat` 为空且 CB 不拦截聊天，不应在 CB 上执行或期待这些命令。

## HUD 模块门控手测（Vanilla / Forge）

在单人世界等待 HUD 正常绘制后操作；本项可与聊天命令回归一并执行，CB 不在聊天 hook 支持范围内。

1. 先输入 `.modules` 查看 `clock` 和 `keystrokes` 当前状态；仅对处于关闭状态的模块输入对应 `.toggle` 命令，使两者都开启。检查屏幕上出现时钟和按键控件；按键控件应能反映 WASD、空格及鼠标按键状态。
2. 确认两者都处于开启状态后，再分别输入 `.toggle clock` 和 `.toggle keystrokes` 关闭模块。确认游戏 HUD 中对应控件隐藏。
3. 打开 HUD 编辑器。即使这两个模块处于关闭状态，`clock` 与 `keystrokes` 控件仍应显示编辑器预览/边框；关闭编辑器后，游戏 HUD 中它们仍保持隐藏。
4. 检查 `aac.log` 中两次切换各自对应的 `command .toggle clock -> toggled clock on/off` 与 `command .toggle keystrokes -> toggled keystrokes on/off`（实际 on/off 顺序取决于初始状态）。

**通过：**游戏内显示严格跟随模块开关，编辑器内两个已注册控件始终可见。**失败：**模块开启后控件仍不出现、关闭后仍留在游戏 HUD，或编辑器模式下控件消失。控件内容可能受游戏状态或数据源影响；判断门控时以控件文字/边框是否绘制为准。门控映射见 [HUD_WIDGETS.md](HUD_WIDGETS.md)。

## CB 专项检查

启动 CheatBreaker 1.8.9 并进入单人世界，检查 `%USERPROFILE%\.aac\logs\aac.log` 和 CB 脚本输出 `%TEMP%\cb_run.out`。为同时核对 CB 字段探测，可用以下命令启动；`--seconds 0` 会打印 PID 后让游戏继续运行：

    python tools/run_cb_1889.py --seconds 0 --jvm-arg=-javaagent:E:\AAC\modules\aac-agent\build\libs\aac-agent.jar --jvm-arg=-Daac.cbprobe=true

- `cb bridge installed`：要求字段值为 `world=true`、`screen=true`、`keys=true/true`、`health=true`（原始日志顺序为 world、screen、keys、health，中间还会包含其他绑定字段）。keys 两项依次表示攻击键、前进键绑定。
- `root started: env=CHEATBREAKER version=1.8.9 ... modules=99 enabled=...`。
- 控制台/`cb_run.out` 应持续出现 `[AAC] started=true ticks=...`，至少比较两行，确认 ticks 递增；CB 的 `renders` 也应递增。进入世界后应有 `world joined at tick ...`，实际 HUD 显示时应有 `hud drawn first time ...`。
- 在 `aac.log` 搜索 `cbprobe`：启动阶段应有 `cbprobe install` 和 `cbprobe post`；进入单人世界、玩家对象可用后应有 `cbprobe tick`，并记录玩家及其子对象字段。主菜单阶段出现 `cbprobe no player yet` 属正常情况；字段核对完成后移除 `-Daac.cbprobe=true`，避免后续启动持续输出探测日志。

**通过：**上述绑定布尔值满足要求、root 行为 CHEATBREAKER 且 modules=99、ticks 持续增长，进入世界后 HUD 可见，且日志中有 `cbprobe tick`。**失败：**任一绑定为 false、root 未启动/模块数不符、ticks 不增长、HUD 不可见，或进世界后仍未出现 `cbprobe tick`。`keys` 失败时核对 `CbBridge.bindKeys` 中 GameSettings/KeyBinding 字段及按键字段；world/screen 失败时对照 CB 当前版本混淆字段与 `docs/CB_WORLD_ENTITIES.md`、`docs/CB_KEYBINDING.md`；探测失败时检查 `cbprobe failed` 及字段类型和对象链；root/ticks 失败时检查 agent.log 的 CB 目标类 `patched`、CB hook 和本次进程日志；只有 HUD 失败时检查 `cb overlay ready`、字体绑定和渲染异常。CB 聊天未拦截是当前已知范围，不作为本专项失败。

## 模块与 i18n 数量核对

**通过：**启动日志 `root started` 显示 `modules=99`；`modules/aac-core/src/main/resources/assets/aac/lang/en_us.json` 和 `zh_cn.json` 各有 441 个顶层翻译键，键集合相同；`.modules` 输出与注册模块数一致。**失败：**日志仍为旧数量、命令列表明显缺项，或任一语言键数不是 441/键集合不一致。排查是否运行了旧 agent JAR，核对 `RootState.start` 注册表初始化与 `modules=modules.all().size()`，再检查两个 JSON 的解析和键集合；语言数量只统计 JSON 中直接定义的键，不把英文回退键重复计数。

## 最近实测快照（2026-12-29 17:58）

以下日志摘自[验证记录](VERIFICATION_LOG.md)。本次验证了 agent 注入、游戏桥接、渲染初始化和 tick 循环。进入世界后的 3D 渲染和 CB 的准星目标信息仍待验证。

### CheatBreaker 1.8.9（构建 2026.11.0）

    root started: env=CHEATBREAKER version=1.8.9 profile=default modules=99 enabled=7
    cb bridge installed: player=true world=true screen=true click=true pos=true yaw=true keys=true/true health=true hurt=true fps=true
    cb overlay ready (font=CB FontRenderer, custom ortho)
    [AAC] started=true ticks=141 renders=674 overlays=0 guiInputs=0 avgTickMs=53.43

CB 通过 `premain` 冷启动。采样时已收到 674 次 `clientRender` 回调。CB 通过 `runGameLoop` 的 render hook 绘制 HUD，单凭 `overlays=0` 无法判断 HUD 是否显示。

### Lunar Client 1.8.9（JDK 17）

    root started env=LUNAR modules=99
    bridge installed ... player=true world=true settings=true click=true target=true
    overlay ready (mode=NAMED, receiverMc=true, drawStringWithShadow=true, scaledResolution=true)
    [AAC] started=true ticks=65 renders=0 overlays=666 guiInputs=0 avgTickMs=56.28

Lunar 采样时尚未收到 `clientRender` 回调（`renders=0`）。`overlays=666` 表示已收到 666 次 `guiRender` 回调，无法据此确定 HUD 实际绘制了多少帧。

两端各摘录了一条统计记录。确认计数持续增长时，需比较同一次运行中的多条记录。

## 原生热注入（DisableAttachMechanism）

见 [NATIVE_INJECTION.md](NATIVE_INJECTION.md)。对已运行游戏：`python tools\native_inject.py --pid <PID>`，或 `python tools\run_cb_1889.py --seconds 0 --native --native-wait 20`（离线脚本）。检查 `tools/native_injector/build/aac_inject.log`、`agent.log` 的 `native-inject`/`patched ... (native JVMTI)` 与 `aac.log` 的 `root started`。
