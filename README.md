# Mushoku Tensei Reborn · 施法动作重制

Minecraft 1.21.1 / NeoForge 21.1.267 / Java 21。构建时使用仓库里的 Gradle Wrapper，游戏端需要 GeckoLib 4.7.7。

## 试玩

1. 用原版书和对应染料合成属性魔术教科书，右键打开书页学习本属性法术。水、火、风、土、治愈、解毒分别使用淡蓝、红、白、棕、粉、绿染料。测试世界里也可以使用 `/mushoku spell learn @s <法术ID>`，也可以直接学习 `water_waterball`、`water_cumulonimbus` 和 `water_lightning` 进行测试。
2. 默认按 `V` 换术，按住 `R` 施法。起手时左臂引导、右肩回收；水弹收束后前送，豪雷积雨云和雷光则抬臂引雷。提前松键撤势，不消耗魔力。水弹、豪雷和土砦完成后收势，再按一次才会重新施法。雷光完成咏唱后保持待释放，松开 `R` 才开始冷却。土枪可持续按住抬升。
3. 用 `F5` 检查正背面动作，尝试疾跑、起跳、落地、潜行和交换主副手。第一人称的符文沿掌边升起；第三人称和旁观者看到的是在世界里绕身上浮的符文。咒文随施法进度展开，结束后淡出。
4. 豪雷积雨云在按下 `R` 时锁定准星所指的地表，最远 128 格。起手时水汽与云层同时出现，从地面一直延伸到云底。在 20 秒咏唱中，两者以锁定点为中心一起扩大，转身不会改变云心，提前松手则一起消散。施法成功后，偶尔有几片草叶随风翻动。约 4 秒后开始垂直降雨，28 秒时只落一道雷。落点水平半径 6 格内造成 80 点水属性伤害，施法者免受自己的雷击。原版闪电仍可点火。
5. 站在开阔地稍向下看，能看到草叶贴地掠过。升高或拉远后草叶淡出，可以俯看水汽的流向。越过距云心 256 格的边界后回头，风暴留在原地并随距离淡出，返回云下时延续原来的进度。游戏的粒子设置会调低草叶密度，不改变风暴范围。

## 属性教科书

六本教科书共享同一套书页和服务端属性校验。当前有法术的书会按等级和 ID 排列章节，尚无正式法术的书会显示空目录，后续新增法术无需新增物品代码。

| 属性 | 物品 ID | 合成染料 |
| --- | --- | --- |
| 水 | `spell_book_water` | `light_blue_dye` |
| 火 | `spell_book_fire` | `red_dye` |
| 风 | `spell_book_wind` | `white_dye` |
| 土 | `spell_book_earth` | `brown_dye` |
| 治愈 | `spell_book_healing` | `pink_dye` |
| 解毒 | `spell_book_detoxification` | `green_dye` |

`K` 面板和书页共用各法术的像素插图，未配图的法术显示属性徽记。

## 吹雪 · Blizzard Storm

水属性上级法术。在水系成功施法合计 **50 次**后读水书学习，或在测试世界输入 `/mushoku spell learn @s water_blizzard_storm`，用 `V` 选中「吹雪」。在 `K` → 水 → 上级可查看插图、范围和数值。

按住 `R` 咏唱 **12 秒**，掌心和身周会逐渐凝出尖晶。提前松手不扣魔。完成时消耗 **30 点**，以自身当时的位置向四面八方喷出冰砾，硬直 **1 秒**。冰砾最远飞出 **12 格**，每个目标至多承受一次 **16 点水属性基础伤害**。施法者免受自身冰砾伤害，墙体与升起的土砦可以遮挡。碎冰、雪尘只作表现，不改变方块。

## 雷光 · Lightning

雷光是水属性王级法术，耗魔 **100 点**，完整咏唱 **30 秒**，冷却 **5 秒**。咏唱时会在锁定地表上形成积雨云、地面至云底的旋涡和逐渐收束的云核，并伴随电火花。完成咏唱后继续按住 `R` 会保持待释放状态，松键才进入冷却。

雷光在收束结束时只召来一道原版闪电，并在锁定点进行一次 **120 点水属性范围伤害**。终击爆炸只显示粒子和冲击效果，不破坏地形，也不会重复伤害目标。施法者免受自己的闪电与法术伤害。

## 浓雾 · Deep Mist

浓雾把水瀑、地热和冰结领域合为一次咏唱，在水系中级收录。水系成功施法 **20 次**后，翻开水属性教科书学习。也可用 `/mushoku spell learn @s water_deep_mist` 试玩。

选中浓雾后按住 `R` **8 秒**，看水流落地、蒸汽升起并凝成白雾。提前松开可取消。成功时消耗 **20 点魔力**，硬直 **0.5 秒**。雾从施放位置扩至 **16 格半径**，持续 **20 秒**，包括散场。走出雾区后转身看，雾仍留在原地。再次成功施展时会替换自己在本维度的旧雾。

雾遮挡包括施法者在内的所有玩家的视野，适合掩护撤离。生物的索敌、方块和天气保持原状。

