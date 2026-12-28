# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **平台优化 · [P3 公共界面、输入与跨游戏交互规范](docs/common/verification.md#p3-公共界面输入与跨游戏交互规范) 3/3 项自动验证通过。** [专项计划](DEVELOPMENT_PLAN.md#平台优化专项)已完成 3/7 组。

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac 源仓库 `feature/platform-optimization`，P3 从干净的 `6ed2b99` 开始。下轮核对本地 HEAD |
| 授权范围 | 仅 P3，主 Agent 顺序完成共用界面、两款游戏与回归。按[已确认策略](DISCUSSIONS.md#平台优化决定)小批本地提交，未推送、合并、发布或改正式服 |
| 当前结果 | [公共输入与界面](docs/common/architecture.md#输入与联动)已接入两款游戏。干净构建 1545 项通过，两个隔离客户端均正常保存退出。日志在 `.local/p3/`，截图位置和未测范围见 [P3 记录](docs/common/verification.md#p3-公共界面输入与跨游戏交互规范) |
| 首个待办 | P4 固定场景、实机截图与独立服联调工具，尚未开始。获授权后先盘点已有隔离驱动和证据，按[截图要求](docs/common/development.md#游戏截图验证)和[本机三人联调](docs/common/development.md#本机三人联机测试)划分组内任务 |
| 验收边界 | 综合联调和玩家验收在 P7。保留原试玩世界及车万女仆，不复用已完成的测试目录，不清理旧证据 |

**恢复现场**　按[接手顺序](AGENTS.md#接手顺序)核对分支、提交和未跟踪文件。用 `git log --oneline 6ed2b99..HEAD` 核对 P3 本地提交，`./scripts/gradle17 --offline build` 回归。两款游戏的共用行为见[跨游戏交互规范](docs/common/gameplay.md#跨游戏交互规范)。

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
