# AutoTask 治理索引（Governance Index）

> 采用《AI 多项目统一工程治理标准 V1.0》（`governance_version: 1.0.0`）。
> 本目录只做**索引、审计、差距、计划**；项目事实仍以 `docs/00-canon/` 为唯一权威源。
> 不复制 canon 正文，不新建第二套蓝图/真值/台账/进度。

## 1. 项目身份

| 字段 | 值 |
|---|---|
| project_id | `PRJ-AUTOTASK-001` |
| project_name | AutoTask |
| project_slug | `autotask` |
| project_type | android-automation-platform |
| project_version | `2.1.0-fusion`（versionCode 19） |
| project_root | 仓库根目录 |
| project_entry | `app/src/main/java/top/xjunz/tasker/ui/EntryRouterActivity.kt` |
| governance_version | `1.0.0` |
| 当前状态 | `PARTIAL`：P0 身份/注册、P1 数据/接口/证据契约、P2-01 组件登记、P2-02 图标映射已完成；P2 逐页截图/P3 视觉回归/P4 发布仍开放 |

机器可读身份：`registry/project-manifest.json`。

## 2. 标准文档 → AutoTask 现有文档映射

> 标准允许“已有等效文档优先映射，不机械重复创建”。下表是唯一映射；不要为每个编号新建一份空文档。

| 标准文档 | AutoTask 权威/等效来源 | 状态 | 说明 |
|---|---|---|---|
| 00-START-HERE | `docs/00-canon/INDEX.md` + `AGENTS.md` + `docs/governance/AI-HANDOFF.md` | PASS | 入口、权威顺序、开工顺序、账户迁移交接 |
| 01-PROJECT-BLUEPRINT | `docs/00-canon/BLUEPRINT.md` | PASS | 产品定位、7 层架构、三份契约 |
| 02-AGENTS | `AGENTS.md` + `registry/agent-registry.json` | PARTIAL | 角色已注册；无自动调用运行时 |
| 03-CODEX-AUDIT-TASK | `docs/governance/AUDIT-REPORT.md` + `docs/audit/` | PASS | Phase 0 审计与历史证据 |
| 04-WORKSPACE-BUILD-TASK | `README.md` §构建 + `AGENTS.md` §7.5 | PASS | 构建、测试、门禁命令 |
| 05-MASTER-COORDINATION | `workflow/README.md` + `docs/00-canon/PROGRESS.md` | PASS | 两张任务图、Gate、READY |
| 06-DATA-CONTRACT | `docs/00-canon/BLUEPRINT.md` §8.2 + `docs/governance/schemas/` + `registry/api-registry.json` | PASS | `.xtsk/.xtsks` v2 结构已建并通过 5 个预置任务验证；SignalHub 三接口契约测试 17 例已过；App 读取 `manifest.json` 仍待 P2 |
| 07-VERSION-GOVERNANCE | `docs/00-canon/TRUTH.md` + `docs/RELEASE.md` + git tag | PARTIAL | 有 main/tag；release 未绑定设计版本 |
| 08-AUTOMATION-POLICY | `.github/workflows/android.yml` + `workflow/*.ps1` + `tools/` | PARTIAL | CI 有 JVM/lint/门禁；无视觉回归/备份自动化 |
| 09-BACKUP-CLEANUP-POLICY | `docs/archive/README.md` + git 历史 | FAIL | 无备份/恢复/清理策略文档 |
| 10-ACCEPTANCE-CRITERIA | `AGENTS.md` §4 + `docs/00-canon/TRUTH.md` | PASS | 五条底线 + 一条加固 |
| 11-AGENT-ONBOARDING | `AGENTS.md` §0.2 | PASS | 新 AI 的阅读顺序与停线规则 |
| 12-PROJECT-REGISTRY | `registry/project-manifest.json` | PASS | 本地注册；无全局注册中心 |
| 13-DESIGN-SYSTEM | `design/final/UI_SPEC.md` + `tokens.json` + `manifests/design-tokens.json` | PARTIAL | 29 色×亮暗、9 字阶、12 动效；15 个组件已登记 |
| 14-PROTOTYPE-GOVERNANCE | `design/final/PROTOTYPE_INDEX.md` + `manifests/prototype-manifest.json` | PASS | 唯一原型、14 页、APPROVED |
| 15-ASSET-MANIFEST | `manifests/asset-manifest.json` | PARTIAL | 18 个资产、96 个文件；图标 39/39 已映射；逐项许可仍待补 |
| 16-DESIGN-TO-CODE-MAPPING | `manifests/design-to-code-map.json` | PARTIAL | 14 页→代码/测试；15 个共享组件与 39 个图标已映射 |
| 17-RESPONSIVE-AND-INTERACTION-SPEC | `design/final/UI_SPEC.md` §5/§7/§8 + `UI_STATE_MATRIX.md` | PARTIAL | 360/390/420、六态；14/14 页可切长内容；生产设备截图 5 页 |
| 18-VISUAL-REGRESSION-POLICY | `docs/audit/2026-12-02-prototype-1to1-audit.md` + `docs/audit/evidence/` | FAIL | 只有人工审计，无自动视觉回归 |
| 19-UI-IMPLEMENTATION-TRACKER | `workflow/ui-1to1-closeout-tasks.json` + `docs/exports/AutoTask-progress-2026-12-02.csv` | PARTIAL | 任务图/CSV 有；无 14 页×9 阶段单页追踪 |
| 20-DESIGN-CHANGELOG | git 历史 + `design/final/README.md` | FAIL | 无独立设计变更日志 |

