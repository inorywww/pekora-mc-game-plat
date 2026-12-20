# 阶段 5.2 · 四色牌动画与反馈

**完成 15/32。** 本轮已完成 5.2.15，下一项 5.2.16 本人手牌重排。

[逐项验收](DEVELOPMENT_PLAN.md#52-动画与反馈任务拆分) · [动作设计](GAME_DESIGN.md#四色牌动作与反馈) · [特殊效果](GAME_DESIGN.md#四色牌特殊效果) · [5.1 验收归档](PROGRESS.md#阶段-51-记录)

## 当前步骤与交接

- 本轮授权提交并推送 5.2.1～15 至当前分支。恢复时用 `git status -sb -uall` 和 `git log -1 --oneline` 核对同步状态。
- 5.2.1 新增 PublicAction、PublicActionTest，复用 Card 牌面校验。`./scripts/gradle17 --offline :engine:test` 通过 195/195。5.2.2 已接入 ColorCardsGame.playWithEvents、ColorCardsRound 和 PublicAction.AnnouncedOne。`./scripts/gradle17 --offline test` 通过 273/273，
- 5.2.3 已接入 ColorCardsGame、ColorCardsRound、CardZones、Lightning 和 PublicAction，按操作采集分段摸牌与回收，已补 CardZonesTest、ExtremeScenarioTest、ColorCardsGameTest 等用例，修正固定牌序后 `./scripts/gradle17 --offline test` 通过 276/276
- 5.2.4 已在 CardEffect、PublicAction、TurnOrder、ColorCardsRound 接入普通牌效，已补 CardEffectTest、ColorCardsGameTest、ExtremeScenarioTest，含超时选色的 `./scripts/gradle17 --offline test` 通过 281/281
- 5.2.5 已接入 LightningEffect、Lightning、PublicAction.RoundEnded 和 ColorCardsRound，已补 LightningEffectTest 及各收尾、空堆、超时用例，`./scripts/gradle17 --offline test` 通过 285/285。
- 5.2.6 已分离 RoundOpening 发牌与 ColorCardsRound 首次推进，RoundDecisions 拒绝准备期操作。已适配虚拟时钟、策略对比入口并新增 PreparationTest，`./scripts/gradle17 --offline test` 通过 289/289，`bash scripts/colorcards/compare` 10 万局零异常，结果与改动前一致
- 5.2.7 已新增 PreparationPersistenceTest、扩展 ColorCardsSessionTest。定向测试 8 项中 1 项复现异常准备上限被接受。已在 RoundDecisions.restore 校验上限，并补剩余 500 毫秒的合法档重复重载用例。`./scripts/gradle17 --offline test --rerun-tasks` 通过 295/295
- 5.2.8 已接入 PublicTurn、ColorCardsTabletop 和 TabletopUpdate，四色牌频道同步调整为 v7。已新增 PublicTabletopStateTest，修正报单用例牌序后 `./scripts/gradle17 --offline test --rerun-tasks` 通过 300/300。5.2.1～8 尚未提交。
- 5.2.9 已新增 PublicActionCodec、PublicEventCodec，TabletopUpdate 和四色牌频道升级 v8，PublicActionCodecTest 覆盖事件往返、边界和隐私。`./scripts/gradle17 --offline test --rerun-tasks` 通过 306/306。
- 5.2.10 已核对会话、桌面跟踪与私人投影。已接入 ColorCardsSession、PendingTabletopActions、TabletopDispatch、TabletopTracker 与 Forge TabletopSync，PublicActionCodec 共用批次上限。已补 TabletopDispatchTest 和 ColorCardsNetworkTest，`./scripts/gradle17 --offline test --rerun-tasks` 通过 310/310。
- 5.2.11 已核对 ClientTabletops、RoomClientEvents 和 TabletopUpdate。已接入 ClientTabletops 与 TabletopPlayback，按连接检测序号缺口，按桌和局次隔离播放队列。已补 ClientTabletopPlaybackTest，`./scripts/gradle17 --offline test --rerun-tasks` 通过 315/315。
- 5.2.12 已核对 TabletopLayout、HandFan、PileProfile 和静态绘制入口。已新增 CardMotion，复用静态矩阵并围绕单牌中心旋转，已补 CardMotionTest，`./scripts/gradle17 --offline :test --tests "*CardMotionTest"` 首次 2/3 通过，翻转牌角超过渲染上界 1.5 格。将 TableBlockEntity 渲染上界扩至 1.75 格，补翻转中点检查后 `./scripts/gradle17 --offline test --rerun-tasks` 通过 319/319。
- 5.2.13 已核对 TabletopPlayback、TabletopRenderer、HandFan 和引擎公开事件。已新增 TabletopScene，TabletopRenderer、ThinCardModel 和 TabletopPlayback 已接入同帧静态与飞牌分配。首轮全量回归通过。补充 TabletopRendererTest 正反面独立贴图及 TabletopSceneTest 跨包校正测试，`./scripts/gradle17 --offline test --rerun-tasks` 通过 327/327。
- 5.2.14 已核对 RoundOpening、TabletopDispatch、ClientTabletops 与准备期规则。已在 ColorCardsSession、TabletopDispatch、TabletopTracker 和 TabletopUpdate 接入新局一次性标记，四色牌频道升至 v9。已接入 OpeningDeal、ClientTabletops、TabletopPlayback、TabletopScene、TabletopRenderer 和 CardMotion。已补 OpeningDealTest、TabletopDispatchTest、PreparationPersistenceTest 与协议测试，首轮全量通过。补充 ClientTabletopPlaybackTest 收包至画面联动用例后 `./scripts/gradle17 --offline test --rerun-tasks` 通过 332/332。
- 5.2.15 已核对 CardZones、TabletopPlayback、TabletopScene 和 TabletopRenderer。已新增 DrawAnimation，接入 TabletopPlayback、TabletopScene、HandFan 和 TabletopRenderer，OpeningDeal 适配空提示。已补 DrawAnimationTest 和 TabletopSceneTest，覆盖空堆闪电回收后普通摸牌，`./scripts/gradle17 --offline test --rerun-tasks` 通过 336/336。下一步处理本人手牌按标识移动、点选与选择失效。
- 复用 TabletopLayout 的 stock、discard 锚点与缩放。5.2.21 和 5.2.32 自动验收后邀请试玩。Windows 整合包联调暂缓。

## 执行清单

### 引擎事件与新局计时

- [x] 5.2.1 公开动作边界
- [x] 5.2.2 出牌与减牌
- [x] 5.2.3 摸牌与回收
- [x] 5.2.4 普通牌效
- [x] 5.2.5 闪电与结算
- [x] 5.2.6 新局准备
- [x] 5.2.7 暂停与恢复

### 同步与客户端播放

- [x] 5.2.8 公共状态
- [x] 5.2.9 网络编码
- [x] 5.2.10 服务端分发
- [x] 5.2.11 客户端播放队列
- [x] 5.2.12 桌面运动
- [x] 5.2.13 静态与动态衔接

### 基础动作与第一次试玩

- [x] 5.2.14 轮流发牌
- [x] 5.2.15 世界摸牌
- [ ] 5.2.16 本人手牌重排
- [ ] 5.2.17 本人收牌
- [ ] 5.2.18 单牌出牌
- [ ] 5.2.19 组合出牌
- [ ] 5.2.20 同色清空
- [ ] 5.2.21 基础动作实机验收

### 特殊效果与综合验收

- [ ] 5.2.22 反转与跳过
- [ ] 5.2.23 普通惩罚
- [ ] 5.2.24 万能选色
- [ ] 5.2.25 护盾
- [ ] 5.2.26 闪电持有与传递
- [ ] 5.2.27 闪电判定与命中
- [ ] 5.2.28 报单与终局
- [ ] 5.2.29 洗牌
- [ ] 5.2.30 自动回归
- [ ] 5.2.31 多人异常实测
- [ ] 5.2.32 完整对局验收
