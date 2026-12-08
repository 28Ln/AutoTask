# AutoTask Progress

<!-- progress:auto:begin -->
> **自动进度（唯一机器源）**：`workflow/progress-state.json`；生成 `node tools/progress.js`；校验 `node tools/progress.js --check`。
> HEAD `a6000e0`（生成锚点）· tag `consolidation-2026-12-02` · TRACKED `1784`
> 任务图：`repo-consolidation` 14/14 done, 0 doing, 0 todo；`ui-1to1-closeout` 3/22 done, 10 doing, 9 todo
> Gate：G0 PASS / G1 DOING / G2 DOING / G2.5 PASS / G3 TODO / G4 TODO / G5 TODO
> 指标：JVM 129 · lint 0/626 · 1:1 0/14 达标 · 加权 75.7%（源 `workflow/metrics.json`）
> 证据：入库 25/25 存在（冷启动必查）；本机 E0 2 个（构建产物，允许缺失）
<!-- progress:auto:end -->

> 唯一人读进度入口。机器状态见 `workflow/progress-state.json`（`node tools/progress.js` 生成，`--check` 校验）；数字以机器状态为准，本文件保留编排叙事。
> 不写工时、不写日期排期；只写 Wave / Gate / 任务状态 / 阻塞。
> 本文件只保留当前 Wave 与 R1–R3；旧轮次见文末历史，不再作为当前值。

## 2026-12-03 R1 冻结盘点（完成）

- **冻结基线**：`main` @ `0540203`；工作区干净；`TRACKED 1282`（不含本文件）；tag `consolidation-2026-12-02` → `593220e`。
- **产出**：`docs/audit/2026-12-03-r1-freeze-inventory.md`，含受控文件、证据、数据来源、重复/冲突四张清单和关键文件哈希。
- **R1 结论**：事实源文件唯一，但当前值不唯一；证据 590（入库 190 / 本地 400）；看板、旧表格、机器状态仍停在 12-02；根目录受控文件干净，本地忽略杂物仍在。
- **边界**：R1 未改业务代码、未改任务图、未改 `tasker-engine`；下一阶段 R2 二次对抗，当时冻结 011/012。

## 2026-12-03 R2 二次对抗审计（完成，结果 FAIL）

- **方法**：干净克隆 R1 提交 `7f948a6`，不依赖本机缓存；机器、人工、冷启动、故障注入四路。
- **结果**：冷启动 FAIL；`progress --check` 在干净副本因构建产物缺失而失败；190/590 证据可见；看板仍 69%/51%；交接单仍指向 R1。
- **闸门**：任务状态、缺失证据、单指标漂移能拦住；根目录杂物、三处一致的旧数拦不住。
- **产出**：`docs/audit/2026-12-03-r2-adversarial-audit.md`；R3 输入清单见该文件 §5。

## 2026-12-03 R3 根级修复（完成）

- **唯一指标**：新增 `workflow/metrics.json`；`progress-state` / `PROGRESS` 自动块 / 看板 / CSV 从它派生；`tools/progress.js` 不再把旧 CSV 当输入。
- **证据分级**：入库 E1 19/19 冷启动必查；`app/build` 的 APK / lint 为 E0 本地，干净副本允许缺失。
- **根白名单**：`tools/check_root_whitelist.js`；`check_repo.js` G 段与 CI 都调用。
- **新鲜度**：`tools/check_freshness.js`；旧数字、过期 `as_of`、错误任务数 / 证据必须失败。
- **文档**：`TRUTH` 当前快照置顶、历史移入 `docs/archive/TRUTH-history-2026-12.md`；本文件只留当前与 R1–R3，旧轮次移入 `docs/archive/PROGRESS-history-2026-12.md`。

## 2026-12-03 R4 冷启动复审计（完成，PASS）

