# HANDOFF · 2026-12-26

## 当前状态

- 从 `main@dd1f1c8` 已有的近地风效继续，用户最新要求已落地。水汽从地面延伸至实际云底，起手即与积雨云同时出现，随同一半径扩大或消散。草叶仍在成功发动后贴地掠过。
- 本机最新预览 `runs/capture/2d/storm-vapour-growth.mp4` 为 39 秒无声实机录像。0–20 秒为完整咏唱，21 秒近云底，24 秒地面，29 秒云外，31 秒起另一次施法提前松手。旧的 `storm-ground-flow.mp4` 只展示近地版。
- 正式包 `build/libs/mushoku_tensei_reborn-0.1.0.jar` 已重建，81 项 JUnit、38 项独立 GameTest、源码与成品契约均通过。离屏和隔离双端证据见 [NOTES](NOTES.md)。

## 已改文件

- 本轮 `ClientStorm.java`、`StormRenderTypes.java`、`StormPlan.java` 和 `cumulonimbus_cloud.fsh` 区分随云形成的水汽与发动才出现的草叶，提前更新地表，分别采样近地细节和地表到云底之间的薄雾。雨幕和末雷结算不变。
- `StormPlanTest.java` 增加连续扩展和衔接回归。`StormEvidence.java` 的可选逐帧录制覆盖起手、中断和发动。同步四份根文档 `README.md`、`RULES.md`、`NOTES.md`、`HANDOFF.md`。
- 开工已有近地草叶、着色器接口与契约等未提交改动，保留原暂存的 `dev/storm2d/gust.txt`，未另行暂存、提交或切换分支。

## 待办

- 本次改动与验证完成。用户个人存档和其他光影环境未实测。

## 踩过的坑

- `gustPassPeak` 统计独立草叶绘制，水汽在云体积通道内。仅靠草叶计数无法判断咏唱期的水汽。小云盘路径短且晴空亮，已补偿早期水汽的可见度。
- 本地 `build/ColumnProbe.java` 用于离屏测试，`build/vapour-cast.txt`、`build/vapour-watch.txt` 对应隔离平地双端。只在本地测试服使用，施法者脚本含 `stop`。取证脚本不打进正式包。
- 最终测试的成功、取消记录分别为 `637ec3f6`、`b374336b`。单端偶有漏帧，预览使用旁观端 C+1–400 和其他连续实拍帧。
