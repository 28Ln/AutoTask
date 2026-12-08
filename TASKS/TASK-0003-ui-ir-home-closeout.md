# TASK-0003：UI IR home 对齐收口

- 状态：`done`
- 完成范围：`home empty + 0-tasks @390x844 dark` 的 UI IR gate **PASS**；`home` 的 normal/running/loading/error/denied、360/420、light、fontScale、RTL、横屏、TalkBack 仍未覆盖，不计入 14 页 1:1 10/10。
- 基线：`main @ 8c11463`（工作区含 2026-12-04 UI IR 未提交改动）
- 关联：`docs/audit/2026-12-04-ui-alignment-workflow.md`、`design/final/contract/home.contract.json`、`workflow/ui-ir-align.ps1`

## 目标

把“HTML 原型无法稳定转生产、1:1 无法证明”落成一条可重复执行的页面级收口链路：先用 `home` 做 vertical slice，产出同状态、同视口、同 fixture 的 HTML/Android UI IR，跑出可复核的 diff 与 gate；只有 gate 真通过，才把 `home` 标成对齐完成，再扩到下一页面。

本轮先做任务化与基线复跑，再按用户“开始 workflow 执行”的指令完成 P4a（空态可见性 + 48dp）与 P4b（坐标/字号/结构对齐）。P4b 以 **16dp 页面 inset + brand 57dp** 统一，并以 brand 为 y 原点，gate 已到 `missing=0 / geometry=0 / touch=0`；剩余 2 个文案 WARN 不阻断。

## 验收

- [x] 任务卡存在，包含目标、验收、不做、证据、阶段清单，并登记到 `STATE.json`。
- [x] `python scripts/governance/check_core.py --json` 为 0 FAIL。
- [x] `workflow/ui-ir-align.ps1` 能用现有 `home empty + 0-tasks` 运行时 dump 复跑，产出 contract/HTML IR/Android IR/diff 四类证据。
- [x] gate 结果诚实记录：`comparable`、`missingSections`、`geometryMismatch`、`touchFailures html/android` 全部写进报告；失败时任务保持 `in_progress`。
- [x] 把 gate 结论同步到 `STATE.json`、`docs/00-canon/PROGRESS.md`、`workflow/ui-1to1-closeout-state.json`、`HANDOFF.md`。
- [x] P4a：empty 隐藏 `running/quick/inbox/recent/checks` 及其标题；空态/错误/running 按钮全部 48dp；HTML 品牌图标与空态按钮同步 48px。
- [x] P4a 复跑：`missingSections=0`、`touchFailures=0`、`check-ui-contract 19 PASS / 2 WARN / 0 FAIL`。
- [x] P4b：`geometryMismatch=0`（brand/hero/metrics/empty 全部 ≤4dp）；统一 16dp inset、brand 57dp、HTML/Android 生产字号（hero 31/14/10、metric 86、empty 223），并以 brand 为 y 原点。
- [x] gate 通过：`comparable=true`、`missingSections=0`、`geometryMismatch=0`、`touchFailures html=0/android=0`、`check-ui-contract 19 PASS / 2 WARN / 0 FAIL`、退出码 0；`textMismatchSections=2` 只作非阻断 WARN。
- [x] `home empty` 按本任务验收口径标成 `done`；但只覆盖 empty 390×844 dark，不把它写成 14 页 1:1 达标或全状态完成。
- [ ] 扩页前先冻结 `tasks` 的 contract/state/fixture；本轮不扩 14 页。

## 不做

- 本轮只做 `home empty` 的 bridge/geometry/state 收口；不覆盖 normal/running/loading/error/denied、360/420、light、fontScale、RTL、横屏、TalkBack。
- 不用 `minHeight`/`layout_height` 硬凑旧原型 209/114/67；P4b 是把原型升级到生产字号后按 section 高度对齐，不是裁切内容。
- 不改 `PROJECT.md` 产品意图、`.xtsk` schema。
- 不把 debug fixture 截图当生产证据；不伪造 PASS。
- 不做 14 页、不做全量 1:1 重构、不做 `tools/` 搬迁。
- 不 commit/push，除非另行确认。

## 证据

- 任务卡：`TASKS/TASK-0003-ui-ir-home-closeout.md`
- 首轮报告：`EVIDENCE/2026-12-04/task-0003/REPORT.md`
- 首轮 gate：`EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime/`
- P4 运行时 dump：`EVIDENCE/2026-12-04/task-0003/p4-runtime/android-home-empty-0tasks.xml`
- P4 空态截图：`EVIDENCE/2026-12-04/task-0003/p4-runtime/android-home-empty-390x844.png`
- P4 gate：`EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime-p4/`
- P4b gate（PASS）：`EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime-p4b/`
- P4b Android dump：`EVIDENCE/2026-12-04/task-0003/p4b/android-home-empty-0tasks.xml`
- P4b 截图：`EVIDENCE/2026-12-04/task-0003/p4b/html-home-empty-390x844-dark.png`、`EVIDENCE/2026-12-04/task-0003/p4b/android-home-empty-390x844.png`、`EVIDENCE/2026-12-04/task-0003/p4b/html-vs-android-empty-390.png`
- P4b normal 恢复：`EVIDENCE/2026-12-04/task-0003/p4b/android-home-normal-restored-390x844.png`

## 阶段清单

- [x] P0 任务冻结：建卡、登记 `STATE.json`、确认基线。
- [x] P1 核心门禁：`check_core.py` 0 FAIL。
- [x] P2 复跑 gate：contract + HTML IR + Android runtime IR + diff。
- [x] P3 归因：区分状态语义、坐标原点、48dp、文案/字体缺失。
- [x] P4a 修空态：empty 隐藏 running/quick/inbox/recent/checks；48dp；build + runtime 复抓。
- [x] P4b 修 bounds：统一坐标原点与字号口径，改 brand/hero/metrics/empty；geometry 到 0。
- [x] P5 收口：gate 到 0/0/0，更新证据与进度；再开 tasks。

优先级：P0–P5 已完成。下一步不是继续磨 home empty，而是把 `tasks` 冻结成同构 contract/state/fixture，再复制这条 gate；home 的全状态/多视口仍未覆盖。
