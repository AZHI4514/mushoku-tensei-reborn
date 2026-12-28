# HANDOFF · 土枪平顶升降石柱 · 2026-12-28

## 当前状态

- 在 D:/Develop/mushoku-task-earth-lance 的 `feature/earth-lance-shape`，从当前本地 `main@1c06337` 创建。功能与检查止于 `8f33b04`，之后仅记账。只做冲突预检，未合并、未推送。
- 用户选定 3×3 底、十字肩、中心 4 格高，共 16 块。用户随后强调像千斤顶托人，不要突出枪尖。柱顶两格与肩部均为泥坯。一次消耗 10，抬升 20 tick，落成 8 泥坯、5 砂土、3 滴水石块。
- [造型与升高过程](runs/capture/earth-lance/earth-lance.png) 是无咏唱实机图。最终版本可看 [带三只生物的截短场景](runs/capture/earth-lance/60dd3551-e7c1-44db-ba60-3ae187c2377b/shortened.png) 与 [高度记录](runs/capture/earth-lance/60dd3551-e7c1-44db-ba60-3ae187c2377b/result.log)。本机成品为 [正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar)。

## 已改文件

- `LancePlan` 定义 9、5、1、1 四层。`EarthLance`、`EarthRise`、`EarthCollision`、`EarthPlacement` 一起处理脚下中心、按列净空、升幅、实体与射线碰撞、土砦选材及落块。`ClientFortress`、`EarthDust` 对齐渲染与承托。未改法术数值、按键、面板、存档和土砦形状。
- `EarthMotionTest`、`EarthLanceGameTests`、`ChantWindowGameTests`、`MasteryGameTests` 覆盖各层、九列射线、计次、支撑和退款。`tests/contracts.py` 检查终帧接线和隔离，`dev/lance/` 新增真实客户端落定回归，命令见 README。规格与计划为 `2026-12-28-earth-lance-shape.md`。
- 最终构建、源码及正式包契约、193 个类和 86 份资源比对通过。单测 130/130、独立服 110/110 对应 `3a3ca7d`。后续修正客户端位置同步，按用户要求只补受影响的验证，未重复整套。证据根目录为 `runs/capture/earth-lance/`，版本和 SHA-256 见 NOTES 及 `artifact.log`。

## 待办

- 本轮开发和验证结束。用户未授权合入，保留独立分支及工作树。若以后要合入，先对届时的 main 重新做预检。旧版接入协议会重建旧方柱，`earth_rise` 已升至第 3 版，联机双方一起更新。
- 新柱逐列要求 3×3 坚实支撑，中心是 1 格平顶，单独站在顶面无法继续叠柱。未测试两台独立客户端跨网联机。使用独立新建超平坦世界，未进入个人存档。

## 踩过的坑

- 完成包可能先于客户端时钟。最后几刻不能再按滞后时间回退碰撞。移动中与落定后的旧位置都可能把本地玩家挤进方块。最终用同一个 R 键驱动验证玩家从 −60 升至 −56，中间无回落。三只生物在肩、角、范围外分别升高 2、1、0 格，落定后 19 次采样双端一致。
- 只撤产品代码、固定检查后，旧方柱和突出顶色分别触发失败。完成包、落定位置、抬升中位置的三个客户端用例也分别命中原错，恢复后均通过。按序查 `proof.log`、`clock-landing-proof.log`、`position-proof.log`、`moving-proof.log`。最早探针前置高度有误，已按实际曲线修正，勿以草稿作结论。
