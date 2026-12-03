# P2 运行/日志持久化证据

## 设备

- 模拟器 `emulator-5554`，x86_64 / Android 16（SDK 36），390×844@160。
- 包 `top.xjunz.tasker`，debug `2.1.0-fusion-debug(19)`。

## 已验证

1. **日志落盘**：`files/logs/autotask-2026-12-03.log` 存在，启动即写 `App.onCreate` 行；内容见 `device-app.log`。
2. **运行记录落盘**：`files/runs/runs.jsonl` 存在；instrumented test 写入一条 `instrumented-run`，见 `runs.jsonl`。
3. **force-stop 后仍可读**：`adb shell am force-stop top.xjunz.tasker` → 重新启动 → `run-as cat files/runs/runs.jsonl` 仍返回同一行（记录不是内存态）。
4. **脱敏**：run log 里的 `Authorization: Bearer secret-token` 变成 `Authorization: *** ***`，没有明文。
5. **诊断包**：Tools → 导出诊断包 → SAF 保存到 Download，`adb pull` 后 zip 可打开；条目见 `diagnostics.zip`（README/meta/config/logs）。
6. **保留策略**：RunStore 单测覆盖 7 天过期、最多 2000 条；FileLogSink instrumented test 覆盖过期文件删除。

## 未证明

- 没有真实 arm64 设备；以上是 x86_64 模拟器证据。
- 没有真实业务任务 E2E：`runs.jsonl` 的样本来自 instrumented test，不是真实点击流程。`real_e2e` 仍为 0。
- 未在低存储/系统杀进程压力下验证轮转；只验证了过期文件删除与单次 append。

## 关键文件

- `RunStore.kt`：JSONL append/load/prune，损坏行跳过。
- `FileLogSink.kt`：logcat 双写、按天文件、7 天/2000 条清理。
- `DiagnosticsExporter.kt`：cache 建 zip → SAF 复制；meta/config/logs/runs/crashes。
- `TaskRunHooks.kt`：engine 完成回调，不引入 app 依赖。
