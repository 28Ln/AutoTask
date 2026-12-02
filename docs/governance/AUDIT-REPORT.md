# AutoTask 全面审计报告（Phase 0）

> 标准：`AI 多项目统一工程治理标准 V1.0`
> 项目：`PRJ-AUTOTASK-001`
> 审计日期：2026-12-02
> 代码基线：`main` @ `879fef9f5c92e230bc88acf442906bd65ad8daf0`
> 审计方式：git 工作树 + `docs/00-canon/` 五件套 + 两张活跃任务图 + `design/final/` 原型与资源 + 本轮实际门禁输出。
> 本轮只新增治理目录与注册表，不删除、不重命名、不覆盖任何现有业务/设计源文件。
> **2026-12-03 更新**：G1 共享组件代码已收口（PlatformSheet/FilterRow/ChoiceSheet/Motion/39 图标）；本报告第 9 节的 51%、105 唯一等数字仍是 2026-12-02 基线，当前构建/测试/Gate 以 `TRUTH.md`、`PROGRESS.md` 为准。

## 1. 审计结论

| 维度 | 结论 |
|---|---|
| 项目身份 | 可建立唯一身份；本次分配 `PRJ-AUTOTASK-001` |
| 架构 | 7 层逻辑架构、10 个 Gradle 模块，边界基本清楚 |
| Agent | 5 个项目角色可登记；当前没有项目内自治 Agent 运行时 |
| Skills / MCP | 3 个项目本地 Kotlin Skills、3 个外部锁定 Skill；未发现 MCP 配置 |
| API | 3 个 SignalHub HTTP 接口；有内联契约，缺独立 JSON Schema |
| 数据契约 | `.xtsk/.xtsks` 可导入导出；缺 manifest/版本/兼容/参数 schema/签名 |
| 文档 | canon 唯一；有 6 处内容漂移 |
| 设计系统 | token 与原型完整度较高；组件/图标映射不足 |
| 前端实现 | 14 路由可达；功能均值 86%，状态 51%，1:1 51%，0/14 达标 |
| 自动化 | CI 有 JVM/lint/仓库门禁；无视觉回归、无备份自动化 |
| 版本/发布 | main + tag 可追溯；release 未绑定设计版本，bundle 记录缺失 |
| 运行/测试 | APK 可装；JVM 105 唯一 0 失败；lint 0 error / 607 warning；真实 E2E 0 |
| 安全/备份 | 无 tracked 密钥；release 签名回退 debug；无备份/恢复文档 |

**总判定：`PARTIAL`。** 结构上已经“唯一”，但数据契约、视觉回归、发布绑定、备份与持续治理仍未完成。

## 2. 项目身份

| 字段 | 值 | 证据 |
|---|---|---|
| project_name | AutoTask（Gradle rootProject：自动任务） | `settings.gradle` |
| project_id | `PRJ-AUTOTASK-001` | 本次分配，登记于 `registry/project-manifest.json` |
| project_slug | `autotask` | 仓库目录 |
| project_type | android-automation-platform | `README.md` |
| project_version | `2.1.0-fusion` | `app/build.gradle` versionName |
| versionCode | 19 | `app/build.gradle` |
| applicationId | `top.xjunz.tasker` | `app/build.gradle` |
| project_entry | `EntryRouterActivity.kt` | 默认进旧 `MainActivity`；新壳需开关/深链 |
| project_created_at | 2022-09-22 | 首次提交 `c9b0895` |
| project_updated_at | 2026-12-02 | HEAD 日期 |
| commit count | 166 | `git rev-list --count HEAD` |
| governance_version | 1.0.0 | 本报告 |

身份风险：

- 设计包 README 写“v2.2.0”，app versionName 是 `2.1.0-fusion`；**项目版本与设计版本不是同一个号**。本报告把 `2.1.0-fusion` 作为 project_version，把 `2.2.0` 作为 design_version，二者必须分别记录，不能混写。
- 默认入口是旧 5 tab；新 4 tab 平台壳 `UI_PLATFORM_V2_DEFAULT = false`。身份是“双壳并存”，不是“新壳已默认”。

## 3. 架构与模块

### 3.1 逻辑架构

`BLUEPRINT.md` §2 定义 7 层：

1. Platform Shell：工作台/任务/模板/工具，14 routes。
2. Task Domain：任务定义、分组、触发、编辑、快照、导入导出。
3. Engine：`tasker-engine` applet 树、运行时、序列化。
4. Execution：A11y / Shizuku / UiAutomator 双后端。
5. Signal & Events：HTTP → RiskGate → dispatch。
6. Storage & Portability：`.xtsk/.xtsks`、SAF、模板包、快照。
7. Diagnostics & Config：AppConfig / AppLogger / AppError / 审计。

