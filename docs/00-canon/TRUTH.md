# AutoTask Truth

> 📌 **当前显示值以 `docs/board-data/*.json` 为准，来源与复核见 [`docs/board/SOURCE-OF-TRUTH.md`](../board/SOURCE-OF-TRUTH.md)。** 本文件是 canon 事实记录，文中带日期的快照（如 §0 的 2026-12-06 指标、2026-12-03 标准判定）均为历史记录；看板对外数字不得直接引用本文件旧值。

> 只写**已验证**的事实。推断、计划、评分、愿景一律不写在这里。
> 最后验证：2026-12-05（TASK-0004：tasks normal + tasks48、tasks empty + 0-tasks @390×844 dark 两对 UI IR gate PASS；comparable=true / geometry=0 / missing=0 / touch=0；text WARN 不阻断；AT-1TO1-009 仍 doing；1:1 仍 0/14）。
> 当前 HEAD 以 `git log -1` 为准；tag `consolidation-2026-12-02` 指向 `593220e`。

## 0. 历史快照（2026-12-06；当前显示值见 docs/board-data/*.json 与 docs/board/SOURCE-OF-TRUTH.md）

| 项 | 值 | 证据 | 等级 |
|---|---|---|---|
| 根审计 | R1 完成（`7f948a6`）；R2 完成，结果 FAIL（`d54d615`）；R3 完成；R4 完成（冷启动 PASS） | `docs/audit/2026-12-03-r1-freeze-inventory.md`、`docs/audit/2026-12-03-r2-adversarial-audit.md` | E1 |
| 当前阶段 | 仓库收口 C0–C5 PASS；UI G0 PASS / G1 DOING / G2 DOING / G2.5 PASS；R4 完成，011/012 可恢复 | `workflow/ui-1to1-closeout-state.json` | E0 |
| 任务图 | repo 14/14；UI 3 done / 10 doing / 9 todo / 0 blocked | 两张 `workflow/*-tasks.json` | E0 |
| 14 页 1:1 | **0/14 达标**；均值 51.3%；页面功能 79.3%；加权 75.7%；生产状态证据 13/84；真实 E2E 0 | `workflow/metrics.json`、1:1 审计、设备证据 | E1 |
| UI IR G2.5 | home empty P4b：`comparable=true`；missing=0 / geometry=0 / touch=0；check-ui-contract 19 PASS / 2 WARN / 0 FAIL；textMismatch=2 非阻断；gate **PASS**，仅覆盖 empty 390 dark | `EVIDENCE/2026-12-04/task-0003/REPORT.md` §9 | E1 |
| UI IR G2.5 tasks | tasks normal + tasks48：`comparable=true`；missing=0 / geometry=0 / touch=0；check-ui-contract 21 PASS / 2 WARN / 0 FAIL；textMismatch=6（fixture 内容）非阻断；tasks empty + 0-tasks：missing=0 / geometry=0 / touch=0；textMismatch=4（提取口径/chip 横向滚动）非阻断；两对 gate **PASS**，仅覆盖 390 dark | `EVIDENCE/2026-12-05/task-0004/REPORT.md` | E1 |
| 构建 | `assembleDebug` PASS；APK 118,661,491 B；SHA256 `F9C6B40C190441025C85166C8B79304D45D521BD3209EDD02B52DD8DCA48F60D`；arm64-v8a + x86_64 | 命令输出、APK zip | E0 |
| JVM | 129 唯一（app 117 + engine 12），0 失败、0 跳过 | `app/build/test-results/`、`tasker-engine/build/test-results/` | E0 |
| Lint | 0 error / 626 warnings，BUILD SUCCESSFUL | `app/build/reports/lint-results-debug.txt` | E0 |
| 治理 | `check_governance` 23/23 PASS；标准判定 **PARTIAL**（29 PASS / 22 PARTIAL / 2 FAIL / 1 BLOCKED，2026-12-03 历史快照；当前治理分 56.4 与四子项见 `docs/board-data/governance.json`） | 命令输出、`docs/governance/GAP-ANALYSIS.md` | E0/E1 |
| 数据链 | `workflow/metrics.json` 为 workflow 机器指标历史快照（as_of 2026-12-06，已标 status=historical/superseded_by）；对外显示唯一数据源是 `docs/board-data/*.json`；`progress-state`、`PROGRESS` 自动块、看板、CSV 都是派生视图 | `tools/progress.js`、`tools/check_freshness.js` | E0 |
| 证据分级 | E0 命令/构建输出（APK、lint、test-results，不入库）；E1 入库证据 24/24；E2 本地未入库截图约 400；E3 合成数据（debug fixture 等） | `workflow/ui-1to1-closeout-state.json`、R1 盘点 | E1 |
| 根目录 | 11 个受控入口 + 8 个本地忽略项；R3 起 `check_root_whitelist.js` 拒绝根级杂物 | `git ls-files`、命令输出 | E0 |
| 仓库规模 | 以 `git ls-files` 实时为准；R2 提交时 1284 | `git ls-files` | E0 |
| 债务 | D01/D02/D03 为 arm64 真机业务阻塞；D20/D22/D23/D26/D29 开放；D17/D18 已关闭 | `docs/00-canon/LEDGER.md` | E1 |
| 不能写 | G2 已过、1:1 已交付、真实 E2E 已跑、标准已完成 | 本表 | E1 |
| 历史 | 旧 §0–0.3、§3 历史计数、§4 验证表、§5 旧 Git 状态已移入 `docs/archive/TRUTH-history-2026-12.md` | 归档文件 | E1 |

