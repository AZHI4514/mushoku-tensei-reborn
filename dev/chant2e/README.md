# 2e 实机复拍

仅在独立测试世界使用。脚本会搭石台、清测试玩家背包、调魔力、传送和测试死亡。开发源集复用 2c 输入驱动及 2d 云与落雷记录器，禁止用这套初始化脚本打正式包。

1. 在 `runs/chant2e/server` 准备已获许可的本地测试服。仅监听 `127.0.0.1:25572`，离线测试名为 `StormA`、`StormB`，两人均需测试服指令权限。使用独立客户端目录 `runs/chant2e/StormA` 与 `StormB`，关闭失焦暂停，跳过首次引导。客户端资源需已缓存。将 `ffmpeg` 加入 PATH 或设置 `CHANT_FFMPEG` 为可执行文件的完整路径。
2. 从仓库根目录运行 `.\dev\chant2e\record.ps1 -Take server01 -Server`，等日志出现 `Done` 后，在另一终端依次执行下列命令。首次 `base` 搭台并学术，后续各轮以选中水弹开场。结束后在专用服输入 `stop`。

```powershell
.\dev\chant2e\record.ps1 -Take base01 -Scene base
.\dev\chant2e\record.ps1 -Take scene01 -Scene scene
.\dev\chant2e\record.ps1 -Take pair01 -Scene pair
.\dev\chant2e\record.ps1 -Take final01 -Scene final
.\dev\chant2e\record.ps1 -Take fps30_repeat -Scene fps
.\dev\chant2e\record.ps1 -Take fps60_repeat -Scene fps
.\dev\chant2e\record.ps1 -Take fps120_repeat -Scene fps
```

`runs/capture/2e/<Take>` 保存视频、逐帧文本、输入与同步日志。MP4 以 60 帧每秒封装，每个渲染帧对应一帧视频。文本前三列为从 0 起的帧号、实际间隔毫秒、带帧内插值的世界 tick。玩家名后记录咏唱 tick 与抬臂权重，负值表示已停止咏唱。`groups` 计入当前句和仍在退场的句子，中英文合计一组。`added` 与 `live` 为共享粒子预算本帧新增数和自定义存活数。帧间隔包含读回、编码和双开开销。
