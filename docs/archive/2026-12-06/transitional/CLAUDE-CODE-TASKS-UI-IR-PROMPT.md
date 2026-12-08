# Claude Code 提示词：AutoTask 下一页 `tasks` UI IR 收口

> 用途：把下面整段提示词直接粘贴给 Claude Code，在 AutoTask 仓库根目录执行。
> 当前基线：`main @ 8c11463`，工作区有未提交改动；不要 reset / stash / commit。

---

你是 AutoTask 的执行者。不要重新做方案，也不要先写一篇分析。仓库里已经有一条可跑的 UI IR 对齐链路，你现在的任务是把它复制到 `tasks` 页面，并诚实地跑出第一对可比证据。

## 0. 先读，不要先改

按顺序读：

1. `AGENTS.md`
2. `PROJECT.md`
3. `STATE.json`
4. `HANDOFF.md`
5. `TASKS/TASK-0003-ui-ir-home-closeout.md`
6. `design/final/contract/home.contract.json`
7. `tools/ui-ir/README.md`
8. `workflow/ui-ir-align.ps1`
9. `workflow/ui-1to1-closeout.yaml`
10. `docs/audit/2026-12-04-ui-alignment-workflow.md`

关键事实，不要重新推断：

- 仓库收口 `repo-consolidation` 14/14 done；UI 1:1 任务图 22 条 = 3 done / 10 doing / 9 todo。
- `G0 PASS`、`G1 DOING`、`G2 DOING`、`G2.5 PASS`、`G3–G5 TODO`。
- `TASK-0003` 只完成了 `home empty + 0-tasks @390x844 dark` 的 UI IR gate；`home` 的 normal/running/loading/error/denied、360/420、light、fontScale、RTL、横屏、TalkBack 仍未覆盖。
- 14 页 1:1 仍 **0/14** 达到 10/10；均值 51.3%；生产状态证据 13/84。
- `AT-1TO1-008`、`AT-1TO1-009` 仍是 `doing`；不要把 `TASK-0003` 的单状态 PASS 说成整页完成。
- 当前已有 `emulator-5554`，390×844、density 160；设备可能被 `com.ln28.*` 抢前台，必要时 `adb shell pm enable top.xjunz.tasker`。

## 1. 先跑基线，失败就停

在仓库根目录运行：

```powershell
python scripts/governance/check_core.py --json
node tools/progress.js --check
node tools/check_freshness.js
node tools/validate-dashboard.js
node tools/check_repo.js
node tools/check_repo_hygiene.js
python scripts/governance/check_evidence.py --json
```

任何一条非 0，先报告失败项并停止；不要带着失败基线改业务代码。

## 2. 建任务卡和 tasks contract

### 2.1 任务卡

新增 `TASKS/TASK-0004-tasks-ui-ir-closeout.md`，必须包含：

- 目标：把 `tasks` 页的第一对 HTML/Android UI IR 跑到 gate，先做一个 deterministic state/fixture，不一次性铺 14 页。
- 验收：`comparable=true`、`missingSections=0`、`geometryMismatch=0`、`touchFailures html=0/android=0`、`check-ui-contract 0 FAIL`。
- 不做：不改 `tasker-engine` 语义；不用 `minHeight` 硬凑；不把静态 XML 当运行时可见性；不 commit/push。
- 证据：contract、HTML IR、Android runtime IR、diff、gate log、截图、fixture 清理记录。
- 阶段：P0 冻结、P1 contract、P2 抓取、P3 gate、P4 修差异、P5 收口。

把 `TASK-0004` 登记到 `STATE.json` 的 `tasks` 数组；状态先写 `in_progress`。

### 2.2 contract

新增 `design/final/contract/tasks.contract.json`，以 `home.contract.json` 为模板，但不要照抄 home 的 section。先读：

- `design/final/autotask-ui-final-v2.html` 的 `#tasks` 页面与 `renderTasks()`；
- `app/src/main/java/top/xjunz/tasker/ui/platform/tasks/PlatformTaskListSection.kt`；
- `app/src/main/java/top/xjunz/tasker/ui/platform/PlatformPageFragment.kt` 中 tasks 的 `content` 组装；
- `workflow/ui-1to1-closeout-tasks.json` 的 `AT-1TO1-009`。

注意：tasks 页是代码组装，不一定有现成的 `fragment_tasks.xml`。如果 contract 需要的桥接点在运行时没有 `android:id`，先给 `PlatformTaskListSection` 的 header/search/filter/list/empty/error/loading 加稳定 `R.id.autotask_tasks_*`，再重抓 dump；只加 ID，不改业务语义和视觉。

要求：

- 每个 section 同时有 `htmlSelector` 和 `androidIds`，没有桥接键的 section 不进入 gate。
- `stateModel` 明确区分 `screenState` 与 `dataFixture`，至少定义 `normal / empty / loading / error / denied`。
- 第一对只选一个组合：`normal + tasks48`。HTML `taskData` 正好 48 条，Android debug fixture `tasks48` 也是 48 条 / 6 组；如果 Android 抓到的不是 48 条，先修 fixture 或权限弹窗，不要用 `0-tasks` 冒充。
- 记录 `compare.yOriginSection`，优先用 tasks 页第一个稳定 section；不要用状态栏当原点。
- 颜色、字号、圆角、间距只引用 token；不要在 contract 里写死 Android 布局值。

