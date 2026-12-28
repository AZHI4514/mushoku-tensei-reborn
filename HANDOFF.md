# HANDOFF · 属性咏唱监督 · 2026-12-28

## 当前状态

- 本轮已交付。功能分支已完整合入本地 main，无冲突，工作树保留。主树成品为 `build/libs/mushoku_tensei_reborn-0.1.0.jar`。七阶 19 对时长与冷却、神级禁用两项及 12,642 次松键判定见 `runs/capture/chant-integration/main-04364f5-timing.log`。
- 主树 D:/Develop/mushoku-tensei-reborn 的本地 main@04364f5 已合入 D:/Develop/mushoku-task-chant 的 feature/chant-mastery@c5b2441。未推送。主树 runs/capture/chant-integration/main-04364f5-* 有构建、125/125 单测、102/102 独立 GameTest、源码及 JAR 契约通过记录。04:59:37 UTC 已退出。
- 本地 main 在 89e0612 又合入原功能树 feature/chant-mastery@354a35d 的两份检查，未触碰正式源码，未推送。主树 runs/capture/chant-integration/main-89e0612-delta.log 核实与 04364f5 正式内容一致，JAR 仍为 7f822143…，源码和 JAR 契约、增量测试编译均通过。

## 已改文件

- 规格和计划为 docs 下同名 2026-12-28-chant-mastery.md。203f5ef 属性咏唱，3d851b9 土砦抬升，5740973 旁观显示，04364f5 补齐晚包、插值末帧、重复墙块和两术凝雨。自动验证与双端证据分开，详见 NOTES。
- 1585316 增加 tests/contracts.py 土砦显示检查，354a35d 扩展 CumulonimbusGameTests 的三档凝雨快照。撤修及还原证据在原树 runs/chant-qa/footing-contract-*.log 和 storm-proof/final-{red,restored}.log。六组快照断言定向执行，主树编译得到相同字节码，外层注册和调用静态检查。未再启动整服。
- 交接收尾仅跟踪 NOTES 和 HANDOFF。A a_delivery 核对了 [试玩指引](README.md#三段咏唱与松键时机) 和本机 `runs/capture/chant-dual-04/hud-detail.png` 的七组实机对照。B b_finish 在本机 `runs/capture/chant-integration/` 复现旧入口重复调用，恢复后 19/19 项隔离模拟通过，见 `guard-regression-old-052205.log`、`guard-regression-restored-052219.log`。脚本与日志不进 Git 或正式包。

## 待办

- 本任务无待办，所有代理均已结束。若只需查验历史结果，在主树运行 `python -B runs/capture/chant-integration/resume_check.py feature/chant-mastery`。该本机入口只读，分别列出 89e0612 增量与 04364f5 全验。若有新任务，按新任务改动范围安排验证。

## 踩过的坑

- runs/capture/chant-dual-04/driver-run.log 末尾 success，probe-04.log 判定 26/26，640 张原图。该轮旧包第 25 场另有三帧旁观下沉，之后才修复。土砦与凝雨修复通过自动化验证，未重跑双端。进度条源码自 04 后未变。

- 《魔术设定.md》原文只读。每属性每段 20 次，两个松键区间同时开放，各含起点计 5 tick。圣级完整 CD 60 tick。土枪、雷光保持特例。双端已在键盘和重绑鼠标回调验证 9/10 与 44/45 tick，未用外设或实测公网。旧实机不要冒充新提交的验证。不要操作个人存档或测试外进程。
