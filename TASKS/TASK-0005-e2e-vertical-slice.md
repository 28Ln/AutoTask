# TASK-0005 单条非交易任务真实 E2E

- 状态：in_progress
- 日期：2026-12-07
- 主战场：AutoTask only

## 目标

用 `示例：执行动作和自定义手势` 跑通一条非交易任务的真实闭环：

`导入/定义 → 触发 → 执行 → 运行记录 → 日志/Run 展示`

并在同一台设备上留下可复现的证据，而不是“看起来跑了”。

## 验收

1. `ServiceStarterDialog` 启动服务后不再因 `dismiss()` 崩溃，应用进程和无障碍服务保持存活。
2. 服务以 worker mode 连接，平台 live bar 显示 `A11Y 已连接 / ENGINE 运行中`，稳定 10 分钟。
3. 模板页导入 4 个示例任务，任务库显示 `4 TASKS · 1 GROUPS`。
4. `示例：执行动作和自定义手势` 详情显示 7 个步骤。
5. 点击“立即运行 → 确认”后，设备上出现真实界面动作（桌面、通知栏、最近任务方向）。
6. `files/runs/runs.jsonl` 出现 ≥1 条记录，包含 `taskId`、`startedAt`、`endedAt`、`successful`。
7. Run 页能看到该记录；任务详情“最近运行”不再是“从未运行”；日志页能看到对应记录。
8. 构造一次失败路径：Run 状态为 failed，且快照/错误日志可打开。
9. 证据在 `EVIDENCE/2026-12-07/e2e-01/`，含屏幕录制、`runs.jsonl` 原文、Run/日志页截图。
10. `check_core`、`check_governance`、`check_evidence` 仍 PASS；`metrics.real_e2e` 只在第 6–8 条全部满足后改为 1。

## 不做

- 不做 14 页全量 1:1。
- 不接币安真实下单。
- 不做 v2 任务包迁移。
- 不重构 D26 引擎。
- 不用模拟器/fixture 冒充真机/E1。
- 不新增第三个活跃 `workflow/*-tasks.json`。
- 不在修 P0 的同一个 commit 里夹带 UI 改版。

## 证据

- `EVIDENCE/2026-12-07/e2e-01/REPORT.md`
- `.../service-fixed.png`
- `.../tasks-4.png`
- `.../detail-7-steps.png`
- `.../service-connected.png`
- `.../run-confirm.png`
- `.../run-after.png`
- `.../runs.jsonl`
- `.../run-page.png`
- `.../logs-page.png`
- `.../failed-run.png`
- `.../run.mp4`

## 当前进展

- 2026-12-06：示例包 4 个任务已导入；服务一度连接；任务触发后出现真实界面跳转。
- 2026-12-06：**未生成** `files/runs/runs.jsonl`，Run 页无记录，Phase 1 仍 FAIL。
- 2026-12-06：发现 P0：`ServiceStarterDialog.kt:93` 的 `dismiss()` 在 `onSaveInstanceState` 后抛出 `IllegalStateException`，进程被杀、无障碍服务被系统关闭。
- 2026-12-07：修复 P0-A `dismissSafely()`；发现并修复 P0-B `App.appTheme` 弱引用 GC 崩溃；`assembleDebug` + `install -r` 通过。
- 2026-12-07：worker mode 打通，livebar `A11Y 已连接 / ENGINE 运行中`；`files/runs/runs.jsonl` 生成 646 条真实记录（43 成功 / 603 失败，常驻触发循环，口径见 REPORT）。
- 2026-12-07：Run 页、失败详情、toast/录屏证据已归档；单链路冲刺 **90/100**（G3、G8 各 5/10）。
- 2026-12-07：**仍未完成**：目标任务 `示例：执行动作和自定义手势` 未真正运行；独立日志正文页缺失；`real_e2e` 不改为 1；任务保持 `in_progress`。
