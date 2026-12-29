# HANDOFF · 王级封锁结界 · 2026-12-29

## 当前状态

- 分支 `feature/confinement-barrier`，工作树 `D:/Develop/mtr-confinement`，从本地 `main@dffa5e8` 新建。产品与检查提交 `71f5abc`，后续交接只改文档。未合并、未推送。
- [正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 的 SHA-256 为 `e592da694571555d366e1bcc40cdb68d612738336ce89d9ea10564e1756bb877`。[实机视频](runs/capture/barrier/confinement.mp4) · [俯视图](docs/player-media/confinement-barrier.png) · [重启后](runs/confinementCheck/trial/reload.png) · [界内](runs/confinementCheck/trial/inside.png) · [解界后](runs/confinementCheck/trial/free.png)。
- 书加紫色染料合成结界魔术教科书，直接学王级。K 加栏，V 选术，R 锁定一个生物。耗魔 100、射程 24 格、半径 4 格。按闭合圆柱实现，净高取 4 格。成功后固定，不跟随目标。阵内除制作者外禁魔，创造仅通行豁免。任意学会本术的玩家可在内部或从外面对准界壁再次施放解除，照常耗魔。
- [设定与验收](docs/specs/2026-12-29-confinement-barrier.md) · [计划](docs/plans/2026-12-29-confinement-barrier.md) · [玩家说明](README.md)。完整、截短、无咏唱分别为咏唱 30、12、0.7 秒，冷却 5、4、10 秒。用户指定按设定含义补写原创八段咏文，设定存档没有本术公开咒文。

## 已改文件

- `Confinement` 定义几何，`ConfinementCast` 锁定与结算，`PlayerChants` 检查起手和在途施法。维度 `ConfinementData` 存储 UUID、所有者、脚下坐标和创建 tick，`ConfinementShell` 复用土墙的分格逻辑。原版唤魔者与幻术师共用 `ConfinementSpellMixin`。传送、门户、骑乘及穿墙检查在 `ConfinementTravel`。
- `ConfinementView`、`ClientConfinement` 与三份 `shaders/core/confinement.*` 负责预览、双面光幕、同心阵纹、掌心及解除。对照指定 WebP，移植 orbital-laser@bd5351c9 的 `mod/shaders/strike.wgsl` 片段，沿用 MIT 声明。书封、图鉴和快捷栏已接入，原 10 格容量不变。
- [本机证据](runs/capture/barrier/) 由 Git 忽略。源码及正式包契约、Wrapper build、全部 GameTest 源码编译通过。分场单测 4 + 3，独立服 6 + 1 项唤魔者 + 1 项端点 + 16 项交互和共用入口，按不同用例计 24 项。见 layout.xml、build.log、first.log、edge-original.log、endpoint-restored.log、integration.log。
- 真实客户端 [36 组介绍](runs/panelCheck/7f75a6fe-afea-45dc-b5e6-849ba9afeae5/descriptions.tsv)、[K 面板](runs/panelCheck/7f75a6fe-afea-45dc-b5e6-849ba9afeae5/MagicPanel.png)、[书页](runs/panelCheck/7f75a6fe-afea-45dc-b5e6-849ba9afeae5/PrimerScreen.png) 和快捷栏替换检查通过。实机试放和重启分别 1008、458 帧，进入前后和解除后的世界像素见 [pixels.log](runs/capture/barrier/pixels.log)。实机取证与最终产品仅 `ConfinementCast` 的端点修复不同，客户端类与资源相同，参见 [audit.log](runs/capture/barrier/audit.log)。
- [正式包专服](runs/capture/barrier/server-jar.log) 在独立目录只加载 JAR 副本和运行依赖，绑定本机，识别三组命令并保存退出。未测公网、第三方施法系统或第三方光影。没有重跑无关全量用例。

## 待办

- 本轮没有剩余开发项。用户要求只预检并报告，禁止合入 main。保留独立树和本机产物。[主树与同基线分支预检](runs/capture/barrier/preflight.log)。
- `main@dffa5e8` 无冲突。另与 `feature/earth-hedgehog@b842f3d` 预检，产品冲突在 `ChantResources.java`、`MagicUi.java`、`PaperScreen.java` 和两种语言文件。还涉及 `dev/panel`、契约及交接文档。若以后整合，两边的咏文实际载入列表、所有介绍与图标都要保留。土针鼠用 `direct_study`，本支只允许结界王级门槛为 0。
- `feature/earth-pillar`、`feature/fireball`、`feature/flame-slice` 在未提交时取样也有重叠。土柱已出现独立提交 38123dd，提交后的结果以 preflight.log 为准。[同路径文件的只读三方比较](runs/capture/barrier/parallel-wip.log) 仅代表取样时刻，不是提交结果。未改同级分支。上一轮四支合并交接在 `git show dffa5e8:HANDOFF.md`。

## 踩过的坑

- 首次边界检查因原版尖牙导包错误未编译，已修正为 `world.entity.projectile.EvokerFangs`。该编译失败不作回归证据。随后 2 项测试中唤魔者对照通过，射线端点明确失败。
- 原版 `AABB.clip` 不包含末端，精确到 24 格会漏判。加入 1e-7 格误差，24 格命中，24.001 格仍拒绝。固定测试 ce199c6c…，隔离副本仅撤 `ConfinementCast.java`，原断言再现，恢复 SHA-256 2adec70f… 后通过。[撤修与复原](runs/capture/barrier/endpoint-proof.log)。
- 使用 `dev/confinement/check.gradle` 的命名临时世界分别启动两次，第二次用 `-PreopenBarrier`。已完成的 `trial` 不可重复覆盖。只检查已有截图可用 `python dev/confinement/check_pixels.py runs/confinementCheck/trial`。面板用 `dev/panel/check.gradle -PbarrierPages` 在标题画面运行。
