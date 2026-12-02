# 最终收敛验收（2026-12-02）

> 任务：`RC-014`（`repo-consolidation` C5）
> 范围：分支收敛、唯一真值收口、旧过渡文档归档、全门禁、提交推送。
> 不做：`tasker-engine` 语义变更、真实交易执行、1:1 未达标却写成已交付。

## 1. 分支与主线

- `main` 是唯一主线；`origin/main` 推送后与本地一致。
- 本地 `master`（`d7e5211`）经 `git merge-base --is-ancestor master main` 确认是 `main` 祖先；`git rev-list --left-right --count main...master` = `92 0`；无需合并，已删除本地分支。
- 精确 HEAD 以 `git log -1` 为准；tag `consolidation-2026-12-02` 保留为 C4 历史交付点。

## 2. 唯一真值收口

当前唯一入口：

- `docs/00-canon/INDEX.md` → `BLUEPRINT.md` / `TRUTH.md` / `LEDGER.md` / `PROGRESS.md`
- `docs/governance/README.md` + `IMPLEMENTATION-PLAN.md` + `GAP-ANALYSIS.md`
- `workflow/repo-consolidation-tasks.json`（14 条）与 `workflow/ui-1to1-closeout-tasks.json`（22 条）
- `design/final/autotask-ui-final-v2.html`
- `docs/PROJECT_STATUS.html`

已移出活跃树：

- `design/final/IMPLEMENTATION_PLAN.md` → `docs/archive/IMPLEMENTATION_PLAN-ui-v2.md`（旧 30 任务 / `AT-UI-*`）
- `docs/RELEASE_UI_PLATFORM_V2.md` → `docs/archive/RELEASE_UI_PLATFORM_V2.md`（旧 `AT-UI-029` 灰度说明）

未删除：

- `docs/audit/evidence/` 下的设备、UI、发布证据继续保留；它们是历史证据，不是当前真值。
- `workflow/rsi.ps1` / `device-cycle.ps1` / `cross-test.ps1` 保留为设备侧工具，不属于活跃 Gate。

## 3. 门禁结果

| 门禁 | 结果 |
|---|---|
| `.\gradlew.bat :app:assembleDebug` | BUILD SUCCESSFUL |
| `.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test --rerun-tasks` | BUILD SUCCESSFUL；app 108 + engine 14 = **122**，0 失败、0 跳过 |
| `.\gradlew.bat :app:lintDebug` | BUILD SUCCESSFUL；**0 errors / 607 warnings** |
| `node tools/check_presets.js app/src/main/assets/presets.xtsks` | ALL INVARIANTS PASS |
| `node tools/governance/validate_xtsk.js app/src/main/assets/presets.xtsks --self-test` | tasks 11 / warnings 0 / result PASS |
| `node tools/check_repo.js` | ALL CHECKS PASS |
| `node tools/check_repo_hygiene.js` | RESULT PASS；TRACKED 1197 |
| `node tools/governance/check_governance.js` | PASS 23 / WARNING 0 / FAIL 0 / BLOCKED 0 |
| `node tools/progress.js --check` | PROGRESS CHECK PASS |
| `node tools/validate-dashboard.js` | DASHBOARD PASS；12 metrics / 21 CSV rows / 14 page rows |
| `repo-consolidation` validator | 14 tasks / 0 duplicate / 0 missing dep / 0 cycle |
| `ui-1to1-closeout` validator | 22 tasks / 0 duplicate / 0 missing dep / 0 cycle；READY 005/007 |

## 4. 仍然未完成

- UI 1:1 仍 **0/14 页达到 10/10**；G1 DOING，G2–G5 TODO。
- 真实执行链 **0 样本**；D01/D02/D03 仍需 arm64 真机与币安测试账号。
- `.xtsks` v2 的 `manifest.json` 仍未被 App 读取；签名验证未实现。
- release 仍回退 debug 签名（D22）；lint 607 warnings 仍是债务。

## 5. 结论

仓库级收敛完成：主线唯一、canon 唯一、原型唯一、两张任务图唯一、旧过渡文档归档、全门禁 PASS、提交并推送（远端一致性以 `git ls-remote origin refs/heads/main` 为准）。产品级“能生产”仍未完成，不能把本次收敛写成 1:1 或真实 E2E 交付。
