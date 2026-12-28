# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **阶段 11 德州扑克前三组已完成，15/50 项，玩家验收 0/4 次。** [九组计划](docs/games/texas_holdem/plan.md) · [第三组证据与交接](docs/games/texas_holdem/stage11.md#第三组-比牌与整场)

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac `feature/texas-holdem`，第三组起点 `f953bb6`。最佳五张 `83ced9f`、分池 `a4cf53f`、整场与集成测试 `0fb8ece` |
| 授权与分工 | 本轮仅 11.2.1～5。两个子 Agent 分别做最佳五张、分池及单测，主 Agent 完成亮牌、退款、入账、整场、集成测试、回归与本地 Bugbot 流程审查。沿用[本地提交策略](DISCUSSIONS.md#平台优化决定)，不推送、合并、发布或改服，清理前先列范围并确认 |
| 验证范围 | 德州 70 项含在引擎 475 项中，根工程另 1,152 项通过。11.2 已勾选。纯规则覆盖 2～8 人共 350 场，实际发包、读档和战绩未接入 |
| 下一项 | 待授权后从[第四组 11.3.1 长桌坐标表](docs/games/texas_holdem/plan.md#第四组-长桌动态原型)开始。先核对四朝向俯视和坐姿，再按 `HoldemSettlementTest` 的固定算例做隔离原型。测试驱动不进发布包 |

**恢复现场**　按[接手顺序](AGENTS.md#接手顺序)核对工作区，`git log --oneline f953bb6..HEAD` 查看本组提交。回归用 `python3 -B scripts/maintenance/verify.py engine` 和 `python3 -B scripts/maintenance/verify.py test`，文档用 `python3 -B scripts/docs/check.py --compare 6e6cdb7`。

## 独立待反馈与暂缓事项

- 尚无德州实机反馈。第四组 T1 使用简体中文和 1920×1080 隔离场景，核对实际画面和原图尺寸。保留原试玩世界及女仆依赖。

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
