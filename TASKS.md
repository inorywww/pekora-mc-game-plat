# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **阶段 11 德州扑克前两组已完成，10/50 项，玩家验收 0/4 次。** [九组计划](docs/games/texas_holdem/plan.md) · [第二组证据与交接](docs/games/texas_holdem/stage11.md#第二组-下注与计时)

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac `feature/texas-holdem`，第二组起点 `2d8ca1e`。金额 `99071f2`、下注 `17a2b88`、计时与补测 `a04c4bc` |
| 授权与分工 | 本轮仅第二组 11.1.6～10。子 Agent 实现金额计算与测试，主 Agent 完成动作、下注、计时、集成、回归及本地 Bugbot 审查。沿用[小批本地提交策略](DISCUSSIONS.md#平台优化决定)，不推送、合并、发布或改服。清理前先列范围并确认 |
| 验证范围 | 德州 46 项含在引擎 451 项中。根工程另 1,152 项通过。11.1 已勾选。只验纯规则，首轮试玩在第四组，原试玩世界保留女仆依赖 |
| 下一项 | 待授权后从[第三组 11.2.1 最佳五张](docs/games/texas_holdem/plan.md#第三组-比牌与整场)开始。复用 `HoldemScenario`、`BettingScenario`、`HoldemMatch.bettingEnd()`。先核对未弃牌者亮牌时机，再补公共牌。原始投入未扣退款，统一入账一次 |

**恢复现场**　按[接手顺序](AGENTS.md#接手顺序)核对工作区，`git log --oneline 2d8ca1e..HEAD` 查看本组提交。回归用 `python3 -B scripts/maintenance/verify.py engine` 和 `python3 -B scripts/maintenance/verify.py test`。文档检查用 `python3 -B scripts/docs/check.py --compare 6e6cdb7`。

## 独立待反馈与暂缓事项

- 暂无德州玩家反馈。未接入 MC、实际发包、读档或战绩，不能用手工输入的结转余额代替第三组分池验收。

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
