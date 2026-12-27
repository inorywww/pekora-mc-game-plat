# 四色牌实服反馈与两款牌局读条

[当前交接](../../../../TASKS.md#当前步骤与交接) · [四色牌设计](../decisions.md#实服反馈与席位提示) · [两款游戏计时约定](../../../common/gameplay.md#自动操作与公开展示) · [进度表](../../../../PROGRESS.md#现在到哪了)

2026-12-28 · 从本地 `main` 的 `55ef1b8` 建立 `fix/color-cards-feedback`。**已完成 20/20 项。[CF5 本地自验](#cf5-自验记录)、[CF5.4 玩家验收](#cf54-玩家最终验收)和 [CF5.2 Windows 光影复测](#cf52-windows-光影复测)均已通过。** 保留 [GF8.6](../history/game-feel.md#gf86-玩家最终验收)、[阶段 9](../../../common/verification.md#阶段-9-最终验收)及两款游戏计时专项的原验收结果。

| 顺序 | 范围 | 完成标准 |
| --- | --- | --- |
| [CF1](#cf1-普通开局与补位) | 两款游戏重开误补电脑 | 普通开局只使用实际在座成员 |
| [CF2](#cf2-光影下的雷暴) | 原版与光影兼容 | 对照天空、头顶云、落雷及头像提示 |
| [CF3](#cf3-报单与跳过提示) | 头顶报单、桌面禁用标记 | 八席能辨认目标，动画与标记连续 |
| [CF4](#cf4-两款游戏的个人读条) | 四色牌和斗地主 | 自动操作条在手牌上方，正常决策条在屏幕底部 |
| [CF5](#cf5-综合回归与最终验收) | 综合回归、审查、玩家验收 | 同一候选通过检查，玩家最后确认 |

每组 4 项，CF1～4 开发自验，CF5.4 集中试玩。以下为当时版本。联调用回环 `127.0.0.1:25566`、简中隔离世界，独立服和客户端分别用 `-Ppair=server runServer`、`-Ppair=a runClient`，双端另加 `-Ppair=b runClient`。测试驱动可加速等待，定点采样只验显示，工具和截图不入包。回归数按主工程＋引擎列出，最终均无失败、跳过。

## CF1 普通开局与补位

**问题**　玩家反馈，收回女仆或有人退出后，点击「开始游戏」仍有电脑入局。普通开局应保留空椅。

- [x] **CF1.1 复现与定位。** 八椅固定，准备、局中、回房分别收回女仆或结算后真人退出。对比上局补齐与否、快慢点击、绘制与命中、请求、实坐、发牌和模型。
- [x] **CF1.2 核对回房清理。** `TableBlockEntity` 收回女仆只替完当局，结算清电脑、留在座真人、有效女仆和正确房主。缺椅、未加载及托管沿用[原规则](../../../common/gameplay.md#陪玩离场与恢复)。
- [x] **CF1.3 修复已复现的路径。** 普通只用核实成员，明确补齐才增电脑。房间变化拒旧请求，核对房主、准备与布局切换。
- [x] **CF1.4 回归。** 八椅四退一，普通三手、补齐八手，仅房主不可普通开。测连续重开、角座、替补、模型与战绩。斗地主四椅限三人，同测离场回房与显式补齐。

### CF1 自验记录

2026-12-28 · 面板滑入时普通按钮右缘落在补齐点击区，成员变更也可能使单按钮旧位置变为补齐。两款共用 [RoomPanelFrame](../../../../src/main/java/dev/gameplat/common/client/room/RoomPanelFrame.java)，按绘制帧悬停和点击，快照变化等重绘。服务端逐席核实，`StartRequest` 普通传 0，仅补齐传椅位掩码。协议、存档、发牌和战绩不变。

- `./scripts/gradle17 --offline -PwithMaid -Ptrio -PtrioTest=<用例> -I .local/cf1/live.gradle`。旧 `cf1live01` 一名真人和三名女仆移除角座，480×280 GUI 滑入约 52 毫秒点 (400, 212)，右界 404、静止 395，实发 8 手并出现 5 电脑。
- `cf1live02` 夹具直关结算，第三次回房超时未通过。`cf1live03` 改 Esc，同点只发 3 手。局中收女仆后电脑替完，余一名真人和一名女仆。普通、补齐、再普通发 2/8/2 手，四局电脑模型 0/0/6/0，结算清零，仅房主不开。
- `cf1live04` 双端换 `-I .local/cf1/mix.gradle`。两名真人和两名女仆结算，房主退，拒旧补齐，普通 3×7。斗地主四椅三局均 3×17，女仆离场仅替当局，两人仅显式补 1，女仆重坐无电脑，真人退后拒旧及缺人请求。回房清模型，混合局不上榜。
- `./scripts/gradle17 --offline --console=plain test :engine:test --rerun-tasks --continue` 1,074＋400。[RoomPanelFrameTest](../../../../src/test/java/dev/gameplat/common/client/room/RoomPanelFrameTest.java) 和 [RematchLineupTest](../../../../src/test/java/dev/gameplat/common/world/table/RematchLineupTest.java) 增 5 项，含缩放、退席、旧请求、空角、全真人战绩及补齐。仅移除实体，未用整合包收纳道具。实服点击帧未知，不能归因所有报告。

## CF2 光影下的雷暴

**范围**　玩家已确认斗地主飞机、炸弹和火箭开光影时显示正常，CF2 和 CF5 都不安排这三项光影复测。

**已知现象**　玩家报告开启光影后闪电特效不可见。旧版[综合自验](../history/game-feel.md#gf8-r73-综合回归)测过材质故障和缺图，未验证第三方光影。优先对照[已记录的 Oculus 1.8.0 与定制 Photon](../../../compatibility/sword_and_kingdom.md#windows-画面与输入)，复现时核对实际版本和配置。

- [x] **CF2.1 同机位复现。** 同桌同座开关光影，对照传云、命中时天空、远云、细闪、席上云、雷枝与头像，查 `StormEvents`、`StormDome`、`LightningEffects` 触发、遮挡及材质。
- [x] **CF2.2 选择渲染方式。** 默认沿用原效果，光影兼容分档天色和云层。测未装、未开、切换和重载。逐层单绘并恢复状态。
- [x] **CF2.3 保留关键反馈。** 天空失效仍见头顶云、落雷和头像。天气限本桌，雷公开，世界天气、伤害、判定时序与发牌不变。
- [x] **CF2.4 自验。** +2/+6/+8 日间与雨夜、传递至消散、邻桌和路人留图计帧。普通、故障注入与实际 Photon 分记。

### CF2 自验记录

2026-12-28 · 南座朝北，Forge 47.4.20、Java 17、Oculus 1.8.0、Embeddium 0.3.31，使用《剑与王国》`photon_v1.3b_snk_curios_precision.1_dh340_models.3.zip`。Mac OpenGL 4.1 原配置调用 `glClearTexImage` 失败使 Oculus 自动关闭。仅副本用低预设关彩色光照与 `SH_SKYLIGHT`，确认实际启用。入座开局后固定公开帧，不验发牌判定。

- 不装或未开正常。旧版开启时 `AFTER_SKY`、`AFTER_WEATHER` 仍触发，+2/+6/+8 强度 0.45/0.76/0.90、头像正常，画面却晴空无云闪、白斑挡雷。[兼容绘制](../implementation.md)改世界合成后复用公开场景，远云避地形，席上云雷用世界坐标，修雨雪后缓存与实际混合因子不符。规则、世界、协议与存档未变。
- 日夜三档至消散、开关及重载恢复。9 点比深度、剔除、混合、程序、颜色、纹理绑定和矩阵。1920×1120、6 区块、限 120 FPS，各 224 帧。中位/P95 毫秒，未装 9.23/11.09、关闭 9.14/10.83、白天 8.90/12.19、夜雨 8.91/17.17，不能推算整合包。
- 三张贴图失效或禁天空远云仍有几何云、雷和头像。相邻双桌仅本桌有云，两道雷各归其桌，离座只见公开雷。沿 CF1 回归 1,079＋400，[ShaderPackTest](../../../../src/test/java/dev/gameplat/common/client/effect/ShaderPackTest.java) 和 [StormPassTest](../../../../src/test/java/dev/gameplat/common/client/colorcards/tabletop/weather/StormPassTest.java) 增 5 项，核对可选 API、切换重载、视角及八席可见性。
- `./scripts/gradle17 --offline -I .local/cf2/inspect.gradle jar`、`python3 -B .local/cf2/play.py <新编号> mac low [rain]`。日志 `.local/cf2/<编号>.log`，图 `run/automation/cf2/<编号>/screenshots/`。旧版 `old5`，未装/关 `unmod`/`without`，日雨 `noon`/`drizzle`，切换 `cycle`，缺图/无天空 `fallback`/`nosky`，邻桌/离席 `side`/`walk`。Windows 及八席另见 [CF5.2](#cf5-综合回归与最终验收)。

## CF3 报单与跳过提示

- [x] **CF3.1 两款游戏头顶报单。** 按[报单规则](../rules.md#报单与获胜)，整手落定从 ≥2 到 1 才弹金「1」和短叹号，随后轻浮呼吸。补牌落地、出完、结算、离桌清除。重连只复常驻，斗地主余两张仍提醒头像。
- [x] **CF3.2 定位与可见性。** 同桌多人按观察者朝向，避名牌、发饰、雷云和手牌。真人、女仆、电脑同规，沿用声音和私牌范围。斗地主双端核对头像、缺图回退、原名与阵营座次。
- [x] **CF3.3 跳过留印。** 主动跳过生效才在 `SkipStamp` 落点留红圈斜杠，避开牌堆。动画后 2 秒含淡出 400 毫秒，再行动或结束提前清。此版无新增等待、按钮和音效。
- [x] **CF3.4 自验。** 测双人、反向连跳、角座、多人报单叠云、暂停换局和两种渲染。转移、同图案或未生效末手不留印。斗地主保留「不要」，另验报单、头像、结算名。

### CF3 自验记录

2026-12-28 · CF3.1～CF3.4 自验通过。[后续报单通知与桌牌](../../../common/assets.md#报单通知与桌牌)另计。当时头顶标记仅本桌在座可见，四色牌按落点并随传云偏移，斗地主取到桌心 200 毫秒。印记只认 `Skipped`，消散独立，规则、时限、音效不变。

- 增量残留 `devpair/trio/EightClient.class` 被验包拦截。`./scripts/gradle17 --offline cleanCompileJava test :engine:test jar --rerun-tasks --continue` 1,095＋400，正式包无联调与采样类。
- Forge 47.4.20 用 `-I .local/cf3/inspect.gradle jar`、`python3 -B .local/cf3/play.py`，`finalday vanilla maid`、`finalcloud mac low maid`、`finalddz vanilla maid poker` 共 23 图在 `run/automation/cf3/<用例>/screenshots/`。原版和实际 Photon 低预设核对八席、雷云、正角座留印、淡出、暂停离席。斗地主无光影核对一两张、UUID 错配回退及原名。
- Forge 47.4.28 `cf3live01`（`-PwithMaid -I .local/cf3/live.gradle`）TableA 与两名“小雪”加速实战，无电脑。圆环、结算按 UUID 各配实体，原名正确，+4/−2/−2。图 `run/trio/a/automation-cf3live01/screenshots/`。斗地主 v6 仅参赛个人包增女仆映射，两端同步升。房间 v9、四色牌 v23、存档未改。Windows 与多端另见 CF5.2。

## CF4 两款游戏的个人读条

> 下表是 CF4 当时的范围。[CR2](last-card-storm.md#cr2-自验记录) 后，实际被跳过的本人有[确认按钮与进度条](../rules.md#四色牌被跳过)。转移惩罚仍无此步骤。

当时两款均展开贴底、收起移至手牌上，`TurnRing`、`MatchDisplay` 和 `MatchLayout.timerY()` 规格不同，位置无法区分自动与正常决策。

| 本人当前状态 | 四色牌 | 斗地主 | 目标位置与操作 |
| --- | --- | --- | --- |
| 3 秒自动操作 | 无牌可出时「摸牌」，无牌可摸时「过牌」，无法反制或旧局无盾时「接受」，无奖励单牌时「放弃」 | 无法跟牌时「不要」 | 手牌上方居中，单个动作按钮与读条相邻。点击立即执行该动作，超时只执行一次 |
| 正常决策 | 可出牌、选色、有反制选择、可出奖励单牌 | 叫抢、加倍、领出、有牌可跟 | 屏幕最下方居中，按原规则显示操作按钮。主动选择「不要」或「接受」仍用底条 |
| 无本人决策 | 被跳过、转盘、直接罚摸等公开演出 | 王炸后直接过渡等 | 不增加本人读条或按钮。其他人仍只看公开计时 |

- [x] **CF4.1 统一判定。** 取 `CardInputMode.automatic` 和 `DoudizhuView.automaticPass`。普通最后 3 秒不移位，自动无第二条。
- [x] **CF4.2 统一布局。** 共用宽厚、颜色、毫秒平滑与锚点。自动略灰手牌、金色原名按钮、无倒计时文字。正常最后 5 秒红。测缩放、双排、抬牌、小窗、选牌金条与原版 HUD 避让。
- [x] **CF4.3 收起、恢复与结算。** 斗地主面板与返回钮同步淡入缩放、命中随动。Esc 不变类型，自动随手牌、正常贴可用底边。收起让世界，恢复才可点。背包聊天优先，暂停冻结、重连续时，左 Alt 不提交。
- [x] **CF4.4 自验。** 覆盖上表、同时加倍、点击与到期同刻、缩放、收起恢复、暂停换席和结算。对端不提前知无解，服务端时限与超时不变。

### CF4 自验记录

2026-12-28 · CF4.1～CF4.4 自验通过。修未结算包漏写偏移、小窗顶部过密及[个人读条](../../../common/assets.md#两款游戏的个人读条)叠快捷栏。展开本人限时操作时隐藏快捷栏，收起按 Forge 状态栏留空，从实际位置恢复。暂停隐藏。斗地主结算和返回按钮同步 160 毫秒。

- 原整秒重连最多多显 999 毫秒。斗地主 v7 仅决策者个人包补秒内毫秒，双端同步升，公开与去重不变。房间 v9、四色牌 v23、存档、权限、规则与时限不变。投影和编解码核对隐私，含余 163 毫秒、同时加倍、接替及截止只执行一次。定向 317，沿 CF3 清编译回归 1,104＋400，归档无联调或采样类。
- Forge 47.4.28 `cf4live01`（`-PwithMaid -I .local/cf4/live.gradle`）TableA 与两同名女仆加速实战，v7 叫牌、正常跟牌、结算 +2/−1/−1，真人未遇自动过牌。缺 Patchouli 赠书报错未阻断。图 `run/trio/a/automation-cf4live01/screenshots/`。
- Forge 47.4.20 定点 `-I .local/cf4/inspect.gradle jar`、`python3 -B .local/cf4/play.py` 配 `poker vanilla small survival poker`、`compact vanilla small survival`、`double vanilla many`。图 `run/automation/cf4/<用例>/screenshots/`，GUI 320×240 生存、960×560 双排，核对位置颜色、收起恢复、选色加倍和 42 毫秒结算淡入。未计玩家验收。

## CF5 综合回归与最终验收

- [x] **CF5.1 全量回归。** `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 并验 JAR、两款资源、协议、存档、可选隔离与美术记录。
- [x] **CF5.2 联调。** 多人重开、读条隐私、女仆与普通电脑，两款交互。四色牌对照无光影与 Photon、八席、重连、邻桌、切换并留图。
- [x] **CF5.3 审查与复验。** 含新增文件，修复后重测并复查。按候选分别记哈希、结果和限制。
- [x] **CF5.4 玩家最终验收。** 收女仆、退席后普通与补齐重开，传云落雷、多人报单、跳过留印、两款读条与提前点击、斗地主女仆及结算。按实际环境分别记录。

### CF5 自验记录

2026-12-28 · 本地基线 `55ef1b8`。按修复前的综合联调、审查发现、修复后的复测和候选包检查分别记录。未动正式服、共享目录或玩家光影配置。

- Forge 47.4.28、Java 17，双端 `cf5live01`（`-PwithMaid -I .local/cf5/mix.gradle`），仅非采样时段加速。四色牌两局、斗地主三局结算清电脑、混合不上榜。八席 2 真人＋2 女仆＋4 电脑各 7 张，TableB 断线清旧视图、重连归位同局同席恢复私牌，原房主退拒旧补齐、普通仅三席。斗地主同 CF1 离场、补齐、重坐和拒旧通过，未用收纳道具。缺 Patchouli 未阻断。
- 随机局没采到真人自动摸牌，`cf5live02`～`04` 固定四色牌种子 102，斗地主实际跟牌。对照同局窗口截图和解码（失焦可收起），本人 3 秒，对端无授权、按钮或自动条，公开 30/40 秒。
- 初次未移指针均等到 60 刻，保留四色牌首次移动保护，补移动后 `03` 摸牌/不要在 16/14 刻。斗地主整秒刷新会误拦点击，[MatchInput](../../../../src/main/java/dev/gameplat/common/client/doudizhu/MatchInput.java) 允许同桌局席、决策权限未变的按钮仅倒计时递减，管理确认仍要求完全一致。定向 45 项通过。`04` 15 刻摸牌，40→39 秒未重绘且令牌相同时 21 刻不要。
- [CF2 Mac](#cf2-自验记录)固定公开帧，普通及 Photon 低预设各 1 真人＋7 电脑。三档全程、开关重载、遮挡、邻桌和离席通过，4 场景 36 点状态相同。`run/automation/cf5/{plain,cycle,side,guest}/screenshots/` 40 张 1920×1120。双端 `run/trio/{a,b}/automation-cf5live01` 至 `04` 的 `screenshots/`，`01` B `reconnected.png`，`04` `pair0.png`、`pair1.png` 对照摸牌、不要。日志 `.local/cf5/`。
- 复查全部差异、[美术指南](../../../common/assets.md#两款游戏的个人读条)和同步清单。干净构建 1,105＋400。`python3 -B -m unittest discover -s scripts/assets -p 'test_verify_jar.py'` 8 项、`python3 -B scripts/assets/verify_jar.py` 和解包检查通过，764 类、255 资源、229 对语言键，无联调采样类。斗地主 v7 两端同升，房间 v9、四色牌 v23、存档未变。
- **本地候选。** CF5 留存副本在 `.local/delivery/cf5-bc12b10a6a50/pekora_game_plat-0.1.0-SNAPSHOT.jar`，与当时双端实测包一致。 `build/libs/pekora_game_plat-0.1.0-SNAPSHOT.jar` 共 3,991,832 字节，SHA-256 `bc12b10a6a507b823837f83da64216241fae10c7800e20c201c333651b7e0887`。在隔离目录 `run/automation/cf5/packaged` 用本机 `python3 -B .local/cf5/smoke.py` 启动 Forge 47.4.20 与 Java 17。两端只装这一份 JAR，三处指纹一致。TableA 连入后收到两张牌桌和椅子，退出后独立服正常存盘停服。此项只验证装包、连接与注册，不代替完整对局。
- **环境范围。** Mac 本地光影自验限于定制 Photon 低预设，Windows 由玩家另行复测。

### CF5.4 玩家最终验收

2026-12-28 · **玩家确认通过。** 使用 `./scripts/gradle17 --offline -Pplay -PwithMaid runClient` 进入简中 `Playground`，加载车万女仆，未开启光影。玩家反馈试玩未发现问题。退出日志确认所有维度均已存盘，内置服务器和客户端已关闭。Windows 开启光影后的结果另见 [CF5.2](#cf52-windows-光影复测)。

### CF5.2 Windows 光影复测

2026-12-28 · **玩家实测通过。** 玩家反馈，在 Windows 使用 4K 屏幕开启光影试玩未发现兼容问题。未单独核对这次的光影包版本、预设和游戏窗口尺寸。结合本地联调结果，CF 共 5 组 20/20 项通过。后续[雷暴观感调整讨论](../decisions.md#雷暴观感调整讨论)另行记录。

按要求提供上方已验证的本地候选 JAR。交付副本与 Forge 47.4.20 客户端、独立服测试所用文件逐字节一致，通过归档完整性和资源校验。未推送或更改正式服。
