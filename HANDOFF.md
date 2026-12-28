# HANDOFF · 两分支合入 main · 2026-12-28

## 当前状态

- 本地 `main` 已合入 `feature/unified-magic-descriptions` 与 `feature/deep-mist-update`。两个分支均保留，未推送，当前 `main` 为 `6a34d9c`，代码合并提交为 `d5e3ffb`，回归契约提交为 `620e1e7`。
- 统一介绍分支让教科书和 K 面板复用同一套八术中英文介绍，显示单次耗魔、完整咏唱和完整冷却，并保留独立描述契约、设定时长契约和隔离客户端检查。
- Deep Mist 分支把浓雾总生命周期改为 600 tick（30 秒），并限制雾内敌对生物对玩家的索敌距离为 1 格，包含可见性事件、换目标事件和逐 tick 清理既有远距离目标。

## 合并与验证

- 代码路径无冲突。合并时只有 `NOTES.md`、`HANDOFF.md` 的交接记录需要人工合并。
- 合并后已从当前 `main` 工作树重新执行 `clean test build`、独立 `runGameTestServer`、`python tests/contracts.py --jar build/libs/mushoku_tensei_reborn-0.1.0.jar`、`*PanelLayoutTest` 和两次隔离客户端面板检查。单测、构建、契约均通过，GameTest 为 107/107，布局通过，真实面板通过五种尺寸，介绍探针通过 288 组。
- 新增快速契约会检查 Deep Mist 的敌对生物限制路径，避免只保留文案或 GameTest 而丢掉服务端运行逻辑。

## 待办

- 撤回修复的红绿证据在 `runs/capture/merge-20261228/deep-mist-contract-red.log` 和 `deep-mist-contract-green.log`。skill 已更新，补充候选树脚本来源和服务端状态路径检查。

## 踩过的坑

- 直接从主树调用契约脚本并用 `--root` 指向分支会执行主树脚本，产生旧契约误报。分支预检必须使用候选树自己的 `tests/contracts.py`。
- 客户端介绍探针日志出现一次 sessionserver 超时警告，但探针仍返回 288 组通过并正常退出。它是环境网络告警，不是面板断言失败。
