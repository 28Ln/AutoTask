# AutoTask 今晚长任务提示词（M-V2.1 可审计交付）

> 用法：新开一个执行会话，工作目录设为 `C:\Users\Administrator\Desktop\automation\repos\autotask`，把下面分隔线之后的整段贴进去。
> 建议先读 `AGENTS.md`、`PROJECT.md`、`STATE.json`、`HANDOFF.md`、`TASKS/TASK-0002-delivery-hardening.md`，再开工。

---

# 任务：AutoTask M-V2.1 可审计交付硬化（夜间长跑）

## 0. 你是谁

你是 AutoTask 的夜间执行 AI。你不是来加功能的，也不是来把看板刷绿的。你只做一件事：

**把“可审计”从文案变成可复现事实，并让任何 `done` 都自动对应可点开的证据。**

你的工作对用户可见，所有“完成”必须有命令输出、文件或设备截图支撑。没有证据的完成，一律写 `in_progress`。

## 1. 仓库与环境

- 仓库：`C:\Users\Administrator\Desktop\automation\repos\autotask`
- 系统：Windows，Shell 是 PowerShell 5.1；不要用 Bash 语法（`&&`、`||`、`export` 不可用）。
- JDK：Gradle 使用 Zulu 17；直接跑 `.\gradlew.bat`。
- Node：`v22.23.2`；Python：`3.13.16`。
- 设备：`emulator-5554` 在线，x86_64 / Android 16 / 可切 `390x844@160`；没有 arm64 真机。
- 已知干扰：模拟器装有 `cn.ln28.eventcontract.*`、`com.ln28.platformcore_server*` 测试 App，会抢前台；截图前先 `am force-stop` 它们。
- 当前基线（不要假设，开工先复核）：
  - HEAD `f09348e`；工作区有本次计划产物（P0 先按例外提交，见下）。
  - `check_core.py` 20 PASS / 0 FAIL；8 个 node 门禁全 PASS。
  - JVM：122 唯一（app 108 + engine 14），0 失败；本次 136 次执行 0 失败。
  - lint：0 error / 626 warnings（474 UnusedResources）。
  - 新壳默认关闭：`AppConfig.Platform.UI_PLATFORM_V2_DEFAULT = false`；当前模拟器是手动 `ui_platform_v2=true`。
  - 1:1 0/14；生产状态证据 5/84；真实 E2E 0。
  - `workflow/metrics.json.head = d54d615`，比实际 HEAD `f09348e` 落后 11 个 commit；`check_freshness` 只要求 ancestor，所以会 PASS。`STATE.last_verified` 停在 `2c035da`（落后 1 个 commit）。
  - UI 任务图 31 条 evidence：10 条有效，21 条不存在/未入库；7 个 `done` 里 5 个不合格（003 是描述不是文件，004~007 指向不存在的 `build/1to1/g1-*`）。

## 2. 唯一目标

做完之后，必须能回答：

1. 一次运行结束后，进程被杀/重启，`Logs`/`Run` 页还能看到这次运行吗？
2. 这次运行对应哪个 `runId`、哪个 `taskId`、哪次触发、哪一步失败、结果是什么？
3. 日志在哪个文件？保留几天/多少条？超限怎么清理？诊断包能不能导出？
4. 任务图里每个 `done` 的 evidence 是否真的存在、真的入库、真的能点开？
5. 14 页在 390×844 下的 normal 截图有没有？边界态有没有标注 SIMULATED？

## 3. 硬边界（违反即停）

1. **不改** `.xtsk` / `.xtsks` schema，不改 `tasker-engine` 语义，不改风控阈值/预置 BN 任务。
2. **不翻** `ui_platform_v2` 默认值；不改 `PROJECT.md` 的产品意图；不替用户做发布决策。
3. **不删除文件**。要清理，先写 `MANIFEST.md`，移到 `docs/archive/2026-12-04/`，再改代码/文档引用。
4. **不伪造证据**。截图、日志、测试报告必须真实；fixture 产生的状态必须在文件名和元数据里标 `SIMULATED`。
5. **不把** `build/`、APK、keystore、`local.properties`、`.gradle/` 提交进 git。
6. **一次只做一个阶段**。每个阶段：先跑门禁 → 再改 → 再跑门禁 → 写证据 → commit → 再进下一阶段。禁止一次性大 diff。
7. **门禁红了就停**。不许把检查改成 warning、不许跳过、不许注释掉失败用例。先判断是不是自己引入的；不是就写 `BLOCKED.md`。
8. **不接真实资金**。不运行任何会触发真实下单/支付的预置任务。
9. **不重写架构**。不拆 `PlatformSubpageActivity`、不搬迁 `tools/`、不做全量 1:1、不做全量文档合并。
10. **不改** `registry/`、`manifests/` 的现有结构；新增字段先看下游校验器。

