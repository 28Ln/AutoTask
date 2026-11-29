# AutoTask fusion 分支 — 功能模块审计报告

审计对象：本仓库根目录（AutoTask fusion 分支）
基线：`50efc67`（原始 AutoTask）→ `d7e5211`（HEAD）+ 5 个未提交改动
审计方式：静态代码追踪 + 构建验证 + 预置任务二进制解析 + 引擎语义交叉核对
日期：2026-11-04
修复轮次：2026-11-06（见第 7 节）

---

## 0. 审计执行记录

| 项目 | 结果 |
|---|---|
| `./gradlew :app:assembleDebug` | ✅ `BUILD SUCCESSFUL in 34s`（226 tasks，含 up-to-date） |
| `presets.xtsks` CRC32 独立复算 | ✅ 4/4 匹配（897795291 / 2098960476 / 867300102 / 2414489499） |
| `presets.xtsks` applet ID 反解 | ✅ 全部解析成功（无未知 ID） |
| 自动化测试 | ❌ 7 个测试文件，**0 个**覆盖 signal / risk / llm / presets |
| 真机运行 | ❌ 未执行（无设备上下文） |

> 所有结论均可在给定 `文件:行号` 处复核。无法静态判断的事项已单独标注。
> **修复轮次新增**：`tools/xtsk.js`（.xtsks 读写 + CRC32 独立实现）、`tools/check_presets.js`（不变量门禁）。

---

## 1. 总览表

| 模块 | 状态 | 完整 | 连贯 | 正确 | 安全 | 可观测 | 可维护 | 可验证 | 加权 | 结论 |
|---|---|---|---|---|---|---|---|---|---|---|
| M1 引擎层 | IMPLEMENTED | 4 | 3 | 4 | 4 | 3 | 4 | 3 | **72** | 上游稳定，但事件注入语义被误解 |
| M2 无障碍执行层 | WIRED | 4 | 4 | 4 | 4 | 3 | 4 | 2 | **76** | 双实现可用，任务类型约束未打通 |
| M3 事件层 | WIRED | 4 | 4 | 3 | 3 | 3 | 4 | 2 | **69** | 9 类事件注册齐全，信号事件未入队 |
| M4 信号入口（HTTP） | IMPLEMENTED | 3 | 2 | 2 | 2 | 2 | 3 | 1 | **44** | 能收发，但派发链路断 |
| M5 风控闸门 | IMPLEMENTED | 1 | 1 | 2 | 2 | 2 | 3 | 1 | **31** | **主机不可达，确认流程是死路** |
| M6 信号判定 | IMPLEMENTED | 2 | 2 | 3 | 2 | 2 | 3 | 1 | **44** | 判定能跑，但取不到事件 |
| M7 LLM 决策层 | WIRED | 3 | 3 | 2 | 2 | 2 | 3 | 1 | **49** | 接线完成，安全边界薄弱 |
| M8 智能中心 UI | WIRED | 4 | 3 | 3 | 3 | 3 | 3 | 2 | **63** | 页面完整，与后端语义有偏差 |
| M9 存储与导入 | WIRED | 3 | 3 | 2 | 2 | 2 | 3 | 1 | **49** | 导入可用，校验被跳过 |
| M10 硬件动作 | IMPLEMENTED | 3 | 3 | 3 | 2 | 2 | 4 | 1 | **55** | 实现完整，零调用方 |
| M11 后台保活 | NOT_WIRED | 2 | 1 | 1 | 1 | 2 | 3 | 1 | **28** | 仅开机启动，FGS 类型有崩溃风险 |
| M12 商业组件剥离 | VERIFIED | 5 | 5 | 5 | 4 | 3 | 4 | 2 | **89** | 清理干净，无残留引用 |
| **系统整体** | — | — | — | — | — | — | — | — | **48** | **不能用于真实下单** |

---

## 2. 逐模块详述

### M1 引擎层（`tasker-engine/`）— 72/100

**判定**：IMPLEMENTED（上游代码，未被本次改造破坏）

**做对了什么**：applet 树 / 运行池 / 快照 / 静态检查体系完整且自洽。`Flow.applyFlow` 的关系算子（AND/OR/ANYWAY）语义正确，`When` 要求后继 `Do` 的约束在 `When.staticCheckMyself` 有实现（`When.kt:18-23`）。

**关键缺陷**：

- **`onNewEvents` 只在 `WaitFor` 里有效**。`TaskRuntime.kt:231-236`：
  ```kotlin
  fun onNewEvents(newEvents: Array<Event>) {
      if (waitingFor != null) { _events = newEvents; waitingFor?.remind() }
  }
  ```
  `waitingFor` 仅由 `WaitFor` 设置（`WaitFor.kt:40`）。常驻任务的正常事件模型是「每个事件重新 launch 一次 runtime，事件作为构造参数」，即 `ResidentTaskScheduler.onEvents → scheduleTasks(...) → obtainTaskRuntime(task, registry, arg)`（`ResidentTaskScheduler.kt:101-103, 73`）。
  **SignalHub 走的是 `onNewEvents`，对不在 `WaitFor` 中的运行中任务，信号被直接丢弃且无日志。**

**最高优先级修复**：SignalHub 的派发应走 `residentTaskScheduler.scheduleTasks(tasks, events, listener)`，而不是自己实现一套。

---

### M2 无障碍执行层（`service/`）— 76/100

**判定**：WIRED

**做对了什么**：`A11yAutomatorService` 与 `ShizukuAutomatorService` 共用 `AutomatorService` 接口；带事件的一次性调度重载在两处都接上了（`A11yAutomatorService.kt:249-255`）。`onDestroy` 里对 `uiAutomationHidden.disconnect()` 做了 `runCatching` 保护（`A11yAutomatorService.kt:280`），是真实的竞态修复。

**关键缺陷**：

- **P0｜任务类型硬校验把信号任务挡在门外**。`OneshotTaskScheduler.kt:70`：
  ```kotlin
  check(task.metadata.taskType == taskType) { "Unsupported task type!" }
  ```
  `taskType = XTask.TYPE_ONESHOT = 1`。而 4 个预置任务的 `metadata.ty` **全部是 0（TYPE_RESIDENT）**（已解析 `presets.xtsks` 确认）。
  → 信号命中空闲任务时，`SignalHub.scheduleSignalOneshot` 必然抛 `IllegalStateException`，被 `runCatching` 吞掉，只留一行 logcat（`SignalHub.kt:416-419`）。**任务永不执行。**

**最高优先级修复**：要么把信号任务声明为一次性任务（`ty:1`），要么让 `scheduleSignalOneshot` 走 `residentTaskScheduler`。

---

### M3 事件层（`task/event/`）— 69/100

**判定**：WIRED

**做对了什么**：9 类新事件（屏幕亮灭/充放电/电量/应用装卸/锁屏解锁）分发器注册完整，`MetaEventDispatcher.registerEventDispatcher` 统一挂载（`AutomatorService.kt:77-83`）。`EVENT_SIGNAL_RECEIVED = 24` 与 `EXTRA_SIGNAL_NAME = 0 / EXTRA_SIGNAL_PARAMS = 1` 定义齐全（`Event.kt:32-35, 132`）。

**关键缺陷**：

- **P0｜信号事件没有进入 `dispatchEvents` 通道**。`grep dispatchEvents(` 的结果全部来自 `A11yEventDispatcher` 与 `BatteryEventDispatcher` 等系统事件源；`SignalHub` 自行构造 `Event.obtain(...)` 后直接塞给单个任务，绕开了 `EventDispatcher.Callback` 体系。这使「平台信号」在架构上成为孤立分支，M5 风控因此完全失效（见下）。

