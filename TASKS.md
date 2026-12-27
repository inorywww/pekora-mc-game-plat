# 当前任务与交接

## 当前步骤与交接

**当前进度**　2026-12-27 · `main` 已推送并核对远端 `91ee17e`，`feature/game-feel` 已推送至 `4378904`。阶段 7 已按[朋友自用范围](docs/compatibility/stage7.md#朋友自用验收结论)通过。阶段 9 仍有 9.4.4 的两处界面待实机确认。共享候选仍为 `f4212d0cbaa0`，面板服未更新。

## 当前计划 · 四色牌游玩反馈

**本轮授权**　先审查并推送当前 `feature/game-feel` 的 R1～R6 与 [R7 计划](docs/games/color_cards/plans/game-feel.md#gf8-r7-三组计划)，核对远端后开发第一组。主 Agent 负责审查、推送、渲染接线、集成和隔离验证。选色、素材和声音可并行。R7.1 的新改动保留在本地，R7.2 雷暴与第三组人工验收未开始。

**已确认**　[F-A～F-G 首版 39 项](docs/games/color_cards/decisions.md#游玩反馈优化)与[移除局中主动旁观](docs/games/color_cards/decisions.md#移除局中主动旁观)。保留附近公开桌面。局外人步行、双手空着，潜行右键桌面只打开获授权的接替或清空管理项。开局前查房、本人归位和原权限不变。F-F.3 角色反应、室内雷云适配和新增平局演出暂缓。

**当前步骤**　[GF1～7 和 GF8.1～5](docs/games/color_cards/history/game-feel.md#gf8-综合回归与验收) 自验及审查完成，累计 7/8 阶段、47/48 项。调整前已推送，回读确认 `origin/feature/game-feel` 为 `4378904`，远端 main 仍为 `91ee17e`。[GF8-R1 四项自验与审查](docs/games/color_cards/history/game-feel.md#gf8-r1-界面与女仆头像)、[GF8-R2 六项自验与审查](docs/games/color_cards/history/game-feel.md#gf8-r2-动画节奏与普通功能牌)、[GF8-R3 四项自验与复查](docs/games/color_cards/history/game-feel.md#gf8-r3-惩罚与反制)、[GF8-R4 五项自验与审查](docs/games/color_cards/history/game-feel.md#gf8-r4-转盘与闪电)、[GF8-R5 五项综合自验与审查](docs/games/color_cards/history/game-feel.md#gf8-r5-综合自验与审查)通过，调整进度 24/24 项。

**当前停点**　[R6 已试玩并保存退出](docs/games/color_cards/history/game-feel.md#gf8-r6-最终人工验收)。三项反馈已形成 [R7 设计和四张参考图](docs/games/color_cards/decisions.md#gf8-r7-结算名变色与雷暴)。GF8-R7 未开发，0/3 组、开发与自验 0/18 项。GF8.6 保持未勾选。

**下一步**　推送并核对远端后从[第一组 GF8-R7.1.1](docs/games/color_cards/plans/game-feel.md#第一组-结算与变色)开始，只移除四色牌结算女仆名后缀，再做独立选色动效和声音。第二组做持续雷暴与落雷。前两组仅隔离自验，第三组综合回归、独立服联调和审查通过后，最后再安排带车万女仆的简体中文单客户端试玩，列明体验重点。阶段 9 单独记录。

**恢复基线**　先核对 `git status -sb -uall`、`git log -1 --oneline` 和 `git diff HEAD --stat`，保留 `4378904` 之上的 R1～R5 本地改动，含未跟踪文件。最近一次干净构建通过 1,390 项，见[版本、命令及未测范围](docs/games/color_cards/history/game-feel.md#gf8-r5-综合自验与审查)。本机 `.local/gf8r1` 至 `.local/gf8r5` 只供隔离测试使用。推送前已重跑干净构建，992＋398 项通过，JAR 检查和校验脚本 8 项通过，104 个非文档改动均与 R5 审查时的校验值一致。未同步试玩副本。

德州扑克讨论暂缓，未开始开发。[11-A 八席长圆桌与场制](docs/games/texas_holdem/rules.md)和 [11-B 下注流程](docs/games/texas_holdem/rules.md#下注流程)均已确认。恢复时从 [11-C 比牌与结算](docs/games/texas_holdem/README.md#后续讨论)继续。后续游戏顺序不变。

## 阶段 9 内置 AI 与车万女仆

**推送记录**　2026-12-27 阶段 9 六组开发及两项试玩反馈已随 `f3e7125` 推送至 `feature/ai`。按玩家要求随斗地主、计时与转盘专项一起合入 `main`，9.4.4 的实机复看仍单独保留。

**第一组已完成**　[9.1.1～9.1.4 自动验证](docs/common/verification.md#阶段-9-第一组)通过。主 Agent 完成公共控制、时钟接线、重载与拆桌检查，两款游戏分工完成本席输入、意图适配及测试。针对性 46 项、全量 1,076 项和 JAR 检查通过。没有启动实际客户端或独立服。

**第二组已完成**　[9.2.1～9.2.6 自动验证](docs/common/verification.md#阶段-9-第二组)通过。四色牌、斗地主叫抢及领出跟牌分别开发，主 Agent 完成会话接线、代打限制、私牌对照和整局测试。82 项针对性回归和 600 局自动对战通过。修复明底拦截问题，干净构建 1,118 项通过，JAR 检查通过。

**第三组自动验证通过**　[9.3.1～9.3.3](docs/common/verification.md#阶段-9-第三组)已验，阶段累计 13/26 项。主 Agent 负责阵容、外观同步、战绩及实机联调，房间、会话存读档和模型分工完成。针对性 397 项、干净构建 1,145 项及 JAR 核对通过。三种人数配置完成自动化整局，另在本机独立服用两端核对开局与外观。所有测试进程已关闭。房间协议 v7，混合存档四色牌 v4、斗地主 v2。

**第四组自动验证通过**　[9.1.5～9.1.7 验证记录](docs/common/verification.md#阶段-9-第四组)已归档，9.1 共 7/7 项，阶段累计 16/26 项。公共计时、世界与存档由主 Agent 集成，两款会话、战绩和托管显示并行完成。针对性 285 项、干净构建 1,171 项和 JAR 核对通过。房间协议 v7、四色牌 v19、斗地主 v4。该组未启动客户端或服务端。

**第五组自动验证通过**　[9.3.5～9.3.9 验证记录](docs/common/verification.md#阶段-9-第五组)已归档，阶段累计 21/26 项。主 Agent 接入工作、寻座、乘坐保存、桌心及独立服联调，房间、会话与存档、提前恢复确认并行完成。针对性 314 项、全量 1,213 项和 JAR 核对通过。两端无女仆和装车万女仆 1.5.3 均完成连接，验证了邻桌主人起身、准备房重载、暂停局恢复及替补。所有本次客户端和测试服均已关闭。

**第六组自动验证与审查通过**　[9.4.1～9.4.3 实测及 9.4.4 构建记录](docs/common/verification.md#阶段-9-第六组)已归档。主 Agent 负责独立服与客户端、补齐整局、女仆跟随和坐姿修复、构建与审查，并行准备女仆联调、恢复副本及接替回归。针对性 198 项、干净构建 1,215 项通过。所有测试实例已退出。

**试玩反馈已调整，待实机复看**　[阶段 9 计划](docs/common/ai_plan.md)25/26。`Playground` 已于 00:01 保存全部维度并正常退出。女仆联动其余体验正常。[两项界面调整](docs/common/verification.md#阶段-9-玩家试玩)通过带女仆的 29 项离线检查、默认环境 1,218 项回归和 JAR 核查。9.4.4 待实机确认房间头像和两款结算名。改后未重启游戏。下次启动原世界保留 `-PwithMaid`，不要直接移除女仆模组。启用前备份仍为 `.local/ai6/backups/pre-maid-rh8VhnAc/Playground`。

**上阶段归档**　[斗地主六组计划](docs/games/doudizhu/plan.md#开发与验收) 25/25 项通过。历次试玩、存档位置和验证范围见[阶段 8 记录](docs/games/doudizhu/stage8.md#玩家最终验收)。

## 阶段 7 分组

**2026-12-27 · 朋友自用验收已通过。** [验收结论](docs/compatibility/stage7.md#朋友自用验收结论)与[原 A～C 范围](docs/compatibility/plan.md#朋友自用验收)已归档。本轮无新增逐项实测，保留原 2/6 组、10/30 项记录。实服反馈专项 5/5 组、24/24 项，独立计数。

### 原六组记录

| 分组 | 任务范围 | 已验收 | 完成条件 |
| --- | --- | --- | --- |
| [第一组](docs/compatibility/plan.md#第一组--隔离环境与候选-jar) | 7.1.1～7.1.4 | 4/4 | Mac 构建与 Windows 收到的 JAR 一致，开发同步与玩家存档不受影响 |
| [第二组](docs/compatibility/plan.md#第二组--干净-forge-47420) | 7.2.1～7.2.5 | 5/5 | 干净 Forge 47.4.20 安装、Java 17/21、双人整局、隐私与恢复 |
| [第三组](docs/compatibility/plan.md#第三组--windows-整合包输入与界面) | 7.2.6～7.2.9 | 1/4 | Windows 隔离副本完成输入、界面和操作试玩 |
| [第四组](docs/compatibility/plan.md#第四组--光影桌椅与人物动作) | 7.2.10～7.2.13 | 0/4 | 原光影、牌桌渲染、坐姿和整局画面试玩 |
| [第五组](docs/compatibility/plan.md#第五组--面板服与朋友联机) | 7.2.14～7.2.20 | 0/7 | 面板环境联机、真实队伍与领地、卸载重启、接替和朋友试玩 |
| [第六组](docs/compatibility/plan.md#第六组--forge-版本对照与交付) | 7.3.1～7.3.3、7.4.1～7.4.3 | 0/6 | 具体版本对照、已知限制、可复验的安装与回退步骤及最终 JAR |

[阶段 7 历次交接](docs/compatibility/history/handover.md) · [实服反馈五组](docs/games/color_cards/plans/feedback.md#实服反馈分组) · [主线合并记录](docs/history/project.md#更新记录)
