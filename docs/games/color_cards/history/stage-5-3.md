# 四色牌 5.3 · 智能输入验收

[返回目录](../README.md)

## 阶段 5.3 记录

### 5.3.20 综合验收 · 20/20

**自动验收及玩家双端试玩通过。**

- 执行 `./scripts/gradle17 --offline clean build --rerun-tasks`，根工程 58 组 225 项、引擎 41 组 225 项，合计 450 项，失败、错误、跳过均为 0。检查 JAR 中的按键、回正、提示、引擎和模组元数据，中英文各 127 个语言键一致，无临时检查类与 SessionFixture。`git diff --check` 通过。
- 执行 `caffeinate -d python3 .local/check5320/run.py`。Forge 47.4.28 开发独立服和简中 TableA、TableB 用隔离副本完成一局并在原桌重开。两端桌 ID 相同，新局 ID 一致且有变化。两个客户端及服务端正常退出。
- 前台 B 经界面回归临时查看、改键、回正、右键恢复、Esc、滚轮、收起再右键继续选色、背包、聊天、菜单和模拟失焦。A 经网络操作。超时后全员离座，两端均看到暂停且无私牌，归位后各自手牌与原局一致。后半局双端通过网络请求验证摸二跨色叠至四张、护盾抵消、结算和原桌重开。旁观隐私通过服务端构造旁观者视图和实际同步包编解码检查，本次未另开第三个客户端。
- **人工验收通过**。2026-12-20 使用本机独立测试服和简中 TableA、TableB 试玩，服务端 `list` 确认两人同时在线，用户反馈没有发现问题。未单独记录逐键反馈，未验证正式整合包。
- 两个客户端正常退出，服务端确认两人离线后执行 `stop`，所有维度保存完成，三个进程均以退出码 0 结束。

### 5.3.19 处理前台与失焦 · 19/20

输入生命周期提取至 CardControls，维度卸载清除对应缓存，激活后 150 毫秒内的鼠标按下需松开再按。`./scripts/gradle17 --offline :test` 筛选 CardPressGuard、CardInputMode、ClientRoom、ClientTabletops、ColorCardsNetwork、HandArrival、EscapeAction，44 项通过。`caffeinate -d python3 .local/check5319/run.py` 按创造模式修正背包断言后通过，双端核对背包、聊天、菜单不抢焦点、联机计时、选色收起与右键返回、滚轮无动作、模拟激活点击拦截，三进程正常退出。

### 5.3.18 处理 Esc、收起和滚轮 · 18/20

Esc 逐层处理，收起不撤销提交。CollapsedHint 校验本人座位和决策，进度复用 DecisionTimeout。滚轮在展开时无动作，单排超宽临时使用侧边翻页。`./scripts/gradle17 --offline :test` 筛选 CardInputMode、CardHandLayout、EscapeAction、HandReorder 四组通过（ClientColorCardsTest 筛选未命中，缓存另测），包含小窗口逐页命中整副牌、各类时长和收起过滤。

### 5.3.17 接入 R 平滑回正 · 17/20

TableRecenter 以 250 毫秒平滑转向，TableInput 仅在真实转动时打断。`./scripts/gradle17 --offline :test` 筛选 TableAim、TableRecenter、TableLook、CardInputMode 通过。`caffeinate -d python3 .local/check5317/run.py` 首次因固定牌序测试绕过 ActiveMatches 注册而无公开目标，补齐测试桌加载步骤后简中双端与独立服通过。改键 K/L、等待查看不可预选、环顾回正、30/120 帧率上限、手动打断及模拟失焦取消均通过，未测实际系统切窗手感。

### 5.3.16 确定回正目标 · 16/20

TableAim 复用 TabletopLayout 与 PileProfile，核对维度、区块、方块、桌子及局次标识。`./scripts/gradle17 --offline :test --tests "*TableAimTest" --tests "*TabletopLayoutTest"` 通过，覆盖四向 × 四席、非零及负坐标、牌厚、俯仰极限、无方向及跨 ±180°。

### 5.3.15 左 Alt 临时查看 · 15/20

ColorCardsScreen 与 CardInspection 支持按住查看、悬停放大及双语说明，旁观只走公共操作。`./scripts/gradle17 --offline :test` 筛选 CardInspection、CardInputMode、DecisionPointer、HandReorder、CardShortcut 五组通过，覆盖提示延时、管理与本人决策优先级、等待及旁观。实机按键随 5.3.17 验证。

### 5.3.14 注册可改键的左 Alt 和 R · 14/20

CardKeyRegistration 仅在 Forge 客户端注册，CardShortcut 限于前台牌局。`./scripts/gradle17 --offline :test` 筛选 CardShortcut、CardPressGuard、PackageBoundary 通过，`caffeinate -d python3 .local/check5314/run.py` 三进程正常退出，实测房间无效、左 Alt/R 默认映射、解绑、同键冲突两项都不触发、改为 K/L 后匹配。背包和聊天随前台专项复验。

