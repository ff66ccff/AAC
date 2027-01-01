# AAC 常见问题

**Q：AAC 是什么？**  
A：AAC（Aether Assist Client）是面向 Java 版 Minecraft 的模块化热注入层，通过 Java agent 在启动时加载，或注入已经运行的 JVM。

**Q：AAC 可以用于什么场景？**  
A：AAC 仅用于学习与个人使用。请遵守所连接服务器、客户端和启动器的规则；项目不保证规避任何反作弊检测。

**Q：目前支持哪些客户端和版本？**  
A：目前有实测记录的版本是 Minecraft 1.8.9。Vanilla、Forge + OptiFine、CheatBreaker（CB 2026.11.0）和 Lunar Client 都有[冷启动和热 attach 记录](VERIFICATION_LOG.md#四客户端注入实测历史)。其他版本或构建需要单独验证。

**Q：最近一次 CB 和 Lunar 热 attach 实测通过了哪些项目？**

A：2026 年 12 月 29 日（UTC+8），两个客户端都通过了热 attach。核心、游戏桥接和覆盖层（overlay）均完成初始化，三次采样中 `ticks` 持续增长。

| 客户端 | 实测时间 | 重转换类数 | `ticks` | 渲染回调计数 |
| --- | --- | ---: | --- | --- |
| [CB 2026.11.0](VERIFICATION_LOG.md#热-attach-实测cheatbreaker-189) | 20:15–20:16 | 2 | 92 → 289 | `renders` 435 → 1335，`overlays` 为 0 |
| [Lunar Client](VERIFICATION_LOG.md#热-attach-实测lunar-client-189) | 20:31–20:32 | 8 | 97 → 297 | `renders` 为 0，`overlays` 1147 → 3607 |

CB 的覆盖层使用客户端自带的字体渲染器。Lunar 的 `overlays` 统计的是 `guiRender` 回调次数。两次测试都没有核对进世界后的 HUD、ClickGUI 首帧或 3D 画面，不能用回调计数判断实际显示效果。

**Q：Fabric 或 Minecraft 1.20+ 能用吗？**  
A：Fabric 以及 1.20+ 版本仍属于规划范围，当前未实测，不能把 API 中的名称当成已支持声明。

**Q：冷启动如何注入？**  
A：将自包含的 aac-agent.jar 以绝对路径加入客户端 JVM 参数：-javaagent:/absolute/path/aac-agent.jar，并放在主类或 -jar 参数之前；然后重启游戏。

**Q：运行中的游戏如何热注入？**  
A：先不带 `-javaagent` 启动游戏，并让启动脚本用 `--seconds 0` 打印 PID 后返回；再用完整 JDK 执行 `python tools/attach_agent.py --pid <PID>`（也可使用 launcher 的 attach 命令）。在 `agent.log` 中核对 `agent start (hot-inject)` 和 `retransformed` 或 `patched`，在 `aac.log` 中确认 `root started`，再对比同次运行的多条游戏输出，确认 `ticks` 持续增长。各客户端的命令见[冒烟测试](SMOKE_TEST.md#热-attach-命令)。

**Q：AacLauncher auto 怎么用？**  
A：运行 AacLauncher auto --jar <agent.jar>，它只会在恰好找到一个疑似 Minecraft JVM 时自动注入；多个或零个候选进程都会失败。

**Q：为什么 launcher 显示成功但游戏没有效果？**  
A：ok 只表示 agent 加载请求成功；还要检查 agent.log 的 patched/retransformed，以及游戏输出中的 [AAC] started=true ticks=... 是否持续增长。可按[故障排查](TROUBLESHOOTING.md)逐项检查。

**Q：为什么 Lunar 更新后 AAC 失效？**  
A：Lunar 的 Genesis 可能重新随机化类名、loader 类名或成员，原来的 hook 计划和桥接绑定就可能不再匹配；旧类或 NoSuchMethodError 的处理步骤见[故障排查](TROUBLESHOOTING.md)。

**Q：Lunar 注入时最容易踩什么坑？**  
A：不要把 AAC agent 扩展进 java.class.path，也不要把它加入 Genesis loader；Genesis 会把加载到的类烘焙进 bake.zip，跨次复用后可能运行旧类或报 NoSuchMethodError。

**Q：Lunar 出现旧类或 NoSuchMethodError 怎么办？**  
A：确认没有扩展 java.class.path，清理对应的 Genesis bake 缓存后重新启动，并重新确认日志中的 env=LUNAR、patched 和持续增长的 ticks。

**Q：为什么 CheatBreaker 看起来没反应？**  
A：CB 完全混淆，类名会随构建变化；上一个版本记录的 owner、方法名和描述符不能直接套用到新构建。

**Q：CB 更新后应检查什么？**  
A：重新核对实际补丁 JAR 中的 tick/render 目标，更新 HookPlan 中的 CB 常量和适用映射，并参考[CB 热 attach 记录](VERIFICATION_LOG.md#热-attach-实测cheatbreaker-189)。

**Q：只看到 CB 被 patch 就算成功了吗？**  
A：不算；还要确认 tick 日志持续增长，并分别重测 -javaagent 冷启动和 AacLauncher attach 热注入。

**Q：如何在游戏聊天栏使用本地命令，例如 `.toggle sprint`？**

A：在 Minecraft 1.8.9 Vanilla/OptiFine 或 Forge 的聊天栏输入 `.toggle sprint`（别名 `.t sprint`）可切换模块。还支持 `.help`、`.modules`、`.profile` 和 `.lang`。聊天 Hook 正常处理命令时会拦截原文，但处理异常时原文可能发出，`VanillaBridge` 也可能把反馈文本发往服务器。更多示例见[使用示例](EXAMPLES.md)。

**Q：CB 聊天命令现在可用吗？**

A：CB 的 `chatSend` 目标已列入 agent hook并完成插桩；`CbBridge.chat()` 已通过 `EntityPlayerSP#addChatMessage` 输出、`sendChat()` 通过 `sendChatMessage` 发送，ChatSpammer 已接线，并已接入 `chatReceive` 入站 Hook。聊天栏命令拦截、普通消息发送和反馈仍需端到端实测。详见[CB 聊天 Hook 记录](CB_CHAT_HOOK.md)。

**Q：为什么 ClickGUI 打不开？**  
A：GUI 只在主菜单，或已经进入世界且当前没有其他 GUI 界面时处理输入；在设置、背包等其他界面中不会打开，已打开时也会关闭。

**Q：如何打开或关闭 GUI？**  
A：在符合上述条件时按默认菜单键 **~**（波浪号/反引号，键码 `41`）切换；GUI 打开后也可按 ESC 关闭。

**Q：如何修改 ClickGUI 菜单键？**
A：打开 ClickGUI 后点击底部的 `MENU: ~` 按钮，看到 `Press key...` 后按目标键即生效并保存；按 `ESC` 取消，按 `DELETE` 或右键该按钮恢复默认 `~`。也可关闭游戏后编辑 `~/.aac/config.json` 中的 `"menuKey"` 键码（合法范围 `2`–`255`）。

**Q：为什么默认 HUD 没显示？**
A：游戏中每个 HUD 控件都受对应模块开关控制；模块未启用时控件不会绘制。按需要在 ClickGUI 中启用 `watermark`、`coords_fps`、`text_gui`、`keystrokes`、`potion_status`、`armor_status`、`target_indicator`、`radar` 等模块，实体 ESP/连线则由 `tracers` 控制。HUD 编辑器会绕过模块开关显示全部 13 个控件的边框，但预览内容仍依赖游戏状态和数据：例如主菜单没有玩家坐标；CB 目标字段虽已接线，游戏内显示仍待验证。

**Q：HUD 有哪些控件？分别由什么模块控制？**
A：当前有 13 个可拖动控件：`watermark`（`watermark` 模块）、`coords`（`coords_fps`）、`arraylist`（`text_gui`）、`potions`（`potion_status`）、`armor`（`armor_status`）、`target_info`（`target_indicator`）、`radar`（`radar`）、`keystrokes`（`keystrokes`），以及 `clock`（`clock`）、`compass`（`compass`）、`reach_display`（`reach_display`）、`duel_info`（`duel_info`）、`friends`（`friends`）。通常模块关闭时对应控件不显示；HUD 编辑器会显示控件边框，便于调整位置。实体 ESP/Tracers 不是可拖动控件，由 `tracers` 模块单独控制。

**Q：如何进入 HUD 编辑器并保存布局？**
A：打开 ClickGUI 后点击顶部的 `HUD` 按钮。左键按住控件并拖动，松开鼠标左键时会自动保存；在编辑器中点击鼠标右键会重置全部自定义位置并保存。按当前菜单键（默认 `~`）或 ESC 退出编辑器，布局默认保存到 `~/.aac/hud.json`；若设置了 `-Daac.home=...`，则保存在对应 AAC 根目录下。控件布局示例见[使用示例](EXAMPLES.md)。

**Q：如何搜索模块？**
A：在 ClickGUI 顶部点击 `Search...`，输入字母、数字、空格或连字符筛选模块；Backspace 删除最后一个字符，Enter 结束输入。ESC 会按全局规则关闭 ClickGUI。

**Q：如何修改模块按键？**  
A：打开 ClickGUI 并选中模块，点击模块信息区域右侧显示当前键名的按键绑定按钮；按钮变为 `[press key...]` 后按目标键即可写入。再次点击按钮或点击空白区域会取消监听并保留原绑定；ESC 不能作为普通模块绑定使用；当前 ClickGUI 菜单键（默认 `~`）也不能绑定给模块。

**Q：如何切换档案？**  
A：在 ClickGUI 顶部点击 P: 档案名，AAC 会按名称循环切换已保存的档案；关闭 GUI 时会保存当前档案。

**Q：如何切换语言？**
A：打开 ClickGUI，点击顶部显示当前语言的按钮（例如 `EN`），AAC 会循环切换可用语言并立即更新界面文字。

**Q：档案文件放在哪里？**  
A：默认在用户目录下的 ~/.aac/profiles；可用 -Daac.home=... 改变 AAC 根目录，档案会放在该目录的 profiles 子目录。

**Q：CB 能读取哪些按键和实体信息？**

A：`CbBridge` 已接入攻击、使用、前进、跳跃和潜行键，也能读取[世界实体列表](CB_WORLD_ENTITIES.md)和坐标。按下、松开和改键后的实际响应，以及列表内容和坐标是否正确，仍需进世界核对。

**Q：CB 的盔甲与药水 HUD 验证到哪一步了？**

A：已接入[盔甲和药水数据读取](CB_ARMOR_POTIONS.md)。每次更新前会清空旧数据。还需进世界穿脱装备、施加和清除药水效果，确认 HUD 上的装备槽位、剩余耐久、药水等级和倒计时都能随之更新。

**Q：CB 会自动更换护甲或从背包补货吗？**

A：当前 CB 源码的 `manageInventory()` 已有 `auto_armor` 和 `armor_switch` 路径：只在打开玩家自己的容器且字段、控制器方法绑定成功时，扫描背包护甲并至多执行一次 shift-click。CB 实际槽位点击和换甲结果仍待进世界验证；打开箱子时不应操作箱子。`refill` 虽被读取并传入该方法，但没有接入补货判断或点击路径，所以仅启用 Refill 不会自动补货。

**Q：ChatFilter 会过滤收到的聊天吗？**

A：Vanilla、Forge 和 Lunar 已在 `handleChat(S02PacketChat)` 入口接入 `chatReceive` 判定，并由 `VanillaBridge` 读取消息文本。Vanilla/Forge/Lunar 当前只有 `HIDE` 模式会拦截匹配消息；CB 的 `CENSOR` 通过覆写聊天组件实现。`filter_own=false` 时桥接会放行所有入站消息，因为该入口无法可靠区分本地回显和他人消息。各客户端实际显示仍需进世界验证，详见[网络 Hook 记录](NETWORK_HOOKS.md)。

**Q：CB 已接入哪些快捷栏（hotbar）动作？**

A：进入世界且没有打开其他界面时，`applyHotbar()` 会检查快捷栏。使用物品的模块按顺序判断，每次最多触发一个。

- `auto_gap`、`auto_heal`、`throw_pot`、`auto_eat`、`auto_item`、`throw_debuff` 和 `auto_pearl` 会先确认选中了正确的槽位，再尝试右键使用物品。
- `auto_tool` 和 `auto_weapon` 只切换到所选工具或武器的槽位。

选槽、使用和冷却是否符合预期，仍需逐项进世界验证。详见[CB 模块接线表](CB_WIRING_PLAN.md#模块逐项接线)。

**Q：CB 的准星目标信息可靠吗？**

A：目前只能尽力读取（best-effort）。`currentTarget()` 先尝试绑定已知字段。如果绑定失败，就查找其他候选字段。若多个候选字段并列最高优先级，就不选其中任何一个。玩家或世界尚未加载、没有有效目标时，目标信息会返回空值或默认值。还需进世界分别瞄准空气、方块和不同实体，核对 `hasTarget()`、名称、生命值和距离能否正确更新或清空。详见[CB 目标字段记录](CB_TARGET_FIELDS.md)。

**Q：如何重新探测 CB 字段？**
A：给 CB 的 JVM 参数加入 `-Daac.cbprobe=true`，启动后查看 AAC 日志中的 `cbprobe` 条目。桥接会在安装阶段和首次 tick 打印 Minecraft/玩家字段及可用对象信息，可据此重新核对当前构建的字段名与类型；探测记录可参考[CB 盔甲与药水记录](CB_ARMOR_POTIONS.md)。

**Q：Xray、Chams 和 Block ESP 进世界后能看到什么？**

A：这三项的实际画面都还需要进世界验证。CB 目前没有接入方块和实体的世界渲染 Hook，以下进展适用于非 CB 路径。

- **Xray** 在 Vanilla、Forge 和 Lunar 上已按白名单判断是否跳过方块渲染。切换开关或修改设置后不会自动重建区块。白名单过滤是否生效、被包围的矿石能否显示、关闭后地形能否恢复，都待实测。
- **Chams** 在绘制实体时对可见部分着色一次，正常返回时恢复渲染状态。异常退出后，只能等同一线程后续的 tick 或覆盖层回调尝试清理。还需观察后续实体和 HUD 是否受影响。
- **Block ESP、Search 和 Spawner Finder** 已能筛选方块并投影为 2D 屏幕标记。标记位置是否准确、移动视角时能否跟随，仍待实测。3D 世界中的轮廓与填充尚未实现。

详见[已知问题](KNOWN_ISSUES.md#渲染接线与剩余缺口)、[渲染 Hook 记录](RENDER_HOOKS.md)和[游戏内验证计划](IN_WORLD_TEST_PLAN.md)。

**Q：杀毒软件为什么可能误报？**  
A：Java agent、JVM attach 和字节码改写容易被启发式规则标记；AAC 关注最小改动，但不提供规避检测保证。请核对来源、构建产物和源码后再决定是否信任。

**Q：如何贡献代码？**  
A：先阅读[贡献指南](../CONTRIBUTING.md)和[行为准则](../CODE_OF_CONDUCT.md)；新增版本或客户端通常需要映射、HookPlan、游戏桥接、自动测试以及真实客户端验收记录。

**Q：参考仓库和项目对照说明在哪里？**
A：见[参考项目记录](REFERENCES.md)，其中列出参考仓库、许可证、用途和 AAC 的设计对照；参考不代表 AAC 复制或依赖了这些项目的代码。

**Q：数据包 hook 能让 Blink 或 FakeLag 延迟发包吗？**
A：当前 VanillaBridge 已接入出站取消判定和有界 FIFO 队列：Blink 可暂存发包，FakeLag 可按判定延迟发送；正常释放时由桥接重新调用单参数 `sendPacket(Packet)`。判定只在客户端线程执行，队列最多 512 个包；非客户端线程、连接不可用、队列已满或桥接异常时会放行原发送。世界/连接切换会清空队列。Vanilla、Forge 和 Lunar 的入站聊天 hook 可按 ChatFilter 的 `HIDE` 规则跳过匹配消息，但不延迟其他入站包；CB 尚无通用网络包 hook 或 `chatReceive`。该路径有自动化测试，但仍需进世界实测；见[网络 Hook 记录](NETWORK_HOOKS.md)。

**Q：Panic、静默日志、平滑和抖动现在是什么状态？**
A：源码中 Panic 按键路径会调用 `disableAllModules()`；`AacLog` 和 `AgentLog` 都检查 `aac.nolog`，该开关针对文件日志，不代表标准输出或内存事件也关闭。AimAssist 使用 `smooth_speed` 和 `max_step` 平滑转向，AutoClicker 使用 `jitter` 和 `jitter_mode` 调整点击间隔。这些属于源码核对结果，详见[已知问题](KNOWN_ISSUES.md)；不应据此推断特定客户端的游戏内行为已验收。

**Q：内部回调属性键去明文后，为什么扫描仍有命中？**

A：据[已知问题](KNOWN_ISSUES.md#其他版本属性键和构建问题)，`Hooks` 和 `BytecodePatcher` 已改为在运行时构造内部回调键。旧版 JAR 的[审计记录](ANTI_DETECTION_AUDIT.md#7-agent-jar-扫描结果2026-12-29)中有 20 条属性键命中。当前 `scan_detection` 记录中剩余的 7 条命中来自 5 个仍保留明文的配置属性。`aac.home` 和 `aac.nolog` 各命中 2 次，`aac.extendClassPath`、`aac.cbprobe` 和 `aac.debug` 各 1 次。扫描数字只反映对应构建中的字符串，不能据此判断反作弊检测效果。

**Q：当前有多少模块和语言键？**

A：`Modules.ids()` 列出 99 个唯一模块 ID。用 Python 解析源码中的 [en_us.json](../modules/aac-core/src/main/resources/assets/aac/lang/en_us.json) 和 [zh_cn.json](../modules/aac-core/src/main/resources/assets/aac/lang/zh_cn.json)，两份文件各有 784 个顶层键，键名一致。模块注册数不代表各客户端已验证的模块数。

**Q：如何运行档案、语言和汇总检查？**

A：在仓库根目录运行 `python tools/verify_profiles.py` 检查档案中的模块及设置 ID，运行 `python tools/check_i18n.py` 检查中英文资源键和模块/设置翻译覆盖，运行 `python tools/check_docs.py` 核对文档中的模块数和语言键数，运行 `python tools/check_links.py` 检查 README 与 `docs/*.md` 中的相对 Markdown 链接。`python tools/check_all.py` 会汇总运行这四项检查及 Java 源码静态检查，默认跳过 Gradle；如需同时运行核心测试，使用 `python tools/check_all.py --run-gradle`。更多说明见[使用示例](EXAMPLES.md)。

**Q：如何做真实客户端验收？**  
A：使用 tools/run_*_1889.py 启动对应客户端，分别验证冷启动和热 attach，并检查 agent.log、aac.log、patched、retransformed 及持续增长的 ticks。已有记录见[客户端实测记录](VERIFICATION_LOG.md)，操作步骤见[故障排查](TROUBLESHOOTING.md)。
