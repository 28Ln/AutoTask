# AutoTask Progress

<!-- progress:auto:begin -->
> **自动进度（唯一机器源）**：`workflow/progress-state.json`；生成 `node tools/progress.js`；校验 `node tools/progress.js --check`。
> HEAD `7f948a6`（生成锚点）· tag `consolidation-2026-12-02` · TRACKED `1284`
> 任务图：`repo-consolidation` 14/14 done, 0 doing, 0 todo；`ui-1to1-closeout` 7/22 done, 6 doing, 9 todo
> Gate：G0 PASS / G1 PASS / G2 DOING / G3 TODO / G4 TODO / G5 TODO
> 证据：21/21 存在；缺失 0
<!-- progress:auto:end -->

> 唯一人读进度入口。机器状态见 `workflow/progress-state.json`（`node tools/progress.js` 生成，`--check` 校验）；数字以机器状态为准，本文件保留编排叙事。
> 不写工时、不写日期排期；只写 Wave / Gate / 任务状态 / 阻塞。
> 最后更新：2026-12-03（G1 共享组件收口、G2 任务行/详情代码审计、原型 84/84 状态可切；设备截图仍阻塞）
> 设备复验：2026-12-01，发现 V01/V02 P0；UI Gate 交付结论为“条件通过 / 复验中”，见 `docs/audit/2026-12-01-device-verification.md`。

## 2026-12-03 R1 冻结盘点（完成）

- **冻结基线**：`main` @ `0540203`；工作区干净；`TRACKED 1282`（不含本文件）；tag `consolidation-2026-12-02` → `593220e`。
- **产出**：`docs/audit/2026-12-03-r1-freeze-inventory.md`，含受控文件、证据、数据来源、重复/冲突四张清单和关键文件哈希。
- **R1 结论**：事实源文件唯一，但当前值不唯一；证据 590（入库 190 / 本地 400）；看板、旧表格、机器状态仍停在 12-02；根目录受控文件干净，本地忽略杂物仍在。
- **边界**：R1 未改业务代码、未改任务图、未改 `tasker-engine`；下一阶段 R2 二次对抗，R4 前不恢复 011/012。

## 2026-12-03 R2 二次对抗审计（完成，结果 FAIL）

- **方法**：干净克隆 R1 提交 `7f948a6`，不依赖本机缓存；机器、人工、冷启动、故障注入四路。
- **结果**：冷启动 FAIL；`progress --check` 在干净副本因构建产物缺失而失败；190/590 证据可见；看板仍 69%/51%；交接单仍指向 R1。
- **闸门**：任务状态、缺失证据、单指标漂移能拦住；根目录杂物、三处一致的旧数拦不住。
- **产出**：`docs/audit/2026-12-03-r2-adversarial-audit.md`；R3 输入清单见该文件 §5。

## 目标与蓝图

- **产品目标**：平台级自动化应用，核心是任务的定义 → 触发 → 执行 → 复用；事件合约只是高风险模板包，不占首页主叙事。
- **架构蓝图**：`docs/00-canon/BLUEPRINT.md` 的七层 + 任务包契约 / 执行契约 / 证据契约；目标信息架构为 Build / Run / Platform，当前 4 tab 由 D20 收敛。
- **UI 蓝图**：4 个一级入口 + 14 个路由；唯一设计基准 `design/final/autotask-ui-final-v2.html`，规格 `design/final/UI_SPEC.md`，构图契约 `design/final/ANDROID_1TO1_COMPOSITION.md`。
- **总进度**：仓库收口 14 条中 14 done / 0 doing / 0 todo；UI 1:1 22 条中 7 done / 6 doing / 9 todo。旧 34 条任务图已从工作树移除，历史在 git，不再作为当前口径。
- **当前 Gate**：仓库收口 C0–C5 PASS。UI 1:1 G0 PASS、G1 PASS、G2 DOING（008–011、013–014 doing，012/015–022 todo）。
- **测试**：app 108 + engine 14 = 122 唯一用例，0 失败、0 跳过；`assembleDebug` PASS；APK 118,658,835 B。`check_presets` / `check_repo` / `check_repo_hygiene` / `validate-dashboard` / 两张 workflow validator 待最终重跑。
- **分支与交付**：`main`；远端 `ssh://git@ssh.github.com:443/28Ln/AutoTask.git`；精确 HEAD 以 `git log -1` 为准，tag `consolidation-2026-12-02` 指向 `593220e`。旧 `delivery-2026-12-01` tag 保留为历史，不代表当前 1:1 结论。
- **blocked**：D01/D02/D03 需 arm64 真机；D20/D22/D23/D26 仍开放；D17/D18 已于 2026-12-03 关闭；1:1 逐页达标 0/14；当前无 adb 设备，G2 截图阻塞。

## 当前状态

- **Wave**：UI 1:1 收口（G1 PASS / G2 DOING）
- **Gate**：C0–C5 PASS；UI 1:1 G0 PASS、G1 PASS、G2 DOING
- **任务图**：`workflow/repo-consolidation-tasks.json`（14 条）与 `workflow/ui-1to1-closeout-tasks.json`（22 条）是仅有的两张活跃图
- **仓库**：`TRACKED` 以最终提交后 `git ls-files | wc -l` 为准；根目录只保留 Gradle/README/AGENTS/CHANGELOG/CONTRIBUTING/LICENSE 入口
- **唯一设计**：`design/final/autotask-ui-final-v2.html`；旧 v1、A/B/C 变体、设计 zip、MANIFEST 已移除
- **可视化看板**：`docs/PROJECT_STATUS.html`；机器快照 `docs/exports/AutoTask-progress-2026-12-02.csv`；`node tools/validate-dashboard.js` 保证两边数字一致
- **生产对齐**：PlatformSheet / PlatformFilterRow / PlatformChoiceSheet / Motion / 39 图标已接生产；任务行已资源化；14 页 1:1 仍 0/14，生产截图缺设备
- **治理**：P0 身份/注册/唯一性、P0.5 文档漂移、P1-01–05 数据/接口/证据契约、P2-01 组件登记、P2-02 图标映射已完成；P2 逐页截图/P3 视觉回归/P4 发布/备份仍开放；GAP 条目 29 PASS / 22 PARTIAL / 2 FAIL / 1 BLOCKED，简单加权 **74%**，标准判定仍 `PARTIAL`

## 2026-12-03 G1 收口 / G2 代码审计（新增，优先于下方 12-02 手工数字）

