# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **平台优化 · [P1 游戏注册与公共逻辑解耦](docs/common/verification.md#p1-游戏注册与公共逻辑解耦) 3/3 项通过。** 下一组 P2 尚未开发。

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac 源仓库 `feature/platform-optimization`，P1 从干净的 `b83c531` 开始。按 `git log --oneline b83c531..HEAD` 核对本地提交 |
| 授权范围 | 本轮仅 P1，主 Agent 完成开发、验证与审查。按[已确认策略](DISCUSSIONS.md#平台优化决定)本地提交，未推送、合并、发布或改正式服 |
| 已验证 | [注册与接线](docs/common/architecture.md#2-注册与新增游戏)、干净构建 1529 项、双桌独立服 `p1both` 重启和结算去重通过，已停服。实机表现与玩家综合验收留在 P7 |
| 首个待办 | 获授权后进行 [P2 桌型与座位布局](DEVELOPMENT_PLAN.md#平台优化专项)。先核对 `TableSeats.capacity`、`RoomUpdate`、`RoomRows`、`ChairOrder` 与两款游戏的逻辑席位，保留[四色牌旧椅号](docs/games/color_cards/implementation.md)和[斗地主四向选三席](docs/games/doudizhu/interaction.md#8-e1-桌面与跟牌目标) |
| 阻塞 | 无。P6 [文档整理](docs/common/documentation_plan.md#d5-核对记录)已完成，构建和临时文件管理仍待做 |

**恢复现场**　按[接手顺序](AGENTS.md#接手顺序)核对分支、提交和未跟踪文件。可用 `git diff --stat b83c531 HEAD` 对照 P1，`./scripts/gradle17 --offline build` 回归。日志在 `.local/p1/`，重新联调另取新用例名。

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
