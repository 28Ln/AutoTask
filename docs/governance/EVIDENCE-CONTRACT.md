# 证据契约：runId / traceId / taskId / signalId（P1-05）

> 目的：一次执行能说清“哪个任务、哪次触发、哪步失败、证据在哪”。
> 当前状态：契约与样例已定义；**真实执行链仍为 0 样本**，样例是合成的，不得当真实运行记录。
> 最后更新：2026-12-02

## 1. 四元组

| ID | 格式 | 谁生成 | 生命周期 | 作用 |
|---|---|---|---|---|
| `runId` | `RUN-YYYYMMDD-HHMMSS-XXXX` | 执行器，每次尝试生成 | 一次执行尝试内不变；重跑必须新 ID | 定位“这一次”运行 |
| `traceId` | `TRC-` + 16 位小写十六进制 | 触发入口（SignalHub / 定时 / 手动） | 一次触发链内不变，可跨多个 `runId` | 串起触发→分发→执行→证据 |
| `taskId` | 项目任务 ID（`AT-...` / `RC-...` / `GOV-...`），或工作流任务 ID | 任务注册表 / 工作流 | 随任务定义稳定 | 定位“哪个任务” |
| `signalId` | 外部 `signal_id`，或服务端生成的 `SIG-YYYYMMDD-NNNN` | 外部调用方 / SignalHub | 幂等窗口内唯一；重试必须复用 | 定位“哪次触发”，并做幂等 |

约束：

- `runId` 全局唯一；同一 `runId` 不允许出现两条不同结果的证据。
- `traceId` 在一次触发链内相同；跨链必须不同。
- `taskId` 必须能在 `registry/task-registry.json` 或两张活跃任务图中找到。
- `signalId` 只在信号触发时必填；定时/手动触发写 `null` 并注明 `trigger=schedule|manual`。
- 四条 ID 都不允许包含用户隐私、token、账号、本机绝对路径。

## 2. 证据记录

最小记录：

```json
{
  "schema_version": "1.0.0",
  "run_id": "RUN-20261202-112000-A1B2",
  "trace_id": "TRC-0123456789abcdef",
  "task_id": "AT-1TO1-005",
  "signal_id": "SIG-20261202-0001",
  "status": "succeeded",
  "started_at": "2026-12-02T11:20:00+08:00",
  "finished_at": "2026-12-02T11:20:04+08:00",
  "artifacts": ["docs/audit/2026-12-02-full-inventory.md"],
  "checksum": "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
  "app_version": "2.1.0-fusion",
  "engine_version": 1,
  "metrics": { "steps": 4, "failed_steps": 0 },
  "note": "synthetic example; not a real run"
}
```

字段：

| 字段 | 必填 | 说明 |
|---|---|---|
| `schema_version` | 是 | `1.0.0` |
| `run_id` | 是 | 见上表 |
| `trace_id` | 是 | 见上表 |
| `task_id` | 是 | 见上表 |
| `signal_id` | 是 | 信号触发必填；非信号触发写 `null` |
| `status` | 是 | `running` / `succeeded` / `failed` / `blocked` / `cancelled` |
| `started_at` / `finished_at` | 是 | ISO 8601 带时区 |
| `artifacts` | 是 | 证据文件/截图/日志路径数组，至少 1 项 |
| `checksum` | 是 | 对 `artifacts` 清单拼接后的 SHA-256；空清单不允许 |
| `app_version` / `engine_version` | 否 | 便于跨版本复现 |
| `metrics` | 否 | 步数、失败步数、耗时等 |
| `error` | 否 | 失败时的错误码/摘要，不写堆栈全文 |

## 3. 与现有实现的关系

- `SignalHub` 已有 `signal_id` 幂等键和 `/healthz` 计数；`SignalContract` 已把请求/响应固定下来。
- `runId` / `traceId` **当前引擎尚未生成**；本契约先固定格式和字段，接入点放在 P2/P3 的执行记录任务。
- 在接入前，不允许把任何“计划中的 run”写成真实证据；`docs/audit/` 里已有的记录是人工审计，不是本契约的运行记录。

## 4. 校验

- Schema：`docs/governance/schemas/evidence.schema.json`
- 样例：`docs/governance/examples/evidence-sample.json`
- 门禁：`node tools/governance/check_governance.js` 的 `evidence contract` 项。

## 5. 第一条真实运行的门槛

1. 触发入口生成 `traceId`，执行器生成 `runId`。
2. 任务执行每一步记录 `step_index/status/duration`，失败写 `error`。
3. 结束后把 `artifacts` 写盘并计算 `checksum`。
4. 用本 schema 校验；不通过不算证据。
5. 真机跑一条非交易任务，作为第一个非合成样本。
