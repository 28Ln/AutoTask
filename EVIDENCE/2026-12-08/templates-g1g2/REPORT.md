# templates 面 G1+G2+G3 推进报告 · 2026-12-08

- 范围：把 `design/final/contract/DRAFT-templates.sections.json`（DRAFT_ONLY，12 锚点侦察）升级为正式契约 + G3 绑定账，并产出可复现的 G1 HTML IR 快照。
- 工作目录：`C:\Users\Administrator\Desktop\automation\repos\autotask`（Windows PowerShell 7.6.4 / python 3.13.16 / node v22.23.2 / headless Chrome）。
- 边界遵守：未改 `tools/ui-ir/`、`app/src/`、`docs/board/`、`STATE.json`、`HANDOFF.md`、`STATUS.md`、`docs/00-canon/`；未 git add/commit/push；未删文件；未做 G4/G5；未编造 androidIds。
- 结论先行：**templates 面 HTML 侧 G1 快照已闭环、G2 正式契约已立、G3 绑定账 `bind_anchors.py --check` 通过（12 锚点 = 10 bound + 2 exempt）。G4/G5 未测，不得宣称通过。**

---

## 1. 现在到哪个 gate

口径权威：`docs/governance/MEASUREMENT-RULES.md §1`（G1–G5）、`design/final/contract/thresholds.json`。

| Gate | 通过条件（摘要） | templates 本轮状态 | 证据 |
|---|---|---|---|
| **G1 测量** | 真实视口产出 `autotask.ui-ir/v1`，`route/screenState/dataFixture/theme/viewport` 五元组齐全、路径尺寸可复现 | **HTML 原型侧 PASS（4 态，390×844 dark）**；Android 运行时侧未做（需设备/模拟器，见 §6） | `ir/*.json`、`screenshots/*.png`、`manifest.json`、`COMMANDS.md` |
| **G2 契约** | `<route>.contract.json`：roles/components/states/tolerances 写清，`order[]` 锚点冻结 | **PASS（JSON 可解析、12 锚点冻结、schema 对齐 home/tasks、tolerances 引用 thresholds、responsive 标 360/390）** | `design/final/contract/templates.contract.json` |
| **G3 绑定** | 每锚点唯一归属类，target 可解析到真实生产对象；`bind_anchors.py --check` | **PASS（exit 0）**：templates 12 锚点，bound=10、exempt=2、unknown=0、invalid=0 | `design/final/contract/templates.bindings.json`、`bind-check.json` |
| **G4 几何** | 声明状态全测量 + 覆盖 ≥95% + 非裁剪轴关键偏差 ≤2dp | **NOT_MEASURED（未做，原因见 §6）** | 无 `g4-state.json` |
| **G5 验收** | 状态/行为/可访问性证据齐全且同数据态像素过门（像素门 provisional 未校准） | **不可产生**（G4 未过 + 像素门未校准，`can_produce_accepted=false`） | 无 |

> 重要：G1/G2/G3 通过**不等于** 1:1，也不等于 G4/G5；全仓 `accepted=false` 仍是正确状态。

### G1 通过条件与本轮证据

- 条件：真实视口 IR，五元组齐全、可复现。
- 本轮在 **390×844、dark** 下用 `node tools/ui-ir/extract-html.js` 抓了 **normal / empty / loading / long** 四态（超过任务要求的 normal+empty+1 第三态）。
- 每个 IR 均含：`schema=autotask.ui-ir/v1`、`platform=html`、`route=templates`、`screenState`、`dataFixture`、`theme=dark`、`viewport={w:390,h:844,unit:px}`、`source=file:///...`、`generatedAt`、`sections[12]`。
  - 字段映射：任务说的 state/fixture 在工具里叫 `screenState` / `dataFixture`（工具未改，按其原生字段记录）。