### 5.3.13 首次输入试玩 · 13/20

执行 `caffeinate -d python3 .local/check5313/run.py`，独立服与简中双端同局通过，三进程退出码均为 0。A 通过网络请求摸牌、打出摸二，B 经界面验证等待转头、右键还原、按住跨回合、Esc 重复、延迟出牌、连续选色及突然反制。环顾中超时后松键仍自由环顾，旧点击未提交。多牌顺序另由 5.3.12 单测覆盖，手感验收见 5.3.20。

### 5.3.12 右键临时环顾 · 12/20

DecisionPointer 按窗口比例恢复指针，CardPressGuard 共用当前决策上下文，HandSelection 按完整令牌保留实体牌顺序。通过 `./scripts/gradle17 --offline :test` 筛选 CardHandLayout、DecisionPointer、CardPressGuard、TableLook 四组测试，覆盖同面重复牌、换席、换局、切换等待和失效点击。

### 5.3.11 防止旧输入穿透 · 2026-12-20 · 11/20

- 进入界面或恢复焦点时记录已按住的键和鼠标按钮，保持到各自松开。新决策尚未绘制时拦截旧画面的点击。跨决策或弹窗切换时，暂以 250 毫秒内、横纵偏移各不超过 4 个 GUI 单位判断原地双击。同一决策内可快速逐张点选。ClientColorCards 按桌、局和决策令牌阻止重复提交，倒计时刷新与收起重开均保留记录。
- `caffeinate -d python3 .local/check5311/run.py` 隔离简中双端通过。前台 B 通过界面事件验证按住左键跨到本人回合不选牌、重复 Esc 只清空选择、双击确认和选色各只提交一次。夹具将出牌请求暂存 26 刻再转发，期间重复点击未多发。用测试时钟推进 31 秒触发超时切席，点击旧摸牌位置未新增请求。B 共发出牌与选色各 1 次，两个客户端和服务端退出码均为 0。未测真人手感或真实网络丢包。
- `./scripts/gradle17 --offline test jar --rerun-tasks` 通过，根工程 214 项（含新增 5 项）、引擎 225 项，零失败、错误或跳过。发布包包含 CardPressGuard 和 HeldInputs，不含 Check5311 或 SessionFixture。

### 5.3.10 安全定位指针 · 2026-12-20 · 10/20

- [DecisionPointer](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/DecisionPointer.java) 仅在等待环顾转为操作指针时定位一次。正常落点在操作栏与手牌之间，极矮窗口回退到上方。弹窗与结算避让、缩放、短窗口及连续切换由 DecisionPointerTest 4 项测试覆盖。
- `caffeinate -d python3 .local/check5310/run.py` 隔离简中双端通过。前台 B 四次从等待进入决策，依次为 854×480 窗口（GUI 4）、961×593 窗口（GUI 2）、1920×1200 全屏（GUI 3）、恢复 961×593 窗口（GUI 1）。读回的 GLFW 坐标换算后横向误差最多 1 个 GUI 单位，纵向与预期一致。未见视角跳动，初始无选牌，点击落点未选牌。通过网络打出万能牌进入选色，指针保持在主动移动后的位置。三进程退出码均为 0，未测真人手感。
- `./scripts/gradle17 --offline test jar --rerun-tasks` 通过，根工程 209 项、引擎 225 项，零失败、错误或跳过。发布包包含 DecisionPointer，不含 Check5310 或 SessionFixture。

### 5.3.9 接入等待环顾 · 2026-12-20 · 9/20

- ColorCardsScreen 按最新决策驱动 TableInput。发牌、等待和主动旁观时自动环顾，进入操作时释放指针。TableLook 区分等待与按右键环顾，自动捕获后以首次移动建立坐标基准。房间面板仍默认显示指针。
- `caffeinate -d python3 .local/check539/run.py` 在 run/pair 简中副本通过。B 点击准备收到服务端确认，再以固定牌序启动会话。前台 B 在发牌和等待时验证 GLFW 捕获，模拟界面鼠标事件核对灵敏度 0.5 与 0、正常与反转纵轴、松开右键仍环顾、使用键及物品使用状态未触发。后台 A 通过网络摸牌后 B 指针恢复，移动不转视角，点击摸牌后双方各 8 张，B 重新环顾，Esc 收起。三进程退出码 0。未测真人鼠标手感。
- `./scripts/gradle17 --offline test jar --rerun-tasks` 通过，根工程 205 项（含新增 TableLookTest 3 项）、引擎 225 项，无失败、错误或跳过。JAR 包含 TableLook，不含 Check539 或 SessionFixture。安全定位、旧输入防穿透与临时查看按后续任务推进。


