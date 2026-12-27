# HANDOFF · 土砦抬升碰撞 · 2026-12-27

## 当前状态
- 当前修复分支为 `feature/earth-fortress-unrestricted`。土砦起手不再调用最终清场检查，咏唱中的临时墙体会按虚拟原版方块碰撞抬升碰撞实体。最终落块仍检查权限、支撑、占位、方块实体并保留保护事件回滚。
- 已验证 `test`、`build`、契约脚本和独立 `runGameTestServer`，共 51/51 GameTest 通过，含非平整地形、已有实体占位和抬升回归。正式 JAR 为 `build/libs/mushoku_tensei_reborn-0.1.0.jar`。

- 从 `main@3c19708` 的未提交土砦继续，保留既有实现。当前未暂存、未提交。试玩用 `/mushoku spell learn @s earth_fortress`，V 选术，左 Alt 切换，按住 R 12 秒。
- 前方 4 格起宽 11、最高 5 格的土墙，或在脚下起直径 11 格的中空穹堡。两者都在 80 tick 升完。已露出的部分立即阻挡玩家、生物、掉落物、水弹和箭。脚下已有土石时可随墙升高，中断立即撤碰撞。
- 240 tick 成功时复查支撑、权限、占位和放置事件，通过后改为永久可挖的原版土石。耗魔 30，硬直 20 tick。按最新 RULES 执行。
- 已验 `test build`、独立 `runGameTestServer`、源码与 JAR 契约。88/88 单测、50/50 GameTest。正式包 `build/libs/mushoku_tensei_reborn-0.1.0.jar` 中 138 个主类与 42 份资源逐字节匹配实测构建。
- 隔离专用服和两台本地客户端已正常退出。RTX 5060 Laptop 实测记录在 `runs/capture/earth/standing/`，含 `collision.csv`。预览 `runs/capture/earth/Earth-Fortress-4s.mp4` 共 36.7 秒，1280×720、20 帧/秒、无声。停服核对 8 个区块，两墙各 79 块，穹堡 302 块。

## 已改文件

- `EarthRise` 共用运动进度和每列变换。`EarthCollision` 按世界与施法实例维护逐格形状，`EarthCollisionMixin` 接入原版含 CollisionContext 的查询，配置见 `mushoku_tensei_reborn.earth.mixins.json` 与 `META-INF/neoforge.mods.toml`。水弹源码未改。
- `PlayerChants` 负责服务端寿命，`ClientFortress` 与 `EarthDust` 处理客户端碰撞、绘制与扬尘。`EarthFortress` 负责起手与结算校验、原版材料和多块放置回滚。
- 复查入口为 `EarthFortressGameTests`、`EarthMotionTest`、`tests/contracts.py` 和 README。原土砦规格、计划保留在 `docs/`，新速度与碰撞以 RULES 为准。

## 待办

- 当前任务已闭环。未动个人存档，未在其他显卡、外部光影或高延迟远程服务器复测。K 详情插画仍后置，土系暂用授术命令。

## 踩过的坑

- 原版箭记住的真实方块可能仍为空气。移走临时支撑时要让箭重查是否下落。后放的半砖与临时石柱需要取碰撞并集。站在上升中的土石上要检查脚下支撑和头顶空间。
- 中断只留 9 tick 回落画面。成功包可先于方块更新到达，客户端沿用相同形状和画面 2 tick。测试推进咏唱时不要改共享世界时间。
- 正式包双端一起更新，`start_chant` 使用第 3 版。仅隔离测试使用 `build/earth-stand-run.gradle` 及对应测试脚本，其中含传送、停服命令。远距离换机位时出现原版移动过快警告，抬升和落定期间未出现移动异常或踢出。旧 `Earth-Fortress.mp4` 只作历史对照。
