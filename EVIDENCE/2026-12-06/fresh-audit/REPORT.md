# AutoTask 新鲜基线审计（2026-12-06）

> 目的：推翻旧账本作为“当前值”的地位，重新回答三个问题：治理到底怎样、原型到底完整到什么程度、架构/功能全链路到底能不能验收。
>
> 口径：只认 2026-12-06 当前工作树、当前命令输出、当前设备证据。旧文档不删除，只降级为历史线索；新结论以本报告为准。
>
> 仓库：`C:\Users\Administrator\Desktop\automation\repos\autotask`；分支 `main`；HEAD `8c11463`；工作区有未提交改动。
>
> 结论一句话：**代码资产很多，治理骨架很硬，但“可演示”远多于“可验收”；1:1 是 0/14，真实端到端是 0 个样本，且旧文档之间已经互相矛盾。**

---

## 0. 一页结论

| 维度 | 真实结论 | 硬数字 |
|---|---|---|
| 项目治理 | 结构检查通过，但旧账本有漂移；本轮已修复 2 个 live FAIL | `check_core` 20/20 PASS；`check_governance` 23/23 PASS；标准判定仍 `PARTIAL`（29 PASS / 22 PARTIAL / 2 FAIL / 1 BLOCKED） |
| 原型 | 14 页、84 态都能切；但只有 2 页有专门空态，12 页共用通用状态层 | 14/14 路由；84/84 可切换；2 个专门空态；生产状态证据 13/84 |
| 原型 ↔ 生产 1:1 | 没有一页达到 10/10 | 0/14 达标；均值 51.3%；页面功能均值 79.3% |
| 架构 | 10 个模块、14 路由、10 子页、7 个 Repository 都在 | 42 个页面映射代码文件；3 个 API；15 个组件 |
| 功能全链路 | 代码链路存在，验收链路没有跑通 | 真实 E2E 0 样本；全链路 0%；预置业务验收 0% |
| 构建/测试 | 当前构建可用，JVM 测试全绿 | APK 118,661,491 B；SHA256 `F9C6...F60D`；129 用例 / 0 失败 / 0 跳过 |
| Git | 当前成果没有进入提交 | 45 个未提交文件；HEAD 仍是 `8c11463` |

**最重要的判断：不要把 75.7% 当成“项目完成了 75.7%”。它只是旧权重下的加权交付度，不是验收通过率。真正的硬门槛是：治理 PASS、1:1 逐页 10/10、真实 E2E 有样本。这三件事目前分别是“本轮刚修到 PASS”“0/14”“0 样本”。**

---

## 1. 这次“推翻”怎么定义

用户要的是“推翻旧数据和旧文档记录”，但项目规则禁止直接删除文件。因此本轮采用“冻结旧账本、重建当前基线”的方式：

1. **不删除**任何旧文档、旧报告、旧任务卡。
2. 旧文档中的数字只作为历史线索；不再作为“当前值”。
3. 新基线只认三类证据：
   - 当前命令输出（E0）；
   - 入库证据与当前文件（E1）；
   - 当前设备/模拟器截图与 dump（E2/E3，必须标注是否合成数据）。
4. 治理、原型、全链路三条线**分开报**，不再合成一个总分。
5. 百分比只做辅助；硬结论用 `PASS / PARTIAL / FAIL / BLOCKED`。

本轮实际写操作只有三类，没有改业务代码：

- 重新生成 `manifests/asset-manifest.json`、`registry/task-registry.json`（修复 2 个 live FAIL）。
- 把 `workflow/metrics.json` 的 `as_of` 改为 2026-12-06，把 `governance_checks` 从旧的 `29/29` 改为 live 的 `23/23`。
- 同步 `docs/exports/AutoTask-progress-2026-12-02.csv` 与 `docs/PROJECT_STATUS.html` 的日期/治理值。

没有删除旧文档，没有 commit/push，没有改 `tasker-engine` 语义，没有改业务功能。

---

## 2. 旧账本为什么不能再用

这不是“旧了一点”，而是同一时间点存在多套互相冲突的当前值。