- **G1 PASS**：`AT-1TO1-004/005/006/007` 全部 done。`PlatformSheet` 统一模板详情、任务更多/删除、保留策略、Signal 测试、运行重试、服务重启、立即运行确认；`PlatformFilterRow` 统一任务/模板/日志筛选；`PlatformChoiceSheet` 统一设置下拉；`Motion` 7 类有调用点；39/39 图标映射，`check_icon_map.js` PASS。
- **组件登记**：`registry/component-registry.json` 从 8 个扩到 15 个，12 PASS / 3 PARTIAL；P2-01 完成。
- **任务行资源化**：`item_task_row.xml` 成为生产任务行，Paging 适配器按 viewType inflate；`itemAnimator` 恢复 `DefaultItemAnimator`；`AT-1TO1-009` 代码完成，等 48/220 与 360/390/420 截图。
- **原型深补**：14/14 页均可切 long，14×6 = 84/84 状态可切换；这是原型能力，不等于生产 84/84。
- **当前三维口径（2026-12-03 复算）**：原型完整度 **100%**（14/14 页、84/84 态）；实际实现度 **79.3%**（14 页功能分均值，`prototype-manifest` 基线）；1:1 **51.3%**（14 页均值，0/14 达 10/10）。按旧权重 30/35/35 复算加权交付度 **75.7%**；看板仍停在 12-02 的 69%，待刷新，不能把 69% 当当前值。
- **G2 代码审计**：008 工作台、010 模板/工具、011 详情均已有完整区块；011 的立即运行确认已改 `PlatformSheet`。四页标 doing；390 暗色已取得 templates / tasks / tools / inbox / logs 五张空态或停止态截图，但不足以关闭任务。
- **实测**：`:app:assembleDebug` PASS（全量 6m36s，最终增量重打 49s）；APK 118,658,835 B，SHA256 `34459F7EB445E772205B57B99665B9A70F7CFFC9CF3EEEA5F219D5B4EF4DA8BD`；JVM 122（app 108 + engine 14）0 失败，2026-12-03 01:28 最终重跑 122 用例 0 失败。
- **静态检查**：`:app:lintDebug` BUILD SUCCESSFUL（5m40s），`0 errors / 626 warnings`；626 条告警不阻塞 Gate，按存量治理，不冒充 0 warning。
- **设备**：`emulator-5554`（x86_64 / Android 16 / 390×844dp / 暗色）间歇可用；已取 5 页截图，详情、编辑器、运行详情与设置类子页未取。`cn.ln28.eventcontract.testpage` 等测试应用会抢占前台并禁用 AutoTask，详见 `docs/audit/2026-12-03-g2-device-verification.md`；1:1 仍 0/14。
- **图状态**：UI 1:1 22 条 = 7 done / 6 doing / 9 todo；G0 PASS、G1 PASS、G2 DOING；012 仍需页内真实流程树。

## 2026-12-02 进度单一源（新增，优先于下方手工数字）

- **机器状态**：`workflow/progress-state.json`，由 `node tools/progress.js` 从两张活跃任务图、`ui-1to1-closeout-state.json`、Git HEAD/tag、证据路径和看板 CSV 生成。
- **人读进度**：本文件；自动块由同一脚本维护，`node tools/progress.js --check` 发现状态/任务数/证据/HEAD 漂移即失败。
- **口径**：仓库收口 14 条（14 done / 0 doing / 0 todo）、UI 1:1 3 done / 1 doing / 18 todo、G0 PASS / G1 DOING；1:1 0/14、真实 E2E 0 不变。
- **旧 59% 全链路作废**：不再把估算的 E2E 38% 写成已验证结果；真实 E2E 仍为 0 样本。
- **落地提交**：`319d5de`（进度机器源 + x86_64 debug）；`origin/main` 已同步。

## 2026-12-02 治理 P1-01（新增）

- **任务包结构**：`.xtsk` v2 可选顶层 `pkg`；`.xtsks` v2 可选 `manifest.json`；字段覆盖包 ID、包版本、最低/目标 App 版本、兼容区间、参数声明、权限、风险、签名位。
- **校验器**：`node tools/governance/validate_xtsk.js app/src/main/assets/presets.xtsks --self-test`；现有 5 个预置任务按 legacy v1 通过，自动生成 v2 bundle 与单任务 `pkg` 各通过；负向改坏 `files[0].sha256` 时退出码 1。
- **治理检查**：`check_governance` 新增第 19 项，`PASS 19 / WARNING 0 / FAIL 0`。
- **边界**：未改 App 导入/导出行为，未改 `tasker-engine` 语义；v2 清单读取接入在 P1-04 / P2。现有 5 个预置任务仍是 legacy v1，不因为本任务变成 v2。

## 2026-12-02 治理 P1-02（新增）

- **契约**：`docs/governance/schemas/signal.schema.json` 定义 `POST /signal`、`GET /poll`、`GET /healthz` 的请求/响应/错误码；`SignalContract.kt` 提供纯 Kotlin 的解析与响应构造，不依赖 Android。
- **生产接线**：`SignalHub.kt` 的 401/400/429/503/200、poll、healthz 全部改为调用 `SignalContract`，契约测试覆盖的是生产同一份构造逻辑，不是平行实现。
- **测试**：`SignalContractTest.kt` 17 例；全量 JVM app 108 + engine 14 = 122，0 失败、0 跳过。
- **治理检查**：`check_governance` 新增第 20 项 `signal contract`，`PASS 20 / WARNING 0 / FAIL 0`。
- **边界**：未改 `tasker-engine`；`SignalPage.kt` 仅因 `IncomingSignal` 上移改一处类型引用，无 UI 行为变化。
- **仍未完成**：`.xtsks` v2 清单尚未被 App 读取。

## 2026-12-02 治理 P1-03 / P1-04 / P1-05（新增）

- **P1-03 Agent 调用记录**：`docs/governance/AGENT-INVOCATION.md` 定义 request_id/task_id/caller/target/status/artifacts/evidence；`registry/invocation-log.jsonl` 已写 P1-01、P1-02、P1-03/04/05 三条真实委派；`check_governance` 第 21 项校验必填字段、唯一 request_id、artifact 存在。
- **P1-04 兼容矩阵**：`docs/governance/COMPATIBILITY.md` 记录 `.xtsk/.xtsks` v1/v2 × App `2.1.0-fusion` 的读取/写入/回滚；明确 `.xtsks` v2 的 `manifest.json` 仍未被 App 读取，签名只有结构位；`check_governance` 第 22 项校验。
- **P1-05 证据契约**：`docs/governance/EVIDENCE-CONTRACT.md` 定义 runId/traceId/taskId/signalId 四元组；`schemas/evidence.schema.json` + `examples/evidence-sample.json` 提供可校验样例；样例是合成的，真实执行链仍 0 样本；`check_governance` 第 23 项校验。
- **门禁**：`check_governance` `PASS 23 / WARNING 0 / FAIL 0`；`assembleDebug` PASS；JVM 122 用例 0 失败；`check_presets` / `check_repo` / `check_repo_hygiene` / `progress --check` / `validate-dashboard` / 两张任务图校验全 PASS。
- **P1 结论**：数据/接口/证据契约层完成；运行接入（runId/traceId、v2 清单读取）进入 P2/P3，不把契约写成已运行。

- **改动**：`app/build.gradle` 的 debug 变体在 `arm64-v8a` 之外加入 `x86_64`；release 仍只打 `arm64-v8a`。
- **实测**：`assembleDebug` PASS；APK `app/build/outputs/apk/debug/app-debug.apk`，118,647,256 B，SHA256 `2739E7F0C68AFC28AD70649AC4A8360FDE79358CDF2275762F944A44EFB6AE71`；包内已确认 `lib/arm64-v8a/*` 与 `lib/x86_64/*` 同时存在；JVM 强制重跑 app 91 + engine 14（debug/release 共 119 次执行）0 失败、0 跳过。
- **模拟器复验**：`adb install -r` 成功；平台壳 `PlatformMainActivity` 冷启动 `Status: ok`、`topResumedActivity` 正确、`uiautomator` 已读到工作台完整层级；首次 `screencap` 因 AVD 合成层卡住输出黑屏（旧 `MainActivity` 同样），`adb reboot` 后已抓到真实工作台截图 `docs/audit/evidence/1to1/g1/platform-shell-reboot-390x844.png`，确认应用本身可渲染。
- **意义**：x86_64 模拟器可原生安装/启动，不再只靠 arm64 翻译；真实 E2E 仍需在干净 AVD 上跑，arm64 交易链仍等真机。

## 2026-12-02 仓库收口（新增，优先于下方旧口径）

