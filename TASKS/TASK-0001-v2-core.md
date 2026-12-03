# TASK-0001: V2.0-Core 迁移

## 目标

把 AutoTask 的根入口、状态、任务卡、证据、交接和看板切到 V2.0-Core 契约；业务代码零改动。

## 验收

- [x] `python scripts/governance/check_core.py --json` 为 0 FAIL。
- [x] `AGENTS.md` 不超过 120 行，H1 为 `# AGENTS.md — AutoTask 的唯一 agent 入口`。
- [x] 6 个必选工件齐全：`PROJECT.md`、`STATE.json`、`TASKS/`、`EVIDENCE/`、`HANDOFF.md`、`STATUS.md`。
- [x] `STATUS.md` 由 `STATE.json` 生成，不手写。
- [x] 业务代码零改动；`git diff` 只包含治理文件。
- [x] `V2-MIGRATION-REPORT.md` 写在 `EVIDENCE/2026-12-03/v2-core/`。

## 不做

- 不移动 `tools/` 下的 18 个脚本；新门禁只放 `scripts/governance/`。
- 不改 `registry/`、`manifests/` 的现有结构。
- 不做 Full 阶段的文档合并、脚本分组和临时文件清理。
- 不改业务功能、任务图、`tasker-engine` 语义。

## 证据

- 证据目录：`EVIDENCE/2026-12-03/v2-core/`
- 必须包含：`check_core.json`、`git-status.txt`、`V2-MIGRATION-REPORT.md`

## 状态

- 状态：`done`
- Owner：AI
- 开始：2026-12-03
- 完成：2026-12-03
