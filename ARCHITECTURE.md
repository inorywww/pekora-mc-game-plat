# Pekora Game Plat 工程架构

设计基线 · 2026-12-15 · 实际进度见 [进度表](PROGRESS.md)

第一条要跑通的路径是两名玩家连接独立服务端，在同一张桌子完成一局原创四色牌，再原桌重开。本文描述实现边界和建议的数据流。产品决定见 [讨论清单](DISCUSSIONS.md)，交互示例见 [玩法设计](GAME_DESIGN.md)，实测结果见 [进度表](PROGRESS.md)。

## 实服反馈专项的实现边界

[专项候选 v15](docs/compatibility/stage7.md#实服反馈候选与统一试玩)包含牌组兼容、自动事件过渡、入座与等待交互、自由旁观和隐藏牌面。

- **牌组**。`ColorCardsSave` 按 `FormatVersion` 选择 `StandardDeck`。v1 为 122 张，v2 为 124 张，仅新增 `none/lightning/3`、`none/lightning/4`。`CardZones` 持有本局牌组，按该集合校验实体 ID 和归属，再次保存沿用原版本。禁止按张数猜测版本或补牌。`TableMatchStorage` 保留坏档及未知版本原文并阻止覆盖。
- **时间**。服务端保存自动事件的进度及剩余时间，按时钟推进。过渡期间没有可提交的决策，下一决策实际开放才起计。不阻塞服务器线程，不等待客户端动画完成。重载、重连不重复执行已经生效的罚摸或结算。`OpenDecision` 复用时钟，`after_turn` 在到期后换人，`same_turn` 回到同席，`blocked` 按 `ConsecutiveBlocked` 检查连续无牌可走的席数。每次 tick 最多消费一个窗口。
- **输入**。参与者在发牌、过渡和等待时只显示 HUD，保持原版输入路径。操作、临时查看、房间和管理使用需要指针的界面。将订阅、可见信息与前台界面开合分开，关闭其他界面时按最新席位和决策恢复，避免旧按键跨状态生效。
- **旁观**。一次只主动旁观一桌。退出、切桌和结算后清理旧订阅，防止迟到更新覆盖新目标。公开信息与操作授权分别检查。隐藏正面使用同一张中性素材，客户端无须知道真实牌面。

## 1. 构建与依赖方向

首发目标为 Minecraft Java 1.20.1、Forge 47.4.28、JDK 17。每个游戏版本和加载器组合只发布一个包含全部内置游戏的 JAR。玩家无需逐款安装。

下表定义逻辑边界。阶段 1 已按此落地：`engine/` 是独立的 Java 子工程，单独编译和测试；common 与 forge 由根目录的 Forge 工程一起编译。根工程的 `jar` 任务把 engine 的类并入同一个模组 JAR，开发运行配置也把 engine 源码算作 `pekora_game_plat` 模组的一部分。没有为尚未支持的加载器或游戏创建空模块。

| 边界 | 负责 | 不应依赖 |
| --- | --- | --- |
| engine | 房间、逻辑席位、规则状态机、操作校验、超时、视图、快照与结果 | MC、Forge、网络连接、实体和界面类 |
| engine 内各游戏 | 自己的规则、状态、合法操作、超时动作、统计字段和 AI 策略 | 其他游戏的内部状态 |
| common 服务端 | 方块与物理座位、会话调度、世界读写、消息内容、身份与权限桥接 | 客户端渲染和输入类 |
| common 客户端 | 桌面渲染、个人界面、动画、输入和资源 | 完整服务端牌序、其他席位的私有数据 |
| forge | 注册、事件、网络收发、客户端初始化和可选联动入口 | 在通用入口直接加载客户端或缺失的第三方类 |

依赖由 Forge 入口指向 MC 适配代码，再指向纯 Java 引擎。引擎返回数据，不直接发包、改方块或播放动画。单人世界也走同一条服务端校验路径。由于 engine 独立构建，验收时用最终 JAR 在干净环境启动，检查引擎类与资源是否打包完整。阶段 1 已用 Forge 安装器搭建的干净服务端验证过一次，结果见 [进度表](PROGRESS.md)。

### 源码组织

入口 `dev.gameplat.forge.GamePlat` 只负责初始化和接入注册。注册按内容分组放在 `forge.registry`，例如桌椅的方块、对应物品与创造栏归入 `FurnitureRegistry`。注册类不处理摆放、座位、读档或绘制。随着功能落地，按上表的依赖边界和实际职责拆分，具体约定见 [工程文件组织](AGENTS.md#工程文件组织)。

### 专项重构包规划

[专项重构 R](DEVELOPMENT_PLAN.md#专项重构-r) 的目标布局如下。路径相对各源码根的 `dev/gameplat/`，每项按实际依赖落地。R1 只记录方案，实际迁移状态见[看板](TASKS.md)。保持两个 Gradle 工程和单 JAR 发布方式，公共协议数据与实现分离。

| 根路径 | 按职责规划的子包 | 迁移要点 |
| --- | --- | --- |
| `common/client/colorcards` | `card` 牌面和贴图、`hand` 手牌、`screen` 界面、`input` 输入 | R2 先归类已有文件，R7 再拆界面和输入。牌面供手牌及桌面共用，不能反向依赖界面。 |
| `common/client/colorcards/tabletop` | `layout` 空间布局、`animation` 轨迹、`playback` 时序、`scene` 投影、`style` 危险等级样式、`effects` 特效、`render` 绘制 | R3～R6 先整理绘制和共享数据，再分离队列与投影。绘制消费场景，动画进度不决定游戏结果。 |
| `common/client` | `room` 房间和榜单 | 榜单共用房间面板的布局、缩放和入口，R7 保留同包。公共状态缓存不散入各绘制类。 |
| `common/game/colorcards` | `session` 会话及权限、`persistence` 对局存档、`stats` 战绩、`sync` 同步、`view` 视图、`network/request` 请求、`network/update` 更新与编解码 | R8 权限暂随会话。网络内按请求、更新、编解码分类，同包协作紧密的消息与编解码器保留同包。 |
| `common/world` | `table` 桌子、`seat` 座椅、`room` 房间订阅 | R9 保持物理椅位与游戏逻辑席位分离。桌面、桌边和椅子仍指向同一桌实例。 |
| `engine/games/colorcards` | `card` 牌、`rules` 规则、`event` 事件、`view` 视图和结算、`save` 存档、`stats` 战绩 | R10～R11 保留 ColorCardsGame 入口。回合、决策和效果先按职责拆类，只有消除互相访问后再分为 round、decision、effect 子包。 |
| `forge` | 沿用 `registry`、`client`、`network`、`event`、`compat` | 每次移动都检查平台接线和专用服务器类加载。保持可选依赖隔离。 |

#### R2～R6 客户端实现

- [牌面与资源](src/main/java/dev/gameplat/common/client/colorcards/card)和[手牌](src/main/java/dev/gameplat/common/client/colorcards/hand)由 screen 调用。手牌点击沿用当前显示帧，牌面同时供个人界面与世界桌面使用。界面生命周期和输入见 R7。
- [TabletopPlayback](src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/TabletopPlayback.java) 持有队列，传给场景的是只读 PlaybackFrame 和当前提示。SceneSampler 决定投影或回退。SceneProjection 计算手牌、牌堆与飞牌位置，EffectProjection 处理方向、惩罚和特效。两者仅在本帧使用，TabletopScene 返回绘制数据。布局和运动代码不依赖队列。
- [TabletopRenderer](src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/TabletopRenderer.java) 保持原有透明绘制顺序。场景与特效共享的 LightningStyle、PenaltyStyle 放在 style，避免场景反向依赖绘制层。资源替换入口见[美术资源指南](ASSETS.md)。

#### R7～R9 界面与 MC 公共层

- [ColorCardsScreen](src/main/java/dev/gameplat/common/client/colorcards/screen/ColorCardsScreen.java) 管理界面生命周期和事件转发。房间和牌局共用 [TableInput](src/main/java/dev/gameplat/common/client/TableInput.java) 处理右键环顾、背包和聊天。[MatchDisplay](src/main/java/dev/gameplat/common/client/colorcards/screen/MatchDisplay.java) 在 HUD 和操作界面间共享圆环、手牌与选牌状态。失去席位、切桌或换局时清除私人显示状态。`RoomClientEvents` 根据当前订阅、实际坐骑与桌心、操作权限及前台界面决定展示层。`CardWorldInput` 只在等待时接入查看和回正，切回世界时过滤未释放的攻击、使用键和跨界面双击。[四色牌输入](src/main/java/dev/gameplat/common/client/colorcards/input)负责 Esc 顺序和输入模式判断。CardInputMode 只读取当前快照、查看者身份和界面状态，不操作鼠标。操作指针也用于弹窗，不能作为出牌凭证。DecisionPointer 只在等待环顾切到操作时定位一次，复用手牌和操作栏布局，按窗口尺寸转换 GUI 坐标。收到新移动事件前忽略旧悬停与左键坐标。HeldInputs 在界面接管时采集已按下的键与鼠标按钮，CardPressGuard 记录松开状态和最近绘制的决策。ClientColorCards 跨界面重建保留最近提交的桌 ID 和令牌，断开连接后清理。服务端仍负责最终校验。管理确认先于结算、清空选择和原版菜单。HandPanel.sample 同时服务于绘制和点击，按当前动画时间定位手牌。HandArea 计算 GUI 分区，HandPages 按整手实体 ID 维护分页和选中页，CardHandLayout 的下标只对应当前页。HandReorder 处理同页重排，HandArrival 合并收牌偏移和发牌透明度，HandDeparture 核对整手 ID 后才生成离手残影。HandFace 的悬停放大不参与点击。

[HandSelection](src/main/java/dev/gameplat/common/client/colorcards/hand/HandSelection.java) 依据服务端提供的可单出牌与共享规则 PlaySelection 计算追加、替换、取消。PlayOutcome 只计算本人手牌里的自动附带牌和收尾标志，RingPreview 从当前快照和选择推导方向及目标。预告不进入网络、桌面同步或存档。出牌仅发送手动点选的实体 ID，按原序提交。CardPressGuard 在重选后等待新帧，防止同一按钮变为摸牌时连点穿透。ClientColorCards 复用提交记录锁定当前决策。

特殊决策共用私人决策令牌和点击保护。[DefensePreview](src/main/java/dev/gameplat/common/client/colorcards/hand/DefensePreview.java) 根据服务端可出牌、当前桌面和本人选择，用引擎的 DrawPenalty 计算反制前后张数。反弹按反方向找下家，转移沿当前方向。摸四待选色时从公开顶牌和未累加的惩罚推导预告，选色确认后才采用新快照。汽水喷发与普通惩罚分窗，各自使用公开时限与私人令牌。
- [会话和权限](src/main/java/dev/gameplat/common/game/colorcards/session)维护对局与待分发动作。每桌每刻通过 drainFrame 一次取走公开动作与开局标志。公开桌面和按接收者裁剪的快照放在 [view](src/main/java/dev/gameplat/common/game/colorcards/view)。编解码器只依赖视图和规则数据。跨包测试使用测试目录下的 SessionFixture 和 AccountingFixture。
- [桌子](src/main/java/dev/gameplat/common/world/table)通过 TableSeats.Chair 查询朝向，通过 TableMount 跟踪乘客和清理实体。[座椅](src/main/java/dev/gameplat/common/world/seat)处理挂载与换座，成功后回调[房间](src/main/java/dev/gameplat/common/world/room)。RoomViews 管理订阅，MatchPanels 保存按连接、按桌生效的待处理面板请求。FurnitureRegistry 传入座椅实体类型、入座和查桌入口，RoomViews 不依赖 Forge 注册类。

#### R10～R11 四色牌引擎

- [ColorCardsGame](engine/src/main/java/dev/gameplat/engine/games/colorcards/ColorCardsGame.java) 保留对外入口。游戏定义在 rules.ColorCards。LightningPower 统一汽水威力边界，供事件、桌面视图和恢复校验使用。密封事件及其直接实现放在同一 event 包。RoundViews 读取回合并组装公开桌面与个人视图，视图数据不引用内部回合类。
- [ColorCardsRound](engine/src/main/java/dev/gameplat/engine/games/colorcards/ColorCardsRound.java) 校验操作和分派超时。RoundState 持有本局唯一一套牌区、时钟与决策、随机流、进行中效果、胜负和事件收集器。RoundEffects 处理已通过校验的出牌与选色，TurnProgression 处理罚摸、传雷、跳过和自动摸牌。它们与决策窗口和牌区共用包级访问，保留在同一包。
- [RoundPersistence](engine/src/main/java/dev/gameplat/engine/games/colorcards/RoundPersistence.java) 负责稳定牌 ID 与运行状态的转换。先检查存档和窗口是否一致，再复用 TurnProgression 迁移旧决策。旧版无解普通惩罚和无盾闪电在暂停时保留原窗口。全员归位、提前恢复或替补补齐时由 ColorCardsRound 消费一次旧窗口，从当前席继续，不重复判雷。跨层传递的快照和异常放在 save 包。
- [策略对照脚本](scripts/colorcards/compare) 对当前和历史版本使用同一份策略。历史版本只调整临时驱动中的视图导入，历史引擎仍从固定提交读取。

#### R1 依赖核对与迁移顺序

基线 `3ae0baa`。使用 JDK 17 的 `jdeps -verbose:class -filter:none` 检查根工程和 engine 的 main、test 编译输出，再对照源码检查包级成员、常量、注册、脚本和测试。字节码检查不覆盖内联常量、字符串路径或运行时行为。

1. **R2 手牌与贴图**。将 CardTextures、CardFaceRenderer 移至 card，CardHandLayout、HandSelection、HandArrival、HandDeparture、HandReorder 移至 hand，ColorCardsScreen、ColorCardsUiLayout 移至 screen。CardHandLayoutTest 中的贴图探测断言依赖包内 CardTextures.resolve，ColorCardsUiLayoutTest 的角标断言依赖包内 CardFaceRenderer.cornerLabel。分别抽到 card 的测试，其余断言留在对应功能包。同步修改 ClientColorCards、TabletopRenderer、ClientResourceRegistration、RoomClientEvents 及 ASSETS.md。
2. **R3～R6 桌面**。TabletopEffects 依赖布局、牌堆厚度及场景数据。先在同包按特效拆类，只在共享数据可读时移入 effects。TabletopPlayback、TabletopScene 与 DrawAnimation、ClearAnimation 互相引用。先提取独立的帧输入、通知与轨迹参数，使投影不再接收整个播放队列，再分包。切勿为移动包直接公开投影内部状态。核对 TableRendererRegistration 和 17 个桌面测试源文件。
3. **R7 输入**。ColorCardsScreen 保留 Minecraft 生命周期和事件转发，分离绘制与按键处理。同一份手牌布局用于显示和命中判定，保留选牌顺序、确认及关闭记录的生命周期。5.3 由 CardControls 在当前界面内管理焦点、输入和回正。CardInputMode 判定是否可操作，CardPressGuard 按最新呈现的桌、局和完整决策令牌拦截旧点击。Forge 客户端的 CardKeyRegistration 安装可改键映射，物品栏和其他界面不消费桌游快捷键。
4. **R8～R9 服务端**。ColorCardsStatsNbt 随战绩读写迁移。ColorCardsSession 的测试时钟入口及桌面投影存在包级访问，先明确同步需要的只读数据。TabletopUpdate 与 PublicActionCodec、PublicEventCodec 联动。RoomViews 和 ChairInteraction 双向引用，TableSeats 同时识别桌椅方块，先明确座位变更通知和空间查询入口再拆包。保留损坏存档保护及同队校验。
5. **R10～R11 引擎**。PublicAction.Event 是密封接口，当前无命名 Java 模块，直接实现 CardEffect、LightningEffect 必须和接口同包迁移。R1 时 LightningEffect 读取 Lightning 的包内常量，PublicTurn、PublicPiles 和 RoundViews 读取回合内部状态。迁移时先分离视图数据与组装逻辑。保留单一回合状态，避免复制可变牌堆。脚本 `scripts/colorcards/compare` 同时编译历史和当前引擎，StrategyComparison 与 current/DrawTracker 依赖包内 ColorCardsRound、RoundDecisions、RoundOpening 等。保留同包适配或按版本分开适配，不能改历史基线来消除差异。用 `bash scripts/colorcards/compare` 复查。
6. **跨层检查**。R12 将 [GameDefinition](engine/src/main/java/dev/gameplat/engine/GameDefinition.java) 放在 GameId 同层，规则和注册表都依赖定义。房间通过回调请求榜单。Forge 路由只依赖消息和接收接口，[ClientNetworkRegistration](src/main/java/dev/gameplat/forge/client/ClientNetworkRegistration.java) 在客户端初始化时安装接收逻辑。[PackageBoundaryTest](src/test/java/dev/gameplat/PackageBoundaryTest.java) 检查引擎和非客户端字节码，两个网络入口均纳入检查。R13 已验证干净构建后的开发独立服和简中双端。
   - 注册、网络、CardTextures 和 ColorCardsStatsData 保留对 GamePlat.MOD_ID 的常量引用。检查包循环时需区分 javac 保留的常量池引用与实际方法调用，避免为消除静态引用而复制模组 ID。

## 2. 注册与新增游戏

内部注册表通过稳定标识关联专属桌、可选规则和客户端表现。同一麻将桌可列出川麻与日麻。显示名交给语言文件，桌布、牌背、图标等资源可由资源包替换。存档不使用翻译文本或枚举序号标识玩法。

新增游戏时依次补齐以下内容。

1. 指定可用桌型、席位人数、默认规则、固定时限、超时动作和获胜条件。
2. 在纯 Java 层实现初始状态、按席位查询合法操作、应用操作、处理阶段转换和生成结算结果。
3. 分别定义公共视图、个人视图和可恢复快照，提供稳定的版本标识及读写测试。
4. 注册服务端规则和客户端表现，补齐资源、输入方式及统计指标。无需为新游戏另开发布工程。
5. 用固定牌序或种子验证正常、非法、超时和恢复路径，再联机验证。出现第二个实际复用者后再考虑提取公共组件。

洗牌、回合、骰子、棋盘和计分都可独立复用。核心接口不能要求所有游戏都有手牌、单一当前玩家、固定四座或固定的顺时针循环。暂不提供外部 SDK。

## 3. 状态所有权

| 对象 | 持有的数据 | 何时变化 |
| --- | --- | --- |
| 实体桌 | 维度、位置、桌实例标识、桌型、物理座位布局 | 放置、拆除、加载 |
| 当前对局 | 对局标识、规则、阶段、剩余时限、游戏状态、未决响应 | 开局、合法操作、超时、暂停、结算 |
| 逻辑席位 | 手牌、点数、棋子等局内数据，以及当前操作者绑定 | 局内操作或替补 |
| 操作者 | 真人 UUID、电脑或女仆标识以及权限 | 让座、接替、重新接管 |
| 现场实体 | 实际乘坐关系和在线情况 | 起身、断线、重连、区块加载 |
| 世界战绩 | 已入账结算标识和按游戏、玩家汇总的数据 | 正式结算 |

桌心的 `TableBlockEntity` 用 NBT 字段 `TableId` 保存桌子 UUID。服务端在 `onLoad` 时只为缺少标识的新桌或旧版桌子生成 UUID。通过 `TableItem` 放置时忽略物品携带的方块实体数据，保证原地重放也会得到新标识。桌子标识与对局快照分开保存。

边缘的 `TableSpaceBlock` 通过偏移定位桌心，不另存标识。`TableSeats.at` 从桌子正面起顺时针编号 0～3，只返回归属本桌的椅位。空位保留编号，增减椅子不会改变其他位置的编号。

物理椅子、逻辑席位、庄家等规则角色、操作者是四个概念。轮庄只改角色。替补只换操作者并更新授权。重连按当前绑定找席位。同步时重新核对实际乘坐关系，避免把存档里的旧在线状态当成当前授权。

## 4. 一次操作如何完成

准备房间通过 `ReadyRequest` 和 `StartRequest` 上行、`RoomUpdate` 下行。服务端每刻结束时只检查玩家当前乘坐或主动查看的桌子。新入座或跨桌在取得席位和挂载成功后请求 OPEN，同桌换座不发送新的开合指令。入座者按乘坐实体确定桌子，旁观者右键查看，离桌心 8 格起停止同步。视图变化或明确要求打开、收起面板时发送更新，空更新清除旧视图。客户端退出时清空缓存。

`RoomView` 包含维度、桌心位置、桌实例 ID、游戏标识、人数上限、椅位分布和成员的公开身份、椅位、房主及准备状态。每个接收者只得到自己的操作提示和对应操作序号。旁观者与等待中的房主均为 NONE。客户端按钮状态不作为服务端授权依据。

`ReadyRequest` 只传桌实例 ID、本人准备操作序号及目标状态。服务端按连接和实际乘坐重新检查成员身份、桌椅归属与合法操作。新座位随机起号，换座或成功操作后递增，不因他人准备而改变。准备成功的普通成员收到收起指令，取消准备不强制开关面板；房主面板不受他人操作影响。

`StartRequest` 只传桌实例 ID 和房主当前看到的开局序号。服务端重新检查所有席位的实际乘坐、房主、人数和准备状态。开局序号由整个准备房间维护，重建时随机起号，进出、换座、准备状态改变或重置后失效。每个序号只接受一次。阶段 3 仅向房主返回 `START_ACCEPTED`（开局校验通过），不锁定座位、不发牌，阶段 4 再接入正式对局。

四色牌当前协议 **v15**，两端均拒绝与旧版混装。`ColorCardsUpdate` 首字段按 0 清除、1 视图、2 旁观结果区分。普通清除包大小不变。只有同一维度、位置、桌实例与局号的前一份公共视图可接收旁观结果。该包仅附定位与可选胜者名。服务端生成结果时释放订阅，客户端单独计时 3 秒，末尾 500 毫秒淡出。新房间、换桌、重开、离开范围和卸载世界均撤销提示。

牌面副本号允许第三、第四张汽水，数量上限由当前牌组提供。公开发牌动画接受 122、124 两种起始总量，摸牌堆和单次回收至多 123 张，弃牌堆含顶牌至多 124 张。沿用 v12 管理机制，管理权限快照和四种管理请求增加同一份 64 位状态编号。会话创建或读档时随机起号，席位状态、操作者或暂停恢复变化时递增，普通出牌和倒计时刷新不重置。服务端拒绝旧编号，仍按连接、实际座位、订阅与实时权限校验。编号不写入存档。

以下操作回执沿用 v11。上行操作附带本次尝试编号，原有桌、局、席、决策令牌与乘坐校验仍然生效。个人下行由 CardDelivery 封装，连接内序号防止迟到视图回滚。普通快照不解除同一决策的锁。回执只回请求者，按其当前订阅重新投影，明确拒绝后允许在同一决策中重试，过期尝试不能解锁后来的提交。私人预览不随回执广播。

超过 500 毫秒显示等待图标。提交后 3 秒无响应，每 3 秒最多发一次 CardRefresh，仅携带尝试编号。服务端按连接另限每 2 秒一次，不按客户端指定位置读取数据，不重放动作。若查询仍返回同一决策，允许本人重试。换窗、离席和断线终止在途查询。若重新归座仍收到原来待确认的令牌，另用新编号核对一次当前视图。

四色牌协议 v10 在 `ColorCardsUpdate` 的桌面暂停标志后增加两个 VarLong，分别表示公开计时窗口标识和原始总毫秒数。准备期为 0 和 2000，无决策为 0 和 0。决策窗口只提供会话内顺序递增的公开编号及 10、15 或 30 秒的时长。窗口内按剩余时间向上取整到秒去重，换窗立即刷新。归位和接替可以换操作令牌，计时标识保持不变。读档时从头编号，不写入存档。仅当前在座操作者接收私人决策。v15 沿用这些计时字段。过渡期间使用 0 和 0，圆环高亮受影响席位，不画倒计时。

世界桌面独立于个人面板。v14 在准备状态后新增 VarInt `transitionMillis`，0 表示没有过渡，1～3000 为过渡总毫秒数。`TabletopUpdate` 承载公共牌面、牌堆大小、阶段以及逻辑席位与椅位、操作者和余牌数的对应关系。报单标记由余牌数推导。未结算时附带 `PublicTurn`，包含当前逻辑席位、准备状态、方向、累计普通惩罚和可选的汽水状态（沿用 `Bolt` 标识，包含威力、判定色和是否命中）。汽水与普通惩罚归属当前席，暂停时保留，终局移除回合信息。世界快照不携带私牌、操作令牌、历史事件或不断变化的毫秒倒计时。服务端按区块跟踪和桌心距离（暂用不足 8 格）筛选接收者。每个连接按维度、桌心、桌实例和局号去重，更新与移除共用递增序号。空内容只撤销指定旧局，不关闭私人界面。结算保留内存桌面，仍仅持久化未结束的对局。客户端通过 `ClientTabletops.at(dimension, center)` 查询。连接内按下行序号过滤重复和迟到包，卸载世界只清理对应维度，断线时清空全部桌面和序号。

v15 继续沿用 v8 的动作区，在快照后附加本次更新的公开动作，首次同步只发快照，移除包没有动作区。每包最多 32 组请求（1 字节组数），合计最多 512 个事件（每组 2 字节事件数，组内不能为空）。`PublicActionCodec` 按结算顺序保留分组，终局事件只能出现在结算快照的末尾。`PublicEventCodec` 用同包手牌行索引引用逻辑席位，出牌只传公开牌面，摸牌和清空只传席位与数量。拒绝未知事件、越界索引、截断及多余数据。

自 v9 起，仅在准备期快照的 `preparing` 后写入一个字节的 `opening` 标记。新建会话的第一次 `TabletopDispatch` 消费标记，所有当刻可见连接共用，无人接收时也不保留。读档不会创建标记。标记只允许出现在进行中的初始发牌快照，不能与动作批次混用。迟加入、重连或序号缺失直接采用最新快照，客户端不会从手牌张数推测新局。

客户端按 `TurnPacing` 共用落牌、组合间隔和飞牌时长。`TabletopPlayback` 在过渡内安排提示和动画，积压时至多加速到两倍，必要时丢弃旧队列。时间仍不足或更新不连续时直接对齐快照。过渡席的自动摸牌和罚摸在飞牌落地时亮牌，已有本人决策时立即显示全部可用牌。

每局的 `PendingTabletopActions` 仅暂存本刻已确认的非空动作，包括自动推进，既不存档也不跨刻积压。超限时丢弃整批动画，保留最终快照。每刻末 `TabletopSync` 为每桌创建一次 `TabletopDispatch`，即使无人接收也取走动作，有接收者才生成共享快照。`TabletopTracker` 仅对上一刻也看到同维度、桌心、桌实例和局号的连接附加动作。有动作时即使快照相同也下发。路过者、主动旁观者和参与者共用公共数据，个人面板独立按当前操作者投影。

主动旁观沿用单桌订阅。`WatchTarget` 区分准备房间与具体对局，房间查看不会自动订阅随后开始的对局。服务端先核对玩家当前乘坐或查看的桌子，步行旁观按公共身份生成牌局视图，再用真实身份计算接替和清空权限。只有乘坐本桌且拥有对应席位的操作者可以接收私牌。退出旁观立即清掉个人面板，客户端仍记录更新序号，在服务端撤销订阅前忽略同桌迟到的公共刷新和结算。再次主动打开、换桌或收到接替后的私人视图时解除限制。公共桌面单独按距离同步。

[四色牌声音](src/main/java/dev/gameplat/common/client/colorcards/audio)只在客户端刻末更新。TableSounds 按已接收的公开批次与操作序号合并纸牌声，TableMix 按维度、桌心、桌实例和局号管理世界音源。只采样当前帧，不从渲染次数推断事件。MatchSounds 读取接收者视图，依靠公开计时窗、本人决策、报单序号及结算状态判断本地提醒。切换前台保留订阅，切桌、暂停、退出和断线清理相应声音，不缓存手牌。CardAudio 通过 MC SoundManager 播放本地资源，不另发声音包、写入存档或增加服务端注册项。资源键与混音见[田园音效设计](ASSETS.md#田园音效设计)。

罚摸使用同一套桌面与个人动画时钟。`PenaltyLandings` 在排队时按公开席位记录落点，依据实际压缩后的时长换算，队列中断即失效。`HandArrival` 只在本机按私有快照中新牌的抽取顺序对应落点，布局、翻页与点击使用同一份可见列表。接受惩罚的回执先到时最多等 150 毫秒配对刻末推送。已有本人决策、暂停、缺少动画或数据不匹配时不延迟操作。公开数据中不增加私牌字段。

客户端 `ClientTabletops.at` 始终返回最新快照，`sceneAt` 提供开局或常规动作的当前绘制数据，`playbackAt` 按单调时钟采样该桌 `TabletopPlayback`。同一包保留前后快照与请求分组，同一请求内连续出牌按 80 毫秒间隔重叠。重复采样不会推进状态，跳帧直接跳过已结束的动作。待播时长暂限 3 秒。包含汽水或普通惩罚接受事件的批次若超出剩余时间，按比例加速至多两倍，保留原动画内部时序。仍超限、其他批次超限或收到纯快照时清空队列，直接展示最新快照。时间从客户端主线程接收时计算。下行序号由整条连接共享，跳号时无法定位缺包所属桌，所有队列中断，各桌下一份快照仅用于重新对齐。暂停、换局和换桌不沿用旧队列，匹配的移除包、世界卸载或断线随快照清理队列。

后续操作请求与正式对局按以下流程设计。

1. 客户端发送桌位置、桌实例与对局标识、决策标识、操作及参数。连接决定玩家身份。客户端不得指定自己摸到了什么牌或应得多少分。
2. 服务端在游戏线程检查所在维度、目标桌、交互条件、当前绑定、阶段、时限及参数范围。清档和替补等管理操作另走相应权限检查。
3. 引擎从当前状态重新计算该席位的合法操作。拒绝重复、过期、越权或非法请求，按需重发最新视图。重开或同址重放桌子后，上一局的请求必须失效。
4. 应用操作，推进阶段，标记持久数据变更。客户端只消费结果和动画事件。丢失动画、界面关闭或帧率下降都不能阻止对局推进。
5. 按接收者生成新视图。旁观者得到公开牌面、牌背数量等信息。操作者额外获得自己的手牌、可选动作和时限。替补生效时撤销旧权限并清理旧客户端的私人界面。

**同时响应的关键点**是把画面更新序号与决策窗口分开。例如 B、C 同时有响应权，B 提交后画面更新，C 对同一窗口的首次有效响应仍可提交。每席位只接受一次有效决定。由规则处理优先级、并列与超时，不能用网络到达顺序决定胜负。

发给客户端的方块更新、菜单、调试信息和动画事件都应检查私密字段。严禁把完整存档复用为公开同步包。客户端重新进入时先取当前视图，无需重放操作历史。

## 5. 存档与一致性

桌子方块实体持有一份当前对局，世界独立保存长期战绩。建议使用带格式版本的快照，并将 NBT 转换放在 MC 层。

- **保存**。保留对局标识、规则及版本、席位绑定、阶段、牌堆顺序或后续随机状态、分数、待处理响应和剩余计时。保存已发生的随机结果，恢复不能重新掷骰或再次发牌。
- **恢复**。加载前校验版本与合法性。重载后先暂停，再重建现场绑定。全员到齐自动继续，未到齐可由已入座者手动恢复。暂停和服务器离线时间不扣除剩余时限。
- **清空与拆除**。清空要经二次确认和服务端权限校验。拆桌直接删除本桌对局，掉落物不携带进度。区块卸载不执行拆桌逻辑。两者都不撤销已结算战绩。
- **正式结算**。建议以对局标识和结算序号生成稳定的结算 ID。冻结结算时的操作者与结果，将去重标识和统计更新放在同一份世界数据中。重试使用相同 ID。应测试写入中断与重复载入，不能仅凭内存标志宣称异常崩溃时不丢账。
- **旧档与异常**。建议能迁移则迁移，不能解析时保留原始数据并提示原因，避免静默覆盖。恢复能力以最近成功保存的数据为限。

## 6. 客户端与外部联动

### 从临时素材过渡到正式主题

阶段 1～4 不依赖外部美术素材。先用原版纹理、基础模型与程序绘制，阶段 5 接入立体表现，阶段 6 再批量制作原创资源。原型与正式主题遵守同一套约定。

资源路径、制作尺寸、换肤示例及验收清单见[美术资源指南](ASSETS.md)。

| 边界 | 原型阶段即确定 | 后续可替换 |
| --- | --- | --- |
| 卡牌 | 规则提供牌的身份、颜色、数值或效果。客户端按这些信息选择外观，网络和存档不保存图片路径 | 默认绘制底色、数字和符号。资源包可覆盖牌面、牌背，缺少某张图时按牌回退 |
| 界面 | 布局计算显示区域、点击范围与选中偏移，绘制层使用相同区域。牌面与选中、禁用等反馈分开 | 图片分辨率、边框、背景与按钮材质。不要用 PNG 像素尺寸决定点击范围 |
| 桌椅 | 稳定方块标识、朝向、碰撞范围和入座位置。为桌布等可换部位使用模组自己的材质引用，可指向原版纹理 | 同占地、同座位布局的模型与材质。改变占地、碰撞或座位数量时另做逻辑适配 |

程序绘制不会自动响应图片替换。首版在客户端集中解析资源，先查询约定路径，有覆盖图则在原布局内绘制，否则使用默认绘制。资源重载时刷新缓存，不重建对局。阶段 5 的世界牌面和个人手牌共用外观映射，仍分别遵守公开与私有视图。阶段 4 记录实际路径、宽高比、可覆盖区域和缺图行为，供正式美术制作使用。

### 输入与联动

接口选择、可选依赖加载和快捷键作用范围遵循[兼容性指南](COMPATIBILITY.md#开发约定)。

- 卡牌和麻将沿用世界视角。个人 UI 基于当前可操作状态控制指针，处理优先级见 [玩法设计](GAME_DESIGN.md)。
- 棋盘的世界模型与俯视操作界面共享同一局面。客户端缩放、平移和选中状态只影响本地显示。服务端按棋子、格子和路径标识验证操作。
- FTB Teams 提供同队判定，集中放在服务端适配入口。清档可参照任一当前参与者，离线接替参照目标席位操作者。缺失依赖、未组队或查询失败时按[兼容性指南](COMPATIBILITY.md#开发约定)回退。整合包的原版颜色队不授予管理权，建筑保护独立处理。
- 完成前两款游戏后接入 AI 与 Touhou Little Maid。AI 只根据本席位视图和合法操作决策，与真人走同一校验路径。女仆是可选的实体联动，处理任务、寻座、绑定和恢复。未安装时仍应能使用普通电脑玩家。

## 7. 多版本与验证

先支持 Forge 1.20.1。未来增加 MC 版本时，建议采用独立兼容分支，同步纯 Java 规则与测试，分别适配注册、网络、渲染和存档。增加加载器时优先复用 common 和 engine。分支命名、构建插件与发布流水线尚未定案。

分别记录编译依赖、声明范围和实测版本。用同一 JAR 在不同 Forge 小版本验证客户端、独立服务端、双人对局、暂停恢复及战绩去重。47.2.x～47.4.x 是目标范围，不能由一次编译成功推定。版本记录见 [进度表](PROGRESS.md)。
