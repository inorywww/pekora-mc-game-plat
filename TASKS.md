# 当前任务与交接

## 当前步骤与交接

2026-12-28 · **阶段 11 第四组自动检查通过，待 11.3.5 玩家反馈。** [九组计划](docs/games/texas_holdem/plan.md#第四组-长桌动态原型) · [第四组证据](docs/games/texas_holdem/stage11.md#第四组-长桌动态原型)

| 接手项 | 现场 |
| --- | --- |
| 基线 | Mac `feature/texas-holdem`，开工 `0ac49d9`，原型 `6d4bd44`，工具 `208109a`。完成 19/50 项，前三组完成，T1 尚未验收 |
| 范围 | 仅第四组。三个子 Agent 分别负责桌面绘制、HUD、短片与校验工具，主 Agent 负责坐标、分镜、接线、实机调优、验证和本地 Bugbot 流程审查。小批本地提交，不推送、合并、发布或改服，清理前先列范围并确认 |
| 已验证 | 三机位 `g4d` 257 张 1920×1080 原图、3 段短片。两款旧游戏 `holdemG4Final` 各 7 张。原型 3 项、工具 13 项、根工程 1,152 项通过，复用引擎 475 项。正式 JAR 排除演示 |
| 续接 | 已按要求先给短片再启动 `holdem-T1Player01`。先核对 `run/automation/scenes/holdem-T1Player01.log` 与玩家反馈，勿自动关闭窗口或复用旧目录。Tab 双人→八人→四人，1/2/3 换机位，空格暂停，Esc 退出。按钮仅演示 |
| 下一项 | 待 T1 的可读性、桌面比例与节奏结论，按反馈用新用例名同机位复验。未确认不勾 11.3.5 或进入第五组 |

**恢复现场**　按[接手顺序](AGENTS.md#接手顺序)核对，`git log --oneline 0ac49d9..HEAD`。只读核对用 `python3 -B scripts/playtest/holdem.py g4d --check`。另开场景见[原型命令](docs/common/development.md#德州长桌原型)。回归用 `python3 -B scripts/maintenance/verify.py test`，文档用 `python3 -B scripts/docs/check.py --compare 6e6cdb7`。

## 独立待反馈与暂缓事项

- 原试玩世界及女仆依赖保留。正式桌碰撞、实际收包和真实操作待后续组验证。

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