- **干净克隆**：`19770f6`，无 `build/`、无本机缓存；`progress --check`、`validate-dashboard`、`check_freshness`、`check_root_whitelist`、`check_repo`、`check_repo_hygiene`、`governance` 全 PASS。
- **冷启动**：入库证据 19/19；APK / lint 2 个 E0 本地缺失被允许；不再因构建产物失败。
- **故障注入 6/6 拦住**：根目录杂物、错任务状态、缺引用证据、单指标漂移、`as_of` 过期、三处一致旧数。
- **结论**：R2 四个硬伤关闭；根数据链可冷启动复现；业务冻结解除，下一件 011/012。
- **边界**：未改业务代码、任务图、`tasker-engine`；R4 不是 G2 通过，1:1 仍 0/14。

## 目标与蓝图

- **产品目标**：平台级自动化应用，核心是任务的定义 → 触发 → 执行 → 复用；事件合约只是高风险模板包，不占首页主叙事。
- **架构蓝图**：`docs/00-canon/BLUEPRINT.md` 的七层 + 任务包契约 / 执行契约 / 证据契约；目标信息架构为 Build / Run / Platform，当前 4 tab 由 D20 收敛。
- **UI 蓝图**：4 个一级入口 + 14 个路由；唯一设计基准 `design/final/autotask-ui-final-v2.html`，规格 `design/final/UI_SPEC.md`，构图契约 `design/final/ANDROID_1TO1_COMPOSITION.md`。
- **总进度**：仓库收口 14 条中 14 done / 0 doing / 0 todo；UI 1:1 22 条中 3 done / 10 doing / 9 todo。旧 34 条任务图已从工作树移除，历史在 git，不再作为当前口径。
- **当前 Gate**：仓库收口 C0–C5 PASS。UI 1:1 G0 PASS、G1 DOING（代码完成，截图证据未齐）、G2 DOING、G2.5 PASS（home empty 390 dark UI IR gate 已过）、G3–G5 TODO。
- **测试**：app 117 + engine 12 = 129 唯一用例，0 失败、0 跳过；`assembleDebug` PASS；APK 118,661,491 B。`check_presets` / `check_repo` / `check_repo_hygiene` / `check_root_whitelist` / `validate-dashboard` / `progress --check` / `check_freshness` / 两张 workflow validator 均已复跑。
- **分支与交付**：`main`；远端 `ssh://git@ssh.github.com:443/28Ln/AutoTask.git`；精确 HEAD 以 `git log -1` 为准，tag `consolidation-2026-12-02` 指向 `593220e`。旧 `delivery-2026-12-01` tag 保留为历史，不代表当前 1:1 结论。
- **blocked**：D01/D02/D03 需 arm64 真机；D20/D22/D23/D26 仍开放；D17/D18 已于 2026-12-03 关闭；1:1 逐页达标 0/14；`emulator-5554` 间歇可用且有 `com.ln28.*` 抢前台，G2 全量截图仍受阻。

## 当前状态

- **Wave**：UI 1:1 收口（G1 DOING / G2 DOING / G2.5 PASS）
- **Gate**：C0–C5 PASS；UI 1:1 G0 PASS、G1 DOING、G2 DOING、G2.5 PASS
- **任务图**：`workflow/repo-consolidation-tasks.json`（14 条）与 `workflow/ui-1to1-closeout-tasks.json`（22 条）是仅有的两张活跃图
- **仓库**：`TRACKED` 以最终提交后 `git ls-files | wc -l` 为准；根目录只保留 Gradle/README/AGENTS/CHANGELOG/CONTRIBUTING/LICENSE 入口
- **唯一设计**：`design/final/autotask-ui-final-v2.html`；旧 v1、A/B/C 变体、设计 zip、MANIFEST 已移除
- **可视化看板**：唯一 active 入口 `prototype/board/PROJECT-BASELINE.html`（数据源 `docs/board-data/*.json`，门禁 `python prototype/board/tools/board_gate.py --check`）；旧 `docs/board/AUTOTASK-BASELINE.html` 与 `docs/PROJECT_STATUS.html` 已于 2026-12-09 归档到 `docs/archive/board-20261208/`；机器快照 `docs/exports/AutoTask-progress-2026-12-02.csv`；`node tools/validate-dashboard.js` 保留 CSV↔metrics↔progress 等值检查
- **生产对齐**：PlatformSheet / PlatformFilterRow / PlatformChoiceSheet / Motion / 39 图标已接生产；任务行已资源化；14 页 1:1 仍 0/14，生产截图缺设备
- **治理**：P0 身份/注册/唯一性、P0.5 文档漂移、P1-01–05 数据/接口/证据契约、P2-01 组件登记、P2-02 图标映射已完成；P2 逐页截图/P3 视觉回归/P4 发布/备份仍开放；GAP 条目 29 PASS / 22 PARTIAL / 2 FAIL / 1 BLOCKED；2026-12-06 live `check_governance` 23/23 PASS；标准判定仍 `PARTIAL`。旧的 74% 简单折算不再使用。

