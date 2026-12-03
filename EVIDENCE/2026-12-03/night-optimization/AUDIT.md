# AutoTask 交付能力盘点（2026-12-03 深夜基线）

> 盘点范围：仓库 `main @ f09348e` + 本机 `emulator-5554` 现场验证。
> 口径：第 1–5 节只写命令、文件、设备能看到的事实；第 6 节起是判断与计划，不混入事实。
> 结论先行：**这个项目现在最缺的不是功能、原型或文档，而是“运行证明”。治理与设计已经领先，可审计闭环没有闭合。**

## 0. 一句话结论

AutoTask 的核心承诺是“定义 → 触发 → 执行 → 复用 → **可核对**”。
当前最强的是定义（183 applet、编辑器、模板包），最弱的是**观测**：运行记录只在内存、日志只在 logcat、证据 21/31 断链、真实 E2E 为 0。

所以今晚继续抠 1:1 像素，收益远小于把“一次运行在进程重启后仍能被追溯”做成事实。

## 1. 我实际验证了什么

| 检查 | 结果 | 证据 |
|---|---|---|
| 工作区 | `git status --short` 干净；HEAD `f09348e` | 命令输出 |
| V2 核心门禁 | `check_core.py --json` **20 PASS / 0 WARN / 0 FAIL** | `EVIDENCE/2026-12-03/v2-core/check_core.json` |
| 旧门禁 | `check_repo` / `check_repo_hygiene` / `check_root_whitelist` / `check_presets` / `progress --check` / `validate-dashboard` / `check_freshness` / `check_icon_map` 全 PASS | 本次命令输出 |
| JVM | `:app:testDebugUnitTest :tasker-engine:test` **BUILD SUCCESSFUL 1m34s**；30 个 XML suite、136 次执行、0 失败、0 跳过；按唯一用例口径仍是 **122**（app 108 + engine 14） | `app/build/test-results/`、`tasker-engine/build/test-results/` |
| 静态检查 | `0 errors / 626 warnings`；其中 **474 条是 UnusedResources**，45 条 SetTextI18n，26 条 HardcodedText | `app/build/reports/lint-results-debug.txt` |
| 构建产物 | `app-debug.apk` 118,658,835 B（2026-12-03 01:28） | `app/build/outputs/apk/debug/` |
| 设备 | `emulator-5554` 在线：x86_64 / Android 16 / 物理 1080×2400；可切 390×844@160；**无 arm64 真机** | `adb devices`、`wm size` |
| 现场启动 | 重装当前 APK 后，`PlatformMainActivity` 在 390×844 正常启动；4 tab 首页渲染；crash buffer 无记录 | 本目录 `emulator-home-390x844.png` |
| 新壳开关 | `AppConfig.Platform.UI_PLATFORM_V2_DEFAULT = false`；当前模拟器是手动 `ui_platform_v2=true`，fresh install 会进旧 5 tab | `AppConfig.kt:33`、`FeatureFlags.kt:33-34`、`EntryRouterActivity.kt:38` |
| 任务图证据 | UI 任务图 31 条 evidence 引用中 **10 条存在且入库，21 条不存在/未入库**；7 个 `done` 里 **5 个不合格**（003 是描述不是文件；004~007 指向不存在的 `build/1to1/g1-*`） | `workflow/ui-1to1-closeout-tasks.json` + 本次脚本核对 |
| 交付指标 | 1:1 **0/14 达标**；生产状态证据 **5/84**；真实 E2E **0**；加权 75.7% 是“原型 100 + 实现 79.3 + 1:1 51.3”的混合值，不是验收通过率；`metrics.head` 还停在 11 个 commit 前的 `d54d615` | `workflow/metrics.json`、`docs/00-canon/TRUTH.md` |

## 2. 能力蓝图七层记分卡

