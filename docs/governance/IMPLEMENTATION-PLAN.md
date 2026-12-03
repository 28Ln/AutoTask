# AutoTask 治理改造实施计划（Phase 2）

> 标准：`AI 多项目统一工程治理标准 V1.0`
> 项目：`PRJ-AUTOTASK-001`
> 基线：`main` @ `879fef9`，2026-12-02
> 原则：不破坏现有业务；优先复用 canon/design/workflow；一个任务一个写入者；不做工时估算，按 P0–P4 和证据推进。

## 0. 执行状态

| 阶段 | 状态 | 产物 |
|---|---|---|
| Phase 0 审计 | 完成 | `docs/governance/AUDIT-REPORT.md` |
| Phase 1 差距 | 完成 | `docs/governance/GAP-ANALYSIS.md` |
| Phase 2 计划 | 完成 | 本文件 |
| P0 身份/注册/唯一性 | 完成 | `registry/` + `manifests/` + `tools/governance/` |
| P0.5 文档漂移 | 完成 | 6 处修正 |
| P1 数据契约/Agent 调用 | 完成（契约层） | P1-01–05 全部落地；runId/traceId 运行接入待 P2/P3 |
| P2 设计系统/素材/映射 | 部分 | P2-01 组件登记 15 个、P2-02 图标 39/39 完成；逐页截图/许可以及映射粒度待补 |
| P3 自动化/UI 追踪/视觉回归 | 未开始 | 截图 diff、14×9 追踪 |
| P4 发布/备份/持续治理 | 未开始 | release manifest、backup policy |

## 1. P0 · 身份、注册、命名、唯一性（已完成）

| ID | 任务 | 文件 | 验收 | 状态 |
|---|---|---|---|---|
| GOV-P0-01 | 建立项目身份 | `registry/project-manifest.json` | project_id 唯一、canon 入口存在、HEAD 可校验 | done |
| GOV-P0-02 | 建立 Agent 注册 | `registry/agent-registry.json` | 5 个 agent_id/role 唯一、权限明确 | done |
| GOV-P0-03 | 建立模块注册 | `registry/module-registry.json` | 10 个模块路径存在 | done |
| GOV-P0-04 | 建立组件/API 注册 | `registry/component-registry.json`、`registry/api-registry.json` | 组件/API ID 唯一、代码位置存在 | done |
| GOV-P0-05 | 建立任务快照 | `registry/task-registry.json` + `tools/governance/build_registry.js` | 36 条任务、依赖无环、HEAD 记录 | done |
| GOV-P0-06 | 建立原型清单 | `manifests/prototype-manifest.json` | 14 页、14 路由、截图存在 | done |
| GOV-P0-07 | 建立素材清单 | `manifests/asset-manifest.json` + builder | 18 资产/96 文件、SHA-256 匹配 | done |
| GOV-P0-08 | 建立设计到代码映射 | `manifests/design-to-code-map.json` | 14 页、42 代码文件存在 | done |
| GOV-P0-09 | 建立 Token 指针 | `manifests/design-tokens.json` | 单源、哈希、29/29 色、9 字阶、12 动效 | done |
| GOV-P0-10 | 建立治理检查 | `tools/governance/check_governance.js` | 只读检查、FAIL 退出 1 | done |
| GOV-P0-11 | 接入 CI | `.github/workflows/android.yml` | CI 执行治理检查 | done |

**P0 边界**：只新增治理文件与指针；不改业务代码、不改原型、不改引擎语义、不删除分支。

## 2. P0.5 · 文档漂移收口（已完成）

| ID | 任务 | 文件 | 验收 | 优先级 |
|---|---|---|---|---|
| GOV-P0.5-01 | 修 LEDGER D22 | `docs/00-canon/LEDGER.md` | D22 拆成“CI 已关 / 签名仍开”，不再写“无 CI” | done |
| GOV-P0.5-02 | 修 UI_STATE_MATRIX | `design/final/UI_STATE_MATRIX.md` | 骨架列与正文 3/14 一致；“v1 保留”改为“v1 已移除” | done |
| GOV-P0.5-03 | 修 RELEASE bundle | `docs/RELEASE.md` | 删除不存在的 bundle 引用，改标“未入库” | done |
| GOV-P0.5-04 | 修 DEMO Livebar | `docs/DEMO.md` | 5 项改 4 段，移除 UPTIME | done |
| GOV-P0.5-05 | 修 ICON_MAP 声明 | `design/final/ICON_MAP.md` | 标注“当前 4 个导航；39/41 由 AT-1TO1-007 接管” | done |
| GOV-P0.5-06 | 修 canon INDEX 阶段 | `docs/00-canon/INDEX.md` | 当前阶段从 `319d5de` 更新到 `879fef9` | done |