- 截图由 `tools/audit/capture-html-viewport.js` 产出，脚本断言 `innerWidth/innerHeight=390x844`（输出 `viewport {"innerWidth":390,"innerHeight":844,...}`），目检 normal 为三包+最近导入、empty 为通用状态层，内容正确。
- 可复现命令见 `COMMANDS.md` 与 §7。

### G2 通过条件与本轮证据

- 条件：契约 JSON 合法、锚点集合冻结、roles/components/states/tolerances 齐全。
- 产物 `design/final/contract/templates.contract.json`：
  - 顶层结构与 `home.contract.json`/`tasks.contract.json` 对齐：`schema/route/canvas/compare/stateModel/source/order/states/tokens/copy/constraints/responsive/evidence`，并按任务要求增量加 `as_of`、`tolerances`、`prototypeExtraStates`、`copyGaps`。
  - 12 个锚点均含 `id/name/role/component/htmlSelector/androidIds`（`role` 与 `component` 同值，`component` 供 extract-html.js 取 role）。
  - `stateModel`：`screenState` 冻结为与 home/tasks 同口径的 5 件套 `[normal,empty,loading,error,denied]`；`dataFixture` 按 templates 实际能力如实声明为 `[packData-3packs, long-block-40rows]`，并在 `note` 写清为何不照抄 0/1/12/48/220 五档任务 fixture；原型第 6 个 DEV 态 `long` 移入 `prototypeExtraStates` 并在 `states.long` 记录。
  - `tolerances` 只引用 `design/final/contract/thresholds.json`（`g4.delta_dp=2`、`tool_delta_dp=4`、`coverage_min=0.95`、`pixel.ssim=0.97 provisional`），**未另立阈值**。
  - `responsive` 标 `w360`/`w390`（包卡单列、筛选横向滚动）。
  - `androidIds` 不编造裸 R.id：templates 为 Kotlin 组装、`ids.xml` 无 templates 稳定 id，故用 `repo相对路径#token` 的 Kotlin 注入点引用（与 bindings target 同语法，token 均字面命中），并在 `source.androidIdConvention` 说明。

---

## 2. G3 绑定账：12 锚点分类分布

校验命令：`python tools/ui-ir/bind_anchors.py --check`（脚本 `discover_pairs()` 用 `glob("*.contract.json")` **自动发现** templates 契约与同名 bindings，**无需改脚本逻辑**）。

templates 路由结果（脚本原文）：

```text
[templates] anchors=12 bound=10 exempt=2 unknown=0 invalid=0
  OK  head         dynamic    .../TemplatesPage.kt#headerRow
  OK  banner       dynamic    .../TemplatesPage.kt#banner
  OK  filters      component  .../PlatformFilterRow.kt#PlatformFilterRow
  OK  grid         layout     .../TemplatesPage.kt#visible.forEach
  OK  pack         series     .../TemplatesPage.kt#packCard
      packEmpty    exempt     -
  OK  import       dynamic    .../TemplatesPage.kt#clickableRow
  OK  note         dynamic    .../TemplatesPage.kt#autotask_tpl_note
  OK  recent       dynamic    .../TemplatesPage.kt#sectionTitle
  OK  logrow       dynamic    .../TemplatesPage.kt#lastImport
  OK  state        dynamic    .../TemplatesPage.kt#renderError
      long         exempt     -
------------------------------------------------------------
TOTAL anchors=30 bound=28 exempt=2 unknown=0 invalid=0
CHECK PASSED
EXIT=0
```

分类计数（templates 12）：

| class | 数量 | 锚点 |
|---|---|---|
| dynamic | 7 | head、banner、import、note、recent、logrow、state |
| component | 1 | filters（共享 `PlatformFilterRow`） |
| layout | 1 | grid（`#packTemplates` 容器，生产无独立 ViewGroup，绑到 forEach 注入点/根 LinearLayout） |
| series | 1 | pack（`packCard()` 卡片工厂，N 张包卡；无 item XML，target 指 Kotlin 工厂） |
| exempt | 2 | packEmpty、long（均带 reason/approver/expires=2027-03-08） |
| direct | 0 | templates 无静态 R.id 直连控件 |
| unknown | 0 | 无 |