- **C0 清理**：旧设计变体、旧 `ui-platform-v2` 34 条任务图、旧 `repo-hygiene` 图、`delivery-state.json`、三份旧 Prompt、旧审计报告/导出/bundle、旧 cross-test/device-cycle 轮次已从工作树移除；历史保留在 git。
- **C1 生产对齐切片**：新增 `PlatformSheet`，模板包详情改为底部 sheet；accent/outline 按钮、24dp 顶圆角、handle、55–60% scrim；证据 `docs/audit/evidence/consolidation/template-sheet-{dark,light}-390x844.png`。
- **C2 canon/看板**：唯一 canon 五件套同步；`docs/PROJECT_STATUS.html` + `docs/exports/AutoTask-progress-2026-12-02.csv` 上线，`node tools/validate-dashboard.js` 对齐 12 项指标与 14 行页面。
- **C3 真实验收**：`assembleDebug`、app/engine JVM、`lintDebug` 全 PASS；`0 errors / 607 warnings`；全部门禁 PASS。
- **C4 分批交付**：`fc15a6c` 清理、`484d075` 生产切片、`48af897` canon/看板、`24858c5` C4 记录、`593220e` 加权公式修正；`origin/main` 同步，tag `consolidation-2026-12-02` 指向 `593220e`。
- **门禁**：`node tools/check_repo_hygiene.js` PASS（新增唯一原型、唯一任务图、禁止旧变体检查）；`node tools/check_repo.js` PASS；`repo-consolidation` validator PASS（14 任务、0 重复、0 依赖缺失、0 环）。
- **C4 历史构建**：`assembleDebug` PASS（3m40s）；APK 53,605,319 B，SHA256 `045B7A49...D5383`（C4 时点；x86_64 debug 后的当前包见上节）。
- **测试**：app 91 + engine 14 = 105（C4 时点；P1 后 app 108 + engine 14 = 122），0 失败、0 跳过；engine release 14 也 0 失败。
- **未完成（产品）**：UI 1:1 只完成模板包详情一个切片，004 仍 doing；005/007 未做；14 页 1:1 仍 0/14 达标（审计基线 51%）。仓库收口已完成，不等于产品完成。

## 2026-12-02 C5 最终收敛（完成）

- **分支**：`master` 经 `git merge-base --is-ancestor master main` 确认是 `main` 祖先；`main` 领先 92、`master` 领先 0；无需合并，已删除本地 `master`。
- **唯一真值**：`docs/00-canon/` + `docs/governance/` + 两张活跃任务图 + 唯一原型 + `docs/PROJECT_STATUS.html` 是当前口径；旧 30 任务 UI 计划与 UI v2 发布说明移入 `docs/archive/`。
- **文档同步**：P1 完成、JVM 122、治理 23 项、TRACKED 1197、C5 状态写入 canon / governance / README / dashboard；`master` 删除后不再作为分支候选。
- **门禁**：`assembleDebug` PASS；JVM 122（app 108 + engine 14）0 失败；lint 0 error / 607 warnings；`check_presets` / `validate_xtsk` / `check_repo` / `check_repo_hygiene` / `check_governance` / `progress --check` / `validate-dashboard` / 两张任务图 validator 全 PASS。
- **证据**：`docs/audit/2026-12-02-final-convergence.md`。
- **边界**：1:1 仍 0/14、真实 E2E 0 样本；C5 只证明仓库收敛，不证明产品“能生产”。


## 2026-12-01 设备复验（历史记录，不是当前 Gate）

> 以下段落记录当时的设备/审计事实；其中“34/34 done”“G0–G5 PASS”“交付 bundle”等是旧口径，已被 2026-12-02 仓库收口与 1:1 审计取代。当前结论只看本节以上内容与 `TRUTH.md`。

- **结论**：当前 APK 不是“UI 全完成 / 功能逻辑全完成”；全链路 E2E 未闭环。
- **三维评分（10 分制）**：原型完整度 **8.6/10（86%）**；实际实现度 **5.2/10（52%）**；原型↔实际 1:1 **6.4/10（64%）**；加权综合 **6.5/10（65%）**。
- **P0 / P1**：V01 冷启动 20.4s + ANR、温启动 14s（原环境含 `com.ln28.*` watchdog）；V02 任务详情/编辑器永久骨架（`PlatformSubpageActivity.kt:798`）；V03 `+` 回退旧版“编辑任务信息”弹窗（2026-12-02 已关闭）；V04 二次启动隐私正文空白（2026-12-02 已关闭）；V05 `com.ln28.*` watchdog 抢前台/停用 AutoTask；V06 仅 arm64 APK，x86_64 模拟器只能翻译运行。
- **AT-UI-033 已修复并复验**：`addLoading()` 改为返回同时包含 skeleton 与加载文案的容器，调用方 `removeView(loading)` 一次移除；任务详情、流程编辑器加载完成后均无永久骨架。证据：`docs/audit/evidence/ui-states/2026-12-01-detail-loaded.png`、`2026-12-01-editor-loaded.png`。
- **环境清理后启动复测**：卸载 `com.ln28.platformcore_server*` / `com.ln28.android_native` 后，冷启动 `TotalTime 9124ms`、温启动 `1824ms`，未再出现 ANR；仍不能替代 arm64 真机结论。
- **已实测通过**：4 个主 Tab、工作台真实数据、模板 3 包 9 任务、PK-01 导入 4 任务、任务库启停、任务详情、流程编辑器入口、工具页/服务启动面板。
- **未实测通过**：引擎启动、任务执行、触发、风控收件箱、SignalHub、LLM、运行日志/证据、导出/分享、暗色/横屏/动效。
- **环境限制**：`emulator-5554` 为 `x86_64`，APK 仅 `arm64-v8a`；启动 ANR 不能直接外推为 arm64 真机结论，但 D01–D03 仍不能关闭，不能把模拟器“能打开”当 E3。
- **详细证据**：`docs/audit/2026-12-01-device-verification.md`；截图与 logcat 在 `build/device-check/`。

## 2026-12-02 V03 / V04 复验

- **V03 已关闭**：`PlatformTaskListSection` 的 `+`、空态“新建任务”和 `PlatformPageFragment` 的 `QUICK_NEW` 统一切到 `PlatformRoute.EDITOR`；`PlatformSubpageActivity` 新建表单 → `FlowEditorDialog` → `TaskCommandController.importTasks()` → 详情页已跑通。默认流程由空 `If` + 空 `Do` 改为 `When(contentChanged)` + `Do(200ms 占位动作)`，避免静态检查“请在该规则内部添加子规则”阻塞保存。设备：`emulator-5558`，新建 `V03Loop` 成功，详情显示 `2 STEPS`。
- **V04 已关闭**：`dialog_privacy_policy.xml` WebView 改 `0dp` 高 + 上下约束；首次启动正文完整，旋转横屏正文仍可见。
- **证据**：`docs/audit/evidence/ui-states/2026-12-02-v03-new-task-form.png`、`2026-12-02-v03-new-task-editor.png`、`2026-12-02-v03-task-created.png`、`2026-12-02-v04-privacy-policy.png`。
- **仍未关闭**：V01 启动性能/arm64 真机、V05 `com.ln28.*` watchdog、V06 仅 arm64 APK；执行/触发/SignalHub/LLM/证据链 E2E 仍为 0 样本。

## 2026-12-02 原型 ↔ 实际 1:1 审计（新增，优先于上方旧评分）

