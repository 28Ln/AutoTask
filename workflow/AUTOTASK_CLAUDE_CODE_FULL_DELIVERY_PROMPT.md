# AutoTask 全量交付执行 Prompt（Claude Code 专用 · 2026-11-30）

> 把本文件**全文**作为 Claude Code 的首条消息，或在仓库根目录发送本文件路径并要求它立即读取执行。
>
> 这不是建议清单，是执行合同。不要只回复计划、不要等用户逐项确认、不要做一半就交报告。
> 目标只有一个：把 AutoTask 从当前基线推进到**任务全 done、Gate 全 PASS、P0/P1 清零、证据可复核、资源已打包、可交付可回滚**，并把所有改动提交。

---

## 0. 一句话目标

在现有仓库内完成 **33/33 个 UI 任务、6/6 个 Gate**，同时关闭全部 P0 与 P1 债务，补齐 14 页边界态/横竖屏/展开，跑完交叉矩阵与全链路 E2/E3，重新审计打分，打包原型与设计资源，产出可回滚的交付版本。

最终必须同时满足：

1. `workflow/ui-platform-v2-tasks.json`：**33/33 done，0 doing，0 blocked**。
2. `workflow/ui-platform-v2.yaml`：**G0–G5 全 PASS**。
3. 14 路由 × 9 状态矩阵：所有适用格有实现与证据；骨架、权限、展开、横屏不再有“0 页”。
4. `docs/audit/cross-matrix.csv`：**没有 NOT-RUN**；自动用例 PASS，人工用例 PASS 或有明确 `ENV-BLOCKED` 证据。
5. 11 段全链路：每段有当前构建的 E2 或 E3 证据；至少 1 条真实设备端到端（E3）。
6. **P0 = 0，P1 = 0**；P2 剩余项写入 LEDGER 并有明确影响说明。
7. 构建、JVM、lint、四道门禁、workflow validator 全 PASS。
8. 1:1 实现度 ≥ 90%，可交付度 ≥ 85%；没有证据的分数记 0。
9. 设计原型、tokens、规范、矩阵、Android starter、状态截图已打包进项目并可校验。
10. 工作区干净，提交链完整；push 成功，或明确记录 403 + 本地 bundle。

---

## 1. 权限与红线

### 1.1 本轮授予的权限

- 读写仓库内代码、资源、测试、文档、workflow、canon。
- 运行 Gradle、JVM 测试、lint、androidTest、截图脚本、adb、模拟器/真机操作。
- `git add` / `commit` / `tag` / `push origin main`；一个任务一个提交。
- 修改 `tasker-engine` 与风控代码：**仅限关闭 D01/D02/D04/D05/D06/D07/D10/D11/D12/D13/D14/D24/D25**，且必须单独立项、单独提交、带测试。
  - 这是“交付收敛”任务，不是 `AT-UI-*` 单任务；引擎/风控改动以 LEDGER 的 D0x 为独立任务，不混入 UI 提交，符合 `AGENTS.md` 的 UI/引擎解耦原则。
- 修改 / 新增 `workflow/*.json`、`workflow/*.yaml`、`tools/**`、`docs/audit/**`、`design/final/**`。
- 重打设计资源包、生成 manifest、生成交付 bundle。

### 1.2 绝对禁止

- 不接真实交易所、不使用真实资金/真实账户/真实 API Key、不发送真实订单。
- 不伪造命令输出、测试结果、截图、Trace ID、文件行号、设备状态。
- 不把 mock/fixture 数据写进 `src/main` 生产路径；模拟只允许在 `src/debug`、`src/test`、`src/androidTest` 或默认关闭的 debug flag 后面。
- 不删除旧 5 tab；`ui_platform_v2=false` 必须完整回滚。
- 不做 `push --force`、`reset --hard`、`clean -fd`、批量删除用户文件。
- 不提交 `build/`、`.gradle/`、`.idea/`、`.kotlin/`、`local.properties`、`*.keystore`、APK。
- 不新建第二份 `BLUEPRINT/TRUTH/LEDGER/PROGRESS`，不新建第二份 UI 任务图。
- 设备改动必须记录「改前值 / 改后值 / 恢复动作」；测试结束恢复 9 个真实任务文件。

### 1.3 环境阻塞政策

