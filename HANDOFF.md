# HANDOFF · 2026-12-26

## 当前状态

- 真实隔离客户端验收已完成。最终轮次先让 StormA 旁观端预热并等待风暴，再启动 StormB 施法端，避免首轮旁观端启动过慢导致错过云体。
- 两客户端均在 `NVIDIA GeForce RTX 5060 Laptop GPU`、OpenGL 4.6.0 NVIDIA 610.47、1280×720 上运行。最终风暴 UUID 为 `f1cfb215-8fc5-4bef-87de-74da6b385ed4`。
- C0–C399 覆盖起手与咏唱扩展，S1–S545 覆盖发动、风雾/植被与雨帘，S560–S570 覆盖唯一末雷，S675/S700/S1280 覆盖散场。关键帧均有 `volumePassPeak=1 weatherPassPeak=1 gustPassPeak=1`，末雷帧有 `boltPeak=1` 和唯一收包 HITS。
- 取证目录 `runs/capture/2d/acceptance-20261226/` 含 51 张 1280×720 PNG、筛选帧日志、服务端日志与两客户端启动日志。自定义三个 GLSL 没有编译或链接错误，日志中唯一 ShaderInstance 警告来自无关的原版实体发光 shader。
- 正式包 `build/libs/mushoku_tensei_reborn-0.1.0.jar` 已重建，81 项 JUnit、38 项独立 GameTest、源码与成品契约均通过。

## 已改文件

- 本轮 `ClientStorm.java`、`StormRenderTypes.java`、`StormPlan.java` 和 `cumulonimbus_cloud.fsh` 区分随云形成的水汽与发动才出现的草叶，提前更新地表，分别采样近地细节和地表到云底之间的薄雾。雨幕和末雷结算不变。
- `StormPlanTest.java` 增加连续扩展和衔接回归。`StormEvidence.java` 的可选逐帧录制覆盖起手、中断和发动。同步四份根文档 `README.md`、`RULES.md`、`NOTES.md`、`HANDOFF.md`。
- 开工已有近地草叶、着色器接口与契约等未提交改动，保留原暂存的 `dev/storm2d/gust.txt`，未另行暂存、提交或切换分支。
- 新增本地验收取证目录 `runs/capture/2d/acceptance-20261226/`，未进入正式 JAR。

## 待办

- 本次改动与真实客户端验收完成。用户个人存档、其他显卡和外部光影环境未实测。

## 踩过的坑

- `gustPassPeak` 统计独立草叶绘制，水汽在云体积通道内。仅靠草叶计数无法判断咏唱期的水汽。小云盘路径短且晴空亮，已补偿早期水汽的可见度。
- 本地 `build/ColumnProbe.java` 用于离屏测试，`build/vapour-cast.txt`、`build/vapour-watch.txt` 对应隔离平地双端。只在本地测试服使用，施法者脚本含 `stop`。取证脚本不打进正式包。
- 最终测试的成功、取消记录分别为 `637ec3f6`、`b374336b`。单端偶有漏帧，预览使用旁观端 C+1–400 和其他连续实拍帧。
- 首轮重新启动时旁观端晚于施法端加入，未纳入最终证据。第二轮先启动旁观端并确认其待命后再施法，完整取到四个验收节点。