- **结论：不通过。** 三维 10 分制：原型完整度 **9.0**（90%）、实际实现度 **7.0**（70%）、1:1 **5.0**（50%）；加权综合 **6.9/10（69%）**。**旧全链路 59% 估算作废**：公式把“真实 E2E 38%”当成已测量值，但真实 E2E 仍为 0 样本；当前只能报页面链路 73%，不能报全链路百分比。
- **资源结论**：29 个语义色、间距/圆角/尺寸、19/19 starter、4/4 导航图标存在；但 39 个原型图标使用点只映射 4 个，8 个 keyframes 只落地 1 个 pulse，15 个 sheet 没有同构底部弹层，骨架仅 3/14 页。
- **硬缺口**：模板包详情是默认紫色 `MaterialAlertDialog`；流程编辑器页只有摘要+旧弹窗入口；`Motion.kt` 四个动效方法 0 调用，任务行 `itemAnimator=null`；390dp 下 `TODAY RUNS` 换行、livebar 贴边。
- **口径纠偏**：`AT-UI-019/030/032` 的 done 是任务图口径；`AT-UI-030` 所称“10 子页 + 任务库骨架”实际为 3 页；`UI_STATE_MATRIX.md` 的“无骨架/无展开/无横屏资源”已被当前 HEAD 推翻。
- **证据**：`docs/audit/2026-12-02-prototype-1to1-audit.md`；逐页截图 `docs/audit/evidence/ui-states/2026-12-02-actual-*.png`；首页对照 `2026-12-02-compare-home-390x844-dark.png`。
- **验收线**：按“评分必须至少 10 分”的硬门槛，本轮 0/14 页 1:1 达标，不能签收，不把 6.9 写成 10。

### 2026-12-02 1:1 收口任务图 G0（新增）

- **任务图**：`workflow/ui-1to1-closeout-tasks.json`（22 条）+ `workflow/ui-1to1-closeout.yaml`（G0–G5）；构图契约 `design/final/ANDROID_1TO1_COMPOSITION.md`。
- **G0 done**：`AT-1TO1-001` 构图契约；`AT-1TO1-002` livebar/4 指标/主题切换；`AT-1TO1-003` 字阶与 micro 纠偏。证据：`docs/audit/evidence/1to1/g0/home-empty-{dark,light}-390x844.png`、`home-empty-dark-360x800.png`、`home-empty-dark-420x900.png`。
- **G0 实测**：390 暗/亮、360、420 四张截图；livebar 四段可见（360 仅末尾省略），指标标签 `RUNS/SUCCESS/INBOX/RESIDENT` 单行，值 22sp；主题切换写入 `night_mode=2`。
- **门禁（G0 时点）**：`assembleDebug` PASS；app JVM 91 + engine 14 = 105 用例 PASS（P1 后为 122）；`check_presets` / `check_repo` / `check_repo_hygiene` / workflow validator PASS；`TRACKED: 1252`。
- **下一批 READY**：`AT-1TO1-004`（Sheet/Dialog）、`AT-1TO1-005`（chips/下拉）、`AT-1TO1-007`（39 图标映射）。

> 下方“2026-12-01 最终交付收口”保留为历史记录；其中“UI 33/33 done / G0–G5 全 PASS”是任务/Gate 口径，不代表当前 APK 的 1:1 交付状态。

## 2026-12-01 最终交付收口

| 项 | 结果 | 证据 |
|---|---|---|
| 构建 | PASS | `assembleDebug`；APK 53,605,239 B，SHA256 `A6D6E26173A52F8B7E668776BE7A5BF29CD925C0A4D676DCEA356CF38FD260C4` |
| JVM | PASS | app 91 + engine 14 = 105 唯一，0 失败 |
| Lint | PASS | 0 error / 606 warning |
| 门禁 | PASS | `check_presets` / `check_repo` / `check_repo_hygiene` |
| 交叉矩阵 | 条件通过 | 90 条：48 PASS / 42 ENV-BLOCKED / 0 FAIL |
| 证据 | 完成 | 11 段链路 + `docs/audit/evidence/`；设计包 80 entries |
| 交付 | 完成 | tag `delivery-2026-12-01`；APK + 完整历史 bundle |
| 业务 E3 | 未完成 | D01/D02/D03 需 arm64 真机 + 币安 |
| 推送 | 失败（已实测） | `git push origin main --tags` → `Permission denied`（28Ln 非协作者） |

## 已完成

- [x] H0：`docs/00-canon/` 四件套（`BLUEPRINT` / `TRUTH` / `LEDGER` / `PROGRESS`）与根 `AGENTS.md`
- [x] H0：审计材料归档、债务表迁入 `docs/exports/`、`.idea` 从索引移除
- [x] H0：`tools/check_repo_hygiene.js` 与 `workflow/repo-hygiene` 任务图
- [x] H1：AI 规则收敛为单一 `AGENTS.md`；`.claude` / `.agents` 不入库
- [x] H2：`AppConfig` / `AppLogger` / `AppError` 基础代码；LLM/Signal/UI hint 默认值收敛
- [x] H3：模块边界审计；`tasker-engine` 真实 Android library 依赖写入 `LEDGER` D26
- [x] H3：UI workflow 收敛到 `workflow/ui-platform-v2.yaml`；30 条任务移除 `estimate`；旧 24 条交接归档
- [x] H3：旧平台变体归档；`design/ui-variants` 因浏览器占用保留原位并标记只读
- [x] H3：`RH-011` 生成物清理：build 499.7MB → 0.14MB；clean 后重建 APK PASS；最终 clean
- [x] H4：基线构建/测试 PASS（283 tasks，42 JVM，0 失败）
- [x] H4：`RH-013` 总门禁 PASS（`TRACKED: 792`；check_repo / check_presets / check_repo_hygiene 全过）
- [x] UI-G0：`AT-UI-001` 4 项 IA、14 路由、旧 5 tab 映射与术语表写入 `UI_SPEC`
- [x] UI-G0：`AT-UI-002` tokens 复制进 app；亮/暗语义色、字号、触控与字体 fallback 可编译
- [x] UI-G0：`EntryRouterActivity` 按 `ui_platform_v2` 切换旧/新壳；外部 `.xtsk/.xtsks` VIEW 仍走旧壳
- [x] UI-G0：`PlatformMainActivity` 可启动 4 tab 新壳；工作台/任务/模板/工具页接真实数据；状态条绑定真实服务开关
- [x] UI-G0：`AT-UI-027` 七个只读 Repository 落地：Task / Run / Inbox / Service / Template / Signal / LLM
- [x] UI-G0：`PlatformUiState` 聚合加载；Live Bar 队列数改由真实收件箱状态驱动
- [x] UI-G0：工作台与工具页显示真实“任务/运行/待确认”摘要；任务页显示真实任务列表，模板页显示真实模板包
- [x] UI-G0：工具页增加收件箱待确认（分组/信号/金额/TTL）与最近运行（状态/耗时）只读预览
- [x] UI-G0：收件箱 TTL 与 risk `SignalHub` 真实清理窗口对齐；金额从真实信号参数读取
- [x] UI-G0：新增 6 条 JVM 用例（Repository 映射、运行快照、TTL、状态计数、模板可用性、运行模式路由），app 34 + engine 14 共 48，0 失败
- [x] UI-G0：`AT-UI-025` `TaskCommandController` 抽出解析/SAF 扫描/导入/导出/分享文件准备/启停/删除
- [x] UI-G0：`AT-UI-025` `TaskRunMode` / `resolveRunMode` 收口“常驻启停 / 单次进任务助手”路由；旧壳 `requestToggleTask` 与任务页共用
- [x] UI-G0：`AT-UI-025` 新壳工具页加入真实“导入任务 / 导出全部”入口；任务页加入行级运行/启停、分享、删除
- [x] UI-G0：`AT-UI-025` 编译、48 JVM、`assembleDebug`、`check_presets` / `check_repo` / `check_repo_hygiene`、工作流校验全过；APK 49,282,890 bytes
- [x] UI-G0：`AT-UI-000` 旧壳 5 tab / 新壳 4 tab 均实际启动；`ui_platform_v2` 读写切换与“切换回旧版 UI”回滚验证通过
- [x] UI-G0：新壳任务页读取真实 9 条任务；行级启停（启用/停用）、分享系统选择器、删除后重建、工具页导入确认与导出全部均实机通过
- [x] UI-G0：新壳工具页导出 `autotask-1795838981290.xtsks`（5,884 bytes）；导入确认 9 条任务，重复导入返回 0 个新增；删除后从归档恢复回 9 条
- [x] UI-G0：工作台真实计数“任务 9 · 运行 0 · 待确认 0”，Live Bar `QUEUE 0`；模板页真实 3 个模板包；任务/收件箱/运行预览均来自 `PlatformUiState`
- [x] UI-G0：修复新壳直接调用 `TaskStorage.loadAllTasks()` 前未预载 `AppletOptionFactory` 的启动 bug，避免任务文件被误命名为 `.xtsk.brk`
- [x] UI-G0：修复 `RunRepository` 对未注册任务调用 `getAllSnapshots()` 的 `IndexOutOfBoundsException`；新增回归用例
- [x] UI-G0：`ServiceStarterDialog` 解耦 `MainActivity` / `MainViewModel`，旧壳与新壳均可用；单次任务“立即运行”实机拉起服务面板不再崩溃
- [x] UI-G0：最终 `49 JVM`（app 35 + engine 14）0 失败；`check_presets` / `check_repo` / `check_repo_hygiene` / workflow validate 全过；APK 49,283,286 bytes
- [x] UI-G0：G0 5/5 done；`tasker-engine` diff 为空；旧壳行为保留，新壳可回滚
- [x] UI-G1：`AT-UI-003` 新壳 4 tab / 旧壳 5 tab 回滚边界保持；Live Bar A11Y/ENGINE/SIGNAL/QUEUE 四项全部 `clickable=true`，分别进入权限、工具 tab、SignalHub、收件箱。
- [x] UI-G1：`AT-UI-003` 新增 `PlatformSubpageActivity` 与 `activity_autotask_subpage.xml`；三个子页均隐藏底部导航，Toolbar 返回/系统返回回平台壳。
- [x] UI-G1：`AT-UI-003` 权限页真实检查 A11Y/通知/电池优化/Shizuku；SignalHub 页显示运行态、`http://127.0.0.1:8765/signal`、分组数与开关；收件箱空态正确。
- [x] UI-G1：`AT-UI-003` 亮/暗首页、权限页、收件箱、SignalHub 截图存 `build/ui-evidence/g1-*.png`；首页 G1 kicker 与真实计数“任务 9 · 运行 0 · 待确认 0”可见。
- [x] UI-G1：`AT-UI-003` 50 JVM（app 36 + engine 14）0 失败；`assembleDebug` PASS，APK 49,294,384 bytes；四道门禁全 PASS。

