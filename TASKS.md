# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **阶段 11 德州扑克完成 46/50 项、6/9 组，玩家验收 1/4。T1 已通过，第六组 11.3.17 T2 两场已结束，布局与齿轮已修复，正式电脑试玩待反馈。T3、T4 仍暂缓。**

[T2 记录与修复复验](docs/games/texas_holdem/stage11.md#t2-玩家验收) · [九组计划](docs/games/texas_holdem/plan.md#第六组-操作与表现) · [第九组证据与限制](docs/games/texas_holdem/stage11.md#第九组-综合验收)

| 接手项 | 现场 |
| --- | --- |
| 基线 | Mac `feature/texas-holdem`，本轮起点 `183ccc5`。上轮 T2 两场已回房，隔离服正常保存退出 |
| 授权 | 11.3.17 修复德州布局和齿轮，用正式电脑 AI 重新启动试玩。仅本地提交，不推送、合并、发布、共享或改服，清理前先列范围并确认 |
| 分工 | 主 Agent 负责界面和测试驱动、自动回归、实机检查、Bugbot 本地复查、正式电脑试玩和交接。保留常驻试玩存档和女仆依赖 |
| 续接 | 首个未完成项 11.3.17。先核对 `git diff HEAD --stat`、`.local/holdem-ui-fix1/` 和 `lsof -nP -iTCP:25566`。用 [正式电脑试玩入口](docs/common/development.md#德州牌桌联调) 的 `huiPlay1` 收集布局、齿轮和多轮下注反馈。无反馈不勾 T2 或 T3 |

**当前试玩**　`huiPlay1` 用 `-Ptrio -PtrioTest=huiPlay1 -PtrioHoldem -PtrioHoldemCompanions -PtrioHoldemPlay` 分别启动 server 和 A。已核实 `run/trio/server/automation-huiPlay1/seated`、`online-a` 和实际 1920×1080 窗口。玩家点击「补齐并开局」后自行操作。保持本机回环服和 A 运行，勿重复启动。结束时先复核端口、该次日志和玩家退出状态，仅在该服仍运行、控制管道有读端时向 `.local/holdem-ui-fix1/huiPlay1/console` 发送 `stop`，核实保存和端口释放。

**恢复现场**　先用 `git status -sb -uall`、`git log -1 --oneline`、`git diff --stat d155abd` 核对现场。第九组证据在 `.local/holdem-g9/`，独立构建在 `.local/checks/20261228-210110-33cff920/`。按[德州牌桌联调](docs/common/development.md#德州牌桌联调)使用独立副本或新用例名。候选变化先复核影响范围，独立回归用 `python3 -B scripts/maintenance/verify.py fresh`，文档用 `python3 -B scripts/docs/check.py --compare 6e6cdb7`。

## 独立待反馈与暂缓事项

- [11.3.35 T4](docs/games/texas_holdem/plan.md#四次玩家试玩与验收) 仅在玩家要求时启动。锁定候选隔离副本双端真人记榜，下注后离席、停服、重启归位，打完再重启核账，混合重开并查两款旧桌。
- [11.3.23 T3](docs/games/texas_holdem/stage11.md#第七组-电脑与女仆) 仅在玩家要求时启动。`-PtrioHoldem -PtrioHoldemCompanions -PtrioHoldemPlay` 先 server、A 补齐七电脑，正常退出停服后另取新名，三端均加 `-PwithMaid` 按 server、B、A 开混合局。观察 B 离线、托管、归位，女仆换工作及全员离席暂停。
- [11.3.17 T2](docs/games/texas_holdem/stage11.md#第六组-操作与表现) 两场流程通过，修复后已自动复测，待本次试玩反馈。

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
