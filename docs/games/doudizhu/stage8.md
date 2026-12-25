# 阶段 8 斗地主验收记录

[进度表](../../../PROGRESS.md) · [当前任务](../../../TASKS.md) · [六组计划](plan.md#开发与验收) · [玩法](rules.md)

## 第一组 专属桌与扑克基础

2026-12-25 · 8.1.1～8.1.3 自动验证通过。Mac 源仓库 `feature/doudizhu`，基线 `cb8a8fc`，保留此前未提交的文档重组与概念图。使用项目 JDK 17、Gradle 8.8、Minecraft 1.20.1、Forge 47.4.28 构建。未发布候选包。

### 实现与审查

| 子项 | 实现与验证 |
| --- | --- |
| 8.1.1 | `doudizhu_table` 与 `color_cards_table` 分别绑定游戏，复用实体类型 `table`、外围八格与通用椅。核对创造栏、四向资源、物品、掉落和双语名称。三人准备完成后，斗地主房主看到禁用的「暂未开放」。服务端不签发开局请求、不允许旁观订阅，不启动或恢复四色牌。用真实三席四色牌快照验证错桌时原文保留、同桌能恢复。房间包格式、四色牌协议与存档格式不变。 |
| 8.1.2 | 按四个物理位置绘制、命中，按规则上限计人数。满员时多余的已放椅仅能换座。核对四种空位 × 六种入座顺序、四个桌面朝向与缺椅、示例西→南→北→西、换座后保留准备与逻辑席、房主转移及第四人不触发挂载。房主席位为 3、另两席为 0 和 1 时，房间包往返后仍显示四行、3/3 和正确房主图标。 |
| 8.1.3 | 54 个唯一标识，手牌按点数降序，同点依次黑桃、红桃、梅花、方块。按传入的逆时针逻辑席序轮发 17 轮，末三张为暗底。固定牌序、非法输入、重复种子和 256 个种子的牌张守恒通过。逐牌检查[资源路径和文字回退](assets.md#第一组临时资源)，模拟单张覆盖与重载。 |

审查包含新增文件。共用占位格改用「牌桌」名称，防止指向斗地主桌边时误报为四色牌。原地换桌后，四色牌渲染和回正先校验桌型，准备面板复用时退出不适用的榜单。复查未改四色牌的规则、注册 ID、原有配方或旧档结构。

### 自动验证

以下命令从项目根目录执行。首次沙箱运行无法写入 Gradle Wrapper 缓存锁，改用本机已有缓存离线执行。编译有弃用 API 提示。

```sh
./scripts/gradle17 --offline :engine:test --tests '*GameRegistryTest'
./scripts/gradle17 --offline :engine:test --tests '*GameRegistryTest' --tests '*GameRoomTest' --tests '*Doudizhu*' --tests '*Poker*' \
  :test --tests '*TableSeatsTest' --tests '*RoomPanelTest' --tests '*ChairInteractionTest' --tests '*GuiScaleRegressionTest' \
  --tests '*ClientRoomTest' --tests '*WatchTargetTest' --tests '*ColorCardsPersistenceTest' --tests '*Doudizhu*' --tests '*Poker*' \
  --tests '*TableAimTest' --tests '*TabletopRendererTest' --tests '*ClientTabletopsTest'
./scripts/gradle17 --offline clean build --rerun-tasks
python3 -B scripts/assets/verify_jar.py
```

- 注册测试 5 项通过。首轮集成 109 项，审查后复测 123 项（引擎 24、根工程 99）。统计以 XML 报告中实际运行的测试为准。
- 干净构建全量通过，引擎 249 项、根工程 499 项，共 748 项，失败、错误、跳过均为 0。包括四色牌旧局、房间、网络、桌面与服务端依赖边界。筛选测试与全量回归不重复计数。
- 本地模组 JAR 校验通过，412 个类、133 份资源、150 对中英文键。核对运行类、资源、元数据、翻译参数与方块名称，无额外测试类。
- JDK 17 下运行 `python3 -B scripts/lan/test_sync.py`，临时目录导出、接收、更新和本地数据保护通过。未写入实际共享。另核对 14 份相关文档的 256 条本地链接及锚点、任务勾选和新增文件，`git diff HEAD --check` 通过。

### 未测范围与续接

本组不启动 MC。尚未实测创造栏、摆放与拆除、实际渲染、跨桌操作、资源包重载或三人联机。暂用淡蓝桌面，未增加生存合成配方。未接入斗地主对局，不能发起整局。8.1 父项等第五组 8.3.11 正式资源通过。三次人工试玩留在第四、第五和第六组，阶段 7 另行记录。

下一项为[第二组 8.2.1](plan.md#第二组-牌型与比较)，沿用引擎 `games.doudizhu.cards` 数据，先确定统一牌型结果。花色只用于显示排序。
