# 阶段 7 · 进度与验证证据

[返回目录](../README.md)

## 阶段 7 记录

**2026-12-23 推送前回归**　从 `074f469` 核对本轮差异。运行 `./scripts/gradle17 --offline :test :engine:test --rerun-tasks`，454 项根工程、230 项引擎测试全部通过，无跳过。JAR 校验及其 6 项测试、候选交付 14 项、开发副本同步、Forge 监听限制与离线身份检查、PairLink 5 项回环测试通过。复核生存合成候选 SHA-256 仍为 `23281b776632b7e161071b60a176cf87e06cd2c3e1890d2dfcf19e2585f58d44`。未启动游戏，实服验收状态不变。

**准备工作 · 2026-12-23**　C5 已完成。依据 Windows 只读报告、面板文件列表、启动参数、KubeJS 日志、存档配置和运行状态，[归档两端差异与原有异常](../sword_and_kingdom.md)。面板服标注《剑与王国》1.22.1，Windows 原始 RAR 已有校验值，客户端发行号仍待补。调查不计入 30 项执行任务。

**验收边界**　调查时 Windows 真实整合包和面板服均未安装 Pekora。阶段 6 的[候选文件与校验值](../../games/color_cards/history/stage-6.md#阶段-6-归档)用于对照。进度见[看板](../../../TASKS.md#阶段-7-分组)。

### 第一组 · 隔离环境与候选 JAR

- 7.1.1 已建立[测试记录](../stage7.md)。JDK 17 运行 `python3 -B scripts/lan/candidate/test_candidate.py -v`，隔离与重复准备、拒绝非托管目录、拒绝链接共 3 项通过。Mac 两次运行 `java --source 17 scripts/lan/candidate/Candidate.java prepare-mac`，核对独立目录和中文设置。Windows 布局用临时 LOCALAPPDATA 验证，实际设备见 7.1.4。尚未启动游戏或生成世界。
- 7.1.2 用 `./scripts/gradle17 --offline clean build --rerun-tasks` 离线执行全部 15 个任务。根工程 382 项、引擎 230 项，无失败或跳过。按[素材检查步骤](../../common/assets.md#田园素材制作与管理)复查桌椅、73 张牌图、UI 和 10 段 OGG。`python3 -B scripts/assets/verify_jar.py` 核对 389 个类、124 份资源、143 对中英文键，`python3 -B scripts/assets/test_verify_jar.py` 通过 5 项。产物字节数与 SHA-256 均与[阶段 6](../../games/color_cards/history/stage-6.md#阶段-6-归档)一致。
- 7.1.3 `python3 -B scripts/lan/candidate/test_publish.py -v` 通过 5 项，含中断与重试、旧版保留、损坏和路径检查。`python3 -B scripts/lan/candidate/publish.py` 将 `77951f6ff865` 放入只读共享的 `Candidates/`，与本次构建逐字节一致。提交 `074f469`，构建输入干净，工作区含未提交文档与脚本。工程快照 `10622536a15a` 和同步入口未改变。
- 7.1.4 **Windows 验收通过。** JDK 17 执行 `python3 -B -m unittest discover -s scripts/lan/candidate -v` 通过 14 项（含上述目录、发布与新增的双向隔离测试），`python3 -B scripts/lan/test_sync.py` 通过开发副本安装、更新、移除和保护回归。用共享中的 `Candidate.java` 在 Mac 临时目录接收实际候选两次，首次 `Received`、再次 `Already verified`，与构建文件逐字节相同。已核对原共享四个文件未变。用户确认 Windows 侧接收没有问题，未附命令输出或散列值。第一组 4/4 通过，安装和联机分开验证。

### 第二组 · 干净 Forge 47.4.20

候选文件沿用 7.1.2。下列 `.local/phase72/` 下的启动脚本、客户端测试驱动和日志只留本机，未打包或共享。跨设备重做见[干净 Forge 复验步骤](baseline.md#干净-forge-复验步骤)。

- 7.2.1 在 Mac 用官方 Forge 47.4.20 安装器准备 1.20.1，`python3 -B .local/phase72/smoke.py 17` 仅连接本机。Java 17.0.21.1 两端装同一候选，日志只列 MC、Forge 与 Pekora，`room` 6、`color_cards` 12 均接受。核对简中设置和 JAR 中的「四色牌桌」「桌游椅」键，`give` 两项成功。专服 `-Xlog:class+load` 未加载本模组客户端包。首次快速直连约 30 秒超时，修正测试端模拟距离和超平坦配置提示，重启后通过，原因未定。未使用开发登录辅助，服务端 `stop` 保存完毕。

- 7.2.2 `python3 -B .local/phase72/smoke.py 21`，ModLauncher 确认 Oracle Java 21.0.7 专服配 Java 17.0.21.1 客户端。空 `mods/` 的 TableMISSING 因两条通道不匹配被拒绝，同一服务端随后接受正常 TableA，`list` 只有 1 人。`stop` 后全部维度保存，进程退出 0，`world/level.dat` 存在。未改项目 JVM，面板的 GraalVM 仍待验证。

- 7.2.3 `python3 -B .local/phase72/match.py`，Java 17 双客户端、Oracle 21 专服。独立临时驱动只在客户端调用原有游戏交互、读取实际快照，服务端用控制台准备场地和椅子。双方读到「四色牌桌」「桌游椅」。A 摆桌、换座，B 准备，A 开局。逐次比较公开桌面、行动人及余牌与各自手牌长度。71 次操作中 B 用万能摸四反制 A 的摸二，A 余牌从 2 变为 8。结算 A 胜 B 负，双方场次各加一。原桌重开各 7 张，局 ID 更新，战绩未变。自动联查不代替 Windows 界面试玩。

- 7.2.4 `python3 -B .local/phase72/privacy.py`，三客户端同场。C 旁观无手牌与私人操作，A 重复提交和再发过期摸牌只从 7 张变成 8 张。A 离线后 C 直接请求强接与清档均无效。A 回座再主动让座，C 接替同一席位、收到同一组 8 张牌并实际操作。A 的私人视图撤销，重回旁观仍无私牌，旧管理请求不改变牌局。`./scripts/gradle17 --offline :test --tests … --rerun-tasks` 重跑[所列五个测试类](baseline.md#第三人和断线)，21 项全过，覆盖按接收者编码和操作撤权。未装 FTB Teams。

- 7.2.5 `python3 -B .local/phase72/recovery.py`，C 在桌旁观察。B 断线，A 的倒计时从 14,643 降至 12,951 毫秒。全员离开座位后停在 12,751 毫秒，正常停服重启，A 单独回座仍为 12,751。B 到齐自动继续。两人再离座，B 单独回座并提前恢复，A 回座后继续打完。席位、手牌逐项相符。原桌重开后再次停服重启，新局保留，A 胜场和 B 负场均只从 1 增至 2。`./scripts/gradle17 --offline :test … :engine:test … --rerun-tasks` 定向重跑存档、计时、席位、结算和战绩 33 + 31 项全过。

**快速直连复查**　7.2.5 也有一次快速直连超时，重试成功。另用 Java 17 客户端与 Oracle 21 专服，分别执行 `python3 -B .local/phase72/control.py` 和 `python3 -B .local/phase72/again.py`，两组不加测试驱动。纯 Forge 和仅加 Pekora 均 5/5 成功，详见[对照记录](baseline.md#快速直连对照)。原因未确定，仍需在 Windows 观察。

**组末回归**　`./scripts/gradle17 --offline :test :engine:test --rerun-tasks` 重跑根工程 382 项、引擎 230 项，无失败、错误或跳过。`python3 -B scripts/assets/verify_jar.py` 通过，`scripts/assets/test_verify_jar.py` 5 项、`scripts/lan/candidate` 14 项和 `scripts/lan/test_sync.py` 回归通过。构建文件、Mac 共享候选和五个安装目录的模组逐字节相同。检查 7 份独立服类加载日志，未发现本模组的客户端类。开发依赖与玩家存档未改动。

### 第三组 · Windows 整合包输入与界面

- 2026-12-23 · 组外补充[桌椅生存合成及配方书解锁](../stage7.md#生存合成与面板服试玩)。`./scripts/gradle17 --offline clean build --rerun-tasks` 根工程 454、引擎 230 项全过，含 `FurnitureRecipeTest` 两项。`python3 -B scripts/assets/verify_jar.py` 及其 6 项测试通过。与上一候选解压对比仅新增 4 份 JSON。`python3 -B scripts/lan/candidate/publish.py` 已交付，使用 `cmp` 核对共享副本一致。按要求暂停游戏验收，未启动客户端或服务端，未修改面板服。

- 2026-12-23 · 7.2.7～7.2.8 [罚摸动画联合复验](paired.md#罚摸动画联合复验)。Windows 玩家确认 +2、+4 自动与手动接受四种组合、跨页、汽水后即时反制、Esc 收起再开地图返回、转动打断 R、离座后输入恢复通过。临时 8 GiB 参数第二次正常退出，最低提交余量 5.07 GiB。Mac 已对照连接日志，19:33:55 全维度保存，游戏和配对进程均退出 0。`lsof` 核实无监听，离线检查原桌 ID、牌局快照及两份玩家存档，未残留骑乘。本次未重建或重跑 Gradle。

- 2026-12-23 · 7.2.8 [罚摸动画修复候选](paired.md#罚摸动画修复候选)。先用 `./scripts/gradle17 --offline :test` 定向跑收牌、飞牌、回收和队列测试。补充边界后执行 `./scripts/gradle17 --offline clean build --rerun-tasks`，根工程 452、引擎 230，零失败、错误、跳过，含 9 项新增手牌同步测试。模型、73 张牌图、UI、10 段音效及 JAR 校验通过，校验工具 6 项、交付工具 14 项通过。`python3 -B scripts/lan/candidate/publish.py` 交付 `5d62cc17f789`，Mac 与 Windows 隔离副本已完成启动前校验。两端 418 个共同文件内容一致。

- 2026-12-23 · [左 Alt 联合复验](paired.md#左-alt-联合复验)。原键位、改绑还原、跨回合、视角与失焦恢复、+2 和 +4 反制与自动接受、选色、分页通过。M 需先收起手牌，Mac 用 `javap` 核对 Xaero 的前台限制。实包离线检查确认普通 +2、+4 的惩罚提示和飞牌各排 400 ms，个人新牌立即呈现，时序待改进。Windows 原参数首次因系统可提交内存不足退出，临时参数重试完成，稳定性另验。
- Mac 配对成功两次，客机退出后房主离座，正常保存和关闭。两端均无残留测试监听，原桌保留牌局快照。继续按第三组清单补测。未重建 JAR。

- 2026-12-23 · 7.2.7 [左 Alt 修复与交付](paired.md#左-alt-修复候选)。`./scripts/gradle17 --offline :test` 筛选 4 个输入测试类，30/30 通过。`./scripts/gradle17 --offline clean build --rerun-tasks` 根工程 443 项、引擎 230 项，均无失败、错误或跳过。按[素材检查步骤](../../common/assets.md#田园素材制作与管理)通过模型、牌图、界面、音效和 JAR 检查，校验脚本 6 项、候选交付 14 项均通过。用 Forge 47.4.20 和模拟客户端对比旧包与新包，单按左 Alt 从无响应变为查看。`python3 -B scripts/lan/candidate/publish.py` 交付 `4e06c2aa63c1`，Mac TableA 诊断副本 419 项一致。18:34 Windows 预检通过，双方共同 418 项内容一致。18:38 Mac 重载原桌，TableA 西侧在座，第二局暂停，已开放 30 分钟限时配对。本次复验结果见上。
- 7.2.7 下的 [T1～T4](../paired_test.md) 已授权。Mac 已按 T1 将 FTB 修复候选 `10faf5eaca77` 交付到本地只读共享，Windows 已确认候选与六个配对文件校验通过，Windows 确认差异未变，未附逐项清单。四项只用于联机准备，不增加阶段计数，不代替正式对局。
- T1～T4 全部通过。两端候选一致，已核对公开证书指纹。Mac 游戏仅监听本机回环，无局域网公告线程。T3 两端本机各 5/5，[跨机无证书拒绝](../paired_test.md#t3-跨机补验)及正常配对通过。
- 2026-12-23 [7.2.7～7.2.9 联合试玩](paired.md#双机联合试玩)。Windows 反馈等待环顾、选牌、右键、R、主动摸牌和 GUI 2、3 基本可用。对方回合两次左 Alt 失败。Mac 用 `javap` 核对 Forge 47.4.20，候选对局上下文配合模拟按键状态，复现按下 Alt 时默认修饰键匹配失败。改键、跨回合、特殊牌、分页、失焦和 Mac 画面等仍待测。
- 双机首局中途同名重连，手动归位后手牌保留，倒计时继续。离座再坐未重复弹窗，原桌重发各 7 张。Mac 读回战绩仅一局，TableA 胜、TableB 负。第二局因临时脚本在客机离线后继续操作而推进，未计分。两端游戏退出码 0。Mac 读回原桌快照和两人存档，无残留骑乘，`lsof` 确认 25567～25569 无监听。临时驱动增加停止条件，`python3 -B check_joint.py` 离线模拟 5 项通过，未重开客户端。
- 2026-12-23 [双机复验](../paired_test.md#双机首次连接与重连)。TableB 首连、断开重连及房主保存重载后再次登录。用户确认重载后连接和入座正常。Mac 使用 `observe_after.py` 和两轮房间快照核对同一桌、两个原身份及 2/4 入座，客机离开后为 1/4。通过 `save_pair.py`、`macctl.py quit` 保存退出，Mac 进程均正常结束。lsof 核对 25567～25569 无监听，读回桌子和两份玩家数据，无残留骑乘。未开局。

- 7.2.6 **单人加载、画面与交互补验通过。** 已核对 Windows 交接原文。首轮候选 `77951f6ff865`，Test 比 Control 仅多 Pekora。最大化 F2 为 3840×2054，保留定制 Photon 和 44 个资源层。玩家确认左 Ctrl 起身。**完整组合正常退出未通过**，Control 与 Test 分别等待至少 93 秒和约 69 秒后结束。
- [Windows 与 Mac 交叉核对](launch.md#mac-只读交叉核对)确认两份模组散列一致。SeedGen 0.9.1 访问器与 DH 3.4.1 字段类型不符，关闭任务异常导致持续等待。Windows 仅排除 SeedGen 的副本从备份恢复，空闲桌椅和玩家骑乘状态正确，约 7.45 秒完成保存，进程退出 0。无法据此确认完整组合退出、专服断开或进行中牌局恢复。
- 7.2.7 早期 Windows 本机双开对照。Test、Test-B 的 340 个 JAR 逐个匹配。12 + 10 GiB 同开到主菜单，人工切窗成功。两次自动激活附近出现 GLFW 原生崩溃，后续改用 Mac 与 Windows 双机联测及人工切窗。
  - A 通过。`./scripts/gradle17 --offline :test --tests '*colorcards.input.*' --tests '*TableLookTest' --rerun-tasks` 8 类 39 项全过，新增 4 项覆盖查看时转入反制、后台超时、右键失焦和连续激活。Mac 在干净 Forge 47.4.20 用 `python3 -B .local/phase727/inputs.py` 驱动真实双端，TableB 长按 Alt 期间转入本人回合，松键保持指针。模拟窗口失焦和重新激活后读取 GLFW 模式，确认右键释放、查看结束和等待环顾恢复，未误改手牌或决策。双端已退出，专服正常保存。尚未覆盖整合包和操作系统实际切窗。
  - B 通过单人检查。`python3 -B .local/phase727/clone.py create` 准备独立 Prism 副本，`macclient.py` 直接启动 Java 17 客户端，`macctl.py create` 建测试世界。`table.py new` 和离开区域后再执行的 `table.py` 均通过，桌 ID 与区块文件相同。用测试驱动操作，未验证启动器登录、真人键位或跨设备联机。YSM 不支持当前平台，Photon 进世界时关闭，保留给 Windows 验收。
  - [附加退出检查](launch.md#保存退出对照)发现 Mac 也卡在 DH 关闭世界的流程。已保存并核对桌子和玩家数据，正常退出和 SIGTERM 均无效，三次采样后仅强制结束该测试进程。另建诊断副本，仅排除 SeedGen，新建与重进均正常保存退出，桌 ID 不变。原实例 8,197 个受检文件散列一致。
  - A、B 准备时执行 `./scripts/gradle17 --offline :test :engine:test --rerun-tasks`，386 + 230 项通过。该轮仍使用旧候选 `77951f6ff865`。

#### Jade 修复与候选交付

- `block.pekora_game_plat.table_space` 与桌心使用相同的中英文名称。新发布检查按方块状态文件核对名称，原检查在新增用例下失败，新检查在旧包检出了遗漏。
- `./scripts/gradle17 --offline clean build --rerun-tasks` 根工程 386 项、引擎 230 项，零失败、错误或跳过。`python3 -B scripts/assets/verify_jar.py` 通过，144 对语言键。`scripts/assets/test_verify_jar.py` 6 项和 `python3 -B -m unittest discover -s scripts/lan/candidate` 14 项均通过。新旧包解压逐条核对，仅两个语言文件各增一键。
- `python3 -B .local/phase727/jade/client.py` 启动 Forge 47.4.20 和 Jade 11.13.2，外置 `trial.py new` 与重载后的 `trial.py` 分别验证 9 格中文标题、入座和桌 ID。两次保存成功，客户端退出 0。英文已核对资源，Windows 实际 HUD 待验。
- `python3 -B scripts/lan/candidate/publish.py` 已在原只读共享放入[候选 `50c91f0cde61`](mods.md#jade-桌边名称)。Mac 用 JDK 17 在隔离目录验证首次接收和重复接收，文件相同，旧版和开发快照未变。Windows 原 7.2.6 证据仍归旧候选。未连接面板服。

#### Mac 并行准备

- M1 通过。`./scripts/gradle17 --offline :test --tests 'dev.gameplat.common.client.*' --rerun-tasks` 实跑 78 类 321 项，全过无跳过。新增 [GuiScaleRegressionTest](../../../src/test/java/dev/gameplat/common/client/GuiScaleRegressionTest.java) 8 组 × 4 项。以 Windows 3840×2054、1305×744、1393×679 和 Mac 1708×960 为输入，模拟 GUI 1.5～3 倍、不同窗口像素密度和整数鼠标位置，核对房间按钮边缘、榜单、每页手牌、确认与取消、视角位移。窗口密度与 GUI 比例为测试变量，真实界面由 W3、W4 和局内验收覆盖。

- M2 已用 `javap -p -c` 核对 6 个模组的输入路径。左 Alt 和 R 有重合绑定，查到界面条件，尚未证实抢键。保留默认配置。见[核查结果](../stage7_parallel.md)和 [Windows W1～W5](../windows_w1_w5.md)。

- M3 在 [3 个 DH 版本](../stage7_parallel.md#m3-退出故障与版本筛选)上核对了 SeedGen 0.9.1 的目标字段。3.4.0、3.4.1 均不匹配，3.3.3 影响 Iris Additions 远景模型。未换包，完整组合的单人保存退出仍未通过。

- M4 [联机方案评估](../stage7_parallel.md#m4-无需导出面板服的双人方案)已完成。无法整体取回面板服文件，保留托管侧空白测试实例与本机集成服两条路线。原版默认发布会组播，现有 LAN Server Properties 未查到同时约束监听和广播的设置。未实际创建实例或启动联机。

- 本轮回归 `./scripts/gradle17 --offline :test :engine:test --rerun-tasks`，根工程 418 项、引擎 230 项均通过，失败、错误与跳过均为 0。`python3 -B scripts/assets/test_verify_jar.py` 6 项通过，`python3 -B scripts/assets/verify_jar.py` 核对既有候选 389 个类、124 份资源、144 对语言键。未重建候选，构建文件与共享最新文件 SHA-256 一致。

#### Windows W1～W5 与 FTB Teams 修复

- [Windows 交接结果](mods.md#windows-w1w5-回报)已核对。W1 接收及三处散列一致，W2 九格人工通过，W3 两档反馈通过但另一档数值和运行时尺寸待取，W4 单人手动切窗、正常退出与存档读回通过。W5 确认一个可用正版账号，未找到匹配专服。用户确认目标服支持离线玩家，账号数量不阻塞离线玩法验收。未验局内按键、双人权限或完整组合。
- FTB Teams 2001.3.2 启动阶段可返回空 API。桥接调整为按请求查询，拒绝旧世界和失败的同队授权。针对性测试 `./scripts/gradle17 --offline :test --tests '*FtbTeamsBridgeTest' --tests '*MatchPermissionsTest' --tests '*GuiScaleRegressionTest' --tests '*colorcards.input.*' --rerun-tasks` 实跑 10 类 94 项通过。新增 21 项覆盖桥接延迟、撤权及 W3 两个画面尺寸。
- `./scripts/gradle17 --offline clean build --rerun-tasks` 通过 439 + 230 项，无跳过。`python3 -B scripts/assets/test_verify_jar.py` 6 项和 `python3 -B scripts/assets/verify_jar.py` 均通过。与 W1 文件比对，仅桥接类变化。
- [真实 FTB Teams 单人复验](mods.md#ftb-teams-修复复验)在 Mac 新建及重载同一世界，管理器配合临时模拟玩家数据通过 4 轮查询。两轮核实 GUI 2→3→2、非对局快捷键、桌 ID、九格名称与存档，客户端退出 0。Windows 实包与真实第三人接替、清档仍待测。

**原计划第三组已有记录。** T1～T4 全部通过。仅排除 SeedGen 的《剑与王国》副本完成[双机首局、局中重连及原桌重开](paired.md#双机联合试玩)。[左 Alt 联合复验](paired.md#左-alt-联合复验)通过，改绑、切窗、反制和分页正常。[罚摸动画、即时反制和输入恢复](paired.md#罚摸动画联合复验)通过 Windows 玩家复验。原键位及可见牌面随 A 组确认。Mac 单独视角、额外字体和窗口对照不再单独安排，Windows 原参数稳定性及完整组合退出问题仍保留记录。

## 兼容性记录

[兼容性指南](../README.md)记录开发约定与冲突处理。C5 已完成[环境调查](../sword_and_kingdom.md)。C4 继续分环境验证。

开发用的 Forge 版本不等于玩家必须安装的版本。希望尽量覆盖 47.2.x～47.4.x，**目前没有经过实测的最低支持版本**。少数版本通过也不能代表整个区间都通过。

| 测试环境 | 当前结果 |
| --- | --- |
| Mac · Forge 47.4.28 | 开发环境完成阶段 1～6 验收，含单人、独立服双端及三端验证。该版本的干净 JAR 安装对照暂缓 |
| Mac · 干净 Forge 47.4.20 | [第二组](#第二组--干净-forge-47420)用正式候选 JAR 实测。Java 17 双端入服通过，Oracle Java 21 专服完成双人整局、三人接替与断线恢复。快速直连偶发超时 |
| 其他干净 Forge 版本 | 47.2.x 和 47.3.x 抽样暂缓，未确认兼容下限 |
| Windows · Forge 47.4.28 开发配置 | 样稿和整局两次试玩均获玩家确认。未单独核对设备、版本回显或声音分项，发布 JAR 另验 |
| Windows · 《剑与王国》 | Forge 47.4.20、Microsoft OpenJDK 17.0.15，完整组合保存退出失败。仅排除 SeedGen 的副本通过[双机首局和重开](paired.md#双机联合试玩)，过渡调优版待实测 |
| 面板服 · 《剑与王国》1.22.1 | Forge 47.4.20、面板配置 GraalVM Java 21、调查时 281 个顶层 JAR，已收到玩家反馈，最新候选和正式验收待核对 |
