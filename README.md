# Pekora Game Plat

Pekora Game Plat（模组 ID `pekora_game_plat`）是 Minecraft Java 版的多人桌游模组。玩家在世界里放下桌子，和朋友围桌入座，在桌面上看公共牌，在自己的界面里看手牌。

**现在能玩什么**　[四色牌](docs/games/color_cards/README.md)支持 2～8 人个人战，按胜场排名。[斗地主](docs/games/doudizhu/README.md)固定三人，按累计净积分排名。这两款游戏都可以中途离席、断线续局或找朋友接替。[德州扑克](docs/games/texas_holdem/README.md)支持 2～8 人，按累计净收益排名，真人离席后保留原座位。

**开第一局**　摆好专属牌桌和配套椅子，右键椅子入座。第一位真人是房主。等其他真人准备好，点「开始游戏」只用已坐下的成员。想单人玩，摆够椅子后点[补齐并开局](docs/common/gameplay.md#房主与准备)，无需安装其他模组。

**可选陪玩**　两端装好[车万女仆](docs/common/development.md#可选女仆联动)，把自己的女仆切到[桌游陪玩](docs/common/gameplay.md#车万女仆入座)。她坐下后自动准备。[长期战绩](docs/common/gameplay.md#5-积分与战绩)只统计全真人开局。

[读条和自动操作](docs/common/gameplay.md#自动操作与公开展示) · [报单提示](docs/common/gameplay.md#报单提示) · [掉线与托管](docs/common/gameplay.md#陪玩离场与恢复)

> 升级前停服备份世界和原 JAR。服务端与所有客户端使用同一份 JAR，核对完整 SHA-256。详见[当前版本与升级](docs/compatibility/README.md#当前版本与升级)和[旧局与回退](docs/compatibility/README.md#四色牌存档与回退)。

## 从哪里开始

| 我想做什么 | 入口 |
| --- | --- |
| 玩四色牌 | [四色牌桌与通用桌游椅](docs/games/color_cards/play.md#生存合成) · [四色牌规则](docs/games/color_cards/rules.md) |
| 玩斗地主 | [斗地主牌桌合成](docs/games/doudizhu/rules.md#生存合成) · [叫地主示例](docs/games/doudizhu/rules.md#叫地主与抢地主) · [本机三人联机](docs/common/development.md#本机三人联机测试) · [讨论与计划](docs/games/doudizhu/README.md) |
| 玩德州扑克 | [德州扑克桌合成](docs/games/texas_holdem/rules.md#生存合成) · [八席摆法](docs/games/texas_holdem/README.md#八席长圆桌) · [一手完整牌例](docs/games/texas_holdem/README.md#一手完整牌例) |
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
