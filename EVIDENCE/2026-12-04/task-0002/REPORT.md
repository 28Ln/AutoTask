# TASK-0002 交付报告：M-V2.1 可审计交付（P0-P3 + P6）

- 日期：2026-12-04（设备时区为 2026-12-03 UTC）
- 起点：`main @ dcde891 chore(night): freeze M-V2.1 baseline`
- 代码/证据提交：`main @ 960eaea feat(observability): persist runs and logs, gate evidence`
- 范围：P0 基线、P1 证据门禁、P2 运行/日志持久化、P3 密钥收口、P6 收口；P4/P5 未完成。
- 结论：**可审计链路已从口号变成可运行代码与设备证据；但项目还不是 done**。UI 任务 3/22 done，G1 仍 `DOING`，1:1 仍 0/14，真实 E2E 仍 0。

## 1. 做了什么

### P0 基线
- 冻结 `check_core` 20/20 PASS、8 个 node 门禁、JVM、adb 设备信息，见 `P0-baseline/`。
- 发现 `progress-state.json` stale，运行 `node tools/progress.js` 重新生成。

### P1 证据门禁
- 新增 `scripts/governance/check_evidence.py`：
  - UI 交付图 `workflow/ui-1to1-closeout-tasks.json`：`done` 的 evidence 必须是仓库内、`git ls-files` 可见的文件；`build/` 不接受。
  - 维护图 `workflow/repo-consolidation-tasks.json`：允许可验证 commit/tag；命令类 legacy evidence 只 warn，不伪造文件。
  - `STATE.json` milestone evidence 目录必须存在。
- 修复 `AT-1TO1-003`：把 prose 换成 `docs/audit/evidence/1to1/g0/2026-12-04-textsize-tokens.md`（11 处 textSize 全走 token，0 处 raw sp）。
- 诚实降级 `AT-1TO1-004~007` 为 `doing`：`build/1to1/g1-*` 不入库，补不出真实 2 帧/contact sheet 就不标 done。
- 同步 `ui-1to1-closeout-state.json`：G1 `PASS → DOING`，3 done / 10 doing / 9 todo。
- 门禁接进 `.github/workflows/android.yml`。

### P2 运行/日志持久化
- `TaskRunHooks`：engine 完成任务时回调 app，不把存储依赖塞进 `tasker-engine`。
- `RunStore`：`files/runs/runs.jsonl`，一次运行一行；包含 runId、taskId、title、startedAt/endedAt、success、duration、log、steps/currentStep；坏行跳过；7 天/2000 条保留；>2MB 时重写压缩。
- `FileLogSink`：`AppLogger` 双写 logcat + `files/logs/autotask-YYYY-MM-DD.log`；按天轮转、7 天/2000 条清理、512KB 软上限。
- `GlobalCrashHandler`：crash 从 `cacheDir` 迁到 `filesDir`，降低被系统先回收的概率。
- `DiagnosticsExporter`：Tools 页“导出诊断包” → SAF zip；含 README、meta、脱敏 settings、logs、runs、crashes（最多 20）。
- `RunRepository.load()`：持久化记录 + 内存快照合并，按 id 去重；`snapshotRetentionDays` 现在会裁剪内存快照。

### P3 密钥/配置
- `Preferences.llmApiKey` 改走 `EncryptedSharedPreferences`；旧 `global.llm_api_key` 一次性迁移后删除；Keystore 不可用时安全失败为空 key，不回退明文。
- `AppConfig.Diagnostics` 新增 `SNAPSHOT_RETENTION_DAYS`；`Preferences` 默认值不再重复硬编码 7/30。
- `LogSanitizer` 覆盖 `Bearer` / `api_key` / `token` / `password` / `secret` / `sk-*`；日志、run、诊断包统一脱敏。
- 决策记录：`docs/audit/2026-12-04-security-decisions.md`（cleartext / backup / 签名只记录，不改行为）。

### P5/P6 文档与收口
- `scripts/README.md`、`scripts/governance/check_all.ps1`（一键 10 个门禁）。
- `docs/audit/INDEX.md` 区分当前/历史；`README` 补运行记录/诊断包/备份/明文 HTTP 限制。
- `workflow/metrics.json`、`workflow/progress-state.json`、`docs/PROJECT_STATUS.html`、`docs/exports/*.csv` 同步：jvm_tests 131、G1=DOING、UI 3/10/9、evidence 24/24。
- `STATE.json`、`STATUS.md`、`HANDOFF.md` 已更新：milestone `M-V2.1` 为 `in_progress`，last_verified `960eaea`，P4/P5 仍留在 next_actions。

## 2. 证明了什么

