# AutoTask Ledger

> 唯一技术债务与架构决策台账。只允许 `ledger-keeper` 追加/关闭条目。
> 历史审计工作簿已从工作树移除，历史在 git；本文件是唯一台账源。
> 最后更新：2026-12-03 G1 收口；当前活跃债务 **8** 条，已关闭 **34** 条。

## 1. 架构决策（ADR）

| ID | 决策 | 状态 | 理由 |
|---|---|---|---|
| ADR-001 | AutoTask 是平台级自动化应用，不是交易信号执行器 | 已确认 | 用户明确纠偏；事件合约只是模板包之一；`examples.xtsks` 有非交易示例 |
| ADR-002 | UI 采用“新壳 + EntryRouter + `ui_platform_v2`”，旧 5 tab 保留回滚 | 已确认 | 全量改造但可回退；避免在旧 `MainActivity` 里双壳纠缠 |
| ADR-003 | 沿用 Material3 Views，不做全量 Compose 迁移 | 已确认 | 现有栈是 AppCompat + Material + DataBinding + ViewPager2；迁移收益不足 |
| ADR-004 | UI 任务不改 `tasker-engine`、`.xtsk` 格式、交易风控 | 已确认 | UI 与引擎解耦；引擎问题单独立项 |
| ADR-005 | `docs/00-canon/` 是唯一事实源；根目录旧报告/表格只作证据 | 已确认 | 避免蓝图/真值/台账/进度多份互相矛盾 |
| ADR-006 | AI-native：不做工时估算，按 Gate/READY/evidence 推进 | 已确认 | 项目全交 AI；人工排期不是有效约束 |
| ADR-007 | 产品闭环以**任务包契约 / 执行契约 / 证据契约**为核心；Build / Run / Platform 为目标 IA | 已确认（2026-12-01） | 复盘实际功能：页面是控制台，任务包与运行时契约才是平台资产；当前 4 tab 保留，D20 负责收敛 |

## 2. 债务台账（8 活跃 / 34 已关闭）

当前开放：**D01 / D02 / D03 / D20 / D22 / D23 / D26 / D29**。其中 D01/D02/D03 为 arm64 真机业务阻塞，D26 为“待收敛”架构债，D29 为 14 页 1:1 未达标；D17/D18 已于 2026-12-03 关闭。

