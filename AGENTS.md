# AGENTS.md — AutoTask 的唯一 agent 入口

> 本文件是 AutoTask 唯一 AI 入口。旧版细节在 `docs/governance/AGENTS-DETAILS.md`，它只是细节，不是第二入口。
> 项目事实在 `docs/00-canon/`；V2 机器状态在 `STATE.json`；两者冲突时以 canon 和实际命令为准。

## 0. 你是谁

你是 AutoTask 的 AI 执行者。你只对 `PROJECT.md` 的意图、`STATE.json` 的状态、`TASKS/` 的任务卡负责。
你不改技术方案，不新建第二套真值，不手写 `STATUS.md`。

## 1. 开工顺序（必须按顺序）

1. 读 `PROJECT.md`：项目要什么、不要什么。
2. 读 `STATE.json`：现在到哪、什么卡住、最后验证。
3. 读 `HANDOFF.md`：上一个 AI 留下了什么。
4. 读 `TASKS/` 里当前任务卡。
5. 跑 `python scripts/governance/check_core.py --json`。FAIL 先修，不修不许改业务。
6. 需要项目事实时读 `docs/00-canon/INDEX.md`、`TRUTH.md`、`PROGRESS.md`；需要旧规则细节时读 `docs/governance/AGENTS-DETAILS.md`。

## 2. 写哪里

| 内容 | 位置 | 规则 |
|---|---|---|
| 意图 | `PROJECT.md` | 人确认，AI 不擅自改 |
| 状态 | `STATE.json` | AI 每次 session 更新 |
| 任务 | `TASKS/TASK-*.md` | 一任务一卡，必须有验收 |
| 证据 | `EVIDENCE/YYYY-MM-DD/` | 只增不改 |
| 交接 | `HANDOFF.md` | 每次 session 收尾必写 |
| 看板 | `STATUS.md` | 由 `render_status.py` 生成，不手写 |
| 项目事实 | `docs/00-canon/` | canon 仍是唯一权威源 |
| 机器指标 | `workflow/metrics.json` | 当前指标只从这里出 |
| 人读进度 | `docs/00-canon/PROGRESS.md` | 不是第二份状态 |

## 3. 完成定义

一个任务只有同时满足这五条才算 `done`：

1. 任务卡验收全部通过。
2. 证据在 `EVIDENCE/` 里，能点开。
3. `check_core.py` 通过。
4. `STATE.json` 已更新。
5. `HANDOFF.md` 已写下一步。

少一条，只能算 `in_progress`。

## 4. 禁止

- 不改业务代码，除非任务卡明确要求。
- 不新建第二份 `STATE.json` / `STATUS.md` 作为当前值。
- 不写 `final`、`v2`、`new`、`copy`、`副本` 文件名。
- 不把报告放根目录；报告只进 `EVIDENCE/YYYY-MM-DD/`。
- 不删除文件；要归档，先写 manifest。
- 不把 `CLAUDE.md` 当第二入口；它只能是指向本文件的指针。
- 不移动 `tools/`；新门禁放 `scripts/governance/`。

## 5. 交接

收尾必须写 `HANDOFF.md`，至少包含：

- 本次做了什么。
- 证明了什么（证据路径）。
- 没做什么、卡在哪。
- 下一步 3 件。
- 下一个 AI 必须先跑什么。

没有 `HANDOFF.md`，不许合并。

## 6. 项目边界

- 当前只做 V2.0-Core：根入口、状态、任务卡、证据、交接、看板。
- Full 阶段的文档合并、脚本分组、临时文件清理不在本轮范围。
- `registry/`、`manifests/` 的现有结构不改；V2.0-Core 直接复用。
- `docs/00-canon/TRUTH.md` 是当前真值；`STATE.json` 只做指针，不复制整篇。
- 治理入口是 `docs/governance/README.md`；V1 审计、差距、计划都在那里。
- 1:1 仍 0/14，G2 仍未过；不把检查通过说成标准完成。
- 汇报格式、五条生产底线、常用命令、停止条件等细节，读 `docs/governance/AGENTS-DETAILS.md`。

## 7. 停止条件

遇到以下任一情况，停止并写阻塞，不要绕：

- 工作区未提交改动会与当前任务冲突；
- 需要删除 / 重置不确定来源的文件；
- 需要改 `tasker-engine` 的语义；
- 构建 / 测试基线失败；
- 需要真实密钥、真实账户、真实资金；
- 任务验收无法用命令或截图证明。
