# AutoTask 原型 ↔ 实际 1:1 审计

- 日期：2026-12-02
- 代码：`main` @ `2a0ac44`
- APK：`app/build/outputs/apk/debug/app-debug.apk`，53,605,239 B，SHA256 `666A53DEBAC1FC674C68EDFD32F9E0C9329699EE2B3F3E00BF61919497D9316A`
- 设备：`emulator-5558`（Android 16 / x86_64 / 420dpi）
- 审计对象：`design/final/autotask-ui-final-v2.html` 的 14 个路由 + 当前 APK 的平台壳

> 快照说明：本文件是 C1 生产切片之前的 1:1 审计，页面分数与 0/14 达标结论继续作为基线；其中“模板包仍是默认 Material AlertDialog”已在 C1 关闭，lint 606 为当次口径，最新为 `0 errors / 607 warnings`；APK 字节数相同但重构建 hash 为 `045B...`，以 `TRUTH.md` 为准。当前结论以 `docs/00-canon/TRUTH.md` 与 `docs/audit/2026-12-02-consolidation-verification.md` 为准。

## 0. 结论

**不是 1:1。基础 token 和资源在，页面级素材、动效、弹层、下拉、展开、状态没有逐页同构。**

| 维度 | 权重 | 实测 | 10 分制 | 你的验收线 | 判定 |
|---|---:|---:|---:|---:|---|
| 原型完整度 | 30% | 90% | 9.0 | 10.0 | 未达 |
| 实际实现度 | 35% | 70% | 7.0 | 10.0 | 未达 |
| 原型 ↔ 实际 1:1 | 35% | 50% | 5.0 | 10.0 | 未达 |
| **综合** | 100% | **69%** | **6.9** | **10.0** | **不通过** |

**“评分必须至少 10 分”按 10 分制硬门槛执行：当前 0/14 页的 1:1 达到 10；最高任务库 58%，最低流程编辑器 25%。**

**旧全链路 59% 估算作废**：该公式把“真实执行 E2E 38%”当成已测量值，但真实 E2E 仍为 0 样本；当前只能报页面链路 73%，不能报全链路百分比。旧任务图 `34/34 done` 是历史任务/Gate 口径，不等于 14 页视觉 1:1，也不等于真实执行闭环。

## 1. 上一轮证据为什么不能证明 1:1

你说得对：上一轮的 `v03-*` 是功能验证截图，不是“同路由、同主题、同视口、同数据状态”的对照。

- 原型：`build/qa/01-home-dark.png`，390×844，暗色，12 个任务、完整六段内容。
- 实际：`build/device-check/v03-home3.png`，1080×2400，暗色，空任务，只有首屏四段。
- 两者视角、宽度、数据状态都不同；拿它们讲 1:1 不成立。

本轮重新抓了同视口/同主题对照：

![首页 390×844 暗色对照](evidence/ui-states/2026-12-02-compare-home-390x844-dark.png)

左：原型 v2 `home/normal`，390×844，12 任务。右：实际 APK `home`，390×844，1 任务。数据态仍不同，但布局差异可复现：实际首屏只到“快速开始”第一行，原型已到“最近运行/平台检查”；实际缺主题切换；`TODAY RUNS` 被拆成两行；livebar 在窄宽下贴边。

## 2. 素材、资源、样式到底有没有

先给结论：

- **有**：29 个语义色、间距/圆角/尺寸 token、19/19 个设计 starter 资源、4/4 个底部导航图标（逐字节一致）、亮暗主题资源。
- **部分有**：9 级字体都定义了，但只有 `display` 与 HTML 同值；其余 8 级按 Android 可读性放大 9%–60%。页面布局只有 1 个工作台 XML + 1 个子页壳，其余 12 页是 Kotlin 程序化构建。
- **没有**：39 个原型图标使用点只映射了 4 个导航图标；8 个 keyframes 只落地 1 个 pulse；15 个 sheet 实例没有同构底部弹层；2 个下拉/31 个筛选没有同构；21 个 runrow/expander 只落地详情和任务分组两处；骨架屏只有 3/14 页。

