# AutoTask 全量交付执行 Prompt（Claude Code 专用 · 2026-12-01 · V3）

> 本文件全文作为 Claude Code / 编码 Agent 的首条消息，或在仓库根目录要求它读取本文件并立即执行。
>
> 这是执行合同，不是建议清单。不要只回复计划，不要等用户逐项确认，不要做一半就交报告。
>
> 目标：把 AutoTask 从「UI 33/33 done、G0–G5 PASS、综合 3.99/5、P0/P1 未清零、E3 条件阻塞」推进到「P0/P1 收敛、全链路与交叉矩阵有证据、评分达标、可交付可回滚、提交与 bundle 完整」。

---

## 0. 一句话目标

**保住已完成的 UI 成果，集中关闭交付层债务，补齐真实证据，完成最终发布收口。**

当前 UI 任务图已经是 `33/33 done、G0–G5 6/6 PASS`，不要重做 G0–G5，不要为了“看起来忙”改已验收页面。剩余工作按以下优先级执行：

1. 关闭不依赖真机的 P0/P1：`D04`、`D05`、`D06`、`D07`、`D08`、`D10`、`D11`、`D12`、`D13`、`D14`、`D24`、`D25`、`D27`、`D28`。
2. 若 arm64 真机/云真机可用：关闭 `D01`、`D02`、`D03`；不可用则完成选择器 fixture、代码修复与 JVM 测试，并明确标 `ENV-BLOCKED`，不得伪造 E3、不得把 P0 写成已关闭。
3. 将交叉矩阵从 69 条扩到 **≥90 条**，消除 `NOT-RUN`；`ENV-BLOCKED` 必须有设备原因与复验条件。
4. 11 段全链路逐段补当前构建证据；至少 1 条 arm64 E3。
5. 跑 RSI 到综合评分 **≥4.0/5**、无 E0 模块；更新 scorecard、1:1 表与交付报告。
6. 重打并校验设计包；当前基线为 `v2.2.0 / 80 entries / SHA256 c3ee9447…`，若本轮改设计资产必须重打。
7. 构建、JVM、lint、四道门禁、workflow validator 全 PASS；工作区干净；最终 tag、APK 记录、push 或本地 bundle 完整。

最终结论只能是以下两种之一，且必须与证据一致：

- **可交付**：P0=0、P1=0、E3 完成、评分达标。
- **条件可交付**：仅 `D01`/`D02`/`D03` 因 arm64 设备不可用标 `ENV-BLOCKED`；其余 P0/P1 已清零，代码/JVM/静态证据齐全，明确列出复验设备与残余风险。

---

## 1. 权限、边界与红线

### 1.1 本轮授权

- 读写仓库内代码、资源、测试、文档、workflow、canon、design。
- 运行 Gradle、JVM、lint、connectedAndroidTest、adb、模拟器/真机、截图脚本。
- `git add` / `commit` / `tag` / `push origin main`；一个修复一个提交。
- 为关闭债务修改 `tasker-engine` 与风控代码；必须单独立项、单独提交、带测试，不得混入 UI 提交。
- 生成 `docs/audit/evidence/`、`docs/exports/`、设计包、APK、bundle。

### 1.2 绝对禁止

- 不接真实交易所、不使用真实资金/真实账户/真实 API Key、不发送真实订单。
- 不伪造命令输出、测试结果、截图、Trace ID、文件行号、设备状态。
- 不把 mock/fixture 写进 `src/main` 生产路径；fixture 只能在 `src/debug`、`src/test`、`src/androidTest` 或默认关闭的 flag 后面。
- 不删除旧 5 tab；`ui_platform_v2=false` 必须完整回滚。
- 不做 `push --force`、`reset --hard`、`clean -fd`、批量删除用户文件。
- 不提交 `build/`、`.gradle/`、`.idea/`、`.kotlin/`、`local.properties`、`*.keystore`、APK。
- 不新建第二份 `BLUEPRINT/TRUTH/LEDGER/PROGRESS`，不新建第二份 UI 任务图。
- 不写“预计/需要几天/本周下周/人力不足”；只写任务、Gate、证据、分数。
- 设备改动必须记录「改前值 / 改后值 / 恢复动作」；测试结束恢复真实任务文件、`ui_platform_v2`、`wm size/density`、被禁用包。

