# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **平台优化 · P5 动画时序、事件与可复用特效**。[专项计划](DEVELOPMENT_PLAN.md#平台优化专项)已完成 4/7 组。

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac 源仓库 `feature/platform-optimization`，由干净的 `39d0764` 开始。[P4 验证工具](docs/common/verification.md#p4-固定场景实机截图与独立服联调工具)已通过 |
| 授权范围 | 仅 P5，主 Agent 按依赖顺序完成两款游戏共用实现、测试和回归。按[已确认策略](DISCUSSIONS.md#平台优化决定)小批本地提交，不推送、合并、发布或改正式服 |
| 分工与次序 | P5.1 帧内时钟与分批发牌，P5.2 公开事件的延续、去重与中断，P5.3 复用飞牌与报单效果并进行固定机位对照 |
| 首个待办 | P5.1 时序 97 项、P5.2 事件 131 项通过，日志 `.local/p5/`。P5.3 飞牌与报单 399 项通过。两款游戏 p501 七图对照发现头像角标提前显示发完张数。已同步落地数，客户端 816 项和 p502 七图复验通过。待提交采样工具并完成组末回归 |
| 验收边界 | 综合联调和玩家验收在 P7。保留原试玩世界及车万女仆，不复用已完成的测试目录，不清理旧证据 |

**恢复现场**　按[接手顺序](AGENTS.md#接手顺序)核对分支、提交和未跟踪文件。用 `git log --oneline 39d0764..HEAD` 核对 P5 本地提交，`./scripts/gradle17 --offline build` 回归。参考[固定场景](docs/common/development.md#两款游戏固定场景)，P4 对照用例为 `p403`。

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
