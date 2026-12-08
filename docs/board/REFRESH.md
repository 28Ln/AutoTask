# 看板一键刷新 · refresh.py 使用说明

> 适用仓库：`<repo>`（Windows + PowerShell 7，Python 3.13 / Node 22）。
> 入口脚本：`tools/board/refresh.py`（纯 stdlib，离线，幂等）。
> 本文件只讲“怎么用、什么语义、失败怎么修、什么时候跑”，不重复 `SOURCE-OF-TRUTH.md` 的口径细节。

---

## 1. 一条命令怎么用

在仓库根目录（`autotask/`）执行：

```powershell
# 真写：重采脉搏 → 合并派生字段 → 重建 HTML → 跑全部门禁 → 打印 diff 摘要
python tools/board/refresh.py

# dry-run / CI：只算不写。有漂移/STALE 或任一门禁红 → exit 1；否则 exit 0
python tools/board/refresh.py --check
```

真写模式依次做这些事（任何一步红都会非 0 退出，并打印“哪一步红、怎么修”）：

1. 复用 `docs/board/collect_git_pulse.py` 的函数重采 git 脉搏（**离线，不 fetch、不联网**）。
2. 合并/刷新 `docs/board/data/*.json` 中“由底层事实派生”的字段（见 §4），**保留每个 JSON 的顶层 `_provenance`**，新数值叶子自动补登记。
3. 调 `docs/board/generate_baseline.py` 重建 `docs/board/AUTOTASK-BASELINE.html`（HTML 只能由生成器写，**不手改**）。
4. 依次跑：
   - `python tools/board/validate_data.py --check`（数值叶子 `_provenance` 100% 覆盖）
   - `python docs/board/generate_baseline.py --check`（41 项自检，不写盘）
   - `python scripts/governance/check_core.py --json`
   - `node tools/governance/check_governance.js`
5. 打印 diff 摘要：每个文件哪些业务叶子变了、旧值→新值、合计多少处。

`--check` 模式不写任何文件：它在内存里算出“将要写什么”，若 `_inputs` digest 不一致或派生字段有漂移，直接判 **STALE/DRIFT** 并提示 `run python tools/board/refresh.py`；无漂移时再跑上面的只读门禁，全绿才 exit 0。

**`--check` 不重采活快照（重要，2026-12-08 修正）**：`pulse.json` 与 `governance.drift_auto` 记录的是"最后一次真写刷新时"的 git 状态，HEAD 每提交一次都会变。如果 `--check` 去重算它们，防漂移门禁就会**每提交必红**，等于又变成"追 HEAD"。
所以：

- `--check` 只判定**底层输入**（`_inputs` 里各文件 sha256）与**可复现派生**（G3 绑定、G4 状态格、任务图/TASK 卡计数）是否落后；
- 活快照（pulse / drift_auto）只在 `python tools/board/refresh.py` 真写时刷新，属于 session 收尾动作，不参与 CI 判定；
- 需要新脉搏时，显式跑一次真写（`refresh.py`），CI 不会因为"HEAD 前进"而变红。

### 幂等

连跑两次真写：第二次的**业务 diff 必须为 0**（`generated_at`、`_inputs`、`_refresh`、`_provenance` 以及 dirty 快照不计入业务 diff）。
`generated_at` 每次刷新都会变（刷新时间戳），这是预期；除此之外不应有业务数字变化。

### 文件格式保持

- `pulse.json` 保持 `indent=2`，其余 4 个 JSON 保持 `indent=1`；全部写回 **CRLF**、UTF-8 无 BOM、末尾换行。
- 只改写 `docs/board/data/*.json` 与生成器产出的 `AUTOTASK-BASELINE.html`；不碰 `STATE.json` / `STATUS.md` / `HANDOFF.md` / `docs/00-canon/*` / `design/final/**` / `EVIDENCE/**`。
- 不执行 `git add/commit/push`，不删文件。

---

## 2. head 语义：测量时的 commit，不追 HEAD

**核心约定（已写进代码与 `tools/check_freshness.js`）：**

- 每个 `docs/board/data/*.json` 的顶层 `head` = **该文件业务数据被测量/合并时所在的 commit**。
- 它**允许落后于当前 HEAD**（例如 `surfaces.json` 的人工审计停在 `f7012c3`，而当前 HEAD 已是 `a35d282`，这是正常的）。
- 判断新鲜度**不再看“head 是否等于/追上 HEAD”**；`head` 只做“是 HEAD 的 ancestor（含相等）”校验。
- 真正的新鲜度由 `_inputs` 的 sha256 决定（见 §3）。

两个容易混淆的字段：

| 字段 | 含义 | 谁来写 |
|---|---|---|
| 顶层 `head` | 该 JSON **业务内容**最近一次被测量/合并的 commit；只有当该文件的派生业务字段确实变化时才推进到本次 HEAD | `refresh.py`（仅 contract/governance/pulse 有派生更新时） |
| `_refresh.source_head` | 本次 `refresh.py` 运行时的 HEAD（刷新动作发生的位置），仅作运行痕迹，不代表业务数据重新测量 | `refresh.py` 每次写 |

