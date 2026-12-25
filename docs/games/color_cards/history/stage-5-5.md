# 四色牌 5.5 · 管理与结算验收

[返回目录](../README.md)

## 阶段 5.5 记录

**已拆分 5 组 25 项，开发进度 25/25。** 基线 `18d2d35`。分组计划见[详细计划](../plans/stage-5-5.md#55-界面状态与管理任务拆分)和[交接看板](../../../../TASKS.md#当前步骤与交接)。5.4 的 525 项通过记录仅作基线。

| 组 | 任务范围 | 交付内容 | 计划验证 |
| --- | --- | --- | --- |
| 1 | 5.5.1～5 | 等待与收起提醒 | 等待缩放、临时查看、收起与前台焦点 |
| 2 | 5.5.6～11 | 暂停恢复与齿轮管理 | 归位计时、权限与确认联查 |
| 3 | 5.5.12～16 | 旁观与接替 | 路过、主动旁观、退出及实际收包隔离 |
| 4 | 5.5.17～20 | 结算与原桌重开 | 胜负平局、各自关闭及下一局清理 |
| 5 | 5.5.21～25 | 阶段 5 综合验收 | 联机、异常恢复、构建与最终试玩 |

第二组末完成自动联查，第三组完成三端收包核对，第四组完成结算与原桌重开三端联查。第五组完成阶段 5 综合回归与最终双端试玩。自动结果与玩家反馈分别记录，阶段 5 已通过验收。

### 5.5.1 核对界面状态与输入优先级 · 1/25

`CardInputMode` 与 `ColorCardsScreen` 分开判断指针和出牌权。本人决策可操作，等待与旁观默认环顾，暂停恢复、管理及结算的指针不授权出牌；主动收起或被前台遮挡时归还输入。恢复时以最新局和席位为准。`./scripts/gradle17 --offline :test --tests "*CardInputModeTest" --tests "*CardPressGuardTest"` 通过 18 项，失焦和换座的实机联查另计。

### 5.5.2 实现等待手牌缩放 · 2/25

`HandTransform` 仅改变手牌区域的显示坐标，等待时以底边中点为锚缩至 80%，隐藏操作区并保留圆环。`./scripts/gradle17 --offline :test --tests "*HandTransformTest" --tests "*HandPagesTest" --tests "*CardHandLayoutTest"` 通过 9 项，覆盖 6 种尺寸、单双排和跨页。动画和实机待后续核对。

### 5.5.3 处理左 Alt 展开与轮到本人 · 3/25

`HandTransform.Motion` 用 200 毫秒展开或收回，改向从当前比例继续。`HandPanel` 保留已绘制的牌位，手牌和翻页命中逆算局部坐标，操作按钮不缩放。`./scripts/gradle17 --offline :test --tests "*HandTransformTest" --tests "*HandMotionHitTest" --tests "*HandReorderTest" --tests "*HandArrivalTest" --tests "*CardInputModeTest" --tests "*HandPagesTest" --tests "*CardPressGuardTest"` 通过 38 项，实际窗口联查待 5.5.5。

### 5.5.4 调整收起后的行动提醒 · 4/25

`CollapsedHint` 改在快捷栏上方居中，不显示秒数。核对焦点、乘坐椅的归属、最新席位与限时决策。`./scripts/gradle17 --offline :test --tests "*CollapsedHintTest" --tests "*CardInputModeTest" --tests "*TurnProgressTest"` 通过 14 项，覆盖普通、选色、反制、奖励、过期、离座和多种窗口尺寸。实际渲染待双端联查。

### 5.5.5 联查收起、重开与前台焦点 · 5/25

`caffeinate -d python3 .local/check5505/run.py` 在隔离副本用固定牌序、测试时钟和简中双端联查，输出 `CHECK5505 ALL OK`。TableA 等待时手牌 80%，按左 Alt 展开，不能预选，松键恢复 80%。TableB 背包、聊天后恢复界面，模拟失焦释放指针，Esc 收起，调用原版暂停菜单后保持收起，右键原桌重新打开。核对本机 `hint.png` 和 `hint2.png`，427×240、854×480 GUI 下提醒及进度条均避开快捷栏。驱动模拟窗口激活和菜单调用，未做人手按键或整合包验证。两客户端与独立服均正常退出并保存全部维度。

### 5.5 第一组回归与审查

2026-12-21 复核本组输入权限、缩放与命中坐标、提醒可见条件，以及新增测试和文档。执行 `./scripts/gradle17 --offline :clean :engine:clean build --rerun-tasks`，根工程 301 项、引擎 230 项，共 531 项通过，无失败、错误或跳过。发布包含 HandTransform 和 CollapsedHint，无临时驱动或测试类，中英文各 136 个语言键。未修改服务端规则、网络协议和存档。接替、跨维度与多桌联机情形留到第三组，玩家完整试玩留到第五组末。

### 5.5.6 完善暂停圆环和归位信息 · 6/25

圆环中央新增归位人数，以本局逻辑席为分母，沿用头像状态、暂停符号、冻结的箭头与进度条。`./scripts/gradle17 --offline :test --tests "*RingSeatsTest" --tests "*RingLayoutTest" --tests "*RingMotionTest" --tests "*RingPortraitTest" --tests "*TurnProgressTest" --tests "*CardInputModeTest"` 通过 23 项，覆盖 2～4 席及非连续椅位。实机待 5.5.11。

### 5.5.7 联接自动恢复与提前恢复 · 7/25

提前恢复保持单击，按服务端 canResume 显示。为避免同局第二次暂停接受第一次的旧请求，协议 v12 在管理权限和请求中加入状态编号，存档不变。`./scripts/gradle17 --offline :test --tests "*ColorCardsUiLayoutTest" --tests "*ColorCardsTimerSyncTest" --tests "*ColorCardsNetworkTest" --tests "*ColorCardsSessionTest" --tests "*MatchPermissionsTest" --tests "*ColorCardsProtocolTest"` 通过 24 项，包含替补到齐、剩余时间和缺席超时，实机待联查。

### 5.5.8 将管理操作收进齿轮 · 8/25

仅在可管理且有指针时显示齿轮，接替列表区分目标，长名称缩略显示并在确认框换行。`./scripts/gradle17 --offline :test --tests "*ManagePanelTest" --tests "*ColorCardsUiLayoutTest" --tests "*HandAreaTest" --tests "*RingLayoutTest"` 通过 8 项，验证无权、仅提前恢复、多个目标和小窗口布局。实机与焦点待后续项。

### 5.5.9 处理菜单焦点和逐层退出 · 9/25

左 Alt 打开齿轮后可松键，Esc 逐层退出，点击外部只收菜单，失焦时清除确认。`./scripts/gradle17 --offline :test --tests "*ManagePanelTest" --tests "*EscapeActionTest" --tests "*CardInputModeTest" --tests "*CardPressGuardTest" --tests "*DecisionPointerTest"` 通过 29 项。联机计时和实际按键路径待 5.5.11。

### 5.5.10 复核管理授权和过期确认 · 10/25

管理菜单按桌、局、管理编号和当前权限失效。`./scripts/gradle17 --offline :test --tests "*ManagePanelTest" --tests "*MatchPermissionsTest" --tests "*ColorCardsTimerSyncTest" --tests "*CardPressGuardTest" --tests "*ColorCardsNetworkTest" --tests "*MultiplayerAnomalyTest"` 通过 36 项，覆盖权限撤销、重复确认、同一席位两次空出、同队与无队伍回退。队伍判定为模拟，未装实际整合包。

### 5.5.11 双端自动联查暂停和管理 · 11/25

两次运行 `caffeinate -d python3 .local/check5511/run.py` 均得到 `CHECK5511 ALL OK`。固定牌序、可控时钟和隔离简中双端。A 等待时按左 Alt 展开并打开菜单，松键保留指针，菜单内计时正常推进，Esc 取消让座、按钮取消清空、再按 Esc 恢复环顾。B 收起后收到提醒并右键重开。全员离座后 B 先归位，暂停显示 1/2，点击提前恢复前后均余 16 秒；再次离座后 A、B 依次归位自动继续。首轮截图发现等待文字压住顶牌，移除重复文字并调整齿轮后复测通过。两轮三个进程均正常退出。此次测试未实际清空或更换操作者。

### 5.5 第二组回归与审查

2026-12-21 已复核暂停与提前恢复权限、菜单焦点、确认时效、管理请求和快照编解码、语言资源、测试及文档。双端联查使用仅监听本机的隔离独立服，第二轮截图确认移除重复提示，服务端已保存全部维度。用例补测结算关闭管理层，执行 `./scripts/gradle17 --offline :clean :engine:clean build --rerun-tasks`，根工程 313 项、引擎 230 项，共 543 项通过，无失败、错误或跳过。JAR 未混入临时验证类或测试，语言键中英文各 135 项。客户端和服务端须一起更新到 v12，存档格式未改。实际三端接替留到第三组，未进行玩家试玩及真实 FTB Teams 整合包验证。

### 5.5.12 验证路过可见的公共桌面 · 12/25

沿用公共桌面同步，新增路过者场景断言，覆盖顶牌、牌背、同维度两桌、严格小于 8 格的边界与重进。通过停止跟踪模拟区块卸载和拆桌，未强制卸载真实区块。 `./scripts/gradle17 --offline :test --tests "*ClientTabletopsTest" --tests "*TabletopSyncTest" --tests "*TabletopDispatchTest" --tests "*MultiplayerAnomalyTest"` 通过 20 项。

### 5.5.13 完善右键主动旁观 · 13/25

右键主动旁观时只显示公共圆环，查看模式才显示退出按钮，去掉过时的“按住右键环顾”提示。用桌内椅位编号验证四个朝向、非连续三席和暂停旁观，非四向实机。 `./scripts/gradle17 --offline :test --tests "*RingSeatsTest" --tests "*RingLayoutTest" --tests "*CardInputModeTest" --tests "*ColorCardsUiLayoutTest" --tests "*RingPreviewTest"` 通过 24 项。

### 5.5.14 处理旁观退出与切桌 · 14/25

主动退出清除客户端旁观并保留公共桌面，丢弃退订途中同桌的被动刷新和结算。覆盖再次主动打开、切桌、换维度、断线及空快照。 `./scripts/gradle17 --offline :test --tests "*ColorCardsNetworkTest" --tests "*CardDeliveryTest" --tests "*ClientTabletopsTest" --tests "*CardInputModeTest" --tests "*EscapeActionTest"` 通过 29 项。

### 5.5.15 验证接替时的身份切换 · 15/25

步行旁观强制投影公共牌局，保留经授权的管理权限。验证跨席和非队友被拒、接替继承手牌和剩余时间、旧操作者重连后无私牌、选牌、提醒或操作权限。离线同队资格使用测试条件。 `./scripts/gradle17 --offline :test --tests "*ColorCardsTimerSyncTest" --tests "*ColorCardsNetworkTest" --tests "*MatchPermissionsTest" --tests "*MultiplayerAnomalyTest" --tests "*CardInputModeTest" --tests "*HandSelectionTest" --tests "*SubmissionTrackerTest"` 通过 45 项。

### 5.5.16 三端核查两种旁观的数据 · 16/25

`caffeinate -d python3 .local/check5516/run.py` 在隔离简中三端和 `127.0.0.1:25566` 独立服完成两段联查。初次探针未覆盖路过首包，提前到连接前安装后全流程通过。对照服务端发送记录、客户端实际解码与重新编解码、三端截图。C 路过只收公共桌面，主动旁观只见公共圆环和动作，按钮与 Esc 退出保留范围内桌面，离开范围切桌清旧界面。该轮 C 接替前收到 7 次公共牌局更新、3 次清空，0 次私人视图。公共载荷未包含手牌列表、选牌、私人决策令牌或完整牌序。B 通过管理请求让座，C 的接替获确认后收到该席私牌，B 失去手牌。重启后 B 重新旁观，暂停至恢复共 5 次公共更新、0 次私牌，A、C 归位恢复，C 正常操作。

首轮路过截图仍在加载地形，补跑 `ONLY_S1=1 caffeinate -d python3 .local/check5516/run.py`，复核路过、主动旁观、左 Alt 退出与接替后的画面，并核对已占用席位拒绝接替。两次成功联查均正常退出并保存。临时驱动、日志与截图仅留在 `.local`，未安装 FTB Teams。

### 5.5 第三组回归与审查

2026-12-21 复核旁观输入、客户端退订与序号处理、服务端身份投影、接替计时、测试和文档。已核对未跟踪文件归属，未发现本组遗留的阻塞问题。三端退出后执行 `./scripts/gradle17 --offline :clean :engine:clean build --rerun-tasks`，根工程 319 项、引擎 230 项，共 549 项全部通过，无失败、错误或跳过。构建仍有过时 API 提示。检查发布 JAR 未混入测试、截图、Check5516 或 WireProbe，中英文 134 个键一致。`git diff --check`、25 项计划与看板顺序、勾选和改动文档链接检查通过。下一组从 5.5.17 开始，完整试玩仍留在第五组。

### 5.5.17 整理结算行与显示顺序 · 17/25

按结算操作者生成展示行，稳定置顶赢家。覆盖 2～4 人、平局、替补、旁观、空席、长昵称和皮肤缺失，不修改引擎结果与战绩。 `./scripts/gradle17 --offline :test --tests "*SettlementRowTest" --tests "*PlayerPortraitTest" --tests "*ColorCardsNetworkTest"` 通过 12 项。

### 5.5.18 绘制中央半透明结算面板 · 18/25

中央半透明面板复用头像，赢家加皇冠、本人行高亮。按实际字体宽度为余牌和结果留列，长名截断。覆盖 2～4 席、小窗口、四档缩放和中英文语言文件估算宽度。简中实机见 5.5.20。 `./scripts/gradle17 --offline :test --tests "*SettlementLayoutTest" --tests "*SettlementRowTest" --tests "*PlayerPortraitTest" --tests "*ColorCardsUiLayoutTest" --tests "*DecisionPointerTest" --tests "*CardFaceRendererTest"` 通过 14 项。

### 5.5.19 区分参与者和旁观者关闭行为 · 19/25

按钮与 Esc 使用相同的终局身份及在座校验。参与者返回原桌房间，旁观者退出并收起同桌房间。验证房间迟到、同桌同局重发、切桌再返回、换局和重连。 `./scripts/gradle17 --offline :test --tests "*SettlementExitTest" --tests "*SettlementLayoutTest" --tests "*EscapeActionTest" --tests "*ClientRoomTest" --tests "*ColorCardsNetworkTest" --tests "*CardPressGuardTest" --tests "*ManagePanelTest"` 通过 42 项。

### 5.5.20 实机验证原桌重开 · 20/25

两次运行 `caffeinate -d python3 .local/check5520/run.py`，均得到 `CHECK5520 ALL OK`。每次用隔离的简中 A、B、C 与 `127.0.0.1:25566` 独立服连打两局。房间准备和开局走网络，牌局通过临时驱动在服务端提交合法动作，结算通过客户端按钮和 Esc 操作。A 先关闭，B 仍能查看。双方回房间后准备重置，A 离座再归位未重弹，B 接任并保留房主。C 保持第一局结算直到开新局，旧结算自动收起并继续旁观。检查新局 ID、桌面动画、选牌、报单与请求状态，第二局三端均有新结算，C 退出旁观，A、B 返回房间。

第一次 C 的截图抓到动画末帧，第二次延迟截图确认桌面已清空、新局正常发牌。实机核对简中胜负、皇冠、本人高亮、旁观按钮和中英文文案的游戏字体宽度。平局及三四人排列由自动测试覆盖，未切换到英文客户端。临时驱动和截图只在 `.local`。

### 5.5 第四组回归与审查

2026-12-21 已复核结算席序与身份、面板布局与点击范围、旁观退出和回房间流程、各组新增文件归属与本组测试、语言及文档。未发现本组阻塞问题。两次隔离三端联查均正常退出，测试服已保存全部维度。执行 `./scripts/gradle17 --offline :clean :engine:clean build --rerun-tasks`，根工程 327 项、引擎 230 项，共 557 项通过，无失败、错误或跳过。构建仍有过时 API 提示。检查 JAR 中结算类齐全，未混入测试驱动、测试或截图，中英文各 134 个键一致。`git diff --check`、25 项计划与看板顺序、完成状态及变更文档链接检查通过。下一组从 5.5.21 开始，尚未进行阶段 5 综合验收和用户试玩。

### 5.5.21 回归阶段 5 的完整操作流程 · 21/25

隔离简中双端分别运行 `caffeinate -d python3 .local/check5521/run.py` 和 `caffeinate -d python3 .local/check55210/run.py`，两轮均通过，结束后正常停服并保存全部维度。固定牌序与测试时钟覆盖反转奖励、叠加反制、选色收起重开、雷击后继续响应、背包和聊天切换。普通随机局由驱动入座，双方通过实际房间按钮准备和开局，经手牌和界面按钮逐张操作，记录 21 次选牌、3 次选色，Esc 关闭结算并原桌重开。核对公共牌背数与圆环席位、当前行动者、等待与操作手牌截图，无需点击 3D 牌面。两端桌号一致，局号由 `cad99bdd` 变为 `66e55a85`。

### 5.5.22 联查中断、权限与恢复 · 22/25

`caffeinate -d python3 .local/check5522/run.py` 最终两段通过。初次跨桌传送后过早点击，复测又遇到 C 在首包到达前读取服务端标志。临时驱动改为等待位置同步并在 80 tick 内检测恢复快照，另比对桌号、局号、席位操作者及手牌数量。最后一轮 C 跨桌返回不重播旧动画，接替前收到 9 次公共更新、3 次清空、0 次私牌，接替后取得原席。部分离座时剩余时间从 28100 降至 26900 毫秒，管理确认失效，旧让座请求被拒。全员离座暂停和停服重载均为 26899 毫秒。B 重连仅收到 4 次公共更新，A/C 到齐后恢复，C 正常行动。两段均保存全部维度并正常退出。结合 5.5.21 固定局的拒绝、丢包刷新和迟到回执，再测迟到快照及权限。 `./scripts/gradle17 --offline :test --tests "*SubmissionTrackerTest" --tests "*CardDeliveryTest" --tests "*ColorCardsTimerSyncTest" --tests "*ColorCardsNetworkTest" --tests "*ManagePanelTest" --tests "*MultiplayerAnomalyTest" --tests "*ClientTabletopsTest" --tests "*TabletopDispatchTest" --tests "*MatchPermissionsTest"` 通过 50 项。

### 5.5.23 完成干净构建和发布包检查 · 23/25

`./scripts/gradle17 --offline clean build --rerun-tasks` 通过，根工程 327 项和引擎 230 项共 557 项，零失败、错误或跳过。仍有过时 API 编译提示。核对 `build/libs/pekora_game_plat-0.1.0-SNAPSHOT.jar` 内 370 个类、12 份 JSON、模组元数据及中英文各 134 个语言键，无临时驱动、测试类、双端辅助类或截图。JDK 17、Minecraft 1.20.1、Forge 47.4.28 的独立服副本仅装此 JAR，在副本目录通过项目的 `.local/checkserver.py` 执行启动和停服，日志 `.local/check5523/1797781894767025000/release.log` 包含初始化、Done 和全部维度保存，无 ERROR。

阶段 5 的公共信息与私牌隔离见 5.5.16、5.5.22，不点 3D 牌面的完整操作见 5.5.21。联机用开发客户端，未验证干净客户端安装发布 JAR、其他 Forge 小版本、Windows 整合包或真实 FTB Teams 联调。

已复核本组临时驱动的运行目录、两端局号、三端收包记录及恢复断言，确认联查未改变正式代码或原双端试玩存档。计划、看板和进度表的完成项一致，变更文档链接与 `git diff --check` 通过。

### 5.5.24 邀请最终双端试玩 · 24/25

2026-12-21 使用 `./scripts/gradle17 --offline -Ppair=server runServer` 和 `-Ppair=a`、`-Ppair=b` 的 `runClient` 启动简中双端，测试服确认 TableA、TableB 同时在线。玩家反馈试玩通过，随后确认保留现有齿轮显示方式。等待时可按住左 Alt 唤出指针查看管理入口。各项异常和权限场景以此前自动联查的记录为准。

### 5.5.25 归档 5.5 与阶段 5 · 25/25

五组验收通过，阶段 5 完成。5.5.21 验证整局操作与原桌重开，5.5.22 验证旁观数据隔离、接替和重载，5.5.23 核对干净构建及独立服加载，5.5.24 记录玩家反馈。推送前按 Bugbot 模式复核管理请求、输入、旁观和结算路径，执行 `./scripts/gradle17 --offline :build :engine:build --rerun-tasks`，根工程 327 项和引擎 230 项全部通过，无失败、错误或跳过。复查 JAR 的 370 个类、12 份 JSON 和中英文各 134 个语言键，未发现测试文件混入。未测环境见 5.5.23。

**阶段 5 已通过验收。** [路径 A 和路径 B](stage-4.md#阶段-4d-记录)均完成，4D.8 已通过用户双端试玩。阶段 5 专项设计 5/5 和摸牌新规均已确认。[阶段 5.0（四色牌摸牌新规）](stage-5-0.md#阶段-50-记录)已全部完成（5/5）并通过 10 万局五组策略对照及独立服双端实机验收。5.0 审查收尾已通过自动回归，5.1 立体桌面已完成（11/11），含用户双端试玩和后续布局优化。[5.2 动画与反馈](stage-5-2b.md#阶段-52-记录)已通过验收（32/32），包括三端异常实测、双端完整对局、原桌重开和用户复验。[专项重构 R](../plans/refactor.md#专项重构-r) 的 13 项工程任务已完成，R13 自动验收和用户双端试玩均已通过。[5.3 智能输入与反制时机](../plans/stage-5-3.md#53-智能输入任务拆分)已完成 20/20 项，自动测试和用户双端试玩均已通过。[5.4 对局界面](../plans/stage-5-4.md#54-对局界面任务拆分)已完成 38/38 项，自动验收和两轮用户双端试玩通过。[5.5 界面状态与管理](#阶段-55-记录)已完成 25/25，五组自动验证和最终双端试玩均通过。详见 [当前步骤与交接](../../../../TASKS.md#当前步骤与交接)。
