# AAC 核心微基准

此基准提供可重复运行的核心逻辑采样，补充[性能与测量](PERFORMANCE.md)中关于基准测试的计划。它不启动 Minecraft、不调用客户端渲染接口，也不需要第三方基准库。

## 测量内容与方法

`tools/bench/Benchmark.java` 在内存中创建 `Modules.createAll()` 返回的全部模块，将其注册到新的 `ModuleManager` 并全部启用。假游戏始终报告处于游戏和世界中，先执行 2,000 次预热，再对 `ModuleManager.tick(fakeGame)` 计时。默认正式采样 20,000 次，可通过位置参数更改。

另外各执行 100,000 次 HUD 坐标与朝向格式化，以及 ESP 方框投影。朝向调用现有 API `HudFormats.direction(float)`；投影使用固定相机矩阵和视口。每项会先做最多 1,000 次未计时调用，并将结果累积为 checksum，避免结果完全不可观察。输出每行是一个 JSON 对象，字段为 `name`、`ops`、`nsPerOp`、`msPerOp` 和 `checksum`。

该程序是简易微基准，不是 JMH：没有分叉 JVM、统计置信区间或完整的 GC/频率控制；预热也不等同于充分稳定的 JVM 预热。JIT 编译、垃圾回收、CPU 调度/睿频、后台负载以及 JDK 版本都会影响结果。它适合相同环境下快速观察回归，不应单独用于宣称客户端帧率或游戏内 tick 提升。测到的 tick 是“全部内置模块启用且假世界数据固定”的核心分发路径，不代表真实客户端所有模块行为。

## 运行

从仓库根目录运行。要求 PATH 中有 Python 3、JDK 的 `javac` 和 `java`，以及已编译的 AAC core/API 类：

```powershell
python tools/bench_core.py
python tools/bench_core.py 50000
python tools/bench_core.py --gradle
```

默认只编译基准 Java 文件，不自动运行 Gradle。缺少模块编译输出时，先运行 `gradle :aac-core:classes :aac-api:classes`，或使用 `--gradle` 让脚本调用仓库 Gradle Wrapper。编译产物放在 `tools/bench/build`。

## 当前环境实测

环境：2026-12-29，Windows 11 专业版，AMD Ryzen 9 8945HX，Zulu OpenJDK 21.0.11（`javac` 21.0.11），默认参数 20,000 tick 次数；模块类目录已存在。以下为一次直接运行结果：

```text
{"name":"modules.tick_all_enabled","ops":20000,"nsPerOp":559.885,"msPerOp":5.59885E-4,"checksum":485100000}
{"name":"hud.coords_and_direction","ops":100000,"nsPerOp":2747.263,"msPerOp":0.002747263,"checksum":3774325350819}
{"name":"esp.project_box","ops":100000,"nsPerOp":454.726,"msPerOp":4.54726E-4,"checksum":3411071609}
```

这些数值仅描述这台机器这次 JVM 进程的微基准采样。复测或比较改动时，应记录相同的 JDK、CPU、电源模式和后台负载，并多次独立运行。