> 原型没有位图素材：`autotask-ui-final-v2.html` 中 `<img>` 为 0，`background-image`/`url()`/`@font-face` 只命中 1 个 CSS 线性渐变。所谓“素材”主要是 48 个内联 SVG symbol（39 个被使用）和 CSS 组件，不是图片。因此缺的不是图片文件，是图标映射、CSS 组件、动效和页面构图。

### 2.1 全局资源对照

| 资源 | 设计侧 | 实际侧 | 覆盖/结论 |
|---|---|---|---:|
| 语义色 | `tokens.json` 29 个 | `colors_autotask.xml` + `values-night` 29 个 | 100%；3 个 `on-*` 在 token 中缺项，app 用固定值补 |
| 字体层级 | 9 级（display→mono） | 9 级 style/dimen | 仅 display 同值；8 级放大 9%–60% |
| 间距/圆角/尺寸 | 16/14/8/12dp 等 | `dimens_autotask.xml` 对齐 | 基本 100% |
| starter 资源 | `design/final/android/res` 19 个文件 | app 同名 19 个 | 19/19 存在；15 逐字节一致，4 个差异 |
| 底部导航图标 | 4 个 | 4 个 | 4/4 逐字节一致 |
| 其他图标 | 48 symbols / 39 使用点 | 6 个 `ic_autotask_*` + Material 通用图标 | 4/39 有明确映射 |
| 页面布局 | 14 个 HTML screen | 1 个 `fragment_workbench.xml` + 1 个 `activity_autotask_subpage.xml` + 12 页 Kotlin | 不是逐页 XML |
| 动效 | 8 个 `@keyframes` + 8 个 motion token | 1 个 alpha pulse；0 个 motion token 引用 | 1/8，12.5% |
| 弹层 | 15 个 `class="sheet"`、18 个 option | 平台页 1 个 bottom sheet（服务启动）+ MaterialAlertDialog | 模板包详情是居中 AlertDialog，不是 sheet |
| 下拉/筛选 | 2 个 `<select>`、31 个 filter | 1 个 `MaterialAutoCompleteTextView` | 低 |
| 展开/收起 | 21 个 runrow/expander 使用点 | 详情最近运行 + 任务分组折叠 | 日志/编辑器页面内未接 |
| 状态 | 14 页 × 6 态（long 仅 2 页）= 72/84 | 约 45/84 | 54% |
| 横屏 | 14 页实现，1 张 `tasks-land` 证据 | 壳层 `layout-land` 1 套 | 页面级 0/14 张横屏证据 |
| 亮/暗 | 14 页 × 2 | token + night 资源 | 无 28 张逐页证据 |

四个 starter 差异文件：`layout/activity_autotask_shell.xml`、`layout/view_autotask_livebar.xml`、`values/strings_autotask.xml`、`values/styles_autotask.xml`。差异本身不一定是错，但说明不是“原样搬运”。

### 2.2 字体 token 与 Android 实现的硬差异

| 层级 | HTML | Android | 倍率 |
|---|---:|---:|---:|
| display | 30px/34px | 30sp/36sp | 1.00 |
| h1 | 19px/26px | 24sp/30sp | 1.26 |
| h2 | 11.5px/18px | 18sp/24sp | 1.57 |
| h3 | 10px/16px | 16sp/22sp | 1.60 |
| body | 9px/16px | 14sp/20sp | 1.56 |
| bodySmall | 7.8px/14px | 12sp/18sp | 1.54 |
| label | 8px/12px | 12sp/16sp | 1.50 |
| micro | 7px/10px | 10sp/14sp | 1.43 |
| mono | 11px/16px | 12sp/16sp | 1.09 |