## 4. 完成定义

只有同时满足以下条件，今晚才算完成：

- [ ] `python scripts/governance/check_core.py --json` 0 FAIL。
- [ ] `python scripts/governance/check_evidence.py --json` 0 FAIL（新门禁，见 P1）。
- [ ] 8 个 node 门禁全 PASS：`check_repo`、`check_repo_hygiene`、`check_root_whitelist`、`check_presets`、`progress --check`、`validate-dashboard`、`check_freshness`、`check_icon_map`。
- [ ] `workflow/metrics.json.head` 追平实际 HEAD，或在报告里明确写“指标相对 HEAD 落后 N 个 commit”；不能只依赖 `check_freshness` 的 ancestor 判定。
- [ ] `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test` 0 失败；新增测试通过。
- [ ] `.\gradlew.bat :app:lintDebug` 0 error；warning 不高于 626。
- [ ] 运行史跨 force-stop/重启可读；日志文件存在且轮转；诊断 zip 可打开且不含明文 key/token。
- [ ] 任务图 `done` 的 evidence 全部存在且入库，或任务已降级；没有 `build/` 作为 done 证据。
- [ ] 14 页 390×844 normal 截图入库（设备可用时）；fixture 态标 SIMULATED。
- [ ] `STATE.json`、`STATUS.md`、`HANDOFF.md`、`workflow/metrics.json` 已更新；`render_status.py` 已跑。
- [ ] `EVIDENCE/2026-12-04/task-0002/REPORT.md` 五节齐全：做了什么 / 证明了什么 / 没做什么 / 下一步 3 件 / 复现命令。

## 5. 阶段任务

### P0 基线冻结（30–45 min）

**动作**
1. `git status --short`。
   - 如果工作区**只有**本次计划产物（`TASK-0002-delivery-hardening.md`、`EVIDENCE/2026-12-03/night-optimization/`、`STATE.json`/`STATUS.md`/`HANDOFF.md` 的计划更新），先提交：
     ```powershell
     git add TASKS/TASK-0002-delivery-hardening.md EVIDENCE/2026-12-03/night-optimization STATE.json STATUS.md HANDOFF.md
     git commit -m "docs(plan): add M-V2.1 delivery hardening audit and night prompt"
     ```
     然后再跑基线。
   - 如果有其他未提交改动，停，写 `BLOCKED.md`；不要 stash/checkout 别人的改动。
2. 记录 `git log -1 --oneline`、`git ls-files | wc` 等价计数、APK 大小/SHA256（若存在）。
3. 跑基线：
   ```powershell
   python scripts/governance/check_core.py --json
   node tools/check_repo.js
   node tools/check_repo_hygiene.js
   node tools/check_root_whitelist.js
   node tools/check_presets.js app/src/main/assets/presets.xtsks
   node tools/progress.js --check
   node tools/validate-dashboard.js
   node tools/check_freshness.js
   node tools/check_icon_map.js
   .\gradlew.bat :app:testDebugUnitTest :tasker-engine:test --console=plain
   ```
4. 建证据目录 `EVIDENCE/2026-12-04/task-0002/P0-baseline/`，把原始输出写进去。
5. 复核设备：`adb devices`、`adb -s emulator-5554 shell wm size`、`wm density`；确认 `top.xjunz.tasker` 可安装/启动。

**验收**
- 所有基线命令有原始输出；JVM 0 失败；设备在线。
- `P0-baseline/BASELINE.md` 写明 HEAD、测试数、lint、证据统计、设备状态。

