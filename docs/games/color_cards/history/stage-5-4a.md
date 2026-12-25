# 四色牌 5.4 · 界面验收（第 1～19 项）

[返回目录](../README.md)

## 阶段 5.4 记录

**六组 38/38 项已完成，自动验收和最终双端试玩通过。** 沿用 5.3 已验收的玩法和智能输入。[详细计划](../plans/stage-5-4.md#54-对局界面任务拆分)按依赖分组，验收结果已归档如下。

| 任务范围 | 交付内容 | 计划验证 |
| --- | --- | --- |
| 5.4.1～4 | 席位与计时数据 | 逻辑席顺序、时限、暂停和数据隔离 |
| 5.4.5～10 | 头像圆环与公共信息 | 双端核对方向、报单、闪电和计时 |
| 5.4.11～19 | 手牌布局与动画 | 小窗口、双排、跨页选牌和首次手感试玩 |
| 5.4.20～26 | 普通出牌与私人预览 | 重选防误摸、组合与双端隐私 |
| 5.4.27～32 | 特殊决策 | 选色、叠罚、闪电和反转奖励 |
| 5.4.33～38 | 操作反馈与综合验收 | 延迟、拒绝、同步、全量构建与最终试玩 |

### 5.4.1 整理圆环席位顺序 · 1/38

`RingSeats` 按服务器席位列表旋转到本人视角，不受行牌方向影响。`./scripts/gradle17 --offline :test --tests "*RingSeatsTest"` 3 项通过，使用真实会话投影覆盖相邻和对座、三人缺椅、四人换位、非连续席号、让座接替及旁观。未绘制界面。

### 5.4.2 核对公开计时数据 · 2/38

`RoundDecisions` 和 `ColorCardsRound` 用 `PublicTimer` 区分准备、无决策和计时窗口，仅公开独立窗口标识和原始时长。换令牌不重开计时。`./scripts/gradle17 --offline :engine:test --tests "*PublicTimerTest" --tests "*DecisionTimeoutTest"` 通过 14 项，覆盖同席奖励转选色、两类反制、宽限与暂停。网络投影留到下一项。

### 5.4.3 接通计时同步 · 3/38

`RoundViews`、`ColorCardsSnapshot` 和 `ColorCardsUpdate` 已同步窗口标识及总时长。协议 v10 双端拒绝 v9，不改存档及 `TabletopUpdate`。`./scripts/gradle17 --offline :test --tests "*ColorCards*Test" --tests "*PackageBoundaryTest"` 通过 32 项，含编解码、同秒换窗、跨秒去重、暂停重连、旁观隔离和协议版本判断。真实双端联机留到组末。

### 5.4.4 计算平滑进度 · 4/38

`ClientColorCards` 按接收时刻校准 `TurnProgress`，已有收起提示复用进度。`./scripts/gradle17 --offline :test --tests "*TurnProgressTest" --tests "*CardInputModeTest" --tests "*CardPressGuardTest" --tests "*RingSeatsTest"` 通过 22 项。可控时钟覆盖 30、15、10 秒插值、暂停冻结、断线缩时、同席换窗、收起再展开和零点不操作。圆环尚未绘制。

### 第一组回归与审查

- 首次干净构建发现 `FixedDeckRegressionTest` 的固定牌序对照局因随机窗口标识导致桌面不等。改为会话内独立递增的公开编号，保留原断言。仅开启决策时递增，准备期、换人及归位不占号。读档从头编号，存档和私人令牌均不变。
- `./scripts/gradle17 --offline :engine:test --tests "*FixedDeckRegressionTest" --tests "*PublicTimerTest" --tests "*DecisionTimeoutTest" :test --tests "*ColorCardsTimerSyncTest"` 复测 25 项通过，含审查时补充的非法编号与时长组合。
- 使用本机隔离副本执行 `caffeinate -d python3 .local/check5404/run.py`，调整编号前后各通过一次。真实独立服和两个简中客户端使用固定场景，验证本人席位、等待者公开计时、暂停恢复、13 次操作后结算清除进度和原桌重开。两端局号一致，三个进程正常退出。旁观权限为服务端编解码检查，未启动第三客户端。
- 最终 `./scripts/gradle17 --offline clean build --rerun-tasks` 通过 465 项（根工程 235，引擎 230，无失败或跳过）。已审查第一组代码、测试及文档，核对 JAR 含三项新功能类，未混入临时验证类。协议兼容性通过版本判定测试，未另起 v9 客户端。下一组从 5.4.5 开始绘制圆环，本组未安排用户试玩。

### 5.4.5 布局圆环 · 5/38

`RingLayout` 使用缩放后的 GUI 尺寸和参与席位计算头像位置，参与者固定在下方，旁观不加本人标记。`./scripts/gradle17 --offline :test --tests "*RingLayoutTest" --tests "*RingSeatsTest"` 通过 5 项，覆盖 2～4 席、缺椅、座序和 320×240～1920×1080 的逻辑窗口。实际绘制在后续任务接入。

### 5.4.6 绘制头像和在座状态 · 6/38

`PlayerPortrait` 复用原版皮肤及默认回退，`RingPortrait` 处理本人三角、暂离、离线及空席，不缓存旧操作者。`./scripts/gradle17 --offline :test --tests "*PlayerPortraitTest" --tests "*RingPortraitTest" --tests "*RingSeatsTest" --tests "*RoomPanelLayoutTest"` 实际命中前 3 个测试类，5 项通过。头像观感留待 5.4.10。

### 5.4.7 绘制余牌与状态标记 · 7/38

`RingBadge` 用余牌数控制金色内框和数字，提示事件只短暂提亮，闪电跟随当前持有席。`./scripts/gradle17 --offline :test --tests "*RingBadgeTest" --tests "*ColorCardsNetworkTest" --tests "*PublicTabletopStateTest"` 通过 14 项，覆盖补牌、三位数、闪电传递与移除。叠层观感待实机检查。

### 5.4.8 绘制方向和行动高亮 · 8/38

`RingMotion` 和 `RingTrack` 按 5.5 秒一圈绘制箭头，行动框 250 毫秒移至服务端目标。`./scripts/gradle17 --offline :test --tests "*RingMotionTest" --tests "*RingLayoutTest" --tests "*RingBadgeTest"` 通过 7 项，覆盖反转、跳过、连续推进、暂停与换局，尚未在游戏中观察。

### 5.4.9 接入无秒数计时并移除重复信息 · 9/38

`TurnRing` 接入对局和主动旁观，`RingTimer` 按实际剩余毫秒分级。`MatchPanel` 保留个人决策及暂停提示，移除旧顶栏、名单、倒计时秒数及重复等待文字。`./scripts/gradle17 --offline :test --tests "*Ring*Test" --tests "*TurnProgressTest" --tests "*CardInputModeTest" --tests "*ColorCardsUiLayoutTest" --tests "*ColorCardsNetworkTest"` 通过 33 项。联机与遮挡检查见 5.4.10。

### 5.4.10 圆环实机联查 · 10/38

`caffeinate -d python3 .local/check5410/run.py` 使用隔离副本、独立服与两个简中客户端，两轮输出 `CHECK5410 ALL OK`。首轮 A 失焦隐藏界面，并排固定图与管理区重叠。改为模拟 A 前台状态，三四席分别原位绘制，并将轨道改为批量提交、7 个错位箭头。复测同局 `8cf2e4ca` 两端读到相同的 18 秒快照和闪电威力 3，核对逆时针方向、本人在下、A 报单、B 持闪电、本人底部计时和对方外圈。另测 R 回正（帧率上限 30 和 120）、右键环顾、切窗、资源重载、收起和过期点击，暂停恢复后完成结算、重开，三进程正常退出。

本机临时截图位于 `.local/check5410/screenshots/`，`pair-a.png`、`pair-b.png` 为双端对照，`fixed-3.png`、`fixed-4.png` 为固定视图，包含三位数、离线、暂离和空席。`aim.png`、`after-reload.png` 记录回正和重载。三四席未使用多人实连，未做用户手感验收。

### 第二组回归与审查

- `./scripts/gradle17 --offline clean build --rerun-tasks` 通过 476 项（根工程 246，引擎 230，零失败、错误或跳过）。检查 JAR 中的头像与圆环类，未混入联机验证类、测试夹具和截图。
- 已检查本组代码、测试、文档及新增文件，确认公开信息、计时显示与操作授权分离，未调整玩法、网络协议或存档。下一组 5.4.11～19 开始处理手牌区域和动画。手牌仍沿用原布局，管理按钮留到 5.5 收纳。

### 5.4.11 划分底部可用区域 · 11/38

`HandArea` 统一手牌、操作行、悬停、页点、计时和预留选色盘的边界。`DecisionPointer` 按行数避开操作区域，矮窗口提示移到顶部。 `./scripts/gradle17 --offline :test --tests "*HandAreaTest" --tests "*DecisionPointerTest" --tests "*ColorCardsUiLayoutTest"` 通过 6 项。实机联查见 5.4.19。

### 5.4.12 单排居中与颜色分组 · 12/38

`HandRow` 按颜色留空、先缩组间距后叠牌，验证空手、单张、重复牌、居中及临界宽度。 `./scripts/gradle17 --offline :test --tests "*HandRowTest" --tests "*CardHandLayoutTest" --tests "*HandReorderTest"` 通过 13 项。实机联查见 5.4.19。

### 5.4.13 双排与容量计算 · 13/38

`HandPages` 计算当前页和双排位置，保留最小 18 单位横向点击宽度。六种窗口逐一覆盖 1～122 张，检查顺序、行列边界和实体唯一性。 `./scripts/gradle17 --offline :test --tests "*HandPagesTest" --tests "*HandRowTest" --tests "*HandAreaTest"` 通过 5 项。实机联查见 5.4.19。

### 5.4.14 接入翻页按钮与圆点 · 14/38

`CardHandLayout` 按页提供可见槽位，`HandPageControls` 使用两侧按钮和带选择标记的页点。窗口变动重算容量，牌局、席位切换重置页码。跨页选择、取消及末页回退通过，滚轮沿用吞掉输入。 `./scripts/gradle17 --offline :test --tests "*HandPagesTest" --tests "*CardHandLayoutTest" --tests "*HandReorderTest" --tests "*CardPressGuardTest"` 通过 21 项。实机联查见 5.4.19。

### 5.4.15 对齐动画与点击 · 15/38

`HandReorder` 按页重置轨迹，`HandArrival.Frame` 在最终坐标逆序判断命中，收牌抬升、透明遮挡、换排和翻页都经过测试。 `./scripts/gradle17 --offline :test --tests "*HandMotionHitTest" --tests "*HandReorderTest" --tests "*HandArrivalTest" --tests "*CardHandLayoutTest"` 通过 19 项。实机联查见 5.4.19。

### 5.4.16 接入新牌和离手反馈 · 16/38

`HandDeparture` 按整手 ID 排除换页和补牌挤出，仅对已移除的可见牌生成残影。`./scripts/gradle17 --offline :test --tests "*HandArrivalTest" --tests "*HandDepartureTest" --tests "*HandMotionHitTest" :engine:test --tests "*LightningResponseTest"` 通过 18 项（客户端 11，引擎 7），含多张插入、跨页减牌、重连及闪电罚摸后即时反制。

### 5.4.17 统一悬停与选中外观 · 17/38

`HandFace` 悬停上移放大约 15% 并置顶，选中保留金边，多选才显示左下角序号，跨页保留顺序。等待不压暗，禁用遮罩 35%，环顾关闭悬停。 `./scripts/gradle17 --offline :test --tests "*HandFaceTest" --tests "*HandReorderTest" --tests "*HandMotionHitTest" --tests "*CardInputModeTest" --tests "*CardInspectionTest"` 通过 20 项。实机联查见 5.4.19。

### 5.4.18 复用功能牌说明 · 18/38

`CardInspection` 在个人操作和左 Alt 查看时共用计时，点选收起、移出及翻页重置。核对中英文各 8 个非空说明键，按字体换行与边缘定位。 `./scripts/gradle17 --offline :test --tests "*CardInspectionTest" --tests "*HandFaceTest" --tests "*CardInputModeTest" --tests "*DecisionPointerTest"` 通过 17 项。实机联查见 5.4.19。

### 5.4.19 第一轮手感验收 · 19/38

- 本机运行 `caffeinate -d python3 .local/check5419/run.py`，使用独立副本、两个简中客户端和仅监听 `127.0.0.1:25566` 的测试服。三轮均输出 `CHECK5419 ALL OK`，每轮双端与测试服均正常退出。固定牌序实测含旁观包检查、等待环顾、操作指针、原版界面、超时、离座暂停与归位、叠罚、护盾、13 步结算及原桌重开。
- B 端另外注入本地 122 张测试手牌，未提交给服务器。427×240 GUI 下验证单排、跨页选牌顺序、已选页标记与滚轮，854×480 下验证双排、下排点击、翻页和减至 12 张时页码回退。固定悬停反转牌约 1.1 秒捕获说明，游戏字体按 156 单位将英文样例折为两行，中文为一行。截图保存在本机 `.local/check5419/screenshots/`，可看 `arrival.png`、`cross.png`、`inspect.png` 和 `clamp.png`。
- 截图复查发现叠牌截字和序号盖住牌值，改为重叠时简化程序牌面、序号放左下。随后修复邻牌文字穿透放大层和说明框遮挡按钮。分别运行 `./scripts/gradle17 --offline :test --tests "*HandFaceTest" --tests "*CardInspectionTest" --tests "*HandPagesTest" --tests "*HandMotionHitTest"` 通过 11 项，在同一命令追加 `--tests "*ColorCardsUiLayoutTest"` 通过 13 项。最终双端截图已复核。
- 用户双端试玩通过。简中 TableA、TableB 同时在线，用户反馈没有问题。两端正常退出，独立服执行 `stop` 后确认全部维度已保存，三个进程退出码均为 0。

### 第三组自动回归与审查

`./scripts/gradle17 --offline clean build --rerun-tasks` 通过 493 项（根工程 263，引擎 230，零失败、错误或跳过）。核对发布 JAR 包含手牌布局、分页、绘制与说明类，未混入临时联查代码、测试类或截图。审查第三组源码、测试与文档，覆盖新增文件，修正美术指南旧滚动描述。第三组未改玩法、协议或存档。

[后续 5.4.20～5.4.38](stage-5-4b.md)
