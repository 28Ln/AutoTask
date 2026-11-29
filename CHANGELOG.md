# Changelog

本项目遵循 [语义化版本](https://semver.org/lang/zh-CN/)。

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
