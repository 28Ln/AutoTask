# AutoTask Truth 历史（2026-12 之前）

> 从 `docs/00-canon/TRUTH.md` 移出的历史快照；只读，不作为当前事实源。
> 当前事实以 `TRUTH.md`、`workflow/metrics.json` 和命令输出为准。

## 0. 2026-12-02 仓库收口事实

| 项 | 值 | 证据 |
|---|---|---|
| 受控文件 | **1197**（C4 时点 1165；P1 治理与最终收敛新增 32） | `git ls-files` |
| 根目录受控文件 | 11（`.gitignore` / `AGENTS.md` / `CHANGELOG.md` / `CONTRIBUTING.md` / `LICENSE` / `README.md` / Gradle 5 件） | `git ls-files` |
| 唯一原型 | `design/final/autotask-ui-final-v2.html` | `node tools/check_repo_hygiene.js` |
| 活跃任务图 | `repo-consolidation-tasks.json`（14，14 done / 0 doing）+ `ui-1to1-closeout-tasks.json`（22） | `git ls-files workflow` |
| 旧版本 | v1 / A/B/C 变体 / 设计 zip / MANIFEST / `ui-platform-v2` / `repo-hygiene` / `delivery-state.json` / 三份旧 Prompt 均已从工作树移除 | git 历史 |
| 模板包详情 | 已改用 `PlatformSheet` 底部弹层，不再 `MaterialAlertDialogBuilder` | `TemplatesPage.kt` |
| sheet 证据 | 390×844 暗/亮 | `docs/audit/evidence/consolidation/template-sheet-dark-390x844.png`、`template-sheet-light-390x844.png` |
| 构建 | `assembleDebug` PASS（最终 x86_64 APK 37s；JVM 同批 1m20s） | 本轮命令输出 |
| APK | 118,647,256 B；SHA256 `2739E7F0C68AFC28AD70649AC4A8360FDE79358CDF2275762F944A44EFB6AE71` | `Get-FileHash`；包内 `lib/arm64-v8a` + `lib/x86_64` |
| ABI | release `arm64-v8a`；debug `arm64-v8a` + `x86_64` | `app/build.gradle`；APK zip 列表 |
| JVM（C4 时点） | app 91 + engine 14 = 105，0 失败、0 跳过；P1 后为 **122**，见 §0.1 | `app/build/test-results/testDebugUnitTest`、`tasker-engine/build/test-results/testDebugUnitTest` |
| Lint | `0 errors / 607 warnings`，BUILD SUCCESSFUL | `build/consolidation/lint.log` |
| 仓库门禁 | `check_presets` / `check_repo` / `check_repo_hygiene` / `validate-dashboard` / 两张 workflow validator PASS | 命令输出 |
| 交付提交 | `fc15a6c` 清理、`484d075` 生产切片、`48af897` canon/看板、`24858c5` C4 记录、`593220e` 加权公式修正、`319d5de` 进度机器源 + x86_64 debug | `git log --oneline` |
| 进度机器源 | `workflow/progress-state.json`；`node tools/progress.js --check` 校验任务数/HEAD/证据/看板漂移 | `tools/progress.js` |
| 收口 tag | `consolidation-2026-12-02`（指向 C4 最终提交） | `git tag --points-at HEAD` |
| 远端 | `ssh://git@ssh.github.com:443/28Ln/AutoTask.git` | `git remote -v` |

## 0.1 2026-12-02 治理 P1-01 / P1-02 事实

