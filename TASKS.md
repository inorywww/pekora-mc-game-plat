# 当前任务与交接

## 当前步骤与交接

2026-12-29 · [德州扑克新手上手与牌局反馈专项](docs/games/texas_holdem/experience.md#分组与依赖)设计 5/5 组，玩家验收 3/5 组，完成 35/58 项，T5-A～T5-D 未执行。**2.13 和第 3 组已通过玩家验收。第 4 组静态稿与动态原型均已确认，已授权第 4 组正式开发和实机取证。**

- Mac `feature/texas-holdem`，基线 `361051b`。原试玩世界已保存退出。主 Agent 负责比牌、结算界面、音效、集成回归与交接，分工为引擎与同步时间、世界筹码、隔离联机场景。首个未完成项为 [4.1](docs/games/texas_holdem/experience.md#第-4-组看懂比牌和每一笔筹码)。静态稿确认记录 `bf7e5c5`。恢复核对 `./scripts/gradle17 --offline :engine:test :test` 和 `.local/holdem-experience/g4/live/`，用专用联机世界验证 4.12。
- [第四组静态效果图与复现命令](docs/games/texas_holdem/experience.md#第-4-组静态效果图)以 `1645d9a` 为基线。原图和索引在 `.local/holdem-experience/g4/v1/preview/`，优先核对 03、07、15～18。
- [第 4 组动态原型与复查](docs/games/texas_holdem/experience.md#第-4-组动态原型)在 `.local/holdem-experience/g4/demo/`。先看 `take01/holdem-group4.mp4`，补充片 `detail01/examples.mp4`。本机 JDK 17 可在项目根目录按该节复查静态稿一致性与金额。保留时间轴、帧、音轨、核对记录和原型。
- 恢复先查 `git status -sb -uall`、`git log -1 --oneline`、`git diff HEAD --stat`。文档验证用 `python3 -B scripts/docs/check.py --compare 08b0c80`。按可独立验证的改动本地提交，不推送、合并、发布或改服。清理前先列范围并确认。
- [2.13 与第 3 组玩家验收](docs/games/texas_holdem/experience.md#213-与第-3-组玩家验收)通过。准备房层级、回合布局、快捷金额和通知加号的[四点修订与实录](docs/games/texas_holdem/experience.md#四点修订与回合布局复验)已归档。隔离全量 1825 项通过，见 `.local/checks/20261229-163347-19e92b00/`。保留前三组 `.local/holdem-experience/` 下的原图、录像与来源、各轮专用世界及原试玩存档。原世界试玩用 `./scripts/gradle17 --offline -Pplay -PwithMaid runClient`，保留女仆依赖。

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
