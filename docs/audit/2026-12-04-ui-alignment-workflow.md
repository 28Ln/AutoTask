# AutoTask UI 对齐方案（可执行 workflow）

## 结论

不写“HTML → Android 编译器”。当前项目要落的是：

> **HTML 和 Android 各自生成同一份 `autotask.ui-ir/v1`，用 diff 找出缺口，再按契约修其中一边；只有 `comparable=true` 后才允许打 1:1 分。**

这比“让 AI 看着 HTML 改 XML”稳定，因为每一步都有 JSON、命令和退出码。

## 当前已落地

| 工件 | 作用 |
|---|---|
| `design/final/contract/home.contract.json` | 页面 section、`htmlSelector` / `androidIds` 桥接键、状态、token、证据要求 |
| `tools/ui-ir/extract-html.js` | HTML → UI IR；CDP 真实视口；抽文本/字号/触控/bounds |
| `tools/ui-ir/extract-android.js` | Android XML + 资源 → UI IR；`visible:null`，明确运行时未知 |
| `tools/ui-ir/extract-android-runtime.js` | UIAutomator dump → UI IR；真实可见性、bounds、clickable、content-desc |
| `tools/ui-ir/diff-ir.js` | IR 结构/几何 diff；状态/fixture 不一致时输出 `comparable=false` |
| `tools/ui-ir/README.md` | 命令、限制、扩展方法 |
| `workflow/ui-ir-align.ps1` | 一条命令跑完 contract + 两份 IR + diff + gate |

当前 `home` 已经有第一对 `comparable=true`：HTML `empty` vs Android 运行时 `empty + 0-tasks`，390×844。**2026-12-04 P4b 已把这对推进到 GATE PASS**：`missing=0 / geometry=0 / touch=0/0`、`check-ui-contract 19 PASS / 2 WARN / 0 FAIL`、exit 0；`textMismatch=2` 是非阻断 WARN。边界：只覆盖 empty 390 dark，normal/running/loading/error/denied、360/420、light、fontScale、RTL、横屏、TalkBack 仍未覆盖，14 页 1:1 仍 0/14。

## Workflow

### W0：桥接键（已完成）

- 每节在 contract 里同时有 `htmlSelector` 和 `androidIds`。
- 没有桥接键的页面，不进入对齐流程。
- 验收：`home.contract.json` 的 10 个 section 都能被两个 extractor 找到。

### W1：可比较对（已完成 home 第一对）

目标：至少产出 **一对** `comparable=true` 的 IR。

已执行：

```powershell
# debug fixture: files/ui_fixture.mode = empty
adb shell uiautomator dump /sdcard/home-empty.xml
adb pull /sdcard/home-empty.xml docs/audit/evidence/1to1/2026-12-04/android-home-empty-0tasks.xml

node tools/ui-ir/extract-android-runtime.js `
  --contract design/final/contract/home.contract.json `
  --dump docs/audit/evidence/1to1/2026-12-04/android-home-empty-0tasks.xml `
  --state empty --fixture 0-tasks --theme dark `
  --out docs/audit/evidence/1to1/2026-12-04/ir/android-home-runtime-empty-0tasks-390.json
```

结果：

```text
comparable=true
missingSections=1        # running：HTML 隐藏，Android 仍显示
geometryMismatch=4       # brand / hero / metrics / empty
touchFailures html=4 android=4
textMismatchSections=5
```

关键 delta：

| section | HTML bounds | Android bounds | delta |
|---|---|---|---|
| brand | 0,70 390×57 | 76,104 294×48 | x+76, y+34, w-96, h-9 |
| hero | 16,141 358×114 | 20,176 350×171 | x+4, y+35, w-8, h+57 |
| metrics | 16,267 358×67 | 20,363 350×86 | x+4, y+96, w-8, h+19 |
| empty | — | 20,461 350×128 | Android 多出 running 后整体下移 |

证据截图：

- HTML：`docs/audit/evidence/1to1/2026-12-04/html-home-empty-390x844-dark.png`
- Android：`docs/audit/evidence/1to1/2026-12-04/android-home-empty-runtime-390.png`
- 并排：`docs/audit/evidence/1to1/2026-12-04/home-empty-html-vs-android-runtime-390.png`

验收：

- `diff-ir.js` 输出 `comparable=true`。
- `missingSections` 只允许是“双方都隐藏”的 section；任何一边可见、另一边不可见都算缺口。
- 有一份 `ir/android-home-runtime-empty-0tasks-390.json`，不是静态 XML 猜的。
- 截图与 IR 的 route/state/theme/viewport/fontScale/fixture 全部一致。

### W2：运行时几何（已打通，待修）

目标：把“看起来差一点”变成“量出来差 4dp”。

已做：

- `extract-android-runtime.js` 从 `uiautomator dump` 抽 `bounds`、可见性、clickable。
- `diff-ir.js` 增加 `bounds` 段和 `geometryMismatchSections`，阈值 4dp。
- 第一对已量出 4 个 section 超差。

还要做：

- 修 `brand/hero/metrics/empty` 的边距、卡片高度、section 间距。
- 给 `notification/running/quick/inbox/recent/checks` 补运行时边界（当前 `geometryUnavailable=6`）。
- 把 `geometryMismatch` 接到 gate 的硬失败（当前已经是硬失败）。

验收：

- 每个 section 两边都有 bounds，或明确 `runtimeStateUnknown`。
- `geometryMismatchSections=[]`。
- 至少能指出“哪一项差多少 dp”。

### W3：状态、交互、响应式

