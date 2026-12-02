# AutoTask 全量盘点（2026-12-02）

> 盘点口径：git 工作树 + `docs/00-canon/` 五件套 + 两张活跃任务图 + `design/final/` 原型与资源 + 本轮实际门禁输出。
> 只写能复核的事实；历史评分只作基线，不当当前结论。
> 本轮实际重跑 Gradle 构建、JVM、lint 与 node / PowerShell 门禁；数字以本节命令输出为准。

## 0. 结论摘要

| 问题 | 结论 |
|---|---|
| 分支/主线 | `main` = `origin/main`（精确 HEAD 以 `git log -1` 为准）；旧本地 `master` 已确认是 `main` 祖先并删除；远端只有 `origin/main`。 |
| Canon 唯一性 | **结构 PASS**：`BLUEPRINT / TRUTH / LEDGER / PROGRESS` 各 1 份，均在 `docs/00-canon/`；没有第二套。 |
| 原型唯一性 | **PASS**：`design/final/autotask-ui-final-v2.html` 是唯一原型；没有 v1、A/B/C 变体、设计 zip。 |
| 活跃任务图 | 2 张，设计如此：`repo-consolidation` 14 条 + `ui-1to1-closeout` 22 条；没有第三张。 |
| 主线进度 | 仓库收口 **13/14 done、1 doing（C5 最终收敛）**；UI 1:1 **3/22 done（13.6%）、1 doing、18 todo**；G0 PASS、G1 DOING、G2–G5 TODO。 |
| 原型完整度 | **90% / 9.0**：14/14 路由、72/84 状态、3 档宽度、横屏、15 个 sheet、8 个 keyframes、48 个 symbol；缺口是 long 只覆盖 2/14、状态截图只有 22/84。 |
| 功能完整度 | 页面功能均值 **86%**；页面状态/交互均值 **51%**；1:1 均值 **51%**，**0/14 页达到 10/10**；真实 E2E **0 样本**。 |
| 仓库卫生 | **10/10**：`check_repo_hygiene` / `check_repo` PASS，TRACKED 1197，根目录 11 个受控入口，无 tracked 生成物/IDE/密钥；旧 30 任务计划与 UI v2 发布说明已归档。 |
| 文档 | **9/10**：结构唯一；P0.5/P1/C5 的 6 处漂移已收口；扣分在历史审计叙事仍多、旧设备脚本未删。 |
| 脚本/测试 | **9/10**：门禁全 PASS；JVM 122 唯一 0 失败；lint 0 error / 607 warning；扣分在真实 E2E 0、androidTest 未跑、CI 未远端实跑。 |
| 能生产 | **0/5 条底线完成**：3 条一半、1 条没开始、1 条卡住（arm64 真机）。 |
| 可交付 | 可安装/可演示的 debug 包 + 收口后的仓库；不可交付“能生产”的任务包、真实执行链、14 页 1:1。 |

## 1. 分支、主线、标签

| 项 | 当前值 | 判定 |
|---|---|---|
| 当前分支 | `main` | 唯一主线 |
| HEAD | 以 `git log -1` 为准 | 当前 |
| 远端 | `origin` = `ssh://git@ssh.github.com:443/28Ln/AutoTask.git` | 唯一远端 |
| `origin/main` | 以 `git ls-remote origin refs/heads/main` 为准 | 推送后与本地同步 |
| 本地 `master` | 原 `d7e5211`，已确认是 `main` 祖先并删除 | **已收口，不再保留** |
| 最新收口 tag | `consolidation-2026-12-02` → `593220e` | 历史交付点；当前 HEAD 在其后 |
| 旧交付 tag | `delivery-2026-12-01` / `v2.2.1-delivery` | 只作历史，不当当前口径 |
| 工作区 | 本轮 55 项收敛改动；提交后应干净 | 收敛提交，入库 |

说明：

- `master` 是封板前基线（`d7e5211`），已确认完全被 `main` 包含；本地已删除，远端没有同名分支。
- `consolidation-2026-12-02` 不是 HEAD；看“当前 HEAD”只认 `git log -1`。

