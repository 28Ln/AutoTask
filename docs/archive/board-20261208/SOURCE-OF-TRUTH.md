# AutoTask 唯一信源（SOURCE-OF-TRUTH）

> 建立日期：2026-12-08（UTC+8）。本文件只做**来源索引与复核说明**，不复制、不改写任何数值；所有对外数字以 `docs/board-data/*.json` 为准。
> 机器校验：`tools/board/validate_data.py` 强制 5 个 data JSON 的全部数值叶子（692 个）在顶层 `_provenance` 登记 `source/as_of/status`，覆盖率 100%。
> 本文件是看板的"数字户口本"；与本文件冲突的旧口径（`workflow/metrics.json`、`docs/governance/GAP-ANALYSIS.md`、`docs/00-canon/TRUTH.md` 中的历史快照）已在各自文件内标注历史/指针，**不得再当当前值引用**。

---

## 0. 三层关系：谁是事实、谁是显示、谁是 HTML

```text
① 底层事实层（只增不删）
   git 仓库（HEAD / 提交历史 / 远端 Actions）
   + EVIDENCE/ 下的命令输出、截图、JSON（g4-state.json、bindings-summary.json、REPORT.md …）
   + design/final/contract/ 契约与绑定（*.contract.json / *.bindings.json / thresholds.json / RULER.md）
   + tools/ui-ir/ 评测器（bind_anchors.py、g4_eval.py、diff-ir.js）
        │  盘点 / 评测命令（可复现）
        ▼
② 显示数据层（看板唯一显示数据源）
   docs/board-data/surfaces.json      63 面账本
   docs/board-data/contract.json      14 面契约矩阵 / G1–G5 / G3 绑定 / G4 状态格
   docs/board-data/governance.json   治理四子项 / 复合分 / 三标志 / CI / 标准历史
   docs/board-data/chain.json        7 段价值流 / 全链路分
   docs/board-data/pulse.json        git 脉搏冻结副本
   每个数值叶子在顶层 "_provenance" 登记 {source, as_of, status}
        │  generate_baseline.py 只读 data JSON（另只读 STATE.json 的 blockers）
        ▼
③ 呈现层（禁止手改）
   docs/board/AUTOTASK-BASELINE.html  由 generate_baseline.py 生成；--check 只在内存构建、不写盘
```

**规则尺子（语义权威，不是数字来源）**：`docs/governance/MEASUREMENT-RULES.md`（§3 G3 六分类、§4 G4 分母/2dp/CLIPPED、§5 像素 provisional、§6 三标志）、`design/final/contract/RULER.md`（四因子公式与闸门）、`design/final/contract/thresholds.json`（阈值数值）。

**铁律**：

1. 对外数字只允许从 `docs/board-data/*.json` 改；**不许手改 HTML**，HTML 由 `generate_baseline.py` 重建。
2. 改 data JSON 必须同步顶层 `_provenance`，并跑 `python tools/board/validate_data.py --check` 到全绿。
3. 证据只增不删；重复证据保留并在 `docs/governance/COMMIT-PLAN.md` §4 索引到同一 SHA-256。
4. `status` 语义：`CURRENT`=当前显示值；`HISTORICAL`=历史快照，不得当当前值；`DIAGNOSTIC`=诊断列，不替代账本分母；`NOT_MEASURED`=未测量（null/未测不是 0）。

---

## 1. 数字来源表

> 字段路径均为 JSON Pointer 风格（如 `/totals/coverage_state_cells_ratio`、`/rows/0/gates/G4`），可直接在对应 JSON 内定位；`_provenance` 内有逐叶子的同款登记。

### 1.1 面账本（`surfaces.json`，文件 as_of=2026-12-07）

