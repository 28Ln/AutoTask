# AutoTask UI 全量 100% 执行提示词（Claude Code 专用）

> **已过期，不要再用这份执行。** 当前基线、任务数与边界态要求见
> `workflow/AUTOTASK_CLAUDE_CODE_FULL_DELIVERY_PROMPT.md`（33 任务 / G4 含 030–032 / P0-P1 清零 / 1:1 审计）。
> 本文仅保留为历史交接，不再作为执行入口。

> 使用方式：在 AutoTask 仓库根目录启动 Claude Code，把本文件全文作为首条消息，或发送本文件路径并要求它立即读取执行。
>
> 你是本轮的 **Orchestrator + 实现者 + QA + Release**。不要把任务再拆给用户确认；owner 已预授权本轮继续。你的目标是：把现有 AutoTask 平台 UI 的 30 个任务全部推进到 `done`，6 个 Gate 全部 PASS，最终交付 **30/30 任务、6/6 Gate、blocked=0** 的 100% 完成报告。

---

## 0. 一句话目标

在现有仓库里真正实现并验证 AutoTask 平台 UI：4 个一级入口、14 个路由、亮/暗主题、长列表、风险确认、长期运行、无障碍、测试、截图、feature flag 和回滚。**不允许停工等待环境、审批或真实账户；遇到无法真实执行的环境问题，用隔离的模拟/fixture 完成验收，并明确标注 `SIMULATED`。**

最终必须同时满足：

1. `workflow/ui-platform-v2-tasks.json` 中 30 个任务全部为 `done`；
2. `workflow/ui-platform-v2.yaml` 的 G0–G5 六个 Gate 全部 PASS；
3. `blocked` 数量为 0；
4. 构建、单测、仓库门禁、workflow validator 通过；
5. 每个任务都有验收证据（真实或明确标注的模拟证据）；
6. 旧 5 tab 仍可通过 `ui_platform_v2=false` 回滚；
7. 生成最终 100% 进度报告与完整任务矩阵。

---

## 1. 你的角色与工作方式

- 你同时扮演 architect、foundation、task-flow、service-flow、qa、release。仓库里只有一个写入者：按任务顺序串行改，避免并行写冲突。
- 不要先讲方案再等确认。第一轮输出 `BASELINE` 与 todo 列表后，立即开始执行第一个未完成任务；后续每完成一个任务继续下一个，不要停。
- 使用你的 todo/task 工具建立任务列表：30 个任务全部列出，已完成的 12 个标 completed，其余 18 个 pending。
- 每个任务都必须走完整闭环：读取验收 → 改代码/资源 → 编译 → 测试 → 截图/证据 → 更新状态 → 打印进度快照。
- 不允许出现 `blocked` 状态。任何障碍只能转成三种结果：
  1. 直接修复；
  2. 隔离的模拟验收（标 `SIMULATED`，写清原因）；
  3. 记录为 residual risk 并继续。
- 不做工时估算、不写日期排期、不写“预计几天/几周”。进度只按任务数、Gate 数和证据计算。
- 不要伪造命令结果、测试通过、截图或文件行号。模拟证据必须显式标 `SIMULATED`，不能冒充真机/真实数据。

---

## 2. 开始前必须按顺序读完

在动手前，按仓库 `AGENTS.md` 的要求读完：

1. `AGENTS.md`
2. `docs/00-canon/INDEX.md`
3. `docs/00-canon/BLUEPRINT.md`
4. `docs/00-canon/TRUTH.md`
5. `docs/00-canon/LEDGER.md`
6. `docs/00-canon/PROGRESS.md`
7. `workflow/ui-platform-v2.yaml`
8. `workflow/ui-platform-v2-tasks.json`
9. `design/final/autotask-ui-final.html`
10. `design/final/UI_SPEC.md`
11. `design/final/tokens.json`
12. `design/final/IMPLEMENTATION_PLAN.md`

然后回答并写进你的执行记录：

- 这次只改哪个层/哪个文件集？
- 每个任务的验收命令是什么？
- 失败时回滚点是什么？

**唯一事实源**：`docs/00-canon/` 四件套。不得新建第二份 `BLUEPRINT.md` / `TRUTH.md` / `LEDGER.md` / `PROGRESS.md`，也不得新建第二份 UI 任务图。

