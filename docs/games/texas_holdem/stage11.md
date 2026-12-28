# 阶段 11 · 德州扑克验证记录

[九组计划](plan.md) · [当前交接](../../../TASKS.md) · [规则与算例](rules.md)

## 第一组 牌组与发牌

2026-12-28 · Mac Apple Silicon，Gradle 8.8，JDK 17.0.21.1。分支 `feature/texas-holdem`，起点 `f3b8d99`。仅覆盖纯 Java 引擎。

- 牌面与席序定向测试 4 项通过。用 `./scripts/gradle17 --offline --console=plain :engine:test --tests 'dev.gameplat.engine.games.texasholdem.*'`，日志 `.local/checks/holdem-g1-f3b8d99/cards-seats-reviewed.log`。
- 对照斗地主 54 张牌的 ID 去掉双王，另用 Python 读取现有牌面目录的文件名和 PNG 尺寸，52 张普通牌、双王、牌背和隐藏面均为 64×96。枚举 8 位椅位掩码，取至少两席的 247 种组合，以掩码为种子，逐手对照每席两次坐庄。