| 指标名 | 当前值 | 唯一来源（文件 + 字段路径 / 可复现命令） | as_of | status |
|---|---:|---|---|---|
| 面总数（63 面分母） | 63 | `docs/board-data/surfaces.json#/denominator/total`；盘点口径见同文件 `/denominator_source`（原型 14 section + 6 sheet、生产 14 路由 + 旧壳 + 21 dialog + 10 sheet + 3 系统面 + 2 deprecated） | 2026-12-07 | CURRENT |
| 已测量面 measured | 20 | `surfaces.json#/denominator/by_state/measured` | 2026-12-07 | CURRENT |
| 无原型面 no_prototype | 41 | `surfaces.json#/denominator/by_state/no_prototype` | 2026-12-07 | CURRENT |
| 废弃面 deprecated | 2 | `surfaces.json#/denominator/by_state/deprecated`（不进覆盖分子，仍在清单可见） | 2026-12-07 | CURRENT |
| 未覆盖 uncovered | 0 | `surfaces.json#/denominator/by_state/uncovered` | 2026-12-07 | CURRENT |
| 按类型 page | 23 | `surfaces.json#/denominator/by_kind/page` | 2026-12-07 | CURRENT |
| 按类型 dialog | 21 | `surfaces.json#/denominator/by_kind/dialog` | 2026-12-07 | CURRENT |
| 按类型 sheet | 16 | `surfaces.json#/denominator/by_kind/sheet` | 2026-12-07 | CURRENT |
| 按类型 system | 3 | `surfaces.json#/denominator/by_kind/system` | 2026-12-07 | CURRENT |
| 按类型 login | 0 | `surfaces.json#/denominator/by_kind/login`（无独立 login 面） | 2026-12-07 | CURRENT |
| 63 面逐面布尔（prototype_exists / production_exists / accepted） | 63×3 个叶子 | `surfaces.json#/surfaces/<i>/{prototype_exists,production_exists,accepted}`；逐面证据见同对象 `evidence[]`，原型 `design/final/autotask-ui-final-v2.html`，生产入口见 `production_entry` | 2026-12-07 | CURRENT |

### 1.2 契约矩阵账（`contract.json`，文件 as_of=2026-12-08）

| 指标名 | 当前值 | 唯一来源（文件 + 字段路径 / 可复现命令） | as_of | status |
|---|---:|---|---|---|
| 契约账面（14 面矩阵） | 14 | `contract.json#/totals/surfaces`；机器契约仅 `design/final/contract/home.contract.json`、`tasks.contract.json`，其余 12 面无契约（`rows[].g3.status=NO_BINDINGS`） | 2026-12-08 | CURRENT |
| G1 通过面数 | 2 | `contract.json#/totals/G1`；证据 `EVIDENCE/2026-12-04/task-0003/REPORT.md §9`、`EVIDENCE/2026-12-05/task-0004/REPORT.md`（check-ui-contract PASS） | 2026-12-08 | CURRENT |
| G2 通过面数 | 2 | `contract.json#/totals/G2`（同上两份 REPORT） | 2026-12-08 | CURRENT |
| G3 通过面数 | 2 | `contract.json#/totals/G3`；`python tools/ui-ir/bind_anchors.py --check` → `EVIDENCE/2026-12-08/g3-bindings/bindings-summary.json#/totals` | 2026-12-08 | CURRENT |
| G4 通过面数 | 0 | `contract.json#/totals/G4`；`python tools/ui-ir/g4_eval.py --check` → `EVIDENCE/2026-12-08/g4-eval/g4-state.json#/global/g4_pass=false` | 2026-12-08 | CURRENT |
| G5 通过面数 | 0 | `contract.json#/totals/G5`；无 G5 证据（`MEASUREMENT-RULES.md §1`：accepted 只能由 G5 产生） | 2026-12-08 | CURRENT |
| accepted=true 面数 | 0 | `contract.json#/totals/accepted`；`rows[].accepted` 全 false | 2026-12-08 | CURRENT |
| 契约锚点总数 | 18 | `contract.json#/totals/anchors`；`bindings-summary.json#/totals/anchors`（home 10 + tasks 8） | 2026-12-08 | CURRENT |
| 已绑定锚点 bound | 18/18 | `contract.json#/totals/bound`；`bindings-summary.json#/totals/bound`；命令 `python tools/ui-ir/bind_anchors.py --check` | 2026-12-08 | CURRENT |
| 契约任务图（G0–G5 工作流阶段，非契约 G1–G5） | 22 总 / 3 done / 10 doing / 9 todo / 0 blocked | `contract.json#/task_graph/{total,done,doing,todo,blocked}`；上游 `workflow/ui-1to1-closeout-tasks.json` | 2026-12-08 | CURRENT |