## 2026-12-03 G1 代码完成 / 证据未齐

- **G1 代码完成**：`AT-1TO1-004/005/006/007` 代码完成，截图证据未齐，任务状态保持 doing。`PlatformSheet` 统一模板详情、任务更多/删除、保留策略、Signal 测试、运行重试、服务重启、立即运行确认；`PlatformFilterRow` 统一任务/模板/日志筛选；`PlatformChoiceSheet` 统一设置下拉；`Motion` 7 类有调用点；39/39 图标映射，`check_icon_map.js` PASS。
- **组件登记**：`registry/component-registry.json` 从 8 个扩到 15 个，12 PASS / 3 PARTIAL；P2-01 完成。
- **任务行资源化**：`item_task_row.xml` 成为生产任务行，Paging 适配器按 viewType inflate；`itemAnimator` 恢复 `DefaultItemAnimator`；`AT-1TO1-009` 代码完成，等 48/220 与 360/390/420 截图。
- **原型深补**：14/14 页均可切 long，14×6 = 84/84 状态可切换；这是原型能力，不等于生产 84/84。
- **当前三维口径（2026-12-03 复算）**：原型完整度 **100%**（14/14 页、84/84 态）；实际实现度 **79.3%**（14 页功能分均值，`prototype-manifest` 基线）；1:1 **51.3%**（14 页均值，0/14 达 10/10）。按旧权重 30/35/35 复算加权交付度 **75.7%**；看板已刷新为 75.7%，69% 只留在 R2 审计报告里，不能当当前值。
- **G2 代码审计**：008 工作台、010 模板/工具、011 详情均已有完整区块；011 的立即运行确认已改 `PlatformSheet`。四页标 doing；390 暗色已取得 templates / tasks / tools / inbox / logs 五张空态或停止态截图，但不足以关闭任务。
- **实测**：`:app:assembleDebug` PASS（全量 6m36s，最终增量重打 49s）；APK 118,658,835 B，SHA256 `34459F7EB445E772205B57B99665B9A70F7CFFC9CF3EEEA5F219D5B4EF4DA8BD`；JVM 122（app 108 + engine 14）0 失败，2026-12-03 01:28 最终重跑 122 用例 0 失败。
- **静态检查**：`:app:lintDebug` BUILD SUCCESSFUL（5m40s），`0 errors / 626 warnings`；626 条告警不阻塞 Gate，按存量治理，不冒充 0 warning。
- **设备**：`emulator-5554`（x86_64 / Android 16 / 390×844dp / 暗色）间歇可用；已取 5 页截图，详情、编辑器、运行详情与设置类子页未取。`cn.ln28.eventcontract.testpage` 等测试应用会抢占前台并禁用 AutoTask，详见 `docs/audit/2026-12-03-g2-device-verification.md`；1:1 仍 0/14。
- **图状态**：UI 1:1 22 条 = 3 done / 10 doing / 9 todo；G0 PASS、G1 DOING、G2 DOING、G2.5 PASS；012 仍需页内真实流程树。

## 2026-12-04 G2.5 UI IR 首轮

