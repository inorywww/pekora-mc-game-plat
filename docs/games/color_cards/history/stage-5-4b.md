# 四色牌 5.4 · 界面验收（第 20～38 项）

[返回目录](../README.md)

## 5.4.20 区分追加、替换与取消 · 20/38

`HandSelection` 先判取消，再按规则候选追加，仅单选且无法追加时才替换为合法单牌。覆盖缺第三张、取消中间牌、重复牌、跨页与换窗。 `./scripts/gradle17 --offline :test --tests "*HandSelectionTest" --tests "*CardHandLayoutTest" --tests "*HandPagesTest" --tests "*HandReorderTest"` 通过 16 项。

## 5.4.21 显示可操作性 · 21/38

可追加牌显示青色条，可替换牌保持正常，禁用牌沿用 35% 遮罩。取消或切换决策刷新候选，悬停禁用的出牌按钮显示组合原因，移除常驻末牌提示。 `./scripts/gradle17 --offline :test --tests "*HandSelectionTest" --tests "*CardFaceRendererTest" --tests "*HandFaceTest" --tests "*ColorCardsUiLayoutTest" --tests "*CardHandLayoutTest"` 通过 14 项。

## 5.4.22 固定双按钮 · 22/38

普通回合固定左摸牌或重选、右出牌，牌堆不可摸时禁用，客户端按提交令牌锁定本次操作。`./scripts/gradle17 --offline :engine:test --tests "*RoundDrawTest"` 另通过 6 项，覆盖主动摸牌结束回合和无牌可出自动推进。 `./scripts/gradle17 --offline :test --tests "*ColorCardsUiLayoutTest" --tests "*CardPressGuardTest" --tests "*CardInputModeTest" --tests "*HandSelectionTest"` 通过 21 项。

## 5.4.23 拦截重选后的误操作 · 23/38

`CardPressGuard` 让重选或 Esc 后的旧画面失效，鼠标重选后阻断同位置 250 毫秒内的第二次点击。覆盖摸牌、接受、放弃、移开另点和指针恢复。 `./scripts/gradle17 --offline :test --tests "*CardPressGuardTest" --tests "*DecisionPointerTest" --tests "*CardInputModeTest" --tests "*EscapeActionTest" --tests "*ColorCardsUiLayoutTest"` 通过 26 项。

## 5.4.24 预览方向与目标 · 24/38

`RingPreview` 只在本人普通回合按当前真实座次投影。覆盖双人至四人、逆序、缺椅、换席、撤选、旁观和主动护盾。实际收包对照见 5.4.26。 `./scripts/gradle17 --offline :test --tests "*RingPreviewTest" --tests "*RingSeatsTest" --tests "*RingLayoutTest" --tests "*RingMotionTest" --tests "*ColorCardsTimerSyncTest"` 通过 13 项。

## 5.4.25 预览同色清空和收尾 · 25/38

同色清空按整手计算附带数字牌和总减牌数，跨页标亮，不进入手动选择序列。可获胜时显示金色出牌按钮外框，隐藏不会触发的后续效果。 `./scripts/gradle17 --offline :test --tests "*HandSelectionTest" --tests "*CardHandLayoutTest" --tests "*HandPagesTest" --tests "*HandFaceTest" --tests "*RingPreviewTest" --tests "*ColorCardsUiLayoutTest"` 通过 21 项。

## 5.4.26 普通回合双端联查 · 26/38

- `caffeinate -d python3 .local/check5426/run.py` 在本机副本启动独立服和两个简中客户端，三轮均输出 `CHECK5426 ALL OK`。固定牌序与时钟，经服务端正常摸牌将双方手牌增至 25 张，再由 TableB 点击摸牌，TableA 摸牌后双方各 26 张。双端最终确认同桌、同局结算，所有进程正常退出。
- TableB 依次点选数字、反转、摸二并重选。双击重选未误摸牌。出红 1、2、3 后余 23 张，翻页选同色清空，自动标亮另页 16 张红色数字牌，点击附带牌不能取消。仅提交清空牌 ID，服务端结算后余 6 张。随后反转、跳过、摸二，最后一张护盾出完获胜。TableB 共 9 次实际操作，每次双击只产生一个请求，提交前手牌保持原数。
- 选中摸二时对照 TableA 和 TableB 的实际画面。TableA 收到的快照和公共桌面保持不变。后两轮另查服务端发送缓存，确认桌面与公开席位相同、手牌分别归本人、仅 TableB 有决策。另以编解码核对旁观者无手牌。截图位于本机 `.local/check5426/screenshots/`，包括 `attack.png`、`viewer.png`、`straight.png`、`automatic.png` 和 `last.png`。
- 首轮发现普通操作按钮挡住部分桌面顶牌，双按钮之间改留 50 GUI 单位。预告图标向圆心内移，目标框先于余牌数绘制，最终截图核对通过。三、四人预告通过单元测试，实机为两人固定牌序。本项为自动联查，第四组没有单独的玩家试玩结论。

