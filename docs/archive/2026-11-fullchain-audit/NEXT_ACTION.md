# NEXT_ACTION

- **动作**：把“执行前确认”改成**一条信号一次确认、一次只放行那一条**，并让收件箱成为唯一确认入口。
- **对象**：
  - `app/src/main/java/top/xjunz/tasker/task/risk/SignalHub.kt`（`PendingExecution` 加 `id`；`queueConfirm` 每条形独立 `notification id`/`PendingIntent`；`onUserConfirmed(signalId)` 只执行该条，删除按 group 整队的路径）
  - `app/src/main/java/top/xjunz/tasker/task/risk/RiskConfirmReceiver.kt`（读 `EXTRA_SIGNAL_ID`，不再 `onUserConfirmed(group)`）
  - `app/src/main/java/top/xjunz/tasker/ui/platform/pages/InboxPage.kt` + `inbox/InboxConfirmController.kt`（`commitNow` 调 `RiskSignalHub.confirm(signalId)`，而不是只 `markSettled`）
- **验收命令**：
  ```powershell
  .\gradlew.bat :app:testDebugUnitTest
  node tools/check_repo.js
  node tools/check_repo_hygiene.js
  ```
- **通过标准**：
  1. 新增 JVM 用例：同组入队 2 条（`UP`、`DOWN`），`confirm(id_up)` 后只调用 1 次 launcher，`pendingConfirmations()` 仍剩 1。
  2. 新增 JVM 用例：`pendingConfirmations` 中两条的 `notificationId` 互不相等（不再 `group.hashCode()`）。
  3. 收件箱 `InboxConfirmController.commit` 的接口改为返回“逐条确认结果”，并有至少 1 条测试证明“未勾选的条目不被执行”。
  4. 设备（可稳定取证时）：发 2 条同组测试信号 → 通知出现 2 条互不覆盖 → 点其中 1 条“放行” → 执行计数 = 1。
- **失败回滚**：本动作只动 `task/risk` + `ui/platform/inbox`，不改 `.xtsk`/引擎；回滚 = `git checkout -- task/risk/SignalHub.kt RiskConfirmReceiver.kt ui/platform/pages/InboxPage.kt`（或还原本轮 patch）。
- **不做的事**：不改 `tasker-engine`；不改 HTTP body 上限 / 绑定地址（单独立项，见下一条）；不改 UI 全局主题；不动 `docs/00-canon/`。

## 紧随其后的两条（各独立立项）

1. **PUSH-04/05**：`signal/SignalHub.kt:250-259` 用 `AppConfig.Signal.MAX_BODY_BYTES` 真正裁剪 `Content-Length`（>64KB → 413）；`bind(InetSocketAddress("127.0.0.1", port))` 或 UI 文案改成真实地址。验收：本地 socket 用例发 70KB → 413；`adb shell netstat` 只 `127.0.0.1`。
2. **EXC-01**：把 `GlobalCrashHandler.init()` 移入 `App.onCreate()`。验收：新壳 kill 前后 `run-as top.xjunz.tasker ls cache/crash` 出现文件。