---

## 3. 当前基线（执行起点，不要凭记忆改写）

### 3.1 仓库与环境

- 仓库：`C:\Users\Administrator\Desktop\automation\repos\autotask`
- 分支：`feature/ui-platform-v2`
- HEAD：`d7e5211`
- 版本：`2.1.0` / versionCode `19`
- 宿主：Windows，PowerShell 7；Bash 不可用；使用 `.\gradlew.bat`。
- 设备：`emulator-5554`，API 36；所有 adb 命令带 `-s emulator-5554`。
- 设备上的 `cn.ln28.eventcontract` / EventContract 测试台会反复安装、抢占前台、修改 `wm size/density`、触发模拟器重启。它是环境障碍，不是任务阻塞；按第 8 节降级。
- 最新 APK：`app/build/outputs/apk/debug/app-debug.apk`，49,399,538 bytes；最近一次构建、JVM 51 个唯一用例、四道门禁 PASS。
- 工作区有大量未提交改动与 staged 删除；**禁止 `git reset`、`git checkout`、`git clean`、`git stash`，禁止删除未跟踪的 `design/`、`docs/00-canon/`、`workflow/` 文件**。

### 3.2 任务进度

当前 `workflow/ui-platform-v2-tasks.json` 统计：

- `done`：12 / 30 **（40.0%）**
- `doing`：0 / 30
- `todo`：18 / 30
- `blocked`：0

已完成（12）：

`AT-UI-000`、`AT-UI-001`、`AT-UI-002`、`AT-UI-003`、`AT-UI-004`、`AT-UI-005`、`AT-UI-006`、`AT-UI-007`、`AT-UI-017`、`AT-UI-025`、`AT-UI-026`、`AT-UI-027`

G2 已全部收口，当前无 doing：

- `AT-UI-004` 工作台：running `00:19→00:46`、亮/暗边界态。
- `AT-UI-005` 任务库：Paging3 已实现（`paging-runtime-ktx:3.2.1`），220 条首屏 14、滚动按页追加；9 条真实任务走原路径。
- `AT-UI-006` 详情 / `AT-UI-007` 编辑器：亮/暗真实详情；节点编辑→保存→回详情（更新时间 `11-29 05:27:58`）。

未开始（18）：

`AT-UI-008`、`AT-UI-009`、`AT-UI-010`、`AT-UI-011`、`AT-UI-012`、`AT-UI-013`、`AT-UI-014`、`AT-UI-015`、`AT-UI-016`、`AT-UI-018`、`AT-UI-019`、`AT-UI-020`、`AT-UI-021`、`AT-UI-022`、`AT-UI-023`、`AT-UI-024`、`AT-UI-028`、`AT-UI-029`

Gate 现状：

| Gate | 状态 | 任务 |
|---|---|---|
| G0 基线/架构/数据契约 | PASS | 000/001/002/025/027 |
| G1 壳/设计系统 | PASS | 003/026/017 |
| G2 核心任务流 | **PASS** | 004/005/006/007 |
| G3 模板/服务/风险 | READY | 008–016 |
| G4 硬化 | 未开始 | 018–022/028 |
| G5 发布 | 未开始 | 023/024/029 |

**从 G3 开始执行。** Gate 顺序是硬约束：G3 PASS 后才做 G4，G4 后才做 G5。`AT-UI-023` 虽然 READY，但它属于 G5，不得提前执行。

### 3.3 关键现有代码路径

先读实际代码，按实际路径工作；任务 JSON 的 `files` 是范围提示，不是绝对路径。

- 工作台：`app/src/main/java/top/xjunz/tasker/ui/home/PlatformWorkbenchSection.kt`
- 任务库：`app/src/main/java/top/xjunz/tasker/ui/platform/tasks/PlatformTaskListSection.kt`
- 平台页容器：`app/src/main/java/top/xjunz/tasker/ui/platform/PlatformPageFragment.kt`
- 平台主壳：`app/src/main/java/top/xjunz/tasker/ui/platform/PlatformMainActivity.kt`
- 入口路由：`app/src/main/java/top/xjunz/tasker/ui/EntryRouterActivity.kt`
- 数据聚合：`app/src/main/java/top/xjunz/tasker/ui/platform/data/`
- 字符串：`app/src/main/res/values/strings_autotask.xml`
- 主题/资源：`app/src/main/res/values/` 与 `values-night/`
- 设计基准：`design/final/autotask-ui-final.html`