## 第四组回归与审查

- 布局调整后运行 `./scripts/gradle17 --offline :test --tests "*CardHandLayoutTest" --tests "*HandSelectionTest" --tests "*HandFaceTest" --tests "*RingPreviewTest" --tests "*ColorCardsUiLayoutTest" --tests "*CardPressGuardTest"` 通过 28 项。
- 最终运行 `./scripts/gradle17 --offline clean build --rerun-tasks` 通过 504 项（根工程 274，引擎 230，零失败、错误或跳过）。已核对发布包内的手牌、圆环和输入类，中英文各 125 个键一致，无临时联查、测试类或截图。
- 已复查第四组源码、测试及文档，合并重复的选牌测试样本，更新 README、架构、素材和更新日志。未改变牌局规则、网络格式或存档。下一组处理选色、普通反制、闪电和双人反转奖励。

## 5.4.27 绘制四色选择盘 · 27/38

四色盘采用菱形、三角、圆形和方形标识，按 GUI 尺寸避让操作区，中心和分隔线不可选，悬停外扩不改变命中。 `./scripts/gradle17 --offline :test --tests "*ColorWheelTest" --tests "*HandAreaTest" --tests "*DecisionPointerTest"` 通过 7 项。

## 5.4.28 接通选色 · 28/38

移除四色矩形按钮，仅在本人已收到选色令牌时显示圆盘，点击只允许服务端指定颜色。覆盖原色、旧帧双击、Esc 收起、超时、摸四和最后一张。实机复开见组末联查。 引擎另跑 `./scripts/gradle17 --offline :engine:test --tests "*DecisionTimeoutTest" --tests "*SpecialPlayTest"`，通过 17 项。 `./scripts/gradle17 --offline :test --tests "*ColorWheelTest" --tests "*ColorCardsUiLayoutTest" --tests "*CardInspectionTest" --tests "*CardInputModeTest" --tests "*CardPressGuardTest" --tests "*EscapeActionTest"` 通过 28 项。

## 5.4.29 普通反制按钮与提示 · 29/38

反制窗口沿用底边进度条，显示当前 +N 和封顶标识。服务端可选牌决定可点击范围，选中后由接受切到重选，确认按钮显示具体反制动作。 引擎另跑 `./scripts/gradle17 --offline :engine:test --tests "*PenaltyTest" --tests "*DefenseTest" --tests "*ResponseOptionsTest"`，通过 19 项。 `./scripts/gradle17 --offline :test --tests "*ResponseButtonsTest" --tests "*ColorCardsUiLayoutTest" --tests "*HandSelectionTest" --tests "*CardPressGuardTest" --tests "*RingTimerTest"` 通过 21 项。

## 5.4.30 反制目标与总额预览 · 30/38

本人圆环预告反弹或转移的实际目标及总额，摸四待选色保留预告。覆盖双向、抵消、封顶、超限与防御收尾。 引擎另跑 `./scripts/gradle17 --offline :engine:test --tests "*DefenseTest" --tests "*SpecialPlayTest" --tests "*PenaltyTest"`，通过 23 项。 `./scripts/gradle17 --offline :test --tests "*DefensePreviewTest" --tests "*RingPreviewTest" --tests "*ResponseButtonsTest" --tests "*CardInspectionTest" --tests "*HandSelectionTest"` 通过 18 项。

## 5.4.31 闪电与连续惩罚 · 31/38

