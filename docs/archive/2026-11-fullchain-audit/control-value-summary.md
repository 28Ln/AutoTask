# 控件价值总结

## Top 10 应删除 / 合并 / 改写

| # | 控件 | 现在做什么 | 为什么 |
|---|---|---|---|
| 1 | INBOX「确认 N 条」 | 只 `markSettled`+reload，不执行 | 假执行，最危险：用户以为处理了 |
| 2 | RUN「从失败步重试」 | 跳详情 + 复述文案 | 假动作，不新建运行 |
| 3 | TOOLS 悬浮检视器 | `openPrimary(TASKS)`+toast | 无任何检视能力 |
| 4 | TOOLS 控件树导出 | 同上 | D01 正需要它，它却是空的 |
| 5 | TOOLS 手势录制 | 同上 | 承诺未兑现 |
| 6 | TOOLS 点击自动化 | 同上 | 同上 |
| 7 | SETTINGS 日志保留 | 写 Preferences | 无清理任务读取 |
| 8 | SETTINGS 快照保留 | 写 Preferences | 无读取者 |
| 9 | SETTINGS 动效开关 | 写 Preferences | 无 animator 读取 |
| 10 | SETTINGS 前台服务开关 | 切换即弹回+toast | 纯噪音 |

## Top 10 缺失（Negative Space）

1. **取消运行**（运行中无停止入口）
2. **暂停 / 清空队列**（SignalIngress 队列与待确认队列均无手动清理）
3. **导出日志 / trace**（崩溃与失败无带走路径）
4. **测试通知**（通知通道无法自检）
5. **轮换 token / 查看真实绑定地址**（SIGNAL 页只有复制，不能改绑）
6. **删除撤销**（批量删除二次确认后无 undo）
7. **恢复默认设置**（密度/主题/保留无一键还原）
8. **清除本地数据**（隐私/重置）
9. **确认队列的“本次将执行 N 条”明确清单**（PUSH-01 的修法需要）
10. **进程崩溃后的“上次运行未完成”提示**（D25）

## Top 5 文案误导

1. `autotask_logs_retention_body`：“超出后自动清理最旧记录”——无日志文件、无清理。
2. TOOLS 长驻横幅：“被杀后自动恢复、写入运行记录”——只有 START_STICKY。
3. SIGNAL endpoint：`127.0.0.1` —— 实际 0.0.0.0。
4. TOOLS「重启服务」—— 实际只 `stopService()`，不重启。
5. INBOX“确认/已确认”—— 未提交任何确认。

## Top 5 危险控件（误触后果）

1. `risk_confirm` 通知「放行」→ 整组 ≤10 条不可撤销执行（P0）。
2. TASKS 批量删除 → 删任务文件（有确认，无撤销）。
3. TOOLS 切换回旧版 UI → 全局 feature flag 置 false，无确认。
4. SETTINGS/TEMPLATES import → 覆盖同名任务（冲突默认保留两者，但“覆盖”选项存在）。
5. LLM 测试连接 → 将界面/Key 发往任意 baseUrl（Key 明文、无 TLS 要求）。

## 三控件测试

见 `top-page-defects.md` 末尾表。