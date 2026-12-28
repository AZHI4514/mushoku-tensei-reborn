# HANDOFF · 三门魔术监督交接 · 2026-12-28

## 当前状态

- 主树 D:/Develop/mushoku-tensei-reborn。共同功能基线 main@5178ea4。用户指定主代理只调度、记账、审查、合并与验收。子代理各最多 90 轮，接续先查代理状态和实际 git worktree list，勿重建或覆盖原工作树。
- blizzard · D:/Develop/mushoku-task-blizzard · feature/blizzard-storm · 吹雪，水上级 50 次，30/240/20，12 格全向冰砾，同一目标上限 16。
- burning · D:/Develop/mushoku-task-burning · feature/burning-place · 燃烧领域，火初级直接读书，10/100/0，3 格随身环火 10 秒。
- mist · D:/Develop/mushoku-task-mist · feature/deep-mist · 浓雾，水中级混合术 20 次，20/160/10，原地半径 16 格，20 秒。依次为耗魔、咏唱 tick、硬直 tick。门槛和范围均按已确认的试玩方案。
- 浓雾 c696917 → c863f84，绘制补丁 8972543 → f2e6285。吹雪 ea73794 → eeb4e88。燃烧领域 f9f5ba9 → 562378f。三分支单测各 96/96，独立服依次 70/70、71/71、71/71。水系门槛 20/50/100/200 均保留。三名接续代理在原工作树只读核验，吹雪、燃烧领域、浓雾本次各限 17、18、12 轮。

## 已改文件

- 主树三账、README、三门魔术的实现、规格、测试与资源文件。接续只读复核已结束，吹雪约 12 轮（累计约 53）、燃烧领域约 15 轮（累计约 63）、浓雾 10 轮。均核过用户动图、设定、专用文件及 dual-03 保存证据，未提出正式代码改动。
- 集成点 main@562378f，主树 test build 102/102、独立服 78/78、源码及 JAR 契约、audit.py 均已通过。证据根目录 runs/capture/three-spells-20261228。dual-03 两端退出后已用测试角色正常 stop 存盘。

## 待办

- dual-04 已启动，回环 25590，先建平台再定位，检查 runs/capture/three-spells-dual-04/driver-run.log。不要重复启动。此场比 stable.py 模板多出补魔后雾中施吹雪和旁观者最后发 stop。随后从主树执行 python -X utf8 runs/capture/three-spells-20261228/probe.py dual-04，核对截图、日志、生命与火焰时长、audit.py 和正式包。需要修复则交对应工作树。

## 踩过的坑

- 只在本地、隔离平地与回环地址实测，不碰个人档、既有其他工作树或两份 stash。旧三项美术与本轮无关。
- 水中、上级都改同一水系门槛和旧测试，必须同时保留 20/50/100/200；公共文件不得整份取一侧。重跑双端用 runs/capture/three-spells-20261228/combined.py 加新名字，如 dual-04，避免复用已学角色。
