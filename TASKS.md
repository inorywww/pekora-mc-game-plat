# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **阶段 11 德州扑克完成 48/50 项、8/9 组，玩家验收 3/4。玩家已确认 T2、T3 通过，下一步由玩家在 Windows 验收 T4。**

[Windows 验收候选](docs/games/texas_holdem/stage11.md#windows-验收候选) · [九组计划](docs/games/texas_holdem/plan.md#第九组-综合验收) · [T4 核对步骤](docs/games/texas_holdem/plan.md#四次玩家试玩与验收)

| 接手项 | 现场 |
| --- | --- |
| 基线 | Mac `feature/texas-holdem`，候选源码 `cdd069e`，本轮仅更新验收记录。Mac 试玩 `huiPlay3` 已保存停服 |
| 授权 | 按玩家要求标记 T2、T3 通过，提供本地 JAR。仅本地提交，不推送、合并、对外发布、共享或改服，清理前先列范围并确认 |
| 分工 | 主 Agent 核验构建、包内容与记录。玩家在 Windows 使用同一候选进行最终验收 |
| 续接 | 核对 `git status -sb -uall`、`git log -1 --oneline`、`git diff HEAD --stat`、`git diff --stat cdd069e` 和下方候选摘要。首个未完成项为 11.3.34 操作录像与体验复核。11.3.35 T4 等待 Windows 反馈，不重复启动 Mac 试玩 |

**候选核对**　`shasum -a 256 .local/delivery/texas-t4-c76b8ab79ce8/pekora_game_plat-0.1.0-SNAPSHOT.jar` 应与[阶段记录](docs/games/texas_holdem/stage11.md#windows-验收候选)一致。若改动运行代码或资源，重新评估影响、构建和验收范围。第九组原回归证据在 `.local/holdem-g9/`，当前构建日志在 `.local/holdem-result/t4-cdd069e/build.log`。文档检查用 `python3 -B scripts/docs/check.py --compare 6e6cdb7`。

## 独立待反馈与暂缓事项

- [11.3.34、11.3.35](docs/games/texas_holdem/plan.md#第九组-综合验收) 分别记录操作复核与 Windows T4 反馈。保留未实测的范围，暂不勾选阶段 11。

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