验收命令：

```powershell
node tools/governance/check_governance.js
```

预期：`document drift scan` 从 WARNING 变为 PASS（或只剩已登记 WARNING）。

## 3. P1 · Agent、任务、调用、数据契约

| ID | 任务 | 文件 | 验收 | 优先级 |
|---|---|---|---|---|
| GOV-P1-01 | 任务包 JSON Schema | `docs/governance/schemas/xtsk.schema.json`、`xtsks.schema.json`、`task-package.schema.json` | 必填字段、版本、兼容、参数、签名位；用 5 个 `.xtsk` 验证 | done |
| GOV-P1-02 | SignalHub 契约测试 | `docs/governance/schemas/signal.schema.json` + `SignalContract.kt` + `SignalContractTest.kt` | 3 个 API 的请求/响应/错误码有测试 | done |
| GOV-P1-03 | Agent 调用记录 | `docs/governance/AGENT-INVOCATION.md` + `registry/invocation-log.jsonl` | request_id/task_id/caller/target/status/artifacts 可追踪 | done |
| GOV-P1-04 | 兼容矩阵 | `docs/governance/COMPATIBILITY.md` | `.xtsk` 版本 × app 版本 × 引擎版本；升级/回滚规则 | done |
| GOV-P1-05 | 证据契约统一 ID | `docs/governance/EVIDENCE-CONTRACT.md` + `schemas/evidence.schema.json` + `examples/evidence-sample.json` | runId/traceId/taskId/signalId 四元组定义与示例 | done |

P1-01 验收证据（2026-12-02）：

```powershell
node tools/governance/validate_xtsk.js app/src/main/assets/presets.xtsks --self-test
# [PASS] presets.xtsks — 5 task(s), legacy v1
# [PASS] presets-v2.xtsks — 5 task(s), v2 manifest
# [PASS] single-with-pkg.xtsk — 1 task
# SUMMARY: result PASS
```

负向验证：把 `manifest.files[0].sha256` 改成 64 个 0，校验器退出码 1。

P1-02 验收证据（2026-12-02）：

```powershell
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
# BUILD SUCCESSFUL
# app 108 + engine 14 = 122 唯一用例，0 失败
```

覆盖：`POST /signal` 200 成功/重复、400 坏 JSON/空字段、401 token、413 body 上限、429 限流/风控、503 执行器不可用；`GET /poll` 200 有/无信号、400/401；`GET /healthz` 未授权最小响应/授权分组与计数。`SignalHub` 已改为调用 `SignalContract` 构造响应，测试不是平行实现。

**GOV-P1-03/04/05 验收证据（2026-12-02）：**

```powershell
node tools/governance/check_governance.js
# PASS 23 / WARNING 0 / FAIL 0 / BLOCKED 0
# agent invocation log: 3 records; 3 unique request_id
# compatibility matrix: v1/v2 × App 2.1.0-fusion; v2 manifest read gap recorded
# evidence contract: 4-tuple sample valid; task_id AT-1TO1-005 resolvable
```

P1-03 记录第一条真实委派（P1-01/P1-02）；P1-04 明确 `manifest.json` 尚未被 App 读取；P1-05 的样例是合成的，真实执行链仍 0 样本。

**P1 不碰 UI**；只补契约、测试、记录。任何 `tasker-engine` 语义改动单独立项。

## 4. P2 · 设计系统、正式原型、素材、代码映射

| ID | 任务 | 文件 | 验收 | 优先级 |
|---|---|---|---|---|
| GOV-P2-01 | 组件注册补全 | `registry/component-registry.json` | 覆盖 15 个 sheet/主要 page kit；每个有 props/states/code | P2 |
| GOV-P2-02 | 图标映射补全 | `design/final/ICON_MAP.md` | 39/39 使用点→drawable→使用页；4 个导航逐字节一致；`check_icon_map.js` PASS | P2 |
| GOV-P2-03 | Starter 差异裁决 | `docs/governance/DESIGN-ASSET-DIFF.md` | 5 个差异逐项说明“保留/回写/废弃” | P2 |
| GOV-P2-04 | 设计变更日志 | `design/final/DESIGN-CHANGELOG.md` | CHG ID、old/new、impact、sync status | P2 |
| GOV-P2-05 | 长内容/响应式补齐 | `design/final/autotask-ui-final-v2.html` | long 14/14；360/390/420/横屏证据 | P2 |
| GOV-P2-06 | 设计到代码组件级映射 | `manifests/design-to-code-map.json` | 每个组件→代码→测试→验收 | P2 |

