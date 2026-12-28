# HANDOFF · 统一书页与 K 面板的魔术介绍 · 2026-12-28

## 当前状态

- 工作树 `D:/Develop/mushoku-task-unified-descriptions`，分支 `feature/unified-magic-descriptions`，基于本地 `main@ba04f0a`。产品提交为 `de42bd3`，检查止于 `0de6c96`，后续仅记交接。按用户要求保留分支，未合并、未推送。
- 教科书和 K 面板已统一 8 门正式魔术的中英文介绍。先用一句话说明玩法和按键，再列单次魔力、完整咏唱时间和完整冷却时间。已学状态、当前熟练度、其他界面、像素缩略图和施法行为保持原样。
- 主代理只指挥、复核、记录各人进度，子代理各限 90 轮。先看本树 [进度账](NOTES.md) 开头及 [本轮范围](RULES.md)。主树的旧交接记录属于历史基线。

## 已改文件

- `de42bd3` 改动 MagicPanel、MagicUi、PaperScreen、PrimerScreen 和中英文语言文件。两屏共用 `PaperScreen.description`。同一提交在 `tests/contracts.py` 增加针对介绍的检查。
- `1fd9c75` 只改 `dev/panel`。隔离客户端的 [运行记录](runs/capture/unified/screens/candidate.audit) 和 [逐项结果](runs/capture/unified/screens/candidate.descriptions.tsv) 对应产品 `de42bd3`。8 术 × 2 屏 × 2 语言 × 3 档熟练度 × 3 种尺寸共 288 组通过，含 F8/F9 改键。
- `0de6c96` 只改 `tests/contracts.py`。从只读《魔术设定.md》解析七阶完整时长，对照 `ChantMode` 和 8 份正式法术 JSON。现有 8 术用到初、中、上、圣、王五阶。
- [分支 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 已通过 [筛选构建和 3 项面板单测](runs/capture/unified/package/build-record.log)。[成品核对](runs/capture/unified/package/artifact-audit.log) 通过，192 个类、86 份资源与正式输出一致。本次改动的四个界面类与两份语言文件也与实机检查版本一致，开发探针未入包。日志、逐项记录和包保存在本机工作树。

## 待办

- 本任务已完成。与 `main@ba04f0a` 无代码冲突，保留分支，不合并。接续时只补了此前缺少的成品核对，未重复启动客户端或构建。全量单测和独立 GameTest 未在本分支重新执行。

## 踩过的坑

- 原草稿缺「介绍」标签和雷光松键提示，长句有叠行风险。保留检查，隔离撤回六份产品修复报 36 项，仅恢复按个人档位计时或仅去掉水弹按键各报 1 项。恢复原字节后检查通过，见 [撤修记录](runs/capture/unified/contracts/proof.log)。
- 王级完整冷却应为 100 tick。临时改成 99 tick 时 [检查报错](runs/capture/unified/contracts/timing-red.log)，[恢复后通过](runs/capture/unified/contracts/timing-green-after-restore.log)。沿用既有结果。
- 主树 `D:/Develop/mushoku-tensei-reborn/NOTES.md` 留有早期监督记录，尚未提交。未来如获合并授权，先保留并协调这份文档，避免覆盖。此前主树的全量验收只作历史参考，可查 `git show ba04f0a:HANDOFF.md`。
