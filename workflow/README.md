# Workflow 索引

> 活跃任务图只放这里。设计包里的 workflow 只作历史交接，不再作为执行入口。

## 1. 当前：`repo-hygiene`

- 编排：`repo-hygiene.yaml`
- 任务：`repo-hygiene-tasks.json`
- 校验：

```powershell
.\workflow\validate-workflow.ps1 `
  -TasksFile .\workflow\repo-hygiene-tasks.json
```

- 卫生门禁：

```powershell
node tools/check_repo_hygiene.js
```

五个 Gate：

| Gate | 目标 | 解锁 |
|---|---|---|
| H0 | 唯一事实源 + 跟踪清理 + 归档 | H1 |
| H1 | AI 规则收敛 + 历史只读 | H2 |
| H2 | AppConfig / AppLogger / AppError | H3 |
| H3 | 模块边界 + 目录收敛 + 生成物清理 | H4 |
| H4 | 基线验证 + 卫生总门禁 | UI Workflow |

## 2. UI：`ui-platform-v2`

UI 全量实现已 **ACTIVE**：G0 done（5/5），G1 READY。旧 5 tab 保留回滚，新壳 4 tab 与 14 路由分阶段落地。

- `workflow/ui-platform-v2.yaml`
- `workflow/ui-platform-v2-tasks.json`
- `workflow/ui/README.md`
- `design/final/IMPLEMENTATION_PLAN.md`

状态：`AT-UI-000/001/002/025/027` done；`AT-UI-003` READY；`AT-UI-026/017` 依赖 003。G0 证据见 `docs/00-canon/PROGRESS.md` 与 `TRUTH.md`；进入 G1 需 gate 审批。

## 3. 规则

- 一个任务一个 owner；跨模块改动拆任务。
- 任务状态只写 `todo / doing / done / blocked`。
- 不做工时估算；用 Gate/READY/evidence。
- 任务完成必须更新 `docs/00-canon/PROGRESS.md`；事实回填 `TRUTH.md`；债务变化回填 `LEDGER.md`。
- 生成物（build、截图、导出表）不进入活跃任务图。