| 层 | 现状 | 判定 | 关键事实 |
|---|---|---|---|
| 1 Platform Shell | 4 tab、14 路由、10 子页、亮暗主题、长列表/长期运行 | **可演示，未交付** | 新壳默认关闭；1:1 0/14；390×844 首页首屏被通知权限 banner 挤压，“正在执行”被底栏裁切 |
| 2 Task Domain | 183 applet、编辑器、3 模板包/9 任务、导入导出 | **可用，偏窄** | 没有录制器；没有墙钟定时；`.xtsks` v2 manifest 已定义但 App 未读取 |
| 3 Engine | applet 树、运行时、序列化；122 唯一 JVM 用例 | **稳定，边界模糊** | `tasker-engine` 是 Android library，依赖 appcompat + `:ui-automator`（D26 未关） |
| 4 Execution | A11y / Shizuku 双后端；7 类事件 dispatcher | **有后端，缺证据** | 无 arm64 真机 E2E；模拟器可用但只证明壳与页面 |
| 5 Signal & Events | HTTP ingress、token、幂等、限流、逐条确认、TTL、待确认恢复 | **设计最强，证据最弱** | D04/D06/D07/D13 已关；仍无一次真实 HTTP→执行→审计 E2E |
| 6 Storage & Portability | `.xtsk` 文件、SharedPreferences、内存快照 | **最弱** | 无 run store；快照内存上限 10/任务；备份/恢复未验；v2 包未读 |
| 7 Diagnostics & Config | AppConfig / AppLogger / AppError / GlobalCrashHandler | **骨架** | 日志只进 logcat；crash 落 `cacheDir`；保留期设置只改 Preferences，无人执行 |

## 3. 八个硬发现（按交付风险排序）

### F1【P0】新壳默认关闭，最近三周的 UI 工作不在默认交付里

**事实**
- `AppConfig.Platform.UI_PLATFORM_V2_DEFAULT = false`（`core/AppConfig.kt:33`）。
- `FeatureFlags.platformV2Enabled` 的优先级是 override → 本地 Preferences → 编译默认（`ui/platform/FeatureFlags.kt:33-34`）。
- `EntryRouterActivity` 只有在 `Preferences.uiPlatformV2` 为真时才进 `PlatformMainActivity`（`ui/EntryRouterActivity.kt:38`）。
- 模拟器上 `global.xml` 里是手动写入的 `ui_platform_v2=true`；这不是默认行为。

**影响**
- 用户装新包看到的是旧 5 tab；G0–G2 的 14 路由、设计 token、PlatformSheet、任务行资源化都不会出现在首屏。
- 看板上的 75.7% 与用户实际体验不是同一个东西。

**今晚动作**
- 不翻默认值。先验证旧壳里“体验新版/切换 UI”的入口是否可见、可回滚；把决策记为 D31，交给用户拍板。

### F2【P0】运行史与日志不落盘，但 UI 对用户承诺了 7 天 / 2,000 条

**事实**
- `XTask.snapshots` 是 `ConcurrentLinkedDeque<TaskSnapshot>`，`MAX_SNAPSHOT_COUNT = 10`（`tasker-engine/.../XTask.kt:41、255`）。
- `XTaskDTO` 不含 snapshot；`TaskStorage.persistTask()` 只写任务定义，不写运行记录。
- `RunRepository` 只从 `LocalTaskManager` 的内存 snapshot 读（`ui/platform/data/RunRepository.kt:34-35`）。
- `AppLogger` 是 logcat 的薄封装，没有文件 sink（`core/logging/AppLogger.kt`）。
- `GlobalCrashHandler` 把崩溃写进 `cacheDir/crash`（`ui/outer/GlobalCrashHandler.kt:36-37`），系统可清、用户不可导出。
- 字符串却写着“日志保留 7 天 / 最多 2,000 条”“超出后自动清理最旧记录”（`res/values/strings_autotask.xml`）。
- `Preferences.logRetentionDays` / `snapshotRetentionDays` 只在 `SettingsPage` 读写，没有任何清理实现。

**影响**
- 进程被杀、重启、换机后，用户看不到上一次运行为什么失败；Logs 页会变成空。
- “删除任务，历史运行日志保留”同样是空头承诺。
- 一个以“可审计”为差异化的产品，最关键的证据是易失的。