这不是实现失误，是 `tokens.json` 自己定义的 Android 可读性放大。问题是：**字体放大了，4 列指标卡、4 段 livebar、首屏 8 段内容的构图没有跟着重排**，于是出现换行、贴边和首屏内容不足。

`micro` 的 token 说明写的是“仅状态码 / 时间戳 / 装饰性 mono 标签；不承载关键操作说明”，但 `fragment_workbench.xml` 用了 22 次 `AutoTask.Text.Micro`，包括 `TODAY RUNS` / `SUCCESS` 等指标标题。这是 token 语义误用。

## 3. 逐页素材/资源/样式与 1:1

`功能` = 页面可点击/可读写的功能覆盖；`状态/交互` = 空/载/错/权限/长内容/弹层/展开/动效；`1:1` = 与原型同路由的布局、字阶、组件、状态对照。功能不是 E2E。

| 页面 | 原型关键素材/组件 | 实际资源/实现 | 功能 | 状态/交互 | 1:1 |
|---|---|---|---:|---:|---:|
| home 工作台 | 品牌+主题切换+铃铛、Hero、4 指标、livebar、运行卡、4 快捷、收件箱、最近运行、平台检查 | `fragment_workbench.xml` + `PlatformWorkbenchSection`；有 Hero/4 指标/livebar/运行/快捷/收件箱/最近/检查；**无主题切换**；livebar 无权重/省略；指标标签用 micro | 85% | 60% | 45% |
| tasks 任务库 | 搜索、4 筛选、分组、紧凑任务行、分页、长内容/空/载/错 | `PlatformTaskListSection`；搜索/筛选/分组/分页/骨架/折叠都有；任务行是 Kotlin 构建，不是 `item_task_row.xml` | 95% | 85% | 58% |
| templates 模板包 | 3 包卡、筛选、包详情 bottom sheet | `TemplatesPage`；3 包/筛选/导入都有；**详情是 `MaterialAlertDialogBuilder` 居中弹窗，默认紫色按钮** | 85% | 50% | 50% |
| tools 工具与服务 | 服务卡、6 工具、4 服务、设计入口 | `ToolsPage`；服务状态/启动/6 工具/4 服务/设计入口都有；无诊断包导出；无空/载态 | 85% | 40% | 55% |
| detail 任务详情 | 状态 hero、操作行、指标、元数据、触发、流程、快照、最近运行、展开 | `renderDetail()`；真实任务对象/启停/运行/编辑/分享/最近展开都有；快照只有文字空态；无 hero/操作行 | 80% | 60% | 52% |
| editor 流程编辑器 | 真实树、183 applet 搜索/分类、节点编辑、拖拽、静态检查、保存 | `renderEditor()` 是“摘要 + 按钮”页；真实树在旧 `FlowEditorDialog` 里，**页面本身不渲染树/不做拖拽** | 55% | 30% | 25% |
| inbox 收件箱 | 统计 chips、筛选、分组勾选、任务行、参数、高风险确认、撤销 | `InboxPage`；分组/勾选/撤销/TTL 有；空态只有三行文字；无载/骨架 | 75% | 50% | 48% |
| logs 运行日志 | 筛选、保留提示、日志行、长内容、展开、错误 | `LogsPage`；筛选/保留/空态/加载更多有；页面内无步骤展开；无骨架 | 75% | 55% | 55% |
| run 运行详情 | 结果条、指标、7 步时间线、快照、原始 trace、重试 | `RunPage`；结果/时间线/trace/重试有；当前无真实运行样本；无载/骨架 | 60% | 50% | 45% |
| settings 平台设置 | 外观、服务、数据、关于；主题/密度/动效行 | `SettingsPage`；主题/密度/动效/保留/导入导出都有；前台服务开关仍是 Toast 占位 | 90% | 40% | 60% |
| permissions 权限与自启动 | 四项检查、无障碍提示、悬浮窗、电池、重检 | `PermissionsPage`；四项检查/跳转/重检有；无骨架；检查失败走错误卡 | 85% | 50% | 55% |
| signal SignalHub | 状态 hero、配置、token、最近信号、安全边界 | `SignalPage`；endpoint/token/最近/安全/测试都有；无真实外部信号 E2E | 75% | 45% | 55% |
| llm LLM 动作 | Provider/模型/Endpoint/Key/隐私/Applet 用法 | `LlmPage`；配置/测试/隐私都有；无真实任务内 LLM E2E | 70% | 45% | 55% |
| system 设计规范 | 色板、字阶、间距、组件、动效、图标、对比度 | `DesignSystemView`；色板/字阶/组件有；无完整图标/动效/对比度逐项 | 95% | N/A | 60% |

