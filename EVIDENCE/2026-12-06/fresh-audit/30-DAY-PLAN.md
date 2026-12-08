# AutoTask 未来 30 天方向（2026-12-07 ~ 2027-01-05）

> 依据：`EVIDENCE/2026-12-06/fresh-audit/REPORT.md`。
>
> 前提：这个月只给 AutoTask 一个主战场；CryptoHub / StockPilot 等其他项目只做维护，不开新功能线。先解决“项目太多、注意力被切碎”的问题。

---

## 0. 一句话决策

**本月不做 14 页全量 1:1，也不碰币安真实下单；只做一件事：让一条非交易任务真正跑通“导入/定义 → 触发 → 执行 → 运行记录 → 日志/运行详情”，并把治理账本修到可复现。**

---

## 1. 北极星与验收

### 1.1 北极星

> 一条非交易任务，完整跑通一次，留下非 SIMULATED 的 trace、截图、dump 和报告。

这条任务必须满足：

- 不依赖币安账号、真实资金、arm64 专属页面；
- 能在模拟器 `emulator-5554` 上执行；
- 真机 `RPT0220428003767` 恢复后，同一条任务能复跑；
- 能产生真实 `runId / traceId`；
- Run 页能读到这条真实记录，而不是 fixture；
- Logs 页能点进 Run 页。

### 1.2 30 天验收（只认这 5 条）

| # | 验收 | 证据 |
|---|---|---|
| 1 | 治理：`check_core` 20/20，`check_governance` 23/23，`progress/freshness/dashboard` PASS | 命令输出；`workflow/metrics.json` `as_of=2026-12-06` |
| 2 | 账本：旧文档标记历史，当前值只有一个来源；45 个未提交文件按主题整理成 checkpoint | `git status` / commit / 新报告 |
| 3 | 全链路：1 个非 SIMULATED E2E 样本 | traceId、Run 页截图、Logs 截图、dump、报告 |
| 4 | 真机：arm64 同链路样本，或 3 次尝试后的明确 BLOCKED | 真机截图/dump，或 `adb` 记录 + blocker |
| 5 | UI：`AT-1TO1-012` editor 真实树（至少读/编辑/保存往返）或 `AT-1TO1-013` Run/Logs 真实数据 | 截图 + dump + 测试/报告 |

**不把“3 对 UI IR gate PASS”算成第 5 条。它们已经是存量，不是本月新增闭环。** 另外，旧 `touch=0` 数字受 `clipped` 工具缺陷影响，引用时必须用 2026-12-06 修正后的复跑结果，不要复用旧报告原句。

---

## 2. 四周安排

### 第 1 周（12-07 ~ 12-13）：账本归零 + 设备/任务冻结

目标：先把“当前值”钉死，再开始跑链路。

| 天 | 动作 | 产出 |
|---|---|---|
| Day 1 | 读新报告；把旧 `PROGRESS`/`TRUTH`/`GAP` 中的当前值标成历史或改成 12-06 口径 | 一处当前值；旧值有“历史”标记 |
| Day 2 | 检查 45 个未提交文件，按“审计/UI/证据/脚本”分组；不要直接一把 commit | diff 清单；确认哪些是本轮、哪些是上一轮 |
| Day 3 | 跑 `check_core`、`check_governance`、`progress --check`、`check_freshness`、`validate-dashboard` | 5 个 PASS 日志 |
| Day 4 | 真机恢复：`adb devices -l`；解锁、USB 调试、USB 安装、允许 ADB；`adb reconnect offline` | 真机 `device` 或 BLOCKED |
| Day 5 | 冻结 E2E 任务：选一条非交易、确定性、3–6 步的任务；写清前置条件、触发方式、预期结果 | `E2E-RUNBOOK.md` |
| Day 6–7 | 模拟器 baseline：安装当前 APK，确认能导入/启动/进入任务页 | 模拟器截图 + `adb` 记录 |

**退出条件：**

- `check_core` 20/20；
- `check_governance` 23/23；
- `progress/freshness/dashboard` 全 PASS；
- 有一个明确的 E2E 任务和 runbook；
- 真机状态有记录（device 或 BLOCKED），不模糊。

**不要做：**

- 不要为了让 `check_governance` 变绿而改业务代码；
- 不要把 45 个文件直接 commit 成一个“大杂烩”；
- 不要删除旧文档。

---

### 第 2 周（12-14 ~ 12-20）：模拟器全链路

目标：在模拟器上跑出第一条真实 E2E。

| 环节 | 要做的事 | 验收 |
|---|---|---|
| 导入/定义 | 用 `.xtsks` 导入，或最小创建一条任务；保存到 `TaskStorage` | 任务出现在 tasks 页；文件可回读 |
| 触发 | 用 SignalHub 测试入口或本地 ADB 触发；记录 `signal_id` | 触发返回可追踪；日志有记录 |
| 执行 | 启动任务；确认 A11y 服务、引擎、调度器实际执行 | 有步骤日志；不是“已启动”空壳 |
| 记录 | 生成 `runId/traceId`；写入 RunRepository | Run 页出现真实记录 |
| 展示 | Logs 页列出该 run；Run 页显示时间线、步骤、结果 | 截图 + dump；无 SIMULATED 标记 |

**退出条件：**

- 1 个非 SIMULATED E2E 样本；
- `workflow/metrics.json` 的 `real_e2e` 从 0 改为 1（只在样本真实存在后改）；
- `run` 页不再用 fixture 充当真实结果；
- 证据目录：`EVIDENCE/2026-12-14/e2e/`（日期可按实际调整）。

**如果失败：**

