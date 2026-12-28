# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **阶段 11 德州扑克完成 46/50 项、6/9 组，玩家验收 1/4。T1 已通过，T2、T3、T4 均按玩家要求暂缓，不自动启动。**

[九组计划](docs/games/texas_holdem/plan.md#第九组-综合验收) · [第九组证据与限制](docs/games/texas_holdem/stage11.md#第九组-综合验收)

| 接手项 | 现场 |
| --- | --- |
| 基线 | Mac `feature/texas-holdem`，第九组开工干净。锁定 `d155abdd7b25530fd9beaf11ecfa417ff9d8eedd`，其后本轮仅更新验收文档 |
| 授权 | 本轮限第九组，按批本地提交。不推送、合并、共享、发布或改服，清理前先列范围并确认。保留常驻试玩世界和女仆依赖 |
| 分工与结论 | 主 Agent 负责候选、串行联调、回归、Bugbot 流程本地审查和交接。11.3.30～33 通过，独立执行 1,741 项，两次日常构建与独立构建 JAR 指纹一致。所有隔离客户端及测试服已退出 |
| 续接 | 首个未完成项 11.3.17 T2，另有 11.3.23 T3、11.3.34 操作录像与视角复核、11.3.35 T4。等待玩家指定恢复哪项。自动审批曾因与 T2 共用入口拒绝脚本录制。没有体验反馈不勾相应任务、11.3 或阶段 11 |

**恢复现场**　先用 `git status -sb -uall`、`git log -1 --oneline`、`git diff --stat d155abd` 核对现场。证据在 `.local/holdem-g9/`，独立构建在 `.local/checks/20261228-210110-33cff920/`。按[德州牌桌联调](docs/common/development.md#德州牌桌联调)使用独立副本或新用例名。候选变化先复核影响范围，独立回归用 `python3 -B scripts/maintenance/verify.py fresh`，文档用 `python3 -B scripts/docs/check.py --compare 6e6cdb7`。

## 独立待反馈与暂缓事项

- [11.3.35 T4](docs/games/texas_holdem/plan.md#四次玩家试玩与验收) 仅在玩家要求时启动。锁定候选隔离副本双端真人记榜，下注后离席、停服、重启归位，打完再重启核账，混合重开并查两款旧桌。
- [11.3.23 T3](docs/games/texas_holdem/stage11.md#第七组-电脑与女仆) 仅在玩家要求时启动。`-PtrioHoldem -PtrioHoldemCompanions -PtrioHoldemPlay` 先 server、A 补齐七电脑，正常退出停服后另取新名，三端均加 `-PwithMaid` 按 server、B、A 开混合局。观察 B 离线、托管、归位，女仆换工作及全员离席暂停。
- [11.3.17 T2](docs/games/texas_holdem/stage11.md#第六组-操作与表现) 仅在玩家要求时启动。四端另用新名称，`-PtrioHoldem -PtrioHoldemUi -PtrioHoldemPlay`，按 server、B、C、A 启动。A 真人操作，B、C 脚本联机。先双人，回房再三人，检查下注、全下、等待查看与结算。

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
