# 当前任务与交接

## 当前步骤与交接

2026-12-29 · [德州扑克新手上手与牌局反馈专项](docs/games/texas_holdem/experience.md)设计 5/5 组，开发完成 0/5 组、8/58 项，T5-A～T5-D 未执行。**第 1 组 1.10 已完成正式同框转场和双端复验，等待玩家查看录屏并确认。**

- Mac `feature/texas-holdem`，正式基线 `20c9dcb`。主 Agent 负责准备、网络、读档、输入和集成，clock 负责引擎计时，panel 负责结算绘制和文案，filmdriver 负责隔离取证。
- 仅第 1 组，按五组正式计划顺序执行。小批本地提交，不推送、合并、发布或改服。清理前先列范围并确认。
- 恢复先查 `git status -sb -uall`、`git log -1 --oneline`、`git diff HEAD --stat` 和 `git diff --stat 20c9dcb -- src/main engine/src/main`。文档检查用 `python3 -B scripts/docs/check.py --compare 20c9dcb`。
- 静态图、动态原型 `dc59ec0` 已确认。实现 `41c0825`、隔离取证 `f81a64f`。定向 199 项、全项目 1,772 项及双端三场通过。见[正式联机验证](docs/games/texas_holdem/experience.md#第-1-组正式联机验证)和 `.local/holdem-experience/g1/formal/clips02/`。
- 首个未完成项 1.10，等待玩家确认亮牌、分筹和移牌的衔接，及无旁白能否读懂输赢与下一步。玩家已确认顶部同框和获胜五张原型 `a395658`，授权基线 `cd87683`。本地实现 `08d7f9a`。主 Agent 负责集成、移牌、输入与双端实录，timing 负责展示时间，table 负责桌面筹码与翻牌。
- 见[正式转场复验](docs/games/texas_holdem/experience.md#第-1-组正式同框转场复验)。最终证据 `.local/holdem-experience/g1/live/clips05/`，检查 `split.mp4`、`fold.mp4`、`final.mp4`。复拍按记录更换隔离场景名。收到反馈后只续 1.10，未授权第 2 组。保留全部证据和存档。

## 独立待反馈与暂缓事项

[阶段 11 已归档](docs/games/texas_holdem/stage11.md#玩家最终验收)，无待验项目。专项单独记录[执行与验收证据](docs/games/texas_holdem/experience.md#执行记录)，不能沿用阶段 11 的玩家结论代签。保留原验收材料与未覆盖环境说明。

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