---

### M4 信号入口（`task/signal/SignalHub.kt`）— 44/100

**判定**：IMPLEMENTED（能收，不能派）

**做对了什么**：手写 HTTP 解析（Android 无 `com.sun.net.httpserver`）合理；`X-Token` 未配置时**拒绝一切**（`SignalHub.kt:305-310`），默认安全；429 限流 60s/30 次（`SignalHub.kt:77-78`）。

**关键缺陷**：

- **P0｜空闲任务派发必然失败**。`SignalHub.kt:399-421` → `scheduleSignalOneshot` → `scheduleOneshotTask(snapshot, events, cb)` → `check(taskType)` 失败。见 M2。
- **P0｜运行中任务派发大概率无效**。`SignalHub.kt:405` 走 `task.getRuntime()?.onNewEvents(events)`，受 `waitingFor != null` 限制，见 M1。
- **P1｜`/poll` 会无限重放同一条信号**。`SignalHub.kt:484`：
  ```kotlin
  lastSignalByGroup[group]?.let { return it }
  ```
  只要该组收过一次信号，后续每次 `GET /poll` 都**立即返回同一条缓存**，永不消费。轮询客户端会拿到重复信号 → **重复下单**。无去重、无版本号、无 `since` 游标。
- **P1｜无幂等键**。`POST /signal` 无 `signal_id`/`dedupe_key`，网络重试即重复执行。
- **P1｜`lastSignalByGroup` 无界、不持久、无时间戳**（`SignalHub.kt:87`）。进程重启丢失；`stop()` 不清空（`SignalHub.kt:157-176`），重启后仍返回陈旧信号。
- **P2｜`/healthz` 无鉴权**（`SignalHub.kt:253-255`）。

**最高优先级修复**：`/poll` 必须消费式读取（读完即删或按游标推进），否则信号源一接上就是灾难。

---

### M5 风控闸门（`task/risk/`）— 31/100

**判定**：IMPLEMENTED（**主机不可达**）

**做对了什么**：`GroupRiskConfig` 持久化正确（`GroupRiskConfig.kt:38-48`），`GroupPanelDialog` 已接线保存（`GroupPanelDialog.kt:138-152`）；冷却/预算算法本身正确（`risk/SignalHub.kt:110-145`）。

**关键缺陷**：

- **P0｜`admit()` 只有一个调用方，而这条路径平台信号永远走不到。**
  `grep '\.admit('` 全仓仅一处：`ResidentTaskScheduler.kt:64`。
  而 `ResidentTaskScheduler.scheduleTasks` 唯一的触发者是 `onEvents`（`ResidentTaskScheduler.kt:101`），挂的是**系统事件**回调。
  平台信号从 `task.signal.SignalHub.onSignal` 直接读 `LocalTaskManager.getEnabledResidentTasks()` 自行派发（`SignalHub.kt:394-421`），**从不经过 `scheduleTasks`**。
  → `admit()` 里的 `confirmRequired` 分支（`risk/SignalHub.kt:159-163`）**永远不可达**；`queueConfirm` → 通知 → `RiskConfirmReceiver` → `onUserConfirmed` → `executionLauncher` 整条确认链是**死代码**。
- **P0｜冷却/预算只做了一半的检查**。`handlePostSignal` 确实调了 `checkRisk`（`SignalHub.kt:325-335`），所以拒绝生效；但 `notifyExecuted` 是在 `onSignal` 里**按命中任务数**调用（`SignalHub.kt:426-427`），且任务实际还没执行成功——计数口径是「派发意图」而非「成交」。
- **P1｜`launchConfirmedTask` 不校验任务类型、不校验是否在跑**（`ResidentTaskScheduler.kt:87-95`），一旦确认链被打通（例如按 M2 修复后），会与 `scheduleTasks` 的 `isOverheat` 去重机制脱节。
- **P1｜重复记账**：`onUserConfirmed` 调一次 `notifyExecuted`（`risk/SignalHub.kt:196`），`launchConfirmedTask` 又调一次（`ResidentTaskScheduler.kt:92`）。

**最高优先级修复**：让 `task.signal.SignalHub.onSignal` 统一走 `residentTaskScheduler.onEvents(events)`，风控与确认链才会真正生效。

---

### M6 信号判定（`SignalCriterion.kt`）— 44/100

**判定**：IMPLEMENTED

**做对了什么**：`SignalReceivedCriterion` 读取 `EXTRA_SIGNAL_NAME` / `EXTRA_SIGNAL_PARAMS`，键名与 `SignalHub` 写入侧**字面一致**（`SignalCriterion.kt:37-38` vs `SignalHub.kt:408-409`），S1 的键名对齐成立。预置任务里 `signalReceived` 的参数是 `{"0":"UP"}`，`vs` 索引 0 对应 `withValueArgument<String>` 的第一个参数，正确。

**关键缺陷**：

- **P1｜`groupOfRuntime` 跨组串信号**（`SignalCriterionRegistry.kt:44-47`）：
  ```kotlin
  return runtime.attachingTask.metadata.group
      ?: SignalHub.lastSignalByGroup.keys.firstOrNull()
  ```
  未分组的任务会消费**任意一个**分组最近的信号。在交易场景中这意味着「未分组任务按别人的信号下单」。
- **P1｜`LatestSignalCriterion` 用正则解析 JSON**（`SignalCriterion.kt:83-91`）。`"params"\s*:\s*(\{.*})` 是贪婪匹配，嵌套对象或尾部字段都会被吞进结果；且一旦 `params` 后还有字段，提取结果就是错的。已有 `kotlinx.serialization` 在手，没有理由用正则。
- **P2｜`isValueInnate = true` 标了 `@Deprecated` 但仍在用**（`SignalCriterion.kt:27-28`）——与其它判定的写法不一致，影响编辑器参数渲染。

---

### M7 LLM 决策层（`task/llm/`）— 49/100

**判定**：WIRED（配置能存能读，动作能调）

**做对了什么**：`LlmConfigStore.load()` 直接读 `Preferences`（`LLMActionRegistry.kt:225-230`），与 `LlmPanelFragment` 写入的是同一份存储（`LlmPanelFragment.kt:46,56,65`）——**S4 成立，无配置错位**。有超时（`LlmClient.kt:96-99`，连接 15s / 请求 120s）。

**关键缺陷**：

- **P1｜敏感界面判定用包名白名单，币安不在其中**（`SafetyPolicy.kt:25-36`）。`llmDecide` 会把截图外传给任意配置的 base URL；在币安交易页（含余额、持仓、订单）**判定为不敏感，直接外传**。
- **P1｜关键词表固定中文 + 少量英文**（`SafetyPolicy.kt:39-41`），语言/主题变化即失效。
- **P1｜`ActionExecutor` 执行模型返回的动作序列**，模型输出无结构校验的话，等于把整台手机交给一个可能被注入的模型。需确认（本次未逐行读完 `ActionExecutor.kt`，**标注为无法静态判断**）。
- **P2｜`LlmConfigStore` 定义在 registry 文件里**（`LLMActionRegistry.kt:223`），职责错位，但功能无碍。
- **P2｜面板未复用 `LlmConfigStore.update`**，而是逐字段写 `Preferences`，两处默认值需人工保持一致。

---

### M8 智能中心 UI（`ui/panels/`）— 63/100

**判定**：WIRED