`surfaces.json`、`chain.json` 没有可离线自动重算的派生字段（分数来自人工审计），refresh 只更新它们的 `_inputs`/`_refresh` 元数据，**不推进顶层 `head`**，避免假装重新测量。

HTML 顶栏对应显示：

- **数据测量提交**：取 `surfaces.head`（业务测量 commit），`data-source-head` 记录本次刷新运行 HEAD；
- **刷新运行**：`_refresh.generated_at`；
- **工作树**：`_refresh.dirty`（`true`→“脏树（有未提交改动）”，`false`→“干净”）。

---

## 3. 新鲜度按 `_inputs` digest 判定

每个 data JSON 顶层都有 `_inputs` 数组，元素为 `{ "path": "<相对仓库根路径>", "sha256": "<文件 sha256>" }`，列出该文件显示数字真正派生自的底层事实文件。例如：

- `contract.json`：`design/final/contract/*.contract.json`、`*.bindings.json`、`thresholds.json`、`EVIDENCE/2026-12-08/g3-bindings/bindings-summary.json`、`EVIDENCE/2026-12-08/g4-eval/g4-state.json`、`workflow/ui-1to1-closeout-tasks.json`、`TASKS/TASK-*.md`；
- `governance.json`：`workflow/metrics.json`、`docs/governance/MEASUREMENT-RULES.md`；
- `surfaces.json`：`design/final/autotask-ui-final-v2.html`、`manifests/prototype-manifest.json`；
- `chain.json`：`EVIDENCE/2026-12-07/e2e-01/REPORT.md`、`EVIDENCE/2026-12-07/8h-sprint/SCORECARD.md`、`docs/governance/MEASUREMENT-RULES.md`；
- `pulse.json`：`docs/board/collect_git_pulse.py`（脉搏本体每次由 git 重采）。

> 并发写入中的 WIP 目录（如 `EVIDENCE/2026-12-08/g4-states/`）在它成为 `contract.g4_source` 之前**不纳入** `_inputs`，避免刷新幂等被并发写入打断；一旦它被正式引用，应加入 `INPUT_SPECS`。

判定规则：

- `refresh.py` 真写时重算所有 `_inputs` 的 sha256 并回写；`--check` 时比对“磁盘当前 digest / 文件集合”与记录值。
- `node tools/check_freshness.js` 会逐个重算 `_inputs`：**文件缺失或 sha256 不一致 → FAIL**，并打印：
  ```
  docs/board/data/contract.json: 输入 digest 不一致：EVIDENCE/.../g4-state.json
        recorded=6e645214… actual=659c9d05…
        输入已变化但看板数据未刷新；请运行 python tools/board/refresh.py
  ```
- `_inputs` 缺失（旧数据）同样 FAIL，提示先跑 refresh。

`workflow/metrics.json` 已降级为 `status="historical"` + `superseded_by="docs/board/data/*.json"`：`check_freshness.js` 对它只校验“存在、可解析、schema/as_of/head 自洽、31 个必备指标条目内部完整”，**不再**与 progress-state / CSV / PROJECT_STATUS.html / ui-state / task graphs 做等值比对（那些派生视图由各自门禁负责）。

---

## 4. refresh 自动更新什么、保留什么

**只更新“由底层事实机械派生”的字段：**

| 文件 | 自动派生内容 |
|---|---|
| `pulse.json` | 整段由 `collect_git_pulse.py` 重采（提交/方向/模块/日提交/分支/未提交）；保留有效 `_provenance`，新叶子补登记、失效指针清理 |
| `contract.json` | G3 绑定汇总（`*.bindings.json` 的 anchors/bound/exempt/unknown/classes）、G4 状态格（`g4-eval/g4-state.json`）、任务图计数（`ui-1to1-closeout-tasks.json`）、TASK 卡计数（`TASKS/TASK-*.md` → `task_cards`）；合并新落地的契约行 G3 段 |
| `governance.json` | `drift_auto`：本地 git 分支/HEAD/脏树文件数/ahead-behind（离线，不 fetch）；**保留**人工 `drift` 叙述与 `ci` 远端块不动 |
| 全部 5 个 | `_inputs`（digest）、`_refresh`（generated_at/source_head/dirty 标记）、新数值叶子的 `_provenance` 登记 |

**绝不自动重算/覆盖的人工审计值：** `surfaces` 20/63、`governance` 复合 56.4 与四子项、`chain` 43.7、三新标志位、`accepted`、G1/G2/G4/G5 门与几何/pixel 裁决等。这些需要人按证据测量，refresh 只更新它们的元数据，不伪造分数。

**`_provenance` 保护：** 每个 JSON 顶层 `_provenance`（数值叶子 → source/as_of/status）必须保留；refresh 对新增叶子补登记，对 pulse 重采后不再存在的陈旧指针做清理（仅清理失效指针，不删整个 `_provenance`）。

