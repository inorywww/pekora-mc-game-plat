# MChjong 可借鉴代码索引

[返回目录](README.md)

> **可选本机参考**　下方三个源码链接指向仓库外的 `../../references/mchjong/`，只在另有该参考副本的机器上可用。构建和试玩都不依赖它。

2026-12-16 · 依据本地参考仓库（相对项目根目录） `../../references/mchjong/` 的 `compat/1.20.1` 分支 `c5f985d7` 静态阅读整理

> **本文只列出"可以借鉴"的地方，不是实现规范，也不是必须遵循的方案。**
> 是否参考、参考多少，由开发者根据本项目的实际设计自行判断。产品决定以 [讨论清单](../../DISCUSSIONS.md) 和 [玩法设计](gameplay.md) 为准，技术边界以 [工程架构](architecture.md) 为准。MChjong 的做法与这些文档冲突时，以本项目文档为准。**拿不准是否该借鉴，或借鉴后会改变已确认的交互和规则时，先询问用户。**

MChjong 是一个 Minecraft 麻将模组，本机只作为参考仓库，不修改它，也不把它作为构建依赖。下文路径省略公共前缀：

- `engine/` 指 `engine/src/main/java/top/skyeyefast/mchjong/engine/`；
- `kotlin/` 指 `engine/src/main/kotlin/top/skyeyefast/mchjong/engine/`。未写路径的引擎测试位于 `engine/src/test/java/top/skyeyefast/mchjong/engine/`。
- `item/`、`world/`、`network/`、`client/`、`mixin/`、`stats/`、`compat/maid/` 指 `common/src/main/java/top/skyeyefast/mchjong/` 下的对应目录；
- `forge/` 指 `forge/src/main/java/top/skyeyefast/mchjong/`。

## 使用前须知

| 方面 | MChjong | 本项目 |
| --- | --- | --- |
| 构建 | Forge 用 ModDevGradle（legacyforge），另有 Fabric；engine 混用 Kotlin，依赖多个麻将算分库 | ForgeGradle 6，只支持 Forge，纯 Java |
| 分层 | engine（不依赖 MC）、common、forge、fabric、bundle | engine 与根工程（common 和 forge 合并） |
| 测试 | JUnit Jupiter 6.1.3 | JUnit 4.13.2 |
| 许可 | 仓库有 Apache-2.0 许可及 `NOTICE.md`。`art/` 中美术素材的授权未核实，不要直接使用 | — |

建议只借鉴思路，按本项目的结构重写。MChjong 的 common 层通过 `platform/` 同时适配 Forge 和 Fabric，本项目只有 Forge，可以直接用 Forge API。

**以下 MChjong 行为与本项目已确认的交互相反，不要照搬：**

- **视角切换**：按 V 在座位视角和沉浸视角之间切换（`client/TableKeyMappings.java` 的 `TOGGLE_VIEW`、`client/TableViewController.java`、`client/ImmersiveTable.java`、`client/TableImmersiveTable.java`、`client/ImmersiveMotion.java`、`client/TableCanvas.java`）。本项目只做一种视角，见讨论清单第 4 项。
- **空桌自动结束**：普通对局因无真人在座而暂停，持续 18,000 游戏刻后结束对局（20 TPS 下约 15 分钟）（`engine/TableSession.java` 的 `IDLE_MATCH_TICKS` 与 `closeMatch()`）。本项目对局不自动过期，见讨论清单第 5 项。
- **投票退出**：大厅房主或局内唯一真人可以直接结束，多名真人在局内发起退出时需全体真人同意（`engine/ExitVote.java`、`TableSession.requestExit()`、`answerExit()`）。本项目改为二次确认加让座，机制不同，只作对照。
- **回放**：`replay/` 与各种 `*Replay*` 类。本项目不做对局回放。

**MChjong 没有、需要本项目自行设计的部分：** FTB Teams 同队替补、替补后撤销旧操作者的私人视图、右键任一配套椅子自动归位、按游戏定义不同物理座位布局。

## 按阶段可借鉴的部分

阶段编号与 [详细开发计划](../../DEVELOPMENT_PLAN.md) 一致。

### 阶段 1 · 启动模组

- `forge/forge/MchjongForge.java` 用 `DeferredRegister` 注册内容。对照 `forge/forge/MchjongForgeClient.java` 中的渲染器注册，检查独立服务端不会加载客户端类。
- `forge/platform/ItemRegistry.java` 只封装物品查询和反查。双层 `forge/forge/` 来自模块与包名。
- 参考工程构建使用 JDK 21，MC 目标版本为 Java 17。本项目继续使用 JDK 17 和现有 Wrapper。

