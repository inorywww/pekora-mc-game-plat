# 公共平台验收记录

[返回目录](README.md)

- [x] Mac 已装 JDK 17，日常使用的默认 Java 仍是 21。Cursor 已有 Java 和 Gradle 扩展。
- [x] 确定用 Minecraft Java 版 1.20.1、Forge 47.4.28 和 Java 17 开发。
- [x] 写好[进度表](../../PROGRESS.md)和 [Agent 接手指南](../../AGENTS.md)。
- [x] 整理 [工程架构](architecture.md) 与 [玩法设计](gameplay.md)，确定首批游戏与陪玩顺序。
- [x] 已建立 Forge 工程，支持摆放桌椅、识别席位、准备、开局与房主转移。首次坐到配套椅子自动打开房间面板，Esc 收起，右键桌面重开。独立椅只入座。开局前可换座，普通成员准备后自动收起面板，房主负责开局。实际操作见[试玩桌椅](../games/color_cards/play.md#试玩桌椅)。
- [x] 开发客户端能进入单人世界，开发服务端和干净服务端都能启动并正常停服。

**Windows 已完成两次独立试玩。** Mac 负责自动回归。设备及版本验证边界见[兼容性指南](../compatibility/README.md#windows-试玩与整合包联调)。

## 阶段 9 第六组

2026-12-26 · [综合验收](ai_plan.md#第六组--综合验收)使用 `feature/ai` 的 `380fd2a` 及六组工作区改动。Mac、Java 17、Minecraft 1.20.1、Forge 47.4.28、简体中文。独立服只监听 `127.0.0.1:25566`。下文的真人席由自动客户端操作，玩家本人尚未试玩。

### 独立服与存档

| 检查 | 实测记录 |
| --- | --- |
| 9.4.1 全真人与双桌 | `ai6p1` 三端斗地主，春天 +4 / −2 / −2。旁桌四色牌用两个独立逻辑席并行结算，三端各收自己 17 张手牌，能看旁桌公开信息，未收旁桌私牌。两榜各 3 人、2 人，重送及重启未重复入账。`ai6cc1` 两端实际打完四色牌，一胜一负。两款都在原桌再开。 |
| 9.4.1 实时时钟 | 斗地主自然过牌抽查 3,022、3,000、2,999 毫秒，提前点击 750 毫秒。四色牌自然等待抽查 3,033、3,005、3,004 毫秒，提前点击 1,000 毫秒。客户端核对公开时钟和各自操作窗口。 |
| 9.4.1 无女仆补齐 | `ai6mix1` 与 `ai6mix2` 检验四色牌 1+1、1+3、2+2 和斗地主 1+2、2+1，数字依次为真人和普通电脑。重复点击只开一局，两端比对局号、席号、各自手牌指纹和椅位外观，旁观端无私牌。结算回房释放电脑，原房主保留，两榜不变。 |
| 9.4.1 旧全真人存档 | `ai6oldp1`、`ai6oldc1`、`ai6olds1` 分别复制 `w3p26` 斗地主 v1、`w3cc27` 转盘四色牌 v3、`buttonc26` 护盾四色牌 v2 的已停止自动化世界。对照原始区块快照、各席手牌、计时和榜单，静置 40 刻并停服重读。 |
| 9.4.2 女仆先坐与重开 | 车万女仆 1.5.3，`ai6maid2` 实体 4 名，两位主人中 1 人离线。逐个检查从女仆处选桌、步行轨迹、近桌满后去邻桌。两桌各 2 名女仆已准备，无房主及牌局快照。真人入座后，四色牌再补 1 名电脑，斗地主直接开始。两款完成结算并原桌再开，女仆保留原椅，电脑离席，两榜未变。 |
| 9.4.2 画面与跟随 | 首轮 `ai6maid1` 发现女仆坐入椅面，且远处主人会触发原模组跟随传送。拆分乘坐高度，陪玩寻座期间限制跟随。复测 `maid-walk-8`、`maid-both`、`maid-hand-0-0` 与 `maid-hand-1-0` 实机画面，默认模型坐在椅垫上，手牌和桌心可见。`ai6owner1` 验证邻桌主人起身后保持原座 90 刻，切回待命恢复两项原跟随行为。 |
| 9.4.3 离线与接替 | `ai6p1` 断线归座后全员离开，停服前与重启后叫地主剩余 17,600 毫秒，三席归位后恢复。`ai6mix2` 两款实断 TableB，5 秒后托管，重新连接且坐回原椅才结束代打。`ai6mix3` 先启动 TableB，让 TableA 保持前台。检查 `managed1` 和 `managed3` 实机图，两款均在 TableB 的原头像上方显示「托管」。另用[四色牌](../../src/test/java/dev/gameplat/common/game/colorcards/stats/ColorCardsHandoffTest.java)和[斗地主](../../src/test/java/dev/gameplat/common/game/doudizhu/stats/DoudizhuHandoffTest.java)会话快照副本验证接替、旧操作和私牌权限失效、最后绑定记分和重复结算，队伍授权用可控判定。 |
| 9.4.3 区块卸载 | `ai6chunk1` 真实卸载相邻区块 (64,64) 与 (65,64)，确认原对象释放、连续 30 刻均未加载，再加载后观察 50 刻。原桌和局号、两名女仆、乘坐实体、三手牌及剩余 1,998 毫秒均一致，未补位。 |
| 9.4.3 移除模组与拆桌 | `ai6recover1` 从 `maid5smoke3` 复制暂停中的斗地主存档，卸掉女仆模组后独立服可读。缺椅时禁止恢复，补椅后旧确认无效，重新确认仅接替一次，手牌和时钟保留。v3 转为 v2 后再读，拆桌释放席位，两榜仍为空。 |

**复验方式**　用 `./scripts/gradle17 --offline -Ptrio -PtrioTest=<用例> -Ppair=<角色> runServer` 启动 server，客户端 a、b、c 使用 `runClient`。标准三端及双端用例可用新编号复验，双端四色牌加 `-PtrioColors`。其他用例用本机临时脚本 `-I .local/ai6/<用例类型>.gradle`，按需加 `-PwithMaid`。脚本名分别为 `mix6`、`maid`、`owner`、`chunk`、`recover`、`old`。仅用 `run/trio/<角色>/automation-<用例>` 下的标记世界或隔离副本。日志留在 `.local/ai6`，实机图在客户端的 `screenshots`。临时驱动和世界不入库。混合局核对初始界面与离线托管后，由驱动每刻将决策时钟起点前移 2,900 毫秒，按原有超时、策略、发牌与结算推进。这些局不作为实际节奏的验收依据。

### 构建与审查

9.4.4 的自动部分已完成。首次验收发现的寻座和乘坐问题已修复并通过复测，随后执行以下检查。

- `./scripts/gradle17 --offline :test --tests '*HandoffTest' --tests '*Maid*' --tests '*Seat*' --tests '*Disconnect*' --tests '*Permissions*' --tests '*Accounting*' --tests '*Privacy*' :engine:test --tests '*Room*' --tests '*Control*' --continue` 通过 198 项，其中引擎 43 项、根工程 155 项。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过 1,215 项，其中引擎 398 项、根工程 817 项。新增两款游戏的跨重启接替回归各 1 项。失败、错误、跳过均为 0。
- `python3 -B scripts/assets/verify_jar.py` 通过。`build/libs/pekora_game_plat-0.1.0-SNAPSHOT.jar` 含 605 个类、201 份资源和 231 对中英文键。`shasum -a 256 build/libs/*.jar` 得到 `dfa9ba2cae6e50924638a7fae692b07f647f6bb0066e63238910e587256711ec`。另查归档路径和字节码引用，不含联调驱动、女仆模组本体或嵌套 JAR，仅 `forge.compat.maid` 下的 3 个类引用女仆类型。
- 两端须同版。房间 v8、四色牌 v20、斗地主 v5。全真人新局仍使用四色牌 v3、斗地主 v1，含普通电脑的混合局分别为 v4、v2，含实体女仆分别为 v5、v3。
- 自动验收通过后，以 `main` 共同基线 `380fd2a` 在本地按 Bugbot 流程审查六组差异，含 103 个跟踪文件和 67 个新增文件。检查了行为与策略输入、私牌隔离、托管与归座冲突、存档、战绩、可选依赖、界面及测试，没有发现尚待修复的问题。`git diff --check`、新增文件空白、文档链接、Windows 同步输入清单均通过。
- 自动验证的 31 次客户端和独立服启动均已正常退出。构建产物只保存在本地。

### 阶段 9 玩家试玩

2026-12-26 · 同一 `feature/ai` 工作区，未修改游戏代码。Mac、Java 17、Forge 47.4.28，简体中文单人世界 `Playground`。

- **9.3.4 普通电脑通过。** 使用 `./scripts/gradle17 --offline -Pplay runClient`。玩家反馈普通电脑试玩没有发现问题。按整体体验记录，未逐项报告牌局数、七种外观或拆桌场景，自动覆盖情况见上表。
- **9.4.4 女仆联动已试玩。** 保存退出后已备份世界，使用 `./scripts/gradle17 --offline -Pplay -PwithMaid runClient` 加载车万女仆 1.5.3 并进入原世界。重点体验女仆先行寻座、给真人留座、混合开局、坐姿和手牌遮挡、换工作接替以及结算留座。玩家反馈其余体验正常，提出下方两项界面调整。未逐项报告局数与场景。

2026-12-27 · `Playground` 于 00:01 保存全部维度后正常退出。以下改动在退出后完成，未重开游戏。

- 两款结算面板只对已识别的普通电脑显示本地化物种名，局内前缀不变。准备房间按成员 UUID 查找当前女仆，显示头部，无法获取时保留文字标识。协议与存档不变。
- 初次全量检查发现 `TabletopExtension` 引用了客户端类。已将头像注册移到 `forge.client.SeatRendererRegistration`，仅在车万女仆已加载时启用，原分包检查保持不变。
- 带车万女仆 1.5.3 的离线检查 `./scripts/gradle17 --offline -PwithMaid -I .local/ai6/faces.gradle :test --tests '*MaidHeadProbeTest' --tests '*RoomPanelTest' --tests '*ComputerModelTest' --tests '*SeatRingTest' --tests '*SettlementRowTest' --tests '*RingPortraitTest' --tests '*PortraitFrameTest' --tests '*PackageBoundaryTest'` 通过 29 项。临时检查从本机模组加载丰聪耳神子、博丽灵梦、琪露诺的头部，用顶点和纹理坐标核对 12、16 两档下正脸的位置、朝向和共享模型姿态。其余测试覆盖面板滑入和缩放、同名女仆席位、七种物种名及分包边界。临时驱动仅在本地，不进入仓库或发布包。
- 默认环境重跑 `./scripts/gradle17 --offline clean build --rerun-tasks --continue`，引擎 398 项、根工程 820 项，共 1,218 项通过，无失败、错误或跳过。`python3 -B scripts/assets/verify_jar.py` 通过。JAR 含 609 个类、201 份资源、231 对中英文键，SHA-256 为 `1ec5a67d2b3fca206f9c3f455413c1f3dadb56cc60139129f5fcb84855e86d91`。检查类引用，车万女仆相关依赖仅在原有三个兼容类及客户端 `MaidRoomPortrait`。未打入女仆模组、嵌套 JAR 或验证驱动。
- 9.4.4 保持待验。下次在启用女仆的单客户端检查当前模型和房间头像是否对应、发饰是否遮脸或越界，以及两款结算是否只显示物种名。调整后未实机复看，未重跑独立服联调。

**2026-12-27 推送前复核**　按 Bugbot 流程本地审查 `380fd2a` 的验收归档和阶段 9 的 174 个文件，包含 70 个新增文件。复核开局和接替权限、计时、策略可见信息、私牌分发、存档、战绩、客户端依赖隔离、反馈调整及测试覆盖，未发现阻塞推送的缺陷。再次运行上述带女仆的 29 项检查、默认环境 1,218 项回归及 JAR 校验，均通过，SHA-256 与上方一致。已核对协议版本、文档链接和 Windows 同步清单。9.4.4 的玩家复看仍单独保留。

**范围与限制**　开发环境未安装 Patchouli，女仆首次赠书的战利品表仍报告缺少 `patchouli:guide_book`。`ai6p1` 的 TableC 退出时记录一次 OpenAL 停止音源错误，进程正常退出。未在真实 FTB Teams、完整整合包、Windows 或面板服上验证。阶段 7 单独记录。

## 阶段 9 最终验收

2026-12-27 · 玩家确认 9.4.4 已无问题。结合[前次试玩与调整记录](#阶段-9-玩家试玩)，女仆在准备房间显示头像，四色牌与斗地主结算中的普通电脑只显示物种名，不带 CPU 前缀。勾选 9.4.4、9.4 和阶段 9，[六组计划](ai_plan.md)共 26/26 项通过。本次只记录玩家确认，未新增独立服、整合包或面板服测试。

**原试玩世界**　再次启动已装女仆的 `Playground` 时保留 `-PwithMaid`，不要直接移除模组。启用前的本机备份为 `.local/ai6/backups/pre-maid-rh8VhnAc/Playground`。

## 阶段 9 第五组

2026-12-26 · [可选女仆联动](ai_plan.md#第五组--可选女仆联动) 9.3.5～9.3.9 通过自动验证。Mac、JDK 17、Minecraft 1.20.1、Forge 47.4.28。`feature/ai` 基线 `380fd2a` 及前四组工作区。房间 v8、四色牌 v20、斗地主 v5，联机须两端同版。

**版本与范围**　[两端调查](../compatibility/sword_and_kingdom.md)未找到车万女仆，选择 [Touhou Little Maid 1.5.3 Forge 1.20.1](https://modrinth.com/mod/R0bDWFAW/version/g1SKoGQJ) 验证。核对发行文件与源码校验值。`@LittleMaidExtension` 通过 `ILittleMaid.addMaidTask` 注册 `IMaidTask`。工作切换沿用该版本 `MaidTaskMessage` 的服务端 `isOwnedBy` 校验。对照未安装路径见[本地开发](development.md#可选女仆联动)。

| 项目 | 验证与结果 |
| --- | --- |
| 9.3.5 可选依赖 | 无女仆时简中 TableA 实际连接独立服、进入世界后退出。有女仆时客户端和独立服均成功加载，服务端查到「桌游陪玩」。修复开发环境下 Mixin 找不到方法的问题，映射仅随 `-PwithMaid` 开启。 |
| 9.3.6 寻座 | [选座用例](../../src/test/java/dev/gameplat/common/world/maid/MaidNavigationTest.java)覆盖恰好 8 格、超界、近桌优先、同桌最近、不可达后重选和不占位。独立服验证主人不在线、同主和不同主女仆抢座。另一用例中两桌相距 6 格，真实客户端主人坐邻桌，女仆就近入座。主人在她身旁起身后连续 90 刻保留原乘坐，含 61 刻跟随冷却。 |
| 9.3.7 留座与准备 | [准备房测试](../../engine/src/test/java/dev/gameplat/engine/room/MaidRoomTest.java)覆盖两款游戏所有椅位组合、真人房主进出、预留椅被拆与回房补椅。实服斗地主三椅，三名女仆最多两名在座且均已准备，无房主、无对局快照。切工作腾座后候补自行入座。 |
| 9.3.8 参局 | [四色牌](../../src/test/java/dev/gameplat/common/game/colorcards/session/ColorCardsMaidSessionTest.java)及[斗地主](../../src/test/java/dev/gameplat/common/game/doudizhu/session/DoudizhuMaidSessionTest.java)核对本席操作、私牌、主人离线、策略与计时。阵容、面板、协议及战绩测试覆盖直接开始、补齐、在途不占席、女仆标识和混合局不入账。修正 FTB Teams 判定，队伍查询仅传真人 UUID，仍承认掉线托管的真人。 |
| 9.3.9 失联与替补 | [实椅与在座状态](../../src/test/java/dev/gameplat/common/world/table/TableMaidPresenceTest.java)及两款恢复确认测试覆盖缺椅不补、同刻重挂、延迟加载、过期确认、确认后防重入、保留手牌及时钟。女仆绑定使用四色牌 v5 / 斗地主 v3。存档校验拦截重复身份、错位、非法外观和四色牌超长姓名，保留损坏原文。 |

**重启复验**　修正桌心卸载后二次清座和载具先卸载引起的误替补。首次重启恢复三名原实体，其中两名重新入座。再次保存并重启，首刻两把乘坐实体 UUID 均与关服前一致，随后连续 40 刻两名原女仆在座，另一名保持空闲。用模拟真人席和这两名实际女仆开斗地主，模拟真人离线后暂停。停服重载，局号、两名女仆、原椅和暂停状态一致。让一名女仆换工作，出现一个苦力怕电脑。原女仆切回后同一席未重复占用。

**回归与构建**

```sh
./scripts/gradle17 --offline :engine:test --tests '*Room*' --tests '*Control*' :test \
  --tests '*Maid*' --tests '*Room*' --tests '*WatchTarget*' --tests '*MatchLineup*' --tests '*ManagePanelTest' \
  --tests '*MatchInputTest' --tests '*Ring*' --tests '*Network*' --tests '*SettlementRow*' --tests '*Protocol*' \
  --tests '*Nbt*' --tests '*Accounting*' --tests '*LegacyDeck*' --tests '*Disconnect*' --tests '*Computer*' \
  --tests '*Privacy*' --tests '*Seat*' --tests '*Permissions*' --tests '*Presence*' --continue
./scripts/gradle17 --offline clean build --rerun-tasks --continue
python3 -B scripts/assets/verify_jar.py
./scripts/gradle17 --offline -Ptrio -PtrioTest=ai5compile -Ppair=server compileJava
./scripts/gradle17 --offline compileJava
python3 -B scripts/assets/verify_jar.py
git diff --check
```

针对性 314 项通过。干净构建引擎 398 项、根工程 815 项，合计 1,213 项，较第四组增加 42 项，无失败、错误或跳过。三端联调源集编译通过。校验脚本会比对当前编译目录，联调编译后会报告 JAR 中缺少联调类。切回默认编译后重新核对通过，JAR 指纹未变。JAR 含 603 个类、201 份资源和 231 对中英文键。单独核对归档条目及类引用，无临时驱动、嵌套 JAR 或女仆模组本体，仅 `forge.compat.maid` 引用外部类型。SHA-256 为 `08b956a66369a8a84adef58725700716b2ae8f09da803378950bda224cd404a0`。

联调使用临时驱动与 `-Ptrio -PtrioTest=<独立用例> -Ppair=server/a`，仅连接 `127.0.0.1:25566`。`noMaid5`、`maid5smoke3` 和 `maid5owner1` 使用带标记的新世界，带女仆的用例开启动物生成。所有测试进程已退出。临时驱动、日志和存档仅保留本机。未启动常驻试玩世界，未改整合包及面板服。

**限制与后续**　本次未安装 Patchouli，女仆模组的 `grant_book_on_first_join` 战利品表找不到 `patchouli:guide_book`，首次赠书可能失效，未影响入座与重载。FTB Teams 使用可控队伍判定。玩家暂缓 9.3.4，未验收视觉或手感。安装女仆后的两款整局、实体遮挡、移除模组的存档副本及全组合联调留在[第六组](ai_plan.md#第六组--综合验收)。

## 阶段 9 第四组

2026-12-26 · [真人掉线与控制权恢复](ai_plan.md#第四组--真人掉线与控制权恢复) 9.1.5～9.1.7 通过自动验证。Mac、JDK 17、Minecraft 1.20.1、Forge 47.4.28。`feature/ai` 沿用 `380fd2a` 与前三组工作区。未启动游戏或独立服，9.3.4 玩家试玩暂缓。

| 验收项 | 证据 |
| --- | --- |
| 9.1.5 掉线与托管 | [四色牌会话](../../src/test/java/dev/gameplat/common/game/colorcards/session/ColorCardsDisconnectTest.java)及[斗地主会话](../../src/test/java/dev/gameplat/common/game/doudizhu/session/DoudizhuDisconnectTest.java)对照 4,999 毫秒重连、5 秒到点、在线暂离、主动让座和最后一人离座。[登录与离场事件](../../src/main/java/dev/gameplat/forge/event/SeatEvents.java)核对退出、死亡和切维度路径。收起、背包和聊天不提交离线事件。 |
| 9.1.5 头像与权限 | [四色牌收包](../../src/test/java/dev/gameplat/common/game/colorcards/sync/RecipientPrivacyTest.java)、[斗地主收包](../../src/test/java/dev/gameplat/common/game/doudizhu/sync/DoudizhuNetworkTest.java)验证托管席仍为原玩家、实际归座前不下发私牌、同队候选只见公开信息。两端严格匹配房间 v7、四色牌 v19、斗地主 v4。[标牌布局](../../src/test/java/dev/gameplat/common/client/ring/RingFaceTest.java)覆盖 2～4 席、两种排列顺序、三档 GUI 尺寸及不同文字宽度。 |
| 9.1.6 时限、读档与撤销 | [两款桌子存读档](../../src/test/java/dev/gameplat/common/world/table/DisconnectStorageTest.java)验证分席累计、暂停与重载、已托管恢复、拆椅和补椅、损坏条目原样保留。两款会话验证无解只等一次 3 秒，原超时与托管同刻只走超时。归座和正式接替撤销旧控制，保留已执行的选择。斗地主终局展示中唯一回来的玩家原先处于托管，也能归座并恢复。 |
| 9.1.7 战绩 | [四色牌战绩](../../src/test/java/dev/gameplat/common/game/colorcards/stats/ComputerAccountingTest.java)及[斗地主战绩](../../src/test/java/dev/gameplat/common/game/doudizhu/stats/DoudizhuAccountingTest.java)按真实会话结算，核对原绑定、正式接替者和空席。全真人开局的托管席归原玩家，正式换人只记最后一位，空席不记。混合局不写战绩。重新读取战绩和重复提交均不重复入账。 |

**审查与修复**　计时改为复用规则取样时刻。保存跨过 5 秒时，读档不会让托管抢在原超时前出牌。恰满 5 秒先收到登录事件时，仍须实际归座才接回。查椅只读取已加载位置并检查朝向，缺椅期间保留绑定且提示补放，不向客户端发送托管生物外观。

**回归与构建**

```sh
./scripts/gradle17 --offline :engine:test --tests '*Control*' --tests '*Clock*' --tests '*ColorCardsGame*' --tests '*DoudizhuRound*' \
  :test --tests '*Disconnect*' --tests '*Session*' --tests '*Control*' --tests '*Accounting*' --tests '*RecipientPrivacyTest' \
  --tests '*DoudizhuNetworkTest' --tests '*Ring*' --tests '*ProtocolTest' --tests '*Permission*' --tests '*Seat*' \
  --tests '*Nbt*' --tests '*TableMatch*' --tests '*Stats*' --tests '*Presence*' --tests '*GuiScale*' --tests '*PlayerPortrait*' --continue
./scripts/gradle17 --offline -Ptrio -PtrioTest=ai4compile -Ppair=server compileJava
./scripts/gradle17 --offline clean build --rerun-tasks --continue
python3 -B scripts/assets/verify_jar.py
shasum -a 256 build/libs/*.jar
```

针对性 285 项通过，三端联调源集编译通过。干净构建引擎 393 项、根工程 778 项，共 1,171 项，较第三组新增 26 项，无失败、错误或跳过。JAR 核对通过，594 个类、201 份资源、225 对语言键，无联调驱动。SHA-256 为 `2a0a178cfa1f0ed8c2a75054f6089310acdaf9672bde699809dd3a46057c734b`。

同队权限使用可控判断与实际权限入口验证，尚未在安装 FTB Teams 的服上联调。本组没有实看托管标牌或皮肤回退。真实连接掉线、补椅、重载与整局复验归[第六组](ai_plan.md#第六组--综合验收)，下一开发组为[可选女仆联动](ai_plan.md#第五组--可选女仆联动)。

## 阶段 9 第三组

2026-12-26 · [普通电脑开局与战绩](ai_plan.md#第三组--普通电脑开局与战绩) 9.3.1～9.3.3 自动验证通过，9.3.4 等待玩家单人试玩。Mac、JDK 17、Minecraft 1.20.1、Forge 47.4.28，无女仆模组。`feature/ai` 以 `380fd2a` 及前两组工作区为基线。房间协议 v7，四色牌 v18、斗地主 v3，客户端与服务端一起更新。

| 验收项 | 证据 |
| --- | --- |
| 9.3.1 开局 | [请求和人数校验](../../src/test/java/dev/gameplat/common/world/room/DoudizhuRoomTest.java)、[双按钮](../../src/test/java/dev/gameplat/common/client/room/RoomPanelTest.java)和[补位阵容](../../src/test/java/dev/gameplat/common/world/table/MatchLineupTest.java)覆盖人未齐、未准备、缺椅、抢座、旧请求、重复点击、椅位缺号、普通开局、斗地主四椅只用三席。失败不留临时成员 |
| 9.3.2 行动、外观与恢复 | [两款会话](../../src/test/java/dev/gameplat/common/world/table/TableComputerSessionTest.java)覆盖最后一名真人离席、暂停读档、剩余等待、补椅、同刻换缺椅、无椅手动继续和坏档原文保护。混合档为四色牌 v4 和斗地主 v2，全真人写档仍为 v3 和 v1。[模型测试](../../src/test/java/dev/gameplat/common/client/computer/ComputerModelTest.java)检查七种模型、四个椅向和 32 个待机采样，共 896 组姿势，以及同种跨桌复用、头像资源。实机截图可辨认七种外观，左侧模型局部会与转圈头像重叠，未见挡住桌心、手牌或操作按钮 |
| 9.3.3 战绩 | [四色牌](../../src/test/java/dev/gameplat/common/game/colorcards/stats/ComputerAccountingTest.java)在同桌依次跑混合、全真人、混合并逐局存读档，只有中间一局各记一场。[斗地主](../../src/test/java/dev/gameplat/common/game/doudizhu/stats/DoudizhuAccountingTest.java)核对末手与重载后赢家、分数、公共倍数相同。混合局不入主账与待补队列，全真人仍按结算 ID 去重。保留房间榜单入口，不显示资格提示 |
| 9.3.4 体验 | [玩家已确认通过](#阶段-9-玩家试玩)。`./scripts/gradle17 --offline -Pplay runClient` 打开常驻单人世界。依次放两把和四把桌游椅玩四色牌，再用三把或四把椅子玩斗地主。坐下点「补齐并开局」，核对电脑选择、思考间隔、遮挡、结算回房和同桌再开。可在新开的测试局中途拆桌确认立即结束、榜单不变 |

**自动化实测**

- 在 `run/automation/saves/Automation` 使用 `-Pautomation runClient`，仅临时加载本机测试驱动。实际点击「补齐并开局」，分别以一个玩家连接加 1、3、2 名电脑跑完两人四色牌、四人四色牌和三人斗地主。客户端三次显示结算，服务端确认只保留真人房主、战绩不变。三桌分别原桌重开并中途拆桌，确认立即释放席位。多次重开抽到全部七种外观。真人席由脚本等待超时，开局观察后加快测试时钟，不能替代玩家对实际节奏的判断。
- 第一次压力测试在两次分发之间连续推进五步，转盘进度已结束但仍有旧动画待发送，触发数据校验。改为每刻正常分发后三桌均通过。另补[延迟分发测试](../../src/test/java/dev/gameplat/common/game/colorcards/sync/TabletopDispatchTest.java)，电脑触发转盘及汽水后若整段过渡已经结束，只发当前桌面。保留收包校验、发牌顺序和原计时。原五步压力方式复测三桌通过。截图复查还发现头像回退成随机玩家皮肤，改用[生物头像](assets.md#普通电脑外观)后复测通过。
- 独立服使用 `-Ptrio -PtrioTest=ai3local1 -Ppair=server/a/b` 对应三个角色和临时驱动。仅监听 `127.0.0.1:25566`，双客户端均为简体中文。TableB 准备，TableA 连点两次，两款游戏各开一局。四色牌服务端和两端均收到 1 号椅僵尸、3 号椅狼，斗地主三端均为 1 号椅僵尸。仅验证混合开局和同步，无独立服整局或真实重启验收。客户端退出，测试服 `stop` 正常保存关闭。原三人联调源码另以 `-Ptrio -Ppair=server -PtrioTest=ai3compile compileJava` 检查通过。
- 临时驱动、日志与截图只留在本机，未打包。未操作常驻试玩世界、整合包副本或面板服。掉线接管与女仆分别留到第四、五组。

**回归与构建**

```sh
./scripts/gradle17 --offline :engine:test --tests '*ColorCardsGameTest' --tests '*Room*' --tests '*Clock*' --tests '*Control*' \
  :test --tests '*Room*' --tests '*GuiScaleRegressionTest' --tests '*Computer*' --tests '*Accounting*' --tests '*Lineup*' \
  --tests '*LegacyDeck*' --tests '*TableSeats*' --tests '*SessionTest' --tests '*Control*' --tests '*Nbt*' --tests '*Stats*' \
  --tests '*Seat*' --tests '*Ring*' --tests '*Settlement*' --tests '*PlayerPortrait*' --tests '*Tabletop*' --tests '*Wheel*' --continue
./scripts/gradle17 --offline clean build --rerun-tasks --continue
python3 -B scripts/assets/verify_jar.py
shasum -a 256 build/libs/*.jar
```

针对性测试 397 项通过。干净构建引擎 392 项、根工程 753 项，共 1,145 项，较第二组新增 27 项，无失败、错误或跳过。JAR 588 个类、201 份资源、223 对语言键，无自动化驱动。SHA-256 为 `6918df45a87ae3f50a5114b96f72d9cea8f32ae5c306953a040d93d7e54653ed`。未共享、提交或推送。

## 阶段 9 第二组

2026-12-26 · [两款游戏的本地策略](ai_plan.md#第二组--两款游戏的本地策略) 9.2.1～9.2.6 通过自动验证。Mac、JDK 17、Minecraft 1.20.1、Forge 47.4.28。`feature/ai` 基于 `380fd2a` 与第一组工作区。第一组的服务端时钟、视图和合法性校验继续生效，沿用原协议及存档。

| 验收项 | 证据 |
| --- | --- |
| 9.2.1 四色牌出牌 | [策略牌例](../../engine/src/test/java/dev/gameplat/engine/games/colorcards/ai/ColorCardsStrategyTest.java)覆盖有牌必出、保留顺子、同点连出、清空、选色、报单拦截、反转奖励和末手转盘。随机罚摸不能代替可靠拦截 |
| 9.2.2 反制与无牌 | [会话测试](../../src/test/java/dev/gameplat/common/game/colorcards/session/ColorCardsStrategySessionTest.java)验证转盘版用汽水刚摸到的反转反制普通摸二。旧版牌例覆盖留盾应对更大惩罚和末盾获胜。三版牌组都测了摸空后让过一次及判平。完整牌组含万能牌，僵局用构造存档恢复前一席的连续空过计数，验证最后一席结算 |
| 9.2.3 叫抢与加倍 | [牌力对照](../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/ai/PokerBiddingTest.java)覆盖分组、小散牌、大牌、叫抢倍数、最终回抢、亮底后两方分别评估。两轮无人叫牌后强制地主跳过加倍 |
| 9.2.4 出牌与配合 | [合法候选](../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/ai/PlayChoicesTest.java)以小手牌子集穷举对照 14 种牌型，并核对 20 张牌的跟牌筛选。[出牌测试](../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/ai/PokerPlayTest.java)覆盖三组约定牌例、让队友、必要时压队友、送单送对、拆炸收尾和公开记牌 |
| 9.2.5 代打策略 | [控制权与加倍](../../src/test/java/dev/gameplat/common/game/doudizhu/session/DoudizhuStrategyTest.java)验证真人已叫、已加倍时保留选择，未表态的叫抢、回抢和加倍一律放弃。普通和代打比较同一批出牌选择，包括炸弹、王炸。四色牌共用相同策略。这里只分配代打角色，未触发真实掉线 |
| 9.2.6 公平性与整局 | 固定本席、公开信息和策略种子，改变对手手牌、[暗底和等待时间](../../src/test/java/dev/gameplat/common/game/doudizhu/session/DoudizhuControlTest.java)、牌堆顺序、尚未公开的转盘格号、汽水判色或加倍选择，输入与意图保持一致。两名农民分别验证，互换其队友与地主的非公开牌不影响本席决定 |

**整局结果**　用可控时钟驱动会话，策略的选择必须在目标时间内生效。无解的自动动作沿用规则时钟，其余选择被拒绝就立即报告种子和步骤，不能等到真人超时再继续。共 600 局全部结束，未发现无法推进的种子。

- [四色牌 360 局](../../src/test/java/dev/gameplat/common/game/colorcards/session/ColorCardsStrategyMatchTest.java)覆盖 v1、v2、v3，每版 2、3、4 人各跑发牌种子 0～39，按 `910000 + 种子` 分配各席策略随机流。转盘版实际触发 117 次转盘，旧版未触发。
- [斗地主 240 局](../../src/test/java/dev/gameplat/common/game/doudizhu/session/DoudizhuStrategyMatchTest.java)使用发牌种子 0～239，按 `920000 + 种子` 分配策略随机流。三个席位均当过地主，地主胜 166 局，农民胜 74 局。18 局强制地主，35 局有人抢地主，74 局有人加倍。每局核对 54 张总数、零和计分和单次结算。两款游戏的奇数种子均有一席使用代打策略，以上数据仅说明测试覆盖，不能据此推断真人胜率。

**检查与复测**

- `./scripts/gradle17 --offline :engine:test --tests 'dev.gameplat.engine.games.*.ai.*' --tests '*StalemateTest' --tests '*SeatControlsTest' :test --tests '*Strategy*Test' --tests '*ColorCardsControlTest' --tests '*DoudizhuControlTest' --tests '*SeatControlLifecycleTest' --continue` 通过 82 项。复核中发现队友出三个 6、地主只剩公开的三个 7 时，保炸弹的代价会使另一名农民误让。先复现，再修正拦截优先级，补测明底 775 可让、余四张可能成炸和明底已打出的情况。另将缺 10 的 4～9 加 J 和完整 4～10 分成两副保顺牌例。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过。引擎 389 项，根工程 729 项，共 1,118 项，较第一组新增 42 项，无失败、错误或跳过。`python3 -B scripts/assets/verify_jar.py` 核对 577 个类、201 份资源、220 对语言键。`shasum -a 256 build/libs/*.jar` 本地构建散列为 `06c3d9c02fbb230b3af16c25e7a64048d177123acfb765b78f14009de0b57041`。未共享或部署。
- 未启动客户端或独立服。单人补齐、外观、混合战绩及实际对战体验留到[第三组](ai_plan.md#第三组--普通电脑开局与战绩)验证。

## 阶段 9 第一组

2026-12-26 · [公共控制与计时](ai_plan.md#第一组--公共控制与计时) 9.1.1～9.1.4 自动验证通过。Mac、JDK 17、Minecraft 1.20.1、Forge 47.4.28。`feature/ai` 自本地 `main` 的 `380fd2a` 开始。使用可控时钟和测试策略，未改变真人开局入口、网络协议或存档格式。

| 验收项 | 本组证据 |
| --- | --- |
| 9.1.1 席位与归属 | [引擎测试](../../engine/src/test/java/dev/gameplat/engine/control/SeatControlsTest.java)验证逻辑席、参赛者与可选实体分开，电脑无连接也能提交。原全真人联机视图、权限与旧存档测试通过。电脑接手期间原真人不能操作、看私牌、让座或恢复 |
| 9.1.2 视图与意图 | [四色牌会话](../../src/test/java/dev/gameplat/common/game/colorcards/session/ColorCardsControlTest.java)与[斗地主会话](../../src/test/java/dev/gameplat/common/game/doudizhu/session/DoudizhuControlTest.java)分别改变隐藏转盘和汽水结果、他人手牌与暗底，本席输入保持一致。错桌、错局、越席用牌、重复与迟到操作均被拒绝 |
| 9.1.3 公开时间 | 加倍可同时锁定，两个电脑均等 2 秒且等真人后才揭晓。王炸跳过跟牌，重新领出等 2 秒。无解只等原 3 秒。四色牌验证出牌后独立选色、末手直胜、双人反转、两版旧盾，以及转盘 2 秒、停针 1.5 秒和汽水两段处理完再开始下一次等待 |
| 9.1.4 失效与恢复 | [牌桌生命周期](../../src/test/java/dev/gameplat/common/world/table/SeatControlLifecycleTest.java)覆盖相同桌号与局号重载、拆桌后原址新局。两款会话验证暂停冻结、恢复沿用已用时间、换人撤销和结算一次。接手仍有效且时间不足时立即执行，截止点由原规则处理 |

- 针对性回归共 46 项通过。运行 `./scripts/gradle17 --offline :engine:test --tests '*SeatControlsTest' :test --tests '*ColorCardsControlTest' --tests '*DoudizhuControlTest' --tests '*SeatControlLifecycleTest' --tests '*MatchPermissionsTest' --tests '*RecipientPrivacyTest' --tests '*DoudizhuNetworkTest' --continue`。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过。引擎 357 项，根工程 719 项，共 1,076 项，新增 27 项，无失败、错误或跳过。`python3 -B scripts/assets/verify_jar.py` 核对 562 个类、201 份资源、220 对语言键，测试驱动未打包。`shasum -a 256 build/libs/*.jar` 本地构建散列为 `496d327c0535c0c5395c35b6582dc8b17f381b2fbb03b0d8f7c2f3a40ca50eb5`。未共享或部署。
- 审查中补齐了恢复与让座按钮权限，并保留结算期间的操作来源，防止策略释放后原连接重获私牌。等待期间只检查能否行动，到点才生成策略输入。测试已覆盖。
- 本组未启动真实客户端或独立服。正式策略从 [9.2.1](ai_plan.md#第二组--两款游戏的本地策略) 开始，游戏内单人补齐和混合开局在第三组，掉线代打和女仆联动分别在第四、五组。

## 两款游戏计时专项

2026-12-26 · [四组任务](../../DEVELOPMENT_PLAN.md#两款游戏计时专项)独立于阶段 8 和阶段 9。开发环境为 Mac、JDK 17、Minecraft 1.20.1、Forge 47.4.28。保留现有真人操作时限。只使用 [本机隔离联调](development.md#两款游戏的自动操作联调)，未更换整合包、共享候选或面板服。

**玩家最终验收**　2026-12-26 玩家确认已实际游玩两款游戏计时专项，反馈没有问题，同意 T4.2 通过。结合下方独立服联调与回归，四组 8/8 项完成。以下保留各轮当时的验证状态，阶段 9 的电脑与托管另验。

### 当前规则 · 动作按钮与 3 秒进度条

> 下表记录计时专项验收时的实现。后续 CF4 调整了读条位置，CR2 增加公开跳过确认，现行行为见[自动操作与公开展示](gameplay.md#自动操作与公开展示)。

| 分组 | 核对内容与证据 |
| --- | --- |
| T1 斗地主 | [自动过牌测试](../../engine/src/test/java/dev/gameplat/engine/games/doudizhu/round/AutomaticPassTest.java)覆盖无解、按钮操作、超时、炸弹、王炸和收尾。普通出牌后两席无解且均未点击时依次在第 4、7 秒过牌，第一席过牌不阻塞下一席。旧过牌存档按当前席剩余时间续计，最多再等 3 秒。 |
| T2 四色牌 | [自动操作测试](../../engine/src/test/java/dev/gameplat/engine/games/colorcards/AutomaticActionTest.java)与[连续惩罚同步](../../src/test/java/dev/gameplat/common/game/colorcards/sync/ImmediatePenaltySyncTest.java)覆盖摸牌、空过、奖励、两次无解分别点击或到期、跨洗牌及汽水罚摸后重新获得 15 秒反制。 |
| T3 计时与输入 | [斗地主实际收包](../../src/test/java/dev/gameplat/common/game/doudizhu/session/DoudizhuAutoPassSyncTest.java)与[四色牌实际收包](../../src/test/java/dev/gameplat/common/game/colorcards/sync/RecipientPrivacyTest.java)比较换掉暗牌后的公开视图。另验每个自动窗口仅有一个动作按钮，使用本人 3 秒进度条。覆盖查看键、预选、收起、动作与指针切换、重复点击。 |
| T4 恢复 | 构造旧版快照和 NBT 副本，核对王炸剩余 2.5 秒、四色牌已处理的摸牌和罚摸不重播。验证 2,999 与 3,000 毫秒边界、清档、断线、归座、暂停和接替。未使用或覆盖玩家存档。 |

- **斗地主三端**　`buttond26` 用[三端自动回归](development.md#三端自动回归)验证两条路径。第 54 个操作窗口，C 端截取 `AUTO_PASS.png`，手牌上方只有「不要」，底部保留本人进度条。驱动通过界面点击，服务端在该席可操作后 651 毫秒收到并执行，公开时限为 40 秒。第 15、55 个窗口无人点击，分别在 3,016、3,020 毫秒后自动过牌。地主春天结算 +4、−2、−2，双桌计分、原桌重开和重启恢复通过。重启后叫地主剩余 17,748 毫秒，两个排行榜均未重复记分，三端恢复原局。

- **四色牌双端**　`buttonc26` 用种子 136910 复验。A 等待 3,013 毫秒自动摸牌，紧接着 B 在自己的回合开始后 852 毫秒通过界面点击「摸牌」。两次手牌和牌堆各只变动一张。其余两次自动摸牌分别用 3,002、3,019 毫秒。首两次公开剩余时间两端一致，分别为 29,986 和 29,999 毫秒。B 端 `DRAW.png` 显示对手正常行动圆环，`DRAW_NEXT.png` 显示本人单个「摸牌」按钮和进度条。整局结算、原桌重开通过。

两轮均由脚本操作实际客户端。截图保存在各自的 `run/trio/<角色>/automation-<用例名>/screenshots/`。客户端和独立服均已退出。T4.2 中实际点击和等待的手感仍待玩家确认。

**本地包**　`./scripts/gradle17 --offline clean build --continue` 通过，引擎 315 项、根工程 654 项，共 969 项，无失败、错误或跳过。`python3 -B scripts/assets/verify_jar.py` 校验 524 个类、200 份资源和 216 对中英文键。包内无联调驱动或旧倒计时提示类。JAR 为 1,549,097 字节，SHA-256 为 `94b8c44a00f7a162f22566a879f2a76f2a2dd782263b210521adbf05bc8b9991`。四色牌 v16、斗地主 v3，客户端与服务端须使用同一份新包。

**推送前复核**　补测旧存档 `blocked`、`same_turn` 恢复。修复同批收到双人反转和放弃事件时旧奖励提示残留，两条测试在修复前复现、修复后通过。修复本席自动窗口到期后、服务端推进前进度条短暂回跳，复核本人、他人、旁观和暂停。重新运行 `./scripts/gradle17 --offline clean build --continue`，引擎 317 项、根工程 657 项，共 974 项，无失败、错误或跳过。`python3 -B scripts/assets/verify_jar.py` 通过，JAR 为 1,549,875 字节，SHA-256 为 `0a0bbe1fcba8dbc8a1faae330f622744134bfb52acb506d8aab06bcb43888d33`。上面的独立服联调来自前一版，这两处显示修复尚未复测实机。T4.2 仍待玩家反馈。

### 历史验证 · 3 秒只读倒计时

以下是改用单按钮前的记录。首轮回归发现三个测试仍按旧版自动窗口处理。将布局与提交用例改为验证无按钮和不能创建请求，整局驱动改用服务端时钟推进，惩罚联调核对被拒的操作不产生公共事件。

- **斗地主三端**　`pass3a26` 采用[三端自动回归](development.md#三端自动回归)。服务端记录 7 次自动过牌。前两席分别等待 3,000、3,000 毫秒，全部样本为 2,999～3,000 毫秒（逐刻采样）。各端在开窗时看到的公开时限为 40 秒，有解时仍能正常提交「不要」。B 端 `screenshots/AUTO_PASS.png` 仅显示本人 3 秒倒计时，没有按钮和查看键提示。地主春天结算 +4、−2、−2。验证双桌、原桌重开、断线归座、全员离线暂停和重启去重。重启后叫地主剩余 17,798 毫秒，两榜未变，三名玩家恢复原局，服务端报告 `PASS`。

- **四色牌双端**　`draw3a26` 用种子 136910 复验。服务端连续两席自动摸牌分别用 3,010 和 3,000 毫秒，其余两次用 3,004 和 3,046 毫秒。A、B 在前两个窗口分别收到相同的公开剩余时间 29,989 和 29,999 毫秒。两端核对默认自由环顾、查看时无操作权限、客户端拒绝创建摸牌请求。B 端 `screenshots/DRAW.png` 显示正常对手回合，`DRAW_NEXT.png` 只有本人 3 秒摸牌提示。双方各记一局，原桌重开通过。

两款游戏均使用[隔离联调步骤](development.md#两款游戏的自动操作联调)。截图在对应的 `run/trio/<角色>/automation-<用例名>/screenshots/`。客户端和独立服都已退出。T4.2 待玩家实际体验等待与动画节奏，自动联调没有模拟真人按键手感。

**本地包**　`./scripts/gradle17 --offline clean build --continue` 通过，引擎 314 项、根工程 652 项，共 966 项，无失败、错误或跳过。`python3 -B scripts/assets/verify_jar.py` 校验 525 个类、200 份资源和 217 对中英文键，未打包测试驱动。JAR 为 1,551,315 字节，SHA-256 为 `73720de7231452b3f21190ca9ca323164cf6ebd21b2e88cc2b86e7329884adf6`。四色牌 v16、斗地主 v3，需两端使用同一份新包。

### 历史验证 · 4 秒与提前确认

以下是变更前的验证记录，保留旧包散列及当时的输入方式供追溯。

**联机记录**

- `timings26` 第一次试跑时，副桌测试驱动将新出现的自动摸牌窗口误认为必须出数字牌，测试服报错退出。修正驱动，改用新世界重跑。
- `timingb26` 在 `-Ptrio -PtrioTest=timingb26 -Ppair=server/a/b/c` 下三端运行。18:40:30 地主出牌，31 秒与 35 秒两席依次收到 `WAIT_PASS`，公开剩余均为 40 秒，39 秒地主重新出牌。后续两席均走过提前确认。地主春天获胜，净分 +4、−2、−2。核对两桌持续显示、各自计分、重送去重、原桌重开、TableC 断线归座、全员离线暂停。用 `stop` 停服后原目录重启，再次读取两榜无重复入账，原局叫地主阶段剩余 17,750 毫秒，三端归位后服务端报告 `PASS`。
- `timingcc26` 双端首轮使用种子 683。服务端第 9 个窗口等待 4,035 毫秒，第 14、16 个窗口提前确认分别用 898、893 毫秒。两端公开时限均为 30 秒，各结算一次，重开局号一致。
- `ccnext26` 以 `-Ptrio -PtrioColors -PtrioTest=ccnext26` 和 `-Ppair=server/a/b` 复验连续两人无解。固定种子 136910，第 3 个窗口 A 等满 4,008 毫秒自动摸牌，第 4 个窗口 B 随即开始计时，800 毫秒后提前确认。两端公开时限均为 30 秒，后续两次确认分别用 688、683 毫秒。整局双方各记一次，原桌重开成功，服务端报告 `PASS`。
- `ccscreen26` 用相同牌序在前台 B 连续留图。对手行动时 `DRAW.png` 只显示正常圆环，本席行动时 `DRAW_NEXT.png` 显示「4 秒后自动执行『摸牌』」及左 Alt 提前确认提示。A 等待 4,026 毫秒，B 用 1,000 毫秒提前确认，整局及重开通过。斗地主本人提示见 `timingb26` 的 C 端 `AUTO_PASS.png`。截图在各自隔离目录的 `screenshots/` 下，联调客户端与服务端均已退出。
- 自动联调按实际客户端个人视图发送操作，真实按键、鼠标手感和整体等待节奏留给玩家体验确认。阶段 9 的 AI 联调另计。

**构建与验收**　`./scripts/gradle17 --offline clean build --continue` 通过。引擎 313 项、根工程 650 项，合计 963 项，失败、错误和跳过均为 0。T1.1～T4.1 共 7 项已通过，T4.2 保留玩家体验反馈。

**本地包**　`python3 -B scripts/assets/verify_jar.py` 通过。两次干净构建的 JAR 均为 1,550,532 字节，SHA-256 为 `756b5db1421c95aa4dc3c7aa5194f5974ede1c5490d593d49205a1bc7158d365`。核对 525 个类、200 份资源、218 对中英文键，包含共用计时与提示类，未包含联调驱动。四色牌协议 v16、斗地主 v3，联机须一起更新。

## 开发环境验证 · 2026-12-16

- 在本机 Mac 使用现有 JDK 17 和 Gradle 离线缓存。由本地已退出的 Check211 测试世界各复制一份至 `run/play/saves/Playground` 与 `run/automation/saves/Automation`。两套运行目录共约 40 MB。原 `run/client` 保留。
- 试玩与自动测试客户端同时进入各自的中文创造世界。试玩端在启动后通过客户端资源重载读到新增测试资源，测试端单独退出后，试玩端仍运行。随后通过本机 JDI 将临时类方法返回值从 1 改为 2，并在同一进程确认生效。两端均已退出。
- 使用临时验证脚本测试，未手动点击 Cursor 的附加按钮或按 F3 + T。未测试 Windows、数据包重载和游戏业务类的热替换。普通构建与试玩快照已核对不含验证类。用法见 [固定试玩与热更新](development.md#固定试玩与热更新)。

## 阶段 1 验证记录

下表中的构建产物、干净服务端、开发客户端和开发服务端四行，是改名前用旧模组 ID `game_plat`、显示名 Game Plat 测得的结果。改名后的复测见「改名复测」一行。

| 项目 | 本机结果 |
| --- | --- |
| 开发工具 | macOS 15.5 ARM64，Gradle 8.8，ForgeGradle 6.0.42，项目 JVM 17.0.21.1，系统默认 Java 21.0.7 |
| 来源 | 官方 Forge 1.20.1-47.4.28 MDK，通过官方 SHA-1 校验 `eee9145e892bb5ca5fe72323bd81c8522c53417f` |
| 构建 | `./scripts/gradle17 build` 通过（22:22 用 `--rerun-tasks` 复测）。engine 两项标识测试均通过 |
| 构建产物 | `build/libs/game_plat-0.1.0-SNAPSHOT.jar`，3,281 字节，含 GamePlat、GameId、mods.toml 和 pack.mcmeta。可复现构建，复测后校验值不变 |
| SHA-256 | `e5ee84d681c15994b540f71c683fe664587fa51b4e1e3272bb8ac2941c7f5a41` |
| 干净服务端 | Forge 安装器创建的本机服务端，仅加载上述模组 JAR。日志出现 Game Plat 初始化和 Done，已正常停服。记录在本机 `.local/server/final.log` |
| 开发客户端 | `runClient` 启动后，模组列表显示 Game Plat 0.1.0-SNAPSHOT，主菜单显示 3 mods loaded。新建单人世界并进入，保存退出后关闭游戏，Gradle 报告构建成功 |
| 开发服务端 | `runServer` 中 Game Plat 初始化，`Done (2.389s)`。控制台输入 `stop` 后保存并停服，退出码 0。此前 `runServer` 不转发控制台输入，已在 `build.gradle` 补上 |
| 改名复测 | 23:05 模组 ID 改为 `pekora_game_plat`、显示名改为 Pekora Game Plat。`build` 与 `--rerun-tasks` 复测均通过，产物为 `build/libs/pekora_game_plat-0.1.0-SNAPSHOT.jar`，3,307 字节，SHA-256 `e40391f132c3262674e3f82d8afefce7d352e54b8f941dcf130936b604912870`，两次一致。JAR 内 mods.toml 的 modId 与 displayName 为新值。`runServer` 日志出现 Pekora Game Plat 初始化和 Done，`stop` 后正常停服。阶段 2、3 已用新 ID 在开发客户端进入世界并验证桌椅与房间交互。干净服务端仅验证过旧 ID，干净 Forge 客户端加载发布 JAR 仍待测 |
| 默认 Java | 测试结束后 `java -version` 仍为 21.0.7 |
| Gradle JVM | 终端经 `scripts/gradle17` 使用 JDK 17；Cursor 任务调用同一脚本；Cursor Java 扩展的 Gradle 导入经 `.vscode/settings.json` 指向 JDK 17，实际进程运行在 JDK 17 上 |
| 失败记录 | 开发客户端前三次启动失败：Gradle 缓存 zip 损坏、下载网络超时、连上来自已删除的 `.local/gradle-8.8` 的旧守护进程。前两次重试后恢复；第三次结束该空闲守护进程后解决。日志在本机 `.local/client*.log` |
| EULA | `run/server/eula.txt` 与 `.local/server/eula.txt` 均为 `eula=true`，用户已确认是本人接受 |
| 未覆盖 | 未用干净的 Forge 客户端加载发布 JAR；未从 Cursor「运行任务」菜单单独点击启动（任务调用同一脚本） |

## 阶段 2 验证记录

- 2026-12-16 · 2.1.1 通过。Mac、JDK 17、Forge 47.4.28 开发客户端在独立世界副本中打开创造模式「功能方块」页，自动执行数字键换入快捷栏操作。客户端确认两种物品与对应方块 ID 匹配，集成服务端确认前两格为 64 个 `color_cards_table` 和 64 个 `game_chair`。
- 常规离线编译和构建通过，检查发布 JAR 未包含临时验证类。模型缺失警告符合本任务预期，中文名称与模型留给 2.1.2。未验收多格放置、独立服联机或对局。

- 2026-12-16 · 2.1.2 通过。首次启动未找到测试副本，调整副本位置后在 Forge 开发客户端验证「四色牌桌」「桌游椅」名称、创造栏图标和世界模型。测试脚本直接在副本放入方块，桌面高 15/16 格，椅面高 10/16 格。两种模型各 54、36 个面均使用原版橡木纹理。截图保存在本机 `.local/check212/`。常规离线构建通过，发布 JAR 含 8 个资源文件，无临时测试类。

- 2026-12-16 · 2.2.1 通过。Mac、Java 17、Forge 47.4.28，独立测试世界副本 Check221。开发客户端的集成服务端通过物品使用入口执行放置，复测 20 项通过。覆盖中心支撑、玩家阻挡、建筑高度、世界边界、上下两层方块及水和岩浆、Forge 取消后恢复草丛、跨区块与相邻桌、重叠拒绝、移除边格后邻桌完整、原地重放、生存与创造消耗。客户端收到桌心、边缘和英文空间不足提示。已检查中英文键一致，未人工试玩。
- 常规离线构建及 JAR 内容检查通过。退出时出现一条 OpenAL Stop 错误，未影响检查结果。正式掉落、持久化和独立服务端联机未在本轮验证。

- 2026-12-16 · 2.2.2 自动检查通过。Mac、JDK 17、Forge 47.4.28。修正临时测试脚本的相对存档路径判断后，隔离客户端 Check222 共 32 项通过，含上轮放置回归、四向放置和客户端正面木纹标记。四向各检查 2,304 个桌面采样点，另检查立柱、底座、桌下空间、玩家宽度的四角通行与四边阻挡。常规离线构建通过，JAR 有四向资源，无临时检查类。测试脚本未修改试玩世界。
- 2026-12-16 · 用户在固定试玩世界完成首次手动体验，反馈没有发现问题。已补充桌椅代码注释，未改变运行逻辑。

- 2026-12-16 · 2.2.3 通过。Mac、Java 17、Forge 47.4.28，隔离客户端 Check223。修正测试中相邻桌的预期朝向并仅在自动化目录关闭失焦暂停后，49 项检查通过。四向各测 16 种有椅和缺椅组合，含双人到四人全部 11 种布局。覆盖偏位、高差、错向、先放椅、相邻桌归属、拆桌不改绑、补椅、客户端靠背与碰撞，以及此前的放置回归。常规离线构建及 JAR 检查通过。按任务看板将计划中桌子独立标识归入 2.3.1，与方块实体一起实现。未测试坐下或开局。

- 2026-12-16 · 2.3.1 通过。Mac、Java 17、Forge 47.4.28，在 2.2.3 世界副本 Check231 上两次启动隔离客户端。首次 24 项检查覆盖旧桌首次访问补 ID、相邻桌独立、仅桌心保存 ID、拆桌重放与复制物品不继承 ID。远处区块实际卸载并重新创建方块实体后 ID 不变。重启后 3 项通过，四张桌子的 UUID 逐一匹配，边缘占位保留且没有额外方块实体。常规离线构建与 JAR 内容检查通过。验证范围为集成服务端的桌子身份，未测试独立服或对局快照。

- 2026-12-16 · 2.3.1 后启动手动试玩世界 `Playground`，退出日志确认各维度保存完成。收尾执行 `./scripts/gradle17 --offline :engine:cleanTest build` 成功，重新运行的 2 项引擎测试均通过。此次构建未重跑上述客户端场景。

- 2026-12-16 · 2.3.2 通过。Forge 47.4.28 隔离客户端 Check232，修正本机测试脚本的语言预期和消息等待后，集成服务端通过物品交互入口触发 17 次点击，逐次核对客户端中文提示。覆盖桌心与外围八格、从零到四把椅子、共用位置的椅子转向邻桌及移除椅子。中英文键一致，离线构建和 JAR 检查通过。未人工验证鼠标准星命中、英文显示或独立服。

- 2026-12-16 · 2.4.1 通过。Mac、Java 17、Forge 47.4.28，集成服务端 Check241。通过玩家破坏入口依次拆除生存模式九格、创造模式桌心和一处边缘。生存每次只掉一张无附加数据的桌子，创造不掉落。11 次均清空九格及方块实体，邻桌九格和 ID 保留，独立椅子保留，原地重放获得新 ID 并识别原椅。单拆椅子掉一把椅子且桌子 ID 不变。关闭方块掉落后拆边缘无掉落。离线构建及 JAR 检查通过。未验证爆炸、独立服或人工操作。

- 2026-12-16 · 2.4.2 阶段综合验收通过。Mac、Java 17、Forge 47.4.28，集成服务端。首次脚本清空提示导致渲染空值异常，改用只读检查，在全新 Check242b 副本两次启动。两桌朝向不同，重进前后 UUID 分别保持不变，桌心和边缘分别显示 3/4、2/4。生存拆第一桌边缘只掉一张无附加数据的桌子，中间椅子保留且未转归邻桌。原地重放后第一桌换 ID 并恢复 3/4，邻桌 ID 不变且仍为 2/4。共核对 11 条提示，渲染异常未再出现。第二次日志有一条 OpenAL Stop 错误，未影响上述检查。离线构建和 JAR 检查通过。未验证独立服多人交互。

## 阶段 3 验证记录

- 2026-12-16 · 3.1.1 通过。Java 17，执行 `./scripts/gradle17 --offline :engine:cleanTest build`，7 项引擎测试全部通过。新增 5 项覆盖四色牌 2～4 人及边界、重复标识、未知标识、非法范围和固定人数。检查发布 JAR 含四色牌定义及注册表，无测试类。未启动 Forge 验证初始化日志，尚未接入房间开局流程。

- 2026-12-16 · 3.1.2 通过。Java 17，`./scripts/gradle17 --offline :engine:cleanTest build` 全部 12 项通过。新增 5 项覆盖 11 种有效椅位布局、重复入座和占位冲突、房主离开与重入、席位复用、空房重置、成员快照及玩法人数上限。JAR 包含 GameRoom 及成员、入座结果类型，无测试类。尚未接入世界乘坐和联机。

- 2026-12-16 · 3.1.3 通过。Java 17，`./scripts/gradle17 --offline :engine:cleanTest build` 共 17 项通过。新增 5 项覆盖权限、重复准备与取消、2～4 人成员变动、房主交接、重置准备和固定三人玩法。JAR 含开局校验类型，无测试类。仅校验房间条件，网络请求及桌子身份校验留到 3.3.5，发牌留到阶段 4。

- 2026-12-16 · 3.2.1 通过。Java 17、Forge 47.4.28，执行 `./scripts/gradle17 --offline -Pautomation -I .local/check321/init.gradle runClient`。隔离世界 Check321 通过测试入口挂载，四向椅位均朝向桌面，客户端和服务端玩家原点均为 Y=216.975（椅子方块 Y=217，椅面 Y=217.625）。检查隐形实体、重新定位不锁视角、不写入存档、空座与离座后回收。常规离线 build 和 JAR 检查通过，无测试类。`./scripts/gradle17 --offline runServer` 启动至 Done，控制台 stop 正常停服。未验证右键、第三人称视觉贴合或多人联机。

- 2026-12-16 · 3.2.2 通过。Mac、Java 17、Forge 47.4.28，隔离客户端 Check322。首次直接设置服务端潜行状态未触发离座，改用客户端潜行键后通过。通过服务端物品交互入口验证四向入座、重复点击、模拟玩家抢座、无配套桌拒绝、Forge 取消乘坐后回滚、起身释放、快速重坐。三次落在椅背后，一次后方被挡落在侧边。中英文键一致，`./scripts/gradle17 --offline :engine:cleanTest build` 17 项测试和 JAR 检查通过。runServer 启动至 Done 后 stop 正常退出。真人双客户端抢座、手动坐姿体验与异常离座待验。

- 2026-12-16 · 3.2.3 通过。Mac、Java 17、Forge 47.4.28 隔离客户端 Check323。真人客户端角色和 Forge 模拟玩家分坐邻桌，拆椅、补椅重坐、拆桌边缘均释放本桌对应绑定，邻桌不受影响。远处桌子搭配模拟玩家实际卸载重载，旧座位回收，桌子 ID 保留且房间为空。客户端在座时退出，注销事件末尾确认已下座、座位移除、房间为空。Check322 四向起身与重坐复测通过。离线 :engine:cleanTest build 共 17 项通过，JAR 含 SeatEvents 且无临时测试类，runServer 启动至 Done 并正常 stop。未验证双客户端断网、真人坐姿和起身体验。

- 2026-12-16 · 用户试玩 3.2.3 未发现问题，确认新增开局前同桌直接换座。3.2.4 通过自动检查。Forge 47.4.28 隔离客户端 Check324 通过服务端交互入口与模拟玩家验证占位拒绝、点击自己、跨桌拒绝、房主与已准备成员换座、旧椅立即复用、两次客户端位置与朝向同步、拆旧椅、潜行落点及房主转移。离线 :engine:cleanTest build 全部 19 项通过，JAR 无临时检查类。新换座功能尚未人工试玩。正式对局接入时须验证开局后不允许换座。

- 2026-12-16 · 3.2.5、3.2.6 通过。Mac、Java 17、Forge 47.4.28 隔离客户端 Check326。修正测试的房主交接预期并等待潜行松键同步后，客户端角色与模拟玩家通过独立椅子占用、换座、起身、拆椅、同桌与跨桌切换、房主交接、失败保留准备状态、旧桌拆除、坐船不切换验证。退出日志有一条 OpenAL Stop 错误。离线 :engine:cleanTest build 19 项通过，JAR 无临时测试类。尚未人工试玩或双客户端验证，未接入第三方座椅及正式对局。

- 2026-12-16 · 3.3.1 通过。Mac、Java 17、Forge 47.4.28，隔离客户端 Check331 与 Forge 模拟玩家。首次脚本在拆桌后仍读取旧桌，修正后重测。客户端连接读取 12 个实际房间包，逐个解码检查无额外字节并核对缓存。覆盖右键旁观只读、入座、准备和取消准备按钮状态、同桌换座、房主交接、允许开局、跨桌、独立椅子清空、拆桌与超距清空。状态不变未重复发包。准备状态由测试脚本在服务端设置。离线 :engine:cleanTest build 共 19 项通过，JAR 检查及 runServer 启动和 stop 正常。尚未验证双客户端、正式对局私牌隔离或实际按钮操作。

- 2026-12-16 · 3.3.2 通过。Mac、Java 17、Forge 47.4.28 隔离客户端 Check332。用模拟成员和服务端测试状态采集旁观、准备、取消准备、房主等待与开局画面。中英文分别检查 35 组布局尺寸和 GUI 缩放 1～4 截图。修正缩放 1 面板过小及缩放 4 新手提示遮挡标题，最终中文复测通过。中文中间一轮退出出现 OpenAL Stop 错误。引擎 19 项、离线构建、JAR 检查和独立服启动停服通过。尚未接入点击、Esc 收起及右键环顾。

- 2026-12-16 · 3.3.3 按试玩反馈修改后自动验证通过。Mac、Java 17、Forge 47.4.28，隔离客户端 Check333 使用玩家和模拟成员。通过客户端原版物品交互入口验证点击椅子不连用、入座后无面板且鼠标由世界捕获、点击本桌才打开。界面事件验证移动指针不转视角、模拟开面板时右键未释放不会环顾、松开再按可环顾、背包和聊天恢复、Esc 收起保留座位、收起后原版暂停菜单可打开。另测普通更新及邻桌点击不重开、桌边重开、潜行起身、旁观转入座、聊天期间换桌和离座。初版一次退出有 OpenAL Stop 错误，新版两次复测未再出现。`./scripts/gradle17 --offline clean build` 通过（根工程 5 项协议与状态测试、引擎 19 项），JAR 不含临时检查与测试类，`runServer` 启动至 Done 后 stop 正常退出。新版尚未用真实鼠标键盘、第三方界面或双客户端联机验收。

- 2026-12-16 · 3.3.3 修订版用户试玩反馈「没问题」。第三方界面与双客户端仍未验收。

- 2026-12-16 · 3.3.4 自动验证通过。Mac、Java 17、Forge 47.4.28，隔离客户端 Check334 与模拟成员。脚本点击面板，通过实际网络包验证旁观只读、入座自由视角、按钮外点击与错误桌号无效、连点准备、确认前不收起、确认后恢复自由视角、重开取消、拒绝过期请求和再次准备。截图核对左上角「四色牌 · 2/4 人 · 已准备」。验证房主交接、他人准备时房主面板保留及离座清空。离线干净构建通过（根工程 7 项、引擎 19 项），JAR 无临时测试类，独立服正常启动与停服。未进行真人双客户端联机、网络延迟及英文等待提示实机检查。开始按钮尚未接入。

- 2026-12-16 · 3.3.5 自动验证通过。Mac、Java 17、Forge 47.4.28，隔离客户端 Check335 使用房主与模拟成员验证人数不足、未准备、非房主、旁观者、错桌、过期及换桌后旧请求不生效。连点后房主面板收到「开局校验通过」，保留座位和准备状态，取消准备再准备会生成新的开局机会。引擎测试覆盖重复请求、换座、房主交接及规则重置。`./scripts/gradle17 --offline clean build` 通过（根工程 8 项、引擎 22 项），中英文键一致，JAR 不含临时检查类，独立服正常启动和停服。客户端退出时出现一条 OpenAL Stop 错误，发生在脚本通过后。未做真人双客户端联机、英文界面实测或正式对局切换。

- 2026-12-16 · 3.4.1 本机双客户端同时在线验证通过。Mac、Java 17、Forge 47.4.28，`run/pair/server` 仅监听 `127.0.0.1:25566`。`run/pair/a`、`run/pair/b` 分别以 TableA、TableB 登录，两个客户端连续 40 tick 都看到相同的两名玩家且 UUID 不同，服务端 `list` 显示 2/2。三个进程正常退出。普通服配置未改，未使用固定试玩存档。复测出现 Forge 登录握手超时，尚未定位根因。未做双端抢座、准备、房主和换桌检查。

  - 首轮直接成功，随后三轮至少一个客户端未能进入世界。末轮两个客户端都在自动登录超时后通过临时验证脚本各重新直连一次，21:59:09 JST 服务端再次确认两人在线，随后保存并停服，三个进程退出码均为 0。重试仅在 `.local/check341` 验证脚本中，正常客户端需手动重连。按用户要求暂停，未执行本轮最终 `clean build` 或发布 JAR 检查。

- 2026-12-16 · 普通开发服设置 `online-mode=false`，通过 `./scripts/gradle17 --offline runServer` 确认仅监听 `127.0.0.1:25565`，日志显示离线模式。启动完成后用 `stop` 保存并正常停服，未做普通服玩家登录测试。

- 2026-12-16 · 3.4.1 登录排查。禁用验证脚本重试后第三轮复现，A 的 TCP 接收队列积压 131,604 字节，LOGIN 阶段自动读取开启但收包统计为零，B 正常。更换 Selector 仍复现，已撤销。底层触发原因未确定。仅双人测试客户端在第 60 tick 检查，符合条件时对原连接请求一次读取。
  - Mac、Temurin 17、Forge 47.4.28。连续三轮共六次首次连接成功，其中 A 两次触发辅助读取后 4 ms、5 ms 收到首包。每轮两端连续 40 tick 看到两个不同 UUID，服务端 list 均为 2/2，三进程正常退出。未验证 Windows 或整合包。
  - 排查前后均执行 `./scripts/gradle17 --offline clean build`，根工程 8 项、engine 22 项全通过。最终 JAR 90 个条目，完整性通过，无联调或检查类。另以 `-Ppair=a jar` 验证辅助类被排除。

- 2026-12-16 · 3.4.2 自动联机检查通过。Mac、Java 17、Forge 47.4.28，隔离独立服与两个真实开发客户端。首轮后台端点击准备时未显示面板。临时脚本关闭失焦暂停并增加操作间隔后，两轮完整通过，未修改模组逻辑。未单独确定首轮原因，未做人工体验验收。
  - 脚本协调同刻发送，服务端分别在第 563、490 tick 处理两人的同椅请求。TableA、TableB 各赢一次，均仅一人乘坐并成为房主。另一人入座后点击面板准备、取消、再准备，两端成员、椅位、房主、准备及按钮状态与服务端视图一致。
  - 房主跨桌后原桌剩余成员接任并清除准备，两人再次同桌后原桌清空。重发旧请求以及用旧桌 ID 配新桌当前版本发送准备、取消和开局，均未误改两桌。新桌正常准备有效。两轮结束均 2/2 在线，服务端保存并正常停机，两端退出。
  - `./scripts/gradle17 --offline clean build` 30 项全部通过，JAR 完整且不含 Check342 或 devpair。重复进出、断线、拆桌及实体清理留给 3.4.3。

- 2026-12-16 · 3.4.3 阶段综合验收通过（17/17）。Mac、Java 17、Forge 47.4.28，本机独立服隔离世界，两个真实开发客户端 TableA、TableB。脚本使用完整 3×3 桌子，逐步比对客户端和服务端的房间视图、实际乘坐关系、乘坐实体编号及位置。
  - 双方关闭面板仍在座。B 两次潜行起身再入座，旧实体消失。B 准备后 A 主动断开网络连接，B 接任房主并清除准备，A 以同一 UUID 重连时未占旧座，重新入座后为普通成员。
  - A 往返两桌后 B 跟随，换桌复用乘坐实体。两人均在座时先拆第二桌边缘，再入座第一桌拆桌心。两次均清空原房间、客户端面板与乘坐绑定，测试区域座椅实体归零，九格桌体消失，椅子方块保留。
  - 前两轮临时脚本分别遇到下一步抢先执行和读取已删除桌子的房间。改为两端核对后再操作，并在拆桌前保留房间引用，完整复测通过。结束时 2/2 在线，三个进程正常退出。离线干净构建 30 项通过，JAR 完整且无临时检查类。这轮为自动验证，Windows 和整合包仍待测。

- 2026-12-16 · 用户在本机双人世界试玩，TableA 和 TableB 同时在线，看到开局校验通过，反馈未发现玩法或交互问题。两客户端正常退出，服务端执行 `stop` 后确认各维度保存完成。
  - 试玩时双端为英文。退出后将普通客户端和双人 A、B 改为简体中文，固定试玩和自动化客户端原已是中文。核对五处 `lang:zh_cn`、原版中文资源校验值和模组 26 条中文翻译，未重新启动窗口检查画面。

## 首次试玩验收清单

阶段 1～4 使用基础模型、原版纹理和程序绘制。阶段 4 做最小换肤测试，阶段 6 完成田园主题与局部换肤验证。

阶段 1 的启动里程碑已通过，干净客户端加载发布 JAR 仍待补测。阶段 2 已验证注册、模型、多格放置、四向、碰撞与椅位归属。首次手动体验通过。桌子 ID 已通过区块重载和重启验证，拆除与重放已通过双桌综合验收。阶段 4 先跑通基础对局，再验证中断、权限和结算。没有通过的项目应写明复现条件。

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