**今晚动作**
- 新增 `RunStore`（JSONL 追加、按天/条数裁剪）、`LogFileSink`（文件 + logcat 双写、轮转）、`DiagnosticsExporter`（zip：版本、设备、最近 runs、日志尾部、crash、脱敏 prefs）。
- crash 文件从 `cacheDir` 迁到 `filesDir`；保留期设置真正生效。
- 用 force-stop + 重启验证，不接受只跑单测。

### F3【P0】证据链断裂：7 个 done 里有 5 个的证据不合格

**事实**
- UI 任务图 31 条 evidence 引用：10 条存在且 `git ls-files` 可见，21 条不存在/未入库。
- 7 个 `done` 里 5 个不合格：
  - `AT-1TO1-003` 的 evidence 是 `grep textSize fragment_workbench.xml = 0 raw sp`，这是描述不是可点开的文件；
  - `AT-1TO1-004/005/006/007` 指向 `build/1to1/g1-overlay|g1-input|g1-motion|g1-icons`，这些目录当前不存在。
- D27 曾经关闭“证据只存 build，clean 就丢”，但 G1/G2 又回到了 `build/1to1/*`。
- `check_core.py` 只校验 `EVIDENCE/` 目录，不校验 `workflow/*-tasks.json` 里的 evidence；所以门禁全绿，任务证据仍是断的。
- `workflow/metrics.json.head = d54d615`，比实际 HEAD `f09348e` 落后 **11 个 commit**（d54d615 是 18:47 的 R2 审计）；`check_freshness` 只要求“是 HEAD 的祖先”，所以照样 PASS。`STATE.last_verified` 也停在 `2c035da`（落后 1 个 commit）。

**影响**
- `done` 不可信，G1 PASS 不可信；交接给下一个 AI 会继承错误事实。
- “当前指标”实际是 11 个 commit 前的指标；门禁绿不等于数据是当前值。
- 这是“治理很强”叙事里最危险的一条：门禁没有覆盖真正的交付证据，也没有保证指标追平 HEAD。

**今晚动作**
- 新增 `check_evidence.py`：对两张任务图的 `done` 任务逐条校验 evidence 存在且入库；禁止 `build/` 作为 done 证据；输出 JSON 与 FAIL 列表。
- 先跑出 5 个 done 的 FAIL + 16 条 doing/todo 的 warn，再用模拟器补 G1 四组证据；003 的 grep 结论落成可点开的命令+输出；补不出来的任务降级为 `in_progress`，不许补假图。

### F4【P1】1:1 0/14、生产状态证据 5/84、真实 E2E 0；原型却已经 100%

**事实**
- 原型 14/14 页、84/84 状态可切；`design/final/previews` 28 张（14 页 × 亮暗）；41 个图标、39 个使用点映射；29 色、50 dimen、16 style、640 条平台字符串；tokens 覆盖颜色/字阶/间距/圆角/动效/密度/断点/状态。
- 生产侧：1:1 0/14；`production_state_evidence = 5/84`；骨架屏 3/14；360/390/420 无逐页证据；横屏只有壳层。
- 真实 E2E 0；D01/D02/D03 仍被 arm64 真机阻塞。

**影响**
- 设计资产不是瓶颈，继续补原型是低收益。
- 交付卡在“生产证据”和“真实设备”两件事，不在稿子。

**今晚动作**
- 用模拟器补 390×844 的 14 页 normal 截图；能用 fixture 的边界态（empty/error/running/tasks48/tasks220/logs2000）补关键状态，全部标 SIMULATED。
- 非交易 E2E 作为 stretch goal；做不出来就写 TODO，不把 fixture 当真实运行。

### F5【P1】密钥、明文传输、签名、备份：安全配置不统一

**事实**
- `signalToken` 已走 `EncryptedSharedPreferences`（`Preferences.kt` secure 分支）。
- `llmApiKey` 仍是普通 `global.string("llm_api_key", "")`（`Preferences.kt:88`），`LlmConfigStore` 直接读写。
- `AndroidManifest.xml:49` 全局 `android:usesCleartextTraffic="true"`。
- release 未配签名时仍回退 debug key（D22 部分关闭）。
- `android:allowBackup="true"`，但没有 `dataExtractionRules` / backup rules；任务文件在 `getExternalFilesDir("xtsk")`，备份/恢复行为未验。

