# 当前任务与交接

## 当前步骤与交接

2026-12-29 · [德州扑克新手上手与牌局反馈专项](docs/games/texas_holdem/experience.md)设计 5/5 组，开发完成 0/5 组、8/58 项，T5-A～T5-D 未执行。**第 1 组正式开发、回归与实录已完成，1.10 顶部同框与右上角获胜五张方案已确认，移牌原型待玩家查看，正式转场待改和复验。**

- Mac `feature/texas-holdem`，正式基线 `20c9dcb`。主 Agent 负责准备、网络、读档、输入和集成，clock 负责引擎计时，panel 负责结算绘制和文案，filmdriver 负责隔离取证。
- 仅第 1 组，按五组正式计划顺序执行。小批本地提交，不推送、合并、发布或改服。清理前先列范围并确认。
- 恢复先查 `git status -sb -uall`、`git log -1 --oneline`、`git diff HEAD --stat` 和 `git diff --stat 20c9dcb -- src/main engine/src/main`。文档检查用 `python3 -B scripts/docs/check.py --compare 20c9dcb`。
- 静态图、动态原型 `dc59ec0` 已确认。实现 `41c0825`、隔离取证 `f81a64f`。定向 199 项、全项目 1,772 项及双端三场通过。见[正式联机验证](docs/games/texas_holdem/experience.md#第-1-组正式联机验证)和 `.local/holdem-experience/g1/formal/clips02/`。
- 首个未完成项 1.10。底部两栏用途不明，亮牌缺少提示、衔接生硬。新版顶部同框静态示意已确认。本轮基线 `cfd6ffb`，主 Agent 已完成[获胜五张原型](docs/games/texas_holdem/experience.md#第-1-组获胜五张原型) `a395658` 和三段实录。右上角只显示赢家实际五张，有效公共牌与底牌从原位重排，不增加悬停。先看 `.local/holdem-experience/g1/best/take06/clips/highlights.mp4`，待玩家确认并授权接入。复录按原型命令换新名，如 `holdem-g1flow07`。正式版仍须另做联机实录和验收，未授权第 2 组。保留全部证据和存档。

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
