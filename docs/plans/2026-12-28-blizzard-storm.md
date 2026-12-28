# 吹雪实施计划

[同名规格](../specs/2026-12-28-blizzard-storm.md) · Minecraft 1.21.1、NeoForge 21.1.267、Java 21、GeckoLib 4.7.7、Gradle Wrapper 9.2.1。独立分支基于 `5178ea4`。

- [x] 10 分钟。对照三份动图与设定，列出 ID、参数、现有水书和水伤依赖。
- [x] 15 分钟。注册法术与效果，接入水系门槛、双语资源和面板。检查同一法术被重复选取、读书和授术。
- [x] 20 分钟。用纯 Java 描述三次凝晶、生长与放射前沿。服务端按临时土石在内的实际碰撞检测地形遮挡，去重伤害并只向附近同维度玩家发送喷射与命中。
- [x] 25 分钟。用世界空间多切面冰砾和随身蓄势实现纵深。掌心叠加近景小冰粒，射出时逐层加速。冰砾亮面采用冷白、冰蓝及蓝灰暗面，消散时保留短促粉雪。原版粒子走共享预算。
- [x] 15 分钟。补 JUnit、GameTest 和契约，分支跑 Wrapper test build、源码及成品契约。独立 GameTest 与双端实机由监督统一复验。

参考 [Orbital Laser bd5351c](https://github.com/AZHI4514/orbital-laser/tree/bd5351c91a6518c4275b4689f11de77fcd1519d0/mod/shaders) 的 `crystalbloom.wgsl` 中 `cb_grow` 最后三次推动的增长曲线与 `cb_frame` 旋转切面，参考 `hurricane.wgsl` 中粉尘和细屑分层。保留 MIT 许可。不采用其地形破坏、强闪、巨型柱体或另有许可的 java/。