### 1.3 G3 绑定六分类分布（`contract.json` + `bindings-summary.json`）

| 指标名 | 当前值 | 唯一来源 | as_of | status |
|---|---:|---|---|---|
| layout | 8 | `contract.json#/rows/0/g3/classes/layout`（home）；`bindings-summary.json#/per_anchor` class=layout 计数 | 2026-12-08 | CURRENT |
| dynamic | 6 | `contract.json#/rows/1/g3/classes/dynamic`（tasks） | 2026-12-08 | CURRENT |
| series | 2 | `contract.json#/rows/0/g3/classes/series`=1 + `rows/1/g3/classes/series`=1 | 2026-12-08 | CURRENT |
| direct | 1 | `contract.json#/rows/0/g3/classes/direct`（home hero） | 2026-12-08 | CURRENT |
| component | 1 | `contract.json#/rows/1/g3/classes/component`（tasks filters） | 2026-12-08 | CURRENT |
| exempt / unknown | 0 / 0 | `contract.json#/rows/0/g3/{exempt,unknown}`、`rows/1/g3/{exempt,unknown}`；`bindings-summary.json#/totals/{exempt,unknown,invalid}` | 2026-12-08 | CURRENT |
| 六分类合计 | 18 | 8+6+2+1+1=18，与 `bound=18` 一致；校验命令 `python tools/ui-ir/bind_anchors.py --check` | 2026-12-08 | CURRENT |

### 1.4 G4 状态格覆盖（账本分母 = 锚点 × 声明状态，不缩分母）

| 指标名 | 当前值 | 唯一来源 | as_of | status |
|---|---:|---|---|---|
| 状态格覆盖（全局） | 19/450 = 4.2% | `contract.json#/totals/coverage_state_cells`（字符串 "19/450"）、`/totals/coverage_state_cells_ratio`=0.0422；`EVIDENCE/2026-12-08/g4-states/g4-state.json#/global/{coverage_numerator,coverage_denominator,coverage}`（g4-eval/ 的 16/450 为同日更早快照，标 HISTORICAL） | 2026-12-08 | CURRENT |
| home 状态格 | 5/250 = 2.0% | `contract.json#/rows/0/g4/{numerator,denominator,coverage}`；`EVIDENCE/2026-12-08/g4-states/g4-state.json#/routes[route=home]` | 2026-12-08 | CURRENT |
| tasks 状态格 | 14/200 = 7.0% | `contract.json#/rows/1/g4/{numerator,denominator,coverage}`；`EVIDENCE/2026-12-08/g4-states/g4-state.json#/routes[route=tasks]` | 2026-12-08 | CURRENT |
| 声明状态总数（路由×状态） | 50 | `g4-state.json#/denominator/state_cells_total`（home/tasks 各 25 = 5 screenState × 5 dataFixture） | 2026-12-08 | CURRENT |
| 锚点×状态格分母 | 450 | `g4-state.json#/denominator/anchor_state_cells_total`（18 锚点 × 25 状态） | 2026-12-08 | CURRENT |
| 缺失状态（未跑，计入分母） | 45 | 派生：50 声明状态 − 已测 5（home 2 + tasks 3）= 45；45 格逐格原因见 `EVIDENCE/2026-12-08/g4-states/state-manifest.json`（不可渲染 35 / 无运行时 10），来源 `g4-state.json#/routes/*/states_measured` | 2026-12-08 | DIAGNOSTIC |
| G4 全局结论 | 未过（g4_pass=false） | `g4-state.json#/global/g4_pass`；`contract.json#/totals/G4=0` | 2026-12-08 | CURRENT |
| 评测器复跑 | — | `python tools/ui-ir/g4_eval.py --check`（自检阈值口径/禁用字面量/accepted 全 false） | 2026-12-08 | CURRENT |

### 1.5 锚点并集覆盖（诊断列，不得替代状态格分母）