### 1.3 环境阻塞政策

- 任务图 `blocked` 必须为 0；环境问题不能直接变成任务 `blocked`，只能转成：
  1. 代码级修复 + JVM/Robolectric 测试；
  2. 隔离 fixture + `SIMULATED`；
  3. `ENV-BLOCKED` 证据 + 复验设备 + residual risk。
- **E3 不能伪造**：没有 arm64 真机或云真机时，`D01`/`D02`/`D03` 不得关闭；最终只能“条件可交付”，不能写 100% 可交付。
- 不允许因为设备不可用就跳过 G4/G5 之后的代码、测试、截图回归、文档与可复现证据。
- 一次只关闭一个债务；无法关闭的项保留在 LEDGER 并写明阻塞条件，不得静默删除。

---

## 2. 执行起点（先核对，不要重新调研）

生成本 prompt 时的基线：

| 项 | 值 |
|---|---|
| 仓库 | 当前仓库根目录（执行时用 `git rev-parse --show-toplevel` 确认） |
| 分支 | `main` |
| HEAD | `69831db`（设计二次审计提交；执行时以 `git log -1` 为准） |
| 相对基线 | `d7e5211..main` 领先 47 个提交 |
| 工作区 | clean |
| UI 任务图 | `workflow/ui-platform-v2-tasks.json`：33 done / 0 doing / 0 todo / 0 blocked |
| UI Gate | G0–G5 全 PASS；`workflow/delivery-state.json` 记录 33/33 done |
| 当前阶段 | 阶段 3 交付审计 / 安全与真机收口；不是重新做 UI |
| 上一轮 JVM | app 67 + engine 14（唯一 81，debug/release 计入执行次数），0 失败；执行时以 Gradle 输出重算，禁止沿用旧口径 |
| lint | 0 error |
| 四道门禁 | `check_presets` / `check_repo` / `check_repo_hygiene` / workflow validator PASS |
| 评分 | `docs/audit/scorecard.md` 综合 3.99/5；目标 ≥4.0，无 E0 模块 |
| 交叉矩阵 | 69 用例，0 NOT-RUN；48 PASS / 21 ENV-BLOCKED / 0 FAIL；目标 ≥90 条 |
| 全链路 | 11 段已有部分 E2/历史 E3；需补当前构建证据与至少 1 条 arm64 E3 |
| 设计包 | `design/final/autotask-ui-kit.zip`：80 entries，7,687,323 B，v2.2.0，SHA256 `c3ee94479c8aac8e1669fd69c332f8ba26a407e72126b4f7653342a73dcd1b19` |
| 原型 | `design/final/autotask-ui-final-v2.html`：最终 v2，14 路由 × 6 态 + 左侧评审导航 + 交互补全；不要回退到 v1 |
| 真机 | arm64 币安测试设备未稳定接入；模拟器 `emulator-5554` 有 `com.ln28.*` 看门狗、system_server ANR、冷启 ~30s |
| Push | `origin` SSH-over-443；当前凭据无写权限时保留本地 bundle，不强制推送 |

**重要：canon 中可能存在历史段落与顶部汇总不一致。** 执行时按以下顺序取事实：

1. 当前代码与命令输出；
2. `workflow/ui-platform-v2-tasks.json` 的实际 `status`；
3. `workflow/ui-platform-v2.yaml` 的 Gate `status`；
4. `docs/00-canon/TRUTH.md` / `PROGRESS.md` 的顶部当前结论；
5. 历史日志只作背景，不作当前事实。

不要因为旧段落写“21/33”就重做已 done 的 UI；也不要因为 JSON 写 done 就跳过验收。**任务 done 不等于交付可接受。**

