# CheatBreaker 1.8.9 接线计划

适用于 CB 2026.11.0。本文只记录 `CbBridge` 的接线状态；字段名称和静态证据见 [CB_KEYBINDING.md](CB_KEYBINDING.md)、[CB_WORLD_ENTITIES.md](CB_WORLD_ENTITIES.md)、[CB_FIELDS_WORLD.md](CB_FIELDS_WORLD.md)。

## 已完成或已确认

| 项目 | 涉及的 `CbBridge` 方法 | 验收标准 |
| --- | --- | --- |
| GameSettings 字段与四个按键字段 | `bind()`、`bindKeys()`、`attackKeyDown()`、`useKeyDown()`、`forwardKeyDown()`、`jumpKeyDown()`；GameSettings 字段为 `IlIIIllIIIlllIllIlIIIIlIl`，四个字段为 `IlIIIlIlIIlllIllIlIIIIllI`、`IlIIIllIIIllIlllIlIIIIIlI`、`IlIllIIIllIIlIIllIllIIIIl`、`IlIIlllIIIllIlIIIllIIIlII`。 | `fSettings` 和四个按键 `Field` 能从当前 GameSettings 实例解析；按键读取跟随对应字段，不依赖固定的 W/空格键码。 |
| KeyBinding 按下字段 | `bind()`、`pressed()` 以及四个 `*KeyDown()` 方法；按下字段为 `IllllIIlIIIlllllIIIlIlIlI`。 | 实测日志中每个按键都能在按下时读到 `true`、松开时读到 `false`，且不会把事件计数 getter 当作持续按住状态。 |
| Minecraft、WorldClient、Screen 字段修正 | `bind()`、`mcField()`、`inWorld()`、`renderOverlay()`；当前世界字段为 `IllIIIIIIllllIlIIIIIllIIl`，Screen 字段为 `IllIIlIIllIIlIlIIllIlIIll`。 | 反射绑定命中正确的 WorldClient 和当前 Screen 字段；进入世界时 `inWorld()` 能同时取得世界和玩家，未进入世界时返回假。 |
| 实体总列表字段 | `ensureWorld()`、`espTargets()`；World 父类的实体列表字段为 `IlIIIIIlIIlIllIIIIllIIIll`。 | `ensureWorld()` 优先解析这个 `List<Entity>` 字段，且能从 WorldClient 的继承链取得；列表字段定位本身已完成，列表为空时的运行时行为仍按下表验收。 |
| Entity 名称方法 | `bind()`、`espTargets()`；名称方法为无参 `String f_()`。 | `mGetEntityName` 优先绑定 `f_()`，对实体调用后得到名称；实际目标能否从列表进入 HUD 仍属于 `espTargets()` 的未完成验收。 |
| 盔甲与药水 | `fillArmor()`、`fillPotions()`；运行时玩家类为 `IlIIIlIlIIlllIIlIlllIlIlI`，背包字段 `IlIIllIlllIlIlIIIIIIllIIl`，盔甲数组 `IlIIIIlIIlIlIlIllllIlIllI`，药水 Map `IlIIIllIIIIIIIIllIIllIllI`。 | ✅ 已接入。`fillArmor()` 按数组下标映射四个装备槽并读取名称及剩余耐久；`fillPotions()` 遍历 Map values，使用 PotionEffect 的 id、duration、amplifier getter 填充模型。 |
| CB 聊天命令 hook | `CoreBridge.install()`、`RootState.handleChatMessage()`，以及 agent 的 `aac.chat` Function hook。 | 普通聊天返回未消费；以 `.` 开头的 AAC 命令进入命令分发并被消费。当前 hook 已接通，相关路径有 `ChatCommandHookTest` 覆盖；CB 内反馈显示仍依赖 `GameApi.sendChat()` 的具体桥接实现。 |
| health、hurt、fps、KeyBinding 实测日志 | `playerHealth()`、`playerHurtTime()`、`fps()`、`keyCodeOf()`、`pressed()` 及四个 `*KeyDown()` 方法。 | 现有 CB 实测日志已确认生命值、受击时间、帧计数和 KeyBinding 读取链路可工作：生命值随游戏状态变化，受击时间递减，FPS 读数变化，按键状态能在按下/松开间切换。这里只确认读取链路，不延伸为 HUD 数据已经完整。 |

## 未完成项

| 项目 | 涉及的 `CbBridge` 方法 | 验收标准 |
| --- | --- | --- |
| `espTargets()` 运行时空列表、距离过滤和血量 | `ensureWorld()`、`espTargets()`、`player()`、`readDouble()`；名称读取使用 `mGetEntityName`。 | 在世界中确有其他玩家时，`espTargets()` 返回非本地玩家；世界为空、切换世界或重新绑定后不会永久卡在空列表；按设定距离排除远处目标；每个目标的坐标、名称和血量来自实际实体并随状态更新。当前代码仍可能因首次世界为空而把 `worldBound` 固定为真，距离没有过滤，血量固定为 `20.0`，所以不能标记完成。 |
| 准星目标信息 | `targetName()`、`targetHealth()`、`hasTarget()`。 | 仍待运行时定位并接入目标实体；目标存在时三个方法需返回一致数据，目标消失时清空或返回约定的 `null`、`-1`、`false`。当前仍分别返回 `null`、`-1.0`、`false`。 |
| CB 聊天命令反馈 | `CbBridge.chat(String)`、`CbBridge.notify(String)`、`GameApi.sendChat(String)`。 | AAC 命令执行后的反馈能在 CB 内显示或发送；当前 `CbBridge.chat(String)` 为空，`notify()` 仍只是调用它，所以 hook 已能拦截命令，但 CB 反馈通道还不能标记完成。 |
| HUD 数据源 | `install()`、`renderOverlay()`、`espTargets()`、`fillArmor()`、`fillPotions()`、`targetName()`、`targetHealth()`、`hasTarget()`。 | `OverlayRenderer` 从 `CbBridge` 取得实时 ESP、盔甲、药水和准星目标数据；进入、退出和重进世界后数据正确刷新，不显示固定血量或残留目标。当前 `install()` 已将 `this` 作为 `HudSource` 传给渲染器，但数据源方法尚未全部提供真实数据，因此 HUD 接线仍未完成。 |

## 验收顺序

1. 先在 CB 实例中确认世界进出、按键按下/松开、生命值、受击时间和 FPS 日志持续有效。
2. 再验证实体列表在世界切换和其他玩家进出时的内容，完成 `espTargets()` 的空列表、距离和血量验收。
3. 最后验证盔甲、药水 HUD 的实际显示，并定位准星目标信息、验证 HUD 渲染和 CB 聊天反馈；退出并重进世界后不得残留上一局数据。
