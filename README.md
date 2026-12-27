# Pekora Game Plat

Pekora Game Plat（模组 ID `pekora_game_plat`）是 Minecraft Java 版的多人桌游模组。玩家在世界里放下桌子，和朋友围桌入座，在桌面上看公共牌，在自己的界面里看手牌。

**当前可玩内容**　[四色牌](docs/games/color_cards/rules.md)支持 2～8 人联机、断线续局、真人接替和胜场榜。阶段 1～6 已完成，四色牌进入维护。[斗地主](docs/games/doudizhu/README.md)已通过[三人联机验收](docs/games/doudizhu/stage8.md#玩家最终验收)，使用麦田丰收牌桌，可点选、拖选，等待出牌时按住左 Alt 预选。房间内可查看[净积分榜](docs/games/doudizhu/scoring.md#接替结算与排名)。已接入[四色牌转盘](docs/games/color_cards/rules.md#转盘)和[两款游戏的自动操作](docs/common/gameplay.md#自动操作与公开展示)。房间协议 v9、四色牌 v23、斗地主 v5，需两端同时更新。

**单人试玩**　分别摆好四色牌桌和 [2～8 把椅子](docs/games/color_cards/play.md#试玩桌椅)，或斗地主桌和至少 3 把椅子。右键椅子坐下，点击[补齐并开局](docs/common/gameplay.md#普通电脑补位)。其他真人须先准备。无需安装女仆模组。混合局显示本局结果，只有全真人开局才累计战绩。

**女仆陪玩**　两端安装[车万女仆](docs/common/development.md#可选女仆联动)后，主人可把自己的女仆切换到「桌游陪玩」。她会在 8 格内找桌，走到空椅后自动准备。首位真人入座后成为房主，可以直接开局或用电脑补齐。详见[入座和离席规则](docs/common/gameplay.md#车万女仆入座)。

**中途掉线**　仍有真人在座时，连续掉线 5 秒开始[托管](docs/common/gameplay.md#陪玩离场与恢复)，坐回原桌即可接回。在线暂离不会触发托管。最后一名真人离席时暂停。

**版本与实测**　工程版本为 `0.1.0-SNAPSHOT`。下列整合包记录对应先前版本。干净 Forge 47.4.20 已验证双人对局与第三人接替。仅排除 SeedGen 的《剑与王国》隔离副本已完成[双机首局和重开](docs/compatibility/history/paired.md#双机联合试玩)，并复验[左 Alt](docs/compatibility/history/paired.md#左-alt-联合复验)和[罚摸动画](docs/compatibility/history/paired.md#罚摸动画联合复验)。完整组合仍有[保存退出异常](docs/compatibility/history/launch.md#后续整合包处理)。主线的[过渡时间调整](docs/games/color_cards/history/feedback.md#过渡时间调优)和本次[计时专项](docs/common/verification.md#两款游戏计时专项)分别记录。计时与转盘专项均已通过玩家验收，阶段 7 已按[朋友自用范围](docs/compatibility/stage7.md#朋友自用验收结论)通过，未核实的面板服场景单列。

> 更新时请核对 [JAR 的 SHA-256](docs/common/development.md#阶段-7-的候选-jar-交付)。协议和文件名相同的构建仍可能有不同的动画节奏。四色牌新局 124 张，含 4 张闪电和 4 张转盘。v1 旧局为 122 张、2 张闪电，v2 旧局为 124 张、4 张闪电。两种旧局均保留护盾，原桌重开才换转盘。升级前请[备份世界](docs/compatibility/README.md#四色牌存档与回退)，服务端和所有玩家须使用同一份 JAR。

## 从哪里开始

| 我想做什么 | 入口 |
| --- | --- |
| 玩四色牌 | [四色牌桌与通用桌游椅](docs/games/color_cards/play.md#生存合成) · [四色牌规则](docs/games/color_cards/rules.md) |
| 玩斗地主 | [斗地主牌桌合成](docs/games/doudizhu/rules.md#生存合成) · [叫地主示例](docs/games/doudizhu/rules.md#叫地主与抢地主) · [本机三人联机](docs/common/development.md#本机三人联机测试) · [讨论与计划](docs/games/doudizhu/README.md) |
| 查看项目进度 | [进度总览](PROGRESS.md) · [当前任务](TASKS.md) · [更新日志](CHANGELOG.md) |
| 安装和实测 | [候选包交付](docs/common/development.md#阶段-7-的候选-jar-交付) · [兼容性与回退](docs/compatibility/README.md) |
| 参与开发 | [本地构建与试玩](docs/common/development.md) · [开发计划](DEVELOPMENT_PLAN.md) · [Agent 接手指南](AGENTS.md) |

[全部文档](docs/README.md) · [公共平台](docs/common/README.md) · [各款游戏](docs/games/README.md) · [设计决定](DISCUSSIONS.md)

桌面已有立体牌堆、出牌动画和田园像素风主题。可通过[本地资源包](docs/common/assets.md)逐项替换桌布、卡牌、界面和音效。

计划按游戏划分内部模块，为棋盘、骰子等玩法保留扩展空间。同一 Minecraft 版本和加载器下，所有内置游戏随一个 JAR 发布。

## 开发与兼容性

详见[兼容性指南与冲突记录](docs/compatibility/README.md)。

| 项目 | 当前选择 |
| --- | --- |
| 游戏 | Minecraft Java 版 1.20.1 |
| 开发基线 | [Forge 47.4.28](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html) |
| 工具 | JDK 17、Cursor、Forge MDK 自带的 Gradle Wrapper |
| 整合包兼容 | [阶段 7 朋友自用验收已通过](docs/compatibility/stage7.md#朋友自用验收结论) · [原测试范围](docs/compatibility/plan.md#朋友自用验收) |

兼容目标为 Forge 47.2.x～47.4.x。开发使用 47.4.28，候选 JAR 已在干净的 47.4.20 上验证基础玩法。最低支持版本待确定，具体测试组合见[兼容性记录](docs/compatibility/README.md#版本与证据)。
