# 阶段 2 · 放下第一张桌子

**已完成 6/9 · 无正在执行的任务**

已完成至 2.3.1，手动验收通过至 2.2.2。下一项为 **2.3.2 右键桌面反馈**。

[阶段进度与实测](PROGRESS.md) · [开发计划](DEVELOPMENT_PLAN.md) · [桌椅规则](GAME_DESIGN.md) · [执行约定](AGENTS.md)

## 任务看板

| 编号 | 状态 | 工作范围 | 完成前要验证的结果 |
| --- | --- | --- | --- |
| 2.1.1 | 已完成 | 注册四色牌桌、通用椅子及对应物品 | 开发客户端的创造模式物品栏能找到并取出两种物品。此项允许临时缺少模型和翻译 |
| 2.1.2 | 已完成 | 中文名称与临时模型 | 查看物品栏与放置后的名称和外观，确认无缺失贴图。只用简单几何体和原版橡木纹理 |
| 2.2.1 | 已完成 | 多格占地与放置检查 | 成功放置占一层 3×3。检查 3×3×2 净空、流体、边界、高度和中心支撑。失败有提示，不扣物品、不留残块 |
| 2.2.2 | 已完成 | 桌子朝向与近似圆形碰撞 | 四向放置正面朝向放置者，桌角能贴边走，中心与边缘的碰撞符合轮廓 |
| 2.2.3 | 已完成 | 椅位与相邻桌归属 | 四个椅位任选两席、三席、四席共 11 种组合均能识别。缺椅不误计，相邻桌不共用同一把椅子 |
| 2.3.1 | 已完成 | 方块实体与桌子 ID | 相邻两桌 ID 不同，区块重载和重进世界后各自不变 |
| 2.3.2 | 未开始 | 右键桌面反馈 | 点中心和边缘均显示同一桌型、可用席位，增减椅子后结果正确 |
| 2.4.1 | 未开始 | 拆除与清理 | 拆中心或边缘都只清理本桌，掉落不重复、不带进度。椅子保留，原地重放得到新 ID |
| 2.4.2 | 未开始 | 阶段综合验收 | 在同一世界放两张不同朝向的相邻桌，交互、重进、拆一张并重放，核对另一张不受影响。将环境和结果写入进度表 |

实际乘坐、离座和开局留给阶段 3。任务状态用「未开始、进行中、待验证、受阻、已完成」。只有通过对应检查的任务计入完成数。

## 当前步骤与交接

- **本次授权**　2.3.1 已完成，到此停止。
- **已完成步骤**　桌心方块实体在服务端分配和持久化 UUID，兼容旧版无 ID 的桌子，放置时忽略物品携带的方块实体数据。
- **涉及文件**　[TableBlockEntity](src/main/java/dev/gameplat/common/world/table/TableBlockEntity.java)、[TableBlock](src/main/java/dev/gameplat/common/world/table/TableBlock.java)、[TableItem](src/main/java/dev/gameplat/common/world/table/TableItem.java)、[FurnitureRegistry](src/main/java/dev/gameplat/forge/registry/FurnitureRegistry.java)。
- **验证记录**　两次运行 `./scripts/gradle17 --offline -Pautomation -I .local/check231/init.gradle runClient`，首次 24 项、重启后 3 项通过。常规构建与 JAR 检查通过。测试脚本仅在本机，复查重启结果时将 .local/check231/verified-world 复制到空闲的 run/automation/saves/Check231，并保留对应的 ids.txt。
- **阻塞与续接**　无阻塞。2.3.2 从桌心和边缘两种点击入口开始。边缘用 `TableSpaceBlock.center` 找到桌心，服务端确认桌子仍在，再用 `TableSeats.at` 统计归属本桌的椅子。验收时对比中心、边缘、增减椅子及相邻桌的反馈。此步不处理玩家乘坐。
