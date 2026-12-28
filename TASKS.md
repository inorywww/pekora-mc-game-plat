# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **平台优化 · P5 已完成**。[专项计划](DEVELOPMENT_PLAN.md#平台优化专项)已完成 5/7 组。[P5 实机对照与回归](docs/common/verification.md#p5-动画时序事件与可复用特效) 3/3 项通过。

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac 源仓库 `feature/platform-optimization`，P5 从干净的 `39d0764` 开始。用 `git log --oneline 39d0764..HEAD` 核对本地提交 |
| 授权范围 | 本轮仅 P5，主 Agent 顺序完成两款客户端、测试工具与回归。按[已确认策略](DISCUSSIONS.md#平台优化决定)小批本地提交，未推送、合并、发布或改正式服 |
| 已验证 | 同帧发牌、事件去重、飞牌与报单，修复重复刷新截断、换人提示和头像提前显示。最终干净构建 1557 项、工具 13 项通过。日志 `.local/p5/`。两款 `p502` 各 7 张原图，保留 `p501` 修复前对照 |
| 首个待办 | 待授权后从 P6 构建流程开始，再做临时文件管理，分别验收。[文档整理 D1～D5](docs/common/documentation_plan.md#d5-核对记录)已完成。清理前先列范围并确认 |
| 验收边界 | P7 综合回归、独立服联调、审查与玩家验收待做。保留原试玩世界及车万女仆、交付件和验收证据，不复用已有测试目录 |

**恢复现场**　按[接手顺序](AGENTS.md#接手顺序)核对分支、提交和未跟踪文件。用 `./scripts/gradle17 --offline build` 回归。按[固定场景](docs/common/development.md#两款游戏固定场景)执行 `python3 -B scripts/playtest/scenes.py both p502 --deal --check` 只读复查。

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
