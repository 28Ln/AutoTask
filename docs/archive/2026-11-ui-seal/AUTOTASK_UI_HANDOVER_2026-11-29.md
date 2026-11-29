# AutoTask UI 重构 — 交接说明（2026-11-29）

> 这是本轮的唯一交接入口。事实与状态以 `docs/00-canon/` 为准；本文只做汇总与指路。
> 口径：任务 / Gate / 证据，不写工时、不写排期。

## 1. 一句话现状

UI 全量重构 **12/30 done、0 doing、18 todo、blocked=0**；Gate **3/6 PASS（G0 / G1 / G2）**；G3 READY，下一步从 `AT-UI-008` 模板包开始。

## 2. Gate 与任务

| Gate | 状态 | 任务 | 说明 |
|---|---|---|---|
| G0 基线/架构/数据契约 | PASS | 000 / 001 / 002 / 025 / 027 | feature flag、IA、tokens、命令层、7 个 Repository |
| G1 壳/设计系统 | PASS | 003 / 017 / 026 | 4 tab、Live Bar、14 路由、3 深链、设计规范页 |
| G2 核心任务流 | PASS | 004 / 005 / 006 / 007 | 工作台、任务库（Paging3）、详情、编辑器 |
| G3 模板/服务/风险 | READY | 008–016 | 模板包、工具页、收件箱、日志、运行详情、设置、权限、SignalHub、LLM |
| G4 硬化 | 未开始 | 018–022 / 028 | 主题 QA、动效、长列表、长期运行、无障碍、测试套件 |
| G5 发布 | 未开始 | 023 / 024 / 029 | 组件落地、回归验收、灰度回滚 |

## 3. 本轮实际改动

- `AT-UI-005` Paging3：`androidx.paging:paging-runtime-ktx:3.2.1` + `recyclerview:1.3.2`；任务页改为「固定头 + RecyclerView」，`PagingSource(pageSize=14)` + `PagingDataAdapter`；`>200` 条自动分页，`≤200` 条保留原分组/加载更多。
- `AT-UI-004` / `006` / `007` 收口：running 计时、亮/暗详情、编辑器保存往返（旧 checksum 文件迁移 + 回详情）。
- 文档同步：`PROGRESS.md` / `TRUTH.md` / `INDEX.md` / `AGENTS.md` / `docs/exports/AUTOTASK_UI_G2_STATUS_2026-11-29.md`。

## 4. 证据索引（`build/ui-evidence/`）

**真实（REAL）**

| 文件 | 内容 |
|---|---|
| `g2-005-real9-after-paging.png` | 9 条真实任务 / 2 分组，Paging3 改动后原路径正常 |
| `g2-005-paging-first.png` | 220 条首屏：`220 TASKS · 6 GROUPS`、`已分页加载 28 · 每页 14` |
| `g2-005-paging-scrolled.png` | 滚动后头部不动、列表到 `示例任务 66–96`、`已分页加载 56` |
| `g2-006-detail-light-top.png` / `-light-bottom.png` / `-dark-top.png` | 真实任务详情亮/暗 |
| `g2-007-save-roundtrip-detail.png` | 节点编辑→保存→回详情，更新时间 `11-29 05:27:58` |

**模拟（SIMULATED，debug-only fixture，release 解析为 null）**

| 文件 | 内容 |
|---|---|
| `g2-004-running-A.png` / `-B.png` | running 计时 `00:19 → 00:46` |
| `g2-004-empty.png` / `-idle.png` / `-error.png` / `-error-dark.png` | 空 / IDLE / 错误态亮暗 |
| `g2-005-tasks48.png` / `g2-005-tasks220.png` | 48 / 220 条任务量边界 |

**分页日志**（`adb logcat -s PlatformTasksPaging`）：

```
load page=0 rows=0..14 of 226
load page=1 rows=14..28 of 226
load page=2 rows=28..42 of 226
load page=3 rows=42..56 of 226
```

## 5. 验收命令

```powershell
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test :app:assembleDebug
node tools/check_presets.js app/src/main/assets/presets.xtsks
node tools/check_repo.js
node tools/check_repo_hygiene.js
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-platform-v2-tasks.json
```

最近一次结果：BUILD SUCCESSFUL；51 个唯一 JVM 用例（app 37 + engine 14）0 失败；APK 52,442,874 bytes；四道门禁 + validator 全 PASS。

## 6. 环境与已知限制

- 设备 `emulator-5554`：`cn.ln28.eventcontract` / `testpage` 测试台会反复安装、抢前台；用 `pm disable-user` + `am force-stop` + 短窗口取证。
- `ui_fixture.mode` 开关：`/data/data/top.xjunz.tasker/files/ui_fixture.mode`，取值 `error` / `empty` / `idle` / `running:<epochMs>` / `tasks48` / `tasks220` / `logs2000`；取证后要删掉。
- 任务文件在 `/sdcard/Android/data/top.xjunz.tasker/files/xtsk/`，备份在 `build/emulator-tasks/`。
- 工作区有大量未提交改动与 staged 删除；**禁止** `git reset` / `checkout` / `clean` / `stash`。

## 7. 回滚

`Preferences.uiPlatformV2 = false` → 旧 5 tab `MainActivity` 原样；新壳默认关闭，旧壳完整保留一个 release。
新增依赖只影响任务页分页路径，回滚 UI 开关即可复原。

## 8. 下一步（G3 起）

1. `AT-UI-008` 模板包与导入：PK-01/02/03、事件合约第 3 包高风险、冲突默认保留两者、`.xtsk/.xtsks/文件夹` 导入。
2. `AT-UI-009` 工具与服务卡：UPTIME/QUEUE/TODAY、RUNNING/DEGRADED/STOPPED、6 工具 + 4 服务、重启确认。
3. `AT-UI-013` 平台设置：主题三态、密度、动效即时生效、SAF 导入导出。
4. 其余 G3 任务 010–012、014–016 按任务图顺序推进，全部完成后跑 G3 Gate。

完整执行提示词：`workflow/CLAUDE_CODE_AUTOTASK_UI_100_PROMPT.md`（已同步到 12/30 基线）。
