# Pekora Game Plat 工程架构

[返回目录](README.md)

基线设计于 2026-12-15。这里说明实现边界与数据流，产品决定见[讨论清单](../../DISCUSSIONS.md)，操作和权限见[玩法设计](gameplay.md)，已验收范围见[进度表](../../PROGRESS.md)。

## 1. 构建与依赖方向

每个 MC 版本与加载器组合发布一个含全部内置游戏的 JAR。[构建与加载版本](../compatibility/README.md#当前版本与升级)单独维护。

`engine/` 是独立 Java 子工程，单独编译和测试。根 Forge 工程一起编译 common 和 forge，`jar` 合入 engine 类，开发运行也把 engine 源码计入 `pekora_game_plat`。不预建其他加载器或游戏的空模块。

| 边界 | 负责 | 不应依赖 |
| --- | --- | --- |
| engine | 房间、逻辑席位、规则状态机、操作校验、超时、视图、快照与结果 | MC、Forge、网络连接、实体和界面类 |
| engine 内各游戏 | 自己的规则、状态、合法操作、超时动作、统计字段和 AI 策略 | 其他游戏的内部状态 |
| common 服务端 | 方块与物理座位、会话调度、世界读写、消息内容、身份与权限桥接 | 客户端渲染和输入类 |
| common 客户端 | 桌面渲染、个人界面、动画、输入和资源 | 完整服务端牌序、其他席位的私有数据 |
| forge | 注册、事件、网络收发、客户端初始化和可选联动入口 | 在通用入口直接加载客户端或缺失的第三方类 |

Forge 入口依赖 MC 适配层，适配层依赖纯 Java 引擎。引擎返回数据，不发包、不改方块、不播放动画。单人世界同样走服务端校验。用最终 JAR 在干净环境核验引擎类与资源，见[平台验收](verification.md)。

### 源码组织

入口 `dev.gameplat.forge.GamePlat` 只负责初始化和接入注册。注册按内容分组放在 `forge.registry`，例如桌椅的方块、对应物品与创造栏归入 `FurnitureRegistry`。注册类不处理摆放、座位、读档或绘制。随着功能落地，按上表的依赖边界和实际职责拆分，具体约定见 [工程文件组织](../../AGENTS.md#工程文件组织)。

参阅[专项重构的包规划](packages.md)和[四色牌的协议与存档](../games/color_cards/implementation.md)。

## 2. 注册与新增游戏

[BuiltInGames](../../engine/src/main/java/dev/gameplat/engine/registry/BuiltInGames.java) 是内置游戏定义的唯一清单。每款游戏有稳定的 `GameId` 和人数范围。显示名交给语言文件，存档不用翻译文本或枚举序号。各层用 [GameRegistry.bind](../../engine/src/main/java/dev/gameplat/engine/registry/GameRegistry.java) 将定义映射为按 ID 查询的只读表。重复 ID、漏项、多项和人数冲突在建表时拒绝。没有开放外部注册。

| 接入位置 | 选择方式 |
| --- | --- |
| [专属桌](../../src/main/java/dev/gameplat/forge/registry/FurnitureRegistry.java) | 当前每款游戏按声明顺序注册一张 `<游戏 ID>_table`，方块、物品、共用方块实体和创造栏使用同一列表。同桌选择多套规则的入口留到麻将阶段。 |
| [桌面与椅位](../../src/main/java/dev/gameplat/common/world/table/layout/TableLayouts.java) | 按游戏注册占地和椅位。引擎用 [ChairOrder](../../engine/src/main/java/dev/gameplat/engine/room/ChairOrder.java) 在物理椅号和顺时针位置间换算，人数范围仍由 GameDefinition 指定。 |
| [会话类型](../../src/main/java/dev/gameplat/common/world/table/SessionType.java) | 桌心决定会话工厂、快照读写和记账。读档器校验快照中的游戏 ID，不能借此切换桌型。未知或异常快照原样保留并阻止开局。原地重读和区块挂载都接回结果通知，每次会话只接一次。 |
| [界面接线](../../src/main/java/dev/gameplat/forge/client/CardScreens.java) | 每款玩法提供界面工厂、当前展示状态、等待 HUD、世界快捷键和榜单请求。客户端统一判断前台归属，玩法保留自己的选择、决策、操作发送和结算流程。 |
| [房间通知](../../src/main/java/dev/gameplat/common/world/room/GamePanels.java) | 四色牌开局显式展开，斗地主与德州由首份可操作视图展开。归位和局外管理分别走原通道。同步按会话类型取值，终局可继续展示，只有活跃会话接收操作。 |
| [渲染范围](../../src/main/java/dev/gameplat/common/world/table/TableRenderBounds.java) 与 [客户端注册](../../src/main/java/dev/gameplat/forge/client/TableRendererRegistration.java) | 公共层只算空间范围，客户端在每次资源重载时创建渲染器。先画共用电脑，再画对应桌面，未知 ID 不绘制游戏内容。 |

已有两款游戏按各自时机记账。四色牌终局时先记账再重建房间。斗地主末手定胜负即记账，读回终局展示中的快照时重新提交，账本按结算 ID 去重。存档版本与回退见[兼容性指南](../compatibility/README.md#四色牌存档与回退)。

新增游戏时依次补齐以下内容。

1. 指定占地、各椅位偏移和朝向、稳定椅号、参与人数与行动顺序。确定默认规则、固定时限、超时动作和获胜条件。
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

### 桌型与座位布局

[TableFootprint](../../src/main/java/dev/gameplat/common/world/table/layout/TableFootprint.java) 以桌心为原点，按正面朝向计算占地。净空检查、摆放、回滚和拆除共用同一范围。四色牌与斗地主沿用 3×3 方桌和原来的两轴偏移编码，桌心在 (1,1)。[占位格](../../src/main/java/dev/gameplat/common/world/table/TableCell.java)按 `long_table` 区分桌型，旧档缺省为 false。德州长桌朝南北占 5×3，朝东西占 3×5，中心分别为 (2,1) 和 (1,2)。各格从所属桌型的碰撞切片，长轴两端正中的占位块还绘制桌端。

[TableLayout](../../src/main/java/dev/gameplat/common/world/table/layout/TableLayout.java) 从正面朝北时的椅位偏移、面向和斜向标记生成四个朝向。椅号与坐标分别定义。放椅时按位置和视线选桌，此后 [TableSeats](../../src/main/java/dev/gameplat/common/world/table/TableSeats.java) 按现有朝向反查归属。缺椅保留空号，拆桌后独立椅保持原朝向。

| 游戏 | 顺时针物理椅号 | 参与人数与行动 | 准备房间 |
| --- | --- | --- | --- |
| [四色牌](../games/color_cards/interaction.md#桌椅布局) | 0、4、1、5、2、6、3、7 | 2～8 人，按当前方向跳过空位 | 从正面起顺时针列出在座成员 |
| [斗地主](../games/doudizhu/interaction.md#8-e1-桌面与跟牌目标) | 0、1、2、3 | 固定 3 人，逆时针跳过空位 | 从房主起逆时针显示三行，无房主从正面起排 |

房间同步、补位和女仆留座分别核对物理椅号和人数上限。第四把斗地主椅子可以入选，满三人后停止补位。行动顺序由规则按实际参局成员生成，不依赖面板排序。

物理椅子、逻辑席位、庄家等规则角色、操作者是四个概念。轮庄只改角色。四色牌和斗地主的真人替补只换操作者并更新授权。重连按当前绑定找席位。同步时重新核对实际乘坐关系，避免把存档里的旧在线状态当成当前授权。

**新游戏的接入边界**　按[席位与旁观决定](gameplay.md#新游戏的席位与旁观)，从德州扑克起不接入局中让座、玩家接替和主动旁观。服务端拒绝相应请求，不因同队、管理权限或旧客户端请求而改绑或发送私人视图。清空与本人归位独立校验。保留附近公开桌面的同步范围。德州[第七组](../games/texas_holdem/plan.md#第七组-电脑与女仆)复用房主补齐、女仆入座和断线计时。现有两款游戏的协议、存档和授权行为保持原状。

## 4. 一次操作如何完成

两款游戏共用 [CardTiming](../../engine/src/main/java/dev/gameplat/engine/CardTiming.java)。[私牌决定的自动操作](gameplay.md#自动操作与公开展示)只给本席一个合法动作，沿用正常提交与校验。按局、席和决策防止过期、重复与同刻超时双执行。斗地主自动过牌对外映射为普通跟牌，四色牌公开原窗口时长与进度。发包、显示和音效均不得提前标明无解。

### 电脑席位如何行动

[SeatControls](../../engine/src/main/java/dev/gameplat/engine/control/SeatControls.java) 按桌和局管理逻辑席号。每席沿用原参赛者绑定，另用 [SeatControl](../../engine/src/main/java/dev/gameplat/engine/control/SeatControl.java) 描述真人或电脑操作来源及可选的实体 UUID。未分配电脑时使用原真人权限。分配后，真人的操作、私牌、让座和恢复权限随之失效。退出、接替、拆桌、卸载或重载时，失效的决定不能提交。终局释放策略，保留最终操作来源供结算展示核对。

[SeatSession.serverTick](../../src/main/java/dev/gameplat/common/game/SeatSession.java) 先推进原规则，再按有效决策的已用时间判断是否轮到电脑。等待期间不复制私牌。到点时，[四色牌](../../src/main/java/dev/gameplat/common/game/colorcards/session/ColorCardsControlPort.java)和[斗地主](../../src/main/java/dev/gameplat/common/game/doudizhu/session/DoudizhuControlPort.java)各自生成只读输入。策略能看到本席手牌、合法操作和公开信息，拿不到时钟、随机状态、提交令牌或其他席位手牌。策略仅返回动作和参数。会话检查当前绑定、决策编号和时限，再由原规则检查动作并结算。

四色牌在会话中保留最近 32 次非空公开动作，读档后从空历史继续。斗地主沿用公开叫抢、已揭晓的底牌与加倍、已打出的牌和本轮各席最近动作。存档沿用原决策时钟，不写入策略函数、测试分配或待提交意图。普通电脑身份按[开局阵容](#普通电脑的开局与恢复)保存，真人断线另存[托管进度](#真人掉线与归座)。

### 普通难度的本地策略

会话按席位创建策略实例。每席的策略随机种子独立于发牌、汽水、转盘和其他席位。普通电脑、女仆与接替离场女仆的电脑使用 `REGULAR`。真人代打使用 `DISCONNECTED_PLAYER`。触发和撤销由会话处理，策略只决定如何选牌。

- [四色牌](../../engine/src/main/java/dev/gameplat/engine/games/colorcards/ai/ColorCardsStrategy.java)从允许的首牌扩展同点和同色顺子，依次判断能否收尾、拦截和减少余牌手数。识别双人反转的额外单牌，按当前可用的反制选项处理旧盾和普通罚摸。无解等待、转盘与自动汽水交给原时钟。代打共用这套策略。
- [斗地主](../../engine/src/main/java/dev/gameplat/engine/games/doudizhu/ai/DoudizhuStrategy.java)用己方手牌估计手数、抢回牌权的能力及小散牌。叫抢考虑已公开的倍数，亮底后按阵营判断加倍。代打只放弃尚未提交的叫抢与主动加倍。领出和跟牌按点数生成候选，沿用 `PlayRules` 认牌。结合行动顺序、余牌数、明底和已打出的牌估计对方是否能接完。两名农民各自判断，不共享手牌。
- 这些估计用于比较合法选择，不保证最优。提交仍走原规则。固定牌例与跨层整局验证见[第二组记录](verification.md#阶段-9-第二组)。

### 普通电脑的开局与恢复

[房间协议](../compatibility/README.md#当前版本与升级)从 v9 起支持八个物理椅位，保留 v8 的女仆标识和 v7 的[开局掩码](#真人请求与同步)。[MatchLineup](../../src/main/java/dev/gameplat/common/world/table/MatchLineup.java) 只给本局加临时成员，不改准备房间。电脑使用空闲逻辑席号，外观不放回抽取。外观、策略和牌局随机互相独立。

[ComputerRoster](../../engine/src/main/java/dev/gameplat/engine/control/ComputerRoster.java) 按逻辑席保存普通电脑外观或女仆实体 UUID。方块实体 `MatchSnapshot` 的 [`FormatVersion`](../compatibility/README.md#四色牌存档与回退) 按写入时的陪玩类型确定。牌组版本、全真人写档格式及旧局读法不变。[ComputerNbt](../../src/main/java/dev/gameplat/common/game/ComputerNbt.java) 核对电脑数量、席号、参赛 UUID、外观和至少一个真人名额，异常时保留原档。还原控制器后仍等真人归座。电脑缺椅视作暂离，所有真人离座时暂停。结算按冻结的开局阵容过滤战绩，混合局不写主账本或待补队列。

[TableComputers](../../src/main/java/dev/gameplat/common/world/table/TableComputers.java) 按实椅投影显示中的电脑。区块初始同步与后续更新只发送 `ComputerChairs` 中的椅位和外观，回房发空映射。两款游戏的头像和结算沿用公开姓名字段传递 `CPU` 加生物标识，客户端在局内保留前缀，结算时仅显示本地化物种名。权限、私牌和战绩均不依赖显示名。渲染见[普通电脑外观](assets.md#普通电脑外观)。

### 女仆任务与乘坐

[扩展入口](../../src/main/java/dev/gameplat/forge/compat/maid/TabletopExtension.java) 由车万女仆扫描加载，注册 `tabletop` 工作，沿用其服务端的主人校验。默认开发运行和发布包不携带女仆模组。[MaidWork](../../src/main/java/dev/gameplat/common/world/maid/MaidWork.java) 仅依赖原版生物类型，未注册时不识别任何生物。寻座每 8 刻重新检查一次，按[同维度 8 格规则](gameplay.md#车万女仆入座)筛选已加载桌心，走到椅背或侧面才尝试乘坐。到达时复核房间、实椅与真人留座上限。[座位渲染注册](../../src/main/java/dev/gameplat/forge/client/SeatRendererRegistration.java)仅在客户端检测到车万女仆后启用[头像绘制](assets.md#女仆身份标识)，复用房间成员 UUID 查找当前实体，无需同步皮肤。

[TabletopFollow](../../src/main/java/dev/gameplat/forge/compat/maid/TabletopFollow.java) 在车万女仆构建陪玩工作时通过 Forge 的行为列表包装原有跟随和载具行为。寻座、等座或已经乘坐时阻止它们把女仆带到远处主人身边，保留寻座时的溺水自救。没有桌子目标时继续使用原跟随逻辑。换工作时由车万女仆重建行为列表，不改主人的跟随距离设置。

[乘坐位置](../../src/main/java/dev/gameplat/common/world/seat/SeatEntity.java)按乘客类型区分。玩家沿用临时 `seat` 和原有高度。女仆使用可保存的 `maid_seat`，把原桌位置和 UUID 随载具及乘客保存，避免原版只保存根载具时丢失女仆。重载后校验原桌、椅位、任务及对局中的女仆 UUID。只恢复符合条件的乘坐，不持久化准备房间。载具或乘客区块卸载均不算确认离场。起身或更换工作时释放临时坐姿，保留原待命指令。

服务器再次核对实际在座、原椅和管理序号后才接受提前替补，执行顺序见[陪玩离场与恢复](gameplay.md#陪玩离场与恢复)。替补时保留逻辑席和本局参赛标识，移除实体绑定，切换同级策略并撤销旧意图。迟到的原女仆不能重新占席。

### 真人掉线与归座

[DisconnectTracker](../../src/main/java/dev/gameplat/common/game/DisconnectTracker.java) 按当前真人的 UUID 和逻辑席分别累计掉线时间。四色牌复用规则取样的时刻，斗地主使用已推进的 `lastTick`。先处理到期，再对已满 5 秒的有效席位分配代打。暂停、保存与读档都沿用规则时钟，避免两次取样跨过同一截止点。缺椅时保留绑定，提醒补椅，阻止电脑行动，正常超时仍生效。

托管席保留真实的 `OFFLINE` 或 `AWAY` 状态，不能算作在座真人。上线中断未满 5 秒的等待，已托管则须实际归座。正式接替仍在挂载后重新校验离线与同队条件。原玩家归座或换人时撤销策略并更新管理编号。斗地主胜负已定时只恢复归座权限，不重开出牌窗口。

[DisconnectNbt](../../src/main/java/dev/gameplat/common/game/DisconnectNbt.java) 在 `MatchSnapshot` 中按需写入 `Disconnects`，仅含席位、当前绑定的真人 UUID、累计毫秒和是否已接管。旧档无此字段时按原规则暂停恢复。拒绝越界、重复、错绑或伪装成真人的普通电脑条目，保留坏档原文。读档时重新创建策略，原局的手牌和已经生效的选择不变。

### 真人请求与同步

服务端按需创建[准备房间](../../src/main/java/dev/gameplat/common/world/table/TableBlockEntity.java)，不将准备状态写入桌子存档。当前 [GameRoom](../../engine/src/main/java/dev/gameplat/engine/room/GameRoom.java) 支持[仅女仆在座的房间](gameplay.md#为首位真人留座)，按首位真人确定房主，允许房间已有成员但房主为空。只有通过真人房主的开局校验后才创建新对局。

准备房间通过 `ReadyRequest` 和 `StartRequest` 上行、`RoomUpdate` 下行。服务端每刻结束时只检查玩家当前乘坐或主动查看的桌子。新入座或跨桌在取得席位和挂载成功后请求 OPEN，同桌换座不发送新的开合指令。入座者按乘坐实体确定桌子，局外人右键只读查房，离桌心 8 格起停止同步。视图变化或明确要求打开、收起面板时发送更新，空更新清除旧视图。客户端退出时清空缓存。

`RoomView` 包含维度、桌心位置、桌实例 ID、游戏标识、人数上限、椅位分布和成员的公开身份、椅位、房主及准备状态。每个接收者只得到自己的操作提示和对应操作序号。只读查房者与等待中的房主均为 NONE。客户端按钮状态不作为服务端授权依据。

[四色牌 GF1](../games/color_cards/plans/game-feel.md#gf1-移除主动旁观)已分开查房、按距离同步的世界桌面、参赛者牌局和局外管理。开局即结束只读查房。局外管理请求只返回获授权的席位与操作所需信息，不产生局中旁观订阅。提交时按本人、维度、桌实例、局号、距离、管理版本和最新权限复核。离开、撤权或切换目标后旧确认失效。当前实现见[四色牌数据同步](../games/color_cards/implementation.md)。

`ReadyRequest` 只传桌实例 ID、本人准备操作序号及目标状态。服务端按连接和实际乘坐重新检查成员身份、桌椅归属与合法操作。新座位随机起号，换座或成功操作后递增，不因他人准备而改变。准备成功的普通成员收到收起指令，取消准备不强制开关面板；房主面板不受他人操作影响。

准备面板用 [RoomPanelFrame](../../src/main/java/dev/gameplat/common/client/room/RoomPanelFrame.java) 保存最近绘制的房间快照、布局和滑入位移。悬停与点击先扣除 GUI 位移，再按面板倍率换算。面板尚未绘制、已收起、重新初始化或收到不同快照但尚未重绘时，不提交旧位置上的操作。

`StartRequest` 带桌实例 ID、所见开局序号与补位椅位掩码。只有「补齐并开局」带非零掩码，零值只用实际在座成员。服务端逐位复核实椅、占用、乘坐、房主、人数与准备情况。序号全房共用，重建时随机起号，进出、换座、准备变化或重置使旧号失效。每号只接受一次。

正式对局的请求流程如下。

1. 客户端发送桌位置、桌实例与对局标识、决策标识、操作及参数。连接决定玩家身份。客户端不得指定自己摸到了什么牌或应得多少分。
2. 服务端在游戏线程检查所在维度、目标桌、交互条件、当前绑定、阶段、时限及参数范围。清档和替补等管理操作另走相应权限检查。
3. 引擎从当前状态重新计算该席位的合法操作。拒绝重复、过期、越权或非法请求，按需重发最新视图。重开或同址重放桌子后，上一局的请求必须失效。
4. 应用操作，推进阶段，标记持久数据变更。客户端只消费结果和动画事件。丢失动画、界面关闭或帧率下降都不能阻止对局推进。
5. 按接收者生成新视图。附近玩家得到公开牌面、牌背数量等信息。操作者额外获得自己的手牌、可选动作和时限。替补生效时撤销旧权限并清理旧客户端的私人界面。

**同时响应的关键点**是把画面更新序号与决策窗口分开。例如 B、C 同时有响应权，B 提交后画面更新，C 对同一窗口的首次有效响应仍可提交。每席位只接受一次有效决定。由规则处理优先级、并列与超时，不能用网络到达顺序决定胜负。

发给客户端的方块更新、菜单、调试信息和动画事件都应检查私密字段。严禁把完整存档复用为公开同步包。客户端重新进入时先取当前视图，无需重放操作历史。

### 德州联机边界

[HoldemSync](../../src/main/java/dev/gameplat/common/game/texasholdem/sync/HoldemSync.java) 从实际乘坐、原椅和本人绑定生成私人视图。每次决定换用独立凭据，换席状态、暂停、恢复与读档都会使旧凭据失效。只有行动席能提交本轮目标额。附近玩家只收公开字段，已弃牌者仍按参赛者接收摊牌。局外管理检查距离和当前授权，清空另需绑定本连接、场次和管理版本的一次性确认，200 游戏刻后过期。

[HandPresentation](../../src/main/java/dev/gameplat/common/game/texasholdem/session/HandPresentation.java) 根据前后公开投入和锁定的退款计算动画。德州通道从 v2 起在有状态变更时附上阶段已过和时钟剩余的毫秒数，去重仍按状态和整秒。开手与换轮由服务端放行后再开始 45 秒。旧桌档的进行中决定沿用原剩余时间，不补时。下一次决定使用新时限。普通推注不阻塞操作。全下补牌每次只推进一轮。[HoldemFrame](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemFrame.java) 从最近采样插值，暂停时冻结，归位不补播历史。公开和私人通道使用同一套时间基准，只有本人视图能提供摊牌和分池明细。发牌、收池换轮和全下补牌时，桌档的可选 `Presentation` 保存公开筹码移动、已翻牌数及已过毫秒。旧档无此字段时保持原静态牌面。

[HoldemControlPort](../../src/main/java/dev/gameplat/common/game/texasholdem/session/HoldemControlPort.java) 在决定到达 3 秒目标时按本席取可见牌和合法操作。电脑和女仆使用各自随机源，连续离线 5 秒的真人仅过牌或弃牌，归座由原绑定收回控制权。两类动作和真人共用规则校验。从 v3 起公开包给出席位标记，女仆头像的实体标识仅随在座者个人包发送。提前恢复需要替补时另发确认凭据，与清空分开。

[HoldemNbt](../../src/main/java/dev/gameplat/common/game/texasholdem/persistence/HoldemNbt.java) 只在服务端保存本手牌序、席位、筹码、上次行动、加注幅度、展示阶段与剩余时间。读回从退款前投入重建决定或分池，先暂停，逐人确认原椅后恢复。末手结果通知与展示结束回房分开。`ResultNotified` 只表示发过通知。重载终局重新核账，未结束的桌档在挂入世界时查主账和待补，有同号结算或无法核实时保留原档并拦截。

[HoldemAccounting](../../src/main/java/dev/gameplat/common/game/texasholdem/stats/HoldemAccounting.java) 在末手分池后按全真人开局的原绑定提交各席净收益。主世界 `data/pekora_game_plat_texas_holdem_stats.dat` 只存每场 ID 与各玩家净额、累计额、场数和名称。写入失败另存同目录 `pekora_game_plat_texas_holdem_stats_pending.dat`，启动补记后确认主账落盘再移除待补。德州通道 v4 新增查榜请求和回包，只给前十行和请求者本人的汇总。

德州通道 **v6** 需要两端同步升级。公开与私人快照均携带本手最近四条公开动作。服务端按已生效的决定记录来源、动作、目标或再付金额及实际扣款。系统行在退款开始或该批最后一张翻到正面时写入。可选存档字段 `RecentActions` 只随当前手保存，缺失时不重构过去的行动。非展示期读回保留文字，不重播旧通知。下注请求另带序号，拒绝时只向发起连接返回该序号及按当前权限重新投影的视图。序号只关联反馈，服务端仍校验身份、决定凭据和合法金额。

德州通道 v5 起个人包增加阅读时长、在座真人总数、准备人数及本人准备位。准备凭据只在阅读期发给未准备的在座真人，其他人准备不使它失效。服务端先处理超时，再检查当前绑定与凭据，换把后旧请求失效。公开桌面及局外管理不含准备状态或结算倒计时。

`RESULT` 桌档用 `ReadySeats` 记录席号。加载后只统计重新入座的真人，保留原计时。无此字段的旧普通局沿用剩余时间直接阅读，旧末把按已展示时间折算入新流程。带有 `ReadySeats` 的结果用 `FoldRefundMs` 区分弃牌退款节奏。缺失时按旧版 2 秒读取，保留飞行进度，将落稳后的等待折算到收池起点。收池、发放和阅读期余时不变。新档写入 1,200 毫秒。两端从公开弃牌状态判断是否只剩一席，无需传输额外字段。核账和回房仍分开处理。

### 斗地主联机边界

[第四组接入](../games/doudizhu/stage8.md#第四组-三人联机可玩)复用准备房间和真实乘坐校验。`SeatSession` 统一在线状态、归位和时钟入口，`TableMatchStorage` 位于 `common.world.table`，按桌型读写一份快照。斗地主沿用逻辑席，存档恢复和接替更新操作窗口。加倍三席共享窗口，单席提交只锁定本人。

各通道分别做[协议匹配](../compatibility/README.md#当前版本与升级)。服务端按连接分发，管理与替补另验权限。独立服不加载界面或渲染类。

- **计时**　桌面剩余秒数向上取整。仅本席可操作时，[DoudizhuUpdate](../../src/main/java/dev/gameplat/common/game/doudizhu/network/DoudizhuUpdate.java) 附当前秒内已过的毫秒数（0～999）。重连、恢复和他人加倍后继续剩余进度，毫秒变化本身不触发发包。
- **身份**　两款游戏公开女仆标识与提前恢复确认状态。仅参赛者个人包按席位附可选女仆实体 UUID，区分同名头像。公开桌面、局外管理和替补确认不带这份映射。公开席位仅托管时追加原玩家 UUID，实际在座状态独立。四色牌以 `MANAGED` 标记托管。
- **结果**　阶段 8 第五组起，个人包只在结束后给参与者发送可选结算明细，含叫抢倍数、王炸、春天类型与三席净变化。第六组起，公开桌面增加新发牌标识与春天类型，客户端对比相邻快照播放一次动画与声音。净积分榜只回前十和本人排名，不发玩家 UUID。

## 5. 存档与一致性

`TableMatchStorage` 在桌子方块实体保存一份未结束对局，MC 层负责 NBT 转换。存档格式按游戏、牌组与席位绑定选择，见[版本、旧局与回退](../compatibility/README.md#四色牌存档与回退)。

- **保存**　保留局号、规则版本、绑定、阶段、牌堆顺序或后续随机状态、分数、待处理响应及剩余时间。保存已发生的随机结果，恢复不重抽、不重发牌。
- **恢复**　校验版本与合法性。解析失败保留原数据并阻止覆盖。重载先暂停，按[实际归位](gameplay.md#4-离开让座与恢复)重建绑定，暂停和停服时间不计入倒计时。
- **清空与拆除**　清空需二次确认和权限复核。拆桌删除该桌对局，掉落物不携带进度。区块卸载不等于拆桌。已结算战绩独立保存在世界数据中。
- **正式结算**　[四色牌](../../engine/src/main/java/dev/gameplat/engine/games/colorcards/view/Settlement.java)、[斗地主](../../src/main/java/dev/gameplat/common/game/doudizhu/stats/DoudizhuAccounting.java)和[德州](../../src/main/java/dev/gameplat/common/game/texasholdem/stats/HoldemAccounting.java)均以 `roundId` 作为结算 ID，按[资格与归属](gameplay.md#5-积分与战绩)冻结结果。[MatchLedger](../../engine/src/main/java/dev/gameplat/engine/stats/MatchLedger.java)按游戏隔离，同号同结果去重，同号异结果报冲突。补记仍用原 ID。重复加载与写入中断分开验证，恢复以最近成功保存的数据为限。

## 6. 客户端与外部联动

### 动画时序与事件

- 渲染帧开始时由 `CardWorldInput` 固定 [EffectFrame](../../src/main/java/dev/gameplat/common/client/effect/EffectFrame.java) 的时间，帧尾释放。桌面、手牌和头像按同一帧取样。声音在客户端 tick 读取实时时间。服务端继续决定发牌阶段、操作窗口及倒计时。
- [公共动画](../../src/main/java/dev/gameplat/common/client/animation/)只处理整数毫秒的起飞与落地边界、一次性发牌事件、归一化飞行曲线和报单事件。画面可重复取样，声音按桌、局和事件推进，跨过多个拍点只尝试最新且未过期的一次。换局、缺包或阶段中断后不追补。
- 四色牌按实座从先手逐张发，个人手牌临近落点淡入。斗地主按四批到手。两款头像按已落地数绘制，开局第一张不触发报单。报单使用公开席位、椅号与现有操作者信息，换人清理旧提示。各游戏自行解释公开事件、动作起点、落点、音色与特效，联机协议不增加私人数据。复查见[发牌固定场景](development.md#两款游戏固定场景)。

### 从临时素材过渡到正式主题

阶段 1～4 先用原版纹理、基础模型和程序绘制，阶段 5 接入立体表现，阶段 6 制作原创资源。制作尺寸、路径、替换与回退见[美术资源指南](assets.md)。

- 网络与存档只标牌的身份和属性。桌面与手牌共享外观映射，仍分公开与私有视图。客户端优先读取覆盖图，缺图按牌回退。重载刷新缓存，不重建对局。
- 界面按布局计算显示、点击和选中偏移，牌面与选中、禁用反馈分开。替换贴图分辨率、边框、背景和按钮不改变命中范围。
- 桌椅保留方块标识、朝向、占地、碰撞和座位。可换部位用自己的材质引用，可指向原版。改变占地、碰撞或座位需另作逻辑适配。

### 输入与联动

接口选择、可选依赖加载和快捷键作用范围遵循[兼容性指南](../compatibility/README.md#开发约定)。玩家行为见[跨游戏交互规范](gameplay.md#跨游戏交互规范)。

- [TablePresentation](../../src/main/java/dev/gameplat/common/client/input/TablePresentation.java) 统一选择展示层。其他前台界面、遮罩和失焦优先。本人有效对局优先于准备面板，等待或主动收起时只绘制该游戏的 HUD。两个私人视图意外重叠时不向任一游戏分发快捷键。只有当前已展开的计时操作界面可隐藏原版快捷栏。
- [ClientTableSeat](../../src/main/java/dev/gameplat/common/client/input/ClientTableSeat.java) 按维度、乘坐实体、椅子归属、桌心与游戏核实在座状态。局外管理另查步行状态和距离。授权仍由服务端决定。
- [TableScreen](../../src/main/java/dev/gameplat/common/client/input/TableScreen.java) 统一处理房间、局内操作和局外管理的按下与释放。普通按钮按下时登记目标，左键松开时先清除登记，再由界面按最近一次绘制的命中范围、当前权限和决定校验原目标。连续手势保留独立处理。接管和恢复时采样已按住的物理按键，恢复后 150 毫秒内屏蔽激活点击。失焦清除旧命中区域并结束环顾。返回世界时过滤 250 毫秒内的第二次左击。两款游戏按 [EscapeAction](../../src/main/java/dev/gameplat/common/client/input/EscapeAction.java) 选择退回层级，各自处理确认、拖选和结算。
- [ClientLeaderboard](../../src/main/java/dev/gameplat/common/client/ClientLeaderboard.java) 按游戏和请求序号收取数据。房间内的榜单跟随维度、桌心、桌实例与玩法，成员变动不重新请求。关闭或换桌即撤销旧请求，返回按钮使用最近实际绘制的布局。

- 卡牌和麻将沿用世界视角。个人 UI 基于当前可操作状态控制指针，处理优先级见 [玩法设计](gameplay.md)。
- 棋盘类计划让世界模型和俯视界面共享局面。缩放、平移和选中只影响本地，服务端按棋子、格子和路径标识校验。
- FTB Teams 提供同队判定，集中放在服务端适配入口。清档可参照任一当前参与者，离线接替参照目标席位操作者。缺失依赖、未组队或查询失败时按[兼容性指南](../compatibility/README.md#开发约定)回退。整合包的原版颜色队不授予管理权，建筑保护独立处理。
- [电脑控制与计时](#电脑席位如何行动)和[普通难度策略](#普通难度的本地策略)不要求安装[Touhou Little Maid 联动](#女仆任务与乘坐)。[临时代打](gameplay.md#陪玩离场与恢复)只换决策来源，女仆正式离场换为电脑时更新绑定。归座、换人、暂停或过期后取消旧动作，不能重复执行。

## 7. 多版本与验证

先支持 Forge 1.20.1。未来增加 MC 版本时，建议采用独立兼容分支，同步纯 Java 规则与测试，分别适配注册、网络、渲染和存档。增加加载器时优先复用 common 和 engine。分支命名、构建插件与发布流水线尚未定案。

分别记录编译依赖、声明范围和[实测版本](../compatibility/README.md#当前版本与升级)。用同一 JAR 跨 Forge 小版本验证客户端、独立服、双人对局、暂停恢复与战绩去重。验收范围见[进度表](../../PROGRESS.md)。
