# AGENTS.md — mushoku_tensei_reborn

> 项目入口。任何 agent 开工前必读本文，再按链接取所需文档。
> 本文只指路，不放设计内容。

## 一句话

以《无职转生》魔术观为骨架的 Minecraft NeoForge 内容 mod：把「魔术从玄学
变成可计算、可优化、可超越的技艺」这条成长曲线做成可玩的系统。

## 技术栈（钉死，不随切片变动）

| 项 | 值 |
|---|---|
| mod id | `mushoku_tensei_reborn` |
| Java 包 | `com.azhi.mushoku` |
| Minecraft | 1.21.1 |
| Loader | NeoForge 21.1（构建取当时最新 21.1.x，参考 21.1.267） |
| Java | 21（Temurin JDK，Gradle toolchain 可自动下载） |
| 构建 | Gradle wrapper（`./gradlew`，禁止裸 `gradle`） |
| Gradle 插件 | ModDevGradle |
| 3D 动画库 | GeckoLib 4.7.x（NeoForge 1.21.1），硬依赖 |

## 命令

```bash
./gradlew build          # 编译打包 → build/libs
./gradlew runClient      # 开发客户端
./gradlew runServer      # 无头服务端
./gradlew runData        # datagen（模型/方块状态/语言文件）
./gradlew test              # 单元测试，秒级，日常改完就跑
./gradlew runGameTestServer  # GameTest，分钟级，交付前跑
python tests/contracts.py  # 契约检查，交付前必须为 0
```

Windows 用 `./gradlew.bat`。
`test` 是日常反馈，`runGameTestServer` 不进常规 `build`。

## 目录地图

```
AGENTS.md                      ← 你在这里
docs/VISION.md                 宪法·愿景（写一次）
docs/PRINCIPLES.md             宪法·裁决原则 + 优先级声明
docs/HOW-TO-WORK.md            人类操作手册（AI 不必读，AZHI 自己看）
docs/ROADMAP.md                模块顺序 + 设定→模块映射
docs/modules/magic.md          魔术模块（第一模块，可执行设计）
docs/modules/<future>.md       后续模块：做之前才建
docs/specs/YYYY-MM-DD-*.md     切片 spec（交付后留档不改）
docs/plans/YYYY-MM-DD-*.md     切片实施计划
docs/setting-bible/*.md        设定集原文（**不进必读链**，见下）
tests/contracts.py             契约脚本（资源完整性对账）
src/main/java/com/azhi/mushoku/
  Mushoku.java                 @Mod 入口
  registry/                    每类一个 DeferredRegister（ModItems/ModBlocks/...）
  api/                         对外公开接口
  internal/                    不公开实现
  magic/                       魔术模块实现
  client/                      仅客户端
  config/                      配置
src/main/resources/
  assets/mushoku_tensei_reborn/  贴图/模型/blockstates/lang/sounds
  data/mushoku_tensei_reborn/    recipe/loot_table/tags/advancement
```

## 设定集不是需求（最重要的一条）

`docs/setting-bible/` 是原作资料存档，**不属于任何一层文档**。

- 不要把它当需求读。设定里提到 ≠ 本项目要做。
- 需要从设定推导玩法时，结论必须写进 `docs/modules/<模块>.md` 才算决定；
  只存在于设定集的玩法 = 未决定。
- 设定里的 `[citation:n]` 是原资料出处标记，与项目无关，不要引用。

## 裁决优先级

> **宪法（VISION + PRINCIPLES）> 模块文档 > 当前切片 spec > 临时指令。**

写进 PRINCIPLES 顶部，此处重申。冲突时按此顺序，不得自行协商。

## 已实现边界

> 权威清单：只有列在这里的才算真实存在。没列 = 不存在 = 不得引用。

