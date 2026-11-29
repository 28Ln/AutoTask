# AutoTask 全链路审计报告（2026-11-29）

> 外部审计，只读：未改代码 / canon / workflow / 测试，未 reset/checkout，未卸载 `com.ln28.*`。
> 报告内只使用仓库相对路径。证据在 `EVIDENCE/`。

## 0. 一页结论

**5 个数字**

- P0：**1 确定**（PUSH-01 整组放行）+ **1 候选**（EXC-01 新壳无崩溃兜底，按本项目判据只到 P1，边界见 §2.2）
- P1：**20**（`issue-universe.csv` 计数；含 EXC-01、PUSH-02…06、LOG-01…03、EXC-02、DOC-01…07、PAGE-INBOX、PAGE-RUN、CTL-DEVTOOLS 等）
- P2：**8**
- 过期/冲突/无证据主张：**32 条中 19 条非真**（假 13、冲突 5、过期 2、无法判断/无法复验 3；真 8、部分 1）——`canon-conflict-table.csv`
- 建议删除或改写语义的控件：**10**，缺失必需控件：**10**（`control-value-summary.md`）

**3 句话**

1. 今天最可能炸的是**风控确认链**：一组 2 条（含 UP/DOWN 混合）信号在冷却窗口内到达时，用户只看到最后一条，点一次通知“放行”就执行整组 ≤10 条（`task/risk/SignalHub.kt:236-252`、`267-290`）—— 而收件箱里那份“逐条 + 5 秒撤销”的确认，实际**什么都不执行**，既不调用 `onUserConfirmed` 也不记账（`ui/platform/pages/InboxPage.kt:340-353`）。两处语义相反，用户无从判断哪套是真的。
2. 最不可信的文档是 **`TRUTH.md`**：同一个文件里测试口径有三种（§3=51、§4=51、§6=65 app37+engine28），而本轮实测是 **63 唯一 / 77 执行**；`TRUTH.md:100` 与 `AGENTS.md` 仍写“真实 9 任务”，设备实为 **13**。
3. 最该先做的一件事：**把确认/放行改成“一条信号一次确认、一次只放行那一条”**，并让收件箱成为唯一确认入口（见 `NEXT_ACTION.md`）。

**审计覆盖率（诚实）**

| 项 | 覆盖 |
|---|---|
| 14 路由 | 4 个一级页 **E2 实机**（HOME/TASKS/TEMPLATES/TOOLS，亮暗各 1）；10 子页 **E0 静态**（未实机逐个截图，原因见 §8） |
| 旧壳 5 tab | E0 静态 + `getItemCount=5/底栏 5 项` 一致，未实机 smoke |
| 债务 D01–D26 | 26/26 复核（`debt-revalidation.csv`） |
| 主张 | 抽 27 条（`canon-conflict-table.csv`） |
| 控件 | 新壳 56 个 `setOnClickListener` 入账，重点 33 个进 `control-ledger.csv` |

## 1. 基线与方法

| 项 | 值 | 证据 |
|---|---|---|
| 分支 | `feature/ui-platform-v2` | `git branch --show-current` |
| HEAD | `d7e5211` 2026-11-02 | `git log -1` |
| tag | `fusion-v2.1.0` | `git tag --points-at HEAD` |
| 工作区 | 255 项：staged 186 / unstaged 35 / untracked 40 | `git status --short` |
| tracked | 792 | `git ls-files \| Measure -Line` |
| 设备 | `emulator-5554`，API 36，x86_64，非 root，APK 侧载 | `adb shell getprop / id` |
| 构建（缓存） | PASS 13s **全部 UP-TO-DATE**（=0 任务执行，不算证据） | `EVIDENCE/gates/build-test.log` |
| 构建（强制） | **PASS 4m26s / 283 tasks executed** | `EVIDENCE/gates/build-test-rerun.log` |
| 测试 | **63 唯一 / 77 执行 / 0 失败**（app 49 唯一；engine 14 唯一、28 执行） | 解析 `*/build/test-results/**/*.xml` |
| APK | 52,442,874 bytes | `app/build/outputs/apk/debug/app-debug.apk` |
| 门禁 | check_presets / check_repo / check_repo_hygiene **EXIT 0**；两个 validator **PASS、无环、0 重复** | `EVIDENCE/gates/*.log` |

