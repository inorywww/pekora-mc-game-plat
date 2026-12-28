# 包结构与重构边界

[返回目录](README.md)

## 专项重构包规划

[专项重构 R](../games/color_cards/plans/refactor.md#专项重构-r) 的目标布局如下。路径相对各源码根的 `dev/gameplat/`，每项按实际依赖落地。R1 只记录方案，实际迁移状态见[看板](../../TASKS.md)。保持两个 Gradle 工程和单 JAR 发布方式，公共协议数据与实现分离。

| 根路径 | 按职责规划的子包 | 迁移要点 |
| --- | --- | --- |
| `common/client/colorcards` | `card` 牌面和贴图、`hand` 手牌、`screen` 界面、`input` 输入 | R2 先归类已有文件，R7 再拆界面和输入。牌面供手牌及桌面共用，不能反向依赖界面。 |
| `common/client/colorcards/tabletop` | `layout` 空间布局、`animation` 轨迹、`playback` 时序、`scene` 投影、`style` 危险等级样式、`effects` 特效、`render` 绘制 | R3～R6 先整理绘制和共享数据，再分离队列与投影。绘制消费场景，动画进度不决定游戏结果。 |
| `common/client` | `room` 房间和榜单、[ring](../../src/main/java/dev/gameplat/common/client/ring) 共用圆环 | 房间行号仅作显示。两款游戏共用圆环布局、箭头时钟、轨道、头像框、余牌及计时绘制，各自提供座序、行动者和公开状态。共用层不依赖游戏快照。 |
| `common/game/colorcards` | `session` 会话及权限、`persistence` 对局存档、`stats` 战绩、`sync` 同步、`view` 视图、`network/request` 请求、`network/update` 更新与编解码 | R8 权限暂随会话。网络内按请求、更新、编解码分类，同包协作紧密的消息与编解码器保留同包。 |
| `common/world` | `table` 桌子、`seat` 座椅、`room` 房间订阅 | R9 保持物理椅位与游戏逻辑席位分离。桌面、桌边和椅子仍指向同一桌实例。 |
| `engine/games/colorcards` | `card` 牌、`rules` 规则、`event` 事件、`view` 视图和结算、`save` 存档、`stats` 战绩 | R10～R11 保留 ColorCardsGame 入口。回合、决策和效果先按职责拆类，只有消除互相访问后再分为 round、decision、effect 子包。 |
| `forge` | 沿用 `registry`、`client`、`network`、`event`、`compat` | 每次移动都检查平台接线和专用服务器类加载。保持可选依赖隔离。 |

### R2～R6 客户端实现

- [牌面与资源](../../src/main/java/dev/gameplat/common/client/colorcards/card)和[手牌](../../src/main/java/dev/gameplat/common/client/colorcards/hand)由 screen 调用。手牌点击沿用当前显示帧，牌面同时供个人界面与世界桌面使用。界面生命周期和输入见 R7。
- [TabletopPlayback](../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/TabletopPlayback.java) 持有队列，传给场景的是只读 PlaybackFrame 和当前提示。SceneSampler 决定投影或回退。SceneProjection 计算手牌、牌堆与飞牌位置，EffectProjection 处理方向、惩罚和特效。两者仅在本帧使用，TabletopScene 返回绘制数据。布局和运动代码不依赖队列。
- [TabletopRenderer](../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/TabletopRenderer.java) 保持原有透明绘制顺序。场景与特效共享的 LightningStyle、PenaltyStyle 放在 style，避免场景反向依赖绘制层。资源替换入口见[美术资源指南](assets.md)。

### R7～R9 界面与 MC 公共层

- [ColorCardsScreen](../../src/main/java/dev/gameplat/common/client/colorcards/screen/ColorCardsScreen.java) 管理界面生命周期和事件转发。房间和牌局共用 [TableInput](../../src/main/java/dev/gameplat/common/client/TableInput.java) 处理右键环顾、背包和聊天。[MatchDisplay](../../src/main/java/dev/gameplat/common/client/colorcards/screen/MatchDisplay.java) 在 HUD 和操作界面间共享圆环、手牌与选牌状态。失去席位、切桌或换局时清除私人显示状态。`RoomClientEvents` 经 [CardScreens](../../src/main/java/dev/gameplat/forge/client/CardScreens.java) 统一选择当前界面、等待 HUD 和快捷键，详见[输入与联动](architecture.md#输入与联动)。`CardWorldInput` 只在等待时接入查看和回正，切回世界时过滤未释放的攻击、使用键和跨界面双击。[共用输入](../../src/main/java/dev/gameplat/common/client/input)处理焦点、长按、分层 Esc 和主动收起，[四色牌输入](../../src/main/java/dev/gameplat/common/client/colorcards/input)判断本游戏的输入模式。CardInputMode 只读取当前快照、查看者身份和界面状态，不操作鼠标。操作指针也用于弹窗，不能作为出牌凭证。DecisionPointer 只在等待环顾切到操作时定位一次，复用手牌和操作栏布局，按窗口尺寸转换 GUI 坐标。收到新移动事件前忽略旧悬停与左键坐标。ScreenPresses 在界面接管时采集已按下的键与鼠标按钮并跟踪释放，CardPressGuard 记录最近绘制的决策。ClientColorCards 跨界面重建保留最近提交的桌 ID 和令牌，断开连接后清理。服务端仍负责最终校验。管理确认先于结算、清空选择和原版菜单。HandPanel.sample 同时服务于绘制和点击，按当前动画时间定位手牌。HandArea 计算 GUI 分区，HandPages 按整手实体 ID 维护分页和选中页，CardHandLayout 的下标只对应当前页。HandReorder 处理同页重排，HandArrival 合并收牌偏移和发牌透明度，HandDeparture 核对整手 ID 后才生成离手残影。HandFace 的悬停放大不参与点击。

[HandSelection](../../src/main/java/dev/gameplat/common/client/colorcards/hand/HandSelection.java) 依据服务端提供的可单出牌与共享规则 PlaySelection 计算追加、替换、取消。PlayOutcome 只计算本人手牌里的自动附带牌和收尾标志，RingPreview 从当前快照和选择推导方向及目标。预告不进入网络、桌面同步或存档。出牌仅发送手动点选的实体 ID，按原序提交。CardPressGuard 在重选后等待新帧，防止同一按钮变为摸牌时连点穿透。ClientColorCards 复用提交记录锁定当前决策。

特殊决策共用私人决策令牌和点击保护。[DefensePreview](../../src/main/java/dev/gameplat/common/client/colorcards/hand/DefensePreview.java) 根据服务端可出牌、当前桌面和本人选择，用引擎的 DrawPenalty 计算反制前后张数。反弹按反方向找下家，转移沿当前方向。摸四待选色时从公开顶牌和未累加的惩罚推导预告，选色确认后才采用新快照。汽水喷发与普通惩罚分窗，各自使用公开时限与私人令牌。
- [会话和权限](../../src/main/java/dev/gameplat/common/game/colorcards/session)维护对局与待分发动作。每桌每刻通过 drainFrame 一次取走公开动作与开局标志。公开桌面和按接收者裁剪的快照放在 [view](../../src/main/java/dev/gameplat/common/game/colorcards/view)。编解码器只依赖视图和规则数据。跨包测试使用测试目录下的 SessionFixture 和 AccountingFixture。
- [桌子](../../src/main/java/dev/gameplat/common/world/table)通过 TableSeats.Chair 查询朝向，通过 TableMount 跟踪乘客和清理实体。[座椅](../../src/main/java/dev/gameplat/common/world/seat)处理挂载与换座，成功后回调[房间](../../src/main/java/dev/gameplat/common/world/room)。RoomViews 管理订阅，MatchPanels 保存按连接、按桌生效的待处理面板请求。FurnitureRegistry 传入座椅实体类型、入座和查桌入口，RoomViews 不依赖 Forge 注册类。

### R10～R11 四色牌引擎

- [ColorCardsGame](../../engine/src/main/java/dev/gameplat/engine/games/colorcards/ColorCardsGame.java) 保留对外入口。游戏定义在 rules.ColorCards。LightningPower 统一汽水威力边界，供事件、桌面视图和恢复校验使用。密封事件及其直接实现放在同一 event 包。RoundViews 读取回合并组装公开桌面与个人视图，视图数据不引用内部回合类。
- [ColorCardsRound](../../engine/src/main/java/dev/gameplat/engine/games/colorcards/ColorCardsRound.java) 校验操作和分派超时。RoundState 持有本局唯一一套牌区、时钟与决策、随机流、进行中效果、胜负和事件收集器。RoundEffects 处理已通过校验的出牌与选色，TurnProgression 处理罚摸、传雷、跳过和自动摸牌。它们与决策窗口和牌区共用包级访问，保留在同一包。
- [RoundPersistence](../../engine/src/main/java/dev/gameplat/engine/games/colorcards/RoundPersistence.java) 负责稳定牌 ID 与运行状态的转换。先检查存档和窗口是否一致，再复用 TurnProgression 迁移旧决策。旧版无解普通惩罚和无盾闪电在暂停时保留原窗口。全员归位、提前恢复或替补补齐时由 ColorCardsRound 消费一次旧窗口，从当前席继续，不重复判雷。四色牌快照留在 save 包。两款游戏共用的席位状态 `Presence` 和存档异常 `SnapshotException` 放在引擎根包。
- [策略对照脚本](../../scripts/colorcards/compare) 对当前和历史版本使用同一份策略。历史版本只调整临时驱动中的视图导入，历史引擎仍从固定提交读取。

### R1 依赖核对与迁移顺序

基线 `3ae0baa`。使用 JDK 17 的 `jdeps -verbose:class -filter:none` 检查根工程和 engine 的 main、test 编译输出，再对照源码检查包级成员、常量、注册、脚本和测试。字节码检查不覆盖内联常量、字符串路径或运行时行为。

1. **R2 手牌与贴图**。将 CardTextures、CardFaceRenderer 移至 card，CardHandLayout、HandSelection、HandArrival、HandDeparture、HandReorder 移至 hand，ColorCardsScreen、ColorCardsUiLayout 移至 screen。CardHandLayoutTest 中的贴图探测断言依赖包内 CardTextures.resolve，ColorCardsUiLayoutTest 的角标断言依赖包内 CardFaceRenderer.cornerLabel。分别抽到 card 的测试，其余断言留在对应功能包。同步修改 ClientColorCards、TabletopRenderer、ClientResourceRegistration、RoomClientEvents 及 [素材指南](assets.md)。
2. **R3～R6 桌面**。TabletopEffects 依赖布局、牌堆厚度及场景数据。先在同包按特效拆类，只在共享数据可读时移入 effects。TabletopPlayback、TabletopScene 与 DrawAnimation、ClearAnimation 互相引用。先提取独立的帧输入、通知与轨迹参数，使投影不再接收整个播放队列，再分包。切勿为移动包直接公开投影内部状态。核对 TableRendererRegistration 和 17 个桌面测试源文件。
3. **R7 输入**。ColorCardsScreen 保留 Minecraft 生命周期和事件转发，分离绘制与按键处理。同一份手牌布局用于显示和命中判定，保留选牌顺序、确认及关闭记录的生命周期。5.3 由 CardControls 在当前界面内管理焦点、输入和回正。CardInputMode 判定是否可操作，CardPressGuard 按最新呈现的桌、局和完整决策令牌拦截旧点击。Forge 客户端的 CardKeyRegistration 安装可改键映射，物品栏和其他界面不消费桌游快捷键。
4. **R8～R9 服务端**。ColorCardsStatsNbt 随战绩读写迁移。ColorCardsSession 的测试时钟入口及桌面投影存在包级访问，先明确同步需要的只读数据。TabletopUpdate 与 PublicActionCodec、PublicEventCodec 联动。RoomViews 和 ChairInteraction 双向引用，TableSeats 同时识别桌椅方块，先明确座位变更通知和空间查询入口再拆包。保留损坏存档保护及同队校验。
5. **R10～R11 引擎**。PublicAction.Event 是密封接口，当前无命名 Java 模块，直接实现 CardEffect、LightningEffect 必须和接口同包迁移。R1 时 LightningEffect 读取 Lightning 的包内常量，PublicTurn、PublicPiles 和 RoundViews 读取回合内部状态。迁移时先分离视图数据与组装逻辑。保留单一回合状态，避免复制可变牌堆。脚本 `scripts/colorcards/compare` 同时编译历史和当前引擎，StrategyComparison 与 current/DrawTracker 依赖包内 ColorCardsRound、RoundDecisions、RoundOpening 等。保留同包适配或按版本分开适配，不能改历史基线来消除差异。用 `bash scripts/colorcards/compare` 复查。
6. **跨层检查**。R12 将 [GameDefinition](../../engine/src/main/java/dev/gameplat/engine/GameDefinition.java) 放在 GameId 同层，规则和注册表都依赖定义。房间通过回调请求榜单。Forge 路由只依赖消息和接收接口，[ClientNetworkRegistration](../../src/main/java/dev/gameplat/forge/client/ClientNetworkRegistration.java) 在客户端初始化时安装接收逻辑。[PackageBoundaryTest](../../src/test/java/dev/gameplat/PackageBoundaryTest.java) 检查引擎和非客户端字节码，两个网络入口均纳入检查。R13 已验证干净构建后的开发独立服和简中双端。
   - 注册、网络、CardTextures 和 ColorCardsStatsData 保留对 GamePlat.MOD_ID 的常量引用。检查包循环时需区分 javac 保留的常量池引用与实际方法调用，避免为消除静态引用而复制模组 ID。

## 斗地主客户端接入

- [共用输入](../../src/main/java/dev/gameplat/common/client/input)维护两款游戏的可改键查看、回正和角度插值。四色牌的 [DiscardAim](../../src/main/java/dev/gameplat/common/client/colorcards/input/DiscardAim.java) 定位弃牌顶面，斗地主核对同桌同局后定位桌心。按住查看键时，两款游戏分别判断可否选择。
- [斗地主客户端](../../src/main/java/dev/gameplat/common/client/doudizhu)分为公开桌面、本人手牌输入和三席界面。第六组将世界动效和音效分别放在 `animation` 和 `audio`，由 `PokerMotion` 从公开桌面识别事件。绘制与命中共用包内布局、快照和牌面。保持辅助类型包内可见，避免为拆包扩大公开接口。公开牌背和牌面渲染不接收私牌列表。
