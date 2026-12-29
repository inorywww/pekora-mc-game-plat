# Pekora Game Plat 开发进度

[当前任务与恢复步骤](TASKS.md#当前步骤与交接) · [开发计划](DEVELOPMENT_PLAN.md) · [设计决定](DISCUSSIONS.md) · [历史版本与合并](docs/history/project.md#更新记录)

## 现在到哪了

2026-12-29 · **阶段 1～9、平台优化专项和阶段 11 德州扑克均已验收。** 德州扑克已完成 9/9 组、50/50 项、[T1～T4 玩家验收](docs/games/texas_holdem/stage11.md#玩家最终验收)。[德州新手上手与牌局反馈专项](docs/games/texas_holdem/experience.md#分组与依赖)已定稿，独立计数。设计 5/5 组，玩家验收 4/5 组，完成 55/58 项。[第 1 组](docs/games/texas_holdem/experience.md#第-1-组玩家验收)、[2.13 与第 3 组](docs/games/texas_holdem/experience.md#213-与第-3-组玩家验收)、[第 4 组与首次下注、加注面板](docs/games/texas_holdem/experience.md#第-4-组与金额面板玩家验收)均已通过。[第 5 组](docs/games/texas_holdem/experience.md#第-5-组验证第一次能独立玩完)剩余 3 项，[双人](docs/games/texas_holdem/experience.md#双人流程与八席界面实测)和[四人、八人](docs/games/texas_holdem/experience.md#四人复杂牌例与八席整场实测)隔离验证 3/3 轮，[联机恢复与旧游戏回归](docs/games/texas_holdem/experience.md#联机恢复与跨游戏回归)通过，[5-D1 河牌与图鉴](docs/games/texas_holdem/experience.md#河牌等大入场复验)玩家验收通过，[5-D2 桌面标记](docs/games/texas_holdem/experience.md#桌面标记避让复验)玩家验收通过，[5-D3 余数提示与持物视野](docs/games/texas_holdem/experience.md#平分余数提示与持物视野复验)玩家验收通过。[5-D4 候选构建与审查](docs/games/texas_holdem/experience.md#5-d4-独立构建与候选审查)玩家验收通过。**5-E 待验收，暂时跳过**，真实服务器游玩验收 0/1 轮。当前分支与授权见[交接](TASKS.md#当前步骤与交接)。

[德州扑克桌生存合成](docs/games/texas_holdem/rules.md#生存合成)已补齐，[隔离工作台实测通过](docs/games/texas_holdem/stage11.md#验收后补充牌桌生存合成)，未投放实服。[本把记录右下避让与结算闪烁修正](docs/games/texas_holdem/experience.md#小地图避让与结算闪烁修正)已通过隔离实测，待玩家确认。[德州指针图鉴与普通按钮松开确认](docs/games/texas_holdem/experience.md#指针图鉴与按钮松开确认)已通过玩家验收。[0.1.1 本地 JAR](docs/games/texas_holdem/experience.md#011-本地打包)已交付，未发布。

**已完成的独立专项**　各自计数，不重复计入主阶段。每项的版本和验证环境以对应记录为准。

| 范围 | 进度 | 证据与限制 |
| --- | --- | --- |
| 四色牌实服反馈 F | 5/5 组，24/24 项 | [后续过渡调优](docs/games/color_cards/history/feedback.md#过渡时间调优)当时只记自动通过，实际节奏待复验 |
| 斗地主试玩优化 8-R | 4/4 组，12/12 项 | [四组优化](docs/games/doudizhu/feedback.md)完成。[第四次反馈](docs/games/doudizhu/feedback.md#第四次试玩反馈)另计 2/2 项 |
| 两款游戏计时 T | 4/4 组，8/8 项 | [自动回归、联调与 T4.2 玩家验收](docs/common/verification.md#两款游戏计时专项) |
| 四色牌转盘 W | 设计 9/9，验收 22/22 项 | [八组自适应实测](docs/games/color_cards/history/wheel.md#转盘自适应实测)与 [W-22 玩家验收](docs/games/color_cards/history/wheel.md#玩家最终验收) |
| 四色牌游玩反馈 GF | 8/8 阶段，48/48 项 | [各组及试玩调整](DEVELOPMENT_PLAN.md#四色牌游玩反馈优化)，[GF8.6 玩家最终验收通过](docs/games/color_cards/history/game-feel.md#gf86-玩家最终验收) |
| 四色牌实服反馈与两款读条 CF | 5/5 组，20/20 项 | [CF5.4 玩家验收](docs/games/color_cards/plans/live-feedback.md#cf54-玩家最终验收)与 [CF5.2 Windows 光影复测](docs/games/color_cards/plans/live-feedback.md#cf52-windows-光影复测)通过 |
| 两款游戏报单与四色牌雷暴 CR | 3/3 组，14/14 项 | [CR3.1～3.3 回归与审查](docs/games/color_cards/plans/last-card-storm.md#cr3-综合回归与审查)与[CR3.4 玩家试玩](docs/games/color_cards/plans/last-card-storm.md#cr34-玩家试玩)均已通过 |
| 两款游戏入座视角 | 已单独复验 | [入座与换座、双端转盘接闪电、交付包](docs/games/color_cards/plans/last-card-storm.md#两款游戏入座视角) |
| [平台优化](DEVELOPMENT_PLAN.md#平台优化专项) | 7/7 组，22/22 项 | P1～P6 各 3/3 项，[P7 综合回归、联调与审查](docs/common/verification.md#p7-综合回归与最终验收)和[两款游戏人工验收](docs/common/verification.md#p74-玩家最终体验)共 4/4 项通过 |

## 整体路线 · 框架优先

[核心设计 7/7 已确认](DISCUSSIONS.md#第一轮--沿用原讨论编号)。[后续路线](docs/games/roadmap.md#第四部分--扩展游戏类型)保留阶段编号。接下来的新游戏为日麻与川麻，先后待定。

## 首款游戏里程碑

| 验收 | 阶段 | 核实范围 |
| --- | --- | --- |
| [x] | 1 · 启动模组 | [开发与独立服](docs/common/verification.md#阶段-1-验证记录)，早期未覆盖的干净客户端按原记录保留 |
| [x] | 2 · 放下桌子 | [放置、拆除、重载与多桌隔离](docs/common/verification.md#阶段-2-验证记录) |
| [x] | 3 · 两人入座 | [双端入座、准备与离席](docs/common/verification.md#阶段-3-验证记录) |
| [x] | 4 · 玩完第一局 | [四色牌规则、私牌、续局与结算](docs/games/color_cards/history/stage-4.md) |
| [x] | 5 · 牌桌立体化 | [各阶段的桌面、输入与界面验收](docs/games/color_cards/README.md#计划与验收) |
| [x] | 6 · 田园像素风 | [模型、资源替换与 Windows 试玩](docs/games/color_cards/history/stage-6.md) |
| [x] | 7 · 整合包 | 2026-12-27 [朋友自用范围通过](docs/compatibility/stage7.md#朋友自用验收结论)。[原六组](docs/compatibility/history/handover.md#原六组记录)保留 10/30 项，12 项合并、8 项暂缓 |

## 后续阶段与完成标准

| 验收 | 阶段 | 已验证的结果或待验证目标 |
| --- | --- | --- |
| [x] | 8 · 斗地主 | 6/6 组，25/25 项。2026-12-26 [玩家最终验收通过](docs/games/doudizhu/stage8.md#玩家最终验收) |
| [x] | 9 · 内置 AI 与车万女仆 | [六组计划](docs/common/ai_plan.md) 26/26 项。2026-12-27 [9.4.4 玩家最终验收通过](docs/common/verification.md#阶段-9-最终验收) |
| [x] | 11 · 德州扑克 | [11-A～11-F 设计已确认](docs/games/texas_holdem/README.md)。[任务 50/50，试玩验收 4/4](docs/games/texas_holdem/plan.md) · [路线父项](docs/games/roadmap.md#阶段-11--德州扑克) |
| [ ] | 12 · 川麻 | 多人独立选择与碰杠胡优先级不受消息到达次序影响 |
| [ ] | 13 · 日麻 | 验证规则切换、役种、点数、轮庄及续局门风 |
| [ ] | 10 · 飞行棋 | 完成掷骰、选棋与移动，世界和俯视界面一致，各自缩放互不影响 |
| [ ] | 14 · 中世纪地产棋 | 完成移动、事件、交易与资产结算，跨天续局不重复执行 |

[首次试玩清单](docs/common/verification.md#首次试玩验收清单) · [实测环境与兼容性](docs/compatibility/history/stage7.md#兼容性记录) · [文档总览](docs/README.md)
