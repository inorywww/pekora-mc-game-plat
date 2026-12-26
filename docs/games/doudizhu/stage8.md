# 阶段 8 斗地主验收记录

[进度表](../../../PROGRESS.md) · [当前任务](../../../TASKS.md) · [六组计划](plan.md#开发与验收) · [玩法](rules.md)

**阶段 8 已通过**　2026-12-26 [玩家最终验收](#玩家最终验收)完成。下文各次试玩的结论和待测项保留当时状态。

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

## 第六组 表现战绩与交付

以第五组推送后的 `4952d77` 为基线。开发环境为 Apple Silicon Mac、Java 17、Minecraft Java 1.20.1、Forge 47.4.28。以下为本地开发验证，人工试玩和阶段 7 另记。

### 动效、声音和独立战绩

- 8.3.15　[桌面和手牌动画](assets.md#8-f4-动画与特效)按公开桌面的变化播放。洗发牌由服务端标出新一轮，叫抢、亮底、加倍、出牌、过牌、收牌与组合特效使用原过渡时间。末手和春天共用结算前的 1.5 秒。重复快照保留原起点，暂停和恢复不补播。斗地主协议 v3 需要两端同时更新，四色牌 v15、房间 v6 与对局快照结构不变。
- 8.3.16　[音效](assets.md#8-f5-音效)复用七种，新增四段。按批发牌，组合音替代普通落牌，末炸和春天分两拍。专项覆盖重复通知、跳帧、静音、缺音、断线、切桌及倒计时提醒。
- 8.3.17　[独立战绩和净积分榜](scoring.md#接替结算与排名)在末手锁定胜负时记录当前操作者，手动、超时及重新加载复用同一局 ID。测试覆盖离线与接替归属、未完成清空、损坏账本保留、待补记录重试、负分、同分胜率、并列、前十以外的个人分数及切桌后的迟到回包。两款游戏共用文件写入逻辑，账本与统计口径独立。
- `./scripts/gradle17 --offline :test --tests '*doudizhu.*' --tests '*Doudizhu*' --tests '*Leaderboard*' --tests '*RoomPanel*' --tests '*ColorCardsStats*' --tests '*Accounting*' :engine:test --tests '*doudizhu.stats.*' --tests '*colorcards.stats.*'` 最终通过 128 项，根工程 116、引擎 12。

### 双桌三端自动联调

按[本机三人联机测试](../../common/development.md#本机三人联机测试)启动独立服和三个简中客户端。每轮用新目录，暂停重启沿用原目录。第二张实体桌用自动化补足 ColorD、ColorE 两个逻辑席，使用四色牌真实房间、出牌校验和结算。三人均在斗地主桌，未验证五名真人同时入座。

- `-PtrioTest=harvest1` 初次验证时，TableB 距第二桌中心恰好 8 格，处在公开同步范围之外，双桌可见断言失败。把测试桌间距从 6 格调到 5 格，保留产品的距离判定。
- `-PtrioTest=harvest2` 地主胜，斗地主局 `1b99a285-537e-4eaa-8082-63b674f5bdc6`，TableB +4，TableA 和 TableC 各 −2，并列第二。四色牌局 `6270244b-953f-41c0-b83c-d26645653e37`，14 手，ColorE 胜。重开局 `c98bee7c-4e9f-4093-8381-0f62fd1c1a97` 在叫地主剩余 9100 毫秒时保存。
- `-PtrioTest=harvest3 -PtrioFarmers` 农民反春天，斗地主局 `a65f7dcb-2d44-4b9d-aa87-de7ca2401c53`，TableA 和 TableB 各 +2，并列第一，TableC −4 排第三。四色牌局 `7a3d08f9-c023-4b05-9140-6c286e602e29`，14 手，ColorE 胜。重开局 `d1186955-84a7-47d5-85a7-7053f5b69857` 在叫地主剩余 8950 毫秒时保存。
- 两轮都确认三端同时收到两桌公开状态、本人 17 张手牌、结算后两榜分别 3 人和 2 人。主动重送斗地主结算后场次仍为 1。原桌重开，C 单独断线归位，三人全下线暂停，`stop` 保存后重启。两榜快照相同，三人恢复原席与手牌。日志在 `run/trio/<角色>/automation-<用例>/logs/`，重启前后的对照在服务端用例目录的 `rankings`、`checkpoint`。
- 看 `harvest3` 的 TableC `screenshots/FINISH.png` 时发现反春天动画仍显示 ×1，结算时才改成 ×2。用 `DoudizhuNetworkTest.springMultiplierIsPublicDuringFinishButPointsWaitForSettlement` 复现，预期 2，实际 1。改为末手锁定胜负后立即采用结算公共倍数，保留个人明细延后发送的限制。三端驱动也加入了末手倍数和隐私断言。

**修复后复测**　用两套全新世界分别运行。以下两轮都在 TableC 的 `screenshots/FINISH.png` 中核对到公共倍数 ×2。三端均查到两款游戏的独立榜单。每轮四色牌均为 14 手、ColorE 胜，重送斗地主结算没有增记。重启后服务端均报 `BOTH_RESTORED` 和 `PASS`，三端均报 `RESUMED`、17 张原手牌和 `EXIT`，每轮三客户端和两次服务端进程均正常退出。

| 复测参数 | 斗地主局 ID | 胜方与排名 | 重开后暂停的局 ID | 叫地主剩余 |
| --- | --- | --- | --- | ---: |
| `-PtrioTest=harvest4` | `271a3745-b8c9-4fd9-bf5a-fea66dbc2b84` | 地主春天，C +4，A、B 各 −2 并列第二 | `cc7c3911-5e5c-4650-abdf-9b56d29d38b3` | 9150 ms |
| `-PtrioTest=harvest5 -PtrioFarmers` | `a83ea700-d313-41a0-90ef-801f9e813d73` | 农民反春天，A、C 各 +2 并列第一，B −4 排第三 | `c5128777-47e8-4f14-9815-d727a05e4737` | 9250 ms |

检查了等待时 17 张牌的完整底边和末张右下角标。原版加入游戏聊天、未验证聊天提示可能短暂遮住部分界面，保留原版行为。桌面截图只验证所拍帧，实际操作、动画节奏及音量由第三次试玩确认。

### 第六组构建与人工验收

- 2026-12-25，Temurin 17.0.21.1、Forge 47.4.28。执行 `./scripts/gradle17 --offline clean build --rerun-tasks`，889 项通过，根工程 590、引擎 299，失败、错误和跳过均为 0。含四色牌旧存档、房间、出牌、旁观、接替、续局、排行榜和原桌重开相关回归。编译仍有既存弃用提示。
- 在 `scripts/assets` 运行 `python3 -B -m doudizhu.generate --check` 核对 61 张图。在项目根目录用素材制作环境运行 `python3 -B scripts/assets/sounds/export.py --game doudizhu --check` 和不带 `--game doudizhu` 的同一命令，四段新音效及十段原音效通过解码、规格和电平检查。临时目录同步使用 `PATH="$(/usr/libexec/java_home -v 17)/bin:$PATH" python3 -B scripts/lan/test_sync.py`。仅指定 JAVA_HOME 时脚本从 PATH 调用了系统 JDK 21，已在单条命令中改用 JDK 17 验证，未修改全局配置。
- `python3 -B scripts/assets/verify_jar.py` 和 `shasum -a 256 build/libs/*.jar` 核对唯一模组包 `build/libs/pekora_game_plat-0.1.0-SNAPSHOT.jar`。1,512,455 字节，502 个类、198 份资源、230 对中英文键。逐项核对 54 张牌面、牌背和隐藏面均为 64×96，两个游戏的战绩、网络、音频资源齐全，无联调驱动。复查新增和已跟踪的源码、资源、测试、文档及链接，执行 `git diff HEAD --check`。
- **SHA-256**　`070ef6dd64fd1a97508095111db624a2feac5bb81afffa3a14488daaff9802ff`。另存同散列本地副本 `.local/trio-six/pekora_game_plat-0.1.0-SNAPSHOT-070ef6dd64fd.jar`，未发布或同步到共享目录。
- **8.4.2 待人工验收**　构建时保留候选包，后续开发版试玩见[第三次双机试玩](#第三次双机试玩)。联调运行同版开发类，未在独立安装的候选 JAR、Windows、整合包或面板服上验证。验收要求在同一候选完成地主和农民各胜一局，分别对照结算、个人总分与排名，重启后确认每人场次只增加两次。复验动作时限、等待牌底边与预选、动效节奏和音量。未开始阶段 7 实服验收。

### 第六组推送前审查

- 以远端 `feature/doudizhu` 的 `4952d77` 为基线，复核动效起止和音效去重、公开与个人通道、战绩归属与落盘、两款游戏的榜单切换、四色牌共用读写逻辑、资源、测试及文档。
- [双桌驱动](../../../src/pair/trioTest/java/dev/gameplat/devpair/trio/ParallelTables.java)原本会在重送结算后才查榜，可能用重送补上首次漏记。现在先查三人的实际榜单，按当前席位与单局结果分别核对净分、场次和胜负，确认四色牌 D 负、E 胜。记录 `INITIAL_SCORED` 后重送，要求两榜与重送前完全一致。重启时再对照同一份记录。此次修复仅涉及联调驱动和文档。
- 按[三端联调流程](../../common/development.md#本机三人联机测试)复测。`-PtrioTest=harvest6` 地主春天，B +4、A 和 C 各 −2。`-PtrioTest=harvest7 -PtrioFarmers` 农民反春天，B 和 C 各 +2、A −4。两轮均确认首次入账、重送不增记、三端查榜、原桌重开、全员下线和重启恢复。另直接读取两个测试世界保存的战绩 NBT，逐项核对两款游戏的局 ID、操作者、胜负及积分，均只记入已结束的一局。三客户端和测试服均已退出。
- 再次执行 `./scripts/gradle17 --offline clean build --rerun-tasks`，根工程 590 项、引擎 299 项均通过，无失败、错误或跳过。上方贴图、音效、JAR 校验通过。重新构建的 JAR 与保留候选 `070ef6dd64fd` 逐字节一致。8.4.2 的人工试玩仍待安排。

### 第三次双机试玩

2026-12-25 · `feature/doudizhu` 的 `95d490b` 开发版，Minecraft 1.20.1、Forge 47.4.28、Java 17。Mac 运行独立服与 TableA，Windows 操作 TableB、TableC，开发副本标识 `583274a0c858df12222434190369093b2063ae955f25c1f0de7857055783b6dd`。本轮用开发环境联机，未单独安装候选 JAR，未改面板服。

- 保留原桌 (8,−60,8) 的存局，使用 (8,−60,16) 新桌。TableA 的临时助手每次约等 3 秒才行动，仅用于代打，不属于游戏时限或正式 AI。
- TableA 日志 17:12:35 三人开局，17:17:14 记录结算 `52f9e058-2001-4c10-8db4-3127d2600a9d`，席位 0、1、2 分别 +8、+16、−24。17:18:51 再次三人开局，未见第二笔结算。Mac 已结束本轮客户端与配对，独立服 17:24:38 记录全部维度保存。
- [八项试玩反馈](feedback.md)已确认，优先解决本人回合难以离座。第三次试玩已进行，8.4.2 保持待验收。尚需在优化后的同一候选验证两方各胜、榜单及重启核账，并复测手牌、输入、节奏和音量。此前自动联调结果单独保留。

## 8-R 第一组 输入与离座

2026-12-25 · `feature/doudizhu`，从 `95d490b` 和未提交的优化计划开始。[第一组](feedback.md#第一组-输入与离座) 3/3 自动验证通过。原计划仍是 24/25，未复验 8.4.2。

- **G1.1**　[DecisionFold](../../../src/main/java/dev/gameplat/common/client/input/DecisionFold.java) 仅在客户端记录当前桌、局、席位与决策。四色牌按本人和公开计时窗口识别。斗地主使用阶段、当前目标和恢复状态，离开决策即清理。倒计时同步、他人状态变化、私人令牌轮换不解除收起。
- **G1.2**　接入两款游戏的分层 Esc、缩小手牌、计时和恢复提示。保留四色牌选色、反制和秘密加倍的原有时间与超时处理。斗地主补充了拖选回退、长按 Esc 防重复、失焦恢复点击保护和等待时查看键管理。按住查看键不改变各阶段的出牌权限。
- **G1.3**　沿用现有打开标记与服务端授权。斗地主局中在座者右键本桌只恢复收起的操作，原参与者可主动归位，同一刻内返回也发恢复标记。局外人普通右键不弹窗，主动潜行交互才请求权限。准备房间、四色牌旁观、协议和存档格式不变。
- **验证**　`./scripts/gradle17 --offline :test --tests '*DecisionFoldTest'` 通过 3 项。接入期间修正遗漏导入与测试常量重名，随后使用 `:test --tests` 筛选输入、席位、房间和权限等 17 个类，92 项通过。首次全量 901 项通过。复查补充同一刻归位处理，独立拆出 [DoudizhuFoldTest](../../../src/test/java/dev/gameplat/common/client/doudizhu/DoudizhuFoldTest.java)，新增连续跟牌目标变化测试后重跑 `./scripts/gradle17 --offline build --rerun-tasks`。最终根工程 603、引擎 299，合计 902 项通过，失败、错误、跳过均为 0。编译仍有既存弃用提示。`python3 -B scripts/assets/verify_jar.py` 核对 510 个类、198 份资源、231 对中英文键。
- **待验证**　未启动客户端、独立服或整合包，未发布。潜行改键与实际下座、同刻归位、窗口焦点、长按按键、手牌与提示位置、真实队伍授权待[集中复验](feedback.md#集中复验)。下一组处理时限与亮底。

## 8-R 第二组 时限与亮底

2026-12-25 · [第二组](feedback.md#第二组-时限与亮底) 3/3 自动验证通过。专项累计 2/4 组、6/12 项。原 8.4.2 仍待集中复验。

- **G2.1**　[Phase](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/round/Phase.java) 统一六项决策时限，[RoundTiming](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/round/RoundTiming.java) 统一展示时长。按[计时对照](feedback.md#斗地主计时对照)核对到期前 1 毫秒、超时动作、强制地主、连续自动过牌、王炸和末手。四色牌时限未改。
- **G2.2**　[快照边界测试](../../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/round/RoundTimerTest.java)使用旧上限、新上限、剩 1 毫秒及非法值恢复。另用合成的旧时长 NBT 验证亮底中读档暂停、三人归位后按剩余时间继续。进度条按新上限换算，最后 5 秒提示只响一次。协议与存档格式不变。
- **G2.3**　[亮底时序](assets.md#8-f4-动画与特效)覆盖四个桌子朝向和四个地主椅位。地主从 17 张一次显示为 20 张，顶部不留底牌。重复同步不重播，动画结束后迟到的同阶段包不让底牌闪回。亮底中重连按当前阶段静态显示，下一阶段不补播。核对实际编码的个人包，暗底未提前发送，其他席位原手牌未泄露。加倍和首次领出分别获得完整 16 秒、60 秒。
- **验证**　`./scripts/gradle17 --offline` 先跑叫抢、出牌、随机整局 15 项，再分别执行 `:engine:test --tests '*doudizhu*'` 和 `:test --tests '*doudizhu*'`，引擎 65 项、根工程 103 项通过，补亮底网络边界测试后根工程 104 项通过。随机模拟覆盖四种策略各 500 局，校验 54 张守恒、恢复与结算。`./scripts/gradle17 --offline build --rerun-tasks` 通过，根工程 609、引擎 301，合计 910 项，失败、错误、跳过均为 0。编译保留既有弃用提示。`python3 -B scripts/assets/verify_jar.py` 核对 513 个类、198 份资源、231 对中英文键。
- **待验证**　未启动游戏或更新试玩实例。实际翻牌可读性、飞入方向、手牌高亮、音画节奏与联机延迟待[第四组后集中复验](feedback.md#集中复验)。下一组处理房间与圆环。

## 8-R 第三组 房间与圆环

2026-12-25 · [第三组](feedback.md#第三组-房间与圆环) 3/3 自动验证通过，专项累计 3/4 组、9/12 项。原阶段 8 保持 24/25，8.4.2 待集中复验。

- **G3.1**　[RoomRows](../../../src/main/java/dev/gameplat/common/client/room/RoomRows.java) 从房主起逆时针列出三行，区分空位和缺椅。验证四种三席组合、三个房主位置、两种摆椅数量，含 0、1、3 且 3 为房主。覆盖转房主、换座、人数、六种窗口的榜单和按钮边界，四色牌保持四行。物理椅号和房间包不变。
- **G3.2**　[共用圆环](../../../src/main/java/dev/gameplat/common/client/ring)提供布局和基础绘制。[SeatRingTest](../../../src/test/java/dev/gameplat/common/client/doudizhu/SeatRingTest.java) 核对各视角座次、头像悬停、逆时针箭头、归位、多人同时操作、加倍锁定、地主分份、封顶、余一与余二提醒、缺皮肤回退。保留四色牌原有顺逆切换、报单和预告。
- **G3.3**　撤下桌面常驻席位条，叫抢气泡不再重复当前叫抢倍数。验证各事件出现、过期、重连与刷新，秘密加倍不提前发分值，对手牌背与本人隐藏规则不变。未改原版名牌渲染、服务端、网络协议或存档。
- **验证**　使用 `./scripts/gradle17 --offline :test` 按类筛选，房间、缩放、头像、圆环和资源共 94 项通过，加入积分榜、分值与视图等后 126 项通过，桌面动效与网络等 42 项通过。三轮有重叠。统一计时颜色与补充悬停信息后，`./scripts/gradle17 --offline build --rerun-tasks` 根工程 619、引擎 301，共 920 项通过，失败、错误、跳过均为 0。保留既有弃用提示。`python3 -B scripts/assets/verify_jar.py` 核对 519 个类、198 份资源和 230 对中英文键。删除不再使用的 `room.swap_only` 文案。
- **待验证**　未启动游戏或同步试玩副本。原版名牌、头像、动效、长名称、悬停明细及整合包 HUD 遮挡按[集中复验](feedback.md#集中复验)实测。下一组处理中央出牌与重复跟牌提示。

## 8-R 第四组 中央出牌与整体验证

2026-12-25 · [第四组](feedback.md#第四组-中央出牌与整体验证) 3/3 自动验证通过，专项 4/4 组、12/12 项。原 8.4.2 待集中试玩。

- **G4.1**　`./scripts/gradle17 --offline :test --tests '*doudizhu*'` 根工程 114 项通过。只从公开快照恢复最后有效牌组，验证过牌保留、两过清场、王炸、末手、重连和原桌重开。覆盖 4 个朝向 × 4 个观察方向 × 4 个出牌椅位、1～20 张的桌心间距、长顺子、连对、飞机和春天等动效。未判定实机可读性。
- **G4.2**　再次执行 `./scripts/gradle17 --offline :test --tests '*doudizhu*'`，根工程 115 项通过。移除目标小牌、牌型文字和对应的 15 对文案。按钮和手牌共用布局，验证 320×240 至 1920×1080、左 Alt 预选、回拖、合法跟牌、空选、牌型无效和压不住目标的提示。保留协议目标、对手隐藏面和公开桌面权限。
- **G4.3 双桌**　Mac 本机按[三客户端步骤](../../common/development.md#本机三人联机测试)，`./scripts/gradle17 --offline -Ptrio -PtrioTest=opt8r1` 分别加 `-Ppair=server runServer` 及 `-Ppair=a`、`b`、`c` 对应的 `runClient`。独立服仅监听回环，3 个中文客户端同桌，四色牌另用两个自动化逻辑席。地主 TableC 春天，按 TableA、TableB、TableC 排列为 −2、−2、+4。验证两桌公开视图、各自榜单、重复结算、原桌重开与 TableC 掉线重连。全员离线后 `stop` 保存，同参数重启，`CALL` 余 17 149 毫秒，三人归位各 17 张，榜单不变。服端和三端正常退出。
- 第二轮改为 `-PtrioTest=opt8r2 -PtrioFarmers`。农民反春天，按相同顺序为 +2、−4、+2。两轮都先验证首笔入账，再重送同一份斗地主结算，两份榜单不变。每轮四色牌 14 手，ColorE 胜，三端查询各有斗地主 3 人、四色牌 2 人。第二轮重开后同样断线、归位、全员离线，重启前后 `CALL` 余 17 098 毫秒，榜单及手牌还原。两个独立世界各验证一次入账，真人连续两局的累计积分仍待核对。
- 两轮均在 `run/trio/<角色>/automation-<用例>/logs/` 核实 `BOTH_RESTORED`、`PASS`、三端 `RESUMED` 和 `EXIT`，进程均正常退出，25566 已释放。抽查首轮 TableC 的 `LEAD.png` 中 20 张手牌和回拖后抬起的两张牌，第二轮 TableC 的 `FOLLOW.png` 只在桌心显示目标，按钮上方无重复提示。低视角的点数及长牌组辨认、实际点击和声音留给集中试玩。

### 8-R 候选与复验边界

- **干净构建**　Mac arm64、Minecraft 1.20.1、Forge 47.4.28、Temurin 17.0.21.1。两轮联机使用开发工程和测试驱动。补充 12 张顺子与 20 张飞机带对在飞入和重连时的桌心一致性测试后，`./scripts/gradle17 --offline clean build --rerun-tasks` 通过。根工程 624、引擎 301，合计 925 项，失败、错误、跳过均为 0，保留已有的 API 弃用提示。
- **本地候选**　`python3 -B scripts/assets/verify_jar.py` 核对单一 `pekora_game_plat-0.1.0-SNAPSHOT.jar`，1,536,858 字节、519 个类、198 份资源、215 对中英文键。单独核对两款桌子模型、两套贴图及无 `devpair`、`automation` 或三端驱动。`shasum -a 256` 为 `bcfb2e030600f3caf42d8f8d483d7e5b52a10e1068eee2918fb88f4e3799020e`。按字节核实本地留档 `.local/trio-8r/pekora_game_plat-0.1.0-SNAPSHOT-bcfb2e030600.jar`。斗地主协议 v3、四色牌 v15、房间 v6 及存档格式保持不变。
- **待人工复验**　按[集中复验](feedback.md#集中复验)在 Mac 和 Windows 用同一候选重新验证。构建时只保留本地 JAR，后续独立实例见下方试玩记录。保留原试玩世界及旧候选。此前的开发环境自动化无法覆盖实际键鼠、双机延迟、整合包显示或同一榜单连续两局的累计结果。8.4.2 继续待验。

### 第四次双机试玩

2026-12-25 · 8.4.2 尚未通过。Mac 独立服、简中 TableA 和 `Candidates` 只读共享均核对为上方 `bcfb2e030600` 完整散列。使用 Minecraft 1.20.1、Forge 47.4.20、Java 17，未加载《剑与王国》。新世界放在 `run/trio/manual-8r-bcfb2e030600`，初始无战绩。斗地主桌 (8,−60,16)，四色牌桌 (16,−60,16)，每桌四椅。上次的开发世界和购买的面板服保持原样。

- 独立服限回环与三人白名单，关闭局域网广播。TableA 已在南椅 (8,−60,18) 入座，房间 1/3。独立的本机助手沿用上次的选牌逻辑，仅操作 TableA，决策约等 3 秒。正式 JAR 未加入该助手。
- 本机配对回环双连接均返回 1.20.1、容量 3。18:39:33（北京时间）开启 30 分钟配对入口，约 19:09:33 到期。TableB 和 TableC 均成功进服，Windows 端本地文件散列尚未在 Mac 独立核对。
- TableA 日志有三次开局请求和一次明确结算，18:50:29 局 `2eb33aa9-9bcb-4292-bf34-b60851cb9ac2` 的逻辑席位 0、1、2 分别 +16、−48、+32。18:52:46 两个 Windows 角色已离服，随后 TableA、配对入口和独立服均正常退出，18:53:47 记录全部维度保存。暂未完成双方各胜和两局累计重启核账。
- 本轮反馈为低视角看不清桌面牌，顶部需展示亮底和当前牌组，并移除「重选」。调整以[第四次试玩反馈](feedback.md#第四次试玩反馈)为准，不改变原 12 项计数。

### 第四次试玩反馈调整

- **顶部公开牌**　`./scripts/gradle17 --offline :test --tests '*doudizhu*'` 通过 120 项。新增 `TopCardsTest`，覆盖亮底至首次领出、首手替换、过牌与清场、王炸与末手、同阶段旧快照、重连和重开，以及两种齿轮显示下 320×240 到 1920×1080 的 1～20 张布局。牌桌渲染与顶部共用最后有效一手的判断，未改变计时或同步协议。
- **简化按钮**　同一命令通过 121 项。`DoudizhuScreen` 按实际动作数居中，删除重选按钮及中英文译文。`MatchInputTest` 和 `DoudizhuClientTest` 验证单按钮、双按钮、按键边界、点击和拖选取消。四色牌的重选保留。
- **干净构建**　`./scripts/gradle17 --offline clean build --rerun-tasks` 通过 930 项，根工程 629、引擎 301，失败、错误、跳过均为 0。`python3 -B scripts/assets/verify_jar.py` 检查通过。新 JAR 1,538,238 字节，519 个类、198 份资源、214 对中英文键。与上次候选逐条对比，仅斗地主客户端类及中英文译文有变化，后者仅删除斗地主重选键。牌局规则、服务端、协议和存档格式不变。
- **本地候选**　`.local/trio-8r/pekora_game_plat-0.1.0-SNAPSHOT-74fdeb790d61.jar` 已与构建结果逐字节核对，SHA-256 `74fdeb790d61876e1ea6b50973fc2043f8d5bcc7f9821b9f6d60b4bc4521f6ab`。未更新共享、未安装、未重启游戏。顶部可读性和操作手感仍待[集中复验](feedback.md#集中复验)，不计入 8.4.2 通过项。

### 第五次双机试玩

2026-12-25 · 8.4.2 待复验。为从亮底开始测试，保留原有未结束的存局，另建 `run/trio/manual-8r-74fdeb790d61`。执行 `python3 -B scripts/assets/verify_jar.py` 与 `python3 -B scripts/lan/candidate/publish.py`，Mac 独立服、TableA 和只读共享候选 SHA-256 均与上方留档一致。

- Mac 使用 1.20.1、Forge 47.4.20、Java 17、简体中文。超平坦配置仍记录上次已有的 `No key layers in MapLike[{}]`，新世界按平地生成并正常保存。两桌分别在 (8,−60,16) 和 (16,−60,16)，各有四椅。19:07:25 TableA 已入座斗地主桌南椅，1/3。独立助手每次决策约等 3 秒。
- 已核实回环监听、三人白名单和关闭公告。本机双路配对均返回 1.20.1、容量 3。北京时间 19:07:57 启动 30 分钟配对入口。Windows 双端版本、实际进服和顶部牌面、按钮体验待核对。
- Windows 的 TableB、TableC 分别在 19:11:48 和 19:14:03 进服，之前各有 1 次、2 次登录中断。19:15:03 已三人开局，TableA 日志有抢地主、不加倍、过牌和跟牌。未见本局结算记录，Windows 文件散列、画面和操作体验未独立确认。
- 19:16:39 两位 Windows 玩家均已离服。Mac 客户端、配对入口和独立服均正常退出，19:17:10 日志确认全部维度保存。保留测试世界，8.4.2 待复验。

### 第五次试玩后审查与交付

- **审查修复**　移除跟牌提示时误删了结算页仍使用的 `kind.rocket`，已恢复「王炸」和「Rocket」。四色牌临时收起时，本人计时条从原版快捷栏移到手牌托板上方。其他席位和旁观者仍看头像外沿。
- **回归**　新增的 `DoudizhuTableResourcesTest` 和 `HandAreaTest` 用例在修复前均失败。修复后两组用例及圆环、收起、手牌和斗地主相关测试共 94 项通过。`./scripts/gradle17 --offline clean build --rerun-tasks` 通过 932 项，根工程 631、引擎 301，失败、错误、跳过均为 0。保留已有 API 弃用提示。
- **交付包**　`python3 -B scripts/assets/verify_jar.py` 通过。`pekora_game_plat-0.1.0-SNAPSHOT.jar` 为 1,538,610 字节，519 个类、198 份资源、215 对中英文键。SHA-256 `75239c172cec5ece6553d281b10b183e7b3c1da1eef365c1c8f765c256d5a432`。与试玩版逐项对比，仅上述中英文译文和客户端显示相关类有变化。无联机助手、测试身份或临时驱动，服务端、存档和网络协议未变。
- **未测**　关服后未重新启动游戏。实机复验时补看含王炸的一局结算，以及四色牌收起后的计时条和快捷栏。8.4.2 仍按[集中复验](feedback.md#集中复验)验收。

### 斗地主牌桌生存合成

- 2026-12-25 在 `5f98cba` 上补充[工作台配方](rules.md#生存合成)和小麦解锁条件。`./scripts/gradle17 --offline :test --tests '*FurnitureRecipeTest'` 通过三种家具的配方与解锁检查。`./scripts/gradle17 --offline clean build --rerun-tasks` 通过 933 项，根工程 632、引擎 301，无失败、错误或跳过。
- `python3 -B scripts/assets/verify_jar.py` 校验通过。与 `75239c172cec` 逐项对比，原有 718 个文件内容不变，仅新增斗地主牌桌配方和解锁文件。`python3 -B scripts/lan/candidate/publish.py` 生成的共享副本与构建产物一致，1,539,478 字节，SHA-256 `f4212d0cbaa00d82c8a58e95365dbf27d980a3bfd8543c4ff6f892b81c55d399`。
- 未启动游戏或更新面板服。下次实机检查获得小麦后配方书解锁、混用木板合成 1 张斗地主牌桌，原 8.4.2 保留待验。

## 玩家最终验收

2026-12-26 · 玩家确认已实际游玩并核对斗地主最终验收内容，目前没有发现问题，同意标记通过。[8.4.2](plan.md#第六组-表现战绩与交付)通过，第六组 5/5，8.3、8.4 和阶段 8 完成。原计划共 6/6 组、25/25 项。[8-R 四组优化](feedback.md#开发与验收) 12/12 项和[第四次反馈调整](feedback.md#第四次试玩反馈) 2/2 项独立计数。

- **人工验收**　按[集中复验清单](feedback.md#集中复验)及追加的[生存合成](#斗地主牌桌生存合成)整体确认。范围包括三人对局与两种胜局、积分排名与重启记账、手牌和操作体验、两款游戏收起与恢复，以及小麦解锁与合成。玩家未另报本次实玩环境、各端文件散列或逐局分数。
- **已有验证**　[第六组](#第六组-表现战绩与交付)和[优化后双桌联调](#8-r-第四组-中央出牌与整体验证)保留自动对局、重启与榜单记录。最近一次干净构建 933 项通过，Mac 产物与共享候选 `f4212d0cbaa0` 的完整 SHA-256 一致，见上节。该散列仅标识已核对的构建包。此次归档没有另开对局或重新构建。
- **保留现场**　[第三次](#第三次双机试玩)、[第四次](#第四次双机试玩)和[第五次](#第五次双机试玩)试玩存档保留，后两次分别在 `run/trio/manual-8r-bcfb2e030600` 和 `run/trio/manual-8r-74fdeb790d61` 下的 `server17/world`。后续复测使用独立副本。阶段 7 朋友联机与面板服验收另计。