## 2. Canon 唯一性与一致性

### 2.1 结构检查

| 检查 | 结果 | 证据 |
|---|---|---|
| `BLUEPRINT.md` 唯一 | PASS | `git ls-files` 只有 `docs/00-canon/BLUEPRINT.md` |
| `TRUTH.md` 唯一 | PASS | 只有 `docs/00-canon/TRUTH.md` |
| `LEDGER.md` 唯一 | PASS | 只有 `docs/00-canon/LEDGER.md` |
| `PROGRESS.md` 唯一 | PASS | 只有 `docs/00-canon/PROGRESS.md` |
| 根目录唯一 AI 规则 | PASS | 只有 `AGENTS.md`；无 `agent.md` / `AGENTS copy.md` |
| 原型唯一 | PASS | 只有 `design/final/autotask-ui-final-v2.html` |
| 活跃任务图唯一 | PASS | 只有 `repo-consolidation` + `ui-1to1-closeout` |
| 看板与机器源一致 | PASS | `node tools/validate-dashboard.js`：12 metrics / 21 CSV rows / 14 page rows |
| 进度锚点 | 本轮已刷新 | `PROGRESS.md` 自动块指向当前 `git log -1` 与 `workflow/progress-state.json` |

### 2.2 内容漂移（本轮已收口）

| # | 位置 | 原漂移 | 处理 |
|---|---|---|---|
| 1 | `docs/00-canon/LEDGER.md` D22 | 写“无 CI” | 已改“CI 已关 / 签名仍开” |
| 2 | `design/final/UI_STATE_MATRIX.md` §3 | 表头 3/14，骨架列全 ✗ | 已统一为 3/14 |
| 3 | `design/final/UI_STATE_MATRIX.md` §6 | 写“v1 保留” | 已改“v1 已移除，历史在 git” |
| 4 | `docs/RELEASE.md` §1 | 引用不存在的 bundle | 已改为“不预置，现场生成” |
| 5 | `docs/DEMO.md` §1 | Live Bar 五项 | 已改四段 |
| 6 | `design/final/ICON_MAP.md` | 只登记 4 个导航图标 | 已标 4 个已知 + 39/41 由 `AT-1TO1-007` 接管 |
| 7 | `docs/00-canon/TRUTH.md` §4/§5 | 历史记录里的旧文件已移除 | 保留为历史，当前结论只认 §0/§0.1 |
| 8 | `docs/RELEASE_UI_PLATFORM_V2.md` / `design/final/IMPLEMENTATION_PLAN.md` | 旧 `AT-UI-*` 口径与当前任务图冲突 | 已移入 `docs/archive/`，活跃树不再引用 |

结论：**“只有一套”已做到；“每份都只给一个当前结论”已收口；剩余扣分是历史审计叙事体量，不是当前真值冲突。**


## 3. 任务图与主线进度

### 3.1 两张活跃任务图

| 图 | 总数 | done | doing | todo | blocked | Gate |
|---|---:|---:|---:|---:|---:|---|
| `repo-consolidation` | 14 | 13 | 1 | 0 | 0 | C0–C4 PASS；C5 doing |
| `ui-1to1-closeout` | 22 | 3 | 1 | 18 | 0 | G0 PASS / G1 DOING / G2–G5 TODO |

### 3.2 UI 1:1 逐任务