- **任务化**：新增 `TASKS/TASK-0003-ui-ir-home-closeout.md`，把 UI IR 对齐拆成 P0 任务冻结、P1 核心门禁、P2 gate 复跑、P3 归因、P4 修 home、P5 收口；本轮只执行 P0–P3，不改业务代码。
- **gate 复跑**：`home empty + 0-tasks`，390×844，dark；`workflow/ui-ir-align.ps1` 退出码 1，`comparable=true`。
- **失败项**：`missingSections=1`（`running` HTML 隐藏、Android 仍显示）；`geometryMismatch=4`（brand/hero/metrics/empty）；`touchFailures html=4 / android=4`；`check-ui-contract` 18 PASS / 2 WARN / 1 FAIL。
- **证据**：`EVIDENCE/2026-12-04/task-0003/REPORT.md`、`EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime/`、`EVIDENCE/2026-12-04/task-0003/gate-run.log`。
- **判定**：链路已从“不可比”进入“可比但失败”；home 仍未对齐，1:1 仍 0/14，不把 gate FAIL 写成 PASS。下一步按 TASK-0003 P4 修 `running` empty 可见性、3 个 40dp 按钮、4 个 bounds，再复跑。

## 2026-12-04 G2.5 P4a：home empty 可见性与 48dp

- **已改**：`PlatformWorkbenchSection.render()` 在 empty 时隐藏 `running/quick/inbox/recent/checks` 及标题；`renderLoading()/renderError()` 同步隐藏非当前 section；running 内按钮与 3 个 XML 按钮全部 `48dp`；HTML 品牌图标 32×32 → 48×48，空态按钮 34 → 48。
- **build**：`.\gradlew.bat :app:assembleDebug --console=plain` → `BUILD SUCCESSFUL`；APK 已装回 `emulator-5554`。
- **运行时**：debug fixture `files/ui_fixture.mode=empty` 抓 `uiautomator dump` + 截图；抓完删除 fixture，并重新抓 normal 确认恢复。证据见 `EVIDENCE/2026-12-04/task-0003/p4-runtime/`。
- **gate**：`comparable=true`；`missingSections=0`；`touchFailures html=0 / android=0`；`check-ui-contract 19 PASS / 2 WARN / 0 FAIL`；`geometryMismatch=4`（brand/hero/metrics/empty），退出码仍 1。
- **阻塞**：四个 bounds 是设计口径冲突，不是单点 bug：HTML hero 正文 9.5px / metric label 7px 低于 Android 14sp / 10sp；HTML brand 是 full-bleed，Android 页面有 20dp 横向 padding；HTML empty 是平面 section，Android 是卡片。先拍板“升级原型字号/是否 full-bleed”再改布局，不用 `minHeight` 硬凑。
- **判定（P4a 当轮）**：P4a 完成；当轮 P4b 未完成，后由 P4b 收口为 GATE PASS。1:1 仍 0/14，加权 75.7% 不是验收通过率。

## 2026-12-04 G2.5 P4b：home empty GATE PASS

- **设计口径**：统一 `16dp` 页面 inset；brand `57dp` 不再 full-bleed；HTML 升级到生产字号（hero 31/14/10、metrics 86、empty 223）；Android home padding 从 20/20 改 16/6。
- **坐标系**：contract 新增 `compare.yOriginSection=brand`；`diff-ir.js` 输出 normalized + raw bounds；`ui-ir-align.ps1` 从 contract 读原点，剔除 OS 状态栏/livebar 偏移。
- **可见性**：empty 下 `notification/running/quick/inbox/recent/checks` 两端都隐藏；`geometryUnavailable=6` 属预期，不是缺失。
- **gate**：`comparable=true`；`missingSections=0`；`geometryMismatch=0`；`touchFailures html=0 / android=0`；`check-ui-contract 19 PASS / 2 WARN / 0 FAIL`；`textMismatchSections=2`（非阻断）；**GATE PASS，exit 0**。
- **几何**：brand/hero/metrics/empty 的 Δx=0、Δy≤2、Δw≤4、Δh=0；brand 宽差 -4 在 4dp 阈值内。
- **证据**：`EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime-p4b/`、`p4b/html-vs-android-empty-390.png`、`REPORT.md §9`。
- **判定**：`TASK-0003` 按“home empty 390 dark”口径 `done`；1:1 仍 **0/14**，normal/running/loading/error/denied、360/420、light、fontScale、RTL、横屏、TalkBack 未覆盖。下一页面先冻结 `tasks` contract/state/fixture。

## 2026-12-05 G2.5 tasks normal GATE PASS

