# 本地开发与跨设备试玩

[返回目录](README.md)

> **仅源仓库**　Mac 验证与维护工具在 `scripts/playtest/` 和 `scripts/maintenance/`，Windows 试玩副本无需运行。

## 本地开发

### 本地文档检查

在 Mac 源仓库根目录使用 Git 和 Python 3.9 以上版本。检查读取工作区当前文件，包含未被忽略的新文件。Windows 试玩副本无需运行。

| 何时使用 | 命令 |
| --- | --- |
| 改了文档、资源名或源码路径 | `python3 -B scripts/docs/check.py` |
| 改了标题或移动文档 | `python3 -B scripts/docs/check.py --compare HEAD`。未提交时与当前提交对照，已提交时改用整理前的提交号 |
| 核对 Windows 副本没带哪些资料 | `python3 -B scripts/docs/check.py --details` |
| 修改检查工具后跑正反例 | `python3 -B scripts/docs/test_check.py` |

检查从根目录 README 出发，按 Git 中的路径大小写检查文件、目录、内嵌图片和 Markdown 标题。项目采用 `#` 式标题与单行内联链接，示例中的代码块和行内代码不算链接。标题中的中文标点会去掉，空格各自换成连字符，重名标题依次追加 `-1`、`-2`。不请求远程网址，不检查 HTML 或引用式链接。

结果按 `文件:行号` 定位。对照模式还会报告已消失的旧路径与标题，包括已没有入链的标题。优先恢复旧入口或在原位置保留指路链接。退出码 0 表示通过，1 表示发现问题，2 表示参数、仓库或同步输入读取失败。工具不改写文档、不发布副本。

**跨设备链接**　检查复用 `scripts/lan/publish` 的输入清单。每份文档和内嵌图片都应在同步范围中。只有明确标注的两类资料可以单列。

- Mac 专用的素材工程、制作或配对工具，在页首以引用段落写 **仅源仓库**，紧接着用行内代码列出涉及的目录 `artwork/`、`scripts/assets/`、`scripts/playtest/` 或 `scripts/maintenance/`，说明用途。可参考[美术资源指南](assets.md)。仍校验本仓库中的目标和大小写。
- [MChjong 索引](mchjong.md)页首标注 **可选本机参考** 及目录 `../../references/mchjong/`。只允许该页的参考 Java 源码链接指向这个外部目录，检查工具不读取外部文件。

Windows 同步流程本身有变动时，用 JDK 17 运行 `python3 -B scripts/lan/test_sync.py` 复验临时副本。实际安装和联机另行记录。

### 四色牌五组策略回归

在含历史提交 `6c447d8` 的完整仓库运行 [`./scripts/colorcards/compare`](../../scripts/colorcards/compare)。需要 Bash、Git、tar 和 JDK 17，Mac 自动选择 17。脚本隔离编译旧引擎和当前工作区引擎，不切换分支，不依赖 `.local`、Gradle 构建产物或游戏客户端。独立于日常单元测试，模拟代码不进模组 JAR。