- [x] UI-G1：`AT-UI-026` `PlatformRoute` 落地 14 路由（4 primary + 10 subpage）；`PlatformSubpageActivity` 10 子页消费真实状态；子页隐藏底栏，Toolbar/系统返回回平台壳。
- [x] UI-G1：`AT-UI-026` `autotask://tasks/{id}`、`autotask://run/{traceId}`、`autotask://inbox` 冷启动均打开目标页；非法 id 的运行页显示“找不到这次运行”，不崩溃。
- [x] UI-G1：`AT-UI-026` 深链冷启动截图 `g1-deeplink-inbox.png` / `g1-deeplink-task-v2.png` / `g1-deeplink-run.png`；任务详情、只读流程弹窗、日志、设置、LLM、设计规范逐页截图存 `build/ui-evidence/g1-*-026*.png`。
- [x] UI-G1：`AT-UI-026` 任务行四个按钮挤压导致“删除”竖排的问题已改为整卡可点进详情 + 三按钮；详情分组空值改显示“未分组”。
- [x] UI-G1：`AT-UI-026` 4 tab 切换后任务页滚动位置逐字节截图一致；`offscreenPageLimit=3` 保留 fragment 实例；筛选条件 UI 属 `AT-UI-005`，尚未落地。
- [x] UI-G1：`AT-UI-026` 实际 37 JVM（app 9 + engine 28）0 失败；`:app:assembleDebug` PASS，APK 49,321,548 bytes，SHA256 `2114E2459ABE43D6C05A8DF8B5E3924F67FD9EA66DB0BF310D31825BB3952803`；四道门禁全 PASS。
- [x] UI-G1：`AT-UI-017` `DesignSystemView` + `fragment_design_system.xml` 落地；色板（29 个 `@color`，含 alpha 以 `#AARRGGBB` 显示）、字体（9 个 style 与 sp）、间距（11 个 dp）、圆角（8 个 dp，pill 单独样例）、组件状态（加载/空/错误）、动效（8 个 `@integer`）六块齐全，且每项直接读资源。
- [x] UI-G1：`AT-UI-017` 把旧 `renderSystem()` 的错误 token 值改为 `tokens.json` 实际值：display 30sp / h1 24 / h2 18 / h3 16 / body 14 / bodySmall 12 / label 12 / mono 12 / micro 10；radius 4/6/8/12/14/18/24/999dp。
- [x] UI-G1：`AT-UI-017` 状态卡可交互：加载骨架、空态“去运行任务”Toast、错误态“重试”回加载再回错误；动效 pulse 读 `@integer/autotask_motion_pulse`，animator scale=0 时显示“不播放，直接显示最终态”。
- [x] UI-G1：`AT-UI-017` 从平台设置“设计规范”进入，系统返回回平台设置；亮/暗截图 `g1-017-final-*.png` 与 `g1-017-final-back-settings.png` 存 `build/ui-evidence/`。
- [x] UI-G1：`AT-UI-017` 最终 JVM 65（app 37 + engine 28）0 失败；`:app:assembleDebug` PASS，APK 49,327,863 bytes，SHA256 `0FF60554E3864969FBBA1961323FF90B3EC8114ED8107D282D59109F1195DE36`；四道门禁全 PASS。
- [x] UI-G1：`AT-UI-003` 修复系统深色切换重建 Activity：`PlatformMainActivity` / `PlatformSubpageActivity` 声明 `android:configChanges="uiMode"` 并自行重建内容树；子页保留滚动位置，主壳按 tab 保存/恢复滚动。实测设计页深/亮窗口 id 均 `8a4a4b8`、主壳 `2f1378d`，ActivityRecord 未变，页面未回顶。
- [x] UI-G1：390×844 与 360dp 宽复验：任务页无横向滚动，三按钮“启停/分享/删除”不截断；截图 `g1-390x844-tasks.png` / `g1-360-tasks.png`。
- [x] UI-G1：按 `UI_SPEC §7.2` 修正 `AutoTask.Text.BodySmall` 到 `autotask_text_2`，亮色对 bg/surface 对比 6.47:1 / 7.21:1；token 值不改。设计 starter 同步。
- [x] UI-G1：最终构建 65 JVM（app 37 + engine 28）0 失败；四道门禁 PASS；APK 49,327,919 bytes，SHA256 `160275F07826DA70A1D7A2DADAAE6905E2AB21916F45EB3F102D16354DCC8F89`；已安装 `emulator-5554`。

### G2 已完成（2026-11-29）

