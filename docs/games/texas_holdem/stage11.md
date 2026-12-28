# 阶段 11 · 德州扑克验证记录

[九组计划](plan.md) · [当前交接](../../../TASKS.md) · [规则与算例](rules.md)

## 第一组 牌组与发牌

2026-12-28 · Mac Apple Silicon，Gradle 8.8，JDK 17.0.21.1。分支 `feature/texas-holdem`，起点 `f3b8d99`。牌面与席序 `5768ba0`，整场、发牌与视图 `eae1aba`。[11.1.1～5](plan.md#第一组-牌组与发牌) 自动通过。当时 11.1 仍待第二组。

### 规则与样本

- **11.1.1**　[HoldemCard](../../../engine/src/main/java/dev/gameplat/engine/games/texasholdem/HoldemCard.java) 按 2 到 A 排序。对照斗地主 54 张牌的 ID 去掉双王，四花色各 13 张。拒绝双王、未知 ID、缺牌和重牌。用 Python 读取[牌面目录](../../../src/main/resources/assets/pekora_game_plat/textures/gui/doudizhu/cards)文件名和 PNG 头，52 张普通牌、双王、牌背和隐藏面均为 64×96。
- **11.1.2**　八席掩码 0～255 中至少两席的 247 种组合，以掩码为种子，反向加入后逐手对照每席两次坐庄。使用平台 `ChairOrder`，长桌椅号按图从 0 顺排。保留四色牌原角位映射和斗地主逆时针三席。种子 1101 分别跑 2～8 人两圈开手，逐手对照同种子快照、重新洗牌、余额与底池合计 1,000 × N。
- **11.1.3**　[开手测试](../../../engine/src/test/java/dev/gameplat/engine/games/texasholdem/HoldemMatchTest.java)以 4096 抽首庄，表内均为逻辑席号。各从庄左发两圈，正常扣盲后底池 30。单挑下一手大盲仅余 12 时底池 22。四人下一手两盲仅余 6、11 时底池 17。提前、重复或超过手数上限的续手均被拒绝。
- **11.1.4**　种子 1104 逐档核对 2～8 人底牌、烧牌、公共牌和余牌互斥且合计 52。八人河牌后分别是 16、3、5、28 张。翻牌前、翻牌后、转牌后提前封牌均不再消耗牌。下一手清空旧公共牌与烧牌。
- **11.1.5**　[视图测试](../../../engine/src/test/java/dev/gameplat/engine/games/texasholdem/HoldemDealTest.java)逐轮对照本人、对手和局外人，替换对手底牌、烧牌及未翻牌时本人和公开视图不变，翻出变更牌后才出现差异。错误座次、缺席、余额归零、负值、总额错误与溢出、牌序重复均拒绝。非法续手前后对照完整快照。自查时将读钟移至烧牌之前，新增取时失败后原状重试用例通过。

| 首手 | 庄 | 小盲 / 大盲 | 每圈发牌顺序 |
| --- | --- | --- | --- |
| 双人 | 51 | 51 / 9 | 9 → 51 |
| 四人甲乙丙丁 | 12 | 5 / 21 | 5 → 21 → 37 → 12 |
| 八人 | 80 | 79 / 78 | 79 → 78 → 77 → 76 → 75 → 74 → 73 → 80 |

**留给第二、三组**　[HoldemScenario](../../../engine/src/test/java/dev/gameplat/engine/games/texasholdem/HoldemScenario.java) 的 `FOUR`、`FOUR_PLAYER_DECK`、`Clock`、`snapshot` 复现[四人示例](README.md#一手完整牌例)。乙 10♥ 3♦，丁 10♠ 8♦。依次烧 5♠、5♣、5♦，翻 A♣ K♦ Q♠、J♥、2♣。125、500、950、1090 毫秒仅是测试取样值。下一组从丁行动开始，使用已扣盲的状态。当前以手工输入模拟分池后的结转余额，尚未验证下注、超时、收池条件或分池计算。

### 验证与审查

| 命令 | 实测与证据 |
| --- | --- |
| `./scripts/gradle17 --offline --console=plain :engine:test --tests 'dev.gameplat.engine.games.texasholdem.*'` | 4 → 9 → 14 → 16 项通过。日志在 `.local/checks/holdem-g1-f3b8d99/`，最终为 `final-targeted.log` |
| `python3 -B scripts/maintenance/verify.py engine` | 421 项实际执行，德州 16、四色牌 270、斗地主 89、其余 46。见 `.local/checks/20261228-184138-cc9b8028/` |
| `python3 -B scripts/maintenance/verify.py test` | 额外复测根工程 1,152 项，含包依赖检查。引擎 421 项复用上次结果。两工程均无失败或跳过。见 `.local/checks/20261228-184230-44e916af/`。两次回归各留 `gradle.log` 和 `result.json` |
| `python3 -B scripts/docs/check.py --compare 6e6cdb7` | 初次检查提示阶段记录缺少入口，已从计划链接并复检通过 |

**范围**　主 Agent 按 Bugbot 流程在本地审查第一组代码、测试和文档，最终差异未发现新的缺陷。对照 `javap -public`，`HoldemMatch` 公开构造只接收成员列表。固定牌例、测试时钟与完整快照对照留在测试源码，已查 `engine.jar` 未带入测试类。未改注册、协议、存档或任何旧游戏实现。未构建发布包、启动 Minecraft 或核对实际收包，暂无玩家反馈。首次试玩按第四组 T1 安排。

## 第二组 下注与计时

2026-12-28 · Mac Apple Silicon，沿用第一组 JDK 17 与 Gradle 8.8。基线 `2d8ca1e`，金额与动作 `99071f2`、四轮下注 `17a2b88`、计时和补测 `a04c4bc`。[11.1.6～10](plan.md#第二组-下注与计时) 自动通过，[11.1](../roadmap.md#阶段-11--德州扑克) 合计 10/10 项。

### 下注算例

| 任务 | 固定输入和实测 |
| --- | --- |
| 11.1.6 | [行动顺序](../../../engine/src/test/java/dev/gameplat/engine/games/texasholdem/HoldemBettingTest.java)覆盖双人庄先动、翻牌后非庄先动，四人隔空排座和中途剩两人，八席首轮 77 → 76 → 75 → 74 → 73 → 80 → 79 → 78。无人加注时大盲仍能过牌或加注，免费不能弃牌 |
| 11.1.7 | [金额](../../../engine/src/test/java/dev/gameplat/engine/games/texasholdem/betting/BetOptionsTest.java)对照小盲已付 10、跟到 60、底池 150。跟 50，快捷目标 100、160、260、1,000。半池再付 150，余 840。验证奇数向下取整、快捷值隐藏和去重。非法金额、溢出、越权及旧决定均拒绝。耗尽余额须显式提交全下 |
| 11.1.8 | [短码全下](../../../engine/src/test/java/dev/gameplat/engine/games/texasholdem/HoldemAllInTest.java)覆盖丁加到 60 后甲全下到 85，乙可加到 125，丁不能再加。累计到 99 仍禁加，到 100 可加到 140。五人同轮中已跟到 85 的席仍不能再加。翻牌首注全下 12 后，下一席可跟 12 或加到至少 32 |
| 11.1.9 | [第一组四人牌例](#规则与样本)走完四轮，底池 30 → 200 → 400，甲乙丙丁整手投入 60、160、20、160，仅乙丁争池。另测全桌弃至一席，原池 90，退 40，余 50 归唯一赢家，无烧牌或补牌。按 40、101、201、201 的整手投入复核弃牌者的 40 留池，101 全下后另两席仍可下注。三人全下 1,800、300、900 时退款 900，待分 2,100 |
| 11.1.10 | [计时](../../../engine/src/test/java/dev/gameplat/engine/games/texasholdem/HoldemTimingTest.java)用可控时钟阻塞发牌 60 秒、翻牌 35 秒，放行后各有完整 20 秒。19,999 毫秒可提交，20,000 毫秒起超时优先。先提交或先推进时钟均只执行一次。暂停冻结 12 秒、3 秒剩余时限，恢复后旧决定无效。无决定时无倒计时 |

**修正与复验**　短大盲 12，单挑小盲已投 10。复查发现跟注预览为补 2，实际跟到 20，多投 8 又被退款抵消，只看匹配底池 24 会漏检。强化 `shortBlindCostsTwoHeadsUpButNominalPriceRemainsWithTwoResponders` 后先复现实际 20、预期 12。改为按本席跟齐目标扣款，实测小盲投入 12、余额 1,976、原池 24、退款 0。原例和整套均复验通过。

### 组末证据与第三组交接

- 定向用 `./scripts/gradle17 --offline --console=plain :engine:test --tests 'dev.gameplat.engine.games.texasholdem.*'`。本组新增 30 项，合计 46 项通过。日志在 `.local/checks/holdem-g2-2d8ca1e/`，短大盲复现与修正为 `short-blind-repro.log`、`short-blind-fixed.log`，最终为 `clock-and-boundaries.log`。
- `python3 -B scripts/maintenance/verify.py engine` 实际执行 451 项，德州 46、四色牌 270、斗地主 89、其余 46。证据在 `.local/checks/20261228-185635-d82bc1ab/`。追加 `python3 -B scripts/maintenance/verify.py test` 实际执行根工程 1,152 项，引擎复用前次结果，见 `.local/checks/20261228-185720-a41d165e/`。各留 `gradle.log` 与 `result.json`，无失败或跳过。
- 主 Agent 按 Bugbot 技能在本地复核相对 `2d8ca1e` 的代码、测试与文档，修正后未发现其他缺陷。引擎 JAR 未含德州测试类。`python3 -B scripts/docs/check.py --compare 6e6cdb7` 通过。未改旧游戏、公共协议或存档。四色牌和斗地主保留原无解自动动作，德州可选择时始终按 20 秒处理，无选择时直接结束下注。
- [HoldemMatch](../../../engine/src/main/java/dev/gameplat/engine/games/texasholdem/HoldemMatch.java) 的 `finishDeal(handNumber, boardSize)` 由服务端在展示完毕时调用，无展示可立即放行。由服务端串行调用 `tick()`、`submit(...)`、`pause()`、`resume()`。尚未实现客户端确认弹窗、判定真人是否全部离席或实际收包。
- [BettingEnd](../../../engine/src/main/java/dev/gameplat/engine/games/texasholdem/betting/BettingEnd.java) 固定原始整手投入、未弃牌席、退款与匹配底池。仅剩一席时已确定收池人和金额，牌堆关闭。多人提前全下时保留牌堆，第三组先亮牌再发完，统一计算分池和实际入账。未运行 MC、生成发布包或获得玩家反馈。

## 第三组 比牌与整场

2026-12-28 · Mac Apple Silicon，JDK 17、Gradle 8.8，基线 `f953bb6`。最佳五张 `83ced9f`、分池 `a4cf53f`、摊牌和整场 `0fb8ece`。[11.2.1～5](plan.md#第三组-比牌与整场) 自动通过，[11.2](../roadmap.md#阶段-11--德州扑克) 完成。

### 比牌、分池与时间

| 任务 | 实测与后续复用 |
| --- | --- |
| 11.2.1 | [七张选五](../../../engine/src/test/java/dev/gameplat/engine/games/texasholdem/BestFiveTest.java)覆盖九种牌型、A 高低顺、绕接无效、双三条、三对、踢脚牌及使用零至两张底牌。种子 1121 的 5,000 组牌，各用[独立五张算法](../../../engine/src/test/java/dev/gameplat/engine/games/texasholdem/FiveCardOracle.java)枚举 21 种取法。实际五张、牌型与相邻样本强弱均通过。花色和第六张不破同分 |
| 11.2.2 | [整手测试](../../../engine/src/test/java/dev/gameplat/engine/games/texasholdem/HoldemSettlementTest.java)覆盖无人跟注时退 40、收 50，不补牌也不展示牌型。普通河牌最后一人过牌后同时亮牌。提前全下且无人能再选择时先亮牌，再按 3、1、1 补发。弃牌者能看摊牌，自己底牌仍保密。局外视图无底牌、摊牌、分池结果或成绩单 |
| 11.2.3 | [分池测试](../../../engine/src/test/java/dev/gameplat/engine/games/texasholdem/settlement/PotDivisionTest.java)覆盖弃牌投入跨层、单席独得、不同赢家、多个余数和每池重新从庄左发余数。[四人余数例](rules.md#四人示例--主池平分边池独赢)主池 343 分为甲 172、乙 171，乙另得边池 200。净变化依次 +71、+170、−201、−40。转牌和河牌仍能争边池时甲不提前亮牌 |
| 11.2.4 | [四人完整例](README.md#一手完整牌例)底池 30 → 200 → 400。乙丁各收 200，余额 940、1,040、980、1,040。第 2,999 毫秒仍是甲庄，3,000 毫秒乙坐庄，丙丁扣盲后余 970、1,020。[三人全下](rules.md#三人全下示例)丙退 900，甲四条得 900，乙葫芦得 1,200，无人出局。展示 4 秒，暂停冻结。另测两个边池展示 5 秒。分完归零或两圈结束时只开成绩单，不再扣盲 |

**退款复查**　只查手后余额会漏掉亮牌时的错误底池。补测先复现三人全下 3,000（应为 2,100）和翻牌加注后只剩一席争边池 480（应为 420）。改为下注结束时退回差额，同步扣减本轮及整手投入，`BettingEnd` 保留原始投入。最终只加分池所得，净变化仍含退款。两例及小盲 10 对大盲 8 自动退 2 均已复验。

### 11.2.5 整场模拟

[固定种子测试](../../../engine/src/test/java/dev/gameplat/engine/games/texasholdem/HoldemSimulationTest.java)每档 50 场，发牌种子为 `1_125_000 + 100 × N + i`，i 为 0～49，动作种子为其按位取反。每五场第一场优先过牌或跟注，其余按固定枚举顺序随机挑选合法动作与金额。2～8 人依次为 185、193、155、158、169、183、200 手，合计 350 场、1,243 手。254 场分完后有人归零，另 96 场满两圈。若两项同时满足，结束原因记为余额归零。

逐步核对各区共 52 张且无重牌、余额非负、总筹码守恒、单手与整场净变化合计为零、场长不超过 2N 手。每场上限 2,048 步，超限或断言失败报告人数、种子、手号和首个失败步骤。本轮没有失败或超限。

### 组末证据与第四组交接

- 定向命令 `./scripts/gradle17 --offline --console=plain :engine:test --tests 'dev.gameplat.engine.games.texasholdem.*'`。新增 24 项，合计 70 项通过。`.local/checks/holdem-g3-f953bb6/` 保留 `refund-before-showdown-repro.log`、`refund-before-showdown-fixed.log` 和 `final-rules.log`。
- `python3 -B scripts/maintenance/verify.py engine` 实际执行 475 项，德州 70、四色牌 270、斗地主 89、其余 46，见 `.local/checks/20261228-190855-3e76fd4e/`。`python3 -B scripts/maintenance/verify.py test` 实际执行根工程 1,152 项，复用引擎结果，见 `.local/checks/20261228-190941-4f4eb15d/`。两次均无失败或跳过，保留 `gradle.log` 和 `result.json`。引擎 JAR 未混入德州测试类。
- 主 Agent 按 Bugbot 流程本地复查相对 `f953bb6` 的代码、测试和文档，退款修正后未发现其他缺陷。`python3 -B scripts/docs/check.py --compare 6e6cdb7` 通过。四色牌和斗地主按单局判胜，德州跨手结转。两款旧游戏的结算逻辑保持不变。
- [HoldemMatch](../../../engine/src/main/java/dev/gameplat/engine/games/texasholdem/HoldemMatch.java) 在无人可选时每次时间前进的 `tick()` 最多补一轮牌。原型应先取摊牌视图，再按演示节奏推进。手间用 `resultRemainingMillis()`，末手入账时可读取 `finalScore()`，展示结束后参赛者视图才含成绩单。尚未接入 MC 或实测发包、存档和榜单。下一项为[第四组长桌动态原型](plan.md#第四组-长桌动态原型)，T1 未验收。

## 第四组 长桌动态原型

2026-12-28 · Mac Apple Silicon，Java 17.0.21.1、Gradle 8.8、Forge 47.4.28。起点 `0ac49d9`。场景与界面 `6d4bd44`，采图和手动入口 `208109a`。[11.3.1～4](plan.md#第四组-长桌动态原型) 自动检查通过，11.3.5 已通过 T1 玩家验收。

### 空间与时间样本

- 11.3.1 按[坐标表](interaction.md#t1-静态方案)检查四个方向、八席朝向、牌角、桌心、筹码与相邻桌走道。实机使用长轴东西向，三个坐姿经游戏椅和实际乘坐实体定位。相对地板的眼高实测 1.595 格，长边⑥俯角 18°、端位④和斜角⑦均为 16°。其余朝向仅做几何验证。
- 11.3.2 [固定分镜](../../../src/holdemScene/java/dev/gameplat/scene/holdem/Samples.java)以第三组双人四条、四人余数和多边池牌例为基础。八人按 100、200、300、300 投入，另四人弃牌。主池 400 由⑤⑥平分，边池 300 给⑥、200 给⑦。各组资格和金额用第三组实际比牌、分池逻辑核对。这里演示分池过程中的余额变化，正式规则仍一次入账。
- 11.3.3 [原型 HUD](../../../src/holdemScene/java/dev/gameplat/scene/holdem/Hud.java) 复用两款旧游戏的轨道、头像和世界视角。保留本人在下、跳过空椅。长名可悬停查看，获奖列表超长时省略。等待时不预选。金额栏、全下确认、多池展示与长桌机位仅用于德州，不改变旧游戏的输入或 5° 入座角。
- 11.3.4 首录 `g4a` 的文件检查虽通过，查看原图发现椅子间没有桌面。改用实体绘制后的世界视图，`g4b` 复现长边斜席牌角靠边、端位远牌难读。`g4c` 内移底牌、摊牌后增加按席号复示，逐帧检查桌布。最终 `g4d` 限制近席数字大小。13.2 秒同机位复拍检查了三视角，金色筹码移动时仍会短暂经过桌面牌上方，顶部公共牌与获奖金额持续可读。

| 时点 | 对照内容 |
| --- | --- |
| 双人 3.2、4.8 秒 | 满池到 60、再付 50、余 940。全下到 1,000、再付 990、余 0 |
| 八人 0～2 秒 | 庄左起两圈，每 92 毫秒发一张，飞行 460 毫秒。悬停本人头像显示姓名和投入 |
| 2～7.5 秒 | 跟注、弃牌、加注与全下。7 秒同时亮未弃牌的四席，收注 500 毫秒 |
| 8、10、12 秒 | 翻出 3、1、1 张牌。顶部从固定方向对照。单张翻面 460 毫秒 |
| 12.6、14.1、15.6 秒 | 主池和两个边池依次点亮，筹码移动各 1 秒。八人循环 17.6 秒，录像采到 16.8 秒。双人、四人、八人结果分别展示 3、4、5 秒 |

### 自动证据与试玩交接

- [复现命令与操作](../../common/development.md#德州长桌原型) · [临时素材与回退](../../common/assets.md#德州-t1-临时资源)。`PreviewTest` 3 项通过，见 `.local/checks/holdem-g4-0ac49d9/final-geometry.log`。采图工具单测 13 项通过，含新增 6 项。
- `python3 -B scripts/playtest/holdem.py g4d` 及追加 `--check` 通过。原图与摘要在 `run/automation/scenes/holdem-g4d/screenshots/` 和同级 `captures.json`。实测窗口、渲染目标和全部 257 张 PNG 原图均为 1920×1080，GUI 3、FOV 70、简中。三个机位输出 `long.mp4`、`end.mp4`、`corner.mp4`，各 85 帧、5 fps、17 秒。记录分镜时刻，不用于测实际游戏帧率。客户端已正常保存退出。
- `python3 -B scripts/playtest/scenes.py both holdemG4Final --deal` 及追加 `--check` 通过。四色牌和斗地主各 7 张原图及发牌时点核对通过，副本与同名日志在 `run/automation/scenes/`。两端均正常保存退出。
- `python3 -B scripts/maintenance/verify.py test` 实际执行根工程 1,152 项，复用引擎 475 项，见 `.local/checks/20261228-192511-d79c0029/`。同脚本 `build` 复用两套结果，见 `.local/checks/20261228-192518-b4f43208/`。正式 JAR 校验 824 类、255 资源，未含原型或测试类。主 Agent 本地按 Bugbot 流程复查本组代码、测试及文档，未发现待修缺陷。
- **11.3.5 已通过。** 已提供三段短片，按玩家要求以 `python3 -B scripts/playtest/holdem.py T1Player01 --play` 打开独立可见副本，日志确认坐在⑥。玩家反馈“试玩没问题，第四组验收通过”。可读性、比例和节奏沿用本轮版本，无调整项。日志确认正常保存退出。本组不验证真实下注、八真人联机、桌子放置碰撞、正式存档或战绩。

## 第五组 牌桌与会话

2026-12-28 · Mac Apple Silicon，Java 17、Forge 47.4.28。基线 `6ae3293`，T1 验收 `76a4c3f`，构建检查 `6800f19`，快照与会话 `f237f8a`，注册与基础玩法 `8b60b1e`，隔离驱动 `4e77b25`。[11.3.6～11](plan.md#第五组-牌桌与会话) 自动通过。仅用于测试，未发布。

### 放置、原席和存档

- **11.3.6**　使用真实桌物品，北向 5×3、东向 3×5。每轴检查下层与上层各 15 个障碍位置，60 次均拒绝放置，物品未消耗，无残块。每轴 15 次落桌，逐格射线命中、有碰撞、可查同一桌，生存拆除 15 次共掉落 15 张桌。另用模型与碰撞切片比对四向。旧方桌两轴仍以 (1,1) 为中心。
- **11.3.7**　四向八把实椅核对位置、偏航、归属与重复占座。单测覆盖邻桌混排、空椅间隔和反序入座。实机摆齐八椅，只坐两人时掩码 255，上限四手。房主等非房主准备才能开场，客端及服务端均禁止补位。
- **11.3.8**　B 缺椅时点 A 的椅子不能入座，补椅后点同一把已占用的椅子回到 B 原席。分池后再次离席，私人视图立即撤销，归位后座次、底牌和分池结果不变。C 中途不能入座或主动旁观。普通路人无管理项，模拟同队提供器与隔离服临时 OP 只能申请清空，无底牌或接替权，撤权即失效。旧两款接替包均未生效。直接确认无效，先申请再确认可清空。实测后 OP 名单为空。未接真实 FTB Teams。
- **11.3.10**　[快照 v1](../../common/architecture.md#德州联机边界) 在加注到 120 后原地读回，再等位于 (511,100,511) 的长桌自然卸载、重载四个区块。桌号、局号、八椅、牌序、下注决定与剩余时间一致。读回先暂停，坏档保留。末手结果回调只触发一次，读回不会重复通知。独立压力检查按 2～8 人各 150 场逐步读回，共 1,050 场、3,693 手，属临时检查，不计入 Gradle 项数。
- **11.3.11**　接入前查无 `texas_holdem` 冲突。统一注册 `texas_holdem_table`、房间行、管理与操作面板、榜单入口、渲染范围和工厂。独立服启动、三端握手及[协议 v1](../../compatibility/README.md#当前版本与升级)匹配通过。四色牌北向八椅与斗地主东向四椅均实测放桌、原席归位、让座和 C 接替，原操作者失去权限。两款保留原授权规则，德州整场绑定本人，不同步更改旧桌。

### 11.3.9 实收对照

按[联调命令](../../common/development.md#德州牌桌联调)先跑 `h5dev1`，复审后以 `h5dev2` 复测。最终四端日志在 `run/trio/<server、a、b、c>/automation-h5dev2/logs/latest.log`，构建控制台在 `.local/holdem-g5/h5dev2-*.log`。简体中文，三端画面 1920×1080，A、B 的 `screenshots/decision.png` 原图同尺寸。服务器打印 `[H5] PASS pair+trio+reload+clear`，三个客户端退出后以 `stop` 保存并停服。

| 接收者 | 本人底牌 | 可见摊牌席 | 河牌及结果 |
| --- | --- | --- | --- |
| 双人 A / B | 各 2 张 | 0、1 | 5 张公共牌，双方均收到池 80、退回 1,920、席 1 获 80 |
| 同桌路过 C | 0 张 | 无 | 5 张公共牌，无私人包、决定、结果或成绩单 |
| 三人 A / B / C | 各 2 张 | 0、1 | C 弃牌仍见 A、B 摊牌。三端均收到池 2,010、席 0 获 2,010，未公开 C 的底牌 |

首手庄家加至 960，对手全下至 1,000，庄家弃牌，不摊牌。第二手双方全下至 1,960 和 40。客户端将每个下注请求连发两次，只接受一次。联调从已解码的客户端状态取证，另用 [HoldemCodecTest](../../../src/test/java/dev/gameplat/common/game/texasholdem/network/HoldemCodecTest.java) 逐张核对原始编码，烧牌、未来牌和其他人的暗牌未写入。自动脚本经网络提交准备、开局和下注，旧桌接替与权限检查从服务端入口触发。未逐键试玩。

### 回归与复审

- 针对性运行根工程 `*Holdem*`、`*LongTable*`、`*TableMatchStorageTest`、`*TableRendererRegistrationTest` 和引擎 `*texasholdem*`。首轮完整回归 `python3 -B scripts/maintenance/verify.py test` 通过，引擎 478 项、根工程 1,178 项。
- 本地按 Bugbot 流程检查代码、测试、新资源、联调驱动和文档。修复桌心原地重读后仍坐原椅时点桌只展开、不恢复的问题，补测逐人确认前无私牌、到齐恢复及旧凭据失效。拒绝夹带多余席号或金额的请求。首次独立构建发现包边界测试误扫普通目录中的客户端驱动，改用本轮两个工程的实际编译输出，保留全部断言。复审无遗留阻塞项。
- `python3 -B scripts/maintenance/verify.py fresh` 在 `.local/checks/20261228-195028-29a0c45d` 独立执行引擎 478 项、根工程 1,179 项，合计 1,657 项，无失败或跳过。`python3 -B scripts/maintenance/verify.py build` 在 `.local/checks/20261228-195141-75066b3b` 复用引擎结果并重跑根工程。两包同为 857 个类、260 份资源、265 对语言键，SHA-256 均为 `697db2bb4e7d88a697e729b90ff26cf54bd6f723cd7c797f07c2308b6a7578ec`。无 T1 原型及联调类。
- [基础界面和模型](../../common/assets.md#德州第五组基础资源)只供联调。真人操作手感、完整摊牌表现、筹码动画和 T2 留到第六组，陪玩与掉线托管留到第七组，永久战绩与五个停服重启节点留到第八组。未使用玩家世界或面板服。
