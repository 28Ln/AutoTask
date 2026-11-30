# AGENTS.md — AutoTask AI 操作契约

> 仓库根目录的**唯一 AI 规则文件**。不再新增 `agent.md`、`AGENTS copy.md`、`CLAUDE.md` 或按工具拆分的规则副本。
> 本文件只定义“怎么做”；事实、蓝图、债务、进度分别在 `docs/00-canon/`。

## 1. 每次任务开始前

必须按顺序读完：

1. `docs/00-canon/INDEX.md`
2. `docs/00-canon/BLUEPRINT.md`
3. `docs/00-canon/TRUTH.md`
4. `docs/00-canon/LEDGER.md`
5. `docs/00-canon/PROGRESS.md`
6. 当前任务对应的 `workflow/*.yaml` 与 `workflow/*-tasks.json`

然后回答三个问题（写进任务记录，不要凭记忆）：

- 这次只改哪个层/哪个文件集？
- 验收命令是什么？
- 失败时回滚点是什么？

## 2. 唯一事实源

- **不得**新建第二份 `BLUEPRINT.md` / `TRUTH.md` / `LEDGER.md` / `PROGRESS.md`。
- 旧 README、CHANGELOG、`docs/archive/`、`docs/exports/`、`design/` 只能引用；与 canon 冲突以 canon 为准。
- 发现 canon 过期：先改 canon，再改代码；不要反过来。

## 3. 写入边界

| 目录/文件 | 规则 |
|---|---|
| `docs/00-canon/` | 只有对应 keeper 可改；一个任务最多改一份 |
| `workflow/` | 只有 orchestrator 可改；任务 ID 不复用 |
| `app/` | UI/业务；新平台壳进 `ui/platform/`，不直接改旧 5 tab 壳 |
| `tasker-engine/` | 任务引擎；当前是 Android library，禁止 app UI/Service 依赖；UI 任务禁止修改 |
| `shared-library/` | 日志/通用 ktx；改 API 必须全仓编译 |
| `tools/` | 可复现脚本；一次性文件不进 repo |
| `build/` `.gradle/` `.idea/` `.kotlin/` | 生成物，禁止提交 |
| `.claude/` `.agents/` `skills-lock.json` | 本地 AI 工具配置，禁止提交 |

## 4. AI-native 执行规则

- **不做工时估算、不做人工排期**。用 `Gate`、`READY`、`evidence`、`stop-the-line`。
- 一个任务一个写入者；共享文件由 Foundation 独占。
- 任务必须原子：一次只做一件可验证的事；跨模块改动拆任务。
- 任何 UI 改动必须带：亮/暗、空/错/加载、长列表、权限失败、返回栈、截图。
- 从 G2/UI 起禁止 mock 数据进生产路径；HTML 示例只用于视觉基线。
- 不把“顺手修”的引擎 bug 混进 UI PR；单独立项。

### 4.1 进度汇报口径

- **不按人类团队周报汇报**：不写“需要多久”“预计 X 天/周”“本周/下周完成”“人力不足”“排期”等字段；进度不以时间衡量。
- 不把计划、占位、骨架说成“已完成”；没有命令输出、截图或文件行号的项不得标 `done`。
- 每次进度汇报只给五类事实：
  1. **目标与蓝图**：指向 `docs/00-canon/BLUEPRINT.md`、当前 Gate、当前任务图。
  2. **已完成**：任务 ID + 证据。
  3. **未完成**：任务 ID + 具体缺口。
  4. **阻塞**：可复现的阻塞原因与受影响任务。
  5. **总进度**：`done` / `doing` / `todo` / `blocked` 计数、Gate 状态、当前 `READY` 任务。
- 进度单位是**任务、Gate、证据**，不是人日、周或百分比工时。

## 5. 任务完成定义（DoD）

1. 代码/文档改动只落在任务 `owns` 范围。
2. `acceptance` 每一条有证据（命令输出、截图、文件行号）。
3. 构建/单测/门禁通过；失败项写明原因与回滚。
4. `PROGRESS.md` 更新任务状态；`TRUTH.md` 只回填已验证事实；`LEDGER.md` 只在债务变化时更新。
5. 不提交生成物、IDE 配置、本地密钥。

## 6. 常用命令

```powershell
# 构建
.\gradlew.bat :app:assembleDebug

# JVM 测试
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test

# 预置任务门禁
node tools/check_presets.js app/src/main/assets/presets.xtsks

# 仓库门禁
node tools/check_repo.js

# 仓库卫生门禁（本轮新增）
node tools/check_repo_hygiene.js

# 当前工作流
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\repo-hygiene-tasks.json

# UI 任务图（G1 tasks done / gate pending）
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-platform-v2-tasks.json
```

## 7. 当前阶段

- **H3 仓库卫生 / 唯一事实源**：done；`RH-010` / `RH-011` / `RH-013` 已通过。
- **H4 基线**：PASS；构建、`check_*` 全过。JVM 实际 **64 个唯一用例（app 50 + engine 14，0 失败），共 78 次执行**（`:tasker-engine:test` 同时跑 debug/release）；历史 42/49/50/51/63 口径不复用，D08 仍开放。
- **分支**：`main`（2026-11-29 封板，基线 tag `pre-seal-2026-11-29` → `d7e5211`）。每轮改动当轮提交，禁止再累积未入库修复。
- **阶段 3（交付审计）**：执行 `workflow/AUTOTASK_DELIVERY_AUDIT_PROMPT.md`；该任务内已授权自主 commit / push / 重启设备，边界见其 §0。
- **UI 全量重构**：STARTED；G0 / G1 / G2 / G3 均 PASS；G3 的 `AT-UI-008`…`016` 全 done；G4 READY（`AT-UI-018` / `019` / `020` / `021` / `022` / `028` / `030` / `031` / `032`）；`AT-UI-023` 属 G5 不得提前；`ui_platform_v2=false` 时旧 5 tab 完整回滚。
- 当前 G1 状态：`AT-UI-003` / `AT-UI-017` / `AT-UI-026` done（14 路由、3 深链、返回栈、任务卡详情、设计规范六块 token、亮暗截图、`uiMode` 不重建 Activity、BodySmall ≥4.5:1、四道门禁全过）；G0 的 `000/001/002/025/027` 均 done；G1 Gate PASS。
- G2 已 PASS：004 工作台（running `00:19→00:46`、亮/暗错误态）；005 任务库（9 任务真实页 + Paging3：220 条首屏 14、滚动按页追加，`paging-runtime-ktx:3.2.1`）；006 详情（亮/暗真实详情）；007 编辑器（节点编辑→保存→回详情，更新时间 `11-29 05:27:58`）。
- 任何 UI 改动先看 `docs/00-canon/PROGRESS.md` 的 Gate；G2 Gate 未 PASS 时不得进入 G3，任务图 READY 不等于 Gate 已批。

## 8. 停止条件

遇到以下任一情况，停止并写阻塞，不要绕：

- 工作区未提交改动会与当前任务冲突；
- 需要删除/重置不确定来源的文件；
- 需要改 `tasker-engine` 的语义；
- 构建/测试基线失败；
- 需要真实密钥、真实账户、真实资金；
- 任务验收无法用命令或截图证明。

