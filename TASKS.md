# 当前任务与交接

## 当前步骤与交接

**当前步骤**　2026-12-28 · 从与远端一致的 `main`（`b540912`）创建本地 `feature/platform-optimization`。玩家确认文档分工与先行顺序。本轮由主 Agent 只执行 [D1 精简接手入口](docs/common/documentation_plan.md#d1-精简接手入口)。首项 D1.1 固定迁移前清单，基线含上轮五份规划文档。分批本地提交，不推送。

**上轮交接**　[两款游戏入座视角](docs/games/color_cards/plans/last-card-storm.md#两款游戏入座视角)调整已随 CF、CR 合入主线。[CR3.1～CR3.3 综合回归与审查](docs/games/color_cards/plans/last-card-storm.md#cr3-综合回归与审查)通过，[CR3.4 玩家反馈](docs/games/color_cards/plans/last-card-storm.md#cr34-玩家试玩)单独待确认。最新构建和联调记录在 `.local/seat5/`，交付件在 `.local/delivery/seat5-35ebe1577e2b/`。此前 `.local/cr3/` 的采样与候选包使用旧俯角 15°。

**CR2 交接**　授权基线为 `55ef1b8` 加 106 份本地改动。并行完成头顶云、天空与落雷、两款界面布局，主 Agent 负责跳过确认、协议、集成、自验和交接。顶牌只放大，保留原位。1,521 项自动测试通过，1K 隔离客户端已退出。四色牌 v24 需两端同步更新，临时采样包不可交付。

**CR1 交接**　2026-12-28 · `fix/color-cards-feedback` 基线为 `55ef1b8` 加 CF 和讨论共 95 份本地改动。主 Agent 按授权完成 [CR1 两款游戏报单与桌面立牌](docs/games/color_cards/plans/last-card-storm.md#cr1-自验记录)和组内自验。测试客户端与内置服均已退出。未提交、未推送，未替换 CF 交付件。

**此前续接**　2026-12-28 · `fix/color-cards-feedback` 基于本地 `main` 的 `55ef1b8`。[四色牌实服反馈与两款牌局读条](docs/games/color_cards/plans/live-feedback.md#cf5-自验记录)共 5 组 20 项，已完成 20/20。与 GF8.6、阶段 9 和计时专项独立计数。

**此前基线**　CF1～CF4 共 93 份本地改动，1,504 项通过。CF5 在此基础上修改斗地主按钮校验和回归测试，CF5 本地交付时共 94 份改动。没有提交、推送、共享或替换正式服。

**CF5 完成**　主 Agent 按授权完成 [CF5 本地回归、独立服联调、审查和复验](docs/games/color_cards/plans/live-feedback.md#cf5-自验记录)。修复斗地主跨秒点击，1,505 项 Java 测试和 8 项打包脚本测试通过。复建后用正式 JAR 在隔离的 Forge 47.4.20 双端验证，测试服已退出。斗地主 v7 需双端同步更新。

**CF5 交接**　[CF5.4 玩家验收](docs/games/color_cards/plans/live-feedback.md#cf54-玩家最终验收)已通过。带车万女仆的简中单客户端已退出，`Playground` 各维度存盘完成。已核对并留存本地交付件 `.local/delivery/cf5-bc12b10a6a50/pekora_game_plat-0.1.0-SNAPSHOT.jar`，与双端实测包一致。未推送。

**德州扑克暂缓**　[11-A、11-B](docs/games/texas_holdem/rules.md)已确认，11-C 仍为讨论稿。原分支 `feature/texas-holdem` 保留在 `55ef1b8`。未提交的讨论稿已单独保存并核对文件内容。恢复德州时切回该分支，检查工作区后用 `git stash apply e2924e3` 取回草稿。

## 当前计划 · 四色牌游玩反馈

**已归档**　`feature/game-feel` 已推送至 `483d9b5`，交付包由玩家自行更新。

**已确认**　[F-A～F-G 首版 39 项](docs/games/color_cards/decisions.md#游玩反馈优化)与[移除局中主动旁观](docs/games/color_cards/decisions.md#移除局中主动旁观)。保留附近公开桌面。局外人步行、双手空着，潜行右键桌面只打开获授权的接替或清空管理项。开局前查房、本人归位和原权限不变。F-F.3 角色反应、室内雷云适配和新增平局演出暂缓。

**验收结果**　[GF8.6 玩家最终验收](docs/games/color_cards/history/game-feel.md#gf86-玩家最终验收)通过。GF1～GF8 全部完成，8/8 阶段、48/48 项，R1～R5 的 24 项和 R7 的 18 项自验归档。

**交付记录**　[顶部当前牌与结算复验](docs/games/color_cards/history/game-feel.md#顶部当前牌与结算复验)及[玩家最终验收和交付校验](docs/games/color_cards/history/game-feel.md#gf86-玩家最终验收)已通过。1,469 项测试、8 项打包校验及干净 Forge 47.4.20 成品 JAR 启动通过。交付件指纹前缀为 `4510b2906d04`。试玩客户端和本地测试服均已存盘退出。

## 阶段 9 内置 AI 与车万女仆

**推送记录**　2026-12-27 阶段 9 六组开发及两项试玩反馈已随 `f3e7125` 推送至 `feature/ai`。按玩家要求随斗地主、计时与转盘专项一起合入 `main`，9.4.4 在合并后另行验收。

**第一组已完成**　[9.1.1～9.1.4 自动验证](docs/common/verification.md#阶段-9-第一组)通过。主 Agent 完成公共控制、时钟接线、重载与拆桌检查，两款游戏分工完成本席输入、意图适配及测试。针对性 46 项、全量 1,076 项和 JAR 检查通过。没有启动实际客户端或独立服。

**第二组已完成**　[9.2.1～9.2.6 自动验证](docs/common/verification.md#阶段-9-第二组)通过。四色牌、斗地主叫抢及领出跟牌分别开发，主 Agent 完成会话接线、代打限制、私牌对照和整局测试。82 项针对性回归和 600 局自动对战通过。修复明底拦截问题，干净构建 1,118 项通过，JAR 检查通过。

**第三组自动验证通过**　[9.3.1～9.3.3](docs/common/verification.md#阶段-9-第三组)已验，阶段累计 13/26 项。主 Agent 负责阵容、外观同步、战绩及实机联调，房间、会话存读档和模型分工完成。针对性 397 项、干净构建 1,145 项及 JAR 核对通过。三种人数配置完成自动化整局，另在本机独立服用两端核对开局与外观。所有测试进程已关闭。房间协议 v7，混合存档四色牌 v4、斗地主 v2。

**第四组自动验证通过**　[9.1.5～9.1.7 验证记录](docs/common/verification.md#阶段-9-第四组)已归档，9.1 共 7/7 项，阶段累计 16/26 项。公共计时、世界与存档由主 Agent 集成，两款会话、战绩和托管显示并行完成。针对性 285 项、干净构建 1,171 项和 JAR 核对通过。房间协议 v7、四色牌 v19、斗地主 v4。该组未启动客户端或服务端。

**第五组自动验证通过**　[9.3.5～9.3.9 验证记录](docs/common/verification.md#阶段-9-第五组)已归档，阶段累计 21/26 项。主 Agent 接入工作、寻座、乘坐保存、桌心及独立服联调，房间、会话与存档、提前恢复确认并行完成。针对性 314 项、全量 1,213 项和 JAR 核对通过。两端无女仆和装车万女仆 1.5.3 均完成连接，验证了邻桌主人起身、准备房重载、暂停局恢复及替补。所有本次客户端和测试服均已关闭。

**第六组自动验证与审查通过**　[9.4.1～9.4.3 实测及 9.4.4 构建记录](docs/common/verification.md#阶段-9-第六组)已归档。主 Agent 负责独立服与客户端、补齐整局、女仆跟随和坐姿修复、构建与审查，并行准备女仆联调、恢复副本及接替回归。针对性 198 项、干净构建 1,215 项通过。所有测试实例已退出。

**9.4.4 已通过**　玩家确认[女仆房间头像和两款游戏结算物种名](docs/common/verification.md#阶段-9-最终验收)没有问题。[六组计划](docs/common/ai_plan.md)完成 26/26 项。下次启动原世界保留 `-PwithMaid`，不要直接移除女仆模组。启用前备份仍为 `.local/ai6/backups/pre-maid-rh8VhnAc/Playground`。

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
