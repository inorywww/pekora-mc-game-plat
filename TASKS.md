# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **平台优化 · P6 已完成**。[专项计划](DEVELOPMENT_PLAN.md#平台优化专项)已完成 6/7 组。[P6 文档、构建与临时文件管理](docs/common/verification.md#p6-构建流程与临时文件管理)分别验收，3/3 项通过。

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac 源仓库 `feature/platform-optimization`，本轮从干净的 `be3f9a5` 开始。用 `git log --oneline be3f9a5..HEAD` 核对本地提交 |
| 授权范围 | 本轮仅 P6 余项，主 Agent 顺序完成构建、文件管理及回归。按[已确认策略](DISCUSSIONS.md#平台优化决定)小批本地提交，未推送、合并、发布或改正式服 |
| 已验证 | 两次独立全量构建各 1557 项通过，隔离 JAR 与原件一致。工具 63 项通过。只读复查两款游戏 38 张原图及独立服重启证据 |
| 文件管理 | 玩家确认的 6 项已清理一次，授权已用完。两款 `p501` 仅移除世界副本，原图和日志保留。其余 4 项为旧隔离构建的重复中间文件。复盘无候选。后续任何清理先列范围并重新确认 |
| 首个待办 | 待授权后从 P7 综合回归开始，分组列出独立服联调、差异审查和玩家验收。未实测部分见各组[验证记录](docs/common/verification.md)。保留原试玩世界的车万女仆依赖和验收证据 |

**恢复现场**　按[接手顺序](AGENTS.md#接手顺序)核对分支、提交及未跟踪文件。日常回归用 `python3 -B scripts/maintenance/verify.py build`，全量验证见[构建命令](docs/common/development.md#离线构建验证)。用 `python3 -B scripts/maintenance/storage.py` 只读盘点，`python3 -B scripts/playtest/scenes.py both p502 --deal --check` 和 `python3 -B scripts/playtest/recovery.py p4both01 --check` 只读复查。重新实测必须换新用例名。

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
