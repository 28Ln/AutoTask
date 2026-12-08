# HANDOFF

## 2026-12-09 QT 模板壳封板（唯一 active 看板 + 唯一数据源 + 唯一 URL）

- 分支/commit：`main`；起点 `7ecd1f6`（CI #38 绿）→ 本批原子提交：`d465030`（数据迁移+旧板归档+门径改道）、`d363226`（新板 prototype/board 29 文件）、`9be7717`（当日证据）、`f354709`（旧看板 HTML 删除侧）+ 本批收尾提交（发布/回执/STATE/HANDOFF/STATUS）。
- 做了什么：
  - **唯一 active 入口**：`prototype/board/PROJECT-BASELINE.html`（QT 脱敏壳落地；去掉 BOARD_DATA + 项目名归一化 + 空白归一化后与模板**逐字符相等**，仅 3 条 ALLOWED-DIFF：项目名占位、叙事数据钩子、响应式防溢出补丁）。六视图 / CSS 变量 / inspector / 过滤器 / hash 路由 / 移动端断点全保留；QT 专属文案 14 处改成数据驱动。
  - **旧板归档**：`docs/board/` 整目录 + `docs/PROJECT_STATUS.html` → `docs/archive/board-20261208/`（`git mv`，无删除）；`docs/board/README.md` 仅 redirect；`validate-dashboard.js` 改为"旧 HTML 已归档"模式（保留 CSV↔metrics↔progress 等值 + redirect 存在性）。
  - **唯一数据源**：`docs/board/data` → `docs/board-data`（733 数值叶 100% `_provenance`）；`prototype/board/data/source-registry.json` 215 条字段映射（canonical 路径 + as_of + status），覆盖 sample 203 个标量叶 100%；生成器只在内存适配六键，**不落第二套数值 JSON**。
  - **门禁加严**：`prototype/board/tools/board_gate.py` 12 项（壳结构 SHA / manifest=磁盘 / alignment=契约 / page=data / 每面 source+screenshot / 缩略图本地且**发布可打包** / 无死链 / 唯一 active 入口 / 唯一 URL / online=local SHA / 0 accepted→Not Ready / 总分 NOT MEASURED）。
  - **发布**：复用 `app_17kk1xmnbmb`，release `7716991912502840322` finished，`file_count=20`（1 HTML + 18 PNG），线上 `index.html` sha = 本地 sha = `43496E31…5A29`。
  - **抓到一个真缺陷并修掉**：新壳图片路径只在 `window.BOARD_DATA` 的 JS 里，首轮发布只打包 2 个文件（`file_count=2`），线上会全裂图。修法：生成器在 `</body>` 前输出 18 条隐藏静态 `<img src>` 资产索引（按 sample 引用生成），`board_gate` check6 新增"发布可打包性"断言（旧 HTML 实测 FAIL=18、新 HTML PASS=0）。
- 证明了什么（证据都在 `EVIDENCE/2026-12-09/`）：
  - `board_gate --check` **PASS=11/WARN=0/FAIL=0**；`validate_data --check` **733/733**；`refresh --check` / `generate --check` / `refresh_board --check` 全 exit 0。
  - 12 张渲染（6 路由 × 1440×1000 / 390×844）：0 console / 0 page error / 0 裂图 / 0 横向溢出（`shell/assertions.json`）。
  - fresh clone（HEAD + 工作树补丁）内 gate **11/0/1/0**、generate exit 0（`fresh-clone-gate.txt`）。
  - 线上包解包 + 本地渲染：18 图 0 裂 0 console、Not Ready / NOT MEASURED 均在、无溢出（`publish/`）。
  - 独立只读审计（`audit/C-AUDIT-01.md`）：分母 63=23+21+16+3、20/41/2、契约 14/63、G1–G5=2/2/3/0/0、30/28/2、19/450、治理 56.4、链路 43.7 全部独立复算命中；壳 SHA 独立重算复现。
- 没做什么 / 卡在哪：
  - **P0≤3 未达成**：`governance.blockers=6`；真实 P0 任务口径 17 个里 done 3 / doing 6 / todo 8（未完成 14）。这是产品侧现实，看板按事实显示 Not Ready。
  - **总分/原型分仍 NOT MEASURED**；`accepted=0`；`formal_release_ready` / `controlled_handoff_ready` 仍 false。
  - 4 个 measured sheet 的截图已补拍进包，但 canonical `surfaces.json.screenshot` 未回填（维护者权限）。
  - `profile.gate.p0_failed` 字段名与口径不符（实为 blockers 计数），本轮只标注不改 schema。
  - 真机仍 offline；G4 仅 AVD 测 19/450；像素 SSIM 三对 0.629/0.581/0.732 仍 <0.97。
- 下一步 3 件：
  1. 补 fixture 能力（原型任务数 fixture、App loading/denied 持久态）→ 解锁剩余 431 个 G4 格。
  2. 统一 chrome/字体/fixture 后重跑像素校准，≥0.97 才把 `thresholds.json` 转正。
  3. 回填 4 个 sheet 的 canonical screenshot；logs/inbox 立 G1/G2 契约、templates 补 G4。
- 下一个 AI 必须先跑：
  ```powershell
  python prototype/board/tools/board_gate.py --check
  python tools/board/refresh.py --check
  python tools/board/validate_data.py --check
  python prototype/board/tools/refresh_board.py --check
  python scripts/governance/check_core.py --json
  node tools/governance/check_governance.js
  node tools/check_freshness.js
  node tools/validate-dashboard.js
  ```
  然后读 `EVIDENCE/2026-12-09/RECEIPT.md`（一页回执：唯一入口/唯一分数/分子分母/P0/线上=本地/未证据项）。

## 2026-12-08 V1.1：唯一信源 + 一键刷新 + 测量补课（收口）

