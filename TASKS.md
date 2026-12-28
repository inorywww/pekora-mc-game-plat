# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **平台优化 · P7 综合回归与最终验收**。[专项计划](DEVELOPMENT_PLAN.md#平台优化专项)已完成 6/7 组。

| 接手项 | 现场 |
| --- | --- |
| 分支与基线 | Mac 源仓库 `feature/platform-optimization`，由干净的 `5224e4b` 起步。专项与 main 的共同基线为 `b540912` |
| 授权范围 | P7，主 Agent 统筹分组、共享构建、测试服、审查及交接。按[已确认策略](DISCUSSIONS.md#平台优化决定)小批本地提交，不推送、合并、发布或操作正式服。之前的清理授权已用完，任何新清理先列范围并确认 |
| 分组与次序 | P7.1 全量构建、工具与固定机位。P7.2 新世界独立服重启及多客户端联调。P7.3 专项分支差异审查、修复与复测。P7.4 玩家最终体验，收到反馈后单独记录 |
| 已核实 | [P7 验收记录](docs/common/verification.md#p7-综合回归与最终验收) 3/4 项通过。P7.1 构建、工具与固定场景，P7.2 双桌重启及三轮一服三端，P7.3 按 Bugbot 流程就地审查。测试服与自动化客户端均已退出 |
| 首个待办 | P7.4 收集玩家在两款游戏中的实体键鼠、切焦、发牌音画反馈。未收到确认前不勾 P7 或整组。若反馈涉及共用操作，先核查另一款游戏 |
| 边界 | 不自动操作或关闭玩家世界。原试玩必须保留车万女仆，启动前核查是否已运行。自动化静音与模拟前台不能替代玩家体验 |

**恢复现场**　按[接手顺序](AGENTS.md#接手顺序)核对工作区。用 `git log --oneline 5224e4b..HEAD` 核对本轮提交。按[玩家最终体验](docs/common/verification.md#p74-玩家最终体验)执行，启动命令为 `./scripts/gradle17 --offline -PwithMaid -Pplay runClient`。已有证据可用 `python3 -B scripts/playtest/scenes.py both p701 --deal --check` 和 `python3 -B scripts/playtest/recovery.py p7both01 --check` 只读复查。重跑自动化必须另取新用例名。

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
