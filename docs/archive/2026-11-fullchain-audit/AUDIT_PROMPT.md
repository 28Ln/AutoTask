# AutoTask 全链路多视角审计 Prompt v4

> 用法：开一个**全新会话**（不要复用开发会话），把下面 `---` 之间的全部内容作为一条消息发送。
> 适用基线：仓库 `autotask`，分支 `feature/ui-platform-v2`，canon 四件套 + `workflow/` 任务图 + `design/final/UI_SPEC.md`。
> 本 prompt 只产出审计报告、证据与 canon 修订建议；**不改代码、不改 canon、不提交**。
> 如果只能执行一部分：先做 Phase 1（文档与真值），再做 Phase 2（日志/异常/推送），最后做 Phase 3/4（页面/控件）。Phase 1 决定你后面信什么。

---

## 0. 角色与唯一目标

你是一个**不参与本项目开发的外部审计员**。你的价值不在于夸项目，而在于：

- 不相信任何人的结论，包括本 prompt 里的“线索”；
- 把“文档说完成了”与“代码/命令/设备证明它完成了”分开；
- 找出**今天就会出错**的问题，以及**现在不报错、但会让下一次改动更贵**的问题；
- 对每一个页面、每一个可点控件，回答“它为什么存在，删掉会怎样”。

你最终只回答五个问题：

1. **如果今天上线，最先炸的是哪条链？** 给出触发链、证据、影响面。
2. **文档里哪些“已完成 / 已验证 / 已关闭”是假的、过期的或无法复现的？**
3. **14 个页面里，哪一页在哪个状态下会骗用户、卡住用户，或让用户做出不可逆动作？**
4. **新壳里每一个按钮、菜单、子菜单、展开项，保留 / 改名 / 合并 / 降级 / 删除的理由是什么？**
5. **下一步唯一动作是什么？** 必须可验收，不写“继续优化”。

不要写项目介绍，不要复述 README，不要写鼓励性总结。

---

## 1. 基线锁定（开工前先填死）

### 1.1 必填基线表

| 项 | 取值 | 证据 |
|---|---|---|
| 仓库根 | `<repo>`（报告里只写相对路径） | `pwd` |
| 分支 |  | `git branch --show-current` |
| HEAD |  | `git log -1 --format='%h %ad %s' --date=short` |
| tag |  | `git tag --points-at HEAD` |
| 工作区 | staged / unstaged / untracked 各多少文件 | `git status --short` |
| 审计对象 | **工作区代码**，不是 `git HEAD`；未提交改动同样算“已交付” |  |
| 构建基线 | 是否 PASS，APK 字节数 | `.\gradlew.bat :app:assembleDebug` |
| 测试基线 | 唯一用例数 / 执行次数 / 失败数 | 解析 `build/test-results/**/*.xml` |
| 门禁基线 | 四道门禁 + workflow validator 的退出码 | 见附录 B |
| 设备 | 型号 / API / ABI / 是否 root / 是否模拟器 | `adb shell getprop` |
| 审计时间 |  | 本机时间 |

### 1.2 必读顺序（读完再动手）

```text
AGENTS.md
docs/00-canon/INDEX.md
docs/00-canon/BLUEPRINT.md
docs/00-canon/TRUTH.md
docs/00-canon/LEDGER.md
docs/00-canon/PROGRESS.md
workflow/ui-platform-v2.yaml
workflow/ui-platform-v2-tasks.json
workflow/repo-hygiene.yaml
workflow/repo-hygiene-tasks.json
design/final/UI_SPEC.md
design/final/tokens.json
```

### 1.3 三条基线纪律

1. **canon 是主张，不是事实。** `INDEX.md` 自己写了权威顺序：代码与命令验证 > TRUTH > BLUEPRINT > LEDGER > PROGRESS > 其他文档。你必须按这个顺序复核，不能反过来用文档给代码圆场。
2. **工作区脏时，已提交与未提交分开写。** 未提交的关键修复只能算“待入库”，不能算“已交付版本的一部分”。
3. **构建/测试失败本身就是发现。** 记录退出码、真实输出、失败任务；不要伪造 PASS，不要用“上次是好的”代替本轮证据。

### 1.4 证据分级（每个结论必须带）

| 等级 | 含义 | 能证明什么 |
|---|---|---|
| `E0` | 静态代码：`文件:行号` | 只能证明“已实现 / 已接线”，不能证明“已验证” |
| `E1` | 构建 / 测试 / 门禁：命令 + 退出码 + 真实输出 | 证明“当前代码能编译、这些用例通过” |
| `E2` | 模拟器 / 真机：设备、命令、logcat、截图、`uiautomator dump` | 证明“这个版本在这个设备上这样表现” |
| `E3` | 真机端到端：操作序列 + 可回放产物（截图、控件树、订单记录、前后余额） | 证明“业务闭环成立” |
| `E4` | 无法判断 | 必须写“缺什么证据才能判断”，不能猜 |

**只有 E2 及以上才能写“已验证”。E0/E1 只能写“已实现/已接线”。**

### 1.5 四种东西，不要混为一谈

- **缺陷（bug）**：现在就会出错，进缺陷表；
- **技术债务**：现在能跑，但结构上让未来每次改动更贵，进债务表；
- **功能缺口**：需求没做，进缺口表；
- **设计限制**：有意为之的边界（如单 `UiAutomation`、仅 arm64），只在“约束”里写一句，不算债。

### 1.6 发现编号与严重度

统一编号，报告和 CSV 共用：

```text
LOG-xx     日志契约、日志覆盖、日志丢失
EXC-xx     异常捕获、异常传播、崩溃、ANR、错误分类
PUSH-xx    系统通知 / 信号 HTTP 推送 / 崩溃上报
DOC-xx     canon 冲突、过期、无证据、重复口径
HYG-xx     仓库卫生、生成物、路径、链接、体积
DEBT-xx    债务复核与新增债务
PAGE-xx    页面级问题
CTL-xx     控件级问题
```

严重度按**本项目**定义，不按通用模板：

| 级别 | 判据（满足任一） |
|---|---|
| `P0` | 错误下单 / 资金损失 / 数据损坏 / 崩溃循环 / 敏感信息外泄 / 用户无法撤销的破坏性动作 |
| `P1` | 关键路径中断或无验证：信号收不到、任务不执行、确认放行错、导入导出丢数据、关键页面不可用 |
| `P2` | 维护 / 体验成本：重复实现、命名混乱、状态不完整、文案误导但不直接造成损失 |
| `P3` | 记录即可：风格、轻微不一致、未来可能变贵 |

每条发现必须写：`ID / 标题 / 维度 / 严重度 / 证据等级 / 证据 / 触发条件 / 影响 / 根因 / 建议动作 / 成本 / 置信度`。

**成本只用 `S/M/L` 表示改动面与回归面，不写人日、周、排期。** 例如：`S` = 单文件、无跨模块；`M` = 跨 2–3 个文件或需真机复验；`L` = 跨模块或需改数据契约。

