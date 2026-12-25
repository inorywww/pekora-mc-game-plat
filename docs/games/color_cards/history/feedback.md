# 四色牌 F · 实服反馈验收

[返回目录](../README.md)

## 实服反馈专项记录

2026-12-24 · 基线 `8e291b4`。Gradle 测试命令均通过 `./scripts/gradle17 --offline` 执行。

- F-01 基线生成并留存两份合成的 v1 SNBT 样例。`:test --tests "*LegacyDeckTest" --tests "*LegacyPenaltyPersistenceTest"` 6/6 通过。汽水命中叠加摸二、末张待出两局均保持 122 张、座椅绑定、牌序和 1234 ms 已用时间，暂停后两次读写一致。

- F-02 `StandardDeck` 与牌区绑定。v1 沿用 122 张，v2 新增 `none/lightning/3` 和 `/4`。修正旧固定场景的牌数和起手顺序后，`:test --tests "*colorcards.persistence.*" :engine:test --continue` 存档 20/20、引擎 231/231 通过。验证新档少两张、缺一张、重复、旧档混入新牌及未知版本均拒绝且保留原文。

- F-03 `:test` 460/460 通过。覆盖 v1/v2 发牌投影、123 张落牌与回收边界、124 张弃牌、私人手牌与公共数量、越界拒绝及纹理和分页。四色牌协议 v13 双向使用相同版本检查，单测拒绝 v12，未做真实混装连接。

