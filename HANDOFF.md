# HANDOFF · 2026-12-26

## 当前状态

- `rework/casting-motion`，基线 `main@756ef58`，当前 HEAD `a4dac69`；未切分支、未提交。本次仅整理根目录两本账、交接与入口，文档链接、格式和资源契约检查通过。
- 豪雷单末雷重做已实现；游戏代码上次验证：77 项 JUnit、37 项 GameTest、离线构建、资源与正式 JAR 契约通过。完整客户端视听验收仍待做。
- 两套着色器已在本机 AMD Radeon 610M 上编译、链接；`build/storm-{forming,active,hush,finale}.png` 是离屏云层样张，不是实机截图。

## 已改文件

- 本次：根目录 `NOTES.md`、`RULES.md`、`HANDOFF.md`、`AGENTS.md`。此前 `HANDOFF.md` 已有旧暂存版本，读取工作区文件，不要拿暂存区覆盖它。
- 上次未提交的说明与规格：`README.md`、`docs/specs/2026-12-26-slice-2e-cumulonimbus-redesign.md`。
- 服务端与核心：`magic/core/storm/{StormParams,StormPlan}.java`、`magic/runtime/CumulonimbusEntity.java`；删除旧 `StormTargets.java`。
- 客户端：`client/vfx/{ClientStorm,ClientWater,StormLightningRenderer,StormRenderTypes}.java`；Java 路径相对 `src/main/java/com/azhi/mushoku/`。
- 资源：`assets/mushoku_tensei_reborn/` 下 `shaders/core/cumulonimbus_cloud.{fsh,json}`、`storm_weather.{vsh,json}`、`lang/{zh_cn,en_us}.json`。
- 验证：`StormPlanTest.java`、`CumulonimbusGameTests.java`、`dev/storm2d/` 的 `StormAudit.java`、`tests/contracts.py`；删除旧 `StormTargetsTest.java`。

## 待办

- 若继续豪雷验收：先核对 `git status --short --branch`，用 `.\gradlew.bat runClient --offline`，按 [README](README.md) 学习两术；近处和 128 格各施放一次，另测途中转身和提前松键。
- 观察云心、雨幕和唯一末雷，试听音量、确认震感；双端与多云检查见 [NOTES](NOTES.md)。按实际结果逐条更新，不把旧版验收算到新版。
- 若用户改派任务，优先新任务，保留未验项目；不要自行开工远期路线或提交现有改动。

## 踩过的坑

- `main` 旧文档写过不同射程、61 雷、逐雷选敌和固定姿态；这些已被本分支替代，现行判定见 [RULES](RULES.md)。
- 取消 NeoForge 的 `EntityStruckByLightningEvent` 会阻止 `thunderHit`，但原版仍登记范围内实体；免伤看生命、伤害来源和着火状态，不看 `getHitEntities()` 是否包含施法者。
- 沙箱内离线缺 NeoForm 时先确认是否能读本机已有 Gradle 缓存，不要误判为代码错误或自行升级依赖。
- 读原始参考仓库时遇到过 Schannel `SEC_E_NO_CREDENTIALS` 和浏览器宿主不可用；未引入参考代码，当前验证不依赖远程服务。
