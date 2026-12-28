# 当前任务与交接

## 当前步骤与交接

2026-12-29 · [德州扑克新手上手与牌局反馈专项](docs/games/texas_holdem/experience.md)设计 5/5 组，开发完成 0/5 组、0/58 项，T5-A～T5-D 未执行。**已授权第 1 组，1.1 三张静态图待玩家确认。**

- Mac `feature/texas-holdem`，开工基线 `7771256`，工作区干净。正式代码与 `402096c` 一致。主 Agent 负责本组设计、实现与验证。
- 仅第 1 组，按五组正式计划顺序执行。小批本地提交，不推送、合并、发布或改服。清理前先列范围并确认。
- 恢复先查 `git status -sb -uall`、`git log -1 --oneline`、`git diff HEAD --stat` 和 `git diff --stat 7771256 -- src/main engine/src/main`。文档检查用 `python3 -B scripts/docs/check.py --compare 7771256`。
- 首个未通过项为[第 1 组 1.1](docs/games/texas_holdem/experience.md#第-1-组先讲清一手与一场)。先查[图稿与时点](docs/games/texas_holdem/experience.md#第-1-组静态效果图)，本机 `.local/holdem-experience/g1/v2/` 为按反馈精简底栏后的待确认版本，保留 v1。须等玩家确认布局后再做最小动态原型，验证后再正式开发与复验。每次界面或交互变更都须交付[当次原图与实机录屏](docs/common/development.md#截图与实机录屏交付)。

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
