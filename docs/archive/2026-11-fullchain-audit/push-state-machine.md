# 推送状态机（三通道）

## A. 系统通知 — 风控确认

```
received(risk.SignalHub.postConfirmNotification)
  → authenticated（HTTP 层前置，token）
  → deduplicated（signal_id + TTL）
  → admitted（checkRisk：冷却/预算；DENY→429）
  → queued（queueConfirm：按 group 的 deque，MAX=10，溢出丢最旧）
  → confirmed（点通知「放行」= onUserConfirmed(group)）
  → dispatched（launcher 逐条 invoke）
  → running
  → succeeded/failed（无持久记录）
```

| 转移 | 谁观察 | 日志 | UI | 超时/重复/乱序 |
|---|---|---|---|---|
| received→queued | 无 | **无** | 无 | 同组覆盖：通知 id=group.hashCode，后到覆盖前到 |
| queued→confirmed | NotificationManager | **无** | 通知正文=group+signal（锁屏可见） | **点一次放行整组 ≤10 条**；手动清通知后队列仍在但不可发现 |
| confirmed→running | ResidentTaskScheduler | logcat（TAG 与入口同名） | 无 | 忙碌任务无 WaitFor 则丢弃；`notifyExecuted` 每条形调用 |
| running→succeeded/failed | TaskSnapshot | **无** | 无 | 进程死→全部丢失（D25） |

**缺口**：confirmed 语义是“整组”而非“这一条”；无 confirmed 审计；锁屏未私密。

## B. 信号 HTTP（SignalIngress）

```
received → token? → idempotent? → rate(60s/30) → risk precheck(checkRisk) → onSignal
  → （/poll 投递）或 pendingSignals FIFO(32, 溢出丢最旧)
  → dispatch → admit(逐任务) → ALLOW / DENY / QUEUED_CONFIRM / droppedBusy
  → HTTP 200 {dispatched,status,queued,denied,dropped_busy}
```

- 鉴权：token 空 → 401（无论 head 给什么）；错 → 401。**无 403 区分**。
- 幂等：`signal_id` + 10min TTL；缺省不参与去重（老客户端），重试即重复。
- 容量：`Content-Length` 直接 `CharArray` —— **无 64KB 上限**（PUSH-04）。
- 网络：`InetSocketAddress(port)` 绑 **0.0.0.0**（PUSH-05），明文。
- 观测：`/healthz` 无 token 只回 `{"ok":true}`（已修匿名分组枚举）；有 token 回 groups。
- **假活**：执行器不在 → 200 `no_task`（PUSH-06）。

## C. 崩溃上报

```
crash → (仅旧壳) GlobalCrashHandler → cacheDir/crash/*.txt → CrashReportActivity（可看不可带走）
```
- 新壳/服务/HTTP 线程：无 handler → 系统默认，**无文件**（EXC-01）。
- 无导出/分享/反馈入口（EXC-02 / 缺口）。