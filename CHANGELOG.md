# Changelog

本项目遵循 [语义化版本](https://semver.org/lang/zh-CN/)。

## [2.2.1] — 2026-12-01

安全与可靠性收口，关闭 17 条债务（D04/D05/D06/D07/D08/D10–D16/D19/D24/D25/D27/D28）。

### 安全
- 执行前确认逐条 `pendingId` 放行；通知/PendingIntent 独立，不再一次确认放行整组（D04）。
- 同组同信号 800ms 幂等，`notifyExecuted` 同步记账（D05）。
- HTTP body ≤64KB，Content-Length 坏值 400、超限 413，UTF-8 字节二次校验（D06）。
- token 改 EncryptedSharedPreferences + 旧明文迁移；HTTP 仅绑定 loopback（D07）。
- 金融包名正则 + 中英文关键词；控件树包 `<UNTRUSTED_SCREEN_DATA>`；动作白名单/目标包/前台漂移校验（D10/D11）。

### 可靠性 / 可观测
- `SignalMetrics`：received/hit/denied/droppedBusy/droppedQueue/duplicate/confirmed/executorDown；`/healthz` 鉴权返回；面板计数卡（D12/D13）。
- A11y 不可用返回 503 `executor_down`（D14）。
- `SignalStateStore` 持久化最近信号；`PendingRecoveryStore` 待确认快照恢复（D24/D25）。
- 标量参数编辑器移除 `TODO()`，改 `RangeEditorDialog.asUnary()`（D19）。
- 日志 TAG 区分 `SignalIngress`；`LlmConfigStore` 抽离；Gradle buildConfig/重复 ktor 清理（D15/D16/D23）。
- 证据迁入 `docs/audit/evidence/`，CI 接入；Debug 包暴露平台页入口供自动化（D20/D22/D27）。

### 测试
- app 91 + engine 14 = 105 唯一 JVM，0 失败；lint 0 error；交叉矩阵 90 条（48 PASS / 42 ENV-BLOCKED / 0 FAIL）。

## [2.1.0-fusion] — 未发布

基于上游 AutoTask `d7e5211` 的二次开发分支。

### 新增

- **信号中心**：内置 HTTP 服务，支持 `POST /signal`、`GET /poll`、`GET /healthz`
  - token 鉴权，令牌未配置时拒绝一切请求
  - 限流：每分组 60 秒 / 30 次
  - 幂等：`signal_id` 在 10 分钟窗口内去重
  - `/poll` 为消费式读取，有界 FIFO（每组上限 32 条，溢出丢最旧）
- **任务分组与订阅**：任务可归属分组，可声明订阅的信号名列表
- **分组风控闸门**：冷却窗口 / 每小时执行预算 / 执行前人工确认
- **LLM 决策层**：截图 + 控件树交模型，返回动作序列执行；敏感界面拦截与审计
- **控件树导出**：`dumpUiTree` applet，把当前界面完整无障碍树写入文件（含类名、文本、contentDescription、viewId、可点击/可编辑态、坐标）
- **硬件动作**：手电筒 / 音量 / 铃声
- **预置任务**：5 个币安事件合约任务（3 个一次性校准任务 + 2 个信号下单任务）

### 修复

- 修复退出应用必崩：`ShizukuServiceController.unbindService` 未判断 binder 存活
- 修复引擎执行轨迹完全不输出：`shared-library` 缺 `debug` 构建变体导致 `BuildConfig.DEBUG` 恒为 false
- 修复无 `If`/`When` 前驱时 `doFlow` 被静默跳过却报成功
- 修复忙碌任务收到信号被丢弃但接口返回 `dispatched:1`
- 修复风控把平台信号名记成 `event#24`
- 修复 `/poll` 从「重复投递」改为消费式后引入的「静默丢单」
- 修复开启「执行前确认」时接口返回 `dispatched:0`，与「未命中任务」无法区分
- 修复未分组任务回退到任意分组信号导致串单
- 修复 LLM 敏感包名单不含币安
- 修复导入任务不校验 checksum
- 修复任务加载失败静默吞掉
- 修复 FGS 类型 `systemExempted` 在 API 34+ 崩溃
- 修复保活服务仅开机启动
- 修复未申请 `POST_NOTIFICATIONS`
- 修复贪婪正则解析信号 JSON

### 变更

- `local.properties` 改为可选，克隆后无需该文件即可构建
- 移除失效的 dProtect 私有 Maven 仓库配置
- 导入文件夹支持下探子目录（限深度 3 / 200 个文件）

### 测试

- 新增 20 个 JVM 单元测试，覆盖信号链路全部纯逻辑
- 新增预置任务结构门禁（7 项不变量）

---

## 上游基线

- 上游项目：[xjunz/AutoTask](https://github.com/xjunz/AutoTask)
- 基线提交：`d7e5211`
