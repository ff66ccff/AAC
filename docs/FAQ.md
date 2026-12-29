# AAC 常见问题

**Q：AAC 是什么？**  
A：AAC（Aether Assist Client）是面向 Java 版 Minecraft 的模块化热注入层，通过 Java agent 在启动时加载，或注入已经运行的 JVM。

**Q：AAC 可以用于什么场景？**  
A：AAC 仅用于学习与个人使用。请遵守所连接服务器、客户端和启动器的规则；项目不保证规避任何反作弊检测。

**Q：目前支持哪些客户端和版本？**  
A：当前实测集中在 Minecraft 1.8.9：官方 Vanilla、Forge + OptiFine、Lunar Client 和 CheatBreaker 都验证过 premain 与热 attach。

**Q：CheatBreaker 的实测范围是什么？**  
A：[2026 年 12 月 29 日客户端实测记录](VERIFICATION_LOG.md#2026-12-29-1758-cheatbreaker-与-lunar-client-实测记录)记录了 CheatBreaker 2026.11.0 构建；CB 的 HUD/ClickGUI 使用自身字体渲染，但并非所有模块数据桥接都已接入。

**Q：Fabric 或 Minecraft 1.20+ 能用吗？**  
A：Fabric 以及 1.20+ 版本仍属于规划范围，当前未实测，不能把 API 中的名称当成已支持声明。

**Q：冷启动如何注入？**  
A：将自包含的 aac-agent.jar 以绝对路径加入客户端 JVM 参数：-javaagent:/absolute/path/aac-agent.jar，并放在主类或 -jar 参数之前；然后重启游戏。

**Q：运行中的游戏如何热注入？**  
A：先启动游戏，再用完整 JDK 运行 AacLauncher attach <pid> --jar <agent.jar>；launcher 使用 Attach API 调用 agent 的 agentmain，通常无需重启游戏。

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
A：重新核对实际补丁 JAR 中的 tick/render 目标，更新 HookPlan 中的 CB 常量和适用映射，并参考[客户端实测记录](VERIFICATION_LOG.md#2026-12-29-1758-cheatbreaker-与-lunar-client-实测记录)。

**Q：只看到 CB 被 patch 就算成功了吗？**  
A：不算；还要确认 tick 日志持续增长，并分别重测 -javaagent 冷启动和 AacLauncher attach 热注入。

**Q：如何在游戏聊天栏使用本地命令，例如 `.toggle sprint`？**
A：在 Minecraft 1.8.9 Vanilla/OptiFine 或 Forge 的游戏聊天栏输入 `.toggle sprint`（别名 `.t sprint`），可在本地切换模块。还支持 `.help`、`.modules`、`.profile` 和 `.lang`。已接入的聊天 Hook 会拦截命令原文，避免把它作为普通聊天发送；命令反馈由游戏桥接发送，VanillaBridge 下反馈文本可能发往服务器。CheatBreaker 尚未接入聊天命令 Hook。更多操作示例见[使用示例](EXAMPLES.md)。

**Q：为什么 ClickGUI 打不开？**  
A：GUI 只在主菜单，或已经进入世界且当前没有其他 GUI 界面时处理输入；在设置、背包等其他界面中不会打开，已打开时也会关闭。

**Q：如何打开或关闭 GUI？**  
A：在符合上述条件时按右 Shift（RSHIFT）切换；GUI 打开后也可按 ESC 关闭。

**Q：为什么默认 HUD 没显示？**
A：游戏中每个 HUD 控件都受对应模块开关控制；模块未启用时控件不会绘制。按需要在 ClickGUI 中启用 `watermark`、`coords_fps`、`text_gui`、`keystrokes`、`potion_status`、`armor_status`、`target_indicator`、`radar` 等模块，实体 ESP/连线则由 `tracers` 控制。HUD 编辑器会绕过模块开关显示全部 13 个控件的边框，但预览内容仍依赖游戏状态和数据：例如主菜单没有玩家坐标，CB 目标桥接也尚未接通。

**Q：HUD 有哪些控件？分别由什么模块控制？**
A：当前有 13 个可拖动控件：`watermark`（`watermark` 模块）、`coords`（`coords_fps`）、`arraylist`（`text_gui`）、`potions`（`potion_status`）、`armor`（`armor_status`）、`target_info`（`target_indicator`）、`radar`（`radar`）、`keystrokes`（`keystrokes`），以及 `clock`（`clock`）、`compass`（`compass`）、`reach_display`（`reach_display`）、`duel_info`（`duel_info`）、`friends`（`friends`）。通常模块关闭时对应控件不显示；HUD 编辑器会显示控件边框，便于调整位置。实体 ESP/Tracers 不是可拖动控件，由 `tracers` 模块单独控制。

**Q：如何进入 HUD 编辑器并保存布局？**
A：打开 ClickGUI 后点击顶部的 `HUD` 按钮。左键按住控件并拖动，松开鼠标左键时会自动保存；在编辑器中点击鼠标右键会重置全部自定义位置并保存。按 RSHIFT 或 ESC 退出编辑器，布局默认保存到 `~/.aac/hud.json`；若设置了 `-Daac.home=...`，则保存在对应 AAC 根目录下。控件布局示例见[使用示例](EXAMPLES.md)。

**Q：如何搜索模块？**
A：在 ClickGUI 顶部点击 `Search...`，输入字母、数字、空格或连字符筛选模块；Backspace 删除最后一个字符，Enter 结束输入。ESC 会按全局规则关闭 ClickGUI。

**Q：如何修改模块按键？**  
A：打开 ClickGUI 并选中模块，点击模块信息区域右侧显示当前键名的按键绑定按钮；按钮变为 `[press key...]` 后按目标键即可写入。再次点击按钮或点击空白区域会取消监听并保留原绑定；ESC 是全局关闭键，不能作为普通模块绑定使用。

**Q：如何切换档案？**  
A：在 ClickGUI 顶部点击 P: 档案名，AAC 会按名称循环切换已保存的档案；关闭 GUI 时会保存当前档案。

**Q：如何切换语言？**
A：打开 ClickGUI，点击顶部显示当前语言的按钮（例如 `EN`），AAC 会循环切换可用语言并立即更新界面文字。

**Q：档案文件放在哪里？**  
A：默认在用户目录下的 ~/.aac/profiles；可用 -Daac.home=... 改变 AAC 根目录，档案会放在该目录的 profiles 子目录。

**Q：CB 的按键和实体列表修复了吗？**
A：按键桥接已接入攻击、使用、前进和跳跃键位；实体列表字段 `IlIIIIIlIIlIllIIIIllIIIll` 也已接入，但列表内容仍需在目标 CB 构建的游戏世界中确认。盔甲与药水 HUD 已另行接入；准星目标信息仍未接通，详见下方问答。

**Q：CB 的盔甲与药水 HUD 现在可用吗？**
A：已接入 CheatBreaker 1.8.9 的盔甲和药水数据读取。每次更新都会先清空旧数据，因此在主菜单、玩家或装备数据为空、药水 Map 为空时都能安全处理，不会残留上一帧内容；进入世界后有装备或有效药水效果时才会显示相应条目。字段依据见 `docs/CB_ARMOR_POTIONS.md`，不同 CB 构建仍需重新核对。

**Q：为什么 CB 的目标信息仍然是空的？**
A：`CbBridge` 目前还没有从 CB 的 hit-result（准星命中结果）读取目标；`hasTarget()` 当前返回 `false`，所以目标 HUD 没有内容。需要进入世界运行时分别确认无命中、方块命中和实体命中时的 hit-result 对象及字段，才能接入目标信息。

**Q：如何重新探测 CB 字段？**
A：给 CB 的 JVM 参数加入 `-Daac.cbprobe=true`，启动后查看 AAC 日志中的 `cbprobe` 条目。桥接会在安装阶段和首次 tick 打印 Minecraft/玩家字段及可用对象信息，可据此重新核对当前构建的字段名与类型；探测记录可参考 `docs/CB_ARMOR_POTIONS.md`。

**Q：为什么世界 ESP 目前只有 2D Tracers？**
A：当前游戏侧只接通了 HUD 层绘制。`tracers` 把实体目标投影到屏幕，绘制 2D 框、屏幕线条和标签；Xray、Chams、Block ESP 等世界空间效果还没有完成，详情见[已知问题](KNOWN_ISSUES.md)。

**Q：杀毒软件为什么可能误报？**  
A：Java agent、JVM attach 和字节码改写容易被启发式规则标记；AAC 关注最小改动，但不提供规避检测保证。请核对来源、构建产物和源码后再决定是否信任。

**Q：如何贡献代码？**  
A：先阅读[贡献指南](../CONTRIBUTING.md)和[行为准则](../CODE_OF_CONDUCT.md)；新增版本或客户端通常需要映射、HookPlan、游戏桥接、自动测试以及真实客户端验收记录。

**Q：当前有多少模块和语言键？**

A：`Modules.ids()` 当前包含 99 个唯一模块 ID；`en_us.json` 有 438 个顶层键，`zh_cn.json` 也有 438 个。注册数量不代表每个模块都已在各客户端接通。

**Q：如何运行档案、语言和汇总检查？**

A：在仓库根目录运行 `python tools/verify_profiles.py` 检查档案中的模块及设置 ID，运行 `python tools/check_i18n.py` 检查中英文资源键和模块/设置翻译覆盖，运行 `python tools/check_docs.py` 核对文档中的模块数和语言键数，运行 `python tools/check_links.py` 检查 README 与 `docs/*.md` 中的相对 Markdown 链接。`python tools/check_all.py` 会汇总运行这四项检查及 Java 源码静态检查，默认跳过 Gradle；如需同时运行核心测试，使用 `python tools/check_all.py --run-gradle`。更多说明见[使用示例](EXAMPLES.md)。

**Q：如何做真实客户端验收？**  
A：使用 tools/run_*_1889.py 启动对应客户端，分别验证冷启动和热 attach，并检查 agent.log、aac.log、patched、retransformed 及持续增长的 ticks。已有记录见[客户端实测记录](VERIFICATION_LOG.md)，操作步骤见[故障排查](TROUBLESHOOTING.md)。
