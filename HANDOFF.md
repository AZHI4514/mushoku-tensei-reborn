# HANDOFF · 封锁结界优化 · 2026-12-29

## 当前状态

已在 `D:/Develop/mtr-confinement-optimization` 的 `feature/confinement-barrier-optimization` 完成。功能提交 `aa20696` 的父提交是本地 `main@ea8a9ae`。**没有合并，没有推送**。后续提交只写交接和进度。

- 按下 R 时固定地面或空间位置，可以瞄准水底。预览和成阵都不跟随生物。没有命中方块时落点在视线前方 24 格。
- 生物能进入，不能原路退回、穿过远壁或穿过上下盖。创造和旁观仍保留移动豁免。包括制作者在内，阵内低阶或非攻击魔术会提示失败，不起唱、不扣魔、不计次、无冷却。
- 成功发动王级及以上水、火、风、土攻击魔术可从内部破界。当前正式目录可用雷光，另可在内部直接施封锁结界或从外部瞄准同术解除。取消、外部攻击、普通爆炸不解界。旧弹体差异、学习与数值保留。
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `897696eb14fb4ebe364bbcd6d6c2bd25081dce2d57fc92a01804015d90c5aaca`。[成品核对](runs/capture/fixed-barrier/artifact-audit.log) 确认 272 个产品类、134 份资源与实机输出一致。
- [构建](runs/capture/fixed-barrier/build.log)、[38 组 171 项单测](runs/capture/fixed-barrier/unit-audit.log)、[独立服务端 183/183](runs/capture/fixed-barrier/full.log) 和 [成品契约](runs/capture/fixed-barrier/jar.log) 通过。JDK 21.0.13，Wrapper 9.2.1。Gradle 有弃用提示。
- [K 与书页实机](runs/capture/fixed-barrier/panel.log) 双语、三尺寸、三档共 36 组通过。[结界实机](runs/capture/fixed-barrier/client-audit.log) 用一次性平坦世界两次启动，1012 和 555 帧。[失败提示截图](runs/confinementCheck/fixed02/denied.png) · [成阵](runs/confinementCheck/fixed02/sealed.png) · [解界](runs/confinementCheck/fixed02/free.png) · [像素检查](runs/capture/fixed-barrier/fixed02-pixels.log)。未进个人世界，未测公网多人或第三方模组。

## 已改文件

- `magic/core/Confinement` 判定攻击类别、等级和移动穿越。运行层的 `ConfinementCast` 固定落点并复核净空、遮挡和射程，`PlayerChants` 在起手前拦截，成功发动才破界。`ConfinementData`、`ConfinementTravel` 和 `ConfinementMovementMixin` 共用按身体中心判定的界内状态。
- `ClientConfinement` 只渲染固定位置，`ConfinementView` 保留旧包的占位整数。未改存档结构、咏唱时长或冷却。双语、README、[本轮规格](docs/specs/2026-12-29-confinement-barrier-optimization.md)、[计划](docs/plans/2026-12-29-confinement-barrier-optimization.md) 和 RULES 已同步。
- 单测、GameTest、`tests/contracts.py` 与 `dev/confinement` 补充真实进出、按键、提示和双端移动注册检查。日志、隔离副本和正式包在本机 Git 忽略目录。

## 待办

用户要求完成后只报告，保留本分支。[主线与同期分支预检](runs/capture/fixed-barrier/final-check.log) 是只读的 git merge-tree。当前 main 无冲突。若以后整合 `feature/chant-365@dd9f614`，`ConfinementGameTests.java` 和 `dev/confinement/java/ConfinementCheck.java` 同时改了熟练度样本和封锁场景，需同时保留对方的 THRESHOLD 与本支的固定空间、单向入界、失败提示断言。另有进度与规则文档重叠。未执行分支整合。

## 踩过的坑

- 新读者首次施法需要 600 tick，14 tick 是无咏唱档。遍历存活结界时不能直接删除同一集合。水下测试必须实际放置水柱和水底，不能仅凭用例名字判断。
- 原版碰撞会漏掉身体已经压住的界壁。新增用例先在 [focus1.log](runs/capture/fixed-barrier/focus1.log) 报刚进阵就能折返，补判后 [movement.log](runs/capture/fixed-barrier/movement.log) 12/12。最终实机折返停在 -3.9798 格，远壁停在 +3.6686 格，解界后走到 +8.8455 格。
- [撤修证据](runs/capture/fixed-barrier/proof.log) 保留原检查，每次只在 `runs/proof-fixed` 撤掉一处。10 次分别命中系别、折返与高速穿越、外部进入、雷光、制作者、水底、固定落点、占位、后加遮挡、并发重复收费断言。逐次还原原文件，最后 365 份源文件完全一致，矩阵单测及 [15 项定向复验](runs/capture/fixed-barrier/proof-restore.log) 全部通过。