**影响**
- LLM key 与 signal token 的保护级别不一致；任何能读 prefs 的进程/备份都可能拿到 key。
- 全局明文让 LAN 上的 LLM/Signal 流量可被嗅探；release 包不可信。
- 换机恢复没有可验证的边界。

**今晚动作**
- 只做低风险项：LLM key 迁到 secure prefs、旧明文清除、日志/诊断脱敏。
- cleartext、backup rules、release 签名只记录决策，不在今晚改，避免破坏 LAN Ollama 与现有安装。

### F6【P1】双轨架构：两套壳、两套导航、两套设计系统、三处脚本

**事实**
- 旧 `MainActivity` 5 tab 与新 `PlatformMainActivity` 4 tab 并存；`EntryRouterActivity` 分流；旧壳完整保留。
- `PlatformSubpageActivity.kt` **1,098 行 / 50.8 KB**，承载 10 个子页；`tasks/PlatformTaskListSection.kt` 980 行 / 41.1 KB；`pages/PlatformPageKit.kt` 462 行 / 19.4 KB。
- 10 个 Gradle 模块；`tools/` 12 个 JS、`workflow/` 4 个 PS1、`scripts/governance/` 2 个 PY，三处脚本家；旧门禁与 V2 门禁两套。
- `BLUEPRINT.md §3.2/§9.2` 与 `INDEX.md §5` 的目录目标没有 `scripts/`、`TASKS/`、`EVIDENCE/`、`STATE.json`、`PROJECT.md`、`HANDOFF.md`、`STATUS.md`——V2.0-Core 的产物没有进入 canon 的目录模型。

**影响**
- 新平台代码内部其实清晰（Repository + Page + Kit + token），但仓库边界不统一；新人/新 AI 会在两套壳、三套脚本、两套门禁之间选错。
- 1,098 行的 Activity 是后续所有子页改动的冲突热点。

**今晚动作**
- 不重写、不搬迁。补 `scripts/README.md` 映射与 `check_all.ps1`；更新 canon 目录目标；把“PlatformSubpageActivity 拆分”记为 D32，不在今晚动。

### F7【P1】能力缺口：没有墙钟定时、没有录制器、v2 包未读、没有多语言

**事实**
- `AlarmManager` / `WorkManager` / `setExact` / `PeriodicWork` 在 `app/src/main` 中 **0 引用**。
- 触发只有 7 类事件 dispatcher：A11y、Battery、Clipboard、DeviceState、Meta、Network、Poll；没有“每天 8:00 执行”的墙钟调度。
- 没有操作录制器；编辑器要求用户理解 applet 树。
- `.xtsks` v2 manifest 已通过结构/哈希自测，但 App 仍只读 v1（TRUTH §3）。
- `res/values-*` 只有 `land/night/v27`，没有 `values-en`；`strings.xml` 与 `strings_autotask.xml` 都是中文默认。

**影响**
- 普通用户最常见的“每天签到/打卡”“录一遍我的操作”“换手机恢复”“英文界面”都没有答案。
- 平台定位是 Tasker/AutoJS 类自动化，但触发能力目前更接近“事件响应器”，不是“定时自动化”。

**今晚动作**
- 不新增功能。把“定时触发器”“录制器”“v2 包导入”写成 D33–D35 的明确任务，排在交付硬化之后。

### F8【P2】测试、资源、文档的噪声已经影响维护

**事实**
- 23 个 unit test 文件 / 126 个 `@Test`，其中 5 个 `Example*`；11 个 androidTest 文件 / 11 个 `@Test`，从未跑，其中 6 个 `Example*`；合计 11 个空模板。
- 626 条 lint warning：474 UnusedResources（76%）、45 SetTextI18n、26 HardcodedText、22 UseKtx、14 ViewConstructor。
- 70 个 Markdown / 6,255 行（含本次新增 3 份；盘点前 67 / 5,885）；`docs/governance` 里 Phase 0 审计、Phase 1 差距、Phase 2 计划、AI-HANDOFF、AGENTS-DETAILS 五份互相重叠；`docs/audit` 13 份；`docs/archive` 5 份。
- V2.0-Core 的 `PROJECT/STATE/TASKS/EVIDENCE/HANDOFF/STATUS` 没有写进 `TRUTH/BLUEPRINT/INDEX` 的当前模型。

