# HANDOFF · 魔术暴雨减速 · 2026-12-28

## 当前状态

- 独立工作树 D:/Develop/mushoku-task-rain-slowdown，分支 feature/rain-slowdown，基于本地 main@1141c91。功能和测试提交 1d3d1ae。已完成，只预检，未合并、未推送。
- 豪雷积雨云与雷光正式降雨时，露天生物含施法者移速减半，创造豁免。遮挡、离开、雨停或转创造后恢复，重叠不累乘。服务端临时属性不写存档，不加药水。
- [最终 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 的 SHA-256 为 0779f311549233c298f74450adaf245d209222401f140f5438c53828ec2da682。产物与取证仅在本机，验证版本和范围见 [NOTES.md](NOTES.md) 顶部。

## 已改文件

- StormPlan、CumulonimbusEntity、StormRain 共用降雨时间、半径、云底和挡雨高度判定。StormMobMixin 及其双端配置消除普通生物地面前进输入的二次折减。不改法术数据、雷击保护或天气。
- 中英文提示和 README 更新避雨玩法。开发用 PanelCheckDescriptions 按移出栏按钮的右边界识别介绍列，避免把按钮误算为正文。
- 新增 StormPlanTest 中的雨区边界用例、StormRainGameTests、StormRainMovementGameTests 及 tests/contracts.py 的源码和成品检查。需求和步骤见 [规格](docs/specs/2026-12-28-rain-slowdown.md) 与 [计划](docs/plans/2026-12-28-rain-slowdown.md)。

## 待办

- 本轮无待办。保留工作树和分支，未获新指示前不合并。冲突预检只对应上述本地 main，后续若 main 前进，应对新版本另做预检。
- [取证目录](runs/capture/rain-slowdown/) 中 proof.log 与 walking-proof.log 记录两次隔离撤修。walk-result.txt、hostile-result.txt、descriptions.tsv 为实机样本。jar-final.log、scope.log、preflight.log 对应最终包与预检。

## 踩过的坑

- 咏唱凝雨只作提示，风暴可见范围和伤害范围都不能代替雨区。客户端雨幕与服务端共用 MOTION_BLOCKING 的挡雨面。乘客经 rideTick，需要从载具更新。
- 只验速度属性会漏掉普通生物实走四分之一的问题。保留两只猪的实走对照。若更新 Minecraft 版本，核对 Mob.setSpeed 调用 setZza 的位置，维护 Mixin。
- 早期筛选测试遗漏测试风术的注册类，日志有无关报错。后续筛选需同时保留 SpellTestContent。最终生物移动场次已包含它。未测公网、第三方特殊移动或个人存档。
