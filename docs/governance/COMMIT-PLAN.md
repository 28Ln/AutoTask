# COMMIT-PLAN — AutoTask 只读清账侦察（2026-12-08）

> 快照：T1 11:13:37（55 条=32 M+23 ??，staged 0）→ T2 11:22:06（同）→ T3 11:26:19（56 条=32 M+24 ??）→ T4 11:30:14（56 条，staged 0）；HEAD 全程 `8c11463`。
> 全程只读 git（status/diff/log/ls-files/show），未 add/commit/stash/checkout/reset/push。逐文件清单见 `EVIDENCE/2026-12-08/commit-plan/inventory.json`（221 条，safe 全 true）；扫描细节见同目录 `SECRET-SCAN.md`。
> ⚠ 侦察期间另一进程在写 2026-12-08 G3/G4 工作流（10 个漂移文件，见 §4.1），**不纳入下表批次**；每批 add 前必须重跑 `git status --porcelain` 复核。

## 1. 批次表（按负责人指定顺序；⚠ 为强制依赖调整，详见 §5）

| 批次 | 组名 / 一句话目的 | 文件数 | git add 具体路径 | 建议 commit message | 提交前门禁 |
|---|---|---:|---|---|---|
| B1 | 证据入库：12-04~07 UI IR 门禁、fresh audit、8h e2e | 95 | `EVIDENCE/2026-12-04/task-0003/` `EVIDENCE/2026-12-04/ui-ir-research/` `EVIDENCE/2026-12-05/` `EVIDENCE/2026-12-06/` `EVIDENCE/2026-12-07/`（可按日期拆 1a–1d） | `docs(evidence): record UI IR gates, fresh audit and 8h e2e sprint` | G-ev G-core |
| B2a | CI/门禁修复：freshness 旧模式 | 1 | `tools/check_freshness.js` | `fix(gate): refresh stale G1 PASS pattern in freshness check` | G-fresh |
| B2b ⚠ | registry/manifests 重生成（governance 门禁数据） | 2 | `registry/task-registry.json` `manifests/asset-manifest.json` | `chore(registry): regenerate task registry and asset manifest for G2.5` | G-reg G-gov（**必须在 B4a 后**） |
| B3a | board 控制室：六视图看板+生成器+数据副本 | 27 | `docs/board/` | `docs(board): add six-view baseline control room and generator` | G-board |
| B3b | board/docs 派生数据：canon、看板、CSV、workflow 机器状态 | 9 | `docs/00-canon/INDEX.md` `docs/00-canon/PROGRESS.md` `docs/00-canon/TRUTH.md` `docs/PROJECT_STATUS.html` `docs/exports/AutoTask-progress-2026-12-02.csv` `docs/governance/GAP-ANALYSIS.md` `workflow/metrics.json` `workflow/progress-state.json` `workflow/ui-1to1-closeout-state.json` | `docs(progress): sync G2.5 metrics, canon, dashboard and workflow state` | G-prog G-dash G-fresh G-gov |
| B4a | design 原型：home/tasks 对齐 G2.5 生产规模 | 1 | `design/final/autotask-ui-final-v2.html` | `feat(design): align prototype home/tasks to G2.5 production scale` | G-uiir |
| B4b | design 契约：home/tasks 契约 + IR schema | 5 | `design/final/contract/README.md` `design/final/contract/RULER.md` `design/final/contract/home.contract.json` `design/final/contract/tasks.contract.json` `design/final/ir/` | `feat(design): add home/tasks UI contracts and IR schema` | G-uiir |
| B4c | UI IR 工具 + G2.5 门禁 harness（yaml/ps1） | 10 | `tools/ui-ir/README.md` `tools/ui-ir/diff-ir.js` `tools/ui-ir/extract-android-runtime.js` `tools/ui-ir/extract-android.js` `tools/ui-ir/extract-html.js` `tools/audit/capture-html-viewport.js` `tools/audit/check-ui-contract.js` `workflow/ui-ir-align.ps1` `workflow/ui-1to1-closeout.yaml` `workflow/README.md` | `feat(ui-ir): add IR extract/diff tools and G2.5 gate harness` | G-js G-uiir |
| B4d | workflow 任务图：8h sprint runbook | 1 | `workflow/8h-sprint-2026-12-07.md` | `docs(workflow): add 8h e2e sprint runbook` | G-core |
| B4e | app P0 崩溃修复：主题弱引用、异步 dismiss | 3 | `app/src/main/java/top/xjunz/tasker/App.kt` `app/src/main/java/top/xjunz/tasker/ui/base/BaseBottomSheetDialog.kt` `app/src/main/java/top/xjunz/tasker/ui/service/ServiceStarterDialog.kt` | `fix(app): harden theme reference and async dialog dismiss` | G-app |
| B4f | app 1:1 对齐：home/tasks/livebar + 稳定 id | 9 | `app/src/main/java/top/xjunz/tasker/ui/platform/PlatformMainActivity.kt` `app/src/main/java/top/xjunz/tasker/ui/platform/PlatformPageFragment.kt` `app/src/main/java/top/xjunz/tasker/ui/platform/pages/PlatformFilterRow.kt` `app/src/main/java/top/xjunz/tasker/ui/home/PlatformWorkbenchSection.kt` `app/src/main/java/top/xjunz/tasker/ui/platform/tasks/PlatformTaskListSection.kt` `app/src/main/res/layout/fragment_workbench.xml` `app/src/main/res/layout/item_task_row.xml` `app/src/main/res/values/ids.xml` `app/src/main/res/values/strings_autotask.xml` | `feat(app): align home/tasks surfaces and livebar to G2.5 contract` | G-app |
| B4g | 任务卡：TASK-0003/0004/0005 | 3 | `TASKS/TASK-0003-ui-ir-home-closeout.md` `TASKS/TASK-0004-tasks-ui-ir-closeout.md` `TASKS/TASK-0005-e2e-vertical-slice.md` | `docs(tasks): add TASK-0003/0004/0005 closeout cards` | G-core G-ev |
| B4h | docs 审计：3 份审计 md + 审计证据 + 归档 | 40 | `docs/audit/INDEX.md` `docs/audit/2026-12-04-home-alignment-audit.md` `docs/audit/2026-12-04-ui-alignment-workflow.md` `docs/audit/2026-12-06-reverse-proof-audit.md` `docs/audit/evidence/1to1/2026-12-04/` `docs/audit/evidence/1to1/2026-12-05/` `docs/archive/2026-12-06/` | `docs(audit): record UI IR alignment audits, evidence and archived briefs` | G-ev G-core |
| B4i ⚠ | 治理新尺子（12-08 新建，待确认） | 1 | `docs/governance/MEASUREMENT-RULES.md` | `docs(governance): add G1-G5 measurement rules`（建议，需负责人确认） | G-core |
| B5 | 收尾状态：STATE/STATUS/HANDOFF/AI-HANDOFF | 4 | `STATE.json` `STATUS.md` `HANDOFF.md` `docs/governance/AI-HANDOFF.md` | `chore(state): checkpoint G2.5 and 8h sprint handoff` | G-render G-core G-ev G-gov G-fresh G-dash G-prog G-repo |

