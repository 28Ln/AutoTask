# AutoTask UI — G2 核心任务流进度报告

> 生成物：由 canon（`docs/00-canon/PROGRESS.md`）派生，不作为事实源。
> 口径：AI-native，只按任务 / Gate / 证据计数；不写工时、不写日期排期。
> 更新时间：2026-11-29（分支 `feature/ui-platform-v2`）

## 1. 结论

- **任务：12/30 done，0 doing，18 todo，0 blocked。**
- **Gate：3/6 PASS（G0、G1、G2）。**
- G2 已完成：`AT-UI-004` 工作台、`AT-UI-005` 任务库（含 Paging3）、`AT-UI-006` 任务详情、`AT-UI-007` 流程编辑器。
- 下一步：G3 READY（`AT-UI-008` / `AT-UI-009` / `AT-UI-013`）。
- 本轮构建 / 51 个唯一 JVM / 四道 node 门禁 / workflow validator 全部 PASS。

## 2. Gate 状态

| Gate | 状态 | 任务 | 证据 |
|---|---|---|---|
| G0 基线/架构/数据契约 | PASS | 000/001/002/025/027 | 见 canon TRUTH.md |
| G1 壳/设计系统 | PASS | 003/017/026 | 见 canon TRUTH.md |
| G2 核心任务流 | **PASS** | 004/005/006/007 | 见 §3 |
| G3 模板/服务/风险 | READY | 008–016 | — |
| G4 硬化 | 未开始 | 018–022/028 | — |
| G5 发布 | 未开始 | 023/024/029 | — |

## 3. G2 任务与证据

### AT-UI-004 工作台 — done

- Hero、4 指标、正在执行、快速开始、收件箱提示、最近运行、平台检查齐全。
- running 计时 `00:19 → 00:46`：`g2-004-running-A.png` / `g2-004-running-B.png`（SIMULATED，debug-only fixture）。
- 亮色 empty / idle / error：`g2-004-empty.png` / `g2-004-idle.png` / `g2-004-error.png`。
- 暗色 error：`g2-004-error-dark.png`。

### AT-UI-006 任务详情 — done

- `renderDetail()` 渲染状态卡、元数据卡、触发方式、执行流程、最近运行、底部操作，数据来自 `PlatformUiState` / `TaskStorage`。
- 亮色首屏/底部：`g2-006-detail-light-top.png` / `g2-006-detail-light-bottom.png`。
- 暗色首屏：`g2-006-detail-dark-top.png`（真实任务 `BN-页面临测(手动)`）。

### AT-UI-007 流程编辑器 — done

- 真实 183 applet 流程弹窗：`g2-007-flow-editor-dialog-light.png` / `g2-007-flow-editor-dialog-dark.png`。
- 节点编辑 `BN_PROBE_OK` → `BN_PROBE_OKX`：`g2-007-editor-changed-dark.png`。
- 保存后返回详情，更新时间变为 `11-29 05:27:58`：`g2-007-save-roundtrip-detail.png`。
- 修复：保存时按旧 checksum 删除旧文件、替换 `TaskStorage` 任务、更新路由回详情；失败不再假报“已保存”。

### AT-UI-005 任务库 — done

- 真实 9 任务 / 2 分组、200ms 搜索防抖、筛选计数、分组折叠二次确认、批量启用/停用/删除与删除二次确认已实机验证：`g2-005-real9-after-paging.png`。
- 48 条 / 6 分组：`g2-005-tasks48.png`；220 条 / 6 分组：`g2-005-tasks220.png`（SIMULATED）。
- **Paging3 已实现**：新增 `androidx.paging:paging-runtime-ktx:3.2.1` 与 `androidx.recyclerview:recyclerview:1.3.2`；任务页改为「固定头 + RecyclerView」，`PagingSource` 每页 14 条、`PagingDataAdapter` 增量提交；`>200` 条自动走 Paging3，`≤200` 条保留原分组/加载更多路径。
- 首屏：`g2-005-paging-first.png` — `220 TASKS · 6 GROUPS`、`已分页加载 28 · 每页 14`。
- 滚动后：`g2-005-paging-scrolled.png` — 头部/搜索/筛选不动，列表到 `示例任务 66–96`，`已分页加载 56`。
- 分页日志：`PlatformTasksPaging: load page=0 rows=0..14 / page=1 14..28 / page=2 28..42 / page=3 42..56 of 226`，证明按页追加、不整表重建。

