# MChjong 可借鉴代码索引

2026-12-15 · 依据 `../../references/mchjong/` 的 `compat/1.20.1` 分支 `c5f985d7` 静态阅读整理

> **本文只列出"可以借鉴"的地方，不是实现规范，也不是必须遵循的方案。**
> 是否参考、参考多少，由开发者根据本项目的实际设计自行判断。产品决定以 [讨论清单](DISCUSSIONS.md) 和 [玩法设计](GAME_DESIGN.md) 为准，技术边界以 [工程架构](ARCHITECTURE.md) 为准。MChjong 的做法与这些文档冲突时，以本项目文档为准。**拿不准是否该借鉴，或借鉴后会改变已确认的交互和规则时，先询问用户。**

MChjong 是一个 Minecraft 麻将模组，本机只作为参考仓库，不修改它，也不把它作为构建依赖。下文路径省略公共前缀：

- `engine/` 指 `engine/src/main/java/top/skyeyefast/mchjong/engine/`；
- `world/`、`network/`、`client/`、`mixin/`、`stats/`、`compat/maid/` 指 `common/src/main/java/top/skyeyefast/mchjong/` 下的对应目录；
- `forge/` 指 `forge/src/main/java/top/skyeyefast/mchjong/`。

## 使用前须知

| 方面 | MChjong | 本项目 |
| --- | --- | --- |
| 构建 | Forge 用 ModDevGradle（legacyforge），另有 Fabric；engine 混用 Kotlin，依赖多个麻将算分库 | ForgeGradle 6，只支持 Forge，纯 Java |
| 分层 | engine（不依赖 MC）、common、forge、fabric、bundle | engine 与根工程（common 和 forge 合并） |
| 测试 | JUnit 5 | JUnit 4 |
| 许可 | Apache-2.0。直接复制代码需注明来源，并保留版权和 NOTICE 声明。`art/` 中美术素材的授权未核实，不要直接使用 | — |

建议只借鉴思路，按本项目的结构重写。MChjong 的 common 层通过 `platform/` 同时适配 Forge 和 Fabric，本项目只有 Forge，可以直接用 Forge API。

**以下 MChjong 行为与本项目已确认的交互相反，不要照搬：**

- **视角切换**：按 V 在座位视角和沉浸视角之间切换（`client/TableKeyMappings.java` 的 `TOGGLE_VIEW`、`client/TableViewController.java`、`client/ImmersiveTable.java`、`client/TableImmersiveTable.java`、`client/ImmersiveMotion.java`、`client/TableCanvas.java`）。本项目只做一种视角，见讨论清单第 4 项。
- **空桌自动结束**：无人就座累计 15 分钟后结束对局（`engine/TableSession.java` 的 `IDLE_MATCH_TICKS` 与 `closeMatch()`）。本项目对局不自动过期，见讨论清单第 5 项。
- **投票退出**：结束对局需全体同意（`engine/ExitVote.java`、`TableSession.requestExit()`、`answerExit()`）。本项目改为二次确认加让座，机制不同，只作对照。
- **回放**：`replay/` 与各种 `*Replay*` 类。本项目不做对局回放。

**MChjong 没有、需要本项目自行设计的部分：** FTB Teams 同队替补、替补后撤销旧操作者的私人视图、右键任一配套椅子自动归位、非四人或非麻将的桌型。

## 按阶段可借鉴的部分

阶段编号与 [详细开发计划](DEVELOPMENT_PLAN.md) 一致。

### 阶段 1 · 启动模组（已完成）

- `forge/forge/MchjongForge.java`、`MchjongForgeClient.java`：通用入口与客户端入口分离的方式。
- `forge/platform/ItemRegistry.java`：注册写法。

### 阶段 2 · 放下桌子

| 任务 | 可借鉴 | 说明 |
| --- | --- | --- |
| 桌子方块与方块实体 | `world/MahjongTableBlock.java`、`world/MahjongTableBlockEntity.java`、`world/FurnitureBlockEntity.java` | 对局存放在方块实体中 |
| 多格占地 | `world/TableSpaceBlock.java`、`world/TableGeometry.java` | 中心方块加若干占位方块，由占位方块反推中心坐标；拆桌时 `MahjongTableBlock.onRemove` 一并清除占位方块 |
| 座位坐标与朝向 | `world/TableGeometry.java` 的 `stool()`、`yaw()`、`nearestSide()`、`orient()` | 以桌子中心计算座位，可对照计划 2.2。MChjong 固定四座，本项目座位数由桌型决定，只借鉴计算方式 |
| 椅子 | `world/MahjongStoolBlock.java`、`world/MahjongStoolItem.java` | — |
| 存档与损坏处理 | `MahjongTableBlockEntity.saveAdditional()`、`load()` | 对局编码后整段保存；解码失败时保留原始数据并原样写回，不静默覆盖 |
| 内容注册 | `world/MahjongContent.java` | — |

