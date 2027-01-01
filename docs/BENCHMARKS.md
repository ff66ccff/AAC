# AAC 核心微基准

[基准脚本](../tools/bench_core.py)在独立 JVM 中测量模块分发、HUD 文本格式化和 ESP 方框投影。它不启动 Minecraft，不调用客户端渲染接口，也不需要第三方基准库。

## 测量内容与方法

[Benchmark.java](../tools/bench/Benchmark.java) 在每个独立 JVM 中依次运行三项测试。脚本默认启动 5 个独立 JVM，按指标汇总中位数。下表说明每次操作（`op`）包含的工作。

| 测试项 | 每次操作 |
| --- | --- |
| `modules.tick_all_enabled` | 注册并启用 `Modules.createAll()` 返回的全部 99 个模块后，每次调用 `ModuleManager.tick(fakeGame)`，再读取 tick 计数和模块数。`FakeGame` 始终处于游戏和世界中，玩家位置和按键状态固定。 |
| `hud.coords_and_direction` | 随循环序号改变坐标和朝向，调用 `HudFormats.formatCoords()` 和 `HudFormats.direction(float)`，再计算两个字符串的哈希值。 |
| `esp.project_box` | 用预先计算的视图和投影矩阵，在 1920 × 1080 视口下调用一次 `EspModel.projectBox()`。方框位置随循环序号变化，尺寸固定。 |

模块测试先单独预热 10,000 次 tick。三项测试各自在 `measure()` 中执行 `min(10000, ops)` 次未计时操作。默认参数下，模块测试共预热 20,000 次，正式计时 200,000 次。位置参数或 `--iterations` 指定每个 JVM 样本的模块计时次数，必须是正整数。例如传入 `1` 时，模块测试仍先完成 10,000 次单独预热，`measure()` 只执行 1 次未计时操作和 1 次正式计时。HUD 和 ESP 各计时 1,000,000 次，用更长的循环减少短样本噪声。

`measure()` 用 `System.nanoTime()` 记录正式循环的总耗时，除以 `ops` 得到单个 JVM 样本的 `nsPerOp`。预热结果会写入 `blackhole`，输出的 `checksum` 只汇总正式循环。Python runner 收集独立 JVM 样本后将 `nsPerOp` 的中位数写入同名字段，并附带 `medianNsPerOp`、`minNsPerOp`、`maxNsPerOp`、`spreadPercent` 和 `sampleNsPerOp`。

**这套脚本未使用 JMH。** 多个独立 JVM 和中位数降低了短循环中 JIT 编译、垃圾回收、CPU 调度与睿频的影响，但没有置信区间。`spreadPercent` 按 `(maxNsPerOp - minNsPerOp) / medianNsPerOp × 100` 计算，用于显示样本波动。结果适合在相同环境下排查回归，不能据此推算客户端帧率或完整游戏 tick 的耗时。

## 运行

在 Windows 上从仓库根目录运行。默认从 `PATH` 查找 Python 3、`javac` 和 `java`。脚本使用 Windows 的分号分隔类路径。

```powershell
python tools/bench_core.py
python tools/bench_core.py 50000
python tools/bench_core.py --iterations 200000 --samples 5
python tools/bench_core.py --iterations 200000 --samples 7
python tools/bench_core.py --gradle
python tools/bench_core.py --output tools/bench/baseline.json
python tools/bench_core.py --baseline tools/bench/baseline.json --threshold 20
```

默认只编译基准 Java 文件，不自动运行 Gradle。脚本会检查 core 和 API 的类目录以及 core 的资源目录。缺少这些目录时，可先运行 `gradle :aac-core:classes :aac-api:classes`，或使用 `--gradle` 让脚本调用仓库 Gradle Wrapper。基准类编译到系统临时目录并在运行后清理。旧的位置参数仍然有效，`--iterations N` 是等价的具名写法，`--samples N` 控制独立 JVM 数量。默认标准输出仍为每项一行 JSON，`nsPerOp` 表示样本中位数。

