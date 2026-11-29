# AutoTask UI — G3 模板/服务/风险进度报告

> 生成物：由 canon（`docs/00-canon/PROGRESS.md`）派生，不作为事实源，请勿手改。
> 口径：AI-native，只按任务 / Gate / 证据计数；不写工时、不写日期排期。
> 生成时间：2026-11-29（分支 `main`，基于 G2 PASS；封板后为 `docs/exports/` 最新一份 UI 进度报告）

## 1. 结论

- **任务：21/30 done，0 doing，9 todo，0 blocked（70.0%）。**
- **Gate：4/6 PASS（G0 / G1 / G2 / G3）**；G4 READY，G5 未开始。
- 本轮完成 G3 全部 9 个任务（`AT-UI-008`…`016`），每页都有真机证据或 JVM 覆盖。
- 构建 / **63 个唯一 JVM（app 49 + engine 14，共 77 次执行，0 失败）** / 四道门禁 / workflow validator 全 PASS；`tasker-engine` diff 为空。

## 2. Gate 状态

| Gate | 状态 | 任务 | 证据 |
|---|---|---|---|
| G0 基线/架构/数据契约 | PASS | 000/001/002/025/027 | canon TRUTH |
| G1 壳/设计系统 | PASS | 003/017/026 | canon TRUTH |
| G2 核心任务流 | PASS | 004/005/006/007 | canon PROGRESS（G2 段） |
| **G3 模板/服务/风险** | **PASS** | 008–016 | 本报告 §3 |
| G4 硬化 | READY | 018–022/028 | — |
| G5 发布 | 未开始 | 023/024/029 | — |

## 3. 逐任务完成与证据

### AT-UI-008 模板包与导入（REAL 端到端）
- 新增 `ui/platform/pages/TemplatesPage.kt`：PK-01/02/03、事件合约第 3 包红色高风险卡、筛选计数、包详情 sheet、冲突三策略（默认保留两者）、内置 `.xtsks` 安装 + 从文件导入、最近导入。
- 新增 `task/import/TaskImporter.kt`：`plan`（纯函数）、`apply`（按冲突落盘）、`duplicateWithTitle`（改名重算 checksum）、`uniqueImportTitle`。
- `TemplateRepository` 升级为 PK 编码 + `assetFile` + `installable`。
- **真机验证**：PK-01 IMPORT → `.xtsk` 文件 9 → 13，工作台“13 个任务”。
- 证据：`g3-008-templates.png`、`g3-008-templates-sheet.png`、`g3-008-import-result.png`。

### AT-UI-009 工具与服务卡（REAL）
- 新增 `ToolsPage.kt`：服务卡 UPTIME/QUEUE/TODAY + RUNNING/DEGRADED/STOPPED、6 工具、4 平台服务、设计资源、数据运维、重启确认。
- `ServiceState` 增加 `startTimestamp/uptimeMs`（真实 `serviceController.startTimestamp`）。
- 证据：`g3-009-tools.png`（STOPPED 卡、UPTIME —、QUEUE/TODAY 0、6 TOOLS、4 SERVICES）。

### AT-UI-010 收件箱（REAL 空态 + 状态机单测）
- 新增 `InboxPage.kt` + `ui/platform/inbox/InboxConfirmController.kt`（延迟提交：撤销窗口内不执行、逐条、过期不可执行）。
- 证据：`g3-010-inbox.png`（空态 + 5 分钟保留 + 最近处理）；`InboxConfirmControllerTest` 7 条用例（逐条、过期、撤销窗口、提交时机、撤销后重置、处理记录顺序）。

### AT-UI-011 运行日志（REAL）
- 新增 `LogsPage.kt`：保留说明、5 筛选带计数、首屏 14、加载更多、空/错态主动作。
- 证据：`g3-011-logs.png`（0 条空态 + 去任务库）。

### AT-UI-012 运行详情（REAL 无运行态）
- 新增 `RunPage.kt`：结果卡、按真实步数时间线（失败步红底）、Trace ID 复制、快照占位、失败步重试确认（新运行不覆盖）。
- 证据：`g3-012-run.png`（“找不到这次运行”态 + 运行日志入口）。

### AT-UI-013 平台设置（REAL，含亮/暗切换）
- 新增 `SettingsPage.kt`：主题三态 / 密度 / 动效即时生效、运行与服务、数据与记录、关于、回滚。
- 新增 `Preferences.uiDensityCompact/uiMotionEnabled/logRetentionDays/snapshotRetentionDays`。
- **真机**：切“亮色”同一 `ActivityRecord{185987413}`（未重启），暗/亮两态截图。
- 证据：`g3-013-settings.png`（暗）、`g3-013-settings-light.png`（亮）。

