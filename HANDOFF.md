# HANDOFF · 三分支合入 main · 2026-12-28

## 当前状态

- `feature/chant-vfx-optimization` 与 `feature/earth-lance-shape` 已合入本地 `main`。
- 正在整合 `feature/spell-cooldowns-bar`。产品源码、资源和测试自动合并，交接文档冲突已由当前账本统一记录。
- 下一步运行完整测试、独立 GameTest、契约、正式 JAR、面板和土枪真实客户端检查，再更新玩家 README 与合并门槛 skill。

## 本轮合并门槛

- 三条分支都以 `main@1c06337` 为基线。单分支预检无冲突，组合预检显示产品 Java、资源和测试路径无内容冲突。
- `NOTES.md`、`RULES.md`、`HANDOFF.md` 和玩家 README 由主树人工整理，未丢弃产品改动。
- `tests/contracts.py` 保留三支已有检查，并新增跨功能接线检查。该检查须在候选主树通过，临时撤回对应生产修复时在目标断言处失败，恢复原文件后再次通过。
- 合并后从当前主树重新生成 Gradle 运行元数据和正式 JAR，不复用功能分支的 build 输出。
- 已完成验证｜`test`、`build`、正式 JAR 契约、独立 GameTest 113/113、`PanelLayoutTest`、面板真实客户端五尺寸双语检查和土枪真实客户端迟到完成包检查全部通过。日志在 `runs/capture/merge-20261228/`。
- 已完成取证｜跨功能门槛撤修复红绿验证记录在 `merged-wiring-red.log`、`merged-wiring-green.log` 和 `merged-wiring-proof.log`。恢复后的生产文件与原文件字节一致。
- README 图片已换成 `docs/player-media/` 中的最终实机玩法取证，skill 已记录该类跨功能合并门槛。
- 当前主树 HEAD 为 `404ba4a`，三个来源工作树仍保留且均干净，未推送到 `origin/main`。

## 交接

- 快捷栏分支为视图协议 4，提供每术独立冷却、十格编辑、V 循环与 HUD 蓝色冷却条。
- 土枪分支为 3×3 底、十字肩、4 格高的 16 块平顶柱，客户端完成包迟到和抬升中碰撞均有回归。
- 豪雷/雷光分支为渐进成形和独立视觉时钟，保持服务端伤害、降雨、雷击和冷却时序。

# HANDOFF · 三分支合入 main · 2026-12-28

## 当前状态

- `feature/chant-vfx-optimization` 已合入本地 `main`，合并提交为当前合并提交之前的父提交。豪雷与雷光的渐进形成、视觉时钟和校时回归已进入候选主树。
- 正在合并 `feature/earth-lance-shape`。代码、GameTest、单元测试、契约和 `dev/lance` 已自动合并。交接账本冲突已保留两支的验证摘要并补入本轮合并状态。
- 下一步合入 `feature/spell-cooldowns-bar`，解决同样的交接文档冲突，运行完整测试、独立 GameTest、契约、成品包和面板/土枪探针。

## 本轮合并门槛

- 三条分支都从 `main@1c06337` 分出。单分支预检无冲突；组合预检显示产品 Java、资源和测试路径无内容冲突，`NOTES.md`、`RULES.md`、`HANDOFF.md` 以及最终玩家 README 需要人工整理。
- `tests/contracts.py` 将保留三支的检查，并新增合并后跨功能接线检查。必须在候选主树通过，临时撤回对应修复时在目标断言处失败，恢复原文件后再次通过。
- 合并后只从当前主树重新生成 Gradle 运行元数据和正式 JAR，不复用任何功能分支的 build 输出。

## 仍需确认

- 三个功能在同一主树中的完整运行路径，特别是土枪抬升与快捷栏独立冷却同时存在时的施法入口。
- 玩家 README 只保留玩法、按键、截图和已完成/制作中内容，不再放开发过程和错误修复叙述。

# HANDOFF · 豪雷积雨云与雷光缩短咏唱特效 · 2026-12-28

## 当前状态