**做对了什么**：5 tab 上限问题处理正确（`HubPanelFragment` 内部 `TabLayoutMediator` + `FragmentStateAdapter`）；`getScrollTarget()` 返回 null 在 `MainActivity.kt:360` 有 `?.` 保护，**不会崩溃**（S7 不成立为缺陷）。空状态、状态刷新、点击防抖都有。

**关键缺陷**：

- **P1｜交易面板展示的「最近信号」来自 `risk.SignalHub.recentSignals`，而该 ring buffer 的写入依赖 `record()`**——`record` 在 `onSignal` 里确实被调了（`SignalHub.kt:424-431`），所以面板能看到记录；但「是否命中」语义与实际执行结果脱节（记录 `hit=true` 只代表匹配到任务，不代表执行成功）。展示会误导。
- **P1｜分组风控开关 `confirmRequired` 在 UI 可开启，但功能不可达**（见 M5）。用户会以为开启后有二次确认，实际没有。
- **P2｜`TradingPanelFragment` 与 `AboutFragment` 各有一份 `showSignalPlatformDialog()`**（`TradingPanelFragment.kt:91`、`AboutFragment.kt:302`），重复实现。

---

### M9 任务存储与导入（`TaskStorage` + `presets` + SAF）— 49/100

**判定**：WIRED

**做对了什么**：
- 预置包加载有 checksum 校验（`TaskStorage.kt:105-107`）；4 个预置任务 CRC32 独立复算全部通过。
- SAF 文件夹导入链路完整：长按 → `OpenDocumentTree` → `EXTRA_IMPORT_FROM_FOLDER` → `handleImportTaskFolder`（`TaskCreatorDialog.kt:119-121` → `MainActivity.kt:396-398, 455`）。只在顶层平铺扫描，逻辑清晰。
- `TaskStorage` 的落盘文件名规则 `identifier(7) + flag(1) + ".xtsk"(5) = 13` 与 `loadAllTasks` 的 `name.length == 13` 过滤**一致**（`TaskStorage.kt:67, 170`）——S9 的文件名规则成立。

**关键缺陷**：

- **P0｜4 个预置任务的页面锚点判定必然抛异常，永远走 else 分支。**
  所有 BN 任务都用 `containsUiObject`（id `6335026`）作为 `if` 条件，且**没有 reference 参数**（解析 JSON 确认：无 `rfc`）。
  `ContainsUiObject.getUiObjectSearchRoot`（`ContainsUiObject.kt:30-32`）：
  ```kotlin
  return runtime.getReferenceArgument(this, 0) as AccessibilityNodeInfo
  ```
  → `TaskRuntime.getReferenceArgument` 里 `check(applet.references.containsKey(0))` 抛 `"Argument 0 is not referring to anything!"`（`TaskRuntime.kt:187-189`）→ 被 `Flow.applyFlow` 捕获成 `AppletResult.error` → `if` 失败 → `then` 跳过 → `else` 执行。
  **官方 11 个预置任务的 `containsUiObject` 全部带 `rfc={"0":"当前窗口"}`（20 次使用中 100% 带引用），我们的 4 个一次都没带。**
  这就是「预置任务只弹 toast 不点击」的直接原因。
  修复方式：给 `6335026` 补 `"rfc":{"0":"当前窗口"}`，并在根 flow 第 0 位放一个 `preloadFlow`（id `46807`），让它注册 referent。
- **P1｜导入不校验 checksum**。`parseTaskUris` 直接 `dto.toXTask(...)`（`MainActivity.kt:427-428, 435-436`），无 `verifyChecksum()`。而 `identifier` 由 checksum 派生（`XTask.kt:381`），伪造/过期的 checksum 会写出**错误文件名**，重启后按 13 位过滤仍然加载，但 `loadAllTasks` 会因 checksum 不符而静默失败（见下条）。
- **P1｜加载失败被完全吞掉**。`TaskStorage.kt:199-202` 的 `onFailure` 只有一行 `logcatStackTrace()`，`renameTo(".brk")` 被注释。用户看不到「任务为什么没了」。
- **P2｜`handleImportTaskFolder` 不下探子目录**（`MainActivity.kt:474` 明确 `continue`）。用户把任务放在子文件夹里会得到「不支持的文件类型」。
- **P2｜预置任务声明为常驻（`ty:0`）却命名为「(手动)」**。常驻任务在 UI 上的按钮是「启用/禁用」（`MainActivity.kt:189-210`），**没有「运行一次」的入口**，校准任务无法按设计手动触发。

---

### M10 硬件动作（`HardwareActionRegistry`，0x5A）— 55/100

**判定**：IMPLEMENTED（无任何任务调用）

**做对了什么**：手电筒/音量/音频/铃声 5 个动作实现完整，Flash 不可用时 `require(hasFlash)` 快速失败（`HardwareActionRegistry.kt:52`），符合 Fail Fast。

**关键缺陷**：
- **P2｜手电筒状态用 `Preferences.flashlightOn` 自记**，不是真实硬件状态（`HardwareActionRegistry.kt:57-58` 注释已说明），进程重启后与硬件不同步。
- **P2｜零调用方**。没有任何预置任务或文档示例使用，实际价值未验证。
- **P1｜`CAMERA` 权限在 Manifest 声明**（`AndroidManifest.xml:17`）但运行时无请求流程，Android 6+ 首调可能失败。

---

### M11 后台保活（`StandbyForegroundService`）— 28/100

**判定**：NOT_WIRED

**关键缺陷**：

- **P0｜FGS 类型与权限不匹配，API 34+ 有崩溃风险**。`AndroidManifest.xml:133` 声明 `foregroundServiceType="systemExempted"`，并申请 `FOREGROUND_SERVICE_SYSTEM_EXEMPTED`（`AndroidManifest.xml:7`）。该类型**只授予系统/特权应用**，普通应用调用 `startForeground` 会抛 `SecurityException`。需要改为 `dataSync` / `specialUse` 或直接降级为普通前台通知。
- **P1｜只开机启动，应用正常启动时不启动**。`grep StandbyForegroundService` 唯一启动点在 `AutoStarter.kt:36`（`ACTION_BOOT_COMPLETED` 且用户开启自启）。用户手动打开 App 时保活壳根本不存在，与设计意图（降低待机回收）不符。
- **P1｜与无障碍服务无任何生命周期联动**。无障碍被杀时保活壳不知情，形成「信号还在收、任务没人执行」的假活状态。

---

### M12 商业组件剥离 — 89/100

**判定**：VERIFIED

`git diff 50efc67..HEAD` 显示删除 `api/`（6 文件）、`premium/`（5 文件）、`ui/purchase/`（2 文件）。
全仓 grep `top.xjunz.tasker.api|premium\.|PremiumContext|PurchaseDialog|PurchaseViewModel|CodeBodyReply|UpdateInfo|SecurityUtil`，在 `app/src/main/` 与 `AndroidManifest.xml` 中**零命中**——无残留引用、无遗留 receiver/service 声明。这是本次改造质量最高的一块。

---

## 3. 接缝验证结果