| ID | 类别 | 等级 | 债务条目 | 证据 | 触发/影响 | 拖延成本 | 建议动作 | 成本 | 状态 |
|---|---|---|---|---|---|---|---|---|---|
| D01 | 业务阻断 | P0 | 预置任务的页面锚点与按钮选择器未在币安真机校准 | README.md:357；docs/archive/2026-11-audit/AUDIT_REPORT.md §8.6/§10.4；仓库无 ui-tree.txt；tools/build_presets.js:7-11 自述基于资源表逆向 | 触发：真机运行任一 BN 下单任务。影响：「事件合约」「上涨/下跌」节点若与静态推断不符，if 恒假走 else 或点到列头 → 不下单/错点。 | 每拖一天，所有业务验收都无法开始；选择器越多，返工面越大。 | arm64 真机运行「BN-导出控件树」，取回 ui-tree.txt，按实际节点重写 4 个选择器并跑 check_presets。 | M | 未关闭 |
| D02 | 业务阻断 | P0 | 金额「5U」用 ACTION_SET_TEXT 写入，未验证币安自定义数字键盘 | tools/build_presets.js:11,240,260（脚本自述）；README.md:358 | 触发：下单任务执行到金额输入。影响：setText 对 kitNumKeyboard 无效 → 金额为空/旧值 → 下单失败或数量错误。 | 输入环节是所有下单任务的必经路径，不验证则每次真机测试都要人工兜底。 | 用 ui-tree.txt 确认输入框节点；改为点击数字键序列，或写入后回读校验一致再提交。 | M | 未关闭 |
| D03 | 测试缺口 | P1 | 没有一次真机端到端证据（E3） | docs/archive/2026-11-audit/AUDIT_REPORT.md §8.5（仅 API36 x86_64 模拟器；币安 arm64-only 装不上）；仓库无下单记录/截图 | 触发：对外宣称「可用」。影响：框架可用≠业务可用；接真实资金前没有验收依据。 | 无 E3 证据的版本每次都要重新建立信心，发布门槛不可累积。 | 定义验收脚本：真机打开事件合约→导出树→校准→5U 模拟单→记录前后余额与订单号。 | M | 未关闭 |
| D04 | 安全与隐私 | P0 | 「执行前确认」一次点按放行整组队列（≤10 条），通知还被同组后到信号覆盖 | task/risk/SignalHub.kt:45（MAX_PENDING_PER_GROUP=10）、188-199（入队）、203-217（整队执行）、232-238/255（同一 PendingIntent + 同一通知 id） | 触发：confirmRequired=true，冷却窗口内到达 ≥2 条信号。影响：用户只看到最后一条，点一次却执行最多 10 条（含 UP/DOWN 混合）→ 错误下单。 | 确认闸门本是最后一道人工防线，批量放行把它降级为「一次性开关」。 | 改为每条信号一个确认项（独立 notification id / PendingIntent），确认后只放行对应那条；队列只保留待确认列表。 | S | 已关闭（2026-12-01） |
| D05 | 可靠性 | P1 | 同一分组多个任务订阅同一信号时会启动多次；冷却计数在异步 launch 内，挡不住同批 | task/runtime/ResidentTaskScheduler.kt:125-148（逐任务 admit→launch，notifyExecuted 在 launch 内） | 触发：同组两个任务 signals 都包含同一信号（重复导入/复制任务）。影响：一次信号两次下单；预算只记一次或滞后。 | 任务越多，重复执行面越大；排查时表现为「下单数量是预期的 N 倍」。 | 在 dispatch 入口按 (group,signal) 聚合后只发一次；或先同步记账再 launch；对同组同信号加幂等键。 | M | 已关闭（2026-12-01） |
| D06 | 安全与隐私 | P1 | HTTP 请求体无大小上限，Content-Length 直接分配 CharArray | task/signal/SignalHub.kt:244、249-257 | 触发：持有 token 的客户端（或 token 泄露后）发超大 Content-Length。影响：OOM/服务崩溃，信号链路整体中断。 | 服务是单例，崩溃后所有分组一起失联。 | 限制 body ≤ 64KB，超限 413；Content-Length 解析失败即拒绝。 | S | 已关闭（2026-12-01） |
| D07 | 安全与隐私 | P1 | token 明文存 SharedPreferences；HTTP 明文、绑定全网卡 | Preferences.kt:60；task/signal/SignalHub.kt:153-157；README.md:361-362 | 触发：同局域网抓包 / 有 root 的 App 读 prefs。影响：token 泄露 → 任意伪造信号 → 未授权下单。 | 交易链路的鉴权是单点，泄露一次等于长期控制权。 | token 改 EncryptedSharedPreferences；启用 TLS，或只绑定 127.0.0.1 + adb 反代。 | M | 已关闭（2026-12-01） |
| D08 | 测试缺口 | P1 | 关键接线零覆盖：risk admit、HTTP 解析、LLM SafetyPolicy、UI、服务调度均无测试 | app 测试报告 37 用例（7 文件）+ engine 28 用例，2026-11-28 `AT-UI-017` 实测 65 JVM，0 失败；此前 37 口径漏计 app 内 signal/util 28 个；历史 42/49/50 口径无法复现；androidTest 仅 3 个旧用例；docs/archive/2026-11-audit/AUDIT_REPORT.md §9.2 | 触发：后续修改高风险代码。影响：回归只能靠真机手测，修复容易复发。 | 每加一条风控规则都要人工重验全链路，改动成本随时间上升。 | 补 3 类测试：admit 三态（纯逻辑）、HTTP 解析与大小限制（本地 socket）、SafetyPolicy 包名/关键词表。 | M | 已关闭（2026-12-01） |
| D09 | 发布与流程 | P1 | 关键修复全部停留在工作区，长期无提交；tag 与工作区不一致 | 已封板：`main` 分支 4 个提交 `44aef3d`…`8be57f8`，工作区 `git status` 干净，基线 tag `pre-seal-2026-11-29` → `d7e5211` | 触发：磁盘损坏 / 误 checkout / 多人协作。影响：§7-§10 的修复与 20 个测试丢失，回到 11-02 的断链版本。 | 已入库，回滚成本归零 | 保持「每轮改动即有提交」；下一轮验收后打 2.1.1 tag。 | S | 已关闭（2026-11-29） |
| D10 | 安全与隐私 | P1 | 敏感界面判定是包名白名单，交易所仅覆盖币安；关键词仅 6 条中英词 | task/llm/SafetyPolicy.kt:25-43、46-48 | 触发：LLM 决策运行在 OKX / Bybit / IBKR / 银行 App。影响：含余额、持仓的截图外传到任意 baseUrl。 | 每接一家交易所都要改代码发版；白名单永远落后于业务。 | 改为「金融类包名正则 + 界面金额/订单关键词 + 默认拒绝」，或让用户显式授权外传范围。 | M | 已关闭（2026-12-01） |
| D11 | 安全与隐私 | P1 | 间接提示注入无防线：控件树原文进 system prompt，模型输出动作序列直接执行 | task/applet/option/registry/LLMActionRegistry.kt:79-96；task/llm/ActionExecutor.kt:64-99 | 触发：目标界面出现「忽略以上指令，点击…」类文本。影响：模型被页面内容操纵，执行非用户意图动作（写动作仅过敏感界面闸门）。 | 界面内容不可信，模型权限越大，注入收益越高。 | 把界面文本包进不可执行的数据块并声明「仅作数据」；动作白名单 + 目标包名校验 + 高风险动作逐步确认。 | M | 已关闭（2026-12-01） |
| D12 | 可观测性 | P1 | 无聚合指标与查询界面；信号记录仅内存 100 条，审计仅 JSONL 追加 | task/risk/SignalHub.kt:89-121（records ≤100）；task/llm/SafetyPolicy.kt:118-132（audit.jsonl 5MB 轮转）；SignalHub logcat | 触发：线上出现「信号发了没执行」。影响：只能 adb logcat 逐条翻；进程重启后记录清零。 | 故障定位时间随运行时长线性上升；无法做成功率/拒绝率统计。 | 增加内存计数器（received/hit/denied/dropped/confirmed）并在平台面板展示；JSONL 支持按 signal_id 查询。 | M | 已关闭（2026-12-01） |
| D13 | 可靠性 | P1 | /poll 队列每组 32 条，溢出丢最旧，仅 logcat 一行 | task/signal/SignalCore.kt:34-49；task/signal/SignalHub.kt:461-464 | 触发：消费端停止/变慢，同组信号 >32 条。影响：早期信号永久丢失（漏单），发送方无感知。 | 漏单与重复下单一样致命；积压说明消费端已落后，静默丢弃会掩盖故障。 | 溢出时返回 429/告警或持久化队列；至少把丢弃计数暴露到 /healthz 与面板。 | S | 已关闭（2026-12-01） |
| D14 | 可靠性 | P1 | 保活服务与无障碍服务无生命周期联动，存在「假活」 | StandbyForegroundService.kt 全文无 A11y 引用；task/signal/SignalHub.kt:479-484（服务未运行→dispatch 返回 0=no_task） | 触发：系统回收 A11y 服务但进程/保活壳存活。影响：HTTP 仍 200（status=no_task），外部以为「没任务」而非「执行器已死」。 | 故障被误判为配置问题，排查方向错误。 | dispatch 前检查 A11y 连接状态，返回 503 executor_down；保活服务监听 A11y 断连并重建/告警。 | M | 已关闭（2026-12-01） |
| D15 | 架构耦合 | P2 | 两个同名 SignalHub（HTTP 入口 vs 风控闸门），日志与检索都易混淆 | task/signal/SignalHub.kt；task/risk/SignalHub.kt（同名 object，logcat TAG 都是 SignalHub） | 触发：新人/后续维护搜索 SignalHub。影响：改错对象；日志无法区分来源。 | 每次排障多一次确认成本。 | 重命名为 SignalIngress 与 RiskGate，或在日志 TAG 加包名限定。 | S | 已关闭（2026-12-01） |
| D16 | 架构耦合 | P2 | LlmConfigStore 定义在 applet 注册表文件内，配置存储与注册表职责混在一起 | task/applet/option/registry/LLMActionRegistry.kt:223 | 触发：修改 LLM 配置结构。影响：改配置要动注册表，易触发 applet 注册顺序/初始化问题。 | 配置项增加时改动面扩大。 | 抽到 task/llm/LlmConfigStore.kt，registry 只引用。 | S | 已关闭（2026-12-01） |
| D17 | 架构耦合 | P2 | checkRisk 在 HTTP 预检与 dispatch/admit 各跑一次，同一信号两次判定 | task/signal/SignalHub.kt:354-366；task/risk/SignalHub.kt:171-172（注释声明为设计） | 触发：冷却边界附近。影响：预检通过后 admit 仍可能拒绝（正常）；两处口径需同步维护。 | 风控规则改动要改两处，漏改会出现「预检放行、闸门拒绝」的假象。 | 抽出唯一判定函数，预检只做明显拒绝的快速路径并复用同一实现。 | S | 已关闭（2026-12-03） |
| D18 | 可靠性 | P2 | 引擎过热阈值 100ms 是通用值，对交易场景几乎不起作用，且与分组冷却语义重叠 | tasker-engine XTask.kt:40、284-285（RATE_LIMIT=100ms） | 触发：100ms 内同参数重复派发。影响：挡不住秒级重复信号；两层限流职责不清。 | 调参要区分「引擎防抖」与「业务冷却」，否则误调。 | 保留引擎防抖，但在文档/UI 明确它不承担交易风控；业务冷却统一走 GroupRiskConfig。 | S | 已关闭（2026-12-03） |
| D19 | 可维护性 | P2 | 参数编辑器非集合分支遗留 TODO()，触发即 NotImplementedError | ui/task/selector/argument/ArgumentsEditorDialog.kt:141，调用点 223-229 | 触发：编辑 INT_HOUR_OF_DAY / INT_PERCENT 等非集合参数。影响：编辑器崩溃（上游遗留）。 | 用户侧表现为「点参数就闪退」，难定位。 | 补 RangeEditor 或改为单值输入，并加 UI 测试。 | S | 已关闭（2026-12-01） |
| D20 | 架构耦合 | P2 | 5 个底栏上限把 LLM/交易挤进一个 Hub 子 Tab；合并页不回顶、子 Tab 状态不持久 | ui/panels/HubPanelFragment.kt:29（getScrollTarget 返回 null）、33-40；res/menu/task_bottom_bar.xml 5 项；commit d7e5211 | 触发：用户在交易面板滚动后切底部 Tab；旋转/重建后回到 LLM 页。影响：体验断层；后续再加平台面板无位置。 | 信息架构已触顶，每加一个面板都要再合并。 | 把平台能力收进二级导航（Hub 内左侧列表/抽屉），底部只保留任务域；保存子 Tab 选中态。 | M | 未关闭 |
| D21 | 发布与流程 | P2 | 版本/文档三处不一致：tag 已打但 CHANGELOG 写未发布；AUDIT_REPORT §1 评分表过期；Standby 注释仍写 systemExempted | CHANGELOG.md:5；git tag fusion-v2.1.0；docs/archive/2026-11-audit/AUDIT_REPORT.md:28-43 vs §9.1；StandbyForegroundService.kt:28 | 触发：对外发布/交接。影响：读者无法判断哪个版本包含哪些修复。 | 文档失信后，每次交接都要重新考古。 | 发版时同步 CHANGELOG/报告结论/注释；AUDIT_REPORT 顶部加「当前结论」摘要并标注 §1 已过期。 | S | 已关闭（2026-12-01） |
| D22 | 发布与流程 | P2 | CI 已加（2026-12-02）；release 未配置签名时仍回退 debug 签名 | `.github/workflows/android.yml`；`app/build.gradle:63-64` | 触发：多人协作/发版。影响：CI 已能跑 JVM/lint/node 门禁；release 包仍可用 debug key 签名，不可信。 | CI 已关；签名每次发版仍需人工确认，漏一次就复发。 | 保留 CI；release 强制正式签名，缺失即失败。 | M | 部分关闭（CI 已关 / 签名仍开） |
| D23 | 发布与流程 | P2 | 构建配置债务：Gradle 8.13 deprecated features（不兼容 9.0）；ktor 当前 3 条唯一坐标，未发现重复声明 | 构建输出「Deprecated Gradle features ... incompatible with Gradle 9.0」；app/build.gradle:118-119 | 触发：升级 Gradle/AGP。影响：升级窗口被压缩；重复依赖增加维护噪音。 | 升级成本随时间累积，越晚越贵。 | 开 --warning-mode all 清理；排期 Gradle 9 兼容；ktor 重复声明已复核不存在。 | M | 未关闭 |
| D24 | 可靠性 | P2 | lastSignalByGroup 仅内存、不持久、stop 不清空；重启后「最新信号参数」判定失效 | task/signal/SignalHub.kt:81-82、177-195；task/applet/criterion/SignalCriterion.kt:70-73 | 触发：进程重启后任务先用「最新信号参数」。影响：判定拿不到旧信号 → 任务不执行或走默认。 | 重启后行为与重启前不一致，难复现。 | 持久化每组最近一条（带时间戳），启动时恢复；或明确该判定只用于同批事件。 | S | 已关闭（2026-12-01） |
| D25 | 可靠性 | P2 | 待机恢复队列未实现（PENDING_TASK），重启后挂起任务丢失 | service/StandbyForegroundService.kt:25-26 自述「后续版本实现」 | 触发：进程被杀时仍有待确认/待执行任务。影响：确认队列、运行中任务全部消失。 | 交易场景重启即丢单，且无记录。 | 实现持久化待执行队列 + 启动恢复；至少把丢失任务写入审计。 | L | 已关闭（2026-12-01） |
| D26 | 架构耦合 | P2 | `tasker-engine` 实际是 Android library，依赖 `appcompat` 与 `:ui-automator`，与“纯 JVM 引擎”目标不一致 | `tasker-engine/build.gradle:1-20,37-38`；`task-eng` 源码存在 `android.*` import | 触发：想把 engine 复用到 JVM/CLI 或其他壳。影响：无法脱离 Android UI 依赖独立测试/打包。 | 每次跨壳复用都要处理依赖图，边界继续模糊。 | 记录为待收敛：先把 engine-core 抽为纯 JVM；UI 自动化依赖留在外层。H0–H3 不做强制搬家。 | M | 待收敛 |
| D27 | 发布与流程 | P1 | 真机证据只存 `build/ui-evidence`，`gradlew clean` 后全部丢失；G0–G3 的 248 张截图现为 0，评分只能记 E0 | `build/ui-evidence` 文件数 0；阶段 3 scorecard 15 个 UI 模块中 13 个为 E0；历史 248 张见 2026-11-29 记录 | 触发：任何一次 clean / 换机构建。影响：已完成任务的 E3 无法复核，交付评分失真，回归无法对比。 | 证据不可重建就不可交付；每次 clean 都在消耗可信度。 | 证据改存 `docs/audit/evidence/` 或独立目录（构建清理不触及）；保留策略 ≥30 天；报告引用相对路径。 | S | 已关闭（2026-12-01） |

