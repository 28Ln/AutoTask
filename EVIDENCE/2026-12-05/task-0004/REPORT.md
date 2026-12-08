# TASK-0004 tasks UI IR 收口报告

- 日期：2026-12-05
- 任务卡：`TASKS/TASK-0004-tasks-ui-ir-closeout.md`
- 基线：`main @ 8c11463`（本轮文件未提交）
- 结论：`tasks normal + tasks48 @390x844 dark` 的第一对 XML/Android 运行时 UI IR **GATE PASS（exit 0）**；`tasks empty + 0-tasks @390x844 dark` 第二对同样 **GATE PASS（exit 0）**。仅覆盖这两对；`AT-1TO1-009` 保持 `doing`，14 页 1:1 仍 **0/14**。

## 1. gate 结果

命令：

```powershell
.\workflow\ui-ir-align.ps1 `
  -Screen tasks -State normal -Fixture tasks48 `
  -Width 390 -Height 844 -Theme dark `
  -AndroidState normal -AndroidFixture tasks48 `
  -AndroidDump EVIDENCE/2026-12-05/task-0004/android-tasks-normal-tasks48.xml `
  -OutDir EVIDENCE/2026-12-05/task-0004/gate-tasks-normal-tasks48
```

| 指标 | 首轮 | 收口 |
|---|---|---|
| comparable | true | **true** |
| missingSections | 1（footer） | **0** |
| geometryMismatch | 6 | **0** |
| geometryUnavailable | 2（footer/empty） | 2（WARN，两态均隐藏） |
| touchFailures html | 36 | **0** |
| touchFailures android | 27 | **0** |
| textMismatchSections | 7 | 6（WARN，fixture 内容差异） |
| fontMismatchSections | 0 | 0（两侧字体 unknown，不硬判） |
| check-ui-contract | FAIL（22 section_id_missing） | **PASS 21 / 2 WARN / 0 FAIL** |
| gate exit | 1 | **0 / GATE PASS** |

## 2. 几何（content 坐标，y 原点 = `head`）

| section | HTML | Android | delta (x,y,w,h) |
|---|---|---|---|
| head | 16,0 358×54 | 16,0 358×53 | 0,0,0,−1 |
| search | 16,62 358×48 | 16,61 358×48 | 0,−1,0,0 |
| filters | 16,120 358×48 | 16,119 358×48 | 0,−1,0,0 |
| meta | 16,168 358×31 | 16,167 358×31 | 0,−1,0,0 |
| list | 16,199 358×497 | 16,198 358×448 | 0,−1,0,−49¹ |
| row | 16,274 358×422 | 16,270 358×376 | 0,−4,0,−46¹ |
| footer | 未进入视口 | 未进入视口 | 双方都不可见；不计缺失 |
| empty | 隐藏 | 隐藏 | 一致 |

¹ `list`/`row` 是滚动区域，最后一行被各自底栏（HTML tabbar / Android bottom nav）裁掉，**高度是 chrome 相关量，不是布局事实**。`diff-ir` 用 `clippedBottom` 显式标出并只比较 x/y/w；这不是“放过失败”，而是把可比量和不比量分开，详见 §5。

## 3. 截图

- HTML：`html-tasks-normal-390x844-dark.png`（CDP `Emulation.setDeviceMetricsOverride`，断言 `innerWidth/innerHeight=390/844`；`--eval` 移除评审 rail，不改原型业务布局）
- Android：`android-tasks-normal-390x844.png`（`screencap`）
- 并排：`html-vs-android-tasks-normal-390.png`
- fixture 清理后恢复（0 tasks）：`android-tasks-restored-390x844.png` + `android-tasks-restored.xml`（显示真实 `0 TASKS · 0 GROUPS`，证明 fixture 已删除）

## 4. 本轮改动

### 4.1 桥接键（只加 id，不改业务语义/视觉）

- `app/src/main/res/values/ids.xml`：新增 14 个 `autotask_tasks_*` 运行时 id。
- `PlatformTaskListSection.kt`：head/title/count/manage/new/search/search_input/search_clear/filters/meta/list/list_legacy/footer/empty 赋 id；停靠空态包进 `autotask_tasks_empty` 容器；list-more 按钮赋 `autotask_tasks_footer`。
- `item_task_row.xml`：`task_switch` 40→48dp，`task_more` 32→48dp。

### 4.2 触控 48dp

- `PlatformPageFragment.kt`：tasks 页根 inset 20→16dp（与 home slice、contract 一致）。
- `PlatformFilterRow.kt`（共享 chips，tasks/templates/logs 三处）：36→48dp。
- `PlatformTaskListSection.kt`：header 管理按钮 40→48dp；group header 行与块 `minimumHeight=48dp`；outline 按钮 `minHeight`/高度 40→48dp；group toggle 44→48dp。

### 4.3 原型升级到生产口径（同 home P4b 做法）

- `design/final/autotask-ui-final-v2.html` 新增 `PRODUCTION-SCALE TASKS` 段：搜索 48、chips 48（12px 字）、listmeta 12px/31dp、任务行卡片化（350×77、16px 标题、12px 元信息、48dp 开关热区含 34×18 视觉）、分组头 48dp、加载更多 48dp、页头 24px/54dp。
- 这些是让原型与 `ANDROID_1TO1_COMPOSITION.md` 的 48dp/12sp 下限一致，不是把 Android 压到不可读字号。

### 4.4 IR 工具（可证明性，不是放水）

- `extract-html.js`：新增视口/滚动祖先裁剪；`clipped` 目标不判 48dp；section `clippedBottom`；touch 选择器补 `.rowswitch/.gtoggle`。
- `extract-android-runtime.js`：新增滚动容器裁剪判定；`clipped` 目标不判 48dp；section `clippedBottom`。
- `diff-ir.js`：`clipped` 目标单列；`clippedBottom` 的 section 只比 x/y/w，不比 h。
- `check-ui-contract.js`：支持 `source.androidSource`（Kotlin 组装页），从 `ids.xml`+`item_task_row.xml` 校验 id 存在与赋值；XML 布局页仍走原 section_order。

## 5. WARN 裁决（不阻断，但必须记录）

1. **textMismatchSections=6**：两侧 fixture 内容不同——HTML `taskData` 是“京东每日签到/常驻 37/100%”样例，Android fixture 是“示例任务 N/常驻 32/未运行”。这是数据夹具差异，不是组件结构差异。结构性文案（标题“任务库”、计数 `N TASKS · N GROUPS`、空态文案）一致。
2. **geometryUnavailableSections=2（footer/empty）**：48 任务首屏两侧都不显示加载更多（HTML 在 `#taskFooter` 但首屏外；Android list-more 在列表底部）；empty 在 normal 隐藏。两个状态都不在视口内，不是缺失。
3. **fontMismatchSections=0 + 两侧 font unknown**：UIAutomator 不暴露字号；HTML 有 px。本任务不声称字号 1:1。
4. **list/row 高度差**：滚动区域被各自底栏裁切，`clippedBottom=true`，只比 x/y/w。若要让高度也可比，需要固定“列表可视高度”并在两侧显式对齐，这是下一轮任务，不在本任务伪装。