| 断言 | 证据 | 结果 |
|---|---|---|
| Core 门禁 0 FAIL | `P6-check-core.json` | PASS 20 / WARN 0 / FAIL 0 |
| 证据门禁 0 FAIL | `P1-evidence/gate-after.json` | FAIL 0 / WARN 25 / milestone FAIL 0 |
| 8 个 node 门禁 | `P6-check_*.txt` | 8/8 exit 0 |
| JVM 测试 | `P6-unit-tests-full.txt` + XML | 131 tests / 0 failures（app 117 + engine 14） |
| 新代码单测 | `P2-unit-tests.txt` | 9 tests / 0 failures（RunStore 5 + Sanitizer 4） |
| 模拟器 instrumented | `P2-instrumented-tests.txt` / `adb am instrument` | 4 tests / 0 failures |
| lint | `P6-lint.txt` / lint XML | 0 error / 626 warning（与基线持平） |
| 日志落盘 | `P2-observability/device-app.log` | 启动即写 `App.onCreate` |
| 运行记录跨 force-stop | `P2-observability/runs.jsonl` | force-stop + 重启后 `run-as cat` 仍返回同一行 |
| 诊断包可打开 | `P2-observability/diagnostics.zip` | README/meta/config/logs；settings 无明文 key |
| LLM key 只在 secure | `P3-security/global-plain.txt`、`secure-prefs-head.txt`、instrumented test | `global.xml` 为空；secure 只有加密键值 |
| 诊断包不含测试 key | `P3-security/diagnostics-key.zip` | `llmConfigured=true`，`llmApiKey="***"`，zip 内无 `sk-test-secret` |
| 保留策略 | `RunStoreTest`、`fileLogSinkPrunesExpiredFile` | 7 天过期删除、2000 条上限逻辑通过 |
| UI 证据不再造假 | `workflow/ui-1to1-closeout-tasks.json` | 5 个不合格 done → 1 个补证据、4 个降级 |

## 3. 没做什么 / 卡在哪

1. **P4 设备证据未做**：390×844 的 14 页 normal 截图、4 个 fixture 态没有重抓；`production_state_evidence` 仍 5/84，1:1 仍 0/14。
2. **真实 E2E 仍 0**：没有真实 arm64 设备；`runs.jsonl` 的样本来自 instrumented test，不是真实点击流程。
3. **Logs/Run 页面复读未验**：文件层已证明跨 force-stop；页面层因模拟器上 `tools/verify/run_test_page_sweep.py`/测试 App 反复抢占前台，没有稳定抓到截图。`TASK-0002` 该验收保持未勾。
4. **P5 未完成**：7 个 `Example*` 空模板未归档；474 个 `UnusedResources` 只记入 lint，没有批量删除；`BLUEPRINT` 目录目标未补全。
5. **安全行为未改**：`usesCleartextTraffic=true`、`allowBackup=true`、release 签名仍是原状，只写了决策记录；需要产品/发布拍板。
6. **无 arm64 真机**：D01-D03 仍阻塞 G2；模拟器是 x86_64，不等于真机通过。

## 4. 下一步 3 件

1. **P4 设备证据**：先杀掉/禁用 `run_test_page_sweep.py` 与 `com.ln28.platformcore_server_app`，再按 RUN-PROMPT P4 抓 14 页 390×844 normal + 至少 4 个 fixture；每张图带 JSON 元数据，fixture 标 `SIMULATED`。
2. **P5 清理**：写 `docs/archive/2026-12-04/example-tests/MANIFEST.md`，归档 7 个 `Example*` 空模板；从 lint XML 生成 `unused-resources.md`（只列不删）；补 `docs/00-canon/BLUEPRINT.md` 目录目标。
3. **真实 E2E / G2**：在 arm64 真机上跑一个非交易任务（系统设置 → 关于手机 → 返回），抓 run id、Logs 行、Run 页、诊断包；把 `real_e2e` 从 0 提到 1。没有真机就保持 0，不拿 fixture 冒充。

## 5. 复现命令

```powershell
cd C:\Users\Administrator\Desktop\automation\repos\autotask
python scripts/governance/check_core.py --json
python scripts/governance/check_evidence.py --json
node tools/check_repo.js
node tools/check_repo_hygiene.js
node tools/check_root_whitelist.js
node tools/check_presets.js app/src/main/assets/presets.xtsks
node tools/progress.js --check
node tools/validate-dashboard.js
node tools/check_freshness.js
node tools/check_icon_map.js
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
.\gradlew.bat :app:lintDebug
```

设备侧：

```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am instrument -w -e class top.xjunz.tasker.core.diagnostics.DeliveryAuditInstrumentedTest top.xjunz.tasker.test/androidx.test.runner.AndroidJUnitRunner
adb shell am force-stop top.xjunz.tasker
adb shell am start -n top.xjunz.tasker/.ui.EntryRouterActivity
adb exec-out run-as top.xjunz.tasker cat files/runs/runs.jsonl
adb exec-out run-as top.xjunz.tasker cat files/logs/autotask-2026-12-03.log
```