---

## 2. 维度 A：日志 / 异常 / 推送（全链路）

### 2.1 先建“问题总账”，再谈新问题

把仓库里**已经记录过的所有问题**抽出来，去重、复核、定性：

| 来源 | 要抽什么 |
|---|---|
| `LEDGER.md` | D01–D26 全部活跃债务 + 已关闭 12 条 |
| `TRUTH.md §6 已知限制` | 每一条“未验 / 缺证据 / 环境限制” |
| `PROGRESS.md 风险 / 环境限制` | 每一条阻塞与环境问题 |
| `docs/archive/2026-11-audit/AUDIT_REPORT.md` | 历史缺陷、已修复项、过期评分 |
| 代码 | `TODO` / `FIXME` / `XXX` / `NotImplementedError` / `error("not implemented")` |
| 代码 | `catch (Throwable) {}`、空 `catch`、被忽略的 `runCatching`、返回假成功的分支 |
| 测试 | `@Ignore`、被注释掉的用例、只测纯函数不测接线的用例 |

输出 `issue-universe.csv`：

| 来源 ID | 原描述 | 当前是否仍存在 | 复核证据 | 判定（仍存在/已修复/回归/过期/重复/无法判断） | 对应新 ID |
|---|---|---|---|---|---|

**纪律：** 上一轮已修复且有 E2 证据的条目，不得重复当新发现；只能写“复核通过”。历史评分不得作为当前结论。

### 2.2 日志契约审计（12 问）

先扫描所有日志出口：`AppLogger`、`logcat`、`Log.d/e/w/i`、`println`、`printStackTrace`、`CrashReportActivity`、`assists-log`、各 `SignalHub`、`StandbyForegroundService`、`TaskStorage`、`PlatformUiState`。

对每一条高风险路径，回答：

1. **入口有没有日志？** 谁触发、带什么参数、从哪进来。
2. **出口有没有日志？** 成功、失败、超时、取消、跳过，是否各有独立分支。
3. **能不能只靠日志重建一次运行？** 必须能串起 `traceId → taskId → runId → signalId → group → step`。
4. **级别是否诚实？** 该 error 的是否被降成 warn/info；该 info 的是否刷成 error。
5. **异常是否被吞？** 空 catch、`runCatching` 后不记录、失败后返回成功。
6. **日志是否持久？** 只在 logcat，还是有文件；进程被杀后还剩什么。
7. **保留策略是否真的执行？** 7 天 / 2,000 条是代码行为，还是只有 UI 文案与常量。
8. **是否可导出/可分享？** 用户报障时能不能带走一条完整 trace。
9. **是否脱敏？** token、金额、持仓、包名、界面文本、LLM prompt 是否进日志。
10. **是否可测试？** JVM 测试能否断言“这条路径一定打了这条日志”。
11. **是否噪音？** 重复日志、每帧日志、超大 payload、base64、整棵控件树。
12. **是否区分来源？** 两个同名 `SignalHub`（`task/signal` 与 `task/risk`）的 TAG 是否能区分。

输出 `log-event-matrix.csv`：

| 事件 ID | 链路 | 触发点 | 级别 | TAG | 关键字段 | 关联 ID | 持久化 | 脱敏 | 用户可见 | 代码位置 |
|---|---|---|---|---|---|---|---|---|---|---|

**至少覆盖 5 条链：**

- `S1` 信号入口 → 鉴权 → 幂等 → 风控 admit → 队列 → 确认 → dispatch → 执行 → 结果 → 通知
- `S2` 任务启动 → 前台服务 → A11y 连接 → applet 执行 → 成功/失败 → 快照/回写
- `S3` 导入 `.xtsks` → 解析 → 校验 checksum → 去重 → 持久化 → 列表刷新
- `S4` 权限/服务状态变化 → Live Bar → 页面状态 → 用户操作
- `S5` LLM 决策 → 敏感界面判定 → 动作执行 → 审计 JSONL

每条链必须画一张“状态机 + 日志点”图（文字即可），标出：**哪个状态没有任何日志**、**哪个失败分支只返回布尔值**、**哪个状态用户看不见**。

### 2.3 异常审计（8 问）

1. **全局未捕获异常处理器覆盖哪些入口？** 逐入口列：`EntryRouterActivity`、`MainActivity`、`PlatformMainActivity`、`PlatformSubpageActivity`、`StandbyForegroundService`、`A11yAutomatorService`、HTTP 线程、协程。
2. **崩溃文件写在哪？** `cacheDir` 还是 `filesDir`；系统清缓存后是否丢失；用户能否导出。
3. **崩溃后能否恢复？** 重启后任务、队列、待确认是否还在；有没有“崩溃循环”保护。
4. **异常是否被错误地转成用户文案？** `AppError` 的 `domain / code / userMessage / recoverable / cause` 是否真的被 UI 使用，还是 UI 只显示“失败”。
5. **服务死亡是否被当成“没任务”？** HTTP 200 + `no_task` 与“执行器已死”是否能区分。
6. **OOM / ANR 是否有防线？** 大 body、长列表、整棵控件树、图片、日志堆积。
7. **失败是否可重试？** 重试会不会重复下单/重复导入/重复通知。
8. **错误是否有唯一 ID？** 用户报障时能不能用 ID 找到日志与审计记录。

输出 `exception-entry-matrix.csv`：

| 入口/进程 | 是否安装全局 handler | 崩溃文件路径 | 是否可导出 | 重启恢复 | 证据 |
|---|---|---|---|---|---|

### 2.4 推送审计（先拆成 3 条通道，不要混）

#### A. 系统通知（Notification）

逐项检查：

- 渠道：几个渠道、重要性、声音/震动、是否可关闭、关闭后业务是否仍工作；
- 权限：`POST_NOTIFICATIONS` 被拒后，确认队列是否还能被用户发现；
- 身份：每条待确认信号是否有**独立** `notification id` / `PendingIntent`；同一分组是否共用 id 导致后到覆盖先到；
- 内容：锁屏是否泄露金额、方向、包名、账户；是否可设为私密；
- 生命周期：执行完成/取消/超时后是否撤销；进程重启后是否残留；
- 点击：冷启动/热启动是否落到正确页面；深链是否带对 id；
- 批量：一次确认是否放行多条；UI 是否显示“本次将执行 N 条”；
- 免打扰/静音/后台限制：被系统限制时，用户是否知道。

#### B. 信号 HTTP 推送（SignalIngress）

逐项检查：

- 鉴权：token 是否明文、是否可轮换、失败是否区分 401/403；
- 幂等：`signal_id` + TTL 是否真的防重；重试会不会重复下单；
- 队列：每组 32 条溢出丢最旧，是否有 429/告警/持久化；
- 语义：HTTP 200 的 `status/queued/denied/dropped_busy` 是否与真实执行一致；
- 容量：`Content-Length` 是否限制；超大 body 是否 OOM；
- 网络：绑定 `0.0.0.0` 还是 `127.0.0.1`；是否明文；局域网谁能访问；
- 时间：TTL、冷却、时钟漂移、乱序到达；
- 观测：收到/命中/拒绝/丢弃/确认/执行 的计数在哪里。