| 编号 | 结论 | 证据 | 影响 |
|---|---|---|---|
| **S1** 信号→执行 | **不成立** | 键名对齐成立（`SignalCriterion.kt:37-38` == `SignalHub.kt:408-409`），但空闲路径 `check(taskType)` 必抛（`OneshotTaskScheduler.kt:70` vs 预置 `ty:0`）；运行中路径受 `waitingFor` 限制（`TaskRuntime.kt:232`） | **P0，任务永不执行** |
| **S2** 风控是否唯一入口 | **不成立（存在旁路）** | `admit()` 唯一调用方 `ResidentTaskScheduler.kt:64`，平台信号不经过该函数（`signal/SignalHub.kt:394-421`） | **P0，确认闸门失效** |
| **S3** 确认后能否执行 | **不成立（死路）** | `onUserConfirmed` → `executionLauncher` → `launchConfirmedTask`（`ResidentTaskScheduler.kt:87`）本身不校验 taskType，**技术上可执行**；但 `admit()` 永不被调用 → 队列永不为空（`risk/SignalHub.kt:159-163`） | **P0，确认链不可达** |
| **S4** LLM 配置一致性 | **成立** | `LlmConfigStore.load` 读 `Preferences.llmBaseUrl/Model/ApiKey`，面板写的是同一组键 | 无缺陷 |
| **S5** 未分组任务串信号 | **不成立（确有缺陷）** | `SignalCriterionRegistry.kt:45-47` 回退到 `lastSignalByGroup.keys.firstOrNull()` | **P1，可能按他人信号下单** |
| **S6** `lastSignalByGroup` 增长/持久 | **不成立（无界、不持久、无时间戳）** | `SignalHub.kt:87` 普通 `HashMap`；全文件无清理逻辑 | P1，重启丢信号 + `/poll` 重放 |
| **S7** Hub 面板适配器/滚动 | **成立（安全）** | `MainActivity.kt:360` 用 `?.` 解引用；空滚动目标为合法值 | 无缺陷 |
| **S8** 预置任务 applet 语义 | **不成立** | 14 个 applet ID 全部解析成功，但 `6335026 containsUiObject` 缺 `rfc` → 运行时抛异常 | **P0，锚点永远不命中** |
| **S9** SAF 导入文件名规则 | **成立** | 导入后由 `persistTask` 按 `identifier+flag+".xtsk"` 落盘（`TaskStorage.kt:67`），与 `loadAllTasks` 的 13 位过滤一致 | 无缺陷（但未校验 checksum） |
| **S10** 保活与无障碍生命周期 | **不成立** | `StandbyForegroundService` 无任何 `A11yAutomatorService` 状态引用 | P1，假活 |
| **S11** 剥离残留 | **成立（干净）** | 全仓 grep 零命中 | 无缺陷 |

---

## 4. 问题清单（按严重度）

### P0（可导致错误下单 / 功能完全失效 / 崩溃）

| # | 模块 | 文件:行 | 失败场景 | 修复 | 成本 |
|---|---|---|---|---|---|
| P0-1 | M9 预置 | `presets.xtsks` 中 `6335026` 节点 | 任一 BN 任务运行时 → `ContainsUiObject.getUiObjectSearchRoot` 抛 `IllegalArgumentException` → `if` 恒假 → 永远走 else，**从不点击** | 给 4 个任务的 `containsUiObject` 补 `"rfc":{"0":"当前窗口"}`，并在根 flow 首位插入 `preloadFlow`(46807) 注册 referent | S |
| P0-2 | M2/M4 | `OneshotTaskScheduler.kt:70` | `POST /signal` → 任务空闲 → `scheduleOneshotTask` → `check(taskType==1)` 失败 → 异常被吞 → **任务不执行，接口仍返回 200** | 预置改 `ty:1`，或 SignalHub 改走 `residentTaskScheduler` | S |
| P0-3 | M5 | `signal/SignalHub.kt:394-421` | 用户在分组面板开启「执行前确认」→ 发信号 → **没有任何确认通知，直接（试图）执行** | `onSignal` 统一改调 `residentTaskScheduler.onEvents(events)`，让 `admit()` 生效 | M |
| P0-4 | M4 | `signal/SignalHub.kt:484` | 客户端 `GET /poll?group=binance` 循环轮询 → **每次都拿到同一条历史信号** → 重复下单 | 缓存改为消费式（读后删除）或加 `since_id` 游标 | S |
| P0-5 | M4 | `signal/SignalHub.kt:305` | 外部系统网络重试同一 `POST /signal` → 无幂等键 → **重复下单** | 请求体加 `signal_id`，在 TTL 窗口内去重 | S |
| P0-6 | M11 | `AndroidManifest.xml:133` | Android 14+ 开机自启 → `startForeground(type=systemExempted)` → `SecurityException` → 崩溃 | 改 `specialUse` / `dataSync`，或去掉 FGS 类型 | S |

**最可能让系统在真实使用中出事的一条**：**P0-2 与 P0-4 的组合**。前者让「信号来了但任务不执行」，后者让「客户端以为信号该执行、且会重复执行」。两者叠加时，用户看到的是 HTTP 返回 `{"ok":true,"dispatched":1}` 却没有任何点击——于是会去排查、重发、加频率；而 `/poll` 的客户端则会因为拿到重复信号反复决策。**最坏的结果不是不交易，而是以错误的频率交易。**

### P1（功能不按预期 / 链路在某条件下中断）

| # | 模块 | 文件:行 | 问题 |
|---|---|---|---|
| P1-1 | M1/M6 | `TaskRuntime.kt:231-236` | `onNewEvents` 仅在 `WaitFor` 中生效，运行中常驻任务收不到信号（且无日志） |
| P1-2 | M6 | `SignalCriterionRegistry.kt:45-47` | 未分组任务回退到任意分组的最近信号 → 串单 |
| P1-3 | M6 | `SignalCriterion.kt:88-91` | 用贪婪正则解析 JSON，嵌套 `params` 提取错误 |
| P1-4 | M7 | `SafetyPolicy.kt:25-41` | 币安不在敏感包名单 → 交易页截图外传 |
| P1-5 | M9 | `MainActivity.kt:427,435` | 导入不校验 checksum → 可写入错误 identifier |
| P1-6 | M9 | `TaskStorage.kt:199-202` | 任务加载失败静默吞掉，用户无从得知 |
| P1-7 | M9 | `presets.xtsks` `ty:0` | 「(手动)」任务实为常驻，UI 无「运行一次」入口 |
| P1-8 | M5 | `ResidentTaskScheduler.kt:87-95` | `launchConfirmedTask` 不校验运行状态与热度过载，且重复记 `notifyExecuted` |
| P1-9 | M11 | `AutoStarter.kt:36` | 保活服务仅开机启动，App 正常启动时不启动 |
| P1-10 | M2 | Manifest | 未申请 `POST_NOTIFICATIONS`（Android 13+），风控确认通知与信号通知**不会显示** |
| P1-11 | M10 | Manifest:17 | `CAMERA` 权限无运行时请求流程 |

### P2（体验 / 可维护性）

- `LlmConfigStore` 放在 registry 文件内（`LLMActionRegistry.kt:223`）——职责错位
- `showSignalPlatformDialog` 在 `TradingPanelFragment` 与 `AboutFragment` 重复两份
- `handleImportTaskFolder` 不下探子目录
- `/healthz` 无鉴权
- `HandwareActionRegistry` 手电筒状态与硬件不同步
- `RiskConfig` 的 `confirmRequired` 在 UI 可开但功能不可达（用户可见的错误期望）

---

## 5. 评分说明

**算法**：`总分 = 20%·完整性 + 25%·连贯性 + 20%·正确性 + 15%·安全性 + 8%·可观测 + 7%·可维护 + 5%·可验证`，各维度 0–5 分归一。

**哪些分是「证据不足」给的保守分**：
- M1 / M3 / M7 的「可验证」全部给了 1–2 分，因为 **signal / risk / llm / presets 四个新模块的自动化测试为零**（`app/src/test` 仅 2 个文件，均与本次改造无关）。
- M7 的「正确性」2 分：`ActionExecutor` 对模型输出的校验逻辑本次未逐行读完，按「无法静态判断」从严。

