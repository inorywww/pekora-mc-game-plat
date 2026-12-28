# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **阶段 11 第八组自动验证完成。T2、T3 按玩家决定保留待验收，不启动。**

[九组计划](docs/games/texas_holdem/plan.md#第八组-续局与战绩) · [第八组证据](docs/games/texas_holdem/stage11.md#第八组-续局与战绩)

| 接手项 | 现场 |
| --- | --- |
| 基线 | Mac `feature/texas-holdem`，第八组开工 `248c5ba`。完成第一至五组和第八组，共 6/9 组、42/50 项、1/4 次玩家验收 |
| 范围 | 本轮仅 11.3.24～29。小批本地提交。不推送、合并、发布或改服，清理前先列范围并确认。常驻试玩世界及女仆依赖保留 |
| 分工 | 快照、账本、成绩单及各自测试并行。主 Agent 负责桌心、协议接线、重启及双端驱动、回归、审查和交接 |
| 已验证 | 会话 `732cefb`、账本 `5278809`、协议 v4 与界面 `e908483`、隔离联调 `961562f`。h8r2 五次重启、h8ui1 断线查榜与重开通过，均已退出并保存停服。两轮全量回归各 1,741 项通过。Bugbot 流程由主 Agent 本地复查 |
| 续接 | 尚未验收 11.3.17 T2、11.3.23 T3。若指定第九组，从 [11.3.30](docs/games/texas_holdem/plan.md#第九组-综合验收) 开始，复核分支差异和候选缺口。未收到玩家反馈不勾选体验项或 11.3 |

**恢复现场**　按[接手顺序](AGENTS.md#接手顺序)核对，`git status -sb -uall`、`git log --oneline 248c5ba..HEAD`。独立回归用 `python3 -B scripts/maintenance/verify.py fresh`，文档用 `python3 -B scripts/docs/check.py --compare 6e6cdb7`。专项测试按[德州牌桌联调](docs/common/development.md#德州牌桌联调)用新名称。

## 独立待反馈与暂缓事项

- [11.3.23 T3](docs/games/texas_holdem/stage11.md#第七组-电脑与女仆) 仅在玩家要求时启动。`-PtrioHoldem -PtrioHoldemCompanions -PtrioHoldemPlay` 先 server、A 补齐七电脑，正常退出停服后另取新名，三端均加 `-PwithMaid` 按 server、B、A 开混合局。观察 B 离线、托管、归位，女仆换工作及全员离席暂停。
- [11.3.17 T2](docs/games/texas_holdem/stage11.md#第六组-操作与表现) 仅在玩家要求时启动。四端另用新名称，`-PtrioHoldem -PtrioHoldemUi -PtrioHoldemPlay`，按 server、B、C、A 启动。A 真人操作，B、C 脚本联机。先双人，回房再三人，检查下注、全下、等待查看与结算。

## 旧看板索引

以下标题仅保留旧链接。完整阶段状态见[进度表](PROGRESS.md#现在到哪了)，合并与交付沿革见[更新记录](docs/history/project.md#更新记录)。

### 两款游戏报单与四色牌雷暴

已归档。[CR3.4 玩家验收](docs/games/color_cards/plans/last-card-storm.md#cr34-玩家试玩)通过。后续使用原试玩世界时保留[车万女仆](docs/common/verification.md#阶段-9-最终验收)。

### 当前计划 · 四色牌游玩反馈

已归档。[GF8.6 玩家最终验收](docs/games/color_cards/history/game-feel.md#gf86-玩家最终验收)已通过。

### 阶段 9 内置 AI 与车万女仆

已归档。[六组计划](docs/common/ai_plan.md)与 [9.4.4 玩家最终验收](docs/common/verification.md#阶段-9-最终验收)已通过。

### 阶段 7 分组

已按[朋友自用范围](docs/compatibility/stage7.md#朋友自用验收结论)验收。原任务与调整后范围分开记录。

#### 原六组记录

[原六组与完成条件](docs/compatibility/history/handover.md#原六组记录) · [A～C 对应关系](docs/compatibility/plan.md#朋友自用验收)
