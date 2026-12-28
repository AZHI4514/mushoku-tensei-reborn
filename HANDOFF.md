# HANDOFF · 三门魔术监督交接 · 2026-12-28

## 当前状态

- 主树 D:/Develop/mushoku-tensei-reborn。基线 5178ea4。主代理仅调度、审查、记账、合并与集成验收。三个子代理各自硬限 90 轮，先核对当前代理与 git worktree list，已有任务勿重复派发。
- blizzard · D:/Develop/mushoku-task-blizzard · feature/blizzard-storm · 水上级吹雪，已派发。
- burning · D:/Develop/mushoku-task-burning · feature/burning-place · 火初级燃烧领域，已派发。
- mist · D:/Develop/mushoku-task-mist · feature/deep-mist · 混合术浓雾，已派发。

- 三分支已回报五段动图分析（路径见 NOTES），正在按首组选项制作试玩版，数值待反馈。各分支均已访问 orbital-laser@bd5351c，注意其 java/ 许可另列。

- 已收到用户回复。固定参数（魔力/咏唱 tick/硬直 tick）为吹雪 30/240/20、燃烧领域 10/100/0、浓雾 20/160/10。其他采用首组试玩，见 RULES.md。

## 已改文件

- 主树只改三账。三分支各自负责同名规格、计划、实现、测试与素材对照。逐项进度见 NOTES.md 首节。

## 待办

- 确认试玩参数与两门水术门槛，收五段动画解码与画面审查证据、分支测试和提交。
- 分支分别合回 main，逐路径核对公共文件语义，重点检查教科书和学习、施法与状态清理、网络和渲染、双语与图鉴、正式包。
- 合并后从 main 重建三组运行参数，Wrapper test、build、源码与 JAR 契约、独立 runGameTestServer、隔离客户端与旁观端实机验收，追踪至结束。

## 踩过的坑

- 上轮三项美术与当前三术无关。接手时本机未检出此前正在做新术的子代理或工作树，三术均从 5178ea4 实际建树。
- 两项水术可能同时改水系门槛、书页顺序和契约断言。不得用整份 ours/theirs 覆盖。旧实机驱动在 runs/capture/art-review-20261227-final，复用时换隔离目录与端口，保留个人档。
