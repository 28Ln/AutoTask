# AutoTask 平台版 UI：全量实现方案

> 结论：**可以全量实现，但不应把“全量”做成一个一次性 workflow。**
> 正确做法是 6 个 Gate、3 条并行工程线、30 个可验收任务；每个 Gate 编译/回归通过才允许合流。
> 规模：**30 个任务 / 6 个 Gate**；按 Gate 顺序推进，不做工时估算或日期排期。
> 本文是执行方案；机器可读任务见根 `workflow/ui-1to1-closeout-tasks.json`，编排见根 `workflow/ui-1to1-closeout.yaml`。

---

## 1. 可行性判断

### 可以做的部分

- 4 个一级入口 + 10 个二级/三级页面：全部可用现有 Material3 Views 落地。
- 亮/暗双主题、token、字体、间距、圆角、动效：已有 `tokens.json` 可 1:1 映射。
- 任务库 48 条 → 2,000 条日志的分页/筛选/批量：`RecyclerView + ListAdapter/DiffUtil`，必要时 Paging3。
- 长期运行状态、前台通知、失败重试、崩溃恢复：接现有 service / EventCenter / TaskStorage。
- 高风险逐条确认、撤销、TTL：接现有 confirmation 链路，UI 只做“逐条 + 可撤销”。

### 不能承诺的部分

- 不能保证“一个 workflow 跑完就上线”：Android UI 需要真机/模拟器验证、权限拒绝、进程死亡、控件树变化、TalkBack。
- 不能把 HTML 里的 mock 数据直接当生产数据；全量实现必须接真实仓库/状态。
- 不能顺手改任务引擎、交易风控、`.xtsk` 格式；这些单独立项。
- 不能把现有 5 tab 直接删掉；至少保留一个 release 的 feature flag 回滚。

### 为什么不能一次全量

1. `MainActivity` 当前是 5 tab + `ViewPager2` + 大量导入/分享/服务/编辑逻辑，不是简单换布局。
2. 新 UI 需要“真实任务数据 + 真实运行状态 + 真实确认队列”，mock 只能做视觉验收。
3. 页面之间有共享组件（状态条、任务行、确认卡、底部操作条），必须先在 G1 冻结。
4. 长列表、A11Y、保活、通知、崩溃恢复必须在 G4 单独验证，不能混在页面开发里。

---

## 2. 实施策略

### 2.1 推荐架构：新壳 + Router（旧壳不动）

```
Launcher
  └─ EntryRouterActivity（读 ui_platform_v2）
       ├─ ui_platform_v2 = false → 现有 MainActivity（5 tab，原样）
       └─ ui_platform_v2 = true  → PlatformMainActivity（4 tab，新壳）
```

理由：

- 旧 `MainActivity` 不动，回滚只需关开关；符合“全量改造但可回退”。
- 新壳独立包 `ui/platform/`，页面团队不会在旧 5 tab 代码里互相踩。
- 共享命令先抽成 `TaskCommandController`（导入/导出/分享/启停/删除/运行），新旧壳都调用，避免复制业务逻辑。
- 代价：多一个入口 Activity、少量重复；用 G0 一次性抽取 `TaskCommandController` 抵消。

**不推荐**直接在旧 `MainActivity` 里 `if (platformV2)` 双壳：`initViews`、`binding`、`observeData`、FAB、badge、page 回调全部纠缠，回归面太大。

### 2.2 数据与状态

新增 `ui/platform/data/` 适配层，不改存储格式：

| 接口 | 来源 | 用途 |
|---|---|---|
| `TaskRepository` | `TaskStorage` / `LocalTaskManager` | 列表、分组、启停、删除、导入/导出 |
| `RunRepository` | 现有运行记录 / EventCenter | 日志、单次运行、快照、失败步 |
| `InboxRepository` | 现有确认链路 | 待确认、逐条选择、确认、撤销、TTL |
| `ServiceStatusRepository` | `serviceController` / A11Y 状态 | A11Y/ENGINE/QUEUE/UPTIME |
| `TemplateRepository` | `TaskStorage` + `presets.xtsks` / `examples.xtsks` | 模板包、导入冲突 |
| `SignalRepository` | 现有 SignalHub | endpoint/token/最近信号 |
| `LlmConfigRepository` | `LlmConfigStore` | Provider/Model/Key/隐私边界 |

原则：

- `PlatformUiState` 单一状态源；页面只读 `StateFlow`/`LiveData`，不各自拼数据。
- 任务行开关用 `payload` 更新；搜索/筛选 200ms 防抖。
- 日志/快照使用真实记录；无记录才显示空状态，不拿 mock 填。
- 高风险金额、TTL、撤销窗口来自真实数据；UI 不硬编码。

### 2.3 文件所有权（避免并行冲突）

