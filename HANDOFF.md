# HANDOFF · 火断 Flame Slice · 2026-12-29

## 当前状态

- 已完成。独立树 `D:/Develop/mtr-flame-slice`，分支 `feature/flame-slice`，基于本地 `main@dffa5e8`。产品和检查提交 `01ec9e4`。**用户要求只报告，不合并、不推送。**
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `2f2c167e25e261acf6ebc9949a748fab2e3b8f3805b8d3a7107ac94930997b18`。[实机短片](runs/capture/flame-slice/flame-slice.mp4) · [四镜取样](runs/capture/flame-slice/preview.jpg) · [火书](runs/capture/flame-slice/PrimerScreen.png) · [研习册](runs/capture/flame-slice/MagicPanel.png)。构建和取证目录均不随 Git 跟踪。
- 火书可零练习直接学火断。按住 R，掌边聚火，沿出手时准星挥出斜向弧刃。耗魔 8，刃长 4 格，最远 10 格，沿途每个合格目标受一次 10 点基础火伤。刃尖碰墙也会停，不引燃地面、不熔穿、不爆炸。初级三档咏唱及冷却分别为 100/0、40/4、5/10 tick。火书与 K 共用插图和完整档说明。
- [单测](runs/capture/flame-slice/unit.log) 包含 6 项火断和 4 项布局。独立服 [前五场](runs/capture/flame-slice/game.log) 与 [修正后的垂直场](runs/capture/flame-slice/vertical-green.log) 共 6 个不同场景通过。客户端 [36 组双语介绍](runs/capture/flame-slice/descriptions.tsv)、实际咏文载入、同级翻页、HUD 与冷却均通过。
- [最终实机](runs/capture/flame-slice/handoff-restore.log) 在一次性生存世界采集 1374 帧，连续 448 个 tick。先取消再用完整、截短和无咏唱，魔力 100→92→84→76，正面与刃侧目标各余 10。第三人称横移 5.39 格，另查侧视和遮挡。侧视用同一集成服的模拟施法者。
- [构建](runs/capture/flame-slice/release.log)、[源码和成品契约](runs/capture/flame-slice/release-contracts.log)、[成品审计](runs/capture/flame-slice/release-audit.log) 均通过。正式包 230 个产品类、108 份资源与最后实机输出逐字节一致。与面板和独立服取样只差飞行衔接的 ClientFlameSlice.class。沿用未变的定向测试，构建用 build -x test。

## 已改文件

- [规格](docs/specs/2026-12-29-flame-slice.md) · [计划](docs/plans/2026-12-29-flame-slice.md) · [玩家说明](README.md) · [执行记录](NOTES.md)。两段 WebP 仅供参考，设定存档只读。
- `magic/core/fire/FlameSlice` 定义弧线、首段扇开、连续扫掠和动作。`FlameSliceEntity` 管服务端实体、阻挡、伤害、去重与散场。接入 Spell、SpellEffects 和 ModEntities，标识 `mushoku_tensei_reborn:fire_flame_slice`。
- `ClientChant`、`ClientFlameSlice`、`SliceMesh`、`flame_slice` 着色器负责掌边引导、三面弧刃、碎火和余辉。参考 orbital-laser@bd5351c9 的两份 MIT 着色器，登记于 META-INF/licenses/orbital-laser.txt。
- ChantResources、PaperScreen、MagicUi、法术 JSON、双语咏文和语言、96×96 像素图。设定只收录标为截短的一段中英文咒文，沿用燃烧领域的全文分段、短档保留末句、静默无字规则。
- tests/contracts.py、FlameSliceTest、FlameSliceGameTests、ChantWindowGameTests、dev/panel 和 dev/flame-slice。面板驱动用 `-PflameSliceOnly`，实机驱动用 `-PrecordSlice`，各自完整命令见 check.gradle 注释。

## 待办

- 本分支无剩余实现或验证待办。对本地 main 的 [预检](runs/capture/flame-slice/preflight.log) 与 [产品预检](runs/capture/flame-slice/product-preflight.log) 分开保留。未进入个人世界，未测两台真实客户端、公网或第三方光影与保护模组。
- 若日后另获授权集成多个分支，重新预检各自最新提交。产品 `01ec9e4` 与同基线的 fireball、earth-hedgehog、earth-pillar、confinement-barrier 有源码冲突，涉及法术列表、图鉴或动作及开发检查。flame-explosions 只冲突 README。chant-world-text 在产品提交上可自动组合。加入各自账本后还可能增加文档冲突。各自分支未改动。

## 踩过的坑

- [窄屏断行](runs/capture/flame-slice/panel-proof.log) 只换回旧中文句子，真实 320 宽 K 页报孤行句号。断言固定，恢复后 36 组通过。正式术数大于十格上限，需用替换法术验 HUD，不能扩容。
- [垂直场地](runs/capture/flame-slice/vertical-proof.log) 只撤高模板，射道净空断言报相对高度 14 的屏障。恢复 94 高模板后射程、直上命中与清理均通过。
- [录制开关](runs/capture/flame-slice/record-proof.log) 只换回 exodus.record，快速检查命中错用参数。恢复为 slice.record 后另验实际产出帧数。
- 单帧命中图无法证明从手掌到出手连续。[撤修实机](runs/capture/flame-slice/handoff-red.log) 只恢复旧 ClientFlameSlice，退出 1。[同帧像素断言](runs/capture/flame-slice/handoff-red-pixels.log) 在第 221 tick 报 409 个亮像素。恢复后同一 CheckSlice 在第 220 和 221 tick 得到 4287、4116。不要把开发驱动写入正式包。