| 指标名 | 当前值 | 唯一来源 | as_of | status |
|---|---:|---|---|---|
| 锚点并集覆盖 | 11/18 = 61.1% | `contract.json#/totals/coverage_ratio_contracted_surfaces`=0.6111；`g4-state.json#/global/{measured_anchor_union=11,measured_anchor_union_denominator=18,measured_anchor_union_coverage=0.611}` | 2026-12-08 | DIAGNOSTIC |
| home 锚点并集 | 4/10 = 0.4 | `contract.json#/rows/0/g4/measured_anchor_union_coverage`=0.4 | 2026-12-08 | DIAGNOSTIC |
| tasks 锚点并集 | 7/8 = 0.875 | `contract.json#/rows/1/g4/measured_anchor_union_coverage`=0.875 | 2026-12-08 | DIAGNOSTIC |

### 1.6 治理账面（`governance.json`，文件 as_of=2026-12-08；子项 E0 盘点 as_of=2026-12-07）

| 指标名 | 当前值 | 唯一来源 | as_of | status |
|---|---:|---|---|---|
| 治理复合分 | 56.4 | `governance.json#/composite/score`（=0.25×四子项，公式见 `composite/formula`） | 2026-12-07 | CURRENT |
| 可回溯/远端备份 traceability | 66.3 | `governance.json#/subitems/0/score`（weight 0.25，公式见同对象 `formula`） | 2026-12-07 | CURRENT |
| 文档与现场一致 consistency | 67.1 | `governance.json#/subitems/1/score` | 2026-12-07 | CURRENT |
| 门禁有效 gate_effectiveness | 61.9 | `governance.json#/subitems/2/score` | 2026-12-07 | CURRENT |
| CI 覆盖 ci_coverage | 30.25 | `governance.json#/subitems/3/score` | 2026-12-07 | CURRENT |
| 标准判定 29/22/2/1 | 29 PASS / 22 PARTIAL / 2 FAIL / 1 BLOCKED | `governance.json#/standard/{pass,partial,fail,blocked}`；原始快照 `docs/governance/GAP-ANALYSIS.md`（2026-12-03，54 项未重算） | 2026-12-03 | HISTORICAL |
| 冷启动 R1–R4 | 4/4 passed | `governance.json#/cold_start/{total_phases=4,passed=4}`；`docs/audit/2026-12-03-root-integrity-audit.md §3.7/§4` | 2026-12-07 | CURRENT |
| 远端 CI 最新（治理账内） | #36@3b55449 success | `governance.json#/ci/{latest_run=36,head=3b55449,conclusion=success,url}`；https://github.com/28Ln/AutoTask/actions/runs/47983791674 | 2026-12-08 | CURRENT |
| 上一次 CI | #35@8c11463 failure | `governance.json#/ci/previous/{run=35,head=8c11463,conclusion=failure}` | 2026-12-08 | HISTORICAL |

### 1.7 全链路价值流（`chain.json`，文件 as_of=2026-12-07）

| 指标名 | 当前值 | 唯一来源 | as_of | status |
|---|---:|---|---|---|
| 全链路总分 | 43.7 | `chain.json#/total/score`（Σweight×score=43.65≈43.7，公式见 `total/formula`） | 2026-12-07 | CURRENT |
| 定义任务包 define | 45（w=0.12） | `chain.json#/segments/0/{score,weight}` | 2026-12-07 | CURRENT |
| 事件触发 trigger | 50（w=0.15） | `chain.json#/segments/1/{score,weight}` | 2026-12-07 | CURRENT |
| 引擎执行 execute | 42（w=0.20） | `chain.json#/segments/2/{score,weight}` | 2026-12-07 | CURRENT |
| 运行记录 record | 55（w=0.15） | `chain.json#/segments/3/{score,weight}` | 2026-12-07 | CURRENT |
| 复核查看 review | 45（w=0.13） | `chain.json#/segments/4/{score,weight}` | 2026-12-07 | CURRENT |
| 导入导出 import_export | 45（w=0.10） | `chain.json#/segments/5/{score,weight}` | 2026-12-07 | CURRENT |
| 打包发布 release | 25（w=0.15） | `chain.json#/segments/6/{score,weight}` | 2026-12-07 | CURRENT |

### 1.8 RULER 原型保真四因子（公式见 `design/final/contract/RULER.md`）

