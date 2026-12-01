# AutoTask 设备复验与真实进度（2026-12-01）

> 目的：回答“UI 是不是全完成、功能逻辑是不是全完成”。本报告只认本轮 APK + 模拟器 + 当前 HEAD 的证据，不沿用历史截图和“任务 done”口径。
>
> 结论一句话：**原型静态完整度较高，但当前 APK 不是“全链路完成”；关键子页有永久骨架回归，冷启动触发 ANR，执行/信号/LLM/证据链未跑通。**

## 0. 追加：AT-UI-033 已修复并复验

- **修复**：`PlatformSubpageActivity.addLoading()` 原先把 skeleton 与“加载中”TextView 分别加入 `content`，调用方只移除 TextView，skeleton 永久残留。现改为返回一个同时包含 skeleton 与文案的容器，调用方原有 `removeView(loading)` 一次移除。
- **设备复验**：任务详情加载完成后无骨架（`docs/audit/evidence/ui-states/2026-12-01-detail-loaded.png`）；流程编辑器加载完成后无骨架（`docs/audit/evidence/ui-states/2026-12-01-editor-loaded.png`）；任务库 4 条 PK-01 任务正常（`docs/audit/evidence/ui-states/2026-12-01-tasks-imported.png`）。
- **构建/测试**：`:app:testDebugUnitTest` 91/91 通过，`:tasker-engine:test` 14/14 通过，`:app:assembleDebug` 成功；`check_repo` / `check_repo_hygiene` / `check_presets` 全 PASS。
- **启动复测**：卸载 `com.ln28.platformcore_server*` / `com.ln28.android_native` watchdog 后，冷启动 `TotalTime 9124ms`、温启动 `1824ms`，未再出现本轮 ANR；这是环境清理后的数据，仍不能替代 arm64 真机结论。
- **仍未关闭**：V01（9.1s 冷启动仍偏慢，真机未测）、V06（仅 arm64 APK）；执行/触发/SignalHub/LLM/证据链未跑通。V03/V04 已于 2026-12-02 复验关闭，见 §10。

## 1. 本轮实测环境

| 项 | 值 |
|---|---|
| 仓库 | 仓库根目录（相对路径） |
| 分支 / 测试基线 HEAD | `main` / `9473334` |
| 交付 tag | `delivery-2026-12-01` → `ece5f52` |
| 测试 APK | `build/release/autotask-2.2.1-debug.apk` |
| APK SHA256 | `A6D6E26173A52F8B7E668776BE7A5BF29CD925C0A4D676DCEA356CF38FD260C4` |
| 包名 / 版本 | `top.xjunz.tasker` / `2.1.0-fusion-debug` (19) |
| 模拟器 | `emulator-5554`，Android 16，`x86_64`，`sdk_gphone64_x86_64` |
| APK ABI | 仅 `arm64-v8a`（`libc++_shared`、ML Kit OCR、MMKV、OpenCV） |
| 隔离测试用户 | Android 多用户 `user 10`（避免 `com.ln28.*` 抢前台） |

> 重要限制：APK 只带 `arm64-v8a`，运行在 `x86_64` 模拟器上依赖 native bridge 翻译。**本轮所有启动耗时和 ANR 都不能直接外推为 arm64 真机结论**；但同样不能把“模拟器能打开”当作真机通过。D01–D03 仍必须用 arm64 真机闭环。

## 2. 实测结果

### 2.1 通过的链路

| 能力 | 结果 | 证据 |
|---|---|---|
| 安装 / 启动 Activity | 通过 | `am start -n top.xjunz.tasker/.ui.platform.PlatformMainActivity` 可启动 |
| 工作台真实渲染 | 通过 | `build/device-check/u10-home2.png`；Live Bar、4 指标、通知横幅、空态、4 tab |
| 4 个主 Tab | 通过 | 工作台 / 任务 / 模板 / 工具均可切换 |
| 模板包真实数据 | 通过 | `build/device-check/tab-templates.png`；`3 PACKS · 9 TASKS`，PK-01 4 / PK-02 0 / PK-03 5 |
| 模板导入 | 通过 | PK-01 IMPORT → 确认“导入 4 个任务” → 任务库 `4 TASKS · 1 GROUPS`，`build/device-check/tasks-after-import.png` |
| 任务库启停 | 通过 | 常驻任务开关切换，Toast “已启用”，状态由 `OFF` → `IDLE` |
| 工具页 | 通过 | `build/device-check/tools2.png`；服务卡、UPTIME/QUEUE/TODAY、6 个工具、导入/导出入口 |
| 服务启动面板 | 通过（面板） | `build/device-check/relaunch6.png`；Shizuku / 辅助功能二选一、启动按钮 |
| 隐私政策页 | 通过（首次） | `build/device-check/warm.png`；正文完整，按钮“退出 / 我已知晓” |