开工前按 `AGENTS.md` §1 阅读：

1. `AGENTS.md`
2. `docs/00-canon/INDEX.md`
3. `docs/00-canon/BLUEPRINT.md`
4. `docs/00-canon/TRUTH.md`
5. `docs/00-canon/LEDGER.md`
6. `docs/00-canon/PROGRESS.md`
7. `workflow/ui-platform-v2.yaml`
8. `workflow/ui-platform-v2-tasks.json`
9. `workflow/delivery-state.json`
10. `docs/audit/REPORT.md`、`docs/audit/scorecard.md`、`docs/audit/cross-matrix.csv`
11. `design/final/autotask-ui-final-v2.html`、`UI_SPEC.md`、`tokens.json`、`UI_STATE_MATRIX.md`

然后写进执行记录：

- 这轮只改哪个层/哪个文件集？
- 每个债务的验收命令是什么？
- 失败时回滚点是什么？

---

## 3. 完成定义（DoD）

只有同时满足以下条件，才能宣布本轮完成：

| # | 条件 | 验证 |
|---|---|---|
| 1 | UI 任务仍为 33/33 done，G0–G5 仍 PASS | JSON + validator + 关键回归 |
| 2 | `D04` 关闭；`D05`–`D28` 中所有可关闭 P1 关闭 | LEDGER 关闭记录 + 测试/证据 |
| 3 | `D01`/`D02`/`D03` 有 arm64 E3，或明确 `ENV-BLOCKED` + 复验设备 | 设备证据或 residual risk |
| 4 | `D27` 证据迁移完成；`D28` 边界态/横屏/展开按 app 实测闭环 | `docs/audit/evidence/` |
| 5 | 交叉矩阵 ≥90 条，0 NOT-RUN；ENV-BLOCKED 均有原因 | `cross-matrix.csv` |
| 6 | 11 段全链路逐段有当前构建 E2/E3；至少 1 条 arm64 E3 | `docs/audit/evidence/chain/` |
| 7 | 评分 ≥4.0/5，无 E0 模块；1:1 ≥90%，可交付度 ≥85% | scorecard + 1:1 表 |
| 8 | build / JVM / lint / connected / 四道门禁 / validator PASS | 命令输出 |
| 9 | 设计包可解压、MANIFEST 校验通过、80 entries 或本轮重打后的实际数一致 | zip + manifest |
| 10 | APK 路径/bytes/SHA256、tag、push 或 bundle 完整 | release 文档 |
| 11 | 工作区干净，提交链完整，每债务一提交 | `git status` / `git log` |

**评分规则：没有证据的项记 0。** 不允许用“代码已写”“应该可以”替代命令输出、测试、截图或行号。

---

## 4. 执行原则

1. **一次只做一个债务**：读 LEDGER → 写失败测试/复现 → 改代码 → 复验 → 证据 → 更新 LEDGER/PROGRESS → 提交。
2. **一个债务一个提交**：消息格式 `<type>(<scope>): <摘要>`，正文写 `Debt:`、`Evidence:`、`Verify:`、`Residual:`。
3. **先证据后结论**：没有命令输出、测试报告、截图、文件行号，不得写 closed/done。
4. **先修 P0，再修 P1，最后 P2**：P0 未关闭前不得把时间花在 UI 重新设计。
5. **生产路径无 mock**：真实 Repository/PlatformUiState；fixture 只进 debug/test。
6. **证据不写 build**：统一写 `docs/audit/evidence/`；`gradlew clean` 不能删除交付证据。
7. **不做工时估算**：只写任务、Gate、证据、分数。
8. **Stop the line**：编译失败、测试失败、门禁失败时先修当前债务，不得带 broken build 进入下一项。
9. **不扩大范围**：发现新问题写 LEDGER；只有 P0/P1 才插入本轮，P2 记录后继续。
10. **上下文将尽**：先更新 `workflow/delivery-state.json` 并提交，再继续；不得靠记忆恢复状态。

