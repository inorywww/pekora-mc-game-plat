# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **阶段 11 第七组自动验证通过，待 T3 玩家验收。T2 按玩家决定继续暂缓。** [九组计划](docs/games/texas_holdem/plan.md#第七组-电脑与女仆) · [第七组证据](docs/games/texas_holdem/stage11.md#第七组-电脑与女仆)

| 接手项 | 现场 |
| --- | --- |
| 基线 | Mac `feature/texas-holdem`，第七组开工 `95faa5c`。5/9 组、36/50 项、1/4 次玩家验收 |
| 范围 | 仅第七组。小批本地提交，不推送、合并、发布或改服，清理前先列范围并确认。第八组未授权 |
| 分工 | 并行完成策略、会话存储、协议与表现及对应测试。主 Agent 负责房间、世界、同步、集成回归、审查与交接 |
| 已验证 | 11.3.18～22 自动通过。策略 `bef556a`、会话 `9c558f8`、协议 v3 `00da8d0`、开局 `40b7ce0`、驱动 `d8485e0`。h7full1、h7mix1、h7mix2、h7base1 已退出并保存停服。两轮完整回归各 1,715 项通过，Bugbot 流程由主 Agent 本地复查 |
| 续接 | 11.3.23 T3 仍需玩家反馈。按[德州牌桌联调](docs/common/development.md#德州牌桌联调)使用新名称，`-PtrioHoldem -PtrioHoldemCompanions -PtrioHoldemPlay` 先 server、A 补齐七电脑，正常退出停服后另取新名，三端都加 `-PwithMaid` 按 server、B、A 开混合局。观察 B 离线、托管、归位，女仆换工作及全员离席暂停。只用隔离世界 |

**恢复现场**　按[接手顺序](AGENTS.md#接手顺序)核对，`git log --oneline 95faa5c..HEAD`。独立回归用 `python3 -B scripts/maintenance/verify.py fresh`，文档用 `python3 -B scripts/docs/check.py --compare 6e6cdb7`。保留常驻试玩世界及女仆依赖。

## 独立待反馈与暂缓事项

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
