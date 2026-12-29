# AAC 核心微基准

[基准脚本](../tools/bench_core.py)在独立 JVM 中测量模块分发、HUD 文本格式化和 ESP 方框投影。它不启动 Minecraft，不调用客户端渲染接口，也不需要第三方基准库。

## 测量内容与方法

[Benchmark.java](../tools/bench/Benchmark.java) 在同一 JVM 中依次运行三项测试。下表说明每次操作（`op`）包含的工作。

| 测试项 | 每次操作 |
| --- | --- |
| `modules.tick_all_enabled` | 注册并启用 `Modules.createAll()` 返回的全部 99 个模块后，每次调用 `ModuleManager.tick(fakeGame)`，再读取 tick 计数和模块数。`FakeGame` 始终处于游戏和世界中，玩家位置和按键状态固定。 |
| `hud.coords_and_direction` | 随循环序号改变坐标和朝向，调用 `HudFormats.formatCoords()` 和 `HudFormats.direction(float)`，再计算两个字符串的哈希值。 |
| `esp.project_box` | 用预先计算的视图和投影矩阵，在 1920 × 1080 视口下调用一次 `EspModel.projectBox()`。方框位置随循环序号变化，尺寸固定。 |

模块测试先单独预热 2,000 次 tick。三项测试各自在 `measure()` 中执行 `min(1000, ops)` 次未计时操作。默认参数下，模块测试共预热 3,000 次，正式计时 20,000 次。位置参数必须是正整数，只指定模块测试的计时次数。例如传入 `1` 时，模块测试共预热 2,001 次，只计时 1 次。HUD 和 ESP 仍各计时 100,000 次。

`measure()` 用 `System.nanoTime()` 记录正式循环的总耗时，除以 `ops` 得到 `nsPerOp`。校验值 `checksum` 包含 `measure()` 内的预热和正式循环结果，计时结束后才与 `volatile` 字段 `blackhole` 做异或并写回。每项输出一行 JSON，包含 `name`、`ops`、`nsPerOp`、`msPerOp` 和 `checksum`。

**这套脚本未使用 JMH。** 每次运行只用一个 JVM 采样，每项只计时一轮，没有置信区间。短暂预热不能保证 JIT 编译已稳定，垃圾回收、CPU 调度与睿频、后台负载和 JDK 版本也会影响结果。这些数据适合在相同环境下排查回归，不能据此推算客户端帧率或完整游戏 tick 的耗时。

## 运行

在 Windows 上从仓库根目录运行。默认从 `PATH` 查找 Python 3、`javac` 和 `java`。脚本使用 Windows 的分号分隔类路径。

```powershell
python tools/bench_core.py
python tools/bench_core.py 50000
python tools/bench_core.py --gradle
```

默认只编译基准 Java 文件，不自动运行 Gradle。脚本会检查 core 和 API 的类目录以及 core 的资源目录。缺少这些目录时，可先运行 `gradle :aac-core:classes :aac-api:classes`，或使用 `--gradle` 让脚本调用仓库 Gradle Wrapper。基准类编译到 `tools/bench/build`。

## 当前环境实测

2026-12-29 在 Windows 11 专业版、AMD Ryzen 9 8945HX、Zulu OpenJDK 21.0.11（`javac` 21.0.11）上运行 `python tools/bench_core.py`。使用已有的 core/API 编译产物和默认参数。当前版本有 99 个内置模块，中英文语言文件各有 441 个顶层翻译键，核对方法见[冒烟测试](SMOKE_TEST.md)。

两次采样的操作次数相同。表中差值为本次读数减去同日较早的读数，单位为纳秒/次。

| 测试项 | `ops` | 本次 `nsPerOp` | 上次 `nsPerOp` | 差值 |
| --- | ---: | ---: | ---: | ---: |
| `modules.tick_all_enabled` | 20000 | 542.805 | 559.885 | −17.080 |
| `hud.coords_and_direction` | 100000 | 2720.763 | 2747.263 | −26.500 |
| `esp.project_box` | 100000 | 440.973 | 454.726 | −13.753 |

三项读数均低于上次。仅凭两次单轮采样无法区分代码改动与运行波动。复测时应固定 JDK、CPU 和电源模式，记录后台负载，并多次独立运行。

同日的 Minecraft 1.8.9 冒烟测试中，CB 在 19:28 记录了 `ticks=36 renders=156 avgTickMs=48.75`，Lunar 在 19:30 记录了 `ticks=393 avgTickMs=53.71`。这些毫秒数是客户端相邻 tick 的平均间隔。与 17:58 的对照及统计口径见[性能与测量](PERFORMANCE.md)。

<details>
<summary>同日较早一次采样的完整 JSON 输出</summary>

```text
{"name":"modules.tick_all_enabled","ops":20000,"nsPerOp":559.885,"msPerOp":5.59885E-4,"checksum":485100000}
{"name":"hud.coords_and_direction","ops":100000,"nsPerOp":2747.263,"msPerOp":0.002747263,"checksum":3774325350819}
{"name":"esp.project_box","ops":100000,"nsPerOp":454.726,"msPerOp":4.54726E-4,"checksum":3411071609}
```

</details>
