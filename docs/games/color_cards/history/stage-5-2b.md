# 四色牌 5.2 · 动画验收（第 17～32 项）

[返回目录](../README.md)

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

[前序 5.2.1～5.2.16](stage-5-2a.md)
