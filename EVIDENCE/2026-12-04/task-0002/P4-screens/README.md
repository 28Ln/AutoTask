# P4 390×844 平台截图

- 设备：`emulator-5554`，x86_64 / Android 16（SDK 36），`wm size 390x844`，`wm density 160`，`font_scale 1.0`。
- App：`top.xjunz.tasker`，`2.1.0-fusion-debug (19)`。
- 主题：暗色（`theme=dark`）。
- 采集：`capture.py` 用 `uiautomator dump` + `input tap`，不写死业务坐标；截图后写同名 JSON 元数据。

## 14 个路由

| 路由 | 文件 | 状态 |
|---|---|---|
| home | `screens/home-normal-390x844-dark.png` | normal |
| tasks | `screens/tasks-normal-390x844-dark.png` | normal（含 1 个真实任务 `P4CheckTask`） |
| templates | `screens/templates-normal-390x844-dark.png` | normal |
| tools | `screens/tools-normal-390x844-dark.png` | normal |
| detail | `screens/detail-normal-390x844-dark.png` | normal（真实任务详情） |
| editor | `screens/editor-normal-390x844-dark.png` | normal（新建任务表单） |
| inbox | `screens/inbox-normal-390x844-dark.png` | normal |
| logs | `screens/logs-normal-390x844-dark.png` | normal（空运行史） |
| run | `screens/run-sim-running-390x844-dark.png` | **SIMULATED**：`running` fixture，无真实引擎运行 |
| settings | `screens/settings-normal-390x844-dark.png` | normal |
| permissions | `screens/permissions-normal-390x844-dark.png` | normal |
| signal | `screens/signal-normal-390x844-dark.png` | normal |
| llm | `screens/llm-normal-390x844-dark.png` | normal |
| system | `screens/system-normal-390x844-dark.png` | normal（设计规范） |

**结论：13 张 normal + 1 张 SIMULATED；没有把 fixture 当真实运行。** `run` 的 normal 需要真实引擎执行一次任务，本轮没有做，因此 14/14 normal 不成立。

## 关键 fixture 态（全部标 SIMULATED）

| mode | 文件 | 证明 |
|---|---|---|
| `tasks48` | `screens/tasks-sim-tasks48-390x844-dark.png` | 48 任务 / 6 分组，列表首屏 |
| `tasks220` | `screens/tasks-sim-tasks220-390x844-dark.png` | 220 任务边界 |
| `logs2000` | `screens/logs-sim-logs2000-390x844-dark.png` | 2000 条运行记录，首屏 14 条 + 加载更多 |
| `running:<epochMs>` | `screens/home-sim-running-390x844-dark.png`、`screens/logs-sim-running-390x844-dark.png`、`screens/run-sim-running-390x844-dark.png` | 运行中卡片、Logs 行、Run 详情时间线 |

每个 JSON 的 `fixture=true`、`fixtureMode` 非空；文件名 `-sim-`。

## 未证明

- 没有 arm64 真机，以上全部来自 x86_64 模拟器。
- `run` normal 缺失；`runs.jsonl` 的跨进程样本来自 instrumented test，不是真实点击 E2E。
- `permissions` 页的无障碍仍是未开启；截图证明页面可打开，不证明权限已授予。