- 状态：`screenState` 与 `dataFixture` 分开；每个组合一份 IR。
- 交互：IR 加 `actions`（动作名、目标 route、前置条件）；HTML `onclick` ↔ Android listener。
- 响应式：360/390/420 × dark/light × fontScale 1.0/1.3/2.0 各生成 IR；CSS 不能拿浏览器窗口冒充 frame。
- 可达性：48dp、contentDescription、TalkBack 顺序、对比度。

验收：

- `empty/loading/error/denied/long` 至少各有 HTML 与 Android 一份 IR。
- iPhone 式“所有页都能切”不算设计完成；每页要有状态矩阵。

### W4：视觉层与 Gate

- 同 route/state/theme/viewport/fontScale/fixture 抓图；裁掉系统状态栏后做像素 diff。
- 像素 diff 只作为第二层；第一层是 IR。
- CI gate：
  1. `check-ui-contract` 0 FAIL；
  2. `diff-ir` `comparable=true` 且 `missingSections=0`；
  3. `touchFailures=0`；
  4. 结构/字号差异要么修，要么在 contract 里登记为 accepted exception；
  5. 最后才允许输出 1:1 分数。

## 一条命令

```powershell
.\workflow\ui-ir-align.ps1 `
  -Screen home -State empty -Fixture 0-tasks `
  -Width 390 -Height 844 -Theme dark `
  -AndroidState empty -AndroidFixture 0-tasks `
  -AndroidDump docs/audit/evidence/1to1/2026-12-04/android-home-empty-0tasks.xml
```

它会：

1. 跑 `check-ui-contract`；
2. 生成 HTML IR；
3. 生成 Android IR（有 `-AndroidDump` 用运行时；没有则静态 XML + `runtimeStateUnknown`）；
4. 跑 `diff-ir`；
5. 输出 `docs/audit/evidence/1to1/2026-12-04/gate-home-empty-runtime/`；
6. 当前以 `comparable=true`、但 1 个可见性缺口 + 4 个几何缺口 + 8 个触控缺口退出，不伪造 PASS。

## 任务拆分（建议直接进 ui-1to1-closeout）

| ID | 任务 | Owner | 交付 |
|---|---|---|---|
| `UI-IR-01` | 桥接键与 contract | design+android | `home.contract.json` 已具备 |
| `UI-IR-02` | HTML extractor | qa | `tools/ui-ir/extract-html.js` 已具备 |
| `UI-IR-03` | Android extractor | qa | `tools/ui-ir/extract-android.js` 已具备 |
| `UI-IR-04` | diff + gate | qa | `tools/ui-ir/diff-ir.js` + `workflow/ui-ir-align.ps1` 已具备 |
| `UI-IR-05` | Android 运行时 dump | qa+android | `extract-android-runtime.js` 已具备；empty 0-tasks dump 已抓 |
| `UI-IR-06` | 第一对 comparable | qa+design | 已具备：`comparable=true`；仍有 1 可见性 + 4 几何 + 8 触控缺口 |
| `UI-IR-07` | 48dp 修复 | design+android | 两边触控目标 ≥48dp |
| `UI-IR-08` | 像素层 | qa | 同 fixture 截图 + 阈值 |
| `UI-IR-09` | 扩 tasks | task-flow | `tasks.contract.json` + IR |
| `UI-IR-10` | 14 页推广 | all | 每页 contract + IR + gate |

## Definition of Done（home）

一条都不满足，就不能写 1:1：

- `comparable=true`；
- `missingSections=0`（双方都隐藏不算缺）；
- `geometryMismatchSections=0`；
- `touchFailures=0`（HTML + Android）；
- 每个 section 有 bounds 或明确 runtime unknown；
- 文本/字号差异全部裁决；
- 390/360/420 + dark/light + fontScale 1.0/1.3/2.0 有证据；
- 截图与 IR 的元数据一致；
- `check-ui-contract` 0 FAIL。

## 红线

- 不把 HTML px 直接抄成 Android sp。
- 不把 `state=normal + 0 tasks` 当成 `empty`。
- 不拿 600×960 预览和 390×844 Android 截图直接比。
- 不用静态 XML 猜运行时可见性。
- 不在 `comparable=false` 时输出 1:1 分数。
- 不为了分数改 fixture 或隐藏失败。

## 下一步 3 条命令

```powershell
# 1. 复核第一对：必须仍输出 comparable=true，并暴露同样缺口
.\workflow\ui-ir-align.ps1 `
  -Screen home -State empty -Fixture 0-tasks `
  -Width 390 -Height 844 -Theme dark `
  -AndroidState empty -AndroidFixture 0-tasks `
  -AndroidDump docs/audit/evidence/1to1/2026-12-04/android-home-empty-0tasks.xml

# 2. 改 Android empty 策略：state.tasks.isEmpty() 时 runningCard GONE
#    文件：app/src/main/java/top/xjunz/tasker/ui/home/PlatformWorkbenchSection.kt:173

# 3. 改 48dp：empty_templates / empty_new_task / error_retry 从 40dp 改为 48dp
#    文件：app/src/main/res/layout/fragment_workbench.xml
```

当前第一对缺口（1 个可见性、4 个几何、8 个触控）已在 P4a/P4b 修完并 gate PASS。下一步不是继续磨 home empty，而是把 `tasks` 冻结成同构 contract/state/fixture，复制这条 gate；同时补 home 的 normal/running/loading/error/denied 与 360/420/light 证据，再谈 W3 状态矩阵和像素分。
