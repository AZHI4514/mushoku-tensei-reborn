# HANDOFF · 土落弹 Earth Pillar · 2026-12-29

## 当前状态

- 工作树 `D:/Develop/mtr-earth-pillar`，分支 `feature/earth-pillar`，从本地 `main@dffa5e8` 创建。功能、源码、实机验收驱动与检查提交 `38123dd`。后续仅交接文档。**用户要求只报告，不合并、不推送。**
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) · [实机录像](runs/capture/pillar/earth-pillar.mp4) · [凝聚到撞击](runs/capture/pillar/sequence.jpg) · [玻璃拦截](runs/capture/pillar/roof.png) · [K 面板](runs/capture/pillar/MagicPanel.png) · [土魔术教科书](runs/capture/pillar/PrimerScreen.png)。上述构建和取证仅本机保留，玩家图已入 [README](README.md)。
- `/mushoku spell learn @s mushoku_tensei_reborn:earth_pillar` 授术，土书可查看。K 面板土系中级第二页，加入快捷栏，V 选术。按住 R，成功时瞄准 48 格内目标或地面。耗魔 20，完整、截短、无咏唱与冷却分别为 160/10、60/10、6/20 tick。设定无专属咒文，采用用户选定的三段项目补写，[来源与规格](docs/specs/2026-12-29-earth-pillar.md)。
- 服务器在目标脚下高度上方 10 格形成直径 4 格巨岩，22 tick 聚合后加速竖落。落点固定，可以闪避。每个直接砸中的目标一次 20 点基础伤害，保留原版减伤和友军保护。实块与升起的土枪能拦，地形保持。无有效瞄点或生成空间不足不收费。没有凭空开放土书学习。
- [成品审计](runs/capture/pillar/audit.log) 226 个产品类、106 份资源与最终客户端逐字节一致。SHA-256 `694a541804f9affff79b3e72dee265ef165f5865b066d8b1288b8252907d0996`。JDK 21，Wrapper 定向单测 7/7，[独立服](runs/capture/pillar/games.log) 7/7，[补验](runs/capture/pillar/extra.log) 3/3，完整 GameTest 编译、build -x test、[源码与正式 JAR 契约](runs/capture/pillar/jar.log) 通过。独立服分批只发现相关用例，未重复无关套件。
- [实机最终结果](runs/capture/pillar/live-final.log) 1162 帧，生存 R 取消、完整念完、切换第一与第三人称、扣魔和命中、模拟另一施法者、顶面拦截和退场均通过。[书页和面板](runs/capture/pillar/descriptions.tsv) 36 组，含三档、三宽度、两种语言与改键，另查三土术 HUD、咏文真实加载和两张截图。

## 已改文件

- `Spell`、`ModEntities`、`SpellEffects`、正式数据和两种语言登记同名 ID。动作与文字在 `ClientChant`、`ChantResources`，共用介绍和像素图在 `MagicUi`、`PaperScreen`。没有增加附件或修改土枪、土砦门槛。
- `PillarPlan` 计算下落与球体接触距离，`EarthPillarEntity` 管选点、拦截、结算和追踪，`EarthPillarRenderer`、`PillarMesh`、两张原创贴图负责聚岩、蓝环、石块与扬尘。许可在 `META-INF/licenses/orbital-laser.txt`。GitHub 直拉中断后使用同一 origin 的干净本地副本 `bd5351c9`，按 MIT 改写 `mod/shaders/strike.wgsl` 分束与轨迹。
- `tests/contracts.py`、`PillarPlanTest`、`EarthPillarGameTests`、`ChantWindowGameTests` 及 `dev/panel`、`dev/pillar`。面板入口加 `-PpillarOnly`。实景入口见 `dev/pillar/check.gradle`，仅查低视角用 `-PimpactOnly`，导出逐刻原始图加 `-PrecordPillar`。均使用一次性目录。

## 待办

- 本轮无实现待办。主线预检无冲突。若未来另获合并授权，再按当时分支顶点核对 [最终预检](runs/capture/pillar/preflight.json)。当前分支从未执行合并。
- [功能提交快照](runs/capture/pillar/feature-preflight.json) 对土针鼠 `b842f3d` 和结界 `71f5abc`，产品冲突均为 `ChantResources`、`PaperScreen` 和两个语言文件，另分别为 `ModEntities`、Orbital Laser 许可。三方要同时保留注册、咏文、插图和各自学习规则。其他分支尚未提交的文件仅列为可能冲突。
- 没有进入个人存档。旁观使用同一集成服模拟另一施法者，未验公网双机、第三方光影和领地模组。画面对照使用实机原始帧的像素测量，浏览器不支持 file 预览。最终录像 70–396 刻，采到 326 帧，咏唱前段第 90 刻未采到，保留原时长，不影响两次落岩。

## 踩过的坑

- 同一 tick 能穿过活板门和猪背。服务端先算实体与方块的接触距离，再让较近的方块拦截。只撤 `distance < block` 后，唯一测试明确报穿顶伤猪，恢复相同生产字节后 1/1。[撤修证据](runs/capture/pillar/roof-proof.log)。
- 初版纯水平冲击波在低视角几乎看不到。固定像素断言，只换回原渲染器，308 个有效帧中撞击亮边为 0，退出 1。恢复有高度的前缘后 293 帧，撞击 1956、散场 0，退出 0。[画面撤修](runs/capture/pillar/visual-proof.log)。最终完整录像中地面 2110、屋顶 2141，散场 0。
- 正式法术已超过十门，`Map.of` 最多十对，面板验收字典使用 `Map.ofEntries`。快捷栏仍为十格。服务端首轮新建目录出现一次 server.properties 尚不存在提示，后续生成正常。
