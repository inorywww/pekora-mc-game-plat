# Pekora Game Plat

Pekora Game Plat（模组 ID `pekora_game_plat`）是一个计划在 Minecraft Java 版中实现的多人桌游模组。玩家在世界里放下桌子，和朋友围桌入座，在桌面上看公共牌，在自己的界面里看手牌。

## 试玩桌椅

1. 进入创造模式，按 E 搜索「四色牌桌」和「桌游椅」。
2. 找一块 3×3 的空地，上方再留一格。站在范围外，对准中心地面放下桌子。
3. 在四条桌边的正中外侧放椅子，椅子和桌心相距两格，地面等高。可以任选两边或三边摆放，也可以摆满四边。
4. 右键配套椅子入座，直接移动鼠标可自由环顾。右键本桌桌面打开面板，此时鼠标只移动指针。松开再按住右键可临时环顾，松开恢复光标；打开背包或聊天再关闭，应返回面板。
5. 按 Esc 收起面板，右键桌面重新打开。收起后再按 Esc 进入菜单，按潜行键起身。
6. 第一位入座者是房主，不用准备。第二位玩家入座后右键桌面，点击「准备」。确认后面板收起，左上角显示玩法、人数和「已准备」。右键本桌可重新打开面板并取消准备。
7. 两至四人入座且其他人都准备后，房主点击「开始游戏」即可正式发牌并进入四色牌对局界面。对局中禁止换座，轮到自己时逐张单击高亮手牌预览并点击「确认出牌」或「摸一张」，等待时默认自由环顾，按住左 Alt 查看手牌。需要操作时自动显示指针，按住右键临时环顾，R 平滑回正。左 Alt 和 R 可在按键设置的「桌游」中修改。手牌超宽时点击两侧箭头翻页。支持 Esc 逐层取消确认框/清空选牌/收起（旁观者直接退出旁观）、中场离座右键桌面或任一椅子自动归位、全员离座暂停与手动/自动恢复、主动让座/同队离线替补/二次确认清空对局，以及结算后各自关闭回房间原桌重开。

[四色牌规则](docs/games/color_cards.md)已完成纯 Java 综合验收（含 10,000 局 2～4 人随机对局）、本机独立服双人联机与单张测试 PNG 换肤验收（4B），以及方块实体存档持久化、自动归位、暂停恢复、主动让座与三人替补/清档验收（4C，含用户手动双端试玩通过），可通过 `./scripts/gradle17 :engine:test` 与 `./scripts/gradle17 test` 验证。4D 已通过原桌重开与重启后替补结算验收。房间面板可查看胜场榜，战绩随世界保存并按对局 ID 去重。详见[开发进度](PROGRESS.md)。

[立体桌面与动画](PROGRESS.md#阶段-52-记录)已通过双端试玩。对手手牌只显示牌背。补牌后撤销报单，终局动画结束后清空桌面。关闭结算后，在同一连接内离座再查看原桌或重新入座不会重弹同一局结果。

## 首局试玩目标

四色牌支持 2～4 人，玩家按颜色、数字或功能匹配出牌。第一次试玩的标准是两名玩家能在独立服务器上完成一局，并在同一张桌子上再开一局。

1. 放置桌子，两人分别入座并准备。
2. 服务端发牌。每个人只收到自己的手牌和对局公开信息。
3. 玩家轮流出牌或摸牌，由服务端判断操作是否合法。
4. 对局结束后显示结果，清理上一局的状态，再次准备。

先用简单界面验证玩法，再加入立体牌堆、出牌动画和适合《剑与王国》的中世纪主题。计划通过资源包更换外观，后续游戏可以复用房间与座位逻辑。对局支持断线恢复和真人替补的设计已确定。

计划按游戏划分内部模块，为棋盘、骰子等玩法保留扩展空间。同一 Minecraft 版本和加载器下，所有内置游戏随一个 JAR 发布。

## 开发与兼容性

详见[兼容性指南与冲突记录](COMPATIBILITY.md)。

| 项目 | 当前选择 |
| --- | --- |
| 游戏 | Minecraft Java 版 1.20.1 |
| 开发基线 | [Forge 47.4.28](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html) |
| 工具 | JDK 17、Cursor、Forge MDK 自带的 Gradle Wrapper |
| 测试计划 | 先在 Mac 上运行独立服务端和两个客户端，再到 Windows 的目标整合包中验证 |

计划尽量兼容 Forge 47.2.x～47.4.x。开发和测试使用 47.4.28，其他小版本和最低兼容版本待验证。《剑与王国》是首个适配目标，基础玩法计划可独立运行。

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