- 分支/commit：`main`；起点 `a35d282`（CI #37 绿）→ 本批（原子提交见下）。
- 做了什么：
  - **A 唯一信源**：`docs/board/SOURCE-OF-TRUTH.md`（每个当前数字 → 唯一来源字段/命令 → as_of → status；三层关系：repo+EVIDENCE → data JSON → HTML）；`tools/board/validate_data.py`（枚举数值叶子，要求 `_provenance` 100% 覆盖）；5 个 data JSON 加 `_provenance`（674 个数值叶逐条登记）。并行口径清理：`workflow/metrics.json` 标 `status=historical` + `superseded_by`，`GAP-ANALYSIS.md` 加"2026-12-03 历史快照"banner，`TRUTH.md` 加显示源指针（4 处最小改动）。`COMMIT-PLAN.md §4` 六条待决项**全部裁决**（重复证据保留并登记同哈希、本机路径本轮不脱敏、12-04 纳入证据批、LF→CRLF 整文件随主题提交）。
  - **B 一键更新**：`tools/board/refresh.py`（采集 pulse → 合并派生数据（保留 `_provenance`、补 `_inputs`）→ 重建 HTML → 4 道门禁 → 业务 diff 摘要；`--check` 只算不写；幂等）；**head 语义改为"数据测量时的 commit"**，新鲜度改按 `_inputs` sha256 判定（`tools/check_freshness.js` 重写：metrics 降级 historical、board `_inputs` digest 门禁、head 仅 ancestor 校验）；`docs/board/REFRESH.md`；CI 新增防漂移 step（`refresh --check && validate_data --check && generate_baseline --check`，本地 exit 0）。
  - **C 测量补课**：AVD（BusBench_Clean / android-36，390×844）补测 G4 → **5/50 状态、19/450 = 4.2%**（home 5/250 = 2.0%、tasks 14/200 = 7.0%），两页仍 FAIL；45 格逐格原因入 `state-manifest.json`（不可渲染 35 / 无运行时 10）。像素 3 对同态同视口 SSIM = **0.629 / 0.581 / 0.732**，全部 <0.97 → 阈值**不转正**，保持 provisional。templates 立正式契约 + G3（12 锚点 / 10 bound / 2 exempt），全仓 **30 锚点 / 28 bound / 2 exempt**。`installer_signed`：本地测试 keystore 签 release 测试包（39,625,702 B），`apksigner verify` 通过（v2=true），证书 SHA-256 `E7B8BA0C…6F72AC6` 入账，keystore 与密码不入库。
  - **D 交付**：看板发布到 **https://tcnn6hxs2924.doubao.link/app/app_17kk1xmnbmb**（app_id `app_17kk1xmnbmb`，登记在 `docs/board/PUBLISH.md`，复发布必须带同一 app_id）。
- 证明了什么：
  - `refresh.py --check` exit 0、连跑两次**业务 diff 0**、HTML 字节数确定；`validate_data --check` 674/674 100%；`generate_baseline --check` **42 PASS / 0 FAIL**；`check_core` ok(20/0/0)；`check_governance` 23/23；`check_freshness` PASS（并演示"篡改输入 → FAIL → refresh → PASS"）。
  - TASK 卡状态改变 → 一条 `refresh.py` 让看板计数从 56 变 55，回滚后恢复 56（一条命令更新看板已证）。
  - G4 的 19/450 与像素 3 对 SSIM 都是真跑出来的，含截图、dump、IR、diff 与复现命令。
- 没做什么 / 卡在哪：
  - 剩余 **45 个 G4 状态不可测**：原型只有 `state=` 无任务数 fixture（`taskData` 硬编码 48 行），App debug fixture 只有 `empty/idle/running/tasks48/tasks220/logs2000/error`，无 1/12、无 loading/denied 持久态。
  - **像素未转正**：0.97 在三对全图对比下不可达，差异来自 chrome（状态栏/底部导航）、约 16–20px 纵向偏移、字体族、fixture 数据不同；先统一 chrome/字体/数据再校准。
  - `formal_release_ready` / `controlled_handoff_ready` 仍 **false**（无上架密钥、无 release notes/回滚路径、无第二操作者独立验收）。
  - templates G4 未测（无运行时 IR）；logs / inbox 仍是 DRAFT。
- 下一步 3 件：
  1. 补 fixture 能力（原型任务数 fixture + App loading/denied 持久态），解锁剩余 45 格后重跑 G4。
  2. 统一 chrome/字体/fixture 数据后重做像素校准，≥0.97 才把 `thresholds.json` 的 `status` 从 `provisional_uncalibrated` 改正式。
  3. logs/inbox 立 G2 契约 + templates 补 G4 运行时 IR；同时补 `formal_release_ready` 缺的四件（上架密钥、release notes、回滚路径、干净设备安装验证）。
- 下一个 AI 必须先跑：
  ```powershell
  python tools/board/refresh.py --check
  python tools/board/validate_data.py --check
  python docs/board/generate_baseline.py --check
  python scripts/governance/check_core.py --json
  node tools/governance/check_governance.js
  node tools/check_freshness.js
  python tools/ui-ir/bind_anchors.py --check
  ```
  然后读 `docs/board/SOURCE-OF-TRUTH.md`（数字从哪来）、`docs/board/REFRESH.md`（怎么刷新）、`docs/governance/MEASUREMENT-RULES.md`（唯一尺子）。

## 2026-12-08：P0 定尺 + P1 清账（19 批原子提交）

- 分支/commit：`main`；清账前 `8c11463`（52 项未提交）→ 本批终止于 `f7012c3`（工作树已清空，`git status` 干净）。
- 做了什么：
  - **P0 定尺（G1–G5 尺子）**：新增 `docs/governance/MEASUREMENT-RULES.md`（唯一尺子定义）、`design/final/contract/thresholds.json`（G4 覆盖 ≥95% / 2dp / 工具容差 4dp、像素 SSIM 0.97 provisional）、`design/final/contract/RULER.md`（原型分四因子：结构 0.30 / 像素 0.30 / 覆盖 0.20 / 资产 0.20，四因子未齐总分固定 NOT MEASURED）。
  - **G3 绑定落地**：`anchor-binding.schema.json` + `home.bindings.json`（10）+ `tasks.bindings.json`（8）+ `tools/ui-ir/bind_anchors.py`；**bound 18/18**，exempt 0、unknown 0；分类 layout 8 / dynamic 6 / series 2 / direct 1 / component 1；exempt 必须 reason+approver+expires 且不计 bound，unknown 不计 bound。
  - **G4 几何落地**：`tools/ui-ir/g4_eval.py`，分母 = 契约锚点 × 声明状态（18 × 25×2 = **450 格**）；实测 3/50 状态、**16/450 = 3.6%**；`home` 4/250（1/25 态）、`tasks` 12/200（2/25 态）；**两页 G4 均 FAIL**。
  - **2dp 裁定**：`tasks` normal 的 `row` y=-4dp 判为**滚动轴 CLIPPED**（两侧 `clippedBottom=true`、无 scroll offset 一致证明），只排除 y/h 轴、节点仍计入覆盖，**不放宽到 4dp**。
  - **三标志重定义并对齐**：`formal_release_ready` / `controlled_handoff_ready` / `installer_signed` **全部 false**（`controlled_handoff_ready` 由旧口径 true 降为 false：当前"干净 clone 可复现 + 第二操作者独立验收"不成立）。
  - **六视图控制室**：`docs/board/AUTOTASK-BASELINE.html` + `generate_baseline.py`（`--check` 41 项自检，且**不再写盘**，避免门禁制造脏文件）+ `data/*.json`（surfaces/contract/governance/chain/pulse）。
  - **清账**：19 个按主题原子提交（证据 4 批 → 设计原型 → registry/manifest 重生成 → freshness 修复 → 契约 → ui-ir 工具 → 治理规则 → app P0 → app 1:1 → 任务卡 → 审计 → runbook → 文档派生数据 → board → 12-08 证据 → board 修复）。**未用 `git add -A`、未用 `--no-verify`、未删除任何文件。**