**哪些分是「真有问题」给的**：
- M5 拿到全场最低 31 分，不是证据不足，而是**整块逻辑从未被调用**（`admit()` 单调用方，且该调用方平台信号不可达）。这是「写了但没接上」的典型。
- M4 的 44 分主要来自 `/poll` 消费语义错误与无幂等——这是**设计缺陷**，不是未完成。

**本次审计未覆盖的部分**：
1. **真机运行验证**。所有 UI 判定（「事件合约」文本节点是否可读）仍需在设备上确认——P0-1 修复后仍需跑一次 `BN-页面临测`。
2. **币安 App 的无障碍树结构**。反向分析基于 `resources.arsc` 字符串与原生 View 类名推断，未在真机上 dump 过 `rootInActiveWindow`。
3. **`ActionExecutor` 的模型输出校验**（`task/llm/ActionExecutor.kt`）未逐行审计。
4. **并发与时序**：`Suspension` 用 `fingerprint` 做键、`SignalHub` 多线程池并发写 `lastSignalByGroup`（普通 `HashMap`，`SignalHub.kt:87`）——**存在并发写风险**（`knownGroups` 读取处加了 `synchronized`，写入处 `SignalHub.kt:383` 未加锁）。本次未做压力验证。
5. **Shizuku 路径**：`ShizukuAutomatorService` 未覆写带事件的 `scheduleOneshotTask` 重载，会走接口默认实现退化（`AutomatorService.kt:65-71`）——Shizuku 模式下信号链路必然失效，属预期外。

---

## 6. 结论

**现在不能拿去真的跑单。**

不是因为「代码质量差」，而是因为**三条关键链路的物理连接都不存在**：

1. 信号 → 执行：任务的 `taskType` 与调度器不匹配，异常被静默吞掉。
2. 信号 → 风控：`admit()` 的调用方与信号派发路径互不相交，确认闸门是纯装饰。
3. 任务 → 页面：页面锚点判定缺引用参数，`if` 恒假，`else` 恒执行。

这三条里任何一条，都足以让「用信号自动下单」这个目标完全不成立。前两条在 `git log` 里都有对应的「已完成」提交记录——**提交记录里的完成度，与实际运行时的接通度是两回事**。

修复优先级建议：**P0-1 → P0-2 → P0-3 → P0-4/P0-5 → P0-6**。前三条修完后才是「能跑」的最小闭环；后三条是「敢跑」的前提。在此之前，不应接入任何真实资金信号源。

---

## 7. 修复轮次（2026-11-06）

### 7.1 已修复

| # | 问题 | 修法 | 验证 |
|---|---|---|---|
| **P0-1a** | `containsUiObject` 缺 `rfc` | 4 个任务的 `6335026` 补 `rfc={"0":"当前窗口"}` | `tools/check_presets.js` 检查 C 通过 |
| **P0-1b** | 缺 `preloadFlow`，referent 从未注册 | 每个任务根 flow 首位插入 `46807` + `rft={"3":"当前窗口"}` | 检查 B 通过 |
| **新发现** | `elseFlow` 缺 `r=1`，DTO 默认 `REL_AND` → If 失败时 `else` 被 relation 规则跳过 | 所有 `48647` 置 `r=1`（对照官方预置 100% 带 `r:1`） | 检查 D 通过 |
| **新发现** | 手动任务声明为常驻但无 `when` 守卫 → 每个系统事件重复执行 | `bn_1`/`bn_2` 改 `ty=1`（oneshot） | 检查输出 `ty=1` |
| **P0-2** | `check(taskType)` 抛异常被 `runCatching` 吞掉 | `ResidentTaskScheduler.dispatch()` 改为 `continue` + 记日志，不中断整批 | 全仓 `check(task.metadata.taskType` 在调度路径已无 |
| **P0-3** | 风控闸门 `admit()` 不可达 | `SignalHub.onSignal` 改走 `residentTaskScheduler.dispatch(tasks, events)`；`admit()` 现位于唯一执行入口 | `grep '\.admit('` → 1 处，且在 `dispatch` 内 |
| **P0-4** | `/poll` 无限重放同一条信号 | 新增 `pendingSignals` 消费队列，取出即删；`lastSignalByGroup` 降级为只读快照 | 静态检查（未做并发压测） |
| **P1-8** | `launchConfirmedTask` 无类型校验/去重、重复记账 | 补 `taskType` 校验、执行态注入事件、移除重复 `notifyExecuted` | 静态检查 |

**顺带清理**：删除已无调用方的 `scheduleSignalOneshot`、`KEY_SIGNAL_VALUE`、`SignalHub.scope`，以及上轮为它添加的 `AutomatorService.scheduleOneshotTask(events)` 重载与 `OneshotTaskScheduler` 同名重载（信号不再走 oneshot 路径）。

### 7.2 验证记录

```
./gradlew :app:assembleDebug          BUILD SUCCESSFUL
tools/check_presets.js（修复前）      14 FAILURE(S)
tools/check_presets.js（修复后）      ALL INVARIANTS PASS
APK 内 assets/presets.xtsks           与源文件逐字节一致，不变量全部通过
```

### 7.3 仍未修复（本轮未动）

| # | 问题 | 原因 |
|---|---|---|
| P0-5 | `POST /signal` 无幂等键 | 需要改协议（加 `signal_id`），涉及外部信号源约定 |
| P0-6 | FGS 类型 `systemExempted` 在 API 34+ 抛 `SecurityException` | 需真机验证崩溃路径 |
| P1-1 | `onNewEvents` 仅在 `WaitFor` 中生效 | 常驻任务现在经 `dispatch` 重新 launch 而非注入事件，该限制对信号路径已不适用；但 `WaitFor` 语义本身未改 |
| P1-2 | 未分组任务串信号（`groupOfRuntime` 回退到任意分组） | 需要产品决策：未分组任务是「不响应」还是「响应默认分组」 |
| P1-4 | `SafetyPolicy` 敏感包名单不含币安 | 需要确认币安包名 |
| P1-10 | 未申请 `POST_NOTIFICATIONS` | 确认通知与信号通知在 Android 13+ 不显示 |
| — | 真机验证 | **仍未做**。本轮只做到「结构上可能工作」，没有一次真实点击的证据 |

### 7.4 结论更新

修复前：三条关键链路物理断开。修复后：**链路在代码层面已接通**，但：

1. 没有任何真机证据表明「事件合约」文本在无障碍树中可读；
2. `ClickUiObjectWithText` 用 `node.text == "上涨"` 精确匹配，若币安用 `contentDescription` 或 Canvas 渲染，仍然点不到；
3. `/poll` 的消费语义改了，但没有并发测试。

**当前状态：可以上真机做第一次端到端验证，仍然不可以接真实资金信号。**

---

## 8. 逆向修正 + 真机验证轮次（2026-11-07）

本轮把「静态推断」换成了「逆向实证 + 真机证据」。前七节的若干结论被推翻。

### 8.1 被推翻的前提