### 2.2 失败 / 未闭环的链路

| 能力 | 结果 | 证据与原因 |
|---|---|---|
| 冷启动 | **失败** | `Displayed ... +20s382ms`；`ANR in top.xjunz.tasker ... Input dispatching timed out ... Waited 5004ms`；CPU 84% / 106%；首屏白屏 `build/device-check/home.png` |
| 温启动 | **勉强可用** | `WaitTime: 11381`，`Displayed ... +14s18ms`；14 秒仍不能称“完成” |
| 隔离用户启动 | **失败** | 多次 `自动任务 isn't responding`；`build/device-check/u10-tasks-imported.png`、`u10-warm2.png`；最终模拟器 offline |
| 任务详情 | **部分失败** | 数据、触发方式、执行流程、操作代码存在；但页面头部永久保留 3 块骨架，`build/device-check/task-detail3.png` |
| 新建/编辑入口 | **部分失败** | 任务库 `+` 进入旧版“编辑任务信息”弹窗，底部是 `Cancel` / `完成`，不是平台设计稿的编辑器；`build/device-check/editor-resident.png` |
| 引擎启动 | **未完成** | 只到“启动服务”面板；未实际启动 Shizuku/辅助功能，未产生运行记录 |
| 任务执行 / 触发器 | **未跑通** | 工作台 `ENGINE 已停止`、`TODAY RUNS 0`、`最近运行` 为空；无任何真实执行 |
| 风控确认 / 收件箱 | **未跑通** | `QUEUE 0`、`INBOX 0`；无待确认动作 |
| SignalHub | **未验证** | 无测试信号；无法证明 HTTP 入队、TTL、风险清理 |
| LLM 动作 | **未验证** | 无 endpoint/key；未做“截图 + 控件树 → 决策 → 动作” |
| 运行日志 / 证据 | **未验证** | 0 次运行、0 条日志、0 快照；证据契约没有真实样本 |
| 导出 / 分享 | **未验证** | 导入已通过；导出/分享本轮未执行 |
| 暗色 / 横屏 / 动效 | **未复验** | 本轮只验证亮色竖屏；暗色、横屏、减弱动效仍只有历史截图/代码 |

## 3. 三维评分

评分口径：10 分制；百分比 = 得分 × 10。权重按“交付价值”而非页面数量分配。

| 维度 | 权重 | 得分 | 百分比 | 依据 |
|---|---:|---:|---:|---|
| A. 原型完整度（页面 / 状态 / 动画 / 弹框 / 下拉 / 扩展） | 30% | **8.6 / 10** | **86%** | 14 路由、90 条交叉矩阵、80 entries 设计包、空/错/加载/权限/长列表/横屏设计齐全；扣分项是很多状态只在 HTML/历史截图，未在当前 APK 复验 |
| B. 实际实现度（真实数据 / 交互 / 执行 / 权限 / 证据） | 45% | **5.2 / 10** | **52%** | 4 tab、模板导入、任务库、启停、工具页是真实实现；执行器、触发器、SignalHub、LLM、风控、日志证据未跑通；冷启动 ANR |
| C. 原型↔实际 1:1 对齐度 | 25% | **6.4 / 10** | **64%** | 工作台/模板/工具视觉接近；任务详情永久骨架、编辑器回退旧弹窗、状态标签中英混排、目标 IA 未收敛（D20） |
| **加权综合** | **100%** | **6.5 / 10** | **65%** | 不是“全部完成”；按 10 分验收线，当前不合格 |

**全链路 E2E：42%**（11 段加权；本轮 0 条完整 E2E，即没有一次“触发 → 执行 → 风控 → 证据”闭环）。

