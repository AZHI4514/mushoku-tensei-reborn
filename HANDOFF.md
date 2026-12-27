# HANDOFF · main 合并雷光、属性教科书与土砦支撑 · 2026-12-27

## 当前状态

- `feature/k-panel-ui-and-textbooks` 的提交 `5431112` 已快进进入 `main`。
- `feature/lightning` 的提交 `18337fe` 已解决 README 与 `tests/contracts.py` 冲突，并提交为合并提交 `e569a4a`。
- 当前正在合入 `feature/earth-fortress-support-blocks` 的提交 `e157905`。土砦 Java、GameTest、规格和 README 已合并，`HANDOFF.md` 与 `NOTES.md` 的文本冲突正在清理。
- 目前已保留六本属性教科书、四张 K 面板法术图、王级雷光、土枪、旧土砦和新的整座结构支撑判定。

## 已解决的合并冲突

- README 同时保留属性教科书说明、K 面板缩略图说明和雷光玩法说明。
- `tests/contracts.py` 同时保留六本教科书资源、土系图标和 `water_lightning` 咒文及 JAR 检查。
- `MagicPanel.java` 同时保留通用 `spellArt` 缩略图选择器和雷光专属参数面板。
- 双语语言文件已自动合并并通过 JSON 解析检查。

## 待办

- 清理本次土砦分支的交接文本冲突并提交合并结果。
- 从合并后的 `main` 重新运行 `test`、`build`、`python tests/contracts.py`、JAR 契约和独立 `runGameTestServer`。
- 重新生成 main 工作树的 `prepare*Run` 运行元数据，确认 Java 21、模组加载和运行路径正确。
- 完成后检查所有相关 worktree、`git diff --check` 和工作区干净状态。

## 相关 worktree

- 主工作树：`D:/Develop/mushoku-tensei-reborn`，目标分支 `main`。
- lighting：`feature/lightning`，已提交，独立 worktree 仍保留。
- K 面板：`feature/k-panel-ui-and-textbooks`，已提交，独立 worktree 仍保留。
- 土砦支撑：`feature/earth-fortress-support-blocks`，已提交，独立 worktree 仍保留。
- 土枪：`feature/earth-lance`，已在 main 历史中，独立 worktree 仍保留。

## 验证范围与限制

- lighting 分支在合并前已通过 `test`、`compileGameTestJava`、独立 GameTest Server 64/64、契约检查和 `git diff --check`。
- 土砦支撑分支在合并前已通过 `test`、构建、契约检查和独立 GameTest Server 64/64。
- K 面板分支在合并前已通过 `test`、构建、契约检查和独立 GameTest Server 63/63。
- 合并后的 main 必须重新验证，不能把分支验证直接当成合并后验证。
- 个人存档、其他显卡、外部光影和高延迟联机仍属于未验范围。

## 踩过的坑

- 合并后不要复用 feature worktree 的 `build` 输出。必须从 main 重新执行匹配的 `prepare*Run` 和 Wrapper 任务。
- `Level.ExplosionInteraction.NONE` 仍可能伤害和击退实体，雷光终击保留客户端粒子表现，服务端只结算一次水属性伤害。
