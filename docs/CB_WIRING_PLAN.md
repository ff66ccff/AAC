# CheatBreaker 1.8.9 接线计划

适用于 CB 2026.11.0。字段依据见 [CB_FIELDS_MORE.md](CB_FIELDS_MORE.md)，客户端入口和继承链见 [CB_FINDINGS.md](CB_FINDINGS.md)。以下清单描述后续改动，当前 `CbBridge` 仍有占位返回值。

## 1. 已确认的 CB 字段与方法

| 语义 | 所属类 | 字段或方法 | 读取依据 |
| --- | --- | --- | --- |
| health | 玩家继承链上的 `IllIIllIlIllllllllIlIlIlI` | `IlIlIlIllIlIlllIllIIIlIlI()` → `float` | getter 从字段 `IllIlllIIIIIlIIlIIIIlIlIl` 取得 DataWatcher，调用 `IlIlIlIIlIIllIIIlllIIlIII(int)` 读取 id `6`。 |
| hurtTime | 同上 | `IllllIIIlIIIlIllIIIIIllIl:int` | 受击时置为 10，随后每 tick 递减至 0。 |
| maxHurtTime | 同上 | `IllIlIlIlllIIlIIlIIIlIIIl:int` | 受击时同样置为 10，不参与上述倒计时。 |
| fpsCounter | Minecraft `IlIIIlIlIllIllIllIIllIlIl` | `IlIllIIlllllIlIlIlIllIlll:int` | 每帧加 1，约每秒将结果写入静态字段 `IllIIIlIllIIIIlllIIllIIll` 后清零。 |
| KeyBinding 当前键码 | `IlIlIIlllIlIIllIlIllIIlII` | `IlIIIlIllIlIlIlIlIIIIIIll()` → `int` | 返回当前绑定的键码，与默认键码 getter 有别。 |
| KeyBinding 按下状态 | 同上 | `IlIlIllllIIIllIlIlIIlIllI()` → `boolean` | `CB_FIELDS_MORE.md` 记录该方法读取 `IllllIIlIIIlllllIIIlIlIlI`，与现有 `fPressed` 一致。 |

**名称核对**　需求给出的按下状态 getter 为 `IlIlIllllIIIllIlIIlIllI()`，与表中的字节码记录相差两个字符。接入前在目标补丁中核对无参、返回 `boolean` 且读取 `fPressed` 所指字段的方法。WorldClient 类名也有差异，见下文。

## 2. CbBridge 接入清单

在 `bind()` 中缓存反射字段和方法。生命值与受击字段从 `IllIIllIlIllllllllIlIlIlI` 开始查找。现有 `CB_ENTITY` 指向其父类，`field()` 只向上查找，从父类起查会漏掉子类成员。

- [ ] `playerHealth()` 通过 `player()` 取当前玩家，读取 `IllIlllIIIIIlIIlIIIIlIlIl`，在该 DataWatcher 上调用 `IlIlIlIIlIIllIIIlllIIlIII(6)` 返回生命值。用玩家的 `IlIlIlIllIlIlllIllIIIlIlI()` 交叉验证。玩家或同步数据不可用时沿用 `20f`。
- [ ] `playerHurtTime()` 读取当前玩家的 `hurtTime`，失败时返回 `0`。`maxHurtTime` 仅用于核对受击时长。
- [ ] `fps()` 从 `minecraft` 实例读取 `fpsCounter`，失败时返回 `0`。该读数表示本轮已累计的帧数，显示时会周期性回落。
- [ ] `keyCodeOf()` 优先调用当前键码 getter，避免扫描所有整数时误取默认键码。`pressed()` 先调用核对后的状态 getter，仅在方法缺失或调用失败时回退到 `fPressed`。移除入口处对 `fPressed == null` 的提前返回，确保只找到 getter 时仍可读键。正常返回的 `false` 表示松开。
- [ ] `bindMovementKeys()` 目前按 W 和空格的键码 17、57 识别前进和跳跃。交换键位后会认反动作，需按 GameSettings 中的动作字段定位绑定，再用 getter 读取当前键码。

### 待扫描的 HUD 数据

- [ ] `espTargets()` 需要定位 CB 的 `world.playerEntities`。需求给出的 WorldClient 为 `IlIIIllIlIIIlIlIlllIlIl`，`CB_FINDINGS.md` 记录为 `IlIIIllIlIIIlIIIlIIIlllIl`。先核对 `fWorld`（`IllIIlIIllIIlIlIIllIlIIll`）的实际类型，再扫描该类及父类，通过玩家加入和离开时的列表变化确认字段。排除本地玩家，未定位或未进入世界时返回空列表。
- [ ] `fillArmor()` 需再扫描玩家物品栏、盔甲槽和装备耐久字段。`fillPotions()` 需再扫描当前药水效果集合、效果类型、等级和剩余时间。退出世界时清空两个模型。
- [ ] `CbBridge` 尚未声明实现 `HudSource`。接入接口时还需补齐准星目标方法 `targetName()`、`targetHealth()`、`hasTarget()`，未知目标分别返回 `null`、`-1`、`false`。
- [ ] 实现接口后，参照 `VanillaBridge.install()`，将 `CbBridge.install()` 构造 `OverlayRenderer` 时的最后一个参数从 `null` 改为 `this`。否则渲染器遇到 `source == null` 会跳过 ESP 和装备、药水数据读取。

### tick 模块接线

`CbBridge.tick()` 目前只调用 `RootState.get().tick()`。参照 `VanillaBridge.tick()`，保留每 tick 一次的核心调用，逐项核对后续模块依赖。`applyJumpReset()` 还需要前进键、着地状态和跳跃方法，`applyConsumables()` 还需要快捷栏物品识别、选槽与使用操作。仅替换生命值和受击时间的占位值不会自动接通这些模块。

## 3. 风险与回归验证

CB 更新可能改变混淆名。换版本后重新核对声明类、字段类型和方法签名。只缓存反射成员，每次从当前玩家和世界取值，避免重生或切换世界后继续读取旧对象。默认值可能掩盖绑定失败，需结合实际状态变化验证。

1. 修改 `CbBridge.java` 后，在仓库根目录运行 `gradle test`（Windows 可用 `.\gradlew.bat test`）。通过后运行 `.\gradlew.bat :aac-agent:shadowJar`，确保本次启动使用最新构建。
2. 在仓库根目录用 PowerShell 运行 `python tools/run_cb_1889.py --seconds 60 --jvm-arg="-javaagent:$PWD/modules/aac-agent/build/libs/aac-agent.jar"`。脚本默认不加载 agent。手动验证时可用 `--seconds 0` 让游戏保持运行。
3. 检查本次启动后 `~/.aac/logs/aac.log` 新增的 `cb bridge installed`（指定 `aac.home` 时查看该目录下的 `logs/aac.log`）。再查看脚本打印的 `log:` 路径（默认 `%TEMP%\cb_run.out`）。`StatsThread` 每 5 秒向标准输出写一次统计，确认同一进程至少两条 `[AAC] started=true` 记录中的 `ticks` 递增。仅有旧安装记录、仅一条统计或计数停滞均不能判定通过。
4. 进入世界后受击并回血，核对生命值与游戏显示一致，受击倒计时递减至 0。连续观察数秒，确认帧计数累加并清零。交换前进和跳跃键后重新进入游戏，确认按下、松开分别对应正确动作。
5. HUD 接入后，验证其他玩家进出、穿脱盔甲、药水生效与到期。退出并重进世界，确认列表和模型没有残留数据，日志没有新增反射异常。
