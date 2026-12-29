# HANDOFF · 水弹缩略图｜2026-12-29

## 当前状态

本轮重绘已完成，未合并、未推送。工作树 `D:/Develop/mtr-waterball-thumbnail`，分支 `feature/waterball-thumbnail`，基线为本地 `main@ea8a9ae`，资源和回归检查提交 `88ca877`。本机取证与构建输出由 Git 忽略。

[前后对照](runs/capture/waterball-thumbnail/preview.png) · [15 门法术联排](runs/capture/waterball-thumbnail/series.png) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [验收进度](NOTES.md)

## 已改文件

- [water_cube.png](src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic/water_cube.png) 是唯一改动的产品文件。保留水立方，重绘三面水纹、亮边、飞溅与两股分开的尾迹。96×96，透明底，10 种实色。沿用现有选图与缩放，实体、玩法和面板代码均未改。
- [WaterBallThumbnailTest](src/test/java/com/azhi/mushoku/client/ui/WaterBallThumbnailTest.java) 使用 JDK 自带的 ImageIO 校验尺寸、透明背景、硬边与系列色数范围。可用 `.\gradlew.bat --offline test --tests "*WaterBallThumbnailTest"` 单跑。
- 规格与计划在 [规格](docs/specs/2026-12-29-waterball-thumbnail.md) 和 [计划](docs/plans/2026-12-29-waterball-thumbnail.md)。决定与工作经过见 RULES 和 NOTES。

## 待办

无剩余开发项。保留独立分支，不合入 main。与本地 main 的预检及同基线其他工作树在检查当时的文档重叠，见 [preflight.log](runs/capture/waterball-thumbnail/preflight.log)。其他工作树会继续变化。

- [构建和定向测试](runs/capture/waterball-thumbnail/build.log)、[源码和成品契约](runs/capture/waterball-thumbnail/contracts.log) 通过。[包内比对](runs/capture/waterball-thumbnail/audit.log) 新包 SHA-256 为 `274ea8d2dccfe224667fefa54834b3592f0461999692f799ee034d650116ceb2`。与主线已验包相比，270 个产品类完全一致，18 份文本只有换行不同，实质差异仅一张图。
- [客户端取证](runs/capture/waterball-thumbnail/frames.log) 在主菜单通过临时检查程序调用正式 [水系教科书](runs/capture/waterball-thumbnail/PrimerScreen.png)、[K 面板](runs/capture/waterball-thumbnail/MagicPanel.png) 和 [十格快捷栏](runs/capture/waterball-thumbnail/Bar.png) 绘制入口。逐像素比对覆盖 200、128、40 三种实际边长，均保留 10 色。未进入个人存档，未重跑不受这张图影响的全量单测和独立 GameTest 服。

## 踩过的坑

- 旧图也有 96×96，单查路径、宽高或打包一致性会漏检。[撤图证据](runs/capture/waterball-thumbnail/proof.log) 显示测试文件未变，在 `runs/proof-waterball` 仅还原基线 PNG 时退出 1，实报 821 个半透明像素、842 种实色。恢复后测试通过，364 个源文件与分支逐字节一致。
- 临时取图时 `grant` 只自动装入首术，其他九格要调用 `setSlot`。第一次在取图前发现，已修正取证程序，没有改变游戏规则。实际截图的最近邻采样在正好等距时可能选择两侧任一像素，验证只放宽这些等距点。
