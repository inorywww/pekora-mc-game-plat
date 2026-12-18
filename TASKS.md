# 阶段 4C · 暂停、重连与换人

**4C 已完成 6/6（513f19c）。审查修复 4/4 已验证，待提交。**

[开发计划](DEVELOPMENT_PLAN.md#4c--暂停重连与换人) · [阶段 4B 验收记录](PROGRESS.md#阶段-4b-记录) · [玩法设计](GAME_DESIGN.md#4-离开让座与恢复) · [讨论清单](DISCUSSIONS.md)

## 4C 执行清单

每次默认推进一个小任务，通过对应单测、构建或联机检查并记录结果后再勾选。全部 6 项通过后归档至 `PROGRESS.md` 并邀请用户手动试玩。

| 完成 | 编号 | 任务 | 分钟 | 单项验收 |
| --- | --- | --- | --- | --- |
| [x] | 4C.1 | 引擎对局快照、主动让座与席位接替 | 20～30 | 纯 Java 版本化快照导出与暂停态恢复（校验 122 张牌唯一、剩余时限与随机流，拒绝损坏或未知版本）；支持主动让座、离线/空席接替、同局禁跨席窥牌与旧操作者立即失效，纯 Java 单测全过。 |
| [x] | 4C.2 | 方块实体 NBT 持久化与坏档保护 | 20～30 | `TableBlockEntity` 读写带格式版本的对局快照；区块卸载不丢局、拆桌清档；未知版本或损坏快照原样保留不静默覆盖并给出可读提示，根工程单测通过。 |
| [x] | 4C.3 | 对局中自动归位、暂停/恢复与结算房主交接 | 25～30 | 暂离/死亡/切维度保留绑定；右键本桌或任一配套椅子自动归位，缺椅提示补放；全员离座暂停、到齐自动恢复、未齐可手动恢复；终局原房主缺席按在座席位顺延房主。 |
| [x] | 4C.4 | FTB Teams 可选联动、清档确认、让座与替补界面 | 25～30 | 隔离加载 FTB Teams 同队判定；按已确认规则校验清档、让座与替补权限；界面补齐二次确认清空、让出座位、手动恢复与替补入口，旧操作者接替后立即清空私牌与权限。 |
| [x] | 4C.5 | 双端实机验证：自动归位、停服重启与暂停恢复 | 20～30 | 独立服双客户端实测中场下座点击他椅/桌面自动归位、拆椅补椅提示、全员下线停服重启后暂停且手牌/剩时/牌堆一致、手动恢复与全员到齐自动恢复。 |
| [x] | 4C.6 | 三人实机验证：让座、替补、清档与 4C 综合验收 | 25～30 | 独立服三客户端实测主动让座/离线替补继承手牌与回合、原操作者重连无法夺回或窥牌、跨席禁接替、二次确认清档不结算、终局房主交接与干净发布 JAR 检查。 |

## 当前步骤与交接

- 用户授权的 4 项修复均已完成，涉及登录与读档在线状态、替补挂载顺序、断线宽限存档和异常 NBT 保护。基线 `513f19c`，修复尚未提交。
- `./scripts/gradle17 --offline clean test jar` 通过 193 项，三端联调 `python3 .local/check4cfix2/run.py` 通过（仅本机临时脚本），进程均已退出。详见 [4C 验收](PROGRESS.md#阶段-4c-记录)。

- 阶段 4B 已提交推送至 `044bedc`，旁观退出修复已本地提交至 `6bdf42d`（分支 `cursor/room-panel-input-00b2`）。
- 2026-12-18 用户确认全部 5 项 4C 权限与边界规则（已写入 `DISCUSSIONS.md` 与 `GAME_DESIGN.md`），看板已轮换为阶段 4C。
- **4C.1 已完成并通过验证（1/6）**：在 `engine` 新增 `ColorCardsSave`（格式版本 1）、`SnapshotException`（`UNSUPPORTED_VERSION` / `CORRUPTED`）与 `PersistenceAndSeatControlTest`（4 项），扩展 `ColorCardsGame` / `ColorCardsRound` / `RoundSeats` / `CardZones` / `Lightning` / `TurnOrder` / `DecisionClock` / `RoundDecisions` / `DecisionTimeout` / `RoundRandom` 支持无副作用快照导出、暂停态恢复、主动让座、离线/空席接替与同局防跨席窥牌。运行 `./scripts/gradle17 --offline test` 全绿（根工程 21/21、`engine` 161/161）。尚未接入 MC NBT、方块实体与界面。
- **4C.2 已完成并通过验证（2/6）**：新增 `ColorCardsNbt`（版本化 `CompoundTag` 编解码，使用稳定 `FormatVersion=1`、`GameId="color_cards"`、卡片/颜色键名）与 `TableMatchStorage`（隔离保管活跃会话与坏档/未知版本原始 NBT）；扩展 `ColorCardsSession` 维护席位椅位映射、`playerNames` 动态记录与脏标回调；接入 `TableBlockEntity`、`TableBlock`（仅真拆桌时经 `onRemove -> clearMatchOnBreak` 清档，区块卸载保留存档）、`ChairInteraction` 与 `RoomViews`（存在被保护坏档时阻断新开覆盖并提示原因，中英语言键同步）。执行 `./scripts/gradle17 --offline test jar` 全绿（根工程 24/24、`engine` 161/161，新增 `ColorCardsPersistenceTest` 3 项，发布 JAR 共 183 个条目且无测试/联调类）。尚未在真实服务端重启验证存档读写（留待 4C.5）。
- **4C.3 已完成并通过验证（3/6）**：新增 `ActiveMatches`（追踪已加载活跃桌，确保先离座再下线也能及时转 `OFFLINE`）与 `ColorCardsManageRequest`（`ColorCardsNetwork` 升级至 v2，支持 `RESUME` 手动恢复）；扩展 `ChairInteraction` 与 `RoomViews` 支持对局中右键桌面或任一配套椅子按本人绑定自动归位（缺椅保留绑定并提示补放，桌信息提示不再覆盖缺椅提示）；扩展 `SeatEvents` 将死亡与切维度统一按在线暂离（`AWAY`）处理；扩展 `TableBlockEntity.rebuildRoom` 实现终局/清档后按真实在座重建房间与房主顺延；在 `ColorCardsUiLayout`/`ColorCardsScreen` 补齐暂停态「手动恢复对局」按钮及中英文语言键。执行 `./scripts/gradle17 --offline test jar` 全绿（根工程 25/25、`engine` 161/161，发布 JAR 共 187 个条目无测试或联调类）。尚未进行真实双端自动归位与停服重启实测（留待 4C.5）。
- **4C.4 已完成并通过验证（4/6）**：新增 `TeamAccess`（默认无队伍绝不互认）与可选隔离桥接 `FtbTeamsBridge`（`dev.gameplat.forge.compat.ftbteams`，仅 `ModList.isLoaded("ftbteams")` 时加载并安全回退）、`MatchPermissions`（完整落地 5 项已确认权限规则）；升级 `ColorCardsSnapshot` / `ColorCardsUpdate` / `ColorCardsManageRequest` / `ColorCardsNetwork`（v3）支持空席（`SeatStatus.VACANT`）、状态标签（`暂离`/`离线`/`空席`）与按接收者下发的 `ManageCaps`；`ColorCardsSync.handleManage` 实现服务端权威的 `YIELD`（立即下座并清旧视图）、`CLEAR`（不结算清档并重建房间）与 `TAKE_OVER`（先验椅位再接替并自动落座展牌）；`ColorCardsUiLayout` 与 `ColorCardsScreen` 新增右侧管理按钮列与居中二次确认弹窗（`Esc` 第 0 层优先取消弹窗），同步 11 组中英语言键。执行 `./scripts/gradle17 --offline test jar` 全绿（根工程 27/27，新增 `MatchPermissionsTest` 2 项；`engine` 161/161；发布 JAR 共 198 个条目无测试或联调类）。尚未启动 Minecraft 做多端实机验收（留待 4C.5 与 4C.6）。
- **4C.5 已完成并通过双端两阶段实机验证（5/6）**：隔离目录 `.local/check4c5/`（独立服 `127.0.0.1:25566` + `TableA`/`TableB`，总耗时 1 分 34 秒，两阶段全部 6 个进程退出码为 0）：
  - **Phase 1**：`TableB` 对局中潜行下座，点击东椅（非原椅）自动归位回北椅并恢复手牌；拆掉北椅后右键桌面保持绑定且不强制进旁观，补回北椅后右键桌面自动归位；双端离线后服务端自动暂停（`pausedRemainingMs=25259`）并执行真实 `stop` 停服保存全维度；
  - **Phase 2**：重启同一服务端读取磁盘 NBT，校验 `TableId`/`RoundId`/顶牌/牌堆/双方手牌与剩余时限（`25259 == 25259`，零误差）一致且暂停冻时不扣秒；`TableA` 重启后点东椅自动回南椅，点击「手动恢复对局」成功解除暂停；再次下座暂停并等 `TableB` 右键桌面归位后验证全员到齐自动恢复；
  - 目视核对截图 `.local/check4c5/tmp09et5kru/screenshots/paused_after_reload.png`，发现窄窗口下右侧「让出座位」按钮（原 `y=44`）与顶栏居中框底边（`y=56`）略微擦边，已将 `ColorCardsUiLayout.manageButtons` 起始纵坐标调至 `y=62` 并复跑单测通过。
- **4C.6 已完成并通过三人实机综合验收，阶段 4C 全部完成（6/6）**：隔离目录 `.local/check4c6/`（独立服 + `TableA`/`TableB`/`TableC`，耗时 1 分 18 秒，4 进程均退出码 0），实机抓出并修复空席接替 NPE 与二次确认弹窗文字穿透两处缺陷，验证主动让座、非同队接手空席、防跨席窥牌、二次确认清档不结算、同队离线替补原房主与结算房主顺延。干净构建 `./scripts/gradle17 --offline clean test jar` 全绿（根工程 27/27、`engine` 161/161），发布 JAR `318,126` 字节 / 198 条目干净无污染；2026-12-18 用户已在本地独立服 + `TableA`/`TableB` 完成 4C 手动试玩并确认无问题。
- 下一步：按用户授权轮换看板进入 **4D · 结算与重开**（世界级独立战绩持久化、稳定结算 ID 防重复记分、重启去重验证与四色牌胜场榜展示）。