合计 211 个文件（inventory 221 条 = 211 + 10 漂移）。禁止 `git add -A`；逐批 `git add <表内路径>`，不用 `--no-verify`。

## 2. 门禁图例（CI 等价，来自 `.github/workflows/android.yml` 与 HANDOFF）

- G-core：`python scripts/governance/check_core.py --json`；G-ev：`python scripts/governance/check_evidence.py --json`；G-gov：`node tools/governance/check_governance.js`；G-fresh：`node tools/check_freshness.js`；G-dash：`node tools/validate-dashboard.js`；G-prog：`node tools/progress.js --check`；G-repo：`node tools/check_repo.js` + `node tools/check_repo_hygiene.js` + `node tools/check_root_whitelist.js` + `node tools/check_presets.js`；G-reg：`node tools/governance/build_registry.js`；G-board：`python docs/board/generate_baseline.py --check`；G-js：对 B4c 全部 js 跑 `node --check`；G-uiir：`node tools/audit/check-ui-contract.js --contract design/final/contract/home.contract.json`（tasks 同理；完整命令见 `workflow/ui-1to1-closeout.yaml` G2.5）；G-app：`.\gradlew.bat :app:assembleDebug --console=plain` 与 `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test --no-daemon`；G-render：`python scripts/governance/render_status.py`（STATUS.md 由脚本生成，不手写）。

