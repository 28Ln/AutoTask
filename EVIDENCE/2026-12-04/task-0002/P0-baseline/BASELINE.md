# P0 基线（M-V2.1 可审计交付）

- 时间：2026-12-04 00:2x（Asia/Shanghai）
- 仓库：`C:\Users\Administrator\Desktop\automation\repos\autotask`
- HEAD：`f0189e7 docs(plan): add M-V2.1 delivery hardening audit and night prompt`
- 上一提交：`f09348e docs(governance): record CI verification in closure report`

## 门禁

| 检查 | 结果 | 原始输出 |
|---|---|---|
| `check_core.py --json` | 20 PASS / 0 WARN / 0 FAIL | `check_core.json` |
| `check_repo.js` | ALL CHECKS PASS | `check_repo.txt` |
| `check_repo_hygiene.js` | RESULT: PASS | `check_repo_hygiene.txt` |
| `check_root_whitelist.js` | PASS | `check_root_whitelist.txt` |
| `check_presets.js` | PASS | `check_presets.txt` |
| `progress.js --check` | PASS（重新生成后） | `progress-check-after.txt` |
| `validate-dashboard.js` | PASS | `validate-dashboard.txt` |
| `check_freshness.js` | PASS（but metrics.head 落后） | `check_freshness.txt` |
| `check_icon_map.js` | PASS | `check_icon_map.txt` |

**注意**：`progress.js --check` 在 P0 初次运行时失败（`workflow/progress-state.json is stale`），已用 `node tools/progress.js` 重新生成后通过。这说明“当前进度”文件也会滞后，后续 P6 必须重新生成再检查。

## JVM

- `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test --console=plain` → **BUILD SUCCESSFUL**
- 30 个 XML suite、136 次执行、0 失败、0 跳过；唯一用例口径 **122**（app 108 + engine 14）。
- 原始输出：`jvm-tests.txt`；XML 在 `app/build/test-results/`、`tasker-engine/build/test-results/`。

## 静态检查

- 现有报告：`0 errors / 626 warnings`；474 UnusedResources、45 SetTextI18n、26 HardcodedText。
- 报告来自 f09348e（代码未变）；P6 会重新跑 `lintDebug`。

## 设备

- `emulator-5554` 在线：x86_64 / Android 16；`wm size` 390x844，`wm density` 160；**无 arm64 真机**。
- 当前 APK 可安装/启动；新壳 `ui_platform_v2=true` 是手动写入，不是默认。
- 原始输出：`adb-devices.txt`、`device-info.txt`。

## 证据与指标

- UI 任务图 31 条 evidence：10 条有效、21 条不存在/未入库。
- 7 个 `done` 里 5 个证据不合格：003 是描述；004~007 指向 `build/1to1/g1-*`。
- `workflow/metrics.json.head = d54d615`，落后实际 HEAD（f0189e7）多个 commit；`check_freshness` 只校验 ancestor。
- 真值：`1:1 0/14`、`production_state_evidence 5/84`、`real_e2e 0`、`weighted_delivery 75.7`。

## P0 结论

- 构建/测试/启动无阻断异常。
- 工作区在 P0 开始时只有计划产物，已提交为 `f0189e7`。
- 可以进入 P1；但 `metrics.head` 与 `progress-state` 的滞后要在 P6 收口。