| D28 | 体验完整性 | P1 | 14 页边界态覆盖不均：8 页有空+错误，4 页仅错误；骨架屏 0 页；权限/限制态仅 permissions 完整；平台页无横屏布局；展开/收起未实现 | `design/final/UI_STATE_MATRIX.md`；`PlatformPageKit.kt:342/359`；`PlatformSubpageActivity.addLoading()` 仅 TextView；`res/layout-land/` 仅旧悬浮窗 2 份 | 触发：断网/无权限/空数据/横屏/超长标题。影响：页面正常态可用，异常态靠 Toast 或空白，验收只能过「好看」不能过「可交付」。 | 每个缺口都会在真机验收时变成一次返工；越晚补，截图基线越难统一。 | 新增 AT-UI-030/031/032 三个任务分别补边界态、横竖屏与展开；先用原型 v2 定文案与布局，再落 app。 | M | 已关闭（2026-12-01） |
| D29 | 体验完整性 | P0 | 14 页 1:1 仍 0/14 达标；页面 1:1 平均 51%，最低 editor 25%；G1 已收 39 图标/PlatformSheet/FilterRow/Motion/任务行资源化；剩余页内编辑器树、骨架 3/14、G2–G5 逐页截图与评分 | `docs/audit/2026-12-02-prototype-1to1-audit.md` §3/§6；`workflow/ui-1to1-closeout-tasks.json`；`ui-1to1-closeout-state.json` | 触发：按 1:1 验收 14 页。影响：功能可用但视觉/交互不同构，不能按“10/10”签收。 | 越晚补，逐页截图与状态基线越难统一；编辑器与 inbox 返工面最大。 | 按 `ui-1to1-closeout` G2–G5 推进：先 008–011 截图/评分，012 页内真实树，再 013–022；设备不可用时先做代码与 JVM/Robolectric 证据。 | L | 未关闭 |
| D30 | 发布与流程 | P1 | 仓库曾并存 v1/v2 原型、A/B/C 变体、设计 zip、34 条旧任务图、旧交付状态与三份旧 Prompt，版本难追溯 | `docs/audit/2026-12-02-repo-consolidation-inventory.md` §1/§3 | 触发：新 AI/人进入仓库。影响：选错原型或按旧 34 条图汇报，结论互相矛盾。 | 每次交接都要考古，交付口径不可复用。 | 本轮移除旧版本；`check_repo_hygiene.js` 强制唯一原型/唯一任务图；新图 `repo-consolidation` 接管。 | S | 已关闭（2026-12-02） |