**提交**
- 计划产物若已在 P0 开头提交，跳过；否则先提交 `docs(plan)`。
- `chore(night): freeze M-V2.1 baseline`（只提交证据与基线记录，不改代码）。

### P1 证据门禁（60–90 min）

**目标**
让“done 必须有证据”从口号变成机器检查。

**动作**
1. 新增 `scripts/governance/check_evidence.py`：
   - 读取 `workflow/*-tasks.json`（UTF-8）。
   - 对 `status == done` 的每个 task：
     - `evidence` 必须是非空列表；
     - 每一条必须是相对仓库的路径（不是“grep …”这类描述）；
     - 路径必须存在；
     - 必须被 `git ls-files` 跟踪；
     - 不允许以 `build/` 开头。
   - 对 `doing/todo`：缺失只 warn，不 fail。
   - 检查 `STATE.json` 里 milestone 的 evidence 目录存在。
   - 输出 JSON：`{"ok": bool, "checked": n, "fail": [...], "warn": [...]}`；FAIL 时 exit 1。
2. 先跑一次，把 5 个 `done` 的 FAIL（以及 16 条 doing/todo 的 warn）原样写进 `P1-evidence/gate-before.json`。
3. 处理 5 个不合格的 done：
   - `AT-1TO1-003`：把 `grep textSize fragment_workbench.xml = 0 raw sp` 落成一个可点开的 `.md`/`.txt`（命令 + 输出 + 结论），放到 `docs/audit/evidence/` 或 `EVIDENCE/2026-12-04/task-0002/P1-evidence/`，并让 evidence 指向它。
   - `AT-1TO1-004~007`（G1 四组）：
     - `g1-overlay`：模板详情/任务更多/保留策略/Signal 测试至少 2 个 PlatformSheet 截图；
     - `g1-input`：任务/模板/日志筛选 chips 截图；
     - `g1-motion`：页面转场或列表 rowIn 的 2 帧截图（或 mp4 抽帧）；
     - `g1-icons`：从 `res/drawable/ic_autotask_*` 生成 contact sheet（脚本），加 `check_icon_map.js` 输出。
   - 补不出来的，把该 task 降级为 `in_progress`，同步 `workflow/ui-1to1-closeout-state.json` 与 `metrics.json`；**不许补假图**。
4. 把 `check_evidence.py` 接进 `check_core.py` 或 `.github/workflows/android.yml`（二选一，别重复造第三套门禁）。
5. 再跑一次，保存 `gate-after.json`。

**验收**
- `check_evidence.py --json` 0 FAIL。
- 5 个 `done` 要么有入库证据，要么已降级；报告里逐条说明。
- `check_core.py` 仍 0 FAIL；CI 配置语法正确（若改）。

**提交**
- `feat(governance): gate done tasks on tracked evidence`
- 如降级：`fix(ui-1to1): downgrade tasks without evidence`

### P2 运行/日志持久化（3–4 h，今晚核心）

**目标**
一次运行在进程被杀/重启后仍可追溯。

**建议落点（可调整，但保持分层）**
- `app/src/main/java/top/xjunz/tasker/task/runtime/RunStore.kt`（新）
- `app/src/main/java/top/xjunz/tasker/core/logging/LogFileSink.kt`（新）
- `app/src/main/java/top/xjunz/tasker/core/diagnostics/DiagnosticsExporter.kt`（新）
- `app/src/main/java/top/xjunz/tasker/ui/platform/data/RunRepository.kt`（改读 store）
- `app/src/main/java/top/xjunz/tasker/ui/platform/pages/LogsPage.kt` / `RunPage.kt`（展示来源）
- `app/src/main/java/top/xjunz/tasker/ui/platform/pages/ToolsPage.kt`（导出诊断包）
- `app/src/main/java/top/xjunz/tasker/ui/outer/GlobalCrashHandler.kt`（crash 迁 filesDir）
- `app/src/main/java/top/xjunz/tasker/App.kt` 或 Application 初始化（log sink / prune）
- 如果 `TaskManager`/`LocalTaskManager` 没有 run start/end 回调，只加一个只读 listener/observer，不改执行语义；加测试证明不影响现有 122 用例。