| ID | 任务 | 状态 | Gate |
|---|---|---|---|
| AT-1TO1-001 | 冻结 390dp Android 1:1 构图契约 | done | G0 |
| AT-1TO1-002 | 全局壳、Livebar、4 指标与 bottom nav 构图修复 | done | G0 |
| AT-1TO1-003 | 字阶与 micro 语义纠偏 | done | G0 |
| AT-1TO1-004 | AutoTask Sheet/Dialog 组件替换默认 Material 弹窗 | **doing** | G1 |
| AT-1TO1-005 | 统一筛选 chips 与下拉选择组件 | todo（READY） | G1 |
| AT-1TO1-006 | 8 个 keyframes 与 Motion API 接线 | todo（依赖 004/005） | G1 |
| AT-1TO1-007 | 39 个原型图标使用点映射 | todo（READY） | G1 |
| AT-1TO1-008 | Home 工作台 1:1 | todo | G2 |
| AT-1TO1-009 | Tasks 任务库 1:1 与 item_task_row 资源化 | todo | G2 |
| AT-1TO1-010 | Templates / Tools 1:1 | todo | G2 |
| AT-1TO1-011 | Detail 任务详情 1:1 | todo | G2 |
| AT-1TO1-012 | Editor 流程编辑器页内真实树 | todo | G2 |
| AT-1TO1-013 | Inbox / Logs / Run 1:1 | todo | G2 |
| AT-1TO1-014 | Settings / Permissions / Signal / LLM / System 1:1 | todo | G2 |
| AT-1TO1-015 | 14 页六态补齐 | todo | G3 |
| AT-1TO1-016 | 360/390/420 与横屏逐页适配 | todo | G3 |
| AT-1TO1-017 | 原型↔实际 1:1 截图回归工具 | todo | G3 |
| AT-1TO1-018 | 引擎执行/触发真实 E2E | todo | G4 |
| AT-1TO1-019 | SignalHub 与 LLM 安全 E2E | todo | G4 |
| AT-1TO1-020 | 证据链、快照、导出/分享闭环 | todo | G4 |
| AT-1TO1-021 | 10/10 逐页验收与独立复核 | todo | G5 |
| AT-1TO1-022 | 交付包、标签与记录 | todo | G5 |

### 3.3 主线进度口径

- 仓库收口主线：**13/14 done + 1 doing（C5 最终收敛）**；C0–C4 已完成，C5 完成前不写“全部完成”。
- 产品/UI 主线：**3/22 done = 13.6%**；如果按“已开工”算，3 done + 1 doing = 4/22 = 18.2%。
- Gate：G0 PASS（1/6）；G1 DOING；G2–G5 未开始。
- 当前 READY：`AT-1TO1-005`、`AT-1TO1-007`；`AT-1TO1-004` 正在做；`AT-1TO1-006` 等 004/005。
- 按“能生产”五条底线算：**0/5 完成**，不是 13.6%，也不是 18.2%。

## 4. 原型、资源、素材、样式

### 4.1 原型完整度

原型：`design/final/autotask-ui-final-v2.html`，191,868 B。

| 能力 | 事实 | 评分 |
|---|---|---:|
| 路由/页面 | 14/14：home/tasks/templates/tools/detail/editor/inbox/logs/run/settings/permissions/signal/llm/system | 100% |
| 状态 | normal/empty/loading/error/denied 各 14；long 只有 tasks/logs 2 页 = 72/84 | 86% |
| 宽度 | 360/390/420 三档 | 100% |
| 横屏 | `orient=land` 实现 14 页；证据只有 1 张 `tasks-land` | 90% |
| 动效 | 8 个 `@keyframes`：pageIn/pulseBar/rowIn/sheetIn/shimmer/sk/spin/livePulse | 100% |
| 弹层 | 15 个 `class="sheet"`、18 个 `sheet-option` | 95% |
| 下拉/筛选 | 2 个 `<select>`、31 个 filter/segmented | 90% |
| 展开 | 21 个 runrow/expander 使用点 | 90% |
| 图标 | 48 个 inline symbol，41 个唯一引用，117 次使用；无位图 | 100% |
| 证据 | 22 张状态/交互截图，不是 84 个状态组合全量 | 26% |
| **加权** | | **90% / 9.0** |

为什么不是 10：

1. `long` 只覆盖 tasks/logs 2/14 页，不是“所有页面所有状态”。
2. 84 个页面×状态组合只有 22 张截图证据。
3. `home/empty` 把 Hero/指标全部隐藏，但 `UI_SPEC.md` 要求“Hero 保留、数字归零”；原型和自己的规格不一致。

