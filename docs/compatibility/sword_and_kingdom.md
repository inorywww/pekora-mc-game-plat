# 《剑与王国》客户端与面板服调查

2026-12-23 · [兼容性策略 C5](../../DISCUSSIONS.md#兼容性策略) · [阶段 7 计划](plan.md#阶段-7--朋友联机与整合包验证)

**两端均为 Minecraft 1.20.1、Forge 47.4.20。** 面板标注服务端整合包为 **1.22.1**，Windows 客户端发行号尚未独立确认。调查时两端均未安装 Pekora。下文记录安装前的对照环境，安装与联机结果另见[兼容性记录](history/stage7.md#兼容性记录)。

## 版本与证据

| 项目 | Windows 客户端 | 面板服 |
| --- | --- | --- |
| 依据 | 玩家提供的 Windows 只读报告，核对 PCL 实例、原始 RAR 和运行日志 | 面板只读查看文件管理、控制台状态、启动命令展示和备份列表 |
| 整合包 | 《剑与王国》，原包标识见下方 | 「当前整合包」显示 Sword and Kingdom 1.22.1 |
| 游戏与 Forge | 1.20.1 / 47.4.20，PCL 2.12.3 Release Build 383，启用版本隔离 | `unix_args.txt` 指向 `forgeserver`、1.20.1、47.4.20，`logs/kubejs/server.log` 运行栈含 `fmlloader@1.20.1-47.4.20` |
| Java | Microsoft OpenJDK 17.0.15，G1GC，最大堆 17,715 MiB，Xmn 2,657 MiB，未显式指定 Xms | 面板运行环境选中 GraalVM Java 21，启动模板使用 Xms 128M 和按配额取值的 Xmx。未取得运行中 JVM 的完整版本回显 |
| 顶层模组 JAR | 339 个，原包 338 个，另装 Search on MCMOD 0.1.0 | `mods/` 三页分别计 100、100、81 个，共 281 个不同文件名 |
| 运行状态 | 日志报告 357 个模组文件、363 个模组 ID，依赖检查无缺失，已有一次成功联机并正常退出 | 查看时运行正常，20 人上限，面板内存约 6.8 / 12 GiB，磁盘约 2.63 / 50 GiB，CPU 配额 800% |

Windows 原始 RAR 的 SHA-256 为 `6E3F6E94DF31CAFF1C14C9BCD8D1372BAC7F2C8AD913BF5E52E2C05D1F3B493C`。原包 338 个 JAR 与实例对应文件的大小、CRC32 一致。以后可用同一原包重新比对，取得发布说明或原始清单后再补客户端发行号。不要把面板编号套给客户端。

文件数、加载器发现的模组文件数和模组 ID 数分别统计。两端顶层 JAR 相差 58 个，包含客户端专用组件等差异。下表按 Windows 报告与面板文件名核对重点模组，未对两端全部文件逐一校验哈希或确认运行状态。

## 重点模组对照

| 范围 | 两端已核对的版本或差异 | 对四色牌的影响 |
| --- | --- | --- |
| 队伍与任务 | FTB Teams 2001.3.2、Library 2001.2.13、Quests 2001.4.22、XMod Compat 2.1.3 一致 | 用真实队伍核对清档、离线接替和旧玩家重连 |
| 服务端扩展 | 面板服有 FTB Essentials 2001.2.4，客户端未安装 | 对照下方原有未知消息，保留两端各自配置 |
| 脚本与领地 | KubeJS 2001.6.5-build.26、MineColonies 1.20.1-1.1.1197 一致 | 分开测颜色队、FTB 队、殖民地权限和牌局席位 |
| 骑乘与动作 | Quark 4.0-462、Let's Do API 1.2.15、Bakery 2.0.6、Farm & Charm 1.0.14、ParCool 3.3.1.1、Better Combat 1.9.0、Combat Roll 1.3.3 一致 | 换座、起身、退出和旧坐骑释放 |
| 界面与交互 | ApricityUI 1.2.5、JEI 15.20.0.112、Jade 11.13.2、Xaero 小地图 26.2.0 一致 | 重点查看客户端指针、按键及 HUD |
| 区块与存档 | ModernFix 5.27.58、C2ME Forge 0.2.0-forge.9.9.5、FastAsyncWorldSave 2.6、Smooth Chunk 4.1、Chunk Sending 2.8 一致 | 对照真实卸载、正常停服和跨重启恢复 |
| 可选联动 | 客户端未装 FTB Chunks、Touhou Little Maid，服务端顶层未发现对应 JAR | 保持现状，验证缺少女仆也能加载及完整对局。女仆功能留到阶段 9 |

## Windows 画面与输入

第一次对照保留原配置。只在隔离副本中逐项切换条件，记下实际窗口分辨率、同一桌位和视角，复测后还原。

- Windows 11 Pro 25H2，Ryzen 7 9800X3D、RTX 5080、48 GiB 内存。桌面 3840×2160，PCL 初始窗口 854×480，实际游戏窗口大小待测。GUI 缩放 2，FOV 约 90°，强制 Unicode 和原始鼠标输入均开启。
- 渲染与模拟距离各 8，实体距离 100%，粒子减少，Distant Horizons 3.4.1 的 LOD 半径 256。报告记录 44 个资源层，包含 Ashen、Unique Dark、Fresh Animations、Fresh Moves、S&K GUI 适配及 KubeJS 资源。
- Oculus 1.8.0 使用 `photon_v1.3b_snk_curios_precision.1_dh340_models.3.zip`，Custom 调整 43 项，关闭 TAA 和光影实体阴影，开启彩色光照。保留 SNK 阴影、材质缓存和照明补丁。
- Embeddium 0.3.31 开启实体剔除与半透明排序。Rubidium 0.7.1 是其兼容 ID。Entity Culling 1.12.3 开启实体、方块实体、视锥和 Tick 剔除。另有 ImmediatelyFast、AsyncParticles、Particle Core 等。核对转头、远近切换、牌背和汽水反馈。
- Modern UI 3.12.0.1 开启新 GUI 缩放、文字抗锯齿与世界文字着色器。ApricityUI 开启 `blockMouseEventsWhenCursorHidden`。另有 FancyMenu、Dynamic Crosshair、Mouse Tweaks、IMBlocker、背包和地图界面。

| 玩家现有操作 | 和桌游一起检查 |
| --- | --- |
| 左 Alt 释放鼠标，R 绑定 EZActions、Project MACH | 等待时临时看牌、转入本人回合、松开后恢复、R 回正及改键。确认没有双重触发 |
| 左 Ctrl 潜行及 ParCool 动作，左 Shift 冲刺 | 按当前潜行键起身，观察误触、骑乘和坐姿。结合 Yes Steve Model 2.6.5、Player Animator、Not Enough Animations 复测 |
| F4 自由视角，F5 原版视角，F6 建造和任务，F12 Quark 相机，C 缩放，Z 调整 Leawind 镜头 | 默认视角、右键环顾与镜头恢复，检查人物遮挡 |
| Tab 玩家列表、地图放大和建造选取，鼠标多键有其他绑定 | JEI、背包、地图、聊天、Esc 及退出后的输入归还 |

## 面板服与存档

- `server.properties` 指向 `world`，生存模式。调查时 `online-mode=false`、`white-list=false`、`enforce-secure-profile=true`。其他接入限制未核实。记录同名重连和恢复结果，改名只在隔离环境测试。保留服务器原设置。
- 服务端视距和模拟距离均为 6，实体广播倍率 100%，允许飞行，出生点保护半径 0，空闲踢出 0，`sync-chunk-writes=true`。测试卸载前核实区块确实不再加载，排除殖民地等强制加载因素。
- `world/serverconfig/minecolonies-server.toml` 的 `enablecolonyprotection=true`。对照无保护区域、自有和他人殖民地，分别记录放置、右键、入座及拆除结果。只用获准的测试区域与专用测试桌。
- `kubejs/server_scripts/player/player_team.js` 使用原版 Scoreboard，登录时无颜色队的玩家默认加入白队。Pekora 通过服务端 FTB Teams 判断同队。用颜色相同但 FTB 不同队的玩家做拒绝测试，参与者本人和 OP 的清档权限另测。
- `kubejs/server_scripts/mejs/entity_mount.js` 已见分支处理特定怪物、带 `snk_mount` 标记的坐骑和 `snk_player_minecart` 矿车。Pekora 使用 `pekora_game_plat:seat`。已查看的 `block_click.js` 片段处理讲台、营地与任务，未逐行审完。仍需观察实际事件是否被取消。
- 备份管理页显示使用 1/2 个名额，已有一份约一个月前创建的 6.82 GiB 备份，覆盖范围与恢复能力未验证。调查未创建或恢复备份，未上传、修改、重启或执行控制台命令。首次正式服变更前重新核对在线玩家、可用空间、最新备份及回退步骤。

## 安装前已有的异常

| 来源 | 已观察到的现象 | 后续怎样对比 |
| --- | --- | --- |
| Windows 联机 | FTB Teams 提示本地玩家不在已知列表，Architectury 记录 4 次 `ftbessentials:update_tab_name` 未知消息 | 服务端单独装有 FTB Essentials 是可能的解释。核对服务端判定、重连和实际接替结果，勿据此直接增删依赖 |
| Windows 图形与加载 | DH 断线时 SeedGen 注入失败，Forgery 的 `entities_sink_in_falling_fluids` 自动关闭，多处 Mixin 竞争，ApricityUI 状态保存失败，已有模型、音效、动画、标签和光影选项异常 | 记录新增异常首次出现的动作和时间，对照同一配置下未装 Pekora 的副本 |
| Windows 性能与历史记录 | 启动和联机附近有约 8 秒停顿。原包附带的旧 MACH Lite Compat 崩溃报告涉及已移除模组 | 同场景比较新增停顿，按当前启动时间筛日志 |
| 服务端 `logs/kubejs/startup.log`、`server.log` | 启动脚本 12/12，服务端脚本 62/63。仅 `player/music_trigger.js` 第 6 行加载 `ChannelHelper` 失败。队伍和方块右键脚本已加载 | 比较脚本总数、报错位置和新增堆栈，不在本阶段顺带修复原包 |
| 服务端 `logs/latest.log` | 已有 AllTheLeaks 引用检测提示 | 观察同负载多次入座、退出和卸载后的变化，单次提示无法证明持续泄漏 |

## 验证优先级

优先级用于安排复现与排障，执行顺序见[六组计划](../../TASKS.md#阶段-7-分组)。以下风险均待实测。

| 优先级 | 先看什么 | 对应组 |
| --- | --- | --- |
| P0 | 47.4.20 双端加载、Java 17 客户端与 Java 21 专服、无女仆启动、整局与重开、私牌和重复请求、重连与存档、智能鼠标、定制光影下的牌面 | 第二至五组 |
| P1 | 真实 FTB Teams、原版颜色队、脚本和殖民地保护，跨模组骑乘、YSM、区块与实体剔除、中文 HUD 和快捷键 | 第三至五组 |
| P2 | 其他 Forge 小版本的覆盖范围、非阻断的粒子音效与画面细节 | 第四、六组 |

若权限或接替异常导致私牌泄露、误清档或越权，优先按 P0 处理。首次对照保留原包设置，复现后再决定是否需要兼容改动。

## 后续记录方式

每次记录候选 JAR 的 SHA-256、环境和两端版本、测试场景、操作顺序、预期、实际、最短复现、修复与复测结果。保留必要的脱敏日志片段。原始日志、绝对路径、登录信息、玩家标识、面板地址及真实存档不入库。

安装前调查、自动回归、独立环境实测和玩家反馈分开登记。变更候选 JAR 后标明旧结果对应的版本，复测受影响场景。无法访问或未触发的场景继续标为待测。

[返回兼容性目录](README.md)
