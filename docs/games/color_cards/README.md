# 四色牌

[返回目录](../README.md) · [开局与补位](../../common/gameplay.md#房主与准备) · [自动操作](../../common/gameplay.md#自动操作与公开展示) · [女仆入座](../../common/gameplay.md#车万女仆入座) · [更新要求](../../compatibility/README.md#当前版本与升级)

**2～8 人个人战。** 先出完手牌的人获胜。阶段 4～6 和实服反馈专项已完成，后续以维护和朋友实测为主。

| 查找顺序 | 入口 |
| --- | --- |
| 摆桌与开局 | [合成](play.md#生存合成) · [正座与角座](play.md#试玩桌椅) · [首次试玩](play.md#首局试玩目标) |
| 规则与操作 | [玩法与判定](rules.md) · [界面](interaction.md) · [被跳过](rules.md#四色牌被跳过) |
| 计分与陪玩 | [结算与重开](rules.md#结算与再来一局) · [陪玩策略](rules.md#四色牌陪玩策略) |
| 设计与验收 | [设计与实现](#设计与实现) · [素材与表现](#素材与表现) · [计划与验收](#计划与验收) · [联机实测](../../compatibility/stage7.md) |

## 设计与实现

- [八人扩容](decisions.md#八人扩容)保留四个正座，增加朝向桌心的四个角座。见[摆椅示意](play.md#试玩桌椅)。
- [游玩反馈优化](decisions.md#游玩反馈优化)首版设计 39/39 已确认。[GF1](plans/game-feel.md#gf1-移除主动旁观) 已移除局中主动旁观，保留公开桌面、开局前查房、本人归位和按权限管理。
- [决定与变更](decisions.md)保留 4A、5、6 及实服反馈专项的讨论编号。
- [实现与数据同步](implementation.md)记录协议、旧存档、公开事件和私牌边界。
- [测试与调优](history/feedback.md#过渡时间调优)区分自动回归与实际体验。

## 素材与表现

[桌面、牌面与换肤](assets/table.md) · [界面](assets/ui.md) · [音效与特效](assets/feedback.md) · [整局试玩清单](../../assets/color_cards/PLAYTEST.md)

## 计划与验收

两款游戏共用的[临时收起与恢复](../../common/gameplay.md#对局中临时收起)由 [8-R 第一组](../doudizhu/feedback.md#第一组-输入与离座)接入，已通过[阶段 8 最终验收](../doudizhu/stage8.md#玩家最终验收)。早期验收、测试与命令见[试玩记录](play.md#早期试玩与验收)。历史记录按当时版本保留。编号对应原任务，旧规则和时间参数不代替现行玩法。

| 阶段 | 开发计划 | 验收记录 |
| --- | --- | --- |
| CR | [两款游戏报单与四色牌雷暴](plans/last-card-storm.md) | CR1 报单、[CR2 雷暴与界面](plans/last-card-storm.md#cr2-自验记录)、[CR3 综合回归与审查](plans/last-card-storm.md#cr3-综合回归与审查)及[玩家试玩](plans/last-card-storm.md#cr34-玩家试玩)通过 |
| CF | [实服反馈与两款牌局读条](plans/live-feedback.md) · 5 组 20 项 | [CF1](plans/live-feedback.md#cf1-自验记录)、[CF2](plans/live-feedback.md#cf2-自验记录)、[CF3](plans/live-feedback.md#cf3-自验记录)、[CF4](plans/live-feedback.md#cf4-自验记录) 自验通过。[CF5 本地回归与审查](plans/live-feedback.md#cf5-自验记录)及 [CF5.4 玩家验收](plans/live-feedback.md#cf54-玩家最终验收)通过。[Windows 光影复测](plans/live-feedback.md#cf52-windows-光影复测)通过，共 20/20 项 |
| GF | [游玩反馈优化](plans/game-feel.md) · 8 阶段 48 项 | [GF1](history/game-feel.md#gf1-移除主动旁观)、[GF2](history/game-feel.md#gf2-手牌操作与声音基础)、[GF3](history/game-feel.md#gf3-卡牌运动与发牌)、[GF4](history/game-feel.md#gf4-普通功能牌)、[GF5](history/game-feel.md#gf5-惩罚与反制)、[GF6](history/game-feel.md#gf6-转盘与闪电) 与 [GF7](history/game-feel.md#gf7-报单与胜利) 自动验证通过，[GF8.1～5 自验及审查](history/game-feel.md#gf8-综合回归与验收)完成，累计 48/48 项。三段样音已试听确认，GF8.6 首轮试玩后，按[六组计划](plans/game-feel.md#gf8-试玩调整六组计划)调整，[R1 自验](history/game-feel.md#gf8-r1-界面与女仆头像)、[R2 自验](history/game-feel.md#gf8-r2-动画节奏与普通功能牌)、[R3 自验](history/game-feel.md#gf8-r3-惩罚与反制)、[R4 自验](history/game-feel.md#gf8-r4-转盘与闪电)、[R5 综合自验与审查](history/game-feel.md#gf8-r5-综合自验与审查)通过，调整进度 24/24，[R6 已试玩](history/game-feel.md#gf8-r6-最终人工验收)，[R7 三组计划](plans/game-feel.md#gf8-r7-三组计划)中[结算与变色](history/game-feel.md#gf8-r71-结算与变色)、[分档雷暴与云内细闪](history/game-feel.md#gf8-r72-分档雷暴与云内闪电)及[八人桌与综合回归](history/game-feel.md#gf8-r73-综合回归)自验通过，累计 18/18 项，[GF8.6 玩家最终验收](history/game-feel.md#gf86-玩家最终验收)通过 |
| W | [转盘与汽水](plans/wheel.md) · 3 组 22 项 | [自动回归和独立服联调](history/wheel.md#第三组--自动回归与独立服)通过，[W-22 玩家验收通过](history/wheel.md#玩家最终验收)，共 22/22 项 |
| 4 | [牌局引擎、联网、存档与结算](plans/stage-4.md) | [引擎与联机](history/stage-4.md) |
| 5.0 | [摸牌新规与旧局迁移](plans/stage-5-0.md) | [摸牌与迁移](history/stage-5-0.md) |
| 5.1 | [立体桌面](plans/stage-5-1.md) | [立体桌面](history/stage-5-1.md) |
| 5.2 | [动作同步与动画](plans/stage-5-2.md) | [动画 1～16](history/stage-5-2a.md) · [动画 17～32](history/stage-5-2b.md) |
| R | [专项重构](plans/refactor.md) | [专项重构](history/refactor.md) |
| 5.3 | [智能输入](plans/stage-5-3.md) | [智能输入](history/stage-5-3.md) |
| 5.4 | [对局界面](plans/stage-5-4.md) | [界面 1～19](history/stage-5-4a.md) · [界面 20～38](history/stage-5-4b.md) |
| 5.5 | [界面状态与管理](plans/stage-5-5.md) | [管理与结算](history/stage-5-5.md) |
| 6 | [田园主题美术](plans/stage-6.md) | [主题与整局](history/stage-6.md) |
| F | [实服反馈与过渡调优](plans/feedback.md) | [实服反馈](history/feedback.md) |

[阶段 7 整合包验证](../../compatibility/README.md) · [早期更新日志](history/changes.md)
