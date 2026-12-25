# Pekora Game Plat 开发进度

更新于 2026-12-25 · 核心设计 7/7 已确认，阶段 1～6 均通过验收。四色牌转入维护，阶段 7 按朋友自用范围验收。

**第一次试玩的目标**是让两个玩家在 Minecraft 里围着同一张桌子，各自看到自己的手牌，轮流摸牌、出牌，分出胜负后能再开一局。先用简单画面把这局游戏跑通，再打磨 3D 桌面和田园像素风美术。

要按步骤推进某一阶段，请查看 [详细开发计划](DEVELOPMENT_PLAN.md)。两份文档共用阶段编号。

**查看正在做哪一步，请打开 [当前任务看板](TASKS.md)。** 本文件记录阶段进度、正式验收、实测结果和仓库状态。看板只记录当前阶段的小任务、阻塞和续接点。

## 现在到哪了

**阶段 7 朋友自用验收 0/3 组。** 原计划已验收 2/6 组、10/30 项。剩余 20 项中 12 项合并到[三组](DEVELOPMENT_PLAN.md#朋友自用验收)，8 项暂缓。下一步核对最新过渡调优版和实际安装版本，安排朋友整局、接替与恢复。可并行讨论[斗地主规则](DEVELOPMENT_PLAN.md#斗地主开工准备)，尚未开始阶段 8 开发。

**[实服反馈专项](DEVELOPMENT_PLAN.md#实服反馈专项)已完成 5/5 组、24/24 项。** 2026-12-24 · [自动验证](#实服反馈专项记录)与[看板](TASKS.md#实服反馈分组)单列。2026-12-25 · [过渡时间调优](#过渡时间调优)已通过自动验证，实际节奏待复验。

**阶段 6 已通过验收，6/6 组，32/32 项。** [第一组样稿](#阶段-61-记录)和[第六组整局试玩](#阶段-63-记录)均获 Windows 玩家确认。[第二至五组](#阶段-62-记录)交付桌椅、整副牌、界面、[动画与特效](#第四组--田园动画与特效)及[10 种音效](#第五组--精简音效与混音)。完整记录见[阶段 6 归档](#阶段-6-归档)。

过渡调优版 `dcf581a67657` 与先前共享的[等待手牌调整版](docs/compatibility/stage7.md#等待手牌调整版) `0c4b239c67ca` 均为四色牌协议 v15。合并源码不会替换共享候选或面板服文件。

**原计划第三组已有记录。** T1～T4 全部通过。仅排除 SeedGen 的《剑与王国》副本完成[双机首局、局中重连及原桌重开](docs/compatibility/stage7.md#双机联合试玩)。[左 Alt 联合复验](docs/compatibility/stage7.md#左-alt-联合复验)通过，改绑、切窗、反制和分页正常。[罚摸动画、即时反制和输入恢复](docs/compatibility/stage7.md#罚摸动画联合复验)通过 Windows 玩家复验。原键位及可见牌面随 A 组确认。Mac 单独视角、额外字体和窗口对照不再单独安排，Windows 原参数稳定性及完整组合退出问题仍保留记录。

[阶段 6 设计讨论](DISCUSSIONS.md#阶段-6--田园像素风美术)已确认 8/8。素材规格、生成与替换说明见[美术资源指南](ASSETS.md)，六组任务见[详细计划](DEVELOPMENT_PLAN.md#阶段-6--田园像素风美术)。

**双设备试玩准备**　已选方案 B。[操作步骤](README.md#阶段-6-的-windows-试玩)已记录。Mac 已配置只读、加密、禁访客的专用 SMB 共享，用 `sharing -l -f json` 核对共享项，本机 445 连接成功。Mac 上使用 `./scripts/lan/publish` 发布，JDK 17 接收到隔离目录，运行 `./scripts/gradle17 --offline -p .local/lan-check/game_plat build`，根工程 327 项、引擎 230 项全通过，发布 JAR 不含接收程序或联机辅助类。用 JDK 17 跑 `python3 scripts/lan/test_sync.py` 验证首次安装、重复同步、更新与移除、数据保留、损坏包、非法路径、本地改动和已有项目保护。两次 Windows 玩家试玩均通过，玩家未单独回报配置与日志。

**阶段 6 准备记录**　2026-12-23 清理废弃样稿、两份源工程、预览、贴图及引用，恢复 `083786f` 的橡木桌椅。Mac 上运行 `./scripts/gradle17 --offline build` 成功，根工程 327 项重跑通过，引擎 230 项沿用通过结果。核对两份模型在源码、构建目录、编辑器输出和 JAR 中均与基线相同，四向旋转、物品继承及原版材质引用正确，JAR 完整且无旧贴图和源工程。原型包体积 763,587 字节。此轮清理未启动游戏，后续样稿验证见[阶段 6.1 记录](#阶段-61-记录)。

**阶段 5 已通过验收。** [路径 A 和路径 B](#阶段-4d-记录)均完成，4D.8 已通过用户双端试玩。阶段 5 专项设计 5/5 和摸牌新规均已确认。[阶段 5.0（四色牌摸牌新规）](#阶段-50-记录)已全部完成（5/5）并通过 10 万局五组策略对照及独立服双端实机验收。5.0 审查收尾已通过自动回归，5.1 立体桌面已完成（11/11），含用户双端试玩和后续布局优化。[5.2 动画与反馈](#阶段-52-记录)已通过验收（32/32），包括三端异常实测、双端完整对局、原桌重开和用户复验。[专项重构 R](DEVELOPMENT_PLAN.md#专项重构-r) 的 13 项工程任务已完成，R13 自动验收和用户双端试玩均已通过。[5.3 智能输入与反制时机](DEVELOPMENT_PLAN.md#53-智能输入任务拆分)已完成 20/20 项，自动测试和用户双端试玩均已通过。[5.4 对局界面](DEVELOPMENT_PLAN.md#54-对局界面任务拆分)已完成 38/38 项，自动验收和两轮用户双端试玩通过。[5.5 界面状态与管理](#阶段-55-记录)已完成 25/25，五组自动验证和最终双端试玩均通过。详见 [当前步骤与交接](TASKS.md#当前步骤与交接)。

- [x] Mac 已装 JDK 17，日常使用的默认 Java 仍是 21。Cursor 已有 Java 和 Gradle 扩展。
- [x] 确定用 Minecraft Java 版 1.20.1、Forge 47.4.28 和 Java 17 开发。
- [x] 写好本进度表和 [Agent 接手指南](AGENTS.md)。
- [x] 整理 [工程架构](ARCHITECTURE.md) 与 [玩法设计](GAME_DESIGN.md)，确定首批游戏与陪玩顺序。
- [x] 已建立 Forge 工程，支持摆放桌椅、识别席位、准备、开局与房主转移。首次坐到配套椅子自动打开房间面板，Esc 收起，右键桌面重开。独立椅只入座。开局前可换座，普通成员准备后自动收起面板，房主负责开局。实际操作见[试玩桌椅](README.md#试玩桌椅)。
- [x] 开发客户端能进入单人世界，开发服务端和干净服务端都能启动并正常停服。
- [x] [GitHub 仓库](https://github.com/inorywww/pekora-mc-game-plat)以 `main` 为主分支。从 `8d7d4d2` 后的 3.3.3 到过渡调优 `2d10668`，共 30 个提交源自 `cursor/room-panel-input-00b2`。本次按原提交顺序快进合入主线。构建产物、运行目录、日志和存档均不入库。

**Windows 已完成两次独立试玩。** Mac 负责自动回归。设备及版本验证边界见[兼容性指南](COMPATIBILITY.md#windows-试玩与整合包联调)。

## 整体路线 · 框架优先

公共平台 → 原创四色牌 → 斗地主 → **内置 AI 与车万女仆陪玩** → 飞行棋 → 德州扑克 → 川麻 → 日麻 → 中世纪地产棋。

以下里程碑覆盖公共平台和首款游戏。陪玩阶段的目标是让前两款游戏都能由电脑补位，安装女仆模组时还可让女仆入座。具体策略和接管规则届时确定。

## 首款游戏里程碑

以下是建议顺序。每行的验收条件实际通过后才勾选。第 4 阶段结束就可以试玩，后续阶段改善体验和兼容性。

| 完成 | 阶段 | 你能看到什么 | 如何验收 |
| --- | --- | --- | --- |
| [x] | 1 · 启动模组 | 从 Cursor 启动 MC，在模组列表找到 Pekora Game Plat | 能进入测试世界、生成模组 JAR，独立服务端也能启动。退出后默认 Java 仍是 21。客户端是从终端用同一脚本启动的，另有干净客户端待补测，见下方验证记录的「未覆盖」 |
| [x] | 2 · 放下桌子 | 从创造模式物品栏拿到桌子，右键有反馈 | 放置两张桌子，分别交互，重进世界后仍能使用，拆除其中一张不影响另一张 |
| [x] | 3 · 两人入座 | 在同一台 Mac 上开两个游戏窗口，连接同一个独立服务端 | 两人都能看到谁已入座、谁已准备。不能抢占同一座位，开局前离开可释放座位 |
| [x] | 4 · 玩完第一局 | 用简易界面体验原创四色出牌游戏 | 两人完成发牌、摸牌、出牌、结算和重开。不能偷看对方手牌或抢回合，断线后能按约定恢复或结束对局 |
| [x] | 5 · 牌桌立体化 | 在世界中看到牌堆、已打出的牌和对手的牌背 | 从不同座位观察，桌面与实际牌局一致。旁观者看不到手牌，重新进入后画面正确 |
| [x] | 6 · 田园像素风美术 | 给桌子、卡面和界面换上适合《剑与王国》的原创美术 | 不同界面缩放下数字和符号清晰。切换资源包可以换外观，规则不变 |
| [ ] | 7 · 整合包实测 | [朋友自用验收](DEVELOPMENT_PLAN.md#朋友自用验收)，目标 Forge 47.4.20 | 实际整局、隐私与接替、重启续局、回退和交付说明，暂缓范围另列 |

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
| 5 · 展示 | [x] 已核对旁观者实际收到的数据。已验证等待时环顾、响应时指针、逐张点选和按钮确认、Esc 逐层关闭和原版菜单焦点。[5.3 自动验收与输入试玩](#阶段-53-记录)和 [5.4 对局界面与手牌交互](#阶段-54-记录)已通过。[5.5 综合验收](#阶段-55-记录)已通过双端完整操作、三端数据隔离、恢复、发布包检查及玩家试玩 |
| 6～7 · 实机 | [ ] 记录界面缩放、资源包、整合包版本、客户端与服务端测试结果，以及已知冲突 |

## 后续阶段与完成标准

| 完成 | 阶段 | 可验证的结果 |
| --- | --- | --- |
| [ ] | 8 · 斗地主 | 三人完成叫地主、拖选、跟牌和结算。原四色牌仍能完整游玩 |
| [ ] | 9 · AI 与车万女仆 | 两款游戏均可与普通电脑玩家完成对局。安装女仆后可入座并完成对局，重载不重复占座。确认 AI 看不到其他人的手牌 |
| [ ] | 10 · 飞行棋 | 掷骰、选择棋子和移动可完成一局。俯视界面和世界棋盘一致，缩放不影响他人 |
| [ ] | 11 · 德州扑克 | 多轮行动、弃牌、边池与结算通过固定牌序测试，筹码收支可核对 |
| [ ] | 12 · 川麻 | 多人独立选择和碰杠胡响应均按规则判定。交换消息到达顺序不改变响应优先级 |
| [ ] | 13 · 日麻 | 麻将桌能选择对应规则，役种、点数和轮庄通过样例测试，续局不改变门风 |
| [ ] | 14 · 中世纪地产棋 | 移动、事件、交易、资产结算可组成完整对局，跨天续局不重复扣款或执行事件 |

以上是路线与建议验收场景，具体玩法细则在各游戏实现前确定。2026-12-16 阶段 2 的七项桌椅设计已确认。具体执行顺序见 [当前任务看板](TASKS.md)。其他待定项见 [玩法设计](GAME_DESIGN.md) 和 [设计讨论清单](DISCUSSIONS.md)。

## 开发环境验证 · 2026-12-16

- 在本机 Mac 使用现有 JDK 17 和 Gradle 离线缓存。由本地已退出的 Check211 测试世界各复制一份至 `run/play/saves/Playground` 与 `run/automation/saves/Automation`。两套运行目录共约 40 MB。原 `run/client` 保留。
- 试玩与自动测试客户端同时进入各自的中文创造世界。试玩端在启动后通过客户端资源重载读到新增测试资源，测试端单独退出后，试玩端仍运行。随后通过本机 JDI 将临时类方法返回值从 1 改为 2，并在同一进程确认生效。两端均已退出。
- 使用临时验证脚本测试，未手动点击 Cursor 的附加按钮或按 F3 + T。未测试 Windows、数据包重载和游戏业务类的热替换。普通构建与试玩快照已核对不含验证类。用法见 [固定试玩与热更新](README.md#固定试玩与热更新)。

## 实服反馈专项记录

2026-12-24 · 基线 `8e291b4`。Gradle 测试命令均通过 `./scripts/gradle17 --offline` 执行。

- F-01 基线生成并留存两份合成的 v1 SNBT 样例。`:test --tests "*LegacyDeckTest" --tests "*LegacyPenaltyPersistenceTest"` 6/6 通过。汽水命中叠加摸二、末张待出两局均保持 122 张、座椅绑定、牌序和 1234 ms 已用时间，暂停后两次读写一致。

- F-02 `StandardDeck` 与牌区绑定。v1 沿用 122 张，v2 新增 `none/lightning/3` 和 `/4`。修正旧固定场景的牌数和起手顺序后，`:test --tests "*colorcards.persistence.*" :engine:test --continue` 存档 20/20、引擎 231/231 通过。验证新档少两张、缺一张、重复、旧档混入新牌及未知版本均拒绝且保留原文。

- F-03 `:test` 460/460 通过。覆盖 v1/v2 发牌投影、123 张落牌与回收边界、124 张弃牌、私人手牌与公共数量、越界拒绝及纹理和分页。四色牌协议 v13 双向使用相同版本检查，单测拒绝 v12，未做真实混装连接。

- F-04 旧局受击跨洗牌后再读档，牌序可复现。末张出完后重复请求只结算一次，原桌重开才用 124 张。定向 `:test --tests "*LegacyDeckTest" :engine:test --continue` 4+231 项通过。组末 `clean build --rerun-tasks` 根工程 462、引擎 231，共 693 项全部通过。`python3 -B scripts/assets/verify_jar.py` 通过。见[升级与回退](COMPATIBILITY.md#四色牌存档与回退)。未开游戏或替换共享候选，未做真实存档迁移、降级和人工联机。

`RandomMatchAcceptanceTest` 按既有策略执行 10,000 局，定向与干净构建的结果一致。回合包括被跳过席及终局回合。汽水按出牌计次，覆盖局数指至少打出一次的局数，含末张打出。以下为模拟数据，不能推断真人局的命中率或体验。

| 人数 | 种子 | 局数 | 僵局 | 平均回合 | 汽水出牌次数 | 覆盖局数 | 覆盖率 |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 2 | 200000～203333 | 3334 | 0 | 104.215 | 7701 | 2733 | 81.974% |
| 3 | 300000～303332 | 3333 | 0 | 100.215 | 7814 | 2918 | 87.549% |
| 4 | 400000～403332 | 3333 | 0 | 99.796 | 8310 | 3009 | 90.279% |
| 合计 | — | 10000 | 0 | 101.409 | 23825 | 8660 | 86.600% |

- F-05 过渡共用暂停时钟，但不发私人令牌、不消耗公开决策编号。`:engine:test --tests "*RoundDecisionsTest" --tests "*DecisionClockTest"` 6/6 通过，覆盖截止前 1 ms、恰好截止、慢刻、重复消费和过期请求。

- F-06 自动摸牌和无牌可摸各 900 ms，跳过 1000 ms，起始牌跳过保留先手。按座推进，超时不连扣下一席时间。`:engine:test` 定向 RoundDraw、RoundDecisions、TurnOrder、OpeningEffect、DecisionTimeout、Presence、CardEffect、Preparation、Stalemate 55 项通过，另通过随机对局 3 项。首轮全量中旧断言仍期待惩罚、过牌在同一刻结束，连锁、读档和发包场景随 F-07～F-09 继续核对，组末全量复跑。

- F-07 罚摸、汽水、护盾和跳过按已生效顺序合并同席过渡。`:engine:test` 定向 TurnPacing、连续惩罚、反制、汽水、固定牌序、极端场景和公开 API 等 97/97 通过。+2 无解含落牌 1600 ms，手动接受 1100 ms，测试中的汽水叠加 +2 为 2800 ms。罚摸后可反制立即发放 15 秒。

- F-08 过渡快照记录已处理步骤、连续无牌席数、总时长和已耗时间。`:test --tests "*colorcards.persistence.*"` 24/24，`:engine:test` 定向 PersistenceAndSeatControl、Presence、Stalemate 24/24。验证过渡冻结、部分离线、提前恢复、替补、无牌连续计数、旧局迁移及损坏续接点隔离。

- F-09 `./scripts/gradle17 --offline :test` 根工程 464 项通过。协议 v14 在公开桌面同步受影响席位与固定过渡时长。校验三端事件一致、过渡期无操作令牌、到期不重放、旁观无私牌及汽水后即时反制。未实机联调。

- F-10 `:test --tests "*client.*" --tests "*colorcards.sync.*"` 初次 395 项通过，复查时补齐自动摸一张的手牌落点、断包恢复和非法时长校验，复测 396/396。固定帧覆盖圆环与倒计时分离、+2 在 1100 ms 落完、+4 选色后 1200 ms 落完、大额罚摸加速、旧队列让位、丢包和即时反制。

第二组组末复查了代码、测试和文档。`clean build --rerun-tasks` 最终根工程 468、引擎 236，共 704 项通过，无失败或跳过。10,000 局全部结束，平均回合、汽水出牌次数和覆盖局数与第一组逐组一致。`python3 -B scripts/assets/verify_jar.py` 与 `git diff --check` 通过。仅本地构建，未发布、未实机联调，网络延迟下的动画体感留到第五组结束后统一试玩。

- F-11 首次或跨桌入座挂载成功后请求 OPEN，同桌换座不覆盖开合，独立椅与续局沿用各自入口。`:test` 定向 Room、Chair、Seat、TableLook 71 项和 `:engine:test --tests "*room.*"` 15 项通过。现场挂载、长按防连用与归位实机体验待统一试玩。

- F-12 `CardInputMode.surface` 区分隐藏、HUD 和操作界面。`:test` 定向 CardInputMode、ClientColorCards、Manage、Settlement 38 项通过，覆盖准备、过渡、等待、决策、暂停、管理和结算。旁观切换留第四组。

- F-13 等待只画 HUD，复用圆环、缩放、动画和分页。按常规 GUI 留出底部 48 单位，准备后保留原提示。`:test --tests "*client.*" --tests "*Chair*"` 364 项通过。等待时无 Screen，不拦滚轮、数字键、挖掘、开箱或潜行。实际世界操作与整合包 HUD 遮挡留第五组实测。

- F-14 `:test` 定向 client.colorcards.input、forge.client、DecisionPointer、TableLook 50 项通过。等待从世界事件识别原有左 Alt、R 和改绑侧键，操作沿用右键环顾。新增跨层双击、键盘攻击和使用键长按保护。未实测 ApricityUI 共键、鼠标捕获与回正。

- F-15 Esc 依次处理管理弹层、结算或已选牌，普通局无待处理层直接进入原版菜单。移除旧的右键返回提示。`:test --tests "*client.*" --tests "*colorcards.sync.*"` 399 项通过。测试前台遮挡期间切换决策、超时、离座和最新快照恢复，实际背包、JEI、地图等仍待试玩。

- F-16 `:test` 定向 MatchDisplay、colorcards.sync、client.colorcards.input、SettlementExit 84 项通过。固定牌序联查发牌、切窗、选色、剩余时限、等待、结算、原桌重开与接替。原玩家失去私牌、选择及旧令牌，未自动转入旁观。补测入座长按和准备期旧输入后，`clean build --rerun-tasks` 根工程 475、引擎 236，共 711 项通过，无失败或跳过。10,000 局模拟均结束，无僵局。`python3 -B scripts/assets/verify_jar.py` 校验 396 个类、128 份资源、143 对中英文键。组末已复查本组代码、测试和文档，`git diff --check` 通过。

[原版与整合包输入复验范围](COMPATIBILITY.md#第三组输入复验范围)已分开记录。原版按键只完成自动验证，《剑与王国》左 Alt、R、左 Ctrl 和其他界面共存尚未实测。未启动客户端、投放候选或操作面板服。

- F-17 `./scripts/gradle17 --offline :test` 筛选 Room、Watch、ColorCardsNetworkTest、CardWorldInputTest，31 项通过。按桌与局切换，检查归位优先、8 格边界、移除、换维度、过期消息和按住使用键。实体交互留统一试玩。

- F-18 `./scripts/gradle17 --offline :test --tests "*client.*"` 360 项通过。旁观走公共 HUD，Alt 查看、管理弹窗和 Esc 分层，去掉自动抓鼠标。原版移动、跳跃、开箱及快捷栏按输入路由验证，实机共键待试玩。

- F-19 `./scripts/gradle17 --offline :test` 筛选 client、sync、network，首轮发现退订多一字节，改用三种消息标记后 420 项通过。四色牌 v15 同步升级两端，旁观终局立即释放订阅，仅本地提示 3 秒含末尾 500 ms 淡出。覆盖胜负、平局、后台计时、迟包、换桌、重开和参与者独立结算。

- F-20 `./scripts/gradle17 --offline :test --tests "*tabletop.*" --tests "*card.*" :jar` 93 项通过。`scripts/assets` 下 `python3 -B -m cards.deck --check` 74 张一致，`python3 -B -m unittest test_verify_jar` 7 项通过，`python3 -B verify_jar.py` 核对 129 份资源和 144 对语言键。已检查扇面四向、隐藏本人、飞牌端点和缺图回退。光影实观待统一试玩。

- F-21 `./scripts/gradle17 --offline :test` 筛选 sync、network、Watch、Permission，73 项通过。按实际编解码路径核对两人和一名旁观者，调整隐藏手牌和牌堆顺序后，统一随机局号与权限版本的公共包逐字节一致。旧令牌和接替前的管理请求均失效。

第四组组末验证（2026-12-24）

- Mac 全新隔离副本，Forge 47.4.20，独立服 Java 21、三个简中客户端 Java 17，仅连 `127.0.0.1:25566`。`python3 -B .local/f21/privacy.py` 实测路过、右键旁观与退出、8 格退订、重新旁观、重复操作、离线拒绝强接与清档。TableB 让座后 TableC 接到相同的 8 张牌，原操作者重连旁观无私牌。TableC 首连及 TableB 接替后重连各一次快速直连超时，自动重试后通过，原因未确定。
- `python3 -B .local/f21switch/switch.py` 在两张桌子间切换，分别核对暂停中和进行中的公开视图。第二桌 141 次操作后两端得到相同结果，TableC 只保留本局提示，未打开界面。3.1 秒后已消失，原桌重开不自动跟进，重新右键可加入旁观。两次联查均正常退出客户端并停服保存。脚本和日志仅在本地。
- `./scripts/gradle17 --offline clean build --rerun-tasks` 根工程 484 项、引擎 236 项全部通过，含两到四人共 10,000 局随机对局。`python3 -B scripts/assets/verify_jar.py` 核对 403 个类、129 份资源和 144 对语言键。桌椅、74 张牌图、UI、音效与 7 项发布检查通过。干净构建和两轮联查均使用 `7c166d442e97`。已复查第四组源码、测试、新增文件及文档。整合包输入与光影、手感和玩家验收留第五组后统一进行。未发布或部署。

第五组 · 干净构建与统一试玩准备（2026-12-24）

- F-22 `./scripts/gradle17 --offline clean build --rerun-tasks` 通过 484 + 236 项（含 10,000 局随机对局）。`LegacyDeckTest` 覆盖旧局 122 张、2 张汽水及新局 124 张、4 张汽水，坏档不覆盖。`scripts/assets` 下的 furniture.export、cards.deck、ui.theme 和声音导出 `--check` 通过，74 张牌图、10 个音效、7 项发布脚本测试通过。`python3 -B scripts/assets/verify_jar.py` 核对 403 个类、129 份资源、144 对语言键，JAR 1,166,218 字节，SHA-256 `7c166d442e973fbf63e9d564794a9f37ca503ff4fc1ab73e453917ca698b51f3`。Mac 独立服及三个客户端副本哈希一致。`python3 -B .local/f5/setup.py` 首次遇临时脚本变量重名，修正后干净 Forge 47.4.20、Java 21 独立服加载两份脱敏旧局，格式均为 v1，保存停服通过。客户端用 Java 17，两端协议 v15，回退需还原升级前备份及对应旧包，见[兼容性指南](COMPATIBILITY.md#四色牌存档与回退)。

- F-23 Mac 上执行 `python3 -B .local/f5/regress.py`、`stage.py` 和 `manual.py --check`。两名玩家和一名旁观者通过等待开箱、跨回合保留容器、重复摸牌只减一张、切桌、掉线、停服重载和手牌归位。单人掉线继续，全离暂停，重启保留 28,753 ms。旧局末张结算一致，旁观仅短提示，双方分别关闭，原桌新局 124 张。首轮等待端界面断言未过，补测模拟失焦与恢复，前台时等待方回到世界、操作方进入出牌界面。重载时 A 两次快速直连超时，重试成功，原因未定。四桌已保存，三端和服均退出，25566 无监听。真实切窗、光影、动画体感待人工试玩。

- F-24 已复核专项规则、存档、网络、输入、动画、素材、测试与说明。[实测与四桌路线](docs/compatibility/stage7.md#实服反馈候选与统一试玩)区分自动覆盖、人工待验及阶段 7 剩余 20 项。与 `23281b776632` 按 ZIP 条目对照，新增 15、变化 79、移除 2 个类文件，另增 `card_hidden.png` 并更新中英文文本。合成、模型与模组元数据不变。JDK 17 下 `python3 -B -m unittest discover -s scripts/lan/candidate -v` 14/14、`python3 -B scripts/lan/test_sync.py` 通过。核对共享加密、只读和禁访客后，执行 `python3 -B scripts/lan/candidate/publish.py` 交付 `7c166d442e97`。Mac 临时目录两次 `Candidate.java receive` 分别为 Received 和 Already verified，构建、共享与接收文件逐字节相同。未执行 Windows 接收或面板部署。

### 统一试玩与等待手牌调整

2026-12-24 · `python3 -B .local/f5/manual.py` 启动本机隔离服，TableA、TableB、TableC 以简中进入同一世界。玩家反馈只有等待手牌偏高。普通等待下移 12 个 GUI 单位，额外状态栏时下移 2 个。本人操作和查看时保持原位。未重新启动玩家客户端，调整后实际观感、整合包输入和光影仍需验证。

- `./scripts/gradle17 --offline :test` 定向 HandTransform、HandTray、GuiScaleRegression、MatchDisplay、CardInputMode 75 项通过。`./scripts/gradle17 --offline clean build --rerun-tasks` 根工程 486、引擎 236，共 722 项全部通过。桌椅、74 张牌图、界面和 10 个音效核对一致。JAR 校验、发布检查 7 项、候选工具 14 项和 `scripts/lan/test_sync.py` 通过。
- `python3 -B .local/f5/height_smoke.py` 用新包 `0c4b239c67ca` 在干净 Forge 47.4.20、Java 21 的临时回环服新建世界，放置并读回 `pekora_game_plat:table`，保存停服退出 0。与试玩包逐条对比，仅两个手牌类及其内部类共 5 个 class 文件变化。详见[候选校验值](docs/compatibility/stage7.md#等待手牌调整版)。

- 推送前 Bugbot 审查覆盖本轮代码、测试、资源与文档，重点复查牌组版本、过渡恢复、入座和等待输入、旁观隐私、手牌底板与点击坐标。未发现需要修复的缺陷。`git diff --cached --check` 和阶段 7 清单及链接核对通过。

### 过渡时间调优

2026-12-25 首轮 · 玩家反馈自动事件仍略快。新建的过渡统一增加 250 ms，同席连续效果只加一次，仍以 3 秒为上限。主动摸牌、出牌、反制机会和决策时限不变。已保存的过渡沿用原剩余时间。见[事件时长表](docs/games/color_cards.md#自动事件与过渡)。

- 首轮 `./scripts/gradle17 --offline :engine:test :test --continue` 有 23 项按旧时间推进或检查。已更新精确时限断言，部分流程测试改按实际过渡时间推进。新增旧局跳过已耗 400 ms、重载后只剩 600 ms 的回归用例。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 根工程 487、引擎 236，共 723 项全部通过，含 10,000 局随机模拟。`python3 -B scripts/assets/verify_jar.py` 通过。与上版 `0c4b239c67ca` 逐条比较，仅 RoundDecisions 和 TurnPacing 变化。本地构建 SHA-256 `b0fd5ca755ad33768d4af2e53a249b65ece2dcca6493c5ddfa2abd116497d82e`。未更换共享候选，未启动游戏或操作面板服。

2026-12-25 第二轮 · 在首轮基础上，自动摸牌或过牌、跳过、普通 +2 或 +4 自动与手动接受、护盾、汽水未命中各再增加 1 秒。汽水命中及累计罚摸 5 张以上沿用首轮参数。组合时只延长一次，总时长上限 3 秒。单项时长及实际换人示例见[玩法说明](docs/games/color_cards.md#自动事件与过渡)。

- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 根工程 487、引擎 237，共 724 项通过，无失败或跳过，含 10,000 局随机模拟。核对合并停留、反制时限、旧过渡读档和动画排程。`python3 -B scripts/assets/verify_jar.py` 通过，404 个类、129 份资源、144 对语言键。与 `0c4b239c67ca` 比较，变化限于四色牌引擎，协议仍为 v15。本地 JAR SHA-256 `dcf581a67657003a1edcb1d05e7d93a94bd2763a3d0b4f77dedd2dbcdefdb64a`。未替换共享候选、启动实机或部署，实际节奏待试玩。

- 推送前按 Bugbot 复核相对 `3e99d84` 的代码、测试和文档，未发现需要修复的缺陷。重跑 `./scripts/gradle17 --offline :test :engine:test --rerun-tasks --continue`，724 项全部通过，含 10,000 局模拟。复核 JAR 和 SHA-256 通过。本轮不计入阶段 7 人工验收。

## 阶段 7 记录

**2026-12-23 推送前回归**　从 `074f469` 核对本轮差异。运行 `./scripts/gradle17 --offline :test :engine:test --rerun-tasks`，454 项根工程、230 项引擎测试全部通过，无跳过。JAR 校验及其 6 项测试、候选交付 14 项、开发副本同步、Forge 监听限制与离线身份检查、PairLink 5 项回环测试通过。复核生存合成候选 SHA-256 仍为 `23281b776632b7e161071b60a176cf87e06cd2c3e1890d2dfcf19e2585f58d44`。未启动游戏，实服验收状态不变。

**准备工作 · 2026-12-23**　C5 已完成。依据 Windows 只读报告、面板文件列表、启动参数、KubeJS 日志、存档配置和运行状态，[归档两端差异与原有异常](docs/compatibility/sword_and_kingdom.md)。面板服标注《剑与王国》1.22.1，Windows 原始 RAR 已有校验值，客户端发行号仍待补。调查不计入 30 项执行任务。

**验收边界**　调查时 Windows 真实整合包和面板服均未安装 Pekora。阶段 6 的[候选文件与校验值](#阶段-6-归档)用于对照。进度见[看板](TASKS.md#阶段-7-分组)。

### 第一组 · 隔离环境与候选 JAR

- 7.1.1 已建立[测试记录](docs/compatibility/stage7.md)。JDK 17 运行 `python3 -B scripts/lan/candidate/test_candidate.py -v`，隔离与重复准备、拒绝非托管目录、拒绝链接共 3 项通过。Mac 两次运行 `java --source 17 scripts/lan/candidate/Candidate.java prepare-mac`，核对独立目录和中文设置。Windows 布局用临时 LOCALAPPDATA 验证，实际设备见 7.1.4。尚未启动游戏或生成世界。
- 7.1.2 用 `./scripts/gradle17 --offline clean build --rerun-tasks` 离线执行全部 15 个任务。根工程 382 项、引擎 230 项，无失败或跳过。按[素材检查步骤](ASSETS.md#田园素材制作与管理)复查桌椅、73 张牌图、UI 和 10 段 OGG。`python3 -B scripts/assets/verify_jar.py` 核对 389 个类、124 份资源、143 对中英文键，`python3 -B scripts/assets/test_verify_jar.py` 通过 5 项。产物字节数与 SHA-256 均与[阶段 6](#阶段-6-归档)一致。
- 7.1.3 `python3 -B scripts/lan/candidate/test_publish.py -v` 通过 5 项，含中断与重试、旧版保留、损坏和路径检查。`python3 -B scripts/lan/candidate/publish.py` 将 `77951f6ff865` 放入只读共享的 `Candidates/`，与本次构建逐字节一致。提交 `074f469`，构建输入干净，工作区含未提交文档与脚本。工程快照 `10622536a15a` 和同步入口未改变。
- 7.1.4 **Windows 验收通过。** JDK 17 执行 `python3 -B -m unittest discover -s scripts/lan/candidate -v` 通过 14 项（含上述目录、发布与新增的双向隔离测试），`python3 -B scripts/lan/test_sync.py` 通过开发副本安装、更新、移除和保护回归。用共享中的 `Candidate.java` 在 Mac 临时目录接收实际候选两次，首次 `Received`、再次 `Already verified`，与构建文件逐字节相同。已核对原共享四个文件未变。用户确认 Windows 侧接收没有问题，未附命令输出或散列值。第一组 4/4 通过，安装和联机分开验证。

### 第二组 · 干净 Forge 47.4.20

候选文件沿用 7.1.2。下列 `.local/phase72/` 下的启动脚本、客户端测试驱动和日志只留本机，未打包或共享。跨设备重做见[干净 Forge 复验步骤](docs/compatibility/stage7.md#干净-forge-复验步骤)。

- 7.2.1 在 Mac 用官方 Forge 47.4.20 安装器准备 1.20.1，`python3 -B .local/phase72/smoke.py 17` 仅连接本机。Java 17.0.21.1 两端装同一候选，日志只列 MC、Forge 与 Pekora，`room` 6、`color_cards` 12 均接受。核对简中设置和 JAR 中的「四色牌桌」「桌游椅」键，`give` 两项成功。专服 `-Xlog:class+load` 未加载本模组客户端包。首次快速直连约 30 秒超时，修正测试端模拟距离和超平坦配置提示，重启后通过，原因未定。未使用开发登录辅助，服务端 `stop` 保存完毕。

- 7.2.2 `python3 -B .local/phase72/smoke.py 21`，ModLauncher 确认 Oracle Java 21.0.7 专服配 Java 17.0.21.1 客户端。空 `mods/` 的 TableMISSING 因两条通道不匹配被拒绝，同一服务端随后接受正常 TableA，`list` 只有 1 人。`stop` 后全部维度保存，进程退出 0，`world/level.dat` 存在。未改项目 JVM，面板的 GraalVM 仍待验证。

- 7.2.3 `python3 -B .local/phase72/match.py`，Java 17 双客户端、Oracle 21 专服。独立临时驱动只在客户端调用原有游戏交互、读取实际快照，服务端用控制台准备场地和椅子。双方读到「四色牌桌」「桌游椅」。A 摆桌、换座，B 准备，A 开局。逐次比较公开桌面、行动人及余牌与各自手牌长度。71 次操作中 B 用万能摸四反制 A 的摸二，A 余牌从 2 变为 8。结算 A 胜 B 负，双方场次各加一。原桌重开各 7 张，局 ID 更新，战绩未变。自动联查不代替 Windows 界面试玩。

- 7.2.4 `python3 -B .local/phase72/privacy.py`，三客户端同场。C 旁观无手牌与私人操作，A 重复提交和再发过期摸牌只从 7 张变成 8 张。A 离线后 C 直接请求强接与清档均无效。A 回座再主动让座，C 接替同一席位、收到同一组 8 张牌并实际操作。A 的私人视图撤销，重回旁观仍无私牌，旧管理请求不改变牌局。`./scripts/gradle17 --offline :test --tests … --rerun-tasks` 重跑[所列五个测试类](docs/compatibility/stage7.md#第三人和断线)，21 项全过，覆盖按接收者编码和操作撤权。未装 FTB Teams。

- 7.2.5 `python3 -B .local/phase72/recovery.py`，C 在桌旁观察。B 断线，A 的倒计时从 14,643 降至 12,951 毫秒。全员离开座位后停在 12,751 毫秒，正常停服重启，A 单独回座仍为 12,751。B 到齐自动继续。两人再离座，B 单独回座并提前恢复，A 回座后继续打完。席位、手牌逐项相符。原桌重开后再次停服重启，新局保留，A 胜场和 B 负场均只从 1 增至 2。`./scripts/gradle17 --offline :test … :engine:test … --rerun-tasks` 定向重跑存档、计时、席位、结算和战绩 33 + 31 项全过。

**快速直连复查**　7.2.5 也有一次快速直连超时，重试成功。另用 Java 17 客户端与 Oracle 21 专服，分别执行 `python3 -B .local/phase72/control.py` 和 `python3 -B .local/phase72/again.py`，两组不加测试驱动。纯 Forge 和仅加 Pekora 均 5/5 成功，详见[对照记录](docs/compatibility/stage7.md#快速直连对照)。原因未确定，仍需在 Windows 观察。

**组末回归**　`./scripts/gradle17 --offline :test :engine:test --rerun-tasks` 重跑根工程 382 项、引擎 230 项，无失败、错误或跳过。`python3 -B scripts/assets/verify_jar.py` 通过，`scripts/assets/test_verify_jar.py` 5 项、`scripts/lan/candidate` 14 项和 `scripts/lan/test_sync.py` 回归通过。构建文件、Mac 共享候选和五个安装目录的模组逐字节相同。检查 7 份独立服类加载日志，未发现本模组的客户端类。开发依赖与玩家存档未改动。

### 第三组 · Windows 整合包输入与界面

- 2026-12-23 · 组外补充[桌椅生存合成及配方书解锁](docs/compatibility/stage7.md#生存合成与面板服试玩)。`./scripts/gradle17 --offline clean build --rerun-tasks` 根工程 454、引擎 230 项全过，含 `FurnitureRecipeTest` 两项。`python3 -B scripts/assets/verify_jar.py` 及其 6 项测试通过。与上一候选解压对比仅新增 4 份 JSON。`python3 -B scripts/lan/candidate/publish.py` 已交付，使用 `cmp` 核对共享副本一致。按要求暂停游戏验收，未启动客户端或服务端，未修改面板服。

- 2026-12-23 · 7.2.7～7.2.8 [罚摸动画联合复验](docs/compatibility/stage7.md#罚摸动画联合复验)。Windows 玩家确认 +2、+4 自动与手动接受四种组合、跨页、汽水后即时反制、Esc 收起再开地图返回、转动打断 R、离座后输入恢复通过。临时 8 GiB 参数第二次正常退出，最低提交余量 5.07 GiB。Mac 已对照连接日志，19:33:55 全维度保存，游戏和配对进程均退出 0。`lsof` 核实无监听，离线检查原桌 ID、牌局快照及两份玩家存档，未残留骑乘。本次未重建或重跑 Gradle。

- 2026-12-23 · 7.2.8 [罚摸动画修复候选](docs/compatibility/stage7.md#罚摸动画修复候选)。先用 `./scripts/gradle17 --offline :test` 定向跑收牌、飞牌、回收和队列测试。补充边界后执行 `./scripts/gradle17 --offline clean build --rerun-tasks`，根工程 452、引擎 230，零失败、错误、跳过，含 9 项新增手牌同步测试。模型、73 张牌图、UI、10 段音效及 JAR 校验通过，校验工具 6 项、交付工具 14 项通过。`python3 -B scripts/lan/candidate/publish.py` 交付 `5d62cc17f789`，Mac 与 Windows 隔离副本已完成启动前校验。两端 418 个共同文件内容一致。

- 2026-12-23 · [左 Alt 联合复验](docs/compatibility/stage7.md#左-alt-联合复验)。原键位、改绑还原、跨回合、视角与失焦恢复、+2 和 +4 反制与自动接受、选色、分页通过。M 需先收起手牌，Mac 用 `javap` 核对 Xaero 的前台限制。实包离线检查确认普通 +2、+4 的惩罚提示和飞牌各排 400 ms，个人新牌立即呈现，时序待改进。Windows 原参数首次因系统可提交内存不足退出，临时参数重试完成，稳定性另验。
- Mac 配对成功两次，客机退出后房主离座，正常保存和关闭。两端均无残留测试监听，原桌保留牌局快照。继续按第三组清单补测。未重建 JAR。

- 2026-12-23 · 7.2.7 [左 Alt 修复与交付](docs/compatibility/stage7.md#左-alt-修复候选)。`./scripts/gradle17 --offline :test` 筛选 4 个输入测试类，30/30 通过。`./scripts/gradle17 --offline clean build --rerun-tasks` 根工程 443 项、引擎 230 项，均无失败、错误或跳过。按[素材检查步骤](ASSETS.md#田园素材制作与管理)通过模型、牌图、界面、音效和 JAR 检查，校验脚本 6 项、候选交付 14 项均通过。用 Forge 47.4.20 和模拟客户端对比旧包与新包，单按左 Alt 从无响应变为查看。`python3 -B scripts/lan/candidate/publish.py` 交付 `4e06c2aa63c1`，Mac TableA 诊断副本 419 项一致。18:34 Windows 预检通过，双方共同 418 项内容一致。18:38 Mac 重载原桌，TableA 西侧在座，第二局暂停，已开放 30 分钟限时配对。本次复验结果见上。
- 7.2.7 下的 [T1～T4](docs/compatibility/paired_test.md) 已授权。Mac 已按 T1 将 FTB 修复候选 `10faf5eaca77` 交付到本地只读共享，Windows 已确认候选与六个配对文件校验通过，Windows 确认差异未变，未附逐项清单。四项只用于联机准备，不增加阶段计数，不代替正式对局。
- T1～T4 全部通过。两端候选一致，已核对公开证书指纹。Mac 游戏仅监听本机回环，无局域网公告线程。T3 两端本机各 5/5，[跨机无证书拒绝](docs/compatibility/paired_test.md#t3-跨机补验)及正常配对通过。
- 2026-12-23 [7.2.7～7.2.9 联合试玩](docs/compatibility/stage7.md#双机联合试玩)。Windows 反馈等待环顾、选牌、右键、R、主动摸牌和 GUI 2、3 基本可用。对方回合两次左 Alt 失败。Mac 用 `javap` 核对 Forge 47.4.20，候选对局上下文配合模拟按键状态，复现按下 Alt 时默认修饰键匹配失败。改键、跨回合、特殊牌、分页、失焦和 Mac 画面等仍待测。
- 双机首局中途同名重连，手动归位后手牌保留，倒计时继续。离座再坐未重复弹窗，原桌重发各 7 张。Mac 读回战绩仅一局，TableA 胜、TableB 负。第二局因临时脚本在客机离线后继续操作而推进，未计分。两端游戏退出码 0。Mac 读回原桌快照和两人存档，无残留骑乘，`lsof` 确认 25567～25569 无监听。临时驱动增加停止条件，`python3 -B check_joint.py` 离线模拟 5 项通过，未重开客户端。
- 2026-12-23 [双机复验](docs/compatibility/paired_test.md#双机首次连接与重连)。TableB 首连、断开重连及房主保存重载后再次登录。用户确认重载后连接和入座正常。Mac 使用 `observe_after.py` 和两轮房间快照核对同一桌、两个原身份及 2/4 入座，客机离开后为 1/4。通过 `save_pair.py`、`macctl.py quit` 保存退出，Mac 进程均正常结束。lsof 核对 25567～25569 无监听，读回桌子和两份玩家数据，无残留骑乘。未开局。

- 7.2.6 **单人加载、画面与交互补验通过。** 已核对 Windows 交接原文。首轮候选 `77951f6ff865`，Test 比 Control 仅多 Pekora。最大化 F2 为 3840×2054，保留定制 Photon 和 44 个资源层。玩家确认左 Ctrl 起身。**完整组合正常退出未通过**，Control 与 Test 分别等待至少 93 秒和约 69 秒后结束。
- [Windows 与 Mac 交叉核对](docs/compatibility/stage7.md#mac-只读交叉核对)确认两份模组散列一致。SeedGen 0.9.1 访问器与 DH 3.4.1 字段类型不符，关闭任务异常导致持续等待。Windows 仅排除 SeedGen 的副本从备份恢复，空闲桌椅和玩家骑乘状态正确，约 7.45 秒完成保存，进程退出 0。无法据此确认完整组合退出、专服断开或进行中牌局恢复。
- 7.2.7 早期 Windows 本机双开对照。Test、Test-B 的 340 个 JAR 逐个匹配。12 + 10 GiB 同开到主菜单，人工切窗成功。两次自动激活附近出现 GLFW 原生崩溃，后续改用 Mac 与 Windows 双机联测及人工切窗。
  - A 通过。`./scripts/gradle17 --offline :test --tests '*colorcards.input.*' --tests '*TableLookTest' --rerun-tasks` 8 类 39 项全过，新增 4 项覆盖查看时转入反制、后台超时、右键失焦和连续激活。Mac 在干净 Forge 47.4.20 用 `python3 -B .local/phase727/inputs.py` 驱动真实双端，TableB 长按 Alt 期间转入本人回合，松键保持指针。模拟窗口失焦和重新激活后读取 GLFW 模式，确认右键释放、查看结束和等待环顾恢复，未误改手牌或决策。双端已退出，专服正常保存。尚未覆盖整合包和操作系统实际切窗。
  - B 通过单人检查。`python3 -B .local/phase727/clone.py create` 准备独立 Prism 副本，`macclient.py` 直接启动 Java 17 客户端，`macctl.py create` 建测试世界。`table.py new` 和离开区域后再执行的 `table.py` 均通过，桌 ID 与区块文件相同。用测试驱动操作，未验证启动器登录、真人键位或跨设备联机。YSM 不支持当前平台，Photon 进世界时关闭，保留给 Windows 验收。
  - [附加退出检查](docs/compatibility/stage7.md#保存退出对照)发现 Mac 也卡在 DH 关闭世界的流程。已保存并核对桌子和玩家数据，正常退出和 SIGTERM 均无效，三次采样后仅强制结束该测试进程。另建诊断副本，仅排除 SeedGen，新建与重进均正常保存退出，桌 ID 不变。原实例 8,197 个受检文件散列一致。
  - A、B 准备时执行 `./scripts/gradle17 --offline :test :engine:test --rerun-tasks`，386 + 230 项通过。该轮仍使用旧候选 `77951f6ff865`。

#### Jade 修复与候选交付

- `block.pekora_game_plat.table_space` 与桌心使用相同的中英文名称。新发布检查按方块状态文件核对名称，原检查在新增用例下失败，新检查在旧包检出了遗漏。
- `./scripts/gradle17 --offline clean build --rerun-tasks` 根工程 386 项、引擎 230 项，零失败、错误或跳过。`python3 -B scripts/assets/verify_jar.py` 通过，144 对语言键。`scripts/assets/test_verify_jar.py` 6 项和 `python3 -B -m unittest discover -s scripts/lan/candidate` 14 项均通过。新旧包解压逐条核对，仅两个语言文件各增一键。
- `python3 -B .local/phase727/jade/client.py` 启动 Forge 47.4.20 和 Jade 11.13.2，外置 `trial.py new` 与重载后的 `trial.py` 分别验证 9 格中文标题、入座和桌 ID。两次保存成功，客户端退出 0。英文已核对资源，Windows 实际 HUD 待验。
- `python3 -B scripts/lan/candidate/publish.py` 已在原只读共享放入[候选 `50c91f0cde61`](docs/compatibility/stage7.md#jade-桌边名称)。Mac 用 JDK 17 在隔离目录验证首次接收和重复接收，文件相同，旧版和开发快照未变。Windows 原 7.2.6 证据仍归旧候选。未连接面板服。

#### Mac 并行准备

- M1 通过。`./scripts/gradle17 --offline :test --tests 'dev.gameplat.common.client.*' --rerun-tasks` 实跑 78 类 321 项，全过无跳过。新增 [GuiScaleRegressionTest](src/test/java/dev/gameplat/common/client/GuiScaleRegressionTest.java) 8 组 × 4 项。以 Windows 3840×2054、1305×744、1393×679 和 Mac 1708×960 为输入，模拟 GUI 1.5～3 倍、不同窗口像素密度和整数鼠标位置，核对房间按钮边缘、榜单、每页手牌、确认与取消、视角位移。窗口密度与 GUI 比例为测试变量，真实界面由 W3、W4 和局内验收覆盖。

- M2 已用 `javap -p -c` 核对 6 个模组的输入路径。左 Alt 和 R 有重合绑定，查到界面条件，尚未证实抢键。保留默认配置。见[核查结果](docs/compatibility/stage7_parallel.md)和 [Windows W1～W5](docs/compatibility/windows_w1_w5.md)。

- M3 在 [3 个 DH 版本](docs/compatibility/stage7_parallel.md#m3-退出故障与版本筛选)上核对了 SeedGen 0.9.1 的目标字段。3.4.0、3.4.1 均不匹配，3.3.3 影响 Iris Additions 远景模型。未换包，完整组合的单人保存退出仍未通过。

- M4 [联机方案评估](docs/compatibility/stage7_parallel.md#m4-无需导出面板服的双人方案)已完成。无法整体取回面板服文件，保留托管侧空白测试实例与本机集成服两条路线。原版默认发布会组播，现有 LAN Server Properties 未查到同时约束监听和广播的设置。未实际创建实例或启动联机。

- 本轮回归 `./scripts/gradle17 --offline :test :engine:test --rerun-tasks`，根工程 418 项、引擎 230 项均通过，失败、错误与跳过均为 0。`python3 -B scripts/assets/test_verify_jar.py` 6 项通过，`python3 -B scripts/assets/verify_jar.py` 核对既有候选 389 个类、124 份资源、144 对语言键。未重建候选，构建文件与共享最新文件 SHA-256 一致。

#### Windows W1～W5 与 FTB Teams 修复

- [Windows 交接结果](docs/compatibility/stage7.md#windows-w1w5-回报)已核对。W1 接收及三处散列一致，W2 九格人工通过，W3 两档反馈通过但另一档数值和运行时尺寸待取，W4 单人手动切窗、正常退出与存档读回通过。W5 确认一个可用正版账号，未找到匹配专服。用户确认目标服支持离线玩家，账号数量不阻塞离线玩法验收。未验局内按键、双人权限或完整组合。
- FTB Teams 2001.3.2 启动阶段可返回空 API。桥接调整为按请求查询，拒绝旧世界和失败的同队授权。针对性测试 `./scripts/gradle17 --offline :test --tests '*FtbTeamsBridgeTest' --tests '*MatchPermissionsTest' --tests '*GuiScaleRegressionTest' --tests '*colorcards.input.*' --rerun-tasks` 实跑 10 类 94 项通过。新增 21 项覆盖桥接延迟、撤权及 W3 两个画面尺寸。
- `./scripts/gradle17 --offline clean build --rerun-tasks` 通过 439 + 230 项，无跳过。`python3 -B scripts/assets/test_verify_jar.py` 6 项和 `python3 -B scripts/assets/verify_jar.py` 均通过。与 W1 文件比对，仅桥接类变化。
- [真实 FTB Teams 单人复验](docs/compatibility/stage7.md#ftb-teams-修复复验)在 Mac 新建及重载同一世界，管理器配合临时模拟玩家数据通过 4 轮查询。两轮核实 GUI 2→3→2、非对局快捷键、桌 ID、九格名称与存档，客户端退出 0。Windows 实包与真实第三人接替、清档仍待测。

## 阶段 6.1 记录

- 6.1.1 已核对 6f6cab5 的橡木模型、桌高、椅位和 763,587 字节 JAR。按[对照步骤](docs/assets/color_cards/PLAYTEST.md)，在 Mac 用 `python3 .local/phase61/scene/run.py` 跑本机独立服及两份隔离简中客户端。双端同局、退出和保存通过。临时客户端样牌截图覆盖 8/36 张、1708×960、缩放 3/4、昼夜和 1/7 桌。两段约 3 秒的界面采样为 108.5/112.3 FPS，仅作场景参考，正式性能验证留到 6.3.3。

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

前期在 Mac 的 `.local/6f-preview-v1/` 用 `python3 orchard.py` 生成五组 39 段原创参考音。检查过 45 份 WAV 的格式、首尾、非静音和峰值，最高约 −8 dBFS。另核对了试听压缩包和约 40.8 秒的 M4A 合集。正式版按玩家决定仅保留[10 种提示](ASSETS.md#田园音效设计)，无需分发旧样音。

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

- 6.3.3 同机性能与体积通过。`git archive 6f6cab5` 导出隔离对照工程，依次执行 `python3 .local/phase66/bench/run.py oak`、`python3 .local/phase66/bench/run.py orchard`，用 `python3 .local/phase66/bench/report.py oak orchard` 及 `python3 .local/phase66/bench/results.py` 核对 12 轮数据。田园版单桌与七桌平均帧时间分别为 9.21、9.15 毫秒，较原型分别增加约 0.28、0.26 毫秒。三桌近场同时响两桌，清场后场景、动画和音轨均释放。两版客户端及独立服正常退出。第五组干净构建的 JAR 较原型增加 365,088 字节，详见[帧时间对照](docs/assets/color_cards/PLAYTEST.md#mac-帧时间对照)。

- 6.3.4 自动验收通过。`./scripts/gradle17 --offline clean build --rerun-tasks` 15 项任务全部重跑。核对两套 XML 报告，根工程 382 项、引擎 230 项通过，无失败、错误或跳过，含手牌命中、翻页、选色和管理按钮。按[素材管理说明](ASSETS.md#田园素材制作与管理)复验 73 张卡图、界面、桌椅模型和 10 段音频。`python3 -B scripts/assets/test_verify_jar.py` 5 项通过，`python3 -B scripts/assets/verify_jar.py` 核对 389 个类、124 份资源及 143 对中英文键和参数，JAR 为 1,128,675 字节。`python3 .local/phase66/server_check.py` 用普通 `runServer` 配置和隔离副本在本机启动专服，未带双端辅助类，已正常保存退出。联机验证使用开发环境，尚未在目标整合包运行发布 JAR。

- 6.3.5 已复核第六组变更、同步清单及本机 SMB 只读、加密、禁访客设置。执行 `./scripts/lan/publish` 发布 `10622536a15a`（531 份文件），未提交或推送 Git。Mac 隔离目录用 JDK 17 运行 `Sync.java` 从第一组 `a5f3c8272088` 更新至当前快照，逐份对照文件和版本标记，运行目录保留，两个客户端均为简中。`./scripts/gradle17 --offline -p .local/phase66/receiver/game_plat build` 通过 612 项，生成的 JAR 与原工作区逐字节一致。本机 SMB 端口可连接，未在 Windows 实测本次同步。
- **6.3.5 Windows 试玩通过。** 玩家反馈本轮试玩没有问题。Mac 核对交接快照 `10622536a15a`，531 份文件中只有看板、进度表在交接后更新，代码和资源一致。未收到 Windows 端的版本回显、设备参数、独立日志或耳机分项反馈。

- **6.3.6 复验与归档通过。** 2026-12-23 收到第二次 Windows 试玩反馈后复跑 `./scripts/gradle17 --offline clean build --rerun-tasks`。根工程 382 项、引擎 230 项全通过，无失败、错误或跳过。按[素材检查步骤](ASSETS.md#田园素材制作与管理)重验两份模型、73 张卡图、界面和 10 段 OGG。发布检查脚本的 5 项测试通过，JAR 中 389 个类、124 份资源、143 对中英文键与参数通过校验。与交接快照在 Mac 端构建出的 JAR 逐字节一致。未收到需要修复或另行复验的试玩问题。

## 阶段 6 归档

| 范围 | 证据与结论 |
| --- | --- |
| [第一组](#阶段-61-记录) · 6/6 | Windows 样稿试玩通过，交接快照 `a5f3c8272088` |
| [第二至五组](#阶段-62-记录) · 20/20 | 桌椅和整副牌、界面与输入、动画和音效通过 Mac 分组验收 |
| [第六组](#阶段-63-记录) · 6/6 | 局部换肤、旧档、联机与隐私、性能、干净构建及第二次 Windows 试玩通过。交接快照 `10622536a15a` |
| 构建 | Apple Silicon Mac，Minecraft 1.20.1，Forge 47.4.28，JDK 17。协议 v12、存档格式、注册 ID 和玩法保持不变 |
| 玩家反馈 | 两次 Windows 试玩均反馈没有问题。未收到待处理的辨识、碰撞、操作或声音问题，未收集 Windows 帧时间及耳机专项结果 |
| 后续验证 | [同机帧时间](docs/assets/color_cards/PLAYTEST.md#mac-帧时间对照)仅覆盖 Mac。阶段 7 单独验证发布 JAR、目标整合包、光影、按键冲突及 Forge 版本组合 |

阶段 7 对照用候选文件为 `pekora_game_plat-0.1.0-SNAPSHOT.jar`，共 1,128,675 字节，SHA-256 为 `77951f6ff8658c77bdc9b03d1c4c1cdd27d64544c766fc0c4b3330f27c554836`。阶段 6 仅在本地构建，未发布 GitHub Release。

## 阶段 5.5 记录

**已拆分 5 组 25 项，开发进度 25/25。** 基线 `18d2d35`。分组计划见[详细计划](DEVELOPMENT_PLAN.md#55-界面状态与管理任务拆分)和[交接看板](TASKS.md#当前步骤与交接)。5.4 的 525 项通过记录仅作基线。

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

## 阶段 5.4 记录

**六组 38/38 项已完成，自动验收和最终双端试玩通过。** 沿用 5.3 已验收的玩法和智能输入。[详细计划](DEVELOPMENT_PLAN.md#54-对局界面任务拆分)按依赖分组，验收结果已归档如下。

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

### 5.4.20 区分追加、替换与取消 · 20/38

`HandSelection` 先判取消，再按规则候选追加，仅单选且无法追加时才替换为合法单牌。覆盖缺第三张、取消中间牌、重复牌、跨页与换窗。 `./scripts/gradle17 --offline :test --tests "*HandSelectionTest" --tests "*CardHandLayoutTest" --tests "*HandPagesTest" --tests "*HandReorderTest"` 通过 16 项。

### 5.4.21 显示可操作性 · 21/38

可追加牌显示青色条，可替换牌保持正常，禁用牌沿用 35% 遮罩。取消或切换决策刷新候选，悬停禁用的出牌按钮显示组合原因，移除常驻末牌提示。 `./scripts/gradle17 --offline :test --tests "*HandSelectionTest" --tests "*CardFaceRendererTest" --tests "*HandFaceTest" --tests "*ColorCardsUiLayoutTest" --tests "*CardHandLayoutTest"` 通过 14 项。

### 5.4.22 固定双按钮 · 22/38

普通回合固定左摸牌或重选、右出牌，牌堆不可摸时禁用，客户端按提交令牌锁定本次操作。`./scripts/gradle17 --offline :engine:test --tests "*RoundDrawTest"` 另通过 6 项，覆盖主动摸牌结束回合和无牌可出自动推进。 `./scripts/gradle17 --offline :test --tests "*ColorCardsUiLayoutTest" --tests "*CardPressGuardTest" --tests "*CardInputModeTest" --tests "*HandSelectionTest"` 通过 21 项。

### 5.4.23 拦截重选后的误操作 · 23/38

`CardPressGuard` 让重选或 Esc 后的旧画面失效，鼠标重选后阻断同位置 250 毫秒内的第二次点击。覆盖摸牌、接受、放弃、移开另点和指针恢复。 `./scripts/gradle17 --offline :test --tests "*CardPressGuardTest" --tests "*DecisionPointerTest" --tests "*CardInputModeTest" --tests "*EscapeActionTest" --tests "*ColorCardsUiLayoutTest"` 通过 26 项。

### 5.4.24 预览方向与目标 · 24/38

`RingPreview` 只在本人普通回合按当前真实座次投影。覆盖双人至四人、逆序、缺椅、换席、撤选、旁观和主动护盾。实际收包对照见 5.4.26。 `./scripts/gradle17 --offline :test --tests "*RingPreviewTest" --tests "*RingSeatsTest" --tests "*RingLayoutTest" --tests "*RingMotionTest" --tests "*ColorCardsTimerSyncTest"` 通过 13 项。

### 5.4.25 预览同色清空和收尾 · 25/38

同色清空按整手计算附带数字牌和总减牌数，跨页标亮，不进入手动选择序列。可获胜时显示金色出牌按钮外框，隐藏不会触发的后续效果。 `./scripts/gradle17 --offline :test --tests "*HandSelectionTest" --tests "*CardHandLayoutTest" --tests "*HandPagesTest" --tests "*HandFaceTest" --tests "*RingPreviewTest" --tests "*ColorCardsUiLayoutTest"` 通过 21 项。

### 5.4.26 普通回合双端联查 · 26/38

- `caffeinate -d python3 .local/check5426/run.py` 在本机副本启动独立服和两个简中客户端，三轮均输出 `CHECK5426 ALL OK`。固定牌序与时钟，经服务端正常摸牌将双方手牌增至 25 张，再由 TableB 点击摸牌，TableA 摸牌后双方各 26 张。双端最终确认同桌、同局结算，所有进程正常退出。
- TableB 依次点选数字、反转、摸二并重选。双击重选未误摸牌。出红 1、2、3 后余 23 张，翻页选同色清空，自动标亮另页 16 张红色数字牌，点击附带牌不能取消。仅提交清空牌 ID，服务端结算后余 6 张。随后反转、跳过、摸二，最后一张护盾出完获胜。TableB 共 9 次实际操作，每次双击只产生一个请求，提交前手牌保持原数。
- 选中摸二时对照 TableA 和 TableB 的实际画面。TableA 收到的快照和公共桌面保持不变。后两轮另查服务端发送缓存，确认桌面与公开席位相同、手牌分别归本人、仅 TableB 有决策。另以编解码核对旁观者无手牌。截图位于本机 `.local/check5426/screenshots/`，包括 `attack.png`、`viewer.png`、`straight.png`、`automatic.png` 和 `last.png`。
- 首轮发现普通操作按钮挡住部分桌面顶牌，双按钮之间改留 50 GUI 单位。预告图标向圆心内移，目标框先于余牌数绘制，最终截图核对通过。三、四人预告通过单元测试，实机为两人固定牌序。本项为自动联查，第四组没有单独的玩家试玩结论。

### 第四组回归与审查

- 布局调整后运行 `./scripts/gradle17 --offline :test --tests "*CardHandLayoutTest" --tests "*HandSelectionTest" --tests "*HandFaceTest" --tests "*RingPreviewTest" --tests "*ColorCardsUiLayoutTest" --tests "*CardPressGuardTest"` 通过 28 项。
- 最终运行 `./scripts/gradle17 --offline clean build --rerun-tasks` 通过 504 项（根工程 274，引擎 230，零失败、错误或跳过）。已核对发布包内的手牌、圆环和输入类，中英文各 125 个键一致，无临时联查、测试类或截图。
- 已复查第四组源码、测试及文档，合并重复的选牌测试样本，更新 README、架构、素材和更新日志。未改变牌局规则、网络格式或存档。下一组处理选色、普通反制、闪电和双人反转奖励。

### 5.4.27 绘制四色选择盘 · 27/38

四色盘采用菱形、三角、圆形和方形标识，按 GUI 尺寸避让操作区，中心和分隔线不可选，悬停外扩不改变命中。 `./scripts/gradle17 --offline :test --tests "*ColorWheelTest" --tests "*HandAreaTest" --tests "*DecisionPointerTest"` 通过 7 项。

### 5.4.28 接通选色 · 28/38

移除四色矩形按钮，仅在本人已收到选色令牌时显示圆盘，点击只允许服务端指定颜色。覆盖原色、旧帧双击、Esc 收起、超时、摸四和最后一张。实机复开见组末联查。 引擎另跑 `./scripts/gradle17 --offline :engine:test --tests "*DecisionTimeoutTest" --tests "*SpecialPlayTest"`，通过 17 项。 `./scripts/gradle17 --offline :test --tests "*ColorWheelTest" --tests "*ColorCardsUiLayoutTest" --tests "*CardInspectionTest" --tests "*CardInputModeTest" --tests "*CardPressGuardTest" --tests "*EscapeActionTest"` 通过 28 项。

### 5.4.29 普通反制按钮与提示 · 29/38

反制窗口沿用底边进度条，显示当前 +N 和封顶标识。服务端可选牌决定可点击范围，选中后由接受切到重选，确认按钮显示具体反制动作。 引擎另跑 `./scripts/gradle17 --offline :engine:test --tests "*PenaltyTest" --tests "*DefenseTest" --tests "*ResponseOptionsTest"`，通过 19 项。 `./scripts/gradle17 --offline :test --tests "*ResponseButtonsTest" --tests "*ColorCardsUiLayoutTest" --tests "*HandSelectionTest" --tests "*CardPressGuardTest" --tests "*RingTimerTest"` 通过 21 项。

### 5.4.30 反制目标与总额预览 · 30/38

本人圆环预告反弹或转移的实际目标及总额，摸四待选色保留预告。覆盖双向、抵消、封顶、超限与防御收尾。 引擎另跑 `./scripts/gradle17 --offline :engine:test --tests "*DefenseTest" --tests "*SpecialPlayTest" --tests "*PenaltyTest"`，通过 23 项。 `./scripts/gradle17 --offline :test --tests "*DefensePreviewTest" --tests "*RingPreviewTest" --tests "*ResponseButtonsTest" --tests "*CardInspectionTest" --tests "*HandSelectionTest"` 通过 18 项。

### 5.4.31 闪电与连续惩罚 · 31/38

闪电并存普通惩罚时，雷击和威力高亮，待处理的普通张数调暗。已验证无盾直罚、连续无解、新摸牌可反制、护盾收尾、换窗计时和拦截旧点击。 引擎另跑 `./scripts/gradle17 --offline :engine:test --tests "*ConsecutivePenaltyTest" --tests "*LightningResponseTest" --tests "*DecisionTimeoutTest"`，通过 22 项。 `./scripts/gradle17 --offline :test --tests "*ResponseButtonsTest" --tests "*ColorCardsUiLayoutTest" --tests "*CardPressGuardTest" --tests "*HandArrivalTest" --tests "*TurnProgressTest" --tests "*RingBadgeTest"` 通过 27 项。

### 5.4.32 双人反转奖励 · 32/38

双人主动反转展示反转符号与 ×1，允许放弃或确认一张，改选不组合。验证无牌和超时放弃、不摸牌、奖励不连锁以及防御反转无奖励。 引擎另跑 `./scripts/gradle17 --offline :engine:test --tests "*TurnOrderTest" --tests "*DecisionTimeoutTest" --tests "*DefenseTest" --tests "*LightningResponseTest" --tests "*CardEffectTest" --tests "*PublicTimerTest"`，通过 39 项。 `./scripts/gradle17 --offline :test --tests "*ResponseButtonsTest" --tests "*ColorCardsUiLayoutTest" --tests "*RingPreviewTest" --tests "*HandSelectionTest" --tests "*CardPressGuardTest"` 通过 25 项。

### 第五组回归与审查

- 两次运行本地临时脚本 `caffeinate -d python3 .local/check5432/run.py`，使用简中双客户端及独立服副本，限本机 127.0.0.1:25566。固定牌序和服务端测试时钟，走真实请求与快照。两轮均为两端同桌同局结算，脚本报告 `CHECK5432 ALL OK`，客户端正常退出，独立服收到 `stop`，三进程退出码均为 0。
- 双人主动反转奖励改选摸二，对方跨色补至 +4，摸四叠至 +8 的预告持续到选色。Esc 收起后右键原桌再次选色，点中心无提交，双击红色只提交一次。防御反转没有奖励，护盾消除惩罚。随后雷击 +4 和普通 +2 并存，护盾挡雷后进入独立的 15 秒普通窗口，最后一张跳过直接获胜。旁观投影未含私人数据。
- 复查截图后收紧奖励箭头，避免悬停说明遮挡四色盘，复用同一帧的手牌与反制预告。复跑 ColorWheel、ResponseButtons、DefensePreview、RingPreview、CardInspection 共 18 项，追加极窄布局检查并复跑 ColorWheelTest。第二轮实机确认奖励图形完整。多人反制方向、超时、无解和极窄窗口由自动测试覆盖，本组没有安排用户试玩。
- `./scripts/gradle17 --offline clean build --rerun-tasks` 通过 **515 项**（根工程 285，引擎 230，零失败、错误或跳过）。编译有 API 弃用提示。复查第五组实现、测试、新增文件及文档，`git diff --check` 通过。发布包中英文各 128 个键一致，包含四色盘、决策提示和反制预告，未混入临时验证类、测试类或截图。第五组未改玩法、网络格式或存档。

### 5.4.33 反馈无效操作和超时 · 33/38

误点不可用牌只闪红 150 毫秒，悬停解释原因。本人本地倒计时结束提示约 1.5 秒，换窗清除，实际结算仍等服务端。覆盖时限边界、换窗和布局，双语实机检查留到联查。 `./scripts/gradle17 --offline :test --tests "*ActionFeedbackTest" --tests "*CardInspectionTest" --tests "*HandSelectionTest" --tests "*CardPressGuardTest" --tests "*TurnProgressTest" --tests "*HandFaceTest"` 根工程通过 27 项。

### 5.4.34 补齐提交结果与拒绝处理 · 34/38

协议升级至 v11，个人快照按连接递增排序。提交结果只返回当前请求者，拒绝重试使用新编号。覆盖同决策重复、迟到拒绝、更正合法牌、撤销私人权限及旧局请求。首轮测试枚举同名，修正导入后通过。 `./scripts/gradle17 --offline :test --tests "*SubmissionTrackerTest" --tests "*CardPressGuardTest" --tests "*HandSelectionTest" --tests "*ColorCardsNetworkTest" --tests "*ColorCardsProtocolTest" --tests "*ColorCardsUiLayoutTest"` 根工程通过 28 项。

### 5.4.35 处理慢响应与重新同步 · 35/38

超过 500 毫秒显示等待图标。3 秒无响应后每 3 秒只发送尝试编号，服务端按连接另限 2 秒，返回当前授权视图。验证收起重开、查询只含编号、迟到快照、撤权与断线。 `./scripts/gradle17 --offline :test --tests "*SubmissionTrackerTest" --tests "*CardPressGuardTest" --tests "*ColorCardsNetworkTest" --tests "*ColorCardsProtocolTest" --tests "*ClientColorCardsTest"` 根工程通过 22 项。

### 5.4.36 联机异常与隐私回归 · 36/38

临时场景修正重构前的包名后，`caffeinate -d python3 .local/check5436/run.py` 通过三端旁观、跨桌、B 让座、C 接替和 B 撤权，真实重启后 A/C 双端重连核对暂停原局、归座恢复和继续操作。`caffeinate -d python3 .local/check54361/run.py` 在简中双端拦截已解码回执，验证延迟、两次非法出牌拒绝、保留选择、模拟丢弃第二次拒绝后一次查询恢复、旧回执不解锁重试。B 收到 8 次接受，A 没收到 B 的回执。已核对切窗、背包、聊天、误点红框、摸四选色、雷击接普通反制及结算。两套隔离场景均正常停服退出。 `./scripts/gradle17 --offline :test --tests "*SubmissionTrackerTest" --tests "*CardPressGuardTest" --tests "*CardInputModeTest" --tests "*ColorCardsNetworkTest" --tests "*RingPreviewTest" --tests "*DefensePreviewTest" --tests "*ClientTabletopsTest" --tests "*HandSelectionTest" --tests "*ColorCardsProtocolTest"` 根工程通过 47 项。

### 5.4.37 全量自动验收 · 37/38

`caffeinate -d python3 .local/check5437/run.py` 最终双端同桌结算并原桌重开，局号从 `1732ca72` 变为 `db314be4`，两端一致。核对新局私人席位、计时、选择、报单、等待和动画所属局。客户端用固定三、四席快照补查圆环布局，用游戏字体检查两种语言提示的宽度与换行。完整联机对局使用两个简中客户端，未运行四人完整实局。前几轮临时脚本在准备面板关闭后漏读结果、重开后沿用旧席号，已改为独立读取房间状态和按当局 UUID 核对席位，未为此改变正式房间逻辑。 `./scripts/gradle17 --offline clean build --rerun-tasks` 根工程通过 294 项。

### 第六组自动回归与审查

- 干净构建通过 **524 项**，根工程 294 项、引擎 230 项，零失败、错误或跳过。编译仍有 API 弃用提示。确认协议 v11 拒绝旧版本，语言文件各 136 个键且键集相同。发布包含新反馈、查询和回执类，无测试场景、测试类或截图。
- 已审查本组代码、测试、资源和文档。复查后补上在途提交中断、归座又获得同一令牌时的只读查询，避免旧锁一直保留。调整窄屏反馈位置，针对性测试 18 项通过，随后复跑完整联查与干净构建。`git diff --check` 和新增 Java 文件归属检查通过。本组未改游戏规则及存档格式。

### 5.4.38 最终玩家验收与归档 · 38/38

- 2026-12-20 按[本机双人联机测试](README.md#本机双人联机测试)启动独立服和简中客户端 TableA、TableB，`list` 确认 2/2 在线。用户反馈本次试玩没有发现问题，最终验收通过，无玩家反馈引起的修复项。三、四席布局和网络异常的覆盖范围见上方自动验收记录。
- 两端正常退出，服务端确认两位玩家均离开。控制台执行 `stop` 后玩家数据和所有维度保存完成，三个运行任务均以 0 退出。
- 推送前 Bugbot 审查发现双人反转奖励时，点同色清空自动带走的数字牌会误换牌。新增 ResponseButtonsTest 用例先复现，再修正 HandSelection 的单牌候选过滤。定向复测 ResponseButtonsTest、HandSelectionTest 通过，其他合法功能牌仍可替换，解除清空预览后数字牌可重新点选。该修正未另开双端试玩。
- 修正后执行 `./scripts/gradle17 --offline clean build --rerun-tasks`，525 项通过（根工程 295、引擎 230），无失败、错误或跳过。检查发布 JAR，未混入临时联查类和测试资源，中英文语言键各 136 项且一致。
- 5.4 完成。下一步拆分 5.5 界面状态与管理，阶段 5 整体验收仍待完成。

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

- [DecisionPointer](src/main/java/dev/gameplat/common/client/colorcards/screen/DecisionPointer.java) 仅在等待环顾转为操作指针时定位一次。正常落点在操作栏与手牌之间，极矮窗口回退到上方。弹窗与结算避让、缩放、短窗口及连续切换由 DecisionPointerTest 4 项测试覆盖。
- `caffeinate -d python3 .local/check5310/run.py` 隔离简中双端通过。前台 B 四次从等待进入决策，依次为 854×480 窗口（GUI 4）、961×593 窗口（GUI 2）、1920×1200 全屏（GUI 3）、恢复 961×593 窗口（GUI 1）。读回的 GLFW 坐标换算后横向误差最多 1 个 GUI 单位，纵向与预期一致。未见视角跳动，初始无选牌，点击落点未选牌。通过网络打出万能牌进入选色，指针保持在主动移动后的位置。三进程退出码均为 0，未测真人手感。
- `./scripts/gradle17 --offline test jar --rerun-tasks` 通过，根工程 209 项、引擎 225 项，零失败、错误或跳过。发布包包含 DecisionPointer，不含 Check5310 或 SessionFixture。

### 5.3.9 接入等待环顾 · 2026-12-20 · 9/20

- ColorCardsScreen 按最新决策驱动 TableInput。发牌、等待和主动旁观时自动环顾，进入操作时释放指针。TableLook 区分等待与按右键环顾，自动捕获后以首次移动建立坐标基准。房间面板仍默认显示指针。
- `caffeinate -d python3 .local/check539/run.py` 在 run/pair 简中副本通过。B 点击准备收到服务端确认，再以固定牌序启动会话。前台 B 在发牌和等待时验证 GLFW 捕获，模拟界面鼠标事件核对灵敏度 0.5 与 0、正常与反转纵轴、松开右键仍环顾、使用键及物品使用状态未触发。后台 A 通过网络摸牌后 B 指针恢复，移动不转视角，点击摸牌后双方各 8 张，B 重新环顾，Esc 收起。三进程退出码 0。未测真人鼠标手感。
- `./scripts/gradle17 --offline test jar --rerun-tasks` 通过，根工程 205 项（含新增 TableLookTest 3 项）、引擎 225 项，无失败、错误或跳过。JAR 包含 TableLook，不含 Check539 或 SessionFixture。安全定位、旧输入防穿透与临时查看按后续任务推进。


### 5.3.8 输入模式判断 · 2026-12-20 · 8/20

- 新增 [CardInputMode](src/main/java/dev/gameplat/common/client/colorcards/input/CardInputMode.java)，根据前台状态、弹窗、席位身份、决策和查看键区分交还原版、自由环顾、临时查看与操作指针。只有本人可恢复的暂停自动显示恢复指针，主动旁观默认环顾。
- [CardInputModeTest](src/test/java/dev/gameplat/common/client/colorcards/input/CardInputModeTest.java) 用会话投影验证发牌、先手、等待和旁观，用构造快照覆盖出牌、选色、两类反制、反转奖励、自动推进、过期或错席决策、管理与暂停、结算和临时查看切换。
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

- [ImmediatePenaltySyncTest](src/test/java/dev/gameplat/common/game/colorcards/sync/ImmediatePenaltySyncTest.java) 使用真实会话、操作请求、三份接收者快照和桌面消息编解码。闪电叠加摸二均无解时一次推进产生 1 组 8 个事件，第三张罚摸获得反转时为 1 组 6 个事件。三方公共消息一致，旁观者无私牌，仅下一位操作者获得有效决策。旧请求重发不改变存档或补发动画。
- 每包上限仍为 32 组、512 个事件。既有 PublicActionCodecTest、PendingTabletopActionsTest 覆盖满包、超限拒绝和超限整批回退。实测上述 8 个事件自然时长 3200 毫秒，原客户端跳过整批。修复后按序采样到全部 8 项，另测 6000 毫秒压至 3000 毫秒与 6400 毫秒回退。
- `./scripts/gradle17 --offline :engine:test test --rerun-tasks` 通过，根工程 195 项、引擎 225 项，零失败、错误或跳过。未启动游戏，双端实机留给 5.3.7。

### 5.3.5 旧存档兼容 · 2026-12-20 · 5/20

- 旧版无解普通惩罚与无盾闪电读入后保持暂停。全员归位、手动提前恢复或替补补齐时立即处理一次，沿用已有判雷结果。旧窗口类型、时长或上限异常时拒绝加载并保留原始数据。开局准备仍为 2 秒。
- [LegacyPenaltyPersistenceTest](src/test/java/dev/gameplat/common/game/colorcards/persistence/LegacyPenaltyPersistenceTest.java) 用固定牌序生成的牌桌 NBT 构造旧窗口。5 项用例覆盖暂停再存、恢复后往返、连续罚摸、离线宽限到期与提前回座、全员离座冻结及异常存档保留。
- `./scripts/gradle17 --offline :engine:test test --rerun-tasks` 通过，根工程 192 项、引擎 225 项，零失败、错误或跳过。未使用玩家历史存档，未启动游戏。

### 5.3.4 连续惩罚专项验证 · 2026-12-20 · 4/20

- 新增 [ConsecutivePenaltyTest](engine/src/test/java/dev/gameplat/engine/games/colorcards/ConsecutivePenaltyTest.java) 5 项固定牌序测试。验证两次无解后连续两席自动摸牌，只生成一个新令牌。闪电罚摸的最后一张护盾可防普通惩罚。唯一护盾抵消闪电后普通惩罚立即结算。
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

## 专项重构 R 记录

### R13 干净构建与综合验收 · 2026-12-20

- 在 R12 工作区执行 `./scripts/gradle17 --offline clean build --rerun-tasks`，15 个任务重新执行。根工程 187 项、引擎 214 项均通过，无失败、错误或跳过。对照重构前的 `3ae0baa`，公开测试方法无减少，新增 4 个。资源目录及 gradle.properties 无差异。
- 本地检查 `python3 .local/rbatch/audit13.py` 通过。发布包 `pekora_game_plat-0.1.0-SNAPSHOT.jar` 包含 201 个根工程类、109 个引擎类和 14 个资源文件，未发现重复条目、旧 GameDefinition、LookInput、测试类或临时驱动。引擎依赖检查通过。
- 使用 `python3 .local/r13pair/run.py` 在隔离副本启动 Forge 47.4.28 开发独立服和两个简中客户端，仅连接 127.0.0.1:25566。首轮两端收到胜场榜响应，管理弹窗 Esc 和取消正常。两人离座后桌面暂停，个人快照中无手牌，归座后恢复相同桌号、局号和各自手牌。两端采样到护盾。结算一致，动画结束后双方清桌，TableA 离座查桌和归座均未重弹结算，原桌重开（16445361 → 32e53d48）。三进程退出码均为 0。
- 补测第一次启动时 Forge 找不到主显示器，已结束失败的 TableA，服务端正常退出。确认主屏在线后用 `caffeinate -d python3 .local/r13pair/run.py` 重试，两端均采样到惩罚、同色清空、反转与换色，再次通过暂停恢复、结算清桌和原桌重开（14877757 → d1465b1b）。三进程均正常退出。两局未覆盖所有随机牌效，跳过和闪电等另有自动测试。复跑 `./scripts/gradle17 --offline test` 成功，普通编译输出无临时驱动，JAR 复查通过。
- 用户试玩通过。常规简中双端 TableA、TableB 同时在线（2/2），用户反馈未发现问题。两个客户端正常退出后执行 `stop`，服务端确认所有维度均已保存，三个进程退出码均为 0。本轮联机使用开发环境，未在《剑与王国》中加载发布包。

### 2026-12-20 · R12 归属与依赖复核

- 将 GameDefinition 移至 engine 根包，房间通过回调请求榜单，客户端集中安装四类消息接收逻辑。确定性测试和跨包隔离测试分开，两条 Forge 网络路由都接受隔离检查。按实际断言与包级协作关系保留跨组件测试的归属，例如 DrawAnimationTest 检查 scene 中的飞牌和手牌守恒。
- 房间和对局共用 TableInput，合并手牌缓动、悬浮文字和圆环几何计算。闪电和普通轨迹的宽度、透明度与路径不同，保留各自的顶点组装。核对源码包路径、脚本、资源引用和 Markdown 本地路径。JDK 17 jdeps 在生产包只报 Forge 入口与网络、注册的循环，javap 确认反向引用为内联的 GamePlat.MOD_ID。单独排除这两组常量引用后无其他循环。
- `./scripts/gradle17 --offline test` 通过，根工程 187、引擎 214，零失败、零跳过。与 a88b391 对照，测试公开方法名及数量未减少。
- `python3 .local/r12pair/run.py` 在隔离副本启动独立服与简中双端。两端直接发送榜单请求并收到响应，通过房间同步、管理弹窗取消、完整对局、结算清桌和原桌重开（1b82a127 → 36eb5f0b）。TableA 离座查桌、归座未重弹。三进程退出码均为 0，复跑普通测试成功，普通输出无临时驱动。未人工点击榜单按钮，R13 仍需干净构建、综合实机验收和用户试玩。

### 第三批 R10～R11 四色牌引擎 · 2026-12-20 · 11/13

- R10 整理规则、事件、视图、存档、战绩及调用方。执行 `./scripts/gradle17 --offline :engine:test :compileJava :compileTestJava` 通过。R11 将 ColorCardsRound 从 734 行缩至 275 行，拆出 RoundState、RoundEffects、TurnProgression 和 RoundPersistence。详见[引擎职责](ARCHITECTURE.md#专项重构包规划)。
- 最终 `./scripts/gradle17 --offline build --rerun-tasks` 通过 401/401（根工程 187、引擎 214，无跳过）。包含固定牌序、1 万局随机验收、惩罚顺序、终局与旧档恢复。新增摸四选色中途存档用例，原局和续局均在剩余 7 秒到期后先选色再发送惩罚，重复接受不会再次摸牌。保留原有 RoomNetwork 弃用警告。
- `bash scripts/colorcards/compare` 对历史版本和当前版本各运行 5 万局，均无异常。另用重构前提交 bbc3313 生成 5 万局基准，当前版本五种策略 × 三种人数的 15 组汇总 JSON 与基准逐字节相同。对比的是汇总结果，未记录逐步回放。
- JDK 17 jdeps 检查引擎无 MC、Forge 或 common 依赖，四色牌内部包无循环。发布 JAR 包含迁移后的引擎类，未混入测试和验收驱动。第三批未启动游戏，干净构建与双端实机复验留给 R13。

### 第二批 R7～R9 界面与 MC 公共层 · 2026-12-20 · 9/13

- R7 将 ColorCardsScreen 从 781 行缩至 295 行。拆出对局信息、手牌、结算、管理、公共样式、环顾和 Esc 层级。绘制与点击共用 HandPanel.sample，榜单仍与房间共用布局。见[绘制入口](ASSETS.md#四色牌对局界面)。
- R8 分离会话、权限、对局存档、战绩、桌面分发、视图与请求、更新包。测试用的牌序、时钟和账本入口留在测试目录。R9 按 table、seat、room 分工，座椅实体类型由注册入口传入，查桌、入座与归位经回调通知房间。见[实现说明](ARCHITECTURE.md#专项重构包规划)。
- 每步执行 `./scripts/gradle17 --offline :test`。最终 `./scripts/gradle17 --offline build --rerun-tasks` 通过 400/400（根工程 187、引擎 213，无跳过）。覆盖点击边界、旧档迁移与坏档保护、权限、私牌隔离、战绩去重和协议往返。保留原测试方法，新增两项 Esc 层级测试。RoomNetwork 原有 ResourceLocation 弃用警告仍在。
- 核查 JAR 包含迁移后的公共类，无联机辅助、测试或验收类。JDK 17 jdeps 未发现 common 内部包循环依赖。注册 ID、协议与存档格式未变。
- 临时脚本 `python3 .local/r9pair/run.py` 从 run/pair 复制隔离副本，仅连接 127.0.0.1:25566。两次完整联机均通过，最终复验保留南北 0、2 号椅位，验证换座、拒绝占用座位、拆桌下座和重放生成新桌 ID。双端通过管理弹窗 Esc 与按钮取消、完整对局、结算清桌及 Esc 关闭。TableA 离座查桌和归座未重弹旧结算，双方在原桌从 1dc664f2 重开至 6b137037。三进程退出码均为 0，已恢复普通编译输出。人工体验留到 R13。

### 第一批 R2～R6 客户端桌面 · 2026-12-20 · 6/13

- R2 将手牌、牌面、界面迁至 hand、card、screen，贴图及卡面语言测试独立归类。R3 将 962 行的 TabletopEffects 分成六组特效与共享几何，单文件最长 275 行。
- R4 分离布局、动画和播放队列，引入 PlaybackFrame 与 CardFlight。R5 将 614 行的场景类分为 161 行的帧数据、采样、牌堆投影和效果投影。R6 将 471 行渲染器改为 99 行的绘制入口，牌堆与飞牌、手牌背、文字提示及惩罚分别绘制。更新 [美术资源入口](ASSETS.md)。
- 每步定向执行根工程客户端及四色牌测试。修复拆分类时的括号、布局变换访问权限和测试导入问题后，`./scripts/gradle17 --offline build --rerun-tasks` 通过 398/398（根工程 185、引擎 213，无跳过）。原客户端测试方法均保留，新增四向各席位击盾与落雷落点检查。仍有原有 RoomNetwork 过时 API 警告。
- 核对发布包包含全部新客户端类，无联机辅助、验收及测试类。JDK 17 jdeps 检查四色牌客户端内部包之间无依赖环。桌面子包最长 327 行的 TabletopPlayback 保留完整时间线，ColorCardsScreen 本批仅迁包，下一批 R7 拆分。
- 隔离验证 `python3 .local/check5232/run.py` 输出 `CHECK5232 ALL OK`，双端结算后均清桌，TableA 离座、查桌、归座未重弹，双方在原桌从 494245df 重开至 86193add，三进程均正常退出。B 端截图可见报单和桌面，A 端同一时刻有菜单遮挡。已恢复普通编译输出。人工观感和完整收尾验收仍留待 R13。

### R1 工程目录规划与依赖检查 · 2026-12-20 · 1/13

- 已在 5.2 与 5.3 之间加入 R1～R13。[包规划](ARCHITECTURE.md#专项重构包规划)记录当前依赖、目标目录和迁移前置条件。[工程文件组织](AGENTS.md#工程文件组织)补充文件规模预警、包级访问与测试归属。
- 基线 `3ae0baa`。对照 126 个生产 Java 文件和 83 个测试 Java 文件，以 JDK 17 jdeps 检查已有编译输出。重点复查桌面投影与播放队列双向引用、引擎密封事件、模拟脚本和客户端隔离测试的例外。未移动源码，未改玩法。
- 开发计划和看板的 13 项编号、标题与顺序一致，新增文档链接及 `git diff --check` 通过。本轮仅检查文档和依赖，未重新构建或启动游戏。

## 阶段 5.2 记录

### 5.2.32 完整对局验收 · 2026-12-20 · 32/32 通过

- 最终手动复验。修复后使用 `run/pair` 简中双客户端连接本机独立服，服务端确认 TableA、TableB 在线。用户再次试玩后反馈没有发现问题，5.2 验收通过。
- 收尾。按用户要求向两个客户端发送 TERM，两项 runClient 任务返回 1。服务端确认两人离线后执行 `stop`，所有维度保存成功，退出码 0。随后 `./scripts/gradle17 --offline build` 通过，测试复用上次 397 项全量结果。检查发布 JAR（576,939 字节），未包含双端登录辅助、临时验收类或测试类。

- 修复方向环与普通惩罚提前读取后续快照、抬起手牌下方空白误点、牌堆耗尽时将失效闪电误算为雷击罚摸。客户端点击按当前可见牌面判定，保留悬停防抖。扩充上述边界及结算关闭后快照仍保留的断言。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 395/395（根工程 182，engine 213）。其中 `FourSeatSpecialEffectsTest` 覆盖四席叠罚、反转、跳过、选色、护盾、闪电与重开清理，未启动四个真人客户端。
- 上次隔离脚本反复关闭已隐藏的结算，本次改为只处理可见结算，优先识别首局开局，同步核对两端桌号、局号与旧效果。执行 `python3 .local/check5232/run.py`，简中双端连接独立服 `127.0.0.1:25566`。A/B 首局各发送 7/9 次操作，双方一致显示 TableB 获胜、TableA 剩 11 张。双方关闭结算后原桌重开，桌号前缀 `d5294cdc`，局号从 `0586f655` 更新到 `30fbde02`。两端新局个人视图与公共桌面一致，旧报单和终局效果已清除。脚本输出 `CHECK5232 ALL OK`，双端与独立服退出码均为 0。
- 抽查本地截图 `.local/check5232/screenshots/` 中的首局结算与第二局发牌。脚本通过客户端接口操作，自动结果不覆盖实际鼠标手感和完整按钮流程。脚本与截图仅留本机。

- 简中双端手动试玩反馈：结算关闭后离座再交互会重弹、终局单侧残留对手牌背、补牌后顶部仍报单。右键椅位数与面板人数含义不同，文案易误解。首次反馈后已停服保存。
- 复验修复。按连接与桌实例记住已关闭局号，终局队列结束后不再绘制桌面，移除右键可用椅位提示。顶部文字随新报单显示至多 1.5 秒，余牌增加即取消文字、世界提示及泛金。首翻规则不变。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 397/397（根工程 184，engine 213），含可控时间的报单过期、补牌取消、再次触发和终局清桌边界测试。两份语言文件 118 个键一致，已删除椅位消息键。
- `python3 .local/check5232/run.py` 双端复验通过。两个客户端各发送 10 次操作，结算余牌 0 和 2，双方终局后场景均为空且保留结算数据。服务端让 TableA 离座，确认退订后由客户端查桌、再入座，均未重弹旧结算。两端在原桌从 b880b429 重开到 a7c4e82c，输出 `CHECK5232 ALL OK`，三进程均退出 0。本轮自动化没有逐帧检查报单文字与右键提示，另由用户实际试玩。

### 5.2.31 多人异常实测 · 2026-12-20 · 31/32

- 线协议收包回归：新增 `MultiplayerAnomalyTest`（3 项全链路 `FriendlyByteBuf` 编解码收包用例），校验路过/主动旁观零私牌、迟加入不重播发牌与历史动作、离开 8 格范围移除与双桌跨桌隔离、让座接替后旧操作者失权与世界手牌操作者切换、暂停与存读档重载清理旧动画。
- 真实三端独立服实机：在隔离目录 `.local/check5231/`（简中三客户端 `TableA`/`TableB`/`TableC`，`127.0.0.1:25566`）一次性跑通完整多人异常与真停服二次重载（1 分 31 秒，`CHECK5231 ALL OK`，两段共 7 进程退出码均为 0）：
  - `s1`：A/B 在桌 1 开局出牌 + 桌 2 独立开局 → C 迟加入路过（收世界包、零旧动画、零私牌）→ 右键主动旁观（零私牌并实时观看公开出牌动画）→ 离开桌 1 跨至桌 2（桌 1 缓存清空、桌 2 独立隔离）→ 桌 1 推进后 C 返回（零旧动画重播）→ B 让座、C 接替席位 0（B 立即失权解绑、C 获私牌并成功出牌）→ 全员正常退出并 `stop` 保存停服。
  - `s2`：同存档二次重启独立服，验证桌 1 自动 `PAUSED` 且状态签名与停服前一致（`105/none/shield/2/YELLOW/1|0:8|1:4`），A 重连确认零旧动画残留，A/C 归座到齐自动恢复为 `PLAYING` 并继续出牌。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 394/394（根工程 181，规则引擎 213），`git diff --check` 通过。

### 5.2.30 自动回归 · 2026-12-20 · 31/32

- 同种子确定性与边界隔离：新增 `AnimationDeterminismAndIsolationTest`，以 3 组固定种子运行三人完整对局，对照「跳过动画」与「线协议分发 + 每步 50ms 逐帧采样 + 周期 `interrupt()`」两组执行路径，每步权威公共状态、总步数与最终结算完全一致；扫描全部非客户端编译 `.class` 文件确认零 `net.minecraft.client`、`dev.gameplat.common.client` 与 `dev.gameplat.forge.client` 引用。
- 全量测试与发布打包：`./scripts/gradle17 --offline clean build --rerun-tasks` 通过 391/391（根工程 178，规则引擎 213）；核查 `build/libs/pekora_game_plat-0.1.0-SNAPSHOT.jar`（574,506 字节，325 条目、269 个类含 100 个 `engine` 类），不含测试类或临时验证辅助类。
- 独立服加载验证：确认 4 个 `forge/client` 事件订阅器均带 `Dist.CLIENT`，运行 `./scripts/gradle17 --offline runServer` 正常加载模组并完成初始化（`Pekora Game Plat initialized. Registered games: [GameId[value=color_cards]]`，`Done (2.107s)`），发送 `stop` 正常保存全部维度并退出（退出码 0）。`git diff --check` 通过。

### 5.2.29 洗牌 · 2026-12-20 · 29/32

- 成叠翻飞与场景投影：`CardMotion` 新增 `recycle(layout, count)`，按 `PileProfile.of(count)` 实际厚度围绕几何中心沿抛物弧线翻面 180° 将可回收牌叠从桌心弃牌堆运回角落摸牌堆，四向全部顶点严格位于 `TableBlockEntity.tabletopBounds`（1.75 格渲染上界）内；`TabletopScene` 新增 `RecycleStack` 接入 400 毫秒 `PublicAction.Recycled`，翻飞期间静态弃牌堆保留可见顶牌（`discardSize = 1`），摸牌堆落地前维持 0，场上未失效闪电不受影响，无牌可回收零动画；`TabletopRenderer` 同步绘制成叠牌背翻飞。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 389/389（根工程 176，规则引擎 213），新增 `RecycleAnimationTest` 4 项测试覆盖 400ms 翻回与渲染边界、连续罚摸中途回收衔接、闪电在场与刚失效闪电回收、无牌可回收及暂停/中断/迟加入清理。`git diff --check` 通过。

### 5.2.28 报单与终局 · 2026-12-20 · 28/32

- 报单泛金与 1.5 秒提示：`TabletopPlayback` 为 `PublicAction.AnnouncedOne` 增加独立 1500 毫秒提示槽位（前 1200ms 满亮、后 300ms 淡出，与同动作中央组合/清空提示共存），手牌不再单张、暂停、中断或重开即清空；`TabletopRenderer.showsLastCardGlow` 排除发牌准备期（`discardSize == 0` / `preparing`）与终局，仅在局中剩 1 张手牌时由 `TabletopEffects.drawLastCardGlow`/`drawLastCardMarker` 绘制金色牌背外框与常驻金色标识（暂停冻结脉动），补牌或终局立即清除。双语补齐 `announce_one_world`（119 键一致）。
- 1 秒终局表现与重开清理：`TabletopScene` 新增 `RoundEndEffect` 接入 1000 毫秒 `PublicAction.RoundEnded`，`TabletopEffects.drawRoundEnd` 在有赢家时绘制赢家席双层胜利金环、桌心金色符号与 8 颗升散光点（顶点低于 1.75 格上界、不改光照）衔接结算界面；平局时 `winnerChair` 为空，不亮任何席位金环仅绘中央银金收束环；原桌重开清空一切旧局残留。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 385/385（根工程 172，规则引擎 213），新增 `AnnounceAndEndAnimationTest` 4 项测试覆盖发牌不误亮、1500ms 报单提示与组合共存及补牌清除、1000ms 胜利金环、平局无赢家及暂停/中断/重开清理。`git diff --check` 通过。

### 5.2.27 闪电判定与命中 · 2026-12-20 · 27/32

- 双色判定环与电弧落点：`TabletopScene` 新增 `LightningCheck`（500 毫秒，对应 `LightningEffect.Checked`，精确重现服务端判定色与随机色）与 `LightningStrike`（区分 `SHIELD_BLOCKED` 600 毫秒击盾与 `HAND_STRIKE` 400 毫秒手牌前方落雷并衔接实际罚摸）；`TabletopEffects` 新增 `drawLightningCheck` 与 `drawLightningStrike`，全部采用纯 3D 锯齿电弧与波纹/火花几何（顶点低于 1.75 格上界，不改光照，不生成真实落雷实体）。
- 双重惩罚调暗与恢复：`TabletopRenderer` 抽取并接入 `isOrdinaryPenaltyDimmed`，保证双重惩罚并存时在雷击判定揭晓命中、等待响应、击盾与落雷期间先将普通惩罚调暗至 40%，待闪电结算完成轮到普通惩罚处理时立即恢复满亮。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 381/381（根工程 168，规则引擎 213），新增 `LightningStrikeAnimationTest` 4 项测试覆盖 500ms 命中/未中双色环、击盾与手牌落雷路径及空间落点分离、不足额罚摸衔接、双重惩罚调暗恢复及暂停/中断/迟加入清理。`git diff --check` 通过。

### 5.2.26 闪电持有与传递 · 2026-12-20 · 26/32

- 威力分级与场景追踪：新增 `LightningStyle`（威力 2～8 逐级增强紫电色深、球径、电弧条数与脉动幅度，暂停冻结，威力 8 封顶加环）；`TabletopScene` 新增 `LightningPhase`（`HELD`/`PASSING`）与 `LightningState`，逐帧追踪持有席、最新方向与实时威力，非收尾闪电不进弃牌堆顶，未中判定先增强威力，本席操作结束前稳定持有、结束后再按最新方向传递（含反转回程、连跳传递与回到施放者），终局不残留。
- 3D 雷球与传递渲染：`TabletopEffects` 新增 `drawLightning` 与 `lightningPoint`，在持有席侧上方绘制紫色核心、跃动锯齿电弧、威力 8 双层紫白封顶环及顺/逆时针偏弧传递尾迹（与普通惩罚 `+N` 错位防遮挡，顶点低于 1.75 格上界、不改光照、不生成真实落雷）；`TabletopRenderer` 同步绘制 `lightning_power` / `lightning_capped` 双语威力标签（中英 118 键一致）。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 377/377（根工程 164，规则引擎 213），新增 `LightningHoldPassTest` 4 项测试覆盖 2～8 分级与封顶、未中先增强与待选色期间持续持有、反转/连跳传回施放者、暂停/迟加入/终局清理。`git diff --check` 通过。

### 5.2.25 护盾 · 2026-12-20 · 25/32

- 场景投影与顶牌约束：`TabletopScene` 新增 `ShieldEffect` 并接入 600 毫秒 `CardEffect.Shielded` 播放帧；`Projection.complete/land` 根据同动作后续 `ShieldUse` 严格处理顶牌，确保主动护盾清空当前牌色（`NONE`、自由接色）并保留闪电判定色，普通防御护盾盖顶且沿用原底色，挡闪电护盾仅增弃牌张数且不盖顶，即便多动作同批次也不误改顶牌。
- 3D 护盾特效：`TabletopEffects` 新增 `drawShieldEffect` 并接入 `TabletopRenderer`，主动护盾在弃牌堆外缘扩散 0.6 秒清色银白波纹，防御护盾在防御席前方朝向桌心撑起约 0.6 秒双面半透明蓝白弧面并消散（挡雷增强顶部电白脊线，顶点最高约 1.38 格，低于 1.75 格渲染上界）。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 373/373（根工程 160，规则引擎 213），新增 `ShieldAnimationTest` 4 项测试覆盖主动自由接色、普通防御沿用底色且保闪电、挡闪电不盖顶且保并存普通惩罚与延迟跳过、暂停/中断/迟加入清理。`git diff --check` 通过。

### 5.2.24 万能选色 · 2026-12-20 · 24/32

- 待选四色环与牌内扩色：`TabletopScene` 新增 `ColorSpread`，`TabletopEffects` 新增 `drawWildColorRing`（红/黄/蓝/绿四色弧段围绕中央弃牌堆缓转，暂停冻结）与 `drawColorSpread`（收到 `CardEffect.ColorChosen` 后在顶牌内框区域 400 毫秒由中心向外平滑扩色）。
- 顺序与无残留约束：`TabletopRenderer.showsWildColorRing` 严格限定仅在非终局、非发牌、未扩色且 `awaitingColor == true` 时显示；万能摸四先完成 400 毫秒牌内扩色再触发 `PenaltySent` 传递惩罚；万能牌或万能摸四收尾获胜不选色、不显示四色环，确认后切为着色顶牌且不残留常驻光环。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 369/369（根工程 156，规则引擎 213），新增 `WildColorAnimationTest` 4 项测试覆盖待选环与 400ms 扩色、`+4` 顺序、双万能牌收尾及暂停/迟加入。`git diff --check` 通过。
- 未启动客户端与独立服，实机观感留待 5.2.32 综合实机验收。下一项 5.2.25 护盾。

### 5.2.23 普通惩罚 · 2026-12-20 · 23/32

- 2～12 危险分级：新增 `PenaltyStyle`，危险色从 `+2` 暖白逐步加深至 `+12` 深红（独立于匹配牌色）；`+6` 起启用周期脉动（暂停时冻结为 1.0），`+10` 起在 `TabletopEffects` 绘制旋转能量环，`+12` 附加外环并显示封顶文案（双语新增 `penalty_capped`：`+%1$s 封顶` / `+%1$s MAX`，116 键一致）。
- 合并传递、常驻恢复与接受收拢：`TabletopScene` 新增 `PenaltyPhase` 与 `PenaltyEffect`，`PenaltySent` 叠加（`+2`/`+4`）时在来源席先合并放大再沿弧线传至目标席，反弹与绕行保持累计值携带传递；常驻期间由快照在目标席上方悬浮显示 `+N`（与雷击命中并存时调暗至 40% 透明度）；`PenaltyAccepted` 在 400 毫秒内将 `+N` 收拢进摸牌堆并计算实际可摸张数，随后衔接 `DrawAnimation` 飞牌与实际 `+N` 提示。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 365/365（根工程 152，规则引擎 213），新增 `PenaltyAnimationTest` 4 项测试覆盖 6 档分级颜色/脉动/能量环/封顶、2→6→10→12 叠加及反弹/绕行、足额/不足额跨洗牌/零牌接受收拢、以及暂停/中断/迟加入恢复。`git diff --check` 通过。
- 未启动客户端与独立服，实机观感留待 5.2.32 综合实机验收。下一项 5.2.24 万能选色。

### 5.2.22 反转与跳过 · 2026-12-20 · 22/32

- 3D 桌面效果层：从 `TabletopRenderer` 抽取 `TabletopEffects` 统一绘制简单 3D 桌面几何效果（复用原版白底与 `entityTranslucent`，不改光照、无新增贴图）。对局进行中持续围绕弃牌堆绘制顺/逆时针方向箭头环（中途加入由快照 `PublicTurn.clockwise()` 恢复，暂停冻结停止）。
- 反转与双人奖励：`CardEffect.Reversed` 触发 500 毫秒方向翻转与指向目标席的弧形光带；防御反转（`defense = true`）以暖橙色表现沿原路返回来源席的反弹弧线。双人 `CardEffect.BonusGranted` 在对应席位上方显示「额外出牌 ×1」（1500 毫秒、尾段 300ms 淡出，下一独立动作/暂停/中断立即打断），双语新增 `reverse_bonus_notice`（115 键一致）。
- 跳过与闪电先判：`CardEffect.Skipped` 在目标席亮起 600 毫秒红色禁止符号（`⊘`），目标席持雷时按事件顺序先完成闪电判定/护盾挡雷再播放延后跳过；防御跳过（`PenaltySent` 且 `via = SKIP`）在施放席亮起 600 毫秒绕行禁止符号并沿顺向弧线将惩罚绕过本席传给下家。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 361/361（根工程 148，规则引擎 213），新增 `ReverseSkipAnimationTest` 4 项测试覆盖上述全部场景。`git diff --check` 通过。
- 未启动客户端与独立服，实机观感与遮挡留待 5.2.32 综合实机验收。下一项 5.2.23 普通惩罚。

### 5.2.21 基础动作实机验收 · 2026-12-20 · 22/32

- 在隔离目录 `.local/check5221/` 复制 `run/pair/{server,a,b}`（`127.0.0.1:25566`，`online-mode=false`，双端 `lang:zh_cn`），运行独立服 + 简中双端自动实机验收（`python3 .local/check5221/run.py`，49 秒，`CHECK5221 ALL OK`，服务端与双客户端均退出码 0）。
- **自动实机覆盖**：南向桌通过真实房间面板开局验证 2 秒准备期拒绝提前摸/出牌、世界发牌飞牌与双端临近席位淡入（`openingDealAlphasSeen=true`）及开局零误亮；摸牌 0.6 秒新牌抬高高亮及到期熄灭；Esc 收起界面观察世界桌面后右键重开零误亮；东向桌 3 张顺子（`[green/8/1, green/7/2, green/6/1]`）移动中逐张点选、`HandDeparture` 多张离手淡出、世界 80ms 错峰落牌与中央金色 `顺子 8→6 ×3` 提示及对手摸牌打断；西向桌绿色清空（`totalRemoved=3`）同色半透明光带、附带数字牌全程牌背收拢、清空牌最后盖顶及中央 `绿色清空 -3 张` 提示，且对手侧零数字泄露。已人工核查发牌、摸牌高亮、收起视图、组合与清空各阶段截图。
- **手动试玩与体验优化**：两轮双端手动试玩通过。针对首轮试玩反馈的「悬停上浮后点击选中先掉回底部再上浮」问题，已将 `HOVER_LIFT` 纳入 `HandReorder` 同一 180ms 插值轨道并新增防底边 5px 抖动的 `hoverHitTest`，使悬停→选中、选中→取消均从当前高度平滑衔接，复测通过并正常停服关窗。

### 5.2.20 同色清空 · 2026-12-20 · 22/32

- 牌背收拢与清空牌盖顶：新增 `ClearAnimation` 与 `CardMotion.clearBack`，`TabletopPlayback` 将同动作内相邻的 `Played(CLEAR_COLOR) + Cleared(totalRemoved)` 合并为单条清空播放项（300～560 毫秒）。附带清空的 `totalRemoved - 1` 张数字牌仅以双面牌背先收拢入弃牌堆（不翻转、不更换旧顶牌），清空牌本身延迟起飞并以 300 毫秒翻面最后盖顶；`TabletopScene.Flight` 区分 `DRAW` / `PLAY` / `CLEAR_BACK`，保证满 12 张扇面预留与 21 张极端清空均不越界且全程牌数守恒。
- 同色光带与总减牌数提示：`TabletopScene` 新增 `ClearRibbon` 与 `ClearNotice`，`TabletopRenderer` 在席位到弃牌堆弧线上绘制同色双面半透明光带（复用白底材质与 `entityTranslucent`，位于 1.75 格渲染上界内，不改光照、无新增贴图），并在中央弃牌堆上方 +0.52 格显示含清空牌在内的总减牌数（1500 毫秒，前 1200ms 满亮、后 300ms 淡出，下一独立动作/暂停/中断立即打断，同动作报单保留）。双语补齐 `clear_color_notice`（114 键一致）。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 356/356（根工程 143，规则引擎 213），新增 `ClearAnimationTest` 3 项并在 `TabletopDispatchTest` 补 1 项端到端协议编解码与旁观快照用例，验证 0 张及 1～15 张清空、数字牌全程背面、清空牌末张盖顶、总牌数守恒、光带与提示打断，以及网络与旁观视角零数字泄露。`git diff --check` 通过。
- 未启动客户端与独立服，下一项 **5.2.21 基础动作实机验收** 将在独立服简中双端统一验证 5.2.14～20 全部基础动作并邀请试玩。

### 5.2.19 组合出牌 · 2026-12-20 · 22/32

- 节奏与盖顶：复用 `TabletopPlayback` 与 `TabletopScene` 连续 `Played` 批处理，2～4 张同数字与 3～5 张顺子按提交顺序每 80 毫秒起落一张（五张总耗时 620 毫秒，约 0.6 秒），末张最后落地盖顶；本人手牌由 `HandDeparture` 同步抬起淡出全部组合牌。
- 1.5 秒公共组合提示与打断：`TabletopScene` 新增 `ComboKind` 与 `ComboNotice`，`TabletopPlayback` 在组合起播时激活 1500 毫秒公共提示（前 1200 毫秒满亮、后 300 毫秒淡出），提示余辉不计入后续动作等待；下一条独立动作开始、暂停、中断、缺包或纠偏空包立即打断清除，同一次出牌附带的报单保留提示。`TabletopRenderer` 在中央弃牌堆正上方 +0.52 格绘制朝向观察者的金色阴影文字，双语新增 `combo_same_number` / `combo_straight`（113 键一致）。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 352/352（根工程 139，规则引擎 213），新增 `ComboAnimationTest` 4 项测试，验证 5 张顺子逐张 80ms 落牌与盖顶、同数字/单牌区分、五类打断与保留场景、翻译键与参数及 5 张组合手牌同步淡出。`git diff --check` 通过。
- 未启动客户端与独立服，实机组合落牌节奏与中央提示遮挡表现留待 5.2.21 双端验收。下一项 5.2.20 同色清空。

### 5.2.18 单牌出牌 · 2026-12-20 · 22/32

- 本人离手淡出：新增 `HandDeparture` 并接入 `ColorCardsScreen`。仅在同上下文（桌、局、席位、窗口尺寸）下由服务端权威快照确认移出可见手牌时，从上一帧显示坐标向上抬起 26 像素并在 220 毫秒内平滑淡出；区分同牌面副本、滚轮同步平移、切场景/重置立即清理，残影仅绘制不拦截剩余手牌点击，点击出牌按钮时不提前播放。
- 世界飞出与拒绝隔离：复用 `TabletopPlayback`（单牌 300 毫秒，位于 0.25～0.35 秒）、`TabletopScene`、`CardMotion` 与 `TabletopRenderer`，从席位扇面起飞翻面落至中央弃牌堆，独立于镜头且不驱动人物手臂；服务端拒绝（非行动玩家、非法牌、过期令牌）不发公开事件、不改变手牌，世界与本人界面均零动画。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 348/348（根工程 135，规则引擎 213），新增 `HandDepartureTest` 2 项并在 `TabletopDispatchTest` 补 1 项端到端协议编解码联动用例，验证抬起淡出曲线、同牌面副本、残影不遮挡命中、滚轮/切场景/倒退时钟及三类拒绝零播放。`git diff --check` 通过。
- 未启动客户端与独立服，实机手牌淡出与世界飞牌衔接留待 5.2.21 双端验收。下一项 5.2.19 组合出牌。

### 5.2.17 本人收牌 · 2026-12-20 · 22/32

- 开局发牌：`OpeningDeal` / `TabletopPlayback` / `ClientTabletops` 按本席每张牌背飞行进度（最后 40%，约 100 毫秒）计算个人手牌平滑淡入透明度；发牌结束、暂停、中断、中途加入或已进入本人决策时直接全不透明展示，保证正常操作不等动画。
- 新摸牌反馈：新增 `HandArrival` 并由 `ClientColorCards` 持久维护，按 `(tableId, roundId, seat)` 与实体牌唯一标识 `card.id()` 追踪新增手牌。新摸牌按颜色插入并抬高 8 像素、叠加金白高光共 600 毫秒（前 350 毫秒保持、后 250 毫秒平滑回落），同牌面两张副本互不误亮；打出离手立即清除，洗牌再摸回重新高亮；`ColorCardsScreen` 关闭重开（Esc、背包、聊天）保持同一基线不误亮。
- `CardFaceRenderer` 扩展透明度淡入（前后刷新批量绘制，同时兼容程序卡面与资源包 PNG）与新牌高光叠加；`ColorCardsScreen` 在绘制、悬停与点击命中处统一复用叠加收牌抬高后的布局。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 345/345（根工程 132，规则引擎 213），新增 `HandArrivalTest` 4 项测试，验证 2～4 人发牌淡入及暂停/中断/迟加入回退、同牌面重复副本与 600ms 曲线、多张罚摸与连续摸牌、出牌清理、洗牌再摸以及 `ClientColorCards` 关闭重开不误亮。`git diff --check` 通过。
- 未启动客户端与独立服，实机发牌节奏与新牌高光观感留待 5.2.21 双端验收。下一项 5.2.18 单牌出牌。

### 5.2.16 本人手牌重排 · 2026-12-20 · 22/32

- 新增 `HandReorder`，按每张实体牌唯一标识（`card.id()`）以 180 毫秒 `smoothstep` 插值重排手牌坐标（满足 0.15～0.2 秒约定），同牌面副本互不串位。移动途中目标再变更时从当前显示坐标连续重定向，新增牌直接落位，移除牌立即清理轨迹；切桌、切局、切席位、改窗口、进入旁观/结算或重开界面时即时对齐目标，滚轮手动滚动同步平移轨迹。
- `ColorCardsScreen` 的绘制、悬停和点击命中统一复用 `HandReorder` 采样后的当下显示布局，并在 `mouseClicked` 同步执行 `selection.sync(snapshot)`。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 341/341（根工程 128，规则引擎 213），新增 `HandReorderTest` 5 项测试，验证插值进度、同牌面副本、移动中按画面位置命中与点选、选牌顺序保留、移牌/换回合失效清理、异常倒退时钟保护及滚轮平移。`git diff --check` 通过。
- 未启动客户端与独立服，实机手牌移动点击手感留待 5.2.21 双端验收。下一项 5.2.17 本人收牌。

### 5.2.15 世界摸牌 · 2026-12-20 · 22/32

- 每张摸牌背面飞行 250 毫秒。单段 2～4、5～8、9～12 张分别在 400、600、800 毫秒内连续入手。跨洗牌分段播放，罚摸提示按同次实际入手总数显示。普通摸牌不显示数字。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 336/336（根工程 123，规则引擎 213）。新增 4 项测试并更新跨回收测试，按毫秒检查 1～12 张起落、扇面上限、本人隐藏和张数守恒，覆盖罚摸不足、回收闪电后的普通摸牌、跳帧和中断。`git diff --check` 通过。
- 未启动游戏。席位上方数字可读性与飞牌节奏留待 5.2.21 双端试玩。下一项 5.2.16 本人手牌重排。

### 5.2.14 轮流发牌 · 2026-12-20 · 22/32

- 四色牌频道 v9 增加一次性新局标记。世界桌面从先手起每 50 毫秒顺时针发一张，每张飞行 250 毫秒，各席 7 张落座后用 300 毫秒翻起始牌。双人、三人、四人分别用时 1.2、1.55、1.9 秒。服务端计时不等待动画。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 332/332（根工程 119，规则引擎 213），新增 5 项测试。验证所有 2～4 人椅位组合与先手、四向翻牌、总张数、首次分发、无人接收、续局读档、暂停、重复包、缺包与重连。`git diff --check` 通过。
- 未启动客户端和独立服。下一项 5.2.15 世界摸牌，本人收牌淡入在 5.2.17，实机体验在 5.2.21。

### 5.2.13 静态与动态衔接 · 2026-12-20 · 22/32

- TabletopScene 按公开快照和当前动作分配静态牌堆、扇面与飞牌。TabletopRenderer 已接入基础飞牌绘制，摸牌只显示牌背，出牌区分正反面。静态手牌按当前操作者隐藏，动画中断后恢复最新快照。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 327/327（根工程 114，规则引擎 213）。新增 7 项场景测试和 1 项飞牌模型测试，覆盖分批落地、跨洗牌摸牌、扇面上限、本人隐藏、换人、暂停、跳帧、跨包校正、挡雷护盾保留顶牌和正反面贴图回退。`git diff --check` 通过。
- 未启动游戏。多张罚摸当前同批飞行，逐张节奏留到 5.2.15。下一项 5.2.14 轮流发牌，实机效果待 5.2.21 验收。

### 5.2.12 桌面运动 · 2026-12-20 · 22/32

- 新增 CardMotion，复用静态手牌和牌堆坐标，按进度计算摸牌与出牌弧线、翻面和缩放，不创建世界实体。
- `./scripts/gradle17 --offline :test --tests "*CardMotionTest"` 首次 2/3 通过，发现翻转牌角超过原渲染范围。将桌心方块的渲染上界由 1.5 格扩至 1.75 格，碰撞与占地不变。增加翻面中点测试后 `./scripts/gradle17 --offline test --rerun-tasks` 通过 319/319（根工程 106，规则引擎 213），含 4 项运动测试，覆盖四向四席、牌堆高度、角点、落点与重复采样。
- 未启动游戏，实际绘制尚未接入。下一项 5.2.13 静态与动态衔接。

### 5.2.11 客户端播放队列 · 2026-12-20 · 22/32

- 客户端分桌排队，立即应用最新快照。按实际经过时间跳过已结束的动作，暂定待播时长超过 3 秒时清空积压。跳号后各桌分别重新对齐，暂停、移除、重连和换局不补播。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 315/315（根工程 102，规则引擎 213）。新增 5 项虚拟时钟测试，覆盖多桌交错、重复迟到与缺包、连续组合和跨包顺序、生命周期清理、暂停与终局、低帧率和积压回退。`git diff --check` 通过。
- 本次未启动游戏，尚未接入动画绘制。下一项 5.2.12 桌面运动，实际播放节奏留待实机验收。

### 5.2.10 服务端分发 · 2026-12-20 · 10/32

- 每刻按桌和局次收集已确认操作、准备结束和超时触发的公开动作，向持续可见的连接发送一次。新加入与换局只发最新快照，无人接收时清除动作。批次超限时整刻放弃动画，以最终快照同步状态。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 310/310（根工程 97，规则引擎 213）。新增 4 项分发测试，模拟多接收者并编解码桌面包，覆盖同刻出牌选色、重复请求、自动摸牌、跨桌、换局与超限恢复。扩展接替和结算测试，核对旧操作者无法获取私牌或产生动作，终局事件排在最后。
- 未启动客户端或独立服。实际区块跟踪、旁观与联机收包仍待实机验收。下一项 5.2.11 客户端播放队列。

### 5.2.9 网络编码 · 2026-12-20 · 9/32

- 四色牌频道升级到 v8。桌面快照可附带按请求分组的 16 种公开事件。首包无历史动作，移除包禁止携带动作。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 306/306（根工程 93，规则引擎 213）。新增 6 项测试，覆盖连续效果、逻辑席位映射、结算顺序、批次上限、异常数据以及清空和摸牌的实际字节。保留 RoomNetwork 的已有弃用警告。
- 本次未启动游戏。5.2.10 接入服务端分发，5.2.11 接入客户端队列，实际联机播放待验收。

### 5.2.8 公共状态 · 2026-12-20 · 8/32

- 新增 PublicTurn，桌面首包包含逻辑席位与椅位映射、准备、方向、普通惩罚与雷球状态，报单按余牌数量判断。暂停保留回合，终局清除未处理效果。同步更新桌面包读写和四色牌频道 v7 校验，房间频道不变。
- 首轮报单测试的红 6 被同色清空，改为绿 8 后重跑 `./scripts/gradle17 --offline test --rerun-tasks`，通过 300/300（引擎 213、根工程 87），无失败、错误或跳过。用新建 TabletopTracker 和字节缓冲区验证独立首包、反转回传与雷击、换人后报单、补牌解除、终局清理和非法状态。未启动真实客户端，暂未播放动画。

### 5.2.7 暂停与恢复 · 2026-12-20 · 7/32

- 定向测试 `./scripts/gradle17 --offline :test --tests '*PreparationPersistenceTest' --tests '*ColorCardsSessionTest'` 先复现 1 项异常。损坏的准备期上限 500 毫秒被读档接受。RoundDecisions 现在拒绝此类异常上限，桌子保留原始 NBT。正常已耗 1500 毫秒、剩余 500 毫秒的准备期跨两次读档仍能继续。
- `./scripts/gradle17 --offline test --rerun-tasks` 通过 295/295（引擎 213、根工程 82），无失败、错误或跳过。覆盖全员离开冻结、提前恢复与离线宽限、到齐自动继续、准备到期但未推进时读档、起始摸二不重复、模拟旧版首个普通决策续计、原桌新局重置准备和旧令牌失效。使用虚拟时钟与内存 NBT，未启动 MC。

### 5.2.6 新局准备 · 2026-12-20 · 6/32

- 新局完成发牌并确定首牌后进入 2 秒服务端准备期，复用计时和存档窗口，不下发操作令牌。首次到期 tick 处理首牌、自动摸牌并开启独立计时。旧测试和策略对比用虚拟时钟推进准备期。
- `./scripts/gradle17 --offline test` 通过 289/289（引擎 213、根工程 76），无失败、错误或跳过。PreparationTest 覆盖准备期伪造请求、1999/2000 毫秒、延迟推进、首翻跳过与反转、摸二有无反制及先手自动摸牌。
- `bash scripts/colorcards/compare` 新旧版各 5 万局，异常均为 0。两份 JSON 与本次运行前留存的对应文件逐字节一致。未启动 MC，准备期暂停和重载专项验收留给 5.2.7，发牌动画留给 5.2.14。

### 5.2.5 闪电与结算 · 2026-12-20 · 5/32

- LightningEffect 逐段记录来源、目标、方向、传递威力、判定色、服务端实际抽色和判定后威力。接受雷击后按实摸数量记录，抵挡沿用护盾事件。首次进入终局时追加 RoundEnded，仅含赢家逻辑席位，平局为空。正式战绩结算路径未变。
- `./scripts/gradle17 --offline test` 通过 285/285（引擎 209、根工程 76），无失败、错误或跳过。覆盖反转回传、先雷击再普通惩罚、跳过逐席判定、奖励与选色不重复抽色、威力封顶、空堆及超时、末张护盾挡雷获胜且重复请求与后续 tick 不重发。未用完整牌组触发平局终局事件，未启动游戏或接入客户端动画。

### 5.2.4 普通牌效 · 2026-12-20 · 4/32

- 新增 CardEffect，记录选色、反转方向与奖励、实际跳过的席位、惩罚传递路径和累计量、接受惩罚及三种护盾用法。选色后才传递摸四。主动跳过等闪电处理完才生效，防御跳过只传递惩罚。
- `./scripts/gradle17 --offline test` 通过 281/281（引擎 205、根工程 76），无失败、错误或跳过。覆盖双人反转奖励与防御、四人逆向跳过和混合叠加反弹转移、护盾挡闪电后跳过、手动及超时选色、罚 12 实摸 3。仅验证引擎和宿主测试，未接入客户端动画或启动游戏。

### 5.2.3 摸牌与回收 · 2026-12-20 · 3/32

- 出牌、选色、无参动作与超时推进可按请求采集连续事件。主动摸、自动摸、超时、普通与闪电罚摸共用实际取牌路径。跨洗牌按段记录席位与张数，回收只公开洗回总数，原有 DrawObserver 仍按一次摸牌汇总。未接入网络或客户端播放。
- `./scripts/gradle17 --offline test` 首轮自动摸牌用例因下家有红 8 能接红 0 而失败。修正为绿 6 盖顶并核对连续三次自动摸牌。最终通过 276/276（引擎 200、根工程 76），无失败、错误或跳过。覆盖摸 5 洗 7 再摸 7、恰好摸空、罚 12 实摸 3、空堆闪电结算后回收、顶牌和场上闪电排除。未启动游戏。

### 5.2.2 出牌与减牌 · 2026-12-20 · 2/32

- ColorCardsGame.playWithEvents 返回本次请求的结果和公开动作，原 play 入口保留。ColorCardsRound 按服务端校验过的顺序采集出牌，清空只附总减牌数，整手处理后再报单。拒绝请求不返回旧事件。
- `./scripts/gradle17 --offline test` 通过 273/273（引擎 197、根工程 76），无失败、错误或跳过。固定牌局覆盖逻辑席位、倒序五连、越权与重复请求、隐藏数字、清空报单与直接获胜、特殊牌收尾及末张护盾挡闪电。未接入网络或客户端播放，未启动游戏。

### 5.2.1 公开动作边界 · 2026-12-20 · 1/32

- 5.1 提交 `ae8245a` 已推送并核对上游。引擎新增不可变的 PublicAction 有序事件列表。公开出牌只保留逻辑席位、原始牌色、牌种和点数。摸牌只给实际张数，同色清空只附含清空牌的总减牌数。
- `./scripts/gradle17 --offline :engine:test` 通过 195/195，零失败、错误或跳过。新增 5 项，固定牌局验证副本、私牌和牌序差异不影响对应公开数据，并检查不可变性、非法字段及混入私有对象。此处由测试按规则结果构造事件，实际采集从 5.2.2 开始，未接入网络或启动游戏。

### 2026-12-20 · 仅完成任务拆分（0/32）

- 以 5.1 本地提交 `ae8245a` 为基线。[详细计划](DEVELOPMENT_PLAN.md#52-动画与反馈任务拆分)分为引擎事件与计时（1～7）、同步与播放（8～13）、基础动作（14～21）、特殊效果与综合验收（22～32）。
- 计划在 5.2.21 和 5.2.32 邀请试玩。拆分时未实现或验证 5.2 功能。

## 阶段 5.1 记录

### 5.1.7～5.1.11 提交前复核 · 2026-12-20

- `./scripts/gradle17 --offline :engine:test --tests '*LightningResponseTest'` 新增断言后复现 1 项失败。最后一张护盾挡闪电获胜时，已指定红色的 +4 被误画成无色。改为仅在万能牌直接收尾时清除当前色，保留闪电判定色。挡闪电不盖顶，沿用原指定色。
- 修复后 `./scripts/gradle17 --offline test jar --rerun-tasks` 通过 266/266（根工程 76、引擎 190），无错误或跳过。发布包 242 项，未发现临时验证类、测试类或双端辅助类。本轮未重启客户端，实机范围见下方逐项记录。

### 5.1.11 桌面布局优化 · 2026-12-20 · 5.1 完成（11/11）

- 按试玩后确认的方案 A，出牌堆居中放大 25%，摸牌堆缩小 12.5%，从桌子正面看向左和远端各偏移 9/16 格，斜放 20°。立放手牌和厚度不变。尺寸与美术替换见 [桌面坐标](ASSETS.md#四色牌桌面坐标)。
- `python3 .local/check5111/run.py` 在独立副本用四个模拟席位和一个简中客户端检查 7、8、12、13 张、桌角和四向切换。正面模拟入座高度观察，中央顶牌可见，桌角牌堆与两侧扇面未相交。两进程正常退出。新布局未再进行真人双端试玩。
- `./scripts/gradle17 --offline test jar --rerun-tasks` 通过 266 项（根工程 76、引擎 190，零失败、错误或跳过）。核对实际变换后的四角、间隙、厚度、模型表面和渲染范围。发布包无测试类或临时联调类。

### 5.1.10 独立服双端验收 · 2026-12-20

- `python3 .local/check5110/run.py` 两轮隔离测试，独立服仅监听 127.0.0.1:25566。简中 A、B 分别使用 GUI 缩放 2、3。未主动旁观时检查四向公共桌面、桌角及约 7.9/8.1 格交叉进出范围，无个人快照。随后两端实际骑乘、准备和开局，关闭 B 进程再重启，归座后核对同局身份与手牌张数。服务端脚本推进出牌至结算，两端核对终局无私牌、关闭结算并原桌重开，桌 ID 不变且局 ID 更新。两轮所有进程均正常退出。
- 首轮平视时底部提示遮挡部分弃牌。将配套座椅入座、换椅初始俯角调至 15°，独立椅仍平视，不持续锁定。第二轮去掉脚本调角，开局、重连归座和重开实测两端均为 15°，截图中可辨牌堆、中文牌面和手牌角标。缩放 3 下原版聊天验证警告会短暂覆盖右上状态栏。换椅路径本轮未单独实测。
- 常规 `./scripts/gradle17 --offline test jar --rerun-tasks` 通过 265 项（根工程 75、引擎 190，无失败、错误或跳过），发布包 241 项，不含临时测试和双端辅助类。用户双端试玩反馈整体无问题，提出调整摸牌堆位置，列入 5.1.11。客户端已退出，常规服执行 `stop` 后确认所有维度保存并正常退出。


### 5.1.9 本人隐藏与换席 · 2026-12-20

- 客户端按本桌当前操作者 UUID 隐藏本席牌背，暂离与暂停保留绑定。空席对所有人可见，接替后仅新操作者隐藏该排。沿用现有服务端私牌过滤与权限校验，未改协议。
- `./scripts/gradle17 --offline test jar` 通过 265 项（根工程 75、引擎 190，无失败、错误或跳过）。新增三项测试覆盖同椅同张数换人、暂停和让座的公共同步、主动让座与离线替补的私人包往返及旧操作者缓存替换、操作拒绝。常规复建后发布包无临时验证类或测试类。
- `python3 .local/check519/run.py` 在隔离独立服用脚本切换逻辑席位绑定与在线状态，一个简中客户端固定视角对比截图。接手时仅本人一排消失，暂停与恢复不变，让座、他人接手和旁观暂停时桌面与最初旁观一致。服务端同时核对私牌归属。清桌后双方正常退出。未通过实际骑乘、真实断线或 FTB Teams 联调，双端试玩留到 5.1.10。

### 5.1.8 扇形牌背布局 · 2026-12-20

- 依据实际椅位和公开张数绘制[双面扇形牌背](ASSETS.md#席位扇形牌背)。零张不画，前七张等距展开，之后增加重叠，最多画十二张。真实张数不变。本人隐藏与换席留到 5.1.9。
- `./scripts/gradle17 --offline test jar` 通过 262 项（根工程 72、引擎 190，零失败、错误或跳过）。新增三项测试覆盖 0～122 张布局、四向 44 种座位组合下的牌角位置、牌间间隙与双面几何。实机后常规复建，发布包 241 项，无临时验证类及测试类。
- `python3 .local/check518/run.py` 隔离独立服以种子 0 开四席模拟对局，简中观察客户端从正面和桌角检查。各席依次为 7、8、12、13 张，未见相邻扇面相交。对比 12 与 13 张正面截图，桌面区域仅摸牌堆变化，客户端记录实际 13 张。清桌后双方正常退出。未做真人联机或自定义资源包实测。

### 5.1.7 特殊顶牌外观 · 2026-12-20

- 桌面底色取服务端公开展示色，符号和手牌保持原身份。可选彩色变体与回退见 [世界薄牌原型](ASSETS.md#世界薄牌原型)。闪电令旧有色牌或已指定色的万能牌自由接色时，公开视图用无色闪电标识替代旧颜色，直至牌面更新。实际顶牌、归属、弃牌张数和协议不变。
- `./scripts/gradle17 --offline test jar` 通过 259 项（根工程 69、引擎 190，无失败、错误或跳过），覆盖特殊牌四种底色、贴图路径、无色收尾、万能牌回收、闪电防御与再次出牌。实机后重新构建，发布包无临时验证类和测试类。
- `python3 .local/check517/run.py` 两轮隔离独立服与简中观察客户端，两个模拟席位。种子 348 验证万能牌无色到绿色、摸四无色到蓝色、防御护盾蓝色到主动护盾无色。种子 2 验证蓝 8、无色闪电、待选万能、蓝色万能。核对客户端状态和截图底色，清桌后均正常退出。未做真人双端或自定义资源包实机验证。

### 5.1.1～5.1.6 提交前审查 · 2026-12-19

- 扩大桌心方块实体渲染范围，避免牌堆在视野边缘提前消失。构造公共顶牌时拒绝无色数字牌等非法状态。新增四方向最高牌堆边界测试与顶牌颜色校验测试。
- `./scripts/gradle17 --offline test jar --rerun-tasks` 通过 256 项（根工程 68、引擎 188，零失败、错误或跳过）。`python3 .local/check516/run.py` 复测开局、摸空、回收、暂停、清空和重开，独立服与简中观察端均正常退出。视野边缘仅做几何断言，未做真人双端试玩。随后 `./scripts/gradle17 --offline test jar` 通过，发布包不含临时验证类或测试类。

### 5.1.6 双牌堆与厚度 · 2026-12-19

- 牌堆按张数调整高度，空堆不绘制。只画外壳，侧壁最多十层，总高不超过 0.20 格。参数见 [世界薄牌原型](ASSETS.md#世界薄牌原型)。
- `python3 .local/check516/run.py` 在隔离独立服用两个测试席位操作，一个简中观察客户端斜视截图。依次验证空桌、开局 107/1、双堆 45/36、摸空 0/36、回收再摸 34/1（顶牌仍为蓝 6）、暂停、清空、重开 107/1、清空。暂停前后截图一致，重开恢复初始牌堆。两进程均正常退出，未做真人双端验收。
- 初测修正几何断言原地修改顶点的问题。最终 `./scripts/gradle17 --offline test jar` 通过 254 项（根工程 67、引擎 187，零失败、错误或跳过）。验证空堆、1～122 张高度、普通与自定义纹理几何、真实规则回收保留顶牌。发布包 239 项，无临时验证类和测试类。


### 5.1.5 卡牌模型与渲染接线 · 2026-12-19

- [世界薄牌原型](ASSETS.md#世界薄牌原型) 已接入客户端方块实体渲染。每侧一张薄牌，牌背与公开顶牌复用资源路径和中文标识。6、9 加底线区分方向。分层厚度和特殊牌底色留给 5.1.6～7。
- `python3 .local/check515/run.py` 在专用副本启动本机独立服（127.0.0.1:25566）和一个简中观察客户端。服务端用两个测试席位开局，未入座客户端收到 v6 桌面并显示牌背与黄色 9，清桌后缓存清除。首次目视后加底线复测，两轮服务端和客户端均正常退出。最终正面 6 帧、斜视 4 帧、对面 5 帧，每个固定角度的截图哈希一致，未观察到闪烁。未验证真实双人操作、资源包实机替换或其他光影环境。
- 首次几何测试触发游戏注册表初始化，将渲染材质绑定移至客户端入口后复测。最终 `./scripts/gradle17 --offline test jar` 根工程 66 项通过（新增贴图映射、顶点绕序与覆盖面积两项），引擎 186 项未变、沿用上次结果。JAR 238 项，无 Check515、devpair 或单元测试类。


### 5.1.4 桌面坐标与朝向 · 2026-12-19

- 新增四向固定布局，按正面座位区分左摸右弃和顺时针椅位，提供局部坐标与世界坐标转换。尺寸见 [四色牌桌面坐标](ASSETS.md#四色牌桌面坐标)。
- `./scripts/gradle17 --offline test jar` 通过。根工程 64 项通过，新增 4 项覆盖四向、负世界坐标、44 种朝向与座位组合、模型边界及非法输入。引擎 186 项未改动，沿用已有结果。JAR 包含布局类且无测试类。暂未接入绘制，5.1.5 实机检查牌底与桌面，5.1.8 再核对扇形实际边界。


### 5.1.3 客户端多桌缓存 · 2026-12-19

- v6 公共包接入客户端主线程，按维度与桌心查询，移除时匹配桌实例和局号。切换世界清理旧维度，保留连接内序号。断线清空并重置序号，重连后忽略旧连接的迟到包。个人面板单独维护。
- `./scripts/gradle17 --offline test jar` 通过。根工程 60 项通过，引擎 186 项未变、沿用上次结果。新增 5 项测试覆盖两桌进出、重开与替换、维度切换、断线重连、面板隔离。JAR 231 项，含缓存类，无测试类。未启动 MC，实际联机与世界绘制待验。

### 5.1.2 服务端公共同步 · 2026-12-19

- 四色牌协议 v6 新增独立下行包。每刻末仅检查有对局的已加载桌子，向跟踪桌心区块且距桌心不足 8 格的同维度玩家发送。每条连接独立去重，离开、清桌或换局先撤销旧身份。保留结算桌子索引供附近观察，卸载或清桌时移除。
- `./scripts/gradle17 --offline compileJava`、`./scripts/gradle17 --offline test jar` 通过。根工程 55 项通过，引擎 186 项未变、沿用上次结果。新增 4 项测试覆盖距离与维度、独立连接、重复帧、离开重入、跨桌重开及逐字段核验公共包，握手测试拒绝 v5。JAR 共 229 项，包含公共同步类，无测试类。
- 未启动 MC。真实区块跟踪和收发仍待联机验证。当前客户端仅解码，5.1.3 再缓存，不影响个人面板。


### 5.1.1 公开桌面数据 · 2026-12-19

- 上一轮已推送并核对远端 `65f9634`。新增 `PublicPiles` 和 `ColorCardsTabletop`，不暴露私牌、牌序、卡牌副本号或操作。由会话映射逻辑席位到实际椅位，桌子正面起顺时针编号。弃牌堆含顶牌，不含单独传递中的闪电。结算后沿用当前内存会话展示收尾，未改变仅持久化未完成对局的策略。
- `./scripts/gradle17 --offline test` 通过 237 项（引擎 186、根工程 51，零失败、错误或跳过）。新增四项测试覆盖开局、两种万能牌选色、护盾、闪电、非连续椅位、暂停读档、清空与万能牌收尾。未启动 MC。下一项为 5.1.2 网络同步与编码隔离测试。

## 阶段 5.0 记录

### 审查收尾 · 2026-12-19

- 基于 `9b29bb4`。四色牌频道 v5 双向要求版本一致，保留枚举占位。读档复用正常开窗的反制判断，拒绝不可出的旧 KEEP、普通或闪电反制与手牌不符、原始时长错误的窗口。离线宽限仍由独立时限控制。
- `./scripts/gradle17 --offline test jar` 通过 233 项（引擎 184、根工程 49，零失败、错误或跳过）。发布 JAR 220 项，无模拟工具和新增测试类。协议验证覆盖握手判断，未重跑真实双端或混版连接。中文卡面待 5.1.10 目视。
- [五组策略脚本](README.md#四色牌五组策略回归)已整理至 `scripts/colorcards/`。首次合并策略时历史基线发现旧版 KEEP 选择被跳过，修正后执行 `./scripts/colorcards/compare`，两版各 50,000 局全部决胜，零异常。用 `cmp` 核对两份 JSON，与原始 5.0.5 两份结果逐字节相同。后续无需本机临时副本。

### 5.0.5 五组策略新旧对照与双端验收 · 2026-12-18

#### 程序卡面中文化补充 · 2026-12-19

- 将 `CardFaceRenderer` 中的程序绘制英文卡面与牌背标记改为语言键渲染（`gui.pekora_game_plat.color_cards.card_{corner,center}_*`、`card_back_mark`），简体中文显示 `反/反转`、`跳/跳过`、`清/清空`、`变/变色`、`盾/护盾`、`雷/闪电` 与牌背 `牌`（数字 `0`～`9` 与 `+2`/`+4` 不变），英语文件保留对应缩写；同步更新 `ASSETS.md`。
- 执行 `./scripts/gradle17 --offline test` 通过（根工程 48/48，引擎 182/182，新增全部 13 个卡面语言键与中文映射断言）。未启动 MC 客户端目视实机卡面（若常驻试玩端运行中需重载资源或重启后生效）。

#### 5.0.5.1～5.0.5.3 五组策略 100,000 局对照

旧版取 `6c447d8` 引擎源码导出副本，新版取当前引擎；使用临时隔离对照程序 `.local/check505/sim/`（不入库、不进发布包）。每组每版各 10,000 局（2 人 3,334 局 `200000..203333`、3 人 3,333 局 `300000..303332`、4 人 3,333 局 `400000..403332`），配对相同座位、牌序与模拟玩家种子，长局门槛固定为 `> 200` 回合，E 组分档固定为剩 1～2 张 0%、3～6 张 5%、7 张及以上 10%。旧版 A 组汇总已逐项核对与 [5.0.1 旧规则基线](#501-旧规则万局基线--2026-12-18)完全一致。全部 100,000 局（旧 50,000 + 新 50,000）均满足 122 张牌归属唯一与手牌净变化守恒，全部决出胜负（0 平局、0 超限、0 异常种子）。模拟步数不换算为真人时长。

| 组别 | 人数 | 场均回合（旧 → 新 / 差值） | 场均决策步数（旧 → 新 / 差值） | 回合 P95（旧 → 新 / 差值） | 最长回合（旧 → 新） | 长局比例 `>200`（旧 → 新 / 差值） | 胜 / 平（旧 → 新） |
| --- | ---: | --- | --- | --- | --- | --- | --- |
| A (16%) | 2 | 81.496 → 99.681 (+18.185) | 96.9 → 81.2 (-15.7) | 217 → 265 (+48) | 510 → 615 | 6.33% → 10.95% (+4.62pp) | 3334/0 → 3334/0 |
| A (16%) | 3 | 77.057 → 94.710 (+17.653) | 88.1 → 78.1 (-10.0) | 177 → 244 (+67) | 424 → 548 | 3.15% → 8.58% (+5.43pp) | 3333/0 → 3333/0 |
| A (16%) | 4 | 80.686 → 96.225 (+15.539) | 92.1 → 81.4 (-10.7) | 177 → 228 (+51) | 411 → 689 | 3.00% → 7.71% (+4.71pp) | 3333/0 → 3333/0 |
| B (10%) | 2 | 64.704 → 77.905 (+13.200) | 76.3 → 62.0 (-14.3) | 163 → 196 (+33) | 370 → 478 | 2.10% → 4.77% (+2.67pp) | 3334/0 → 3334/0 |
| B (10%) | 3 | 64.019 → 74.488 (+10.469) | 72.4 → 60.4 (-11.9) | 146 → 172 (+26) | 439 → 462 | 0.90% → 2.58% (+1.68pp) | 3333/0 → 3333/0 |
| B (10%) | 4 | 66.836 → 75.752 (+8.916) | 75.3 → 63.5 (-11.9) | 138 → 165 (+27) | 281 → 404 | 0.81% → 1.95% (+1.14pp) | 3333/0 → 3333/0 |
| C (5%) | 2 | 54.008 → 65.193 (+11.185) | 63.3 → 51.0 (-12.3) | 132 → 168 (+36) | 359 → 652 | 0.75% → 2.52% (+1.77pp) | 3334/0 → 3334/0 |
| C (5%) | 3 | 54.412 → 62.794 (+8.382) | 60.9 → 50.5 (-10.4) | 118 → 140 (+22) | 295 → 386 | 0.36% → 0.93% (+0.57pp) | 3333/0 → 3333/0 |
| C (5%) | 4 | 59.767 → 65.076 (+5.308) | 66.8 → 54.3 (-12.5) | 120 → 137 (+17) | 269 → 342 | 0.24% → 0.69% (+0.45pp) | 3333/0 → 3333/0 |
| D (0%) | 2 | 47.134 → 54.974 (+7.840) | 54.8 → 42.5 (-12.4) | 111 → 133 (+22) | 263 → 359 | 0.51% → 0.75% (+0.24pp) | 3334/0 → 3334/0 |
| D (0%) | 3 | 49.294 → 54.984 (+5.690) | 54.7 → 43.8 (-10.9) | 102 → 118 (+16) | 251 → 301 | 0.12% → 0.48% (+0.36pp) | 3333/0 → 3333/0 |
| D (0%) | 4 | 52.814 → 57.421 (+4.607) | 58.4 → 47.7 (-10.7) | 102 → 117 (+15) | 223 → 295 | 0.18% → 0.18% (+0.00pp) | 3333/0 → 3333/0 |
| E (动态) | 2 | 52.377 → 63.082 (+10.705) | 61.3 → 50.0 (-11.4) | 124 → 160 (+36) | 328 → 487 | 0.48% → 2.04% (+1.56pp) | 3334/0 → 3334/0 |
| E (动态) | 3 | 53.846 → 61.488 (+7.642) | 60.4 → 50.0 (-10.4) | 118 → 140 (+22) | 324 → 297 | 0.30% → 0.66% (+0.36pp) | 3333/0 → 3333/0 |
| E (动态) | 4 | 58.059 → 62.811 (+4.752) | 65.0 → 53.0 (-12.0) | 118 → 130 (+12) | 279 → 275 | 0.12% → 0.45% (+0.33pp) | 3333/0 → 3333/0 |

| 组别 | 人数 | 实际主动摸率（旧 → 新） | 主动摸（旧 → 新） | 被迫摸（旧 → 新） | 超时摸（旧 → 新） | 普通罚摸（旧 → 新） | 闪电罚摸（旧 → 新） | 峰值均值/最高（旧 → 新） | 先手胜率（旧 → 新） |
| --- | ---: | --- | --- | --- | --- | --- | --- | --- | --- |
| A | 2 | 16.03% → 15.92% | 26235 → 33772 | 65961 → 75437 | 9676 → 8758 | 48826 → 53834 | 13313 → 14647 | 11.914/29 → 12.308/27 | 49.580% → 51.080% |
| A | 3 | 15.96% → 15.93% | 26256 → 33504 | 51899 → 61680 | 8928 → 8737 | 48266 → 53068 | 13049 → 14311 | 12.143/30 → 12.361/29 | 34.563% → 35.104% |
| A | 4 | 16.01% → 15.95% | 28250 → 34726 | 48970 → 57273 | 9533 → 9043 | 52604 → 56370 | 14701 → 16008 | 12.685/29 → 12.939/27 | 25.413% → 24.482% |
| B | 2 | 9.97% → 10.08% | 12635 → 16147 | 55140 → 64030 | 7637 → 6715 | 39454 → 43276 | 10548 → 11582 | 11.142/26 → 11.518/24 | 49.790% → 50.570% |
| B | 3 | 10.05% → 9.96% | 13482 → 16037 | 45123 → 52048 | 7337 → 6696 | 41042 → 43270 | 11036 → 11607 | 11.526/30 → 11.702/27 | 34.023% → 33.453% |
| B | 4 | 10.01% → 9.92% | 14457 → 16698 | 41504 → 47468 | 7766 → 6786 | 45302 → 46564 | 12774 → 12970 | 12.176/27 → 12.244/24 | 25.713% → 25.593% |
| C | 2 | 4.96% → 5.08% | 5163 → 6639 | 47273 → 56662 | 6302 → 5484 | 33774 → 37206 | 8936 → 9678 | 10.660/32 → 10.926/24 | 50.780% → 49.880% |
| C | 3 | 4.94% → 4.97% | 5584 → 6633 | 38822 → 45536 | 6208 → 5604 | 36024 → 37806 | 9436 → 9943 | 11.118/25 → 11.236/27 | 33.243% → 33.033% |
| C | 4 | 5.03% → 4.96% | 6416 → 7068 | 38315 → 41806 | 6983 → 5911 | 41234 → 41570 | 11578 → 11674 | 11.787/27 → 11.761/26 | 24.932% → 25.773% |
| D | 2 | 0.00% → 0.00% | 0 → 0 | 42554 → 49655 | 5500 → 4474 | 29822 → 32224 | 7764 → 8389 | 10.276/22 → 10.479/23 | 51.530% → 49.550% |
| D | 3 | 0.00% → 0.00% | 0 → 0 | 36440 → 41500 | 5619 → 4830 | 33112 → 34390 | 8672 → 8895 | 10.812/25 → 10.876/24 | 33.993% → 34.653% |
| D | 4 | 0.00% → 0.00% | 0 → 0 | 34258 → 37965 | 6083 → 5134 | 37640 → 38162 | 10400 → 10679 | 11.425/28 → 11.455/28 | 26.073% → 25.773% |
| E | 2 | 6.34% → 6.49% | 6497 → 8316 | 44229 → 52804 | 6180 → 5392 | 32688 → 36050 | 8488 → 9393 | 10.822/32 → 11.149/23 | 52.370% → 51.290% |
| E | 3 | 6.37% → 6.36% | 7175 → 8395 | 37517 → 42956 | 6178 → 5570 | 35428 → 37186 | 9344 → 10051 | 11.290/25 → 11.418/24 | 34.473% → 33.483% |
| E | 4 | 6.52% → 6.40% | 8165 → 8888 | 35699 → 38649 | 6765 → 5806 | 40460 → 40310 | 11538 → 11324 | 11.974/27 → 12.044/25 | 25.353% → 25.173% |

#### 5.0.5.4 独立服双端联机实机验收

- 在隔离独立服（`127.0.0.1:25566`，种子 `424242`）与两个简体中文客户端（`TableA`、`TableB`）上完成两阶段实机验收（临时脚本 `.local/check505/live/`，共 6 个进程退出码均为 0，耗时 1m32s）。
- **主动摸牌与防重放**：第一局开局验证私牌互斥与旁观者零私牌（`bytesA=173`、`bytesB=209`、`bytesSpec=142`）；`TableB` 确认界面无 `KEEP` 按钮后点击 `DRAW`，手牌 7 → 8 且立即换到 `TableA`（`nextDec=2`）；随后重放过期 `DRAW` 令牌与废弃 `Action.KEEP` 包，服务端均拒绝且牌局零变化。
- **无牌自动摸与隐私**：第二局 `TableA` 打出 `red/5/1` 后，无合法牌的 `TableB` 自动摸入 `green/6/1`（手牌 7 → 8，不开决策窗）并直接推进回 `TableA`（手牌 6，新令牌号），验证两端私牌互斥及旁观者零私牌（`bytesA=209`、`bytesB=177`、`bytesSpec=142`）。
- **重启重连与下一席同步**：全员断开后冻结剩余时间 `4992ms` 并正常停服；独立服重启读档保持暂停与精确 `4992ms`；两端重连点击椅子自动归位恢复后，`TableA` 打出 `red/6/1`，回合同步切至 `TableB` 且其可直接打出第一阶段自动摸到的 `green/6/1`（`bytesA=165`、`bytesB=205`、`bytesSpec=142`）。

### 5.0.4 网络与现有界面适配 · 2026-12-18

- 保留 `ColorCardsView.Action.KEEP` 枚举占位（标 `@Deprecated`）避免网络编码序号错位；`ColorCardsGame.act` 与服务端 `ColorCardsSync.dispatchAction` 直接拒绝废弃的 `Action.KEEP` 和过期令牌，`ColorCardsActionRequest.simple` 禁止新造 `Action.KEEP`。`ColorCardsUpdate.Panel.KEEP` 与界面开合语义保持不变。
- 现有客户端 `ColorCardsUiLayout` 与 `ColorCardsScreen` 移除 `KEEP` 按钮、标签与提示分支；正常回合提示区分有牌可摸（提示摸一张直接结束回合）与牌堆已空无摸牌按钮；同步清理中英文语言文件中的 `btn_keep`/`hint_keep` 并新增 `hint_select_no_draw`。
- 执行 `./scripts/gradle17 --offline test` 通过 230 项（引擎 182，根工程 48，零失败、零跳过），覆盖枚举序号稳定、废弃 `KEEP` 包与跨席自动摸牌后旧令牌拒绝、`Panel.KEEP` 语义、无摸牌按钮布局及中英文键一致性。未启动 MC，双端联机实测留待 5.0.5。

### 5.0.3 旧存档兼容 · 2026-12-18

- 保持 `FormatVersion = 1` 兼容。读档时校验 `drawnChoice`、`pendingWild`、`openDecision.timeoutKind` 与牌局状态一致性，冲突或终局残留均判 `CORRUPTED` 并在 `TableMatchStorage` 原样保留不覆盖。
- 旧 `KEEP`/`drawnChoice` 存档因牌已入手，恢复时不重复摸牌，按“保留”推进一次至下一有效决策（支持跨无牌席位自动摸牌与闪电命中）；旧 `NORMAL` 有合法牌保留精确剩余暂停时间，无合法牌按新规自动摸牌推进；旧 `BONUS` 有合法单牌保留原窗口与剩余时间，无合法单牌自动放弃且不摸牌。
- 修复暂停态下迁移开启新决策的 `DecisionClock` 计时基线（保持已耗为 0 与满额 `duration`，恢复后若行动者仍离线再由 `resume` 压至 5 秒宽限），并清理 `ColorCardsRound` 与 `RoundViews` 中运行期已失效的 `drawnChoice`/`KEEP` 分支。
- 执行 `./scripts/gradle17 --offline test` 通过 229 项（引擎 182，根工程 47，零失败、零跳过），新增引擎与 NBT 层旧 `KEEP`、旧正常、旧奖励、暂停、手动恢复、二次重载幂等及错配坏档测试。未启动 MC，网络与界面留待 5.0.4。

### 5.0.2 新局摸牌与回合推进 · 2026-12-18

- 开局和后续普通回合共用合法性检查。正常摸牌即结束，无合法牌时自动摸一张并推进，连续多席仍逐席判断闪电、惩罚、跳过和僵局。双人反转奖励无合法单牌时直接放弃。新局不再打开保留窗口；旧快照读取逻辑暂留给 5.0.3。
- DrawObserver 按实际入手区分五种来源，不传牌面。模拟逐步核对手牌总数，覆盖连续跨席摸牌及同色清空。首次引擎测试有 10 项旧脚本预期不符，更新固定牌序和新回合断言后，执行 `./scripts/gradle17 --offline test` 通过 223 项（引擎 177，根工程 46）。补强同一席连续两回合的旧令牌拒绝断言并复跑通过。覆盖可用新牌留手、连续整圈自动摸牌、超时、闪电补牌反制、空堆回收、僵局和无牌奖励。
- 10,000 局全部分胜负，2/3/4 人平均回合数分别为 99.681、94.710、96.225，平均决策步数为 81.2、78.1、81.4。此次为自动回归，不能推断实际耗时。[5.0.5 五组策略对照及双端验收](DEVELOPMENT_PLAN.md#505-模拟与联机验收)尚未执行。未启动 MC。

### 5.0.1 旧规则万局基线 · 2026-12-18

生产版本 `6c447d8`，沿用 4A.3.3 的种子、座位、模拟时钟和决策策略。有牌可出且可摸时，未超时的模拟玩家有 84% 概率出牌。数据描述模拟策略，不代表真人用时。5.0.5 仅以本表核对 A 组旧版，其他策略需各自运行新旧两版。4C 的 `513f19c` 改变了随机流，包括首次洗牌前额外取种子，因此不能直接比较 4A 的历史步数。

| 人数 | 种子（含端点） | 胜负局 / 平局 | 回合总数 | 场均 / 最长回合 | 先手胜场 / 胜率 | 局内手牌峰值均值 / 最高 |
| --- | --- | --- | ---: | --- | --- | --- |
| 2 | 200000..203333 | 3334 / 0 | 271709 | 81.496 / 510 | 1653 / 49.580% | 11.914 / 29 |
| 3 | 300000..303332 | 3333 / 0 | 256831 | 77.057 / 424 | 1152 / 34.563% | 12.143 / 30 |
| 4 | 400000..403332 | 3333 / 0 | 268928 | 80.686 / 411 | 847 / 25.413% | 12.685 / 29 |

按终局回合编号计数，含起手跳过、被跳过席和获胜回合。摸后选择、反转奖励、选色不另计。先手取随机指定席位，分母含全部对局。峰值取每局各席单人手牌数的最大值。

| 人数 | 主动摸 | 被迫摸 | 正常超时摸 | 普通罚摸 | 闪电罚摸 | 全部超时次数 | 平均决策步数 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 2 | 26235 | 65961 | 9676 | 48826 | 13313 | 14384 | 96.9 |
| 3 | 26256 | 51899 | 8928 | 48266 | 13049 | 12904 | 88.1 |
| 4 | 28250 | 48970 | 9533 | 52604 | 14701 | 13664 | 92.1 |

摸牌列为实际入手总张数，不含起手。正常阶段有牌可出仍摸计主动，仅能摸牌时手动摸计被迫，正常超时摸单列。惩罚超时仍计入对应罚摸。全部超时次数包含非摸牌决策，不能与摸牌列相加。逐局核对起手总数加实摸减移出等于结算余牌。旧版每步仅操作者可获得新牌，5.0.2 加入跨席自动摸牌时须同步更新统计，逐次记录自动摸牌及峰值。

运行 `./scripts/gradle17 --offline :engine:test --tests '*RandomMatchAcceptanceTest' --rerun-tasks`，3 项通过，含万局、300 组有无非法请求对照和单局复现。临时加入 HEAD 旧测试副本同跑，两版共 6 项通过，三组原有汇总指标完全一致，新增指标两次一致。副本已移出源码目录。未启动 MC，未执行新规对照。

## 阶段 4D 记录

- 2026-12-18 · **4D.10 路径 B 通过（10/10）。** 全新隔离世界，中文客户端 TableA、TableB 开局并全员断开。独立服正常保存、重启，同桌同局、顶牌、牌堆张数与行动席位一致。暂停前后剩余时间均为 4994 毫秒，等待 30 tick 不扣时。A 点击东椅回到南席，手牌与停服前完全一致。TableC 接替前无个人手牌，确认接替后坐北席，继承 B 的原手牌并自动恢复。B 的席位和私牌访问已撤销。终局 A 一胜、C 一负，B 不记场次，磁盘战绩文件中也仅有 A、C 和该局 ID。测试使用模拟同队关系，实际 FTB Teams 联调留到 Windows 整合包阶段。两轮共六个进程均正常退出。
- **阶段 4 综合验收。** 路径 A 见 4D.8，独立重启去重见 4D.9，路径 B 见上。执行 `./scripts/gradle17 --offline clean test build`，根工程 46/46，引擎 175/175，含 2～4 人共 10,000 局随机模拟，零失败、零跳过。JAR 217 项，完整性检查通过，无测试或临时联调类。仍有 RoomNetwork 和 RoomViews 的旧 API 编译提示。本轮未修改玩法或发布代码。

- 2026-12-18 · **4D.9 通过（9/10）。** 隔离 Forge 独立服使用两个模拟席位，正常停服并重启 4 次。出牌前黄 9、席位 0、剩余 29263 毫秒，出牌后黄 2、席位 1、剩余 29513 毫秒。两次读档均暂停，桌子与对局 ID、完整手牌、107 张牌库顺序、弃牌及决策状态均一致。首轮直接比较 NBT 列表失败，复测确认 SeatHistory、PlayerNames 的映射项排列可变，按 UUID 核对完整解码值，有序字段仍逐项比较。结算后两次加载均无残局，重送同一结算均返回 DUPLICATE，A 一负、B 一胜。全部进程正常退出。`./scripts/gradle17 --offline test jar` 成功，测试沿用缓存，发布包无临时类。本次不覆盖强制中断或真人替补。

- 2026-12-18 · 4D.8 用户在本机双端试玩后反馈未发现问题。两个客户端正常退出，测试服执行 `stop` 并确认所有维度已保存。

- 2026-12-18 · **4D.8 路径 A 自动验收通过（8/10），用户双端试玩通过。** 隔离独立服与两中文客户端在同桌连续开三局。首局 TableA 胜、TableB 负，分别关闭结算，原房主和座位保留、准备清零，两个客户端各自看到正确名次与一场战绩。重新准备开局后桌 ID 不变、对局 ID 改变、各发 7 张新手牌。重发旧局摸牌和清档请求，新局仍保留 107 张牌库和双方 7 张手牌。第二局清档、第三局中途拆桌，服务端与两端仍各计一场。两端进入下界后榜单缓存均已清空。正常停服后检查战绩文件含首局 ID、不含第二局 ID。未执行重启读档，留给 4D.9。三进程均正常退出，常规构建成功，测试沿用缓存，发布包不含临时联调类。

- 2026-12-18 · **4D.7 通过（7/10）。** 房间上方增加胜场榜入口，Esc 或返回按钮回房间。在座者关闭结算后展开同桌房间。隔离独立服三中文客户端（.local/check4d7/）通过空榜、Esc、让座、清档、替补、终局房主顺延、关闭结算、查询两人战绩及返回按钮检查。目视确认中文榜单及本人高亮，四进程退出码均为 0。新增同桌返回及 320×240 等尺寸布局命中测试，`./scripts/gradle17 --offline test jar` 根工程 46/46、引擎 175/175（沿用），发布包通过。完整原桌重开留至 4D.8。

- 2026-12-18 · **4D.6 通过（6/10）。** 四色牌网络协议升至 v4。按连接身份单独回包，暂取前 10 行，附本人胜负平与全榜名次。客户端断线或卸载世界清缓存，序号过滤迟到回包。新增 4 项测试覆盖请求字段、同名、榜外本人、条数限制、空榜与失败、缓存清除及迟到响应。`./scripts/gradle17 --offline test jar` 根工程 44/44，引擎 175/175 沿用上次结果。尚未接入 UI，真实双端收发和切换世界留待 4D.8。

- 2026-12-18 · **4D.5 通过（5/10）。** 世界账本支持查询限行胜场榜及本人全榜名次、场次、胜负平和胜率。相同胜场按精确胜率比较，并列暂用 1、1、3，同名按 UUID 稳定展示，零场无名次。新增 4 项测试并扩展文件重载测试，验证并列、极近胜率、空榜及榜外本人统计。`./scripts/gradle17 --offline test jar` 根工程 40/40、引擎 175/175，打包通过。尚未同步客户端或展示界面。

- 2026-12-18 · **4D.4 通过（4/10）。** 新局与续局共用终局回调，重建房间前按冻结结果入账。暂停、清档和拆桌不调用正式结算。`./scripts/gradle17 --offline test jar` 根工程 40/40，引擎 171/171（Gradle 判定无变化），打包通过。新增 4 项，覆盖主动终局、超时后终局、重复平局、暂停清空、写盘失败重试和补记中断去重。连续超时不会自行判平，未直接触发 tick 僵局。拆桌与重启实机验证仍在 4D.8～4D.10。
  - 文件保存使用同目录临时文件原子替换。失败保留脏标，下一次世界保存重试。主账本拒载时尝试另存 `pekora_game_plat_color_cards_stats_pending.dat`，修复主账本并重启后补记。主账本和待补文件均不可写、成功保存前进程异常退出，仍可能丢失未落盘结果。战绩文件与区块存档无跨文件原子性。

- 2026-12-18 · **4D.3 通过（3/10）。** 使用主世界 SavedData 保存四色牌累计值、显示名与每局去重结果，路径为世界目录下的 `data/pekora_game_plat_color_cards_stats.dat`。新增 4 项测试，临时目录真实文件往返、重复载入、冲突、独立目录隔离、坏文件不覆盖及未知版本拒载通过。同版本测试使用 DataFixer 替身。`./scripts/gradle17 --offline test jar` 根工程 36/36、引擎 171/171，发布包包含战绩类。尚未接入终局回调，未启动独立服验证跨维度及重启。

- 2026-12-18 · **4D.2 通过（2/10）。** 每款游戏的内存账本按结算 ID 去重，结果或操作者冲突时保留首次记录。四色牌按 UUID 累计胜负平，总场次由三项相加。名字只用于展示，UUID 改变时不自动合并。`./scripts/gradle17 --offline :engine:test` 通过 171/171，含万局模拟和 6 项新增测试，覆盖跨局累计、同 ID 不同游戏、重送与冲突、改名、无人记账及累计异常。未接入 MC 或磁盘存档，真实跨桌与重启验证留待后续。

- 2026-12-18 · **4D.1 通过（1/10）。** `Settlement.toMatchRecord()` 复用对局 ID，将终局操作者 UUID 和胜负平冻结到独立战绩记录，不保存手牌或剩余张数。固定牌序实测最后一手前离线仍记负、替补获胜归新玩家、让座后无人接手不记个人场次。另测僵局、重复转换与重复操作者拒绝。`./scripts/gradle17 --offline :engine:test` 通过 165/165，含 10,000 局模拟。尚未累计、持久化或接入服务端，本项未启动游戏。

## 阶段 4C 记录

- 2026-12-18 · **4C 审查修复 4/4 通过。** 登录及桌子重载核对在线状态，替补挂载前后核对在线名单，实际挂载成功后才交接。断线宽限到期后导出时间不超过有效时限，异常类型的 MatchSnapshot 原样保留并禁止覆盖。新增 5 项回归测试，包含超出宽限 10 毫秒后暂停、读档及单次超时。执行 `./scripts/gradle17 --offline clean test jar`，根工程 32/32、引擎 161/161（含万局模拟），发布包 198 项，无联调或测试类。
  - 独立服三端复测。首轮脚本误读离线玩家个人视图，改用服务端席位快照后在 `.local/check4cfix2/` 通过。验证真实断线、Forge 取消骑乘后保留原持有人和私牌、重试后继承原 7 张牌、主动让座及结算房主交接。四个进程正常退出。登录处理使用模拟登录事件，同队关系使用测试实现，未实测真人重新登录或真实 FTB Teams。此次存档边界用 NBT 往返测试验证，未重新执行停服重启。

- 2026-12-18 · **4C.6 通过，阶段 4C 全部完成并通过自动综合验收（6/6）。** Mac、Java 17、Forge 47.4.28，隔离目录 `.local/check4c6/`（独立服 `127.0.0.1:25566` + `TableA`/`TableB`/`TableC` 三简体中文客户端，通过 `TeamAccess` 注入 `{TableA, TableC}` 同队关系、`TableB` 非同队，全流程耗时 1 分 18 秒，全部 4 个进程退出码为 0）：
  - **真问题拦截与修复**：首轮实机抓出两处缺陷并修复——① `ColorCardsSync.handleManage(TAKE_OVER)` 对可空席位操作者调用 `Stream.findFirst()` 导致接替空席时抛出 NPE（已改为判空循环并全库审计无同类问题）；② 二次确认弹窗半透明底板导致下方出牌提示穿透（已改为弹窗期间隐藏底层操作条并使用不透明深色弹窗底板，复核截图 `.local/check4c6/tmpg452d20s/screenshots/confirm_yield.png` 清晰无重叠）；
  - **Round 1（主动让座、空席接手、防跨席窥牌与二次确认清档）**：`TableB` 二次确认让座后立即下座清空缓存；非同队 `TableC` 旁观（接替前零私牌）二次确认接手空席，自动落座北椅并继承精确 7 张手牌；校验 `TableB` 失去私牌且同局禁止跨席接替 `TableA` 席位；`TableA` 二次确认清空未完成对局，确认不触发结算且保留在座成员重建房间；
  - **Round 2（离线同队替补原房主与终局房主交接）**：`TableA`（房主南椅）与 `TableB`（北椅）开局后 `TableA` 离线，同队 `TableC` 旁观确认接替前零私牌且具备清档权限，二次确认接替离线房主后自动落座南椅并继承精确 7 张手牌；随后打完至结算，服务端核验被替补原房主 `TableA` 已移出房间、房主按椅位顺序自动交接给北椅 `TableB` 且准备状态清空；
  - **干净构建与人工试玩**：执行 `./scripts/gradle17 --offline clean test jar` 全绿（根工程 27/27、`engine` 161/161），发布 JAR `build/libs/pekora_game_plat-0.1.0-SNAPSHOT.jar` 共 `318,126` 字节 / 198 个条目，无测试、临时脚本、PNG 或 `devpair` 类。2026-12-18 用户已在本地独立服 + `TableA`/`TableB` 双客户端完成 4C 手动试玩并确认无问题；真实安装 FTB Teams 模组的整合包联调留待阶段 7。

- 2026-12-18 · **4C.5 通过（4C 进行中 5/6）。** Mac、Java 17、Forge 47.4.28，隔离目录 `.local/check4c5/`（独立服 `127.0.0.1:25566` + `TableA`/`TableB` 双简体中文客户端，总耗时 1 分 34 秒，两阶段全部 6 个进程退出码为 0）：
  - **Phase 1**：`TableB` 对局中潜行下座，点击东椅（非原椅）自动归位回北椅并恢复完整手牌；拆掉北椅后右键桌面保持绑定且不强制进入旁观，补回北椅后右键桌面自动归位；双端下线后服务端自动暂停（`pausedRemainingMs=25259`）并执行真实 `stop` 停服落盘；
  - **Phase 2**：重启同一服务端读取磁盘 NBT，校验 `TableId`、`RoundId`、顶牌、牌堆、双方手牌与剩余时限（`25259ms == 25259ms`）完全一致且暂停期间零扣秒；`TableA` 重启后点东椅自动回南椅，点击「手动恢复对局」成功恢复计时；再次离座暂停并等 `TableB` 右键桌面归位后验证全员到齐自动恢复；
  - 目视核对截图 `.local/check4c5/tmp09et5kru/screenshots/paused_after_reload.png`，发现窄窗口下右侧管理按钮列（原 `y=44`）与顶栏居中信息框底边（`y=56`）轻微擦边，已将 `ColorCardsUiLayout.manageButtons` 起始位置下移至 `y=62`（将在 4C.6 三人实机截图复核）。

- 2026-12-18 · **4C.4 通过（4C 进行中 4/6）。** 新增 `TeamAccess`（默认无队伍不互认）与隔离加载的可选 `FtbTeamsBridge`（`dev.gameplat.forge.compat.ftbteams`，经 `ModList.isLoaded("ftbteams")` 加载并在异常时回退 `false`），新增 `MatchPermissions` 完整实现 5 项已确认权限规则；升级 `ColorCardsSnapshot`/`ColorCardsUpdate`/`ColorCardsManageRequest`/`ColorCardsNetwork`（v3）支持空席编码、各席状态（`SEATED`/`AWAY`/`OFFLINE`/`VACANT`）与按接收者计算的 `ManageCaps`；`ColorCardsSync.handleManage` 实现服务端权威校验的 `YIELD`、`CLEAR` 与 `TAKE_OVER`；`ColorCardsUiLayout` 与 `ColorCardsScreen` 新增右侧管理按钮列、居中二次确认弹窗（`Esc` 第 0 层优先取消弹窗）与席位状态展示，同步 11 组中英文语言键。执行 `./scripts/gradle17 --offline test jar` 全绿（根工程 27/27，新增 `MatchPermissionsTest` 2 项；`engine` 161/161；发布 JAR 198 个条目无测试或联调类）。尚未在真实多客户端联机验收（留待 4C.5、4C.6）。

- 2026-12-18 · **4C.3 通过（4C 进行中 3/6）。** 新增 `ActiveMatches`（先离座再下线时同步标记 `OFFLINE`）与 `ColorCardsManageRequest`（`ColorCardsNetwork` v2，服务端校验 `RESUME` 手动恢复）；改造 `ChairInteraction` 与 `RoomViews` 实现对局中右键桌面或任一配套椅子（含他人已坐椅子）按本人绑定自动归位并直接展开对局界面，缺椅时保留绑定并提示补放（且 `TableBlock` 不再以桌信息覆盖该提示）；`SeatEvents` 增加死亡与切维度按在线暂离（`AWAY`）处理；`TableBlockEntity.rebuildRoom` 在结算/清档后按当前真实在座玩家重建房间，原房主缺席或被替补时按物理椅位顺延房主；`ColorCardsUiLayout`/`ColorCardsScreen` 新增暂停态「手动恢复对局」按钮并补齐中英文键。执行 `./scripts/gradle17 --offline test jar` 全绿（根工程 25/25、`engine` 161/161，发布 JAR 187 个条目无测试或联调类）。尚未启动 Minecraft 做真实双端归位与重启实测（留待 4C.5）。

- 2026-12-18 · **4C.2 通过（4C 进行中 2/6）。** 新增 `ColorCardsNbt`（版本化 `CompoundTag` 编解码，使用稳定 `FormatVersion=1`、`GameId="color_cards"`、卡片 ID 与小写颜色键）与 `TableMatchStorage`（隔离保管活跃对局与损坏/未知版本原始 `CompoundTag`），扩展 `ColorCardsSession` 维护席位-椅位映射、替补玩家名记录与脏标回调；接入 `TableBlockEntity`、`TableBlock`（仅真拆桌经 `onRemove -> clearMatchOnBreak` 清档，区块卸载仅清临时座椅保留存档）、`ChairInteraction` 与 `RoomViews`（存在坏档或未知版本时禁止新开覆盖并提示原因），补齐中英文提示键。执行 `./scripts/gradle17 --offline test jar` 全绿（根工程 24/24，新增 `ColorCardsPersistenceTest` 3 项；`engine` 161/161；发布 JAR 183 个条目，无测试或联调类）。尚未在真实服务端停服重启实测世界读写（留待 4C.5）。

- 2026-12-18 · **4C.1 通过（4C 进行中 1/6）。** 已同步确认全部 5 项 4C 权限与边界规则至 `DISCUSSIONS.md` 与 `GAME_DESIGN.md`，并轮换 `TASKS.md` 为阶段 4C 清单。在纯 Java `engine` 新增版本化持久化快照 `ColorCardsSave`（v1）与 `SnapshotException`（区分 `UNSUPPORTED_VERSION` 与 `CORRUPTED`），扩展 `ColorCardsGame` / `ColorCardsRound` / `RoundSeats` / `CardZones` / `Lightning` / `TurnOrder` / `DecisionClock` / `RoundDecisions` / `DecisionTimeout` / `RoundRandom` 支持：无副作用快照导出（不推进随机流）、全员离线暂停态恢复（冻结已耗时间与 122 张牌唯一校验）、主动让座、离线/空席接替、在线暂离拒接、同局防跨席窥牌（跨重启保留）与旧操作者令牌立即失效。执行 `./scripts/gradle17 --offline test` 全部通过（根工程 21/21、`engine` 161/161，新增 `PersistenceAndSeatControlTest` 4 项，含 10,000 局随机回归全过）。尚未接入 MC NBT 读写、自动归位与界面，未启动 Minecraft。

## 阶段 4B 记录

- 2026-12-18 · **首次用户手动双人试玩反馈与旁观退出 Bug 修复。** 用户在本地独立服（`127.0.0.1:25566`）+ 双简体中文客户端（`TableA`/`TableB`）完成首次试玩，反馈两项问题：
  1. 对局中潜行下座后再点椅子提示座位不可用回不去（按设计属于阶段 4C 的对局中自动归位与暂停恢复，将在 4C 实现）；
  2. 下座后右键桌面进入旁观模式，按 Esc 后左上角仍残留收起提示且无法退出旁观（确认为 4B 交互缺陷）。
  - **修复内容**：新增 `StopWatchingRequest`（`RoomNetwork` 升级至 v6）、`RoomViews.stopWatching` 与 `ColorCardsSync.clearPending`；在 `ColorCardsScreen` 旁观界面新增底部「退出旁观」按钮，旁观者按 Esc、点按钮或未入座关闭结算时立即清理本地缓存并通知服务端解除 `WATCHING`；`RoomPanelScreen` 未入座按 Esc 同步解除订阅；左上角收起状态条限定仅对在座参与者（`personal().isPresent()`）绘制；补齐 `zh_cn.json`/`en_us.json` 文本。
  - **验证结果**：`./scripts/gradle17 --offline test` 全部通过（根工程 21/21、`engine` 157/157）；隔离双端实机验证（`.local/check_spec_exit/`，50 秒，三进程退出码均为 0）确认对局中 `TableB` 潜行下座后原地（`< 5` 格）右键旁观、按 Esc 与点击「退出旁观」均立即关窗、清空客户端缓存与服务端 `WATCHING` 订阅且无左上角提示，在座的 `TableA` 收起与重开不受影响。

- 2026-12-17 · **4B.6 通过，阶段 4B 全部完成并通过自动综合验收（6/6）。** Mac、Java 17、Forge 47.4.28，隔离目录 `.local/check4b6/`（独立服 `127.0.0.1:25566` + 隔离客户端 A/B）。首轮 B 遇本机 Forge 登录握手超时，改为等 A 进服后错峰启动 B，两阶段复测一次性通过（耗时 1 分 41 秒，全部进程退出码为 0）：
  - **Phase 1（单张换肤对比）**：A 在对局中程序生成单张 72×104 px 测试 PNG（覆盖 `none/wild.png`）并在线重载资源包，确认对局不重建、仅 1 种牌面命中 PNG、其余 59 种正面与牌背回退程序绘制，B 全默认；校验 A/B 同尺寸手牌点击与选中区完全一致；A 通过真实 UI 点击打出该换肤牌并选红后，两端桌面顶牌、颜色与剩余张数完全一致，目视核对 `.local/check4b6/tmp48tmi4q9/screenshots/` 下 `skin_a.png`、`skin_a_played.png`、`skin_b.png`；
  - **Phase 2（移除资源包重载原存档）**：删除 A 测试资源包并保持同一原存档世界重启，确认原桌 UUID（`f38fefa2-815a-4ea2-b9e7-e94c6e51bea6`）与 3 把椅子完好、全部 122 张牌自动恢复默认程序绘制，原桌正常入座与打开房间面板，无需迁移数据；
  - **干净构建**：执行 `./scripts/gradle17 --offline clean test jar` 通过（根工程 20/20、`engine` 157/157），发布 JAR `247,760` 字节 / 171 个条目，不含任何 PNG、测试或联调类。尚未进行用户手动双人试玩。

- 2026-12-17 · 4B.5 通过（4B 进行中 5/6）。Mac、Java 17、Forge 47.4.28，隔离独立服（`127.0.0.1:25566`，`.local/check4b5/server`）与 `TableA`/`TableB` 两个简体中文开发客户端。首轮因测试脚本在方块与传送同步前点击且 B 距北椅超 5 格未入座，修正脚本坐标与就绪等待后复测一次性通过（耗时 1 分 04 秒，三进程退出码均为 0，未修改模组逻辑）：
  - 通过真实 UI 点击完成双人入座、准备、房主开局自动切入 `ColorCardsScreen`、116 步实战对战（TableA 64 步、TableB 52 步，含主动摸牌与点选出牌）、结算、双方关闭结算回房间、原桌再准备开第二局；
  - 实际 `ColorCardsUpdate` 字节核对：`bytesA=165`、`bytesB=197`（先手含决策）、旁观者 `bytesSpec=134`（`personal` 为空、无私牌字节），双客户端交叉核对手牌 7/7 零重叠、无牌序泄露；
  - 核验对局中禁换座、非行动方抢回合、出牌后重放同一旧 Token 及第一局旧 Token 发往第二局均被服务端拒绝；
  - 抓取真实对局中文截图 `.local/check4b5/tmpmk2t6147/screenshots/match_screen.png`，目视确认顶栏三区信息、四色与万能四象限卡面、高亮/变暗候选及按钮清晰；
  - 常规离线构建 `./scripts/gradle17 --offline test jar` 通过（根工程 20/20、`engine` 157/157），发布 JAR 共 171 个条目且不含 `Check4B5`、测试或联调类。尚未做人工双人试玩与单张资源包换肤实测（留待 4B.6）。

- 2026-12-17 · 4B.4 通过（4B 进行中 4/6）。新增 `ColorCardsUiLayout`（覆盖正常出牌、摸后选择、双人奖励、万能选色、普通惩罚、闪电响应与独立结算关闭按钮布局）与 `ColorCardsScreen`（桌面顶牌/牌堆/方向/闪电/惩罚/黄红倒计时/报单提示、底部排序手牌栏与滚轮滚动、逐张点选预览、右键临时环顾、Esc 逐层清空选牌再收起、背包/聊天优先让位及独立结算面板），接入 `RoomClientEvents` 统一调度及收起状态提示条，并在 `zh_cn.json`/`en_us.json` 补全 44 个中英文语言键。执行 `./scripts/gradle17 --offline test jar`，根工程 20/20（新增 `ColorCardsUiLayoutTest` 2 项）、`engine` 157/157 全部通过，发布 JAR 共 171 个条目且无测试或联调类。尚未在真实 MC 双端窗口与独立服联机验证。

- 2026-12-17 · 4B.3 通过（4B 进行中 3/6）。新增 `CardHandLayout`（36×52 单牌布局、颜色排序、自适应重叠至最小步进 18 并支持横向滚动、自右向左点击命中）、`HandSelection`（逐张点选与 `PlaySelection` 预览、失效组合保留提示与窗口变动自动清理）、`CardTextures`（`textures/gui/color_cards/cards/<color>/<face>.png` 与 `card_back.png` 按牌缓存）、`CardFaceRenderer`（覆盖图与程序绘制按牌回退，独立叠加禁用/悬停/选中序号）及 `ClientResourceRegistration`（资源重载刷新缓存），并补录 `ASSETS.md`。执行 `./scripts/gradle17 --offline test jar`，根工程 18/18（新增 `CardHandLayoutTest` 4 项）、`engine` 157/157 全部通过，发布 JAR 共 164 个条目且无测试或联调类。尚未进入 MC 窗口验证画面与资源包换肤。

- 2026-12-17 · 4B.2 通过（4B 进行中 2/6）。新增四色牌网络协议 `ColorCardsSnapshot`/`ColorCardsUpdate`/`ColorCardsActionRequest`、服务端同步与权威校验 `ColorCardsSync`、客户端缓存 `ClientColorCards` 及独立频道 `ColorCardsNetwork`（`pekora_game_plat:color_cards` v1），接线至 `GamePlat`、`RoomViews`、`RoomClientEvents` 与 `ColorCardsSession` 报单序号。执行 `./scripts/gradle17 --offline test jar`，根工程 14/14（新增 `ColorCardsNetworkTest` 4 项，验证全包编解码、玩家 A/B 与旁观者字节级隐私隔离、客户端缓存与结算独立关闭及秒级倒计时节流）、`engine` 157/157 全部通过，发布 JAR 共 154 个条目且无测试或联调类。尚未在真实 MC 客户端/独立服验证界面与抓包。

- 2026-12-17 · 4B.1 通过（4B 进行中 1/6）。新增 `ColorCardsSession` 封装单桌四色牌服务端对局与玩家名快照，接入 `TableBlockEntity`、`TableBlock`（服务端 `BlockEntityTicker` 驱动超时）、`RoomViews`（房主开局正式启动对局并收起准备面板，对局中拦截准备/开局请求，终局自动复位准备支持原桌重开）、`ChairInteraction`（开局后禁换座与禁新入座）及 `SeatEntity`/`SeatEvents`（区分在线离座 `AWAY` 与退出下线 `OFFLINE`，拆桌清空会话不结算）。执行 `./scripts/gradle17 --offline test jar`，根工程 10/10（新增 `ColorCardsSessionTest` 2 项）、`engine` 157/157 全部通过，发布 JAR 共 142 个条目且不含测试或临时联调类。尚未接入四色牌网络同步与界面，未启动 Minecraft 验证。

## 阶段 4A 记录

- 2026-12-17 · **4A.3.3 通过，阶段 4A 综合验收全部完成（3/3）。** 新增 `RandomMatchAcceptanceTest` 3 项测试，执行 `./scripts/gradle17 --offline :engine:test --rerun-tasks --info` 全量重跑，**157/157 全部通过**（四色牌 135 项，0 失败 0 跳过，耗时 20 秒，0 异常，无需跳过或修复失败局）。
  - 10,000 局随机对局统计（总耗时 11,279 ms，每步经 `RoundGuard` 核验 122 张牌归属唯一、决策可推进性、视图隔离与终局冻结，覆盖不连续椅位）：
    - **2 人局**：完成 3,334 局，种子 `200000..203333`，分胜负 3,334、平局 0，平均 96.2 步（最大 620 步），组合出牌 11,154 次，超时 13,939 次，非法请求拦截 4,196,367 次；
    - **3 人局**：完成 3,333 局，种子 `300000..303332`，分胜负 3,333、平局 0，平均 87.9 步（最大 597 步），组合出牌 10,508 次，超时 12,914 次，非法请求拦截 3,835,242 次；
    - **4 人局**：完成 3,333 局，种子 `400000..403332`，分胜负 3,333、平局 0，平均 93.0 步（最大 484 步），组合出牌 11,425 次，超时 13,800 次，非法请求拦截 4,061,880 次；
  - 另有 2/3/4 人各 100 局（共 300 局）同种子双胞胎对照验证「穿插非法请求后逐步骤操作轨迹、步数、状态及终局结算与无非法请求对照组完全一致」，以及单局复现入口确定性验证通过。失败诊断落盘目录为 `engine/build/test-results/colorcards-failures/`（不入库）。未改动生产代码，未启动 Minecraft；联机同步、界面与换肤留待 4B。

- 2026-12-17 · 4A.3.2 极端场景与循环保护通过（4A.3 进行中 2/3）。新增测试守卫 `RoundGuard`（单局步数上限、可控纳秒墙钟超时保护、超限按异常报错不自动判平，每步校验 122 张牌归属唯一、决策可推进性与视图一致）及 `ExtremeScenarioTest` 5 项测试，覆盖多轮摸空回收与余牌不足免除、+12 封顶长反制链、+8 闪电与 +12 普通惩罚同回合交叠（闪电罚牌即时反制与双护盾抵消）、摸空状态自动跳过卡死席位后闪电命中回收打破僵局、僵局边界与空牌堆反复超时疑似循环拦截。执行 `./scripts/gradle17 --offline :engine:test --rerun-tasks --info` 全部通过 154/154（其中四色牌 132 项，0 失败 0 跳过）。未改动生产代码，未启动 Minecraft；4A.3.3 的 10,000 局随机对局尚未执行。

- 2026-12-17 · 4A.3.1 固定牌序回归通过（4A.3 进行中 1/3）。新增 `FixedDeckRegressionTest` 7 项公开入口回归，经 `ColorCardsGame` 固定牌序验证文档双人收尾与四人反制示例至终局结算、公开 API 全类型非法操作拒绝且视图与随机流不变、报单重触发与维持 1 张不重复、场上已有闪电拦截仅剩闪电及清空/护盾/摸四收尾、无色首翻洗回与四类彩色功能首翻、30/15/10/2 秒决策超时与多数色自动选色。执行 `./scripts/gradle17 --offline :engine:test --rerun-tasks --info` 全部通过 149/149（其中四色牌 127 项，0 失败 0 跳过）。未改动生产代码，未启动 Minecraft；4A.3.2 极端场景与 4A.3.3 的 10,000 局随机对局尚未执行。

- 2026-12-17 · 推送前执行 `./scripts/gradle17 --offline :engine:test --rerun-tasks`，重新编译并运行全部 142 项引擎测试，其中四色牌 120 项。全部通过，未跳过。此次未启动 Minecraft，未执行 4A.3 专项验收。

- 2026-12-17 · 4A.2.19 已完成，4A.2 合计 19/19。`./scripts/gradle17 --offline :engine:test` 通过 142/142。通过 ColorCardsGame 公开入口验证双人短局、只读旁观、本人手牌及合法动作、离座和暂停、终局隐藏手牌、同牌序新局拒绝旧请求。平局结果用构造的席位统计验证。未启动 MC，未验证网络发包，10,000 局随机测试留待 4A.3。

- 2026-12-17 · 4A.2.18 已完成。模拟时钟验证断线 5 秒上限、归位截止时间、在线暂离、全员暂停及自动和手动恢复。`./scripts/gradle17 --offline :engine:test` 通过 137/137。未连接 MC。

- 2026-12-17 · 4A.2.17 已完成。`./scripts/gradle17 --offline :engine:test` 复测通过 132/132。新增 11 项测试，使用模拟时钟验证 30、15、10、2 秒时限及到期动作，覆盖截止边界、迟到与重复请求、两次独立反制、自动选色、无牌可摸和终局停计时。仅验证纯 Java 引擎，未启动 MC。

- 2026-12-17 · 4A.2.16 已完成。`./scripts/gradle17 --offline :engine:test` 通过 121/121。新增 6 项测试，其中两组完整牌序验证摸空后禁摸、可出则继续、无牌可出自动跳过及弃牌恢复可摸。标准牌组含随时可出的万能牌，整轮无操作用模拟席位条件验证 2～4 人判平、跳过不计、决策打断累计和闪电响应优先。超时仅模拟结束回合，实际计时待 4A.2.17。未启动 MC。

- 2026-12-17 · 4A.2.15 已完成。`./scripts/gradle17 --offline :engine:test` 通过 115/115。新增 7 项测试覆盖闪电罚摸后立即反制、两盾分别抵消、最后一张护盾中止 +8、跳过时命中与未中、反转后回传、双人奖励不重判。仅验证纯 Java 引擎，未启动 MC。

- 2026-12-17 · 4A.2.14 已完成。`./scripts/gradle17 --offline :engine:test` 通过 108/108。新增 5 项测试覆盖独立判定、护盾与罚摸后正常行动、禁止第二道闪电、回传使用者、连续未中封顶 +8、消失后重新放置与空牌堆回收时机。仅验证纯 Java 引擎，组合场景待 4A.2.15。

- 2026-12-17 · 4A.2.13 已完成。`./scripts/gradle17 --offline :engine:test` 通过 103/103。新增 8 项测试覆盖四人反制示例、+12 封顶防御、非法响应与最后一张防御收尾、四种彩色功能首翻及双人反转例外。仅验证纯 Java 引擎，未启动 MC。

- 2026-12-17 · 4A.2.12 已完成。`./scripts/gradle17 --offline :engine:test` 通过 95/95。新增 5 项测试覆盖跨色叠加、摸四重选色、+10 拒绝 +4 但允许 +2、封顶禁止再叠加、主动接受、+12 分段摸 5+7、余牌不足免除及最后一张叠加获胜。仅验证纯 Java 引擎，其他反制和功能首翻待 4A.2.13。

- 2026-12-17 · 4A.2.11 已完成。`./scripts/gradle17 --offline :engine:test` 复测通过 90/90。新增 7 项测试覆盖四色选择与权限、奖励出牌选色、主动护盾自由接色并保留闪电判定色、清空保留功能牌与顶牌、报单及直接获胜。摸四已可选色，累计惩罚待 4A.2.12。仅验证纯 Java 引擎，未启动 MC。

- 2026-12-17 · 4A.2.10 已完成。`./scripts/gradle17 --offline :engine:test` 复测通过 83/83。新增 8 项测试覆盖不连续椅位、持续反转、逆向跳过与摸牌、跳过仍进入回合起点、双人同回合奖励、拒绝摸牌和连出、放弃及收尾获胜。仅验证纯 Java 引擎，功能首翻和闪电联动待后续任务。

- 2026-12-17 · 4A.3 正式验收增加 10,000 局可复现随机对局，覆盖 2～4 人，与固定局面和极端场景一同验收。已更新开发计划，尚未执行。

- 2026-12-17 · 4A.2.9 已完成。`./scripts/gradle17 --offline :engine:test` 通过 75/75。新增 5 项测试覆盖有牌也可摸、仅新牌单出、拒绝重复摸牌与旧决策、保留、不可出自动结束及特殊牌转待处理。固定牌序双人数字牌短局从发牌、摸牌、连出、报单到获胜，终局核对 122 张牌归属。仅验证纯 Java 引擎，未启动 MC。

- 2026-12-17 · 4A.2.8 已完成。`./scripts/gradle17 --offline :engine:test` 通过 70/70。新增 5 项测试覆盖按序出牌与末牌定色、非法请求不改变局面、单张及组合报单、直接归零、9 种牌型单张收尾和终局冻结。非收尾特殊效果仍待后续任务实现。仅验证纯 Java 引擎，未启动 MC。

- 2026-12-17 · 4A.2.7 已完成。`./scripts/gradle17 --offline :engine:test` 通过 65/65。新增 5 项测试覆盖 2～4 席各 7 张、固定种子复现、数字首牌开启决策、四种无色牌洗回重翻、彩色功能首牌待处理和重复首翻拦截。仅验证纯 Java 引擎，未启动 MC。

- 2026-12-17 · 4A.2.6 已完成。`./scripts/gradle17 --offline :engine:test` 复测通过 60/60。新增 8 项测试覆盖换座后的顺时针顺序、跳过空位、身份与手牌归属、旧对局和重复决策。对照同种子局面确认拒绝非法组合后窗口、手牌、顶牌、剩余牌序与后续洗牌及闪电结果不变。仅验证纯 Java 引擎，未接入 MC 网络。

- 2026-12-17 · 4A.2.5 已完成。`./scripts/gradle17 --offline :engine:test` 通过 52/52。新增 8 项测试覆盖同点 2～4 张、同色升降顺子 3～5 张、首牌匹配与末牌、候选补全、取消中间牌、重复及非本人手牌、混搭与禁止 9 接 0。仅验证纯 Java 引擎，选牌界面待 4B 验收。

- 2026-12-17 · 4A.2.4 已完成。`./scripts/gradle17 --offline :engine:test` 通过 44/44。新增 8 项测试，覆盖同色、同点、同功能、万能选色、主动与防御护盾、自由接色时禁止第二道闪电，以及闪电判定色的保留与更新。仅验证纯 Java 规则，未启动 MC。

- 2026-12-17 · 4A.2.3 已完成。`./scripts/gradle17 --offline :engine:test` 通过 36/36。新增 5 项测试，覆盖先摸 5 张再回收补 7 张、余牌不足、顶牌与结算中牌保护、闪电归属及非法移牌。连续 20 轮回收后每轮均核对 122 张牌归属唯一。仅验证纯 Java 引擎，未启动 MC。

- 2026-12-17 · 4A.2.2 已完成。`./scripts/gradle17 --offline :engine:test` 通过 31/31，新增 5 项测试覆盖固定种子、指定牌序、逻辑席位先手、独立闪电颜色及异常输入。仅验证纯 Java 引擎，未启动 MC。

- 2026-12-17 · 4A.2.1 已完成。`./scripts/gradle17 --offline :engine:test` 通过 26/26，新增 4 项测试覆盖 122 张牌逐面数量、副本 ID 唯一与稳定、非法牌面与副本号、标准牌组不可修改。仅验证纯 Java 引擎，未启动 MC。

- 2026-12-17 · 已对照现有引擎和默认规则拆分 4A.2 执行清单。本次只调整计划，无代码改动，未运行 Gradle 测试。

- 2026-12-17 · 4A.1 规则和示例牌局已确认，附 [选牌、等待、反制三张示意图](docs/games/color_cards.md#操作与界面)。示意图为静态设计，游戏内 UI 和规则尚未实现。本次核对文档、图像和规则清单，未运行游戏或 Gradle 测试。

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

## 兼容性记录

[兼容性指南](COMPATIBILITY.md)记录开发约定与冲突处理。C5 已完成[环境调查](docs/compatibility/sword_and_kingdom.md)。C4 继续分环境验证。

开发用的 Forge 版本不等于玩家必须安装的版本。希望尽量覆盖 47.2.x～47.4.x，**目前没有经过实测的最低支持版本**。少数版本通过也不能代表整个区间都通过。

| 测试环境 | 当前结果 |
| --- | --- |
| Mac · Forge 47.4.28 | 开发环境完成阶段 1～6 验收，含单人、独立服双端及三端验证。该版本的干净 JAR 安装对照暂缓 |
| Mac · 干净 Forge 47.4.20 | [第二组](#第二组--干净-forge-47420)用正式候选 JAR 实测。Java 17 双端入服通过，Oracle Java 21 专服完成双人整局、三人接替与断线恢复。快速直连偶发超时 |
| 其他干净 Forge 版本 | 47.2.x 和 47.3.x 抽样暂缓，未确认兼容下限 |
| Windows · Forge 47.4.28 开发配置 | 样稿和整局两次试玩均获玩家确认。未单独核对设备、版本回显或声音分项，发布 JAR 另验 |
| Windows · 《剑与王国》 | Forge 47.4.20、Microsoft OpenJDK 17.0.15，完整组合保存退出失败。仅排除 SeedGen 的副本通过[双机首局和重开](docs/compatibility/stage7.md#双机联合试玩)，过渡调优版待实测 |
| 面板服 · 《剑与王国》1.22.1 | Forge 47.4.20、面板配置 GraalVM Java 21、调查时 281 个顶层 JAR，已收到玩家反馈，最新候选和正式验收待核对 |

## 更新记录

- 2026-12-25　主线合并前复核 `8d7d4d2..2d10668` 和文档变更。运行 `./scripts/gradle17 --offline :test :engine:test --rerun-tasks --continue`，根工程 487、引擎 237 项全部通过，含 10,000 局随机模拟。核对过渡调优版 JAR，资源检查 7 项、候选交付 14 项、回环配对 5 项和临时目录同步测试通过。未重新启动游戏或部署，阶段 7 人工验收计数不变。

- 2026-12-25　[过渡时间调优](#过渡时间调优)已提交并推送 `2d10668`。按朋友自用范围精简[阶段 7](DEVELOPMENT_PLAN.md#朋友自用验收)，补充[斗地主开工准备](DEVELOPMENT_PLAN.md#斗地主开工准备)。本轮只调整文档，没有新增游戏验收。

- 2026-12-23　[阶段 7](#阶段-7-记录)完成实际环境调查，按组拆分 30 项，尚未开始执行。
- 2026-12-23　[阶段 6](#阶段-6-归档)完成 32/32 项，Windows 两次试玩通过。

- 2026-12-17　完成 4B.1～4B.6，阶段 4B 两人联机对战、发包隐私隔离与最小资源包换肤自动综合验收全部通过（干净构建 177/177 全绿，待首次手动试玩）。
- 2026-12-17　完成 4A.3.1～4A.3.3，阶段 4A 纯 Java 规则综合验收全部通过（157/157，含 2～4 人 10,000 局可复现随机对局零异常）。
- 2026-12-16　完成 3.4.3，阶段 3 自动综合验收通过。
- 2026-12-16　完成 3.4.2 双人联机检查，两轮通过。
- 2026-12-16　完成 3.4.1 双客户端同时在线检查，按用户要求暂停。首轮直接成功，末轮两端各重连一次成功；详见 [阶段 3 验证记录](#阶段-3-验证记录)。

- 2026-12-16　完成 3.3.5。房间协议 5 接入房主开局请求，客户端与服务端需一起更新。阶段 3 仅校验，不发牌。

- 2026-12-16　完成 3.3.4。房间协议 4 加入准备请求和本人操作序号，准备与取消由服务端确认。客户端与服务端需一起更新。

- 2026-12-16　按试玩反馈修订 3-F 和 3.3.3。入座、换座不自动打开面板；沿用原版桌椅交互，服务端校验后通过房间协议 3 区分保持、打开和收起。尚未接入准备、取消准备和开局按钮。

- 2026-12-16　确认 3-M，纳入 3.3.3 验收。确认 3-N 沿用现有布局与自动缩放，暂不增加配置项。

- 2026-12-16　完成 3.3.2 房间面板显示，更新美术资源替换入口。

- 2026-12-16　新增[美术资源指南](ASSETS.md)，整理桌椅模型、房间面板参考图和后续替换要求。未执行游戏内换肤测试。
- 2026-12-16　完成 3.3.1 单向房间状态同步与接收者权限提示。

- 2026-12-16　确认 C1、C2、C3、C6，新增兼容性指南。C4、C5 延后，当前开发顺序不变。

- 2026-12-16　确认 3-J 至 3-L，新增并完成独立椅子与跨桌换座，阶段 3 共 17 项。

- 2026-12-16　新增并完成 3.2.4，阶段 3 共 15 项。

- 2026-12-16　完成 3.2.3，座位异常清理通过自动验证，待首次入座试玩。

- 2026-12-16　完成 3.2.2 配套椅子的右键入座和潜行起身。

- 2026-12-16　完成 3.2.1 临时座位实体与客户端渲染注册。

- 2026-12-16　完成 3.1.3，阶段 3.1 的三项引擎任务通过验收。

- 2026-12-16　完成 3.1.2 房间席位与临时房主机制。

- 2026-12-16　完成 3.1.1 内置游戏注册与人数校验。

- 2026-12-16　确认 3-E 右侧半透明面板，阶段 3 已拆分为 14 项，尚未开始编码。阶段 2 的验收记录见上文。

- 2026-12-16　确认 3-F 至 3-H 的入座操作、准备反馈与开局过渡。3-E 面板布局待确认。

- 2026-12-16　确认阶段 3 临时房主、手动开局、准备和旁观规则。尚未开始阶段 3 编码。

- 2026-12-16　完成 2.4.2，阶段 2 验收通过。

- 2026-12-16　完成 2.4.1 拆除与清理。

- 2026-12-16　完成 2.3.2 右键桌面反馈。

- 2026-12-16　建立阶段 2 看板，分离试玩与自动化环境，完成 2.1.1 至 2.3.1。后续依次为桌面反馈、拆除清理和综合验收。
- 2026-12-15　完成项目文档、Git 初始化、最小模组、引擎测试和独立服验证。
- 2026-12-15　阶段 1 验收：开发客户端进入单人世界，开发服务端可用控制台 `stop` 停服，文档同步到实际状态，完成 Git 首次提交。
- 2026-12-15　推送到 GitHub 公开仓库，新增 MChjong 可借鉴代码索引，整理文档分工。