### AT-UI-014 权限与自启动（REAL）
- 新增 `PermissionsPage.kt`：4 项「用途/拒绝影响/操作」、顶部单一待处理横幅、重新检测、不责备文案。
- 证据：`g3-014-permissions.png`（通知权限横幅 + 无障碍 PENDING / 通知 OK / 电池 PENDING / Shizuku OPTIONAL）。

### AT-UI-015 SignalHub（REAL）
- 新增 `SignalPage.kt`：endpoint 复制/发送测试、token 掩码+二次确认复制、开关、最近 10 条、安全边界、接口。
- `SignalState` 增加 `recent`（`SignalRow`/`SignalStatus`）；risk `SignalHub` 增加只读 `recentRecords()`。
- 测试信号经 `SignalHub.onSignal(signal=TEST)` 只入队；binance 组在 confirmRequired 时仅排队，**不触发真实下单**。
- 证据：`g3-015-signal.png`（banner、LOCAL ENDPOINT、BEARER TOKEN 掩码、STOPPED 开关、最近信号空、安全边界、接口）。

### AT-UI-016 LLM 动作（REAL）
- 新增 `LlmPage.kt`：Provider/Model/Endpoint/Key（掩码）、测试连接（真实 `LlmClient.chat`）、保存校验、隐私边界、2 applet 用法、编辑器入口。
- 证据：`g3-016-llm.png`（Provider 分段、`qwen2.5vl:7b`、endpoint、Key 掩码、测试/保存、隐私边界、2 APPLETS）。

## 4. 关键命令与结果（本轮实测）

| 命令 | 结果 |
|---|---|
| `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test :app:assembleDebug` | **PASS** |
| app JVM | **49**（原 37 + 12 新用例），0 失败；engine 14 |
| `node tools/check_presets.js app/src/main/assets/presets.xtsks` | ALL INVARIANTS PASS |
| `node tools/check_repo.js` | ALL CHECKS PASS |
| `node tools/check_repo_hygiene.js` | RESULT: PASS |
| `.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-platform-v2-tasks.json` | 30 tasks / 0 dup / 0 missing / 无环 |
| `git diff --stat -- tasker-engine` | 空（未改引擎） |
| APK | `app/build/outputs/apk/debug/app-debug.apk` 52,442,874 bytes |

## 5. REAL 与 SIMULATED 清单

- **REAL**：008 模板页/包 sheet/导入后 13 任务；009 工具页；010 收件箱空态；011 日志；012 运行无态；013 暗/亮设置；014 权限；015 SignalHub；016 LLM。
- **SIMULATED**：无。收件箱的“有 2 条待确认并逐条确认/撤销”需要真实信号队列，按安全边界不伪造真实信号；其交互由 `InboxConfirmControllerTest`（7 条 JVM）覆盖，而非伪造 UI 数据。

## 6. Residual risks（非阻塞）

1. **收件箱有数据态未在真机截图**：需要真实信号进入 confirmRequired 队列；已用状态机单测覆盖逐条/撤销/TTL，且本页不绕过风控执行。
2. **AT-UI-012 运行详情仅在“无运行”态截图**：真实 running run 需要可靠信号触发（环境限制），失败步时间线逻辑由真实 `RunItem` 步数驱动，未伪造。
3. **`emulator-5554` 上 `cn.ln28.eventcontract` / `com.ln28.*` 测试台会抢占前台**，长序列截图需 reclaim；本轮关键页均已取到。
4. G4/G5（9 个任务）未开始；G4 需 14×2 截图与性能/无障碍验证。

## 7. 回滚

`Preferences.uiPlatformV2=false` → 旧 5 tab `MainActivity`；新壳默认关闭，旧壳完整保留。

## 8. 本轮新增/修改文件摘要

新增：
- `ui/platform/pages/PlatformPageKit.kt`、`PlatformPageHost.kt`、`PageBound.kt`
- `ui/platform/pages/TemplatesPage.kt`、`ToolsPage.kt`、`InboxPage.kt`、`LogsPage.kt`、`RunPage.kt`、`SettingsPage.kt`、`PermissionsPage.kt`、`SignalPage.kt`、`LlmPage.kt`
- `ui/platform/inbox/InboxConfirmController.kt`
- `task/import/TaskImporter.kt`
- 测试：`InboxConfirmControllerTest.kt`、`TaskImporterTest.kt`

修改：
- `PlatformSubpageActivity.kt`（7 子页接 G3 页面 + 宿主 + 导入/导出/主题外观）
- `PlatformPageFragment.kt`（模板/工具 tab 接新页 + 宿主）
- `data/TemplateRepository.kt`、`data/ServiceRepository.kt`、`data/SignalRepository.kt`
- `Preferences.kt`（密度/动效/保留期）
- `task/risk/SignalHub.kt`（只读 `recentRecords`，无执行语义改动）
- `res/values/strings_autotask.xml`（G3 文案）
- `docs/00-canon/PROGRESS.md`、`workflow/ui-platform-v2-tasks.json`