## 3. 机器可读注册表与清单

| 文件 | 内容 | 检查 |
|---|---|---|
| `registry/project-manifest.json` | 项目身份、canon 入口、治理版本；`git.head` 置空（volatile），精确 HEAD 读 `git log -1`，生成锚点见 `task-registry.source_head` | `check_governance.js` |
| `registry/agent-registry.json` | 5 个项目角色：Orchestrator / Foundation / Design / QA / Release | 唯一 ID、职责、权限 |
| `registry/module-registry.json` | 10 个 Gradle 模块 | 路径存在、ID 唯一 |
| `registry/component-registry.json` | 15 个共享 UI 组件 | 代码位置、验收状态 |
| `registry/api-registry.json` | 3 个 SignalHub HTTP 接口 | 方法、路径、请求/响应、错误码 |
| `registry/task-registry.json` | 36 条产品任务快照（2 张图：14 + 22）；`source_head` 置空（volatile），精确 HEAD 读 `git log -1` | 由 `build_registry.js` 生成；计数与两张图一致 |
| `docs/governance/schemas/` | `.xtsk` / `.xtsks` v2 包结构、清单、参数、签名位；SignalHub 三接口契约；证据契约 | `tools/governance/validate_xtsk.js`、`SignalContractTest.kt`、`check_governance.js` |
| `docs/governance/AGENT-INVOCATION.md` + `registry/invocation-log.jsonl` | 每次 Agent 委派的 request/task/caller/target/status/artifacts | `check_governance.js` 的 `agent invocation log` |
| `docs/governance/COMPATIBILITY.md` | `.xtsk/.xtsks` v1/v2 × App 2.1.0-fusion 的读写能力与回滚 | `check_governance.js` 的 `compatibility matrix` |
| `docs/governance/EVIDENCE-CONTRACT.md` + `schemas/evidence.schema.json` | runId/traceId/taskId/signalId 四元组与证据样例 | `check_governance.js` 的 `evidence contract` |
| `manifests/prototype-manifest.json` | 14 页原型：路由、section、截图、状态、分数 | 14/14、唯一 page ID |
| `manifests/asset-manifest.json` | 18 个资产、96 个文件 | 路径存在、SHA-256 匹配 |
| `manifests/design-to-code-map.json` | 14 页→Android 文件/测试 | 14/14、代码路径存在 |
| `manifests/design-tokens.json` | token 指针 + 哈希 + 计数 | 不复制 token 值，只验证权威源 |

## 4. 怎么跑

```powershell
# 重建资产清单与任务快照
node tools/governance/build_registry.js

# 只读治理检查；FAIL 时退出码 1
node tools/governance/check_governance.js

# 任务包契约：现有 5 个预置任务 + v2 自测
node tools/governance/validate_xtsk.js app/src/main/assets/presets.xtsks --self-test

# SignalHub 契约：schema + 生产代码 + 测试
node tools/governance/check_governance.js
.\gradlew.bat :app:testDebugUnitTest --tests "top.xjunz.tasker.task.signal.*"
```

检查输出使用 `PASS / WARNING / FAIL / BLOCKED`。`WARNING` 不阻断，但必须登记；`FAIL` 阻断。

## 5. 当前阶段

| Phase | 状态 | 产物 |
|---|---|---|
| Phase 0 全面审计 | 完成 | `docs/governance/AUDIT-REPORT.md` |
| Phase 1 差距分析 | 完成 | `docs/governance/GAP-ANALYSIS.md` |
| Phase 2 改造计划 | 完成 | `docs/governance/IMPLEMENTATION-PLAN.md` |
| Phase 3 P0 身份/注册/唯一性 | 完成 | 本目录 + `registry/` + `manifests/` + `tools/governance/` |
| Phase 3 P0.5 文档漂移 | 完成 | 6 处漂移已收口；`check_governance` 的 drift 扫描为 PASS |
| Phase 3 P1 Agent/任务/API/数据契约 | 完成（契约层） | P1-01–05 全部落地；runId/traceId 运行接入待 P2/P3 |
| Phase 3 P2 设计系统/原型/素材/映射 | 部分 | 15 个组件、39/39 图标、18 资产/96 文件、14/14 页长内容可切；逐页生产截图仍开放 |
| Phase 3 P3 自动化/UI 追踪/视觉回归 | 未开始 | 计划见 P3 |
| Phase 3 P4 发布/备份/持续治理 | 未开始 | 计划见 P4 |

## 6. 不可违反的边界

- `docs/00-canon/` 四件套仍是唯一事实源；本目录不复制其结论。
- `design/final/autotask-ui-final-v2.html` 仍是唯一原型；不新建第二份 HTML。
- 两张任务图仍是唯一活跃图；不在 `workflow/` 外再建第三张。
- 一个任务一个写入者；共享文件由 Foundation 独占。
- 不允许把“清单已建”写成“实现已完成”；每个状态必须有证据。

## 7. 相关入口

- 审计报告：`docs/governance/AUDIT-REPORT.md`
- 差距分析：`docs/governance/GAP-ANALYSIS.md`
- 改造计划：`docs/governance/IMPLEMENTATION-PLAN.md`
- 旧全量盘点：`docs/audit/2026-12-02-full-inventory.md`
- 1:1 审计：`docs/audit/2026-12-02-prototype-1to1-audit.md`
