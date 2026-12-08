# Workflow 索引

> 活跃任务图只放这里。每个领域只保留一个任务图；旧图已从工作树移除，历史在 git。

## 0. 进度单一源

- 机器状态：`workflow/progress-state.json`，由 `node tools/progress.js` 生成。
- 人读入口：`docs/00-canon/PROGRESS.md`，同一脚本维护自动块。
- 门禁：`node tools/progress.js --check`；任务数、HEAD、证据路径或看板快照过期即失败。

## 1. 仓库收口：`repo-consolidation`

- 编排：`repo-consolidation.yaml`
- 任务：`repo-consolidation-tasks.json`
- Gate：C0 唯一版本清理 → C1 生产对齐切片 → C2 canon/看板 → C3 真实测试 → C4 分批交付 → C5 最终收敛（C0–C5 PASS；14 条中 14 done / 0 doing）
- 交付：`fc15a6c` 清理 / `484d075` 生产切片 / `48af897` canon+看板 / `24858c5` C4 记录 / `593220e` 公式修正 / `319d5de` 进度机器源 + x86_64 debug；tag `consolidation-2026-12-02`

```powershell
.\workflow\validate-workflow.ps1 `
  -TasksFile .\workflow\repo-consolidation-tasks.json
```

## 2. UI 1:1：`ui-1to1-closeout`

- 编排：`ui-1to1-closeout.yaml`
- 任务：`ui-1to1-closeout-tasks.json`
- 状态：G0 PASS；001–003 done；004 doing（模板包详情 sheet 已落地，其余 14 个 sheet 待做）；005/007 READY；1:1 仍 0/14 达标
- 构图契约：`design/final/ANDROID_1TO1_COMPOSITION.md`
- 设计基准：`design/final/autotask-ui-final-v2.html`
- UI IR 桥：`G2.5` PASS；`workflow/ui-ir-align.ps1` 在 home empty、tasks normal+tasks48、tasks empty+0-tasks 各跑出 `missing=0 / geometry=0 / touch=0/0`，gate exit 0；仅代表三个单状态 vertical slice，下一步补 tasks 其余状态与真机证据。方案：`docs/audit/2026-12-04-ui-alignment-workflow.md`

```powershell
.\workflow\validate-workflow.ps1 `
  -TasksFile .\workflow\ui-1to1-closeout-tasks.json
```

## 3. 单链路 E2E：8 小时冲刺

- Runbook：`8h-sprint-2026-12-07.md`
- 任务卡：`TASKS/TASK-0005-e2e-vertical-slice.md`
- 评分：`EVIDENCE/2026-12-07/8h-sprint/SCORECARD.md`
- 目标：一条非交易任务跑通 导入/定义 → 触发 → 执行 → 运行记录 → 日志/Run 展示；没有 `runs.jsonl` 不算通过。
- 当前：G1 P0 已修，G2 编译安装 PASS；G3 livebar 状态源、G6–G8 真实记录仍未过。

## 4. 最终收敛：C5

- 任务：`RC-014`（`repo-consolidation` 最后一条）
- 目标：`main` 已包含 `master` 并删除本地 `master`；旧 30 任务 UI 计划与 UI v2 发布说明移入 `docs/archive/`；canon + governance + 两张活跃图成为唯一当前真值；全门禁后提交推送。
- 不删审计证据，不改 `tasker-engine` 语义，不把 1:1 写成已交付。

## 4. 规则

- 一个任务一个 owner；跨模块改动拆任务。
- 任务状态只写 `todo / doing / done / blocked`。
- 不做工时估算；用 Gate/READY/evidence。
- 任务完成必须更新 `docs/00-canon/PROGRESS.md`；事实回填 `TRUTH.md`；债务变化回填 `LEDGER.md`。
- 生成物（build、截图、导出表）不进入活跃任务图。
- 旧 `ui-platform-v2`、`repo-hygiene`、`delivery-state.json` 与三份旧 Prompt 已移除；需要追溯时读 git。
- `rsi.ps1` / `device-cycle.ps1` / `cross-test.ps1` 等保留为设备侧工具，不是活跃 Gate；发布门禁以 `docs/RELEASE.md` §2 为准。