`--output FILE` 将本次采样写成 JSON 对象，包含 UTC 时间戳、Python/Java/操作系统环境、模块迭代数、样本数和各项指标。`--baseline FILE` 读取该格式的先前结果，按指标名比较中位数 `nsPerOp`，并额外输出比较 JSON 行。变化百分比按 `(当前值 - 基线值) / 基线值 × 100` 计算，正值表示变慢。脚本仍不自动判断环境是否适合比较，运行前请核对环境、操作次数和样本数。

仅当耗时增幅大于 `--threshold`（默认 20%，不能为负数）时，脚本才会发出回归警告并以状态码 `1` 退出。**同时使用两个参数时，请指定不同的文件路径。** 脚本先写入 `--output`，再读取 `--baseline`，使用同一路径会覆盖旧基线并让结果与自身比较。

## 2027-01-01 稳定性修复后的实测

本轮先用改动前的单样本口径连续运行 6 次 `python tools/bench_core.py --iterations 20000`。`modules.tick_all_enabled` 读数依次为 `977.850`、`1095.790`、`1219.200`、`1286.840`、`893.915` 和 `898.705` ns/op，范围为 `893.915` 到 `1286.840` ns/op，最大值比最小值高 `43.96%`。六次 checksum 都为 `485100000`，说明波动来自计时过程，而不是操作结果变化。

本次改动让每个样本使用独立 JVM，默认将 tick 计时次数从 20,000 提高到 200,000，并将 Java 预热提高到 10,000 次独立 tick 和每项最多 10,000 次操作。Python runner 默认采集 5 个样本，以中位数作为基线值。生产模块逻辑没有修改。

正式基线于 **2027-01-01 18:57:02 UTC** 运行 `python tools/bench_core.py --gradle --output tools/bench/baseline.json`，退出码为 `0`。Gradle 输出 `BUILD SUCCESSFUL in 2s`，4 项任务均为 `UP-TO-DATE`。环境为 Windows 11（10.0.26100，AMD64）、AMD Ryzen 9 8945HX、Python 3.13.14、Zulu OpenJDK 21.0.11 LTS 和 `javac` 21.0.11。

正式基线的中位数和样本范围如下。表中 `spreadPercent` 是该指标 5 个独立 JVM 样本的最大值与最小值相对中位数的百分比。

| 测试项 | `ops` | 中位数 `nsPerOp` | 最小值 | 最大值 | `spreadPercent` | checksum |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| `modules.tick_all_enabled` | 200000 | 354.618 | 347.405 | 365.071 | 4.98% | 46020000000 |
| `hud.coords_and_direction` | 1000000 | 864.2003 | 728.0867 | 888.6864 | 18.58% | -44667970420 |
| `esp.project_box` | 1000000 | 130.5036 | 97.0043 | 160.5136 | 48.66% | 33772992495 |

与覆盖前的单样本文件读数相比，新的中位数分别变化了 tick `-59.03%`、HUD `-85.23%` 和 ESP `-91.06%`。这是预热、操作次数和汇总口径共同变化后的基线迁移，不能解释为生产代码加速。旧文件的单样本读数与新基线只用于记录前后测量数据，不用于跨口径回归判断。

正式基线之后于 **2027-01-01 18:57:35 UTC** 运行 `python tools/bench_core.py --output tools/bench/repeat.json --baseline tools/bench/baseline.json --threshold 20`，退出码为 `0`。复测中位数相对正式基线的变化为 tick `-0.75%`、HUD `-16.18%`、ESP `-27.45%`，没有一项变慢超过 `+20%` 阈值。复测的 tick 样本范围为 `341.8285` 到 `352.973` ns/op，`spreadPercent` 为 `3.17%`。三项复测 checksum 分别为 `46020000000`、`-44667970420` 和 `33772992495`，均与正式基线一致。

下面保留旧版单样本测量记录，作为波动问题的历史证据。

## 历史单样本记录

2026-12-29 12:30:22 UTC 运行 `python tools/bench_core.py --output tools/bench/baseline.json`，退出码为 `0`。本次使用已有的 core 和 API 编译产物，按默认次数采样。环境为 Windows 11（10.0.26100，AMD64）、AMD Ryzen 9 8945HX、Python 3.13.14、Zulu OpenJDK 21.0.11 LTS 和 `javac` 21.0.11。

