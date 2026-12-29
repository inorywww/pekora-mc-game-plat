# 当前任务与交接

## 当前步骤与交接

2026-12-29 · [德州扑克新手上手与牌局反馈专项](docs/games/texas_holdem/experience.md#分组与依赖)设计 5/5 组，玩家验收 1/5 组，完成 34/58 项，T5-A～T5-D 未执行。**第 1 组已验收，第 2 组 11/12 项，2.13 待验收。第 3 组正式实现和联机验证 14/14 项，已收到试玩反馈。四点修订已本地提交，2.13 和第 3 组待玩家复验。未启动第 4 组。**

- Mac `feature/texas-holdem`，从 `2bc3296` 接入第 3 组。服务端和协议 `3af6ed7`、音效 `6749e76`、客户端 `22aa48f`、联机用例 `c35562d`、回执测试 `610c59a`、多人平分简中人数 `d5a7ba0`。隔离构建 1821 项通过，见 `.local/checks/20261229-155521-9b54c505/`。主 Agent 集成与验证，世界表现、界面与联机用例并行。看[三段实机视频与验证](docs/games/texas_holdem/experience.md#第-3-组正式实现与联机验证)，文件在 `.local/holdem-experience/g3/live/clips02/`。保留两轮录制的原始帧、音轨、专用世界和前两组证据，勿动原试玩世界。
- 玩家已在 `2826daa` 原世界试玩 2.13 和第 3 组，正常保存退出。基线 `4139e7c`，已按授权修复准备房层级、回合布局、快捷金额叠字和通知加号。弹窗 `04b4f60`，用例 `0836b64`，公共布局与金额解释 `4d2bf79`。见[实机对照与复验](docs/games/texas_holdem/experience.md#四点修订与回合布局复验)。隔离全量 1825 项通过，见 `.local/checks/20261229-163347-19e92b00/`。新证据位于 `.local/holdem-experience/g3/live/` 的 `clipswide02/` 和 `clipsreview02/`，先对照 own.png 与 waiting.png，再看 four.mp4 及 room.mp4。保留其余肯定反馈，暂不勾选 2.13 或整组玩家验收。
- 恢复先查 `git status -sb -uall`、`git log -1 --oneline`、`git diff HEAD --stat`。复核 `python3 -B scripts/maintenance/verify.py test` 和 `python3 -B scripts/docs/check.py --compare 08b0c80`。联机复拍按记录取新编号，禁用原世界。小批本地提交，不推送、合并、发布或改服。清理前先列范围并确认。
- 第 1 组实现 `08d7f9a`，取证 `c53536b`，见[玩家验收](docs/games/texas_holdem/experience.md#第-1-组玩家验收)与[实录和测试](docs/games/texas_holdem/experience.md#第-1-组正式同框转场复验)。保留 `.local/holdem-experience/g1/live/clips05/`。
- **2.13 仍待玩家验收，玩家已明确继续推进第 3 组。** 第 2 组[静态图](docs/games/texas_holdem/experience.md#第-2-组静态效果图)、[动态原型](docs/games/texas_holdem/experience.md#第-2-组动态原型)已确认，计时 `ef25850`、界面 `24bb640`、用例 `f6eebba`。[四场景实录](docs/games/texas_holdem/experience.md#第-2-组正式实现与联机验证)后调整图鉴与齿轮对齐，`b88e997` [单图复验](docs/games/texas_holdem/experience.md#图鉴与齿轮对齐)通过。保留 `.local/holdem-experience/g2/`、原始帧、音轨和各轮世界。待复核上述修订和首次操作反馈。原世界试玩沿用 `./scripts/gradle17 -Pplay -PwithMaid runClient`，保留原存档和女仆依赖。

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
