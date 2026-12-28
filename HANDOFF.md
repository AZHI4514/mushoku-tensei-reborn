# HANDOFF · 施法修复监督 · 2026-12-28

## 当前状态

- 交付树为 `D:/Develop/mushoku-task-bugfix-20261228` 的 `fix/chant-mist-lance-bugs`，基线为本地 `main@e2b846a`。最终提交为 `01dcd9d`，工作树干净。`git merge-tree --write-tree` 与 `git diff --check` 均通过，保留分支，不合并、不推送。主代理只指挥、记录和复核，分工与进度见本树 [NOTES](NOTES.md) 顶部。
- e5d4657 已收齐三项修复，定向回归还原通过。新增契约已完成红绿对照，旧版隔离树报 5 项目标缺口，恢复树通过。
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) 的 SHA-256 为 `1568762a8b6dbaf2d2b2649b2903a6ff934d962f4aa4a1f06cb249e6dd86127f`。浓雾和燃烧领域的同步协议升为第 2 版，联机两端需一同更新。存档结构未改。

## 已改文件

- dd49f47 先修基本门槛，714470b 保留接手时未提交的草稿，9af3ad1 落实规则。e5d4657 收齐 `src` 和 README。完整 20 次后只可练截短，截短 20 次后才可练无咏唱。练习计数、松键窗口、HUD 和下调进度联动。
- 浓雾、燃烧领域、豪雷和雷光各自存续。水弹、吹雪、土砦已有独立实体或结构。土枪一次按键只耗 10 点升起一座 2×2×2 土柱，保留原有冷却、松键练习、碰撞与受阻退款。中英文提示已修改。
- B regress 第 17 轮完成，保留 9 项测试撤回 5 个运行类的修复，旧行为逐项触发断言，恢复后 9/9，见 [GameTest 对照](runs/bugfix-proof/summary.log)。C evidence 第 15 轮完成，门槛错计、调低前置、双窗和 HUD 见 [门槛对照](runs/gate-proof/)，恢复后 4/4。
- `tests/contracts.py` 增补了客户端实例 UUID 与土枪单次提示检查。红绿证据为 `runs/bugfix-proof/contracts-red-new.log`、`contracts-green-new.log`。

## 待办

- 无待办。按用户要求保持当前分支，不合并、不推送。

## 踩过的坑

- 同一任务先后存在两棵工作树。参考树 `D:/Develop/mushoku-fix-recasts@120754f` 和本树的 `src` 均为 `ddf9211246ee56bc191e5abe06d239142768bbef`，构建输入相同。复用参考树构建、`build/test-results/test/` 的 126/126 单测、`runs/gameTestServer/logs/latest.log` 的 106/106 独立服和 [浓雾实机图](runs/bugfix-proof-client/mist-recast.png)，没有重开完整验收或实机。定向用例属于其中一部分，不叠加计数。
- 本树 `runs/deep-mist-green.log` 是旧草稿的失败记录。6 项沿用双窗前置，1 项仍期望土枪抬升四格。默认的本树测试输出不代表正式版。参考树的实机测试只用于浓雾，其他改动依据自动化检查和代码复核。
- 主树 `NOTES.md` 在本轮接手前就有未提交记录，保留原状。以后如获授权合并，先保留这份记录，防止 Git 因同一文件有本地改动而中止。旧参考树及其中未提交的监督记录也未改动。