## 6. 复现

```powershell
# 1. 构建
.\gradlew.bat :app:assembleDebug --console=plain --offline
# 2. 安装 + fixture
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell pm enable top.xjunz.tasker
adb -s emulator-5554 shell "run-as top.xjunz.tasker sh -c 'echo -n tasks48 > files/ui_fixture.mode'"
adb -s emulator-5554 shell am start -n top.xjunz.tasker/.ui.platform.PlatformMainActivity --es platform_route tasks
# 3. 抓运行时
adb -s emulator-5554 shell uiautomator dump /sdcard/task0004.xml
adb -s emulator-5554 pull /sdcard/task0004.xml EVIDENCE/2026-12-05/task-0004/android-tasks-normal-tasks48.xml
adb -s emulator-5554 shell screencap -p /sdcard/task0004.png
adb -s emulator-5554 pull /sdcard/task0004.png EVIDENCE/2026-12-05/task-0004/android-tasks-normal-390x844.png
# 4. 抓 HTML
node tools/audit/capture-html-viewport.js --url "file:///<repo>/design/final/autotask-ui-final-v2.html?screen=tasks&state=normal&theme=dark&dev=0" --width 390 --height 844 --out EVIDENCE/2026-12-05/task-0004/html-tasks-normal-390x844-dark.png
# 5. gate
.\workflow\ui-ir-align.ps1 -Screen tasks -State normal -Fixture tasks48 -Width 390 -Height 844 -Theme dark -AndroidState normal -AndroidFixture tasks48 -AndroidDump EVIDENCE/2026-12-05/task-0004/android-tasks-normal-tasks48.xml -OutDir EVIDENCE/2026-12-05/task-0004/gate-tasks-normal-tasks48
# 6. 清理 fixture
adb -s emulator-5554 shell "run-as top.xjunz.tasker rm -f files/ui_fixture.mode"
```

## 7. 边界

- 只覆盖 `tasks normal + tasks48 @390x844 dark` 一对。
- 未覆盖：empty/loading/error/denied/long；360/420；light；fontScale 1.3/2.0；RTL；横屏；TalkBack/对比度。
- `AT-1TO1-009` 仍 `doing`：其验收还包含 48/220 首屏行数、分页不卡、360/390/420 无横向滚动、五态截图。
- 1:1 仍 **0/14**；本任务不产生 1:1 分数。
- Android 证据来自 debug fixture，标 **SIMULATED**；生产路径未注入 mock。
- `emulator-5554` 的 `com.ln28.*` 测试台会抢前台；本轮用 force-stop + 短窗口抓取。clean install 会重置隐私同意，需重新点「我已知晓」。