- F-04 旧局受击跨洗牌后再读档，牌序可复现。末张出完后重复请求只结算一次，原桌重开才用 124 张。定向 `:test --tests "*LegacyDeckTest" :engine:test --continue` 4+231 项通过。组末 `clean build --rerun-tasks` 根工程 462、引擎 231，共 693 项全部通过。`python3 -B scripts/assets/verify_jar.py` 通过。见[升级与回退](../../../compatibility/README.md#四色牌存档与回退)。未开游戏或替换共享候选，未做真实存档迁移、降级和人工联机。

`RandomMatchAcceptanceTest` 按既有策略执行 10,000 局，定向与干净构建的结果一致。回合包括被跳过席及终局回合。汽水按出牌计次，覆盖局数指至少打出一次的局数，含末张打出。以下为模拟数据，不能推断真人局的命中率或体验。

| 人数 | 种子 | 局数 | 僵局 | 平均回合 | 汽水出牌次数 | 覆盖局数 | 覆盖率 |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 2 | 200000～203333 | 3334 | 0 | 104.215 | 7701 | 2733 | 81.974% |
| 3 | 300000～303332 | 3333 | 0 | 100.215 | 7814 | 2918 | 87.549% |
| 4 | 400000～403332 | 3333 | 0 | 99.796 | 8310 | 3009 | 90.279% |
| 合计 | — | 10000 | 0 | 101.409 | 23825 | 8660 | 86.600% |

- F-05 过渡共用暂停时钟，但不发私人令牌、不消耗公开决策编号。`:engine:test --tests "*RoundDecisionsTest" --tests "*DecisionClockTest"` 6/6 通过，覆盖截止前 1 ms、恰好截止、慢刻、重复消费和过期请求。

- F-06 自动摸牌和无牌可摸各 900 ms，跳过 1000 ms，起始牌跳过保留先手。按座推进，超时不连扣下一席时间。`:engine:test` 定向 RoundDraw、RoundDecisions、TurnOrder、OpeningEffect、DecisionTimeout、Presence、CardEffect、Preparation、Stalemate 55 项通过，另通过随机对局 3 项。首轮全量中旧断言仍期待惩罚、过牌在同一刻结束，连锁、读档和发包场景随 F-07～F-09 继续核对，组末全量复跑。

- F-07 罚摸、汽水、护盾和跳过按已生效顺序合并同席过渡。`:engine:test` 定向 TurnPacing、连续惩罚、反制、汽水、固定牌序、极端场景和公开 API 等 97/97 通过。+2 无解含落牌 1600 ms，手动接受 1100 ms，测试中的汽水叠加 +2 为 2800 ms。罚摸后可反制立即发放 15 秒。

- F-08 过渡快照记录已处理步骤、连续无牌席数、总时长和已耗时间。`:test --tests "*colorcards.persistence.*"` 24/24，`:engine:test` 定向 PersistenceAndSeatControl、Presence、Stalemate 24/24。验证过渡冻结、部分离线、提前恢复、替补、无牌连续计数、旧局迁移及损坏续接点隔离。

- F-09 `./scripts/gradle17 --offline :test` 根工程 464 项通过。协议 v14 在公开桌面同步受影响席位与固定过渡时长。校验三端事件一致、过渡期无操作令牌、到期不重放、旁观无私牌及汽水后即时反制。未实机联调。

- F-10 `:test --tests "*client.*" --tests "*colorcards.sync.*"` 初次 395 项通过，复查时补齐自动摸一张的手牌落点、断包恢复和非法时长校验，复测 396/396。固定帧覆盖圆环与倒计时分离、+2 在 1100 ms 落完、+4 选色后 1200 ms 落完、大额罚摸加速、旧队列让位、丢包和即时反制。

第二组组末复查了代码、测试和文档。`clean build --rerun-tasks` 最终根工程 468、引擎 236，共 704 项通过，无失败或跳过。10,000 局全部结束，平均回合、汽水出牌次数和覆盖局数与第一组逐组一致。`python3 -B scripts/assets/verify_jar.py` 与 `git diff --check` 通过。仅本地构建，未发布、未实机联调，网络延迟下的动画体感留到第五组结束后统一试玩。

- F-11 首次或跨桌入座挂载成功后请求 OPEN，同桌换座不覆盖开合，独立椅与续局沿用各自入口。`:test` 定向 Room、Chair、Seat、TableLook 71 项和 `:engine:test --tests "*room.*"` 15 项通过。现场挂载、长按防连用与归位实机体验待统一试玩。

- F-12 `CardInputMode.surface` 区分隐藏、HUD 和操作界面。`:test` 定向 CardInputMode、ClientColorCards、Manage、Settlement 38 项通过，覆盖准备、过渡、等待、决策、暂停、管理和结算。旁观切换留第四组。

- F-13 等待只画 HUD，复用圆环、缩放、动画和分页。按常规 GUI 留出底部 48 单位，准备后保留原提示。`:test --tests "*client.*" --tests "*Chair*"` 364 项通过。等待时无 Screen，不拦滚轮、数字键、挖掘、开箱或潜行。实际世界操作与整合包 HUD 遮挡留第五组实测。

- F-14 `:test` 定向 client.colorcards.input、forge.client、DecisionPointer、TableLook 50 项通过。等待从世界事件识别原有左 Alt、R 和改绑侧键，操作沿用右键环顾。新增跨层双击、键盘攻击和使用键长按保护。未实测 ApricityUI 共键、鼠标捕获与回正。

- F-15 Esc 依次处理管理弹层、结算或已选牌，普通局无待处理层直接进入原版菜单。移除旧的右键返回提示。`:test --tests "*client.*" --tests "*colorcards.sync.*"` 399 项通过。测试前台遮挡期间切换决策、超时、离座和最新快照恢复，实际背包、JEI、地图等仍待试玩。

- F-16 `:test` 定向 MatchDisplay、colorcards.sync、client.colorcards.input、SettlementExit 84 项通过。固定牌序联查发牌、切窗、选色、剩余时限、等待、结算、原桌重开与接替。原玩家失去私牌、选择及旧令牌，未自动转入旁观。补测入座长按和准备期旧输入后，`clean build --rerun-tasks` 根工程 475、引擎 236，共 711 项通过，无失败或跳过。10,000 局模拟均结束，无僵局。`python3 -B scripts/assets/verify_jar.py` 校验 396 个类、128 份资源、143 对中英文键。组末已复查本组代码、测试和文档，`git diff --check` 通过。

[原版与整合包输入复验范围](../../../compatibility/README.md#第三组输入复验范围)已分开记录。原版按键只完成自动验证，《剑与王国》左 Alt、R、左 Ctrl 和其他界面共存尚未实测。未启动客户端、投放候选或操作面板服。

- F-17 `./scripts/gradle17 --offline :test` 筛选 Room、Watch、ColorCardsNetworkTest、CardWorldInputTest，31 项通过。按桌与局切换，检查归位优先、8 格边界、移除、换维度、过期消息和按住使用键。实体交互留统一试玩。

- F-18 `./scripts/gradle17 --offline :test --tests "*client.*"` 360 项通过。旁观走公共 HUD，Alt 查看、管理弹窗和 Esc 分层，去掉自动抓鼠标。原版移动、跳跃、开箱及快捷栏按输入路由验证，实机共键待试玩。

- F-19 `./scripts/gradle17 --offline :test` 筛选 client、sync、network，首轮发现退订多一字节，改用三种消息标记后 420 项通过。四色牌 v15 同步升级两端，旁观终局立即释放订阅，仅本地提示 3 秒含末尾 500 ms 淡出。覆盖胜负、平局、后台计时、迟包、换桌、重开和参与者独立结算。

- F-20 `./scripts/gradle17 --offline :test --tests "*tabletop.*" --tests "*card.*" :jar` 93 项通过。`scripts/assets` 下 `python3 -B -m cards.deck --check` 74 张一致，`python3 -B -m unittest test_verify_jar` 7 项通过，`python3 -B verify_jar.py` 核对 129 份资源和 144 对语言键。已检查扇面四向、隐藏本人、飞牌端点和缺图回退。光影实观待统一试玩。

- F-21 `./scripts/gradle17 --offline :test` 筛选 sync、network、Watch、Permission，73 项通过。按实际编解码路径核对两人和一名旁观者，调整隐藏手牌和牌堆顺序后，统一随机局号与权限版本的公共包逐字节一致。旧令牌和接替前的管理请求均失效。

第四组组末验证（2026-12-24）

- Mac 全新隔离副本，Forge 47.4.20，独立服 Java 21、三个简中客户端 Java 17，仅连 `127.0.0.1:25566`。`python3 -B .local/f21/privacy.py` 实测路过、右键旁观与退出、8 格退订、重新旁观、重复操作、离线拒绝强接与清档。TableB 让座后 TableC 接到相同的 8 张牌，原操作者重连旁观无私牌。TableC 首连及 TableB 接替后重连各一次快速直连超时，自动重试后通过，原因未确定。
- `python3 -B .local/f21switch/switch.py` 在两张桌子间切换，分别核对暂停中和进行中的公开视图。第二桌 141 次操作后两端得到相同结果，TableC 只保留本局提示，未打开界面。3.1 秒后已消失，原桌重开不自动跟进，重新右键可加入旁观。两次联查均正常退出客户端并停服保存。脚本和日志仅在本地。
- `./scripts/gradle17 --offline clean build --rerun-tasks` 根工程 484 项、引擎 236 项全部通过，含两到四人共 10,000 局随机对局。`python3 -B scripts/assets/verify_jar.py` 核对 403 个类、129 份资源和 144 对语言键。桌椅、74 张牌图、UI、音效与 7 项发布检查通过。干净构建和两轮联查均使用 `7c166d442e97`。已复查第四组源码、测试、新增文件及文档。整合包输入与光影、手感和玩家验收留第五组后统一进行。未发布或部署。

第五组 · 干净构建与统一试玩准备（2026-12-24）

- F-22 `./scripts/gradle17 --offline clean build --rerun-tasks` 通过 484 + 236 项（含 10,000 局随机对局）。`LegacyDeckTest` 覆盖旧局 122 张、2 张汽水及新局 124 张、4 张汽水，坏档不覆盖。`scripts/assets` 下的 furniture.export、cards.deck、ui.theme 和声音导出 `--check` 通过，74 张牌图、10 个音效、7 项发布脚本测试通过。`python3 -B scripts/assets/verify_jar.py` 核对 403 个类、129 份资源、144 对语言键，JAR 1,166,218 字节，SHA-256 `7c166d442e973fbf63e9d564794a9f37ca503ff4fc1ab73e453917ca698b51f3`。Mac 独立服及三个客户端副本哈希一致。`python3 -B .local/f5/setup.py` 首次遇临时脚本变量重名，修正后干净 Forge 47.4.20、Java 21 独立服加载两份脱敏旧局，格式均为 v1，保存停服通过。客户端用 Java 17，两端协议 v15，回退需还原升级前备份及对应旧包，见[兼容性指南](../../../compatibility/README.md#四色牌存档与回退)。

- F-23 Mac 上执行 `python3 -B .local/f5/regress.py`、`stage.py` 和 `manual.py --check`。两名玩家和一名旁观者通过等待开箱、跨回合保留容器、重复摸牌只减一张、切桌、掉线、停服重载和手牌归位。单人掉线继续，全离暂停，重启保留 28,753 ms。旧局末张结算一致，旁观仅短提示，双方分别关闭，原桌新局 124 张。首轮等待端界面断言未过，补测模拟失焦与恢复，前台时等待方回到世界、操作方进入出牌界面。重载时 A 两次快速直连超时，重试成功，原因未定。四桌已保存，三端和服均退出，25566 无监听。真实切窗、光影、动画体感待人工试玩。

- F-24 已复核专项规则、存档、网络、输入、动画、素材、测试与说明。[实测与四桌路线](../../../compatibility/history/feedback.md#实服反馈候选与统一试玩)区分自动覆盖、人工待验及阶段 7 剩余 20 项。与 `23281b776632` 按 ZIP 条目对照，新增 15、变化 79、移除 2 个类文件，另增 `card_hidden.png` 并更新中英文文本。合成、模型与模组元数据不变。JDK 17 下 `python3 -B -m unittest discover -s scripts/lan/candidate -v` 14/14、`python3 -B scripts/lan/test_sync.py` 通过。核对共享加密、只读和禁访客后，执行 `python3 -B scripts/lan/candidate/publish.py` 交付 `7c166d442e97`。Mac 临时目录两次 `Candidate.java receive` 分别为 Received 和 Already verified，构建、共享与接收文件逐字节相同。未执行 Windows 接收或面板部署。

### 统一试玩与等待手牌调整

2026-12-24 · `python3 -B .local/f5/manual.py` 启动本机隔离服，TableA、TableB、TableC 以简中进入同一世界。玩家反馈只有等待手牌偏高。普通等待下移 12 个 GUI 单位，额外状态栏时下移 2 个。本人操作和查看时保持原位。未重新启动玩家客户端，调整后实际观感、整合包输入和光影仍需验证。

- `./scripts/gradle17 --offline :test` 定向 HandTransform、HandTray、GuiScaleRegression、MatchDisplay、CardInputMode 75 项通过。`./scripts/gradle17 --offline clean build --rerun-tasks` 根工程 486、引擎 236，共 722 项全部通过。桌椅、74 张牌图、界面和 10 个音效核对一致。JAR 校验、发布检查 7 项、候选工具 14 项和 `scripts/lan/test_sync.py` 通过。
- `python3 -B .local/f5/height_smoke.py` 用新包 `0c4b239c67ca` 在干净 Forge 47.4.20、Java 21 的临时回环服新建世界，放置并读回 `pekora_game_plat:table`，保存停服退出 0。与试玩包逐条对比，仅两个手牌类及其内部类共 5 个 class 文件变化。详见[候选校验值](../../../compatibility/history/feedback.md#等待手牌调整版)。

- 推送前 Bugbot 审查覆盖本轮代码、测试、资源与文档，重点复查牌组版本、过渡恢复、入座和等待输入、旁观隐私、手牌底板与点击坐标。未发现需要修复的缺陷。`git diff --cached --check` 和阶段 7 清单及链接核对通过。

### 过渡时间调优

2026-12-25 首轮 · 玩家反馈自动事件仍略快。新建的过渡统一增加 250 ms，同席连续效果只加一次，仍以 3 秒为上限。主动摸牌、出牌、反制机会和决策时限不变。已保存的过渡沿用原剩余时间。见[事件时长表](../rules.md#自动事件与过渡)。

- 首轮 `./scripts/gradle17 --offline :engine:test :test --continue` 有 23 项按旧时间推进或检查。已更新精确时限断言，部分流程测试改按实际过渡时间推进。新增旧局跳过已耗 400 ms、重载后只剩 600 ms 的回归用例。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 根工程 487、引擎 236，共 723 项全部通过，含 10,000 局随机模拟。`python3 -B scripts/assets/verify_jar.py` 通过。与上版 `0c4b239c67ca` 逐条比较，仅 RoundDecisions 和 TurnPacing 变化。本地构建 SHA-256 `b0fd5ca755ad33768d4af2e53a249b65ece2dcca6493c5ddfa2abd116497d82e`。未更换共享候选，未启动游戏或操作面板服。

2026-12-25 第二轮 · 在首轮基础上，自动摸牌或过牌、跳过、普通 +2 或 +4 自动与手动接受、护盾、汽水未命中各再增加 1 秒。汽水命中及累计罚摸 5 张以上沿用首轮参数。组合时只延长一次，总时长上限 3 秒。单项时长及实际换人示例见[玩法说明](../rules.md#自动事件与过渡)。

- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 根工程 487、引擎 237，共 724 项通过，无失败或跳过，含 10,000 局随机模拟。核对合并停留、反制时限、旧过渡读档和动画排程。`python3 -B scripts/assets/verify_jar.py` 通过，404 个类、129 份资源、144 对语言键。与 `0c4b239c67ca` 比较，变化限于四色牌引擎，协议仍为 v15。本地 JAR SHA-256 `dcf581a67657003a1edcb1d05e7d93a94bd2763a3d0b4f77dedd2dbcdefdb64a`。未替换共享候选、启动实机或部署，实际节奏待试玩。

- 推送前按 Bugbot 复核相对 `3e99d84` 的代码、测试和文档，未发现需要修复的缺陷。重跑 `./scripts/gradle17 --offline :test :engine:test --rerun-tasks --continue`，724 项全部通过，含 10,000 局模拟。复核 JAR 和 SHA-256 通过。本轮不计入阶段 7 人工验收。

**[实服反馈专项](../plans/feedback.md#实服反馈专项)已完成 5/5 组、24/24 项。** 2026-12-24 · [自动验证](#实服反馈专项记录)与[看板](../plans/feedback.md#实服反馈分组)单列。2026-12-25 · [过渡时间调优](#过渡时间调优)已通过自动验证，实际节奏待复验。
