# G4 几何 + 像素门槛账本（2026-12-08）

> 尺子：`design/final/contract/thresholds.json`；脚本：`tools/ui-ir/g4_eval.py`（纯 stdlib）；机器结果：`g4-state.json`。
> 口径：分母 = 契约锚点 × 声明状态（home/tasks 各 5×5=25）；账本几何一律 2dp，工具 4dp 仅容差；滚动轴裁剪只排轴不排节点；像素校准前 NOT_MEASURED，accepted 恒 false。

## 1. 三对证据逐状态判定

| 证据对 | 路由 / 状态 / fixture | 判定 | 锚点测量 | 非裁剪轴最大偏差 | 状态 pass |
|---|---|---|---:|---:|---|
| gate-home-empty | home / empty / 0-tasks | PARTIAL | 4/10（brand,hero,metrics,empty） | 2dp | true |
| gate-normal | tasks / normal / 48-tasks | CLIPPED_ANCHOR | 6/8（head,search,filters,meta,list,row） | 1dp | true（裁剪轴已排除） |
| gate-empty | tasks / empty / 0-tasks | PARTIAL | 6/8（head,search,filters,meta,list,empty） | 1dp | true |

- home empty 的 notification/running/quick/inbox/recent/checks 在该状态被契约隐藏，无有效几何证据，按口径计入未测量，不剔除分母。
- tasks normal 的 list/row 为滚动裁剪锚点（见 §2）；tasks empty 的 row/footer 按契约隐藏，未测量。
- 状态级 pass 只代表“已测几何在 2dp 内”；G4 页面通过另需全部声明状态有测量 + 覆盖 ≥95%。

## 2. tasks normal 的 row y=-4dp 裁定：CLIPPED（滚动轴排除），不是真超 2dp

**裁定：CLIPPED。** row 是垂直滚动列表内任务行聚合锚点，y/h 属滚动轴；不满足“完全可见且 offset 与原型快照一致”，按口径只排除 y/h 轴，交叉轴 x=0、w=0 仍按 2dp 判定，节点保留计入覆盖，不放宽到 4dp。

依据：

1. `diff-tasks-normal-vs-normal.json` 的 `sections.row.bounds`：delta y=-4、h=-46，`heightChromeDependent=true`；工具 `threshold=4` 且 `mismatch=false`（|−4|≤4）只是工具容差，账本不采用。
2. HTML IR `gate-normal/html-tasks-normal-390.json`：`row.clippedBottom=true`（raw y=358 h=422，底 780 = list 底 283+497），末个 `.taskrow` 触控目标被裁到 h=7；`list.clippedBottom=true`。
3. Android IR `gate-normal/android-tasks-normal-tasks48-390.json`：`row.clippedBottom=true`（raw y=370 h=376，底 746 = list 底 298+448），`meta.clippedNodes=4`，4 个触控目标被裁（task_card h=44、task_more h=30）；list 侧 HTML 裁、Android 容器底判定差异已由 diff OR 进 heightChromeDependent。
4. IR 无 scrollOffset/scrollY 字段证明两侧滚动位置一致，且 HTML 48 原型行与 Android 示例任务 N 内容不同；滚动轴前提不成立，故 y=-4 既不能判为 2dp 违规，也不能按 4dp 放行，只能 CLIPPED。

证据路径：

- `EVIDENCE/2026-12-06/recheck/gate-normal/diff-tasks-normal-vs-normal.json`
- `EVIDENCE/2026-12-06/recheck/gate-normal/html-tasks-normal-390.json`
- `EVIDENCE/2026-12-06/recheck/gate-normal/android-tasks-normal-tasks48-390.json`
- 截图：`EVIDENCE/2026-12-06/recheck/html-vs-android-tasks-normal-390.png`、`html-tasks-normal-390x844-dark.png`；Android 运行时 `EVIDENCE/2026-12-05/task-0004/android-tasks-normal-390x844.png`

## 3. 25 个声明状态跑了几个、缺哪些

- **home：1/25 已测**（empty/0-tasks）；缺 24：normal/loading/error/denied × 5 fixtures（20）+ empty × {1-task,12-tasks,48-tasks,220-tasks}（4）。
- **tasks：2/25 已测**（normal/48-tasks、empty/0-tasks）；缺 23：normal × {0,1,12,220}-tasks（4）+ empty × {1,12,48,220}-tasks（4）+ loading/error/denied × 5（15）。
- 合计 3/50 状态有测量，47 个 NOT_MEASURED；完整逐状态记录见 `g4-state.json` 的 `routes[].states[]`。

## 4. G4 结论：两页均不通过（不得写成全量覆盖）

| 页面 | 状态覆盖 | 锚点-状态覆盖（分母不缩） | 锚点并集诊断（/18） | 非裁剪轴几何 | G4 |
|---|---:|---:|---:|---:|---|
| home | 1/25 | 4/250 = 1.6% | 4/10 = 40.0% | max 2dp | **FAIL** |
| tasks | 2/25 | 12/200 = 6.0% | 7/8 = 87.5% | max 1dp | **FAIL** |
| 全局 | 3/50 | 16/450 = 3.6% | 11/18 = 61.1% | — | **FAIL** |

- 不通过原因：声明状态未跑全（home 1/25、tasks 2/25），且锚点-状态总覆盖 1.6%/6.0% 远低于 95%；非裁剪轴几何本身达标（home 最大 2dp、tasks 最大 1dp）。
- **覆盖率不得写成全量**：分母是契约全部锚点 × 全部声明状态（450 个锚点-状态格），3 对证据只贡献 16 个有效几何格；`11/18=61.1%` 是“已测锚点并集”诊断列，不能替代 `16/450`，更不能把 3 个切片 PASS 写成 home/tasks 整页 G4 通过。

## 5. 像素门槛与自检

- 像素：校准前 `NOT_MEASURED`，不写分数；provisional SSIM 0.97 仅候选排序，`can_produce_accepted=false`，`accepted` 恒为 false。
- 自检：`python tools/ui-ir/g4_eval.py --check` 全 PASS（阈值口径、外部百分比字面量缺席、accepted 全 false、18/50/450 分母数学、16/11 计数）。
- 本轮只新增 `thresholds.json`、`g4_eval.py`、本目录证据；未改 `diff-ir.js`/`extract-*.js`、未改契约锚点、未做 git 写操作、未改 app/。