| 项 | 值 | 证据 |
|---|---|---|
| 任务包结构 | `docs/governance/schemas/task-package.schema.json` + `xtsk.schema.json` + `xtsks.schema.json` | 文件存在；`check_governance` 第 19 项 |
| v1 legacy 验证 | `presets.xtsks` 5 个 `.xtsk` 全部通过结构 + checksum | `node tools/governance/validate_xtsk.js app/src/main/assets/presets.xtsks --self-test` |
| v2 bundle 验证 | 同一 5 个任务自动生成 `manifest.json` 后通过文件哈希/任务条目校验 | 同上；产物 `build/governance/xtsk-v2-selftest/presets-v2.xtsks` |
| v2 单任务验证 | 首个任务加 `pkg` 后通过 `xtsk.schema.json` | 同上；`single-with-pkg.xtsk` |
| 负向验证 | 改坏 `manifest.files[0].sha256` 后退出码 1 | 同上；`bad-hash.xtsks` |
| SignalHub 契约 | `docs/governance/schemas/signal.schema.json` + `SignalContract.kt` + `SignalContractTest.kt` | 文件存在；`check_governance` 第 20 项 |
| SignalHub 响应构造 | `SignalHub.kt` 的 401/400/429/503/200、`/poll`、`/healthz` 均改为调用 `SignalContract` | `grep SignalContract. SignalHub.kt` |
| P1-02 测试 | 17 例：请求解析 8 + 响应/状态码 9 | `app/build/test-results/testDebugUnitTest` |
| 当前 JVM | app 108 + engine 14 = 122，0 失败、0 跳过 | `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test` |
| Agent 调用记录 | `docs/governance/AGENT-INVOCATION.md` + `registry/invocation-log.jsonl`，3 条记录 | `check_governance` 的 `agent invocation log` |
| 兼容矩阵 | `docs/governance/COMPATIBILITY.md`：v1/v2 × App 2.1.0-fusion；v2 manifest 未被 App 读取 | `check_governance` 的 `compatibility matrix` |
| 证据契约 | `docs/governance/EVIDENCE-CONTRACT.md` + `schemas/evidence.schema.json` + `examples/evidence-sample.json` | `check_governance` 的 `evidence contract`；样例为合成数据 |
| 治理检查 | `PASS 23 / WARNING 0 / FAIL 0` | `node tools/governance/check_governance.js` |

## 0.2 2026-12-02 C5 最终收敛事实

| 项 | 值 | 证据 |
|---|---|---|
| 分支收敛 | `master` 是 `main` 祖先（`main` 领先 92 / `master` 领先 0），已删除本地 `master` | `git merge-base --is-ancestor master main`、`git rev-list --left-right --count main...master` |
| 唯一真值 | `docs/00-canon/` + `docs/governance/` + 两张活跃任务图 + 唯一原型 + `docs/PROJECT_STATUS.html` | `check_governance` 唯一性检查 |
| 旧计划归档 | `IMPLEMENTATION_PLAN-ui-v2.md`、`RELEASE_UI_PLATFORM_V2.md` 已移入 `docs/archive/` | `git ls-files docs/archive` |
| 最终门禁 | `assembleDebug` PASS；JVM 122 / 0 失败；lint 0 error / 607 warnings；治理 23 PASS | `docs/audit/2026-12-02-final-convergence.md` |
| 边界 | 1:1 仍 0/14；真实 E2E 0 样本；`manifest.json` 未被 App 读取 | `ui-1to1-closeout-tasks.json`、`TRUTH.md` §6 |
| 边界 | 未改 `tasker-engine`；`SignalPage.kt` 仅因 `IncomingSignal` 上移改一处类型引用，无 UI 行为变化；5 个预置任务仍是 v1 | `git diff -- tasker-engine` 空；`git diff -- SignalPage.kt` |

## 0.3 2026-12-03 G1 收口与 G2 代码审计事实