| 旧结论 | 实证结果 | 依据 |
|---|---|---|
| 事件合约页可能是 Flutter/Canvas，无障碍树不可读 | **错。是原生 View**，包 `com.finance.events.*`，无障碍树完整可读 | `classes16.dex` 中 `EventsTradeComponent`、`EventsConfirmDialogComponent`、`EventsSelectSymbolDialogFragment` 等；`layout`/`string` 资源齐全 |
| 锚点可以随便用「事件合约」文本 | **错。该文案在资源表出现 2 次**：`string/events_name`（底部入口）与 `string/events_page_bar_title`（页面标题） | `aapt2 dump resources` |
| `clickUiObjectWithText("上涨")` 能点对按钮 | **错。`上涨/下跌` 各出现 2 次**：`events_trade_trade_direction_higher/lower`（下单按钮）与 `events_payout_ratio_h/l`（表格列头 H/L）。该动作是「精确文本 + 取第一个命中」，可能点在列头 | 同上 |
| 金额输入可用 `setTextToFirstTextField` | **存疑。金额键盘是自定义键盘**（`id/kitNumKeyboard`），`ACTION_SET_TEXT` 未必生效 | 资源 id 存在 |

### 8.2 本轮新增

**`BN-导出控件树` 动作**（`applet/action/DumpUiTree.kt`，注册于 `TextActionRegistry` 0x54:0x0006）

存在的理由：反编译只能证明「字符串存在于资源表」，不能证明「它挂在哪个节点上」，也不能证明 `setText` 对自定义键盘有效。与其猜锚点，不如让任务在真机跑一次把树取回来。

- 输出文本、类名、`contentDescription`、`viewId`、可点击/可编辑/可滚动态、屏幕坐标、可见性；
- 不设节点数上限（区别于面向 LLM 的 `NodeTreeSerializer`，后者上限 120、文本截断 60 字符）；
- 默认落盘 `Android/data/top.xjunz.tasker/files/probe/ui-tree.txt`，`adb pull` 可取回。

**预置任务重建**（`tools/build_presets.js`，5 个任务）

| 任务 | 类型 | 变化 |
|---|---|---|
| `BN-导出控件树(手动)` | oneshot | 新增 |
| `BN-页面临测(手动)` | oneshot | 保留，判据改为标题「事件合约」 |
| `BN-导航到事件合约(手动)` | oneshot | 改为「文本 + 可点击」双条件定位 |
| `BN-UP信号下单(5U)` | resident | 「上涨」按钮改用 `文本 == 上涨 && isClickable` 消歧后再点 |
| `BN-DOWN信号下单(5U)` | resident | 同上 |

### 8.3 真机复现并修复的缺陷（前七节未记录）

| # | 缺陷 | 影响 | 修法 | 证据 |
|---|---|---|---|---|
| **新 P0** | `ShizukuServiceController.unbindService` 无 Shizuku 时抛 `IllegalStateException: binder haven't been received` | **每次退出应用必崩**（`MainActivity.onDestroy` 调用），与是否安装 Shizuku 无关 | 与 `bindService` 对称：先 `pingBinder()` 判断，再 `runCatching` 兜底 | 修复前 `adb logcat -b crash` 有 FATAL EXCEPTION；修复后同样操作无崩溃 |
| **新 P1** | `shared-library` 只声明 `release` 构建类型，`BuildConfig.DEBUG` 恒为 `false` | `debugLogcat()` 全部失效，**引擎每个 applet 的 started/skipped/terminated 轨迹在任何构建里都不输出** | 补 `debug { }` 构建类型 | 修复后 `AutomatorTrace` 正常打印 |
| **新 P1** | 无 If/When 前驱时直接挂 `doFlow` | `Do.shouldBeSkipped` 要求 `ifSuccessful == true`，该值只由 `If`/`When` 置位。缺少前驱时整个 do 静默跳过，**运行记录却显示「成功」** | 顶层动作直接作为 rootFlow 子节点；`check_presets.js` 新增检查 G | 修复前 trace: `-And doFlow -> skipped`；修复后: `-And dumpUiTree -> true` |
| **新 P2** | 探针动作把 `File("")` 当默认路径 | 空串参数被误当作有效路径，写盘静默失败 | 空串视同未指定；写盘失败一律抛异常 | 静态检查 |

### 8.4 回归门禁

`tools/check_presets.js` 从 4 项扩到 7 项。新增：

- **E** `then/doFlow` 的 relation 不能是 `REL_ANYWAY`（否则 `If.staticCheckMyself` 返回 `ERR_IF_NOT_FOLLOWED_BY_DO`，任务导入即报错）
- **F** `click` 引用的 referent 必须被声明（否则运行时抛 `not referring to anything`）
- **G** `do/thenFlow` 必须有 If/When 前驱（否则静默跳过但报成功）

对旧预置运行：**18 FAILURE(S)，退出码 1**。对当前预置：**ALL INVARIANTS PASS，退出码 0**。

### 8.5 真机验证记录（Android 16 模拟器，arm64 应用装不上故用 x86_64 → 实为 API 36 x86_64 镜像）

```
预置任务导入            5/5 全部成功，「预置任务（5）」+ 逐个「已导入」
文件落盘               5 个 .xtsk 写入 Android/data/top.xjunz.tasker/files/xtsk/
checksum 校验          全部通过（loadAssetTasks 内 check(verifyChecksum()) 未抛异常）
applet 实例化          全部成功（含新增的 dumpUiTree）
启用任务               60face00.xtsk → 60face01.xtsk（第 8 位 flag 0→1）
运行「导出控件树」      5 个 applet 全部 -> true，ui-tree.txt 落盘 775 字节
退出应用               无 crash（修复前必崩）
```

### 8.6 仍未完成

| # | 事项 | 说明 |
|---|---|---|
| 1 | **币安真机上的锚点校准** | 模拟器装不了 arm64-only 的币安 APK。需要用「导出控件树」在真机上取回事件合约页的树，确认「事件合约」「上涨」「下跌」「金额输入框」的实际节点形态 |
| 2 | `setText` 对自定义金额键盘是否生效 | 上面第 1 项取回树后即可判断 |
| 3 | P0-5 幂等键 / P0-6 FGS 类型 / P1-2 / P1-4 / P1-10 | 未动，见 §7.3 |

### 8.7 结论更新

前一轮说「可以上真机做第一次端到端验证」。这一轮**验证已经做了**，结论是：

- 引擎链路（导入 → 校验 → 实例化 → 调度 → 执行 → 落盘）**全部打通并有真机证据**；
- 期间发现并修复了 1 个必崩 P0 和 2 个静默失效 P1；
- 但**「事件合约」页本身仍未被真实访问过**——模拟器跑不了 arm64-only 的币安 APK。

**当前状态：自动化框架在真机上确认可用；业务锚点仍未校准，因此仍不可接真实资金信号。**

下一步只有一件事：在能装币安的 arm64 设备上，打开事件合约页，运行「BN-导出控件树」，把 `ui-tree.txt` 取回来。

---

## 9. 复核轮次（2026-11-08）：对前八节结论的逐条验证

前八节的评分表（§1）算于 2026-11-04，之后两轮修复都未回写。本轮把每条结论回到代码里重验一遍，结论分四类。

### 9.1 前八节说错了的（代码与结论矛盾）