**方法要点**：第一次 `assembleDebug + test` 13s 且 `283 up-to-date` —— 本轮不把它当编译证据，强制 `--rerun-tasks` 重跑得到真实 PASS。设备被 `cn.ln28.*` / `com.ln28.platformcore_server` 反复抢占前台，取证用“launch → dump → 校验 `package="top.xjunz.tasker"` → 否则重试”的循环，只保留校验通过的样本（详见 §8）。

## 2. 日志 / 异常 / 推送

### 2.1 日志

- **LOG-01（P1, E0）** `AppLogger` 只被 **4 个 UI 文件**调用（PlatformMain / PlatformPage / PlatformSubpage / PlatformTaskListSection）。`task/signal`、`task/risk`、`task/runtime`、`service` 全部 `0` 次 —— 交易/风控/调度三条最关键的链**不走统一日志**，只有裸 `logcat()`。`grep -rn AppLogger task/signal task/risk task/runtime` = 0。
- **LOG-02（P1, E0）** 没有任何持久化日志文件，也没有导出/分享入口。`AppConfig.Diagnostics.LOG_RETENTION_DAYS / LOG_MAX_ENTRIES` **零消费者**（全仓唯一出现在定义处）。日志页讲的“7 天 / 2,000 条自动清理最旧记录”是**假承诺**：既没有日志文件，也没有清理任务。
- **LOG-03（P1, E0）** `AppLogger.scoped()` 只带 `traceId`，不带 `taskId/runId/signalId`；`SignalHub` 的请求日志只有 group/signal，没有 `signal_id`（幂等键）。无法只靠 logcat 串起 `signal → task → run`。
- **LOG-04（P2, E0）** 两个 `SignalHub`（`task/signal` 与 `task/risk`）TAG 都是 `"SignalHub"`，检索无法区分入口层与闸门层。

### 2.2 异常

- **EXC-01（P1，不计 P0）** `GlobalCrashHandler.init()` **只在旧壳 `MainActivity.onCreate` 调用**（`ui/main/MainActivity.kt:144`）。`EntryRouterActivity → PlatformMainActivity` 这条**新壳默认路径**没有安装全局 handler；A11y/Standby 服务、HTTP worker 线程也没有。后果：新壳崩溃走系统默认处理器 → 不写 `crash/*.txt`、不弹 `CrashReportActivity`、无环境信息。**为什么不是 P0**：它不造成资金/数据损失，只是“崩溃无现场”。
- **EXC-02（P1, E0）** 崩溃文件写 `app.cacheDir/crash`（`GlobalCrashHandler.kt:36`）—— 系统清缓存即永久丢失；无导出。`run-as` 检查当前 `cache/crash` 不存在（本会话无崩溃）。
- **EXC-03（P2, E0）** 全仓 **80 处** `catch/runCatching` 形态；抽样确认多处降级为布尔或静默（如 `acceptLoop` 失败仅 logcat、`start()` 失败仅 `running=false`，HTTP 无 5xx 上报）。
- **EXC-04（P2, E0）** `AppError` 定义了 `domain/code/userMessage/recoverable`，**全仓零消费者**（除自身）——UI 仍用散落字符串/Toast。

### 2.3 推送（三通道）

**A. 系统通知**
- **PUSH-01（P0, E0）** 风控确认通知：`notification id = group.hashCode()`、`PendingIntent = group.hashCode()`、extent 只有 `EXTRA_GROUP`（`risk/SignalHub.kt:267-290`）。同一分组后到信号**覆盖**前到；点“放行”调用 `onUserConfirmed(group)` **整队执行 ≤10 条**（`risk/SignalHub.kt:236-252`）。用户看到的是最后一条的文本，执行的是整组（可含反向）。
- **PUSH-02（P1, E0）** 取消/超时/执行完成只在该分组 TTL 扫描时 `cancelConfirmNotification`；用户手动清掉通知后，待确认队列仍在内存，不可再发现（除进收件箱）。
- **PUSH-03（P1, E0）** 锁屏内容未设私密，`setContentText` 直接含 group+signal 名（若命名含金额/方向则泄露）。

