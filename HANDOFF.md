# HANDOFF · 土针鼠 Earth Hedgehog · 2026-12-29

## 当前状态

- 独立工作树 `D:/Develop/mtr-earth-hedgehog`，分支 `feature/earth-hedgehog`，基线 `main@dffa5e8`。功能提交 `11cd1d9`。本轮只检查，不合并、不推送。
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `35245d13b7706db68b08f964b7aa85b8381b0303684b3c856585aa8a7753873f`。[6.6 秒实机](runs/capture/hedgehog/earth-hedgehog.mp4) · [完整施法与旁观](runs/capture/hedgehog/earth-hedgehog-full.mp4) · [对照图](runs/capture/hedgehog/preview.jpg) · [土书](runs/capture/hedgehog/PrimerScreen.png) · [K 面板](runs/capture/hedgehog/MagicPanel.png)。
- [设定](docs/setting-bible/魔术设定.md) 第 116、240 行取名与三档时序。公开清单无此术，用户选定原创中英咏文、土书直接学、耗魔 35、射程 48、半径 5、每发每目标 24 点基础伤害。完整、截短、无咏唱为 12 / 5 / 0.4 秒，冷却为 1 / 1 / 2 秒。
- 通过 16 项定向单测、4 项面板布局、5 项独立 GameTest、36 组中英文介绍。Wrapper 离线 `build -x test` 复用单测，已编译完整 GameTest 源码。[成品契约](runs/capture/hedgehog/jar.log)与[逐字节对账](runs/capture/hedgehog/audit.log)通过，231 个产品类、106 份资源与绿版实机一致。
- [生存施法实测](runs/capture/hedgehog/launch-green.log)从书页点击学习，K 查看，R 提前取消后完整发动。魔力 100 → 65，三只牛生命值从各 100 降至 76，圈外牛保持 100。914 帧含 44 帧飞行、28 帧破土，最多 100 根刺。[追踪实测](runs/capture/hedgehog/tracking.txt)退出 6 tick 再进入时刺场已持续 13 tick，原快照不变。移动 3 格后第二场与第一场并存，各自退场。

## 已改文件

- [规格](docs/specs/2026-12-29-earth-hedgehog.md) · [计划](docs/plans/2026-12-29-earth-hedgehog.md) · [玩家说明](README.md) · [决定](RULES.md) · [过程](NOTES.md)。
- `earth_hedgehog` 同名法术、效果与不存档实体。仅本术 JSON 开启 `direct_study`，保留土书持有检查与其他术门槛。没有增加快捷栏上限。K、教科书及 HUD 复用原创插图，双语咏文五段，截短保留末两段。
- `EarthHedgehogEntity` 负责石弹和单个追踪实体。`HedgehogPlan` 根据 Orbital Laser 的 Crystal Bloom 排布中心刺和 24 簇侧刺，三段升起曲线与吹雪共用，球体连续碰撞与大火球共用。许可见 `META-INF/licenses/orbital-laser.txt`。
- `HedgehogField` 在命中点向下 4 格内找真实地面，再按阶差、遮挡和刺尖上限裁剪。平地基础 97 根，按附近目标补有限数量的竖刺。只在上升相交时判伤，队友、创造、旁观者和施法者排除，沿用原版投射物伤害与 PvP 规则。第 36 tick 消失，无爆炸、改块或永久碰撞。
- `HedgehogRenderer`、`HedgehogMesh` 提供掌心聚石、碎屑、旋转投射、岩层棱面、破土和回落。验收入口在 `tests/contracts.py`、`HedgehogPlanTest`、`EarthHedgehogGameTests`、`dev/panel` 和 `dev/hedgehog`。

## 待办

- 本轮已完成。保留工作树和分支，等用户安排，禁止自行合入 main。已通过的项目无需重跑。未使用个人世界或公网。旁观采用集成服模拟另一位施法者，重追踪使用原版服务端实体跟踪表，并非两台独立电脑。
- [预检清单](runs/capture/hedgehog/preflight.log) 首行是对 main 的 `git merge-tree --write-tree`。并行分支为独立对照，干净树取提交，有未提交改动的按同基线用 `git merge-file -p` 比对同路径文件。代码冲突见 `feature/earth-pillar`、`feature/fireball`、`feature/flame-slice`、`feature/confinement-barrier` 的工作文件快照，重点保留各自咏文载入、图标、注册、描述、双语键与测试。未改这些分支。
- 若后续改动影响表现，才按需用 Wrapper 和 `-I dev/hedgehog/check.gradle runClient`，`-PrecordHedgehog` 录制，`-Ptracking` 只看移除再进入与并存。面板用 `-I dev/panel/check.gradle -PhedgehogOnly runClient`。每种驱动有独立游戏目录。完整清单和日志在 [runs/capture/hedgehog](runs/capture/hedgehog/)。

## 踩过的坑

- [中文孤行](runs/capture/hedgehog/ui-proof.log) 原简介在 390 宽土书末尾留下“物。”。扩大真实控件检查范围后只换回旧句，精确失败，再恢复通过。18 组新中文与 18 组未变英文合为 [36 组最终样本](runs/capture/hedgehog/descriptions-final.tsv)。
- [旁观落点](runs/capture/hedgehog/side-proof.log) 俯角要算入石弹半径。只撤俯角修正时偏离 3.019 格，恢复后 0.020 格。
- [开书延迟](runs/capture/hedgehog/wait-proof.log) 首次尝试撤回出手修复时驱动抢点空屏，不作挡屏证据。模拟延迟，固定翻页检查，只撤响应等待时提前翻页失败，恢复后通过。
- [第一人称挡屏](runs/capture/hedgehog/launch-proof.log) 出生包在眼部，先于第一段位移到达。保留实机像素检查，隔离只撤渲染文件，近身 8 帧中最低天空占比为 0，复原后为 1，中心石弹采样峰值 11054。只调整本地表现。
- 本机视频无声。短片 132 帧连续，长版采到 395 帧，缺少第 216 tick 的独立画面，沿用前帧 50 毫秒。构建、视频和日志由 Git 忽略。README 中已提交当前版本实机图。
