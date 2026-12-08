# source-registry 迁移与映射报告（docs/board-data 迁移 + 新板唯一映射）

- 日期：2026-12-09（Asia/Shanghai）
- 执行者：SubAgent（受 Organizer 委派）
- 仓库：`C:\Users\Administrator\Desktop\automation\repos\autotask`（Windows + PowerShell 7.6.4，python 3.13）
- 范围：① 活代码/活文档旧路径 `docs/board/data` → `docs/board-data` 清扫；② 新建 `prototype/board/data/source-registry.json`；③ 本证据报告。
- 边界遵守：未 `git add/commit/push`；未改 EVIDENCE 历史正文；未删文件；未改 `STATE.json`/`HANDOFF.md`/`STATUS.md`；未碰 `prototype/board` 下的 html 与 tools（B 领域），只写 `prototype/board/data/source-registry.json`。

---

## 1. 结论摘要（四条验收）

| 验收项 | 结果 |
|---|---|
| `python tools/board/validate_data.py --check` | **PASS，648/648 数值叶子**（扫描 5 个 JSON），exit 0 |
| `python tools/board/refresh.py --check` | **exit 0**；业务 0 diff、`_inputs` 0 漂移，门禁 validate/generate/check_core/check_governance 全绿（23/0/0） |
| `json.load(prototype/board/data/source-registry.json)` | **OK**，schema=`autotask.source-registry/v1`，215 条字段 |
| 活代码 `docs/board/data`（*.py/*.js/*.yml，排除 EVIDENCE/archive） | **0 命中** |

> 叶数说明：任务书预估 674。迁移后首次校验为 **678/678**（surfaces199 + contract207 + governance39 + chain16 + pulse217）。
> 因 `refresh.py` 真写按机制重采了 pulse 活快照（近 7 天提交 84→82，`_provenance` 剪枝/补登），最终为 **648/648**（surfaces199 + contract207 + governance39 + chain16 + pulse187）。两次均 100% 覆盖，符合"或与当前叶数一致"。

---

## 2. source-registry.json 覆盖情况

文件：`prototype/board/data/source-registry.json`（schema `autotask.source-registry/v1`，`canonical_root=docs/board-data`）。

### 2.1 覆盖口径

- 以另一个 agent 产出的 `prototype/board/data/board-data.sample.json`（2026-12-09T00:33:32+08:00，119,762 B）为**目标字段权威实例**：遍历其六键（profile/manifest/alignment/governance/chain/pulse）+ 顶层构建元数据的全部标量叶子（数组用 `[]` 通配），共 **203 个 sample 标量叶子，全部 1:1 覆盖**。
- 注册表共 **215 条**：203 条对应 sample 叶子，另 **12 条预留 schema**（sample 当前为空数组/未出现但 QT 模板会读取，如 `/alignment/groups/[]/*`、`/alignment/matrix_surfaces|states|viewports`）。
- 每条都含 `canonical` / `as_of` / `status`，无无来源字段。

### 2.2 状态分布（215 条）

| status | 条数 | 含义 |
|---|---:|---|
| CURRENT | 161 | 当前显示值，直接或派生自当前 canonical |
| STATIC | 28 | 模板壳固定文案/结构默认/空数组占位，`canonical="shell"` |
| NOT_MEASURED | 13 | 未测量（非 0），如 RULER 总分、1366 几何、像素历史、roles/components |
| DIAGNOSTIC | 10 | 诊断列，不替代账本分母（G4 状态格、锚点并集、g4-state routes 等） |
| HISTORICAL | 3 | 历史快照（governance.history、chain.total.historical、pulse.commit_note 等） |

按 canonical 来源类型：**direct 141**（真实文件 + JSON Pointer，构建时逐条校验指针存在）、**derived 38**（`派生：计算式/多源组装`）、**shell 36**（其中 28 条 status=STATIC，另 8 条 shell 占位但 status=NOT_MEASURED）。

### 2.3 STATIC 字段（28 条，`canonical="shell"`）

```
/build_artifact, /build_tool
/profile/schema, /profile/project/summary, /profile/project/what_it_is_not,
/profile/baseline/frozen_at, /profile/baseline/note,
/profile/scores/dimensions/[]/key, /profile/scores/dimensions/[]/unit, /profile/source_files/[]
/manifest/schema, /manifest/spec_counts/source,
/manifest/contract_baseline/entries, /manifest/contract_baseline/hash_match,
/manifest/contract_baseline/hash_mismatch, /manifest/contract_baseline/missing,
/manifest/contract_baseline/note
/alignment/schema, /alignment/matrix_title, /alignment/groups,
/alignment/matrix_surfaces, /alignment/matrix_states, /alignment/matrix_viewports
/governance/schema, /governance/drift/[]/id
/chain/schema, /chain/segments/[]/evidence/[]/date
/pulse/schema
```

### 2.4 NOT_MEASURED 字段（13 条）

```
/profile/scores/total                         （RULER 加权总分未测，不得用 56.4/43.7 合成）
/alignment/geometry/final_geometry_1366       （无同画布 1366 几何快照）
/alignment/pixel_history/best|1366|diskwrite_fail
/alignment/contract/roles, /alignment/contract/components
/alignment/groups/[]/surface|state|viewport|verdict|pixel|ssim   （QT 矩阵当前为空，预留）
```

> 说明：`/alignment/groups/[]/stage`、`/note` 虽在预留数组内，但 canonical 有对应来源（`contract.json#/rows/[]/stage|note`），故标 CURRENT；同组其余未测格标 NOT_MEASURED。

### 2.5 六键必含 KPI 对齐（值与 canonical 一致）

- **profile**：project.name=AutoTask；git{branch=main,head=7ecd1f6,upstream=origin/main,ahead=0,behind=0}；scores.total=NOT MEASURED、target=100、shippable=false、gate{id=NOT-READY,name=accepted=0,passed=false,p0_failed=6}、dimensions[5]、evidence_structure、source。
- **manifest**：denominator.total=63（page23/dialog21/sheet16/system3/login0；measured20/no_prototype41/deprecated2/uncovered0）；apps[]=63（key/title/kind/proto_exists/status/status_class/entry/note/thumb/screenshot/evidence/accepted/stage）；spec_counts{gui14,pages23,dialogs21,sheets16,system3,login0}；not_measured=43。
- **alignment**：stages G1–G5；summary{surfaces14,groups0,blocked14,accepted0,surfaces_at_g1=2/g2=2/g3=3/g4=0/g5=0,anchors_total30,anchors_bound28,anchors_exempt2,anchors_measured28,anchor_coverage0.9333,state_cells=19/450,ratio0.0422,max_delta2.0}；groups[]（预留）；anchor_summary；contract。
- **governance**：items[]=4（traceability66.3/consistency67.1/gate_effectiveness61.9/ci_coverage30.25，复合 56.4）；flags[]=3（formal_release_ready=false、controlled_handoff_ready=false、installer_signed=true）；external_evidence[]=6；drift[]=11；另含 composite、flags_raw、history、blockers。
- **chain**：segments[]=7（no/key/name/input/output/score/weight/boundary/evidence{text,date}/note）；note=chain.json#/deliverable；total.score=43.7。
- **pulse**：summary{commits82,untracked15,ahead0,behind0,upstream=origin/main}；branches[]；commits[]（近 7 天，82 条）；uncommitted{modified9,deleted0,untracked1,names}。

> 命名差异已在条目 note 标注：sample 的 `apps[].key/title` 对应任务卡的 `id/name`；`commits[].message` 对应 canonical `subject`；`segments[].boundary` 取 canonical `source`；`pulse.summary.untracked` sample 取未提交总数 15（真正 `??` 未跟踪为 1，见 note）。

---

## 3. 与原 `_provenance` 的对应关系

两套机制方向相反、互补，不重复造真值：

1. **canonical 侧（已存在）**：`docs/board-data/*.json` 共 **648 个数值叶子**，每个在文件顶层 `_provenance` 登记 `{source, as_of, status}`，由 `tools/board/validate_data.py --check` 强制 100% 覆盖（本次 PASS）。各文件 provenance 条数：surfaces 199、contract 207、governance 39、chain 16、pulse 187。
2. **新板侧（本次新建）**：`source-registry.json` 回答"新板 `BOARD_DATA` 的每个显示字段从哪来"。
   - **141 条 direct**：`canonical` 指向 `docs/board-data/<file>.json#/JSON-Pointer`，目标叶子本身就带 `_provenance`，可沿指针回到来源审计。
   - **38 条 derived**：`canonical="派生：<计算式/多源>"`，例如 `anchor_coverage=28/30`、`not_measured=63-20`、`uncommitted.names` 由 `uncommitted[].path` 连接；派生只做组装/算术，不新增测量值。
   - **36 条 shell**：模板壳固定文案/空数组/结构默认（`canonical="shell"`），无 canonical 数值来源。
3. **`_inputs` 与 registry 的区别**：`_inputs` 记录 canonical JSON 派生自哪些底层文件（sha256），由 `refresh.py` 维护；registry 记录新板显示字段到 canonical 的映射。二者都指向 `docs/board-data`，但层级不同（底层输入 → canonical 叶子 → 新板字段）。

---

## 4. 活代码 / 活文档路径清扫清单

### 4.1 已改（活文件）

| 文件 | 改动 |
|---|---|
| `tools/board/validate_data.py` | `DATA_DIR` 改为 `docs/board-data`；docstring/argparse 中 `docs/board/data` 字面量同步 |
| `tools/board/refresh.py` | `DATA_DIR` 改为 `docs/board-data`；docstring、STALE 修复提示、`[write]` 打印等所有指到 data 文件的字符串同步 |
| `docs/board/generate_baseline.py` | `DATA_DIR = BOARD_DIR.parent / "board-data"`（旧板归档前仍原地可跑，只读新目录）；顶部 docstring 同步；新增迁移说明注释（不含旧字面量，避免 grep 门命中） |
| `tools/check_freshness.js` | `boardDataDir` 常量改为 `docs/board-data`；注释/报错/`rel` 拼接共 6 处同步 |
| `docs/board/SOURCE-OF-TRUTH.md` | 全部当前位置引用 `docs/board/data` → `docs/board-data` |
| `docs/board/REFRESH.md` | 同上（含示例报错路径） |
| `docs/governance/MEASUREMENT-RULES.md` | 活跃测量规则中"唯一来源"路径改为 `docs/board-data/*.json` |
| `docs/00-canon/TRUTH.md` | canon 当前指针（横幅/§当前显示值）改为新路径 |
| `workflow/metrics.json` | `superseded_by` 与 note 中显示数据源指针改为 `docs/board-data/*.json`（仅字符串，未动任何指标数值） |
| `docs/board-data/README.md` | **新增**：唯一 canonical 定位、`_provenance/_inputs/_refresh` 三键含义、校验/刷新命令、迁移与新代码指向规则 |
| `prototype/board/data/source-registry.json` | **新增**：本报告第 2 节的唯一映射表 |

### 4.2 经判断**未改**（避免误伤历史 / 越界）

- **`EVIDENCE/**` 全部历史证据**（含 `EVIDENCE/2026-12-09/PLAN.md`、`_inspect.txt`）：只增不改，未动。
- **`docs/governance/GAP-ANALYSIS.md`**：文件首行自述"保留作为历史审计记录，不再作为当前状态引用"，其中旧路径属历史正文，保留。
- **`docs/governance/COMMIT-PLAN.md`**：2026-12-08 时点的提交计划叙述（"在窗口内被改写"等），属时点记录，保留。
- **5 个 canonical JSON 内 `_provenance.source` 的旧路径字样**（如 `docs/board/data/pulse.json（…冻结副本…）`）：这是逐叶子的**审计出处文本**，记录测量/冻结当时的路径，属 provenance 历史，不做批量改写；文件当前物理位置以 `docs/board-data/README.md` 为准。`validate_data.py` 只校验 source 非空，不校验路径字符串。
- **`.github/workflows/android.yml`**：全文件无 `docs/board/data` 字面量（仅按不变路径调用 `refresh.py`/`validate_data.py`/`generate_baseline.py`），无需改。
- **`docs/board/PUBLISH.md`、`docs/board/README.md`**：无旧路径字面量，未改。
- **`docs/board/AUTOTASK-BASELINE.html`**：旧板生成产物，由 `refresh.py` 真写时用新目录数据重新生成（见第 5 节），未手工编辑；旧板整体归档由 Organizer 收口阶段执行。
- **`prototype/board/*.html`、`prototype/board/tools/*`**：B 领域，未触碰；仅写入 `prototype/board/data/source-registry.json`。

---

## 5. `_inputs` 漂移与真写自洽

路径迁移本身（`git mv`）**不改变任何 `_inputs` 路径**（五个文件的 `_inputs` 都指向 design/EVIDENCE/workflow/TASKS/collector，无一项指向 data 目录）。
漂移来自本次**活文档编辑改变了输入文件字节**（`MEASUREMENT-RULES.md`、`workflow/metrics.json`），`refresh.py --check` 据此报 governance/chain 的 `_inputs` STALE。按任务授权跑了一次 `python tools/board/refresh.py` 真写，digest 自洽。变化明细（index 旧值 → 工作树新值）：

**governance.json `_inputs`（2 项变化）**

| 输入文件 | 旧 sha256（前 16） | 新 sha256（前 16） |
|---|---|---|
| `docs/governance/MEASUREMENT-RULES.md` | `fdb2adbe8a2849c4` | `bc3167ca953e93ca` |
| `workflow/metrics.json` | `b439eee9aa4699ad` | `6085fd1f236a2eb3` |

**chain.json `_inputs`（1 项变化）**

| 输入文件 | 旧 sha256（前 16） | 新 sha256（前 16） |
|---|---|---|
| `docs/governance/MEASUREMENT-RULES.md` | `fdb2adbe8a2849c4` | `bc3167ca953e93ca` |

其余 `_inputs`（surfaces/contract/pulse 全部，chain 的两个 EVIDENCE 输入）sha256 不变。

真写的机械副作用（均为 `refresh.py` 设计内行为，非手工改数）：

- `pulse.json` 离线重采：commits 84→82、uncommitted 15、`generated_at`/`_refresh` 更新，`_provenance` 剪枝补登（叶数 217→187）。
- `governance.json`：`as_of=2026-12-09`、`head=7ecd1f6`、`drift_auto` 按当前 git 脏状态刷新；**人工审计分 56.4 与四子项未变**。
- `contract.json`/`surfaces.json`/`chain.json`：业务字段 0 diff，仅 `_inputs`/`_refresh` 元数据更新。
- 重建旧板 `docs/board/AUTOTASK-BASELINE.html`（42 项生成器自检 PASS）。
- 真写后 `refresh.py --check` 幂等 exit 0（见第 6 节）。

---

## 6. 验收命令输出（粘贴）

### 6.1 `python tools/board/validate_data.py --check`

```
合计：648/648 数值叶子已覆盖；扫描 5 个 JSON 文件
RESULT: PASS
VALIDATE_EXIT=0
```

### 6.2 `python tools/board/refresh.py --check`

```
SUMMARY: PASS 23 / WARNING 0 / FAIL 0 / BLOCKED 0
RESULT: PASS
[check_governance.js（治理文档/注册表/哈希）] PASS (exit 0)
[check_core.py --json（V2.0-Core 治理）] PASS (exit 0)
[CHECK] PASS：refresh --check exit 0。
REFRESH_CHECK_EXIT=0
```

### 6.3 JSON 合法性

```
python -c "import json,io;json.load(io.open('prototype/board/data/source-registry.json',encoding='utf-8'))"
→ 退出码 0（另：fields=215, sample_covered=203）
```

### 6.4 活代码旧路径 grep

任务原命令 `grep -rn "docs/board/data" --include=*.py --include=*.js --include=*.yml .`（本机 Bash 不可用，用等价 PowerShell 递归扫描，排除 EVIDENCE/.git/archive/node_modules）：

```
0 hits
```

---

## 7. 未做 / 待 Organizer 收口

1. **未提交**：所有改动留在工作区/暂存区（`git mv` 已由 Organizer 预先暂存），未 `git add/commit/push`。
2. **旧板归档**：`docs/board/` 整体归档到 `docs/archive/board-20261208/` 由 Organizer 在收口阶段执行；本次未搬目录，旧生成器原地可跑（已验证 `generate_baseline.py` 42 项自检 PASS）。
3. **sample 对齐已完成**：sample 在任务执行期间出现（00:33），注册表已从"按 QT 模板预判"升级为与 sample 逐叶子对齐（203/203）。若 B 后续再改 sample 字段名/结构，需重跑构建脚本同步（构建脚本在 agent 工作区，未入库）。
4. **语义待 B 确认的两处命名**（已在 registry note 标注，不影响映射完整性）：
   - `pulse.summary.untracked` sample=15（取未提交总数），而真正未跟踪 `??`=1；
   - `alignment.summary.anchors_measured` sample=28（取 bound），与 g4-state 的锚点并集测量 11（DIAGNOSTIC）是两套口径，注册表分别登记。
5. **canonical `_provenance.source` 内旧路径文本**按第 4.2 节保留为历史审计出处；若 Organizer 要求统一改写为新路径，需单独授权批量改 5 个 JSON 的 provenance 字符串（不影响数值与校验）。