- 证明了什么：
  - 每批提交前跑 `check_core.py`（20/0/0）、`check_governance.js`（23/23 PASS）、`docs/board/generate_baseline.py --check`（41 PASS/0 FAIL），**19 批全绿**。
  - 全量门禁复核：`check_evidence` 0 FAIL、`check_freshness` PASS、`validate-dashboard` PASS、`progress --check` PASS、`check_repo` / `check_repo_hygiene` / `check_root_whitelist` PASS、`check_presets app/src/main/assets/presets.xtsks` ALL INVARIANTS PASS。
  - 证据路径现在都在版本库内（`EVIDENCE/2026-12-04~08`），看板链接在干净 clone 上可解析。
  - 治理反漂移：`TRUTH.md §6` 的"远端 CI 尚未触发"已被证伪并改写（远端有 #15–#35；`#34@f09348e` 成功、`#35@8c11463` 卡在 Repository gates）。
  - **推送与远端 CI**：`git push origin main` = `8c11463..3b55449`（fast-forward，24 提交，无 force）；**Android CI #36 @3b55449 completed successfully（4m13s）**，`#35` 的 Repository gates 红已被消除（根因 registry/asset-manifest 重生成未入库）。https://github.com/28Ln/AutoTask/actions/runs/47983791674
- 没做什么 / 卡在哪：
  - **P2 五面只做了前置侦察**（原型 section/状态/生产候选存在性），未立契约、未测 G1；这 5 面仍是"未测"，不得写成已测。产物：`design/final/contract/DRAFT-{home,tasks,templates,logs,inbox}.sections.json`（`status=DRAFT_ONLY_NOT_A_CONTRACT`）与 `EVIDENCE/2026-12-08/p2-next-batch/READINESS.md`。三个下一步提示：templates 66.7% 最规整、建议下一面；inbox 57.1% 不建议先做；5 面共有"状态口径含 long / 共享件归属"需人裁决 15 条、设备阻塞 5 条。
  - **像素门槛未校准**：SSIM 0.97 仍 `provisional_uncalibrated`，账本里只有 PROVISIONAL / NOT MEASURED，没有分数。
  - **G4 仍 0 面通过**：450 格里只测了 16 格；这是分母不缩的必然结果，不是 bug。
  - **三标志仍全 false**：无 release 签名、无干净 clone 复现记录、无第二操作者验收。
  - **真机仍 offline**：D01/D02/D03 与 `real_e2e` 仍为 0，模拟器不能替代。
- 下一步 3 件：
  1. 选 1 面（建议 `templates`）把草案升成 G2 契约：人裁决锚点归属与状态口径 → `bind_anchors.py --check` → 排设备跑 G1/G4。
  2. 像素校准：同数据态 + 同视口做满 3 面 SSIM 并存证，转正后 `thresholds.json` 才能从 provisional 改正式。
  3. 发布线：release keystore + `apksigner verify` + 证书 SHA-256 入账，才有资格谈 `installer_signed`。
- 下一个 AI 必须先跑：
  ```powershell
  python scripts/governance/check_core.py --json
  node tools/governance/check_governance.js
  python docs/board/generate_baseline.py --check
  python tools/ui-ir/bind_anchors.py --check
  python tools/ui-ir/g4_eval.py --check
  python scripts/governance/check_evidence.py --json
  node tools/progress.js --check
  ```
  然后读 `docs/board/AUTOTASK-BASELINE.html`（六视图）与 `docs/governance/MEASUREMENT-RULES.md`（唯一尺子）。

## 2026-12-07：单链路 E2E 冲刺 90/100

- 分支/commit：`main @ 8c11463`；本轮文件未提交。
- 做了什么：
  - 修 P0-A：`BaseBottomSheetDialog.dismissSafely()` + `ServiceStarterDialog`；启动服务不再因 `onSaveInstanceState` 后 `dismiss()` 崩溃。
  - 修 P0-B：`App.appTheme` 从 `WeakReference<Theme>` 改为强引用；停服务返回任务列表不再因主题被 GC 崩溃。
  - `assembleDebug` BUILD SUCCESSFUL；`adb install -r` Success；worker mode livebar `A11Y 已连接 / ENGINE 运行中 / QUEUE 0`。
  - 生成 `files/runs/runs.jsonl`：646 条真实记录（43 成功 / 603 失败），Run 页与失败详情可打开。
  - 证据：`EVIDENCE/2026-12-07/e2e-01/REPORT.md`、`CHECKS.txt`、`runs-646.jsonl`、`10-p0-stop-fixed.png`、`11-worker-livebar.png`、`12-platform-livebar-646.png`、`13-run-page-646.png`、`14-run-detail-failed.png`、`15-real-action-toast.png`、`run.mp4`。
- 证明了什么：
  - 单链路冲刺 **90/100**：G1/G2/G4/G5/G6/G7/G9/G10 PASS；G3 5/10（稳定观测约 8 分钟）；G8 5/10（缺独立日志正文页）。
  - `check_core` 20/20；`check_governance` 23/23；freshness/dashboard PASS；`check_evidence` 0 FAIL。
  - 646 条中 43 条成功、603 条失败；这是常驻“离开应用”触发循环，**不是 646 次独立用户运行，6% 不能当产品质量**。
- 没做什么 / 卡在哪：
  - `TASK-0005` 目标任务 `示例：执行动作和自定义手势` 没有真正跑；导入弹窗显示“已导入”，任务列表仍只有 2 个示例。
  - 独立日志正文页缺失；`real_e2e` 仍为 0；项目总评仍 **56.7/100**，不是 90。
  - 为排除 `com.ln28.*` 测试台抢前台，冲刺中临时 suspend 了 `com.ln28.android_native`、`com.ln28.android_native.test`、`com.ln28.platformcore_server_app`、`com.ln28.platformcore_server`；收尾已用 `pm enable` + `pm unsuspend` 恢复，`suspended=false`。
- 下一步 3 件：
  1. 真正导入并运行 `示例：执行动作和自定义手势`，拿 7 步详情 + 一次成功 run。
  2. 补独立日志正文页/可展开日志；G8 才能满分。
  3. 按主题分组提交；不要把 P0、证据、临时测试改动混成一个 commit。
- 下一个 AI 必须先跑：
  ```powershell
  python scripts/governance/check_core.py --json
  node tools/governance/check_governance.js
  node tools/check_freshness.js
  node tools/validate-dashboard.js
  python scripts/governance/check_evidence.py --json
  adb -s emulator-5554 shell dumpsys accessibility
  adb -s emulator-5554 shell run-as top.xjunz.tasker wc -l files/runs/runs.jsonl
  ```


## 2026-12-06：新鲜基线审计 + 30 天方向（提案）

- 分支/commit：`main @ 8c11463`；45 个文件未提交。
- 目标：推翻旧账本作为“当前值”的地位，重算治理/原型/全链路三条线，并给出未来一个月方向。
- 做了什么：
  - 新建 `EVIDENCE/2026-12-06/fresh-audit/REPORT.md` 与 `30-DAY-PLAN.md`、`CHECKS.txt`。
  - 修复 2 个 live governance FAIL：重新生成 `manifests/asset-manifest.json`、`registry/task-registry.json`。
  - 同步 `workflow/metrics.json` 的 `as_of=2026-12-06`、`governance_checks=23/23`，并跑 `progress/freshness/dashboard` 全部 PASS。
  - 更正 `PROGRESS.md` 的旧 APK/74% 口径、`TRUTH.md` §0 日期、`GAP-ANALYSIS.md` 的 live check 说明。
