# HANDOFF · 四分支已合入本地 main · 2026-12-28

## 当前状态

- 从本地 `1141c91` 开始整合。四个来源提交均为 `main` 的祖先，合并时涉及的 85 个路径都已核对。最后一次 GameTest 修正为 `7d2483e`，快速契约更新为 `aaaf306`，交接只改文档。

| 功能 | 来源 | 合并 | 组合结果 |
| --- | --- | --- | --- |
| 大火球 | `feature/ex-flame@374d324` | `cabd36d` | 火系 20 次读火书，耗魔 25，命中范围伤害与地火 |
| 狱炎火弹 | `feature/exodus-flame@2b0f1db` | `59a276f` | 火系 50 次读同一本书，耗魔 50，沿途单次伤害、熔穿与终点火海 |
| 土枪 | `feature/earth-lance-rectangular@25dc9ce` | `e5138d6` | 单次抬升，3×3×4 平顶共 36 块，升起时上角能拦住两种火弹 |
| 暴雨 | `feature/rain-slowdown@a4e15f7` | `7394c32` | 豪雷、雷光淋雨半速，含施法者，创造豁免，重叠不叠加，避雨恢复 |

- [正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 的 SHA-256 为 `87ceaebc4938583ad8e5b0e90070020bad261b18d9d1e9751946bed167a8cb04`。[玩家说明与实机图](README.md) · [版本与验证范围](NOTES.md) · [本机证据](runs/capture/merge-four-20261228/)。构建和运行日志由 Git 忽略。
- 主树 JDK 21 下 Wrapper 构建通过，147/147 单测含 4 项面板布局。独立 GameTest 两个随机起点各 132/132。源码与成品契约、九份启动文件和 221 个产品类、102 份资源通过[审计](runs/capture/merge-four-20261228/resume-audit.log)。[独立专服](runs/capture/merge-four-20261228/server-jar-final.log) 在隔离目录只加载正式包与运行依赖，识别三组模组命令后正常退出。
- 主树真实客户端通过五尺寸双语面板、十术图标、双火术咏文与独立冷却、360 组书页面板介绍、土枪迟到校正和狱炎火弹 674 帧。大火球、土枪整段抬升和暴雨玩家实走复用同一产品源码的候选实机。两包仅 22 份文本换行不同，见[交叉复核](runs/capture/merge-four-20261228/resume-verification.log)。

## 已改文件

- `src/main` 保留双火术注册、门槛、独立效果、资源与许可，补齐大火球和水弹双语实体名。土枪几何在 `LancePlan`，雨幕判定和输入修正在 `StormPlan`、`CumulonimbusEntity`、`StormRain`、`StormMobMixin`。
- `tests/contracts.py`、`src/test`、`src/gameTest` 和 `dev/panel` 覆盖注册、真实载入、同一玩家切换双术、临时土枪碰撞、半速实走和测试场地。README、玩家截图及两本账同步。
- 本机 `D:/Skill/skills/merge-branch-runtime-repair` 的入口、检查清单与 UI 提示已更新。保留原有本地修改，未提交外部技能仓库。[技能验证记录](runs/capture/merge-four-20261228/skill-final.log)。

## 待办

- 本次无剩余待办。保留四条来源分支和隔离树 `D:/Develop/mtr-integration-4`。远端 `main` 复核为 `1c06337`，未推送。未进入个人存档，未测公网或第三方光影、领地模组。

## 踩过的坑

- 双火术直接预检有 16 个冲突文件，其中 7 个在产品目录。首支合入后另写了 NOTES，实际第二次合并多 1 个文档冲突。土枪仅两份文档冲突，暴雨为三份文档和一个面板探针。单取一边的火书会丢掉另一门的门槛。
- 两种语言可同时缺同一实体名。咏文的时长表仍有 ID 也可能漏载。隔离撤修时固定检查，逐门只撤载入项，10 次都只报对应 ID，逐次恢复通过。见[快速检查](runs/capture/merge-four-20261228/chant-fast-proof.log)、[实体名](runs/capture/merge-four-20261228/entity-final-proof.log)、[火书](runs/capture/merge-four-20261228/book-proof.log)、[客户端](runs/capture/merge-four-20261228/chant-proof.log)与[成品隔离](runs/capture/merge-four-20261228/packaging-proof.log)。
- 首次主树独立服 129/131。随机起点可能让跑道和蜜蜂落在不更新实体的区块。修正测试摆位并检查 256 个偏移，保留原速度和位移判定。[只撤摆位](runs/capture/merge-four-20261228/rain-site-proof.log) 命中越界断言，原样恢复后通过。
- 两术都不爆炸。关闭 `doFireTick` 会阻止铺火，狱炎仍可熔掉白名单内材料，包含玩家放置的同种方块。
