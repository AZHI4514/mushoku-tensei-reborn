# HANDOFF · 魔力槽重绘｜2026-12-29

## 当前状态

工作树 `D:/Develop/mtr-mana-hud`，分支 `feature/mana-hud`，基线为本地 `main@ea8a9ae`。功能和检查在 `d4dbbf9`。已完成，未合并、未推送。用户只要求预检并报告，保留分支。

[实机对照](runs/capture/mana-hud/comparison.png) · [生存模式](docs/player-media/mana-hud.png) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [冲突预检](runs/capture/mana-hud/preflight.log)

![快捷栏右侧的魔力槽](docs/player-media/mana-hud.png)

## 已改文件

- [ManaHud](src/main/java/com/azhi/mushoku/client/ManaHud.java) 与 [ManaGauge](src/main/java/com/azhi/mushoku/client/ManaGauge.java) 使用原创 [蓝晶星盘图集](src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic/mana.png)。大图标 21×21，小图标 13×13。常规、紧凑、双行三档按可用宽度与上限选取。仅剩 1 点仍亮，未满不填满，保留左右手避让、土砦提示、首次同步与隐藏条件。
- [规格](docs/specs/2026-12-29-mana-hud.md) · [计划](docs/plans/2026-12-29-mana-hud.md) · [玩家说明](README.md) · [进度](NOTES.md)。不改 K、书、施法、魔力数值、存档或网络。
- [单测](src/test/java/com/azhi/mushoku/client/ManaGaugeTest.java) 3/3，[源码与成品契约](runs/capture/mana-hud/restored-contract.log) 通过。[客户端驱动](dev/mana/java/ManaHudCheck.java) 11/11，含按 R 发射火球弹后 100→97、空与满、1/9999、9998/9999、320 宽四位数、攻击、左主手配盾及土砦、F1 与旁观。[实机原图](runs/capture/mana-hud/frames/)
- [成品审计](runs/capture/mana-hud/audit.log) 正式包 SHA-256 为 `7ae35a7fd856e72f4ca99b4936608dd81d68a3f43939ab7e258d9a7c0d204cc1`。272 个类与 135 份资源和恢复实机的输出一致，未打入测试驱动。相对 main 的 18 份文本仅换行不同，其余差异限于 3 个客户端类和 1 张图集。

## 待办

本轮无待开发项。主树上已验证的 177 项 GameTest 未重跑，本支只跑了变更涉及的单测和实机。没有进入个人世界，未验第三方字体、光影与公网多人。只有画面或检查再改时才需按影响复测，入口为 `.\gradlew.bat --offline --project-cache-dir .gradle/manaCheck -I dev/mana/check.gradle runClient`。证据和隔离副本分别在本机 `runs/capture/mana-hud`、`runs/proof-mana`，不随 Git 分发。

## 踩过的坑

- [隔离首段](runs/capture/mana-hud/proof.log) 仅恢复向下取整，原错在 1/100 就出现。临时外层脚本误以为首个失败是 1/9999。接着读取同一份失败 XML，恢复后同一单项通过。[接续及实机证据](runs/capture/mana-hud/resume.log)
- 字体着色有约 3 级色差。最初按精确 RGB 查字误报，检查改用容差 4 加原版字形逐像素比对。只换回基线 ManaHud 时源码契约和实机均退出 1，九个可见场景均报缺星盘，恢复后两者均退出 0。另在[临时包仅去除图集](runs/capture/mana-hud/packed.log)，唯一报错指向 mana.png，原字节恢复后通过。