**影响**
- 每次交接都要考古；lint 噪声掩盖真正的新问题；空模板测试让“测试数量”虚高。

**今晚动作**
- 归档 11 个 `Example*` 到 `docs/archive/2026-12-04/example-tests/` 并写 manifest（不直接删）。
- 新增 RunStore/LogSink/Diagnostics 的 JVM 测试；生成 unused-resources 清单，不批量删。
- 只做文档索引与失效标注，不做大规模合并。

## 4. 用户需求矩阵（第一性原理）

AutoTask 要解决的不是“再做一个 Tasker”，而是：**把重复点按变成可复用、可触发、可核对的任务资产**。
按这个定义，不同用户会提的需求与当前满足度如下。

| 用户 | 最可能提的需求 | 现状 | 判断 |
|---|---|---|---|
| 日常效率用户 | 每天定时签到/打卡 | 无墙钟定时，只有 Poll/事件 | ❌ 未满足 |
| | 从模板一键开始 | 3 包/9 任务，模板页可导入 | ✅ 基本满足 |
| | 录一遍我的操作 | 无录制器，必须编辑 applet 树 | ❌ 未满足 |
| | 失败提醒/重试 | 运行页可重试；无自动重试/通知策略 | ⚠️ 部分 |
| 自动化进阶用户 | 变量、条件、循环、子流程 | 183 applet，覆盖较全 | ✅ 基本满足 |
| | 网络/电量/剪贴板/界面变化触发 | 7 类 dispatcher | ✅ 基本满足 |
| | 调试、断点、单步、回放 | 只有静态检查 + 运行日志，无调试器 | ❌ 未满足 |
| | 任务包版本/依赖/参数 schema | v2 manifest 已定义，App 未读 | ⚠️ 半成品 |
| 高风险交易用户 | 逐条确认、幂等、限流、冷却 | D04/D06/D07/D13 已关，设计完整 | ✅ 设计满足 |
| | 每次运行的审计与回放 | 运行史内存、日志 logcat、审计 JSONL 只覆盖部分 | ⚠️ 不够 |
| | 真机验证选择器/数字键盘 | arm64 真机缺失，D01–D03 开放 | ❌ 未证明 |
| | 模拟盘/沙盒 | 无 | ❌ 未满足 |
| 团队/分发者 | 导出、分享、导入 | `.xtsk/.xtsks` + SAF + 分享 | ✅ 基本满足 |
| | 签名、来源可信、版本兼容 | 只有 checksum；无签名；v2 未读 | ❌ 未满足 |
| | 换机备份/恢复 | allowBackup=true 但无规则/无验证 | ⚠️ 未知 |
| | 多设备同步 | 无 | ❌ 未满足 |
| 隐私/无障碍用户 | 本地优先、不上传 | 默认本地；LLM 由用户配置 | ✅ 基本满足 |
| | 权限透明、可检查 | 权限页 + 平台检查 | ✅ 基本满足 |
| | 密钥与传输安全 | LLM key 明文；全局 cleartext | ⚠️ 有风险 |
| | 英文/大字体/无障碍 | 无 values-en；字号资源化但无英文 | ❌ 未满足 |

**矩阵结论**
- 最强的是“定义 + 执行 + 事件触发”；最弱的是“定时 + 录制 + 观测 + 分发 + 恢复”。
- 交易场景是“高风险压力包”，不是平台本体；它把审计要求拉到最高，却被真机阻塞，不能作为唯一 E2E 证明。
- 应该用一条**非交易 E2E**（例如“打开设置 → 点击关于 → 返回”）来证明平台闭环，而不是继续用币安任务证明。

## 5. 逐项回答你的问题

