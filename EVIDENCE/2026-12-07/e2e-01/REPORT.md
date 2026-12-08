# E2E-01 单链路冲刺结果（2026-12-07）

## 0. 结论先说

今晚的单链路冲刺分：**90 / 100**。

- 已拿到：P0 不崩、编译安装、worker mode、4 个任务库、真实界面动作、`runs.jsonl`、Run 页、失败路径详情、证据/门禁。
- 没拿到满分：G3 服务稳定观测约 8 分钟，未完整撑到 10 分钟，给 5/10；G8 的“独立日志正文页”只有执行时间线和技术详情折叠，给 5/10。合计扣 10 分。
- **项目总评仍是 56.7/100，没有变成 90。** 单链路 90 不等于三维总评 90。
- `TASK-0005` 仍是 `in_progress`：目标任务 `示例：执行动作和自定义手势` 没有真正跑起来；实际跑的是 `示例：进入退出应用提示`。

## 1. 两个真实 P0 崩溃，已修

### P0-A：ServiceStarterDialog 生命周期崩溃

- 现象：服务启动成功后 `dismiss()`，Activity 已 `onSaveInstanceState`，抛 `IllegalStateException`，进程被杀，无障碍服务被系统解绑。
- 修复：`BaseBottomSheetDialog.dismissSafely()`；`ServiceStarterDialog` 改用 `dismissSafely()`。
- 证据：`p0-fix.diff`、`before-p0-crash.txt`。

### P0-B：停服务后 App 主题弱引用被 GC

- 现象：停服务返回任务列表时，`App.getAppTheme()` 抛 `IllegalArgumentException: Required value was null`，崩溃文件 `2026-12-06 17:34:35:123.txt`。
- 根因：`App.appThemeRef` 是 `WeakReference<Theme>`，列表重绑定时主题已被回收。
- 修复：改为强引用 `Theme?`，未初始化时抛出带说明的 `IllegalStateException`，不再静默 NPE。
- 验证：`assembleDebug` BUILD SUCCESSFUL；`adb install -r` Success；停服务后进程存活，**不再出现崩溃弹窗**。
- 证据：`before-theme-fix-crash.txt`、`10-p0-stop-fixed.png`、`p0-fix.diff`。

## 2. worker mode 与 livebar

- 通过 `ServiceStarterDialog` 启动，`FLAG_REQUEST_INSPECTOR_MODE=false`，服务以 worker mode 连接。
- 平台顶栏：`A11Y 已连接 / ENGINE 运行中 / QUEUE 0`。
- 证据：`11-worker-livebar.png`、`12-platform-livebar-646.png`。
- 重要测试纪律：**服务运行期间不要跑 `uiautomator dump`**。它会占用同一个 UiAutomation，触发服务 `disconnect() → disableSelf()`，看起来像“服务 10 秒后掉线”。本次已复现并排除，后续验收只用截图、`dumpsys`、`run-as`。

## 3. 真实运行记录

实际运行的任务是 `示例：进入退出应用提示`（任务 ID `5855d6c`），不是 TASK-0005 指定的 7 步任务。

- `files/runs/runs.jsonl`：**646 条**记录。
- 其中 `successful=true`：**43 条**；失败 603 条。
- 每条包含 `id/taskId/taskTitle/startedAt/endedAt/successful/running/durationMs/completedSteps/totalSteps`。
- 真实界面动作：任务弹出 toast，例如“离开 Android Native 工具箱，进入 com.ln28.android_native.test”，并有录屏 `run.mp4`。
- 证据：`runs-646.jsonl`、`success-run.json`、`15-real-action-toast.png`、`run.mp4`。

### 必须说明的数据口径

这 646 条不是“646 次独立用户运行”。它是常驻任务“离开应用”触发在测试期间反复触发造成的：

- 每次切换前台/桌面都可能生成一条；
- 其中大量 `completedSteps=0` 是触发瞬间被下一次切换打断；
- 43 条成功记录是真实完成的 3 步执行；
- 原始 646 条已归档为 `runs-646.jsonl`，没有删除、没有改成假 100%。

因此 **6% 成功率不能当作产品质量指标**，只能证明 RunStore 写入、失败捕获、Run 页读取三方链路已打通。

## 4. Run 页与详情

- `13-run-page-646.png`：Run 页显示 646 条、全部/失败/常驻/一次性筛选、保留策略。
- `14-run-detail-failed.png`：失败详情，`FAILED AT STEP 01`、3 步时间线、`TRACE ID`、技术详情折叠。
- G8 只给 5/10：详情页可见，但没有独立的“日志正文页”；日志只到时间线/技术详情折叠。

## 5. 冲刺门结果

| 门 | 分值 | 结果 | 依据 |
|---|---:|---|---|
| G1 P0 不崩 | 15 | PASS | 启动/停止均不再崩；`10-p0-stop-fixed.png` |
| G2 编译安装 | 5 | PASS | `assembleDebug` SUCCESS；`adb install -r` Success |
| G3 worker mode 稳定 | 10 | PARTIAL 5 | livebar 曾显示 `A11Y 已连接 / ENGINE 运行中`；连续观测约 8 分钟，未完整到 10 分钟 |
| G4 4 个任务库 | 5 | PASS | 平台显示 `4 个任务`；任务库有示例 |
| G5 真实界面动作 | 10 | PASS | toast + `run.mp4` |
| G6 `runs.jsonl` 完整记录 | 20 | PASS | 646 条，字段齐全 |
| G7 Run 页可见 | 10 | PASS | `13-run-page-646.png` |
| G8 详情/日志 | 10 | PARTIAL 5 | 详情/时间线可见；独立日志正文页缺失 |
| G9 失败路径（加分） | +10 | PASS | `14-run-detail-failed.png` |
| G10 证据/门禁/交接 | 5 | PASS | 本报告 + `CHECKS.txt` + HANDOFF/STATE |
| **合计** | **100** | **90** | G3、G8 各扣 5 分 |

## 6. 三维总评没有变

- 治理 87.0：`check_core` 20/20、`check_governance` 23/23；标准 GAP 74.1、UI 任务图仍低。
- 原型 49.8：1:1 0/14、生产状态证据 13/84；硬门槛上限 60。
- 全链路 40.3：九段均值 40.6；`real_e2e` 仍按 0 记，因为 TASK-0005 的目标任务未跑、独立日志页未补齐。
- 加权总评 **56.7/100**；等权约 59。

**结论：单链路本轮 90，项目总评 90 今晚仍然不可达。** 任何把总评写成 90 的说法，只能靠改分母或把模拟器/循环记录当验收。

## 7. 下一步（只按顺序）

1. 把 `示例：执行动作和自定义手势` 真正导入并跑一次；需要 7 步详情和一次成功 run。
2. 补独立日志正文页（或把技术详情展开为可复制的真实日志），G8 才能拿满 10。
3. 把 `runs.jsonl` 的常驻触发循环与真实单次运行分开统计；不要用 6% 成功率对外。
4. 目标任务 6–8 全部满足后，才允许把 `metrics.real_e2e` 改为 1。
5. 清理/恢复本次临时 suspend 的 `com.ln28.*` 测试包，再写 checkpoint commit。

## 8. 证据清单

- `p0-fix.diff`
- `before-p0-crash.txt`
- `before-theme-fix-crash.txt`
- `10-p0-stop-fixed.png`
- `11-worker-livebar.png`
- `12-platform-livebar-646.png`
- `13-run-page-646.png`
- `14-run-detail-failed.png`
- `15-real-action-toast.png`
- `run.mp4`
- `runs-646.jsonl`
- `success-run.json`
- `CHECKS.txt`
