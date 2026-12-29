# HANDOFF · Alt 法术模式｜2026-12-29

## 当前状态

`D:/Develop/mtr-alt-hud` · `feature/alt-hud`，基于本地 `main@b0fe557`。实现和检查提交 `10e88dc`，之后仅补交接。**已完成，未合并、未推送。** 先看 [四档实机对照](docs/player-media/alt-hud.png)、[玩家操作](README.md) 与 [逐项进度](NOTES.md)。

左 Alt 共用一个键位。火球弹在攻击与烟花之间切换，土砦在土墙与堡垒之间切换。金框标当前项，施法锁定时显示锁。换术记忆、换世界复位。烟花模式朝任意方向飞行，触及实体、方块或到达射程时只绽放一次，不伤人、不点火，水会熄灭。攻击档保留直击和正上方射空烟花。两档仍每发 3 魔力，成功计一次火系练习。

[正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 的 SHA-256 为 `0926cbe963f59f271608490f1f5d5e7ba6aaacdf11d66384bf1286a339300b2b`。联机两端都需更新，`start_chant` 已升到第 4 版。证据和构建物在本工作树的忽略目录。

## 已改文件

- [规格](docs/specs/2026-12-29-alt-hud.md) 与 [计划](docs/plans/2026-12-29-alt-hud.md)。客户端由 ClientChant 复用 `fortress_mode`，ModeSelection 按术保存选择，ManaHud 在魔力槽上方交给 ModeLayout 和 ModeHud 绘制 [原生像素图集](src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic/spell_modes.png)。MagicUi 和中英语言文件含两枚可改绑按键。
- SpellMode、ChantPackets、PlayerChants 和 FireballEntity 负责请求、校验、锁定与发射。旧的火球弹烟花广播、土砦结构、所选法术、存档和魔力结算沿用。服务器拒绝跨术请求并重新同步，飞行中切换不会改变上一发。
- ModeHudTest、EarthFortressGameTests、FireballBurstGameTests、tests/contracts.py 和 dev/mana、dev/panel 保留自动检查。定向模式 4 项和 PanelLayoutTest 4 项分次通过，覆盖 504 组布局。[构建](runs/capture/alt-hud/final-build.log) · [源码和成品契约](runs/capture/alt-hud/final-contracts.log) · [独立服 49/49](runs/capture/alt-hud/server.log) · [正式包和日志对账](runs/capture/alt-hud/audit.log)。
- [火球弹 K 与火书 36 组介绍](runs/panelCheck/d5182d76-c4eb-4ff5-abe8-9ff22743d4d3/descriptions.tsv) 覆盖中英、三宽度、三档、默认与改绑。[最终 HUD 20 个场景](runs/manaCheck/d4c083f0-069e-4dba-9e6f-9b2556e78b6b/result.txt) 由 `.\gradlew.bat --offline --project-cache-dir .gradle/manaCheck -I dev/mana/check.gradle runClient` 在独立平坦生存世界采集。图集中亮、暗两格与游戏截图逐像素匹配，键帽核对字形。确认按住 Alt 不连跳、V 轮换、斜射一次烟花、魔力 100→97、堡垒起手与取消、锁、改键、英文窄屏、持盾、F1 和旁观。

## 待办

无剩余实现项。按用户要求只做 [冲突预检](runs/capture/alt-hud/preflight.log)，不合并。当前 main 与同期的 `fix/chant-practice-count`、`fix/confinement-underwater` 分别与本支预检通过。两条历史分支 `feature/lightning-art-panel` 和 `fix/casting-progression-and-recasts` 与原 main 已分别有 3、15 个冲突文件，本支没有新增冲突路径。历史分支如再启用，仍须单独处理现有冲突，重看重叠的说明、语言和契约。

若 main 前进，先核对 HEAD 与工作区，再预检实际新提交。不重复已验且输入未变的项目。此次未重跑无关全套，未进个人世界，未测公网多人、第三方字体、模组按键冲突或光影。

## 踩过的坑

- 旧 dev/mana 用 20 次准备无咏唱，已直接引用 THRESHOLD。首启独立测试服生成 server.properties 前有一次缺文件提示，49 项均正常运行。Gradle 仍有弃用提示。
- 首轮实机虽通过图标与状态断言，原版 ALT 实宽 18，常规中文错误分行。新检查验证字形和标题位置。最终 [生存世界输出](runs/capture/alt-hud/hud-compact.log) 的 286 个类、139 个资源与正式包逐字节相同。K 与独立服运行时仅 ModeLayout.class 为键帽收窄前版本，与两者验证内容无关。
- 隔离副本 `runs/alt-proof` 保留检查，[四组撤修](runs/capture/alt-hud/proof.log) 分别覆盖长键帽侵入计时区、常规宽度多折一行、未把烟花模式交给弹体和旧练习门槛。[最后两组](runs/capture/alt-hud/keyproof.log) 覆盖真实 ALT 字宽与漏接绘制。六组均只撤一处，命中预期断言退出 1，恢复对应原字节后退出 0。烟花服撤修同时命中伤害、木墙和斜射三项，恢复 6/6。隔离副本的产品和检查最终与本支相同。

<details>
<summary>下方是原主线继承的历史记录，路径与结论属于各自工作树</summary>

# HANDOFF · 狱炎火弹遇石停止 · 2026-12-29

## 当前状态

`D:/Develop/mtr-exodus-flame-optimization` 的 `feature/exodus-flame-optimization` 基于本地 `main@ea8a9ae`。已完成，**未合并、未推送**。首版 `e376dff`，首轮交接 `c74bdb6`，最终玩法与检查 `9b8a9cc`。对本地主线的合并预览无冲突。

狱炎火弹可以熔穿普通土木，石材接触火弹前缘时即挡停。终点仍有一次威力 5 的爆炸，能破坏部分石块。沿途每目标一次 36 点火伤、射程 80 格、半径 10 格火海及穿过封锁结界的规则保留。

[本分支正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) 的 SHA-256 为 `e85f2a7b37501f659b52df92340a9ef5d5b9313ef905f40d183bfc8314db5d85`。日志和构建物只在本机。先看 [最终对账](runs/capture/exodus-flame-optimization/final-audit.log) 和 [当前进度](NOTES.md)。

## 已改文件

- `exodus_meltable.json` 删除 15 项、保留 42 项。`ExodusTerrain.meltable` 再用原版和 NeoForge 标签拦截石材。没有修改爆炸、结界或其他法术。玩家说明、两种语言的按键提示、[规则](RULES.md)、[规格](docs/specs/2026-12-29-exodus-flame-no-stone-melting.md) 与 [计划](docs/plans/2026-12-29-exodus-flame-no-stone-melting.md) 已同步。
- `tests/contracts.py` 检查标签、直接方块和运行时保护。`ExodusFlameGameTests` 检查 20 种材料、首个接触时刻、后方泥土、纯泥土对照和保护否决。`dev/exodus/java/ExodusCheck.java` 用真实施法的爆心验证停点。
- [构建](runs/capture/exodus-flame-optimization/branch-build.log) 与 169 项单测、[源码及成品契约](runs/capture/exodus-flame-optimization/branch-contract-jar.log) 通过。[独立测试服](runs/capture/exodus-flame-optimization/branch-server.log) 狱炎和组合两个测试类共 13/13，过滤配置在同目录的 `targeted.gradle`。未重跑无关 GameTest。
- [实机](runs/capture/exodus-flame-optimization/client-stone.log) 在独立平坦世界熔穿第 14 格土墙，石墙位于第 30 格，爆心 Z 偏移 27.5。673 帧，5 组像素检查通过。[逐帧样本](runs/exodusCheck/fc434f19-a998-4d70-b716-656690a2bde4/samples.txt) 与截图保留在本工作树。未进入个人世界。

## 待办

本次无剩余实现或验证任务，等待用户明确指示再合并。若主线或本分支有新提交，先核对提交和工作区，再预检差异。未变的证据直接沿用。

## 踩过的坑

- 爆炸后墙上缺块不能证明曾经熔穿。服务端在爆炸前调用 `carve`，实机另核对弹心距石墙正好 2.5 格。石头不再可熔，破坏事件的否决样例必须使用原本可熔的泥土。
- 隔离副本 `runs/proof` 仅启用两项相关测试。保留检查并换回 `ea8a9ae` 的运行类和标签，[普通石头穿透退出 1](runs/capture/exodus-flame-optimization/stone-original-red.log)，[恢复后 2/2](runs/capture/exodus-flame-optimization/stone-original-green.log)。在同一份 [扩展标签](runs/capture/exodus-flame-optimization/expanded-tag.json) 下，`e376dff` [圆石穿透退出 1](runs/capture/exodus-flame-optimization/expanded-red.log)，仅改运行类，[恢复后 2/2](runs/capture/exodus-flame-optimization/expanded-green.log)。未穷举第三方自定义分类。
- `runs/contract-proof` 单独撤掉圆石判断，或添加可选圆石条目，分别触发 [缺少运行时保护](runs/capture/exodus-flame-optimization/guard-withdrawn.log) 与 [白名单回退](runs/capture/exodus-flame-optimization/contract-stone-id-red.log)，恢复原字节均通过。两份隔离副本的产品文件已还原。
- 首版定向服未带测试风术注册，最终定向服已带上 `SpellTestContent`，与客户端均无 ERROR 或 FATAL。早期日志和下方历史数字不用于最终验收。

<details>
<summary>历史基线 · 七分支已于本轮前合入 main，以下产物和日志属于 D:/Develop/mushoku-tensei-reborn</summary>

### 基线状态

本地 `main` 已从 `dffa5e8` 快进到 `0eaaaac`，后续交接只改文档。七个指定提交全部是主线祖先。已处理 18 个不同文件的冲突，其中产品目录 7 个。七支共改动的 152 个路径均已保留，整合时另加两份 GameTest。[合并前记录](runs/capture/merge-seven-20261229/advance-check.log) · [主树核对](runs/capture/merge-seven-20261229/main-audit.log)

| 来源分支 | 用户指定提交 | 合并提交 | 合入结果 |
| --- | --- | --- | --- |
| `feature/flame-explosions` | `07e60cc` | `c0c9dd4` | 大火球和狱炎火弹分别以威力 2 和 5 破坏方块，不追加实体伤害或击退 |
| `feature/flame-slice` | `80d9cf0` | `722cbe9` | 火书直学火断，宽刃穿敌、遇墙即停 |
| `feature/fireball` | `dd165d5` | `8960109` | 火书直学火球弹，立体弹体、直击点燃、入水熄灭 |
| `feature/earth-pillar` | `2865397` | `de2c8f4` | 土落弹可查、命令授术，首次接触恰好 48 格也能锁定，遮挡优先 |
| `feature/earth-hedgehog` | `b842f3d` | `4836588` | 土针鼠可单独读书学习，石弹触发地刺，每发每目标至多一次伤害 |
| `feature/confinement-barrier` | `34fc3b7` | `3a72f76` | 王级直接读结界书，永久封锁、禁魔、同术解界及重启恢复 |
| `feature/chant-world-text` | `9164adc` | `81579d3` | 中英逐字出现，整组显完再起伏，移动后旧句留在原处 |

[正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `5772d1acc3cd33f63bf4e85ff338ea1cfbb4c032d58764a33d259ec4d6085336`。主树 270 个产品类和 134 份资源逐项匹配，含 15 门法术及对应咏文。与实机候选产物仅 21 份文本换行不同。

- 主树 JDK 21 [构建及三套运行预备](runs/capture/merge-seven-20261229/main-build.log)、169 项单测（含 4 项布局）、[源码与正式包契约](runs/capture/merge-seven-20261229/main-contracts.log)、[独立测试服 177/177](runs/capture/merge-seven-20261229/main-server.log) 全部通过。[正式包专服](runs/capture/merge-seven-20261229/release-server.log) 排除开发输出，在本机回环地址验证模组加载、指令和正常退出。
- 实机沿用 [同产品候选](runs/capture/merge-seven-20261229/candidate-audit.log) 的五尺寸面板、540 组双语介绍、15 门咏文载入、十格快捷栏及新术画面。另有 [咒文移动与中断](runs/capture/merge-seven-20261229/world.log)、[双爆炸对照](runs/capture/merge-seven-20261229/comparison.log)、[结界重启](runs/capture/merge-seven-20261229/barrier-reopen.log) 和本轮窄屏右页学习取证。

### 已改文件

- 玩法与注册在 `src/main`。整合修复 `c7dda38` 让 EarthPillarEntity 的瞄准射线包含远端，保留最近遮挡和原结算。说明、学习方式与实机图见 [README](README.md)，最新玩法裁决看 [RULES](RULES.md)。
- `tests/contracts.py`、`src/gameTest`、`dev/panel` 和 `dev/hedgehog` 保留分支检查，补齐施法分发、跨书学习、满栏换术、弹体与界壁、读书后的真实回包。窄屏实机场次使用 `.\gradlew.bat --offline --project-cache-dir .gradle/hedgehogCheck -I dev/hedgehog/check.gradle -PnarrowStudy runClient`。
- 本机 `D:/Skill/skills/merge-branch-runtime-repair` 的入口、清单和 UI 已更新，保留原有编辑，未提交外部技能库。[技能验证](runs/capture/merge-seven-20261229/skill-final.log) · [逐项进度](NOTES.md)

### 待办

本轮无剩余待合并项。未推送，远端最后核对为 `dffa5e8`。保留七条来源分支、`D:/Develop/mtr-integration-7` 和 `D:/Develop/mtr-integration-7-proof`。构建与取证目录由 Git 忽略。未进入个人存档，未测公网多人、第三方光影和领地模组。Wrapper 9.2.1 报弃用提示，未升级 Gradle。

### 踩过的坑

- 土落弹测试里，整数 48 与单精度眼高相加会把样本舍入到射程以内。改用双精度并断言真实距离。撤掉修复能同时抓到生物和方块端点漏判，恢复后 11/11，48.001 格仍拒绝。[端点证据](runs/capture/merge-seven-20261229/pillar-proof.log)
- 土落弹加入后土针鼠移到第 4 章。按同步 ID 定位，宽屏翻 3 次，窄屏翻 7 次到学习键。恢复旧算法分别命中 [学错章](runs/capture/merge-seven-20261229/book-proof.log) 和 [右页按钮缺失](runs/capture/merge-seven-20261229/narrow-proof.log)。只看介绍页会漏掉后者。
- [六组快速契约回退](runs/capture/merge-seven-20261229/fast-final.log) 覆盖漏注册、错接效果、误开整阶、直学与固定页数。接手时先读 [恢复证据](runs/capture/merge-seven-20261229/resume.log)，以最新窄屏检查补充原翻页检查。
- 按用户裁决，狱炎火弹穿过两侧界壁，阵内目标只受一次 36 点伤害。大火球在近壁爆炸。两次后仍禁魔。模拟狱炎被挡、撤掉土针鼠直学均触发对应断言，[恢复后 3/3](runs/capture/merge-seven-20261229/combined-proof.log)。
- 直接调用 `shot.tick()` 让火球弹的计时停在首步。改为 `tickNonPassenger` 后，分别撤计时推进和界壁碰撞，前者命中停滞，后者命中火球弹、火断和土针鼠越界，[逐次恢复均 3/3](runs/capture/merge-seven-20261229/wall-proof.log)。未扩大范围伤害、地刺或地形效果的隔绝规则。

</details>

## 本轮七支优化合并交接｜2026-12-29

### 当前

本地 `main` 已快进到 `fc0f1f8`，七个指定分支均已进入主线。没有推送远端。隔离整合树 `D:/Develop/mtr-integration-optimization` 保留供追溯。

### 合并处理

- 文档冲突保留主线整合账本。
- `ExodusCheck` 合并狱炎石材挡停样本与咏唱 365 常量。
- `ConfinementCheck` 和 `ConfinementGameTests` 合并固定落点、双端移动、禁魔断言，并把旧的 20 次样本替换为 `ChantMastery.THRESHOLD`。
- 其余产品冲突均已进入同一候选树，七支 tip 全部通过祖先核验。

### 验证

`test build`、源码契约、独立 GameTest 服务器 187/187 已通过。新增契约撤掉 365 门槛后退出 1，恢复后退出 0 且字节哈希一致。正式成品尚未从当前 main 重新打包给远端，接手时应再跑一次 main 工作树的 `test build`、`python tests/contracts.py --jar build/libs/<实际文件名>.jar` 和独立 `runGameTestServer`。

### 已知限制

未测公网多人、第三方光影、领地模组和个人存档。Gradle 仍报告弃用提示。`D:/Skill/skills/merge-branch-runtime-repair/SKILL.md` 已更新。

### 最终核验

主树工作区干净，七个来源 tip 全部是祖先。正式 JAR SHA-256 为 `D5CE04EED3E82FA9BDA2E5FBBFD03FE6E4524865F43DA45BC45B40790630F9AC`。主树重新执行普通 `test build`、JAR 契约和独立 GameTest 服务器，结果分别为成功、成功、187/187。证据汇总在 `runs/merge-seven-optimization-preflight.log`。

</details>