| 位置 | 旧值/说法 | 2026-12-06 实测 | 性质 |
|---|---|---|---|
| `workflow/metrics.json` | `governance_checks=29/29` | live `check_governance` 23 项，23/23 PASS；修复前是 21 PASS / 2 FAIL | 旧口径，已改 |
| `docs/00-canon/PROGRESS.md` 第 53 行 | APK `118,660,811 B` | 当前 APK `118,661,491 B` | 旧构建 |
| `docs/00-canon/PROGRESS.md` 第 66 行 | 治理“简单折算 74%” | 标准判定 `PARTIAL`；没有合法的单一治理百分比 | 旧折算，不应使用 |
| `docs/00-canon/PROGRESS.md` 第 76 行 | JVM 122（app 108 + engine 14） | 当前 129 唯一（app 117 + engine 12） | 旧测试 |
| `docs/00-canon/TRUTH.md` §0 标题 | “当前快照（2026-12-04）” | 顶部最后验证是 2026-12-05；本轮是 2026-12-06 | 时点漂移 |
| `design/final/UI_STATE_MATRIX.md` | 文字说“详情最近运行、任务分组折叠已实现” | 同一文件的状态表把 14 页“展开”全标 `✗` | 文档内部矛盾 |
| `design/final/UI_STATE_MATRIX.md` | 文字说已有 `layout-land/activity_autotask_shell.xml` | 同文 §3 又说平台页没有横屏布局 | 资源与结论矛盾 |
| `docs/governance/GAP-ANALYSIS.md` | 基线 `main @ 0540203`，2026-12-03 | 当前 HEAD `8c11463`，2026-12-06 | 标准差距未重算 |
| `docs/00-canon/LEDGER.md` | D28 已关闭 | D28 关闭证据引用旧 `ui-platform-v2-tasks.json`，该图已不在活跃任务图；当前矩阵仍显示骨架 3/14 | 关闭只代表当时范围 |
| `docs/audit/2026-12-02-prototype-1to1-audit.md` | 页面功能均值 86% | `metrics.json` 为 79.3% | 不同时点/口径，未统一 |
| `TASK-0004` 旧报告 | `touchFailures android=0` | 旧 `clipped` 判定误排除 18 个合格目标；修正后仍为 0，但依据不同（26→9 排除，误排除 18→0） | 旧数字不可直接复用 |

`docs/audit/2026-12-06-reverse-proof-audit.md` 还记录了一个更重要的事实：**TASK-0004 的 PASS 曾被自己的工具缺陷部分制造**。修正 `extract-android-runtime.js` 的 `clipped` 判定、`extract-html.js` 的 `overflow:hidden` 裁剪和 1800ms 等待竞态后，两对 tasks gate 仍 PASS，home empty 也复跑 PASS；但旧报告里的 `touch=0` 不能按旧依据引用。

还有一个更实际的风险：**45 个文件未提交**。也就是说，当前工作树能跑，但 `HEAD 8c11463` 不能完整复现当前成果；干净克隆会丢掉本轮 UI 修改、证据和脚本变化。这是治理问题，不是代码问题。

---

## 3. 项目治理：骨架硬，账本刚刚修平

### 3.1 当前硬结果

| 检查 | 结果 | 说明 |
|---|---|---|
| `python scripts/governance/check_core.py --json` | 20 PASS / 0 FAIL | 根入口、STATE、任务卡、证据、交接、根目录干净都通过 |
| `node tools/governance/check_governance.js` | 23 PASS / 0 WARN / 0 FAIL | 本轮修复后通过 |
| `node tools/progress.js --check` | PASS | 任务图、Gate、证据数量与派生视图一致 |
| `node tools/check_freshness.js` | PASS | `as_of=2026-12-06`，HEAD 是祖先，CSV/HTML 与 metrics 一致 |
| `node tools/validate-dashboard.js` | PASS | 看板、CSV、metrics 的 12 个关键指标一致 |
| `python scripts/governance/check_evidence.py --json` | 0 FAIL / 24 WARN | 53 条引用；警告主要是未来 E2E/scorecard 路径尚未创建，以及 `build/1to1/...` 本地路径；不是失败，但说明“证据齐全”只是 24/24 必查项齐全 |
| 标准判定 | `PARTIAL` | 29 PASS / 22 PARTIAL / 2 FAIL / 1 BLOCKED；这是 2026-12-03 的标准审计基线，尚未按 12-06 重算 |

治理检查不是“越绿越代表项目完成”。它只能证明“账本和结构没坏”，不能证明“功能和体验已验收”。

### 3.2 live check 发现的两个真问题（已修复）

修复前，`check_governance` 是 **21 PASS / 2 FAIL**：