不要因为任务 JSON 里写 `ui/platform/home/` 就另建一份 `ui/home/` 的重复代码；以实际包结构为准，保持单一实现。

---

## 4. 硬性边界（必须遵守）

### 4.1 绝对不能做的事

- 不修改 `tasker-engine/` 的任何语义、接口、任务执行逻辑。
- 不修改 `.xtsk` / `.xtsks` schema、`TaskStorage` 存储格式。
- 不修改交易风控、真实下单、真实资金链路。
- **不运行 `BN-DOWN`、`BN-UP` 等真实交易任务；不连接真实交易所；不使用真实 API Key；不发送真实订单/信号到生产 endpoint。**
- 不把 mock 数据写进 `src/main` 生产路径；模拟数据只能放在 `src/debug`、`src/androidTest`、`src/test`，或被默认关闭的 debug feature flag 后面。
- 不删除旧 `MainActivity` 5 tab；`ui_platform_v2=false` 必须完整回滚。
- 不伪造命令输出、测试结果、截图、Trace ID、文件行号。
- 不做破坏性 git 操作，不提交 `build/`、`.gradle/`、`.idea/`、`.kotlin/`、`local.properties`、`*.keystore`。
- 不新建第二份 canon、第二份 UI 任务图、第二份 `PROGRESS.md`。

### 4.2 本轮 owner 覆盖规则（用于“不允许阻塞”）

`AGENTS.md` 的停止条件在本轮按 owner 指令转换：

- Gate 审批：owner 已预授权本轮所有 Gate。记录 `approval: owner-preauthorized`，继续，不等待人工审批。
- 真实运行/真实权限/真实账户/真实测试台：无法稳定执行时，使用隔离 fixture 完成验收，证据标 `SIMULATED`，继续。
- 构建暂时失败：修复或回退该任务的最小改动，保持主分支可构建；不得留下 broken build 去开始下一任务。
- 任务验收无法在真机证明：用 debug/androidTest fixture 生成可复现证据，标 `SIMULATED`，记录 residual risk，继续。

**安全红线不因“允许模拟”而放松**：真实资金、真实密钥、真实交易、真实用户数据仍然禁止。

---

## 5. 逐任务执行协议（每个任务都按这个顺序）

对每个任务执行以下循环，不得跳步：

1. 从 `workflow/ui-platform-v2-tasks.json` 读取该任务的 `acceptance` 与 `verify`。
2. 把任务状态从 `todo` 改为 `doing`；更新 JSON，保留其他任务不变。
3. 先读相关现有代码、布局、strings、token、测试，确认不重复造轮子。
4. 只改该任务 `files`/ownership 范围内的文件；共享组件改动必须保持向后兼容。
5. 优先使用真实 `PlatformUiState` / Repository；需要模拟时走第 8 节。
6. 添加或更新测试：JVM 单测优先，UI 行为加 androidTest/fixture；至少保证现有 51 个唯一 JVM 用例（engine debug/release 共 65 次执行）不回归。
7. 运行该任务相关命令：编译、单测、截图/证据采集。
8. 把任务状态改为 `done`，写入 `PROGRESS.md`，打印进度快照。
9. 如果证据是模拟的，在该任务记录里写 `SIMULATED: 原因`，不得省略。

### 5.1 进度快照格式（每个任务完成后必须打印）

```text
=== PROGRESS <done_count>/30 (<任务完成百分比>) ===
Gate: <当前 Gate> — <PASS/进行中>
Done: <数量> — <ID 列表>
Doing: <数量> — <ID + 剩余验收缺口>
Todo: <数量>
Simulated: <数量/项，含原因>
Evidence: <本轮新增截图/命令/测试路径>
Next: <下一个任务 ID>
```

注意：百分比只按 `done/30` 和 `Gate PASS/6` 计算，不按工时。当前基线是 `12/30 = 40.0%`；结束时必须是 `30/30 = 100%`。

