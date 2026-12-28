# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **阶段 11 德州扑克第一组开发中。** [九组计划](docs/games/texas_holdem/plan.md#第一组-牌组与发牌) · [已确认规则](docs/games/texas_holdem/rules.md)

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac `feature/texas-holdem`，开工基线 `f3b8d99`，工作区干净。设计已推至 `6e6cdb7`，计划留在本地 |
| 授权与分工 | 仅第一组 11.1.1～5。主 Agent 串行实现纯 Java 规则、测试、回归与审查，按[小批本地提交策略](DISCUSSIONS.md#平台优化决定)提交。不推送、合并、发布或改服。任何清理先列范围并确认 |
| 当前步骤 | 牌面与席序 4 项定向测试通过。下一步补齐 11.1.2 的场与手、初始余额，接 11.1.3～5。使用现有牌面 ID，独立德州点数。按物理椅顺时针冻结逻辑席位，牌序和烧牌留在规则层。暂不注册游戏 |
| 恢复现场 | 核对 `git status -sb -uall`、`git log --oneline f3b8d99..HEAD`。组末 `python3 -B scripts/maintenance/verify.py engine`、`python3 -B scripts/docs/check.py --compare 6e6cdb7` |

## 独立待反馈与暂缓事项

- 首次玩家试玩在第四组。原试玩世界继续保留车万女仆。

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
