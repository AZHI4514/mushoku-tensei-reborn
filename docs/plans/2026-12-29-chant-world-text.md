# 咒文显示 · 实施计划

[验收条件](../specs/2026-12-29-chant-world-text.md) · main@dffa5e8 · Minecraft 1.21.1 / NeoForge 21.1.267 / JDK 21。复用原字体、十份咒文、客户端施法时钟和世界渲染事件，无新注册或外部资产。

- [x] 先对照视频与原渲染，按完整行宽排字，按字符和句内时钟采样，整组写完才启动小幅竖向位移。约 15 分钟。
- [x] 给每次施法保存句子位置，一、三人称和旁观共用世界渲染。分别判定文字和符文的可见性，处理刷新、中断、重开与退场。约 20 分钟。
- [x] 新增针对三项行为的回归，隔离副本单独撤修并核对失败原因，原样恢复复验。约 15 分钟。
- [x] 临时平坦世界检查实机移动、回看、换句、视角、遮挡和中断。构建、核包、独立测试服和只读冲突预检，更新两账和交接。约 20 分钟。

## 回归入口

- 单测使用 `.\gradlew.bat --offline test --tests "*ChantVerseTest"`。检查词内前缀、中文码点、微抖时机、原位退场、中断与重开。
- 画面使用 `.\gradlew.bat --offline --project-cache-dir .gradle/chantWorld -I dev/chantWorld/check.gradle runClient`。仅建一次性平坦世界，1280×720 下用实际水弹施法和模拟远端角色。默认保存各场景首帧、samples.txt 和 result.txt，在 runClient 前加 `-PrecordChant` 可记录所有帧。
- 仅测窄屏时在 runClient 前加 `-PnarrowChant`。800×600、默认视野下首字必须落在画面内，检查到第一句完整显示即退出。
- 日志在本地 `runs/capture/chant-world/`，实机原帧在 `runs/chantWorld/<本轮目录>/`。正式包用不带开发脚本的 Wrapper 构建，`python tests/contracts.py --jar build/libs/mushoku_tensei_reborn-0.1.0.jar` 同时检查三份显字和定位类是否随包。
