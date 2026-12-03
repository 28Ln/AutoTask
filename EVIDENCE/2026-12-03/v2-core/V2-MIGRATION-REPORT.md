# V2.0-Core 迁移报告

- 项目：`PRJ-AUTOTASK-001` / AutoTask
- 日期：2026-12-03
- 基线：`main @ bf4d0c3a76da82ac548677a1f57f010f2d35f5d1`
- 结论：**V2.0-Core 完成；`check_core.py` 0 FAIL，1 WARN；业务代码零改动。**
- 声明：未 commit、未 push；等人工确认后再提交。

## 1. 只读审计

| 项 | 迁移前 |
|---|---|
| `AGENTS.md` | 317 行 / 15,669 字节 |
| `PROJECT.md` / `STATE.json` / `TASKS/` / `EVIDENCE/` / `HANDOFF.md` / `STATUS.md` | 无 |
| 治理入口 | `tools/governance/check_governance.js` |
| 现有真值 | `docs/00-canon/TRUTH.md`、`docs/00-canon/PROGRESS.md` |
| registry / manifests | 已有，结构不动 |
| `tools/` | 18 个脚本，未移动、未改名 |
| CI | `.github/workflows/android.yml`，无 V2.0 Core 步骤 |

## 2. 改动文件（全部为治理文件）

- `AGENTS.md`：压到 87 行；旧细节归档到 `docs/governance/AGENTS-DETAILS.md`。
- `PROJECT.md`：新增；五节齐全。
- `STATE.json`：新增；`schema_version=2.0`、`phase=migration`、`current_milestone=M-V2-CORE`。
- `TASKS/README.md`、`TASKS/TASK-0001-v2-core.md`：新增；任务卡四节齐全。
- `EVIDENCE/README.md`、`EVIDENCE/2026-12-03/v2-core/`：新增；证据目录。
- `HANDOFF.md`：新增；含下一步 3 件。
- `STATUS.md`：由 `render_status.py` 从 `STATE.json` 生成。
- `scripts/governance/check_core.py`、`scripts/governance/render_status.py`：复制自 V2.0 规范。
- `.github/workflows/android.yml`：新增 V2.0 Core 门禁步骤。
- `docs/00-canon/PROGRESS.md`、`workflow/progress-state.json`：因新增受控文件后重新生成进度；内容仍是当前视图。
- `docs/governance/AGENTS-DETAILS.md`：旧 `AGENTS.md` 细节归档，不是第二入口。

业务代码、`tasker-engine/`、`registry/`、`manifests/`、`tools/` 均未改动。

## 3. 门禁结果

| 门禁 | 结果 |
|---|---|
| `python scripts/governance/check_core.py --json` | **19 PASS / 1 WARN / 0 FAIL**，退出码 0 |
| `node tools/governance/check_governance.js` | **23/23 PASS** |
| `node tools/check_repo_hygiene.js` | **PASS**，TRACKED 1306 |
| `node tools/check_root_whitelist.js` | **PASS** |
| `node tools/progress.js --check` | **PASS** |
| `node tools/validate-dashboard.js` | **PASS** |
| `node tools/check_freshness.js` | **PASS** |
| `node tools/check_presets.js app/src/main/assets/presets.xtsks` | **ALL INVARIANTS PASS** |

`check_core.py` 的唯一 WARN 是 `root_clutter`，13 项：Gradle 模块目录（`assists/`、`assists-log/`、`assists-mp/`、`assists-opcv/`、`coroutine-ui-automator/`、`hidden-apis/`、`shared-library/`、`tasker-engine/`、`ui-automator/`、`workflow/`）和本地忽略项（`debug.keystore`、`local.properties`、`skills-lock.json`）。这是固定门禁的允许目录清单未覆盖 Gradle 模块导致，不是本次新增杂物；未删除、未移动。0 FAIL。

## 4. 验收核对

- [x] `check_core.py` 0 FAIL。
- [x] 6 个必选工件齐全。
- [x] `AGENTS.md` 87 行，≤120。
- [x] `STATUS.md` 由 `STATE.json` 生成，未手写。
- [x] `V2-MIGRATION-REPORT.md` 在 `EVIDENCE/2026-12-03/v2-core/`。
- [x] `git diff --stat` 只包含治理文件；业务代码零改动。
- [x] `HANDOFF.md` 有下一步 3 件。

## 5. 风险与边界

- `check_core.py` 的 `root_clutter` 仍是 WARN；要让 WARN 归零，需要调整固定门禁的 Gradle 模块白名单，属于 Full 阶段，不在本轮。
- 为让 `check_root_whitelist.js` 看到新增根文件，使用了 `git add -N`（intent-to-add）；没有暂存内容、没有 commit。提交时正常 `git add` 即可。
- G2 设备证据仍缺 arm64 真机（D01/D02/D03）；不阻塞 V2.0-Core，但阻塞后续 1:1 验收。
- 本轮没有做 Full 阶段：文档合并、脚本分组、临时文件清理、历史 artifacts 整理。
- 1:1 仍 0/14，G2 仍未过；不得把本次门禁通过写成业务已交付。

## 6. 下一步 3 件

1. 人工确认 `PROJECT.md` 的意图、用户、不做什么和验收原则。
2. 在干净副本复跑 `check_core.py` 与现有数据链门禁。
3. 恢复 `AT-1TO1-011`（G2 详情页 1:1），再按依赖做 012。