页面功能平均 **86%**；页面状态/交互平均 **51%**；页面 1:1 平均 **51%**。

### 3.1 逐页“素材/资源/样式都有吗”直答

- **home**：有 token、Hero、指标卡、livebar、快捷卡；**没有**主题切换、没有按 390dp 重排的指标/livebar。截图：`2026-12-02-actual-home-390x844-dark.png`。
- **tasks**：有搜索/筛选/分组/分页/骨架；**没有** `item_task_row.xml` 的资源级 1:1，任务行是程序化视图。
- **templates**：有 3 包卡和导入；**没有** 原型底部 sheet，实际是默认 Material AlertDialog。截图：`2026-12-02-actual-template-dialog.png`。
- **tools**：有服务卡、6 工具、4 服务；**没有** 诊断包导出和空/载态。
- **detail**：有真实对象和操作；**没有** hero/操作行/快照缩略图。
- **editor**：**没有** 原型页面内的树、palette、拖拽；只有摘要 + 打开旧编辑器。截图：`2026-12-02-actual-editor.png`。
- **inbox**：有分组/勾选/撤销；**没有** 原型统计 chips/结构化空态。截图：`2026-12-02-actual-inbox.png`。
- **logs**：有筛选/保留/空态；**没有** 页面内步骤展开和骨架。截图：`2026-12-02-actual-logs.png`。
- **run**：有结果/时间线/trace/重试；**没有** 真实运行样本和快照；本轮无正常 run 截图。
- **settings**：有主题/密度/动效/数据；**没有** 前台服务真实切换（Toast 占位）。截图：`2026-12-02-actual-settings.png`。
- **permissions**：有四项检查和跳转；**没有** 骨架/完整 denied 视觉层。截图：`2026-12-02-actual-permissions.png`。
- **signal**：有 endpoint/token/最近/安全；**没有** 外部信号 E2E。截图：`2026-12-02-actual-signal.png`。
- **llm**：有配置/测试/隐私；**没有** 任务内真实调用 E2E。截图：`2026-12-02-actual-llm.png`。
- **system**：有 token 色板/字阶/组件；**没有** 完整图标集/动效/对比度逐项。截图：`2026-12-02-actual-system.png`。

## 4. 全链路功能进度

| 链路 | 页面链路 | 真实 E2E | 依据/缺口 |
|---|---:|---:|---|
| 启动/路由 | 95% | 80% | APK 可装可启；4 tab；V04 隐私正文已修 |
| 任务库 | 95% | 55% | 1 个真实任务 `V03Loop`；搜索/筛选/分组/启停可用；未跑引擎 |
| 模板/导入 | 90% | 45% | 3 包 9 任务；PK-01 导入 4 任务；导入后未执行 |
| 新建/编辑 | 70% | 30% | 新建表单 → FlowEditorDialog → 保存 `V03Loop` 成功；平台 editor 页只是摘要 |
| 详情/启停 | 85% | 40% | 真实任务对象、启停、分享/编辑入口；未真实运行 |
| 引擎执行/触发 | 35% | 10% | 引擎 stopped；无真实执行、触发器样本 |
| 收件箱/确认 | 70% | 30% | UI/队列/撤销/TTL；无真实高风险事件 |
| 日志/运行/证据 | 65% | 20% | 页面/筛选/空态；0 条真实运行、0 快照/证据链 |
| SignalHub | 60% | 15% | endpoint/token/测试队列；无外部 POST 命中 |
| LLM | 55% | 10% | 配置/测试连接；无任务内 LLM 调用 |
| 工具/服务 | 80% | 45% | 6 工具/4 服务/启动面板；服务启动未做完整 E2E |
| 设置/权限 | 90% | 75% | 主题/密度/动效/保留；四项权限检查 |
| 主题/横屏/动效 | 60% | 35% | 亮暗+壳层横屏；动效仅 1 个 pulse |
| **加权** | **73%** | **0%** | **不计算全链路；真实 E2E 0 样本，旧 59% 作废** |