- 证明了什么：
  - `check_core` 20/20；`check_governance` 23/23；`check_evidence` 0 FAIL / 24 WARN（多为未来 E2E/scorecard 路径未建）。
  - 当前 APK 118,661,491 B；129 JVM 用例 0 失败；1:1 0/14；真实 E2E 0；生产状态证据 13/84。
  - `docs/audit/2026-12-06-reverse-proof-audit.md` 已证明旧 `touch=0` 受工具缺陷影响；修正后 3 对 UI IR gate 仍 PASS，但旧数字不可原样复用。
- 没做什么 / 卡在哪：
  - 没删旧文档、没改业务代码、没 commit/push。
  - 标准 GAP 的 54 项未按 12-06 重算；仍是 29 PASS / 22 PARTIAL / 2 FAIL / 1 BLOCKED。
  - 真机 `RPT0220428003767` 仍 offline；没有真机 E2E。
- 下一步 3 件：
  1. 用户确认 30 天方向：只 AutoTask、全链路 E2E 主线、治理第 1 周前置、UI 只补链路页。
  2. 把 45 个未提交文件按主题分组，形成 checkpoint commit；不要大杂烩。
  3. 按 `EVIDENCE/2026-12-06/fresh-audit/30-DAY-PLAN.md` 第 1 周执行：单一账本、E2E runbook、真机/模拟器状态。
- 下一个 AI 必须先跑：
  ```powershell
  python scripts/governance/check_core.py --json
  node tools/governance/check_governance.js
  node tools/progress.js --check
  node tools/check_freshness.js
  node tools/validate-dashboard.js
  ```

## 2026-12-05：TASK-0004 tasks normal + empty GATE PASS

- 分支/commit：`main @ 8c11463`；本轮文件未提交。
- 目标：把 `home` 的 UI IR 链路复制到 `tasks`，先冻结 contract/state/fixture，跑出 `normal + tasks48` 与 `empty + 0-tasks` 两对 `@390x844 dark` 可比证据。
- 做了什么：
  - 新增 `TASKS/TASK-0004-tasks-ui-ir-closeout.md`、`design/final/contract/tasks.contract.json`；`STATE.json` 登记 TASK-0004。
  - tasks 是 Kotlin 组装页（无 `fragment_tasks.xml`）：在 `ids.xml` 加 14 个 `autotask_tasks_*`，在 `PlatformTaskListSection` 赋 id（只加 id，不改语义/视觉）。
  - 48dp：`PlatformFilterRow` 36→48（tasks/templates/logs 共享）、header 管理 40→48、group header `minimumHeight=48`、outline 按钮 40→48、`task_more` 32→48、`task_switch` 40→48。
  - tasks 页根 inset 20→16dp，与 home slice/contract 一致。
  - 原型新增 `PRODUCTION-SCALE TASKS` 段：搜索/筛选/列表元信息/任务行/分组头/加载更多升级到 48dp 与生产字号。
  - IR 工具：`extract-html.js`/`extract-android-runtime.js` 增加视口/滚动裁剪与 `clipped`/`clippedBottom`；`diff-ir.js` 只对可比量判差；`check-ui-contract.js` 支持 `source.androidSource`（Kotlin 组装页）。
  - `.\gradlew.bat :app:assembleDebug --console=plain --offline` → BUILD SUCCESSFUL；APK 118,661,491 B，SHA256 `F9C6B40C190441025C85166C8B79304D45D521BD3209EDD02B52DD8DCA48F60D`。
  - `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test --console=plain --offline` → BUILD SUCCESSFUL；30 结果文件、141 执行、0 失败/错误/跳过。
  - fixture `files/ui_fixture.mode=tasks48` 抓 runtime dump + 截图；抓完删除，清理后恢复截图显示真实 `0 TASKS · 0 GROUPS`。
  - 第二对 empty：原型新增 `renderTasksEmpty()`，保留 head/search/filters/list，计数归零，列表内空态；`tasks.contract.json` 的 `states.empty` 改为 keep list；Android fixture `empty` 抓 runtime dump + 截图；gate PASS（missing=0 / geometry=0 / touch=0/0；textMismatch=4 为提取口径/chip 横向滚动）。
- 证明了什么：
  - `comparable=true`；`missingSections=0`；`geometryMismatch=0`；`touchFailures html=0 / android=0`；`check-ui-contract 21 PASS / 2 WARN / 0 FAIL`；**GATE PASS，exit 0**。
  - `textMismatchSections=6` 是 HTML 样例任务（京东每日签到…）与 Android fixture（示例任务 N）的内容差异，非阻断。
  - empty 第二对同样 `comparable=true / missing=0 / geometry=0 / touch=0/0`；`textMismatchSections=4`（管理按钮提取口径、搜索 placeholder、第五个 chip 横向滚动、HTML 管理模式提示）。
  - 证据：`EVIDENCE/2026-12-05/task-0004/`（`REPORT.md`、`html-vs-android-tasks-normal-390.png`、`html-vs-android-tasks-empty-390.png`、两个 gate 目录、`android-tasks-restored-390x844.png`）。
- 没做什么 / 边界：
  - 只覆盖 `tasks normal + tasks48` 与 `tasks empty + 0-tasks @390x844 dark`；`AT-1TO1-009` 仍 `doing`（loading/error/denied、360/420、light、分页、首屏行数未做）。
  - 1:1 仍 **0/14**；`emulator-5554` 仍被 `com.ln28.*` 抢前台，clean install 会重置隐私同意需重拍。
  - 真机 `RPT0220428003767` 在 `adb install` 时掉线，当前 `offline`；需要解锁并在华为开发者选项打开 USB 调试 + USB 安装/仅充电允许 ADB，弹窗点允许。没有真机截图/dump，不能把模拟器结果冒充真机。
- 下一步 3 件：
  1. `tasks` 其余状态：loading/error/denied/long 各抓一对 IR，复用 `tasks.contract.json`。
  2. 真机恢复后先补 `tasks normal` 真机截图/dump；再补 `home` 真机。
  3. `tasks` 视口/主题：360/420、light、fontScale 1.3、RTL、横屏；`AT-1TO1-009` 的五态截图；220 分页与首屏 8–14 行。
- 下一个 AI 必须先跑：
  ```powershell
  python scripts/governance/check_core.py --json
  .\workflow\ui-ir-align.ps1 -Screen tasks -State normal -Fixture tasks48 -Width 390 -Height 844 -Theme dark -AndroidState normal -AndroidFixture tasks48 -AndroidDump EVIDENCE/2026-12-05/task-0004/android-tasks-normal-tasks48.xml -OutDir EVIDENCE/2026-12-05/task-0004/gate-tasks-normal-tasks48
  .\workflow\ui-ir-align.ps1 -Screen tasks -State empty -Fixture 0-tasks -Width 390 -Height 844 -Theme dark -AndroidState empty -AndroidFixture 0-tasks -AndroidDump EVIDENCE/2026-12-05/task-0004/android-tasks-empty-0tasks.xml -OutDir EVIDENCE/2026-12-05/task-0004/gate-tasks-empty-0tasks
  ```