- [x] `AT-UI-004` 工作台 done：running fixture 计时 `00:19 → 00:46`（`g2-004-running-A.png` / `g2-004-running-B.png`）；亮色 empty / idle / error 为 `g2-004-empty.png` / `g2-004-idle.png` / `g2-004-error.png`；暗色 error 为 `g2-004-error-dark.png`。Hero、4 指标、正在执行、快速开始、收件箱、最近运行、平台检查齐全。
- [x] `AT-UI-006` 任务详情 done：真实任务详情亮色首屏/底部 `g2-006-detail-light-top.png` / `g2-006-detail-light-bottom.png`，暗色首屏 `g2-006-detail-dark-top.png`；状态、元数据、触发方式、执行流程、底部操作均来自真实 `PlatformUiState` / `TaskStorage`。
- [x] `AT-UI-007` 流程编辑器 done：亮/暗编辑器壳与真实 183 applet 流程弹窗 `g2-007-editor-light.png` / `g2-007-flow-editor-dialog-light.png` / `g2-007-flow-editor-dialog-dark.png`；节点编辑 `BN_PROBE_OK`→`BN_PROBE_OKX` 后保存，返回详情且更新时间变为 `11-29 05:27:58`（`g2-007-save-roundtrip-detail.png`）。同时修复旧 checksum 文件删除、`TaskStorage` 替换与路由回详情；失败不再假报“已保存”。
- [x] `AT-UI-005` 任务库 done：真实 9 任务/2 分组、200ms 搜索、筛选计数、分组折叠/二次确认、批量启停/删除二次确认均实机验证（`g2-005-real9-after-paging.png`）；48 条/6 分组 `g2-005-tasks48.png`、220 条/6 分组 `g2-005-tasks220.png`。
- [x] `AT-UI-005` Paging3 落地：新增 `androidx.paging:paging-runtime-ktx:3.2.1` + `recyclerview:1.3.2`；任务页改为「固定头 + RecyclerView」结构，`PagingSource` 按 `PAGE_SIZE=14` 供页，`PagingDataAdapter` 增量提交；`>200` 条自动走 Paging3，`≤200` 条保留原分组/加载更多路径。
- [x] `AT-UI-005` Paging3 证据：`g2-005-paging-first.png` 首屏 `220 TASKS · 6 GROUPS`、`已分页加载 28 · 每页 14`；滚动后 `g2-005-paging-scrolled.png` 头部/搜索/筛选不动、列表滚到 `示例任务 66–96`、`已分页加载 56`；logcat `PlatformTasksPaging` 记录 `page=0 rows=0..14` → `page=1 14..28` → `page=2 28..42` → `page=3 42..56 of 226`，证明按页追加、不整表重建。
- [x] G2 构建与门禁：`:app:testDebugUnitTest :tasker-engine:test :app:assembleDebug` BUILD SUCCESSFUL；51 个唯一 JVM（app 37 + engine 14）0 失败；APK 52,442,874 bytes；`check_presets` / `check_repo` / `check_repo_hygiene` / workflow validator 全 PASS。
- [x] **G2 Gate PASS**：004/005/006/007 全 done，亮/暗、空/错/加载、长列表、返回栈证据齐全；owner 在“做到 100%、不允许阻塞”指令中预授权连续过 Gate。

## G3 已完成（2026-11-29）

- [x] `AT-UI-008` 模板包 done：`TemplatesPage`（`ui/platform/pages/`）落地 PK-01/02/03、事件合约第 3 包红色高风险、筛选计数、包详情 sheet、冲突三策略（默认保留两者）、内置 `.xtsks` 安装 + 从文件导入；新增 `task/import/TaskImporter`（`plan` 纯函数 + `apply` 落盘 + 改名重算 checksum）。**真机端到端**：PK-01 IMPORT → 任务文件 9 → 13，工作台计数“13 个任务”；证据 `g3-008-templates.png` / `g3-008-templates-sheet.png` / `g3-008-import-result.png`。
- [x] `AT-UI-009` 工具与服务卡 done：`ToolsPage` 服务卡 UPTIME/QUEUE/TODAY + RUNNING/DEGRADED/STOPPED、6 工具网格、4 平台服务、设计资源、数据运维、重启确认；`ServiceState` 增加 `startTimestamp/uptimeMs`。证据 `g3-009-tools.png`。
- [x] `AT-UI-010` 收件箱 done：`InboxPage` HIGH RISK / SENSITIVE 分组、逐条 checkbox（无全选）、5 秒撤销窗口、TTL、金额“不是模拟金额”、最近处理；新增 `InboxConfirmController`（延迟提交状态机，撤销窗口内不执行）。空态证据 `g3-010-inbox.png`；选择/撤销/过期逻辑 7 条 JVM 单测。
- [x] `AT-UI-011` 运行日志 done：`LogsPage` 保留说明、5 筛选带计数、首屏 14 行、加载更多、空/错态主动作。证据 `g3-011-logs.png`（真实 0 条空态 + 去任务库）。
- [x] `AT-UI-012` 运行详情 done：`RunPage` 结果卡、按真实步数的时间线（失败步红底高亮）、Trace ID 复制、快照占位、从失败步重试确认（创建新运行不覆盖）。证据 `g3-012-run.png`（无运行时的“找不到这次运行”态）。
- [x] `AT-UI-013` 平台设置 done：`SettingsPage` 主题三态 / 密度 / 动效即时生效、运行与服务、数据与记录（日志/快照保留、SAF 导入导出）、关于、回滚；新增 `Preferences.uiDensityCompact/uiMotionEnabled/logRetentionDays/snapshotRetentionDays`。**真机**：亮/暗切换同一 `ActivityRecord`（未重启），暗色 `g3-013-settings.png`、亮色 `g3-013-settings-light.png`。
- [x] `AT-UI-014` 权限与自启动 done：`PermissionsPage` 4 项「用途/拒绝影响/操作」、顶部单一待处理提示、重新检测进度与结果、不责备文案。证据 `g3-014-permissions.png`（4 卡 PENDING/OK/OPTIONAL + 顶部“通知权限未开启”横幅）。
- [x] `AT-UI-015` SignalHub done：`SignalPage` endpoint 复制/发送测试、token 掩码+二次确认复制、开关、最近 10 条（`SignalState.recent` + risk `recentRecords` 只读）、安全边界、接口；测试信号只入队、绝不触发真实下单。证据 `g3-015-signal.png`。
- [x] `AT-UI-016` LLM 动作 done：`LlmPage` Provider/Model/Endpoint/Key（掩码）、测试连接（真实 `LlmClient.chat`）、保存校验、隐私边界、2 applet 用法、编辑器入口。证据 `g3-016-llm.png`（Provider 分段、model `qwen2.5vl:7b`、endpoint、Key 掩码“未配置”、测试/保存、隐私边界、2 APPLETS）。
- [x] G3 构建与门禁：`:app:testDebugUnitTest :tasker-engine:test :app:assembleDebug` BUILD SUCCESSFUL；app JVM 49（+12 新用例）0 失败；APK 48,497,987 bytes；`check_presets` / `check_repo` / `check_repo_hygiene` / workflow validator 全 PASS；`git diff tasker-engine` 为空。
- [x] **G3 Gate PASS**：14 路由可达；模板导入 `.xtsks`、冲突默认保留两者；收件箱无全选、逐条确认、5s 撤销、TTL；日志→运行→失败步重试；测试信号不触发真实订单；LLM 仅显式节点发送。

## 封板记录（2026-11-29）

- **分支**：`main`（原 `feature/ui-platform-v2` 改名）；本地 `master` 保留在 `d7e5211`，与 `origin/master` 相差 10 个提交。
- **工作区**：`git status --porcelain` 为空；未提交项 0。
- **提交**：

| SHA | 提交 | 规模 |
|---|---|---|
| `44aef3d` | `chore(repo)` 仓库卫生 + canon/AGENTS/workflow/门禁脚本 | 247 files |
| `bf6782e` | `design(ui)` 最终原型方案 A + tokens/UI_SPEC/previews/android 包/ui-kit | 73 files |
| `8b399a4` | `feat(ui)` `ui_platform_v2` 新壳 + 14 路由 + Paging3 + fixture | 77 files |
| `8be57f8` | `feat(engine)` SignalCore / DumpUiTree / TaskImporter / 修复 / 测试 | 22 files |
| `HEAD` | `docs(canon)` 封板回填：分支、提交清单、G3 证据、D09 关闭 | 5 files |