- `bound=10/12`；exempt 不计入分子、分母不缩（仍在契约 `order[]` 与未来 G4 分母内）。
- 全仓合计由 home(10)+tasks(8)=18 增至 **30 锚点 / bound 28 / exempt 2**；今日早间 `EVIDENCE/2026-12-08/g3-bindings/bindings-summary.json` 是 18/18 的时点证据，按"证据只增不改"未改动它。
- 两条 exempt：
  - **packEmpty**：原型筛选零结果静态空态（HTML:886），生产 `rebuild()` 仅在 `all.isEmpty()` 走 `kit.emptyState`（TemplatesPage.kt:73-80），filter 后 visible 为空时 :82-134 直接 forEach 0 项、无筛选空态分支；本轮无 target，记生产缺口，不硬凑。
  - **long**：原型 long 态注入的 40 行压测块（HTML:1977-1989），非真实业务组件，生产无对应结构。
  - 批准来源均写明为"2026-12-08 templates G1/G2 推进任务书（OrganizerAgent 委派、用户原始指令授权本轮建立绑定账并允许 exempt）"，到期日 2027-03-08，到期须重新裁决。

---

## 3. 静态 selector 命中数（normal 态 IR `meta.rootCount`）

来源：`ir/html-templates-normal-390x844-dark.json` 各 section `meta.rootCount`（= `querySelectorAll` 命中数，与可见性无关）。

| 锚点 | htmlSelector | rootCount | normal visible | 说明 |
|---|---|---:|---|---|
| head | `#templates .pagehead` | 1 | true | 页头 |
| banner | `#templates .inline-banner.accent` | 1 | true | 说明横幅 |
| filters | `#templates #packFilters` | 1 | true | 4 个筛选 button |
| grid | `#templates #packTemplates` | 1 | true | 网格容器 |
| pack | `#templates .pack` | 3 | true | PK-01/02/03 三张卡 |
| packEmpty | `#templates #packEmpty` | 1 | **false** | 静态存在但带 `hidden`，normal 不显示 |
| import | `#templates .importbox` | 1 | true | 导入区 |
| note | `#templates .note` | **2** | true（IR 仅采视口内 1 节点） | 原型 HTML:888 与 :892 两处说明；第二处在首屏视口外被裁剪，rootCount 仍为 2 |
| recent | `#templates .section` | 1 | true | 「最近导入 RECENT」标题 |
| logrow | `#templates .logrow` | 2 | true | 11.27 / 11.26 两行 |
| state | `#templates .state-layer[data-kind]` | 0 | false | 运行时注入，静态 DOM 0 命中 |
| long | `#templates .long-block` | 0 | false | 运行时注入，静态 DOM 0 命中 |

> 与 DRAFT 用 bs4 实测一致：除 `.note`(2)、`.pack`(3)、`.logrow`(2) 为多命中外，其余静态选择器唯一；state/long 为运行时注入。

---

## 4. 生产实现 vs 契约的已知缺口

核实基准：`app/src/main/java/top/xjunz/tasker/ui/platform/pages/TemplatesPage.kt`（367 行）、`PlatformFilterRow.kt`、`PlatformPageKit.kt`、`PlatformPageFragment.kt`、`app/src/main/res/values/strings_autotask.xml:391-421`、`app/src/main/res/values/ids.xml`。

### 4.1 生产侧缺失 / 部分缺失（锚点层面）

1. **packEmpty（筛选零结果空态）— 完全缺失**：无 filter-zero 分支、无对应字符串；G3 已 exempt。注意不要与全空态 `state` 混淆。
2. **state（通用状态层）— 部分实现**：
   - error：`renderError()`（TemplatesPage.kt:60-68）+ `kit.errorState`（PlatformPageKit.kt:423），重试回调由 PlatformPageFragment.kt:293 注入；
   - empty（全空）：`rebuild()` 的 `all.isEmpty()` 分支 `kit.emptyState`（:73-80，PlatformPageKit.kt:406）；
   - **loading 未实现**：TemplatesPage 未调用 `kit.skeleton()`（PlatformPageKit.kt:448 已有骨架能力但本页未用）；
   - **denied 未实现**：无文件/通知权限态。