---

## 5. Phase 0 — 基线、状态与证据目录

### 5.1 先跑基线，不改代码

```powershell
git status --porcelain
git log -1 --format='%H %s'
git tag --points-at HEAD
git rev-list --count d7e5211..HEAD
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :tasker-engine:test
.\gradlew.bat :app:lintDebug
node tools/check_presets.js app/src/main/assets/presets.xtsks
node tools/check_repo.js
node tools/check_repo_hygiene.js
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-platform-v2-tasks.json
```

把实际结果写入 `docs/audit/REPORT.md` 的 `ROUND 0`，并写 `workflow/delivery-state.json`：

```json
{
  "wave": "DELIVERY-CLOSURE",
  "startedAt": "<ISO8601>",
  "head": "<sha>",
  "tasks": { "done": [], "doing": [], "todo": [], "blocked": [] },
  "gates": { "G0": "PASS", "G1": "PASS", "G2": "PASS", "G3": "PASS", "G4": "PASS", "G5": "PASS" },
  "debts": { "p0": [], "p1": [], "p2": [] },
  "blockers": []
}
```

### 5.2 证据目录

确认以下目录存在；空目录用 `.gitkeep`：

```text
docs/audit/evidence/
  baseline/
  theme/
  states/
  layout/
  motion/
  perf/
  reliability/
  a11y/
  chain/
  cross/
  security/
  release/
  design/
```

### 5.3 设备与回滚点

```powershell
adb devices -l
adb -s <serial> shell getprop ro.product.cpu.abi
adb -s <serial> shell run-as top.xjunz.tasker ls files/xtsk
```

- 备份 9 个 `.xtsk` 到 `build/device-backup/<timestamp>/`；不提交。
- 记录当前 `wm size` / `wm density` / `ui_platform_v2` / 被禁用包。
- 记录 git 回滚点；本轮不得改写历史。

---

## 6. Phase 1 — P0/P1/P2 债务收口

> 顺序：P0 `D04` → P1 `D05/D06/D07` → `D10/D11` → `D12/D13/D14` → `D24/D25/D08` → `D27/D28` → 设备相关 `D01/D02/D03`。
> `D01`/`D02`/`D03` 需要 arm64 设备；设备未到位时先做 fixture/测试，不要让其他债务停摆。

### 6.1 P0（必须清零；设备项除外）

| ID | 必须实现 | 验收/证据 |
|---|---|---|
| `D01` | arm64 真机运行 `BN-导出控件树`，取回 `ui-tree.txt`；按真实节点重写 4 个选择器，resource-id/text/content-desc 多级 fallback；未命中明确报错，不静默点错 | `check_presets` PASS；真机 E3 截图 + 选择器单测/fixture；无设备则 `ENV-BLOCKED` |
| `D02` | 金额输入改为点击数字键序列，或 setText 后回读校验一致再提交；金额为空/旧值/不一致必须中止 | 真机 E3 金额回读一致；失败路径测试；无设备则 `ENV-BLOCKED` |
| `D04` | 每条信号独立 notification id / PendingIntent；确认只放行对应一条；同组不覆盖；5 秒撤销；TTL 仍有效 | JVM：2 条排队确认 1 条只执行 1 条；通知 id 唯一；撤销/TTL 测试；`SignalHub` 相关测试全过 |

### 6.2 P1（必须关闭或明确残余风险）