### 4.2 资源与素材

| 资源 | 事实 | 判定 |
|---|---|---|
| 语义色 | `tokens.json` 亮/暗各 29 个；`colors_autotask.xml` / `values-night` 各 29 个 | 完整 |
| 字阶 | 9 级：display/h1/h2/h3/body/bodySmall/label/micro/mono | 完整；8 级 Android 侧按可读性放大 |
| 间距/圆角/尺寸 | 8 个 space key、8 个 radius key、size/density/breakpoints/elevation/states | 基本完整 |
| 动效 token | 12 个：instant/press/fast/page/sheet/slow/stagger/staggerMaxItems/pulse/easing/distance/reducedMotion | 完整 |
| Android starter | `design/final/android/res/` 19 个文件；app 同名 19 个全部存在 | 19/19 |
| starter 逐字节 | 14 个一致；5 个有差异：`activity_autotask_shell.xml`、`view_autotask_livebar.xml`、`dimens_autotask.xml`、`strings_autotask.xml`、`styles_autotask.xml` | 不是“原样搬运” |
| 图标 | 原型 48 个 symbol、41 个唯一引用；app 7 个 `ic_autotask_*`（design 6 个 + app-only `ic_autotask_theme`） | 生产映射不足 |
| 图标映射表 | `ICON_MAP.md` 只有 4 行（4 个底部导航） | 4/41 |
| 图片/字体素材 | 原型 `<img>` 0、`url()` 0、`@font-face` 0；所谓素材是 48 个 inline SVG + CSS 组件 | 无位图缺口 |
| 静态预览 | `design/final/previews/` 14 页 × 亮/暗 = 28 张 | 完整 |

### 4.3 样式落地（原型 → 生产）

| 项 | 原型 | 生产现状 | 缺口 |
|---|---|---|---|
| 底部弹层 | 15 个 sheet 实例 | `PlatformSheet` 只有 1 个使用点（模板包详情） | 14 个 sheet 未同构 |
| 默认弹窗 | 0 个 Material 默认紫色 | 22 处 `MaterialAlertDialogBuilder` | 默认 Material 弹窗仍在 |
| 动效 | 8 个 keyframes | `Motion` 只有 `Motion.enabled()` 1 个调用；`itemAnimator = null` | 7 类动效未接线 |
| 骨架屏 | 14 页 loading 都有骨架/加载层 | `addLoading()` 只在 detail/editor；tasks 有骨架 = 3/14 | 11 页无骨架 |
| Livebar | 4 段 | 4 段：A11Y/ENGINE/SIGNAL/QUEUE | 与 DEMO 的 5 段不一致 |
| 默认入口 | 14 页新壳 | `UI_PLATFORM_V2_DEFAULT = false`，新装进旧 5 tab；新壳靠开关/深链 | 新壳不是默认门面 |

## 5. 功能与 1:1

### 5.1 总表

| 维度 | 数值 | 说明 |
|---|---:|---|
| 路由覆盖 | 14/14 = 100% | 14 个页面都能进 |
| 页面功能均值 | 86% | 审计口径；C1 模板 sheet 修复后未重算 |
| 页面状态/交互均值 | 51% | 空/载/错/权限/展开/横屏/长内容 |
| 1:1 均值 | 51% | 0/14 页达到 10/10 |
| 真实 E2E | 0 样本 | 执行/触发/SignalHub/LLM/证据链均无真实 run |
| 预置任务业务验收 | 0% | D01–D03 需 arm64 真机 |
| 三维加权 | 69% | 30% 原型 90 + 35% 实际 70 + 35% 1:1 50；**不是交货率** |

### 5.2 逐页功能/状态/1:1