- **基线 tag**：`pre-seal-2026-11-29` → `d7e5211`（封板前状态，可回滚）。
- **验证**：`assembleDebug` + JVM 77 次执行（63 唯一用例）0 失败；`check_presets` / `check_repo` / `check_repo_hygiene` / workflow validator PASS。
- **清理**：`assists-log` 144、`.idea` 11、`.agents` 7、`.claude` 7、`debug.keystore` 2、`skills-lock.json` 1 已移出版本库；两份重复审计文档（`docs/AUDIT_PROMPT.md` / `docs/AUDIT_REPORT.md`）已由 `docs/exports/` 取代，不再跟踪。

## 历史：G4 任务（已全部 PASS）

1. `AT-UI-018` 亮/暗主题 QA（14 路由 × 2 截图）
2. `AT-UI-019` 动效与 reduced motion
3. `AT-UI-020` 大数据与长列表性能
4. `AT-UI-030` 14 页边界态补齐（骨架/空/错误/权限）
5. `AT-UI-031` 横竖屏与 360/390/420 三档适配
6. `AT-UI-032` 详情、日志、编辑器展开/收起

## G4 硬化（2026-11-30，已完成）

- [x] **AT-UI-018 亮/暗主题 QA done**：28 张亮/暗当前构建截图（14 路由 × 2，全部前台校验 PASS）：`docs/audit/evidence/theme/`；对比度 14 组全 PASS（正文 6.47–10.51:1、标题 14.8–18:1）：`docs/audit/evidence/theme/contrast.csv`；平台代码硬编码 hex = 0。工具：`tools/audit/capture-theme.ps1`、`tools/audit/check-contrast.js`。
- [x] **AT-UI-019 动效 done**：`ui/motion/Motion.kt`（ContainerTransform 340 / FadeThrough 300 / ElevationScale）；reduced-motion 双重判定；证据 `docs/audit/evidence/motion/reduced-motion-permissions.png`
- [x] **AT-UI-020 性能 done**：搜索 200ms 防抖、>200 走 Paging3(pageSize 14)、DiffUtil payload、日志 14/页；E3 `perf/tasks220-fixture.png`（220 TASKS·每页14·首屏6行）、`perf/logs2000.png`（2000·已显示1440）
- [x] **AT-UI-021 长期运行 done**：`ui/platform/states/RunLiveness.kt` 中断态（running 超 5min→已中断）；FGS 通知/uptime 核对；证据 `reliability/service-started.png`；FGS 横幅 E3 记 ENV-BLOCKED
- [x] **AT-UI-022 A11y/文案 done**：对比 14/14、1.3x 无截断 `a11y/tasks-font-1.3x.png`、48dp、非色彩编码、文案结构
- [x] **AT-UI-030 边界态 done**：`PlatformPageKit.skeleton()` 接 10 子页 + 任务库；`PermissionsPage.renderCheckFailed()`；证据 `states/`
- [x] **AT-UI-031 横竖屏 done**：values-land 导航 64→48dp、状态栏占位 0；layout-land auto 标签；14 横屏 `layout/*-landscape.png` + 360/420
- [x] **AT-UI-032 展开收起 done**：`ui/platform/states/ExpandState.kt`（单开/切换/恢复）+ 4 JVM；detail recent 卡展开
- [x] **AT-UI-028 测试套件 done**：JVM 78 唯一（app 64 + engine 14）0 失败；`PlatformRouteTest` 7 用例；connected 5 测试 0 失败
- [x] **G4 Gate PASS**：build/test/lint/四门禁 PASS；G4 9/9 tasks done — 2026-11-30

### G5 已完成（2026-11-30）

- [x] **AT-UI-023 资源落地**：design/final/android/README.md 逐文件映射；ICON_MAP 4 icon 一致；Material3 组件全用
- [x] **AT-UI-024 回归与回滚**：JVM 78 唯一 0 失败；connected 5 测试 0 失败；默认 false 新装即旧 5 tab（old-shell-fresh-install.png）
- [x] **AT-UI-029 灰度/监控/回滚**：FeatureFlags(override>本地>默认) + PlatformMetrics + `docs/archive/RELEASE_UI_PLATFORM_V2.md` 四阶段回滚（历史）
- [x] **G5 Gate PASS**：build/test/lint/四门禁 PASS；33/33 done — 2026-11-30

## 阶段 3 · 交付审计 + RSI（已完成，条件可交付）

- **起点**：`main` @ `f73aac6`（封板后卫生复核），工作区干净；UI 21/30 done、Gate 4/6 PASS。
- **推送阻塞**：`28Ln` 非 `xjunz/AutoTask` 协作者（`git push` → `Permission denied`），fork 不存在；`origin` 已改 `ssh://git@ssh.github.com:443/xjunz/AutoTask.git`（SSH over 443 为唯一可用传输）。提交留本地，待写权限授权。
- **已落地自动化**：`workflow/rsi.ps1` / `device-cycle.ps1` / `cross-test.ps1` / `gen-cross-matrix.js` / `gen-scorecard.js` / `gen-inventory.js` + `workflow/GOAL-20261130.md`。
- **RSI round-1**（`rsi.ps1 -Round 1`）：build PASS / test PASS（63 唯一）/ **lint FAIL 4 error** / scorecard 0.00。
- **RSI round-2**（`rsi.ps1 -Round 2`）：build PASS / test PASS（**64 唯一，app 50 + engine 14**）/ **lint 0 error** / 四门禁 PASS / scorecard **0.32**。
- **本轮修复（4 个 lint error + 1 回归测试）**：`InboxConfirmController.kt:124` removeLast(API35)→removeAt；`themes_autotask.xml` windowLightNavigationBar→`values-v27`；manifest CAMERA 补 `uses-feature`；`QUERY_ALL_PACKAGES` 加 `tools:ignore`；新增 `settleRecordsCappedAtTwentyKeepingNewest`。
- **审计产出**：`docs/audit/{REPORT.md,inventory.csv,cross-matrix.csv,scorecard.md,scorecard.csv,tech-debt.md,five-perspective.md,evidence/}`；`docs/{DEMO.md,RELEASE.md}`。
- **未完成**：安全 P0×3（阻塞 arm64 真机）、P1×10；必测 12 条 E3；综合分 0.32 远低于 4.0 Gate。
- **设备 E3 环境阻塞（实测）**：`emulator-5554` 冷启 ~30s、`com.ln28` 自重启测试台抢占前台并禁用 `top.xjunz.tasker`、系统 `system_server` ANR；`cross-test.ps1` 自动用例标 ENV-BLOCKED，不用伪截图充 E3；已还原测试期 `pm disable-user` 的 7 个 ln28 包与 `top.xjunz.tasker`。详见 `docs/audit/REPORT.md §6`。

## 风险 / 环境限制（当前 blocked：D01/D02/D03）

- `emulator-5554` 上的 `cn.ln28.eventcontract` EventContract 测试台会反复安装、抢占前台、改 `wm size/density`，长时间连续截图不稳定；`pm disable-user` + 短窗口取证可完成关键截图。本轮已恢复原始 9 个任务文件，并删除临时 `5e726b60.xtsk`。
- 历史：旧 UI 图 G1 三任务已 done、owner 批准；当前 1:1 图 G1 仍 DOING，以 `workflow/ui-1to1-closeout-tasks.json` 为准，不能把旧 G1 写成当前 Gate PASS。
- 工作区已在 2026-11-29 封板清零；后续每轮改动必须当轮提交，禁止再累积未入库修复。D09 已关闭。
- `design/ui-variants` 被浏览器占用，未物理移动；只读，不再扩展。
- `RH-014` 旧路径已修正为 `workflow/ui-platform-v2.yaml`；无第二份 UI 任务图。
- `AT-UI-003` / `UI_SPEC §10.4` 已按“新壳 4 tab、旧 MainActivity 5 tab 回滚”修正。
- `AT-UI-026` 的“筛选状态保留”依赖 `AT-UI-005`；本轮只验证滚动位置保留，不把筛选 UI 的缺失算作 026 已完成项。
- 当前 JVM 实际 **122 个唯一用例（app 108 + engine 14，0 失败，0 跳过）**；engine debug/release 双跑，执行次数高于唯一数。历史 105（app 91 + engine 14）、42/49/50/51/63/64 口径不复用；D08 已关闭。

