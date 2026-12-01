# 交叉矩阵执行记录（2026-12-01）

## 结果

- 用例：90（`cross-matrix-cases.json`），比 69 条基线新增 21 条 360/420 宽自动用例。
- 结果：**48 PASS / 42 ENV-BLOCKED / 0 FAIL**（`cross-matrix.csv`）。
- 新增 21 条：全部 `ENV-BLOCKED`，原因见下，不伪造 PASS。

## 环境阻塞

当前唯一设备 `emulator-5554`（x86_64，Android 16）上，`com.ln28.platformcore_server_app` 会周期性启动自己的 Test/WatchDog Activity 抢占前台。实测：

1. `adb shell dumpsys activity activities` 显示前台从 `top.xjunz.tasker` 被切到 `com.ln28.platformcore_server_app/.WiegandManagerTestActivity`；
2. 交叉矩阵截图会拍到启动图/其他 App，不能作为页面证据；
3. 临时 `pm disable-user` 后，SignalHub 页可正常绘制（见 `docs/audit/evidence/ui-states/signal-light-390.png`），但每用例启动仍需 14–18s，90 条无法在单轮稳定跑完；测试后已 `pm enable` 恢复。

复验条件：稳定 arm64 真机或未被其他测试 App 抢占的模拟器；`cross-test.ps1` 已改为等待目标 Activity 精确前台，并支持 `-Only`/`-CsvOut` 定向重跑。

## 证据口径

- 历史 48 PASS 保留原证据路径，未把旧结果重写成新结果。
- 新增 21 条不写 `NOT-RUN`，统一写 `ENV-BLOCKED` 并附原因。
- 页面视觉证据以 `docs/audit/evidence/ui-qa/`（54 张）与 `ui-states/` 为准；当前构建的 SignalHub 新计数截图已入 `ui-states/signal-light-390.png`。
