# Mushoku Tensei Reborn · 施法动作重制

Minecraft 1.21.1 / NeoForge 21.1.267 / Java 21。构建时使用仓库里的 Gradle Wrapper，游戏端需要 GeckoLib 4.7.7。

## 试玩

1. 用书和淡蓝色染料合成水属性魔术教科书，右键学习水弹。测试世界里也可以使用 `/mushoku spell learn @s water_waterball`，再用 `/mushoku spell learn @s water_cumulonimbus` 学习雷术。
2. 默认按 `V` 换术，按住 `R` 施法。起手时左臂引导、右肩回收；水弹收束后前送，豪雷积雨云则抬臂引雷。提前松键撤势，不消耗魔力。施法完成后即使继续按住也会收势，下一次按键才会再次施法。
3. 用 `F5` 检查正背面动作，尝试疾跑、起跳、落地、潜行和交换主副手。第一人称的符文沿掌边升起；第三人称和旁观者看到的是在世界里绕身上浮的符文。咒文随施法进度展开，结束后淡出。
4. 豪雷积雨云在按下 `R` 时锁定准星所指的地表，最远 128 格。起手时水汽与云层同时出现，从地面一直延伸到云底。在 20 秒咏唱中，两者以锁定点为中心一起扩大，转身不会改变云心，提前松手则一起消散。施法成功后，偶尔有几片草叶随风翻动。约 4 秒后开始垂直降雨，28 秒时只落一道雷。落点水平半径 6 格内造成 80 点水属性伤害，施法者免受自己的雷击。原版闪电仍可点火。
5. 站在开阔地稍向下看，能看到草叶贴地掠过。升高或拉远后草叶淡出，可以俯看水汽的流向。越过距云心 256 格的边界后回头，风暴留在原地并随距离淡出，返回云下时延续原来的进度。游戏的粒子设置会调低草叶密度，不改变风暴范围。

## 开发与验证

Windows 下运行 `./gradlew.bat runClient` 试玩；它使用当前工作区的 `build/classes` 和 `build/resources`，需要先关闭旧客户端再重新启动。外部启动器要使用最近一次 `./gradlew.bat build` 生成的 `build/libs/mushoku_tensei_reborn-0.1.0.jar`，不要继续引用旧 `mods` 目录里的副本。`./gradlew.bat build` 编译、运行单元测试并写入 `build/libs/`；另用 `./gradlew.bat runGameTestServer` 运行服务端场景，用 `python tests/contracts.py` 核对资源。

| 改动对象 | 入口 |
| --- | --- |
| 施法开始、打断、成功与扣魔 | `magic/runtime/PlayerChants.java` |
| 固定落点、云雨时序与末雷 | `magic/runtime/CumulonimbusEntity.java`、`magic/core/storm/StormPlan.java`、`client/vfx/ClientStorm.java` |
| 客户端同步、手势与发射位置 | `client/ClientChant.java`、`magic/core/CastingPose.java`、`magic/core/CastGeometry.java` |
| 人物与第一人称手臂 | `client/CastingArms.java`、`client/FirstPersonCastingArms.java` |
| 浮文与符文轨迹 | `client/ChantOverlay.java`、`magic/core/ChantText.java`、`assets/mushoku_tensei_reborn/chant/` |

Java 路径相对于 `src/main/java/com/azhi/mushoku/`，资源路径相对于 `src/main/resources/`。`docs/specs/`、`docs/plans/` 和 `docs/setting-bible/` 保留历史记录与设定资料。