### 阶段 2 · 放下桌子

按开发计划 2.1～2.4 阅读。以下尺寸只描述 MChjong。四色牌桌的占地、朝向、椅距和最少席位仍需先确定。

| 任务 | MChjong 源码与行为 | 本项目要检查的情况 |
| --- | --- | --- |
| 2.1 注册与外观 | `world/MahjongContent.java` 和阶段 1 的 Forge 入口。查看 `common/src/main/resources/assets/mchjong/` 下的 `blockstates/`、`models/block/`、`models/item/` 与 `lang/zh_cn.json`，搜索 `mahjong_table`、`mahjong_stool` | 用稳定标识和原版纹理验证桌椅物品、放置模型与文本 |
| 2.2 放置前检查 | [MahjongTableItem.place](../../../../references/mchjong/common/src/main/java/top/skyeyefast/mchjong/world/MahjongTableItem.java) 检查中心下方支撑，逐格检查世界边界、上层高度及 3×3×2 空间可替换且无流体 | 区分放置所需净空与实际占地。检查边缘受阻、上方有方块及放置失败无残留 |
| 2.2 占位与定位 | `world/MahjongTableBlock.java` 的 `setPlacedBy` 只在同一层补 8 个占位块。`world/TableSpaceBlock.java` 以 X、Z 偏移反查中心，`use` 把交互转给中心 | 若采用多格桌，点边缘和中心应访问同一张桌 |
| 2.2 座位几何 | [TableGeometry](../../../../references/mchjong/common/src/main/java/top/skyeyefast/mchjong/world/TableGeometry.java) 的 `stool()`、`yaw()`、`nearestSide()`、`orient()` 以南、东、北、西四个方向计算。椅距中心 2 格，座高 10/16，桌布高度 15/16 | 四个物理方向与玩法人数分开看。不同桌型与放置朝向的变换需另行处理 |
| 2.2 椅子归属 | `world/MahjongStoolBlock.java` 的 `use` 按四个方向反推桌心，首先匹配的桌子处理入座。`world/MahjongStoolItem.java` 处理名称，`world/FurnitureBlockEntity.java` 存家具外观 | 两张桌共用一个候选椅位时可能误选。需要验证相邻桌、缺椅和续局归位 |
| 2.3 交互与身份 | [MahjongTableBlockEntity](../../../../references/mchjong/common/src/main/java/top/skyeyefast/mchjong/world/MahjongTableBlockEntity.java) 的 `serverHost()` 在服务端按需创建带随机 UUID 的 `world/TableHost.java` 实例 | 本项目放置时分配桌子 ID，重进世界保持不变。先显示桌型与可用席位 |
| 2.3 保存与读取 | `saveAdditional()` 与 `load()` 读写 `session` 字节。一般解码异常保留 `unreadableSave` 并写回，但 `MahjongVariant.UnknownName` 和 `FreePlayProfile.UnknownProfile` 分支会丢弃原数据 | 分别测试损坏数据与未知玩法，避免读档失败后把旧档覆盖成空桌 |
| 2.4 拆除 | `TableSpaceBlock.playerWillDestroy` 区分创造模式，`onRemove` 处理边缘拆除。`MahjongTableBlock.onRemove` 清理指回本中心的占位块并处理装备掉落 | 分别从中心与边缘拆桌，检查无重复掉落、不误拆邻桌。区块卸载保留数据，拆桌掉落不带进度，原地重放换 ID |

### 阶段 3 · 两人入座与准备

| 任务 | 可借鉴 | 说明 |
| --- | --- | --- |
| 座位实体 | `world/SeatEntity.java` | 记录桌子坐标、座位号和玩家。对照 `MahjongTableBlockEntity.seatPlayer()`，先检查椅子与占用，乘坐后若加入失败要撤销乘坐 |
| 房间与席位 | `engine/TableSession.java` 的 `join()`、`unseat()`、`occupied()`、`full()`、`transferHost()`；`engine/RoomSeating.java`；`engine/RoomAction.java` | 大厅与席位分离。`RoomSeatingTest` 可看麻将抽座，不能代替续局自动归位测试 |
| 在场状态核对 | `engine/PlayerPresence.java`；`TableSession.synchronizeSeats(mounted, connected)` | 按实际乘坐关系和在线情况重新核对存档中的席位，对应工程架构第 3 节 |
| 房间视图 | `engine/TableRoomView.java`、`TableSession.roomView(recipient)` | 按接收者生成 |
| 网络 | `forge/forge/ForgeNetworking.java`（Forge 1.20.1 `SimpleChannel`）、`network/TableNetworking.java`、`network/TableRoomActionPayload.java`、`network/TableSeatPayload.java` | — |
| 请求限流 | `network/RequestLimiter.java` | 同一限流器按玩家限制 500 ms。用于统计、回放等查询，不应推断出牌也有此限制 |
| 大厅界面 | `client/TableLobbyScreen.java`、`client/RoomLobby.java`、`client/RoomMembers.java`、`client/TableParticipantsScreen.java` | — |

