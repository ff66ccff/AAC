# AAC 常见问题

**Q：AAC 是什么？**  
A：AAC（Aether Assist Client）是面向 Java 版 Minecraft 的模块化热注入层，通过 Java agent 在启动时加载，或注入已经运行的 JVM。

**Q：AAC 可以用于什么场景？**  
A：AAC 仅用于学习与个人使用。请遵守所连接服务器、客户端和启动器的规则；项目不保证规避任何反作弊检测。

**Q：目前支持哪些客户端和版本？**  
A：当前实测集中在 Minecraft 1.8.9：官方 Vanilla、Forge + OptiFine、Lunar Client 和 CheatBreaker 都验证过 premain 与热 attach。

**Q：CheatBreaker 的实测范围是什么？**  
A：docs/CB_FINDINGS.md 记录的是 CheatBreaker 2026.11.0 构建；CB 的 HUD/ClickGUI 使用自身字体渲染，但并非所有模块数据桥接都已接入。

**Q：Fabric 或 Minecraft 1.20+ 能用吗？**  
A：Fabric 以及 1.20+ 版本仍属于规划范围，当前未实测，不能把 API 中的名称当成已支持声明。

**Q：冷启动如何注入？**  
A：将自包含的 aac-agent.jar 以绝对路径加入客户端 JVM 参数：-javaagent:/absolute/path/aac-agent.jar，并放在主类或 -jar 参数之前；然后重启游戏。

**Q：运行中的游戏如何热注入？**  
A：先启动游戏，再用完整 JDK 运行 AacLauncher attach <pid> --jar <agent.jar>；launcher 使用 Attach API 调用 agent 的 agentmain，通常无需重启游戏。

**Q：AacLauncher auto 怎么用？**  
A：运行 AacLauncher auto --jar <agent.jar>，它只会在恰好找到一个疑似 Minecraft JVM 时自动注入；多个或零个候选进程都会失败。

**Q：为什么 launcher 显示成功但游戏没有效果？**  
A：ok 只表示 agent 加载请求成功；还要检查 agent.log 的 patched/retransformed，以及游戏输出中的 [AAC] started=true ticks=... 是否持续增长。

**Q：为什么 Lunar 更新后 AAC 失效？**  
A：Lunar 的 Genesis 可能重新随机化类名、loader 类名或成员，原来的 hook 计划和桥接绑定就可能不再匹配。

**Q：Lunar 注入时最容易踩什么坑？**  
A：不要把 AAC agent 扩展进 java.class.path，也不要把它加入 Genesis loader；Genesis 会把加载到的类烘焙进 bake.zip，跨次复用后可能运行旧类或报 NoSuchMethodError。

**Q：Lunar 出现旧类或 NoSuchMethodError 怎么办？**  
A：确认没有扩展 java.class.path，清理对应的 Genesis bake 缓存后重新启动，并重新确认日志中的 env=LUNAR、patched 和持续增长的 ticks。

**Q：为什么 CheatBreaker 看起来没反应？**  
A：CB 完全混淆，类名会随构建变化；上一个版本记录的 owner、方法名和描述符不能直接套用到新构建。

**Q：CB 更新后应检查什么？**  
A：重新核对实际补丁 JAR 中的 tick/render 目标，更新 HookPlan 中的 CB 常量和适用映射，并以 docs/CB_FINDINGS.md 为当前核对记录。

**Q：只看到 CB 被 patch 就算成功了吗？**  
A：不算；还要确认 tick 日志持续增长，并分别重测 -javaagent 冷启动和 AacLauncher attach 热注入。

**Q：为什么 ClickGUI 打不开？**  
A：GUI 只在主菜单，或已经进入世界且当前没有其他 GUI 界面时处理输入；在设置、背包等其他界面中不会打开，已打开时也会关闭。

**Q：如何打开或关闭 GUI？**  
A：在符合上述条件时按右 Shift（RSHIFT）切换；GUI 打开后也可按 ESC 关闭。

**Q：如何修改模块按键？**  
A：打开 ClickGUI，选中模块，点击模块信息区域右侧的当前键位，看到等待输入后按目标键；按 ESC 可取消等待。

**Q：如何切换档案？**  
A：在 ClickGUI 顶部点击 P: 档案名，AAC 会按名称循环切换已保存的档案；关闭 GUI 时会保存当前档案。

**Q：档案文件放在哪里？**  
A：默认在用户目录下的 ~/.aac/profiles；可用 -Daac.home=... 改变 AAC 根目录，档案会放在该目录的 profiles 子目录。

**Q：杀毒软件为什么可能误报？**  
A：Java agent、JVM attach 和字节码改写容易被启发式规则标记；AAC 关注最小改动，但不提供规避检测保证。请核对来源、构建产物和源码后再决定是否信任。

**Q：如何贡献代码？**  
A：先阅读 CONTRIBUTING.md 和行为准则；新增版本或客户端通常需要映射、HookPlan、游戏桥接、自动测试以及真实客户端验收记录。

**Q：如何运行自动测试？**  
A：在仓库根目录运行 .\gradlew.bat test；构建注入用的自包含 agent 可运行 .\gradlew.bat :aac-agent:shadowJar。

**Q：如何做真实客户端验收？**  
A：使用 tools/run_*_1889.py 启动对应客户端，分别验证冷启动和热 attach，并检查 agent.log、aac.log、patched、retransformed 及持续增长的 ticks。
