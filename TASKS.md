# 阶段 7 · 朋友联机与整合包验证

**尚未开始。** [阶段 6 已归档](PROGRESS.md#阶段-6-归档)，设计 8/8，开发 32/32，分组 6/6。逐项记录见[阶段 6 详细计划](DEVELOPMENT_PLAN.md#阶段-6--田园像素风美术)。

## 当前步骤与交接

- 6.3.6 已完成。用户确认 Windows 第二次试玩没有问题。交接快照为 `10622536a15a`，发布后只更新文档。终验通过 612 项工程测试和 5 项发布检查脚本测试。Mac 重建 JAR 与试玩快照的本机构建产物一致。
- 本轮授权到阶段 6 复验、更新文档、审查和推送为止。开发分支为 `cursor/room-panel-input-00b2`。接手时先运行 `git status -sb -uall`、`git log -1 --oneline`、`git diff HEAD --stat` 核对现场。
- 下一项为 7.1，先确认玩家实际使用的《剑与王国》版本。需要对应的发布包或清单。ZIP 读 `manifest.json` 中的 `minecraft.modLoaders`，MRPACK 读 `modrinth.index.json` 中的 `dependencies.forge`。当前未收到清单，整合包和 Forge 小版本均待确认。
- 阶段 7 启动时再按[详细计划](DEVELOPMENT_PLAN.md#阶段-7--朋友联机与整合包验证)拆分可验证的小任务。分开记录 Windows 开发副本、干净 Forge 安装发布 JAR 和目标整合包三种环境，见[兼容性指南](COMPATIBILITY.md#windows-试玩与整合包联调)。
- 源码仓库使用 JDK 17。按[素材检查步骤](ASSETS.md#田园素材制作与管理)复建并核对候选 JAR。开发客户端仍可用[局域网同步](README.md#阶段-6-的-windows-试玩)，版本号见接收副本的 `.pekora-version`。

## 阶段 7 待办

- [ ] 7.1 记录实际发布包、Forge 和运行环境。
- [ ] 7.2 在干净 Forge 和实际整合包中用同一份 JAR 验证联机与恢复。
- [ ] 7.3 分别验证选定的 Forge 47.2.x、47.3.x 和 47.4.x 具体版本。
- [ ] 7.4 核对按键、座位、光影和可选依赖，整理兼容性与回退说明。
