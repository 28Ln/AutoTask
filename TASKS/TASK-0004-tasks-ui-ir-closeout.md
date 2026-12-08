# TASK-0004：tasks 页 UI IR 对齐收口

- 状态：`done`（范围仅 `tasks normal + tasks48` 与 `tasks empty + 0-tasks` 两对 @390x844 dark UI IR gate PASS）
- 完成范围：`tasks normal + tasks48（48 任务 / 6 组）@390x844 dark` 的第一对，以及 `tasks empty + 0-tasks @390x844 dark` 的第二对 HTML/Android 运行时 UI IR gate；不铺 14 页，不把两对 PASS 写成 `tasks` 整页 1:1 完成。
- 基线：`main @ 8c11463`（工作区含 2026-12-04/05 UI IR 未提交改动）
- 关联：`TASKS/TASK-0003-ui-ir-home-closeout.md`、`design/final/contract/tasks.contract.json`、`workflow/ui-ir-align.ps1`、`AT-1TO1-009`

## 目标

把已经跑通的 `home` UI IR 链路复制到 `tasks` 页：先冻结 `tasks` 的 contract / state / fixture，再抓同一 `screenState + dataFixture + viewport + theme` 的 HTML 与 Android 运行时 IR，跑出可复核的 diff 与 gate。只有 gate 真通过，才允许把 `TASK-0004` 标 `done`；`AT-1TO1-009` 不因本任务自动变成 `done`。

本任务只做两对：`normal + tasks48`（HTML `taskData` 48 条；Android debug fixture `files/ui_fixture.mode=tasks48`，48 条 / 6 组）与 `empty + 0-tasks`（HTML `state=empty` 零计数 + 列表内空态；Android fixture `empty`）。不一次性铺 14 页，也不把 `0-tasks` 冒充 48。

## 验收

- [x] `tasks.contract.json` 每个进入 gate 的 section 同时有 `htmlSelector` 与 `androidIds`；没有桥接键的 section 不进入 gate。
- [x] `stateModel` 明确区分 `screenState` 与 `dataFixture`，至少定义 `normal / empty / loading / error / denied`。
- [x] gate 输出 `comparable=true`。
- [x] gate 输出 `missingSections=0`。
- [x] gate 输出 `geometryMismatch=0`。
- [x] gate 输出 `touchFailures html=0 / android=0`。
- [x] `check-ui-contract` 对本 contract 为 0 FAIL（WARN 必须写进报告）。
- [x] Android 侧证据来自 `uiautomator dump` 运行时 dump，不是静态 XML 猜可见性。
- [x] fixture 使用后删除，清理后恢复截图存在（0 tasks，证明 fixture 已删除）。
- [x] `python scripts/governance/check_core.py --json` 0 FAIL；第 1 节全部门禁复跑通过。
- [x] 更新 `EVIDENCE/2026-12-05/task-0004/REPORT.md`、`STATE.json`、`HANDOFF.md`；`AT-1TO1-009` 保持 `doing`，除非其完整验收也满足。

## 不做

- 不改 `tasker-engine` 语义，不改 `.xtsk` schema。
- 不用 `minHeight` / 固定高度把内容裁掉来凑几何；结构差异先归因为“设计口径冲突”。
- 不把静态 XML 当运行时可见性；不拿 `build/` 当交付证据。
- 不把 `textMismatch` / `fontMismatch` 静默删掉；它们只允许作为 WARN 并写进报告。
- gate 没通过就写 PASS；不 commit / push。
- 不把 14 页 1:1 从 0/14 改成 1/14，除非整页 10/10 证据齐全。

## 证据

- 任务卡：`TASKS/TASK-0004-tasks-ui-ir-closeout.md`
- contract：`design/final/contract/tasks.contract.json`
- HTML 截图：`EVIDENCE/2026-12-05/task-0004/html-tasks-normal-390x844-dark.png`
- Android dump / 截图：`EVIDENCE/2026-12-05/task-0004/android-tasks-normal-tasks48.xml`、`android-tasks-normal-390x844.png`
- gate 目录：`EVIDENCE/2026-12-05/task-0004/gate-tasks-normal-tasks48/`
- empty HTML 截图：`EVIDENCE/2026-12-05/task-0004/html-tasks-empty-390x844-dark.png`
- empty Android dump / 截图：`EVIDENCE/2026-12-05/task-0004/android-tasks-empty-0tasks.xml`、`android-tasks-empty-390x844.png`
- empty gate 目录：`EVIDENCE/2026-12-05/task-0004/gate-tasks-empty-0tasks/`
- empty 并排图：`EVIDENCE/2026-12-05/task-0004/html-vs-android-tasks-empty-390.png`
- fixture 清理后恢复（0 tasks）：`EVIDENCE/2026-12-05/task-0004/android-tasks-restored-390x844.png`
- 报告：`EVIDENCE/2026-12-05/task-0004/REPORT.md`
- contract 校验：`docs/audit/evidence/1to1/2026-12-05/tasks-contract-check.json`

## 结果

- gate：`comparable=true`、`missingSections=0`、`geometryMismatch=0`、`touchFailures html=0/android=0`、`check-ui-contract 21 PASS / 2 WARN / 0 FAIL`、exit 0。
- WARN：`textMismatchSections=6`（HTML 样例任务 vs Android fixture 的「示例任务 N」，内容差异）；`geometryUnavailable=footer/empty`（两态均不在视口）；字体两侧 unknown 不硬判。
- 第二对 empty：`comparable=true`、`missingSections=0`、`geometryMismatch=0`、`touchFailures html=0/android=0`、`check-ui-contract 21 PASS / 2 WARN / 0 FAIL`、exit 0；`textMismatchSections=4`（管理按钮提取口径、搜索 placeholder、横向滚动第五个 chip、HTML 管理模式提示），`geometryUnavailable=row/footer`。
- 边界：只覆盖 `normal + tasks48` 与 `empty + 0-tasks @390x844 dark`；`AT-1TO1-009` 仍 `doing`，其 loading/error/denied、360/420、light、分页与首屏行数验收未完成；1:1 仍 0/14。
- 报告：`EVIDENCE/2026-12-05/task-0004/REPORT.md`
- contract 校验：`docs/audit/evidence/1to1/2026-12-05/tasks-contract-check.json`。

## 阶段清单

- [x] P0 任务冻结：建卡、登记 `STATE.json`、确认基线（7 条门禁全 PASS）。
- [x] P1 contract：`tasks.contract.json` + 桥接键（运行时 `R.id.autotask_tasks_*`，无布局 XML 的程序化页面）。
- [x] P2 抓取：HTML 精确视口截图 + IR；Android fixture `tasks48` 的 runtime dump + 截图；fixture 清理。
- [x] P3 gate：`workflow/ui-ir-align.ps1` 一对复跑，诚实记录四个指标。
- [x] P4 修差异：状态/可见性 → 48dp → 页面 inset 与 section 结构 → 字号 → 文案（动态日期/计数进 WARN）。
- [x] P5 收口：gate 到 0/0/0/0 才标 `done`；否则保持 `in_progress` 并写归因。
- [x] P6 第二对：`tasks empty + 0-tasks @390x844 dark`；HTML 改为保留 head/search/filter/list、零计数、列表内空态；Android fixture `empty`；gate PASS（geometry=0 / missing=0 / touch=0/0）。

优先级：P0–P5 顺序执行。P4 若遇到“原型卡片化 vs 生产扁平行”这类设计口径冲突，先记录冲突与实测 delta，不擅自把生产布局改写成另一套视觉。