| 页面 | 功能 | 状态/交互 | 1:1 | 主要缺口 |
|---|---:|---:|---:|---|
| home 工作台 | 85% | 60% | 45% | 无主题切换；livebar 无权重/省略；指标标签用 micro |
| tasks 任务库 | 95% | 85% | 58% | 任务行是 Kotlin 构建，不是 `item_task_row.xml` |
| templates 模板包 | 85% | 50% | 50% | 详情 sheet 已修；筛选/空载态仍弱 |
| tools 工具与服务 | 85% | 40% | 55% | 无诊断包导出；无空/载态 |
| detail 任务详情 | 80% | 60% | 52% | 无 hero/操作行/快照缩略图 |
| editor 流程编辑器 | 55% | 30% | 25% | 页面只有摘要 + 旧弹窗入口，没有树/palette/拖拽 |
| inbox 收件箱 | 75% | 50% | 48% | 空态只有三行文字；无载/骨架 |
| logs 运行日志 | 75% | 55% | 55% | 页面内无步骤展开；无骨架 |
| run 运行详情 | 60% | 50% | 45% | 无真实运行样本；无载/骨架 |
| settings 平台设置 | 90% | 40% | 60% | 前台服务开关仍是 Toast 占位 |
| permissions 权限与自启动 | 85% | 50% | 55% | 无骨架；无完整 denied 视觉层 |
| signal SignalHub | 75% | 45% | 55% | 无外部信号 E2E |
| llm LLM 动作 | 70% | 45% | 55% | 无任务内真实调用 E2E |
| system 设计规范 | 95% | N/A | 60% | 无完整图标/动效/对比度逐项 |

### 5.3 “能生产”五条底线 + 一条加固

| # | 底线 | 状态 | 依据 |
|---|---|---|---|
| 1 | 任务包能进能出：导入、编辑、导出、再导入不丢字段 | **一半** | `.xtsk/.xtsks` 可导入/导出；缺 manifest、版本、兼容声明、参数 schema、签名（`BLUEPRINT.md` §8.2） |
| 2 | 任务能真的跑：触发→执行→失败/重启有确定结果→运行记录能对上 | **没开始** | 真实 E2E 0 样本；engine stopped；无真实 run |
| 3 | 证据能交出去：一次运行能说清哪个任务、哪次触发、哪步失败 | **一半** | 有运行记录/步骤快照/日志/metrics；runId/traceId/taskId/signalId 未统一到任务包 |
| 4 | 换台机器能装能跑：干净设备按 README 启动成功，代码别人拿得到 | **一半** | debug APK 可装 x86_64 模拟器；默认仍是旧 5 tab；干净机器流程未复验 |
| 5 | 14 页在真机尺寸下都能看能用；1:1 评分 10/10 | **没开始** | 0/14 达标；均值 51%；editor 25%、home 45%、run 45%、inbox 48% |
| 6 | 高风险模板包有闸：逐条确认、5 秒撤销、TTL 可见；未过真机 E2E 不接真钱 | **卡住** | 需 arm64 真机；D01/D02/D03 未关闭；事件合约真实链路 0 样本 |

## 6. 评分

### 6.1 仓库卫生：10/10

分母：仓库是否可维护、可交接。

| 项 | 结果 |
|---|---|
| `check_repo_hygiene.js` | PASS，TRACKED 1197 |
| `check_repo.js` | ALL CHECKS PASS |
| 唯一原型 | 1 份 |
| 活跃任务图 | 2 张（设计如此） |
| 根目录受控文件 | 11 个 |
| tracked 生成物/IDE/密钥 | 无 |
| 工作区 | 本轮 55 项收敛改动，提交前受控 |
| 扣分 | 无；build/ 为 ignored 产物，不计入仓库卫生 |

### 6.2 文档：9/10

分母：一个新人只读 canon 能否得到唯一结论。

| 项 | 结果 |
|---|---|
| 4 份 canon 各 1 份 | PASS |
| 原型/任务图唯一 | PASS |
| 看板与机器源一致 | PASS |
| 进度锚点 | 本轮刷新到 `git log -1`，PASS |
| LEDGER D22 | PASS：已改“CI 已关 / 签名仍开” |
| UI_STATE_MATRIX | PASS：骨架 3/14、v1 已移除 |
| RELEASE bundle | PASS：不预置 bundle，改为现场生成 |
| DEMO Livebar | PASS：四段 |
| ICON_MAP | PASS：4 个已知映射 + 39/41 由 AT-1TO1-007 接管 |
| 旧 30 任务计划 / UI v2 发布说明 | PASS：已移入 `docs/archive/`，不再参与当前口径 |
| 结构分 / 内容分 | 10/10 / 9/10；扣分在历史审计叙事仍多、旧设备脚本未删 |