1. **asset manifest hash mismatch**
   - 原型 `design/final/autotask-ui-final-v2.html` 改过，但 `manifests/asset-manifest.json` 还是旧哈希。
   - 通俗说：设计文件换了，资产清单的“指纹”没重拍。
2. **task registry stale**
   - `registry/task-registry.json` 还记着 UI 任务 `done: 7`，当前任务图是 `done: 3`。
   - 通俗说：记分牌还停在旧比分。

修复方式：运行 `node tools/governance/build_registry.js`，重新生成资产清单和任务注册表；之后 23/23 PASS。这证明治理检查是有效的，不是摆设。

### 3.3 标准差距仍然存在

`GAP-ANALYSIS.md` 的 54 项标准审计结论仍是：

- 29 PASS；
- 22 PARTIAL；
- 2 FAIL：视觉 diff、备份/恢复；
- 1 BLOCKED：arm64 真机 + 币安测试账号。

这不是“治理失败”，而是“治理机制在，标准能力还没补齐”。其中 2 个 FAIL 和 1 个 BLOCKED 都不是本轮 UI 工作能顺便解决的。

### 3.4 任务图真实状态

| 任务图 | 总数 | done | doing | todo | blocked |
|---|---:|---:|---:|---:|---:|
| 仓库收口 `repo-consolidation` | 14 | 14 | 0 | 0 | 0 |
| UI 1:1 `ui-1to1-closeout` | 22 | 3 | 10 | 9 | 0 |

UI 的 3 个 done 是 `AT-1TO1-001/002/003`，都属于 G0 冻结/壳层/字阶，不是 14 页 1:1 完成。`TASK-0003`、`TASK-0004` 的 done 也只覆盖：

- `home empty + 0-tasks @390×844 dark`；
- `tasks normal + tasks48`；
- `tasks empty + 0-tasks`。

### 3.5 治理结论

**结构治理：强。当前账本：本轮刚修平。标准治理：仍是 PARTIAL。**

不能再说“治理 23/23 全过，所以项目治理完成”；也不能再说“治理 74%”。正确说法是：

> 根治理门禁 20/20 + 完整治理检查 23/23 通过；标准差距仍是 29 PASS / 22 PARTIAL / 2 FAIL / 1 BLOCKED，判定 PARTIAL。

---

## 4. 原型完整度：84/84 可切换，不等于 84/84 最终稿

### 4.1 原型侧的真实能力

- 14 个页面：home / tasks / templates / tools / detail / editor / inbox / logs / run / settings / permissions / signal / llm / system。
- 每页 6 个状态：normal / empty / loading / error / denied / long。
- 14 × 6 = 84/84 可切换；14/14 页支持 long。
- 但只有 **2 个专门空态函数**：home、tasks。
- 其余 12 页主要走通用 `state-layer`；`state-layer` 在 HTML 中出现 24 次，说明大量状态是“同一套通用覆盖层”，不是页面级最终形态。
- loading 的骨架也主要是通用 3 卡骨架，不是 14 页各自的真实骨架。

所以“原型完整度 100%”只应改名为：

> **状态可切换率 100%（84/84）**，不是“原型最终稿完成度 100%”。

### 4.2 生产侧状态矩阵

按 `UI_STATE_MATRIX.md` 的表格逐项统计：

| 状态 | ✅ 有独立实现 | ◐ 部分/仅文案 | ✗ 没有 | — 不适用 |
|---|---:|---:|---:|---:|
| 空态 | 8 | 0 | 5 | 1 |
| 加载 | 10 | 0 | 4 | 0 |
| 骨架 | 3 | 0 | 11 | 0 |
| 错误 | 10 | 2 | 2 | 0 |
| 权限/限制 | 1 | 7 | 5 | 1 |
| 展开/收起 | 0 | 0 | 14 | 0 |
| 横屏 | 0 | 0 | 14 | 0 |
| 长内容 | 1 | 4 | 0 | 9 |

两个必须注意的矛盾：

- 矩阵表把“展开”全标 `✗`，但同文文字说详情“最近运行”和任务分组折叠已实现；
- 矩阵表把“横屏”全标 `✗`，但同文又说已有平台壳 `layout-land` 资源。

这说明当前矩阵不能直接当“逐页事实”，只能当“待复核清单”。本轮没有足够时间逐页重跑 14×8 状态，所以报告只把它作为上限/下限证据，不把它当精确完成度。