## 3. 抓一对真正可比的证据

### 3.1 HTML

用真实视口截图，不要用 `--window-size`：

```powershell
$repo = (Get-Location).Path
$url = "file:///" + ($repo -replace '\\','/') + "/design/final/autotask-ui-final-v2.html?screen=tasks&state=normal&theme=dark&dev=0"
node tools/audit/capture-html-viewport.js `
  --url $url `
  --width 390 --height 844 `
  --out EVIDENCE/2026-12-04/task-0004/html-tasks-normal-390x844-dark.png
```

如果 `dev=0` 仍出现左侧评审 rail，用 `--eval` 显式移除 `rail-open` / `.page-rail`，但不要改原型业务布局。

### 3.2 Android

1. `adb shell pm enable top.xjunz.tasker`
2. 需要 fixture 时写入 `files/ui_fixture.mode`；只使用现有 debug fixture，不新增生产路径。
3. 启动 `top.xjunz.tasker/.ui.platform.PlatformMainActivity`，等待页面稳定。
4. `adb shell uiautomator dump /sdcard/task0004.xml`，`adb pull` 到 `EVIDENCE/2026-12-04/task-0004/`。
5. `adb shell screencap -p` 并 `adb pull`。
6. 抓完删除 fixture，重启并确认 normal 恢复。

如果 `uiautomator dump` 返回 `null root node`，等待 2–3 秒重试；不要改用静态 XML 猜可见性。

### 3.3 gate

```powershell
.\workflow\ui-ir-align.ps1 `
  -Screen tasks -State normal -Fixture tasks48 `
  -Width 390 -Height 844 -Theme dark `
  -AndroidState normal -AndroidFixture tasks48 `
  -AndroidDump EVIDENCE/2026-12-04/task-0004/android-tasks-normal-tasks48.xml `
  -OutDir EVIDENCE/2026-12-04/task-0004/gate-tasks-normal-tasks48
```

如果实际 fixture 名不是 `tasks48`，以代码和 HTML 实际支持的值为准，并在任务卡和报告里写清楚，不要伪造参数。

## 4. 只修 tasks 页的差异

gate 失败时，按顺序处理：

1. 状态/可见性：empty 不该出现 running/quick 等别的页 section；normal 不该残留 empty/error。
2. 触控：所有可点目标 ≥48dp。
3. 几何：先统一页面 inset 和 section 结构，再谈高度；不要用 `minHeight` 把内容裁掉。
4. 字号：以 `design/final/tokens.json` 和 `ANDROID_1TO1_COMPOSITION.md` 为准；如果原型字号低于生产下限，像 home P4b 一样升级原型，而不是压 Android。
5. 文案：动态日期、计数、空值可以进 WARN；结构性文案不一致要修。

禁止：

- 改 `tasker-engine` 语义；
- 改 `.xtsk` schema；
- 把 `build/` 当交付证据；
- 把 `textMismatch` 静默删掉；
- gate 没通过就写 PASS；
- commit / push。

## 5. 收口条件

只有同时满足才允许把 `TASK-0004` 标 `done`：

- `comparable=true`
- `missingSections=0`
- `geometryMismatch=0`
- `touchFailures html=0 / android=0`
- `check-ui-contract` 0 FAIL
- Android 运行时证据来自 `uiautomator dump`，不是静态 XML
- fixture 已删除，normal 恢复截图存在

`textMismatch` / `fontMismatch` 可以是 WARN，但必须写进报告，并说明为什么不阻断。

## 6. 通过后更新文档

按这个顺序更新，不要手写 `STATUS.md`：

1. `TASKS/TASK-0004-tasks-ui-ir-closeout.md`：勾验收、写证据、写残留。
2. `EVIDENCE/2026-12-04/task-0004/REPORT.md`：gate 表、几何表、截图、复现命令、边界。
3. `workflow/ui-1to1-closeout-state.json`：只更新 `TASK-0004` 相关门禁/证据；`AT-1TO1-009` 仍保持 `doing`，除非它的完整验收也满足。
4. `workflow/metrics.json`：只改可证伪的指标；不要把 1:1 0/14 改成 1/14，除非整页 10/10 证据齐全。
5. `docs/00-canon/PROGRESS.md`、`docs/00-canon/TRUTH.md`、`STATE.json`、`HANDOFF.md`、`docs/governance/AI-HANDOFF.md`：同步当前事实。
6. 运行 `node tools/progress.js`，再运行 `python scripts/governance/render_status.py`。
7. 最后重跑第 1 节的全部门禁。

## 7. 如果失败

不要开下一页面。输出：

- 当前 gate 的完整结果；
- 失败 section 的 HTML/Android normalized bounds；
- 哪些是设计口径冲突，哪些是代码 bug；
- 证据路径；
- `TASK-0004` 保持 `in_progress`；
- 下一步只给 3 件，不写“预计几天”。

现在开始。先读文件、跑基线，然后直接执行；不要先问我“要不要继续”。