**B. 信号 HTTP**
- **PUSH-04（P1, E0）** 请求体**无大小上限**：`CharArray(contentLength)` 直接用 `Content-Length` 分配（`signal/SignalHub.kt:250-259`）。`AppConfig.Signal.MAX_BODY_BYTES=64KB` **定义了但从未引用**——注释像是已修，实际是 OOM 面。D06 仍开。
- **PUSH-05（P1, E0）** `ServerSocket.bind(InetSocketAddress(port))` = 绑定**全网卡**（`signal/SignalHub.kt:157`）；明文 HTTP；token 存普通 SharedPreferences（`Preferences.kt` `signalToken`）。UI 却显示 `127.0.0.1:8765`（`pages/SignalPage.kt:74`），**页面说“仅本机”，服务实际对局域网开放**——这是文案与行为的直接冲突。D07 仍开。
- **PUSH-06（P1, E0）** 执行器死掉时 `dispatch` 返回全 0（`signal/SignalHub.kt:480-485`），HTTP 200 `status:"no_task"`，与“真没任务”不可区分。D14 仍开。
- **PUSH-07（P2, E0）** `/poll` 队列溢出丢最旧只 logcat 一行，无 429/持久化（`D13`）。

**C. 站内崩溃上报**：**无**。只有 `cacheDir/crash/*.txt`，无分享/反馈入口；用户无法带走“崩溃文件 + 最近日志 + 当前任务”。

### 2.4 状态机（节选）
`push-state-machine.md` 有完整版。关键缺口：`received → ... → confirmed` 中 **confirmed 之后是“整组放行”而非“逐条”**；`succeeded/failed` 不产生任何持久记录；`notified` 无“用户已读”。

## 3. 文档 / 真值 / 台账 / 蓝图 / 卫生 / 债务

**最重的一条是卫生**：
- **HYG-01 / DOC-01（P1, E1）** `git ls-files docs` 只有 2 个文件（`docs/AUDIT_PROMPT.md`、`docs/AUDIT_REPORT.md`）。**`docs/00-canon/`（四件套+INDEX）、`AGENTS.md`、`design/`、`workflow/` 全部 `??` 未跟踪**。`check_repo_hygiene.js` 用 `fs.existsSync` 判 canon 存在（不是 tracked 集合），所以门禁 PASS——“唯一事实源”根本不在版本库里。D09 的描述（“修复停留工作区”）**低估了**：连 canon 本身都没入库。
- **DOC-02（P1）** 测试口径三种：TRUTH §3(51)、§4:102(51)、§6:145(65 app37+engine28)；LEDGER D08(65)；**实测 63 唯一（app 49 + engine 14）/ 77 执行**。
- **DOC-03（P1）** `TRUTH.md:100`、`AGENTS.md §7` 写“真实 9 任务”；设备/任务页实为 **13 TASKS · 2 GROUPS**（PROGRESS G3 已记 9→13）。TRUTH 未回填。
- **DOC-04（P1）** `workflow/ui-platform-v2-tasks.json` **30/30 条仍有 `estimate`**（`0.5d`…`2.5d`），与 `AGENTS.md §4`/PROGRESS H3“移除 estimate”冲突；validator 不检查该字段。
- **DOC-05（P1）** G4 Gate 命令 `design/final/workflow/screenshot-regression.ps1` **不存在**（脚本在 `workflow/ui/`），任务 `AT-UI-028.files` 同样指向不存在路径 → G4 Gate 不可执行。
- **DOC-06（P1）** G3 记 PASS，但 G3 退出标准“logs → run → failed-step retry”未实现：`RunPage.confirmRerun` 的确定按钮只 `openSubpage(DETAIL)` + 复述 confirm 文案，**不新建运行**（`pages/RunPage.kt:205-208`）。
- **DOC-07（P1）** `INDEX.md §6`、`AGENTS.md §7` 写“G3 READY（008/009/013）”；`PROGRESS.md` 写“G3 PASS（9/9）”。两份 canon 对同一 Gate 结论相反。
- **DOC-08（P2）** 任务 `files` 普遍过期：`AT-UI-008` 列 `ui/templates/`、`fragment_templates.xml`、`ui/TaskStorage.kt`（均不存在），真实落在 `task/import/TaskImporter.kt`、`ui/platform/pages/TemplatesPage.kt`。
- **DOC-09（P2）** TRUTH 引用的全部 E2 截图存 `build/ui-evidence/`（gitignored），仓库外不可复验——证据不可累积。
- **DOC-10（P2）** TRUTH §5 写“约 248 行 / 172 staged”；实测 255 / 186。