### 4.3 1:1 真实结果

| 指标 | 值 | 说明 |
|---|---:|---|
| 达到 10/10 的页面 | 0/14 | 硬门槛，没有一页达标 |
| 页面 1:1 均值 | 51.3% | 旧权重下的审计均值 |
| 页面功能均值 | 79.3% | G1/G2 后未逐页重评 |
| 最高页 | tasks 58% | 任务库最完整 |
| 最低页 | editor 25% | 仍是“摘要 + 按钮”，不是页内真实流程树 |
| 生产状态证据 | 13/84 | 5 张 G2 基线 + 8 张新增 normal；run 为 SIMULATED，不计 |
| UI IR gate | 3 对 PASS | home empty、tasks normal、tasks empty；全部 390×844 dark |

**3 对 gate PASS 只能证明“这 3 个切片可比且几何/触控对齐”，不能证明 tasks 整页 1:1，更不能证明 14 页 1:1。**

补充 caveat：这三对 PASS 是**修正工具后**的结果。2026-12-06 反向证明发现，旧 `extract-android-runtime.js` 把全宽任务行误判为 clipped，导致 18 个合格触控目标被排除；旧 `touchFailures android=0` 有一部分是“没算”而不是“真的过”。修正后 tasks 两对仍 PASS，home empty 也复跑 PASS，但旧报告里的数字不能原样引用。

### 4.4 原型结论

**原型是“可评审的交互样机”，不是“生产最终稿”。**

- 14 页都能打开；
- 84 态都能切；
- 但 12 页的状态是通用覆盖，不是逐页设计；
- 生产侧只有 3/14 页有骨架；
- 1:1 仍然 0/14。

下一步不应该继续把“84/84”刷成“100% 完成”，而应该把“页面级最终态”和“生产对齐”分开记：

1. 原型可切换率：84/84；
2. 页面级最终态：目前只有 home/tasks 两个专门空态，editor 仍缺真实树；
3. 生产 1:1：0/14；
4. 生产状态证据：13/84。

---

## 5. 架构/功能全链路：代码在，闭环不在

### 5.1 代码资产盘点

| 项 | 当前值 |
|---|---:|
| Gradle 模块 | 10 |
| 路由 | 14 |
| 子页 Activity | 10 |
| 平台 Repository | 7（Task / Run / Inbox / Service / Template / Signal / LLM） |
| 设计→代码映射 | 14 页 → 42 个代码文件 |
| 组件登记 | 15 |
| API | 3（POST /signal、GET /poll、GET /healthz） |
| JVM 测试类 | 27 个结果文件 |
| JVM 用例 | 129 唯一（app 117 + engine 12） |
| androidTest | 6 个文件 / 3 个旧用例，未跑 |
| 真实 E2E | 0 样本 |

### 5.2 逐段链路

| 链路环节 | 现有代码/资产 | 当前证据 | 判定 |
|---|---|---|---|
| 任务包导入/解析 | `TaskCommandController`、`TaskStorage`、`.xtsk/.xtsks` | v1 可用；v2 manifest 已定义但 App 未读取 | PARTIAL |
| 任务定义/编辑器 | `PlatformSubpageActivity`、旧 `FlowEditorDialog` | editor 页是“摘要 + 按钮”；页内真实树 `AT-1TO1-012` 仍 todo | PARTIAL/FAIL |
| 触发/信号 | `SignalHub` 三接口、17 个 builder、风控/幂等/队列 | 单元测试有；真实外部信号 E2E 0 | PARTIAL |
| 执行引擎 | `tasker-engine`、A11y、`ResidentTaskScheduler` | engine 12 个 JVM 用例；arm64 真机执行 0；D01–D03 阻塞 | BLOCKED/PARTIAL |
| 运行记录/日志 | `RunRepository`、`RunPage`、`LogsPage` | Run 页仍是 SIMULATED；真实 run 样本 0 | PARTIAL |
| 收件箱/确认 | `InboxConfirmController`、`RiskSignalHub` | 代码和单测在；真实通知确认 E2E 未做 | PARTIAL |
| 复用/导出 | `TaskCommandController` 导出 `.xtsks`、分享 | 代码在；无端到端验收 | PARTIAL |
| LLM 动作 | `LlmPage`、`SafetyPolicy`、`ActionExecutor` | 配置页在；任务内真实 LLM E2E 0 | PARTIAL |
| 治理/证据 | `check_core`、`check_governance`、UI IR、EVIDENCE | 本轮 23/23；标准 GAP 仍 PARTIAL | PASS（机制）/PARTIAL（标准） |

