# AutoTask 对齐「项目进度全链路跟踪」参考实现：差距与实施报告

- 日期：2026-12-07（UTC+8）
- 基线提交：`8c11463`（main，工作区 52 项未提交）
- 参考物：Sleepware 参考包（六本账 + G1–G5 流水线 + 六视图单文件看板）
- 本报告口径：所有数字来自 `docs/board/data/*.json`（本轮从仓库实盘盘点，只读取证），凡历史判断均标日期

---

## 0. 结论先说

1. **方法层不缺，缺的是"尺子"和"唯一出口"。** AutoTask 已有分母（63 面）、任务图（22 个）、单一指标对象（`workflow/metrics.json`）、6 个能真跑的门禁。缺的是：契约阶段没有可计算的判定标准（G3 绑定无字段、像素门槛无出处、G4 分母未定），以及没有一个把六本账合成一屏、可点开证据的入口。
2. **真实进度比文档自述更靠后。** 63 面里只有 14 面有契约账，其中仅 `home`、`tasks` 到 G2；**G3/G4/G5 全为 0，`accepted` 全为 0**；锚点 18 个、绑定数无字段可算。
3. **最危险的不是缺功能，是"文档说绿、远端是红"。** GitHub Actions 最新一次 `#35@8c11463` 在 Repository gates 就失败，后续 check_core/证据/数据链门禁全部 skipped；而本地脏树全绿依赖 52 项未提交修改。**看板如果照抄文档，会显示一个不存在的绿色项目。**
4. **证据链断在"入库"这一步。** `EVIDENCE/2026-12-05/06/07` 与 `TASK-0003/0004/0005` 全部未跟踪（E2）；远端 main 只备份到 `8c11463`。任何指向这些路径的看板链接，在干净 clone 上都是断链。
5. **本轮已把缺口变成可见：** 交付 `docs/board/`（六视图单文件控制室 + 可重跑生成器 + 5 份数据源副本），并把差距写成这份报告与 63 面逐面账本。

---

## 1. 参考实现的"对齐"其实有四层，不是一张页面

| 层 | 参考做法 | AutoTask 现状 |
|---|---|---|
| 方法 | 六个问题各一本账：在哪 / 下一步 / 卡在哪 / 分母多大 / 凭什么算 / 最近改了什么 | 六本账的数据散在 6 处，没有统一叙事 |
| 尺子 | G1 测量→G2 契约→G3 绑定→G4 几何→G5 验收，每级有可计算门槛 | 只有 G1/G2 有真凭据；G3/G4/G5 的定义在仓库里没有落地物 |
| 账本 | 每个数字带来源、时间、分母、失败项 | 有 `metrics.json` 单源，但 `pages/audit/governance` 三处口径不一致（见 §3.2） |
| 交付形态 | 1 文件 6 视图 + 生成器 + git 脉搏 + 原始原型源 + 稳定 URL | 本轮补齐前 3 项；原始原型源已有；稳定 URL 还没有 |

一句话：**参考包给的是顺序（先盘点→再定尺→先证据→再分数），AutoTask 现在卡在"定尺"这一步。**

---

## 2. 六本账逐本对账

| # | 账 | 已有（可直接用） | 缺什么 | 差距量化 |
|---|---|---|---|---|
| 1 | 进度看板 | 22 任务图状态、G0–G5 阶段枚举、`STATE.json` blockers | 无单一入口；分数不成体系（多个百分比互不可比） | 63 面中只有 20 面有面级判断；无逐面账本 |
| 2 | 原型全量 | 唯一 canonical 原型 `design/final/autotask-ui-final-v2.html`（203,720 B、14 section、84/84 状态可切、6 个 showSheet 面）；`design/final/previews/` 14 张页面预览 | 原型的**状态级**库存没有机器清单；6 个 sheet 面无独立截图 | 分母 63 面：measured 20 / 无原型 41 / 废弃 2 |
| 3 | 契约矩阵 | `design/final/contract/home.contract.json`、`tasks.contract.json`；3 对 IR 几何 gate 可比 | G3 绑定六分类（direct/component/layout/series/dynamic/exempt）**仓库无字段、无脚本**；像素 diff 工具不存在；G4 覆盖率分母与 2dp 口径未定义 | 14 面有账，G1 2 / G2 2 / G3 0 / G4 0 / G5 0，accepted 0；anchors 18，bound = NOT MEASURED |
| 4 | 治理账面 | 门禁真跑：`check_governance` 23/23、`check_core` 20/20、`check_evidence` 0 FAIL/25 WARN；8 个 tag；`GAP-ANALYSIS` 29/22/2/1 | 四子项没有权重与公式；发布三标志没有单列；CI 红绿不在账上 | 复合 **56.4**（可回溯 66.3 / 一致性 67.1 / 门禁 61.9 / CI 30.25） |
| 5 | 全链路 | 引擎/记录/导入/复核代码全部真实存在（RunStore、SignalHub、TaskImporter…）；`runs-646.jsonl` + `success-run.json` + `run.mp4`（模拟器） | 没有按价值流分段；"能用/不是/缺什么"没有判词 | 7 段 **43.7**；打包发布只有 25（判定"不是"） |
| 6 | 变更脉搏 | git 现场可直接采 | 采集器与快照 | 7 天 **77** 提交（文档 28/22/20/7，12-05~07 为 0）；未提交 **52**（31 M + 21 ??）；main 与 origin/main 齐平 |