### 3.2 Gradle 模块

| 模块 | 类型 | 逻辑组 | 职责 | 状态 |
|---|---|---|---|---|
| `app` | Android application | platform | 壳、UI、服务编排 | active |
| `tasker-engine` | Android library | engine | applet 树、运行时、序列化 | active |
| `ui-automator` | Android library | automation | UI 操作原语 | active |
| `coroutine-ui-automator` | Android library | automation | 协程封装 | active |
| `hidden-apis` | Android library | automation | 隐藏 API | active |
| `assists` | Android library | assists | 截图/辅助服务 | active |
| `assists-log` | Android library | assists | 日志辅助 | active |
| `assists-mp` | Android library | assists | 多进程辅助 | active |
| `assists-opcv` | Android library | assists | OpenCV 辅助 | active |
| `shared-library` | Android library | shared | trace/ktx/异常 | active |

依赖说明：`registry/module-registry.json` 记录的是 BLUEPRINT 的逻辑依赖，不是 Gradle 解析图。`tasker-engine` 仍依赖 `appcompat` 与 `:ui-automator`，已登记为待收敛项（`BLUEPRINT.md` §3.3）。

## 4. Agent、Skills、MCP

### 4.1 项目角色

任务图的 owner 字段实际出现：`foundation`、`orchestrator`、`qa`、`release`、`ui`、`design+foundation`、`qa+design`、`runtime`、`service-flow`、`task-flow`。

本次登记 5 个项目角色：

| agent_id | 角色 | 主要职责 | 不负责 |
|---|---|---|---|
| `AGT-AUTOTASK-ORCH-001` | Orchestrator | 任务图、Gate、进度、报告、停线 | 产品代码、设计源、引擎语义 |
| `AGT-AUTOTASK-FOUND-001` | Foundation | 壳、资源、数据层、平台组件 | 设计源、canon、workflow |
| `AGT-AUTOTASK-DESIGN-001` | Design | 原型、token、规范、视觉审计 | 生产 Kotlin、任务状态 |
| `AGT-AUTOTASK-QA-001` | QA | 测试、验收、证据 | 生产功能、设计基线 |
| `AGT-AUTOTASK-REL-001` | Release | CI、APK、tag、发布记录 | 产品功能、canon |

`ui` / `runtime` / `service-flow` / `task-flow` 是工作流标签，不另立 Agent。

### 4.2 Skills

| 类型 | 内容 | 状态 |
|---|---|---|
| 项目本地 `.claude/skills` | `kotlin-coroutines-flows`、`kotlin-patterns`、`kotlin-testing` | 存在，未跟踪 |
| `skills-lock.json` | `code-review`、`limrun-android-emulator`、`limrun-gradle` | 存在，锁定 3 个外部 Skill |
| 系统内置 Skills | 文档/表格/PPT/PDF/浏览器等 | 运行环境提供，不是项目资产 |

### 4.3 MCP

未发现 `.mcp.json`、`.claude/mcp.json`、`.cursor/mcp.json`、`.vscode/mcp.json`。**结论：项目内无 MCP 配置。**

## 5. API 与数据契约

### 5.1 HTTP API

`SignalHub.kt` 提供 3 个接口：

| 方法 | 路径 | 鉴权 | 作用 | 主要响应 |
|---|---|---|---|---|
| POST | `/signal` | `X-Token` | 外部信号入站 | `ok/dispatched/status/queued/denied/dropped_busy/deduped` |
| GET | `/poll` | `X-Token` | 消费式拉取 | `{"signal": ...}` 或 `{"signal":null}` |
| GET | `/healthz` | 可选 token | 健康检查 | 无 token 仅 `{ok:true}`；有 token 返回 groups/metrics |

关键限制：60s/30 次每 group；pending 32/group；幂等 TTL 10 分钟；token 未配置时拒绝外部信号；执行器不可用返回 503。

### 5.2 数据契约

| 契约 | 现状 | 缺口 |
|---|---|---|
| 任务包 `.xtsk/.xtsks` | 可导入/导出，有 checksum 与冲突策略 | 缺 manifest、版本、兼容声明、参数 schema、签名 |
| 执行契约 | 有 busy/overheat、幂等、确认 TTL、待确认恢复 | 未形成用户可理解的统一语义 |
| 证据契约 | 有运行记录、步骤快照、日志、metrics | runId/traceId/taskId/signalId 未统一到任务包 |
| HTTP 契约 | `registry/api-registry.json` 内联 schema | 无独立 JSON Schema 文件、无契约测试 |

