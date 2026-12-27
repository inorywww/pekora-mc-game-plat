# 阶段 8 斗地主验收记录

[进度表](../../../PROGRESS.md) · [当前任务](../../../TASKS.md) · [六组计划](plan.md#开发与验收) · [玩法](rules.md)

**阶段 8 已通过**　2026-12-26 [玩家最终验收](#玩家最终验收)完成。下文各次试玩的结论和待测项保留当时状态。

**记录口径**　2026-12-25 在 `feature/doudizhu` 开发。Apple Silicon Mac（arm64）、JDK 17、Gradle 8.8、Minecraft 1.20.1、Forge 47.4.28。双机独立安装另标版本。下文的时限、协议、候选和界面均对应当轮。阶段 7 整合包与面板服另验。

各组使用 `./scripts/gradle17 --offline`。全量回归按引擎 + 根工程列出 XML 实测项数，筛选测试不重复累计。干净构建用 `clean build --rerun-tasks`，8-R 前三组用 `build --rerun-tasks`。全量均无失败、错误或跳过，有既存 API 弃用提示。`python3 -B scripts/assets/verify_jar.py` 核对类、资源、中英文键对数和测试类隔离。

## 第一组 专属桌与扑克基础

基线 `cb8a8fc`，保留文档重组和概念图。8.1.1～8.1.3 自动通过。

### 实现与审查

- **8.1.1**　`doudizhu_table` 与 `color_cards_table` 分开绑定，共用 `table`、八格占位和椅子。核对四向资源、创造栏、掉落和双语。满员禁用开局和旁观，错桌保留三席四色牌原档，同桌能恢复。修正占位名称、原地换桌误渲染与回正、面板残留榜单。四色牌规则、ID、配方、协议和旧档不变。
- **8.1.2**　四行按物理椅命中，三人满后只可换座。四种空位 × 六种顺序、四向缺椅、西→南→北→西、换座保留准备与逻辑席、房主转移、拒挂第四人均通过。房主 3、成员 0 和 1 往返房间包仍显示 3/3 和正确图标。
- **8.1.3**　`games.doudizhu.cards` 的 54 张牌按点数降序，同点依次显示黑桃、红桃、梅花、方块。逆时针轮发 17 轮，留三张暗底。固定牌序、异常输入、重复种子、256 种子守恒及[资源路径和文字回退](assets.md#第一组临时资源)、单张覆盖与重载模拟通过。

### 自动验证

Gradle Wrapper 缓存锁不可写后改用本机缓存离线执行。注册 5 项、集成 109 项、复测 123 项（24 + 99）。含四色牌旧局、房间、网络、桌面和服务端边界的全量 249 + 499 = 748 项。JAR 412 类、133 资源、150 对键。JDK 17 下 `python3 -B scripts/lan/test_sync.py` 临时同步、数据保护、14 份文档 256 个链接及锚点和 `git diff HEAD --check` 通过。未写实际共享或发布。

### 未测范围与续接

前三组未启动 MC。淡蓝桌无配方，未实测创造栏、放置与拆除、跨桌、实机渲染或资源重载。[第二组 8.2.1](plan.md#第二组-牌型与比较) 起验证纯规则，真人试玩从第四组开始，8.1 等待[第五组 8.3.11](plan.md#第五组-正式交互与美术) 正式资源验收。

## 第二组 牌型与比较

`59614b0` 已含第一组和文档重组，同名远端一致，`main` 仍为 `cb8a8fc`。8.2.1～8.2.3 和 8.2 自动通过。

### 规则与边界

- **8.2.1**　[PlayKind](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/rules/PlayKind.java) 与 [PlayPattern](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/rules/PlayPattern.java) 覆盖 14 型、主体最高点和组数。同型同长比主体，花色不比大小，连续牌止于 A。测乱序、三带、顺子、连对与大小王边界。
- **8.2.2**　[RankCounts](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/rules/RankCounts.java) 先验证连续主体，再取异点翅膀。同点至多两单翅或一对翅。测四连飞机、双王、主体余牌和拆炸凑对。四带二不算炸，独立炸弹和王炸的 `isBomb()` 才为真。
- **8.2.3**　[PlayRules](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/rules/PlayRules.java) 的 `classify` 识别整组选牌，`lead` 和 `follow` 核对实体牌归属，拒绝空选、重复和超过 20 张的输入。`canFollow` 可拆牌查同型或炸，只答可否。补齐直接构造跟牌目标时的上限检查，复测超长连对、飞机和极大组数。

### 交叉检查与回归

[穷举测试](../../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/rules/FollowExhaustiveTest.java) 将 39 组定向手牌与 96 组种子手牌（`0x8203`，1～12 张）的 81,445 个非空子集对照整手查询。19 个目标共 2,565 次一致。另验只能拆、只能炸、无解和 20 张飞机带对，未穷举大手牌。

本组 19 项，斗地主引擎 30 项，全量 268 + 499 = 767 项。JAR 417 类、133 资源、150 对键。[第三组 8.3.1](plan.md#第三组-纯规则整局) 才接入计时和翻倍。

## 第三组 纯规则整局

`59614b0` 加第二组未提交改动。新增引擎 `games.doudizhu.round`，两组均未改 MC、协议、存档或四色牌。

### 规则验证

- **8.3.1**　[DoudizhuRound](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/round/DoudizhuRound.java) 按席、阶段和窗口校验。[叫抢测试](../../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/round/BiddingTest.java) 覆盖 11 种分支、无人叫轮换重发、64 种子两轮超时、亮底移交、同时加倍及迟到。提前只公开已选席，强制局跳过加倍。
- **8.3.2**　[固定牌序测试](../../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/round/PlayFlowTest.java) 验错席、重复、非法和过期不改状态，过后可再跟，能拆或炸留 15 秒。当时无解一席等 2 秒、两席共 3 秒，王炸后原席再领。长 tick 不占新决策时间。领出超时依次试整手、独立单张、拆对或三张、拆炸。
- **8.3.3**　[Settlement](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/round/Settlement.java) 先计末手再判春天或反春天，立即锁定唯一结果，1.5 秒后展示。补独立王炸标记，区分默认加倍与已选，清除目标保留末手。[计分测试](../../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/round/SettlementTest.java) 覆盖 4 种胜负 × 4 档叫抢 × 8 种加倍 × 6 档炸数共 768 组，核对两份封顶前后分和净变化，实走末手王炸春天与普通炸弹反春天。

### 8.3.4 随机整局

[模拟测试](../../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/round/RandomRoundTest.java) 用[四种策略](../../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/round/RoundStrategy.java)各跑种子 830400～830899，另取各前 8 局去除非法请求对照（32 局不计）。仅看本席和公开目标。下表依次列最小值、P50、P95、最大值。决策含领出、有解跟牌、主动过和超时，排除自动过牌、叫抢与加倍。数据仅供覆盖检查。

| 策略 | 决策回合 | 成功出牌手数 | 地主胜局 | 至少一份达到 64 分 |
| --- | --- | --- | ---: | ---: |
| ACTIVE_PASS 有解时约三分之二主动过 | 10 / 36 / 51 / 60 | 6 / 21 / 29 / 32 | 199 | 4（0.8%） |
| ORDINARY_FIRST 优先普通牌 | 9 / 25 / 31 / 36 | 9 / 25 / 31 / 36 | 220 | 4（0.8%） |
| BOMB_FIRST 优先炸，必叫抢及加倍 | 10 / 25 / 31 / 37 | 10 / 25 / 31 / 37 | 198 | 280（56%） |
| TIMEOUT 偶数种子全超时，奇数种子混合操作 | 12 / 43 / 55 / 58 | 6 / 19 / 34 / 43 | 371 | 1（0.2%） |

2,000 局均在 512 步内结束，54 张实体牌守恒，非法请求无影响。仅一席出完，农民同输赢，封顶、零和和结算去重通过。

### 第三组回归

8.3.1～8.3.4 自动通过，8.3 未完成。新增 21 项，斗地主引擎累计 51 项，全量 289 + 499 = 788 项。JAR 430 类、133 资源、150 对键。[第四组 8.3.5](plan.md#第四组-三人联机可玩) 起验证联机。

## 第四组 三人联机可玩

第二、三组 29 个文件经审查后推送 `283df5f`。以此为基线，第四组六项自动通过。

### 接入范围与审查

- **8.3.5**　[本机三端入口](../../common/development.md#本机三人联机测试) 使用 `-Ptrio`，TableA、TableB、TableC 均为 `lang:zh_cn`，`127.0.0.1:25566` 限三人、无公告。角色和用例隔离，不动双人或常驻目录。
- **8.3.6**　[RoomViews](../../../src/main/java/dev/gameplat/common/world/room/RoomViews.java) 复核房主、准备序号和实际乘坐，[SeatSession](../../../src/main/java/dev/gameplat/common/game/SeatSession.java) 共用离席、归位与时钟。[服务端校验](../../../src/main/java/dev/gameplat/common/game/doudizhu/sync/DoudizhuSync.java) 从挂载或管理对象核对维度、桌心、实例、局号、绑定和窗口。接替前后复核，无主动旁观。
- **8.3.7**　[牌桌存储](../../../src/main/java/dev/gameplat/common/world/table/TableMatchStorage.java) 共用 `MatchSnapshot`。斗地主 [NBT v1](../../../src/main/java/dev/gameplat/common/game/doudizhu/persistence/DoudizhuNbt.java) 保留私牌、底牌、加倍锁定、手数、倍数、绑定、历任操作者和剩余毫秒。恢复重建资格、目标和动作，重发窗口。坏档或未知版本禁止覆盖，卸载保留，清空或拆桌才删。四色牌格式不变。
- **8.3.8**　`doudizhu` v1 要求两端同版，房间 v6、四色牌 v15 不变。[真实编解码测试](../../../src/test/java/dev/gameplat/common/game/doudizhu/sync/DoudizhuNetworkTest.java) 核对暗底、他人手牌、未揭晓选择及过牌原因不外发。局外人、管理确认无私牌。第四身份、接替、跨桌和旧窗口仅自动验证，未实测 FTB Teams。
- **8.3.9**　[临时界面与桌面](assets.md#第四组基础桌面与界面) 支持三席、底牌、目标、逐张点选与重选、出牌与不要、计时、管理、三席得分及回房。

### 8.3.10 独立服与三个客户端

[三端自动回归](../../common/development.md#三端自动回归) 在标记世界运行 `smoke1`。下列为当时的启动命令。客户端将末尾替换为 `-Ppair=a runClient`、`-Ppair=b runClient`、`-Ppair=c runClient`。各轮用新用例名，重启沿用原目录。

```sh
./scripts/gradle17 --offline --max-workers=2 '-Dorg.gradle.jvmargs=-Xmx768m -XX:ActiveProcessorCount=2 -Dfile.encoding=UTF-8' -Ptrio -PtrioTest=smoke1 -Ppair=server runServer
```

1. `FIXTURE_READY` 后在 (8,100,8) 由 3 号椅 A 主持，3/3 开局。真实收发叫抢、秘密加倍、出牌及过牌，`a8df868c` 三端结算一致，逻辑席 0～2 为 −2、+4、−2。
2. 原桌重开 `e661e730`，C 断线归位不丢手牌。全员离线 `RESTART_READY` 后 `stop` 保存。重启 `RESTORED_PAUSED` 仍在叫牌，余 9,300 ms，出牌 0 张。到齐自动恢复，三手各 17 张逐张一致。服务端 `PASS`、三端 `RESUMED` 和 `EXIT`，五进程正常退出。

### 第四组回归

归并 `common.client.doudizhu` 后重编驱动。两种子未覆盖自动过牌，补种子 2 走全 15 阶段，四策略各前 32 局逐步验恢复。伪造炸数可致末手结算异常，改按席校验并补归属、目标和出牌顺序反例。

引擎专项 55、根工程专项 69 项，全量 293 + 523 = 816 项。JAR 468 类、133 资源、213 对键。自动驱动未验证真人点击和视觉。

### 首次试玩与推送前复查

手动去掉 `-PtrioTest`，另开超平坦世界 (8,−60,8)，四椅、3/3 在线。玩家只反馈出牌时间短。三端退出、停服保存并释放 25566。

首次领出 30 → 45 秒、再领 20 → 30 秒、跟牌 15 → 25 秒，其余不变。`Phase.decisionSeconds` 统一决策、存档校验和进度条，旧局保留剩余时间。专项发现跟牌仍固定 15 秒，修正并补旧档与最后 1 ms 回归。专项 56 + 31、全量 294 + 523 = 817 项，JAR 计数同上，文档与临时同步通过。实际时长留第二次试玩。

## 第五组 正式交互与美术

第四组及计时调整已推送 `origin/feature/doudizhu` 的 `2babe57`。

### 第五组实现与审查

- **8.3.11**　[麦田丰收资源与制作方法](assets.md#第五组-麦田丰收资源) 覆盖 54 张牌、两种非公开面、身份和桌面。旧临时材质、双排断言失效，换成正式路径、重叠和四向检查。
- **8.3.12**　[桌面](../../../src/main/java/dev/gameplat/common/client/doudizhu/PokerTabletop.java) 按维度和桌心只存公开状态，换局、卸载、退出清理。本人隐藏，对手至多 10 张扇背另示余数，20 张组合单排，底牌常显。再次自动过牌须新目标与公开顺序确定后才提示。
- **8.3.13**　[输入测试](../../../src/test/java/dev/gameplat/common/client/doudizhu/MatchInputTest.java) 覆盖双向拖选、取消、回拖、跨起点、顺子连对多解、拆炸保护和预选。等待不发包，松键留预选，换目标取消拖动并重验，窗口刷新保留未变决策。两款[查看键与回正](../../../src/main/java/dev/gameplat/common/client/input) 分别瞄桌心和弃牌堆。
- **8.3.14**　[三人圆环](../../../src/main/java/dev/gameplat/common/client/doudizhu/SeatRing.java) 从本人逆时针跳空椅，标行动、余一余二、加倍已选及身份。揭晓才显示个人分值，地主悬停看两份封顶明细。接替只见公开幅度。结算含胜方、净分、叫抢、炸弹、王炸和春天。个人包 v2 须同步升级，公开桌面、存档和其他通道不变。

### 第五组三端验证

按[隔离启动方法](../../common/development.md#本机三人联机测试) 重跑两轮，均通过原桌重开、C 重连、全员离线暂停、停服重启与归位，正常退出。

- `smoke2` 缩放 2、3、自动，A 重载 54 张牌面。截图核对 20/17 张手牌、跟对子、扇形、底牌、圆环与春天，A/B/C 为 +4、−2、−2。重启后三手逐张一致。
- `smoke3` 修正过牌提示与共用输入后，在 C 的 427×240 界面注入拖选、回拖和释放，两张 10 抬起并带金边，出牌可用，松开不提交。驱动另出一张。结算 −2、−2、+4。离线聊天通知曾短暂遮底牌。

### 第五组回归

含四色牌输入、旁观与回正的专项根工程 162、引擎 9 项。全量 294 + 552 = 846 项，JAR 478 类、194 资源、222 对键。`(cd scripts/assets && python3 -B -m doudizhu.generate --check)` 核对 61 张 PNG，临时同步与文档通过。未发候选。8.3.11～8.3.14 自动通过，满足 8.1，8.3、8.4 未验完。未模拟系统按键，时限、左 Alt、拖选、拆炸、长牌、悬停、Esc、聊天背包、环顾、R 回正及局外右键待体验。

### 第五组数字牌简化与第二次试玩

依 8-F.2 将 2～10 中央简化为原色单花色 20×20，A 留 24×24，角标与命中不变。生成器 `--preview` 和 `--check` 重现 61 张，SHA-256 仅 36 张改变。6 类专项 31 项通过，含 54 张角标与 40 张单花色。846 项为调整前结果。

按[本机三人入口](../../common/development.md#本机三人联机测试) 手动启动原世界。16:01 在线 3/3，玩家反馈等待时手牌底部被裁。16:02 三端退出，16:03 停服保存。

### 第五组等待手牌修复

8.3.13 的[布局测试](../../../src/test/java/dev/gameplat/common/client/doudizhu/DoudizhuClientTest.java) 在 320×240 复现牌底 236、绘制止于 216，缺 20。改按[显示规格](assets.md#第五组显示规格) 缩放整张牌、重算间距，金条移到牌下，保留展开和拖选命中。专项 80 项覆盖 5 宽 × 4 高及 1、2、17、20 张，另核对小窗角标、预选和状态栏。全量 294 + 555 = 849 项，JAR 478 类、194 资源、222 对键。保持关服，等待时手牌底边、左 Alt 切换与时限手感待实测。

### 第五组推送前审查

对照 `2babe57` 审查，`MatchInputTest.assistDropsOnlyDuplicatesNeverAnExtraRankOrJoker` 复现跟 34567 拖过 345678 会误删 3。限制辅助只删重复点数，保留异点、王和手选。连对、拆炸、多解等专项 27 项，全量 294 + 556 = 850 项，61 图和 JAR 通过。手牌与时限随第六组复验。

## 第六组 表现战绩与交付

第五组推送后基线 `4952d77`。从 [8.3.15](plan.md#第六组-表现战绩与交付) 起验证表现、记账与交付。

### 动效、声音和独立战绩

- **8.3.15**　[桌面和手牌动画](assets.md#8-f4-动画与特效) 依公开变化，服务端标新一轮。沿用各阶段过渡，末手与春天共用 1.5 秒，重复快照、暂停恢复不补播。斗地主 v3 须两端同升，四色牌 v15、房间 v6 和快照不变。
- **8.3.16**　[音效](assets.md#8-f5-音效) 复用七种、新增四段。发牌分批，组合音替代落牌，末炸和春天分拍。验证去重、跳帧、静音、缺音、断线换桌及倒计时。
- **8.3.17**　[独立战绩和净积分榜](scoring.md#接替结算与排名) 在末手锁定操作者，手动、超时、重载按同局 ID 去重。共用写入、分账统计。验证离线与接替、清空、坏账保留与补记、负分、同分胜率、并列、榜外个人分和切桌迟到包。三项相关专项 12 + 116 = 128 项通过。

### 双桌三端自动联调

按[本机三人联机测试](../../common/development.md#本机三人联机测试) 用开发类联调，三端均坐斗地主桌，旁桌用 ColorD、ColorE 两逻辑席走四色牌真实校验与结算，未测五名真人。`harvest1` 的 B 距邻桌恰 8 格，收不到公开状态。仅将测试桌距从 6 改 5 格。

| `-PtrioTest` 用例 | 斗地主局 ID | A / B / C 净分 | 原桌重开暂停局 ID | 叫地主余时 |
| --- | --- | --- | --- | ---: |
| harvest2 地主胜 | `1b99a285-537e-4eaa-8082-63b674f5bdc6` | −2 / +4 / −2 | `c98bee7c-4e9f-4093-8381-0f62fd1c1a97` | 9100 ms |
| harvest3 农民反春天 | `a65f7dcb-2d44-4b9d-aa87-de7ca2401c53` | +2 / +2 / −4 | `d1186955-84a7-47d5-85a7-7053f5b69857` | 8950 ms |
| harvest4 地主春天 | `271a3745-b8c9-4fd9-bf5a-fea66dbc2b84` | −2 / −2 / +4 | `cc7c3911-5e5c-4650-abdf-9b56d29d38b3` | 9150 ms |
| harvest5 农民反春天 | `a83ea700-d313-41a0-90ef-801f9e813d73` | +2 / −4 / +2 | `c5128777-47e8-4f14-9815-d727a05e4737` | 9250 ms |

农民用例加 `-PtrioFarmers`。四轮旁桌均 14 手 ColorE 胜，前两局 ID 为 `6270244b-953f-41c0-b83c-d26645653e37`、`7a3d08f9-c023-4b05-9140-6c286e602e29`。验证双桌公开、各自 17 张、两榜分别 3 人和 2 人、并列排名、重送不增记、C 断线归位、全员离线暂停及重启恢复。日志在 `run/trio/<角色>/automation-<用例>/logs/`，服务端对照见 `rankings`、`checkpoint`。

`harvest3` 的 C 端 `screenshots/FINISH.png` 反春天仍为 ×1。`DoudizhuNetworkTest.springMultiplierIsPublicDuringFinishButPointsWaitForSettlement` 复现后，改在末手公开 ×2，个人明细仍等结算。补驱动断言，`harvest4`、`harvest5` 新世界截图均为 ×2。服务端 `BOTH_RESTORED`、`PASS`，三端 `RESUMED`、`EXIT`，进程正常。17 张等待手牌底边与末张角标完整，原版聊天提示偶有遮挡。截图不验节奏和音量。

### 第六组构建与人工验收

Temurin 17.0.21.1 全量 299 + 590 = 889 项，含四色牌旧档、权限、对局与榜单。61 图及 `python3 -B scripts/assets/sounds/export.py --game doudizhu --check` 与默认音效检查通过（新增 4、原有 10）。仅设 JAVA_HOME 时同步误用系统 21，改用 `PATH="$(/usr/libexec/java_home -v 17)/bin:$PATH" python3 -B scripts/lan/test_sync.py` 通过。

`shasum -a 256 build/libs/*.jar` 核对唯一 `build/libs/pekora_game_plat-0.1.0-SNAPSHOT.jar`，1,512,455 字节、502 类、198 资源、230 对键。54 面、牌背及隐藏面均为 64×96，无测试驱动。SHA-256 `070ef6dd64fd1a97508095111db624a2feac5bb81afffa3a14488daaff9802ff`，留存 `.local/trio-six/pekora_game_plat-0.1.0-SNAPSHOT-070ef6dd64fd.jar`，未共享。

**8.4.2 人工标准**　同一候选完成地主和农民各胜一局，逐局核对结算、总分和排名，重启后各增两场。复验时限、等待牌底边、预选、动效和音量。当时未验独立安装、Windows、整合包或面板服。[第三次双机试玩](#第三次双机试玩) 用开发版。

### 第六组推送前审查

[双桌驱动](../../../src/pair/trioTest/java/dev/gameplat/devpair/trio/ParallelTables.java) 原先重送才查榜，可能掩盖首次漏记。改为先逐席核对分、场次和胜负（含四色牌 D 负 E 胜），记录 `INITIAL_SCORED`，再对照重送与重启后的两榜。仅改驱动与文档。

按[三端联调流程](../../common/development.md#本机三人联机测试) 复测 `harvest6` 地主春天（−2、+4、−2）、`harvest7 -PtrioFarmers` 农民反春天（−4、+2、+2）。两轮查榜、重开、全员离线和恢复通过，直读两世界 NBT 核对局号、操作者、胜负与积分，各只记结束的一局。复测全量 299 + 590 = 889 项通过，贴图、声音与 JAR 通过，包与 `070ef6dd64fd` 逐字节一致。

### 第三次双机试玩

`95d490b` 开发版，Mac 独立服与 TableA，Windows TableB 和 TableC，开发副本 `583274a0c858df12222434190369093b2063ae955f25c1f0de7857055783b6dd`。保留 (8,−60,8) 存局，改用 (8,−60,16)。第三至第五次的本机助手仅代打 A，每次约等 3 秒，不计为正式 AI 或时限，不随包交付。

17:12:35 开局，17:17:14 结算 `52f9e058-2001-4c10-8db4-3127d2600a9d`，逻辑席 0～2 为 +8、+16、−24。17:18:51 再开未见第二笔结算，17:24:38 保存。玩家确认[八项试玩反馈](feedback.md)，优先解决本人回合离座。原计划 24/25，8.4.2 仍待同包复验。

## 8-R 第一组 输入与离座

由 `95d490b` 加优化计划开始。[第一组](feedback.md#第一组-输入与离座) 3/3 自动通过。8-R 前三组均未启动游戏或更新试玩实例。

- **G1.1**　[DecisionFold](../../../src/main/java/dev/gameplat/common/client/input/DecisionFold.java) 按桌、局、席与决策收起，计时同步、他人变化和令牌轮换不解除。四色牌核对窗口，斗地主核对阶段、目标与恢复。
- **G1.2**　两款接入分层 Esc、缩牌、计时与恢复提示，原超时和权限不变。斗地主补拖选回退、长按防重、焦点保护与查看键管理。
- **G1.3**　沿用服务端授权，在座右键恢复，原参与者同刻归位也发标记，局外须主动潜行申请管理。准备房、四色牌旁观、协议与存档不变。

初测 3 项，修正导入与常量重名后 17 类 92 项，全量 901 项。补同刻归位与 [DoudizhuFoldTest](../../../src/test/java/dev/gameplat/common/client/doudizhu/DoudizhuFoldTest.java) 连续换目标后全量 299 + 603 = 902 项，JAR 510 类、198 资源、231 对键。改键下座、归位、长按、焦点、提示位置、真实队伍待[集中复验](feedback.md#集中复验)。

## 8-R 第二组 时限与亮底

[第二组](feedback.md#第二组-时限与亮底) 3/3 自动通过，累计 2/4 组、6/12 项。

- **G2.1**　[Phase](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/round/Phase.java) 统一六项时限，[RoundTiming](../../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/round/RoundTiming.java) 统一展示。按[计时对照](feedback.md#斗地主计时对照) 核对到期前 1 ms、超时、强制地主、连续自动过、王炸与末手。四色牌不变。
- **G2.2**　[快照边界测试](../../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/round/RoundTimerTest.java) 覆盖新旧上限、1 ms、非法值及旧亮底 NBT。暂停归位续余时，按新上限绘条，末 5 秒仅响一次，协议和存档不变。
- **G2.3**　[亮底时序](assets.md#8-f4-动画与特效) 验四向 × 四地主位，17 张一次变 20 张，当时顶部不留底。重复与迟到包不重播，重连静态显示。实际收包未发现暗底和他人私牌泄露，加倍 16 秒、首领 60 秒完整。

专项 15 项，再验引擎 65、根工程 103 项，补网络边界后根工程 104 项。四策略各 500 局核对 54 张、恢复和结算。全量 301 + 609 = 910 项，JAR 513 类、198 资源、231 对键。翻牌、飞入、高亮、音画及延迟待[第四组后集中复验](feedback.md#集中复验)。

## 8-R 第三组 房间与圆环

[第三组](feedback.md#第三组-房间与圆环) 3/3 自动通过，累计 3/4 组、9/12 项。

- **G3.1**　[RoomRows](../../../src/main/java/dev/gameplat/common/client/room/RoomRows.java) 从房主逆时针列三行，分空位与缺椅。四种三席组合 × 三房主位 × 两种椅数，含房主 3 与成员 0、1。验证房主转移、换座、六种窗口。四色牌仍四行，椅号、房间包不变。
- **G3.2**　[共用圆环](../../../src/main/java/dev/gameplat/common/client/ring) 与 [SeatRingTest](../../../src/test/java/dev/gameplat/common/client/doudizhu/SeatRingTest.java) 覆盖头像、箭头、归位、同时操作、加倍锁定、分份封顶、余一余二和缺皮肤。保留四色牌换向、报单和预告。
- **G3.3**　移除常驻席位条、重复叫抢倍数和 `room.swap_only`。验证气泡过期重连、秘密加倍和手牌隐藏，不改原版名牌、服务端、协议或存档。

专项 94、126、42 项有重叠。统一计时颜色、补悬停后全量 301 + 619 = 920 项，JAR 519 类、198 资源、230 对键。名牌、头像、长名称、悬停与整合包 HUD 遮挡待[集中复验](feedback.md#集中复验)。

## 8-R 第四组 中央出牌与整体验证

[第四组](feedback.md#第四组-中央出牌与整体验证) 3/3 自动通过，专项 4/4 组、12/12 项。8.4.2 当时仍待验。

- **G4.1**　根工程专项 114 项。按公开快照恢复最后有效牌组，验过牌、两过、王炸、末手、重连与重开，4 桌向 × 4 视角 × 4 椅位下 1～20 张间距与长牌动效。
- **G4.2**　专项 115 项。删除重复目标牌、牌型文字及 15 对文案，保留目标协议与隐私。验 320×240～1920×1080、左 Alt、回拖、跟牌与错误提示。
- **G4.3**　按[三客户端步骤](../../common/development.md#本机三人联机测试) 复测双桌。`opt8r1` 地主春天，A/B/C 为 −2、−2、+4，重开 `CALL` 余 17,149 ms。`opt8r2 -PtrioFarmers` 农民反春天，+2、−4、+2，余 17,098 ms。两轮旁桌均 14 手 ColorE 胜，三端查榜均见斗地主 3 人、四色牌 2 人。首笔入账、重送去重、C 重连、全员离线、重启还原手牌与榜单通过，日志标记同第六组，25566 已释放。两轮世界独立，未验两局累计分。C 的 `LEAD.png` 有 20 张和回拖抬起两张，`FOLLOW.png` 仅桌心有目标，低视角、点击与声音待测。

### 8-R 候选与复验边界

补 12 张顺子、20 张飞机带对的飞入与重连测试。Temurin 17.0.21.1 全量 301 + 624 = 925 项，`pekora_game_plat-0.1.0-SNAPSHOT.jar` 1,536,858 字节、519 类、198 资源、215 对键。两套模型和贴图齐全，无 `devpair`、`automation` 或驱动。斗地主 v3、四色牌 v15、房间 v6 与存档不变。

本地 `.local/trio-8r/pekora_game_plat-0.1.0-SNAPSHOT-bcfb2e030600.jar` 逐字节一致，SHA-256 `bcfb2e030600f3caf42d8f8d483d7e5b52a10e1068eee2918fb88f4e3799020e`。保留旧候选与原世界。开发联调未验双机延迟、实际键鼠、整合包或同榜连打两局。

### 第四次双机试玩

第四、五次均核对 Mac 独立服、简中 TableA 和只读共享 `Candidates`，同轮完整散列一致。Minecraft 1.20.1、Forge 47.4.20、Java 17，回环、三人白名单、无公告，双路配对返回容量 3。斗地主 (8,−60,16)、四色牌 (16,−60,16) 各四椅，A 坐南椅 (8,−60,18)。均未独立核对 Windows 本地散列，未改面板服。

本轮 `bcfb2e030600`，未装《剑与王国》，`run/trio/manual-8r-bcfb2e030600` 新世界无战绩。北京时间 18:39:33 开启配对，原定约 19:09:33 到期，B/C 进服。A 有三次开局请求、一次明确结算。18:50:29 局 `2eb33aa9-9bcb-4292-bf34-b60851cb9ac2`，逻辑席 0～2 为 +16、−48、+32。18:52:46 Windows 两端离服，随后关闭配对与测试端，18:53:47 保存。未验双方各胜和累计重启。因低视角看不清桌牌，按[第四次试玩反馈](feedback.md#第四次试玩反馈) 增顶部展示、去「重选」，另计 2 项。

### 第四次试玩反馈调整

- `TopCardsTest` 等 120 项。顶部与桌面共用有效牌判断，亮底保留至首手替换，验过牌清场、王炸末手、旧包重连重开、两档齿轮及 320×240～1920×1080 的 1～20 张。
- `DoudizhuScreen` 去重选、按动作数居中，四色牌保留。`MatchInputTest`、`DoudizhuClientTest` 等 121 项验单双按钮、点击与拖选取消。
- 全量 301 + 629 = 930 项，1,538,238 字节、519 类、198 资源、214 对键。仅斗地主客户端及重选译文变化。`.local/trio-8r/pekora_game_plat-0.1.0-SNAPSHOT-74fdeb790d61.jar` 与产物一致，SHA-256 `74fdeb790d61876e1ea6b50973fc2043f8d5bcc7f9821b9f6d60b4bc4521f6ab`。此时未共享或安装，可读性和手感待测。

### 第五次双机试玩

保留未结束局，另开 `run/trio/manual-8r-74fdeb790d61` 从亮底测试。`python3 -B scripts/lan/candidate/publish.py` 后 Mac 与共享均匹配上节。超平坦仍报 `No key layers in MapLike[{}]`，地形与保存正常。

19:07:25 A 入座，19:07:57 开 30 分钟配对。B/C 各中断 1、2 次，19:11:48、19:14:03 进服。19:15:03 三人开局，A 记录抢地主、不加倍、过牌和跟牌，未见结算。19:16:39 两人离服，Mac、配对和独立服正常退出，19:17:10 保存。Windows 画面与操作未独立确认，8.4.2 待复验。

### 第五次试玩后审查与交付

恢复误删的结算键 `kind.rocket`（王炸、Rocket），四色牌收起时本人计时条移至托板上方，其他人仍看头像外沿。`DoudizhuTableResourcesTest` 和 `HandAreaTest` 先复现，修后专项 94 项、全量 301 + 631 = 932 项。未重开游戏，王炸结算和快捷栏避让待实测。

JAR 1,538,610 字节、519 类、198 资源、215 对键，SHA-256 `75239c172cec5ece6553d281b10b183e7b3c1da1eef365c1c8f765c256d5a432`。仅译文与客户端显示变化，无助手、测试身份或驱动，服务端、存档和协议不变。

### 斗地主牌桌生存合成

`5f98cba` 上补[工作台配方](rules.md#生存合成) 与小麦解锁。`FurnitureRecipeTest` 核对三种家具，全量 301 + 632 = 933 项。对照 `75239c172cec` 原 718 文件不变，仅增配方和解锁。共享与产物均为 1,539,478 字节，SHA-256 `f4212d0cbaa00d82c8a58e95365dbf27d980a3bfd8543c4ff6f892b81c55d399`。当时未开游戏或更新面板服，获得小麦后解锁、混用木板合成 1 桌待测。

## 玩家最终验收

2026-12-26 · 玩家确认实玩无问题，同意 [8.4.2](plan.md#第六组-表现战绩与交付) 通过。第六组 5/5，8.3、8.4 与阶段 8 完成，共 6/6 组、25/25 项。[8-R 四组优化](feedback.md#开发与验收) 12/12、[第四次反馈调整](feedback.md#第四次试玩反馈) 2/2 独立计数。

- **人工范围**　整体确认[集中复验清单](feedback.md#集中复验) 与[生存合成](#斗地主牌桌生存合成)，含三人两方各胜、排名与重启记账、手牌操作、两款游戏收起恢复、小麦解锁和合成。玩家未另报环境、各端散列或逐局分数。
- **自动证据**　[第六组](#第六组-表现战绩与交付) 与[优化后双桌联调](#8-r-第四组-中央出牌与整体验证) 记录双桌、重启与榜单。933 项构建和共享候选 `f4212d0cbaa0` 一致，散列只标识已核对的包。归档未另开局或重建。
- **存档**　保留[第三次](#第三次双机试玩)、[第四次](#第四次双机试玩)、[第五次](#第五次双机试玩) 试玩世界。后两份在 `run/trio/manual-8r-bcfb2e030600` 和 `run/trio/manual-8r-74fdeb790d61` 的 `server17/world`，复测用独立副本。阶段 7 朋友联机与面板服另计。