| ID | 必须实现 | 验收/证据 |
|---|---|---|
| `D05` | 同组同信号聚合/幂等键；先同步记账再 launch；重复导入不双执行 | 并发测试：一次信号只执行一次 |
| `D06` | 请求体 ≤64KB，超限 413；非法 Content-Length 拒绝 | 本地 socket 测试：64KB / 64KB+1 / 非法长度 |
| `D07` | token 改 EncryptedSharedPreferences；TLS 或只绑 127.0.0.1 + adb 反代；不再明文存 | 单测/仪器测试；grep 无明文 token；README 更新 |
| `D08` | 补 risk admit 三态、HTTP 解析/大小限制、SafetyPolicy 包名/关键词测试 | 新增 JVM ≥10 条，0 失败 |
| `D10` | 敏感界面从包名白名单改为金融类正则 + 金额/订单关键词 + 默认拒绝，或用户显式授权范围 | SafetyPolicy 单测：OKX/Bybit/IBKR/银行样例 |
| `D11` | 控件树文本包进“仅数据”块；动作白名单 + 目标包校验；高风险动作逐步确认 | 注入样例测试：页面文本不能改变动作 |
| `D12` | received/hit/denied/dropped/confirmed 计数器；JSONL 按 signal_id 查询；面板展示 | 单测 + SignalHub 页面截图 |
| `D13` | `/poll` 溢出返回 429 或持久化；`/healthz` 暴露 dropped 计数 | 本地 socket 测试 + 页面/日志证据 |
| `D14` | dispatch 前检查 A11y 连接；断连返回 503 executor_down；保活监听重建 | 断 A11y 测试：503 而不是 no_task |
| `D24` | `lastSignalByGroup` 持久化（带时间戳），启动恢复；stop 清理策略明确 | 重启后“最新信号参数”测试 |
| `D25` | 待机恢复队列持久化；进程被杀后待确认/待执行任务可恢复；至少写审计 | 杀进程恢复测试 |
| `D27` | 证据统一存 `docs/audit/evidence/`；保留 ≥30 天；报告引用相对路径 | `build/ui-evidence` 不再作为唯一来源；证据索引 |
| `D28` | 复核 14 页边界态、横屏、展开/收起是否与 33/33 任务声明一致；不一致的 app 实现补齐 | 逐页代码行号 + 截图/测试；关闭或重新打开任务 |

### 6.3 P2 收口规则

`D15`–`D26`、`D28` 之外的 P2 必须逐条处理，不允许“未分类”：

- 能低成本修复的：`D15` 日志 TAG 区分、`D16` 抽 `LlmConfigStore`、`D17` 复用风险判定、`D19` 修 `TODO()`、`D21` 文档同步；
- 需要工程投入的：`D20` Hub 导航、`D22` CI、`D23` Gradle 9 兼容、`D26` engine 纯 JVM 拆分；
- 每条只能落到两种状态：
  1. `closed`：有代码/文档改动 + 验证；
  2. `accepted-residual`：写清影响、触发条件、为什么本轮不做、谁接受（用户/owner），不得只写“以后再说”。

### 6.4 安全 Gate

```powershell
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
.\gradlew.bat :app:lintDebug
node tools/check_repo.js
node tools/check_repo_hygiene.js
```

PASS 条件：P0=0（设备项按 §1.3），P1=0 或仅有明确 accepted residual；新增测试全过；`LEDGER.md` 每条关闭有证据路径。

---

## 7. Phase 2 — arm64 真机与 E3

### 7.1 设备准入

1. 优先 arm64 真机或云真机；x86_64 模拟器不能作为 `D01/D02/D03` 的 E3。
2. 用测试账户/模拟环境；没有测试账户就只做控件树与 dry-run，不接真实资金。
3. 每次设备测试记录改前/改后/恢复值；结束恢复 9 个 `.xtsk`、`ui_platform_v2`、`wm size/density`、被禁用包。

### 7.2 E3 路径

按顺序取证：

```text
打开事件合约 → 导出控件树 → 校准选择器 → 输入 5U 模拟金额
→ 回读金额 → dry-run/模拟单 → 记录前后余额与订单号
→ 截图/录屏 → 失败路径（选择器未命中/金额不一致）
```

- 至少 1 条完整 E3；每个关键步骤有 `command.txt` / `result.txt` / 截图或录屏 / 文件行号。
- 设备不可用：把 `D01`/`D02`/`D03` 标 `ENV-BLOCKED`，写“需要哪台设备、哪个账户类型、复验命令”，不得关闭。
- 模拟器 `com.ln28.*` 抢前台时允许短窗口 `pm disable-user`，必须恢复并记录；不得把环境问题写成 PASS。