**当前：切片 0 项目骨架、切片 0.5 测试架构、切片 1a 魔力可见、切片 1b 徒手咏唱、切片 1c 水弹弹体、切片 1d GeckoLib 3D 弹体、切片 1e 施法锚点、切片 1f 施法手臂动作、切片 1g 第一人称手臂修复、切片 1h 初级水弹画面及 VFX 验收、切片 1i 移动施法与第一人称双臂衔接、切片 1j 水弹掌心汇流与连续飞行、切片 2a 九系七级矩阵、熟练度与多法术骨架、切片 2b 属性教科书与个人魔术界面、切片 2c 圣级水术豪雷积雨云与魔力上限指令、切片 2d 豪雷积雨云体积云、早期成云及逐雷锁定、切片 2e 双语咏唱浮字与连续施法动作。** L1 契约、L2 JUnit 5 和独立 L3 GameTest 均已跑通。已配置 Java 21、Gradle Wrapper 和 ModDevGradle，水属性魔术教科书通过 ModItems 注册。

切片 1a 已交付纯 Java 魔力计算、玩家魔力附件及持有者同步、客户端快捷栏魔力条（2b 移至快捷栏右侧）和权限等级 2 的 `/mushoku mana get|set` 调试命令。魔力范围为 0–100，新玩家与死亡重生时为满，重登与下界传送门往返保留数值。首次同步前隐藏 HUD。

切片 1b 已交付默认 R 键徒手咏唱、服务端计时与本人及 48 格内旁观者的水花表现。咏唱 100 tick，咏唱期间不降低移动速度，完成扣 1 点；松键、死亡、离线和跨维度按中断清理。

切片 1c 已交付服务端水弹。咏唱完成后从右手前方发射，每 tick 扫描最多 0.9 格（1j 定稿），射程 24 格，硬寿命 40 tick。首次撞块或命中非施法者目标即消失，基础伤害 6，沿用原版盾牌格挡。

切片 1d 已将临时渲染替换为 GeckoLib 4.7.7 半透明水立方体，沿飞行轴播放 16 tick 循环轻摆。已通过专用服和双客户端验收。

切片 1e、1f 已交付准星选点与共用右掌锚点。左右主手玩家均用右臂平举、左手搭右腕，起手与收势各 5 tick。两手持物随手运动，咏唱水花和无遮挡发射的水弹从右掌中心出现。

切片 1g 已修复第一人称转头时施法双臂脱离视野的问题。双臂随镜头转动，开启视角摇晃后随步伐起伏。施法者看到新水花与水弹从当帧屏幕右掌出现，旁观者看到同一枚水弹从世界右掌发射。

切片 1h 已交付右掌凝水、离手拖尾、随入射方向展开的贴面水片、飞滴和短暂湿痕。水弹命中时实际改块数为零。同一客户端上的效果共享粒子预算。开发验收模式提供权限等级 2 的 `/mushoku vfx capture` 和 `/mushoku vfx report`。[四场景定帧与双客户端验收记录](docs/plans/2026-12-05-slice-1h-vfx.md)

切片 1i 已修复第一人称抬手和收势时露出肩端的问题。已验证步行、疾跑、起跳、落地和换向期间可持续咏唱，按住方向键时主动松 R 可边走边中断。[实机记录](docs/plans/2026-12-06-slice-1i-walking-and-first-person-arms.md)

切片 1j 已交付随当帧右掌向内汇聚的细流、咏唱最后 20 tick 成形的水弹和逐帧前进的弹头。离手后拖出最长 0.8 格的渐断短水线。无遮挡时第 27 tick 到达 24 格。[双客户端验收](docs/plans/2026-12-06-slice-1j-waterball-chant-and-flight.md)

切片 2a 已交付九系七级目录。正式包只有水系初级水弹，其余 62 格为空。新玩家用一本原版书和一个淡蓝色染料无序合成水属性魔术教科书，读书学习并取得本系称号，原书可以传阅。服务端按人、按术记录成功发动次数，在各系内独立累加。默认 V 循环已学术，R 咏唱时锁定选择。学习、选择与练习随死亡、重登及跨维度保留。已有切片 1 存档首次升级时补入水弹。已用测试专用风术验证换术和旁观效果。[实施与双端验收记录](docs/plans/2026-12-06-slice-2a-spell-matrix.md)