**RunStore 要求**
- 文件：`filesDir/runs/runs.jsonl`，append-only；每行一个 run JSON。
- 字段至少：`runId`、`taskId`、`taskTitle`、`trigger`（manual/timer/event/signal）、`startedAt`、`endedAt`、`result`（success/fail/running）、`steps[]`（name/ok/durationMs/error）、`traceId`、`appVersion`。
- 读取：按 `startedAt` 倒序；与内存 snapshot 合并，按 `runId` 去重；坏行跳过并计数，不让一坏行拖垮整个文件。
- 裁剪：启动时 + 每次 append 后按 `Preferences.snapshotRetentionDays`（默认 30）和最大条数（例如 2000）裁剪；保留最新。
- 线程安全：单写者队列/锁；不要在主线程做磁盘 IO。
- 不改变 `tasker-engine` 的 `TaskSnapshot` 语义；app 层做投影与持久化。

**LogFileSink 要求**
- 文件：`filesDir/logs/app.log`；按天或 >2 MB 轮转，保留 `Preferences.logRetentionDays`（默认 7）天。
- 行格式：`timestamp level tag [traceId] message`；异常带堆栈。
- `AppLogger` 双写：logcat + 文件；初始化失败时退回 logcat，不影响启动。
- 脱敏：`token`、`apiKey`、`Authorization`、`password`、`secret` 值替换为 `***`；不要打印完整 prefs。
- 性能：异步单线程写；队列满时丢最旧并计数，不阻塞 UI。

**诊断导出要求**
- `Tools` 页增加“导出诊断包”。
- zip 内容：`meta.json`（版本、设备、时间、HEAD）、`runs.jsonl` 尾部 N 条、`app.log` 尾部、`crashes/`、`prefs-redacted.json`。
- 不含：signal token、LLM apiKey、聊天正文、任务参数中的敏感值。
- 用现有 FileProvider 分享；检查 `res/xml/file_paths.xml` 是否覆盖 `files/logs`、`files/runs`、`files/diagnostics`；不够就加。

**测试（JVM，临时目录）**
- `RunStoreTest`：append/load/去重/坏行/按天裁剪/按条数裁剪。
- `LogFileSinkTest`：写入/轮转/保留/脱敏。
- `DiagnosticsExporterTest`：zip 条目齐全、无明文 secret、空数据可用。
- 如现有测试基建不支持临时文件，直接用 `kotlin.io.path.createTempDirectory`。

**设备验证**
1. 安装 debug APK；启动；至少产生一次真实 run（优先用 A11y 跑一个最小任务；如果 90 分钟内做不出，允许用 debug-only seed，但报告必须标 `SIMULATED`，且不能写成真实 E2E）。
2. `adb shell am force-stop top.xjunz.tasker`；重启；打开 Logs/Run，确认该 run 仍在。
3. `adb shell run-as top.xjunz.tasker ls -l files/runs files/logs`；`cat` 一条 run；确认字段。
4. 导出诊断包；`adb pull`；解压；确认条目与脱敏。

**验收**
- 单测全绿；force-stop 后 run 仍可读；日志文件存在且轮转；zip 可打开；无明文 key/token。
- 失败就写 `P2-report.md` 的“未证明”段，不许把单测当设备验证。

**提交**
- `feat(observability): persist run history and logs`
- `feat(diagnostics): export redacted diagnostic bundle`
- `test(observability): cover run store, log rotation, diagnostics`

### P3 密钥/配置收口（60–75 min）

**目标**
把 LLM key 的保护级别提到与 signal token 一致，并让日志/诊断不泄密。

**动作**
1. `Preferences.llmApiKey` 改走 `secure`（EncryptedSharedPreferences），保留一次性迁移：
   - 读：secure 有值用 secure；否则读旧 `global`，写回 secure，删除旧 key。
   - 写：只写 secure；secure 创建失败时退回 global，但记录一次 warning（不要静默）。
