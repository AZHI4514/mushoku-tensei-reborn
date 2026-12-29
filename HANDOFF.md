# HANDOFF · 火球弹 Fireball · 2026-12-29

## 当前状态

- 工作树 `D:/Develop/mtr-fireball`，分支 `feature/fireball`，从本地 `main@dffa5e8` 建立。功能提交 `7f746b1`。已完成，未合并、未推送。用户要求只预检。
- [正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 的 SHA-256 为 `fd07acc55965455621d6efa52bda632d6f373ddf1576a1fdad456a9e72cc07c5`。火书直接学火球弹，在 K 加入快捷栏，V 选中，按住 R。单次 3 点，直径半格，最远 24 格，单体 6 点火伤，点燃 2 秒。入水熄灭，不炸、不铺火、不破坏地形。
- [客户端录像](runs/capture/fireball/fireball.mp4) · [六帧预览](runs/capture/fireball/preview.jpg) · [K 面板](runs/capture/fireball/MagicPanel.png) · [火书](runs/capture/fireball/PrimerScreen.png) · [可编辑模型](dev/fireball/fire_fireball.bbmodel) · [核包记录](runs/capture/fireball/audit.log)。录像无声，20 帧/秒，缺第 25 tick 的画面用上一帧补足。构建和取证目录不随 Git 分发。
- [冲突预检](runs/capture/fireball/preflight.log) 对 main 退出 0，结果等于分支树。与其他工作不能据此判为无冲突，见[交叉记录](runs/capture/fireball/other-branches.log)。

## 已改文件

- [规格](docs/specs/2026-12-29-fireball.md)和[计划](docs/plans/2026-12-29-fireball.md)记录原文、参考动画和边界。火系初级 `fire_fireball` 同名法术、效果与实体。完整、截短、无咏唱分别 100/0、40/4、5/10 tick。熟练度走既有火系，不修改老玩家的 10 格快捷栏。
- `Fireball` / `FireballEntity` 从玩家眼前按准星发射，复用连续球扫，首碰后只对直接目标结算一次。飞行速度选用 1 格/tick，射程按球体前缘算，碰撞后 10 tick 为纯视觉。模型、动画、皮肤、像素画、七段咒文和双语介绍在正式资源中。仅火球弹开启共用着色器的局部高温模式。内置 Orbital Laser 许可随包核过。
- `tests/contracts.py`、`FireballTest`、`FireballGameTests`、`dev/panel` 和 `dev/fireball` 增加验收。Wrapper test 随 build 通过 150/150，独立服 139/139。后续仅改中文提示和客户端表现，未重跑未变的服务端与单测。最终 Wrapper build -x test、成品契约及与实机输出的逐字节对账通过。
- 实机在一次性平坦世界运行。双语 36 组和 11 图见 [introductions.tsv](runs/capture/fireball/introductions.tsv) 和 [panel.log](runs/capture/fireball/panel.log)。三档投射、取消、侧飞、撞靶和清理见 [visual-core.log](runs/capture/fireball/visual-core.log)。不是联机双端验收，侧飞由集成服的模拟玩家发射。未测公网或第三方光影。

## 待办

- 本轮无剩余开发待办。不合并，不为接续重复已有场次。若之后用户授权整合，先按届时 main 与其他分支重新预检。结界、两门土术、火系切割分支均改到咏文列表等产品文件。火系爆炸分支还有 README 冲突，不能沿用本次基线对其他两门术的无爆炸描述。

## 踩过的坑

- 五段会让截短英文从半句话开始。保留全文和七段但错移一句，也会单独命中句界检查。[撤修记录](runs/capture/fireball/chant-proof.log)。
- 中文书页在宽 390 时“标。”独占一行。仅撤旧文案报对应术和屏幕，恢复后中文 18 组通过。[实机对照](runs/capture/fireball/intro-proof.log)。
- 客户端会重置旧坐标，直接读插值位置仍有停帧。正后视角会被玩家头部挡住。沿尾焰回看时会压暗亮芯。固定实机检查，旧表现命中插值与颜色两项，单撤热芯只报白热像素，恢复后短场景均通过。[撤修与恢复](runs/capture/fireball/visual-proof.log)。`visual-final.log` 是中途未过的版本，以 `visual-core.log` 为准。