---

## 8. Phase 3 — 交叉矩阵与 11 段全链路

### 8.1 交叉矩阵

1. 读 `docs/audit/cross-matrix-cases.json` 与 `docs/audit/cross-matrix.csv`。
2. 在现有 69 条基础上新增至少 21 条，覆盖：
   - 骨架/权限失败/横屏/360/420/展开收起/长标题；
   - 详情/编辑器解析失败、模板加载失败、tools 空态、signal/llm 未配置；
   - 进程 kill、旋转、主题切换、返回栈。
3. 运行：

```powershell
.\workflow\cross-test.ps1 -Serial <serial>
```

4. `cross-matrix.csv` 不允许 `NOT-RUN`；`ENV-BLOCKED` 必须有原因、设备、复验条件；自动用例必须 PASS；人工用例 PASS 或 `ENV-BLOCKED`。
5. 失败项修复后重跑同一用例，保留修复前/修复后两次证据。

### 8.2 11 段全链路最低证据

| 段 | 本轮必须补到 |
|---|---|
| 定义/编辑 | 真机保存→重开→字段一致（E3） |
| 导入/导出 | 当前构建重新导入/导出，任务数 9→13→恢复 |
| 触发（定时/信号/界面） | 真机触发一次，记录 signal_id/任务/时间 |
| 调度/风控 | D04/D05 修复后，逐条确认 + 幂等测试 |
| 执行（A11y） | 当前构建真实执行一条非交易任务；币安 dry-run/测试账户 |
| 人工确认 | 2 条信号只执行 2 条；5s 撤销；TTL 过期 |
| 日志/快照 | 真实运行 → 日志 → 详情 → 失败步重试 |
| 信号服务 | 本地 HTTP：鉴权/大小限制/幂等/429/healthz |
| LLM | 本地 mock server + 注入样例 + 敏感界面拒绝 |
| 发布/回滚 | `ui_platform_v2` 开/关各 5 次；旧 5 tab 原样 |
| 证据链 | 上述全部证据入 `docs/audit/evidence/chain/`，不存 build |

每段证据目录含：`command.txt`、`result.txt`、截图/录屏、关键文件行号。缺一不可。

---

## 9. Phase 4 — 设计原型与资源包收口

> 原型已经过二次全量审计并补全交互；本轮不要重做视觉，只做回归、打包、校正文档。

### 9.1 必须验证

- `design/final/autotask-ui-final-v2.html`：14 路由、6 状态、左侧评审导航、弹层/侧栏/键盘/A11y、360/390/420/横屏。
- 关键交互回归（已有证据逻辑）：
  - 模板筛选 `daily=1 / trade=1 / all=3`；
  - 日志筛选 `fail=2 / slow=3 / oneshot=2 / all=10`；
  - 任务筛选动态计数；搜索“微信”8 条、清空恢复；
  - 首页暂停/继续 `PAUSED`/`RUNNING`；
  - 保留策略 3/7/14/30 天；
  - 失败运行 `FAILED` + 失败步 + 失败快照；成功运行恢复 `SUCCESS`；
  - 弹层焦点陷阱/恢复、Escape、Ctrl/⌘K、密度/动效持久化；
  - 360 宽无横向溢出、移动侧栏 inert/焦点恢复。
- 如果只改 app 代码，不要改 v2 原型；如果确实修了设计资产，必须同步 README/UI_STATE_MATRIX/PROTOTYPE_INDEX。

### 9.2 设计包

```powershell
.\tools\design\package-ui-kit.ps1
```

校验：

```powershell
$m = Get-Content -Raw design/final/MANIFEST.json | ConvertFrom-Json
$m.entryCount
$m.zipSha256
Expand-Archive design/final/autotask-ui-kit.zip build/ui-kit-check -Force
(Get-ChildItem build/ui-kit-check -Recurse -File).Count
```