- **contract**：新增 `design/final/contract/tasks.contract.json`，8 个 section 全部有 `htmlSelector` + `androidIds`；`stateModel` 分 `screenState`/`dataFixture`；`compare.yOriginSection=head`；锁定 `normal + tasks48`（HTML `taskData` 48 条；Android `files/ui_fixture.mode=tasks48`）。
- **桥接键**：tasks 是 Kotlin 组装页，无 `fragment_tasks.xml`；在 `ids.xml` 加 14 个 `autotask_tasks_*`，并在 `PlatformTaskListSection` 赋 id（只加 id，不改语义）。
- **48dp**：`PlatformFilterRow` 36→48（tasks/templates/logs 共享）、header 管理按钮 40→48、group header 行/块 `minimumHeight=48`、outline 按钮 40→48、`task_more` 32→48、`task_switch` 40→48。
- **inset**：tasks 页根 padding 20→16dp，与 home slice / contract 一致。
- **原型**：新增 `PRODUCTION-SCALE TASKS` 段，把搜索/筛选/列表元信息/任务行/分组头/加载更多升级到 48dp 与生产字号，不用压缩 Android 字号。
- **gate**：`comparable=true`；`missingSections=0`；`geometryMismatch=0`；`touchFailures html=0 / android=0`；`check-ui-contract 21 PASS / 2 WARN / 0 FAIL`；`textMismatchSections=6`（HTML 样例任务 vs Android「示例任务 N」，内容差异，非阻断）；**GATE PASS，exit 0**。
- **几何**：head/search/filters/meta 的 Δx=0、Δy≤1、Δw=0、Δh≤1；`list/row` 是滚动区域，`clippedBottom=true`，只比 x/y/w。
- **证据**：`EVIDENCE/2026-12-05/task-0004/gate-tasks-normal-tasks48/`、`html-vs-android-tasks-normal-390.png`、`REPORT.md`。
- **判定**：`TASK-0004` 按“tasks normal + tasks48 390 dark”口径 `done`；`AT-1TO1-009` 仍 `doing`（五态、360/420、light、分页、首屏行数未做）；1:1 仍 **0/14**。

## 2026-12-05 G2.5 tasks empty GATE PASS

- **问题**：原型 `tasks?state=empty` 走通用全页 `state-layer`，隐藏 `meta/list` 并显示“没有匹配的任务”；Android 保留页头/搜索/筛选/计数，在列表内显示“还没有任务”。这是空态结构口径冲突，不是单点样式差。
- **原型修复**：新增 `renderTasksEmpty()`，保留 `head/search/filters/list`，计数归零（`0 TASKS · 0 GROUPS`、`0 个任务 · 已显示 0`、五个 chip 全 0），在 `#taskList` 内渲染 `.empty`；新增 `#tasks .empty` 生产口径（18/14、48dp 按钮、212px）和 `#taskList.empty-list` 448px。
- **contract**：`states.empty` 改为 `keep: head/search/filters/list`，`show: empty`，`hide: row/footer`；不再把 `list` 当成应隐藏 section。
- **gate**：`comparable=true`；`missingSections=0`；`geometryMismatch=0`；`touchFailures html=0 / android=0`；`check-ui-contract 21 PASS / 2 WARN / 0 FAIL`；`textMismatchSections=4`（管理按钮提取口径、搜索 placeholder、横向滚动第五个 chip、HTML 管理模式提示）；**GATE PASS，exit 0**。
- **几何**：head 54/53、search 48/48、filters 48/48、meta 31/31、list 448/448、empty 212/212；Δx=0、Δy≤1。
- **证据**：`EVIDENCE/2026-12-05/task-0004/gate-tasks-empty-0tasks/`、`html-vs-android-tasks-empty-390.png`、`REPORT.md §9`。
- **判定**：`TASK-0004` 扩展为“tasks normal + empty 两对 390 dark”；`AT-1TO1-009` 仍 `doing`（loading/error/denied、360/420、light、分页、首屏行数未做）；1:1 仍 **0/14**。



## 历史

- 2026-12-02 及更早的进度轮次：`docs/archive/PROGRESS-history-2026-12.md`（只读）。