### 5.3.8 输入模式判断 · 2026-12-20 · 8/20

- 新增 [CardInputMode](../../../../src/main/java/dev/gameplat/common/client/colorcards/input/CardInputMode.java)，根据前台状态、弹窗、席位身份、决策和查看键区分交还原版、自由环顾、临时查看与操作指针。只有本人可恢复的暂停自动显示恢复指针，主动旁观默认环顾。
- [CardInputModeTest](../../../../src/test/java/dev/gameplat/common/client/colorcards/input/CardInputModeTest.java) 用会话投影验证发牌、先手、等待和旁观，用构造快照覆盖出牌、选色、两类反制、反转奖励、自动推进、过期或错席决策、管理与暂停、结算和临时查看切换。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过，根工程 202 项（含新增 7 项）、引擎 225 项，零失败、错误或跳过。仅验证状态判断，未接入鼠标控制，未启动游戏。

### 5.3.7 规则验收 · 2026-12-20 · 7/20

执行 `./scripts/gradle17 --offline test` 命中缓存，再加 `--rerun-tasks` 强制重跑。根工程 195 项、引擎 225 项，零失败、错误或跳过。RandomMatchAcceptanceTest 固定种子 200000～203333、300000～303332、400000～403332，10,000 局全部分出胜负，零僵局或异常。模拟超时是主动覆盖的测试路径。

| 人数 | 完成 | 平均回合 | 平均决策步数 | 无解 2 秒窗口总数 | 模拟超时次数 |
| --- | --- | --- | --- | --- | --- |
| 2 | 3334/3334 | 99.681 → 100.412 | 81.2 → 77.1 | 15597 → 0 | 12051 → 10367 |
| 3 | 3333/3333 | 94.710 → 95.150 | 78.1 → 73.9 | 15350 → 0 | 11680 → 9808 |
| 4 | 3333/3333 | 96.225 → 95.334 | 81.4 → 75.9 | 15959 → 0 | 12151 → 10176 |

表中为 `d508c0a` 与当前工作区的同种子对照。用本地临时脚本 `bash .local/check537/timing.sh` 在两份引擎副本的同一测试中统计开局准备结束后、每步操作前剩余 2000 毫秒的窗口。合计 46,906 → 0，开局准备仍为 2 秒。模拟器仅在触发超时时推进决策时钟，这部分累计每局约 85.01 → 84.56 秒。移除中间决策也改变了后续模拟玩家消耗随机数的顺序，不能据此推算真人每局节省时间。

独立服双端自动验收使用 `run/pair` 的简中副本与临时固定牌序，连接 `127.0.0.1:25566`。初测截图被失焦菜单遮挡，复查发现夹具直接插入会话未通知面板展开，一次重试遇到 Forge 启动画面无法识别主显示器。仅在测试副本关闭失焦暂停与 Forge 启动画面，改用正常归位通知展开界面，执行 `caffeinate -d python3 .local/check537/run.py` 通过。

- A 出闪电，B 未中出红摸二。A 无盾立即摸三，第 3 张为红反转，手牌 6 → 9，普通反制窗口首次同步剩 14,971 毫秒。A 点击红反转并确认，B 无解自动摸二，双方各 8 张，方向反转，A 继续行动。
- 在界面绘制后检查按钮，反制阶段 A/B 采样 125/234 帧，后续 74/139 帧。未见无盾接受按钮或 B 的无解反制按钮。两客户端和测试服退出码均为 0。执行 `./scripts/gradle17 --offline test jar` 恢复常规构建，JAR 不含 Check537 与 SessionFixture。未进行用户手动试玩。

### 5.3.6 服务端同步与连续播放 · 2026-12-20 · 6/20

- [ImmediatePenaltySyncTest](../../../../src/test/java/dev/gameplat/common/game/colorcards/sync/ImmediatePenaltySyncTest.java) 使用真实会话、操作请求、三份接收者快照和桌面消息编解码。闪电叠加摸二均无解时一次推进产生 1 组 8 个事件，第三张罚摸获得反转时为 1 组 6 个事件。三方公共消息一致，旁观者无私牌，仅下一位操作者获得有效决策。旧请求重发不改变存档或补发动画。
- 每包上限仍为 32 组、512 个事件。既有 PublicActionCodecTest、PendingTabletopActionsTest 覆盖满包、超限拒绝和超限整批回退。实测上述 8 个事件自然时长 3200 毫秒，原客户端跳过整批。修复后按序采样到全部 8 项，另测 6000 毫秒压至 3000 毫秒与 6400 毫秒回退。
- `./scripts/gradle17 --offline :engine:test test --rerun-tasks` 通过，根工程 195 项、引擎 225 项，零失败、错误或跳过。未启动游戏，双端实机留给 5.3.7。