| 项 | 值 | 证据 |
|---|---|---|
| G1 任务 | 004/005/006/007 全部 `done`；G1 Gate `PASS` | `workflow/ui-1to1-closeout-tasks.json`、`workflow/ui-1to1-closeout-state.json` |
| Sheet/Dialog | `ui/platform/pages` 与 `PlatformSubpageActivity` 已无 `MaterialAlertDialogBuilder`；模板详情、任务更多/删除、保留策略、Signal 测试、运行重试、服务重启、立即运行确认均走 `PlatformSheet` | `grep MaterialAlertDialogBuilder` 仅剩旧 `PlatformPageFragment` |
| 筛选/下拉 | `PlatformFilterRow` 统一任务/模板/日志 chips；`PlatformChoiceSheet` 统一设置保留策略单选；`PlatformPageKit.dropdown()` 不再用 Material popup | 三个页面源码 + `PlatformChoiceSheet.kt` |
| 动效 | `Motion` 7 类有调用点：pageIn / rowIn / press / livePulse / tabPageTransformer / sheetIn / installSubpageTransitions；时长读 `autotask_motion_*` token | `Motion.kt`、`PlatformTaskListSection.kt`、`PlatformMainActivity.kt`、`PlatformSubpageActivity.kt` |
| 图标 | 39/39 原型使用点映射；4 个底栏 app/design 逐字节一致；`check_icon_map.js` PASS | `design/final/icon-map.json`、`ICON_MAP.md`、命令输出 |
| 组件登记 | `component-registry.json` 15 个组件，12 PASS / 3 PARTIAL | 文件 |
| 任务行资源化 | `item_task_row.xml` 成为生产任务行；Paging 适配器按 viewType inflate；`itemAnimator` 为 `DefaultItemAnimator` | `PlatformTaskListSection.kt`、`item_task_row.xml` |
| 原型状态 | 14/14 页均可切 long；14×6 = 84/84 可切换 | `design/final/autotask-ui-final-v2.html`、`UI_STATE_MATRIX.md` |
| 三维口径 | 原型 100%；实际实现 79.3%（页面功能分均值）；1:1 51.3%；按 30/35/35 权重加权 75.7% | `prototype-manifest.json`、`UI_STATE_MATRIX.md`、`PROGRESS.md` |
| 构建 | `:app:assembleDebug` PASS（全量 6m36s，最终增量重打 49s） | 命令输出 |
| APK | 118,658,835 B；SHA256 `34459F7EB445E772205B57B99665B9A70F7CFFC9CF3EEEA5F219D5B4EF4DA8BD`；`arm64-v8a` + `x86_64` | `Get-FileHash`、APK zip |
| JVM | app 108 + engine 14 = 122，0 失败；2026-12-03 01:28 在 G2 代码改造后最终重跑 | `test-results` XML、命令输出 |
| Lint | `0 errors / 626 warnings`，BUILD SUCCESSFUL（2026-12-03 01:35，5m40s） | `app/build/reports/lint-results-debug.txt` |
| 图状态 | UI 1:1 7 done / 6 doing / 9 todo；G1 PASS / G2 DOING；1:1 逐页仍 0/14 | `ui-1to1-closeout-state.json` |
| 设备 | `emulator-5554`（x86_64 / Android 16 / 390×844dp / 暗色）间歇可用；已取 templates / tasks / tools / inbox / logs 五页；详情、编辑器、运行详情、设置类子页未取；1:1 仍 0/14 | `docs/audit/2026-12-03-g2-device-verification.md`、`docs/audit/evidence/1to1/g2-2026-12-03/390/` |



| 项 | 值 | 证据 |
|---|---|---|
| 仓库 | `<repo>`（本机路径不入库） | 本机路径 |
| 当前分支 | `main` | `git branch --show-current` |
| 最近交付提交 | `b35c606`（G2 设备证据）；代码收口 `59d176f`；精确 HEAD 以 `git log -1` 为准 | `git log -2` |
| tag | `pre-seal-2026-11-29` / `fusion-v2.1.0` / `g4-pass-2026-11-30` / `g5-pass-2026-11-30` / `delivery-2026-12-01` / `v2.2.0-ui-freeze` / `v2.2.1-delivery` / `consolidation-2026-12-02` | `git tag` |
| 版本 | `2.1.0-fusion` / `versionCode 19` | `app/build.gradle` |
| minSdk / targetSdk / compileSdk | 24 / 36 / 36 | `app/build.gradle` / root `build.gradle` |
| ABI | release `arm64-v8a`；debug `arm64-v8a` + `x86_64` | `app/build.gradle` / APK zip |
| 验证设备 | `emulator-5554`，390×844 dp override（1170×2532 / 480 dpi），x86_64 | `adb shell wm size` / `wm density` |
| JDK | 17 | `build.gradle` / README |
| UI 栈 | Android Views + AppCompat + Material 1.10.0 + DataBinding + ViewPager2 + Fragment | `app/build.gradle` |
| Compose | 未引入 | `app/build.gradle` |


## 4. 本轮验证

