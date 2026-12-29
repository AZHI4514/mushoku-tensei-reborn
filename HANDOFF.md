# HANDOFF · 火球弹向上烟花｜2026-12-29

## 当前状态

- 已完成，独立树 `D:/Develop/mtr-fireball-fireworks`，分支 `feature/fireball-fireworks`，从本地 `main@ea8a9ae` 建立。产品提交 `7fa1277`。用户要求只预检，不合并、不推送。上一份七支整合交接可查 `git show ea8a9ae:HANDOFF.md`。
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [19.7 秒实机](runs/capture/fireworks/fireball-fireworks.mp4) · [三阶段预览](runs/capture/fireworks/preview.png) · [进度](NOTES.md) · [预检](runs/capture/fireworks/preflight.log)
- 抬头到正上方再发射火球弹。飞行前缘到达原 24 格上限且全程没撞物，弹心在离出手眼位 23.75 格处绽放。金色膨亮、青白光心、粉紫为主的多色火星向外飞散并下落，最长 48 tick。只改变向上射空的表现，没有原版烟花、额外爆炸、伤害、点火、声音或改块。

## 已改文件

- [FireballEntity](src/main/java/com/azhi/mushoku/magic/runtime/FireballEntity.java) 只在原射空分支按出手方向触发。碰撞、水和原有移除顺序保留。[FireballBurst](src/main/java/com/azhi/mushoku/magic/runtime/FireballBurst.java) 发送独立的一次性 S2C 给同维度绽放点 64 格内的玩家。联机两端应使用同一版本。
- [FireballBloom](src/main/java/com/azhi/mushoku/magic/core/fire/FireballBloom.java)、[ClientFireworks](src/main/java/com/azhi/mushoku/client/vfx/ClientFireworks.java) 和 `fireball_burst` 三份着色器按 UUID、时刻和弹心重现。ClientWater 统一扣除新增与存活预算。只复用 orbital-laser 的 MIT 适用部分，来源在随包许可和 [计划](docs/plans/2026-12-29-fireball-fireworks.md)。未改原书页、面板、模型、咏文、法术数据或存档。
- [定向单测](runs/capture/fireworks/unit.log) 11/11，[独立服](runs/capture/fireworks/server.log) 新增场景 3/3。[真实客户端](runs/capture/fireworks/client-final.log) 第一次本人按 R，第二次转第三人称出手后移开视线，然后两名模拟施法者错峰发射和白天屋顶遮挡。共 5 发，1400 帧，8 个时点实测颜色与消退。使用临时平坦世界，无个人存档。
- Wrapper 已先跑定向单测，再 `build -x test compileGameTestJava`，源码和成品契约退出 0。[审计](runs/capture/fireworks/audit.log) 277 个产品类、137 份资源与最终实机输出相同，15 门法术，未带开发类。正式包 SHA-256 为 `3cf813f9bbe9bc62a209f6add22a5b7d7ecb5e480d8a6e2966de72c5c40cd107`。

## 待办

- [冲突预检](runs/capture/fireworks/preflight.log) 对本地 main@ea8a9ae 无冲突。同期 chant-365、结界优化、土落弹优化、狱炎火弹优化、魔力 HUD、水弹缩略图六个工作树，逐一比对仅 `NOTES.md`、`RULES.md`、`HANDOFF.md` 有文本冲突。包含当时的未提交编辑，没有做组合构建。新实机样本和旧驱动可同时使用共享门槛。
- 本轮无待做功能。保留独立工作树。合并须等用户另行安排。未重跑无关全量套件，未验公网双客户端、第三方光影。临时世界和日志由 Git 忽略。
- 如画面代码有后续变化，定向实机入口为 `.\gradlew.bat --offline --project-cache-dir .gradle/fireballCheck -I dev/fireball/check.gradle -Pfireworks -PrecordFireball runClient`。加 `-PcoreOnly` 可仅验单发亮芯。独立服本轮筛选脚本在 `runs/capture/fireworks/sky.gradle`。

## 踩过的坑

- [服务端撤修](runs/capture/fireworks/proof.log) 只还原旧弹体，缺发消息断言失败。只撤方向判定，斜射误放断言失败。恢复同一文件后 3/3。模拟飞行要调用 `tickNonPassenger`，屋顶用双精度眼高放在精确 24 格。
- 先画光芯再叠尾迹会压暗中心。[隔离撤修](runs/capture/fireworks/client-red-assertion.log) 只剩 9 个白亮像素，命中指定断言。恢复后同一检查测到 1632 个，青色 6701 个。旧 Gradle 脚本隐藏了子进程 stderr，[归档帧对照](runs/capture/fireworks/stderr-proof.log) 确认新脚本带出原文。
- 同期 chant-365 改练习门槛，新实机脚本使用共享常量。[快速契约](runs/capture/fireworks/sample.log) 单独回退到固定 20 时退出 1，恢复后 0，主树门槛下 [驱动字节一致](runs/capture/fireworks/driver.log)。
- 独立服首次启动曾提示缺少 server.properties，随后自动生成并正常保存退出。契约日志中文被 PowerShell 错误解码，保留退出码记录。Gradle 有弃用提示，未升级工具链。
