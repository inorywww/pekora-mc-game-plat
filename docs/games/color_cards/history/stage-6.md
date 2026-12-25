# 四色牌 6 · 主题与整局验收

[返回目录](../README.md)

## 阶段 6.1 记录

- 6.1.1 已核对 6f6cab5 的橡木模型、桌高、椅位和 763,587 字节 JAR。按[对照步骤](../../../assets/color_cards/PLAYTEST.md)，在 Mac 用 `python3 .local/phase61/scene/run.py` 跑本机独立服及两份隔离简中客户端。双端同局、退出和保存通过。临时客户端样牌截图覆盖 8/36 张、1708×960、缩放 3/4、昼夜和 1/7 桌。两段约 3 秒的界面采样为 108.5/112.3 FPS，仅作场景参考，正式性能验证留到 6.3.3。

- 6.1.2 Blockbench 方桌、奶油白桌布和木架已导出，预览修正了贴图取样范围。`./scripts/gradle17 --offline :test --tests "*OrchardTableModelTest" --tests "*TabletopLayoutTest"` 8/8 通过，覆盖四向、UV、物品显示和牌堆布局。碰撞在下一项同步。

- 6.1.3 已导出通用椅并同步桌椅碰撞。`./scripts/gradle17 --offline :test --tests "dev.gameplat.common.world.*" --tests "*TabletopLayoutTest" --tests "*TableAimTest" --tests "*RingSeatsTest"` 21/21 通过，含九格碰撞并集、角落通行和桌布 UV。`python3 .local/phase61/scene/run.py` 用橡木存档副本验证旧桌与旧局 ID、四椅朝向、独立摆椅及入座、四向换座和双人开局，三进程正常退出。原型场景只保存了桌心和椅子，外围格由碰撞测试覆盖。

- 6.1.4 `cd scripts/assets && python3 -B -m cards.sample` 已生成 8 张样牌和苹果格纹牌背。`./scripts/gradle17 --offline :test --tests "*CardTexturesTest" --tests "*CardFaceRendererTest" --tests "*TabletopRendererTest" --tests "*TabletopSceneTest"` 16/16 通过，核对 72×104、双向角标、映射和缺图回退。当时其余牌面仍用程序绘制，名称仍为闪电。此脚本已在第二组扩展为 `cards.deck`。

- 6.1.5 `./scripts/gradle17 --offline :test --tests "dev.gameplat.common.client.colorcards.card.*" --tests "dev.gameplat.common.client.colorcards.hand.*" --tests "dev.gameplat.common.client.colorcards.screen.*"` 83/83 通过。`-Ppair=a compileJava` 通过。`python3 .local/phase61/scene/run.py` 实测 `/pekora_sample` 开关、入座开局，核对 10 张截图，覆盖 GUI 2/3/4、8/36/60 张、选中、悬停、昼夜及多桌。样牌由客户端临时展示，未改发牌。两端退出且服务端保存成功。

- 6.1.6 Windows 试玩通过。`./scripts/gradle17 --offline clean build` 根工程 340 项、引擎 230 项全通过。发布包 807,806 字节，比基线增加 44,219 字节。逐项比对 12 张 PNG 和 8 份模型与状态文件，未混入源工程、预览命令或临时测试类。复核本组代码、测试、生成素材与文档，JDK 17 下 `python3 scripts/lan/test_sync.py` 通过。快照通过 `./scripts/lan/publish` 生成，用本地 `.local/lan-check` 副本复核接收，Windows 以 `.pekora-version` 首行前 12 位核对版本。Mac 单桌和多桌各约 3 秒抽样为 111.1 和 111.4 FPS，仅作对照。

**本地发布核对**　`./scripts/lan/publish` 已发布 `a5f3c8272088`。用 JDK 17 运行共享里的 `Sync.java`，在 Mac 将旧版 `3b644a394b90` 更新到新快照，逐一比对 408 个文件及版本摘要。`./scripts/gradle17 --offline -p .local/lan-check/game_plat build` 通过，根工程 340 项重新执行，引擎 230 项沿用通过结果。已复核副本 JAR 和资源。版本号只在发布后的源仓库记录。

