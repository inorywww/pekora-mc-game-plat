# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **平台优化 · [P3 公共界面、输入与跨游戏交互规范](DEVELOPMENT_PLAN.md#平台优化专项)进行中。** [P2 验证](docs/common/verification.md#p2-桌型与座位布局)已通过，1539 项。

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac 源仓库 `feature/platform-optimization`，开始前干净，基线 `6ed2b99` |
| 授权范围 | 仅 P3，主 Agent 顺序接入共用客户端和两款游戏并验证。按[已确认策略](DISCUSSIONS.md#平台优化决定)小批本地提交，不推送、合并、发布或改正式服 |
| 分项 | P3.1 焦点、按键与分层退出。P3.2 房间和两款牌局的界面、HUD 与快捷键优先级。P3.3 公共面板与榜单隔离、跨游戏规范及回归 |
| 已验证 | P3.1 四个界面共用焦点与按键保护，两款游戏共用 Esc 优先级。定向 96 项通过（focus3.log）。P3.2 界面、HUD、输入范围和回正等 174 项通过（display2.log） |
| 首个待办 | P3.3 榜单与房间隔离、双游戏实机和回归 |
| 验收边界 | 保留两款游戏不同的选牌、回正目标与结算行为。综合联调和玩家验收在 P7 |

**恢复现场**　按[接手顺序](AGENTS.md#接手顺序)核对分支、提交和未跟踪文件。用 `git diff --stat 6ed2b99` 对照 P3，`./scripts/gradle17 --offline build` 回归。日志在 `.local/p3/`。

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
