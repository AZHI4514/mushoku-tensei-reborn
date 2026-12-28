# HANDOFF · 狱炎火弹 Exodus Flame · 2026-12-28

## 当前状态

- 独立工作树 `D:/Develop/mushoku-task-exodus-flame`，分支 `feature/exodus-flame`，基线本地 `main@1141c91`，产品、资源、测试和驱动为 `c4e2712`。用户限定只预检，未合入主树或大火球分支，未推送。
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 `C9479FB4C7CA468986F4E5497EA37374C80ACF8ED92F91956C9FFFD9F88D7AF3`。只安装本包即包含本术，无需 orbital-laser。此包基于 main，不含另树开发的中级大火球。NeoForge 21.1.267、GeckoLib 4.7.7、JDK 21。
- 先看 [世界实机视频](runs/capture/exodus/exodus-flame.mp4)、[四镜头预览](runs/capture/exodus/preview.jpg)、[火书](runs/capture/exodus/PrimerScreen.png)、[研习册](runs/capture/exodus/MagicPanel.png)。证据、视频及 JAR 仅在本机，日志相对路径均从 [取证目录](runs/capture/exodus/) 起算。
- 火系累计 50 次后读火书，K 加栏、V 选中、按住 R。管理员可用 `/mushoku spell learn @s mushoku_tensei_reborn:fire_exodus_flame`。本术永久熔穿，可蔓延的原版火可能破坏建筑，请在备份或新世界试玩。

## 已改文件

- [规格](docs/specs/2026-12-28-exodus-flame.md) 和 [计划](docs/plans/2026-12-28-exodus-flame.md)。法术、效果和实体共用 `fire_exodus_flame`，火书上级门槛 50，耗魔 50。按设定第 76、224、240 行接入名称、8 段中英文和三档时间 240/100/8 tick、冷却 20/20/40 tick。沿用属性练习和独立冷却。书页和 K 介绍固定完整档数据，快捷栏共用原创 96×96 插画。
- `ExodusFlame` 计算球体的连续接触和火海前沿。`ExodusFlameEntity` 按瞄准方向每 tick 1.25 格、2 tick 张至直径 5，最多 80 格，排除自身、盟友、免火、无效 PvP 等，每只有效目标一次 36 点基础火伤。无爆炸、无二次范围直伤。后续原版火伤另计。
- `ExodusTerrain` 按首次接触排序，`tags/block/exodus_meltable.json` 白名单、硬度 0–3、无方块实体和液体、权限和事件均通过才熔去，无主动掉落。不强载区块。无法熔掉的障碍或升起的土结构会挡停。终点 12 tick 铺至半径 10 格，向下最多找 10 格地面，遮挡、无支撑、权限否决或关闭 doFireTick 时不放火。40 tick 后撤掉表现实体，原版火留给世界规则管理。
- `ExodusFlameModel/Renderer` 使用水弹已有 GeckoLib 几何与骨骼动画、专属高温纹理、三层独立旋转。未建独立 Blockbench 工程。`ClientExodus`、`ExodusVolume`、`exodus_flame` 着色器处理掌心、热核、尾焰和实际火格起伏。适配 orbital-laser@bd5351c9 MIT 模块的温度、热斑和流星冷却，许可在包内。未导入参考动画和第三方美术。
- [单测](src/test/java/com/azhi/mushoku/magic/core/fire/)、[服务端场次](src/gameTest/java/com/azhi/mushoku/magic/runtime/ExodusFlameGameTests.java)、[契约](tests/contracts.py)、[实机驱动](dev/exodus/check.gradle) 和 [面板驱动](dev/panel/check.gradle) 已提交。

## 待办

- 本轮已完成。用户未授权整合。只读预检 `git merge-tree --write-tree --name-only main HEAD` 无冲突，输出树与 HEAD 相同。含文档交付版的本机预检见 `preflight.log` 与 `sibling.log`。
- 另行比较 `feature/ex-flame@374d324`。两支各自基于 1141c91，若今后同时整合，共有 7 个产品文件需要人工处理。保留 `Spell` 两术、`ModEntities` 两实体、`ChantResources` 两套咏文，`ClientChant` 两种前推动作及同一火系判定，`ChantOverlay` 两种镜头统一调用，火书 `spell_threshold/fire.json` 同时保留 intermediate 20 和 advanced 50，`orbital-laser.txt` 保留两处归属。不可互相覆盖。
- 同时整合时还要处理四处面板驱动、`ChantWindowGameTests`、`tests/contracts.py` 和三份冲突的顶层文档（HANDOFF、README、RULES）。NOTES 可自动组合，仍应核对两边的记录。这次合计 16 个冲突文件。预检不保证运行兼容。将来若获授权，核对两种法术同时上栏、分别学会、冷却独立、射弹和终点行为互不串用。实际冲突按届时 main 和两支版本重新确认。

## 踩过的坑与证据

- 复用已过项目，不重复无关验证。Wrapper `target.log`、`build-final.log` 与 5 份 XML 累计定向 JUnit 13/13，含 PanelLayoutTest 4 项。独立 runGameTestServer 的 `server1.log` 首轮 3/5，默认防火规则和场地顶障造成两项失败。修正测试环境并检验规则两态，`server2.log` 两项加升起土墙 3/3，`server3.log` 自动档和并存 1/1，合计 7 个不同场次。隔离筛选要带 SpellTestContent，切回主输出缺符号时只清 gameTest 编译输出。本轮已恢复全源集编译。
- `proof-api.log` 保留契约并撤回双坐标修正，单参 betweenClosed 触发目标断言。保存后恢复原字节并通过。`damage-proof.log` 只撤每目标一次的 UUID 检查，无敌时间清零后目标实际剩 0/0，预期 64/64。退出 1，原字节恢复后同一场次退出 0。
- `panel2.log` 覆盖双语书页和 K、三档、三宽度、9 个 HUD 图标、改键和冷却。旧探针会将按钮「移出栏」误算入正文，已按控件位置分开。中文缩短后 `text-proof.log` 撤修命中「海。」孤行，恢复仅重跑中文 18 组。最终 36 组见 `final-descriptions.tsv`。离屏文字追踪不能充当截图，`pages.log` 用真正切屏后的两个独立帧，`media-check.log` 含哈希和插画像素证据。
- `visual-red.log` 仅换回旧片元着色器，背视/侧视橙色 0/40 像素失败。名为 `visual-green.log` 的中间版仍失败，尾焰遮住背视白核。修正后 `visual-final.log` 同一检查完整通过，背视白热/橙色 3032/8425，横飞 7715/6447，中断 0/0。一次性平坦世界记录 675 帧、连续 250 个游戏刻、最大 241 格实火。横飞来自另一位模拟施法者，没有测独立双端公网、领地插件或第三方光影。
- `package.log` 为源码和正式 JAR 契约，`audit.log` 对比包内 209 类和 95 资源与最终世界客户端及面板客户端逐字节一致。独立服只在服务端不加载的片元着色器与成品版本有别。未重复无关全量测试，未进个人世界。