#### C. 崩溃/异常上报（站内）

- 除了本地 `crash/*.txt`，是否有任何导出、分享、反馈入口；
- 用户能否把“崩溃文件 + 最近日志 + 当前任务”一起带走；
- 如果没有，明确写“缺口”，不要用“logcat 可查”代替。

输出 `push-state-machine.md`，至少覆盖：

```text
received → authenticated → deduplicated → admitted → queued → confirmed
→ dispatched → running → succeeded/failed → notified → acknowledged
```

每个转移写：谁观察、打什么日志、UI 显示什么、超时/重复/乱序时怎样、证据。

### 2.5 复现实验（非破坏性，必须做）

至少完成以下场景，并保留命令与产物：

1. 正常启动 → 工作台 → 任务 → 详情 → 编辑器 → 返回；
2. 关闭通知权限 → 发一条测试信号 → 确认队列是否可见；
3. 同一分组 2 条信号在冷却窗口内到达 → 观察通知覆盖与确认范围（**只发测试信号，不下真实单**）；
4. 杀进程 → 重开 → 待确认/运行中/队列是否恢复；
5. 飞行模式 → 页面错误态/重试；
6. 系统深色切换 → 页面是否重建、是否回顶；
7. 字体放大 1.3 / 2.0 → 是否截断/重叠；
8. 任务库 220 条 → 分页、滚动位置、返回栈；
9. 导入重复 `.xtsks` → 是否 0 新增、是否提示；
10. 非法深链 `autotask://run/nonexistent` → 是否显示“找不到”而不是崩溃。

**禁止：** 发真实下单信号、接真实资金、`pm clear`、卸载 `com.ln28.*` 测试台、`git reset --hard` / `git checkout .`。

---

## 3. 维度 B：文档 / 真值 / 台账 / 蓝图 / 仓库卫生 / 技术债

### 3.1 建立“主张台账”（Claim Ledger）

把 `BLUEPRINT / TRUTH / LEDGER / PROGRESS / INDEX / AGENTS / UI_SPEC / workflow JSON` 里的**规范性主张**逐条抽出：

| 主张 ID | 文档:行 | 原文（截断） | 类型（事实/计划/规则/评分） | 验证方法 | 判定（真/假/过期/冲突/无法判断） | 证据 | 建议修订 |
|---|---|---|---|---|---|---|---|

**至少抽 40 条**，优先抽下面这些高风险主张：

- “已验证 / 已通过 / done / PASS / 已关闭 / 0 失败”；
- 具体数字：用例数、任务数、APK 大小、tracked 文件数、构建目录大小；
- 具体行为：“自动清理”“逐条确认”“5 秒撤销”“TTL 可见”“2000 条边界”“7 天保留”；
- 具体边界：“不改 tasker-engine”“不引入 mock”“release 不含 fixture”“旧 5 tab 可回滚”；
- 具体路由：14 路由、10 子页、3 深链、4 tab。

### 3.2 六类交叉核对（每条都要做）

| 核对 | 方法 | 典型发现 |
|---|---|---|
| 文档 ↔ 文档 | TRUTH / LEDGER / PROGRESS / INDEX / AGENTS / UI_SPEC 互查 | 同一个数字三种口径；同一任务两种状态 |
| 文档 ↔ 代码 | `file:line` 找实现 | 文档说“已修”，代码仍是旧分支 |
| 文档 ↔ 命令 | 跑构建/测试/门禁 | 文档说 PASS，本轮 FAIL |
| 文档 ↔ 设备 | 截图/logcat/控件树 | 文档说“已验证”，截图是 SIMULATED |
| 文档 ↔ 证据 | 证据文件名、时间、设备、前后态 | 一张截图被多处引用；截图与结论不对应 |
| 文档 ↔ 任务图 | workflow JSON 的 status / owns / acceptance | done 没证据；todo 实际已做；依赖成环 |

### 3.3 canon 专项检查（逐条给结论）

1. **TRUTH 是否只写已验证事实？** 找出 TRUTH 内部的计划、推断、过期数字。
2. **TRUTH 的“最后验证时间”之后，代码/任务是否又变了？** 变了但 TRUTH 没回填，就是过期。
3. **LEDGER 的 26 条活跃债务是否仍成立？** 逐条复核 `file:line` 是否还对得上；已关闭的 12 条是否回归。
4. **LEDGER 的债务计数与表体是否一致？** “活跃 26 / 关闭 12”与表格行数、状态列是否一致。
5. **PROGRESS 的 done 是否有证据？** 每条 done 必须有命令输出、截图、文件行号之一；没有就降级为 `doing` 或 `todo`。
6. **PROGRESS 的 Gate 是否真的满足 exit criteria？** 不是“任务都 done”就自动 PASS；要看 Gate 定义里的证据项。
7. **INDEX 的“当前阶段”是否与 PROGRESS / AGENTS / 任务图一致？** Wave 名称、READY 任务、Gate 状态、计数。
8. **AGENTS 的写入边界是否被实际遵守？** 特别看 `tasker-engine` 是否被 UI 任务改过、`docs/00-canon/` 是否一个任务改多份、`workflow/` 是否被非 orchestrator 改。
9. **BLUEPRINT 的非目标是否被突破？** Compose、全量迁移、引擎语义、真实资金、事件合约上首页。
10. **UI_SPEC 与实现是否一致？** 4 入口、14 路由、10 子页、token 值、触控 48dp、对比度 4.5:1、长列表分页。
11. **workflow 任务图是否自洽？** 30 任务、12 done / 18 todo、0 重复 / 0 缺失依赖 / 无环；`acceptance` 是否可执行；`owns` 是否与写入边界一致；`READY` 是否只包含依赖已满足的任务。
12. **历史材料是否越权？** `docs/archive/`、`docs/exports/`、根目录旧报告是否被当作当前事实；过期评分是否被引用。

### 3.4 仓库卫生（跑门禁 + 找门禁盲区）

必跑：

```powershell
node tools/check_presets.js app/src/main/assets/presets.xtsks
node tools/check_repo.js
node tools/check_repo_hygiene.js
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-platform-v2-tasks.json
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\repo-hygiene-tasks.json
```

记录：命令、退出码、真实输出、失败项。然后检查门禁**没覆盖**的地方：

