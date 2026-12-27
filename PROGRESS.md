# Pekora Game Plat 开发进度

更新于 2026-12-28 · 核心设计 7/7 已确认。阶段 1～9 已通过验收，阶段 7 按朋友自用范围归档。两款游戏计时专项和四色牌转盘专项均已通过玩家验收。[阶段 9 最终验收](docs/common/verification.md#阶段-9-最终验收)通过。[四色牌游玩反馈](docs/games/color_cards/plans/game-feel.md)已完成全部 8 个阶段，[GF8.6 玩家最终验收](docs/games/color_cards/history/game-feel.md#gf86-玩家最终验收)通过。[CF 实服反馈与读条计划](docs/games/color_cards/plans/live-feedback.md)已通过验收。[CR3.4](docs/games/color_cards/plans/last-card-storm.md#cr34-玩家试玩)另待玩家反馈。德州暂缓在 11-C，先推进[平台优化专项](DEVELOPMENT_PLAN.md#平台优化专项)。

要按步骤推进某一阶段，请查看 [详细开发计划](DEVELOPMENT_PLAN.md)。两份文档共用阶段编号。

**查看正在做哪一步，请打开 [当前任务看板](TASKS.md)。** 本文件记录阶段进度、正式验收、实测结果和仓库状态。看板记录当前组、验证状态、阻塞和续接点。

## 现在到哪了

| 方向 | 当前状态 | 记录与下一步 |
| --- | --- | --- |
| 阶段 1～3 · 平台 | 通过 | [环境、桌椅、房间](docs/common/verification.md) |
| 阶段 4～6 · 四色牌 | 通过，转入维护 | [按阶段查验收](docs/games/color_cards/README.md#计划与验收) |
| 实服反馈 | 5/5 组，24/24 项 | [调优版回归](docs/games/color_cards/history/feedback.md#过渡时间调优)，实际节奏待确认 |
| 阶段 7 · 朋友联机 | 已通过，朋友自用范围 | 2026-12-27 [玩家确认通过](docs/compatibility/stage7.md#朋友自用验收结论)。原逐项记录保留 10/30，12 项合并、8 项暂缓 |
| 阶段 8 · 斗地主 | 已通过，6/6 组 | [六组计划](docs/games/doudizhu/plan.md#开发与验收) 25/25 项。2026-12-26 [玩家确认最终验收通过](docs/games/doudizhu/stage8.md#玩家最终验收)，8.3、8.4 和 8.4.2 均已完成 |
| 阶段 8 · 试玩优化 | 已通过，4/4 组 | [8-R 专项](docs/games/doudizhu/feedback.md) 12/12 项，[第四次反馈调整](docs/games/doudizhu/feedback.md#第四次试玩反馈) 2/2 项。计数独立于原六组 |
| 两款游戏计时专项 | 4 组已通过，8/8 项 | [动作按钮与 3 秒进度条](docs/common/gameplay.md#自动操作与公开展示)已通过[推送前 974 项测试和此前独立服联调](docs/common/verification.md#两款游戏计时专项)。[T4.2](DEVELOPMENT_PLAN.md#两款游戏计时专项)玩家确认通过 |
| 四色牌转盘专项 | 设计 9/9，验收 22/22 项 | [专项计划](docs/games/color_cards/plans/wheel.md)的 [综合回归、独立服联调和审查](docs/games/color_cards/history/wheel.md#第三组--自动回归与独立服)通过。[转盘自适应八组实测](docs/games/color_cards/history/wheel.md#转盘自适应实测)及[1.5 秒停针结果复验](docs/games/color_cards/history/wheel.md#停针结果展示延长)通过。[W-22 玩家确认通过](docs/games/color_cards/history/wheel.md#玩家最终验收) |
| 四色牌游玩反馈优化 | 8/8 阶段，验收 48/48 项 | [GF1 移除主动旁观](docs/games/color_cards/history/game-feel.md#gf1-移除主动旁观)、[GF2 手牌操作与声音基础](docs/games/color_cards/history/game-feel.md#gf2-手牌操作与声音基础)、[GF3 卡牌运动与发牌](docs/games/color_cards/history/game-feel.md#gf3-卡牌运动与发牌)、[GF4 普通功能牌](docs/games/color_cards/history/game-feel.md#gf4-普通功能牌)、[GF5 惩罚与反制](docs/games/color_cards/history/game-feel.md#gf5-惩罚与反制)、[GF6 转盘与闪电](docs/games/color_cards/history/game-feel.md#gf6-转盘与闪电)、[GF7 报单与胜利](docs/games/color_cards/history/game-feel.md#gf7-报单与胜利) 通过自动回归与联调。三段样音已获玩家确认。四色牌 v21 需双端同步更新。[GF8.1～5 自验和审查](docs/games/color_cards/history/game-feel.md#gf8-综合回归与验收)完成，GF8.6 已首轮试玩，[六项调整和逐牌特效设计均已确认](docs/games/color_cards/decisions.md#gf8-试玩调整)，[六组调整计划](docs/games/color_cards/plans/game-feel.md#gf8-试玩调整六组计划)已完成 [R1 界面与女仆头像自验](docs/games/color_cards/history/game-feel.md#gf8-r1-界面与女仆头像)、[R2 动画节奏与普通功能牌自验](docs/games/color_cards/history/game-feel.md#gf8-r2-动画节奏与普通功能牌)、[R3 惩罚与反制自验](docs/games/color_cards/history/game-feel.md#gf8-r3-惩罚与反制)、[R4 转盘与闪电自验](docs/games/color_cards/history/game-feel.md#gf8-r4-转盘与闪电)、[R5 综合自验与审查](docs/games/color_cards/history/game-feel.md#gf8-r5-综合自验与审查)，调整进度 24/24，[R6 已试玩并退出](docs/games/color_cards/history/game-feel.md#gf8-r6-最终人工验收)，三项反馈转入 [GF8-R7](docs/games/color_cards/plans/game-feel.md#gf8-r7-三组计划)。[R7.1 结算与变色](docs/games/color_cards/history/game-feel.md#gf8-r71-结算与变色)和 [R7.2 本桌雷云与云内细闪](docs/games/color_cards/history/game-feel.md#gf8-r72-分档雷暴与云内闪电)自验通过。[原桌八席](docs/games/color_cards/history/game-feel.md#原桌八席)已纳入 [R7.3 综合回归与审查](docs/games/color_cards/history/game-feel.md#gf8-r73-综合回归)，R7 开发与自验 18/18 项通过。[八席界面与转盘复验](docs/games/color_cards/history/game-feel.md#八席界面与转盘复验)自验通过。[顶部当前牌与结算复验](docs/games/color_cards/history/game-feel.md#顶部当前牌与结算复验)及[GF8.6 玩家最终验收](docs/games/color_cards/history/game-feel.md#gf86-玩家最终验收)通过 |
| 阶段 9 · 内置 AI 与车万女仆 | 已通过，6/6 组 | [公共控制](docs/common/verification.md#阶段-9-第一组)、[两款策略](docs/common/verification.md#阶段-9-第二组)、[普通电脑开局](docs/common/verification.md#阶段-9-第三组)、[掉线托管与战绩归属](docs/common/verification.md#阶段-9-第四组)、[可选女仆联动](docs/common/verification.md#阶段-9-第五组)及[综合验收](docs/common/verification.md#阶段-9-第六组)通过自动验证。[六组计划](docs/common/ai_plan.md)已验收 26/26 项，[普通电脑试玩](docs/common/verification.md#阶段-9-玩家试玩)与[9.4.4 玩家最终验收](docs/common/verification.md#阶段-9-最终验收)通过 |
| 四色牌实服反馈与两款牌局读条 | 5/5 组，验收 20/20 项 | [CF1 普通开局与补位](docs/games/color_cards/plans/live-feedback.md#cf1-自验记录)、[CF2 光影雷暴](docs/games/color_cards/plans/live-feedback.md#cf2-自验记录)、[CF3 报单与跳过提示](docs/games/color_cards/plans/live-feedback.md#cf3-自验记录)、[CF4 个人读条](docs/games/color_cards/plans/live-feedback.md#cf4-自验记录)通过开发自验。[CF5 本地回归与审查](docs/games/color_cards/plans/live-feedback.md#cf5-自验记录)和 [CF5.4 玩家验收](docs/games/color_cards/plans/live-feedback.md#cf54-玩家最终验收)通过。[CF5.2 Windows 光影复测](docs/games/color_cards/plans/live-feedback.md#cf52-windows-光影复测)通过 |
| 两款游戏报单与四色牌雷暴 | 2/3 组 | [CR1 报单自验通过](docs/games/color_cards/plans/last-card-storm.md#cr1-自验记录)，[CR2 雷暴、跳过确认与界面自验通过](docs/games/color_cards/plans/last-card-storm.md#cr2-自验记录)，[CR3 综合回归与审查](docs/games/color_cards/plans/last-card-storm.md#cr3-综合回归与审查)通过，待玩家反馈 |
| 平台优化专项 | 0/7 组 | [范围与顺序已确认](DISCUSSIONS.md#平台优化决定)，先执行 [P6 文档整理](docs/common/documentation_plan.md) |
| 阶段 11 · 德州扑克 | 暂缓讨论，未开发 | [11-A 人数与场制、11-B 下注流程](docs/games/texas_holdem/rules.md)已确认，恢复时继续 [11-C 比牌与结算](docs/games/texas_holdem/README.md#后续讨论) |

**2026-12-28**　[两款游戏入座视角](docs/games/color_cards/plans/last-card-storm.md#两款游戏入座视角)从下俯 15° 调至 5°。1,522 项 Java 测试和 8 项打包脚本测试通过。实测两款游戏入座、换椅及四色牌双端转盘接闪电，CR3.4 另待玩家反馈。

**2026-12-28**　[CR3 综合回归与审查](docs/games/color_cards/plans/last-card-storm.md#cr3-综合回归与审查)通过。干净构建、1,521 项 Java 测试、8 项打包脚本测试、双端联机和 1K 画面验证通过。[CR3.4 试玩](docs/games/color_cards/plans/last-card-storm.md#cr34-玩家试玩)已正常存盘退出，待反馈。

**2026-12-28**　[CR2 开发自验](docs/games/color_cards/plans/last-card-storm.md#cr2-自验记录)通过。1,521 项自动测试通过，已核对 1K 下的两款游戏布局、跳过确认和两种光影状态。四色牌 v24 需两端同步更新，综合及人工验收待 CR3。

**2026-12-28**　[CR1 开发自验](docs/games/color_cards/plans/last-card-storm.md#cr1-自验记录)通过。四色牌和斗地主共用中下方报单通知与席前数字立牌，已核对两款游戏的 1K 实机画面。

**2026-12-28**　玩家确认 [CF5.2 Windows 光影复测](docs/games/color_cards/plans/live-feedback.md#cf52-windows-光影复测)通过，CF 共 20/20 项验收完成。头顶积云、天空闪电和落雷节奏另见[雷暴观感调整讨论](docs/games/color_cards/decisions.md#雷暴观感调整讨论)。

**2026-12-28**　[CF5.4 玩家最终验收](docs/games/color_cards/plans/live-feedback.md#cf54-玩家最终验收)通过。带车万女仆的单客户端试玩结束，存档已保存。已提供本地 JAR。

**2026-12-28**　[CF5 本地自验](docs/games/color_cards/plans/live-feedback.md#cf5-自验记录)通过。修正斗地主整秒更新可能拦截有效点击的问题，完成双端隐私、重开、断线归位、Mac 光影和成品包复验。未发布。

**2026-12-28**　[CF4 自验](docs/games/color_cards/plans/live-feedback.md#cf4-自验记录)通过。两款游戏按本人决策类型显示读条，斗地主结算整板同步淡入缩放。斗地主个人包时间精度提升至毫秒，协议 v7 需两端同步更新。

**2026-12-28**　[CF3 自验](docs/games/color_cards/plans/live-feedback.md#cf3-自验记录)通过。两款游戏增加头顶报单，四色牌增加跳过留印，斗地主接入女仆头像和结算原名。斗地主协议升至 v6，需两端一起更新。

**2026-12-28**　四色牌雷暴在定制 Photon 低预设下通过[CF2 自验](docs/games/color_cards/plans/live-feedback.md#cf2-自验记录)。已核对昼夜、传云、命中、离席与回退。Windows 玩家实测结果见 [CF5.2 Windows 光影复测](docs/games/color_cards/plans/live-feedback.md#cf52-windows-光影复测)。

**2026-12-28**　已从本地 `main` 的 `55ef1b8` 建立 `fix/color-cards-feedback`。已复现并修正两款游戏共用准备面板的点击偏移和房间更新时的误操作风险。[CF1 自验](docs/games/color_cards/plans/live-feedback.md#cf1-自验记录)通过，未推送。

**2026-12-27**　`feature/game-feel` 的三个提交已快进合入本地 `main`，合入点为 `483d9b5`。本次未更新远端主线。

**2026-12-26**　[斗地主牌桌生存合成](docs/games/doudizhu/stage8.md#斗地主牌桌生存合成)随最终试玩确认。上次共享候选 `f4212d0cbaa0` 通过 933 项测试。本地 `feature/ai` 房间协议 v8、四色牌 v20、斗地主 v5，联机需两端同时更新。未替换共享候选或面板服。

**2026-12-26**　验收提交 `380fd2a` 随 `feature/doudizhu` 快进合入本地 `main`。从该提交建立 `feature/ai`。第一组仅用测试电脑验证，游戏内补齐入口在第三组。

**2026-12-25**　斗地主采用[麦田丰收](docs/games/doudizhu/assets.md)，取消出牌推荐和独立旁观模式，保留手动拖选辅助与公开桌面。已拆分公共平台与各游戏文档。[文档总览](docs/README.md)列出规则、开发计划和历史记录入口。已核对原计划编号、文档链接和临时目录同步，文档整理不增加游戏验收计数。

过渡调优版 `dcf581a67657` 与先前共享的[等待手牌调整版](docs/compatibility/history/feedback.md#等待手牌调整版) `0c4b239c67ca` 均为四色牌协议 v15。合并源码不会替换共享候选或面板服文件。

- [x] [GitHub 仓库](https://github.com/inorywww/pekora-mc-game-plat)以 `main` 为主分支。从 `8d7d4d2` 后的 3.3.3 到过渡调优 `2d10668`，共 30 个提交源自 `cursor/room-panel-input-00b2`。本次按原提交顺序快进合入主线。构建产物、运行目录、日志和存档均不入库。

## 整体路线 · 框架优先

公共平台 → 原创四色牌 → 斗地主 → 内置 AI 与车万女仆陪玩 → **德州扑克** → 日麻与川麻 → 飞行棋 → 中世纪地产棋。保留原阶段编号，麻将两套规则的先后待定。

以下里程碑覆盖公共平台和首款游戏。陪玩阶段的目标是让前两款游戏都能由电脑补位，安装女仆模组时还可让女仆入座。详见[策略与接管规则](docs/common/gameplay.md#6-ai-与车万女仆)。

## 首款游戏里程碑

以下是建议顺序。每行的验收条件实际通过后才勾选。第 4 阶段结束就可以试玩，后续阶段改善体验和兼容性。

| 完成 | 阶段 | 你能看到什么 | 如何验收 |
| --- | --- | --- | --- |
| [x] | 1 · 启动模组 | 从 Cursor 启动 MC，在模组列表找到 Pekora Game Plat | 能进入测试世界、生成模组 JAR，独立服务端也能启动。退出后默认 Java 仍是 21。客户端是从终端用同一脚本启动的，另有干净客户端待补测，见下方验证记录的「未覆盖」 |
| [x] | 2 · 放下桌子 | 从创造模式物品栏拿到桌子，右键有反馈 | 放置两张桌子，分别交互，重进世界后仍能使用，拆除其中一张不影响另一张 |
| [x] | 3 · 两人入座 | 在同一台 Mac 上开两个游戏窗口，连接同一个独立服务端 | 两人都能看到谁已入座、谁已准备。不能抢占同一座位，开局前离开可释放座位 |
| [x] | 4 · 玩完第一局 | 用简易界面体验原创四色出牌游戏 | 两人完成发牌、摸牌、出牌、结算和重开。不能偷看对方手牌或抢回合，断线后能按约定恢复或结束对局 |
| [x] | 5 · 牌桌立体化 | 在世界中看到牌堆、已打出的牌和对手的牌背 | 从不同座位观察，桌面与实际牌局一致。旁观者看不到手牌，重新进入后画面正确 |
| [x] | 6 · 田园像素风美术 | 给桌子、卡面和界面换上适合《剑与王国》的原创美术 | 不同界面缩放下数字和符号清晰。切换资源包可以换外观，规则不变 |
| [x] | 7 · 整合包实测 | [朋友自用验收已通过](docs/compatibility/stage7.md#朋友自用验收结论) | 2026-12-27 按玩家确认归档，原任务勾选和实测版本范围不变 |

## 后续阶段与完成标准

| 完成 | 阶段 | 可验证的结果 |
| --- | --- | --- |
| [x] | 8 · [斗地主](docs/games/doudizhu/stage8.md#玩家最终验收) | 三人完成叫地主、拖选、跟牌和结算。原四色牌仍能完整游玩 |
| [x] | 9 · AI 与车万女仆 | 两款游戏均可与普通电脑玩家完成对局。安装女仆后可入座并完成对局，重载不重复占座。确认 AI 看不到其他人的手牌 |
| [ ] | 11 · [德州扑克](docs/games/texas_holdem/README.md) | 多轮行动、弃牌、边池与结算通过固定牌序测试，筹码收支可核对 |
| [ ] | 12 · 川麻 | 多人独立选择和碰杠胡响应均按规则判定。交换消息到达顺序不改变响应优先级 |
| [ ] | 13 · 日麻 | 麻将桌能选择对应规则，役种、点数和轮庄通过样例测试，续局不改变门风 |
| [ ] | 10 · 飞行棋 | 掷骰、选择棋子和移动可完成一局。俯视界面和世界棋盘一致，缩放不影响他人 |
| [ ] | 14 · 中世纪地产棋 | 移动、事件、交易、资产结算可组成完整对局，跨天续局不重复扣款或执行事件 |

以上是路线与建议验收场景，具体玩法细则在各游戏实现前确定。2026-12-16 阶段 2 的七项桌椅设计已确认。具体执行顺序见 [当前任务看板](TASKS.md)。其他待定项见 [玩法设计](docs/common/gameplay.md) 和 [设计讨论清单](DISCUSSIONS.md)。

[首次试玩清单](docs/common/verification.md#首次试玩验收清单) · [兼容性记录](docs/compatibility/history/stage7.md#兼容性记录) · [项目更新记录](docs/history/project.md)