要求：entryCount 与实际文件数一致；zip 可解压；无绝对路径、无 `.DS_Store`、无 `build/`；HTML 可被 Chrome headless 打开。

当前基线包为 v2.2.0 / 80 entries / SHA256 `c3ee94479c8aac8e1669fd69c332f8ba26a407e72126b4f7653342a73dcd1b19`；若本轮未改设计资产，不要为了“重打”改 hash；若改了，重新记录实际值。

### 9.3 Android 资源

- 对照 `design/final/android/res/` 与 `app/src/main/res/`，列 `source → destination → status`。
- 缺的 token/style/drawable/layout/menu/icon 必须复制并编译；不得覆盖已有定制而不记录。
- `res/layout-land/` 保留旧悬浮窗，平台 14 页横屏资源必须存在。
- `design/final/android/` 仍是设计源，不直接作为 app 源；差异写进 `design/final/android/README.md`。

---

## 10. Phase 5 — 评分、审计与 1:1 收口

### 10.1 RSI

```powershell
.\workflow\rsi.ps1 -Round 3
.\workflow\rsi.ps1 -Round 4
.\workflow\rsi.ps1 -Round 5
```

每轮：MEASURE → DIFF → FIX → VERIFY → COMMIT → SCORE。

- 当前基线 3.99/5；目标 ≥4.0，且无 E0 模块。
- 连续 2 轮无新增 P0/P1 才可收口；不得只跑一轮。
- 若 `tools/audit/run-audit.ps1` 不存在，创建它：build + test + lint + 四道门禁 + cross-test + screenshot + scorecard，输出 `docs/audit/evidence/audit-<timestamp>/summary.json`。

### 10.2 评分与差距表

更新 `docs/audit/scorecard.md/.csv`、`docs/audit/REPORT.md`、`docs/audit/tech-debt.md`。

更新或生成 `docs/exports/AutoTask_1to1_Closeout_<date>.xlsx`：

- Sheet 1 总览：六维权重、得分、差距、结论。
- Sheet 2 14 页对照：每页 9 状态 ✅/◐/✗ + 1:1 百分比。
- Sheet 3 全链路：11 段 + 证据等级。
- Sheet 4 任务进度：33 任务 + Gate。
- Sheet 5 债务与证据：P0/P1/P2 + 证据路径。

每个分数必须能追到证据；无证据记 0。

### 10.3 最终报告

生成 `docs/exports/AUTOTASK_FULL_DELIVERY_<date>.md`，必须包含：

- 结论：可交付 / 条件可交付 / 不可交付；
- 任务 33/33 与 Gate 6/6；
- P0/P1 关闭表与残余风险；
- 交叉矩阵 PASS/ENV-BLOCKED 数量；
- 11 段全链路证据；
- 评分与 1:1；
- 设计包、APK、tag、push/bundle；
- 环境限制与复验设备。

---

## 11. Phase 6 — 发布、提交与交付

### 11.1 提交纪律

- 一个债务一个提交；禁止把多个债务混成大提交。
- 每个提交正文：

```text
Debt: D0x
Evidence: docs/audit/evidence/...
Verify: .\gradlew.bat ... (PASS)
Residual: none / <risk>
```

- Gate/里程碑打 tag：`g4-pass-2026-11-30`、`g5-pass-2026-11-30` 已存在；最终交付 tag 用 `v2.2.2-delivery`（若版本变更按实际版本）。
- 不提交 APK；把 APK 路径、bytes、SHA256 写入 `docs/exports/release/`。

