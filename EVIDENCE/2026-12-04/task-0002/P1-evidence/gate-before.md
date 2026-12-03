# P1 证据门禁：修复前观测

首次运行 `python scripts/governance/check_evidence.py` 时，规则是“所有 done 的 evidence 必须是入库文件”。结果：

## UI 交付图 `workflow/ui-1to1-closeout-tasks.json`

| 任务 | 原 evidence | 失败原因 | 处理 |
|---|---|---|---|
| `AT-1TO1-003` | `grep textSize fragment_workbench.xml = 0 raw sp`（prose） | 不是路径 | 落成 `docs/audit/evidence/1to1/g0/2026-12-04-textsize-tokens.md`，保留 `done` |
| `AT-1TO1-004` | `build/1to1/g1-overlay/` | `build/` 不入库 | 降级 `doing`，evidence 改为 `ui-states/sheet-create-390.png`、`sheet-retention-390.png` |
| `AT-1TO1-005` | `build/1to1/g1-input/` | `build/` 不入库 | 降级 `doing`，evidence 改为 `templates-filter-daily-390.png`、`logs-filter-fail-390.png` |
| `AT-1TO1-006` | `build/1to1/g1-motion/` | `build/` 不入库 | 降级 `doing`，evidence 改为 `motion-evidence.txt` |
| `AT-1TO1-007` | `design/final/ICON_MAP.md` + `build/1to1/g1-icons/` | `build/` 不入库 | 降级 `doing`，evidence 改为 `design/final/ICON_MAP.md` |

## 维护图 `workflow/repo-consolidation-tasks.json`

`RC-002/007/012/013` 的 evidence 是 `git diff --stat`、commit hash、tag 等维护日志，不是文件。处理：**不伪造文件**；脚本区分“交付图/维护图”——交付图严格文件，维护图允许可验证 commit/tag，命令类只 warn。

## 结论

- 修复后 `check_evidence.py --json`：**0 FAIL，25 WARN**（9 条 repo legacy + 16 条 UI doing/todo 的未完成证据）。
- 5 个 UI `done` 中：003 补成可点开证据；004-007 诚实降级 `doing`，G1 从 `PASS` 改 `DOING`，计数 3 done / 10 doing / 9 todo。
- 首次运行的原始 JSON 未保留，本文件记录的是当时实际失败项；修复后的原始 JSON 见 `gate-after.json`。
