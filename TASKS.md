# 专项重构 R · 工程组织与职责拆分

**已完成 6/13，第一批 R2～R6 已通过。** [5.2 已归档](PROGRESS.md#阶段-52-记录)，5.3 尚未开始。

## 当前步骤与交接

- 第一批已完成。定向回归、全量构建 398/398 及隔离双端重开通过，客户端和独立服均已退出。[第一批验收](PROGRESS.md#专项重构-r-记录)。
- 下一批 R7～R9 尚未开始。R7 先处理 `screen/ColorCardsScreen.java`，继续保持手牌呈现和点击使用相同布局。R8、R9 分别整理服务端与世界交互。按[包规划](ARCHITECTURE.md#专项重构包规划)核对包级访问。
- 批内逐项编译并执行定向测试，批末汇报。第一批验证命令为 `./scripts/gradle17 --offline :test --tests "dev.gameplat.common.client.*" --tests "dev.gameplat.common.game.colorcards.*"`，第二批按受影响范围调整。

## 执行清单

- [x] R1 工程目录规划与依赖检查
- [x] R2 客户端手牌、牌面与界面归类
- [x] R3 拆分 TabletopEffects
- [x] R4 整理桌面布局、动画和播放队列
- [x] R5 拆分 TabletopScene
- [x] R6 拆分 TabletopRenderer
- [ ] R7 拆分 ColorCardsScreen
- [ ] R8 整理服务端会话、权限、存档、战绩、同步与网络
- [ ] R9 整理世界交互、桌子、座位和房间
- [ ] R10 整理 engine 下四色牌的规则、事件、视图和存档依赖
- [ ] R11 拆分 ColorCardsRound
- [ ] R12 核查测试归属、依赖循环、重复代码、注释及文档引用
- [ ] R13 干净构建与综合验收