## 6. 自动化、CI、备份、安全

### 6.1 现有自动化

| 入口 | 内容 | 状态 |
|---|---|---|
| `.github/workflows/android.yml` | JVM 测试、lint、preset gate、repo gate | 存在；未在远端实跑验证 |
| `workflow/validate-workflow.ps1` | 两张任务图校验 | PASS |
| `tools/progress.js` | 进度机器源 + `--check` | PASS |
| `tools/validate-dashboard.js` | 看板/CSV 一致性 | PASS |
| `tools/check_presets.js` | 5 个 `.xtsk` 不变量 | PASS |
| `tools/check_repo.js` | 密钥/本地路径/引用完整性 | PASS |
| `tools/check_repo_hygiene.js` | 唯一原型/任务图/生成物 | PASS |
| `tools/governance/check_governance.js` | 本次新增治理检查 | 待接入 CI |

### 6.2 缺口

- 无自动视觉回归；1:1 仍靠人工审计。
- 无备份/恢复/清理策略文档。
- release 未强制正式签名，缺签名时回退 debug key（`app/build.gradle`）。
- CI 只在 `main` push/PR 触发；未验证远端运行结果。
- 无定时治理审计。

### 6.3 安全

- `git ls-files` 未发现 `local.properties`、`*.keystore`、`*.jks`、`.env`。
- 根目录存在 `debug.keystore`，但被 `.gitignore` 忽略，未跟踪。
- 风险：release 签名回退 debug；一旦误发，无法证明正式签名。

## 7. 文档系统

### 7.1 结构

| 目录 | 内容 | 状态 |
|---|---|---|
| `docs/00-canon/` | INDEX / BLUEPRINT / TRUTH / LEDGER / PROGRESS | 唯一，PASS |
| `docs/audit/` | 收口验收、1:1 审计、全量盘点、设备验证 | 存在 |
| `docs/exports/` | 进度 CSV、README | 存在 |
| `docs/archive/` | 历史索引 | 只读 |
| `docs/governance/` | 本次新增治理索引/审计/差距/计划 | 新增 |
| `docs/RELEASE.md` / `DEMO.md` / `PROJECT_STATUS.html` | 发布/演示/看板 | 存在，有漂移 |

### 7.2 已确认的漂移（Phase 0 发现；P0.5 已全部收口）

> 以下 7 条是审计时的原始发现，保留作证据。2026-12-02 的 P0.5 已逐条修正；当前以 `node tools/governance/check_governance.js` 的 `document drift scan = PASS` 为准。

1. `LEDGER.md` D22 写“无 CI；仓库无 `.github`”，但 CI 已存在；release 签名回退仍真实。
2. `UI_STATE_MATRIX.md` 正文写“骨架 3/14”，表格“骨架”列全是 ✗。
3. `UI_STATE_MATRIX.md` §6 写“v1 保留为基线”，文件头写“v1 已移除”。
4. `RELEASE.md` 引用 `docs/exports/autotask-delivery-2026-12-01.bundle`，文件不存在。
5. `DEMO.md` 写 Live Bar 五项含 `UPTIME`，实际布局 4 段。
6. `ICON_MAP.md` 只有 4 行导航图标，原型侧 41 个唯一引用、生产侧 7 个 `ic_autotask_*`。
7. `docs/00-canon/INDEX.md` 当前阶段仍以 `319d5de` 收口链描述，HEAD 已是 `879fef9`。

## 8. 设计系统、原型、素材

### 8.1 原型

| 项 | 事实 |
|---|---|
| 唯一原型 | `design/final/autotask-ui-final-v2.html`，191,868 B |
| 页面 | 14/14 section：home/tasks/templates/tools/detail/editor/inbox/logs/run/settings/permissions/signal/llm/system |
| 状态 | normal/empty/loading/error/denied 各 14；long 14/14 = 84/84（2026-12-03 修订） |
| 宽度 | 360/390/420 |
| 横屏 | `orient=land` 14 页；证据 1 张 |
| 弹层 | 15 个 sheet 实例、18 个 option |
| 动效 | 8 个 `@keyframes` |
| 图标 | 48 个 inline symbol；39 个使用点已映射到 `ic_autotask_*`，4 个底栏逐字节一致 |
| 预览 | 28 张（14 页 × 亮/暗） |
| 状态截图 | 22 张，不是 84 组全量 |
| 完整度 | 90% / 9.0 |

### 8.2 Token 与资源

