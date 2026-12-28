# HANDOFF · 属性咏唱监督 · 2026-12-28

## 当前状态

- 主树 D:/Develop/mushoku-tensei-reborn，原功能树 D:/Develop/mushoku-task-chant。属性咏唱在 203f5ef 合入，土砦抬升修复 56e298c 已移植为 3fb466d，随后正常合并 feature/chant-mastery 至本地 main@3d851b9，合并前后文件树相同，未推送。
- 04:19 UTC 接续。主树 ff5c174 仅比 301d356 多监督记录。A integration 第 8 轮暂结，累计限 42 轮。复现旁观问题后 B dual 兼 04 复测，限 74 轮，C audit 兼客户端修复，限 72 轮。主代理只指挥、审查和记录，实时进展见 NOTES 顶部。保留原树和分支。

## 已改文件

- 规格和计划为 docs 下同名 2026-12-28-chant-mastery.md。C 上轮已修复 EarthCollision 与 PlayerChants，补充 ChantWindowGameTests，原树 runs/chant-qa/fortress-fix2.log 为 101/101。上轮 B 已在 runs/capture/chant-dual-02 保存 HUD、窗口、旁观与重登证据。

## 待办

- 第一项查 C 在原功能树的旁观生物抬升显示修复，勿重复派工。提交后由 A 在两树验收、合入 main。主树成品准备好才让 B 跑独立 04，对比实图后再由 A 核销计划末项并合入。已有 119/119、101/101、构建、两套契约、9 份运行参数和 12,642 次松键判定仅对应 56e298c 合入时，见 runs/capture/chant-integration/main-3d851b9-*。

## 踩过的坑

- 03 已正常退出。runs/capture/chant-dual-03/probe.log 通过 26 场及 572 张图校验，但不能据此判断所有画面。StormB-cast19 和 cast25 的生物被快速抬升的墙短暂遮没，服务端 6 次成功和 3 次取消或低顶均正确。保留 03 原图，复核 04 时以实际渲染为准，勿改变服务器判定。

- 《魔术设定.md》原文只读。每属性每段 20 次，两个松键区间同时开放，各含起点计 5 tick。圣级完整 CD 60 tick。土枪、雷光保持特例。双端已在键盘和重绑鼠标回调验证 9/10 与 44/45 tick，未用外设或实测公网。旧实机不要冒充新提交的验证。不要操作个人存档或测试外进程。
