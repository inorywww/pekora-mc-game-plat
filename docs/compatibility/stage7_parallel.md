# 阶段 7 第三组并行准备

Windows 已按 [W1～W5](windows_w1_w5.md) 复验 Jade 修复候选，见[实际结果](history/mods.md#windows-w1w5-回报)。Mac 的坐标回归、静态核查和版本调查不替代[完整双人验收](stage7.md#双人执行清单)。

## M1 缩放与命中

[GuiScaleRegressionTest](../../src/test/java/dev/gameplat/common/client/GuiScaleRegressionTest.java) 初版 8 组参数、32 项。W3 后新增 854×480 和 1944×1268，现有 12 组参数、48 项。验证房间面板、重叠手牌、分页、按钮与环顾位移。测试模拟窗口密度和 GUI 尺寸，F2 画面尺寸本身不能证明实际 GUI 比例。另见 [Mac 运行时读数](history/mods.md#ftb-teams-修复复验)。

## M2 输入冲突排查

2026-12-23，按 Windows 交接中的版本在 Mac Prism 副本比对配置，用 JDK 17 的 `javap -p -c` 检查模组入口。下列为静态结果，未验证 Windows 实际事件顺序。表内短散列为本机 SHA-256 前 12 位。

| 路径与实查结果 | Windows 复验与通过条件 |
| --- | --- |
| ApricityUI 1.2.5 · `e5b10cafc1f2`。左 Alt 也用于释放鼠标。`CursorReleaseController.tick` 要求没有打开的界面。`shouldBlockScreenMouseEvents` 检查原版鼠标捕获状态，发现调用处涉及视口缩放。Pekora 的 [TableInput](../../src/main/java/dev/gameplat/common/client/TableInput.java) 直接切换 GLFW 光标模式，两个状态不能等同 | W4 在收起面板前后按住、松开 Alt，手动切窗后再松右键。7.2.7 在等待时按住 Alt 跨回合。不能出现指针卡死、错误转头或误点 |
| EZActions 2.0.1.6 · `efd9397da9ad` 和 Project MACH 1.1.13 · `7de0abf85842`。R 与回正重合。`RadialMenu.open/openAtBundle` 和 `ControlPanelKey` 的主开窗路径均会检查已打开的界面。Pekora [快捷键](../../src/main/java/dev/gameplat/forge/client/CardKeyRegistration.java) 只在展开的有效对局、有焦点且没有覆盖层时激活 | 7.2.7 先右键转头再按 R，应仅回正。按住 R 收起再放开，检查无延迟开窗。退桌后原按键功能要恢复 |
| JEI 15.20.0.112 · `2d3a86f503db`、Mouse Tweaks 2.25.1 · `6c27d16aa715`。两者都能在 Forge 点击前置事件中取消已处理的输入，分别取决于 `onGuiMouseClicked` 和 `Main.onMouseClicked` 的结果 | W4 在背包和 JEI 中点按、滚动、拖动，关闭后再点击房间。7.2.8 增测选牌和翻页。一次操作只影响前台界面，不能穿透或留下按下状态 |
| Modern UI 3.12.0.1 · `49fea5995223`。`MixinWindow` 参与 GUI 缩放，`MixinMouseHandler` 分发滚轮事件。配置启用了新缩放 | W3 比较窗口缩放前后同一按钮内外沿、中文标点和悬停。7.2.8 再验重叠手牌与翻页，不应漂移或一次翻多页 |

若复现，保留原键配置、触发顺序、当前界面和录屏。仅在工作副本一次改一个绑定，复测后还原。默认键和改键结果分别登记。W4 没有双人牌局时不能确认局内快捷键兼容。

## M3 退出故障与版本筛选

2026-12-23，按 MC 1.20.1 和 Forge 筛选 [SeedGen 发行记录](https://api.modrinth.com/v2/project/distant-horizons-seedgen/version?loaders=%5B%22forge%22%5D&game_versions=%5B%221.20.1%22%5D)，本轮返回的最高版本是 [0.9.1](https://modrinth.com/mod/distant-horizons-seedgen/version/E0BvmHIp)。本机这份 JAR 和 DH 3.4.1 的 SHA-512 分别匹配发行元数据。SeedGen 的可选依赖范围为 `[3.2,)`，但 `WorldGeneratorInjectorAccessor` 要访问的字段类型为 `java.util.HashMap`。加载器允许加载无法保证字段匹配。

| DH 发行版 | `WorldGeneratorInjector.worldGeneratorByLevelWrapper` | 结论 |
| --- | --- | --- |
| [3.4.1](https://modrinth.com/mod/distanthorizons/version/OyenP0BB) | `ConcurrentHashMap` | 类型不匹配。已有 [Windows 和 Mac 退出对照](history/launch.md#保存退出对照) |
| [3.4.0](https://modrinth.com/mod/distanthorizons/version/2Y2KXD2Z) | `ConcurrentHashMap` | 仅回退一个版本仍不匹配，排除该方案 |
| [3.3.3](https://modrinth.com/mod/distanthorizons/version/6UnEfsRQ) | `HashMap` | 只确认这一处类型吻合。未实测该组合退出，不能据此宣称兼容 |

旧版核对方法为从公开发行文件按范围读取 ZIP 索引和目标类，核对类条目 CRC32 后用 JDK 17 `javap -p -s` 读取字段描述符。未安装或运行旧版。3.3.3 的索引中还缺少 `EDhApiTerrainVertexFormat`。Mac 的 Iris Additions 1.4.0 在 `Features` 中将远景模型支持的最低版本设为 3.4.0，`config/irisAdditionsSettings.toml` 中 `distantHorizonsModelsSupport` 已开启。降级会改变模型支持条件，并不代表启动必然崩溃。Windows 还需核对该选项。

**本轮保持原版本。** 完整客户端先在合格的多人环境做加入、断线、重连和正常退出。单人用仅排除 SeedGen 的诊断副本。若后续有支持 3.4.x 的 SeedGen 或维护方提供匹配组合，先查访问器，再按[退出复测步骤](history/launch.md#保存退出对照)验证两次保存重载、同桌与骑乘状态、Photon 远景及多人断开。保留独立备份和全新测试世界，避免用旧 DH 打开现有缓存或玩家世界。

## M4 无需导出面板服的双人方案

当前无法把成品面板服的程序、模组、配置和脚本整体取回本地。阶段 7 不依赖导出，不改原服，不把客户端的模组目录直接当作专服。以下为可行性评估，尚未开服或联机。

### 首选实测环境

若服务商可在托管侧另建同版空白测试实例，优先让两份完整 Windows 客户端连接该实例。先只确认供应情况、是否收费及能否隔离。另行获准后，核对测试实例与原服的世界目录、端口、数据存储、玩家列表、备份和外部联动相互独立，确认访问范围和身份校验。只给测试实例装同一候选，不带入真实玩家数据。记录 MC、Forge、Java、服务端组件版本与脚本差异。先单人加入、退出和重连，再双人开局，最后验证专服重启。两台电脑同时操作时，Mac 可作第二客机，先核对差异和身份。

### 无专服时可先测输入

本节记录 M4 当时的备选方案。当前先按[双机测试](paired_test.md)执行，Mac 为房主，Windows 为客机。

1. 在 Windows 用现有两份隔离副本。A 运行带集成服的测试世界，B 做客机。由于完整组合已有退出故障，先用两份仅排除 SeedGen 的工作副本排查输入。保留完整副本供真实组合复验。先核实该实例的身份规则与隔离条件。按目标服离线模式验收时确认两个不同测试身份可同时加入并稳定重连，不复用登录会话。
2. **先解决仅本机访问。** 在 Forge 47.4.20 对应的 1.20.1 客户端上用 `javap -p -c` 复核 `IntegratedServer.m_7386_`，它给 `ServerConnectionListener.m_9711_` 传空地址，并启动 `LanServerPinger` 发送组播。Forge 还需检查 IPv6 公告路径。检查本机 [LAN Server Properties 1.11.1](https://www.curseforge.com/minecraft/mc-mods/lan-server-properties/files/4776657) 的全部 17 个类，`Preferences` 有端口、认证、人数等选项，未找到同时限定回环绑定和禁止广播的控制。只填 `127.0.0.1` 直连无法约束主机。
3. 后续可单独验证一个仅供测试的本机启动工具。要求在发布前限定 IPv4 回环且不启动广播，保留正常身份校验，任一限制无法生效时拒绝发布。先在干净环境检查实际 TCP、UDP、组播与退出后端口释放，再按[隔离检查](history/mods.md#身份与隔离)检查工作副本。工具和记录均不进正式 JAR。当前没有验证通过的工具，不直接点「对局域网开放」。
4. 通过隔离检查后，A 从临时世界开局，B 加入、断开并用原身份重连，最后 B 退出，A 保存退出并重载。记录双进程峰值、按键、切窗、字体、手牌、结算和重开。诊断结果可发现问题，不能算作完整包验收。集成服无法证明专服单独重启、面板侧权限或原服脚本兼容。

### 其他条件

- 如果已有同版独立发行包，可沿用[本机专服检查](history/mods.md#身份与隔离)。[作者发布说明](https://www.bilibili.com/video/BV1ckFuz1Egz/)曾提到服务端来源。[BBSMC 1.22.1](https://bbsmc.net/modpack/snk/version/1.22.1)列有 MRPACK 和 ZIP，未核实有与当前客户端匹配的独立专服。面板标注与 Windows 原始 RAR 不能仅凭名称配对。本轮没有下载整合包。
- W5 确认仅一个有效正版账号。两个独立正版账号只在另测双人在线认证时需要。离线玩法按[实际身份与隔离条件](history/mods.md#身份与隔离)验收。
- 若托管测试实例不可用且本机隔离未通过，保留联机待验。不要用正式面板服代测，也不降低现有服务器认证要求。

[返回兼容性目录](README.md)
