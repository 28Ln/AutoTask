# Agent 调用记录（P1-03）

> 目的：任何一次 Agent 委派/调用都能从一条记录追到任务、调用方、产出和证据。
> 当前是**文件记录**，不是运行时自动埋点；由 orchestrator 在每次委派结束时追加，先保证可审计，再谈自动化。
> 最后更新：2026-12-02

## 1. 记录位置与格式

- 唯一日志：`registry/invocation-log.jsonl`
- 一行一条 JSON，UTF-8，追加写，不修改历史行。
- 记录失败也要写，`status=failed|blocked`，不能只记录成功。
- 不写密钥、token、账号、本机绝对路径；artifact 用仓库相对路径或可访问 URL。

## 2. 字段

| 字段 | 必填 | 说明 |
|---|---|---|
| `schema_version` | 是 | 当前 `1.0.0` |
| `request_id` | 是 | 一次委派的唯一 ID，格式 `REQ-YYYYMMDD-NNN`，全日志唯一 |
| `task_id` | 是 | 治理任务 ID（`GOV-P1-02`）或工作流任务 ID（`AT-1TO1-005`） |
| `caller` | 是 | 调用方角色 ID，必须在 `registry/agent-registry.json` 中 |
| `target` | 是 | 被调用方角色 ID，或 `tool:<name>` / `human:<role>` |
| `status` | 是 | `requested` / `running` / `succeeded` / `failed` / `blocked` / `cancelled` |
| `started_at` | 是 | ISO 8601，带时区，例如 `2026-12-02T10:00:00+08:00` |
| `finished_at` | 是 | ISO 8601；未结束时等于 `started_at` 并写 `status=running` |
| `artifacts` | 是 | 产出文件/链接数组，至少 1 项；本地路径必须存在 |
| `evidence` | 是 | 可复现的命令或证据摘要数组，至少 1 项 |
| `notes` | 否 | 失败原因、回滚点、后续动作 |

## 3. 状态与边界

- `requested`：已登记但未开始；`running`：执行中；`succeeded`：验收命令通过；`failed`：执行失败；`blocked`：外部依赖缺失；`cancelled`：主动取消。
- 一个 `request_id` 只对应一次委派；同一任务多次委派用不同 `request_id`。
- `task_id` 必须能在 `registry/task-registry.json` 或两张活跃任务图中找到；找不到就是脏记录。
- 这不是产品运行日志；真实任务运行证据走 P1-05 的 `runId/traceId/taskId/signalId` 四元组。

## 4. 第一条真实记录

P1-01、P1-02、P1-03/04/05 已写入 `registry/invocation-log.jsonl`，共 3 条：

```json
{"schema_version":"1.0.0","request_id":"REQ-20261202-001","task_id":"GOV-P1-01","caller":"AGT-AUTOTASK-ORCH-001","target":"AGT-AUTOTASK-FOUND-001","status":"succeeded","started_at":"2026-12-02T09:30:00+08:00","finished_at":"2026-12-02T10:10:00+08:00","artifacts":["docs/governance/schemas/task-package.schema.json"],"evidence":["node tools/governance/validate_xtsk.js app/src/main/assets/presets.xtsks --self-test => PASS"],"notes":"任务包 v1/v2 结构层"}
```

校验：`node tools/governance/check_governance.js` 的 `agent invocation log` 项。
