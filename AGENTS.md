# AGENTS · AI 开工入口

**新会话第一句话：先读 NOTES.md、RULES.md、HANDOFF.md，再核对工作区，接着做第一项待办。**

## 每次开工

1. 读 [NOTES.md](NOTES.md)：已完成什么、卡在哪里、下一步是什么。先看「当前」，不要把远期方向当任务。
2. 读 [RULES.md](RULES.md)：已拍板的规矩、工程边界、注册清单、法术表与本分支改判。已经定过的事不重复问。
3. 读 [HANDOFF.md](HANDOFF.md)：最近一次交接的状态、改动、待办和坑。用户有新任务时以新任务为准。
4. 运行 `git status --short --branch`，按需看 `git diff`、`git diff --cached` 和未跟踪文件。分清既有改动与本次范围，不覆盖用户工作。

## 开工后怎么记

| 触发 | 当场动作 |
| --- | --- |
| 做完一个小功能点 | 更新 `NOTES.md`，一行一条，写结果；同步卡点与下一步。 |
| 用户纠正、拍板或改判 | 立即更新 `RULES.md`，注明范围、依据和被替代的旧决定；不要等收尾。 |
| 验证结束 | 在 `NOTES.md` 区分已实现、已验证、失败和未验，不拿旧结果报新进度。 |
| 变迟钝、重复提问或混淆新旧决定 | 停下，更新两账，按四栏重写 `HANDOFF.md`，再开新会话；不能代开时提供首句和交接入口。 |

## 按需查阅

| 要找什么 | 去哪里 |
| --- | --- |
| 试玩、学习法术、按键与开发入口 | [README.md](README.md) |
| 方向、优先级、协作方式、技术栈、魔术设计与验收规矩 | [RULES.md](RULES.md)；功能边界、待裁决和模块路线看 [NOTES.md](NOTES.md) |
| 当前任务的验收条件和执行顺序 | [规格目录](docs/specs/) 与 [计划目录](docs/plans/) 中与任务同名的文件；按任务选，不按日期盲选。交付后的单次历史文档不改、不整批读入。 |
| 最近一次豪雷重做 | [单末雷规格](docs/specs/2026-12-26-slice-2e-cumulonimbus-redesign.md)；与旧版冲突看 `RULES.md` 的「本分支改判」。 |
| 原作资料 | [设定存档](docs/setting-bible/)：魔术、其他、装备、剑术、种族、魔物、地图；只读，非需求。 |
| `main` 旧长期文档原文 | 本地 `git show 756ef58:路径`；路径见 `RULES.md`「来源与裁决」。无需切换分支，本分支不依赖已删除的旧文件。 |
| 版本、注册与存档 | [构建](build.gradle)、[模组入口](src/main/java/com/azhi/mushoku/Mushoku.java)、[注册](src/main/java/com/azhi/mushoku/registry/)、`magic/runtime/PlayerMana.java` 和 `PlayerSpells.java` |
| 法术、施法和表现 | [纯逻辑](src/main/java/com/azhi/mushoku/magic/core/)、[游戏适配](src/main/java/com/azhi/mushoku/magic/runtime/)、[客户端](src/main/java/com/azhi/mushoku/client/)、[数据](src/main/resources/data/mushoku_tensei_reborn/)、[美术与语言](src/main/resources/assets/mushoku_tensei_reborn/) |
| 验证和取证 | [契约](tests/contracts.py)、[单测](src/test/)、[GameTest](src/gameTest/)、[开发驱动](dev/)；本机日志 `runs/<运行名>/logs/latest.log`。 |

## 常用命令

- Windows 用 `.\gradlew.bat`，其他系统用 `./gradlew`；以下是 Wrapper 的任务名，不用系统 Gradle。
- 日常 `test`；交付 `build` 和独立的 `runGameTestServer`，后者不包含在 `build` 中。正式包在 `build/libs/`。
- 契约 `python tests/contracts.py`；核对成品时加 `--jar build/libs/<实际文件名>.jar`。
- 试玩 `runClient`；专用服 `runServer`；数据生成 `runData`。已具备本机依赖时可加 `--offline`。

## 合并和交接前的回归检查

- 共用破界表时，先跑 `python tests/contracts.py`。区分射程与攻击资格，检查绝对零度在两类结界之间按最近阵心锁定、冰刃挡下不消耗命中、辅助术从障内射向阵外实墙。再跑 Wrapper 的 `test --tests "*ConfinementTest"` 和独立 `runGameTestServer`，核对 PhysicalShieldGameTests 的双向近战、落点、水蒸和同人切换天气与治愈。冰刃实机默认在当前工作树运行，用 `--project-cache-dir .gradle/iceBladeCheck -I dev/ice-blade/check.gradle runClient`，避免共用旧的 Windows 绝对路径。