### 5.3 为什么说“全链路 0%”

`workflow/metrics.json` 的 `full_chain=0`、`real_e2e=0`，意思是：

- 不是“代码一行没有”；
- 而是“没有一条从触发到执行到记录到 UI 的完整真实样本”；
- 现有的 running/run 截图是 debug fixture 或模拟器 fixture，标了 SIMULATED，不能当真实 E2E；
- 真机 `RPT0220428003767` 反复 offline，APK 未安装成功，没有真机截图/dump。

所以正确的表述是：

> **架构链路已经搭起来，单元/契约测试是绿的；但产品闭环没有验收样本。**

这也是未来一个月最值得投入的地方，而不是继续把 14 页视觉刷到 10/10。

---

## 6. 当前真实进度总表

| 维度 | 状态 | 证据 | 不能写成 |
|---|---|---|---|
| 根治理 | PASS 20/20 | `check_core` | 不能写成“标准治理完成” |
| 完整治理检查 | PASS 23/23 | `check_governance` | 不能写成“GAP 全过”；GAP 仍 29/22/2/1 |
| 标准判定 | PARTIAL | `GAP-ANALYSIS` | 不能写成“已完成” |
| 任务图 | repo 14/14；UI 3/22 | 两张任务图 | 不能写成“UI 已交付” |
| 原型可切换 | 84/84 | 原型 HTML | 不能写成“84/84 最终稿” |
| 生产状态证据 | 13/84 | 设备证据 | 不能写成“84/84 已实现” |
| 1:1 | 0/14 | 1:1 审计 | 不能写成“51.3% 已通过” |
| 构建 | PASS | APK 118,661,491 B | 不能写成“已发布” |
| JVM | 129 / 0 fail | test-results | 不能写成“真实 E2E 通过” |
| 全链路 | 0 样本 | metrics / 设备 | 不能写成“代码有就算通” |
| Git | 45 文件未提交 | `git status` | 不能写成“可复现交付” |

---

## 7. 未来一个月：建议只打一条主线

### 7.1 决策

**主线：全链路真实闭环优先。治理是第 1 周硬门槛；UI 只补链路上的关键页，不做 14 页全量 1:1。**

三个候选方向的取舍：

| 方向 | 30 天能证明什么 | 风险 | 结论 |
|---|---|---|---|
| 14 页全量 1:1 | 视觉更完整 | 工作量大、当前 0/14、不是产品核心 | 本月不做 |
| 治理/证据仓库 | 账本可复现 | 必要，但不产生产品闭环 | 只做第 1 周前置 |
| 全链路真实 E2E | 证明产品真的能“定义→触发→执行→记录” | 受真机 offline 影响，但可先用模拟器 | **本月主线** |

### 7.2 30 天北极星

> **一条非交易任务，从导入/创建 → 触发 → 引擎执行 → 运行记录 → 日志/运行详情，完整跑通一次，留下非 SIMULATED 的 trace、截图、dump 和报告。**

为什么选非交易任务：

- 不依赖币安账号和真实资金；
- 不被 D01–D03 的 arm64 业务校准卡死；
- 仍能验证引擎、A11y、SignalHub、RunRepository、日志和 UI 的完整链路；
- 真机恢复后再把同一条链路搬到 arm64。

### 7.3 四周安排

| 周 | 目标 | 必须交付 | 退出条件 |
|---|---|---|---|
| 第 1 周 | 账本归零 + 设备/任务冻结 | 新基线报告；registry/metrics/progress 一致；E2E 任务卡；真机/模拟器状态记录 | `check_core 20/20`、`check_governance 23/23`、`progress/freshness/dashboard PASS`；有 1 个明确 E2E 任务 |
| 第 2 周 | 模拟器全链路 | 导入/创建 → 触发 → 执行 → run 记录；traceId；Run 页真实数据；截图/dump | 1 个非 SIMULATED E2E 样本；Run 页不再显示 SIMULATED |
| 第 3 周 | 真机 arm64 + 失败路径 | 同一条任务上真机；至少 1 个失败/拒绝路径；真机证据或 BLOCKED 记录 | 真机样本，或 3 次尝试后的明确 BLOCKED；失败路径有日志 |
| 第 4 周 | 链路 UI + 收口 | `AT-1TO1-012` editor 真实树（至少只读/编辑保存往返）或 `AT-1TO1-013` Run/Logs 真实数据；证据包；30 天复盘 | 至少 1 个链路页有真实数据 + UI IR 证据；任务图/metrics/报告同步 |