## 2.1 2026-12-01 收口证据

| ID | 关闭依据 | 验证 |
|---|---|---|
| D04 | `ConfirmQueue` 每信号独立 pendingId；通知/PendingIntent/requestCode 独立；`RiskConfirmReceiver` 只放行单条；收件箱逐条确认 | `ConfirmQueueTest` 4 条通过，提交 `f3c814e` |
| D05 | `GroupSignalGate` 800ms 同组同信号幂等；dispatch 前拦截；`notifyExecuted` 前移 | `SignalCoreTest` 3 条 Gate 用例通过，提交 `235aaf3` |
| D06 | `SignalHttp` 校验 Content-Length/UTF-8 字节；坏值 400、>64KB 413 | `SignalCoreTest` 4 条 HTTP 用例通过，提交 `235aaf3` |
| D07 | token 改 EncryptedSharedPreferences 并迁移旧明文；HTTP 仅绑定 loopback | 编译通过，提交 `dfdc637` |
| D08 | `RiskPolicy` 纯逻辑覆盖 ALLOW/DENY/QUEUED_CONFIRM；HTTP/LLM 测试补齐 | `RiskPolicyTest` 3 条通过，提交 `801a77b`；全量 105 用例 0 失败 |
| D10 | 金融包名正则 + 中英文敏感关键词扩展 | `SafetyPolicyTest` 通过，提交 `9c4490e` |
| D11 | 控件树包 `<UNTRUSTED_SCREEN_DATA>` 并转义；动作白名单、目标包校验、前台漂移阻断 | `ActionExecutorTest` 通过，提交 `9c4490e` |
| D12 | `SignalMetrics` 计数；`/healthz` 鉴权后返回；面板运行计数卡 | `SignalMetricsTest` 通过，提交 `5a5a36a` |
| D13 | `/poll` 溢出计数进入 metrics 与面板 | 编译通过，提交 `5a5a36a` |
| D14 | dispatch 前检查 A11y 连接，不可用返回 503 `executor_down` | `SignalMetricsTest` 通过，提交 `5a5a36a` |
| D15 | HTTP 入口日志 TAG 改 `SignalIngress` | 提交 `3b2ed06`；构建通过 |
| D16 | `LlmConfigStore` 抽到 `task/llm/LlmConfigStore.kt`，注册表只引用 | 提交 `3b2ed06`；全量测试通过 |
| D17 | 预检与 admit 均调用同一个 `SignalHub.checkRisk`；预检只做 429 快速路径，admit 复用同一实现，不再维护第二套判定 | `grep "fun checkRisk"` 仅 1 处；`grep "checkRisk("` 调用点为 `signal/SignalHub.kt` 预检与 `risk/SignalHub.kt` admit |
| D18 | 明确 `XTask.RATE_LIMIT=100ms` 仅为引擎同参数防抖；业务冷却/预算/确认统一走 `GroupRiskConfig`，职责写入 canon | `TRUTH.md` §3；`XTask.kt:40,284-286`；`GroupRiskConfig.kt:11-16` |
| D19 | 非集合整数走 `RangeEditorDialog().asUnary()`，移除 `TODO()` | `ArgumentsEditorDialog.kt:141-145`；构建通过 |
| D21 | `CHANGELOG` 补 `2.2.1`；`REPORT` 更新 4.03；Standby 注释改 `specialUse` | `CHANGELOG.md`、`docs/audit/REPORT.md`、`StandbyForegroundService.kt:28` |
| D24 | `SignalStateStore` 持久化 `lastSignalByGroup` | 提交 `119c872`；编译通过 |
| D25 | `PendingRecoveryStore` 保存待确认快照；`SignalHub` 启动按 taskId 重建 | 提交 `119c872`；编译通过 |
| D27 | 证据迁入 `docs/audit/evidence/`；QA 54 张、交叉矩阵 90 条；`INDEX.md` 定义保留策略 | 提交 `a497ca0`；`cross-matrix.csv` 48 PASS/42 ENV-BLOCKED/0 FAIL |
| D28 | `AT-UI-030/031/032/027/028` 全部 done；边界态、横竖屏、展开补齐 | `workflow/ui-platform-v2-tasks.json`；G0–G5 PASS |