| 所有者 | 独占文件 |
|---|---|
| Foundation | `MainActivity` 以外的壳、`EntryRouterActivity`、`PlatformMainActivity`、`activity_autotask_shell.xml`、tokens、shared components、menu |
| TaskFlow | `ui/platform/home/`、`tasks/`、`detail/`、`editor/` |
| ServiceFlow | `ui/platform/templates/`、`tools/`、`inbox/`、`logs/`、`run/`、`settings/`、`permissions/`、`signal/`、`llm/`、`system/` |
| Platform | `ui/platform/data/`、`TaskCommandController`、service/notification |
| QA | `androidTest/`、截图脚本、测试数据 |
| Release | feature flag、manifest、rollout 文档 |

冲突规则：

- 一个页面一个 `strings_<feature>.xml`；不要所有人改同一个 `strings.xml`。
- 共享组件（任务行、状态条、确认卡、底部操作条）只能 Foundation 改；页面团队提 PR 请求。
- `app/build.gradle` 只允许 Platform/Foundation 改；依赖变更单独 PR。
- 任何 UI PR 不改 `tasker-engine`；引擎 bug 单独立项。

---

## 3. 六个 Gate

### G0 — 基线、壳架构、数据契约

| 任务 | 产出 |
|---|---|
| `AT-UI-000` | 基线分支、feature flag、构建/测试基线、截图脚本 |
| `AT-UI-001` | IA/路由/术语冻结（复用设计交接） |
| `AT-UI-002` | token / 亮暗资源 / 字体 |
| `AT-UI-025` | Router + PlatformMainActivity + TaskCommandController 抽取 |
| `AT-UI-027` | Repository / PlatformUiState / 真实数据适配 |

**Gate 0 出口**

- `.\gradlew.bat :app:assembleDebug` 通过；42 JVM 用例 0 失败。
- 旧 5 tab 可启动；新壳空页面可启动；开关可来回切。
- 导入/导出/分享/服务启停在新旧壳都可用（同一 controller）。
- `workflow/validate-workflow.ps1` 通过。

### G1 — 壳与设计系统

| 任务 | 产出 |
|---|---|
| `AT-UI-003` | 4 tab 壳、Live Bar、子页头、状态栏 |
| `AT-UI-026` | 路由、返回栈、深链 |
| `AT-UI-017` | 设计规范页 |
| Foundation 组件 | 任务行、确认卡、底部操作条、空/错/加载 |

**Gate 1 出口**

- 390×844 下 4 tab 无横向滚动；360 宽不截断主按钮。
- 亮/暗切换不重启、不闪白；正文对比 ≥4.5:1。
- 旧 5 tab 仍可回滚；新壳无“更多”占位页。

### G2 — 核心任务流

| 任务 | 产出 |
|---|---|
| `AT-UI-004` | 工作台 |
| `AT-UI-005` | 任务库（分组/搜索/分页/批量） |
| `AT-UI-006` | 任务详情 |
| `AT-UI-007` | 流程编辑器 |

**Gate 2 出口**

- 任务可创建/导入/编辑/启停/删除/运行；真实数据，不是 mock。
- 48 条任务首屏 8–14 行；加载更多可用；搜索/筛选无整表闪烁。
- 任务详情 → 编辑器 → 保存/试运行 → 返回栈正确。
- 至少 1 条真实运行记录可进日志。

### G3 — 模板、服务与安全

| 任务 | 产出 |
|---|---|
| `AT-UI-008` | 模板包 + 导入冲突 |
| `AT-UI-009` | 工具/服务卡 |
| `AT-UI-010` | 收件箱逐条确认/撤销 |
| `AT-UI-011` | 运行日志 |
| `AT-UI-012` | 运行详情/快照 |
| `AT-UI-013` | 设置 |
| `AT-UI-014` | 权限与自启动 |
| `AT-UI-015` | SignalHub |
| `AT-UI-016` | LLM 动作 |

**Gate 3 出口**

- 14 个路由全部可达；模板包可导入 `.xtsks`，冲突默认保留两者。
- 收件箱无全选；确认 2 条只执行 2 条；5 秒撤销可用；金额含“不是模拟金额”。
- 运行日志 → 运行详情 → 失败步重试；Trace ID 可复制。
- SignalHub 测试信号不触发真实下单；LLM 只在显式节点发送数据。

### G4 — 硬化

| 任务 | 产出 |
|---|---|
| `AT-UI-018` | 亮/暗 28 张截图 + 对比度 |
| `AT-UI-019` | 动效 + reduced motion |
| `AT-UI-020` | 大数据/长列表性能 |
| `AT-UI-021` | 长期运行/通知/崩溃恢复 |
| `AT-UI-022` | 可访问性/文案 |
| `AT-UI-028` | 单测 + 仪器测试 + 截图回归 |

**Gate 4 出口**

- 2,000 条日志滚动不卡；48 任务首屏 ≤16 行；内存无持续增长。
- 杀进程/断 A11Y/关通知后，恢复路径可读、可操作。
- TalkBack 全流程；字体放大 1.3× 不截断主按钮。
- 系统动画 0.0× 时无 pulse/stagger/页面转场。
- 42 JVM 用例 + 新增 UI 用例 0 失败；`check_presets.js` / `check_repo.js` 全过。

