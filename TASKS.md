# 当前任务与交接

## 当前步骤与交接

2026-12-29 · [德州扑克阶段 11 已归档](docs/games/texas_holdem/stage11.md#玩家最终验收)，9/9 组、50/50 项、T1～T4 全通过。当前按玩家要求单独规划新手上手和牌局反馈优化。

- Mac `feature/texas-holdem`，专项草案基线 `eb049af`，正式代码 `402096c`。本轮按用户要求修改 `AGENTS.md` 的讨论汇报规则，已有的打包说明变更保持原样，不纳入提交。
- 主 Agent 负责更新当前讨论规则和专项范围。仅讨论与规划，不写功能代码、不启动试玩、不重新打包。仅本地提交，未授权推送、合并、发布、上传、改服。任何清理先列范围并确认。
- 接手先查 `git status -sb -uall`、`git log -1 --oneline`、`git diff HEAD --stat`、`git diff --stat 402096c -- src/main engine/src/main`。最近交付与取证见[四处界面反馈复验](docs/games/texas_holdem/stage11.md#四处界面反馈复验)。文档用 `python3 -B scripts/docs/check.py --compare 97a455c`。

## 独立待反馈与暂缓事项

阶段 11 无待验项目。验收归档提交 `1aa0be4`。保留原验收材料与未覆盖环境说明。

[德州新手上手与牌局反馈专项](docs/games/texas_holdem/experience.md)的[前四组设计已确认](docs/games/texas_holdem/README.md#新手上手与牌局反馈讨论清单)，未进入开发。取消上一把结果回看，保留本把行动记录和当次结算。接续[第 5 组综合体验验收讨论](docs/games/texas_holdem/experience.md#第-5-组验证第一次能独立玩完)，先确认新手独立试玩、分配与计时复核、回归范围和交付证据。每轮涉及界面或交互时必须展示[当次截图和实机录屏](docs/common/development.md#截图与实机录屏交付)。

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
