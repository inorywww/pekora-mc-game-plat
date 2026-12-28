# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **阶段 11 德州扑克完成 46/50 项、6/9 组，玩家验收 1/4。T1 已通过，第六组 11.3.17 T2 两场已结束，第三轮反馈已修复，原生窗口七电脑试玩已重开，待玩家复验。T3、T4 仍暂缓。**

[T2 记录与修复复验](docs/games/texas_holdem/stage11.md#t2-玩家验收) · [九组计划](docs/games/texas_holdem/plan.md#第六组-操作与表现) · [第九组证据与限制](docs/games/texas_holdem/stage11.md#第九组-综合验收)

| 接手项 | 现场 |
| --- | --- |
| 基线 | Mac `feature/texas-holdem`，本轮起点 `e69ca4b`。上一轮试玩已结束，存档保留 |
| 授权 | 11.3.17 每手结算居中并延长、移除圆环中间两行、放大顶部信息，保存关闭后验证并重开七电脑试玩。仅本地提交，不推送、合并、发布、共享或改服，清理前先列范围并确认 |
| 分工 | 主 Agent 负责结算时钟、界面、测试、文档、本地复查和重开试玩。保留常驻试玩存档和女仆依赖 |
| 续接 | 首个未完成项 11.3.17。核对 `git diff HEAD --stat`、`.local/holdem-result/` 和 `lsof -nP -iTCP:25566`。等待玩家反馈，不重复启动[七电脑试玩](docs/common/development.md#德州牌桌联调)，不勾 T2 或 T3 |

**当前试玩**　`huiPlay2` 已按玩家要求关闭，全部维度保存，保留原存档。新例 `huiPlay3` 已启动本机服和简中 A，玩家自行点「补齐并开局」。核对 `run/trio/server/automation-huiPlay3/`、`.local/holdem-result/huiPlay3/{server,a}.log`，勿打断游戏。玩家要求结束后，确认对应实例，A 退出后从 `.local/holdem-result/huiPlay3/console` 输入 `stop`，核实保存及端口释放。

**恢复现场**　先用 `git status -sb -uall`、`git log -1 --oneline`、`git diff --stat d155abd` 核对现场。第九组证据在 `.local/holdem-g9/`，独立构建在 `.local/checks/20261228-210110-33cff920/`。按[德州牌桌联调](docs/common/development.md#德州牌桌联调)使用独立副本或新用例名。候选变化先复核影响范围，独立回归用 `python3 -B scripts/maintenance/verify.py fresh`，文档用 `python3 -B scripts/docs/check.py --compare 6e6cdb7`。

## 独立待反馈与暂缓事项

- [11.3.35 T4](docs/games/texas_holdem/plan.md#四次玩家试玩与验收) 仅在玩家要求时启动。锁定候选隔离副本双端真人记榜，下注后离席、停服、重启归位，打完再重启核账，混合重开并查两款旧桌。
- [11.3.23 T3](docs/games/texas_holdem/stage11.md#第七组-电脑与女仆) 仅在玩家要求时启动。`-PtrioHoldem -PtrioHoldemCompanions -PtrioHoldemPlay` 先 server、A 补齐七电脑，正常退出停服后另取新名，三端均加 `-PwithMaid` 按 server、B、A 开混合局。观察 B 离线、托管、归位，女仆换工作及全员离席暂停。
- [11.3.17 T2](docs/games/texas_holdem/stage11.md#第六组-操作与表现) 两场流程通过，修复后已自动复测，结算位置、时长与顶部字号待复验。

## 旧看板索引

以下标题仅保留旧链接。完整阶段状态见[进度表](PROGRESS.md#现在到哪了)，合并与交付沿革见[更新记录](docs/history/project.md#更新记录)。

### 两款游戏报单与四色牌雷暴

已归档。[CR3.4 玩家验收](docs/games/color_cards/plans/last-card-storm.md#cr34-玩家试玩)通过。后续使用原试玩世界时保留[车万女仆](docs/common/verification.md#阶段-9-最终验收)。

### 当前计划 · 四色牌游玩反馈

已归档。[GF8.6 玩家最终验收](docs/games/color_cards/history/game-feel.md#gf86-玩家最终验收)已通过。

### 阶段 9 内置 AI 与车万女仆

已归档。[六组计划](docs/common/ai_plan.md)与 [9.4.4 玩家最终验收](docs/common/verification.md#阶段-9-最终验收)已通过。

### 阶段 7 分组

已按[朋友自用范围](docs/compatibility/stage7.md#朋友自用验收结论)验收。原任务与调整后范围分开记录。

#### 原六组记录

[原六组与完成条件](docs/compatibility/history/handover.md#原六组记录) · [A～C 对应关系](docs/compatibility/plan.md#朋友自用验收)