## 2026-12-04：TASK-0003 P4b home empty GATE PASS

- 分支/commit：`main @ 8c11463`；本轮文件未提交。
- 目标：把 `home empty + 0-tasks @390x844 dark` 的 geometry 从 4 推到 0，并诚实收口，不把单状态 PASS 写成 14 页 1:1。
- 做了什么：
  - 统一 `16dp` 页面 inset；brand `57dp` 不再 full-bleed；HTML 升级到生产字号（hero 31/14/10、metrics 86、empty 223）；Android home padding 20/20 → 16/6。
  - `fragment_workbench.xml`：empty card `minHeight=223dp`、42dp `ic_autotask_folder` 图标、H2 18sp / Body 14sp、主按钮“新建任务”在前。
  - `home.contract.json` 新增 `compare.yOriginSection=brand`；`diff-ir.js` 输出 normalized + raw bounds；`ui-ir-align.ps1` 从 contract 读 y 原点。
  - HTML 空态隐藏 badge、metrics 去单位、文案改为生产文案；`autotask_workbench_empty_templates` 改“去模板包”。
  - `.\gradlew.bat :app:assembleDebug --console=plain --offline` → BUILD SUCCESSFUL；APK 118,660,811 B，SHA256 `4FE3436B2BFA01561C01873A77C41D3AD1A6DF8D8EBD0E6A185D55EDAE3B6493`。
  - `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test --console=plain --offline` → BUILD SUCCESSFUL；30 个结果文件、141 行、0 失败/错误/跳过；唯一 129（app 117 + engine 12）。
  - fixture `files/ui_fixture.mode=empty` 重抓 dump + 截图；抓完删除 fixture，normal 恢复截图已确认 `1 任务 / STOPPED / 快速开始`。
- 证明了什么：
  - `comparable=true`；`missingSections=0`；`geometryMismatch=0`；`touchFailures html=0 / android=0`；`check-ui-contract 19 PASS / 2 WARN / 0 FAIL`；`textMismatchSections=2` 非阻断；**GATE PASS，exit 0**。
  - 几何：brand `16,70 362×57` vs `16,90 358×57`；hero/metrics/empty 的 Δy≤2、Δw=0、Δh=0。
  - 证据：`EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime-p4b/`、`p4b/html-vs-android-empty-390.png`、`REPORT.md §9`。
- 没做什么 / 边界：
  - 只覆盖 `home empty @390x844 dark`；normal/running/loading/error/denied、360/420、light、fontScale、RTL、横屏、TalkBack 未覆盖。
  - 1:1 仍 **0/14**；加权 75.7% 不是验收通过率；没有 commit/push。
- 下一步 3 件：
  1. 冻结 `tasks` 的 contract/state/fixture，复制 UI IR gate；不要照搬 home 的 section 假设。
  2. 补 home 的 normal/running/loading/error/denied 与 360/420/light 证据。
  3. 继续 AT-1TO1-012 编辑器真实流程树；G3–G5 未开始。
- 下一个 AI 必须先跑：
  ```powershell
  python scripts/governance/check_core.py --json
  .\workflow\ui-ir-align.ps1 -Screen home -State empty -Fixture 0-tasks -Width 390 -Height 844 -Theme dark -AndroidState empty -AndroidFixture 0-tasks -AndroidDump EVIDENCE/2026-12-04/task-0003/p4b/android-home-empty-0tasks.xml -OutDir EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime-p4b
  ```

## 2026-12-04：TASK-0003 P4a 空态可见性 + 48dp

- 分支/commit：`main @ 8c11463`；本轮文件未提交。
- 目标：按用户“开始 workflow 执行”的指令，把 home empty 从“missing/touch FAIL”推进到“结构+触控 PASS”，不硬凑 geometry。
- 做了什么：
  - `PlatformWorkbenchSection.kt`：empty 时隐藏 `running/quick/inbox/recent/checks` 及标题；`renderLoading()/renderError()` 同步隐藏非当前 section；running 内按钮 40→48dp。
  - `fragment_workbench.xml`：新增 brand/running/quick/recent/checks header id；3 个 40dp 按钮改 48dp。
  - `home.contract.json`：brand 的 `androidIds` 增加 `workbench_brand_row`。
  - `autotask-ui-final-v2.html`：品牌图标 32→48，空态按钮 34→48。
  - `.\gradlew.bat :app:assembleDebug --console=plain` → BUILD SUCCESSFUL；APK 118,660,811 B，SHA256 `8076979496343D9268AA04372551A3848038A27E06A40B7411C40EDE2EF0A63A`。
  - `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test --console=plain` → BUILD SUCCESSFUL；129 唯一（app 117 + engine 12），0 失败、0 跳过。
  - debug fixture `files/ui_fixture.mode=empty` 抓 dump + 截图；抓完删除 fixture，并抓 normal 恢复确认。
- 证明了什么：
  - `missingSections=0`；`touchFailures html=0 / android=0`；`check-ui-contract` 19 PASS / 2 WARN / 0 FAIL。
  - `geometryMismatch=4`（brand/hero/metrics/empty）；gate 仍 `EXIT_CODE=1`，未伪造 PASS。
  - 空态截图 `EVIDENCE/2026-12-04/task-0003/p4-runtime/android-home-empty-390x844.png`；gate `.../gate-home-empty-runtime-p4/`。
- 没做什么 / 卡在哪：
  - P4b 未做：HTML hero 9.5px / metric label 7px 低于 Android 14sp / 10sp；brand full-bleed vs 20dp 页边距；empty 平面 section vs 卡片。需先拍板改原型字号还是改 Android 布局，不用 `minHeight` 硬凑。
  - 没扩 tasks/其余 13 页；没跑 fontScale/RTL/横屏/TalkBack/真实交互。
  - `emulator-5554` 的 `com.*` 测试台会抢占前台并把 tasker 设为 enabled=3；本次用 `pm enable` + 短窗口抓取，证据仍标 SIMULATED。
- 下一步 3 件：
  1. 拍板 geometry 口径：升级原型字号到 10/12/14/30 并决定 brand 是否 full-bleed，或接受字体驱动高度差并在 contract 里显式记录。
  2. 按拍板结果修 brand/hero/metrics/empty 的 bounds，复跑 gate 到 `geometry=0`。
  3. gate 0/0/0 后再扩 `tasks`；保持 1:1 = 0/14，不把 75.7% 说成验收通过。
- 下一个 AI 必须先跑：
  ```powershell
  python scripts/governance/check_core.py --json
  .\workflow\ui-ir-align.ps1 -Screen home -State empty -Fixture 0-tasks -Width 390 -Height 844 -Theme dark -AndroidState empty -AndroidFixture 0-tasks -AndroidDump EVIDENCE/2026-12-04/task-0003/p4-runtime/android-home-empty-0tasks.xml -OutDir EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime-p4
  ```

