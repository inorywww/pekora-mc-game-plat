# Pekora Game Plat 详细开发计划

2026-12-15 · 计划基线 · 实际验收见进度表

**第一次可玩交付在阶段 4。** 两人从不同客户端进入同一个世界，坐在一张桌子旁完成原创四色牌对局，能续局、结算并重开。先用简易界面验证玩法，待联机和存档可靠后再集中制作美术。

[PROGRESS.md](PROGRESS.md) 记录实际进度和验收结果。本计划按相同编号列出执行步骤。按[分组约定](AGENTS.md#按组开发)默认一次一个功能组，未分组时一次一项，用户指定范围优先。组内针对性验证，组末统一回归、审查和更新[看板](TASKS.md)。对应任务及验收通过后才勾选父项，整阶段验收通过后再勾选进度表。产品决定见 [讨论清单](DISCUSSIONS.md)，技术边界见 [工程架构](docs/common/architecture.md)，操作体验见 [玩法设计](docs/common/gameplay.md)。各阶段在参考项目 MChjong 中可借鉴的代码见 [MChjong 可借鉴代码索引](docs/common/mchjong.md)，仅供借鉴，是否采用自行判断，拿不准时询问用户。

四色牌转入维护，阶段 7 已按[朋友自用范围](docs/compatibility/stage7.md#朋友自用验收结论)通过。2026-12-26 [斗地主六组计划](docs/games/doudizhu/plan.md#开发与验收) 25/25 项通过，[8-R 四组优化](docs/games/doudizhu/feedback.md)单独计数。[玩家最终验收](docs/games/doudizhu/stage8.md#玩家最终验收)已归档。[两款游戏计时专项](#两款游戏计时专项)已通过玩家验收。[阶段 9 设计](DISCUSSIONS.md#阶段-9-内置-ai-与车万女仆)已确认，[六组开发与验收](docs/common/ai_plan.md)已完成 26/26 项。[普通电脑试玩](docs/common/verification.md#阶段-9-玩家试玩)及[9.4.4 玩家最终验收](docs/common/verification.md#阶段-9-最终验收)通过。

## 如何安排工作

| 阶段 | 交付节点 | 验证重点 |
| --- | --- | --- |
| 1～3 | 可联机的桌游房间 | 从启动游戏到两名玩家入座准备 |
| 4 | 第一款可玩的游戏 | 先完成一局，再验证断线、替补和结算 |
| 5～7 | 可以交给朋友试玩的版本 | 立体桌面、主题资源与 Windows 整合包联调 |
| 8～9 | 第二款游戏和单人陪玩 | 卡牌组件能否复用，普通 AI 和女仆能否独立接入 |
| 10～14 | 德州扑克、麻将、棋盘和经营玩法 | 逐款验证新机制，持续回测已有游戏 |

阶段 7 已按朋友自用范围验收，实测版本见[兼容性指南](docs/compatibility/README.md)。2026-12-27 调整后续顺序，保留原编号。先做阶段 11 德州扑克，再推进阶段 12、13 的两套麻将规则，阶段 10 飞行棋和阶段 14 中世纪地产棋排在其后。每个阶段从可演示的小任务开始，不预设发布日期。

## 按阶段查找

| 范围 | 计划和验收 |
| --- | --- |
| 1～3 公共平台 | [开发任务](docs/common/plan.md) · [验收](docs/common/verification.md) |
| 4～6 四色牌 | [按阶段查开发与验收](docs/games/color_cards/README.md#计划与验收)，包含专项重构 R、实服反馈 F、[转盘专项 W](#四色牌转盘专项)与[游玩反馈优化 GF](#四色牌游玩反馈优化) |
| 7 整合包 | [朋友自用范围与原任务](docs/compatibility/plan.md) · [验收通过及未测范围](docs/compatibility/stage7.md#朋友自用验收结论) |
| 8 斗地主 | [规则与讨论](docs/games/doudizhu/README.md) · [六组任务与验收](docs/games/doudizhu/plan.md#开发与验收) |
| 四色牌与斗地主维护 | [两款游戏计时专项](#两款游戏计时专项)，自动操作可点击，未点击等 3 秒，公开展示统一为 1、2、3 秒 |
| 9 内置 AI 与车万女仆 | [9.1～9.4 父项](docs/games/roadmap.md#阶段-9--内置-ai-与车万女仆) · [六组 26 项](docs/common/ai_plan.md) · [最新验收记录](docs/common/verification.md#阶段-9-最终验收) |
| 10～14 后续玩法 | [德州扑克讨论](docs/games/texas_holdem/README.md) · [后续游戏路线](docs/games/roadmap.md#第四部分--扩展游戏类型) |

## 平台优化专项

[专项决定](DISCUSSIONS.md#平台优化决定) · 德州扑克开发前执行，保留原游戏阶段编号。先做 P6 的文档整理 D1～D3，再做 P1～P5、P6 余项和 P7。分组编号代表范围，分项计划与验收另计。

- [ ] P1 游戏注册与公共逻辑解耦。开局、存档与渲染按游戏选择实现。
- [ ] P2 桌型与座位布局。分离桌面尺寸、物理椅位、参与人数及行动顺序。
- [ ] P3 公共界面、输入与跨游戏交互规范。
- [ ] P4 固定场景、实机截图与独立服联调工具。
- [ ] P5 动画时序、事件与可复用特效。
- [ ] P6 [文档整理](docs/common/documentation_plan.md)、构建流程与临时文件管理。三项分别验收。
- [ ] P7 综合回归、独立服联调、审查与最终人工验收。

## 两款游戏报单与四色牌雷暴

[三组计划与验证](docs/games/color_cards/plans/last-card-storm.md)，独立于已验收的 CF。

- [x] CR1 两款游戏中下方报单和桌面数字立牌，[开发自验通过](docs/games/color_cards/plans/last-card-storm.md#cr1-自验记录)。
- [x] CR2 四色牌雷暴、跳过确认和两款游戏圆环与顶牌布局，[开发自验通过](docs/games/color_cards/plans/last-card-storm.md#cr2-自验记录)。
- [ ] CR3 [综合回归与审查](docs/games/color_cards/plans/last-card-storm.md#cr3-综合回归与审查)通过，待玩家反馈。[两款游戏入座视角](docs/games/color_cards/plans/last-card-storm.md#两款游戏入座视角)调整已单独完成回归。

## 四色牌实服反馈与两款牌局读条

2026-12-28 · [CF 五组计划](docs/games/color_cards/plans/live-feedback.md)完成 20/20 项。CF1 已复查两款游戏重开，CF2 已修复四色牌光影雷暴，CF3 已完成两款报单、女仆头像和四色牌留印，CF4 已统一读条与结算交互，CF5 已完成本地回归、审查和玩家验收。与已归档的实服反馈 F、GF 和计时专项分别计数。

- [x] CF1 普通开局与补位。准备面板点击位置修复、退席与重开[自验通过](docs/games/color_cards/plans/live-feedback.md#cf1-自验记录)。
- [x] CF2 光影下的雷暴。无光影、定制 Photon 低预设、切换和故障回退[自验通过](docs/games/color_cards/plans/live-feedback.md#cf2-自验记录)。Windows 玩家实测见 [CF5.2 Windows 光影复测](docs/games/color_cards/plans/live-feedback.md#cf52-windows-光影复测)。
- [x] CF3 报单与跳过提示。两款头顶金色「1」、斗地主女仆头像与结算名、四色牌席前禁止图标[自验通过](docs/games/color_cards/plans/live-feedback.md#cf3-自验记录)。
- [x] CF4 两款游戏的个人读条。[开发自验通过](docs/games/color_cards/plans/live-feedback.md#cf4-自验记录)。统一平滑进度、自动操作手牌灰化及金色按钮，自动条在手牌上方，常规条在屏幕底边。斗地主结算整体淡入缩放。
- [x] CF5 [本地综合回归、联调和审查](docs/games/color_cards/plans/live-feedback.md#cf5-自验记录)已通过。[CF5.4 玩家验收](docs/games/color_cards/plans/live-feedback.md#cf54-玩家最终验收)和 [CF5.2 Windows 光影复测](docs/games/color_cards/plans/live-feedback.md#cf52-windows-光影复测)均已通过。

## 四色牌游玩反馈优化

[设计 39/39 已确认](docs/games/color_cards/decisions.md#游玩反馈优化) · [八阶段详细任务](docs/games/color_cards/plans/game-feel.md) · [当前交接](TASKS.md#当前计划--四色牌游玩反馈)。本专项每阶段一个开发组，验收 48/48 项。F-G 音效随对应动作开发，保留原路线图阶段号。

- [x] GF1 移除主动旁观（7 项）。[自动验证与三端联调](docs/games/color_cards/history/game-feel.md#gf1-移除主动旁观)通过。保留查房、归位、局外管理和附近公开桌面。
- [x] GF2 手牌操作与声音基础（6 项）。[三段样音已确认，手牌、出牌回执与分端混音自动验证通过](docs/games/color_cards/history/game-feel.md#gf2-手牌操作与声音基础)。
- [x] GF3 卡牌运动与发牌（6 项）。[本人离手、组合落点、分档收牌、开局与回收通过自动验证和三端联调](docs/games/color_cards/history/game-feel.md#gf3-卡牌运动与发牌)。
- [x] GF4 普通功能牌（4 项）。[主动反转、跳过、变色与清空通过自动验证和三端联调](docs/games/color_cards/history/game-feel.md#gf4-普通功能牌)。
- [x] GF5 惩罚与反制（6 项）。[叠加、反弹、转移、接受及汽水优先结算通过自动验证和三端联调](docs/games/color_cards/history/game-feel.md#gf5-惩罚与反制)。
- [x] GF6 转盘与闪电（8 项）。[转盘停针、露天雷云、两批发牌与中断恢复通过自动验证和三端联调](docs/games/color_cards/history/game-feel.md#gf6-转盘与闪电)。
- [x] GF7 报单与胜利（5 项）。[金色折角、末手重拍、四色折纸皇冠、烟花和成绩单通过自动验证和三端联调](docs/games/color_cards/history/game-feel.md#gf7-报单与胜利)。
- [x] GF8 综合回归与验收（6 项）。[GF8.1～5 独立服、兼容、画面、声音与审查](docs/games/color_cards/history/game-feel.md#gf8-综合回归与验收)完成。[GF8.6 玩家最终验收](docs/games/color_cards/history/game-feel.md#gf86-玩家最终验收)通过。

### GF8 试玩调整

[六组详细任务与验收](docs/games/color_cards/plans/game-feel.md#gf8-试玩调整六组计划) · 已完成 R1～R5，进度 24/24。前五组共 24 个开发与自验子项，独立跟踪。R6 及 R7 的最终复验共用 GF8.6，原验收总数仍为 48 项。

| 顺序 | 交付范围 | 完成条件 |
| --- | --- | --- |
| [GF8-R1](docs/games/color_cards/plans/game-feel.md#gf8-r1-界面与女仆头像) | 界面与女仆头像 | 按钮去投影、头像一致、自动操作灰化和牌距[自验通过](docs/games/color_cards/history/game-feel.md#gf8-r1-界面与女仆头像) |
| [GF8-R2](docs/games/color_cards/plans/game-feel.md#gf8-r2-动画节奏与普通功能牌) | 动画节奏与普通功能牌 | 反转、跳过、变色和清空[自验通过](docs/games/color_cards/history/game-feel.md#gf8-r2-动画节奏与普通功能牌)，操作时限不变 |
| [GF8-R3](docs/games/color_cards/plans/game-feel.md#gf8-r3-惩罚与反制) | 叠加、反弹、转移和接受 | 张数、方向、目标和实际发牌[自验通过](docs/games/color_cards/history/game-feel.md#gf8-r3-惩罚与反制) |
| [GF8-R4](docs/games/color_cards/plans/game-feel.md#gf8-r4-转盘与闪电) | 转盘精修、B+C 闪电 | 两批发牌正确，连续演出至多一次 C 档，[自验通过](docs/games/color_cards/history/game-feel.md#gf8-r4-转盘与闪电) |
| [GF8-R5](docs/games/color_cards/plans/game-feel.md#gf8-r5-综合自验与审查) | 干净构建、独立服联调、画面和音效回归 | [综合自验、修复复测与审查通过](docs/games/color_cards/history/game-feel.md#gf8-r5-综合自验与审查) |
| [GF8-R6](docs/games/color_cards/plans/game-feel.md#gf8-r6-最终人工验收) | 带车万女仆的单客户端复验 | [已试玩并退出](docs/games/color_cards/history/game-feel.md#gf8-r6-最终人工验收)，三项反馈转 R7 |

### GF8-R7 三组计划

[原桌八席](docs/games/color_cards/history/game-feel.md#原桌八席)在 R7.2 与 R7.3 之间一次完成，人数与斜角椅纳入综合回归，原计划不增组。

[已确认的设计与自然雷暴调整](docs/games/color_cards/decisions.md#gf8-r7-结算名变色与雷暴) · [详细任务与验收](docs/games/color_cards/plans/game-feel.md#gf8-r7-三组计划)。三组开发与自验 18/18 项通过。[原桌八席与第三组综合回归](docs/games/color_cards/history/game-feel.md#gf8-r73-综合回归)已复查，GF8.6 已通过玩家验收。

| 顺序 | 交付范围 | 完成条件 |
| --- | --- | --- |
| [GF8-R7.1](docs/games/color_cards/plans/game-feel.md#第一组-结算与变色) | 结算与变色 | [6/6 项自验通过](docs/games/color_cards/history/game-feel.md#gf8-r71-结算与变色)。女仆只显示原名，四种选色动作、声音各自可辨，试选仅本人可见可听 |
| [GF8-R7.2](docs/games/color_cards/plans/game-feel.md#第二组-持续雷暴与落雷) | 持续雷暴与落雷 | [7/7 项自验通过](docs/games/color_cards/history/game-feel.md#gf8-r72-分档雷暴与云内闪电)。本桌专属的头顶积云、云影与分档天色，传递不变晴，高威力出现云内细闪。保留公开落雷和两批发牌时序 |
| [GF8-R7.3](docs/games/color_cards/plans/game-feel.md#第三组-综合回归与最终验收) | 综合回归与最终验收 | 干净构建、独立服联调、画面与性能自验、审查和 GF8.6 玩家最终验收均通过。含[八席界面与转盘复验](docs/games/color_cards/history/game-feel.md#八席界面与转盘复验) |

## 四色牌转盘专项

2026-12-26 · [玩法 7/7、动画 2/2 已确认](docs/games/color_cards/decisions.md#转盘与汽水)。[三组详细任务](docs/games/color_cards/plans/wheel.md)自动验收 21/21 项，总计 22/22 项，玩家验收通过。W 独立计数。新开局与原桌重开使用转盘，旧局保留护盾。

- [x] W1 [规则与存档](docs/games/color_cards/history/wheel.md#第一组--规则与存档)（W-01～08）。区分两版护盾旧局和转盘新局，验证八个落点、末牌直接胜、首版 3.5 秒转盘与后续 2 秒汽水，重载不重复发牌。
- [x] W2 [联机与客户端表现](docs/games/color_cards/history/wheel.md#第二组--联机与客户端表现)（W-09～17）。按席位分批同步，切换新开局入口，完成操作权限、转盘牌面、旁观同步、桌面动画、手牌与音效。
- [x] W3 [综合回归和独立服联调](docs/games/color_cards/history/wheel.md#第三组--自动回归与独立服)（W-18～21）通过，[W-22 玩家验收通过](docs/games/color_cards/history/wheel.md#玩家最终验收)。

## 两款游戏计时专项

2026-12-26 · [五项设计](DISCUSSIONS.md#两款游戏的自动过牌)已确认，[共同规则](docs/common/gameplay.md#自动操作与公开展示)为验收依据。以下四组按 T1、T2 规则，T3 交互，T4 恢复与联机验收推进，独立于四色牌实服反馈、斗地主阶段 8 和阶段 9 的验收计数。保留原有真人决策时限与默认动作。

**验收 8/8 项。** 四组均已通过[自动回归、独立服联调和玩家验收](docs/common/verification.md#两款游戏计时专项)。

### T1 斗地主

- [x] T1.1 从跟牌操作应开放时开始，每个无解席有 3 秒可直接点「不要」。覆盖点击、到期和重复请求。普通出牌后连续两席无解且都未点击时，第 4 秒和第 7 秒分别过牌，第 7 秒即可重新领出。能拆牌或只能炸时仍给 40 秒。
- [x] T1.2 统一叫抢、发牌、亮底、加倍、出牌、过牌和结算展示。普通过牌提示不阻塞下家，非末手炸弹后两席无解且未点击共 8 秒，王炸 2 秒后直接重新领出，末手只走一次 2 秒结算。用旧局验证原 2.5 秒王炸过渡和旧连续自动过牌可续计。

### T2 四色牌

- [x] T2.1 把无牌自动摸一张、无法摸牌时的空过、双人反转无奖励单牌改为执行前等待。检查首牌、选色、跨洗牌、整轮僵局和按钮提前提交，手牌、牌堆和连续空过计数只在执行时更新一次。
- [x] T2.2 无反制时延后接受普通惩罚或汽水。汽水罚摸后重新判断，若能反制给足 15 秒，仍无解则另等 3 秒。合并同席连续公开效果，验证普通罚摸不分张数和接受方式均展示 2 秒。旧局已经执行的摸牌、罚摸与牌效不得重放。

### T3 公开计时与本人操作

- [x] T3.1 对照有牌、无牌两种局面的实际同步内容。对手和有权旁观者看到相同的行动提示和对应正常时限的进度。检查阶段、手牌数、牌堆数、桌面动画与声音，执行前不透露自动时限或结果。
- [x] T3.2 仅本席显示一个居中的动作按钮和 3 秒进度条，直接显示指针，无秒数文案。点击立即执行，不按查看键也能操作。检查普通等待、预选、背包、聊天、收起和按键跨回合，保留其他场景的输入行为。

### T4 恢复与联机验收

- [x] T4.1 覆盖到期前后、点击与到期同刻、旧请求、断线、归位、换人、暂停、读档与拆桌。剩余时间续计，旧请求失效，不重复执行或结算。用旧存档副本核对两款游戏的过渡和已处理事件。
- [x] T4.2 两款游戏分别回归并在独立服用实际客户端复验。对照本人和对手视角，核对实际按钮、提前点击、连续无解、正常倒计时、整局与重开，记录玩家对等待及动画节奏的反馈。AI 接入后的交叉验证归[阶段 9](docs/games/roadmap.md#阶段-9--内置-ai-与车万女仆)。

## 阶段收尾

每次交付在 [进度表](PROGRESS.md) 留下对应阶段号、已通过的场景、测试环境、失败复现条件与下一步。新增玩法至少回测一个已有玩法。更改存档格式时，另用旧存档副本验证加载和升级，保留原件。若规则或架构发生变化，同步更新相关设计文档。
