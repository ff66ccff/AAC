# 已运行游戏 JVM 的原生热注入（绕过 Attach API）

适用场景：目标 Minecraft 1.8.9 进程已启动并进入世界，JVM 带 `-XX:+DisableAttachMechanism`
（Lunar Home 启动器实测会传该参数，Attach API 报
`AttachNotSupportedException: The VM does not support the attach mechanism`），且不能修改启动参数。
此时用本目录的原生注入器：在目标进程内加载辅助 DLL，通过 JNI/JVMTI 直接拿 `JavaVM` 并
retransform 已加载的游戏类，不经过 Attach API。

> 与 premain（`-javaagent`）/`tools/attach_agent.py`（Attach API）是三条并列路径；native 路径下
> `AacAgent.nativeAttach` 不依赖 `java.lang.instrument.Instrumentation`。


> **面向普通用户的一键注入器（2026-12-30）**：运行 `python tools/native_inject.py --package` 生成 `dist/AacInjector/`（`AacInjector.exe`、`aac_inject.dll`、`aac-agent.jar`、`使用说明.txt`）。双击 `AacInjector.exe` 会自动识别运行中的 Minecraft/Lunar/CheatBreaker 客户端，选中后点击“注入所选客户端”即可，无需查找 PID 或输入命令；注入成功后回到游戏按 **~**（默认菜单键，可在 ClickGUI 底部 `MENU` 按钮修改）打开 ClickGUI。`--list-out` / `--inject <pid>` 自动化接口保持不变。

## 组件

| 文件 | 作用 |
| --- | --- |
| [tools/native_injector/aac_inject.cpp](../tools/native_injector/aac_inject.cpp) | 目标进程内的辅助 DLL（`aac_inject.dll`）：独立 worker 线程 → `jvm.dll` 的 `JNI_GetCreatedJavaVMs` → `AttachCurrentThread` → `JVMTI GetEnv` → `AddCapabilities(can_retransform_classes)` → `AddToBootstrapClassLoaderSearch(agent.jar)` → `SetEventCallbacks(ClassFileLoadHook)` → 通过系统类加载器加载 `dev.aac.agent.AacAgent` → `nativeSetJar` → `nativeAttach(loadedNames)` → `nativeTargets()` → `nativeWarmup()` → 启用 `ClassFileLoadHook` → `RetransformClasses(已加载目标)`。回调对属于目标 owner 的类调用 `AacAgent.nativeTransform(owner, bytes)`，用 `jvmti->Allocate` 返回新字节码。 |
| [tools/native_injector/injector.cpp](../tools/native_injector/injector.cpp) | 注入启动器（`Injector.exe`）：`OpenProcess` → `VirtualAllocEx`/`WriteProcessMemory` → `CreateRemoteThread(LoadLibraryW)`；写入 `aac_inject.cfg`（agent JAR 路径）、等待 DLL 日志出现 `done` 并回显。 |
| [tools/native_inject.py](../tools/native_inject.py) | 自动用 MinGW g++ 构建 DLL/EXE（源码比产物新才重建），并以 `--pid/--jar` 调用 `Injector.exe`。 |
| [tools/attach_agent.py](../tools/attach_agent.py) | 新增 `--native`（直接 native）与自动回退：Attach helper 输出包含 `AttachNotSupportedException` 时自动调用 `native_inject.py`；`--no-native` 可关闭回退。 |
| [AacAgent](../modules/aac-agent/src/main/java/dev/aac/agent/AacAgent.java) | 已有 `nativeAttach(String[] loadedClassNames)`、`nativeTargets()`、`nativeTransform(owner, bytes)`；本轮补 `nativeSetJar(path)` 与 `nativeWarmup()`。 |
| [Resources](../modules/aac-api/src/main/java/dev/aac/api/Resources.java) | 资源打开兜底：bootstrap 加载的 agent 类在 native 路径下 `getResourceAsStream` 找不到内嵌 mapping/lang 资源时，从 agent JAR 的 CodeSource 或 `nativeSetJar` 记录的路径直接读条目（`Mappings`、`I18n` 已切换）。 |

## 构建与使用

```bat
:: 只构建（DLL + Injector.exe，输出在 tools\native_injector\build\）
python tools\native_inject.py --build-only

:: 对已运行的游戏 JVM 原生注入
python tools\native_inject.py --pid 12345 --jar modules\aac-agent\build\libs\aac-agent.jar

:: 或让 attach_agent.py 在 Attach 被拒绝时自动回退到 native
python tools\attach_agent.py --pid 12345 --jar modules\aac-agent\build\libs\aac-agent.jar

:: 强制 native（不尝试 Attach）
python tools\attach_agent.py --native --pid 12345 --jar modules\aac-agent\build\libs\aac-agent.jar
```

环境变量：`AAC_GXX`（默认 `D:\mingw64\bin\g++.exe`）、`AAC_JDK_INCLUDE`（默认 `D:\jdk17\include`，需要 `jni.h`/`jvmti.h`/`win32/jni_md.h`）。DLL 以 `-static -static-libgcc -static-libstdc++` 链接，避免目标进程缺少 MinGW 运行库；仅依赖系统自带的 `KERNEL32.dll` 与 UCRT `api-ms-win-crt-*`。

诊断日志：`tools/native_injector/build/aac_inject.log`（DLL 侧逐步状态；`Injector.exe` 每次注入前清空）。
AAC 自身日志仍在 `~/.aac/logs/agent.log`（`agent start (native-inject)`、`patched ... (native JVMTI, N hook spec(s))`）与 `aac.log`。

## 关键实现细节与坑