## 2026-12-04：TASK-0003 UI IR 任务化 + home 首轮 gate

- 分支/commit：`main @ 8c11463`；本轮文件未提交。
- 目标：把 UI IR 对齐做成可执行任务清单，先跑 `home empty + 0-tasks` 的真实 gate，再按结果更新进度；不改业务代码。
- 做了什么：
  - 新增 `TASKS/TASK-0003-ui-ir-home-closeout.md`：P0 任务冻结、P1 核心门禁、P2 gate 复跑、P3 归因、P4 修 home、P5 收口；登记到 `STATE.json`。
  - 复跑 `workflow/ui-ir-align.ps1`，输出 `EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime/` 下的 contract/HTML IR/Android runtime IR/diff。
  - `G2.5` 从 `TODO` 改为 `DOING`；`PROGRESS.md`、`workflow/README.md`、`STATE.json` 已同步。
  - 新增 `EVIDENCE/2026-12-04/task-0003/REPORT.md` 与 `gate-run.log`。
- 证明了什么：
  - `comparable=true`；`missingSections=1`（`running`：HTML 隐藏，Android 仍显示）。
  - `geometryMismatch=4`：brand/hero/metrics/empty 的 bounds 超 4dp。
  - `touchFailures html=4 / android=4`；`check-ui-contract` 18 PASS / 2 WARN / 1 FAIL。
  - gate 退出码 1，未伪造 PASS。
- 没做什么 / 卡在哪：
  - 没有改 Android 业务代码；`running` empty 可见性、3 个 40dp 按钮、4 个 bounds 都未修。
  - 没有扩到 tasks/其余 13 页；没有 fontScale/RTL/横屏/TalkBack/真实交互 trace。
  - Android empty 证据来自 debug fixture，标 `SIMULATED`。
- 下一步 3 件：
  1. 拍板 empty 状态语义：`running` 是否应隐藏；同步 contract 与 `PlatformWorkbenchSection.render()`。
  2. 修 3 个 40dp 按钮到 48dp，并同步 HTML 品牌图标/空态按钮到 48；复跑 `check-ui-contract` 到 0 FAIL。
  3. 统一 HTML/Android 坐标原点，再修 brand/hero/metrics/empty 的 bounds；复跑 gate 到 `missing=0 / geometry=0 / touch=0`，再扩 tasks。
- 下一个 AI 必须先跑：
  ```powershell
  python scripts/governance/check_core.py --json
  .\workflow\ui-ir-align.ps1 -Screen home -State empty -Fixture 0-tasks -Width 390 -Height 844 -Theme dark -AndroidState empty -AndroidFixture 0-tasks -AndroidDump docs/audit/evidence/1to1/2026-12-04/android-home-empty-0tasks.xml -OutDir EVIDENCE/2026-12-04/task-0003/gate-home-empty-runtime
  ```
  当前预期 `EXIT_CODE=1`；不要修文档把 FAIL 写成 PASS。

## 2026-12-04：UI IR 方案 + 第一对 runtime comparable

- 分支/commit：`main @ 8c11463`；本轮文件未提交。
- 目标：把“HTML 原型无法转生产、无法证明对齐”落成当前项目可执行的交换语言与 workflow，并跑通 `home` 第一对可比。
- 做了什么：
  - 新增 `docs/audit/2026-12-04-ui-alignment-workflow.md`：W0–W4、任务拆分、DoD、红线、下一步命令。
  - 新增 `workflow/ui-ir-align.ps1`：contract + HTML IR + Android IR（静态/运行时）+ diff + gate 一条命令。
  - 新增 `tools/ui-ir/extract-android-runtime.js`：解析 `uiautomator dump`，输出真实 visible/bounds/clickable/text/content-desc。
  - 扩展 `tools/ui-ir/diff-ir.js`：bounds delta、geometry mismatch、font unknown 不硬判、visibility 缺口。
  - 更新 `workflow/ui-1to1-closeout.yaml`：新增 `G2.5 UI IR bridge`，G3 改为依赖 G2.5；状态文件补 `G2.5: TODO`。
  - 用 debug fixture `files/ui_fixture.mode=empty` 抓 Android 运行时 empty + 0-tasks dump，抓完删除 fixture。
  - 生成第一对 `comparable=true`：HTML empty vs Android runtime empty，390×844；并排图 `docs/audit/evidence/1to1/2026-12-04/home-empty-html-vs-android-runtime-390.png`。
- 证明了什么：
  - 第一对 `comparable=true`；`missingSections=1`（`running`：HTML 隐藏，Android 仍显示）。
  - `geometryMismatch=4`：brand/hero/metrics/empty 的 bounds 超 4dp；内容左边距 HTML 16px vs Android 20dp，metrics 高度 67 vs 86。
  - `touchFailures html=4 android=4`：HTML 品牌图标 32×32、空态按钮 34 高；Android 空态按钮 40dp、running 内按钮 40dp。
  - `check-ui-contract` 仍 18 PASS / 2 WARN / 1 FAIL；gate 以 exit 1 诚实失败，不伪造 PASS。
- 没做什么 / 卡在哪：
  - 没有改 Android 业务代码；`running` 在 empty 的可见性、4 个 bounds、48dp 都未修。
  - Android empty 证据来自 debug fixture，标 SIMULATED；不是生产数据路径。
  - 没有扩到 tasks/其余 13 页；没有 fontScale 1.3/2.0、RTL、横屏、平板、交互/可达性 trace。
  - `workflow/ui-1to1-closeout.yaml` 的 G3/G5 仍引用不存在的 `tools/audit/compare-1to1.js`，未清理。
- 下一步 3 件：
  1. 修 `PlatformWorkbenchSection.kt:173`：`state.tasks.isEmpty()` 时 `runningCard` GONE，让 empty 符合 contract。
  2. 修 `fragment_workbench.xml` 的 `empty_templates` / `empty_new_task` / `error_retry` 到 48dp；同步 HTML 品牌图标和空态按钮到 48。
  3. 用 `.\workflow\ui-ir-align.ps1 ... -AndroidDump ...` 复跑，直到 `missingSections=0 / geometryMismatch=0 / touchFailures=0`，再扩 tasks。
- 下一个 AI 必须先跑：
  ```powershell
  python scripts/governance/check_core.py --json
  .\workflow\ui-ir-align.ps1 -Screen home -State empty -Fixture 0-tasks -Width 390 -Height 844 -Theme dark -AndroidState empty -AndroidFixture 0-tasks -AndroidDump docs/audit/evidence/1to1/2026-12-04/android-home-empty-0tasks.xml
  ```
  如果 gate FAIL，先判断是状态、几何还是 48dp；不要把 FAIL 说成 PASS。

## 2026-12-04：home 原型 × Android 对齐审计 + 可检查契约