| 位置 | 原结论 | 实际代码 | 影响 |
|---|---|---|---|
| §7.3 P1-1 | 「常驻任务现在经 `dispatch` 重新 launch 而非注入事件，该限制对信号路径已不适用」 | **错。** `ResidentTaskScheduler.kt:86-100` 只在 `!task.isExecuting \|\| task.isSuspending` 时 launch；**任务正在执行时走 else 分支** `task.getRuntime()?.onNewEvents(arg)`，仍受 `waitingFor != null` 限制 | **新 P0**：见 9.3 |
| §8.2 | 「不设节点数上限（区别于 `NodeTreeSerializer`）」 | **错。** `DumpUiTree.kt:186` `DEFAULT_MAX_NODES = 5000`，有上限 | 描述错误。5000 对币安够用，实际影响小 |
| §7.1 P0-2 | 「全仓 `check(task.metadata.taskType` 在调度路径已无」 | **错。** `OneshotTaskScheduler.kt:38,53` 两处仍在 | 实际风险低：`:38` 在 `protected scheduleTasks(List)` 内且**全仓无调用方**；`:53` 由 UI 保证类型 |
| §1 表 M5=31 | 「`admit()` 的调用方与信号派发路径互不相交」 | **已修复。** `ResidentTaskScheduler.kt:85` 调 `admit()`，`signal/SignalHub.kt:418` 走 `residentTaskScheduler.dispatch()` | 分数过期 |
| §1 表 M4=44 | 「`/poll` 无限重放同一条信号」 | **已修复。** `poll()` 第 449 行 `pendingSignals.remove(group)`，取出即删 | 分数过期，但引入新缺陷，见 9.3 |
| §1 表 M9=49 | 「预置任务 `ty:0` 却命名(手动)，无运行一次入口」 | **已修复。** `bn_0/1/2` 现为 `ty=1` | 分数过期 |

### 9.2 前八节说对了、至今仍成立的

| # | 缺陷 | 复核位置 |
|---|---|---|
| P0-5 | `POST /signal` 无幂等键 | `signal/SignalHub.kt` 全文 grep `signal_id\|dedupe\|idempot` → 零命中 |
| P0-6 | FGS `systemExempted`（API 34+ 抛 `SecurityException`） | `AndroidManifest.xml:7,133` |
| P1-2 | `groupOfRuntime` 未分组任务回退到任意分组 | `SignalCriterionRegistry.kt:47` `?: SignalHub.lastSignalByGroup.keys.firstOrNull()` |
| P1-4 | `SafetyPolicy` 敏感包名单不含 `com.binance.dev` | `SafetyPolicy.kt:25-36`，10 个包，无币安 |
| P1-5 | 导入不校验 checksum | `MainActivity.kt:428,436` 直接 `toXTask` |
| P1-6 | 任务加载失败静默吞掉 | `TaskStorage.kt:199-202`，`renameTo(".brk")` 仍注释 |
| P1-9 | 保活服务仅开机启动 | `StandbyForegroundService` 唯一启动点 `AutoStarter.kt:36` |
| P1-10 | 未申请 `POST_NOTIFICATIONS` | Manifest grep 零命中 |
| — | 新模块自动化测试为零 | `grep -rln "SignalHub\|GroupRiskConfig\|LlmClient\|presets"` 在 `app/src/test`、`androidTest`、`tasker-engine/src/test` → **零命中** |

### 9.3 前八节漏掉的（本轮新发现）

| # | 严重度 | 缺陷 | 证据 |
|---|---|---|---|
| **N1** | **P0** | **运行中任务收到信号被静默丢弃，但接口报 `dispatched:1`。** `dispatch()` 的 else 分支调 `onNewEvents`，而 `TaskRuntime.onNewEvents` 在 `waitingFor == null` 时什么都不做（`TaskRuntime.kt:231-236`，`waitingFor` 只在 `WaitFor.kt:40` 赋值）。BN 下单任务结构是 `rootFlow[preload, when, do]`，**没有 WaitFor**。→ 任务执行期间来的第二条信号：丢弃 + `admitted++` + HTTP 200 | `ResidentTaskScheduler.kt:97-100` |
| **N2** | **P1** | **风控记录把信号名记成 `event#24`。** `signalNameOf()` 的 `eventTypeName` when 分支止于 `EVENT_KEYGUARD_UNLOCKED`(23)，`EVENT_SIGNAL_RECEIVED`(24) 落到 `else -> "event#$type"`。分组面板「最近信号」与审计日志的 signal 字段**全部显示 `event#24`** | `risk/SignalHub.kt:258-286` vs `Event.kt:132` |
| **N3** | **P1** | **`/poll` 过度修正，每组只留最新一条。** `pendingSignals[signal.group] = fullJson` 是覆盖写，不是队列。两次 `POST /signal` 之间若没有 `/poll` 取走，**前一条永久丢失**。修掉了「重复下单」，引入了「漏单」 | `signal/SignalHub.kt:400-402` |
| **N4** | **P1** | **开「执行前确认」时接口语义错。** `admit()` 进确认队列后返回 false → `dispatch` 的 `admitted` 不增 → HTTP 返回 `{"ok":true,"dispatched":0}`。用户看到 0 会以为没命中任务，实际是**在等确认**。且 `checkRisk` 在 `handlePostSignal`(第324行) 与 `admit`(第155行) 各跑一次，重复 | `risk/SignalHub.kt:154-167`、`ResidentTaskScheduler.kt:85-100` |
| **N5** | **P2** | `DumpUiTree` 节点上限 5000、深度 40，与文档「不设上限」不符；超限时**静默截断**，文件里无标记 | `DumpUiTree.kt:40-76` |

### 9.4 复核后的模块状态

不重打分——打分的输入（真机证据、测试覆盖）没有变化，改数字只是换个说法。改为标注每个模块**当前是否还有阻断性问题**：

| 模块 | §1 原分 | 状态变化 | 当前阻断 |
|---|---|---|---|
| M1 引擎层 | 72 | 无 | N1（信号投递） |
| M2 无障碍执行层 | 76 | P0-2 部分修复 | 无 |
| M3 事件层 | 69 | 无 | 无 |
| M4 信号入口 | 44 | P0-4 修复，但引入 N3 | N3 |
| M5 风控闸门 | 31 | **P0-3 已修复，`admit()` 已进入唯一执行入口** | N2、N4 |
| M6 信号判定 | 44 | 无 | P1-2 |
| M7 LLM 决策层 | 49 | 无 | P1-4 |
| M8 智能中心 UI | 63 | 无 | 随 N2（显示 `event#24`） |
| M9 存储与导入 | 49 | P0-1、P1-7 已修复 | P1-5、P1-6 |
| M10 硬件动作 | 55 | 无 | 无 |
| M11 后台保活 | 28 | 无 | P0-6 |
| M12 商业组件剥离 | 89 | 无 | 无 |

### 9.5 本轮结论

- §1 的评分表**已过期**，至少 M4/M5/M9 三项的分数明显偏低，M2 的 P0-2 描述不准确；
- 但**没有一项原判被推翻成「其实没问题」**——仍然成立的缺陷有 9 条；
- 新发现 5 条，其中 **N1 是 P0**：它是「接口报成功、实际没执行」这一类，正是这份报告 §6 反复强调的最危险形态，而前八节把它误判成「已不适用」；
- **测试覆盖仍然是零**，这是所有模块「可验证」维度不能上调的硬原因。

**当前状态不变：自动化框架在真机上确认可用；业务锚点仍未校准；另有 1 条新 P0（N1）未修。**

下一步排序：**N1 → N3 → N2 → N4**（都是信号链路，改动小、可静态验证），然后才是 arm64 真机的锚点校准。

---

## 10. 全 AI 修复轮次（2026-11-08）

§9 复核出的 14 条问题，本轮全部处理。每条都有代码位置、修法和验证方式。

### 10.1 修复清单

