# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **阶段 11 德州扑克第二组开发中。** [九组计划](docs/games/texas_holdem/plan.md#第二组-下注与计时) · [第一组记录与固定牌例](docs/games/texas_holdem/stage11.md#第一组-牌组与发牌)

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac `feature/texas-holdem`，开工基线 `2d8ca1e`，接手时工作区干净。第一组 16 项定向、421 项引擎、1,152 项根工程通过 |
| 授权与分工 | 本轮仅第二组 11.1.6～10，沿用[小批本地提交策略](DISCUSSIONS.md#平台优化决定)，不推送、合并、发布或改服。清理前先列范围并确认。主 Agent 负责接口、下注状态、计时、集成、Gradle 与本地 Bugbot 审查，子 Agent 单独实现 BetOptions 金额计算与测试 |
| 当前步骤 | 金额与动作校验 8 项通过，四轮下注与拒绝非法请求定向通过。短大盲跟注修正后德州 37 项通过，下一项为 11.1.10 时钟与暂停。收池、摊牌交界按组末约定处理，暂不接入 MC |
| 恢复现场 | 按[接手顺序](AGENTS.md#接手顺序)核对工作区，`git log --oneline 2d8ca1e..HEAD`。执行 `python3 -B scripts/maintenance/verify.py engine` 和 `python3 -B scripts/docs/check.py --compare 6e6cdb7` |

## 独立待反馈与暂缓事项

- 尚无德州玩家反馈。下注、结算、真实收包与读档分组验证，不能用第一组的手工结转输入代替分池验收。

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
