# HANDOFF · 火系中级大火球 Ex-Flame · 2026-12-28

## 当前状态

独立树 D:/Develop/mushoku-task-ex-flame，分支 feature/ex-flame，基线为本地 main@1141c91。功能和测试提交 afc1ce4，之后只更新交接。已完成，只做冲突预检，未合并、未推送。以 [NOTES 顶部](NOTES.md) 为本轮记录，旧 main 的合并授权不适用。

- [试玩包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [21 秒实机录像](runs/capture/ex-flame/Ex-Flame.mp4) · [四帧实机图](runs/capture/ex-flame/Ex-Flame.jpg)
- 火系练习 20 次后读火书，K 加入快捷栏，V 选中，瞄准并按住 R。耗魔 25，直径约 2 格，射程 48 格，半径 6 格，16 点火伤并点燃生物 6 秒。完整、截短、无咏唱为 8、3、0.3 秒，冷却 0.5、0.5、1 秒。书页和目录均展示完整档。
- 命中铺原版火，不爆炸。仅在有权限、从落点可见且能支撑火焰的空气格点火，避开生物占位、雨水和保护区。关闭 doFireTick 时不铺地火。后续火势由原版处理，建筑仍可能烧毁。

## 已改文件

- [规格](docs/specs/2026-12-28-ex-flame.md)和[计划](docs/plans/2026-12-28-ex-flame.md)列明素材、玩法和验收。资源和实体 ID 为 mushoku_tensei_reborn:fire_ex_flame。咒文逐字对照只读设定第 222 行，五段共 160 tick。
- ExFlame 负责形成曲线和球体扫掠。ExFlameEntity 同步飞行和短暂落点火柱。ExFlameImpact 只在首次接触结算。BlockPlacement 从 EarthPlacement 抽出，火、土复用 NeoForge 快照、落块事件和否决回滚。
- ExFlameRenderer 加载独立 GeckoLib 模型、双色区贴图和循环动画。ClientExFlame、FlameProjection、FireVolume 与 burning_place 着色器负责投影、聚火、尾焰与铺火。Orbital Laser 参考版本 bd5351c9，许可已入包。书页、K、HUD 共用 96×96 插图，介绍支持改键。
- 检查在 tests/contracts.py、ExFlameTest、FlameProjectionTest、ExFlameGameTests、ChantWindowGameTests 和 dev/panel。只核对大火球和 HUD 时使用 dev/panel/check.gradle 的 -PexFlameOnly。

## 待办

本轮无待修项。未获新的合并指示前保留工作树和分支。接续时先读 NOTES、RULES、HANDOFF，核对工作区和最新 main。功能预检结果树与 afc1ce4 一致，含交接的结果在 [preflight.log](runs/capture/ex-flame/preflight.log)。

- 本机 [证据目录](runs/capture/ex-flame/) 被 Git 忽略。Wrapper 离线 test 分 7 + 133 + 1 个不同样本通过。首次独立服 118/119，针对唯一失败和点燃撤修定向跑 2/2，累计 119 项均通过。最终只改本人近距显示后执行 build -x test，正式 JAR 契约和字节核对均通过。
- 真实面板 36 组和 9 枚 HUD 图标通过。首轮回环双端覆盖中断、移动、出入跟踪、遮挡、连续施法，最终近镜修正只补本人完整与无咏唱出手。第一次双端画面的第一人称出手帧已被新版录像替代。未测公网或第三方光影。复核 audit.py 时先将 handoff/caster/frames.zip 解压到原目录。

## 踩过的坑

- 旧面板探针误读插图下方的“移出栏”。只豁免真实控件矩形内的同名文字，保留正文裁切检查。隔离撤修与恢复见 panel-proof.log。
- GameTest 默认有屏障上盖。向上测 48 格要显式 skyAccess 并断言净空。server-proof.log 另证单撤点燃时，目标受 16 点伤害但没有燃烧，断言准确失败。
- 首包位置可能在眼前。模型、焰尾与体积层必须共用投影，只有本人的近镜会缩放。view-proof.log 和 audit.log 记录撤修断言、原字节恢复与实机亮火色抽样。撤修红灯不能用缺依赖或编译错误替代。