## 1. 运行环境与版本

| 项 | 值 |
|---|---|
| 仓库 | `<repo>`（本机路径不入库） |
| 当前分支 | `main` |
| 最近提交 | `8c11463`；精确 HEAD 以 `git log -1` 为准 |
| tag | `consolidation-2026-12-02` → `593220e`；历史 tag 见 `git tag` |
| 版本 | `2.1.0-fusion` / `versionCode 19` |
| minSdk / targetSdk / compileSdk | 24 / 36 / 36 |
| ABI | release `arm64-v8a`；debug `arm64-v8a` + `x86_64` |
| 验证设备 | `emulator-5554`，390×844 dp（1170×2532 / 480 dpi），x86_64 |
| JDK | 17 |
| UI 栈 | Android Views + AppCompat + Material 1.10.0 + DataBinding + ViewPager2 + Fragment |
| Compose | 未引入 |

## 2. 模块事实

`settings.gradle` 当前包含：

```text
:app
:hidden-apis
:ui-automator
:tasker-engine
:shared-library
:coroutine-ui-automator
:assists
:assists-log
:assists-mp
:assists-opcv
```

入口与 UI：

- 启动入口为 `EntryRouterActivity`：`Preferences.uiPlatformV2=false` → 旧 `MainActivity`；`true` → `PlatformMainActivity`。
- 外部 `.xtsk/.xtsks` VIEW Intent 仍路由到旧 `MainActivity`，避免新壳在 G0 阶段吞掉导入路径。
- `MainActivity` 仍为 5 tab：已启用 / 常驻 / 单次 / 智能中心 / 更多（`AboutFragment`）。
- `MainActivity` 的 `FragmentStateAdapter.getItemCount() = 5`；`bottomItemIds` 仅 4 个。
- `activity_main.xml`：CoordinatorLayout + ViewPager2 + AppBarLayout + ExtendedFAB + BottomNavigationView。
- `PlatformMainActivity` 是 4 tab G1 壳：工作台 / 任务 / 模板 / 工具；布局 `activity_autotask_shell.xml`，菜单 `menu_autotask_bottom.xml`。
- `PlatformSubpageActivity` 承载 10 个子页：DETAIL / EDITOR / INBOX / LOGS / RUN / SETTINGS / PERMISSIONS / SIGNAL / LLM / SYSTEM；独立 Activity 隐藏底部导航，Toolbar 返回与系统返回均回到平台壳。
- `PlatformRoute` 定义 14 路由（HOME/TASKS/TEMPLATES/TOOLS + 10 子页）；`PlatformDeepLinks` 解析 `autotask://tasks/{id}` / `autotask://run/{traceId}` / `autotask://inbox`；`EXTRA_ROUTE` / `EXTRA_ID` 由 `PlatformMainActivity.handleRoute` 消费。
- `PlatformMainActivity` 的 ViewPager2 设置 `offscreenPageLimit=3`，4 个 tab fragment 常驻；`handleRoute` 先切 tab 再用 `pager.post` 叠加子页；`EntryRouterActivity` 对 `autotask://` 深链直接启动新壳，`onNewIntent` 处理重复深链。
- Live Bar A11Y 使用 `A11yAutomatorService.get() != null` 判活；A11Y → 权限子页，ENGINE → 工具 tab，SIGNAL → SignalHub 子页，QUEUE → 收件箱子页；`onResume` 刷新状态与队列数。
- `PlatformPageFragment` 已接真实数据：工作台/工具页真实计数，任务页 9 条真实任务，模板页 3 个真实模板包；工具页含收件箱与运行日志只读预览，并提供“导入任务 / 导出全部 / 切换回旧版 UI”入口。
- `TaskCommandController` 已抽出任务文件解析、SAF 目录扫描、批量导入去重、导出 `.xtsks`、分享文件准备、常驻任务启停与删除；旧壳对应入口已委托，新壳工具页复用导入/导出，新壳任务页复用运行/启停/分享/删除。
- `PlatformUiState` 由 `PlatformStateRepository` 聚合七个只读 Repository（Task / Run / Inbox / Service / Template / Signal / LLM）；加载前调用 `AppletOptionFactory.preloadIfNeeded()`，避免 `TaskStorage` 因未初始化而把任务文件重命名为 `.xtsk.brk`。
- `RunRepository` 对未注册到 `LocalTaskManager` 的任务返回空快照，避免 `TaskManager.requireTask()` 的 `IndexOutOfBoundsException`。
- `ServiceStarterDialog` 已不依赖 `MainActivity` / `MainViewModel`，直接读写 `Preferences.operatingMode` 并轮询 `serviceController.isServiceRunning`；旧壳与新壳均可打开。
- 平台主题 `Theme.AutoTask.Platform` 使用 `autotask_*` 语义色；旧 `AppTheme` 未改动。
- `PlatformSheet` 是平台统一底部弹层：surface 背景、24dp 顶圆角、32dp handle、55% scrim、accent/outline/风险按钮；模板详情、任务更多/删除、保留策略、Signal 测试、运行重试、服务重启、立即运行确认均已接入。`PlatformChoiceSheet` 承载单选列表，`PlatformFilterRow` 承载任务/模板/日志 chips。
- 旧主题：`Theme.Material3.Light.NoActionBar` / `Theme.Material3.Dark.NoActionBar`；seed `#00c6f3`。
- `HubPanelFragment` 把 LLM 配置与交易面板合并为“智能中心”。