- 工作树 `D:/Develop/mushoku-task-chant-vfx-optimization`，独立分支 `feature/chant-vfx-optimization`，从本地 `main@1c06337` 建立。功能与检查提交 `64d0e49`，已完成且未合并、未推送。主工作树 `D:/Develop/mushoku-tensei-reborn` 未改动。
- 快速查看 [17 秒实机视频](runs/capture/chant-vfx-optimization/formation.mp4) 或 [取样图](runs/capture/chant-vfx-optimization/formation.jpg)。[本轮进度与验证](NOTES.md) 顶部记录正式包、版本、错误、撤修和恢复结果。取证目录由 Git 忽略。
- 两术缩短时逐渐成形。提前成功时从正在播放的一帧继续扩展，豪雷约 0.5 秒，雷光约 0.7 秒。仅补显示，结算时刻及玩法未变。

## 已改文件

- `StormPlan`、`StormView` 提供部分 tick 取样及提前成功过渡，保留原快照字段和编解码。`StormClock` 与 `ClientStorm` 维护每朵云的视觉进度，同步云体、明暗、凝雨、风雾、雷光云核和火花。`StormRenderTypes` 与 `storm_gust.vsh` 平滑引入高空草叶。
- `StormFormationTest`、`CumulonimbusGameTests`、`tests/contracts.py` 分别覆盖连续曲线与校时、快照与中断、渲染入口与成品。新版本定向单测 25 项、独立 GameTest 4 项、构建与源码及成品契约通过。另有 10 组实机与独立双端采样。
- 本机证据集中在 `runs/capture/chant-vfx-optimization/`。查 `proof.log` 看两次撤修失败与哈希恢复，`audit.log` 看逐帧与 JAR 核对，`scope.log` 和 `preflight.log` 看范围及冲突预检。

## 待办

- 本轮无待修项。用户明确要求只报告，不合入 main。保留本分支和工作树。之后如获合并授权，先看最新 main 是否变化，再按仓库合并规则处理。
- 接续时读 `NOTES.md`、`RULES.md`、本文件，再检查 `git status --short --branch`。沿用版本匹配的证据，避免重跑。

## 踩过的坑

- 提前松键成功后 `chantTicks` 仍是起手总长，直接使用激活态会让半成品一帧变满。晚到快照需衔接当帧，周期同步不重新起播，新进入的旁观者直接取当前进度。
- 游戏时钟在相邻渲染帧间会前跳或回退，直接用它算形成进度会回缩。视觉时钟的速度修正限制在 ±10%，伤害、末雷及降雨仍按原时间线。
- 截图接口会抹平 alpha，透明度检查要读实际渲染纹理。普通截图可核对 RGB。本轮在独立回环测试服验证，未测公网和第三方光影。外部公钥请求有超时，未影响实机测试。
# HANDOFF · 土枪长方体外形 · 2026-12-28

## 当前状态

- 工作树 `D:/Develop/mushoku-task-earth-lance-rectangular`，分支 `feature/earth-lance-rectangular`，基于 `main@1141c91`。主树未改动，用户要求完成后只报告，不合并。
- 产品修改集中在 `LancePlan.java`，将现有 3×3 底、十字肩和 1/2/4 分层改为九列同高、4 格高的 3×3×4 长方体。其他土枪行为保持原实现。
- 现已更新 `EarthMotionTest`、土枪 GameTest 的形状期望和 `docs/specs/2026-12-28-earth-lance-shape.md`。新增 `tests/contracts.py::check_lance_geometry` 作为防尖顶回归门槛。
- 已验证｜源码契约和 `EarthMotionTest` 通过；只运行土枪类的 16 个 GameTest 全过；`dev/lance` 客户端迟到完成包探针通过。撤掉 `LancePlan.java` 的本轮修复时契约退出 1，恢复后再次通过且文件哈希不变。
- 已提交｜`148a266`。与当前 `main@1141c91` 合并预检无冲突，`git diff --check` 通过，工作区干净。日志和撤修复红绿证据在 `runs/capture/earth-lance-rectangular/`。

## 接续顺序

1. 保留分支和工作树，等待用户决定是否合并。
2. 若后续 `main` 发生变化，先重新做冲突预检，不复用本次候选树哈希。

## 已知取舍

- 现有 3×3 外径和 4 格高度继续使用，故永久落块从 16 块变成 36 块。没有新增材质、网络字段、注册项或视觉特效。
- 旧的 2026-12-27 土枪规格仍是历史记录，当前几何以 RULES 的本轮改判和 2026-12-28 规格为准。

# HANDOFF · 三分支合入 main · 2026-12-28
