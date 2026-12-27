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

## GF8-R1 界面与女仆头像

2026-12-27 · [GF8-R1.1～4](../plans/game-feel.md#gf8-r1-界面与女仆头像) 已完成开发、隔离自验和本地审查。调整累计 4/24 项，GF8.6 仍待 R6 玩家验收。

### 先推送调整前的版本

基于 `91ee17e` 复查 319 个路径，311 个与 GF8.5 审查清单的指纹相同，另核对 8 份文档的变化。重跑干净构建 1,345 项、验包脚本 8 项及 JAR 检查，产物 SHA-256 与上节一致。通过 `git push --set-upstream origin feature/game-feel` 推送后，用 `git ls-remote --heads origin refs/heads/feature/game-feel refs/heads/main` 确认分支为 `4378904`，主线仍为 `91ee17e`。从该干净工作区开始 R1，以下改动未提交、未推送。

### 界面与自动操作

- R1.1 取消 ButtonMotion 在按钮下方额外绘制的矩形投影。对照重选、出牌、禁用和接受按钮，保留按钮下沿、悬停、按压与原命中范围。未改选牌自身的阴影。
- R1.2 准备、四色牌圆环和结算按桌心与女仆 UUID 取同一个模型。补位时以当前身份标识为准，结算排序后仍按对应参赛者取图。头像裁剪内清理深度，余牌角标不会被发饰遮住。回归同名女仆、替换席位、12～24 单位头像、缩放和结算弹入。
- R1.3 手牌用当前本人决策决定是否叠加约 25% 中性灰，跟随现有 3 秒自动窗口。测试覆盖自动摸牌、过牌、放弃奖励、接受普通惩罚及旧局闪电。手动反制、选色、他人回合、暂停、到期、决策移除和恢复按各自快照显示。没有增加网络字段或改动时钟。
- R1.4 基础牌距 4→2，跨色额外留白上限 6→4，压缩下限和分页不变。布局与操作回归覆盖少牌、重叠、窄屏、缩放、空隙命中、悬停点选、多选、飞牌起点及插牌重排。小窗口和缩放组合主要由自动测试覆盖。

### 隔离联调与构建

启动使用 `./scripts/gradle17 --offline` 加下列参数，独立服用 `-Ppair=server runServer`，准备就绪后按对应角色用 `-Ppair=a runClient` 等启动。均限回环 25566 和标记的新世界，使用简体中文。截图在 `run/trio/<角色>/automation-<用例>/screenshots/`，临时驱动和日志仅在本机 `.local/gf8r1/`。

- 带女仆两轮用 `-I .local/gf8r1/maid.gradle -PwithMaid -Ptrio -PtrioTest=gf8r1maid01`，第二轮换为 `gf8r1maid02` 并加 `-I .local/gf8r1/probe.gradle`。TableA、小雪、小夏和普通电脑完成结算、原桌重开，两个用例均记录 `PASS GF8-R1`。首轮深色头发偏暗，切换为 Forge 无方向光材质后复测。第二轮对照 `maid-room-0-0.png`、`maid-live-selected.png` 和 `maid-score.png`，两名女仆头像一致且没有串位，真人和骷髅正确。用缺失的实体 UUID 额外绘制一次，`R1_missing_entity.png` 右上角显示「女仆」。为尽快进入结算，驱动加速了电脑决策，不以这两轮判断 AI 用时。
- 不装女仆用 `-I .local/gf8r1/probe.gradle -Ptrio -PtrioWheel -PtrioTest=gf8r1check01Penalty`，server、c、b、a 依次启动，10 个场景全部通过。对比旧用例 `gf5w02Penalty` 同手牌的 `GF5_EARLY_SELECTED.png`，牌距缩小、投影消失，自动等待仍能区分红蓝牌。与 `GF5_ACCEPT_SELECTED.png` 对照，有反制时可用牌仍亮。对照三端 `GF5_REFLECT_AUTO_WAIT.png`，等待者手牌与桌外公开画面未增加自动标记。服务端记录自动接受 3,002 毫秒，提前点击 399 毫秒，随后发牌过渡分别为 2,048 和 2,001 毫秒。
- 常规 `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过 1,351 项（根工程 953、引擎 398），无失败、错误或跳过。`python3 -B scripts/assets/test_verify_jar.py` 通过 8 项，`python3 -B scripts/assets/verify_jar.py` 通过，JAR 不含临时驱动。SHA-256 为 `206c9b143775ea18008f718623389e85dfc42f4b41714347dbe2e9c1887fbc69`。复核了可选依赖隔离、裁剪恢复、灰化时机、命中范围及相关测试。
- 三次独立服均正常保存退出，五个测试客户端均已关闭。女仆模组仍报告首次赠书掉落表 `grant_book_on_first_join` 解析错误，未阻断本次联调。没有进入常驻试玩世界或验证 Windows、其他模型包与光影组合。下一组从 GF8-R2.1 开始，玩家复验统一保留给 GF8-R6。

## GF8-R2 动画节奏与普通功能牌

2026-12-27 · [GF8-R2.1～6](../plans/game-feel.md#gf8-r2-动画节奏与普通功能牌) 开发、自动验证和复查完成。调整累计 10/24 项，GF8.6 保留给 R6。基线为 `feature/game-feel` 的 `4378904` 加本地 R1，未提交、未推送。

### 动作和时序

- R2.1～2 普通出牌仍为 300 毫秒。客户端短效果 600 毫秒，完整效果 800 毫秒。新动作可接在报单或奖励文字下方，过渡过短时压缩或对齐最新快照。原有决策时限、服务端过渡、协议、存档和判定未变。光带、映色与星芒共用局部满亮度绘制，保留实体受光、缺图回退和装饰降级。沿用现有音效和原版材质，见[绘制与替换](../assets/feedback.md#田园动画与特效)。
- R2.3～4 主动反转在 400 毫秒交汇时换向，风带追至行动席。跳过在 320 毫秒落章，印纹、木声与头像标记同拍，金光越过目标席。测试分开验证双人折回、多人有空椅、开局、先判闪电、防御反转和防御转移、快速追牌、跨帧及暂停恢复。
- R2.5 仅在公开确认选色后扩色 800 毫秒。火环、麦穗、水冠和四叶草向桌沿展开，摸四扩色后才传递惩罚。四席跨层测试覆盖叠加至 +6、反弹、越席、旧护盾、闪电及重开。自动摸四逐张核对手牌增加、牌面到达和高光。
- R2.6 附带 0、1～2、3～4、5 张以上分别为普通落牌、小旋风、完整龙卷和大型龙卷。只按公开总数生成牌背，最多分四波。触桌时旋风收束，同色气浪按实际时间扩散，终局交给胜利演出。测试核对功能牌留手、公开包无清除点数、报单及胜利。

### 联调、修正和复查

- `./scripts/gradle17 --offline :test --tests "dev.gameplat.common.client.colorcards.*" --tests "dev.gameplat.common.client.Client*" --tests "*CardWorldInputTest"` 初次 447 项有 14 项失败。修正旧采样点、短过渡跳过主动画及提示占用队列的问题后通过 449 项。复查发现压缩播放跨段可能使光圈回缩，改用实际触桌时刻，补验 280 毫秒清空在 259 毫秒触桌，279～281 毫秒余波连续递增。补充分波顺序和亮度断言后 450 项通过。
- 隔离服两轮分别用 `./scripts/gradle17 --offline -Ptrio -PtrioWheel -PtrioTest=gf8r2w01Effects -Ppair=server runServer` 和 `gf8r2w02Effects`。每轮在专用新世界就绪后按 c、b、a 顺序替换为对应的 `-Ppair=c runClient` 等启动，限回环 25566。TableA 出牌，TableB 对手，TableC 为局外路人。每轮 14 个用例全过，覆盖反转、跳过、改色、同色、摸四、超时、附带 0～5 张、末手万能和附带 6 张清空胜出。两轮共 84 组音效请求与起播计数相符，试选声仅本人，路人无私人包。未做人耳听感验收。
- 每轮保存 179 张截图，路径为 `run/trio/<角色>/automation-<用例>/screenshots/GF4_*.png`。对照旧版 `gf4w03Effects` 与首轮画面，修正水冠和麦穗光环偏暗、减牌文字被飞行牌背遮挡的问题。第二轮抽查 `REVERSE_CROSS`、`SKIP_STAMP`、`CHANGE_BLOOM`、`DRAW_FOUR_BLOOM`、`CLEAR_3_SWIRL`、`CLEAR_5_SWIRL`。三端均自行退出，两次服务端均用 `stop` 保存并关闭。
- 全量首轮发现三处跨层断言仍按旧时刻取样。在针对性命令后追加 `--tests "*TabletopDispatchTest" --tests "*FourSeatSpecialEffectsTest" --tests "*PenaltyHandSyncTest"`，补验新边界，471 项通过。最终 `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过 1,361 项（根工程 963、引擎 398），无失败、错误或跳过。音效导出脚本 `--check`、`python3 -B scripts/assets/test_verify_jar.py` 8 项及 `python3 -B scripts/assets/verify_jar.py` 均通过。常规包 695 个类、237 份资源、229 对中英文键，无联调类。
- 复查范围包括新增测试、绘制边界、播放队列、声画时序及交接文档。R1 的 20 份源码及测试校验值保持不变。未进入玩家存档，本轮未在 Windows、女仆或第三方光影环境复测。下一项为 GF8-R3.1。

## GF8-R3 惩罚与反制

2026-12-27 · [GF8-R3.1～4](../plans/game-feel.md#gf8-r3-惩罚与反制) 以 `feature/game-feel` 的 `4378904` 加本地 R1、R2 为基线。改动限客户端展示、自动验证与文档。未修改服务端规则、计时、协议或存档，未提交、未推送。

### 表现和回归范围

- R3.1 摸二落桌、摸四扩色结束后弹起预告牌背。用 600 毫秒送出或叠加，撞击时错页再捆紧。投影随高度变宽变淡。+8、+10 绷紧并冒橙红火星，+12 出现金色火花、金属搭扣与放大数字。新增测试先复现红色摸二叠蓝色摸二至 +4，且同批收到下一席摸四时，待选色期间退回红边的问题，再用公开出牌和确认色更新已送出的边色。下一次撞击前保留蓝色，未接受前不动真实牌堆。
- R3.2 受压时反转牌面弯曲，双箭亮起，接触圈收紧。压拍和弹回各 600 毫秒，回弹沿来路带扇形气浪与残影。对照首次至少 +8 的强化和重复反弹降档，双人防御不发奖励。客户端只以收到的公开历史判断强化，沿用 [GF5 边界](#gf5-回归与复查)。
- R3.3 跳板承重下沉后沿双弧送出，800 毫秒内只转移一席，不改方向，不落主动禁止章。`RingPenaltyTest` 和 `FourSeatSpecialEffectsTest` 按四席叠加、反弹、越席和后续动作核对目标及角标，含逻辑席位与椅号不同的情况。
- R3.4 单独接受的 600 毫秒片段在 18% 断带，同拍移除角标，接着按实际发牌落点更新手牌。紧随攻击的直接接受仍共用 400 毫秒。核对收尾只响一次、跨洗牌和牌堆不足、压缩与中断、雷击补牌后可反制、末手直接获胜。每笔最多一次强化，接受 +12 仅在未强化反弹时使用。

### 隔离联调与复查

- `./scripts/gradle17 --offline :test` 首轮 966 项中 23 项仍按旧时刻采样。同步检查牌堆、顶牌、手牌、角标和声音，保留普通惩罚片段最多压缩至一半的限制，第二轮 970 项通过。补测跨色和渲染边界后，`./scripts/gradle17 --offline :test --tests "*tabletop.penalty.*" --tests "*Penalty*Test" --tests "*AttackPreviewTest" --tests "*DefenseTrailTest"` 通过 58 项。
- `./scripts/gradle17 --offline -Ptrio -PtrioWheel -PtrioTest=gf8r3w01Penalty -Ppair=server runServer`，就绪后各端使用同一用例名，把末尾替换为 `-Ppair=c runClient`、`-Ppair=b runClient`、`-Ppair=a runClient`。简体中文专用副本经 `127.0.0.1:25566` 连接。A、B 入座，C 在附近只收公开桌面。后续按轮次替换为 `gf8r3w02Penalty` 至 `gf8r3w05Penalty`，沿用 GF5 的场景和日志标记。四席连锁用自动回归覆盖，三端联调没有模拟四位真人。
- 首轮 C 在资源重载期间报 OpenAL `Stop: Invalid name parameter.`，首场请求 slam、whip、tension，只记录到 slam 音源启动，断言失败。该轮未通过，原因未确认，保留给 R5 复查。第二、三轮均通过 12 场，逐端核对每场音源请求和启动次数。补强接收席断言后，第三轮验证 +8 可叠二、叠四，+10 只可叠二，两者都可同色反转、跳过或接受。
- 对照第二轮近席截图，错页时数字与反弹残影有遮挡。按视角和展幅调整数字、扣面、残影，第三轮 +12 与叠加时的 MAX 清晰，反弹转向时近角仍会挡住部分搭扣。为平视角度补足前移距离，增加反弹四个进度、四个方向的搭扣检查。第四轮 12 场通过，接收方正常，但出牌端的 `GF5_REFLECT_AUTO_FAN.png` 和 `GF5_REFLECT_AUTO_REFLECT.png` 仍有缺字。改为让正前方与本体重叠的残影完全淡出，避免低透明面继续写深度。补测相邻与相对席位的来回两个视角，保留横向和后方拖尾。
- 第五轮 12 场全部通过，36 份逐端音源记录的请求与启动相符，C 端各场私人通道均为 0。A、B、C 分别抓取 69、57、57 张。抽查 `run/trio/<端>/automation-gf8r3w05Penalty/screenshots/` 中两张反弹图，A 端 +12、MAX 均完整，B 端仍有数字及牌背拖尾。`GF5_PASS_ARC.png` 有两道弧线，`GF5_ACCEPT_SNAP.png` 可见断带、散页和环形碎光。+8、+10 及连续反弹结束时牌堆保持 40，反弹后自动接受 +12 等待 3,002 毫秒，发牌过渡 2,048 毫秒，牌堆变为 28。手动接受 +12 和提前接受 +2 各在 351 毫秒提交，各有 2,000 毫秒过渡，牌堆分别为 28、38。落雷发 4 后牌堆 36，普通 +2 保留。所有隔离客户端和测试服已关闭，25566 已释放。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过 1,374 项（根工程 976、引擎 398），失败、错误和跳过均为 0。`python3 -B scripts/assets/sounds/export.py --check`、`python3 -B scripts/assets/test_verify_jar.py` 8 项及 `python3 -B scripts/assets/verify_jar.py` 通过。常规包 699 个类、237 份资源、229 对中英文键，无隔离联调类。
- 对照 R1、R2 本地基线复查本组变更，含新文件、按进度采样、公开边色、反制与发牌衔接、测试及文档。修复跨色回退、近席遮挡及接收席验证缺口后未发现新的阻断问题。未进入玩家存档，本轮未测 Windows、女仆、第三方光影或人工听感。调整进度 14/24，下一项 GF8-R4.1 转盘。人工验收仍留在 R6。

## GF8-R4 转盘与闪电

2026-12-27 · [GF8-R4.1～5](../plans/game-feel.md#gf8-r4-转盘与闪电) 以 `feature/game-feel` 的 `4378904` 加未提交 R1～R3（87 个路径）为基线。改动限客户端表现、隔离联调、测试和文档。服务端规则、随机流、时钟、协议 v21 和存档格式不变。未提交、未推送。

### 转盘、雷暴与两批发牌

- R4.1 保留 [WheelPlacement 的自适应尺寸、位置与时序](../assets/feedback.md#桌心转盘)。增加木纹、两道黄铜箍、铆钉亮边、指针阴影和盘沿扫光。临停仍淡成统一木色。第 2 秒停针，命中格抬起，金光沿辐条传到盘心。四档分别为四叶草、蓝白光圈、麦穗、红金双层气浪。结果保留 1.5 秒，含收盘。
- R4.2 [露天雷云](../assets/feedback.md#田园动画与特效) 按实际椅位移动。云腹明暗、边光、电弧、云影和远云收拢只取公开进度。云体和席前效果附近可见，天色沿用本桌在座本人校验，不写世界天气。保留 25% 判定，不显示判定色。揭晓前对照命中、未中和洗牌的逐毫秒公共画面，核对同进度的顶点与颜色。隔桌真人、普通电脑和女仆的定位与独立天色由自动测试覆盖。
- R4.3 雷芯改为连续 12 段，蓝紫光向外衰减，5 起分叉。威力 8 命中才出现三臂旋涡和粗主雷。普通满威力有延迟第二圈，紧跟转盘 +8 只保留第一圈。护盾截雷无旋涡、牌角和第二圈。威力牌根据视角避开主雷和落点，远处桌面省去装饰。
- R4.4～5 两批发牌仍用各自的实际张数和落点。自动回归覆盖转盘 +0、末牌获胜、缺牌、跨洗牌、跳过先判、双人追加、反制与单独落雷。核对迟到和重复包、断线、暂停、换桌、结算、旧盾与拆桌后的天空及声音清理。未使用真实闪电实体。

### R4 隔离验证与复查

- `./scripts/gradle17 --offline -Ptrio -PtrioRecovery -PtrioTest=gf8r4r01 -Ppair=server runServer` 运行两次。第一批后暂停并正常停服。局号 `fd6bd2e5-5dca-4049-80f9-78ec786e97aa` 和阶段已用 1,150 毫秒相同，重启后仍暂停在 13 张，恢复到 21 张。v1/v2 旧局、重开 v3、换人后拒绝旧操作者、结算去重与拆桌均通过。
- `./scripts/gradle17 --offline :test --tests "*tabletop.wheel.*" --tests "*tabletop.lightning.*" --tests "*Storm*" --tests "*Wheel*" --tests "*Lightning*" --tests "*ClientTabletopsTest" --tests "*FourSeatSpecialEffectsTest" --tests "*TableSoundsTest" --tests "*PenaltyHandSyncTest"` 首轮 124 项，补充转盘底色与威力牌位置断言后 125 项通过。增加云体与雷光分层、威力牌旁电花高度后，127 项通过。
- `./scripts/gradle17 --offline -Ptrio -PtrioWheel -PtrioTest=gf8r4w01Storm -Ppair=server runServer`，对应 c、a、b 使用相同用例名和 `-Ppair=<端> runClient`。只在简体中文隔离环境使用 `127.0.0.1:25566`。新增低威力 2、中威力 6 及满威力未中场景。首轮 11 场通过，实图发现 +0 与叶片颜色相近，B 端落点电花掠过数字，A 端标记遮住雷束，分叉局部有缺口。已加深盘心底色，切换原版纯白底材，为分叉共用折角，按观察方向和抬升距离错开标牌。
- `gf8r4w02Storm` 常规 11 场复测。在 `2e4167aa-00c8-4260-bce5-5ead7ec3dc3b` 中，首次观测旋转在 6 毫秒，停针发牌、收盘、命中和开放操作依次在 2,006、3,506、4,506、5,506 毫秒。手牌 5→13→13→21，回合倒计时尚余 29,999 毫秒。单独落雷威力 2、6、8 的过渡均为 2,000 毫秒。数字不再挡主雷，但受击者看到分叉根部有一块暗角。
- `gf8r4w03Storm` 加 `-PtrioWheelViews`。按 [11 组镜头](../../../common/development.md#转盘三端与重启测试)分别检查停针和落雷。38° 低头时一颗电花擦过闪电图标。将雷道、冲击波与电花切到只测试深度的原版半透明自发光层，云与标牌在取新缓冲前画完。朝标牌飞的电花降低跃起高度。
- `gf8r4w04Storm` 复跑 11 组镜头，全部通过。覆盖 854×480 至 1920×1080、4∶3 和超宽屏、FOV 60／70／80／90、背后第三人称，另加收盘后低头 25° 和 38°。逐一读取 B 端 `<局号>_STRIKE.png`，用本机临时 Java 检查按金色图标定位，比较图标与数字 8 各 5×7 网格中心的明暗，每组 70/70 一致。对照 1280×720、FOV 70 的截图，分叉根部暗角消失，38° 时电花让开图标。第三人称仍有角色遮挡部分落点，不移动摄像机。抽帧结果只代表这些机位和时点。
- `gf8r4w05Storm` 常规 11 场复测。+0 不改变手牌且不触发摸牌声。+8 接威力 8 的 `5b42c3ee-aa70-4ea4-a052-42ffebbcdf74` 在 2,019、3,520、4,520 和 5,520 毫秒切换四个阶段，目标端收到一次短雷和两次摸牌。威力 2、6、8 单独落雷过渡为 1,999～2,001 毫秒。对照这轮和上轮 1708×960、俯角约 9.79° 的图，原版远云会局部盖在雷芯上。改为主雷、落点与云体共同写入深度，只有细分叉最后使用自发光层。更新分层断言后 127 项复测通过。
- `gf8r4w06Storm` 11 组镜头的时序和数据通过。主雷能挡住远云，但 1280×720、FOV 70 的主雷外光截断侧枝。最终按亮芯和光晕分层，主雷与分叉亮芯均先写入深度，再共用同组端点绘制半透明光晕。127 项复测通过。
- `gf8r4w07Storm` 最终版三端 11 组镜头通过。B 端 11 张落雷图再次测得每组 70/70。截图在 `run/trio/b/automation-gf8r4w07Storm/screenshots/` 下，`52124f14-20e3-499e-9d48-9ed68b376907_DEAL.png` 与同局 `_STRIKE.png` 可对照 +8 停针与 13 张手牌上的单圈落雷。`3c69228d-9986-42d4-b603-a28add14f618_STRIKE.png` 和 `3e001fa8-d47b-4b5c-93e1-5c2b452c67fe_STRIKE.png` 分别复核近水平与低头 38°，未见远云遮住雷芯或光晕截断分叉。实测 11 局开放操作在 5,512～5,545 毫秒，符合服务端按 tick 推进的预期。
- 三轮常规牌例、四轮镜头复测，每轮 11 场。逐场比对 231 组 `[GF6] AUDIO` 请求与实际起音，计数相同。C 端 77 场个人通道均为零。三端和独立服均正常退出，日志在本机 `.local/gf8r4/`。测试截图、临时检查与日志不进入发布包。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过 1,388 项（根工程 990、engine 398），无失败、错误或跳过。`python3 -B scripts/assets/test_verify_jar.py` 8 项及 `python3 -B scripts/assets/verify_jar.py` 通过，704 个类、237 份资源、229 对中英文键，未包含联调类。`PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --check` 通过。本机 JAR 的 SHA-256 为 `0b81476c62748c9fa9417b60cf2a859750a529d649fc101829e7b8c7b69fd1cc`，未发布。
- 对照 R3 基线审查 R4 涉及的 40 个路径，含新增文件、客户端分层与缓冲使用顺序、联调、测试和文档。修正遮挡与分叉衔接后未发现阻断问题。未进玩家世界，未在 Windows、整合包、第三方光影或车万女仆环境复测，未做人工听感与试玩验收。调整进度 19/24，下一项 [GF8-R5.1 综合自验](../plans/game-feel.md#gf8-r5-综合自验与审查)，人工验收仍留在 R6。

## GF8-R5 综合自验与审查

2026-12-27 · [GF8-R5.1～5](../plans/game-feel.md#gf8-r5-综合自验与审查) 以 `feature/game-feel` 的 `4378904` 和本地 R1～R4 为基线。仅作自动化验收和本地审查。首轮干净构建 990＋398 项通过，后续修复和最终结果单独记录。

### 独立服与画面复核

按[隔离联调指南](../../../common/development.md#转盘三端与重启测试)使用 `./scripts/gradle17 --offline -Ptrio -PtrioTest=<编号> -Ppair=<角色>` 加相应模式，服务端用 `runServer`，客户端用 `runClient`。每轮核对专用世界标记、回环 25566、简体中文配置和正常关闭记录。A、B 为出牌和接收席，C 为桌边路人。日志在本机 `.local/gf8r5/`，截图在 `run/trio/<角色>/automation-<编号>/screenshots/`，均不入包。

- `gf8r5rec01` 用 `-PtrioRecovery` 启动两次。v1 护盾样本及构造的 v2 样本可结算并重开为 v3。v3 转盘局重启保持局号 `92d1f8fc-82ec-4e40-9bcb-cc082974c0d7`、暂停点 1,149 毫秒和 13 张牌。接替后续到 21 张，旧操作者被拒绝，去重和拆桌通过。与 `4378904` 比较，房间 v8、四色牌 v21、斗地主 v5、存档与注册未改。兼容读写测试另覆盖四色牌桌 v3～v5、斗地主桌 v1～v3，未试跨协议混连。
- `gf8r5pair01Listen` 用 `-PtrioColors` 跑通双人整局，结算双方各记一局并原桌重开。两端公开计时一致。B 的 `DRAW.png` 与 `DRAW_NEXT.png` 对照正常手牌和自动摸牌时的灰化、进度条及无下投影按钮。服务端一次等满约 3,025 毫秒，一次按按钮在约 800 毫秒执行。
- `gf8r5eff01Effects`、`gf8r5check01Penalty` 分别通过 14、12 场功能断言。A 的选色盘未出现在 B、C，C 只看到牌背。双反弹 +8 从 A 到 B 再回 A，自动接受灰化，手动反制仍可辨牌。首轮找出两个需修复的问题，见下文。
- `gf8r5main01Storm` 通过 11 场。双 +8 局 `eaa2e904-c1aa-4f85-8254-437a93d47bc4` 在 2,018 毫秒发第一批，3,518 毫秒结束停针，4,518 毫秒命中再发，5,518 毫秒开放操作，目标 5→13→21 张，剩余 29,999 毫秒。三端各两次抽牌和落手、一次短雷声。威力 2、6、8 对照 `GF6_LOW_STRIKE.png`、`GF6_MIDDLE_STRIKE.png`、`GF6_HIGH_STRIKE.png`，C 能看到云和雷，天空未变暗，服务端无雨无雷。
- `gf8r5view01Storm` 加 `-PtrioWheelViews`、本机帧率与重载探针。C 进服后重载，B 入座后首转前重载，11 场沿用同一桌，没有拆桌事件或测试桌消失。核对 B 的 22 张停针及命中图实际尺寸，覆盖 854×480 至 1920×1080、4∶3、超宽、FOV 60／70／80／90、背后第三人称和低头 25°／38°。金色亮边与暖白色会随画面略变，纳入实际采到的颜色后两组 5×7 字模各视角均匹配 70/70。手牌和威力可读，第三人称远景字小。
- `gf8r5score01Crown` 报单、补回、末手与落冠 6 场通过，A 两次提前返回分别走按钮和 Esc。A／B／C 分别实测 55.7～56.4、28.8～29.0、19.5～19.6 帧每秒，申请和启动声音数一致。A 的末次落桌重拍早于本机胜负提示 53～110 毫秒。对照三端 `GF7_CLEAR_RIBBONS.png`，C 只见公共庆典。
- `gf8r5maid01` 用 `-PwithMaid`、`.local/gf8r5/compat/{maid,probe}.gradle`，A、小雪、小夏和普通电脑完成一局，原桌留座重开，v5 暂停副本席位、手牌与人员一致，战绩未写入。首局 `8dd2f1e8-cf85-46b6-a0e1-d1fee41dc823` 的 `maid-room-0-0.png`、`maid-live-selected.png`、`maid-score.png` 中两位头像对应一致，电脑显示“僵尸”。首轮无女仆的临时探针在帧末画字未录到画面，改在界面绘制后用不存在的 UUID 调实际头像入口，`R5_missing_entity.png` 显示“女仆”。女仆模组自带的首次赠书掉落表 `grant_book_on_first_join` 仍报告解析错误，未阻断联动。测试驱动缩短等待，不代表玩家操作耗时或阶段 9 的实机复看。
- `gf8r5mix01` 用 `-I .local/gf8r5/compat/mix6.gradle`，不加载女仆。四色牌和斗地主各一局单人加电脑、一局两人加电脑。四局私牌与席位一致。两款游戏各验证一次 B 掉线、5 秒后托管、重新入座收回原席。结算后电脑退出，排行榜空白。测试驱动加速时钟，`start1.png`、`managed1.png`、`start3.png`、`managed3.png` 用于在座与托管对照，`end*.png` 可能早于动画结束，不用来验收结算面板。
- `gf8r5hand01Feel` 核对选中、取消、误点、双击及提交等待。A 只收到一次成功回执，B、C 均为零。C 连续五局私人通道零包，原桌重开后无权、取消、超距、接替、归位和清空通过。

### R5 问题与复测

- 近席反制时 `GF5_ACCEPT_SELECTED.png` 的按钮遮住桌面 MAX 下半，顶部提示完整。用实测眼高、桌距、427×240 GUI 和 FOV 70 对提交的字模做投影，旧版下沿 130.53（初次复现取整到 10°），进入按钮区。将席前牌心抬高 0.08 格，悬停、转移、反弹与影子共用锚点。扩测时还发现大俯角传递及反弹的金属扣会越过 1.75 格上界，限高改为取数字与扣面中更高的顶边。补入近席悬停最低点和 70°、89° 回归。隔离 Java 17 跑惩罚模型 23 项及额外 19 个俯角、四个方位、各动作 101 个进度点通过。
- `gf8r5check01Penalty` 重载后 C 首次摸二，甩风和收紧分别比请求晚 639、344 毫秒，重拍延迟为零。同期无 OpenAL 报错。`gf8r5eff01Effects` C 的首个反转同样倒序，甩风、反转分别晚 1,609、1,312 毫秒。两个用例最终都启动了全部请求，不能据此认定 R3 首轮截止时漏两声的原因。原先只有发牌和重拍预加载，改为让原版预加载随包 46 段四色牌短音效，不改音源、音量、路由、斗地主或服务器时钟。清单测试逐项核对，Penalty 驱动加查每次甩风和重拍的数量与实际启动先后。
- `gf8r5check02Penalty` 用同一驱动加头像探针重跑 12 场。A、B、C 的 36 份请求与启动明细全部一致，最大延迟均为 1 毫秒。C 首个摸二的甩风、重拍、收紧分别在本机 48,930、49,129、49,232 毫秒启动，与各自请求同毫秒。自动接受等 3,002 毫秒，主动提前接受等 399 毫秒。A 的 `GF5_ACCEPT_SELECTED.png` 已能完整看见 MAX，`GF5_EARLY_SELECTED.png` 灰化且可点击接受。对照反弹、传递与 C 的两次回弹落点，未见断层。未装女仆时再次用虚拟 UUID 验证“女仆”回退。
- `gf8r5eff02Effects` 重跑 14 场含真实选色超时和两次末手。三端 42 份明细一致，最大延迟均为 1 毫秒。C 首个反转的甩风、重拍和反转分别于本机 46,279、46,513、46,582 毫秒启动，三者请求到启动均为零毫秒。
- `gf8r5mute01Listen` 仅修改隔离目录内的音量设置。A 关闭玩家声并用空事件覆盖 `draw`，仅启动 47 次方块声且无 `draw`。B 关闭方块声，仅启动 11 次玩家声。两端完成同局。资源解析探针检查默认、替换及撤销，能发声的事件数 46→44→46，含故意缺失一段、静音一段以及重拍替换。用 `PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --check` 复核音源和清单，另加 `--game doudizhu` 复核斗地主。
- OpenAL 的 `Stop: Invalid name parameter.` 在首轮 Effects C 和 Feel C 的进服重载，以及 11 组镜头 B 的退出时再次出现。Feel C 报错后首个甩风延迟仅 1 毫秒，日志中 152 次声源启动均为公共声。三次均能完成、保存及正常退出。未发现本项目生产代码在对应时间主动重载或停止全局音频。不能据此判定底层错误或历史测试桌消失的根因，也不宣称解决。启动数据取 Forge 的播放请求和声源启动事件，不包含扬声器延迟。
- `gf8r5pair02Listen` 修复后双人整局重跑，3,027 毫秒自动摸牌和 1,000 毫秒手动点击均通过，双方各记一局、原桌重开。A、B 声源最大延迟均为 1 毫秒。
- `gf8r5cards01Flight` 追加正常开局、倒序五张、四张同点、三张、背向对子、单张、单摸和接受 12 张，共 8 场。三端 24 份声音明细一致，甩风、轻拍、最终重拍与整批收尾符合预期。随后 5 场转盘与管理回归通过，C 13 场私人通道零包。

### 构建、开销与验收边界

- 两轮 `./scripts/gradle17 --offline clean build --rerun-tasks --continue`，修复后根工程 992 项、engine 398 项，零失败、零跳过。`python3 -B scripts/assets/test_verify_jar.py` 通过 8 项，`python3 -B scripts/assets/verify_jar.py` 核对 704 类、237 份资源和 229 对中英文键。仅本地 `build/libs/pekora_game_plat-0.1.0-SNAPSHOT.jar`，2,215,966 字节，SHA-256 `c33910abd11c42cabcb49b0e6fb448ec4f35415be1f34e8faa432708ecbbd3eb`，无联调类。
- 干净构建后用本机 `.local/gf8r5/finalbench/` 的 `freeze.py`、`run.sh` 复跑三个 Java 17 进程，各预热 2,200 次、采样 2,000 次。1／2／4／8 桌的线程 CPU 耗时 P95 中位数，落冠 10／18／30／40 微秒，满威力落雷 41／77／97／138 微秒，持云 13／26／34／51 微秒。8 桌落雷 17,928 个顶点，至多两桌完整装饰。对照 6、12、30、60、144 Hz，落冠和首次罚摸最多晚 26、16 毫秒，均在一帧内。只测投影和几何提交，不代表 GPU 或整世界帧耗时。
- 额外检查 1,050 组起音时序。按本机 Forge 启动记录与项目原始 OGG 离线估算转盘闪电和落冠混音，未见削波，另测最多 7 声同时响起及连锁重音，最保守幅值上界 −5.18 dBFS。未混入原版或其他模组声音，未验收实际听感。
- 两次重启进程及 14 轮客户端联调合计 16 次独立服启停、36 次客户端启动，均正常退出。保留 1,680 张截图，逐份核对文件、抽查画面，267 份声音请求与启动计数表相符。未进入常驻世界，未做 Windows 试玩、第三方光影、完整整合包、实服或玩家主观验收。

### R5.5 本地审查

自验通过后，按 Bugbot 模式对照 `main` 的 `91ee17e` 检查分支与工作区，重点复查 `4378904` 后的 103 个已跟踪改动与 15 个新增文件。核对局外管理授权与接替失效、私牌隔离、自动提示与按钮命中、动画队列压缩、连锁发牌、揭晓时点、搭扣与云雷几何、可选女仆和声音路由。新增 7 个生产类已入包，8 个新增测试类的 27 项测试均执行。相较 `4378904`，音效清单仅扩展四色牌预加载，没有变更 OGG。未发现新的功能缺陷或阻断 R6 的回归。

`git diff main --check`、`git diff HEAD --check`、未跟踪文件空白检查、文档新增链接和试玩同步范围复核通过。音效导出脚本仅保留在 Mac 源仓库，Windows 开发副本沿用已生成资源。未提交、推送、发布或更新共享副本。[调整任务](../plans/game-feel.md#gf8-试玩调整六组计划)累计 24/24，GF8.6 仍待 [R6 玩家验收](../plans/game-feel.md#gf8-r6-最终人工验收)。

## GF8-R6 最终人工验收

2026-12-27 18:45 · 按[最终试玩清单](../plans/game-feel.md#gf8-r6-最终人工验收)用 `./scripts/gradle17 --offline -Pplay -PwithMaid runClient` 启动简体中文单客户端。运行快照的 704 个类与 R5 构建一致，已确认车万女仆加载、Dev 进入 Playground。女仆首次赠书掉落表仍提示解析错误，未阻止进入世界。此次启动未改变 GF8.6 和阶段 9 的验收状态。

2026-12-27 18:59 · 玩家反馈三项问题。四色牌结算希望去掉女仆名字后的「（女仆）」，选色盘选择不同颜色后动作相似，闪电规模和细节不足且传递后天气明显变淡。已通过客户端菜单退出，日志确认 18:59:53 所有维度保存完成。退出时出现一条 OpenAL 停止声音报错，留待 R7 回归复查。

玩家确认[四种独立动作、持续雷暴与混合制作方案](../decisions.md#gf8-r7-结算名变色与雷暴)，四张图仅作美术参考。后续按 [GF8-R7 三组计划](../plans/game-feel.md#gf8-r7-三组计划)处理，GF8.6 保持待验收。

## GF8-R7.1 结算与变色

2026-12-27 · [第一组 6 项](../plans/game-feel.md#第一组-结算与变色)开发、隔离自验与复查通过。R7 共 1/3 组、6/18 项，GF8.6 仍待第三组最终人工验收。首轮推送与本组分开，`feature/game-feel` 在开发前已审查并推送至 `e9fdeef`，本组改动保留本地。

### 第一组验证记录

- **结算与头像**　使用专用 `gf8r71maid01` 世界和本机临时驱动。分别运行 `bash .local/gf8r71/compat/run.sh server`、`a`、`verify`，带 `-PwithMaid`。TableA、两名女仆和普通电脑完成一局并原桌再开。按 UUID 核对小雪、小夏的准备、局中和真实结算行。对照 `run/trio/a/automation-gf8r71maid01/screenshots/` 的 `maid-room-0-0.png`、`maid-hand-0-0.png`、`maid-score.png`、`maid-result-0.png` 与 `maid-room-0-1.png`，女仆原名与头像一致，僵尸显示物种名并获冠。另用不存在的 UUID 验证 `R71_missing_entity.png` 中头像单独回退。长名、与电脑同名、原名自带括号由行数据及布局测试覆盖。车万女仆在未装 Patchouli 的实例出现 `patchouli:guide_book` 战利品表错误，本局、结算和续局仍通过。未修改其他模组。
- **素材与动作**　[制作与重载](../assets/feedback.md#四色变色素材)。`python3 -B scripts/assets/blockbench_effect.py --check` 核对 26 个方块，`.local/gf8r71/blender/bin/python -B scripts/assets/bloom_atlas.py --check` 核对 64 帧。去除渲染日期和耗时元数据前后，解压图像数据相同。实际图集逐格有透明和可见像素。FrameSheet、CuboidModel 与 BloomAssets 测试覆盖行列、边缘采样、面朝向、损坏单项回退、换包和还原。独立服客户端初次加载及 C 端资源重载后均取到图集与麦穗。
- **个人与公开状态**　`./scripts/gradle17 --offline :test --tests 'dev.gameplat.common.client.colorcards.*' --tests 'dev.gameplat.common.client.effect.*' --rerun-tasks` 最终 474 项通过。悬停、提交、250 毫秒收尾、暂停、拒绝、超时、换令牌、断线与跨席更新均在本机处理。服务端确认后沿用公开帧 800 毫秒。对不含颜色的顶点轨迹比较全素材、单项缺失及两项缺失。单独取样爆燃反弹、麦穗先后起伏、水滴撞击与双波纹、藤蔓节点和末端开花。
- **无女仆三端**　按[本机三人测试](../../../common/development.md#本机三人联机测试)以 `./scripts/gradle17 --offline -Ptrio -PtrioWheel -PtrioTest=gf8r71w01Effects -Ppair=server runServer` 启动，再按 c、b、a 顺序分别替换为 `-Ppair=c runClient` 等。修正叶片后用全新编号 `gf8r71w02Effects` 复测。两轮各通过 15 个场景。A 出牌、B 邻座、C 路人。确认改色蓝、同色红、手选绿、摸四黄和悬停蓝后超时选绿，另验反转、跳过、清空 0～5 张、末手万能及清空获胜。每端每轮 5 次资源核对和 15 张早中晚截图，见 `run/trio/<角色>/automation-gf8r71w02Effects/screenshots/GF4_*_BLOOM*.png`。A 和 B 的固定视角相隔 90 度。检查个人预览和点击收尾只出现在 A，C 每局私人通道 0 包。各实例仅使用回环 25566 和新测试目录，客户端退出后均用 `stop` 正常停服。
- **声音**　`PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --check` 通过，附加 `--game doudizhu` 也通过，共 50＋4 段。两轮三端共 90 组请求与实际起播计数一致。试选声仅本人，公共声按最终颜色选取，无旧键叠播。动作辨识以不含音频的实机截图和无颜色的轨迹采样检查，实际人耳体验留至第三组。
- **复查与修正**　初次满牌堆和缺图组合采样发现麦浪超出原预算，调整为两排各五穗，只点亮起伏中的穗尖。复查发现叶片出现时已展开且根部滑动，改为藤蔓抵达固定节点后再生长，并增加逐毫秒采样。复查图集切换前后顶点缓冲、客户端注册、牌局隔离与资源归属，未发现剩余阻塞问题。离线干净构建 `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过，根工程 1019 项、引擎 398 项，合计 1417 项，零失败、错误和跳过。`python3 -B scripts/assets/test_verify_jar.py` 8 项通过，`python3 -B scripts/assets/verify_jar.py` 核实 720 个类、243 份资源、229 对语言键。发行包排除测试驱动、源模型和制作脚本。斗地主仅做自动回归与音效校验。未发布候选、未进入玩家世界。

## GF8-R7.2 持续雷暴与落雷

2026-12-27 · [第二组 7 项](../plans/game-feel.md#第二组-持续雷暴与落雷)。本机基线为 `feature/game-feel` 的 `e9fdeef` 加第一组的 66 个本地文件。本组沿用原 25% 命中和发牌次序，未改引擎规则、协议或存档。只用简体中文专用自动化世界，不进入玩家世界。

### 实现与检查

- **2.1、2.7**　按公开威力维持 45%、52%、60%、68%、76%、83%、90% 七档天色。天气、临时蓄电和命中闪光分别采样。未中后仅威力数字立刻切换，云体和常驻天色平滑增档，等待和传递保持。只有目击本局落雷才保留 1750 毫秒的退场，轻风增益跟随天色。StormSkyTest 逐段核对判定前两种结果一致、满级未中、换向传递、长等待、新召唤覆盖、晚采样、邻桌、换席、暂停及绑定失效。LocalLoopTest 检查本机相对声源、增益和停止。
- **2.2、2.3**　[资源与回退](../assets/feedback.md#雷暴素材)按层独立。远近层以 103 和 41 秒错速环绕，+5 起卷出风眼，+8 时直径约 48 格。不修改原世界时间、雨量、雷击或光照。通用 EffectFrame 同步单帧内的天空、桌面和 HUD，RibbonSection 供高低空雷芯与外晕共享折线截面，FlowMaterial 管理可选的流动材质。公共效果层不读取牌局、席位或判定结果。
- **2.4、2.5**　按物理椅位与传递方向定位低云、云影、尾弧和雷尖。近远两套外壳预计算可见面。四种桌向、稀疏椅位、过渡中的尺寸、剔除边界、转角、暂停、牌托避让、先画亮芯再画光晕均有几何或投影回归。低云和风眼共用 StrikePulse。主雷之后，+5～7 复闪一次，+8 复闪两次，不重复播放雷声。旧护盾截停在盾面，不贯通高空。双 +8 仍只激起一次落点电环。
- **2.6**　牌序、跳过、双人追加、护盾、反转、普通罚摸反制由原规则和客户端回归覆盖。独立服另核对 +0、两批发牌、未中、封顶及普通惩罚衔接。驱动在命中局的操作开放后继续观测 1.9 秒再报告，不改服务器倒计时。

### 隔离验证

按[转盘三端与重启测试](../../../common/development.md#转盘三端与重启测试)使用 `./scripts/gradle17 --offline -Ptrio -PtrioWheel -PtrioTest=<用例> -Ppair=<角色> runServer`，三个客户端改用 `runClient`。仅连接本机回环 25566。每轮 11 个场景、33 份声音记录，A 和 B 各 93 张截图、C 87 张。A、B 在座，C 重载资源并只看公共桌面，每轮 11 局私人通道均为零包。三端都只听一次双 +8 短雷。召唤时 A、B 各启动一条轻风，C 没有轻风。各轮客户端均正常退出，独立服均已用 `stop` 保存关闭。

| 用例 | 环境与观察 | 在座两端落雷至天空恢复 |
| --- | --- | --- |
| `gf8r72main01Storm` | 日间初版 11/11。对照后减轻弱档冷雾和遮云，拉开 +6 与 +8 的风眼明暗，收窄满级主雷亮芯 | 1747～1768 毫秒 |
| `gf8r72fallback01Storm` | 雨夜 11/11。只在这次专用目录使用临时 Gradle 初始化脚本。粒子最少，A 注入无法编译的片元程序，B 注入三张损坏的 PNG，分别降级至标准材质和程序几何。C 保持原版雨夜。服务端从 16000 到 19279，经过 3279 刻，始终下雨、无雷暴 | 1752～1769 毫秒 |
| `gf8r72main02Storm` | 日间调校版 11/11。三端 33 次材质记录均有增强程序与三张贴图。三端合计 4643 次天空采样。+2、+6、+8 单独过渡依次为 2000、1999、2001 毫秒 | 1754～1764 毫秒 |

调校版双 +8 的第一批、传云、判定和开放操作分别记录为 2022、3522、4522、5521 毫秒。目标手牌 5→13→21，操作开放时余 30000 毫秒。服务端在判定时结算数量，客户端仍先显示落雷再展示第二批。三轮未中保持值一致，+2→+3 为 52%，+4→+5 为 68%，+8 仍为 90%。本机日志在 `.local/gf8r72/`，逐帧记录见 `SKY`、`SAMPLE`、`AUDIO`、`CLOCK`。截图在 `run/trio/<角色>/automation-<用例>/screenshots/`，可按相同机位对照 `GF6_LOW_CHARGE_LATE`、`GF6_MIDDLE_CHARGE_LATE`、`GF6_HIGH_CHARGE_LATE`、`GF6_HIGH_MAIN` 和 `GF6_HIGH_RECOVERY`。

### 构建与复查

[7/7 项](../plans/game-feel.md#第二组-持续雷暴与落雷)完成本组开发与自验。累计 2/3 组、13/18 项。未提交、未推送，GF8.6 保持待验收。

- 先用 `./scripts/gradle17 --offline :test` 定向检查四色牌客户端、通用效果和 TableSeatsTest。组末 `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过，根工程 1036、引擎 398，合计 1434 项，失败、错误与跳过均为零。保留既有 Gradle 弃用提示。
- `python3 -B scripts/assets/test_verify_jar.py` 8 项及 `python3 -B scripts/assets/verify_jar.py` 通过。JAR 含 733 个类、250 份资源、229 对中英文键，包含全部雷暴运行素材，无联调驱动或制作源文件。按[素材说明](../assets/feedback.md#雷暴素材)核过三张程序贴图、四色牌 51 段声音和斗地主 4 段声音。改动资源逐个与包内字节对照，核对 Windows 同步清单、文档链接和空白。
- 复查覆盖本组代码、新增文件、着色器、素材、驱动、测试和文档。修正慢帧下不同绘制层可能错过同一次复闪的问题。增强材质在重载时校验链接状态、JSON 的缓冲区宽度和 GLSL 实际类型。雨夜故障注入验证了编译失败及缺图路径，最终日间复跑验证正常着色器与重载。未单独注入只改 GLSL 参数类型的第三方资源包。
- 席位定位、邻桌和暂停清理含自动测试，本组实机只用两个真人客户端席位和一个路人。极端卡顿若跳过整个落雷片段，按原有追帧规则直接对齐当前牌桌，不补播雷声和天气退场。未做人工体验、音量切换时的实机听感、Windows 或第三方光影验证。下一步从 [GF8-R7.3.1](../plans/game-feel.md#第三组-综合回归与最终验收) 开始，混合席位、重连、机位和性能按第三组统一复核。

## GF8-R7.2 自然雷暴调整

2026-12-27 · 按[新版决定](../decisions.md#gf8-r7-结算名变色与雷暴)重调同一组，覆盖上面的风眼方案。[七项编号](../plans/game-feel.md#第二组-持续雷暴与落雷)沿用原计划，R7 累计 13/18。未改规则、协议或时限，未动玩家世界。

### 画面与节奏

- 以两层无缝灰蓝积雨云替换旋涡、云间横向放电与光斑贴图。按昼夜和原有雨势调色，远云和近层碎云相位独立，增档、转头和换座不重置。开启原版云时按云底高度投影并保留近景深度。贴近云层或使用独立透明缓冲时沿用天空阶段绘制。
- 云团留在目标椅位上方。按公开威力从约 1.4 格增至 2.2 格，内部缓慢明暗变化，传递时云尾稍慢。小雷云和金色数字跟随左上角头像，传递途中暂隐，落定后才显示。取消世界威力牌。
- 细白雷道沿同一条路径完成先导、主雷与复闪，云腹、牌背和席前跟随同一脉冲。移除电环和飞散牌角。转盘 +8 紧接满威力落雷时收短雷声、减弱反光。
- 贴图、图标、重载和降级见[雷暴素材](../assets/feedback.md#雷暴素材)。在本机带 NumPy 的制作环境中执行 `python -B scripts/assets/storm_sky.py --check`，两张全景和头像图标与生成结果逐字节一致。

### 隔离联调与图像复查

按[三端脚本](../../../common/development.md#转盘三端与重启测试)在全新专用目录执行 `./scripts/gradle17 --offline -Ptrio -PtrioWheel -PtrioTest=<用例> -Ppair=<角色> runServer/runClient`。仅本机回环 25566，简体中文，A 和 B 入座，C 为路人。每端上限 30 帧，原图 1708×960。雨夜一轮另以 `-I .local/gf8r72/fallback.gradle` 在隔离目录注入异常资源及雨夜初始状态，不随项目发布。

- `gf8r72natural01Storm` 在转盘 +4 后中止。前台 B 端开放操作时可能触发本人手牌悬停声。修正测试驱动，仅允许 B 在有本人操作时请求该声音，声源仍要匹配合法请求和个人通道，C 不放开。首轮也发现原版亮云盖在雷暴之前，调整了绘制阶段。
- `gf8r72natural02Storm` 三端 11 场逻辑通过，截图发现受击者的透明映光写入深度，主雷时短暂遮住远云。将映光放在亮芯之后，与柔边一起使用不写深度的材质，加回归测试。另抬高云底约 0.29 格避让名字，收薄云瓣边缘，修复映光下沿穿入桌布。
- `gf8r72natural03Storm` 日间最终版 11/11。三端共 4635 次天空帧采样，增强着色器和两张天空贴图均有效。+2、+6、+8 单独过渡为 2000、2001、2001 毫秒。两名玩家的 12 次恢复为 1754～1771 毫秒。受击者的主雷和复闪保留天空细节。双 +8 第一批、传云、判定、开放操作分别为 2015、3515、4515、5514 毫秒，手牌 5→13→21 张，开放时仍有 30000 毫秒。
- `gf8r72fallback02Storm` 雨夜 11/11。三端设为最少粒子，A 的片元程序故意编译失败，切回原版材质。B 的两张全景故意损坏，切回程序几何。C 的原版雨夜不受影响。三端共 4666 个天空帧采样，恢复 1746～1768 毫秒。服务端从 16000 走到 18276，经过 2276 刻，停服确认仍下雨、无原版雷暴，`END intact=true`。
- 日间及雨夜均核对未中后 2→3、4→5 与 8→8 的持云强度 52%、68%、90%，传递过程没有回落，判定前无主雷闪光。双 +8 均为两批抽牌、两批落手、一次短雷声。C 端全程 0 个私人通道包、无风声，资源重载完成。
- `gf8r72natural04Storm` 补拍日间邻座前台视角，启动顺序 server、c、b、a。11/11，三端合计 4641 次天空采样，恢复 1747～1765 毫秒。A 端同机位对照 +2、+6、+8 的手牌、头顶云和头像。刻意抬头看邻座时本人的手牌会挡住雷道下段，另用上一轮无手牌遮挡的 A 端核对完整落点。受击者正常坐姿下落点在牌托上方。各轮客户端已退出，服务端正常保存停服。

### 本轮复查

- Java 17 下离线执行 `./scripts/gradle17 --offline :test --tests 'dev.gameplat.common.client.colorcards.*' --tests 'dev.gameplat.common.client.effect.*' --tests 'dev.gameplat.common.world.table.TableSeatsTest'`，495 项通过。覆盖云层深度和纹理接缝、相位连续、命中前一致性、名字上方留空、视角与桌布边界、映光分层、旧护盾、传递方向及复闪次数。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过。根工程 1037、引擎 398，合计 1435，零失败、零跳过。运行 `python3 -B scripts/assets/test_verify_jar.py` 的 8 项测试和 `python3 -B scripts/assets/verify_jar.py` 均通过。产物含 734 个类、252 份资源、229 对中英文键。两张天空全景及过滤设置、头像雷云、标准材质与增强着色器都在包内，无旧旋涡与光斑贴图、联调类、测试素材或制作脚本。
- 核对新增及修改文件、素材导出、注释、文档链接和 Windows 同步输入清单，运行 `git diff HEAD --check`。本机原图在 `run/trio/<角色>/automation-<用例>/screenshots/`。A 端对照 `GF6_LOW_CHARGE_LATE.png`、`GF6_MIDDLE_CHARGE_LATE.png`、`GF6_HIGH_CHARGE_LATE.png`、`GF6_HIGH_MAIN.png`。B 端对照 `GF6_HIGH_CHARGE_LATE.png` 与 `GF6_HIGH_MAIN.png`，C 端看同一时点的公共云团。精选原图在 `.local/gf8r72/natural/screens/`，不进入项目资源。
- 三端为两个自动入座客户端和一个路人。桌上实机未叠加女仆、普通电脑、第三方光影或整合包，也未在 Windows 复测。帧采样用于核对状态与节奏，性能对照和最终人工体验留给 [GF8-R7.3](../plans/game-feel.md#第三组-综合回归与最终验收)。本轮未提交或推送，未同步共享副本。

## GF8-R7.2 分档雷暴与云内闪电

2026-12-27 · 按同机位 +2、+6、+8 示意图再调第二组。只影响客户端表现，保持规则、公开状态、协议、服务端天气与音频范围。接续前一轮 1435 项回归，GF8-R7.3 和人工复验另计。

### 云体、短闪与可见范围

- 远云沿同一方位移动，起始档叠加较亮的蓝灰天光，中档收起亮层，满档加深低空碎云。传递、未中和升档都不重置云层相位。云间亮斑与横向细丝夹在两层之间，只在持续雷暴内取样，无法预判结果，不触发雷声或发牌。
- 用四个离线体积样本生成 768×768 的 RGBA 图集。运行时绘制五片有纵深的透明积云，云顶、云腹和云絮错开漂动。云底沿用实际椅位、传递轨迹和落雷起点。从观察者正上方通过时逐步转向座位切线。素材和回退方式见[美术清单](../assets/feedback.md#雷暴素材)。
- 头顶云、席前云影、云层细闪和天色只跟随本桌入座玩家。附近路人和邻桌看不到这些效果，仍能看到真正落雷与公开发牌。没有增发私人通道数据。公共桌面仍公开规则所需的信息。
- 本机回环 25566，按 `./scripts/gradle17 --offline -Ptrio -PtrioWheel -PtrioTest=<用例> -Ppair=<角色> runServer` 启动独立服，三客户端用相同用例名和 `runClient`，均为简体中文。A 旁座、B 受击、C 路人。用 `server,c,b,a` 让 A 前台，反序启动最后两端让 B 前台。每轮各用新世界，正常退出后用 `stop` 保存。
- `gf8r72billow01Storm`、`gf8r72billow02Storm` 的三端状态检查通过，但截图显示头顶云缺失。定位到 1.20.1 天气阶段 ModelView 已含相机旋转，去掉重复变换并增加两阶段同投影测试。临时定位输出已移除。`gf8r72billow03Storm` 三端 11/11，实机确认云心落在名字上方。对照参考图继续弱化低档方块云、云腹亮边和细闪的直线感。

### 实机联调与截图

- `gf8r72billow04Storm` 日间，A 在前台。11/11，三端 4707 次天空采样，12 次恢复为 1730～1771 毫秒。+2、+6、+8 单独闪电均为 2000 毫秒。双 +8 的第一批、传云、判定、开放操作分别为 2034、3534、4534、5534 毫秒，手牌 5→13→21 张。A 端同机位对照 `GF6_LOW_CHARGE_LATE.png`、`GF6_MIDDLE_IN_CLOUD.png` 和 `GF6_HIGH_IN_CLOUD.png`，C 端对照 `GF6_HIGH_IN_CLOUD.png` 和 `GF6_HIGH_MAIN.png`。路人只见实际落雷。
- `gf8r72billow05Storm` 日间，最后启动 B。11/11，4726 次天空采样，恢复 1731～1770 毫秒。单独闪电 1999、1999、2001 毫秒。B 端 `GF6_ZERO_IN_CLOUD.png`、`GF6_ZERO_MAIN.png` 和 `GF6_ZERO_LIGHTNING_DRAW.png` 对照头像数字、主雷在牌托上方和后续 +8 发牌。后段截图没有操作面板，另用 A 端 `GF6_HIGH_MAIN.png` 核对完整雷道与落点。
- `gf8r72fallback03Storm` 在全程雨夜、最少粒子下运行 11/11。停服为 `END intact=true`，但 A 图显示先绘制的雨丝被天空部分遮蔽。天气阶段按降水强度减少云层不透明度，天空阶段和晴天保持原值。回归测试覆盖无雨、半雨、满雨与退场。
- `gf8r72fallback04Storm` 加载隔离脚本 `-I .local/gf8r72/fallback.gradle` 复测 11/11。三端 4721 次天空采样，恢复 1732～1770 毫秒。最少粒子，A 故意破坏 GLSL 编译，原版材质仍见柔边积云、细闪和雨丝，局部会透出原版方云。B 损坏远云、碎云和头顶图集，体素云、头像数字与落雷保留。C 保留原世界雨夜。游戏时钟从 16000 正常经过 2356 刻，停服时 `END intact=true`，仍降雨，无原版雷暴。故障资源包和临时脚本均留在隔离目录。
- 上述复测同时核对未中后 2→3、4→5、8→8 的持云强度 52%、68%、90%，双 +8 两次发牌与一次短雷声。每轮 C 端 11 场私人通道数据包均为 0，不启动环境风。另断言本桌与偏移 6 格的不同桌心不共享头顶云。未搭建两桌同时行牌。

### 本轮构建和复查

- `./scripts/gradle17 --offline :test --tests 'dev.gameplat.common.client.colorcards.*' --tests 'dev.gameplat.common.client.effect.*' --tests 'dev.gameplat.common.world.table.TableSeatsTest'` 506 项通过。覆盖两阶段相机投影、顶点与亮度变化、正上方传云、短闪形状与间隔、无云旁观视角、无效贴图和雨雪透射。用项目本机 NumPy 环境运行 `python3 -B scripts/assets/storm_sky.py --check`，积云、远云、碎云和头像四张 PNG 逐字节一致。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 干净构建通过。根工程 1048、引擎 398，合计 1446，零失败、零跳过。`python3 -B scripts/assets/test_verify_jar.py` 8 项通过，`python3 -B scripts/assets/verify_jar.py` 核对 741 个类、254 份资源和 229 对中英文键。改动资源和包内内容逐字节一致，未打包三端驱动或制作脚本。核对 `git diff HEAD --check`、新增文件、文档链接、Windows 同步输入清单及任务计数。
- 截图保留在本机 `run/trio/<角色>/automation-<用例>/screenshots/`，挑选的原图另存于 `.local/gf8r72/billow/screens/`，未修改画面。三端及独立服已正常关闭。未进入用户世界、未测 Windows、第三方光影和整合包，未做帧率对比。本轮两名真人席由测试客户端控制，没有额外放置女仆或电脑。GF8-R7 仍为 13/18，第三组综合回归和人工体验待安排。未提交、未推送、未同步共享副本。

## 原桌八席

2026-12-27 · 依[八人扩容决定](../decisions.md#八人扩容)沿用 3×3 桌，四边正中及四角共八席。四角椅与乘坐者朝向桌心。旧椅号、牌组、每人七张、倒计时和胜负规则不变。只摆正座时沿用原房间行数，角席出现后按绕桌顺序显示。发牌按人数压缩逐张间隔，八人总时长约 1.87 秒。

- 基线为 `feature/game-feel` 的 `e9fdeef` 与本地 R7.1、R7.2。桌椅、规则同步及桌面投影分别实现，统一接入房间、界面和协议。房间 v9、四色牌 v22、斗地主 v5。角位胜利光带、跳过章、罚牌冲击环和跨空椅传云都复查了边界。桌椅重导出检查在 `scripts/assets` 下执行 `python3 -B -m furniture.export --check`。
- `./scripts/gradle17 --offline :engine:test` 筛选 Round、Room、随机验收及游戏注册，`:test` 筛选八席同步、世界、房间、头像、四色牌和协议，合计 87＋747 项通过。5～8 人每档 256 局共 1,024 局随机对局，其中 535 局触发回收。策略模拟另计 520 局。含八人保存恢复、跨角反制、转盘、快照隔离、结算和斗地主人数边界。
- 本机临时夹具 `./scripts/gradle17 --offline -I .local/eight/eight.gradle -Ptrio -PtrioTest=eightLive3 -PwithMaid -Ppair=server runServer`，就绪后同参改为 `-Ppair=a runClient`。两轮均实际摆放八椅，单一放置朝向得到八种朝向，TableA 坐 6 号角椅。先补齐七种不同电脑，再用车万女仆自动坐 4 号角椅加六台电脑。核对八席顺序、各七张、牌堆 67 张、私人手牌与存档。两轮通过并关闭，十张原图在 `run/trio/a/automation-eightLive3/screenshots/`。首次夹具加载失败后改用延迟任务配置，前轮测试相机角度偏移已修正。女仆模组可选 Patchouli 指南书缺失的日志仍在，不影响入座。
- 以上是一个自动客户端控制真人席的开局测试，未组织八台真人客户端，未由玩家验收。

## GF8-R7.3 综合回归

2026-12-27 · 八人桌实现完成并通知玩家后，在同一工作区复核 [R7.3 验收项](../plans/game-feel.md#第三组-综合回归与最终验收)。用例运行在 `run/trio/<角色>/automation-<用例名>/`，本机 `.local/eight/` 保留测试记录。使用 Java 17 和 `./scripts/gradle17 --offline -Ptrio -PtrioTest=<用例名> -Ppair=<角色>`，服务端 `runServer`，客户端 `runClient`。按[隔离联调指南](../../../common/development.md#转盘三端与重启测试)只绑定 127.0.0.1，使用简体中文。未进入玩家存档。

- 首轮 `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 完成 1,066＋400 项，零失败、错误或跳过。JAR 校验脚本 8 项全部通过。卡面 75 张、界面、桌椅、麦穗、声音、雷暴素材与变色图集均用制作脚本 `--check` 核对。Blender 沙箱内启动异常，使用相同本地环境独立执行图集复核通过。
- `gf8exp01Listen` 加 `-PtrioColors`。两人整局首次自动摸牌 3,036 毫秒，提前点击 1,000 毫秒，结算双方各记一局后原桌重开。两端分别捕获 63、59 个实际声源，最大启动延迟均为 1 毫秒。按模组原始声音、实际音高和衰减估算，未发现削波。此项不含玩家系统混音。
- `gf8exp01Effects` 加 `-PtrioWheel`。反转、跳过、四种独立变色、万能摸四、超时和清空收尾等 15 场通过。查看同机位火焰、麦穗、浪花与新芽。三端 45 组声音请求与起音一致。路人 15 场私人通道零包。C 端首次资源重载记录 OpenAL 的 `Stop: Invalid name parameter`，发生在第一场前，声源重新启动后均正常。
- `gf8exp01Penalty` 同模式。12 场通过，自动反转等待 3,003 毫秒，手动接受和提前点击分别为 349、350 毫秒。路人 12 场私人通道零包。
- `gf8exp01Storm` 同模式。11 场通过，三端 4,646 次采样。双 +8 从 5 张开始，2,030 毫秒记录 13 张，停留 1,500 毫秒后交给闪电，4,530 毫秒记录 21 张，5,530 毫秒才开放决策。+2、+6、+8 的单独过渡为 1,999、2,000、2,001 毫秒。两位参赛者的天气恢复耗时 1,740～1,770 毫秒，未中传给下一席仍保持 0.52、0.68、0.90 对应档位。路人 11 场私人通道零包，无雷云、天气或循环风声。
- 修正两处检查发现的问题。五人以上反制时，当前惩罚和选牌预览分别在圆心上下显示，托管标牌贴在头像上沿。另有风声请求早于测试驱动开始计数、声源却在计数窗口内启动。按声音实例核对两个在座端各出现 9 次风声，路人端为零。专用驱动把风声统计起点提前到上一场结束，逐场同时验证请求、起音和声道，不改正式音效。
- `gf8expviews01Storm` 加 `-PtrioWheelViews`，用 `.local/gf8/frames.gradle` 在本机统计整帧。11 组、22 张画面与目标分辨率一致，覆盖 854×480 至 1920×1080、4∶3、超宽、FOV 60/70/80/90、坐姿、第三人称和低头 25°、38°。限帧 60 时，B 端完整落雷场景的平均帧率分布从 R5 的 55.5～56.0 到本轮 55.6～56.1，中位数从 55.8 到 55.9。各场平均帧间隔的中位数分别为 17.932、17.886 毫秒，差异很小。
- 渲染线程 CPU 独立测量见本机 `.local/eight/bench/{r5,actual}/`。相同场景，1、2、4、8 张桌，预热后各 2,000 帧，取 3 个独立 JVM 的 P95 中位数。单桌与八桌的无特效耗时各保持 2、3 微秒，持云从 15、57 变为 2、4 微秒，满威力命中从 48、145 变为 27、60 微秒。额外桌子按局外视角绘制，含公共落雷，已取消局外雷云。这组数只度量桌面特效采样和几何提交前的 CPU 工作，不含界面、天空着色、驱动及 GPU，也不能据此推算不限帧性能。
- `eightEnd1` 在 `eightLive3` 的启动参数中换用 `-I .local/eight/end/eight.gradle`。同一台独立服同一张桌，真人席由自动客户端控制，先加七台电脑，再加一名女仆和六台电脑。只在测试世界推进决策时钟，两局都按正常对局规则完成，核对八条结果、一胜七负、不计入真人榜、电脑全部离席、真人和女仆坐骑不变。实机 1700×1040，GUI 567×347 双列与 425×260 单列都完整。女仆“小雪”无后缀，两种布局分别采到 97 帧、51 帧头像，未回退到占位符。截图见本机 `run/trio/a/automation-eightEnd1/screenshots/`。
- 对三端功能牌和雷暴实际播放记录按本模组音源离线估算，六条轨迹的最高峰值为 −15.71 dBFS，无过载样本。只覆盖本模组声音，音色与主观响度保留给 GF8.6。
- `gf8exp02Penalty` 复测 12 场，三端 36 组请求与起音一致。负向测试 `gf8r72fallback98Storm` 的第二场中，B 在决策开放后 32 毫秒内连续悬停，按既有规则触发快速划牌声。驱动仅认单次悬停，误报 `Wrong route riffle` 后停止。改为只有在本人可决策、已有悬停请求、声源走本地玩家通道时才接受，仍禁止路人收到。仅修改联调校验，保留原先 `GestureSoundsTest` 的 40 毫秒连续悬停覆盖。
- `gf8r72fallback99Storm` 通过。用 `-I .local/gf8r72/fallback.gradle` 启动夜雨测试世界，最少粒子，A 注入故障着色器，B 缺失云贴图，C 使用默认资源。11 场共 4,713 个样本，检查降级材质与实机画面，33 组请求与起音一致，C 的私人包、风声为零。复原耗时 1,730～1,768 毫秒，世界时间从 16,000 正常推进到 18,335，雨天及无雷状态保持。此次未再出现快速划牌手势。
- `gf8r5mix89` 加 `-I .local/gf8r5/compat/mix6.gradle`，不安装女仆。二人、四人四色牌各一局，三人斗地主两局，分别测试自动客户端加电脑及两端混合阵容。两端私牌与各自收件人一致。两款游戏各经历一次 B 掉线、托管、重连、归位，未坐回前保持托管。对照八份快照，四色牌 v4、斗地主 v2 的复原副本保持暂停，手牌、席位与电脑阵容一致。四局均正常结算，电脑清空，真人保留，未写入排行。
- `gf8expRestore01` 加 `-PtrioRecovery`，同一专用存档连续两次启动独立服。首次核对 v1、v2 旧局，转盘 5→13 张后暂停并 `stop`，重启同局 ID、13 张、已用 1,150 毫秒保持不变。继续后第二批发至 21 张，无重抽或重发。接替后旧操作者立即失权，回放去重、拆桌清理均通过。
- `gf8expmute01Listen` 加 `-PtrioColors`，仅使用专用客户端的游戏音量。A 关玩家声，53 次起音均为方块声，含 4 次公开摸牌。B 关方块声，11 次起音均为玩家声。原检查沿用了 R5 空事件资源包的预期，额外要求 A 摸牌无声。分开检查默认资源与空事件覆盖。
- `gf8expmute02Listen` 保留分类静音，在 A 加载 `file/GF8` 将 `color_cards.draw` 覆盖为空事件。A 仅启动 48 次方块声，其中 0 次摸牌，B 仅启动 11 次玩家声。两种配置均结算和重开。检查两次测试的音频请求和退出日志，未再出现首轮资源重载的 OpenAL 报错。
- 范围为 Mac、Java 17、MC 1.20.1 和 Forge 47.4.28，覆盖普通材质与增强材质、最少粒子、带女仆和不带女仆。未取得独立 GPU 用时，未验证 Windows、第三方光影、真实整合包或八台真人客户端并发。未变更常驻试玩配置、试玩副本、候选交付或面板服。玩家对八人节奏、遮挡和扬声器听感的判断仍待 GF8.6。

### 最终构建与审查

- 所有隔离客户端和独立服均已退出，回环端口空闲。再次运行 `./scripts/gradle17 --offline clean build --rerun-tasks --continue`，不带任何联调参数。根工程 1,066、引擎 400，失败、错误和跳过均为零。`python3 -B scripts/assets/test_verify_jar.py` 的 8 项通过，`python3 -B scripts/assets/verify_jar.py` 核对 744 个类、255 份资源、229 对语言键。未打包测试驱动、模型源文件或制作脚本。
- 本机构建 `pekora_game_plat-0.1.0-SNAPSHOT.jar` 的 SHA-256 为 `a5f6151cbf5969553de084965c20e0ddf0876cbfb552f42f304e5fec60d442c9`。当前非文档改动 197 个，文件校验清单 `.local/eight/verified.sha256` 的 SHA-256 为 `8075f57d31651f05068b6c35495ef86865415f6c362b47ad22d58dccfe8c5aa2`。未替换共享候选。
- 采用 Bugbot 检查方式在当前会话审查。核对从 `91ee17e` 起的分支差异与 `e9fdeef` 后本地 158 个跟踪文件、61 个新增文件，含资源、测试与文档。重点复查斜椅归属与跨角顺序、旧档和私人同步、电脑及女仆补位、密集头像与反制预览、天气与音频退出、联调误报修正和发布包隔离。检查 `git diff --check`、新增文档链接和 Windows 同步清单，不执行实际同步。结论为 Bugbot found no bugs。开发与自验 18/18 项完成，[GF8.6 玩家复验](../plans/game-feel.md#第三组-综合回归与最终验收)仍待进行。

## 八席界面与转盘复验

2026-12-27 · `feature/game-feel`，基线 `e9fdeef` 及上轮本地候选。复验不改变 R7 和 GF8.6 的计数。

- 准备面板只列在座成员，按椅位顺序显示。人数分母取此桌有效座椅掩码的置位数。收起后的准备提示同口径。斗地主保留三行。四色牌结算在所有宽度下都纵向显示 2～8 行。
- 出牌及快转 2 秒，减速 1 秒，全程保留扇区、数字和指针。服务端仍在第 2 秒同步格号，供客户端连续减速对准目标。第 3 秒才亮出结果并发第一批，4.5 秒收盘。若有闪电则 5.5 秒判定，6.5 秒开放操作。无闪电在收盘时直接开放操作。新增 `wheel_brake`，四色牌通道升至 v23，需两端同步升级。原先暂停在旋转中的旧局续转后也会经过减速阶段，已发牌的旧局不重发。
- 首轮 11 项断言仍按旧时间检查，改为分阶段检查快转、减速、停针和两批落牌。对转盘、界面和同步的定向复测通过 305＋24 项。覆盖不同椅位间隙下的 3/6、0～8 人布局、各格连续减速、暂停续接、音画同步和数据包边界。

### 独立服与画面对照

- 使用[本机三人联机测试](../../../common/development.md#转盘三端与重启测试)的隔离目录与回环端口 25566，语言为简体中文。各组命令均用 `./scripts/gradle17 --offline -Ptrio -PtrioTest=<用例> -Ppair=<角色>` 加各自参数和 `runServer` 或 `runClient`。本地用例清单 `.local/settle/spec.json`、日志 `.local/eight/`、截图 `run/trio/<角色>/automation-<用例>/screenshots/` 不进入模组。
- `eightEnd2` 使用 `-I .local/eight/end/eight.gradle -PwithMaid`。一名测试玩家在 6 号角椅上，准备界面实际显示一行、1/8。补齐七名电脑并结算，回房后女仆小雪坐上 4 号角椅，界面为两行、2/8。再补六名电脑完成第二局。两次结算均核对 567×347 和 425×260 两档 GUI，八行从上到下，返回按钮可用。小雪头像两档均未回退。两局用驱动推进决策时钟，没有模拟八台真人客户端。女仆模组的首次赠书表提示缺少 `patchouli:guide_book`，本轮入座和结算通过。
- `gf8ui01Storm` 使用 `-PtrioWheel`，11 个场景通过。对照三端音效请求和实际启动、目标席减速至亮格的连续截图及服务端日志。双 +8 用例在约 2.05、3.05、4.55、5.55、6.55 秒依次减速、发牌、传云、判定和开放操作。目标 5→13→21 张，下一回合首个采样剩余 29,999 毫秒。路人未收个人频道。
- `gf8ui01Listen` 使用 `-PtrioColors`，双端计时、结算及原桌重开通过。`gf8ui01Effects` 使用 `-PtrioWheel`，反转、跳过、变色与清场等 15 个场景通过。
- `gf8ui01Penalty` 使用 `-PtrioWheel`，叠罚、反弹、主动和自动接受等 12 个场景通过。三端的 15＋12＋11 个场景均核对客户端音效请求与启动计数，路人个人频道为零。
- `gf8r5mix90` 使用 `-I .local/gf8r5/compat/mix6.gradle`，不装女仆。四色牌与斗地主各两局，核对每局双方私牌范围、电脑退席和战绩隔离。各有一次断线、托管、接回。四色牌 v4 及斗地主 v2 暂停副本的座位、手牌和操作者一致。
- `gf8uiviews01Storm` 使用 `-PtrioWheel -PtrioWheelViews`，三端 11 局通过。核对 22 张指定落点与落雷截图的帧缓冲尺寸，覆盖 854×480 至 1920×1080、4∶3、超宽、FOV 60／70／80／90、俯仰及背后第三人称。抽看第一人称、小窗和超宽停针，盘心与手牌可辨。第三人称远景角色头顶会挡住下沿，盘心仍可见。本轮三端均限 30 FPS，B 端 11 场采样 28.8～29.1 FPS，中位 28.9，不同于上一轮 60 FPS 上限，不直接比较。
- `gf8uiRestore01` 使用 `-PtrioRecovery` 两次正常启动、存盘和停服。核对旧版 v1、v2 与新版重开。重启前后同一局停针已过 1,149 毫秒，手牌 13 张。恢复后第二批到 21 张，接替、拒绝旧操作、战绩去重、拆桌全部通过。

### 构建与交接

- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 通过 1,067＋400 项，零失败、错误、跳过。`python3 -B scripts/assets/test_verify_jar.py` 的 8 项测试通过，`python3 -B scripts/assets/verify_jar.py` 核对 744 个类、255 份资源、229 对中英文键。正式包内无联调驱动。JAR SHA-256 为 `3c0e875fe8ae82d49b9f0eeddee52fda6d279f7f4672712f094ad58f50f89a09`。
- 复核房间快照、椅位掩码、按钮边界、停针两侧的旋转与拨片声、分阶段发牌、协议及旧档。检查新增文件、资源归属、同步输入、链接与 `git diff HEAD --check`。本轮 223 个非文档改动的清单 `.local/eight/ui-verified.sha256` 的 SHA-256 为 `9830ac38540e79c62d9941b862eac4dee6ded6b3d230b6015ddf7dc21037ff52`。
- 隔离实例已关闭。确认 `run/play/options.txt` 为 `lang:zh_cn` 后执行 `./scripts/gradle17 --offline -Pplay -PwithMaid runClient`。22:40 已加载车万女仆模型，Dev 进入 Playground。女仆提示可另装帕秋莉手册。保留该会话供 GF8.6 体验，未标人工通过，未提交、推送或部署。

## 顶部当前牌与结算复验

2026-12-27 · 玩家确认上轮其余体验无问题。单客户端退出时 Playground 各维度完成存盘。基线为上轮 `e9fdeef` 及 245 项本地改动。按反馈调整：

- 顶部展示同桌同局的当前公开顶牌，等待和操作共用布局，组合逐张按落点更新，过牌保留。开局翻面前留空，转盘升起时靠右让位。资源包和回退绘制沿用桌面展示色。
- 去掉结算过渡中提前绘制的独立按钮，随面板淡入并按当帧缩放换算点击范围，未绘制时不可点击。收到结算后 Esc 仍可立即返回。
- 云内短闪按威力加密，+6～7 每轮两道、+8 每轮三道，副弧分时、分处、降低亮度。原有实际落雷、云层天气、规则、音效、协议和存档不变。
- `./scripts/gradle17 --offline test --continue` 通过 1,069＋400 项。三端按上轮[隔离联调方式](../../../common/development.md#转盘三端与重启测试)加 `-PtrioWheel`。用例 `gf8ui02Crown` 的 6 个场景通过。对照操作时红 9、等待时蓝 5 的顶部牌面以及落冠与成绩单截图。A 在 DUET 点击返回，在 WHEEL 提前按 Esc，均通过。C 的个人频道收到 0 包。
- `gf8ui02Storm` 的 11 个场景通过。双 +8 依次发至 13、21 张，转盘期间顶部缩略图向右避让。对照 +6、+8 截图发现首道云内电弧被新顶牌挡住一部分。调整首闪方位和高度后，复测 `./scripts/gradle17 --offline test --continue` 通过，界面与云内脉冲测试重新运行。
- `gf8ui03Storm` 复测 11 个场景通过。B 端 `GF6_MIDDLE_IN_CLOUD` 和 `GF6_HIGH_IN_CLOUD` 同机位可见顶牌两侧的短闪。三端公开阶段、风声与落雷音效核对通过，C 未收到个人频道。双 +8 保持两批牌 5→13→21，下一回合剩余 29,999 毫秒。三端与独立服全部退出。
- `git diff HEAD --check`、新增链接、Windows 同步输入清单及代码归属检查通过。当前 253 项本地改动中的 231 个非文档文件记录于 `.local/eight/final-follow-verified.sha256`，SHA-256 为 `6869bc2e60635967c943926f72b6e8742f04022481dcfbd8420cad61a8508a3e`。本轮使用源码试玩，未重新交付上轮候选 JAR。
- 23:05 用 `./scripts/gradle17 --offline -Pplay -PwithMaid runClient` 启动简体中文常驻单客户端。已确认新顶牌类在运行快照内、女仆模型加载完成且 Dev 进入 Playground。仍有缺少帕秋莉手册的首次赠书提示。等待玩家复验，未提交、推送或部署。

## GF8.6 玩家最终验收

2026-12-27 · 玩家在带车万女仆的简体中文 Playground 单客户端复验后，明确确认试玩无问题，GF8.6 通过。验收覆盖上一轮已确认的原桌八席、准备与结算列表、连续转盘等体验，以及[顶部当前牌、结算按钮同步和云内细闪调整](#顶部当前牌与结算复验)。本次试玩的非文档文件校验清单与上轮复验版本一致。23:10 客户端和内置服正常退出，三个维度均已保存，独立测试服已关闭。

GF8 完成 6/6 项，四色牌游玩反馈优化累计 8/8 阶段、48/48 项。R1～R5 的 24 项与 R7 的 18 项自验分别计数，R6 和 R7 的最终试玩只计一次。阶段 9 的 9.4.4 以及独立安装、整合包和面板服实测不在本次验收内。

### 交付校验

- 从 `feature/game-feel` 的 `e9fdeef` 对照待推送差异和全部新增文件。231 个非文档文件与 `.local/eight/final-follow-verified.sha256` 一致。核对顺时针椅位、旧局与转盘减速续接、私人数据和局外管理、选色与天气显示、结算按钮及资源回退。同步检查文档、资源路径和发布包隔离。
- `./scripts/gradle17 --offline clean build --rerun-tasks --continue` 在 Java 17、Forge 47.4.28 通过 1,069＋400 项测试，无失败、错误或跳过。已执行 `reobfJar`。`python3 -B scripts/assets/test_verify_jar.py` 的 8 项测试及 `python3 -B scripts/assets/verify_jar.py` 通过，745 个类、255 份资源、229 对中英文键。
- `pekora_game_plat-0.1.0-SNAPSHOT.jar` 为两端共用包，3,943,207 字节。SHA-256 为 `4510b2906d047f39d0b2c334c30319fd70e7800677f958f5540aebd9b9d0d8e1`。两端同时替换，房间 v9、四色牌 v23、斗地主 v5。
- 同一 JAR 单独装入隔离的 Minecraft 1.20.1、Forge 47.4.20、Java 17 专服，仅监听本机回环 25566。首轮超平坦生成配置缺少地层，换用普通新世界复测。两款游戏均注册，启动到 Done，未加载本模组客户端类。执行 `stop` 保存全部维度并正常退出，普通世界日志无 ERROR 或 FATAL。证据在本机 `.local/settle/check-47420/`。未操作面板服或整合包，未更换共享候选。