**读法**：第 1、2 本是"盘点"，AutoTask 基本做到了；第 3 本是"尺子"，只完成 1/7；第 4、5 本是"分数"，能算但没有公式；第 6 本是"体温"，缺一个每天自动跑的采集器。

---

## 3. 五个硬缺口（不补，看板做出来也不可信）

### 3.1 尺子缺三件：绑定分类、像素门槛、G4 分母

- **G3 绑定无落地物**：`design/final/contract/*.json` 只有 order 节（anchors 18），没有 owner 归属字段；仓库也没有把「selector → 生产控件」写成六分类的脚本。→ 契约矩阵里这一列只能是 NOT MEASURED。
- **像素门槛无出处**：全仓库检索 `12%` / `0.12` / `threshold_pct` **零命中**；`tools/ui-ir/diff-ir.js` 自述 "pixel diff still needs screenshots"；工作流引用的 `tools/audit/compare-1to1.js` 根本不存在。参考包的 12% 是 Sleepware 的，不能搬过来当门槛。
- **G4 分母未定**：覆盖率按"契约全部节"还是"该态可见节"，以及 2dp 是否排除滚动裁剪轴，仓库没有定义。同一对证据，工具用 4dp 判过，账本用 2dp 判不过（`tasks` normal 行 y=-4dp）。

### 3.2 同一件事有 3 套口径（会直接污染看板）

- **原型状态**：`2026-12-02` 审计写 72/84，`UI_STATE_MATRIX.md`（12-03 修订）与当前 HTML 实测为 84/84。
- **sheet 数**：旧审计写 15 个 `class="sheet"`，当前原型是 1 个复用容器 + 6 个 `showSheet` 面。
- **生产状态覆盖**：代码估算"约 45/84"、逐页定性矩阵、5 张设备截图三者分母不同，却被并列引用。
- **任务图 gate 与本账 G1–G5 同名不同义**：任务图的 G4 指"真实 E2E"，本账 G4 指"几何达标"。

→ 参考包的第 4 条硬规则是"一个数字只有一个来源"。AutoTask 现在是**一个数字三个来源，而且没标哪个是当前**。

### 3.3 文档与现场反向漂移（最需要立刻修）

- `TRUTH.md §6`、`AI-HANDOFF.md §9`、`GAP-ANALYSIS §G` 都称"远端 CI 尚未实际触发"；实际 GitHub Actions 已有 #15–#35，**#35@8c11463（12-06）failed**，卡在 Repository gates，其后 check_core/证据/数据链全 skipped（https://github.com/28Ln/AutoTask/actions/runs/47614833587 ）；#33/#34 曾成功。
- `metrics.json` 停在 `as_of 2026-12-06`，而 12-07 有一次 8h 冲刺（自评 sprint 90/100、整体 56.7）没进指标对象。
- `GAP-ANALYSIS` 的 29/22/2/1 停在 12-03，未复评。

### 3.4 证据不在版本库里（E2 而非 E1）

`git ls-files EVIDENCE/2026-12-07` 结果为 0。`EVIDENCE/2026-05/06/07`、`TASK-0003/0004/0005` 均未跟踪；远端 main 只到 `8c11463`。**看板的每一条证据链接都必须能在干净 clone 上打开，否则它就是装饰。**

### 3.5 工作树不可复现

52 项未提交（31 M + 21 ??）横跨 app/工作流/证据/任务卡。`8c11463` 无法复现当前工作树，因此"当前分"到底是树的分还是提交的分，说不清。参考包对应条款是"静态快照必须显示生成时间、基线提交、数据源"——本轮看板已带上这三项，并且明确写"快照来自脏树"。

