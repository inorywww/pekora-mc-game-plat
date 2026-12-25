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