## 土枪 · Earth Lance

在允许命令的测试世界输入 `/mushoku spell learn @s earth_lance`，按 `V` 选中「土枪」。`K` → 土 → 中级可查当前数值和土枪缩略图。手持土属性教科书也可以从书页学习土枪和土砦。

站在有建造权限的平地上，头顶留足空间。按住 `R` 咏唱 **8 秒**，完成时锁定脚下的 2×2 地面。每消耗 **10 点魔力**，土柱用 1 秒再升高 2 格，托起玩家、生物和掉落物。连续按住时从同一柱脚顶升，段与段之间无需重新咏唱。已露出的部分能阻挡移动和射线，每段落成八块永久、可挖的原版泥土。

- 读完前松键不会扣魔。起柱后松键立即开始 **0.5 秒冷却**，已付费的这一段仍会升完。
- 余额不足 10 点就停止追加。持续按住时补魔也不会重启，松开再施法即可。一次完整施法只计一次土系练习。
- 上方受阻、支撑被挖掉或放置被拒时停止，未落成的那一段退还魔力。之前已落成的土块保留。

## 土砦 · Earth Fortress

土砦在 `K` 面板的「土 → 上级」。本版先用文字说明操作，尚无土系教科书。在允许命令的测试世界输入 `/mushoku spell learn @s earth_fortress`，用 `V` 选到「土砦」。左 `Alt` 可在咏唱前切换模式，当前模式显示在魔力槽上方，按键可重绑。

| 模式 | 施法效果 |
| --- | --- |
| 土墙 | 按朝向取最近的东南西北方向，在正前方 4 格升起宽 11 格、最高 5 格的双层土墙，两翼向内折回。 |
| 堡垒 | 以起手时脚下为中心，升起直径 11 格的中空环壁，顶部从四周向内合拢。堡内封闭，可直接挖出口。 |

在有建造权限且结构空间足够的地方按住 `R` 12 秒。起手时锁定位置和模式。**前 4 秒逐段升起**，露出的部分就能挡住玩家、生物、水弹和箭，尚未合拢的空隙仍可穿过。落在抬升中的墙顶会随土石上升。升到全高后仍能阻挡来袭，按满 12 秒才落成永久方块，耗魔 30 点，硬直 1 秒。两种模式共用土系练习记录。

提前松开 `R`，碰撞立即解除，土石随即回落，不扣魔力、不计练习。即使已经升到全高，仍须维持咏唱到结束。

**成功后永久保留**夯泥、砂土与滴水石块。土尘会散去，建筑可按原版规则挖取和改造。落点下方只要有一处非空气方块就能跨过不平地面，只有整座结构下方全为空气时才因缺少支撑拒绝。结构空间仍需足够净空，可覆盖短草与蕨。遇到已有建筑、生物占位、未加载区块或保护拒绝时整次失败，不扣魔力。建议首次在独立测试世界试玩。

## 开发与验证

Windows 下运行 `./gradlew.bat runClient` 试玩；它使用当前工作区的 `build/classes` 和 `build/resources`，需要先关闭旧客户端再重新启动。外部启动器要使用最近一次 `./gradlew.bat build` 生成的 `build/libs/mushoku_tensei_reborn-0.1.0.jar`，不要继续引用旧 `mods` 目录里的副本。`./gradlew.bat build` 编译、运行单元测试并写入 `build/libs/`；另用 `./gradlew.bat runGameTestServer` 运行服务端场景，用 `python tests/contracts.py` 核对资源。

| 改动对象 | 入口 |
| --- | --- |
| 施法开始、打断、成功与扣魔 | `magic/runtime/PlayerChants.java` |
| 土枪持续、松手与落定 | `magic/core/earth/LancePlan.java`、`magic/runtime/PlayerChants.java`、`EarthLance.java`、`EarthPlacement.java` |
| 土砦和土枪结构、碰撞与沙尘 | `magic/core/earth/`、`magic/runtime/EarthRise.java`、`magic/runtime/EarthCollision.java`、`magic/runtime/EarthFortress.java`、`client/vfx/ClientFortress.java`、`client/vfx/EarthDust.java` |
| 固定落点、云雨时序与末雷 | `magic/runtime/CumulonimbusEntity.java`、`magic/core/storm/StormPlan.java`、`client/vfx/ClientStorm.java` |
| 客户端同步、手势与发射位置 | `client/ClientChant.java`、`magic/core/CastingPose.java`、`magic/core/CastGeometry.java` |
| 人物与第一人称手臂 | `client/CastingArms.java`、`client/FirstPersonCastingArms.java` |
| 浮文与符文轨迹 | `client/ChantOverlay.java`、`magic/core/ChantText.java`、`assets/mushoku_tensei_reborn/chant/` |

Java 路径相对于 `src/main/java/com/azhi/mushoku/`，资源路径相对于 `src/main/resources/`。`docs/specs/`、`docs/plans/` 和 `docs/setting-bible/` 保留历史记录与设定资料。
