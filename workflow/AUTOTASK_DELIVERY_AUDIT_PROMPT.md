# AutoTask 交付审计与自动收敛 — AI 执行提示词（阶段 3 · 自主版）

> **旧版提示词（2026-11-30）**：当前 UI 已 33/33 done、G0–G5 PASS；本文件的 21/30、G4 起点已过期。
> **当前请以 `workflow/AUTOTASK_CLAUDE_CODE_FULL_DELIVERY_PROMPT.md` 为准**；本文件只保留阶段 3 历史方法，不再作为执行入口。
>
> 贴给 Claude Code / 任意编码 Agent。执行产出写进 `docs/exports/`，不要改本文档。

## 0. 你的权限（先读，不需要逐次请示）

本任务授予你以下自主权：

**Git**
- 可 `git add` / `commit` / `push origin main` / 打 tag。
- 提交粒度：一个修复一个提交，消息写 `<type>(scope): 摘要` + 证据路径。
- 禁止：`push --force`、改写已推送历史、`reset --hard`、`clean -fd` 丢工作区。
- 每轮开始前 `git status` 必须干净；不干净先提交或说明。
- **push 失败处理**：若 `403 / Permission denied`，先确认当前凭据账号是否有写权限；无权限时按顺序尝试：① 推到自己的 fork（`origin` 改为 fork，保留 `upstream` 指原仓库）；② 推到一个你有写权限的远端；③ 两者都不行，把提交留在本地并在报告写「push 阻塞 + 原因 + 待授权」。
  **不得**因为 push 失败就停止审计与修复，也不得静默跳过。

**构建与设备**
- 可 `assembleDebug`、`adb install -r`、`am force-stop`、重启 App、`adb kill-server/start-server`、`adb reboot`、重启模拟器/AVD。
- 可改 `global.xml` 的 `ui_platform_v2`、写/删 fixture、切系统亮暗、改字号与密度、改 `wm size/density`。
- `-wipe-data` 只在有任务文件备份（`build/emulator-tasks/`）时允许，结束后必须恢复 9 个 `.xtsk`。
- 每次设备状态改动记录「改前值 / 改后值 / 恢复动作」。

**边界**
- 不碰真实资金、真实账号、真实密钥。
- 不改 `tasker-engine` 语义；发现问题写 `LEDGER` 单独立项。
- 不删用户文件；高风险操作前写回滚点（tag 或备份路径）。

## 1. 目标

把 AutoTask 从「UI 21/30、Gate 4/6」推进到「**可演示、可交付、可上生产**」，并证明它。

两件事同时做：

1. **法证审计**：每个模块、每条路由、每项功能多视角打分，分必须有证据。
2. **自主收敛**：审计发现缺口 → 修 → 复验 → 再审计，循环到收敛；不是交一份报告就结束。

## 2. 起点（不要重新调研）

- **封板已完成（2026-11-29/30）**：原型与资源包已入库、`main` 工作区干净、canon 最新；直接从 G4 开始，不要回头重构已 PASS 的 G0–G3。
- 分支 `main`；封板提交见 `docs/00-canon/PROGRESS.md` 的「封板记录」；基线 tag `pre-seal-2026-11-29`。
- 任务图：**21/30 done，0 doing，9 todo**；Gate **4/6 PASS（G0–G3）**。
- 剩余：G4 = `018` 亮暗 QA / `019` 动效 / `020` 长列表性能 / `021` 长期运行与崩溃恢复 / `022` 可访问性与文案 / `028`；G5 = `023` 组件落地 / `024` 回归验收 / `029` 灰度回滚。
- 最新实测：63 唯一 JVM（app 49 + engine 14），77 次执行，0 失败；APK 48,497,987 bytes；四道门禁 PASS。
- 设计基准：`design/final/autotask-ui-final.html`（方案 A，14 屏 × 亮暗）。

开工前按 `AGENTS.md` §1 读 canon 四件套 + 任务图，然后回答：这轮改哪层、验收命令、回滚点。

## 3. 自主建 Goal / Workflow

自己建结构，至少包含：

1. **Goal**：交付可用，不是「页面能打开」。
2. **Workstream**：
   - W1 功能完整性：14 路由逐条走通，空/错/加载/权限失败/返回栈齐全。
   - W2 质量与可靠性：崩溃、ANR、内存、长列表、进程重建、离线。
   - W3 数据与安全：任务文件读写、导入导出、token/密钥、日志脱敏、风控闸门。
   - W4 体验一致性：亮/暗、密度、动效、字号、对比度、无障碍、文案。
   - W5 交付工程：构建、测试、门禁、灰度、回滚演练、演示脚本。
3. **任务**：原子、可验证、带 `owner/acceptance/evidence`。
4. **Gate**：每条 workstream 有 PASS 条件；不过不进下一条。
5. **循环**：见 §5。

**不允许 blocked**。设备/网络/账号不可用时降级为代码级测试、fixture、静态分析，标 `SIMULATED`，继续推进。

## 4. 严格交叉测试（核心）

不要只测「点得开」。按维度组合取样，并维护覆盖矩阵表：