> 以下为历史验收记录；`ui-platform-v2`、`repo-hygiene`、v1、设计 zip、`MANIFEST.json` 等文件已从工作树移除，仅能通过 git 历史追溯，不再作为当前事实源。

| 命令 | 结果 | 备注 |
|---|---|---|
| `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :tasker-engine:test --rerun-tasks` | PASS（2026-11-28，6m55s，283 tasks executed） | 强制重跑；APK 生成；无编译失败 |
| JVM 用例 | PASS（42 个，0 失败，0 跳过） | 历史基线；app 28 + engine 14 |
| JVM 用例（027 后） | PASS（47 个，0 失败，0 跳过） | app 33 + engine 14；新增 5 条数据契约/映射用例 |
| JVM 用例（025 任务页后） | PASS（48 个，0 失败，0 跳过） | app 34 + engine 14；新增运行模式路由用例 |
| `.\gradlew.bat clean` | PASS（2026-11-28，59s） | build 目录 499.7MB → 0.14MB |
| `.\gradlew.bat :app:assembleDebug` | PASS（2026-11-28，3m53s，226 tasks） | clean 后重建；`app-debug.apk` 45.4MB |
| `.\gradlew.bat :app:assembleDebug`（端口硬编码清理后） | PASS（2026-11-28，3m31s，226 tasks） | `SignalPlatformDialog` hint 改用 `AppConfig` |
| `.\gradlew.bat clean`（最终） | PASS（2026-11-28，49s） | 最终 build 目录 0.14MB；工作区不留 APK |
| `.\gradlew.bat :app:assembleDebug`（G0 新壳） | PASS（2026-11-28，2m23s，226 tasks） | EntryRouter / PlatformMainActivity / 4 tab 壳资源编译通过 |
| `.\gradlew.bat :app:assembleDebug`（027 数据契约后） | PASS（2026-11-28，2m48s，235 tasks） | APK 49,267,670 bytes；含 PlatformUiState / 7 Repository / 工具页状态摘要 |
| `.\gradlew.bat :app:compileDebugKotlin`（025 命令层） | PASS（2026-11-28，1m30s，156 tasks） | `TaskCommandController` 与旧壳委托编译通过 |
| `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test :app:assembleDebug`（025 命令层） | PASS（2026-11-28，1m40s，283 tasks） | 47 JVM，0 失败；APK 49,270,322 bytes |
| `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test :app:assembleDebug`（025 任务页 + 模板页） | PASS（2026-11-28，1m31s，283 tasks） | 48 JVM，0 失败；APK 49,282,890 bytes，2026-11-28 10:57:25 |
| `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test :app:assembleDebug`（G0 收口） | PASS（2026-11-28，2m51s） | 49 JVM（app 35 + engine 14），0 失败；APK 49,283,286 bytes，2026-11-28 12:06:45；SHA256 `ED48DE01D7EEAF160B74991993370393B3CA8216E1FD6706B1998BE72581061B` |
| `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test :app:assembleDebug`（G1 003） | PASS（2026-11-28，1m29s，283 tasks） | 50 JVM（app 36 + engine 14），0 失败；APK 49,294,384 bytes，SHA256 `1EE753FFDB8FC34F2E3261367EE94BB03666B67927F0DC91968575FA72CE1AA1` |
| `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test :app:assembleDebug`（G1 026） | PASS（2026-11-28，2m25s，283 tasks） | 实际 37 JVM（app 9 + engine 28），0 失败；APK 49,321,548 bytes，SHA256 `2114E2459ABE43D6C05A8DF8B5E3924F67FD9EA66DB0BF310D31825BB3952803` |
| `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test :app:assembleDebug`（G1 017） | PASS（2026-11-28） | 65 JVM（app 37 + engine 28），0 失败；APK 49,327,863 bytes，SHA256 `0FF60554E3864969FBBA1961323FF90B3EC8114ED8107D282D59109F1195DE36`；四道门禁 PASS |
| `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test :app:assembleDebug`（G1 主题收口） | PASS（2026-11-28） | 65 JVM（app 37 + engine 28），0 失败；APK 49,327,919 bytes，SHA256 `160275F07826DA70A1D7A2DADAAE6905E2AB21916F45EB3F102D16354DCC8F89`；四道门禁 PASS；任务图 validator 30 tasks / 0 重复 / 0 缺失 / 无环 |
| 系统 `cmd uimode night yes/no`（G1 主题收口） | PASS（2026-11-28，`emulator-5554`） | 设计页窗口 `8a4a4b8`、主壳窗口 `2f1378d` 切换前后不变；设计页滚动位置保留；主壳任务页滚动位置恢复；截图 `g1-theme-final-light-bottom.png` / `g1-theme-final-dark-bottom.png`、`g1-theme-main-tasks-light.png` / `g1-theme-main-after-return.png` |
| 新壳 G1 026 深链运行时（`emulator-5554`） | PASS（2026-11-28） | `autotask://inbox` / `autotask://tasks/2a7be13` / `autotask://run/nonexistent-trace` 均 COLD 启动到目标子页；非法 run id 显示“找不到这次运行”，不崩溃 |
| 新壳 G1 026 路由运行时（`emulator-5554`） | PASS（2026-11-28） | HOME/TASKS/DETAIL/EDITOR/TEMPLATES/TOOLS/INBOX/LOGS/RUN/SETTINGS/PERMISSIONS/SIGNAL/LLM/SYSTEM 全部可达；10 子页隐藏底栏；任务卡整卡进详情与三按钮布局已复核；亮/暗截图存 `build/ui-evidence/g1-*-026*.png` |
| 新壳运行时验收（`emulator-5554`） | PASS（2026-11-28） | 旧壳 5 tab / 新壳 4 tab；任务页 9 条；启停、分享、删除、导入、导出、回滚均实际操作 |
| 新壳 G1 子页运行时（`emulator-5554`） | PASS（2026-11-28） | A11Y→权限、ENGINE→工具 tab、SIGNAL→SignalHub、QUEUE→收件箱；三子页隐藏底栏，返回回平台壳；亮/暗截图 `build/ui-evidence/g1-*.png` |
| 新壳导入/导出运行时 | PASS（2026-11-28） | 导出 `autotask-1795838981290.xtsks` 5,884 bytes；重复导入 0 个新增；删除 1 条后从归档恢复至 9 条 |
| `adb shell ls /sdcard/Android/data/top.xjunz.tasker/files/xtsk` | PASS（2026-11-28） | 9 个 `.xtsk`，无 `.brk`；最终任务数恢复 9 |
| `AT-UI-005` 任务库运行时（`emulator-5554`） | PASS（2026-11-29） | 真实 9 任务/2 分组、200ms 搜索、筛选计数、批量启停/删除确认均可用（`g2-005-real9-after-paging.png`）；48 条 `g2-005-tasks48.png`、220 条 `g2-005-tasks220.png` |
| `AT-UI-005` Paging3（`emulator-5554`） | PASS（2026-11-29） | `paging-runtime-ktx:3.2.1` + `recyclerview:1.3.2`；`>200` 条走 `PagingSource(pageSize=14)` + `PagingDataAdapter`；首屏 `220 TASKS · 6 GROUPS`、`已分页加载 28`（`g2-005-paging-first.png`）；滚动后头部不动、列表到 `示例任务 66–96`、`已分页加载 56`（`g2-005-paging-scrolled.png`）；logcat `PlatformTasksPaging: load page=0 rows=0..14 / page=1 14..28 / page=2 28..42 / page=3 42..56 of 226` |
| G2 收口构建（2026-11-29） | PASS | `:app:testDebugUnitTest :tasker-engine:test :app:assembleDebug` BUILD SUCCESSFUL；51 个唯一 JVM（app 37 + engine 14）0 失败；APK 52,442,874 bytes；四道门禁 + workflow validator PASS |
| `AT-UI-006` 任务详情运行时（`emulator-5554`） | PASS（2026-11-29） | 真实任务 `BN-页面临测(手动)` 详情亮色首屏/底部 `g2-006-detail-light-top.png` / `g2-006-detail-light-bottom.png`；暗色首屏 `g2-006-detail-dark-top.png`；状态、元数据、触发方式、执行流程、底部操作均由真实 `PlatformUiState` / `TaskStorage` 渲染，无写死 |
| `AT-UI-007` 流程编辑器保存往返（`emulator-5554`） | PASS（2026-11-29） | 真实 183 applet 流程弹窗；节点 `BN_PROBE_OK` 改为 `BN_PROBE_OKX` 后点保存，页面返回“任务详情”，更新时间变为 `11-29 05:27:58`（`g2-007-save-roundtrip-detail.png`）；修复旧 checksum 文件删除、`TaskStorage` 替换与路由回详情，失败不再假报“已保存” |
| `AT-UI-004` 工作台运行时（`emulator-5554`） | PASS（2026-11-29） | running fixture 计时 `00:19 → 00:46`（`g2-004-running-A.png` / `g2-004-running-B.png`）；亮色 empty/idle/error `g2-004-empty.png` / `g2-004-idle.png` / `g2-004-error.png`；暗色 error `g2-004-error-dark.png`；工作台七块内容齐全 |
| `AT-UI-004/006/007` G2 收口构建 | PASS（2026-11-29） | `:app:testDebugUnitTest :tasker-engine:test :app:assembleDebug` BUILD SUCCESSFUL；APK 49,399,538 bytes，SHA256 `D944E0DF3C819D1571C4F2A29C6933DF770F3F9452910B91BADD6701AA8F6939`；四道门禁 PASS |
| `AT-UI-008` 模板包与导入（`emulator-5554`） | PASS（2026-11-29） | PK-01/02/03 + 事件合约第 3 包红色高风险；包详情 sheet、冲突三策略默认保留两者；PK-01 IMPORT 后任务文件 9 → 13，工作台计数 13；证据 `g3-008-templates.png` / `g3-008-templates-sheet.png` / `g3-008-import-result.png` |
| `AT-UI-009` 工具与服务卡 | PASS（2026-11-29） | UPTIME/QUEUE/TODAY、RUNNING/DEGRADED/STOPPED、6 工具 + 4 平台服务、重启确认；`ServiceState` 增加 `startTimestamp/uptimeMs`；证据 `g3-009-tools.png` |
| `AT-UI-010` 收件箱逐条确认/撤销 | PASS（2026-11-29） | HIGH RISK / SENSITIVE 分组、逐条 checkbox 无全选、5s 撤销窗口、TTL、金额“不是模拟金额”；`InboxConfirmController` 延迟提交状态机；空态 `g3-010-inbox.png`；7 条 JVM 覆盖选择/撤销/过期 |
| `AT-UI-011` 运行日志 | PASS（2026-11-29） | 保留说明、5 筛选带计数、首屏 14 行、加载更多、空/错态主动作；证据 `g3-011-logs.png` |
| `AT-UI-012` 运行详情与快照回放 | PASS（2026-11-29） | 结果卡、按真实步数时间线（失败步红底）、Trace ID 复制、快照占位、失败步重试确认生成新记录；证据 `g3-012-run.png`（无运行记录态） |
| `AT-UI-013` 平台设置 | PASS（2026-11-29） | 主题三态 / 密度 / 动效即时生效、运行与服务、数据与记录（SAF 导入导出）、关于、回滚；亮暗切换同一 `ActivityRecord`；`g3-013-settings.png`（暗）/ `g3-013-settings-light.png`（亮） |
| `AT-UI-014` 权限与自启动 | PASS（2026-11-29） | 4 项「用途/拒绝影响/操作」、顶部单一待处理横幅、重新检测、不责备文案；`g3-014-permissions.png` |
| `AT-UI-015` SignalHub 页 | PASS（2026-11-29） | endpoint 复制/发送测试、token 掩码 + 二次确认复制、开关、最近 10 条、安全边界；测试信号只入队不触发下单；`g3-015-signal.png` |
| `AT-UI-016` LLM 动作页 | PASS（2026-11-29） | Provider/Model/Endpoint/Key（掩码）、真实 `LlmClient.chat` 测试连接、保存校验、隐私边界、2 applet 用法；`g3-016-llm.png` |
| G3 收口构建（2026-11-29） | PASS | `:app:testDebugUnitTest :tasker-engine:test :app:assembleDebug` BUILD SUCCESSFUL；63 个唯一 JVM（app 49 + engine 14），77 次执行，0 失败；APK 48,497,987 bytes；四道门禁 + workflow validator PASS；`git diff tasker-engine` 为空 |
| 封板后复跑（2026-11-30） | PASS | `:app:testDebugUnitTest :tasker-engine:test` BUILD SUCCESSFUL（232 tasks up-to-date，代码未变）；`check_presets` / `check_repo` / `check_repo_hygiene`（TRACKED 996）/ workflow validator 全 PASS |
| RSI round-1（2026-11-30） | build PASS / test PASS / lint FAIL | `workflow/rsi.ps1 -Round 1`：assembleDebug 6m9s、test 32s、lint 4 error（`InboxConfirmController:124` removeLast API35 等）、scorecard 0.00 |
| RSI round-2（2026-11-30） | PASS | `workflow/rsi.ps1 -Round 2`：assembleDebug 30s、test 27s（app 50 用例含新增上限回归）、lint 0 error（128s）、四门禁 PASS、scorecard 0.32 |
| `AT-UI-018` 主题 QA（2026-11-30） | PASS | `tools/audit/capture-theme.ps1`：14 路由 × 亮/暗 = 28 张当前构建截图，前台校验全 PASS（`docs/audit/evidence/theme/`、`theme-log.csv`）；`tools/audit/check-contrast.js`：14 组对比全 PASS（正文 6.47–10.51:1、标题 14.8–18:1，`theme/contrast.csv`）；`grep "#[0-9A-Fa-f]{6}"` 平台代码 0 命中；真实任务详情 id `2a7be13` 详情/编辑器亮暗 E3 已取 |
| 交付收口构建（2026-11-30） | PASS | `:app:assembleDebug :app:testDebugUnitTest :tasker-engine:test` BUILD SUCCESSFUL；app 67 + engine 14（×2）0 失败；lint 0；connected 5/0；APK 50,351,903 bytes SHA256 28E7CB5E…；四门禁 + validator(33/0/0) PASS |
| 任务/Gate 收口（2026-11-30） | PASS | `ui-platform-v2-tasks.json` 33/33 done 0 todo；`ui-platform-v2.yaml` G0–G5 status PASS；tag `g4-pass-2026-11-30` `g5-pass-2026-11-30` |
| 回滚（2026-11-30） | PASS | `UI_PLATFORM_V2_DEFAULT=false` 新装进旧 `MainActivity`（evidence/release/old-shell-fresh-install.png）；About/设置可切回新壳 |
| 设计包（2026-11-30） | PASS | `design/final/autotask-ui-kit.zip` 73 entries SHA256 559db7b2…；`MANIFEST.json` 逐文件校验；解压 73 文件一致 |
| V03/V04 复验构建（2026-12-02） | PASS | `:app:assembleDebug` BUILD SUCCESSFUL；APK 53,605,239 bytes，SHA256 `666A53DEBAC1FC674C68EDFD32F9E0C9329699EE2B3F3E00BF61919497D9316A`；`emulator-5558` 新建 `V03Loop` 保存成功并进入详情；隐私正文首次/旋转可见 |
| `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test`（G0） | PASS（2026-11-28，1m08s） | 42 个 JVM 用例（app 28 + engine 14），0 失败 |
| `.\gradlew.bat :app:testDebugUnitTest`（027 数据契约） | PASS（2026-11-28，1m14s） | app 33 个用例，0 失败；新增 Repository 映射 / 运行快照 / TTL / 状态计数 / 模板可用性 |
| `grep mock/fake`（`ui/platform`） | PASS | 仅命中注释“不引入 mock 行”，无 mock 数据源 |
| `node tools/check_presets.js app/src/main/assets/presets.xtsks` | PASS（2026-11-28） | 5 个预置任务不变量全过 |
| `node tools/check_repo.js` | PASS（2026-11-28） | 修正 TRUTH 中的本地绝对路径后通过 |
| `node tools/check_repo_hygiene.js` | PASS（2026-11-28） | `TRACKED: 792`；0 fail；目录收敛后复跑通过 |
| `.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-platform-v2-tasks.json` | PASS（2026-11-28） | 30 tasks；0 duplicate / 0 missing dependency / 0 cycle |
| `git diff --stat -- tasker-engine` | PASS（空输出） | G0 未改引擎模块 |

