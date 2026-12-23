# Pekora Game Plat 兼容性指南

这里维护兼容策略、具体环境的验证记录和可复现的冲突。当前进度与待测环境见[进度表](PROGRESS.md#兼容性记录)，设计决定见[讨论清单](DISCUSSIONS.md#兼容性策略)。

## 开发约定

- **C1 接口选择**　优先用 Forge 事件、注册机制及原版公开接口。只有标准接口无法满足需求时再评估 Mixin，记录原因、目标方法和可能影响的交互。
- **C2 可选联动**　按需在 `dev.gameplat.forge.compat` 下按模组分包。确认依赖存在后再加载适配类。入口和公共接口不引用可选模组的类型，独立服不加载客户端代码。未安装联动模组时基础桌游仍应可用。FTB Teams 已按此落地于 `dev.gameplat.forge.compat.ftbteams.FtbTeamsBridge`（缺失或未组队时由 `TeamAccess` 安全回退为不互认，仅本局参与者本人与 OP 可清档、离线席位不允许强行替补）。
- **C3 快捷键**　新增快捷键支持改键，只在对应桌游场景响应。例如回正视角默认用 R，离桌、聊天和打开其他菜单时不消费该按键。避免全局拦截键鼠输入。

## 版本与证据

[构建配置](gradle.properties)指定 Minecraft 1.20.1 和 Forge 47.4.28。[加载声明](src/main/resources/META-INF/mods.toml)允许 Forge 47 系列，兼容目标为 47.2.x～47.4.x。仅对实际验证过的组合记录通过结果。

| 日期 | 环境与范围 | 结果与依据 |
| --- | --- | --- |
| 2026-12-16 | Mac、Java 17、Forge 47.4.28 开发环境 | [阶段 3 验证记录](PROGRESS.md#阶段-3-验证记录)覆盖集成服务端的桌椅交互。独立服启动与停服另有记录，不能据此推断多人或整合包兼容性。 |
| 2026-12-23 | Mac、Java 17、Forge 47.4.28 开发环境 | [阶段 6 回归](PROGRESS.md#阶段-63-记录)覆盖双端换肤、三端接替和恢复、性能及专服加载。 |
| 2026-12-23 | Windows 开发副本，项目配置为 Forge 47.4.28 | [两次试玩](PROGRESS.md#阶段-6-归档)均获玩家确认。开发试玩未独立采集系统配置和版本日志。发布 JAR 和整合包另列。 |
| 2026-12-23 | Windows 候选 JAR 接收 | [第一组](docs/compatibility/stage7.md#每次测试)获用户确认，仅覆盖接收，游戏安装与联机另验 |
| 2026-12-23 | Mac，Forge 47.4.20，Java 17 客户端 | [干净环境记录](docs/compatibility/stage7.md#每次测试)。Java 17 专服入服与注册通过，Oracle Java 21.0.7 专服验证缺模组拒绝、双人整局、第三人接替与重启恢复。快速直连有过超时，重试成功。 |
| 2026-12-23 | Windows，《剑与王国》隔离副本，Forge 47.4.20、Java 17.0.15 | [单人对照](docs/compatibility/stage7.md#windows-单人对照)完成。Control、Test 完整组合都在退出时卡住。Windows 同机双开验证到菜单。 |
| 2026-12-23 | Mac 与 Windows，《剑与王国》仅排除 SeedGen，Forge 47.4.20、Java 17 | [双机首连、入座、断线重连、保存重载与再次加入](docs/compatibility/paired_test.md#双机首次连接与重连)通过。[联合试玩](docs/compatibility/stage7.md#双机联合试玩)完成首局、局中重连和原桌重开。左 Alt 首测失败，[修复后实机复验](docs/compatibility/stage7.md#左-alt-联合复验)通过。[罚摸与输入恢复](docs/compatibility/stage7.md#罚摸动画联合复验)通过，地图需先收起手牌。Windows 临时 8 GiB 参数两次正常退出，原参数稳定性待验。未改面板服。 |
| 2026-12-23 | Mac，Forge 47.4.20、Jade 11.13.2 | [修复候选](docs/compatibility/stage7.md#jade-桌边名称)新建和重载时各 9 个中文标题正确。Windows 完整资源层待实测。 |
| 2026-12-23 | Mac，《剑与王国》Prism 独立副本，Forge 47.4.20、Java 17.0.21.1 | [加载与单人桌椅通过](docs/compatibility/stage7.md#mac-独立副本)。YSM 提示平台不支持，Photon 建立渲染管线失败后关闭。仍需 Windows 验证光影和角色模型。 |

## Windows 试玩与整合包联调

**C5 环境调查完成。** [《剑与王国》两端调查](docs/compatibility/sword_and_kingdom.md)保留客户端原包标识、面板服配置、模组差异、已有异常和测试条件。两端均用 Forge 47.4.20。客户端使用 Java 17，面板运行环境显示 GraalVM Java 21。整合包 1.22.1 仅由服务端面板确认，面板服尚未实测 Pekora。

**C4 继续验证。** [阶段 6 试玩](README.md#阶段-6-的-windows-试玩)已覆盖开发副本。按[阶段 7 联调计划](DEVELOPMENT_PLAN.md#阶段-7--朋友联机与整合包验证)，在[干净 Forge 对照](docs/compatibility/stage7.md#干净-forge-复验步骤)之后继续测试 Windows 整合包副本和面板服，最后补测具体 Forge 版本。每套环境单独记录，按文件 SHA-256 对照构建。原包已有警告与新问题分开归档。

## 冲突记录与解决办法

| 现象 | 适用结论与后续操作 |
| --- | --- |
| DH 3.4.1 与 SeedGen 0.9.1 关闭集成服卡住 | [两端交叉证据](docs/compatibility/stage7.md#保存退出对照)指向原包组合。完整组合退出未通过。[版本核查](docs/compatibility/stage7_parallel.md#m3-退出故障与版本筛选)不支持直接降级。仅在诊断副本排除 SeedGen。完整客户端断开和服务端保存分别验收 |
| 成品服不能全部导出 | 先核实[托管测试实例或仅本机集成服](docs/compatibility/stage7_parallel.md#m4-无需导出面板服的双人方案)的隔离条件。未开放原服或局域网，不用诊断结果替代完整实测 |
| Test-B 菜单两次原生崩溃 | [GLFW 现场](docs/compatibility/stage7.md#windows-已验证的边界)与尝试自动激活时间接近，原因未定。先人工切窗，不与退出卡住合并归因 |
| Jade 指桌边出现原始键 | 旧包中、英文均缺占位方块名称。`50c91f0cde61` 已补齐，[Windows W2](docs/compatibility/stage7.md#windows-w1w5-回报) 诊断副本已人工确认九格和交互 |
| FTB Teams 初始化时 API 为空 | 桥接只预先解析公开方法，每次查询读取当前管理器并核对服务器。未就绪或失败时拒绝同队授权，下次重试。[Mac 隔离复验](docs/compatibility/stage7.md#ftb-teams-修复复验)已通过，真人权限仍待验 |

记录时区分潜在风险、可复现问题与已验证修复。每个问题保留以下信息。

- 环境和版本，包括模组 JAR、Forge、整合包、相关模组、客户端或服务端。
- 最短复现步骤、预期和实际表现，以及相关日志片段。
- 同一 JAR 在干净 Forge 环境和目标环境中的对照结果。
- 临时规避办法、修复版本和复测结果。仅在对照验证后标注冲突来源。