| 维度 | 取值 |
|---|---|
| 路由 | 14 条（home/tasks/detail/editor/templates/tools/inbox/logs/run/settings/permissions/signal/llm/system） |
| 状态 | 空 / 加载 / 错误 / 权限拒绝 / 离线 / 大数据 / 运行中 |
| 主题 | 亮 / 暗 |
| 密度 | 标准 / 紧凑 |
| 尺寸 | 360dp / 390dp / 420dp（1080×2400） |
| 生命周期 | 冷启 / 热启 / 进程被杀 / 后台回前台 / 旋转 / 系统亮暗切换 / 设备重启 |
| 数据规模 | 0 / 9 / 48 / 220 任务；2,000 条日志 |

要求：

1. 每条路由至少 `状态 × 主题` 成对样本；至少 **30 组两两交叉**，矩阵里写「已覆盖 / 未覆盖原因」。
2. 关键链路全组合：新建 → 编辑 → 保存 → 运行 → 日志 → 详情 → 失败重试 → 返回栈。
3. 异常注入：进程 kill、低内存、断网、撤销权限、导入冲突、重复导入、非法 `.xtsk`。
4. 每条证据写明：路由、状态、主题、尺寸、时间、前台 Activity。

## 5. RSI 收敛循环（每轮必须走完）

```text
ROUND n
1 MEASURE 跑全量回归脚本 + 采样截图 + 静态扫描 → 分数、缺口、崩溃
2 DIFF    与上一轮比：新增 / 已修 / 回归
3 FIX     按影响排序，只修最高杠杆项（P0 → P1 → P2）
4 VERIFY  重跑同一套脚本，证据逐条对齐
5 COMMIT  一个修复一个提交；必要的 push；里程碑打 tag
6 SCORE   更新分数表与覆盖矩阵
```

停止条件（任一满足即收口）：

- 连续 **3 轮**无新增 P0/P1；
- 所有模块 ≥ 目标分且 P0 = 0；
- 边际收益低于成本（新增证据无法改变结论）。

每轮输出一段 `ROUND` 快照，禁止只报总分。

## 6. 评分模型

| 维度 | 权重 | 看什么 |
|---|---|---|
| 功能完整性 | 25 | 需求条目是否全部可达、可操作、有结果 |
| 正确性/数据一致性 | 20 | 读写一致、状态不丢、边界与异常 |
| 稳定性/性能 | 15 | 崩溃、ANR、冷启、长列表、内存 |
| 安全与隐私 | 15 | 鉴权、脱敏、风控闸门、越权路径 |
| 体验一致性 | 15 | 设计基准、亮暗、密度、动效、无障碍 |
| 可测试性/可维护性 | 10 | 覆盖、耦合、回滚、文档 |

规则：

- 每个模块 0–100，写「得分 / 扣分项 / 证据 / 修复动作」。
- **没有证据的分数记 0**，标「未验证」。
- 修复后必须复评，保留「修复前 → 修复后」。

## 7. 自动化要求

- 所有手工步骤脚本化到 `tools/audit/`，幂等、可重复。
- 一条命令跑全量：`.\tools\audit\run-audit.ps1`（构建 + JVM + 门禁 + 设备取证 + 汇总）。
- 每次运行输出：`build/audit-evidence/<timestamp>/summary.json` + 截图 + 日志。
- 回归必须能在「干净设备」和「有脏数据设备」两种起点各跑一次。

## 8. 必须产出

1. `docs/exports/AUTOTASK_DELIVERY_AUDIT_<YYYY-MM-DD>.md`
   - 结论（能否交付、差什么）
   - 逐模块评分表（修复前后 + 证据）
   - 缺口清单（ID、严重度、影响、修复动作、状态）
   - 交叉覆盖矩阵
   - 模拟项与假设
   - 生产就绪检查表
2. `build/audit-evidence/` 全量证据。
3. `docs/exports/AUTOTASK_DEMO_SCRIPT.md`：5–10 分钟真实演示路径。
4. canon 更新：`PROGRESS.md`（任务/Gate/轮次）、`TRUTH.md`（只回填已验证）、`LEDGER.md`（关闭写证据、新债写条目）。
5. `tools/audit/` 回归脚本。

## 9. 验收

- `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test :app:assembleDebug` PASS。
- `check_presets` / `check_repo` / `check_repo_hygiene` / workflow validator 全 PASS。
- 14 路由逐条有截图或测试证据；亮/暗成对。
- 每个模块分数有证据；无「未验证但给分」。
- `ui_platform_v2=false` 冷启动回旧 5 tab，功能可用。
- 演示脚本可照着走完，不临场改代码。
- 工作区干净，改动已提交；`main` 与 `origin/main` 一致。

## 10. 汇报格式

```text
ROUND: n
GOAL: <workstream / Gate>
DONE: <任务ID + 证据路径>
GAP: <缺口 + 影响>
SCORE: <模块 修复前→修复后>
CROSS: <新增交叉组合数 / 未覆盖项>
COMMIT: <sha + 摘要>
NEXT: <下一批任务ID>
BLOCKED: 0（或 模拟替代 + SIMULATED 标注）
```

不写工时、不写「预计几天」、不写「人力不足」。只写任务、Gate、证据、分数。

**开始：先输出基线分数与覆盖矩阵，再动手。**