- 任务图 `blocked` 必须为 0；环境问题不能变成 `blocked`，只能转成：
  1. 代码级修复 + JVM/Robolectric 测试；
  2. 隔离 fixture + 明确 `SIMULATED`；
  3. `ENV-BLOCKED` 证据 + residual risk。
- **但 E3 不能伪造**：没有 arm64 真机/可用云真机时，D01/D02/D03 不得关闭，最终结论只能写「条件可交付」，不能写 100% 可交付。
- 不允许因为设备不可用就跳过 G4/G5 的代码、测试、截图回归与文档；能做的必须做完。

---

## 2. 执行起点（先核对，不要重新调研）

生成本 prompt 时的基线：

| 项 | 值 |
|---|---|
| 仓库 | `C:\Users\Administrator\Desktop\automation\repos\autotask` |
| 分支 | `main` |
| HEAD | `09e99a8`（执行时以 `git log -1` 为准） |
| 相对基线 | `d7e5211..main` 领先 19 个提交 |
| 工作区 | clean |
| 任务图 | 33 任务：21 done / 0 doing / 12 todo；G4 9 条、G5 3 条 |
| Gate | H4 PASS；G0/G1/G2/G3 PASS；G4 READY；G5 未开始 |
| JVM | 64 唯一（app 50 + engine 14），78 次执行，0 失败 |
| lint | 0 error |
| 门禁 | `check_presets` / `check_repo` / `check_repo_hygiene`（TRACKED 1050）/ workflow validator 全 PASS |
| 证据 | `docs/audit/evidence` 55 文件；`build/ui-evidence` **0**；248 张历史 E3 截图已丢 |
| 交叉矩阵 | 69 用例（auto 44 / manual 25），**全部 NOT-RUN** |
| 1:1 | 综合 59%；可交付度约 20%；P0×3、P1×12、P2×12 |
| 设计包 | `design/final/autotask-ui-final-v2.html` 191,868 B；`autotask-ui-kit.zip` 7,687,323 B，80 entries，v2.2.0，SHA256 `c3ee94479c8aac8e1669fd69c332f8ba26a407e72126b4f7653342a73dcd1b19` |
| 远端 | `origin` = SSH-over-443；`28Ln` 无写权限，push 403 |

本 prompt 已把 **AT-UI-030 / 031 / 032** 写入任务图并更新到 33 条；不要重复添加，不要改回 30 条。

开工前按 `AGENTS.md` §1 读：

1. `AGENTS.md`
2. `docs/00-canon/INDEX.md`
3. `docs/00-canon/BLUEPRINT.md`
4. `docs/00-canon/TRUTH.md`
5. `docs/00-canon/LEDGER.md`
6. `docs/00-canon/PROGRESS.md`
7. `workflow/ui-platform-v2.yaml`
8. `workflow/ui-platform-v2-tasks.json`
9. `design/final/autotask-ui-final-v2.html`
10. `design/final/UI_SPEC.md`、`tokens.json`、`UI_STATE_MATRIX.md`

然后写进执行记录：

- 这轮只改哪个层/哪个文件集？
- 每个任务的验收命令是什么？
- 失败时回滚点是什么？

---

## 3. 完成定义（DoD）

只有同时满足以下 12 条，才能宣布完成：

| # | 条件 | 验证方式 |
|---|---|---|
| 1 | 33/33 任务 done，0 doing，0 blocked | JSON + validator |
| 2 | G0–G5 全 PASS | Gate 命令 + PROGRESS |
| 3 | 14 路由 × 空/加载/骨架/错误/权限/展开/横屏/长内容 矩阵适用格全 ✅ | `UI_STATE_MATRIX.md` + 截图/测试 |
| 4 | 28 张亮暗截图（14×2）为当前构建，不是历史图 | `docs/audit/evidence/theme/` |
| 5 | 360/390/420 + 844×390 横屏逐路由有证据 | `docs/audit/evidence/layout/` |
| 6 | 69+ 交叉用例无 NOT-RUN | `cross-matrix.csv` |
| 7 | 11 段全链路有 E2/E3 证据；至少 1 条 E3 | `docs/audit/evidence/chain/` |
| 8 | P0=0、P1=0 | LEDGER |
| 9 | 构建/JVM/lint/四道门禁 PASS | 命令输出 |
| 10 | 1:1 ≥90%，可交付 ≥85% | 评分表 |
| 11 | 设计包可解压、可打开、manifest 校验通过 | zip + MANIFEST.json |
| 12 | 工作区干净；提交/tag/bundle 完整 | git 命令 |