### 5.1 当前已有的功能模块是否完善、完整？

- **平台壳/页面**：14 路由都在，4 tab + 10 子页；但新壳默认关闭，1:1 0/14，边界态与横屏证据不足。**“完整”只在代码层成立，在交付层不成立。**
- **任务域/引擎**：183 applet、编辑器、3 模板包/9 任务、导入导出都在；缺录制器、墙钟定时、v2 包读取。**“可用”，但离“普通用户可上手”还有距离。**
- **执行/信号**：A11y/Shizuku 双后端、7 类事件、SignalHub 风控/确认/TTL/恢复都有；缺真实 E2E 与持久审计。**“设计完整，证据不完整”。**
- **存储/诊断**：任务文件与 prefs 可用；运行史、日志、crash、备份是短板。**这是最不完整的一层。**

### 5.2 系统运行是否存在异常？如何检查、追溯？

**没有发现构建/测试/启动级异常。**
- `assembleDebug` 历史 PASS；本次 JVM 136 次执行 0 失败；lint 0 error；模拟器重装后新壳正常启动，crash buffer 为空。

**但存在交付级异常：**
1. 新壳默认关闭 → 用户看不到新 UI。
2. 运行史/日志不落盘 → 重启即丢。
3. 21/31 证据引用断裂 → `done` 不可信。
4. 1:1 0/14、E2E 0 → 无法按“已交付”签收。
5. LLM key 明文、全局 cleartext、release 可能 debug 签名 → 安全/发布风险。

**今天能怎么查：**
- `adb logcat -s AutoTask` / 按 `AppLogger.scoped(tag, traceId)` 的 traceId 过滤。
- `adb shell run-as top.xjunz.tasker ls cache/crash` 看崩溃文件（易失）。
- Logs 页看内存 snapshot；进程重启后就没了。
- Signal 链路看 `audit.jsonl` 与 `PendingRecoveryStore`；只覆盖高风险确认，不覆盖普通 run。
- 证据看 `EVIDENCE/` 与 `docs/audit/evidence/`；但任务图的 evidence 没有被门禁校验。

**今晚要补的追溯链：**
`runId → taskId → trigger → steps[] → result → log lines → crash（可选）→ 诊断 zip`，并且能在 force-stop/重启后打开。

### 5.3 日志、配置、存储是否统一？

- **日志**：新平台页面基本走 `AppLogger`（`PlatformSubpageActivity` 6 处、`PlatformPageFragment`/`PlatformTaskListSection`/`PlatformMainActivity`/`PermissionsPage` 各 1 处），旧 `TaskCommandController` 还有 3 处裸 `logcat`；全局 39 次裸 `logcat` 调用 / 14 次 `AppLogger`。统一的是“入口”，不统一的是“落点”——没有文件 sink。
- **配置**：`AppConfig` 已被 25 处引用，端点魔法值基本收口（8765 只出现在 `AppConfig` 与文案里，没有散落在页面代码）；但 `Diagnostics.LOG_RETENTION_DAYS / LOG_MAX_ENTRIES` 没有被任何执行路径使用，`Preferences.logRetentionDays` 只改 UI。
- **存储**：任务文件（`getExternalFilesDir("xtsk")`，JSON 文本）+ 普通/加密 SharedPreferences + 内存 snapshot；没有 Room/DataStore，没有 run store，没有 prefs schema/migration，没有 backup rules。
- **判断**：**入口统一，语义不统一；配置有壳，策略空转；存储有三套，运行证据没有家。**

### 5.4 代码架构是否统一、清晰？

- **新平台内部清晰**：`ui/platform/data/*Repository` 聚合 `PlatformUiState`；`pages/*` 分页；`PlatformPageKit` 统一组件；`PlatformSheet/ChoiceSheet/FilterRow` 统一交互；tokens 资源化。
- **仓库边界不清晰**：两套壳/两套导航/两套设计系统；`PlatformSubpageActivity` 1,098 行；`PlatformTaskListSection` 980 行；10 个模块；3 处脚本；2 套门禁；canon 目录模型没有 V2 工件。
- **判断**：**不是“重写”问题，是“收口”问题。** 新代码可以继续用，先把入口、证据、脚本、canon 收成一套；拆巨型类另开任务。

