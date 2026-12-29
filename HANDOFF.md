# HANDOFF · 土落弹成形优化 · 2026-12-29

## 当前状态

功能提交 `58b3544`，工作树 `D:/Develop/mtr-earth-pillar-optimization`，分支 `feature/earth-pillar-optimization`，基于本地 `main@ea8a9ae`。**已完成，未合并、未推送。** 用户明确要求仅检查并报告。

- [实机四帧](docs/player-media/earth-pillar.jpg) · [8.3 秒实录](runs/capture/formation/earth-pillar.mp4) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [逐项进度](NOTES.md)
- 玩家发动时仍锁定落点。已取消地面两道瞄准环和空中两道聚合环。碎岩从不同高度漂浮、先后收拢，沙尘跟随，随后整颗巨岩下落。**下落速度线和命中后的冲击波有意保留。**
- 正式包 SHA-256 为 `9baf17b4ad85fd0e6aff128bd63795cdc09f4a38343123b1326a1f97526f4373`。[核对](runs/capture/formation/audit.log) 显示与本树和实机输出的 270 个产品类、134 份资源逐字节一致。对 main 的成品差异只有一个渲染类和 18 份文本的换行符。
- [构建与土落弹单测 3/3](runs/capture/formation/build.log) · [独立测试服 11/11](runs/capture/formation/server.log) · [恢复后源码和成品契约](runs/capture/formation/green-contract.log) · [实机 1170 帧](runs/capture/formation/green-client.log)。已覆盖取消、命中、玻璃遮挡、模拟旁观、碎岩与沙尘收拢和命中后消退。未进入个人存档，未测公网双客户端和第三方光影。未重复跑无关套件。

## 已改文件

- 仅 [EarthPillarRenderer.java](src/main/java/com/azhi/mushoku/client/vfx/EarthPillarRenderer.java) 涉及游戏代码。以同步实体 ID 和年龄重建轨迹，在原有 22 tick 内成形。借用现有灰度粉末贴图，按帧共用粒子预算。客户端无新增持久状态，未改服务端、法术表、书页、咏唱或数值。
- [快速契约](tests/contracts.py) 与 [实机检查](dev/pillar/CheckPillar.java) 保留回归保护。[取样驱动](dev/pillar/java/PillarCheck.java) 新增早期漂浮和模拟旁观聚合截图。README 已换掉旧的蓝环提示与配图。
- [用户裁决](RULES.md) · [规格](docs/specs/2026-12-29-earth-pillar-formation.md) · [计划](docs/plans/2026-12-29-earth-pillar-formation.md)。此前七支合并交接可读 `git show ea8a9ae:HANDOFF.md`。

## 待办

本轮没有待开发项。对当前 main 的功能提交预检可快进。含文档的分支与其他同基线工作树的重叠文件见 [最终预检](runs/capture/formation/preflight.log)。只在用户另行安排时处理合并。运行录像、正式包和证据目录在本工作树内，由 Git 忽略。

## 踩过的坑

- 旧检查用旁观端的蓝色像素确认巨岩存在。现在将命中前的地面和空中分开测，用碎岩、暖色沙尘和成形巨岩确认旁观效果。保留命中波和玻璃上方的正向检查。两次施法另查 [连续帧](runs/capture/formation/continuous.log)，覆盖 65 张命中前画面，其中 43 张在聚合阶段。
- [隔离撤修](runs/capture/formation/red-proof.log) 保留检查，只回退渲染器至 main。[实机退出 1](runs/capture/formation/red-client.log) 精确报 `Blue rings before impact: ground=506 air=6402`，未因编译或缺帧失败。快速契约也退出 1，首份重定向日志中文编码有损，实机断言和退出码清晰。还原原始字节后[两项退出 0](runs/capture/formation/green-proof.log)，两处都是 0 像素，命中波 1847 像素，消退后 0。
- 如以后改动此渲染，使用 `.\gradlew.bat --offline --project-cache-dir .gradle/pillarCheck -I dev/pillar/check.gradle -PrecordPillar runClient` 在一次性平坦世界取证。只跑 `-PimpactOnly` 会跳过聚合检查。独立测试服首次启动时未找到 server.properties，已自动生成并正常保存退出。