| 2026-12-01 收口构建 | PASS | `:app:testDebugUnitTest :tasker-engine:test` BUILD SUCCESSFUL（5m05s）；app 91 + engine 14 = 105 唯一，0 失败 |
| 2026-12-01 Lint | PASS | `:app:lintDebug` BUILD SUCCESSFUL（5m16s）；`0 errors, 609 warnings` |
| 2026-12-01 APK | PASS | `app-debug.apk` 53,605,239 B；SHA256 `A6D6E26173A52F8B7E668776BE7A5BF29CD925C0A4D676DCEA356CF38FD260C4` |
| 2026-12-01 门禁 | PASS | `check_presets` ALL INVARIANTS PASS；`check_repo` ALL CHECKS PASS（TRACKED 1223）；`check_repo_hygiene` PASS；workflow validator 33 tasks / 0 duplicate / 0 missing / 0 cycle |
| 2026-12-01 交叉矩阵 | 48 PASS / 42 ENV-BLOCKED / 0 FAIL | 90 条；新增 21 条因 `com.ln28.platformcore_server_app` 抢前台标 ENV-BLOCKED，`cross-matrix-notes.md` |
| 2026-12-01 真机/模拟器 | PARTIAL | `emulator-5554` x86_64；SignalHub 当前构建亮色可绘制（`ui-states/signal-light-390.png`）；无 arm64 真机，D01/D02/D03 未关闭 |
| 2026-12-01 评分 | 4.03 / 5.00 | `scorecard.csv` 85 格；signal/llm 功能/交互 E2，健壮/维护补测试 |
| 2026-12-01 交付 APK | PASS | `build/release/autotask-2.2.1-debug.apk` 53,605,239 B；SHA256 `A6D6E26173A52F8B7E668776BE7A5BF29CD925C0A4D676DCEA356CF38FD260C4` |
| 2026-12-01 交付 tag | PASS | `delivery-2026-12-01` → `ece5f52`；bundle `docs/exports/autotask-delivery-2026-12-01.bundle` 为 complete history，SHA256 见同目录 `.sha256` |
| 2026-12-01 设计包 | PASS | `design/final/autotask-ui-kit.zip` 80 entries；SHA256 `c3ee94479c8aac8e1669fd69c332f8ba26a407e72126b4f7653342a73dcd1b19`；解压 80 文件与 MANIFEST 一致 |

