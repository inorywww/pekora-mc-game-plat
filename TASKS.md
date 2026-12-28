# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **阶段 11 第六组自动验证通过，待 T2 玩家验收。** [11.3.12～17](docs/games/texas_holdem/plan.md#第六组-操作与表现) · [第六组证据](docs/games/texas_holdem/stage11.md#第六组-操作与表现)

| 接手项 | 现场 |
| --- | --- |
| 基线 | Mac `feature/texas-holdem`，开工 `7440971`，5/9 组、31/50 项、1/4 次玩家验收 |
| 范围 | 仅第六组。小批本地提交，不推送、合并、发布或改服，清理前先列范围并确认 |
| 分工 | 并行处理世界渲染、个人 HUD、金额与确认。主 Agent 负责服务端节奏与协议、指针接线、集成联调、回归与审查 |
| 已验证 | 11.3.12～16 通过。协议 v2 `7b9c147`，读档 `1abcf12`，界面 `8bb4702`，三端驱动 `743a450`。h6base1、h6ui2、h6ui3 已退出并保存停服。两轮完整回归各 1,676 项通过，本地 Bugbot 流程复查通过 |
| 续接 | 仅余 11.3.17 T2。玩家明确暂不启动，保留待验收。待玩家要求试玩后，四端用新名称和 `-PtrioHoldem -PtrioHoldemUi -PtrioHoldemPlay`，按 server、B、C、A 启动。A 真人操作，B、C 脚本联机。先双人，回房再三人，检查下注、全下、等待查看与结算。仅用隔离副本，保留原试玩世界和女仆依赖。第七组待授权，记账待第八组 |

**恢复现场**　按[接手顺序](AGENTS.md#接手顺序)核对，`git log --oneline 7440971..HEAD`。复测按[德州牌桌联调](docs/common/development.md#德州牌桌联调)另取新名称，独立回归用 `python3 -B scripts/maintenance/verify.py fresh`，文档用 `python3 -B scripts/docs/check.py --compare 6e6cdb7`。

## 独立待反馈与暂缓事项

- 首次正式操作试玩安排在第六组 T2。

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