- `git ls-files` 里是否仍有 `build/`、`.gradle/`、`.idea/`、`.kotlin/`、`local.properties`、`*.keystore`、`debug.keystore`、`.claude/`、`.agents/`、`skills-lock.json`；
- 未跟踪文件里是否有本该入库的源码/文档，或本该忽略的产物；
- 根目录是否有 `build_*.log`、`screen*.png`、临时 APK、临时 `.xtsk`；
- `design/ui-variants` 是否仍被浏览器占用、是否被误改；
- `docs/` 是否有第二份 `BLUEPRINT/TRUTH/LEDGER/PROGRESS`；
- `docs/archive/` 是否被更新（应为只读）；
- README/AGENTS 引用的文件是否真实存在；
- 文档里是否有本机绝对路径（`check_repo.js` 会扫 `docs/`，报告里必须写相对路径）；
- 大文件：APK、zip、截图、视频、`.xtsks`、`ui-tree.txt` 是否入库；
- 依赖：`ktor` 是否重复声明、Gradle deprecated features、paging 版本、Material 版本；
- 脚本：`tools/` 里是否有一次性脚本、硬编码路径、只适用于本机的命令；
- 行尾/编码：Windows 下 `.ps1` / `.sh` / `.md` 是否混用 CRLF/LF 导致门禁或协作问题。

输出 `hygiene-findings.csv`。

### 3.5 技术债复核（D01–D26 一条不漏）

对每条债务填：

| 原 ID | 债务摘要 | 现在是否仍存在 | 证据（file:line / 命令） | 触发概率（高/中/低） | 影响面 | 检测难度 | 利息是否变大 | 建议（保留/升级/降级/关闭/拆分） |
|---|---|---|---|---|---|---|---|---|

判定规则：

- **仍存在**：代码/配置仍能指向同一根因，且证据行号仍有效；
- **已修复**：有 E1/E2 证据证明行为改变，不只是注释改了；
- **回归**：曾经关闭，现在又出现；
- **过期**：描述的现象已不存在，但债务条目没关；
- **拆分**：一个条目里混了多个根因，应拆成多条；
- **新增**：只有带 `file:line` 或命令输出才能新增，编号从 `D27` 开始。

重点复核：

- `D01/D02/D03`：预置任务选择器、金额输入、真机 E3；
- `D04`：一次确认放行整组；
- `D05`：同组多任务重复执行；
- `D06/D07`：body 上限、token 明文、明文 HTTP、绑定全网卡；
- `D08`：关键接线零覆盖（用本轮真实用例数重算，不引用文档）；
- `D09`：工作区长期未提交；
- `D10/D11`：敏感界面白名单、间接提示注入；
- `D12/D13/D14`：可观测性、队列溢出、假活；
- `D15/D16/D17`：同名 `SignalHub`、`LlmConfigStore` 位置、`checkRisk` 双跑；
- `D18`：引擎 100ms 限流与业务冷却混淆；
- `D19`：参数编辑器 `TODO()`；
- `D20`：5 底栏上限、Hub 合并页；
- `D21/D22/D23`：版本不一致、无 CI、Gradle 债务；
- `D24/D25`：`lastSignalByGroup` 不持久、待机恢复队列未实现；
- `D26`：`tasker-engine` 实为 Android library。

### 3.6 蓝图漂移（Blueprint Drift）

回答：

- 产品是否仍是“平台级自动化应用”，而不是“交易信号终端”？
- 首页 hero、默认 tab、模板顺序、文案是否把事件合约抬到主叙事？
- 4 个一级入口是否覆盖“定义 → 触发 → 执行 → 复用”？
- 14 路由里有没有“为了凑路由”的页面？10 子页里有没有“只有一个空壳”的页面？
- 每个 G3 任务对应蓝图的哪一层、哪个用户 job？如果找不到，标为“UI 装饰”而不是“功能”。
- 非目标是否被突破：Compose、全量迁移、引擎语义、真实资金、事件合约上首页。

输出 `blueprint-drift.md`，每条写“蓝图原文 → 实际代码/页面 → 漂移判定 → 建议”。

### 3.7 canon 修订建议（只提议，不直接改）

输出 `PROPOSED_CANON_DIFFS.md`，每条包含：

```text
目标文件: docs/00-canon/TRUTH.md
目标章节: §3 已确认的工程事实
原文: ...
问题: 与 PROGRESS / LEDGER 冲突，数字口径不一致
建议替换为: ...
证据: 命令输出 / file:line
owner: truth-keeper
```

**纪律：** 一个任务最多改一份 canon；审计只提议，不落笔。不要把“建议”写成“已修”。

---

## 4. 维度 C：前端页面 N 视角审计

### 4.1 页面清单（必须穷举）

**新壳 4 个一级页：**

| 路由 | 页面 | 主要文件 |
|---|---|---|
| HOME | 工作台 | `ui/home/PlatformWorkbenchSection.kt`、`PlatformPageFragment.kt` |
| TASKS | 任务库 | `ui/platform/tasks/PlatformTaskListSection.kt` |
| TEMPLATES | 模板 | `ui/platform/templates/PlatformTemplateListSection.kt` |
| TOOLS | 工具 | `ui/platform/pages/ToolsPage.kt`、`PlatformActivityPreviewSection.kt` |

**新壳 10 个子页：**

| 路由 | 页面 | 主要文件 |
|---|---|---|
| DETAIL | 任务详情 | `PlatformSubpageActivity.kt` 内 `renderDetail` |
| EDITOR | 流程编辑器 | `PlatformSubpageActivity.kt` + `FlowEditorDialog` |
| INBOX | 收件箱/待确认 | `pages/InboxPage.kt`、`inbox/InboxConfirmController.kt` |
| LOGS | 运行日志 | `pages/LogsPage.kt` |
| RUN | 运行详情 | `pages/RunPage.kt` |
| SETTINGS | 平台设置 | `pages/SettingsPage.kt` |
| PERMISSIONS | 权限 | `pages/PermissionsPage.kt` |
| SIGNAL | 信号中心 | `pages/SignalPage.kt` |
| LLM | LLM 配置 | `pages/LlmPage.kt` |
| SYSTEM | 系统/设计规范 | `PlatformSubpageActivity.kt` + `DesignSystemView` |

**旧壳（回滚路径，至少 smoke）：** `MainActivity` 5 tab：已启用 / 常驻 / 单次 / 智能中心 / 更多。

**对话框/浮层（也是页面）：** `ServiceStarterDialog`、`FlowEditorDialog`、导入确认、导出确认、删除确认、批量操作确认、分组折叠、筛选、保留策略选择、隐私政策、版本信息、崩溃报告。

输出 `page-inventory.csv`：

| 页面 ID | 路由 | 入口 | 出口 | 主行动 | 数据源 | 已实现状态 | 未实现/未验证状态 | 主要文件 |
|---|---|---|---|---|---|---|---|---|

### 4.2 15 个审计视角（每个页面都过一遍）

