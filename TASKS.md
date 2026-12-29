# 当前任务与交接

## 当前步骤与交接

2026-12-29 · 玩家验收牌型图鉴和普通按钮通过。基线 `2373e17`，版本提交 `b8be8c8`，[0.1.1 本地打包](docs/games/texas_holdem/experience.md#011-本地打包)已交付，1,880 项测试全部通过。主 Agent 完成独立构建、核包、复制与复查，另行只读核对后续计划。恢复查 `git status -sb -uall`、`git log -2 --oneline`、`.local/checks/20261229-231206-ec68e46a/result.json` 和 `shasum -a 256 ../../../mc_mod_publish/jars/pekora_game_plat-0.1.1.jar`。相邻 SNAPSHOT 为旧包，均保留。5-E 待验收，继续暂时跳过。未推送、未上传、未部署，清理前列范围并确认。

2026-12-29 · 基线 `075b028`，[德州指针图鉴与全模组普通按钮松开确认](docs/games/texas_holdem/experience.md#指针图鉴与按钮松开确认)已通过隔离验证和玩家验收。主 Agent 负责共用输入、德州、集成与复核，准备房与局外管理、四色牌、斗地主并行接入。本地 `609bde5`、`5e20fc0`，恢复先查 `git status -sb -uall`、`git log -3 --oneline`、`.local/holdem-polish/guide/live/capture94/straight.png`。原图核对用 `python3 -B .local/holdem-polish/guide/live/panels94.py`，全量回归见 `.local/checks/20261229-225732-a197afb5/result.json`。5-E 待验收，继续跳过。未更新候选。不推送，清理前先列范围并确认。

2026-12-29 · 基线 `7d887f0`，[本把记录移到右下与结算闪烁修正](docs/games/texas_holdem/experience.md#小地图避让与结算闪烁修正)已完成隔离实测，待玩家确认。主 Agent 负责结算交接、回房、联调和审查，记录区布局测试与隔离小地图配置并行核对。恢复先查 `git status -sb -uall`、`git log -3 --oneline`、`.local/holdem-polish/duel/live/capture92/`，定向复查用 `./scripts/gradle17 --offline :test --tests 'dev.gameplat.common.client.texasholdem.*'`。本轮未更新 5-D4 候选，5-E 仍暂时跳过。不推送、不投放，清理前先列范围并确认。

2026-12-29 · [德州扑克桌生存合成](docs/games/texas_holdem/rules.md#生存合成)已按确认方案补齐，[全量回归和隔离实机验证](docs/games/texas_holdem/stage11.md#验收后补充牌桌生存合成)通过。基线 `c95ab06`，主 Agent 负责配方、配方书、测试与交接，另行只读核对自动化入口。实测客户端已退出。恢复时查 `.local/checks/20261229-221128-7c491c18/result.json`，定向复查用 `./scripts/gradle17 --offline :test --tests '*FurnitureRecipeTest'`。新配方仅在本地，原 5-D4 候选不含此改动。

2026-12-29 · [德州扑克新手上手与牌局反馈专项](docs/games/texas_holdem/experience.md#分组与依赖)设计 5/5 组，玩家验收 4/5 组，完成 55/58 项。**第 5 组 9/12，5.1、5.2、5.4～5.6、5.8～5.11 已完成，隔离验证 T5-A～T5-C 通过。5-D1～5-D4 玩家验收通过。5-E 待验收，按玩家要求暂时跳过。**

- **专项停在 5-D4 验收后**。保留 `feature/texas-holdem` 与原候选，暂不启动实服验收或归档。[后续路线](docs/games/roadmap.md#第四部分--扩展游戏类型)为日麻与川麻、飞行棋、中世纪地产棋。两种麻将共用桌子，先后待定，尚未开工。
- **[5-D4 独立构建与候选审查](docs/games/texas_holdem/experience.md#5-d4-独立构建与候选审查)玩家验收通过**。基线与核验候选 `3395276`，专项正式代码基线 `402096c`，开工 `7771256`。主 Agent 负责核包、回归、实拍、全专项本地 Bugbot 审查与交接，另两项只读核对覆盖历史证据与录音录像。隔离全量 1,862 项通过，双人、四人、八席复拍场次均已退出。5.11 已通过。三段短片、两场完整录像和 30 张原图复核通过。
- 恢复先查 `git status -sb -uall`、`git log -2 --oneline`、`git diff HEAD --stat`。项目根执行 `D4=.local/holdem-experience/g5d4`，`shasum -a 256 -c "$D4/candidate.sha256"` 和 `shasum -a 256 -c "$D4/media.sha256"`，查 `$D4/README.md` 与 `.local/checks/20261229-213241-b5f636ff/result.json`。重建用 `python3 -B scripts/maintenance/verify.py fresh`，核对新指纹后再沿用证据。仅本地提交，不推送、不发布、不动实服和原试玩，清理前列范围并确认。
- **5-E 待验收，暂时跳过**。玩家明确恢复后，首项为 [5.7 真实服务器游玩](docs/games/texas_holdem/experience.md#最后在真实服务器进行真人游玩验收)，至少两名真人，服务端与所有客户端先对指纹。同场单记 5.3 至少一名新手无提示独立体验，最后 5.12 玩家确认与归档。隔离测试不能代替真人，实服不强制断线、重启或固定发牌。涉及投放或实服操作按单独授权处理。
- [5-D3 余数提示与持物视野](docs/games/texas_holdem/experience.md#平分余数提示与持物视野复验)玩家验收通过。基线 `34ba84c`，实现和测试 `7eb6ec0`。四席 3 例、八席持物和空手各 2 例、德州 287 项测试通过。隔离实例已退出，原图见 `run/trio/a/automation-g5bFour71/screenshots/` 及同路径 Four72、Mixed71。
- [5-C 联机恢复与跨游戏回归](docs/games/texas_holdem/experience.md#联机恢复与跨游戏回归)已按授权完成。基线 `a9c51d1`，测试驱动 `36c317a`。主 Agent 负责双端操作、重启、实例调度、取证、回归和审查，子 Agent 分别负责旧档、投影和日志对账、旧游戏测试准备。5 份旧档、两次重启、两端四把和新局、四色牌及斗地主均通过。三款游戏和共用组件定向 1,787 项通过。隔离实例已退出，原试玩、真实服务器未动。
- **5-D1 [等大牌面复验](docs/games/texas_holdem/experience.md#河牌等大入场复验)玩家验收通过**。基线 `4096753`，修订 `38144e9`。主 Agent 完成顶部四张先让位、河牌等大入场、实拍、定向回归及本地 Bugbot 审查，子 Agent 负责读图测量。五个场景首帧和翻正帧均等大。279 项通过，隔离实例已退出。仅截图、仅本地提交，不推送，清理前列范围并确认。
- [初版河牌翻入和窄高窗口](docs/games/texas_holdem/experience.md#河牌翻入与窄高窗口复测)基线 `df04ea1`，实现与测试 `d7460e4`。保留图鉴避让，牌背收窄方案已替换。
- **[5-D2 桌面标记避让](docs/games/texas_holdem/experience.md#桌面标记避让复验)玩家验收通过**。基线 `84706d6`，实现和测试 `d2c9065`。主 Agent 负责客户端修复、集成、实拍和本地 Bugbot 审查，子 Agent 负责临时局面脚本、投影与原图复核。5.1 隔离复测通过。德州 285 项回归通过，隔离实例已退出。依要求仅交付对比原图。余数提示和持物视野复查见 5-D3。
- 在项目根使用 JDK 17 运行 `java -Djava.awt.headless=true .local/holdem-experience/g5d2/live/CheckLayout.java 61 64`。原图在 `run/trio/a/automation-g5aLayout61/screenshots/` 及相同路径的 Layout64。需复拍时用 `python3 -B .local/holdem-experience/g5d2/live/launch.py Layout65`，编号已使用则递增。仅本地提交，不推送，清理前列范围并确认。
- 恢复先核对 `git status -sb -uall`、`git log -2 --oneline`、`git diff HEAD --stat`。5-D1 对照原图在 `run/trio/a/automation-g5aLayout52/screenshots/` 和 `run/trio/a/automation-g5aLayout53/screenshots/`，JDK 17 下运行 `java -Djava.awt.headless=true .local/holdem-experience/g5d1/live/MeasureCards.java 53`。沿用本地提交策略，不推送，清理前列范围并确认。
- 恢复先核对 `git status -sb -uall`、`git log -2 --oneline`、`git diff HEAD --stat`。本机证据根 `.local/holdem-experience/g5c/`。项目根运行 `python3 -B .local/holdem-experience/g5c/audit.py g5cPair01` 和同目录 `video.py g5cPair01`，旧游戏在 `legacy/run.py` 后分别加 `Listen 03 --check`、`Penalty 04 --check`、`Farm 04 --check`。沿用本地提交策略，不推送，清理前列范围并确认。
- [5-B 四人复杂牌例与八席整场](docs/games/texas_holdem/experience.md#四人复杂牌例与八席整场实测)，基线 `7603c3f`，测试驱动 `196c5e5`。主 Agent 负责集成、操作、对账、复测与审查，子 Agent 分别负责四人固定牌例、八席阵容、编码工具和女仆离席复核。五例有声与静音、普通电脑 11 把、女仆混合 13 把均通过，德州回归 276 项通过。隔离实例已退出。保留 Mixed01 失败记录，修正新建测试服的动物配置后 Mixed02 通过。
- 恢复先查 `git status -sb -uall`、`git log -2 --oneline`、`git diff HEAD --stat`。证据在 `.local/holdem-experience/g5b/live/`，复核用 `python3 -B .local/holdem-experience/g5b/live/audit.py Eight01 Mixed02` 和同目录 `mute.py Four01 Four02`。只用带标记的新隔离目录，不动原试玩世界或实服。沿用本地提交策略，不推送，清理前先列范围并确认。
- [5-A](docs/games/texas_holdem/experience.md#双人流程与八席界面实测) 测试 `9bc213e`，德州定向 276 项通过。双人四把和八席固定局面已实拍。河牌越框和桌面筹码数字遮挡已分别在 5-D1、5-D2 复测。5-E 最后在真实服务器集中游玩。未动原试玩世界或实服。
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
