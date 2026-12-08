# 2026-12-08 · P0 定尺 + P1 清账 + P2 侦察

- 基线：清账前 `main @ 8c11463`（52 项未提交）→ 清账后工作树干净
- 授权：项目负责人 2026-12-08 交办 6 项裁决并授权直接执行（G3 六分类 / 像素 provisional / G4 分母不缩 / 2dp 与滚动裁剪 / 52 项原子提交 / 三标志定义），另加"定义原型分尺子"
- 本报告只登记事实与命令，不重复看板内容

## 1. 本轮建了什么（P0 定尺）

| 尺子 | 器物 | 结果 |
|---|---|---|
| G3 绑定 | `design/final/contract/anchor-binding.schema.json`、`home.bindings.json`、`tasks.bindings.json`、`tools/ui-ir/bind_anchors.py` | bound **18/18**（layout 8 / dynamic 6 / series 2 / direct 1 / component 1），exempt 0、unknown 0；exempt 三字段缺一即无效，exempt/unknown 不计 bound |
| G4 几何 | `design/final/contract/thresholds.json`、`tools/ui-ir/g4_eval.py` | 分母 = 18 锚点 × 25 状态 × 2 页 = **450 格**；实测 **16/450 = 3.6%**；home 4/250、tasks 12/200；**两页 FAIL**（缺 47 个状态） |
| 2dp/裁剪 | 判定规则 + tasks 重判 | `tasks` normal 的 `row` y=-4dp → **CLIPPED**（两侧 clippedBottom=true、无 scroll offset 一致），只排除 y/h 轴，不放宽到 4dp |
| 像素门禁 | `thresholds.pixel` | SSIM 0.97 `provisional_uncalibrated`，`can_produce_accepted=false`，账本只写 PROVISIONAL / NOT MEASURED |
| 原型分 | `design/final/contract/RULER.md` | 四因子 0.30/0.30/0.20/0.20；四因子未齐总分固定 `NOT MEASURED` |
| 三标志 | `docs/governance/MEASUREMENT-RULES.md §6` | `formal_release_ready` / `controlled_handoff_ready` / `installer_signed` **全 false** |

`12%` 已从 AutoTask 账本剔除：`thresholds.json`、`g4_eval.py`、看板渲染产物中 0 次出现（校验命令见 §4）。

## 2. 清账（P1）提交清单（22 个，按依赖顺序）

```
eb3e028 docs(evidence): record UI IR research and TASK-0003 gate evidence
af5d489 docs(evidence): record TASK-0004 tasks IR gate evidence
541d90c docs(evidence): record fresh audit and 1:1 recheck evidence
0497e02 docs(evidence): record 8h e2e sprint and TASK-0005 evidence
a8f1841 feat(design): align prototype home/tasks to G2.5 production scale
4635fb9 chore(registry): regenerate task registry and asset manifest for G2.5
79288f5 fix(gate): refresh stale G1 PASS pattern in freshness check
36f53a6 feat(design): add home/tasks contracts, G3 binding ledgers and measurement thresholds
6933328 feat(ui-ir): add anchor binding checker and G4 state evaluator
fc75b0e docs(governance): add G1-G5 measurement rules and commit plan
3045697 fix(app): harden theme reference and async dialog dismiss
10e7fe5 feat(app): align home/tasks surfaces and livebar to G2.5 contract
78e7f99 docs(tasks): add TASK-0003/0004/0005 closeout cards
b3a3cf9 docs(audit): record UI IR alignment audits, evidence and archived briefs
1ad3a4d docs(workflow): add 8h e2e sprint runbook
e018068 docs(progress): sync G2.5 metrics, canon, dashboard and workflow state
b6ce96e docs(board): add six-view baseline control room and generator
5814316 docs(evidence): record P0 rulers, G3 binding and G4 state evaluation
f7012c3 fix(board): make --check side-effect free and refresh snapshot html
0863e47 docs(design): add DRAFT section inventories for the next five surfaces
b9bfe68 docs(board): pin baseline head to the clearing commit
7749a52 chore(state): checkpoint P0 rulers, 19-batch clearing and next steps
```

未使用 `git add -A`、`--no-verify`、未删除任何文件、未 force push。

## 3. P2 侦察（未立契约、未测）

- `design/final/contract/DRAFT-{home,tasks,templates,logs,inbox}.sections.json`，`status=DRAFT_ONLY_NOT_A_CONTRACT`
- 原型 section 数：home 13 / tasks 12 / templates 12 / logs 9 / inbox 14；生产候选覆盖率：84.6% / 83.3% / 66.7% / 77.8% / 57.1%
- 卡点：需人裁决 15 条（4 个共性主题）、需设备 5 条、本轮已完成"现在就能做"的 5 条
- 结论：**5 面仍是 G1 未测**，不得写成已测；建议下一面 `templates`

## 4. 门禁（全部本地实跑）

```
python scripts/governance/check_core.py --json          → ok=true, 20 pass / 0 warn / 0 fail
python scripts/governance/check_evidence.py --json      → 0 fail（warn 为历史 legacy 证据串）
node tools/governance/check_governance.js              → PASS 23 / WARNING 0 / FAIL 0
node tools/check_freshness.js                          → FRESHNESS: PASS
node tools/validate-dashboard.js                       → DASHBOARD: PASS
node tools/progress.js --check                         → PASS
node tools/check_repo.js / check_repo_hygiene.js        → ALL CHECKS PASS / RESULT: PASS
node tools/check_root_whitelist.js                     → PASS
node tools/check_presets.js app/src/main/assets/presets.xtsks → ALL INVARIANTS PASS
python docs/board/generate_baseline.py --check         → 41 PASS / 0 FAIL（不写盘）
python tools/ui-ir/bind_anchors.py --check             → CHECK PASSED（18/18）
python tools/ui-ir/g4_eval.py --check                  → 21/21 passed
```

