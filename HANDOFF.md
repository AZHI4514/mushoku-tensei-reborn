# HANDOFF · 2026-12-26

## 当前状态

- `rework/casting-motion`，基线 `main@756ef58`，当前 HEAD `452e5f1`；工作区有未提交的风雾、粒子、性能、验收脚本和账本改动，未切分支、未提交。
- 豪雷单末雷重做与本轮风雾补丁已实现；`test`、`build`、38/38 GameTest、契约和 `git diff --check` 通过。自动化双端客户端已在 NVIDIA RTX 5060 Laptop / OpenGL 4.6 完成形成、雨幕、边缘出界、重入、双云和末雷捕获，未出现自定义着色器编译错误。
- `build/libs/mushoku_tensei_reborn-0.1.0.jar` 已刷新并包含 `storm_gust.{vsh,fsh,json}`；用户自己的完整客户端声音、震感、姿态与屋檐挡雨仍未手动验收。

## 已改文件

- 收尾时暂存区为空；未提交的是 `NOTES.md`、`RULES.md`、`HANDOFF.md`、`README.md`、`dev/storm2d/caster.txt`、`ClientStorm.java`、`StormRenderTypes.java`、`StormPlan.java`、`StormPlanTest.java`、`tests/contracts.py` 和未跟踪的 `storm_gust.{vsh,fsh,json}`。
- 以下是整个分支的改动范围，不是待提交清单；`AGENTS.md` 与单末雷规格已在 HEAD 中。
- 服务端与核心：`magic/core/storm/{StormParams,StormPlan}.java`、`magic/runtime/CumulonimbusEntity.java`；删除旧 `StormTargets.java`。
- 客户端：`client/vfx/{ClientStorm,ClientWater,StormLightningRenderer,StormRenderTypes}.java`；Java 路径相对 `src/main/java/com/azhi/mushoku/`。
- 资源：`assets/mushoku_tensei_reborn/` 下 `shaders/core/cumulonimbus_cloud.{fsh,json}`、`storm_weather.{vsh,json}`、`storm_gust.{vsh,fsh,json}`、`lang/{zh_cn,en_us}.json`。
- 验证：`StormPlanTest.java`、`CumulonimbusGameTests.java`、`dev/storm2d/` 的 `StormAudit.java`、`tests/contracts.py`；删除旧 `StormTargetsTest.java`。

## 待办

- 若继续豪雷验收：先核对 `git status --short --branch`，关闭旧客户端后用 `.\gradlew.bat runClient` 或替换外部启动器的 JAR，按 [README](README.md) 学习两术；近处和 128 格各施放一次，另测途中转身和提前松键。
- 观察云心、雨幕和唯一末雷，试听音量、确认震感；双端与多云检查见 [NOTES](NOTES.md)。按实际结果逐条更新，不把旧版验收算到新版。
- 若用户改派任务，优先新任务，保留未验项目；不要自行开工远期路线或提交现有改动。

## 踩过的坑

- `main` 旧文档写过不同射程、61 雷、逐雷选敌和固定姿态；这些已被本分支替代，现行判定见 [RULES](RULES.md)。
- 取消 NeoForge 的 `EntityStruckByLightningEvent` 会阻止 `thunderHit`，但原版仍登记范围内实体；免伤看生命、伤害来源和着火状态，不看 `getHitEntities()` 是否包含施法者。
- 沙箱内离线缺 NeoForm 时先确认是否能读本机已有 Gradle 缓存，不要误判为代码错误或自行升级依赖。
- 读原始参考仓库时遇到过 Schannel `SEC_E_NO_CREDENTIALS` 和浏览器宿主不可用；未引入参考代码，当前验证不依赖远程服务。

## 本轮补充

- 已在 `rework/casting-motion` 增加 S+0 独立狂风雨雾渲染：`storm_gust` 着色器复用地表高度图，在豪雷区域内快速沿风向卷动。
- 已在 `ClientStorm` 增加共享预算内的树叶/草块高速粒子；原豪雷垂直雨幕仍保持 S+80，其他逻辑未改。
- 风雾改用云心 X/Z 取样、Y 写高度和 `32×32` 平面网格；雨幕坐标保持原样。当前体积云宽高各为主画面 1/4，步数 `36/18`，并非早期试验值 `32/16`。
- `gradlew.bat test --offline`、`gradlew.bat build`、`gradlew.bat runGameTestServer --offline`（38/38）、`python tests/contracts.py` 和 `git diff --check` 已通过；真实 `runClient` 已启动并确认 AMD OpenGL 4.6。
- 用户手动声音、震感、姿态与屋檐挡雨仍未签字；独立 `dev/storm2d` 首次因隔离构建目录缺 `neoform-runtime:2.0.31` 失败，依赖缓存后已完成双端脚本复测。

## 续接复测

- 已做｜自动化验收依赖通过临时放行后已缓存；首次运行确认 NVIDIA RTX 5060 Laptop，形成阶段 `gustPassPeak=1`，雨幕阶段 `weatherPassPeak=1`。
- 已做｜边缘脚本先因存档选中水弹而误测，已在 `dev/storm2d/caster.txt` 加入显式 `V` 切术，再跑双端成功。
- 已验｜出界状态保留 1 个客户端视图，重入同一 UUID 年龄从 92 到 186；双云阶段 2 路云/雨幕/风雾通过，服务端每朵只记 1 道末雷。
- 已验｜自动化画面/指标显示单云首次雨幕冷启动约 20.14 ms，后续约 0.17–0.37 ms；双云 `stormMsLast` 约 0.20–0.38 ms，GPU 查询约 0.18–0.39 ms。
- 收尾｜独立 GameTest 再跑 38/38 通过，JAR 契约与类、风雾资源核对通过。本地 `main@756ef58` 可快进至 `452e5f1`，但不包含上述未提交内容；未合并，详见 [NOTES](NOTES.md)。
- 待办｜在用户原客户端核实显卡与帧率，试听雷声/雨声、确认震感、屋檐挡雨和第一/第三人称姿态。自动化测试使用不同视距，不能替代原场景验收。