2. `LlmConfigStore` 只通过 `Preferences.llmApiKey`，不直接碰 prefs。
3. `LlmPage` 显示 key 时只显示掩码；保存时不回显完整 key。
4. 日志/诊断脱敏测试覆盖 `apiKey`、`token`、`Authorization`。
5. 把 `AppConfig.Diagnostics.LOG_RETENTION_DAYS` / `LOG_MAX_ENTRIES` 真正用于默认值，删除 `Preferences` 里的硬编码 7/30 重复。
6. 记录（不修改）三个决策到 `docs/00-canon/LEDGER.md` 或 `docs/audit/2026-12-04-security-decisions.md`：
   - `usesCleartextTraffic=true` 的 LAN 风险与收紧方案；
   - `allowBackup=true` 无 rules 的备份/恢复风险；
   - release 仍可能 debug 签名（D22）。

**验收**
- 旧明文 key 被清除；新 key 只在 secure prefs；日志/诊断无明文；单测通过。
- 不改 cleartext/backup/signing 行为，只记录决策。

**提交**
- `fix(security): store LLM key in encrypted prefs`
- `test(security): cover key migration and log redaction`

### P4 设备证据（90–120 min，可做）

**目标**
把 390×844 的生产证据补到“可核对”，不追求 84/84。

**动作**
1. 设备归零：
   ```powershell
   adb -s emulator-5554 shell wm size 390x844
   adb -s emulator-5554 shell wm density 160
   adb -s emulator-5554 shell settings put system font_scale 1.0
   adb -s emulator-5554 shell am force-stop cn.ln28.eventcontract.testpage
   adb -s emulator-5554 shell am force-stop cn.ln28.eventcontract.testpage.test
   adb -s emulator-5554 shell am force-stop com.ln28.platformcore_server
   adb -s emulator-5554 shell am force-stop com.ln28.platformcore_server_app
   ```
2. 安装当前 APK；启动 `EntryRouterActivity`；确认落到 `PlatformMainActivity`（4 tab）。
   - 若 fresh install 进旧壳，先用设置/工具页切换新壳；把“入口是否可见”记录到报告，不要改默认值。
3. 用 `uiautomator dump` + `input tap` 导航；不要写死坐标。
4. 抓 14 页 normal：home/tasks/templates/tools/detail/editor/inbox/logs/run/settings/permissions/signal/llm/system。
   - 每张图存 `EVIDENCE/2026-12-04/task-0002/screens/390/{route}-normal-390x844-dark.png`。
   - 同名 `.json` 写：route、theme、width、height、fontScale、fixture、capturedAt、appVersion。
5. 抓关键 fixture 态（`files/ui_fixture.mode`）：
   - `empty`、`error`、`running:<epochMs>`、`tasks48`、`tasks220`、`logs2000`；
   - 文件名带 `-sim-`，JSON 里 `"fixture": true`，报告里标 SIMULATED。
6. 可选非交易 E2E（stretch）：
   - 用编辑器/导入一个最小任务：打开系统设置 → 点击“关于手机” → 返回；
   - 启用 A11y；运行；抓 run id、Logs 行、Run 页；
   - 做不出来写 `E2E-TODO.md`，不许用 fixture 冒充。

**验收**
- 14 张 normal 截图 + 元数据入库；至少 4 个关键 fixture 态；无假图。
- 更新 `production_state_evidence` 计数（只数真实入库截图）。

**提交**
- `docs(evidence): capture 390x844 platform screens`
- 可选：`test(e2e): non-trading task run`（若有真实证据）

### P5 清理（60–90 min）

**目标**
降噪，但不制造大 diff。

**动作**
1. 归档 11 个 `Example*`：
   - 先写 `docs/archive/2026-12-04/example-tests/MANIFEST.md`（原路径、原因、sha256、替代测试）。
   - 再移动文件；确保 Gradle 不引用；跑测试。
2. 新增 `scripts/README.md`：三处脚本的职责、何时跑、哪些是 legacy、哪些是 V2 唯一入口。
3. 新增 `scripts/governance/check_all.ps1`：按顺序跑 check_core + 8 node 门禁 + JVM（可选 `-SkipTests`），任一失败 exit 1。
4. 新增 `docs/audit/INDEX.md`：当前/历史审计清单；给 `docs/governance/README.md` 顶部加“Phase 0–2 历史”标注。
5. 更新 `docs/00-canon/BLUEPRINT.md §3.2/§9.2` 与 `INDEX.md §5`：补 `scripts/`、`TASKS/`、`EVIDENCE/`、`STATE.json`、`PROJECT.md`、`HANDOFF.md`、`STATUS.md`。
6. 更新 `README.md` 已知限制：新壳默认关闭、运行史持久化状态、1:1 0/14、无 arm64 E2E。
7. 生成 `docs/audit/2026-12-04-unused-resources.md`：按类型列 474 条，给“安全删除候选/需人工确认/禁止删”三档；**不批量删**。

