# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **平台优化 · P1 游戏注册与公共逻辑解耦进行中。** [D5 已归档](docs/common/documentation_plan.md#d5-核对记录)。

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac 源仓库 `feature/platform-optimization`，P1 从干净的 `b83c531` 开始 |
| 授权范围 | 仅 [P1](DEVELOPMENT_PLAN.md#平台优化专项)，主 Agent 负责接口、接线和回归。按[已确认策略](DISCUSSIONS.md#平台优化决定)做可回退的本地提交，不推送、合并、发布或改正式服 |
| 分项 | P1.1 游戏定义、专属桌注册和开局资格。P1.2 会话开局、存取、结算与旧档保护。P1.3 桌面渲染分派、范围及组末回归 |
| 已验证 | P1.1 注册与房间测试 15 项。P1.2 共用类型迁移后全量 1525 项，会话分派定向 103 项，三端驱动编译、`p1recovery` 独立服原地重读、旧局重开与重启去重均通过，已正常停服 |
| 首个待办 | P1.3 按 ID 分派桌面渲染与可见范围，组末全量回归及审查。两款游戏的座次、规则、存档格式与协议保持不变 |
| 阻塞 | 无。综合实机联调与人工验收在 P7 |

**恢复现场**　按[接手顺序](AGENTS.md#接手顺序)核对分支、提交和未跟踪文件。用 `git diff --stat b83c531` 对照改动，`./scripts/gradle17 --offline build` 回归，日志保留在 `.local/p1/`。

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
