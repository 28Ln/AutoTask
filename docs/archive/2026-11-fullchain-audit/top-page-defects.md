# 页面缺陷 Top（按严重度）

## P0 / P1（语义错误，会骗用户或让用户做不可逆动作）

1. **INBOX 确认是假执行**（P1，E0）。`commitNow()` 只 `markSettled` + `host.reload()`，不调用任何 `RiskSignalHub.onUserConfirmed`/逐条 confirm。页面文案“本次将执行 N 条 / 5 秒内可撤销”与实践矛盾。证据 `ui/platform/pages/InboxPage.kt:340-353`。
2. **RUN「从失败步重试」是假动作**（P1，E0）。确认后只 `openSubpage(DETAIL)`，不新建运行、不重跑失败步。证据 `ui/platform/pages/RunPage.kt:205-208`。
3. **TOOLS 4 个调试工具是壳**（P1，E0）。悬浮检视器/控件树导出/手势录制/点击自动化统一 `openPrimary(TASKS)` + toast，不执行各自承诺。证据 `ToolsPage.kt:275-286`。
4. **TOOLS “杀手恢复”横幅为假**（P1，E0）。文案“被杀后自动尝试恢复；恢复结果写入运行记录”，实际仅 `START_STICKY`，无记录写入；D25 自述未实现。真机/代码 `StandbyForegroundService.kt:26,67`。
5. **SETTINGS 三处“写了不读”**（P1，E0）：日志保留、快照保留（无清理任务）、动效开关（无 animator 读取）、前台开关（切换后仅 toast“无法单独关闭”）。证据：`grep uiMotionEnabled|logRetentionDays|snapshotRetentionDays` 除 Preferences/SettingsPage 外 0 命中。
6. **LOGS 保留说明不成立**（P1，E0）。页面写“7 天 / 2,000 条自动清理最旧记录”，实际无日志文件、无清理任务；页面本身展示的是 `RunItem`，不是日志。

## P2（误导但不直接损失）

7. **SIGNAL endpoint 文案 vs 绑定**（P2）：显示 `127.0.0.1`，服务 `bind(port)` 全网卡。
8. **HOME SUCCESS 卡**：无运行时显示 `— / 0/0`，语义未说明“尚无运行”。
9. **TEMPLATES PK-02 `0 TASKS`**：微信自动化未内置，卡片仍可点开（无任务时体验需明确）。
10. **EDITOR 保存成功 toast 与失败 toast 文案相邻**（`autotask_editor_saved` vs `save_failed`）：失败路径已不会误报，但成功路径需回读 checksum（E0 未验）。

## 页面级“三控件测试”

| 页面 | 只留 3 个 |
|---|---|
| HOME | 启动服务 / 查看日志 / 指标卡（INBOX） |
| TASKS | 搜索 / 任务行进详情 / 行内启停 |
| TEMPLATES | 全部筛选 / IMPORT / 包卡详情 |
| TOOLS | 启动服务 / 平台服务行 / 设计规范 |

其余控件多为“注意力税”（6 工具中 4 个、设置里 4 个无效开关）或“风险面”（批量删除、回滚旧 UI）。

## 最危险的一屏

`risk_confirm` 通知（见报告 §6）：**一条通知文本 + 一次点按 = 整组 ≤10 条（可含反向）不可撤销执行**。