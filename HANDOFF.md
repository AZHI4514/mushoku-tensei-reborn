# HANDOFF · 七分支已合入本地 main · 2026-12-29

## 当前状态

### 接续任务｜狱炎火弹不熔化石头类方块

- 独立 worktree：`D:/Develop/mtr-exodus-flame-optimization`
- 分支：`feature/exodus-flame-optimization`
- 基点：`main@ea8a9ae`
- 功能提交：`e376dff`
- 状态：已完成，未合并、未推送

本轮将狱炎火弹的连续熔穿限制为白名单中的土壤、树木、植被等材料。移除 `exodus_meltable` 中的基岩标签、砂岩、陶瓦、方解石、滴水石和末地石。`ExodusTerrain.meltable` 再拒绝两组基岩标签及同类代表方块，避免数据包重新扩展标签后熔穿石头。遇到石头类方块仍在该位置停止，停止点威力 5 原版爆炸没有改动。README、双语提示、规则账本和同名规格已同步。

新增回归入口如下。

- `tests/contracts.py` 检查石质标签不会回到白名单，并保留土木材料。
- `ExodusFlameGameTests.exodusDoesNotMeltStoneFamily` 覆盖 12 种石质材料，确认方块保留且后方泥土没有被越过。
- 撤修证明见 `runs/capture/exodus-flame-optimization/`。旧白名单退出 1，恢复后退出 0。

已验证 `ExodusFlameTest`、10/10 狱炎定向 GameTest、`build` 和源码/JAR 契约。主树既有全量测试和客户端实机结果沿用交接记录，本轮未重复执行。没有 UI 或施法表现变化。

最终检查只报告，不合并 `main`。继续工作时先查看本段和 `NOTES.md` 当前条目。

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

## 已改文件

- 玩法与注册在 `src/main`。整合修复 `c7dda38` 让 EarthPillarEntity 的瞄准射线包含远端，保留最近遮挡和原结算。说明、学习方式与实机图见 [README](README.md)，最新玩法裁决看 [RULES](RULES.md)。
- `tests/contracts.py`、`src/gameTest`、`dev/panel` 和 `dev/hedgehog` 保留分支检查，补齐施法分发、跨书学习、满栏换术、弹体与界壁、读书后的真实回包。窄屏实机场次使用 `.\gradlew.bat --offline --project-cache-dir .gradle/hedgehogCheck -I dev/hedgehog/check.gradle -PnarrowStudy runClient`。
- 本机 `D:/Skill/skills/merge-branch-runtime-repair` 的入口、清单和 UI 已更新，保留原有编辑，未提交外部技能库。[技能验证](runs/capture/merge-seven-20261229/skill-final.log) · [逐项进度](NOTES.md)

## 待办

本轮无剩余待合并项。未推送，远端最后核对为 `dffa5e8`。保留七条来源分支、`D:/Develop/mtr-integration-7` 和 `D:/Develop/mtr-integration-7-proof`。构建与取证目录由 Git 忽略。未进入个人存档，未测公网多人、第三方光影和领地模组。Wrapper 9.2.1 报弃用提示，未升级 Gradle。

## 踩过的坑

- 土落弹测试里，整数 48 与单精度眼高相加会把样本舍入到射程以内。改用双精度并断言真实距离。撤掉修复能同时抓到生物和方块端点漏判，恢复后 11/11，48.001 格仍拒绝。[端点证据](runs/capture/merge-seven-20261229/pillar-proof.log)
- 土落弹加入后土针鼠移到第 4 章。按同步 ID 定位，宽屏翻 3 次，窄屏翻 7 次到学习键。恢复旧算法分别命中 [学错章](runs/capture/merge-seven-20261229/book-proof.log) 和 [右页按钮缺失](runs/capture/merge-seven-20261229/narrow-proof.log)。只看介绍页会漏掉后者。
- [六组快速契约回退](runs/capture/merge-seven-20261229/fast-final.log) 覆盖漏注册、错接效果、误开整阶、直学与固定页数。接手时先读 [恢复证据](runs/capture/merge-seven-20261229/resume.log)，以最新窄屏检查补充原翻页检查。
- 按用户裁决，狱炎火弹穿过两侧界壁，阵内目标只受一次 36 点伤害。大火球在近壁爆炸。两次后仍禁魔。模拟狱炎被挡、撤掉土针鼠直学均触发对应断言，[恢复后 3/3](runs/capture/merge-seven-20261229/combined-proof.log)。
- 直接调用 `shot.tick()` 让火球弹的计时停在首步。改为 `tickNonPassenger` 后，分别撤计时推进和界壁碰撞，前者命中停滞，后者命中火球弹、火断和土针鼠越界，[逐次恢复均 3/3](runs/capture/merge-seven-20261229/wall-proof.log)。未扩大范围伤害、地刺或地形效果的隔绝规则。