### 7.4 本月必须做 / 可并行 / 明确不做

**必须做：**

1. 新基线 + 旧账本标记历史（不删除）。
2. 1 条非交易任务真实 E2E。
3. 真机 arm64 尝试，失败也要有 BLOCKED 证据。
4. Run/Logs 页接真实 run，不再用 SIMULATED 充当结果。
5. 任务图、metrics、PROGRESS、看板同步；提交一个可复现的 checkpoint。

**可并行：**

- home/tasks 现有 UI IR gate 保持回归，不扩状态；
- SignalHub/LLM 的单元测试补强；
- 旧文档归档索引、历史数字标注；
- editor 页只读真实树的前期调研。

**明确不做：**

- 14 页全量 1:1、360/420/light/RTL/横屏逐页刷；
- 币安/事件合约真实下单；
- v2 任务包迁移；
- `tasker-engine` 纯 JVM 重构（D26）；
- 新功能、新页面、新主题；
- 同时开 CryptoHub/StockPilot 的新功能线。

### 7.5 停止条件

遇到以下情况，停止扩张，先写阻塞：

- 真机连续 2 周仍 offline：不伪造真机证据；模拟器 E2E 照跑，arm64 标 BLOCKED。
- E2E 被 D01–D03 卡住：立即缩到非交易任务，不碰交易链路。
- 治理修复发现超过 5 处新漂移：冻结 UI，先修账本。
- 1:1 gate 因设计口径冲突失败：改 contract，不用 `minHeight` 硬凑像素。
- 任何“看起来像”的截图：只能标 E2/E3，不能标 E1。

---

## 8. 需要你确认的 4 件事

本轮按保守默认先推进；你回一句就能改：

1. **范围**：这个月只排 AutoTask？默认：是。其他项目只做维护，不开新功能线。
2. **旧数据**：标记历史、保留文件，还是直接删除？默认：标记历史，不删除。
3. **第一优先**：全链路 E2E、14 页 1:1、治理硬化？默认：全链路 E2E 为主线，治理第 1 周前置，UI 只补链路页。
4. **投入**：每周 10–20 小时？默认：按 10–20 小时保守估，只承诺 1 条 E2E + 治理，不承诺 14 页。

---

## 附录 A：本轮实际命令

```text
python scripts/governance/check_core.py --json
node tools/governance/check_governance.js
node tools/governance/build_registry.js
node tools/progress.js --check
node tools/check_freshness.js
node tools/validate-dashboard.js
.\gradlew.bat :app:assembleDebug --console=plain --offline
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test --console=plain --offline
```

结果摘要：

- `check_core`：20 PASS / 0 FAIL。
- `check_governance`：修复前 21 PASS / 2 FAIL；修复后 23 PASS / 0 FAIL。
- `progress --check`：PASS。
- `check_freshness`：PASS（as_of 2026-12-06）。
- `validate-dashboard`：PASS。
- `assembleDebug`：BUILD SUCCESSFUL（UP-TO-DATE）。
- JVM：27 个结果文件，129 用例，0 失败，0 错误，0 跳过。

## 附录 B：关键文件

- `workflow/metrics.json`
- `workflow/ui-1to1-closeout-tasks.json`
- `workflow/ui-1to1-closeout-state.json`
- `design/final/autotask-ui-final-v2.html`
- `design/final/UI_STATE_MATRIX.md`
- `design/final/contract/home.contract.json`
- `design/final/contract/tasks.contract.json`
- `docs/00-canon/TRUTH.md`
- `docs/00-canon/PROGRESS.md`
- `docs/00-canon/LEDGER.md`
- `docs/governance/GAP-ANALYSIS.md`
- `docs/audit/2026-12-02-prototype-1to1-audit.md`
- `EVIDENCE/2026-12-04/task-0003/REPORT.md`
- `EVIDENCE/2026-12-05/task-0004/REPORT.md`
- `EVIDENCE/2026-12-06/recheck/`
