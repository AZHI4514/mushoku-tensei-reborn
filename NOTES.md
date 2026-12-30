# NOTES · 封锁结界阵外破界｜2026-12-30

## 当前｜feature/confinement-external-break

- **已完成，未合并、未推送**｜独立工作树 `D:/Develop/mtr-confinement-external`，从本地 `main@55d8dd9` 建立。功能与检查 `11b76b9`。只新增阵外瞄准破界，见 [规则](RULES.md)、[交接](HANDOFF.md)、[玩法](README.md)。
- **玩法**｜阵外起手对准第一座无遮挡的封锁结界，王级及以上攻击魔术成功发动时解界。距离取攻击射程，雷光 128 格。转头不换阵，原阵消失不误解新阵。阵内和 24 格同术解界不变。
- **已验证**｜定向单测 6/6，独立服按不同用例汇总 11/11，构建、源码与成品契约、双语书页与 K 面板 36 组、实机按 R 及 HUD 像素通过。隔离撤修分别命中外部未解界、双语提示缺失和测试水源残留，恢复后通过。[正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [同机位前后对照](runs/external-break/before-after.png) · [核对明细](runs/external-break/audit.log)
- **下一步**｜本任务仅报告，不执行合并。含交接文档的最后一次 [冲突预检](runs/external-break/preflight.log) 留在本地。未进入个人存档，未测公网多人和第三方光影。沿用圆阵从相机距阵心 80 格开始淡出、96 格完全消失的显示规则，服务端仍按攻击射程判断。

### 本支进度与证据

- 08/90｜本地 main@55d8dd9 干净，已独立建树 D:/Develop/mtr-confinement-external。用户只要阵外瞄准成功破界，禁止合并。定位 PlayerChants.resolve 仅调用 breakInside，旧 ConfinementOptimizationGameTests 明确禁止阵外破界。当前正式王级攻击术为雷光，起手锁点 128 格，同术解界为 24 格。已发瞄准时机与射程裁决，下一步补规格、实现、定向检查和撤修。

- 11/90｜用户已选起手锁定第一座、跟随攻击射程。已更 RULES、[规格](docs/specs/2026-12-30-confinement-external-break.md) 和[计划](docs/plans/2026-12-30-confinement-external-break.md)。雷光 128 格，原同术 24 格，下一步接入成功结算。

- 15/90｜已实现未验。沿用破界资格，按效果射程与原同术解界共用视线求交。起手记录 UUID，成功时优先所在阵，否则按 UUID 查原目标，经既有 REMOVE 同步。雷光落点与破界距离同读 StormParams.LIGHTNING，数值未动。下一步实服回归、共用说明与验收。

- 20/90｜已写 README 实装矩阵下的破界指引、K 面板和书页共用封锁结界双语说明与文字检查。原 HUD 和界面布局不变。运行参数已由本树生成，待验窄屏和正式包。

- 26/90｜首次客户端 a9c8fa1f 生成双语 36 组，中文 640 宽书页三档句号落在行首，未通过。共用约束要求单句，已合为一句、调整断行和英文阵外提示。待复测变化的双语说明。

- 28/90｜已补王级和帝级按效果取射程、128 格边界及圣级门槛单测。实服旧断言改为起手瞄偏后转向不破界，新增阵外成功、松键、挡墙与魔力不足、原位换阵及中途入阵等检查。下一步固定用例隔离撤修。

- 30/90｜新版中英共用介绍 [36/36](runs/panelCheck/7edc5052-146c-4045-a293-758575bb6074/descriptions.tsv) 实机通过，覆盖三档、三尺寸、K 与单术书、R 和 F8。含分页与 HUD 图标、容量、冷却，见 [Wrapper](runs/external-break/panel-2.log)。豪雷测试预期改读正式目录 63 点耗魔。

- 40/90｜隔离副本仅撤掉阵外按 UUID 查找这一行，保留同一实服检查 877123f9，雷光扣魔和练习断言先通过，随后命中 Successful outside Lightning left the aimed seal intact，退出 1。还原 394 份输入逐字节一致，同一检查 1/1 通过，退出 0。见[撤修摘要](runs/external-break/proof.log)、[红](runs/external-break/red.log)、[绿](runs/external-break/green.log)。其余 [8 项](runs/external-break/selection.txt)不含此用例，待验。

- 44/90｜已通过 [build](runs/external-break/build.log)、完整 GameTest 源编译、定向 [ConfinementTest 6/6](build/test-results/test/TEST-com.azhi.mushoku.magic.core.ConfinementTest.xml) 和一次合查的[源码及成品契约](runs/external-break/contracts.log)。正式 JAR SHA-256 e91c029031d927f5aa3720cd88b05a6dc9966f2a1e83c9c7e2ab70f0729036e3。下一步实服结果、临时世界客户端收发及对账。

- 47/90｜其余[实服 8/8](runs/external-break/server.log) 通过并正常关闭。与隔离恢复的 1 项去重共 9/9。首次运行生成 server.properties，Yggdrasil 公钥获取失败，不影响离线断言。待临时客户端。

- 54/90｜[临时世界 4760e394](runs/externalLive/4760e394-564c-4a8c-ab82-1b7f1c47c1fb/check.log) 由开发驱动实按 R。近阵 10 格、远阵 22 格，客户端第 77 刻收近阵 REMOVE 与雷光 COMPLETED，82 刻松键才收 200 tick 冷却。双方魔力 100→20，服务端练习 +1、只剩远阵且雷尚未落。未进个人世界。

- 54/90｜双语提示隔离副本首次只复制未跟踪文件，缺资源未执行断言。改用 git ls-files -zco 后仅撤两条介绍中阵外破界文字，中英分别命中缺少阵外瞄准提示，退出 1。复原 622 份输入，同一[契约退出 0](runs/external-break/hints.log)。

- 58/90｜[成品对账](runs/external-break/audit.log) 确认正式包 289 类、142 资源与面板、临时世界和撤修后实服一致。与基线成品对比，忽略 13 份文本换行后只涉及四个产品源及各语言 confinement_hint。三帧近阵紫色像素 5485→4688→0、远阵 405→372→333，魔力槽 118→24 像素，松键后出现冷却条。见[对照图](runs/external-break/before-after.png)。

- 58/90｜补独立服隔水瞄准 128 格界壁、超出 0.001 格不锁定，另核对共用视线改造后的 24 格原边界，均未在前述 9 项实服中执行。待验。

- 63/90｜查 Minecraft 1.21.1 的 Level.removeBlock 会保留原处流体，隔水边界用例的清场需恢复原方块。已改为回写 previous 并新增清场后原状态断言，仅对这条新检查另做隔离撤修。未改产品。

- 65/90｜两项[独立服边界](runs/external-break/boundary.log) 2/2。射线穿水，界壁正好 128 格可破，128.001 格不锁定。同术仅 24 格。首轮覆盖玩法，新增清场断言另记，不重复计数。

- 71/90｜仅在隔离副本换回 removeBlock，实服退出 1，命中 Lightning range fixture left water behind。恢复后同检查退出 0。见[清场撤修](runs/external-break/water-proof.log)。已用默认 [gameTestClasses](runs/external-break/full-game-test-classes.log) 恢复完整测试编译输出。11 个不同实服用例均通过。

- 71/90｜功能与检查提交 11b76b9。[代码预检](runs/external-break/code-preflight.log) 对 main@55d8dd9 无冲突，预测树 12f43ad7 与功能提交相同。下一步交接并检查含文档的最后提交，结果写本地 preflight.log，不合并。

## 以下为基线记录

# NOTES · 五支已合入本地 main｜2026-12-30

## 当前｜main

- 已合并｜从 `0d1575f` 快进到 `aab050e`。五支顶端均为祖先，62 条变更路径均保留。仅三份交接文档发生冲突。五次合并、修复 `50d4441` 与截图出处见 [HANDOFF](HANDOFF.md)。未推送。
- 已实现｜地面圆阵、土术支撑与逐格落块、K 面板十格栏、15 本悬停提示、雷光退云。补齐净空与封锁高度、土术双语说明和回归检查。[首页](README.md)用 8 张新图介绍剑与魔法模组，15 门实装与 101 项后续设定分开。
- 主线通过｜Java 21.0.13.1。重新生成[三套启动参数](runs/merge-five-20261230/startup.log)。[面板布局](runs/merge-five-20261230/PanelLayoutTest.xml) 5/5，[单测和构建](runs/merge-five-20261230/build.log) 188/188，含布局。[源码](runs/merge-five-20261230/source.log)和[成品契约](runs/merge-five-20261230/contracts.log)均通过。[独立 GameTest](runs/merge-five-20261230/gametest.log) 201/201，正常停服。
- 实机通过｜主树 [K 面板](runs/panelCheck/d941be2e-ff9b-4637-b2d2-2f458e5c9fdc/result.txt) 中英各五尺寸，十格点选、冷却、移出和补位通过。候选另验双语介绍 540 组、悬停 31 组、15 本书、K/V 收发、双雷、地阵、水下、重进、魔力、模式及浮字。
- 撤修通过｜[九组快速检查](runs/merge-five-20261230/candidate/proof-combined.log)和[一组双语实机](runs/merge-five-20261230/candidate/hover-verified.log)均独立命中目标断言，退出 1。逐次还原原字节后同命令退出 0。本机技能与清单已更新，[技能校验](runs/merge-five-20261230/candidate/skill-validation.log)通过。
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar)｜SHA-256 `980bc5f27e9ee0d77b712ac31122223d82f11b76764c756adaccae7d340ac9c4`。288 类、142 资源与主树和本轮 K 实机一致。[合并、图文和产物核对](runs/merge-five-20261230/audit.log)确认候选差异仅 13 项文本换行。
- 下一步｜本轮无待合入项或待裁决玩法。未进个人存档，未测公网多人、第三方光影和领地模组。仍有 Gradle 与旧 API 弃用提示。

## 隔离树 D:/Develop/mtr-five-20261230 的过程记录

- 已预检｜main@0d1575f 和五个来源工作区干净，单支全部无冲突。按地阵 83d974c、土术 b6d5796、K 栏 e2dc382、书提示 536056a、雷光 9f1ad31 在隔离树试合并至 eef3792。两两和组合只在三份账本开头冲突，逐项保留。源码契约、PanelLayoutTest 已过。见 [预检](runs/merge-five-20261230/candidate/preflight.log)。
- 待修｜BookEffects 沿用约 201 立方格的旧结界提示。下一步核对雷光与土术的共用介绍、验证组合输入和独立撤修。
- 检查｜补上结界净空、封锁高度、双语标签和双雷各自云散时刻的源码契约。实机悬停以独立的 7 秒预期检查雷光，结界核对标签与值的对应关系。待跑旧实现。
- 已修｜净空常量移至 Confinement，服务端碰撞和书籍共用。悬停分列半径、直径、布阵净空和封锁高度。土枪与土砦的 K 面板、书页说明补上任一支撑与跳格。旧组合的新增契约已退出 1，见 [日志](runs/merge-five-20261230/candidate/before-fix.log)。待实机。
- 已验证｜修后源码契约与布局 5/5 通过。实机 cc2f1871 的双语介绍 540/540 通过。02d254f7 的 31 个背包与创造栏提示通过文字、尺寸及像素核对，雷光中文第 7 秒云散，结界中英均为 1 格净空和 4 格封锁。K 栏检查扩至中英各五种尺寸，连点结界、土枪、豪雷、雷光、火断，待跑。
- 范围新增｜用户要求将 README 全面改为剑与魔法模组五段介绍，本轮从集成版临时世界重拍全套图。先查设定目录和开发驱动。只读设定存档。
- 已验证｜K 实机两种语言各五尺寸含跨系精确跳转、冷却、空格、移出与重新加入通过。c3564bd9 右键打开 15 本、只读、窄屏翻页和授术同步通过，15 格封面与 JAR 一致。候选构建与正式包契约、独立服 201/201 通过。
- 撤修已验｜独立副本固定 tests/contracts.py。旧书、净空误用封锁高度、服务端净空回退、英文标签变回模糊高度、雷光退回 60 秒共五组，分别命中目标断言退出 1，逐次还原文件 SHA-256 后同命令退出 0。见 [撤修](runs/merge-five-20261230/candidate/proof.log)。地面成阵、重进受阻与解界通过。
- 已验证｜候选单测 188/188。mergedpool 实测水下可见且实体方块遮挡。双雷实机 9 个时间窗至 S+1304，分别落雷一次，S+146 只余豪雷云雨和雷光焦痕。K 世界完整收发、模式与魔力 20 帧、浮动咒文 109 句均通过。首页临时世界 fc6fe7df 实按 R 拍得水弹 100、40、5 tick，首次魔力 10→6。
- 接续｜复核五个 tip、main 和候选合并父提交未变。封面 65732ce8 因角色坠落超时，弃用。改用临时场地，b1c4db01 实测远雷，8c650e78 实按 R 布下圆阵（200→100），拍到持剑、圆阵与第 783 刻的远雷。尚未更新首页和技能。
- 已验证｜补足土枪、土砦共用说明的中英契约，固定检查 c47cba28 在副本逐项撤回。包括两种语言两种土术在内共九组，目标断言均退出 1，逐次恢复原字节后为 0。详见 [九组证据](runs/merge-five-20261230/candidate/proof-combined.log)。
- 已更新｜本机 merge-branch-runtime-repair 的 SKILL.md 与 checklist 补上服务端与书籍提示逐项核对、独立计时预期、单项撤修和截图版本追溯。保留已有修改，引用路径和 quick_validate.py 通过。
- 已写｜首页五段与 8 张全新实机图。封面 df1a944d 实按 R 布阵和狱炎火弹，魔力 200→100→68。bcf54f6e 发射角过低、平台被炸后坠落，弃用。魔力与竖栏取 fc6fe7df，K 取 705ab743，四模式取 eae4e637。暮色 9ca60c35 三档水弹 100/40/5 tick 及浮字。只裁图、拼排和等比缩放，见 [帧与哈希](runs/merge-five-20261230/candidate/media.log)。矩阵按实际属性，101 项未实装内容折叠。
- 真实撤修｜在独立副本仅把布阵净空标签错接为封锁高度，数字仍为 24、4、8、1、4。固定 TooltipCheck，b7c47434 中英两种第 15 本均命中 wrong seal dimensions，Wrapper 退出 1。恢复 471 份输入后 ed8f3956 退出 0，31 项像素通过。[双语明细](runs/merge-five-20261230/candidate/hover-verified.log) · [像素](runs/merge-five-20261230/candidate/hover-verified-pixels.log)。首轮汇总脚本只读 result.txt 首条错误，现读 errors.txt 全量复验。技能已补充此点。
- 候选通过｜整合修复 50d4441。按真实合并顺序重放，比对合并树和每支父提交，62 条变更路径全部保留。候选成品 288 类和 142 资源与 8 种实机输出一致。Markdown 渲染后校验八张图的哈希、解码后的七个中文链接、15 个属性等级和其余 101 项。见 [审计](runs/merge-five-20261230/candidate/candidate-audit.log)。实机与脚本只在临时世界，无玩家存档。

## 以下为合并前各支记录

# NOTES · 雷光落雷后退云｜2026-12-30

## 当前｜feature/lightning-dissipation

- **已完成，未合并、未推送**｜D:/Develop/mtr-lightning-dissipation，基线为本地 main@0d1575f，功能与检查 `ee33fdf`。[交接](HANDOFF.md) · [玩家说明](README.md) · [成品](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [退云实机图](runs/lightning-fade/lightning-fade.png)
- **当前规则**｜雷光发动后 4 秒落雷，随后 3 秒云雨同步消退，发动后第 7 秒云散雨停并解除本场减速。豪雷不变。原表 60 秒不适用于雷光。
- **已验证**｜定向单测 10/10、独立服 5/5 均按不同用例分次汇总。源码与正式包契约通过。中英面板与书页 36 组、单雷光 13 段、双雷 9 段实机，另有 5 组隔离撤修。JAR SHA-256 为 `cd65adbd453d72c8c5d77c1e97b429821c7e4a68b66d53de3985c1f81122ad11`。
- **下一步**｜无待开发项，只报告并保留当前分支。最终含文档预检见[本地记录](runs/lightning-fade/preflight.log)。未测公网多人和第三方光影，未进入个人存档，未重跑无关测试。

### 分步记录

- 05/90｜独立工作树 D:/Develop/mtr-lightning-dissipation 从干净的本地 main@0d1575f 新建。仅预检，不合并。已定位 S+80 落雷、S+1140 才退云、收束后反向复展。已就退云时长和雨区减速发出裁决问题。下一步核对表现、服务端和检查范围。
- 08/90｜用户选定雷后 3 秒退云，雨势同步减弱，云散解除减速。已写 RULES。保留 S+82 结算和 S+300 焦痕终点。下一步修改退云与收束曲线、玩家说明和对应检查。
- 12/90｜[规格](docs/specs/2026-12-30-lightning-dissipation.md)及[计划](docs/plans/2026-12-30-lightning-dissipation.md)已写。StormParams 将雷光结束绑定为末雷加 60 tick，StormPlan 在雷后保持收束。沿用共同雨势、风雾及丢弃时刻，未改协议或其他术。待验。
- 13/90｜玩家说明、K 面板和单术书共用提示已改为中英雷后 3 秒。面板驱动增加 -PlightningOnly，仅复验雷光 36 组。下一步验证曲线、实服与客户端。
- 14/90｜单测已覆盖雷后逐 tick 云、雨、风、暗度、减速判定和独立焦痕，另以 0.25 tick 采样渲染云核与云盘的单调收缩。保留豪雷复展对照，待撤修。
- 17/90｜独立服用例已覆盖 S+80 至 S+140 的实际移速与云实体、雷光自然退场后豪雷仍减速、雷光按住过散场后松键。冷却检查改为先补足下一次耗魔，排除魔力不足假通过。待跑。
- 21/90｜[撤修记录](runs/lightning-fade/proof.log)通过。隔离副本固定检查，只换回 main@0d1575f 的 StormParams.java 命中 S+81 不退云，只换回 StormPlan.java 命中 S+80.25 云核复展。两次均退出 1，逐次恢复全部 391 份输入与工作树逐字节一致，同命令各 1/1，退出 0。
- 31/90｜首轮定向 build 和 8/8 单测、GameTest 编译、源码与包契约通过。实机英文 320 宽冷却行越界，精简 en_us。独立服首轮 4/5，长按样本启动失败。旧样本取整列第一朵云却仅清脚边，改为按本人 UUID 查清整列并新增残留断言。下一步验证新断言、长按和最终文案。
- 39/90｜双雷实机驱动改为云下机位，按 S+80 至 S+140 的四段退云、雷光余痕、豪雷独自降雨与散场分窗取样。待测。长按过退云再松键的独立服单项已通过。
- 41/90｜独立服 5 项分次通过。首轮沿用单击伤害、退场移速、双雨区 3 项，补验长按 1 项和立即松开 1 项。[隔离撤修](runs/lightning-fade/cleanup-proof.log)仅把清理范围改回脚边，命中遗留云，恢复后 1/1。英文短句 18 组全绘制，第二轮面板发现中文 390 宽书页逗号行首，精简中文后只重验中文。
- 46/90｜中文 7df82976 18 组通过。英文取 1d082ca5 输出的 18 组，该场逐行绘制完成后仅因旧中文逗号失败。新增契约要求中英提示保留 3 秒并区分历史数值表，待单撤提示与最终成品对账。
- 52/90｜[双雷实机](runs/stormTimingCheck/c3e7cdce-f24f-4ea7-a33f-9f310fbc455f/windows.log)九段通过。S+84/97/110/125 两场云雨，S+146 只余豪雷与雷光焦痕，S+314 雷光焦痕已退，S+764 豪雷仍在，S+1054 仅焦痕，S+1304 全清。实收 S+80 和 S+560 各一道雷。[中英文提示撤修](runs/lightning-fade/hints.log)均退出 1 后恢复退出 0。最终资源已[重新打包](runs/lightning-fade/repackage.log)，[源码和成品契约](runs/lightning-fade/contracts-final.log)通过。下一步单云取景与最终对账。
- 54/90｜对账初次在隔离撤修服的旧中文提示处停下。确认该资源 SHA-256 与已留存旧提示完全相同。仅该服按先前文案逐键对比，其他客户端和正式包仍须全部相同。
- 56/90｜[最终对账](runs/lightning-fade/audit.log)通过。JAR 与双雷、单云、面板的 282 类和 141 资源逐字节相同。对主线成品忽略换行，仅 StormParams、StormPlan 及两种语言的 lightning_hint 变化。确认 10 项不同单测通过，[双语 36 组](runs/lightning-fade/panel-verified.tsv)按三档、三尺寸和两个页面与正式 JAR 逐条比对通过。
- 59/90｜[单云实机](runs/lightningSolo/481e1b4f-9424-4870-bab1-d3cdda8a0875/windows.log)13 段通过。[六帧对照](runs/lightning-fade/lightning-fade.png)同机位等幅裁切，未调色。[明暗取样](runs/lightning-fade/visual.log)用同高度左右天空亮度减 14 为阈值，S+95、101、108、113、119、125 暗区宽 192、168、124、94、57、21 像素。S+144 和 159 云雨与阵风绘制为零，余痕在 S+310 已无绘制。下一步独立提交与冲突预检。
- 61/90｜功能提交 ee33fdf 与本地 main@0d1575f 的 merge-tree 预检无冲突，预测树 cd840e67 与该功能提交一致。交接文档单独提交，含交接的最终预检另记 preflight.log。

## 以下为主线记录
# NOTES · 教科书悬停数值｜2026-12-30

## 当前｜feature/textbook-tooltips

- **已完成，未合并**｜本地 `main@0d1575f` → 独立树 `D:/Develop/mtr-textbook-tooltips`，功能提交 `55e769b`。15 本正式书均可悬停查数值，中英文、无需 Shift。右键查阅、学习条件、施法、价格与伤害不变。见[交接](HANDOFF.md)、[实机三书](docs/player-media/textbook-tooltips.png)、[全部 15 本](runs/tooltip/all-15.png)。
- **已验证**｜构建和单测 186/186、独立 GameTest 194/194、源码及正式包契约、31 组实际悬停与像素检查通过。修复前后证据见[撤修记录](runs/tooltip/proof.log)和[图像对照](runs/tooltip/pixels.log)。[JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) 的 SHA-256 为 `ea4cabca7bbb6b42d1b4f89e83182344f1119eab5ee809fc77c846d3513cb313`。
- **下一步**｜只报告并保留独立分支，不推送、不合并。功能提交对本地 main 无冲突，最终含文档预检见[记录](runs/tooltip/preflight.log)。未测个人存档、公网多人和第三方字体包。

### 本支进度与证据

- 07/90｜从干净的本地 main@0d1575f 新建 D:/Develop/mtr-textbook-tooltips。正式书水 5、火 5、土 4、结界 1。现有 SpellBook 仅实现右键查阅。用户已选按属性分色，悬停显示三档时间和各术数值，见 [规则](RULES.md)。下一步核对真实数值来源、实现和验证。本支不合并、不推送。

- 13/90｜[规格](docs/specs/2026-12-30-textbook-tooltips.md) 和 [计划](docs/plans/2026-12-30-textbook-tooltips.md) 已写。提取水弹伤害、雨速修正和雾区上下界常量供两端共用，开放雾内索敌距离。数值不变。确认雷光和土枪均从松键起算冷却，双雷仅雷光有爆炸。待接提示及其验证。

- 15/90｜新增客户端 TextbookTooltip、BookEffects，按绑定 ID 和系别取同步术式，按游戏常量组装 15 本书的专属效果。魔力、已学、自动档、各档练习来自本人的实时数据，保留原物品和原版高级提示。待译文、实机宽度核对及回归。

- 18/90｜已补中英文各 68 个短标签及单位。JDK 21 Wrapper compileJava 通过，见 runs/tooltip/compile.log。未修改 K 布局、共用控件、书页、协议或玩法。下一步用独立临时世界经实际物品格与字体采集图像并核对。

- 28/90｜首轮启动失败，ModDevGradle 的 systemProperty 需要字符串，已修工具参数并补快速检查。临时世界 23174dc7 实际绘制 31 张，宽度检查发现中文初级表头 144 像素，英语提示最宽 180，居中雷光正文断行。旧检查把原版底边留 3 像素当成裁字，需分别验字形与背景。三档、颜色、学习状态和魔力同步已采样。下一步优化窄屏并留撤修证据。

- 36/90｜数值列按字体量宽，136 像素内左右对齐，超长双项各占一行。练习目标与窗口另列，伤害区分直击、贯穿、范围，土砦加升起上限。新增实际数值、分色、绘制行数、原版书、F3+H、双语及绑定契约。待隔离撤修和成品验收。

- 39/90｜[隔离快检](runs/tooltip/proof.log) 已验证四组撤修。错传布尔开关、删掉提示注入、漏水弹专属数值、删中文速度占位符各自命中断言退出 1，恢复原 SHA 后均退出 0。472 份输入字节一致。窄屏旧版只在 runs/tooltip/proof 内复现。

- 47/90｜[窄屏撤修](runs/tooltip/proof.log) 单撤 TextbookTooltip，英文雷光三档行宽 151–154，14 行被拆成 16 行，真实客户端断言退出 1。恢复原文件后同命令 0，472 份输入逐字节复原。[实机](runs/tooltip/proof/runs/textbookCheck/78b9fb18-194d-4959-adaf-91597104efcc/hover.txt) 480 宽中文和 320 宽英语各 15 本，授术后英文生存背包 1 本，合计 31/31。原版书、同步中、失效、自动档、魔力、三档计数和 F3+H 通过。
- 47/90｜本树 [Wrapper build](runs/tooltip/build.log) 通过，186 项单测无失败和跳过。[源码与 JAR 契约](runs/tooltip/contracts.log) 通过。独立 GameTest 运行中，待核对图像、包和冲突。

- 50/90｜[独立 GameTest](runs/tooltip/games.log) 194/194，Wrapper 退出 0，正常停服。首次启动报告缺少 server.properties，之后已自动生成。发现同基线 feature/lightning-dissipation 把云散改成 7 秒，当前 main 为 60 秒。产品直接读 StormParams.clearEnd，开发样本预期需一并随运行配置变化，避免未来整合误报。

- 59/90｜[像素](runs/tooltip/pixels.log) 对照 31 张真实截图的标签、蓝色魔力、绿色距离、按需红色伤害与三行金色时间。隔离图片水弹伤害改灰退出 1，恢复原 SHA 后 31/31。已保留 dev/textbooks/verify_tooltips.py、[三书实机裁图](docs/player-media/textbook-tooltips.png) 和本机[全 15 本](runs/tooltip/all-15.png)，同步 README。
- 59/90｜[成品](runs/tooltip/audit.log) 286 类、141 资源与正式构建及实际客户端产品输出逐字节一致。中英各增 73 键，原各 145 键保留。正式游戏数据无实质改动。仅调整开发检查中雷光云散预期读取运行时限，已 [联编](runs/tooltip/probe-compile.log) 通过，未重跑未变产品场次。

- 63/90｜功能提交 `55e769b` 的预览树 `7aa3ee01` 与提交树一致。附查 [K 快捷栏、雷光退云、土系放置及结界工作快照](runs/tooltip/product-preflight.log)，共有功能路径未冲突。更新后的雷光开发检查做了[时限对照](runs/tooltip/profile.log)，旧样本将另一支的 7 秒报成 60 秒，更新后两份配置分别为 60 秒和 7 秒。未引入其他分支玩法。

## 以下为主线历史


# NOTES · K 面板横向魔术快捷栏｜2026-12-30

## 当前｜feature/k-panel-spell-bar

- **已完成，保留独立分支**｜本地 main@0d1575f → D:/Develop/mtr-k-panel-bar，功能提交 bfbce10。K 目录和熟练度页上方显示实时十格，点已有术只看详情，另按「移出栏」。[实机图](docs/player-media/k-panel-spell-bar.png) · [交接](HANDOFF.md) · [成品](build/libs/mushoku_tensei_reborn-0.1.0.jar)
- **已验证**｜源码与成品契约、187 单测、194 GameTest、主菜单面板、540 组双语介绍、新建本地世界实操、九帧图标与四组隔离撤修均通过。JAR SHA-256 为 `d9fc263aa058bc84259fcc8261558524ff76d7ef9728e2b23692d7734976e8e4`。未进个人存档，未测公网联机及第三方资源包。
- **下一步**｜无需开发或重复测试。只报告，不合并、不推送。最终提交及同基线工作树快照以本机 [预检日志](runs/k-bar/preflight.log) 为准。若用户以后安排集成，先确认 main 和其他工作树是否前进。

### 分项进度

- 07/90｜从干净的本地 main@0d1575f 建立 D:/Develop/mtr-k-panel-bar。只预检，不合并、不推送。现有 SpellView.bar() 是 HUD 与 V 共用的有序列表，EditBar 回包触发 refresh。保留原有详情按钮。已发问横栏点击方式，先做布局和显示。
- 09/90｜用户确认点击已有术跳到详情，另按移出，已记 [规则](RULES.md)、[规格](docs/specs/2026-12-30-k-panel-spell-bar.md) 和 [计划](docs/plans/2026-12-30-k-panel-spell-bar.md)。下一步十格布局与共享绘制。
- 10/90｜已为固定十格和面板整体留高，缩放同步生效。提取 HUD 单格绘制，横栏当前术用上沿金色指示，保留竖栏左标、按 ID 冷却和缺图徽记。待接入与编译。
- 11/90｜目录和熟练度都接入同一横栏，图标支持中英悬停和键盘聚焦。点击按系、阶和术 ID 定位，只在原按钮发 EditBar。空格不操作，横栏滚轮不翻详情。待接测试与实机。
- 13/90｜布局单测增加十格宽度、居中、间距和新缩放下限。dev/panel 改用实际缩放点击，详情图检查排除横栏同图。准备首轮契约和布局。
- 15/90｜[源码契约](runs/k-bar/contracts.log) 与 [布局单测](runs/k-bar/layout.log) 通过，JDK 21.0.13.1。先核对缩放改变后的全术介绍换行。
- 18/90｜[实机介绍](runs/panelCheck/0d908198-ee6f-4000-aa0f-6b2a7e3be91f/descriptions.tsv) 中英、15 术、三尺寸、三档、书和面板 540/540 通过。布局单测 5/5。首次源码契约输出中文重定向乱码，退出 0，后续成品证据用 UTF-8。
- 20/90｜新增 PanelCheckRow，记录实际提交的格子、图标、当前标记和冷却，按画出的中心点击，检查从熟练度进入结界、同阶第三术火断、移除请求、空位、追加及清空。可用 -ProwOnly 定向撤修。
- 24/90｜[主菜单实机](runs/panelCheck/9290debb-800a-4eb3-aaad-a8256900ebc9/result.txt) 通过。原中英五尺寸、竖栏与新横栏五尺寸（中文）的绘制和编辑核对成功。接下来隔离撤修和临时世界真回包。
- 27/90｜隔离副本只撤横栏留高后，指定布局测试 fitBothTabsAndTheLastSchoolUnderForcedUnicodeScaling 失败。恢复原字节后同项通过，见 [记录](runs/k-bar/proof.log)。
- 32/90｜[撤修记录](runs/k-bar/proof.log) 去掉已占格控件命中应有十格实际零格，另一次只撤准确术页 ID 命中火断打开燃烧领域，两次独立退出 1，MagicPanel 原字节已还原。已保存布局 XML，构建时排除验证过的五项。
- 36/90｜[三组撤修](runs/k-bar/proof.log) 均命中目标并还原，恢复后横栏两例共享同一轮定向客户端通过。[一次性平坦世界](runs/rowWorld/54c733e3-f57f-4562-846b-a1d79e171f95/steps.txt) K 空栏、授 15 术、逐格加满、满栏拦截、熟练度跳火断、点移出后收到九格、重新加入排末尾、GUI 4 倍点击末格、V 换火球弹、移出当前术后选土枪，实际回包全部通过。
- 41/90｜[构建](runs/k-bar/build.log) 成功，5 + 182 共 187 项不同单测全过。[独立服](runs/k-bar/server.log) 194/194 并正常停服，初次缺 server.properties 后自动生成。单独调用 tests/contracts.py 的 check_jar 无缺口。正式 JAR 与两组客户端输出的 284 类、141 资源逐项相同，见 [对账](runs/k-bar/audit.log)。
- 44/90｜九张临时世界帧按位置抽取图标内部不透明像素，对照 JAR 全部相符。核对了空格、金框、缩放、移出补位与追加次序，见 [逐帧结果](runs/k-bar/pixels.log)。[README](README.md) 已加操作和[火断实机图](docs/player-media/k-panel-spell-bar.png)。接下来做冲突预检。
- 48/90｜功能提交 bfbce10。隔离包只去掉 MagicPanel$SpellSlot.class 后 [成品检查](runs/k-bar/jar-proof.log) 只报该类缺失，退出 1。恢复正式包字节后同项退出 0。四个同基线工作树[初检](runs/k-bar/overlap.log)的共用代码、语言与测试无冲突，进度账和规则账会冲突。待提交交接并核对最终 tip。

---
# NOTES · 土枪支撑与土砦落块｜2026-12-30

## 当前｜fix/earth-cast-placement

- **已完成，未合并、未推送**｜[交接](HANDOFF.md) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [最终只读预检](runs/earth-check/preflight.log)。工作树 D:/Develop/mtr-earth-placement，基线 main@0d1575f，功能和测试 3c85cb8。土枪仅需一格坚固顶面，土砦只补开放格，全占不结算。两项改动已按用户补充裁决实测。
- **结果**｜相关单测 8/8，独立服按不同场景 21/21，构建、源码与 JAR 契约通过。三组快速检查和三组独立服各单独撤修、报原错、原样恢复后通过。悬空样本边界另有一组。未跑无关全套，未进个人世界或测公网多人、第三方领地模组。
- **下一步**｜等用户另行安排，不合入 main。新提交或并行工作树有变动时只复核变化部分。以下逐项记录过程中遇到的问题和后续处理。

### 本支进度

- 07/90｜从干净 main@0d1575f 新建 D:/Develop/mtr-earth-placement。仅改土枪支撑和两种土砦的最终方块占用，完成后查冲突，不合并、不推送。已确认 EarthLance.clear 逐列要求坚固顶面，EarthFortress.clear 拒绝占位，EarthPlacement.place 逐格无条件写入。两项旧 GameTest 也写死了失败结算。
- 09/90｜三项边界已由用户裁决并记 RULES。沿用坚固顶面及空气、矮草、蕨白名单。土砦零写入不结算。BlockPlacement.commit 已在无快照时返回失败，PlayerChants 仅成功时扣魔、练习、冷却。下一步修改判定和针对性检查，隔离撤修复验，再核对成品和工作树。

- 12/90｜已实现土枪按整个底面汇总坚固顶面。起升前及每刻复查，仍逐列检查区块和全部 36 格净空、建造范围与权限。尚未验证。

- 13/90｜已实现土墙和堡垒在最终写入时逐格跳过非开放方块及方块实体，沿用同一保护事务和零写入失败路径。同步 README 和中英土砦受阻提示。另查到 ChantWindowGameTests 无咏唱样本依赖整墙失败，待一并改断言。

- 15/90｜土枪 GameTest 已把缺一角就退款改为最后支撑消失才退款，补单角上半砖起升、松键后换另一角石块、完整 36 格和下半砖拒绝。待运行。

- 16/90｜土砦 GameTest 已分开取消与生物、临时插箱、全满再空一格。检查原石、箱子及物品、矮草和蕨、其余墙格、单个穹顶落块与冷却；无咏唱和保护否决同样有占格。待运行。

- 20/90｜Temurin 21.0.13.1、Wrapper 9.2.1 离线 [build 与 gameTestClasses](runs/earth-check/build.log) 通过，定向 EarthMotionTest 5 项、FortressPlanTest 3 项零跳过。一次 [源码和正式包契约](runs/earth-check/contracts.log) 通过。尚未将编译结果当作独立服通过。

- 30/90｜隔离副本单撤土枪支撑命中单角上半砖起升断言，退出 1，原字节恢复后 1/1。另 [独立服首轮](runs/earth-check/branch-server.log) 16 项中 15 通过，checksManaAndPositionAtCompletion 的失败结算不符。原悬空堡垒中心在南偏 4 格，半径 5 跨过 15×13×15 模板边界。改为正中上移 3 格，新增逐列检查下方空气，单独验证该样本。

- 33/90｜新增 tests/contracts.py 快速检查，覆盖逐列支撑、单格拒绝整砦、写入漏跳占用格。准备在单独源码副本执行三个撤修变体。独立服撤回土砦总检已命中穹顶、保护、无咏唱三处断言。

- 37/90｜[快速检查](runs/earth-check/fast.log) 分别只撤三个 Java 文件之一，三次各命中对应报错并退出 1，恢复哈希一致并退出 0。[接入后源码契约](runs/earth-check/final-contracts.log) 通过。独立服总检恢复 3/3，单撤跳格时检查抓到覆盖箱子或占格。仅在样本副本改回旧中心，新增支撑前提报出 minecraft:barrier，证实为模板边界误支撑。

- 41/90｜[独立服撤修](runs/earth-check/proof.log) 土枪、整砦拒绝、跳格写入三组分别 1、3、1 项命中原断言，退出 1，恢复后原命令各退出 0。391 份输入与隔离前一致。[模板检查](runs/earth-check/fixture.log) 保留空气前提，旧位置报屏障，修正位置后仅重跑该项 1/1。按通过项合计 15 + 1 + 5 = 21 项不同 GameTest。
- 41/90｜[成品对账](runs/earth-check/audit.log) 两边 282 个类和 141 份资源均逐字节对应正式 JAR。与已验 main 相比仅三份运行类及两种语言各一条 earth_blocked 有实质变化，另 13 份资源仅换行。对账首版把首轮失败样本也拿来比较，已排除失败项，21 个通过方法均与最终对应方法相同。待提交与冲突预检。

- 45/90｜功能与检查提交 3c85cb8 对 main@0d1575f 的 merge-tree 退出 0，预测树 2b0fc51 与功能提交相同。最终含三份账本的提交哈希、预检和同期工作树快照以 [preflight.log](runs/earth-check/preflight.log) 为准。

## 以下为主线继承记录
# NOTES · 封锁结界地面圆阵｜2026-12-30

## 当前｜feature/confinement-ground-sigil

- **已完成，未合并、未推送**｜本地 main@0d1575f → 独立分支，功能与回归提交 775d20c。按用户确认，只画地面圆阵，半径 4 格、只需 1 格净空，隐形封锁向上 4 格。保留瞄空、水下、出入、禁魔与破界。双语介绍和缩略图已同步。[交接](HANDOFF.md) · [参考图与实机](runs/capture/sigil/reference-and-client.png) · [俯视和斜视图](docs/player-media/confinement-barrier.png)
- **已验证**｜186 单测、22 个不同独立服场景、36 组中英专章、临时世界重进与水下、三组隔离撤修、源码和正式包契约均通过。JDK 21.0.13，[JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 b62e2675e85c01918085a3d0bd04110ab4ddac8a715cd9cedb1b69e7b9382259。
- **下一步**｜仅报告，保留独立工作树。未测公网多人、第三方光影或个人存档。四个同基线并行分支与功能提交逐支预览未见代码冲突。后续若集成教科书悬停数值分支，需同步其 BookEffects 的旧体积描述，详见交接。[含文档的最终冲突预检](runs/capture/sigil/preflight.log)

### 进度与证据

- 08/90｜干净 main@0d1575f 新建独立工作树 D:/Develop/mtr-confinement-ground-sigil。禁止合并。参考 D:/BlockbenchAssets/magic_animate_effect/Confinement_Barrier.webp 为 512×288、228 帧，供重绘取样。已定位绘制、双重空间检查、隐形碰撞和双语共用介绍。下一步核对边界及支撑裁决、重画图案。

- 09/90｜已获裁决，地面一格净空，保留原有四格隐形边界、瞄空及水下成阵。前约 60 帧为可用圆阵画面。

- 18/90｜[规格](docs/specs/2026-12-30-confinement-ground-sigil.md) 和 [计划](docs/plans/2026-12-30-confinement-ground-sigil.md) 已写。ConfinementCast 起手和结算改为按真实落点测一格净空，沿用原来的隐形高度和半径。新增整格、半砖与高处禁魔通行场景。修正受阻样本、水下驱动及双语共用介绍，待测试和撤修。

- 26/90｜初次整格样本用 float 减眼高，比整数面高 0.00000489，恢复后仍受顶板阻挡。已改 double 并断言眼高精确。保留检查仅退回基线 ConfinementCast 时两处分别报起手和半砖净空不足，恢复原字节后独立服 2/2 通过。[撤修](runs/capture/sigil/proof.log)
- 26/90｜重绘 SVG 五尖角、四组主符、卷线和中心纹，烘焙 512×512 纹理及 96×96 共用缩略图。Java 已改为单平面四顶点，着色器与实机结果见下。

- 40/90｜起初英文多句被原有契约拦下，改为一句，双语均说明半径、净空、封锁高度与解界。[源码契约](runs/capture/sigil/source-final.log)、[Wrapper build 和 186 单测](runs/capture/sigil/build.log) 通过，含 4 项布局。
- 40/90｜临时世界 [sigil01](runs/confinementCheck/sigil01/result.txt) 1016 帧，一次扣费、取消、第一人称、第三人称、侧面、俯视均有图。[重启](runs/confinementCheck/sigil01/reopened.txt) 556 帧，同一存档与 UUID，双端入阵、退回受阻、禁魔、内解后走出通过。并行教科书提示工作树 BookEffects 仍含体积，未改对方文件。

- 45/90｜[独立服](runs/capture/sigil/server.log) 其余 20/20 通过，加已恢复的净空测试 2 项共 22 个不同场景。只筛选注册注解，覆盖本术全套和大火球、狱炎组合。首次启动自动补建 server.properties，正常关服。[实机专章](runs/panelCheck/9ce660b2-8307-4f87-81c1-6c5fd3e131e5/descriptions.tsv) 36/36，三档、三宽、中英和两个屏幕，含 F8 改绑。已将俯视图案、侧视无立壁和重进像素核对接入开发驱动。

- 52/90｜[水下](runs/capture/sigil/pool01.log) 792 帧，正确收到受阻回执。六层水下早、中、末、成阵与遮挡的可见像素 609 / 6171 / 7382 / 8240 / 0，始终没有上层纹样。重启后阵内可见，解界后 0。旧中英文触发契约，恢复通过。仅换回基线渲染类及片元程序，契约和实机均命中立壁，复原实机进行中。

- 56/90｜[画面和介绍撤修](runs/capture/sigil/visual.log) 已完成。旧绘制实机 1014 帧，成功成阵后报立壁或顶盖，退出 1。恢复同一组原字节再跑同命令，1013 帧通过，半径 202.83 像素，圆周 1908/1908、主纹 25960/25960，外侧 0。隔离树的 src、tests、dev 已整组还原。
- 56/90｜[正式包契约](runs/capture/sigil/jar.log) 和 [对账](runs/capture/sigil/audit.log) 通过。282 个产品类和 142 项资源与最终实机输入相同。对比 main 历史成品，仅结界绘制、净空、双语与图案有变，新增 1 项纹理，无删除。README 并排使用原生俯视和斜视截图裁切。

- 62/90｜含交接提交 46e0214 对 main@0d1575f 预检退出 0，预测树等于本支，主树无改动。分别与教科书提示 536056a、K 横栏 e2dc382、雷光消散 9f1ad31、土系放置 b6d5796 预检，冲突均限 HANDOFF.md、NOTES.md、RULES.md。程序、测试和资源无文本冲突。无合并、无推送。最后只补本条，最终版本号见 [预检](runs/capture/sigil/preflight.log)。

## 以下为主线历史

# NOTES · 数值设计与单术教科书已合入 main｜2026-12-30

## 当前｜本地 main

- 已合并｜`main@19e974c` → `94909d8`（`design/spell-balance@26a497a`）→ `86851e4`（`feature/spell-textbooks@0b629a7`）→ `372a9e7`（数值实装和回归检查）。两个来源提交均在主线历史中。组合预检和实际合并无冲突，未推送。
- 已实现｜设计表共 116 项，已开放的 15 术按表实装。15 本书只读，学习限管理员指令，新玩家 10/10，移除七本旧书和配方。原咏唱、冷却、存档与按键规则见 [RULES](RULES.md) 和 [玩家说明](README.md)。
- 主线已验｜JDK 21.0.13，重新生成客户端、服务端、GameTest 三组参数。[构建和单测](runs/merge-books-balance-20261230/build.log) 186/186，[源码及正式包契约](runs/merge-books-balance-20261230/contracts.log) 通过，[独立服](runs/merge-books-balance-20261230/gametest.log) 194/194，正常停服。最终 [JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) SHA-256 为 `e8ce49101bddfba57e6be354262bff2ef6a2b9d00066d4eb42a5f257c3c53dbe`。
- [包内容](runs/merge-books-balance-20261230/audit.log)｜282 个类、141 个资源与主树构建输出逐字节一致。与候选相比，仅 13 个文本资源换行不同。[候选复核](runs/merge-books-balance-20261230/candidate/audit.log) 和 [七组撤修](runs/merge-books-balance-20261230/candidate/proof.log) 已保留。每组只撤相应改动，目标断言退出 1，恢复原字节后同命令退出 0。
- 下一步｜本次合并没有剩余开发项。未进入个人世界，未测公网多人或第三方光影。Gradle 的弃用提示仍在。详见 [交接](HANDOFF.md)。

## 本次候选过程｜以下 runs/integration 均在 D:/Develop/mtr-books-balance-20261229

- 预检｜三个工作区干净，基线 main@19e974c。design/spell-balance@26a497a 与 feature/spell-textbooks@0b629a7 单独及组合 merge-tree 均退出 0。隔离树 D:/Develop/mtr-books-balance-20261229 按此顺序合并为 94909d8、86851e4，树 3379ffd4 与预览一致，无冲突，源码契约通过。
- 差距｜数值分支仅设计，15 个正式术中 14 项耗魔、10 项伤害或上限、5 项时长和目标存在差异。用户已选本轮同步实装，保留 10/10 和仅指令授术。隔离候选原版 PanelLayoutTest 通过。下一步逐项迁移游戏、说明、测试和实机样本。
- 已实现｜从对照表按 ID 迁移 14 份耗魔，封锁结界仍为 100。已改吹雪、两种土攻、四种火攻的伤害常量，浓雾 480 tick，火球弹和火环点燃 3 秒，火环 180 tick。下一步处理分环计数和雷后暴雨。
- 已实现｜燃烧领域按环和目标 UUID 记录成功接触，最多 3 次，重叠脉冲只扫描一次。豪雷、雷光分别在 960、1200 tick 结束，38、60 点，降雨和减速共用结束曲线，雷后云层复展，原焦痕与提前散场时长独立保留。待测边界。
- 验证｜首轮单测 6 项因旧时限、云核只缩不展、1 点水弹样本失败。按新时序与 4 点水弹更新后全套单测通过。服务端样本已迁移，新增火环三次上限及雷光持续减速，待跑独立服。
- 失败与处置｜首轮独立服 193 项中 3 项失败。土枪样本仅有 10 点，浓雾 100 点能放 6 次，破界样本的雷光延长后会干扰后续雨区。补充显式供魔、六层雾与两个施法者的云清理，保留原移速断言。同步 HUD、火断、土针鼠、土落弹驱动。
- 通过｜第二轮隔离候选的独立服 193/193，无失败，见 runs/integration/server-second.log。RULES 正式表已同步当前 15 术，源码契约通过。下一步核查实机、成品、跨分支契约与撤修。
- 实机｜临时世界 66f4a163 创造页、15 本逐一打开、窄屏翻页、只读、指令回显与 10/10→100/100 通过。全量面板 9008ba0a 在中文 320 宽狱炎火弹 K 面板句号单独成行，扩大 5 术孤行检查至全 15 术。
- 通过｜扩大自检捕获豪雷、雷光与狱炎火弹 9 处孤行，第一次改文案仍有 3 处，第二次修订后 7cde8240 中英 540/540 组通过。README 同步 15 术与 25 点土针鼠实机图。加入对照表右栏、正式 JSON、规则表与同步检查、三档全书价格 GameTest，待撤修复验。

- 接续｜main@19e974c 和两个来源未前进，候选有上轮未提交整合。已查 runs/integration 的候选构建、成品契约、15 个实机封面和 20 个 HUD 场景通过。双雷 c118f109 两发各一次、五个时段云雨通过。193 项独立服运行后新增了三档价格测试，未计入旧结果。
- 已改｜原双雷驱动只检查残留记录，无法发现有记录却没有绘制焦痕。增加实际提交次数、风雾检查和雷光焦痕已消失但两片云仍降雨的时间窗，待隔离撤修。

- 已验证｜runs/integration/proof.log 记录隔离撤修。土落弹价格退至 20，契约命中 12/20 不符。恢复旧收雨曲线在 660 tick 提前停雨，目标是 960 tick。去掉火环上限，独立服命中第 4 次接触。仅漏绘残留焦痕时 S+1054 记录 1、绘制 0。各退出 1，原字节恢复后退出 0。实机 88171bcc 六段绘制与两次落雷时点全部通过。
- 已修｜dev/storm2c 的 100 次水弹样本仍只给 100 点，只够 25 次。改为提供 400 点、检查同步练习和余额，再恢复豪雷样本的 100 上限。新增契约按水弹 JSON 实价核算实际按键，待撤修。

- 2026-12-30 接续｜仅将同步价格截到 10，独立服命中浓雾应为 15 实际 10。退回三句旧中文，真实面板命中豪雷、雷光和狱炎的九处孤行。把 400 点练习池换回 100，契约命中 100 × 4 供魔不足。各退出 1，恢复同一文件后独立服 1/1、中文 270/270、契约退出 0。连同前四项共七组，见 [撤修日志](runs/merge-books-balance-20261230/candidate/proof.log)。
- 2026-12-30 复核｜开发驱动联编通过。[临时平坦世界](runs/merge-books-balance-20261230/candidate/water-client.log) 61efa8a7 用真实按键完成 100 次水弹，400→0，完整练习 100。恢复上限并补满后，打断豪雷不计次不扣魔，成功后 100→37，练习 101。只采练习到豪雷付费这一段，未进入个人世界。
- 2026-12-30 技能｜已更新本地 merge-branch-runtime-repair 和 checklist，补设计与实装区分、命令授术、供魔校验、分段绘制和撤修案例，旧学习按钮示例仅适用于旧版。quick_validate.py 通过。下一步核对成品和实机输入，再在 main 重建交付。

- 候选核对｜交集仅三份账本和 tests/contracts.py。两支共 127 条路径均保留，设定原文完整。候选共 186 单测、193 项独立服加新增三档价格 1 项分次通过。最终候选 JAR 的 282 类和 141 资源与双雷、中文撤修恢复、100 发练习和定向服完全相同。540 个不重复的中英文组合与实际右键打开 15 本的价格均与正式数据相符。
- 输入差异｜早期 15 本实测后修订三句中文，已由 540 组和中文恢复的 270 组覆盖。早期面板与教科书使用的 Chant 无参样本还是 1，javap 确认改为 4 只改测试默认值，正式施法始终读术式。后加的 ClientStorm 统计只影响双雷实测。详见 [核对](runs/merge-books-balance-20261230/candidate/audit.log)。

## 以下为合并前各支记录

# NOTES · 一术一书｜2026-12-29

## 当前｜feature/spell-textbooks

- **已完成，未合并**｜本地 main@19e974c → 独立工作树 D:/Develop/mtr-spell-textbooks，功能和测试提交 8463bbd。15 本书按水 5、火 5、土 4、结界 1 排列。只读，指令授术。默认 10/10。旧书及配方已移除，不提供兑换。[交接](HANDOFF.md) · [成品](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [创造栏](docs/player-media/textbook-shelf.png) · [书页](docs/player-media/textbook-page.png)
- **已验证**｜185 单测、191 项独立服分项结果、临时世界 15 本实机、双语资源、九组撤修和成品对账。功能提交与本地 main 预检无冲突。最终含交接文档的 SHA 和预检结果见[日志](runs/capture/spell-textbooks/preflight.log)。
- **下一步**｜只向用户报告，保留分支，不推送、不合并。未进入个人世界，未跑公网多人、第三方资源包或英文实机。用户若另行安排集成，先核对 main 是否前进。

### 本支进度与证据

- 06/90｜独立树 D:/Develop/mtr-spell-textbooks 从干净 main@19e974c 建立。只预检不合并。现有水 5、火 5、土 4、结界 1。旧客户端按整系取章、服务端只查系别，创造栏遍历全部注册。已就合成、旧书和学习门槛发出裁决问题。下一步接单术绑定和分类，再验真实学习与回退。
- 14/90｜用户裁决取消旧书和合成，新书仅供查阅，所有术只许命令学习，初始魔力 10。允许一次性实机并留图。已更新规则。下一步核对初始上限、迁移和授术路径，更新规格和测试。
- 17/90｜已确认新玩家 10/10，重生回满个人上限，保留管理员设置和已存值。[规格](docs/specs/2026-12-29-spell-textbooks.md) · [计划](docs/plans/2026-12-29-spell-textbooks.md)。发现缺少已学附件的旧档原会自动授水弹，需要一并关掉。
- 19/90｜15 个正式物品按系、阶、ID 登记，创造栏只收录这份清单。书页按术 ID 和系别取一术，窄屏仅左右页，改显示授术指令或已学称号。移除学习请求、回执和无记录送水弹。默认魔力改为 10。尚未编译，待资源和测试迁移。
- 20/90｜清除七套旧模型、贴图、配方和染料标签。正式 15 本书配双语术名和单层静态模型，沿用水滴和封锁结界徽记，新绘同系其余 13 个图案。待验实机。
- 24/90｜新增创造页及搜索 15 格逐个对照、旧物品与所有工作台产出排查、正副手和满练习只读、逐术短命令、旧档保留与无记录不送术。修改上限调整和重生断言。待迁移各施法测试的准备步骤。
- 27/90｜正式编译通过，GameTest 初次编译发现旧 MasteryGameTests 仍直调已移除的 loaded，改为真实发布 LoadFromFile 事件。已迁移各术准备条件，用授术和显式的 100 点施法样本保留原数值断言。未将编译失败算作回归证明。
- 31/90｜独立服首轮 4 项失败。两项仍断言新玩家余额 100，一名解界访客漏配施法所需的 100，另一个未模拟登录就改上限导致余额按新上限首次初始化。改正样本，保留付费和禁魔断言，只重验失败项。
- 36/90｜独立服首轮实际 190 项，186 通过，4 个修正后的样本以同源定向 runGameTestServer 全部通过，合计 190/190。已迁移面板、土针鼠、HUD 与施法驱动，旧版分系书和读书解锁不再作为准备条件。
- 39/90｜纯逻辑也移除可按门槛写入进度的 learn，只保留历史门槛数据计算和授术 grant。新增源码与 JAR 契约，独立根据术式数据核对顺序、封面、双语标题、学习入口、旧配方和 10 点上限。
- 44/90｜Wrapper test build 成功，185 单测零失败零跳过，源码与正式 JAR 契约通过。新增 dev/textbooks 真实客户端驱动，按真实创造页、逐书右键流程、窄屏、授术同步与魔力检查，使用独立临时世界。
- 50/90｜[一次性客户端](runs/textbookCheck/8ae6bc6f-2865-4bae-8cca-893d676a1f87/result.txt) 通过。真实创造页次序与同步目录相同，切生存逐本右键，核对 15 张介绍、插图、耗魔、对应命令、无解锁按钮。封锁结界在窄屏翻到右页后用指令授予并同步，魔力 10/10 → 100/100。共 21 张图。
- 56/90｜实际创造栏 15 格与正式包贴图逐格比对，各 604 个不透明逻辑像素，RGB 通道最大差 3。15 份模型在补齐本机 1.21.1 原版 generated 父模型后结构与依赖均通过。额外联编发现 dev/mana 新循环 id 与玩家 ID 同名，已改为 spellId。
- 62/90｜[撤修](runs/capture/spell-textbooks/proof.log) 已证缺档自动授水弹、创造页同系错序、默认 100 三个变体在单独的原断言失败，恢复后分别通过。联编修复后通过。另发现结界实机样本只在 REOPEN 分支设置 100，挪到共享准备处并加快速检查，旧风暴脚本明确设置上限和入栏。
- 65/90｜单独恢复旧学习协议、整系翻页、旧水书配方、仅重启补魔、HUD 旧书引用，全部命中契约并还原通过。共 8 组撤修，隔离产品和测试与工作树字节一致。README 新增教科书查阅方式、授术与上限命令及[实机创造栏](docs/player-media/textbook-shelf.png)、[书页](docs/player-media/textbook-page.png)。
- 69/90｜新增[实机图逐格比对](dev/textbooks/verify_covers.py)，仅在隔离 JAR 将浓雾误绑水弹，命中第 2 格，恢复后通过，合计九组。正式 JAR 281 类与 135 资源对实机逐项一致。增加新玩家读浓雾书、低权限拒绝、授权、缺魔拒绝、提高到 20、补满后实际成雾的独立场景。
- 72/90｜新增新玩家场景 1/1 通过，独立服按分项合计 191/191。最后一次定向服与正式包 416 项完全相同。早期 190 项在移除无调用的 SpellProgress.learn 前运行，未重跑无关场次。正式包 SHA-256 5a1cf837d12f1ebdd83b30f000c23598ecbc0d1f36b725ec5890badbdf5fa18a。下一步提交和只读预检。
- 74/90｜功能和测试 8463bbd 对 main@19e974c 的 merge-tree 退出 0，预测树与功能提交相同。九组开发驱动最新源码联编通过。文档交接提交后末次含文档预检以 preflight.log 为准。

## 以下为基线记录

# NOTES · 三支合入 main｜2026-12-29

# NOTES · 魔术分级数值设计｜2026-12-29

## 当前｜design/spell-balance

- **设计完成，未合并**｜[魔术设定.md](docs/setting-bible/魔术设定.md) 按七阶列 116 项，含 28 项项目等效等级，另列冰枪暴风雪连用。主要提交 `1a5f123`。原始存档、咒文与三档咏唱/CD 未改。[交接](HANDOFF.md) · [现行值核对](runs/capture/spell-balance/audit.log) · [源码契约](runs/capture/spell-balance/contracts.log)
- **游戏现状**｜本次交付供后续制作使用，`src/` 无变化。现有 15 门中封锁结界数值已相符，另外 14 门仍运行旧数值，详见[现有法术对照](docs/setting-bible/魔术设定.md#现有法术对照)。无需重做数值设计。禁止自行合并或推送。

### 进度与证据

- 06/90｜已从干净的本地 main@19e974c 创建 D:/Develop/mtr-spell-balance。交付 [魔术设定.md](docs/setting-bible/魔术设定.md) 的项目数值区，独立分支不合并。原作与三档表保留。已核对 15 份正式术数据，定表范围、强度曲线与同阶差异已集中发问。
- 11/90｜原目录去掉类别注释后 119 次列名，熔岩与溶岩、两处核爆炸去重后 117 条，含冰枪暴风雪连续用法 1 条。附注中的幻影结界、五种召唤条目和特殊术已计入。只提到类别的付与魔术不单列。
- 11/90｜按服务端核实，浓雾当前是 600 tick（30 秒），历史账本两处写成 20 秒。火环每 4 tick 检查一次并跳过着火者，土枪先扣后在失败时退还，雷光施法成功即成云、松键才开始 CD。当前 main 默认 100 点，平行的一术一书工作树拟用 10 点。下一步把现状和目标分开列，给浓雾偏差加回归检查。
- 15/90｜已校正 RULES 正式法术基线的浓雾 30 秒，历史试玩记录保留。新增 check_mist_lifetime，独立对照 DeepMist.LIFETIME 与当前基线；目标设计不参与此断言。待隔离撤修。
- 16/90｜[撤修证明](runs/capture/spell-balance/mist.log) 隔离副本仅将现行基线的 30 秒改回 20 秒，保留检查退出 1 并明确报 20 秒与 600 tick 不符，字节恢复后原检查退出 0。
- 20/90｜已收到全书范围、等效等级、均衡曲线与同级按用途折算的裁决并记 RULES。目录按七阶与用途归组，接下来核对时间档、逐项属性与实装差异。
- 24/90｜用户选标准折算、长效时限，已记规则。现有施法表契约扩展至三档和神级限制，尚未验证。按七阶统计 18 / 35 / 19 / 12 / 11 / 9 / 12 个独立数值条目，连续施法另计。
- 28/90｜雷系裁决定稿，雷光 80 魔力、60 伤害，电击 100 魔力、40 伤害、控制 5 秒。豪雷 48 秒、雷光 60 秒，落雷后仍有雨。已写入规则。
- 32/90｜[分级数值表](docs/setting-bible/魔术设定.md) 已写入。覆盖七级、28 个等效项、冰枪暴风雪连用、各类计时与 15 个现行 ID 对照。土落弹按 EarthPillarEntity.descend 的多人扫掠取范围 11。长效场地与每目标段数分别计算。待自动对账、撤修及最终预检。
- 37/90｜tests/contracts.py 已接入原作目录与分级表覆盖检查、折算、多段合计、等效标记、时长及正式 ID 对照校验。下一步隔离缺陷样本，再跑一次正式源码契约。
- 39/90｜首个隔离删项样本同时报水矢和「神击魔术」，后者是带中文括注的分类标题。该轮无有效结论。已改成要求术目有破折描述或括号内英文名，分离原目录读取和断言；下一步隔离回退判定，确认类别误收可被捕获。
- 41/90｜[分类撤修](runs/capture/spell-balance/heading.log) 仅还原旧识别条件，新增断言明确报分类名误收，恢复后通过。[另九项隔离样本](runs/capture/spell-balance/) 删术、丢等效标记、辅助加伤、多段超量、雷光错价、迁移表错时、截短 CD、无咏唱时长、神级去阵各命中断言，逐次恢复，18 份输入全部复原，恢复检查退出 0。
- 43/90｜本分支新增契约随 [python tests/contracts.py](runs/capture/spell-balance/contracts.log) 正式执行一次，退出 0。没有修改游戏运行、数据或构建输入，不重跑主线构建、JUnit、GameTest 或客户端。待现行值交叉对账和只读预检。
- 46/90｜[独立对账](runs/capture/spell-balance/audit.log) 设定原文归一换行后与基线 23807 字节相同，13 个目录链接有效。临时脚本初版按行号跳过表头，少读每级首行，不计入结论。改按表头识别，保留分级计数断言，[还原旧偏移](runs/capture/spell-balance/audit-first-row.log) 命中漏行，恢复后七阶齐全。15 门现有术的中文、ID、等级、旧耗魔、伤害和时长对应，14 门耗魔、10 门伤害或上限、5 门时长待后续制作，只有封锁结界已满足本次数值。
- 50/90｜主要提交 `1a5f123` 对 `main@19e974c` 的只读预检返回 0。同期一术一书的 tests/contracts.py 未提交快照与本支预览无冲突且可编译。最终文档及主线检查见本机[只读预检](runs/capture/spell-balance/preflight.log)。
- 下一步｜本次设计无待补项。保留独立工作树和三个裁决组，待用户安排制作或合并。后续仅复核有变化的输入。

---

## 当前｜fix/chant-practice-count + feature/alt-hud + fix/confinement-underwater

- **已合入**｜三个分支已按 `fix/confinement-underwater` → `fix/chant-practice-count` → `feature/alt-hud` 合入本地 `main`。合并提交依次为 `018f6fc`、`d86a838`、`bef57f5`，接缝契约为 `88c82a1`。三个 tip 都已是 `main` 祖先，工作区干净，未推送远端。
- **冲突核对**｜三个分支都从 `main@b0fe557` 分出。代码、资源和测试自动合并无冲突。文档改动若先合入练习计数与 Alt HUD，再合入水下结界会在 `HANDOFF.md` 冲突，先合入水下分支后全部顺利合并，未丢产品改动。
- **已加检查**｜`tests/contracts.py` 新增三支合并接线契约，锁定实际咏唱档位计数、Alt 模式协议与服务端会话锁定、水下结界两个渲染阶段，以及两组回归测试入口。
- **已证明**｜隔离候选树临时恢复 `b0fe557` 的 `ChantMastery.java` 后，契约退出 1，准确报实际档位计数缺口。恢复固定文件后 SHA-256 保持 `da2dddddd4a6c8c3dc347343a753e7d3ac68196a946a18274e675b66ad483379`，相同契约退出 0。红绿日志在 `D:/Develop/mtr-three-merge-20261229/runs/merge-three-20261229-seam-{red,green}.log`。
- **主线已验证**｜最终 `main` 重新执行 `test build`、`python tests/contracts.py --jar build/libs/mushoku_tensei_reborn-0.1.0.jar` 和独立 `runGameTestServer`，分别成功、成功、192/192。日志为 `runs/merge-three-main-20261229-{test-build,contracts,gametest}.log`。 正式 JAR SHA-256 为 `fe40bf3f55760a85bf07be76f842c57468cb326544f8b2c6d4ec0ff67e69a220`。
- **技能已更新**｜`D:/Skill/skills/merge-branch-runtime-repair/SKILL.md` 及其 checklist 已加入三支合并接线门禁、文档冲突顺序和红绿撤修证据要求。
- **下一步**｜本轮无剩余合并开发项。未测公网多人、第三方光影、领地模组和个人存档。Gradle 仍有弃用提示，GameTest 日志另有一次 Yggdrasil 公钥请求超时，但本地测试 192/192 完成。

## 以下为合并前来源记录

# NOTES · Alt 法术模式｜2026-12-29

## 当前｜feature/alt-hud

- **已完成，未合并**｜工作树 `D:/Develop/mtr-alt-hud` 基于本地 `main@b0fe557`。功能与检查 `10e88dc`。只预检、报告，等用户另行安排。[交接](HANDOFF.md) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [四档实机图](docs/player-media/alt-hud.png)。
- **已验证**｜按分项日志合计 8 项单测、49 项定向 GameTest、36 组火球弹介绍、20 个生存 HUD 场景、构建、源码和成品契约通过。[对账](runs/capture/alt-hud/audit.log) · [撤修四组](runs/capture/alt-hud/proof.log) · [撤修两组](runs/capture/alt-hud/keyproof.log) · [只读预检](runs/capture/alt-hud/preflight.log)。
- **下一步**｜本轮无剩余开发项。不重复未变的其他主线验证，未测公网多人和第三方字体、光影、键位冲突。联机两端需同步更换版本。不推送、不合并，不进入个人世界。

### 进度与失败记录

- 04/90｜已从干净的本地 main@b0fe557 创建 D:/Develop/mtr-alt-hud，独立交付，不合并。实际基线仅土砦注册左 Alt，火球弹只在正上方飞满射程绽放。下一步核实施法锁定、弹道和 HUD 避让，记录规格。
- 13/90｜已记[规格](docs/specs/2026-12-29-alt-hud.md)和[计划](docs/plans/2026-12-29-alt-hud.md)。土砦单行旧字在 ManaHud，火球弹由 FireballEntity 负责射空和碰撞，原烟花广播可复用。基线的 dev/mana 仍以旧门槛 20 次准备样本，需随改动校正。
- 16/90｜已实现起手请求第 4 版、服务端核对选中法术和本发锁定。烟花档遇水熄灭，碰撞和射空走原烟花广播，不走火伤。土砦仍传给原结构入口。下一步客户端输入、画面与定向服检查。
- 17/90｜共用原改绑键，输入与 HUD 同读本地选择，按术记忆，换世界清空，持 R 禁切换。双语控制、K 与火书介绍和驱动已同步。下一步绘制图标与自适应布局。
- 18/90｜已绘制 96×96 spell_modes.png，四枚 14×14 原创像素图分别为火弹、彩焰、土墙与拱堡，含选中金框、暗框、锁与两行高的切角底板。下一步接入布局及实机验证。
- 19/90｜已接入 ModeHud 与 ModeLayout，按两档最大字宽择一行或两行，超长改键另起键帽，持 R 显锁，屏幕、F1、旁观与他人镜头隐藏。待编译、布局断言及实测。
- 22/90｜Wrapper 离线编译通过。新增记忆、错术请求和 360 种布局组合单测、资源及接线契约，覆盖旧驱动的练习门槛。开始定向单测和成品构建。
- 25/90｜初版失效案例已留 initial-mode.xml。PanelLayoutTest 4/4、模式状态 2/2 通过。长键名 + 持盾 + 四位魔力的键帽上沿在 156，咏唱计时安全线为 159。已压缩独立键帽 14→11 像素，补具体诊断。仅重验失效项。
- 27/90｜360 组空间边界已跑过，最后的常规宽幅断言又发现 85 像素容纳 18 像素汉字和 17 像素键名时多留 1 像素导致错误分行。调整到两边各至少 1 像素间距，保留单行断言。
- 28/90｜定向单测修复后通过，3/3 模式与 4/4 布局按分项日志统计。Wrapper build 成功，源码与正式包契约通过。启动火球弹 K 和火书的双语实机定向检查。
- 30/90｜新增三组独立服测试，通过 CODEC、真实施法结算与模拟观察者收包核对烟花无伤、攻击恢复、木墙、水、斜射、错术和取消。定向服包含启动协议影响的土砦、火球弹、窗口与结界弹体。
- 35/90｜已验定向独立服 49/49，含新增三项、旧正上方烟花和两种土砦。首启自动生成 server.properties 前有缺文件提示。火球弹双语介绍 36/36，三宽度、三档和改绑，书页与 K 实际画面均通过。启动隔离撤修。
- 41/90｜两组布局撤修均定向失败，恢复 789d28c2… 均通过，固定断言 885237d3…。撤去弹体模式传递，3 项新测试全部命中目标错误。dev/mana 已加入按键、自动重复、V 换术、取消、改键与收包样本，下一步核对像素和运行。
- 42/90｜隔离恢复后独立服 6/6。保留 17c25325… 契约，驱动恢复旧 20 次门槛命中无咏唱样本错误，恢复退出 0。已加入模式像素检查并启动一次性生存世界。
- 50/90｜首轮生存世界 20/20，斜射烟花一次、魔力 100→97、土砦堡垒回包与取消。图像测得 ALT 宽 18 而非样本 17，普通中文多分一行，窄屏多起键帽。已收窄左右内边距，增加真实 18 像素、504 组组合检查以及 ALT/F9 字形和标题行的像素检查。
- 56/90｜按真实字宽修复后 504 组和默认键单测通过，正式构建与源码、JAR 契约通过。临时脚本首次按 GBK 读 UTF-8 失败，已显式指定编码，未计为测试。
- 60/90｜[最终生存世界](runs/manaCheck/d4c083f0-069e-4dba-9e6f-9b2556e78b6b/result.txt) 20/20。中文一行，英文两行，实际 ALT 和 F9 字形、长键名、锁、V 轮换、自动重复、魔力、F1 与旁观通过。18px 回退和漏绘制各退出 1，原字节恢复各退出 0。已补 [README 实机对照](docs/player-media/alt-hud.png)。
- 63/90｜[正式包对账](runs/capture/alt-hud/audit.log) SHA-256 0926cbe9…，286 类、139 资源与生存实机相同。独立服及面板仅差客户端 ModeLayout.class 的最后键宽调整。对 main 包无删除、6 新增、13 实质更新、18 仅换行。六组撤修与恢复结果及隔离产品、检查、驱动原字节一致。
- 64/90｜功能提交 10e88dc 对本地 main@b0fe557、练习计数 7a9aecd 与水下结界 b766463 逐一预检退出 0。未合并。另两支历史分叉对原 main 的 3 与 15 处冲突路径不变，仍有重叠文本。详见交接。
- 67/90｜已按当前状态、已改文件、待办、踩过的坑更新交接。交接提交只改账本和本支计划。最终预检日志按提交号留在本工作树。

## 以下为基线历史

# NOTES · 狱炎火弹遇石停止｜2026-12-29
## 当前｜水面外看封锁结界 · 2026-12-29

- **已完成，未合并**｜本分支 `fix/confinement-underwater`，本地 `main@b0fe557`，功能 `d1e7d58`。水面外可见成形和成阵，实心方块仍遮挡。失败提示删除水的补充，K 和教科书写明真实圆柱尺寸及约 201 立方格。[交接](HANDOFF.md) · [实机对照](runs/capture/underwater/comparison.png) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar)。
- **后续**｜只报告，保留独立分支。未进入个人世界，未测第三方光影和公网多人。下文旧分支记录不适用于本次交付。

### 本支进度和证据

- 03/90｜已从干净的本地 main@b0fe557 建立 D:/Develop/mtr-confinement-underwater 和 fix/confinement-underwater。只修结界显示、失败提示与两处介绍，不合并。下一步核对渲染顺序、体积和已有验证。
- 09/90｜已记[规格](docs/specs/2026-12-29-confinement-underwater.md)和[计划](docs/plans/2026-12-29-confinement-underwater.md)。服务端碰撞按半径 4 高 4 的圆柱，体积 64π。水不挡射线，原客户端 AFTER_WEATHER 晚于水面写深度。主线独立服日志已确认 187/187，fc0f1f8 至本次基线 src 与构建无差异。
- 11/90｜已将结界本体提前至 AFTER_BLOCK_ENTITIES，保持深度测试和只写颜色，掌心仍在 AFTER_WEATHER。中英共用介绍补充圆柱半径、高度、近似体积，barrier_aim 只去掉有关水的补充。未改服务端或界面布局。下步验收实际换行和水下画面。
- 16/90｜源码契约初版在 source 赋值前检查，修正位置后通过。首次 -PbarrierPages 的 36 组无裁切，但实测换行表显示 320 宽 K 面板中文句号单独一行，640 宽书页右括号行首。已改中文措辞、将本术纳入既有孤字检查。仅中文待复验。
- 18/90｜已接 -PunderwaterBarrier。临时世界按 R 先验证空间受阻的实际中文提示，再移除障碍从水面外瞄准 6 格深池底，检查水层、相机、落点和扣魔，采集 6 个阶段含石盖对照。待补像素断言。
- 30/90｜实际中文 18/18（d12b3ccf…）及原英文 18/18（eef5bb37…）显示、改键、裁切通过。中文仅在隔离的面板入口调用同一描述检查与两张截图，没重复英文。水池首次 796 帧、失败提示/落点/扣魔正确，原紫色阈值误报，已改为与空池逐像素比较并核对上缘。原 6 张图通过新断言，待隔离撤修。
- 32/90｜功能与检查已提交 d1e7d58。开始在 runs/proof 单独替换 b0fe557 的 ClientConfinement，测试脚本与 d1e7d58 对齐，过程写入 runs/capture/underwater。
- 40/90｜成品 3d4df613… 已构建（build -x test），源码与成品契约退出 0。隔离副本仅撤回客户端到 b0fe557，快速契约退出 1，真实客户端 794 帧，池底落点与扣魔通过，底阵、升壁、封顶、成阵分别 0、33、43、0 像素，实机检查命中四项原错，退出 1。已还原 e73551b6…，契约转绿，待恢复实机和文案检查。
- 44/90｜隔离恢复后同一检查通过，仍 794 帧，底阵/升壁/封顶/成阵/石板为 2651/4935/6747/6731/0 像素。两次均收到「请瞄准 24 格内有足够空间的地方或结界」。单独回退介绍或提示，各只命中相应双语断言，退出 1，还原均退出 0。检查哈希固定。详见[撤修](runs/capture/underwater/proof.log)与[对照图](runs/capture/underwater/comparison.png)。
- 44/90｜[成品核对](runs/capture/underwater/audit.log) 420 项无增减，18 份文本仅换行，只有 ClientConfinement.class 及两语言各两个键实质改变。三套客户端各 418 项与成品一致，K 和书页的 36 组实测文字与打包翻译一致。主树 179/179 单测和 187/187 独立服为已有结果，未重跑。
- 51/90｜Fabulous 采用独立透明合成路径，在隔离驱动中开启 graphicsMode=2 并断言 useShaderTransparency 为真，797 帧，起阵、升壁、封顶、成阵、石盖为 2672/5200/6823/7045/0。详见[独立透明合成](runs/capture/underwater/pool-fabulous.log)。功能提交 d1e7d58 对 main@b0fe557 预检无冲突，下一步最终文档与同期重叠文件预检。
- 52/90｜[预检](runs/capture/underwater/preflight.log) 本次对 main 不合并。另对同期 alt-hud、practice-count 的重叠文件做只读三方预览，初次仅与练习计数的 NOTES 和 HANDOFF 存在文档冲突，已将本次独立记录移至主线原标题下。两份工作树快照的重叠文件再预览均无冲突。

---

**以下为原主线历史记录**

## 当前｜咏唱练习计数修复 · 2026-12-29

- **已完成，未合并**｜`fix/chant-practice-count` 基于本地 `main@b0fe557`，功能和回归检查 `a54bfae`。成功完整只加完整，成功截短只加截短，成功无咏唱只加无咏唱。窗口外提前松 R 没有练习收益。
- **已验证**｜[实机对照](runs/capture/practice-count/practice-comparison.png) · [撤修及恢复](runs/capture/practice-count/proof.log) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [交接](HANDOFF.md) · [最终预检](runs/capture/practice-count/preflight.log)。
- **下一步**｜保留工作树和分支，等用户指示。未重新计算旧档，未进入个人世界，未测公网延迟，未重跑无关套件。

### 本支进度和验证

- 04/90｜从干净的本地 main@b0fe557 新建 D:/Develop/mtr-practice-count，分支 fix/chant-practice-count。禁止合并。定位到 ChantMastery.recordCast 会在短档首次练习后改用 training() 入账。已记规则，下一步查实际施法、旧断言与显示路径。
- 08/90｜已实现。普通施法以 chant.mode()、土枪落地以保存的 mode 进入同一记账点。仅调整 ChantMastery.recordCast，保留已解锁检查和溢出保护。K 面板本就逐档读数，未动界面。旧单测和连续施法 GameTest 均曾依赖代练，下步改正样本并加防回退检查。
- 12/90｜已加两项 364 次边界回归，修正旧单测的代练样本。Wrapper 离线 test --tests "*ChantMasteryTest" --tests "*ChantPlanTest" --tests "*SpellProgressTest" build 通过，7 + 4 + 6 = 17 项，零跳过。待更新独立服连续训练样本、隔离撤修和成品对账。
- 14/90｜服务端新增两例，分别从截短 1、无咏唱 1 出发，核对错过窗口松开与持续按住的余额及三项计数。连续训练改为每次在正确窗口松 R，遵守水弹 4 / 10 tick 冷却，保留浓雾跨法术和最后自动施放。
- 17/90｜已验证独立 runGameTestServer 定向 29/29（含从零开始的水弹与浓雾连续练习、土枪落地和存档同步），首次启动缺 server.properties 后自动生成，服务端正常退出。源码与正式 JAR 契约退出 0，控制台转存的部分中文乱码。待在隔离副本仅回退加法并还原。
- 25/90｜功能提交 a54bfae。隔离 runs/proof 只把 ChantMastery.java 换回 b0fe557。JUnit 和服务端各退出 1，两例 364 错升 365、两例 1 错升 2。恢复 da2ddddd… 后同命令各退出 0、2/2，386 项输入逐字节一致。见 [撤修记录](runs/capture/practice-count/proof.log)。预检功能提交对 main 无冲突。下一步核对客户端实际同步、K 面板和成品。
- 32/90｜[成品对账](runs/capture/practice-count/audit.log) 正式、测试服、隔离恢复与开发客户端的 419 个产品文件一致。相对主线仅 ChantMastery.class 有实质差异，18 份文本仅换行。首轮客户端未取得初始进度，按键前已报错，无有效样本。临时驱动改在世界画面就绪后由服务端一次设置练习起点并等待回包。
- 38/90｜[实机通过](runs/capture/practice-count/client-keys.log)。独立平坦世界仅初始化一次进度，按 R 七次，K 面板起点与七次结算共 8 张图，三档 [24 个显示值](runs/capture/practice-count/screens.log) 与服务器和同步数据逐个一致。错过两次均不计不扣魔，五次成功各扣 1。确认这次客户端使用的 419 个产品文件与正式包一致。
- 47/90｜对 main 的功能预检干净。另查从同一基线开工的 Alt 模式和水下结界工作树含未提交改动，三份代码与测试均无共同路径。首轮文档同在文件开头追加有冲突，移至既有标题之下「当前」小节。未动其他工作树。
- 50/90｜[调整后预检](runs/capture/practice-count/siblings-docs.log) 对同期两树含未提交内容逐一比对，代码、测试与文档均无冲突。最终只读核对见 [预检日志](runs/capture/practice-count/preflight.log)。本次无待修项，保留独立工作树，不合并、不推送。

## 基线｜独立分支魔力槽重绘

- **已完成，未合并**｜`D:/Develop/mtr-mana-hud` 的 `feature/mana-hud` 基于本地 `main@ea8a9ae`。功能提交 `d4dbbf9`。只调整客户端魔力槽。用户要求先报告，禁止合并。见 [本支交接](HANDOFF.md)。
- **已验证**｜[新旧实机对照](runs/capture/mana-hud/comparison.png) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [新单测 3/3](runs/capture/mana-hud/build.log) · [客户端 11/11](runs/capture/mana-hud/restored-hud.log) · [撤修与恢复](runs/capture/mana-hud/resume.log) · [最终冲突预检](runs/capture/mana-hud/preflight.log)。
- **待办**｜本次无剩余开发项。保留分支和隔离副本。不重跑输入未变的主线用例，未测第三方字体、光影及多人服，未进入个人存档。

### 本支进度与验收

- 04/90｜从干净的本地 main@ea8a9ae 创建 D:/Develop/mtr-mana-hud 和 feature/mana-hud，禁止合并。已定位 ManaHud 原十字、单色 5 像素槽、窄屏丢图及分行处理。下步核对现有画风、避让与绘制入口，补实机检查。
- 09/90｜已记[规格](docs/specs/2026-12-29-mana-hud.md)与[计划](docs/plans/2026-12-29-mana-hud.md)。按已有星盘、冷却栏和咏唱进度条选色。320 宽且左主手、副手持物时仅余 35 像素，另画窄版并给四位数留两行。
- 13/90｜原创 [mana.png](src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic/mana.png) 已绘制。96×96 图集含三种尺寸、两枚独立星盘、蓝晶切面与刻度，未接入。下一步按整像素裁切，不拉伸图标和端头。
- 15/90｜已接入 ManaHud 与 ManaGauge。按上限择版、原像素裁槽、末端高光、四等分刻度和土砦文字避让已实现。保留原同步与隐藏条件。待检查显示和边界。
- 19/90｜Wrapper 离线编译成功，原版渲染源码确认右侧副手占 29、攻击指示器占 24。新增 ManaGaugeTest 的避让与余量边界测试，源码与成品契约增加图集检查。已查 main-server.log 的 177/177，服务端未动。下一步实机取证和隔离撤修。
- 21/90｜已验证 Wrapper 离线 build test --tests "*ManaGaugeTest"，3/3，无跳过。JAR 已生成。新旧客户端及正式包契约待验。
- 25/90｜源码 + 正式包契约通过。dev/mana 一次性世界驱动首次编译缺 Registries 导入，已补，尚无样本。仅调整契约为复用 PKG 常量。
- 31/90｜第一次实机已采 11 张。真实火球弹 100→97，九个可见画面星盘与槽条正确，F1 和旁观无槽。数字检查误报 0 像素，实测字色 fcf3d1 / b5d9f8 与声明色相差 2–3 级。检查改为逐通道容差 4，并逐字对照原版字体掩码，未调整游戏颜色。
- 36/90｜[隔离撤修](runs/capture/mana-hud/proof.log) 复制 548 项，只恢复旧向下取整公式，保留断言，单项退出 1，命中 positive mana rendered empty at 1/100。临时脚本原以为首例是 1/9999，复用实际 XML，从已恢复点继续。01229873… 原字节恢复后该项通过。
- 40/90｜[旧 HUD](runs/capture/mana-hud/resume.log) 仅换回 ea8a9ae 的 ManaHud，源码契约退出 1 唯一报未接入星盘，客户端退出 1，九个可见场景均报 missing crystal star or gold bezel，F1 与旁观仍隐藏。三套检查哈希未变。
- 43/90｜[恢复实机](runs/capture/mana-hud/restored-hud.log) 还原 81fd79bb… 后源码 + JAR 契约与客户端均退出 0，11/11。满槽 59 列、火球弹后 97/100 亮 57 列、65/100 亮 38 列、零余额不亮、1/9999 与 9998/9999 各留 1 列的亮暗差。320 宽四位数、攻击、左主手配盾及土砦文字正常。所有可见场景均核过字形和明暗。
- 44/90｜[成品核对](runs/capture/mana-hud/audit.log) 407 份产品类和资源与实机输出相同。比 main 多处文本字节差异逐项确认 18 份仅 CRLF/LF，实质仅三份客户端 class 与一张图集。主线服务端 177/177 证据沿用，未重新跑。下步整理截图、交接并预检，不合并。
- 49/90｜新增 [README 生存实机图](docs/player-media/mana-hud.png) 和[对照图](runs/capture/mana-hud/comparison.png)。[漏包撤修](runs/capture/mana-hud/packed.log) 仅从临时 JAR 去除 mana.png，原契约退出 1 只报该文件，恢复正式包原字节退出 0。功能 d4dbbf9 对 main@ea8a9ae 预检无冲突，未合并。
- 52/90｜与五个同时从 ea8a9ae 开工的工作树比对，产品、驱动和测试没有冲突。三支同在两账文件头追加记录，改将本支记录放在「当前」和独立小节。下方整合记录仅是基线，不代表本支合并授权。
- 55/90｜交接提交 e8e28a8 对 main 的只读预检退出 0，调整后与同期六个工作树的快照逐一比较，代码与文档均无文本冲突，包含新增的土落弹优化树。交接、当前记录和 README 的 50 处本地链接均有效。本支不合并、不推送。

## 基线｜七支整合到 main

- **范围**｜独立工作树 `D:/Develop/mtr-exodus-flame-optimization`，分支 `feature/exodus-flame-optimization` 基于本地 `main@ea8a9ae`。用户要求只预检并报告，未合并、未推送。
- **已实现**｜`e376dff` 从 `exodus_meltable` 移除 15 项天然石材标签和石质方块，保留 42 项。沿途可熔土木，碰石停下。威力 5 的落点爆炸仍可能炸坏石墙。中英提示、玩法说明与规格已同步。首轮交接为 `c74bdb6`。
- **接续发现**｜`e376dff` 默认挡石，但扩大白名单后仍能熔穿圆石。旧实机脚本用石墙消失判通过，原保护样例也因石头本身不再可熔而失去对熔穿否决的证明。
- **已修复**｜`9b8a9cc` 使用原版及 NeoForge 石材分类保护圆石、砂岩、陶瓦等，保留方解石和滴水石特例。快速契约拦截石材标签、直接方块和缺失的保护条件。GameTest 核对 20 种石材的第一接触、方块和后方泥土，另确认同一路径可熔两格泥土且破坏否决仍生效。
- **已证明**｜隔离检查文件 `42336b87…` 保持不变。换回 `ea8a9ae` 的运行类和白名单，普通石头穿透，退出 1。用扩展白名单 `2a1caef8…` 和 `e376dff` 运行类，圆石穿透，退出 1。改回修复后的运行类，扩展与正式白名单分别退出 0、2/2。隔离服首次生成 server.properties 前有缺文件提示，失败依据均为服务端石材断言。
- **已证明**｜固定 `contracts.py` 为 `1a55de0d…`，单独撤去圆石判断或用对象形式把圆石写回白名单，分别只命中对应检查，均退出 1。每次原字节恢复后退出 0。见 [对账记录](runs/capture/exodus-flame-optimization/final-audit.log)。
- **已验证**｜Wrapper 构建通过，38 组 169 项单测全部通过。独立服按狱炎与组合两个测试类运行 13/13，含 36 点单次火伤、威力 5 爆炸、火海、土木、保护与穿界。源码及 JAR 契约通过。270 个类、134 份资源与成品一致。最初 10 项定向服遗漏测试风术注册，最终定向服已带上注册类，无 ERROR 或 FATAL。
- **实机通过**｜临时平坦世界按键施法，熔穿第 14 格土墙，在第 30 格石墙前爆炸，中心 Z 偏移 27.5。673 帧，取消、第一人称、飞行、侧视、火海 5 组像素检查通过。实机、隔离恢复和正式定向服的熔穿类、白名单均与正式包完全一致。
- **未验**｜未重跑无关全服套件，未进入个人存档。扩展白名单为定向样本，未逐一兼容第三方模组自行定义的石材分类。
- **已预检**｜`main@ea8a9ae` 是 `9b8a9cc` 的祖先，`git merge-tree --write-tree` 返回 0，预览树与功能提交相同，无冲突。后续仅补交接。保留分支等用户指示，不合并。

## 基线记录 · 七分支整合

- 已完成｜七个指定提交已进入本地 main，合入点 0eaaaac。[正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [七支对账](HANDOFF.md) · [主树验收](runs/capture/merge-seven-20261229/main-audit.log)。未推送，保留来源分支和隔离树。本次无剩余合并任务。
- 已验证｜主树 169/169 单测、177/177 GameTest、构建、三套启动配置、源码与成品契约、正式包独立专服。沿用同产品的五尺寸面板、540 组双语介绍、咏文和施法实机。新增的土书窄屏学习已单独实测。未进入个人存档，未测公网多人、第三方光影或领地模组。

### 合并、修复与回归经过

- 预检｜本地与远端 main 均为 dffa5e8，七个指定 tip 与本地分支一致，八树干净，无同名远端分支。逐支对 main 均可快进，21 对交叉预检均有冲突，其中 10 对涉及产品、驱动或检查。共 246 项来源改动、152 条路径、23 个共享文件。见 runs/capture/merge-seven-20261229/preflight.log。
- 隔离合并｜flame-explosions@07e60cc，1 个冲突路径，其中产品 0 个。保留两术威力 2/5 的方块爆炸与伤害顺序。见 merge-0.log。
- 隔离合并｜flame-slice@80d9cf0，3 个冲突路径，其中产品 0 个。保留近战宽刃、火书、动画与许可，叠加双爆炸说明。见 merge-1.log。
- 隔离合并｜fireball@dd165d5，14 个冲突路径，其中产品 4 个。合入入门火球与七段咒文，保留火断和已有两术爆炸。见 merge-2.log。
- 隔离合并｜earth-pillar@2865397，13 个冲突路径，其中产品 4 个。合入巨岩、土书查看与授权学习限制。见 merge-3.log。
- 隔离合并｜earth-hedgehog@b842f3d，14 个冲突路径，其中产品 4 个。合入土针鼠单术直学、碰撞共用与地刺，保留土落弹授术。见 merge-4.log。
- 隔离合并｜confinement-barrier@34fc3b7，14 个冲突路径，其中产品 4 个。合入王级直接学习、存档、禁魔和解界，保留土针鼠单术例外。见 merge-5.log。
- 隔离合并｜chant-world-text@9164adc，2 个冲突路径，其中产品 0 个。合入世界坐标双语逐字显字与中断退场，保留新术动作。见 merge-6.log。
- 候选 81579d3｜源码契约、PanelLayoutTest、GameTest 编译和 Wrapper test build 通过。实机五尺寸双语面板、15 门咏文实载与十格换术、540 组介绍、初级火系三页逐项点击通过。面板探针使用全目录，保留各支分场入口。
- 已验证｜81579d3 首次独立服 169/169，JUnit 38 组 169 项。五尺寸与介绍探针均退出 0。世界咒文实机 586 帧、109 组短档与完整档句子，含移动、回看、中断、重开、遮挡与模拟旁观。首次独立服生成配置前有缺少 server.properties 提示。
- 复现｜土落弹边界首次 11/11 为误绿，48 + float 眼高的舍入让坐标偏近。改用 48.0 并断言实际眼距为 48，未修复代码退出 1，两项分别报 missed creature / surface touching the 48-block endpoint，48.001 格均按预期拒绝。见 pillar-{before,exact}.log。
- 已修复｜沿用封锁结界的 1e-7 格误差补偿，射线包含末端，最近遮挡与结算规则不变。另发现土针鼠驱动固定翻两页，合并后会到土砦。
- 已修复｜土针鼠实机驱动按客户端同步的土系目录定位土针鼠。学习回包必须为 LEARNED 且选中土针鼠，学错页直接报具体结果，不再靠等到超时判断。窄屏补正见下。
- 已证明｜c7dda38 隔离副本保留 EarthPillarGameTests 2286fd10…，仅将 EarthPillarEntity 换回 81579d3。11/11 → 两项端点断言失败，退出 1 → 还原 9027baf8… 后相同命令 11/11。见 pillar-proof.log。
- 已证明｜89c7053 实机读土书第 4/4 章，施法后魔力 65，命中与旁观通过。隔离仅还原旧翻页段，保留回包断言，退出 1 精确报土针鼠 UNAVAILABLE、未选中。恢复 8d7fd72e… 后 947 帧、45 帧飞行、28 帧破土、最多 100 根刺。见 book-proof.log。
- 已加检查｜同一读者跨三本书的零门槛和不可学项、满栏保留和替换五术后的 V 轮换及同步。
- 组合实测｜跨书学习和满栏同步 2/2，见 reader.log。土落弹 1178 帧，命中、取消、遮挡与低角度像素通过。土针鼠、火球弹三档与取消、火断斜斩与遮挡均有实际客户帧。结界两次启动 1018、468 帧，挡住出入、内部解除后可走出，11 张截图像素核对通过。双爆炸实机记录两声，石英墙损失 9、103 块，见 comparison.log。
- 复现漏检｜89c7053 在隔离副本逐一撤掉土针鼠或结界效果、火球弹误接火断、误开土书整阶、撤单术直学、固定书页，原契约 6 次全报成功。新增组合施法、门槛和驱动检查，见 fast-old.log。
- 已证明｜d940c05 固定契约 d12d4568…，相同六个单点回退各退出 1，逐次恢复原字节各退出 0，详见 fast-new.log。组合候选 169/169 单测、173/173 独立服、JAR 契约，9 组驱动产品输出和 540 项实机介绍核对通过。见 candidate-audit.log。
- 复核｜土针鼠重追踪与双场并存、咒文 800×600 首字位置、结界书和面板截图通过。实际合并 61 次冲突涉及 18 个不同文件，其中产品 7 个。最新技能已补入目录扩展、回包、射程浮点误差和特殊碰撞路径。
- 已裁决｜保留各术现状，允许狱炎火弹穿过封锁结界，不对范围伤害或地形效果增加统一隔绝。已更新 RULES。
- 新增组合测试｜同一封锁结界前依次发射大火球与狱炎火弹，记录各自爆炸威力、位置、界内单次伤害、禁魔状态与解界后再施法。README 补充穿界差异与咏文移动表现。
- 已验证｜combined.log，3/3。大火球近壁引爆，狱炎火弹穿界击中一次并停在远壁外黑曜石前，威力 2 与 5。两次后原阵和禁魔均保留，解界后恢复。无运行逻辑改动。
- 接续核对｜bf9c552 的 combined-proof.log 已完成两次单项回退。只在 ExodusTerrain 加入界壁碰撞，退出 1 命中应穿过两壁停在黑曜石前。只撤 SpellCatalog 单术直学，退出 1 命中土针鼠预期 LEARNED 实得 UNAVAILABLE。两次原字节恢复均退出 0、3/3，组合断言 61b0c12c… 始终不变。
- 已复核｜resume.log 对过原日志、隔离树原始 SHA-256 和候选文本换行差异。土落弹、土书、穿界、直学共四组 0/1/0，fast-final.log 六组 1/0。d940c05 到 bf9c552 的产品、单测、驱动和构建脚本不变，复用实机证据。
- 已新增｜ConfinementProjectileGameTests 从正式施法注册入口发射火球弹、火断和土针鼠，逐门核对结界近壁接触、原阵保留及解界后同路径通过。仅测弹体，不改范围效果。
- 初版失败｜0272fee 仅火球弹停在 1 格，shell-fixed.log 为 2/3。手调 Entity.tick() 不递增 tickCount。改用 ServerLevel.tickNonPassenger 并逐步断言位移，不改任何产品逻辑和命中门槛。
- 技能已更新｜保留原技能仓库既有编辑，补入接手续查证据、目录与射程、弹体时钟和不同碰撞路径的独立撤修。quick_validate.py、UI、8 处链接、既有内容及 git diff --check 通过，见 skill-final.log。
- 已证明｜f02cdb8 的 wall-proof.log。3/3 后仅恢复 shot.tick()，退出 1 报火球弹停滞，恢复后 3/3。再仅撤去 EarthCollisionMixin 里的界壁，退出 1 报火球弹 7、火断 8.75、土针鼠 10.5 格均错过近壁。恢复 be254874… 后 3/3，位移与碰撞断言未变。
- 发现并修复｜PrimerScreen 在逻辑宽度低于 390 时每章分两页，学习键仅在右页。原土针鼠验收脚本固定停在左页，调整为第 4 章翻 7 次，宽屏仍翻 3 次。新增 -PnarrowStudy 单场验证和快速契约，未改玩家书页。
- 已证明｜d3b214a 的 narrow-proof.log。逻辑宽度 360，仅恢复第 4 章翻 6 次的旧算法，快速契约和实机都退出 1，实机报缺少可用学习键。恢复 058d1373… 后翻 7 次，LEARNED、土针鼠选中及服务端学习确认通过，两个命令均退出 0。已补入技能。
- 合并前核对｜advance-check.log 核对 d3b214a 的七个合并第二父提交、来源树与主树状态，符合指定版本。远端 main 为 dffa5e8，未见七个同名远端分支。产品、面板驱动、单测和构建配置自 d940c05 未变，窄屏实机产品与候选包一致。177 项 GameTest 等待主树合跑。
- 已合入｜本地 main 从 dffa5e8 快进至 0eaaaac，保留七个合并提交。主树 Wrapper test build 和强制重新执行的三套 prepare*Run 成功，源码与正式包契约通过。
- 主树已验证｜0eaaaac 的 38 组 169 项 JUnit 均通过，含 PanelLayoutTest 4 项，零失败、错误、跳过。JDK 21.0.13 独立 GameTest 起点 (4360326,-59,-8255779)，177/177，正常保存退出。见 main-build.log、main-contracts.log、main-server.log。
- 正式包已验｜main-audit.log 核对 152 个来源路径、两份新增整合检查和三组共九份启动文件。正式 JAR 中 270 个产品类、134 份资源与主树输出一致，含 15 门法术及其咏文。与实机候选包仅 21 份文本换行不同。SHA-256 5772d1acc3cd33f63bf4e85ff338ea1cfbb4c032d58764a33d259ec4d6085336。
- 专服已验｜release-server.log 使用回环地址和独立平坦世界，排除项目输出与开发模组，mods 里仅正式包同哈希副本。模组 0.1.0、空测试命名空间、三组 /mushoku 指令、加载和保存退出均确认，主树两次服务端运行均无 ERROR/FATAL。
- 构建提示｜当前 Wrapper 9.2.1 和 JDK 21 已通过，仍有 API 弃用及 Gradle 10 兼容提示，未做工具链升级。

## 独立分支记录（以下为各来源树交付时状态，非组合验收）

### 独立分支验收｜两门火弹的爆炸｜2026-12-29

- **已完成，未合并**｜`feature/flame-explosions` 基于本地 `main@dffa5e8`。功能 `9af51fd`，快速检查位置 `e31727b`。[交接](HANDOFF.md) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [实机对照](runs/capture/flame-explosions/comparison.png)。
- **已验证**｜大火球命中威力 2，狱炎火弹遇阻或飞满射程威力 5。各一次原版方块爆炸，无二次伤害、击退或随机点火。定向单测 8/8、独立服 15 个场景分批通过、客户端 72 组介绍、同墙破坏对照、构建和成品契约通过。
- **下一步**｜无剩余任务。保留独立工作树和分支等待用户安排，不合入 main。未重跑无关全量测试，未测公网或第三方保护，未进个人存档。

### 本轮进度和验证经过

- 04/90｜已从干净的本地 main@dffa5e8 建立 D:/Develop/mtr-flame-explosions 和 feature/flame-explosions。已记下本轮改判，不合并。下一步核对两个终点和旧禁爆检查。
- 06/90｜用户选定原版破坏方块、威力 2 / 5，不叠加伤害。定位大火球命中和狱炎火弹停止入口，旧源码契约和两套 GameTest 含禁爆条件。下一步核对原版回调和保护。
- 09/90｜已写 [规格](docs/specs/2026-12-29-flame-explosions.md) 和 [计划](docs/plans/2026-12-29-flame-explosions.md)。原版禁伤与击退相互独立，需显式将击退设为零。按火伤、爆炸、铺火顺序接入。
- 10/90｜已实现服务端原版方块爆炸。大火球在火伤后以接触点引爆，狱炎在停止时以弹心引爆，随后取地面。单次保护检查、禁额外伤害与击退、关闭爆炸自带随机点火。待替换旧断言并验收。
- 11/90｜已同步 README 和两术中英介绍，未改 UI 布局。源码契约改查两处引爆、威力 2 / 5 和原版破坏模式，成品契约要求包含共用爆炸类。下一步服务端行为检查。
- 13/90｜大火球 GameTest 已加入真实 Detonate 事件、碎玻璃、禁铺火仍炸土、抗爆地面、免疫者无推力、入水与射空不爆断言。
- 15/90｜狱炎 GameTest 已追踪飞行、遇阻、熔穿范围外玻璃、射满 80 格与免疫目标。首次真实客户端双语探针因狱炎介绍逗号落在新行报错，缩短两术介绍，不动布局和断言。待复验。
- 18/90｜已补容器挡爆与受保护侧面玻璃检查。定向测试服通过临时 Gradle 入口选两套火弹测试并保留测试术注册。
- 24/90｜隔离 runs/proof 保留所有检查，仅撤 ExFlameImpact 与 ExodusFlameEntity 的 detonate 各一行。contracts-red.log 退出 1，分别报两术缺少唯一引爆调用，无其他缺口。服务端撤修验证进行中。
- 29/90｜独立测试服撤修失败 6/15，退出 1。大火球、狱炎遇阻与射满均实报 expected one explosion, got 0，碎玻璃、炸土和保护回调同步失败。已恢复，289 项 src 与 tests 哈希全同。见 [proof-red.log](runs/capture/flame-explosions/proof-red.log)。第二次狱炎中文介绍仍有单独句号，继续缩短。
- 33/90｜恢复后独立服 14/15，原错六项均转绿。铺火场景的石地基被炸穿，原预期 y=-58、实际 y=-60。仅改该测试，换抗爆底并放一个飞行扫不到的泥土台阶，断言爆后地面、原有火圈边界与否决。
- 已验证｜缩短介绍后 [真实客户端](runs/capture/flame-explosions/panel-final.log) 双语、两术、三尺寸、三档、两处介绍 72/72，另过 HUD 检查。样本在 runs/panelCheck/398082fe-5181-4e8e-8de6-815c83c14c80/descriptions.tsv。
- 38/90｜隔离只把狱炎 BASE 取样移到爆炸前。单场退出 1，报 Exodus fire base did not follow the crater，实测 -56 而应为 -58。已恢复 e05263fd…，单场检查为 9a84a37d…。已启动同墙对照与正式包构建。
- 40/90｜[单场恢复](runs/capture/flame-explosions/ground-proof.log) 后通过 1/1，源码与工作树一致。独立服分批共通过 15 个不同场景，未重跑此前转绿的 14 项。
- 42/90｜Wrapper build、compileGameTestJava、定向单测和源码及 JAR 契约通过。正式包 SHA-256 9a7a8ee5c46409d503b0b903f1fd3e470bb1ae3e657bdea1d8c65fb2c7087bf9。
- 已实测｜[同墙对照](runs/compare/f0f47e33-f4d5-440e-ade8-6626881f17e9/report.txt) 真实客户端旁观两个模拟施法者。两侧各 130 块石英砖，服务端威力 2 / 5，客户端两次原版爆炸声事件，左、右炸掉 9 / 108 块，后续两次采样地火 70 / 250 格。数字是本次场景样本，非固定范围。
- 48/90｜单测 3 + 4 + 1 共 8 项，无错误、失败或跳过。[成品审计](runs/capture/flame-explosions/audit.log) 正式包 222 个产品类、102 份资源与三套最终探针输出逐字节一致，产品改动 7 个路径，配置、注册与 UI 代码未动。
- 50/90｜功能与检查提交 9af51fd，针对 main@dffa5e8 的预检退出 0，结果树 b189b3f5… 与提交一致。后续只更新交接文件和只读预检。
- 54/90｜[额外撤修](runs/capture/flame-explosions/powers.log) 单独改错每个威力、临时包去掉共用爆炸类，分别只命中对应断言，原样恢复均通过。
- 冲突排查｜主树无冲突。同期六个工作树初检，火断在契约脚本有两处相同插入点，本分支只移动检查位置。火球弹和火断的 README 仍写旧禁爆，需留意将来合并。
- 57/90｜契约位置调整 e31727b 只移动两处检查。临时比对脚本起初未计 JAR 检查的 with 嵌套，修正比对范围后 AST 断言一致。仅撤狱炎调用并临时漏打共用类，报两条对应缺口；恢复正式包与源码后退出 0。见 [relocation.log](runs/capture/flame-explosions/relocation.log)。
- 交接｜检查位置调整后逐一比对六个同期工作树快照，产品与测试脚本无文本冲突，文档有重叠。相对本地 main 的结果见 [最终预检](runs/capture/flame-explosions/preflight.log)。

### 独立分支验收｜火断 Flame Slice｜2026-12-29

- **已交付**｜独立树 D:/Develop/mtr-flame-slice，feature/flame-slice，基于本地 main@dffa5e8，功能提交 01ec9e4。已完成，未合并、未推送。接续入口见 [HANDOFF.md](HANDOFF.md)。
- **试玩**｜[正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [18.8 秒实机](runs/capture/flame-slice/flame-slice.mp4) · [预览](runs/capture/flame-slice/preview.jpg) · [火书](runs/capture/flame-slice/PrimerScreen.png) · [K 面板](runs/capture/flame-slice/MagicPanel.png)。
- **最终验收**｜定向单测 10 项、独立服 6 个不同场景、36 组说明、实机 1374 帧与 448 个连续 tick、正式包契约和字节比对。旧场次数字仅作排错记录，正式包以 2f2c167e… 为准。证据在 [本机目录](runs/capture/flame-slice/)。
- **剩余事项**｜本次无待办。对 main 无冲突，平行分支互并有冲突，见 [含交接的预检](runs/capture/flame-slice/preflight.log)。未重跑无关套件、未做公网双客户端、第三方光影或个人存档测试。

### 实现和取证经过

- 03/90｜已从本地 main@dffa5e8 建立 D:/Develop/mtr-flame-slice 和 feature/flame-slice。主树干净。下一步对照两段动画、设定与 orbital-laser，开发后仅预检不合并。
- 11/90｜已记用户决定和同名规格、计划、注册表。设定原文第 220 行，三档 100/0、40/4、5/10。两段参考已按帧取样。orbital-laser 远端 HEAD 与本地参考均为 bd5351c9。下一步接数据和学习入口。
- 12/90｜已登记火断 ID 与实体、效果和火初级数据，火书直接可学。接入 K 和书共用介绍、实体译名、三段双语原文、README。下一步绘图、刃面计算和实机。
- 13/90｜火断专属 96×96 像素图完成，深色描边、金白斜刃与碎火，供书、面板和快捷栏共用。
- 15/90｜纯 Java 实现斜挥动作、弧形刃线、首 tick 扇开与连续扫掠。每段按时间和刃上位置联立裁剪，返回最早碰撞和命中位置。待服务端、渲染与测试。
- 17/90｜已实现独立火刃实体，按出手瞄准飞行、障碍截断和每目标去重，附带刃面火星位置。客户端已接专属斜挥和火色咏文。未验。
- 19/90｜已将参考仓库 MIT 的火温、热斑和流星衰减用于 flame_slice 着色器。斜弧网格与碰撞取同一刃线，尖端收窄，三面展开，保留深度测试。待接掌部和在途跟踪。
- 20/90｜已接真实手掌、侧视、飞行插值、命中碎火和退场，按当前实体追踪，不跨场景保存。火星走共享预算。下一步定向单测与 GameTest。
- 21/90｜首轮编译报 SliceMesh UV 负常量 double 转 float，已补 f。编译失败不计作回归证据。
- 21/90｜源码契约和正式包检查已扩展到火断的数据、原咒文、实体、翻译、插图、服务端与客户端入口及着色器。
- 23/90｜源码契约通过。已加 6 项火断单测，包括首段隔墙、刃尖、薄片、斜向和垂直扫掠、三档斜挥。更新正式术 GameTest 的完整时长名单。
- 24/90｜Wrapper 编译已修正。火断单测 6 项和 PanelLayoutTest 4 项通过。dev/panel 新增 -PflameSliceOnly，专验同级翻页、十格替换、咏文、冷却和 36 组实机介绍并截图。
- 26/90｜主菜单实机通过。中英 × 三档 × 三宽度 × 书与 K 共 36 组说明、同级双向翻页和加入移出、11 门换入十格快捷栏图标、火断冷却、客户端咏文及实体译名均通过。截图与 descriptions.tsv 已归档到 runs/capture/flame-slice。
- 28/90｜复核取样发现旧断言漏过 320 宽中文 K 面板三档句号独占一行，原记录 initial-descriptions.tsv。已缩短中文句子，把现有孤行检查扩展到火断。正在隔离副本按原场景撤修验证。
- 30/90｜补六场 GameTest，覆盖火书首学/第二门、快捷栏、魔力、练习窗口、重复施法、上下刃尖与外侧、玻璃薄片和升起土枪、垂直射程和退场。待执行。
- 31/90｜隔离副本只把 zh_cn.json 撤回 86df9b97…，真实客户端退出 1，精准报 320 宽火断 K 面板独行句号。恢复至 7ab35b7d… 后同命令退出 0，36 组及页面截图、同级导航、HUD 均通过。断言两次均 7a28696d…，见 panel-proof.log。
- 36/90｜game.log 独立服 5/6，其余均通过，仅垂直射程失败。gametest_fortress 高度 13，眼位 5.62、终点高 15.62。改用 94 高模板，加射道净空检查并保留十格和受击断言。未改游戏代码。
- 38/90｜dev/flame-slice 已编排一次性生存世界，实按键、中断、完整/截短/无咏唱、同一路径两只目标和侧视、遮挡分场取样。待像素检查与执行。
- 40/90｜vertical-proof.log 隔离副本只换回 13 高模板，断言哈希 e1910dca… 未变，退出 1 并报相对 (7,14,2) 为 minecraft:barrier。恢复 fa60ab98… 后同场通过 1/1。与首轮合计 6 个不同场景通过，未重复前五项。
- 45/90｜一次性世界实机首轮通过 1364 帧，完整、截短、无咏唱耗魔 100→92→84→76，取消仍 100，两目标各余 10。10 张截图像素通过，独立遮挡、取消样本均 0 白热和 0 橙色。另发现录制参数误用 exodus.record，选配视频未保存，需修正并防止假通过。
- 47/90｜修正 dev/flame-slice 录制参数，契约检查 Gradle 与 Java 共用开关，开启录制时另查实际输出帧数。追加第三人称横移施法场景，下一步取证。
- 50/90｜Wrapper build -x test compileGameTestJava 及正式 JAR 契约通过。包 SHA-256 5c03f801e5f9037edd4f79008e2f266e62cb0484017bf20309d91620e1c41116，230 个产品类与 108 份资源逐字节对齐正式输出、临时世界实机、隔离面板和垂直服。沿用定向 10 项单测，不重跑未变项。
- 50/90｜仅在隔离副本改回 exodus.record，固定契约 d2fb7412… 准确报火断录制未接通。驱动由 18f7e3f8… 恢复为 d63dcb56… 后同检查无报错，见 record-proof.log。
- 53/90｜补录通过，1369 渲染帧，按 tick 连续保存 448 帧，第三人称横移 5.39 格。正面白热刃沿斜向 604 像素，白热 6210、橙色 11482 像素。隔墙与取消无热色，退场白热为零、少量余烬。录制位置、全部像素门槛见 record.log。
- 54/90｜连续取样发现实机旧版第 220、221 tick 结束咏唱后白热像素 0、4，222 tick 才有在途刃线。静态截图全部通过仍漏检。计划只在已确认成功的两刻内延续掌边斩弧，保留立即中断并增跨帧指标。
- 55/90｜以真实火刃诞生为成功依据，首次渲染立即采样，初始大小延续掌边最后一帧，随后过渡至服务端轨迹。新增 CheckSlice 从实际首发时刻连查两刻亮刃。待隔离撤修和恢复。
- 56/90｜初版视频直接回放，新断言在第 221 tick 失败。改用与静态判定相同白热/橙色阈值以排除皮肤。隔离副本只换 ClientFlameSlice，按采样流识别实际首发，正在实机验证。
- 61/90｜单撤 ClientFlameSlice 为 9fbbbfe8…，客户端实录 447 帧、退出 1，原 Gradle 驱动只转发 stdout。对同次图片用相同 CheckSlice 8f5764f8… 明确报第 221 tick 仅 409 像素，见 handoff-red-pixels.log。已转发错误流，生产文件恢复为 6583e24a…，不改断言。
- 63/90｜恢复衔接后重建通过，正式包 2f2c167e25e261acf6ebc9949a748fab2e3b8f3805b8d3a7107ac94930997b18。release-contracts.log 和 release-audit.log 通过，较 5c03f801… 仅 ClientFlameSlice.class 变化。230 类与 108 资源均与恢复场次逐字节一致。
- 65/90｜最终实机 handoff-restore.log 通过，检查不变。第 220/221 tick 分别有 4287/4116 个亮刃像素，出手不再中断。1374 帧，逐 tick 取到全部 448 张，三档、移动、穿过两名目标、正侧视、撞墙、取消和遮挡通过。
- 66/90｜README 火系说明与实机图已补齐，录屏来自最终版客户端，H.264、960×540、20 帧/秒、18.8 秒，ffprobe 解码计数 376 帧。下一步交付范围审计、只读冲突预检和四栏交接。
- 68/90｜产品与回归提交 01ec9e4。对本地 main@dffa5e8 的 merge-tree 退出 0，预检结果等于产品树 69f6cdec…。只读检查另六条同基线分支，详见 product-preflight.log。未合并、未推送。

### 独立分支验收｜火球弹 Fireball｜2026-12-29

- **交付完成**｜分支 `feature/fireball`，功能 `7f746b1`。已预检，无本轮待办，未合入 main。[交接](HANDOFF.md) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [视频](runs/capture/fireball/fireball.mp4) · [可编辑模型](dev/fireball/fire_fireball.bbmodel)。
- **验收**｜150 项单测、139 场独立服、K 与火书 36 组介绍、客户端 1137 帧、正式包契约通过。最终实机见 [visual-core.log](runs/capture/fireball/visual-core.log)，对 main 的结果见 [preflight.log](runs/capture/fireball/preflight.log)。
- **边界**｜单体直击，取 1 格/tick，与准星同向，首个障碍截止。侧飞为集成服模拟施法者。未测公网或第三方光影。过程中的失败与恢复分开列在下方。

### 火球弹开发与验收记录

- 03/90｜D:/Develop/mtr-fireball，feature/fireball 从本地 main@dffa5e8 建立。主树干净。只预检不合并。待核参考与定规格。
- 10/90｜已对照 2 段 WebP、原文与同源 Orbital Laser@bd5351c9，用户选单体入门型。已登记 fire_fireball、写同名规格和计划。下一步注册与实现。
- 13/90｜正式法术、同名效果和实体已注册。火书初级沿用免门槛，接入双语名、五段咏文、K/书共用提示与图标入口、右臂投掷和 README。待实测。
- 14/90｜检查 ChantWords 会取末 40% 的段数。已将初版五段调整为七段，截短保留完整的第二句和术名，避免英文从 of a torch 起读。待加双语回退检查。
- 15/90｜纯逻辑已设半径、伤害、2 秒点燃和聚火曲线。沿用已有连续球扫，按前缘将终点限定在 24 格，拟用 1 格/tick。
- 16/90｜已实现从眼前连续扫到首个碰撞、水中熄灭、单次火伤和命中短闪。保留防火、队友、PVP 与盾牌规则，无铺火或改块。待编译与服测。
- 21/90｜Blockbench MCP 创建 4 骨、25 块火球模型，内芯/卷焰/侧翼 3 组反向转动，64×64 贴图。首次传输命令拼接失败，修正后已导出 geo、动画与可编辑 dev/fireball/fire_fireball.bbmodel，三视图见 runs/capture/fireball/blockbench.png。
- 22/90｜已按现有像素图规格绘制 96×96 独立图标，火球朝右上投出，K、教科书与 HUD 使用同一资源。
- 23/90｜已接 GeckoLib 模型与共用 Orbital Laser 体积火焰，视角随掌、三 tick 过渡、短尾、十 tick 绽火与预算内余烬，按实体跟踪和清理。下一步测试与实机。
- 25/90｜Wrapper --offline compileJava 已通过。日志 runs/capture/fireball/compile.log。未验运行与资源。
- 29/90｜原契约未检查新增术的截短句界。已新增从设定存档核对完整双语并要求截短保留第二句和术名的断言。补全实体名、四项介绍、模型骨骼、正式包与测试时序清单。
- 30/90｜隔离初次缺 docs/specs 和 docs/plans，已排除该次混杂错误，补齐目录后按原检查执行。
- 30/90｜源码契约通过。隔离保留检查，仅恢复初版五段，命中截短错句与段数；再保留七段且全文不变、只挪句界，唯一失败是截短错句。恢复原文件退出 0。SHA-256 与工作树一致，见 chant-proof.log。
- 32/90｜增加射程前缘、球体擦边与方角未命中、取消和五 tick 短档聚火的单测。
- 35/90｜已加七场 GameTest，覆盖火书、三档与费用、半格首碰、抗火和盾、升起土枪、水和薄玻璃、24 格上限。下一步 Wrapper 验证。
- 37/90｜Wrapper --offline build compileGameTestJava 通过，150/150 项单测无跳过（含 PanelLayoutTest 和 3 项火球弹测试）。
- 38/90｜dev/panel 适配 11 术，10 格快捷栏不扩容，单独替换一格验证火球弹图标和冷却。加入实际截短咏文首句检查、仅火球弹的书页/面板采样与截图入口。
- 40/90｜正式 JAR 初次核包和开发测试类隔离契约已通过，见 jar.log。
- 42/90｜独立 runGameTestServer 139/139 通过，含新增七场，原版盾挡和火抗不扣血不点燃，升起土枪与薄玻璃挡弹，二次施法独立。见 server.log。
- 44/90｜实机 panel.log 36 组、真实咏文、11 图和 HUD 通过，但 intro-before.tsv 的 390 宽中文书页“标。”独占一行。已压缩中文并将已有狱炎孤字检查扩至火球弹。独立服首次生成 server.properties 有文件缺失提示，随后全部通过。
- 46/90｜实机驱动 dev/fireball 已接临时平坦世界、真实 R 与移动、三档、取消、近景侧飞、木靶和落点，生成逐帧记录与取证图。
- 53/90｜实机隔离只还原旧中文，报 zh_cn 390 FULL PrimerScreen 孤字，恢复文件 SHA-256 5882c768…、检查 b6c9b33b… 未变，中文 18/18。复用未改英文 18 项，合并见 introductions.tsv。外部公钥请求超时未影响检查。
- 57/90｜JAR 重新打包和契约通过。最终中文两页截图已保存。实战初次驱动通过 1113 帧，但截短飞行样本中心无亮像素，待区分玩家遮挡和模型显示。
- 59/90｜初版侧飞同 tick 三帧球心相同，实际客户端会在收包后重置旧位置。已保留前后位置供模型和外焰共用插值。仅本术启用白热色阶，截短镜头在出手转回第一人称，避免背后头部正常遮挡。待像素与动态取证。
- 61/90｜已加独立像素与插值检查，覆盖三档、亮芯橙边、取消、准星和侧向连续运动。隔离树仅回退 4 份前端视觉文件，短场景 -PsideOnly 对照。
- 66/90｜本地 main 仍为 dffa5e8。对同基线其他工作树的当前文件只读三方检查，封锁结界、两门新土术、flame-slice 与本术有产品文本冲突风险。见 siblings.log。未改其他树。
- 68/90｜独立副本只回退 4 份本术视觉文件，短场景取得有效样本后报白热仅 2 像素、插值 0/9。已恢复，4 份生产与 2 份驱动检查指纹和分支相同。
- 70/90｜实机 v2 的插值 9/9、取消、掌心和命中通过。三档视线正对尾焰时白热像素都为 0，侧飞只有 2，保留原检查。已加仅火球弹启用的沿可见射线取热芯，深度到前景截止。待实测。
- 74/90｜最终游戏视觉通过。一次性平坦世界 1137 个有效帧，三档正飞白热像素 289、1023、152，侧飞 1062 且 6/9 位于两个 tick 之间。取消后白热与橙色均为 0，掌心不占准星，撞靶无改块。见 visual-core.log。
- 77/90｜再单撤热芯着色，隔离客户端 core-red.log 报白热 0，插值仍 6/9。恢复后同命令 core-green.log 白热 913、橙色 584、插值 6/9 均通过。四份前端及检查指纹见 visual-proof.log。
- 77/90｜最终包 fd07acc55965455621d6efa52bda632d6f373ddf1576a1fdad456a9e72cc07c5。仅客户端表现和中文更新，Wrapper build -x test、正式 JAR 契约通过，229 类、108 资源与最终游戏输出逐字节相同。服务器及单测部分无后续改动。见 audit.log、jar-core.log。
- 77/90｜实机图已加入 README，1280×720 无声预览 fireball.mp4 为 18.45 秒，按 20 fps 合成。第 25 tick 无图，用上帧补 0.05 秒。侧飞为同一集成服模拟另一施法者。未测跨公网和第三方光影。
- 81/90｜功能提交 7f746b1。git merge-tree --write-tree main HEAD 退出 0 且等于分支树。git diff --check 通过。交叉预检单列见 other-branches.log。按用户要求不合并、不推送。

### 独立分支验收｜土落弹 Earth Pillar｜2026-12-29

- **交付完成**｜`D:/Develop/mtr-earth-pillar`，`feature/earth-pillar`，功能提交 `38123dd`，基线 `main@dffa5e8`。授术试玩，未合并、未推送。下一步仅供用户试玩，无本轮开发待办。过程记录中已解决事项以本节和 [HANDOFF.md](HANDOFF.md) 为准。
- **本机交付**｜[正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [16.35 秒实机](runs/capture/pillar/earth-pillar.mp4) · [最终连帧](runs/capture/pillar/sequence.jpg) · [土书](runs/capture/pillar/PrimerScreen.png) · [K](runs/capture/pillar/MagicPanel.png) · [玻璃顶](runs/capture/pillar/roof.png)。构建和取证目录由 Git 忽略。
- **验证**｜源码和 JAR 契约、7 个定向单测、独立服 9 个土落弹场景及 1 个法术清单场景、36 组双语书页与面板、两次隔离撤修、实机生存与模拟旁观通过。成品 226 个类和 106 份资源与最终实机客户端逐字节一致。未重跑无关套件，未测双机公网及第三方光影或领地模组。
- **预检**｜`38123dd` 与 `main@dffa5e8` 的 merge-tree 退出 0，结果等于功能树。土针鼠、结界同期提交各有 5 个产品文件冲突。记录见 [功能快照](runs/capture/pillar/feature-preflight.json) 和[含交接的最终快照](runs/capture/pillar/preflight.json)，禁止据此合并。

### 本轮过程与验证

- 03/90｜基于干净 main@dffa5e8，已建 D:/Develop/mtr-earth-pillar，feature/earth-pillar。只预检不合并。取证目录 runs/capture/pillar/。
- 10/90｜用户已选均衡型、授术学习、三段补写，已登记 RULES。参考 Earth_Pillar.webp 为 512×288、157 帧、6.58 秒，取样 ref.jpg。下一步规格、接线与效果。
- 14/90｜已写规格与计划 docs/{specs,plans}/2026-12-29-earth-pillar.md。已登记法术、实体、效果，接入双语书页/K/咏文、土系动作，未改门槛。GitHub 直拉中断，核实同一 origin 的本地干净副本 bd5351c9。待实现落岩与表现。
- 16/90｜已实现 PillarPlan 竖直加速和球体到碰撞盒的解析接触距离。按 XZ 最近点求截面，保留薄顶与角落差异。
- 17/90｜服务端已接入发动时射线选点、聚合、竖直扫掠、屋顶截停、逐目标单次伤害、碎裂退场和追踪状态。待编译与验证。
- 20/90｜已绘制 96×96 透明土色裂岩、蓝环和冲击轮廓像素图，另制 64×64 冷灰岩纹供立体岩体使用。
- 21/90｜已接客户端岩面网格、双环聚岩、落点提示、下落拖线、碎石和扬尘。按 bd5351c9 的 strike.wgsl 改写 debris_angle 和 meteor_storm 分束，许可随包。下一步编译、测试、实景。
- 25/90｜Wrapper --offline compileJava 通过。已加三项纯计算测试、源码接线与成品契约。
- 26/90｜源码契约通过。扩展 dev/panel 支持 -PpillarOnly，一次启动采双语介绍、咏文实际载入、三土术 HUD 与书页/K 截图。保留十格上限。
- 29/90｜定向单测通过，PillarPlanTest 3/3，PanelLayoutTest 4/4。真实客户端 panel.log 通过土落弹 36 组双语三档三宽度 K/土书、重绑键、实际咏文载入、三土术 HUD 和两张实机截图。仅整理驱动成功消息中重复的 PASS 字样。
- 30/90｜已加 7 个独立服场景，覆盖三档与冷却、授术、无效目标、地面、躲避、单次命中、同 tick 活板门先碰撞和临时土枪。先定向运行，仅额外纳入测试风术注册。
- 33/90｜首次独立服 games.log 7/7 全通过。新目录生成 server.properties 前有首次缺文件提示。下一步隔离单撤同 tick 遮挡条件并复验，实机与成品待核。
- 35/90｜沿用双火术的队友、创造玩家和盔甲架伤害保护，补全 ChantWindowGameTests 正式清单。隔离副本只发现活板门场景，其余场景不重跑。
- 37/90｜隔离活板门只撤 distance < block，roof-red.log 退出 1，准确命中 Earth Pillar damaged a pig through a thin roof。原文件恢复为 fe29aef4…，固定检查 06888d5a…。已搭建 dev/pillar 生存客户端隔离驱动。
- 38/90｜同一隔离副本 roof-green.log 退出 0，唯一目标场景 1/1。原生产文件 SHA-256 fe29aef4… 与隔离还原件相同，检查 SHA-256 不变，详见 roof-proof.log。
- 42/90｜实机通过，live.log 共 1157 帧，runs/pillarCheck/3b007483-bec5-41e3-b417-452e5f3c6493/ 含 327 张连续 tick。生存 R 取消、第一/第三人称完整咏唱、扣 20 计一次、牛扣 20，模拟另一施法者及玻璃顶保护。samples.txt 显示落地第 35 tick，玻璃顶第 32 tick，落高 0 与 4。
- 45/90｜实机画面缺口｜低视角下原 impact.png 中央青蓝亮像素为 0，空中成形约 942。已观察到地表平环过薄且衰减过快。浏览器拒绝 file 协议，视觉对照用保存的实机帧和本地像素测量。下一步补画面断言、修正后取新样本并隔离撤修。
- 48/90｜加入 dev/pillar/CheckPillar.java，低角度实机画面要求撞击处两侧青蓝像素至少 150、结束后少于 40。增加有高度的冲击波前缘和尾雾。保留首版渲染器快照 initial-renderer.java，隔离树固定检查仅撤这一项。
- 50/90｜已补 48 格边界、玻璃遮挡选点、友军与盔甲架保护。临时只发现这两项和更新后的正式时长清单。
- 52/90｜仅撤冲击波前缘，隔离渲染器 d3aba953… 收到有效 308 帧，visual-red.log 退出 1，命中 Low-angle impact front missing or stuck: impact=0 after=0。已还原 03b79bea…，固定检查 7472f4de…。玩家说明已更新。
- 54/90｜隔离客户端只恢复冲击波前缘，visual-green.log 退出 0，293 帧，低角度撞击两侧亮像素 1956，散场 0。检查与恢复前后哈希在 visual-proof.log。下一步采最终视频、核包与冲突。
- 56/90｜独立补验 extra.log 3/3，通过 48 格内外与选点遮挡、友军和展示架、十一术完整时长。共 9 个土落弹场景加 1 个正式清单场景。
- 58/90｜Wrapper --offline compileGameTestJava build -x test 与 python tests/contracts.py --jar 正式包通过。已通过的定向单测不重跑。SHA-256 694a541804f9affff79b3e72dee265ef165f5865b066d8b1288b8252907d0996。包内产品类与资源和实际客户端构建逐字节一致，详见 audit.log。
- 59/90｜最终实机 live-final.log 1162 帧，伤害、魔力与遮挡断言通过。成形/凝实/下落暗岩像素 2559/7018/7190，地面与玻璃顶蓝光前缘 2110/2141，退场 0。已导出 README 实机图。原始序列 runs/pillarCheck/6ab0465c-02bf-45c7-9618-887970b1e2a2/。
- 61/90｜实机录像 earth-pillar.mp4，1280×720 H.264，326 个原始采样，16.35 秒，ffmpeg 完整解码通过。70–396 刻中第 90 刻未采到，沿原时钟留间隔，无合成补帧，施法后两段落岩连续。

### 独立分支验收｜土针鼠｜2026-12-29

- **完成**｜独立树 `D:/Develop/mtr-earth-hedgehog`，`feature/earth-hedgehog` 自 `main@dffa5e8` 建立。功能、检查和资源提交 `11cd1d9`，后续仅文档。未合并、未推送。接续见 [HANDOFF](HANDOFF.md)。
- **试玩**｜[正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [6.6 秒实机](runs/capture/hedgehog/earth-hedgehog.mp4) · [含完整咏唱的录像](runs/capture/hedgehog/earth-hedgehog-full.mp4) · [土书](runs/capture/hedgehog/PrimerScreen.png) · [K 面板](runs/capture/hedgehog/MagicPanel.png)。构建和取证保存在本机。土书可直接学土针鼠，同阶土砦及土枪保持原状。
- **已验**｜16 项定向单测和 4 项 PanelLayoutTest，独立服 5/5，36 组双语界面介绍，真实客户端生存施法、旁观、移除重追踪与两片刺群并存。成品与通过的实机版本对账见 [audit.log](runs/capture/hedgehog/audit.log)。撤修与恢复证据见下方过程。
- **预检**｜[功能提交对 main 无冲突](runs/capture/hedgehog/preflight-feature.log)，输出为本分支树。包含交接的结果见 [preflight.log](runs/capture/hedgehog/preflight.log)。土落弹、火球弹、火断、结界工作区快照与本支存在产品路径冲突。其他工作树会继续变化，未修改或整合。
- **边界**｜没有本轮剩余实现项。按用户要求不重复全量单测和全量 GameTest。未进个人存档，未测公网、光影或第三方领地模组。未经新授权不合并。

### 土针鼠过程｜以下按执行先后保留，以上方完成状态为准

- 03/90｜从干净 main@dffa5e8 建立 D:/Develop/mtr-earth-hedgehog，feature/earth-hedgehog。下一步查咒文、动图、上游及注册点，完成实装、定向验证、隔离撤修与冲突预检。
- 13/90｜已登记 earth_hedgehog 及同名规格。动图 96 帧，6.61 秒。上游 bd5351c9 部分克隆检出失败，已按固定提交读取 mod 的 crystal.rs 与 crystalbloom.wgsl。设定 116、240 行有名称与时序，公开咒文无本术。下一步接注册、石弹和破土。
- 14/90｜按用户选择更新 RULES 与规格、计划。35 魔、48 格、5 格、24 点。原创中英咏文，限本术土书直接学。
- 16/90｜已接入法术和实体登记、单术 direct_study 数据、K/书共用介绍与插图入口、五段原创咏文、土系咏唱配色和投射动作、README 与 MIT 归属。实体和图待实现。
- 18/90｜纯逻辑已实施黄金角 24 簇共 97 根基础刺、1–5 tick 分批开始、6 tick 三段突起、36 tick 退场。抽出已有吹雪破土曲线与火弹连续碰撞算法共用，保留原调用入口。待接服务端。
- 19/90｜石弹实体已接发射、逐段球体扫描、近墙与实体先后判定、48 格打空消失和临时刺场同步入口。下一步完成地面取样与伤害。
- 20/90｜刺场按服务端真实地面、阶差、墙体和顶面裁剪，同步相对坐标、起点与世界时间。只在刺体上升且相交时判伤，去重并检查队友、创造与 PvP。已提交编译任务，未验。
- 22/90｜服务端首编译通过。已绘制 96×96 透明像素插画与 32×32 岩层纹理，插图沿用土枪色板，未使用上游美术资源。下一步客户端和定向验证。
- 23/90｜立体网格已实现旋转七棱石弹、明暗分面的六棱锥刺与尖端收束。下一步连渲染、粒子和实机驱动。
- 24/90｜客户端完成随手凝石、碎屑回收、旋转飞行、分簇突刺、抛物碎石、地面材质尘粒和收回。使用同一服务端场快照及共享粒子预算。待编译与游戏检查。
- 25/90｜渲染编译通过。新增资源与版本契约，真实面板驱动接第 11 门术、同阶书页、替换 10 格中一格、检查咒文与图标。开始定向验证。
- 26/90｜源码契约与 PanelLayoutTest 通过，见 runs/capture/hedgehog/{contracts,layout}.log。开始真实客户端双语定向检查。
- 29/90｜panel.log 真实客户端通过 36 组介绍、快捷栏替换和图标、冷却、咒文加载，已加刺群/碰撞/回落单测。开始单独采集真实书页和 K 图。
- 31/90｜旧文案通过内容检查，但 descriptions.tsv 记录中文 390 宽书页尾行仅“物。”。已缩短为“按住 %s 射出石弹，命中后地刺穿敌。”，扩展真实面板孤字断言。隔离副本只撤此句，准备按相同中文样本复验。
- 32/90｜增加独立服用例，覆盖真实土书直学与同阶隔离、三档时序、中断、打空、命中多目标与去重、玻璃板、阶差/断面/顶面和同步快照。准备定向运行。
- 33/90｜ui-proof.log 在隔离副本固定检查 d0f55288，仅换回旧句退出 1，报 zh_cn 390 FULL PrimerScreen 末行“物。”。恢复 04565266 后中文 18 组通过，英文 18 组复用原样本。定向单测 16 项通过，GameTest 已编译。
- 36/90｜独立 runGameTestServer 定向 5/5 通过，首次生成 server.properties 前有缺文件提示。已编写隔离实机驱动，生存角色从土书按钮学习、K 查看、R 取消再完整发动，旁观另一发。
- 39/90｜实机首轮 view.log 总判失败。土书点击、K、R 取消、支付、三牛各 76 血和圈外 100、升起回落已采到。旁观弹在 x 偏 3.02 格提前落地，旧探针按方块坐标截取漏拍。仅修正开发镜头俯角和取景，新增落点距画面中线 <0.05 格检查，定向隔离撤修。
- 44/90｜旁观定向证明见 side-proof.log。仅撤俯角命中 3.019 格偏差，复原后 0.020 格、20 帧飞行、13 帧突刺、20 帧旁观。首轮玩家第 360 tick 石弹挡屏，上部 144000 像素全被覆盖。客户端首帧沿出手方向接上掌中石弹，近眼不渲染碎屑，新增实机天空占比与石弹可见像素断言。
- 48/90｜首次出手撤修未走到目标。临时世界发书/开页延迟，驱动在界面为空时点下一页。保留 launch-red-book-wait.log，已改成实物、开页响应和学习成功后继续，补明确失败信息。验证慢响应和首帧分别撤修。
- 52/90｜同一场实机隔离只撤 HedgehogRenderer 修正后，旧版 22af8b52 命中 first-person launch obscured，8 个近身样本最低天空占比 0。已恢复 cab073c9，固定驱动 f38882e7 复验中。
- 54/90｜恢复后同一驱动验证通过。近身 8 帧天空最低占比 1.0，石弹中央峰值 11054 个采样点。914 帧实机含飞行 44、破土 28、旁观成形 20 帧，最多 100 根刺，三只目标各扣 24，圈外未伤。书、K、取消、扣魔与回落均通过。
- 54/90｜Wrapper 离线 build -x test 与全部 GameTest 源码编译、JAR 契约通过。复用已验定向测试。SHA-256 35245d13b7706db68b08f964b7aa85b8381b0303684b3c856585aa8a7753873f。
- 56/90｜README 已补本次实机刺场裁图。绿版原帧有 395 张，出手到旁观的 344–475 tick 连续。长版第 216 tick 未单独采到，编码时延用第 215 帧 50 毫秒。
- 59/90｜慢开书隔离只撤等待，报 page turn before the book opened，恢复后同条件通过。audit.log 比对全部 231 类和 106 份资源，成品与绿版客户端相同。已核实短片 132 帧 6.6 秒、长版 396 帧 19.8 秒。下一步单独检查迟到追踪、移动与并存。
- 61/90｜增加独立的 -Ptracking 临时世界驱动。通过服务端原版追踪表移除再加入同一实体，期间移动三格并发动第二发，对比快照、年龄、两场位置与分别退场。
- 66/90｜tracking.log 实际移除首发追踪、移动 3 格、再发后 6 tick 重新配对，首次重见首发年龄为 13，快照与原来完全相同，两场同屏后分别退场，最终 0 残留。已核实成品未混入驱动。

### 独立分支验收｜王级封锁结界｜2026-12-29

- 已完成｜`feature/confinement-barrier` 基于 `main@dffa5e8`，产品、检查与探针提交 `71f5abc`，后续仅交接。独立工作树 `D:/Develop/mtr-confinement`，保留分支，不合并、不推送。见 [交接](HANDOFF.md)。
- 可用｜[正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [20.1 秒实机视频](runs/capture/barrier/confinement.mp4) · [俯视图](docs/player-media/confinement-barrier.png) · [K 面板](runs/panelCheck/7f75a6fe-afea-45dc-b5e6-849ba9afeae5/MagicPanel.png) · [书页](runs/panelCheck/7f75a6fe-afea-45dc-b5e6-849ba9afeae5/PrimerScreen.png)。
- 已验证｜分场共 7 项单测、24 项不同 GameTest（其中 10 项封锁专项）、36 组客户端介绍。实机按键、成界、重启、移入移出、内侧解界、正式包专服、成品契约及单撤端点修复验证通过。详见 [本机证据](runs/capture/barrier/)。
- 冲突｜当前 main 与产品提交预检为同一结果树，无冲突。土针鼠同改 5 份产品文件，另有测试及文档冲突。火球弹、土柱及火断的早期未提交快照有重叠，详见 [未提交路径取样](runs/capture/barrier/parallel-wip.log)。最终交接预检见 [preflight.log](runs/capture/barrier/preflight.log)。
- 待办｜无本轮实现待办。没有合并任何分支，不要覆盖其他工作树。未验证公网多人、第三方魔术或光影，未重跑无关旧套件，未进入个人存档。

### 过程与回归记录

- 03/90｜从干净的本地 main@dffa5e8 建立 D:/Develop/mtr-confinement，feature/confinement-barrier。待对照动画、设定与参考实现，完成开发、验证和冲突预检。禁止合并。
- 08/90｜用户已确认 100 魔力、24 格射程、半径 4 格、读书直学、原创双语八段。设定第 178、242 行。参考动图 512×288 共 228 帧，抽帧 runs/capture/barrier/ref.png。已核对用户指定仓库本地副本 bd5351c9。
- 12/90｜已写同名规格、计划，注册法术和结界书，紫色染料配方、仅结界王级允许零门槛、四项双语介绍、原创 8 段咏文和 README 已接入。待完成运行与验证。
- 16/90｜圆柱射线、闭合壳体和预览/开闭网络格式已实现。下一步接维度持久化、禁魔、目标锁定和两端表现。
- 17/90｜维度 SavedData、区块索引、登录/换维度重发和客户端碰撞镜像已接入。壳体借用已有土墙碰撞查询，不改世界方块。
- 18/90｜已接入按 R 锁定生物或已有界、双侧解界、施法中途及短档松键禁魔判定，复用成功付费、熟练度和冷却。待补生物传送等路径。
- 20/90｜传送、跨维度和骑乘事件加出界保护，穿墙生物逐 tick 保底。原版唤魔者、幻术师使用共同的施法目标，拦起手与最后结算，普通 AI 仍工作。
- 22/90｜已接客户端预览、落阵及解界，碰撞边界与图形共用尺寸。移植 orbital-laser 的 strike.wgsl 法印和光环，保留 MIT 声明。待贴图、正式契约和实机验证。
- 23/90｜结界书封面为 64×64 紫皮金扣，96×96 锁阵像素图由书、K 和快捷栏共用。
- 25/90｜新增契约对账术阶、书、咏文、shader、成品关键类及资源。新增 -PbarrierPages 同场核对 36 组介绍、咏文、快捷栏第十格替换和双页截图。
- 27/90｜源码契约、PanelLayoutTest、初版真实客户端探针通过。runs/panelCheck/7f75a6fe-afea-45dc-b5e6-849ba9afeae5/ 有 36 组中英 × 3 档 × 3 尺寸 × 两页、实机双页图。咏文真实载入、快捷栏替换及冷却已验。下一步 GameTest、场景与撤修。
- 30/90｜初版定向独立服 6/6 通过（first.log），覆盖书本学习、取消与结算、锁定移动目标、内外解界、禁魔、创造、32 方向碰撞、上下封闭、NBT、爆炸、传送与过期解界请求。初次启动的空配置提示见日志。尚未验世界重开。
- 38/90｜真实生存客户端 trial 以 R 取消、再按 R 完成 240 tick 截短咏唱，记录 1008 帧、402 张连续截图。新 JVM 重开同一临时世界，对比封印 UUID/owner/出生 tick/坐标无变化，外侧走入与内侧走出均阻挡，内侧 14 tick 再施后可走出，458 帧。见 scene.log、reopen.log 和 runs/confinementCheck/trial。
- 39/90｜新增射线端点和原版唤魔者对照两场检查，隔离副本在 runs/capture/barrier/proof。下一步确认边界与修复。实机 402 帧已编码为 20.1 秒视频。
- 42/90｜边界测试首次编译时 EvokerFangs 导包错误，按 1.21.1 映射更正。未作失败证明。
- 46/90｜edge-original.log 独立服 1/2。原版唤魔者起手、已起手打断及解封后真尖牙对照通过。24 格端点断言实报 Creature touching the 24-block endpoint was rejected。AABB.clip 排除尾端，现保留 1e-7 格误差。已把唤魔者检查移入主组，端点单独撤修。
- 51/90｜端点修复 2adec70f… 在隔离副本通过。固定测试 ce199c6c…，只把 ConfinementCast.java 撤为 a721e3ad… 后原断言失败，退出 1，恢复原字节 2adec70f… 再通过 1/1。见 runs/capture/barrier/endpoint-proof.log。
- 52/90｜补玩家单体锁定、99 魔力、两界并存时从上方解界、骑乘与穿墙生物事件检查。将与改动影响的教科书、玩家施法和数据解码一起验。
- 54/90｜integration.log 16/16。补上真实玩家类型的近远选择、99 点拒绝、另一施法者从顶部解界、两界互不移除、穿行和骑乘。正式配方与创造栏、已有玩家施法、解码测试通过。结合此前分场共 24 项不同 GameTest 通过，其中 10 项封锁专项。
- 57/90｜Wrapper test --tests "*ConfinementTest" compileGameTestJava build 通过，新增 3 项单测通过。正式 JAR 0.1.0 SHA-256 e592da694571555d366e1bcc40cdb68d612738336ce89d9ea10564e1756bb877，契约 --jar 通过。渲染像素断言取消/解界 0、成界 19964、重进 20210、界内 37557，见 pixels.log。
- 60/90｜专服在临时世界绑定回环地址，只加载正式 JAR 和运行依赖，三组命令、启动、保存退出无 ERROR/FATAL。audit.log 核对 234 产品类、114 资源、129 组中英翻译，实机及首批专项与成品差异仅为端点修复，最终集成与复原服的产品类与成品相同。

### 独立分支验收｜咒文显示｜2026-12-29

- 已交付｜`feature/chant-world-text@4d10564`，后续提交只更新交接。逐字显出、写完轻微上下抖动、每组留在世界原处三项均已实现，未改原文。没有剩余实现待办，不合并、不推送。
- [实机](runs/capture/chant-world/chant-world.mp4) · [放慢看打字](runs/capture/chant-world/chant-detail.mp4) · [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [交接与验证范围](HANDOFF.md) · [本机证据](runs/capture/chant-world/)。
- 04/90｜D:/Develop/mushoku-task-chant-world-text，feature/chant-world-text 从 main@dffa5e8 建立，主树干净。三项范围已记 RULES，未合并。
- 15/90｜已核对 ChantOverlay 双路径、ClientChant 进度刷新和十份资源。旧版第一人称 GUI、世界逐帧跟人，英文整词淡入、中文整行出现。已写 docs/{specs,plans}/2026-12-29-chant-world-text.md。
- 19/90｜已从原帖视频 ID 2131132244593094656 的公开纯画面流采样。5.3→5.4 秒左组可辨 4→7 个字母，6.5→6.7 秒右组 3→6→8，旧组放大移出画外。取约每秒 30 余字为起点。见 runs/capture/chant-world/{shots.jpg,typing.jpg,reference.log}。
- 20/90｜已实现 ChantVerse 整行预排、按 Unicode 码点显字、双语完成后才渐入 ±0.65 字体像素的上下运动。手边符文未改。位置在每组生成时一次计算。
- 21/90｜已把一、三人称与旁观咒文统一到世界渲染。每次起手新建位置记录，刷新、退场沿用。新旧句分开判遮挡，旧句不随玩家或镜头走。GUI 仍绘掌边符文和计时条。
- 23/90｜compileJava 通过。新增 ChantVerseTest 验证首词、中文、补充平面字、微抖门槛、移动与换句位置。十术实文后移到客户端检查。
- 26/90｜初版单测编译失败。普通 test 不加载 Minecraft 与 Gson，已改用项目 CastGeometry.Vector，十术实文在客户端使用实载资源验证，未增加依赖。此次编译失败不算撤修命中。
- 27/90｜补回测试 List 导入后，定向 ChantVerseTest 4/4 通过，见 target-final.log。此前缺导入与依赖范围错误仅属测试编译失败。
- 32/90｜三项撤修已证明。最初简化隔离构建找不到离线 JUnit，换回项目自己的 build/settings 后，分别只撤显字、微抖、位置缓存，均退出 1，报首帧整行、无双向微抖、行坐标跟走。逐一还原后原命令退出 0，ChantVerse SHA-256 289bfbd2…、测试 6fa98dbe… 不变。证据 proof.log、*-red.xml、*-restored.xml。
- 37/90｜实机 dev/chantWorld 单次运行完成。临时平坦世界真按 R 和后退键，582 帧、73 组完整和截短双语、16 个观察点通过。含 F5 前后、转身与回看、中断和重新施法；旁观是集成服发送状态给客户端模拟的远端角色，含迟入、移动刷新、遮挡和移除。
- 43/90｜实机 1280×720 中，首行从 x=134 起，前缀右缘 x=213→254→438→521，后退后宽度 388→225 像素。另查出 4:3 默认视野半宽仅 1.87 格，最外侧约 1.97 格会裁掉字首。已让本人生成时按投影限宽，常规宽屏系数仍为 1，移动和缩放不重排。
- 52/90｜800×600 专项隔离副本保留同一检查 2b5e38a5…，只取消 fit 时首字横向投影为 1.055（超出边缘 22 像素）退出 1。恢复为 8ff3e07b… 后投影 0.8865，退出 0。宽屏 1280×720 默认视野的 fit 为 1，前轮画面沿用。见 width.log、narrow-{red,restored}.png。
- 54/90｜定向 ChantWordsTest 1/1、ChantTextTest 3/3 和 build 通过，另有先前新测 4/4，独立 runGameTestServer 132/132。源码与成品一次契约通过。初用旧树 JAR 做负样本含多处换行差异，改在本次包副本移除 ChantVerse 三个类，检查仅报三缺口，副本原样还原。见 audit.log、contracts.log、server.log。
- 核包｜JAR SHA-256 c3990e5f80c4b5827b438175cab4f01c5d3cc117dfca1d1822193e29396c1f05。224 个产品类与最终窄屏验收构建逐字节相同。相对 main 成品仅三份客户端源码的类和 18 份资源的 CRLF/LF 有差异，十术原文与时段全部一致，资源目录 Git 无改动。
- 60/90｜已输出原速 9.92 秒和 0.4 倍局部 3.88 秒两段静音实机。初用整块金色像素取顶点，第 254 帧误计同色符文。改追 W 的左竖笔后，同一批 44 帧 x=349、y=306→310→306。中英字宽增长、走远缩小、回看、遮挡和中断均由已有帧验证。两段解码 595 帧及 233 帧无空帧。见 frame-proof.log。
- 63/90｜初步对照并行的 6 个同基线工作树当前文件，ClientChant 和 tests/contracts.py 的重叠改动均可自动组合，仅有进度和规则文档冲突。见 cross-initial.log。未接入其他树的法术。
- 66/90｜功能提交 4d10564 对 main@dffa5e8 的 git merge-tree --write-tree 退出 0，结果与该提交树相同。包含交接文档的最终预检见 [preflight.log](runs/capture/chant-world/preflight.log)，并行工作树只读对照见 [cross-final.log](runs/capture/chant-world/cross-final.log)。没有合并、推送或改写其他工作树。
- 未验｜未跑公网多客户端、第三方光影或跨维度实走。旁观走模拟远端角色，十门术在客户端读取实文检查，实际按键录像使用水弹。已通过的同版本项目未另起场重复。

# NOTES · 进度账本

## 历史｜四分支合入 main｜2026-12-28

- 已完成｜[本地 main 成品](build/libs/mushoku_tensei_reborn-0.1.0.jar) 已包含大火球、狱炎火弹、平顶土枪、暴雨减速。无剩余合并待办。未推送，远端 main 复核为 1c06337。日志均在 [本机取证目录](runs/capture/merge-four-20261228/)。
- 接续核对｜四个来源提交均为 main@7d2483e 的祖先，来源树和隔离树干净。接手时主树仅有上一轮未提交的本节五行进度，已保留。主树两场独立服起点分别为 (-13644586,-59,-14185153) 和 (-2987273,-59,-9166805)，均为 132/132。见 main-server-{fixed,repeat}.log。
- 复现漏检｜在 7d2483e 隔离树分别只删 ChantResources 载入列表中的 EX_FLAME 或 EXODUS，旧源码契约两次都退出 0。咏文文件仍在，时长分支还引用同一 ID。已还原生产文件，见 chant-fast-before-*.log。
- 补齐快速检查｜tests/contracts.py 按正式数据中的 chant 法术核对客户端实际遍历的 Spell 常量。隔离逐门只撤一项，10 次均退出 1 且只报对应 ID，逐次恢复 10 次均退出 0。载入文件恢复为 418b89c9…，检查固定为 96a9f8d6…。见 chant-fast-proof.log。狱炎撤修版 6da609fd… 也与真实客户端报错版本一致。
- 专服实测｜用 Wrapper runServer 在独立目录移除开发模组路径和项目输出，仅把正式包副本放入 mods，绑定 127.0.0.1。首轮临时平坦世界漏写 layers，已补全临时配置。最终 server-jar-final.log 无 ERROR/FATAL，模组 0.1.0、空 GameTest 命名空间、三组 /mushoku 命令、加载完成与保存退出均确认，副本与主包 SHA-256 一致。
- 成品复核｜SHA-256 87ceaebc4938583ad8e5b0e90070020bad261b18d9d1e9751946bed167a8cb04。221 个产品类、102 份资源均与主树输出逐字节相同。和候选包仅 22 份文本换行不同。三套运行配置共 9 份，VM 参数和类路径引用主树，程序参数用相对目录。见 resume-{audit,verification,contracts}.log。
- 证据范围｜0f81338 至 7d2483e 的 src/main 与 dev/panel 相同，保留候选大火球、土枪和暴雨实机证据。复核 32 组共 147 项单测无失败或跳过，主树 360 组介绍组合完备且与候选一致。接续仅改快速契约和交接，未重开已验证的客户端与 GameTest。未测公网、第三方光影或领地模组，未进入个人存档。
- 技能验证｜既有 merge-branch-runtime-repair 补入接续时核对祖先、同级分支组合冲突、客户端实际遍历清单、随机场地和正式包专服隔离。quick_validate.py、UI 元数据、5 处链接与四支祖先检查均通过。见 skill-final.log，原始本地修改保留于 skill-before/ 和技能工作树。

### 合并经过

- 预检｜本地 main@1141c91 和四树干净。大火球 374d324、狱炎火弹 2b0f1db、土枪 25dc9ce、暴雨 a4e15f7 同基线，分别预检均等于来源树。远端 main@1c06337，没有同名远端功能分支。
- 隔离整合｜大火球首支合入候选。两门火术原分支之间 16 个冲突文件，含 7 个产品文件、6 个测试和驱动、3 份文档。
- 已整合｜双火术分别注册，保留两套咏文、动作、图标、双级门槛、许可及检查。加入本次账本后实际额外冲突 NOTES，人工保留历史。
- 已整合｜土枪源码、单测和服务端检查自动合入，核对九列均高 4 格。冲突仅涉及交接和进度。双火术源码契约已通过。
- 已整合｜暴雨 Mixin、服务端、地面实走与契约自动组合。冲突为 3 份文档和面板探针，介绍取样按真实控件合并。
- 已验证｜候选 7394c32 通过源码契约、PanelLayoutTest、GameTest 编译与真实客户端 360 组双语介绍。发现大火球与既有水弹缺少实体名，两种语言同时缺失仍能通过原有检查。
- 已验证｜在 7394c32 上新增同一玩家双术接续和升起土枪上角拦截两场 GameTest，独立服 131/131。候选空服首次生成 server.properties 前有缺文件提示，正常退出。
- 已修复｜大火球和水弹的实体名与法术名中英各自一致。新增检查从 ModEntities.register 的字面量或常量读取实体 ID，原文件退出 1 并报 4 个缺口，见 entity-before.log。
- 已验证｜补名后候选 test、build、正式包契约、五尺寸双语面板均通过。面板新增双火术客户端咏文实际载入、十术图标和两条冷却独立消退断言。
- 已证明｜隔离 0f81338，三次只撤生产文件。实体名用 7394c32，两语言四缺口。火书单取 2b0f1db，同一玩家大火球 20 次无法学习。咏文只去掉载入列表 EXODUS，面板报该 ID 缺失。三次退出 1，生产与检查 SHA-256 复原一致，同命令恢复后均为 0，独立服 131/131。见 runs/capture/merge-four-20261228/{entity,book,chant}-proof.log。
- 已更新｜D:/Skill/skills/merge-branch-runtime-repair 的入口、清单和界面提示补充同级分支的组合预检和分层撤修。已备份旧文件，保留既有修改，quick_validate.py 通过。
- 实机｜候选 0f81338 真实截短土枪按 R 抬升，四层共 36 块，角色与柱内两只猪同步抬升 4 格，外围猪留原处。18 次双端高度取样，消耗 10，单调上升。旧 README 仍为十字肩，换成本轮 shortened.png。
- 实机｜0f81338 大火球完整和无咏唱两次，461 帧、38 帧飞行、110 帧火柱，地面实火最多记录 110 格。每次耗魔 25，两个出手阶段分别核对首人称亮火色占比。日志在 ex-flame/。
- 实机｜玩家豪雷 800 tick 实走，施法前、露天、玻璃顶、再次露天、雨停各 17、56、28、74、35 个稳态样本，速度比 1/0.5000003/1.0000006/0.5000003/1.0000006。见 rain/walk.tsv。
- 已证明｜正式包契约依 dev Java 声明的包名识别混入的检查类。临时副本加入 PanelChants.class 与 ExodusCheck.class，退出 1 逐一报错。替换为原字节后退出 0，见 packaging-proof.log。
- 实机｜狱炎火弹 673 帧。取消后 0 白热 / 0 橙色，正飞、侧视、终点铺火的像素断言均通过，最多 242 格实火。见 exodusView.log 与 exodus/。
- 已同步｜火书和暴雨说明、土枪与两术的本轮实机图片已写入 README，RULES 速查同步法术、门槛、快捷栏协议与技能入口。
- 已合入｜本地 main 1141c91 快进到 84b7179。四支合并提交依次为 cabd36d、59a276f、e5138d6、7394c32。候选审计 85 项来源改动全部保留。主树 clean test build、客户端/专服/测试服预备、源码及 JAR 契约通过，147 项单测含 PanelLayoutTest 4 项。
- 初次失败（已解决）｜主树 84b7179 首次独立服 129/131。暴雨实走 Missing ground travel 与蜜蜂 Bee still flies at full speed 同在起点 Z=14315741 的批次。测试模板只有 3×3，原布局向外跨区块。
- 定位｜GameTestServer 随机网格起点，3×3 模板只保证相交区块更新。主树首次场地 Z=14315741 在区块内第 13 格，旧起点 14，蜜蜂 +2 和跑道越界。隔离树移回本区块内，保留原移速和距离断言，增加 256 个偏移覆盖及真实区块实体更新检查，首次 132/132。
- 已验证｜主树客户端五尺寸双语面板、360 项介绍、双火术咏文和独立 HUD、土枪迟到完成与位置校正、狱炎火弹实景 674 帧全部通过。复验在一次性世界，未动个人存档。
- 已证明｜只将采样起点改回 centre.atY(120)，不改断言。rain-site-red.log 退出 1，精确报 Rain track crosses the template chunk at offset 0,0，另命中三场真实位置未更新。恢复 SHA-256 5caf45fb…，断言始终为 1fd01b57…，rain-site-restored.log 退出 0 且 132/132。测试修复 7d2483e 已进入主树，无运行代码或移速判定变更。技能已补入随机场地诊断。

## 之前各分支记录

### rain-slowdown（独立分支验收，非合并结果）

- 完成｜D:/Develop/mushoku-task-rain-slowdown，feature/rain-slowdown 基于本地 main@1141c91。功能与回归提交 1d3d1ae。已预检，无冲突，未合并、未推送。本任务无待办。
- 交接｜见 [HANDOFF.md](HANDOFF.md)。[最终包](build/libs/mushoku_tensei_reborn-0.1.0.jar) 与 [实机和回归证据](runs/capture/rain-slowdown/) 在本机保留，Git 不跟踪构建和取证目录。
- 已核对｜两术共用 CumulonimbusEntity，正式雨幕取 StormPlan.rain、退场衰减、云底和 MOTION_BLOCKING 高度图。云心区块退出追踪后 VISIBLE 仍维护可见风暴。范围与验收见 docs/specs/2026-12-28-rain-slowdown.md。
- 已实现｜StormPlan 与 CumulonimbusEntity 按正式雨幕时间、同维度圆形雨区、云底与实体所在列遮挡面判定。StormRain 在服务端更新生物和乘客，临时移速与飞行速度各乘 0.5，重叠只计一次。离开世界清除自身修饰符。
- 已同步｜玩家 README 说明避雨与创造豁免，中英文教科书与 K 面板共用的两术提示加入雨中半速，保留原按键和雷光松键冷却语义。未改页面布局、控件或图片。
- 已补｜玩家涉水且仍淋雨时只对 NeoForge 游泳速度施加半速，避免深海探索者将步速与泳速相乘后重复扣减。全身潜到水面下按雨幕遮挡面恢复。
- 已加检查｜StormPlanTest 锁定两种雨幕的首尾、退场、圆形边缘。StormRainGameTests 从服务端实体事件验证淋雨和恢复，契约检查成品三份关键类。
- 初版撤修｜隔离副本只撤 StormRain.java，保留两项 GameTest。red.log 退出 1，雷光疾跑施法者期望 0.065 实得 0.13，豪雷内缘期望 0.05 实得 0.1。原字节恢复后 SHA-256 c4fbae2e… 与工作树一致，测试 92adb6f7… 未改。
- 初版验证（增加生物输入修正前）｜同一隔离副本恢复后 runGameTestServer 退出 0，暴雨两批 2/2 通过，全部 src 文件与本工作树逐字节一致。见 runs/capture/rain-slowdown/{red,green,proof}.log。筛选未加载测试风术的注册类，日志有该测试资源报错、首次生成配置及外部公钥读取超时，均未影响暴雨测试。
- 初版验证（增加生物输入修正前）｜JDK 21 + Wrapper 离线 test --tests "*StormPlanTest.rainExposureTracksOnlyTheFallingCurtainInBothStorms" compileGameTestJava build 通过，新增单测 1/1。python tests/contracts.py --jar build/libs/mushoku_tensei_reborn-0.1.0.jar 源码和成品通过，SHA-256 FE0F1B5F371D5CDF51C358965F356A688E21BDA55965600888117039C56197C7。
- 发现并修正验收误报｜panel.log 在 390 宽将“移出栏”按钮 (144,201) 当成介绍，快捷栏加入后的旧探针按面板宽度三分之一划界。仅调整 dev/panel 的介绍检查，要求已学术的移出栏按钮存在，按按钮实际右边界识别介绍，保留完整文字、裁切和交叠断言。未改产品 UI。
- 已验证｜开发探针只采两术，中英 × 3 档熟练度 × 3 尺寸 × 教科书/K 面板共 72 组实机介绍全部通过，覆盖施法键、四项说明及雨中半速文本。见 panel-rows.log、descriptions.tsv。附加文本筛查第一次拼接换行遗漏词间空格，统一忽略分行空格后读取已有样本通过。
- 初版核包（已被后续包替代）｜正式包 200 个产品类、86 份资源与常规构建、恢复后的 GameTest、文案探针和步速探针中的产品输出逐字节一致。只在临时 JAR 撤掉 StormRain.class，新契约精准报缺类，按原包恢复后通过。见 jar-audit.log。
- 已实测｜隔离平坦世界中，生存施法者由客户端发送豪雷起手包，魔力从 100 降到 20，连续向前走 800 tick。雨前、露天、玻璃檐下、返回雨中、雨停后稳定步速依次为 0.215859、0.107930、0.215859、0.107930、0.215859 格/tick，两段雨中比值均为 0.5000003。见 walk.tsv、walk-result.txt、walk-transitions.log。全程未疾跑，传送后第 2 tick 未着地，不在预设五段共 210 个有效样本内。客户端已退出。
- 深入检查｜原版 MoveControl 将移速交给 Mob.setSpeed，除地面加速度外还可能缩小前进输入。原属性断言覆盖不到这个乘算。新增两只猪并排走同种方块、仅一侧有屋顶的实际位移对照。
- 真实失败｜walking-before.log 独立服退出 1。两只相同的猪走同种地面，30 tick 淋雨走 0.971277 格、遮雨走 3.885107 格，比值 0.25。原版 Mob.setSpeed 同时设置速度和前进量，地面移动乘算两次。NeoForge 没有位于 setSpeed 与 setZza 之间的事件。
- 已修正｜StormMobMixin 仅处理 Mob.setSpeed 自动复制到 setZza 的地面输入，仅在存在本术移速修饰符时还原这一次输入，保留一次半速。不改玩家、原版基础值或显式横移输入。新增 Mixin 登记及 JAR 契约。
- 已命中重复折减｜walking-red.log 仅将 StormMobMixin 的参数恢复为原样 speed，AI 速度比仍为 0.5，实走比例断言报 0.2499999989，Wrapper 退出 1。已恢复 14897144…，与分支 src 逐字节一致。
- 已验证｜walking-green.log 恢复后相同的生物步行对照通过 1/1，AI 速度为一半且实走比值与 0.5 的差小于 0.001。走路用例只在新版本跑，未重开已验的施法者与面板场次。
- 最终构建｜生物修正后 Wrapper compileGameTestJava build -x test、源码与正式 JAR 契约通过，未重跑未变的单测。正式包 201 类、87 资源与最终独立服、尸壳客户端产品输出逐字节一致，SHA-256 0779f311549233c298f74450adaf245d209222401f140f5438c53828ec2da682。只撤 StormMobMixin.class 的临时包被准确拒绝，恢复后通过，见 jar-final.log。
- 已实测最终版｜雷光由生存施法端发起。30 tick 内尸壳在雨中前进 1.644177 格，玻璃屋顶下前进 3.288354 格，比值 0.5。客户端采到 35 个 tick 同时满足生存施法者和淋雨尸壳半速、遮雨尸壳全速。见 hostile-result.txt、husks.tsv。临时世界已关闭。
- 版本复核｜最终版与玩家步行版的产品差异仅为 StormRain 新增 walkingInput(Mob,float)、StormMobMixin 及注册配置。原有方法的 javap 指令去除常量池编号后相同，步行、施法者与双语样本沿用，生物实走和最终包在新版本单独取证。
- 冲突预检｜git merge-tree --write-tree main 1d3d1ae 退出 0，输出为该提交的树。产品 8 个文件，原有风暴只新增查询，两种语言只改两术提示，未改法术数据、操作、伤害、天气或渲染。见 scope.log，含交接提交的最终预检见 preflight.log。
- 未验｜未重跑无关单测和全量 GameTest，未进个人存档，未测公网或使用独立运动逻辑的第三方生物。移速针对自身移动，未改击退、重力和外力。

### earth-lance-rectangular（独立分支验收，非合并结果）

- 已建立｜独立工作树 `D:/Develop/mushoku-task-earth-lance-rectangular`，分支 `feature/earth-lance-rectangular`，基于当前 `main@1141c91`。主树未改动，按用户要求暂不合并。
- 已改动｜土枪 `LancePlan` 保留 3×3 底和 4 格高度，把原 1/2/4 分层十字尖顶改成九列等高的 3×3×4 长方体。施法时序、材质、尘雾、碰撞、抬升、扣魔、冷却和落块未改。
- 已补检查｜`EarthMotionTest`、`EarthLanceGameTests` 更新为 36 块平顶柱断言；`tests/contracts.py` 新增长方体几何门槛，直接拦截分级列高和尖顶回退。
- 已验证｜`python tests/contracts.py` 通过；定向 `test --tests "*EarthMotionTest"` 通过；临时恢复 main 尖顶 `LancePlan.java` 时契约退出 1 并报长方体门槛，恢复前后生产文件 SHA-256 均为 `FDD330133C0AF6B8EB90B18D8111D81BA1970B6C2408917F33DFD35379343660`；恢复后契约再次通过。
- 已验证｜隔离 Gradle 配置只编译土枪 GameTest，16/16 通过；`dev/lance` 真实客户端探针通过，迟到完成包、顶面碰撞和玩家位置校正均正常。日志在 `runs/capture/earth-lance-rectangular/`。
- 已提交｜产品提交 `148a266`，交接提交 `a1b8e35`（将土枪改为平顶长方体柱并记录验收）。与当前 `main@1141c91` 的 `git merge-tree --write-tree` 退出 0；`git diff --check` 通过，工作区干净。
- 交接｜独立工作树和分支保留，不合并、不推送。成品核对结论是土枪已完整更新为 3×3×4 长方体，其他行为未改。

### exodus-flame（独立分支验收，非合并结果）

- **交付完成**｜独立树 `D:/Develop/mushoku-task-exodus-flame`，分支 `feature/exodus-flame`。产品与检查为 `c4e2712`，后续仅文档。以此段和 [HANDOFF](HANDOFF.md) 为准，下方按时间保留过程及修正记录。未合并、未推送。
- **可用**｜[正式 JAR](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [12.5 秒实机](runs/capture/exodus/exodus-flame.mp4) · [取样图](runs/capture/exodus/preview.jpg) · [书页](runs/capture/exodus/PrimerScreen.png) · [K 面板](runs/capture/exodus/MagicPanel.png)。本机输出由 Git 忽略。
- **已验证**｜13 项定向单测，7 个不同的 GameTest 场景，双语介绍 36 组和快捷栏图标，实际火海与穿墙前后对照、构建及 JAR 契约。对账见 [audit.log](runs/capture/exodus/audit.log)，最终实机见 [visual-final.log](runs/capture/exodus/visual-final.log)。早期失败与恢复见本节下方，未将遇错的初版算作最终通过。
- **边界**｜未跑无关的全量套件，未测公网、第三方光影或领地模组。旁观镜头使用同一集成服中的另一位模拟施法者。天然方块按标签和硬度判断，无法区分同种玩家放置方块。末端实火须可达、有支撑且开启 doFireTick。
- **冲突预检**｜对 main@1141c91 退出 0，结果等于本分支树。对另树 feature/ex-flame@374d324 有 16 个冲突文件，含 7 个产品文件、6 个驱动和测试文件、3 份顶层文档。[主树预检](runs/capture/exodus/preflight.log) · [大火球交叉预检](runs/capture/exodus/sibling.log)。
- **接续核对**｜对照 `feature/ex-flame@374d324` 的 `ExFlame.java` 与本支 `c4e2712` 的 `ExodusFlame.java`，大火球 → 狱炎火弹的直径为 2 → 5 格，射程 48 → 80 格，单次基础火伤 16 → 36 点，落点半径 6 → 10 格。狱炎沿途每只目标只判一次，停下不追加爆炸伤害。两术分属独立分支，未做同包联测。核对 JAR 哈希与交接一致，复用已通过的测试和实机证据。
- **下一步**｜无本轮实现待办。对当前 main 无冲突，与另一个大火球分支有冲突，未经授权不要合并。证据详见本轮交接。
- 04/90｜已从本地 main@1141c91 建立 D:/Develop/mushoku-task-exodus-flame，分支 feature/exodus-flame。主树干净，另树 feature/ex-flame 正在做火中级，不修改。下一步对照动图、定规格与登记，再开发、定向验证和冲突预检。
- 09/90｜用户选第三组，已记录 RULES。两段 WebP 抽帧在 runs/capture/exodus/，Orbital Laser 本地参考版本 bd5351c9，取 MIT 的 mod/shaders 部分。
- 12/90｜已写同名规格与计划 docs/{specs,plans}/2026-12-28-exodus-flame.md，登记 fire_exodus_flame、火上级门槛与熔融标签。
- 13/90｜已接入火上级注册、火书 50 次、快捷栏与 K/书双语介绍、8 段 240 tick 原文、README。待插画、实体、表现和验证。
- 16/90｜已实现火弹半径、射程、连续球体与包围盒的首次接触、铺火前沿计算。熔穿使用方块标签白名单，并将额外检查硬度、容器、权限。
- 17/90｜已按入射顺序处理熔穿和挡停。末段按同心圈逐格检查表面、遮挡、火焰规则和放置保护，尚未编译。
- 18/90｜服务端实体已串联施法、扫掠、按 UUID 单次火伤、80 格上限与终点状态，同步起止及地面锚点。编译与行为待验。
- 20/90｜首次编译未过，1.21.1 没有 betweenClosed(AABB)。改为 min/max，并给契约加单参 API 拦截、原咒文、门槛与包内容检查。隔离保留修正前文件待证明。
- 25/90｜已补土墙和土枪动态碰撞，新增开口、斜向、擦边、角落与铺火极值单测。下一步独立服实际运行。
- 27/90｜新增 5 项服务端场次及隔离空场模板，包含真实火书、施法与冷却，扫掠、拒绝事件、终点和极限射程。
- 29/90｜编译修正后定向单测 ExodusFlameTest 4/4，PanelLayoutTest 4/4，通过记录在 runs/capture/exodus/target.log。新增 96×96 透明底像素插画与 32×32 独立火核纹理。
- 32/90｜独立服首轮 3/5，读书与冷却、穿群和硬块、拒绝破坏通过。火海首格和高空射程失败。测试服默认关闭 doFireTick，旧场地高度仅 14 格有屏障，准备控规则并增高场地，补临时土墙。筛选时补齐 SpellTestContent，首轮测试风术注册告警不计产品失败。
- 34/90｜独立服 server2.log 3/3，补测两项和临时土墙通过。累计 6 个不同场景通过，首轮已过 3 项未重跑。GeckoLib 模型复用水弹立方骨骼及动画，专属纹理、三层异向旋转、火色咒文和前推动作。
- 36/90｜独立狱炎体积通道已写入，复用深度裁切和半分辨率合成，移植 meteor_storm 尾焰衰减、vc_heat 热斑、vc_fire_c 温度。保留许可。选择独立着色器以避开另树大火球正在改动的燃烧领域通道。
- 37/90｜客户端掌心聚火、三 tick 转入飞行、焰流和余烬、终点贴地火焰已接上。地面光效读取同步后的真实火格高度，熄灭和移除清理贴图。待编译和实机检查。
- 39/90｜源码契约通过，产品 compileJava 已过。筛选服切回全测试集的 Gradle 增量编译缺 SpellTestContent，下一次只清理 gameTest 类输出再编。面板加 -PexodusOnly 只跑新增两屏 36 组和更新过的 HUD。
- 44/90｜隔离 API 检查只撤 min/max，命中单参断言退出 1，字节恢复后退出 0。首次实机 panel.log 捕获第 390 宽「移出栏」被旧探针当成介绍；按按钮坐标隔离该行，保留文字和重叠检查。
- 46/90｜damage-proof.log 在隔离输出只撤 struck.add，保留受击无敌清零，真实独立服断言期望 64/64、实际 0/0，退出 1。恢复生产类 SHA-256 fa59f5a8… 后仅重跑该项通过，退出 0。
- 47/90｜panel2.log 在真实主菜单 PASS 36 组双语/三档/三宽度书页及 K 面板、9 缩略图和 HUD。dev/exodus 已准备一次性平坦世界探针，校验取消、第一/三人称、穿石与远端横飞、实际火焰和消退。
- 51/90｜真实平坦世界 live.log 已通过，632 帧、13 个取样，有中止、两视角咏唱、穿石、横飞、火海和消退。最多记录 242 格真实火，未进入个人存档。检查首版像素，侧视白热多，准备增强橙红焰边和火舌层次。
- 54/90｜首版第三人称及横飞上半区仅 1/50 个橙红像素；增加 CheckFlame.java 对实机 RGB 的断言。修改 shader 收窄白热区、增加红边和地火，中文说明缩短以免「海。」独占一行。保留其他验证。
- 60/90｜补无咏唱和截短自动施法、独立冷却及相同施法者投射物并存场次。更新正式术时长覆盖名单。旧中文介绍在 640 宽书页孤行，隔离换回旧资源后新增断言按预期报错。
- 62/90｜server3.log 新增第 7 项两种自动档和重复施法通过。text-proof.log 旧文字孤行退出 1，恢复中文资源后仅重跑 18 组通过。visual-red.log 撤焰边后横飞与正面缺橙，visual-green.log 初修横飞通过但背视白核 0，保持断言按视线补亮，实机待验。
- 65/90｜visual-final.log 675 帧，250 个连续 tick 已保存。第三人称白热/橙色 3032/8425、横飞 7715/6447，中断 0/0，真实火最多 241 格。书页/目录文字检查独立通过，但首轮 PNG 两张误读同一主菜单，不作为截图证据，改为逐屏真正显示后再读回。
- 68/90｜pages.log 真屏切换成功，两张 PNG 哈希不同，插画区域分别有 6190 和 2536 个橙色像素。cleanCompileGameTestJava 后全套测试源编译恢复。新增单测不能依赖游戏端 Gson，原文仍以 Python 契约核对，单测改为火书门槛对应的两种 50 次分配及所有提前松键时点，未新增构建依赖。
- 70/90｜build-final.log Wrapper build 和全 GameTest 源集编译成功，累计定向 JUnit 13/13。package.log 正式包及源码契约通过。成品 SHA-256 C9479FB4C7CA468986F4E5497EA37374C80ACF8ED92F91956C9FFFD9F88D7AF3。
- 71/90｜正式 JAR 209 个产品类和 95 个资源与世界实机、真实面板最终客户端输出逐字节相同，独立服隔离目录只有不参与服务端判定的片元着色器旧版不同，3 个核心生产源哈希一致。12.5 秒视频 960×540、250 帧完整解码，另有预览和两屏原图。
- 74/90｜产品提交 c4e2712，git merge-tree --write-tree 对 main@1141c91 返回 0 且树相同。另查未合入的 feature/ex-flame@374d324，发现共享文件冲突，详见交接。正式视频按 20 FPS 逐帧解码，与原画面抽样核对，文字表合成 final-descriptions.tsv。

# NOTES · 当前｜火系中级大火球 Ex-Flame｜2026-12-28

- 第 3 轮｜已从干净本地 main@1141c91 新建 D:/Develop/mushoku-task-ex-flame（feature/ex-flame）。仅预检，禁止合并。设定原文第 71、222、239 行，完整/截短/无咏唱 160/60/6 tick，冷却 10/10/20 tick。
- 第 12 轮｜已采样 117 帧 WebP，核对本机 AZHI4514/orbital-laser@bd5351c9 的火山着色器与 MIT 许可。登记见 docs/specs/2026-12-28-ex-flame.md。
- 注册与文字｜已接入 fire_ex_flame 术 ID、实体和效果入口、160 tick 五段原咒文、双语名称、共用介绍与插图选择、描述探针。
- 第 14 轮｜用户选第三组，已写入 RULES、规格、火书门槛与 JSON，更新玩家说明和九个快捷栏图标检查。
- 第 17 轮｜已实现成球曲线、48 格行程与连续球体碰撞，加入三档时长、薄板、棱角和射程单测。
- 投射物｜已登记服务端 2×2 实体，从眼前连续扫掠真实方块碰撞形状、水与实体，首次接触转入短暂火柱，同步时刻供迟到旁观者采样。共用 NeoForge 落块事务已抽出。
- 第 19 轮｜已实现 6 格一次火伤、6 秒点燃、视线/队友/抗火/水/权限保护与原版地火。禁止火势更新时不铺火。
- 服务端初编译｜Wrapper --offline compileJava 通过（compile.log）。
- 模型和图鉴｜已烘焙约 32 像素直径阶梯球、独立外焰骨骼、双色区贴图、相向旋转动画及 96×96 像素插画。
- 第 24 轮｜已接入 GeckoLib 实体渲染、火色符文和前送姿态。复用原有半分辨率体积渲染管线，增加轨迹参数与 Orbital Laser 署名。
- 体积着色｜已移植 vc_heat 的冷热斑、火舌和热色曲线，区分球体、沿速度反向的焰尾和落点向外铺开的上卷火柱。
- 第 26 轮｜客户端已接入屏幕掌心和旁观者世界坐标、火球、焰尾、遮挡采样和落点火柱，余烬走共用粒子预算。
- 第 28 轮｜unit.log 中 ExFlameTest 3 项和 PanelLayoutTest 4 项均通过。新增源码、JAR、原文、三维资源完整性契约与 -PexFlameOnly 新术双屏检查。
- 第 35 轮｜实机 panel.log 首次失败，九图快捷栏检查完成后，zh_cn 390 FULL 的“移出栏”被旧采样框当成正文。已按控件边界与原文分离，增加独立按钮及书页插图断言。隔离副本只撤回分离条件。
- 源码契约｜9 术、双语各 118 键检查通过。以新包核对时保留 UTF-8 日志。
- 第 37 轮｜新增 6 项独立 GameTest，覆盖火书学习及施法窗口、范围伤害、墙和水、权限、真实地火及无咏唱射程。
- 实机恢复通过｜panel-red.log 退出 1，命中中文 390 FULL 144,201 的“移出栏”原断言，原文件 SHA-256 472FFB80…98C11 恢复一致。panel-green.log 退出 0，36 组双屏、双语、三宽度、三档和九枚 HUD 图标通过，见 descriptions.tsv。
- 独立服首轮｜server.log 119 项中通过 118 项，只有无咏唱向上飞行 48 格场景提前命中。地面点火、免疫、保护、火书及原有 113 项通过，不重跑。
- 第 45 轮｜已确认 GameTestInfo 通过 !skyAccess 自动封屏障顶，补 skyAccess = true 和净空断言，保留每 tick 与 48 格断言。隔离服仅注册射程和伤害两项，分别撤净空与点燃进行检出。
- 独立服定向复验｜server-red.log 射程测试样本封顶命中 GameTest roof blocks range sample，单撤生物点燃保留 16 伤害触发六秒燃烧断言。server-proof.log 两个文件恢复 SHA-256 一致，server-green.log 仅登记上述 2 项，2/2 通过。本次合计 119 个不同测试通过，未重跑其他项。
- 第 50 轮｜已建仅本机取证用客户端驱动，临时集成平坦世界，独立回环旁观客户端。场次含完整、截短、中断和无咏唱连续两发，以及离开/重新进入跟踪与隔墙。
- 第 61 轮｜临时回环双端首轮通过玩法，295 帧施法、264 帧旁观。四次成功、一次主动中断，旁观离开范围后用剩余 92/160 回到当前进度。检测到首次出手帧火色覆盖过大，已定位到首个实体包从眼前开始。
- 第 62 轮｜首轮实际帧 124（前移 1.5 格）出现火光遮屏。本人出手现在共用 FlameProjection 对齐模型和体积层，增加 0–4.5 格 451 点视角上限断言和渲染接线契约。旧 140 项单测已通过。
- 第 65 轮｜view-proof.log 确认单撤近镜修复命中 camera distance 0/radius 1 断言，原文件 SHA-256 5B9180…8F6C 恢复后 451 个取样均通过。仅补本人出手实机，用另一个临时世界录制完整和无咏唱。
- 实机与成品完成｜新视角录制 463 帧，38 帧在飞，112 帧火柱。audit.log 对照旧版三次与修复后两次第一人称出手的亮火色覆盖峰值 84.23% → 5.204%（每 3 像素抽样亮火色）。双端和复验客户端均正常退出。首轮 test 7 项、排除后的 133 项、新视角 1 项合计 141 个不同单测通过。正式包 209 类、93 份资源与末次实机逐字节相同，contracts-final.log 源码及成品通过。
- 实机录像｜Ex-Flame.mp4 21.07 秒，已全片解码核对 632 帧，含完整咏唱、出手慢放和无咏唱。Ex-Flame.jpg 为末次实机四帧拼图。
- 交付｜功能与回归提交 afc1ce4，git merge-tree --write-tree main afc1ce4 退出 0，结果树 bafec8f9 与功能提交完全一致。正式包 SHA-256 为 051C4C9983139F995BFB5BB9B64C94427296E3F552E99B8A277128B90F2EF1E3。最终分支含交接记录的预检见本机 preflight.log。
- 结论｜本轮无功能待办，未合并、未推送。证据在 [本轮取证目录](runs/capture/ex-flame/)，可直接看[第一人称实机](runs/capture/ex-flame/Ex-Flame.mp4)和[取样图](runs/capture/ex-flame/Ex-Flame.jpg)。未跑公网、第三方光影或外部领地模组。下方为 main 历史。

# NOTES · 进度账本

## 当前｜三分支合入 main｜2026-12-28

- 合并目标为 `feature/chant-vfx-optimization`、`feature/earth-lance-shape`、`feature/spell-cooldowns-bar`，三者共同基线为 `main@1c06337`。
- 豪雷/雷光与土枪已合入，快捷栏正在收尾。代码与测试组合无冲突，文档由主树人工整合。
- 待办顺序：完成快捷栏合并，新增一条跨功能合并门槛契约，做撤修复红绿验证，运行 `test`、`build`、独立 `runGameTestServer`、契约、面板和土枪探针，重写玩家 README，最后记录成品哈希。
- 已完成｜三支合并提交为 `f9851fe`、`bc8aa42`、`de4c21c`。组合源码无冲突，交接文档和 README 已人工整理。
- 已验证｜契约、跨功能门槛、`test`、`build`、`PanelLayoutTest`、正式 JAR 契约、独立 GameTest 113/113、面板真实客户端和土枪真实客户端均通过。面板与土枪日志在 `runs/capture/merge-20261228/`。
- 已证明｜`merged-wiring-red.log` 在临时移除服务器快捷栏成员校验后退出 1 并命中目标断言，恢复后的 `merged-wiring-green.log` 退出 0，`PlayerSpells.java` 恢复前后 SHA-256 相同。
- 已更新｜README 使用 `docs/player-media/` 中三个功能分支最终实机取证的四张玩法图片，不再引用旧规格截图。merge-branch-runtime-repair skill 与 checklist 已增加跨功能玩家路径门槛及红绿验证流程。
- 成品｜主树正式包为 `build/libs/mushoku_tensei_reborn-0.1.0.jar`，SHA-256 `9D8B784AEB9B6EC0D8A5A2992BEF1166990F50B154EDF2283EE55C5033A640F9`。最终契约复跑退出 0，工作区干净。

# NOTES · 进度账本

## 当前｜三分支合入 main｜2026-12-28

- 合并目标为 `feature/chant-vfx-optimization`、`feature/earth-lance-shape`、`feature/spell-cooldowns-bar`，三者都以 `main@1c06337` 为共同基线。
- 豪雷/雷光分支已合入，土枪分支正在解决交接文档冲突，快捷栏分支待合入。产品源码与测试文件组合预检无内容冲突，文档和玩家 README 需要人工整合。
- 待办顺序：完成三支合并，补一条跨功能合并门槛契约，做撤修复红绿验证，运行 `test`、`build`、独立 `runGameTestServer`、契约和真实面板/土枪探针，重写玩家 README，最后记录主树成品哈希。

# NOTES · 进度账本

## 当前｜豪雷与雷光缩短咏唱特效｜2026-12-28

- 完成｜接续原工作树 `D:/Develop/mushoku-task-chant-vfx-optimization` 和分支 `feature/chant-vfx-optimization`，基线为本地 `main@1c06337`。产品与回归止于 `64d0e49`。只预检，未合并、未推送。无本轮功能待办。
- 范围｜豪雷积雨云、雷光在三档咏唱中逐步扩大。截短档在无咏唱窗口前先聚出可见云核，继续按住仍会增长。短窗成功沿用本帧形态，按各自无咏唱时长平滑补齐（豪雷 10 tick、雷光 14 tick）。取消从当前大小淡出。
- 已实现｜每朵云单独计时，客户端校时仅微调后续播放速度（±10%），重复快照不重启。云盘、雷光云核和电火花、明暗、凝雨、风雾和草叶同步取样。真实降雨、雷击、伤害、魔力、硬直、咏唱时长及其他法术不变。
- 范围预检｜`git merge-tree --write-tree main 64d0e49` 退出 0，结果等于该提交的树。产品只涉及 5 份 Java 与 `storm_gust.vsh`，快照字段、编解码、原成熟风暴曲线及判定未改。见下方 `scope.log`，含文档的最终分支见 `preflight.log`。
- 本机证据｜下列文件均位于 [本轮取证目录](runs/capture/chant-vfx-optimization/)。[原速与慢放](runs/capture/chant-vfx-optimization/formation.mp4) 和 [实机取样图](runs/capture/chant-vfx-optimization/formation.jpg) 仅在本机保存。视频共 1,025 帧，全部解码，抽查 46 个画面与来源截图，见 `media-check.log`。
- 限制｜使用本机回环服、NeoForge 21.1.267 与模组正式着色器。未测公网或第三方光影。测试服外部公钥请求有超时，未影响本地收包和渲染。画面结论按实际帧、像素和 OpenGL 纹理读回，不作主观观感评分。客户端与测试服均已正常退出。

### 新版验证与接续记录

- 实机｜`live/clock` 有第一人称与第三人称 10 组，5,103 帧。完整转截短、截短转无咏唱各两术，确认前后相邻帧云幅最大增加约 0.283 个百分点，每次实测 44–62 个过渡帧。另有两术自动截短、自动无咏唱及中断。8 次成功均无回缩，2 次中断确认后逐渐消散。结果见 `audit.log`。
- 双端｜`live/paired` 691 帧、`live/observer` 581 帧。旁观者位移、出界重入后回到成熟进度，屋顶遮挡期间所取 41 帧体积层透明度合计为 0，移除后恢复。旁观端连续 204 帧同时跟踪豪雷与雷光。
- 隔离撤修｜`proof.log`、`release-red.xml`、`clock-red.xml`。保留同一份 `StormFormationTest`，只撤激活过渡，豪雷第 160 tick 报 0.42976 突变为 1.0。另只撤校时平滑，报云幅倒退 0.05761。两次各退出 1，按原字节恢复，两份 SHA-256 均一致。恢复后 `formation-restored.xml` 4/4 通过，覆盖 20 个合法提前松键时点、自动三档、双向校时、迟到和成熟风暴。
- 定向交付｜`build-final.log` 对应 Wrapper 离线 `test --tests "*StormPlanTest" --tests "*LightningCoreTest" compileGameTestJava build`，18+3 项通过，合计本版定向单测 25 项。独立 `runGameTestServer` 用取证目录的 `views.gradle` 在隔离输出仅注册 `cumulonimbus_view` 3 项和 `storm2d_cancel` 1 项，4/4 通过，见 `server-final.log`。按用户要求不重跑无关场次。
- 成品｜`contracts-final.log` 为 `python tests/contracts.py --jar build/libs/mushoku_tensei_reborn-0.1.0.jar` 源码与成品通过。正式包 SHA-256 为 `323e153b04eb42672e783c5ba99eadda7c58757c02956a1239114bf39dc1d219`。实机、双端和定向 GameTest 构建的 194 个产品类与 86 份资源均与包内字节一致，探针未入包。`stale-jar.log` 证明旧包缺帧记录、时钟及新版草叶着色器会被检出。
- 已修错误｜12:16 UTC 首轮实机 `live/frames` 第 745→746、2105→2106 帧因世界校时倒退导致豪雷回缩 4.86、5.47 个百分点。本轮以独立视觉时钟修复。首轮截图 alpha 恒 255 的读数作废，新版直接读取 OpenGL 体积纹理。
- 已修错误｜12:10 UTC 隔离草稿 `delay-before.xml` 在豪雷确认迟到 75 tick 时命中 0.77794→0.88897 跳变。改用实际收包帧衔接，允许极迟时与正式降雨并行，收束仍用真实时间。最终版本已验证。
- 接管点｜12:09 UTC 已保留原草稿，核实 `chantTicks` 是起手档总长，不能据此推定松键进度。早期的 `d5ce884` 只覆盖激活快照领先本地时钟。其 108/108 GameTest、初版 JAR 和 `target.log` 不计为最终版结果。

---

以下为 main 的历史记录。

## 当前｜两分支合并验收｜2026-12-28

- `feature/unified-magic-descriptions` 与 `feature/deep-mist-update` 已在隔离候选树完成合并预检。源码无冲突，文档冲突已合并保留两边的验证记录。
- 统一介绍覆盖教科书、K 面板、双语键、完整施法时长契约和真实面板探针。Deep Mist 覆盖 600 tick 生命周期、雾内敌对生物 1 格索敌及对应单测/GameTest。
- 新增 `tests/contracts.py` 的 Deep Mist 服务端路径契约，并按要求执行撤修复红绿验证后再恢复。
- 已合入｜本地 `main` 依次合入 `feature/unified-magic-descriptions` 和 `feature/deep-mist-update`，再提交 Deep Mist 服务端路径契约，当前 HEAD 为 `6a34d9c`。两条来源分支保留，未推送。
- 已验证｜主树 `clean test build`、独立 GameTest 107/107、正式 JAR 契约、`PanelLayoutTest`、五尺寸面板探针和 288 组双语介绍探针均通过。证据在 `runs/capture/merge-20261228/`。主树 JAR SHA-256 为 `C57AA878FB01F39D234847F102C8EB62919048AE2296281A8784FE6E3DE3384D`。
- 已证明｜只撤回 `DeepMistField.java` 时新契约退出 1 并报 8 个服务端路径缺口，恢复文件 SHA-256 为 `A173A0B1B47090CFD1274B12AC3280991E4A18C73FF5E1B5BAF0AC6FF39BA2BA`，恢复后同契约退出 0。skill 已补入该流程。
- 环境记录｜介绍客户端探针出现一次 sessionserver 读取超时警告，但仍完成 288 组断言并以 0 退出，未形成产品失败。

## 本轮｜统一魔术描述监督｜2026-12-28

- 已派实现代理在 `D:\Develop\mushoku-task-unified-descriptions` 创建 `feature/unified-magic-descriptions`，基于当前 `main@ba04f0a`，主树未动，要求只改书本与 K 面板的介绍类文字并保留其他 UI/缩略图。
- 盘点代理第 6 轮初报：正式法术共 8 门；书本描述入口为 `PrimerScreen.paint`，K 面板描述入口为 `MagicPanel.paintCatalog`；两处耗魔、咏唱、冷却已有共用渲染，介绍提示键存在差异。待精确核对设定表、双语键与遗漏入口。
- 盘点代理第 18 轮精简表：8 术完整模式时间按阶位为初 5 秒/CD 0、中 8 秒/CD 0.5、上 12 秒/CD 1、圣 20 秒/CD 3、王 30 秒/CD 5；当前 K 面板有术专属 hint 而书本多为通用提示，水弹与豪雷缺专属 hint。建议按法术 ID 提供共享短介绍并在两屏复用，保留/更新契约检查。
- 监督待办：记录实现分支提交与改动范围；实现后派独立验收代理检查与 `main` 的冲突、完整功能、书本/K 面板一致性；未获用户确认前不合并。

## 当前｜统一魔术描述监督｜2026-12-28

- 接续入口｜D:/Develop/mushoku-task-unified-descriptions，feature/unified-magic-descriptions 基于 main@ba04f0a。主树 NOTES.md 原有未提交监督记录保留，本轮只在分支记账。用户要求不合并。
- 上轮盘点代理第 18 轮已完成｜书页和 K 目录共 8 术，初、中、上、圣、王完整咏唱/冷却依次为 5/0、8/0.5、12/1、20/3、30/5 秒。原书页通用提示与目录分歧，水弹、豪雷缺专属提示。
- 09:42 UTC 接管｜上轮实现代理已停，分支遗留 4 份客户端 Java 和中英语言 2 份草稿，尚无本轮测试修改、提交或构建证据。下方施法与面板集成记录是历史基线。
- 09:43 UTC｜descriptions 第 2 轮确认草稿缺介绍标签、雷光缺松键提示，长文有叠行风险，负责产品和快速回归及隔离撤修。screencheck 准备独立客户端双屏文字检查。子代理各限 90 轮内。
- 09:45 UTC｜screencheck 第 4 轮发现既有实机检查硬编码 burning_hint，准备适配原断言并隔离新增场次。descriptions 第 7 轮已对齐设定、操作和宽度约束。保留 K 目录已学状态旁的当前档位，书页旧时长旁会误导的档位随时长描述改写。
- 09:46 UTC｜screencheck 第 9 轮排定专项实机检查，覆盖中英、三种熟练度和 640×480、390×240、320×240 三种实际显示范围。计划用 -PdescriptionsOnly 隔离，不重复旧版五尺寸功能场次。
- 09:48 UTC｜descriptions 第 15 轮产品初版可构建。两处说明共用 PaperScreen.description，按完整模式和单次耗魔取值，按介绍行数安排后续三项。原 K 已学与档位状态不动。待契约与撤修。
- 09:49 UTC｜package 负责分支包和筛选后的面板单测，完成后单独核对新包资源。旧版整套单测与独立服没有变化的部分不重跑。
- 09:49 UTC｜package 第 3 轮初版 Wrapper 离线筛选构建通过，JDK 21.0.13.1，PanelLayoutTest 3/3，退出 0，190 份 src/main 清单前后相同 ef39e5a9…。初版包 eb14652f7d5b3264da33270bebd71b2aeedf0f0f505646f42fdae5deddae48c9。见 runs/capture/unified/package/build-record.log 和 panel.xml。
- 09:50 UTC｜screencheck 第 19 轮已备好专项驱动，预计 288 组，截短档用 F8/F9 验证改键。待源码契约通过后放行。
- 09:52 UTC｜descriptions 第 24 轮源码契约通过。隔离保留检查，撤 6 份修复、仅换回熟练度时长、仅去中文水弹按键分别为 36、1、1 项失败，退出均为 1，原字节恢复后同检查通过。证据 runs/capture/unified/contracts/proof.log。已放行实机。
- 09:52 UTC｜descriptions 提交 `de42bd3`。四份客户端 Java、两份语言文件为最终产品，另有 tests/contracts.py 介绍回归检查。
- 09:58 UTC｜screencheck 的开发态 descriptionsOnly 探针提交 `1fd9c75`。中英、8 术、3 熟练度、3 宽度、书页/K 面板共 288 组实机描述通过。与 `main@ba04f0a` 的 `git merge-tree` 无冲突。
- 10:02 UTC｜额外设定表检查提交 `0de6c96`。`check_full_timing_sources` 解析《魔术设定.md》七阶完整咏唱/CD，核对 `ChantMode` 与 8 个正式法术 JSON。临时将 KING 冷却改为 99 tick 时 `timing-red.log` 报错，恢复后 `timing-green-after-restore.log` 通过。
- 10:03 UTC｜监督复核完成。HEAD 为 `0de6c96`，产品范围仅书页/K 面板描述、双语语言键和契约，未改像素缩略图或其他 UI；当前仅三份监督账本未提交，暂不合并 main。
- 10:08 UTC 接续｜沿用 `0de6c96` 和既有验证。evidence 限 15 轮，查 package 留下的成品记录。handoff_review 限 20 轮，查实机、撤修与冲突记录覆盖的版本。两人均只读，不重复测试。主代理仅调度、复核与记账。
- 10:09 UTC｜handoff_review 第 6 轮完成。产品 `de42bd3` 后两笔只改开发探针和契约。实机记录 runs/capture/unified/screens/candidate.audit、candidate.result.txt 和 candidate.descriptions.tsv 覆盖最终产品，含 F8/F9 改键。撤修记录均命中原错并恢复通过。已提交代码与 main 无冲突，主树原有 NOTES.md 未提交，日后整合文档前须保留这份记录。
- 10:09 UTC｜evidence 第 5 轮确认打包时六份产品文件对应候选版本。实机 manifestMatch 仅表示采样前后清单不变，尚未找到分支包内资源和成品契约结果。该代理继续至累计最多 30 轮，只补现有 JAR 未覆盖的核对。
- 10:11 UTC｜evidence 累计第 11 轮完成。只补现有 JAR 的 check_jar 与包内核对。192 个类、86 份资源与正式构建输出逐字节一致，四个界面类和两份语言文件与通过实机检查的版本一致，无测试内容、开发探针或重复条目。证据见 [成品核对](runs/capture/unified/package/artifact-audit.log)，同目录保留本机脚本 artifact-audit.py。
- 已完成｜本轮不重跑已有测试。分支有筛选构建、面板单测 3/3、源码及成品契约、隔离撤修与恢复和 288 组实机结果。全量单测与独立 GameTest 只有主树旧结果，不计入本分支。交接见 [HANDOFF.md](HANDOFF.md)。
- 后续｜无本任务待办。保留独立分支和工作树，不合并、不推送。主树 NOTES.md 的旧记录保持原样。

---

以下为 main@ba04f0a 的历史交接存档。本次任务的进度与待办见分隔线上方。

## 历史｜施法修复与 K 面板集成｜2026-12-28

- **完成**｜本地 main 已合入最新修复与 K 面板分支，保留两树。产品和测试止于 b306a65，5b708ee 补文档与验证命令。未推送，远端 main 仍为 e2b846a。最后仅记录验收与交接。
- **主树已验**｜JDK 21，Wrapper 构建和 129/129 单测通过，无失败、错误和跳过。独立 GameTest 106/106 全过并正常退出。源码、正式 JAR 契约及 9 份运行文件核对通过。成品 build/libs/mushoku_tensei_reborn-0.1.0.jar，SHA-256 为 17e9a2a8654ab4d103fcda8cd99dd01fbac2a255bc22fc0d989456820a0cec75。
- **主树已验**｜带检查的隔离客户端五种尺寸均过，与成品的 192 个游戏类一致，292 项常规输出未被改动。普通 runClient 只换游戏目录，加载模组和资源后正常退出。192 类和 86 项资源逐字节匹配主树构建输出，与候选包仅 20 项文本换行有别。
- **范围**｜本机证据在 runs/capture/merge-20261228/，候选测试目录已归档，临时合并工作树已撤除。未进个人存档，未测公网和外部光影。浓雾与燃烧领域协议为 2，联机两端一起更新。
- **后续**｜本任务无待办。主树分支与两条来源分支均干净。旧参考树的两份未提交交接记录保持原样。

### 本轮检查记录

- 起点｜已保存主树原有 06:33 记录。此前等待提交、暂不合并的安排已结束。原始 main 与远端 main 均为 e2b846a，两个目标分支均以它为基线。
- 预检｜fix/chant-mist-lance-bugs@440fa61 与 feature/k-panel-backdrop@89f677a 各自可无冲突合入，同时集成只冲突 NOTES 和 HANDOFF。较早的 fix/casting-progression-and-recasts@120754f 与 440fa61 的 src 树同为 ddf92112，后者多一组契约。旧工作树的未提交记录保持原样。
- 隔离合并一｜保留 06:33 记录及修复树的 dd49f47 门槛验证。施法源码与修复分支一致。
- 隔离合并二｜保留两树的进度、规则与回归，重写交接。仅 NOTES、HANDOFF 有冲突。源码契约通过，112 对中英文键。
- 复核｜逐档窗口、按次 UUID 与同步协议第 2 版、土枪单发扣魔及受阻退款代码已对照。正式包与服务端结果见上方。
- 复现｜隔离 913450f 通过 Wrapper 的 runClient 渲染真实面板，主树 runs/capture/merge-20261228/before 留有原图及 frames.tsv。4× 面板宽 308 时当前术可用宽度为 −4。三个缩放下，水弹转熟练度选火再回目录，详情还指向水弹，火系描述和图丢失。
- 已改｜标题按实测字宽分配，空间不足先保留当前术。学派切换和目录翻页共用当前条目，缩放过大时同步缩放控件、绘制和点击坐标。契约补查背景尺寸及成品。
- 已验证｜新增 PanelLayoutTest 3/3。dev/panel/check.gradle 驱动真实客户端打开主菜单，在五个逻辑尺寸检查标题、切页、点击、火系缩略图和说明，未进入世界。先通过，隔离树仅把 MagicPanel、PaperScreen 换回 913450f，源码契约报 3 处，客户端报三档火系缺图文、320×240 当前术消失、极窄点击失败。两命令均退出 1。按原字节恢复后两命令均退出 0，五个尺寸全部通过。检查文件哈希及结果见主树 runs/capture/merge-20261228/proof.log。
- 已取证｜中英文各 116 帧。2×、3×、4× 经熟练度页切火与目录直选火的面板逐像素相同，仍选中水弹。
- 已验证｜主树 runs/capture/merge-20261228/pictures.log。中英文合计 2,256 个控件边界与相交检查、36 个书名、48 组法术缩略图和当前术均通过。对照首版 K 背景树 branch1，同场景 35 个中文书页及两页背景无像素变化。
- 已更新｜原 D:/Skill/skills/merge-branch-runtime-repair 的技能说明、清单和提示已补合并前检查、界面例子与隔离撤修复验，quick_validate.py 通过。项目 AGENTS、README 已登记入口。
- 候选 b306a65｜构建、源码及 JAR 契约通过，27 份报告 129/129，独立 GameTest 106/106 通过并正常退出。空白测试服首次读取 server.properties 报文件不存在，随后已生成。主树重测时没有这条错误。
- 额外验证｜boundary-proof.log。只把标题起点改回旧逻辑，布局单测准确报期望 188 实为 300，恢复后 3/3。临时 JAR 缺星仪图、混入 PanelCheck 类均被契约拒绝，原 JAR 通过。
- 本机验证修正｜制作第二份临时 JAR 时先因找不到探针类中断，这次未算检出。定位为同一项目缓存切回 classes 时清理了探针输出。补编后重做污染测试，命中目标断言。通过 Wrapper 的 --project-cache-dir .gradle/panelCheck 隔离，再切回 classes 时 288 项正式输出不变，探针保留，见 cache-flag-back-result.log。项目和技能说明同步。
- 已合入｜本地 main 从 663a598 快进到 5b708ee。c87b534 合入 440fa61，913450f 合入 89f677a，b306a65 修正界面。5b708ee 的树 7c24029b 与合入前预检相同。无未解决冲突，未推送。
- 主树验收｜见 main-build.log、main-server.log、main-source.log、main-jar.log、main-audit.log、main-panel.log、main-plain.log、output-isolation.log 和 final-check.log。

## 历史｜K 面板按钮、标签与排布｜2026-12-28

- 06:38 UTC｜用户指定接续原树 feature/k-panel-backdrop@38abddf，改造 K 面板两页的按钮、标签和布局，体现作品世界观。基线干净，main@e2b846a 不动。主代理只调度、复核、记账，不合并。
- 06:47 UTC｜Layout 完成 K 面板专用 academyStyle 按钮、研习目录／熟练度档案页签、学派索引／阶位签标签与两页重排。仅 PaperButton 增加默认关闭的 K 面板配色入口，PrimerScreen 保持原配色。中文、英文语言键已补齐。`compileJava --offline` 和 `git diff --check` 通过，未重复旧的全量测试，待 QA 做局部红绿检查。
- 07:00 UTC｜Panel QA 完成局部静态契约。先修正草稿中 `textbooks` 先用后定义的入口错误，新增 academyStyle 只由 MagicPanel 启用、书页保持默认样式、K 面板描述和缩略图入口、双语新标签、六本中文书名精确值检查。当前修复通过 `runs/capture/k-validation/qa-panel/green-final-after-restore.log`；临时撤回 5ad1e00 后按 `red-final-after-revert.log` 报 15 项缺失，再恢复通过。额外把 PaperScreen 全局样式强开，`shared-style-red.log` 报 2 项并恢复。未改正式源文件，未重复历史构建、单测、独立服或画面对照。

- 06:42 UTC｜主代理接续监督：已派 Layout 与 Ornament 两代理，均限制 90 轮以内；Layout 负责两页按钮、标签、排布实现，Ornament 负责独立美术/语言审查，保留描述、模块与缩略图。待二者回报后再派 Panel QA，避免重复旧验证。
- 06:44 UTC｜Ornament 第 3 轮｜审查 astrolabe 主色为 #e0f1eb / #20263f / #ad9e7a，建议 K 专用控件使用深靛 #20263f 或 #2e364d、黄铜 #ad9e7a、选中高光 #f0d58a、正文 #e9ddc1；与背景对比度分别约 11.04、5.64、10.34，保留 PaperButton/书页原样。建议新增“研习目录／熟练度档案／学派索引／阶位签”标签只用于 K 面板，描述键和像素缩略图不动。英文短标签建议 Spell Index／Mastery Ledger／Schools／Ranks，避免窄屏滚动。
- 06:45 UTC｜Ornament 第 3 轮完成配色与标签审查：建议 K 专用深靛 #20263f、黄铜 #ad9e7a、选中高光 #f0d58a、正文 #e9ddc1；不改描述键、缩略图或书页。Layout 已确认 PaperButton 共用风险，准备默认关闭的 academyStyle。
- 06:48 UTC｜Layout 提交 5ad1e00：K 面板两页按钮、标签、排布改为研习册风格，academyStyle 只在 MagicPanel 开启，书页默认不变；compileJava、JSON 与 diff 检查通过。已派 Panel QA（≤90 轮）做新范围局部审查并新增红绿静态检查，不重复旧全量验证。

## K 面板背景与六本书名｜2026-12-28

- **首轮完成**｜K 专属背景和六个中文书名已完成，首轮产品提交止于 fc212d4。首包常规三档和新包极窄场景均通过，沿用原布局。分支 feature/k-panel-backdrop 独立保留，未合并、未推送。首轮只读冲突预检记录见本树 runs/capture/k-validation/final-preflight.log。

### 本轮 K 面板代理记录（新在前）

- 监督归档｜基线 main@e2b846a，游戏改动只涉及 MagicPanel.java、astrolabe.png 和 zh_cn.json。增量沿用首包 125 项单测、102 项独立服、两套契约与三档 107 对帧，未重跑。最终分支只读预检由 B b_pack 记录两端提交、涉及路径和结果，不执行合并。
- C c_narrow 第 15 轮完成｜runs/visual-check/branchNarrow/narrow-check.log 和 captures/2x-narrow-bg.png 对应新包 d6abe9ca…。隔离客户端单次取图，退出 0。300×480 强制 Unicode 2×，背景内 124,752 和外侧 19,248 个物理像素全部匹配，含右邻 5,424 个。仅验背景，原有极窄窗口的前景排版未改。
- C c_narrow 第 13 轮｜核实新包 191 类、86 份资源，单独加载探针，不进个人存档。
- B b_pack 累计第 7 轮暂结｜fc212d4 的 jar、delta 日志在 runs/capture/k-validation/fc212d4/。增量仅执行 compileJava 和 jar，成品 SHA-256 d6abe9ca9207a006cdfd5a2a053bf2fecad95b43bb7234d5b8f908d1f6c216bc。278 个文件仅 MagicPanel.class 变化，字节码差异限 drawPaper。放行 C 补极窄实机。
- A a_crop 第 6 轮完成｜保留上任草稿，仅提交 fc212d4。runs/capture/k-art/crop-check/green.log 的方法级检查 124,476 组尺寸零失败，1,309 种常规尺寸的绘制参数与首版相同。极窄 138×226 的左右块改为 129+9，修正原先向右越界 7 个逻辑像素。
- C c_narrow 第 4 轮｜首版对比图为 runs/visual-check/branch1/compare.png，自上而下为新 K、旧 K 和水书。上次没有极窄空底图，只准备新增单场景。
- B b_pack 第 3 轮｜首包和存档一致，无在跑的打包或游戏。A a_crop 第 3 轮核实已留旧裁切 baseline.log、red.log，复用旧证据。
- 06:26 UTC 监督接续｜旧代理已停止。沿用原树 aa30a1c 和三份监督文档、MagicPanel 草稿。用户要求不重复已完成的测试。A a_crop ≤24 轮收尾裁切，B b_pack ≤30 轮只做增量成品与最终预检，C c_narrow ≤35 轮只补极窄场景。主代理只调度、复核与记账。
- 06:22 UTC 调度｜A a_review 累计 ≤38 轮只修背景裁切并先复现再验证。B b_finish 累计 ≤35 轮按新版本隔离日志，等放行。C c_finish 首段累计 ≤28 轮评估补采，先保留 branch1 证据。
- C c_finish 第 22 轮｜branch1 的 samples.log、samples.txt 核实首包实机抽样。旧 K 与水书主色均为 #e9ddc1，新底 #e0f1eb。三档框线连续，小屏土砦星盘区正文／次要字对比 7.029／4.673。
- A a_review 累计第 14 轮｜源码和 NeoForge 字节码复核，实窗 300×480 强制 Unicode 2× 可到逻辑宽 150，背景面板宽 138，右块宽 −7，左块超出面板。原版固定前景本就放不下，保持不改，仅修本轮新增的背景问题。
- C c_finish 第 15 轮｜图像工具在本会话仅返回占位符，不能算肉眼看过原图。已请 C 按实际能力补充对照，原 PNG 可直接查看。
- A a_review 第 11 轮结束｜常规逻辑尺寸从 320×240 起，四块绘制原比例衔接，离线核查 1,309 种面板宽高；极小窗口强制 Unicode 未验。绘制脚本及参考资料在 runs/capture/k-art，贴图与提交相符。
- C c_finish 第 10 轮｜branch1 隔离客户端退出 0。compare.log 核实 2×、3×、4× 共 107 对帧，66 个前景、6 个空底、35 个书页、18 次书名、24 组法术图全部符合预期。正文与次要字抽样最低对比度 6.959 和 4.673。
- B b_finish 第 8 轮结束｜正式包相对 main 仅改 K 面板绘制类、背景贴图与中文名，另 20 项仅构建换行差异。源文件只涉及三条产品路径，英文、八张法术图、纸面、书签、属性图和六封面保持一致。
- B b_finish 第 5 轮｜main@e2b846a 干净且为 aa30a1c 祖先，预检树 36c7b016… 与功能树一致。branch1/identity.txt 与 audit.log 的 0f28c105… 一致，191 类、86 资源。隔离独立服首次生成 server.properties，未影响测试。
- A a_review 第 4 轮｜核实仅 MagicPanel 背景、astrolabe.png 与六个中文书名有产品差异，八张像素图、共享 PaperScreen、书页与交互未动。继续查视觉边界。
- B b_finish 第 2 轮｜runs/capture/k-validation/game.log 与 runs/gameTestServer/logs/latest.log 证实 102/102，通过后于 06:13:21 UTC 存盘退出，未重复启动。
- C c_finish 第 3 轮｜发现仅有 main1，未留新版截图或在跑客户端。开始 branch1 首轮采图，沿用已核实的正式包和隔离探针。
- 06:16 UTC 监督接续｜旧代理均已停止，沿用原树 aa30a1c 和未提交的三份监督记录。上轮 A 结束于 23 轮，B、C 末次回报分别第 12、20 轮。接班 A a_review ≤24 轮独立复审，B b_finish ≤30 轮核验成品、独立服及冲突，C c_finish ≤40 轮核对三档实机画面。主代理仅调度、核证、记账，不改 main。
- C c_compare 第 20 轮｜compare.py、sheet.py 与 calibration.log 备妥，含全图、裁切接缝与书名字形校验。06:12 UTC 放行新客户端。
- B b_release 第 12 轮｜ready.log 成品对账通过，单测 XML 125/125 无跳过，源码、JAR 契约及构建成功。独立 GameTest 进行中。
- A a_backdrop 第 23 轮结束｜已交付 aa30a1c、原始贴图与合成预览。git diff --check 通过。已核 runs/visual-check/calibration.log 的 9 次模拟差异与基线。
- B 验收起步｜runs/capture/k-validation/source.log 源码契约通过，build.log 的 test、build 在 19 秒成功。待 JAR 及游戏验收。
- A a_backdrop 第 20 轮｜aa30a1c 只改 MagicPanel 的专属背景入口、资源引用，新增 astrolabe.png（494×232，20,081 字节）。runs/capture/k-art/review.log 为合成预检，1,309 种常用尺寸保留星盘，正文与次要字最低对比 6.96／4.67。首稿次要字 4.45 已调整。
- 监督审核｜与 main 逐行核对产品改动，原面板布局和内容未动，drawPaper 分四块按原像素绘制，裁去页签右侧与标题下方的素底。06:11 UTC 放行 B 运行 Wrapper、独立服和成品审计。
- A a_backdrop 第 13 轮｜首稿 runs/capture/k-art/astrolabe.png 已落盘，四角素边，金线靛框与浅玉星盘。接线前先对照基线内容与尺寸。
- C c_compare 第 11 轮｜基线校准拆为 66 个 K 前景、6 个空底和 35 个书页，24 个法术样本按贴图透明度校验。9/9 个模拟差异均检出。原深墨／次要字最低对比 8.47／4.59。新包未启动。
- A a_backdrop 第 11 轮｜核对无缩放绘制接口，拟用单张 494×232 像素星仪贴图，按可用宽高校正裁切并复核原字号与颜色的对比度。
- B b_release 第 7 轮暂结｜runs/capture/k-validation/books-preflight.log 复核书名逐字节差异、原有画图与 263a122 预检。已补产品范围和成品检查，本次未启动 Gradle。等 A 提交。
- C c_compare 第 6 轮｜三档 107 张基线齐全，目录与练习空底像素相同，屏幕外背景随原版菜单滚动。需单独处理半透明图标，成品后另做目视。
- B b_release 第 4 轮｜复核 263a122 的文本只删六处“属性”。在本机完善源码保护范围与包核对。
- A a_backdrop 第 6 轮｜已查 2×／4× 的前景留白，拟在 MagicPanel.drawPaper 中以原比例裁切图案，不改公用界面。
- 06:04 UTC 监督接续｜新会话无在跑旧代理。main@e2b846a 干净，功能树 263a122 仅三份监督文档未提交。前任 A 已报 14 轮，B 24 轮，C 20 轮。核对书名六项逐字差异、107 帧基线、前任参考资料和本地验收入口后沿用原树，不重复开树、改名、采基线。
- 接班分工｜A a_backdrop ≤58 轮负责原创背景和局部复核，B b_release ≤46 轮负责成品、构建、独立服及只读冲突检查，C c_compare ≤54 轮负责隔离客户端和画面对照。主代理仅调度、审查和记账，三人均须回报轮次。
- C visual_check 第 20 轮｜runs/visual-check/main1 基线客户端正常退出。identity.txt 核对 191 类与 85 资源，隔离探针不入包。captures/frames.tsv 记载 107 帧，3 档下六书物品名和标题 18 次一致。
- A backdrop 第 14 轮｜核对 Iron’s Spells ’n Spellbooks 铭文台像素压边和 Path of Exile 官网天赋树轨道分组，准备原创深靛金框、浅玉星仪纹理。
- B books_check 第 24 轮暂结｜runs/capture/k-validation/accept.py 已备好。A 提交后等主代理放行，剩 41 轮。
- B books_check 第 22 轮｜runs/capture/k-validation/books.log 初验 107 对语言键、8 张法术图、书纸、书签、属性图和六封面，除六处书名与其他文本换行外一致。263a122 冲突预检通过，待背景后复检。
- C visual_check 第 15 轮｜主树 04364f5 至 e2b846a 的 src/main 一致，JAR 7f822143… 可作基线。拟同为 1280×960 分 2×、3×、4×，含 320×240 逻辑尺寸，单采空白背景比较前景。
- B books_check 第 17 轮｜新树 classes prepareClientRun 成功，runs/capture/k-validation/prepare.log 已落盘。C 已获 runs/visual-check/client-cp.txt，112 路径均存在。待最终包对账。
- B 已提交 263a122｜监督复核仅六个物品中文名各删除“属性”，无其他文本改动。
- A backdrop 第 7 轮｜MagicPanel.drawPaper 复用水书 paper.png 左侧 40×32。拟仅换此入口背景，使用浅色玉石、深色金边和星仪纹，保留深色原字，正核对公开设计资料。
- C visual_check 第 6 轮｜旧图缺少部分页面，准备在隔离客户端分别加载基线和新版正式内容，使用同组法术、控件及两档 GUI 缩放取图，不读个人存档。
- B books_check 第 7 轮｜六本物品显示名由书页共用，只有 zh_cn.json 的六项需要改，称号和其他“属性”不动。准备新树客户端运行参数。
- B books_check 第 2 轮｜已开工作树并核对两端同为 e2b846a，初始干净。接着核对六本中文名称与客户端准备。
- 05:53 UTC 分工｜A backdrop ≤70 轮负责背景，B books_check ≤65 轮负责开树、书名和交付验收，C visual_check ≤75 轮负责客户端对照。主代理只指挥、复核和记账，接续累计轮次，均不得超过 90 轮。

## 历史 · 施法修复监督｜2026-12-28

- **当时范围**｜交付树 `D:/Develop/mushoku-task-bugfix-20261228`，分支 `fix/chant-mist-lance-bugs`，基线 `main@e2b846a`。禁止合并或推送。
- **已实现**｜e5d4657 收齐逐档门槛、重复施法及单段土枪，`src`、构建配置与 120754f 相同。已有正式包归集至本树 `build/libs/`。同版验收与双片雾实机证据已核实，隔离定向撤修和恢复已完成。
- **已完成**｜A 的客户端实例与土枪提示契约已写入 `tests/contracts.py`。修复树检查通过，隔离旧版检查按预期报出 5 项缺口，再恢复后通过。证据为 `runs/bugfix-proof/contracts-red-new.log` 和 `contracts-green-new.log`。
- **已完成**｜最终分支 `01dcd9d` 干净。与 `main` 的合并基点为 `e2b846a`，`git merge-tree --write-tree` 无冲突，`git diff --check` 通过。未合并 main。

### 代理进度（新在前）

- A consolidate 完成｜客户端检查限定在单条同步消息的接收方法，允许世界卸载和玩家离开时整组清理，避免误报。`contracts-red-new.log` 在 e2b846a 旧版触发浓雾、火环和中英文土枪提示共 5 项，恢复树 `contracts-green-new.log` 全部通过。
- B regress 第 17 轮完成｜runs/bugfix-proof/summary.log 及 red-server.log、restored-server.log。只执行 9 项，撤修 9 项均在目标断言失败，恢复 9/9 通过。两次测试源码和测试类相同，隔离副本还原，服务器已保存退出。
- A consolidate 第 19 轮｜开始补客户端实例标识和旧提示的契约。服务端已有覆盖，客户端错误复用施法者标识仍有可能令同一人后续效果覆盖前者。
- C evidence 第 15 轮完成｜runs/gate-proof/red-{count-ctor,prerequisite,hud}.log 分别检出未解锁就计次、降级后跳档、构造器和 HUD 双窗。恢复后 restored.log 4/4，正式类和测试字节码与同版全验一致。
- A consolidate 第 16 轮｜已将同版 JAR 归集到本树 build/libs，源和目标 SHA-256 一致。浓雾实机图与结果原样归集到 runs/bugfix-proof-client。现有独立服检查无法拦客户端按人覆盖或一次误删全部，A 续接 tests/contracts.py 补轻量检查和隔离对照，累计 ≤60 轮。
- B regress 第 12 轮｜隔离撤修命中 9/9。实证包括土枪第 20 步再扣魔及自动档连发、雾和火环被替换及后来旁观缺失、两种云彼此顶替及跨维度消失。详见 runs/bugfix-proof/red-server.log，待还原。
- A consolidate 第 11 轮｜e5d4657 与 120754f 仅三份账本不同。src 整树 ddf92112（main 9a49bd3f、test 7ae65b39、gameTest 2a1f7776）。逐档全 tick 测试、同人五片雾和土枪单次覆盖原草稿。合并预检无冲突。请 A 归集既有正式包与实机对照，审查客户端检查缺口。
- C evidence 第 9 轮｜120754f 单测 126/126、独立服 106/106、JAR 1568762a…，原树 runs/mist-proof/evidence.log 记录同一生存玩家相距 40 格两次按 R，100→80→60，1331、1555 tick 生成，1731、1955 tick 独立到期。实机像素对照、双端退出、411 份验收文件未变均有记录，未再启动。
- C evidence 第 6 轮｜06:40 实际失败为 6 处未达截短门槛就尝试无咏唱、1 处土枪仍预期四格。120754f 对应调整并保留未达标不扣魔断言。dd49f47 的 3 处断言已做红绿，另准 C 在 runs/gate-proof 补新增降级、记次与 HUD 风险的隔离检查，累计 ≤55 轮。
- B regress 第 6 轮｜拟在隔离副本选 9 项 GameTest，仅撤回多实例与土枪修复。旧版雾、火环保留新测试要求的读取接口，检查须实际触发原行为。
- A consolidate 第 5 轮｜714470b 保存八份既有草稿，9af3ad1 已登记改判。草稿仍有下调前段可绕过、雾协议与土枪中英文未更新风险，正同 120754f 比较。
- 06:44 UTC｜A consolidate ≤50 轮保留草稿，复用同基线 120754f 的完整修复、规则、说明与回归。B regress ≤80 轮仅在 runs/bugfix-proof 隔离补多实例与土枪的撤修、恢复。C evidence ≤48 轮只查上轮失败、可复用证据及实机收尾。主代理只调度、复核与记账。
- 06:43 UTC｜已无旧代理在跑。当前树有 dd49f47 和 8 份未提交的实现与文档草稿。发现同基线 D:/Develop/mushoku-fix-recasts@120754f 另有完整修复和验收。保留旧树及其未提交记录。原主树只有 NOTES 未提交，原样保留。
- 接手｜mastery_gate 已提交 dd49f47，撤回门槛后三项断言失败，恢复通过。mist_instances、lance_hold 交接时未提交。runs/deep-mist-green.log 实为 7 项失败，不能按文件名记为通过。
## 属性咏唱监督｜2026-12-28

- **已完成**｜本地 main 在 04364f5 合入最后的游戏改动，在 89e0612 无冲突合入 feature/chant-mastery@354a35d 的两份回归检查，未推送。原功能树保留。正式包与全验版本一致，增量验证已过，本机防重 19/19。04 已退出，未开 05。无待合入、在跑或待复验事项。

### 本轮各代理记录（新在前）

- 监督结项｜已核实功能树为主树祖先，两树仅监督文档和计划勾选有别。04364f5 通过 125 项单测、102 项独立服测试、构建和两套契约。正式包 19 组时间与 CD、神级两项禁用、12,642 个松键判定均符合设定。89e0612 只增补回归检查。04 的 26 场判定通过，后续土砦与凝雨修复仅做自动化验证，未重跑双端。
- B b_finish 第 14 轮完成｜同一套模拟检查换回旧入口，第二次相同输入再次调用构建和独立服，恢复最终入口后 19/19。见主树 runs/capture/chant-integration/guard-regression-old-052205.log 和 guard-regression-restored-052219.log。只读复查分别复用 89e0612 增量、04364f5 全验。以上脚本、日志仅本机保留。
- B b_finish 第 11 轮｜主树 runs/capture/chant-integration/guard-regression-final-052057.log 固定三份脚本的 SHA-256。原 12 项加 7 项模拟共 19/19，覆盖缺单测、缺增量结论、只预览变更、进程失败、拦截自动重试、主动重试和复用。只补本机模拟脚本，未重跑 Gradle 或游戏。待复核旧入口对照。
- A a_delivery 第 5 轮复核后完成｜主树 runs/capture/chant-dual-04/hud-detail.png 的七组进度条逐像素匹配实机原图放大。该轮至今进度条、施法档位与指令源码不变。新测试档水弹完整 20 后紫框 5–9 tick、金框 40–44 tick，按满 100 tick 走完整。未启动游戏。
- B b_finish 第 5 轮｜主树 python -B runs/capture/chant-integration/resume_check.py feature/chant-mastery 只读检查退出 0，分列 89e0612 的定向验证和 04364f5 的全验。仅监督记录有变更时未重跑。正在核对最终脚本的隔离模拟。
- 05:18 UTC 接续｜旧代理均已停止。原树 354a35d 干净且已是 main@89e0612 祖先，无冲突。主树仅上轮 NOTES、HANDOFF 未提交，保留。B b_finish ≤40 轮核对最终本机防重脚本，A a_delivery ≤22 轮复核试玩指令和 04 原图。主代理只调度、复核和记账，不重做已验项目。
- 上轮 B b_guard 交接｜主树 runs/capture/chant-integration/guard-regression-red.log 复现原入口同输入模拟调用两轮构建和独立服，guard-regression-check.log 12 项模拟通过。accept.ps1、resume_check.py 最后写入 05:16:03 UTC，晚于该日志，待确认最终文件。
- C c_merge 第 21 轮完成｜主树 runs/capture/chant-integration/main-89e0612-{jar,gameTestClasses,delta}.log。源码和正式包契约通过，增量仅 compileGameTestJava 实际执行。测试类 f60c7c6f… 与 A 的对照版一致，注册与遍历接线经 javap 核实。191 正式类、85 资源匹配原 JAR。未重复构建、单测、独立服或双端。
- B b_guard 第 19 轮｜增量日志缺件时返回 INCOMPLETE，落盘后复用 89e0612 定向结果并另列 04364f5 全验成绩。待隔离模拟并发、失败和变更。
- C c_merge 第 14 轮｜本地 main@89e0612 双亲 7fe71ab 和 354a35d，预检和合并的树同为 3c0e0f5e，仅合入 tests/contracts.py、CumulonimbusGameTests.java，无冲突。增量验证进行中。
- B b_guard 第 12 轮｜已对齐 C 的主树增量证据命名。防重入口需保留单测、独立服原始记录和增量覆盖范围，避免误报为新全验。
- A a_storm 第 9 轮完成｜原树 354a35d 只增补 CumulonimbusGameTests，新增精确衰减断言。最终测试类 F60C7C6F… 见原树 runs/chant-qa/storm-proof/final-{red,restored}.log。只退回 formationAge，豪雷、雷光各三档均在取消后 0.5 tick 增雨，恢复后 6/6 通过。未另跑整服。
- C c_merge 第 6 轮｜04364f5、7111468 和原功能树的 src/main 内容相同，JAR 7f822143… 与已有审计一致。七阶、八术、属性成长、迁移、权限、键鼠和重登已对照。增量只涉及两个检查文件，拟合并后用 --jar 核源码与成品，编译 GameTest 并和 A 的目标类比对。
- A a_storm 第 4 轮｜原树 storm-proof/red.log 记录 6 组取消后半 tick 增雨错误，green.log 恢复后 6/6。上轮最后一次改动晚于这份字节码，A 正按提交版本核对。
- B b_guard 第 4 轮｜核实了 HUD 新旧版对照及旧入口无防重。中断时防重草稿还缺并发保护，需区分失败、缺件和新增输入。
- 05:09 UTC 接续｜前一轮代理均已停止。主树 main@7111468 有 NOTES 四行进展，原树 feature/chant-mastery@1585316 有未提交的凝雨 GameTest，均保留。A a_storm ≤32 轮核实撤修和还原并提交凝雨测试，B b_guard ≤55 轮接续本地防重脚本与模拟验证，C c_merge ≤56 轮核对需求和覆盖后按增量集成。主代理仅调度、复核、记账。
- B integration 第 15–17 轮｜04 的 hud_pixels.py 改为按 GUI 缩放取宝石色芯。换回旧版退出 1，原两处误报重现。恢复后 100 张原图通过，模拟整块错色、空录制均能拒绝。证据 runs/capture/chant-dual-04/hud-regression-{red,green}.log，仅本机取证工具。接续防重脚本。
- C footing 第 16 轮完成｜原树 1585316 仅补 tests/contracts.py。隔离保留新检查，换回 df79922 报显示接线与同材质两项错误，换回 4b6c28a 只报后者。独立撤销脚底显示、同材质避重各命中一项，恢复和纯排版变化都通过。证据为原树 runs/chant-qa/footing-contract-*.log。
- A storm 第 9 轮｜JUnit 标准类路径不含游戏运行时，首次尝试无法编译，不算检出。改用 GameTest 共用的快照检查，临时隔离运行，待原问题触发断言。
- B integration 第 8 轮｜3fb466d 与 3d851b9 的文件树均为 c2547f48，确有一次同内容重复验收。其余几个合入点源码有差异。已委托 B 给本地临时验收入口加防重检查，并用隔离用例证明会拦同输入重跑、放行变更。不触发真实构建。
- B integration 接续｜04 的 HUD 脚本用左端宝石单个像素作判断，出现两次误报。请 B 在本机隔离脚本修正并以原图、错误色和缺样本做对照，保留旧证据。不改游戏，不启动双端。
- B integration 第 4 轮｜主树 main-04364f5-primary-audit.log、main-04364f5-timing.log 核实全部 50 个分支路径、191 类、85 资源、107 对翻译、19 组时间、两项禁用和 12,642 次松键判定。主树交付与 04 的键鼠、重登、旁观及 2×/3× 验收均有记录，已核销计划末项。旧临时脚本手动调用会强制重建，无后台循环。
- A storm / C footing 第 4 轮｜A 获准用原树跑定向 JUnit，在独立服之前检查取消时钟。C 用隔离副本做土砦显示接线的源码契约检查，不占用 Gradle。
- 05:02 UTC 接续｜旧代理均已停止。A storm ≤48 轮查两术凝雨，C footing ≤42 轮查土砦旁观，保留检查、临时撤掉相应修复、确认目标断言失败再恢复复验。C 先用原功能树 Gradle，A 随后。B integration ≤52 轮核实主树现有证据与防止重复验收，再按实际增量合入。主代理只指挥、复核和记账。
- 旧 B 已完成｜04364f5 双亲 ca087a8 和 c5b2441，两树初始干净，仅两份监督文档不同。主树 runs/capture/chant-integration/main-04364f5-* 已有源码和 JAR 契约、构建、125/125 单测、9 份运行参数、102/102 独立 GameTest，04:59:37 UTC 正常退出。未发现持续运行的检查进程。旧交接未写回完成状态。
- 证据分界｜主树 JAR 7f8221433e2da34f86bdd54daa9c5e69640bada71a095d6905e1dc3ac57d4d82。04 仅对应 e7e7fca8…，此前三帧下沉是实测发现，后续显示和云雨修复有自动回归，未重跑整套双端。
- A timing 第 23 轮已结束｜原树 c5b2441 含两术 10/14 tick 中断的凝雨回归和成功后正式雨区断言。git diff --check 通过，交 B 汇总。A/C 未跑 Gradle 或实机。
- A timing 第 18 轮｜StormView、ClientStorm、StormRenderTypes 同步凝雨与云盘的范围、停帧及衰减。已复核起手半径和着色器裁剪，补一条短档快照 GameTest，随 B 的交付验收执行。
- C footing 第 16 轮已结束｜6dce3fa 在新增显示帧仅补绘还没到达的墙块，同位置同材质跳过。与 4b6c28a 一并交 B 验收。没有启动双端。
- C footing 第 11 轮｜原树 4b6c28a 将虚拟墙显示从收到完成包后的第一个完整 tick 起计，真实墙接到插值最后一帧。按 04 的 3.154297、4.881603、4.957970 格补回归。diff --check 通过，单测待 B 统一跑。未改原版采光，抬升中仍可能短暂变暗。
- A timing 第 13 轮｜雷光球状云心起手即按云幅生成，电火花每 4 tick 尝试，短档无额外固定长延迟。凝雨修复进行中。
- A timing 第 10 轮｜豪雷 400/160/10、雷光 600/240/14 tick 按默认档归一，命中提前窗直接成云。已定位短档中断后凝雨继续变浓及凝雨早于云缘扩张的问题，限修凝雨与云盘同步，保留发动后时序。
- C footing 第 6 轮｜土砦完整 240、截短 100 均在 80 tick 升完，无咏唱 8 tick 升完，短窗成功前跳到终帧。04 第 25 场在客户端 tick 4633 末收到完成包，4634 才首次绘制，拟按首绘与插值末帧补足显示，不动两 tick 碰撞。
- B integration 第 8 轮暂结｜04 hud_pixels-04.log 两处单点色差位于左端宝石，原图宝石芯仍各有 41/48、42/48 像素正确，100 个样本未见数字、走条或位置错误。04 已覆盖键盘、重绑鼠标、重登、旁观、2× 第一和 3× 第三人称，保留截图，不重跑。
- A timing 第 7 轮｜豪雷、雷光的云心与云盘已按各档时长变化。成功发动时另起时钟，排查取消时凝雨变化。
- B integration 第 2 轮｜原功能树由 7750bca 快进到 main@df79922，差异仅三份监督文档。A timing、C footing 已分工在同一树审查。验收由 B 汇总，不在两树重复跑。
- 接续分工｜A timing ≤52 轮，查各档云雨和雷光衔接，有确证再修。C footing ≤42 轮，按第 25 场现有数据收尾土砦，核对档位。B integration ≤50 轮，用原证据核对 HUD 差异、快进原树、统筹最后一次必要验收与合并。主代理只调度、审查结果与记账。
- 04:50 UTC 接续｜旧代理均已停止，主树、D:/Develop/mushoku-task-chant 两树起点干净，差异仅两份监督文档。04 的 driver-run.log、probe-04.log 与 trace_check-04.log 确认第 25 场旁观渲染有 3 帧异常，服务端 79/79 方块，未发现 05 进程或目录。此前“准备 05”均已作废。
- B b_verify04 第 17 轮｜04 第 19–22、25 场零粉像素时确有完整轮廓，按低于墙顶的旧位置采光导致约 2–4 tick 亮度骤降。第 25 场还见模型下跳约 44 像素再恢复，尾帧低约 2 像素。C 评估局部采光修正，B 备 05。

- C c_review 第 19 轮｜04 TRACE 25 的 t=4635 首帧，完成包已到，真实墙仍为空气。两 tick 衔接过早结束，生物脚底掉到 3.154 格，19 ms 后恢复。t=4640 真实墙已到，末帧插值低 0.118、0.042 格。放行原树最小显示修复与回归，累计限 72 轮。
- B b_verify04 第 12 轮｜probe-04.log 26/26 场通过，640 张原图、两端各 18 份抬升包和重登已核。trace_check-04.log 806 帧里第 25 场有 3 帧异常。19–22 组像素仍须核对。累计限 75 轮，准备 05，须待新包。

- 04:44:23 UTC｜runs/capture/chant-dual-04/driver-run.log 记载施法端、重登、旁观端和专服退出码均为 0，末尾 success。server-run.log 记录所有维度存盘完成。按现存证据继续，无需重复启动。

- C c_review 第 12 轮｜04 第 19 场落块后的三个取样帧原插值脚高约 1.43、2.51、4.14 格，实际绘制均在 5 格，矩阵恢复残差为 0。水弹跨档和吹雪 8/40、HUD、K 面板、书页、按键、碰撞与同步复审通过。

- A a_close 第 7 轮暂结｜7750bca 已是主树祖先，差异仅两份监督文档。两树 124/124、101/101、构建、源码和正式包契约均有日志。9 份运行参数、协议与权限、主包哈希及 12,642 次判定已核对。待放行。
- C c_review 第 6 轮｜七阶 19 组、两禁用、8 术、三段按系、迁移、九系指令、施法禁改和特殊术退款初审通过。继续核对显示。
- B b_verify04 第 6 轮｜04 施法端已完成 17 组水术并退出 0，04:42:36 UTC 启动重登。键盘 9/10、重绑鼠标 44/45 tick 对应魔力 96/96/95/95，截短练习 3/3/4/4。两种缩放的 59 帧倒计时、走条和位置通过，两处像素色差待核。

- 04:41 UTC 接续｜原代理已停止。接班 A a_close ≤50 轮核对两树与最后一项合入，B b_verify04 ≤48 轮跟进第四轮及整理实机证据，C c_review ≤32 轮独立复审。主代理只指挥、核证与记账。沿用原树、分支、未提交的监督记录及实测进程。
- 04 驱动｜复核 identity.log 仍为主树 e7e7fca8…，190 类、85 份资源一致。driver-run.log 显示旁观端 04:40:24、施法端 04:41:15 UTC 就绪。开测后 authority.log 已见水系截短从 19 到 20。

- B b_dual 第 25 轮｜04 首次施法端入服等待 25 秒超时，未开始施法，三进程均退出。现场在 04/join-timeout。仅隔离驱动将等待时间改到 90 秒，于 04:39:18 UTC 以新测试世界重启，main@36bcdc2 仅增监督记录，仍用同一 JAR。

- B b_dual 第 19 轮｜04 旁观端 04:36:25 UTC 已就绪。用 03 原图校准识别宝石色、倒计时和白色走条，2× / 3× 布局待 04 实测。

- B b_dual 第 13 轮｜04 于 04:35:13 UTC 启动。runs/capture/chant-dual-04/identity.log 核实 main@5740973 新包全部 190 类和 85 份资源一致，取证三类仅在隔离目录。127.0.0.1:25595 已就绪，勿重复启动。

- A a_integrate 第 13 轮暂结｜主树 runs/capture/chant-integration/main-5740973-* 全验通过。9 份运行参数、44 处功能文件、190 类、85 资源和 107 对翻译已核。两树成品仅 21 项文本的换行有别。
- 新主树正式包｜build/libs/mushoku_tensei_reborn-0.1.0.jar，SHA-256 e7e7fca80beb23aea5e9ea49e2fe9db6f5ade2ec6d340dff70ffb7eceb82943d。成品按原设定核对 19 组时间、两禁用、12,642 次松键判定无误。

- A a_integrate 第 10 轮｜7750bca 通过 124/124 单测、101/101 独立服、构建与两套契约，190 个类、85 份资源一致。合并 5740973 双亲 8b917d0、7750bca，树 71d6dc29 与预检相同。主树 13 项强制重建和两套契约过，独立服及对账待报。

- C c_visual 第 15 轮暂结｜功能树 7750bca 仅改 ClientFortress、FortressFooting 及对应测试。原 2 tick 碰撞不变，校正远端生物显示至第 6 tick 末。源码契约通过。

- C c_visual 第 11 轮｜原树 runs/chant-qa/footing-test.log 5/5 定向测试通过。覆盖 03 实测高度、快慢抬升、落块后六 tick 插值、低顶、拱顶及多列边缘。正做提交前检查。

- B b_dual 第 9 轮暂结｜04 独立断言与脚本语法检查通过。待主树新包重编并比对，用实际绘制脚底和同期服务端数据复验。

- C c_visual 第 6 轮｜原草稿已接事件，离线 compileJava 通过。正在检查可取消事件、低顶、拱顶与落块后插值。
- B b_dual 第 6 轮｜04 保留与 03 一致的 26 场和机位，驱动增加绘制脚底、同列墙顶及矩阵采样，尚未重编启动。
- A a_integrate 第 4 轮暂结｜现有包复跑 audit.py、VerifyTiming，9 份运行参数、七阶时间和 12,642 次松键判定通过。新版待验。

- 04:26 UTC 接续｜旧三代理均已停止。main@4ee7043 留有上轮 NOTES 进展和历史标题整理。feature/chant-mastery@56e298c 留有 ClientFortress 修改和未跟踪的 FortressFooting。保留全部草稿。03 已退出，04 仅预编译。
- 本轮代理｜C c_visual ≤48 轮接续显示修复与定向测试。A a_integrate ≤62 轮负责两树验收、合入及末项核销。B b_dual ≤68 轮复用 04，等新主树 JAR。主代理仅统筹、复核和记账。

- C audit 第 27 轮｜原树已写 FortressFooting，按同列抬升高度和插值后的生物包围盒校正画面，排除拱顶，检查低顶和落块后支撑。待接入、单测。

- B dual 约第 21 轮｜04 的 127.0.0.1:25595 隔离脚本及渲染事件前后矩阵采样已准备，build/chantDualQA04 离线预编译成功。尚未启动，须在主树新成品就绪后重编比对。

- C audit 第 20 轮｜复核旧档迁移、学习门槛、权限 2 九系指令、施法与土枪待落地时禁改、雷光松键 CD、土枪退款。拟仅在远程生物绘制时校正高度，避开低顶和穹顶内部。

- B dual 第 17 轮｜03 的 observer.csv、observer.log、fortress-observer.png 已存。六次成功都有短暂遮没样本，最终两端与服务端同高。04 将以渲染矩阵位移、截图可见性和 26 组原断言共同判断。

- C audit 第 13 轮｜旁观端远程生物位置按原版分 3 tick 插值，快速抬升期间可见短时遮没。已指派 C 在原功能树做局部显示修复及自动回归，不动服务端、碰撞和施法时序。
- 接续限额和顺序｜C 兼修复累计 ≤72 轮，B 准备独立 04 实测累计 ≤74 轮，A 暂结 8/42。待 C 提交后由 A 两树验收、合入，B 核对成品并补实测，再核销末项。

- B dual 接续第 12 轮｜03 旁观端 cast19 墙已成形后 2 tick，生物相对地面仅高 2.52 格，4 tick 才到 5 格。cast25 自动墙同样短暂遮住生物。服务端成功组没有相交，B 保留原图与数据，C 正查视觉滞后。
- C audit 第 10 轮｜03 低顶第 26 组第 3–7 tick 结构与生物接触，石顶未穿，生命值维持 10，第 8 tick 取消清理。A integration 第 8 轮暂结，剩余 34 轮。

- A integration 接续第 5 轮｜两树 audit.py、主树 VerifyTiming 复跑通过，主树 9 份运行文件、41 个分支路径、119/119 单测、101/101 独立服及源码、正式包契约均复核。README 九系指令与实现一致，计划仅余第 9 项。
- B dual 接续第 7 轮｜03 的 probe.py 核实 26/26 次施法场景、572 张截图。九组土砦中 4 次短窗和 2 次自动成功，墙 79、堡 302 块，生物升 5 格、生命值 10。3 次中断或低顶均未落块、扣魔、计次或进入 CD。18 份抬升包两端一致。B、C 继续核对旁观端生物插值。

- C audit 接续第 7 轮｜设定与成品 19 组、神级两种禁用一致。03 服务端 authority.log 对应键鼠窗口、魔力和首次短档后续完整发动的进度。继续复核土砦、特殊术和读书。

- 04:19 UTC 接续｜旧代理已停，沿用 feature/chant-mastery@56e298c。main@301d356 保留上轮两份监督记录，功能树干净。03 的 driver-run.log 末尾 12:18:28 success，施法端、重登、旁观、回环专服退出码均为 0，先核实数据，不再重复启动。
- 本次分工｜A integration ≤42 轮核验合并、成品和最后一项计划，B dual ≤52 轮核对九组土砦和水弹、整理图证，C audit ≤38 轮独立终审。主代理只指挥、复核和记录。

- B dual 第 23 轮｜03 水弹实测，键盘第 9 tick 无咏唱成功、第 10 tick 取消，重绑鼠标第 44 tick 截短成功、第 45 tick 取消。魔力依次为 96、96、95、95，截短练习 3、3、4、4。移动中继续按到完整施法后练习为 5，截短达标后下次 40 tick 自动发动，CD 4 tick。
- C review 第 19 轮｜核对 NeoForge 退出事件先于玩家保存，可退还未完成土枪的魔力。离线重登沿用清除短时冷却的行为，重登保留项为属性练习、已学与选择和魔力。B 正补旁观端的生物高度与服务器位置对照。

- B dual 第 17 轮｜identity.log 记录隔离双端与正式 JAR 的 186 个类、85 份资源字节一致，ChantDriver、DevView、ChantAudit 三个取证类只在隔离目录。旁观端已就绪。

- B dual 第 12 轮｜主树 301d356 启动 runs/capture/chant-dual-03/dual.py。隔离 build/chantDualQA03，回环 127.0.0.1:25594。临时驱动转义已修，precompile2.log 通过。先水弹全流程，重登后九组土砦。接续先看 driver-run.log 与进程，勿重复启动。
- C review 第 12 轮｜键鼠和界面中断、数字进度与淘汰旧档、雷光松键 CD、土枪异步退款已核。ClientFortress.finish 和服务端均补足最后一帧抬升，客户端有 2 tick 衔接。

- A integration 第 16 轮完结｜直接从主树正式 JAR 对照《魔术设定.md》，七阶 19 组时长与冷却、两项禁用、12,642 次逐 tick 松键判定全过。见 runs/capture/chant-integration/main-3d851b9-timing.log。

- A 两树验收｜分支 56e298c 与主树合并点 3d851b9 均为 119/119 JUnit、101/101 独立 GameTest，build 和源码、JAR 契约通过。主树对账时 HEAD 为 301d356，仅多监督文档。9 份运行参数、41 个分支改动路径、186 个类和 85 个资源均已核对。两树成品仅 21 份文本换行有差异。
- 主树成品｜build/libs/mushoku_tensei_reborn-0.1.0.jar，SHA-256 e0be6603c95a52fb532369d5d0894ca83768265cb00540c4eef9c093935a0d94。独立服全维度存盘并正常退出。

- A integration 第 9 轮｜功能树 56e298c 强制 test build、源码与 JAR 契约通过。主树 runs/capture/chant-integration/main-3d851b9-* 已见构建成功与两套契约通过，独立服启动。
- B dual 第 6 轮｜准备复用 02 键鼠按键、缩放和重登，追加土墙与穹堡站立生物的位置、抬升、落块及取消的双端证据。
- C review 第 6 轮｜原表 19 组及神级两种禁用均符合，各属性共享三段、旧档、九系指令权限和忙锁复核通过。继续看特殊术与本机输入。

- A integration 第 3 轮｜核实上次中断前已将 56e298c 等效移植到 3fb466d。以正常合并 3d851b9 纳入原提交，双亲为 3fb466d、56e298c。预检、合并前后主树均为 c2547f4，仅两份监督文档与分支有别，无冲突、未重复应用补丁。
- 04:10 UTC 接续｜上轮代理已停，主树保留 NOTES 12 行进度，功能树干净，沿用原树。A integration ≤58 轮负责合并和两树全验，B dual ≤72 轮负责独立 dual-03 双端补验，C review ≤49 轮负责只读终审。监督只指挥、核证和记账。

- C collision 第 31 轮｜提交 56e298c。EarthCollision 发布新碰撞面前扫掠实体，快速短窗用 SHULKER_BOX 大位移并检查乘客、头顶；PlayerChants 在结算前推进到完整抬升；新增测试覆盖 8 tick 墙/堡站人、低顶、取消、保护回滚。原树 fortress-fix2.log 101/101，工作区干净。
- B dual 第 9 轮｜dual-02 已生成 HUD、进度、施法和旁观图证，确认键盘/鼠标窗口、CD、重登和旁观。脚本未覆盖土砦，不能冒充修复后土砦双端实测；待 56e298c 合入后若时间允许另跑 dual-03。
- 04:05 UTC｜C 复现缺陷已修复，分支待合入。主树仍为 e9852c0，未提前改正式代码。

- C collision 第 21 轮｜功能树 runs/chant-qa/fortress-fix1.log 独立服 100/100。快速升起第 1 tick 增高 1.891 格，已改为按新结构扫掠抬升并在发布前检查净空、乘客，普通 80 tick 仍使用活塞移动。补测短窗低顶、保护回滚及取消中。
- C collision 第 16 轮｜EarthCollision 和 PlayerChants 补齐短窗和自动档最终落块前的运动帧。未改设定时长。

- C collision 第 11 轮｜首个测试关闭 AI 影响原版实体移动，修正为正常 AI、速度为零的生物后，fortress-repro-active.log 100 项中 4 项失败。自动墙与堡第 1 tick 穿人，短窗墙与堡第 8 tick 未落块。
- A integration 第 12 轮暂结｜余 43 轮，等 C 提交和 B 汇总后唤回，分别在分支及主树验收。
- 双端后续｜拟在新合入版本上独立运行 dual-03，追加快速土砦、旁观与实体承托，保留 02 原件。

- B dual 第 6 轮｜hud-detail.png 亮框只在窗口内点亮。手动命中后下一次服务器 tick 末剩余 CD 为 9/3，自动命中同 tick 为 10/4，符合无咏唱与截短的冷却。隔离测试进程已退出。
- A integration 第 8 轮｜原表 19 对时间、窗口、旧档、九系命令、雷光、土枪复核无新增缺口。已请 C 核实短窗落块前最后一帧抬升。

- C collision 接续第 5 轮｜原树 runs/chant-qa/fortress-repro.log 的 97 项中，自动无咏唱与短窗的土砦抬升站人测试第 1 tick 失败，低顶保护通过。待查是否为测试条件或正式碰撞问题。
- B dual 接续第 3 轮｜主树 runs/capture/chant-dual-02，键盘回调 tick 9/10、重绑鼠标回调 44/45 分别命中无咏唱、取消、命中截短、取消。第 7 tick 打开背包未扣魔。重登魔力 59，水 20/21/22、火 13/13/13，吹雪 8/40。两端、重登及专服均退出 0。
- A integration 接续第 3 轮｜主树 runs/capture/chant-integration/main-203f5ef-gt.log 确认独立服 94/94，存盘退出成功。合并点至 e9852c0 仅两份监督文档，40 份功能文件保留。
- 03:56 UTC 监督接续｜上次三代理已停，main@e9852c0 保留 NOTES 进度，feature/chant-mastery@d921a5d 保留 C 的 ChantWindowGameTests 50 行草稿。沿用原树。A integration ≤55 轮，B dual ≤56 轮，C collision ≤58 轮，负责复审与集成、双端核图、碰撞复现和修复。

- B dual 第 18 轮｜双端驱动的全部 186 个正式类、85 个资源与主树 JAR 字节相同，3 个测试驱动文件未混入正式包。旁观端已就绪。
- A integration 第 23 轮｜main@203f5ef 的三套启动参数和 9 份运行文件已重建检查。JUnit 119/119，build、源码及 JAR 契约通过，主树成品对账一致。分支和主树的包仅有 21 份文本换行差异。

- C review 第 17 轮｜8 tick 土砦相对原 80 tick 升起加快，个别 tick 增高超过活塞每 tick 推升能力。原有无咏唱测试未覆盖升起时站人，已派 C 补实测并按结果处置。
- B dual 第 13 轮｜主树 runs/capture/chant-dual-02/driver-run.log 记录 203f5ef 与回环专服已启动。监督核对合并树 f5198ff 与预检相同。

- A integration 第 16 轮｜合并点 203f5ef，父提交 9aa1547 和 d921a5d，40 个变更文件保留。合并树命中预检，分支和主树仅差两份监督文档。
- B dual 第 9 轮｜02 驱动独立编译通过，回环 127.0.0.1:25593。第 9/10 tick 走游戏键盘处理器，44/45 走重绑鼠标事件。另有 CD 中按键与重登。已放行，尚未作通过结论。

- A integration 第 11 轮｜计划 d921a5d 已提交，保留实机、缩放、重登和合并后验收项目。功能树干净。
- C review 约第 10 轮｜独立核对设定的七阶表和 8 术正式 JSON 全部相符。已审属性进度、迁移、权限、五 tick 窗口、土枪、雷光。网络抖动或低 TPS 可能影响最后一帧，交 B 用实际帧与服务端对照。

- A integration 第 8 轮｜功能树 runs/chant-qa/branch-8fcdb7b-*.log 确认强制 test build 全部 119 项单测通过，无跳过。独立服 94/94，源码和 --jar 契约通过，186 类、85 个资源逐字节相符。
- B dual 第 6 轮｜复核 01 驱动。准备独立 02，除中段命中外，在实际显示第 9、10、44、45 tick 的帧后模拟松键并记录服务端生效时刻、档位和冷却。

- 03:48 UTC 接续｜旧代理均已停止。main@2fc2b2f 仅有上轮监督记录 6 行，原树 8fcdb7b 仅计划勾选草稿。两树预合并无冲突，设定原表七阶 19 组时间与规格一致。
- 本次指派｜A integration ≤55 轮负责两树全验和执行合并，B dual ≤70 轮负责隔离双端及图证，C review ≤52 轮负责独立复核与必要纠错。主代理只统筹、复核与记账。

- A 第 25 轮暂结｜A 报客户端定向单测 12/12。两树验收命令就绪，待 C 提交后叫回 casting，由其完成全验和计划勾选。当前 67c203f 与 main 合并预检无冲突。

- C 第 16 轮｜键盘及鼠标重绑后的即时松键已接，保留按键映射轮询。补同帧先松后按、窗口末刻和窄屏 HUD 避让。B 将区分两种输入路径。
- B dual 第 12 轮｜runs/capture/chant-dual-01 下驱动在功能树独立 build/chantDualQA01 初编译通过。计划采集 HUD、权威 tick、重登、GUI 缩放和第三人称移动，尚未启动游戏。
- A 第 18 轮｜67c203f 已提交施法、测试、契约与规格，11 文件。源码契约和暂存检查通过，准备分支与主树验收。

- A 第 14 轮｜第三次独立服 runs/chant-qa/third-gt.log 94/94。新增水弹与浓雾从完整 19 次连续 42 次成长到 20/20/21，魔力 39；两处土枪异步独立落地，魔力共扣 20、截短练习 +2。待 C 回调完善后分支全验。

- B dual 第 8 轮｜旧三术驱动可复用。准备主树 runs/capture/chant-dual-01，水弹 +7 和 +42 tick 松键，另验取消、跨阶段、长按、旁观和重登。
- C 第 8 轮｜旧稿已接进度条，复核动作与特效随时长变化，已向 B 说明按键、窗口和坐标，继续查松键及缩放。
- 监督复核｜确认九系命令、三段条件、七阶时序和三个协议版本。已把功能树 RULES 中的旧 spell_view 说明改为 v3，并登记中断、状态包和指令。

- A 本次 6 轮｜复查设定与七阶时序、八术契约及 9 项窗口测试。待补跨术进阶、连续土枪并行落地，再做分支全验。
- 再次接续｜main@c4c9d24 干净，相对 d61d0fe 只改两份监督文档。B 已交付 c871c40，A/C 未提交。如实保留所有草稿。旧代理已停，本次 A casting 限 46 轮，C hud 限 48 轮，B dual 限 72 轮。只用原分支，B 在主树隔离准备双端。
- 第二轮独立服｜功能树 runs/chant-qa/second-gt.log 显示 92/92、正常存盘和 BUILD SUCCESSFUL。已包括八术短窗、雷光待松键及土枪中断退款。此结果仅对应前一轮草稿。

- 首轮独立服｜功能树 runs/chant-qa/first-gt.log 确认 83/83 及 BUILD SUCCESSFUL，含 B 的五项游戏测试。新目录首次生成 server.properties。尚待 A 的真实各术结算与 C 的完整接线。

- C 接续 13 轮｜ClientChant 已读 State.plan()，单次起手，区分主动松键与打开界面、失焦、失去控制。截短保留双语尾句，无咏唱隐藏咏文。待接线显示及双端实测。

- A 接续约 14 轮｜ChantPlanTest 三档全阶、逐 tick 窗口、自动单发、真松键与中断、缺魔已通过，含命令及语言键的源码契约已过。首轮独立服进行中。

- B 接续 12 轮｜ChantMasteryTest 新增四项单测通过，覆盖首次无咏唱先练截短、跨术与学书、下调前置保留后段、饱和计数。新增五项 MasteryGameTests 交 A 跑，含旧 NBT 两次加载、重生换维、同步、九系命令权限与土枪忙锁。

- A 接续 6 轮｜起手锁定、短窗统一结算、土枪异步落地、busy 已接。初次编译、旧单测与源码契约已过，待补七阶窗口、三档 CD 及特殊术真实结算。
- B 接续 5 轮｜busy 已覆盖咏唱与土枪落地。准备新增三段、权限、迁移、重登与同步测试。
- C 接续 6 轮｜核实前轮只写好协议和未接线的 ChantGauge，ClientChant 仍发送无参 Interrupt。下一项接线并验证真实松键与系统中断。施法端应最后启动，避免测试中失焦。

- 监督接续｜原 A/B/C 已停止，保留原工作树 1886a83 及未提交草稿。main@2133267 与基线 d61d0fe 仅两份监督文档有别，工作区另有上轮 NOTES 七行。复核设定 237–244 行与规格一致，圣级完整 CD 为 60 tick。
- 接续分工｜A casting 本次限 53 轮，负责时序判定、特殊术与分支回归，B progress 限 46 轮，负责存档、成长、同步、指令和指引，C hud 限 50 轮，负责界面、输入、动作和咏文。均在 feature/chant-mastery 同树分文件提交。尚未验证、未合入。

- B 23 轮｜/mushoku mastery get|set|reset 和双语回执已写，set 支持单段或 all。咏唱和土枪落地期间改动需要 A 的 busy 接口。命令权限、迁移、成长待测。

- B 20 轮｜已写旧 known_spells 兼容读取与新 learned、mastery 保存，spell_view v3 同步本人，等待测试。验收可从 view.practice(WATER).mastery() 读数。
- C 约 17 轮｜开始区分真实松 R 与打开界面、失焦取消。实机驱动用原 KeyMapping，避免按键中途切前台。

- B 17 轮｜ChantMastery 三段成长、SpellProgress 按原属性归并和 SpellView 有效时间已实现。单术只记已学和所属，不再记次数。未编译，接续 NBT、网络与命令。

- A casting 约 9 轮｜规格与计划提交 1886a83。复核七阶表、窗口、取消和特殊术要求无误。已区分正常松键和取消协议，拟按起手锁定同一次时间。

- C hud 约 11 轮｜已核对 Spell Engine 1.21.1@42dc472 的 HudConfig、HudRenderHelper 源码，拟准星下、快捷栏上、两端装饰和最小像素宽度。已对齐 A/B 时间与进度接口。
- B 约 14 轮｜明确 set 按 full、shortened、silent 或 all 调整本系，前段不足则保留后段数值但不启用。共用接口已定。

- B progress 约 7 轮｜查完旧 known_spells 和门槛。拟迁移旧档按原记录的系累加到完整段，spell_view v3，权限 2 的 /mushoku mastery get、set、reset。接口已与 A/C 协调。
- 用户选择｜每段 20 次，完整达标后两个窗口同时可用，各 5 tick。按命中模式施法及冷却，先练截短，后练无咏唱。已记录 b3001c0 并通知 A/B/C。
- 派发｜A casting 负责规格、时间表、服务端与分支验收，限 75 轮。B progress 负责存档、成长、命令与 README，C hud 负责参考、界面与输入，各限 70 轮。三人同树仅提交自己负责路径，禁止各自开树。
- 基线｜本地 main@d61d0fe 开工干净，领先 origin/main 19。已新建 D:/Develop/mushoku-task-chant · feature/chant-mastery。正式 8 术的完整时间和 CD 仅豪雷 100 tick 不符，应为 60。规则见功能树 bc4cc01。

## 历史监督｜三门魔术｜2026-12-28

- **已完成**｜同一基线 5178ea4 的吹雪 ea73794、燃烧领域 f9f5ba9、浓雾 8972543 均为本地 main 祖先，最终功能合并点 562378f。三名接续代理复核完毕，无待合并项或已知阻断。主树强制重建、102 项单测、78 项 GameTest、两套契约、JAR 对账和 dual-04 双端实测通过。下列为按时间倒序的过程，首轮异常以 dual-04 复测为准。
- **查验入口**｜正式包 build/libs/mushoku_tensei_reborn-0.1.0.jar。主树日志 runs/capture/three-spells-20261228/final-*.log。双端记录 runs/capture/three-spells-dual-04/，见 three-spells.jpg、combo.jpg、books.jpg、原帧索引 frames.txt 和 probe.log。图表按原始 16:9 取样。测试服已关，无需再启动。

### 监督过程与证据

- 测试与成品对账｜dual-03 原编译输出和用独立项目缓存重建的 dual-04 输出，分别与正式包比对 167 个类、85 份资源，差异为零。验收目录额外的 DevView、StormDriver 均不在正式包。dual-04 施法端 58 张、旁观端 704 张 PNG 校验及顺序全过。
- 旁观端复核｜dual-04 f0088 随人移动、f0092 离开追踪、f0099 回看环火、f0124 清场。f0191–0196 冰砾爆发和残雪散去。f0274、跨维返回 f0313、散尽 f0348 同一机位中心亮白区域 9.64%→9.03%→0%。首次进下界时服务端落后约 2.8 秒，未见运行异常或失去同步。

- 本轮主树重验｜再跑离线 Wrapper --rerun-tasks，三套运行参数、test build 全部执行，JUnit 102/102 无跳过，独立 runGameTestServer 78/78。源码及 --jar 契约通过，audit.py 复核 44 个单分支文件、交叉 JSON、9 份运行元数据、167 个类与 85 份资源全过。SHA-256 与上一轮相同。日志在 runs/capture/three-spells-20261228/final-*.log。
- dual-04 退出与查图｜施法、旁观、回环专服退出码均为 0，全部维度正常存盘。probe.py 通过，3 张 K 面板插图逐像素匹配 100%，三术书页 96.95%–97.15%。传送移动过快提示和主动 stop 断连已核实，暂无自定义着色器或网络报错。

- dual-04 组合通过｜浓雾从施法点向外扩，前景墙截断，雾里可以重新咏唱并覆盖上一圈环火。魔力 40→20→10→0 后收到「魔力不足」。补魔后再施浓雾和吹雪，100→80→50，雾中 5 格目标剩 84，散场回到清晰场景。等旁观端退出与脚本复核。

- dual-04 吹雪复验通过｜中断后魔力仍为 90，成功一次为 60，墙后、无遮挡、范围外依次为 100、84、100。施法端 1280×720、旁观端 960×540。起点、移步和移动后环火首人称中心取样均没有高饱和火色。

- dual-04 燃烧领域复验通过｜平台后传送，施法者 (0.5, -60.0, 0.5)，近身铁傀儡 (-1.7, -60.0, 1.3) 剩 97、燃烧 17 tick，远处及玻璃后均 100、0 tick。按 W 走到 Z=5.245 后定点 Z=6.5，远处目标剩 92、燃烧 27 tick。按住只扣 10 点。未改正式代码，首轮异常未在正确站位复现。

- 吹雪接续复核｜约 12 轮，累计约 53。三段源动画及双语咏文已复核，ea73794 的专用代码与资源保留。dual-03 旁观 f0315 → f0322 → f0333 见冰砾外扩及消退。无修改。
- 燃烧领域接续复核｜约 15 轮，累计约 63。108 帧第 29 帧暗切、第 30 帧爆燃。f9f5ba9 专用代码与资源保留。首轮相机高度与角色陷入平台相符，待精确坐标对照。无修改。
- 浓雾接续复核｜本次 10 轮。108 帧与 8972543 的雾火合成顺序已核对。dual-03 旁观端 f0460、跨维返回 f0510、散场 f0550 的中心亮白区域依次为 18.28%、17.30%、0.01%。无修改。
- 双端重测已启动｜dual-03 用原测试服管理员正常 stop 后存盘退出。dual-04 已启，独立 build/threespellsqa4，预置场景外增加缺魔检查后回满魔力、在雾中再施吹雪并验伤，旁观端完成取证后发 stop。后续检查 driver-run.log、probe.py 及原比例画面。

- 监督再接续｜main@03b451c 除上轮未提交的三条实测记录外无待合并项，三个功能分支均已合入，三树干净。旧代理已结束，按原树安排只读接续复核，吹雪上限 17 轮，燃烧领域 18 轮，浓雾 12 轮。下一项是核实首轮起点与双端清场。
- 首轮诊断｜dual-03 双端均成功退出，旁观端落盘过慢导致驱动超时，回环服未随驱动关闭。初始 -61 是方块坐标，不能推出低了整格。dual-04 将对照精确坐标、生命和剩余火焰 tick。

- dual-03 首次实测｜火书直接学习、水书低门槛拒绝、5 章排序正常。魔力 100→90→60→40→20→10→0，缺魔拒绝。吹雪墙后/无遮挡/远处铁傀儡分别剩 100/84/100。雾内视野呈白，掌焰在叠加咏唱中仍可见。
- dual-03 未通过项｜初始造路过程中施法者站位日志为 Y=-61，预期 -60，起点近身目标仍为 100，移到 -60 后另一个目标降至 92 并着火。移动后屏幕正中也有着火目标。准备隔离重测，保留原证据，暂不下玩法结论。
- 重测准备｜stable.py 已生成 dual-04，独立回环 25590，先建平台再定位施法者。记录精确坐标、隔玻璃目标和火焰剩余时间，移开准星方向的铁傀儡。另降低旁观端抓图频率，避免首轮逐帧写盘慢于模拟。

- 主树集成｜燃烧领域 f9f5ba9 → 562378f，三分支均为 main 祖先，44 个单分支文件与原提交一致，交叉 JSON 的键值逐项保留。没有遗失路径、冲突标记或未合并项。
- 主树已验｜Wrapper 离线强制重建主树的代码、资源与三组启动参数。test build 102/102，独立 runGameTestServer 78/78 并正常退出，源码和 JAR 契约通过。9 个运行元数据文件无旧工作树或测试路径。
- 成品初验｜主树 build/libs/mushoku_tensei_reborn-0.1.0.jar 的 167 个类及 85 份资源逐字节匹配，不含驱动或测试。三术图鉴和全部 8 术数据、咏文已核对。SHA-256 b8c1fb503cc821616a58b5fd7cc09c7bd642c97e070d4d27b6c2a4f5eb80f49f。
- 正在实测｜runs/capture/three-spells-dual-03/dual.py 已启动，独立 build/threespellsqa、回环端口 25589、全新平地服，见 driver-run.log 和各端日志。未作实机通过结论。

- 燃烧领域交付｜f9f5ba9，接续约 18 轮、累计约 48 轮，96/96、71/71、构建和两套契约通过。浓雾修正已并入 f2e6285，本地近景掌焰和世界环火已分层。
- 合并燃烧领域｜已解决咏文清单、动作、K 面板、来源许可和测试契约 5 个文件冲突。复查三术注册、图片和双语键。主树源码契约 100 对语言键、8 份咏文通过。接下来重新准备三组运行参数并做集成验收。

- 已合吹雪 eeb4e88｜主树咏唱注册、效果分派、门槛与契约已核对。浓雾补丁 8972543 的 LOW 绘制次序和本树分支记录无冲突，接续 4 轮，单测 96/96、构建及两套契约复验通过。下一项合入火术。

- 合并吹雪｜已解决 NOTES、咏文注册、许可、水系门槛和契约 5 处文件冲突，保留两个水术的全部入口与旧圣、王级。主树源码契约通过，共 97 对语言键、7 份咏文，水书四档依次为 20/50/100/200。

- 吹雪交付｜ea73794，本次约 11 轮，累计约 41 轮。修正延迟首帧穿墙和近镜遮挡。96/96、71/71、构建和两种契约通过。分支已验 12 格命中、12.01 格排除及下方目标。
- 叠加修复已协调｜保持 AFTER_WEATHER 的同一目标，燃烧领域普通优先级绘制远景与火环，浓雾 LOW，本地掌焰 LOWEST。两代理分别在原树改，待合入和实机验证。

- 吹雪接续第 5 轮｜三段动画再次核对。发现延迟首帧可能漏算墙面，正在补碰撞和 12/12.01 格、下方目标测试。
- 燃烧领域分支初验｜独立服 71/71，AMD 离屏遮挡、消退和瞄准区检查通过。收到雾内掌焰的叠加问题，已交火术代理复核。
- 浓雾接续约 12 轮结束｜108 帧再验。离屏发现近身掌焰若错误按远景深度遮挡，透过率可能从约 70% 降至不足 5%。已给 dual-03 加入首人称雾内蓄焰、末段和重施取样，并修正验图脚本误读旧雷光面板样本。

- 监督再接续｜main@09bc0ae 干净，三工作树仍在，无存活的上会话代理。沿用原分支分别交回三名接续代理，吹雪和燃烧领域各限本次 40 轮，浓雾只读复核限 15 轮。旧轮数按约 30 预留，单人总上限 90。
- 吹雪待提交｜工作树 5178ea4 有完整草稿，分支记录初验 96/96 和 70/70。接续最后视角和范围复核。
- 燃烧领域待提交｜工作树 babb7f4 有服务端、客户端、资源和测试草稿。接续分支测试与着色器复核。
- 浓雾已合入｜c696917 已是 main 祖先。接续复核与火环重叠、视野遮挡和多人同步。合并后实机用 three-spells-dual-03，取代交接所写的 02。

- 吹雪独立服｜已从本分支最新日志确认 70/70，通过全向、遮挡、门槛和硬直等回归。等待分支提交。
- 集成验收脚本｜`combined.py dual-03` 已准备，保留 01/02 未启动场景。03 在初轮 100→90→60→40 后继续第二次浓雾、火环与立即重施至 0，取证双术同时生效时的渲染、拒绝缺魔与清场。

- 燃烧领域着色器｜AMD 610M 离屏初编译也检出 GLSL 内建 `noise3` 同名，改为 `fireNoise` 后通过。两份新体积着色器都已避开同名函数。三术图鉴均为原生 96×96 RGBA，图集见 `three-spells-20261228/cards.png`。

- 已合浓雾｜`c696917` → `c863f84`，合并内容与分支的 src、tests、README、docs 逐项相同。main 源码契约通过，共 94 对语言键、六份咏文。

- 合并浓雾｜仅 NOTES.md 段首并发追加，已保留两份记录。其余 26 个文件核对分支内容，下一项合燃烧领域或吹雪。
- 吹雪约 16 轮｜已编译掌心蓄力、128 路切面冰砾、碰撞碎冰、贴地粉雾和 5 tick 补发。分支运行回归中。

- 浓雾交付｜`feature/deep-mist@c696917`，接续约 18 轮。分支 test build 96/96、独立服 70/70、源码和正式包契约通过。`deep_mist_view` 由订阅器注册。第一项合入浓雾。

- 浓雾分支独立服｜已从分支本次日志复核 `All 70 required tests passed`；96×96 浓雾图已生成，待提交和合入。
- 燃烧领域约 13 轮｜掌焰、64 方向测距的随身环火、体积绘制已接入，分支 Java 初编译通过，待离屏与独立服。

- 浓雾进展｜约 13 轮。GLSL `noise3` 与内置函数重名，分支已修正。AMD 610M 离屏编译链接通过，0.4/2/7/14 格中心 alpha 为 39/157/244/253，雾外前景墙和散场全透明。新单测和 GameTest 已编译，等待独立服与图鉴。
- 吹雪与燃烧领域进展｜吹雪已生成 96 格插图和雪尘贴图，燃烧领域已加入客户端与体积绘制。两者均待分支验收，尚未合入。
- 集成准备｜隔离 `three-spells-dual-02` 已由 `three-spells-20261228/acceptance.py` 生成，增加低门槛回执、火环出入追踪、雾中跨维度返回。合入后使用 02，`audit.py` 核对清单、包内字节、语言、运行参数和 Git。

- 接续分镜复核｜三代理各约 6 轮。吹雪重取三段 24 帧、核对切面生长，燃烧领域重查第 29→30 帧暗切和爆燃，浓雾复查 108 帧与 hu_volume。正在各树分别补绘制或测试。

- 监督接续｜上轮主会话报错停止。本轮确认 main@c6118af 与功能基线 5178ea4 只差三账，原三个工作树都保留草稿，未见仍在运行的旧代理。已按原路径派给同名接续代理，每人上限 90 轮，预留集成复核轮次。
- 吹雪接续｜5178ea4 上的草稿已有规格计划、数据与门槛、书页与动画入口、服务端前沿和同步包。分支账记 compileJava 通过，待完整客户端、图、回归与提交。
- 燃烧领域接续｜babb7f4 已提交规格，另有未提交的更新、服务端、同步包、插图与界面。待完整客户端、回归与提交。
- 浓雾接续｜5178ea4 上的草稿已有规格计划、门槛、同步、半分辨率深度雾和分段动作。待图鉴、着色器验证、回归与提交。
- 验收接续｜主树 runs/capture/three-spells-20261228/ 有五段分镜 reference.jpg 与隔离脚本生成器 setup.py，three-spells-dual-01 已准备、未启动。仅使用本机回环地址和新平地存档。

- 任务接续｜根目录 main 及 origin/main 在 5178ea4，初查根工作区干净。代理列表、历史会话、worktree 与分支记录仅见上轮美术，无三术中的在制分支。保留既有工作树、存档与两份 stash。
- 吹雪｜blizzard → D:/Develop/mushoku-task-blizzard · feature/blizzard-storm，基于 5178ea4，已派发。看 Blizzard_Storm、_2、_3 三段（512×288，82、115、275 帧）。
- 燃烧领域｜burning → D:/Develop/mushoku-task-burning · feature/burning-place，基于 5178ea4，已派发。看 Burning_Place（512×288，108 帧）。
- 浓雾｜mist → D:/Develop/mushoku-task-mist · feature/deep-mist，基于 5178ea4，已派发。看 Deep_Mist（512×288，108 帧）。
- 已核对｜素材位于 D:/BlockbenchAssets/magic_animate_effect/，五份为动画 WebP。设定第 50、69、134、216、221 行及 orbital-laser HEAD bd5351c 已核实。待回收视觉依据、功能提交和验证。

- 分镜审查｜blizzard 约 8 轮，runs/blizzard/{0,1,2}.jpg，5.61、4.83、11.49 秒。分离冰砾、掠过的大切面、随后扩散的粉雾。参考 Crystal Bloom、Hurricane。
- 分镜审查｜burning 约 7 轮，runs/burning/analysis.jpg，7.41 秒。1.95 秒短暗后 2.01 秒爆燃，后续有起伏。参考 volcano.wgsl 的火色与热度。
- 分镜审查｜mist 约 7 轮，runs/capture/mist/ref.jpg，8.35 秒。前期局部亮光和蓝灰薄层，后期翻滚成乳白遮蔽。参考 Earthquake、Hurricane。
- 试玩方案（待反馈）｜吹雪 30/240/20、半径 12、伤害上限 16，燃烧领域 10/100/10、随身半径 3、10 秒，浓雾暂按水中级混合术 20/160/20、原地半径 16、20 秒。三项依次为魔力、咏唱和硬直 tick。水系中上级门槛暂拟 20/50 次。非原作定值或用户拍板。

- 用户已定｜耗魔/咏唱/硬直按 tick 为吹雪 30/240/20、燃烧领域 10/100/0、浓雾 20/160/10，取代上行初拟硬直。玩法参数与门槛先按首组试玩，实测后再平衡。

## 浓雾分支｜2026-12-28

- 雾火叠加｜离屏复测雾中心眼高 1.62 格，12 组掌心区域按远景采样时透过率 1.3%–4.7%，按近景 0.58 格应为 69.1%–76.2%。将 AFTER_WEATHER 浓雾改至 LOW，位于 NORMAL 世界火环、其他玩家掌焰和 LOWEST 第一人称掌焰之间。保留原有深度采样和天气缓冲目标，待主树双端复测。
- 绘制顺序回归｜本树 Wrapper test build 96/96、源码与正式包契约通过。包内 ClientDeepMist 与编译输出一致，绘制优先级已为 LOW。本次客户端小改未重跑独立服，交主树合并复测。

- 设定与取证｜feature/deep-mist 基于 5178ea4。已解码 512×288、108 帧、8.35 秒动图，抽帧图在 runs/capture/mist/ref.jpg。已核对原文水瀑→地热→冰结领域和 orbital-laser@bd5351c 的 MIT 着色器，试玩参数与注册清单见同名规格。
- 数据与施法｜已注册 water_deep_mist 及 deep_mist_view v1。同维度晚到玩家用原始坐标和时钟。按用户最新值，魔力 20、咏唱 160、硬直 10 tick，替换初拟 20 tick 硬直。水中级门槛 20 次、半径 16 格、持续 20 秒待试玩。
- 客户端｜已接入随掌下落的水流、脚下波纹、蒸汽上升与凝雾外扩。复用场景深度并在独立半分辨率缓冲积分，退出世界释放缓存。Java 编译通过，离屏复验见下。
- 离屏初验｜AMD 610M 编译时发现 noise3 与 GLSL 内建函数同名，已改为 mistNoise。源码契约初验仍按旧版圣、王两门槛精确断言，已补中级 20 次。
- 离屏复验｜AMD 610M 成功编译链接 GLSL，384×216 远景在 S+0/14/27/42 的 alpha>0.1 像素数依次为 751/2821/12606/29467。雾内 0.4、2、7、14 格视距的中心 alpha 分别 39、157、244、253。雾前 5 格遮挡、零强度、向上看及 400 tick 散场均无像素。旧高位探针向水平看仍会扫到下方雾岸，已另测仰视及俯视。脚本与证据在 runs/capture/mist/。
- 回归已写｜新增纯逻辑三项及 GameTest 三项，覆盖水书 19/20 次、双手动作、定点、取消重施、缺魔、结算和硬直、晚到快照、编解码与过期移除。源码与 JAR 契约新增浓雾各项检查。
- 图鉴已接入｜96×96 RGBA 原生像素画 deep_mist.png，乳白雾带穿过冷杉与远山，K 和水属性教科书共用。双语咏文覆盖 160 tick。
- 分支已验｜源码契约、Wrapper test、compileGameTestJava 与独立 runGameTestServer 70/70 通过。首次空运行目录生成 server.properties，测试服存盘并正常退出。
- 交付核对｜JUnit 96/96、Wrapper test build、正式 JAR 契约通过。包内所有正式类和资源均与构建输出逐字节一致。实机第一、第三人称及双端联机仍由合并后的主树验收。

## 吹雪分支｜2026-12-28
- 接续复核｜从三段 WebP 再抽取 24 幅关键帧，分镜在 runs/blizzard/recheck.jpg。核对设定第 50/216 行和 orbital-laser@bd5351c 的 cb_grow、cb_frame。补了分帧发射时首帧的近墙截断，飞过相机的单颗冰砾在近裁切面附近淡出，掌心不受影响。新增下方目标与 12/12.01 格的真实碰撞回归。
- 分支复验｜离线 Wrapper test build（JUnit 96/96，零跳过）、源码契约、JAR 契约、独立 runGameTestServer 71/71 全部通过。下方和 12 格处各受击一次，12.01 格未受击。JAR 中 152 个类、73 份资源与构建产物字节相同。日志在 runs/blizzard/recheck-build.log 和 recheck-tests.log。第一、第三人称与旁观端实机仍待合并后统一验收。
- 开工｜feature/blizzard-storm 基于 main@5178ea4。三份 WebP 已逐帧解码并对照多阶段画面。吹雪为水系上级全向冰砾，试玩数值与标识见 docs/specs/2026-12-28-blizzard-storm.md。
- 已接入｜吹雪法术与效果 water_blizzard_storm、blizzard_burst、双语八段咏文、学习门槛、专属手势、K 面板及共用书页插图入口。按用户选定试玩方案为 30/240/20 tick、水上级 50 次，12 格、每目标最多 16 点。
- 已实现｜释放后由服务器推进 16 tick 前沿和 4 tick 后续冰砾，对目标逐次检查碰撞遮挡，按 UUID 去重。施法中心锁在发动瞬间，临时状态在散场和世界卸载时清理。分支 compileJava 已通过。
- 插图和雪尘｜复核三段原动画的 24 幅关键帧。绘制 96×96 的斜切面冰晶与层叠雪沫，K 面板及书页共用，另制 128×128 的翻卷粉雾遮罩。
- 客户端已编译｜以第一人称投影掌心或第三人称手势作锚，施法周围分层凝晶。成功后 128 路错峰放射，按碰撞截断、崩碎，贴地雪沫随后翻开消退。快照复用原始时钟，收包命中雪屑走共享预算。尚未实机验证。
- 分支初验｜Wrapper 离线 test build 96/96 JUnit、独立 runGameTestServer 70/70、源码及正式 JAR 契约通过。新增用例覆盖 49/50 学习、编解码、取消与耗尽、穿墙阻挡、上下和多向喷射、施法原点、命中时机和恢复。首次 GameTest 使用默认 server.properties 后正常退出。

## 历史监督｜2026-12-27

- 基线｜前任监督从 `main@aa84cfc` 分出三个独立 worktree，主代理只调度、记账、复核、合并与验收。各子代理最多 90 轮，换会话先看 HANDOFF.md 和实际 Git 状态。
- 接续｜基线为 `aa84cfc`。前会话中断时主工作树仅有监督记录，两个图像分支已交首稿，云心为未提交草稿。接续代理仍在同一组三个工作树内完成复审与精修。
- 首版与修正｜法术图 `cccdc73` 的电束藏进云、土砦欠纵深，书封 `2d1ba8f` 偏离水书透视与装帧。已在原分支修订。云心草稿的裁切和遮挡已通过扩大采样范围及独立球形密度解决。
- 合入｜云心 `429083a` → `f732537`，书封 `ec67173` → `849d857`，法术图 `b170600` → `d9a25bd`。三个分支为 main 祖先，16 个实现和测试文件与分支逐一相同，无交叉改写、冲突或标记残留。
- 已验证｜main 强制重新生成 client、server、gameTestServer 三组运行参数，定向清理并重编。源码契约、JUnit 93/93、build 和 JAR 契约通过，独立 runGameTestServer 67/67 后正常退出。
- 成品｜正式包 `build/libs/mushoku_tensei_reborn-0.1.0.jar`，144 个类及 69 份资源与 main 构建逐字节相符，无测试或开发驱动。初次用 Git 原始文本比对时两份着色器有 CRLF/LF 差异，已核对实际文件与包内字节完全一致，九张 PNG 与 Git 原始数据一致。
- 实机首轮失败｜`runs/capture/art-review-20261227` 中先传送再搭平台，StormA 切回生存时摔死，截到死亡界面，首轮截图作废。两端关闭，测试服经 stop 正常存盘。未改正式代码。
- 已完成｜重测见 `runs/capture/art-review-20261227-final`。隔离平地服先搭好平台并传送站稳，再切生存恢复摔落规则，双端截图和服务器末雷记录均已核对。

### 燃烧领域分支记录 · 2026-12-28

- 开工｜feature/burning-place 基于 main@5178ea4。逐帧解码 Burning_Place.webp（108 帧 / 7410 ms），第 29 帧暗切，30 帧亮起，后半段反复外涌。检查 orbital-laser@bd5351c 的 volcano.wgsl，已记规格、计划与注册名。下一步做施法、同步与画面。

- 已实现｜注册 fire_burning_place 和 burning_place_view。服务端每 4 tick 检查未着火目标，先验距离、免火、遮挡和友伤，再用原版火伤归因施法者。重施替换，追踪补发，退出、死亡、跨维度和旁观清理。待编译及游戏测试。

- 用户定值｜火初级燃烧领域耗魔 10、5 秒咏唱、零硬直，替代原暂拟 10 tick 硬直。按住不连发，松开后可立即再咏唱。已同步数据和规格，由监督代理记入主树 RULES。

- 动作和界面｜接入火色符文、右掌聚炎与双臂收放，三段双语原咒覆盖 100 tick，补火系初级的 K 面板数值和 README 试玩入口。服务端 compileJava 已通过。
- 已接入｜火书与 K 共用 96×96 环火像素插图，显示半径、时长、施法与硬直。按设定接入三段双语咏文、手势和橙红符文。接续复核服务端与快照的初编译日志成功，画面和生命周期测试待验。
- 客户端接续｜按服务端快照推进随身环火，重入按原时钟，首人称掌焰使用投影手锚。64 个方向的碰撞采样限制火焰与火星外扩，火星复用 ClientWater 预算。新客户端 Java 编译通过。
- 已实现｜火掌和随身火环共用半分辨率深度裁剪，贴身高焰、外涌前缘及环缘起伏分层。采用 orbital-laser 的 vc_fire_c 色温曲线和 vc_heat 上升噪声，注明 MIT 来源。
- 离屏初验｜AMD 610M 上 GLSL 150 与内建 noise3 重名导致编译失败，已将本术函数改成 fireNoise，待复验。
- 离屏复验｜AMD 610M 编译、链接和遮挡测试通过，首版中央瞄准区清晰，但环状轮廓起伏偏小，继续加强火舌分层。
- 着色器复验｜分层时新增的同名调用也已统一为 fireNoise。AMD 610M、480×270 离屏最终版编译链接通过。第 94 tick 掌焰峰值 alpha 0.949，第 100 tick 为零。S+3、15、27 色温有起伏，六个第一人称样本中央 16×16 平均 alpha 不超过 0.031，零深度与 S+200 全透明，墙阻测试通过。源码契约已过。
- 回归接入｜新增 3 项 JUnit 和 4 项 GameTest，覆盖半径、火焰强弱、火书、零硬直、取消、失魔、覆盖重施、近身伤害、玻璃遮挡、拒伤、移动、到期和生命事件。Wrapper test build compileGameTestJava 通过。
- 接续复核｜逐帧重解原动图，0–28 帧以暖光为主，29 帧全黑，30 帧平均 RGB 约 248/210/62，后段再次起峰。与 bd5351c 的 volcano.wgsl 色温函数及许可逐行核对。复核上轮独立服 71/71 后正常退出，分支源码与成品契约通过。
- 分支复跑｜独立服 71/71 正常退出，Wrapper test build、AMD 610M 离屏回归通过。独立回归脚本需在 PYTHONPATH 指向已有的 moderngl 包，首次找不到模块，补上路径后通过。
- 集成预检｜监督指出雾中近景掌焰被当远景遮蔽。仅本地第一人称掌焰改为 AFTER_WEATHER 的 LOWEST，环火与第三人称掌焰仍为 NORMAL，保留场景深度和 weather 目标。浓雾分支同步改为 LOW，待集成双端取证。
- 离屏合成｜同机位以浓雾 S+120 和掌焰 C+94 离屏模拟叠加。旧顺序的掌焰加权透过率 2.30%。新顺序下不再受远景雾遮挡，峰值 alpha 0.949，2035 像素 alpha 超过 0.5。前方深度为零时掌焰全透明。见本树 runs/burning/check-composite.py 和 palm-over-mist.png。
- 分支交付｜掌焰分层后 Wrapper test build 通过，JUnit 96/96，独立 runGameTestServer 71/71 并正常停服。源码和成品契约通过，正式包 152 个类和 75 份资源与构建输出逐字节相同。真实客户端和双端场景由 main 验收。

### 法术图分支记录

- 2026-12-27｜像素图重绘｜土枪、土砦、雷光替换为 96×96 原生像素图，增加分层轮廓、阴影、材质细节与电光层，保留原资源路径和 K 面板/书页选择器。
- 2026-12-27｜像素图验证｜三张图均保持 96×96 RGBA 与原路径，色数为土枪 40、土砦 33、雷光 32，契约脚本、JUnit test、build 和正式 JAR 契约通过。
- 2026-12-27｜土系插图精修｜土枪以亮暗岩面、断层与升空碎石强化上冲感，土砦改为有顶面、折翼和突出扶壁的厚土墙。两图保持原生 96×96 RGBA。
- 2026-12-27｜雷光插图精修｜分层蓝灰积云下垂成暗色云核，白蓝主电束下接地面冲击，保留左右细分叉、受光碎屑及云内电光。三张新图都只用透明或完全不透明像素，缩放保持利落边缘。
- 2026-12-27｜插图分支复验｜96 原图、64 最近邻缩略与透明边界已核对。源码契约、Wrapper 离线 test build、JUnit 90/90 和正式 JAR 契约通过。包内五图与源码逐字节一致，水弹、豪雷与基线一致。实机与独立 GameTest 由主工作树合并后另验。

### 教科书分支记录

- 2026-12-27｜教科书复核｜注册共六本含水书。基线五枚新徽记叠在原水滴上且有部分像素越过封面，首稿 `2d1ba8f` 虽统一画布却改变了水书透视与装帧。以 `aa84cfc` 的原水书为母版，保留金边、纸页和书签。
- 已实现｜以原水书 32 格母版逐格擦除旧水滴，重画火焰、双卷风、双峰、治愈十字、解毒叶片与各系书皮和丝带。六图无损整数映射到 64×64 RGBA，水书还原至 32×32 时逐像素等同原图。模型、物品、配方、语言未变。
- 已验证｜六图在 16、32、64 像素最近邻采样下的透明轮廓完全相同。纸页、金边等共 160 格逐一与原水书核对，六书书签和书脊位置一致。
- 分支验证｜源码及成品契约、Wrapper 离线 test build、JUnit 90/90 和 git diff --check 通过，JAR 内六张 PNG 与工作树逐字节一致。实机与独立 GameTest 交由 main 集成后验收。

### 云心分支记录

- 2026-12-27 云中心修复开工｜从 main@aa84cfc 建立 feature/cloud-center-spherical，定位到 ClientStorm.drawLightningPrelude 的两道环形电弧和 cumulonimbus_cloud.fsh 的 soft-eye/eyewall；计划改为球形黑云核并保留电火花与时序。
- 已实现｜移除雷光前奏两道闭环。LightningCore 与云着色器共享球心、半径及收束时序，采样范围延伸至完整球体，云底用三维扰动和侧光表现乌云。普通豪雷传零半径。
- 已修正｜原咏唱 age=-1 在粒子判断前被跳过，改为在雷光云核外层随机散布电火花，取消或替换后停发。服务端、终击冲击波和普通豪雷时序不变。补咏唱、取消、收束、散场与低净空回归。
- 分支验证｜云核提交 b52a9e3 在 feature/cloud-center-spherical 通过 Wrapper test build（JUnit 93/93）、源码及正式 JAR 契约，git diff --check 通过。
- 离屏验证｜AMD 610M OpenGL 3.3 编译链接正式云着色器，按 Java 运行曲线与 320×180 体积缓冲取样。C+599 地面仰视中央 20×20 的 RGB 均值由基线 62.6 降至 30.8，侧面云底中线由第 94 行下垂至第 124 行。S+79 单独采云层，五机位 alpha>128 包围框宽高比 1.00–1.08，中心 alpha 251–252，未见中空或切平。
- 离屏回归｜普通豪雷 8 时点 × 3 机位与 aa84cfc 逐像素一致，雷光前景遮挡、取消结束、散场和远距样本全透明。证据在云分支工作树 runs/capture/center/，check.py、profile.py 为本机临时驱动。未在本分支启动真实客户端或 GameTest，合并后由 main 复验。

## 上次 main 集成记录

- 2026-12-27 合并起点｜根目录 main 从 d08aab0 快进至 5431112（K 面板、六本教科书）。两份同名未跟踪文档与 K 分支 SHA-256 一致，已由该提交接管。土枪 3c093e7 和旧土砦 4e24ce2 已在基线中。保留原分支、工作树和两份 stash。
- 合并中｜雷光 18337fe 已进入合并流程。README.md 和 tests/contracts.py 冲突，需保留教科书、雷光说明和两套 JAR 检查。下一步核对面板和双语自动合并，提交雷光，再合土砦支撑 e157905，最后在 main 重新生成运行参数并全量验证。
- 已解决｜README.md 与 tests/contracts.py 冲突已手工合并。README 同时保留六本属性教科书、K 面板缩略图和雷光说明；契约同时保留六本书资源与 `water_lightning` 咒文检查。冲突标记扫描、JSON 解析和 `git diff --check` 通过。
- 已合入｜K 面板与雷光已提交到 main，合并提交为 `e569a4a`。冲突处理保留两边功能，工作区在土砦合并开始前干净。
- 已合入｜土砦支撑提交 `e157905` 已解决交接文本冲突并合入 main，当前合并提交为 `43233b3`。四个目标功能的源码均已进入 main，工作区干净。
- 已验证｜合并后的 main `test`、`build`、源码契约和正式 JAR 契约通过。JAR 契约确认 6 个注册物品、`water_lightning` 600 tick、豪雷 400 tick、土砦 240 tick、土枪 160 tick 以及资源逐项一致。
- 已验证｜合并后的 main 独立 `runGameTestServer` 通过，67/67 GameTest 全部通过。main 已重新生成 client、server、GameTest Server 运行元数据，Java 21、NeoForge 模组加载和主工作树路径正常。
- 已收尾｜最终冲突标记扫描、`git diff --check`、主工作区和四个相关 feature worktree 状态检查通过。main 当前目标代码完整，未发现未提交源码或未解决冲突。

## 合并前各分支记录｜以下验证仅对应当时的分支

- 开工｜从 `main@d08aab0` 创建 `feature/k-panel-ui-and-textbooks`，使用 `runs/kpanel` 独立 worktree，避免主工作树被外部分支切换影响。
- 已完成｜K 面板为水弹、豪雷积雨云、土枪、土砦接入四张专属 96×96 像素缩略图，书页复用同一图选择器。
- 已完成｜注册火、风、土、治愈、解毒五本 `SpellBook`，补齐物品模型、32×32 自绘书封、无序配方、染料标签、双语名称和创造栏内容。
- 已完成｜火/风/土/治愈/解毒配方分别使用红/白/棕/粉/绿染料；土属性书可读取土枪和土砦，其他空目录书等待后续法术。
- 已验证｜`test`、`build`、`python tests/contracts.py --jar build/libs/mushoku_tensei_reborn-0.1.0.jar` 和独立 `runGameTestServer` 通过；GameTest 63/63，含新增五本书的身份、配方和创造栏回归。
- 未验｜尚未在真实客户端逐项取 K 面板截图，个人存档、外部光影、其他显卡和高延迟联机仍未复测。

- 已完成｜在 `feature/earth-fortress-support-blocks` 将土墙和堡垒的最终支撑判定改为整座结构汇总，只有所有结构柱位下方全为空气才阻断；任意非空气方块（包括半砖等非完整方块）都允许继续落块，空间、权限、占位和保护检查不变。
- 已验证｜本分支 `test`、`build`、JAR 契约和独立 `runGameTestServer` 均通过，64/64 GameTest 通过，新增墙与堡垒的全空气拒绝及混合支撑允许回归。
- 已记录｜新增 `D:\\Skill\\skills\\merge-branch-runtime-repair` Skill，并在 `AGENTS.md` 标记多分支合并后遇到 ModDev 参数缺失、旧工作树输出路径或 IDE 直启失败时调用它；Skill 校验通过。
- 已合并｜`main` 已快进接收 `feature/earth-fortress-unrestricted` 的 `4e24ce2`，并完成 `feature/earth-lance` 的合并提交；土砦和土枪共用升起协议与临时碰撞，但保留各自的结算和扣魔规则。
- 已验证｜合并工作区全量 `clean test`、`build`、JAR 契约和独立 `runGameTestServer` 均通过；62 项 GameTest 连续两次全部通过，包含土砦非平整地形、实体抬升、土枪分段、松键收尾和豪雷回归。
- 已完成｜2026-12-27 土砦。4 秒升完，土石露出就有碰撞，12 秒才扣魔并永久落成。已过 88 项单测、50 项 GameTest、正式构建、源码与 JAR 契约及隔离双端实测。
- 交付｜正式包 `build/libs/mushoku_tensei_reborn-0.1.0.jar`，操作见 README。工作区在合并提交后应保持干净。
- 范围｜双端使用本机 RTX 5060 Laptop 和隔离平地存档。个人世界、外部光影及其他显卡未验。土砦当前任务无待修项，K 插图与土系教材未扩展。
- 雷光｜在 `feature/lightning` 接续未完成实现，接入水属性王级 `water_lightning`，600 tick 咏唱、100 tick 松键冷却、120 点水属性终击、云底旋涡、云核收束和电火花；K 面板仅显示文字数值。
- 雷光修复｜移除服务端 `Level.explode`，避免 `ExplosionInteraction.NONE` 仍对实体造成第二次爆炸伤害；终击爆炸保留为客户端确认雷击后的粒子和音效表现。
- 雷光验证｜新增雷光参数单测、终击 GameTest 和真实 600 tick 咏唱/松键冷却 GameTest；本轮 `test`、`compileGameTestJava`、独立 `runGameTestServer` 64/64、契约脚本和 `git diff --check` 已通过。

## 土砦抬升碰撞与速度｜2026-12-27

- 开工｜从 `main@3c19708` 既有未提交的土砦继续，保留原有改动。本轮只改抬升碰撞与速度。
- 初验｜120 tick 试配时，曾因测试改动共享世界时钟导致两项水弹用例超时，已改为单次咏唱计时。修正 Mixin 注册键和测试累计步数后 44 项 GameTest 通过，含抬升中挡猪和射线。
- 改判｜用户选择 4 秒（三倍速）升完，咏唱与结算仍为 12 秒。
- 已做｜抬升改为 80 tick，碰撞与绘制共用逐列位移和缩放，碎土、扬尘、抬升音效随之提速。改接原版方块碰撞查询，移除试配时的逐实体移动拦截和水弹特判。
- 续验｜2026-12-27 接续同一工作区，独立运行 80 tick 版 GameTest 46/46 通过，含实箭、水弹、猪与掉落物。
- 回归｜补撤墙后箭下落、两道重叠墙和后放半砖的独立测试，README 已区分 4 秒升完与 12 秒结算。
- 复现与修复｜新增回归初跑 45/47。后放半砖截断整列、撤墙后箭悬空均已复现。改为叠加局部实体形状，在命中处土石变化后调用原版箭的支撑复查。
- 回归｜补穹顶移动前沿、上下面命中、80 tick 整座净空和 239 tick 撤销，复查失魔、放置被拒、挖开后均无残留碰撞。
- 复验｜独立 GameTest 48/48 通过，含半砖、撤墙箭下落与内收穹顶。客户端完成包复用原有碰撞和绘制，一起等待 2 tick 的方块同步。中断收包即撤碰撞，回落只留画面。
- 契约｜检查土砦碰撞是否进入双端 Mixin 列表，核对加载声明、成品类和配置，防止漏包或仅客户端生效。
- 实机｜隔离服生存玩家向 Z=4 抬升中的土墙前进，服务端确认停在 Z=3.700，撤销后保持前进到 8.955。另补死亡、离线、跨维度事件回调的临时碰撞清理回归。
- 双端｜RTX 5060 Laptop 两端测得土墙中心首 tick 高 0.108 格，第 80 tick 稳定为 5 格。堡顶中心第 75 tick 射线仍通过，80 tick 达 7 格。咏唱前后魔力依次为 100、取消后 100、成墙 70、成堡 40。
- 交接｜第三次成功施法时，生存玩家站在距地 5 格的临时墙顶，结算前后服务端 Y 均为 −55，魔力由 40 到 10。停服复核 8 个区块，两墙各 79 格、穹堡 302 格，周边空气、内部净空、材质和坐标一致。
- 取证｜runs/capture/earth/lift80 中施法端三段连续，旁观端完整土墙缺第 66 帧，堡垒缺 124、224 帧。测试换机位的远距传送触发原版移动过快警告，站在墙顶期间无踢出或掉落。
- 补验｜新增从上方落在抬升中的墙顶、再经历一次顶升的回归，单独检查脚下接触。
- 复现与修复｜站立回归初跑 49/50，下一次抬升会进入已落地的猪脚下。补原版支撑格检查和向下扫碰撞，只托住已站在上一帧土石上的实体，保留活塞位移限制与头顶净空检查。
- 复验｜50/50 GameTest 通过，含实体落在半高墙顶后继续抬升与三种事件中断。
- 约束｜补纯逻辑单测，在允许下探两格的最大行程逐 tick 检查墙体与环壁单步抬升不超原版 0.51 格活塞位移上限。
- 最终双端｜standing 轮在同一显卡和分辨率重跑。生存玩家落到墙面后，服务端相对地面 1.785、2.879、3.150、5.000 格。第 66 tick 客户端玩家与墙顶均为 5.149 格，回弹后至落定无穿脚。旁观端在第 36 tick 加入第四次施法。
- 最终双端｜施法标识 c1563713、5de70c0b、d4ebc2bb、27b318d5 对应撤销、成墙、成堡、站在抬升中的墙上。魔力 100 → 100 → 70 → 40 → 10，服务端成功停服，第二个隔离存档 8 区块的 460 块及空隙逐格复核通过。
- 成品｜定向清理编译与资源输出后 test build 成功，JUnit 88/88，源码和正式包契约通过。JAR 内 138 个主类、42 份资源逐字节匹配实测开发构建，排除 3 个开发类与所有 GameTest。
- 交付回归｜定向重建后单独跑 runGameTestServer，50/50 通过。服务器已退出。
- 预览｜runs/capture/earth/Earth-Fortress-4s.mp4，1280×720、20 帧/秒，36.7 秒无声实机，734 帧全部解码通过。standing 轮同次施法内切换视角，所用片段无缺帧。逐次碰撞和落块读数在 standing/collision.csv。
- 同步｜双端 287 组同一时刻、同一施法的可比中心高度均吻合。最终站立镜头第 14–94 tick 的脚面相对墙顶净距为 0 至 0.030 格。
- 收尾｜git diff --check 与暂存区检查通过，另查 21 个新路径，文本无行末空白或缺换行。WaterBallEntity 与 HEAD 一致。

## 上轮土砦交付记录

- 开工｜土砦从 `main@3c19708` 开始，工作区、暂存区干净，本地领先缓存的 origin/main 两次提交。
- 参考｜已解码 `D:\BlockbenchAssets\magic_animate_effect\Earth_Fortress.webp`（512×288，50 帧，3.55 秒）和同目录 `Earth_Fortress_2.webp`（512×288，64 帧，6.21 秒），仅用于生成形态与节奏对照。
- 移植｜本地 orbital-laser 快照 `bd5351c` 的 Earthquake 五次错峰顶升、回弹、尘雾生长与衰减，保留 MIT 许可。半分辨率体积着色器按列高计算墙脚、顶沿、前锋与余烟，碎土计入共享预算。
- 已做｜土墙主脊、折翼与低扶壁，堡垒环壁和内收穹顶共用列坐标。K 文字提示、可重绑左 Alt、魔力槽上方模式、双语咏文和手势已接入。
- 已做｜`start_chant` 第 3 版携带形态，`earth_rise` 同步起手结构，落定前复查支撑、权限、生物和多块放置事件。解决实体查询重载冲突。
- 改判｜用户已定 30 魔力、240 tick 咏唱、20 tick 硬直。墙在前方 4 格，宽 11 高 5，脚下穹堡直径 11。初期临时版本的 43 项 GameTest 和双端记录只作调试对照。
- 已做｜移除本轮临时砦土及区块附件，改为永久可挖的原版夯泥、砂土和滴水石块，切换双语时长与留存回归。
- 重建｜永久版初跑 GameTest 43 项通过，但增量资源留着临时方块的旧铲子标签。用 Wrapper 的 cleanCompileJava、cleanProcessResources 与对应 GameTest 清理任务重建，包内无临时类或标签。
- 已验｜12 秒永久版 `test build runGameTestServer` 通过，44/44 GameTest 包含超过 600 tick 仍逐格保留、可挖及替换、安全回滚和途中缺魔。新日志未再报临时方块标签错误，正式 JAR 契约通过。
- 实机｜独立平地测试服、双 RTX 5060 Laptop 客户端，1280×720。K 目录和 Alt 切换已取帧。提前松开 R（`cc925f46`）余额仍 100，土墙（`08fe4e3d`）后 70，穹堡（`b10804fb`）后 40。施法中按 Alt 未改动本次土墙，松键后可切堡垒。
- 存档｜双端收到相同施法标识。成功后两端分别落定 22/97 列，服务端 30 秒后复查仍在。停服读取 6 个区块，墙 79 块、堡垒 302 块，逐格核对原版材料、内部净空与周边空气全部吻合。
- 表现｜土墙和穹堡旁观端分别连续采到 0–315 tick。与同机位第 310 tick 比，土墙 273/303 tick 通道变化超过 12 的像素为 75,436/37，穹堡为 66,566/0，覆盖扬尘与消散。此为画面差异，含碎屑及角色动作。
- 预览｜`runs/capture/earth/Earth-Fortress.mp4` 为 1280×720、20 帧/秒，37.8 秒无声实机，756 帧解码通过。采用两段连续旁观镜头和施法端取消镜头。施法端另两段分别缺 7/3 帧，未用来出片。
- 交付｜JUnit 87/87、GameTest 44/44、源码与正式 JAR 契约、工作区与暂存区空白检查均通过。正式 JAR 的 135 个类、40 个静态资源与双端开发构建逐字节一致，无测试或录制类。
- 范围｜隔离开发环境通过，用户个人存档、其他显卡及外部光影包未验。详情插画与土系教材不在本轮。
- 下一步｜使用 README 的授术命令在空地试玩。当前改动未暂存、未提交。

## 上轮豪雷交付记录

- 分支｜本轮从 `main@dd1f1c8` 的未提交近地风雾版本继续，开工已有 16 个文件未暂存、`dev/storm2d/gust.txt` 已暂存。
- 本轮｜按 Orbital Laser / Hurricane 参考增强豪雷视觉：咏唱期加入弱凝结雨幕，云体增加软眼墙与砧状外缘，水汽覆盖地表至云底，成熟阶段加入分层雨帘与高空植被碎片。
- 当前｜正式包仅有水系初级「水弹」和水系圣级「豪雷积雨云」；九系七级是目录，不是 63 门已实现法术。
- 当前｜水汽从地表一直延伸至云底，起手即随云出现、扩大或消散。草叶、垂直降雨和末雷时序不变。最新 39 秒实机预览在本机 `runs/capture/2d/storm-vapour-growth.mp4`。
- 已验｜真实隔离客户端验收已完成，StormA 旁观端与 StormB 施法端均在 RTX 5060 Laptop / OpenGL 4.6 上跑完起手、咏唱、雨帘、风雾植被、末雷和散场；证据在 `runs/capture/2d/acceptance-20261226/`。
- 下一步｜本轮交付验证完成，正式包已重建，工作区未提交。用户个人存档、其他显卡和外部光影包仍未复测。

## RTX 5060 真实客户端验收｜2026-12-26

- 已跑｜隔离专用服 `127.0.0.1:25571`、1280×720、Java 21；先启动旁观端再启动施法端，UUID `f1cfb215-8fc5-4bef-87de-74da6b385ed4` 完整走完一轮真实咏唱。
- 显卡｜StormA 与 StormB 启动日志均报告 `NVIDIA GeForce RTX 5060 Laptop GPU`、OpenGL 4.6.0 NVIDIA 610.47。
- 起手｜旁观帧覆盖 C0/C1/C5/C60/C80/C100/C120/C200/C250/C300/C375/C399，所有关键帧 `volumePassPeak=1`、`weatherPassPeak=1`、`gustPassPeak=1`。
- 雨帘与植被｜S1/S5/S60/S80/S120/S200/S300/S375/S399/S520/S545 均有三条自定义通道提交，S80 以后进入正式雨势，风雾/草叶通道持续提交。
- 末雷｜S560/S561/S562/S565/S570 均有 `boltPeak=1`、`boltLast=1`；客户端收到唯一 `HITS`，`age=560`、`index=0`，`heightReadsPeak=64`、`shockParticlesPeak=28`。
- 散场｜S675/S700/S1280 已取帧，S700 后 `volume=off`，旁观端 `storms=0`、`remnants=1`；两客户端和测试服正常退出。
- 编译｜日志没有 `cumulonimbus_cloud`、`storm_weather` 或 `storm_gust` 的 shader compile/link 错误；唯一 ShaderInstance 警告是无关的原版 `rendertype_entity_translucent_emissive` Sampler2。
- 性能｜最终轮 StormA/StormB 的 `stormMsLast` 分别为中位数 0.2395/0.2425 ms、P95 0.3847/0.3872 ms；这是风暴绘制段耗时，不是整帧耗时。
- 取证｜`acceptance-20261226/README.txt`、两份筛选帧日志、51 张 1280×720 PNG 和三份启动日志留存；首轮旁观端启动较慢错过风暴，已停止并以旁观端预热后的第二轮作为最终证据。

## 豪雷水汽同步成云｜2026-12-26

- 已定位｜近地版以成功发动后的风强度控制水汽，片元只取离地 4 格内的样本；云本身已有完整的起手、扩展、中断与消散曲线。
- 已做｜从起手即按云强度和观察距离驱动水汽，提前更新地表，沿用云半径和出生时钟；草叶保持成功发动后出现。开发录制覆盖咏唱、取消及发动三个阶段，新增 400 tick 增长与交接回归。
- 已做｜沿地表至实际云底的视线积分上层水汽，和低处共享风程，保留近地细节、深度和屋顶遮挡；从云上往下看由云层遮挡下方水汽。
- 离屏｜RTX 5060 Laptop 独立绘制水汽，C+0、100、200、300、400 对应半径 30.72、65.92、143.36、220.80、256 格；120 格高的六个分带全程有信号。20、244 格层高和抬高 30 格的屋顶也通过，边界外、中断后 120 tick、散场、零强度和遮挡样本均无水汽像素。
- 初验｜双端 `eec9ab33` 中断无草叶和雨，`b820e2a9` 完整施法后出界、重入和末雷正常。晴空下首几秒对比度不足，已对小半径缩短的光程做补偿，起手水汽随云层变厚由日光色过渡到原色。
- 复验｜调整后离屏 C+0 的实际着色最远到 29.75 格（逻辑半径 30.72，柔边），C+400 和 S+0 的独立水汽输出文件完全一致，15 个时序、高度与遮挡样本均通过。源码契约、`test` 81 项通过。
- 双端｜最终版隔离平地 `b374336b` 取消时无草叶、无雨、魔力仍 100，120 tick 后云雾散尽。`637ec3f6` 成功施法，旁观端完整采到 C+1–400，首帧同高度中心与边缘的 RGB 均值差约 (+5.39,+4.65,+1.89)。两端 S+80 开始雨幕，S+560 仅一次末雷，S+690 视图清零。
- 实机｜云底 Y=184，地表 Y=−60，旁观镜头包含 Y≈70.62、175.62，以及水平距云心 280 格的出界和重入。檐下 S+230–274 共 45 帧底部 y≥495 像素全相同。RTX 5060 Laptop 双客户端咏唱阶段 `stormMsLast` 中位数 0.266/0.262 ms，非整帧耗时。
- 已验｜`runs/capture/2d/storm-vapour-growth.mp4` 共 39 秒，1280×720、20 帧/秒、无声，780 帧解码通过。前 20 秒为旁观端连续咏唱，随后是发动、近云底、地面及云外，31 秒起为另一次施法的中断。原始录制中存在个别漏帧，导出各段均连续。
- 交付｜`test build` 通过，JUnit 81/81，独立 `runGameTestServer` 38/38（11.04 秒）。源码、正式 JAR 契约和工作区、暂存区空白检查通过。正式包中 119 个主类文件和 9 个着色器文件均匹配，无开发驱动。用户个人存档与外部光影包未复测。

## 豪雷近地水汽与零星草叶｜2026-12-26

- 参考｜`D:\BlockbenchAssets\magic_animate_effect\` 中的 `Cumulonimbus.webp`（512×288，141 帧）与 `Cumulonimbus_2.webp`（512×288，140 帧）已解码，仅对照低处风雾动势，不装入游戏。
- 已定位｜上轮 `1fcccaf6` 每朵云有 20,736 个草叶候选，远处主动放大、各自绕回并向高处翻飞，另有 3,136 个独立圆边水汽面片，远看易堆在地平线上。
- 已接线｜移除独立水汽面片网格，云体积通道和 48×48 草叶候选网格共用风程、盛行方向、地表采样与施法强度，更新着色器接口和契约。
- 已做｜草叶以同一风程平移，格内错位、独立侧摆和翻面，长度 0.24–0.37 格，平地中心离地 0.16–0.94 格，15–32 格逐渐淡出，保留粒子档位。
- 已做｜水汽按云心坐标连续取样，主层随风程前进，叠加速度不同的褶皱和细节；以视线深度、实测地表、云柱和云底限制体积，咏唱与中断不启用。
- 初验｜首版源码契约和 `test` 79/79 通过，隔离客户端 `d59a00ed` 取到 S+120，出界后仍有视图，云散后清零。石台机位 S+60 近景检出 1 个移动叶片色块，S+165、254 未检出；旧机位前方多为悬空，另测平地和檐下。
- 复核｜隔离平地 `8416e322`：近地镜头可分辨单片，S+232–278 屋檐下画面底部各像素时间标准差为 0；首版水汽在远处累积成亮带，近景浓淡变化慢，继续调整。
- 第二版｜增加随宽缓起伏移动的薄雾和剪切细节，缩短远景累积距离，按俯角调整采样间距；草叶长度收至 0.22–0.33 格，近处限制投影，14–28 格淡出，替代首版范围。
- 复核｜第二版平地 `e5e9a9fc` S+12–77 共 66 帧，灰色地面近处绿色连通块中位数 2、最大 4（形状代理，非游戏内计数）；檐下底部无运动。天空近处仍有雾光，需减少镜头前累积。
- 第三版｜降低主要雾层，镜头前 0.45–2.25 格淡入，俯视时减少空气段造成的衰减，未加载地形沿用锁定高度。补固定风向单测和 JSON 与 GLSL 声明对账。
- 实机｜第三版 `df0ee714` 同样 66 帧的近处绿色连通块中位数 2、范围 0–4（灰色地面，y>347、6–999 像素），S+232–278 檐下底部 y≥495 的 RGB 全帧差为零；S+120 按时取到。
- 离屏｜RTX 5060 Laptop 编译和链接新着色器通过，平地俯视风雾 S+60 至 64 的相位相关位移约 (+1.63, −1.21) 格，方向与风一致；深度遮挡、零强度、云柱外均无雾，35 格高度无叶，最低档仍有近地叶片。
- 实机｜自然岸坡 `cbeb7629` 在距云心 280 格的 S+261 已退实体追踪，仍有一个风暴视图。S+390 回到同一朵云，S+690 风暴清零。S+120 同步取图后和换位时有漏帧，未用这些片段导出。
- 性能｜RTX 5060 Laptop、1280×720，S+35–539 的风暴处理耗时 `stormMsLast` 在平地中位数 0.264 ms、P95 0.437 ms，岸坡中位数 0.386 ms、P95 0.611 ms，均非整帧耗时。
- 已验｜`runs/capture/2d/storm-ground-flow.mp4` 为 19 秒无声实机预览，平地、岸坡、俯视、草地、雨中重入和近景六段分别取自 `df0ee714` S+10–79、`cbeb7629` S+10–79、145–204、`df0ee714` S+300–359、`cbeb7629` S+378–437、`df0ee714` S+476–535。20 帧/秒，380 帧逐帧解码通过。
- 双端｜隔离施法者和旁观端确认 `445caeaa` 中断全程无风雨、魔力 100；移动重施 `c7c4d6dd` 成功后魔力 20，旁观端见风。第二朵 `b0008bbe` 加入后双端均有两路云、雨和风，两次末雷收包，散场后均为 0 个风暴。两端及测试服正常退出。
- 双端性能｜两朵云同时存在时 `stormMsLast` 施法者中位数 0.402 ms、P95 0.675 ms，旁观端中位数 0.387 ms、P95 0.587 ms；含第一、第三人称切换和移动。
- 交付｜正式 `test build` 80/80 JUnit、独立 `runGameTestServer` 38/38、源码和正式 JAR 契约、工作区与暂存区 `git diff --check` 通过。包内 119 个类文件和 9 个着色器文件逐字节匹配，未混入开发驱动。
- 未验｜用户个人存档、其他显卡和外部光影包未复测，实机证据为隔离开发环境。

## 旧版双端基线｜仅作历史对比

- 已验｜自动化双端覆盖云缘出界、重入、焦痕、双云和末雷；出界保留 `storms=1`，重入同一 UUID 年龄由 92 继续到 186，双云为 `storms=2`。
- 已验｜NVIDIA RTX 5060 Laptop 1280×720 实机捕获中，S+1 已有 `gustPassPeak=1`，S+80 已有 `weatherPassPeak=1`；单云渲染峰值约 20.14 ms 仅出现在首次雨幕冷启动，后续约 0.17–0.37 ms。
- 已验｜自动化边缘复测的双云 `stormMsLast` 约 0.20–0.38 ms，GPU 查询约 0.18–0.39 ms；未见自定义着色器编译错误。

## 豪雷全域水汽与草叶｜2026-12-26

- 已定位｜旧风线在镜头 18–28 格内淡出，草叶从镜头附近生成，离地超过 24 格或在云外直接跳过；即使有绘制计数，仍可能看不到草叶。
- 已做｜云心固定两张静态网格，水汽复用云噪声做多层翻卷，草叶按云种子与风程做偏流、升沉、翻面和自转；替换本地碎块粒子，保留原雨幕、结算和世界状态。
- 初验｜隔离实机 `2fc0e4df` 的地面、俯视和云外截图均有移动草叶；连续同步截图使 S+120 采样错过一帧，不能用该轮照片做精确时序取证。
- 已做｜水汽远景减弱衰减，起伏按地表平滑插值，遇到高出轮廓的实测地表时淡出，避免每过一个台阶就瞬移；新增 `dev/storm2d/gust.txt` 复测脚本。
- 已验｜最终着色器在 RTX 5060 Laptop 离屏编译链接通过；俯视平地的四个 64 格同心带及 16 个方向均有水汽和草叶像素，最低粒子档仍有草叶，半径 256 格外和强度为零时均无着色像素。
- 已做｜隔离验收增加可选 `-PstormRecord=true`，只在开发客户端按实际采到的风暴 tick 异步保存图片，默认关闭，不进入正式包。
- 已验｜RTX 5060 Laptop、1280×720 隔离客户端 `1fcccaf6`：S+120 准时取到，距云心 280 格时云心实体已退追踪但仍有风暴视图，返回后同一 UUID 持续到末雷，散场后视图清零。
- 已验｜实机绿色像素筛查（仅为画面代理，非叶片数量）：施法前及散场各 36，S+60 地面 8587，S+165 俯视 5945，S+254 云外 4025，S+346 另一处地面 9439；各镜头水平方向分为八段均有信号。
- 已验｜从实机 S+18–77、140–194、240–284、429–508 四段连续帧导出 `runs/capture/2d/storm-gust-preview-1fcccaf6.mp4`，20 帧/秒、12 秒、240 帧全部解码通过；不含音轨，非模拟动画。
- 性能｜本次单云 S+35 至 S+539 的 `stormMsLast` 中位数 0.30 ms、P95 0.57 ms；标记为活动实体的 GPU 查询中位数 0.25 ms，不是整帧耗时，不包含无实体的边界外样本。
- 已验｜`test`、`build`（79/79 JUnit）、独立 `runGameTestServer`（38/38，9.792 秒）、源码与正式 JAR 契约、`git diff --check` 通过；正式 JAR 内 119 个主类文件与构建目录一致。

## 豪雷收尾与合并评估｜2026-12-26

- 已验｜当前工作区独立运行 `.\gradlew.bat runGameTestServer --offline --console=plain`，38/38 必测通过（测试 9.574 秒，Gradle 34 秒），服务端保存并正常退出。
- 复核｜上轮 `test` 的 14 份报告共 79 项，失败、错误、跳过均为 0；`build` 和源码、正式 JAR 契约在上轮通过。本轮未重跑客户端，不能从服务端测试推断实机帧率。
- 已验｜本轮 `python tests/contracts.py --jar build/libs/mushoku_tensei_reborn-0.1.0.jar` 通过；包内 118 个主类文件与 3 个 `storm_gust` 资源逐字节匹配本机构建和源码。
- 复核｜上轮双端日志中，`5601aeb8`、`c812c70c` 在 S+80 至 S+559 的 `stormMsLast` 样本中位数为单云 0.30–0.31 ms、双云 0.37–0.38 ms；StormB 有草叶提交。该值是风暴绘制耗时，不是整帧耗时。
- 未验｜自动双端使用 RTX 5060 Laptop、视距/模拟距离 12/10；原 `runs/client` 最近日志是 AMD 610M，配置为 20/20。不能据此判定原场景 30 多帧已恢复。
- 评估｜本地 `main` 与缓存的 `origin/main` 均为 `756ef58`，相对 HEAD 为 0 落后提交、2 个分支独有提交，可快进。两次提交涉及 44 个文件，含五份旧长期文档删除及根目录账本整理；未联网更新引用，未切分支、暂存、提交或合并。
- 边界｜评估时 10 个已跟踪文件有未暂存更改，另有 3 个未跟踪的 `storm_gust` 着色器文件。只合并 HEAD 不含本轮风雾；单提交 Java 而漏掉着色器会缺少客户端注册所需资源。
- 取证｜开发驱动 `StormEvidence` 的收包截图仍判断旧索引 60；本轮末雷依据双端 `HITS` 的 `index=0` 和定时截图，不能把定时截图当收包瞬间。驱动不进正式包。

## 豪雷云缘可见性修复｜2026-12-26

- 已定位｜原版按实体追踪距离、玩家视距和云心区块可见性取限；`ClientStorm.leave` 随退追踪直接删除云雨，云雨着色器本身没有要求相机在柱内。
- 已做｜登记 `storm_view` 云雨快照协议；将原有云缘外衰减曲线移到 `StormPlan`，供收包范围与画面共用，不扩大实际雨区。
- 已做｜按同维度观察者到云心的水平距离发送快照，阶段变化即时更新，定期补发给新到场者；云心退出区块追踪时不强加载区块、不代替实体结算末雷。
- 已做｜客户端按云 UUID 和快照时钟延续云形、风和雨幕，不再因实体退追踪清空；距离衰减、到期清理、确认末雷和焦痕分开处理。
- 已验｜源码契约、客户端与 GameTest 编译、38 项本地 GameTest 通过；新增模拟观察者移至 320 格、云心实体卸载后接收同一快照、完整雨势、编解码和替换消散检查。
- 已验｜本机 AMD Radeon 610M 离屏绘制 `build/storm-edge-*.png`，水平 255、256、257、320、384 格及云底上方 90 格外侧均有云和雨像素；远处雨丝稀疏，非完整客户端实测。
- 已做｜只在云缘外平滑加强远景雨丝的宽度、长度和可见度；仍按原雨区、云底与屋顶裁剪，重入时重置雨幕高度图刷新状态。
- 已验｜调整后六个视点离屏复测均显示云雨；480×480 固定镜头中距云心 320 格的雨丝影响像素从 625 增至 2745，255、256 格保持不变。
- 已验｜最终版离线 `build`、78 项 JUnit、独立 `runGameTestServer` 38 项、源码和正式 JAR 契约、`git diff --check` 均通过；正式包含快照类和新版雨幕着色器。
- 环境｜本机 GameTest 启动时原版 Yggdrasil 公钥请求失败，不阻塞本地测试；未验证完整客户端画面和真实联机旁观。

## 豪雷双端边缘自动化复测｜2026-12-26

- 已做｜`dev/storm2d/caster.txt` 在施法前显式循环一次已学法术，避免复用存档时仍选中水弹导致边缘脚本误测。
- 已验｜旁观端在云缘外、重入、焦痕和双云节点均收到并保留快照；出界状态仍有 1 个客户端风暴视图，重入后原 UUID 年龄连续推进。
- 已验｜双云阶段同时绘制 2 路云、雨幕和风雾，末雷后两朵进入残留焦痕；服务端仅记录每朵云唯一 `Strike[index=0]`。
- 已验｜旁观端自动截图包含 `StormA-5601aeb8-*`、`StormA-c812c70c-*` 的形成、降雨、收束、末雷和散场节点；本轮两客户端均正常退出。

## 本分支此前工作｜2026-12-26

- 已验｜`StormPlanTest` 含云缘内外衰减回归通过；沙箱内离线缺 NeoForm 2.0.31，改用本机已有缓存通过，未下载依赖。
- 已做｜重做起手、持续、前送/引雷、收势和中断衔接；第一人称掌边符文与第三人称绕身符文随进度展开。
- 已做｜豪雷起手锁定地表，移除逐雷选敌、掌心电弧、先导雷、云内闪光和独立风粒子。
- 已做｜螺旋体积云先形成，随后降垂直雨幕，末雷前压暗收束，中断从当前大小消散。
- 已做｜唯一末雷保留原版点火与生物交互，延迟一次结算范围伤害，施法者免受自身雷击。
- 已做｜客户端按确认的 UUID 表现雷柱、冲击环、焦痕、雷声和衰减震动。
- 已验｜单末雷版本：77 项 JUnit、37 项 GameTest、离线构建、源码与正式 JAR 契约通过。
- 已验｜本机 OpenGL 编译链接云、雨着色器并离屏渲染四个云层阶段；不是游戏实机验收。
- 已做｜核对 `main@756ef58` 七份长期文档和本分支差异；排除逐次规格、计划、录制脚本和设定原文。
- 已做｜建立根目录进度账和规矩账，明确逐点记进度、拍板即记、换段先交接。
- 已做｜核对构建版本、注册与协议 ID、正式法术表；把旧版动作、多雷和未实现接口与当前规则分开。
- 已做｜交接文档按当前状态、已改文件、待办、踩过的坑重排，保留上一轮验证证据和未验项目。
- 已做｜根目录 `AGENTS.md` 统一新会话首句、两账及交接的阅读顺序、按需文档索引和验证命令。
- 已验｜四份根文档共 26 个本地链接有效；进度逐行、交接四栏、开工顺序和 `python tests/contracts.py` 检查通过。

## 已交付基线｜main，按当前仍有效的能力归并

- 0｜NeoForge 工程、Gradle Wrapper、模组入口与分类注册。
- 0.5｜资源契约、纯 Java 单测、隔离 GameTest 三层验证。
- 1a｜玩家魔力附件、本人同步、HUD 与管理员查询/设置命令。
- 1b｜徒手按住咏唱、服务端计时、成功扣魔、中断清理和旁观同步。
- 1c｜水弹飞行、碰撞、伤害和原版盾牌格挡。
- 1d｜GeckoLib 半透明水立方弹体与循环动画。
- 1e｜准星选点、右掌锚点和发射原点统一。
- 1f–1g｜双臂施法、持物跟手、第一人称转头不脱离视野。
- 1h｜掌心凝水、拖尾、水片、飞滴、湿痕、共享粒子预算与开发定帧命令。
- 1i–1j｜移动施法、肩端衔接、掌心汇流、成球与连续飞行。
- 2a｜九系七级目录、已学术切换与存档继承。旧版单术计次已归并为属性练习。
- 2b｜水属性教科书、创造分类、个人目录、熟练度页与右侧魔力条。
- 2c｜圣级水术、学习门槛、管理员调魔力上限、回满和直接授术。
- 2d｜咏唱起手成云、体积云、取消渐隐与跨端追踪；旧多雷机制已被本分支替代。
- 2e｜中英双语咏文、旁观遮挡及连续动作；具体姿态以本分支为准。
- 水系补充｜水弹可熄火或凝固熔岩源；下界不改块；更新水滴图标、豪雷插画和面板，取消湿地暗片。

- 3｜每个属性单独记录完整、截短、无咏唱三段练习，按术阶选取时长与冷却。松键窗口、进度条和调试指令见 [试玩指引](README.md#三段咏唱与松键时机)。

## 待拍板与远期方向｜未排期，不自动开工

- 待定｜水圣级以外的中高级学习门槛、魔力自然回复、水系副色及其他未填配色。
- 待定｜混合采用连续施法窗口还是独立条目；越级反噬是否首版加入魔力干涸；魔杖获取与加成留给装备模块。
- 路线｜4 水土混合验证泥沼 → 5 越级注魔与反噬。魔法阵、召唤与结界仍属后续方向。
- 依赖｜魔术 → 装备与战斗；战斗 → 种族；战斗与种族 → 魔物 → 世界与迷宫。

## 本轮 2026-12-26

- 排查｜15:24 的原 JAR 已含三个 `storm_gust` 文件；15:30 试玩为 Java 25 开发启动，IDE 配置指向主类与资源目录，非直接加载 `build/libs`。
- 已定位｜风雾把高度写入 Z 分量，半径重复扣除相机偏移；雨幕原本使用云心坐标，应保留原取样，不能再减一次偏移。
- 本机｜试玩日志为 AMD 610M，Windows 同时识别 RTX 5060 Laptop；已将当前用户 Temurin 21、25 的 `java.exe` 设为高性能，待重启游戏复核实际渲染器。
- 已做｜风雾按云心 X/Z 采高度并写回 Y，面向镜头、周期渐隐；仅近地用 32×32 平面网格取代 8×16³ 雨幕网格，保留原体积云清晰度。
- 已做｜草叶靠近上风侧生成，按云的出生时钟计算风向，覆盖方块粒子默认随机速度；尊重粒子设置和共享预算，统计实际提交数量。
- 已实现：豪雷激活后（S+0）新增独立狂风雨雾着色器，按风向快速平移；共享粒子预算下抛出高速树叶与草块粒子，原垂直雨幕仍从 S+80 开始。
- 已验证：`test`、`build`、`runGameTestServer`（38/38）、`python tests/contracts.py`、`git diff --check`，以及真实 `runClient` 启动与 AMD OpenGL 4.6 资源重载；正式 JAR 已包含 `storm_gust` 三个资源。
- 后续｜隔离构建缺 `neoform-runtime:2.0.31` 的阻塞已解除，双端脚本已运行；用户原客户端手测仍待完成。

## 2026-12-27 雷光修复收尾

- 已实现｜移除雷光咏唱期三条弯曲线，末段把体积云压缩为可辨认的乌云云核，并保留收束环与电火花。
- 已实现｜雷光终击改为服务端一次性水属性伤害加 24 格方块爆炸，爆炸计算器禁用第二次实体伤害和击退。
- 已实现｜末段双语咒文截取为短词和短语，仍连续覆盖 600 tick；K 面板与对应教科书共用 `lightning.png`。
- 已合并｜运行时提交 `13856c3` 已合入 main，合并提交为 `1242636`；像素画提交 `c78a99f`、`c54868a` 已在此前进入 main。
- 已验证｜main 重新生成三套运行元数据，`test`、`build`、源码契约、正式 JAR 契约和独立 `runGameTestServer` 均通过，67/67 GameTest。
- 已修正｜初始远端单块 `north(14)` 探针会被原版爆炸边界射线采样漏掉，验收探针改为距离约 14.1 格的对角块；未改变爆炸实现。
- 未验｜个人存档、其他显卡、外部光影和高延迟联机仍未复测。

## 2026-12-27 三项美术合并后重测收尾

- 已复核｜`feature/cloud-center-spherical`、`feature/earth-lightning-pixel-art`、`feature/textbook-pixel-art` 都是 `main` 的祖先，三组实现文件与 `main` 逐项相同，无未解决冲突。
- 已重测｜隔离平地存档先搭平台、传送站稳，再切生存。`runs/capture/art-review-20261227-final/` 记录 StormA 施法端、StormB 旁观端和服务器日志，旧的死亡截图仍单独留在上一目录。
- 已重测｜旁观端完成取消、形成、侧面、低位、收束、球核、末雷、冲击和散场截图。服务器记录唯一 `STORM_AUDIT` 末雷，StormA、StormB 和服务器都正常退出并保存世界。
- 已核对｜`assetcheck.py` 中土枪、土砦、雷光面板均为 100% 逐像素匹配，书页为 97.61%–98.02%，水书和豪雷书页为 98.97% 与 98.83%。六本书热栏两次采样的贴图原点均为 `(0, 0)`，差异来自物品光照与界面覆盖，不是贴图漂移。
- 已验证｜标准 Wrapper `test build` 成功，JUnit 93/93，`python tests/contracts.py --jar build/libs/mushoku_tensei_reborn-0.1.0.jar` 通过，独立 `runGameTestServer` 67/67 全部通过并正常关闭。
- 已验证｜`runs/capture/art-review-20261227-final/verify.py` 在恢复默认 `build/classes/java/main` 和 `build/resources/main` 后通过，正式 JAR 含 144 个主类和 69 份资源，哈希为 `0e627e783fa6e9893a5b097b558f0a24dacb217bf20c0d506d72d0e725c19c27`。
- 说明｜该核对脚本第一次运行时因隔离实机脚本把输出写入 `build/artreviewfinal`，默认输出目录为空而提前失败。没有代码错误，随后用标准 Wrapper 重建并完成同一核对。

## 新任务监督｜2026-12-28 06:33 UTC

- 已建立独立 worktree `D:/Develop/mushoku-task-bugfix-20261228`，分支 `fix/chant-mist-lance-bugs`，基于 `main@e2b846a`。主会话不直接改正式源码。
- `mastery_gate` 负责洛琪希截短达到后仍需截短训练才能进入鲁迪式无咏唱，并做撤修失败/恢复通过回归。
- `mist_instances` 负责同一世界可创建多个浓雾，逐片到期和扣魔，并做撤修失败/恢复通过回归。
- `lance_hold` 负责取消土枪按住 R 连续垒高与连续扣魔，只更新介绍文字并做撤修失败/恢复通过回归。
- 下一步：等待三 Agent 提交，核对冲突，统一运行必要测试，再检查红绿证据和最终工作树。暂不合并 main。
- `mist_instances` 检查确认 BlizzardStorm 与 CumulonimbusEntity 已支持同一施法者多实例，BurningPlace 仍是独立单环实现，未扩大本任务范围。浓雾改为每世界 List、每片独立 id，客户端按 id 保存。
- `mastery_gate` 已提交 `dd49f47`。`ChantPlan.forCaster` 现要求 shortened 达到阈值才开放 silent，`runs/chant-qa/mastery-gate/red.log` 记录撤修后 3 项失败，`green.log` 记录恢复后 BUILD SUCCESSFUL。


## 七个优化分支整合｜2026-12-29

- 已合入本地 `main@fc0f1f8`｜`feature/exodus-flame-optimization`、`feature/earth-pillar-optimization`、`feature/waterball-thumbnail`、`feature/chant-365`、`feature/mana-hud`、`feature/fireball-fireworks`、`feature/confinement-barrier-optimization` 七个 tip 均已核验为主线祖先。远端未推送。
- 冲突预检｜七支都从 `ea8a9ae` 分叉。交接文档有预期冲突，产品/检查冲突集中在 `dev/exodus/java/ExodusCheck.java`、`dev/confinement/java/ConfinementCheck.java`、`ConfinementGameTests.java`。已合并两套行为，驱动和 GameTest 使用 `ChantMastery.THRESHOLD`，未丢石材挡停、固定落点、双端移动或禁魔检查。
- 新增组合契约｜`tests/contracts.py:check_optimization_merge` 同时检查 365 次门槛、狱炎白名单与石材挡停、土落弹碎岩沙尘、水弹 96×96 资源、魔力槽窄屏布局、火球弹烟花服务端到客户端路径和封锁结界双端入口。
- 回归证明｜临时把候选树 `ChantMastery.THRESHOLD = 365` 改为 20，`python tests/contracts.py --root D:/Develop/mtr-integration-optimization` 退出 1，命中新增整合契约。恢复原字节后同命令退出 0，SHA-256 恢复一致。红测日志 `D:/Develop/mtr-integration-optimization-red2.log`，绿测日志 `D:/Develop/mtr-integration-optimization-green2.log`。
- 候选验证｜Wrapper `test build` 通过，契约通过，独立 `runGameTestServer` 为 187/187 通过。JDK 21.0.13。仍有 Gradle 弃用提示与首次专服自动生成 `server.properties` 提示。
- skill 已更新｜`D:/Skill/skills/merge-branch-runtime-repair/SKILL.md` 增加七支优化接线检查、撤修红绿证明和冲突合并记录规矩。
- 最终主树复核｜`main` 干净，七支 tip 祖先核验全部为 0。主树正式 JAR `build/libs/mushoku_tensei_reborn-0.1.0.jar` SHA-256 为 `D5CE04EED3E82FA9BDA2E5FBBFD03FE6E4524865F43DA45BC45B40790630F9AC`。预检、冲突路径和验证结果见 `runs/merge-seven-optimization-preflight.log`、`runs/merge-seven-optimization-main-build.log`、`runs/merge-seven-optimization-main-contracts.log`、`runs/merge-seven-optimization-main-gametest.log`。
