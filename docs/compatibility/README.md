# Pekora Game Plat 兼容性指南

[当前版本与升级](#当前版本与升级) · [两款游戏存档与回退](#四色牌存档与回退) · [历史候选与验证](#历史候选与验证) · [环境记录](history/stage7.md#兼容性记录) · [兼容性策略](../../DISCUSSIONS.md#兼容性策略)

[全部文档](../README.md) · [阶段 7 验收结论](stage7.md#朋友自用验收结论) · [A～C 验收条件](plan.md#朋友自用验收)

| 问题 | 查阅 |
| --- | --- |
| 朋友自用验收覆盖哪些场景 | [实测清单](stage7.md) · [安装与回退](#四色牌存档与回退) |
| 客户端和面板服装了什么 | [两端调查](sword_and_kingdom.md) · [原环境与对照](history/baseline.md) |
| 双机怎样联机 | [配对说明](paired_test.md) · [双人执行清单](stage7.md#双人执行清单) |
| 哪些已经验证 | [阶段记录](history/stage7.md) · [测试索引](history/baseline.md#每次测试) · [原交接](history/handover.md) |
| 怎样定位问题 | [Windows 加载与退出](history/launch.md) · [Jade 与队伍](history/mods.md) · [双机、左 Alt 与罚摸](history/paired.md) |
| 准备过程与旧候选 | [并行准备](stage7_parallel.md) · [W1～W5](windows_w1_w5.md) · [三端反馈](history/feedback.md) |

## 当前版本与升级

**服务端与所有客户端一起更换，使用同一份 JAR。** 即使只玩一种游戏或只续旧局，也要核对全部通道。两端逐个匹配网络协议。协议相同也可能有不同的动画或计时，不能只比较文件名和工程版本。

1. 先停服，备份**完整世界和原 JAR**。用独立副本验证读档、原席归位、结算和重开，再将相同构建用于实际环境。
2. 核对服务端和每个客户端的[完整 SHA-256](../common/development.md#阶段-7-的候选-jar-交付)。例如[入座视角版交付记录](../games/color_cards/plans/last-card-storm.md#两款游戏入座视角)只标识那一次构建。同名文件重新打包后应重新核对。
3. 连接被拒时检查双方是否混装旧包。能连接但无法续局时，按[存档格式与回退](#四色牌存档与回退)排查。需要女仆时另查[可选联动](../common/development.md#可选女仆联动)。

| 网络通道 | 现行协议 | 两端握手实现 | 版本测试 |
| --- | --- | --- | --- |
| 公共房间 | v9 | [RoomNetwork](../../src/main/java/dev/gameplat/forge/network/RoomNetwork.java) | [RoomProtocolTest](../../src/test/java/dev/gameplat/forge/network/RoomProtocolTest.java) |
| 四色牌 | v24 | [ColorCardsNetwork](../../src/main/java/dev/gameplat/forge/network/ColorCardsNetwork.java) | [ColorCardsProtocolTest](../../src/test/java/dev/gameplat/forge/network/ColorCardsProtocolTest.java) |
| 斗地主 | v7 | [DoudizhuNetwork](../../src/main/java/dev/gameplat/forge/network/DoudizhuNetwork.java) | [DoudizhuProtocolTest](../../src/test/java/dev/gameplat/forge/network/DoudizhuProtocolTest.java) |
| 德州扑克（隔离测试） | v6 | [HoldemNetwork](../../src/main/java/dev/gameplat/forge/network/HoldemNetwork.java) | [HoldemProtocolTest](../../src/test/java/dev/gameplat/forge/network/HoldemProtocolTest.java) |

德州分支增加必需通道 `texas_holdem`，第八组增加净收益榜，体验专项加入准备状态和最近行动后使用 v6。弃牌退款修订沿用 v6，但两端要使用相同构建以对齐动画和结算时间。[第九组握手实测](../games/texas_holdem/stage11.md#候选范围和构建)中，Forge 拒绝连接时两栏都可能显示 `0.1.0-SNAPSHOT`。在客户端 `latest.log` 搜索 `pekora_game_plat:texas_holdem` 和 `rejected`，核对双方完整 JAR 的 SHA-256。

[德州快照](../../src/main/java/dev/gameplat/common/game/texasholdem/persistence/HoldemNbt.java)全真人沿用 v1（含掉线托管），普通电脑局用 v2，含女仆局用 v3。各版本新增可选的展示进度，旧档按静态牌面续局。德州体验专项第 2 组保留旧存档正在进行的决定剩余时间，新决定给 45 秒。旧版只接受至多 20 秒的决定快照，回退时使用配套旧备份。第 4 组节奏修订在自动补第 4、5 张时记录可选的 `Presentation.RunoutCardMs`。缺少此值时按旧版 2 秒换算，只扣除翻牌前已过去的空档，最多 800 毫秒。翻牌进度、已记录行动与最后观察期同步续播。弃牌获胜的旧结算按[德州联机边界](../common/architecture.md#德州联机边界)中的 `FoldRefundMs` 兼容处理，其他结算维持原有计时。独立账本与待补见[存档与一致性](../common/architecture.md#5-存档与一致性)，旧两款快照不变。长桌沿用占位块 ID 并新增桌型字段，旧方桌缺省沿用原偏移。第五至九组仅用隔离测试世界和[旧世界副本](../games/texas_holdem/stage11.md#旧桌旧档与回退)，回退用原世界备份和配套 JAR，勿让旧版加载已有长桌的副本。

[构建配置](../../gradle.properties)为 Minecraft 1.20.1、Forge 47.4.28、模组 `0.1.0-SNAPSHOT`。[加载声明](../../src/main/resources/META-INF/mods.toml)允许 Forge 47 系列，兼容目标为 47.2.x～47.4.x。最低实测支持版本尚未确定。干净 Forge 47.4.20 和整合包副本的通过范围按[版本与证据](#版本与证据)分别查阅。

## 四色牌存档与回退

**两款游戏共用升级与回退步骤。** `FormatVersion` 按游戏解释，与网络协议独立。下表适用于新开局和原桌重开。续玩旧四色牌局另按原牌组处理。

| 写入快照时的席位 | [四色牌](../../src/main/java/dev/gameplat/common/game/colorcards/persistence/ColorCardsNbt.java) | [斗地主](../../src/main/java/dev/gameplat/common/game/doudizhu/persistence/DoudizhuNbt.java) |
| --- | --- | --- |
| 全真人，含真人断线临时托管 | v3 | v1 |
| 含普通电脑，没有女仆绑定 | v4 | v2 |
| 仍有女仆绑定，可同时有普通电脑 | v5 | v3 |

[写档逻辑](../../src/main/java/dev/gameplat/common/game/ComputerNbt.java)按[席位绑定](../../engine/src/main/java/dev/gameplat/engine/control/ComputerRoster.java)选择混合局格式。最后一名女仆被电脑接替后，下次写档用普通电脑格式。单纯掉线托管不更换席位身份。混合局仍按开局阵容决定是否记入[长期战绩](../common/gameplay.md#5-积分与战绩)。

**旧局护盾怎么处理**　四色牌 v1 有 122 张牌、2 张闪电，v2 有 124 张牌、4 张闪电。两者都保留原牌序、4 张护盾和[闪电响应](../games/color_cards/rules.md#普通惩罚)。旧记录中的「汽水」对应现在的闪电。续局不会换牌，原桌重开才使用 124 张、4 张转盘和 4 张闪电的[新牌组](../games/color_cards/rules.md#牌组和开局)。[存档映射](../../engine/src/main/java/dev/gameplat/engine/games/colorcards/save/ColorCardsSave.java)区分[三套牌组](../../engine/src/main/java/dev/gameplat/engine/games/colorcards/card/StandardDeck.java)，不能只按张数推断。

**读档失败**　[桌子存档保护](../../src/main/java/dev/gameplat/common/world/table/TableMatchStorage.java)会保留无法解析的原数据，阻止新局覆盖。遇到未知格式、缺牌或重牌，先保留现场并核对构建和备份。不要拆桌、清档、删牌或手改格式号。

**回退**　停服后同时恢复旧 JAR 和升级前的世界备份，备份后的进度会丢失。四色牌的生存合成版读不了 v2，护盾版读不了 v3。即使仍为 v1，新构建保存的计时状态也可能无法被旧构建识别。未做真实世界降级测试。

### 历史候选与验证

以下是各次候选的协议和实测范围。后续变化见[CF5 候选](../games/color_cards/plans/live-feedback.md#cf5-自验记录)与[CR3 回归](../games/color_cards/plans/last-card-storm.md#cr3-综合回归与审查)。

2026-12-24 · [实服反馈候选](history/feedback.md#实服反馈候选与统一试玩) `7c166d442e97` 在干净 Forge 47.4.20 三端和独立服完成旧局结算重开、等待开箱和重载恢复。生存合成版为协议 v12，专项第一组 v13，第二、三组 v14，第四组起 v15。即使只续玩旧局也须同步更新客户端和服务端。[手牌位置调整版](history/feedback.md#等待手牌调整版) `0c4b239c67ca` 沿用 v15。两个候选均未在《剑与王国》或面板服进行本轮验证。

2026-12-26 · [转盘版](../games/color_cards/history/wheel.md#停针结果展示延长)将四色牌协议从计时版 v16 升至 v18。试用过 v17 的两端也要一起更新，避免混用不同的停针时长。本机联调使用 Forge 47.4.28。此前在 47.4.20 的测试不覆盖本次改动。

2026-12-27 · [陪玩版](../common/verification.md#阶段-9-第六组)使用房间协议 v8、四色牌 v20、斗地主 v5，需客户端和服务端同步更新。全真人、带普通电脑、有女仆的开局分别使用四色牌存档 v3、v4、v5 和斗地主存档 v1、v2、v3。

## 开发约定

- **C1 接口选择**　优先用 Forge 事件、注册机制及原版公开接口。只有标准接口无法满足需求时再评估 Mixin，记录原因、目标方法和可能影响的交互。
- **C2 可选联动**　按需在 `dev.gameplat.forge.compat` 下按模组分包。确认依赖存在后再加载适配类。入口和公共接口不引用可选模组的类型，独立服不加载客户端代码。未安装联动模组时基础桌游仍应可用。FTB Teams 已按此落地于 `dev.gameplat.forge.compat.ftbteams.FtbTeamsBridge`（缺失或未组队时由 `TeamAccess` 安全回退为不互认，仅本局参与者本人与 OP 可清档、离线席位不允许强行替补）。
- **C3 快捷键**　新增快捷键支持改键，只在对应桌游场景响应。例如回正视角默认用 R，离桌、聊天和打开其他菜单时不消费该按键。避免全局拦截键鼠输入。

### 第三组输入复验范围

以下为实服反馈专项当时的检查项。后续整合包复验见[阶段 7 朋友自用验收](stage7.md#朋友自用验收结论)。

- 原版键位已按 Forge 47.4.28 的本地代码和自动测试核对。待实机验证等待时使用物品、开箱、滚轮与数字键切槽、长按左右键跨回合、潜行离座及 Esc 进入菜单。
- 《剑与王国》沿用实际键位。阶段 7 A 组原计划随整局复查左 Alt 与 ApricityUI 共键、R 与其他模组共键、左 Ctrl 起身、聊天、背包、JEI 和地图遮挡，以及切窗后激活点击。早期 Windows 试玩结果仅适用于旧版输入路径。

### 第四组旁观复验范围

[GF1](../games/color_cards/plans/game-feel.md#gf1-移除主动旁观) 已移除主动旁观。现行入口见[查房、归位与局外管理](../common/gameplay.md#旁观与右键操作)。下方保留移除前的复验范围。

- 干净 Forge 47.4.20 下，本机独立服与三名客户端核对路过、右键进入与退出、距离退订、接替和旧操作者重连。实测结果和连接超时记录见[专项记录](../games/color_cards/history/feedback.md#实服反馈专项记录)。
- 阶段 7 A、B 组原计划随朋友试玩核对整合包的左 Alt 共键、旁观移动与开箱、按住使用键不重复切换、光影下从桌心与持牌者身后的牌面方向。旁观结果隐藏在容器下方，容器持续打开超过 3 秒再关闭应不再显示提示。

## 版本与证据

以下按当时的构建和环境记录。开发依赖、允许加载的范围与现行协议见[当前版本与升级](#当前版本与升级)。旧版通过不代表后续候选已经在同一环境复验。

| 日期 | 环境与范围 | 结果与依据 |
| --- | --- | --- |
| 2026-12-16 | Mac、Java 17、Forge 47.4.28 开发环境 | [阶段 3 验证记录](../common/verification.md#阶段-3-验证记录)覆盖集成服务端的桌椅交互。独立服启动与停服另有记录，不能据此推断多人或整合包兼容性。 |
| 2026-12-23 | Mac、Java 17、Forge 47.4.28 开发环境 | [阶段 6 回归](../games/color_cards/history/stage-6.md#阶段-63-记录)覆盖双端换肤、三端接替和恢复、性能及专服加载。 |
| 2026-12-23 | Windows 开发副本，项目配置为 Forge 47.4.28 | [两次试玩](../games/color_cards/history/stage-6.md#阶段-6-归档)均获玩家确认。开发试玩未独立采集系统配置和版本日志。发布 JAR 和整合包另列。 |
| 2026-12-23 | Windows 候选 JAR 接收 | [第一组](history/baseline.md#每次测试)获用户确认，仅覆盖接收，游戏安装与联机另验 |
| 2026-12-23 | Mac，Forge 47.4.20，Java 17 客户端 | [干净环境记录](history/baseline.md#每次测试)。Java 17 专服入服与注册通过，Oracle Java 21.0.7 专服验证缺模组拒绝、双人整局、第三人接替与重启恢复。快速直连有过超时，重试成功。 |
| 2026-12-23 | Windows，《剑与王国》隔离副本，Forge 47.4.20、Java 17.0.15 | [单人对照](history/launch.md#windows-单人对照)完成。Control、Test 完整组合都在退出时卡住。Windows 同机双开验证到菜单。 |
| 2026-12-23 | Mac 与 Windows，《剑与王国》仅排除 SeedGen，Forge 47.4.20、Java 17 | [双机首连、入座、断线重连、保存重载与再次加入](paired_test.md#双机首次连接与重连)通过。[联合试玩](history/paired.md#双机联合试玩)完成首局、局中重连和原桌重开。左 Alt 首测失败，[修复后实机复验](history/paired.md#左-alt-联合复验)通过。[罚摸与输入恢复](history/paired.md#罚摸动画联合复验)通过，地图需先收起手牌。Windows 临时 8 GiB 参数两次正常退出，原参数稳定性待验。未改面板服。 |
| 2026-12-23 | Mac，Forge 47.4.20、Jade 11.13.2 | [修复候选](history/mods.md#jade-桌边名称)新建和重载时各 9 个中文标题正确。[Windows 九格标题复验](history/mods.md#windows-w1w5-回报)在排除 SeedGen 的副本通过。 |
| 2026-12-23 | Mac，《剑与王国》Prism 独立副本，Forge 47.4.20、Java 17.0.21.1 | [加载与单人桌椅通过](history/launch.md#mac-独立副本)。YSM 提示平台不支持，Photon 建立渲染管线失败后关闭。仍需 Windows 验证光影和角色模型。 |

## Windows 试玩与整合包联调

**C5 环境调查完成。** [《剑与王国》两端调查](sword_and_kingdom.md)保留客户端原包标识、面板服配置、模组差异、已有异常和测试条件。两端均用 Forge 47.4.20。客户端使用 Java 17，面板运行环境显示 GraalVM Java 21。整合包 1.22.1 仅由服务端面板确认，已收到[玩家试玩反馈](../games/color_cards/decisions.md#实服反馈专项)，实装版本和面板服运行记录尚未核对。

**C4 朋友自用范围已通过。** [阶段 6 试玩](../common/development.md#阶段-6-的-windows-试玩)和[干净 Forge 对照](history/baseline.md#干净-forge-复验步骤)已有记录。2026-12-27 玩家确认[阶段 7 验收通过](stage7.md#朋友自用验收结论)，原有实测和未测范围分别保留。按 SHA-256 区分构建，分别记录实际面板服、整合包副本、原包异常及新增问题。其他 Forge 版本对照暂缓，未改变兼容目标或实测下限。

## 冲突记录与解决办法

| 现象 | 适用结论与后续操作 |
| --- | --- |
| DH 3.4.1 与 SeedGen 0.9.1 关闭集成服卡住 | [两端交叉证据](history/launch.md#保存退出对照)指向原包组合。完整组合退出未通过。[版本核查](stage7_parallel.md#m3-退出故障与版本筛选)不支持直接降级。仅在诊断副本排除 SeedGen。完整客户端断开和服务端保存分别验收 |
| 成品服不能全部导出 | 先核实[托管测试实例或仅本机集成服](stage7_parallel.md#m4-无需导出面板服的双人方案)的隔离条件。未开放原服或局域网，不用诊断结果替代完整实测 |
| Test-B 菜单两次原生崩溃 | [GLFW 现场](history/mods.md#windows-已验证的边界)与尝试自动激活时间接近，原因未定。先人工切窗，不与退出卡住合并归因 |
| Jade 指桌边出现原始键 | 旧包中、英文均缺占位方块名称。`50c91f0cde61` 已补齐，[Windows W2](history/mods.md#windows-w1w5-回报) 诊断副本已人工确认九格和交互 |
| FTB Teams 初始化时 API 为空 | 桥接只预先解析公开方法，每次查询读取当前管理器并核对服务器。未就绪或失败时拒绝同队授权，下次重试。[Mac 隔离复验](history/mods.md#ftb-teams-修复复验)已通过，真人权限仍待验 |

记录时区分潜在风险、可复现问题与已验证修复。每个问题保留以下信息。

- 环境和版本，包括模组 JAR、Forge、整合包、相关模组、客户端或服务端。
- 最短复现步骤、预期和实际表现，以及相关日志片段。
- 同一 JAR 在干净 Forge 环境和目标环境中的对照结果。
- 临时规避办法、修复版本和复测结果。仅在对照验证后标注冲突来源。

## 阶段 7 双机测试

- [x] 使用两个独立离线测试身份。Mac 开临时世界，Windows 主试玩，先用仅去掉 SeedGen 的隔离副本。
- [x] 游戏仅监听回环地址，跨机走受控加密连接。测试专用 Java Agent 约束监听和公告，不进模组、不修改游戏 JAR，不替代身份验证。
- [x] Mac 忽略 YSM 不支持 macOS 的平台提示，YSM 的实际渲染和动作兼容性仍在 Windows 验收。
- [x] 先执行 [T1～T4](paired_test.md)。一键启动、自动收集日志和自动陪玩分别留给 T5～T7。
