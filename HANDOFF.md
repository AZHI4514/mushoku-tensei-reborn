# HANDOFF · 三门魔术监督交接 · 2026-12-28

## 当前状态

- 主树 D:/Develop/mushoku-tensei-reborn。共同功能基线 main@5178ea4。用户指定主代理只调度、记账、审查、合并与验收。子代理各最多 90 轮，接续先查代理状态和实际 git worktree list，勿重建或覆盖原工作树。
- blizzard · D:/Develop/mushoku-task-blizzard · feature/blizzard-storm · 吹雪，水上级 50 次，30/240/20，12 格全向冰砾，同一目标上限 16。
- burning · D:/Develop/mushoku-task-burning · feature/burning-place · 燃烧领域，火初级直接读书，10/100/0，3 格随身环火 10 秒。
- mist · D:/Develop/mushoku-task-mist · feature/deep-mist · 浓雾，水中级混合术 20 次，20/160/10，原地半径 16 格，20 秒。依次为耗魔、咏唱 tick、硬直 tick。门槛和范围均按已确认的试玩方案。
- 上会话中断，接续核对 main@09bc0ae。浓雾 c696917 → c863f84，分支 96/96、70/70，正在只读复核。吹雪初验 96/96、70/70，待边界终验和提交。燃烧领域在 babb7f4 上有实现和测试待验收提交。三名接续代理均用原树，上轮估算与本次限额见 NOTES 首节。

## 已改文件

- 主树三账及浓雾 26 个实现、规格、测试与资源文件。进展见 NOTES 首节。
- 本地取证根目录 runs/capture/three-spells-20261228。combined.py 已生成隔离场景 three-spells-dual-03，尚未跑实机。完成后从主树运行该取证目录下的 probe.py dual-03 和 audit.py。

## 待办

- 收齐分支提交，按法术逐次合并并记录结果。重点审查水书章节顺序、水系门槛、双语、图鉴、手势、效果注册、网络、渲染、许可证、旧契约与所有回归。
- 合并后在 main 重新生成 client、server、gameTestServer 运行参数，Wrapper test build、源码与成品契约、独立 runGameTestServer。使用主树下 runs/capture/three-spells-dual-03/dual.py 做双端实测，读截图和日志并验证退出。最后复查标准输出并对账正式包。

## 踩过的坑

- 只在本地、隔离平地与回环地址实测，不碰个人档、既有其他工作树或两份 stash。旧三项美术与本轮无关。
- 水中、上级都改同一水系门槛和旧测试，必须同时保留 20/50/100/200；公共文件不得整份取一侧。重跑双端用 runs/capture/three-spells-20261228/combined.py 加新名字，如 dual-04，避免复用已学角色。