`34/34` 是任务图完成数；全链路真实 E2E 仍以 `PROGRESS.md` 的“执行/触发/SignalHub/LLM/证据链 0 样本”为准。

## 5. 原型自身完整度

| 能力 | 原型侧事实 | 评分 |
|---|---|---:|
| 路由/页面 | 14/14 路由，4 一级 + 10 子页 | 100% |
| 状态 | normal/empty/loading/error/denied 各 14；long 仅 tasks/logs 2 页 = 72/84 | 86% |
| 宽度 | 360/390/420 三档 | 100% |
| 横屏 | `orient=land` 实现 14 页；证据仅 1 张 `tasks-land` | 90% |
| 动画 | 8 个 `@keyframes`：pageIn/pulseBar/rowIn/sheetIn/shimmer/sk/spin/livePulse | 100% |
| 弹层 | 15 个 sheet 实例、18 个 sheet-option | 95% |
| 下拉/筛选 | 2 个 `<select>`、31 个 filter/segmented | 90% |
| 展开 | 21 个 runrow/expander 使用点 | 90% |
| 图标 | 48 个 symbol，39 个使用点，无外部图片 | 100% |
| 证据 | 22 张状态/交互截图，不是 84 个状态组合全量 | 26% |
| **加权** | | **90% / 9.0** |

**为什么不是 10**：

1. `long` 状态只覆盖 tasks/logs 2/14 页，不是“所有页面所有状态”。
2. 状态截图 22 张，84 个页面×状态组合没有逐张证据。
3. 原型 `home/empty` 把 Hero/指标全部隐藏，但 `UI_SPEC.md` 要求“Hero 保留、数字归零”；原型和自己的规格不一致。

## 6. 原型 ↔ 实际 1:1 的硬证据

### 6.1 模板包弹窗：默认紫色居中弹窗，不是原型 sheet

`TemplatesPage.kt:269` 使用 `MaterialAlertDialogBuilder`。实机截图 `2026-12-02-actual-template-dialog.png` 里是居中白卡 + 默认紫色“取消/导入”按钮；原型是底部 sheet + AutoTask accent 按钮。这是最直接的“布局样式和原型不相关”证据。

### 6.2 流程编辑器：页面不是树，是摘要

`PlatformSubpageActivity.kt:593` 的 editor 页只渲染标题、任务摘要、静态检查、三个按钮；真实树在旧 `FlowEditorDialog`。实机截图 `2026-12-02-actual-editor.png` 没有任何树、palette、拖拽。原型 editor 的核心就是树和 183 applet 选择。

### 6.3 动效：Motion API 是死代码

- `Motion.kt:49-75` 定义了 `detailEnterTransition` / `tabTransition` / `sheetTransition` / `applySubpageTransition`。
- 全仓唯一调用是 `PlatformSubpageActivity.kt:1177` 的 `Motion.enabled()`；上述四个方法**0 调用**。
- `PlatformTaskListSection.kt:148` 明确 `itemAnimator = null`，任务行入场动画被关闭。
- 实际只有 `PlatformPageKit.kt:381-424` 的 alpha pulse；`motion_autotask.xml` 8 个 token 在平台 Kotlin 中 0 引用。
- 结论：8 个 keyframes 只落地 1 个近似 pulse，**12.5%**；`pageIn/rowIn/sheetIn/shimmer` 没有同构。

