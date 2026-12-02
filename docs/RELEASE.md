# RELEASE — AutoTask 发布 / 回滚 / 监控

> 当前发布口径以 `docs/00-canon/TRUTH.md` 与 `docs/governance/README.md` 为准；本文件只写操作步骤。
> 发布前必须全绿；任何一项失败都停线，不用“环境限制”绕过。

## 1. 版本与分支

- 分支：`main`；远端 `ssh://git@ssh.github.com:443/28Ln/AutoTask.git`；精确 HEAD 以 `git log -1` 为准。
- 版本：`app/build.gradle` → `versionName 2.1.0-fusion` / `versionCode 19`；debug 追加 `-debug`。
- 当前 debug APK：`app/build/outputs/apk/debug/app-debug.apk`；debug 含 `arm64-v8a` + `x86_64`，release 仍只打 `arm64-v8a`。
- 回滚 bundle：**不预置**。需要完整历史时用 `git bundle create <file> --all` 现场生成，并在 `docs/audit/evidence/release/` 记 SHA256。
- 结论：**条件可交付**；D01/D02/D03 需 arm64 真机与币安实盘，D17/D18/D20/D22/D23/D26 见 `LEDGER.md`。

## 2. 发布前门禁（全部必跑）

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
.\gradlew.bat :app:lintDebug
node tools/check_presets.js app/src/main/assets/presets.xtsks
node tools/check_repo.js
node tools/check_repo_hygiene.js
node tools/governance/check_governance.js
node tools/governance/validate_xtsk.js app/src/main/assets/presets.xtsks --self-test
node tools/progress.js --check
node tools/validate-dashboard.js
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\repo-consolidation-tasks.json
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-1to1-closeout-tasks.json
```

- 测试基线：JVM `app 108 + engine 14 = 122`，0 失败、0 跳过；lint 基线 `0 errors / 607 warnings`。
- 1:1 未达标（当前 0/14）时，只能发**条件交付包**，不能写成“1:1 已交付”。

## 3. 发布步骤

1. 跑完 §2 全部门禁，记录命令输出与 APK SHA256。
2. `.\gradlew.bat :app:assembleDebug` 生成演示包（debug 签名）。
3. 干净设备安装并冷启动：

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am force-stop top.xjunz.tasker
adb shell monkey -p top.xjunz.tasker 1
```

4. 冒烟：`adb logcat -d | Select-String 'FATAL EXCEPTION|ANR in top.xjunz.tasker'`，确认无崩溃/ANR。
5. 打 tag 只在门禁全绿后执行；tag 名与指向提交写进 `docs/00-canon/TRUTH.md`。

## 4. 回滚（三级，从快到慢）

| 级别 | 动作 | 影响面 | 证据 |
|---|---|---|---|
| L1 功能开关 | 置 `Preferences.ui_platform_v2=false` → 冷启动回旧 5 tab | 无 APK 变更，秒级 | `ui/EntryRouterActivity` |
| L2 换包 | `adb install -r` 上一版 APK | 需重装 | 旧 APK 与 SHA256 |
| L3 代码 | `git revert <sha>`（禁止 `reset --hard` 已推送历史） | 需重建 | `docs/00-canon/TRUTH.md` §5 |

- 高风险操作前写回滚点：tag 或 APK 备份路径，记录在 `docs/audit/evidence/`。

## 5. 监控

| 面 | 手段 |
|---|---|
| 崩溃 | `CrashReportActivity`（`ui/outer/`）；`adb logcat` 扫 `FATAL EXCEPTION / ANR in` |
| 日志 | `AppLogger` 统一 tag + trace/task/signal id；HTTP 入口 TAG `SignalIngress`（D15） |
| 信号链 | `SignalHub` HTTP `/healthz` 鉴权后返回 metrics；面板显示 received/hit/denied/dropped/confirmed/executorDown（D12/D13） |
| 服务 | `StandbyForegroundService` 常驻通知；Live Bar 显示 A11Y/ENGINE/SIGNAL/UPTIME；A11y 不可用返回 503 `executor_down`（D14） |
| 长稳 | 冷启 + 全量回归 + `adb logcat`；真机运行记录进 `docs/audit/evidence/e2e/` |

## 6. 已知发布阻塞

- **真机 E2E 未取**：币安 arm64-only，模拟器 x86_64 不能替代真实交易链（D01–D03）。
- **正式签名缺失**：release 回退 debug 签名（D22），不可用于正式分发。
- **v2 清单未读**：`.xtsks` v2 的 `manifest.json` 仍未被 App 读取；签名验证未实现。
- **1:1 未达标**：14 页仍 0/14；可发条件包，不可宣称视觉交付完成。