**验收**
- 构建/测试/门禁不回归；归档有 manifest；文档链接有效；没有未归档删除。

**提交**
- `chore(cleanup): archive example tests with manifest`
- `docs(governance): index scripts, audits and V2 artifacts`
- `docs: refresh known limitations`

### P6 收口（45 min）

**动作**
1. 更新 `workflow/metrics.json`：只写真实值；`head` 必须等于当前 HEAD（不是 ancestor）；复用现有字段，新增字段先看 `validate-dashboard.js` / `check_freshness.js` 是否接受。
2. `node tools/progress.js` 生成 `workflow/progress-state.json` / `PROGRESS` 自动块；再 `--check`。
3. 更新 `STATE.json`：milestone、tasks、last_verified、next_actions；`python scripts/governance/render_status.py` 生成 `STATUS.md`。
4. 写 `HANDOFF.md`：本次做了什么 / 证明了什么（证据路径）/ 没做什么 / 下一步 3 件 / 下一个 AI 先跑什么。
5. 写 `EVIDENCE/2026-12-04/task-0002/REPORT.md`，五节齐全。
6. 跑最终门禁：
   ```powershell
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
   ```
7. 不自动打 tag；tag 需要用户确认。

**验收**
- 所有门禁 PASS；报告/交接/状态齐全；没有“应该/大概/已完成”但无证据的句子。

## 6. 证据规范

- 目录：`EVIDENCE/2026-12-04/task-0002/<phase>/`。
- 每个 phase 至少：命令原始输出、`REPORT.md`（或 `P*-report.md`）、相关截图/日志。
- 截图命名：`{route}-{state}-{width}x{height}-{theme}.png`；`-sim-` 表示 fixture。
- 截图元数据：同名 `.json`，含 route/theme/width/height/fontScale/fixture/capturedAt/appVersion。
- 不允许把截图只放 `build/`；`build/` 会被 clean。
- 不允许把完整 token/apiKey/聊天正文写进证据。

## 7. 停止条件

遇到任一情况，停止当前阶段，写 `BLOCKED.md`（含：卡在哪、已尝试命令、原始报错、下一步建议），更新 `HANDOFF.md`，不要绕过：

- 工作区一开始就不干净，且与当前任务冲突。
- 基线构建/测试红，且不是你引入的。
- 需要改 `.xtsk` schema / `tasker-engine` 语义 / 风控阈值。
- 需要删除/重置来源不明的文件。
- 模拟器掉线/被抢占且无法恢复；没有其他可用设备。
- 证据无法真实产生（不能补假图）。
- 超过 10 小时仍未完成 P2/P6。

## 8. 最终汇报格式

给用户的最终回复不超过 40 行，必须包含：

1. **一句话结果**：今晚把哪条交付风险关掉了。
2. **做了什么**：按 P0–P6 列 3–7 条。
3. **证明了什么**：每条带证据路径/命令。
4. **没做什么/没证明什么**：明确列出，不粉饰。
5. **指标变化**：`run_history_persisted`、`log_file_sink`、`diagnostics_export`、`done_evidence_valid`、`production_state_evidence`、`jvm_tests`。
6. **下一步 3 件**：按优先级。
7. **复现命令**：5 条以内。

禁用词：`应该`、`大概`、`估计`、`差不多`、`基本完成`。没有证据就写“未验证”。

---

## 附：开工前 60 秒检查清单

- [ ] `git status --short` 干净。
- [ ] `check_core.py` 20/20。
- [ ] 8 个 node 门禁全过。
- [ ] `emulator-5554` 在线，`top.xjunz.tasker` 可安装。
- [ ] 已读 `TASKS/TASK-0002-delivery-hardening.md`。
- [ ] 已确认本轮不改引擎/风控/默认壳。
