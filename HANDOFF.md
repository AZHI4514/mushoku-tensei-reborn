# HANDOFF · feature/k-panel-ui-and-textbooks · 2026-12-27

## 当前任务续接｜feature/lightning · 2026-12-27

### 当前状态
- 当前工作树为 `feature/lightning`，雷光未提交改动已接续完成。水属性王级 `water_lightning` 已注册为独立法术，完整咏唱 600 tick，耗魔 100，冷却 100 tick，并在完成后保持待释放状态，松开 `R` 才进入冷却。
- 雷光复用积雨云同步、锁定落点、原版闪电和客户端风暴渲染，使用紧凑云体，增加地面至云底的旋涡、球状云核收束、电火花和终击粒子。终击只造成一次 120 点水属性范围伤害，客户端爆炸表现不改地形或重复伤害实体。

### 已改文件
- `Spell`、`SpellEffects`、`SpellData` 资源契约、阈值、双语咏文、语言文件和 `MagicPanel` 已接入雷光。
- `StormParams`、`CumulonimbusEntity`、`StormView`、`PlayerChants`、`ClientChant` 和 `ClientStorm` 已加入雷光分支与客户端协议字段。
- `CumulonimbusGameTests` 和 `StormPlanTest` 覆盖紧凑风暴参数、终击、施法者保护、600 tick 完成、松键冷却和再次施法。

### 待办
- 本轮代码和服务端验收已完成。尚未做 RTX 5060 双端雷光实机录像、个人存档迁移、外部光影、其他显卡和高延迟联机验收。
- 当前工作区另有 K 面板/属性教科书相关未跟踪文档，属于既有范围，雷光续接未修改其内容。

### 踩过的坑
- `Level.ExplosionInteraction.NONE` 只禁止方块交互，仍会伤害和击退实体。雷光终击不能直接调用 `Level.explode`，应由客户端确认的 `StormStrikes` 播放爆炸粒子和音效。
- 雷光完成后客户端释放 `R` 仍发送 `Interrupt`，服务端必须将其解释为结束待释放状态并启动冷却，不能把已发动的云标为中断。

## 当前状态

- 当前任务分支是 `feature/k-panel-ui-and-textbooks`，独立 worktree 在 `D:/Develop/mushoku-tensei-reborn/runs/kpanel`。主工作树仍可能被其他进程切换，后续操作应在 `runs/kpanel` 进行。
- K 面板和书页共用 `PaperScreen.spellArt`，水弹、豪雷积雨云、土枪、土砦分别映射到 `water_cube`、`cumulonimbus`、`earth_lance`、`earth_fortress`。
- `ModItems` 已注册六本属性书。新增五本是火、风、土、治愈、解毒，沿用 `SpellBook` 的属性校验和创造栏自动展示。
- 新增配方使用原版书与单一染料标签。新增书封和土系法术缩略图均由本项目脚本绘制，未复制外部素材。

## 已改文件

- UI：`PaperScreen.java`、`MagicPanel.java`、`PrimerScreen.java`
- 物品：`ModItems.java`、五个 item model、五个 recipe、五个染料 tag、五张书封贴图
- 法术图：`textures/gui/magic/earth_lance.png`、`earth_fortress.png`
- 回归：`PlayerSpellGameTests.java`、`tests/contracts.py`
- 文档：`README.md`、本切片规格与计划、`NOTES.md`、`RULES.md`

## 验证

- `./gradlew.bat test` 通过
- `./gradlew.bat build` 通过
- `python tests/contracts.py --jar build/libs/mushoku_tensei_reborn-0.1.0.jar` 通过
- `./gradlew.bat runGameTestServer` 通过，63/63

## 待办与限制

- 未做真实客户端 K 面板取帧和不同 GUI 缩放的人工视觉验收。资源尺寸、透明边界、模型引用和 JAR 字节契约已自动核对。
- 主工作树已有土系和豪雷未提交改动，并保存在原分支 stash。不要在 `D:/Develop/mushoku-tensei-reborn` 直接切换或清理文件，使用本 worktree。