> 用户要求“评分必须至少 10 分”。按 10 分制，**当前不能给 10 分**：原型 8.6、实际 5.2、1:1 6.4，综合 6.5。把 6.5 写成 10 会掩盖真实回归。

## 4. 页面 / 链路逐项对比

| 页面 / 链路 | 原型完整度 | 实际实现度 | 1:1 | 本轮结论 |
|---|---:|---:|---:|---|
| 工作台 | 95% | 82% | 88% | 真实渲染；0 任务空态、通知权限横幅、Live Bar 均正确 |
| 任务库 | 94% | 78% | 82% | 空态、4 任务、搜索/筛选、启停可用；分页/长列表/批量未复验 |
| 模板包 | 95% | 80% | 86% | 3 包 9 任务真实；PK-01 导入 4 任务成功 |
| 任务详情 | 90% | 55% | 61% | 元数据/流程/操作代码存在；头部永久骨架，破坏首屏 |
| 新建/编辑 | 88% | 40% | 45% | `+` 走旧版元数据弹窗；平台编辑器路由未从该入口走通 |
| 工具 / 服务 | 92% | 72% | 78% | 服务卡、6 工具、启动面板真实；引擎未启动 |
| 设置 / 权限 | 90% | 60% | 67% | 路由与代码存在；本轮未逐项设备复验；A11Y/通知未授权 |
| SignalHub | 88% | 45% | 51% | 端点/开关/安全文案存在；未发测试信号 |
| LLM | 86% | 35% | 41% | 配置页存在；无 endpoint/key，未测试连接 |
| 运行 / 日志 / 收件箱 | 88% | 30% | 34% | 全为空态：0 运行 / 0 日志 / 0 队列 |
| 启动 / 隐私 / 通知 | 85% | 45% | 53% | 冷启动 20.4s + ANR；温启动 14s；二次启动隐私正文空白 |
| 暗色 / 横屏 / 动效 | 90% | 45% | 50% | 本轮仅亮色竖屏；暗色/横屏/动效未复验 |

## 5. 代码级根因

### 5.1 永久骨架：`PlatformSubpageActivity.addLoading()`

`app/src/main/java/top/xjunz/tasker/ui/platform/PlatformSubpageActivity.kt:798`：

```kotlin
content.addView(PlatformPageKit(this).skeleton())
return TextView(this).apply { ... }.also { content.addView(it) }
```

调用方只移除返回的 `TextView`：

```kotlin
val loading = addLoading()          // 213 / 578
...
content.removeView(loading)         // 217 / 582
```

`addLoading()` 先加入的 `skeleton()` 视图没有引用，也不会被移除。结果：任务详情、编辑器首屏永久保留 3 块骨架。截图为 `build/device-check/task-detail3.png`。

这不是“加载中”，是 **AT-UI-030 引入的回归**；所有调用 `addLoading()` 的子页都受影响，当前至少命中任务详情和编辑器两个核心页。

### 5.2 新建/编辑入口回退旧版

`PlatformPageFragment.kt:358` 注释明确写“新建任务复用旧版 TaskCreatorDialog”。实际点 `+` 后出现旧版“编辑任务信息”弹窗，字段为任务名、描述、分组、信号订阅，底部 `Cancel` / `完成`。这是 1:1 的主要扣分项，不是视觉微调。

### 5.3 冷启动 ANR

当前证据：

- `Displayed top.xjunz.tasker/.ui.platform.PlatformMainActivity: +20s382ms`
- `ANR in top.xjunz.tasker ... Reason: Input dispatching timed out ... Waited 5004ms`
- 进程 CPU 一度 84% / 106%
- 强制停止后温启动 `WaitTime: 11381`，`Displayed ... +14s18ms`

可能因素：
1. `arm64-v8a` APK 在 `x86_64` 模拟器上走 native bridge，类加载/OCR/OpenCV 初始化极慢；
2. `PlatformMainActivity` 一次创建 4 个 Fragment（`offscreenPageLimit=3`），每页都加载 `PlatformUiState`；
3. 首装 dexopt / 183 applet 初始化；
4. 应用没有“启动中”品牌页/超时降级，白屏直接触发系统 ANR。

结论：**在未拿到 arm64 真机前，不能把冷启动 ANR 定性为纯产品缺陷；但也不能宣称启动链路通过。** 这是 D01–D03 必须闭环的原因。

## 6. 全链路与蓝图