1. **不能在 JVMTI 回调里加载 Java 类**：`ClassFileLoadHook` 在 retransform 期间调用 Java 时，首次触发的类加载会报
   `ClassCircularityError: sun/nio/cs/UTF_8$Encoder`（或类似）。解决：
   - 在启用事件/retransform 之前调用 `AacAgent.nativeWarmup()`，用 ASM 现场生成一个 Warmup 类并对
     ENTRY/BEFORE_RETURN/chatSend/packetCancel/chatReceive/renderBlockCancel 全部注入路径跑一遍
     `BytecodePatcher.patch`，预加载 ASM/HookSpec/Hooks/日志等类；日志输出也会被预热。
   - 移除 `can_generate_all_class_hook_events`，只用 `can_retransform_classes`。
   - 回调内用 `t_inHook` 线程局部防重入；只对 `nativeTargets()` 返回的 owner 集合调用 Java。
2. **资源加载**：agent JAR 通过 `AddToBootstrapClassLoaderSearch` 追加到 bootstrap 搜索路径后，
   其类定义加载器的 `CodeSource` 可能为空/不可靠；`Resources.open` 先走 `getResourceAsStream`/各类
   ClassLoader，再尝试 CodeSource JAR，最后尝试 native 传入的 `aac_inject.cfg` 里的 JAR 路径，
   读取 entry 到内存返回。`Mappings.open` 与 `I18n` 均已改用它。
3. **加载 agent**：在附加线程里 `ClassLoader.getSystemClassLoader().loadClass("dev.aac.agent.AacAgent")`
   （系统加载器先委派 bootstrap，因此拿到与游戏 hook 调用点一致的 bootstrap 版本）。
4. **DLL 常驻**：回调指针指向 DLL 代码，注入后不能卸载；`DllMain` 只创建 worker 线程，所有初始化在 worker 中做。
5. **新类加载**：retransform 已加载目标后事件保持启用；之后若再加载属于目标 owner 的类（例如进世界后才加载的
   `BlockRendererDispatcher`/`GuiScreen` 等），ClassFileLoadHook 仍会调用 `nativeTransform`。由于 Java 补丁路径已预热，
   通常不再触发类加载；若后续路径仍有未预热类，可能重现 ClassCircularityError，届时把该分支加入 `nativeWarmup`。
6. **可观察痕迹**（见 `docs/ANTI_DETECTION_AUDIT.md`）：追加 bootstrap 会让 JVM 打印
   `OpenJDK 64-Bit Server VM warning: Sharing is only supported for boot loader classes because bootstrap classpath has been appended`；
   DLL 常驻进程模块列表、`aac_inject.log` 文件等。属于本轮反检测审计的输入。

## 验证记录

### 1) 最小测试 JVM（`-XX:+DisableAttachMechanism`，Java 17）

测试类 `net.minecraft.client.Minecraft#runTick()V`（javac 17）已在注入前加载并调用；`NativeTest` 主类
打印 pid 后等待。`python tools/attach_agent.py --pid <pid>`（自动回退）：

- Attach helper 报 `AttachNotSupportedException`，脚本自动转入 native 注入；
- `aac_inject.log`：`capabilities: can_retransform_classes` → `calling nativeAttach` →
  `nativeAttach -> true (loaded classes=702)` → `target owners=20 loaded=1` → `hook enter net/minecraft/client/Minecraft len=439`
  → `RetransformClasses(1) -> 0` → `done`；
- `agent.log`：`agent start (native-inject) on Java 17.0.19`、`native warmup done: 1822 bytes`、
  `patched net/minecraft/client/Minecraft (native JVMTI, 2 hook spec(s))`；
- 注入后 `runTick` 被调用触发 hook：`aac.log` 出现 `root started: env=FORGE ...` 与 `bridge installed ...`（说明补丁后的字节码确实执行了分发）。

### 2) 真实 CB 2026.12.3 JVM（Java 25，`run_cb_1889.py` 离线脚本进程，已进入单人世界后注入，未带 `-javaagent`）

- `aac_inject.log`：`nativeAttach -> true (loaded classes=9724)`、`target loaded: IllllIIIIIlIllllIIIlIlIll`、
  `target loaded: IllllIllllIlIllIIIIlIlIIl`、`target owners=20 loaded=2`、
  `hook enter IllllIIIIIlIllllIIIlIlIll len=66196`、`hook enter IllllIllllIlIllIIIIlIlIIl len=19352`、
  `RetransformClasses(2) -> 0`、`done`；
- `agent.log`：`detected environment: CHEATBREAKER (java 25)`、
  `patched IllllIIIIIlIllllIIIlIlIll (native JVMTI, 2 hook spec(s))`、
  `patched IllllIllllIlIllIIIIlIlIIl (native JVMTI, 1 hook spec(s))`；
- `aac.log`：`root started: env=CHEATBREAKER ... modules=99 enabled=7`、`cb bridge installed: player=true world=true screen=true ...`、`cb overlay ready (font=CB FontRenderer, custom ortho)`；
- 游戏 stdout：`[AAC] started=true ticks=97 renders=445 ... avgTickMs=51.51 mc=IllllIIIIIlIllllIIIlIlIll`。

### 3) 尚待实机验证

- **Lunar Home 官方启动器**启动的游戏 JVM（Java 17 + `-XX:+DisableAttachMechanism` + Genesis 自定义类加载器）：流程与 CB 相同，
  待官方启动器实机轮验证；本轮离线 `run_lunar_1889.py` 因 Lunar 缓存内 Mixin 目标缺失（`@Mixin target net.kyori.adventure.text.AbstractComponent was not found`，与 AAC 无关）未能启动到可注入状态。
- **CB 官方启动器**（Electron 启动器进程路径）实机验证：离线脚本已通过，官方启动器待 Phase 5 回归。