3. **logrow（最近导入记录行）— 结构不一致**：原型是 2 行重复 `.logrow`（HTML:890-891）；生产 `addRecent()` 仅在 `TaskImporter.lastImport` 非空时渲染 **1 张聚合卡**（TemplatesPage.kt:357-365），无 item 布局/Adapter，故 G3 归 dynamic 而非 series；行数与信息密度差异留 G2/G4。
4. **note（说明文案）— 数量/承载差异**：原型 2 个 `.note`（HTML:888/892）；生产主说明在 :143（`autotask_tpl_note`），第二条说明由 `conflictCard()` 内 `kit.note(autotask_tpl_conflict_note)`（:345）承载；逐字 1:1 对齐待 G2。
5. **head（页头）— 无稳定 R.id**：`headerRow`/`importIconButton` 均代码创建（:85-104、:147-165），`ids.xml` 无 templates id；契约 androidIds 用注入点引用。生产导入按钮是文本 `＋`（:150），原型是图标 iconbtn（HTML:866），视觉对齐待 G2。

### 4.2 生产侧多出（原型静态 DOM 没有，反向差异）

- **conflictCard 导入冲突处理卡**（TemplatesPage.kt:330-347，`autotask_tpl_conflict_*` 字符串 strings_autotask.xml:410-414）：原型 templates 静态页无此卡（冲突处理只在安装流程语义里）。本轮不删不改，仅登记为生产增量，G2 需决定是否补进原型/契约。
- 生产空态动作是「从文件导入」（:79），原型 empty 通用层动作是「新建任务 / 去模板包」（HTML:2002-2003）；空态文案也不同（生产 `autotask_tpl_empty` strings_autotask.xml:420 vs 原型 `PAGES.templates.empty` HTML:1860）。已写入契约 `copyGaps`。

### 4.3 已核实存在、DRAFT 曾误判为 null 的生产对象

- `note`：TemplatesPage.kt:143（DRAFT order 8 曾写"生产未命中"）。
- `recent`：`addRecent()` :349-366，含 `kit.sectionTitle("最近导入","RECENT")` :351（DRAFT order 9 曾写"未命中最近导入区"）。
- `logrow`：:357-365 最近导入卡（DRAFT order 10 候选 null）。
- `import`：:137-140 `kit.clickableRow` + `host.importFromFile()`（DRAFT order 7 仅模糊写 TemplatesPage.kt）。

---

## 5. DRAFT → 正式契约修正项（以原型 + 生产代码为准）

1. **note 锚点**：由"候选 null、是否 exempt 待 G3"修正为 **dynamic 绑定** `TemplatesPage.kt#autotask_tpl_note`（:143），并补 :345 第二说明承载点。
2. **recent 锚点**：由"候选 null"修正为 **dynamic 绑定** `TemplatesPage.kt#sectionTitle`（:351，`addRecent()` :349）。
3. **logrow 锚点**：由"候选 null"修正为 **dynamic 绑定** `TemplatesPage.kt#lastImport`（:352/:357）；因生产是单张聚合卡、无重复行模板，**不归 series**，并在 note 说明原因。
4. **import 锚点**：由模糊候选 `TemplatesPage.kt` 精确为 `TemplatesPage.kt#clickableRow`（:137-140）。
5. **state 锚点**：核实 error(:60)/empty(:75) 注入点并补 PlatformPageKit 证据（:406/:423）；loading/denied 缺口保留并在契约 `states` 与本报告标注。
6. **状态模型口径**：DRAFT 写"6 态来自 DEV 面板"；正式契约把 canonical `screenState` 冻结为 5 件套（与 home/tasks 同口径），`long` 作为 `prototypeExtraStates` 诊断态单列；`dataFixture` 按 templates 实际声明 2 档并写清差异原因（不照抄 5 档任务 fixture）。
7. **schema 补齐**：DRAFT 只有 order 序号 + 自由文本；正式契约补齐稳定 `id`、`name`、`role/component`、`htmlSelector`、`androidIds`，并新增 `tolerances`（引用 thresholds）、`responsive`（w360/w390）、`states`、`copy`、`evidence`，顶层形状对齐 home/tasks。
8. **锚点 id 规范化**：`pagehead→head`、`banner→banner`、`packFilters→filters`、`packTemplates→grid`、`.pack→pack`、`packEmpty→packEmpty`、`importbox→import`、`.note→note`、`.section→recent`、`.logrow→logrow`、`state-layer→state`、`long-block→long`，与 bindings 同序同 id。