### 6.3 脚本/测试：9/10

分母：现有自动化能否证明当前基线没坏。

| 项 | 结果 |
|---|---|
| `check_presets.js` | ALL INVARIANTS PASS（5 个 .xtsk） |
| `check_repo.js` | ALL CHECKS PASS |
| `check_repo_hygiene.js` | PASS，TRACKED 1197 |
| `check_governance.js` | PASS 23 / WARNING 0 / FAIL 0 |
| `validate_xtsk.js --self-test` | tasks 11 / warnings 0 / result PASS |
| `validate-dashboard.js` | PASS，12 metrics / 21 CSV rows / 14 page rows |
| `repo-consolidation` validator | 14 tasks / 0 duplicate / 0 missing dep / 0 cycle |
| `ui-1to1-closeout` validator | 22 tasks / 0 duplicate / 0 missing dep / 0 cycle；READY 005/007 |
| `assembleDebug` | PASS（本轮重跑） |
| JVM | app 108 + engine 14 = 122 唯一，0 失败、0 跳过（本轮重跑） |
| lint | 0 errors / 607 warnings（本轮重跑） |
| APK | 118,647,256 B；SHA256 `2739E7F0…6AE71` |
| 扣分 | 真实 E2E 0；androidTest 未跑；CI 未远端实跑；607 warnings 仍是债务 |

## 7. 目前卡在哪里

### P0 · 交货阻断

1. **arm64 真机缺失**：D01（币安页面锚点/选择器）、D02（金额数字键盘）、D03（真机端到端）都不能关；事件合约不能接真实资金。
2. **真实执行链 0 样本**：引擎启动、任务执行、触发、SignalHub、LLM、运行证据都没有一条真实 run；`能生产` 第 2 条为 0。
3. **14 页 1:1 0/14**：均值 51%，editor 25%、home 45%、run 45%、inbox 48%；不能按“10/10”签收。

### P1 · 当前 Gate 内

4. **G1 共享组件未收**：15 个 sheet 只接入 1 个；41 个唯一图标只映射 4 个；8 类动效只落地 1 个；骨架 3/14；chips/下拉未统一。
5. **新壳不是默认门面**：`UI_PLATFORM_V2_DEFAULT = false`，干净安装进旧 5 tab；新壳要开关/深链。
6. **文档漂移**：本轮已收口 6 处；旧 30 任务计划与 UI v2 发布说明已归档。

### P2 · 工程债

7. lint 607 warnings；Gradle 8.13 deprecated features（不兼容 9.0）；ktor 依赖重复。
8. release 未强制正式签名，缺签名时回退 debug key。
9. 无远端 CI 实跑记录；本地 `master` 已删除。

## 8. 现在可交付什么

### 8.1 可以交付/演示

- **可安装的 debug 包**：118,647,256 B，arm64-v8a + x86_64；x86_64 模拟器可原生安装/启动。
- **平台壳演示**：4 个主 tab、14 个路由、任务库 9 条真实任务、3 个模板包、导入/导出、任务详情、流程编辑器入口、设置/权限/Signal/LLM/设计规范页。
- **收口后的仓库**：唯一 canon、唯一原型、两张任务图、6 类门禁、进度看板/CSV。
- **可复核的基线**：`assembleDebug` PASS、JVM 122 0 失败、lint 0 error、所有 node/PS 门禁 PASS。

演示前提：`ui_platform_v2=true`（设置/关于页切换，或深链）；默认安装仍是旧 5 tab。

### 8.2 不能交付