## 3. 安全检查结论

无硬命中：无私钥/证书、无 AKIA/sk-/ghp_/Bearer/密钥赋值、无 `build/`/apk/aab/jks/local.properties、无 >2MB 文件（最大 713,754 B）。卫生项（私有仓可接受、公开前脱敏）：17 个证据 JSON 含本机绝对路径（`file:///` 前缀）源字段，2 个 md 含本机路径示例；真机序列号 `RPT0220428003767` 出现在 STATE/HANDOFF/TRUTH/AI-HANDOFF/CSV/board data 等；`ssh://git@...` 为远端 URL 误报。详见 `SECRET-SCAN.md`。

## 4. 已裁决（2026-12-08 复盘；原“待人工确认”条目）

> 裁决日期：2026-12-08。原则：证据只增不删、用户文件不动、本任务不执行 git add/commit/push；以下为书面裁决与处置动作，实际提交由负责人按 §1 批次表执行。依据均为仓库内可复现命令（`git ls-files` / `git log` / `Get-FileHash` / `git show`）。

### 4.0 裁决汇总

| 条目 | 结论 | 处置动作 |
|---|---|---|
| §4.1 侦察期活跃漂移（10 文件 + RULER.md/governance.json 改写） | 做（已入库） | 不再单独成批；已随 `36f53a6`/`6933328`/`5814316`/`fc75b0e` 等提交；后续新漂移按独立主题批处理 |
| §4.2 B4i `MEASUREMENT-RULES.md` | 做（已入库） | 随 `fc75b0e` 入库，依赖文件已先落地，无悬空引用 |
| §4.3 两组完全重复证据文件 | 保留（不删除、不去重） | 两份原件保留，本节索引同一 SHA-256；未来 manifest 仅可加别名/索引 |
| §4.4 本机路径 / 设备序列号 | 部分做（本轮不脱敏） | 私有仓保留原样；公开前新增脱敏副本，不删原件 |
| §4.5 B1 是否纳入 `EVIDENCE/2026-12-04` | 做（纳入，不剔除） | 已跟踪入库；B1 维持 12-04~07 全量 |
| §4.6 LF→CRLF 整文件重写 | 接受（整文件随主题提交） | 不做换行归一化拆分；commit message 注明；本轮不做换行转换 |


1. **侦察期活跃漂移（10 文件，未入表）**：`EVIDENCE/2026-12-08/g3-bindings/{REPORT.md,bindings-summary.json}`、`EVIDENCE/2026-12-08/g4-eval/{SUMMARY.md,g4-state.json}`、`design/final/contract/{thresholds.json,home.bindings.json,tasks.bindings.json,anchor-binding.schema.json}`、`tools/ui-ir/{bind_anchors.py,g4_eval.py}`；另 `design/final/contract/RULER.md`、`docs/board/data/governance.json` 在窗口内被改写（字节数未变）。属 2026-12-08 G3/G4 测量工作流（MEASUREMENT-RULES.md 落地），与 12-04~07 主题不同；需负责人确认随本计划提交还是等该工作流收尾单独成批。

> **裁决（2026-12-08）｜结论：做（已入库，不再单独成批）**
> 依据：`git ls-files` 显示 10 个漂移文件与 `design/final/contract/RULER.md`、`docs/board/data/governance.json` 均已被跟踪；`git log --oneline -- <paths>` 显示它们分别随 `36f53a6`（契约/阈值/绑定账）、`6933328`（`bind_anchors.py`/`g4_eval.py`）、`5814316`（G3/G4 证据）、`fc75b0e`（MEASUREMENT-RULES.md 与本计划）、`b6ce96e`/`b9bfe68`/`a35d282`（看板数据与 CI 记录）入库；当前 HEAD=`a35d282`。
> 处置动作：§1 批次表作为 2026-12-08 侦察快照保留，实际提交以 `git log` 为准；若后续再出现 G3/G4 工作流新漂移，按“独立主题批（建议 B4j）在 B4b/B4c 之后、B5 之前提交，提交前重跑 G-ev/G-gov/G-board/G-core”处理，不混入 12-04~07 证据批。
2. **B4i `docs/governance/MEASUREMENT-RULES.md`**：12-08 新建，引用 `thresholds.json`/`bind_anchors.py`/`g4_eval.py`（即第 1 项漂移文件）；建议与第 1 项同批或确认依赖完整后再提，避免提交悬空引用。