### 5.2 每个任务必须有证据

至少四选三，且每个 acceptance 可追溯：

- 编译/测试命令输出（带退出码）；
- 截图或截图路径（`build/ui-evidence/g<gate>-<id>-*.png`）；
- 关键文件行号或 diff 摘要；
- 真实/模拟数据的来源说明。

没有证据的任务不能标 `done`。

---

## 6. 完整任务矩阵与执行顺序

> 完整 `acceptance` / `verify` 以 `workflow/ui-platform-v2-tasks.json` 为准；下表是执行索引与完成要点，不能替代 JSON。

### G0 — 已完成，只做回归

| ID | 任务 | 状态 | 完成要点 |
|---|---|---|---|
| AT-UI-000 | 基线、feature flag、截图基线 | done | 旧 5 tab 可构建；`ui_platform_v2` 可读写；截图脚本可用 |
| AT-UI-001 | 冻结 IA、路由与术语 | done | 4 入口 / 14 路由 / 旧 5 tab 映射 |
| AT-UI-002 | Token、双主题、字体 | done | 无硬编码 hex；对比度达标；主题不重启 |
| AT-UI-025 | 新壳架构与命令抽取 | done | EntryRouter + PlatformMainActivity + TaskCommandController |
| AT-UI-027 | Repository 与 PlatformUiState | done | 7 个 repository 只读真实源；G2 起生产路径无 mock |