## 变更记录

| 时间 | 事件 | 证据 |
|---|---|---|
| 2026-11-28 | 建立 canon 四件套与 AGENTS.md | 本目录文件 |
| 2026-11-28 | 债务台账从审计工作簿导入 | `LEDGER.md` 26 + 12 |
| 2026-11-28 | H2 基础代码落地并强制重跑构建 | 283 tasks / 6m55s / 42 tests |
| 2026-11-28 | 生成物清理与 clean 后重建 | 499.7MB → 0.14MB；APK 45.4MB；最终 clean |
| 2026-11-28 | UI workflow 收敛到根 `workflow/` | `ui-platform-v2.yaml` / 30 tasks / 0 estimate |
| 2026-11-28 | 旧 24 条设计交接与平台变体归档 | `design/archive/2026-11-ui-design/`、`2026-11-ui-variants/` |
| 2026-11-28 | UI 解锁并启动 G0；feature flag / 4 tab 空壳落地 | `feature/ui-platform-v2`；`assembleDebug` PASS；42 JVM PASS |
| 2026-11-28 | `AT-UI-027` 数据契约落地 | 7 Repository + `PlatformUiState`；app 33 + engine 14 = 47 JVM PASS；mock 搜索无命中 |
| 2026-11-28 | `AT-UI-025` 命令层落地 | `TaskCommandController`；旧壳导入/导出/分享/启停/删除委托；新壳工具页导入/导出；47 JVM PASS；APK 49,270,322 bytes |
| 2026-11-28 | `AT-UI-025` / `AT-UI-027` 新壳页面接真实数据 | `TaskRunMode` + `resolveRunMode`；任务页 `PlatformTaskListSection`；模板页 `PlatformTemplateListSection`；工具页收件箱/运行预览；48 JVM PASS；APK 49,282,890 bytes |
| 2026-11-28 | 新壳实机验收与运行时 bug 修复 | `emulator-5554`；旧/新壳启动、9 任务、启停/分享/删除/导入/导出/回滚；修复 registry 预载、RunRepository 越界、ServiceStarterDialog 依赖；49 JVM PASS；APK 49,283,286 bytes |
| 2026-11-28 | G0 关闭 | `AT-UI-000/001/002/025/027` done；UI 5/30；G1 READY |
| 2026-11-28 | `AT-UI-026` 路由/返回栈/深链收口 | 14 路由；3 深链冷启动；4 tab 滚动保留；37 JVM；APK 49,321,548 bytes；四道门禁 PASS |
| 2026-11-28 | `AT-UI-017` 设计规范页收口 | 六块 token 全量资源化；状态可交互；返回设置；亮/暗截图；65 JVM；APK 49,327,863 bytes；G1 tasks 3/3 done，Gate 待审批 |
| 2026-11-28 | G1 主题切换缺口收口 | `uiMode` 自处理；主壳 `2f1378d` / 子页 `8a4a4b8` 切深浅均未变；子页滚动保留；390×844 / 360dp 无横向截断；BodySmall 对比 6.47/7.21:1；65 JVM；APK 49,327,919 bytes |
| 2026-11-28 | 任务图编码事故恢复 | 从归档 24 任务 base 重建 30 tasks，回填 8 done 与 000/002/003/017/025/026/027 文件范围；validator 0 重复/0 缺失/无环，READY 6 |
| 2026-11-28 | G1 owner 批准，G2 解锁 | `PROGRESS` G1 PASS；UI 8/30 done；G2 004/005 doing |
| 2026-11-29 | G2 状态核对与证据标注 | 任务图 `AT-UI-007` `todo`→`doing`；8 done / 4 doing / 18 todo；`g2-006-detail-fixed` / `g2-005-sim-tasks48,220` / `g2-004-sim-error` 标为无效证据，待补 |
| 2026-11-28 | `AT-UI-004` 工作台首版 | 真实指标/正在执行/快速开始/收件箱/最近运行/平台检查；亮暗、空态、STOPPED、IDLE、指标进 LOGS、编辑器入口截图 |
| 2026-11-28 | `AT-UI-005` 任务库首版 | 200ms 搜索、筛选计数、分组折叠/二次确认、分页、行状态/健康度/快启、批量与删除二次确认；实机截图 `g2-005-*.png`；JVM 与四道门禁 PASS |
| 2026-11-29 | `AT-UI-006` 详情 + `AT-UI-007` 编辑器接线 | `renderDetail`/`renderEditor` 重写为真实页面；`FlowSteps` 从 `XTask.flow` 摊平；分享/运行确认/保存接线；真机首屏截图 `g2-006-detail-top.png`；65 JVM + 四道门禁 PASS |
| 2026-11-29 | `AT-UI-004` 运行/空/IDLE/错误态 + `DebugStateFixtures` | debug-only fixture（不进 src/main，release 解析为 null）；running 计时 01:51→02:07；`g2-004-sim-*.png`（SIMULATED） |
| 2026-11-29 | G2 补证与 004/006/007 收口 | 004 running 00:19→00:46、亮/暗错误态；006 亮/暗真实详情；007 节点编辑→保存→回详情（更新时间 11-29 05:27:58）；任务图 11 done / 1 doing / 18 todo；005 仍缺 Paging3 |
| 2026-11-30 | 封板后卫生复核：归档 G2/HANDOVER 旧报告、exports README 收敛、文档日期与 JVM 口径统一 | `docs/archive/2026-11-ui-seal/`；TRACKED 996；门禁 PASS |
| 2026-11-29 | 封板：main 分支 4 提交（44aef3d/bf6782e/8b399a4/8be57f8），工作区清零；基线 tag pre-seal-2026-11-29 | `git status` 空；PROGRESS 封板记录 |
| 2026-11-29 | G3 收口（008–016）与 TRUTH 回填 | 12 张 `g3-*.png`；63 唯一 JVM；APK 48,497,987 bytes |
| 2026-11-29 | `AT-UI-005` Paging3 落地，G2 PASS | `paging-runtime-ktx:3.2.1`；任务页固定头 + RecyclerView + `PagingSource`/`PagingDataAdapter`；220 条首屏 14、滚动按页追加（logcat page0→3）；12 done / 0 doing / 18 todo；51 JVM、四道门禁 PASS；APK 52,442,874 bytes |








| 2026-11-30 | 最终原型 v2：14 页六态（空/骨架/错误/权限/长内容）、360/390/420、横屏、展开收起、DEV 面板 | `design/final/autotask-ui-final-v2.html`；`design/final/UI_STATE_MATRIX.md`；`docs/audit/evidence/ui-states/*.png` |
| 2026-11-30 | 任务图扩展为 33 条（G4 新增 030/031/032）；输出全量交付 Prompt；设计包重打为 71 entries | `workflow/AUTOTASK_CLAUDE_CODE_FULL_DELIVERY_PROMPT.md`；`design/final/MANIFEST.json` |

| 2026-12-01 | 安全/可靠性收口：D04–D08、D10–D16、D19、D21、D24/D25、D27/D28 共 18 条关闭 | `LEDGER.md` §2.1；app 91 + engine 14 = 105 唯一用例 0 失败；lint 0 error；交叉矩阵 90 条 / 48 PASS / 42 ENV-BLOCKED / 0 FAIL；评分 4.03 |