**债务复核**（详见 `debt-revalidation.csv`）：**26 条全部仍开**，无一可关。要点：
- **D05 已读码确认**：`ResidentTaskScheduler.kt:124-151` 逐任务 `admit→launch`，`notifyExecuted(group)` 在 `launch { }` 内异步执行；同组第二个任务的 `checkRisk` 先于第一次计数完成 → 冷却/预算挡不住同批，一次信号两次执行。
- D06 被 AppConfig 的常量“伪装成已修”（常量无消费者）——**误导**。
- D04/D14/D15/D19（`ArgumentsEditorDialog.kt:141 TODO()` 仍在）/D24/D25/D26 均**原样存在**。
- D08 比记录更差：关键接线的唯一的“覆盖”是两个纯函数状态机（InboxConfirmController、SignalCore），**admit/dispatch/HTTP 解析/UI 均 0 测试**。

## 4. 页面审计（4 实机 + 10 静态）

| 路由 | 判决 | 关键问题 |
|---|---|---|
| HOME 工作台 | **可用** | E2 亮/暗：真实 13 任务、引擎停=STOPPED 诚实、快速开始 4 卡（CardView 可点）；SUCCESS 无运行显示 `— / 0/0` |
| TASKS 任务库 | **可用** | E2 亮/暗：`13 TASKS · 2 GROUPS`、筛选全部13/常驻6/一次性7/异常0、搜索、分组折叠；binance 2 条 (5U) 风险任务 |
| TEMPLATES | **有条件可用** | E2 亮/暗：`3 PACKS · 9 TASKS`；PK-02 `0 TASKS`（未内置，诚实）；事件合约第 3 包红色 `P0 未过不接真实资金` 正确 |
| TOOLS | **有条件可用** | E2 亮/暗：服务卡 STOPPED/UPTIME—/QUEUE0/TODAY0；6 工具中 **4 个是壳**（只 toast+跳 TASKS）；横幅“杀掉后自动恢复并写运行记录”**为假** |
| DETAIL | 静态可用 | 数据真实；分享/运行确认接 `TaskCommandController` |
| EDITOR | 静态有条件 | 保存失败已不谎报（有 `save_failed` 分支）；183 applet 只读展示 |
| INBOX | **不可用（语义）** | 逐条/5s 撤销 UI 齐全，但确认**不执行、不记账**；与通知整组放行相反 |
| LOGS | 有条件 | 显示的是 RunItem 不是日志；保留说明与清理行为不符 |
| RUN | **不可用（语义）** | “失败步重试”是假动作（只跳详情） |
| SETTINGS | 有条件 | 主题/密度即时生效；日志/快照保留、前台开关是**写了不读** |
| PERMISSIONS | 可用 | A11y/通知/电池/Shizuku 真实检测 |
| SIGNAL | 有条件 | token 掩码+二次确认复制；endpoint 文案与全网卡绑定冲突 |
| LLM | 可用 | 真实 `LlmClient.chat` 测试；Key 明文存储 |
| SYSTEM | 可用 | 六块 token（E0，未复验数值） |
| 旧壳 5 tab | E0 | `getItemCount=5`、底栏 5 项一致；未实机 smoke |

## 5. 控件价值（节选，完整见 `control-ledger.csv`）

