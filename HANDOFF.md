# HANDOFF · 三门魔术监督交接 · 2026-12-28

## 当前状态

- 主树 D:/Develop/mushoku-tensei-reborn。共同功能基线 main@5178ea4。用户指定主代理只调度、记账、审查、合并与验收。子代理各最多 90 轮，接续先查代理状态和实际 git worktree list，勿重建或覆盖原工作树。
- blizzard · D:/Develop/mushoku-task-blizzard · feature/blizzard-storm · 吹雪，水上级 50 次，30/240/20，12 格全向冰砾，同一目标上限 16。
- burning · D:/Develop/mushoku-task-burning · feature/burning-place · 燃烧领域，火初级直接读书，10/100/0，3 格随身环火 10 秒。
- mist · D:/Develop/mushoku-task-mist · feature/deep-mist · 浓雾，水中级混合术 20 次，20/160/10，原地半径 16 格，20 秒。依次为耗魔、咏唱 tick、硬直 tick。门槛和范围均按已确认的试玩方案。
- 浓雾 c696917 → c863f84，绘制补丁 8972543 → f2e6285。吹雪 ea73794 → eeb4e88。燃烧领域 f9f5ba9 合并冲突已处理。三分支单测各 96/96，独立服依次 70/70、71/71、71/71。水系门槛 20/50/100/200 均保留，掌焰与火环分层绘制，待双端实测。

## 已改文件

- 主树三账、README、三门魔术的实现、规格、测试与资源文件。进展见 NOTES 首节。
- 集成点 main@562378f，主树 test build 102/102、独立服 78/78、源码及 JAR 契约、audit.py 均已通过。证据根目录 runs/capture/three-spells-20261228。隔离场景 three-spells-dual-03 已启动，核对 driver-run.log 和各端日志后再决定是否重跑。

## 待办

- 等待双端完成，从主树执行 python -X utf8 runs/capture/three-spells-20261228/probe.py dual-03，核对截屏、日志、受击数值和退出。复查标准输出、audit.py、工作树状态与正式包。若需代码修复交原代理在对应工作树执行。

## 踩过的坑

- 只在本地、隔离平地与回环地址实测，不碰个人档、既有其他工作树或两份 stash。旧三项美术与本轮无关。
- 水中、上级都改同一水系门槛和旧测试，必须同时保留 20/50/100/200；公共文件不得整份取一侧。重跑双端用 runs/capture/three-spells-20261228/combined.py 加新名字，如 dual-04，避免复用已学角色。
