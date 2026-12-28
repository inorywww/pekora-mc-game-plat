# Pekora Game Plat 文档

[项目首页](../README.md) · [当前任务](../TASKS.md#当前步骤与交接) · [进度](../PROGRESS.md#现在到哪了) · [更新日志](../CHANGELOG.md)

## 我要试玩

1. [核对双端版本](compatibility/README.md#当前版本与升级)，按下表合成桌椅。右键椅子坐下，先看[普通开始与电脑补齐的区别](common/gameplay.md#房主与准备)。也可以让[车万女仆入座](common/gameplay.md#车万女仆入座)。
2. 轮到自己时看[两款游戏的读条与自动操作](common/gameplay.md#自动操作与公开展示)。四色牌还有单独的[被跳过确认](games/color_cards/rules.md#四色牌被跳过)。
3. 找不到操作区时看[收起与恢复](common/gameplay.md#对局中临时收起)。中途离席后按[原桌归位与接替](common/gameplay.md#4-离开让座与恢复)继续。

### 按游戏查

| 查找顺序 | [四色牌](games/color_cards/README.md) · 2～8 人 | [斗地主](games/doudizhu/README.md) · 3 人 |
| --- | --- | --- |
| 摆桌与开局 | [合成](games/color_cards/play.md#生存合成) · [正座与角座](games/color_cards/play.md#试玩桌椅) | [合成](games/doudizhu/rules.md#生存合成) · [三人入座](games/doudizhu/rules.md#开局与座位) |
| 规则与操作 | [一回合怎么走](games/color_cards/rules.md#一回合怎么走) · [出牌](games/color_cards/interaction.md#四色牌出牌操作) | [叫抢示例](games/doudizhu/rules.md#叫地主与抢地主) · [跟牌](games/doudizhu/rules.md#跟牌与过牌) |
| 计分与陪玩 | [结算](games/color_cards/rules.md#结算与再来一局) · [策略](games/color_cards/rules.md#四色牌陪玩策略) | [计分算例](games/doudizhu/scoring.md#算例) · [策略](games/doudizhu/rules.md#斗地主陪玩策略) |
| 设计与验收 | [设计决定](games/color_cards/decisions.md) · [阶段记录](games/color_cards/README.md#计划与验收) | [8-A～8-F](games/doudizhu/README.md) · [阶段记录](games/doudizhu/stage8.md) |

[德州扑克完整设计方案](games/texas_holdem/README.md)已确认 6/6 组，[九组开发与验收计划](games/texas_holdem/plan.md)已完成前五组和[第八组续局与战绩](games/texas_holdem/stage11.md#第八组-续局与战绩)，长桌原型通过 T1 验收，[操作与表现](games/texas_holdem/stage11.md#第六组-操作与表现)和[电脑与女仆](games/texas_holdem/stage11.md#第七组-电脑与女仆)通过隔离联调。[第九组综合验收](games/texas_holdem/stage11.md#第九组-综合验收)待 T2～T4 和操作复核。[规则与牌例](games/texas_holdem/rules.md) · [桌面与操作](games/texas_holdem/interaction.md) · [续局与战绩](games/texas_holdem/rules.md#多手续局与战绩)

## 我要维护

先按[接手指南](../AGENTS.md#接手顺序)核对现场，从[总体计划](../DEVELOPMENT_PLAN.md)和[讨论清单](../DISCUSSIONS.md)查范围。进入[游戏目录](games/README.md)查单款规则或[后续游戏](games/roadmap.md)。

### 查公共内容

[平台目录](common/README.md) · [公共玩法](common/gameplay.md) · [架构](common/architecture.md) · [本地开发](common/development.md) · [资源制作](common/assets.md) · [文档分工](common/documentation_plan.md#每类信息在哪里维护) · [归档示例](common/documentation_plan.md#归档示例) · [检查链接与历史入口](common/development.md#本地文档检查)

## 我要排查问题

| 现象 | 先检查 |
| --- | --- |
| 重开后多了电脑，或女仆没坐下 | [两种开局按钮](common/gameplay.md#房主与准备) · [首位真人留座](common/gameplay.md#为首位真人留座) · [女仆离场](common/gameplay.md#陪玩离场与恢复) |
| 画面、按钮或提示和旧截图不同 | [入座视角](common/gameplay.md#入座与准备界面) · [报单位置](common/gameplay.md#报单提示) · [跳过与自动操作](common/gameplay.md#自动操作与公开展示) |
| 联机被拒、升级后读不了旧局 | [协议与更新步骤](compatibility/README.md#当前版本与升级) · [存档与回退](compatibility/README.md#四色牌存档与回退) |
| Windows 整合包加载或退出异常 | [冲突记录](compatibility/README.md#冲突记录与解决办法) · [启动与退出实测](compatibility/history/launch.md) |

## 我要查旧版本

- **旧世界**　查[护盾与闪电旧规则](games/color_cards/rules.md#普通惩罚)和[存档格式](compatibility/README.md#四色牌存档与回退)。续局和重开使用的规则可能不同。
- **旧包实测**　按[候选日期与版本](compatibility/README.md#历史候选与验证)找[原三端结论](compatibility/history/feedback.md#实服反馈候选与统一试玩)、[朋友实测范围](compatibility/stage7.md#朋友自用验收结论)或[入座视角版交付记录](games/color_cards/plans/last-card-storm.md#两款游戏入座视角)。
- **改动经过**　[项目时间线](history/project.md) · [计时专项](common/verification.md#两款游戏计时专项) · [转盘](games/color_cards/plans/wheel.md) · [陪玩](common/ai_plan.md) · [游玩反馈](games/color_cards/plans/game-feel.md)

日期、测试命令、哈希和未测项只适用于记录中的构建与环境。
