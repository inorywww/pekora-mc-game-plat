# Pekora Game Plat 详细开发计划

2026-12-15 · 计划基线。[当前执行与交接](TASKS.md#当前步骤与交接) · [实际进度](PROGRESS.md#现在到哪了) · [设计决定](DISCUSSIONS.md) · [平台优化专项](#平台优化专项)

## 如何安排工作

按[分组约定](AGENTS.md#按组开发)执行。组内先做可单独验证的小任务，再集成与回归。产品决定、开发自验和玩家验收分别记录。以下清单保留原编号，阶段状态和独立专项计数见进度表。

| 阶段 | 交付节点 | 验证重点 |
| --- | --- | --- |
| 1～3 | 可联机的桌游房间 | 从启动游戏到两名玩家入座准备 |
| 4 | 第一款可玩的游戏 | 先完成一局，再验证断线、替补和结算 |
| 5～7 | 可以交给朋友试玩的版本 | 立体桌面、主题资源与 Windows 整合包联调 |
| 8～9 | 第二款游戏和单人陪玩 | 卡牌组件能否复用，普通 AI 和女仆能否独立接入 |
| 11 | [德州扑克九组开发与验收](docs/games/texas_holdem/plan.md) | 先验证下注与分池，再做长桌原型、联机、陪玩、续局和净收益榜 |
| 12、13、10、14 | 麻将、棋盘和经营玩法 | 逐款验证新机制，持续回测已有游戏 |

2026-12-27 调整后续游戏顺序，2026-12-28 平台优化已合入主线。2026-12-29 [阶段 11 已验收](docs/games/texas_holdem/stage11.md#玩家最终验收)，日麻与川麻先后待定，再推进阶段 10、14。每个阶段从可演示的任务开始，不预设发布日期。

## 按阶段查找

| 范围 | 计划和验收 |
| --- | --- |
| 1～3 公共平台 | [开发任务](docs/common/plan.md) · [验收](docs/common/verification.md) |
| 4～6 四色牌 | [按阶段查开发与验收](docs/games/color_cards/README.md#计划与验收)，包含专项重构 R、实服反馈 F、[转盘专项 W](#四色牌转盘专项)与[游玩反馈优化 GF](#四色牌游玩反馈优化) |
| 7 整合包 | [朋友自用范围与原任务](docs/compatibility/plan.md) · [验收通过及未测范围](docs/compatibility/stage7.md#朋友自用验收结论) |
| 8 斗地主 | [六组任务与验收](docs/games/doudizhu/plan.md#开发与验收) · [8-R 四组优化](docs/games/doudizhu/feedback.md#开发与验收)独立计数，集中复验归 8.4.2 |
| 9 陪玩 | [9.1～9.4 父项](docs/games/roadmap.md#阶段-9--内置-ai-与车万女仆) · [六组计划](docs/common/ai_plan.md) |
| 维护专项 | [计时 T](#两款游戏计时专项) · [转盘 W](#四色牌转盘专项) · [游玩反馈 GF](#四色牌游玩反馈优化) · [实服反馈 CF](#四色牌实服反馈与两款牌局读条) · [报单与雷暴 CR](#两款游戏报单与四色牌雷暴) |
| 11 德州扑克 | [完整设计](docs/games/texas_holdem/README.md) · [九组 50 项任务](docs/games/texas_holdem/plan.md#分组与依赖) · [四次玩家试玩](docs/games/texas_holdem/plan.md#四次玩家试玩与验收) |
| 德州体验专项 | [正式开发计划与依赖](docs/games/texas_holdem/experience.md#分组与依赖) · [设计确认](docs/games/texas_holdem/README.md#新手上手与牌局反馈讨论清单) · [T5-A～T5-C 隔离验证与 T5-D 最终实服游玩验收](docs/games/texas_holdem/experience.md#第-5-组验证第一次能独立玩完) · [执行记录](docs/games/texas_holdem/experience.md#执行记录)。五组 58 项，独立于阶段 11 |
| 后续玩法 | [后续游戏路线](docs/games/roadmap.md#第四部分--扩展游戏类型) |

## 平台优化专项

[专项决定](DISCUSSIONS.md#平台优化决定) · 德州扑克开发前执行，保留原游戏阶段编号。先做 P6 的文档整理 D1～D5，再做 P1～P5、P6 余项和 P7。分组编号代表范围，分项计划与验收另计。

- [x] [P1 游戏注册与公共逻辑解耦](docs/common/verification.md#p1-游戏注册与公共逻辑解耦)。开局、存档与渲染按游戏选择实现，3/3 项。
- [x] [P2 桌型与座位布局](docs/common/verification.md#p2-桌型与座位布局)。分离桌面尺寸、物理椅位、参与人数及行动顺序，3/3 项。
- [x] [P3 公共界面、输入与跨游戏交互规范](docs/common/verification.md#p3-公共界面输入与跨游戏交互规范)。共用焦点保护、展示层选择与房间榜单隔离，3/3 项。
- [x] [P4 固定场景、实机截图与独立服联调工具](docs/common/verification.md#p4-固定场景实机截图与独立服联调工具)。两款游戏固定机位、原图校验与独立服重启复验，3/3 项。
- [x] [P5 动画时序、事件与可复用特效](docs/common/verification.md#p5-动画时序事件与可复用特效)。发牌时钟、事件去重、飞牌与报单复用，3/3 项。
- [x] P6 [文档整理](docs/common/documentation_plan.md#d5-核对记录)、[构建流程与临时文件管理](docs/common/verification.md#p6-构建流程与临时文件管理)。三项分别验收，3/3 项。
- [x] P7 [综合回归、独立服联调、审查与最终人工验收](docs/common/verification.md#p7-综合回归与最终验收)。两款游戏均通过[玩家验收](docs/common/verification.md#p74-玩家最终体验)，4/4 项。

## 两款游戏报单与四色牌雷暴

[三组计划与验证](docs/games/color_cards/plans/last-card-storm.md)。CR 与 CF 独立计数。

- [x] CR1 两款游戏的报单通知与桌面数字立牌。
- [x] CR2 雷暴与跳过确认、两款游戏的圆环和顶牌。
- [x] CR3 [综合回归与审查](docs/games/color_cards/plans/last-card-storm.md#cr3-综合回归与审查)与[CR3.4 玩家试玩](docs/games/color_cards/plans/last-card-storm.md#cr34-玩家试玩)均已通过。

## 四色牌实服反馈与两款牌局读条

2026-12-28 · [CF 详细任务和分组证据](docs/games/color_cards/plans/live-feedback.md)。原头顶报单为当时方案，后续调整见 CR1。

- [x] CF1 普通开局与补位。
- [x] CF2 光影下的雷暴。
- [x] CF3 报单、跳过提示、女仆头像与结算名称。
- [x] CF4 个人读条与结算交互。
- [x] CF5 回归、联调、审查、Windows 光影复测与玩家验收。

## 四色牌游玩反馈优化

[首版设计](docs/games/color_cards/decisions.md#游玩反馈优化) · [八组任务](docs/games/color_cards/plans/game-feel.md) · [按组查证据](docs/games/color_cards/README.md#计划与验收)。F-G 音效随对应动作开发。

- [x] GF1 移除主动旁观（7 项）。
- [x] GF2 手牌操作与声音基础（6 项）。
- [x] GF3 卡牌运动与发牌（6 项）。
- [x] GF4 普通功能牌（4 项）。
- [x] GF5 惩罚与反制（6 项）。
- [x] GF6 转盘与闪电（8 项）。
- [x] GF7 报单与胜利（5 项）。
- [x] GF8 综合回归与验收（6 项）。

### GF8 试玩调整

[原六组](docs/games/color_cards/plans/game-feel.md#gf8-试玩调整六组计划)中 GF8-R1～R5 共 24 项自验，覆盖界面、功能牌、惩罚、转盘雷暴和综合回归。[GF8-R6 试玩](docs/games/color_cards/history/game-feel.md#gf8-r6-最终人工验收)的三项反馈转入 R7。

### GF8-R7 三组计划

[GF8-R7.1 结算与变色](docs/games/color_cards/history/game-feel.md#gf8-r71-结算与变色)、[GF8-R7.2 雷暴](docs/games/color_cards/history/game-feel.md#gf8-r72-分档雷暴与云内闪电)、[GF8-R7.3 综合回归](docs/games/color_cards/history/game-feel.md#gf8-r73-综合回归)共 18 项自验。[原桌八席](docs/games/color_cards/history/game-feel.md#原桌八席)在后两组之间完成，不增组。R6、R7 共用 [GF8.6 玩家验收](docs/games/color_cards/history/game-feel.md#gf86-玩家最终验收)。

## 四色牌转盘专项

2026-12-26 · [W-01～22 三组任务](docs/games/color_cards/plans/wheel.md)。[验收记录](docs/games/color_cards/history/wheel.md)保留各次停针时长和发牌顺序。

- [x] W1 规则、旧局兼容与存档（W-01～08）。
- [x] W2 按席同步、操作、桌面与音效（W-09～17）。
- [x] W3 综合回归、联调与玩家确认（W-18～22）。

## 两款游戏计时专项

2026-12-26 · 保留原八项验收场景。历史牌效与时限仅用于对应版本复验。查阅[公共计时约定](docs/common/gameplay.md#自动操作与公开展示)和[分版验收证据](docs/common/verification.md#两款游戏计时专项)。

### T1 斗地主

- [x] T1.1 无解时可点「不要」。覆盖到期、重复请求、连续两席以及可拆牌或只可炸的情况。
- [x] T1.2 叫抢至结算的展示顺序，含炸弹、王炸、末手和旧过渡续计。

### T2 四色牌

- [x] T2.1 自动摸牌、空过与反转奖励，覆盖洗牌、僵局和提前提交。
- [x] T2.2 无反制时等待，检查旧局汽水结算后再判定、同席连续效果和防重播。

### T3 公开计时与本人操作

- [x] T3.1 比较有牌和无牌时的同步内容，结果执行前不泄漏私牌信息。
- [x] T3.2 本席动作按钮与读条，覆盖预选、背包、聊天、收起和跨回合按键。

### T4 恢复与联机验收

- [x] T4.1 到期边界、旧请求、断线、归位、换人、暂停、读档、拆桌和旧存档副本。
- [x] T4.2 两款游戏双视角联调、提前点击、连续无解、正常倒计时、整局重开和玩家反馈。AI 交叉验证归阶段 9。

## 阶段收尾

新增玩法至少回测一款已有玩法。改动存档格式要保留原件，用旧存档副本验证加载和升级。按[文档归属](AGENTS.md#文档归属)归档证据并更新状态。