### 6.4 骨架屏：3/14，不是 10 子页

- `PlatformSubpageActivity.kt:222`（detail）、`:593`（editor）调用 `addLoading()`。
- `PlatformTaskListSection.kt:205-211` 有任务库骨架。
- 其余模板/工具/收件箱/日志/运行/设置/权限/Signal/LLM 走 `renderStateful()`，没有 loading 分支，数据加载时是空背景。
- 旧 `PROGRESS.md:179` 的“`PlatformPageKit.skeleton()` 接 10 子页 + 任务库”不成立，实际 3 页。

### 6.5 390dp 下 livebar / 指标卡溢出

- `view_autotask_livebar.xml` 四段都是 `wrap_content`，中间用 `Space weight=1`；总文本超过宽度时没有权重、没有 `ellipsize`，右侧被裁。
- `fragment_workbench.xml:98-140` 四张指标卡各 `0dp + weight=1`、86dp 高、10/8dp 内边距；标签用 10sp micro + 0.08em letterSpacing；在 390dp 下 `TODAY RUNS` 被拆成两行。
- 实机 390×844 截图 `2026-12-02-actual-home-390x844-dark.png` 可复现；1080×2400 的 `v03-home3.png` 也复现了 `SIGNAL`/`QUEUE` 贴边裁切。

### 6.6 旧矩阵与旧进度声明已被推翻

`design/final/UI_STATE_MATRIX.md:14-17` 写“全仓没有骨架屏 / 展开没有实现 / 平台 14 页没有横屏资源”，与当前 HEAD 冲突：

- 骨架：tasks/detail/editor 3 页有。
- 展开：详情最近运行、任务分组折叠 2 处有；日志/编辑器页面内没有。
- 横屏：`layout-land/activity_autotask_shell.xml` 与 `values-land/dimens_autotask.xml` 存在；但页面级 14 页没有横屏证据。

`PROGRESS.md:175/179/181` 的 `AT-UI-019/030/032 done` 是任务图口径，不是当前 APK 验收：Motion 未接线、骨架 3/14、日志/编辑器展开未接。

## 7. 已完成 / 未完成 / 阻塞 / 总进度

### 已完成

- 14/14 路由可进入；4 个主 tab、任务库、模板、工具、详情、编辑器入口、设置、权限、Signal、LLM、设计规范均有真实页面。
- 基础 token：29 个语义色、间距/圆角/尺寸、4 个导航图标逐字节一致。
- 构建：`:app:assembleDebug` 成功；105 个 JVM 用例 0 失败；lint 0 error / 606 warning；四门禁 PASS。
- V03 新建任务 `V03Loop` 保存并进详情；V04 隐私正文首次/横屏可见。

### 未完成

- 14 页的页面级 1:1：home 指标/livebar、templates sheet、editor 树、inbox 结构、detail hero/快照、settings 前台开关等。
- 动效：8 个 keyframes 只 1 个 pulse；Motion API 无调用；任务行动画被关闭。
- 弹层：模板包仍是默认 Material AlertDialog；原型 15 个 sheet 没有同构。
- 状态：骨架 3/14；long 2/14；横屏页面级 0/14 证据。
- E2E：真实执行、触发、SignalHub、LLM、证据链 0 样本。

### 阻塞

- 引擎真实执行/触发需要可运行任务与真实服务；当前 engine stopped，无真实 run。
- SignalHub/LLM 需要外部请求或真实 provider；当前只有配置/测试队列。
- arm64 真机仍缺；`emulator-5554` 受 `com.ln28.*` watchdog 干扰。
- 远端推送仍 `Permission denied`（`28Ln` 非协作者）。

### 总进度

