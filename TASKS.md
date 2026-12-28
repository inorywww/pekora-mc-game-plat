# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **平台优化 · P6 文档整理 5/5 组通过。** [D5 已归档](docs/common/documentation_plan.md#d5-核对记录)，下一组为 P1，尚未开发。

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac 源仓库 `feature/platform-optimization`，由 `main` 的 `b540912` 建立。D5 基线 `bbeadd8` |
| 授权范围 | D5 已在 `ffd298b` 完成。本轮已更新 [Token 使用规范](AGENTS.md#token-使用与开发效率)与[会话切换提醒](AGENTS.md#每次交接)，仅本地提交，不推送。P1 和 P6 余项未启动 |
| 已核对 | [D4 历史](docs/common/documentation_plan.md#d4-核对记录) · [D5 现行文档与同步](docs/common/documentation_plan.md#d5-核对记录) · [后续归档示例](docs/common/documentation_plan.md#归档示例) |
| 首个待办 | [P1 游戏注册与公共逻辑解耦](DEVELOPMENT_PLAN.md#平台优化专项)。先对照[工程架构](docs/common/architecture.md#2-注册与新增游戏)梳理两款游戏的开局、存档与渲染入口，再定实施和回归范围 |
| 阻塞 | 无 |

**恢复现场**　Mac 先按[接手顺序](AGENTS.md#接手顺序)核对分支、提交和未跟踪文件。可用 `git diff --stat bbeadd8 ffd298b` 对照 D5。Windows 试玩副本先核对 `.pekora-version`，跳过 Git。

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