- 水弹命中与盾牌场地由 `python tests/contracts.py` 按实际模板尺寸核对 256 种区块偏移。遇到随机 `Pig not hit` 等失败，先查目标是否进入实体索引、掌心出发的真实终点是否仍在运行区块。保留检查，只撤一个场地的模板选择验证快检能定位该场，不靠换随机位置重跑。
- 冰霜刃按当前生存空手采收连续破块，旧版单层断言已废止。先跑 `python tests/contracts.py`，再用独立服查玻璃板脱开后的铁栏杆停点、两端保护否决和三术同墙。沙暴的顶点与片元各查一次。实机分别运行 `.\gradlew.bat --offline --project-cache-dir .gradle/sandstormCheck -I dev/sandstorm/check.gradle runClient` 和 `.\gradlew.bat --offline --project-cache-dir .gradle/edgeCheck -I dev/edge/check.gradle runClient`。确认自动判图和任务都通过。两项需 Pillow，沙暴另需 NumPy。
- 多支优化共用表现时，用同一玩家、同一面墙对比两术结算。斜射测偏航与俯仰，厚墙、并排薄墙和隔空薄墙分别断言。截图按同一张图核对效果与 HUD。改真空波取帧时先用 `python -B dev/sonic-boom/test_verify.py` 检查远帧冒用、同刻选帧和无有效样本，再用 `python dev/sonic-boom/verify.py runs/sonicBoomCheck/<运行目录>` 复核对应实拍。两项都需 Pillow 和 NumPy。
- 冰砦先跑 `python tests/contracts.py`。独立服看 `IceFortressGameTests` 和 `creativeBooksMatchShippedCatalogInOrder`。实机用 `.\gradlew.bat --offline --project-cache-dir .gradle/iceFortressCheck -I dev/ice-fortress/check.gradle runClient`，自动用 Pillow 核对箭和水弹在中央、边缘和缺口的落点及两墙分开消失。按放置事务和生长包记时，最后一帧留出区块重绘时间。存档检查另外加 `-PsaveWalls`，正常退出后改用 `-PreopenWalls=<刚生成的 UUID>` 重开临时世界。
- 水蒸改动先用 `python tests/contracts.py` 检查介绍换行、双语原咒、定身接线及探针。独立服看同人切术、湿身优先、挖开不回填、两种命中和到期。禁 AI 村民用实际位移测恢复，NeoForge 的 FakePlayer 默认不能攻击玩家。用 `.\gradlew.bat --offline --project-cache-dir .gradle/splashCheck -I dev/splash/check.gradle runClient` 在临时世界检查保护与允许命中两组结果，自动核对同帧特效和 HUD。已有采样用 `python dev/splash/verify_frames.py runs/splashCheck/<运行目录>`，需 Pillow 和 NumPy。面板驱动加 `-PsplashPages` 可单查水蒸、冰击和冰霜刃。
- 水蒸重进先跑 `python -B dev/splash/test_return.py`。上述水蒸实机命令换用 `.gradle/splashReturn` 并加 `-PsplashReturn=<上次通过的运行目录 UUID>`，只打开测试存档副本。用原施法刻加 480 核对服务端，客户端可能在本地时钟追上前收到解除。换用 `.gradle/splashObserver` 并加 `-PsplashObserver` 检查遮挡、移动、退追踪再入与首轮 81 列拆包。旁观者不生成远处区块，等所有维度保存、判图和 Gradle 都成功才算通过。
- 多支同时新增法术时，先跑 `python tests/contracts.py`。核对同名动作、插画、短咒、攻击射程及各实机驱动的输出目录。真实客户端分开验证无悬停书架与逐格悬停，快速弹道按画面插值或同刻连续帧取证。独立服另查同人切术和交互场景。详见下方合并技能。
- 新增教材时用 `python dev/textbooks/verify_covers.py --sources .` 先查封面透明度和 2×2 像素组，仍须核对无悬停书架与逐格悬停。冰柱的临时生存世界用 `.\gradlew.bat --offline --project-cache-dir .gradle/ice-pillarCheck -I dev/ice-pillar/check.gradle runClient`，再加 `-PreopenIcePillar=<该次 UUID>` 重进同档，最后用 `python dev/ice-pillar/verify.py runs/icePillarCheck/<该次 UUID>` 检查脚底、箭、屋顶、HUD、替换块和 479/480/481 刻。需要 Pillow 和 NumPy。首层必须在玩家连接处理后的服务器整刻末取证，不用村民代替真实玩家。
- 合并后若发现开发客户端仍有旧资源，沿用出错时的项目缓存、初始化脚本和参数运行 `verifyRuntimeResources`。确认是生成目录后用同样参数运行 `cleanProcessResources verifyRuntimeResources`。改动资源复制或检查接线时，用 `python tests/runtime_resources.py` 在临时目录验证首次复制、复用缓存拦截残留和恢复。
- 修复问题后，先用针对原症状的检查验证。需要证明能拦回退时，保留检查，在隔离副本仅撤回相应修复，确认原断言失败，恢复原文件再验证通过。编译失败、缺依赖、无有效样本不能代替目标断言。将版本和结果写入 NOTES。
- 冰枪实拍用 `.\gradlew.bat --offline --project-cache-dir .gradle/iceLanceCheck -I dev/ice-lance/check.gradle runClient`，临时世界自动检查血量、落点和同帧 HUD。只改判图时以相同参数将 runClient 换为 `verifyIceLanceFrames -PiceLanceCapture=runs/iceLanceCheck/<运行目录>`，复用原图。楼板场俯角与瞄生物不同。悬停判图只给 `:earth_lance` 排除伤害色。
- 大雨与豪雷共用云雨。改动时用 `dev/squall/check.gradle` 的 `runClient` 在临时世界核对露天、屋檐、区外和错时重叠。按完整服务器刻末取证，发动年龄 0 至 719 有雨，第 720 刻只剩另一场雨。用 `python dev/squall/verify_squall.py runs/squallCheck/<运行目录>` 回放同批样本（Pillow、NumPy），不得把末雷包当截图或把退云计入降雨。 改本术双语介绍时，用下方 K 面板命令额外加 `-PsquallPages`，按三档与三种宽度检查 K 和书页，确保时长不拆行、末行不落单字。
- 龙卷只在主世界露天地面生效。改天候时查四档顺序、覆盖后恢复最初天气、干区降雨、暖区积雪、光照与层数。实机用 `.\gradlew.bat --offline --project-cache-dir .gradle/tornadoCheck -I dev/tornado/check.gradle runClient`，自动用 Pillow、NumPy 核对同帧 HUD 和降水。已有样本直接用 `python dev/tornado/verify_tornado.py runs/tornadoCheck/<运行目录>`。改教材时保留创造栏顺序测试按正式目录取书。
- 水盾按 `WaterShieldTest` 检查半球内外、背部开口和相切火弹，独立服 `WaterShieldGameTests` 查撞盾爆炸事件、熔地顺序、范围遮挡和非火术。实机用 `.\gradlew.bat --offline --project-cache-dir .gradle/waterShieldCheck -I dev/water-shield/check.gradle runClient`，用 Pillow、NumPy 自动核对同帧 HUD、侧面、接火、离开和回到追踪范围。只改判图时直接用 `python dev/water-shield/pixels.py runs/waterShieldCheck/<运行目录>`。新增无伤害术要同步悬停 Java 驱动与 `verify_tooltips.py`。
- 水瀑实机用 `.\gradlew.bat --offline --project-cache-dir .gradle/waterfallCheck -I dev/waterfall/check.gradle runClient`，首次 PASS 后在同命令加 `-PreopenWaterfall=<本次目录 UUID>` 读取原盘。另用首次命令加 `-PbankWaterfall` 单独查池岸末格、110 格高差下方的水柱与施法者接触，两个参数不可并用。后两项自动用 Pillow 和 NumPy 判图，失败时查找日志中的 ValueError。时钟取真实发动刻，不能从 LevelTick.Post 第一次观察到它的时间起算。
- K 面板布局、页签或共用控件有改动时，先跑 `python tests/contracts.py` 和 Wrapper 的 `test --tests "*PanelLayoutTest"`。有图形环境再用 `.\gradlew.bat --offline --project-cache-dir .gradle/panelCheck -I dev/panel/check.gradle runClient` 检查真实面板，不进入个人世界。仅凭源码入口、旧截图或服务端结果不能认定新版界面通过。

## 多分支合并后的运行修复 Skill

- 多分支集成交接前需要核验回归检查是否能发现原错误，或合并功能分支后客户端或服务端出现 `build/moddev/*RunVmArgs.txt` 缺失、`net.neoforged.devlaunch.Main.main()` 直启失败、`FMLModContainer` 类加载错误、旧工作树输出路径或 JDK 版本不对，调用 `$merge-branch-runtime-repair`。
- Skill 位置为 `D:\Skill\skills\merge-branch-runtime-repair\SKILL.md`。它先区分运行元数据问题和游戏逻辑问题，再从正确工作树运行 `prepare*Run`、Wrapper 和回归测试，不要为启动参数错误改动法术、碰撞或施法生命周期。
- 合并后要从合并后的 `main` 工作树重新生成运行元数据，并按本文件的 `test`、`build`、契约脚本和独立 `runGameTestServer` 规矩验收。
