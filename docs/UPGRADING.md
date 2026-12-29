# AAC 升级指南

本文说明从旧版 AAC 升级到当前版本时需要留意的注入、缓存和用户数据变化。升级前建议先退出游戏，并备份整个 AAC 用户目录；升级过程本身不会迁移或删除该目录中的配置。

## 升级步骤

1. 用当前版本的 `aac-agent.jar` 替换启动参数或 attach 命令所指向的旧 agent JAR。请确认没有在启动参数、启动脚本或自定义 classpath 中额外加入旧版 agent JAR。
2. 旧版 hook 注入会调用 `dev/aac/agent/Hooks`。当前版本把分发调用内联到目标方法中，只依赖 JDK 的 `BiConsumer` 和 `aac.runtime` 系统属性，不再要求游戏类加载器能找到 AAC 的 `Hooks` 类。这也避免热重转换时向目标类增加方法或字段。
3. 如果使用 Lunar Genesis，清理 `multiver\cache` 下与该客户端/版本对应的旧缓存目录后再启动。旧的 `bake.zip` 可能烘焙了旧 AAC 类，继续复用会导致加载旧代码或链接错误。若不清理缓存，请至少确认 agent JAR 没有加入 `java.class.path`，也没有被加入 Genesis 游戏类加载器；当前 agent 对 Lunar 会跳过 classpath 扩展和该加载器暴露。
4. 启动游戏并检查 `logs/aac.log`；若当前运行产生 agent 日志，再检查 `logs/agent.log`。确认出现当前 agent 的启动记录，并观察 hook/tick 是否持续工作。仅看到启动成功或补丁记录，不足以证明运行中的 hook 正常。

## 用户数据与档案兼容性

默认数据目录为用户主目录下的 `.aac`（Windows 通常为 `%USERPROFILE%\.aac`）：

- `profiles/<name>.json`：命名档案。
- `hud.json`：HUD 布局。
- `logs/aac.log`：AAC 核心日志。
- `logs/agent.log`：agent 日志（如果该运行版本/路径产生此文件）。

升级不会删除或覆盖这些用户目录文件。可以通过 JVM 参数 `-Daac.home=<目录>` 将整个 AAC 数据目录改到其他位置；切换该参数后，AAC 会读写新目录，不会自动搬运旧目录中的文件。需要沿用旧配置时，请保持原来的 home 路径，或先自行复制 `.aac` 目录到新位置。

档案继续使用 JSON，外层包含 `name` 和 `moduleState`；模块状态保留 `enabled`、`keybinds`、`settings` 三部分。旧档案中可识别的模块 ID 和设置会继续加载。加载时未出现在旧档案里的新模块按关闭处理，设置沿用模块默认值；未知或不再注册的模块条目不会成为新模块状态。保存档案时只记录启用状态、非默认按键和非默认设置，因此部分空映射是正常的。

## CheatBreaker 更新后重建类名表

CheatBreaker 的混淆类名会随构建变化，旧构建的类名表不能直接视为新构建的准确结果。先阅读 [CheatBreaker 调研与实测](CB_FINDINGS.md)，确认新安装中的 patch 文件位置和要核实的游戏类/方法，再对新 patch 运行仓库工具：

```powershell
python tools/cb_build_table.py --patch "<CheatBreaker 1.8.9 patch 文件路径>" --out "mapping/1.8.9"
```

该脚本会从本地 patch JAR 重建 CB 结构表。完成后对照 `docs/CB_FINDINGS.md` 复核新构建的客户端类、tick 和渲染方法；若构建更新造成手动确认的映射变化，也要同步维护文档和相关 hook 目标。不要把旧构建的混淆名称直接沿用到新构建。

## 回滚

若新版本无法正常启动，可退出游戏，将 JVM 参数或 attach 命令中的 agent JAR 路径切回备份的旧版 JAR，再按旧版原有的启动方式运行。保留 `.aac` 用户目录和升级前的 agent JAR 备份；升级通常不会改写用户档案，因此一般无需恢复配置备份。若问题只出现在 Lunar，先清理对应的 `multiver\cache` 旧缓存后再分别验证新旧 agent；切换 agent 后若要恢复先前缓存状态，请使用升级前自行备份的缓存副本。
