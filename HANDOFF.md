# HANDOFF · 咏唱学习每阶段 365 次｜2026-12-29

## 当前状态

- 独立树 `D:/Develop/mtr-chant-365`，分支 `feature/chant-365`，基于本地 `main@ea8a9ae`，功能和回归检查提交 `bcdc8f4`。按用户要求只做冲突预检，未合并、未推送。
- 九系各自的完整咏唱、截短、无咏唱每段目标均为 365 次。完整达标开放截短窗口，截短达标后默认截短并开放无咏唱窗口，无咏唱达标后默认无咏唱。旧次数原样保留，当前可用档位按新目标判断。读书门槛、松键窗口、消耗、冷却等均沿用原规则。
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 `1bae49227b4be76d027c10ca0c16fe51cab17182d5c7e304972d9e01db4449d5`。[成品对照](runs/capture/chant-365/audit.log) 核对过与实机相同的 270 个产品类和 134 份资源。

## 已改文件

- 产品仅改 [ChantMastery.java](src/main/java/com/azhi/mushoku/magic/core/ChantMastery.java) 的 `THRESHOLD` 一行。K 面板分母、进度条和管理命令报告共用该值。比对主树成品，三个相关类仅该数值和分母不同，18 份文本只差换行。
- `src/test`、`src/gameTest` 和五个 `dev` 驱动改用达标样本。[三段边界测试](src/test/java/com/azhi/mushoku/magic/core/ChantMasteryTest.java) 单独固定 364 与 365，避免期望值跟随错误常量。[连续施法](src/gameTest/java/com/azhi/mushoku/magic/runtime/ChantWindowGameTests.java) 从零开始，中途不改熟练度，全程用水弹和浓雾练到三段达标再自动施放一次。
- [逐项记录](NOTES.md) 和 [本次裁决](RULES.md) 已更新。上一轮七支合并的交接见 `git show ea8a9ae:HANDOFF.md`。

## 待办

- 本轮开发和验证完成，与本地 main@ea8a9ae 无冲突。保留工作树与分支，未获新指示前不合并。[对 main 预检](runs/capture/chant-365/preflight.log) · [同期工作树快照](runs/capture/chant-365/peers.log)
- [构建](runs/capture/chant-365/build.log) 170/170 单测、[源码与成品契约](runs/capture/chant-365/contracts.log)、[独立测试服](runs/capture/chant-365/server.log) 177/177、[真实客户端](runs/capture/chant-365/panel.log) 中英五尺寸两属性共 20 组熟练度数值和条宽均通过。客户端使用临时驱动在主菜单渲染，未进入个人存档。另四个验收驱动做了[编译检查](runs/capture/chant-365/drivers.log)，未重跑无关特效。
- 日志与临时副本在本机 Git 忽略目录。首次测试服启动提示缺少 server.properties，随后生成并正常保存退出。既有 Gradle 弃用提示未处理。

## 踩过的坑

- [撤修实证](runs/capture/chant-365/proof.log) 中 `eachStageRequiresExactly365SuccessfulCasts` 先通过。隔离副本只将门槛恢复为 20，三段在 364 次的断言全部失败。恢复原文件后同一检查通过，退出码依次为 0、1、0，检查内容未变。
- 教科书用本系成功次数合计。火书 20、50 次仍能学习大火球、狱炎火弹，此时练习未达 365 的玩家仍需完整咏唱。验证该路径时应使用 160、240 tick。
- 同期工作树预检含未提交内容，结果仅代表当时快照。封锁结界优化分支与本支在 `ConfinementBoundaryGameTests`、`ConfinementGameTests`、`ConfinementInteractionGameTests` 有重叠。若日后整合，保留其新场景，按实际档位准备达标样本。另留意结界的 `ConfinementOptimizationGameTests`、火球烟花的 `FireballCheck` 和魔力 HUD 的 `ManaHudCheck` 新增样本仍写 20。文档有重叠，产品源码未见冲突。未更改其他分支。