## 4. 关键命令与结果

| 命令 | 结果 |
|---|---|
| `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test :app:assembleDebug` | **PASS** |
| JVM | 51 个唯一用例（app 37 + engine 14），0 失败 |
| APK | 52,442,874 bytes |
| `node tools/check_presets.js app/src/main/assets/presets.xtsks` | ALL INVARIANTS PASS |
| `node tools/check_repo.js` | ALL CHECKS PASS |
| `node tools/check_repo_hygiene.js` | RESULT: PASS（TRACKED: 792） |
| `.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-platform-v2-tasks.json` | 30 tasks / 0 dup / 0 missing / 无环 |

## 5. REAL 与 SIMULATED

**REAL**
- `g2-006-detail-light-top.png` / `g2-006-detail-light-bottom.png` / `g2-006-detail-dark-top.png`：真实任务详情。
- `g2-007-save-roundtrip-detail.png`：真实节点编辑、真实保存、真实更新时间。
- `g2-005-real9-after-paging.png`：真实 9 任务 / 2 分组。
- `g2-005-paging-first.png` / `g2-005-paging-scrolled.png`：Paging3 真实分页行为 + logcat 页序。
- 构建 / JVM / 门禁输出。

**SIMULATED**
- `g2-004-running-A.png` / `g2-004-running-B.png`：running 计时（debug-only fixture 冻结起始时间）。
- `g2-004-empty.png` / `g2-004-idle.png` / `g2-004-error.png` / `g2-004-error-dark.png`：边界状态。
- `g2-005-tasks48.png` / `g2-005-tasks220.png`：任务量边界；fixture 数据只进 debug 源集，release 解析为 null。

## 6. 风险 / 环境限制（blocked = 0）

1. `emulator-5554` 上的 `cn.ln28.eventcontract` / EventContract 测试台会反复安装、抢前台，甚至 `-wipe-data` 重置后仍复现；本轮通过 `pm disable-user` + 短窗口取证完成关键截图，但长时间连续截图仍不稳定。
2. running 计时是 SIMULATED；无可靠信号触发路径产生真实 running run。
3. Paging3 只在 `>200` 条触发；`≤200` 条仍走原分组渲染，两条路径共用同一套行构建代码。
4. G3–G5 的 18 个任务未开始；G2 已 PASS，G3 READY（`AT-UI-008` / `009` / `013`）。

## 7. 回滚

`Preferences.uiPlatformV2 = false` → 旧 5 tab `MainActivity` 原样；新壳默认关闭，旧壳完整保留。

## 8. 本轮变更文件

- `app/build.gradle`：新增 `androidx.paging:paging-runtime-ktx:3.2.1`、`androidx.recyclerview:recyclerview:1.3.2`。
- `app/src/main/java/top/xjunz/tasker/ui/platform/tasks/PlatformTaskListSection.kt`：固定头 + `listHost`（legacy ScrollView / Paging3 RecyclerView 双通道）、`TaskRow`、`TaskPagingSource`、`TaskPagingAdapter`、`currentScrollY`/`scrollToY`。
- `app/src/main/java/top/xjunz/tasker/ui/platform/PlatformPageFragment.kt`：任务页改为非 ScrollView 根，滚动上报与恢复委托给 section。
- `app/src/main/java/top/xjunz/tasker/ui/platform/PlatformSubpageActivity.kt`：保存后旧 checksum 文件迁移、`TaskStorage` 替换、路由回详情。
- `app/src/main/java/top/xjunz/tasker/ui/platform/data/FlowSteps.kt`：真实 `XTask.flow` 摊平。
- `app/src/main/java/top/xjunz/tasker/ui/platform/DebugStateOverride.kt`、`app/src/debug/.../DebugStateFixtures.kt`：debug-only fixture。
- `app/src/main/java/top/xjunz/tasker/ui/platform/PlatformUiState.kt`、`PlatformWorkbenchSection.kt`、`res/values/strings_autotask.xml`：状态/错误态/分页文案。
- `workflow/ui-platform-v2-tasks.json`、`docs/00-canon/PROGRESS.md`、`TRUTH.md`、`INDEX.md`、`AGENTS.md`：状态同步。

> `DebugStateOverride` 在 release 与默认 debug 中解析为 null，不注入生产数据；fixture 仅 debug 源集，符合“G2 起生产路径无 mock”。