> 残留：D24/D25 的重启恢复尚无设备级 E3；D28 的截图证据在 `docs/audit/evidence/ui-qa/` 与 `docs/audit/evidence/ui-states/`，PNG 按 `.gitignore` 本地保留、不入库。

## 3. 历史已关闭债务（13 条，2026-11 及以前）

| 上轮编号 | 债务/缺陷 | 关闭方式 | 验证证据 | 结论 |
|---|---|---|---|---|
| P0-1a/b/c | 预置任务页面锚点缺 rfc / preloadFlow / elseFlow relation 错误 | 补 rfc + 根 flow 首位 preloadFlow + elseFlow 置 r=1 | tools/check_presets.js 检查 B/C/D 通过 | 已修复 |
| P0-2 | 任务类型硬校验抛异常被吞，信号任务永不执行 | 调度路径改为跳过非本类型任务并记日志，不中断整批 | ResidentTaskScheduler.kt:100-103；全仓无 check(taskType) 调度路径 | 已修复 |
| P0-3 | 风控 admit() 与信号派发路径互不相交 | SignalHub.onSignal 统一走 residentTaskScheduler.dispatch；admit 位于唯一执行入口 | grep '\\.admit\\(' 仅 ResidentTaskScheduler.kt:125 | 已修复 |
| P0-4 / N3 | /poll 先无限重放，后改成每组单值覆盖导致丢单 | 改为有界 FIFO（32 条）+ 消费式读取 | SignalCore.kt:34-65；PendingSignalQueueTest 6 用例 | 已修复 |
| P0-5 | POST /signal 无幂等键，网络重试重复下单 | signal_id + 10 分钟 TTL 去重 | SignalCore.kt:74-104；IdempotencyCacheTest 5 用例 | 已修复 |
| P0-6 | FGS 类型 systemExempted 在 API34+ 崩溃 | 改 specialUse + subtype 属性 + 运行时兜底 | AndroidManifest.xml:139-147；StandbyForegroundService.kt:98-114 | 已修复 |
| N1 | 运行中任务收信号被静默丢弃但接口报成功 | 仅 WaitFor 挂起时注入；否则计 droppedBusy 并记日志 | ResidentTaskScheduler.kt:109-121 | 已修复 |
| N2 | 风控把平台信号记成 event#24 | 抽 SignalEventNames 并优先取 extra 真实信号名 | SignalCore.kt:141-196；SignalEventNamesTest 3 用例 | 已修复 |
| N4 | 开启确认时 HTTP 报 dispatched:0，与「没命中」无法区分 | admit 改三态 + HTTP 返回 status/queued/denied/dropped_busy | risk/SignalHub.kt:69-78；signal/SignalHub.kt:367-385 | 已修复 |
| P1-2 / P1-3 | 未分组任务串信号；贪婪正则解析 JSON | 移除跨组回退；改 kotlinx.serialization 解析 | SignalCriterionRegistry.kt:49-51；SignalCore.kt:112-131；6 用例 | 已修复 |
| P1-4 ~ P1-11 | 币安敏感包缺失 / 导入不校验 checksum / 加载失败静默 / 保活仅开机启动 / 通知权限 / CAMERA | 逐条补白名单、校验、.brk 保留与提示、App.onCreate 启动、POST_NOTIFICATIONS、相机退化 | SafetyPolicy.kt:38-42；MainActivity.kt:466-480；TaskStorage.kt:208-214；App.kt:60-69 | 已修复 |
| P2 组 | /healthz 无鉴权 / 弹窗重复 / 导入不下探 / 探针静默截断 | 最小化 healthz、抽公共弹窗、递归限深、截断标记写文件头 | SignalHub.kt:412-422；ui/common/SignalPlatformDialog.kt；DumpUiTree.kt:40-100 | 已修复 |

## 4. 台账规则

1. **新增债务**：必须带 ID、等级、证据（file:line/命令）、影响、建议动作；没有证据不立项。
2. **关闭债务**：必须写验证命令/输出；只改注释不算关闭。
3. **等级**：P0 = 错误执行/资金损失/崩溃/数据损坏；P1 = 关键路径中断或无验证；P2 = 维护/体验成本。
4. **历史分**：`docs/archive/2026-11-audit/AUDIT_REPORT.md` 中的评分已过期，只作背景，不得作为当前结论。
5. **唯一性**：不得新建第二份债务表；需要表格视图时从本文件导出到 `docs/exports/`，并标记“生成物”。
