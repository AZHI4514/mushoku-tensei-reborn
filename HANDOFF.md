# HANDOFF · 属性咏唱监督 · 2026-12-28

## 当前状态

- 主树 D:/Develop/mushoku-tensei-reborn，原功能树 D:/Develop/mushoku-task-chant。属性咏唱在 203f5ef 合入，土砦抬升修复 56e298c 已移植为 3fb466d，随后正常合并 feature/chant-mastery 至本地 main@3d851b9，合并前后文件树相同，未推送。
- 04:10 UTC 接续分工为 A integration ≤58 轮、B dual ≤72 轮、C review ≤49 轮。主代理只指挥、审查和记录，实时进展见 NOTES 顶部。保留原树和分支。

## 已改文件

- 规格和计划为 docs 下同名 2026-12-28-chant-mastery.md。C 上轮已修复 EarthCollision 与 PlayerChants，补充 ChantWindowGameTests，原树 runs/chant-qa/fortress-fix2.log 为 101/101。上轮 B 已在 runs/capture/chant-dual-02 保存 HUD、窗口、旁观与重登证据。

## 待办

- 第一项核实 A 在 runs/capture/chant-integration/ 的两树验收和合并后主树运行参数。B 接续独立 chant-dual-03 做土砦快速抬升旁观实测。C 只读核验设定、进阶、特殊施法与失败清理，按结论处理，最后核销验收计划。

## 踩过的坑

- 《魔术设定.md》原文只读。每属性每段 20 次，两个松键区间同时开放，各含起点计 5 tick。圣级完整 CD 60 tick。土枪、雷光保持特例。双端已在键盘和重绑鼠标回调验证 9/10 与 44/45 tick，未用外设或实测公网。旧实机不要冒充新提交的验证。不要操作个人存档或测试外进程。