---

## 4. 执行原则

1. **一次只做一个任务**：读 acceptance → 改代码 → 测试 → 证据 → 更新状态 → 提交，再下一个。
2. **一个任务一个提交**：消息格式 `<type>(<scope>): <摘要>`，正文写 `Task:`、`Evidence:`、`Gate:`。
3. **先证据后结论**：没有命令输出、截图、文件行号、测试报告，不得写 done。
4. **测试优先**：每个修复至少 1 条回归测试；风控/安全改动必须有 JVM 或本地 socket 测试。
5. **生产路径无 mock**：真实 Repository/PlatformUiState；fixture 只进 debug/test。
6. **证据不进 build**：统一写 `docs/audit/evidence/`；构建清理不能丢证据。
7. **不做工时估算**：不写“预计/需要几天/本周下周/人力不足”；只写任务、Gate、证据。
8. **可恢复**：每完成一个任务立即提交；上下文将尽时先写 `workflow/delivery-state.json` 再继续。
9. **Stop the line**：编译失败、测试失败、门禁失败时，先修复当前任务，不得带着 broken build 进入下一个任务。
10. **不扩大范围**：发现新问题写入 LEDGER；属于 P0/P1 才插入本轮，P2 记录后继续。

---

## 5. Phase 0 — 基线、任务图与状态文件

### 5.1 先跑基线命令

```powershell
git status --porcelain
git log -1 --format='%h %s'
git rev-list --count d7e5211..main
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
node tools/check_presets.js app/src/main/assets/presets.xtsks
node tools/check_repo.js
node tools/check_repo_hygiene.js
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-platform-v2-tasks.json
```

输出写入 `docs/audit/evidence/baseline/`，并把实际数字写进 `docs/audit/REPORT.md` 的 `ROUND 0`。

### 5.2 建状态文件

新建 `workflow/delivery-state.json`，至少包含：

```json
{
  "wave": "DELIVERY-G4-G5",
  "startedAt": "<ISO8601>",
  "head": "<sha>",
  "tasks": { "done": [], "doing": [], "todo": [], "blocked": [] },
  "gates": { "G0": "PASS", "G1": "PASS", "G2": "PASS", "G3": "PASS", "G4": "READY", "G5": "TODO" },
  "evidence": { "root": "docs/audit/evidence", "buildUiEvidence": 0 },
  "blockers": []
}
```

每完成一个任务更新它；它是断点续跑的唯一状态文件，不替代 PROGRESS。

### 5.3 证据目录

创建并提交目录说明（空目录用 `.gitkeep`）：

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

### 5.4 设备备份

```powershell
adb -s emulator-5554 shell run-as top.xjunz.tasker ls files/xtsk
```

把 9 个 `.xtsk` 备份到 `build/device-backup/<timestamp>/`；不提交。测试结束恢复并核对数量。

---

## 6. Phase 1 — G4 硬化（9 个任务）

> 顺序建议：018 → 019 → 020 → 021 → 022 → 030 → 031 → 032 → 028。
> 030/031/032 可并行设计，但必须串行落代码，避免布局冲突。

### 6.1 逐任务要求

