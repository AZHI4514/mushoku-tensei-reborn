# 封锁结界实现计划

沿 main@dffa5e8 的 1.21.1 / NeoForge 21.1.267、JDK 21。参考 D:/BlockbenchAssets/magic_animate_effect/Confinement_Barrier.webp（512×288、228 帧，俯视紫阵、暗紫环境及抬手发光）。移植 orbital-laser@bd5351c9 的 mod/shaders/strike.wgsl 环、交错三角、转动符文与脉动算法，保留 MIT 许可。原图只用于对照。

- [x] 登记术与结界书，接入门槛、文本、咏文和像素图。
- [x] 纯计算定义圆柱内外和射线交点。维度 SavedData 保存位置、时间、标识、制作者，不占区块票。运行层负责碰撞、施法校验与结算。
- [x] 客户端同步阵及预览，按施法时钟绘制掌心、地阵及光幕，匹配内外判定。
- [x] 契约、单测、独立 GameTest、书页/K 面板与实景。隔离撤修确认新断言能报错，复原验收构建产物。
- [ ] 记录证据和交接，预检与 main 的冲突，保留分支。
