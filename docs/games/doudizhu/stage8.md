# 阶段 8 斗地主验收记录

[进度表](../../../PROGRESS.md) · [当前任务](../../../TASKS.md) · [六组计划](plan.md#开发与验收) · [玩法](rules.md)

## 第一组 专属桌与扑克基础

2026-12-25 · 8.1.1～8.1.3 自动验证通过。Mac 源仓库 `feature/doudizhu`，基线 `cb8a8fc`，保留此前未提交的文档重组与概念图。使用项目 JDK 17、Gradle 8.8、Minecraft 1.20.1、Forge 47.4.28 构建。未发布候选包。

### 实现与审查

| 子项 | 实现与验证 |
| --- | --- |
| 8.1.1 | `doudizhu_table` 与 `color_cards_table` 分别绑定游戏，复用实体类型 `table`、外围八格与通用椅。核对创造栏、四向资源、物品、掉落和双语名称。三人准备完成后，斗地主房主看到禁用的「暂未开放」。服务端不签发开局请求、不允许旁观订阅，不启动或恢复四色牌。用真实三席四色牌快照验证错桌时原文保留、同桌能恢复。房间包格式、四色牌协议与存档格式不变。 |
| 8.1.2 | 按四个物理位置绘制、命中，按规则上限计人数。满员时多余的已放椅仅能换座。核对四种空位 × 六种入座顺序、四个桌面朝向与缺椅、示例西→南→北→西、换座后保留准备与逻辑席、房主转移及第四人不触发挂载。房主席位为 3、另两席为 0 和 1 时，房间包往返后仍显示四行、3/3 和正确房主图标。 |
| 8.1.3 | 54 个唯一标识，手牌按点数降序，同点依次黑桃、红桃、梅花、方块。按传入的逆时针逻辑席序轮发 17 轮，末三张为暗底。固定牌序、非法输入、重复种子和 256 个种子的牌张守恒通过。逐牌检查[资源路径和文字回退](assets.md#第一组临时资源)，模拟单张覆盖与重载。 |

审查包含新增文件。共用占位格改用「牌桌」名称，防止指向斗地主桌边时误报为四色牌。原地换桌后，四色牌渲染和回正先校验桌型，准备面板复用时退出不适用的榜单。复查未改四色牌的规则、注册 ID、原有配方或旧档结构。

### 自动验证

以下命令从项目根目录执行。首次沙箱运行无法写入 Gradle Wrapper 缓存锁，改用本机已有缓存离线执行。编译有弃用 API 提示。

```sh
./scripts/gradle17 --offline :engine:test --tests '*GameRegistryTest'
./scripts/gradle17 --offline :engine:test --tests '*GameRegistryTest' --tests '*GameRoomTest' --tests '*Doudizhu*' --tests '*Poker*' \
  :test --tests '*TableSeatsTest' --tests '*RoomPanelTest' --tests '*ChairInteractionTest' --tests '*GuiScaleRegressionTest' \
  --tests '*ClientRoomTest' --tests '*WatchTargetTest' --tests '*ColorCardsPersistenceTest' --tests '*Doudizhu*' --tests '*Poker*' \
  --tests '*TableAimTest' --tests '*TabletopRendererTest' --tests '*ClientTabletopsTest'
./scripts/gradle17 --offline clean build --rerun-tasks
python3 -B scripts/assets/verify_jar.py
```

- 注册测试 5 项通过。首轮集成 109 项，审查后复测 123 项（引擎 24、根工程 99）。统计以 XML 报告中实际运行的测试为准。
- 干净构建全量通过，引擎 249 项、根工程 499 项，共 748 项，失败、错误、跳过均为 0。包括四色牌旧局、房间、网络、桌面与服务端依赖边界。筛选测试与全量回归不重复计数。
- 本地模组 JAR 校验通过，412 个类、133 份资源、150 对中英文键。核对运行类、资源、元数据、翻译参数与方块名称，无额外测试类。
- JDK 17 下运行 `python3 -B scripts/lan/test_sync.py`，临时目录导出、接收、更新和本地数据保护通过。未写入实际共享。另核对 14 份相关文档的 256 条本地链接及锚点、任务勾选和新增文件，`git diff HEAD --check` 通过。

### 未测范围与续接

本组不启动 MC。尚未实测创造栏、摆放与拆除、实际渲染、跨桌操作、资源包重载或三人联机。暂用淡蓝桌面，未增加生存合成配方。未接入斗地主对局，不能发起整局。8.1 父项等第五组 8.3.11 正式资源通过。三次人工试玩留在第四、第五和第六组，阶段 7 另行记录。

下一项为[第二组 8.2.1](plan.md#第二组-牌型与比较)，沿用引擎 `games.doudizhu.cards` 数据，先确定统一牌型结果。花色只用于显示排序。

## 第二组 牌型与比较

2026-12-25 · 基线 `feature/doudizhu` 的 `59614b0`，已核实第一组与文档重组推送到同名远端分支，`main` 仍为 `cb8a8fc`。本组在本地开发，沿用第一组构建环境。

### 规则与边界

- **8.2.1**　[PlayKind](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/rules/PlayKind.java) 定义 14 种牌型。[PlayPattern](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/rules/PlayPattern.java) 记录类型、主体最高点和连续组数。普通跟牌只允许同型同长且主体更大。连续牌截至 A，单张可到大王。测试核对乱序、同点异花色平手、三带、顺子和连对的长短边界。
- **8.2.2**　[RankCounts](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/rules/RankCounts.java) 按点数记录持有的花色。先验证连续主体，再从其他点数取翅膀。同点单翅最多两张，对翅每个点数最多一对。测试包含四连纯飞机、带双王、主体多余同点牌、拿另一炸弹凑两对等情况。四带二仍是普通牌，只有独立炸弹和王炸返回 `isBomb()`，实际翻倍留到第三组。
- **8.2.3**　[PlayRules](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/rules/PlayRules.java) 的 `classify` 判断整个选牌组合，`lead` 和 `follow` 另外检查实体牌归属，拒绝空选、重复、未持有和超出 20 张上限的输入。`canFollow` 只返回布尔值，按点数查同型、炸弹和王炸，允许拆牌。未加入推荐、计时或回合推进。

### 交叉检查与回归

[穷举测试](../../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/rules/FollowExhaustiveTest.java) 用 39 组定向手牌和 96 组固定种子手牌（`0x8203`，1～12 张），枚举 81,445 个非空实体牌子集。把各子集的识别与比较结果和整手查询对照，19 个目标共 2,565 次一致。定向样例另有手写预期，覆盖只有拆牌能跟、只有炸弹能跟和无解。20 张飞机带对收尾另作定向测试，未穷举所有大手牌。

审查时补齐直接构造跟牌目标的手牌上限检查，复测超长连对、飞机和极大组数，核对新增文件和依赖方向。未改动 MC 层、协议、存档或四色牌规则。

```sh
./scripts/gradle17 --offline :engine:compileJava
./scripts/gradle17 --offline :engine:test --tests '*BasicPatternTest' --tests '*SpecialPatternTest'
./scripts/gradle17 --offline :engine:test --tests '*FollowExhaustiveTest'
./scripts/gradle17 --offline :engine:test --tests '*doudizhu.rules.*'
./scripts/gradle17 --offline :engine:test --tests '*doudizhu.*'
./scripts/gradle17 --offline clean build --rerun-tasks
python3 -B scripts/assets/verify_jar.py
```

本组 19 项、斗地主引擎 30 项均通过。干净构建通过，引擎 268 项、根工程 499 项，共 767 项，失败、错误、跳过均为 0，编译仍有弃用 API 提示。JAR 校验通过，417 个类、133 份资源、150 对中英文键。

**验收结果**　8.2.1～8.2.3 及父项 8.2 自动通过。未启动 MC 或进行三人试玩。下一步从[第三组 8.3.1](plan.md#第三组-纯规则整局)接入叫抢、重发和加倍，真实服务端与手牌界面仍留到第四组。

## 第三组 纯规则整局

2026-12-25 · 基线 `feature/doudizhu` 的 `59614b0` 加第二组未提交改动。沿用项目 JDK 17，新增代码与配套测试均位于引擎的 `games.doudizhu.round` 包。未改 MC 层、网络、存档或四色牌。

### 规则验证

- **8.3.1**　[DoudizhuRound](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/round/DoudizhuRound.java) 按逻辑席、阶段和本局窗口接受动作。[叫抢测试](../../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/round/BiddingTest.java)覆盖有人叫牌的 11 种分支、无人叫重发与起点轮换、64 个种子的两轮全超时、亮底转移、同时加倍和迟到请求。三席各自锁定，提前只能查看已选席位，强制局跳过加倍。
- **8.3.2**　[固定牌序测试](../../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/round/PlayFlowTest.java)从完整发牌进入对局。核对错席、重发请求、非法牌与过期窗口不改变状态，过后仍可再跟，拆对子或仅能炸时保留 15 秒。无解等待含前一动作展示，一家 2 秒、连续两家合计 3 秒。王炸后直接由原席领出。长 tick 可跨连续展示，刚开放的决策保留完整时间。领出超时先试整手，随后依次考虑独立单张、拆对子或三张、拆炸。
- **8.3.3**　[Settlement](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/round/Settlement.java) 先计末手再判春天与反春天，冻结胜方、出完席、三席手数、叫抢与加倍、含王炸的总炸数、王炸标记、两份封顶前后分值和净变化。[计分测试](../../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/round/SettlementTest.java)核对文档算例及 4 种胜负情形 × 4 档叫抢 × 8 种个人选择 × 6 档炸数，共 768 组。另从固定牌序走完末手王炸春天和末手普通炸弹反春天。末手立即冻结唯一结果，1.5 秒后进入结算展示。
- 审查时补充独立王炸标记，防止结算无法区分普通炸弹与王炸。加倍默认值与实际已选席位分别保留，终局清除待跟目标，保留末手。相应断言复测通过。

### 8.3.4 随机整局

[模拟测试](../../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/round/RandomRoundTest.java)使用[四种策略](../../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/round/RoundStrategy.java)，每种使用相同的 830400～830899 共 500 个种子。失败消息含策略、种子、步数、阶段和窗口。每种另取前 8 局移除非法请求做同种子对照，共 32 局不计入下表。

| 策略 | 决策回合 | 成功出牌手数 | 地主胜局 | 至少一份达到 64 分 |
| --- | --- | --- | ---: | ---: |
| ACTIVE_PASS 有解时约三分之二主动过 | 10 / 36 / 51 / 60 | 6 / 21 / 29 / 32 | 199 | 4（0.8%） |
| ORDINARY_FIRST 优先普通牌 | 9 / 25 / 31 / 36 | 9 / 25 / 31 / 36 | 220 | 4（0.8%） |
| BOMB_FIRST 优先炸，必叫抢及加倍 | 10 / 25 / 31 / 37 | 10 / 25 / 31 / 37 | 198 | 280（56%） |
| TIMEOUT 偶数种子全超时，奇数种子混合操作 | 12 / 43 / 55 / 58 | 6 / 19 / 34 / 43 | 371 | 1（0.2%） |

分布依次为最小值、P50、P95、最大值。决策回合包括领出和有解跟牌，含主动过及超时，不计自动过牌和叫抢加倍。选牌只看自己的手牌与公开目标，策略仅用于覆盖规则路径，不据此推断真人胜率或调分。

2,000 局均在 512 步限制内结束。逐步核对 54 张实体牌守恒，亮底后的展示副本不再计入。非法请求不改变可观察状态。终局恰有一席出完，胜方唯一，两名农民共同输赢，三席净变化之和为零，个人上限和终局不可重复结算均通过。

### 第三组回归

```sh
./scripts/gradle17 --offline :engine:test --tests '*BiddingTest' --tests '*SettlementTest' --tests '*RandomRoundTest'
./scripts/gradle17 --offline :engine:test --tests '*doudizhu.round.*'
./scripts/gradle17 --offline :engine:test --tests '*doudizhu.*'
./scripts/gradle17 --offline clean build --rerun-tasks
python3 -B scripts/assets/verify_jar.py
```

新增 21 项，斗地主引擎累计 51 项。干净构建通过，引擎 289 项、根工程 499 项，共 788 项，失败、错误、跳过均为 0。编译仍有弃用 API 提示。JAR 校验通过，430 个类、133 份资源、150 对中英文键。

**验收结果**　8.3.1～8.3.4 自动通过，父项 8.3 保持未勾选。未启动 MC 或进行三人试玩。下一步从[第四组 8.3.5](plan.md#第四组-三人联机可玩)补 TableC 测试入口，再接入服务端会话、存档、按接收者同步和基础界面。届时验证实际收包隐私与断线恢复，完成后安排首次三人试玩。

## 第四组 三人联机可玩

2026-12-25 · 第二、三组共 29 个文件经缺陷审查、788 项回归、JAR 与文档核验后，以 `283df5f` 推送至 `feature/doudizhu`。第四组基于该提交在本地开发。六项自动通过，首次手动试玩已结束，反馈和修改见本组末尾。

### 接入范围与审查

- **8.3.5**　[本机三端入口](../../common/development.md#本机三人联机测试)沿用双人启动参数，加 `-Ptrio` 后允许第三客户端。新目录按角色隔离，自动化再分用例。实际核对 TableA、TableB、TableC 均为 `lang:zh_cn`，服务端限 `127.0.0.1:25566`，容量 3，关闭局域网公告。原双人目录、常驻试玩、正式服都未调整。
- **8.3.6**　[RoomViews](../../../src/main/java/dev/gameplat/common/world/room/RoomViews.java)按桌型分发开局，复核房主、准备序号和全部实际乘坐。[SeatSession](../../../src/main/java/dev/gameplat/common/game/SeatSession.java)让两款游戏共用归位、离席和时钟入口。[服务端校验](../../../src/main/java/dev/gameplat/common/game/doudizhu/sync/DoudizhuSync.java)从实际挂载或右键管理对象反查，检查当前维度、桌心、桌实例、局号、绑定及窗口。接替在挂载前后分别核验，不给斗地主增加旁观入口。
- **8.3.7**　[牌桌存储](../../../src/main/java/dev/gameplat/common/world/table/TableMatchStorage.java)从四色牌包移至牌桌包，继续使用同一处 `MatchSnapshot`。斗地主 [NBT v1](../../../src/main/java/dev/gameplat/common/game/doudizhu/persistence/DoudizhuNbt.java)按游戏和桌实例校验。恢复时重建叫抢资格、候选者、目标与可用动作，保留私牌、原底牌、部分加倍锁定、手数、倍数、原席绑定、历史操作者和剩余毫秒，重新签发窗口。坏档及未知版本保留原文并禁止覆盖。清空与拆桌删除当前局，卸载保留。四色牌存档格式未改。
- **8.3.8**　新增两端均须支持的 `doudizhu` v1 通道。房间 v6 和四色牌 v15 格式不变，未安装新通道的旧端不能与本版混连。[真实编解码测试](../../../src/test/java/dev/gameplat/common/game/doudizhu/sync/DoudizhuNetworkTest.java)分别核对公开桌面和个人包字节。暗底不发送，队友只能看到本人手牌，提前加倍与不加倍的公开状态相同，过牌不发原因。局外人只有附近公开桌面，接替或管理确认不附私牌。第四身份、接替前后、旧窗口与跨桌请求由自动化测试覆盖，未在本机安装 FTB Teams 做真队伍实测。
- **8.3.9**　[临时界面与桌面](assets.md#第四组基础桌面与界面)支持查看三席、底牌、跟牌目标、本人手牌和时限，逐张点选、重选、出牌及不要。等待时右键桌子管理。结算显示本局三席得分，返回原桌重新准备。正式美术与拖选留到第五组，完整动效及永久战绩留到第六组。

### 8.3.10 独立服与三个客户端

在 Mac 使用项目 JDK 17 和 Forge 47.4.28，按[三端自动回归](../../common/development.md#三端自动回归)运行 `smoke1`。以下是服务端命令，三个独立客户端分别把末尾替换成 `-Ppair=a runClient`、`-Ppair=b runClient`、`-Ppair=c runClient`。重跑整套使用新用例名。

```sh
./scripts/gradle17 --offline --max-workers=2 '-Dorg.gradle.jvmargs=-Xmx768m -XX:ActiveProcessorCount=2 -Dfile.encoding=UTF-8' -Ptrio -PtrioTest=smoke1 -Ppair=server runServer
```

1. 服务端日志出现 `FIXTURE_READY`，桌心 (8,100,8)。TableA 在椅位 3 任房主，另两人入座准备，3/3 开始。客户端走真实网络上行叫抢、秘密加倍、出牌与过牌。首局 `a8df868c` 三端结算一致，逻辑席 0、1、2 分别为 −2、+4、−2。
2. 返回原桌重新准备并开第二局 `e661e730`。TableC 单独断开再连回，席位与手牌相同。三人离开后 `RESTART_READY`，控制台输入 `stop`，等待所有维度保存并退出。
3. 同一命令重启，`RESTORED_PAUSED` 与原检查点一致，仍为叫牌阶段，剩余 9,300 毫秒、已出 0 张。三人归位自动恢复，三份各 17 张手牌与停服前逐张相同。服务端记录 `PASS`，三端均记录 `RESUMED`、`EXIT` 并正常退出，再次 `stop` 停服。两次服务端与三次客户端进程退出码均为 0。

自动化只在带标记的隔离世界中执行。首次联调后归并客户端包至既有 `common.client.doudizhu`，收紧坏档检查，重新编译三端驱动并做全量回归。手动入口去掉 `-PtrioTest`，使用另一份新超平坦世界，桌心 (8,−60,8)，四把椅子。首次启动已确认 3/3 在线，未代替玩家作选择。

### 第四组回归

```sh
./scripts/gradle17 --offline :engine:test --tests '*doudizhu.*'
./scripts/gradle17 --offline :test --tests '*doudizhu.*' --tests '*Doudizhu*' --tests '*ColorCardsPersistenceTest' --tests '*ColorCardsNetworkTest' --tests '*TabletopSyncTest' --tests '*Legacy*' --tests '*ChairInteractionTest' --tests '*RoomPanelTest'
./scripts/gradle17 --offline clean build --rerun-tasks
python3 -B scripts/assets/verify_jar.py
```

- 初次读档测试两个种子未走到自动过牌。加入种子 2 后通过全部 15 个阶段，另从四种随机策略各取前 32 局逐步检查恢复结果。审查发现伪造炸弹数可能在末手触发结算异常，已在读档时按席校验，并补充卡牌归属、跟牌目标和可见出牌顺序的反例。
- 斗地主引擎 55 项，根工程专项 69 项。干净构建共 816 项通过，其中引擎 293 项、根工程 523 项，失败、错误、跳过均为 0。仍有弃用 API 提示。JAR 校验通过，468 个类、133 份资源、213 对中英文键，无联调辅助类。
- **首次试玩范围**　三个窗口各自入座、准备、叫抢、逐张点选、跟牌和过牌，再结算并重开。记录点击是否顺手、手牌与目标是否清楚、轮到本人时计时和鼠标是否正常、重连能否继续。自动驱动直接使用客户端收发接口，未验证真人点击和视觉体验。人工反馈与[第五组 8.3.11](plan.md#第五组-正式交互与美术)分开记录。

### 首次试玩与推送前复查

- 玩家已结束试玩，反馈自己出牌的时间太短。三个客户端正常退出，独立服用 `stop` 保存所有维度后退出，25566 已释放。没有逐项确认其他体验。
- 首次领出 30 → 45 秒、重新领出 20 → 30 秒、跟牌 15 → 25 秒。叫抢、加倍、无解过牌和展示时长不变。服务端决策、存档校验、客户端进度条统一使用 Phase.decisionSeconds。保留旧局的剩余时间，下一次决策才使用新时限。
- 初次专项测试发现跟牌入口仍固定为 15 秒，改用同一时限后增加旧时限读档和最后一毫秒边界回归。按上方命令运行引擎和根工程斗地主专项 56 + 31 项通过。干净构建 294 + 523 = 817 项全部通过。JAR 校验结果同上，文档链接与 JDK 17 下的 `python3 -B scripts/lan/test_sync.py` 通过。
- 推送前复查第四组引擎、存档、权限和收包、客户端、三端驱动、回归测试与文档。调整后的实际操作时长随第二次试玩复验。

## 第五组 正式交互与美术

基线 `2babe57`。第四组和首次试玩的计时调整已推送到 `origin/feature/doudizhu`。第五组只在本地开发，资源、三维桌面和拖选并行，主 Agent 负责输入接线、身份计分、界面及组末回归。

### 第五组实现与审查

- **8.3.11**　[麦田丰收资源与制作方法](assets.md#第五组-麦田丰收资源)覆盖 54 张牌面、两种非公开面、身份图标和桌子材质。按两端角标、中心花色数量、人物差异、透明度和模型多向引用核对。旧临时材质断言和双排布局断言最初失败，已替换为正式资源路径、重叠和四向边界检查。
- **8.3.12**　[桌面](../../../src/main/java/dev/gameplat/common/client/doudizhu/PokerTabletop.java)仅保存公开状态，按维度和桌心索引。三席独立布局，隐藏自己的世界手牌，其他席最多 10 张扇形牌背、实际余牌数和固定隐藏面。20 张组合保留单排，底牌持续显示。换局、卸载、退出清理。复查补测同一席再次自动过牌，仅在新目标和公开行动顺序已确定该席过牌时补短提示。
- **8.3.13**　[输入测试](../../../src/test/java/dev/gameplat/common/client/doudizhu/MatchInputTest.java)覆盖左右拖选和取消、回拖、跨起点、顺子与连对唯一解、多个解、拆炸保护及预选。等待期间无发包，按键松开保留预选。目标变化和转入本人回合重新校验，取消跨目标拖动，其他人离线导致窗口刷新时保留未变的本人决策。两款游戏共用[查看键与回正](../../../src/main/java/dev/gameplat/common/client/input)，斗地主指向桌心，四色牌仍指向弃牌堆顶面。
- **8.3.14**　[三人圆环](../../../src/main/java/dev/gameplat/common/client/doudizhu/SeatRing.java)从本人逆时针跳过空椅，区分行动、余一张和余两张、秘密加倍已选和身份。加倍揭晓才出现个人分值，地主悬停本人头像可看两份明细。按份复用规则层封顶公式。接替确认只显示公开身份与已公开的幅度。结算含三席、胜方绶带、净变化、叫抢、普通炸弹、王炸及春天类型。斗地主个人包改为 v2，双方须一起升级。公开桌面、存档、房间和四色牌协议不变。

### 第五组三端验证

按[隔离启动方法](../../common/development.md#本机三人联机测试)先启动独立服，依次启动 a、b、c。四条命令追加同名 `-PtrioTest=smoke2`，见 RESTART_READY 输入 `stop`，随后用同一命令重启服务端。所有实例仅连回环地址。手动试玩存档未参与。

- `smoke2` 三端简中，GUI 缩放分别为 2、3、自动。TableA 主动重载并找到 54 张牌面。检查了 20 张地主手牌、17 张农民手牌、跟牌对子、桌面扇形、底牌、圆环和春天结算的实机截图。首局 TableA +4，TableB、TableC 各 −2。原桌重开，TableC 断开再归位，全员离开暂停，重启后恢复到同一局，三人手牌逐张一致。服务端 PASS，进程均正常退出。

- `smoke3` 在共用输入接线、过牌提示修正后复跑。TableC 在 427×240 GUI 中领出 20 张手牌，向界面注入左键按下、拖过、回拖和释放。截图可见两张 10 抬高、金边和可用的「出牌」按钮，随后驱动独立提交一张牌。可见松开未自动提交。离线服的原版聊天验证通知短暂挡住上方部分底牌，未关闭原版通知。首局 TableA、TableB 各 −2，TableC +4。原桌重开、C 重连、全离暂停、`stop` 保存和重启后三人恢复通过。三个客户端和重启前后的独立服退出码均为 0，25566 已释放。

### 第五组回归

```sh
(cd scripts/assets && python3 -B -m doudizhu.generate --check)
./scripts/gradle17 --offline :test --tests '*TableAimTest' --tests '*TableRecenterTest' --tests '*doudizhu.*' --tests '*Doudizhu*' --tests '*CardKey*' --tests '*CardWorld*' --tests '*CardInputMode*' --tests '*CardPressGuard*' --tests '*CardShortcut*' --tests '*Tabletop*' --tests '*Spectat*' --tests '*Watch*' :engine:test --tests '*SettlementTest'
./scripts/gradle17 --offline clean build --rerun-tasks
python3 -B scripts/assets/verify_jar.py
python3 -B scripts/lan/test_sync.py
```

- 专项 162 + 9 项通过，包含四色牌输入、按键冲突、旁观、桌面与回正。干净回归共 846 项通过，引擎 294、根工程 552，失败、错误和跳过均为 0。现有弃用提示仍在。JAR 478 个类、194 份资源、222 对中英文键，未包含联调驱动。61 份 PNG 与生成脚本逐字节一致。JDK 17 下 Windows 试玩副本临时同步、文档链接和差异检查通过，未发布候选 JAR。
- 复审覆盖第五组已跟踪差异和新增脚本、贴图、界面与测试。8.3.11～8.3.14 自动通过，正式资源和三席布局满足 8.1。8.3、8.4 和阶段 8 仍未验收。
- **第二次试玩检查范围**　实机确认 45／30／25 秒、按住左 Alt 预选及松开、目标切换、回拖、长飞机辨识、地主悬停明细、拆炸提醒、聊天和背包、分层 Esc、右键环顾与 R 回正、局外人经过和右键。自动化没有操作系统级按键，未代替真人验收。第六组从 [8.3.15](plan.md#第六组-表现战绩与交付) 开始。

### 第五组数字牌简化与第二次试玩

- 按玩家反馈调整 8-F.2。2～10 中央改为一个 20×20 的花色，沿用角标的原色。A 继续使用 24×24 的单一花色。手牌、目标与桌面共用更新后的牌面，手牌间距、命中、计时和对局规则不变。
- 运行 `(cd scripts/assets && python3 -B -m doudizhu.generate --preview && python3 -B -m doudizhu.generate --check)`。61 张贴图均可复现。对比生成前后 SHA-256，仅四种花色的 2～10 共 36 张内容改变。核对整副牌预览及客户端构建资源目录，两端角标保留。
- 运行 `./scripts/gradle17 --offline :test --tests '*DoudizhuCardResourcesTest' --tests '*PokerFaceTest' --tests '*PokerSurfacesTest' --tests '*DoudizhuRendererTest' --tests '*DoudizhuClientTest' --tests '*MatchInputTest'`，6 类 31 项全部通过。覆盖 54 张双向角标、40 张单花色的形状、墨色和留白、人物与双王、牌面回退、世界渲染和手牌输入。此次只做专项回归，前述 846 项为调整前的记录。
- 第二次手动试玩按[本机三人入口](../../common/development.md#本机三人联机测试)在原世界依次启动 server、a、b、c，未启用自动驱动。服务端仅监听 `127.0.0.1:25566`。三个客户端均为简体中文，16:01 执行 `list` 确认 TableA、TableB、TableC 在线 3/3。
- 玩家结束试玩并反馈非本人轮次的手牌底部被裁。16:02 三端正常退出，16:03 服务端执行 `stop` 并记录 `All dimensions are saved`，原四个进程与 25566 监听均已退出。已进行两次试玩，仅记录实际反馈。

### 第五组等待手牌修复

- **8.3.13**　先用[布局测试](../../../src/test/java/dev/gameplat/common/client/doudizhu/DoudizhuClientTest.java)复现。320×240 界面上牌底位于 236，原绘制在 216 截止，缺 20 个 GUI 单位。取消裁剪，按[显示规格](assets.md#第五组显示规格)缩放整张牌并重新计算重叠间距。保留主动回合和按住查看键的展开尺寸、选牌及拖选命中。两种尺寸下选中金条都移到牌下。
- `./scripts/gradle17 --offline :test --tests '*doudizhu.*' --tests '*Doudizhu*' --tests '*CardInputMode*' --tests '*CardWorldInput*'` 通过 80 项。覆盖 5 种宽度、4 种高度，1、2、17、20 张牌，快捷栏与多行状态栏留空、预选、完整牌高和展开命中。用实际牌图和布局做离线排版检查，核对小窗口的预选金条、底边和末张右下角标。
- `./scripts/gradle17 --offline clean build --rerun-tasks` 通过 849 项，根工程 555、引擎 294，失败、错误和跳过均为 0。仍有既存弃用提示。`python3 -B scripts/assets/verify_jar.py` 通过，478 个类、194 份资源、222 对中英文键。
- **待实机复验**　按要求保持三端与测试服关闭。下次观察等待时 17／20 张牌的底边、按住左 Alt 预选再松开、切回本人回合及生存状态栏避让。时限手感与其他未反馈项保留待验。

### 第五组推送前审查

- 对照远端基线 `2babe57`，核对公开与本人快照、v2 编解码、分值封顶、手牌预选与释放、四色牌共用输入、贴图生成、三端驱动、测试和文档。
- 跟 34567 时拖过 345678 会把玩家选中的 3 删掉。先用 `MatchInputTest.assistDropsOnlyDuplicatesNeverAnExtraRankOrJoker` 复现，再限制为只略去重复点数的多余牌，保留异点、大小王和原有手选。另测连对、拆炸和多解。
- `./scripts/gradle17 --offline :test --tests '*MatchInputTest' --tests '*DoudizhuClientTest' --tests '*CardWorldInput*' --tests '*CardShortcut*' --tests '*TableRecenter*' --tests '*TableAim*'` 通过 27 项。随后 `./scripts/gradle17 --offline clean build --rerun-tasks` 通过 850 项，根工程 556、引擎 294，无失败、错误或跳过。贴图脚本 `--check` 核对 61 张，`python3 -B scripts/assets/verify_jar.py` 通过。待在第六组人工试玩复验手牌与时限。
