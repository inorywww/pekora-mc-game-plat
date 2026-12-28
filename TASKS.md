# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **平台优化 · P6 构建流程与临时文件管理**。[专项计划](DEVELOPMENT_PLAN.md#平台优化专项)已完成 5/7 组，P6 的[文档整理](docs/common/documentation_plan.md#d5-核对记录)已通过 5/5 组。

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac 源仓库 `feature/platform-optimization`，由干净的 `be3f9a5` 开始。[P5 验证记录](docs/common/verification.md#p5-动画时序事件与可复用特效) |
| 授权范围 | 仅 P6 余项，按[已确认策略](DISCUSSIONS.md#平台优化决定)小批本地提交。不推送、合并、发布或改正式服。清理前先列范围并取得确认，本轮尚未获清理授权 |
| 分工与次序 | 主 Agent 依次负责 P6.2 构建与校验、P6.3 只读盘点与受控管理，两项各自验证并回归。P6.1 为已完成的文档整理 |
| 首个待办 | P6.2 四种构建验证通过，独立全量两次各 1557 项，JAR 与原件一致。待 P6.3 按目录标记和验收依赖区分保护项、候选副本，验证确认流程 |
| 验收边界 | 使用独立输出进行全量构建，不清理现有文件。玩家存档、模板、手动联机、验收证据和交付件保留。P7 综合联调与玩家验收待做 |

**恢复现场**　按[接手顺序](AGENTS.md#接手顺序)核对分支、提交和未跟踪文件。用 `git log --oneline be3f9a5..HEAD` 核对 P6 提交，按[离线构建验证](docs/common/development.md#离线构建验证)用 `python3 -B scripts/maintenance/verify.py build` 回归。已有场景用 `python3 -B scripts/playtest/scenes.py both p502 --deal --check` 只读复查。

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