| 因子 | 看板显示值 | 唯一来源 | as_of | status |
|---|---:|---|---|---|
| structure 结构 | 100（18/18 锚点绑定；仅 2/63 面有账） | `contract.json#/totals/{bound=18,anchors=18}`；`bindings-summary.json#/totals`；`python tools/ui-ir/bind_anchors.py --check`；生成器显示口径 `docs/board/generate_baseline.py`（RULER 卡） | 2026-12-08 | CURRENT |
| pixel 像素 | NOT MEASURED | `g4-state.json#/pixel/status=NOT_MEASURED`；`contract.json#/rows/*/pixel/status`；`MEASUREMENT-RULES.md §5`（SSIM 0.97 provisional 未校准，不写分数） | 2026-12-08 | NOT_MEASURED |
| coverage 覆盖 | 4.2%（19/450 状态格） | `contract.json#/totals/coverage_state_cells_ratio`；`EVIDENCE/2026-12-08/g4-states/g4-state.json#/global/coverage` | 2026-12-08 | CURRENT |
| assets 资产 | PARTIAL（2/4 子项） | 显示口径 `generate_baseline.py` RULER 卡（icon_map/motion 有数，token/font 未算）；icon_map 来源 `tools/check_icon_map.js`（`workflow/metrics.json#/metrics/icon_mapping/value=100`），motion 来源 `app/src/main/java/top/xjunz/tasker/ui/motion/Motion.kt`（`metrics.json#/metrics/motion_keyframes/value=88`） | 2026-12-08 | CURRENT |
| RULER 总分 | NOT MEASURED（闸门未过，不合成） | `design/final/contract/RULER.md §3/§4`；`generate_baseline.py --check` 断言"RULER 总分显示 NOT MEASURED" | 2026-12-08 | NOT_MEASURED |

### 1.9 三个交付标志（`governance.json#/flags`，定义见 `MEASUREMENT-RULES.md §6`）

| 标志 | 当前值 | 唯一来源 | as_of | status |
|---|---:|---|---|---|
| formal_release_ready | false | `governance.json#/flags/formal_release_ready`；缺什么见 `governance.json#/flag_missing/formal_release_ready` | 2026-12-08 | CURRENT |
| controlled_handoff_ready | false | `governance.json#/flags/controlled_handoff_ready`；缺什么见 `flag_missing/controlled_handoff_ready` | 2026-12-08 | CURRENT |
| installer_signed | true（本地测试 keystore，非上架密钥） | `governance.json#/flags/installer_signed` + `/flags/signing_cert_sha256`；证据 `EVIDENCE/2026-12-08/release-signing/`（apksigner v2=true、证书 SHA-256 入账、keystore 不入库） | 2026-12-08 | CURRENT |

### 1.10 变更脉搏（`pulse.json`，冻结副本，整体 HISTORICAL）

| 指标名 | 当前值 | 唯一来源 | as_of | status |
|---|---:|---|---|---|
| 近 7 天提交数 | 77 | `pulse.json#/summary/commits`（`/commits/0..76`） | 2026-12-07 | HISTORICAL |
| 未提交数（清账前快照） | 52 | `pulse.json#/summary/uncommitted`（= `/summary/dirty`；M 31 + ?? 21，`/summary/uncommitted_status`） | 2026-12-07 | HISTORICAL |
| 分支数 / 当前分支 | 1 / main | `pulse.json#/summary/branches`、`/branch_current`；`/branches/0/{ahead=0,behind=0,upstream_ahead=0,upstream_behind=0}` | 2026-12-07 | HISTORICAL |
| 采集时间 | 2026-12-07T22:34:09+08:00 | `pulse.json#/generated_at`、`/window/generated_at`；采集脚本 `docs/board/collect_git_pulse.py`（仅留档，生成器不调用） | 2026-12-07 | HISTORICAL |

> 说明：pulse.json 是清账提交（7749a52 等）之前的冻结副本，52 未提交为当时工作树状态；任务开始时 `git status` 干净、HEAD=`a35d282`。实时脉搏需重采（见 §3），不得把 52 当当前未提交数。

### 1.11 HEAD 与远端 CI（外部平台证据）