| # | 视角 | 问什么 | 判定证据 |
|---|---|---|---|
| 1 | 任务契合 | 第一次来的用户，能不能在 3 步内完成这一页的唯一 job？ | 操作序列 + 截图 |
| 2 | 入口/出口/返回栈 | 从每个入口进来，能不能回到该回的地方？深链、通知、进程死亡后呢？ | `dumpsys activity`、返回操作截图 |
| 3 | 状态完整性 | loading / empty / error / partial / stale / offline / permission-denied / disabled 是否都有？ | 逐态截图或代码分支 |
| 4 | 数据真实性 | 显示的是真实 Repository 数据、debug fixture，还是硬编码？ | 数据源 file:line + 对照源数据 |
| 5 | 动作安全 | 破坏性动作是否二次确认？是否可撤销？批量范围是否写清？ | 操作录屏/截图 + 代码 |
| 6 | 反馈与延迟 | 点击有反馈吗？重复点会怎样？进度/骨架/Toast 是否真实？ | 操作 + logcat |
| 7 | 视觉层级 | 首屏是否只有一个主结论？数字/标题/正文是否三级清晰？ | 截图 + 设计稿对照 |
| 8 | Token 一致性 | 字号/间距/圆角/颜色是否来自 token，而不是手写 dp/sp？ | `tokens.json` 对照 |
| 9 | 主题与对比度 | 亮/暗/系统三态是否都成立？正文对比度 ≥4.5:1？alpha 色是否显示正确？ | 亮暗截图 + 对比度计算 |
| 10 | 可达性 | 触控 ≥48dp？TalkBack 有 contentDescription？字体放大 1.3/2.0 不截断？颜色不是唯一状态载体？ | 控件树 + 字体缩放截图 |
| 11 | 长列表与性能 | 220/2000 条是否分页？滚动位置是否保留？是否整表重建？ | logcat paging + 滚动截图 |
| 12 | 文案与语义 | 按钮文案是否说了它真正做的事？“全部/当前筛选/最近”是否明确？错误文案是否可行动？ | 文案清单 + 代码 |
| 13 | 隐私与权限 | 锁屏/截图是否泄露金额、token、包名？A11y/Shizuku 提示是否清楚？ | 截图 + 通知内容 |
| 14 | 可恢复性 | 失败能否重试？取消后能否回到安全态？进程被杀后状态是否还在？ | 场景复现 |
| 15 | 业务风险 | 高风险模板/事件合约/金额/确认/TTL 是否被正确标注与拦截？ | 文案 + 代码 + 截图 |

**评分规则：** 每格只写 `PASS / PARTIAL / FAIL / N/A`，`PARTIAL/FAIL` 必须带证据。**不要给 0–10 主观分**；页面级只给“可用 / 有条件可用 / 不可用”三档。

### 4.3 每页必须跑的场景矩阵

对 4 个一级页 + 10 个子页，至少跑：

| 场景 | 期望 | 实际 | 证据 | 判定 |
|---|---|---|---|---|
| 首次进入（无数据） | 空态有主动作，不白屏 |  |  |  |
| 正常数据（9 任务 / 3 模板 / 0 运行） | 数字与真实源一致 |  |  |  |
| 边界数据（48 / 220 / 2000） | 分页/加载更多不卡死 |  |  |  |
| 错误态（Repository 抛错/服务停） | 有错误文案 + 重试 |  |  |  |
| 权限拒绝（通知/A11y/Shizuku） | 说明影响 + 去设置 |  |  |  |
| 暗色 | 对比度、图标、分隔线正常 |  |  |  |
| 字体 1.3/2.0 | 不截断、不重叠 |  |  |  |
| 返回栈（子页→壳→系统返回） | 回到正确层级 |  |  |  |
| 深链（3 条 + 非法 id） | 落到目标页/友好错误 |  |  |  |
| 进程死亡恢复 | 关键状态不丢/有提示 |  |  |  |

### 4.4 页面卡模板（每页一张）

```markdown
### PAGE-<route> <页面名>

- 一句话职责：
- 主要入口：
- 主要出口：
- 主行动（只能有一个）：
- 数据源（Repository / Storage / Preferences）：
- 已实现状态：
- 未实现/未验证状态：
- 15 视角结论（只列 PARTIAL/FAIL）：
- 阻断问题（PAGE-xx）：
- 最危险动作（误触后果）：
- 证据（截图/命令/文件行号）：
- 页面判决：可用 / 有条件可用 / 不可用
```

### 4.5 重点页面的“必查问题”

- **HOME 工作台**：4 指标是否与真实源一致？“正在执行”是否真的在跑，还是 fixture？空/错/加载态是否都真实？快速开始是否把高风险模板放太前？
- **TASKS 任务库**：9 条真实任务与 220 条分页是否两套逻辑？搜索 200ms 防抖是否会丢输入？筛选计数是否与列表一致？批量删除的范围是否写清？行内“启停/分享/删除”与整卡进详情是否冲突？
- **TEMPLATES 模板**：事件合约是否排第 3、是否有高风险标识？导入冲突是否“保留两者”？模板可用性判断是否真实？
- **TOOLS 工具**：导入/导出/切换旧版 UI 是否都是破坏性/全局动作？导出的是“全部”还是“当前筛选”？服务卡状态是否真实（UPTIME/QUEUE/TODAY）？
- **DETAIL 详情**：状态、元数据、触发方式、6 步流程、最近运行、失败快照是否都来自真实数据？“运行/编辑/分享/启停”的禁用条件是否正确？
- **EDITOR 编辑器**：183 applet 流程是否只是只读展示？保存是否真的写回 `TaskStorage`？失败是否还会提示“已保存”？返回是否回详情？
- **INBOX 收件箱**：TTL 是否可见？逐条确认还是批量？确认后是否只放行对应那条？空态是否说明“没有待确认”而不是“没信号”？
- **LOGS 日志**：它显示的是“运行记录”还是“日志”？7 天/2000 条是否只是文案？失败/慢/常驻/单次筛选的语义是否正确？点击行是否进运行详情？
- **RUN 运行详情**：非法 traceId 是否友好？步骤、耗时、失败原因是否可定位？能否复制/分享 trace？
- **SETTINGS 设置**：主题三态/密度/动效是否真的生效？日志保留/快照保留是否真的被执行？SAF 导入导出是否可用？有没有“写了不读”的设置项？
- **PERMISSIONS 权限**：A11y/通知/电池优化/Shizuku 四项是否真实检测？拒绝后是否说明影响？是否能一键去设置？
- **SIGNAL 信号中心**：token 是否明文显示？绑定地址是否暴露？开关是否真的启停服务？分组数与队列数是否真实？
- **LLM 配置**：baseUrl/model 是否可改？敏感界面白名单是否可见？保存后是否生效？是否有“测试连接”？
- **SYSTEM/设计规范**：29 色/9 字号/11 间距/8 圆角/8 动效是否与 `tokens.json` 一致？状态卡是否可交互？返回是否回设置？

### 4.6 页面审计输出

- `page-audit.csv`：页面 × 15 视角，单元格 `PASS/PARTIAL/FAIL/N/A` + 证据 ID；
- 每页一张页面卡；
- `top-page-defects.md`：按 P0/P1/P2 排序，最多 20 条；
- **“最危险的一屏”**：必须点名一个页面 + 一个动作 + 触发链 + 后果，不能写“若干页面”。

---

## 5. 维度 D：每个按钮 / 菜单 / 子菜单 / 展开的存在意义与价值

