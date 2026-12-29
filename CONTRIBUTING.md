# AAC 贡献指南

请先阅读[行为准则](CODE_OF_CONDUCT.md)。从项目当前的集成分支创建工作分支，每个 PR 尽量只解决一个问题，避免无关的格式调整。行为有变化时，请同步更新测试、文档和界面文案。

## 提交前的本地校验

在仓库根目录运行以下命令。请使用完整的 JDK 21 和仓库自带的 Gradle Wrapper（8.10.2）。[CI 工作流](.github/workflows/ci.yml) 使用 Python 3.13。

### 1. 运行三个模块的单元测试

按操作系统选择一条命令，无需启动 Minecraft。

**Windows（PowerShell）**

```powershell
.\gradlew.bat :aac-core:test :aac-game:test :aac-agent:test
```

**Linux 和 macOS**

```sh
./gradlew :aac-core:test :aac-game:test :aac-agent:test
```

测试范围、单独运行某个测试类的方法和客户端实测步骤见[测试指南](docs/TESTING.md)。增删测试类后，请按[开发指南](docs/DEVELOPMENT.md)中的统计命令重新计算这三个模块下的 `*Test.java` 文件数。下方的文档检查不会核对测试类数量。

### 2. 运行 Python 检查

```sh
python tools/check_all.py
```

脚本依次检查预设档案、中英文翻译、Markdown 相对链接、文档统计和 Java 源码。请查看末尾的汇总，确认各项均为 `PASS`。

脚本默认跳过 Gradle。`python tools/check_all.py --run-gradle` 只加跑 `:aac-core:test`，其余两个模块仍需单独测试。此选项优先使用环境变量 `GRADLE` 指定的可执行文件，未设置时会在 `PATH` 中查找 `gradle`。

### 3. 按改动复查文档和翻译

前一步已包含下表中的常规检查。修正问题后可单独复查对应项。修改根目录的 README 时，请额外运行带 `--readme` 的命令。

| 命令 | 检查范围 |
| --- | --- |
| `python tools/check_docs.py` | 核对 `docs/*.md` 中的模块总数和语言键总数，默认跳过 `CHANGELOG.md` 和 `VERIFICATION_LOG.md`。 |
| `python tools/check_docs.py --readme` | 额外核对 `README.md` 中英文两部分的模块总数。README 中的语言键数和 HUD 控件数需手动核对。 |
| `python tools/check_links.py` | 检查 `README.md` 和 `docs/*.md` 中相对链接及图片的目标是否存在。外部网址、页内锚点和本指南中的链接需另行核对。 |
| `python tools/check_i18n.py` | 比较中英文键集合，检查每个模块的名称、说明和各项设置是否都有对应的翻译键。 |

要在本地复现 CI，请先运行 `./gradlew build`（Windows 用 `.\gradlew.bat build`），再运行 `python tools/check_all.py`。脚本参数见[工具说明](tools/README.md)。

## 新增模块

完整流程见[开发指南](docs/DEVELOPMENT.md)中的“新增模块：八步”。提交前请重点核对以下几项。

1. 在 `aac-core` 中继承 `AacModule`，为模块选择稳定且唯一的 ID，用 `Setting` 定义并注册设置。通过 `GameApi` 与游戏交互。
2. 在 `Modules.createAll()` 和 `Modules.ids()` 的相同位置加入模块和 ID，同步更新 `ModulesTest.SPEC` 中的 ID、分类和顺序。
3. 补齐中英文翻译，用 `FakeGame` 编写 JUnit 5 测试，覆盖默认值、开关、边界条件和预期行为。
4. 按需补充 `aac-game` 的客户端桥接和 `config/profiles/` 下的预设。涉及 Minecraft 版本、客户端或加载器适配时，先阅读[架构说明](docs/ARCHITECTURE.md)，再更新[兼容性矩阵](docs/COMPATIBILITY.md)。

Java 源码沿用 Java 8 语法和 API，使用 ASCII 字符和 4 个空格缩进。请在错误信息和日志中保留排查问题所需的上下文，避免记录凭据和个人信息。

## 文档与翻译

- 文档和语言文件使用 UTF-8。仓库内的文件和图片用相对路径引用。修改 [README](README.md) 时，请同步更新中英文对应段落，区分已注册的模块和在客户端实测过的功能。
- 模块总数以 `Modules.ids()` 为准，语言键数按 `en_us.json` 的顶层键统计。增删模块或翻译键后，请对照 `python tools/check_docs.py` 输出的实际数量，更新相关文档中的数字。
- 用户可见的文案放在[语言资源目录](modules/aac-core/src/main/resources/assets/aac/lang/)下的 `en_us.json` 和 `zh_cn.json` 中。两份文件的键集合必须一致。翻译时只改字符串值，保留 `{0}`、`{1}` 等占位符及其编号。
- 模块名称和说明分别使用 `module.<id>.name` 和 `module.<id>.desc`，设置标签使用 `setting.<setting-id>`。更多约定见[本地化指南](docs/LOCALIZATION.md)。

## 提交 Issue 和 PR

提交 Issue 前，请先搜索已有的问题和建议，包括已关闭的条目。根据内容选择对应的模板。

- [报告问题](.github/ISSUE_TEMPLATE/bug_report.yml)时，请注明 AAC 和 Minecraft 版本、客户端、加载器及运行环境，列出复现步骤、预期行为和实际结果。上传日志或截图前请移除敏感信息。
- [提出功能建议](.github/ISSUE_TEMPLATE/feature_request.yml)时，请描述使用场景、遇到的限制和期望的行为。也可以补充考虑过的替代方案和适用版本。

提交 PR 时，请按 [PR 模板](.github/PULL_REQUEST_TEMPLATE.md)说明改动原因、用户能看到的变化、受影响的版本和客户端，并关联相关 Issue。列出实际运行的命令、手动验证结果和已知限制。若未运行完整构建，请说明原因。涉及 GUI 或 HUD 的改动，建议附上截图。

请勿提交构建产物、凭据或无关文件。收到评审意见后，请及时回复并更新 PR。
