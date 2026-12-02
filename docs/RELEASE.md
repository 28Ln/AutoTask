# RELEASE — AutoTask 发布 / 回滚 / 监控

> 证据化发布：每次发布前 `workflow/rsi.ps1 -Round N` 必须 build/test/lint 全绿（或明确豁免项）。
> 版本事实以 `docs/00-canon/TRUTH.md` 为准；本文件只写流程。

## 1. 版本与分支

- 分支：`main`（基线 tag `pre-seal-2026-11-29` → `d7e5211`；2026-12-01 收口 tag `delivery-2026-12-01`，指向当轮收口提交）。
- 版本：`app/build.gradle` → `versionName 2.1.0-fusion` / `versionCode 19`；debug 追加 `-debug`。
- 当前 debug APK：`app/build/outputs/apk/debug/app-debug.apk`，118,647,256 B，SHA256 `2739E7F0C68AFC28AD70649AC4A8360FDE79358CDF2275762F944A44EFB6AE71`；debug 含 arm64-v8a + x86_64，release 仍只打 arm64-v8a。
- 回滚 bundle：`docs/exports/autotask-delivery-2026-12-01.bundle`，完整历史；哈希见同目录 `.sha256` 旁车文件（bundle 内含本文件，不能把自身哈希写进自身）。
- 结论：**条件可交付**；D01/D02/D03 需 arm64 真机与币安实盘，D17/D18/D20/D22/D23/D26 见 `LEDGER.md`。

## 2. 发布步骤

```powershell
# 1) 回归门禁（必跑）
.\workflow\rsi.ps1 -Round <N>            # build + test + lint (+connected 若有设备)
node tools/check_presets.js app/src/main/assets/presets.xtsks
node tools/check_repo.js
node tools/check_repo_hygiene.js
node tools/progress.js --check
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\repo-consolidation-tasks.json
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-1to1-closeout-tasks.json

# 2) 构建
.\gradlew.bat :app:assembleDebug          # 演示包（debug 签名）

# 3) 设备冒烟
.\workflow\device-cycle.ps1 -CaptureSeconds 20   # 装、启、扫 FATAL/ANR

# 4) 打 tag（仅在 build/test/lint 全绿后）
git tag v2.2.1-rc1
```

- 签名：`release` 未配置正式签名时回退 debug 签名（`app/build.gradle`）——**不可用于正式分发**（DEV D22）。
- 不提交 `build/`、`.gradle/`、`local.properties`、`*.keystore`、日志。

## 3. 回滚（三级，从快到慢）

| 级别 | 动作 | 影响面 | 证据 |
|---|---|---|---|
| L1 功能开关 | 置 `Preferences.ui_platform_v2=false` → 冷启动回旧 5 tab | 无 APK 变更，秒级 | `ui/EntryRouterActivity`；PROGRESS G0 回滚实证 |
| L2 换包 | `adb install -r` 旧 APK（`build/emulator-app-backup/` 或发布归档）| 需重装 | `device-cycle.ps1 -Apk <old>` |
| L3 代码 | `git revert <sha>`（禁止 `reset --hard` 已推送历史）| 需重建 | `docs/00-canon/TRUTH.md` §5 |

- 高风险操作前写回滚点：tag 或 APK 备份路径，记录在 `docs/audit/evidence/`。

## 4. 监控（CI + 本地/设备）

CI：`.github/workflows/android.yml` 在 push/PR 跑 `:app:testDebugUnitTest`、`:tasker-engine:test`、`:app:lintDebug`、三项 node 门禁；远端尚未实际触发，本地等价命令已全过。

| 面 | 手段 |
|---|---|
| 崩溃 | `CrashReportActivity`（`ui/outer/`）；`device-cycle.ps1` 扫 `FATAL EXCEPTION / ANR in` |
| 日志 | `AppLogger` 统一 tag + trace/task/signal id；HTTP 入口 TAG `SignalIngress`（D15） |
| 信号链 | `SignalHub` HTTP `/healthz` 鉴权后返回 metrics；面板显示 received/hit/denied/dropped/confirmed/executorDown（D12/D13） |
| 服务 | `StandbyForegroundService` 常驻通知；Live Bar 显示 A11Y/ENGINE/SIGNAL/UPTIME；A11y 不可用返回 503 `executor_down`（D14） |
| 长稳 | `workflow/device-cycle.ps1` 冷启 + `rsi.ps1` 全量回归 |

## 5. 已知发布阻塞

- **推送阻塞**：`origin` 推送 `xjunz/AutoTask` 被拒（`28Ln` 非协作者，`Permission denied`）；fork 不存在。提交留在本地，待仓库写权限授权后 `git push -u origin main --tags`。已配置 `origin = ssh://git@ssh.github.com:443/xjunz/AutoTask.git`（SSH over 443 是当前唯一可用传输）。
- **真机 E3 未取**：币安 arm64-only，模拟器 x86_64 装不上（DEV D01–D03）。
- **正式签名缺失**：release 回退 debug 签名（DEV D22）。
