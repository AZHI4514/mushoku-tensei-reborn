# HANDOFF · 独立冷却与快捷栏 · 2026-12-28

## 当前状态

- 工作树 `D:/src/spell-cooldowns`，分支 `feature/spell-cooldowns-bar`，基于本地 `main@1c06337`。产品与回归提交 `d7782b3`，后续仅收尾文档。本次没有合并或推送。
- 每人每术独立冷却。按 K 从研习目录加入或移出，按 V 按顺序换术，按 R 施法。左侧金框与指针标当前，蓝条显示各自剩余冷却。新角色第一门自动入栏，其余手动。无栏旧档按 ID 装至多十门并保留所选。移出保留学习、熟练度与剩余冷却。
- Wrapper 构建、132 项单测、109 项 GameTest、源码和成品契约通过。客户端中英各 5 种尺寸。两个隔离临时世界分别验证了同系连施时两条冷却独立消退，以及学会 11 门、装满 10 格、拒绝超额并循环回首。没有打开个人存档。
- 只读冲突预检用 `git merge-tree --write-tree --name-only main HEAD`，与本地 main 无冲突。没有向 main 写入改动。

## 已改文件

- [进度与队列](src/main/java/com/azhi/mushoku/magic/core/SpellProgress.java)、SpellView、PlayerSpells、SpellUiPackets、[施法](src/main/java/com/azhi/mushoku/magic/runtime/PlayerChants.java)。视图协议 4，双端同时更新。
- [K 面板](src/main/java/com/azhi/mushoku/client/ui/MagicPanel.java)、[左侧快捷栏](src/main/java/com/azhi/mushoku/client/ui/SpellBarHud.java)、MagicUi、PanelLayout 和中英语言。八张正式像素图、法术数据与时长均未修改。
- 回归覆盖 tests/contracts.py、JUnit、[跨术 GameTest](src/gameTest/java/com/azhi/mushoku/magic/runtime/SpellCooldownGameTests.java)、既有 GameTest 和 dev/panel。规格和计划均为 `2026-12-28-spell-cooldowns-bar.md`。
- 成品 [mushoku_tensei_reborn-0.1.0.jar](build/libs/mushoku_tensei_reborn-0.1.0.jar)。[证据目录](runs/capture/cooldowns/) 保留本机日志、测试驱动、[K 截图](runs/capture/cooldowns/catalog.png)、[独立冷却四帧](runs/capture/cooldowns/cooldowns.png) 和[八术全屏](runs/capture/cooldowns/eight.png)。详细记录看 [NOTES.md](NOTES.md) 顶部。

## 待办

- 已完成，本轮不合并。除非用户后续明确要求，不操作 main。新任务先读 NOTES.md、RULES.md、HANDOFF.md 并核对工作区。旧交接可查 `git show 1c06337:HANDOFF.md`。
- 未测公网多人和外部光影。不要把临时演示的三门术加入正式数据。

## 踩过的坑

- 旧 ChantWindowGameTests 用水弹检查别的术何时恢复，这会将共用冷却当成预期。现按原术复测到期前一刻与到期时刻，另有跨术测试。隔离回退 PlayerChants 后契约报 3 项，服务端命中 `Mist cooldown blocked immediate water ball`，恢复同一测试通过，见 [proof.log](runs/capture/cooldowns/proof.log)。
- 去重计数为布局 4 加其余 128，独立服务器专项 1 加其余 108。构建和探针使用独立输出。主菜单探针检查绘制参数，真正的 HUD 像素结果看 world.log、pixels.log、capacity.log。个人视图同步和实际施法冷却是独立消息，切栏不能重建或清除计时。
