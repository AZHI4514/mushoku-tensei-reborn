# 绝对零度实现计划

沿用 1.21.1、NeoForge 21.1.267 和 JDK 21。以[本术规格](../specs/2026-12-31-absolute-zero.md)和 [RULES](../../RULES.md) 为准，执行证据见 [NOTES](../../NOTES.md)。

- [x] 接入帝级术式 ID、资源、咏文、教材、图标、K 面板、悬停、HUD 和玩家说明。
- [x] 增加同刻球形目标结算和 120 刻临时冻结层，保留冰结领域原有方块冻结与冻伤。
- [x] 增加绝对零度客户端快照、骤冻冰晶网格和短时淡出，继续沿用已登记的 orbital-laser MIT 适配声明。
- [x] 扩展封锁结界的帝级破界射程/自中心目标判定。
- [x] 增加 core 单测、独立 GameTest、源码/JAR 契约和实机驱动，覆盖远近同步、中途入场、重叠、冰结领域并行、固定 120 刻和结界破界。
- [x] 固定检查后，在隔离副本仅撤回一处冻结或结界接线，确认检查报错，恢复原字节并重新通过。
- [x] 只读核对与 `main` 的合并冲突和工作区状态，保持分支独立，不合并。

## 本术复查入口

- 先用 `python tests/contracts.py` 和 Wrapper 的 `test`、`build`、独立 `runGameTestServer`。核对成品用 `python tests/contracts.py --jar build/libs/mushoku_tensei_reborn-0.1.0.jar`。
- 主客户端为 `.\gradlew.bat --offline --project-cache-dir .gradle/absoluteZeroCheck -I dev/absolute-zero/check.gradle runClient`。自动建一次性平地世界，走 R 键完整咏唱。要求 Pillow，判图失败会使任务失败。对留存样本可单独运行 `python dev/absolute-zero/verify.py runs/absoluteZeroCheck/<运行目录>`。
- 双语详情和十格 HUD 用 `-I dev/panel/check.gradle runClient -PabsoluteZeroPages`，书架和悬停分别用 `-I dev/textbooks/check.gradle runClient` 和追加 `-Ptooltips`。对照图使用同目录下的 `verify_covers.py` 与 `verify_tooltips.py`，前者的第二个参数是正式包路径。