### 6.1 实际全链路

```
.xtsk / .xtsks 任务包
  → 解析 / 校验 / 安装（冲突策略）
  → 任务库（分组 / 搜索 / 筛选 / 启停）
  → 任务详情（元数据 / 触发 / 执行流程 / 最近运行）
  → 编辑器（183 applet / 步骤 / 校验 / 保存）
  → 触发（手动 / 定时 / A11y 事件 / SignalHub）
  → 引擎启动（Shizuku 或 无障碍双后端）
  → 动作执行（点击 / 输入 / 手势 / 启动应用 / LLM 动作）
  → 风险确认队列（高风险逐步确认）
  → 运行证据（trace / 步骤 / 截图 / 错误）
  → 日志 / 收件箱 / 复盘
  → 导出 / 分享 / 复用
```

### 6.2 目标蓝图

- **Build**：任务包契约（manifest、tasks、triggers、permissions、risk、version/checksum）+ 导入/编辑器/校验。
- **Run**：执行契约（后端选择、生命周期、超时、重试、幂等、取消、风险确认）+ 运行状态。
- **Platform**：SignalHub、LLM、设置、权限、日志/证据、导出/分享。
- 当前 4 tab 是过渡实现，D20 负责收敛到 Build / Run / Platform；币安/事件合约只是 PK-03 高风险模板包，不是平台身份。

### 6.3 要解决的问题

1. 把重复手机操作变成可复用、可分享的任务包，而不是一次性脚本。
2. 无 root 条件下，用 Shizuku / 无障碍双后端覆盖更多设备。
3. 外部事件和 LLM 可以接入，但高风险动作必须人工确认，不能静默执行。
4. 每次执行都有证据，失败可复盘，不是“点一下看运气”。
5. 本地优先、不收集数据；权限用途、拒绝影响、恢复路径要说清楚。
6. 让“手机在跑，你只处理例外”成立，而不是把用户变成盯屏操作员。

## 7. 台账 / 真值状态

| 项 | 当前值 |
|---|---|
| 文档 HEAD | `9473334` |
| 交付 tag | `delivery-2026-12-01` → `ece5f52` |
| 自基线提交数 | 72 |
| JVM 唯一用例 | 105（app 91 + engine 14），0 失败 |
| Lint | 0 error / 609 warning |
| 债务 | 9 活跃 / 31 已关闭 |
| 仍开放 | D01/D02/D03（无 arm64 真机）、D17/D18/D20/D22/D23/D26 |
| 远端推送 | `git push origin main --tags` → `Permission denied`（`28Ln` 非协作者） |

### 本轮新增候选缺陷（未入正式台账）

| 候选 | 级别 | 描述 | 证据 |
|---|---|---|---|
| V01 | P0 | 冷启动 20.4s + ANR；温启动 14s | logcat / `home.png` |
| V02 | P0 | 任务详情/编辑器永久骨架 | `PlatformSubpageActivity.kt:798`；`task-detail3.png` |
| V03 | P1 | `+` 新建/编辑回退旧版元数据弹窗；**2026-12-02 已关闭**：入口切平台 `EDITOR`，表单→编辑器→保存→详情已通 | `docs/audit/evidence/ui-states/2026-12-02-v03-task-created.png` |
| V04 | P1 | 二次启动隐私正文空白；**2026-12-02 已关闭**：WebView 改 `0dp` + 上下约束，首次/旋转正文可见 | `docs/audit/evidence/ui-states/2026-12-02-v04-privacy-policy.png` |
| V05 | P1 | `com.ln28.*` watchdog 抢前台/停用 AutoTask，污染 E2E | `pm list packages -d`；topResumedActivity |
| V06 | P1 | 仅 arm64 APK，x86_64 模拟器只能翻译运行 | `app/build.gradle` abiFilters；APK `lib/` |

> 建议：V01/V02 先立 P0；V03 立 P1；V04–V06 归入环境/ABI 阻塞，不要把模拟器失败直接写成业务失败。

## 8. 结论与下一步

**已确认：**
- UI 静态层不是“没做”，4 tab、模板、工具、导入、任务库、启停都是真实实现。
- 但“UI 33/33 done、G0–G5 全 PASS”是**任务/Gate 口径**，不等于当前 APK 的 1:1 交付状态；AT-UI-030 的骨架回归没有被 Gate 捕获。
- 全链路 E2E 还没有闭环：执行、触发、SignalHub、LLM、风控、证据均为 0 样本。

