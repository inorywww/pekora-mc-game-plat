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
