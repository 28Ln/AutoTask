# Tech Debt — AutoTask 阶段 3 审计台账

> 来源：`docs/00-canon/LEDGER.md`（canon，权威）+ 本阶段交叉测试/五视角审计新发现。
> 规则：先修 P0 再 P1。修了必须重跑并在此更新证据；无证据不标「已修复」。
> 等级：P0 = 错误执行/资金损失/崩溃/数据损坏；P1 = 关键路径中断或无验证；P2 = 维护/体验；P3 = 打磨。
> 证据等级：E1 代码静态 / E2 自动测试 / E3 真机截图日志。

## P0（先修）

| ID | 债务 | 证据 | 修法 | 状态 |
|---|---|---|---|---|
| TD-P0-01 | 预置任务页面锚点/按钮选择器未在币安真机校准 | `LEDGER D01`；`tools/build_presets.js:7-11` | arm64 真机导出控件树，按实际节点重写 4 个选择器 + check_presets | 未关闭（阻塞于真机 arm64，模拟器 x86_64 装不上币安）|
| TD-P0-02 | 金额「5U」用 ACTION_SET_TEXT，未验币安自定义数字键盘 | `LEDGER D02`；`tools/build_presets.js:11,240,260` | 按控件树改数字键点击序列或写入后回读校验 | 未关闭 |
| TD-P0-03 | 一次确认放行整组队列（≤10），通知被后到信号覆盖 | `LEDGER D04`；`task/risk/SignalHub.kt:45,188-199,203-217,232-238,255` | 每条信号独立 notification id/PendingIntent，确认只放行对应那条 | 未关闭 |

## P1（关键路径 / 无验证）

| ID | 债务 | 证据 | 修法 | 状态 |
|---|---|---|---|---|
| TD-P1-01 | 无一次真机端到端 E3 证据（币安 arm64-only 装不上模拟器）| `LEDGER D03` | 真机验收脚本：打开→导树→校准→5U 模拟单→记录余额/订单号 | 未关闭（环境受限，降级 E1/E2）|
| TD-P1-02 | 同组多任务订阅同一信号启动多次；冷却计数在 launch 内 | `LEDGER D05`；`task/runtime/ResidentTaskScheduler.kt:125-148` | 按 (group,signal) 聚合只发一次；幂等键 | 未关闭 |
| TD-P1-03 | HTTP 请求体无大小上限，按 Content-Length 分配 | `LEDGER D06`；`task/signal/SignalHub.kt:244,249-257` | 限 body ≤64KB，超限 413 | 未关闭（可用 E2 本地 socket 覆盖）|
| TD-P1-04 | token 明文存 SharedPreferences；HTTP 明文、绑定全网卡 | `LEDGER D07`；`Preferences.kt:60`；`task/signal/SignalHub.kt:153-157` | EncryptedSharedPreferences + TLS 或仅 127.0.0.1 | 未关闭 |
| TD-P1-05 | 关键接线零覆盖：risk admit / HTTP 解析 / LLM SafetyPolicy / UI / 调度 | `LEDGER D08`；app+engine 63 唯一 JVM，0 失败 | 补 admit 三态、HTTP 解析/大小限制、SafetyPolicy 三组测试 | 未关闭（本阶段优先补 E2）|
| TD-P1-06 | 敏感界面判定是包名白名单（仅币安），关键词 6 条 | `LEDGER D10`；`task/llm/SafetyPolicy.kt:25-48` | 金融类包名正则 + 金额/订单关键词 + 默认拒绝 | 未关闭 |
| TD-P1-07 | 间接提示注入无防线（控件树原文进 system prompt）| `LEDGER D11`；`task/applet/option/registry/LLMActionRegistry.kt:79-96`；`task/llm/ActionExecutor.kt:64-99` | 界面文本包进不可执行数据块 + 动作白名单 + 包名校验 | 未关闭 |
| TD-P1-08 | 无聚合指标/查询界面；信号记录仅内存 100 条 | `LEDGER D12`；`task/risk/SignalHub.kt:89-121` | 内存计数器 received/hit/denied/dropped/confirmed + 面板展示 | 未关闭 |
| TD-P1-09 | /poll 队列每组 32 条溢出丢最旧，静默 | `LEDGER D13`；`task/signal/SignalCore.kt:34-49` | 溢出返回 429/告警或持久化队列 | 未关闭 |
| TD-P1-10 | 保活服务与无障碍无生命周期联动（「假活」）| `LEDGER D14`；`StandbyForegroundService.kt` 无 A11y 引用 | dispatch 前查 A11y 连接，返回 503 executor_down | 未关闭 |

## P2（维护 / 体验）

见 `LEDGER.md` D15–D26（SignalHub 同名、LlmConfigStore 职责、checkRisk 双跑、引擎过热阈值、参数编辑器 TODO() 崩溃、Hub 底栏触顶、版本文档不一致、无 CI、Gradle 9 兼容、lastSignalByGroup 不持久、待机恢复队列缺失、engine 非纯 JVM）。

高风险 P0 候选（本阶段新发现，需代码复核确认）：
- `TD-P2-19`（= D19）参数编辑器非集合分支 `TODO()` → `NotImplementedError` 崩溃：`ui/task/selector/argument/ArgumentsEditorDialog.kt:141,223-229`。若可达则升 P1/P0。**已修复（2026-11-30）**：标量整数分支改用 `RangeEditorDialog().asUnary()` 单值编辑器写回单个 Int；`TODO()` 清除。验证：`:app:compileDebugKotlin` BUILD SUCCESSFUL（无 TODO 告警）、`rsi.ps1 -Round 3` build/test/lint 全 PASS。证据：`docs/audit/evidence/round-3/`。

## 状态汇总

- P0：3（均阻塞于币安真机 arm64，模拟器无法装币安；本阶段用 E1/E2 降级覆盖，真机项标注待授权）
- P1：10（其中 TD-P1-05 可在本阶段用 E2 直接推进）
- 关闭：见 `LEDGER.md` §3 已关闭 13 条（本轮不重复）

> 更新时机：每轮 RSI 修复一个缺陷后，在此把对应行「状态」改为「已修复（命令/证据）」，并在 `docs/audit/REPORT.md` 记修复前后。
