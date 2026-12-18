# 阶段 4D · 结算与重开

**已完成 8/10 · 4D.8 自动验收及用户双端试玩通过。**

[开发计划](DEVELOPMENT_PLAN.md#4d--结算与重开) · [4C 验收记录](PROGRESS.md#阶段-4c-记录) · [四色牌结算规则](docs/games/color_cards.md#结算与再来一局) · [工程架构](ARCHITECTURE.md)

## 4D 执行清单

每项独立验收，预计合计 185～280 分钟，含自动联调，不含等待用户试玩或额外排错。默认一次推进一项。

| 完成 | 编号 | 任务 | 分钟 | 单项验收 |
| --- | --- | --- | --- | --- |
| [x] | 4D.1 | 将终局结果转换为战绩记录 | 15～25 | 纯 Java 测试覆盖胜负、僵局、离线未被替补、已接替及主动让座后的空席。按终局真人 UUID 归属，空席不记个人场次。沿用同一 roundId，不保存手牌。 |
| [x] | 4D.2 | 战绩累计与重复结算保护 | 20～30 | 按游戏及结算 ID 去重，同一局重复提交只入账一次，冲突结果不能覆盖原记录。不同桌、不同局独立累计。总场次等于胜负平之和，玩家改名不分账。 |
| [x] | 4D.3 | 世界战绩持久化 | 20～30 | 在 MC 层用主世界 SavedData 跨维度保存同一世界的统计和去重 ID，独立于方块实体。测试 NBT 往返、重复载入、世界隔离及损坏或未知版本保护。 |
| [x] | 4D.4 | 服务端接入正式结算 | 20～30 | 在终局回调读取冻结结果，覆盖主动出牌终局、超时推进后终局及平局记账。重复回调不多记，暂停、清档、拆桌不为未完成对局记账。验证写入失败时可识别并重试，记录异常中断的保护范围。 |
| [x] | 4D.5 | 四色牌排名与个人统计查询 | 15～20 | 按胜场、胜率依次降序，比较原始比例，显示时才取整。两项相同并列，按玩家名稳定展示。测试空榜、零场、同名、并列及本人未上榜。 |
| [x] | 4D.6 | 联机同步榜单与个人场次 | 15～25 | 服务端按请求者身份返回本人统计与有界榜单。验证编解码、范围限制、切换世界后清缓存，数据包不含手牌、牌序或完整结算历史。 |
| [x] | 4D.7 | 简易榜单界面与重开衔接 | 20～30 | 暂定从房间面板查看战绩。验证中文、小窗口、空榜和关闭返回。复查各自关闭结算、保留座位与房主、清空准备及下一局收起旧界面。更新 ASSETS.md。 |
| [x] | 4D.8 | 路径 A · 双人打完并原桌重开 | 20～30 | 独立服双端完成一局，核对双方战绩及榜单，分别关闭结算并重新准备。新局 ID 和手牌刷新，上一局请求失效。清档及拆桌后历史仍在。自动通过后邀请用户试玩。 |
| [ ] | 4D.9 | 跨重启存档与去重验证 | 20～30 | 分别在出牌前、出牌后、结算后保存并重启独立服。对比回合、手牌、牌堆、剩余时间和统计。重送同一结算并再次载入，核对无重复摸牌、跳回合或重复入账。 |
| [ ] | 4D.10 | 路径 B · 重启后替补结算及阶段验收 | 20～30 | 另开一局，全员下线、停服重启、归位、替补并结算。核对席位、私牌、剩余时间、接替者与原玩家场次。干净构建、万局模拟及发布包检查通过后，分别归档 A/B 结果再勾选阶段 4。 |

## 当前步骤与交接

- 4D.8 自动通过。隔离脚本 `python3 .local/check4d8/run.py`（仅本机），标记目录 `.local/check4d8/tmp2gd5krt5`，世界目录 `.local/check4d8/tmp29nvygs7/world`。服务端和两客户端已正常退出。常规 `./scripts/gradle17 --offline test jar` 成功，测试沿用缓存，发布包无联调类。
- 2026-12-18 用户完成本机双端试玩，反馈未发现问题。两个客户端已退出，测试服通过 `stop` 保存并关闭。下一开发项 4D.9，出牌前后与结算后分别重启验证。
- 4D.7 已完成。三端脚本 `python3 .local/check4d7/run.py` 及 `./scripts/gradle17 --offline test jar` 通过。四进程均正常退出，截图见 .local/check4d7/tmpxdclz78a/screenshots。新增 LeaderboardLayout、LeaderboardPanel，修改房间、结算返回、语言和 ASSETS.md。
- 本次仅授权 4D.6，已实现协议 v4、按需查询、客户端缓存与 LeaderboardNetworkTest，执行 `./scripts/gradle17 --offline test jar`。
- 本次仅授权 4D.5。已实现 ColorCardsLeaderboard 和 ColorCardsStatsData.leaderboard，`./scripts/gradle17 --offline test jar` 通过 215 项。

- 4D.4 已接入 TableBlockEntity、ColorCardsAccounting、StatsEvents 与 ColorCardsStatsData 的原子保存。执行 `./scripts/gradle17 --offline test jar`，根工程 40/40，引擎 171/171 沿用上次结果。连续超时不自动判平，测试覆盖超时推进后出完手牌及单独平局结果，未构造 tick 直接触发僵局。保护边界见 [4D 验收记录](PROGRESS.md#阶段-4d-记录)。
- 2026-12-18 已将 4C 四项修复推送到 `cursor/room-panel-input-00b2` 的 `8ecbcfc`。4C 验收已归档，193 项测试和三端回归属于该提交。
- 4D.2 已完成。新增 MatchLedger、ColorCardsStats 和对应测试类，`./scripts/gradle17 --offline :engine:test` 通过 171/171。
- 4D.1 已完成。已新增 MatchRecord、Settlement.toMatchRecord 及 SettlementTest、ColorCardsGameTest 回归用例。`./scripts/gradle17 --offline :engine:test` 通过 165/165。新增 `engine/src/main/java/dev/gameplat/engine/stats/MatchRecord.java`。
- 复用已有的 [Settlement](engine/src/main/java/dev/gameplat/engine/games/colorcards/Settlement.java)、[会话终局检测](src/main/java/dev/gameplat/common/game/colorcards/ColorCardsSession.java) 和 [房间重建回调](src/main/java/dev/gameplat/common/world/table/TableBlockEntity.java)。四色牌每局一个结果，无额外积分或筹码。公共部分只处理结算标识、归属和去重，排名规则留在四色牌模块。
- 4D.8 与 4D.10 分别记录自动测试及用户反馈。正常停服重启与异常写入中断分开验证，真实 FTB Teams 联调仍留到 Windows 整合包阶段。