- 分支/commit：`main @ 8c11463`；本轮文件未提交，`git status` 有多个未跟踪/修改项。
- 目标：把“原型无法稳定转生产、1:1 无法证明”变成可检查契约和证据链；只做 `home` 一页 vertical slice。
- 做了什么：
  - 新增 `design/final/contract/home.contract.json` + `README.md`：页面顺序、状态、语义 token、文案、响应式、证据矩阵；新增 `stateModel`，把 `screenState` 与 `dataFixture` 分开。
  - 新增 `tools/audit/check-ui-contract.js`：检查 section 顺序、硬编码色/字号、触控尺寸、ImageButton contentDescription、drawable、语义色、文案、icon-map；输出 `docs/audit/evidence/1to1/2026-12-04/home-contract.json`。
  - 新增 `tools/ui-ir/`：HTML/Android 各自输出 `autotask.ui-ir/v1`，再用 `diff-ir.js` 做结构化 diff；当前 home `comparable=false`，明确不伪造 1:1。入口 `tools/ui-ir/README.md`。
  - 新增 `tools/audit/capture-html-viewport.js`：用 CDP `Emulation.setDeviceMetricsOverride` 抓真实 CSS 视口，并断言 `innerWidth/innerHeight`。
  - 修原型 `home/empty`：保留 Hero、指标归零、空态卡插在指标后；修 `.metrics` 4 列溢出；`dev=0` 隐藏左侧 rail。
  - 抓 360/390/420 × normal/empty 精确视口截图；做 `home-empty-390-side-by-side.png`；写证据索引 `index.json`。
  - 新增 `docs/audit/2026-12-04-ui-ir-research-brief.md`（给另一个 AI 的研究任务书）和本审计 `docs/audit/2026-12-04-home-alignment-audit.md`。
- 证明了什么：
  - 旧 Chrome headless `--window-size=390,844` 实际按 `innerWidth=500` 布局再裁 390；此前的 390 截图不能证明 390 布局。新脚本 390/360/420 均断言通过。
  - `check-ui-contract` 当前 **18 PASS / 2 WARN / 1 FAIL**：3 个 40dp 按钮（`workbench_empty_templates`、`workbench_empty_new_task`、`workbench_error_retry`）低于 48dp。
  - 同画布并排显示：HTML empty 与 Android 0 任务 home 在空态容器、按钮顺序、running 保留、指标文案上不一致；fixture 也不同（HTML ENGINE running/QUEUE 2 vs Android stopped/QUEUE 0）。
  - UI IR diff 显示：两边都有 48dp 触控问题（HTML 品牌图标 32×32、空态按钮 34 高；Android 空态按钮 40dp）；`comparable=false`，因为 HTML 是 empty、Android 是 normal。
  - 原型 `home/empty` 原先隐藏 Hero/指标，与 `UI_SPEC` 冲突；已修并有 390/360/420 截图。
- 没做什么 / 卡在哪：
  - 没有改 Android 业务代码；3 个 40dp 按钮、empty 是否保留 running/quick、error 是否置顶均未拍板。
  - 没有同 fixture 的 paired Android 截图；当前 Android 只有 `normal + 0-tasks`，没有 `empty` 屏幕态。
  - 没有做 14 页；没有 fontScale 1.3/2.0、RTL、平板/折叠屏、真实交互/可达性证据。
  - `workflow/ui-1to1-closeout.yaml` 引用的 `tools/audit/compare-1to1.js` 仍不存在。
- 下一步 3 件：
  1. 拍板 empty 状态语义：保留/隐藏 running、quick、inbox、recent、checks；同步 contract 与 `PlatformWorkbenchSection.render()`。
  2. 修 3 个 40dp 按钮到 48dp，跑 `check-ui-contract` 到 0 FAIL；再补 Android `empty + 0-tasks` 截图。
  3. 做 HTML/Android 同 fixture（0/12/48 tasks）paired capture，先给 `home` 一个可复现的视觉分；再扩 `tasks`，不要直接铺 14 页。
- 下一个 AI 必须先跑：
  ```powershell
  python scripts/governance/check_core.py --json
  node tools/audit/check-ui-contract.js --contract design/final/contract/home.contract.json --out docs/audit/evidence/1to1/2026-12-04/home-contract.json
  node tools/ui-ir/extract-html.js --contract design/final/contract/home.contract.json --url "file:///C:/Users/Administrator/Desktop/automation/repos/autotask/design/final/autotask-ui-final-v2.html?screen=home&state=empty&theme=dark&w=390&dev=0" --width 390 --height 844 --state empty --fixture 0-tasks --theme dark --out docs/audit/evidence/1to1/2026-12-04/ir/html-home-empty-390.json
  node tools/ui-ir/extract-android.js --contract design/final/contract/home.contract.json --state normal --fixture 0-tasks --theme dark --out docs/audit/evidence/1to1/2026-12-04/ir/android-home-0tasks-390.json
  node tools/ui-ir/diff-ir.js --html docs/audit/evidence/1to1/2026-12-04/ir/html-home-empty-390.json --android docs/audit/evidence/1to1/2026-12-04/ir/android-home-0tasks-390.json --out docs/audit/evidence/1to1/2026-12-04/ir/diff-home-empty-vs-0tasks-390.json
  node tools/audit/capture-html-viewport.js --url "file:///C:/Users/Administrator/Desktop/automation/repos/autotask/design/final/autotask-ui-final-v2.html?screen=home&state=empty&theme=dark&dev=0" --width 390 --height 844 --out docs/audit/evidence/1to1/2026-12-04/html-home-empty-390x844-dark.png
  ```
  如果契约检查 FAIL，先判断是资源问题还是实现问题，不要把 FAIL 说成 PASS。

## 2026-12-04 凌晨：M-V2.1 可审计交付 P0-P4（部分）+ P5/P6

- 分支/commit：`main @ 427ac787 test(cleanup): archive Example templates and capture P4 evidence`（本文件与 STATE/STATUS 的收口提交紧随其后）。
- 目标：无 arm64 真机也先把 RunStore/日志落盘/retention/诊断导出/LLM key 加密/证据门禁做成可验证事实，严格更新文档并提交代码。
- 做了什么：
  - P1：新增 `scripts/governance/check_evidence.py`，UI 任务 done 必须有入库文件；004-007 无真实证据，诚实降级为 doing；G1 PASS→DOING；接进 Android CI。
  - P2：`TaskRunHooks` + `RunStore` 把运行记录写到 `files/runs/runs.jsonl`；`FileLogSink` 写 `files/logs/autotask-YYYY-MM-DD.log`；`DiagnosticsExporter` 从 Tools 页导出脱敏 zip；crash 从 cacheDir 迁到 filesDir。
  - P3：`llmApiKey` 改 `EncryptedSharedPreferences`，旧 `global.llm_api_key` 一次性迁移删除；`LogSanitizer` 覆盖 Bearer/api_key/token/password/secret/sk-*。
  - P4（部分）：390×844 抓 13 张 normal + 4 个 SIMULATED fixture；`run` 只有 fixture 截图，没有真实引擎运行。证据在 `EVIDENCE/2026-12-04/task-0002/P4-screens/`。
  - P5：7 个 `Example*` 模板测试归档到 `docs/archive/2026-12-04/example-tests/`（SHA-256 manifest）；474 条 `UnusedResources` 生成 `docs/audit/2026-12-04-unused-resources.md`；`BLUEPRINT`/`INDEX` 补目录目标。
  - P5/P6：补 `scripts/README.md`、`check_all.ps1`、`docs/audit/INDEX.md`、安全决策记录；同步 metrics/progress/CSV/HTML/STATE/STATUS。