- 先判断卡在哪一段：导入、触发、执行、记录、展示；
- 只修这一段，不要顺手扩 UI；
- 把失败样本也写进报告；失败样本不是 0 样本。

---

### 第 3 周（12-21 ~ 12-27）：真机 arm64 + 失败路径

目标：把同一条任务搬到真机；同时证明一条失败/拒绝路径。

| 事项 | 动作 | 验收 |
|---|---|---|
| 真机安装 | `adb install -r app-debug.apk`；失败则查 USB/安装权限/空间 | 安装成功或明确错误 |
| 真机执行 | 同一条任务跑一次；抓截图、dump、logcat | 真机样本或 BLOCKED |
| 失败路径 | 制造一次拒绝：无权限、信号被风控拒绝、或目标页不存在 | 有错误日志/页面，不是静默失败 |
| 证据分级 | 真机=E1；模拟器=E2/E3；fixture=E3 | 报告逐项标注 |

**退出条件：**

- 真机样本，或 3 次尝试后的 `BLOCKED`（含 `adb devices`、安装输出、错误截图）；
- 至少 1 个失败/拒绝路径有日志；
- 不把模拟器结果写成真机。

**停止条件：**

- 真机连续 2 周 offline：停止真机折腾，保留 BLOCKED；模拟器 E2E 继续；
- 真机安装成功但执行失败：先修执行链路，不扩 UI。

---

### 第 4 周（12-28 ~ 2027-01-03）：链路 UI + 收口

目标：把链路的两端做成“可看、可点、可验收”。

二选一，不要两个都硬塞：

**选项 A（推荐）：`AT-1TO1-012` editor 真实树**

- 页面内渲染真实 `FlowSteps` 树；
- 至少支持选中节点、查看参数、编辑一个参数、保存、重开回读；
- 不要求拖拽、不要求 183 applet 全量编辑；
- 验收：截图 + dump + 一次保存往返测试。

**选项 B：`AT-1TO1-013` Run/Logs 真实数据**

- Run 页读真实 `runId`；
- Logs 页行可点进 Run；
- 失败/成功两种状态至少有 1 种；
- 验收：截图 + dump + 真实样本。

**收口：**

- 更新 `workflow/ui-1to1-closeout-tasks.json` 与 `workflow/metrics.json`；
- 更新 `STATE.json`、`HANDOFF.md`；
- 写 30 天复盘：做成了什么、没做成什么、下个月建议；
- 形成一个可复现的 checkpoint commit（按主题，不要大杂烩）。

**退出条件：**

- 第 1–4 周的 5 条验收至少完成 4 条；
- 未完成项有 BLOCKED 或明确 next action；
- 报告与 metrics 不冲突。

---

## 3. 任务卡映射

| 30 天项 | 现有任务 | 说明 |
|---|---|---|
| editor 真实树 | `AT-1TO1-012` | 本月只做最小真实树 + 保存往返 |
| Run/Logs 真实数据 | `AT-1TO1-013` | 与 E2E 绑定，不做全页 1:1 |
| 引擎执行 E2E | `AT-1TO1-018` | 本月主线 |
| SignalHub/LLM 安全 E2E | `AT-1TO1-019` | 只做 SignalHub；LLM 下月 |
| 证据链/快照/导出 | `AT-1TO1-020` | 只做 E2E 证据包，不做全量导出 |
| 14 页六态/三档/横屏 | `AT-1TO1-015/016/017` | 本月明确不做 |
| 10/10 逐页验收 | `AT-1TO1-021` | 本月明确不做 |
| 交付包/标签 | `AT-1TO1-022` | 只做 checkpoint，不做正式发布 |

---

## 4. 本月明确不做

1. **14 页全量 1:1**：0/14 的硬门槛不是 4 周能翻的；继续刷会把 E2E 拖死。
2. **币安/事件合约真实下单**：D01–D03 仍 blocked；没有 arm64 真机校准，不做。
3. **v2 任务包迁移**：v2 manifest 未接；本月不改格式。
4. **`tasker-engine` 纯 JVM 重构（D26）**：架构债，不是本月主线。
5. **新功能/新页面/新主题**：先把已有链路跑通。
6. **多项目并行**：CryptoHub / StockPilot 不做新功能；避免上下文切换。
7. **用模拟器/fixture 冒充真机/E1**：只标 E2/E3。

---

## 5. 停止条件

出现以下任一情况，停止扩张并写阻塞：

- 真机连续 2 周 offline，且 3 次恢复尝试失败；
- E2E 被 D01–D03 卡住，无法用非交易任务绕开；
- 治理修复发现超过 5 处新漂移；
- 1:1 gate 因设计口径冲突失败，需要重做 contract；
- 当前工作树与任务卡冲突，无法安全 commit；
- 需要真实密钥、真实账户、真实资金。

---

## 6. 每周复盘模板

只写 6 行，不写流水账：

```text
本周做成了：
证据在哪：
没做成/卡在哪：
下周 3 件：
当前 hard numbers：治理 __/__；真实 E2E __ 样本；1:1 __/14
是否需要用户拍板：
```

---

## 7. 第一天就做的 5 件事

1. 打开 `REPORT.md`，确认“旧账本不再作为当前值”。
2. 跑 `check_core` + `check_governance` + `progress/freshness/dashboard`，把输出存到 `EVIDENCE/2026-12-07/`。
3. 看 `git status` 的 45 个文件，按主题分组；不要一把 commit。
4. 选一条非交易任务，写 `E2E-RUNBOOK.md`。
5. 试一次真机 `adb devices -l`；如果还是 offline，直接记 BLOCKED，不浪费一天。