| ID | 必须做到 | 证据 | 验收命令 |
|---|---|---|---|
| `AT-UI-018` 亮/暗 QA | 14 路由 × 亮/暗各 1 张当前截图；正文 ≥4.5:1、大标题 ≥3:1；无硬编码 hex；状态栏/导航栏图标正确；切主题不闪白、不重建 Activity | `docs/audit/evidence/theme/` 28 张 + 对比度抽查 10 组 + `grep` 结果 | 截图脚本；`grep -R "#[0-9A-Fa-f]\{6\}"`；`cmd uimode night yes/no` |
| `AT-UI-019` 动效 | 页面 300ms / sheet 340ms / press 120ms / pulse 1.8s；任务行→详情 Container Transform；一级页 Shared Axis X；stagger ≤8 且滚动不重播；`animator_duration_scale=0` 全关 | 录屏/连续截图 + `settings get global animator_duration_scale` 前后 | 开发者选项 0x；低端机 60fps 抽查 |
| `AT-UI-020` 长列表 | 48 任务首屏 ≤16 行；>200 走 Paging3；2,000 日志滚动不卡；搜索/筛选 200ms 防抖；开关 payload 更新不整表闪烁 | `docs/audit/evidence/perf/`：首屏/滚动/内存/日志 page0→n | `cross-test.ps1`；Macrobenchmark 或 30s 手工滚动；`dumpsys meminfo` |
| `AT-UI-021` 长期运行 | 前台通知显示运行中/常驻/队列，点击进工作台；UPTIME/QUEUE/TODAY 正确；杀进程后未完成运行有“继续/标记失败”；A11Y 撤销/通知关闭有可读恢复 | `docs/audit/evidence/reliability/`：通知、杀进程、恢复、权限撤销 | `adb shell am force-stop`；`pm revoke`；恢复后核对运行记录 |
| `AT-UI-022` A11y/文案 | TalkBack 能读标题/状态/开关/主操作，焦点顺序正确；字体 1.3× 不截断；触控 ≥48dp；高风险不只靠红色；空/错/权限文案含“发生了什么+影响+下一步” | `docs/audit/evidence/a11y/`：TalkBack 路径、1.3× 截图、14 页文案走查 | `settings put system font_scale 1.3`；TalkBack 全流程 |
| `AT-UI-030` 边界态 | 所有数据页有骨架屏；tools/settings/signal/llm 有可行动空态；detail/editor 解析失败与不存在分离；permissions 检测失败错误态；home/inbox 通知权限按钮级引导；settings 默认值/策略锁定状态 | `docs/audit/evidence/states/` 逐页；`UI_STATE_MATRIX.md` 逐格代码行号 | 逐页截图；JVM/Robolectric 状态测试 |
| `AT-UI-031` 横竖屏/三档 | 14 路由 844×390 可用；360/390/420 无横向滚动；任务行/按钮/金额不截断；旋转保持滚动/筛选/展开；超长标题有省略与展开 | `docs/audit/evidence/layout/`：14 横屏 + 3 档关键页 + 长标题 | `wm size`、`user_rotation`；截图回归 |
| `AT-UI-032` 展开/收起 | 详情最近运行展开 3 步；日志行展开步骤且不误触进详情；编辑器节点参数展开；同时只开一个；旋转/返回状态可恢复或明确重置；TalkBack 读展开状态 | `docs/audit/evidence/states/` expanded 截图 + Espresso/Robolectric | 交互测试 + TalkBack |
| `AT-UI-028` 测试套件 | 新增 4 tab/任务开关/详情→编辑器/收件箱确认撤销 5 组仪器用例；Repository/分页/确认状态机/TTL 单测；28 张截图回归 ≤2%；CI 本地可跑 | `docs/audit/evidence/tests/`；JUnit/AndroidTest 报告；截图 diff | `connectedDebugAndroidTest`；截图脚本；CI 本地模拟 |

### 6.2 030 的逐页最低要求

| 页面 | 必须补 |
|---|---|
| home | 骨架屏；通知权限未开的页内阻断 + 去设置 |
| tasks | 骨架屏；超长标题/大数量压测；横屏列宽 |
| templates | 加载占位；包解析失败与空包分离 |
| tools | 空态；服务未启动/受限的说明与动作 |
| detail | 解析失败 vs 任务不存在；失败快照不可用整页态 |
| editor | 解析失败 vs 不存在；只读模板需复制的状态 |
| inbox | 骨架屏；通知权限按钮引导 |
| logs | 骨架屏；保留期已清理状态 |
| run | 骨架屏；快照不可用整页态 |
| settings | 默认值状态；策略锁定（MDM）说明 |
| permissions | 检测失败错误态 + 重试 |
| signal | 未启动/未配 token 空态 + 去配置 |
| llm | 未配置模型空态 + 去配置 |
| system | 静态规范页，横屏/窄屏可用即可 |