### 阶段 4 · 原创四色牌

MChjong 没有四色牌，这里可借鉴的是对局框架。

- **4A 规则与状态机**
  - `engine/TableSession.java`：生命周期（大厅、进行中、已结束）和统一操作入口 `act(actor, table, incarnation, decision, actionIndex)`。
  - `engine/TimeControl.java`：每步时限与保留时间。
  - `engine/VariantDefinition.java`、`VariantDefinitions.java`：多玩法注册，可对照本项目的 `GameId` 与游戏注册表。
  - 测试写法：`engine/src/test/` 下的 `GameLifecycleTest`、`TableControlTest`、`TimeControlTest`、`WallInvariantTest`（牌数守恒）。
  - 不要把麻将专属字段（风位、点棒、自动和牌等）带进公共引擎。
- **4B 联机与防作弊**
  - **操作校验**沿 `engine/SichuanSession.java` 的 `act()` → `TableSession.authorize()` → `SichuanGame.act()` 阅读。检查操作者、桌子 ID、实例号、决策号及本席位合法动作索引。`TableSession.act()` 基类默认返回 false。
  - **决策号与画面序号**分开处理。`TableSession.restored()` 会更新 `incarnation`，令旧请求失效。`revision` 用于视图更新，并非每次出牌都要匹配的参数。对照 `SichuanGame` 的多人响应，验证一人提交后其他人的同一窗口仍可操作。
  - 按接收者过滤视图：各玩法的 `*View`（如 `engine/SichuanView.java`）、`world/TableViewSenders.java`，以及 `MahjongTableBlockEntity` 中按 revision 去重发送的 `SentView`。
  - 手牌可见性：`engine/PlayerHandVisibility.java`、`engine/SpectatorHandVisibility.java`。
  - 大数据包分片：`network/ChunkedPayload.java`、`network/ChunkedTransfer.java`。
  - 手牌界面：`client/TableHand.java`。
  - 资源加载与异常处理：`client/TileFaceImages.java`、`client/TileFacePresets.java`、`client/TileFaceTexture.java`。缺牌面时 `TileFaceImages` 会抛出异常，本项目的临时图回退需单独验证。
- **4C 暂停、重连与换人**
  - 暂停条件：`TableSession.paused()`，普通对局无真人在座时暂停，纯电脑局、无人调试模式及结算展示等有例外。同一处的 15 分钟自动结束不要照搬。
  - 离开与保留席位：`unseat(actor, voluntary)`、`leaveDecision()`、`resolveLeave(actor, retain)`。注意 `resolveLeave(actor, false)` 会关闭对局，不能用于让座。
  - `TableSession.join()` 要求已有玩家回到原席，新玩家只能在大厅加入。本项目要把点击的椅子映射到原逻辑席位，另行实现同队替补，并验证旧操作者无法再发动作或收取私人数据。
- **4D 结算与战绩**
  - `stats/StatisticsStore.java`、`StatisticsPersistence.java`、`StatisticsServer.java`：战绩独立于桌子保存，按玩家与 `matchId` 合并摘要，忽略较旧版本。仍需独立验证同一结算 ID 重试、重启后不重复计分及原桌重开。
  - `engine/stats/MatchSummary.java`、`PlayerStatistics.java`、`LeaderboardView.java`。
  - `engine/SettlementTiming.java`、`engine/PointTransfer.java`。
  - 界面：`client/TableResultsScreen.java`、`client/LeaderboardScreen.java`、`client/ProfileScreen.java`。

### 阶段 5 · 立体桌面与智能输入