### 真实合并示例：templates 契约（2026-12-08）

`templates.contract.json` + `templates.bindings.json` 落地后，refresh 首次运行把 templates 的 G3 机械合并进 `contract.json`，口径实算如下（**不是拍脑袋**）：

- 锚点合计 **30** = home 10 + tasks 8 + templates 12；bound **28** = 10 + 8 + 10；exempt **2**（均在 templates）；unknown **0**。
- `totals.G3` = **3**（home/tasks/templates 三行 `gates.G3=true`）；新增 `totals.machine_contracts=3`（有机器契约的面数）。
- **矩阵行数仍是 14，不是 15**：`contract.rows` 对应 14 个原型 section，templates 本就是 `row[4]`，本次只是把它的 G3 段从 `NO_BINDINGS` 填成 `BOUND`；“14 面契约矩阵”与“3 面有机器契约”是两个口径，不新增第 15 行。
- templates 的 G1/G2 证据在 `EVIDENCE/2026-12-08/templates-g1g2/`（G1 四态 IR、G2 正式契约），但 refresh **只机械合并 G3 绑定**；G1/G2/G4/G5 门与 `accepted` 仍需人按证据裁决，不自动置 true。

---

## 5. 失败怎么修

| 门禁/现象 | 含义 | 怎么修 |
|---|---|---|
| `refresh.py --check` 报 STALE/DRIFT | `_inputs` digest 或派生字段与磁盘不一致（只算不写） | 跑 `python tools/board/refresh.py` 真写，再 `--check` |
| `node tools/check_freshness.js` 报 digest 不一致 | 输入文件改了但看板没刷新 | 同上，跑 refresh；不要手改 `_inputs` |
| `validate_data.py --check` 红 | 有数值叶子缺 `_provenance` 或登记了失效指针 | 先跑 refresh 自动补登记；仍红则按输出指针修 `_provenance`（保留既有登记，勿整键删除） |
| `generate_baseline.py --check` 红（41 项） | data 数字与生成器断言不一致 | 先 refresh 合并派生字段；HTML 只能由生成器重建，**禁止手改 HTML** |
| `check_core.py --json` 红 | V2.0-Core 治理工件问题 | 按其 JSON 输出修 STATE/任务卡/证据等；refresh 不替你改这些 |
| `check_governance.js` 红 | 治理文档漂移/注册表/哈希 | 按 `node tools/governance/check_governance.js` 输出修复 |
| refresh 真写后某门禁红 | data 已写、HTML 已重建，但校验未过 | 按上表修根因后**重跑 refresh**（幂等，可安全重复） |

退出码：成功 0；任一校验红 / STALE / 异常 → 1。

---

## 6. 脏树（dirty）怎么显示

- 刷新时 `git status --porcelain` 的未提交文件数写入 `_refresh.dirty_count` 与 `governance.drift_auto.dirty_count/dirty_paths`（离线本地状态，不 fetch）。
- HTML 顶栏“工作树”显示：`data-dirty="true"` → **脏树（有未提交改动）**；`false` → **干净**。
- dirty 是运行时工作树状态，会被 refresh 自身写文件影响（一阶滞后），因此**不计入幂等业务 diff**；它只用于提示“当前看板基于未提交工作区”，不代表数据错误。提交前请人工 `git diff` 复核。

---

## 7. 谁在什么时机跑

- **AI / 执行者 session 收尾**：在写 `HANDOFF.md` 之前跑一次 `python tools/board/refresh.py`（真写），确认 validate / generator / check_core / check_governance 全绿；本命令不提交，`git add/commit/push` 由人决定。
- **改了底层输入之后、提交之前**：改了 `design/final/contract/*.bindings.json`、`EVIDENCE/**/g4-state.json`、`workflow/ui-1to1-closeout-tasks.json`、`TASKS/TASK-*.md`、`workflow/metrics.json` 等，先跑 refresh 再提交，避免 CI 防漂移红。
- **CI（`.github/workflows/android.yml`）**：在生成器/数据链门禁后执行防漂移 step（离线）：
  ```powershell
  python tools/board/refresh.py --check && python tools/board/validate_data.py --check && python docs/board/generate_baseline.py --check
  ```
  任一失败即红；该 step 不依赖网络，不改动既有 gradle/lint 的 `continue-on-error` 设定。

---

## 8. 不做什么（边界）

- 不 `git add/commit/push`，不删文件，不移动 `tools/`。
- 不改 `STATE.json` / `STATUS.md` / `HANDOFF.md` / `docs/00-canon/*` / `design/final/**` / `EVIDENCE/**`。
- 不手改 `AUTOTASK-BASELINE.html`（只由 `generate_baseline.py` 写）。
- 不新建第二份 `STATE.json`/`STATUS.md`，不在仓库根目录放报告。
- 不把 `_provenance` 丢掉；不把人工审计分伪装成自动派生值。
