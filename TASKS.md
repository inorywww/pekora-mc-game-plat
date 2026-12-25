# 阶段 7 · 朋友联机与整合包验证

**阶段 7 按朋友自用范围收尾，A～C 已验收 0/3 组。** 原计划已验收 2/6 组、10/30 项。其余 12 项合并验收、8 项暂缓。实服反馈专项 5/5 组、24/24 项，独立计数。

## 当前步骤与交接

- 2026-12-25 · 用户授权将 `cursor/room-panel-input-00b2` 的 30 个提交及 8 份文档快进合入 `main`，原主线 `8d7d4d2`，功能代码截至 `2d10668`。已审查合入范围，见[主线回归记录](PROGRESS.md#更新记录)。后续从 `main` 接手，先核对本地与远端分支。未更新共享候选或面板服，A～C 验收进度不变。

- 2026-12-25 · 基线 `2d10668`。用户确认按朋友自用范围精简阶段 7，授权更新文档和梳理斗地主开工准备。文档 1/1。原 20 项映射无重复或遗漏，已核对变更行链接、阶段 8 依赖与 `git diff HEAD --check`。下一步可先讨论[斗地主规则](DEVELOPMENT_PLAN.md#斗地主开工准备)，并行安排 A 组。无新增实测，不改代码、不操作面板服。

- 2026-12-25 · F1 试玩调优，基线 `3e99d84`，本轮 1 项，实服反馈专项仍为 24/24。用户希望延长自动过渡。开发 1/1，用户授权审查后提交并推送当前分支。Bugbot 已复核两轮调优，未发现需要修复的缺陷。推送前 [724 项回归](PROGRESS.md#过渡时间调优)及 JAR 检查通过。本地包 `dcf581a67657` 的实际节奏待复验，未更换共享候选。已推送 `2d10668`，未部署面板服。

- 2026-12-24 · 用户已试玩 `7c166d442e97`，仅反馈等待手牌偏高。授权调整、测试、Bugbot 审查通过后推送并交付新版 JAR。基线 `8e291b4` 后的实服反馈 5 组、24 项与等待位置调整已通过[回归与审查](PROGRESS.md#统一试玩与等待手牌调整)。交付版本 `0c4b239c67ca`。旧试玩使用独立副本，退出全部客户端后由 `.local/f5/manual.py` 正常停服。新包未在面板服部署，真实整合包与阶段 7 仍按下方计划待验。
- 2026-12-23 用户授权审查并推送当前分支。已核对 `074f469` 后的代码、工具、资源、测试和文档，Bugbot 审查未发现需修复的缺陷。见[推送前回归](PROGRESS.md#阶段-7-记录)。保持暂停游戏验收，不操作面板服。
- 上轮按用户要求给四色牌桌、桌游椅各加一个工作台配方及配方书解锁，构建可手动安装的候选 JAR。原候选 `5d62cc17f789` 只有桌椅掉落表。新增任务不计入阶段验收。
- 已新增两份有序配方、两份解锁进度和 `FurnitureRecipeTest`。通过 `./scripts/gradle17 --offline clean build --rerun-tasks` 684 项，检查发布包及资源通过。运行 `python3 -B scripts/lan/candidate/publish.py`，核实共享 `Candidates/latest.txt` 现指向[生存合成候选](docs/compatibility/stage7.md#生存合成与面板服试玩) `23281b776632`，与构建文件逐字节一致。仅交付 JAR，用户自行安装，未覆盖原来的双机副本或配对清单。后续双机复测先核对版本，勿混用。

- 2026-12-23 [罚摸动画联合复验](docs/compatibility/stage7.md#罚摸动画联合复验)收尾。基线 `074f469`，保留在途改动。本轮核对 Windows 报告、保存并关闭隔离房主、更新验收记录，不改功能或面板服，不提交推送。
- 上一轮双机候选 `5d62cc17f789` 已交付，两端仅排除 SeedGen。Mac 旧包备份在 `.local/phase7pair/penalty/previous`。沿用上次 `./scripts/gradle17 --offline clean build --rerun-tasks` 的 682 项通过记录，本次未重建。
- Mac 用 `diagclient.py` 启动，仅执行 `joint_load.py` 的重载和回环发布段。日志 `.local/phase7pair/diagnostic-1798024789698204000.log`。19:24:05 配对，19:30:48 TableB 离开。向 PairLink 输入 stop，TableA 离座后通过 `macctl` 执行 leave、quit。两进程均退出 0，`lsof` 确认 25567～25569 无监听。离线读回相同桌 ID、牌局快照和双方无骑乘。原局未结算，下次沿用西侧 A、东侧 B，重新开入口，勿按空桌自动开局。
- 恢复第三组验收后核对 Mac 视角的对手牌背、Windows 实际逻辑尺寸和另一字体环境，再按原键位完成 7.2.9 玩家验收。Windows 临时 8 GiB 参数两次正常退出，原参数稳定性仍待单独核实，保留原实例。未启动新一轮。

- 2026-12-23 [联合复验](docs/compatibility/stage7.md#左-alt-联合复验)收尾。基线 `074f469`，保留在途改动。上轮核实报告、保存隔离世界、关闭测试入口、排查表现和更新文档，不改正式代码或面板服，不提交推送。
- Mac 使用 `diagclient.py`、`joint_load.py` 的重载和回环发布步骤，TableA 西侧在座。两次配对成功，客机 18:57:34 离开。未启用自动出牌。收尾时原桌仍在计时，TableA 离座后使用 `macctl` 的 leave、quit 正常退出。游戏和 PairLink 均退出 0，端口已释放。保存后原桌仍有牌局快照，双方均无骑乘。勿将原桌当空桌。
- `4e06c2aa63c1` 已通过左 Alt 原键位、右 Ctrl 改绑还原、跨回合、反制、选色、分页和失焦恢复。M 按上游逻辑先收起再开地图。Mac 用 `javap` 核对 Xaero，`.local/phase7pair/alt-fix/PenaltyTimingCheck.java` 在候选上验证 +2、+4 常规动画排程。
- 已修改 `CardKeyRegistration`，新增 `CardKeyRegistrationTest`，定向验证修饰键、改绑、焦点和回合切换 30/30 通过。`./scripts/gradle17 --offline clean build --rerun-tasks` 全量 673/673 通过，JAR、素材、交付工具及 Forge 47.4.20 新旧包模拟对照通过。候选 `4e06c2aa63c1` 已交付，[哈希和复验步骤](docs/compatibility/stage7.md#左-alt-修复候选)。
- T1～T4 通过。Windows 补交无客户端证书被明确拒绝的记录，原身份正常入服和重连。两端游戏已退出，Mac 复查 25567～25569 无监听。原桌保留第二局，两人存档均无残留骑乘。
- 上一候选 [联合试玩结果](docs/compatibility/stage7.md#双机联合试玩)已核对。首局战绩存档只有一个结算 ID。7.2.7 左 Alt 首测两次失败，本轮已通过，7.2.8 GUI 2、3 通过部分操作，7.2.9 先记录首局和原桌重开，不提前结项。
- 上一轮本机证据在 `.local/phase7pair/diagnostic` 的 `joint_load.log`、`joint_host.log` 和世界副本。TableB 退出后临时驱动仍替 TableA 出牌，第二局已推进，勿将原桌当成空桌。已限制临时 `joint_host.py` 只从空闲房间开始，第二局发牌即停，出牌前再核对两人在线。诊断目录运行 `python3 -B check_joint.py` 离线模拟 5 项通过，未重新开游戏。关闭前先结束驱动，禁止并发写入同一命令通道。
- 用 `javap` 核对 Forge 47.4.20，`.local/phase7pair/alt-check` 模拟 Alt 状态复现修饰键过滤。新旧包对照在 `.local/phase7pair/alt-fix/probe`，按住左 Alt 从 NONE 变为 INSPECT。Mac 仅换 TableA 诊断副本 JAR、版本标记和本地启动校验，旧文件备份在 `alt-fix/previous`。共享 `PairTest/host.json` 已同步，仅 Pekora 条目变化，419 项复核通过。Windows 已更新 JAR 和清单，先用原键位。
- T1 使用 `10faf5eaca77`，通过 `python3 -B scripts/lan/candidate/publish.py` 交付，接收工具 14 项通过。Mac 诊断副本含 337 个 JAR 和 82 份 KubeJS 脚本，Windows 已核对候选、六个配对文件和差异。两端只排除 SeedGen。TableB 证书 DER 362 字节，指纹、用途及身份已核实。个人地址、证书和密钥不进版本库。
- T2、T3 工具复验用 `./scripts/playtest/build-agent`、`./scripts/playtest/tests/check-identities` 和 JDK 17 下的 `python3 -B scripts/playtest/tests/test_link.py -v`。Mac 已用 `.local/phase7pair/local_status.py` 对实际集成服直连查询一次、经 TLS 查询两次，均为 1/2。只有两端实际登录才计入双机结果。
- T4 证据在 `.local/phase7pair/diagnostic` 下的 `arrival1.log`、`after.log`、`pack/cross1-seats.json` 和 `pack/cross2-seats.json`，游戏日志在上级目录 `diagnostic-1798016910430327000.log`。重载途中 `cross2.log` 的无菜单前置断言失败，已在同一世界分步完成受限发布与入座，详情见双机记录。第二轮用户确认通过。退出后核对存档，两人均无残留骑乘。
- 下次获准启动时复用原副本和身份，先查证书有效期及双方地址，过期再换证。Mac 在工程根目录运行 `python3 -B .local/phase7pair/diagclient.py`，进入诊断目录运行 `python3 -B t2.py` 重载已有世界，不传 new。仅忽略确认过的 YSM 平台提示。确认仅回环监听和无公告后按[连接步骤](docs/compatibility/paired_test.md#t3-连接与撤销)配对。原桌续局请人工操作，另桌测试须重新核对桌 ID。按[双人执行清单](docs/compatibility/stage7.md#双人执行清单)补验。

- 更正 7.2.7 的验收条件。用户确认面板服支持离线玩家，与调查记录一致。两名正版账号仅是在线认证专项的条件。按目标服模式验证双人玩法时，需要服务端能区分并在重连后稳定识别两个测试身份。此处只修正文档，不变更任何认证设置或网络范围。
- 上轮执行 [Windows W1～W5 交接](docs/compatibility/stage7.md#windows-w1w5-回报)。已核对基线 `074f469`、在途改动和修复候选 `50c91f0cde61`。当时暂缓双机启动工具，不改面板、Windows 或原实例，不提交推送。
- W1～W5 结果已收到。去 SeedGen 的 Windows 工作副本确认 Jade 九格、单人交互、手动切窗和存档读回通过。W3 另一档数值与运行时尺寸未取得，W5 只有一个已确认授权账号，未找到匹配的独立专服。持续保留双人和完整组合待验。
- FTB Teams 已改为延迟获取 API。Windows 两版及 Mac 旧日志都能定位到 `api` 为空。桥接、退队撤权、按键和新增 854×480、1944×1268 缩放回归 10 类 94 项全过。
- `./scripts/gradle17 --offline clean build --rerun-tasks` 通过 439 + 230 项。重建本地 JAR `10faf5eaca77`，与共享 `50c91f0cde61` 逐项解压比对，仅 FtbTeamsBridge.class 变化。JAR 检查脚本 6 项通过。已在本轮 T1 交付。
- [Mac 修复复验](docs/compatibility/stage7.md#ftb-teams-修复复验)通过。使用 `python3 -B .local/phase728/ftb/client.py`，在该目录运行 `trial.py new`、`macctl.py leave`、`trial.py`。首进和重载各两次用临时数据核对真实管理器，Jade 两轮九格和 GUI 2→3→2 均通过。两次全部维度保存，测试客户端退出 0。留存 `new.log`、`reload.log` 及对应游戏日志，未开放局域网。真人权限及 Windows 修复版待验。
- 上轮 Mac 已依次做 M1～M4。以下为第三组准备工作，不增加阶段 7 的 30 项总数。
- M1 通过。`./scripts/gradle17 --offline :test --tests 'dev.gameplat.common.client.*' --rerun-tasks` 实跑 78 类 321 项，含 `GuiScaleRegressionTest` 32 项，无失败和跳过。
- M2 已核对 6 个模组的入口和当前快捷键。[复验表](docs/compatibility/stage7_parallel.md)区分静态风险与实测。[Windows 提示词](docs/compatibility/windows_w1_w5.md)已给出。
- M3 已核对 DH 3.4.1、3.4.0、3.3.3 与 SeedGen 0.9.1。3.4.0 字段仍不符，3.3.3 影响远景模型。只做静态核对，未替换模组。
- M4 已核对 1.20.1 的局域网发布流程、LAN Server Properties 1.11.1 和公开发行信息，记录[不导出面板服的备选方案](docs/compatibility/stage7_parallel.md#m4-无需导出面板服的双人方案)。未开服或改动实例。
- 上轮 Mac 准备 4/4 完成。`./scripts/gradle17 --offline :test :engine:test --rerun-tasks` 实跑 418 + 230 项，无失败或跳过。JAR 检查脚本 6 项通过。当时的构建目录和共享候选 `50c91f0cde61` 一致。最新本地修复版本见上方交接。

- 6.3.6 已完成。用户确认 Windows 第二次试玩没有问题。交接快照为 `10622536a15a`，发布后只更新文档。终验通过 612 项工程测试和 5 项发布检查脚本测试。Mac 重建 JAR 与试玩快照的本机构建产物一致。
- [两端调查](docs/compatibility/sword_and_kingdom.md)已归档，C5 完成，C4 待实测。双方 Forge 47.4.20，Windows Java 17，面板配置 GraalVM Java 21。服务端标注整合包 1.22.1，客户端发行号待补。调查时两端均未安装 Pekora。
- 7.1.1 已完成[记录表](docs/compatibility/stage7.md)和隔离目录准备程序，JDK 17 下 3 项测试通过，Mac 重复运行通过。Windows 实机目录随 7.1.4 接收获用户确认。Mac 的 `PekoraPlay` 共享只读、加密、禁访客，工程快照仍为 `10622536a15a`。
- 7.1.2 干净构建、612 项 Java 测试、5 项 JAR 检查脚本测试和素材复核通过，产物与阶段 6 一致。
- 7.1.3 已运行 `python3 -B scripts/lan/candidate/publish.py`，候选 `77951f6ff865` 已在 `PekoraPlay/Candidates/`，5 项发布测试通过。实际 JAR 逐字节匹配，原快照四个文件校验值不变。
- 7.1.4 接收脚本已投放，Mac 验证和本组改动复查已完成。`python3 -B -m unittest discover -s scripts/lan/candidate -v` 14 项通过，`python3 -B scripts/lan/test_sync.py` 回归通过，实际共享中的 JAR 在 Mac 隔离目录重复接收并比对成功。用户反馈 Windows 验收没有问题，未提供逐项输出。第一组 4/4 通过。
- 7.2.1 Java 17 两端用正式 JAR 入服、发桌椅、保存通过。首次快速直连超时，未加登录辅助，重启重试通过。保留 `.local/phase72/first-*`、`success17.log` 和类加载日志。
- 7.2.2 `python3 -B .local/phase72/smoke.py 21` 通过。无模组客户端被两个通道拒绝，换正常客户端成功加入同一服务端，保存并退出 0。
- 7.2.3 临时驱动 `match.py` 通过。A 实际放桌并从椅位 3 换到 0，A/B 双端 71 次操作、一次反制、单次结算和同桌重开通过，服务端 `stop` 正常。步骤见[复验说明](docs/compatibility/stage7.md#干净-forge-复验步骤)。
- 7.2.4 三客户端 `privacy.py`、发包和权限等 5 类 21 项通过。A 主动让出 0 号席，C 接到原 8 张，旧请求不起效，无 FTB 的旁观者不能强接离线席或清档。
- 7.2.5 `recovery.py`、存档、计时与结算测试 64 项通过。两次停服重启，首轮剩余 12,751 毫秒不变，自动和提前恢复、结算及原桌重开通过。
- 第二组已收尾。`first-server`、`before-save` 快速直连各超时一次，重试均通过。无驱动双端对照，`control.py` 和 `again.py` 分别 5/5 成功。全量 Java 382 + 230 项、JAR 检查脚本 5 项、交付工具 14 项和开发同步通过。已复核本组文档、测试记录和候选文件，所有本地测试实例已停。未改模组源码或发布文件。
- 7.2.6 已核对 Windows 原文。旧候选 `77951f6ff865`，最大化 F2 为 3840×2054。完整 Control 和 Test 均卡在退出，Test 异常退出后已备份。仅去 SeedGen 的诊断副本从备份读回桌心 `450 -60 204`，约 7.45 秒完成保存并正常退出。无进行中牌局恢复证据。
- 7.2.7 Test、Test-B 各 340 个 JAR，逐个散列一致。12 + 10 GiB 已双开到菜单，手动切窗成功。两次尝试自动激活时 Test-B 原生崩溃，暂停自动抢焦点。W5 未验证两端实际入服和重连。Mac 准备 A、B 结果如下。
- A 已完成。已在 `CardInputModeTest`、`CardPressGuardTest` 增加 4 项。8 类 39 项专项测试全过。`python3 -B .local/phase727/inputs.py` 干净双端实际读取 GLFW 指针模式，切换和焦点检查通过，已停服。
- B 通过加载与单人桌椅检查。`python3 -B .local/phase727/clone.py create` 建立独立 Prism 实例 `Pekora-SNK-Stage7`，8,197 个原文件散列相符，337 → 338 个 JAR。未复制玩家世界或账号。`macclient.py` 使用临时身份、独立 Forge 启动脚本和外置测试驱动。已建世界 `Pekora-Stage7-Table`，保留原组合退出异常现场。旧脚本固定校验旧候选，勿用于切换新候选。
- `table.py new` 和离开区域后再执行的 `table.py` 均通过。Mac 有 YSM 平台警告，Photon 进世界后关闭，SeedGen 注入报错。集成服拒绝 `save-all flush`。暂停保存后已用 `saved.py` 读到桌 ID `1cfdfb8d…`，玩家无残留骑乘。
- B 附加退出检查失败。15:08:57 发起 `macctl.py leave`，三次采样同一等待，SIGTERM 后服务端也卡在 DH 关闭流程。仅强制结束本轮隔离测试进程，已复核存档。`.local/phase727/pack/exit-{1,2,3}.log` 保留线程栈。另用 `diagprep.py`、`diagclient.py`、`diagnostic/trial.py new` 仅排除 SeedGen 做退出对照，保留原实例和 Prism 测试副本全部模组。
- A、B 回归已运行 `./scripts/gradle17 --offline :test :engine:test --rerun-tasks`，386 + 230 项通过。该轮 JAR 资源检查通过，使用旧候选 `77951f6ff865`。
- [退出对照](docs/compatibility/stage7.md#保存退出对照)已完成。仅排除 SeedGen 后重进原桌成功，两次正常退出，诊断客户端最终退出 0。测试进程均已结束。已清理临时诊断目录的重复模组、配置和资源，保留 `.local/phase727/diagnostic-evidence` 与日志。原 Prism 和独立测试实例均保留 SeedGen，复查原实例受检文件通过。
- Jade 缺译已修复。新增用例在旧检查下失败，新检查准确检出旧包缺少 `block.pekora_game_plat.table_space`。干净构建 616 项、发布检查脚本 6 项、候选交付工具 14 项通过。新旧包只有两个语言文件各增加一个键。Mac 干净 Forge 47.4.20 加 Jade 11.13.2，新建和重载各 9/9 格名称正确，客户端已退出 0。记录见[修复候选](docs/compatibility/stage7.md#jade-桌边名称)。
- 已确认共享路径、加密、禁访客和只读。运行 `python3 -B scripts/lan/candidate/publish.py`，交付 Jade 候选 `50c91f0cde61`。Mac 隔离接收两次，文件逐字节相同，旧候选和开发快照保留。Windows 仅在 W1 诊断工作副本换包。已归档[双人执行清单](docs/compatibility/stage7.md#双人执行清单)。
- W5 当时未开服。后续双机联测及当前续接点见页首。
- 进度与证据见[阶段 7 记录](PROGRESS.md#阶段-7-记录)和[环境记录表](docs/compatibility/stage7.md)。

## 实服反馈分组

[详细计划](DEVELOPMENT_PLAN.md#实服反馈专项)按 F-01～F-24 逐项验收。[产品决定](DISCUSSIONS.md#实服反馈专项)按 F1～F4 追溯。当前任务和授权见上方交接。

| 组 | 任务 | 对应反馈 | 完成数 | 检查重点 |
| --- | --- | --- | --- | --- |
| 1 | F-01～F-04 | F2 | 4/4 | 旧局 122 张、新局 124 张，存档及协议 |
| 2 | F-05～F-10 | F1 | 6/6 | 自动推进、动画落点、操作时限，自动核对节奏 |
| 3 | F-11～F-16 | F3.1～F3.5 | 6/6 | 入座自动开面板、等待交还世界、前台优先 |
| 4 | F-17～F-21 | F3.6～F3.8、F4 | 5/5 | 自由旁观、退出与切桌、轻量结算、隐藏面和隐私 |
| 5 | F-22～F-24 | 全部 | 3/3 | 干净构建、自动联查，交付和归档，开发后统一试玩 |

## 阶段 7 分组

先看[精简范围及验收条件](DEVELOPMENT_PLAN.md#朋友自用验收)，用[实测清单](docs/compatibility/stage7.md#朋友自用实测清单)归档证据。A、B 的整局、旁观和接替可一起玩，重启等正常维护。阶段 8 可并行讨论规则。

- [ ] A · 最新包、备份与朋友整局，6 项。先核对各端 JAR 散列，确认是否需要更新。
- [ ] B · 权限、接替和恢复，3 项。第三人及正常重启结果分别记录。
- [ ] C · 回归与交付，3 项。复用对应文件的有效记录，汇总未测范围。

### 原六组记录

以下按原完整验收条件保留。暂缓项不计通过，后续按 A～C 接手。

| 分组 | 任务范围 | 已验收 | 完成条件 |
| --- | --- | --- | --- |
| [第一组](DEVELOPMENT_PLAN.md#第一组--隔离环境与候选-jar) | 7.1.1～7.1.4 | 4/4 | Mac 构建与 Windows 收到的 JAR 一致，开发同步与玩家存档不受影响 |
| [第二组](DEVELOPMENT_PLAN.md#第二组--干净-forge-47420) | 7.2.1～7.2.5 | 5/5 | 干净 Forge 47.4.20 安装、Java 17/21、双人整局、隐私与恢复 |
| [第三组](DEVELOPMENT_PLAN.md#第三组--windows-整合包输入与界面) | 7.2.6～7.2.9 | 1/4 | Windows 隔离副本完成输入、界面和操作试玩 |
| [第四组](DEVELOPMENT_PLAN.md#第四组--光影桌椅与人物动作) | 7.2.10～7.2.13 | 0/4 | 原光影、牌桌渲染、坐姿和整局画面试玩 |
| [第五组](DEVELOPMENT_PLAN.md#第五组--面板服与朋友联机) | 7.2.14～7.2.20 | 0/7 | 面板环境联机、真实队伍与领地、卸载重启、接替和朋友试玩 |
| [第六组](DEVELOPMENT_PLAN.md#第六组--forge-版本对照与交付) | 7.3.1～7.3.3、7.4.1～7.4.3 | 0/6 | 具体版本对照、已知限制、可复验的安装与回退步骤及最终 JAR |

## 执行与试玩

- 每组开始和结束更新交接与 A～C 计数，按原编号记录实际版本、命令、反馈和未测范围。只有满足原完整条件才更新上表对应的原始计数。
- 测试问题先复现和修复，再复查受影响的功能与文档。面板服和隔离副本分别记账。
- 面板调查仅限只读。涉及备份、停启、安装或恢复时先核对授权范围及维护安排。优先使用独立副本，未获准变更正式服时不执行相关操作。