### 阶段 3 · 两人入座与准备

| 任务 | 可借鉴 | 说明 |
| --- | --- | --- |
| 座位实体 | `world/SeatEntity.java` | 用不可见实体承载乘坐关系，记录桌子坐标、座位号和玩家 |
| 房间与席位 | `engine/TableSession.java` 的 `join()`、`unseat()`、`occupied()`、`full()`、`transferHost()`；`engine/RoomSeating.java`；`engine/RoomAction.java` | 纯 Java 实现 |
| 在场状态核对 | `engine/PlayerPresence.java`；`TableSession.synchronizeSeats(mounted, connected)` | 按实际乘坐关系和在线情况重新核对存档中的席位，对应工程架构第 3 节 |
| 房间视图 | `engine/TableRoomView.java`、`TableSession.roomView(recipient)` | 按接收者生成 |
| 网络 | `forge/forge/ForgeNetworking.java`（Forge 1.20.1 `SimpleChannel`）、`network/TableNetworking.java`、`network/TableRoomActionPayload.java`、`network/TableSeatPayload.java` | — |
| 请求限流 | `network/RequestLimiter.java` | 每名玩家 500 ms 内只处理一次请求 |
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
  - **对局实例号、决策号、画面序号**：`TableSession` 每局生成新的 `incarnation`，`decision` 表示当前决策窗口，`revision` 表示画面版本；`MahjongTableBlockEntity` 处理请求时逐项校验。这与工程架构第 4 节"画面序号与决策窗口分开""上一局请求必须失效"对应，最值得细读。
  - 按接收者过滤视图：各玩法的 `*View`（如 `engine/SichuanView.java`）、`world/TableViewSenders.java`，以及 `MahjongTableBlockEntity` 中按 revision 去重发送的 `SentView`。
  - 手牌可见性：`engine/PlayerHandVisibility.java`、`engine/SpectatorHandVisibility.java`。
  - 大数据包分片：`network/ChunkedPayload.java`、`network/ChunkedTransfer.java`。
  - 手牌界面：`client/TableHand.java`。
  - 资源覆盖与缺图回退：`client/TileFaceImages.java`、`client/TileFacePresets.java`、`client/TileFaceTexture.java`。
- **4C 暂停、重连与换人**
  - 暂停条件：`TableSession.paused()`，对局未结束且没有真人在座时暂停，与本项目"全员离开暂停"一致。同一处的 15 分钟自动结束不要照搬。
  - 离开与保留席位：`unseat(actor, voluntary)`、`leaveDecision()`、`resolveLeave(actor, retain)`。
  - 同队替补、撤销旧操作者权限需自行设计。
- **4D 结算与战绩**
  - `stats/StatisticsStore.java`、`StatisticsPersistence.java`、`StatisticsServer.java`：战绩独立于桌子保存，按 `matchId` 去重，可对照"结算 ID 只记一次"。
  - `engine/stats/MatchSummary.java`、`PlayerStatistics.java`、`LeaderboardView.java`。
  - `engine/SettlementTiming.java`、`engine/PointTransfer.java`。
  - 界面：`client/TableResultsScreen.java`、`client/LeaderboardScreen.java`、`client/ProfileScreen.java`。

### 阶段 5 · 立体桌面与智能输入

| 任务 | 可借鉴 | 说明 |
| --- | --- | --- |
| 桌面渲染 | `client/MahjongTableRenderer.java`、`client/TileMesh.java`、`client/TileRenderTypes.java`、`client/FurnitureRenderer.java`、`client/SeatRenderer.java` | — |
| 动画 | `client/TableAnimation.java`、`client/TableDeal.java`、`client/UiMotion.java` | — |
| 点选 3D 牌 | `client/TilePicking.java` | 第一版全部通过界面操作，留待以后 |
| 环顾 | `client/SeatedCamera.java`、`client/SeatedLean.java`、`mixin/SeatedLookMixin.java`、`mixin/TableCameraMixin.java` | 可借鉴"按住右键临时环顾"的实现，去掉其中的视角切换 |
| 界面焦点 | `client/KeyedFocus.java` | 界面重建后保持焦点 |
| 快捷键 | `client/TableKeyMappings.java` | 只借鉴注册方式，不要 V 键切换视角 |
| 倒计时显示 | `client/TableTurnClock.java`、`client/TableHud.java` | — |

### 阶段 6 · 中世纪主题