> **裁决（2026-12-08）｜结论：做（已入库）**
> 依据：`git ls-files docs/governance/MEASUREMENT-RULES.md` 命中；`git log` 显示随 `fc75b0e docs(governance): add G1-G5 measurement rules and commit plan` 提交；其引用的 `thresholds.json`、`bind_anchors.py`、`g4_eval.py` 已分别在 `36f53a6`、`6933328`、`5814316` 落地，依赖完整。
> 处置动作：无需补提；后续修改尺子必须按 `MEASUREMENT-RULES.md §8` 同步 `thresholds.json` 与变更记录，避免新悬空引用。
3. **重复证据文件**：`EVIDENCE/2026-12-07/e2e-01/16-run.mp4`≡`run.mp4`（SHA256 `743EE299…`）；`EVIDENCE/2026-12-05/task-0004/android-tasks-empty-0tasks.xml`≡`android-tasks-restored.xml`（`C8A779F1…`）。本轮禁止删除；建议保留原件，后续由负责人决定是否在 manifest 去重。

> **裁决（2026-12-08）｜结论：保留（不删除、不做 manifest 去重），索引到同一内容**
> 依据：`Get-FileHash -Algorithm SHA256` 实测两组文件哈希完全一致：`EVIDENCE/2026-12-07/e2e-01/16-run.mp4` ≡ `run.mp4` = `743EE29949E3290D4655B3DB3D20A2B771CF3459366863234FA6BCB47750A133`；`EVIDENCE/2026-12-05/task-0004/android-tasks-empty-0tasks.xml` ≡ `android-tasks-restored.xml` = `C8A779F123BA92390F356DBBF370C3CA05B180C6F40F1AF48966168C4ACE2700`；四个文件均已被 git 跟踪。
> 处置动作：证据只增不删，两份原件全部保留；在本节登记为同一内容（同 SHA-256）。未来若做 manifest 去重，只能新增别名/索引指向同一哈希，**不得删除任一原件**；本轮不修改任何证据文件。
4. **本机路径/设备序列号**：见 §3；私有远端可随证据入库，公开前须脱敏。

> **裁决（2026-12-08）｜结论：部分做（本轮不脱敏、不改动证据）**
> 依据：§3 安全扫描无硬密钥/证书；远端为私有仓 `ssh://ssh.github.com:443/28Ln/AutoTask.git`，本机绝对路径与真机序列号 `RPT0220428003767` 作为证据上下文可接受；公开/转公开前必须脱敏。
> 处置动作：当前保留原样、不修改证据；公开前由负责人对证据**新增脱敏副本**（路径替换为 `<repo>`、序列号替换为 `<device-id>`），原始证据不删除；本轮不执行任何脱敏写操作。
5. **B1 范围**：负责人背景写“EVIDENCE/2026-12-05~07”，但 `EVIDENCE/2026-12-04/task-0003/` 与 `ui-ir-research/` 同为未跟踪证据且被 STATE/HANDOFF 引用，已并入 B1；若只提 05~07 需负责人明示（不建议遗漏）。

> **裁决（2026-12-08）｜结论：做（纳入 B1，不剔除 `EVIDENCE/2026-12-04`）**
> 依据：`git ls-files` 显示 `EVIDENCE/2026-12-04/task-0003/`（含 `REPORT.md`、p4/p4b IR 证据与截图）与 `EVIDENCE/2026-12-04/ui-ir-research/REPORT.md` 均已跟踪；它们被 `docs/board/data/contract.json#/rows/0/evidence`、`docs/00-canon/TRUTH.md`、HANDOFF 引用，且 G-ev 要求证据先于 B5。
> 处置动作：B1 路径清单维持包含 12-04（12-04~07 全量）；实际已随清账提交入库，无需补提；未来重跑证据批仍不得遗漏 12-04。
6. **LF→CRLF 整文件重写**：`design/final/autotask-ui-final-v2.html`、`item_task_row.xml`、`STATE.json`、`AI-HANDOFF.md`、`workflow/metrics.json` 等在工作区为 CRLF、HEAD 为 LF，`git diff -w` 后语义改动很小；无法在不重写文件的情况下拆分换行归一化，建议整文件随主题提交，message 不声称纯语义改动。