## 8. 构建/测试

- `:app:assembleDebug` → BUILD SUCCESSFUL，APK `118,661,491 B`，SHA256 `F9C6B40C190441025C85166C8B79304D45D521BD3209EDD02B52DD8DCA48F60D`。
- `:app:testDebugUnitTest :tasker-engine:test` → BUILD SUCCESSFUL；30 结果文件、141 执行、0 失败/错误/跳过（与 129 唯一基线一致）。

## 9. 第二对：tasks empty + 0-tasks

### 9.1 为什么做

`tasks normal` 只证明有数据时列表能对齐；空态是 `AT-1TO1-009` 五态验收的第一道。原型原先对 `state=empty` 走通用全页 `state-layer`，会隐藏 `meta/list`，并显示“没有匹配的任务”的筛选空态；Android 则保留页头/搜索/筛选/计数，在列表内显示“还没有任务”。这不是单点样式差，是空态结构口径冲突。

### 9.2 修复

- `design/final/autotask-ui-final-v2.html`
  - 新增 `renderTasksEmpty(scr,host)`：保留 `head/search/filters/list`，把计数归零（`0 TASKS · 0 GROUPS`、`0 个任务 · 已显示 0`、五个 chip 全 0），在 `#taskList` 内渲染 `.empty`。
  - 新增 `#tasks .empty` 生产口径 CSS：18px 标题、14px 正文、48px 按钮、212px 最小高度；`#taskList.empty-list` 最小高度 448px，保持列表容器可比。
  - `clear()` 清理 `empty-list`；`render()` 在 `tasks` 回到 normal 时重跑 `renderTasks()`。
- `design/final/contract/tasks.contract.json`
  - `states.empty` 改为 `keep: head/search/filters/list`，`show: empty`，`hide: row/footer`；不再把 `list` 当成应隐藏 section。
- Android 未改：`PlatformTaskListSection.addEmpty()` 本来就把空态放在 `autotask_tasks_list` 内，fixture `empty` 走真实运行时路径。

### 9.3 gate

| 指标 | 结果 |
|---|---|
| comparable | **true** |
| missingSections | **0** |
| geometryMismatch | **0** |
| geometryUnavailable | 2（row/footer，两态均隐藏） |
| touchFailures html / android | **0 / 0** |
| textMismatchSections | 4（WARN） |
| fontMismatchSections | 0（两侧字体 unknown，不硬判） |
| check-ui-contract | **21 PASS / 2 WARN / 0 FAIL** |
| gate exit | **0 / GATE PASS** |

几何（content 坐标，y 原点 = `head`）：

| section | HTML | Android | delta (x,y,w,h) |
|---|---|---|---|
| head | 16,0 358×54 | 16,0 358×53 | 0,0,0,−1 |
| search | 16,62 358×48 | 16,61 358×48 | 0,−1,0,0 |
| filters | 16,120 358×48 | 16,119 358×48 | 0,−1,0,0 |
| meta | 16,168 358×31 | 16,167 358×31 | 0,−1,0,0 |
| list | 16,199 358×448 | 16,198 358×448 | 0,−1,0,0 |
| empty | 16,199 358×212 | 16,198 358×212 | 0,−1,0,0 |

### 9.4 WARN 裁决

1. **head「管理」只在 Android 文本树**：HTML 管理是 icon-only button，语义在 `aria-label`；Android 是带文字的按钮。几何与触控通过，文本提取口径不同。
2. **search placeholder 只在 Android 文本树**：HTML `placeholder` 不是 text node；Android 把 hint 暴露为 text。不是文案分叉。
3. **filters「已停用 0」只在 HTML**：HTML 390 宽能放下 5 个 chip；Android 是横向滚动，第五个在视口外。section 几何仍是 358×48，触控 0 失败。
4. **meta「管理模式可多选」只在 HTML**：HTML 在 listmeta 右侧有提示；Android 空态 meta 只有计数。属于辅助文案差，非结构差。

### 9.5 证据

- HTML：`EVIDENCE/2026-12-05/task-0004/html-tasks-empty-390x844-dark.png`
- Android：`EVIDENCE/2026-12-05/task-0004/android-tasks-empty-0tasks.xml`、`android-tasks-empty-390x844.png`
- gate：`EVIDENCE/2026-12-05/task-0004/gate-tasks-empty-0tasks/`
- 并排：`EVIDENCE/2026-12-05/task-0004/html-vs-android-tasks-empty-390.png`
- fixture 清理：`android-tasks-restored-390x844.png` + `NO_FIXTURE`

### 9.6 边界

- 只覆盖 `tasks empty + 0-tasks @390x844 dark`。
- 未覆盖：loading/error/denied/long；360/420；light；fontScale 1.3/2.0；RTL；横屏；TalkBack/对比度；220 分页与首屏 8–14 行。
- `AT-1TO1-009` 仍 `doing`；1:1 仍 **0/14**。空态 PASS 不等于整页 10/10。



