# 公共平台验收记录

[返回目录](README.md)

- [x] Mac 已装 JDK 17，日常使用的默认 Java 仍是 21。Cursor 已有 Java 和 Gradle 扩展。
- [x] 确定用 Minecraft Java 版 1.20.1、Forge 47.4.28 和 Java 17 开发。
- [x] 写好[进度表](../../PROGRESS.md)和 [Agent 接手指南](../../AGENTS.md)。
- [x] 整理 [工程架构](architecture.md) 与 [玩法设计](gameplay.md)，确定首批游戏与陪玩顺序。
- [x] 已建立 Forge 工程，支持摆放桌椅、识别席位、准备、开局与房主转移。首次坐到配套椅子自动打开房间面板，Esc 收起，右键桌面重开。独立椅只入座。开局前可换座，普通成员准备后自动收起面板，房主负责开局。实际操作见[试玩桌椅](../games/color_cards/play.md#试玩桌椅)。
- [x] 开发客户端能进入单人世界，开发服务端和干净服务端都能启动并正常停服。

**Windows 已完成两次独立试玩。** Mac 负责自动回归。设备及版本验证边界见[兼容性指南](../compatibility/README.md#windows-试玩与整合包联调)。

本页保留各轮当时的版本与限制。平台优化按组倒序列出 [P7](#p7-综合回归与最终验收)、[P6](#p6-构建流程与临时文件管理)、[P5](#p5-动画时序事件与可复用特效)、[P4](#p4-固定场景实机截图与独立服联调工具)、[P3](#p3-公共界面输入与跨游戏交互规范)、[P2](#p2-桌型与座位布局) 和 [P1](#p1-游戏注册与公共逻辑解耦)。阶段 9 先列[综合联调](#阶段-9-第六组)和[玩家结论](#阶段-9-最终验收)，再按组倒序查实现证据。早期[首次试玩验收清单](#首次试玩验收清单)保留原勾选，阶段总进度见[进度表](../../PROGRESS.md)。

## P7 综合回归与最终验收

2026-12-28 · `feature/platform-optimization`，本轮起点 `5224e4b`。Mac、JDK 17、MC 1.20.1、Forge 47.4.28。本轮只用本机，保留全部测试证据与临时副本。

### P7.1 构建与固定机位

- [x] `python3 -B scripts/maintenance/verify.py fresh` 在新目录独立构建。见 `.local/checks/20261228-164814-b0327739/`。engine 405 项、根工程 1152 项实际执行，共 1557 项，无失败或跳过。JAR 的 SHA-256 为 `7f2be3a2e7c40d4e4786d7b4b5b673fed1b55c597e32cb93be1cb2bb573c6163`。
- [x] 构建与盘点 12 项、JAR 9 项、文档 15 项、场景与恢复 13 项、候选包 14 项，共 63 项。另跑 `python3 -B scripts/lan/test_sync.py` 本机模拟同步。日志在 `.local/p7/*-final.log`，未连接 Windows 或执行交付。
- [x] `python3 -B scripts/playtest/scenes.py both p701 --deal` 后追加 `--check` 复验。两款游戏各 7 张原图，核对房间、各自榜单、两帧发牌、决策、Esc 收起和原决策恢复。见 `run/automation/scenes/{color_cards,doudizhu}-p701/` 的原图、清单及同名日志。四色牌 391、903 毫秒分别落地 3、14 张，头像为 1/1/1、5/4/5。斗地主 510、1229 毫秒分别落地 0、2 批，头像从 0 到 9，发完各 17 张。两款都按落地更新。

### P7.2 独立服与三端

- [x] `python3 -B scripts/playtest/recovery.py p7both01` 后追加 `--check`。见 `run/trio/server/automation-p7both01/{first,restart}.log`。四色牌转盘在 1150 毫秒、13 张处重启，暂停值一致，恢复后到 21 张。旧操作者请求被拒，旧局 v1/v2、接替、拆桌补位和邻桌隔离通过。斗地主末手同一局重启前后三席均只入账一次。

- [x] [一服三端](development.md#本机三人联机测试)仅连接 `127.0.0.1:25566`。按 `-Ptrio -PtrioTest=<用例> -Ppair=server/a/b/c` 分角色运行，农民局各端另加 `-PtrioFarmers`。每轮同时开启一桌四色牌，三端检查两桌公开视图、本人手牌和两份榜单。比对首次入账、重复结算、再开一局、C 断线归位、全员离开后的停服和原世界重启。每轮重启前后的检查点一致，三人各自的 17 张手牌逐张一致，榜单不变。

| 用例 | 胜方 | TableA / TableB / TableC 积分变化 | 重启恢复的叫分余时 | 三端原图 |
| --- | --- | --- | --- | --- |
| `p7lord01` | 地主春天 | −2 / +4 / −2 | 17698 毫秒 | 20 |
| `p7farm01` | 农民反春 | −4 / +2 / +2 | 17650 毫秒 | 21 |

- [x] `p7wheel01` 使用 `-PtrioWheel`，按服、A、C、B 进入。C 重载资源并只读查房，观察准备、取消和再准备。普通转盘、闪电未中、转盘 +0 后命中、双批和末手 5 局通过，C 每局个人通道均为 0 包。双批 5 → 13 → 21 张，允许操作时剩余 29999 毫秒。随后 GF1 在隔离新局验证无权拒绝、让座、取消、超距撤权、旧确认失效、接替、归位和清空。三端各 31 张原图。

三端日志位于 `.local/p7/<用例>/`，原图在 `run/trio/<角色>/automation-<用例>/screenshots/`。仅本机临时启动脚本附加窗口检查，联调驱动、计分和牌局逻辑均沿用工程。含固定机位共 148 张，窗口、渲染目标和 PNG 都核对为 1920×1080，简中、GUI 3、FOV 70。逐张核验文件，查看固定机位全部画面及三端关键帧。测试服均正常保存退出。

### P7.3 分支审查

- [x] 按 Bugbot 流程在本地审查相对 `b540912` 的分支差异及本轮工作区。核查注册与会话读写、记账时点、座位和消息校验、输入焦点、榜单隔离、动画及报单去重、自动化目录边界、测试和文档。未发现需要修复的缺陷。未连接远程审查服务。
- [x] 三端退出后 `python3 -B scripts/maintenance/verify.py build` 增量构建，测试任务复用已有结果。见 `.local/checks/20261228-165727-a8a7b019/`。普通构建与 P7.1 独立构建 JAR 哈希一致，794 个类、255 份资源、231 对语言键，无场景、三端或临时窗口类。协议字段、存档版本和注册 ID 未改。
- [x] `python3 -B scripts/docs/check.py --compare 5224e4b` 核对 86 份文档、2572 处本地引用，0 个错误。`git diff --check b540912` 通过。

### P7.4 玩家最终体验

- [x] 2026-12-28，玩家确认已试玩四色牌和斗地主，均未发现问题，P7.4 验收通过。P7 共 4/4 项通过。
- 试玩版本为 `786fcfe`，与 P7.1 的 `5224e4b` 相比仅更新文档。Mac 使用 `./scripts/gradle17 --offline -I .local/p7/play-size.gradle -PwithMaid -Pplay runClient`，临时脚本只设置 1920×1080 启动参数。原世界 `Playground` 保留车万女仆和简体中文，由玩家操作。17:02:05 进入，17:10:59 退出，所有维度保存完成，进程正常结束。日志副本在 `.local/p7/p74-Playground-20261228-170205.log`。
- 本轮建议对照[跨游戏交互规范](gameplay.md#跨游戏交互规范)体验查榜、Esc、切焦、右键恢复、发牌音画与等待时左 Alt 的区别。玩家确认的是两款游戏的整体体验。P7.1 和 P7.2 的隐藏窗口、模拟输入和静音结果单独记录。
- 缺少 Patchouli 时车万女仆首次赠送手册的掉落表仍有加载错误，未阻止本次进服和试玩。本次验收不覆盖 Windows、真实整合包或面板服。

## P6 构建流程与临时文件管理

2026-12-28 · `feature/platform-optimization`，P6 余项基线 `be3f9a5`。Mac、JDK 17、MC 1.20.1、Forge 47.4.28。三项分别验收，3/3 通过。

| 分项 | 验证范围与证据 |
| --- | --- |
| P6.1 文档 | 沿用 [D1～D5](documentation_plan.md#d5-核对记录) 已通过的整理结果。新增维护工具仅在 Mac 源仓库使用，Windows 同步范围不扩大。 |
| P6.2 [离线构建验证](development.md#离线构建验证) | `python3 -B scripts/maintenance/verify.py fresh` 两次独立编译、测试及打包。每次 engine 405 项、根工程 1152 项，合计 1557 项均实际执行，通过且无跳过。日志和结果在 `.local/checks/` 下 `20261228-163417-m942ekpm`、`20261228-163610-5507fc78`。另跑 `engine`、`test`、`build`，正确标出未变更的测试，规则单测只统计 engine。 |
| P6.3 [临时文件管理](development.md#临时文件盘点与确认) | `python3 -B scripts/maintenance/storage.py --json` 只读列出 6 项，玩家确认两类后复核同一清单并执行一次。临时工程正反例覆盖占用、链接、固定保留、后续改动、损坏或不完整的证据、确认码与范围不符、重复执行和保留项。 |

**构建一致性**　两个隔离包与原有根 JAR 均为 4,051,201 字节，SHA-256 为 `7f2be3a2e7c40d4e4786d7b4b5b673fed1b55c597e32cb93be1cb2bb573c6163`，校验 794 个类、255 份资源与 231 对语言键。未修改游戏源码、运行配置、注册 ID、协议或存档格式。

**已执行的清理**　授权仅限本次，已用完。证据在 `.local/p6/` 的 `plan.json`、`rechecked.json`、`applied.json` 与 `after-final.json`。不复用旧确认码。

- 仅移除两款游戏 `p501` 的 `saves/Automation` 和第一份全量构建中与第二份相同的四个映射中间文件。共 60 个文件，57,923,169 逻辑字节。清理前后即时可用空间增加 58,011,648 字节，约 55.32 MiB。此数不扣除本轮新增的独立构建和校验记录，后者保留在本机。
- 对照 `run/`、`.local/`（排除本轮 `.local/p6/`）、`build/libs/` 和 `engine/build/libs/` 除目标外的 171,574 个文件及链接，内容摘要或链接目标变化为 0。复盘无候选。未触碰常驻试玩、模板、双人或三人存档、旧专项、交付件和实际共享。
- 两款 `p403` 五图及 `p501`、`p502` 七图共 38 张原图以 `--check` 只读复查通过。独立服 `python3 -B scripts/playtest/recovery.py p4both01 --check` 通过。未重新启动客户端或独立服。

**组末回归**　维护 12 项、JAR 9 项、文档 15 项、场景与恢复 13 项、候选交付 14 项，共 63 项通过，日志见 `.local/p6/*-final.log`。JDK 17 下 `python3 -B scripts/lan/test_sync.py` 临时副本通过，`python3 -B scripts/docs/check.py --compare be3f9a5` 复核入口。未实际交付、联网或测试 Windows。综合回归、独立服联调、审查与玩家验收在 [P7](../../DEVELOPMENT_PLAN.md#平台优化专项)。

## P5 动画时序、事件与可复用特效

2026-12-28 · `feature/platform-optimization`，基线 `39d0764`。Mac、Java 17、MC 1.20.1、Forge 47.4.28，3/3 项自动验证和固定机位对照通过。见[时序约定](architecture.md#动画时序与事件)与[固定场景](development.md#两款游戏固定场景)。组内日志在 `.local/p5/`，下列针对性测试有重叠。

| 分项 | 改动与验证 |
| --- | --- |
| P5.1 时钟与发牌 | `timing.log` 97 项通过。帧内桌面和 HUD 读同一时刻。四色牌逐张飞行 250 毫秒，按人数调节间隔。斗地主第 400、760、1120、1480 毫秒发出四批，各飞行 300 毫秒。核对边界前后、低帧率、局内计时、重连和换局。 |
| P5.2 事件延续与中断 | `refresh-before.log` 复现四色牌相同内容的新序号快照把 5 张飞牌截断为 0 张。修复后继续原进度，缺包则中断。`events.log` 131 项通过。两款发牌声跳过过期拍点，斗地主切段停止排队，保留已响尾音。组末复查把重复动画判定放到桌面更新处，清空声轨后不靠刷新重建。`audio-final.log` 107 项通过。 |
| P5.3 飞牌与报单 | `effect-prototype.log` 以不同帧间隔取样缓动、抛物线、落地和迟到观看，另复现换人旧提示。两款共用归一化曲线和报单事件，保留各自轨迹及触发条件，换人后旧事件失效。`effects-final.log` 399 项通过。根据下方实机对照同步头像余牌数，`./scripts/gradle17 --offline :test --tests 'dev.gameplat.common.client.*'` 通过 816 项，见 `rings.log`。 |

**实机对照**　执行 `python3 -B scripts/playtest/scenes.py both p501 --deal`，首次发现两款游戏发牌中头像均提前显示终值 7 或 17。改后换名 `p502` 重跑。两轮各有 14 张原图，简中、GUI 3、FOV 70，实际窗口、主渲染目标和 PNG 均为 1920×1080。证据在 `run/automation/scenes/` 两款游戏的同名日志、`screenshots/` 和 `captures.json`。

- 四色牌 `p502` 第 399 毫秒发出 8 张、落地 3 张，左上、右上、本人角标为 1、1、1，无报单金框。第 917 毫秒发出 19 张、落地 14 张，角标为 5、4、5。本人手牌保留落地前淡入，决策时为 7 张。
- 斗地主 `p502` 第 521 毫秒第一批在飞，三席均为 0。第 1247 毫秒第三批在飞，前两批落地，三席均为 9。叫地主时为 17 张。
- 两款均检查房间、榜单、决策、收起和恢复。与 P4 `p403` 的决策手牌和按钮一致，恢复保留同一决策窗口，均保存退出。`p501`、`p502` 加 `--deal --check`，`p403` 仅加 `--check`，全部只读复查通过。对照后斗地主只调整声轨去重与提取原动画延续判断，未改变绘制或发牌节拍。

**组末**　`./scripts/gradle17 --offline clean build` 通过，engine 405 项、根工程 1152 项，共 1557 项，失败和跳过均为 0。`python3 -B scripts/assets/verify_jar.py` 通过，另核对带场景参数的 JAR 未混入采样驱动。`python3 -B -m unittest scripts.playtest.tests.test_scenes scripts.playtest.tests.test_recovery` 通过 13 项，含漏采、计数越界、错序和时钟倒退。JDK 17 下 `python3 -B scripts/lan/test_sync.py` 临时副本验证通过。未改游戏规则、协议、存档或注册 ID。

**边界**　隐藏窗口、模拟输入、集成服、静音。音效触发、报单与替换路径由自动测试覆盖，未实听或实机复现死亡归位。未启动独立服、多客户端、Windows、整合包或常驻世界。综合联调与玩家手感仍在 [P7](../../DEVELOPMENT_PLAN.md#平台优化专项)。

## P4 固定场景、实机截图与独立服联调工具

2026-12-28 · `feature/platform-optimization`，基线 `3b7d328`。Mac、Java 17、MC 1.20.1、Forge 47.4.28，3/3 项自动验证通过。复现见[固定场景](development.md#两款游戏固定场景)和[本机独立服](development.md#本机三人联机测试)。

| 分项 | 实测与证据 |
| --- | --- |
| P4.1 固定场景 | `python3 -B scripts/playtest/scenes.py both p403`。两款游戏均在独立模板副本入座 2 号椅，服务端固定种子 20，补齐两名电脑。激活点击未误开榜单，按住 Esc 只关闭榜单，背包保持前台。关闭背包回到决策，收起后经过刷新仍未弹回，恢复后本人决策窗口编号不变。两个客户端均正常保存退出。 |
| P4.2 截图核验 | `run/automation/scenes/` 下 `color_cards-p403`、`doudizhu-p403` 各有同名日志、五张原图和校验清单。简中、GUI 3、FOV 70，窗口、主渲染目标、原图均为 1920×1080。逐张查看房间、榜单、决策、收起、恢复。四色牌显示实座与胜场榜，斗地主固定三行与净积分榜。两款均在收起后保留小手牌和恢复提示，恢复后分别可见出牌和叫地主按钮。原命令追加 `--check` 只读复查通过。 |
| P4.3 独立服 | `python3 -B scripts/playtest/recovery.py p4both01`。仅监听 `127.0.0.1:25566`，自动停服、重启和再次停服。对照 `run/trio/server/automation-p4both01/` 的 `first.log`、`restart.log` 与世界标记。四色牌同局 13 张、停针 1150 毫秒恢复，第二批到 21 张。接替后旧操作者失效，旧局 v1/v2、重放去重、拆桌与邻桌通过。斗地主两轮同局，三席均只入账一次。两轮保存所有维度，端口已释放，追加 `--check` 复查通过。 |

**调试与组末回归**　首轮 `color_cards-p401` 隐藏后未激活，驱动超时而 Gradle 返回成功。改为先模拟激活，并要求驱动通过与正常保存同时成立。`p402` 两端流程通过，但四色牌取到过渡帧。调整种子，等待本人决策展开并复核窗口编号，以上采用 `p403`。不复用旧副本。

- `python3 -B -m unittest scripts.playtest.tests.test_scenes scripts.playtest.tests.test_recovery` 通过 11 项，含坏图、缺图、额外图、清单不符、越界与复用目录、端口占用、超时停服、缺少标记与跨轮不一致。缺少 `-Pautomation`、非法场景名与重复启动已有副本均在启动前拒绝。组内日志在 `.local/p4/`。
- `./scripts/gradle17 --offline clean build` 通过。engine 405 项、根工程 1140 项，共 1545 项，失败和跳过均为 0。`python3 -B scripts/assets/verify_jar.py` 通过，另核对带场景参数的 JAR，未混入场景或联调类。无正式游戏代码、协议、存档格式与注册 ID 变更。
- `python3 -B scripts/docs/check.py` 核对链接和 Windows 副本范围。JDK 17 下 `python3 -B scripts/lan/test_sync.py` 在临时目录通过导出、安装、更新与拒绝异常副本等检查，未写实际共享。

**边界**　实际客户端和集成服采用隐藏窗口与模拟输入，固定桌椅、发牌、先手和操作节点，电脑外观及实时动画可能有差异。独立服使用测试席位。未验证实体键鼠、系统焦点、三客户端联网、Windows、整合包或玩家手感。[P7](../../DEVELOPMENT_PLAN.md#平台优化专项) 保留综合联调与人工验收。

## P3 公共界面、输入与跨游戏交互规范

2026-12-28 · `feature/platform-optimization`，基线 `6ed2b99`。[共用操作](gameplay.md#跨游戏交互规范)与[客户端实现](architecture.md#输入与联动) 3/3 项自动验证通过。Mac、Java 17、MC 1.20.1、Forge 47.4.28。定向记录在 `.local/p3/`，包含重叠用例。

| 分项 | 自动验证 |
| --- | --- |
| P3.1 焦点与分层退出 | `focus3.log` 96 项。接管时已按住的键、重复 Esc、激活点击、分层管理、拖选与清空、折叠和快捷键冲突。四色牌和斗地主的按键保护测试合入 [ScreenPressesTest](../../src/test/java/dev/gameplat/common/client/input/ScreenPressesTest.java)。 |
| P3.2 界面、HUD 和快捷键 | `display2.log` 174 项。前台优先、等待、本人决策与折叠、管理、结算、座位变化、回正和冲突视图。保留等待时四色牌仅查看、斗地主可预选的区别。 |
| P3.3 公共面板与榜单 | `board.log` 234 项。按维度、桌心、桌实例和玩法验证来源。同桌准备变化保留榜单，换桌、关闭、错通道或旧序号不接收。布局缩放与有效点击区域通过。`./scripts/gradle17 --offline -Ptrio -Ppair=a -PtrioTest=p3compile compileJava` 验证联调驱动能编译，未启动三端。 |

**客户端自动化**　复制 `run/automation/saves/Automation` 到专用副本，沿用本机已有的隐藏窗口工具。仅临时验证使用 `.local/p3/prepare.py`、`probe.gradle` 和 `live/P3Probe.java`。用新名字执行 `python3 -B .local/p3/prepare.py <测试名>`，再执行 `./scripts/gradle17 --offline -Pautomation -I .local/p3/probe.gradle -Pp3probe=<测试名> runClient`。测试名为 p3colors 或 p3poker 加数字。临时脚本不入库。首次启动配置时修正任务注册时机和运行目录，目录检查曾在加载世界前中止。首轮四色牌脚本只识别普通背包，改为检查容器界面后另起副本重跑。

- `p3colors02.log` 与 `p3poker01.log` 均记录 PASS、保存所有维度和正常退出。真实集成服和客户端，驱动调用入座与本桌恢复入口，向界面派发键鼠事件并模拟窗口焦点。在房间验证激活点击无效、查榜成功、按住 Esc 只关榜单。点补齐开局，背包保持前台，关背包后恢复决策。Esc 收起后等待超过一秒仍不重弹，恢复后按钮重新显示。
- `run/automation/cr3/p3colors02/screenshots/` 和 `run/automation/cr3/p3poker01/screenshots/` 各核对 room、board、decision、folded、restored 五张 PNG。简体中文、GUI 3、FOV 70，窗口、渲染缓冲区、十张原图均为 1920×1080。两款游戏分别显示胜场榜与净积分榜，收起后缩小手牌、计时和恢复提示保留，快捷栏重新可见。
- 此轮验证未覆盖实体键鼠、系统级焦点切换、真实右键射线、多人联机、Windows 或整合包。保留 [P7](../../DEVELOPMENT_PLAN.md#平台优化专项) 综合联调与玩家验收。

**组末**　`./scripts/gradle17 --offline clean build` 通过，engine 405 项、根工程 1140 项，共 1545 项，失败和跳过均为 0。`python3 -B scripts/assets/verify_jar.py` 通过。核对共用界面和两款游戏入口，JAR 无临时验证类和联调驱动，世界、网络公共包和引擎类未引用客户端。未改变协议、存档、注册 ID、素材和游戏规则。

## P2 桌型与座位布局

2026-12-28 · `feature/platform-optimization`，基线 `cb53ed3`。[桌型与座位布局](architecture.md#桌型与座位布局) 3/3 项自动验证通过。Mac、Java 17、MC 1.20.1、Forge 47.4.28。日志位于 `.local/p2/`。定向测试有重叠，不累加。

| 分项 | 验证与边界 |
| --- | --- |
| P2.1 椅号、人数与行动 | `order2.log` 148 项。椅号排列、缺椅、房主交接、四色牌正位夹角位、斗地主逆时针三席、面板和同步。拒绝未知游戏、越界和重复椅号。 |
| P2.2 占地和椅子归属 | `layout.log` 225 项。四个朝向、相邻桌选向、角椅归属、碰撞格、桌面投影、电脑与女仆。长方形仅用于验证旋转、椅位偏移和编号独立，未注册新桌。 |
| P2.3 房间、补位与恢复 | `room.log` 177 项。实椅限制、无效掩码、斗地主每个房主与缺椅组合、四色牌角位补齐、女仆留座、旧局和重开。另做下述独立服验证。 |

**双桌独立服**　限 `127.0.0.1:25566`，使用 `./scripts/gradle17 --offline -Ptrio -Ppair=server -PtrioTest=p2both -PtrioRecovery runServer --console=plain`。本次专用世界 `run/trio/server/automation-p2both` 已完成。复验换用未使用的测试名，首次到 `RESTART_READY` 输入 `stop`，同名重启至 `[W-20] PASS` 后再停服。两次均保存所有维度并正常退出。

- `both-1.log` 和 `both-2.log` 记录两桌各九格。四色牌八椅按 0、4、1、5、2、6、3、7 归桌。斗地主四把正椅归桌，四把角椅独立。逻辑席 0、1、2 重启后仍绑定椅号 0、1、3，终局三人各记一次。
- 四色牌转盘发牌在 1149 毫秒、13 张时暂停，重启后同局同进度，第二批到 21 张。原有旧局、接替和结算去重检查通过。先拆桌心再重摆，另从东北边格拆除。两次九格清空、角椅解除归属，邻桌四椅保留。再次重摆未带回旧局。

**组末**　`./scripts/gradle17 --offline clean build` 通过，engine 405 项、根工程 1134 项，共 1539 项，失败和跳过均为 0。检查 JAR 中布局、会话、桌椅资源与测试隔离，世界和引擎类无 MC 客户端依赖。网络格式、存档版本和注册 ID 不变。未启动客户端、Windows 或整合包，实机画面、多人体验与玩家验收留到 [P7](../../DEVELOPMENT_PLAN.md#平台优化专项)。

## P1 游戏注册与公共逻辑解耦

2026-12-28 · `feature/platform-optimization`，以 `b83c531` 为基线，按[内置游戏注册约定](architecture.md#2-注册与新增游戏)完成 3/3 项。Mac、Java 17、MC 1.20.1、Forge 47.4.28。日志目录 `.local/p1/`，以下定向测试包含在组末全量结果内。

| 分项 | 验证与边界 |
| --- | --- |
| P1.1 注册与房间 | `registration.log` 15 项。检查注册顺序、重复 ID、缺失或冲突绑定、未知游戏、准备和补齐资格。专属桌和通用椅的注册名不变。 |
| P1.2 开局、存档与结算 | 公共类型迁移后 1525 项。会话接入后 `session3.log` 定向 103 项，覆盖同阵容不同游戏、电脑与女仆、断线、错桌、坏档原文、旧局、重复开局及结果通知。三端驱动编译通过。固定牌序入口移至联调源码。 |
| P1.3 渲染与回归 | `renderers.log` 定向 43 项。按稳定 ID 选择两款渲染器，重建实例、未知 ID 无游戏图层、八席雷云和斗地主席前动画范围通过。只测实例和几何，没有绘制实机画面。 |

**独立服**　先用 `p1recovery` 单测四色牌重启，再按[重启恢复步骤](development.md#本机三人联机测试)以 `p1both` 新世界复测两款。两次使用 `./scripts/gradle17 --offline -Ptrio -Ppair=server -PtrioTest=p1both -PtrioRecovery runServer`，仅监听 `127.0.0.1:25566`。逻辑席位驱动实体桌，不连接客户端。两次均用 `stop` 正常保存退出。复跑另取新用例名。

- `both-1.log` 与 `both-2.log` 的四色牌局 `4caccf40-365b-4034-b7b0-2bcc2dbd269b` 重启前后均为 1149 ms、13 张，恢复后 21 张。护盾版 v1、v2 结算重开 v3、接替后旧操作失效、结算去重、拆桌重摆通过。
- 斗地主局 `a709c92b-3e43-47e7-b85f-b9589f8d0907` 在副桌模拟末手后未记账。原地重读补记，重启后同局仍暂停，三人各记一局，分数与末手一致。两张桌的战绩互不混入。

**组末**　`./scripts/gradle17 --offline clean build` 通过，engine 402 项、根工程 1127 项，共 1529 项，失败和跳过均为 0。核对 JAR 中两款会话、专属桌与椅资源、引擎和渲染注册，无联调驱动，公共世界、会话和规则类未引用客户端类。协议及存档格式未改。未做 Windows、整合包、客户端实机或玩家体验验收，综合联调和人工验收留在 [P7](../../DEVELOPMENT_PLAN.md#平台优化专项)。

## 阶段 9 第六组

2026-12-26 · [综合验收](ai_plan.md#第六组--综合验收) 覆盖 `feature/ai` 的六组工作区改动，共同基线为 `main` 的 `380fd2a`。统一使用 Mac、JDK 17、Minecraft 1.20.1、Forge 47.4.28。独立服仅监听 `127.0.0.1:25566`。本节真人席由简中客户端自动操作，玩家体验另记。

### 独立服与存档

| 检查 | 关键证据 |
| --- | --- |
| 9.4.1 全真人 | `ai6p1` 三端斗地主春天 +4 / −2 / −2，各收自己 17 张，旁桌两逻辑席四色牌只见公开数据。斗地主榜 3 人、四色牌榜 2 人，重送和重启不增记。`ai6cc1` 双端四色牌一胜一负。两款均原桌再开。 |
| 9.4.1 实时时钟 | 核对公开时钟及本人窗口。斗地主自然过牌 3,022、3,000、2,999 ms，点击 750 ms。四色牌自然等待 3,033、3,005、3,004 ms，点击 1,000 ms。 |
| 9.4.1 无女仆补齐 | `ai6mix1`、`ai6mix2` 覆盖真人 + 普通电脑，四色牌 1+1、1+3、2+2，斗地主 1+2、2+1。连点只开一次，双端核对局号、席位、手牌指纹与外观，旁观无私牌。回房释放电脑，保留房主，两榜不变。 |
| 9.4.1 旧全真人档 | `ai6oldp1`、`ai6oldc1`、`ai6olds1` 依次用停服副本 `w3p26` 斗地主 v1、`w3cc27` 转盘四色牌 v3、`buttonc26` 护盾四色牌 v2，核对区块快照、手牌、计时与榜单，静置 40 刻再停服重读。 |
| 9.4.2 女仆开局 | `ai6maid2` 用车万女仆 1.5.3，四名女仆，两位主人中一人离线。逐个核对选桌和步行路径，近桌满后转邻桌，每桌两名女仆已准备，无房主或牌局快照。真人入座后四色牌再补一电脑，斗地主直接开局。均结算再开，女仆留座、电脑离席、榜单不变。 |
| 9.4.2 坐姿与跟随 | `ai6maid1` 女仆陷椅、跟随远处主人传送。分设乘坐高度，寻座时限跟随。`maid-walk-8`、`maid-both`、`maid-hand-0-0`、`maid-hand-1-0` 显示默认模型坐在椅垫上，手牌和桌心可见。`ai6owner1` 邻桌主人起身后留座 90 刻，待命恢复两项原行为。 |
| 9.4.3 托管与接替 | `ai6p1` 断线归座再全员离开，重启前后叫地主余 17,600 ms，到齐恢复。`ai6mix2` 两款均让 TableB 实际断线，5 秒后托管，重连并坐回原椅才恢复控制。`ai6mix3` 先开 B，前台 A 的 `managed1`、`managed3` 图有原头像及「托管」。[四色牌](../../src/test/java/dev/gameplat/common/game/colorcards/stats/ColorCardsHandoffTest.java)、[斗地主](../../src/test/java/dev/gameplat/common/game/doudizhu/stats/DoudizhuHandoffTest.java) 快照副本核对正式接替、旧操作与私牌权限失效、按最后绑定计分和去重，队伍判定可控。 |
| 9.4.3 区块 | `ai6chunk1` 卸载 (64,64)、(65,64) 释放原对象，连续 30 刻未加载，重载观察 50 刻。桌号、局号、两女仆、乘坐实体、三手牌和剩余 1,998 ms 不变，未补位。 |
| 9.4.3 移除依赖与拆桌 | `ai6recover1` 复制 `maid5smoke3` 暂停的斗地主档，卸女仆后可读。缺椅禁恢复，补椅后旧确认失效，新确认只替一次，手牌和时钟不变。v3 转 v2 重读，拆桌释放席位，两榜空。 |

**复验边界**　服务端 `./scripts/gradle17 --offline -Ptrio -PtrioTest=<用例> -Ppair=server runServer`，客户端 a、b、c 用 `runClient`，双端四色牌加 `-PtrioColors`。新编号仅用 `run/trio/<角色>/automation-<用例>` 标记世界或隔离副本。其余用例加 `-I .local/ai6/<用例类型>.gradle`（`mix6`、`maid`、`owner`、`chunk`、`recover`、`old`），按需 `-PwithMaid`。临时驱动、世界、`.local/ai6` 日志与客户端 `screenshots` 仅留本机。混合局核对初始界面和托管后，每刻前移决策起点 2,900 ms，未验真实节奏。

### 构建与审查

**9.4.4 自动通过。** 两端须同版，房间 v8、四色牌 v20、斗地主 v5。按四色牌、斗地主顺序，全真人新档 v3/v1，含普通电脑 v4/v2，含实体女仆 v5/v3。31 次客户端和独立服启动均正常退出。

**六组本地构建**　各组执行 `./scripts/gradle17 --offline clean build --rerun-tasks --continue`、`python3 -B scripts/assets/verify_jar.py` 和 `shasum -a 256 build/libs/*.jar`，核对 `build/libs/pekora_game_plat-0.1.0-SNAPSHOT.jar`。专项与全量有重叠。全量无失败、错误或跳过，包内无临时驱动。下列为历史 SHA-256。

| 组 | 专项通过 | 全量（引擎 + 根工程） | 类 / 资源 / 双语键对 | SHA-256 |
| --- | ---: | --- | --- | --- |
| 一 | 46 | 357 + 719 = 1,076（+27） | 562 / 201 / 220 | `496d327c0535c0c5395c35b6582dc8b17f381b2fbb03b0d8f7c2f3a40ca50eb5` |
| 二 | 82 | 389 + 729 = 1,118（+42） | 577 / 201 / 220 | `06c3d9c02fbb230b3af16c25e7a64048d177123acfb765b78f14009de0b57041` |
| 三 | 397 | 392 + 753 = 1,145（+27） | 588 / 201 / 223 | `6918df45a87ae3f50a5114b96f72d9cea8f32ae5c306953a040d93d7e54653ed` |
| 四 | 285 | 393 + 778 = 1,171（+26） | 594 / 201 / 225 | `2a0a178cfa1f0ed8c2a75054f6089310acdaf9672bde699809dd3a46057c734b` |
| 五 | 314 | 398 + 815 = 1,213（+42） | 603 / 201 / 231 | `08b956a66369a8a84adef58725700716b2ae8f09da803378950bda224cd404a0` |
| 六 | 43 + 155 = 198 | 398 + 817 = 1,215（两款各增一项跨重启接替） | 605 / 201 / 231 | `dfa9ba2cae6e50924638a7fae692b07f647f6bb0066e63238910e587256711ec` |
| 试玩调整后 | 29 | 398 + 820 = 1,218 | 609 / 201 / 231 | `1ec5a67d2b3fca206f9c3f455413c1f3dadb56cc60139129f5fcb84855e86d91` |

第六组调整前仅 `forge.compat.maid` 的 3 个类引用女仆，无模组本体或嵌套 JAR。本地 Bugbot 审查 103 个跟踪、67 个新增文件，覆盖权限、策略、私牌、归座冲突、存档战绩、依赖、界面和测试，未见遗留缺陷。`git diff --check`、新增空白、链接和 Windows 同步清单通过。

### 阶段 9 玩家试玩

2026-12-26 · 同一工作区的简中 `Playground`。

- **9.3.4 通过**　`./scripts/gradle17 --offline -Pplay runClient` 试玩普通电脑，玩家未发现问题，未逐报局数、七种外观或拆桌。
- **9.4.4 首轮**　保存退出并备份，加 `-PwithMaid` 在原世界启用女仆 1.5.3。体验寻座留位、混合开局、坐姿遮挡、换工作接替及结算留座。玩家提两项显示调整，其余正常，未逐报场景。

2026-12-27 00:01 保存全部维度退出。两款结算只对已识别电脑显示本地化物种名，局内前缀保留。准备房按 UUID 显示当前女仆头部，取不到则保留文字。协议、存档不变。全量发现 `TabletopExtension` 越层引用客户端，注册移至 `forge.client.SeatRendererRegistration`，仅加载女仆时启用。

`-PwithMaid -I .local/ai6/faces.gradle` 本地 29 项检查含 `MaidHeadProbeTest`，用丰聪耳神子、博丽灵梦、琪露诺核对 12/16 两档正脸顶点、纹理和共享姿态，另核对缩放、同名席位、七种物种和分包。默认全量 1,218 项，女仆引用只新增客户端 `MaidRoomPortrait`，无本体、嵌套包或探针。未重开游戏或重跑独立服，发饰遮挡、头像和结算待玩家复看。

**推送前复核**　Bugbot 本地复查基线归档与 174 个文件（新增 70），无阻塞。再过 29 项、1,218 项、JAR、协议、链接与 Windows 清单，散列同表末行。开发环境未装 Patchouli，首次赠书表缺 `patchouli:guide_book`。`ai6p1` 的 C 退出有一次 OpenAL 停止音源错误。未测真实 FTB Teams、完整整合包、Windows 或面板服，阶段 7 另计。

## 阶段 9 最终验收

2026-12-27 · 玩家确认 9.4.4 已无问题。结合[前次试玩与调整记录](#阶段-9-玩家试玩)，女仆在准备房间显示头像，四色牌与斗地主结算中的普通电脑只显示物种名，不带 CPU 前缀。勾选 9.4.4、9.4 和阶段 9，[六组计划](ai_plan.md)共 26/26 项通过。本次只记录玩家确认，未新增独立服、整合包或面板服测试。

**原试玩世界**　再次启动已装女仆的 `Playground` 时保留 `-PwithMaid`，不要直接移除模组。启用前的本机备份为 `.local/ai6/backups/pre-maid-rh8VhnAc/Playground`。

## 阶段 9 第五组

2026-12-26 · [可选女仆联动](ai_plan.md#第五组--可选女仆联动) 9.3.5～9.3.9 自动通过。[两端调查](../compatibility/sword_and_kingdom.md) 未找到女仆，核验 [Touhou Little Maid 1.5.3 Forge 1.20.1](https://modrinth.com/mod/R0bDWFAW/version/g1SKoGQJ) 文件与源码后测试。`@LittleMaidExtension` 经 `ILittleMaid.addMaidTask` 注册 `IMaidTask`，切工作沿用 `MaidTaskMessage` 的服务端 `isOwnedBy`。无依赖入口见[本地开发](development.md#可选女仆联动)。协议同第六组。

| 项目 | 证据 |
| --- | --- |
| 9.3.5 依赖 | 无女仆时 TableA 进独立服。有女仆时两端加载并注册「桌游陪玩」。修正开发环境 Mixin 找不到方法，仅 `-PwithMaid` 开启映射。 |
| 9.3.6 寻座 | [选座用例](../../src/test/java/dev/gameplat/common/world/maid/MaidNavigationTest.java) 验 8 格与超界、近桌近椅、不可达重选和不占位。独立服测主人离线、同主与异主抢座。双桌距 6 格，主人坐邻桌，起身后女仆守座 90 刻，含 61 刻冷却。 |
| 9.3.7 留座 | [准备房测试](../../engine/src/test/java/dev/gameplat/engine/room/MaidRoomTest.java) 验两款全椅位、真人房主进出、拆补预留椅。独立服斗地主三椅三女仆最多两名准备，无房主或快照，换工作候补入座。 |
| 9.3.8 参局 | [四色牌](../../src/test/java/dev/gameplat/common/game/colorcards/session/ColorCardsMaidSessionTest.java)、[斗地主](../../src/test/java/dev/gameplat/common/game/doudizhu/session/DoudizhuMaidSessionTest.java) 验本席私牌、策略与计时、主人离线、直接或补齐开局、在途不占席和混合局不记分。FTB Teams 改为仅查真人 UUID，含掉线托管。 |
| 9.3.9 替补 | [实椅与在座状态](../../src/test/java/dev/gameplat/common/world/table/TableMaidPresenceTest.java) 验缺椅不补、同刻重挂、延迟加载、过期与重复确认、手牌和时钟。四色牌 v5 / 斗地主 v3 拦重复身份、错位、非法外观与四色牌超长姓名，坏档保留。 |

修复桌心卸载后二次清座和载具先卸载误补。首次重启三名原女仆恢复、两名入座。再启首刻两乘坐实体 UUID 与停服前一致，连续 40 刻两名在座、一名空闲。两名女仆与模拟真人开斗地主，模拟真人离线后暂停，重载局号、女仆、椅位与暂停状态一致。换工作仅补一名苦力怕电脑，切回不重占。

`noMaid5`、`maid5smoke3`、`maid5owner1` 用标记世界与临时驱动，带女仆时开动物生成。`ai5compile` 三端 `compileJava` 通过，联调编译目录会使 JAR 校验误报缺类，换回默认编译核验通过、指纹不变，仅兼容包引用女仆。专项 314、全量 1,213 项，见[构建表](#构建与审查)。缺 Patchouli 可能影响 `grant_book_on_first_join`，未影响入座重载。队伍用可控判定，9.3.4 当时暂缓，整局、遮挡、卸模组副本与全组合留[第六组](ai_plan.md#第六组--综合验收)。

## 阶段 9 第四组

2026-12-26 · [真人掉线与控制权恢复](ai_plan.md#第四组--真人掉线与控制权恢复) 9.1.5～9.1.7 自动通过。房间 v7、四色牌 v19、斗地主 v4，两端严格匹配。

- **9.1.5**　[四色牌会话](../../src/test/java/dev/gameplat/common/game/colorcards/session/ColorCardsDisconnectTest.java)、[斗地主会话](../../src/test/java/dev/gameplat/common/game/doudizhu/session/DoudizhuDisconnectTest.java) 及[登录与离场事件](../../src/main/java/dev/gameplat/forge/event/SeatEvents.java) 核对 4,999 ms 重连、满 5 秒、暂离、让座、全员离开、死亡和切维度。收起、背包和聊天不报离线。[四色牌收包](../../src/test/java/dev/gameplat/common/game/colorcards/sync/RecipientPrivacyTest.java)、[斗地主收包](../../src/test/java/dev/gameplat/common/game/doudizhu/sync/DoudizhuNetworkTest.java) 确认托管保留原身份，坐回前无私牌，同队仅见公开信息。[标牌布局](../../src/test/java/dev/gameplat/common/client/ring/RingFaceTest.java) 覆盖 2～4 席、双向、三档 GUI 和字宽。
- **9.1.6**　[两款桌子存读档](../../src/test/java/dev/gameplat/common/world/table/DisconnectStorageTest.java) 验分席累计、暂停重载、托管、拆补椅和坏档保留。统一规则采样时刻，存档跨 5 秒或同刻超时均先走原超时，无解只等一次 3 秒。满 5 秒先登录仍须归座，归座或接替撤销旧控制、保留已选，终局唯一回归者也能恢复。仅查已加载且朝向正确的椅，缺椅保留绑定并提示，不发托管生物外观。
- **9.1.7**　[四色牌战绩](../../src/test/java/dev/gameplat/common/game/colorcards/stats/ComputerAccountingTest.java)、[斗地主战绩](../../src/test/java/dev/gameplat/common/game/doudizhu/stats/DoudizhuAccountingTest.java) 验证全真人局托管席归原玩家，正式接替后归最后一位，空席和混合局不记，重读重送去重。

专项 285、全量 1,171 项，`ai4compile` 通过。未开游戏或独立服，队伍权限用可控判定，未实看标牌和皮肤回退。9.3.4 当时暂缓，真实断线、补椅、重载与整局留[第六组](ai_plan.md#第六组--综合验收)。

## 阶段 9 第三组

2026-12-26 · [普通电脑开局与战绩](ai_plan.md#第三组--普通电脑开局与战绩) 9.3.1～9.3.3 自动通过。无女仆，房间 v7、四色牌 v18、斗地主 v3 同版联机。

- **9.3.1**　[请求和人数校验](../../src/test/java/dev/gameplat/common/world/room/DoudizhuRoomTest.java)、[双按钮](../../src/test/java/dev/gameplat/common/client/room/RoomPanelTest.java) 和[补位阵容](../../src/test/java/dev/gameplat/common/world/table/MatchLineupTest.java) 验普通或补齐开局、人数准备不足、争座、缺椅缺号、旧请求、连点和斗地主四椅三席。失败不留临时成员。
- **9.3.2**　[两款会话](../../src/test/java/dev/gameplat/common/world/table/TableComputerSessionTest.java) 覆盖全员离开、暂停读档与余时、补椅、同刻换缺椅、无椅手动继续及坏档保护。混合档四色牌 v4 / 斗地主 v2，全真人仍 v3/v1。[模型测试](../../src/test/java/dev/gameplat/common/client/computer/ComputerModelTest.java) 验 7 种 × 4 向 × 32 采样共 896 组及跨桌复用。实机七种可辨，左侧局部与头像重叠，未挡桌心、手牌或按钮。
- **9.3.3**　[四色牌](../../src/test/java/dev/gameplat/common/game/colorcards/stats/ComputerAccountingTest.java) 同桌混合、全真人、混合逐局重载，仅中间一局入账。[斗地主](../../src/test/java/dev/gameplat/common/game/doudizhu/stats/DoudizhuAccountingTest.java) 末手和重载后胜者、分值与公共倍数一致。混合局不进主账或待补队列，全真人按 ID 去重，保留榜单入口、不提示资格。
- **9.3.4**　单人两椅、四椅四色牌和三至四椅斗地主检查补齐、思考节奏、遮挡、回房重开与拆桌。后续[玩家已确认通过](#阶段-9-玩家试玩)，未逐项回报。

`-Pautomation runClient` 仅在 `run/automation/saves/Automation` 点击「补齐并开局」，一个客户端分别加 1、3 名电脑玩四色牌，加 2 名电脑玩斗地主，三桌结算只留真人房主，战绩不变，再开拆桌释放席位。真人席等超时，观察后加速，不验手感。两次分发间连推五步会发已结束的转盘动画，触发校验。逐刻分发通过后补[延迟分发测试](../../src/test/java/dev/gameplat/common/game/colorcards/sync/TabletopDispatchTest.java)，过期转盘与汽水只发当前桌面，五步复测通过。截图发现随机玩家皮肤回退，改[生物头像](assets.md#普通电脑外观) 后通过。

`-Ptrio -PtrioTest=ai3local1 -Ppair=server/a/b` 中 B 准备、A 连点，每款只开一局。两端与服务端均见四色牌 1 号僵尸和 3 号狼、斗地主 1 号僵尸。仅验开局同步，未跑独立服整局与重启。`ai3compile` 通过，专项 397、全量 1,145 项。未用常驻世界、整合包或面板服。

## 阶段 9 第二组

2026-12-26 · [两款游戏的本地策略](ai_plan.md#第二组--两款游戏的本地策略) 9.2.1～9.2.6 自动通过。沿用第一组时钟、视图、合法性、协议和存档。

- **9.2.1**　[策略牌例](../../engine/src/test/java/dev/gameplat/engine/games/colorcards/ai/ColorCardsStrategyTest.java) 验有牌必出、保顺、同点连出、清空、选色、报单拦截、反转奖励和末手转盘，可靠拦截优先于随机罚摸。
- **9.2.2**　[会话测试](../../src/test/java/dev/gameplat/common/game/colorcards/session/ColorCardsStrategySessionTest.java) 验汽水新摸反转反制普通摸二，旧版留盾与末盾胜。三版摸空仅让一次。因完整牌组含万能牌，僵局用构造档恢复前席空过数验末席判平。
- **9.2.3**　[牌力对照](../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/ai/PokerBiddingTest.java) 覆盖分组、散牌、大牌、倍数、回抢和亮底后分别评估，两轮无人叫强制局跳过加倍。
- **9.2.4**　[合法候选](../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/ai/PlayChoicesTest.java) 对照小手牌穷举 14 型和 20 张跟牌。[出牌测试](../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/ai/PokerPlayTest.java) 验三组牌例、让队友、必要时压队友、送单送对、拆炸收尾与公开记牌。修复队友出 666、地主明余 777 时保炸误让，补明底 775、余四张可能成炸、明底已出及缺 10 的 4～9 加 J 与完整 4～10 保顺对照。
- **9.2.5**　[控制权与加倍](../../src/test/java/dev/gameplat/common/game/doudizhu/session/DoudizhuStrategyTest.java) 保留已叫已加倍，代打放弃未表态的叫抢、回抢及加倍。普通与代打共用出牌策略，含炸弹与王炸。未触发真实断线。
- **9.2.6**　固定本席、公开信息和策略种子，换他人手牌、[暗底和等待时间](../../src/test/java/dev/gameplat/common/game/doudizhu/session/DoudizhuControlTest.java)、牌堆、隐藏转盘、汽水判色与未公开加倍，输入及意图不变。两农民分别验队友与地主暗牌互换。

可控时钟下 600 局均按时推进，无解沿用规则时钟，拒绝立即报种子和步骤。奇数种子一席代打，结果仅作覆盖证据。

- [四色牌 360 局](../../src/test/java/dev/gameplat/common/game/colorcards/session/ColorCardsStrategyMatchTest.java) 覆盖 v1～v3，每版 2～4 人各用种子 0～39，策略流 `910000 + 种子`。转盘版触发 117 次，旧版 0 次。
- [斗地主 240 局](../../src/test/java/dev/gameplat/common/game/doudizhu/session/DoudizhuStrategyMatchTest.java) 用种子 0～239，策略流 `920000 + 种子`。三席均当过地主，地主胜 166、农民胜 74，强制 18、抢地主 35、加倍 74 局，核对 54 张、零和与单次结算。

专项 82、全量 1,118 项。未开客户端或独立服，单人补齐、外观和混合记账留[第三组](ai_plan.md#第三组--普通电脑开局与战绩)。

## 阶段 9 第一组

2026-12-26 · [公共控制与计时](ai_plan.md#第一组--公共控制与计时) 9.1.1～9.1.4 自动通过。可控时钟与测试策略，未动真人入口、协议或存档。

- **9.1.1**　[引擎测试](../../engine/src/test/java/dev/gameplat/engine/control/SeatControlsTest.java) 分开逻辑席、参赛者和可选实体，电脑无连接可提交。补恢复和让座权限，结算保留操作来源，防策略释放后原连接重获私牌。电脑接手期间原人不能操作、看牌、让座或恢复。
- **9.1.2**　[四色牌会话](../../src/test/java/dev/gameplat/common/game/colorcards/session/ColorCardsControlTest.java) 与[斗地主会话](../../src/test/java/dev/gameplat/common/game/doudizhu/session/DoudizhuControlTest.java) 验隐藏结果、对手牌与暗底不影响本席输入。到点才生成输入，拒错桌、错局、越席、重复和迟到。
- **9.1.3**　两电脑加倍各等 2 秒，等真人才揭晓。王炸直接再领等 2 秒，无解只等 3 秒。四色牌核对独立选色、末手直胜、双人反转、两版旧盾、转盘 2 秒、停针 1.5 秒和汽水两段结束再计时。
- **9.1.4**　[牌桌生命周期](../../src/test/java/dev/gameplat/common/world/table/SeatControlLifecycleTest.java) 验同桌同局重载、原址新局、暂停冻结、按已用时间恢复、换人撤销和唯一结算。有效接手时间不足立即执行，截止由原规则处理。

专项 46、全量 1,076 项。未开客户端或独立服，正式策略从 [9.2.1](ai_plan.md#第二组--两款游戏的本地策略) 开始验证。

## 两款游戏计时专项

2026-12-26 · 玩家确认实玩两款均无问题，T4.2 通过，[四组任务](../../DEVELOPMENT_PLAN.md#两款游戏计时专项) 共 8/8 项，阶段 8、9 另计。Mac、JDK 17、Minecraft 1.20.1、Forge 47.4.28，真人时限不变。仅做[本机隔离联调](development.md#两款游戏的自动操作联调)，未换整合包、共享包或面板服。

下列均为历史实现，按时间倒序。三版均用脚本操作真实客户端，实机手感由玩家另验。斗地主三端公开 40 秒，地主春天 +4、−2、−2，核对双桌结算、重送或重启去重、原桌重开与恢复。四色牌双端公开 30 秒，结算重开通过。截图在 `run/trio/<角色>/automation-<用例名>/screenshots/`。各轮进程已退出。

**本地历史包**　`./scripts/gradle17 --offline clean build --continue` 和 `python3 -B scripts/assets/verify_jar.py` 通过。无失败、错误、跳过或联调驱动。四色牌 v16、斗地主 v3，两端同版。

| 方案 | 引擎 + 根工程 | 类 / 资源 / 双语键对 | 字节 | SHA-256 |
| --- | --- | --- | ---: | --- |
| 按钮版显示修复后 | 317 + 657 = 974 | JAR 校验通过 | 1,549,875 | `0a0bbe1fcba8dbc8a1faae330f622744134bfb52acb506d8aab06bcb43888d33` |
| 按钮版联调 | 315 + 654 = 969 | 524 / 200 / 216 | 1,549,097 | `94b8c44a00f7a162f22566a879f2a76f2a2dd782263b210521adbf05bc8b9991` |
| 3 秒只读 | 314 + 652 = 966 | 525 / 200 / 217 | 1,551,315 | `73720de7231452b3f21190ca9ca323164cf6ebd21b2e88cc2b86e7329884adf6` |
| 4 秒提前确认，两次构建一致 | 313 + 650 = 963 | 525 / 200 / 218 | 1,550,532 | `756b5db1421c95aa4dc3c7aa5194f5974ede1c5490d593d49205a1bc7158d365` |

### 当前规则 · 动作按钮与 3 秒进度条

> 标题指专项验收时的实现。后续 CF4 调整读条位置，CR2 增加公开跳过确认。现行规则见[自动操作与公开展示](gameplay.md#自动操作与公开展示)。

- **T1**　[自动过牌测试](../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/round/AutomaticPassTest.java) 验无解、点击、超时、炸弹、王炸及收尾。普通牌后两席无解且不点，依次在第 4、7 秒过牌。旧档按当前席余时续计，最多再等 3 秒。
- **T2**　[自动操作测试](../../engine/src/test/java/dev/gameplat/engine/games/colorcards/AutomaticActionTest.java) 与[连续惩罚同步](../../src/test/java/dev/gameplat/common/game/colorcards/sync/ImmediatePenaltySyncTest.java) 核对摸牌、空过、奖励、连续无解分别点击或到期、跨洗牌及汽水罚摸后重获 15 秒反制。
- **T3**　[斗地主实际收包](../../src/test/java/dev/gameplat/common/game/doudizhu/session/DoudizhuAutoPassSyncTest.java)、[四色牌实际收包](../../src/test/java/dev/gameplat/common/game/colorcards/sync/RecipientPrivacyTest.java) 验换暗牌后公开视图一致。本人单按钮和 3 秒进度条，验查看键、预选、收起、指针切换及连点。
- **T4**　旧快照与 NBT 副本验王炸余 2.5 秒、已处理摸牌和罚摸不重播，覆盖 2,999/3,000 ms、清档、断线、归座、暂停和接替。未动玩家存档。

`buttond26` 的[三端自动回归](development.md#三端自动回归) 中，C 在窗口 54 的 `AUTO_PASS.png` 只见「不要」与本人进度条，点击后服务端在开窗 651 ms 执行。窗口 15、55 自动过牌用 3,016、3,020 ms，重启叫地主余 17,748 ms。

`buttonc26` 种子 136910，A 等 3,013 ms 摸牌，B 紧接 852 ms 点「摸牌」，各仅变一张。两端公开余时 29,986、29,999 ms，另两次自动摸牌 3,002、3,019 ms。B 的 `DRAW.png` 为对手正常圆环，`DRAW_NEXT.png` 为本人单按钮和进度条。

**推送前修复**　补 `blocked`、`same_turn` 旧档恢复。两测试复现双人反转和放弃同批到达残留奖励，修后通过。另修本人自动窗口到期至服务端推进间读条回跳，核对他人、旁观和暂停。974 项通过，前述联调为修复前的 969 项版，显示修复当时未复测实机。

### 历史验证 · 3 秒只读倒计时

单按钮前的[隔离联调步骤](development.md#两款游戏的自动操作联调)。三个测试仍走旧窗口，改验无按钮、不能创建请求、被拒无公共事件，整局由服务端时钟推进。

- `pass3a26` 三端 7 次自动过牌，首两席各 3,000 ms，逐刻采样 2,999～3,000 ms。有解可点「不要」。B 的 `screenshots/AUTO_PASS.png` 仅本人倒计时，无按钮或查看键提示。断线归座、全员离开暂停与重启通过，叫地主余 17,798 ms。
- `draw3a26` 种子 136910，双端连续摸牌 3,010、3,000 ms，另两次 3,004、3,046 ms。前两窗公开余时 29,989、29,999 ms。可环顾，查看无操作权限。B 的 `screenshots/DRAW.png` 为对手回合，`DRAW_NEXT.png` 仅本人 3 秒提示。

### 历史验证 · 4 秒与提前确认

原 T1.1～T4.1 共 7 项通过，T4.2 当时待体验。`timings26` 副桌驱动误把自动摸牌当必出数字牌，测试服报错退出，修正驱动后用新世界复跑。

| 用例 | 实测 |
| --- | --- |
| `-Ptrio -PtrioTest=timingb26 -Ppair=server/a/b/c` | 18:40:30 地主出牌，31、35 秒先后 `WAIT_PASS`，39 秒再领。后续两席均提前确认，C 留 `AUTO_PASS.png`。核对 C 重连、全员离开暂停，`stop` 后原目录重启，叫地主余 17,750 ms，三端归位 `PASS`。 |
| `timingcc26` | 种子 683，窗口 9 等 4,035 ms，14、16 提前确认 898、893 ms。 |
| `-Ptrio -PtrioColors -PtrioTest=ccnext26 -Ppair=server/a/b` | 种子 136910，窗口 3 的 A 等 4,008 ms，窗口 4 的 B 紧接 800 ms 确认，后两次 688、683 ms。 |
| `ccscreen26` | 同牌序，A 等 4,026 ms，B 用 1,000 ms 确认。B 的 `DRAW.png` 只见对手圆环，`DRAW_NEXT.png` 提示 4 秒摸牌和左 Alt 提前确认。 |

## 开发环境验证 · 2026-12-16

Mac、JDK 17 离线。已退出的 Check211 各复制到 `run/play/saves/Playground`、`run/automation/saves/Automation`，约 40 MB，保留 `run/client`。两个中文创造世界同时运行，测试端退出不影响试玩端。试玩端重载读到新资源，本机 JDI 同进程把临时方法返回值从 1 改为 2 生效。两端退出，普通构建和试玩快照无验证类。

脚本未手点 Cursor 附加或按 F3 + T，未验 Windows、数据包重载或业务类热替换。见[固定试玩与热更新](development.md#固定试玩与热更新)。

## 阶段 1 验证记录

macOS 15.5 ARM64、Gradle 8.8、ForgeGradle 6.0.42，官方 Forge 1.20.1-47.4.28 MDK 的 SHA-1 `eee9145e892bb5ca5fe72323bd81c8522c53417f`。终端和 Cursor 任务用 `scripts/gradle17`，导入由 `.vscode/settings.json` 指向 JDK 17，实测项目 JVM 17.0.21.1、系统默认 21.0.7。用户确认本人接受 EULA，`run/server/eula.txt`、`.local/server/eula.txt` 均为 `eula=true`。

| 版本 | 构建与启动 |
| --- | --- |
| `game_plat` · Game Plat | `./scripts/gradle17 build` 与 22:22 的 `--rerun-tasks` 通过，两项标识测试通过。`build/libs/game_plat-0.1.0-SNAPSHOT.jar` 3,281 字节，含 GamePlat、GameId、mods.toml、pack.mcmeta。两次 SHA-256 `e5ee84d681c15994b540f71c683fe664587fa51b4e1e3272bb8ac2941c7f5a41`。 |
| 旧 ID 实机 | 干净服仅加载该包到 Done 并正常停服，见 `.local/server/final.log`。开发客户端列表显示 Game Plat 0.1.0-SNAPSHOT、3 mods loaded，新单人世界保存退出。`build.gradle` 补控制台转发后开发服 `Done (2.389s)`，`stop` 退出码 0。 |
| 23:05 改名 | `pekora_game_plat` · Pekora Game Plat，`build/libs/pekora_game_plat-0.1.0-SNAPSHOT.jar` 3,307 字节，两次构建 SHA-256 `e40391f132c3262674e3f82d8afefce7d352e54b8f941dcf130936b604912870`。核对新 modId、displayName和开发服启动保存。阶段 2、3 开发客户端以新 ID 验桌椅房间。 |

开发客户端起初因缓存 zip 坏、下载超时、连上已删 `.local/gradle-8.8` 的旧守护进程而三次失败。前两次重试恢复，第三次结束空闲进程解决，见 `.local/client*.log`。干净服仅测旧 ID，未验干净 Forge 客户端加载发布包或从 Cursor 任务菜单手点启动。

## 阶段 2 验证记录

2026-12-16 · Mac、Java 17、Forge 47.4.28。开发客户端隔离副本与集成服务端自动检查通过。各项离线构建及 JAR 校验通过，无临时类。未测独立服多人、入座、正式对局与快照。

| 项目 | 关键检查 |
| --- | --- |
| 2.1.1 | 创造「功能方块」页数字键换入，客户端方块与物品 ID 匹配，服务端前两格各 64 个 `color_cards_table`、`game_chair`。当时模型未加。 |
| 2.1.2 | 更正副本位置后脚本直接放块，验「四色牌桌」「桌游椅」、图标与模型。桌高 15/16、椅高 10/16，各 54、36 面用原版橡木纹理，包内 8 资源。图见 `.local/check212/`。 |
| 2.2.1 · Check221 | 20 项物品放置，验支撑、阻挡、高度、边界、两层空间与流体、Forge 取消恢复草丛、跨区块、邻桌重叠、边格移除、重放和生存创造消耗。客户端收桌心、边缘及英文空间提示。 |
| 2.2.2 · Check222 | 修脚本相对路径后 32 项含放置回归。四向各 2,304 个桌面点，核对正面木纹、立柱、底座、桌下、四角可过及四边阻挡。玩家随后在固定世界首次手动体验，未发现问题。 |
| 2.2.3 · Check223 | 修相邻桌朝向预期，仅自动化关失焦暂停。49 项覆盖四向各 16 种椅位组合，含 11 种有效布局。验证偏位高差、错向、先放椅、邻桌归属、拆补不改绑、靠背和碰撞。桌号随方块实体移入 2.3.1。 |
| 2.3.1 · Check231 | 旧世界副本首次 24 项，验旧桌补 ID、仅桌心保存、邻桌独立、复制与重放不继承、卸载重建不变。重启 3 项，四桌 UUID 一致，边格无额外实体。`Playground` 另行保存退出，`./scripts/gradle17 --offline :engine:cleanTest build` 重跑引擎 2 项，未再跑客户端。 |
| 2.3.2 · Check232 | 修语言预期与等待后，17 次物品交互核对中文提示。桌心与外围八格、0～4 椅、共用椅转向邻桌和移除均通过。双语键一致，未验手动准星和英文显示。 |
| 2.4.1 · Check241 | 生存九格逐格拆、创造拆桌心及边缘共 11 次，九格和实体全清，生存仅掉一张无数据桌，创造或关掉落不掉。邻桌 ID 和独立椅保留，重放换 ID 认原椅，单拆掉一椅不改桌号。未测爆炸或手动操作。 |
| 2.4.2 · Check242b | 脚本清提示致渲染空值，改只读，新副本两次启动核对 11 条提示。异向双桌重进 UUID 稳定，桌心与边缘各 3/4、2/4。生存拆首桌边缘掉一张无数据桌，中间椅不改绑。重放首桌换 ID 恢复 3/4，邻桌仍 2/4。综合验收通过。 |

Check221 退出和 Check242b 第二次各记一次 OpenAL Stop 错误，未影响检查。

## 阶段 3 验证记录

2026-12-16 · Mac、Java 17、Forge 47.4.28。先用 `./scripts/gradle17 --offline :engine:cleanTest build`，3.3.3 起用 `./scripts/gradle17 --offline clean build`。各次最终 JAR 无临时或联调类。3.2.1～3.2.3、3.3.1～3.3.5 另验 `./scripts/gradle17 --offline runServer` 到 Done 和 `stop`，此时尚未双端联机。

**3.1 引擎**　每项新增 5 测试，累计 7、12、17 项通过。3.1.1 验四色牌 2～4 人、固定人数、重复或未知标识及非法范围。3.1.2 的 `GameRoom` 验证 11 种布局、抢座、席位复用、房主进出、快照和空房重置。3.1.3 验权限、重复准备与取消、成员变动、交接及固定三人。仅验房间条件，正式发牌属阶段 4。

**3.2 乘坐**　隔离客户端与 Forge 模拟玩家，脚本入口如 `-Pautomation -I .local/check321/init.gradle runClient`。3.2.2、3.2.3 引擎仍 17 项，此后至 3.3.4 为 19 项。

| 项目 | 实测与边界 |
| --- | --- |
| 3.2.1 · Check321 | 测试挂载四向朝桌，椅块 Y=217、椅面 217.625、两端玩家原点 216.975。隐形实体不锁视角、不存档、空座回收。未验右键和第三人称。 |
| 3.2.2 · Check322 | 服务端直接设置潜行未触发离座，改客户端按键。四向、重复点击、抢座、当时无桌拒绝、Forge 取消回滚和快速重坐通过。三次落椅后，一次受阻落侧边。 |
| 3.2.3 · Check323 | 拆补椅和拆桌边只释放本桌，卸载重载清座保留桌号，注销时已下座且房间清空。Check322 复测通过。玩家试玩无问题，确认增加开局前同桌换座。 |
| 3.2.4 · Check324 | 验证占位、自身、跨桌拒绝，房主和已准备者换座、旧椅复用、两次位置朝向同步、拆旧椅、落点和房主转移。尚未人工复验或验开局禁换。 |
| 3.2.5、3.2.6 · Check326 | 修正交接预期、等待潜行松键同步后，验证独立椅占用、换座起身、拆椅、同桌跨桌、房主转移、失败保留准备、拆旧桌及坐船不切换。未验第三方座椅与正式局。 |

**3.3 房间**　记录当时的开面板和旁观行为。模拟成员及脚本通过，未验第三方界面、真实延迟、正式私牌隔离或转入牌局。

| 项目 | 验收 |
| --- | --- |
| 3.3.1 · Check331 | 修拆桌后误读旧桌，12 个实际房间包无多余字节，缓存一致，状态不变不重发。验证只读旁观、入座换座、准备取消、交接开局、跨桌、独立椅、拆桌和超距清空。准备由脚本设定。 |
| 3.3.2 · Check332 | 中英文各 35 组尺寸、GUI 缩放 1～4 截图，覆盖旁观、准备取消、房主等待和开局。修正缩放 1 太小、4 提示挡标题，中文复测通过。 |
| 3.3.3 · Check333 | 按反馈改为入座不弹、点本桌打开。核对点击不连用、指针与视角、右键松开再环顾、聊天背包恢复、Esc 收起留座与暂停菜单、邻桌不重开、桌边重开、潜行、旁观转入座和换桌。根工程 5 项。玩家试玩修订版反馈「没问题」。 |
| 3.3.4 · Check334 | 面板实包验只读、错桌、过期、连点、确认才收起、重开取消、再准备、交接和离座。中文截图「四色牌 · 2/4 人 · 已准备」，未验英文等待提示。根工程 7 项。 |
| 3.3.5 · Check335 | 拒人数不足、未准备、非房主、旁观、错桌、过期和换桌旧请求。连点显示「开局校验通过」，保留席位和准备，取消再准备重获开局机会。根工程 8、引擎 22 项，未实测英文。 |

Check326、Check332 中文中途、Check333 初版、Check335 退出各一次 OpenAL Stop 错误，Check333 新版两轮未复现。

**3.4 双端独立服**　`run/pair/server` 仅监听 `127.0.0.1:25566`，`run/pair/a`、`run/pair/b` 为 TableA、TableB，未用固定试玩档。另有当日普通开发服 `online-mode=false` 的独立历史记录，仅验 `127.0.0.1:25565` 启停保存，未验登录。

- **3.4.1**　首轮双端连续 40 tick 见不同 UUID，服务端 `list` 为 2/2。随后三轮有 Forge 握手超时。末轮 `.local/check341` 脚本各重连一次，21:59:09 JST 恢复 2/2，三进程正常退出。当时按要求暂停，未做该轮最终构建，普通客户端仍须手动重连。
- **登录复测**　禁重试后第三轮 A 的 TCP 队列积 131,604 字节，LOGIN 开自动读但收包为零，B 正常。换 Selector 无效已撤回，根因未定。仅双人测试客户端第 60 tick 符合条件时请求原连接读取一次。Temurin 17 连续三轮六次首连成功，A 两次辅助后 4、5 ms 收首包，均核对 40 tick、2/2。排查前后各 8 + 22 项通过，最终 JAR 90 条，`-Ppair=a jar` 亦排除辅助类。
- **3.4.2**　首轮后台端准备无面板，脚本关失焦暂停、延长间隔后两轮通过，原因未单独确定。服务端第 563、490 tick 处理同椅请求，A/B 各胜一次，仅胜者乘坐并任房主。准备、取消、再准备两端与服务端一致。跨桌交接清准备，重聚旧房清空，旧请求及旧桌 ID 配新版本均无效，新桌准备正常。干净构建 30 项，包无 Check342、devpair。
- **3.4.3 综合验收 17/17**　脚本先遇抢步及读取已删桌，改两端核对后推进、拆前保留引用。完整 3×3 桌核对房间、实际乘坐、实体号和位置。关面板留座，B 两次起身重坐清旧实体。B 准备后 A 断线，B 接任并清准备，A 同 UUID 重连无旧座，再坐为普通成员。跨桌复用乘坐实体，拆第二桌边缘再拆首桌桌心，两次均清房间、面板、绑定与九格，座椅实体归零，保留椅块。干净构建 30 项通过。3.4.2、3.4.3 收尾均在线 2/2、正常停机，未测 Windows 与整合包。

**人工试玩**　双端英文，玩家看到「开局校验通过」，未发现玩法或交互问题。保存退出后将普通端和 A、B 切简中，连同固定与自动端核对五处 `lang:zh_cn`、原版资源校验值和模组 26 条中文翻译。未重启客户端核对画面。

## 首次试玩验收清单

下列是首次试玩时的检查范围。阶段 1～4 用基础模型、原版纹理和程序绘制，阶段 4 验最小换肤，阶段 6 完成田园主题与局部换肤。后续结果不回填本表。

| 阶段 | 需要实际验证的场景 |
| --- | --- |
| 1 · 构建 | [ ] 记录项目 JDK、Gradle、Forge 和产物路径。独立客户端与服务端能加载同一发布 JAR。没有可选女仆模组也能启动。**已通过**：版本与产物已记录，干净服务端加载发布 JAR，无女仆模组可启动。**待测**：干净的 Forge 客户端加载发布 JAR |
| 2 · 桌椅 | [x] 已验证相邻桌 ID 独立且重载不变。右键反馈、拆桌掉落与原地重放通过，重进后两桌均可交互 |
| 3 · 入座 | [x] 两个独立身份抢同椅仅一人成功，关闭面板保留座位，潜行起身释放座位，断线、换桌与拆桌检查通过。对局中的让座属于 4C |
| 4 · 规则 | [x] 4A.3 已验证固定牌序、极端场景与 10,000 局随机对局（0 异常）；4B.5 已在真实双端独立服验证完整对局、重复/抢回合及上一局请求不影响新局 |
| 4 · 换肤 | [x] 4B.6 已验证 A 仅替换 1 种测试 PNG（其余 59 种正面与牌背回退默认）、B 保持默认，布局与点击一致、出牌结果一致；移除资源包重载原存档正常继续 |
| 4 · 恢复 | [x] 4C.5 已在真实独立服 + 双端实测中场下座点击他椅/桌面自动归位、拆椅补椅提示、全员下线真停服重启后暂停冻时（剩余毫秒零误差）与手牌一致、手动恢复及到齐自动恢复 |
| 4 · 替补 | [x] 4C.6 已在真实独立服 + 三客户端（`TableA`/`TableB`/`TableC`）实测主动让座空席接手、离线同队替补原房主（接替前零私牌、接替后继承精确手牌与座位）、防跨席窥牌、二次确认清档不结算及终局房主交接；FTB Teams 真实模组联调待 Windows 整合包实测（阶段 7） |
| 4 · 结算 | [x] 重复载入不重复计分。四色牌无筹码，新局重新发牌，续局保留手牌。清档或拆桌不结算未完成对局，历史战绩仍在 |
| 5 · 展示 | [x] 已核对旁观者实际收到的数据。已验证等待时环顾、响应时指针、逐张点选和按钮确认、Esc 逐层关闭和原版菜单焦点。[5.3 自动验收与输入试玩](../games/color_cards/history/stage-5-3.md#阶段-53-记录)和 [5.4 对局界面与手牌交互](../games/color_cards/history/stage-5-4a.md#阶段-54-记录)已通过。[5.5 综合验收](../games/color_cards/history/stage-5-5.md#阶段-55-记录)已通过双端完整操作、三端数据隔离、恢复、发布包检查及玩家试玩 |
| 6～7 · 实机 | [ ] 记录界面缩放、资源包、整合包版本、客户端与服务端测试结果，以及已知冲突 |
