# AutoTask Progress

<!-- progress:auto:begin -->
> **自动进度（唯一机器源）**：`workflow/progress-state.json`；生成 `node tools/progress.js`；校验 `node tools/progress.js --check`。
> HEAD `19770f6`（生成锚点）· tag `consolidation-2026-12-02` · TRACKED `1289`
> 任务图：`repo-consolidation` 14/14 done, 0 doing, 0 todo；`ui-1to1-closeout` 7/22 done, 6 doing, 9 todo
> Gate：G0 PASS / G1 PASS / G2 DOING / G3 TODO / G4 TODO / G5 TODO
> 指标：JVM 122 · lint 0/626 · 1:1 0/14 达标 · 加权 75.7%（源 `workflow/metrics.json`）
> 证据：入库 19/19 存在（冷启动必查）；本机 E0 2 个（构建产物，允许缺失）
<!-- progress:auto:end -->

> 唯一人读进度入口。机器状态见 `workflow/progress-state.json`（`node tools/progress.js` 生成，`--check` 校验）；数字以机器状态为准，本文件保留编排叙事。
> 不写工时、不写日期排期；只写 Wave / Gate / 任务状态 / 阻塞。
> 本文件只保留当前 Wave 与 R1–R3；旧轮次见文末历史，不再作为当前值。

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
- **总进度**：仓库收口 14 条中 14 done / 0 doing / 0 todo；UI 1:1 22 条中 7 done / 6 doing / 9 todo。旧 34 条任务图已从工作树移除，历史在 git，不再作为当前口径。
- **当前 Gate**：仓库收口 C0–C5 PASS。UI 1:1 G0 PASS、G1 PASS、G2 DOING（008–011、013–014 doing，012/015–022 todo）。
- **测试**：app 108 + engine 14 = 122 唯一用例，0 失败、0 跳过；`assembleDebug` PASS；APK 118,658,835 B。`check_presets` / `check_repo` / `check_repo_hygiene` / `check_root_whitelist` / `validate-dashboard` / `progress --check` / `check_freshness` / 两张 workflow validator 均已复跑。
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
- **治理**：P0 身份/注册/唯一性、P0.5 文档漂移、P1-01–05 数据/接口/证据契约、P2-01 组件登记、P2-02 图标映射已完成；P2 逐页截图/P3 视觉回归/P4 发布/备份仍开放；GAP 条目 29 PASS / 22 PARTIAL / 2 FAIL / 1 BLOCKED，治理条目简单折算 **74%**（不是交付度），标准判定仍 `PARTIAL`

## 2026-12-03 G1 收口 / G2 代码审计

- **G1 PASS**：`AT-1TO1-004/005/006/007` 全部 done。`PlatformSheet` 统一模板详情、任务更多/删除、保留策略、Signal 测试、运行重试、服务重启、立即运行确认；`PlatformFilterRow` 统一任务/模板/日志筛选；`PlatformChoiceSheet` 统一设置下拉；`Motion` 7 类有调用点；39/39 图标映射，`check_icon_map.js` PASS。
- **组件登记**：`registry/component-registry.json` 从 8 个扩到 15 个，12 PASS / 3 PARTIAL；P2-01 完成。
- **任务行资源化**：`item_task_row.xml` 成为生产任务行，Paging 适配器按 viewType inflate；`itemAnimator` 恢复 `DefaultItemAnimator`；`AT-1TO1-009` 代码完成，等 48/220 与 360/390/420 截图。
- **原型深补**：14/14 页均可切 long，14×6 = 84/84 状态可切换；这是原型能力，不等于生产 84/84。
- **当前三维口径（2026-12-03 复算）**：原型完整度 **100%**（14/14 页、84/84 态）；实际实现度 **79.3%**（14 页功能分均值，`prototype-manifest` 基线）；1:1 **51.3%**（14 页均值，0/14 达 10/10）。按旧权重 30/35/35 复算加权交付度 **75.7%**；看板已刷新为 75.7%，69% 只留在 R2 审计报告里，不能当当前值。
- **G2 代码审计**：008 工作台、010 模板/工具、011 详情均已有完整区块；011 的立即运行确认已改 `PlatformSheet`。四页标 doing；390 暗色已取得 templates / tasks / tools / inbox / logs 五张空态或停止态截图，但不足以关闭任务。
- **实测**：`:app:assembleDebug` PASS（全量 6m36s，最终增量重打 49s）；APK 118,658,835 B，SHA256 `34459F7EB445E772205B57B99665B9A70F7CFFC9CF3EEEA5F219D5B4EF4DA8BD`；JVM 122（app 108 + engine 14）0 失败，2026-12-03 01:28 最终重跑 122 用例 0 失败。
- **静态检查**：`:app:lintDebug` BUILD SUCCESSFUL（5m40s），`0 errors / 626 warnings`；626 条告警不阻塞 Gate，按存量治理，不冒充 0 warning。
- **设备**：`emulator-5554`（x86_64 / Android 16 / 390×844dp / 暗色）间歇可用；已取 5 页截图，详情、编辑器、运行详情与设置类子页未取。`cn.ln28.eventcontract.testpage` 等测试应用会抢占前台并禁用 AutoTask，详见 `docs/audit/2026-12-03-g2-device-verification.md`；1:1 仍 0/14。
- **图状态**：UI 1:1 22 条 = 7 done / 6 doing / 9 todo；G0 PASS、G1 PASS、G2 DOING；012 仍需页内真实流程树。

## 历史

- 2026-12-02 及更早的进度轮次：`docs/archive/PROGRESS-history-2026-12.md`（只读）。
