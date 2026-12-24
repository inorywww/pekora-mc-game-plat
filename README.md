# Pekora Game Plat

Pekora Game Plat（模组 ID `pekora_game_plat`）是 Minecraft Java 版的多人桌游模组。玩家在世界里放下桌子，和朋友围桌入座，在桌面上看公共牌，在自己的界面里看手牌。

[阶段 6](PROGRESS.md#阶段-6-归档)已通过 Windows 开发副本试玩。阶段 7 在干净 Forge 47.4.20 环境完成双人对局和第三人接替。仅排除 SeedGen 的《剑与王国》副本通过 [Windows Jade 九格检查](docs/compatibility/stage7.md#windows-w1w5-回报)和 [Mac 与 Windows 双机入座、重连、保存重载](docs/compatibility/paired_test.md#双机首次连接与重连)。[双机首局和原桌重开](docs/compatibility/stage7.md#双机联合试玩)已跑通，[左 Alt、改键和切窗](docs/compatibility/stage7.md#左-alt-联合复验)已通过 Windows 复验，[罚摸动画与输入恢复](docs/compatibility/stage7.md#罚摸动画联合复验)已通过 Windows 玩家复验。临时 8 GiB 参数两轮正常退出，原参数稳定性另验。完整组合仍有[保存退出异常](docs/compatibility/stage7.md#后续整合包处理)，面板服的正式验收仍待完成。

> 下方操作适用于[实服反馈候选 v15（等待手牌调整版）](docs/compatibility/stage7.md#等待手牌调整版)。新局 124 张牌，含 4 张汽水。旧局保持 122 张和 2 张汽水，原桌重开才换新牌组。升级前请[备份世界](COMPATIBILITY.md#四色牌存档与回退)，服务端和所有玩家须使用同一份 JAR。

## 生存合成

使用 3×3 工作台。每次合成得到一件，空格留空。木板可混用，地毯可选任意颜色的羊毛地毯。两张配方分别在取得纸、羊毛地毯时解锁。

| 从上往下 | 四色牌桌 | 桌游椅 |
| --- | --- | --- |
| 第一行 | 纸 · 纸 · 纸 | 木板 · 空 · 空 |
| 第二行 | 木板 · 木板 · 木板 | 木板 · 地毯 · 空 |
| 第三行 | 木棍 · 空 · 木棍 | 木棍 · 木棍 · 空 |

一桌两椅共需 3 张纸、7 块木板、6 根木棍、2 块羊毛地毯。椅子也可以左右镜像。材料不影响外观。首次装入已有世界时，可重新拾取对应材料触发解锁。

## 试玩桌椅

1. 按[生存配方](#生存合成)制作，或在创造模式按 E 搜索「四色牌桌」和「桌游椅」。
2. 找一块 3×3 的空地，上方再留一格。站在范围外，对准中心地面放下桌子。
3. 在四条桌边的正中外侧放椅子，椅子和桌心相距两格，地面等高。可以任选两边或三边摆放，也可以摆满四边。
4. 右键配套椅子，入座自动打开房间面板。松开再按住右键可临时环顾，松开恢复光标。开局前同桌换椅保留面板开合状态，独立椅只入座。
5. 按 Esc 收起面板，右键桌面重新打开。收起后再按 Esc 进入菜单，按潜行键起身。
6. 第一位入座者是房主，不用准备。其他玩家入座后点击「准备」。确认后面板收起，左上角显示玩法、人数和「已准备」。右键本桌可重新打开面板并取消准备。
7. 两至四人入座，其他人都准备后，房主点击「开始游戏」。对局中不能换座。离座后右键原桌或配套椅子可归位。

轮到自己操作时自动显示指针。普通回合点「摸牌」直接结束回合，或逐张点选后点「出牌」。选中后左侧变为「重选」，带青色条的牌可追加。无效组合可悬停「出牌」查看原因。用左右箭头翻页，按住右键临时环顾，R 回正。Esc 优先关弹窗或清空选择，没有待处理项时进入原版菜单。

[等待回合](docs/games/color_cards.md#等待回合)时手牌缩小，可直接环顾、开箱、使用物品或滚动快捷栏。按住左 Alt 查看，左 Alt 和 R 可改键。轮到你时已打开的背包、聊天或容器保留在前台，关掉后按最新状态恢复。计时照常进行。[自动过牌、跳过与惩罚](docs/games/color_cards.md#自动事件与过渡)的展示时间包含动画，不扣下一次决策的时限。

路过时可看公共桌面。右键进行中的桌子进入旁观，可走动、跳跃和操作世界。按住左 Alt 可查看管理选项。再点同桌退出，点另一张进行中的桌子切换，离桌心达到 8 格自动退出。接替成功后才能看到对应席位的手牌。

结算时可以直接返回，也可以看完桌上的庆祝动画再查看成绩单。赢家置顶并显示皇冠，青色底标记本人，平局按座次排列。参与者点击「返回房间」或按 Esc 即可单独回到房间，旁观者自动退出，只看到约 3 秒的胜负提示，重开后需重新旁观。重开前需要重新准备，原房主离座后由仍在座的成员接任。

打出需要指定颜色的万能牌后，单击四色盘的一个扇区，可选原色。遇到摸牌惩罚，左侧可直接接受，选牌后改为重选，右侧确认反制。自己的头像圆环会预告惩罚去向。汽水瓶的标签表示判定色，瓶盖停在同色时就会喷发。汽水和普通惩罚同时出现时先处理汽水，调暗的数字是稍后再处理的普通惩罚。双人主动反转出现双箭头和 ×1 时，可以再出一张或放弃。

在 Minecraft「音乐和声音」中调节「方块」可控制附近的纸牌、汽水和格挡声。「玩家」控制本人行动、最后 5 秒、报单与结算提醒。其他界面在前台时仍有本人操作提醒，旁观者听不到别人的操作提示。静音时可看头像、计时条和桌面动画。

点到不能出的牌会短暂闪红，悬停可查看原因。提交后超过半秒未收到结果会出现等待图标，客户端会自动查询当前状态，不会自动再出一次牌。如果提示操作未生效，确认当前选牌后可重试。联机双方请使用同一版 JAR。

等待时按住左 Alt 唤出指针，点击右上角齿轮后即可松键。按权限显示让座、接替或清空，均需再次确认。Esc 先取消确认，再关闭菜单。管理菜单不暂停计时。全员离开或重新加载后，圆环中心显示归位人数。到齐自动继续，未到齐时在座玩家可单击「提前恢复」。

[四色牌规则](docs/games/color_cards.md)已完成纯 Java 综合验收（含 10,000 局 2～4 人随机对局）、本机独立服双人联机与单张测试 PNG 换肤验收（4B），以及方块实体存档持久化、自动归位、暂停恢复、主动让座与三人替补/清档验收（4C，含用户手动双端试玩通过），可通过 `./scripts/gradle17 :engine:test` 与 `./scripts/gradle17 test` 验证。4D 已通过原桌重开与重启后替补结算验收。房间面板可查看胜场榜，战绩随世界保存并按对局 ID 去重。详见[开发进度](PROGRESS.md)。

[立体桌面与动画](PROGRESS.md#阶段-52-记录)已通过双端试玩。其他人的立放手牌朝桌心是红白格纹，朝持牌者是奶油白苹果水印。两侧都没有真实牌面。补牌后撤销报单，终局动画结束后清空桌面。关闭结算后，在同一连接内离座再查看原桌或重新入座不会重弹同一局结果。

[四色牌对局界面与手牌交互](PROGRESS.md#阶段-54-记录)已通过自动验收和用户双端试玩。[5.5 界面状态与管理](DEVELOPMENT_PLAN.md#55-界面状态与管理任务拆分)已完成五组共 25 项，自动验证和最终双端试玩均通过，详见[阶段 5.5 记录](PROGRESS.md#阶段-55-记录)。

## 首局试玩目标

四色牌支持 2～4 人，玩家按颜色、数字或功能匹配出牌。第一次试玩的标准是两名玩家能在独立服务器上完成一局，并在同一张桌子上再开一局。

1. 放置桌子，两人分别入座并准备。
2. 服务端发牌。每个人只收到自己的手牌和对局公开信息。
3. 玩家轮流出牌或摸牌，由服务端判断操作是否合法。
4. 对局结束后显示结果，清理上一局的状态，再次准备。

先用简单界面验证玩法，再加入立体牌堆、出牌动画和四色牌的田园像素风主题。可通过本地资源包逐项替换桌布、卡牌、界面和音效，后续游戏可以复用房间与座位逻辑。对局支持断线恢复和真人替补的设计已确定。

计划按游戏划分内部模块，为棋盘、骰子等玩法保留扩展空间。同一 Minecraft 版本和加载器下，所有内置游戏随一个 JAR 发布。

## 开发与兼容性

详见[兼容性指南与冲突记录](COMPATIBILITY.md)。

| 项目 | 当前选择 |
| --- | --- |
| 游戏 | Minecraft Java 版 1.20.1 |
| 开发基线 | [Forge 47.4.28](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html) |
| 工具 | JDK 17、Cursor、Forge MDK 自带的 Gradle Wrapper |
| 测试计划 | [阶段 7 按环境分别记录](docs/compatibility/stage7.md)，从干净 Forge 到 Windows 整合包和朋友联机 |

兼容目标为 Forge 47.2.x～47.4.x。开发使用 47.4.28，候选 JAR 已在干净的 47.4.20 上验证基础玩法。最低支持版本待确定，具体测试组合见[兼容性记录](COMPATIBILITY.md#版本与证据)。

## 从哪里开始

- 想查每款游戏怎么玩，查看 [各游戏玩法](docs/games/README.md) 或直接打开 [四色牌规则与示例牌局](docs/games/color_cards.md)。
- 想了解入座、替补、续局和计分，查看 [玩法设计](GAME_DESIGN.md)。
- 想了解模块、网络同步和存档，查看 [工程架构](ARCHITECTURE.md)。
- 回顾已确认和待定的选择，查看 [设计讨论清单](DISCUSSIONS.md)。
- 想知道下一步能体验什么，查看 [开发进度与验收标准](PROGRESS.md)。
- 在 Cursor 中打开 [当前任务看板](TASKS.md)，查看当前步骤、验证结果、阻塞和下一项。
- 查看每阶段的任务、依赖和交付条件，打开 [详细开发计划](DEVELOPMENT_PLAN.md)。
- 查看桌椅模型、房间 UI 参考图和资源包换肤步骤，打开 [美术资源指南](ASSETS.md)。
- 接手开发或开启新会话，先读 [项目接手指南](AGENTS.md)，再核对实际进度。
- 想看参考项目 MChjong 中可以借鉴的代码，查看 [MChjong 可借鉴代码索引](MCHJONG_REFERENCE.md)。仅供借鉴，不是实现规范。
- 想了解项目已经发生的变化，查看 [更新日志](CHANGELOG.md)。

## 本地开发

### 四色牌五组策略回归

在含历史提交 `6c447d8` 的完整仓库运行 [`./scripts/colorcards/compare`](scripts/colorcards/compare)。需要 Bash、Git、tar 和 JDK 17，Mac 自动选择 17。脚本隔离编译旧引擎和当前工作区引擎，不切换分支，不依赖 `.local`、Gradle 构建产物或游戏客户端。独立于日常单元测试，模拟代码不进模组 JAR。

每版按 [5.0.5 策略和种子](PROGRESS.md#阶段-50-记录) 跑 5 × 10,000 局，旧版 A 组核对历史基线。仅退出码为 0 时使用 `build/colorcards-comparison/legacy.json` 和 `current.json`，按 strategy、players 对比。超限、牌归属或手牌守恒异常、未全部决胜或历史基线不符均失败。改玩法后先分析差异，保留旧基线。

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

### 阶段 6 的 Windows 试玩

采用 SMB 方案 B。Mac 维护源码、素材、测试、文档和 Git。Windows 在本机副本编译运行并记录试玩问题。两台电脑可使用不同的 Codex 会话。日常试玩无需提交或推送。阶段 6 第一次看样稿，第二次按[整局试玩清单](docs/assets/color_cards/PLAYTEST.md#windows-整局试玩)验证一局和原桌重开，阶段 7 再接入实际整合包。

**Mac 发布**

1. 仅在可信局域网使用。Mac 上的 `.local/PekoraPlay/` 是专用文件共享目录，SMB 名称为 `PekoraPlay`，只读、禁访客、要求加密。用 `/usr/sbin/sharing -l` 核对路径和权限。在「系统设置 → 通用 → 共享 → 文件共享」查看地址及「选项」里的 Windows 文件共享账户。账户密码只在系统界面输入。关闭或迁移时只移除本项目共享，勿影响其他共享。
2. 核对要分享的工作区改动，运行相关测试。工程根目录执行 `./scripts/lan/publish`，记下输出的 12 位版本号。同步由 Mac 主动发布触发，后续本地编辑不会自动改变已发布版本。工程同步使用共享根目录的 `Sync.cmd`、`Sync.java`、`snapshot.zip` 和 `latest.txt`。候选 JAR 单独放在 `Candidates/`。
3. 快照收录当前源码、运行资源、文档、构建文件和必要脚本，含符合路径与类型清单的未提交文件。新资源扩展名要核对 `scripts/lan/publish`。不传 Git 历史、本机配置、构建缓存、运行目录、测试世界、凭据和试听目录。首次发布及脚本修改后可在 JDK 17 环境用 `python3 scripts/lan/test_sync.py` 做隔离检查。

**Windows 首次使用**

1. 使用 JDK 17，在准备运行脚本的环境核对 `java -version` 和 `javac -version`。如果有多个版本，可在单独的命令提示符窗口用 `set "JAVA_HOME=实际的 JDK 17 安装目录"` 并从同一窗口启动脚本。两份脚本均优先使用该变量。首次下载 Forge 和 Gradle 依赖需要联网。
2. Mac 在线时在资源管理器地址栏输入 `\\Mac的局域网IP\PekoraPlay`。用被允许访问该目录的 Mac 账户登录。只从自己的可信共享运行 `Sync.cmd`。脚本校验 SHA-256，显示 `Ready` 和版本号后打开本地 `%LOCALAPPDATA%\PekoraPlay\game_plat`。无需克隆仓库。不要把此路径指向已有的开发项目。
3. 运行本地 `Play.cmd`。选 1 启动普通客户端，选 2 构建并启动独立服与双客户端。首次运行若缺少本机 EULA 文件，阅读 [Minecraft EULA](https://www.minecraft.net/eula) 后自行选择。服端出现 `Done` 后在启动窗口按键打开 TableA，进入世界再按键打开 TableB。新建客户端选项默认为简体中文，已有选项按[语言说明](#开发客户端语言)核对。
4. 结束时退出客户端，在测试服控制台输入 `stop`，等保存结束。发送版本号、复现步骤和截图给 Mac 端。可用 `type .pekora-version` 查看版本，首行前 12 位应与发布时一致。不同操作系统无需共享聊天记录。

**本地牌面预览**　选 2 进入世界后，开局前在聊天栏输入 `/pekora_sample`。点选查看暖金边，Esc 关闭。用 `/pekora_sample 36` 和 `/pekora_sample 60` 观察重叠和分页，后者可查看全部 60 种基础牌面。预览只在本地双端开发模式启用，正常发行包不含此命令。见[对照与反馈步骤](docs/assets/color_cards/PLAYTEST.md)。

**之后更新**　退出本地游戏、服务端及构建后再运行共享中的 `Sync.cmd`。相同版本可直接重开本地 `Play.cmd`。存档、语言设置、EULA、日志和 Gradle 缓存均留在本机。检测到源码改动、非托管目录或损坏的快照会停止，请保留现场并检查提示。此脚本不提供运行中的资源热更新。

### 阶段 7 的候选 JAR 交付

**Windows 接收**　打开之前连接的 `PekoraPlay` 共享，进入 `Candidates`，双击 `Receive.cmd`。使用已装的 JDK 17 和 Windows PowerShell，不需要运行 Gradle 或同步工程。只在确认来自自己 Mac 的共享中运行。

1. 首次成功显示 `Received` 和本地文件位置，相同版本再次运行显示 `Already verified`。两次都核对 `Get-FileHash` 与 Mac 报告的 64 位 SHA-256，字母大小写可不同。通过终端调用时加 `/quiet` 可跳过暂停，退出码应为 0。
2. 候选文件存入 `%LOCALAPPDATA%\PekoraPlay\phase7\received\<完整 SHA-256>\`，由该目录上一级的 `latest.txt` 标记最近成功版本。同名不同内容分目录保留。接收只建立[测试位置](docs/compatibility/stage7.md)并核验文件，不运行游戏，不写入任何 `mods/`。
3. 失败时查看提示并保留原文件。共享更新中可稍后重试。若已有文件损坏，先确认并移走对应的损坏版本目录，再重新接收。只使用成功核验且与 Mac 报告一致的文件。

**Mac 交付**　先按[素材与发布检查](ASSETS.md#田园素材制作与管理)完成 JDK 17 干净构建、全量测试及 JAR 校验。检查当前提交和未提交差异，确认现有 `PekoraPlay` 共享路径、加密、只读及禁访客设置。在项目根目录运行以下交付脚本。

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

项目试玩使用简体中文。普通开发、固定试玩、自动化和双人客户端分别读取 `run/client`、`run/play`、`run/automation`、`run/pair/a`、`run/pair/b` 下的 `options.txt`。本机配置不入库。新环境可在游戏的「选项 → 语言」中选择简体中文，或在关闭客户端后将对应文件的语言行设为 `lang:zh_cn`。发布模组跟随玩家的语言设置。

### 本机双人联机测试

先完成普通开发环境的依赖下载。在 Cursor 中依次运行「双人测试服（仅本机）」「双人测试客户端 A」「双人测试客户端 B」，或在三个终端分别运行：

```sh
./scripts/gradle17 --offline -Ppair=server runServer
./scripts/gradle17 --offline -Ppair=a runClient
./scripts/gradle17 --offline -Ppair=b runClient
```

等服务端显示 `Done` 再启动客户端，A 进入世界后再开 B。客户端以 `TableA`、`TableB` 自动连接 `127.0.0.1:25566`。双人测试客户端会在连接界面第 60 个游戏刻检查本机登录状态。若仍在握手且收包统计为零，会在原连接上请求读取一次，不自动重连。辅助类位于 `src/pair/java`，只随 `-Ppair` 编译，不打入发布包。若仍超时，确认服务端在运行后可手动直连同一地址。在服务端输入 `list` 应同时看到两人。结束时分别退出客户端，并在服务端输入 `stop`。每个角色只开一个实例，不能与 `-Pplay` 或 `-Pautomation` 混用。

三个目录分别为 `run/pair/server`、`run/pair/a`、`run/pair/b`。首次启动测试服时，若本项目 `run/server/eula.txt` 已由本人接受，则复用该文件的副本；否则需自行阅读并确认。测试服使用独立的创造模式世界和本地开发身份，不验证正版账号，仅允许在本机使用，不要对外开放或转发端口。普通开发服和固定试玩世界不使用这套配置。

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
| 产物 | `build/libs/pekora_game_plat-0.1.0-SNAPSHOT.jar` |

在 Mac 上可用 `shasum -a 256 build/libs/pekora_game_plat-0.1.0-SNAPSHOT.jar` 核对本次构建与测试服使用的文件是否一致。

### 常见问题

- 构建报 `NoSuchFileException` 并指向一个已不存在的 Gradle 目录：说明连上了旧的 Gradle 守护进程。运行 `./scripts/gradle17 --stop` 后重试。
- 首次运行报 `zip END header not found` 或网络超时：通常是下载中断造成的，重试一次即可。