| 资源 | 事实 |
|---|---|
| 颜色 | 亮/暗各 29 个语义色 |
| 字阶 | 9 级：display/h1/h2/h3/body/bodySmall/label/micro/mono |
| 间距/圆角 | 8 个 space key、8 个 radius key |
| 动效 | 12 个 token |
| Android starter | 19 个文件；14 个与 app 逐字节一致，5 个有差异 |
| 图标 | design 39 个、app 39 个 `ic_autotask_*`；4 个底栏逐字节一致 |
| 图片/字体 | 原型无 `<img>`、无 `url()`、无 `@font-face`；使用系统字体 |

### 8.3 资源缺口

- `ICON_MAP.md` 39/39 使用点已映射，4 个底栏逐字节一致；`check_icon_map.js` PASS。
- 5 个 starter 文件与 app 有差异，不能声称“原样搬运”。
- 原型 84/84 状态可切；生产状态证据仍 22/84，long 逐页未验收。
- `home/empty` 已保留 Hero/指标并只替换内容区，2026-12-03 代码审计确认。

## 9. 前端实现

| 维度 | 数值 |
|---|---|
| 路由覆盖 | 14/14 = 100% |
| 页面功能均值 | 86% |
| 页面状态/交互均值 | 51% |
| 1:1 均值 | 51% |
| 10/10 页面 | 0/14 |
| 真实 E2E | 0 样本 |
| 预置任务业务验收 | 0% |
| 三维加权 | 69%（不是交货率） |

关键缺口：

- `PlatformSheet` 仅 1 个使用点；22 处 `MaterialAlertDialogBuilder`。
- `Motion` 仅 `Motion.enabled()` 1 个调用；`itemAnimator = null`。
- 骨架 3/14（tasks/detail/editor）。
- 新壳默认关闭：`UI_PLATFORM_V2_DEFAULT = false`；新装进旧 5 tab。

## 10. Git、版本、发布

| 项 | 值 |
|---|---|
| 当前分支 | `main` |
| HEAD | `879fef9` |
| 远端 | `origin/main` 同点 |
| 本地多余分支 | `master` @ `d7e5211`，local-only，落后 92 |
| 最新 tag | `consolidation-2026-12-02` → `593220e` |
| HEAD 与 tag | HEAD 在 tag 后 5 个提交 |
| 旧 tag | `delivery-2026-12-01`、`v2.2.1-delivery` 等历史 |
| 工作区 | AGENTS/PROGRESS/progress-state + 本次治理文件，未提交 |

发布缺口：

- `RELEASE.md` 的回滚 bundle 不存在。
- release 记录未绑定 design_version / asset_manifest_version / component_registry_version。
- 无正式签名强制。

## 11. 运行与测试

| 项 | 结果 | 证据 |
|---|---|---|
| APK | 118,647,256 B；SHA256 `2739E7F0…6AE71` | `app/build/outputs/apk/debug/app-debug.apk` |
| ABI | arm64-v8a + x86_64 | APK 信息 |
| JVM | app 91 + engine 14 = 105 唯一，0 失败、0 跳过 | test-results XML |
| lint | 0 errors / 607 warnings | 2026-12-02 验收记录 |
| assembleDebug | PASS | 2026-12-02 验收记录 |
| 真实 E2E | 0 样本 | 无法用截图或 run 记录证明 |
| arm64 真机 | 缺 | D01/D02/D03 阻塞 |

## 12. 无法验证 / 不可声称

| 项 | 原因 | 状态 |
|---|---|---|
| 干净机器按 README 启动 | 未复验 | UNVERIFIED |
| 远端 CI 实跑 | 未取到远端运行记录 | UNVERIFIED |
| 真实任务执行/触发/证据链 | 0 真实 run | NOT_STARTED |
| 14 页 1:1 10/10 | 0/14 | FAIL |
| 事件合约真机链路 | 缺 arm64 + 币安账号 | BLOCKED |
| 设计资源许可 | 未逐项核对 | PARTIAL |
| 备份可恢复 | 无备份/恢复记录 | FAIL |

## 13. 审计后的动作

本次已完成 P0 的首批落地：

- 项目/Agent/模块/组件/API/任务注册表。
- 原型/资产/设计到代码/Token 清单。
- `tools/governance/check_governance.js` 可执行检查。
- `tools/governance/build_registry.js` 可重建任务/资产快照。

未做（不在 Phase 0 范围）：

- 不删除 `master`。
- 不改变 `UI_PLATFORM_V2_DEFAULT`。
- 不重写原型。
- 不修 6 处文档漂移（列入 P0.5 / P1）。
- 不引入新依赖。

审计结论：**可以进入 Phase 1 差距分析与 Phase 2 计划；当前只能按 `PARTIAL` 交付，不能按“能生产”交付。**