## 3. 已确认的工程事实

- 构建入口：`.\gradlew.bat :app:assembleDebug`。
- JVM 测试入口：`.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test`。
- 预置任务门禁：`node tools/check_presets.js app/src/main/assets/presets.xtsks`。
- 仓库门禁：`node tools/check_repo.js`；根白名单：`node tools/check_root_whitelist.js`。
- 数据链门禁：`node tools/progress.js --check`、`node tools/validate-dashboard.js`、`node tools/check_freshness.js`。
- `tasker-engine` 当前是 **Android library**（`com.android.library`），依赖 `appcompat` 与 `:ui-automator`；它是“可在 JVM 跑测试的引擎核心”，不是纯 JVM 模块。
- `XTask.RATE_LIMIT=100ms` 只做“同参数重复派发”的引擎防抖，不承担交易风控；业务冷却/预算/确认统一由 `GroupRiskConfig` + `SignalHub.checkRisk` 负责，两者职责不重叠（D18 关闭口径）。
- 当前 JVM 为 **129 唯一（app 117 + engine 12），0 失败、0 跳过**；历史 42/47/48/49/50/51/63/64/65/105/122 等口径已移入 `docs/archive/TRUTH-history-2026-12.md`，不得复用。
- 当前 lint 为 **0 errors / 626 warnings**，BUILD SUCCESSFUL；历史 lint 口径已移入历史，不得复用。
- androidTest 仅 3 个旧用例，未跑。
- `app/src/main/assets/presets.xtsks` 是生成产物；不要手改，改 `tools/build_presets.js` 后重生成。
- 当前任务包仍是 v1；v2 manifest 已通过结构/哈希自测，但 App 尚未读取。

## 4. 当前验证（2026-12-04）

