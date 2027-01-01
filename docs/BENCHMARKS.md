# AAC 核心微基准

[基准脚本](../tools/bench_core.py)在独立 JVM 中测量模块分发、HUD 文本格式化和 ESP 方框投影。它不启动 Minecraft，不调用客户端渲染接口，也不需要第三方基准库。

## 测量内容与方法

[Benchmark.java](../tools/bench/Benchmark.java) 在同一 JVM 中依次运行三项测试。下表说明每次操作（`op`）包含的工作。

| 测试项 | 每次操作 |
| --- | --- |
| `modules.tick_all_enabled` | 注册并启用 `Modules.createAll()` 返回的全部 99 个模块后，每次调用 `ModuleManager.tick(fakeGame)`，再读取 tick 计数和模块数。`FakeGame` 始终处于游戏和世界中，玩家位置和按键状态固定。 |
| `hud.coords_and_direction` | 随循环序号改变坐标和朝向，调用 `HudFormats.formatCoords()` 和 `HudFormats.direction(float)`，再计算两个字符串的哈希值。 |
| `esp.project_box` | 用预先计算的视图和投影矩阵，在 1920 × 1080 视口下调用一次 `EspModel.projectBox()`。方框位置随循环序号变化，尺寸固定。 |

模块测试先单独预热 2,000 次 tick。三项测试各自在 `measure()` 中执行 `min(1000, ops)` 次未计时操作。默认参数下，模块测试共预热 3,000 次，正式计时 20,000 次。位置参数或 `--iterations` 必须是正整数，只指定模块测试的计时次数。例如传入 `1` 时，模块测试共预热 2,001 次，只计时 1 次。HUD 和 ESP 仍各计时 100,000 次。

`measure()` 用 `System.nanoTime()` 记录正式循环的总耗时，除以 `ops` 得到 `nsPerOp`。校验值 `checksum` 包含 `measure()` 内的预热和正式循环结果，计时结束后才与 `volatile` 字段 `blackhole` 做异或并写回。每项输出一行 JSON，包含 `name`、`ops`、`nsPerOp`、`msPerOp` 和 `checksum`。

**这套脚本未使用 JMH。** 每次运行只用一个 JVM 采样，每项只计时一轮，没有置信区间。短暂预热不能保证 JIT 编译已稳定，垃圾回收、CPU 调度与睿频、后台负载和 JDK 版本也会影响结果。这些数据适合在相同环境下排查回归，不能据此推算客户端帧率或完整游戏 tick 的耗时。

## 运行

在 Windows 上从仓库根目录运行。默认从 `PATH` 查找 Python 3、`javac` 和 `java`。脚本使用 Windows 的分号分隔类路径。

```powershell
python tools/bench_core.py
python tools/bench_core.py 50000
python tools/bench_core.py --iterations 50000
python tools/bench_core.py --gradle
python tools/bench_core.py --output tools/bench/baseline.json
python tools/bench_core.py --baseline tools/bench/baseline.json --threshold 20
```

默认只编译基准 Java 文件，不自动运行 Gradle。脚本会检查 core 和 API 的类目录以及 core 的资源目录。缺少这些目录时，可先运行 `gradle :aac-core:classes :aac-api:classes`，或使用 `--gradle` 让脚本调用仓库 Gradle Wrapper。基准类编译到系统临时目录并在运行后清理。旧的位置参数仍然有效；`--iterations N` 是等价的具名写法。默认标准输出仍为每项一行原有格式的 JSON。

`--output FILE` 将本次采样写成 JSON 对象，包含 UTC 时间戳、Python/Java/操作系统环境、模块迭代数和各项指标。`--baseline FILE` 读取该格式的先前结果，按指标名比较 `nsPerOp`，并额外输出比较 JSON 行。变化百分比按 `(当前值 - 基线值) / 基线值 × 100` 计算，正值表示变慢。脚本按名称匹配指标，不检查环境、操作次数或校验值。比较前请核对这些字段。

仅当耗时增幅大于 `--threshold`（默认 20%，不能为负数）时，脚本才会发出回归警告并以状态码 `1` 退出。**同时使用两个参数时，请指定不同的文件路径。** 脚本先写入 `--output`，再读取 `--baseline`，使用同一路径会覆盖旧基线并让结果与自身比较。

## 当前环境实测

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

## 无窗口 UI 帧时间与渲染分配

[运行脚本](../tools/bench_ui.py)与核心微基准独立。准备 Python 3 和 JDK 21，把 `python`、`javac` 和 `java` 放在 `PATH` 中。从仓库根目录运行以下命令即可，无需预先构建 Gradle 产物。

```powershell
python tools/test_bench_ui.py
python tools/bench_ui.py --baseline tools/bench/ui-baseline.json
python tools/bench_ui.py --output ui-local.json
python tools/bench_ui.py --baseline ui-local.json --output ui-repeat.json
```