闪电并存普通惩罚时，雷击和威力高亮，待处理的普通张数调暗。已验证无盾直罚、连续无解、新摸牌可反制、护盾收尾、换窗计时和拦截旧点击。 引擎另跑 `./scripts/gradle17 --offline :engine:test --tests "*ConsecutivePenaltyTest" --tests "*LightningResponseTest" --tests "*DecisionTimeoutTest"`，通过 22 项。 `./scripts/gradle17 --offline :test --tests "*ResponseButtonsTest" --tests "*ColorCardsUiLayoutTest" --tests "*CardPressGuardTest" --tests "*HandArrivalTest" --tests "*TurnProgressTest" --tests "*RingBadgeTest"` 通过 27 项。

## 5.4.32 双人反转奖励 · 32/38

双人主动反转展示反转符号与 ×1，允许放弃或确认一张，改选不组合。验证无牌和超时放弃、不摸牌、奖励不连锁以及防御反转无奖励。 引擎另跑 `./scripts/gradle17 --offline :engine:test --tests "*TurnOrderTest" --tests "*DecisionTimeoutTest" --tests "*DefenseTest" --tests "*LightningResponseTest" --tests "*CardEffectTest" --tests "*PublicTimerTest"`，通过 39 项。 `./scripts/gradle17 --offline :test --tests "*ResponseButtonsTest" --tests "*ColorCardsUiLayoutTest" --tests "*RingPreviewTest" --tests "*HandSelectionTest" --tests "*CardPressGuardTest"` 通过 25 项。

## 第五组回归与审查

- 两次运行本地临时脚本 `caffeinate -d python3 .local/check5432/run.py`，使用简中双客户端及独立服副本，限本机 127.0.0.1:25566。固定牌序和服务端测试时钟，走真实请求与快照。两轮均为两端同桌同局结算，脚本报告 `CHECK5432 ALL OK`，客户端正常退出，独立服收到 `stop`，三进程退出码均为 0。
- 双人主动反转奖励改选摸二，对方跨色补至 +4，摸四叠至 +8 的预告持续到选色。Esc 收起后右键原桌再次选色，点中心无提交，双击红色只提交一次。防御反转没有奖励，护盾消除惩罚。随后雷击 +4 和普通 +2 并存，护盾挡雷后进入独立的 15 秒普通窗口，最后一张跳过直接获胜。旁观投影未含私人数据。
- 复查截图后收紧奖励箭头，避免悬停说明遮挡四色盘，复用同一帧的手牌与反制预告。复跑 ColorWheel、ResponseButtons、DefensePreview、RingPreview、CardInspection 共 18 项，追加极窄布局检查并复跑 ColorWheelTest。第二轮实机确认奖励图形完整。多人反制方向、超时、无解和极窄窗口由自动测试覆盖，本组没有安排用户试玩。
- `./scripts/gradle17 --offline clean build --rerun-tasks` 通过 **515 项**（根工程 285，引擎 230，零失败、错误或跳过）。编译有 API 弃用提示。复查第五组实现、测试、新增文件及文档，`git diff --check` 通过。发布包中英文各 128 个键一致，包含四色盘、决策提示和反制预告，未混入临时验证类、测试类或截图。第五组未改玩法、网络格式或存档。

## 5.4.33 反馈无效操作和超时 · 33/38

误点不可用牌只闪红 150 毫秒，悬停解释原因。本人本地倒计时结束提示约 1.5 秒，换窗清除，实际结算仍等服务端。覆盖时限边界、换窗和布局，双语实机检查留到联查。 `./scripts/gradle17 --offline :test --tests "*ActionFeedbackTest" --tests "*CardInspectionTest" --tests "*HandSelectionTest" --tests "*CardPressGuardTest" --tests "*TurnProgressTest" --tests "*HandFaceTest"` 根工程通过 27 项。

## 5.4.34 补齐提交结果与拒绝处理 · 34/38

协议升级至 v11，个人快照按连接递增排序。提交结果只返回当前请求者，拒绝重试使用新编号。覆盖同决策重复、迟到拒绝、更正合法牌、撤销私人权限及旧局请求。首轮测试枚举同名，修正导入后通过。 `./scripts/gradle17 --offline :test --tests "*SubmissionTrackerTest" --tests "*CardPressGuardTest" --tests "*HandSelectionTest" --tests "*ColorCardsNetworkTest" --tests "*ColorCardsProtocolTest" --tests "*ColorCardsUiLayoutTest"` 根工程通过 28 项。

## 5.4.35 处理慢响应与重新同步 · 35/38

