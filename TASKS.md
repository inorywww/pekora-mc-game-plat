# 当前任务与交接

## 当前步骤与交接

2026-12-29 · [德州扑克新手上手与牌局反馈专项](docs/games/texas_holdem/experience.md#分组与依赖)设计 5/5 组，完成 1/5 组、20/58 项，T5-A～T5-D 未执行。**第 1 组已正式验收，第 2 组正式实现与联机验证已完成，11/12 项，2.13 继续待验收。第 3 组静态稿及通知交互已确认，本轮授权仅到动态原型。**

- Mac `feature/texas-holdem`，第 1 组正式实现 `08d7f9a`，取证记录 `c53536b`。见[玩家验收](docs/games/texas_holdem/experience.md#第-1-组玩家验收)与[实录和测试](docs/games/texas_holdem/experience.md#第-1-组正式同框转场复验)。保留 `.local/holdem-experience/g1/live/clips05/`、原始证据和存档。
- 第 3 组从 `7994b17` 续接，[修订稿](docs/games/texas_holdem/experience.md#第-3-组本把记录修订)已确认。主 Agent 在 `.local/holdem-experience/g3/demo/` 制作独立 Java 17 动态原型与场景断言，分工合成动作音效与编码有声视频。[五个片段](docs/games/texas_holdem/experience.md#第-3-组动态原型)已生成并复核，先看同目录 `holdem-group3.mp4`，等玩家确认。未授权正式接入，首个正式项为 3.1，0/14。
- 恢复先查 `git status -sb -uall`、`git log -1 --oneline`、`git diff HEAD --stat`。核对[第 3 组 14 项](docs/games/texas_holdem/experience.md#第-3-组知道谁刚刚做了什么)、[计时边界](docs/games/texas_holdem/experience.md#计时与衔接)与[五组顺序](docs/games/texas_holdem/experience.md#五组建议顺序)。原型经玩家确认并授权后再接入正式实现及实机复验。保留小批本地提交，不推送、合并、发布或改服。清理前先列范围并确认。
- **2.13 仍待玩家验收，玩家已明确继续推进第 3 组。** 第 2 组[静态图](docs/games/texas_holdem/experience.md#第-2-组静态效果图)、[动态原型](docs/games/texas_holdem/experience.md#第-2-组动态原型)已确认，计时 `ef25850`、界面 `24bb640`、用例 `f6eebba`。[四场景实录](docs/games/texas_holdem/experience.md#第-2-组正式实现与联机验证)后调整图鉴与齿轮对齐，`b88e997` [单图复验](docs/games/texas_holdem/experience.md#图鉴与齿轮对齐)通过。保留 `.local/holdem-experience/g2/`、原始帧、音轨和各轮世界。待收集首次操作停顿、误点和遮挡反馈。原世界试玩沿用 `./scripts/gradle17 -Pplay -PwithMaid runClient`，保留原存档和女仆依赖。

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