下表按指标名将[新基线](../tools/bench/baseline.json)与覆盖前保存的旧读数（同日 12:03:32 UTC）对比。两次记录的环境、操作次数和各项 `checksum` 均一致。百分比按脚本公式另行计算，本次命令未传入 `--baseline`。

| 测试项 | `ops` | 旧基线 `nsPerOp` | 新基线 `nsPerOp` | 耗时变化 | 在 ±20% 内 |
| --- | ---: | ---: | ---: | ---: | :---: |
| `modules.tick_all_enabled` | 20000 | 1474.435 | 865.540 | -41.30% | 否 |
| `hud.coords_and_direction` | 100000 | 6636.982 | 5849.131 | -11.87% | 是 |
| `esp.project_box` | 100000 | 1368.277 | 1459.685 | +6.68% | 是 |

**三项中有两项在 ±20% 内。** 模块 tick 耗时下降 41.30%，超出下限。HUD 耗时下降 11.87%，ESP 耗时上升 6.68%。没有一项变慢超过 20%。两次测量均为单轮采样，需在相同条件下多次复测才能判断差异是否稳定。

当前版本有 99 个内置模块，中英文语言文件各有 740 个顶层翻译键，核对方法见[冒烟测试](SMOKE_TEST.md)。同日的 Minecraft 1.8.9 冒烟测试中，CB 在 19:28 记录了 `ticks=36 renders=156 avgTickMs=48.75`，Lunar 在 19:30 记录了 `ticks=393 avgTickMs=53.71`。这些毫秒数是客户端相邻 tick 的平均间隔。与 17:58 的对照及统计口径见[性能与测量](PERFORMANCE.md)。

<details>
<summary>12:30:22 UTC 基线采样的标准输出（3 行 JSON）</summary>

```text
{"name":"modules.tick_all_enabled","ops":20000,"nsPerOp":865.54,"msPerOp":0.0008655399999999999,"checksum":485100000}
{"name":"hud.coords_and_direction","ops":100000,"nsPerOp":5849.131,"msPerOp":0.0058491310000000005,"checksum":3774325350819}
{"name":"esp.project_box","ops":100000,"nsPerOp":1459.685,"msPerOp":0.0014596849999999998,"checksum":3411071609}
```

</details>

### 同日复测

以下两轮均使用默认操作次数，百分比相对 **12:30:22 UTC 的新基线** 计算。表中耗时单位为 ns/op。两轮的各项校验值都与新基线一致。

| 复测方式 | 模块 tick | HUD | ESP | 退出码 |
| --- | ---: | ---: | ---: | ---: |
| `--output`（12:32:51 UTC） | 1110.755（+28.33%） | 6744.144（+15.30%） | 1462.527（+0.19%） | 0 |
| `--baseline tools/bench/baseline.json --threshold 20` | 1612.420（+86.29%） | 6118.817（+4.61%） | 1002.068（-31.35%） | 1 |

第一轮只保存结果，未启用阈值检查。记录读数后已逐字节恢复新基线。第二轮中，模块 tick 变慢超过 20%，脚本发出回归警告。ESP 耗时下降超过 20%，超出双向范围，但未触发警告。模块 tick 在两轮复测中均超过阈值，首次采样的降幅未能稳定复现。

### 13:14 UTC 基线对比复测

2026-12-29 运行 `python tools/bench_core.py --baseline tools/bench/baseline.json`，退出码为 `0`，使用默认操作次数和 20% 回归阈值。基线文件未被覆盖。此命令不输出本次环境记录，因而不能从该输出确认环境字段；三项 `checksum` 与基线一致。单次微基准读数仍可能受 JIT 和系统负载影响。

| 测试项 | `ops` | 基线 `nsPerOp` | 实测 `nsPerOp` | 实测 `msPerOp` | 耗时变化 | 超过 +20% 阈值 |
| --- | ---: | ---: | ---: | ---: | ---: | :---: |
| `modules.tick_all_enabled` | 20000 | 865.540 | 646.395 | 0.000646395 | -25.32% | 否 |
| `hud.coords_and_direction` | 100000 | 5849.131 | 3279.579 | 0.003279579 | -43.93% | 否 |
| `esp.project_box` | 100000 | 1459.685 | 522.966 | 0.000522966 | -64.17% | 否 |