**P2 与 `ui-1to1-closeout` 的 G1/G2 同步**：不另起一套 UI 图；所有 UI 任务仍走原任务图。

**2026-12-03 状态**：GOV-P2-01 完成（15 组件，12 PASS / 3 PARTIAL）；GOV-P2-02 完成（39/39 使用点映射，4 底栏逐字节一致，`check_icon_map.js` PASS）；GOV-P2-05 原型 long 14/14 可切，生产截图仍 0/14；GOV-P2-03/04/06 仍开放。

## 5. P3 · 自动化、UI 追踪、视觉回归

| ID | 任务 | 文件 | 验收 | 优先级 |
|---|---|---|---|---|
| GOV-P3-01 | 14 页×9 阶段追踪 | `docs/governance/UI-IMPLEMENTATION-TRACKER.json` | 每页原型/评审/素材/前端/交互/响应式/视觉/功能/发布 9 状态 | P3 |
| GOV-P3-02 | 截图基线 | `docs/audit/evidence/1to1/` | 14 页 × 6 态 × 3 宽度，命名稳定 | P3 |
| GOV-P3-03 | 视觉 diff 工具 | `tools/visual/compare.js` | 原型/实际截图 diff，输出差异图和阈值 | P3 |
| GOV-P3-04 | CI 视觉回归 | `.github/workflows/visual.yml` | PR 触发；失败附差异图 | P3 |
| GOV-P3-05 | 响应式矩阵 | `docs/audit/responsive-matrix.csv` | 14 页 × 360/390/420/横屏 | P3 |

**P3 的前置**：P2-05 长内容补齐；否则视觉回归会把已知缺口当失败。

## 6. P4 · 发布、备份、持续治理

| ID | 任务 | 文件 | 验收 | 优先级 |
|---|---|---|---|---|
| GOV-P4-01 | Release manifest | `docs/exports/release-manifest.json` | code/design/asset/component/data contract 五个版本绑定 | P4 |
| GOV-P4-02 | 正式签名 | `app/build.gradle` + CI secret | release 不再回退 debug；签名校验 | P4 |
| GOV-P4-03 | 备份/恢复策略 | `docs/governance/BACKUP-RESTORE.md` | 代码/设计/token/素材/注册表；恢复演练记录 | P4 |
| GOV-P4-04 | 治理审计节奏 | `docs/governance/CONTINUOUS-GOVERNANCE.md` | 每次发布/新增页面/改 token 触发检查 | P4 |
| GOV-P4-05 | 例外登记 | `docs/governance/EXCEPTIONS.md` | 例外原因/影响/到期复审 | P4 |

## 7. 风险与回滚

| 风险 | 影响 | 缓解 | 回滚 |
|---|---|---|---|
| 注册表与真实代码漂移 | 检查误报/漏报 | `build_registry.js` 重建 + HEAD 校验 | 删除新增注册表，保留 canon |
| 设计清单把“清单”说成“实现” | 虚报进度 | 所有状态带 `PARTIAL/FAIL` 与证据 | 以 canon 为准 |
| 修文档漂移引入新冲突 | 读者误判 | 一次只改一份，改后跑 `check_repo` | git checkout 单文件 |
| 视觉回归阈值过严 | CI 频繁红 | 先 WARNING，稳定后 FAIL | 降级为报告 |
| 备份策略无法演练 | 交货无恢复 | 先在仓库内做 dry-run | 保留 git 历史 |

## 8. 验收口径

每个任务必须同时满足：

1. 只改 `files` 列出的文件。
2. `acceptance` 每条有命令输出/截图/文件行号。
3. 构建/测试/门禁通过；失败写原因与回滚。
4. 更新 `PROGRESS.md`；事实回填 `TRUTH.md`；债务变化回填 `LEDGER.md`。
5. 不提交生成物、IDE 配置、本地密钥。
6. 不把 `PARTIAL` 写成 `PASS`；不把“清单已建”写成“实现已完成”。

## 9. 下一件

**GOV-P2-01：组件注册补全（已完成 2026-12-03）。** `registry/component-registry.json` 从 8 个扩到 15 个 sheet + 主要 page kit；每个组件有 props/styles/states/responsive/code/usage，证据指向 `design/final/autotask-ui-final-v2.html` 与 Android 实现。`check_governance` 已验证 15 组件 PASS。
