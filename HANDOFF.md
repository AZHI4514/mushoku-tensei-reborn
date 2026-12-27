# HANDOFF · feature/earth-fortress-support-blocks · 2026-12-27

## 当前状态
- 当前分支为 `feature/earth-fortress-support-blocks`。土砦起手不再调用最终清场检查，咏唱中的临时墙体会按虚拟原版方块碰撞抬升碰撞实体；土枪使用独立的分段升柱路径。最终落块把墙与堡垒的支撑按整座结构汇总，只有所有结构柱位下方全为空气才拒绝，其他权限、空间、占位、方块实体和保护回滚检查保持不变。
- 已验证本分支 `test`、`build`、契约脚本和独立 `runGameTestServer`，64/64 GameTest 通过，正式 JAR 为 `build/libs/mushoku_tensei_reborn-0.1.0.jar`。
- 保留｜验证后外部流程在工作区留下 `Spell.java`、`StormParams.java`、`CumulonimbusEntity.java`、`PlayerChants.java` 和 `SpellEffects.java` 的 Lightning 改动，本次未覆盖、未回滚这些非土砦文件。

- 从 `main@cee2391` 创建 `feature/earth-lance`。原目录中途被切换到另一个分支，土枪交付在 `D:/Develop/mushoku-tensei-reborn/runs/lance` 独立工作树。下文路径均相对这棵树。
- `/mushoku spell learn @s earth_lance` 后按 V 选术。K 的土系中级显示文字数值和按键，无插画。双端需同时更新，`earth_rise` 与 `spell_view` 协议升至第 2 版。
- 按 R 8 秒，在完成时锁定 2×2 柱脚。每段预扣 10 点并在 20 tick 内连续顶升两格，接续不留空拍。松键即时起算 10 tick 冷却，已付款的一段继续落定。若耗尽后按住补魔，须先松键再重新施法。
- 验证通过 89 项单测、连续两轮 61 项 GameTest、正式构建、资源及 JAR 契约。成品 `build/libs/mushoku_tensei_reborn-0.1.0.jar`。隔离双端预览 `runs/capture/lance/Earth-Lance.mp4`，数据 `runs/capture/lance/validated/collision.csv`。服务端同时顶起玩家、猪和物品，验证 6 格和 4 格两根永久土柱。

## 已改文件

- `LancePlan`、`EarthRise`、`EarthCollision` 共用上升位移和阻挡形状。`EarthLance`、`PlayerChants` 负责锁点、抬升和松手。`EarthPlacement` 抽出原土砦多块放置事务，土枪留下可挖的原版泥土。放置被拒只退当前段，已有成品保留。
- `ClientFortress`、`EarthDust` 复用 Orbital Laser 地震移植，侧面从柱脚上移，柱顶与柱脚抛土，余烟单独消退。授权随包保留。
- 正式目录、授术、咏文、语言和面板已接入。测试入口为 `EarthLanceGameTests`、`EarthMotionTest` 和 `tests/contracts.py`。

## 待办

- 本次交付已完成。K 插画和土系教材暂缓。个人存档、外部光影、其他显卡及高延迟联机未验。旁观脚面相对柱顶最大偏差约 0.033 格，跨客户端瞬时柱高偏差最大约 0.205 格。

## 踩过的坑

- 服务端会在 player.doTick 后恢复自身保存的玩家坐标，平台推举后需刷新连接位置。旁观端同步插值也会滞后，收包要按段末时钟交接。
- `build/lance-run.gradle` 和驱动仅供本机隔离验收。仅监听回环地址，脚本含测试服命令和停服，不要在个人世界或公共服使用。先等服启动完成，再顺序进入旁观、施法端，避免加载时并发重编译。
- 全新测试世界下界落雷检查曾失败。跨维度用例现在用已有 forceLoad 加载落雷点邻域，保留地表命中断言及正式逻辑。