| 任务 | 可借鉴 | 说明 |
| --- | --- | --- |
| 桌面渲染 | `client/MahjongTableRenderer.java`、`client/TileMesh.java`、`client/TileRenderTypes.java`、`client/FurnitureRenderer.java`、`client/SeatRenderer.java` | — |
| 动画 | `client/TableAnimation.java`、`client/TableDeal.java`、`client/UiMotion.java` | — |
| 点选 3D 牌 | `client/TilePicking.java` | 第一版全部通过界面操作，留待以后 |
| 环顾 | `client/SeatedCamera.java`、`client/SeatedLean.java`、`mixin/SeatedLookMixin.java`、`mixin/TableCameraMixin.java` | 先看 `client/RiichiTableScreen.java` 的右键事件和 `mouseDragged()`，再看 `TableViewController.startDrag()`。按合法操作自动切换光标、Esc 关闭顺序需自行实现 |
| 界面焦点 | `client/KeyedFocus.java` | 界面重建后保持焦点 |
| 快捷键 | `client/TableKeyMappings.java` | 只借鉴注册方式，不要 V 键切换视角 |
| 倒计时显示 | `client/TableTurnClock.java`、`client/TableHud.java` | — |

### 阶段 6 · 田园像素风美术

- 资源覆盖思路同 4B，另有 `client/TileBackPresets.java`、`client/ClothTexture.java`（桌布）。先看 `TileFacePresets.reload()` 的重载入口，服务端分发预设与本地资源包替换分开看。
- 家具外观随木材和染色变化：`world/FurnitureBlockEntity.java`、`item/FurnitureWood.java`。
- `art/` 只可参考美术流程，素材不能直接使用。

### 阶段 7 · 整合包实测

- `fabric/src/smoke/`：从 `FabricSmoke.java` 追到 `SeatingFixtures.java` 和 `EquipmentLifecycleSmoke.java`，参考场景准备与断言。Fabric 测试不能证明 Forge 兼容。
- 参考仓库 `gradle.properties` 中构建版为 47.4.29，最低加载版本配置为 47.4.10。本项目构建版为 47.4.28，兼容性看 [实测记录](../../PROGRESS.md)，仍需用用户实际整合包验证。

### 阶段 8 · 斗地主

可对照阶段 4 的操作校验与 `client/TableHand.java` 的手牌布局。叫地主、连续多选、牌型比较及一对二阵营结算需另写测试。

### 阶段 9 · 内置 AI 与车万女仆

| 任务 | 可借鉴 | 说明 |
| --- | --- | --- |
| 女仆联动 | `compat/maid/MaidTables.java`、`MaidMahjongTask.java`、`MaidExtension.java`、`forge/compat/maid/ForgeMaidExtension.java` | 任务只查主人周围 8 格内已加载的桌子，按女仆到椅子的距离选座。入座后绑定坐标、维度与桌子 ID，保存并关闭 `rideable`，解绑时恢复 |
| 可选依赖 | MChjong `forge/build.gradle` 使用 `modCompileOnly`，启用 `withMaid` 才加 `modRuntimeOnly` | 对照 `forge/src/main/resources/META-INF/mods.toml` 的可选声明。本项目分别验证有、无女仆依赖的启动 |
| 实体电脑玩家入座和离场 | `TableSession.joinEntityBot()`、`leaveEntityBot()`、`canAddCompanion()`；`engine/TableParticipant.java` 的 `bot`、`entityBot` 字段 | 参考实现中大厅离场移除席位上的实体电脑，局内离场可转普通电脑。本项目策略待定 |
| 内置电脑玩家 | `RoomAction` 的 `FILL_BOTS`、`SET_BOT`。从 `engine/SichuanSession.java` 到 `kotlin/SichuanBot.kt`，另见 `engine/McrSession.java` 与 `kotlin/McrBot.kt` | 策略读取 `game.view(seat)`，返回动作索引，通过 `apply()` 进入规则校验。真人自动操作另看 `engine/SichuanAutomation.java`，与电脑决策分开 |
| 测试 | `BotScenarioTest`、`SichuanBotTest`、`McrBotTest` | — |