| 指标名 | 当前值 | 唯一来源 | as_of | status |
|---|---:|---|---|---|
| 本地 HEAD | a35d282 | 可复现命令 `git rev-parse HEAD`（仓库根目录） | 2026-12-08 | CURRENT |
| CI #36 | success @3b55449 | `governance.json#/ci`；https://github.com/28Ln/AutoTask/actions/runs/47983791674 | 2026-12-08 | CURRENT |
| CI #37 | success @a35d282 | 外部平台 https://github.com/28Ln/AutoTask/actions/runs/47984554818 ；本地 `git rev-parse HEAD`=a35d282（`governance.json` 账内只登记到 #36，#37 为任务交接提供的远端 URL） | 2026-12-08 | CURRENT |

### 1.12 历史快照（HISTORICAL，禁止当当前值引用）

| 指标名 | 历史值 | 来源 | as_of | 处置 |
|---|---:|---|---|---|
| GAP 标准判定 | 29 PASS / 22 PARTIAL / 2 FAIL / 1 BLOCKED | `docs/governance/GAP-ANALYSIS.md` 文首 banner；`governance.json#/standard` | 2026-12-03 | 已在 GAP-ANALYSIS.md 文首加 banner；当前显示以 board data 为准 |
| workflow 机器指标 | 如 real_e2e=0、governance_checks="23/23"、head=8c11463、as_of=2026-12-06 | `workflow/metrics.json` | 2026-12-06 | 已加 `status=historical`、`superseded_by=docs/board-data/*.json` 与指向本文件的 note；数值保留不改 |
| 脉搏冻结副本 | 77 提交 / 52 未提交 | `pulse.json` | 2026-12-07 | 见 §1.10，重采前仅作历史 |
| TRUTH.md §0 快照 | 14 页 1:1 均值 51.3%、加权 75.7%、生产状态 13/84 等 | `docs/00-canon/TRUTH.md` §0（2026-12-06 快照） | 2026-12-06 | 已在文首加指针、并标注 metrics 唯一当前指标旧说法与 29/22/2/1 历史口径；canon 事实保留，当前显示以 board data 为准 |

---

## 2. 无来源项与口径差异

### 2.1 无来源项（NO_SOURCE）

本轮任务要求覆盖的数字（面 20/63、measured/no_prototype/deprecated、契约 14、G1–G5、accepted、bound 18/18 与六分类、G4 状态格与 home/tasks 明细（本轮初版 16/450，V1.1 AVD 补测后 19/450）、锚点并集 11/18、治理 56.4 与四子分、全链路 43.7、RULER 四因子、三标志、pulse 提交/未提交）**全部能顺藤摸到真实文件字段或可复现命令**，无 NO_SOURCE 项。5 个 JSON 的全部 692 个数值叶子在 `_provenance` 中 100% 登记，校验器 `tools/board/validate_data.py --check` 全绿。

### 2.2 已知口径差异（读表前必读）

1. **（2026-12-08 V1.1 已修）RULER.md §4 文字滞后于同日绑定/G4 证据**：`design/final/contract/RULER.md §4`（2026-12-08 早段，head 8c11463）表格写 structure=NOT MEASURED、coverage=NOT MEASURED；看板显示 structure=100、coverage=3.6%，依据是同日稍后落地的 `EVIDENCE/2026-12-08/g3-bindings/bindings-summary.json`（18/18）与 `EVIDENCE/2026-12-08/g4-eval/g4-state.json`（16/450）。本轮按任务边界**不改 RULER.md**；显示值以 data JSON + EVIDENCE 为准，RULER.md §4 文字待负责人下次更新（改尺子须按 `MEASUREMENT-RULES.md §8` 留变更记录）。
2. **锚点并集 61.1% 是诊断列**：`11/18=61.1%`（`coverage_ratio_contracted_surfaces`）只反映"有测量锚点并集"，**不能替代** G4 账本分母 `19/450`（锚点×声明状态）；两者分母不同，禁止互换。
3. **pulse 是冻结副本**：`pulse.json` 采集于 2026-12-07 22:34（清账前，52 未提交）；当前 HEAD=a35d282、任务开始时工作树干净。实时脉搏以 `python docs/board/collect_git_pulse.py` 重采并人工核对后复制回 `data/pulse.json` 为准。
4. **workflow/metrics.json 是历史机器指标**：其 `note` 旧称"唯一当前指标对象"，与看板显示源冲突；已加 `status:"historical"`、`superseded_by` 与指向本文件的 note。该文件数值保留不改（check_freshness.js 仍读其 schema/head/gates，故不动既有键值）。
5. **任务执行期间的并发写入**：本任务执行期间，仓库内出现非本任务创建的改动（`.gitignore`、`app/build.gradle`、`EVIDENCE/2026-12-08/g4-states/`、`release-signing/`、`templates-g1g2/`、`design/final/contract/templates.{contract,bindings}.json`）。这些文件**不在本任务范围，未被修改、未被暂存**；本任务只改 `docs/board-data/*.json`（仅加 `_provenance`）、新增 `tools/board/validate_data.py`、新增本文件，以及 `workflow/metrics.json`、`docs/governance/GAP-ANALYSIS.md`、`docs/00-canon/TRUTH.md`、`docs/governance/COMMIT-PLAN.md` 的文本标注。