> **裁决（2026-12-08）｜结论：接受（整文件随主题提交，不做换行归一化拆分）**
> 依据：`core.autocrlf=false`、仓库无 `.gitattributes`；侦察时点（HEAD `8c11463`）曾出现工作区 CRLF/HEAD LF 的整文件 diff；当前 HEAD=`a35d282` 抽样 5 个文件 blob 均为 CRLF（`design/final/autotask-ui-final-v2.html` 2197、`app/src/main/res/layout/item_task_row.xml` 121、`STATE.json` 72、`docs/governance/AI-HANDOFF.md` 183、`workflow/metrics.json` 257 个 CRLF、0 bare LF），清账提交已按整文件落地，任务开始时工作树干净。
> 处置动作：后续若再遇同类整文件换行重写，按“整文件随对应主题提交，commit message 注明含 CRLF/LF 换行归一化、不声称纯语义改动”处理；不强制拆分、不批量转换历史文件；本轮不做任何换行转换（本任务新增/修改的 JSON 均保留各自既有 EOL）。

## 5. 依赖顺序（强制）

1. **B1 证据先于 B5**：STATE/HANDOFF/AI-HANDOFF 引用 EVIDENCE 路径，G-ev 门禁要求证据先入库。
2. **B2b 顺延到 B4a 之后**：`manifests/asset-manifest.json` 的 sha256/bytes 派生自 `design/final/autotask-ui-final-v2.html`；B4a 提交后重跑 G-reg 再提交 B2b（当前 manifest 与工作区 design html 203,720 B 一致，若 design 再改必须重生成）。
3. **B4b 契约 + B4c 工具/harness 先于 B4f app**：app 的稳定 id 是 IR 桥接键，yaml G2.5 命令引用 tools/ps1/契约；B4e P0 修复可独立先提（其证据在 B1 的 e2e-01）。
4. **B3b 派生数据在 B1 与 B4c 之后**：`PROGRESS.md` 自动块由 `node tools/progress.js` 生成，`metrics.json`/`progress-state.json`/`ui-1to1-closeout-state.json` 为机器数据；提交前跑 G-prog/G-dash 核对。
5. **B5 最后**：STATE/HANDOFF/AI-HANDOFF/STATUS 记录最终快照；STATUS.md 先跑 G-render 再提交；B5 后若 HEAD 移动导致 progress-state 锚点过期，由负责人决定是否补一个 `chore(progress)` 刷新提交（本计划不自动改文件）。
6. B4i 与 §4.1 漂移工作流绑定，独立于上述顺序；2026-12-08 已裁决并随 `36f53a6`/`6933328`/`5814316`/`fc75b0e` 入库（见 §4.1/§4.2），无需再插入。

## 6. 回滚方式（单批可逆，不 force push）

- 未 push：`git reset --soft HEAD~1`（改动留暂存区）或 `git reset --mixed HEAD~1`（改动留工作区）；**禁止 `--hard`**（会丢未提交工作）。
- 已 push：`git revert <batch-sha>` 生成反向提交后正常 push；禁止 force push。
- 单批回滚：`git revert <batch-sha>`；证据批 revert 后文件从树中移除，如需取回执行 `git checkout <batch-sha> -- <paths>`（由负责人操作）。每批提交后记录 `git rev-parse HEAD` 到交接说明。

## 7. 侦察快照与漂移记录

- T1 11:13:37 / T2 11:22:06 / T3 11:26:19 / T4 11:30:14（+08:00）；HEAD 始终 `8c11463096f28e70f230d7141879bf0217649532`，staged 始终 0。
- T1→T3 新增折叠条目 `?? EVIDENCE/2026-12-08/`（其它进程写入，见 §4.1）；32 个 ` M` 与暂存区无跳动。inventory.json 为 ~11:29 时点快照（221 条），提交前以实时 `git status` 为准。
- 本侦察仅写入三个产物：`docs/governance/COMMIT-PLAN.md`、`EVIDENCE/2026-12-08/commit-plan/inventory.json`、`EVIDENCE/2026-12-08/commit-plan/SECRET-SCAN.md`。