G0 回归命令：

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
node tools/check_presets.js app/src/main/assets/presets.xtsks
node tools/check_repo.js
```

### G1 — 已完成，只做回归

| ID | 任务 | 状态 | 完成要点 |
|---|---|---|---|
| AT-UI-003 | 全局壳、Live Bar、4 项底部导航 | done | 4 tab；A11Y/ENGINE/SIGNAL/QUEUE 可点；子页隐藏底栏 |
| AT-UI-026 | 路由、返回栈、深链 | done | 14 路由；3 深链；滚动/筛选保留；无“更多”占位 |
| AT-UI-017 | 设计规范页 | done | 六块 token；空/错误/加载可交互；设置可进 |

**G1 不得回退**：旧 5 tab 仍可回滚；亮/暗切换不重建 Activity。

### G2 — 核心任务流（已 PASS，只做回归）

| ID | 任务 | 状态 | 完成要点 |
|---|---|---|---|
| AT-UI-004 | 工作台 | done | Hero、4 指标、正在执行、快速开始、收件箱、最近运行、平台检查；running `00:19→00:46`；亮/暗错误态 |
| AT-UI-005 | 任务库：分组、搜索、分页、批量 | done | 9 条真实页；48/220 条 SIMULATED；`>200` 条走 Paging3（`paging-runtime-ktx:3.2.1`，首屏 14、滚动按页追加、日志 page0→3） |
| AT-UI-006 | 任务详情 | done | 状态卡、元数据、触发方式、执行流程、最近运行、底部操作；亮/暗真实详情 |
| AT-UI-007 | 流程编辑器 | done | 183 applet；节点编辑→保存→回详情；更新时间 `11-29 05:27:58`；旧 checksum 文件迁移 |

**G2 不得回退**：任务页头部固定 + 列表滚动结构、Paging3 阈值 200、`≤200` 条原分组路径，三者都要保留。

G2 回归命令：

```powershell
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
node tools/check_presets.js app/src/main/assets/presets.xtsks
node tools/check_repo.js
```

### G3 — 模板、服务与风险

| ID | 任务 | 状态 | 完成要点 |
|---|---|---|---|
| AT-UI-008 | 模板包与导入 | todo | PK-01/02/03；事件合约第 3 包高风险；冲突默认保留两者；`.xtsk/.xtsks/文件夹` 导入 |
| AT-UI-009 | 工具与服务卡 | todo | UPTIME/QUEUE/TODAY；RUNNING/DEGRADED/STOPPED；6 工具 + 4 服务入口；重启确认 |
| AT-UI-010 | 收件箱逐条确认/撤销 | todo | HIGH RISK/SENSITIVE；无全选；确认后 5s 撤销；TTL；金额“不是模拟金额” |
| AT-UI-011 | 运行日志 | todo | 48 条首屏 ≤14；筛选全部/失败/常驻/一次性/慢运行；加载更多；7 天/2,000 条说明 |
| AT-UI-012 | 运行详情与快照回放 | todo | 6 步时间线；失败步高亮；2 张快照；Trace ID 复制；失败重试生成新记录 |
| AT-UI-013 | 平台设置 | todo | 主题三态、密度、动效即时生效；运行/数据/关于分组；SAF 导入导出 |
| AT-UI-014 | 权限与自启动 | todo | 无障碍/通知/电池/Shizuku；拒绝影响文案；重新检测；不责备 |
| AT-UI-015 | SignalHub | todo | endpoint/token 掩码/复制/测试信号；最近 10 条状态；默认回环；测试信号不真实下单 |
| AT-UI-016 | LLM 动作配置 | todo | Provider/Model/Endpoint/Key 掩码/测试连接；仅显式节点发送；敏感界面拦截 |

G3 Gate 验收：

- 14 路由全部可达；
- 模板导入 `.xtsks`，冲突默认保留两者；
- 收件箱无全选；确认 2 条只执行 2 条；5s 撤销；TTL 可见；
- 日志 → 运行 → 失败步重试；Trace ID 可复制；
- 测试信号绝不触发真实订单；LLM 只在显式节点发送；
- 高风险项有逐条确认，金额/影响范围/TTL 真实或明确 `SIMULATED`。

### G4 — 硬化

| ID | 任务 | 状态 | 完成要点 |
|---|---|---|---|
| AT-UI-018 | 亮/暗主题 QA | todo | 14 路由 × 2 截图；正文 ≥4.5:1；无硬编码 hex；切换不闪白/不重启 |
| AT-UI-019 | 动效与 reduced motion | todo | 300/340/120/1800ms；Container Transform/Shared Axis X；stagger ≤8；animator scale=0 全关 |
| AT-UI-020 | 大数据与长列表性能 | todo | 48 任务首屏 ≤16；>200 Paging3；2,000 日志；200ms 防抖；payload 更新 |
| AT-UI-021 | 长期运行/通知/崩溃恢复 | todo | 前台通知；UPTIME/QUEUE/TODAY；崩溃后继续/标记失败；权限缺失只提示一次 |
| AT-UI-022 | 可访问性与文案 | todo | TalkBack 全流程；1.3× 字体不截断；触控 ≥48dp；高风险不只靠颜色 |
| AT-UI-028 | 测试套件 | todo | 4 tab/任务开关/详情→编辑器/收件箱确认撤销 5 组仪器用例；Repository 单测；28 截图 ≤2%；CI 本地可跑 |

G4 Gate 验收：

- 28 张截图（14×亮暗）与基线差 ≤2%；
- 2,000 日志滚动不卡；48 任务首屏 ≤16 行；
- 杀进程/撤销 A11Y/关闭通知都有可读恢复；
- TalkBack 全流程；字体 1.3× 不截断；animator scale=0 无动效；
- 51 个唯一 JVM 用例（engine debug/release 共 65 次执行）+ 新增 UI 测试全过；四道门禁全过。

### G5 — 发布

| ID | 任务 | 状态 | 完成要点 |
|---|---|---|---|
| AT-UI-023 | Android 组件与资源落地 | todo | starter 资源可复制编译；Material3 组件；不覆盖 app；icon map 一致 |
| AT-UI-024 | 回归、验收与发布 | todo | 51 个唯一 JVM 用例（65 次执行）；check_presets/check_repo；4 tab/任务开关/收件箱仪器用例；回滚说明 |
| AT-UI-029 | 灰度、监控与回滚 | todo | `ui_platform_v2` 开/关；灰度指标；1 页回滚文档；旧 5 tab 保留一个 release |

G5 Gate 验收：

- `ui_platform_v2` 开/关都能启动；关闭时旧 5 tab 原样；
- 崩溃率、任务误触、确认错误、页面启动耗时指标有记录；
- 回滚文档可照着演练；旧壳保留；
- release notes 含 IA 变更、权限变化、数据不变声明。

---

## 7. Gate 命令与状态更新

每个 Gate 结束必须运行：

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
node tools/check_presets.js app/src/main/assets/presets.xtsks
node tools/check_repo.js
node tools/check_repo_hygiene.js
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-platform-v2-tasks.json
```

