# HANDOFF · 属性咏唱监督 · 2026-12-28

## 当前状态

- 主树 D:/Develop/mushoku-tensei-reborn 的本地 main@04364f5 已合入 D:/Develop/mushoku-task-chant 的 feature/chant-mastery@c5b2441。未推送。主树 runs/capture/chant-integration/main-04364f5-* 有构建、125/125 单测、102/102 独立 GameTest、源码及 JAR 契约通过记录。04:59:37 UTC 已退出。
- 05:02 UTC 接续。旧代理均已停止。沿用单树单分支，A storm、C footing 做用户要求的定向回归检出与还原，B integration 核对现有验收。主代理只调度、复核和记账，见 NOTES 顶部。

## 已改文件

- 规格和计划为 docs 下同名 2026-12-28-chant-mastery.md。203f5ef 属性咏唱，3d851b9 土砦抬升，5740973 旁观显示，04364f5 补齐晚包、插值末帧、重复墙块和两术凝雨。自动验证与双端证据分开，详见 NOTES。

## 待办

- 仅跟进 A/C 红绿验证和新增检查的集成，按变更范围复核。不重复启动 04364f5 整套验收。先检查两树状态、代理记录和已有日志，避免把前次交接文字当成尚未执行的命令。

## 踩过的坑

- runs/capture/chant-dual-04/driver-run.log 末尾 success，probe-04.log 判定 26/26，640 张原图。该轮旧包第 25 场另有三帧旁观下沉，之后才修复。未对新修复重跑双端，不开 05。

- 《魔术设定.md》原文只读。每属性每段 20 次，两个松键区间同时开放，各含起点计 5 tick。圣级完整 CD 60 tick。土枪、雷光保持特例。双端已在键盘和重绑鼠标回调验证 9/10 与 44/45 tick，未用外设或实测公网。旧实机不要冒充新提交的验证。不要操作个人存档或测试外进程。
