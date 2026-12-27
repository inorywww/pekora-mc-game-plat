# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **平台优化 · P6 文档整理已完成 D1～D3**。[三组计划](docs/common/documentation_plan.md)按 D1 → D2 → D3 执行。

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac 源仓库 `feature/platform-optimization`，由 `main` 的 `b540912` 建立。整理计划提交为 `4a51336`，D3 基线为 `9985025` |
| 授权与分工 | 主 Agent 本轮已完成 [D3 校验与维护演练](docs/common/documentation_plan.md#d3-校验与维护演练)。可分批本地提交，不推送 |
| 已核对 | [D3 核对记录](docs/common/documentation_plan.md#d3-核对记录)已归档，文档检查、历史入口、同步与维护演练通过。可用 `python3 -B scripts/docs/check.py` 复查 |
| 首个待办 | 下一次按[平台优化专项](DEVELOPMENT_PLAN.md#平台优化专项)从 P1 游戏注册与公共逻辑解耦开始。先核对两款游戏开局、存档和渲染的选择入口，按依赖分组。P1 尚未执行 |
| 阻塞 | 无。CR3.4 玩家反馈独立跟进 |

**恢复现场**　Mac 先按[接手顺序](AGENTS.md#接手顺序)核对分支、提交和未跟踪文件。可用 `git diff --stat 9985025` 对照 D3。Windows 试玩副本先核对 `.pekora-version`，跳过 Git。

## 独立待反馈与暂缓事项

- **待玩家反馈**　[CR3.4 试玩](docs/games/color_cards/plans/last-card-storm.md#cr34-玩家试玩)已保存退出。综合回归、审查与[入座视角复验](docs/games/color_cards/plans/last-card-storm.md#两款游戏入座视角)已完成，尚未勾选人工验收。下次用原世界保留 [车万女仆](docs/common/verification.md#阶段-9-最终验收)。
- **暂停讨论**　德州 [11-A 和 11-B](docs/games/texas_holdem/rules.md)已确认，[11-C](docs/games/texas_holdem/README.md#后续讨论)仍为草稿。恢复时再核对 `feature/texas-holdem`（暂停点 `55ef1b8`）和 `git stash show --stat e2924e3`。确认原分支、工作区和草稿匹配后，在该分支用 `git stash apply e2924e3` 取回。

## 旧看板索引

以下标题仅保留旧链接。完整阶段状态见[进度表](PROGRESS.md#现在到哪了)，合并与交付沿革见[更新记录](docs/history/project.md#更新记录)。

### 当前计划 · 四色牌游玩反馈

已归档。[GF8.6 玩家最终验收](docs/games/color_cards/history/game-feel.md#gf86-玩家最终验收)已通过。

### 阶段 9 内置 AI 与车万女仆

已归档。[六组计划](docs/common/ai_plan.md)与 [9.4.4 玩家最终验收](docs/common/verification.md#阶段-9-最终验收)已通过。

### 阶段 7 分组

已按[朋友自用范围](docs/compatibility/stage7.md#朋友自用验收结论)验收。原任务与调整后范围分开记录。

#### 原六组记录

[原六组与完成条件](docs/compatibility/history/handover.md#原六组记录) · [A～C 对应关系](docs/compatibility/plan.md#朋友自用验收)