---

## 6. G4 / G5 未测原因（明确不宣称通过）

1. **无 Android 运行时 IR / 需设备**：G4 几何 diff 需要 Android 侧 `android-*.json`（`tools/ui-ir/extract-android-runtime.js`），依赖设备/模拟器与运行中的 app；本轮边界明确"不做 G4（运行时 IR 不在范围）"，故只有 HTML 侧 IR，无法做 html-vs-android 几何比对。
2. **g4_eval.py 尚未纳入 templates**：`tools/ui-ir/g4_eval.py` 当前硬编码 `home`/`tasks` 两份契约（约 :396-398），并有 18 锚点 / 50 状态格 / 450 锚点-状态格的数学锁（:512-527）；新增 templates 契约不会被它自动评测，也不应在本轮改工具。
3. **分母口径待 Organizer 裁决**：`thresholds.json` 的 `g4.denominator_rule` 文本仍写"每页 screenState(5) × dataFixture(5)=25"，而 templates 按实际能力声明 2 个 dataFixture（12×5×2=120 格）；templates 进入 G4 前需先裁决 fixture 口径（统一 5×5 还是允许按面声明），并同步 `thresholds.json` 文本与 `g4_eval.py`。本轮不擅自改阈值/工具。
4. **G5 不可产生**：像素门 SSIM 0.97 仍 `provisional_uncalibrated`（`can_produce_accepted=false`），且 G4 未过；按规则 `accepted=true` 只能由 G5 产生，当前全仓 false 是正确状态。
5. **治理账面滞后（按边界未改）**：`design/final/contract/RULER.md §4` 仍写"18 锚点 / 2 面 / 面级覆盖 2/63"，`docs/board/AUTOTASK-BASELINE.html` 与 `docs/00-canon/PROGRESS.md` 仍是 home/tasks 时点快照；按任务边界未碰 `docs/board/`、`docs/00-canon/`，需 Organizer/后续任务统一刷新 RULER 与看板（契约文件本身已从 2 份增至 3 份、锚点 18→30）。

### 附：check-ui-contract.js 说明（非本轮验收项）

`tools/audit/check-ui-contract.js` 当前面向 home/tasks：route 非 home/tasks 仅 WARN（:109-110），且 `source.androidSource` 存在时按 `ids.xml` + `item_task_row.xml` 校验裸 R.id（:122-163）。templates 无 templates R.id（androidIds 用 Kotlin 注入点引用），若直接跑该 checker 会在 id 校验处 FAIL——这是 checker 待扩展（支持 `path#token` 注入点引用 / 按 route 跳过 ids 校验），**不是契约 JSON 非法**。本轮验收未要求该 checker，故未改工具；最小改法建议：在 :148-155 的 id 校验前识别 `androidIds` 中含 `#` 的注入点引用并跳过 ids.xml 检查（仅校验文件/token 存在），由 Organizer 决定是否采纳。

---

## 7. 可复现命令（摘要，完整版见 COMMANDS.md）

