# HANDOFF · 大火球与狱炎火弹的爆炸 · 2026-12-29

## 当前状态

- 独立工作树 `D:/Develop/mtr-flame-explosions`，分支 `feature/flame-explosions`，基于本地 `main@dffa5e8`。产品与回归提交 `9af51fd`，契约位置调整 `e31727b`，后续只记交接。完成后按用户要求保留分支，未合并、未推送。
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [实机对照图](runs/capture/flame-explosions/comparison.png) · [原始对照记录](runs/compare/f0f47e33-f4d5-440e-ade8-6626881f17e9/report.txt) · [进度与失败记录](NOTES.md)。构建、实机和回归日志保留在本机，Git 忽略。
- 两术仅在原命中或停止位置触发一次服务端方块爆炸。沿用原版音效、粒子和普通方块的爆炸抗性。爆炸本身无额外伤害、击退和随机点火。保护否决和带方块实体的容器等仍受保护。

| 法术 | 引爆时机 | 威力 | 保持原样 |
| --- | --- | ---: | --- |
| 大火球 Ex-Flame | 命中实体或方块，按接触点引爆。入水熄灭或射空不炸 | 2 | 耗魔 25，射程 48，按爆前遮挡判定 6 格内 16 点火伤，点燃 6 秒 |
| 狱炎火弹 Exodus Flame | 遇阻或飞满 80 格，在停止点引爆。沿途不炸 | 5 | 耗魔 50，沿途熔穿与每目标一次 36 点火伤，爆后重新取地面并展开半径 10 格的火海 |

## 已改文件

- 两份 `magic/core/fire/` 类各增一个威力常量。`magic/runtime/ExFlameImpact` 与 `ExodusFlameEntity` 接入 `FlameExplosion`。只改两条中英介绍和玩家说明，未改施法、注册、法术数据、模型、着色器或 UI 代码。
- `tests/contracts.py`、`ExFlameGameTests`、`ExodusFlameGameTests` 和 `FlameExplosionProbe` 检查缺接线、错威力、实际爆炸、落点、方块破坏和保护。见[规格](docs/specs/2026-12-29-flame-explosions.md)和[计划](docs/plans/2026-12-29-flame-explosions.md)。
- [构建](runs/capture/flame-explosions/build.log) 使用 Temurin 21 与 Wrapper，定向单测 8/8，全量 GameTest 源码编译通过。[成品核对](runs/capture/flame-explosions/audit.log) 222 个产品类和 102 份资源逐字节匹配。JAR SHA-256 为 `9a7a8ee5c46409d503b0b903f1fd3e470bb1ae3e657bdea1d8c65fb2c7087bf9`。
- 独立服首次恢复通过 14 项，修正唯一受炸坑影响的场地后[只复验该项](runs/capture/flame-explosions/ground-proof.log)通过。合计 15 个不同场景。[客户端介绍](runs/capture/flame-explosions/descriptions.tsv) 72/72。平坦世界旁观两名模拟施法者，实测两面各 130 块石英砖的墙分别损失 9、108 块，双端计数一致。结果随落点、材料与随机性变化。

## 待办

- 本轮无实现待办。不要自行合入 main。最终与本地 main 的[预检](runs/capture/flame-explosions/preflight.log)及[同期工作树逐文件预览](runs/capture/flame-explosions/cross-final.log)见本机。以后如获授权集成，按届时版本再做冲突检查。
- 未重跑无关全量测试，未进个人存档，未测公网、第三方光影或领地模组。一次性世界使用静音客户端，记录了两次原版爆炸播放事件。

## 踩过的坑

- 不能先炸再判火伤，否则原本挡住大火球的掩体可能在判伤前消失。也不能先取狱炎地面再炸，否则火海高度可能留在坑上方。原版的禁伤与击退独立，击退倍率已显式设为零。
- [隔离撤修](runs/capture/flame-explosions/proof-red.log)只去掉两处引爆，源码契约报两条缺口，独立服报六项失败，包含两术应爆炸一次、实际零次。恢复后[六项均通过](runs/capture/flame-explosions/server-green.log)，另有一项石地基被炸穿。改为黑曜石底与可炸泥土台阶后，单独把取地面提前，确实报高度错两格，恢复即通过。
- [威力及缺类检查](runs/capture/flame-explosions/powers.log)和[调整契约位置后的检查](runs/capture/flame-explosions/relocation.log)均有撤修失败与恢复通过记录。火断分支曾有两处脚本插入点冲突，已在本分支错开。
- 同期火球弹和火断工作树的 README 仍有“两门火弹不爆炸”的旧说法，未来整合须保留本轮改判。旧规格、旧日志和其他工作树不改。
