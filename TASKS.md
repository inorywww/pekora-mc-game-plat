# 当前任务与交接

## 当前步骤与交接

2026-12-29 · [德州扑克新手上手与牌局反馈专项](docs/games/texas_holdem/experience.md#分组与依赖)设计 5/5 组，玩家验收 4/5 组，完成 47/58 项。**第 5 组 1/12，T5-A 双人整场通过。5.1 待修复复测，5.2 待补多人对照。**

- 本次授权仅限 [5-A](docs/games/texas_holdem/experience.md#双人流程与八席界面实测)，基线 `7640461`，测试 `9bc213e`。主 Agent 负责隔离实测、证据、审查和交接，子 Agent 协助布局与固定场景、首手推演、编码。德州定向 276 项通过。双人四把和八席固定局面已实拍，隔离客户端和本机服均已退出。未改正式代码、原试玩世界或实服。
- 待授权 [5-B](docs/games/texas_holdem/experience.md#第-5-组验证第一次能独立玩完)，从 5.5 四人固定复杂牌例开始，接 5.6 八人整场，补齐 5.2 三名与七名陪玩的节奏。5.1 的河牌牌背越框、桌面筹码数字遮挡留给 5-D 修复重拍。5-E 最后在真实服务器集中游玩。恢复时先核对 Git 和 `python3 -B .local/holdem-experience/g5a/live/encode.py 01 --info`。不推送，清理前先列范围并确认。
- 上轮基线 `bcfcc7f`，第 4 组和首次下注、加注面板已验收，试玩已关闭。
- [上轮玩家验收与退出记录](docs/games/texas_holdem/experience.md#第-4-组与金额面板玩家验收)已归档。`Playground` 全部维度已保存，客户端正常退出。先在隔离环境完成 T5-A～T5-C 和联机恢复，完成回归、修复与候选审查后再安排 T5-D 实服游玩和 5.3 新手反馈。

- 基线 `91b7342`，按玩家反馈只收窄首次下注与加注面板。主 Agent 完成[金额面板收窄复验](docs/games/texas_holdem/experience.md#第-2-组金额面板收窄复验)。外宽 248，德州定向 183 项、独立双端通过。只交付 `run/trio/a/automation-g2step05/screenshots/` 的 `bet-plus.png` 和 `raise-plus.png`。复拍用 `python3 -B .local/holdem-experience/g2/live/step.py 06` 或其他未占用编号。
- 基线 `8fb8e6e`，玩家确认弃牌获胜修订。德州首次下注和加注均为 ±10，同时取消手输，其他交互不变。主 Agent 完成[金额微调复验](docs/games/texas_holdem/experience.md#第-2-组首次下注和加注微调复验)，子 Agent 调整依赖手输的两个旧测试驱动。德州定向 183 项和隔离双端通过，只交付 `run/trio/a/automation-g2step03/screenshots/` 的 `bet-plus.png`、`raise-plus.png` 两张原图。原试玩世界未操作。
- 上轮基线 `f3a78e7`，仅改第 4 组弃牌获胜。主 Agent 负责实现、旧档兼容与双端实拍，子 Agent 复核旧档并调整既有计时断言。[第 4 组弃牌获胜同框复验](docs/games/texas_holdem/experience.md#第-4-组弃牌获胜同框复验)核对同框退回 60、收池和发奖 40。第 07 轮双端八例通过，弃牌录像有 337 毫秒采集间隔。代码与测试 `47550e5`。修正弃牌方的提示后，第 08 轮双端复拍通过，常规和隔离全量各 1,848 项通过。玩家确认 `.local/holdem-experience/g4/live/capture08/fold.mp4` 中的弃牌获胜修订，整组验收另记。复核用 `python3 -B .local/holdem-experience/g4/live/fold_only.py 08 --shots`。
- 上次 `f3a78e7` 试玩期间未发送关停或重启指令。`.local/holdem-experience/g4/play-f3a78e7-01.log` 显示 18:59:33 退出，18:59:34 Playground 全部维度已保存，触发原因未知。其后按玩家要求以 `bcfcc7f` 重启试玩，见上方记录。保留原档和所有证据。
- 前轮基线 `aed2b6d`，客户端与回归 `cb08866`。[退款落地复验](docs/games/texas_holdem/experience.md#第-4-组退回筹码落地复验)中的多人退款说明沿用，弃牌局改按本轮。旧版对照在 `.local/holdem-experience/g4/live/capture06/highlights.mp4`，第 5.51 秒起为弃牌局。
- Mac `feature/texas-holdem`，基线 `361051b`，授权记录 `426bd14`。第 4 组 4.1～4.10、4.12 共 11 项完成。[正式实现与联机验证](docs/games/texas_holdem/experience.md#第-4-组正式实现与联机验证)包含服务端时间轴 `3740c07`、桌面 `39c4d68`、同框结算 `93442f1`、双端用例 `bc97bb4`。德州定向 264 项、隔离全量 1,839 项及八个联机牌例通过。两端和本机测试服均已退出，未启动原试玩世界。
- [第四组静态效果图与复现命令](docs/games/texas_holdem/experience.md#第-4-组静态效果图)以 `1645d9a` 为基线。原图和索引在 `.local/holdem-experience/g4/v1/preview/`，优先核对 03、07、15～18。
- 上轮基线 `a10c3a0`，计时与恢复 `56fd46b`，退款画面 `a82c11e`。[退款和亮牌节奏复验](docs/games/texas_holdem/experience.md#第-4-组退款与亮牌节奏复验)已通过当轮自动验证。定向 268 项、隔离全量 1,843 项及双端八例通过。旧版对照用 `.local/holdem-experience/g4/live/capture04/highlights.mp4`，14.3 秒切到四人局。重点看三人先退 900 再统一亮牌、转牌和河牌各 1.2 秒、普通亮牌 2.5 秒。复核原图与两端记录用 `python3 -B .local/holdem-experience/g4/live/pace_capture.py 04 --shots`。双端及测试服已退出，原试玩世界未启动。保留第 03 轮对照、第 04 轮复拍、所有世界与证据。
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
