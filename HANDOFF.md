# HANDOFF · 属性咏唱监督 · 2026-12-28

## 当前状态

- 主树 D:/Develop/mushoku-tensei-reborn，唯一原功能树 D:/Develop/mushoku-task-chant，分支 feature/chant-mastery@d921a5d 无冲突合入本地 main@203f5ef，未推送。两树均已过 119 单测、94 独立服、build 与两套契约。新增的土砦碰撞复测暴露问题，修复与复验完成前不能交付。
- 本轮 A integration 限 55 轮，B dual 限 56 轮，C collision 限 58 轮。主代理只指挥、记录、审核和统筹合入。接续时先看 NOTES 当前和两树工作区，查运行中的测试和日志，不重复建树。

## 已改文件

- 规格和计划为 docs 下同名 2026-12-28-chant-mastery.md。A 复核全阶、存档、指令、特殊施法和合并结果。B 核实 runs/capture/chant-dual-02 的帧、日志及退出，原测试运行已结束。C 在原分支接续 ChantWindowGameTests.java，核实自动无咏唱和短窗土砦抬升。监督独占主树 NOTES 与 HANDOFF。

## 待办

- 第一项核对 C 的复现结论和修复。原树 runs/chant-qa/fortress-repro.log 新增 3 项中 2 项失败。待 C 提交后交 A 验分支和合回主树、重建三套运行参数、test build、独立 runGameTestServer 及两套契约，脚本在主树 runs/capture/chant-integration/。B 核图完成后核实新版本是否需要再做实机，按实际结果勾计划。

## 踩过的坑

- 《魔术设定.md》原文只读。每属性每段 20 次，两个松键区间同时开放，各含起点计 5 tick。圣级完整 CD 60 tick。土枪、雷光保持特例。双端已在键盘和重绑鼠标回调验证 9/10 与 44/45 tick，未用外设或实测公网。旧实机不要冒充新提交的验证。不要操作个人存档或测试外进程。
