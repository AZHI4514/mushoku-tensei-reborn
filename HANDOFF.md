# HANDOFF · 属性咏唱监督 · 2026-12-28

## 当前状态

- 主树 D:/Develop/mushoku-tensei-reborn，原功能树 D:/Develop/mushoku-task-chant。属性咏唱在 203f5ef 合入，土砦抬升修复 56e298c 已移植为 3fb466d，随后正常合并 feature/chant-mastery 至本地 main@3d851b9，合并前后文件树相同，未推送。
- 04:52 UTC。7750bca 已合入 main@5740973。旧代理均已停止，04 已退出，用户要求取消不必要的复测，不开 05。原树已快进至 main@df79922，A timing ≤52 轮查云雨和雷光，C footing ≤42 轮查快速土砦，B integration ≤50 轮核实 HUD 旧证据及统筹合入。主代理只指挥、审查和记录，进度见 NOTES 顶部。

## 已改文件

- 规格和计划为 docs 下同名 2026-12-28-chant-mastery.md。C 上轮已修复 EarthCollision 与 PlayerChants，补充 ChantWindowGameTests，原树 runs/chant-qa/fortress-fix2.log 为 101/101。上轮 B 已在 runs/capture/chant-dual-02 保存 HUD、窗口、旁观与重登证据。

## 待办

- 先看 A/C 是否已在原树提交，B 第一阶段核查 HUD 两个异常样本。只补有证据的分档演出缺漏，复用 04 第 25 场三帧数据。B 第二阶段在放行后合入 main，一次性验收有改动的版本并记录未验项。上轮 124/124、101/101、构建、两套契约、9 份运行参数和 12,642 次松键判定只覆盖 5740973 对应代码。

## 踩过的坑

- 03 已正常退出。runs/capture/chant-dual-03/probe.log 通过 26 场及 572 张图校验，但不能据此判断所有画面。StormB-cast19 和 cast25 的生物被快速抬升的墙短暂遮没，服务端 6 次成功和 3 次取消或低顶均正确。保留 03 原图，复核 04 时以实际渲染为准，勿改变服务器判定。

- 《魔术设定.md》原文只读。每属性每段 20 次，两个松键区间同时开放，各含起点计 5 tick。圣级完整 CD 60 tick。土枪、雷光保持特例。双端已在键盘和重绑鼠标回调验证 9/10 与 44/45 tick，未用外设或实测公网。旧实机不要冒充新提交的验证。不要操作个人存档或测试外进程。