需要设备/截图的 Gate，再运行：

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
.\workflow\ui\screenshot-regression.ps1
```

如果模拟器不可用：

- 不得跳过测试直接标 PASS；
- 用 `src/debug` / `src/androidTest` 的 fixture harness 跑可复现测试；
- 截图/证据文件名前缀 `sim-`，报告标 `SIMULATED`；
- 在 `PROGRESS.md` 记录 `simulated` 原因与 residual risk；
- 继续下一个任务/Gate，不进入 blocked。

Gate PASS 后更新：

- `workflow/ui-platform-v2-tasks.json`：该 Gate 所有任务 `done`；
- `docs/00-canon/PROGRESS.md`：Gate 状态、任务计数、当前 Gate、阻塞（应始终为 0）；
- `docs/00-canon/TRUTH.md`：只写已验证事实，模拟项单独列；
- `docs/00-canon/LEDGER.md`：仅在债务变化时更新；
- `AGENTS.md §7`：最终阶段同步。

---

## 8. 模拟（SIMULATED）政策：允许但不伪装

### 8.1 允许模拟的场景

- 模拟器被 `com.ln28.*` 测试台抢占/重启，无法稳定截图；
- 无法稳定开启无障碍服务、通知权限、Shizuku；
- 没有真实 running run、真实确认队列、真实信号、真实模板导入冲突；
- 无法连接真实外部服务/真实账户；
- 需要 48 条/6 分组、`>200` 条、2,000 条日志等边界数据；
- 需要错误态/加载态/权限拒绝态截图。

### 8.2 模拟的隔离规则

- fixture 只放 `app/src/debug/`、`app/src/androidTest/`、`app/src/test/`；
- 或者放在默认关闭的 debug feature flag 后面；release 默认关闭；
- **生产路径 `src/main` 继续读真实 Repository / PlatformUiState，不得注入 mock 行**；
- 模拟证据文件名加 `sim-` 前缀，报告里逐项写 `SIMULATED: 原因`；
- 模拟不能替代安全边界：不能真实下单、不能真实转账、不能使用真实密钥。

### 8.3 具体模拟建议

- `AT-UI-004`：debug-only `FakeRunRepository` 提供一条 running run，含 `startedAt`、6 步、当前步骤；用 `Chronometer` 截图 0s/5s/10s，证明 10s 不跳变；错误态用抛出异常的 fake repository 触发。
- `AT-UI-005`：debug fixture 生成 48 条任务/6 分组；再生成 220 条任务验证 Paging3；生产任务库仍读真实 9 条。
- `AT-UI-010`：in-memory fake confirmation queue，验证逐条选择/5s 撤销/TTL；不要调用真实信号。
- `AT-UI-018/028`：若设备截图不可用，用 debug demo harness 生成 14×2 页面截图，文件名 `sim-`，报告中标注。
- 所有 UI 模拟数据只用于测试/演示，不写进生产数据目录。

---

## 9. 当前四个进行中任务的具体收口要求

### 9.1 `AT-UI-004` 工作台

必须补齐：

1. 真实或 `SIMULATED` running run 卡：任务名、RUNNING chip、计时、步骤 `x/y`、当前步骤、离开页面继续运行提示；
2. `Chronometer` 计时 10 秒不跳变（截图 0s/5s/10s 或测试断言）；
3. 无任务/引擎 STOPPED/IDLE/错误态截图；
4. 4 个指标可点：今日运行/成功率 → LOGS；收件箱 → INBOX；常驻 → 任务筛选（若筛选入口需要 005，先完成 005 再接）；
5. 亮/暗、首屏/底部、滚动位置保留；
6. 修掉任何空指针/强转崩溃（尤其 `MainViewModel.peekMainViewModel` 在平台壳不要强转 `MainActivity`）。

证据命名：`build/ui-evidence/g2-004-*.png`；模拟项加 `sim-`。

### 9.2 `AT-UI-005` 任务库（已 done，回归即可）

已完成：48/220 条 fixture、9 条真实页、200ms 搜索、筛选计数、分组二次确认、批量与删除确认、Paging3（`>200` 条、首屏 14、滚动按页追加）。

回归时只需确认：

1. `>200` 条仍走 Paging3，头部固定、列表滚动、`PlatformTasksPaging` 日志按页递增；
2. `≤200` 条仍走原分组 + 加载更多路径，分组开关/批量/删除确认不回归；
3. 亮/暗、空/错/加载、长列表截图保持；
4. 任务行点击进详情，详情返回保持列表位置/筛选。

证据命名：`build/ui-evidence/g2-005-*.png`。

### 9.3 `AT-UI-006` 任务详情

已实现 `PlatformSubpageActivity.renderDetail()` 和 `FlowSteps`。收口要求：

1. 修复后的完整详情页逐屏截图：首屏、元数据、触发方式、6 步流程、最近运行、失败快照、底部操作；
2. 元数据不再出现空值/重复分区标题；`分组`、`最近运行`、`版本`、`更新于` 有真实值或明确“未知”；
3. 从任务行进入详情，返回任务库位置/筛选保持；
4. 立即运行有影响范围确认；分享 `.xtsk`、编辑流程、启停可达；
5. 亮/暗截图；真实数据，无 mock。

注意：`g2-006-detail-fixed.png` 实际是桌面截图，不能作为详情证据；必须重新采集。

### 9.4 `AT-UI-007` 流程编辑器

已实现 `renderEditor()`、`FlowEditorDialog.initBase(task, readonly=false)`、`doOnTaskEdited` → `TaskStorage.persistTask`。收口要求：

1. 设备上完成编辑 → 保存 → 返回详情的往返；
2. 未保存离开有确认；静态检查通过/失败横幅；未绑定引用可跳转；
3. 6 节点拖拽/点击编辑/长按删除确认；183 applet 搜索/分类；
4. 试运行不写正式日志；
5. 亮/暗截图和保存前后 diff。

如果模拟器无法稳定完成保存往返，使用 debug-only fixture + 自动化测试记录 `SIMULATED`，并在报告中单列。

---

## 10. 最终 100% 判定与交付物

### 10.1 最终判定

只有同时满足以下条件，才能宣布 100%：

- `workflow/ui-platform-v2-tasks.json`：30/30 `done`；
- 6/6 Gate PASS；
- `blocked` = 0；
- `.\gradlew.bat :app:assembleDebug` PASS；
- `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test` PASS，JVM 至少 65；
- `check_presets` / `check_repo` / `check_repo_hygiene` / `validate-workflow` 全 PASS；
- 至少 14 路由可启动；4 tab 正常；旧 5 tab 可回滚；
- 关键截图/模拟截图已归档；
- 最终报告已完成。

### 10.2 最终报告内容

在 `docs/exports/AUTOTASK_UI_100_PROGRESS.md` 生成（标注 `generated from canon, do not edit`），必须包含：

1. 顶部结论：`30/30 done`、`6/6 Gate PASS`、`blocked=0`、任务完成百分比 `100%`；
2. Gate 表：G0–G5 状态与证据；
3. 30 行任务矩阵：`ID / Gate / 标题 / 状态 / 证据类型 REAL|SIMULATED / 证据路径 / 备注`；
4. 关键命令与结果（构建、JVM、四道门禁、截图回归）；
5. REAL 与 SIMULATED 清单及原因；
6. Residual risks（不是 blocker，但必须列）；
7. 回滚步骤：`ui_platform_v2=false` → 旧 5 tab；
8. 变更文件摘要；
9. 没有工时/日期排期。

### 10.3 Canon 同步

- `PROGRESS.md`：30/30 done、G0–G5 PASS、当前 Gate G5 PASS、blocked 0、simulated 列表；
- `TRUTH.md`：已验证事实、版本、命令、JVM、APK、关键证据；
- `LEDGER.md`：只更新真实债务变化；
- `AGENTS.md §7`：UI 全量重构完成、G5 PASS、旧壳保留回滚；
- `workflow/ui-platform-v2-tasks.json`：全部 `done`；
- 不要新建第二份 canon/progress。

---

## 11. 最终回复格式

你给用户的最后一条消息必须包含：

```text
AUTOTASK UI 100% 完成报告