### 5.3.5 旧存档兼容 · 2026-12-20 · 5/20

- 旧版无解普通惩罚与无盾闪电读入后保持暂停。全员归位、手动提前恢复或替补补齐时立即处理一次，沿用已有判雷结果。旧窗口类型、时长或上限异常时拒绝加载并保留原始数据。开局准备仍为 2 秒。
- [LegacyPenaltyPersistenceTest](../../../../src/test/java/dev/gameplat/common/game/colorcards/persistence/LegacyPenaltyPersistenceTest.java) 用固定牌序生成的牌桌 NBT 构造旧窗口。5 项用例覆盖暂停再存、恢复后往返、连续罚摸、离线宽限到期与提前回座、全员离座冻结及异常存档保留。
- `./scripts/gradle17 --offline :engine:test test --rerun-tasks` 通过，根工程 192 项、引擎 225 项，零失败、错误或跳过。未使用玩家历史存档，未启动游戏。

### 5.3.4 连续惩罚专项验证 · 2026-12-20 · 4/20

- 新增 [ConsecutivePenaltyTest](../../../../engine/src/test/java/dev/gameplat/engine/games/colorcards/ConsecutivePenaltyTest.java) 5 项固定牌序测试。验证两次无解后连续两席自动摸牌，只生成一个新令牌。闪电罚摸的最后一张护盾可防普通惩罚。唯一护盾抵消闪电后普通惩罚立即结算。
- 模拟闪电计时只剩 1 毫秒时用盾，下一次普通反制仍有完整 15 秒，截止点只罚摸一次。两张护盾依次防御并出完时只结算一次。核对公开事件顺序、旧请求拒绝、牌区守恒和终局停计时。
- `./scripts/gradle17 --offline :engine:test test --rerun-tasks` 通过，根工程 187 项、引擎 225 项，无失败、错误或跳过。未发现需要调整的规则实现，未启动游戏。

### 5.3.3 无盾闪电立即结算 · 2026-12-20 · 3/20

- TurnProgression 在本次推进内结算无盾闪电，无需等待 tick 或创建接受窗口。罚摸后闪电才可回收，本席按更新后的手牌继续判断普通反制、跳过或正常操作。有盾仍可主动接受、用盾或等待 10 秒。开局准备期不变。
- 新增无盾命中后执行跳过的完整事件顺序测试，核对只判一次、罚摸所得护盾不能追溯抵消、无多余令牌。固定牌序复验闪电封顶、回到出牌者、空牌堆回收、罚摸新反制、用盾不占正常行动及最后一张护盾优先获胜。
- `./scripts/gradle17 --offline :engine:test test --rerun-tasks` 通过，根工程 187、引擎 220，零失败、错误或跳过。未启动客户端。旧版无解窗口仍按原格式读取，恢复迁移待 5.3.5。

### 5.3.2 普通惩罚无解立即接受 · 2026-12-20 · 2/20

- 引擎在同一次推进中完成普通罚摸、清除惩罚并进入下一席，不创建无解窗口或额外令牌。有反制时仍可主动接受或等待 15 秒。开局准备和无盾闪电仍为 2 秒。旧无解窗口仍可读取，恢复时迁移留给 5.3.5。
- 迁移固定牌序、时限、读档和同步测试。新增余牌不足与连续跨席自动摸牌回归，检查旧请求、重复 tick、首翻摸二、反弹和封顶。网络测试核对摸四选色、传罚、接受和摸牌属于同一操作，接收方不获得无解决策。
- `./scripts/gradle17 --offline :engine:test test --continue` 通过，根工程 187、引擎 219，零失败、错误或跳过。未启动游戏，双端实测计划在 5.3.7。

### 5.3.1 统一合法反制判断 · 2026-12-20 · 1/20

- PenaltyResponse.Options 同时记录惩罚来源和合法候选。RoundState 按当前手牌重新计算，开窗和读档用同一结果选择时限，个人视图和服务端出牌校验共用候选。RoundDecisions 继续负责窗口、身份与计时，不增加玩法判断。
- 新增 ResponseOptionsTest，改动前用 `./scripts/gradle17 --offline :engine:test --tests "*ResponseOptionsTest"` 验证 3 组固定牌序。覆盖同色反转与跳过、异色拒绝、跨色摸二、万能摸四、护盾、非法多选、连续惩罚及读档前后视图。普通有解 15 秒、闪电有盾 10 秒，两类无解仍等 2 秒。
- `./scripts/gradle17 --offline :engine:test test` 通过，根工程 187 项、引擎 217 项，无失败或跳过。仅验证自动测试，未启动游戏。普通无解立即接受留给 5.3.2。