- **“能生产”的任务包**：缺 manifest、版本、兼容声明、参数 schema、签名。
- **真实执行/触发/SignalHub/LLM/证据链**：0 样本；不能把页面能打开说成任务能跑。
- **14 页 1:1**：0/14 达标；不能按 10/10 签收。
- **事件合约真实链路**：arm64 真机 + 币安账号缺；不能接真实资金。
- **RELEASE.md 声称的回滚 bundle**：文件不存在；当前 exports 只有进度 CSV。

## 9. 下一步

### 9.1 推荐顺序（按依赖，不按工期）

1. **文档收口（1 个小任务）**：D22 拆成“CI 已关 / 签名仍开”；UI_STATE_MATRIX 修正骨架列与 v1 句；RELEASE 去掉不存在的 bundle 或标“未入库”；DEMO Livebar 5→4；ICON_MAP 标注“当前只覆盖 4 个导航图标，39/41 由 AT-1TO1-007 接管”。
2. **收 G1（当前 Gate）**：
   - 先收 `AT-1TO1-004`：模板 sheet 已完成；剩余删除确认、保留策略、Signal 测试、任务更多 4 个入口，以及其余 sheet 实例（15 个中已接 1 个）。
   - 再做 `AT-1TO1-007`：41 个唯一图标引用 → drawable → 使用页映射；4 个导航图标保持逐字节一致。
   - 再做 `AT-1TO1-005`：筛选 chips / 下拉统一。
   - 最后 `AT-1TO1-006`：8 类动效接线；它依赖 004/005。
3. **G2 逐页 1:1**：008–014；优先 home、tasks、editor、templates，因为缺口最大/最能证明产品形态。
4. **G3 状态/视口/回归**：015–017；14 页六态、360/390/420、横屏、84 组截图。
5. **G4 真实 E2E**：018–020；先跑一条非交易任务（触发→执行→运行记录→证据），再跑 SignalHub/LLM；事件合约等 arm64 真机。
6. **G5 验收/交付**：021–022；14 页 10/10、无 P0/P1、APK/tag/bundle 记录。

### 9.2 本轮下一件

**收 `AT-1TO1-004` 的剩余 14 个 sheet 实例**，先把 4 个命名入口（删除确认、保留策略、Signal 测试、任务更多）切到 `PlatformSheet`，用 390×844 亮/暗截图作证据；这是 G1 已开工且 006 依赖的最近一步。

### 9.3 需要你拍板

**A. 现在给 arm64 真机 + 币安测试账号**：提前解 D01–D03，G4 可真跑；代价是设备和账号由你出。
**B. 暂不给**：先按 G1→G3 收 UI，G4 用非交易任务/模拟器；代价是事件合约与真实下单仍不能验收。

本轮建议 B，因为 G1/G2/G3 不依赖真机，能继续推进；但 G4 前必须拿到 A。

## 10. 证据索引

| 证据 | 位置 |
|---|---|
| 机器进度源 | `workflow/progress-state.json` |
| 人读进度 | `docs/00-canon/PROGRESS.md` |
| 真值 | `docs/00-canon/TRUTH.md` |
| 台账 | `docs/00-canon/LEDGER.md` |
| 蓝图 | `docs/00-canon/BLUEPRINT.md` |
| 1:1 审计 | `docs/audit/2026-12-02-prototype-1to1-audit.md` |
| 收口验收 | `docs/audit/2026-12-02-consolidation-verification.md` |
| 仓库盘点 | `docs/audit/2026-12-02-repo-consolidation-inventory.md` |
| 原型 | `design/final/autotask-ui-final-v2.html` |
| 构图契约 | `design/final/ANDROID_1TO1_COMPOSITION.md` |
| 状态矩阵 | `design/final/UI_STATE_MATRIX.md` |
| Token | `design/final/tokens.json` |
| 图标映射 | `design/final/ICON_MAP.md` |
| 看板 | `docs/PROJECT_STATUS.html` |
| 进度 CSV | `docs/exports/AutoTask-progress-2026-12-02.csv` |