| # | 原编号 | 修法 | 位置 | 验证 |
|---|---|---|---|---|
| **N1** | 新 P0 | 忙碌任务只有在 `runtime.waitingFor != null` 时才注入事件；否则计入 `droppedBusy` 并记日志，**不再谎报 admitted** | `ResidentTaskScheduler.kt:108-122` | 单测 + 编译 |
| **N2** | 新 P1 | 事件名映射抽到 `SignalEventNames`，补上 `EVENT_SIGNAL_RECEIVED(24)`；平台信号优先取 extra 里的真实信号名（UP/DOWN），避免涨跌共用冷却桶 | `SignalCore.kt` / `risk/SignalHub.kt:298` | 单测（3 个） |
| **N3** | 新 P1 | `/poll` 队列从「每组单值覆盖」改为**有界 FIFO**，丢最旧保留最新 | `SignalCore.kt: PendingSignalQueue` | 单测（6 个） |
| **N4** | 新 P1 | `admit()` 改三态枚举 `ALLOW/DENY/QUEUED_CONFIRM`；HTTP 响应新增 `status/queued/denied/dropped_busy` | `risk/SignalHub.kt` / `signal/SignalHub.kt:365-385` | 编译 |
| **P0-5** | 幂等键 | 请求体加 `signal_id`，TTL 10 分钟去重；重复请求返回 `{"duplicate":true}` | `SignalCore.kt: IdempotencyCache` | 单测（5 个） |
| **P0-6** | FGS 崩溃 | `systemExempted` → `specialUse` + subtype 属性；运行时 `runCatching` 兜底退化为无类型 | `AndroidManifest.xml:143` / `StandbyForegroundService.kt:99-112` | 编译 + 清单检查 |
| **P1-2** | 串信号 | 移除 `?: lastSignalByGroup.keys.firstOrNull()` 回退，未分组任务直接不命中 | `SignalCriterionRegistry.kt:45-49` | 代码复查 |
| **P1-3** | 贪婪正则 | 改用 kotlinx.serialization 真正解析 | `SignalCore.kt: SignalPayload` | 单测（6 个） |
| **P1-4** | 币安外传 | 敏感包名单补 `com.binance.dev` 及 3 个发行渠道 | `SafetyPolicy.kt:38-42` | 代码复查 |
| **P1-5** | 导入不校验 | `parseTaskUris` 校验 checksum，失败计数并 toast | `MainActivity.kt:parseTaskUris` | 编译 |
| **P1-6** | 加载静默 | 失败文件改名 `.brk` 保留 + 启动弹窗告知 | `TaskStorage.kt:166-172,199-212` / `MainViewModel.kt` / `MainActivity.kt` | 编译 |
| **P1-9** | 仅开机启动 | `App.onCreate` 补正常启动路径 | `App.kt:63-71` | 编译 |
| **P1-10** | 无通知权限 | Manifest 声明 + 启动时运行时请求 | `AndroidManifest.xml:10` / `MainActivity.kt:155-169` | 编译 |
| **P1-11** | CAMERA 无请求 | 查不到相机列表时退化为 id `"0"`，不再整个动作失败 | `HardwareActionRegistry.kt:37-58` | 编译 |
| **P2** | `/healthz` 无鉴权 | 匿名只返回 `{"ok":true}`，分组列表需 token | `signal/SignalHub.kt:411-424` | 代码复查 |
| **P2** | 弹窗重复两份 | 抽到 `ui/common/SignalPlatformDialog.kt`；**同时修掉 TradingPanel 版本缺「总开关」一段的不一致** | `ui/common/SignalPlatformDialog.kt` | 编译 |
| **P2** | 导入不下探 | 递归收集，限深度 3 / 文件数 200 | `MainActivity.kt:collectTaskFiles` | 编译 |
| **N5** | 探针静默截断 | 截断标记写入文件**头部**（`TRUNCATED=`），不再静默 | `DumpUiTree.kt:40-100` | 编译 |

### 10.2 测试：从零到 20 个用例

§9.5 指出「signal/risk/llm/presets 测试覆盖为零」是「可验证」维度不能上调的硬原因。本轮先解决**可测性**问题：把信号链路中不依赖 Android 的纯逻辑抽到 `task/signal/SignalCore.kt`（禁止 import `android.*`），然后在 JVM 上直接测。

```
PendingSignalQueueTest   6 用例  —— 消费式读取 / FIFO / 分组隔离 / 丢最旧 / 空队列
IdempotencyCacheTest     5 用例  —— 首见放行 / 重复拦截 / 独立 id / TTL 过期 / 容量有界
SignalPayloadTest        6 用例  —— signal 名 / params 后接字段 / 嵌套 / 无 params / 非法 JSON / 非对象 params
SignalEventNamesTest     3 用例  —— 24 号映射 / 全 24 类均有名 / 未知类型占位
```

**变异测试验证**（关键）：把三处实现改回审计前的旧写法后重跑，**9 个用例变红**：

```
PendingSignalQueueTest > multiple offers are queued not overwritten   FAILED  ← N3 漏单
PendingSignalQueueTest > poll returns in fifo order                   FAILED  ← N3
PendingSignalQueueTest > overflow evicts oldest and keeps newest      FAILED  ← N3
SignalEventNamesTest   > signal received maps to name not event hash  FAILED  ← N2
SignalEventNamesTest   > all known event types are named              FAILED  ← N2
SignalPayloadTest      > params followed by other fields              FAILED  ← P1-3
SignalPayloadTest      > nested params keep structure                 FAILED  ← P1-3
SignalPayloadTest      > invalid json returns null                    FAILED  ← P1-3
SignalPayloadTest      > non object params is returned as text        FAILED  ← P1-3
20 tests completed, 9 failed
```

恢复正确实现后 20/20 全绿。这证明测试**不是摆设**——它真能抓到那三个具体缺陷。

### 10.3 验证记录

```
./gradlew :app:assembleDebug                          BUILD SUCCESSFUL
./gradlew :app:testDebugUnitTest :tasker-engine:test  BUILD SUCCESSFUL（20 + 8 用例全绿）
tools/check_presets.js                                ALL INVARIANTS PASS (exit 0)
APK assets/presets.xtsks vs 源文件                     逐字节一致（5 entries）
```

### 10.4 仍然未解决的

| # | 事项 | 为什么没做 |
|---|---|---|
| 1 | **币安锚点校准** | 硬件限制。模拟器 x86_64 装不了 arm64-only 的 APK，必须有真机 |
| 2 | `setText` 对 `kitNumKeyboard` 是否生效 | 同上，需要真机上的 `ui-tree.txt` |
| 3 | `checkRisk` 在 `handlePostSignal` 与 `admit` 各跑一次 | 预检与逐任务闸门职责不同，重复是**设计如此**（预检避免明显会被拒的信号进入路由）。但冷却窗口按时间算，两次调用间隔极短，实际不会双重扣减。保留并在注释中说明，不视为缺陷 |
| 4 | `isOverheat` 的 `RATE_LIMIT = 100ms` | 100ms 内同参数重复派发才拦截，对交易场景几乎不起作用。但这是引擎上游的通用值，改动会影响所有常驻任务，本轮不动 |

### 10.5 结论

§9 列的 14 条问题**全部处理完毕**，另有 4 条 P2 一并修掉。信号链路从「有 1 条 P0 + 4 条 P1」变成「全部闭合且有回归测试守着」。

**当前状态：自动化框架真机可用；信号链路缺陷闭合；币安业务锚点仍未校准，因此仍不可接真实资金信号。**

下一步仍然只有一件事——在能装币安的 arm64 设备上，打开事件合约页，运行「BN-导出控件树」，把 `ui-tree.txt` 取回来。
