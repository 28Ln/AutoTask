# 11 段全链路证据（2026-12-01 当前构建）

- 构建：`app-debug.apk`，53,605,239 B，SHA256 `A6D6E26173A52F8B7E668776BE7A5BF29CD925C0A4D676DCEA356CF38FD260C4`
- 设备：`emulator-5554`，`sdk_gphone64_x86_64`，ABI `x86_64`，Android 16；应用 `versionName=2.1.0-fusion-debug`
- 全量 JVM：app 91 + engine 14 = **105 唯一用例，0 失败**（`app/build/test-results/testDebugUnitTest`、`tasker-engine/build/test-results/testDebugUnitTest`）
- 门禁：`check_presets` / `check_repo` / `check_repo_hygiene` 全 PASS
- 交叉矩阵：90 条，**48 PASS / 42 ENV-BLOCKED / 0 FAIL**（`docs/audit/cross-matrix.csv`）；新增 21 条因模拟器被 `com.ln28.platformcore_server_app` 抢占前台，标 ENV-BLOCKED，不伪造 PASS。

## 证据等级口径

- **E1**：JVM 测试/命令输出，证明纯逻辑或 HTTP 边界。
- **E2**：x86_64 模拟器当前构建截图/启动日志，证明页面可达、无崩溃、绑定真实数据。
- **E3**：arm64 真机 + 币安真实页面/测试账户端到端；本轮**没有 arm64 设备**，不得伪造。

## 逐段结论

| 段 | 等级 | 当前证据 | 缺口 |
|---|---|---|---|
| 01 定义/编辑 | E2 | 编辑器页真实截图（`ui-qa` 基线）；`PlatformRouteTest`、`ExpandStateTest` 通过 | 保存→重开→字段一致的 E3 未做；当前构建未逐页重截 |
| 02 导入/导出 | E1/E2 | `TaskImporterTest` 通过；工具页导入/导出入口真实截图（`ui-qa` 基线） | 本轮未重跑 9→13→恢复；无 E3 |
| 03 触发（定时/信号/界面） | E1/E2 | `SignalHttpTest`、`SignalPayloadTest`、`IdempotencyCacheTest` 通过；**当前构建 SignalHub 亮色截图**（含 D12 计数、D07 回环限定） | 未在真机触发真实信号；无 signal_id 实录 |
| 04 调度/风控 | E1 | `GroupSignalGateTest`、`RiskPolicyTest`、`ConfirmQueueTest` 通过 | 真实并发信号压测未做 |
| 05 执行（A11y） | **ENV-BLOCKED** | 模拟器可安装/启动；无 arm64 真机与币安；详情页仅作上下文 | 无法执行真实下单任务；D01/D02/D03 不关闭 |
| 06 人工确认 | E1/E2 | 逐条确认队列测试 4 条通过；收件箱页真实截图（`ui-qa` 基线） | 2 条信号只执行 2 条的设备级 E3 未做 |
| 07 日志/快照 | E2 | 日志页、运行详情页真实截图（`ui-qa` 基线）；`RunLivenessTest` 通过 | 真实运行→失败步重试的 E3 未做 |
| 08 信号服务 | E1 | `SignalHttpTest`（400/413/鉴权/大小）、`SignalMetricsTest`、`SignalCore` 无 Android 依赖 | 真实 `adb reverse` + 外部客户端的 E2 未录 |
| 09 LLM | E1/E2 | `SafetyPolicyTest`、`ActionExecutorTest` 通过；LLM 页真实截图（`ui-qa` 基线） | 无本地 mock server 的端到端记录 |
| 10 发布/回滚 | E2 | `device-cycle` 当前 APK 安装/冷启动 OK，12s 无 FATAL/ANR；首页真实截图（`ui-qa` 基线） | 开/关各 5 次未重跑；旧 5 tab 仅历史证据 |
| 11 证据链 | E2 | 本目录 + `ui-qa` 54 张 + 交叉矩阵 90 条 + `INDEX.md` | PNG 按 `.gitignore` 本地保留，不入库 |

> 结论：本轮把可自动化的链路补到 E1/E2，**没有把 E3 写成已完成**。D01/D02/D03 仍因无 arm64 真机保持开放，最终交付只能“条件可交付”。