> 构建回填后，必须把“待回填”替换为 `PASS` / `FAIL` 与时间；不得保留占位。

## 5. 当前 Git 状态（2026-12-01 收口）

- 分支 `main`；封板基线 tag `pre-seal-2026-11-29` → `d7e5211`。
- 2026-12-01 已提交（按顺序）：`f3c814e` D04 → `235aaf3` D05/D06 → `dfdc637` D07 → `9c4490e` D10/D11 → `5a5a36a` D12/D13/D14 → `119c872` D24/D25 → `70cea64` D02 → `801a77b` D08 → `3b2ed06` D15/D16/D20/D23 → `a497ca0` 交叉矩阵/CI/QA 证据 → `5379a7f` 审计/评分/11 段链路 → `ece5f52` 交付基线 tag `delivery-2026-12-01`；之后为 canon 回填提交（蓝图 `cb92e99` 起）。
- 回滚：禁止对未推送历史 `reset --hard`；单次撤销用 `git revert <sha>`。
- 交付归档：`build/release/autotask-2.2.1-debug.apk`、`docs/exports/autotask-delivery-2026-12-01.bundle`（完整历史，sidecar 记 SHA256）。
- 远端：`origin` 已切换为 `ssh://git@ssh.github.com:443/28Ln/AutoTask.git`；2026-12-02 已推送 `main` 与 tag，旧“无写权限”结论仅适用于 2026-12-01 的 `xjunz/AutoTask` 远端。