| 命令/检查 | 结果 | 证据 |
|---|---|---|
| `:app:assembleDebug` | PASS | APK 118,661,491 B；SHA256 `F9C6B40C190441025C85166C8B79304D45D521BD3209EDD02B52DD8DCA48F60D` |
| JVM 129 | PASS | 141 行执行；app 117 + engine 12 唯一，0 失败、0 跳过 |
| `:app:lintDebug` | 0 error / 626 warnings | `app/build/reports/lint-results-debug.txt` |
| `check_presets` / `check_repo` / `check_repo_hygiene` / `check_root_whitelist` | PASS | 命令输出 |
| `check_governance` | 23/23 PASS | 命令输出 |
| `progress --check` / `validate-dashboard` / `check_freshness` | PASS | R3 新增数据链门禁 |
| 两张 workflow validator | PASS | repo 14 / ui 22 |
| 1:1 审计 | 0/14 达标 | 均值 51.3%；生产状态证据 13/84 |

## 5. 当前 Git 状态

- 分支 `main`；远端 `ssh://ssh.github.com:443/28Ln/AutoTask.git`。
- R1 冻结提交 `7f948a6`；R2 审计提交 `d54d615`；R3 修复提交在本文件之后。
- tag `consolidation-2026-12-02` 指向 `593220e`；历史 tag 以 `git tag` 为准。
- 回滚：禁止对未推送历史 `reset --hard`；单次撤销用 `git revert <sha>`。

## 6. 已知限制