**Top 删除/改写（value 0）**
1. SETTINGS「日志保留」「快照保留」—— 写 Preferences，无任何读者；删或先实现清理。
2. SETTINGS「前台服务」开关 —— 切换后 toast“无法单独关闭”，是纯噪音；删。
3. SETTINGS「动效」开关 —— `uiMotionEnabled` 无消费者；删或接 animator scale。
4. TOOLS 四个工具（悬浮检视器/控件树导出/手势录制/点击自动化）—— 只 toast+跳 TASKS；要么接旧壳真实能力，要么删。
5. RUN「从失败步重试」—— 假动作；禁用并改名，或实现新建运行。
6. INBOX「确认 N 条」—— 假执行；在接上逐条 `onUserConfirmed` 前必须禁用。

**Top 缺失（Negative Space）**：取消运行、暂停/清空队列、导出日志/trace、测试通知、轮换 token、查看绑定地址、恢复默认设置、清除本地数据。

**三控件测试（一级页）**
- HOME：启动服务 / 查看日志 / 13 个任务指标卡（INBOX→收件箱）。
- TASKS：搜索框 / 任务行（进详情）/ 行内启停。
- TEMPLATES：全部筛选 / 包卡 IMPORT / 包详情。
- TOOLS：启停服务 / 平台服务行 / 设计规范。

## 6. 最危险的一屏与上线判断

**最危险：风控确认通知（`risk_confirm`）。** 触发链：`confirmRequired=true` 的分组在冷却窗口内到达 ≥2 条（含 UP/DOWN 混合）→ 后到覆盖先到的通知与 PendingIntent → 用户只看到最后一条 → 点一次「放行」→ `onUserConfirmed(group)` 整队执行 ≤10 条并 `notifyExecuted`。后果：**错误方向/超量下单，不可撤销**。旁证：收件箱给用户的“逐条 + 5 秒撤销”是**另一套什么也不做**的假 UI，两处语义相反，用户无从判断哪套是真的。

**上线判断**：**不可上线接真实资金**。理由：D01/D02/D03（选择器/金额/E3）未解 + PUSH-01 未解 + PUSH-05（明文/全网卡）未解。作为**平台内测（不接钱）**可上，前提是先修 PUSH-01。

### 撤销的早期假设（避免误导后来人）

本轮最初从一张**过渡中**的截图读出三个问题，随后用 dump 与重截图**否定**，不列为发现：

- ~~底部导航标签被导航栏截断~~ → dump 显示标签在 `[2169,2337]` 内、系统栏在 2400，**未截断**。
- ~~HOME 内容溢出到导航栏下方~~ → 内容底 `2115` < 底栏顶 `2169`，`ViewPager2` 在 `LinearLayout` 内正常让位。
- ~~快速开始 4 卡不可点~~ → 每张卡的 `CardView` 父节点 `clickable=true`（ImageView 自身 false 属正常）。
- 暗色渲染中的 `autotask_motion_pulse` 黄色闪光属动效，非缺陷。

## 7. 下一步唯一动作

见 `NEXT_ACTION.md`：**把确认/放行改成“一条信号一次确认、一次只执行那一条”，并让收件箱成为唯一入口**。验收：JVM 单测（2 条入队只放行 1 条）+ 设备 2 条测试信号、点 1 次 → 恰好 1 次执行。

## 8. 未覆盖与无法判断（E4）

- **10 子页未逐个实机截图**：`cn.ln28.eventcontract` / `com.ln28.platformcore_server` 会反复抢占前台并触发重启；审计自行设定的停止条件禁止禁用他人包，故只用 E0/E1 判子页。已在 4 个一级页完成 E2，并用 dump 校验包名后才采信。
- **10 子页的“空/错/加载/权限拒绝/字体放大”逐态**：E4，需要稳定设备。
- **预置任务选择器是否命中币安真机**：E4（D01/D02），x86_64 模拟器装不上 arm64-only 的币安。
- **`requestScreenshotPermission` 在后台协程里是否点按有效**：未验证；源码旁注“uid 1000 系统点击器会弹框”字样已从当前代码移除（未找到），只作未解问题记录。