**Windows 反馈**　玩家确认首次试玩没有问题，沿用当前桌椅、样牌、牌背和手牌栏风格。第一组 6/6 完成。第二次整局试玩见 [6.3.5](#阶段-63-记录)。

## 阶段 6.2 记录

### 第二组 · 桌椅定稿与整副牌

- 6.2.1 按通过试玩的比例、光照和碰撞定稿。`cd scripts/assets && python3 -B -m furniture.export --check` 核对 37 个桌部件、10 个椅部件及内嵌 PNG。`./scripts/gradle17 --offline :test --tests "dev.gameplat.common.world.*" --tests "*TabletopLayoutTest" --tests "*HandFanTest"` 17 项通过。`python3 .local/phase62/scene/run.py` 隔离双端检查物品栏、左右手与掉落显示变换，四向模型和破坏粒子材质正确。旧局、四向换座及开局通过，已检查昼夜、牌堆和桌椅画面，三端正常退出。

- 6.2.2 `cd scripts/assets && python3 -B -m cards.deck && python3 -B -m cards.deck --check` 生成并逐字节核对 40 张数字牌。`./scripts/gradle17 --offline :test --tests "*CardTexturesTest" --tests "*CardFaceRendererTest" --tests "*TabletopRendererTest"` 10 项通过。已检查四色同字形、角标、6/9 下划线和黄牌深色投影，原样牌未变。

- 6.2.3 60 张基础正面已逐字节核对。汽水中英名称、说明、缺图显示及共用瓶形标记已接入，护盾和旧 ID 保持不变。`./scripts/gradle17 --offline :test --tests "*CardTexturesTest" --tests "*CardFaceRendererTest" --tests "*Lightning*" --tests "*Ring*" --tests "*Shield*" --tests "*PersistenceTest" --tests "*FourSeatSpecialEffectsTest" --tests "*CardInspectionTest" :engine:test --tests "*Lightning*" --tests "*CardEffectTest" --tests "*ColorCardsGameTest"` 根工程 70 项、引擎 49 项通过。

- 6.2.4 12 张指定色变体和原苹果牌背已接入，原有 9 张卡图与 3 张家具贴图逐字节不变。`./scripts/gradle17 --offline :test --tests "*CardTexturesTest" --tests "*TabletopRendererTest" --tests "*HandBackModelTest" --tests "*PublicTabletopStateTest" --tests "*TabletopSyncTest" --tests "*TabletopDispatchTest" --tests "*ShieldAnimationTest" --tests "*WildColorAnimationTest" :engine:test --tests "*PublicPilesTest" --tests "*PersistenceAndSeatControlTest"` 根工程 35 项、引擎 17 项通过，覆盖显色、自由接色、回收、牌背与隐私。

- 6.2.5 在 `scripts/assets/` 复跑 `python3 -B -m furniture.export --check`、`python3 -B -m cards.deck --check`。73 个路径、模型引用和生成结果通过，临时副本的缺图、错误宽度及多余 PNG 均被拒绝。`./scripts/gradle17 --offline :test --tests "dev.gameplat.common.client.colorcards.card.*" --tests "dev.gameplat.common.world.*" --tests "*TabletopSyncTest" --tests "*PublicTabletopStateTest" --tests "*HandBackModelTest" --tests "*TabletopRendererTest"` 35 项通过，含缺图、错误宽高和手牌隐私。`python3 .local/phase62/scene/run.py` 在隔离双端测试旧存档，TableA 预置红 6 缺图缓存后触发游戏资源重载，成功重新查找和解码全部 73 张。TableB 检查对手牌背、双排 60 种牌面和 GUI 缩放 2/3/4。两端正常退出，测试服保存并停止。

**第二组回归与审查**　`./scripts/gradle17 --offline clean build` 成功，根工程 344 项、引擎 230 项全部通过，无跳过。用 `python3 .local/phase62/check-jar.py` 核对发布包完整性、76 张 PNG、8 份模型和方块状态、两份语言文件。JAR 为 1,019,603 字节，较第一组增加 211,797 字节，不含源工程、脚本、预览命令或临时验证类。已复核代码、测试、文档和新素材，第一组 12 张 PNG 和两份桌椅源工程逐字节未变。实际换肤、性能对照和 Windows 整局试玩仍在第六组。

### 第三组 · 界面与操作反馈

- 6.2.6 加入亚麻、可可两张底板和四种按钮九宫格，统一文字裁剪与重载缓存。`cd scripts/assets && python3 -B -m ui.theme --check`、原卡牌与桌椅校验通过。 `./scripts/gradle17 --offline :test --tests "*UiThemeTest" --tests "*CardTexturesTest" --tests "*ColorCardsUiLayoutTest" --tests "*ResponseButtonsTest" --tests "*ManagePanelTest" --tests "*CardFaceRendererTest"` 28 项通过。

- 6.2.7 手牌与 80% 等待态共用深棕底板，翻页箭头与序号适配密排，悬停说明加入双语标题。122 张全牌跨页、缩放及点选回归通过。 `./scripts/gradle17 --offline :test --tests "*Hand*Test" --tests "*CardInspectionTest" --tests "*CardFaceRendererTest" --tests "*ActionFeedbackTest" --tests "*ResponseButtonsTest" --tests "*ColorCardsUiLayoutTest" --tests "*UiThemeTest"` 69 项通过。

- 6.2.8 半透明轨道、奶油白箭头和木框头像保留原有方向与行动高亮，余牌和报单分层。常规、对手及收起界面均在剩余 5 秒转橙红。 `./scripts/gradle17 --offline :test --tests "*Ring*Test" --tests "*TurnProgressTest" --tests "*CollapsedHintTest" --tests "*UiThemeTest" --tests "*CardFaceRendererTest" --tests "*PlayerPortraitTest"` 31 项通过。

- 6.2.9 反制按当前选择显示反转、跳过、叠牌或护盾，接受按钮仅显示本次张数。四叶草沿用原扇区、空心与方向。验证悬停边界、无效点击、过期令牌和汽水优先。 `./scripts/gradle17 --offline :test --tests "*ResponseButtonsTest" --tests "*ColorWheelTest" --tests "*DecisionPointerTest" --tests "*DefensePreviewTest" --tests "*CardPressGuardTest" --tests "*RingPreviewTest" --tests "*UiThemeTest" --tests "*ActionFeedbackTest" --tests "*ColorCardsUiLayoutTest" --tests "*Timeout*"` 43 项通过。

- 6.2.10 房间按身份提供皇冠、绿勾或灰点。管理菜单危险项红字，清空和让座确认使用苹果红。齿轮仍受指针与权限限制，提前恢复保留单击。 `./scripts/gradle17 --offline :test --tests "*Room*Test" --tests "*Manage*Test" --tests "*CardInputModeTest" --tests "*CardPressGuardTest" --tests "*SettlementExitTest" --tests "*TableLookTest" --tests "*UiThemeTest" --tests "*ColorCardsUiLayoutTest" --tests "*Ready*Test" --tests "*TableControl*Test"` 55 项通过。

- 6.2.11 亚麻成绩单、浅青本人行、胜者皇冠和按服务端名次显示的金银铜奖牌已接入。窄窗口缩放与返回命中一致，长昵称不挤占成绩。 `./scripts/gradle17 --offline :test --tests "*Settlement*Test" --tests "*Leaderboard*Test" --tests "*ClientColorCardsTest" --tests "*ClientRoomTest" --tests "*UiThemeTest" --tests "*RoomPanelTest" --tests "*ColorCardsUiLayoutTest" --tests "*DecisionPointerTest"` 39 项通过。

**第三组回归与审查**　Mac 上使用 Minecraft 1.20.1、Forge 47.4.28、JDK 17。以下为本机临时脚本，复制独立的双人测试目录，简中客户端仅连接 `127.0.0.1:25566`，每轮两端和独立服均正常退出。

- `python3 .local/phase63/check5511/run.py` 通过管理菜单、让座确认、Alt 和 Esc 层级、暂停、提前恢复与到齐自动恢复。
- `python3 .local/phase63/check5521/run.py` 验证旁观同步、无效点击、拒绝后重试、单次提交、选色、连续反制、汽水和普通惩罚顺序、结算和原桌重开。用 MC 字体检查中英文提示，三席与四席的离线、暂离等状态使用客户端模拟数据。根据截图加宽叶片中部并缩小辅助符号。按钮按下样式改为在窗口有焦点时读取左键，沿用原点击处理。修正后重新运行通过并复看截图。
- `python3 .local/phase63/check55210/run.py` 在 GUI 缩放 3、4 下从房间打开服务端榜单、返回、完成整局、结算并原桌重开。两端桌子 ID 及前后两局 ID 一致，新旧局 ID 不同。十行榜单的长昵称、前三名和本人高亮使用额外的客户端样例，未写入服务端战绩。
- 在 `scripts/assets/` 复跑 `python3 -B -m ui.theme --check`、`python3 -B -m cards.deck --check`、`python3 -B -m furniture.export --check` 均通过。`./scripts/gradle17 --offline clean build` 成功，根工程 358 项、引擎 230 项全部通过，无跳过。`python3 .local/phase63/check-jar.py` 核对 99 张 PNG、8 份模型和方块状态及两份语言文件。JAR 为 1,041,855 字节，较第二组增加 22,252 字节，不含自动化测试类、源工程或制作脚本。
- 对照第二组结束时的工作区复核本组代码、新增资源、测试和文档。未改玩法、权限、协议或存档。缺图回退和缓存失效有自动测试，实际切换资源包、性能及 Windows 玩家整局体验留给第六组。

### 第四组 · 田园动画与特效

- 6.2.12 首牌与普通出牌在原飞行窗口内触桌、轻弹并收起阴影。个人新牌在原 600 毫秒内沿边缘扫光。覆盖四向落点、发牌、洗牌、连续出牌、重排与私牌隐藏。 `./scripts/gradle17 --offline :test --tests "*tabletop.*" --tests "*Hand*" --tests "*Arrival*" --tests "*PlayAnimation*" --tests "*ClientTabletops*" --tests "*CardFaceRenderer*"` 137 项通过。

- 6.2.13 反转按新方向带起两片树叶，跳过印章下落回弹，清空时同色叶片沿牌背轨迹收起。+2、+4 仅预告新增牌背。选色盘弹开、选中花瓣放大，桌面按确认颜色从中心展开对应贴图。验证叠加、转移、点击边界与实际生效色。 `./scripts/gradle17 --offline :test --tests "*tabletop.*" --tests "*ColorWheel*" --tests "*DecisionPointer*" --tests "*ResponseButtons*" --tests "*CardPressGuard*" --tests "*CardTextures*"` 107 项通过。

- 6.2.14 3D 汽水瓶按威力冒泡、增压和起盖，瓶盖按服务端结果停色，喷发点区分护盾与手牌。查到选色完成时只更新顶牌会令传递中的瓶身滞后一色，已同步标签并补测。保留原标识，验证反向传递、暂停、重连与优先级。 `./scripts/gradle17 --offline :test --tests "*tabletop.*" --tests "*Lightning*" --tests "*ClientTabletops*" --tests "*CardTextures*" --tests "*RingBadge*"` 96 项通过。

- 6.2.15 普通惩罚与汽水分侧展示，+4 轻弹、+6/+8 一至两滴汗、+10/+12 轻抖与感叹号。保留原护盾表现，挡汽水时只渲染一只瓶子，普通惩罚随处理顺序调暗和恢复。首次编译发现 4 处旧样式断言，按新样式修订后复测。 `./scripts/gradle17 --offline :test --tests "*tabletop.*" --tests "*ClientTabletops*" --tests "*ClientColorCards*" --tests "*ResponseButtons*" --tests "*DefensePreview*" --tests "*TabletopSync*" --tests "*ManagePanel*"` 108 项通过。

- 6.2.16 报单按原事件弹出一次感叹号，补牌即撤销。胜者增加落冠、头像轻跳、纸屑花叶，平局只留银白收束环。房间、榜单、管理、按钮和成绩单加入局部过渡，选牌和取消复用原 180 毫秒轨迹。覆盖切桌、失效、重开与迟到快照。 `./scripts/gradle17 --offline :test --tests "*tabletop.*" --tests "*Ring*" --tests "*Announcement*" --tests "*PanelMotion*" --tests "*Hand*" --tests "*Room*" --tests "*Manage*" --tests "*Leaderboard*" --tests "*Settlement*" --tests "*ColorCardsNetwork*" --tests "*ClientColorCards*" --tests "*ClientTabletops*" --tests "*CardInput*" --tests "*CardPressGuard*" --tests "*UiTheme*"` 230 项通过。

**第四组回归与审查**　Mac 上使用 Minecraft 1.20.1、Forge 47.4.28、JDK 17。联机脚本保存在本机临时目录，复制隔离的测试存档，两份简中客户端只连接 `127.0.0.1:25566`。

- 两轮 `python3 .local/phase64/check5521/run.py` 固定牌序验证旁观数据、重复提交保护、选色、连续反制、汽水、护盾、终局和原桌重开。首轮抓帧发现叠加数字和预告牌背重叠、成绩单遮挡落冠。调整传递高度与成绩单时机后复验通过，核对了 +8、瓶盖停色、喷发击盾和落冠画面。
- `python3 .local/phase64/check55210/run.py` 验证 GUI 缩放 3 和 4 的房间、胜场榜和随机整局。TableA 在庆祝期间直接点击返回，TableB 在成绩单展开后按 Esc，均成功重开。两端桌子与新旧局 ID 一致，新局重新发 7 张。十行长昵称榜单另用客户端样例检查。
- 审查发现 10 格的装饰开关超出 8 格同步半径，已改为 6 格内最近的两张播放中的桌子保留全部装饰。其余桌面保留判定和操作信息。
  `./scripts/gradle17 --offline :test --tests "*ClientTabletops*" --tests "*ClientRoom*" --tests "*PanelMotion*" --tests "*ColorCardsNetwork*" --tests "*tabletop.*"` 通过 108 项，覆盖多桌等距与过期、迟到帧、跨桌收起和重复报单。
- `python3 .local/phase64/check5511/run.py` 验证管理菜单展开、Alt 与 Esc 层级、确认取消、菜单内计时、全员离桌暂停、单人提前恢复和到齐自动恢复。三套脚本的客户端与独立服均正常退出，服务端已保存各维度。
- 在 `scripts/assets/` 复跑 `python3 -B -m ui.theme --check`、`python3 -B -m cards.deck --check`、`python3 -B -m furniture.export --check` 均通过。`./scripts/gradle17 --offline clean build` 通过 599 项（根工程 369，引擎 230，零失败、错误或跳过）。`python3 .local/phase64/check-jar.py` 核对 99 张 PNG、8 份模型与方块状态、两套语言、新增类和临时文件排除。JAR 1,055,394 字节，比第三组增加 13,539 字节。
- 对照第三组结束时的工作区复核本组源码、测试、新文件和文档。屏幕只负责协调各面板，选色与结算时序各自维护。未改游戏规则、输入权限、协议 v12 或存档。多桌限量和平局使用自动测试验证，性能对比和 Windows 玩家试玩留给第六组。

### 第五组 · 精简音效与混音

前期在 Mac 的 `.local/6f-preview-v1/` 用 `python3 orchard.py` 生成五组 39 段原创参考音。检查过 45 份 WAV 的格式、首尾、非静音和峰值，最高约 −8 dBFS。另核对了试听压缩包和约 40.8 秒的 M4A 合集。正式版按玩家决定仅保留[10 种提示](../assets/feedback.md#田园音效设计)，无需分发旧样音。

- 6.2.17 从试听 v1 提取并缩短 10 种原创音，生成脚本与声音清单已入工作区。`PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --check` 逐个重建、解码校验通过，44.1 kHz 单声道 Vorbis，225～998 毫秒，峰值最高 −8.47 dBFS，合计 62,933 字节。`./scripts/gradle17 --offline :test --tests '*CardSoundsTest'` 1 项通过，核对资源键、文件和距离。

- 6.2.18 桌面四种声按公开帧触发，同一操作的组合牌或跨洗牌罚摸合并一次，挡汽水不喷发，开局与迟到快照静默。`./scripts/gradle17 --offline :test --tests '*audio.*' --tests '*tabletop.*' --tests '*ClientTabletops*' --tests '*TabletopSync*'` 96 项通过，覆盖重复采样、相邻桌、八格边界、中断、格挡和终局优先。

- 6.2.19 按桌局、计时窗和报单序号处理私人及订阅提醒，胜者和其他接收者分流。首次测试编译遇到 DRAW 同名，改为 Action.DRAW 后 `./scripts/gradle17 --offline :test --tests '*audio.*' --tests '*ClientColorCards*' --tests '*ColorCardsNetwork*' --tests '*TurnProgress*' --tests '*Announcement*' --tests '*Settlement*' --tests '*Submission*'` 45 项通过，覆盖旁观、收起、重连、重复快照、提交中、结算和五秒预警。

- 6.2.20 加入多桌混音、音量和离场控制。`./scripts/gradle17 --offline :test --tests '*audio.*' --tests '*tabletop.*' --tests '*ClientTabletops*' --tests '*ClientColorCards*' --tests '*ColorCardsNetwork*' --tests '*TurnProgress*' --tests '*TabletopSync*' --tests '*Settlement*'` 127 项通过。三套联机的 Forge 发声请求和音源记录一致，10 种音源均覆盖。已试听普通、低音量与双桌立体声合成参考，实体耳机听感待 6.3.5 Windows 玩家确认。

**第五组回归与审查**

- 在 Mac 上分别运行 `python3 .local/phase65/check5521/run.py`、`python3 .local/phase65/check55210/run.py`、`python3 .local/phase65/check651/run.py`，每套使用两份隔离的简中客户端和本机独立服。用 `python3 .local/phase65/verify.py` 核对 Forge 请求与音源。三套均通过，客户端和独立服已正常关闭。临时脚本、日志和试听文件不随模组发布。
- 固定对局验证两端可独立覆盖落桌音，挡住汽水时只响护盾，胜者和另一方分别听到胜利和通用结束。随机对局与重开覆盖 12% 主音量、最后 5 秒单次提醒和另一端主音量静音。多桌场景向客户端注入公开快照，三张近桌和一张远桌仅最近两桌发声，移除桌子后无残留摸牌声，另一端关闭方块音量后桌面静音。
- 对正式 OGG 解码后合成单项连播、低音量、双桌重叠和左右定位参考。两桌喷发叠加反制、报单的样例峰值为 −10.39 dBFS。合成试听用于检查混音，游戏内耳机听感待 Windows 试玩。
- 在 `scripts/assets` 下用 `python3 -B -m` 分别运行 `ui.theme`、`cards.deck`、`furniture.export` 的 `--check`，连同音效校验均通过。`./scripts/gradle17 --offline clean build` 根工程 382 项、引擎 230 项全通过，无跳过。`python3 .local/phase65/check-jar.py` 核对 JAR 内 118 份素材和声音清单、运行类及临时文件排除情况。JAR 为 1,128,675 字节，较第四组增加 73,281 字节。
- 对照第四组结束时的工作区审查客户端、音源、生成脚本、测试和文档，协议 v12、注册 ID、规则和存档格式未变。下一项为 6.3.1 局部换肤。

## 阶段 6.3 记录

- 6.3.1 局部换肤通过。`python3 .local/phase66/skin/run.py` 在隔离双端使用不同资源包，A 覆盖桌布和牌背，B 覆盖红反转和齿轮，两端分别替换落桌声。局中重载、移除后核对资源来源、全部 73 张卡图解码、声音文件和 7 张手牌的标识与点击位置。两端均恢复原资源，完成选牌、反制、汽水、护盾、结算和原桌重开（`a391ba22` → `f63d58fa`），三进程正常退出。

- 6.3.2 旧存档与联机通过。`python3 .local/phase66/legacy/run.py` 和 `python3 .local/phase66/verify_legacy.py` 在阶段 5 `.local/check5521` 的副本加载原桌 `1c0dcf37`、两把椅子和旧局 `1cf352cc`。暂停时顶牌蓝 8、双方各 7 张，归位后 B 出蓝 6。客户端临时模拟 60 张手牌核对分页，随后恢复真实手牌。服务端清桌后旧快照移除，原桌可开新局。三端联机核对 C 路过、主动旁观及跨桌，接替前收到 9 次公共视图和 3 次清空，0 次私人视图。B 让座后权限撤销，重连仍未收到私人手牌。全员离开暂停，独立服正常重启后局号、顶牌红 8、双方各 5 张与剩余 26,950 毫秒一致，A、C 归座后 C 成功行动。两轮 8 个进程均正常退出。汽水、反制与结算重开见 6.3.1。

- 6.3.3 同机性能与体积通过。`git archive 6f6cab5` 导出隔离对照工程，依次执行 `python3 .local/phase66/bench/run.py oak`、`python3 .local/phase66/bench/run.py orchard`，用 `python3 .local/phase66/bench/report.py oak orchard` 及 `python3 .local/phase66/bench/results.py` 核对 12 轮数据。田园版单桌与七桌平均帧时间分别为 9.21、9.15 毫秒，较原型分别增加约 0.28、0.26 毫秒。三桌近场同时响两桌，清场后场景、动画和音轨均释放。两版客户端及独立服正常退出。第五组干净构建的 JAR 较原型增加 365,088 字节，详见[帧时间对照](../../../assets/color_cards/PLAYTEST.md#mac-帧时间对照)。

- 6.3.4 自动验收通过。`./scripts/gradle17 --offline clean build --rerun-tasks` 15 项任务全部重跑。核对两套 XML 报告，根工程 382 项、引擎 230 项通过，无失败、错误或跳过，含手牌命中、翻页、选色和管理按钮。按[素材管理说明](../../../common/assets.md#田园素材制作与管理)复验 73 张卡图、界面、桌椅模型和 10 段音频。`python3 -B scripts/assets/test_verify_jar.py` 5 项通过，`python3 -B scripts/assets/verify_jar.py` 核对 389 个类、124 份资源及 143 对中英文键和参数，JAR 为 1,128,675 字节。`python3 .local/phase66/server_check.py` 用普通 `runServer` 配置和隔离副本在本机启动专服，未带双端辅助类，已正常保存退出。联机验证使用开发环境，尚未在目标整合包运行发布 JAR。

- 6.3.5 已复核第六组变更、同步清单及本机 SMB 只读、加密、禁访客设置。执行 `./scripts/lan/publish` 发布 `10622536a15a`（531 份文件），未提交或推送 Git。Mac 隔离目录用 JDK 17 运行 `Sync.java` 从第一组 `a5f3c8272088` 更新至当前快照，逐份对照文件和版本标记，运行目录保留，两个客户端均为简中。`./scripts/gradle17 --offline -p .local/phase66/receiver/game_plat build` 通过 612 项，生成的 JAR 与原工作区逐字节一致。本机 SMB 端口可连接，未在 Windows 实测本次同步。
- **6.3.5 Windows 试玩通过。** 玩家反馈本轮试玩没有问题。Mac 核对交接快照 `10622536a15a`，531 份文件中只有看板、进度表在交接后更新，代码和资源一致。未收到 Windows 端的版本回显、设备参数、独立日志或耳机分项反馈。

- **6.3.6 复验与归档通过。** 2026-12-23 收到第二次 Windows 试玩反馈后复跑 `./scripts/gradle17 --offline clean build --rerun-tasks`。根工程 382 项、引擎 230 项全通过，无失败、错误或跳过。按[素材检查步骤](../../../common/assets.md#田园素材制作与管理)重验两份模型、73 张卡图、界面和 10 段 OGG。发布检查脚本的 5 项测试通过，JAR 中 389 个类、124 份资源、143 对中英文键与参数通过校验。与交接快照在 Mac 端构建出的 JAR 逐字节一致。未收到需要修复或另行复验的试玩问题。

## 阶段 6 归档

| 范围 | 证据与结论 |
| --- | --- |
| [第一组](#阶段-61-记录) · 6/6 | Windows 样稿试玩通过，交接快照 `a5f3c8272088` |
| [第二至五组](#阶段-62-记录) · 20/20 | 桌椅和整副牌、界面与输入、动画和音效通过 Mac 分组验收 |
| [第六组](#阶段-63-记录) · 6/6 | 局部换肤、旧档、联机与隐私、性能、干净构建及第二次 Windows 试玩通过。交接快照 `10622536a15a` |
| 构建 | Apple Silicon Mac，Minecraft 1.20.1，Forge 47.4.28，JDK 17。协议 v12、存档格式、注册 ID 和玩法保持不变 |
| 玩家反馈 | 两次 Windows 试玩均反馈没有问题。未收到待处理的辨识、碰撞、操作或声音问题，未收集 Windows 帧时间及耳机专项结果 |
| 后续验证 | [同机帧时间](../../../assets/color_cards/PLAYTEST.md#mac-帧时间对照)仅覆盖 Mac。阶段 7 单独验证发布 JAR、目标整合包、光影、按键冲突及 Forge 版本组合 |

阶段 7 对照用候选文件为 `pekora_game_plat-0.1.0-SNAPSHOT.jar`，共 1,128,675 字节，SHA-256 为 `77951f6ff8658c77bdc9b03d1c4c1cdd27d64544c766fc0c4b3330f27c554836`。阶段 6 仅在本地构建，未发布 GitHub Release。

## 制作背景与 Windows 准备

**阶段 6 已通过验收，6/6 组，32/32 项。** [第一组样稿](#阶段-61-记录)和[第六组整局试玩](#阶段-63-记录)均获 Windows 玩家确认。[第二至五组](#阶段-62-记录)交付桌椅、整副牌、界面、[动画与特效](#第四组--田园动画与特效)及[10 种音效](#第五组--精简音效与混音)。完整记录见[阶段 6 归档](#阶段-6-归档)。

[阶段 6 设计讨论](../decisions.md#阶段-6--田园像素风美术)已确认 8/8。素材规格、生成与替换说明见[美术资源指南](../../../common/assets.md)，六组任务见[详细计划](../plans/stage-6.md#阶段-6--田园像素风美术)。

**双设备试玩准备**　已选方案 B。[操作步骤](../../../common/development.md#阶段-6-的-windows-试玩)已记录。Mac 已配置只读、加密、禁访客的专用 SMB 共享，用 `sharing -l -f json` 核对共享项，本机 445 连接成功。Mac 上使用 `./scripts/lan/publish` 发布，JDK 17 接收到隔离目录，运行 `./scripts/gradle17 --offline -p .local/lan-check/game_plat build`，根工程 327 项、引擎 230 项全通过，发布 JAR 不含接收程序或联机辅助类。用 JDK 17 跑 `python3 scripts/lan/test_sync.py` 验证首次安装、重复同步、更新与移除、数据保留、损坏包、非法路径、本地改动和已有项目保护。两次 Windows 玩家试玩均通过，玩家未单独回报配置与日志。

**阶段 6 准备记录**　2026-12-23 清理废弃样稿、两份源工程、预览、贴图及引用，恢复 `083786f` 的橡木桌椅。Mac 上运行 `./scripts/gradle17 --offline build` 成功，根工程 327 项重跑通过，引擎 230 项沿用通过结果。核对两份模型在源码、构建目录、编辑器输出和 JAR 中均与基线相同，四向旋转、物品继承及原版材质引用正确，JAR 完整且无旧贴图和源工程。原型包体积 763,587 字节。此轮清理未启动游戏，后续样稿验证见[阶段 6.1 记录](#阶段-61-记录)。