上表描述参考项目。[本项目的女仆](gameplay.md#车万女仆入座)以自身位置为中心寻找 8 格内的牌桌，无需主人先入座。女仆离场和真人断线分别遵循[本项目的替补与托管规则](gameplay.md#陪玩离场与恢复)。

### 阶段 10 · 飞行棋

`client/TableDice.java` 用同一公开点数驱动实体骰子、点击目标和提示。飞行棋的合法落点、路径动画与俯视操作需另做。

### 阶段 11 · 德州扑克

没有对应玩法。点数转移和结算可对照 `engine/PointTransfer.java` 与各 `*Settlement.java`，可参考逐笔记录付款方与收款方。`PointTransfer` 将座号限制为 0～3，且不表示桌上暂存的筹码。下注轮、全下、边池划分与平分余数需自行设计。

### 阶段 12 · 川麻

可借鉴的内容较多。

- 规则：`engine/SichuanGame.java`、`SichuanRules.java`、`SichuanSettlement.java`、`SichuanWall.java`、`SichuanPlayerState.java`、`SichuanAction.java`、`SichuanSession.java`、`SichuanView.java`、`SichuanCodec.java`、`SichuanRoomSettings.java`、`SichuanRuleOption.java`、`SichuanPreset.java`。
- 定缺看 `SichuanGame.Phase.VOIDING`，花猪看 `activeFlowerPig()` 及流局测试。**两种预设均不提供换三张**，可交叉核对 `common/src/main/resources/assets/mchjong/lang/zh_cn.json` 的「换三张」说明。
- 多人响应与优先级：从 `SichuanGame.openResponses()`、`responsesComplete()` 追到 `resolveResponses()`。对照 `SichuanGameTest` 的 `addedKongRobberyRestoresThePungAndRetiresAllWinners`，检查多人抢杠胡。
- 客户端：`client/SichuanTableAdapter.java`、`SichuanTableControls.java`、`SichuanRulesScreen.java`，以及公共的 `ChineseTableScene`、`ChineseSceneRenderer`、`ChineseRiverLayout`、`ChineseMeldLayout`。
- 测试：`SichuanGameTest` 的 `stockOpeningAndSealedVoiding` 和 `finalTileChecksPassiveFlowerPigsAndMaximumReadyValue`，另见 `SichuanRoomSettingsTest`、`SichuanBotTest`。
- 采用哪套川麻规则、计分表与结算时点，开工前仍需与用户确认，不默认沿用 MChjong 的规则。

### 阶段 13 · 日麻

可借鉴的内容较多。

- 规则：`engine/RiichiGame.java`、`RiichiRules.java`、`RiichiGameState.java`、`RiichiPlayerState.java`、`RiichiSession.java`、`RiichiView.java`、`RiichiCodec.java`、`RiichiRoomSettings.java`、`RiichiRuleOption.java`、`YakuCatalog.java`、`YakuSet.java`、`HandCalculator.java`、`HandScore.java`。
- 役种和点数计算依赖外部库 `io.github.ssttkkl:mahjong-utils-jvm`，从 `kotlin/RiichiHandAnalyzer.kt` 看向听、听牌和和牌分析，`engine/MahjongUtilsInterop.java` 桥接部分库接口。`HandCalculator.java` 是算牌器接口。本项目是否引入该依赖，需用户决定。
- 同一张桌选择不同规则：`engine/MahjongVariant.java`、`VariantDefinitions.java`、`network/TableVariantPayload.java`、`network/VariantListPayload.java`。
- 测试：`ReactionRulesTest` 使用日麻场景，适合核对鸣牌与和牌响应优先级。另见 `HandScoreTest`、`RiichiSafetyTest`、`TenpaiHintsTest`、`TenhouFormatTest`、`YakuSelectionTest`。

### 阶段 14 · 中世纪地产棋

可回看阶段 10 的公开骰点、阶段 4C 的断线恢复和 4D 的点数转移。地块归属、事件选择与跨回合资产存档没有直接对应实现。

## 维护

参考仓库更新后，类名和行为可能变化。引用前先核对当前分支与提交，并更新本文开头的版本。新增借鉴结论时，注明借鉴了什么、没有采纳什么。

## MChjong 参考行为

参考本地 compat/1.20.1 分支 c5f985d7 的 README、TableSession、MaidTables、TableViewController 与 MahjongTableBlockEntity。以下来自静态阅读，只作对照，不是本项目的默认规则。按阶段可借鉴的代码见 [MChjong 可借鉴代码索引](#按阶段可借鉴的部分)。

**已否决，不采用**

- V 切换座位与沉浸视角。本项目只做一种视角，见第 4 项。
- 无人就座累计 18000 个游戏刻（正常速度约 15 分钟）后结束对局。本项目对局不自动过期，见第 5 项。

**可作参考，未采纳为默认规则**

- 内置电脑玩家可独立参与。女仆通过可选联动加入，实体离场后进行中的座位可转给内置电脑玩家。
- 座位视角下右键拖动、滚轮调距。Esc 取消选择或关闭界面，潜行起身。旁观者直接看世界桌面。
- 大厅离座释放席位。常规真人对局开局后离座保留身份，有真人在座时离开者仍会超时。无人就座时暂停。
- 方块实体保存装备和会话，加载时恢复。现场乘坐状态需要重新核对。一般解码异常会保留原数据，未知麻将变体和未知自由玩法配置有丢弃原数据的分支，详见[源码索引](#按阶段可借鉴的部分)。
