# scripts 目录

`scripts/` 只放**治理/生成**脚本；`tools/` 放仓库检查、数据链、预置包构建等 Node 工具。两者不互相复制。

| 脚本 | 作用 | 何时跑 |
|---|---|---|
| `governance/check_core.py` | V2.0-Core 结构门禁（AGENTS/STATE/TASK/证据/HANDOFF/STATUS） | 每次 session 开工、提交前 |
| `governance/check_evidence.py` | 任务图 `done` 证据门禁：UI 图强制入库文件；repo 图允许可验证 commit/tag | 改任务图/证据后、CI |
| `governance/render_status.py` | 从 `STATE.json` 生成 `STATUS.md`，不手写看板 | 改 STATE 后 |
| `governance/check_all.ps1` | 一键跑 core + evidence + 8 个 node 门禁 | 夜间/提交前 |

## 证据规则

- `workflow/ui-1to1-closeout-tasks.json` 是**交付图**：`done` 的每条 evidence 必须是仓库内、已 `git add` 的文件；`build/` 不接受。
- `workflow/repo-consolidation-tasks.json` 是**维护日志**：允许可验证的 commit hash / tag；命令类 legacy evidence 只 warn。
- 缺证据的 UI 任务降级为 `doing`，不补假图；G1 门禁随之为 `DOING`。

## 常用命令

```powershell
python scripts/governance/check_core.py --json
python scripts/governance/check_evidence.py --json
node tools/progress.js --check
node tools/validate-dashboard.js
node tools/check_freshness.js
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
.\gradlew.bat :app:lintDebug
```