---

## 3. 怎么复核（命令与预期）

> 全部在仓库根目录（`<repo>`）下执行；PowerShell 7。

```powershell
# 1) provenance 覆盖率：5 个 data JSON、692 个数值叶子 100%，exit 0
python tools/board/validate_data.py --check

# 2) 看板生成器自检：41 PASS / 0 FAIL（--check 只在内存构建，不写 HTML）
Set-Location docs\board
python generate_baseline.py --check
Set-Location ..\..

# 3) V2.0-Core 治理门禁：ok=true，20 PASS / 0 WARN / 0 FAIL
python scripts/governance/check_core.py --json

# 4) 治理文档/注册表/哈希门禁：SUMMARY PASS 23 / FAIL 0
node tools/governance/check_governance.js

# 5) 数据链门禁（收尾方负责，本任务不修改 tools/progress.js）
node tools/progress.js --check

# 6) G3 绑定 / G4 几何尺子复跑（可复现命令）
python tools/ui-ir/bind_anchors.py --check
python tools/ui-ir/g4_eval.py --check
```

**刷新 HTML（写盘，谨慎）**：数字只允许先改 `docs/board-data/*.json`（并同步 `_provenance`），再由生成器重建；**禁止手改 `docs/board/AUTOTASK-BASELINE.html`**。

```powershell
Set-Location docs\board
python generate_baseline.py          # 读 data JSON + 只读 STATE.json，复制 14 图，重写 HTML
```

**重采 git 脉搏（仅留档脚本，生成器不调用）**：

```powershell
python docs/board/collect_git_pulse.py   # 会重写 pulse.json；须人工核对后复制回 docs/board-data/pulse.json
```

**改数字的正确顺序**：

1. 改 `docs/board-data/<file>.json` 的数值（或由评测命令重新产出 EVIDENCE 后由盘点更新）；
2. 同步该文件顶层 `_provenance` 对应路径的 `source/as_of/status`；
3. `python tools/board/validate_data.py --check` 全绿；
4. `Set-Location docs\board; python generate_baseline.py --check` 41 PASS；
5. 跑 `check_core.py` 与 `check_governance.js`；
6. HTML 由生成器重建，不手改；不执行 git add/commit/push（本任务禁止提交）。

---

## 4. 维护规则

- 新增对外数字：先落 `docs/board-data/*.json` + `_provenance`，过校验器，再进 HTML；HTML 不允许出现 data JSON 之外的手写数字。
- `_provenance` 路径用 JSON Pointer 风格（如 `/totals/coverage_state_cells`、`/rows/0/gates/G4`）；`source` 写真实文件+字段或可复现命令（如 `tools/ui-ir/g4_eval.py --check → /global/coverage`）；`as_of` 为 `YYYY-MM-DD`；`status` 取 §0 四枚举。
- 历史快照（GAP 2026-12-03、metrics 2026-12-06、pulse 2026-12-07）只允许标 `HISTORICAL` 或加指针，不得删除证据、不得改数值。
- 重复证据（如 `16-run.mp4`≡`run.mp4`）保留原件，在 `docs/governance/COMMIT-PLAN.md` §4 索引同一 SHA-256；证据只增不删。
- `STATE.json`、`STATUS.md`、`HANDOFF.md`、`docs/00-canon/PROGRESS.md`、`tools/progress.js` 由收尾方负责，本任务不触碰。