### 5.5 原型是否足够完整？资源、样式、配色是否齐全？

**原型：是，足够完整。**
- 14/14 页、84/84 状态可切；28 张亮暗预览；41 个图标 / 39 个使用点映射；15 个组件登记。
- tokens 覆盖 29 色、字阶、间距、圆角、动效、密度、断点、状态；`colors_autotask` 29 色、`dimens_autotask` 50 项、`styles_autotask` 16 个、`strings_autotask` 640 条。
- 资源已经复制进 `app/src/main/res` 并通过编译。

**生产：不够。**
- 1:1 0/14；生产状态证据 5/84；骨架 3/14；360/390/420 无逐页证据；横屏只有壳层；无 values-en。

**判断**：**继续补原型是低收益；把生产截图/状态证据补齐才是高收益。**

### 5.6 测试、文档、脚本是否需要清理？

- **测试：需要，但只做低风险清理。**
  - 11 个 `Example*` 空模板应归档（按 AGENTS “不删除文件，先写 manifest”）。
  - 11 个 androidTest 从未跑（6 个 Example、5 个 bridge 真测试），保留但标注 NOT_RUN；不要用它们充数。
  - 真正要补的是 RunStore/LogSink/Diagnostics/retention 的 JVM 测试；没有这些，今晚的持久化改动不可回归。
- **文档：需要索引与失效标注，不需要今晚大合并。**
  - 70 个 md / 6,255 行（含本报告与任务卡）；`docs/governance` 的 Phase 0/1/2 文档与 `AI-HANDOFF` 互相重叠；`docs/audit` 13 份新旧混放。
  - 今晚只做：`docs/audit/INDEX.md` 标当前/历史；`docs/governance/README.md` 顶部标“Phase 0–2 历史，当前入口是 AGENTS + 00-canon”；`BLUEPRINT/INDEX` 补 V2 目录；`README` 更新已知限制。
  - 大规模合并/搬迁留给 Full 阶段，避免大 diff。
- **脚本：需要一张地图，不需要搬家。**
  - `tools/*.js` 12 个（旧门禁 + 数据链）、`workflow/*.ps1` 4 个（批处理/验证）、`scripts/governance/*.py` 2 个（V2 核心）。
  - 今晚加 `scripts/README.md` 与 `scripts/governance/check_all.ps1`，把“什么时候跑哪个”写清楚；移动脚本留给 Full 阶段。

## 6. 战略判断：今晚不该做什么

1. **不要再把 1:1 像素当第一优先级。** 原型 100%、生产 0/14，缺的是证据与设备，不是稿子。
2. **不要为了看板变绿去补假图/假评分。** 21 条证据断裂说明“绿”已经骗过一次；宁可降级任务。
3. **不要翻 `ui_platform_v2` 默认值、不改风控阈值、不接真实资金。** 这些是用户决策/高风险区，不是夜间自治范围。
4. **不要做全量文档合并、脚本搬迁、474 个 unused resources 批量删除。** PROJECT.md 明确不做 Full 阶段；大 diff 会让今晚的硬化不可 review。
5. **不要用交易任务做唯一 E2E。** arm64 缺失 + 真钱风险，应该先用非交易任务证明闭环。

## 7. 今晚长任务：M-V2.1「可审计交付」

### 7.1 一句话目标

**让一次运行在进程被杀/重启后仍能回答“哪个任务、哪次触发、哪一步失败、结果如何”，并让任何 `done` 都自动对应可点开的证据。**

### 7.2 三个结果

1. **可追溯**：`RunStore`（JSONL）+ `LogFileSink`（文件/logcat 双写）+ retention 真正生效 + crash 迁出 cache + 诊断 zip。
2. **可信证据**：新增 `check_evidence.py`；5 个不合格的 `done` 逐条补齐或降级，doing/todo 的占位引用标 TODO；G1 四组证据优先用模拟器补；14 页 390×844 normal 截图。
3. **可清理**：11 个 Example 测试归档 + manifest；新增持久化测试；文档索引/失效标注；脚本地图 + 一键门禁。