- 资源覆盖思路同 4B，另有 `client/TileBackPresets.java`、`client/ClothTexture.java`（桌布）。
- 家具外观随木材和染色变化：`world/FurnitureBlockEntity.java`、`item/FurnitureWood.java`。
- `art/` 只可参考美术流程，素材不能直接使用。

### 阶段 7 · 整合包实测

- `fabric/src/smoke/`：自动启动并验证的冒烟测试思路（Fabric 版）。
- MChjong 的 README 中对最低 Forge 版本的写法，可参考兼容性记录。

### 阶段 8 · 斗地主

没有对应玩法。可复用阶段 4 的框架思路和 `client/TableHand.java` 的手牌布局。

### 阶段 9 · 内置 AI 与车万女仆

| 任务 | 可借鉴 | 说明 |
| --- | --- | --- |
| 女仆联动 | `compat/maid/MaidTables.java`、`MaidMahjongTask.java`、`MaidExtension.java`、`forge/compat/maid/ForgeMaidExtension.java` | 女仆绑定桌子（坐标、维度、桌子 ID），由行为任务寻座入座；入座期间临时调整 `rideable`，避免跟随主人换座 |
| 可选依赖 | MChjong `forge/build.gradle` 中女仆模组为 `compileOnly` | 未安装女仆也能运行 |
| 实体电脑玩家入座和离场 | `TableSession.joinEntityBot()`、`leaveEntityBot()`、`canAddCompanion()`；`engine/TableParticipant.java` 的 `bot`、`entityBot` 字段 | — |
| 内置电脑玩家 | `RoomAction` 的 `FILL_BOTS`、`SET_BOT`；`engine/RiichiAutoPlay.java`、`McrAutomation.java`、`SichuanAutomation.java` | 策略是麻将专用的，可借鉴"只读本席位视图、走正常校验"的接口形态 |
| 测试 | `BotScenarioTest`、`SichuanBotTest`、`McrBotTest` | — |

女仆加入条件、离场替补和托管范围在本项目中仍待定，借鉴前先与用户确认。

### 阶段 10 · 飞行棋

没有对应代码。`client/TableDice.java` 的掷骰展示可作参考。

### 阶段 11 · 德州扑克

没有对应玩法。点数转移和结算可对照 `engine/PointTransfer.java` 与各 `*Settlement.java`，边池需自行设计。

### 阶段 12 · 川麻

可借鉴的内容较多。

- 规则：`engine/SichuanGame.java`、`SichuanRules.java`、`SichuanSettlement.java`、`SichuanWall.java`、`SichuanPlayerState.java`、`SichuanAction.java`、`SichuanSession.java`、`SichuanView.java`、`SichuanCodec.java`、`SichuanRoomSettings.java`、`SichuanRuleOption.java`、`SichuanPreset.java`。换三张、定缺、花猪等在 `SichuanGame` 与 `SichuanSettlement` 中。
- 多人响应与优先级：`engine/src/test/` 下的 `ReactionRulesTest`，配合 `TableSession` 的决策窗口。
- 客户端：`client/SichuanTableAdapter.java`、`SichuanTableControls.java`、`SichuanRulesScreen.java`，以及公共的 `ChineseTableScene`、`ChineseSceneRenderer`、`ChineseRiverLayout`、`ChineseMeldLayout`。
- 测试：`SichuanGameTest`、`SichuanRoomSettingsTest`、`SichuanBotTest`。
- 采用哪套川麻规则、计分表与结算时点，开工前仍需与用户确认，不默认沿用 MChjong 的规则。

### 阶段 13 · 日麻

可借鉴的内容较多。

- 规则：`engine/RiichiGame.java`、`RiichiRules.java`、`RiichiGameState.java`、`RiichiPlayerState.java`、`RiichiSession.java`、`RiichiView.java`、`RiichiCodec.java`、`RiichiRoomSettings.java`、`RiichiRuleOption.java`、`YakuCatalog.java`、`YakuSet.java`、`HandCalculator.java`、`HandScore.java`。
- 役种和点数计算依赖外部库 `io.github.ssttkkl:mahjong-utils-jvm`（Kotlin，经 `MahjongUtilsInterop.java` 对接）。本项目是否引入该依赖，需用户决定。
- 同一张桌选择不同规则：`engine/MahjongVariant.java`、`VariantDefinitions.java`、`network/TableVariantPayload.java`、`network/VariantListPayload.java`。
- 测试：`HandScoreTest`、`RiichiSafetyTest`、`TenpaiHintsTest`、`TenhouFormatTest`、`YakuSelectionTest`。

### 阶段 14 · 中世纪地产棋

没有对应代码，只能复用框架思路。

## 维护

参考仓库更新后，类名和行为可能变化。引用前先核对当前分支与提交，并更新本文开头的版本。新增借鉴结论时，注明借鉴了什么、没有采纳什么。