- 页面路由：14/14 = 100%
- 页面功能：86%
- 页面状态/交互：51%
- 1:1：50%
- 全链路：0%（旧 59% 估算作废；真实 E2E 0 样本）
- 综合评分：**69% / 6.9/10**
- 任务图：旧 34/34 已移除；当前 UI 1:1 图 3 done / 1 doing / 18 todo

## 8. 为什么不能写成 10 分

10 分意味着 14 页在动画、异常、弹框、下拉、扩展、1:1 六个方面都没有可复现缺口。当前至少有四类硬缺口：

1. 模板包弹窗是默认紫色居中 AlertDialog，不是原型 sheet。
2. 流程编辑器页面没有树/拖拽，只有摘要 + 旧弹窗入口。
3. `TODAY RUNS` 在 390dp 换行，livebar 右侧贴边/裁切。
4. `Motion.kt` 的容器变换/淡入/抬升没有调用点，任务行动画被 `itemAnimator=null` 关闭。

把 6.9 写成 10 会与截图、代码行和资源计数冲突，不能作为验收结论。

## 9. 证据索引

| 证据 | 文件 |
|---|---|
| 首页同视口对照 | `docs/audit/evidence/ui-states/2026-12-02-compare-home-390x844-dark.png` |
| 实际首页 390×844 暗色 | `docs/audit/evidence/ui-states/2026-12-02-actual-home-390x844-dark.png` |
| 原型空态 390 | `docs/audit/evidence/ui-states/2026-12-02-proto-home-empty-390.png` |
| 实际任务库 | `docs/audit/evidence/ui-states/2026-12-02-actual-tasks.png` |
| 实际模板包 | `docs/audit/evidence/ui-states/2026-12-02-actual-templates.png` |
| 实际模板弹窗（默认紫色） | `docs/audit/evidence/ui-states/2026-12-02-actual-template-dialog.png` |
| 实际工具页 | `docs/audit/evidence/ui-states/2026-12-02-actual-tools.png` |
| 实际详情 | `docs/audit/evidence/ui-states/2026-12-02-actual-detail.png` |
| 实际编辑器（无树） | `docs/audit/evidence/ui-states/2026-12-02-actual-editor.png` |
| 实际收件箱 | `docs/audit/evidence/ui-states/2026-12-02-actual-inbox.png` |
| 实际日志 | `docs/audit/evidence/ui-states/2026-12-02-actual-logs.png` |
| 实际设置 | `docs/audit/evidence/ui-states/2026-12-02-actual-settings.png` |
| 实际权限 | `docs/audit/evidence/ui-states/2026-12-02-actual-permissions.png` |
| 实际 Signal | `docs/audit/evidence/ui-states/2026-12-02-actual-signal.png` |
| 实际 LLM | `docs/audit/evidence/ui-states/2026-12-02-actual-llm.png` |
| 实际设计规范 | `docs/audit/evidence/ui-states/2026-12-02-actual-system.png` |

代码证据：

- `PlatformSubpageActivity.kt:220-222`、`:593`：detail/editor 骨架。
- `PlatformTaskListSection.kt:148`：`itemAnimator = null`。
- `PlatformTaskListSection.kt:205-211`：任务库骨架。
- `PlatformPageKit.kt:381-424`：唯一 alpha pulse。
- `Motion.kt:49-75`：未调用的 ContainerTransform/FadeThrough/ElevationScale。
- `TemplatesPage.kt:269`：模板包 `MaterialAlertDialogBuilder`。
- `fragment_workbench.xml:98-140`：四指标卡/86dp/micro/26sp。
- `view_autotask_livebar.xml:15-69`：livebar wrap_content 无权重/省略。
- `dimens_autotask.xml:43-51`：Android 字号。
- `design/final/tokens.json`：字体/颜色/动效 token。
- `design/final/UI_STATE_MATRIX.md:14-17`：已被本轮推翻的旧结论。
- `docs/00-canon/PROGRESS.md:175/179/181`：任务图 done 与当前实现差异。