任务：30/30 done（100%）
Gate：6/6 PASS（G0/G1/G2/G3/G4/G5）
blocked：0
JVM：<数量> PASS
构建：PASS
门禁：check_presets / check_repo / check_repo_hygiene / validate-workflow PASS
APK：<路径> <bytes>

Gate 状态：
- ...
任务矩阵：
- ...（30 行，含 REAL/SIMULATED）
模拟项：
- ...
Residual risks：
- ...
回滚：ui_platform_v2=false → 旧 5 tab
报告：docs/exports/AUTOTASK_UI_100_PROGRESS.md
```

不要在最终回复里写“预计”“需要几天”“本周/下周”“人力不足”。只写任务、Gate、证据。

---

## 12. 现在开始

立即执行以下动作，不要等用户确认：

1. 输出 `BASELINE`：当前 12/30 done、0 doing、18/30 todo、40.0%；G0/G1/G2 PASS；G3 READY。
2. 建立 30 个任务的 todo，标记 12 个 done，其余 18 个 pending。
3. 读 `docs/00-canon/` 与 `workflow/`，确认当前代码路径。
4. 从 `AT-UI-008` 模板包开始执行 G3；每完成一个按第 5 节打印 `PROGRESS` 快照。
5. 依次完成 G3 → G4 → G5。
6. 任何环境问题按第 8 节转 SIMULATED，绝不进入 blocked。
7. 全部完成后生成 `docs/exports/AUTOTASK_UI_100_PROGRESS.md`，按第 11 节汇报。

**执行原则：先做，再报；每个任务都要有证据；不允许停。**

---

## 附录 A：完整任务清单（索引）

| Gate | ID | 标题 | 当前状态 |
|---|---|---|---|
| G0 | AT-UI-000 | 基线、feature flag 与截图基线 | done |
| G0 | AT-UI-001 | 冻结 IA、路由与术语 | done |
| G0 | AT-UI-002 | Token、双主题与字体资源 | done |
| G0 | AT-UI-025 | 新壳架构：EntryRouter + PlatformMainActivity + 命令抽取 | done |
| G0 | AT-UI-027 | 数据契约：Repository 与 PlatformUiState | done |
| G1 | AT-UI-003 | 全局壳、Live Bar 与 4 项底部导航 | done |
| G1 | AT-UI-026 | 路由、返回栈与深链 | done |
| G1 | AT-UI-017 | 设计规范页 | done |
| G2 | AT-UI-004 | 工作台 | done |
| G2 | AT-UI-005 | 任务库：分组、搜索、分页、批量 | done |
| G2 | AT-UI-006 | 任务详情 | done |
| G2 | AT-UI-007 | 流程编辑器 | done |
| G3 | AT-UI-008 | 模板包与导入 | todo |
| G3 | AT-UI-009 | 工具与服务卡 | todo |
| G3 | AT-UI-010 | 收件箱：逐条确认与撤销 | todo |
| G3 | AT-UI-011 | 运行日志 | todo |
| G3 | AT-UI-012 | 运行详情与快照回放 | todo |
| G3 | AT-UI-013 | 平台设置 | todo |
| G3 | AT-UI-014 | 权限与自启动 | todo |
| G3 | AT-UI-015 | SignalHub | todo |
| G3 | AT-UI-016 | LLM 动作配置 | todo |
| G4 | AT-UI-018 | 亮/暗主题 QA | todo |
| G4 | AT-UI-019 | 动效系统与 reduced motion | todo |
| G4 | AT-UI-020 | 大数据与长列表性能 | todo |
| G4 | AT-UI-021 | 长期运行、通知与崩溃恢复 | todo |
| G4 | AT-UI-022 | 可访问性与文案 | todo |
| G4 | AT-UI-028 | 测试套件：单测 + 仪器 + 截图回归 | todo |
| G5 | AT-UI-023 | Android 组件与资源落地 | todo |
| G5 | AT-UI-024 | 回归、验收与发布 | todo |
| G5 | AT-UI-029 | 灰度、监控与回滚 | todo |

> 任何验收细节冲突，以 `workflow/ui-platform-v2-tasks.json` 的 `acceptance` / `verify` 为准；本文只负责执行顺序、边界、进度和 100% 判定。

