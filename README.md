# Pekora Game Plat

Pekora Game Plat（模组 ID `pekora_game_plat`）是一个计划在 Minecraft Java 版中实现的多人桌游模组。玩家在世界里放下桌子，和朋友围桌入座，在桌面上看公共牌，在自己的界面里看手牌。

目前处于早期开发阶段，还不能游玩。当前进度和已验证范围见 [开发进度](PROGRESS.md)。

## 第一次试玩

首款游戏计划采用颜色与符号匹配的出牌玩法，使用原创卡面。第一次试玩的标准是两名玩家能在独立服务器上完成一局，并在同一张桌子上再开一局。

1. 放置桌子，两人分别入座并准备。
2. 服务端发牌。每个人只收到自己的手牌和对局公开信息。
3. 玩家轮流出牌或摸牌，由服务端判断操作是否合法。
4. 对局结束后显示结果，清理上一局的状态，再次准备。

先用简单界面验证玩法，再加入立体牌堆、出牌动画和适合《剑与王国》的中世纪主题。计划通过资源包更换外观，后续游戏可以复用房间与座位逻辑。对局支持断线恢复和真人替补的设计已确定。首款游戏的牌组和特殊效果待定。

计划按游戏划分内部模块，为棋盘、骰子等玩法保留扩展空间。同一 Minecraft 版本和加载器下，所有内置游戏随一个 JAR 发布。

## 开发与兼容性

| 项目 | 当前选择 |
| --- | --- |
| 游戏 | Minecraft Java 版 1.20.1 |
| 开发基线 | [Forge 47.4.28](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html) |
| 工具 | JDK 17、Cursor、Forge MDK 自带的 Gradle Wrapper |
| 测试计划 | 先在 Mac 上运行独立服务端和两个客户端，再到 Windows 的目标整合包中验证 |

计划尽量兼容 Forge 47.2.x～47.4.x。开发基线不代表最低要求，目前没有经过验证的兼容版本。《剑与王国》是首个适配目标，基础玩法计划可独立运行。

## 从哪里开始

- 想了解入座、替补、续局和计分，查看 [玩法设计](GAME_DESIGN.md)。
- 想了解模块、网络同步和存档，查看 [工程架构](ARCHITECTURE.md)。
- 回顾已确认和待定的选择，查看 [设计讨论清单](DISCUSSIONS.md)。
- 想知道下一步能体验什么，查看 [开发进度与验收标准](PROGRESS.md)。
- 查看每阶段的任务、依赖和交付条件，打开 [详细开发计划](DEVELOPMENT_PLAN.md)。
- 接手开发或开启新会话，先读 [项目接手指南](AGENTS.md)，再核对实际进度。
- 想看参考项目 MChjong 中可以借鉴的代码，查看 [MChjong 可借鉴代码索引](MCHJONG_REFERENCE.md)。仅供借鉴，不是实现规范。
- 想了解项目已经发生的变化，查看 [更新日志](CHANGELOG.md)。

## 本地开发

在项目根目录使用 Cursor 的「终端 → 运行任务」选择 Pekora Game Plat 任务。macOS 上也可运行下列命令。脚本只为当前进程选择 JDK 17，不修改其他项目的环境。

```sh
./scripts/gradle17 --version
./scripts/gradle17 :engine:test
./scripts/gradle17 build
./scripts/gradle17 runClient
./scripts/gradle17 runServer
```

客户端和独立服务端分别在两个终端启动，工作目录为 `run/client` 和 `run/server`。首次运行需联网，首次启动服务端前需自行阅读并接受 [Minecraft EULA](https://www.minecraft.net/eula)。仅在本机测试时请在服务端工作目录的 `server.properties` 设置 `server-ip=127.0.0.1`。在服务端控制台输入 `stop` 正常停服。

Windows 在 JDK 17 环境用 `gradlew.bat` 替代脚本。发布时只取根目录 `build/libs` 下的模组 JAR，engine 子工程无需额外安装。

### 构建产物

| 项目 | 当前值 |
| --- | --- |
| 版本 | Minecraft 1.20.1 · Forge 47.4.28 · Gradle 8.8 · ForgeGradle 6.0.42 · JDK 17 |
| 产物 | `build/libs/pekora_game_plat-0.1.0-SNAPSHOT.jar`，3,307 字节 |
| SHA-256 | `e40391f132c3262674e3f82d8afefce7d352e54b8f941dcf130936b604912870` |

构建是可复现的：源码不变时，重新构建得到相同的校验值。

### 常见问题

- 构建报 `NoSuchFileException` 并指向一个已不存在的 Gradle 目录：说明连上了旧的 Gradle 守护进程。运行 `./scripts/gradle17 --stop` 后重试。
- 首次运行报 `zip END header not found` 或网络超时：通常是下载中断造成的，重试一次即可。