---

## 4. 已有可复用资产（省工，不必重造）

- 分母与屏幕结构：63 面清单（`docs/board/data/surfaces.json`），含生产入口路径与缺口分类。
- 任务图：`workflow/ui-1to1-closeout-tasks.json`（22 个，带 gate 字段）+ `progress-state.json` 派生汇总。
- 单源指标：`workflow/metrics.json`（每项带 value/unit/source/evidence_tier），是全仓最接近参考包口径的文件。
- 门禁：6 个能真跑（governance/core/evidence/freshness/dashboard/root_whitelist），其中 `check_evidence.py` 已经有"证据必须存在"的硬失败能力。
- 证据规范：`EVIDENCE/YYYY-MM-DD/<task>/REPORT.md + CHECKS.txt` 结构可直接对接看板的证据目录字段。

---

## 5. 本轮交付（把缺口变成可点开的东西）

- `docs/board/AUTOTASK-BASELINE.html`：单文件六视图（`#board` / `#prototypes` / `#contract` / `#governance` / `#chain` / `#pulse`），默认进度看板，卡片可点开 inspector 看证据。
- `docs/board/generate_baseline.py`：可重跑生成器，含 `--check` 自检；页面数字不手改。
- `docs/board/data/`：`surfaces.json`（63 面）/ `contract.json`（14 面 × G1–G5）/ `governance.json`（四子项 56.4）/ `chain.json`（7 段 43.7）/ `pulse.json`（77 提交 / 52 未提交）。
- `docs/board/collect_git_pulse.py`：git 脉搏采集器，7 天窗口可复跑。
- 明确不合成"加权总分"：AutoTask 没有"原型分"这把可测的尺子，页面用一张 NOT MEASURED 卡把这件事摆在最显眼的位置。

---

## 6. 实施顺序（先定尺，再扩面，最后才谈组合层）

**P0 定尺（1–2 天，必须人参与裁决）**
1. 把 G3 六分类写进 `design/final/contract/` 的 schema，并给出 `bound` 的计算脚本。
2. 定像素门槛（建议先按参考包的 SSIM 0.97 起，标"未校准"），并在 `diff-ir.js` 落成可跑的输出字段。
3. 定 G4 覆盖率分母与 2dp 是否排除裁剪轴，写进 `docs/governance/`。

**P1 清账（1 天，纯执行）**
4. 把 52 项未提交按主题分组 checkpoint，让 `8c11463` 之后的树可复现。
5. 把 12-05/06/07 证据与 TASK-0003/4/5 入库，让看板链接在干净 clone 上不断。
6. 修 CI #35 的 Repository gates 失败，让远端绿与本绿一致。

**P2 扩面（按下一批 5 面推进）**
7. `tasks`、`home` 深化到 G3/G4（已有契约与 IR，只差状态/视口证据）；`templates`、`logs`、`inbox` 先补契约再跑 IR（已有 12-03 设备截图 + 共享组件）。

**P3 组合层（等其他项目也有一本账再谈）**
8. 一个项目 = 一个仓库 + 一份档案 + 一个稳定 URL；组合层只做一张矩阵，不给每个项目做一套手工页面。

---

## 7. 需要人裁决的 6 件事

1. G3 六分类的枚举是否照参考包原样（direct/component/layout/series/dynamic/exempt）。
2. 像素门槛取多少、谁来校准、校准前是否允许出现在账本里。
3. G4 覆盖率的分母（全部契约节 / 该态可见节）。
4. 2dp 是否排除滚动裁剪轴（当前 `tasks` 因这一条被判不过）。
5. 52 项未提交如何分组入库（是否允许按主题多 commit）。
6. 「正式发布」「受控交接」「安装器签名」三个标志位的定义文本（仓库现在只有前者的间接表述）。

---

## 8. 口径与边界

- 本报告与看板的数字全部来自本轮实盘盘点（只读：git 只读命令、node/python 门禁实跑、GitHub API）；任何拿不到的值写 `NOT MEASURED` 并附原因，未用估计值填充。
- 历史判断一律标注日期：`GAP 29/22/2/1`（12-03）、`metrics`（12-06）、`原型 1:1 审计 6.9/10`（12-02）。
- 本报告不改 `PROJECT.md`、`STATE.json`、`docs/00-canon/*`；看板是派生只读快照，不是第二套真值。
