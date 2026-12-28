# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **阶段 11 德州扑克 48/50 项、8/9 组，玩家验收 3/4。** T1～T3 已验收。[美术还原和三机位录像](docs/games/texas_holdem/stage11.md#第四组美术还原与正式三机位)完成自动核对，11.3.34 等待玩家复核，11.3.35 由玩家在 Windows 验收 T4。

[九组计划](docs/games/texas_holdem/plan.md#第九组-综合验收) · [T4 核对步骤](docs/games/texas_holdem/plan.md#四次玩家试玩与验收) · [每次界面或交互变化的交付要求](docs/common/development.md#截图与实机录屏交付)

| 接手项 | 现场 |
| --- | --- |
| 基线与分工 | Mac `feature/texas-holdem` 从 `37875fb` 开始。主 Agent 负责实桌、集成、取证、测试与复查，德州界面独立分工。正式代码 `68051ce`，录制和交付规则 `bd01a41` |
| 授权 | 按第四组画面恢复美术，保留后续布局和功能。每次界面或交互变化须同时展示当前截图与实机录屏。仅本地提交，不推送、合并、对外发布、共享或改服，清理前列范围并确认 |
| 续接 | 用 `git status -sb -uall`、`git log -1 --oneline`、`git diff HEAD --stat`、`git diff --stat 68051ce -- src/main` 核对现场。先接 11.3.34 画面和操作反馈，再核对 Windows T4，不重复启动 Mac 人工试玩 |

**候选核对**　`shasum -a 256 .local/delivery/texas-art-95db3a41656b/pekora_game_plat-0.1.0-SNAPSHOT.jar` 应与[阶段记录](docs/games/texas_holdem/stage11.md#第四组美术还原与正式三机位)一致。原 `texas-t4-c76b8ab79ce8` 不含本轮画面。保留 `.local/holdem-art/` 下的日志和 `texas-jade03.zip`、各次采图与存档。正式代码或资源变更后重建，影响界面或交互时复拍。文档检查用 `python3 -B scripts/docs/check.py --compare 6e6cdb7`。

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
