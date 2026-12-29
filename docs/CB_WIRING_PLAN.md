# CheatBreaker 1.8.9 接线计划

适用于 CB 2026.11.0。本文只记录 `CbBridge` 的接线状态；字段名称和静态证据见 [CB_KEYBINDING.md](CB_KEYBINDING.md)、[CB_WORLD_ENTITIES.md](CB_WORLD_ENTITIES.md)、[CB_FIELDS_WORLD.md](CB_FIELDS_WORLD.md)。

## 已完成或已确认

| 项目 | 涉及的 `CbBridge` 方法 | 验收标准 |
| --- | --- | --- |
| GameSettings 字段与四个按键字段 | `bind()`、`bindKeys()`、`attackKeyDown()`、`useKeyDown()`、`forwardKeyDown()`、`jumpKeyDown()`；GameSettings 字段为 `IlIIIllIIIlllIllIlIIIIlIl`，四个字段为 `IlIIIlIlIIlllIllIlIIIIllI`、`IlIIIllIIIllIlllIlIIIIIlI`、`IlIllIIIllIIlIIllIllIIIIl`、`IlIIlllIIIllIlIIIllIIIlII`。 | `fSettings` 和四个按键 `Field` 能从当前 GameSettings 实例解析；按键读取跟随对应字段，不依赖固定的 W/空格键码。 |
| KeyBinding 按下字段 | `bind()`、`pressed()` 以及四个 `*KeyDown()` 方法；按下字段为 `IllllIIlIIIlllllIIIlIlIlI`。 | 代码读取持续按住字段，不把事件计数 getter 当作按住状态；按下/松开切换仍需在 CB 实例中复测。 |
| Minecraft、WorldClient、Screen 字段修正 | `bind()`、`mcField()`、`inWorld()`、`renderOverlay()`；当前世界字段为 `IllIIIIIIllllIlIIIIIllIIl`，Screen 字段为 `IllIIlIIllIIlIlIIllIlIIll`。 | 反射绑定命中正确的 WorldClient 和当前 Screen 字段；进入世界时 `inWorld()` 能同时取得世界和玩家，未进入世界时返回假。 |
| 实体总列表字段 | `ensureWorld()`、`espTargets()`；World 父类的实体列表字段为 `IlIIIIIlIIlIllIIIIllIIIll`。 | `ensureWorld()` 优先解析这个 `List<Entity>` 字段，且能从 WorldClient 的继承链取得；字段接入已完成，列表内容和目标筛选仍按下表验收。 |
| Entity 名称方法 | `bind()`、`espTargets()`；名称方法为无参 `String f_()`。 | `mGetEntityName` 优先绑定 `f_()`，对实体调用后得到名称；实际目标能否从列表进入 HUD 仍属于 `espTargets()` 的未完成验收。 |
| 盔甲与药水 | `fillArmor()`、`fillPotions()`；运行时玩家类为 `IlIIIlIlIIlllIIlIlllIlIlI`，背包字段 `IlIIllIlllIlIlIIIIIIllIIl`，盔甲数组 `IlIIIIlIIlIlIlIllllIlIllI`，药水 Map `IlIIIllIIIIIIIIllIIllIllI`。 | ✅ 已接入。`fillArmor()` 按数组下标映射四个装备槽并读取名称及剩余耐久；`fillPotions()` 遍历 Map values，使用 PotionEffect 的 id、duration、amplifier getter 填充模型。进入世界后的 HUD 显示仍需实测。 |
| health、hurt、fps、KeyBinding 读取链路 | `playerHealth()`、`playerHurtTime()`、`fps()`、`keyCodeOf()`、`pressed()` 及四个 `*KeyDown()` 方法。 | 代码读取链路已接入；现有指定文档只支持字段和方法映射，生命值变化、受击时间递减、FPS 变化及按键状态切换仍需在 CB 实例中复测。这里只确认读取链路，不代表 HUD 数据已经完整。 |

## 未完成项

| 项目 | 涉及的 `CbBridge` 方法 | 验收标准 |
| --- | --- | --- |
| `espTargets()` 运行时目标、距离过滤和血量 | `ensureWorld()`、`espTargets()`、`player()`、`readDouble()`；名称读取使用 `mGetEntityName`。 | 实体列表字段已经接入；仍需在世界中核对列表内容和目标生命周期。当前代码遍历列表后只排除本地玩家，不做距离过滤，实体尺寸固定为 `0.6/1.8`，血量固定为 `20.0`，所以运行时目标数据不能标记完成。 |
| 准星目标信息 | `targetName()`、`targetHealth()`、`hasTarget()`。 | 仍待运行时定位并接入目标实体；目标存在时三个方法需返回一致数据，目标消失时清空或返回约定的 `null`、`-1`、`false`。当前仍分别返回 `null`、`-1.0`、`false`。 |
| CB 聊天命令 hook 与反馈 | `CbBridge.chat(String)`、`CbBridge.notify(String)`、`GameApi.sendChat(String)`。 | 当前 `CbBridge.chat(String)` 为空，`notify()` 只是调用它；CB 聊天入口、AAC 命令拦截、普通聊天放行和 CB 内反馈都尚未接入，不能标记完成。 |
| HUD 数据源 | `install()`、`renderOverlay()`、`espTargets()`、`fillArmor()`、`fillPotions()`、`targetName()`、`targetHealth()`、`hasTarget()`。 | `install()` 已将 `this` 作为 `HudSource` 传给渲染器，实体列表、盔甲和药水已有接线；准星目标仍返回固定空值，ESP 血量仍为固定值，聊天也未接入，因此 HUD 数据源整体仍未完成。 |

## `cbprobe` 时机

使用 `-Daac.cbprobe=true` 时，`install()` 会先记录一次 `cbprobe install`，桥接和 HUD 初始化完成后再记录一次 `cbprobe post`。这两个时点可能仍在主菜单，若没有玩家只会记录 `no player yet`，不能据此确认玩家、背包、药水或实体列表字段。

首次 `tick()` 发现 `player() != null` 时，代码只再记录一次 `cbprobe tick`，随后不重复探测。因此应在进入世界后等待首个有玩家的 tick，再以 `tick` 输出核对运行时对象；准星目标和聊天 hook 仍需分别完成接线与验证。

## 验收顺序

1. 启用 `-Daac.cbprobe=true`；区分主菜单中的 `install`/`post` 输出和进入世界后首次有玩家 tick 的 `tick` 输出。
2. 在 CB 实例中确认世界进出、按键按下/松开、生命值、受击时间和 FPS 读取链路。
3. 验证实体列表在世界切换和其他玩家进出时的内容，完成 `espTargets()` 的空列表、距离、尺寸和血量验收。
4. 最后验证盔甲、药水 HUD 的实际显示，定位准星目标信息并接入聊天 hook；退出并重进世界后不得残留上一局数据。