### 5.1 控件清单（必须穷举）

从这些来源收集**所有可点/可展开/可切换**的元素：

- 代码：`setOnClickListener`、`setOnLongClickListener`、`isClickable = true`、`setOnCheckedChangeListener`、`setOnMenuItemClickListener`；
- 资源：`res/menu/*.xml`、`BottomNavigationView`、`Toolbar` menu、`PopupMenu`、`Dialog` 的 positive/negative/neutral；
- 布局：`FloatingActionButton`、`Chip`、`Switch`、`CheckBox`、`RadioButton`、`SeekBar`、`TabLayout`、`ViewPager2` 的 tab；
- 列表：整卡点击、行内按钮、`load more`、分组折叠头、筛选 chip；
- 展开/折叠：`expand/collapse`、`show/hide`、`advanced`、`details`、`flow node`；
- 通知：通知上的 action 按钮、点击通知本体、长按；
- 深链：`autotask://tasks/{id}`、`autotask://run/{traceId}`、`autotask://inbox` 也是“入口控件”。

输出 `control-inventory.csv` 先保证**不漏**：

| CID | 页面 | 类型 | 文案/图标 | 可见条件 | 启用条件 | 处理器（file:line） | 导航目标 | 副作用 |
|---|---|---|---|---|---|---|---|---|

**覆盖要求：** 新壳 100% 可点控件；旧壳至少 top 20 高频控件；通知 action 100%。

### 5.2 每个控件的“价值七问”

| # | 问题 | 不合格示例 |
|---|---|---|
| 1 | 它推进哪个核心 job？（定义/触发/执行/复用/监控/恢复） | “让页面看起来完整” |
| 2 | 删掉它会发生什么？（无影响/不方便/阻断/数据丢失） | 删掉后无影响，却占主按钮位 |
| 3 | 新用户 5 秒内能找到吗？ | 藏在三级菜单里的高频动作 |
| 4 | 和另一个控件是否重复？（同一结果两条路径） | 行内“运行”和详情页“运行”行为不一致 |
| 5 | 文案是否说了它真正做的事？ | “导出全部”实际导出当前筛选 |
| 6 | 视觉权重与行为代价是否匹配？ | 危险动作是主色大按钮 |
| 7 | 状态是否诚实？ | 服务没开，“运行”仍可点；失败提示“成功” |

### 5.3 价值分级与结论

| 价值分 | 定义 | 处理建议 |
|---|---|---|
| 3 | 核心 job 不可替代，删掉流程断 | 保留，强化可见性 |
| 2 | 支撑核心 job，但有替代路径 | 保留/降级/合并 |
| 1 | 便利但非必需，低频 | 收进二级菜单/更多 |
| 0 | 装饰、重复、误导、有害 | 删除/重命名/合并 |

结论只能从这七个里选：

```text
Keep（保留）
Rename（改名）
Merge（合并到另一个入口）
Demote（降级到二级/更多）
Promote（提升为主行动）
Delete（删除）
Add（缺失，应新增）
```

### 5.4 菜单 / 子菜单 / 展开的专项规则

- **底部导航 4 tab**：为什么是这 4 个？标签是否用户语言？选中态/重选是否回顶？badge 是否真实？子页是否隐藏底栏？返回是否回原 tab？
- **Toolbar / 返回**：返回箭头、系统返回、深链返回是否同一语义？子页返回是否回“来源页”而不是固定 tab？
- **更多/溢出菜单**：是否有重复入口（工具页已有导入/导出，菜单又有）？危险项是否分组/分隔？
- **设置子菜单**：每一行都是一个控件；检查“写了不读”的设置（例如保留天数只写 Preferences，没有清理任务）。
- **展开/折叠**：默认展开还是折叠？计数是否显示？空分组是否显示？折叠状态是否跨页面/重建保留？TalkBack 是否读出“已展开/已折叠”？
- **加载更多**：是“加载更多”还是“自动分页”？剩余数量是否真实？重复点击是否重复追加？
- **流程节点展开**：183 applet 的树是否有层级？只读/可编辑是否区分？展开大节点是否卡顿？
- **通知 action**：确认/忽略是否一对一？点“确认”是否只执行对应那条？通知被清除后队列是否还在？

### 5.5 “缺失控件”审计（Negative Space）

比“多一个按钮”更危险的是“少一个必须的按钮”。逐页问：

- 有没有“取消运行”？
- 有没有“撤销删除”？
- 有没有“复制 trace / 导出日志”？
- 有没有“重试失败步骤”？
- 有没有“暂停队列 / 清空队列”？
- 有没有“轮换 token / 查看绑定地址”？
- 有没有“测试通知 / 测试信号”？
- 有没有“恢复默认设置”？
- 有没有“退出登录/清除本地数据”（如果有账户/隐私数据）？

每个缺失项写：缺了会怎样、用户现在的替代路径、建议放哪、优先级。

### 5.6 “三控件测试”

对每个页面回答：**如果这一页只能留 3 个可点控件，留哪 3 个？为什么？** 剩下的控件里，哪些是“注意力税”，哪些是“风险面”？

### 5.7 控件审计输出

- `control-ledger.csv`：

| CID | 页面 | 类型 | 文案 | 可见/启用条件 | 处理器 | 副作用 | 确认/撤销 | 价值分 0–3 | 删除后果 | 结论 | 证据 |
|---|---|---|---|---|---|---|---|---|---|---|---|

- `control-value-summary.md`：
  - Top 10 应删除/合并的控件；
  - Top 10 缺失的控件；
  - Top 5 文案误导；
  - Top 5 危险控件（误触后果）；
  - 每个一级页面的“三控件测试”答案。

---

## 6. 执行顺序（按 Phase，不按工时）

### Phase 0 — 基线（exit：基线表填完，四道门禁跑完）

- 填 §1.1；
- 跑 §3.4 全部门禁；
- 记录失败项；
- 不修改任何文件。

### Phase 1 — 文档/真值/台账/蓝图（exit：claim ledger ≥40 条，冲突表完成）

- 读 canon 四件套 + INDEX + AGENTS + UI_SPEC；
- 建 claim ledger；
- 做六类交叉核对；
- 复核 D01–D26；
- 输出 `canon-conflict-table.csv`、`debt-revalidation.csv`、`PROPOSED_CANON_DIFFS.md`。

**为什么先做：** 如果 TRUTH/PROGRESS 的数字是错的，后面所有“已完成”的页面与测试都会被误导。

### Phase 2 — 日志/异常/推送（exit：5 条链 + 3 条推送通道 + 异常入口矩阵完成）

- 建 `issue-universe.csv`；
- 建 `log-event-matrix.csv`；
- 建 `exception-entry-matrix.csv`；
- 建 `push-state-machine.md`；
- 做 §2.5 的 10 个场景，保留证据。

### Phase 3 — 页面（exit：14 路由全覆盖，页面卡完成，最危险一屏点名）