脚本用 `javac --release 8` 将[驱动](../tools/bench/UiBenchmark.java)和它引用的 core/API 源码编译到仓库下的临时目录，退出后清理。每次启动一个独立 JVM，设置 `-Djava.awt.headless=true -Xms256m -Xmx256m`。全部数据为固定输入，视口为 1920 × 1080。每个 `op` 的工作量如下。

| 项目 | 每次操作 |
| --- | --- |
| `clickgui.list_scroll` | `ClickGuiState.visibleModules` 从 128 个合成条目筛出 96 行，`scrollModulesBy` 每帧滚动 3 行，每 32 帧换向，在两端限位，读取 12 行可见内容。 |
| `hud.layout` | `HudLayout.stack` 用 24 组预先生成的宽高排列一列矩形，交替使用右上角和左下角锚点，读取各框边界。 |
| `hud.measure_truncate` | `TextGuiModel.width` 测量 24 条长短混合标签，随后逐条适配 72–103 像素的宽度。用 ASCII 6 像素、宽字 12 像素的固定字宽模拟字体，超宽时逐步测量前缀并保留 `...`。 |
| `render.project_2d` | `RenderMath.project` 把 128 个点投影到屏幕，逐帧平移视图矩阵，包含 16 个位于相机后方的点。 |
| `render.rect_batch` | 裁剪 128 个矩形，将每个矩形的四个顶点按 x、y、颜色写入复用的整数数组，遍历已写入的数据计算校验值。 |
| `ui.frame` | 在同一个计时循环内依次执行以上五项，直接测量一帧的总成本。 |

文本截断和矩形批处理采用等价模型，未加载系统字体、创建窗口或调用 OpenGL。计时包含结果校验的 CPU 开销，不含真实字形绘制、驱动提交、GPU 执行和垂直同步。模型帧耗时不能换算为客户端帧率。

### 采样和告警

默认每项预热 6 轮，再采样 9 轮，每轮 8,192 次操作，可用 `--warmup`、`--samples` 和 `--iterations` 调整。每轮重置滚动位置和帧序号，计时循环外将校验值写入 `volatile` 字段。同一项各轮校验值必须相同。标准输出每项一行 JSON，`--output` 另存含 UTC 时间、运行环境、参数、阈值和指标的完整报告。

- 耗时取各轮 `System.nanoTime()` 差值除以操作次数后的中位数。报告同时给出最小值、最大值和 `madPercent`（各轮耗时相对中位数的绝对偏差的中位数，再除以中位数乘 100）。这些波动指标描述各轮均值的变化，无法反映单帧长尾。
- 分配量取当前线程 `ThreadMXBean.getThreadAllocatedBytes` 的差值，按每次操作的字节数记录中位数和范围。它估算 Java 堆分配量，不衡量存活内存或显存。任一轮缺少计数时该项分配字段为 `null`，脚本提示并跳过该项分配比较，耗时仍参与比较。
- `--baseline` 读取指定报告的阈值，同时保存新报告时沿用这组阈值。[仓库基线](../tools/bench/ui-baseline.json)对耗时增长超过 25%，或分配增量超过 `max(16 B/op, 基线分配量 × 15%)` 的项目告警，退出码为 `1`。绝对下限也适用于零分配基线。未超限返回 `0`，格式、采样参数、项目或校验值不匹配返回 `2`。`--output` 与 `--baseline` 必须指向不同文件。
- 环境不同会提示，比较仍会执行。JIT、GC、CPU 频率和后台负载都会影响读数，建议在相同机器上用本地基线复测后再判断回归。

### 2027-01-01 实测

18:46:48 UTC 运行 `python tools/bench_ui.py --output tools/bench/ui-baseline.json`，再用 `python tools/bench_ui.py --baseline tools/bench/ui-baseline.json` 启动新 JVM 复测。环境为 Windows 11（10.0.26100，AMD64）、AMD Ryzen 9 8945HX、Python 3.13.14、OpenJDK 21.0.11。两次均使用默认参数，退出码均为 `0`。六项校验值和分配中位数一致。

| 项目 | 基线 ns/op | 基线范围 ns/op | 基线 MAD % | 两次 B/op | 复测 ns/op |
| --- | ---: | ---: | ---: | ---: | ---: |
| `clickgui.list_scroll` | 816.516 | 696.838–885.864 | 6.488 | 1376 | 752.112 |
| `hud.layout` | 215.515 | 205.591–220.984 | 1.920 | 880 | 206.262 |
| `hud.measure_truncate` | 3984.998 | 3542.151–5123.035 | 6.538 | 15232 | 3782.263 |
| `render.project_2d` | 1503.186 | 1487.903–1608.386 | 1.017 | 4096 | 1595.789 |
| `render.rect_batch` | 1503.455 | 1398.755–1692.065 | 5.723 | 0 | 1590.649 |
| `ui.frame` | 8391.650 | 7384.717–10315.698 | 5.087 | 21584 | 8298.035 |
