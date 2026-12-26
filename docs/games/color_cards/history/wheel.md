# 四色牌 W · 转盘与汽水验收记录

[三组任务](../plans/wheel.md) · [规则与存档](../implementation.md#转盘版规则与存档) · [当前交接](../../../../TASKS.md#四色牌转盘专项)

## 第一组 · 规则与存档

2026-12-26 · **W-01～08 自动验证通过，8/22 项。** 基线为 `feature/doudizhu` 的 `f1477a2`。这一组通过指定牌组或测试存档使用 v3，正常新开局和原桌重开仍发 v2 护盾牌。没有在玩家世界、独立服或面板服运行这批改动。

### 覆盖范围

| 项目 | 自动验证及结果 |
| --- | --- |
| W-01、W-04 | 改牌组前用 `LegacyShieldFixtures` 固定 v1、v2 的匿名席位、牌序、随机种子和计时。`LegacyShieldRoundTest` 从已用 1,234 毫秒的汽水响应恢复，连续用两张护盾挡住汽水与普通惩罚，核对护盾盖顶、罚摸已入手、最后一张、暂停与合法获胜。原有护盾牌例显式使用对应牌组。 |
| W-02 | `StandardDeckTest`、`CardZonesTest`、`RoundOpeningTest` 核对三版全牌序、唯一 ID、重复或混入、各无色首翻洗回、顶牌隔离和反复回收。两版 124 张牌仅四个位置不同。 |
| W-03 | `LegacyDeckTest`、`WheelPersistenceTest` 验证 NBT 往返、旧档保持版本、拒绝缺失字段、非法格号、计时或目标冲突、盾盘混入以及未知 v4。错误存档保留原文，不能被新局覆盖。 |
| W-05 | `WheelTimingTest` 逐格验证八格与四种摸牌量，含空椅、逆向、双人奖励和末牌胜利。`PlaySelectionTest`、`SinglePlayTest`、`TableColorsTest` 核对单出、禁止组合与自由接色。 |
| W-06 | `WheelSodaTest` 覆盖单瓶限制、四选一判色、连续未中至 8、跳过前先判定、直接罚摸与普通惩罚并存。新摸到的反转或跳过可反制，反制 15 秒，无解可立即接受或等 3 秒，普通惩罚上限 12。 |
| W-07 | `WheelTimingTest` 核对各段到期前 1 毫秒、到期、重复推进和迟到的 tick。+0 没有摸牌事件。两次 +8 的手牌数从 5 到 13 再到 21，分别测试第一批或第二批跨洗牌、牌量不足。下家拿到完整的 30 秒。 |
| W-08 | `WheelRecoveryTest` 把四段中途全员离席、重载及恢复的对局与连续运行对照，核对手牌、牌堆、随机流、公开事件和时间。另测恰好到期、部分断线、两批间接替和旧身份失效。`WheelPersistenceTest` 覆盖分段 NBT 与拆桌清除存档的入口 `TableMatchStorage.clear()`，确认没有后续发牌和结算。实际拆方块与战绩复验留至 W-20。 |

### 复核与命令

审查发现牌堆和弃牌都空时，上一席空过、下一席汽水命中，瓶子回收后仍带连续空过次数，导致展示期间的存档无法恢复。`aDirectSodaHitRestoresDuringTheEffectAfterAnEmptyPass` 在修复前复现。回收瓶子时清掉计数后，可读档并摸到瓶子。另补转盘停稳后的顶牌校验，损坏存档不能把自由接色改为指定色。

- `./scripts/gradle17 --offline :engine:test --tests '*Wheel*' --tests '*LegacyShield*' :test --tests '*WheelPersistenceTest' --tests '*LegacyDeckTest' --continue` 修复后通过，引擎 23 项、根工程 9 项。
- `./scripts/gradle17 --offline clean build --continue` 最终引擎 345 项、根工程 662 项，共 1,007 项通过，无失败、错误或跳过。旧版随机对局沿用原牌组，转盘版专项大样本回归仍在 W-18。
- `python3 -B scripts/assets/verify_jar.py` 校验 529 个类、200 份资源和 216 对语言键。本地包 1,561,396 字节，SHA-256 为 `05b752d80b21f60e4e0f621aeb49776340cd9f34e7d8214f05a629237730d97f`。没有交付候选包。

第一组结束时的下一项为[第二组 W-09](../plans/wheel.md#第二组--联机与客户端表现)。四色牌网络协议仍是 v16。需要先同步事件和恢复进度，再切换开局入口。正式牌面、动画、音效、独立服联调及整局试玩未验收。

## 第二组 · 联机与客户端表现

2026-12-26 · **W-09～17 自动验证通过，累计 17/22 项。** 基线为 `feature/doudizhu` 的 `f1477a2` 加第一组本地改动。已接入新开局和原桌重开，使用存档 v3、四色牌联机协议 v17。房间仍为 v6，斗地主仍为 v3。客户端和服务端须使用匹配的版本。

### 联机与操作

- **W-09～10**　`ColorCardsProtocolTest`、`WheelCodecTest` 验证握手版本判断、两路编解码、旧牌型编号和异常包。`WheelSyncTest` 对三名参与者、主动旁观者及附近观察者的下行包进行编码和解码。只改变未揭晓的转盘或汽水种子时，揭晓前各自的包字节不变。停针后才发第一批，第二批单独处理。+0 不产生摸牌。
- **W-11～12**　`WheelClientTest`、`WheelSyncTest` 覆盖暂停、换席、重连、漏包、重复及迟到更新。过渡期无可提交的决策。旧令牌、他人请求、转盘版用盾及汽水响应都被拒绝。`LegacyDeckTest` 从 v1、v2 旧局分别收尾、结算并原桌重开，核对战绩保留与新牌组。服务端与客户端依赖边界由构建和测试检查，真实独立服启动及握手留到第三组。

### 画面与音效

- **W-13～14**　[转盘牌与旧盾](../assets/table.md)覆盖手牌、顶牌、薄牌、语言、资源替换与缺图回退。`WheelRendererTest` 和 `WheelMotionTest` 校验各方位及旁观视角下的顶点、数字朝向、盘面与最高弃牌堆的距离、逐格停针与 +8 轻震。盘面在减速末段淡去数字和颜色，收到结果后亮格。下图为绘制顶点的离屏采样，依次为旋转、减速和四档结果。

![转盘六帧示意](../../../assets/color_cards/wheel-preview.png)

- **W-15～16**　`WheelClientTest` 用可控时钟逐毫秒比较手牌、桌面牌背和头像余牌。连续 +8 后再 +8 时，5 张先到 13 张，再到 21 张。覆盖两批分别跨洗牌、牌堆不足、+0、飞牌中途入座及没有事件时的对齐。第 2 秒揭晓，第 3 秒无汽水则开始回合，有汽水则传瓶，第 4 秒判色，第 5 秒开放操作。`SodaPlaybackTest` 单独复现普通反转后汽水命中跨洗牌，以及普通汽水命中前仍亮报单的场景。预选只显示目标和 `+?`，过渡期间可以环顾，不弹出汽水响应。
- **W-17**　`WheelSoundsTest` 和 `TableSoundsTest` 验证过格声随转速变化、落点音高、+0 不发摸牌声、跨洗牌整批只响一次、喷发和第二批独立，以及暂停、换桌、终局和重复更新。声音沿用[田园音效](../assets/feedback.md#桌心转盘)，测试判定触发时机，无实机试听。

### 复查与构建

复查修复三类问题。同包跨动作重复领取摸牌额度时拒收。飞牌中途重新入座时，只显示已落地的牌。直接命中汽水并跨洗牌时，保留整段动画和音效，报单金边随实际落点消失。

- `./scripts/gradle17 --offline :test --tests '*Wheel*' --tests '*LegacyDeckTest' --tests '*TableSoundsTest' --tests '*RingPreviewTest' --tests '*SodaPlaybackTest' --tests '*AnnounceAndEndAnimationTest' --tests '*HandArrival*' --continue` 通过 59 项。另执行 `./scripts/gradle17 --offline test --continue` 全工程回归，补充余牌不足的固定帧牌例后重新构建。
- 在 `scripts/assets` 下执行 `python3 -B -m cards.deck --check` 核对 75 张贴图。`python3 -B scripts/assets/test_verify_jar.py` 通过 8 项。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 从头执行全部 16 个构建任务。引擎 345 项、根工程 690 项，合计 1,035 项测试通过，无失败、错误或跳过。
- `python3 -B scripts/assets/verify_jar.py` 核对 540 个类、201 份资源和 220 对中英文键。本地包 1,597,549 字节，SHA-256 为 `2e1b2a4a5d2cead535a541e0804e432faa6f2e13c32b5cbc8d27ee407ee788a9`。普通构建和干净构建的摘要一致。
- `git diff HEAD --check` 通过。核对新增文件、文档链接与 Windows 试玩同步清单。新牌面与预览已在同步范围内，四份 Mac 素材生成及校验脚本仍只在源码仓库维护。

第二组结束时，[第三组 W-18～22](../plans/wheel.md#第三组--综合回归独立服联调与实际试玩验收)尚未开始。转盘版万局统计、独立服联调、实机光照与遮挡、资源包热重载、试听和实际整局试玩待验收。未替换共享候选或操作面板服。

## 第三组 · 自动回归与独立服

2026-12-26 · 仅执行 W-18～21。按用户要求暂缓 W-22 玩家整局验收。使用本机隔离副本，未更换共享候选、整合包或面板服。

### W-18 固定牌例与模拟对局

`WheelDeckRegressionTest` 验证固定牌序下的汽水未中、转盘 +8、后续汽水 +3 和最后一张转盘直接获胜。种子 136910 在 v2、v3 都能复现原首局 17 个决策窗口，窗口 3、4 连续无解，A 最后一张黄 2 获胜。该种子不触发转盘，继续用于双端计时。

`RandomMatchAcceptanceTest` 使用相同种子和随机策略分别跑 v2、v3。每版两人 3,334 局，三人、四人各 3,333 局。转盘版 10,000 局全部决胜，平均 135.2895 回合。共停针 33,771 次，+0、+2、+4、+8 依次为 8,472、12,524、8,457、4,318 次，转盘实际发出 93,420 张。末手直接胜不算停针。没有僵局或异常种子。

[五组策略脚本](../../../common/development.md#四色牌五组策略回归) `./scripts/colorcards/compare` 对 5.0.1、v2、v3 各跑 50,000 局。三版全部决胜，异常为 0，历史 A 组与基线完全一致。A 组沿用上面的牌例，不能与万局回归相加当成额外样本。

| 策略 | v2 平均回合 | v3 平均回合 | v2 超过 200 回合 | v3 超过 200 回合 |
| --- | ---: | ---: | ---: | ---: |
| A，有牌时 16% 主动摸牌 | 101.41 | 135.29 | 1,018 | 1,991 |
| B，10% | 78.24 | 98.71 | 384 | 906 |
| C，5% | 65.13 | 79.69 | 129 | 383 |
| D，有牌必出 | 56.53 | 68.26 | 49 | 175 |
| E，按余牌调整 | 64.04 | 80.01 | 116 | 411 |
| 合计，每版 50,000 局 | 73.07 | 92.39 | 1,696 | 3,866 |

转盘版五组合计 119,118 次停针，四档分别为 29,940、44,397、29,641、15,140 次。转盘实摸 328,478 张，随后汽水命中 1,813 次，另摸 10,067 张。平均回合较护盾版增加 26.4%，最长局从 775 回合变为 1,209 回合。玩家决策不同，不能直接换算为真人局时长。保留已确认的牌量和概率，待试玩观察节奏。

| 结果文件 | SHA-256 |
| --- | --- |
| `legacy.json` | `f72565d09db866c12a5fa65e0d42b0b4a46d6c62387a5a840ab90c2c4f821be8` |
| `shield.json` | `fed35a14f7ad2a65fbabb9f5dbe11272f79268ebe195884a4218fae8e2b8f9a3` |
| `current.json` | `d3c1c5a970d377633f8300c0036a0111a0d2111fddaa9baf5ad4347c06e9cdde` |

### W-19 同一局三端实测

[转盘三端测试](../../../common/development.md#转盘三端与重启测试)使用专用世界 `w3view27`。TableA 和 TableB 入座，TableC 在场外重载资源后订阅旁观。A 用本人令牌通过网络出牌，三端分别检查自己收到的公开快照、可见张数、动作权限和阶段。B 同时核对本人手牌。三端均正常退出，服务端记录 `[W-19] PASS 5 cases, 3 clients`。

| 局面 | 下家手牌 | 服务端开放操作 | 新回合首次观测余时 |
| --- | --- | ---: | ---: |
| +8，无汽水 | 5 → 13 | 3,044 毫秒 | 29,999 毫秒 |
| +8，汽水未中 | 5 → 13 | 5,025 毫秒 | 29,999 毫秒 |
| +0，汽水命中 | 5 → 5 → 13 | 5,023 毫秒 | 29,999 毫秒 |
| +8，汽水再 +8，第二批跨洗牌 | 5 → 13 → 21 | 5,025 毫秒 | 29,999 毫秒 |
| 最后一张转盘 | 保持 5 张 | 直接结束 | 无下一回合 |

同一局 `d95571a9-89a8-4271-8aaa-0e23d42f5499` 的下家实机截图依次为[停针](../../../assets/color_cards/wheel/DEAL.png)、[第一批入手](../../../assets/color_cards/wheel/DEAL_LANDING.png)、[汽水判红喷发](../../../assets/color_cards/wheel/SODA.png)、[第二批入手](../../../assets/color_cards/wheel/SODA_LANDING.png)、[21 张并开放操作](../../../assets/color_cards/wheel/OPEN.png)。第 2,025 毫秒停在 0 号格（+8），第 3,025 毫秒传瓶，第 4,025 毫秒判红命中。A、B、C 各自在发牌段的 450、415、449 毫秒首次观测到第一批入手，汽水段分别在 521、517、556 毫秒观测到第二批入手。客户端逐刻取样可能一次看到多张到达，服务端没有合批。所有端的最终手牌数相同。三端各自的原图在 `run/trio/<角色>/automation-w3view27/screenshots/`，按局 ID 查找。

首轮 `w3wheel26` 暴露两处遮挡及一个驱动问题。下家看到重复的 +8 文字，出牌者看到汽水威力遮住指针。末牌回执有时先于世界终局，驱动提前读取已移除的决定，A 端报错退出。该轮作废。改为等待同局终局快照、转盘展示时收起重复文字，`w3fix26` 五例通过。又将第一批飞牌轨迹向摸牌堆一侧偏移，保留原起落点和耗时。`w3view26` 复测通过。下家视角中，飞牌接近手牌时仍会短暂经过盘面下半部，上方指针与命中格可见。修复 W-21 复查发现的问题后另建 `w3view27`，上表和截图使用这次复测结果。

### W-20 独立服恢复与计时回测

Mac 本机 Minecraft 1.20.1、Forge 47.4.28、JDK 17。各用例均为 [隔离测试](../../../common/development.md#转盘三端与重启测试)，仅监听 `127.0.0.1:25566`。每轮使用独立标记世界，服务器用 `stop` 正常保存退出。

- `w3rec26` 使用 `-PtrioRecovery`。服务端用逻辑席位驱动真实方块实体。v1 从历史 SNBT 加载，v2 以同一牌例补齐两瓶汽水，分别结算、重送战绩、原桌重开至 v3。局 `af68ec2d-8593-4035-b669-8f57588faf33` 在转盘第一批 +8、发牌段已过 199 毫秒时全员离席。停服前和重启后同为 13 张、199 毫秒，牌序和战绩一致。恢复后第二批到 21 张，接替者取得控制，原令牌失效。重送旧局未重复记账。打出另一张转盘后拆掉测试桌，同址重摆无残留。
- `w3p26` 使用 `-PtrioTest=w3p26`，三端和两张实体桌并存。斗地主窗口 14 自动「不要」用 3,000 毫秒，窗口 15 通过界面点击用 800 毫秒。两桌各自结算，地主净 +4、两名农民各 −2。原桌重开、C 断线归位后全员离线。重启前后叫地主阶段余时均为 17,747 毫秒，两份榜单一致，三端均恢复原局。
- `w3cc26` 使用 `-PtrioColors`。首局种子 136910，A 的第 3 窗口等满 3,039 毫秒自动摸牌，B 的第 4 窗口点击「摸牌」用 800 毫秒。两端看到的两个公开时限分别为 29,959 和 29,999 毫秒。双方各记一局，原桌重开通过。回执修复后另用 `w3cc27` 重测，自动摸牌 3,031 毫秒，点击摸牌 1,000 毫秒。窗口 3 在 A、B 端分别显示剩余 29,969 和 29,968 毫秒，窗口 4 同为 29,999 毫秒。结算及重开再次通过。

自动化结果独立于玩家反馈。计时专项 T4.2、阶段 7 和 W-22 不因此勾选。

### W-21 构建与审查

先验收，再对照 `f1477a2` 检查三组差异和新增文件。首轮干净构建 1,039 项通过。复查规则与存档、私人回执与公开同步、渲染与音效、联调驱动、策略统计和交接文档时发现以下三处显示问题，均已修复。

- A 出汽水命中刚报单的 B 时，A 先收到操作回执，可能提前看到 B 的余牌增加并撤下报单。现在先更新操作权限，在同桌同局内最多等 150 毫秒配对公开动作，按落点更新余牌。缺包按回执恢复，迟到也不倒退重发。等待与中断都由单桌 `TabletopPlayback` 管理，仅暂存公开数量。
- 头像的持瓶图标曾直接读取最终结果。现在根据当前画面定位持瓶席，传递中暂时隐藏，判色时保留，喷发才撤。普通出牌和转盘后命中、未中分别测试。
- 汽水判色时，终值会让失效瓶提前计入弃牌堆。改为本批摸完才回收。对摸牌堆剩 3、11、40 张的三种情形逐毫秒核对，手牌、两侧牌堆、在途牌、洗牌和占用中的汽水合计 124 张。

`./scripts/gradle17 --offline :test --tests '*SodaPlaybackTest' --tests '*PenaltyHandSyncTest' --tests '*WheelClientTest' --tests '*RingBadgeTest' --tests '*Lightning*' --tests '*TabletopPlaybackTest' --continue` 通过 52 项。修复后用新世界重跑转盘三端和普通摸牌双端。

- 最终执行 `./scripts/gradle17 --offline clean build --rerun-tasks --continue`。16 个构建任务重新执行，引擎 348 项、根工程 694 项，合计 1,042 项测试，无失败、错误或跳过。
- `python3 -B scripts/assets/verify_jar.py` 核对 541 个类、201 份资源、220 对中英文键。`python3 -B scripts/assets/test_verify_jar.py` 通过 8 项，在 `scripts/assets` 执行 `python3 -B -m cards.deck --check` 核对 75 张牌图。解包比对转盘、旧盾、语言与音效，未打包联调驱动、测试类或存档样例。`javap` 核对四色牌 v17、房间 v6、斗地主 v3。
- 本机构建 `build/libs/pekora_game_plat-0.1.0-SNAPSHOT.jar` 共 1,602,553 字节，SHA-256 为 `dc2d8b45ac1acc74fdc67bdbd244366bcc511b6c17f8723570363bea7a17a2dd`。联调从隔离 Gradle 开发环境启动。未在 Windows 或整合包中安装该 JAR。
- 复查三组已跟踪差异和未跟踪文件，检查 `git diff HEAD --check`、新增文本格式、本地文档链接和 Windows 试玩同步清单。改动文档、牌面、五张实机截图和联调源码均在同步范围内。四份 Mac 资源生成和校验脚本仅在源码仓库维护。接手指南同步订正旧局版本和协议。未进行共享同步、提交或推送。

### W-22 玩家整局验收暂缓

自动验证至 W-21，累计 21/22 项。按用户要求保留 W-22。音效已验证资源与触发时序，尚未实机试听。各席观察角度、两次发牌是否容易分辨、整局节奏和原桌重开体验需要玩家反馈后再判定。未更新玩家验收状态。

## 转盘自适应实测

2026-12-26 · 追加验证 W-14，保持专项 21/22 项。第一人称正常入座采用[自适应盘面](../assets/feedback.md#桌心转盘)。对照原图，1708 × 960、FOV 70°、俯角约 9.79° 时，[改动前](../../../assets/color_cards/wheel/DEAL.png)直径约 191 px，[改动后](../../../assets/color_cards/wheel/views/1708x960-fov70.png)约 346 px，圆心上移约 164 px。

按[专用三端步骤](../../../common/development.md#转盘三端与重启测试)使用 `-PtrioWheel -PtrioWheelViews`。Mac、Minecraft 1.20.1、Forge 47.4.28，中文客户端。A 出牌，B 在北侧入座，C 在旁观位置，重复同一转盘 +8 后汽水再 +8 的牌例。`wheelview01` 六例通过，头两张图被原版刚进服的聊天安全提示遮挡，未采用。驱动增加首次登录等待后，用全新隔离世界 `wheelview02` 重跑并增加两种窗口。服务端记录 `[W-19] PASS 8 cases, 3 clients`，三端正常退出，服务端正常保存关闭。

下表是 B 端停针时的原始 PNG。分辨率取实际帧缓冲，Retina 窗口逻辑宽高各为其一半。用盘心附近的水平盘沿估算直径，用偏离指针和椅背的竖直弦中点估算圆心高度，指针顶部按屏幕中央列测量。

| 下家截图 | FOV | 俯角 | 盘面直径 | 指针距顶 |
| --- | ---: | ---: | ---: | ---: |
| [1280 × 720](../../../assets/color_cards/wheel/views/1280x720-fov60.png) | 60° | 15° | 259 px | 45 px |
| [1280 × 720](../../../assets/color_cards/wheel/views/1280x720-fov70.png) | 70° | 15° | 259 px | 44 px |
| [1280 × 720](../../../assets/color_cards/wheel/views/1280x720-fov90.png) | 90° | 15° | 259 px | 44 px |
| [1920 × 1080](../../../assets/color_cards/wheel/views/1920x1080-fov70.png) | 70° | 15° | 389 px | 66 px |
| [1024 × 768](../../../assets/color_cards/wheel/views/1024x768-fov80.png) | 80° | 15° | 277 px | 47 px |
| [1680 × 720](../../../assets/color_cards/wheel/views/1680x720-fov90.png) | 90° | 15° | 259 px | 44 px |
| [854 × 480](../../../assets/color_cards/wheel/views/854x480-fov70.png) | 70° | 15° | 172 px | 29 px |
| [1708 × 960](../../../assets/color_cards/wheel/views/1708x960-fov70.png) | 70° | 9.79° | 346 px | 59 px |

八张图的盘面直径占画高 35.8%～36.1%，圆心距顶约 27%，指针顶部留白 6.0%～6.3%。最后一局 `2e12bcff-7bad-49db-a58b-413f0f4e0ae2` 的[出牌者](../../../assets/color_cards/wheel/views/source.png)与[旁观者](../../../assets/color_cards/wheel/views/spectator.png)同样停在 +8，旁观者站得更远，盘面约 222 px。实测使用开阔场地。转盘仍在世界中绘制，低矮顶棚和其他实体可能遮挡。未在整合包中验收。

- `./scripts/gradle17 --offline :test --tests '*Wheel*' --tests '*TabletopRendererTest' --tests '*TabletopLayoutTest' --tests '*CardMotionTest' --tests '*RecycleAnimationTest' --tests '*ClearAnimationTest' --tests '*LightningHoldPassTest' --continue` 通过 68 项。投影矩阵测试另覆盖至 3840 × 2160。转头后保持同一锚点、满堆和极端视野采用自动测试核对。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 从头执行 16 个任务。引擎 348 项，根工程 697 项，共 1,045 项，无失败、错误或跳过。
- `python3 -B scripts/assets/verify_jar.py` 核对 543 个类、201 份资源、220 对中英文键。校验器 8 项测试与 75 张牌图通过。四色牌 v17、房间 v6、斗地主 v3 保持不变，测试驱动未入包。
- 本地 `pekora_game_plat-0.1.0-SNAPSHOT.jar` 共 1,606,485 字节，SHA-256 为 `8e2f9be711b617a51cd9d8626ca1284f4d10b391dfe9bc6c0ac52bf66c5a7fe3`。未分发，未推送。

## 转盘双人陪练

普通双人服已用 `save-all flush` 和 `stop` 正常保存。按[本地陪练步骤](../../../common/development.md#转盘双人陪练)运行 `wheelpractice01`，仅在专用用例启用配牌和 TableB 代打，不改变正常牌组和战绩。使用 `./scripts/gradle17 --offline -Ptrio -PtrioTest=wheelpractice01 -PtrioColors -PtrioPractice -Ppair=server compileJava` 编译通过。

用真实引擎核对 12 种两人椅位组合各 8 个种子，96 次均为 TableA 先手、7 张中含 4 张转盘、起始牌为数字牌。默认首局种子为 `585721`，四次旋转覆盖四档摸牌量。独立服核实仅监听回环 25566，关闭局域网公告，两端简体中文。两端日志分别记录 `SEATED TableB`、`SEATED TableA action=READY`，服务端 `list` 显示 2/2。玩家点击准备后，服务端记录首局 `TableA first, 4 wheels`，B 端已发出 `TableB PLAY decision=3`。

玩家在 TableA 体验后反馈「没什么问题」。练习服已执行 `save-all flush` 和 `stop`，日志确认各维度写盘完成。普通双人和练习用的四个客户端均已退出，25566 端口已释放。本次为转盘专项陪练，尚未确认整局结算和原桌重开，W-22 状态不变。

## 停针结果展示延长

2026-12-26 · 根据陪练反馈，前 2 秒不变，停针后显示「+N」1.5 秒，所有结果共用同一段时长。第一批仍从停针时飞出，最多 850 毫秒落完。盘面保持完整大小 1350 毫秒，最后 150 毫秒收回。之后才开放下家或传递汽水。旧 v3 的 1 秒结果存档保留原剩余时间，不重新发牌。原 v17 会拒收 1500 毫秒的桌面快照，四色牌协议改为 v18，房间 v6、斗地主 v3 不变。

- `./scripts/gradle17 --offline :engine:test --tests '*Wheel*' :test --tests '*Wheel*' --tests '*ColorCardsProtocolTest' --tests '*RingBadgeTest' --tests '*SodaPlaybackTest' --tests '*TableSoundsTest' --continue` 通过引擎 24 项、根工程 53 项。包含毫秒边界、旧窗口迁移、过期包、旁观中途进入、暂停与报单。
- 按[独立服步骤](../../../common/development.md#转盘三端与重启测试)运行 `wheelholdrec01`。停针后 1149 毫秒在 13 张时保存。重启同一世界后仍为 1149 毫秒、13 张。恢复后第二批发到 21 张，接替、旧令牌失效、旧局重开、去重和拆桌通过。
- `wheelhold01` 三端联调通过无瓶、未命中、+0 后命中、两次 +8 和末牌获胜五例。三端各记录四张 `HOLD` 帧。B 在首批落地后看到 +8 和 13 张牌，瓶子仍在原位。无瓶时 3512 毫秒开放操作。两次 +8 局在 2048 毫秒停针，3548 毫秒传瓶，4553 毫秒判色并给出第二批，5598 毫秒开放操作，剩余 29999 毫秒。服务端按刻推进，首批与后续汽水没有重叠。全部测试实例正常退出。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 重新执行 16 个任务，引擎 350 项、根工程 699 项，共 1049 项，零失败、错误或跳过。`python3 -B scripts/assets/verify_jar.py` 核对 544 个类、201 份资源、220 对中英文键，测试驱动未入包。校验器 8 项及 75 张牌图通过。
- 本地 `pekora_game_plat-0.1.0-SNAPSHOT.jar` 共 1,607,643 字节，SHA-256 为 `e273615ff84bd85e0ef94ff37fe5ddc0df942c08dfdec258ab810401c7aa84c5`。本次未分发或更换实服，W-22 保持待验收。