### 7.3 阶段与时间盒

| 阶段 | 时间盒 | 目标 | 硬验收 |
|---|---|---|---|
| P0 基线 | 30–45 min | 冻结 HEAD/工作区/门禁/设备 | 计划产物先提交后工作区干净；check_core + 8 node 门禁 + JVM 全绿；基线输出入库 |
| P1 证据门禁 | 60–90 min | `check_evidence.py` + G1 证据补齐/降级 | 31 条 evidence 全部可解释：存在且入库，或任务降级；门禁 0 FAIL |
| P2 运行/日志持久化 | 3–4 h | RunStore + LogFileSink + retention + crash + 诊断导出 | force-stop/重启后 run 仍在；日志文件存在；zip 可打开且脱敏；单测通过 |
| P3 密钥/配置 | 60–75 min | LLM key 加密迁移 + 日志脱敏 | 旧明文清除；日志/诊断无 key；单测通过 |
| P4 设备证据 | 90–120 min | 390×844 14 页 normal + 关键 fixture 态 | 14 张截图 + 元数据入库；SIMULATED 标注；可选非交易 E2E |
| P5 清理 | 60–90 min | Example 归档、脚本地图、文档索引、unused 清单 | 构建/门禁不回归；无未归档删除；索引链接有效 |
| P6 收口 | 45 min | STATE/STATUS/HANDOFF/metrics/报告 | 所有门禁 PASS；报告五节齐全；下一步 3 件明确 |

**优先级**：P0、P2、P6 必做；P1、P3 应做；P4、P5 可做。时间不够时按此顺序停，不允许压缩验收或伪造证据。

### 7.4 指标怎么变（只认真实值）

| 指标 | 现在 | 今晚目标 |
|---|---|---|
| `run_history_persisted` | 0 | 1（force-stop 后可读） |
| `log_file_sink` | 0 | 1（文件存在、轮转、脱敏） |
| `diagnostics_export` | 0 | 1（zip 可打开） |
| `done_evidence_valid` | 2/7（5 个不合格） | 7/7；若降级，则降级后 100% 有效 |
| `evidence_refs_tracked` | 10/31 | 补齐后可点开；不追求所有 doing/todo 的占位引用都存在 |
| `production_state_evidence` | 5/84 | ≥19/84（14 normal + 5 关键态） |
| `jvm_tests` | 122 唯一 | ≥128 唯一（新增持久化测试） |
| `lint_warnings` | 626 | 不升；unused 清单另出，不批量删 |
| `ui_tasks_done` | 7 | 只降不虚增；有真实证据才保留 |
| `real_e2e` | 0 | 非交易 E2E 1 条（stretch，做不出写 TODO） |
| `metrics.head` | `d54d615`（落后 11） | 追平 `f09348e` 或写明差异；不能只靠 ancestor 判定 |

### 7.5 停止条件

- 工作区一开始就不干净，或基线门禁红。
- 需要改 `.xtsk` schema / `tasker-engine` 语义 / 风控阈值。
- 需要删除/重置来源不明的文件。
- 模拟器被测试 App 抢占且无法恢复，或设备掉线。
- 任何证据无法真实产生；此时降级任务，不补假图。
- 超过 10 小时仍未完成 P2/P6；写 BLOCKED，不硬撑。

## 8. 证据索引

- 基线门禁：`EVIDENCE/2026-12-03/v2-core/check_core.json`
- 本次 JVM：`app/build/test-results/testDebugUnitTest/`、`tasker-engine/build/test-results/`
- 本次 lint：`app/build/reports/lint-results-debug.txt`
- 本次设备截图：`EVIDENCE/2026-12-03/night-optimization/emulator-home-390x844.png`
- UI 任务图：`workflow/ui-1to1-closeout-tasks.json`
- 交付指标：`workflow/metrics.json`
- 真值：`docs/00-canon/TRUTH.md`
- 设计基准：`design/final/autotask-ui-final-v2.html`、`tokens.json`、`previews/`