超过 500 毫秒显示等待图标。3 秒无响应后每 3 秒只发送尝试编号，服务端按连接另限 2 秒，返回当前授权视图。验证收起重开、查询只含编号、迟到快照、撤权与断线。 `./scripts/gradle17 --offline :test --tests "*SubmissionTrackerTest" --tests "*CardPressGuardTest" --tests "*ColorCardsNetworkTest" --tests "*ColorCardsProtocolTest" --tests "*ClientColorCardsTest"` 根工程通过 22 项。

## 5.4.36 联机异常与隐私回归 · 36/38

临时场景修正重构前的包名后，`caffeinate -d python3 .local/check5436/run.py` 通过三端旁观、跨桌、B 让座、C 接替和 B 撤权，真实重启后 A/C 双端重连核对暂停原局、归座恢复和继续操作。`caffeinate -d python3 .local/check54361/run.py` 在简中双端拦截已解码回执，验证延迟、两次非法出牌拒绝、保留选择、模拟丢弃第二次拒绝后一次查询恢复、旧回执不解锁重试。B 收到 8 次接受，A 没收到 B 的回执。已核对切窗、背包、聊天、误点红框、摸四选色、雷击接普通反制及结算。两套隔离场景均正常停服退出。 `./scripts/gradle17 --offline :test --tests "*SubmissionTrackerTest" --tests "*CardPressGuardTest" --tests "*CardInputModeTest" --tests "*ColorCardsNetworkTest" --tests "*RingPreviewTest" --tests "*DefensePreviewTest" --tests "*ClientTabletopsTest" --tests "*HandSelectionTest" --tests "*ColorCardsProtocolTest"` 根工程通过 47 项。

## 5.4.37 全量自动验收 · 37/38

`caffeinate -d python3 .local/check5437/run.py` 最终双端同桌结算并原桌重开，局号从 `1732ca72` 变为 `db314be4`，两端一致。核对新局私人席位、计时、选择、报单、等待和动画所属局。客户端用固定三、四席快照补查圆环布局，用游戏字体检查两种语言提示的宽度与换行。完整联机对局使用两个简中客户端，未运行四人完整实局。前几轮临时脚本在准备面板关闭后漏读结果、重开后沿用旧席号，已改为独立读取房间状态和按当局 UUID 核对席位，未为此改变正式房间逻辑。 `./scripts/gradle17 --offline clean build --rerun-tasks` 根工程通过 294 项。

## 第六组自动回归与审查

- 干净构建通过 **524 项**，根工程 294 项、引擎 230 项，零失败、错误或跳过。编译仍有 API 弃用提示。确认协议 v11 拒绝旧版本，语言文件各 136 个键且键集相同。发布包含新反馈、查询和回执类，无测试场景、测试类或截图。
- 已审查本组代码、测试、资源和文档。复查后补上在途提交中断、归座又获得同一令牌时的只读查询，避免旧锁一直保留。调整窄屏反馈位置，针对性测试 18 项通过，随后复跑完整联查与干净构建。`git diff --check` 和新增 Java 文件归属检查通过。本组未改游戏规则及存档格式。

## 5.4.38 最终玩家验收与归档 · 38/38

- 2026-12-20 按[本机双人联机测试](../../../common/development.md#本机双人联机测试)启动独立服和简中客户端 TableA、TableB，`list` 确认 2/2 在线。用户反馈本次试玩没有发现问题，最终验收通过，无玩家反馈引起的修复项。三、四席布局和网络异常的覆盖范围见上方自动验收记录。
- 两端正常退出，服务端确认两位玩家均离开。控制台执行 `stop` 后玩家数据和所有维度保存完成，三个运行任务均以 0 退出。
- 推送前 Bugbot 审查发现双人反转奖励时，点同色清空自动带走的数字牌会误换牌。新增 ResponseButtonsTest 用例先复现，再修正 HandSelection 的单牌候选过滤。定向复测 ResponseButtonsTest、HandSelectionTest 通过，其他合法功能牌仍可替换，解除清空预览后数字牌可重新点选。该修正未另开双端试玩。
- 修正后执行 `./scripts/gradle17 --offline clean build --rerun-tasks`，525 项通过（根工程 295、引擎 230），无失败、错误或跳过。检查发布 JAR，未混入临时联查类和测试资源，中英文语言键各 136 项且一致。
- 5.4 完成。下一步拆分 5.5 界面状态与管理，阶段 5 整体验收仍待完成。

[前序 5.4.1～5.4.19](stage-5-4a.md)
