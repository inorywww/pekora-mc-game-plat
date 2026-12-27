# 阶段 7 · 历次交接

[返回目录](../README.md)

历史工作区与临时命令按当时状态保留。恢复工作请先读[当前看板](../../../TASKS.md)。

## 原六组记录

2026-12-27 · [朋友自用范围验收通过](../stage7.md#朋友自用验收结论)。原始实测保留 2/6 组、10/30 项。剩余 12 项归入 [A～C](../plan.md#朋友自用验收)，另 8 项暂缓。下表保留原任务和当时覆盖范围，实服反馈专项 F 独立计数。

| 分组 | 任务范围 | 已验收 | 完成条件 |
| --- | --- | --- | --- |
| [第一组](../plan.md#第一组--隔离环境与候选-jar) | 7.1.1～7.1.4 | 4/4 | Mac 构建与 Windows 收到的 JAR 一致，开发同步与玩家存档不受影响 |
| [第二组](../plan.md#第二组--干净-forge-47420) | 7.2.1～7.2.5 | 5/5 | 干净 Forge 47.4.20 安装、Java 17/21、双人整局、隐私与恢复 |
| [第三组](../plan.md#第三组--windows-整合包输入与界面) | 7.2.6～7.2.9 | 1/4 | Windows 隔离副本完成输入、界面和操作试玩 |
| [第四组](../plan.md#第四组--光影桌椅与人物动作) | 7.2.10～7.2.13 | 0/4 | 原光影、牌桌渲染、坐姿和整局画面试玩 |
| [第五组](../plan.md#第五组--面板服与朋友联机) | 7.2.14～7.2.20 | 0/7 | 面板环境联机、真实队伍与领地、卸载重启、接替和朋友试玩 |
| [第六组](../plan.md#第六组--forge-版本对照与交付) | 7.3.1～7.3.3、7.4.1～7.4.3 | 0/6 | 具体版本对照、已知限制、可复验的安装与回退步骤及最终 JAR |

## 历次交接

按交接时的版本查记录。下列端口、脚本和路径仅供追溯，交付记录不代表正式服已安装。自动结果见[阶段 7 记录](stage7.md#阶段-7-记录)，环境与朋友自用范围见[验收表](../stage7.md)。

**2026-12-25 · 合入与范围调整**

- `cursor/room-panel-input-00b2` 经授权快进合入 `main`，原主线 `8d7d4d2`，30 个提交及 8 份文档，功能截至 `2d10668`。见[主线回归](../../history/project.md#更新记录)。未更新共享或面板服。
- 按朋友自用范围重新映射原余下 20 项，无重复遗漏。文档 1/1，不增加 A～C 实测。允许并行[斗地主准备](../../games/doudizhu/plan.md#斗地主开工准备)。
- F1 自动过渡调优 1/1，独立于 F 的 24/24。`3e99d84` → `2d10668`，Bugbot、[724 项回归](../../games/color_cards/history/feedback.md#过渡时间调优)及 JAR 检查通过。本地 `dcf581a67657` 当时待体验，未替换共享。

**2026-12-24 · 实服反馈**

`8e291b4` 后 5 组 24 项。用户试玩 `7c166d442e97` 仅反馈等待手牌偏高。`.local/f5/manual.py` 停服后[调整、回归与审查](../../games/color_cards/history/feedback.md#统一试玩与等待手牌调整)通过，按授权交付 `0c4b239c67ca`，未部署。

**2026-12-23 · 候选与双机测试**　以 `074f469` 为基线。先按单人、双机和修复顺序查证据。M、W、T 均为准备工作，不增加原 30 项。两端排除 SeedGen 的诊断副本与原实例分开。

| 交接点 | 结论及入口 |
| --- | --- |
| 6.3.6、C5 | Windows 第二次试玩通过。工程快照 `10622536a15a`。Mac 构建一致，612 项与包检查 5 项通过。[两端调查](../sword_and_kingdom.md)均 Forge 47.4.20，Windows Java 17，面板 GraalVM Java 21。1.22.1 仅服务端确认，C4 另验 |
| 7.1.1、7.1.2、7.1.3、7.1.4 | [隔离交付 4/4](stage7.md#第一组--隔离环境与候选-jar)。`PekoraPlay/Candidates/` 只读加密禁访客，`77951f6ff865` 与构建一致，Windows 用户确认，未附输出 |
| 7.2.1、7.2.2、7.2.3、7.2.4、7.2.5 | [干净 Forge 5/5](stage7.md#第二组--干净-forge-47420)。脚本见[复验步骤](baseline.md#干净-forge-复验步骤)。`.local/phase72/first-*`、`success17.log` 和类加载日志保留。`first-server`、`before-save` 各超时一次，重试通过，原因未定 |
| 7.2.6 | 旧候选 Windows 最大化 F2 为 3840×2054。Control、Test 均卡退出。仅排除 SeedGen 后从备份读回 `450 -60 204` 的桌心，7.45 秒保存，无进行中牌局恢复证据 |
| 7.2.7 初测 | Test 与 Test-B 各 340 个 JAR 一致。12 + 10 GiB 能手动切窗，自动激活附近两次原生崩溃，停止自动抢焦点。Mac A 组 8 类 39 项与干净双端 GLFW 输入通过。B 组单人加载及桌椅通过。回归 386 + 230 |
| Jade | [桌边名称修复](mods.md#jade-桌边名称) `50c91f0cde61`，双语各加 1 键，616 项、发布检查 6 项、交付 14 项通过。Mac Jade 11.13.2 新建/重载各 9/9，Windows 仅 W1 副本换包 |
| M1～M4 | M1 核对 78 类 321 项，M2 静态核对 6 个模组，M3 核对 DH 3.4.1、3.4.0、3.3.3 与 SeedGen 0.9.1，M4 核对 MC 1.20.1、LAN Server Properties 1.11.1 及[双人方案](../stage7_parallel.md#m4-无需导出面板服的双人方案)。Mac 准备 4/4，418 + 230 和包检查 6 项通过。见[缩放、按键、退出及联机评估](../stage7_parallel.md)与[Windows 复验表](../windows_w1_w5.md)。未换 DH，未取回面板服 |
| W1～W5 | [Windows 单人报告](mods.md#windows-w1w5-回报)。Jade、交互、手动切窗与读档通过，W3 缺另一档数值和运行时尺寸，W5 仅一个授权账号且无匹配独立服。两正版账号仅限在线认证专项，目标离线服须能稳定区分两个身份。未改认证和网络范围 |
| FTB Teams | API 为空改为按需查询。含撤权和 854×480、1944×1268 的 94 项通过，439 + 230、包检查 6 项通过。`10faf5eaca77` 只改 FtbTeamsBridge.class。[Mac 复验](mods.md#ftb-teams-修复复验)用真实管理器配临时数据，真人权限与 Windows 当时未测 |
| T1～T4 | `10faf5eaca77` 配对通过。无证书拒绝，原身份可重连。双人准备不代替[联合试玩](paired.md#双机联合试玩)。首局战绩仅一条，7.2.7 右键等正常、左 Alt 两次失效，7.2.8 GUI 2/3 部分通过，7.2.9 首局与重开未提前结项 |
| 左 Alt | [修复候选](paired.md#左-alt-修复候选) `4e06c2aa63c1`，定向 30、全量 673 项。原键、改绑还原、跨回合、反制、选色、分页与失焦[复验通过](paired.md#左-alt-联合复验)。M 先收起再开地图。未启用自动出牌，客机 18:57:34 离开 |
| 罚摸 | [双机复验](paired.md#罚摸动画联合复验) `5d62cc17f789` 沿用 682 项。19:24:05 配对，19:30:48 客机离开。Windows 临时 8 GiB 两次退出正常，原参数稳定性未定。Mac 单独视角、字体与逻辑尺寸当时未补齐 |
| 组外合成 | `5d62cc17f789` 原仅有掉落表。增加两份有序配方、两份解锁进度及 FurnitureRecipeTest。[推送前回归](stage7.md#阶段-7-记录) 684 项、Bugbot 通过。交付[候选](../stage7.md#生存合成与面板服试玩) `23281b776632`，当时 `Candidates/latest.txt` 指向该包，用户自行安装。暂停游戏验收，未更新双机副本或清单 |

**本机诊断线索**

- `.local/phase727/` 的 `inputs.py`、`clone.py create` 与 `macclient.py` 用于 A/B。独立 Prism `Pekora-SNK-Stage7`，337 → 338 个 JAR，原实例 8,197 份文件散列相符。未复制玩家世界和账号。旧脚本锁定旧候选。
- `Pekora-Stage7-Table` 用 `table.py new` 和 `table.py` 核对。YSM 平台警告、Photon 关闭，集成服拒绝 `save-all flush`。暂停后 `saved.py` 读到桌 `1cfdfb8d…`，无骑乘。15:08:57 起退出卡 DH，SIGTERM 未解，仅强制结束该测试进程。现场 `pack/exit-{1,2,3}.log`。`diagprep.py`、`diagclient.py`、`diagnostic/trial.py new` 的[退出对照](launch.md#保存退出对照)重进原桌，两次正常保存，保留 `diagnostic-evidence` 和原组合。
- `.local/phase728/ftb/` 保留 `client.py`、`trial.py new`、`macctl.py leave`、`trial.py` 对应的 `new.log` 与 `reload.log`。未开放局域网。

**双机证据与续局风险**

- T1 检查 337 个 JAR、82 份 KubeJS、六个配对文件和 362 字节 TableB 证书的指纹、用途及身份。交付工具 14 项通过，个人地址、证书、密钥不入库。T2、T3 用 `./scripts/playtest/build-agent`、`./scripts/playtest/tests/check-identities`、JDK 17 的 `python3 -B scripts/playtest/tests/test_link.py -v`。`.local/phase7pair/local_status.py` 直连一次、TLS 两次均为 1/2，不能计为双机登录。
- `.local/phase7pair/diagnostic/` 留有 T4 的 `arrival1.log`、`after.log`、`pack/cross1-seats.json`、`pack/cross2-seats.json`。`cross2.log` 无菜单前置断言失败，同世界分步复验后用户确认。上级目录 `diagnostic-1798016910430327000.log`。`joint_load.log`、`joint_host.log` 记录第二局客机退出后驱动仍出牌。已限空房启动、发牌即停、操作前查双方在线，`check_joint.py` 离线 5 项通过。关闭前先停驱动，避免并发写同一通道。
- 同一 `.local/phase7pair/` 下 `alt-check`、`alt-fix/probe` 复现 NONE → INSPECT，`alt-fix/PenaltyTimingCheck.java` 验证 +2/+4 排程。备份在 `alt-fix/previous`、`penalty/previous`。`PairTest/host.json` 只改 Pekora，419 项复核通过。罚摸日志 `diagnostic-1798024789698204000.log`。结束 PairLink 后 A 离座，`macctl` 执行 leave、quit。退出 0，25567～25569 无监听，原桌有快照，双方无骑乘。
- 原桌第二局未结算，西侧 A、东侧 B。仅在重新获准测试时按[清单](../stage7.md#双人执行清单)核对身份、证书有效期、地址和桌 ID。原流程用 `diagclient.py`、诊断目录 `t2.py` 重载，不传 new，仅忽略确认过的 YSM 平台提示。核实回环与无公告后按[配对及撤销步骤](../paired_test.md#t3-连接与撤销)限时连接，原桌手动续局。