### G5 — 灰度与发布

| 任务 | 产出 |
|---|---|
| `AT-UI-023` | Android starter 资源落地/编译 |
| `AT-UI-024` | 回归/发布候选 |
| `AT-UI-029` | feature flag 灰度/监控/回滚 |

**Gate 5 出口**

- `ui_platform_v2` 开/关都能启动；关闭后 5 tab 原样。
- 灰度 1 天：崩溃率 ≤0.5%、任务误触 ≤3/千次、收件箱确认错误 0。
- 发布说明含 IA 变更、权限变化、回滚步骤。
- 旧 5 tab 至少保留 1 个 release；数据格式不变。

---

## 4. 执行顺序（无人工排期）

- 按 `G0 → G1 → G2 → G3 → G4 → G5` 串行；Gate 未过不进入下一阶段。
- 同一 Gate 内只按 `workflow/ui-1to1-closeout.yaml` 的 `parallel_groups` 并行，最多 2 条工程线。
- 任务粒度以 `acceptance` 和 `verify` 为准；不做工时估算、不做日期排期、不按日期催办。
- G0/G1 先冻结壳与共享组件；G2 起禁止 mock 数据；G4 必须完成性能、长运行、A11Y、截图回归。
- 回滚路径始终保留：`ui_platform_v2=false` → 旧 5 tab。

---

## 5. 验收与测试矩阵

| 类型 | 覆盖 |
|---|---|
| JVM | Repository 映射、过滤/分页、确认状态机、TTL |
| Instrumentation | 4 tab、任务开关、详情→编辑器、收件箱确认/撤销、深链 |
| 截图 | 14 页 × 亮/暗 = 28 张，600×960；基线容差 ≤2% |
| 性能 | 48 任务/2,000 日志滚动 30s；内存峰值；首屏 ≤16 行 |
| 可靠性 | 杀进程、断 A11Y、关通知、服务重启、崩溃恢复 |
| 可访问性 | TalkBack、字体 1.3×、触控 48dp、对比度 |
| 回归 | 42 JVM + `check_presets.js` + `check_repo.js` + 3 个旧 androidTest |

---

## 6. 风险登记

| 风险 | 概率 | 影响 | 缓解 |
|---|---|---|---|
| 新壳抽取命令导致导入/分享回归 | 中 | 高 | G0 先抽 `TaskCommandController`，新旧壳共用；加仪器测试 |
| 页面团队并行改同一 strings/layout | 高 | 中 | 一页一 strings；共享组件 Foundation 独占 |
| mock 数据进生产 | 中 | 高 | G2 起禁 mock；PR 检查 repository 调用 |
| 5→4 tab 用户找不到常驻/单次 | 中 | 中 | 任务库首屏计数筛选 + 首次引导 |
| 长列表卡顿 | 中 | 中 | Paging3 + DiffUtil + payload；G4 压测 |
| 长期运行被系统杀 | 高 | 高 | 前台通知 + 电池引导 + 恢复页；G4 专项 |
| 亮色对比不足 | 中 | 中 | token 双主题；G4 28 张截图 + 对比度 |
| 范围蔓延到引擎 | 中 | 高 | UI PR 禁改 `tasker-engine`；引擎单独立项 |
| feature flag 分支长期不合并 | 中 | 中 | G5 后 1 个 release 内移除旧壳；由发布 Gate 跟踪 |

---

## 7. 启动方式

```powershell
# 1. 校验任务图
& .\workflow\validate-workflow.ps1 `
  -TasksFile .\workflow\ui-platform-v2-tasks.json

# 2. 建集成分支
git switch -c feature/ui-1to1-closeout 1a259bb

# 3. 按 READY 任务开子分支
git switch -c ui/AT-UI-000-baseline
```

每个任务完成后：

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
node .\tools\check_presets.js
node .\tools\check_repo.js
```

PR 描述直接复制 `workflow/ui-1to1-closeout-tasks.json` 的 `acceptance`；Gate 未过不合流。

---

## 8. 最终完成定义

- [ ] 14 个路由全量实现，无占位页；4 个一级入口。
- [ ] 任务/日志/收件箱/服务状态接真实数据；无 mock 行。
- [ ] 亮/暗、密度、动效、系统主题全部可用。
- [ ] 48 任务 / 2,000 日志 / 7 天保留边界有加载/空/错误。
- [ ] 收件箱逐条确认、无全选、5 秒撤销、TTL 正确。
- [ ] 前台通知、崩溃恢复、断 A11Y、关通知都有可读路径。
- [ ] 42 JVM + 新增 UI 用例 + `check_*` 全过。
- [ ] `ui_platform_v2` 可回滚；旧 5 tab 保留 1 个 release。
- [ ] 发布说明、监控、回滚步骤齐全。
