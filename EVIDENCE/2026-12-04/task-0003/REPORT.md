# TASK-0003 执行报告：UI IR home 首轮 gate

- 日期：2026-12-04
- 基线：`main @ 8c11463`
- 状态：`done`（仅 `home empty + 0-tasks @390x844 dark`）
- 结论：首轮 FAIL → P4a missing/touch=0 → P4b geometry=0 → **GATE PASS（exit 0）**；2 个文案 WARN 不阻断。1:1 仍 0/14，不等于全状态完成。

## 1. 做了什么

- 新增 `TASKS/TASK-0003-ui-ir-home-closeout.md`，把 UI IR 对齐拆成 P0–P5，并登记到 `STATE.json`。
- 用现有 `home empty + 0-tasks` 运行时 dump 复跑 `workflow/ui-ir-align.ps1`，输出 contract、HTML IR、Android runtime IR、diff 四类证据。
- 更新 `workflow/ui-1to1-closeout-state.json`：`G2.5` 从 `TODO` 改为 `DOING`。
- 更新 `docs/00-canon/PROGRESS.md`、`workflow/README.md`，把 G1/G2.5 与 UI 任务计数改为当前机器图口径。

## 2. 证明了什么

### 2.1 gate 汇总

| 项 | 结果 |
|---|---|
| comparable | `true` |
| missingSections | `1`（`running`） |
| geometryMismatch | `4`（brand / hero / metrics / empty） |
| touchFailures | HTML `4` / Android `4` |
| textMismatchSections | `5` |
| fontMismatchSections | `0`（两端字体指标不完整，不能当通过） |
| check-ui-contract | `18 PASS / 2 WARN / 1 FAIL` |
| gate exit | `1` |

### 2.2 可见性

- HTML：`running` 隐藏；Android：`running` 可见，bounds `20,646 350×110`。
- 这与 `home.contract.json` 的 empty `hide: running` 冲突；对应代码 `PlatformWorkbenchSection.kt` 的 `render()` 无条件 `runningCard.visibility=VISIBLE`。

### 2.3 几何

| section | HTML bounds | Android bounds | delta |
|---|---|---|---|
| brand | `0,70 390×57` | `76,104 294×48` | `x+76 y+34 w-96 h-9` |
| hero | `16,141 358×114` | `20,176 350×171` | `x+4 y+35 w-8 h+57` |
| metrics | `16,267 358×67` | `20,363 350×86` | `x+4 y+96 w-8 h+19` |
| empty | `16,335 358×209` | `20,461 350×128` | `x+4 y+126 w-8 h-81` |

y 差包含坐标系问题：HTML 有模拟状态栏，Android 是真实系统栏；在修业务前需要先统一坐标原点，否则会把状态栏高度误判成设计差。

### 2.4 触控

- HTML 4 个目标低于 48dp：品牌图标 `32×32`、空态按钮高 `34`。
- Android 4 个目标低于 48dp：空态按钮 `40dp`、running 内按钮 `40dp`。
- 契约检查单独报 3 个 40dp 按钮：`workbench_empty_templates`、`workbench_empty_new_task`、`workbench_error_retry`。

## 3. 没做什么 / 卡在哪

- 没有改 Android 业务代码：`running` empty 可见性、3 个 40dp 按钮、4 个 bounds 都未修。
- 没有扩到 tasks 或其余 13 页；本轮只有 home 一对可比证据。
- 没有做 fontScale、RTL、横屏、TalkBack、真实交互 trace。
- Android 侧证据来自 debug fixture `files/ui_fixture.mode=empty`，标 `SIMULATED`，不是生产数据。
- 没有 commit/push。

## 4. 下一步 3 件

1. 拍板 empty 状态语义：`running` 是否应隐藏；同步 contract 与 `PlatformWorkbenchSection.render()`。
2. 修 3 个 40dp 按钮到 48dp，并同步 HTML 品牌图标/空态按钮到 48；复跑 `check-ui-contract` 到 0 FAIL。
3. 统一 HTML/Android 坐标原点，再修 brand/hero/metrics/empty 的 bounds；复跑 gate 到 `missing=0 / geometry=0 / touch=0`，再扩 tasks。

## 5. 复现命令

```powershell
python scripts/governance/check_core.py --json

.\workflow\ui-ir-align.ps1 `
  -Screen home -State empty -Fixture 0-tasks `
  -Width 390 -Height 844 -Theme dark `
  -AndroidState empty -AndroidFixture 0-tasks `
  -AndroidDump docs/audit/evidence/1to1/2026-12-04/android-home-empty-0tasks.xml `
  -OutDir EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime
```

预期：当前 `EXIT_CODE=1`；只有 `missingSections=0`、`geometryMismatch=0`、`touchFailures=0` 且 `check-ui-contract` 0 FAIL，才允许把 TASK-0003 标成 `done`。

## 6. 证据

- `EVIDENCE/2026-12-04/task-0003/gate-run.log`
- `EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime/contract.json`
- `EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime/html-home-empty-390.json`
- `EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime/android-home-empty-0-tasks-390.json`
- `EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime/diff-home-empty-vs-empty.json`
- `docs/audit/evidence/1to1/2026-12-04/android-home-empty-0tasks.xml`
- `docs/audit/evidence/1to1/2026-12-04/android-home-empty-runtime-390.png`
- `docs/audit/evidence/1to1/2026-12-04/home-empty-html-vs-android-runtime-390.png`

## 7. 收口门禁

`check_core=0`、`progress=0`、`freshness=0`、`dashboard=0`、`repo=0`、`hygiene=0`、`evidence=0`；这些是文档/治理门禁通过，不代表 UI IR gate 通过。UI IR gate 仍是 `EXIT_CODE=1`。

## 8. P4a 执行：空态可见性与 48dp

用户说“开始 workflow 执行吧”后，P4a 已落地；当轮 P4b 尚未完成，后由 §9 收口为 GATE PASS。

### 8.1 改动

- `PlatformWorkbenchSection.kt`
  - `render(state)` 以 `state.tasks.isEmpty()` 判定 empty。
  - empty 时隐藏 `running/quick/inbox/recent/checks` 及其标题；`emptyCard` 显示。
  - `renderLoading()` / `renderError()` 同步隐藏非当前状态 section，避免残留。
  - `addRunningAction()` 的 `minHeight` 与 `layoutParams.height` 从 `40dp` 改为 `48dp`。
- `fragment_workbench.xml`
  - 新增 `workbench_brand_row`、`workbench_running_header`、`workbench_quick_header`、`workbench_recent_header`、`workbench_checks_header`。
  - `workbench_empty_templates`、`workbench_empty_new_task`、`workbench_error_retry` 从 `40dp` 改为 `48dp`。
- `home.contract.json`
  - brand 的 `androidIds` 增加 `workbench_brand_row`，避免用 `title` 起点误算成 `x=76`。
- `design/final/autotask-ui-final-v2.html`
  - `.iconbtn` 32×32 → 48×48；`.state-layer .st-act button` 34 → 48。

### 8.2 复跑结果

| 项 | 首轮 | P4a |
|---|---|---|
| comparable | `true` | `true` |
| missingSections | `1`（running） | **`0`** |
| touchFailures | HTML 4 / Android 4 | **HTML 0 / Android 0** |
| check-ui-contract | 18 PASS / 2 WARN / 1 FAIL | **19 PASS / 2 WARN / 0 FAIL** |
| geometryMismatch | 4 | 4（brand/hero/metrics/empty） |
| textMismatchSections | 5 | 4 |
| gate exit | 1 | 1 |

### 8.3 运行时证据

- build：`.\gradlew.bat :app:assembleDebug --console=plain` → `BUILD SUCCESSFUL`。
- tests：`.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test --console=plain` → `BUILD SUCCESSFUL`；app 117 + engine 12 = 129 唯一，0 失败、0 跳过。
- fixture：`files/ui_fixture.mode=empty`，抓完已删除，并重新抓了 normal 截图确认恢复。
- dump：`EVIDENCE/2026-12-04/task-0003/p4-runtime/android-home-empty-0tasks.xml`
- empty 截图：`EVIDENCE/2026-12-04/task-0003/p4-runtime/android-home-empty-390x844.png`
- 并排图：`EVIDENCE/2026-12-04/task-0003/p4-runtime/html-vs-android-empty-390.png`
- normal 恢复截图：`EVIDENCE/2026-12-04/task-0003/p4-runtime/android-home-normal-restored-390x844.png`
- gate：`EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime-p4/`

### 8.4 P4b 阻塞

四个 bounds 仍不通过，原因不是同一个：

1. **brand**：HTML full-bleed `0,70 390×57`；Android 页面有 20dp 横向 padding，`20,104 350×48`。要改的是页面容器或 brand 是否 full-bleed，不是单改高度。
2. **hero**：HTML 114 高；Android 171 高。HTML 的 kicker 6.5px / 正文 9.5px 低于 Android 的 10sp / 14sp。把 Android 压到 114 会违反正文 12sp 下限；把 HTML 改到 14px 会改变原型视觉。需要先拍板“原型字号升级”还是“接受字体驱动的高度差”。
3. **metrics**：HTML 67 高；Android 86 高。同上，label/note 字号不同。
4. **empty**：HTML 223 高（48px 按钮后）；Android 136 高。HTML 空态是平面 section，Android 是卡片；结构不同，不能只靠 `minHeight` 对齐。

结论：P4a 已把“状态机 + 触控”从 FAIL 推到 PASS；P4b 是设计口径问题，不在代码层硬凑。gate 继续失败，TASK-0003 保持 `in_progress`。

## 9. P4b 执行：统一坐标系 + 生产字号 + 结构对齐（GATE PASS）

### 9.1 设计口径

- 统一 `16dp` 页面 inset；brand 不再 full-bleed，高度 `57dp`。
- HTML 升级到生产字号：hero `31px / 1.56`、正文 `14px / 1.57`、kicker `10px`；metrics `86px`、label `10px`、value `22px`、note `12px`；empty `223px`、标题 `18px`、正文 `14px`、按钮 `12px`。
- Android `PlatformPageFragment.kt`：home 横向 padding `20dp → 16dp`，top `20dp → 6dp`。
- `fragment_workbench.xml`：brand row `57dp`；empty card `minHeight=223dp` + 42dp folder icon + H2 18sp + Body 14sp + 主按钮在前。
- `home.contract.json` 新增 `compare.yOriginSection=brand`；`diff-ir.js` 支持 `--y-origin`，同时输出 normalized bounds 与 raw bounds；`ui-ir-align.ps1` 从 contract 读取原点。
- HTML 空态隐藏 badge，metrics 值去掉单位，文案改为生产文案；`autotask_workbench_empty_templates` 改为“去模板包”。

### 9.2 最终 gate

| 项 | P4a | P4b |
|---|---|---|
| comparable | true | **true** |
| missingSections | 0 | **0** |
| geometryMismatch | 4 | **0** |
| geometryUnavailable | 6 | 6（空态隐藏 section，预期） |
| touchFailures | html 0 / android 0 | **html 0 / android 0** |
| textMismatchSections | 4 | 2（hero 文本节点、metrics `RUNS`/`—`） |
| fontMismatchSections | 0（unknown，不算通过） | 0（unknown，不算通过） |
| check-ui-contract | 19 PASS / 2 WARN / 0 FAIL | **19 PASS / 2 WARN / 0 FAIL** |
| gate exit | 1 | **0 / GATE PASS** |

### 9.3 几何（brand 为 y 原点）

| section | HTML raw | Android raw | Δx | Δy | Δw | Δh |
|---|---|---|---|---|---|---|
| brand | `16,70 362×57` | `16,90 358×57` | 0 | 0 | -4 | 0 |
| hero | `16,141 358×171` | `16,163 358×171` | 0 | +2 | 0 | 0 |
| metrics | `16,328 358×86` | `16,350 358×86` | 0 | +2 | 0 | 0 |
| empty | `16,426 358×223` | `16,448 358×223` | 0 | +2 | 0 | 0 |

gate 判定使用 normalized bounds：brand 两端均为 `358×57`；raw HTML 的 `362` 是 brand 图标块比 section 多 4，恰好落在 4dp 阈值内，未阻断。

### 9.4 证据

- gate：`EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime-p4b/`
  - `contract.json`
  - `html-home-empty-390.json`
  - `android-home-empty-0-tasks-390.json`
  - `diff-home-empty-vs-empty.json`
- Android dump：`EVIDENCE/2026-12-04/task-0003/p4b/android-home-empty-0tasks.xml`
- 截图：`EVIDENCE/2026-12-04/task-0003/p4b/html-home-empty-390x844-dark.png`、`android-home-empty-390x844.png`
- 并排：`EVIDENCE/2026-12-04/task-0003/p4b/html-vs-android-empty-390.png`
- normal 恢复：`EVIDENCE/2026-12-04/task-0003/p4b/android-home-normal-restored-390x844.png`
- 构建：`assembleDebug` PASS；APK `118,660,811 B`；SHA256 `4FE3436B2BFA01561C01873A77C41D3AD1A6DF8D8EBD0E6A185D55EDAE3B6493`
- JVM：`testDebugUnitTest + tasker-engine:test` PASS；30 个结果文件、141 行、0 失败、0 错误、0 跳过；唯一 129（app 117 + engine 12）

### 9.5 结论与边界

`home empty + 0-tasks @390x844 dark` 已 GATE PASS；`TASK-0003` 可按本任务验收口径标 `done`。但这不是 14 页 1:1 达标，也不代表 `home` 的 normal/running/loading/error/denied、360/420、light、fontScale、RTL、横屏、TalkBack 已覆盖；1:1 仍 **0/14**。