脚本分别加载历史 5.0.1、当前引擎的 v2 护盾牌组与 v3 转盘牌组。每版按 [5.0.5 策略和种子](../games/color_cards/history/stage-5-0.md#阶段-50-记录) 跑 5 × 10,000 局，旧版 A 组核对历史基线。仅退出码为 0 时使用 `build/colorcards-comparison/` 下的 `legacy.json`、`shield.json`、`current.json`，按 strategy、players 对比。对比转盘前后的回合数用后两份。`wheel0/2/4/8` 是各档停针次数，`wheel` 是转盘实际入手张数，`wheelSodaDraws` 已计入 `lightning`，不能重复相加。超限、牌归属或手牌守恒异常、未全部决胜或历史基线不符均失败。改玩法后先分析差异，保留旧基线。

### 可选女仆联动

默认启动不带车万女仆。首次构建用 `./scripts/gradle17 build` 联网解析 Modrinth 的 [Forge 1.20.1 版 1.5.3](https://modrinth.com/mod/R0bDWFAW/version/g1SKoGQJ) 编译依赖，缓存齐全后可加 `--offline`。Windows 在 Java 17 终端执行 `.\gradlew.bat build`。发布包不内嵌该模组。

联调时在独立服务端和客户端启动命令上都加 `-PwithMaid`，例如 `./scripts/gradle17 --offline -PwithMaid -Ppair=server runServer` 和 `./scripts/gradle17 --offline -PwithMaid -Ppair=a runClient`。沿用[本机双人联机测试](#本机双人联机测试)的目录及回环限制。该开关会为开发环境配置 Mixin 名称映射，不要再往开发目录重复放同一模组。使用允许动物生成的隔离世界，避免从已有女仆的原存档直接移除模组。

### 常用命令

在项目根目录使用 Cursor 的「终端 → 运行任务」选择 Pekora Game Plat 任务。macOS 上也可运行下列命令。脚本只为当前进程选择 JDK 17，不修改其他项目的环境。

```sh
./scripts/gradle17 --version
./scripts/gradle17 :engine:test
./scripts/gradle17 build
./scripts/gradle17 runClient
./scripts/gradle17 runServer
```

客户端和独立服务端分别在两个终端启动，工作目录为 `run/client` 和 `run/server`。首次运行需联网，首次启动服务端前需自行阅读并接受 [Minecraft EULA](https://www.minecraft.net/eula)。本机离线联调时，在 `run/server/server.properties` 同时设置 `server-ip=127.0.0.1` 和 `online-mode=false`，重启生效。配置文件不入库，新环境需单独设置。离线模式不验证账号，请勿对外开放或转发端口。在服务端控制台输入 `stop` 正常停服。

Windows 在 JDK 17 环境用 `gradlew.bat` 替代脚本。发布时只取根目录 `build/libs` 下的模组 JAR，engine 子工程无需额外安装。

### 离线构建验证

Mac 源仓库已缓存依赖后，用 Python 3.9 以上运行[验证脚本](../../scripts/maintenance/verify.py)。按改动范围选一条命令，等待结束后再切换构建或启动游戏。首次联网解析依赖仍按[常用命令](#常用命令)执行。

| 范围 | 命令 | 检查 |
| --- | --- | --- |
| 只改纯规则 | `python3 -B scripts/maintenance/verify.py engine` | 仅 `:engine:test`，忽略根工程旧报告 |
| 跨层开发 | `python3 -B scripts/maintenance/verify.py test` | 两工程测试，不生成根模组包 |
| 日常构建 | `python3 -B scripts/maintenance/verify.py build` | 增量构建，核对两工程测试、根 JAR 内容及 SHA-256 |
| 独立全量回归 | `python3 -B scripts/maintenance/verify.py fresh` | 通过[验证专用配置](../../scripts/maintenance/fresh.gradle)在新目录编译、测试、打包并核对 JAR，无需清空原输出 |

四条命令都经 `./scripts/gradle17 --offline` 执行。每次保留 `.local/checks/<时间和随机编号>/gradle.log`，全部通过后才写 `result.json`。先核对进程、日志和任务状态，再核对 JUnit XML。缺少报告、测试失败或跳过均中止。摘要区分实际执行 `EXECUTED`、未变更 `UP-TO-DATE` 和缓存复用 `FROM-CACHE`。失败时从日志中首个相关错误查起。

`fresh` 单独使用 `cache/` 和 `output/`，禁用 Gradle 构建缓存，复用已下载的依赖，两工程测试必须实际执行。隔离包仅供核验，不替换常规 `build/libs/`、不启动客户端、不交付。需要发布时另按[候选 JAR 交付](#阶段-7-的候选-jar-交付)操作。

### 临时文件盘点与确认

Mac 源仓库用[盘点工具](../../scripts/maintenance/storage.py)。默认只读，可在每组结束或发现空间不足时运行。构建、启动和试玩均不会自动触发清理。

```sh
python3 -B scripts/maintenance/storage.py
python3 -B scripts/maintenance/storage.py --scope scenes --json
python3 -B scripts/maintenance/storage.py --scope build
```

盘点列出项目内常用运行、构建与本地资料目录的逻辑大小。链接和特殊文件不计，目录统计不等于可删除空间。清单另列候选路径、字节数和确认码。默认范围为 `all`，也可单独选择下列一类。

| 范围 | 允许列入候选 | 始终保留 |
| --- | --- | --- |
| `scenes` | 仅 `run/automation/scenes/<游戏 ID>-<用例名>/saves/Automation`。核对场景标记、原图、清单与正常退出日志。分游戏、五图或七图模式，按清单写入时间保留最新成功副本及并列项 | 日志、原图、清单、配置与场景标记。旧格式、失败、世界锁被占用、采集后有改动或含陌生文件的副本不处理 |
| `build` | 仅 `.local/checks/` 旧全量验证中与最新成功构建逐项同内容的四种文件。相对 `output/build/` 为 `createMcpToSrg/output.tsrg`、`extractSrg/output.srg`、`downloadMcpConfig/output.zip`、`reobfJar/mappings.tsrg` | 最新全量验证、常规构建、所有 JAR、日志、测试报告与结果清单。未完成或成品校验不符的记录不处理 |

- 需长期保留某次完整副本时，在对应场景或验证编号目录根部放置 `.keep`。玩家世界、自动化模板、旧专项、双人或三人联机、独立服重启世界、整合包、交付件和共享目录都不在候选范围。
- 先关闭相关进程，列出清单和保留范围，等玩家明确确认。只有获准后才能在原命令上追加 `--apply <本次完整确认码>`。确认码仅绑定目录、范围与文件状态，不能代替授权。没有任意路径输入，也不从保存的 JSON 读取删除命令。
- 工具执行时重新生成候选，确认码不符就停止。文件逐项核对后移除，过程不可撤销。执行期间如有报错，可能只完成部分操作，先复核现场再决定后续范围。结束后重新只读盘点，按[固定场景](#两款游戏固定场景)加 `--check` 复核原图。实际空间变化另看文件系统。已清理世界的用例仍可复查原图，新运行须换名。

### 阶段 6 的 Windows 试玩

采用 SMB 方案 B。Mac 维护源码、素材、测试、文档和 Git。Windows 在本机副本编译运行并记录试玩问题。两台电脑可使用不同的 Codex 会话。日常试玩无需提交或推送。阶段 6 第一次看样稿，第二次按[整局试玩清单](../assets/color_cards/PLAYTEST.md#windows-整局试玩)验证一局和原桌重开，阶段 7 再接入实际整合包。

**Mac 发布**

1. 仅在可信局域网使用。Mac 上的 `.local/PekoraPlay/` 是专用文件共享目录，SMB 名称为 `PekoraPlay`，只读、禁访客、要求加密。用 `/usr/sbin/sharing -l` 核对路径和权限。在「系统设置 → 通用 → 共享 → 文件共享」查看地址及「选项」里的 Windows 文件共享账户。账户密码只在系统界面输入。关闭或迁移时只移除本项目共享，勿影响其他共享。
2. 核对要分享的工作区改动，运行相关测试。工程根目录执行 `./scripts/lan/publish`，记下输出的 12 位版本号。同步由 Mac 主动发布触发，后续本地编辑不会自动改变已发布版本。工程同步使用共享根目录的 `Sync.cmd`、`Sync.java`、`snapshot.zip` 和 `latest.txt`。候选 JAR 单独放在 `Candidates/`。
3. 快照收录当前源码、运行资源、文档、构建文件和必要脚本，含符合路径与类型清单的未提交文件。新资源扩展名要核对 `scripts/lan/publish`。不传 Git 历史、本机配置、构建缓存、运行目录、测试世界、凭据和试听目录。首次发布及脚本修改后可在 JDK 17 环境用 `python3 scripts/lan/test_sync.py` 做隔离检查。

**Windows 首次使用**

1. 使用 JDK 17，在准备运行脚本的环境核对 `java -version` 和 `javac -version`。如果有多个版本，可在单独的命令提示符窗口用 `set "JAVA_HOME=实际的 JDK 17 安装目录"` 并从同一窗口启动脚本。两份脚本均优先使用该变量。首次下载 Forge 和 Gradle 依赖需要联网。
2. Mac 在线时在资源管理器地址栏输入 `\\Mac的局域网IP\PekoraPlay`。用被允许访问该目录的 Mac 账户登录。只从自己的可信共享运行 `Sync.cmd`。脚本校验 SHA-256，显示 `Ready` 和版本号后打开本地 `%LOCALAPPDATA%\PekoraPlay\game_plat`。无需克隆仓库。不要把此路径指向已有的开发项目。
3. 运行本地 `Play.cmd`。选 1 启动普通客户端，选 2 构建并启动独立服与双客户端。首次运行若缺少本机 EULA 文件，阅读 [Minecraft EULA](https://www.minecraft.net/eula) 后自行选择。服端出现 `Done` 后在启动窗口按键打开 TableA，进入世界再按键打开 TableB。新建客户端选项默认为简体中文，已有选项按[语言说明](#开发客户端语言)核对。
4. 结束时退出客户端，在测试服控制台输入 `stop`，等保存结束。发送版本号、复现步骤和截图给 Mac 端。可用 `type .pekora-version` 查看版本，首行前 12 位应与发布时一致。不同操作系统无需共享聊天记录。

**本地牌面预览**　选 2 进入世界后，开局前在聊天栏输入 `/pekora_sample`。点选查看暖金边，Esc 关闭。用 `/pekora_sample 36` 和 `/pekora_sample 60` 观察重叠和分页，后者可查看全部 60 种基础牌面。预览只在本地双端开发模式启用，正常发行包不含此命令。见[对照与反馈步骤](../assets/color_cards/PLAYTEST.md)。

**之后更新**　退出本地游戏、服务端及构建后再运行共享中的 `Sync.cmd`。相同版本可直接重开本地 `Play.cmd`。存档、语言设置、EULA、日志和 Gradle 缓存均留在本机。检测到源码改动、非托管目录或损坏的快照会停止，请保留现场并检查提示。此脚本不提供运行中的资源热更新。

### 阶段 7 的候选 JAR 交付

**Windows 接收**　打开之前连接的 `PekoraPlay` 共享，进入 `Candidates`，双击 `Receive.cmd`。使用已装的 JDK 17 和 Windows PowerShell，不需要运行 Gradle 或同步工程。只在确认来自自己 Mac 的共享中运行。

1. 首次成功显示 `Received` 和本地文件位置，相同版本再次运行显示 `Already verified`。两次都核对 `Get-FileHash` 与 Mac 报告的 64 位 SHA-256，字母大小写可不同。通过终端调用时加 `/quiet` 可跳过暂停，退出码应为 0。
2. 候选文件存入 `%LOCALAPPDATA%\PekoraPlay\phase7\received\<完整 SHA-256>\`，由该目录上一级的 `latest.txt` 标记最近成功版本。同名不同内容分目录保留。接收只建立[测试位置](../compatibility/stage7.md)并核验文件，不运行游戏，不写入任何 `mods/`。
3. 失败时查看提示并保留原文件。共享更新中可稍后重试。若已有文件损坏，先确认并移走对应的损坏版本目录，再重新接收。只使用成功核验且与 Mac 报告一致的文件。

**Mac 交付**　先按[素材与发布检查](assets.md#田园素材制作与管理)完成 JDK 17 干净构建、全量测试及 JAR 校验。检查当前提交和未提交差异，确认现有 `PekoraPlay` 共享路径、加密、只读及禁访客设置。在项目根目录运行以下交付脚本。

```sh
python3 -B scripts/lan/candidate/publish.py
```

脚本复核根工程 JAR，先写入完整版本目录，再更新 `Candidates/latest.txt`。同一内容重复交付保留首次来源。`artifact.properties` 记录文件名、大小、校验值、Git 提交、构建输入及工作区修改状态。候选 JAR 不包含接收程序。发给 Windows 的校验值以本次脚本输出为准。

修改交付工具后，在 JDK 17 终端运行 `python3 -B -m unittest discover -s scripts/lan/candidate -v` 和 `python3 -B scripts/lan/test_sync.py`。两套用例均使用临时目录，真实 Windows 的 SMB 与 PowerShell 结果需单独记录。

**手动排查**　在本地副本的三个 PowerShell 终端使用 JDK 17，按[本机双人联机测试](#本机双人联机测试)的顺序执行下列命令。

```powershell
.\gradlew.bat -Ppair=server runServer
.\gradlew.bat -Ppair=a runClient
.\gradlew.bat -Ppair=b runClient
```

测试服固定在 Windows 本机的 `127.0.0.1:25566`。局域网仅供文件传输，不开放离线服端口。试玩副本不额外安装模组 JAR。

### 开发客户端语言

项目试玩使用简体中文。普通开发、固定试玩、自动化和双人客户端分别读取 `run/client`、`run/play`、`run/automation`、`run/pair/a`、`run/pair/b` 下的 `options.txt`。本机配置不入库。新环境可在游戏的「选项 → 语言」中选择简体中文，或在关闭客户端后将对应文件的语言行设为 `lang:zh_cn`。[三人入口](#本机三人联机测试)在启动前写入该语言行，保留其他已有选项。发布模组跟随玩家的语言设置。

### 游戏截图验证

**人工试玩**　所有游戏默认保留游戏原生窗口和标题栏，允许拖动、缩放和切换全屏。不指定启动分辨率、强制宽高比或写入固定宽高，不按截图基准调整玩家窗口。已有显示设置保留。检查画面时以玩家当前尺寸核实是否铺满。

**自动截图验证**　默认以 1K（1920×1080、16:9）验证游戏界面、桌面布局和特效。启动测试客户端前显式指定窗口尺寸，入场后核对实际窗口、渲染分辨率和截图原图尺寸，记录 FOV 和 GUI 缩放。优先使用 1080p 全屏或同尺寸游戏窗口。多客户端分开核对各自的采样窗口。

Mac 的 Retina 缩放可能让窗口和原图像素不同。应分别注明两者，不能仅凭导出图宽 1920 就认定是 1K 窗口。默认小窗口截图、裁切或放大的图片不代替基准验证。若受屏幕限制未达到基准，报告实际尺寸和未验项。其他分辨率、宽高比及视野作为额外覆盖，保留玩家日常配置。

#### 截图与实机录屏交付

每次完成涉及界面或交互变化的开发，必须把**截图和实机录屏两者**都给玩家看。适用于所有游戏及公共功能，包括修复、微调和复验，无需等玩家另提要求。

1. 用本次最终代码和资源进入游戏。沿用上面的自动截图基准，核实实际游戏画面、原图和视频尺寸。已有通过验收的画面时，按同机位、同缩放对照。原型仅能验原型，正式交付需使用正式渲染和输入流程。
2. 截图展示关键状态。录屏从操作前录到操作和反馈结束，按实测时间保留动态过程。可用隔离脚本代操作，注明环境、操作方式、机位和未覆盖范围。不能用静态截图拼接、历史录像或仅有自动测试结果代替。
3. 在交付回复展示关键原图，附可播放的实机视频，并说明看哪里。阶段记录写明版本、场景、证据路径和检查结论。若又修改了画面或交互，重新拍摄受影响内容。缺少任一项时写明阻塞并保留待验证，不能标为已完成或代签玩家验收。
4. 仅录制相关游戏窗口或游戏渲染目标。证据留在本地，和运行目录、测试驱动一样不进发布包。

#### 两款游戏固定场景

Mac 源仓库用 Python 3 和项目 JDK 17。先在 `-Pautomation` 环境创建并正常退出一个名为 `Automation` 的单人主世界，保留 `level.dat` 和 `session.lock`。模板在 `run/automation/saves/Automation`，需留出桌心 (8, 108, 8) 附近的摆放空间。不要指向试玩存档。以下用例名换成 1～32 个英文字母、数字、下划线或连字符。共享 Gradle 输出，串行执行。

```sh
python3 -B scripts/playtest/scenes.py both sample01
python3 -B scripts/playtest/scenes.py both sample01 --check
```

- [场景工具](../../scripts/playtest/scenes.py) 的 `both` 也可换成 `color_cards` 或 `doudizhu`。底层命令如 `./scripts/gradle17 --offline -Pautomation -Pscene=color_cards-sample01 runClient`，直接运行只采图，不生成校验清单。新运行必须换名。[启动配置](../../gradle/dev-scene.gradle) 持有模板只读共享锁，拒绝链接，跳过锁文件，将世界复制到 `run/automation/scenes/<游戏 ID>-<用例名>/saves/Automation`，只为新副本设置简中、静音、GUI 3 与 1920×1080。启动时窗口可能短暂显示，随后隐藏。
- [集成服驱动](../../src/automation/java/dev/gameplat/common/client/room/SceneTable.java) 核对目录、世界和标记，摆三椅，南侧入座。四色牌带角椅，斗地主只用正位。服务端按种子 20 补齐开局，电脑外观仍随机。[客户端驱动](../../src/automation/java/dev/gameplat/common/client/room/SceneClient.java) 模拟焦点、点击和按键，查榜、按住 Esc 关榜、打开背包、返回牌局、收起、等待刷新、恢复同一次决策。此用例不验证随机开局按钮、真实按键或右键射线。
- 查看同级 `<游戏 ID>-<用例名>.log`、副本内的 `screenshots/` 和 `captures.json`。五张原图按 room、board、decision、folded、restored 留存。工具检查实测窗口、主渲染目标、FOV 70、语言、缩放、PNG 完整性与原始尺寸，以及驱动通过、保存退出和构建结果。第二条命令只读复查含 SHA-256 的清单。画面内容另行查看，留意榜单类型、出牌或叫牌按钮、收起后的小手牌及恢复状态。失败时保留日志和副本，换新名复测。

**发牌时序对照**　用新名称执行 `python3 -B scripts/playtest/scenes.py both sample02 --deal`，复查时保留 `--deal` 并追加 `--check`。底层增加 `-PsceneDeal`。每款游戏在榜单和本人决策之间多留 `deal-early`、`deal-late` 两张图。四色牌取第 7、17 张，斗地主取第 1、3 批，均取目标飞行进度达到 35% 且未到 95% 的一帧。错过窗口须换新名重测。

- 日志和清单的 `elapsed` 为本次发牌经过的毫秒数，`launched`、`landed` 在四色牌按张、斗地主按批计数。逐图查看头像角标与桌面牌背。四色牌各席角标之和应等于已落地张数，首张无报单金框，本人手牌在落地前开始淡入。斗地主两帧各席应分别为 0 和 9 张，决策时为 17 张。
- 该场景静音，音效触发时机另查自动测试。五图场景和已有清单仍用原命令复查。

### 德州长桌原型

[德州 T1](../games/texas_holdem/plan.md#第四组-长桌动态原型) 复用上面的场景复制与模板锁。仅 Mac，JDK 17。自动录制用系统 Swift、ImageIO 与 AVFoundation。每次启动使用新的 1～32 位字母、数字、下划线或连字符名称，示例如下。

```sh
python3 -B scripts/playtest/holdem.py preview01
python3 -B scripts/playtest/holdem.py preview01 --check
python3 -B scripts/playtest/holdem.py player01 --play
```

- [录制工具](../../scripts/playtest/holdem.py) 用 `./scripts/gradle17 --offline --console=plain -Pautomation -Pscene=holdem-preview01 runClient` 进入有标记的副本。可见窗口可能短暂出现。固定时间采集双人金额、确认各一帧，八席每个机位 85 帧。保存退出后在 `run/automation/scenes/holdem-preview01/` 生成 `long.mp4`、`end.mp4`、`corner.mp4` 和 `captures.json`。只读复查用原名加 `--check`，不会启动游戏。
- 手动体验用另一新名称加 `--play`，底层加 `-PholdemPlay`。使用原生可调整窗口，无自动输入、采图和限时退出。双人起播，Tab 循环切换双人、八人、四人，1/2/3 切长边、端位、斜角。空格暂停或继续，左右键逐步前后 200 毫秒，R 重播，Esc 退出本次客户端。悬停头像查长名和投入。下注按钮只演示，按键仅在预览界面生效。
- 复测几何与样本用 `./scripts/gradle17 --offline -Pautomation -Pscene=holdem-check :test --tests 'dev.gameplat.scene.holdem.*'`，不启动游戏。工具单测用 `python3 -B -m unittest scripts/playtest/tests/test_holdem.py scripts/playtest/tests/test_scenes.py`。

### 本机双人联机测试

先完成普通开发环境的依赖下载。在 Cursor 中依次运行「双人测试服（仅本机）」「双人测试客户端 A」「双人测试客户端 B」，或在三个终端分别运行：

```sh
./scripts/gradle17 --offline -Ppair=server runServer
./scripts/gradle17 --offline -Ppair=a runClient
./scripts/gradle17 --offline -Ppair=b runClient
```

等服务端显示 `Done` 再启动客户端，A 进入世界后再开 B。客户端以 `TableA`、`TableB` 自动连接 `127.0.0.1:25566`。双人测试客户端会在连接界面第 60 个游戏刻检查本机登录状态。若仍在握手且收包统计为零，会在原连接上请求读取一次，不自动重连。辅助类位于 `src/pair/java`，只随 `-Ppair` 编译，不打入发布包。若仍超时，确认服务端在运行后可手动直连同一地址。在服务端输入 `list` 应同时看到两人。结束时分别退出客户端，并在服务端输入 `stop`。每个角色只开一个实例，不能与 `-Pplay` 或 `-Pautomation` 混用。

三个目录分别为 `run/pair/server`、`run/pair/a`、`run/pair/b`。首次启动测试服时，若本项目 `run/server/eula.txt` 已由本人接受，则复用该文件的副本；否则需自行阅读并确认。测试服使用独立的创造模式世界和本地开发身份，不验证正版账号，仅允许在本机使用，不要对外开放或转发端口。普通开发服和固定试玩世界不使用这套配置。

### 本机三人联机测试

先退出本机双人测试服和客户端。两套流程共用 `127.0.0.1:25566`，不要同时开服。下列四条命令各用一个终端。等服务端显示 `Done` 再开 A，A 进服后再依次开 B、C。首次生成映射或编译时先等待完成，避免多个 Gradle 进程同时构建。

```sh
./scripts/gradle17 --offline -Ptrio -Ppair=server runServer
./scripts/gradle17 --offline -Ptrio -Ppair=a runClient
./scripts/gradle17 --offline -Ptrio -Ppair=b runClient
./scripts/gradle17 --offline -Ptrio -Ppair=c runClient
```

服务端使用 `run/trio/server`，TableA、TableB、TableC 各用 `run/trio/a`、`b`、`c`。首次沿用本项目已确认的 EULA，缺少时由用户自行决定。服务端只允许本机离线连接，容量 3，关闭 Forge 局域网公告、RCON 和查询。每个游戏进程限制到 2 个逻辑处理器和 1 GiB Java 堆。新客户端初始视距 4、30 FPS。可在服务端控制台用 `list` 核对三名玩家。

手动试玩时从创造栏放置斗地主牌桌及通用桌游椅，任选三边入座。两人准备，房主开局。结束时依次退出三个客户端，在服务端控制台输入 `stop`，等待保存完成。普通开发服、双人存档、固定试玩和单人自动化世界各自独立。

#### 德州牌桌联调

给上面四条命令都加 `-PtrioTest=新用例名 -PtrioHoldem`，用例名使用 1～32 位英文字母、数字、下划线或连字符。每次换名，先等服端完成摆桌，再逐个等 A、B、C 的 `[H5] ONLINE`。沿用回环限制和已有 EULA，[专用驱动](../../src/pair/holdemTest/java/dev/gameplat/devpair/trio)只复用三端脚本的目录及标记检查。不要与其他专项参数合用。

自动联调的简体中文客户端默认隐藏，目标画面为 1920×1080 像素。[德州联机驱动](../../src/pair/holdemTest/java/dev/gameplat/devpair/trio/HoldemProbe.java)按 GLFW 实测窗口与帧缓冲比例换算逻辑尺寸，进入房间前核对帧缓冲和游戏渲染目标。检查各端 `[H5] ONLINE` 的 `window`、`render`、GUI、FOV 和语言。Retina 两倍缩放时应为 `window=960x540 render=1920x1080`。人工试玩加 `-PtrioHoldemPlay` 时，A 使用[可调整窗口](#游戏截图验证)，只检查帧缓冲与渲染目标是否一致。隐藏的脚本端默认保留 1K 与 GUI 3，保证点击位置正确。德州[回合布局复验](../games/texas_holdem/experience.md#四点修订与回合布局复验)的紧凑用例单独调整 GUI 缩放，按实际宽高换算鼠标位置。

A、B 从准备到短码全下，C 先路过后入座弃牌。服务端在测试副本内模拟同队，短暂授予测试身份 C 管理权限后撤回。核对 `run/trio/<角色>/automation-<用例名>/logs/latest.log` 中的 `[H5]`、A/B 的 `screenshots/decision.png` 和服务端 `PASS pair+trio+reload+clear`。客户端自动退出，服务端控制台输入 `stop` 等待保存。出现 `aborted` 时查四端首个错误并保留现场。

**正式德州三机位录制**　在上述四端使用同一全新名称和 `-Ptrio -PtrioTest=新用例名 -PtrioHoldem -PtrioHoldemFilm`，依次启动 server、A、B、C。不加其他专项参数。仅在隔离服固定凉亭日照并布置八把椅子。A 斜角⑦、B 长边⑥、C 端位④，三端同一手牌，由脚本点击正式操作界面。B 的快捷栏放置物品，在翻牌前等待时查看底牌，复核快捷栏、顶部留白和桌面公牌中线。等服务端 `[FILM] PASS` 和客户端退出，再输入 `stop`。核对每端相机、帧数、语言和游戏画面。用 Mac 编码器按原始时间戳输出，例如将下方用例名替换为实际名称，输出文件须不存在。

```sh
swift scripts/playtest/holdem_clip.swift --live long.mp4 run/trio/b/automation-新用例名/screenshots/live-*.png
swift scripts/playtest/holdem_clip.swift --live end.mp4 run/trio/c/automation-新用例名/screenshots/live-*.png
swift scripts/playtest/holdem_clip.swift --live corner.mp4 run/trio/a/automation-新用例名/screenshots/live-*.png
```

另取新名称，仅启动 server 和 A，使用 `-Ptrio -PtrioTest=新用例名 -PtrioHoldem -PtrioHoldemFilm -PtrioHoldemCompanions` 可录制生存模式下的七电脑分池。观察电脑名称、座位、手牌与物品栏。核对 `[FILM] awards` 与服务端 `[T3] PASS`，按上方 A 的命令换用对应路径与新输出名。测试物品仅放在隔离用例中。

**第六组界面联调**　四端追加 `-PtrioHoldemUi`，另取新用例名。A 在发出就绪标记前重载资源。三端在 1920×1080、GUI 3 下通过已绘制的按钮操作。A、B 双人对局后各自点返回房间，C 从路过转为入座，三人完成下一场。核对 `[H6] RELOADED`、`RESTORE`、`BOARD`、`SCORE`、`RETURN`、服端 `PASS` 和三端截图。对照[第六组记录](../games/texas_holdem/stage11.md#第六组-操作与表现)。

**T2 玩家试玩**　四端再加 `-PtrioHoldemPlay`，用新名称按 server、B、C、A 启动。只显示 A，B、C 为脚本操作的联机客户端。A 自己点开始、操作、返回房间。第二场等 C 入座再开局。若中途退出，检查其余进程并正常停服。试玩不自动截图，不接触常驻存档。

**第七组陪玩联调和 T3**　在 `-Ptrio -PtrioTest=新用例名 -PtrioHoldem` 上加 `-PtrioHoldemCompanions`，每轮独立取名，不加 `-PtrioHoldemUi`。先启动 server、A，脚本补齐七个电脑，检查顶部信息及本手结算 `awards.png`、`awards-late.png`。退出后向服端输入 `stop`，等待保存。另取新名称，server、A、B 均加 `-PwithMaid`。等真实女仆入座后普通开局。B 到决定时断线，A 看到托管后 B 重连归座，随后一名女仆换工作。两名真人均起身至少 5.5 秒再归座。比对 `[T3]` 记录、`PASS`、客户端截图和原始尺寸，再正常停服。

只体验正式电脑的正常下注时，使用第一轮的 server、A 并加 `-PtrioHoldemPlay`，由 A 点「补齐并开局」。七个电脑使用正式陪玩策略，不启动 T2 脚本对手。

玩家 T3 在上述两轮分别加 `-PtrioHoldemPlay`，混合局按 server、B、A 启动。只有 A 可见，由玩家点「补齐并开局」，混合局等 B 准备后改点普通开局。A 自行下注，断线、女仆换工作和短暂离席由测试驱动安排。手动模式不自动截图或退出，结束后让 A 退出并在该次测试服控制台正常停服。

**第八组重启**　只启动独立服，使用已接受 EULA 的环境。命令为 `./scripts/gradle17 --offline -Ptrio -PtrioHoldem -PtrioTest=新用例名 -PtrioHoldemRestart=0 -Ppair=server runServer`。等日志出现 `[H8] READY` 后输入 `stop` 并等保存完成。保持同一用例名，把步骤依次换为 1、2、3、4、5，每次先等上一步停服，最后一次等 `[H8] PASS` 再停。用例目录保留每站的 `before-N.dat`、`after-N.dat` 和实际世界，读档只取实际世界，旁证文件用于比对。失败保留现场，另取新名重跑。

**第八组成绩单与查榜**　另取新名，用 `-Ptrio -PtrioTest=新用例名 -PtrioHoldem -PtrioHoldemResults -PwithMaid` 依次启动 server、A、B。脚本在专用世界加入 22 个榜单测试身份，B 中途断线再归位，A 用按钮、B 用 Esc 回房。核对两端 `ranked.png`、`mixed.png` 及 A 的 `board.png`。服端出现 `[H8] PASS` 后确认两端退出并输入 `stop`。这两个专项不加玩家试玩参数。

**第九组 T4 玩家试玩**　玩家确认启动后，将[锁定版本](../games/texas_holdem/stage11.md#第九组-综合验收)用 `git archive` 展开到全新本地副本，保留原有双人和三人目录。只复用项目本人已确认的 EULA。按[本机三人联机测试](#本机三人联机测试)先启动 server、A、B，使用 `-Ptrio -Ppair=角色`，不加自动用例参数。两台客户端均手动操作，启动前设简中，保留各自的窗口设置。第三席可由电脑补齐。

1. 记录德州榜单，双人全真人开局。确认加注后记下余额、轮到的玩家和余时，两人都起身。输入 `stop` 等保存结束，在同一副本重启，重新连接并归位，核对时钟、牌面和投入。
2. 打完整场，按最终筹码减 1,000 复算每席净收益，分别关成绩单。再次保存重启，核对场次仅加一，重开有电脑的混合局，确认每席从 1,000 开始，结束后榜单未变。
3. 再到四色牌和斗地主桌开局、归位及查榜，确认座位和各榜互不影响。按[验收清单](../games/texas_holdem/plan.md#四次玩家试玩与验收)记录玩家反馈及局号。自动联调不能代签。

#### 三端自动回归

给上述四条命令都加上同一个 `-PtrioTest=smoke1`。每轮完整测试换一个新名字，重启续局时使用同一名字。名字限 1～32 个英文字母、数字、下划线或连字符，仅写 `-PtrioTest` 时默认 `default`。专用目录为 `run/trio/<角色>/automation-smoke1`，四份日志各在 `logs/latest.log`。只接受脚本新建并标记的测试世界，保留原有手动试玩世界。驱动在 `src/pair/trioTest/java`，只有该模式编译，发行 JAR 排除 `dev/gameplat/devpair/`。第五组起 TableA 先重载资源并核对 54 张牌面，三端在首次进入本人领出、有牌可跟和结算时向各自的 `screenshots/` 写入 LEAD、FOLLOW 或 SETTLED 画面。没有出现的决策不取图。20 张首次领出时，测试驱动会向操作界面发送一次拖选与回拖并截图，随后仍按本人收包显式选择操作。真实按键和鼠标手感仍需人工试玩。

第六组在同一自动化世界另开一张四色牌桌，由测试驱动补两个独立逻辑席，三名客户端同时看见两桌并在结算后分别查两份榜单。默认跑地主获胜。验证农民获胜时另取新名字，四条命令及重启服命令都再加 `-PtrioFarmers`。两轮都检查 `BOTH_VISIBLE`、`WINNER`、`INITIAL_SCORED`、`BOTH_SCORED`、`BOTH_RANKINGS` 和重启后的 `BOTH_RESTORED`。先按席位验证首次入账，再故意重送同一局结算，确认两份榜单均未变化。同一轮重启沿用原名字。客户端还会在经历发牌、亮底、出牌、末手时留图。

1. 等服务端打印 `[TRIO] FIXTURE_READY`，再依次启动 A、B、C。测试服放置桌椅并安排三人出生位置。三台客户端实际右键入座、准备和开局。A 占用物理椅位 3，B、C 使用 0 和 1。默认首局由地主按同点牌领出，有解者主动过牌。农民场景由地主先出小单牌，能压住的农民接手。核对三端各自的 `SETTLED`、局标识和零和分数。
2. 原桌重开后 C 主动断开并重连，验证归位、手牌和逻辑席。三端随后全部离线，等待服务端出现 `[TRIO] RESTART_READY`。在服务端输入 `stop`，保留三个断开画面。日志中的 `CHECKPOINT` 记录桌标识、局标识、暂停阶段、剩余毫秒和已出牌数量。
3. 待服务端保存退出后，重跑原服务端命令。看到 `[TRIO] RESTORED_PAUSED` 后三端自动重连，三人归位后各端验证原席和本人手牌。看到服务端 `[TRIO] PASS` 与三个客户端的 `RESUMED`、`EXIT` 后，待客户端退出再用 `stop` 正常停服。标记文件仅协调本机进程，不传输手牌或代替游戏消息。自动化结果与[三人手动试玩](../games/doudizhu/plan.md#第四组-三人联机可玩)分开记录。

#### 两款游戏的自动操作联调

斗地主沿用上述三端回归。地主胜用例中前台 C 不主动叫地主。前台客户端首次无解时留图 `AUTO_PASS.png` 并点击「不要」，核对服务端 `CLICK_PASS`。其余无解窗口等到期，核对 `WAIT_PASS` 和服务端 `PASS_3S`。随机牌序不保证每局遇到相同场景。

三端恢复的 `PASS` 只证明整局与重启流程完成。计时验收需在首次停服前的服务端日志中分别找到 `[TRIO] CLICK_PASS` 和 `[TRIO] PASS_3S`，并核对点击端截图。若前台没有遇到无解窗口，只记录实际覆盖的路径，另开新用例补验。

四色牌在同一套隔离目录中另选全新用例名，先停掉使用 25566 的测试服。用 `./scripts/gradle17 --offline -Ptrio -PtrioTest=<用例名> -PtrioColors -Ppair=server runServer` 启动两人服。看到 `[TRIO-COLOR] FIXTURE_READY` 后保留相同参数，分别改为 `-Ppair=a runClient` 和 `-Ppair=b runClient` 启动两个中文客户端。首局固定牌序，连续两个无解席中 A 等 3 秒，B 用界面点击「摸牌」。保持 B 在前台，对比其 `screenshots/DRAW.png` 与 `DRAW_NEXT.png`，再核对两端 `PUBLIC_TIMER` 和服务器 `WAIT_3S` 与 `CLICK_DRAW`。整局结算后默认立即重开。用例名以 `Listen` 结尾时，测试客户端留出完整的 3 秒公开动画队列预算，便于核对末手与落冠音效，随后再重开。出现 `[TRIO-COLOR] PASS` 且两端退出后，在控制台用 `stop` 停服。驱动仅在专用新世界生效，不进入发布包。

#### 转盘双人陪练

先保存并停止占用本机 25566 端口的测试服。另选新用例名，三个进程统一使用 `-Ptrio -PtrioTest=<新用例名> -PtrioColors -PtrioPractice`。沿用上面的专用世界、回环地址和简体中文检查。

1. 用 `./scripts/gradle17 --offline -Ptrio -PtrioTest=<新用例名> -PtrioColors -PtrioPractice -Ppair=server runServer` 启动。看到 `FIXTURE_READY` 后，保留相同的用例和模式，改为 `-Ppair=b runClient`。
2. B 端出现 `[WHEEL-PRACTICE] SEATED TableB` 后，再用 `-Ppair=a runClient` 启动玩家窗口。两端自动入座一次，TableB 当房主。TableA 的准备、出牌和重开由玩家操作。点「准备」开局，结算回房后再点「准备」可继续。
3. 每局使用正常 124 张牌中的一副指定牌序。TableA 先手，起手七张含四张转盘。首局逐张打出可观察四种结果，最后一张手牌直接获胜的规则仍适用。后续轮换八副牌序。TableB 按本席合法动作优先出数字牌，主动选择等待约两秒，无解时使用正常自动操作。

仅练习世界记录本次战绩。陪练不会自动退出，结束时退出两个练习窗口，在对应服务端控制台用 `stop` 保存停服。此模式不用于验证随机分布，也不计作完整人工验收。

#### 转盘三端与重启测试

> [GF1.7](../games/color_cards/plans/game-feel.md#gf1-移除主动旁观) 起，C 端先查房，开局后只凭公开桌面就绪。自动化探针统计实际解码的消息。开发驱动与探针均从发行 JAR 排除。

沿用上述回环地址、专用新世界及中文客户端检查。各次测试换新用例名，只有恢复原局时沿用同一名字。两个模式分别运行，不能与 `-PtrioColors` 或 `-PtrioFarmers` 混用。

- **三端观察**　使用 `./scripts/gradle17 --offline -Ptrio -PtrioTest=<新用例名> -PtrioWheel -Ppair=server runServer`。出现 `FIXTURE_READY` 后，保持同样的用例和模式，按 a、c、b 顺序分别用 `-Ppair=<角色> runClient` 启动。B 放在前台以显示手牌和头像。A、B 实际入座，C 重载资源、只读查房并核对 B 准备、取消和再次准备。服务端载入五份受控局面，A 逐局按本席令牌出牌。按同一局 ID 对照三端 `[W-19]` 中的停针、两批落点及开放决定，截图位于各自 `screenshots/`。`HOLD` 位于停针后 1.1～1.35 秒，第一批已到手，闪电尚未传递。仅以服务端 `[W-19] PASS` 和三个客户端正常退出作为自动完成依据。最后用 `stop` 正常停服。
- **报单与胜利**　沿用 `-PtrioWheel`，新用例名以 `Crown` 结尾。按 server、c、b、a 启动，A 保持前台。核对服务端 `[GF7] PASS 6 cases`，三端 `[GF7] AUDIO` 的请求和起音，A 的两次 `RETURN` 和 C 每局个人通道零包。按 `screenshots/GF7_<场景>_<时点>.png` 检查手牌折角和牌背、第一张补牌、末手、落冠与成绩单。三端退出后用 `stop` 停测试服。
- **转盘与闪电**　沿用 `-PtrioWheel`，新用例名以 `Storm` 结尾。按 server、c、a、b 启动，B 保持前台。核对服务端 `[GF6] PASS 11 cases`，三端 `[GF6] AUDIO`、`[W-19]` 时序、`BRAKE`、`BEFORE_STOP`、`PRIZE` 和 `FOLD` 截图、目标手牌和 `sky` 状态。单独落雷含威力 2、6、8，另有威力 8 未中封顶。C 可以看到真正命中的雷道，不应有头顶云、云影、云内细闪和个人通道包。R7.2 增加三端 `MATERIAL` 材质、粒子与天气记录，`SKY` 检查连续传云、未中强度、峰值和恢复时长，`SAMPLE` 对应 `screenshots/GF6_<场景>_<时点>.png`。对照 `CHARGE_LATE`、`IN_CLOUD`、`IN_CLOUD_FADE`、`MAIN`、`MISS_HELD` 与 `RECOVERY`。常规模式用 A 比较三档目标头顶云与落雷，B 核对头像威力和手牌，C 确认天空与音频隔离。B 仅在本人获得操作时允许本地悬停音。命中后驱动在操作开放后再观察 1.9 秒，只推迟报告，不延长牌局时限。另取新用例名，四端都加 `-PtrioWheelViews`，保留 8 组第一人称和 1 组第三人称，另两组在传云时分别低头到 25°、38°，按 B 端 `VIEW` 的局号和实际俯角找 `<局号>_DEAL.png`、`<局号>_STRIKE.png`。每轮三端正常退出后用 `stop` 停服。
- **惩罚与反制**　沿用 `-PtrioWheel`，新用例名以 `Penalty` 结尾，如 `-PtrioTest=gf5w01Penalty`。按 server、c、b、a 启动，A 保持前台。A 通过界面操作，B 参与反制，C 在桌边只接公开数据。核对 `[GF5]` 的 12 个场景、三端 `AUDIO`、服务端 `CLOCK` 与 C 的私人通道计数。留意 C 重载后首个摸二，甩风应先于落桌重拍或同帧启动。截图在各端专用目录的 `screenshots/GF5_*.png`。三端退出后用 `stop` 停测试服。
- **普通功能牌**　沿用 `-PtrioWheel`，新用例名以 `Effects` 结尾，如 `-PtrioTest=gf4w01Effects`。按 server、c、b、a 启动，A 保持前台，由专用驱动出牌。A、B 在座，C 在桌边。查 `[GF4]` 的 15 个场景、三个客户端的声音请求和实际启动次数、`screenshots/GF4_*.png`，包含真实超时、选择隐私和两次末手结算。五次选色包括手选四色和超时自动选绿。每端核对 5 条 `ASSETS`、15 条 `BLOOM`，对照同一机位的早、中、晚三帧。只有 A 抓取个人悬停和点击收尾。
- **卡牌运动与发牌**　沿用 `-PtrioWheel`，使用以 `Flight` 结尾的新用例名，按 server、c、b、a 启动。A 保持前台，由隔离驱动操作。三端检查 `[GF3]` 开局、倒序五张、同点四张、三张、背向对子、单张、摸一张和接受十二张，再跑 5 个转盘场景与 GF1 管理回归。对照各端 `screenshots/GF3_*.png`、公开牌序和声音记录，重点看本人离手交接、环顾与他人只见摸牌背面。
- **手牌与分端声音**　使用同样的 `-PtrioWheel` 命令和以 `Feel` 结尾的新用例名，改为按 c、b、a 顺序启动，首局保持 A 在前台。保持专用客户端中玩家与方块音量可听。A 用游戏界面模拟悬停、选中、取消、误点和双击出牌。对照 A 的 `GF2_SELECTED.png`、`GF2_INVALID.png`、`GF2_PENDING.png` 以及 B、C 的 `GF2_WAIT.png`。三端均需出现 `[GF2] PASS`，查看 `[GF2] AUDIO` 的播放请求与实际启动声源，A 应只有一次成功回执，C 不得有玩家声。后续五局与管理检查按下条收尾，测试驱动不改系统音量或系统鼠标位置。
- **局外管理**　普通五局各核对 C 的 `personal-channel packets=0`。随后原桌重开，验证无权不弹窗、B 让座、C 取消、超距撤权、旧确认失效、接替、归位与接替后清空。等待服务端 `[GF1] PASS`、`[W-19] PASS` 和三端正常退出，再输入 `stop`。如需检查真实按钮，另取以 `Ui` 结尾的新用例名，使用相同参数但按 a、b、c 启动，C 保持前台。菜单与二次确认截图在 C 的 `screenshots/`。
- **固定场景中止**　`-PtrioWheel` 自动联调时，若测试桌被拆除，驱动记录 `[TRIO] ABORT` 和 `aborted` 标记，并通知客户端退出。该轮不计通过。正常 `stop` 停服，排查后换新用例。专用练习模式与存档恢复用例仍按各自流程处理。
- **自适应截图**　沿用三端观察步骤，在服务端和各客户端的 `-PtrioWheel` 后加 `-PtrioWheelViews`。相同的转盘 +8 和闪电 +8 牌例重复八次。B 自动切换专用测试窗口和视野，第一局先等原版进服提示消失，再由 A 出牌。按 B 端 `[W-19] VIEW` 中的局号与实际帧缓冲尺寸查找 `<局号>_DEAL.png`。高分屏按输出像素核对，勿把窗口逻辑尺寸当作截图分辨率。
- **一键复验重启恢复**　Mac 先确认项目的 `run/server/eula.txt` 已由本人接受，关停占用 25566 的本机测试服。运行 `python3 -B scripts/playtest/recovery.py sample02`，每轮使用新名字。[恢复工具](../../scripts/playtest/recovery.py) 只为本轮建 `run/trio/server/automation-sample02`，执行下面的两次独立服启动和两次 `stop`，不连客户端。保留 `first.log`、`restart.log`、标记和世界。加 `--check` 只读复查局号、时钟、旧局、战绩、布局与保存。等待检查点最多 180 秒，中断或超时会向自己启动的进程发送 `stop`。异常后先查看分轮日志并确认端口已释放，不复用失败目录。此用例与 A/B/C 真实联网分开验收。
- **重启恢复**　仅用 `./scripts/gradle17 --offline -Ptrio -PtrioTest=<新用例名> -PtrioRecovery -Ppair=server runServer`，不连客户端。驱动在实体桌上分配测试席位，载入护盾版牌局，第一批发到 13 张、停针满 1.1 秒后全员离席。出现 `[W-20] RESTART_READY` 时用 `stop` 正常停服。重新执行相同命令，核对 `RESTORED_PAUSED` 的局号、时间与张数，再检查第二批到 21 张、换人、旧操作失效、结算去重与拆桌。P1 起同一新世界还会摆放斗地主副桌，模拟末手后战绩未入账的快照。两次启动都应看到 `[P1] POKER_FINISH`，局号相同、`scoredOnce=3`。看到 `[W-20] PASS` 后用 `stop` 停服。
- 上述自动化驱动只在 `src/pair/trioTest/java` 编译。源目录的测试存档仅供读入专用世界。运行结束后在不加任何 `-Ppair` 或 `-Ptrio` 参数的情况下干净构建，检查发布包排除驱动。


### 固定试玩与热更新

在 Cursor 的「终端 → 运行任务」中选择下表中的任务。已有的「启动开发客户端」仍打开普通开发目录。新任务默认离线，首次在新机器上使用前先完成普通客户端的依赖下载。

| Pekora Game Plat 任务 | 终端命令 | 用途 |
| --- | --- | --- |
| 固定试玩（资源热更新） | `./scripts/gradle17 --offline -Pplay runClient` | 日常试玩，进入 `run/play/saves/Playground` |
| 固定试玩（允许附加调试） | `./scripts/gradle17 --offline -Pplay -PdebugPlay runClient` | 同一份试玩世界，额外开启本机 Java 调试 |
| 隔离测试客户端 | `./scripts/gradle17 --offline -Pautomation runClient` | 使用 `run/automation/saves/Automation`，自动化脚本另行指定 |

两个试玩任务二选一。启动后保留游戏窗口和运行任务的终端。切回 Cursor 时，单人世界可能自动暂停，回到游戏继续即可。要重启时先保存退出，再关闭客户端。运行目录不进 Git。若目标世界不存在，会进入菜单，可在相应目录创建同名创造世界。

- **模型、贴图和语言**　试玩启动时将资源目录链接到 `src/main/resources/assets`。保存后在游戏中按 **F3 + T**，Mac 可能要按 **fn + F3 + T**。无需再运行 Gradle。原版资源重载会短暂显示加载画面。
- **数据包**　当 `src/main/resources/data` 已存在于启动时，试玩端也会链接它。有权限时可用 `/reload` 刷新配方等数据。首次新增整个资源根目录需重启。使用符号链接的平台需要创建链接的权限。
- **Java 方法体**　用「允许附加调试」启动，再在 Cursor「运行和调试」选择「Pekora Game Plat · 附加到试玩客户端」。保存且编译通过后用 Java 调试器的 Hot Code Replace 操作应用修改。仅调试模式监听 `127.0.0.1:5005`。普通构建不会自动替换已加载的类。
- **必须重启的情形**　新增字段或方法、变更注册、依赖、启动参数或初始化时缓存的状态。调试器拒绝替换或效果不符时也要重启。试玩端启动时复制编译结果，隔离测试端使用独立的存档、配置与日志。

### 构建产物

| 项目 | 当前值 |
| --- | --- |
| 版本 | Minecraft 1.20.1 · Forge 47.4.28 · Gradle 8.8 · ForgeGradle 6.0.42 · JDK 17 |
| 常规构建产物 | `build/libs/pekora_game_plat-0.1.1.jar` |

在 Mac 上可用 `shasum -a 256 build/libs/pekora_game_plat-0.1.1.jar` 核对常规构建与测试服使用的文件是否一致。隔离构建请使用当轮 `result.json` 中的 `jar.path` 和 `jar.sha256`。

### 常见问题

- 构建报 `NoSuchFileException` 并指向一个已不存在的 Gradle 目录：说明连上了旧的 Gradle 守护进程。运行 `./scripts/gradle17 --stop` 后重试。
- 首次运行报 `zip END header not found` 或网络超时：通常是下载中断造成的，重试一次即可。
