# HANDOFF · 十五支集成｜2026-12-31

## 当前

- 技能已更新｜`D:/Skill/skills/merge-branch-runtime-repair/SKILL.md` 与 `references/merge-branch-runtime-checklist.md` 已记录本批物理障壁、跨术切换、直接依赖红例和驱动目录经验。

- 最终反证已完成｜候选 `b2251f66` 的隔离副本已逐项撤回破障资格、冰刃近战、五类魔术射线、天气清理和冰刃驱动目录修复。每次红例退出 `1`，还原后独立服 `488/488` 且 1172 份受控文件字节一致。Confinement 的单文件回退会触发 5 个直接相关场景，按修正版证明脚本核对并恢复，详见 `runs/wave-1231/proof.log` 与 `runs/wave-1231/withdraw-Confinement-game-{red,green}-corrected.log`。

- 已锁定本地 main@4b9f814b 与 15 份交付，五支用独立索引快照，排除原有日志。单支预检无冲突，累计 35 个冲突路径。逐项合并中，未验。[试合记录](runs/wave-1231/preview.log)。

## 本批分支记录与历史

# HANDOFF · 绝对零度｜2026-12-31

## 当前状态

**feature/absolute-zero 已交付，保留原工作区未提交状态。** `D:/Develop/mtr-absolute-zero`，基线 `4b9f814b`。已确认[中英项目原创咒文和阵外锁定规则](RULES.md)。[正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [实拍](docs/player-media/guide/absolute-zero.png) · [对账](runs/az/audit.log) · [过程](NOTES.md)。

- [实机记录](runs/absoluteZeroCheck/7a4493cd-0825-4a06-953a-8e0a7efee8a0/server.txt)第 1093 刻同时命中近、远和墙后，1212 刻仍定身，1213 刻两只各走 0.25 格。+24 入场者自由。两轮重叠，保暖玩家到第二轮截止刻恢复。领域挖开后保留临时冻结但不再冻伤，未挖开者继续受领域限制。
- [双语详情](runs/panelCheck/e517b471-05ff-40aa-81a7-95d7cd7469d2/descriptions.tsv)、[K](runs/panelCheck/e517b471-05ff-40aa-81a7-95d7cd7469d2/MagicPanel.png)、[教材](runs/panelCheck/e517b471-05ff-40aa-81a7-95d7cd7469d2/PrimerScreen.png)、[29 封面](runs/az/covers-final-pixels.log)、[59 悬停](runs/az/hover-pixels.log)通过。241 项单测通过。380 场独立服分批覆盖，首轮 379 过加[针对原失败场及同批场地的补验](runs/az/evidence/good-scope.log)。成品摘要见 NOTES。

## 已改文件

- 核心和登记为 AbsoluteZero、Spell、Confinement、ModItems、SpellEffects 与术式 JSON。AbsoluteZeroCast 单次按身体中心筛目标。FieldFreeze 按关卡保留较晚截止刻，实际领域冰另行计伤。ConfinementCast 阵外先过等级门槛，起手锁定 16 格内最近阵心，成功才破。
- AbsoluteZeroBurst、ClientAbsoluteZero、ClientChant 接掌前冰晶、同帧落霜、输入和霜边。沿用 orbital-laser 的 MIT 适配。ChantResources 读 900 刻 5 组、截短 360 刻 2 组。教材、图标、K、HUD、双语、README 同步。
- 新增单测、独立服场地、[实机驱动](dev/absolute-zero/)及契约。见[规格](docs/specs/2026-12-31-absolute-zero.md)、[复查入口](docs/plans/2026-12-31-absolute-zero.md)和[完整文件清单](runs/az/conflicts.log)。

## 待办

无本术待修项。按指示不合并、不推送，不动主树和其他会话。与本地 main 无冲突。同期提交若将来一起集成，冰枪、水矢、水蒸、水瀑共改咏唱或登记，物理障壁共改破界。另五支为文档或验收接线冲突。以[逐分支清单](runs/az/conflicts.log)为准，未检查他人未提交工作。未进个人世界、未验公网多人和外置光影。

## 踩过的坑

- 真实玩家完成施法可晚于本刻的关卡 Post。用玩家事件的游戏刻与包内 born 交叉核对，避免起点晚一刻。18 刻是闪光寿命，晚包仍要镜像剩余定身。[补充实拍](runs/az/views/0bdb127a-3d88-4e62-bfa5-e872d7a2c331/log.txt)模拟 50 刻延迟和 512+1 个 ID，并非 513 名真人。
- 同批场地共享关卡，检查施法球内冰块与租约。只撤领域伤害的真实占冰判断，会在挖开后继续误伤。书封须与 32 像素创造栏对齐。见[三组撤修](runs/az/proof-run.log)及[快速反证](runs/az/fast.log)。
- 测试世界和部分构建目录链接到本支专用的 `C:/Users/AZHI/mtr-az-evidence-4b9f814b`，各次日志只在本机。下方历史交接不代表本支进度。

---

# HANDOFF · 中级治愈 Ex Healing｜2026-12-31

## 当前状态

D:/Develop/mtr-ex-healing 的 `feature/ex-healing` 基于本地 main@4b9f814b，已完成并验收，**未合并、未推送**。本轮只预检。主树两份未提交的种族与魔物设定没有碰。以本支 [RULES](RULES.md) 顶部裁决为准，旧交接为历史。

[实机对照](runs/ex/ex-healing.png) · [进度与证据](NOTES.md) · [正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [冲突预检](runs/ex/preview.log)

SHA-256 `d22c6eda265d2889a52938099d3c4bbf488c48b81172a4fe4057b270eada5172`。本地构建物和证据由 Git 忽略。本机 D 盘空间有限，本树 build、.gradle 和四类 runs 子目录为指向 C:/Users/AZHI/mtr-ex-healing-outputs-4b9f814b 的目录联接。

## 已改文件

- b21d7a4 新增 `healing_ex_healing` 和同名效果、`spell_book_healing_ex_healing`、插画、封面与中英咏文。三档 160/60/6 刻，冷却 10/10/20 刻。按 [玩法](README.md) 先提高魔力上限并补满，用 `/mushoku spell learn @s healing_ex_healing` 授术。K 加栏、V 选术、左 Alt 切模式、按住 R。两级按术记模式，共用练习。
- [HealingCast](src/main/java/com/azhi/mushoku/magic/runtime/HealingCast.java) 按出手时目标的实际生命上限调用原生治疗，保留否决。自己与 5 格内瞄准的玩家、动物、怪物均一次回满。植物走初级 GrownTrees.restore。成功一次 12 魔。满血、无效、否决和中断均不付费。起手 v5 不变，healing_bloom v2 新增回满标志，联机双端同版。
- 24e7f216 仅改客户端目标光位置、判图和契约。用户改判采用 done/X-Healing.webp。适配 orbital-laser@bd5351c 中 strike.wgsl 的柔光，沿用包内 MIT 声明。植物仍使用原接树表现。
- [初次构建与单测](runs/ex/build.log) 240 项，[独立服](runs/ex/games.log) 380 项，含 [中级治愈五场](src/gameTest/java/com/azhi/mushoku/magic/runtime/ExHealingGameTests.java)。[最后重打](runs/ex/release.log) 只改客户端光效，未重跑未变单测和独立服。[对账](runs/ex/audit.log) 确认 389 类、229 资源及新旧包差异仅 ClientHealing 和内部 Brush。[正式包契约](runs/ex/jar.log)通过。
- [K、教材 36 组和十格](runs/ex/panel.log) · [29 本只读封面](runs/ex/covers-pixels.log) · [59 份悬停](runs/ex/tooltips-pixels.log) · [三模式实机 22 帧](runs/ex/light-green.log)。均在隔离的开发客户端完成。

## 待办

无本轮实现或验证待办。未授权合并。以后主线或各分支变化要重新预检。预检日志的首段对 main，后续段仅为同期功能支两两对照。若整合，保留双方注册、共用目录、UI、模式与测试，不能整份覆盖。未测公网多人、第三方模组和外部光影，未进入个人世界。

## 踩过的坑

- [隔离反证](runs/ex/proof.log) 保留检查逐次单撤，命中旧 ForestCheck 调用、错误末句、旧目录数、缺治愈配色、两级串模式、小数未满和固定 6 点，逐次还原 910 份输入并复验。8.1 到 47.3 直接相减再回加仅 47.299995。不要绕开 LivingHealEvent。中文末句也用设定原文 X-Healing。仅此术最后一行允许这个拉丁术名。
- [光效撤修与恢复](runs/ex/lightproof.log) 实机血量正确时仍可能只照亮猪头轮廓。检查光效与消退帧同一位置的 3000 像素，单撤后 0，恢复后 2932。复测从本树运行 `.\gradlew.bat --offline --project-cache-dir .gradle/healingCheck -I dev/healing/check.gradle -PexHealing runClient`，需 Pillow，Gradle 自动传递判图失败。面板用 dev/panel/check.gradle 加 -PexHealingPages。
- 此前 [首次编译失败](runs/ex/healing.log) 和 [首次判图失败](runs/ex/healing-fixed.log) 都已修复。隔离副本在 C:/Users/AZHI/mtr-ex-healing-proof-4b9f814b 和 C:/Users/AZHI/mtr-ex-healing-light-4b9f814b，只用于反证，不是工作分支。

# HANDOFF · 水系初级冰刃（Ice Blade）｜2026-12-31

## 当前状态

**已完成，留在 `D:/Develop/mtr-ice-blade` 的 `feature/ice-blade`。** 本地 `main` 与分支 HEAD 同为 `4b9f814b`。交付内容仍在原工作区的已修改和未跟踪文件中。未合并、未推送，真实索引未暂存。原有未跟踪日志 `contract.out` 原样保留，不属于交付。

[正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `338d182ea429e49e4b774e5e455c865d42272595b321f2d40a46ed7647da1ca1`。客户端和服务器使用同版。用 `/mushoku spell learn @s water_ice_blade` 授术，按住 R 咏唱，瞄准近处实体按攻击键挥砍。[说明和实拍](README.md) · [进度](NOTES.md) · [冲突预检](runs/ice-blade/preflight.log) · [版本核对](runs/ice-blade/package-audit.log)

## 已改文件与证据

- [规格](docs/specs/2026-12-31-ice-blade.md)、[计划](docs/plans/2026-12-31-ice-blade.md)和[裁决](RULES.md)记录玩法。掌心凝剑，4 魔，三档咏唱 100/40/5 tick、冷却 0/4/10 tick。施法成功后维持 240 tick。每把剑对每个 UUID 仅一次 6 点水伤，重铸另计。
- [服务端](src/main/java/com/azhi/mushoku/magic/runtime/IceBladeCast.java)用原版近战事件替代手持物伤害，绑定玩家、槽位、物品栈引用与数量。任何数量变化都会收剑。原物品仍由原版管理。无剑物品、投射物或新存档字段。冰霜刃仍是另一门术。
- [客户端](src/main/java/com/azhi/mushoku/client/vfx/ClientIceBlade.java)按咏唱进度长剑，跟随挥手，到期碎裂。碎片使用本项目已适配的 Crystal Bloom 晶面，保留 [orbital-laser 原许可](src/main/resources/META-INF/licenses/orbital-laser.txt)。[咏唱](runs/ice-blade/frames/chant.png) · [第一人称](runs/ice-blade/frames/active.png) · [第三人称挥砍](runs/ice-blade/frames/third-swing.png) · [碎裂](runs/ice-blade/frames/shatter.png) · [判图](runs/ice-blade/frames-pixels.log)
- 数据、双语资源与 README 已标注项目原创咒文。新角色首次全授按 ID 顺序先选冰刃。29 门术、29 本只读教材。[书架](runs/ice-blade/creative.png)与[封面对账](runs/ice-blade/final-covers.log)、[59 个悬停](runs/ice-blade/hover-pixels.log)、[K 面板](runs/ice-blade/pages/MagicPanel.png)、[书页](runs/ice-blade/pages/PrimerScreen.png)、[36 组双语介绍及十格栏](runs/ice-blade/pages/result.txt)通过。
- [生存实机记录](runs/ice-blade/lifecycle/result.txt)来自临时世界。驱动通过原版按键映射和真实准星选取目标，不直调攻击。三次服务端挥砍分别在 t222、244、271，第一只村民 20→14→14，另一只 20→14。t192 出剑，t432 碎裂。切槽、[Q 单丢](runs/ice-blade/lifecycle/drop.png)、捡回、下界往返、[同 UUID 重进](runs/ice-blade/lifecycle/rejoin.png)、[死亡](runs/ice-blade/lifecycle/death.png)和[重生](runs/ice-blade/lifecycle/respawn.png)通过。生存死亡未启用保留物品，原版掉落 3 钻石和 1 铁剑，无虚拟物品。
- [构建和测试](runs/ice-blade/build.log)、[重新打包](runs/ice-blade/package.log)、[正式包契约](runs/ice-blade/package-contract.log)通过。244 个不同单测按输入合计 238＋4＋2，已核对复用类字节。独立服[生命周期 4/4](runs/ice-blade/target.log)和[新增施法及相关授术、存档栏位 6/6](runs/ice-blade/extra.log)通过。第二组只保留选中方法的 GameTest 注解，已与交付方法体对账。未跑无关的全量 GameTest。
- 原始本机证据位于 `C:/mtr-iceblade-qa-1231-0940`，实机位于 `C:/mtr-iceblade-client-9bb8e6f6-c298-4488-b433-d2b77a31f920` 与 `C:/mtr-iceblade-client-3a186b79-b35d-490f-a488-dbb0284c3990`。工作树 `runs/ice-blade` 保留精选原始记录，构建物和取证文件由 Git 忽略。

## 待办

本任务无待裁决项。按用户要求停在交付和预检。主线或本分支变化后重新评估冲突与受影响检查。未验证公网多人、第三方保护模组与外置光影，未进入个人存档。

## 踩过的坑

- 旧 C 盘定向服是源码副本，不能直接复用。要编译本树新测试并核对路径。Q 只丢一件时栈引用不变，必须检查数量。原栈变为 2 的首个服务端 Post 和停剑包均为 t545，地面 1，捡回 3 不复活。[仅撤数量判断](runs/ice-blade/count-red.log)报丢一件仍有剑，[恢复](runs/ice-blade/count-green.log)通过。上轮到期超时检查的证据在 `C:/mtr-iceblade-proof-20261231-0909`。
- 实机检查在 [dev/ice-blade](dev/ice-blade/check.gradle)。用 Wrapper 和文件顶部参数，另加 `-PbladeFrames` 可只取画面，判图需 Pillow、NumPy。旧驱动混用了攻击键与直接调用，曾误要求 Q 后整栈落地。现在按键和服务端事件双向对账，死亡用服务端 kill，重登用真实退出与重开。
- [隔离回退记录](runs/ice-blade/visual-proof.txt)覆盖旧图、直调攻击、窄屏断句、咏唱无剑。新插图须与冰击、冰霜刃图像不同，封面每个 2×2 像素块必须同色。[旧封面报错](runs/ice-blade/binding-red.xml) · [恢复](runs/ice-blade/binding-green.xml) · [旧冰块报错](runs/ice-blade/thumbnail-red.xml) · [恢复](runs/ice-blade/thumbnail-green.xml)。最终书架样本与正式包的产品类全同，资源仅书模型 JSON 末尾少一空行。

---

以下为继承的主线历史，路径、验收结果和合并授权仅适用于当时的任务。

# HANDOFF · 冰砦 Ice Fortress｜2026-12-31

## 当前状态

**完成并停在 `feature/ice-fortress`，未合并、未推送。** 原工作树 `D:/Develop/mtr-ice-fortress`，基线 `main@4b9f814b`。`9faacd7b` 含功能、资源、测试、驱动和指南，分支顶端另含本次交接。[完整进度](NOTES.md) · [实拍对照](runs/fort/acceptance.png) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [版本与逐项对账](runs/fort/audit.log)

- 240 项单测通过。独立服按首轮、定向恢复与新增成品场次合计覆盖 383 项，详见 NOTES。正式包 `7952ba9893cebb4b1e2358378814e2fe7a337046c4bd1d5144fc11f96410a2ab`。
- [实机 17 帧](runs/fort/client-final.log)实测箭和水弹在墙中央、边缘停下，从真实缺口穿至后靶。两墙各自维持 24 秒，无定身冻伤。交叠墙在[临时世界重开](runs/fort/reopen.log)后分别到期。UI 验收包括双语 36 组、29 本封面、59 份悬停、十格与 HUD。
- [撤修与还原](runs/fort/withdraw.log)含 19 组。独立服保留 4 个目标断言，恢复后全过。未进入个人世界，未验公网多人、第三方保护模组或光影。

## 已改文件

- [核心](src/main/java/com/azhi/mushoku/magic/core/IceFortress.java)、[放置](src/main/java/com/azhi/mushoku/magic/runtime/IceFortressCast.java)、[存档](src/main/java/com/azhi/mushoku/magic/runtime/IceFortressData.java)及 [TreeBlockMixin](src/main/java/com/azhi/mushoku/mixin/TreeBlockMixin.java) 负责格线、事务和换块归属。保留治愈的树木追踪。灼热手继续处理普通冰。
- [客户端生长](src/main/java/com/azhi/mushoku/client/vfx/ClientIceFortress.java)读实际墙顶，沿用已有许可。水中级和同名效果，原创双语各一句。`/mushoku spell learn @s water_ice_fortress` 授术，教材为只读。
- 复查入口见 [AGENTS](AGENTS.md)。[驱动](dev/ice-fortress/check.gradle)用一次性世界，正常实机、存档、重开各有入口。已有证据按输入差异复用。开发驱动与测试均未入正式包。

## 待办

无玩法待裁决。用户只要求预检。不得按历史合并授权操作。对当前本地 main 零冲突。[逐支只读预检](runs/fort/preflight.log)取同基线已提交 tip 各自与本支比较。下表“全部”含文档、测试、开发驱动和产品，最后两列仅列 `src/main`。未包含其他会话的未提交编辑。

| 同期分支（feature/） | 全部 | 产品 | 产品冲突文件 |
| --- | ---: | ---: | --- |
| `ex-healing@1bd1b4dc` | 7 | 1 | ChantResources.java |
| `ice-lance@ad25cd94` | 12 | 5 | ChantResources.java, ClientChant.java, Spell.java, ModItems.java, orbital-laser.txt |
| `physical-shield@2bba3f9e` | 5 | 0 | 无 |
| `tornado@205027fe` | 7 | 0 | 无 |
| `water-arrow@34fa9714` | 9 | 2 | ChantResources.java, ClientChant.java |
| `water-shield@798de254` | 8 | 1 | ChantResources.java |
| `water-splash@ffd49d81` | 20 | 9 | ChantResources.java, ClientChant.java, MagicUi.java, PaperScreen.java, Confinement.java, Spell.java, SpellEffects.java, en_us.json, zh_cn.json |
| `waterfall@e8d9a76a` | 13 | 4 | ChantResources.java, ClientChant.java, Confinement.java, SpellEffects.java |
| `wind-blast@6205ec30` | 6 | 0 | 无 |

## 已知坑

- 只比较编译或书架不足以检查旧书序，保留 [PlayerSpellGameTests](src/gameTest/java/com/azhi/mushoku/magic/runtime/PlayerSpellGameTests.java) 和日常契约对账。合并时特别核对两档单句、同名效果、书序、HUD、插画和存档回调。
- 俯视脚下的射线远端可能低于世界下限。实际挖掘被否决时不能撤销归属。补冰可无邻居通知，到期遍历期间区块回调会同步释放格子。
- 计时从放置事务开始，首次服务端 Post 观察可能晚一刻。终帧必须等客户端网格更新。保留[自动判图接线](runs/fort/hook.log)。
- 设定存档 `魔术设定.md` 仅有原工作树换行提示，与 HEAD 原始字节相同，勿加入提交。取证期间 D 盘空间不足，临时借用 C 盘。构建、正式包和实机目录已按哈希拷回原树，隔离副本入口 `runs/fort/proof` 仍指向本次专用临时目录。

---

# HANDOFF · 冰枪 Ice Lance｜2026-12-31

## 当前状态

本地 `feature/ice-lance` 从 `main@4b9f814b` 独立开发，工作树位于 `C:/Users/AZHI/mtr-ice-lance`。只交付本分支，未合并、未推送。29 门术及 29 本教材，双端同版。详见 [NOTES](NOTES.md) 与 [RULES](RULES.md)。

[正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `57ea4c3cc931611ecc2ae265c9fb7603ea0c22a5c225e37d7acbdd22638e43f4`。[实拍对照](runs/lance/evidence.png) · [原始帧](runs/iceLanceCheck/5780fbf7-c541-424c-8f69-2d5011d52d65/frames.txt) · [成品对账](runs/lance/audit.log)。240 项单测，原有 375 场独立服与本支定向 10 场通过。未测独立旁观端、公网多人和外置模组。

## 已改文件

- [冰枪时钟和碰撞](src/main/java/com/azhi/mushoku/magic/core/IceLance.java)与[服务端实体](src/main/java/com/azhi/mushoku/magic/runtime/IceLanceEntity.java)在发动时锁定 32 格内落点，8 刻结霜后只让上升的枪尖命中一次，最高 4 格。走开可躲，换人可中，头顶半砖按真实碰撞面截停。不接吹雪。
- [客户端](src/main/java/com/azhi/mushoku/client/vfx/IceLanceRenderer.java)与[冰面和碎冰](src/main/java/com/azhi/mushoku/client/vfx/IceLanceMesh.java)按同一时钟绘制。保留 [Orbital Laser 原许可](src/main/resources/META-INF/licenses/orbital-laser.txt)。
- [README](README.md) 有授术命令、用户确认的中英文项目原创完整与截短咒文及四阶段实拍。法术、单术教材、插图、悬停、K、十格与 HUD 同步更新。新增单测、[独立服](src/gameTest/java/com/azhi/mushoku/magic/runtime/IceLanceGameTests.java)、[实机](dev/ice-lance/check.gradle)与[契约](tests/contracts.py)。

## 待办

[冲突预检](runs/lance/preflight.log)通过。功能提交 `6b9f0e7c`，后续仅收尾文档。无待办或裁决，等待用户明确下一步。原主树的种族和魔物设定有他人未提交改动，保持原样。若后续 main 前进，重新核对差异和冲突。运行日志是本树的本机证据，未跟踪到 Git。

## 踩过的坑

- 无咏唱样本原本就有 1095 练习。瞄空比较施法前后熟练度。地表落点用游戏实际视线向量求交，不可用摆位时的理想角度反推。定向服用独立构建目录，单改编译目标会加载旧类。见 [定向脚本](runs/lance/focus.gradle) 和 [10 场通过](runs/lance/focus3.log)。
- 冰枪与土枪都以 `_lance` 结尾，只有土枪不查红色伤害。窄屏中文不能让句号独占一行。冰枪的截短咒文独立读取，禁止退回取完整咒文末两行。
- 首轮实拍结算正确，判图误将瞄地楼板套用瞄生物俯角。保留原图，修正投影后用 [Gradle 复验](runs/lance/live-replay.log)。只撤俯角或换入无遮挡图均会失败。命令见 [AGENTS](AGENTS.md)。
- 单撤已命中保护会伤及上层目标。[隔离反证](runs/lance/once-summary.log)命中目标断言后还原，复验 1/1。其余逐项记录见 NOTES。下面为旧交接。

# HANDOFF · 冰柱 Ice Pillar｜2026-12-31

## 当前状态

**功能和验收已完成，未合并、未推送。** 保留在 `D:/Develop/mtr-ice-pillar` 的 `feature/ice-pillar`，基线与本地 main 均为 `4b9f814b`。所有改动保留为未暂存和未跟踪文件。当前以本节为准，下方是基线的历史交接。

[正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [六帧实拍](docs/player-media/guide/ice-pillar.png) · [规格](docs/specs/2026-12-31-ice-pillar.md) · [计划](docs/plans/2026-12-31-ice-pillar.md) · [过程记录](NOTES.md#ice-pillar-status) · [冲突预检](runs/pillar/preflight.log)

- 水系中级 `water_ice_pillar`，耗魔 12。完整、截短、无咏唱 160/60/6 刻，冷却 10/10/20 刻。中英咒文由用户确认，项目原创。用 `/mushoku spell learn @s water_ice_pillar` 授术。
- 地面朝上命中面，32 格内。准星指向底面的东南格。每刻升一层，底面 2×2，最高 4 层。原方块不替换。低顶或生物净空不足则整层停，首层失败不扣魔、不记练习。只清理本次尚存的冰，按首层落地起算 480 个游戏刻，退出世界期间计时随世界暂停。
- [最终构建](runs/pillar/release.log)、[源码和包契约](runs/pillar/release-jar.log)、[240 项单测与包内文件对账](runs/pillar/package-audit.log)通过。正式包 SHA-256 `fbc0cd46f921d4335905339e2fc7977ec6333a3da1056e66ce7c70793613a16e`。[独立服 380/380](runs/pillar/games.log)在玩家连接修复前通过。真实玩家专用路径由下方修复后客户端覆盖，未重复整服。
- [原世界三档](runs/icePillarCheck/30a65f23-787f-4fad-b9a2-b6db47ea61c1/frames.txt)同一玩家实测平地、低顶、原版冰旁脚下分别升 4/2/4 层，箭停柱面、村民满血，玩家脚底逐刻升 4 格，挖去一格并换一格金块。[重进世界](runs/icePillarCheck/30a65f23-787f-4fad-b9a2-b6db47ea61c1/reopened-frames.txt)分别核对第 479/480/481 刻，[最终像素检查](runs/pillar/frames-final.log)通过。最后一帧由同档再进[补拍](runs/icePillarCheck/30a65f23-787f-4fad-b9a2-b6db47ea61c1/settled.png)。
- [K 与 HUD](runs/pillar/panel.log)、[中英文三档 36 组描述](runs/pillar/pages3.log)、[书架 29 本](runs/pillar/final-shelf-pixels.log)、[59 张悬停](runs/pillar/hover-pixels.log)通过。书架单独核对无悬停封面，悬停走双语创造栏和生存背包。

## 已改文件

- [IcePillar](src/main/java/com/azhi/mushoku/magic/core/IcePillar.java)、[IcePillarData](src/main/java/com/azhi/mushoku/magic/runtime/IcePillarData.java)、[PillarIceBlock](src/main/java/com/azhi/mushoku/magic/runtime/PillarIceBlock.java)负责数值、逐层事务、顶升、存档和实际移除。使用独立方块 `ice_pillar` 和维度存档 `mushoku_tensei_reborn_ice_pillars`。
- 更新法术、教材与方块注册、咏文、三档计时、射程、介绍、图标和书架。复用冰结领域材质、掌前冰晶和已获 MIT 许可的 Orbital Laser Crystal Bloom。来源见[许可](src/main/resources/META-INF/licenses/orbital-laser.txt)。
- [独立服](src/gameTest/java/com/azhi/mushoku/magic/runtime/IcePillarGameTests.java)、[单测](src/test/java/com/azhi/mushoku/magic/core/IcePillarTest.java)、[契约](tests/contracts.py)、[生存世界驱动](dev/ice-pillar/check.gradle)、[逐刻和判图](dev/ice-pillar/verify.py)、面板与教材驱动一并维护。复验命令见 [AGENTS](AGENTS.md)。

## 待办

用户要求交付止于预检，当前无待定玩法。对本地 main 无直接冲突。其他同基线功能分支的已提交快照有共改，尤其冰枪的咏文、书序、语言与契约，详见[逐路径报告](runs/pillar/preflight.log)。未检查其他工作树的未提交改动。未验公网多人、第三方领地和外置光影，未进入个人世界。

## 踩过的坑

- 玩家在 doTick 内被顶升后须同步连接位置。世界 tick 末可能早于连接处理，按服务器整刻末记录首层。隔离[撤回位置同步](runs/icePillarCheck/df0bf855-cf18-453d-8950-8769854436fb/result.txt)实际报脚底退回 -60。[恢复](runs/icePillarCheck/30a65f23-787f-4fad-b9a2-b6db47ea61c1/result.txt)后玩家和客户端均站在柱顶。
- [隔离撤修](runs/pillar/fast-proof.log)逐一命中封面、断行、咒文、书序及动作。服务端分别撤回[升层](runs/pillar/owner-only.log)、[高度](runs/pillar/height-only.log)、[净空](runs/pillar/clearance-only.log)、[解绑](runs/pillar/release-only.log)，[原样恢复 5/5](runs/pillar/restore.log)。
- 低于 64 MiB 时 Minecraft 会在重进前提示，已压缩本次生成的独立服临时区块并完成同档重进。客户端收到方块包后仍需等待区块画面更新。隔离退回旧末帧[判图报错](runs/pillar/frame-red.log)，恢复后[通过](runs/pillar/frame-green.log)。新驱动延后取帧，已成功验过到期的存档可用 `-PsettledOnly` 单独补拍。

---

# HANDOFF · 物理障壁与生物感知｜2026-12-31

## 当前状态

**已完成，未合并、未推送。** D:/Develop/mtr-physical-shield，分支 feature/physical-shield，基线 main@4b9f814b，功能 23260fa1。以本分支 [RULES 顶部](RULES.md) 为准。玩家用 `/mushoku spell learn @s barrier_physical_shield` 授术，需要 12 点魔力，初始上限为 10。按住 R 起手，射程 24 格，圆阵半径 4 格、封锁高度 4 格、只需 1 格净空。中级完整、截短、无咏唱依次 8、3、0.3 秒。只进不出、永久、不禁魔，玩家和怪物均可感知外侧目标。

[玩法四格实拍](docs/player-media/guide/physical-shield.png) · [K 面板](runs/shield/MagicPanel.png) · [教科书](runs/shield/PrimerScreen.png) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [进度与证据](NOTES.md)

## 已改文件

- [施法](src/main/java/com/azhi/mushoku/magic/runtime/ConfinementCast.java)复用落点、预览、同术解除和起手锁定。成功后按实际类型检查破界门槛，内外中级及以上直接攻击或伤害术可破物理障壁，四种辅助术不破。封锁结界仍禁魔，王级起破。共存时优先保留王级限制。
- [物理攻击](src/main/java/com/azhi/mushoku/magic/runtime/PhysicalShield.java)隔离跨壁近战、箭和普通爆炸，保留同侧伤害。BarrierRay 和 ConfinementSightMixin 仅让视线略过两术界壁，普通方块仍挡。魔术射线及术弹能穿过物理障壁，初级不破障。旧存档缺 PhysicalShield 标志仍读为封锁结界，预留整数同步类型，双端装同版。
- 29 术与 29 本只读书。K、两种语言、快捷栏、悬停、书封、原创咒文、介绍和[独立阵纹生成器](dev/confinement/draw_shield.py)齐全。参考 Physical_Shield.webp 的紫光、掌前动作和地面尖瓣纹，游戏内按地面圆阵和掌前小阵实现。设定存档未改。
- [构建](runs/shield/release.log)使用 Wrapper build -x test 并编译完整测试源集。先前[定向单测](runs/shield/unit.log)17/17。[独立服首轮](runs/shield/games.log)380/382，修测试后[只重验两场](runs/shield/target.log)2/2。产品未再变动。[成品契约](runs/shield/jar.log)和[对账](runs/shield/audit.log)通过，392 类和 230 资源与实机一致。SHA-256 为 `99c753e660e0df8a72b9a5bd952a8569775dccf23642c562e372c0586fab0045`。
- 实机[首次](runs/shield/client.log)、[重启](runs/shield/reload.log)、[水下与石盖](runs/shield/pool.log)、[中英 K 与书页 36 组](runs/shield/descriptions.tsv)、[书架 29 格](runs/shield/covers.log)、[悬停 59 组](runs/shield/hover-fixed.log)均通过。证据在本机 runs/shield 与 runs/confinementCheck，未进个人世界，未测公网、第三方模组及光影。

## 待办

本次无剩余开发项。**仅预检，不自行合并。** [最终预检](runs/shield/final-preflight.log)列出本地主线和五个同期工作树逐文件冲突。同期分支含未提交内容，之后以实际交付为准。留意施法注册、阵外射程表、书序、咒文载入和两套悬停检查。主树既有两篇设定变更不在本支。若需接手，先读本分支 NOTES、RULES 和本节，再核对工作区。

## 踩过的坑

- 封锁结界的 COLLIDER 射线曾让阵内生物丢失玩家。新增[独立服检查](src/gameTest/java/com/azhi/mushoku/magic/runtime/PhysicalShieldGameTests.java)核对僵尸和狼、实墙、移墙后恢复和追击受阻。隔离树 C:/Users/AZHI/mtr-shield-proof-1231 中[逐个撤修与恢复](runs/shield/proof.log)覆盖视线、贴壁近战、中级破界。第一次调用脚本时副本未就绪，未计入验证。
- 320 宽英文介绍曾占七行挤掉冷却，隔离[只放回旧英文](runs/shield/long-red.log)命中缺冷却，恢复为[36/36](runs/shield/pages-green.log)。[判图分类](runs/shield/hover-proof.log)、[HUD 图标和冷却](runs/shield/hud-proof.log)、[水弹时长与射程场地](runs/shield/lane-proof.log)各撤修后恢复通过。水弹等初级无咏唱实际 5 刻，真空波 32 格的射线须从模板内出发。
- 实机命令为 `.\gradlew.bat --offline --project-cache-dir .gradle/confinementCheck -I dev/confinement/check.gradle -PphysicalShield -PbarrierSample=shieldNext runClient`，样本名只用字母数字或下划线。重启同名加 -PreopenBarrier，水下另取新名加 -PunderwaterBarrier。面板驱动使用 -PshieldPages。输入未变无需重跑。

---

## 原主线交接

# HANDOFF · 大雨 Squall｜2026-12-31

## 当前状态

**已完成，未合并、未推送。** 原工作树 `C:/Users/AZHI/mtr-squall`，`feature/squall` 基于本地 main@4b9f814b。功能保留在工作区的 41 个已跟踪修改与 15 个新文件中，尚未提交。只看分支 HEAD 会漏掉本次实现。[裁决](RULES.md)与[规格](docs/specs/2026-12-31-squall.md)均已落实，无待裁决项。[计划](docs/plans/2026-12-31-squall.md) · [玩家说明](README.md)

[正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar)　SHA-256 `e492112d6e7bea26a8fcffd21cfd6826b6ca5e6384a855956ad28735bedee241`。[实机九图](runs/sq/squall-review.jpg) · [K 面板](runs/pages-proof/runs/panelCheck/71bc4364-4178-4f46-8453-3cdb44d0228f/MagicPanel.png) · [教科书](runs/pages-proof/runs/panelCheck/71bc4364-4178-4f46-8453-3cdb44d0228f/PrimerScreen.png) · [逐支冲突](runs/sq/conflicts.md)

- [临时世界实机](runs/squallCheck/7817ca4f-3a0f-48cf-a08a-ca76b40260cb/result.txt)采用指令授术，实际按 R 中断再起咏。完整咏唱发动时魔力 100 → 75，水系练习加 1。[911 刻原始记录](runs/squallCheck/7817ca4f-3a0f-48cf-a08a-ca76b40260cb/server.txt)中第 0–719 刻连续有大雨，第 720 刻只剩豪雷的雨，第 780 刻大雨云散尽。豪雷第 280 刻发动，第 840 刻仅它落一次末雷。第 500 刻引入的原版雨在第 910 刻仍在。露天、屋檐、区外和重叠移速倍率依次为 0.5、1、1、0.5。大雨无直接伤害、无雷、无焦痕。
- [成品审计](runs/sq/audit.log)和[逐项清单](runs/sq/tested.txt)覆盖 243 项单测与 35 个不同的定向独立服场景。首轮 47 项单测、高楼单项和本次补验的 195 项没有重复。独立服[首轮](runs/sq/games.log) 27/29，[高空地面修正与反向重叠](runs/sq/floors.log) 3/3，[满栏保存、只读和共用云等](runs/sq/remaining-games.log) 5/5。未跑全部 380 场。
- [Wrapper 构建](runs/sq/release.log)、运行资源、[源码与实际 JAR 契约](runs/sq/jar.log)通过。392 个类、230 份资源与最终面板客户端逐字节一致。实拍云雨只差后来调整的两条介绍，早期书架和悬停另差与读书无关的云高计算。[29 本封面](runs/sq/covers-jar.log)与成品相符。[59 张悬停](runs/sq/hover-pixels.log)、[最终双语 36 组介绍](runs/pages-proof/runs/panelCheck/71bc4364-4178-4f46-8453-3cdb44d0228f/descriptions.tsv)、改键、翻页、十格容量和冷却通过。

## 已改文件

- [法术数据](src/main/resources/data/mushoku_tensei_reborn/spell/water_squall.json)、Spell、SpellEffects、PlayerChants、ModItems 与 Confinement 接入水系上级大雨。用 `/mushoku spell learn @s water_squall` 授术，书只读。耗魔 25，三档咏唱 240/100/8 刻、冷却 20/20/40 刻。独立读取用户确认的[完整](src/main/resources/assets/mushoku_tensei_reborn/chant/water_squall.json)和[截短](src/main/resources/assets/mushoku_tensei_reborn/chant/shortened/water_squall.json)项目原创双语咒文。无咏唱不显示文字。
- StormParams、StormPlan、StormGeometry、CumulonimbusEntity、StormRain 和 [SquallFire](src/main/java/com/azhi/mushoku/magic/runtime/SquallFire.java) 实现独立云雨。起咏锁定 64 格内首个碰撞列，瞄空取终点。半径 48 格，不含圆周。聚云无雨，发动即下满 720 刻，再退云 60 刻。逐列遮雨，半速不叠加。仅浇灭淋雨生物身上的火和露天普通火，检查权限、保护事件及事件后的方块与遮挡。
- StormView 与实体同步三种云，`storm_view` v2，联机双方需同版。起咏协议不变。ClientStorm、StormRenderTypes 与着色器共用豪雷云底和雨幕，无雷核收束、不依赖龙卷。聚云曲线和远雨条带适配 orbital-laser@bd5351c 的 supercell.wgsl，包内保留[完整 MIT](src/main/resources/META-INF/licenses/orbital-laser.txt)。同步 ChantResources、ClientChant、MagicUi、PaperScreen、BookEffects、语言和纹理资源。
- [契约](tests/contracts.py)、[单测](src/test/java/com/azhi/mushoku/magic/core/storm/SquallTest.java)、[独立服](src/gameTest/java/com/azhi/mushoku/magic/runtime/SquallGameTests.java)、[临时世界实机](dev/squall/check.gradle)、面板与书架检查均保留。改动后按 [AGENTS.md](AGENTS.md) 选择受影响的检查。

## 待办

按要求停在独立工作树，不合并、不推送。只读预检 main 无冲突，主树两份设定改动无重叠。同基线 14 支逐一比对时，12 支与 ChantResources.java 冲突，冰柱另涉及 PaperScreen.java，龙卷和水盾另涉及许可说明。物理障壁、强风两支只涉及开发驱动、检查和文档。[预检快照](runs/sq/preflight.log)不代表多支合并后的运行结果。未进个人世界，未验公网多人、第三方领地模组或外置光影。

## 踩过的坑

- 早期 36 组介绍不能代表成品。[拆行反例](runs/pages-proof/runs/panelCheck/48924842-53c1-42bb-90e5-26d8ead752e9/result.txt)和[三档孤字反例](runs/sq/orphan-red.log)都能拦住旧稿。还原 917 份输入后[两种实机检查均过](runs/sq/pages-final.log)。[日常快检](runs/sq/words-proof.log)分别撤回中文和英文时长连写，仅报对应语言。
- 首次判图把带 age 的末雷包当成截图。[隔离撤修](runs/sq/sample-red.log)复现原错，另分别改坏首刻、屋檐、露天帧和停雨计数。逐项还原后[同批 19 帧 Gradle 离线判图](runs/sq/sample-green.log)通过。以服务器整刻结束取证，发动可晚于当刻实体更新，移动属性在下一次实体更新应用。停雨前后截图为约第 709、729 刻，精确边界查逐刻记录。
- [隔离快检](runs/sq/proof.log)涵盖旧书数、展望重复、短咒、取雷、误落雷、穿屋和权限。第一次撤地面没重建筛选副本，结果作废。按修改后输入重新筛选，[隔离单撤与恢复](runs/sq/proof-second.log)分别命中高空地面两场、高楼和 720 刻边界，均已恢复通过。

---

# HANDOFF · 龙卷｜2026-12-31

## 当前状态

**本支已完成，未合并、未推送。** D:/Develop/mtr-tornado 的 feature/tornado 由本地 main@4b9f814b 派生。功能提交 ff142bde，最新提交含交接。请在本树读 [NOTES](NOTES.md)、[RULES](RULES.md) 首段，后续历史不代表本轮授权。四项用户裁决已落实，无待确认玩法。

[实拍四种天气](runs/tornado/sky.jpg) · [咏唱、旋涡、散场与旁观](runs/tornado/phases.jpg) · [K 面板和书](runs/tornado/pages.png) · [模式栏](docs/player-media/guide/tornado-modes.png) · [操作](README.md) · [规格](docs/specs/2026-12-31-tornado.md)

用 `/mushoku spell learn @s wind_tornado` 授术，K 加入栏，V 选术，左 Alt 选雨、晴、雷雨、雪。主世界按住 R，发动时瞄准 48 格内的露天地面，耗魔 50。主世界全境实效 48 秒，后施覆盖并重新计时，始终恢复首次施放前的天气。天候服从所选模式，雪保留光照、承托、层数。龙卷不伤人、不吸人、不破块，原版雷雨可自然落雷。风系无公开咒文，已按用户授权补写八段中英咒文。

## 已改文件

- 29 术与 29 本书。Spell、SpellMode、SpellEffects、ModItems、PlayerChants 与 ChantPackets 接入风圣级，起手 v6，原有枚举次序保留，联机双方须同版。完整／截短／无咏唱为 400／160／10 刻，冷却 60／40／100 刻。MagicUi、PaperScreen、BookEffects、ModeHud、ModeLayout、ChantResources 与三幅新像素图接入 K、书、悬停与 HUD。
- [TornadoWeather](src/main/java/com/azhi/mushoku/magic/runtime/TornadoWeather.java) 保存初始天气、独立计时与强度，主世界 SavedData 标识 mushoku_tensei_reborn_tornado。[TornadoView](src/main/java/com/azhi/mushoku/magic/runtime/TornadoView.java) 传模式、位置和起始刻，附在 Level 实例。四个 Tornado Mixin 仅在龙卷生效时调整原版降水、积雪温度门槛、雨声与画面。
- [ClientTornado](src/main/java/com/azhi/mushoku/client/vfx/ClientTornado.java) 与 [tornado.fsh](src/main/resources/assets/mushoku_tensei_reborn/shaders/core/tornado.fsh) 处理掌前旋涡、接地风柱、卷云、深度和散场。参考图已移至 D:/BlockbenchAssets/magic_animate_effect/done/Tornado.webp。参考 orbital-laser@bd5351c 的 mod 部分，保留 MIT 声明。
- [独立服用例](src/gameTest/java/com/azhi/mushoku/magic/runtime/TornadoGameTests.java)、ModeHudTest、[日常契约](tests/contracts.py)、[临时生存客户端驱动](dev/tornado/check.gradle)、dev/panel、dev/textbooks 与 AGENTS 已更新。要复核照片可直接用 `python dev/tornado/verify_tornado.py runs/tornadoCheck/22123e09-b383-4e5b-83b1-361674196c56`，无需重启。Pillow、NumPy 判图失败会传给 Gradle。

## 待办

按用户要求停在本支。仅预检，禁止自行合并或推送。[本支对 main](runs/tornado/preflight.log) 干净，主树两份设定改动无重叠。[同期预检](runs/tornado/conflicts.json) 分开列出已提交与未提交草稿。水蒸、物理障壁、水盾、强风和中级治愈相关分支仍会共改若干文件，以各分支届时实际状态为准。联调时保留所有新增书目与驱动入口，重新统计目录。初级与中级治愈须各自记住模式并与龙卷四档并存，起手用 v6，检查风系动作与咒文路由。主树未动，未进个人存档。未验真实公网多人、第三方天气模组或光影，重载核对了服务器序列化往返和实机落盘，未重启个人世界。

## 踩过的坑

- [独立服首轮](runs/tornado/games.log) 377/378。旧 PlayerSpellGameTests 手写 28 本漏掉新书，改由 SpellData 正式目录剔除测试两术，保留注册名、绑定、页签及顺序检查。[单场复验](runs/tornado/shelf-game.log)通过。[书架撤修](runs/tornado/proof.log)只撤目录读取即被快检定位，925 份输入还原。另加[环境场](runs/tornado/limits.log)等亮度实际达到 10 再验，不让未更新的光照放行。共 379 个不同场景分批通过。
- [独立服撤修](runs/tornado/weather-proof.log)只撤首次天气保护，验证覆盖及存档重载时原倒计时错误，恢复后通过。另有[六项源码与四组实拍反证](runs/tornado/withdraw.log)，保留检查单撤再还原。隔离目录 C:/Users/AZHI/mtr-tornado-proof-1231，生产树从未回退。
- [构建](runs/tornado/first-build.log)、[源码与 JAR 契约](runs/tornado/contract-jar.log)、[逐项对账](runs/tornado/audit.log)通过。单测[布局与模式 12](runs/tornado/layout.log)及其余 227 分开执行。[16 帧](runs/tornado/client.log)、[双语 36 组](runs/tornado/pages.log)、[十格](runs/tornado/bar.log)、[29 本封面](runs/tornado/coverpixels.log)、[59 组悬停](runs/tornado/hoverpixels.log)通过。正式包 404 类、234 资源与三套实机输出一致。
- D 盘余量较小，本树 build 是指向 C:/Users/AZHI/mtr-tornado-output-1231 的本机目录联接。[正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 `9dfcb184f4921c99094c80c9ae35e14c5b01f434e0e16794234cd80b2140a314`。证据只在本机 runs 目录，玩家说明里的实拍已入库。

---

# HANDOFF · 水矢 Water Arrow｜2026-12-31

## 当前状态

**feature/water-arrow 已完成，未合入 main，未推送。** 工作树 D:/Develop/mtr-water-arrow，产品提交 365f3e7c，基线 main@4b9f814b。仅作合并预检。用户确认的数值、双语原创咒文和灭火范围见 [RULES](RULES.md)。[正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [实机对照](docs/player-media/water-arrow.png) · [六帧现场](runs/arrow/contact-sheet.jpg) · [实测接触点](runs/waterArrowCheck/181abe3d-b3de-41f9-958f-cafbe0182e52/contacts.txt) · [证据索引](NOTES.md)

- [构建](runs/arrow/build.log)、[成品契约](runs/arrow/jar.log)、[239/239 单测和产物对账](runs/arrow/audit.log)通过。各实机运行的 393 个产品类和 229 份资源与 JAR 一致。无开发驱动或 GameTest 进入正式包。
- 独立服分批覆盖 384 个不同用例。[首轮](runs/arrow/games.log) 381/382，修正举盾事件预期，保留精确断言后[撤修](runs/arrow/shield-negative.log)仅此例报错，[还原](runs/arrow/shield-restored.log)水矢 6/6。后加[斜射、贴墙与同人切术](runs/arrow/two-more.log) 2/2。为避免重复，仅在隔离副本按测试命名空间筛选，筛选已还原。未在最终提交整批重跑。
- [真实客户端](runs/arrow/flight.log) 11 帧，[画面插值和轮廓](runs/arrow/frames-audit.log)通过。两术同位置各射正侧，按同一观测平面取帧。仅前排掠夺者损失 6，后排 0。玻璃板接触北面，完好且后方无伤。联机逻辑在本地集成服验证，本地客户端玩家正面盾耗 7 耐久、生命不降，转背受 6。未验公网、外置光影或第三方领地。
- [书页](runs/panelCheck/273421cb-1c50-4eab-a01b-fca54901e94f/PrimerScreen.png)和 [K 面板](runs/panelCheck/273421cb-1c50-4eab-a01b-fca54901e94f/MagicPanel.png)新术中英三档共 36 项，[五尺寸中英十格和 HUD](runs/arrow/panel2.log)、[29 封面](runs/arrow/cover-pixels.log)及 [59 悬停](runs/arrow/hover-pixels.log)均过。

## 已改文件

- [水矢实体](src/main/java/com/azhi/mushoku/magic/runtime/WaterArrowEntity.java)从右掌朝准星首触点飞行。与水弹共用 SpellProjectile 的最近实体求交、WaterImpact 和第一视角接掌。水弹的凝固熔岩规则保留在原实体。水矢忽略熔岩，仅熄灭直接命中的普通火、灵魂火和着火生物。
- [水矢网格](src/main/java/com/azhi/mushoku/client/vfx/WaterArrowMesh.java)负责聚水与箭形。Orbital Laser 的两处公式已在 [MIT 许可](src/main/resources/META-INF/licenses/orbital-laser.txt)注明来源。注册、结界、客户端咒文、双语单术教材、图标、介绍、悬停、十格和玩家说明均已接入。
- [实机驱动](dev/water-arrow/check.gradle)使用独立临时世界。运行 Wrapper 的 --offline --project-cache-dir .gradle/waterArrowCheck -I dev/water-arrow/check.gradle runClient。可用 python dev/water-arrow/verify.py runs/waterArrowCheck/实际运行目录 对已有画面检查，无需重开客户端。面板定向驱动支持 -PwaterArrowPages。
- [独立服场景](src/gameTest/java/com/azhi/mushoku/magic/runtime/WaterArrowGameTests.java)、结界穿行、[契约](tests/contracts.py)、面板与书架驱动已纳入。一级水术目前按冰击、水矢、水弹排列。单独授术使用 /mushoku spell learn @s water_water_arrow。

## 待办

用户未授权合并。当前 main 快照预检无冲突，主树既有种族与魔物设定改动未动。另有 14 支并行开发的本地工作树存在文本冲突，其中 10 支涉及 src，详见[逐文件三方比较](runs/arrow/conflicts.tsv)。该表取并行工作树当时的文件内容，包含未提交改动，不能代替未来合并目标的再检查。若安排集成，重点保留各术授术动作、同系翻页顺序、咒文清单、书架、悬停、快捷栏及相应实机入口。没有待定玩法。

## 踩过的坑

- 举盾成功仍触发一条 0 点的伤后事件。比较完整列表，玻璃为空，正盾为 0，背面或直接命中为 6。视线选点和掌心扫过的线段要分开。飞行取帧使用实际插值位移。
- 中文 320 宽「火。」孤行、旧的水弹前页断言、README 数量都已补齐并在隔离副本反证。见 [文案](runs/arrow/proof-orphan.log)、[翻页](runs/arrow/proof-page-negative.log)、[恢复](runs/arrow/proof-page-restored.log)。
- D 盘余量紧张，工作树的 build、.gradle、runs 是指向 C:/Users/AZHI/mtr-arrow-output-1231 的本机目录联接。runs/arrow 的日志在本工作树临时目录另存，备份见 C:/Users/AZHI/mtr-arrow-output-1231/evidence。其他分支从独立输出运行，避免读错工作树。下方为历史交接。

# HANDOFF · 水炮｜2026-12-31

## 当前状态

feature/water-cannon 位于 C:/Users/AZHI/mtr-water-cannon，基于 main@4b9f814b。水炮实现、检查和实机已完成。只读预检通过，不合并、不推送。

正式包 `build/libs/mushoku_tensei_reborn-0.1.0.jar` SHA-256 为 `1be71c1847fd58037ec8501193c83517ee698ca94c028a8d41f95cdcb04c356f`。本支当前改动仍是未提交工作区，保留给用户审阅。

## 已改文件

见 [水炮进度](NOTES.md)、[裁决](RULES.md)、[最终成品对账](runs/cannon/final-audit.log) 和 [JAR 契约](runs/cannon/final-contract-jar.log)。产品新增 WaterCannon 核心与实体、客户端水柱网格和着色器、术式与独立伤害类型、双语咒文、只读教材、插画、封面、K 面板详情、十格快捷栏与 HUD。水柱从掌前 32 格、直径 1、每刻 2 格，首个目标一次 14 点并强推约 4 格，撞块或目标产生威力 2 无火破块爆炸，木土玻璃可连续穿透，石头及以上停下，沿用水弹灭火与熔岩源凝固规则。

最终验证包括 Wrapper build、239 项单测、385/385 独立 GameTest、源码与正式 JAR 契约、36 组 K 详情、59 组悬停、29 本书架封面和实机 78df86ae。实机核对前后怪、墙后怪、高处目标，终点两端误差小于 0.002 格，伤害事件 1/0/1，每次 14 点。

## 待办

按 [本次规格](docs/specs/2026-12-31-water-cannon.md) 已完成实现、实机和冲突检查。隔离撤修红绿记录在 `runs/cannon/fast-proof.log` 与 `runs/cannon/withdrawal.log`，最终 JAR 与源码对账在 `runs/cannon/final-audit.log`，只读冲突预检在 `runs/cannon/preflight.log`。后续只等用户审阅，未经新指示不要合并或推送。

## 踩过的坑

主树设定资料有用户改动，勿覆盖。早期客户端 `a7ce2395` 曾复现固定汇聚点导致高处偏低，已由准星可见表面汇聚修复。最终客户端 `78df86ae` 通过，早期失败日志保留作反证。下文属原主线历史。

# HANDOFF · 水盾｜2026-12-31

## 当前状态

**已完成，未合并、未推送。** D:/Develop/mtr-water-shield 的 feature/water-shield 从本地 main@4b9f814b 建立，功能提交 a5d5ab30，交接取分支最新提交。按用户要求仅预检，不沿用旧合并授权。主树的种族和魔物设定修改原样保留。没有待裁决项。[进度](NOTES.md) · [规则](RULES.md) · [玩家介绍](README.md) · [实拍](docs/player-media/guide/water-shield.png)

[正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `9b826288f481615f7585f0d4a46a22bb8178e1ff3139dff1920d993990faca33`。临时世界中用 `/mushoku spell learn @s water_water_shield` 授术。初级 4 点，5/2/0.25 秒咏唱，0/0.2/0.5 秒冷却。站在有地面的地方朝来火方向按住 R。前方 2 格为最前端，7×4 空心前半球，背后敞开，固定 12 秒，双向挡火。专属咒文是用户选定的项目补写。未做越级注魔和龙息。

## 已改文件

- [规格](docs/specs/2026-12-31-water-shield.md)和[计划](docs/plans/2026-12-31-water-shield.md)与裁决一致。[几何](src/main/java/com/azhi/mushoku/magic/core/WaterShield.java)共用视线、变径球弹与宽刃检测。[运行实体](src/main/java/com/azhi/mushoku/magic/runtime/WaterShieldEntity.java)锚定地面并同步方向、出生时间、命中时间及相对命中点。无物理挡路、无水方块、无新增存档。七种火术在原有结算路径上处理接触和遮挡，灼热手自暖保留，外送热量、化雪也受遮挡。
- [客户端](src/main/java/com/azhi/mushoku/client/vfx/ClientWaterShield.java)共用掌心与场地水面。world-space 曲面和泡沫参考用户两段 WebP，MIT 改编自 orbital-laser@bd5351c9 的 mod/shaders/tsunami.wgsl，许可已随包。书架按冰击、水盾、水弹排序。正式术式、书、双语咒文各 29 份。同步 K、悬停、掌前浮字、十格与 HUD。
- 分批验收只复测变更项。[243 项 JUnit](runs/ws/unit.log)后增相切，最终[水盾 6 项](runs/ws/tangent-fixed.log)通过，共 244 项不同测试。[独立服 384/384](runs/ws/games.log)后[定向追加 3/3](runs/ws/extra.log)，共 387 场，其中[水盾 12 场](src/gameTest/java/com/azhi/mushoku/magic/runtime/WaterShieldGameTests.java)。使用 Wrapper [构建和资源校验](runs/ws/final-build.log)，已单测故构建使用 -x test。另验[源码和 JAR 契约](runs/ws/jar.log)、[逐项对账](runs/ws/final-audit.log)。
- [施法和 HUD](runs/ws/client2.log)共 19 帧，[原始样本](runs/waterShieldCheck/a0403904-8538-4e8a-b6f8-302d4128d236/samples.txt)含选术、移动、取消、第一与第三人称、外侧、重入、遮挡、接火、退场、冷却、魔力 12→8→4。实机与补测包仅缺最后的两条缩短提示，最终[中英 36 组介绍](runs/ws/pages3.log)与正式包 625 项完全一致。[无悬停书架](runs/ws/covers-pixels.log)29 本，另跑[逐格悬停](runs/ws/hover-pixels.log)59 张。实机命令见 AGENTS。

## 待办

本轮不再集成。与 main 的只读预览无冲突，合并预览树与本支完全一致。[最终冲突清单](runs/ws/final-preview.log)记录相同基线的同期分支及预检当时的提交。若用户以后授权集成，要保留每支新增术、咒文分组、教材排序、无伤害豁免、图标和驱动参数，按合并后实际目录重算数量。勿用某一支整份覆盖。未进个人存档，未测公网双端、其他保护模组或外置光影。

## 踩过的坑

- 水盾是球面，前壁离施放者 2 格，球心在身后 1.5 格、离地 0.5 格。后方开口没有封口平面。只查射线近根会漏掉从里面朝外的火术。相切时有限步长无法收敛，[单撤后 0.5 对 Infinity](runs/ws/withdraw.log)，恢复通过。火球错过 0.001 格应通过。
- 狱炎先以水面时间限制熔地，再结算更早命中，最后于终爆前熄灭。单撤熄灭分支后[隔离服](runs/ws/flame-withdraw.log)收到真实爆炸事件，[还原 1/1](runs/ws/flame-restore.log)。冰霜击也调用 FlameExplosion，只在两枚火术上应用水幕地形遮挡。
- [旧悬停](runs/ws/hover.log)误要求伤害红字，更新 Java 与 Python 两处。[8 项单撤](runs/ws/proof.log)分别拦截后已恢复。初次驱动拍完时判图脚本还未接齐，最终已让 Gradle 传回失败。[隔离移除脚本及替换 4 组帧](runs/ws/pixel-proof.log)逐一失败，恢复通过。中英初稿末行过短，水盾专用分页验证读取实测行，旧样本报[中文](runs/ws/pages-red-zh.log)及[英文](runs/ws/pages-red-en.log)，最终通过。

---

# HANDOFF · 水蒸｜2026-12-31

## 当前状态

**feature/water-splash 已交付，未合并、未推送。** 独立工作树 D:/Develop/mtr-water-splash，基于本地 main@4b9f814b。功能 bdc29a60，重进和旁观实测 00dd15b3。当前 main 可干净接收本支，主树两处设定资料编辑与本支不重叠。勿用下方历史任务的合并授权。

[正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [玩家说明](README.md) · [水蒸九帧](runs/splash/preview.png) · [旁观八帧](runs/splash/observer.png) · [最终冲突清单](runs/splash/preflight.log) · [规则](RULES.md)

- 水中级 `water_splash`，消耗 12。完整、截短、无咏唱用时 8、3、0.3 秒，冷却 0.5、0.5、1 秒。中英只采用设定中公开的截短咒文，完整档同文变速。K 与书页按既定规则固定显示完整时间，悬停列三档，十格 HUD 沿用技能图标和冷却。
- `K` 装栏。按住 `R` 瞄准 32 格内的地面或实体，半径 6 格内可见生物和其他玩家获得 24 秒水膜，重施刷新。实墙挡水，落空不扣魔，无直接伤害，不造水。施术者、旁观者、盔甲架、掉落物和弹射物不附膜。
- `V` 换冰结领域，湿身目标所在列提前到第一轮，干目标按原速度。能挖开或融冰救人，原排期不回填。冰击或冰霜刃对湿身目标的正常伤害被接受后额外定身 40 刻，不附加伤害，水膜先结束也不提前解开定身。
- [构建](runs/splash/release.log)、[源码与包契约](runs/splash/contract-jar.log)及 [238 项单测](runs/splash/release-audit.log)通过。独立服[初轮 383 项](runs/splash/games.log)过 382，唯一失败是禁 AI 村民的移动探针。改为真实位移后[定向 8/8](runs/splash/timed.log)，合计覆盖 383 个不同场景，未重跑未改的其余场。正式包 SHA-256 为 `96a41ce9b46f70c980d10ab0c4f2591269a0a94ead6a8c9382f4339713fada6b`。
- [三术双语 108 组 K 与书页](runs/splash/pages-final.log)、[29 个封面](runs/splash/shelf-pixels.log)、[59 张悬停](runs/splash/hover-pixels.log)、[同帧 HUD 与特效](runs/splash/client-hud.log)、[生存受术](runs/splash/live2.log)、[重进](runs/splash/reentry-two-clocks.log)和[旁观](runs/splash/observer-restored.log)通过。最终水蒸、书架、重进、旁观实机的 399 类与 232 资源匹配正式包。面板样本仅早于一处水浪渲染调整，介绍、图标与 HUD 未变。[补测对账](runs/splash/handoff-audit.log)。

## 已改文件

- [服务端选点](src/main/java/com/azhi/mushoku/magic/runtime/WaterSplashCast.java)、[水膜与定身](src/main/java/com/azhi/mushoku/magic/runtime/WaterFilm.java)、[领域排期](src/main/java/com/azhi/mushoku/magic/runtime/IcicleFieldCast.java)、IceSmashEntity、IcicleEdgeEntity。一次性 `splash_burst` 与两个同步存档附件分离，追踪不重播，双端同版。
- [水浪与水膜](src/main/java/com/azhi/mushoku/client/vfx/ClientWaterSplash.java)、SplashMesh、water_splash 着色器、霜边、K、读物、双语介绍、图标、封面及施法表。参考 WebP 现位于 D:/BlockbenchAssets/magic_animate_effect/done/，91 帧，3.83 秒。[原动画抽帧](runs/splash/ref.jpg)。适配 orbital-laser@bd5351c 的浪形和泡沫，[许可证](src/main/resources/META-INF/licenses/orbital-laser.txt)已随包保留。
- [契约](tests/contracts.py)、[GameTest](src/gameTest/java/com/azhi/mushoku/magic/runtime/WaterSplashGameTests.java)、[实机入口](dev/splash/check.gradle)，命令在 [AGENTS](AGENTS.md)。原始施法实拍目录 `runs/splashCheck/c6a13e59-5c6b-4f2e-b8bb-8ad60542ab14`，重进副本 `runs/splashReturn/b077e7c7-29a0-4543-864a-8d806f1e8014`，旁观通过目录 `runs/splashObserver/16bebc11-09da-4804-a544-b94a3d268644`。runs 和 build 为本机证据。

## 待办

本支无待做功能或待裁决项。只报告冲突，等待用户另行授权。没有运行其他分支的组合版本。未进个人世界，未验独立公网多客户端、第三方领地与外置光影。

- 同期五支均须人工整合记录、面板驱动与教材数值检查。水盾与本支同改 ChantResources 的咏文校验，须保留两术各自组数。强风与本支同改 ClientWater.live，须同时计入两术。逐支路径、提交和未提交快照见[只读预检](runs/splash/preflight.log)，其他工作树仍会变动。合入多支时按实际注册重算术数、书目与未来清单，不能沿用各自的 29 项。
- 物理障壁的 `breaksShield` 用非零瞄准射程识别中级攻击。水蒸是无伤辅助术，因封锁结界的高阶数据包兼容而登记了 32 格。直接拼接可能误破物理障壁。后续集成须区分瞄准与攻击资格，按该支规则验证水蒸不破障，保留王级封锁结界判定。水蒸服务端及客户端的扩散射线也需区分物理障壁与实墙。与水盾同用时检查准星经过无碰撞水幕的定位实体是否误锁。以上仅是集成风险。

## 踩过的坑

- [介绍撤修](runs/splash/intro-final-proof.log)分别命中 22、30、24 字行宽。[快速撤修](runs/splash/fast-proof.log)覆盖两术命中接线、模拟施法者权限、真实移动探针。[独立服单撤](runs/splash/proof-audit.log)分别检出定身滑移和挖开后回填，均按字节恢复通过。
- [首轮重进](runs/splash/reentry.log)只看客户端会误报早一刻。服务器第 360 刻附膜，839 仍湿、840 已干，客户端本地 839 收到解除时服务器已到 840。三名村民重进时可见附膜，后因领域冻伤死亡。完整到期边界取自玩家。重进后 0 个泼水包，过期定身未恢复，退出后存档无残留。[撤掉双时钟判断](runs/splash/clock-proof.log)实拍与单测均失败，恢复后通过。
- 首次旁观传送后[关服卡在区块卸载](runs/splash/observer-threads2.log)，已结束该次临时客户端。测试只强加载场地，禁止旁观者生成远处区块。[撤回禁止生成](runs/splash/observer-removed.log)时新断言在传送前报错，恢复后首轮 81 人全部冻住，64+17 列无重复，三维度保存与 Gradle 退出均通过。
- 临时 Git 索引不能用于枚举其他树的在改文件。[隔离反证](runs/splash/index-proof.log)误报 902 对 2，恢复原工作树索引后匹配。预检用临时对象目录和索引，不改真实分支或其他工作树。

---

# HANDOFF · 水瀑 Waterfall｜2026-12-31

## 当前状态

本地工作树 `C:/Users/AZHI/mtr-waterfall`，分支 `feature/waterfall`，基线 `main@4b9f814b`。功能与检查提交 `2848fb21`，共 47 条路径，含 19 份新增。**只交付分支，不合并、不推送。** 本术的玩法与两档中英原创咒文已经确认，见 [RULES 首段](RULES.md) 和 [规格](docs/specs/2026-12-31-waterfall.md)。进度按时间正序记在 [NOTES](NOTES.md) 第一段，以下主线历史不代表本次验收。

- [玩家说明与指令](README.md) · [实机六格图](docs/player-media/guide/waterfall.png) · [本机正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar)。SHA-256 为 `c60cd3a09d280d064dd4bfee3fb94d37aa543e88cfe6c275b3b620580acbc6b9`。构建物和 runs 下证据仅在本工作树保留。
- 29 门术、29 本只读书，水系 11 门。指令授术，水瀑能单独施放。耗魔 12，咏唱 160 / 60 / 6 刻，冷却 10 / 10 / 20 刻。完整和截短各用一份项目原创双语咒文，无咏唱不显字。浓雾与水流原规则不变。
- [构建与运行资源](runs/wf/release.log)、[240/240 单测和成品对账](runs/wf/audit.log)、[当时的源码与包契约](runs/wf/jar.log)通过。[独立服首轮](runs/wf/games.log) 380/381，瞄空场地修正后[定向 1/1](runs/wf/sky-proof.log)，另补池面末格[定向 1/1](runs/wf/sheet-proof.log)。分批验收，没有把首轮记为最终版整服全绿。
- [中英 36 组](runs/wf/unsplit-client.log)含书页与 K 面板、三宽度、三种熟练度、改键、十格及 HUD。介绍按现有格式固定列完整时间，悬停列三档。[悬停 59 张](runs/wf/hover-pixels.log)和[无悬停 29 本封面](runs/wf/covers-pixels.log)通过。[版本对应](runs/wf/lineage.log)列明旧界面实机与成品仅差 4 个水路和表现类，最终池岸客户端与末格定向服各对齐成品 399 类、230 资源。
- 临时生存世界 `bc78a17e` 以 R [施放五次](runs/wf/live.log)，魔力 100 → 40。高台、台阶、原有池旁和错时双口均在第 479 刻供水、第 480 刻关口，下游仍湿。[原盘重进](runs/wf/reopen.log)时两口年龄 425 / 154，第 1622、1893 刻先后停水。第 1948 刻记录全空，原 28 格水源仍在。[首次时钟](runs/waterfallCheck/bc78a17e-ebd4-45dd-a778-33caa063c69e/server.txt) · [重进时钟](runs/waterfallCheck/bc78a17e-ebd4-45dd-a778-33caa063c69e/reopen-server.txt) · [12 帧和 HUD](runs/wf/pixels.log)。
- [池岸专项](runs/wf/bank.log) `55327e03` 验证水流到原池水面、110 格落差下方可见水束、熔岩源保留。施法者进水后[灭火并被轻推](runs/waterfallCheck/55327e03-3a1f-4f84-bc63-31bb72ef06ad/server.txt)。[专项判图](runs/wf/bank-pixels.log)通过。README 第三格来自该专项，其余五格来自上一个存档。

## 已改文件

- [核心](src/main/java/com/azhi/mushoku/magic/core/Waterfall.java)控制期限、射程与泡沫。[服务端](src/main/java/com/azhi/mushoku/magic/runtime/Waterfalls.java)按发动时 32 格内命中面外相邻格开口，落空和超热维度不扣魔、不计次。每口按维度存位置、发动刻和施法者，[水路](src/main/java/com/azhi/mushoku/magic/runtime/WaterfallFlow.java)仅读地形，下落优先、每层沿路径 7 格、遇墙绕流、入池止于水面、触熔岩蒸发。每格按传播延时退水。只经保护事件扑灭火块，无直接伤害。
- [同步](src/main/java/com/azhi/mushoku/magic/runtime/WaterfallView.java)按整段水路通知附近玩家，以服务端原刻重建。[客户端](src/main/java/com/azhi/mushoku/client/vfx/ClientWaterfall.java)绘掌前小瀑、固定翻浪、水束、泡沫和地表水。[原 MIT 许可与适配说明](src/main/resources/META-INF/licenses/orbital-laser.txt)保留 orbital-laser 的 ts_puff / ts_boil 来源。
- [术式数据](src/main/resources/data/mushoku_tensei_reborn/spell/water_waterfall.json)、效果分发、书目、两档咒文、语言、独立插画与封面、书页和面板共用入口已接入。[单测](src/test/java/com/azhi/mushoku/magic/core/WaterfallTest.java)、[六项水瀑 GameTest](src/gameTest/java/com/azhi/mushoku/magic/runtime/WaterfallGameTests.java)、[契约](tests/contracts.py)及 [dev/waterfall](dev/waterfall/) 随分支保留。实机命令见 [AGENTS](AGENTS.md)。

## 待办

水瀑本支开发及专项验收已完。只读预检显示，对本地 main@4b9f814b 无冲突，主树未提交的种族、魔物设定均不与本支重叠。本次不处理其他分支。详见[逐支冲突表](runs/wf/conflicts.md)、[交付快照](runs/wf/preflight.log)及[原始工作区快照](runs/wf/preview.log)，预检包含暂存、未暂存和未跟踪内容。

功能提交预检时，同期 14 支里有 10 支涉及产品冲突，另 4 支只涉及检查和文档。去重后有 7 条产品路径、8 条检查路径及 5 条文档路径。水瀑新增文件没有同名冲突。重点查看 ChantResources、ClientChant、BookEffects、Confinement、SpellEffects、ModItems 和 orbital-laser 许可说明。还需留意书目数量、顺序、独立短咒以及十格和悬停驱动。其他工作树仍可能更新，后续如获授权集成，按新变化复核。

未进入个人存档，未测公网多人、独立旁观端、第三方保护模组或外置光影。保护否决使用本地 NeoForge 事件。已验且未变的内容不重复跑。没有待选的玩法或咒文。

## 踩过的坑

- [供水边界](runs/wf/boundary-proof.log)将 `<` 单撤为 `<=` 会在第 480 刻多供一次。实机观察晚一刻，须取存档的发动刻。[两次隔离撤回](runs/wf/regress.log)分别抓到误用观察刻和渲染漏末格。
- [瞄空测试](runs/wf/sky-proof.log)要打开 skyAccess，否则夹具隐形屏障构成真实命中。[末格反证](runs/wf/sheet-proof.log)只撤水面分类，服务端准确报断流，恢复后通过。两项都保留原断言。
- [中文排版](runs/wf/ui-proof.log)撤掉「24秒」连写会在 640 宽书页拆行。实机按实际分行检查。[错图反证](runs/wf/pixel-proof.log)专门覆盖池岸末格和旧口已退。[末步回放](runs/wf/bridge.log)用原图和替换图直接执行 Gradle 判图步骤，[单撤日志修复](runs/wf/bridge-proof.log)能拦住只报退出码的旧驱动。未以回放冒充重新启动游戏。
- [高落差单撤](runs/wf/tall-proof.log)只回退服务端发包范围到口周围 96 格，客户端仍能验到池岸白沫，但 110 格高差水柱为 0 像素。快速检查和[隔离实机](runs/wf/tall-withdrawn.log)均命中。恢复原字节后定向契约与[同场实机](runs/wf/tall-restored.log)均通过，水柱 5176 像素，产品与正式包无差异。
- 不用旧的 `runs/wf/preflight.py` 单查 HEAD。[快照脚本](runs/wf/snapshot.py)单独使用临时索引和对象目录。保留状态核对，隔离撤掉未跟踪文件的纳入逻辑后，[本树和同期树各明确报漏项](runs/wf/proof-snapshot.log)，恢复原字节后均通过。

---

## 以下为基线历史

# HANDOFF · 强风 Wind Blast｜2026-12-31

## 当前状态

**已完成，未合并、未推送。** D:/Develop/mtr-wind-blast 的 feature/wind-blast 基于本地 main@4b9f814b。功能提交 12575286，交接取本支最新提交。无待裁决。主树种族、魔物两份设定原有改动未动。

[说明及按键](README.md) · [实拍四格](docs/player-media/guide/wind-blast.png) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [构建与实机对账](runs/wind/audit.log) · [最后预检](runs/wind/final-preview.log)

- 强风平地实移 7.996 格，直上 8.003 格，原高落地 20 血，低 6 格落地 17 血，玻璃挡停。空中重施按最新起点，16 格高台起飞后从 9.544 格处再起飞至 17.547 格，落地 13 血。跟踪旁观另一名测试玩家实移 8.000 格，拍到侧向风带并清场。
- [日常契约](runs/wind/contracts.log)、[成品契约](runs/wind/jar.log)、[构建](runs/wind/release.log)通过。先测 5 项 PanelLayoutTest，随后 build 用本地 runs/wind/remaining.gradle 排除已测的 5 项，总计 242 项。独立 [381 场](runs/wind/games1.log)及后来新增的[结界中断单场](runs/wind/abort-green.log)通过。JAR 与最后一轮实机共 397 个产品类、229 份资源逐字节一致。SHA-256 为 d9738bb64752fe4bdb8d61dd928542516ad9eb480fe53d08c0a57755f280b52a。
- [双语 36 组 K 和书页](runs/wind/pages.log)含三档、改键、三种宽度及独立图标和冷却。[双语悬停 59 张](runs/wind/hover-pixels.log)含生存背包，[29 本无悬停书架](runs/wind/cover-pixels.log)逐格对照成品。面板实拍后仅悬停多出最近起点一行，单独由悬停实机覆盖。未验公网多人、高延迟或第三方光影，未进个人世界。

## 已改文件

- [WindBlast](src/main/java/com/azhi/mushoku/magic/core/WindBlast.java)按地面阻力与瞄准角度确定一次推力，游戏负责运动和碰撞。[WindBlastCast](src/main/java/com/azhi/mushoku/magic/runtime/WindBlastCast.java)只作用于施法者，成功才重置坠距并替换起点。着地交给原版的距离不超过起点至落地的正落差。低顶、平移与重施不累加免摔。死亡、换维度、退出清理。骑乘和冰封不能借强风移动。
- [WindGust](src/main/java/com/azhi/mushoku/magic/runtime/WindGust.java)单向发送发动位置与准星方向。双端同版，起手协议 v5 不改。[客户端](src/main/java/com/azhi/mushoku/client/vfx/ClientWindBlast.java)使用 orbital-laser@bd5351c 的 MIT 风速积分和角速度，保留许可。三术共用掌风，只有强风在背后拉出尾迹。原创咒文见[资源](src/main/resources/assets/mushoku_tensei_reborn/chant/wind_wind_blast.json)，风书排在真空波和爆音冲击波之间。
- [单测](src/test/java/com/azhi/mushoku/magic/core/WindBlastTest.java)、[独立服](src/gameTest/java/com/azhi/mushoku/magic/runtime/WindBlastGameTests.java)、[契约](tests/contracts.py)及[实机入口](dev/wind-blast/check.gradle)均已提交。版本与数值见[规则](RULES.md)，决策和失败过程见[进度](NOTES.md)。

## 待办

没有待补功能。**禁止自行合并。** 与本地 main 无冲突。同期五支逐一预览有文本冲突，未做任何集成。各支快照和路径取[最后清单](runs/wind/peers.json)，合并如另获授权，应保留以下行为。

- 中级治愈、物理障壁、龙卷都与强风在 ChantResources 相邻。强风单独入列表，三行 160 刻，截短保留末句。龙卷另与 ClientChant 和创造页用例重叠，保留强风独立收臂和风书顺序。
- 物理障壁的 Confinement 分拆破界判断时保留强风的非攻击排除，不能因风系或提级让它破界。水蒸的 ClientWater 存活预算需同时累加 ClientWindBlast.live() 和水蒸。水盾与龙卷需汇总契约，保留所有术式。
- 另有文档、dev/panel/check.gradle、悬停采样与颜色检查等重叠。以合入时的正式目录重算书数和未来清单。强风悬停显示两个 8 和最新发动处，不应出现伤害色。

## 踩过的坑

- 只在离场时撤掉前一发保护，通用 abortAll 也用于新咏唱中途被封锁。[隔离单撤](runs/wind/proof.log)提前清理、保留首次起点、固定免 8 格都命中目标失败，逐一恢复通过。[五组快检](runs/wind/fast.log)和[五组替帧](runs/wind/frames.log)同样留有失败和恢复记录。临时副本与运行记录不入包。
- 生存首轮 [389c7a2f](runs/windBlastCheck/389c7a2f-3065-4650-8c4b-09c22f5359f7/samples.txt)前四发有效。救坠传送前后持续仰视会让客户端省略转头，服务端实际平冲。现传送前回正、重新仰视并断言服务器方向。定向首轮又误查已跳过的落差，现限定到完整流程。仅补验救坠和旁观，[602208af](runs/windBlastCheck/602208af-eb68-416f-a4ff-a869de52d95a/result.txt)通过。前半段看 [frames.log](runs/wind/frames.log)，后半段看 [flight.log](runs/wind/flight.log) 与[轨迹](runs/wind/track.log)。没有将失败的首轮算作整体通过。
- 后续只验救坠及旁观可用 `.\gradlew.bat --offline --project-cache-dir .gradle/windBlastCheck -I dev/wind-blast/check.gradle -PfollowUp runClient`，去掉该选项即完整流程。Pillow、NumPy 用于实拍判图。D 盘紧张，本树忽略的 build 是指向 C:/Users/AZHI/mtr-wind-build 的独占目录联接。链接和本机日志随工作树保留，其他树自行用 Wrapper 构建。

---

# HANDOFF · 沙暴和冰霜刃集成｜2026-12-31

## 当前状态

**两支已合入本地 main，未推送。** 由 bfcbb31c [快进至 e0087104](runs/pair-1231/fast-forward.log)，之后只更新交接。沙暴纯沙尘和冰霜刃连续破块均按[最新裁决](RULES.md)生效。没有待裁决项。

[正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 的 SHA-256 为 `a82a1da6e9856437538e82e8a488269f1a8ad8df83422222610b2c4f570d8d04`。由主树用 Wrapper [重新生成三套参数](runs/pair-1231/main-release.log)，[构建和运行资源](runs/pair-1231/main-build.log)、[源码与包契约](runs/pair-1231/main-jar.log)、[238/238 单测和逐项对账](runs/pair-1231/main-audit.log)、[独立 GameTest 375/375](runs/pair-1231/main-games.log)全部通过。[临时专用服](runs/pair-1231/main-jar-server.log)仅从正式包加载本模组，核对魔力、熟练度和授术命令后正常退出。28 门术、28 本教材，起手协议 v5，双端同版。

[六张实拍](runs/pair-1231/pair-client.png) · [沙暴 18 帧](runs/pair-1231/sand.c.log) · [冰刃切墙、15 份桦木板和正侧旋转 24/20 帧](runs/pair-1231/edge.c.log) · [双语五尺寸及十格 HUD](runs/pair-1231/panel.c.log) · [1008 组介绍](runs/pair-1231/pages.c.log) · [57 个悬停样本](runs/pair-1231/hover.c-pixels.log) · [28 本书架](runs/pair-1231/covers.c-pixels.log)。沿用[候选树实测](runs/pair-1231/candidate-audit.log)，四套驱动与候选包 389 类、224 资源逐字节一致。主树仅 12 份文本换行不同，未重复启动相同客户端。

## 已改文件

- 沙暴 `fix/sandstorm-dust@123919ec` 经 45f8c215 合入。掌前与场地共用连续沙尘，去掉方片、圆粒和线条。咏唱、耗魔、时长、露天伤害和屋顶保护不变。4f323669 让 [契约](tests/contracts.py) 分别检查顶点及片元两阶段参数和掌前投影，冰霜刃的 [runClient](dev/edge/check.gradle) 也会报告判图失败。
- 冰霜刃 `fix/icicle-edge-survival@6e4052d8` 经 d4c9d940 合入。按生存徒手采收连续切割，不限层数。d5451191 让[冰刃](src/main/java/com/azhi/mushoku/magic/runtime/IcicleEdgeEntity.java)在玻璃板碎裂后重算栏杆停点，d77b3b4c 按同一接触距离先检查全部保护。任一处否决则同面全留。e17b4935 同步 [裁决](RULES.md) 与 [玩家说明](README.md)。
- [独立服回归](src/gameTest/java/com/azhi/mushoku/magic/runtime/IcicleEdgeGameTests.java)覆盖铁栏杆、两端镜像保护和前后排。[同人同墙三术](src/gameTest/java/com/azhi/mushoku/magic/runtime/MergedSpellBookGameTests.java)验证沙暴锚点不动、爆音冲击波破三排、补墙后冰刃破五排再遇石停，魔力 120 → 13。
- a058950e 和 1e4918ba 只调整[水弹测试](src/gameTest/java/com/azhi/mushoku/magic/runtime/PlayerSpellGameTests.java)及验证。命中、盾牌和落空使用覆盖整段弹道的模板，核对目标索引、掌心出发的真实距离与端点。在 [AGENTS](AGENTS.md) 登记日常契约与实机入口。本机 `D:/Skill/skills/merge-branch-runtime-repair` 已更新，[格式与 24 处链接](runs/pair-1231/skillcheck.log)通过。

## 待办

本批无待合并内容或玩法裁决。未推送，未进入个人世界，未验公网多人、第三方领地模组和外置光影。六组实机在本机候选工作树 `C:/Users/AZHI/mtr-pair-1231` 的临时目录运行，见[样本路径](runs/pair-1231/sessions.jsonl)。下方原始交接只代表各支交付当时，原始相对路径对应各自工作树。

## 踩过的坑

- [预览](runs/pair-1231/preview.log)两支分别对 main 干净，叠加时只冲突 NOTES、RULES、HANDOFF。[逐支对账](runs/pair-1231/pre-main.log)保留 20 条独立改动及双方新记录，README 和 tests/contracts.py 均自动合并。
- [隔离撤修](runs/pair-1231/edge-proof.log)保留检查。只撤栏杆复查会让停点从 5.9375 提前到 5.5，漏切侧翼木板。只撤整面预检会切掉受保护刃尖对面的木板。契约和服务端各退出 1，字节还原后退出 0。旧水弹模板单撤也触发服务端越界断言。三次各只失败目标场，恢复后均过 375 项。
- [首轮撤修](runs/pair-1231/edge-proof-first.log)还遇到水弹猪未命中。小模板只有 224/256 种偏移能保证目标区块运行。[命中及盾牌分别撤回模板](runs/pair-1231/lane-proof.log)时日常契约精确报告对应场地，起点、目标、端点为 256、224、0。每次恢复 902 份输入后均通过。检查水平覆盖与高度要分开。
- [着色器和实拍反证](runs/pair-1231/fast-proof.log)分别只撤顶点、参数宽度、判图接线时契约退出 1。单换破墙后截图，中央露石仅 8/1568，Gradle 退出 1，恢复 1373/1568 后通过。以上为反证样本，最终实拍露石 1288/1568。

---

# HANDOFF · 沙暴纯沙尘｜2026-12-31

## 当前状态

**本支已完成，未合并、未推送。** 工作树 `D:/Develop/mtr-sandstorm-dust`，独立分支 `fix/sandstorm-dust` 从本地 `main@bfcbb31c` 建立。功能和防回退提交 `691a2bb8`，取分支最新提交含三账。用户本轮决定覆盖历史「去线」中保留圆粒的要求。无待裁决玩法。

[新旧实拍对照](runs/dust/comparison.png) · [仰俯视角](runs/dust/angles.png) · [介绍图](docs/player-media/guide/sandstorm.png) · [本支成品](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [冲突预检](runs/dust/preflight.log)

## 已改文件

- `ClientSandstorm.java` 删去 96 个手部方片。第一人称按镜头向上托起，第三人称沿用手掌位置，和场地一起按距离合成。咏唱只提交画面，不会创建场地、风声或伤害。
- `sandstorm.fsh` 删除附加五层圆粒。两处共用流动噪声、色彩、光学厚度和场景深度，掌前收成软边云团。`sandstorm.json` 与 `.vsh` 同步三分量形状参数，仅在掌前限制着色范围。保留深度遮挡、渐隐、场地扩张。README 已同步新手势和[四幅实拍](runs/dust/guide.log)。
- `tests/contracts.py` 检查共用材质、方片、圆点、线条、着色器参数和验收接线。`dev/sandstorm/` 增加正面、流动和俯仰样本，自动将像素失败反馈给 Gradle。再查现有样本可用 `python dev/sandstorm/verify_sandstorm.py runs/sandstormCheck/ae8cc7a0-986f-4f1f-b268-0d8f3bd56bec`，需要 Pillow、NumPy。
- [实机](runs/dust/client-hud.log)和[取帧记录](runs/sandstormCheck/ae8cc7a0-986f-4f1f-b268-0d8f3bd56bec/samples.txt)共 18 帧，含仰俯 70°、取消、露天两击、屋顶、退场和旁观。五个沙尘区未检出高反差点，手部有流动，六帧咏唱游标递进，冷却像素 136→96→0。
- [构建](runs/dust/release.log)、[源码与成品契约](runs/dust/jar.log)、[成品核对](runs/dust/audit.log)通过。SHA-256 `164f364a3e8a2f205d958d08eb2a100d0d12b93f7b774a3a72f537b69ce88720`，390 个类、225 个资源与最终实机一致。未改服务端、魔术数据、咒文、网络、书、K 面板和 HUD 控件。沿用主线相同输入的 239 项单测、366 项独立服、36 组中英介绍和 2 组悬停。

## 待办

按本次指示停在独立分支。不要自动合并、推送或重复集成 `fix/sandstorm-vfx` 旧草稿。[最终预检](runs/dust/preflight.log)以同期 `fix/icicle-edge-survival@6e4052d8` 为准，README 和契约可自动合并，NOTES、RULES、HANDOFF 顶部需人工保留双方记录。[早期与历史草稿快照](runs/dust/concurrent.log)中旧沙暴的 ClientSandstorm.java、sandstorm.fsh 和 tests/contracts.py 都有冲突。主线或其他工作树变化后按新差异判断。未进个人世界，未验公网多人或外置光影。

## 踩过的坑

- 上一轮检查要求圆点和方片存在，已随用户改判撤换。[隔离撤修](runs/dust/withdraw.log)只恢复旧掌前、旧圆点、旧参数或旧检查接线时分别失败，还原均通过。另有 9 组错误截图命中，453 份输入及全部原图还原。
- 第一版低手势时沙尘在咏唱条下方露出，已按镜头和手势补偿。首版 16 帧仅作反例。客户端离线资料查询超时未影响临时世界运行。
- 末次客户端启动时自动判图接线尚未写入。之后取实际 `runClient` 末步[离线重放](runs/dust/hook.log)，单换旧内部帧检出 1377 个异常像素并退出 1，原样恢复后 18 帧退出 0。重放副本已移至 `runs/dust/` 同名目录，实机证据用上方指定目录。临时对账误读旧风术死亡键与英文软换行的情况见 [NOTES](NOTES.md)。
# HANDOFF · 冰霜刃连续破块｜2026-12-31

## 当前状态

独立工作树 D:/Develop/mtr-edge-survival，分支 **fix/icicle-edge-survival**，从本地 main@bfcbb31c 建立。玩法、实机图和检查提交 0000e634，交接请取本支最新提交。**未合并、未推送。** 本支 [进度](NOTES.md) 与 [用户裁决](RULES.md) 在各文件顶部。下方历史数字只代表原工作树。

- 用户选择沿用爆音冲击波的空手采收标准。冰刃在射程内连续切开木、土、玻璃等，掉落用空手表。石材、矿石、黑曜石、容器和受保护方块挡住任一处时整刃碎裂。保留宽 5、射程 32、每秒 32 格、单目标一次 11 点、耗魔 12。阵外穿界及眼位准星方向不变。
- [源码契约](runs/edge-survival/contracts.log)、[单测 8 项及独立服 21 项](runs/edge-survival/edge-tests.log)、[射程端点 1 项](runs/edge-survival/range.log)、[完整 GameTest 源集编译](runs/edge-survival/full-compile.log)、[构建和运行资源](runs/edge-survival/release.log)、[成品契约](runs/edge-survival/jar.log)通过。[发行包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `7bcee6aeb232433b049404dfe32759365c5f0413f42b1e218aa50fb26ff39500`。388 类、224 资源与两套客户端和恢复后的独立服[逐项一致](runs/edge-survival/audit.log)。
- [36 组中英 K 与教材](runs/edge-survival/pages.log)含三档、改键和三种宽度。[临时生存客户端](runs/edge-survival/edge-client.log)切穿五排，15 份桦木掉落，魔力 100→88。[选术、图标、冷却、碎裂和清理](runs/edge-survival/pixels.log)通过。[墙面前中后](runs/edge-survival/wall.png) · [新介绍图](docs/player-media/guide/icicle-edge.png)。悬停四项未改，沿用已核对同输入的主线双语实拍。本轮未重跑无关测试。

## 已改文件

- `IcicleEdgeEntity` 按实际接触距离处理，逐格检查徒手采收、边界、权限与事件。火把等没有碰撞体的方块按选取轮廓判断，保留水源。删除 `IcicleEdge` 后排几何和 `icicle_edge_cuttable.json`，不影响风术的三层限制。中英介绍、README、[规格](docs/specs/2026-12-31-icicle-edge-survival.md)和[计划](docs/plans/2026-12-31-icicle-edge-survival.md)同步。
- `IcicleEdgeTest`、`IcicleEdgeGameTests`、`tests/contracts.py` 和 `dev/edge` 保留防回退检查。新版实机只用临时世界。若后续确有改动，用 `.\gradlew.bat --offline --project-cache-dir .gradle/edgeCheck -I dev/edge/check.gradle runClient`，再用 `python dev/edge/verify_frames.py runs/edgeCheck/<本次目录>` 查同组截图。仅更新介绍时使用 `dev/panel/check.gradle` 和 `-PedgePages`。

## 待办

[主线只读预检](runs/edge-survival/preflight.log)以本分支最终提交为准，main@bfcbb31c 是本支直接基线，无合并冲突。[同期沙暴工作树](runs/edge-survival/peer.log)按含未提交改动的快照检查，同改 README 和 tests/contracts.py 均可自动合并，三份账本顶部需保留双方记录。

无待裁决玩法，按本轮用户要求停留在独立分支。未进入个人世界，未验公网多人、第三方领地模组和外部光影。联网公钥请求曾失败，未影响离线临时世界和实服。

## 踩过的坑

- [首次玻璃板失败](runs/edge-survival/neighbors-initial.log)因上一块被打碎后相邻连接属性变化。只对同种方块重新算形状和顺序，保护事件后换块仍然挡停。隔离只撤[邻接处理、判厚、材料、轮廓及文案](runs/edge-survival/proof.log)或[需工具限制](runs/edge-survival/tool.log)，原场景逐一命中目标错误，恢复 902 份输入后通过。仅替回旧版退场帧和分别放回旧标签、旧类也有[实拍反证](runs/edge-survival/pixel-proof.log)和[包反证](runs/edge-survival/jar-proof.log)。
- 旧版实拍原本就能通过旋转、碎裂和 HUD 检查。现在还核对中央石墙露出、两侧木板未动。斜射和俯射不再要求厚木墙完整。隔离筛选脚本仅在本机 runs 内，首次筛选实际执行了本术整类，随后只追加射程场及指定反证。默认构建已切回完整 GameTest 源集。

---

# HANDOFF · 五支优化集成｜2026-12-31

## 当前状态

**本地 main 已合入五支，工作成果未推送。** [主树快进](runs/five-1231/fast-forward.log) 7db6736b → 6984a35e，后续只更新交接和进度。五支依次合至 31898ffe。870ea833 修复冰霜刃斜射穿墙并补合并回归，53c899f7 修复真空波跨帧判分，64226ac3 统一双语击杀提示。无待裁决玩法。术式与教材各 28，起手协议 v5，冰霜刃同步增加俯仰，联机需两端同版。下方各支交接仅代表各自交付时点。

[正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 由主树构建。[运行参数](runs/five-1231/main-release.log)、[构建](runs/five-1231/main-build.log)、[源码](runs/five-1231/main-contracts.log)与[包契约](runs/five-1231/main-jar.log)通过。[239/239 单测与包内核对](runs/five-1231/main-audit.log)、[366/366 独立 GameTest](runs/five-1231/main-games.log)通过。仅装发行包的[本机临时专用服](runs/five-1231/main-jar-server.log)在回环地址启动，魔力、熟练度与授术命令均已注册，正常停服。[服务端加载包与主树成品相同](runs/five-1231/handoff-audit.log)。389 个类、225 份资源与主树输出逐字节一致，较候选包仅 12 份文本换行不同。

[五支版本](runs/five-1231/pin.json)单独预览均无冲突。62 条路径，9 条共改，叠加后[冲突](runs/five-1231/merges.json)涉及三账和 `dev/textbooks/java/TooltipCheck.java`，无游戏代码文本冲突。冰结领域与爆音冲击波相邻悬停行均保留。[逐支审计](runs/five-1231/review.log)对照两个父提交、48 份独立文件、9 份合并内容、5 处删除及中英各 308 键。

| 分支 | 最新提交 | 合并提交 | 验收 |
| --- | --- | --- | --- |
| fix/sandstorm-grains | f244d551 | 4804816c | [沙墙去线、掌前聚沙、旁观与清理 14 帧](runs/five-1231/c-sand-pixels.log)，玩法不变 |
| fix/icicle-field-damage | 3134f490 | 82949c46 | 冰封即受 1 点冻伤，此后每 20 刻 1 点，保暖期间免伤仍定身。[霜边与生命](runs/five-1231/c-frost-pixels.log)、[救援与保存](runs/five-1231/c-field.log)、[原盘消融](runs/five-1231/c-reopen.log) |
| fix/blade-crosshair | f77a85b4 | aebb7afe | 眼前沿发动时准星射出，[火断](runs/five-1231/c-slice.log)可穿偏心小洞，[冰霜刃](runs/five-1231/c-edge-pixels.log)旋转、单层切割、厚墙挡停 |
| feature/sonic-blast-optimization | 06f6ec15 | 11bc64d2 | 直接伤害 15，按生存徒手采收，每路径最多三层，[实机平射高抛 7.034 格](runs/five-1231/c-blast.final.log)，[破墙和收尾](runs/five-1231/c-blast.final-pixels.log) |
| fix/sonic-boom-vfx | 317eec4b | 31898ffe | 共享掌风和波面，保留宽 4、不破墙、11 点伤害，[实退 3.985 格](runs/five-1231/c-boom.final.log)，[同帧 30/32](runs/five-1231/focus-ad726955-13fa-4012-9455-7a8842755a07.log) |

## 已改文件

- [现行规则](RULES.md)与 [README](README.md) 对齐五支。保留原咒文和独立图标，删除旧弧刃渲染器、三份旧着色器与旧破坏标签。最后只补真空波[六个死亡提示值](runs/five-1231/message-delta.log)，使用真空波术名。
- [冰霜刃](src/main/java/com/azhi/mushoku/magic/core/IcicleEdge.java)检查后排实际可能经过的列和高度。[单测](src/test/java/com/azhi/mushoku/magic/core/IcicleEdgeTest.java)与[实服](src/gameTest/java/com/azhi/mushoku/magic/runtime/IcicleEdgeGameTests.java)覆盖斜射、厚墙、并排和隔空薄墙。[同人同墙](src/gameTest/java/com/azhi/mushoku/magic/runtime/MergedSpellBookGameTests.java)先真空波，再爆音冲击波，核对墙、伤害与上抛。
- [契约](tests/contracts.py)核对冻伤先后、悬停数值、施放与取帧。[双语悬停](dev/textbooks/java/TooltipCheck.java)核对同值异义标签。[真空波像素检查](dev/sonic-boom/verify.py)失败会传给 runClient，另有[三项离线图像检查](dev/sonic-boom/test_verify.py)。[AGENTS](AGENTS.md)和本机 merge-branch-runtime-repair 已更新，[格式与 22 处链接](runs/five-1231/skill-final.log)通过。
- 临时世界及主菜单位于 C:/Users/AZHI/mtr-five-1231 和 mtr-five-proof-1231。候选 [239 项 JUnit](runs/five-1231/candidate-audit.log)、[独立服 366 项](runs/five-1231/candidate-games.log)、[12 组客户端及 8 套驱动对账](runs/five-1231/drivers.log)通过。含[双语五尺寸和十格 HUD](runs/five-1231/c-panel.final.log)、[1008 组介绍](runs/five-1231/c-pages.final.log)、[57 组悬停](runs/five-1231/c-hover.final-pixels.log)、[28 本书架](runs/five-1231/c-covers.final-pixels.log)。后续取帧用原实拍重放，死亡提示用单独客户端复核。

## 待办

本批无剩余实现、验证或玩法裁决。保留五支、候选、撤修副本及两份旧草稿工作树。[原草稿的 17 份文件未改动](runs/five-1231/pre-main.log)。未进入个人存档，未验公网多人、第三方保护模组和外置光影。

## 踩过的坑

- [冰霜刃单撤](runs/five-1231/proof-yaw.log)只替回旧后排计算。两项单测和一个实服场景命中，偏航 30° 厚墙掉落 2 块且墙后生命值 20→9。还原 900 份文件后单测 9/9、独立服 366/366。
- [准星与九项快检](runs/five-1231/proof-extra.log)单撤或单点注错均退出 1，还原 0。取消帧曾有 64 个亮点来自十字准星，仅排除可见笔画，旁边 41 个残留像素照样失败。[单撤掌风](runs/five-1231/proof-palm.log)两视角聚风像素均为 0，游戏脚本虽过，Gradle 仍正确失败。[悬停同值换标签](runs/five-1231/proof-label.log)重复宽度 4 格被拦截，恢复 57/57。
- [近帧单撤](runs/five-1231/proof-focus.log)只替回 verify.py，契约及图像检查均退出 1，恢复 901 份输入后退出 0。旧实现用 8 格处的 31/32 替代 4 格处的 21/32。现对同一张近帧检查波面、亮度和 HUD，缺陷样本被拒，两组实拍均 30/32。
- [单撤中英死亡提示](runs/five-1231/proof-message.log)源码契约和真实客户端翻译都退出 1。恢复 901 份输入后均退出 0，[六条结果](runs/five-1231/proof-message-client-green.log)均带正确术名及双方姓名。仅验证游戏翻译组件，未实际击杀玩家。

# HANDOFF · 沙暴去线｜2026-12-30

## 当前状态

工作树 `D:/Develop/mtr-sandstorm-grains`，分支 `fix/sandstorm-grains` 基于本地 `main@7db6736b`。功能、检查和介绍图提交 `c4daf73c`。未合并、未推送。只用本分支交付。上一轮 `D:/Develop/mtr-sandstorm-vfx` 的未提交草稿仍在原处，早期取帧和着色器已经过时。

## 已改文件

- `ClientSandstorm.java` 用掌前一团暖色沙粒替代双螺旋。第一人称和其他视角共用沙粒，手掌位置、可见性、松键和收手沿用原通路。`sandstorm.fsh` 去掉亮带和压扁的投影飞砂，在可见范围内采样圆粒。保留扩张、体积遮蔽、深度裁剪、音效及消散。
- [介绍图](docs/player-media/guide/sandstorm.png)沿用原四格裁切，换入[新版实机](runs/grains/guide.log)。`tests/contracts.py` 检查两套手掌定位、绘制和旧线条回退，`dev/sandstorm/verify_sandstorm.py` 增加沙粒方向分布及掌前成团检查。未改 UI、HUD、双语文本、数据、网络或服务端。
- [成品](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 `28d1a85da93c28c4884a574c3fc095c193881a136fca21c1d5c05bd57bb9836f`。[构建](runs/grains/build.log)、[源码与成品契约](runs/grains/jar.log)、[对账](runs/grains/audit.log)通过。两个实机驱动的 386 个类和 229 份资源与成品逐字节吻合。与 main 包对比仅两项产品有实质变化，另 12 项文本只差换行。

## 待办

只等用户另行指示，不得自行合并。预检见 [NOTES](NOTES.md)。如 main 或同期分支前进，先按变更范围核对。没有新玩法裁决。

## 踩过的坑

- [14 帧和 HUD](runs/grains/withdraw.log)涵盖取消、两次蓄力、扬沙、内外、冷却、退场和旁观。[实机日志](runs/grains/client.log)和[样本](runs/sandstormCheck/d6f20ce1-b8a7-4ad9-b238-17b6ada3dcac/samples.txt)对应当前包。背视角手心可能被挡，另在临时平坦世界换[正面视角](runs/grains/face-audit.log)，两次咏唱/取消的浅沙像素为 57/52/0。临时驱动只在 runs/grains/face。
- 主线旧图的浅沙像素 354/214 已能通过旧门槛，但只有 0/1 个位置能容下 7×7 的暖色区域。新版浅沙 703/354，暖色区域 804/408，取消和消散均归零。外墙、内部两帧横纵边缘比都接近 1。不要降低原细节门槛。
- [隔离撤修](runs/grains/withdraw.log)只换一个产品文件为 7db6736b，手部和着色器分别命中对应源码断言退出 1，再逐字节还原退出 0。保存的主线候选截图单独替换手部、外墙或内部时形状检查各退出 1，全部还原后 14 帧通过。复用旧图作反例，未重新启动旧客户端。
- 未改逻辑的 JUnit、独立服、K 和双语书页及悬停沿用主树和同产品候选证据，本支执行 Wrapper `--offline build -x test`。未进个人存档，未测公网联机和第三方光影。下方是历史交接，路径属于各自工作树。

---

# HANDOFF · 冰结领域持续冻伤｜2026-12-30

## 当前状态

**已完成，未合并、未推送。** 独立树 D:/Develop/mtr-field-damage，分支 fix/icicle-field-damage，基于本地 main@7db6736b。功能提交 b9ddffa，分支最新提交含本次交接。前次 feature/icicle-field-freezing-damage 的未提交原稿已原样接续，保留在旧树，不要再集成一份。见 [逐项记录](NOTES.md)、[本轮裁决](RULES.md)、[规格](docs/specs/2026-12-30-icicle-field-damage.md) 和 [计划](docs/plans/2026-12-30-icicle-field-damage.md)。

- 被真实领域冰包住的生物和玩家立即受 1 点原版冻伤，以后每 20 刻再受 1 点。外圈从实际结冰起算，多个领域重叠不叠伤。最后一格占位冰消失或离开即停。玩家在灼热手保暖期间仍可被困，但免疫冻伤，保暖结束仍被困则立即起伤。非生物仍只定住。
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) 的 SHA-256 为 `4947c85d60d5421ab694fba45a146c1b362afe6f656eebb2f095e006680e4384`。[构建](runs/freeze/build.log)、[源码](runs/freeze/contracts-layout.log)、[成品契约](runs/freeze/jar.log)、[对账](runs/freeze/audit.log) 通过，386 类、229 份资源一致。JUnit 新跑 225 项，沿用旧树同测试源和相同被测类字节的 7 项，合计 232 项。
- 独立服仅验证相关 23 个不同场景。[首轮 20/22](runs/freeze/field-initial.log)、[修正采样后 2/2](runs/freeze/edge-timing.log)、[新增脱冰重入与自然消融 1/1](runs/freeze/thaw.log)。旧树 352 项通过只作接续参考。未在本版重复无关全服场景。
- [中英 K 与教材](runs/freeze/panel.log) 三档、三宽度、两页面各 18 组。中文单位调整后[仅复验中文](runs/freeze/panel-zh.log)。[悬停文字](runs/textbookCheck/289b4ccc-ab03-49ae-8420-55350509bbaa/hover.txt) 和 [像素 2/2](runs/freeze/tooltip-pixels.log) 通过。悬停实机的资源与成品仅差 K 介绍中两个空格。实机[血量时序](runs/freeze/hud-fixed.log)、[五帧像素](runs/freeze/hud-pixels.log)、[对照图](runs/freeze/field-hud.png) 通过。未进个人存档，未测公网多人、第三方保护或光影。

## 已改文件

- [FieldFreeze](src/main/java/com/azhi/mushoku/magic/runtime/FieldFreeze.java)、FieldIceData 与 IcicleFieldCast 在每个维度按目标计时。扩张时仅搜索落点周围，已有冰通过原定身事件登记。先扩张、消融，再判实际占位与冻伤。未更改存档、网络协议、法术注册与原有 HUD 布局。
- IcicleField 提供伤害和间隔，HeatHandCast 复用当前施术者、距离、生命周期与维度保护。README、两份语言、BookEffects、教材驱动、[契约](tests/contracts.py)、[独立服场景](src/gameTest/java/com/azhi/mushoku/magic/runtime/IcicleFieldGameTests.java)、dev/field 实机检查已同步。

## 待办

本次无待裁决、实现或验证项。仅保留本支。[只读冲突预检](runs/freeze/preflight.log) 对当前 main 无冲突。未合并任何分支。若另外授权合并，先核对当前版本。与同期 feature/sonic-blast-optimization 的 [TooltipCheck](dev/textbooks/java/TooltipCheck.java) 相邻两行会冲突，冰结领域数列为 `1 1 32 6 5 24`，对方当时的爆音冲击波数列为 `15 32 15 40 3 7`。同基线其他分支也可能同时改动进度、规则和交接。日志、成品和临时世界留在本机。

## 踩过的坑

- 非玩家实体的普通 tick 被取消，无敌帧必须在每个关卡刻、判断是否到第 20 刻之前递减。不要清空玩家无敌帧。GameTest 回调排在关卡 Post 之后，测试发起的中心施法在首次 Post 被采样，外圈第 6 刻和保暖结束第 240 刻则当刻可见。不能统一延后 1 刻。
- [隔离证据](runs/freeze/proof.log) 仅把递减移到到期检查之后，快检和独立服都报错，第 20 刻生命仍为 19。单撤保暖拦截，2 格边界断言失败。[单撤脱冰清理](runs/freeze/proof-release.log) 重入计时断言失败。中文单位拆行、悬停伤害行缺失也分别触发快检。每次保留检查、恢复 900 份输入，原命令转绿。
- FakePlayer 自带免疫，仅用来统计伤害请求。真实生存玩家关闭自然回血，霜边客户端使用 `-PfrostHud`。原版最近伤害记录过 40 刻自动失效，故仅命中时核对来源，每刻仍查生命与占位。可用 `python dev/field/verify_frames.py runs/fieldCheck/9ffb5395-762b-4116-8404-ee0b08bafe66` 单独检查五帧。

---

## 主线历史记录

# HANDOFF · 火断与冰霜刃准星射击｜2026-12-30

## 当前状态

**完成，未合并、未推送。** 独立工作树 D:/Develop/mtr-blade-crosshair，分支 fix/blade-crosshair，基线 main@7db6736b。功能与检查 a26df1fb，取分支最新提交含交接。用户已定两术从眼前沿发动时准星直行，转头不改弹道。无待裁决项。进度见 [NOTES](NOTES.md)，规则见 [RULES](RULES.md) 首节与现行法术表。

- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) 的 SHA-256 为 `e2102033e303647515ac3e8bc7ddaa0debfc075af459816e0686de8858a7c90b`。客户端与服务端使用同一版。起手协议 v5、存档、注册和法术数值未变。
- [源码及 JAR 契约](runs/blade/jar.log)、[构建与全 GameTest 源编译](runs/blade/release.log)、[对账](runs/blade/audit.log)通过。共 23 个不同单测，独立服首批 [33 个场景](runs/blade/games.log)加 4 项隔离恢复，共 37 个。未重跑未变的主线全套。证据、脚本和构建产物仅在本机。
- [火断实机](runs/blade/fire-world.log)仰射偏心洞口、远端与遮挡、三档和旁观俯射。前方、侧翼、远端、实墙后血量 15/15/15/20。魔力 100→96→92→88。[冰霜刃实机](runs/blade/edge-backing.log)仰射切高处木板掉落 5 件、遇厚墙碎裂、旁观俯射和魔力 100→88。首次[画面检查](runs/blade/edge-pixels.log)正侧 20/19 帧连续旋转，后层修正未改渲染，最终实机取图见[指南对账](runs/blade/media.log)。
- [火断](runs/blade/flameSliceOnly.log)和[冰霜刃](runs/blade/edgePages.log)共 72 组中英文 K、书页、三档和 R/F8 改键，宽 320、390、640。实机[十格](runs/blade/guide.log)同时预览第八格火断和第九格冰霜刃，原选水弹不变。388 个产品类和 229 份资源与最终冰刃客户端及独立服完全一致。面板、火断、十格的实测版本只差冰霜刃后层判断相关类，资源相同。

## 已改文件

- `CastGeometry` 提取真空波已有的偏航和俯仰计算。火断与真空波使用同一个弧刃方向函数。火断复用原俯仰同步位，实墙按三维刃心判断，目标按倾斜刃面回查遮挡。冰霜刃在同步字段末尾追加俯仰，从眼位发射，碰撞按前进方向和横向刃宽裁剪。穿界沿用施法者发动位置。
- `ClientFlameSlice`、`IcicleEdgeRenderer` 同步掌中和飞行方向。中英语言、[README](README.md)、两张游戏图已更新。保留十格、现行 HUD、原咏唱与材料保护。
- [源码契约](tests/contracts.py)、两术单测与 GameTest、[火断驱动](dev/flame-slice/java/SliceCheck.java)及[冰霜刃驱动](dev/edge/java/EdgeCheck.java)保留回归。定向独立服的本机脚本 `runs/blade/select_games.py` 只筛选场景注册，保留用例正文和测试风术注册。

## 待办

仅保留分支，未经用户另行指示不要合并或推送。[只读预检](runs/blade/preflight.log)中 main@7db6736b 与本支无冲突。同期真空波、爆音冲击波、冰结领域和沙暴的工作树按各自当时的本地文件对比，重叠冲突限文档。快照会变，后续集成先核对实际提交。未进入个人存档，旁观基于临时世界和模拟施法者，未验证公网多人、第三方保护模组或外置光影。

## 踩过的坑

- [隔离副本](runs/blade/proof.log)固定检查，分别仅撤火断俯仰、冰霜刃俯仰、冰霜刃眼位。快检和独立服均退出 1，命中释放准星偏差或眼位断言，每次还原 900 份输入后原命令通过。[双语旧提示](runs/blade/hints-proof.log)触发四个缺口，复原后为零。
- 斜射过第二层时，高度可能尚未跨格，也可能刚跨格。首版按俯仰四舍五入会削掉厚墙前层。[斜率 0.51 首次复现](runs/blade/backing-first.log)，改为检查实际轨迹相交的后层。保留 0.51 与 0.30 两组样本，[单撤后层修复](runs/blade/backproof.log)命中目标断言，还原 900 份文件后 1/1。
- 水平零分量使用零容差数值比较以接受 -0.0。临时定向源集切回全量后 Gradle 增量编译漏掉测试辅助类，已用 Wrapper 的 `cleanCompileGameTestJava compileGameTestJava` 恢复。首次独立服自动生成 server.properties。编译和环境提示均未作为回归反证。

---

以下为原主线历史交接，路径和验收数字属于各自工作树。

# HANDOFF · 爆音冲击波优化｜2026-12-30

## 当前状态

**已完成，未合并、未推送。** 工作树 D:/Develop/mtr-sonic-blast-optimization，分支 `feature/sonic-blast-optimization`，基线本地 main@7db6736b。功能 4deb59de，悬停快检 4f5c4a44，分支末次提交包含本交接。无待裁决玩法。以 [RULES.md](RULES.md) 首节及现行表为准。下方主线和旧分支记录只代表历史时点。

- [玩法与按键](README.md) · [本次实机四图](docs/player-media/sonic-blast.jpg) · [本机构建包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [进度](NOTES.md) · [只读预检](runs/blast/preflight.json)
- 学会 `wind_sonic_blast` 后用 K 装栏、V 选术，默认按住 R 施放。耗魔 32，完整／截短／无咏唱 12／5／0.4 秒，冷却 1／1／2 秒。每个目标一次 15 点直接伤害。无抗性村民平地实测升高 7.034 格，前移 10.61 格。生命值 60→45→41，最后 4 点来自落地。斜射、原有速度、抗性与顶棚会影响高度。
- 两种模式均按生存徒手采收条件破坏，木土、沙砾、羊毛和玻璃等能破，空手碎玻璃无掉落。石头、砖石、矿石和黑曜石等需要工具的方块挡住对应路径。保留容器等方块实体、不可破坏方块、平射脚下地面、临时土墙碰撞、逐格验权和每路径最多三层。含水木台阶破坏后留下水，流体本身不占穿透层。

## 已改文件

- [核心数值](src/main/java/com/azhi/mushoku/magic/core/SonicBlast.java)改直伤、额外上抬及书面近似高度。沿原方向推力 1.6 格/刻，额外上抬 1.18 格/刻。[破墙](src/main/java/com/azhi/mushoku/magic/runtime/SonicBreach.java)在筛选阶段排除需工具方块，取消硬度上限 4 并移除 `sonic_breakable` 白名单。沿用原有伤害来源、抗性、同步和空手掉落，不改真空波。
- [书本悬停](src/main/java/com/azhi/mushoku/client/ui/BookEffects.java)共用战斗数值，空列显示约 7 格。中英语言中的 `sonic_hint` 供 K 与只读书共用，保留改键。现有十格栏和 HUD 无需改布局。注册、存档、协议、历史规格和只读设定不变。
- [检查](tests/contracts.py)、[单测](src/test/java/com/azhi/mushoku/magic/core/SonicBlastTest.java)、[独立服](src/gameTest/java/com/azhi/mushoku/magic/runtime/SonicBlastGameTests.java)、[实机驱动](dev/sonic/java/SonicCheck.java)、[取帧验证](dev/sonic/verify_frames.py)和[悬停预期](dev/textbooks/java/TooltipCheck.java)已更新。
- 已验｜[本术 4 项和面板布局 5 项、build](runs/blast/build.log)、[全部测试服源集编译](runs/blast/full-compile.log)、[筛选的 18 项独立服](runs/blast/server.log)、[源码契约](runs/blast/green-tooltip.log)、[成品 check_jar 与对账](runs/blast/audit.log)通过。JAR SHA-256 为 `104e8ca23f6f23725a3623d2261ec4a5bc07bda6e0fa9dfbde0727826b8400f8`。386 类、228 资源逐字节匹配三套实机运行。
- 实机｜[中英两界面 36 组及 HUD](runs/blast/pages.log)、[两种悬停](runs/blast/hover-pixels.log)、[临时平地世界](runs/blast/world.log)、[23 帧与采样](runs/sonicCheck/6e930255-f420-4e63-8343-a95f85e1fcc8/frames.txt)、[像素检查](runs/blast/world-pixels.log)通过。取消不扣魔，发动 100→68，客户端峰值 7.013 格。旁观用同一临时世界模拟施法者。
- [隔离撤修](runs/blast/proof.log)｜副本 C:/Users/AZHI/mtr-blast-red-n7mqk70c。分别撤回[书面高度](runs/blast/red-book.log)、[破坏筛选](runs/blast/red-breach.log)与[破墙行为](runs/blast/red-wall.log)、[15 点伤害](runs/blast/red-damage.log)、[抬升](runs/blast/red-lift.log)均退出 1，命中目标。逐次还原 899 份输入后[三项复验](runs/blast/green-game.log)和[快检](runs/blast/green-source.log)通过。为相邻教材冲突追加单撤[旧预期](runs/blast/red-tooltip.log)，仅报这一项，[恢复同检](runs/blast/green-tooltip.log)通过。

## 待办

用户要求停在预检，未经另行指示不得合并或推送。对 main 无冲突。同基线工作树的未提交修改会继续变化。当前冰结领域冻结伤害分支与本支在 `dev/textbooks/java/TooltipCheck.java` 改到相邻两行，整合时各取本术新值，爆音冲击波保留 `15 32 15 40 3 7`。进度、规则和交接文档需按分支保留。未进个人存档、未验公网双机、第三方模组与外置光影。未重跑无关法术的全量测试。

## 踩过的坑

- 旧代码只在掉落时判断需工具，打穿石头却不掉物也能符合旧测试。新回归分别检查石头、石后泥土是否保留，以及沙子能否破坏。只改回 20 点直伤时余血 40，只改回上抬 0.35 时实际升高 0.590 格。
- [首次启动](runs/blast/games.log)自定义测试输出目录导致启动器找不到用例，Gradle 仍显示成功。已恢复默认输出，用[临时脚本](runs/blast/select.py)只筛选注解，按实际运行数及通过数判定。标准测试源集已重新编译。所有 runs 链接为本工作树本机证据，历史记录中的路径属于相应原工作树。

---

# HANDOFF · 真空波表现优化｜2026-12-30

## 当前状态

**独立分支已完成，未合并、未推送。** D:/Develop/mtr-sonic-boom-vfx，fix/sonic-boom-vfx 从本地 main@7db6736b 创建。功能、实机图与检查为 35c8c350，取最新提交可带本交接。无待裁决项。[当前进度](NOTES.md) · [实机图](docs/player-media/guide/sonic-boom.jpg) · [规格](docs/specs/2026-12-30-sonic-boom-vfx.md) · [计划](docs/plans/2026-12-30-sonic-boom-vfx.md)

- 真空波与爆音冲击波共用聚风和弹体特效。真空波仍为 15 魔、4 格宽、40 格/秒、32 格射程，每目标一次 11 点，平地击退约 4 格。波心过 1×1，实墙挡两翼，不破坏方块。
- [本地正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `74db437600647fcb95019f5fec8aa8be96228478e0004c2fb80d1ff5c367c361`。[387 类和 226 份资源](runs/wind-vfx/audit.log)与构建输出逐字节相同。与 main 成品对照，没有玩法、注册、咏文、按键、协议或存档差异。构建产物和 runs 证据仅本机可见。

## 已改文件

- [SonicWaveRenderer](src/main/java/com/azhi/mushoku/client/vfx/SonicWaveRenderer.java) 统一两术手掌锚点、凝聚曲线、场景折射、三层波面、遮挡纹理与气流。复用原 sonic_blast 着色器。删除 WindBladeMesh 及三份旧着色器，更新许可说明。
- [ClientSonicBoom](src/main/java/com/azhi/mushoku/client/vfx/ClientSonicBoom.java) 沿自身同步坐标插值，波面半径限制到自身半宽，按平行路径判断实墙，撞击和终点按本术消散。[ClientSonicBlast](src/main/java/com/azhi/mushoku/client/vfx/ClientSonicBlast.java) 保留扩张、破墙遮挡和碎屑。每个弹体独立释放遮挡纹理。
- [BookEffects](src/main/java/com/azhi/mushoku/client/ui/BookEffects.java) 和两份语言同步波宽与气浪击退、不破墙。独立手势、咒文、插画和 HUD 仍分别识别两术。[指南](README.md)四图取自[真实客户端帧](runs/wind-vfx/guide.log)。
- [契约](tests/contracts.py)检查掌风和弹体接线、独立选择、悬停与旧资源。保留[实机像素检查](dev/sonic-boom/verify.py)，核对两视角气团、环形波面、侧面、取消、墙体、收尾、图标、施法条、冷却和魔力。

## 待办

本轮无剩余开发任务。只保留工作树和分支，等待用户另行授权。与 main 的[只读预检](runs/wind-vfx/preflight.log)无冲突。同期工作树包含未提交快照，未集成，部分账本文档同改。若主线或其他分支继续前进，仅复查变化部分。

- [定向单测](runs/wind-vfx/audit.log)共 24 项。[独立服及构建](runs/wind-vfx/resume-server.log)共 23 项，含真空波 8、爆音冲击波 14、同人切换 1。独立服使用 runs/wind-vfx/targeted 限制注册，未改仓库 GameTest。首轮过滤缺少 FlameExplosionProbe，只影响测试服编译，补齐后跳过已过单测。首启提示缺 server.properties 后已生成。
- [中英 K 与书页](runs/wind-vfx/panel.log)各三种界面宽度、三档含改键，共 36 组。[本术真实悬停](runs/wind-vfx/hover-pixels.log)中英各一，含 480 和 320 宽布局。首版英文介绍两句话被既有契约拦截，已改为一句。首轮中文世界仅英文说明不同，恢复版与其余客户端的产品类和资源均对齐最终包。
- [真空波临时世界](runs/wind-vfx/green-client.log)取消、完整、截短、无咏唱后魔力为 100、85、70、55，目标剩余 9、9、9、20，实际击退 3.985 格。[爆音冲击波实机](runs/wind-vfx/blast.log)与[像素检查](runs/wind-vfx/blast-pixels.log)均通过。[模拟旁观](runs/wind-vfx/observer-pixels.log)用集成服发咏唱状态给 RemotePlayer，检查两术、中断、掌风离开重入及同一发弹体移出追踪再于 12 格处重新追踪。未验公网联机、第三方光影和个人存档。

## 踩过的坑

- [首轮隔离撤修](runs/wind-vfx/proof.log)逐项撤中英、波宽和掌风。换回 7db6736b 的真空波绘制与配套旧着色器时，[按键与结算仍过](runs/wind-vfx/red-client.log)，[新画面检查退出 1](runs/wind-vfx/original-final-pixels.log)，明确命中两视角缺气团、正面缺环形波面。897 个输入逐字节还原，源码通过。
- 首次复原实机的第 759 帧已有 4 格位置，但仅 25 个画面像素，固定取首帧造成[误报](runs/wind-vfx/green-pixels.log)。第 760 帧同一次发射、第一人称、6 格可见 26767 像素。现在从本次 4–6 格连续帧选同一图检查波面和 HUD，保持原门槛。保留新快检单撤取样修复，[仅取样断言失败](runs/wind-vfx/sample-red.log)。恢复后[源码和成品契约](runs/wind-vfx/sample-green.log)通过。
- 最终以同一脚本直接检查已取得的三组帧，旧版失败、[复原版 29/32 扇区](runs/wind-vfx/restored-final-pixels.log)、[指南版 30/32](runs/wind-vfx/guide-final-pixels.log)均符合预期。见[恢复终验](runs/wind-vfx/replay.log)和[旧资源混入包的单项检查](runs/wind-vfx/stale-jar.log)。仅在渲染或驱动输入有变时按 dev/sonic-boom/check.gradle 的命令重取样。

---

以下记录属于合并前的主线历史，沿用当时各工作树的路径与结论。

# HANDOFF · 七门新术与灼热手集成｜2026-12-30

## 当前状态

**已合入本地 main，未推送。** 八支均以 b9383744 为基线，单独预览无冲突。隔离候选逐支合入，共改 28 条路径，26 个文件发生冲突，其中 14 个在 src/main 下。合并至 e0afaa23，68f9cf7b 修复沙暴射程并加固检查，12bfb23f 修复石弹取帧，主树[快进至 34dc8aaa](runs/eight-1230/fast-forward.log)。后续仅更新交接、进度和注册表。见[分支版本](runs/eight-1230/pin.json)、[逐次冲突](runs/eight-1230/merges.json)、[合并双亲、文件与双语核对](runs/eight-1230/candidate-tips.log)。

[正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 含 28 门术、28 本只读教材。双端同版，按指令授术，快捷栏十格。主树已通过[三套运行参数](runs/eight-1230/main-prepare.log)、[构建](runs/eight-1230/main-build.log)、[源码](runs/eight-1230/main-contracts.log)、[包契约](runs/eight-1230/main-jar.log)、[JUnit 232/232 与成品对账](runs/eight-1230/main-audit.log)、[独立 GameTest 352/352](runs/eight-1230/main-games.log)。[专用服](runs/eight-1230/main-jar-server.log)使用本机回环地址和临时世界，不加载开发类目录，发行包启动、命令注册和停服通过。

| 来源 | 分支提交 | 双亲合并 | 代表性验收 |
| --- | --- | --- | --- |
| feature/sandstorm | d8fa4560 | 56b774c0 | 48 格瞄准，露天伤害、屋顶遮蔽、退场清理，[14 帧](runs/eight-1230/c-sand-pixels.log) |
| feature/stone-cannon | 096e1b2c | 80af7934 | 48 格常规高速贯穿，[两目标各减 14、墙体保留](runs/eight-1230/c-cannon.log) |
| feature/sonic-blast | f811d7bc | 540043cc | 最多三层普通墙、强击退，[破墙和清理](runs/eight-1230/c-blast-pixels.log) |
| feature/sonic-boom | e4fd7e24 | 9f21ec1e | 不破块，偏心 1×1、墙后遮挡，[击退约 3.985 格](runs/eight-1230/c-boom.log) |
| feature/icicle-field | 7478449d | 15bd97fc | [施放与救援](runs/eight-1230/c-field.log)、[霜边](runs/eight-1230/c-frost-pixels.log)、[同盘重开至消融](runs/eight-1230/c-reopen.log) |
| feature/rock-bullet | 7e5a6402 | eff1f037 | 24 格首碰即碎，[取消、三档、横穿、HUD](runs/eight-1230/rock-camera.log)及[旁观重连追踪](runs/eight-1230/c-rock-view.log) |
| feature/icicle-edge | 5e56b00b | fa00942d | 腰高平飞、薄软材掉落、遇阻碎裂，[正侧 22/21 帧](runs/eight-1230/c-edge-pixels.log) |
| fix/heat-hand-snow-stop | 1013978b | e0afaa23 | 雪汽化、普通冰融水、按来源融领域冰，[命中及落空立即收手](runs/eight-1230/c-heat-pixels.log)，[后台防冻至到期](runs/eight-1230/c-heat.log) |

## 已改文件

- [玩法](README.md)、[裁决与注册](RULES.md)、[进度](NOTES.md)已整合。注册、咒文、施法、动画、语言、图标、教材和许可保留各支内容。两套风术独立选取效果和插画。领域冰保留原水源标志，雪类汽化，普通四冰按维度处理。
- [源码契约](tests/contracts.py)检查射程、短咒、存档、动作与插画、驱动目录及取帧。[合并 GameTest](src/gameTest/java/com/azhi/mushoku/magic/runtime/MergedSpellBookGameTests.java)含同人切换两风术，另有[破界端点](src/gameTest/java/com/azhi/mushoku/magic/runtime/ConfinementBoundaryGameTests.java)与[混合冰水同场](src/gameTest/java/com/azhi/mushoku/magic/runtime/IcicleFieldGameTests.java)。
- 实机证据来自 C:/Users/AZHI/mtr-eight-1230 的独立临时世界，主树 runs/eight-1230 留有日志及运行目录索引。[双语面板各五尺寸](runs/eight-1230/c-panel.log)、[1008 组介绍](runs/eight-1230/c-descriptions.log)、[57 组悬停](runs/eight-1230/c-hover-pixels.log)、[28 本只读与排序](runs/eight-1230/c-covers.log)、[逐本封面](runs/eight-1230/c-covers-pixels.log)通过。主树 386 类与候选逐字节一致，229 份资源中仅 [15 份文本换行不同](runs/eight-1230/main-vs-candidate.log)，二进制一致。
- [开工入口](AGENTS.md)与本机 merge-branch-runtime-repair 已补充合并与取证经验，[技能和 21 处链接](runs/eight-1230/final-skill.log)通过，原有技能库工作保留。

## 待办

本批无待办或待裁决玩法。保留八支、隔离候选和 C:/Users/AZHI/mtr-eight-proof。未进个人世界，未测公网多人、其他第三方模组及外置光影。岩炮弹越级注魔按原裁决另立任务。下文“未合并”等字样仅为各支交付时点记录。

## 踩过的坑

- 旧检查通过时，王级数据绑定沙暴效果的破界射程仍是 0。保留圣级不能破界的对照，王级按 48 格可达、48.001 格不可达验收。只撤射程后源码、JUnit、实服分别退出 1。另一次仅撤临时水排除，同场检查捕获永久留水。两次都恢复 898 份文件，实服均恢复 352/352。见[实服撤修](runs/eight-1230/proof-server.log)和[18 组逐项撤修或注错](runs/eight-1230/proof-fast.log)。
- 真空波和爆音冲击波曾共用开发输出，真空波现用 sonicBoomCheck。核对改名需追踪 [SonicCheck → SonicBoomCheck](runs/eight-1230/candidate-tips.log)。书架移开指针后单测悬停，真空波对同一刻多帧取证，[原阈值下可见 819 像素弧刃](runs/eight-1230/c-boom-pixels.log)。
- 石弹侧视按画面插值定位。截短截图只写首帧，旧驱动在第 319 刻仍为背面，第 320 刻才切镜，游戏内显示 PASS 但像素脚本失败。保留原门槛，按蓄力留帧切镜。[旧记录](runs/eight-1230/rock-trace-red.log)报错，[单撤驱动](runs/eight-1230/rock-proof.log)仅镜头快检失败，恢复 898 份文件后退出 0。查看外层任务和像素脚本的退出结果。

## 各支历史交接

# HANDOFF · 灼热手汽化与收手｜2026-12-30

## 当前状态

**已完成，未合并、未推送。** 工作树 `D:/Develop/mtr-heat-hand-snow-stop`，本地 `fix/heat-hand-snow-stop` 从干净的 `main@b938374` 新建。功能提交 `c9fc47d`，交接取整支。只读[功能预检](runs/heat/product-preflight.log)与[完整分支预检](runs/heat/preflight.log)。[规格](docs/specs/2026-12-30-heat-hand-snow-stop.md) · [计划](docs/plans/2026-12-30-heat-hand-snow-stop.md) · [裁决](RULES.md) · [进度](NOTES.md)

准星 4 格，命中处半径 5 格。积雪层、细雪和雪块直接汽化，四种冰照旧化水，超热维度蒸发。命中与落空均在完成当帧停止施法、熄灭掌光。每次 4 魔力，自己及 2 格内玩家仍有 12 秒解冻防冻。

## 已改文件

- 服务端 `HeatHandCast` 识别 `BlockTags.SNOW`，只在实际变块时广播一次蒸汽，保留逐格保护。客户端 `ClientChant` 收到完成消息后立即结束本术动作，`ClientHeatHand` 只在咏唱期画掌光。`HeatHand` 去掉旧持续动作。`HeatHandView` 保留原 v1 编解码，不改注册、存档或其他魔术。联机双方一起更新。
- 中英语言、`BookEffects`、[指南](README.md)与[三联图](docs/player-media/guide/heat-hand.png)同步。K 和单术书共用可改键介绍，教科书悬停标明防冻时长。保留 HUD、三档、快捷栏和练习规则。
- [快速检查](tests/contracts.py)、[单测](src/test/java/com/azhi/mushoku/magic/core/fire/HeatHandTest.java)、[独立服](src/gameTest/java/com/azhi/mushoku/magic/runtime/HeatHandGameTests.java)、[实机驱动](dev/heat-hand/java/HeatCheck.java)、[截图检查](dev/heat-hand/verify_heat.py)、[悬停检查](dev/textbooks/java/TooltipCheck.java)进仓。下列日志与临时驱动只在本工作树。

| 验收 | 本轮证据 |
| --- | --- |
| 构建及成品 | [定向 test build](runs/heat/build.log) 25/25，全部 GameTest 编译。悬停更新后[增量构建](runs/heat/final-build.log)、[包契约](runs/heat/jar.log)和[对账](runs/heat/audit.log)通过。正式包 [JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 共 338 类、177 资源，SHA-256 为 `dcc58d69e975e49839e7397ea37e77ad9c1b02646a2e48c7efae57dbfedeceaa` |
| 隔离服 | 雪产物单撤[水源报错](runs/heat/snow-red.log)后[恢复 1/1](runs/heat/snow-restored.log)。单撤追踪修复[迟到重放报错并恢复 1/1](runs/heat/tracking-proof.log)。其余[定向 10/10](runs/heat/server-rest.log)含水流共存，累计 12 个不同场景 |
| 游戏实机 | [旧动作与恢复](runs/heat/client-proof.log)分别退出 1 和 0。命中和打空[同帧抬手量为零](runs/heat/proof/runs/heatCheck/b799a5ce-c355-4d87-80cb-7573ce2a03e4/samples.txt)，取消不耗魔，按住不重发。截图[旧版 7 帧残留](runs/heat/pixels-red.log)，[新版 13 帧通过](runs/heat/pixels-restored.log)。[模拟旁观](runs/heatObserver/953a9e0c-6cdb-48c5-b208-63a4049c2391/trace.txt)截短和无咏唱收手，重入后注入旧快照也不复燃 |
| 介绍和悬停 | [首轮](runs/panelCheck/17306857-2b1f-4c0b-9fee-0d0ca67cec2d/descriptions.tsv)英文 18 组完整，中文有孤行。只缩短中文后[18 组和 HUD 通过](runs/heat/compact-pages.log)。[悬停两种语言](runs/textbookCheck/f90f284f-57ac-445d-a5f0-a781a20132ae/hover.txt)和[像素](runs/heat/hover-pixels.log)通过。源码[六组撤修](runs/heat/fast-proof.log)及[悬停撤修](runs/heat/hover-proof.log)均命中目标，逐次恢复 580 份输入后通过 |

## 待办

无阻塞或玩法裁决。保留分支和工作树，不做合并。未验公网多人、第三方模组、外置光影和个人存档。旁观采用集成服 FakePlayer 和客户端 RemotePlayer，额外重放旧协议快照。未重复跑无关全套测试。

## 踩过的坑

- [同期工作树快照](runs/heat/other-worktrees.log)独立于 main 预检，包含未提交工作。冰结领域 `feature/icicle-field` 也改了 `HeatHandCast.product`，将来需同时保留其领域冰坐标与解冻分支、本支雪标签直接变空气和四冰维度逻辑。冰霜刃 `feature/icicle-edge` 紧邻修改 `tests/contracts.py`，需分别保留两术换行检查。进度与裁决文件也在多支同改。其他工作树未写入，未测试组合。
- 只看服务端施法是否结束会漏掉客户端旧保暖手势。检查完成包同帧、继续按键、移动、转向和重新入视野。冰水会流入原雪格，故先在当刻检查产物，另设纯雪场。首次旁观撤修缺导入的编译失败已作废，最终只放回追踪方法，命中实际重放断言。
- 旧版中文在 390 宽 K 和 320 宽书页留下单独句号。使用真实字体改键验证。最后一次悬停调整只影响 `BookEffects` 和本术悬停标签，成品与最后一次悬停实机的全部正式类、资源一致。与主树旧包另有 13 项仅差换行。

以下保留原主线交接存档，仅供追溯。

---

# HANDOFF · 冰结领域｜2026-12-30

## 当前状态

**已完成，仅本地分支，禁止自行合并或推送。** 本地 main@b938374 → feature/icicle-field@7919067 → 本交接。工作树 D:/Develop/mtr-icicle-field。接手先看 [NOTES 当前](NOTES.md) 与 [RULES 首节](RULES.md)，不要沿用下面主线历史的合并授权。

- 用户选定以 Icicle_Field.webp 替代初始 Edge，不发冰刃。依据设定表与用户改判，水中级，12 魔，三档咏唱 160／60／6 tick，冷却 10／10／20 tick。按同一份公开的截短咒文适配两档有声时钟。命令为 `/mushoku spell learn @s water_icicle_field`。初始魔力上限 10 时需先提升上限并补满。
- 32 格内地面或实体，落点向外展开半径 6 格、最高 5 格，避开施法者占位。冰块持续 480 tick，冻结随实际占位，取代设定的 1／2 秒。挖开或灼热手融冰可救，原空气不留水。没有附加伤害。参考视频 [BV181WR6eEbR](https://www.bilibili.com/video/BV181WR6eEbR/) 在静音浏览器取样 33 帧。取样只在本机，未引入视频、原画或音乐。
- [实机四图](docs/player-media/guide/icicle-field.png) · [正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [差异与预检](runs/field/preflight.log) · [成品对账](runs/field/audit.log)。SHA-256 为 `533d85b9a6fece850b4eb2960d92c661bcb1ae02c729a2f01fd10f593414869b`。日志、世界和包均在本机忽略目录。

## 已改文件

- [规格](docs/specs/2026-12-30-icicle-field.md)及[计划](docs/plans/2026-12-30-icicle-field.md)。IcicleField 负责 113 列和 12 tick 扩张。IcicleFieldCast 负责射线、遮挡及每圈放置事务，FieldIceData 逐格保存归属、原水源与期限，FieldFreeze 控制非玩家暂停、拾取及玩家移动，HeatHandCast 恢复原空气或天然水源。重开只清理已放的冰，不继续未完成的扩展。
- ModBlocks 注册 field_ice，透明、固体、无掉落，不造成窒息。FieldBloom 按已放置冰柱顶面发包。ClientField 处理聚霜、晶簇、按键和第一人称霜边。双端使用同一版。现有术和教材各 22，注册、插画、模型、两种语言、面板和书页同步更新。玩家存档键未改。
- [源码与成品契约](tests/contracts.py)、[领域测试](src/gameTest/java/com/azhi/mushoku/magic/runtime/IcicleFieldGameTests.java)、[拾取测试](src/gameTest/java/com/azhi/mushoku/magic/runtime/FieldRescueGameTests.java)、[实机驱动](dev/field/check.gradle)、[像素检查](dev/field/verify_frames.py)。[构建](runs/field/build.log)只跑先前未查的 200 项，另有[布局 5 项](runs/field/layout.log)与[定向 9 项](runs/field/unit.log)。[独立服首轮](runs/field/games.log) 287/289，修后定向 8/8 及新增 1/1，累计覆盖 291 个不同场景。350 类与 184 资源全部匹配成品。无开发类混入。
- [36 组介绍与十格 HUD](runs/field/pages.log)和[45 张悬停](runs/field/hover-pixels.log)通过。[实机](runs/field/world.log)在 [6e678c3d](runs/fieldCheck/6e678c3d-2363-4532-929a-1e12f3f7c1ae/frames.txt) 模拟 R 取消和完整施法，魔力 100→88，切第三人称，再由另一施法者封住本地玩家，前进、跳跃不位移，灼热手救出后可走。[同盘重开](runs/field/reopen.log)确认原冰和到期撤冰。[霜边与挖救](runs/field/frost.log)、[三组像素](runs/field/pixels.log)通过。

## 待办

无待裁决项。仅保留分支供用户试玩。未进个人存档，未测公网多人、第三方光影、保护模组或长时间区块卸载。服务端首启生成 server.properties 后正常运行。

- [只读冲突预检](runs/field/preflight.log)对本地 main 无冲突。未向任何分支执行合并。若主线继续前进，重新核对其新增差异。
- 同期 feature/icicle-edge@5e56b00 与本支共改的产品冲突在 ChantResources、ClientChant、BookEffects 和 ModItems。将来若合并，水中级按 ID 排在冰霜击、冰霜刃、冰结领域，三个截短原文特例为水流、冰霜刃和冰结领域。两支都把教材数改成 22，Git 不会提示这个错误，若仅同时增加这两术应为 23，记得同步 MergedSpellBookGameTests、README 与注册表。图鉴、检查脚本及文档另见预检。
- 同期 fix/heat-hand-snow-stop@1013978 的产品冲突在 HeatHandCast.product。合并时应先按领域冰来源恢复，再处理该分支普通雪与冰的规则。此处不预先引入其他分支玩法。

## 踩过的坑

- [单撤与复原](runs/field/proof.log)保留检查，仅在隔离副本替换修复。首次悬停末尾逗号导致编译失败，已由源码契约提前拦截。两处无伤害色名单、咒文、灼热手接线均单撤后报目标错误，逐次恢复后通过。首次隔离工具缺水弹耗魔输入已纠正，未算入证据。
- 旧瞄准在近世界底部被 32 格远端否决，还允许天花板当作地面。[旧类实服](runs/field/aim-red.log)这两条明确断言失败。恢复 776 份输入后[同组 8 项通过](runs/field/aim-green.log)，含空天和 32／32.001 格边界。
- 暂停掉落物自身 tick 仍能由玩家触发拾取。[单撤拦截](runs/field/pickup-red.log)实服出现穿冰拾取，恢复后[同测试通过](runs/field/pickup-green.log)。复验期间 README 新增实机图链接，导致隔离脚本尾部对账提示差异。[单独核对](runs/field/rescue-audit.log)确认仅此文档，生产和测试未变。
- 透明冰内部不易辨认冻结。[单撤霜边再启动客户端](runs/field/frost-proof.log)游戏流程仍过，但霜边像素为 0／0／0，准确失败。恢复同一源文件后使用已验实机截图，冻结前／中／挖开后为 0／3480／0。无需重复启动已验证样本。

---

## 旧主线交接｜以下仅代表当时状态

# HANDOFF · 冰霜刃 Icicle Edge｜2026-12-30

## 当前状态

已完成，保留独立工作树 `D:/Develop/mtr-icicle-edge` 及 `feature/icicle-edge`，**不要合并或推送**。基于本地 main@b938374，功能提交 302cef9，后续仅补交接。无待裁决玩法。[实机四图](docs/player-media/guide/icicle-edge.png) · [正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [进度](NOTES.md) · [用户裁决](RULES.md)

| 核验 | 结果 |
| --- | --- |
| 正式包 | [Wrapper 构建](runs/edge/build.log)、[源码](runs/edge/spin-restored.log)和[成品契约](runs/edge/jar.log)通过。[对账](runs/edge/audit-final.log)为 345 类、183 资源。SHA-256 `2d42e20da329a046c34f09b1dcee5b804e7896df7de5b063e705350de124a528` |
| 单测与独立服 | [定向 16](runs/edge/target.log)与其余 200 个 JUnit 无重复。独立服[首轮 291/293](runs/edge/server.log)，两项样本修正后[定向 2/2](runs/edge/clock-restored.log)，覆盖全部 293 项。没有重跑已通过的无关场景 |
| 实机 | [临时平坦世界](runs/edgeCheck/b63a051a-8049-4770-8b70-dd25af5affe5/result.txt)实际授术、按 R 中断及完成，魔力 100→88。腰高横切 5 格，5 件白桦木板，15.5 格处厚墙完好。25 帧，[前视及旁观各 21 个角度样本](runs/edge/pixels.log)均向前转动，确认手前、旋刃、消散与快捷栏 |
| 教材及界面 | [中英文三档各三尺寸](runs/panelCheck/57a20f14-4f9d-4abc-ac89-2518509d4116/descriptions.tsv)共 36 组，含改键、[K](runs/panelCheck/57a20f14-4f9d-4abc-ac89-2518509d4116/MagicPanel.png)、[书](runs/panelCheck/57a20f14-4f9d-4abc-ac89-2518509d4116/PrimerScreen.png)、图标、冷却和容量。[22 本只读](runs/edge/covers.log)、[封面逐像素比包](runs/edge/cover-pixels.log)、[45 组悬停像素](runs/edge/hover-pixels.log)通过 |

## 已改文件

- [玩法](README.md)、[规格](docs/specs/2026-12-30-icicle-edge.md)和[计划](docs/plans/2026-12-30-icicle-edge.md)。新号默认 10 魔，试玩可先用 `/mushoku mana max @s 100`、`/mushoku mana fill @s`，再 `/mushoku spell learn @s water_icicle_edge`。书只读。
- [平面扫掠与碎片](src/main/java/com/azhi/mushoku/magic/core/IcicleEdge.java)、[服务端](src/main/java/com/azhi/mushoku/magic/runtime/IcicleEdgeEntity.java)、[材料标签](src/main/resources/data/mushoku_tensei_reborn/tags/block/icicle_edge_cuttable.json)。固定发动时身体中心和水平朝向，宽 5 格，20 刻走 32 格，每目标一次 11 点。取全刃最近挡点，厚度按朝向折算相邻格，斜向也看对应后层。先验权限、事件与状态，沿用原版掉落表。多道隔空薄墙可连续切开，厚墙或硬材挡停并碎裂，按发动位置穿过封锁结界两壁。
- [月牙模型](src/main/java/com/azhi/mushoku/client/vfx/IcicleEdgeRenderer.java)、[原文](src/main/resources/assets/mushoku_tensei_reborn/chant/water_icicle_edge.json)和书页共用插画。设定只有截短中英文，沿用水流用法按 160、60 刻呈现同一原文，6 刻无咏唱不显示。已核 [85 帧参考采样](runs/edge/ref.jpg)，沿用 orbital-laser Crystal Bloom 的晶体生长、切面及碎片运动，[许可](src/main/resources/META-INF/licenses/orbital-laser.txt)随包。
- [11 项 GameTest](src/gameTest/java/com/azhi/mushoku/magic/runtime/IcicleEdgeGameTests.java)、[单测](src/test/java/com/azhi/mushoku/magic/core/IcicleEdgeTest.java)、[快速契约](tests/contracts.py)以及 [实机驱动](dev/edge/check.gradle)、[帧检查](dev/edge/verify_frames.py)。需要重新取样时用 Wrapper 的 `--offline --project-cache-dir .gradle/edgeCheck -I dev/edge/check.gradle runClient`。面板驱动使用 `-PedgePages`。

## 待办

无待实现或待修项。仅保留分支。[只读预检](runs/edge/preflight.log)列出 main 与本支结果，以及同基线并行工作树的逐文件三方预览。后者含未提交改动，只代表当时磁盘内容。冰结领域与本支共改水书顺序、咏文、施法表现与悬停。其他新术也改了清单、计数和检查，将来集成以实际术式数为准，并保留各支条目。未进个人世界，未验证公网多人、第三方光影和领地模组。

## 踩过的坑

- 390 宽中文书页三档都曾出现句号独占一行。缩为按键后 16 字。[隔离单撤文案及悬停样本](runs/edge/quick-proof.log)分别退出 1，恢复 768 份输入后通过。
- 自动截短的样本应将完整、截短各置 365。第 20 刻已经到达 32 格，前一刻在 30.4 格。[单撤前置和采样修正](runs/edge/proofs.log)分别命中 FULL 误用和取样过晚。原样恢复后 2/2。
- 隔离树只撤后层保护命中[厚墙首层丢失](runs/edge/thickness-red.log)，单撤掉落命中[泥土掉落缺失](runs/edge/drops-red.log)，恢复后[三项通过](runs/edge/blade-restored.log)。主树与功能树始终保留修复。
- 初次侧拍时 PNG 写盘漏过中段。已推迟写盘，保留[实际间隔回放](dev/edge/java/EdgeFrames.java)。重复位置包会使距离驱动的角度倒退，现用连续客户端时间。[撤回转角修正](runs/edge/spin-proof.log)命中倒转风险，恢复通过。面板、隔离服较成品只差最后改过的渲染器与其内部 Section，最终世界和教材检查与正式包逐字节一致。

---

# HANDOFF · 沙暴｜2026-12-30

## 当前状态

**已完成，未合并，未推送。** 独立树 D:/Develop/mtr-sandstorm，分支 `feature/sandstorm`，本地主线基点 `b938374`，功能 `e7c5ce3`。本交接提交只增加跨结界 GameTest 与记录。保留整支。玩法裁决已全部落实，详见 [RULES 首节](RULES.md) 与 [过程账](NOTES.md)。

[正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [游戏预览](runs/sand/preview.jpg) · [K 面板](runs/panelCheck/08bff119-b6c5-460e-897d-a72bcde8badd/MagicPanel.png) · [书页](runs/panelCheck/08bff119-b6c5-460e-897d-a72bcde8badd/PrimerScreen.png) · [悬停](runs/textbookCheck/c1573431-556d-482f-90b7-b11ca61bde1f/zh_cn-19.png) · [提交及冲突快照](runs/sand/preflight.json)。日志、临时世界、包与隔离副本留在本工作树，Git 仅跟踪[玩家指南四联图](docs/player-media/guide/sandstorm.png)等项目内容。

## 已改文件

- `earth_sandstorm` 接入 Spell、SpellEffects、ModItems、正式数据与专用书封。授术用 `/mushoku spell learn @s earth_sandstorm`，需至少 63 点可用魔力。准星取发动一刻最近生物脚下或碰撞面，土落弹共用 EarthTarget。无命中不收取成本。
- Sandstorm、SandstormField、SandstormView 分别负责纯时钟和范围、服务端判定、原点及时钟同步。每场自然存续 960 游戏刻，离线不绑人，不写维度存档。圆柱从命中高度向上 12 格，按眼位入场和头顶遮盖计时。伤害走原版 magic，保留原版免疫、伤害间隔和减伤，不改氧气值或施加额外推力。躲到树冠或房顶下可避伤，风沙仍遮挡视野。
- ClientSandstorm 在手掌聚砂，场地半分辨率体积渲染按场景深度截断，近处与外沿都有飞砂。参考 [Sand_Cloud 抽帧](runs/sand/reference.jpg)，移植 orbital-laser@bd5351c 的 mod/shaders/hurricane.wgsl 中 hu_dust 与 hu_volume 算法，见 [MIT 声明](src/main/resources/META-INF/licenses/orbital-laser.txt)。沿用原版音效。无公开专属咒文，已按裁决补写中英八段，截短取末三段。
- [契约及成品](runs/sand/product.log)、[定向单测 8](runs/sand/unit.log)和[构建剩余 207](runs/sand/build.log)、[独立服 288](runs/sand/games.log)与[新增穿界 1](runs/sand/seal.log)均通过。两次单测无重合。JAR SHA-256 为 `73d2aa778db5c006e82ffa544ff6bd137af95815e7f3d5929918bc1ae33d10ae`，[对账](runs/sand/audit.log) 346 类、185 资源与最终世界客户端产品一致。
- [双语 36 组](runs/sand/panel.log)与[悬停 45 组](runs/sand/hover-pixels.log)使用同版 UI 和语言，后续只变动世界表现的 ClientChant、ClientSandstorm 和沙暴片元着色器。[世界实机](runs/sand/world-detail.log)按 R 取消再发动，100→37，露天 20→18→16，进玻璃顶保持 16。含另一施法者、散场和 HUD 计时的 [14 帧](runs/sandstormCheck/c3a626f6-79a3-4395-a179-6fbfa78e7dbd/samples.txt)及[像素检查](runs/sand/pixels.log)通过。

- [结界专项](src/gameTest/java/com/azhi/mushoku/magic/runtime/SandstormBarrierGameTests.java)走实际施法入口。阵内起手失败，魔力仍为 100。退至阵外后穿过近壁和远壁，落点为远端生物脚下，魔力变为 37。第 90 刻阵内和远端的两只猪均从 10 点降至 8 点，原结界仍封锁。此项单独运行，未改动发行包。

### 下次接手时核对

- [设定表](docs/setting-bible/魔术设定.md)的圣级三档对应咏唱 20、8、0.5 秒和冷却 3、2、5 秒。按主线格式，[K 与书页正文](runs/panelCheck/08bff119-b6c5-460e-897d-a72bcde8badd/descriptions.tsv)展示完整档，书本悬停并列三档。截短时改键样本为 F8。无需修改设定存档。
- 本机的 `runs/` 和 `build/` 不随 Git 提交。分支保留了[四帧指南](docs/player-media/guide/sandstorm.png)、[时序单测](src/test/java/com/azhi/mushoku/magic/core/earth/SandstormTest.java)、[六项场地测试](src/gameTest/java/com/azhi/mushoku/magic/runtime/SandstormGameTests.java)与上方结界专项。实机驱动在 [dev/sandstorm](dev/sandstorm/check.gradle)。
- 此次预检对照本地 `main@b9383744`。以后若任一分支变化，在沙暴树运行 `git merge-tree --write-tree --name-only --no-messages main HEAD` 查看新结果。该命令只预测已提交内容，其他工作树中的未提交改动需另查。

## 待办

没有待开发或待裁决项。用户只授权独立分支与预检，任何合入都需新指令。功能对本地 main 预览无冲突，含交接的最新结果查 [preflight.json](runs/sand/preflight.json)。其中 committed_preview 只看提交，snapshot_conflicts 还含当时工作树中未提交的同路径文本。同期石弹、岩炮弹、冰系和风系新增术须保留各自登记，特别检查书目总数、同级 ID 次序、咏唱加载列表、图标与提示、悬停、开发驱动和契约。两支同改为 22 本可能自动合并却漏计，最终按正式 JSON 数量对账。未改这些分支。未验公网联机、音量听感或外部光影与模组兼容，未进个人世界。

## 踩过的坑

- 只改历史书目一行会漏掉正式清单。新增契约同时检查正式土系行与书数。[四处单撤](runs/sand/fast-proof.log)分别触发书目、树冠、重施 ID 与错图断言，再恢复 775 个原始输入。
- 透光不等于露天。隔离副本只将 MOTION_BLOCKING 替换为 MOTION_BLOCKING_NO_LEAVES，独立服[唯一失败](runs/sand/leaf-red.log)为 Sandstorm penetrated the leaf canopy，恢复原实现后[同组六项通过](runs/sand/leaf-green.log)。
- 只画距相机五格内的砂粒会让墙外看不到卷砂。改从视线进入风沙的位置开始采样。[单撤实机](runs/sand/wall-proof.log)保留相同检查，两次均真实渲染，撤回时亮暗像素 0/0 退出 1，恢复 776 个输入后 2200/1959 退出 0。开发驱动 [dev/sandstorm/check.gradle](dev/sandstorm/check.gradle) 支持 `-PwallOnly`，配合 `python dev/sandstorm/verify_sandstorm.py runs/sandstormCheck/<运行号> --wall-only`。
- 已验内容输入未变化时直接沿用证据。构建过滤只位于 runs/sand/remaining.gradle，不改变普通构建。单独启动独立服仍用 Wrapper 的 runGameTestServer。

## 原主线记录

# HANDOFF · 岩炮弹 Stone Cannon｜2026-12-30

## 当前状态

**本支已完成，仅做预检，不合并、不推送。** 工作树 `D:/Develop/mtr-stone-cannon`，分支 `feature/stone-cannon`，自本地 `main@b9383744` 派生。功能提交 `17717634`，后续仅更新账本与计划。[全部进度](NOTES.md) · [用户裁决](RULES.md) · [实机图](runs/cannon/stone-cannon-preview.png) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar)

- 土系中级，常规发射 12 魔力。完整、截短、无咏唱依次 8、3、0.3 秒，冷却 0.5、0.5、1 秒。只做用户选定的常规射击，越级注魔另立任务。
- 试玩用 `/mushoku spell learn @s earth_stone_cannon`。新角色先用 `/mushoku mana max @s 100` 和 `/mushoku mana fill @s`。首次授术自动入栏，其余用 K 装栏、V 换术、按住 R 发射。教科书只读。
- 发射时锁定准星方向，直径半格，每刻 4 格，前缘最远 48 格。穿过生物，每个有效目标最多受一次 14 点。不破块，遇阻碎裂。能穿过对准的 1×1 洞口、阵外起手能穿整座封锁结界。沿用土术对同队、创造、盔甲架和禁用 PvP 的保护。

## 已改文件

- [设定依据](docs/setting-bible/魔术设定.md)未改。[规格](docs/specs/2026-12-30-stone-cannon.md) · [计划](docs/plans/2026-12-30-stone-cannon.md) · [玩家说明与四图](README.md) · [术式](src/main/resources/data/mushoku_tensei_reborn/spell/earth_stone_cannon.json) · [三段原咏文](src/main/resources/assets/mushoku_tensei_reborn/chant/earth_stone_cannon.json)。
- [参数和碎石运动](src/main/java/com/azhi/mushoku/magic/core/earth/StoneCannon.java) · [逐刻扫掠与同步](src/main/java/com/azhi/mushoku/magic/runtime/StoneCannonEntity.java) · [掌前、飞行、撞击](src/main/java/com/azhi/mushoku/client/vfx/StoneCannonRenderer.java) · [弹体和气流](src/main/java/com/azhi/mushoku/client/vfx/StoneCannonMesh.java)。四段本地 WebP 共 405 帧，动效参考，未将动画素材编入成品。碎石阻力和下坠适配 orbital-laser@bd5351c 的 rod.wgsl，沿用[MIT 许可](src/main/resources/META-INF/licenses/orbital-laser.txt)。
- 接入教材 `spell_book_earth_stone_cannon`、独立封面、K 与书页共享的双语介绍和像素图、悬停、HUD、练习与选术。正式目录本支共 22 术、22 本，土系 5 门。无新存档字段，起手协议 v5，联机两端需同版。
- [契约](tests/contracts.py) · [九项服务端场景](src/gameTest/java/com/azhi/mushoku/magic/runtime/StoneCannonGameTests.java) · [教材价格测试](src/gameTest/java/com/azhi/mushoku/magic/runtime/MergedSpellBookGameTests.java) · [临时世界客户端](dev/stone-cannon/java/StoneCannonCheck.java) · [截图检查](dev/stone-cannon/verify.py)。

## 待办

本轮无待裁决玩法。按用户要求保留分支，先报告。分支指针和逐对冲突路径见[最终报告](runs/cannon/conflicts.md)及[机器记录](runs/cannon/preflight.json)。主线仍是本支基线。七条同期分支分别预检，未尝试组合合并。若之后收到集成授权，应区分初级石弹 `earth_rock_bullet` 与本术，保留各自接线，按合并后的真实目录重算总数、各系数目、README 未来清单和书架排序。勿用各单支的固定数量覆盖本支教材价格测试。

## 踩过的坑与验证

- [首轮独立服](runs/cannon/build-server.log) 287/288，唯一失败为旧测试固定 21 本。改为在正式术式目录中排除两门测试术，再按 ID 比对书架与 10 魔力可用术式。隔离撤回该修复和贯穿去重，分别命中[旧书架断言](runs/cannon/price-red-server.log)和[边界重复伤害](runs/cannon/pierce-red-server.log)，后者 100→72。逐次还原 772 份输入，恢复后[定向 2/2](runs/cannon/restored-tests.log)。另[补测 3/3](runs/cannon/extra.log)贴墙、在途升起土枪、队友保护、斜射与空射，累计 291 个不同场景，未重复跑全服。
- [布局单测 5 项](runs/cannon/layout.log)和新增单测 2 项通过。[增量构建](runs/cannon/release.log)及[最终测试编译](runs/cannon/test-compile.log)成功。[防回退记录](runs/cannon/proof.log)另含术式清单和书数，清理未来清单、K 装栏和 V 换术后[四项撤修](runs/cannon/readme-proof.log)命中并还原。[成品契约](runs/cannon/jar.log)和[对账](runs/cannon/audit.log)确认 342 个产品类、183 份资源与三套实机及恢复副本一致。JAR SHA-256 `6ca6779a4b11ba4f11286ac350ef3467fd27522196c587c0f57badef6894a047`。
- [K 与书页](runs/cannon/pages.log) 36 组，中英、三档、改键与 640/390/320 宽，十格、冷却、图标通过。[悬停像素](runs/cannon/hover-pixels.log) 45 组。第 18 格封面匹配 604 像素。[世界实机](runs/cannon/world.log)取消未扣，实按 R 一发两人各 20→6，红玻璃完好，魔力 100→88。[17 帧目录](runs/stoneCannonCheck/32f40903-0bae-407f-b2e5-76d7bea2a92f/frames.txt)含第一人称、第三人称和侧面来弹。[空场对照](runs/cannon/world-pixels.log)散场差异为零。真实公网多人、个人世界、第三方光影与其他模组未验。
- 原版速度包单轴上限 3.9，故同步原始方向和起点。使用 `tickNonPassenger` 推进测试实体，不能只调实体的 tick。验图命令见 [check.gradle](dev/stone-cannon/check.gradle)，对应截图目录运行 `python dev/stone-cannon/verify.py runs/stoneCannonCheck/<运行目录>`。证据和参考仓库仅在本地被忽略的 runs/cannon 下，不随源码提交。

# HANDOFF · 石弹 Rock Bullet｜2026-12-30

## 当前状态

独立树 D:/Develop/mtr-rock-bullet，分支 `feature/rock-bullet`，来自本地 `main@b938374`。按用户要求只预检，禁止合并和推送。[正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [实机预览](runs/rock/stone-gallery.jpg) · [裁决](RULES.md) · [过程](NOTES.md)

## 已改文件

- [注册与数据](src/main/resources/data/mushoku_tensei_reborn/spell/earth_rock_bullet.json) · [参数](src/main/java/com/azhi/mushoku/magic/core/earth/RockBullet.java) · [弹道](src/main/java/com/azhi/mushoku/magic/runtime/RockBulletEntity.java) · [表现](src/main/java/com/azhi/mushoku/client/vfx/RockBulletRenderer.java) · [原创咒文](src/main/resources/assets/mushoku_tensei_reborn/chant/earth_rock_bullet.json)。设定未公开该术咒文，用户已选项目补写三段。MIT 来源 orbital-laser@bd5351c 的 strike.wgsl，随包注明。
- `/mushoku spell learn @s earth_rock_bullet`，按住 R。土初级，4 魔，直击 6。直径 1/8 格，60 格/秒，前缘 24 格，首碰即碎，无爆炸或改块。沿用土系 365 次练习和 100/40/5 tick 三档，冷却 0/4/10 tick。中英书页、K、悬停、HUD 已接线，联机用同版。

## 待办

功能提交 `99a0b25` 与本地 `main@b938374` [只读预检](runs/rock/conflicts.log) 无冲突，基线仍是主线 tip。未合并，未推送，无待裁决玩法。未动个人世界或其他工作树。

- 已提交的同期分支与本支逐对检查。冰霜刃 `feature/icicle-edge@5e56b00` 有 7 条路径，冰结领域 `feature/icicle-field@7919067` 有 5 条，均含 ChantResources、教材数量测试、面板驱动和契约。灼热手 `fix/heat-hand-snow-stop@1013978` 有 4 条，仅三份账本及契约。详见上方日志，committed conflicts 后的 1 是 Git 退出码。
- 尚未提交的工作树只作同基线三方文本对照。取样时沙暴、爆音冲击波、真空波、岩炮弹各有 17、13、8、13 个潜在冲突路径，冰结领域含未提交部分为 6 个。结果随开发变化，不能当作未来集成结果。合并前以当时版本重新检查。
- 后续若另获合并授权，按合集目录重算 22 本、初始可负担 8 门、各系数目以及 94 项未来清单。重点保留 `earth_rock_bullet` 独立于岩炮弹和土针鼠的效果、名字、咒文和手部接线。

## 验证与注意事项

- [最终源码与包契约](runs/rock/final-jar.log) 通过。JAR SHA-256 为 `02b4e9320446ab5c86b9f699e80a1e5a096033d18fe24ca57aff50ec591779fd`，343 类、183 资源。正式包与最终旁观开发运行的产品字节一致，开发驱动未入包。
- [JUnit 分组和成品对账](runs/rock/product.log) 8 + 207 无重复，215/215。独立 [GameTest](runs/rock/games.log) 289/289，含新增 7 项。[构建](runs/rock/build.log)之后仅客户端受击面取光更新，[重打包](runs/rock/jar-light.log)。服务端和单测所测逻辑未变。
- [介绍 36 组](runs/rock/pages-fixed.log) · [五尺寸 K](runs/rock/full-panel.log) · [悬停像素 45 组](runs/rock/hover.log) · [22 本只读和命令同步](runs/rock/books.log) · [封面逐格对账](runs/rock/covers.log)。[施法实机](runs/rock/live.log)与[像素](runs/rock/c5ef4503-9577-4efd-baf0-27168805adc3.log)先验证掌心、三档、侧射、HUD 和清场。[后续旁观](runs/rock/observer.log)专测修正后的命中亮度、遮挡、追踪与退出。使用 [dev/rock-bullet](dev/rock-bullet/check.gradle) 临时世界，参数 `-ProckObserver` 切到旁观，`-ProckBulletPages` 用于 dev/panel。
- [源码 9 组和独立服撤修](runs/rock/proof.log)与[实机取光撤修](runs/rock/lights.log)均在隔离副本完成。撤掉眼位首段检测仅薄玻璃场景失败，恢复 6/6。撤掉外侧取光时有碎屑但亮色像素为 0，恢复 84。截图、日志和包在本机工作树保留。未进入个人世界，未验公网联机、第三方模组或光影。

## 以下为起点历史

# HANDOFF · 爆音冲击波｜2026-12-30

## 当前状态

本地 `feature/sonic-blast` 位于 `D:/Develop/mtr-sonic-blast`，从 `main@b938374` 建树。功能提交 `ba97b57`，其后补齐规格、计划和三份账本。**未合并、未推送，保留分支。** 最终提交和各并行树的冲突路径见[预检](runs/sonic/preflight.json)。[玩法](README.md) · [裁决](RULES.md) · [进度](NOTES.md) · [规格](docs/specs/2026-12-30-sonic-blast.md) · [计划](docs/plans/2026-12-30-sonic-blast.md)

新角色先用 `/mushoku mana max @s 100`、`/mushoku mana fill @s` 和 `/mushoku spell learn @s wind_sonic_blast`。首次授术自动入栏，已有其他术可在 K 加入，V 换术。按住 R，发动时锁准星，松键开始冷却。风上级，32 魔，三档 12/5/0.4 秒，冷却 1/1/2 秒。上级不能破封锁，阵外发动可穿过两侧界壁。

[实机四图](docs/player-media/sonic-blast.jpg) · [本地正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [成品对账](runs/sonic/audit.log)。包 SHA-256 为 `e947a4c16e2adfc9f714a316565840f2ef76661394cca0f32b4733593dfa42d2`。最终世界和第二次撤修恢复副本的产品输出均与正式包 345 类、186 资源一致。较早面板及悬停只差波面、实体、破墙相关类和片元程序，UI 和文案相同。联机双方应使用同一版。

## 已改文件

- [波面](src/main/java/com/azhi/mushoku/magic/core/SonicBlast.java)、[实体](src/main/java/com/azhi/mushoku/magic/runtime/SonicBlastEntity.java)、[破墙](src/main/java/com/azhi/mushoku/magic/runtime/SonicBreach.java)和当时的可破标签 `sonic_breakable`（见 7db6736b）。16 刻推进 32 格，圆形断面扩至 15 格，每条路径至多三层。第一层破开后不忘记已消耗层数。平射保地、容器和不可破格保留。两种模式都用空手掉落。每个目标一次 20 点，顺施法方向 1.6 格/刻，加 0.35 格/刻上抬，计入击退抗性。
- [客户端](src/main/java/com/azhi/mushoku/client/vfx/ClientSonicBlast.java)和[气浪着色器](src/main/resources/assets/mushoku_tensei_reborn/shaders/core/sonic_blast.fsh)按 Sonic_Blast.webp 取聚气、迅速扩张、卷浪和散尘。移植 orbital-laser 的波区判定、切线衰减和折射思路，[许可](src/main/resources/META-INF/licenses/orbital-laser.txt)随包。服务端同步位置、角度、施法起点、年龄与最近破口。命中刻限制重复扬尘。
- 登记第 22 术、实体、效果和独立只读书。设定无风系公开咒文，按用户裁决补写[原创中英五段](src/main/resources/assets/mushoku_tensei_reborn/chant/wind_sonic_blast.json)。K 和书共用四项介绍、96 像素图和完整时长，书封 64 像素。快捷栏与 HUD 沿用十格。
- 保留[契约](tests/contracts.py)、[纯逻辑](src/test/java/com/azhi/mushoku/magic/core/SonicBlastTest.java)、[独立服场景](src/gameTest/java/com/azhi/mushoku/magic/runtime/SonicBlastGameTests.java)、[临时世界](dev/sonic/check.gradle)和[像素检查](dev/sonic/verify_frames.py)。面板驱动使用 `-PsonicPages`，悬停使用 `-Ptooltips`。实机取证用 `.\gradlew.bat --offline --project-cache-dir .gradle/sonicCheck -I dev/sonic/check.gradle runClient`，随后 `python dev/sonic/verify_frames.py runs/sonicCheck/<运行号>`。

## 待办

本支无剩余开发或玩法决策。**仅报告，不合并。** [功能预检](runs/sonic/preview.json)对 main 无冲突。[完整预检](runs/sonic/preflight.json)包含文档。对未提交的并行工作树，读取当时的文件副本做三方比较，状态会随其他分支更新。

- 并行六支 icicle-edge、icicle-field、rock-bullet、sandstorm、sonic-boom、stone-cannon 各自与本支有代码冲突。注意共用物品顺序、咏文分组与时长、K 插画与介绍、效果和实体、悬停、GameTest 和契约。另有 heat-hand-snow-stop，功能提交与其无产品冲突。
- 若日后另行授权同时集成七个新术，按本次快照应有 28 术、28 书和 28 套咒文。水 10、火 7、风 2、土 7、治愈 1、结界 1。真空波是风中级，排在本术前。新角色 10 魔可负担数将因土初级石弹从 7 到 8。多支都单独写成 22 时 Git 可能不报冲突。此为预估，需随最终数据确认。
- 未进用户个人世界。未验证公网联机、第三方领地插件、第三方光影或多新术同时运行。未重复未变整套测试。构建与取证文件仅在本机。

## 踩过的坑

- [斜射初次失败](runs/sonic/edge-initial.log)在 X=-3、Z=14 遇到一排两砖多扣一层。按射线主轴去重，排除候选格本排。隔离副本只撤 `spent`，[快检](runs/sonic/edge-red-clean.log)及[独立服](runs/sonic/edge-red-server.log)都命中原错。[恢复契约](runs/sonic/edge-green-contract.log)与[恢复服务端](runs/sonic/edge-green-server.log)均通过。首版 Git 路径转义漏复制七份中文文件，已补回，采用仅报一错的快检日志。[完整文件摘要](runs/sonic/restored.log)
- [第二次实机](runs/sonic/world-impact.log)出现跳帧时错过碎屑。改为保留最近实际命中，客户端按命中刻去重。取证先存帧，结束再编码。撤回材质保留时[快检](runs/sonic/impact-red-contract.log)和[独立服第 14 刻读取](runs/sonic/impact-red-server.log)均报错，[恢复后同一检查通过](runs/sonic/impact-proof.log)。服务器专测场景第 9 刻先碰玻璃，实机场景同一刻先碰砖后碰玻璃，只同步首个破口。
- 验证记录有[源码](runs/sonic/contracts.log)、[布局 5 项](runs/sonic/layout.log)、[新单测 3 项与构建](runs/sonic/product.log)、[包契约](runs/sonic/jar.log)。独立服分次覆盖[首批 14 项](runs/sonic/server.log)、斜射 1、延迟 1 和[额外 3 项](runs/sonic/extra-server.log)，共 19 项。筛选仅在忽略目录按方法保留 GameTest 注解，正式 GameTest 源集也已完整编译。
- [双语介绍 36 组](runs/sonic/panel.log)、[悬停 45 组](runs/sonic/hover-pixels.log)、[最终实机](runs/sonic/world-final.log)、[22 帧及同步数据](runs/sonicCheck/bd6ba94c-f520-4b99-95af-fda0b63868ef/frames.txt)、[HUD 与气浪像素](runs/sonic/pixels.log)通过。旁观为临时世界另一位施法者。

## 原主线交接

# HANDOFF · 真空波｜2026-12-30

## 当前状态

**已完成，未合并、未推送。** 独立树 D:/Develop/mtr-sonic-boom，分支 feature/sonic-boom，基于本地 main@b938374。游戏与验收代码在 518d41f5，分支 tip 另含交接。唯一新增术为风中级真空波 Sonic Boom。没有待用户裁决的玩法。

- [快速试玩](README.md) · [实机图](docs/player-media/guide/sonic-boom.jpg) · [正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [逐步记录](NOTES.md) · [裁决](RULES.md) · [最终冲突预检](runs/sonic/preflight.json)
- 新角色默认 10 点魔力。管理员先用 `/mushoku mana max @s 100` 和 `/mushoku mana fill @s`，再用 `/mushoku spell learn @s wind_sonic_boom` 授术。默认 R 按住发动。已有其他术时，在 K 的风系中级页加入快捷栏，用 V 切换。教科书只读。双端需同版，联机未做公网实测。
- 设定中风系无公开咏唱，中英三段为项目原创。每次 15 魔力，刃宽 4，锁定发动准星，40 格/秒，最远 32 格，可仰俯。每个目标至多一次 11 点，平地无抗性实退 3.985 格。刃心可过偏心 1×1，墙挡两翼，阵外攻击贯穿结界且不破界。

## 已改文件

- [风刃判定](src/main/java/com/azhi/mushoku/magic/runtime/SonicBoomEntity.java)与[纯逻辑](src/main/java/com/azhi/mushoku/magic/core/SonicBoom.java)复用火断的连续弧刃求交，扩展速度、射程和末刻 Y 投影。风伤单独登记投射物和 no_knockback，命中时应用定向推力、抗性与 NeoForge 否决。无破块、爆炸或点燃。
- [客户端](src/main/java/com/azhi/mushoku/client/vfx/ClientSonicBoom.java)和 WindBladeMesh 处理聚风、上卷刃脊、尾流、命中和消散。着色器移植 orbital-laser@bd5351c 的 hash21、vnoise，[许可](src/main/resources/META-INF/licenses/orbital-laser.txt)随包。新增像素图、封面、三段咒文、双语介绍及悬停。沿用 v5 起手、风系熟练度和十格 HUD。只读设定未动。
- [单测](src/test/java/com/azhi/mushoku/magic/core/SonicBoomTest.java)、[独立服](src/gameTest/java/com/azhi/mushoku/magic/runtime/SonicBoomGameTests.java)、穿界及书架检查、[契约](tests/contracts.py)、[面板](dev/panel/check.gradle)、[实机驱动](dev/sonic-boom/check.gradle)及[画面复查](dev/sonic-boom/verify.py)。本树取证目录由 Git 忽略。
- [test build](runs/sonic/product.log) 215/215，含 PanelLayout 5 项。首次独立服 289/290，修正假人后[完整 290/290](runs/sonic/travel.log)。调整推力和画面后按影响面分次验[平地与墙](runs/sonic/regression.log)、[战斗 3 项](runs/sonic/final-combat.log)和[新增站稳目标 1 项](runs/sonic/ground-proof.log)。不能把分次验证写成最终整套跑了 291 项。
- [首轮英文 18 组](runs/panelCheck/07d7c4c8-e3b1-4d35-b7a1-48fc4dadb664/descriptions.tsv)、[新版中文 18 组与快捷栏](runs/sonic/zh.log)、[K](runs/panelCheck/3a848328-b4a5-473a-962f-19532852012e/MagicPanel.png)、[书](runs/panelCheck/3a848328-b4a5-473a-962f-19532852012e/PrimerScreen.png)、[悬停 45 组](runs/sonic/hover.log)。两次界面所用编译目录和成品的资源与 UI 类相同，仅早于四个风刃运动和渲染类的最终调整。
- [真实客户端](runs/sonicCheck/745f061f-f4f8-41f6-9c81-8da05a43a068/result.txt)在新建平坦世界按 R，取消后 100，完整、截短、无咏后 85/70/55。移动 4.53 格，正面、侧翼、洞后、墙后生命 9/9/9/20。[逐帧](runs/sonicCheck/745f061f-f4f8-41f6-9c81-8da05a43a068/samples.txt)共 1832 条，[像素](runs/sonic/visual.log)含第一、第三人称、横向旁观、实墙及消散。旁观为同机观察另一施术者的弹道，未验独立远端。
- [最终 jar](runs/sonic/package.log)及[组合契约](runs/sonic/jar.log)通过。SHA-256 为 `e50a9dd285e29f06b9e089f17a96c2b67583d9f97a91d9b7f9d88bc89f6d0b1a`。[逐字节核对](runs/sonic/audit-final.log) 343 个产品类、187 份资源与最终实机和已恢复的测试服相同，22 术、22 书、22 咏文，开发类不入包。

## 待办

按用户要求止于冲突与完整性报告。主树 main@b938374 无冲突。[预检](runs/sonic/preflight.json)使用 git merge-tree 检查已提交版本，未提交的同期工作另读工作区文件做三方预览。未合并任何分支。下次若实际集成，先核对当时的 main 和分支 tip，以下六树结果只针对本次快照。

- 同期 feature/sonic-blast、feature/icicle-edge、feature/icicle-field、feature/rock-bullet、feature/sandstorm、fix/heat-hand-snow-stop 存在交叉改动。以预检中的实际分支名和文件路径为准。维护 ModItems 时风中级真空波应在风上级爆音冲击波之前，水火之后、土之前。重算书架总数、可用数、README 和描述清单。保留各术的咏文时长、伤害类型、图标、独立效果、实体、悬停和许可。
- 本工作树无剩余实现项。未验公网多人、第三方光影、跨模组组合，未进入个人存档。

## 踩过的坑

- [旧中文介绍](runs/sonic/panel.log)在 390 书页和 320 K 三档共六处孤字。窄页改为按键后 16 字以内。先前临时副本缺 dev 和文档目录的失败不算证据。补齐后[单撤短句或 no_knockback](runs/sonic/proof.log)均仅目标断言退出 1，恢复 733 份输入后各退出 0。
- NoAI 会跳过原版移动，不能用来量距离。保留 AI，仅将自主行走速度置零。第一次筛选脚本的正则转义多了一层，导致副本重跑整套，后来加注解计数与目标名称断言。[单撤样本修正、推力校准、侧墙保护](runs/sonic/regression.log)依次命中无移动物理、仅 3.502 格、穿墙受击。每次复原 488 份输入。
- [首轮实机](runs/sonic/client.log)站稳村民只退 3.363 格。落地后原版仍留下负 Y 速度，现仅抵消地面向下余速，保留空中动量。保留先站稳再挨打的断言，[只撤地面补偿](runs/sonic/settled-red.log)失败，恢复后[实退 3.985 格](runs/sonic/settled-green.log)。
- 正视弧刃会投影成横线。保留上缘卷起、下沿贴判定面。[旧平面](runs/sonic/flat-before.log)弧高占比 0.008 失败，成品 0.032 通过。[隔离替回旧网格](runs/sonic/lip-check.log)两端接线准确失败，恢复通过。复查用 `python dev/sonic-boom/verify.py runs/sonicCheck/745f061f-f4f8-41f6-9c81-8da05a43a068`。

## 历史主线交接

# HANDOFF · 五支修复与优化集成｜2026-12-30

## 当前状态

**已合入本地 main，未推送。** 基线 `765d1e6`，隔离候选 `953a1a3`，主树[快进至 b8c0e0f](runs/five-fixes-1230/fast-forward.log)，补充构建检查 `a4ec363`。五支单独预检均无冲突。组合涉及 79 条路径、10 条共改，三份账本和冰霜击 GameTest 共四处冲突已解决。[版本和来源](runs/five-fixes-1230/pin.json) · [逐次冲突](runs/five-fixes-1230/merges.json) · [合并重放](runs/five-fixes-1230/candidate-branches.log)

主树已刷新三套 ModDev 参数，[构建](runs/five-fixes-1230/main-build.log)、[源码](runs/five-fixes-1230/main-contracts.log)与[正式包契约](runs/five-fixes-1230/main-jar.log)、[JUnit 212/212](runs/five-fixes-1230/main-product.log)、[独立服 282/282](runs/five-fixes-1230/main-games.log)通过。[正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 含 338 类、177 资源，[对账](runs/five-fixes-1230/main-restored-audit.log)确认与主树及修复后的面板所用产品一致。后续改动只涉及构建、检查和文档，成品摘要未变。

| 分支 | tip | 双亲合并 | 核验结果 |
| --- | --- | --- | --- |
| fix/confinement-inbound-attacks | 44170ff | 5a14499 | 阵外攻击按发动位置逐阵穿过两侧，烟花和普通箭保留碰撞。土针鼠、土落弹、火焰放射实按 R/V 命中，保留封锁 |
| feature/flame-slice-1x1 | 8302583 | 803193a | 火断刃心能偏心穿过 1×1，射程 24，实墙仍遮挡两翼 |
| feature/ice-burst-thaw | 9e7357b | 4e1aae1 | 冰霜击七枚大冰锥一次齐射，40 格/秒，每目标一次 14。冰击掌前碎冰，灼热手瞄准 4 格、半径 5 格一次融冰，保暖 12 秒 |
| fix/flood-flush-origin | f50a783 | ba2c839 | 水流从身前第 1 格开始，避开原站位，走进浪里正常入水，独立水源保留 |
| fix/healing-tree | 15e22db | 71e8495 | 植物模式认可有来源的树首次失叶或失木，各种破坏来源均可，限 6000 游戏刻，生存和创造均能修复 |

## 已改文件

- [构建脚本](build.gradle)在 classes 前校验运行目录。改动该逻辑时运行 `python tests/runtime_resources.py`，在独立临时目录覆盖首次构建、复用配置缓存、混入旧文件和恢复。已验证[七个入口](runs/five-fixes-1230/main-task-graph.log)及[增量构建](runs/five-fixes-1230/main-guard-build.log)。
- 合并保留各支产品、测试、实机工具、指南和裁决。见 [RULES](RULES.md)、[玩法](README.md) 及 [NOTES](NOTES.md)。21 门魔术和 21 本书，起手协议 v5，因实体生成与冰锥快照变化，联机双方须使用同一版。
- [快速契约](tests/contracts.py)校验九种攻击的发动位置、烟花分流、起点同步及存档字段。有当前树 Wrapper 编译输出时，`--jar` 比较正式类字节。加固冰霜击原冲突测试，增设远壁后新墙、火断穿阵与洞口、融水和回流共存三项 GameTest。[森林实机](dev/healing/java/ForestCheck.java)重开后同时验证原站位和独立流水。
- 候选 [212 项单测和 9 套客户端输出对账](runs/five-fixes-1230/candidate-product.log)、[282 项独立服](runs/five-fixes-1230/joint-games.log)、[K 双语各五尺寸](runs/five-fixes-1230/panel.log)、[介绍 756 组](runs/five-fixes-1230/c-descriptions.log)和[悬停像素 43 组](runs/five-fixes-1230/c-hover-pixels.log)通过。
- 实机日志含[穿界](runs/five-fixes-1230/c-inbound.log)、[火断](runs/five-fixes-1230/c-slice.log)、[齐射](runs/five-fixes-1230/c-icicle.log)、[冰击](runs/five-fixes-1230/c-ice.log)、[旁观](runs/five-fixes-1230/c-observer.log)、[灼热手](runs/five-fixes-1230/c-heat.log)、[水流](runs/five-fixes-1230/c-flood.log)、[治愈](runs/five-fixes-1230/c-healing.log)。在本机独立树 D:/Develop/mtr-five-fixes-1230 的 runs 下保存截图和临时世界。穿界驱动取自穿界支本地 runs/inbound，未进发行包。

## 待办

本批已完成，无待裁决玩法。保留五支和隔离证据。未进入个人存档，未验公网多人、第三方模组与外置光影。下文分支历史中的“未合并”仅指各支单独交接时的状态。

## 踩过的坑

- 冰霜击的一支仍断言近壁挡停，另一支仍用两轮计时。整合后改验七锥一次穿界，9 格样例第 5 刻命中，施术者发射后入阵不改结果。只撤回发动位置仍能编译、旧契约放行，新契约和两条实服断言均失败，恢复 755 份文件后通过。[15 组撤修与故障注入](runs/five-fixes-1230/proof.log) · [旧类定位](runs/five-fixes-1230/archive-red.log)
- 临时源能按时清除仍可能回灌。使用 `-PforestLeaf` 生成未重开的存档，按 [34 个文件的摘要](runs/five-fixes-1230/restart-input.json)复制两份。单独改错 Origins 的读取后实机报回水，复原后初刻 178 有归属，到期 275 后仅对照水保留，树恢复 60 格并再次记录损伤。[重开红绿记录](runs/five-fixes-1230/restart.log)
- 主树面板旧缓存多出结界旧书四件，processResources 仍报告最新。[隔离撤修](runs/five-fixes-1230/residue-proof.log)准确列出四个路径，移出后[主树面板](runs/five-fixes-1230/main-panel-restored.log)通过。后续遇到同类问题保留摘要，沿用原缓存和初始化脚本运行 `cleanProcessResources verifyRuntimeResources`。另见[缺件对照](runs/five-fixes-1230/missing.log)和[配置缓存撤修](runs/five-fixes-1230/cache-proof.log)。
- 本机 merge-branch-runtime-repair 已补穿界、时序、同盘对照、过期类、运行目录与缓存复用验证。[技能检查](runs/five-fixes-1230/skill-resources.log)通过。以下旧日志路径只适用于原工作树。

---

# HANDOFF · 修复治愈｜2026-12-30

## 当前状态

本地独立工作树 `D:/Develop/mtr-healing-tree`，分支 `fix/healing-tree`，从本地干净的 `main@765d1e6` 新建。功能和测试提交 `7f86824`。交付时取本支完整 tip，含规则、计划和交接。**未合并，未推送。**

- [玩家说明](README.md) · [本次实机拼图](runs/heal/tree-repair.jpg) · [正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [逐步记录](NOTES.md) · [最终冲突预检](runs/heal/preflight.log)
- 选中治愈，左 Alt 选「植物」。树首次损伤后 5 分钟内，瞄准 5 格内的残叶、残干或原树根正下方的地面，按住 R。一次接回整树，成功消耗 4 魔，允许再采。不能瞄空或隔墙。原来的自己、他人、三档、书、快捷栏和协议 v5 沿用。
- 有来源的自然树和栽种树都可用。保留严格来源，启用治愈前未登记的旧树和手搭木料不补认。缺少来源时有专门提示。周围仍会燃烧，只替换树木缺口里的火。详见 [RULES](RULES.md) 和 [验收规格](docs/specs/2026-12-30-healing-tree.md)。

## 已改文件

- [GrownTrees](src/main/java/com/azhi/mushoku/magic/runtime/GrownTrees.java) 去掉玩家 BreakEvent 和木头前提，沿用 TreeBlockMixin 在实际方块替换时取原状态。首次损伤包含被破坏的那一格，连续损伤不续期。整树未加载、建筑占位、实体阻挡或权限拒绝不强放。沿用 grown_trees 和 tree_cuts，未新增存档或协议。
- 双语语言资源更新 K 与只读书共用介绍、失败提示。[玩家指南三模式图](docs/player-media/guide/healing-modes.png) 的前两格来自同基线主树实机 2aa5aade，植物来自本支 9917848e，三处均与本次游戏字体核对。[图片检查](dev/healing/verify.py) 和 [客户端驱动](dev/healing/check.gradle) 已保留。
- [源码契约](runs/heal/contracts.log)、[JAR 契约](runs/heal/jar.log)、[定向单测和构建](runs/heal/build.log)通过。Wrapper 用 `test --tests "*HealingTest" --tests "*ModeHudTest" --tests "*PanelLayoutTest" build`，12/12。独立 `runGameTestServer` 先跑 [17 项](runs/heal/server-1.log)，再单跑新增 [2 项](runs/heal/source-server.log)，合计 19/19。检查放在 [HealingDamageGameTests](src/gameTest/java/com/azhi/mushoku/magic/runtime/HealingDamageGameTests.java)、[HealingSourceGameTests](src/gameTest/java/com/azhi/mushoku/magic/runtime/HealingSourceGameTests.java) 和原治愈测试。测试样本共用 HealingTestSupport 与 SpellTestContent。
- [双语书页及 K 实机](runs/heal/pages.log) 36/36，含改键和窄屏。[实按攻击、Alt 和 R](runs/healingCheck/9917848e-4550-4f21-a4cd-ebef468da643/result.txt) 14 帧，生存损一叶、创造损一木，同一棵橡树魔力 20→16→12，练习 2 次。[HUD 和施法像素](runs/heal/pixels.log)通过。[天然白桦保存](runs/heal/forest.log)和[重开](runs/heal/reopen.log)只缺一叶，重开后瞄准残干成功，核对 60 个方块和再次砍伐。
- [撤修证据](runs/heal/proof.log)仅在隔离副本恢复原版登记条件。[原症状](runs/heal/red-server.log)有 7 条精确失败，[恢复后](runs/heal/green-server.log)同组 8/8。首损、火焰、中文与英文介绍分别撤修，源码契约先失败再通过。逐次核对当时 741 份输入。另有[指南旧图验证](runs/heal/guide-proof.log)。
- [成品对账](runs/heal/audit.log) 336 个类与测试运行版本相同，176 份资源里仅中英 tree_aim 在实机后补上了未找到修复记录提示。最后改的两句已核对成品，未重启客户端。JAR SHA-256 `26E83D62C32505D6BEB8CF0503FC23948B0E457D636A5A8774346A2B6D41D541`。

## 待办

本轮无剩余开发和玩法裁决。按用户要求只预检，不合入 main。本支与 main 的预测结果和本支文件树相同，无代码冲突。同期火断、冰霜击与冰击及灼热手、攻击入界、水流起点四个工作树按当时磁盘内容预览，只有 NOTES、RULES 或 HANDOFF 冲突。各支仍可能变化，未来集成前按实际 tip 核对。[预检日志](runs/heal/preflight.log)注明哪些工作树包含未提交修改。未在其他分支执行合并或改写文件。

## 踩过的坑

- 旧实机先砍原木再接回整树，漏掉「只有一片叶受损」。手搭替代木的老断言也曾假定非玩家移除不留记录。本支先确认原树损伤有记录，再清掉该记录，验证手搭木不能另开窗口。
- 本地实机用 `dev/healing/check.gradle` 加 `-PtreeDamage`，再用 `python dev/healing/verify.py runs/healingCheck/<该次目录>`。天然单叶样本用 `-PforestLeaf`，然后 `-PreopenForest=<该次 UUID>` 仅重开一次。本机保留重开前的样本 runs/heal/forest-input。不进入个人档。
- 当前仅针对治愈范围验证，未重跑无关整套，未验公网多人、第三方自定义树、领地或光影。严格来源依赖原版 TreeFeature，离线独立服公钥请求超时未影响本次断言。首次新测试编译失败已修复，不计撤修证据。build 和 runs 为本机忽略目录。

## 原主线交接

# HANDOFF · 水流起点｜2026-12-30

## 当前状态

工作树 D:/Develop/mtr-flood-flush-origin，独立分支 fix/flood-flush-origin，基线为本地 main@765d1e6，功能提交 e20463c。**未合并，未推送。** 用户确定紧邻第 1 格起浪，只阻止这一股水回灌释放时的站位。玩家走进水里仍按原版处理。见[规格](docs/specs/2026-12-30-flood-flush-origin.md)、[计划](docs/plans/2026-12-30-flood-flush-origin.md)及[进度](NOTES.md)。

## 已改文件

- FloodFlush 从释放时碰撞箱在前方占用的最外格计起，横跨两格或四格也避开身体。只在成功放置或续期后登记归属。FloodOrigin 记录固定站位与该次水流的传播，FloodSpreadMixin 在原版放水前判断。水低于脚底后不再追踪。FloodWater 的 Sources 仍只负责清理法术水源，新增可选 Origins，不会把流水当作水源清除。记录随水消失，另设时间上限以免自然水接管后永久保留。
- [README](README.md)、[规则](RULES.md)、双语 flood_hint 和 tests/contracts.py 同步。保留 21 门、三档、消耗 12、原有冷却和十格 HUD。中级水流共 20 排，末排宽 17、深 5，前沿推一次，逐排 100 刻撤源，沿用原版灭火和熔岩反应。
- [定向单测与初次构建](runs/origin/build.log)水流 3 项与布局 5 项通过。补齐客户端与保存测试后，[独立服原场景与读档](runs/origin/server.log) 7/7，[新站位检查](runs/origin/final-green.log) 3/3。用本地 Gradle 初始化脚本 existing.gradle、new.gradle 分开筛选两个测试类，均带 SpellTestContent。未重跑无关场次。
- [临时世界日志](runs/origin/world.log) · [逐刻样本](runs/floodCheck/614209e2-82a4-4f30-af7d-6d9b78b4669d/samples.txt) · [四图](runs/origin/flood-origin.png) · [像素](runs/origin/world-pixels.log)。实按 R 取消后 100，施法后 88。两端均站立 69 刻未湿未移，向前后双端入水。首排 +1，峰值 1100 源，305 刻测区流水为零，到 400 刻仍为零。原站位全程未进水。
- [英文与初版中文](runs/panelCheck/5f8edec5-1392-4b39-a1c5-e17c1eadaf3a/descriptions.tsv)与[成品中文](runs/panelCheck/eb041726-efda-45ae-b7d2-44e0a1d53020/descriptions.tsv)覆盖 R／F8、三档、320／390／640 宽的书页与 K 面板。[成品面板](runs/origin/zh-compact.log)含横栏、选中、缩略图、冷却。中文压到按键后 16 字，修掉 320 宽末行孤字。
- [最终打包](runs/origin/compact-build.log)沿用定向单测。[源码及包契约](runs/origin/compact-jar.log)和[逐文件核对](runs/origin/compact-audit.log)通过。[正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 ec6f28e24428e6ec1a100c1ff798ed312911f5d0dd7c511219135eadefc6c0c1。成品与最终面板 338 类、177 资源一致，与世界和隔离服仅中文介绍缩句不同。构建物和实测日志在本工作树。

## 待办

本次无剩余任务。用户只要冲突与完整性报告，不授权合并。功能提交对 main 的预测树等于本支树。[含交接文档的预检](runs/origin/preflight.log)另列同期分支，含尚未提交的文件快照。若之后有新提交，按新的共同基线核对。不把其他工作树的进度或历史合并授权沿用到本支。

## 踩过的坑

- 仅排除施法者受推或脚下水源都拦不住普通流水。保留 FloodOriginGameTests。在[隔离副本](runs/origin/final-proof.log)只把 FloodFlush.java 换回 765d1e6，正向第 5 刻 level=1，斜向当刻 level=0，对照场景在独立水源放入前第 12 刻 level=8。命中 3 项原错，退出 1。恢复全部 743 个输入，原命令退出 0。另[单撤两种提示与加载声明](runs/origin/check-contract.log)各先失败再恢复通过。主线旧包比较另有换行差异，按成品对账去除换行差异后列清单。
- 原驱动出浪后传送玩家会漏掉回流。现仅移动观察镜头，单独设置头部朝向。首次镜头偏转导致画面验证失败。第 185 刻首排仍有流水，第 275 刻整片仍有流水，均已撤源。按[逐刻诊断](runs/origin/runoff.log)分开检查水源和流水，保留 400 刻观察，不以未测到流水代替退净。
- 存档验证覆盖新旧 NBT 读写，没有实测重启、长时间卸载、公网多人或第三方流体模组，未进个人存档。以下内容属于原主线。

# HANDOFF · 三术优化｜2026-12-30

## 当前状态

本支 `feature/ice-burst-thaw` 在 D:/Develop/mtr-ice-burst-thaw，基线为本地 `main@765d1e6`，功能提交 `147c5cf`。所有请求已完成。未合并、未推送。请保留独立工作树，以完整分支 tip 为准。用户只授权检查冲突。无需改旧规格或只读设定。

| 术式 | 本轮处理 | 实机 |
| --- | --- | --- |
| 冰霜击 | 七枚大冰锥一次发射，去除掌前、飞行和碎裂连线。沿锁定准星每刻推进 2 格，32 格约 0.8 秒。飞行中独立扫掠，跨刻去重，每目标一次 14 点。全部停止后优先在中路命中处结算一次威力 3 无火破块，打空不炸 | [四帧](docs/player-media/guide/icicle-break.png) |
| 冰击 | 20 块独立翻转的斜切碎冰汇入原冰块。保留直击 6、射程 24 格、每秒 20 格及原有命中冰刺 | [四帧](docs/player-media/ice-smash.png) |
| 灼热手 | 只在发动时检测 4 格内瞄准的冰雪，球心为命中格，半径 5 格。雪层消失，细雪、雪块、冰、霜冰、浮冰和蓝冰化水，超热维度蒸发。保留 2 格内玩家 12 秒解冻防冻、无伤害 | [三帧](docs/player-media/guide/heat-hand.png) |

## 已改文件

- [规格](docs/specs/2026-12-30-ice-burst-thaw.md) · [计划](docs/plans/2026-12-30-ice-burst-thaw.md) · [裁决](RULES.md) · [过程](NOTES.md)。[首页](README.md)、两种语言、BookEffects、三份实机图与三术一致。原教科书、十格栏、缩略图、咏文、收费、练习、冷却和按键沿用 main。
- IcicleBreak、IcicleBreakEntity、IcicleBreakRenderer 实现一组七路锁点、碰撞与同步。实体快照变为起始刻、焦点、各路方向和停点及结算刻，联机双方应更新到同一包。ClientIceSmash、IceMesh 负责掌前碎冰。HeatHand、HeatHandCast、ClientHeatHand 负责融化、保暖与蒸汽。未新增实体、存档或按键。未改其他术的表现或结算。
- 复现检查见 [契约](tests/contracts.py)、两份单测、两份 GameTest 和 dev 下 icicle、ice-smash、heat-hand 与 textbooks 驱动。实机仅开启新建的临时平坦世界或主菜单。初次 [test build](runs/burst/build.log) 211 项、[独立服](runs/burst/games.log) 257 项。收紧展开后对改动过的几何单测和 [4 个相关场景](runs/burst/affected.log)定向复核，另加[平地](runs/burst/ground-green.log)与[下界](runs/burst/nether-green.log)。共 259 个独立场景，非末版整服又跑一遍。
- [最终构建及全量游戏测试编译](runs/burst/package.log) · [正式包契约](runs/burst/jar.log) · [成品审计](runs/burst/audit.log)。[JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `65fbf95622df9a7c860c3fc89e9676df814dec588c7b3490b24500a6d6863598`。335 个产品类、176 份资源全部匹配本树构建与定向独立服。实机后只将灼热手产物函数设为 private，最早悬停场次另差冰霜击展开值，javap 已确认。构建物和日志均为本机文件。
- [冰霜击](runs/burst/iciclePageFixed.log)、[冰击](runs/burst/smashPages.log)、[灼热手](runs/burst/heatPages.log)各 36 组 K 和书双语介绍，含 320、390、640 宽与默认键和改键。另验[悬停](runs/burst/hoverPixels.log) 43 组、[七锥与 HUD](runs/burst/iciclePixels.log)、[碎冰](runs/burst/facet-contrast.log)与[施法](runs/burst/iceCheck-pixels.log)、[融冰保暖](runs/burst/heatDry.log)和[掌光](runs/burst/heatDryPixels.log)。没有重复跑未变的布局、书封或其他术的客户端场景。

## 待办

无需继续开发。用户要求先报告，**禁止自行合并**。与 main 的独立预测无冲突。最终 tip、主树状态、同时期工作树的可见改动和冲突文件见[只读预检](runs/burst/preflight.json)。未测公网延迟、第三方着色器或保护模组，权限由 NeoForge 事件否决样本验证。

## 踩过的坑

- 首版展开 1.90 格，水平发射时下方两枚提前撞地。现为 1.65 格，实际正面和侧面发射均第 8 刻七枚齐达 15.5 格靶点。恢复 1.90 时[平地断言失败](runs/burst/ground-red.log)，修复后通过。旧 320 宽 K 留下「火。」单行，缩短为 16 字。最初孤字撤修错取测试语言文件，已改按 src/main 选正式资源。灼热手融出的水淹到前置相机，抬高取证机位并检测浸水，原掌光像素标准保留。
- 11 组撤修都保留检查，副本确认失败后恢复。原连线与掌前水流见[前两组](runs/burst/proof-fast.log)，该日志末尾的孤字误样本作废。孤字、英文、悬停、小冰锥以[后四组](runs/burst/proof-more.log)为准。[平地](runs/burst/proof-ground.log)、瞬时结算的[实际首个失败和恢复](runs/burst/proof-flight-green.log)、[旧单格和逐秒补融](runs/burst/proof-heat.log)、[关闭超热判断](runs/burst/proof-nether.log)均命中目标。隔离副本 465 份产品和测试输入逐字节还原。
- 其他并行支暂不属于本次交付。若以后同时集成 `fix/confinement-inbound-attacks`，两边共改 IcicleBreakEntity 和 IcicleBreakGameTests。该支的界壁测试仍有 `volley().last()`、发动即剩 13 血的旧条件，需按最终界壁裁决改用本支飞行与单次伤害时序。不要覆盖另一支的攻击来源判定。其他交接账本也会重叠。主树及其他四树均未被本次改写。

---

以下为基线交接记录。

# HANDOFF · 火断穿过 1×1 洞｜2026-12-30

## 当前状态

本地 main@765d1e6 → D:/Develop/mtr-flame-slice-1x1，分支 `feature/flame-slice-1x1`，功能提交 `3ffffe8`。已完成并保留分支，未合并、未推送。用户裁决允许偏心，刃心从 1×1 洞内通过即可。[规则](RULES.md) · [进度](NOTES.md) · [规格](docs/specs/2026-12-30-flame-slice-1x1.md) · [计划](docs/plans/2026-12-30-flame-slice-1x1.md)

- [构建](runs/flame-slice-1x1/build.log)含火断 10、面板布局 5 项定向单测和全量 GameTest 联编。[源码和 JAR 契约](runs/flame-slice-1x1/contracts.log)用一次 --jar 检查。独立服共 11 项火断相关场景，[恢复后的两项](runs/flame-slice-1x1/restored.log)和[其余九项](runs/flame-slice-1x1/games.log)分开执行。未重跑无关套件。
- [实机施法](runs/flame-slice-1x1/client-cleanup.log)偏心 0.25 格，从洞口与玻璃片穿过，飞至 24 格。前方、侧翼和洞后的目标各剩 15 血，墙后仍有 20 血。封洞后停在 8.41 格。取消与三档耗魔记录 100→96→92→88。[原始采样](runs/sliceCheck/a7cb4182-778b-4f6c-a107-78452d49f7ff/samples.txt)
- [36 组书页与 K 介绍](runs/panelCheck/0d85dc2c-e132-489f-826e-4850ea7210de/descriptions.tsv)含中英文、三种宽度、三档咏唱与 R/F8。[十格实机](runs/flame-slice-1x1/guide.log)先授水弹再授全 21 门，预览火断仍选水弹。[指南图](docs/player-media/guide/spell-bar.png)来自同一临时世界的竖栏和 K 横栏。
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `ac2a9f1821e7c4e20d49b6fe6e4c6d8c0e27e683249239d5cf68103294289451`。[对账](runs/flame-slice-1x1/audit.log)六套输出中 336 类与 176 资源均同包。与基线包相比 13 份文本只差换行，其余差异限于火断实现与两种语言的 flame_slice_hint。日志、原始截图和包仅本机留存。

## 已改文件

- [FlameSlice](src/main/java/com/azhi/mushoku/magic/core/fire/FlameSlice.java)按完整方块在刃宽方向的投影是否覆盖刃心判断通行。贴着两块实墙的接缝仍受阻。[FlameSliceEntity](src/main/java/com/azhi/mushoku/magic/runtime/FlameSliceEntity.java)对近侧目标同样回查实墙。开阔处 4 格刃宽、速度 1.25 格每刻、伤害 5、耗魔 4、平飞方向、结界、土术与客户端表现不改。
- 两份语言只更新火断共用介绍，沿用当前 HUD、快捷栏和 K 面板布局。同步 [README](README.md)、[契约](tests/contracts.py)、[单测](src/test/java/com/azhi/mushoku/magic/core/fire/FlameSliceTest.java)、[独立服](src/gameTest/java/com/azhi/mushoku/magic/runtime/FlameSliceGameTests.java)和[实机驱动](dev/flame-slice/java/SliceCheck.java)。

## 待办

本轮无待开发或待裁决项。[主线预检](runs/flame-slice-1x1/preflight.log)仅比较，不合并。四个同期工作树的[逐文件快照](runs/flame-slice-1x1/peers.log)在代码、语言和 README 上未见文本冲突，账本 NOTES、RULES 和部分 HANDOFF 需整合。冰术分支还改了火断相邻的灼热手表行。结界分支同改 FlameSliceEntity 的基类与发射归属，文本可共存。若以后获授权一起集成，按届时版本复核入界行为与实墙遮挡。此次未联合运行，未验公网多人或第三方模组，未进入个人存档。

## 踩过的坑

- [隔离撤修](runs/flame-slice-1x1/proof.log)保留新断言，仅复原基线两份生产类后，偏心洞口在 4.4104 格被误拦、目标血量 20，两格宽和两项投影测试也失败。单独恢复旧的近侧免查条件会让两侧墙后都掉至 15。只恢复旧介绍时中英文检查各报错。每次还原并核对 575 项输入，恢复测试通过。勿只调通行宽度而保留旧免查条件。
- [首轮画面](runs/flame-slice-1x1/client.log)在第 428 刻仍有 1 白 104 橙的零散火星，刃实体已离场。原版 RisingParticle 最长 44 刻。仅调整开发驱动，从 428 刻起查实体已消失，第 472 刻再截残留，保持原像素阈值。最终消散和遮挡样本均为 0 白 0 橙。

---

# HANDOFF · 封锁结界允许阵外攻击穿过｜2026-12-30

## 当前状态

独立树 D:/Develop/mtr-confinement-inbound，分支 `fix/confinement-inbound-attacks`，本地基线 `main@765d1e6`，功能及测试 `d0f2dd2`。已完成，未合并、未推送。依用户补充，打空的攻击也能穿过远壁。普通箭、烟花、实体出入、禁魔、再施解界和王级破界条件不变。

[可试玩 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 的 SHA-256 为 `169e2303caec686f39aa32ef5be29e90d2a4c5cf25db26125075c0eb187ad568`。联机双端使用同一版。日志、截图、隔离副本和临时世界均只保留在本机。

## 已改文件

- [SpellProjectile](src/main/java/com/azhi/mushoku/magic/runtime/SpellProjectile.java) 固定发动时的身体中心，供服务器和客户端逐阵判断。水弹在第一次瞄准前记录，存盘后能读回。旧存档中已飞出的水弹若没有发动位置，沿用旧碰撞。没有新增法术、输入或玩家存档字段。
- [ConfinementData](src/main/java/com/azhi/mushoku/magic/runtime/ConfinementData.java) 只跳过对应的隐形界壁。水弹、冰击、冰霜击、火球弹攻击档、火断、火焰放射、大火球、土针鼠和土落弹共用。狱炎火弹原本可穿过，未改动。修改 [README](README.md) 和两种语言的 confinement_hint，沿用共用 K、教科书和 HUD。
- [契约](tests/contracts.py) 和 [ConfinementProjectileGameTests](src/gameTest/java/com/azhi/mushoku/magic/runtime/ConfinementProjectileGameTests.java) 等六份 GameTest 保留了检查。隔离副本只撤放行代码至 765d1e6，见[证据](runs/inbound/proof.log)、[契约单项失败](runs/inbound/red-only-contract.log)、[独立服 11 项命中原错](runs/inbound/proof/runs/inbound/red.log)。还原 739 份输入后[同组 12/12](runs/inbound/proof/runs/inbound/green.log)及[另 108 项](runs/inbound/related.log)通过，[分组](runs/inbound/selection.log)不重叠。
- [构建](runs/inbound/build.log)含 211 项单测，另有[源码与 JAR 契约](runs/inbound/jar.log)及[成品对账](runs/inbound/audit.log)。337 类、176 资源和实机输出逐字节一致。临时筛选结束后已恢复[完整测试源编译](runs/inbound/restore-suite.log)。未重跑无关独立服场景。
- [临时世界实机](runs/inboundLive/0d33aac0-ffbe-4489-a9b3-23de31b0357a/check.log)用 R、V 依次发动土针鼠、土落弹、火焰放射。阵内生命 100→80→69→58，阵后 100→89，魔力 100→75→63→51。阵一直保留。[四帧对照](runs/inbound/实机对照.png) · [双语 36 组](runs/panelCheck/e584da3c-48ea-4128-9ea1-2ea72407d3d1/descriptions.tsv) · [K](runs/panelCheck/e584da3c-48ea-4128-9ea1-2ea72407d3d1/MagicPanel.png) · [书](runs/panelCheck/e584da3c-48ea-4128-9ea1-2ea72407d3d1/PrimerScreen.png)

## 待办

只留分支供用户决定。对 [main 的预检](runs/inbound/preflight.log)无冲突。四支同基线预览以[各自 tip](runs/inbound/preflight.json)为准。火断 1×1、治愈修树和水流起点与本支产品无冲突。若以后集成冰术 `feature/ice-burst-thaw`，需对齐 [IcicleBreakGameTests](src/gameTest/java/com/azhi/mushoku/magic/runtime/IcicleBreakGameTests.java) 的封锁结界样例。该支采用单次七枚飞行与 finished()，本支沿用 main 双轮 last()。按相应版本判断飞行结束，保留阵内命中、总伤害 14、结界不消失的断言，勿沿用另一支的近壁挡停预期。各支日志按最新决定归档。没有在此分支集成其他玩法。未验公网多人、第三方模组或个人世界。

## 踩过的坑

- 土针鼠的地刺和大火球的范围伤害能从近壁波及阵内，只看扣血无法确定穿过。检查石弹位置、刺群原点和爆心。土落弹旧版在地面上方 4.125 格停下，需同时比较真屋顶、地面和受伤量。真实弹体步进用 tickNonPassenger。
- 初版英文在 320 宽 K 挤掉冷却行，次版中文数字独占一行。最终单句通过原字体及改键检查。[面板日志](runs/inbound/panel-sentence.log)
- [额外场景](runs/inbound/area.log)中燃烧领域、吹雪和水流通过。两雷初次打到高模板边界，已在宽模板上空核实高度并[单独补验](runs/inbound/weather.log)。豪雷命中 38 且两阵在，雷光命中 60 且仅近阵解除。临时驱动见 runs/inbound，未打进成品。首次测试服生成 server.properties 时有缺文件提示。

---

# HANDOFF · 八支集成｜2026-12-30

## 当前状态

本地 `main` 已从 `55d8dd9` 快进到集成提交 `e117eec`，保留八次双亲合并，随后在主树完成治愈 Alt 中文改名与验证。无需重复合并。八支分开对原基线均无冲突。组合的 177 个变更路径中有 34 个共改，28 个出现过冲突，均已解决。[版本清单](runs/merge-eight-20261230/candidate/pin.json) · [冲突路径](runs/merge-eight-20261230/candidate/merges.json) · [合并重放与来源](runs/merge-eight-20261230/main-branches.log)

| 分支 | 来源 | 合并 | 现行行为 |
| --- | --- | --- | --- |
| feature/confinement-external-break | `da43df4` | `d3e0036` | 阵外按攻击术射程起手锁定首阵，王级及以上发动成功才破阵 |
| feature/flame-slice-level | `49b9b0d` | `62c89c1` | 水平飞行 24 格，居中穿高 1 宽 3 的洞口，实墙遮挡 |
| feature/flamethrower | `f26572e` | `921bbd1` | 16 格、60° 扇形一次火伤 11，墙、水、结界能局部拦截 |
| feature/heat-hand | `cc8884e` | `baba082` | 12 秒保暖，每秒重新取准星，融一格积雪层或细雪 |
| feature/healing | `4c902c4` | `19f8fc9` | 左 Alt 依次显示自己、他人、植物。植物只接回符合条件的树，砍伐记录保留 6000 游戏刻 |
| feature/flood-flush | `f74a806` | `55bef95` | 20 排，最宽 17、深 5，临时水源逐排到期，保留原水 |
| feature/ice-smash | `f4582e4` | `18c169e` | 24 格直射，伤害 6，冰刺仅作表现 |
| feature/icicle-break | `b37b0b7` | `8031eab` | 锁点 32 格，两轮各 7 枚，末轮命中一次无火破块爆炸 |

## 已改文件

- 运行时与注册、咏文、特效、教科书、双语资源和 [README](README.md) 已统一为 21 门和 21 本。保留旧存档的已学、所选、十格与练习，新人初始 10/10。整套授术时第一门是冰击。起手协议 v5，联机双方须使用同一新版。项目与原设定的差异见 [RULES](RULES.md)。
- 修复 `5ac7b21` 补全火焰着色器参数、阵外射程与合并检查。`aad2474` 把树木来源、砍伐及待退水的存档兼容检查保留在 [契约](tests/contracts.py) 和 [森林实机](dev/healing/java/ForestCheck.java)。[三种读取故障](runs/merge-eight-20261230/candidate/restart-proof.log)均用同一份未重开存档复验。
- [九项快速撤修](runs/merge-eight-20261230/candidate/current-proof.log) · [三个射程单测](runs/merge-eight-20261230/candidate/proof-unit.log) · [双冰冷却故障](runs/merge-eight-20261230/candidate/proof-game.log) · [本机技能校验](runs/merge-eight-20261230/check-skill.log)。更新已有 merge-branch-runtime-repair 入口和清单，保留技能库原有工作。
- 用户补充的三个中文短标签只改了 zh_cn.json。英文、说明、顺序、施法与存档不变。[源码契约](tests/contracts.py)按模式检查翻译和 HUD 接线。[实机驱动](dev/healing/java/HealingCheck.java)另绘两幅独立参考字样，[像素检查](dev/healing/verify.py)比较正常和紧凑界面的三组金框和文字。[实机六图](runs/merge-eight-20261230/healing-alt.png) · [隔离撤修](runs/merge-eight-20261230/label-proof/proof.log)
- 主树 JDK 21.0.13.1。[单测与构建](runs/merge-eight-20261230/final-package.log) 211/211，[独立服](runs/merge-eight-20261230/labels-gametest.log) 255/255，[源码](runs/merge-eight-20261230/final-source.log)、[正式包契约](runs/merge-eight-20261230/final-jar.log)、[K 双语各五尺寸](runs/merge-eight-20261230/final-panel.log)和[治愈实机](runs/merge-eight-20261230/hud-pixels.log)通过。[成品对照](runs/merge-eight-20261230/main-product.log)核对 336 类、176 资源及三套运行参数。
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `959e079aebb41152bb000324f013975c73c7884013135bdc8582f0adb42b4eb8`。本轮候选日志已复制到主树 runs/merge-eight-20261230/candidate，截图、日志和构建输出仅保留在本机。

## 待办

本轮已完成，未推送，保留八个原工作树和分支。没有新增玩法裁决。未验公网多人、第三方光影、树种或领地模组，未进入个人存档。

## 踩过的坑

- 纯改名仍需独立核对文字。只退回旧中文时，三次施法均正常，但契约报三个旧名，第一组字样差 78 像素。恢复原字节后两项皆过。首轮隔离样本在取消后目标变为他人并提前中断，未到文字断言，不计为证明。复测用相同驱动和全新临时世界。
- 结界的资格按等级，射程按效果。三门新增攻击的正式等级都低于王级，用高阶测试定义才暴露映射遗漏。未放宽破界资格。火焰形态 4 和 5 需同时检查 Java 参数与着色器采样。十格满栏换入第 11 门时会移除第一门替换术。
- 临时水在玩家进场前可能已过期。用 `dev/healing/check.gradle` 的 `-Pforest` 和 `-PreopenForest=<UUID>` 检查首刻归属、到期与对照水，再逐格还原树。每次重开会改写存档。撤修复验须从同一停服副本分别复制。
- 初轮 K 面板和书籍在补全射程之前运行。最终采用重测的 [面板](runs/merge-eight-20261230/candidate/current-panel.log)、[介绍](runs/merge-eight-20261230/candidate/current-descriptions.log)、[悬停](runs/merge-eight-20261230/candidate/current-hover-pixels.log)和[封面](runs/merge-eight-20261230/candidate/current-cover-pixels.log)。旧版独立分支数据只反映各自的交付时点。

---

以下是八支合入前的原始交接。

# HANDOFF · 冰霜击（Icicle Break）｜2026-12-30

## 当前状态

独立工作树 D:/Develop/mtr-icicle-break，分支 feature/icicle-break，基线 main@55d8dd9。功能提交 0372f46，交接提交含正式数值表登记，后续集成请取完整分支。**本轮不合并、不推送**。规则和用户裁决见 [RULES](RULES.md)，分步进度见 [NOTES](NOTES.md)。

- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `88515ee0feba990a7ea391b82612d4c0f2e40ae0bc5c4270ea3d27a9685eafb0`。297 类、147 资源与本轮 K、书籍和施法实机的产品输出逐字节一致。[对账](runs/ice/audit.log)
- [构建](runs/ice/build.log) JDK 21.0.13.1，定向 test 26/26（含面板 5 项），[源码与成品契约](runs/ice/jar.log)通过。独立 runGameTestServer 按[清单](runs/ice/selection.txt)仅启用 12 项。[首轮](runs/ice/server.log) 11 项通过，修正场地后[单验端点](runs/ice/range.log)通过。合计 12 项，未重跑无关套件。
- [K 及书页双语 36 组](runs/panelCheck/2e7415a6-4fb1-4017-a08c-65a279df664c/descriptions.tsv)、[界面截图](runs/panelCheck/2e7415a6-4fb1-4017-a08c-65a279df664c/MagicPanel.png)、[十格点选](runs/ice/row.log)、[右键 16 本与封面](runs/ice/cover-pixels.log)、[悬停 33 组](runs/ice/tooltip-pixels.log)通过。K 点选含冰霜击与两门雷术间切换。
- [临时世界实机](runs/icicleCheck/f689a4b5-c861-4838-9339-5fac05f981f4/frames.txt)按 R 取消、再完整施法，魔力 100→88，有选中金框、冷却、第一及第三人称结晶、两轮弹道、破块及清场。[八帧拼图](runs/ice/icicle-break.png)为真实帧缩放裁切，最后四格为旁观首轮、末轮和两场退场。[像素](runs/ice/pixels.log)证实横向两轮均绘制，退场冰色清零。旁观为同一客户端看测试施法者，未测公网联机或第三方光影和领地模组。未进个人存档。日志和成品由 Git 忽略，保留在本机。

## 已改文件

- [规格](docs/specs/2026-12-30-icicle-break.md)与[计划](docs/plans/2026-12-30-icicle-break.md)。[玩家入口](README.md)列水中级冰霜击、16 门已实现和 100 项未来。设定档案未改。管理员执行 `/mushoku spell learn @s water_icicle_break`，初始 10 点不足，先提高上限并回满。K 加入，V 选中，按住 R。
- [IcicleBreak](src/main/java/com/azhi/mushoku/magic/core/IcicleBreak.java)与[弹幕实体](src/main/java/com/azhi/mushoku/magic/runtime/IcicleBreakEntity.java)使用发动时的准星和起点，最多 32 格。生效、10 tick 各一次即时射线判定，每轮 7 枚，独立检查扇形展开和会聚两段。每目标每轮至多 7 点水系直击，随准星转向不会改目标。只扣一次 12 魔力，20 tick 退场。末轮以中心弹优先的第一个实际碰撞点引爆一次，打空不炸。复用 FlameExplosion 的方块权限、容器保护与无火、零追加伤害和击退。界壁挡停，不解界。
- [渲染](src/main/java/com/azhi/mushoku/client/vfx/IcicleBreakRenderer.java)按实际裁剪后的同步弹道画聚冰、拖痕和碎片。手部与吹雪共用 IceCrystal，增长与碎片改编自 orbital-laser@bd5351c，见[许可](src/main/resources/META-INF/licenses/orbital-laser.txt)。只用原动图做节奏参考，按帧亮度与轮廓核对，未复制画面。双语浮字取设定原句四段，截短取末两段。K、HUD、书页和悬停共用登记与像素图，沿用命令学习和水系练习。
- 检查保留在 [contracts.py](tests/contracts.py)、[独立服](src/gameTest/java/com/azhi/mushoku/magic/runtime/IcicleBreakGameTests.java)、[单测](src/test/java/com/azhi/mushoku/magic/core/IcicleBreakTest.java)、dev/panel、dev/textbooks 和 [dev/icicle](dev/icicle/check.gradle)。新实机入口为 `.\gradlew.bat --offline --project-cache-dir .gradle/icicleCheck -I dev/icicle/check.gradle runClient`，随后 `python dev/icicle/verify_frames.py runs/icicleCheck/<运行目录>`。

## 待办

本支无待裁决玩法，按要求停在独立分支。主线 55d8dd9 无冲突。[功能预检](runs/ice/product-preflight.log)保留首次快照，[最终预检](runs/ice/preflight.log)按含文档的提交逐一列出冲突路径，包括测试和账本。以下为与各分支的单独比较，未做组合合并。

| 同期分支及提交 | 需留意的正式代码或资源 |
| --- | --- |
| 火焰放射 f26572e | ClientChant |
| 水流（Flood Flush） f74a806 | ChantResources、BookEffects、ModItems |
| 治愈 4c902c4 | ChantResources |
| 灼热手 cc8884e | orbital-laser 许可说明 |
| 冰击 f4582e4 | ChantResources、ClientChant、BookEffects、PaperScreen、ModEntities |
| 封锁结界外部破界 da43df4、火断平飞 49b9b0d | 正式代码无冲突，前者 README 有冲突 |

若以后获准集成，先查看[各支 ID 和耗魔汇总](runs/ice/resume-audit.log)。水流是 water_flood_flush，设定另有水瀑。六支新增术的 ID 各异，冰霜击未与另七支共同改写语言键。按这些提交推算，六术齐备后书架应为 21 本，初始 10 魔力可施放其中 7 门，双语创造栏与生存背包悬停共 43 组。仍要逐项核对 README、三份账本、注册顺序、完整测试清单和面板参数。

[满栏换术用例](src/gameTest/java/com/azhi/mushoku/magic/runtime/MergedSpellBookGameTests.java#L143)当前为原有十格加六门，已通过。若以后把六支的 additions 直接汇成 11 门，original.get(10) 会越界，末段 subList 的起点也会变成 -1。集成时应逐次移出当前首格，按最后十门检查顺序，并独立核对全部已学术同步。这是测试代码的静态预警，未在本支增加术式或改变十格上限。

## 踩过的坑

- 旧实机雷光脚本按第五格取书，加入水中级后错拿豪雷，改为按术式 ID 查。原 32 格测试打到小模板屋顶，撤修实测标记下方 24 格有阻挡。换高模板并断言整条通道净空、恰好 32 格命中与 32.001 格落空。游戏射程未改。
- [七组撤修](runs/ice/proof.log)固定其余输入，依次恢复旧书下标、错接效果、改咏文、删无火说明、换回小模板、改为威力 2、打空仍炸。另有[打开点火](runs/ice/fire-flag-red.log)和[缺少末轮冰色的截图样本](runs/ice/lost-wave-red.log)两组。共九组均命中对应断言退出 1，恢复后同命令为 0，见[汇总](runs/ice/audit.log)。最后一组检验像素脚本识别漏绘的能力。火焰还检查调用开关，避免随机火焰没出现造成假通过。
- 首次独立服缺 server.properties，自动生成后正常运行。初版源码契约日志重定向乱码，正式 UTF-8 的 [包契约](runs/ice/jar.log)包含完整源码检查。没有因日志编码重复跑测试。Gradle 仍有旧 API 弃用提示。

---

# HANDOFF · 水系初级冰击｜2026-12-30

## 当前状态

已完成，未合并、未推送。D:/Develop/mtr-ice-smash，分支 `feature/ice-smash`，基线 `main@55d8dd9`，功能提交 `38acf68`。本轮只做冲突预检。新会话从 [NOTES 当前](NOTES.md)、[RULES 顶部](RULES.md) 和本节接续。

[试玩包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `e247a55907a79c8ee7393be4fe34a907e6d966cd08d63e9d465cb8e84650ad27`。使用 `/mushoku spell learn @s water_ice_smash`，必要时 K 加入栏、V 选中，按住 R。只读书不授术。新档授全部时按同级 ID 顺序首个为冰击，已有玩家的栏位不重排，创造页仍用水弹书图标。

## 已改文件

- [规格](docs/specs/2026-12-30-ice-smash.md) · [计划](docs/plans/2026-12-30-ice-smash.md) · [实机四帧](docs/player-media/ice-smash.png)。[首页](README.md) 分开 16 门实装和 100 项待开发。设定存档原样保留，双语咒文按水系原文四段，截短保留后两段。
- `IceSmash`、`IceSmashEntity` 及注册。每秒 20 格，直径 1 格，最远 24 格。扫掠实际碰撞体和界壁，前缘到程，首碰直击一次 6 点，无控、无改地形。首发耗魔 4，按初级三档时长与冷却结算。撞击法线和起始刻随实体同步，无新存档和自定义包。
- `ClientChant`、`ClientIceSmash`、`IceMesh` 负责跟手、聚水、倒角冰块、冰屑与冰晶退场。适配 orbital-laser@bd5351c 的切面、生长与偏尖，许可位于 META-INF/licenses。双语、独立教科书、书封、悬停、K 目录与十格栏、HUD 和浮字按 main 接入。
- [构建](runs/ice/build.log) 单测 192/192 含布局 5 与冰击 4。[独立服](runs/ice/games.log) 首轮 208/208。背墙修复后[定向服](runs/ice/rear-fixed-game.log) 新增 1/1，另有[图标和全书时长](runs/ice/tab-fixed-game.log) 2/2。按用户要求不重复无关验项。增量[重打包](runs/ice/package.log)、[成品契约](runs/ice/final-contracts.log)、[对账](runs/ice/audit.log)通过。295 类和 142 份资源与修后观察端、后墙测试服一致。
- [面板与书页](runs/panelCheck/ecf8a3fd-eeb4-431b-95c9-036e3816d647/descriptions.tsv) 中英三档、三尺寸各两页共 36 组，含 HUD 图标选中与冷却检查。[十格](runs/ice/row.log) 中文五尺寸同阶前后翻页和点选。16 本[右键](runs/ice/books.log)和[封面](runs/ice/covers.log)通过。[双语与生存悬停](runs/ice/hover-pixels.log) 33 张通过。
- [临时世界](runs/ice/real.log) 实际 R 键绑定，移动中断、三档、第一和第三人称、横飞、命中、退场共 13 帧，20→8 魔力。[图片出处](runs/ice/media.log) 为修正背墙前的正面和侧面场景，后续仅变服务端起步接触。修后 [观察端](runs/ice/observer-fixed.log) 6 窗通过，真实客户端接收两次模拟玩家发射和原版移除、重新追踪消息。测试驱动见 [dev/ice-smash](dev/ice-smash/check.gradle)，另场加 `-PiceObserver`。

## 待办

没有待裁决玩法。保留本支，除非用户明确授权，否则不合并。最终对当前 main 和各并行 tip 的预览树、路径与冲突数见 [日志](runs/ice/preflight.log) 和 [清单](runs/ice/conflicts.json)，仅比较各自已提交版本，不代表多支一起验收。水流、冰霜击、治愈、火焰放射有正式代码冲突，合并时需保留各术注册、咏文载入、共用图标与提示。各支单独写的 16 本与初始可用数不可直接相加，须按合并后术式重新对照。

未进入个人存档，未测公网实人多人、第三方着色器或领地模组。首次测试服缺省的 server.properties 后续自动创建，Gradle 与旧 API 仍有弃用提示。

## 踩过的坑

- 站在石墙后一格格心时，直径 1 格冰块后缘恰贴墙。旧版将背向飞离算成命中，旁观 d482df39 未取得重入样本。只略过零时刻且正远离的接触，面对墙仍须停下。[单撤实服](runs/ice/rear-proof.log) 将固定用例下的实体换回旧版，命中后墙错误退出 1，恢复后退出 0，411 份输入恢复。观察端 1db115f5 重入前后首发同为 7573 个冰色像素，遮挡和结束均为零。该场旧输出 clean=false 为本人场次专用字段，已限制输出并联编。
- 创造页图标、背包雷光样本若按序号取书会错位。水弹图标在[独立服单撤](runs/ice/server-proof.log)命中目标错误，恢复后通过。[另外七项](runs/ice/proof-full.log)逐项撤修、恢复并核对 610 份输入。最初 proof 副本未带 specs 和 plans，已作废。
- 旧术数值迁移清单只覆盖 15 门。新增术独立对照分级表，保留历史存档；全书实服时长检查按正式书清单遍历，排除测试术。runs 和 build 均由 Git 忽略。

---


# HANDOFF · 水流 Flood Flush｜2026-12-30

## 当前状态

本地 `main@55d8dd9` → `feature/flood-flush`，独立工作树 `D:/Develop/mtr-flood-flush`。功能提交 `cd8986d`。**已完成，未合并、未推送**。功能[预览树](runs/flood/feature-preflight.log)与功能提交树一致，含本交接的[最终预检](runs/flood/preflight.log)单存。所有 runs、build 路径均在此工作树。

[实机四帧](runs/flood/flood-flush.png) · [K 面板](runs/panelCheck/b0e3eddd-47f6-47d9-ba9c-27830f417535/MagicPanel.png) · [书页](runs/panelCheck/b0e3eddd-47f6-47d9-ba9c-27830f417535/PrimerScreen.png) · [成品](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [分步与原错记录](NOTES.md)

## 已改文件

- [规格](docs/specs/2026-12-30-flood-flush.md)与[计划](docs/plans/2026-12-30-flood-flush.md)。魔术设定原文只读。名称水流 / Flood Flush，水系中级，12 魔力。档案只给截短词，完整和截短使用同一原文按时长显字，未补写原作。无咏唱不显字。管理员用 `/mushoku spell learn @s water_flood_flush` 授术，默认 10/10 不够，按 README 提高上限再回满。K 加入栏，V 选中，按住 R。
- `Flood` 计算朝向、宽度和浪脊。服务端 `FloodFlush` 按每刻一排推进，开阔平地 20 排，最宽 17 格，深 5 格。只推首次接触的可推动实体，施法者不受这次额外推力，无直接伤害。原版水接管游泳、灭火、溺水和流动。地形和许可限制落水，极热维度不投水。熔岩源可变黑曜石，流动熔岩按原版反应。
- `FloodWater` 只记录临时水源，以维度 SavedData 保存位置和到期刻。重合处续期，供水格不参与无限水源增殖，原水与替换方块保留。到期不主动加载区块。已放水的清理可重启，未推进的浪头不在重启后继续投水。
- `FloodFront` 向附近客户端报告实际浪头，`ClientFlood` 绘制跟手聚水、浪脊、白沫。参考 Orbital Laser bd5351c 的 TsGeo::lag 与 ts_prof，随包 MIT。双方应更新同版。书封、K、HUD、悬停、双语介绍和五段首页见 [README](README.md)。16 门实装、100 项后续。
- Java 21，Wrapper [构建](runs/flood/build2.log)与源码、[成品契约](runs/flood/jar.log)通过，布局 5/5、专项 3/3 分次汇总。[水流服](runs/flood/game1.log) 6/6，[目录服](runs/flood/catalog2.log) 38/38。构建及独立服按影响范围筛选。JAR 和最终实机 296 类、147 资源逐字节相同，详见[对账](runs/flood/audit.log)。
- [临时世界实测](runs/floodCheck/f9037b84-28a4-4682-a4d1-44f8047ff5c9/samples.txt)中断后魔力 100、实按 R 成功后 88。20 排共 1100 源，火 11→0，保留黑曜石。另验[磁盘保存](runs/flood/restart/worldB/saved.txt)与[恢复](runs/flood/restart/worldB/reopened.txt)，重进第 100 刻读到临时水，后续测区水源和流水归零，另埋原有水源保留。中英 K 和书页 36 组、16 本读书与封面、33 组悬停与像素通过。

## 待办

无待裁决项。按用户要求只报告，等待明确指示再合并。若主线有变，重新对新 tip 做只读预检。未跑无关全套或公网多人，未测第三方光影、领地及单独的区块卸载再载入场景。未碰玩家存档。Wrapper 和旧 API 有弃用提示。

## 踩过的坑

- 退水后外流水按原版继续流动，不能以蓝色面积代替水源数量。[六组隔离撤修](runs/flood/proof.log)分别命中悬停行末、雷光书错位、施法分发、斜向投影、五秒残源和实机场地末宽，逐项还原后同检查通过。撤临时水补源限制时真实报错在 5/4/9。
- 地表岩浆会先铺开，接触水变石后挡住浪。实机验满范围时将岩浆埋在地面内。撤回该摆法仅 8 格宽、735 源，恢复 17 格、1100 源。用 `dev/flood/check.gradle` 的命令进独立临时世界，后接 `python dev/flood/verify.py runs/floodCheck/<场次>`。K 与书页用 `dev/panel/check.gradle` 加 `-PfloodPages`。
- 斜向 0.49999999999999994 加 0.5 会进位，保留 Math.round。新增水书后雷光书槽位变化，开发检查只按术 ID 查找。重开检查要在服务端首次世界刻读临时水，玩家进场时可能已经过期。

---

## 以下为主线历史

# HANDOFF · 初级治愈（Healing）｜2026-12-30

## 当前状态

**已完成，未合并、未推送。** 独立工作树 `D:/Develop/mtr-healing`，分支 `feature/healing`，从本地 `main@55d8dd9` 新建。功能与检查提交 `55d639c`。用户本轮明确只查冲突和完整性，不合入 main。交接前再做一次含本文件的只读[冲突预检](runs/healing/preflight.log)。

- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 `484fddc4233861a5819a2aba5194cd94ef34c29a684b04fb4cf95d16a7480b95`。Minecraft 1.21.1、NeoForge 21.1.267、GeckoLib 4.7.7、Temurin 21.0.13.1。联机双方一同更新。
- [玩家指南](README.md) · [三模式 HUD](docs/player-media/guide/healing-modes.png) · [聚光与接树](docs/player-media/guide/healing.png) · [接树三帧](runs/healing/graft.png) · [K 面板](runs/panelCheck/cab78112-62ff-4987-9009-eca8c765f0ac/MagicPanel.png) · [教科书](runs/panelCheck/cab78112-62ff-4987-9009-eca8c765f0ac/PrimerScreen.png)
- 管理员使用 `/mushoku spell learn @s healing_healing`，K 加入栏，V 选术。按左 Alt 选自疗、治疗他人或接树，按住 R。成功耗魔 4，回复上限 6 生命。5 格射线不穿墙。完整、截短、无咏唱分别为 100/0、40/4、5/10 tick。原文保留「治癒。」。
- 用户选定严格来源。只认启用本版后游戏生成或树苗长成的树，包含新树长在旧区块的情形。玩家首次砍掉天然原木后，6000 游戏刻内瞄准残树或原根下的地面。树的原木、根和叶按砍前方块状态回填，不消耗木材，可以再砍。占位或保护否决则整次失败。无效施法不扣魔、不计练习、不进冷却。

## 已改文件

- [规格](docs/specs/2026-12-30-healing.md) · [计划](docs/plans/2026-12-30-healing.md) · [进度与验证记录](NOTES.md) · [裁决](RULES.md)。`git diff --stat 55d8dd9..HEAD` 可看本支清单。
- Spell、SpellEffects、ModItems、ChantResources、SpellMode 与 PlayerChants 接入新术；start_chant v5 记录模式。HealingCast 复核视线与真实回复，HealingBloom 仅成功时同步。ClientHealing 使用两份 WebP 的黄绿聚光、白芯与散光，移植 orbital-laser@bd5351c 的 strike.wgsl 光晕衰减，保留许可。未引入对方 java/。
- TreeFeatureMixin 只取原版生成集合，TreeBlockMixin 追踪实际替换。GrownTrees 存区块来源，TreeHistory 存维度砍伐快照，回填复用 BlockPlacement 事务。手搭的同材原木不能继承来源。已占格、未加载整树、保护拒绝和实体阻挡均不强行回填。不复原蜂巢等方块实体或附挂物。
- 现有 K 与书页共用四项说明和像素图，Alt 金框适配三项及窄屏，单术书右键只读。已更新中英文、封面、悬停、授术和玩家首页。驱动放在 dev/healing、dev/panel、dev/textbooks，服务端及单测在 src/gameTest、src/test，检查留在 tests/contracts.py。

## 待办

本次无待开发或未解决的验收失败。只在用户明确授权后才能合并。当前 main 与功能提交无冲突。同期分支为独立快照，任何一个先合入后均须按最新 main 再查。产品预检的[路径明细](runs/healing/product-preflight.log)显示，喷火、热手和两条冰术有共改 ChantResources，热手还涉及 ClientChant 和 PaperScreen。洪水分支的重叠位于文档和检查。注意汇总实际书目、教科书顺序、术名、咒文行数、练习注册和 10 格限制，保留既有迁移表的 15 项历史范围。

未重复无关测试。未进入个人存档，未测公网多客户端、第三方自定义树、领地与光影。原版以外绕开 TreeFeature 的结构不登记。5 分钟按服务器运行的游戏刻计算，停服时不流逝。证据和 JAR 在本机忽略目录，换树后不能直接引用其他树的 runs。

## 踩过的坑

- [Wrapper 构建](runs/healing/build.log) 复用已通过的[单测 7/7](runs/healing/unit.log)，使用 build -x test compileGameTestJava。[源码与 JAR 契约](runs/healing/final-contracts.log)和[产物对账](runs/healing/audit.log)通过。301 类、151 资源与恢复后的四区块检查服一致。三套客户端与成品只差后加粗树根判定的两个服务端类，相关实服另验。
- 独立服 [7 项治疗与接树](runs/healing/trees.log)、[玩家与否决](runs/healing/outcome-0.log)、[四区块树](runs/healing/trunk-0.log)、[书目和同步 18 项](runs/healing/books-server.log)共 27 项。若重复配置定向服，书目组需包含 FlameExplosionProbe 与 SpellTestContent。初启 server.properties 自动生成，Gradle 报弃用提示。
- [36 组中英介绍](runs/panelCheck/cab78112-62ff-4987-9009-eca8c765f0ac/descriptions.tsv)、[33 组悬停](runs/healing/hover-pixels.log)和[16 本封面](runs/healing/covers.log)通过。初版只会数 31 张，已按清单计数。[真实按键](runs/healingCheck/19d3b567-58de-469d-b180-9fc66843a2a5/result.txt)自疗 9→15、猪 2→8、橡树 61 格，魔力 20→16→12→8。[像素](runs/healing/pixels.log)含选框、光强衰减与第三人称中断。[普通世界白桦](runs/healingCheck/fd8092a9-8184-4ed7-892c-0b11558e9271/result.txt)重启后[接回 60 格并再砍](runs/healingCheck/fd8092a9-8184-4ed7-892c-0b11558e9271/reopened.txt)。
- [六组单撤](runs/healing/proof.log)逐项命中悬停旧计数、注册可见性、治疗否决、缩略图、原咒和模式协议。另在隔离树把着色器放回 JSON 清单，[目标报错](runs/healing/jar-proof-1.log)后[复原通过](runs/healing/jar-proof-0.log)。真实服单撤治疗否决判断，命中[误扣魔或计次](runs/healing/outcome-1.log)后[恢复](runs/healing/outcome.log)。只认单格树根时，命中[对角根瞄空](runs/healing/trunk-1.log)，[恢复](runs/healing/trunk.log)后跨四区块逐格一致。没有用编译错误代替目标失败。

---

以下历史条目属于原主树与各自分支。

# HANDOFF · 灼热手｜2026-12-30

## 当前状态

独立树 D:/Develop/mtr-heat-hand，feature/heat-hand，基于 main@55d8dd9。功能 f577891 及形态分配修正 f785d1f。用户只授权预检与报告，本轮不合并、不推送。[规则](RULES.md) · [进度与证据](NOTES.md) · [成品](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [实机](docs/player-media/guide/heat-hand.png)

## 已改文件

- [规格](docs/specs/2026-12-30-heat-hand.md)及[计划和复验入口](docs/plans/2026-12-30-heat-hand.md)。正式术 fire_heat_hand，火初级，4 魔力，100/0、40/4、5/10 tick。管理员用 `/mushoku spell learn @s fire_heat_hand` 授术。K、V、R 延续原操作。
- HeatHand、HeatHandCast 和 HeatHandView。自身和 2 格内玩家解冻防冻，持续 12 秒，S+0 至 S+220 每秒按当前视线取 4 格内第一格积雪层或细雪。保留冰、雪块，不点火、不伤害。按次付费与计时，同刻至多一格，落空仍保暖。按权限和破坏事件改块。
- ClientChant、ClientHeatHand、FireVolume、burning_place.fsh 及上游许可。K 与书共用 96 像素画，独立 64 像素书封，创造栏第 9 本。实际授术仍限命令。原作未列咒文，三句为用户选定的项目补写。
- 测试和开发驱动详见计划。[实机四帧](runs/heat/frames.png) · [K 与书](runs/heat/pages.png) · [时序](runs/heat/samples.txt) · [打包核对](runs/heat/shape-audit.log)。16 门术、100 项后续设定，未修改设定原档。

## 待办

本轮开发与预检已结束。只报告，保留独立分支。下一步若获单独整合授权，按[预检](runs/heat/preflight.log)逐支处理共用目录、魔术清单、测试、热光分配、语言和文档。其他工作树只比较已提交版本，未引入其代码。未进入个人存档，未测公网双客户端、第三方光影或领地插件。附近玩家、晚追踪与权限拦截由 NeoForge 独立服模拟。

## 踩过的坑

- LivingEntity.pick 取头部朝向，实服转向后可能融错雪，改用实时 getLookAngle。保留[定向撤修](runs/heat/aim-proof.log)。首轮 207/208，补验转向和 4 格边界 2/2，再加头向专测 1/1，共 209 项不同用例通过。
- 中文 390 宽书页孤句号、手腕收势和取暖距离接错均保留[回退证据](runs/heat/proof.log)。中英界面 36 组、悬停 33 组和 16 本书均已验证，勿重复跑相同输入。
- 第一人称低头时世界热光会被前景手臂遮住，偏移应按相机向上，见[撤修](runs/heat/palm-proof.log)。灼热手使用形态 5，扇面预留 4。Java 与 GLSL 两端有[独立检查](runs/heat/shape-proof.log)。Gradle、部分旧 API 和 Pillow 像素遍历接口仍有弃用提示。

---

以下为基线历史。

# HANDOFF · 火焰放射｜2026-12-30

## 当前状态

本地 `main@55d8dd9` → `D:/Develop/mtr-flamethrower` 的 `feature/flamethrower`。功能提交 `c4daa90`，仅预检，**未合并、未推送**。[当前进度](NOTES.md) · [裁决](RULES.md) · [规格](docs/specs/2026-12-30-flamethrower.md) · [计划](docs/plans/2026-12-30-flamethrower.md) · [成品](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [实机](runs/flame/Flamethrower.mp4)

用户确认火中级一次性厚重火团，耗魔 12，1.2 秒推进 16 格，水平 60°，末端全高约 10 格。每个可伤目标每发最多一次 11 点火伤。受遮部分单独被实墙、水或封锁结界挡住。无持续伤、点燃、铺火、爆炸和地形改动。设定档保留旧数值，实际以本次裁决为准。完整、截短、无咏唱分别为 8 / 3 / 0.3 秒，冷却 0.5 / 0.5 / 1 秒。

## 已改文件

- `Spell`、`ModItems`、`ModEntities`、`SpellEffects`、数据与双语资源登记 `fire_flamethrower` 和 `spell_book_fire_flamethrower`。现有指令授术，书只读。创造页第 10 本。新角色默认 10/10，试玩可执行 `/mushoku mana max @s 100`、`/mushoku mana fill @s`、`/mushoku spell learn @s fire_flamethrower`。按 K 加入栏、V 选中、按住 R。
- [几何](src/main/java/com/azhi/mushoku/magic/core/fire/Flamethrower.java)与[权威实体](src/main/java/com/azhi/mushoku/magic/runtime/FlamethrowerEntity.java)按释放位置、朝向和年龄推进。碰撞同一点做扇面和遮挡判断。命中记录只属于本发。6 tick 消散不判伤。
- [客户端](src/main/java/com/azhi/mushoku/client/vfx/ClientFlamethrower.java)使用掌心聚火、火星预算和带场景深度的扇形体积焰。FireVolume 和 burning_place.fsh 分离环形与扇形遮挡表。适配上游 orbital-laser@bd5351c 的 volcano.wgsl，保留 MIT 声明，未使用其 java/ 目录。参考两段 WebP 不入包。
- `MagicUi`、`PaperScreen`、`BookEffects`、`ChantResources`、`ClientChant` 与中英文、独立封面和插画接入当前公用样式。首页[实机图](docs/player-media/flamethrower.png)、16 门实装和 100 项未来设定已同步。未改变已有按键、授术、价格、协议和存档。
- [单测与成品对账](runs/flame/audit.log)、[独立服 43 项](runs/flame/game.log)和[追加队友用例](runs/flame/ally-green.log)、[成品契约](runs/flame/package.log)、[面板双语](runs/flame/verified.tsv)、[书封](runs/flame/covers.log)、[悬停](runs/flame/hover-pixels.log)、[战斗画面](runs/flame/visual-green.log)均已通过。按影响范围验证，未重跑无关全套。测试场使用临时存档，未验真实公网多人、第三方光影、领地保护及其他资源包。

## 待办

本轮已完成。**等待用户明确授权才可合并**。交接提交加入后见[主线预检](runs/flame/preflight.log)。代码和证据保留在本树，runs 和 build 不进 Git。若主线或并行工作变化，重新检查对应差异。

额外比较了同基线并行工作区。下表只描述 UTC 05:59 的[只读快照](runs/flame/parallel.json)，含未提交文件。它们不在当前 main，后续实际冲突随提交变化。

| 并行分支 | 可能需要协调的内容 |
| --- | --- |
| feature/healing | ChantResources 的加载清单与时长、面板驱动、书籍与同步测试、账本 |
| feature/flood-flush | 面板驱动、咏唱和书籍 GameTest、契约、首页和账本 |
| feature/flame-slice-level | 教材悬停预期、首页和账本，合入时按实际火系等级和 ID 调整次序 |
| feature/confinement-external-break | 快照只见首页和账本的文本冲突 |

## 踩过的坑

- 原设定表为每 0.5 秒一次、共四次。用户明确改成一次 11 点。手部动作结束后不持续引导，不能复用大火球的爆炸入口。投射物上下文必须保留，空碰撞上下文会漏掉封锁结界。
- 四句咒文截短会从英文连词开始，最终三句，截短仅念术名。初版中文在 320 宽 K 留下孤字。修复后 18 组中文和原场 18 组英文逐项对账，原场与最终包只差那条中文介绍。HUD 和面板共用缩略图。开发入口 `dev/panel/check.gradle -PflamethrowerOnly`，只测中文加 `-PzhOnly`。
- [快速撤修](runs/flame/proof.log)与[数量检查](runs/flame/counts.log)覆盖悬停分支结尾、角度、原文和两处文档计数。[专服及中文实机撤修](runs/flame/withdraw.log)覆盖逐发去重、实墙、水、结界、队友、窄屏换行。中文原错可查[原始结果](runs/flame/proof/runs/panelCheck/1c63318d-2ed9-449f-bf46-8223a6250f10/result.txt)。日志只保留本机。首次独立服缺少 server.properties 后自动生成，Gradle 与部分 API 仍有弃用提示。
- `dev/flamethrower/check.gradle` 的临时世界实按 R，观察另一名模拟施法者的侧向射击和整墙遮挡。加 `-PrecordSpray` 录制游戏刻，`python dev/flamethrower/verify_flames.py runs/sprayCheck/<运行目录>` 核对真实画面。将侧面展开帧换成同场空景命中[负例](runs/flame/visual-red.log)，还原通过。剪辑范围与原始图见[帧表](runs/flame/frames.log)，试录取消段的第 22 刻未采到，四段选取区间连续。

---

## 以下为原主线交接

# HANDOFF · 火断平飞｜2026-12-30

## 当前状态

本地 main@55d8dd9 → 独立工作树 D:/Develop/mtr-flame-slice-level，分支 `feature/flame-slice-level`，功能提交 `a91561c`。**已完成，未合并、未推送**。新会话先看 [NOTES 当前](NOTES.md)、[裁决](RULES.md)、本节与 git status。以下历史只适用于原工作树。

- 用户选定从眼高按释放时的水平方向飞 24 格，每刻 1.25 格，末步 0.25 格。居中可穿高 1 格、宽 3 格的洞口，半砖、楼梯、玻璃片和栅栏可穿。刃身等高，刃长和对敌宽度 4 格。实墙遮住两翼后的目标，完整玻璃、双半砖、结界和土术仍能拦截。耗魔 4，每目标 5 点火伤一次。
- [本地 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 的 SHA-256 为 `999e2f980e0531fd9ea814fb0810e5f88a7b118aae647db651f19a18082a0ac1`。包与日志留在本工作树，未提交。见 [正式包与实机逐项对账](runs/slice-level/audit.log)。

## 已改文件

- [FlameSlice](src/main/java/com/azhi/mushoku/magic/core/fire/FlameSlice.java) 共用水平几何、通道投影、最后一步和射程平面。[FlameSliceEntity](src/main/java/com/azhi/mushoku/magic/runtime/FlameSliceEntity.java) 去掉俯仰对发射的影响，保留同步位置。普通完整碰撞体与魔法防御分开处理，外翼沿飞行方向检查实墙遮挡。[客户端](src/main/java/com/azhi/mushoku/client/vfx/ClientFlameSlice.java) 从掌边起使用同一朝向。没有改动其他法术、咏唱、存档或键位。
- [README](README.md) 的火断段落与 [K、HUD 实机图](docs/player-media/guide/spell-bar.png) 已更新。新版中英 K 和教科书共用介绍，书籍悬停从原有 BookEffects 读取新射程。定向 [36 组介绍](runs/panelCheck/b8d8ee87-fb7b-4b99-9078-05391614e271/descriptions.tsv)、[双语悬停](runs/textbookCheck/9410963b-7d24-4fa6-87e8-7b81be51b8ba/hover.txt)、[实际十格栏](runs/rowWorld/1cd6a4ca-cf22-4a89-ba7c-148f729a1e15/steps.txt) 通过。未改共用布局。
- FlameSliceTest 9/9。FlameSliceGameTests 与 ConfinementProjectileGameTests 的火断项按不同用例分次共 10/10。源码、JAR 契约、[构建](runs/slice-level/final.log) 和全部 GameTest 源码联编通过。保留 tests/contracts.py、dev/flame-slice 和 dev/textbooks 的检查。[施法](runs/slice-level/client.log) 覆盖 R 取消、三档、移动、侧向来刃、1×3、24 格、命中、实墙遮挡与消散。另测 [入场](runs/sliceTracking/a000a3ce-2749-47a5-a134-76659f7fa6ed/samples.txt) 和 [退场](runs/sliceTracking/870e23a3-d171-42e0-9de8-b5b172b7deb4/samples.txt)。

## 待办

本轮无待开发项。用户要求检查后只报告，保留分支，未经新指示不合并。功能提交相对 main@55d8dd9 无冲突。含文档的最终结果见 [预检](runs/slice-level/preflight.log)，其他并行工作树只读快照见 [逐项冲突](runs/slice-level/siblings.log)。若合并目标或同名文件有新改动，按新版本重查。并行工作树未实际合并或联合运行。未进入个人存档，未测公网多人和第三方方块模组。

2026-12-30 14:08 本机的七个同基线快照含未提交改动。火焰放射（feature/flamethrower）和灼热手（feature/heat-hand）均在 dev/textbooks/java/TooltipCheck.java 的火断行旁插入新术，合入时保留各新条目并保留火断的 `5 24 4 25`。灼热手另在中英 flame_slice_hint 后添加 heat_hand_hint，保留新版火断句子与新增键。其余重叠冲突只在 NOTES、RULES、HANDOFF。玩家首页已把火断玩法放到对应面板截图下，避免和表后段落冲突。

## 踩过的坑

- 固定新断言，在 runs/proof 仅撤回三份火断实现，命中仰视上飞、10 格停、两翼漏击、洞口截停、半砖挡停五种错误。[撤修与初次恢复](runs/slice-level/proof.log) 复原 397 份输入。恢复后 4 项过，侧翼样本第 10 步到达测试场背墙，改在第 8 步核对，单项 [再撤再恢复](runs/slice-level/wing.log) 命中后通过。另 4 项见 [独立服](runs/slice-level/other-games.log)。[双语文案](runs/slice-level/hints.log)、[旧斜刃负样本](runs/slice-level/pixels.log) 均按预期失败再复原。
- 不能直接移除旧俯仰角的同步位。固定默认 0 即可，删除会令距离等字段前移。[只撤占位](runs/slice-level/slot.log) 断言失败，恢复后通过。最终包相对第一版仅该实体类不同，和最终旁观客户端、恢复后的隔离服 430 份产品输出一致。早期施法、书和 K 实测的版本差异逐项记在审计日志。
- 首次入场前目标已被击中，第二次客户端采样跳过 22.5 格，不能据此判断单刻火星。最终来刃从 8.75 格起被追踪，连续四个目标各剩 15 血并收到了火星、停止与移除。早两场不作为入场命中通过依据。
- 定向源目录换回完整 GameTest 时，Gradle 增量编译曾找不到 SpellTestContent。仅运行 Wrapper 的 cleanCompileGameTestJava 和 compileGameTestJava 后通过。下次定向工具单独用构建目录即可。勿据此改生产代码。未重跑无关用例。

---

# HANDOFF · 封锁结界阵外破界｜2026-12-30

## 当前状态

本地 `main@55d8dd9` → 独立树 `D:/Develop/mtr-confinement-external`，分支 `feature/confinement-external-break`。功能与回归检查提交 `11b76b9`。用户明确只检查完整性和冲突，**不合并、不推送**。[代码预检](runs/external-break/code-preflight.log) 无冲突，含文档的最终结果见 [本地预检](runs/external-break/preflight.log)。

用户已选起手锁定、按攻击魔术射程。阵外按下施法键时取准星射线上第一座无遮挡的封锁结界。雷光最远 128 格，水不挡，转头不换目标。成功发动立即解界，无需等落雷。中途进入另一座时优先处理所在阵，最多解一座。原目标被移除时攻击仍正常发动，不改选同位置的新阵。见 [规格](docs/specs/2026-12-30-confinement-external-break.md)、[计划](docs/plans/2026-12-30-confinement-external-break.md) 和 [规则](RULES.md)。

## 已改文件

- [Confinement](src/main/java/com/azhi/mushoku/magic/core/Confinement.java) 复用四系攻击术阶和各效果已有射程。[ConfinementCast](src/main/java/com/azhi/mushoku/magic/runtime/ConfinementCast.java) 共用视线与遮挡，保留本术 24 格。[PlayerChants](src/main/java/com/azhi/mushoku/magic/runtime/PlayerChants.java) 记录起手 UUID，仅成功后走原 REMOVE 同步。[CumulonimbusEntity](src/main/java/com/azhi/mushoku/magic/runtime/CumulonimbusEntity.java) 让雷光瞄准取自身射程，落点、伤害和时序不变。
- [首页](README.md) 在实装表下补玩法。中英语言各只动 `confinement_hint`，服务于 K 与结界教科书。未改 UI 控件、HUD 布局、悬停数值、协议、存档、定价和其他术式。
- [单测](src/test/java/com/azhi/mushoku/magic/core/ConfinementTest.java)、[实服破界](src/gameTest/java/com/azhi/mushoku/magic/runtime/ConfinementOptimizationGameTests.java)、[射程边界](src/gameTest/java/com/azhi/mushoku/magic/runtime/ConfinementBoundaryGameTests.java) 和 [双语契约](tests/contracts.py) 已保留。验证版本 Java 21.0.13.1、Minecraft 1.21.1、NeoForge 21.1.267。
- [进度与原始日志入口](NOTES.md) 记录 6 项定向单测、11 项不同独立服用例和 36 组中英实机说明。临时世界 [收发](runs/externalLive/4760e394-564c-4a8c-ab82-1b7f1c47c1fb/check.log) 与 [前后截图](runs/external-break/before-after.png) 证实近阵解除、远阵保留、练习 +1、魔力 100→20、松键开始冷却。
- [构建](runs/external-break/build.log) 和 [源码及 JAR 契约](runs/external-break/contracts.log) 通过。[成品](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 `e91c029031d927f5aa3720cd88b05a6dc9966f2a1e83c9c7e2ab70f0729036e3`，[对账](runs/external-break/audit.log) 确认实机与包内 289 类、142 资源逐字节一致。

## 待办

没有待裁决或待开发项。保留本树与本地分支，等待用户另行指示。若 main 继续变化，以新版本重新预检。日志与临时驱动在本机 runs 目录，正式包在 build 目录。未进入个人存档，未验公网多人、第三方光影、第三方术式，未重跑无关的全量用例。

## 踩过的坑

- 旧实服用例断言阵外一律不破，已改为起手瞄偏后转向不破。新增正例先验扣魔、练习，避免用施法没成功代替破界失败。隔离单撤外部查找后命中 [目标断言](runs/external-break/proof.log)，复原再验通过。
- 首版中文书页在 640 宽时有句号行首，已修并通过 [36 组实际绘制](runs/panelCheck/7edc5052-146c-4045-a293-758575bb6074/descriptions.tsv)。[双语提示撤修](runs/external-break/hints.log) 同样有失败和恢复记录。
- `Level.removeBlock` 会保留水源。新用例回写原状态并断言已清场，见 [撤修](runs/external-break/water-proof.log)。首启出现 server.properties 与离线公钥请求提示，仍正常停服。Gradle 和旧 API 有弃用提示。
- 128 格以视线首次碰到界壁为准。原客户端地面圆阵距相机 80 格开始淡出、96 格消失，按「其他不变」保留。当前正式目录只有雷光符合攻击条件。同术解界另走原流程。未来新增有射程的高阶攻击效果时需接入 `Confinement.attackRange`。

---

以下为主线历史交接。

# HANDOFF · 五支已合入本地 main｜2026-12-30

## 当前状态

本地 `main` 从 `0d1575f` 快进到验收版本 `aab050e`，整合修复为 `50d4441`。在 `D:/Develop/mtr-five-20261230` 按下表顺序合并。单支预检无冲突，组合仅在 NOTES、RULES、HANDOFF 三份文档冲突，保留各支记录。合入前复查来源和主树工作区，合入后复核祖先和全部 62 条变更路径。[预检](runs/merge-five-20261230/candidate/preflight.log) · [合入前核对](runs/merge-five-20261230/advance.log) · [主树审计](runs/merge-five-20261230/audit.log)

| 分支 | 来源 | 合并 | 现行规则 |
| --- | --- | --- | --- |
| feature/confinement-ground-sigil | `83d974c` | `9f76d48` | 半径 4 格，只画地面。布阵净空 1 格，隐形封锁向上 4 格 |
| fix/earth-cast-placement | `b6d5796` | `a535bee` | 土枪任一坚固顶面可支撑。土砦保留占用格，全占不扣魔、不计练习、无冷却 |
| feature/k-panel-spell-bar | `e2dc382` | `eeffa80` | 两页共用十格，点击看详情，再按移出确认。V 换术 |
| feature/textbook-tooltips | `536056a` | `920aeba` | 15 本书悬停显示效果、魔力、三档时间和练习，学习仍限指令 |
| feature/lightning-dissipation | `9f1ad31` | `eef3792` | 雷光发动后 4 秒落雷，7 秒退尽云雨。豪雷仍持续 48 秒 |

## 已改文件

- `Confinement` 和 `ConfinementCast` 与 `BookEffects` 共用布阵净空。两份语言文件补齐结界和土术说明。`tests/contracts.py` 对照玩法与双语提示，`dev/textbooks` 检查标签对应的值，`dev/panel` 增加跨系连点和两种语言覆盖。
- [README](README.md) 和 `docs/player-media/guide/` 使用集成版本临时世界新图。封面为一次完整拍摄。魔力、快捷栏和 Alt 图由当前版本的对应游戏状态并排展示。浓雾按游戏归水系，设定档案原文保留。[帧记录](runs/merge-five-20261230/candidate/media.log) · [首页与取证过程](NOTES.md)
- 主树按 Wrapper 重新生成三套运行参数。[构建](runs/merge-five-20261230/build.log) 188 项单测，[独立服](runs/merge-five-20261230/gametest.log) 201 项，[正式包契约](runs/merge-five-20261230/contracts.log) 和 [K 实机](runs/merge-five-20261230/panel-main.log) 均通过。[JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 与主树和 K 实机的 430 份产品文件逐字节一致。八套候选实机与主树仅 13 份文本的换行不同。

## 待办

本轮无剩余合并和验收项。未向远端推送，保留五个来源分支及隔离树。未进入个人世界，未测公网多人、第三方光影或领地模组。Gradle 9.2.1 和 Java 编译仍有弃用提示。历史段落里的暂不合并、旧时长与旧体积按 [RULES 顶部](RULES.md) 更新。

## 踩过的坑

- Git 自动合并成功时，教科书新增的旧体积仍会漏过。固定同一套检查，在隔离副本单撤旧提示、错误净空、旧时限及土术说明等 [九组](runs/merge-five-20261230/candidate/proof-combined.log)，各退出 1 后原样恢复至 0。另将净空标签换成封锁高度，数列完全不变，[真实悬停](runs/merge-five-20261230/candidate/hover-verified.log) 两种语言仍报错，恢复后 [31 组像素](runs/merge-five-20261230/candidate/hover-verified-pixels.log) 均通过。
- `result.txt` 只列第一条失败，双语明细查同目录 `errors.txt`。本机 `D:/Skill/skills/merge-branch-runtime-repair` 入口及 checklist 已补充，并通过 quick_validate.py。保留技能库原有修改，未提交外部库。
- [双雷](runs/merge-five-20261230/candidate/storms.log)、[地阵](runs/merge-five-20261230/candidate/ground.log)、[重进](runs/merge-five-20261230/candidate/reopened.log)、[水下](runs/merge-five-20261230/candidate/underwater.log)、[世界快捷栏](runs/merge-five-20261230/candidate/row.log)、[双语介绍](runs/merge-five-20261230/candidate/descriptions.log)、[读书](runs/merge-five-20261230/candidate/books.log)和[浮字](runs/merge-five-20261230/candidate/chants.log)的原始帧在候选树的 runs。主树已留关键日志，均不入包。

---

以下为合入前各支的历史交接。

# HANDOFF · 雷光落雷后退云｜2026-12-30

## 当前状态

已在 `D:/Develop/mtr-lightning-dissipation` 独立完成，分支 `feature/lightning-dissipation` 从本地 `main@0d1575f` 创建。功能与检查提交 `ee33fdf`。用户只要求核对冲突和完整性后报告，**不合并、不推送**。当前裁决见 [RULES](RULES.md)，实际验收及撤修过程见 [NOTES](NOTES.md)。

雷光成功发动后第 4 秒落雷，落雷即退云，之后 3 秒雨势随云减弱。第 7 秒云雨消失并解除雷光减速。若还淋着豪雷雨，继续半速。豪雷仍持续 48 秒。雷光落雷次数、S+82 一次 60 点水伤、爆炸、80 点耗魔、三档咏唱与松键起冷却不变。

## 已改文件

- [StormParams](src/main/java/com/azhi/mushoku/magic/core/storm/StormParams.java) 用 S+80 加 60 tick 得到 S+140，[StormPlan](src/main/java/com/azhi/mushoku/magic/core/storm/StormPlan.java) 让雷光保持末雷的收束形态再消散。云、雨、阵风、暗度、服务端移速判定与快照到期共用原有时间轴。焦痕单独淡至 S+300。
- [README](README.md)、双语 `lightning_hint`、[规格](docs/specs/2026-12-30-lightning-dissipation.md)、[计划](docs/plans/2026-12-30-lightning-dissipation.md)和[契约](tests/contracts.py)已对应新规则。原设定存档只读。雷光时长按本次裁决处理。
- `StormPlanTest`、`LightningCoreTest` 检查逐刻退云和帧间半径。`StormRainGameTests`、`CumulonimbusGameTests` 检查第 140 刻移速、重叠暴雨、即时松键与长按到云散后的冷却。实机驱动 [dev/storm-timing](dev/storm-timing/java/StormTimingCheck.java) 和 [dev/panel](dev/panel/check.gradle) 已同步，后者可用 `-PlightningOnly`。
- [构建](runs/lightning-fade/build.log)、[最终资源打包](runs/lightning-fade/repackage.log)、[源码与成品契约](runs/lightning-fade/contracts-final.log)、[成品对账](runs/lightning-fade/audit.log)通过。[JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 内 282 个类和 141 个资源与实机驱动的产品输出相同。相较主线成品，忽略文本换行后只差前述两个类和两条提示。

## 待办

本轮没有待补项。最终 SHA、与本地 main 的只读冲突预检和工作区状态见 [preflight.log](runs/lightning-fade/preflight.log)。若主线有新提交，只复核变化部分。未跑公网多人、第三方光影或无关全量回归。实机使用一次性平坦世界，日志、截图、临时脚本和构建包均留在本机。

## 踩过的坑

- 只缩短时限仍会让球状云核复展。保留检查，分别换回主线的参数和收束逻辑，命中 S+81 不消散、S+80.25 云核回涨，恢复后均 1/1。[两组单测撤修](runs/lightning-fade/proof.log)与[定向构建](runs/lightning-fade/build.log)合计 10 个不同用例。
- [首轮独立服](runs/lightning-fade/server.log) 4/5。即时松键样本曾只清理玩家脚边，整列取首朵云又可能选到上一场残留。已改为本人 UUID 和完整高度，先补足下一次施法魔力再验冷却。[撤回清理修复](runs/lightning-fade/cleanup-proof.log)命中残留，恢复后 1/1。[长按](runs/lightning-fade/server-hold.log) 1/1，连同首轮不变的伤害、双雨区、实际移速共 5 项通过。
- 英文长句在 320 宽面板越界，中文旧句在 390 宽书页出现行首逗号。精简后中文 18 组通过，英文 18 组来自此前仅中文报错场的已完成渲染记录。[36 组明细](runs/lightning-fade/panel-verified.tsv)已逐项与正式包核对。[两种提示回退](runs/lightning-fade/hints.log)均触发 3 秒缺失，恢复通过。
- [双雷实机](runs/stormTimingCheck/c3e7cdce-f24f-4ea7-a33f-9f310fbc455f/windows.log) 9 个窗口分别清零并检查绘制，雷光和豪雷各落一次。豪雷背景会遮盖退云后的晴空，另用[单云 13 段](runs/lightningSolo/481e1b4f-9424-4870-bab1-d3cdda8a0875/windows.log)核对[暗区缩小](runs/lightning-fade/visual.log)和[同机位截图](runs/lightning-fade/lightning-fade.png)。雷后只剩焦痕时云雨和风均停止绘制。

---

## 以下为原主线交接
# HANDOFF · 教科书悬停数值｜2026-12-30

## 当前状态

本地 `main@0d1575f` 基线，独立工作树 `D:/Develop/mtr-textbook-tooltips`，分支 `feature/textbook-tooltips`，功能提交 `55e769b`。任务已完成。**不合入 main，不推送**。本次用户选择灰标签、蓝魔力、红伤害、金时间、绿距离和三档并排，无需按 Shift。[规格](docs/specs/2026-12-30-textbook-tooltips.md) · [计划](docs/plans/2026-12-30-textbook-tooltips.md) · [进度](NOTES.md)

## 已改文件

- [TextbookTooltip](src/main/java/com/azhi/mushoku/client/ui/TextbookTooltip.java) 在客户端添加物品提示，只处理本人查看的单术教科书。使用当前同步目录，按 ID 和系别取阶位、耗魔、已学、练习、自动档和个人魔力。未同步或失效时有短提示。右键、书页、K 面板、学习、存档和协议未动。
- [BookEffects](src/main/java/com/azhi/mushoku/client/ui/BookEffects.java) 逐术读取效果常量。水弹伤害、雾区高度与索敌、淋雨减速改为共享实际参数。两种语言各增 73 键。见 [README](README.md)、[三本实机截图](docs/player-media/textbook-tooltips.png) 和[全 15 本](runs/tooltip/all-15.png)。
- [开发驱动](dev/textbooks/check.gradle) 追加 `-Ptooltips`，独立临时世界运行。命令为 `.\gradlew.bat --offline --project-cache-dir .gradle/textbookCheck -I dev/textbooks/check.gradle -Ptooltips runClient`。截图像素用 `python dev/textbooks/verify_tooltips.py runs/textbookCheck/<运行目录>` 读取。未指定属性时仍按原流程验右键开书。[契约](tests/contracts.py) 覆盖入口、15 本、翻译格式、启动参数和成品类。
- 本次已验 [构建含 186 项单测](runs/tooltip/build.log)、[独立服 194 项](runs/tooltip/games.log)、[源码与正式包](runs/tooltip/contracts.log)、[31 组悬停](runs/tooltip/proof/runs/textbookCheck/78b9fb18-194d-4959-adaf-91597104efcc/hover.txt)、[像素](runs/tooltip/pixels.log)。[成品](build/libs/mushoku_tensei_reborn-0.1.0.jar) 与实测产品的 286 类和 141 资源[逐字节吻合](runs/tooltip/audit.log)。

## 待办

本支无剩余开发项。只向用户报告。[最终预检](runs/tooltip/preflight.log) 含本地 main 和同基线平行分支，若后续明确要求集成，先核对各 tip 与未提交改动。三份账本都在头部续写，可能需要人工并列保留各支记录。未进入个人世界，未测公网多人或第三方资源包。实机和日志在本机忽略目录。

## 踩过的坑

- 原版小屏按光标左右剩余宽度自动分行。早版英文雷光会拆开表格。固定检查仅撤回布局后 14 行变 16 行，恢复后通过。另四项隔离快检分别捕获启动开关类型、悬停未接、漏水弹、缺速度数值，见[撤修](runs/tooltip/proof.log)。截图负样本单把红色伤害变灰，恢复后 31/31。首次独立服缺 server.properties 后自动生成，正常停服。
- 本人自动档使用服务端同步的计时，另外两档沿用等级表。练习次数大于 9999 时在提示中简写为 9999+，不改变存档。当前 main 的雷光在第 60 秒云散。平行分支的第 7 秒由 StormParams 自动反映。实机后只调整开发样本中的云散预期，已联编并[独立对照两份配置](runs/tooltip/profile.log)，未重跑相同游戏场次。

---

# HANDOFF · K 面板横向魔术快捷栏｜2026-12-30

## 当前状态

基于本地 `main@0d1575f` 新建 `D:/Develop/mtr-k-panel-bar`，分支 `feature/k-panel-spell-bar`。功能提交 `bfbce10`。两页均显示十格，按 V 顺序排列。用户选定点格只看详情，另按「移出栏」，原有按键、服务端和存档不变。已完成，禁止自行合并或推送。

## 已改文件

- [MagicPanel](src/main/java/com/azhi/mushoku/client/ui/MagicPanel.java) 用同一份同步视图构建按钮，点术按系、阶和 ID 定位。[PanelLayout](src/main/java/com/azhi/mushoku/client/ui/PanelLayout.java) 将两部分一起缩放。[SpellBarHud](src/main/java/com/azhi/mushoku/client/ui/SpellBarHud.java) 共用图标、属性徽记、当前标记与按术计时。配套中英文提示、[玩家说明](README.md) 和[实机截图](docs/player-media/k-panel-spell-bar.png)。
- [PanelCheckRow](dev/panel/java/PanelCheckRow.java) 已接入原有 dev/panel，单独复现可用 `.\gradlew.bat --offline --project-cache-dir .gradle/panelCheck -I dev/panel/check.gradle -ProwOnly runClient`。另有 [布局检查](src/test/java/com/azhi/mushoku/client/ui/PanelLayoutTest.java)、[契约](tests/contracts.py)、[规格](docs/specs/2026-12-30-k-panel-spell-bar.md) 和[计划](docs/plans/2026-12-30-k-panel-spell-bar.md)。
- [验证](NOTES.md) 包含按项结论。布局 5 项和其余 182 项分开跑，独立服 194/194。正式包与两组客户端的 284 类和 141 份资源[完全一致](runs/k-bar/audit.log)。[临时世界](runs/rowWorld/54c733e3-f57f-4562-846b-a1d79e171f95/result.txt) 真正发送请求，验证了满栏、回包、替换、切页、窄屏和 V。主菜单用固定冷却样本，世界里未专门施法测冷却。

## 待办

本轮只向用户报告，无剩余开发项。对 main 做 `git merge-tree --write-tree main HEAD`，不移动引用。[最终预检](runs/k-bar/preflight.log) 还逐对检查了同时在做的结界、土术、雷光和教科书工作区，包含当时未提交的重叠文件。代码无冲突，文档开头可能需要手工合并，保留各支裁决和验收记录。未测公网多人、第三方资源包或个人存档。runs 和 build 是本机证据目录。

## 踩过的坑

- 横栏和详情会画同一张图。旧检查只认贴图会误判详情存在，现按位置分别检查。点击坐标要跟实际缩放，默认页不能代替同系同阶第三门术。
- [三组隔离撤修](runs/k-bar/proof.log) 分别命中旧缩放挤掉横栏、十格缺失、点火断打开燃烧领域。两种客户端错误恢复到同一字节后共用一次通过。[第四组](runs/k-bar/jar-proof.log) 单独从隔离包抽掉 SpellSlot，命中缺类，复原后通过。
- 新建测试服首次缺少 server.properties，由游戏生成，随后正常完成。[九帧核对](runs/k-bar/pixels.log) 共 84,770 个图标不透明采样点与成品相同。
# HANDOFF · 土枪支撑与土砦落块｜2026-12-30

## 当前状态

**本轮完成，未合并、未推送。** 从干净的本地 main@0d1575f 建立 D:/Develop/mtr-earth-placement，分支 `fix/earth-cast-placement`，功能和检查提交 `3c85cb8`。见 [当前进度](NOTES.md)、[用户裁决](RULES.md)、[正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) 和 [含交接提交的只读预检](runs/earth-check/preflight.log)。下面的证据在本工作树，历史合并授权与本轮无关。

## 已改文件

- [EarthLance.java](src/main/java/com/azhi/mushoku/magic/runtime/EarthLance.java) 在起升前和抬升中检查 3×3 柱底任一坚固顶面。上半砖可单独支撑，下半砖不行。柱内 36 格都要能落块，原有抬升、净空、权限、最后支撑消失时的退款不变。
- [EarthFortress.java](src/main/java/com/azhi/mushoku/magic/runtime/EarthFortress.java) 保留整座结构的支撑、实体与权限检查。[EarthPlacement.java](src/main/java/com/azhi/mushoku/magic/runtime/EarthPlacement.java) 只在土墙和堡垒最终写入时逐格跳过占用，空气、矮草、蕨仍可落块。沿用原保护事务，成功写一块也正常结算，零写入不扣魔、不计练习、无冷却。仅同步中英失败提示与 [玩家说明](README.md)。
- [快速契约](tests/contracts.py) 接入三种回退。EarthLanceGameTests、EarthFortressGameTests 和 ChantWindowGameTests 覆盖真实服务端的按住、松键、无咏唱、箱子存物、全满重施和保护否决。定向 [构建和 8 项单测](runs/earth-check/build.log)、[源码与成品契约](runs/earth-check/contracts.log)、[新增契约接入](runs/earth-check/final-contracts.log) 通过。
- [成品核对](runs/earth-check/audit.log) 记录 21 个不同的通过场景。正式包 SHA-256 为 `60eb10a3146e98ba9791a099a4b87e787314d7843708520a775c7489e42e72b0`，分支及恢复后的独立服产物各有 282 个类、141 份资源逐字节与包内相同。对主线成品仅三份运行类、两份语言提示有实质差异。

## 待办

没有剩余开发项。只向用户报告，保留工作树，未经另行指示不得合并。复核新改动时看 [进度](NOTES.md) 与 [预检](runs/earth-check/preflight.log)，预检中的同期工作树仅代表取样时的内容。按用户要求未重复无关测试，未启动图形客户端、进入个人世界、测试公网多人或第三方领地模组。

## 踩过的坑

- [独立服首轮](runs/earth-check/branch-server.log) 16 项中 15 项通过。旧悬空穹顶越出测试模板，原本因空间被拒绝，实际下方碰到屏障。新增逐列空气前提，[撤回位置修正](runs/earth-check/fixture.log) 确认 `minecraft:barrier`，恢复到模板正中后单项通过。没有更改游戏支撑规则来迁就测试。
- [独立服撤修](runs/earth-check/proof.log) 保留测试，分别只换回 main 的 EarthLance、EarthFortress、EarthPlacement，依次命中单角无法起升、穹顶与无咏唱整座失败及保护事件未触发、占用格被覆盖。恢复后原命令分别通过 1、3、1 项，合计 5 项。红测各退出 1，恢复后退出 0，391 份输入复原。之后只改了上述悬空测试的样本及前提，未改任何已通过的方法。[快速检查撤修](runs/earth-check/fast.log) 同样三次报错后恢复通过。
- 首次启动临时测试服提示缺少 server.properties，随后自动生成。Gradle 有弃用提示。定向选择脚本和证据在本树 runs/earth-check，未打入成品。

---

## 以下为主线继承记录

# HANDOFF · 封锁结界地面圆阵｜2026-12-30

## 当前状态

独立工作树 `D:/Develop/mtr-confinement-ground-sigil`，分支 `feature/confinement-ground-sigil`，基线为本地 `main@0d1575f`，功能和回归提交 `775d20c`。**已完成，不合并、不推送。** 用户确认保留向上 4 格的隐形封锁和上下边界，布阵只检查圆面上方 1 格，瞄空、水下仍可用。

[实机图](docs/player-media/confinement-barrier.png) · [参考帧与俯视图，本机](runs/capture/sigil/reference-and-client.png) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [验收进度](NOTES.md) · [最终冲突预检](runs/capture/sigil/preflight.log)

## 已改文件

- `ConfinementCast.spaceAvailable` 起手和结算按实际碰撞形状核验一格净空。半砖、外切、瞄空、固定落点都已覆盖。未改 `Confinement`、`ConfinementShell`、`ConfinementData`、施法周期、存档和网络。
- `ClientConfinement` 只画一张水平四边形和原有掌光。外圈由共用半径控制，绘制与破界都在平面内完成。参考开场俯视图重绘 [SVG](dev/confinement/sigil.svg)，运行 `python dev/confinement/draw_sigil.py` 可用 PyMuPDF 和 Pillow 重新生成两份 PNG。游戏无需 Python，未打包动画原片。双语共用介绍、缩略图与 [玩家说明](README.md) 已同步。
- [build](runs/capture/sigil/build.log) 186/186，[独立服新增 2 项](runs/capture/sigil/clearance-green.log) 和 [其余 20 项](runs/capture/sigil/server.log) 均通过，含大火球与狱炎组合。后者按注册注解筛选，测试体与源码相同。源码与 [正式包契约](runs/capture/sigil/jar.log) 通过，[成品核对](runs/capture/sigil/audit.log) 282 个类、142 份资源逐字节一致。
- [双语专章](runs/panelCheck/9ce660b2-8307-4f87-81c1-6c5fd3e131e5/descriptions.tsv) 36/36，包含窄屏和改键。实机在独立平坦世界，见 [成阵](runs/confinementCheck/sigil01/result.txt)、[重进、禁魔和解界](runs/confinementCheck/sigil01/reopened.txt)、[水下和遮挡](runs/capture/sigil/pool01.log)。未进个人存档，未测公网多人或第三方光影。

## 待办

本支无剩余实现项。保留分支，等用户另行安排。最终提交与本地 main 的只读预检以 [preflight.log](runs/capture/sigil/preflight.log) 为准。若以后同时集成 `feature/textbook-tooltips@536056a`，需同步其 `BookEffects.java` 的封锁结界悬停提示。该支仍用半径和封锁高度算出 201 立方格，容易被误读为布阵所需空间。应分别标净空 1 格和封锁高度 4 格。该文件不在本支基线内，本次未修改其他工作树。

## 踩过的坑

- 不能把 `Confinement.HEIGHT` 改成 1。净空与生物进出、禁魔、弹体、解界瞄准共用高度会改变玩法。测试中 `238 - getEyeHeight()` 发生单精度舍入，导致误触顶板。改用 `238.0` 并校验样本对齐。[仅撤净空修复](runs/capture/sigil/proof.log) 后整格和半砖两处均命中原断言，恢复同一文件后通过。
- [撤修记录](runs/capture/sigil/visual.log) 中，旧中英介绍被契约拦截。基线渲染类与着色器回退后仍完成付费施法，契约和实机侧视像素检查均报立壁或顶盖。恢复原字节后，俯视圆周和主纹采样全部命中，外溢为零。新驱动自动调用 [像素检查](dev/confinement/check_pixels.py)，依赖固定镜头与默认视野。首次独立服启动自行生成 server.properties，Gradle 仍有弃用提示。

---

# HANDOFF · 两支已合入本地 main｜2026-12-30

## 当前状态

正式代码为 `372a9e7`。两支共同基线为 `19e974c`。先在隔离树按数值设计 `26a497a`、单术教科书 `0b629a7` 的顺序生成合并提交 `94909d8`、`86851e4`，补完实装与回归后把本地 main 快进到验收版本。预检和合并无冲突。两支共 127 条变更路径，只有三份交接文档与 tests/contracts.py 重叠。未推送。

## 已改文件

- [设计对照](docs/setting-bible/魔术设定.md#现有法术对照) 的左栏对应旧 main。新表 116 项里，15 门正式术已实装，覆盖 14 门耗魔、10 门伤害或命中上限和 5 门时长，范围重叠。耗魔在术式 JSON，伤害与时序见 magic/core、magic/runtime。燃烧领域按每环、每个目标最多三次。豪雷和雷光发动后第 28 秒、第 4 秒各落雷一次，云雨分别在第 48 秒、第 60 秒结束。
- 教科书一术一本，创造页按水 5、火 5、土 4、结界 1 排列。只读，指令授术。新玩家 10/10。七本旧合订书删除且不兑换，保留已有进度、快捷栏和魔力设置。联机两端同步换包。见 [README](README.md)。
- [契约](tests/contracts.py)、单测、GameTest 和开发驱动已同步。既有本地技能 `D:/Skill/skills/merge-branch-runtime-repair/SKILL.md` 及 checklist 更新。主线 [单测和构建](runs/merge-books-balance-20261230/build.log) 186/186，[独立 GameTest](runs/merge-books-balance-20261230/gametest.log) 194/194，[契约](runs/merge-books-balance-20261230/contracts.log) 和 [成品核对](runs/merge-books-balance-20261230/audit.log) 通过。

## 待办

本轮无剩余合并项。[正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) 和哈希见 [进度](NOTES.md)。未测个人存档、公网多人及第三方光影。只复用覆盖未变的客户端记录，原始日志及截图在 `D:/Develop/mtr-books-balance-20261229/runs`。

## 踩过的坑

- [七组撤修](runs/merge-books-balance-20261230/candidate/proof.log) 分别命中旧耗魔、雷后提前停雨、第 4 次火环伤害、焦痕漏画、三句中文孤行、书页同步截价及 100 发水弹供魔不足。每次固定检查，复原 SHA-256 后同命令转绿。
- [六段实测](runs/merge-books-balance-20261230/candidate/storm-windows.log) 每段先清绘制统计，焦痕按提交次数验收。S+1054 的撤修样本仍有 1 条残留记录，但没有绘制。记录数量不能证明可见。
- [15 本实机](runs/merge-books-balance-20261230/candidate/pages.txt) 与 [中英 540 组](runs/merge-books-balance-20261230/candidate/descriptions.tsv) 的价格都与成品一致。书页有三句中文在首轮实测后修订，以后者为准。旧练习脚本的 100 点只能施放 25 发水弹，[新样本](runs/merge-books-balance-20261230/candidate/water-driver.log) 实测 100 发消耗 400，豪雷取消不扣，成功扣 63。

---

# HANDOFF · 一术一书｜2026-12-29 合并前记录

## 当前状态

独立工作树 `D:/Develop/mtr-spell-textbooks`，分支 `feature/spell-textbooks`，基线 `main@19e974c`，功能与测试 `8463bbd`。用户要求只做完整性和冲突预检，**不合并、不推送**。[规格](docs/specs/2026-12-29-spell-textbooks.md) · [计划](docs/plans/2026-12-29-spell-textbooks.md) · [最终预检](runs/capture/spell-textbooks/preflight.log)

创造页和搜索共 15 本正式术书，系内按等级和 ID 排列。旧七本、旧配方与对应染料标签均已移除。所有教材仅供查阅。仅权限等级 2 的管理员可用 `/mushoku spell learn <玩家> <术式 ID 或 all>` 授术。新玩家 10/10，重生回满个人上限。保存过的进度、魔力和上限保留。具体命令见 [README](README.md)。

## 已改文件

- `ModItems`、`ModCreativeTabs`、`SpellBook`、`PrimerScreen` 和 `MagicUi` 按 ID 对单本取术。窄屏只有介绍与插画两页。15 个模型和 15 张独立 64×64 静态书封沿用原版 generated 单层模型。水弹、结界保留原徽记，其余重画。中英标题带系别与术名。
- `PlayerSpells`、`SpellUiPackets` 和 `SpellProgress` 移除读书学习、回执、按门槛写入和缺档自动授水弹。历史门槛数据暂存，不参与授术。`Mana` 默认值为 10。旧物品 ID 不迁移，升级会失去旧书，联机两端一起换包。
- `tests/contracts.py`、`src/test`、`src/gameTest` 和受影响的 `dev` 准备步骤同步。实机入口在 [dev/textbooks/check.gradle](dev/textbooks/check.gradle)，截图和 [逐格检查](dev/textbooks/verify_covers.py) 用法在文件开头。仅使用一次性世界。
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `5a1cf837d12f1ebdd83b30f000c23598ecbc0d1f36b725ec5890badbdf5fa18a`。正式包、实机和最后一项定向服的 281 类、135 资源逐项相同。[对账](runs/capture/spell-textbooks/audit.log) · [实机内容](runs/textbookCheck/8ae6bc6f-2865-4bae-8cca-893d676a1f87/pages.txt) · [创造栏](docs/player-media/textbook-shelf.png) · [书页](docs/player-media/textbook-page.png)

## 待办

本支开发和验收已完成。等待用户明确安排再集成。新会话先读 NOTES、RULES、HANDOFF，再核对当前工作树和本地 main。复用未变的验证。构建和取证目录在当前工作树，Git 忽略。实机为中文，英语已核对资源。未测试公网联机、第三方资源包与个人存档。

## 踩过的坑

- [Wrapper test build](runs/capture/spell-textbooks/build.log) 185 项单测通过，零跳过。[源码和成品契约](runs/capture/spell-textbooks/contracts.log) 通过。后加开发样本检查单独撤修复验，[开发驱动联编](runs/capture/spell-textbooks/dev-final.log) 通过。
- [独立服首轮](runs/capture/spell-textbooks/gametest.log) 190 项中 186 项通过，4 个样本仍依赖原 100 点余额或缺少登录初始化。只复验改过的 [4 项](runs/capture/spell-textbooks/gametest-focus.log)，全部通过。此后移除了正式代码中已无调用的纯逻辑 learn 方法，加入 [新玩家完整流程](runs/capture/spell-textbooks/gametest-journey.log) 1/1。按分项计 191 项通过。首启缺 server.properties 后自动生成。
- [实机记录](runs/capture/spell-textbooks/client.log) 在同一临时世界检查创造页、15 本依次打开、窄屏翻页、授术回显和 10/10 提高至 100/100，保留 21 张图。[逐格对照](runs/capture/spell-textbooks/creative-pixels.log) 各有 604 个不透明逻辑像素，最大通道差 3。原版父模型来自本机 1.21.1 资源包，结构工具仅作辅助。
- [九组撤修](runs/capture/spell-textbooks/proof.log) 在 `runs/proof` 隔离验证。逐次恢复缺档送水弹、打乱同系顺序、默认 100、旧学习协议、合订页、旧配方、仅重启补魔、HUD 旧书、浓雾串用水弹封面，固定检查命中相应错误后均已还原通过。开发样本要求的高额魔力须在样本中显式配置。

---

## 以下为主线历史交接

# HANDOFF · 三支合入 main｜2026-12-29

# HANDOFF · 全书魔术分级数值｜2026-12-29

## 当前状态｜design/spell-balance

已完成用户要求的数值设计与校验。独立工作树 `D:/Develop/mtr-spell-balance`，基线 `main@19e974c`，主要提交 `1a5f123`。**不合并，不推送。** 主线游戏逻辑和资源保持原样。其他分支的旧合并授权不适用。

直接查[七阶基准和全表](docs/setting-bible/魔术设定.md#七阶基准)、[多段与时序](docs/setting-bible/魔术设定.md#多段与时序)和[现有法术对照](docs/setting-bible/魔术设定.md#现有法术对照)。116 个独立数值条目含 28 个原作未标级项，† 只表示项目折算。冰枪暴风雪是两次施法。原作树、咒文、三种模式的咏唱/CD 均保留。

## 已改文件

- [魔术设定.md](docs/setting-bible/魔术设定.md) 开头新增项目数值区。已按用户决定采用均衡曲线、标准折算、长效场地和雷光耗魔特例。未标级的等效阶位、具体段数与间隔、普通和湿身冻结的区分是本次设计分配，按表查。
- [规则](RULES.md) 记录本次例外和各次用户裁决，校正浓雾正式基线。[进度](NOTES.md) 记录样本、失败和复验。游戏当前版本、未来目标和原作资料分别保留。
- [契约](tests/contracts.py) 检查原目录和分级数据、三档咏唱与冷却、迁移目标和浓雾现行值。`python tests/contracts.py` [通过](runs/capture/spell-balance/contracts.log)。[数据对账](runs/capture/spell-balance/audit.log) 已按 15 个正式 ID 核对当前数据与运行常量。未改游戏、数据包或构建配置，未重新打包或做实机平衡测试。

## 待办

设计已交付。保留当前工作树，等待用户明确要求制作或合并。[预检日志](runs/capture/spell-balance/preflight.log) 以记录的提交和工作树快照为准。同期一术一书分支正在调整新玩家上限，设计表同时给出 10 和 100 点施法次数，未修改任何玩家属性。

若后续要求制作，15 门现行术里 14 门耗魔、10 门伤害或命中上限、5 门持续时间与目标不同，范围有重叠。封锁结界已相符。耗魔查 `data/mushoku_tensei_reborn/spell/`，效果查 `magic/core` 和 `magic/runtime`，面板、教科书、旧数值断言和测试样本须随实际制作同步。其余设计行不代表已开放法术。

## 踩过的坑

- 浓雾代码是 600 tick（30 秒），初版试玩记录是 20 秒，未来目标是 480 tick（24 秒）。[隔离恢复 20 秒](runs/capture/spell-balance/mist.log) 命中基线断言，再恢复通过。
- [目录分类名回退](runs/capture/spell-balance/heading.log) 会把带中文括注的神击标题误收为术。另九种定向错误已各自报错，[恢复检查](runs/capture/spell-balance/restored.log) 通过。分级表每行可列多术，统计要拆分「、」并跳过表头，不能按固定行号读取。
- 豪雷和雷光各只有一次末雷。保留成功后 560 / 80 tick 落雷、562 / 82 tick 伤害，云雨目标 960 / 1200 tick。`StormPlan.rain` 当前按落雷后渐停，`StormParams` 限制散场与焦痕顺序，未来制作须一起核对。燃烧领域当前按已着火过滤，未来还要保证每环每目标最多三次。以上均是后续制作提示。

---

## 以下为原主线交接

## 当前状态

本地 `main` 已从 `b0fe557` 合入 `fix/confinement-underwater@b766463`、`fix/chant-practice-count@7a9aecd` 和 `feature/alt-hud@d19004e`。合并提交依次为 `018f6fc`、`d86a838`、`bef57f5`，新接缝契约提交为 `88c82a1`。工作区干净，`main` 领先 `origin/main` 75 个提交，未推送。

## 合并处理

- 三支共同基线相同。产品、资源和测试路径自动合并，没有代码冲突。
- 三支都编辑了交接文档。若先合入练习计数和 Alt HUD，最后合入水下结界会在 `HANDOFF.md` 发生内容冲突。按水下结界、练习计数、Alt HUD 的顺序合入后无冲突，文档记录均保留。
- `tests/contracts.py` 新增三支合并接线契约，检查实际咏唱档位、Alt `Start` 协议和服务端校验、水下结界 `AFTER_BLOCK_ENTITIES` 与 `AFTER_WEATHER` 两阶段，以及对应单测入口。
- `D:/Skill/skills/merge-branch-runtime-repair/SKILL.md` 和 `references/merge-branch-runtime-checklist.md` 已写入本次顺序与回归证明经验。

## 验证

- 隔离候选树 `D:/Develop/mtr-three-merge-20261229` 按同一顺序合入，契约、目标单测、全量 `test build`、正式 JAR 契约和独立 GameTest 全部通过，GameTest 为 192/192。
- 仅把候选树 `ChantMastery.java` 临时换回 `b0fe557` 后，新契约退出 1 并命中实际档位计数断言。恢复原字节后 SHA-256 前后均为 `da2dddddd4a6c8c3dc347343a753e7d3ac68196a946a18274e675b66ad483379`，相同命令退出 0。证据在候选树 `runs/merge-three-20261229-seam-{red,green}.log`。
- 最终 `main` 从自身工作树重新执行 `test build`、`python tests/contracts.py --jar build/libs/mushoku_tensei_reborn-0.1.0.jar` 和独立 `runGameTestServer`，结果分别成功、成功、192/192。日志在 `runs/merge-three-main-20261229-*.log`。 正式 JAR SHA-256 为 `fe40bf3f55760a85bf07be76f842c57468cb326544f8b2c6d4ec0ff67e69a220`。

## 已知限制

未测公网多人、第三方光影、领地模组和个人存档。Wrapper 仍显示 Gradle 弃用提示。GameTest 日志有一次外部 Yggdrasil 公钥请求超时，随后本地测试正常完成，没有改变退出码或测试计数。

---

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
## 当前状态｜从水面外看水下封锁结界 · 2026-12-29

进度与版本见 [NOTES 当前](NOTES.md)。工作树 `D:/Develop/mtr-confinement-underwater`，分支 `fix/confinement-underwater`，基于干净的本地 `main@b0fe557`。功能和检查 `d1e7d58`。**已完成，未合并、未推送**。

- 实际按 R 从水面上方瞄准 6 格深池底，能看见底阵、升壁、封顶和成阵，石板仍挡住视线。空间受阻只提示「请瞄准 24 格内有足够空间的地方或结界」。[修复前后对照](runs/capture/underwater/comparison.png) · [默认画质](runs/capture/underwater/pool-green.log) · [Fabulous 画质](runs/capture/underwater/pool-fabulous.log)
- [K 面板](runs/panelCheck/d12b3ccf-c131-4238-a2b8-1fb4d2931060/MagicPanel.png)和[教科书](runs/panelCheck/d12b3ccf-c131-4238-a2b8-1fb4d2931060/PrimerScreen.png)共用介绍。圆柱半径 4 格、高 4 格，几何体积 64π，约 201 立方格。屏宽 320、390、640，三档含改键，[中文](runs/panelCheck/d12b3ccf-c131-4238-a2b8-1fb4d2931060/descriptions.tsv)与[英文](runs/panelCheck/eef5bb37-2686-490b-b5e8-2341ae7e8cc1/descriptions.tsv)各 18 组匹配成品。英文沿用首轮记录，中文以调整换行后的记录为准。
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 `3d4df6139244d76cff4b5d19e97fed898a3cae1424dd068d61d70a4844d73243`。[构建](runs/capture/underwater/build.log) · [成品契约](runs/capture/underwater/jar.log) · [逐项核对](runs/capture/underwater/audit.log)。按用户要求复用未变的主树 179 项单测和 187 项独立服结果，本树执行 Wrapper build -x test。

### 已改文件

- 正式产品只改 `ClientConfinement.java` 与两份语言的 `confinement_hint`、`barrier_aim`。结界在方块实体后、水面写入深度前绘制，掌心保留原时机。布局、着色器、服务端判定和数值均未变。
- `tests/contracts.py` 提前拦截绘制阶段和文案回退。面板驱动把结界纳入孤字检查。`dev/confinement` 增设专用场景，使用新临时世界和 Python Pillow。需要重验改动后的版本时运行 `.\gradlew.bat --offline --project-cache-dir .gradle/confinementCheck -I dev/confinement/check.gradle -PunderwaterBarrier runClient`。无变化无需重复。

### 待办

当前无剩余开发项。[只读冲突预检](runs/capture/underwater/preflight.log)显示与本地主线无冲突，同期两份工作树快照的重叠文件也无文本冲突。如有新提交，需重新核对变动部分。保留分支与隔离证据，未经用户新指示不得合并。未进入个人存档，未测公网多人和第三方光影。

### 踩过的坑

- [撤修证据](runs/capture/underwater/proof.log)固定检查不变。仅在 `runs/proof` 换回主线渲染类，真实按键和落点成功，画面检查仍因四阶段缺阵纹退出 1。原字节恢复后退出 0，石盖下 0 像素。两个文案键分别回退各报对应两种语言，再恢复各通过。隔离文件已还原。
- 水面混色后不能照搬岸上紫色阈值。新检查对照同机位空水池，用上缘区分画底、升壁和封顶，同时排除手、图标及技能栏。首轮水池日志保留调试过程，以恢复实测为准。

---

**以下为原主线历史记录**

## 当前状态｜咏唱练习计数修复 · 2026-12-29

已完成，**不合并、不推送**。工作树 `D:/Develop/mtr-practice-count`，分支 `fix/chant-practice-count` 从本地 `main@b0fe557` 创建，功能与检查提交 `a54bfae`。本次只调整每次施法成功后给哪一档加 1，不追溯更改已有计数。门槛仍是每档 365 次。

[本支进度](NOTES.md) · [K 面板实机对照](runs/capture/practice-count/practice-comparison.png) · [撤修证明](runs/capture/practice-count/proof.log) · [冲突预检](runs/capture/practice-count/preflight.log) · [本地正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar)

## 已改文件

- [ChantMastery.java](src/main/java/com/azhi/mushoku/magic/core/ChantMastery.java) 的 `recordCast` 只递增实际档位。保留未解锁保护、计数饱和和旧档。普通施法与土枪落地原本就传入实际档位，不用改调用处。
- [ChantMasteryTest.java](src/test/java/com/azhi/mushoku/magic/core/ChantMasteryTest.java) 在目标档 364 次时检查三项计数和下次自动施法。旧练习循环、指令下调和跨术样本改为正确档位。
- [ChantWindowGameTests.java](src/gameTest/java/com/azhi/mushoku/magic/runtime/ChantWindowGameTests.java) 分别从截短及无咏唱各练过一次开始，检查窗口外提前松开、继续按住至自动释放。另从零起用水弹和浓雾练满三档，每次按实际冷却和窗口施法。旧规则的替代关系见 [RULES](RULES.md)。
- [定向构建](runs/capture/practice-count/build.log) 17/17 单测、[独立服](runs/capture/practice-count/server.log) 29/29、[源码和 JAR 契约](runs/capture/practice-count/contracts.log) 通过。与主线正式包相比，只有计数类发生实质变化，18 项文本仅换行不同。[成品对账](runs/capture/practice-count/audit.log) 记录正式包哈希和检查范围。
- [客户端](runs/capture/practice-count/client-keys.log) 在独立平坦世界初始化水系为 365 / 364 / 0。七次模拟 R 键，五次成功各扣 1 点魔力，错过窗口的两次无变化。每次经 K 键查看练习页，起始与七次结算的 [三档读数](runs/capture/practice-count/screens.log) 共 24 项逐字形匹配。[原始截图和数值](runs/practiceCheck/a6d92be2-6ad0-44d6-a495-ad7eca722902/result.txt) 与临时驱动只在本机。

## 待办

本分支无剩余开发项。下一步等用户明确指示，禁止自行合并。若主线前进，按新提交核对冲突和影响范围，未变项直接使用现有证据。本次没有重跑无关全套测试，没有进入个人世界或测试公网多人延迟。

## 踩过的坑

- 首次命中短窗前，旧代码也能正确计数。必须用已有短档进度复现。只看总数同样会漏掉错误。新单测可用 `.\gradlew.bat --offline test --tests "*ChantMasteryTest.*DoesNotAdvance*"` 单独运行。
- 隔离副本 `runs/proof` 固定两项单测和两项 GameTest，仅把 `ChantMastery.java` 换回 `b0fe557`。[单测失败](runs/capture/practice-count/unit-red.xml) 命中 364 错升 365，[独立服失败](runs/capture/practice-count/server-red.log) 命中 1 错升 2，两个 Wrapper 均退出 1。恢复修复文件原字节后，[单测](runs/capture/practice-count/unit-green.xml) 和 [独立服](runs/capture/practice-count/server-green.log) 同命令均退出 0、各 2/2。检查代码未改，386 份输入逐字节恢复。
- 客户端第一次尚未取得初始计数就停止，未作为施法证据。最终驱动等世界画面可用后仅在开始时设置服务端进度，等同步再操作。新服首次缺少 `server.properties` 后自动生成。契约日志部分中文转存乱码，退出码与检查结果保留。

## 主线历史｜狱炎火弹遇石停止及七支整合

以下记录和路径属于原工作树。

### 狱炎火弹交付状态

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
