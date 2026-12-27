# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **平台优化 · P6 文档整理已完成 D1～D4，4/5 组**。[D5](docs/common/documentation_plan.md#d5-现行文档去重与后续归档规范)已列入计划，尚未开始。

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac 源仓库 `feature/platform-optimization`，由 `main` 的 `b540912` 建立。D4 基线 `6470c35` 已归档 CR3.4 |
| 授权与分工 | 本轮追加 D4、D5，只执行 D4。按专题分工，主 Agent 统一复核验收、入口及同步。按组本地提交，未推送 |
| 已核对 | [D4 核对记录](docs/common/documentation_plan.md#d4-核对记录)列出精简范围、保留项与未测范围。可用 `python3 -B scripts/docs/check.py --compare 6470c35` 复查 |
| 首个待办 | D5.1 先对照[文档分工](docs/common/documentation_plan.md#每类信息在哪里维护)与两款游戏的现行说明，找出重复维护的内容。D5 完成后接续[平台优化 P1](DEVELOPMENT_PLAN.md#平台优化专项) |
| 阻塞 | 无 |

**恢复现场**　Mac 先按[接手顺序](AGENTS.md#接手顺序)核对分支、提交和未跟踪文件。可用 `git diff --stat 6470c35` 对照 D4。Windows 试玩副本先核对 `.pekora-version`，跳过 Git。

## 独立待反馈与暂缓事项

- **暂停讨论**　德州 [11-A 和 11-B](docs/games/texas_holdem/rules.md)已确认，[11-C](docs/games/texas_holdem/README.md#后续讨论)仍为草稿。恢复时再核对 `feature/texas-holdem`（暂停点 `55ef1b8`）和 `git stash show --stat e2924e3`。确认原分支、工作区和草稿匹配后，在该分支用 `git stash apply e2924e3` 取回。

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
