# HANDOFF · 施法与 K 面板合入 main · 2026-12-28

## 当前状态

- 本地 main 已合入修复分支 fix/chant-mist-lance-bugs@440fa61 与面板分支 feature/k-panel-backdrop@89f677a，保留分支，未推送。远端 main 为 e2b846a。合并提交依次为 c87b534、913450f。b306a65 补面板修复和回归，5b708ee 补验收命令。此后仅更新进度与交接。
- [正式包](build/libs/mushoku_tensei_reborn-0.1.0.jar) 的哈希见 [NOTES](NOTES.md)。本地主树强制重编和三套运行配置更新完成，129/129 单测、106/106 独立服、源码与 JAR 契约均通过。未加载测试驱动的普通客户端使用隔离目录启动、加载模组和资源后正常退出。
- 本机 [证据目录](runs/capture/merge-20261228/) 包含 main-* 日志、final-check.log、[面板实机图](runs/capture/merge-20261228/K-panel.png) 和 [修复前后对照](runs/capture/merge-20261228/K-before-after.png)。对照图上旧下新。截图为同一版本的隔离菜单测例，未进个人存档，未验公网与第三方光影。

## 已改文件

- 施法分支保留逐档练习、浓雾与火环按次同步、多云共存和土枪按一次只升一次。浓雾与火环使用第 2 版协议，联机两端都要更新。存档格式保持。
- K 面板保留研习册背景、独立按钮、九系七阶、三段进度、八术插图与六个中文书名。MagicPanel、PanelLayout 和 PaperScreen 修正当前术空间、换系回目录的详情、极窄窗口的缩放与点击。
- 入口在 [AGENTS](AGENTS.md)、[README](README.md)、tests/contracts.py、PanelLayoutTest 和 dev/panel/。外部 D:/Skill 的 merge-branch-runtime-repair 已更新，提交 d22cb86、9cb91cb，技能校验通过。

## 待办

- 本任务无待办和运行中的验收进程。若只核查本次结果，可查看 [主树审计](runs/capture/merge-20261228/main-audit.log) 和 [撤修及还原证据](runs/capture/merge-20261228/proof.log)。之后如有改动，按实际影响面重验。

## 踩过的坑

- 旧修复树 fix/casting-progression-and-recasts@120754f 与 440fa61 的 src 相同，后者有额外契约。旧树的两份未提交记录未动。仅 NOTES 和 HANDOFF 发生过内容冲突，合并后的双语键逐项匹配两边的并集。
- 原标题判断在面板宽 308 时给当前术留下 −4 像素。熟练度页选火再回目录会沿用水弹详情。保留检查只还原两份界面实现后，独立客户端明确报出这两项错误，恢复后五种尺寸均过。命令见 [开发与验证](README.md#开发与验证)。
- 面板检查使用独立的项目缓存和构建目录。使用普通客户端输出核对正式包。候选树首启会生成 server.properties，主树独立服正常保存退出。临时工作树已撤除，候选运行记录在证据目录的 candidate/runs/。