### 6.3 G4 Gate

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
.\gradlew.bat :app:lintDebug
node tools/check_presets.js app/src/main/assets/presets.xtsks
node tools/check_repo.js
node tools/check_repo_hygiene.js
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-platform-v2-tasks.json
.\workflow\ui\screenshot-regression.ps1
```

PASS 条件：9/9 done；28 张亮暗截图 + 14 页状态矩阵 + 横屏/三档证据齐全；64+ JVM 0 失败；lint 0；四道门禁 PASS；`ui_platform_v2=false` 仍可回滚。

G4 PASS 后提交：

```text
feat(ui): close G4 hardening (018-022,028,030-032)
```

并更新 `PROGRESS.md`、`TRUTH.md`、`workflow/delivery-state.json`。

---

## 7. Phase 2 — 交付硬化（P0/P1）

> 这一阶段允许改引擎/风控，但必须“一债一提交”，不得混进 UI 提交。
> 每个条目关闭前必须复跑对应测试；只改注释不算关闭。

### 7.1 P0（必须清零）

| ID | 问题 | 必须实现 | 验收 |
|---|---|---|---|
| D01 | 币安页面锚点/按钮选择器未真机校准 | 用 arm64 真机/云真机跑 `BN-导出控件树`，取回 `ui-tree.txt`；按真实节点重写 4 个选择器，加 resource-id/text/content-desc 多级 fallback；失败时明确报“选择器未命中”，不静默点错 | `check_presets` PASS；真机 E3 截图；选择器单测/树 fixture |
| D02 | 金额“5U” `ACTION_SET_TEXT` 未验自定义键盘 | 改为点击数字键序列，或 setText 后回读校验一致再提交；金额为空/旧值/不一致必须中止并报错 | 真机 E3：金额回读一致；失败路径测试 |
| D04 | 一次确认放行整组 ≤10 条，通知被同组覆盖 | 每条信号独立 notification id / PendingIntent；确认只放行对应一条；队列保留逐条待确认；同组不覆盖 | JVM：2 条只执行 2 条；通知 id 唯一；5s 撤销；TTL |

### 7.2 P1（必须清零或给出用户可接受的明确残余风险）

| ID | 必须实现 | 验收 |
|---|---|---|
| D05 | 同组同信号聚合/幂等键；先同步记账再 launch；重复导入不双执行 | 并发测试：一次信号只执行一次 |
| D06 | 请求体 ≤64KB，超限 413；Content-Length 非法拒绝 | 本地 socket 测试：64KB/64KB+1/非法长度 |
| D07 | token 改 EncryptedSharedPreferences；TLS 或只绑 127.0.0.1 + adb 反代；不再明文存 | 单测/仪器测试；grep 无明文 token；README 更新 |
| D10 | 敏感界面从包名白名单改为“金融类正则 + 金额/订单关键词 + 默认拒绝”，或用户显式授权范围 | SafetyPolicy 单测：OKX/Bybit/IBKR/银行样例 |
| D11 | 控件树文本包进“仅数据”块；动作白名单 + 目标包校验；高风险动作逐步确认 | 注入样例测试：页面文本不能改变动作 |
| D12 | 增加 received/hit/denied/dropped/confirmed 计数器；JSONL 按 signal_id 查询；面板展示 | 单测 + SignalHub 页面截图 |
| D13 | /poll 溢出返回 429 或持久化；/healthz 暴露 dropped 计数 | 本地 socket 测试 + 页面/日志证据 |
| D14 | dispatch 前检查 A11y 连接；断连返回 503 executor_down；保活监听重建 | 断 A11y 测试：503 而不是 no_task |
| D24 | lastSignalByGroup 持久化（带时间戳），启动恢复；stop 清理策略明确 | 重启后“最新信号参数”测试 |
| D25 | 待机恢复队列持久化；进程被杀后待确认/待执行任务可恢复；至少写审计 | 杀进程恢复测试 |
| D08 | 补 risk admit 三态、HTTP 解析/大小限制、SafetyPolicy 包名/关键词测试 | 新增 JVM ≥10 条，0 失败 |
| D27 | 证据统一存 `docs/audit/evidence/`；保留 ≥30 天；报告引用相对路径 | `build/ui-evidence` 不再作为唯一来源；证据索引 |

### 7.3 设备与 E3 规则

1. 优先使用 arm64 真机或云真机；模拟器 x86_64 装不上币安，不作为 D01/D02 的 E3。
2. 真机不可用时：
   - 代码、选择器 fixture、单测、静态校验必须完成；
   - D01/D02/D03 标 `ENV-BLOCKED`，不得关闭；
   - 最终结论写“条件可交付”，列出需要哪台设备复验。
3. 真机可用时，按以下 E3 路径取证：
   - 打开事件合约 → 导出控件树 → 校准选择器 → 5U 模拟单 → 记录前后余额/订单号 → 截图/录屏。
   - 不接真实资金；用测试账户/模拟环境；没有测试账户就只做控件树与 dry-run。
4. 每次设备测试后恢复：9 个任务文件、`ui_platform_v2` 原值、`wm size/density` 原值、被禁用的 ln28 包。

### 7.4 安全 Gate

```powershell
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
.\gradlew.bat :app:lintDebug
node tools/check_repo.js
node tools/check_repo_hygiene.js
```

PASS 条件：P0=0；P1=0 或仅剩用户书面接受的残余风险；新增测试全过；`LEDGER.md` 每条关闭有证据路径。

---

## 8. Phase 3 — 全链路与交叉矩阵

### 8.1 11 段全链路

| 段 | 当前 | 本轮必须补到 |
|---|---|---|
| 定义/编辑 | 90% E1 | 真机保存→重开→字段一致（E3） |
| 导入/导出 | 95% E2+历史 E3 | 当前构建重新导入/导出，任务数 9→13→恢复 |
| 触发（定时/信号/界面） | 85% E2 | 真机触发一次，记录 signal_id/任务/时间 |
| 调度/风控 | 80% E1/E2 | D04/D05 修复后，逐条确认 + 幂等测试 |
| 执行（A11y） | 70% 历史 E3 | 当前构建真实执行一条非交易任务；币安 dry-run/测试账户 |
| 人工确认 | 85% E2 | 2 条信号只执行 2 条；5s 撤销；TTL 过期 |
| 日志/快照 | 85% E2 | 真实运行 → 日志 → 详情 → 失败步重试 |
| 信号服务 | 75% E2 | 本地 HTTP：鉴权/大小限制/幂等/429/healthz |
| LLM | 65% E1 | 本地 mock server + 注入样例 + 敏感界面拒绝 |
| 发布/回滚 | 50% E1 | `ui_platform_v2` 开/关各 5 次；旧 5 tab 原样 |
| 证据链 | 10% E0 | 上述全部证据入 `docs/audit/evidence/chain/`，不存 build |

每段证据目录含：`command.txt`、`result.txt`、截图/录屏、关键文件行号。缺一不可。

### 8.2 交叉矩阵

1. 读 `docs/audit/cross-matrix-cases.json`，当前 69 条（auto 44 / manual 25）。
2. 新增 030/031/032 相关用例：骨架、权限失败、横屏、360/420、展开/收起、长标题；目标 ≥90 条。
3. 运行：

```powershell
.\workflow\cross-test.ps1 -Serial emulator-5554
```

4. 自动用例必须 PASS；人工用例用 adb 输入 + 截图，状态只能写 `PASS` / `FAIL` / `ENV-BLOCKED` / `NA`。
5. `cross-matrix.csv` 不允许 `NOT-RUN`；`ENV-BLOCKED` 必须写原因与复验设备。
6. 失败项修复后重跑同一用例，保留“修复前/修复后”两次证据。

### 8.3 设备环境处理

- `emulator-5554` 上的 `cn.ln28.*` 测试台会抢前台、改 `wm size/density`、触发 system_server ANR。
- 允许短窗口 `pm disable-user` 相关包，但必须记录并恢复；不得把环境问题写成 PASS。
- 冷启慢（~30s）时用 warm launch 取证，冷启单独记一次。
- 崩溃/ANR 扫描：`adb logcat -d` 过滤 `FATAL EXCEPTION` / `ANR in top.xjunz.tasker`，写进证据。

---

## 9. Phase 4 — 原型与资源打包

> 目标：不是“设计文件在仓库里”，而是“任何人拿到仓库/zip 都能打开原型、核对规范、编译资源”。

### 9.1 设计包必须包含

`design/final/autotask-ui-kit.zip` 必须包含：

- `autotask-ui-final-v2.html`（最终原型）
- `autotask-ui-final.html`（v1 基线）
- `tokens.json`、`UI_SPEC.md`、`UI_STATE_MATRIX.md`、`IMPLEMENTATION_PLAN.md`、`README.md`
- `android/**`（20 文件 starter）
- `icons/**`
- `previews/**`（28 张）
- `evidence/ui-states/**`（17 张状态截图，含左侧导航桌面/窄屏，后续 030 新增的也放入）
- `MANIFEST.json`（逐文件 SHA256、字节数、zip SHA256、entryCount）

### 9.2 打包脚本与校验

已存在 `tools/design/package-ui-kit.ps1`，执行：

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

要求：entryCount 与实际文件数一致；zip 可解压；v2 HTML 可被 Chrome headless 打开；无绝对路径、无 `.DS_Store`、无 `build/`。

### 9.3 Android 资源落地

1. 对照 `design/final/android/res/` 与 `app/src/main/res/`，列映射表：`source → destination → status`。
2. 缺的 token/style/drawable/layout/menu/icon 必须复制并编译；不得覆盖 app 已有定制而不记录。
3. `app/src/main/res/layout-land/` 增加平台 14 页横屏所需布局/限定资源；旧悬浮窗两份保留。
4. `design/final/android/` 仍是设计源，不直接作为 app 源；两边差异写进 `design/final/android/README.md`。
5. 运行 `:app:assembleDebug` 验证资源无冲突；资源名冲突必须改名，不得删旧资源。

### 9.4 原型索引

新增 `design/final/PROTOTYPE_INDEX.md`，列出 14 页 × 6 态 × 3 档宽度的可点击 URL 示例，以及 17 张状态截图路径。用户打开一个文件就能逐页验收。

---

## 10. Phase 5 — 审计、评分与 1:1 收口

### 10.1 RSI 循环

```powershell
.\workflow\rsi.ps1 -Round 4
.\workflow\rsi.ps1 -Round 5
.\workflow\rsi.ps1 -Round 6
```

每轮必须：MEASURE → DIFF → FIX → VERIFY → COMMIT → SCORE。
停止条件：连续 2 轮无新增 P0/P1，且所有模块 ≥ 目标分；不得只跑一轮就收口。

如果 `tools/audit/run-audit.ps1` 不存在，创建它，串起：build + test + lint + 四道门禁 + cross-test + screenshot + scorecard，输出 `docs/audit/evidence/audit-<timestamp>/summary.json`。

### 10.2 评分

| 维度 | 权重 | 目标 | 看什么 |
|---|---:|---:|---|
| 页面/路由结构 | 15% | 100% | 14 路由、4 入口、返回栈、深链 |
| 正常态功能 | 25% | 95% | 33 任务验收、真实数据、无 mock |
| 边界态覆盖 | 20% | 90% | 9 项 × 14 页矩阵 |
| 视觉/主题/适配 | 15% | 90% | 28 截图、亮暗、360/390/420、横屏 |
| 全链路闭环 | 15% | 85% | 11 段 E2/E3 |
| 证据/门禁 | 10% | 90% | 新鲜证据、69+ 用例、门禁 |

目标综合 ≥90%。`docs/audit/scorecard.md` 的 0–5 分目标 ≥4.0；任何模块不得为 E0。

### 10.3 1:1 差距表

更新 `docs/exports/AutoTask_1to1_Gap_2026-11-30.xlsx` 或生成 `docs/exports/AutoTask_1to1_Closeout_<date>.xlsx`：

- Sheet 1 总览：六维权重、得分、差距、结论。
- Sheet 2 14 页对照：每页 9 状态 ✅/◐/✗ + 1:1 百分比。
- Sheet 3 全链路：11 段 + 证据等级。
- Sheet 4 任务进度：33 任务 + Gate。
- Sheet 5 债务与证据：P0/P1/P2 + 证据路径。
- 每个分数必须能追到证据；无证据记 0。

同时输出 `docs/exports/AutoTask_1to1_Closeout_<date>.md`，给出“还差什么、为什么、下一步任务 ID”。

---

## 11. Phase 6 — 发布、提交与交付

### 11.1 提交纪律

- 一个任务一个提交；禁止把多个任务混在一个大提交。
- 每个提交正文包含：

```text
Task: AT-UI-0xx
Gate: G4
Evidence: docs/audit/evidence/...
Verify: .\gradlew.bat ... (PASS)
```

- 每个 Gate 结束打本地 tag：`g4-pass-<date>`、`g5-pass-<date>`；最终 `v2.1.1-delivery`。
- 不提交 APK；把 APK 路径、bytes、SHA256 写入 `docs/exports/release/`。

### 11.2 构建与发布

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
.\gradlew.bat :app:lintDebug
```

- 生成 `app/build/outputs/apk/debug/app-debug.apk`；记录 SHA256。
- 更新 `docs/RELEASE.md`：版本、IA 变更、权限变化、数据不变声明、回滚步骤、已知限制。
- 更新 `docs/DEMO.md`：10 分钟演示路径，按 14 路由走真实数据，不临场改代码。
- 若配置了正式签名，再出 release APK；没有 keystore 时明确写“debug 签名，不可上架”，不得伪造。

### 11.3 Push

```powershell
git push origin main
```

- 若 403/无权限：不要停止交付；生成 `docs/exports/AutoTask-main-<date>.bundle`，写清“本地领先 N 个提交、push 403、需写权限”。
- 不强制推送、不改写历史。

### 11.4 最终工作区

```powershell
git status --porcelain
git log --oneline d7e5211..HEAD
```

要求：工作区干净；提交链完整；tag 指向最终提交。

---

## 12. 最终交付物

必须全部存在：

1. `docs/exports/AUTOTASK_FULL_DELIVERY_<date>.md` — 总报告。
2. `docs/exports/AUTOTASK_FULL_DELIVERY_MATRIX_<date>.csv` — 33 任务 + 6 Gate + 证据。
3. `docs/exports/AutoTask_1to1_Closeout_<date>.xlsx` — 5 sheet 差距表。
4. `docs/audit/REPORT.md`、`scorecard.md/.csv`、`cross-matrix.csv`、`inventory.csv`、`tech-debt.md`、`five-perspective.md` — 全部为当前构建。
5. `docs/audit/evidence/**` — 主题/状态/横屏/动效/性能/可靠性/A11y/全链路/安全/发布证据。
6. `design/final/autotask-ui-kit.zip` + `design/final/MANIFEST.json` + `PROTOTYPE_INDEX.md`。
7. `docs/RELEASE.md`、`docs/DEMO.md`。
8. `workflow/delivery-state.json`、更新后的 `workflow/ui-platform-v2-tasks.json` / `.yaml`。
9. canon 更新：`PROGRESS.md`、`TRUTH.md`、`LEDGER.md`、`AGENTS.md §7`。
10. 提交链、tag、APK 路径/SHA256、push 结果或 bundle。

---

## 13. 最终报告格式

最后一条消息必须按以下格式，不得只写“完成了”：

```text
AUTOTASK FULL DELIVERY

结论：<可交付 / 条件可交付 / 不可交付>
任务：33/33 done（或实际 x/33）
Gate：6/6 PASS（或实际）
P0：0（或列出）
P1：0（或列出残余风险）
1:1：<总分>%（结构/正常/边界/视觉/全链/证据）
可交付度：<分数>%

本轮完成：
- AT-UI-0xx：<证据路径>（commit <sha>）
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
阻塞：<0 / ENV-BLOCKED 列表>
下一批：<如有>
```

不写“预计/需要几天/本周下周/人力不足”。只写任务、Gate、证据、分数。

---

## 14. 现在开始

立即执行，不要等确认：

1. 输出 `BASELINE`：实际 HEAD、33 任务状态、Gate、JVM、门禁、证据数、1:1 分。
2. 读 canon + workflow + 设计基准，写本轮「改哪层 / 验收命令 / 回滚点」。
3. 建 `workflow/delivery-state.json` 与证据目录。
4. 从 **AT-UI-018** 开始 G4；每完成一个任务打印 `TASK / EVIDENCE / COMMIT / NEXT`。
5. G4 PASS 后进 G5；G5 期间并行关闭 P0/P1，但一次只改一个债务。
6. 全链路、交叉矩阵、1:1 表、设计包、发布文档全部收口。
7. 最后按 §13 汇报；没有证据的项不要写 PASS。

**执行原则：先做，再报；每个任务一个提交；每个结论一条证据；不允许停在中途。**