**建议下一步顺序：**
1. 修 `addLoading()` 骨架泄漏，补“加载结束后 skeleton 必须移除”的截图/UI 测试。
2. 用 arm64 真机复测冷/温启动；在此之前把启动 ANR 记为 ENV-BLOCKED，不写 PASS。
3. 把 `+` 入口切到平台编辑器，或明确标注“高级编辑（旧版）”；消除 `Cancel/完成` 混排。
4. 跑一条最小真实链路：导入 PK-01 → 启用常驻任务 → 启动服务 → 触发 → 运行记录 → 日志/收件箱 → 导出。
5. 再跑 SignalHub 测试信号和 LLM 测试连接；确认“只入队、不自动下单”。
6. 最后再更新 `PROGRESS.md` / `TRUTH.md` 的 Gate 口径，避免继续用“done”掩盖回归。

## 9. 证据索引

| 文件 | 内容 |
|---|---|
| `build/device-check/home.png` | 冷启动白屏 |
| `build/device-check/warm.png` | 温启动隐私政策 |
| `build/device-check/home2.png` | 首次真实工作台 |
| `build/device-check/u10-home2.png` | 隔离用户工作台（无 com.ln28 前台） |
| `build/device-check/tab-templates.png` | 模板包 3 PACKS / 9 TASKS |
| `build/device-check/tasks-after-import.png` | PK-01 导入后 4 TASKS / 1 GROUPS |
| `build/device-check/task-detail3.png` | 任务详情永久骨架 |
| `build/device-check/editor-resident.png` | 旧版“编辑任务信息”弹窗 |
| `build/device-check/tools2.png` | 工具页 / 服务卡 / 6 工具 |
| `build/device-check/relaunch6.png` | 启动服务面板（Shizuku / 辅助功能） |
| `build/device-check/u10-warm2.png` | 二次启动隐私正文空白 |
| `build/device-check/u10-tasks-imported.png` | 隔离用户 ANR |

## 10. 2026-12-02 复验补记（V03 / V04）

**V03 平台新建任务闭环**

- `PlatformTaskListSection` 的 `+`、空态“新建任务”以及 `PlatformPageFragment` 的 `QUICK_NEW` 均改为 `PlatformSubpageActivity.start(ctx, PlatformRoute.EDITOR)`，不再打开旧版 `TaskCreatorDialog`。
- `PlatformSubpageActivity.renderNewTaskEditor()` 提供名称、常驻/单次、描述、分组、订阅信号；`openNewTaskEditor()` 通过 `FlowEditorDialog.initBase(task, false)` 进入真实流程编辑器，完成后 `TaskCommandController.importTasks()` 持久化并路由到详情。
- 修复默认流程不可保存：`generateDefaultFlow()` 非快速新建路径原先生成空 `If` + 空 `Do`，`performStaticCheck()` 报“请在该规则内部添加子规则”。现改为 `When(contentChanged)` + `Do(等待 200ms 占位)`，占位动作带“请替换为实际操作”说明，任务可直接保存后再编辑。
- 设备复验（`emulator-5558`，新装 Debug APK）：新建任务 `V03Loop` → 编辑器显示默认流程 → 点击完成 → 详情页出现 `V03Loop`，流程为 `contentChanged` + 占位动作。证据：`docs/audit/evidence/ui-states/2026-12-02-v03-new-task-form.png`、`2026-12-02-v03-new-task-editor.png`、`2026-12-02-v03-task-created.png`。

**V04 隐私政策正文**

- `dialog_privacy_policy.xml` 的 WebView 由 `wrap_content` + `layout_constrainedHeight` 改为 `0dp` 高，顶部/底部约束到 `btn_ack`，保留上下 16dp 边距。
- 设备复验（`emulator-5558`，首次启动）：隐私正文完整可见；旋转横屏后正文仍可见。证据：`docs/audit/evidence/ui-states/2026-12-02-v04-privacy-policy.png`。

**结论**：V03/V04 从设备复验清单关闭；V01（启动性能/真机）、V05（watchdog 环境）、V06（arm64 ABI）与执行/触发/SignalHub/LLM/证据链 E2E 仍未关闭。