## 5. 推送与远端 CI

- 推送：`git push origin main` → `8c11463..3b55449`（fast-forward，24 个提交，无 force）
- **Android CI #36 @3b55449：completed successfully，4m13s**（https://github.com/28Ln/AutoTask/actions/runs/47983791674 ）
- 对照：上一轮 `#35 @8c11463` failed（卡在 Repository gates，其后 check_core/证据/数据链全 skipped）→ **根因（registry/asset-manifest 重生成未入库）已消除**
- 说明：`lint` 步骤仍为 `continue-on-error`（非阻断），日志里会看到 exit code 1 的 annotation，不代表门禁失败
- 账本记录：`docs/board/data/governance.json#ci` 与 `#drift[0]` 已登记 #35→#36

## 7. V1.1 收口（同日第二轮）：唯一信源 / 一键刷新 / 测量补课

### 7.1 四条验收与结果

| 验收 | 结果 | 关键证据 |
|---|---|---|
| A 唯一信源 | 完成 | `docs/board/SOURCE-OF-TRUTH.md`；`tools/board/validate_data.py`（674/674 = 100%）；5 个 data JSON 的 `_provenance`（692 → 674 叶，pulse 活快照收缩）；`COMMIT-PLAN.md §4` 六条已裁决 |
| B 一键更新 | 完成 | `tools/board/refresh.py`（幂等，业务 diff 0）；`tools/check_freshness.js` 重写（head=测量时 commit，按 `_inputs` sha256 判定）；`docs/board/REFRESH.md`；CI 防漂移 step |
| C 测量补课 | 部分完成（不造假） | G4 19/450=4.2%（5/50 态）；像素 3 对 0.629/0.581/0.732 未过阈值；templates G1/G2/G3；installer_signed 证据齐 |
| D 交付 | 完成 | 看板 https://tcnn6hxs2924.doubao.link/app/app_17kk1xmnbmb（`app_17kk1xmnbmb`，登记 `docs/board/PUBLISH.md`） |

### 7.2 数字变化（相对同日本轮初版）

| 项 | 初版 | V1.1 | 依据 |
|---|---|---|---|
| G4 状态格 | 16/450 = 3.6%（3/50 态） | **19/450 = 4.2%（5/50 态）** | `EVIDENCE/2026-12-08/g4-states/g4-state.json`（home 5/250、tasks 14/200） |
| 锚点 / bound | 18 / 18 | **30 / 28**（+2 exempt） | `design/final/contract/templates.{contract,bindings}.json`；`bind_anchors.py --check` |
| 阶段 G3 | 2 | **3**（templates 入账） | `contract.json#/totals/G3` |
| 像素 SSIM | 未测（provisional） | 3 对 0.629 / 0.581 / 0.732 → **仍 provisional** | `EVIDENCE/2026-12-08/pixel-calibration/calibration.json` |
| installer_signed | false | **true**（本地测试 keystore，非上架密钥） | `EVIDENCE/2026-12-08/release-signing/certificate.json`（证书 SHA-256 `E7B8BA0C…6F72AC6`，apksigner v2=true） |
| formal_release_ready | false | **false**（不变） | 无上架密钥/notes/回滚/干净设备验证 |
| controlled_handoff_ready | false | **false**（不变） | 无第二操作者独立验收 |

### 7.3 为什么剩余 45 个 G4 状态测不了（逐格原因）

- 原型：`?state=` 只有 normal/empty/loading/error/denied/long，**没有任务数 fixture**，`taskData` 硬编码 48 行 → 1/12/220 侧不可渲染。
- App：debug fixture 只有 `empty / idle / running / tasks48 / tasks220 / logs2000 / error`（`DebugStateFixtures.kt`），**无 1/12、无 loading/denied 持久态**；denied 实测只有 home 通知横幅局部态，不是整层 denied。
- 统计：不可渲染 35 格 / 无运行时 10 格 / 设备不足 0 格（`EVIDENCE/2026-12-08/g4-states/state-manifest.json`）。

### 7.4 门禁输出（本轮实跑）

```
python tools/board/refresh.py --check                → exit 0（业务 diff 0，_inputs 一致）
python tools/board/refresh.py                         → exit 0（连跑两次业务 diff 0，HTML 324,005 B 确定）
python tools/board/validate_data.py --check           → 674/674 数值叶 100% 覆盖，PASS
python docs/board/generate_baseline.py --check        → 42 PASS / 0 FAIL
python scripts/governance/check_core.py --json        → ok=true（20 pass / 0 warn / 0 fail）
node tools/governance/check_governance.js             → PASS 23 / WARNING 0 / FAIL 0
node tools/check_freshness.js                         → FRESHNESS: PASS（篡改输入 → FAIL → refresh → PASS 已演示）
```

### 7.5 未闭环

1. 45 个 G4 状态：需先补 fixture 能力（两侧都要能渲染同 state+fixture）。
2. 像素门槛：先统一 chrome/字体/fixture 数据，再校准 0.97。
3. templates G4 / logs / inbox 契约。
4. formal_release_ready 差四件：上架密钥、release notes、回滚路径、干净设备安装验证。
5. CI 新防漂移 step 需本次推送后才在远端生效。

## 6. 未闭环（不得当成已完成，本节为同日第一轮记录，数字以 §7 为准）


1. pixel 未校准（需 3 面同态同视口 SSIM 存证）
2. G4 仍需 47 个声明状态的测量（依赖真机/干净 AVD；当前真机 offline）
3. 三标志全 false（无 release 签名、无干净 clone 复现 + 第二操作者验收）
4. P2 五面未立 G2 契约，未测 G1
