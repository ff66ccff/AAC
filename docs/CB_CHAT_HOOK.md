# CheatBreaker 1.8.9 聊天发送 Hook 调查

## 结论

**当前解包目录不足以唯一定位 CheatBreaker 的聊天发送方法，需运行时验证。** 检查目标为 `E:\personal\Temp\opencode\cb_patch`。已知玩家基类 `IllIIllIlIllllllllIlIlIlI` 存在；运行时子类 `IlIIIlIlIIlllIIlIllllIlIlI` 在该目录中缺失。基类本身没有 `(Ljava/lang/String;)V` 方法；其父类有一个同签名方法，但字节码把参数写入实体数据 watcher（索引 2），不是聊天包/网络发送。精确字节串扫描也没有找到 `C01PacketChatMessage`、`NetHandlerPlayClient`、`sendPacket` 或 `sendChatMessage`。因此仍不能确认 CB 玩家实际聊天入口的混淆 owner/method。

给 aac-agent 的暂定 HookSpec：实例方法，descriptor `(Ljava/lang/String;)V`，String 参数槽为 `1`（`this` 在槽 `0`）。`owner` 与混淆后的 `method` 暂留为运行时解析值；先用玩家实际运行时类及其 superclass 链探测声明该签名的方法，再确认其内部调用链后填入。不要把 Vanilla/Forge 的 `EntityPlayerSP.sendChatMessage(String)V` 直接当作 CB 映射证据。

## 证据表

| 检查项 | 命令/观察 | 结果与意义 |
| --- | --- | --- |
| 目标 Minecraft 类可由 javap 解析 | `javap -classpath "E:\personal\Temp\opencode\cb_patch" -p IlIIIlIlIllIllIllIIllIlIl` | 成功，显示该类为解包根目录中的类；说明 classpath 指向可读取的 class 树。 |
| 已知玩家类及父类 | `javap -classpath "E:\personal\Temp\opencode\cb_patch" -p -c IllIIllIlIllllllllIlIlIlI`；对输出中的父类 `IllIllIIllllIllIIlIllllIl` 执行同样命令 | 玩家基类存在，extends `IllIllIIllllIllIIlIllllIl`。基类声明的 String 方法为 `()String`、`(I)String`，没有 `(String)V`。父类的 `IlIlIllllIIIllIlIlIIlIllI(String)V` 字节码在 `aload_1` 后调用 `IlllllIIIIIlIIllIlIlIlIII.IlIIllllIIIIIlIIIIllIIIll:(ILjava/lang/Object;)V`，参数作为索引 2 的数据 watcher 值写入；不是网络发送。 |
| 已知运行时子类 | `javap -classpath "E:\personal\Temp\opencode\cb_patch" -p -c IlIIIlIlIIlllIIlIllllIlIlI`；递归查找同名 `.class` | javap 报“找不到类”，递归查找无结果。无法检查该运行时子类是否覆写或新增聊天方法。 |
| 聊天包/网络发送符号 | `rg -a -l 'C01PacketChatMessage|NetHandlerPlayClient|sendPacket' "E:\personal\Temp\opencode\cb_patch"` | 无输出；当前解包 class 常量池中没有这些原名文本，不能凭这些标识定位构造器或调用点。 |
| 方法名线索 | `rg -a -l 'sendChatMessage' "E:\personal\Temp\opencode\cb_patch"` | 无输出；无法确认保留了该方法名。 |
| 目录规模 | PowerShell：`(Get-ChildItem 'E:\personal\Temp\opencode\cb_patch' -Filter *.class -File | Measure-Object).Count` | 根目录 class 文件数为 3643；递归文件总数为 3745。规模足够进行批量扫描，但已知玩家类名仍不在这棵树中。 |

扫描结果只说明这些**精确符号名**没有命中，不排除相关类/方法被混淆、重定位，或当前解包内容缺少相应类。聊天 UI 字符串、语言资源中的 “chat” 文本不构成发送调用证据。

调查范围说明：已用 `javap -p -c` 检查已知玩家基类及其直接父类，但没有对 3643 个 class 逐一反汇编，也没有从混淆后的包构造器反向建立完整调用链。因此本报告不是“穷举后证明不存在”；当前可复核结论是玩家基类的已检查 String 方法并非网络发送、运行时子类缺失、精确符号扫描无命中，且没有取得能确认 String 流向网络发送的字节码证据。要完成原定的构造器线索搜索，需取得完整且匹配版本的解包树，或在运行时按下文探测。

## javap 与扫描命令

以下命令仅读取解包目录：

```powershell
$root = 'E:\personal\Temp\opencode\cb_patch'
javap -classpath $root -p IlIIIlIlIllIllIllIIllIlIl
javap -classpath $root -p IllIIllIlIllllllllIlIlIlI
javap -classpath $root -p IlIIIlIlIIlllIIlIllllIlIlI
rg -a -l 'C01PacketChatMessage|NetHandlerPlayClient|sendPacket' $root
rg -a -l 'sendChatMessage' $root
```

对后续发现的候选类，应逐个反汇编并验证 String 参数流向：

```powershell
javap -classpath $root -p -c <候选类全名>
```

需要看到候选实例方法读取参数槽 `1`（典型指令为 `aload_1`），并将该值传给聊天包的 String 构造器，再传给网络 handler 的发送方法；若是间接 helper，则沿调用继续追踪。仅有 String 参数签名不够。

## HookSpec 建议与运行时探测

| 字段 | 暂定值 | 状态 |
| --- | --- | --- |
| owner | 玩家实际运行时类或声明该方法的父类（内部名） | 需运行时探测；运行时子类 class 缺失，且现有父类 String setter 已确认不是网络发送入口 |
| method | 未知混淆名 | 需运行时探测，不能据现有证据填写 |
| descriptor | `(Ljava/lang/String;)V` | 由目标等价签名推定，待运行时核实 |
| 参数槽 | `1`（实例方法；String 参数） | 由 JVM 实例方法槽位规则推定，待签名核实 |
| 唯一性 | 未确认 | **需运行时验证** |

建议给 aac-agent 增加仅在 `-Daac.cbprobe=true` 时启用的临时探测：在玩家发起发送时输出接收对象的 `getClass().getName()`，逐级输出 superclass 名称；对每一级反射枚举 descriptor 为 `(String)void` 的声明方法，并记录方法名。然后对这些候选做入口/出口调用跟踪，只记录“候选方法进入（String 参数）→ 创建聊天包或进入发送 helper → NetHandlerPlayClient/packet handler sendPacket”的方法名与调用栈摘要，不打印消息正文。使用一条无敏感内容的测试消息触发一次调用。

可先按运行时类名生成可复查命令：

```powershell
javap -classpath $root -p -c <运行时类名>
javap -classpath $root -p -c <运行时父类名>
```

确认调用链之后，HookSpec 的 owner 应采用**实际声明该方法的类**（若 hook 框架按虚调用匹配且已有明确策略，再考虑运行时子类）；method 填实测混淆名。若目标方法只负责校验/改写而另一个 helper 才发送包，应选与 aac-agent 现有 hook 语义一致、且经调用跟踪确认的入口，避免重复发送或漏掉普通聊天。