```powershell
# G1 normal（其余 empty/loading/long 见 COMMANDS.md 循环）
node tools/ui-ir/extract-html.js --contract design/final/contract/templates.contract.json --url "file:///C:/Users/Administrator/Desktop/automation/repos/autotask/design/final/autotask-ui-final-v2.html?screen=templates&state=normal&theme=dark&w=390&dev=0" --width 390 --height 844 --state normal --fixture packData-3packs --theme dark --out EVIDENCE/2026-12-08/templates-g1g2/ir/html-templates-normal-390x844-dark.json

# G3
python tools/ui-ir/bind_anchors.py --check

# 治理门禁
python scripts/governance/check_core.py --json
```

---

## 8. 验收输出（本轮实际执行）

### 8.1 JSON 可解析 + 锚点一致

```text
contract anchors: 12
binding anchors: 12
order match: True
classes: {'direct': 0, 'component': 1, 'layout': 1, 'series': 1, 'dynamic': 7, 'exempt': 2, 'unknown': 0}
summary: {'anchors': 12, 'bound': 10, 'exempt': 2, 'unknown': 0, 'invalid': 0}
```

### 8.2 G3 绑定校验（`python tools/ui-ir/bind_anchors.py --check`）

```text
[templates] anchors=12 bound=10 exempt=2 unknown=0 invalid=0
...
TOTAL anchors=30 bound=28 exempt=2 unknown=0 invalid=0
CHECK PASSED
EXIT=0
```

`--json` 全量存于 `bind-check.json`：`ok=true`，`totals={anchors:30,bound:28,exempt:2,unknown:0,invalid:0}`，routes = home(10/10)、tasks(8/8)、templates(12/10/2)。

### 8.3 核心治理门禁（`python scripts/governance/check_core.py --json`）

```text
core ok= True summary= {'pass': 20, 'warn': 0, 'fail': 0}
EXIT=0
```

check_core 不校验契约 registry（`scripts/governance/check_core.py` 无 contract/registry/freshness 逻辑），新增 templates 契约未触发新鲜度问题；全量 JSON 存于 `check-core.json`。

### 8.4 证据文件

```text
EVIDENCE/2026-12-08/templates-g1g2/
├── REPORT.md
├── COMMANDS.md
├── manifest.json                         # 8 个 IR/PNG 的 sha256 + 元数据
├── bind-check.json                       # G3 --json 全量
├── check-core.json                       # check_core --json 全量
├── ir/
│   ├── html-templates-normal-390x844-dark.json
│   ├── html-templates-empty-390x844-dark.json
│   ├── html-templates-loading-390x844-dark.json
│   └── html-templates-long-390x844-dark.json
└── screenshots/
    ├── html-templates-normal-390x844-dark.png
    ├── html-templates-empty-390x844-dark.png
    ├── html-templates-loading-390x844-dark.png
    └── html-templates-long-390x844-dark.png
```

---

## 9. 未做 / 下一步建议（交 Organizer 决策）

1. **G4 前置**：在设备/模拟器上抓 templates Android 运行时 IR（`extract-android-runtime.js`），并由 Organizer 裁决 templates 的 dataFixture 口径与 `g4_eval.py`/`thresholds.json` 扩展。
2. **check-ui-contract.js 扩展**：支持 `path#token` 注入点 androidIds（最小改法见 §6 附），使 templates 契约也能跑静态契约 checker。
3. **生产缺口排期**：筛选零结果空态（packEmpty）、loading 骨架、denied 权限态、logrow 行结构、空态文案/动作对齐；以及生产多出的 conflictCard 是否回补原型。
4. **治理账面刷新**：RULER.md §4 与 docs/board 看板的锚点/面覆盖数字（18→30、2→3 份契约）按边界由后续任务统一更新。
5. 本轮未写 `STATE.json`/`HANDOFF.md`/`STATUS.md`（边界禁止），交接由 Organizer 统一处理。
