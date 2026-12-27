# 四色牌游玩反馈优化记录

[八阶段计划](../plans/game-feel.md) · [返回四色牌](../README.md) · [实际操作](../play.md#试玩桌椅)

## GF1 移除主动旁观

2026-12-27 · `feature/game-feel` 基于 `91ee17e`。GF1.1～7 自动验证通过。局外人仅看到附近公开桌面，开局前查房、本人归位和在座管理保留。局外管理独立授权，见[协议与动作同步](../implementation.md#四色牌协议与动作同步)。四色牌协议 v21，两端须同时更新。房间 v8、斗地主 v5 和存档版本不变。

### 入口、权限和隐私

- GF1.1　`WatchTargetTest`、`DoudizhuRoomTest` 和 `ClientRoomTest` 验证只读查房、开局关闭、普通右键和双手空着潜行右键的分流。原有房间、座椅、世界输入和收起测试一并回归，覆盖空桌、重复交互、缺椅、暂停与归位。原版旁观模式仍无管理权限。
- GF1.2～3　`ColorCardsAccessTest`、`OutsideManagementTest`、`RecipientPrivacyTest`、`ColorCardsTimerSyncTest` 验证让座、抢席、旧确认、队友上线、非同队、OP、托管、女仆、电脑、挂载失败与失席。权限变化后重新交互。授权只在本次面板有效，不能跨桌、跨局或沿用旧版本。私牌只交给实际坐到目标椅的现操作者。
- GF1.4～6　`ColorCardsProtocolTest` 拒绝 v1～20、v22 和缺失通道。`CardDelivery` 解码检查、公开桌面和转盘测试覆盖无个人包、个人回执不能开管理、离席清理及结果隔离。`OutsideManagementTest` 代替旧旁观结果测试。`OutsideMenuTest` 和 `MatchSoundsTest` 覆盖重复点击、旧回执、关闭、报单和结算听众。开发时发现旧房间测试仍依赖已移除的旁观开关，已改为两款游戏只读查房断言。
- 复查修复了空席标签按可接替列表重新编号的问题。现在菜单与确认框沿用整桌原座次，服务端仍按逻辑席位校验。单测覆盖非连续席号及仅第三席可接替。客户端对已关闭授权、不同维度和过期操作回执分别过滤。

### GF1.7 本机独立服

使用[三端自动化](../../../common/development.md#本机三人联机测试)，只监听 `127.0.0.1:25566`，简体中文，独立的 `run/trio/<角色>/automation-<用例>`。各轮分开运行，结束后客户端正常退出，控制台 `stop` 保存停服。启动参数和日志位置见[转盘三端与重启测试](../../../common/development.md#转盘三端与重启测试)。

| 用例 | 检查与结果 |
| --- | --- |
| `gf1w01`，`-PtrioWheel`，A、C、B | C 查房并看到 B 准备、取消和再次准备。五局均在实际解码入口记录 `personal-channel packets=0`，C 仍收到桌面、停针与分批摸牌动作。原桌重开后无权不弹窗，B 让座，C 取消、离开范围、重发失效确认、重新申请、接替、离座归位，再以参赛者身份清空。服务端 `[GF1] PASS`、`[W-19] PASS 5 cases` |
| `gf1d01`，普通三人模式，A、B、C | 斗地主与四色牌同场，地主春天获胜。三端看到两桌和两份榜单。原桌重开，C 断开重连，全员离开后在 `RESTART_READY` 正常停服，重启沿用原用例。`CHECKPOINT` 和 `RESTORED_PAUSED` 同局 `99cbb4d9-85e0-432f-aa7b-6fba794f0a37`，均为 `CALL/17698/0`。`BOTH_RESTORED` 排名未变，三端归位，服务端 `[TRIO] PASS` |
| `gf1w02Ui`，`-PtrioWheel`，A、B、C | 编号修复后复跑五局，C 每局个人通道仍为 0。C 在前台等实际菜单绘制后点击接替、取消确认、退出，再次打开并确认接替。服务端两项 PASS。C 的 `screenshots/GF1_CANCEL_0～2.png` 和 `GF1_TAKE_OVER_0～1.png` 记录按钮与确认框。复看菜单仅显示获准空席与取消，未出现清空、手牌或圆环 |

### 组末检查

- `./scripts/gradle17 --offline :test --tests "dev.gameplat.common.game.colorcards.*" --tests "dev.gameplat.common.client.*" --tests "dev.gameplat.common.world.room.*" --tests "dev.gameplat.forge.network.*" --continue` 通过 696 项。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过 1,229 项，根工程 831 项，引擎 398 项，失败、错误与跳过均为 0。
- `python3 -B scripts/assets/test_verify_jar.py` 通过 8 项，`python3 -B scripts/assets/verify_jar.py` 通过。另核对 JAR 内含正式管理面板和协议类，无 `devpair`、`TrioCardProbe`、`SpectatorNotice`、`SpectatorResult` 或 `SettlementExit`。
- 未安装真实 FTB Teams 联调，队伍变化及 OP 清空资格以自动测试覆盖。未改动共享候选或面板服。以上为自动验证与截图复核，玩家最终试玩留在 GF8。

GF1 未改牌组、效果主题、计时或计分。

## GF2.1 三段连续样音

2026-12-27 · 本机试听 v1，玩家已确认三段样音。[制作与文件位置](../assets/feedback.md#gf21-连续样音) · [设计](../decisions.md#f-g-音效整体设计)。三段按同一套混音标准制作，建议保持同一播放音量。只模拟对应座位听到的声音。

| 场景 | 时长 | 试听重点 |
| --- | --- | --- |
| `01-straight` 本人出牌 | 3.38 秒 | 木琴提醒后快速划过手牌，选中五张，收拢甩出。五次落桌相隔 80 毫秒，前四张逐渐加重，第五张拍实 |
| `02-wheel-lightning` 受罚者 | 6.17 秒 | 24 次过格渐慢。2 秒锁定 +8，第一批落点 2.41～2.76 秒。3.5 秒传云，4.5 秒满威力落雷，第二批落点约 4.98～5.33 秒。5.5 秒木琴提示。只突出一次低频重击 |
| `03-paper-crown` 胜者 | 2.18 秒 | 末手仅拍一次。四次折纸后在 1.12 秒扣冠，四簇烟花共用一声纸花，胜利提示自然衰减。未混入报单或其他参与者的通用结束声 |

制作时将第二批纸声的末次重音对齐最后一张，收轻归位声，留出回合提示。回听三个 WAV，并在试听目录运行 `python3 -B check_audio.py` 核对节奏、声级与尾部。LAME 编码的 MP3 经 mpg123 解码后与各自 WAV 帧数一致。两种格式最高采样峰值均低于 −2 dBFS，无削波。样音中的闪电按目标设计试调，当前游戏仍为汽水。本轮未改运行代码和正式音效，未运行游戏或 Gradle。

**试听结论**　玩家确认三段样音均无问题，采用 v1 方案。GF2 先接入手牌操作和混音。连出、转盘、闪电与胜利演出随对应阶段开发。

## GF2 手牌操作与声音基础

2026-12-27 · [GF2.1 试听](#gf21-三段连续样音)由玩家确认。以下为 GF2.2～6 的自动验证与实际客户端截图复核。游戏内整体手感还未由玩家验收。操作和回执均在客户端接入，沿用四色牌 v21、原规则和计时。

### 操作、回执和声音

- **GF2.2**　8 段[本人操作声](../assets/feedback.md#田园音效设计)加入原来的 10 个音源。独立处理本机手势、提醒、本局通知和桌心空间音。覆盖静音不补播、缺音源和空资源事件、仅本席提示、8 格边界、不同维度、同址换桌、两桌优先级、主动作与摸牌纸声分层、提示同刻降低其他新声。试听文件不打包。
- **GF2.3～4**　以 854×480、1366×768、1920×1080、2560×1440 的逻辑布局，遍历 1～4 倍缩放下满足最小 GUI 尺寸的组合。核对双排、密集叠牌、多页、缩放和邻牌命中，另测悬停折返、选中回弹、非法点击、按钮按压、获胜标识、紧迫提示、临时查看、环顾、Esc 和前台遮挡。窗口矩阵为布局与输入测试。
- **GF2.5**　[出牌交接](../implementation.md#四色牌协议与动作同步)只在本席成功回执后提供出牌顺序和最近一次绘制的 GUI 位置。覆盖副本牌、重试、重复或迟到回执、同步刷新、失席、重连、窗口变化、暗牌及末手。GF2 沿用确认后的短淡出，GF3 再接入飞行动画。
- **GF2.6**　反制优先于普通回合音，选色和追加操作不重复开场，常规决策进入最后 5 秒只提醒一次。3 秒自动窗口不加警告。提醒独立于本机手势，公共声音只读公开事件。

### 实机联调

使用专用世界和简体中文客户端，本机回环 `127.0.0.1:25566`。按[三端验证步骤](../../../common/development.md#转盘三端与重启测试)依次运行两组，分别正常退出客户端并在服务端输入 `stop`。

| 用例 | 实测结果 |
| --- | --- |
| `-Ptrio -PtrioTest=gf2w01Feel -PtrioWheel`，C、B、A | 首局 `040b7a3a-494f-425a-ba0e-8cb38d5d22ff`，A 在实际界面悬停、选中、取消、误点、选转盘再双击出牌。等待帧保留 5 张且锁按钮，唯一成功回执后变为 4 张。B、C 只看见 A 的牌背。三端均通过，五个转盘用例和 GF1 管理回归通过，C 五局个人包均为零。 |
| `-Ptrio -PtrioTest=gf2colors01 -PtrioColors`，A、B | A 窗口 3 等待 3,035 毫秒，B 窗口 4 在 1,000 毫秒点击「摸牌」。两端记录的公开剩余时间分别一致，为 29,964 和 29,999 毫秒。结算各计一次，双方重开进入同一新局。 |

首局三端 Forge 声音请求与实际声源启动计数逐项一致。A 悬停 3 次、选牌 2 次，取消、误点、按下、最后 5 秒提醒各 1 次。B 只额外听到自己的整排归位和回合提醒各 1 次。C 没有玩家声。三端均各有落桌和摸牌声 1 次，另有随各端采样节奏播放的转盘敲击。声源启动记录不代替玩家对扬声器或耳机听感的判断。

### 回归与审查

- `./scripts/gradle17 --offline :test --tests "dev.gameplat.common.client.colorcards.*" --tests "dev.gameplat.common.client.Client*" --tests "*CardWorldInputTest"` 最终通过 338 项。初次回归发现重复转盘更新会推进音高轮换，改为先去重再选音高，并复核两批罚摸各响一次。
- `PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --check` 通过 18 项，追加 `--game doudizhu` 通过 4 项。新增音源单声道，峰值 −21.46～−14.76 dBFS。原 10 个四色牌 OGG 与基线逐字节一致。
- `python3 -B scripts/assets/test_verify_jar.py` 通过 8 项，`python3 -B scripts/assets/verify_jar.py` 通过。另核对包内 18 个音源与仓库一致，排除 `devpair`、`TrioCardProbe`、试听 WAV、MP3 和制作脚本。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过 1,247 项，根工程 849 项、引擎 398 项，失败、错误和跳过均为零。
- 已检查本组源码、测试驱动、新资源和文档。多桌混音顺序、空资源包覆盖及不同缩放下的点击以自动测试核对。未做多人真人听感验收或整合包复测。共享候选和面板服保持原样。

## GF3 卡牌运动与发牌

2026-12-27 · `feature/game-feel`，在 GF1～2 的本地工作区继续开发。规则、计时、协议 v21 与存档格式保持不变。范围为 [GF3.1～6](../plans/game-feel.md#gf3-卡牌运动与发牌)，含 F-G.3。玩家听感和手感另验。

### 轨迹、落点和声音

| 编号 | 实现与核对 |
| --- | --- |
| GF3.1 | 本人成功回执与公开批次整组配对，按实际 GUI 位置起飞。前 72 毫秒从托盘起飞，此后接入薄牌模型。镜头出画时向桌子方向释放，不拉镜头。第三人称、无坐标和其他人按实际椅位。回归含同面副本、换手、拒绝、跨页、调整窗口和 45°、70°、110° 投影换算。 |
| GF3.2 | 300 毫秒内完成前缘接触、压平、回弹。接触在第 240 毫秒，牌堆短暂错层，阴影收紧，像素气浪随落点衰减。验证四个方向、满堆、末手、落点余波和中断清理。 |
| GF3.3 | 同点横向展开，顺子拖同色短线。按提交顺序每隔 80 毫秒飞一张，五张总长 620 毫秒，末张一记重拍和四片叶子。清空附带牌只露背。 |
| GF3.4 | 普通摸牌直接入手并结束回合，公开牌背约 250 毫秒飞至座位。本人按颜色插入、邻牌让位并高亮 600 毫秒。修正可选牌跨行时遮挡另一排的问题，等待阶段保留原滑动。 |
| GF3.5 | 按实发数分 400、600、800 毫秒三档。末张到手整排回弹 180 毫秒。头像、报单和手牌使用同一套落点。接替时保留同批立即入手的普通牌占位。回归含跨洗牌、只剩一张、掉帧、早到回执、下一决策和缺包。 |
| GF3.6 | 首发每 50 毫秒一张，最后一张到达再翻首牌，四人约 1.9 秒。回收保留顶牌，下层牌侧抽后分叠理齐。暂停、恢复、进出可见范围、旧局和新局覆盖见 `OpeningDealTest` 和客户端同步测试。 |

### 独立服联调

使用本机回环 25566，`./scripts/gradle17 --offline -Ptrio -PtrioWheel -PtrioTest=<用例> -Ppair=server runServer`。出现 `FIXTURE_READY` 后同参数改为 `-Ppair=c`、`-Ppair=b`、`-Ppair=a`，依次执行 `runClient`。A 为实际点牌人，B 为对手，C 在桌边。仅使用 `run/trio/<角色>/automation-<用例>`，截图和日志留在各自目录。

- `gf3w01Flight` 的场景断言通过，截图发现正视时手牌误向画面下方飞出，和世界中的席位牌重复。按本机 1.20.1 的相机基轴修正投影并统一同帧取时。
- `gf3w02Flight` 加入正面交接和转身对子断言，复看截图已消除重复。三端记录显示转盘 +0 接汽水 +8 的收牌重音偶尔缺失。对连续且手牌一致的下一决策，在过渡末尾按实际收到的时刻完成落点。补测中断和早到边界，并收紧为每批恰好一次。
- `gf3w03Flight` 三端 8 个专项场景、W-19 五局、GF1 管理回归通过，四个进程均正常退出。`GF3_REVERSE5_FLY.png` 中本人按红 7→3 顺序交接，三端各一次甩风、四次轻拍和一次重拍。仅 A 选牌，B 额外收到自己的回合提醒，C 无玩家声、个人快照或操作面板。`GF3_PAIR_AWAY.png` 记录转身出牌，镜头未拉回。`GF3_PENALTY12_FLY.png` 中其他人只见牌背，三端各一次收牌重音。转盘 +0 接汽水 +8 对应一批，跨洗牌的 +8 再 +8 对应两批和一次回收，三端收尾次数均正确。早到的开局轻拨可能先于测试脚本看到第一帧，本轮 B、C 的请求统计各少一次，随后将测试监听提前到客户端注册时。
- `gf3w04Flight` 开局 `7d443cd0-9ede-4ec1-ba85-c8c29508caf9`，监听提前后各端的轻拨请求和实际启动次数一致。A、B 各 14 次，C 为 11 次。轻拨按客户端刻采样，跨过多个轻拍时只响最近的一次。开局重拍每端一次。隔离驱动同步校验声音类别、听众和位置。8 个专项场景、W-19 五局与 GF1 管理回归再次通过。三端各 12 组声音记录，36 组请求和实际启动计数全部一致。共保留 53 张 GF3 截图供复看。

### GF3 回归与复查

- `./scripts/gradle17 --offline :test --tests "dev.gameplat.common.client.colorcards.*" --tests "dev.gameplat.common.client.Client*" --tests "*CardWorldInputTest"` 通过 363 项。随后补充同点横向展开、顺子弧高和满堆收敛的几何回归，已含在全量构建内。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过 1,273 项，根工程 875、引擎 398，失败、错误、跳过均为零。再调整的开局监测只在三端专用源码中。
- `PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --check` 通过 25 项，追加 `--game doudizhu` 通过 4 项。新增 7 个音源长 112.8～411.5 毫秒，峰值 −18.46～−9.85 dBFS。
- `python3 -B scripts/assets/test_verify_jar.py` 通过 8 项，`python3 -B scripts/assets/verify_jar.py` 通过。另核对包内 25 个四色牌 OGG 及 `sounds.json` 与工作区逐字节一致，无 `devpair`、`TrioCardProbe`、WAV、MP3 和制作脚本。仅作本地验证，未分发候选。
- 已复查本组离手、轨迹、收牌、播放队列、音轨、隔离驱动、测试用例、音源与文档，修复项及复测见上。`git diff HEAD --check`、新增文件格式、变更文档链接、计划编号和 Windows 同步输入清单核对通过。客户端与测试服均正常退出，25566 已释放。未修改玩家世界、共享候选、正式服或远端仓库。
- 本组 6/6 自动验证通过。剩余玩家实际听感、手感和整合包复测，见[试玩重点](../play.md#gf3-试玩重点)。下一组为 [GF4 普通功能牌](../plans/game-feel.md#gf4-普通功能牌)。

## GF4 普通功能牌

2026-12-27 · `feature/game-feel`。范围为 [GF4.1～4](../plans/game-feel.md#gf4-普通功能牌) 和 F-G.4 的主动效果，沿用 GF3 出牌与落桌。未改规则、服务端时限、协议 v21、存档格式或公共事件。防御反转与防御跳过维持原表现，汽水改闪电留给 GF6。详见[特效与音源](../assets/feedback.md#田园动画与特效)。

| 子项 | 验证内容 |
| --- | --- |
| GF4.1 | 双弧箭、方向环、叶片和回旋声共用 500 毫秒。双人有追加事件时折回原席，首翻、提前放弃、多人换向、缺椅、同批后续动作、暂停和防御反弹分别检查。 |
| GF4.2 | 实际跳过的 600 毫秒里，进度 40% 落章，同时挂头像标记、响一次木声。光点越过目标席，双人绕回原席。覆盖汽水判定、命中罚摸或旧局防御后再跳过，防御转移不落章。 |
| GF4.3 | 试选仅本人。服务端确认后 400 毫秒公开扩色。覆盖换色、保留原色、万能摸四、超时、末手免选与四种图案。 |
| GF4.4 | 清空按附带张数分档，检查 0～5、更多张和满手同色数字牌，暗牌不带点数，减牌数含清空牌，保留其他功能牌。风带和风声在触桌时收束，随后可接报单或胜利。 |

### GF4 隔离三端联调

按[本机三人联调](../../../common/development.md#转盘三端与重启测试)使用 `./scripts/gradle17 --offline -Ptrio -PtrioWheel -PtrioTest=<新编号>Effects -Ppair=<角色> runServer`，客户端改用 `runClient`。按 server、c、b、a 启动，独立世界位于 `run/trio/<角色>/automation-<用例名>`，仅连接 `127.0.0.1:25566`。A 操作、B 对手、C 桌边路人，三端简体中文。按真实播放请求、实际启动声源和各端截图交叉核对。

- `gf4w01Effects` 反转、跳过通过。变色时 A 按出牌键后立刻悬停首个花瓣，触发 95 毫秒操作声保护，实响一次，驱动预期两次。驱动改为模拟 180 毫秒移入，保留原音效规则。截图还暴露木章、箭头正反面明暗条纹，已改为剔除背面，并上移禁止标记避开木柄。该轮中止，已关闭隔离服和客户端。
- `gf4w02Effects` 14 个场景全部通过，测试进程正常退出。复看截图，双面条纹消失，木柄仍偏暗。光点从目标视角遮住禁止标记，大龙卷穿过减牌提示。调整木柄和箭头的面朝向，让光点从标记上方掠过，减牌提示按风卷档位抬高并固定到收尾。文字、飞牌、风带和声音统一用附带数分档。
- `gf4w03Effects` 牌桌 `94939c1a-53d6-478f-9767-ce3b49b88879`，14 个场景通过。A、B、C 分别保存 55、41、41 张截图。抽查 `GF4_REVERSE_FLIP.png`、B 端 `GF4_SKIP_STAMP.png`、A 端 `GF4_CLEAR_5_SWIRL.png` 和 C 端 `GF4_CLEAR_WIN_WIN.png`，确认翻面和木柄不再出现条纹，光点越过禁止符号，黄色清空的「-6 张」显示在旋风上方，六张附带牌清空后接原胜利演出。任务中断时客户端已自动退出，恢复后核实工作目录并用 `stop` 正常保存、关闭隔离服，四个进程均以 0 退出，25566 已释放。
- 三端 42 组声音请求和实际启动计数一致。A 试黄再点蓝有两次 `petal`，B、C 均无试选声。A 悬停蓝色等待真实超时，三端最后都确认绿色。摸四选黄后只有 B 收到反制声。0 张附带用甩风加重拍，1～6 张各一次旋风和重拍，末手万能牌免选，清空获胜由 A 听胜利、B 听结束，C 只听桌面声。C 全部 14 局个人通道消息为 0。
- 三端联调为两人在座、一名路人。缺椅和三、四人换向、起始牌、汽水优先结算、防御转移、断线和中断由规则及客户端回归覆盖，未做这几项的多人实机复测。

### GF4 回归与复查

- `./scripts/gradle17 --offline :test --tests "dev.gameplat.common.client.colorcards.*" --tests "dev.gameplat.common.client.Client*" --tests "*CardWorldInputTest"` 通过 380 项。随后合并声音与飞牌的分档判断，纳入最终三端和干净构建。
- `PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --check` 核对四色牌 29 项，追加 `--game doudizhu` 核对 4 项。新增音源时长 287.6～571.6 毫秒，峰值 −16.86～−10.32 dBFS。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过 1,289 项，根工程 891、引擎 398，无失败、错误或跳过。仅有现有的 Gradle 和 Java 弃用提示。
- `python3 -B scripts/assets/test_verify_jar.py` 通过 8 项，`python3 -B scripts/assets/verify_jar.py` 检查通过。包内 29 份四色牌 OGG 与 `sounds.json` 和源码一致，未夹带三端驱动、探针、试听文件或脚本。本地 JAR SHA-256 为 `38da5d22e1525c1bb20675ec20db4fcd8204c1bf06af8ef0e21dadd680e13d2d`。
- 以 GF3 本地快照为基线复查本组的显示时序、渲染、手牌隐私、音效、隔离驱动、测试和文档。检查 `git diff HEAD --check`、新文件格式、文档链接、计划编号与 Windows 同步清单。本组 4/4 自动验证通过，未提交、推送或分发，未操作玩家世界与正式服。
- 玩家[试玩重点](../play.md#gf4-试玩重点)留待后续，实际手感、听感与整合包表现未作人工验收。下一组 [GF5 惩罚与反制](../plans/game-feel.md#gf5-惩罚与反制)。

## GF5 惩罚与反制

2026-12-27 · `feature/game-feel`。本组覆盖 [GF5.1～6](../plans/game-feel.md#gf5-惩罚与反制) 与 F-G.4 的普通惩罚音。只使用公开动作，沿用现有规则、响应时限、四色牌协议 v21 与存档。详见[显示时序](../implementation.md)和[绘制与声音](../assets/feedback.md#田园动画与特效)。

| 子项 | 自动验证 |
| --- | --- |
| GF5.1 | 摸二落桌后捆牌，摸四选色完成后传递。移除真实摸牌堆的预告牌背，未接受前不扣牌。头像按实椅对应的逻辑席位标注。 |
| GF5.2 | 摸四等选色时保留旧边色。叠加撞击到 30% 时更新边色与数字，+8 起绷紧，+12 独立扣上 MAX。验证跨色摸二、+10 禁加四、+12 禁加仍能反制。 |
| GF5.3 | 防御反转在 500 毫秒内压拍换向，再用 400 毫秒弹回，无双人追加。首次反弹至少八张用 C，后续退回常规。核对同批多动作、跨批、跳帧、暂停、换局与旧护盾挡牌。 |
| GF5.4 | 600 毫秒跳板只传一席，不落章。`RingPenaltyTest` 复现规则中的四人链，逻辑席与椅号错开。A 红 +2 给 B，B 选绿叠到 +6 给 C，C 弹回 B，B 转交 A，A 跨色叠到蓝 +8 给 D，D 接受。 |
| GF5.5 | 接受片段到 18% 时断带，先散去角标再按实发数收牌。仅此前没有强化的 +12 接受使用 C。验证 15 秒反制、无解 3 秒、主动或提前接受、跨洗牌、无牌可摸、整批末张落手与防御收尾。 |
| GF5.6 | 汽水优先，普通惩罚标记淡至 38%。未中在揭晓后恢复，命中在末批收牌时恢复。三端验证命中摸四后新到的同色反转立即可选，`LightningResponseTest` 验证实际反弹和旧盾。两笔不合计。GF6 换闪电外观后复测。 |

### GF5 三端联调

按[本机三端步骤](../../../common/development.md#转盘三端与重启测试)，`./scripts/gradle17 --offline -Ptrio -PtrioWheel -PtrioTest=<新用例名> -Ppair=server runServer`。`FIXTURE_READY` 后依次以 `-Ppair=c`、`b`、`a` 和 `runClient` 启动三个隔离中文客户端。A、B 在座，C 只在桌边，限本机 25566。

- `gf5w01Penalty` 的 10 个场景全过。抽查截图发现部分视角数字和扣面过暗、出牌者的反转牌遮住数字。改为保留旋转前的向上受光方向，抬高拍沿上方的数字，牌摞弹出时提前收回抬升。调整悬浮牌摞倾角和页间距，近席可看清牌背。
- `gf5w02Penalty` 牌桌 `4b2322d2-0eec-4baf-a542-489bea05bac0`，复测 10/10。覆盖摸二、摸四、叠加改色、叠至 MAX、跳板、+12 反弹后自动接受、+8 接连反弹、主动接受 +12、无解提前接受 +2、汽水命中。A、B、C 各留 47、37、37 张截图。复查 A 的 `GF5_MAX_LAND.png`、`GF5_REFLECT_AUTO_PRESS.png` 及 B 的 `GF5_TWO_LAND.png`、`GF5_SODA_SODA.png`，确认数字、搭扣、反转和汽水退让。
- 服务端记录无解自动接受 3,001 毫秒，主动接受 401 毫秒，提前点击 349 毫秒。三种接受和汽水补牌均进入 2,000 毫秒过渡，按服务器刻采样实测 2,000～2,049 毫秒。点击时刻由测试驱动选择。
- 每轮 30 组声音请求与实际音源启动计数逐端匹配。七个新增桌边声三端次数一致，达到 +12 仅一次扣响，反弹两次各有压拍和回弹。C 每轮十局私人通道消息为 0。两轮均已退出三端并用 `stop` 停服，25566 已释放。

### GF5 回归与复查

- `./scripts/gradle17 --offline :test --tests "dev.gameplat.common.client.colorcards.*" --tests "dev.gameplat.common.client.Client*" --tests "*CardWorldInputTest"` 最后定向通过 399 项。首轮修正无惩罚时残留的牌色、测试夹具和倒序时钟采样。几何测试发现数字随回弹重复升高，修复后通过。补充压拍视角的字形高度和光照断言并纳入全量构建。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过 1,309 项，根工程 911、引擎 398，无失败、错误或跳过。保留现有 Java 与 Gradle 弃用提示。
- `PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --check` 核对四色牌 36 项，追加 `--game doudizhu` 核对 4 项。新增 7 段音源为 173.5～469.1 毫秒，峰值 −21.75～−9.06 dBFS。
- `python3 -B scripts/assets/test_verify_jar.py` 通过 8 项，`python3 -B scripts/assets/verify_jar.py` 通过。36 段四色牌 OGG 与 `sounds.json` 逐字节核对，未夹带测试驱动、探针、试听文件或脚本。本地 JAR SHA-256 为 `0c1b1bc22fdcc88a17dc21ebd366aad421638c2686f246d9ec553205898b7310`。
- 以 GF4 本地工作区为基线复查本组 73 个文件，含新增文件。`git diff HEAD --check`、新文件格式、计划编号及变更行 237 处文档链接通过。Windows 同步输入覆盖本组运行所需代码、资源和文档，两个制音脚本留在开发端。未执行发布或同步。
- 完整四人链、旧盾、牌堆不足和中断由自动测试覆盖。既有公开快照不含之前的反弹记录，重连或中途靠近时按本机接收到的事件计算强化，目标、方向和张数仍取公开状态。未安排玩家[试玩](../play.md#gf5-试玩重点)，手感、听感及整合包未人工验收。未修改玩家世界、共享候选、正式服或远端仓库。下一组为 [GF6 转盘与闪电](../plans/game-feel.md#gf6-转盘与闪电)。

## GF6 转盘与闪电

2026-12-27 · `feature/game-feel` 本地 GF6.1～8 通过自动验证，累计 37/48 项。沿用 GF1 的四色牌 v21、牌组、判定与存档，保留 `LIGHTNING` 和 `wheel_soda` 标识。[表现规格与音源](../assets/feedback.md#桌心转盘) · [判定与时序](../implementation.md#转盘版规则与存档)。

| 子项 | 自动验证 |
| --- | --- |
| GF6.1 | 牌面、图标、中英文和音源恢复闪电。复核独立四色等概率判定、单道闪电、2～8 威力、未中到顶与旧局护盾。判定颜色不传入动画模型，停针前仍隐藏格号。 |
| GF6.2 | 出牌后盘面弹起，指针与木响共用 24 次过格。低帧率只响当前一次。`WheelMotionTest`、`WheelRendererTest` 与三端截图检查减速、方向、第三人称与各自视角。 |
| GF6.3 | 八格按 1 个 +8、3 个 +2、2 个 +0、2 个 +4 验证。停针与第一批飞牌同帧起步，结果保留 1.5 秒。无牌可摸或 +0 只有停针提示。覆盖跨洗牌、牌堆不足、重复包和迟到包。 |
| GF6.4 | `StormSkyTest`、`ClientTabletopsTest` 检查维度、桌号、局号、本人席位、暂停、换桌、断线与重连。每帧另核对坐骑和实际桌心。三端比较本桌天色与路人原天空，服务端雨和雷暴状态不变。 |
| GF6.5 | `LightningModelTest` 和 `TableSeatsTest` 验证 2～4 格宽云体、云影、空椅及渲染边界。相邻牌桌的渲染范围重叠时，真人、电脑和女仆分别按本桌的实椅定位。 |
| GF6.6 | `LightningHoldPassTest`、`LightningStrikeAnimationTest` 与引擎回归覆盖沿实际方向传云、未中加压停留、主动跳过先判、双人反转追加与旧盾。`StormSkyTest` 逐毫秒比较命中、未中及中途洗牌，揭晓前的蓄电与天色一致。 |
| GF6.7 | 低威力单束、中段分叉、满威力粗主雷和双环。第一人称按本人牌托避让，其他视角仍在椅前落雷。GF5.6 复测摸二叠闪电，先摸四，新增同色反转可用，仍有单独 15 秒反制。 |
| GF6.8 | `WheelTimingTest`、`WheelClientTest`、`WheelSoundsTest` 和重启联调核对两批独立发牌。+8 后再中 +8 保留雷柱与第二批纸声，只响一次短雷，省去第二圈冲击波。恢复不重抽、不补播。 |

### GF6 隔离三端与重启

- `./scripts/gradle17 --offline -Ptrio -PtrioTest=<用例> -PtrioWheel -Ppair=server runServer`，按[本机联调步骤](../../../common/development.md#本机三人联机测试)依次用相同用例启动 c、a、b 的 `runClient`。A 出牌，B 接牌，C 在桌旁。仅使用 `run/trio` 的测试世界和本机回环，各轮客户端退出后以 `stop` 停服。
- `gf6w01Storm` 首轮 8 场。调整受击者第一人称雷尖位置后，`gf6v01Storm` 四端加 `-PtrioWheelViews`，8 组第一人称和 1 组背后第三人称通过。第一人称覆盖 1280×720 的 FOV 60、70、90，1920×1080 和 854×480 的 70，1024×768 的 80，1680×720 的 90，以及 1708×960 的 70 低头视角。第三人称为 1280×720、70。B 端按日志局号查 `screenshots/<局号>_DEAL.png` 和 `<局号>_STRIKE.png`。
- 分开安排揭晓前后的动作时长后，`gf6w02Storm` 重跑 8 场通过。覆盖单独 +0、+2、+4 接未中、+0 接 +8、双 +8、打出闪电未中、单独满威力命中和摸二接闪电。三次共核对 75 份音效请求与实际起音记录。C 每场个人通道 0 包，能看到雷柱，未触发本桌天空。
- 末轮双 +8 局号 `e19fc17d-d595-488f-a5ec-123a8a335e60`。以首次旋转采样为零，2.0 秒从 5 张到 13 张，3.5 秒传云仍为 13 张，4.5 秒命中到 21 张，5.5 秒开放操作，首个读数剩 29,999 毫秒。三端均仅一次短雷、两批纸声。单独闪电三个场景过渡实测 1,999～2,001 毫秒。
- `./scripts/gradle17 --offline -Ptrio -PtrioRecovery -PtrioTest=gf6r01 -Ppair=server runServer` 启动两次。局号 `da1c4de4-3bd8-4dc8-88bc-64943dd26ada` 在第一批发完、该段已用 1,150 毫秒时停服，重启仍暂停在 13 张，恢复后到 21 张。v1/v2 旧局保留护盾、重开切 v3、换人后旧操作者拒绝、结算去重与拆桌通过。

### GF6 回归与复查

- `./scripts/gradle17 --offline :test --tests 'dev.gameplat.common.client.colorcards.*' --tests 'dev.gameplat.common.client.Client*' --tests '*CardWorldInputTest' --tests 'dev.gameplat.common.world.table.*' --tests '*Orchard*' --tests '*WheelClientTest' --tests '*FourSeatSpecialEffectsTest' --tests '*Wheel*'` 通过 484 项。`./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过 1,324 项，根工程 926、引擎 398，零失败、错误或跳过。保留既有弃用提示。
- `scripts/assets` 下执行 `python3 -B -m cards.deck --check`、`python3 -B -m ui.theme --check`，75 张贴图与界面资源通过。根目录执行 `PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --check`，再追加 `--game doudizhu`，四色牌 45 项和斗地主 4 项通过。
- `python3 -B scripts/assets/test_verify_jar.py` 通过 8 项，`python3 -B scripts/assets/verify_jar.py` 通过。45 段四色牌 OGG、`sounds.json` 和两张闪电 PNG 逐字节一致，包内无旧汽水资源、测试驱动或样音。JAR SHA-256 为 `e70ae19657cd8a4ee669b2162a4de06fabf8c26573ba7a227dcebafc505ae8a1`。
- 以 GF5 工作区为基线复查 114 个文件，含新增和删除。`git diff HEAD --check`、本组差异空白检查、专项编号与 297 处变更行本地链接通过。Windows 同步输入已含所需源码、资源和文档，6 个制图与制音脚本留在开发端。
- 未启动玩家世界，未做[玩家试玩](../play.md#转盘与闪电)。普通电脑、女仆与双桌由会话和投影测试覆盖，未装女仆模组进游戏。室内适配暂缓。未同步 Windows、替换共享候选、更新正式服、提交或推送。下一组为 [GF7 报单与胜利](../plans/game-feel.md#gf7-报单与胜利)。

## GF7 报单与胜利

2026-12-27 · `feature/game-feel` 基于 `91ee17e` 和本地 GF1～6。GF7.1～5 已通过自动验证，累计 42/48 项。沿用[报单与终局](../implementation.md#报单与终局)的公开动作与私人回执，不改变服务端规则、计时、存档或协议。图形、音源与替换方式见[报单和落冠](../assets/feedback.md#报单和落冠)。

| 任务 | 实现与自动证据 |
| --- | --- |
| GF7.1 | `AnnounceAndEndAnimationTest`、`MatchSoundsTest` 与双报单联调验证最后一张翻出金色「1」、头像跳动及参赛者的折纸双响。两人可同时保留金边。发牌中途、直接出完、暂停与重连无重复提醒。 |
| GF7.2 | `HandArrivalTest`、`AnnounceAndEndAnimationTest` 和补牌联调验证原牌跟随实体牌 ID，第一张新牌到手才弹平折尖，后续连摸不再触发。覆盖两处转盘 +0、闪电未中、反弹惩罚和普通摸牌。 |
| GF7.3 | `CardMotionTest`、`VictoryPlaybackTest` 和 `ClosingSoundsTest` 验证获胜操作的末张才有蓄力、金尾与重拍。清空仅展示附带牌背，防御触桌松绑，含旧护盾。终局不选色、不传罚、不触发转盘或闪电。 |
| GF7.4 | `VictoryModelTest`、`VictoryPlaybackTest` 覆盖四席方位、电脑离席、弹跳、四簇烟花、本人桌沿和几何边界。胜利段 1,500 毫秒，840 毫秒落冠。队列积压先压缩前段，重复终局包不截断、不重播。胜者听 `win`，其余参与者听 `finish`，平局保留 1 秒和原有 `end`。 |
| GF7.5 | `PanelMotionTest` 覆盖成绩单从胜利段的 1,080 毫秒开始展开及无公开帧时的退路。`ClientRoomTest`、`ClientTabletopsTest`、`MatchSoundsTest`、`ColorCardsSessionTest`、`ComputerAccountingTest` 核对提前关闭、换桌、重开、迟到包、旧提示失效与计分去重。 |

### GF7 隔离三端

- `./scripts/gradle17 --offline -Ptrio -PtrioTest=<用例> -PtrioWheel -Ppair=server runServer`，按[本机三端步骤](../../../common/development.md#本机三人联机测试)依次以同一用例启动 c、b、a 的 `runClient`。A 前台操作，B 同桌，C 先只读查房再留在桌旁。仅使用 `run/trio` 的专用世界和回环 25566。
- `gf7w01Crown` 通过 6 场。截图中本人席前的「报单」与组合提示太近，移除本人视角重复的悬浮文字，保留手牌、头像和其他视角的公开提示。调整队列对胜利时长的保护后，`gf7w02Crown` 在桌 `7f8e14cc-4430-48fd-8bbc-72274f2c44f8` 重跑 6 场全部通过。
- 两轮都包含双方先后报单、报单后罚摸两张再由 B 获胜、五张顺子、同色清空、反转防御和转盘末手。每轮均核对 18 份 `[GF7] AUDIO`，请求与实际起音次数一致。前两场 A、B 每人各听两次报单，五张顺子为四轻一重。每轮 A 启动 50 次声音，B 43 次，C 30 次。C 每局个人通道 0 包，无报单、胜负提示或成绩单。
- A 在首局点击「返回房间」，末局在落冠前按 Esc，第二轮退出时胜利进度约 28%。均未重弹。对照 `run/trio/a/automation-gf7w02Crown/screenshots/` 的 `GF7_DUET_FOLDED_B.png`、`GF7_REFILL_PENDING.png`、`GF7_REFILL_REFILL.png`、`GF7_DUET_BURST.png` 和 `GF7_DUET_SCORE.png`。截图仅在本机。两轮客户端都正常退出，服务端均已 `stop`。
- 第二轮 C 在 15:04:34 重载资源期间记录一次 `OpenAlUtil: Stop: Invalid name parameter.`，比首场开始早 35 秒。首轮和随后六场未再出现，未发现缺声记录。原因尚未确认，GF8.4 复测资源重载。

### GF7 回归与复查

- `./scripts/gradle17 --offline :test --tests 'dev.gameplat.common.client.colorcards.*' --tests 'dev.gameplat.common.client.Client*' --tests '*CardWorldInputTest' --tests 'dev.gameplat.common.world.table.*' --tests '*Orchard*' --tests '*WheelClientTest' --tests '*FourSeatSpecialEffectsTest' --tests '*Wheel*' --tests '*Announc*' --tests '*Settlement*' --tests '*SodaPlayback*' --tests '*ColorCardsAccessTest'` 通过 515 项。首轮把沿用的胜利时长断言从 1 秒更新到 1.5 秒，并检查重复结果、关键帧边界及中断。平局时长保持原值。
- `scripts/assets` 下执行 `python3 -B -m cards.deck --check`、`python3 -B -m ui.theme --check`，75 张贴图和界面资源通过。根目录执行 `PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --check`，再追加 `--game doudizhu`，四色牌 46 项和斗地主 4 项通过。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 最终通过 1,341 项，根工程 943、引擎 398，无失败、错误或跳过。保留既有 Gradle 弃用提示。
- `python3 -B scripts/assets/test_verify_jar.py` 通过 8 项，`python3 -B scripts/assets/verify_jar.py` 通过。包内 46 段四色牌 OGG、`sounds.json` 和两张闪电 PNG 与源资源逐字节相同，不含旧汽水、三端驱动、制音脚本或样音。JAR SHA-256 为 `7d974aa81a9326c3a0b6ff207394cddea73bbfa38c11f3bd5ceba703effb5169`。
- 对照 GF6 工作区复查本组 69 个文件，含新增项。`git diff HEAD --check`、本组空白检查、专项编号与变更行 320 处本地链接通过。Windows 同步清单已包含所需源码、资源和 22 份变更文档。制图和制音脚本留在开发端。
- 未进入用户存档，未安排[玩家试玩](../play.md#gf7-试玩重点)。本组普通电脑离席按席位投影测试验证，没有在游戏内安装女仆模组。实际手感、听感与多桌负载留给 [GF8 综合回归与验收](../plans/game-feel.md#gf8-综合回归与验收)。未同步 Windows、替换共享候选、更新正式服、提交或推送。

## GF8 综合回归与验收

2026-12-27 · `feature/game-feel`，对照 `main` 的 `91ee17e` 和本地 GF1～7。自验与玩家试玩分开记录。以下联调均用 `run/trio/<角色>/automation-<用例>` 的独立标记世界，简体中文，回环 `127.0.0.1:25566`。命令按[本机三人联机测试](../../../common/development.md#本机三人联机测试)用 `./scripts/gradle17 --offline -Ptrio -PtrioTest=<新用例名> -Ppair=<角色>` 加各项参数。服务端运行 `runServer`，客户端运行 `runClient`。局号和本机路径供复查，未分发测试世界。

### 双人实战与管理

- `gf8colors01`、`gf8colors02` 用 `-PtrioColors`，按 server、a、b 启动。两轮均从开局打至结算，每人只记 1 局，原桌重开。另用 `gf8sound01Listen` 保留庆典后重开，窗口 3 等待 3,030 毫秒，窗口 4 点击后于 1,000 毫秒摸牌。A、B 公开计时首读均为 29,968 和 29,999 毫秒，未提前暴露无牌可出。
- `gf8w01Ui` 用 `-PtrioWheel`，按 server、a、b、c 启动。C 重载资源、只读查房，能看准备与取消。五局均从解码入口记录个人通道 0 包。重开后无权不弹窗，B 让座撤销私牌，C 取消、离开范围、旧确认失效，再申请、确认接替、离座归位和清空通过。`screenshots/GF1_TAKE_OVER_1.png` 仅有确认与取消，未出现其他席手牌。FTB Teams 同队条件与 OP 授权沿用可控测试。
- `RecipientPrivacyTest`、`OutsideManagementTest`、`TabletopDispatchTest`、`ColorCardsTimerSyncTest`、两款游戏的交接和计分测试覆盖发送内容、旧操作者、新私牌、恢复、计分去重。`AutomaticActionTest`、`AutomaticPassTest`、`RoundTimerTest` 复核 3 秒自动操作与正常时限。
- `gf8restart01` 加 `-PtrioRecovery`，仅独立服。转盘第一批已发时正常 `stop`，沿用同名用例重启，局号 `135a212e-d70d-418d-87f6-6bfd4773beb5`，两次均为 1,150 毫秒、13 张。启动后先暂停，归位后第二批仅发至 21 张。接替后旧操作者被拒，已记分的对局重送不重复计入，拆桌删除对局。旧 v1、v2 跑完后原桌新局为 v3。
- `gf8ddz01` 用默认三端，按 server、a、b、c 启动。斗地主和四色牌同服并局，地主春天三端均显示 +8、−4、−4，各自看到两份榜单，斗地主 3 人、四色牌 2 人。下一局 C 掉线再归位、全员离线并正常停服。重启前后同一局叫地主剩余 17,697 毫秒，三端归位后各 17 张，重复结算和重载均未改变排名。

### 多桌与帧率

- 四桌同时挂云、开局发牌或出现落牌余波时，旧筛选只计仍在排队的动作，实测四桌都绘制全装饰。`TabletopPlayback.wantsDecorations` 只读取其他桌的时限与云状态，保留 `hasMotion` 给声音与动作队列。`ClientTabletopsTest` 校验等距选择、余波、过期及云体保留。`:test --tests '*ClientTabletopsTest' --tests '*PlaybackTest' --tests '*Lightning*Test' --tests '*OpeningDeal*Test' --tests '*PileImpact*Test'` 通过 42 项。
- 本机探针 `bash .local/gf8load/run.sh` 运行三个独立 JDK 17 进程，`python3 -B .local/gf8load/stats.py` 汇总。修复后四桌常驻满云仅最近两桌显示完整装饰，合计从 2,896 降至 2,464 顶点。覆盖 5.999、6、8 格、等距和移动。四桌按 12、30、60、144 Hz 步进时，落冠与首张罚摸的显示误差均在一帧内。
- 每种规模预热 2,200 次，再采样 2,000 次。1、2、4、8 桌的线程 CPU 帧耗时 P95 取三轮中位数，落冠 11、16、24、37 微秒，满威力落雷 15、20、33、52 微秒，常驻满云 5、9、13、23 微秒。只含桌面投影、装饰选择和特效几何，不含 GPU 或世界渲染。

### 电脑与女仆联动

- 不安装女仆时，`ai6mix82` 加 `-I .local/gf8compat/mix6.gradle`，按 server、b、a 启动。在四色牌和斗地主各打两局，服务端与客户端均核对私牌。各有一局让 B 断开连接，5 秒后由电脑托管，重连坐回原椅收回控制。四局均清除电脑席位，战绩和排行榜保持空白。隔离驱动加速电脑决策，不改变掉线宽限。
- 四色牌 v4 和斗地主 v2 各四次读取方块实体的存档副本，覆盖普通开局和断线局的托管前、托管中、归位后。读回均暂停，席位、手牌和电脑阵容相同。独立服实际重启另测。
- `ai6maid81` 加 `-I .local/gf8compat/maid.gradle -PwithMaid`，按 server、a 启动。Touhou Little Maid 1.5.3 的四名女仆分坐两桌，真人未坐时两桌各两名女仆就绪，无房主。两款游戏均完成结算、原桌重开，女仆坐席不变。四色牌 v5、斗地主 v3 各读回两次副本，暂停且席位、手牌与阵容一致。
- 检视 A 端 `maid-room-0-0.png`、`maid-crown.png`、`maid-score.png`。房间显示两名女仆头像，四色牌首局胜者为猫，皇冠指向椅位 3，结算名没有 CPU 前缀。结算仍用女仆标记。此处仅记录联动回归，不代替阶段 9 的玩家复看。女仆模组自带的首次赠书掉落表 `grant_book_on_first_join` 解析错误与此前日志一致，未阻断入座、对局和重开。

### 转盘、闪电与落冠

- `gf8v01Storm` 加 `-PtrioWheel -PtrioWheelViews`，按 server、c、a、b 启动。录帧和起音分别用本机 `-I .local/gf8/frames.gradle` 与 `-I .local/gf8audio/observe.gradle`，只读客户端事件。A、B、C 在转盘开始后各测 5 秒，限帧分别为 30、60、20，九场实测 28.9～29.0、55.8～56.0、19.5～19.6 FPS。
- B 端实测 8 组第一人称，1280×720 配 FOV 60、70、90，1920×1080、854×480 与 1708×960 配 70，1024×768 配 80，1680×720 配 90。另测 1280×720、70 的背后第三人称。按 `VIEW round` 和局号核对 `screenshots/<局号>_DEAL.png`、`_STRIKE.png` 与 `_OPEN.png` 的尺寸。第一人称盘面与落雷避开牌托，背后视角按世界距离缩小，角色头部会挡住盘面下缘。
- 九场从首次旋转读数起，1,992～2,001 毫秒手牌从 5 到 13，3,492～3,501 毫秒传云仍是 13，4,492～4,501 毫秒到 21，5,492～5,503 毫秒开放操作，首读剩 29,998～29,999 毫秒。A、B 天色切换并恢复，C 只看公开桌面。27 份音效请求与实际起音逐项相同，每场每端一次短雷、两批纸声、一次洗牌。C 九场个人通道均为零。
- `gf8score01Crown` 加 `-PtrioWheel` 和上述录帧、起音探针，按 server、c、b、a 启动。两人报单、补牌、顺子、清空、反制、转盘末手六场通过。共留图 129 张。抽看 A 端 `GF7_DUET_FOLDED_B.png`、`GF7_DUET_SCORE.png` 和 C 端 `GF7_DUET_BURST.png`，核对报单折角、皇冠方向和成绩面板。A 在庆典进度 99.4% 点击返回，另在 28.2% 用 Esc 收起。终局 1.5 秒窗口内 A、B、C 分别实测 55.3～56.4、28.9～29.1、19.5～19.6 FPS。

### 声音与资源包

- 用 `PlaySoundEvent` 到 `PlaySoundSourceEvent` 的时间差核对起音，按实测时间、音量、音高和距离用本项目 OGG 离线重建试听。命令为 `PYTHONPATH=.local/phase65/audio-tools python3 -B .local/gf8audio/trace.py <用例名>`。包含模组本身的声源，估算同层替换及衰减，另测保留所有尾音且不衰减的情况。没有录系统输出，无法据此判断扬声器、实际空间声像或与其他模组混合的最终听感。
- 六场终局 A、B、C 分别起音 50、43、30 次，18 份请求与实际起音一致。A、B 的胜负声与结果对应。切换回合或进入反制时，重叠报单由 0.45 降为 0.279，个人提示保留。C 仅有公开桌声，个人包、报单声、胜负声和成绩面板均为零。转盘与终局的最大起音延迟分别为 7、3 毫秒。七声同刻、多桌跨洗牌、末手与雷击模拟均无削波，最保守的采样峰值上界为 −5.18 dBFS。
- `bash .local/gf8audio/check-pack` 用 MC 读包逻辑依次加载原包、覆盖、撤下，46 → 44 → 46 项可发声。测试包清空 `turn`，`announce` 指向故意缺失的文件，`slam` 替换成保留 8 格衰减的 `lock_two`，`draw` 追加一条，权重从 1 变为 2。另用 `MultiTableAudioTest` 验证三桌同时转动时优先本桌、切换听众不补响、暂停和原地换桌仅停止本桌声音。
- `gf8colors02` 的 B 端首次发牌有 6 声集中在 1 毫秒，最晚一声延迟 450 毫秒。`gf8sound01Listen` 只预加载 `deal` 后，两端发牌已分开，但 B 的首张 `slam` 仍延迟 439 毫秒。改为两项均预加载，与资源导出脚本和 `CardSoundsTest` 同步。
- `gf8sound02Listen` 两端重启后跑完一局并重开。A、B 共 59、58 次起音，全程最大延迟 3、1 毫秒。第一轮发牌分别 9、11 声，最短间隔 35、33 毫秒，起音延迟均不超过 1 毫秒，起始牌重拍都为 0 毫秒。重建试听 B 端从发牌到落冠再到新局，未再出现首批挤响。开局按帧取最新一次拨牌，不要求两端逐声数量相同。
- `gf8mute01Listen` 用隔离的 `options.txt`，A 端玩家音量 0 并加载 `file/GF8` 覆盖 `color_cards.draw` 为空，B 端方块音量 0。A 只启动 44 次方块声且无 `draw`，B 只启动 11 次玩家声，包含 1 次报单和 1 次终局。两端都结算、重开并退出，未更改系统或常驻试玩设置。

### 资源重载复测与起音时钟

- `gf8v01Storm` 的 B 端通过九场并打印 `EXIT b`、`Stopping!` 后，OpenAL 记录一次 `Stop: Invalid name parameter.`。退出码 0，错误出现前九场的请求与起音均一致。GF7 的同文报错出现在 C 端重载时，尚未确认原因相同。
- 为此追加 `gf8v02Storm`，在首局开始前让已入座的 B 额外重载一次资源。B 重载成功，第四场中 A 端的跨洗牌第二批漏了抽牌起音，测试驱动断言失败。已发到 21 张，日志只见 1 次 `draw` 请求和 1 次启动。结束其余测试端，正常停服。该轮不计通过。
- `WheelSoundsTest.compressedStrikeKeepsTheDrawOnsetUntilTheFirstCardLands` 按受击后先发 3 张、洗牌再发 5 张的节点复现，修复前第 520 毫秒没有起音。此时抽牌实际只播放了 65 毫秒，加速后的动画已过 150 毫秒。`PlaybackFrame` 分开记录实际时间与动画时间，抽牌、雷击和洗牌在各段开头按实际时长判断是否过期。第一张已落地后不追补抽牌声，跨洗牌不重复起音。未改服务端发牌、过渡和决策时间。
- `./scripts/gradle17 --offline :test --tests '*colorcards.audio.*' --tests '*colorcards.tabletop.*' --tests '*ClientTabletopsTest' --tests '*PlayLaunchTest'` 通过 214 项，含刚才的失败样例。
- 本机 `.local/gf8/OnsetSweep.java` 用同一段转盘叠闪电动作覆盖 20、30、60 FPS，首个客户端刻分别偏移 0～49 毫秒，第一段摸 1～7 张再洗牌补到 8。共 1,050 种组合，蓄电、短雷、抽牌起音和洗牌各一次。
- `gf8v03Storm` 在 B 重载完成后、第一场旋转前中断。`WheelServer.tick` 在 `table` 为空时读取牌局，导致测试服退出。读取该轮区块存档确认 3×3 桌面已移除，地板和四把椅子仍在。原因未确定。关闭三个断线测试端，未将该轮计入通过。仅对固定场景的三端测试驱动增加中止标记，测试桌丢失时不访问牌局、不写通过标记。
- `gf8v04Storm` 重复九场，另加 `-I .local/gf8/reload.gradle`。B 在入座后首轮旋转前重载资源，C 在进服后重载。再次核对三端 27 份请求与实际起音，每端 18 次抽牌起音、18 次收牌、9 次洗牌、9 次短雷，九场均为 5 → 13 → 21 张。首个操作读数剩 29,999～30,000 毫秒。三端和服务端正常退出，无 OpenAL 报错。两次同文报错均未查明底层原因，暂未观察到它们与漏起音有关。
- `gf8abort01Storm` 用 `-PtrioWheel` 只启动服务端和 C，确认专用世界标记和登录后执行 `setblock 8 100 8 minecraft:air`。服务端与 C 明确记录 `ABORT`，无成功标记、空引用或崩溃。C 自动退出，服务端接受 `stop` 正常保存。此处验证异常处理，未将中断的对局计为成功。

### GF8 构建与审查

- 基线与修复后均执行 `./scripts/gradle17 --offline clean build --rerun-tasks --continue`。基线 1,341 项，最终 1,345 项通过，根工程 947 项、引擎 398 项，无失败、错误或跳过。`ColorCardsProtocolTest` 核对 v21 双端一致。四色牌 v1～v5 依据上述重启、旧牌组迁移、`WheelPersistenceTest`、混合局快照读回和回归测试分别检查，未声称每个版本都做过整服重启。
- `python3 -B scripts/assets/test_verify_jar.py` 通过 8 项，`python3 -B scripts/assets/verify_jar.py` 通过。`cards.deck --check`、`ui.theme --check` 和两款游戏的 `scripts/assets/sounds/export.py --check` 核对 75 张牌面、界面、46 段四色牌及 4 段斗地主音效。JAR 中 46 段四色牌 OGG、`sounds.json` 和两张闪电 PNG 与源文件一致，不含汽水资源、调试驱动或样音。SHA-256 为 `a8fc675e9ab45328636e2dda266129b3eee6c3aa1fa817081022ced88557c143`。
- 按 Bugbot 流程在本地审查 `git merge-base main HEAD` 的 `91ee17e` 至工作区，包括 187 个已跟踪路径及 132 个未跟踪文件。复核席位权限、旧包失效、服务端与客户端隔离、时钟、动画压缩、声音范围、渲染状态、自动联调隔离、资源导出和文档。未发现新的阻断缺陷。上述退出日志、测试桌消失和第三人称遮挡保留为观察项。
- GF8.1～5 自验及审查完成。核对 13 个成功用例的 15 次启动独立服与 28 次启动客户端，另测中止路径。`.local` 下的探针、原始记录及 `run/trio` 的截图为本机证据，正式包不包含这些文件。`git diff HEAD --check`、新增文件空白、文档锚点和 Windows 开发同步清单已检查。计时专项 8/8 和转盘专项 22/22 不变。

**未验收**　[GF8.6](../plans/game-feel.md#gf8-综合回归与验收) 暂缓，专项 7/8 阶段、47/48 项。未进入常驻试玩世界，未同步 Windows、替换共享候选或修改实服。玩家实际操作、设备听感和整合包表现仍需另行验证。未提交、未推送。