本轮三项均较基线更快，脚本未触发回归警告。变化百分比由脚本按 `(当前值 - 基线值) / 基线值 × 100` 计算。由于它们是单 JVM 单轮结果，不能据此判断性能提升稳定或解释此前复测波动。

```text
{"name":"modules.tick_all_enabled","ops":20000,"nsPerOp":646.395,"msPerOp":0.000646395,"checksum":485100000}
{"name":"hud.coords_and_direction","ops":100000,"nsPerOp":3279.579,"msPerOp":0.0032795790000000003,"checksum":3774325350819}
{"name":"esp.project_box","ops":100000,"nsPerOp":522.966,"msPerOp":0.000522966,"checksum":3411071609}
{"comparison":{"name":"modules.tick_all_enabled","baselineNsPerOp":865.54,"currentNsPerOp":646.395,"changePercent":-25.318876077362106,"regressed":false}}
{"comparison":{"name":"hud.coords_and_direction","baselineNsPerOp":5849.131,"currentNsPerOp":3279.579,"changePercent":-43.93049155507032,"regressed":false}}
{"comparison":{"name":"esp.project_box","baselineNsPerOp":1459.685,"currentNsPerOp":522.966,"changePercent":-64.17268109215344,"regressed":false}}
```

### Gradle 编译后的最新源码复跑

2026-12-29 运行 `python tools/bench_core.py --gradle --baseline tools/bench/baseline.json`，先调用 `:aac-core:classes :aac-api:classes`，随后完成基准；退出码为 `0`。Gradle 输出为 `BUILD SUCCESSFUL in 3s`（4 actionable tasks，1 executed，3 up-to-date）。脚本仍只按指标名比较，结果如下：

| 测试项 | `ops` | 基线 `nsPerOp` | 实测 `nsPerOp` | 实测 `msPerOp` | 耗时变化 | 超过 +20% 阈值 |
| --- | ---: | ---: | ---: | ---: | ---: | :---: |
| `modules.tick_all_enabled` | 20000 | 865.540 | 532.130 | 0.000532130 | -38.52% | 否 |
| `hud.coords_and_direction` | 100000 | 5849.131 | 2757.874 | 0.002757874 | -52.85% | 否 |
| `esp.project_box` | 100000 | 1459.685 | 308.220 | 0.000308220 | -78.88% | 否 |

三项 `checksum` 分别为 `485100000`、`3774325350819` 和 `3411071609`，与基线相同。此命令确保 Gradle 类任务已执行或确认 up-to-date；它不单独证明源码文件均重新编译（日志显示部分任务为 `UP-TO-DATE`）。本结果仍是单 JVM 单轮采样，不能据此认定这些下降稳定可复现。

在提交 `0de655845b7b69751f6b77962d35a06162f64d5d` 成为当前 clean HEAD 后，于 2026-12-29 13:34 UTC 再运行同一命令。Gradle 输出 `BUILD SUCCESSFUL in 3s`，4 项任务均为 `UP-TO-DATE`；基准退出码 `0`。本轮 `nsPerOp` / `msPerOp` 和相对基线变化为：模块 tick `606.565` / `0.000606565`（-29.92%），HUD `2578.025` / `0.002578025`（-55.92%），ESP `333.264` / `0.000333264`（-77.17%）。三项 checksum 与基线相同，未触发回归阈值。读数与上一次不同，符合单轮微基准存在波动的限制。

## 2026-12-30 复测

`python tools/bench_core.py`（本机 Windows，未用 JMH）：`modules.tick_all_enabled` 617.83 ns/op、`hud.coords_and_direction` 3219.84 ns/op、`esp.project_box` 485.44 ns/op。与收工前 542.8 / 2720.8 / 740.0 ns/op 的差异属单次运行与机器噪声（`tools/bench/baseline.json` 未更新，比较时请先 `--output` 再 `--baseline`）。