切片 2b 已交付《水属性魔术教科书》、魔术目录、熟练度页与快捷栏右侧的魔力 HUD。教科书按等级收录有效目录中的全部水术。持书右键翻阅，逐术点击「学习咏唱」后由服务端确认。创造物品栏「无职转生」集中展示正式物品。各模组面板与魔力读数使用无阴影文字。可重绑的 K 打开个人面板，世界中用 V 换术。同次登录记住页签，重登首次打开目录。个人面板展示本人的九系合计与称号。蓝槽与九格栏底边对齐。[四个实机画面与双玩家验收](docs/plans/2026-12-06-slice-2b-magic-ui.md#实机验收记录)

切片 2c 已交付圣级水术「豪雷积雨云」。水系成功发动 100 次后，可在同一本教科书的第 2 页学习，书页有积雨云插图和闪光提示，学会后称号升为圣级。耗魔 80，咏唱 20 秒，硬直 100 tick。咏唱最后 40 tick 掌心出现白紫电弧。咏唱完成时，在准星所指处上空召出半径 32 格、不存盘的积雨云，34 秒内按种子排程落下 61 道原版闪电：散雷、雷阵、向中心收束，静默后是终击和环形落雷。落点内每道合计 20 点伤害，施法者既不受法术伤害，也不被自己的闪电击中。原版的着火、点火和生物变化照常发生。模组自身写块为 0，地面只留会淡出的焦痕。同一施法者再放时旧云消散。三个维度都能施放。客户端以世界内几何体加自带 core shader 绘制云盘、墙云、雨幕、湿地、闪电通道和冲击环，云下天色与雾色压暗。本术召来的原版闪电不画方块光柱。新增权限等级 2 的 `/mushoku mana max <player> <1–9999>` 与 `/mushoku mana fill <player>`，上限随死亡保留，HUD 与回显读本人上限。另有权限等级 2 的 `/mushoku spell learn <玩家> <法术ID>`（本模组法术可只写路径，如 `water_cumulonimbus`）与 `/mushoku spell learn <玩家> all`，直接学会单门或全部有效法术，跳过门槛与教科书，练习从零计，首次学会自动选中。[双客户端验收与定帧](docs/plans/2026-12-07-slice-2c-cumulonimbus.md#实机验收记录)

切片 2d 扩展本术视觉与落雷逻辑。按 R 后服务器固定一次准星中心并开始聚云，转向和移动均不重选。云以体积密度场绘制，半径及索敌范围为 128 格，瞄准射程保持 64 格，云追踪 16 区块。提前松 R 时手部效果照旧收势，云由当前形状渐淡 120 tick，不落雨雷、不扣魔、不记练习。完成施法后沿用 2c 的 61 道雷时序，除不索敌的主雷外，其余 60 道逐雷选择露天目标。无候选时按种子位置回退。所有本术原版闪电及法术伤害排除施法者。若某原版闪电的生物受击框会覆盖施法者，落点移到最近安全且已加载的地表，中心终击只在冲突时偏移。构建、69 个 JUnit 与 33 个 GameTest 已通过。128 格双端已验证起手、取消、中心避让及全部 61 道落点同步，另验证重入追踪和同位置的普通原版雷。全机位连续录像和多云性能验收尚未完成。[2d 实施与未完验收项](docs/plans/2026-12-14-slice-2d-cumulonimbus.md)

切片 2e 已为水弹和豪雷积雨云加入浅金双语浮字，英文逐词展开，中文随重音出现。本人第一、第三人称及 48 格内可见施法者的旁观端均能看到。两术固定抬右手至脸侧，左臂低位，持物跟手，起落各 5 tick，水弹末段前送。取消和再起从当帧衔接。双端已验证遮挡、出入范围、换物、连续施法和原有落雷同步。120 FPS 限帧录制实测平均 92.79 FPS。[2e 实施与验收记录](docs/plans/2026-12-14-slice-2e-chant-subtitles-and-motion.md)

2e 后的[水系补充](docs/modules/magic.md#102-水系表现与命中补充)已通过实机与服务端测试。水弹在下界以外可熄灭直接命中的火或灵魂火，或将熔岩源凝为黑曜石，每次最多改一格。豪雷取消湿地暗片，保留云下压暗。K 面板去掉角纹并显示豪雷插画，咏文淡化，教科书和创造分类共用新水滴图标。

禁止把 ROADMAP / VISION / 模块文档里的计划描述成已实现，无论上下文多像。

## 禁止事项

1. **不继承其他 mod 的类**。跨 mod / 跨模块只走：共享 tag（`c:` 命名空间）、
   NeoForge 事件、`api/` 包显式发布的接口。
2. **Mixin 只用于不可避免的 vanilla 内部**，不作常规集成手段。
3. **能 JSON 不代码**：配方、掉落、tag、advancement 一律 `data/` 下 JSON。
   新建 Java 类前先问「JSON 表达不了吗」。
4. **注册即承诺**：`registry/` 的 id 一旦进构建产物不改名（存档、tag、
   其他 mod 都引用）。新 id 先在模块文档定名再写代码。
5. **不描述计划为已实现**。
6. **动某区域前先读对应文档**：
   - 动 `registry/` → 先读 `docs/modules/magic.md` 第 8 节注册表清单
   - 动数据文件 → 先读模块文档的数值表
   - 动 `api/` → 先读 PRINCIPLES 第 5 条
   - 想知道「设定里怎么说」→ 才去 `docs/setting-bible/`

## 切片顺序

```
切片0 项目骨架（Gradle/入口/空 registry/契约跑通）
切片1a 魔力（DataAttachment）
切片1b 徒手水弹（R 键咏唱、服务端判定）
切片1c 3D 动画弹体（GeckoLib）
切片2 等级与属性矩阵（多法术、熟练度）
切片3 咏唱缩短 → 省略咏唱（成长曲线）
切片4 混合魔术（水+土 泥沼）
后续 无咏唱 / 越级注入 / 魔法阵
```

垂直切片优先：先让一个闭环可玩，再扩内容量。不因「再加一个法术很容易」
横向铺开。

## 事实型规则登记处

> 格式：规则 | 来源事故 | 何时失效 |（无失效条件的不登记）
> `tests/` 能检查的写成检查，不进本节。

（暂无）

## 接手新会话三步

1. 读本文 + `docs/PRINCIPLES.md`
2. 按任务找模块文档 + `docs/specs/` 里最新的 spec/plan
3. 核对「已实现边界」，再动手。交接靠文件不靠对话记忆。

## 魔术代码分层与测试

- `src/main/java/com/azhi/mushoku/magic/core/` 存放纯 Java 状态判断与数值计算，零 Minecraft 或 NeoForge 依赖。只靠普通 Java 输入就能算出的逻辑归入 core。
- `src/main/java/com/azhi/mushoku/magic/runtime/` 存放 Minecraft 适配代码，读取游戏对象、调用 core 并将结果写回世界。
- 日常运行 `./gradlew test`。交付前另行运行 `./gradlew runGameTestServer` 和 `python tests/contracts.py`。GameTest 使用独立源集 `src/gameTest/`。

开发魔术画面前，先读 [魔术模块 §5、§8、§10](docs/modules/magic.md) 和 [切片 1h 水弹画面与 VFX 验收](docs/specs/2026-12-05-slice-1h-vfx.md)。按 1h 的分层、预算和实机取证约定工作。涉及受击面或地形时，在当前切片写明预期画面、实际方块变化和对应的验收镜头。已通过验收的效果才登记进「已实现边界」。