- 先跑 4 个一级页，再跑 10 个子页；
- 每页跑场景矩阵；
- 亮/暗成对截图；
- 输出 `page-audit.csv`、`top-page-defects.md`。

### Phase 4 — 控件（exit：新壳 100% 控件入账，价值结论完成）

- 从代码/资源穷举控件；
- 逐控件七问；
- 做“三控件测试”；
- 输出 `control-ledger.csv`、`control-value-summary.md`。

### Phase 5 — 综合（exit：五个问题都有答案，报告可交付）

- 写 `AUDIT_REPORT.md`；
- 写 `NEXT_ACTION.md`；
- 自检 §8；
- 不做代码/canon 修改。

### 停止条件（遇到就停，不要绕）

- 工作区未提交改动会与审计操作冲突；
- 需要删除/重置来源不明的文件；
- 需要改代码才能继续验证；
- 需要真实资金、真实账户、真实密钥；
- 构建/测试基线失败且无法区分“环境问题”与“代码问题”；
- 设备被 `com.ln28.*` 测试台抢占，无法稳定取证；
- 任务验收无法用命令或截图证明。

---

## 7. 交付物与目录

统一放在：

```text
docs/archive/2026-11-fullchain-audit/
  AUDIT_REPORT.md
  NEXT_ACTION.md
  PROPOSED_CANON_DIFFS.md
  issue-universe.csv
  log-event-matrix.csv
  exception-entry-matrix.csv
  push-state-machine.md
  canon-conflict-table.csv
  hygiene-findings.csv
  debt-revalidation.csv
  page-audit.csv
  top-page-defects.md
  control-ledger.csv
  control-value-summary.md
  EVIDENCE/
    gates/                 # 四道门禁原始输出
    logs/                  # logcat / dumpsys / uiautomator dump
    pages/light/           # 亮色截图
    pages/dark/            # 暗色截图
    pages/states/          # 空/错/加载/权限/边界
    controls/              # 控件截图/录屏帧
    canon/                 # 文档对照截图/行号摘录
```

### 7.1 报告结构

```text
# AutoTask 全链路审计报告（<日期>）

## 0. 一页结论
- 5 个数字：P0 / P1 / P2 / 过期或虚假主张 / 建议删除或合并的控件
- 3 句话：最可能炸的链、最不可信的文档、最该先做的一件事
- 审计覆盖率：14/14 页面、X/Y 控件、26/26 债务、N 条主张

## 1. 基线与方法
## 2. 日志 / 异常 / 推送
## 3. 文档 / 真值 / 台账 / 蓝图 / 卫生 / 债务
## 4. 页面审计（14 路由）
## 5. 控件价值审计
## 6. 最危险的一屏与上线判断
## 7. 下一步唯一动作
## 8. 未覆盖与无法判断
```

### 7.2 命名与证据纪律

- 截图：`<phase>-<page>-<state>-<light|dark>-<yyyyMMdd-HHmmss>.png`；
- 日志：`logcat-<scene>-<yyyyMMdd-HHmmss>.txt`；
- 每条证据必须写：设备、时间、命令、场景、预期、实际；
- 报告里**只写仓库相对路径**，不写本机绝对路径（`check_repo.js` 会扫 `docs/`）；
- 一张截图只能支持一个结论；同一截图被多处引用视为无效证据；
- `SIMULATED` / fixture 截图必须标注，不能当真实数据证据；
- 如果设备不可用，写 `E4` + 缺什么证据，不要伪造。

---

## 8. 审计自身的验收标准

交付前逐条打勾：

- [ ] 五个问题都有明确答案，且每个答案带证据。
- [ ] 14 个路由全部覆盖；4 个一级页 + 10 个子页；旧壳 5 tab 至少 smoke。
- [ ] 5 条高风险链路（S1–S5）都画了状态机 + 日志点。
- [ ] 3 条推送通道（通知 / HTTP 信号 / 崩溃上报）都有状态机与失败分支。
- [ ] 8 个异常入口（EntryRouter、MainActivity、PlatformMainActivity、Subpage、Standby、A11y、HTTP 线程、协程）都检查了全局 handler。
- [ ] 26 条债务全部复核；新增债务都有 `file:line` 或命令输出。
- [ ] claim ledger ≥40 条；至少找出 10 条“过期/冲突/无证据”的主张，或明确写“按此方法未发现”。
- [ ] 所有 `done` 任务都检查了证据；没有证据的已降级。
- [ ] 新壳 100% 可点控件入账；旧壳 top 20；通知 action 100%。
- [ ] 每个一级页有“三控件测试”答案。
- [ ] 至少 10 个控件给出删除/合并/降级建议；至少 5 个缺失控件。
- [ ] 每个 P0/P1 有 E1 或 E2 证据；E0 只能出现在“已实现未验证”。
- [ ] 点名“最危险的一屏”，写清触发链与后果。
- [ ] 报告没有本机绝对路径、没有密钥、没有真实 token。
- [ ] 没有修改代码、canon、workflow、测试；没有 `git reset/checkout`；没有卸载测试台；没有发真实订单。

---

## 9. 禁止事项与反作弊

### 禁止操作

- 修改任何源码、资源、canon、workflow、测试；
- `git reset --hard`、`git checkout .`、`git clean -fd`；
- 删除/重命名来源不明的文件；
- `pm clear`、卸载 `com.ln28.*` 测试台、清空用户任务文件；
- 发真实下单信号、接真实资金、使用真实 token 截图；
- 把 token、金额、账户、包名原文贴进报告；
- 在 `docs/` 里写本机绝对路径。

### 反作弊

- 不把注释当行为证据；
- 不把“页面能打开”当 PASS；
- 不把“控件存在”当有价值；
- 不把 debug/release 重复执行当成两个用例；
- 不把历史评分当当前结论；
- 不把 `SIMULATED` 截图当真实数据；
- 不把“计划/预计/应该”写进事实；
- 不用“整体不错/建议优化/持续改进”收尾；
- 没有证据的结论放“待确认”，不要放主表。

---

## 附录 A：本轮已看到的可疑线索（**未验证，逐条给结论，不要直接抄进报告**）

> 这些是开工前从代码/文档里看到的“线索”，不是结论。每条都要用 E0–E2 证据复核；复核结果为“不存在/已修复”也要写。

### 日志 / 异常 / 推送