- **当前交付态（2026-12-05 TASK-0004）**：UI 1:1 图 22 条为 3 done / 10 doing / 9 todo，G0 PASS、G1 DOING、G2 DOING、G2.5 PASS；home empty、tasks normal+tasks48、tasks empty+0-tasks 三对 390×844 dark gate 均已过（missing=0 / geometry=0 / touch=0；home textMismatch=2、tasks normal textMismatch=6、tasks empty textMismatch=4 非阻断）；但 home 的 normal/running/loading/error/denied、tasks 的 loading/error/denied/long、360/420、light、fontScale、RTL、横屏、TalkBack 未覆盖，14 页 1:1 仍 0/14 达标（均值 51.3%），真实 E2E 0 样本。JVM 129 唯一 0 失败（141 行执行）；`assembleDebug` PASS；lint 0 error / 626 warnings；APK 118,661,491 B。D01/D02/D03 因真机 `RPT0220428003767` adb offline 仍开放，D20/D22/D23/D26/D29 仍开放；D17/D18 已关闭。
- G1 `AT-UI-026` 已落地 14 路由与 10 子页；工作台、任务、模板、工具、详情、编辑器、日志、运行、设置、权限、SignalHub、LLM、系统均有真实数据或明确空态；`AT-UI-017` 设计规范页已独立实现，六块 token 全量资源化，旧 `SYSTEM` token 摘要已被替换。
- `AT-UI-017` 的 token 值以 `design/final/tokens.json` 为准修正：display 30sp / h1 24 / h2 18 / h3 16 / body 14 / bodySmall 12 / label 12 / mono 12 / micro 10；radius xs4 / sm6 / md8 / lg12 / xl14 / card18 / sheet24 / pill999。旧页面写的 28/22/16/14/12sp 与 8/12/16dp 是错误值。
- `AT-UI-017` 的 29 个颜色、11 个间距、8 个圆角、8 个动效 token 直接读 `@color` / `@dimen` / `@integer`；带 alpha 的颜色显示 `#AARRGGBB`，不再把 `#1F5EEAD4` 误写成 `#5EEAD4`。
- `AT-UI-004` 工作台首版已接真实 `PlatformUiState`：4 指标、正在执行/STOPPED、快速开始、收件箱、最近运行、平台检查；`RunItem` 增加 `completedSteps/totalSteps/currentStep`；真实 running run 与错误态未验；debug-only `DebugStateFixtures` 提供 `g2-004-sim-running-A/B.png`（01:51→02:07 单调递增）与 `g2-004-sim-{empty,idle,error}.png`，均标 SIMULATED，`g2-004-sim-error.png` 只显示加载占位，不能当错误态证据。
- `AT-UI-005` 任务库首版已落地：真实任务分组、200ms 搜索防抖、筛选计数、分页、分组折叠与二次确认、行状态/健康度/常驻快启、批量启用/停用/删除与删除二次确认；截图 `build/ui-evidence/g2-005-*.png`（含亮色 `g2-005-light3.png`、无结果空态 `g2-005-empty.png`）。48 条/6 分组与 `>200` 条 Paging3 只有 debug fixture `tasks48/tasks220`，`g2-005-sim-tasks48.png` / `g2-005-sim-tasks220.png` 实际为权限弹窗，不是任务库截图。
- `AT-UI-006` 详情页已重写为真实 `PlatformUiState + TaskStorage` 数据：状态卡、元数据、触发方式、6 步 `FlowSteps`、最近运行、失败快照、底部运行/编辑/分享/启停；真实首屏 `g2-006-detail-top.png` 有值，修复后的分区标题与占位符截图未取到。
- `AT-UI-007` 编辑器已接真实编辑入口：`FlowEditorDialog.initBase(task, readonly=false)` → `doOnTaskEdited` → `TaskStorage.persistTask`；试运行只读；183 applet 静态实测一致。设备保存往返未验。
- `emulator-5554` 的 `com.ln28.*` 测试台会重装自身、抢占前台、修改 `wm size/density` 并触发重启；已备份 APK 到 `build/emulator-app-backup/`。该环境不能稳定验收 running run 与主题/空错态。
- `AutoTask.Text.BodySmall` 使用 `autotask_text_2`，亮色对 bg `#EEF4F0` / surface `#FFFFFF` 为 6.47:1 / 7.21:1，满足 `UI_SPEC §7.2` 的 body/bodySmall ≥4.5:1；`autotask_text_3` token 值未改，仍用于 Micro/装饰文本。
- G1 可视宽度复验：390×844 与 360dp 宽任务页无横向滚动，`启停/分享/删除` 三按钮不截断；证据 `build/ui-evidence/g1-390x844-tasks.png`、`g1-360-tasks.png`。
- `PlatformUiState` 已聚合七类数据；收件箱逐条确认由 `InboxConfirmController` + 真实 `RiskSignalHub.onUserConfirmed(pendingId)` 实现（D04），运行详情、失败步重试、日志筛选已落地。
- `TaskCommandController` 已抽出并被旧壳导入/导出/分享/启停/删除入口调用，新壳工具页调用导入/导出，任务页调用运行/启停/分享/删除；单次任务的“运行”进入 `ServiceStarterDialog` 或任务助手。
- `AT-UI-003` / `AT-UI-026` 验收文案已按“新壳 `PlatformMainActivity` 4 tab、旧 `MainActivity` 保留 5 tab 回滚”修正；任务 JSON 与 `UI_SPEC §10.4` 一致。
- `AT-UI-026` 的“筛选状态保留”依赖 `AT-UI-005`，当前任务页无筛选 UI，只验证了滚动位置保留；不得把该条写成已实测。
- 当前 JVM 用例实际 **129 个唯一（app 117 + engine 12），0 失败，0 跳过**；engine `:tasker-engine:test` 同时跑 debug/release，执行次数高于唯一数。历史 105（app 91 + engine 14）、65（app 37 + engine 28）、37、42/49/50/51/63/64 口径均不复用。
- 设计包的 starter 资源已复制进 `app/src/main/res` 并通过编译；`design/final/android/` 仍保留为设计源。
- `docs/archive/2026-11-audit/AUDIT_REPORT.md` 中的 52/100 是过期评分，不得作为当前结论。
- 当前仓库已有 GitHub Actions（`.github/workflows/android.yml`），跑 JVM/lint/node 门禁。**2026-12-08 证伪**：远端实际有 #15–#35 多次运行；`#34@f09348e` 全步骤成功，`#35@8c11463`（2026-12-06）在 Repository gates 失败、后续 check_core/证据/数据链门禁全部 skipped（https://github.com/28Ln/AutoTask/actions/runs/47614833587 ）。此前"远端尚未实际触发"的表述作废；本地全绿长期依赖未提交的 registry/manifest 修复，本轮已入库（见 HANDOFF 2026-12-08）。
- UI 最终稿 `design/final/autotask-ui-final-v2.html` 是唯一设计基准；v1 已从工作树移除，历史在 git。14 路由、六态、亮暗、360/390/420、横屏、弹层/侧栏均已验证；1:1 生产对齐仍 0/14 达标。


## 7. 事实更新规则

只有以下证据可以改本文件：

1. 实际命令输出；
2. 实际文件内容；
3. 实际设备/模拟器记录；
4. 用户明确确认的决策。

“计划”“预计”“应该”“审计说”不能写进 TRUTH。