### 11.2 构建与发布

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
.\gradlew.bat :app:lintDebug
```

- 生成 `app/build/outputs/apk/debug/app-debug.apk`，记录 bytes/SHA256。
- 更新 `docs/RELEASE.md`：版本、IA 变更、权限变化、数据不变声明、回滚步骤、已知限制。
- 更新 `docs/DEMO.md`：10 分钟演示路径，按 14 路由走真实数据，不临场改代码。
- 正式签名缺失时明确写“debug 签名，不可上架”，不得伪造 release。

### 11.3 Push

```powershell
git push origin main
```

- 若 `403 / Permission denied`：不要停止交付；确认写权限，尝试自己的 fork/有写权限远端；都不行则生成 `docs/exports/AutoTask-main-<date>.bundle`，写清“本地领先 N 个提交、push 403、需写权限”。
- 禁止强推、改写历史。

### 11.4 最终工作区

```powershell
git status --porcelain
git log --oneline d7e5211..HEAD
git tag --points-at HEAD
```

要求：工作区干净；提交链完整；最终 tag 指向最终提交。

---

## 12. 最终交付物（必须存在）

1. `docs/exports/AUTOTASK_FULL_DELIVERY_<date>.md`
2. `docs/exports/AUTOTASK_FULL_DELIVERY_MATRIX_<date>.csv`
3. `docs/exports/AutoTask_1to1_Closeout_<date>.xlsx`
4. `docs/audit/REPORT.md`、`scorecard.md/.csv`、`cross-matrix.csv`、`inventory.csv`、`tech-debt.md`、`five-perspective.md`
5. `docs/audit/evidence/**`（主题/状态/横屏/动效/性能/可靠性/A11y/全链路/安全/发布）
6. `design/final/autotask-ui-kit.zip` + `MANIFEST.json` + `PROTOTYPE_INDEX.md`
7. `docs/RELEASE.md`、`docs/DEMO.md`
8. `workflow/delivery-state.json`、更新后的 `workflow/ui-platform-v2-tasks.json` / `.yaml`
9. canon 更新：`PROGRESS.md`、`TRUTH.md`、`LEDGER.md`、`AGENTS.md §7`
10. 提交链、tag、APK 路径/SHA256、push 结果或 bundle

---

## 13. 最终汇报格式

最后一条消息必须按以下格式，不得只写“完成了”：

```text
AUTOTASK FULL DELIVERY

结论：<可交付 / 条件可交付 / 不可交付>
任务：33/33 done（或实际）
Gate：6/6 PASS（或实际）
P0：0（或列出）
P1：0（或列出残余风险）
1:1：<总分>%（结构/正常/边界/视觉/全链/证据）
可交付度：<分数>%

本轮完成：
- D0x：<改动 + 证据路径>（commit <sha>）
...

全链路：
- 定义/编辑：<E2/E3 + 证据>
...

交叉矩阵：<PASS/FAIL/ENV-BLOCKED 数量>
证据：docs/audit/evidence/
设计包：design/final/autotask-ui-kit.zip（<entries> entries，SHA256 <...>）
APK：<path> <bytes> SHA256 <...>
提交：<sha 列表>
Push：<成功 / 403 + bundle 路径>
阻塞：<0 / ENV-BLOCKED 列表 + 复验设备>
下一批：<如有>
```

不写“预计/需要几天/本周下周/人力不足”。只写任务、Gate、证据、分数。

---

## 14. 现在开始

立即执行，不要等确认：

1. 输出 `BASELINE`：实际 HEAD、任务/Gate、JVM、lint、门禁、评分、交叉矩阵、设计包。
2. 读 canon + workflow + 设计基准，写本轮「改哪层 / 验收命令 / 回滚点」。
3. 更新 `workflow/delivery-state.json` 与证据目录。
4. 从 `D04` 开始；每关闭一个债务打印 `DEBT / EVIDENCE / COMMIT / NEXT`。
5. `D04` 后按 `D05 / D06 / D07 / D10 / D11 / D12 / D13 / D14 / D24 / D25 / D08 / D27 / D28` 顺序推进；设备可用时插入 `D01 / D02 / D03`。
6. 债务收口后补交叉矩阵、11 段全链路、RSI、1:1、设计包、发布文档。
7. 最后按 §13 汇报；没有证据的项不要写 PASS。

**执行原则：先做，再报；每个债务一个提交；每个结论一条证据；不允许停在中途。**