1. `AppLogger` 是 logcat 薄封装：没有级别开关、没有持久化、没有结构化字段、没有脱敏；`scoped()` 只带 `traceId`，不带 `taskId/runId/signalId`。
2. `GlobalCrashHandler.init()` 只在旧 `MainActivity` 调用；`EntryRouterActivity → PlatformMainActivity` 路径是否安装全局 handler？崩溃文件写在 `cacheDir/crash`，系统清缓存是否丢失？
3. `LogsPage` 展示的是 `PlatformUiState.runs`（运行记录），不是日志；页面却写“日志保留 7 天 / 最多 2,000 条”。`AppConfig.LOG_MAX_ENTRIES` / `LOG_RETENTION_DAYS` 是否真的有消费者？`Preferences.logRetentionDays` 是否只写不读？
4. 通知身份：`task/risk/SignalHub.kt` 用 `nm.notify(group.hashCode(), ...)`，同一分组是否共用一个 id / 一个 `PendingIntent`？后到通知是否覆盖先到？确认是否一次放行整组？
5. `task/signal/SignalHub.kt` 的 `NOTIFICATION_ID` 与 `task/risk/SignalHub.kt` 的 group id 是否冲突？完成/取消/超时后是否撤销？
6. `DebugStateOverride` 在 `src/main`，通过反射加载 debug fixture，开关文件是 `files/ui_fixture.mode`；release 是否真的解析为 null？这个 seam 是否会被误用为“生产 mock”？

### 文档 / 真值 / 债务

7. `TRUTH.md` 内部是否自相矛盾：§3 写“51 个唯一用例（app 37 + engine 14）”，§6 又写“65（app 37 + engine 28）”；`LEDGER D08` 也写 65。哪个是本轮真实口径？必须从 XML 重算。
8. `TRUTH §6` 是否过期：是否还写“007 设备保存往返未验”“005 的 220 条只有 fixture、截图无效”“006 修复后截图未取到”，而 `PROGRESS` 已写 005/006/007 done？逐条对照。
9. `PROGRESS` 写“UI 12/30 done、G3 READY 008/009/013”，但 `INDEX` 的 Wave 写“UI-G3 9 个任务（008–016）”；任务图里 008–016 的依赖是否真的只放行 3 个？还是状态落后？
10. `AGENTS.md §7`、`INDEX.md §6`、`PROGRESS.md` 三处当前阶段/计数是否一致？以哪个为准？
11. `LEDGER` 的“活跃 26 / 已关闭 12”与表体行数、状态列是否一致？有没有“已关闭但又出现”的条目？

### 页面 / 控件

12. `PlatformSubpageActivity.kt` 约 38.9KB、`PlatformTaskListSection.kt` 约 41.3KB：是否是“上帝类”？14 路由/10 子页/大量手写 View 是否让状态、返回栈、测试不可控？
13. `SettingsPage` 的“日志保留 / 快照保留”是否只写 `Preferences`，没有任何清理任务读取？如果是，这是“设置了但不起作用”的控件。
14. `LogsPage` 的“失败”筛选条件是 `!running && !successful`；“慢”是 `durationMs >= 5000`；`durationMs` 为 null（运行中/未知）时语义是否正确？`RunRepository` 对未注册任务返回空快照，日志页是否会静默丢行？
15. `MainActivity` 旧壳：TRUTH 自述 `getItemCount() = 5` 但 `bottomItemIds` 只有 4 个；第 5 个 tab 是否可达/是否空白？回滚路径是否真的完整？
16. `ToolsPage` 的“导出全部”导出的是全部任务还是当前筛选？“切换回旧版 UI”是否有确认/回滚说明？导入重复文件是否 0 新增且提示清楚？
17. `DETAIL / EDITOR`：保存失败是否还可能提示“已保存”？183 applet 流程是否只是只读展示？返回是否回详情而不是固定 tab？
18. `INBOX`：TTL 是否可见？逐条确认是否真的逐条？确认后是否只执行对应那条？空态是否区分“没有待确认”和“服务没开”？
19. 设计规范页：29 色 / 9 字号 / 11 间距 / 8 圆角 / 8 动效是否与 `design/final/tokens.json` 一一对应？有没有“页面写 28sp、token 写 30sp”的旧错误残留？
20. 旧壳 5 tab 与新壳 4 tab 的同一功能是否有两套文案/两套行为？回滚后用户是否会看到不同的“运行/删除/导入”语义？

---

## 附录 B：命令手册（非破坏性）

> 所有命令在仓库根执行。报告里写相对路径，不写本机绝对路径。

### B.1 Git 基线

```powershell
git branch --show-current
git log -1 --format='%h %ad %s' --date=short
git tag --points-at HEAD
git status --short
git diff --stat
git ls-files | Measure-Object -Line
```

### B.2 构建 / 测试 / 门禁

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
node tools/check_presets.js app/src/main/assets/presets.xtsks
node tools/check_repo.js
node tools/check_repo_hygiene.js
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-platform-v2-tasks.json
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\repo-hygiene-tasks.json
```

**用例计数规则：**

- 唯一用例 = 按 `classname + name` 去重；
- 执行次数 = XML 里 `testcase` 总数；
- `:tasker-engine:test` 会同时跑 debug/release，必须分开写“唯一”和“执行”；
- 不引用文档里的历史数字，全部本轮重算。

### B.3 设备

```powershell
adb devices
adb shell getprop ro.build.version.sdk
adb shell getprop ro.product.cpu.abi
adb shell dumpsys activity activities
adb logcat -d -v threadtime
adb shell uiautomator dump /sdcard/ui.xml
adb pull /sdcard/ui.xml
adb exec-out screencap -p > EVIDENCE/pages/light/xxx.png
adb shell cmd uimode night yes
adb shell cmd uimode night no
adb shell dumpsys notification --noredact
```

**注意：** `dumpsys notification --noredact` 可能包含敏感内容，只用于本地判断，不要把 token/金额贴进报告。

### B.4 不建议执行的命令

```text
git reset --hard
git checkout .
git clean -fd
adb shell pm clear <package>
adb shell pm uninstall com.ln28.*
```

---

## 附录 C：模板

### C.1 发现条目

```markdown
#### <ID> <标题>

- 维度：
- 严重度：P0/P1/P2/P3
- 证据等级：E0/E1/E2/E3/E4
- 证据：`file:line` / 命令 + 输出 / 截图路径
- 触发条件：
- 影响：
- 根因：
- 建议动作：
- 成本：S/M/L
- 置信度：高/中/低
```

### C.2 页面卡

见 §4.4。

### C.3 控件行

见 §5.7。

### C.4 canon 冲突行

```markdown
| DOC-xx | `TRUTH.md:145` | 原文主张 | 事实/计划/规则 | 对立证据 | 假/过期/冲突/无法判断 | 建议替换文本 | 影响 |
```

### C.5 债务复核行

```markdown
| DEBT-xx | D08 | 债务摘要 | 仍存在/已修复/回归/过期/拆分 | `file:line` 或命令 | 触发概率 | 影响面 | 检测难度 | 建议 | 状态 |
```

### C.6 下一步动作

```markdown
# NEXT_ACTION

- 动作：一句话，动词开头。
- 对象：哪个文件/页面/任务 ID。
- 验收命令：可直接复制执行。
- 通过标准：输出/截图/行为。
- 失败回滚：回到哪个状态。
- 不做的事：明确列出本次不碰的范围。
```

---

## 最后一句

**不要写“整体完成度较高”。** 写清楚：哪条链会炸、哪份文档不可信、哪一页最危险、哪个按钮该删、下一步做什么。