- 证明了什么：
  - `check_core` 20 PASS/0 FAIL；`check_evidence` 0 FAIL/25 WARN；8 个 node 门禁 8/8 PASS；`check_all.ps1` exit 0。
  - JVM 129 tests/0 fail；模拟器 instrumented 4 tests/0 fail；lint 0 error/626 warning。
  - force-stop 后 `run-as cat files/runs/runs.jsonl` 仍返回 `instrumented-run`；诊断 zip 内 `llmApiKey="***"`，无 `sk-test-secret` 明文。
  - 证据：`EVIDENCE/2026-12-04/task-0002/`（含 `REPORT.md`、`P1/P2/P3/P4/P6` 目录）；`production_state_evidence` 5/84→13/84。
- 没做什么 / 卡在哪：
  - P4 只到 13/14 normal：`run` 仍是 SIMULATED；没有真实引擎跑一次任务。
  - 真实 E2E 仍 0：没有 arm64 真机；本轮 run 是 instrumented/fixture，不是真实点击。
  - Logs/Run 页面复读真实 run 未稳定抓图：文件层已证明跨 force-stop；页面层没有真实 run 可复读。
  - 安全行为未改：`usesCleartextTraffic=true`、`allowBackup=true`、release 签名原样；只有 `docs/audit/2026-12-04-security-decisions.md` 记录风险，待拍板。
  - `llmApiKey` 在 Keystore 创建失败时安全失败为空 key，没有按 RUN-PROMPT 回退明文 `global`；这是更严格的偏离，已在 P3 README 写明。
- 下一步 3 件：
  1. 补 P4 的 `run` normal：启动引擎跑一次非交易任务，抓真实 Run 页；做不出来就保持 13/14 normal，不改数字。
  2. 可选清理：按 `docs/audit/2026-12-04-unused-resources.md` 分批删 `drawable/` 低风险项；每批跑 lint/JVM/instrumented。
  3. 上 arm64 真机跑一个非交易任务，抓 run id/Logs/Run/诊断包；没有真机就保持 `real_e2e=0`，不拿 fixture 冒充。
- 下一个 AI 必须先跑：
  ```powershell
  python scripts/governance/check_core.py --json
  python scripts/governance/check_evidence.py --json
  .\scripts\governance\check_all.ps1
  ```
  如果 FAIL，先修门禁，再改业务。

## 2026-12-03 深夜：交付盘点 + TASK-0002 计划（未执行）

- 目标：盘点能力蓝图/运行/证据/架构/原型/测试/文档/脚本，设计今晚长任务。
- 做了什么：
  - 实跑基线：`check_core` 20/20、8 个 node 门禁 PASS、JVM 136 次执行 0 失败、lint 0 error/626 warnings。
  - 模拟器 `emulator-5554` 重装当前 APK，新壳 `PlatformMainActivity` 在 390×844 正常启动，crash buffer 为空。
  - 核对任务图：31 条 evidence 中 21 条不存在/未入库；7 个 `done` 里 5 个证据不合格。
  - 新增 `TASKS/TASK-0002-delivery-hardening.md`、`EVIDENCE/2026-12-03/night-optimization/AUDIT.md`、`RUN-PROMPT.md`。
  - `STATE.json` 登记 TASK-0002，`STATUS.md` 已由 `render_status.py` 重新生成。
- 证明了什么：
  - 构建/测试/启动无阻断异常；真正的问题是运行史/日志不落盘、证据链断、新壳默认关闭、1:1 0/14。
  - 证据：`EVIDENCE/2026-12-03/night-optimization/`。
- 没做什么 / 卡在哪：
  - 未执行 TASK-0002；未改业务代码；未翻默认壳；未补 21 条证据。
  - `metrics.head` 仍是 `d54d615`（落后 11 个 commit），`STATE.last_verified` 仍是 `2c035da`；这是已知不一致，等 TASK-0002 P6 收口。
- 下一步 3 件：
  1. 执行 TASK-0002 P0：冻结基线，确认工作区/设备/门禁。
  2. 按 RUN-PROMPT 跑 P2：RunStore/LogFileSink/retention/诊断导出，force-stop 验证。
  3. P1 修证据断链：003 描述转文件，004~007 补 G1 证据或降级；接入 `check_evidence.py`。
- 下一个 AI 必须先跑：
  ```powershell
  python scripts/governance/check_core.py --json
  node tools/check_repo_hygiene.js
  node tools/check_freshness.js
  ```

## 上一 session：V2.0-Core 迁移（2026-12-03）

- 日期：2026-12-03
- 目标：完成 AutoTask V2.0-Core 迁移；只加治理工件，不改业务代码。
- 分支/commit：`main @ 2c035da97081879d1adaf3c0c6f0ef26e0845e7b`（CI 验收提交；报告提交见 `git log -1`）
- CI：Android CI #47139295636，`V2.0 Core gate` 与全部作业步骤 success。

## 已完成 + 证据

- 新增 `PROJECT.md`、`STATE.json`、`TASKS/`、`EVIDENCE/`、`HANDOFF.md`、`STATUS.md` → `EVIDENCE/2026-12-03/v2-core/`
- `AGENTS.md` 压到 87 行；旧细节归档到 `docs/governance/AGENTS-DETAILS.md` → `EVIDENCE/2026-12-03/v2-core/before-after.txt`
- 同步 v2.0.1 `check_core.py`、`render_status.py`；`android.yml` 增加 V2.0 Core 门禁 → `EVIDENCE/2026-12-03/v2-core/check_core.json`
- 旧门禁六项全过，输出在 `EVIDENCE/2026-12-03/v2-core/legacy-*.txt`
- CI 修复仅限 workflow：`gradlew` 可执行、legacy lint 非阻塞、`fetch-depth: 0`；CI run `47139295636` 全绿

## 未完成 / 阻塞

- V2.0-Core 之外的 Full 阶段未做：文档合并、脚本分组、临时文件清理。
- G2 设备证据仍缺 arm64 真机（D01/D02/D03）；不阻塞 V2.0-Core。
- 旧 lint 仍有 2 个 `WrongConstant` 错误（`OverlayToastBridge.kt:91`）；V2.0-Core 未改业务代码，已在 CI 中设为非阻塞。

## 下一步 3 件

1. 人工确认 `PROJECT.md` 的意图、用户、不做什么和验收原则。
2. 单独开任务处理旧 lint 的 2 个 `WrongConstant` 错误，恢复 lint 阻塞。
3. 恢复 `AT-1TO1-011`（G2 详情页 1:1）；再按依赖做 012。

## 下一个 AI 必须先跑

```bash
python scripts/governance/check_core.py --json
```

如果 FAIL，先修门禁，再改业务。


