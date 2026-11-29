# 交付审计报告 — AutoTask 阶段 3

> 生成：2026-11-30。权威口径：`docs/00-canon/*`；本报告只汇总证据。
> 证据等级：E0 无 / E1 静态 / E2 自动测试 / E3 真机。分数由 `workflow/rsi.ps1` 汇总，勿手改。

## 1. 结论（能否交付）

**当前不能宣称「可生产」**，原因集中在安全侧 P0/P1（风控闸门/密钥/HTTP）与真机 E3 缺失；但**工程可构建、可测试、UI 21/30 任务有历史 E3**，本阶段已把自动化门禁与审计骨架落地并清零 4 项 lint 错误。

| 维度 | 状态 | 依据 |
|---|---|---|
| 可构建 | ✅ | round-1/2 `assembleDebug` BUILD SUCCESSFUL |
| 可测试 | ✅ | 64 唯一 JVM（app 50 + engine 14），0 失败 |
| Lint | ✅（本阶段清零） | 见 §3；round-1 4 错 → round-2 复核 |
| 推送 | ⛔ 阻塞 | `28Ln` 非 `xjunz/AutoTask` 协作者，fork 不存在 |
| 真机 E3 | ⛔ 阻塞 | 币安 arm64-only，模拟器 x86_64 装不上 |
| 安全 P0/P1 | ⛔ 未修 | token 明文、HTTP 明文、确认闸门批量放行等 |

## 2. 逐模块评分（修复前 → 修复后）

> 分数随 RSI 累积；下表为关键模块的已验证证据。完整 85 格见 `docs/audit/scorecard.csv`。

| 模块 | 维度 | 修复前 | 修复后 | 证据 |
|---|---|---|---|---|
| inbox | func/ux/robust | E1 静态 | E2（JVM 7 用例） | `InboxConfirmControllerTest`（逐条/撤销/过期/上限 20）|
| inbox | robust | 崩溃隐患（`removeLast` API35） | 已修（`removeAt(lastIndex)`） | round-2 lint 无 NewApi |
| delivery | 构建 | — | E2 PASS | round-1/2 build+test BUILD SUCCESSFUL |
| system(theme) | design | NewApi 隐患 | 已修（`values-v27`） | round-2 lint |
| 全局 | lint | 4 errors | 0（round-2 复核） | `app/build/.../lint-results-debug.txt` |

## 3. 本轮修复（RSI Round 1 → 2）

基线 `workflow/rsi.ps1 -Round 1`：build PASS / test PASS / lint **FAIL 4 错** / scorecard 0.00。

四个 lint error（均 `[NewApi]`/`[PermissionImpliesUnsupportedChromeOsHardware]`/`[QueryAllPackagesPermission]`）已修：

1. `ui/platform/inbox/InboxConfirmController.kt:124` `List#removeLast()`（API 35）→ `removeAt(settled.lastIndex)`。**并加回归测试** `settleRecordsCappedAtTwentyKeepingNewest`（E2）。
2. `res/values/themes_autotask.xml:25` `windowLightNavigationBar`（API 27）→ 移入 `res/values-v27/themes_autotask.xml`。
3. `AndroidManifest.xml:20` CAMERA 缺 `uses-feature` → 补 `android.hardware.camera required=false`。
4. `AndroidManifest.xml:18` `QUERY_ALL_PACKAGES` → `tools:ignore="QueryAllPackagesPermission"`（自动化平台需解析任意目标包名，`<queries>` 无法枚举动态目标）。

复验 `rsi.ps1 -Round 2`：build PASS / test PASS（app 50 用例，含新增 1 条）/ lint **PASS 0 错**。

## 4. 缺口清单

| ID | 严重度 | 影响 | 修复动作 | 状态 |
|---|---|---|---|---|
| TD-P0-01/02 | P0 | 币安选择器/金额未真机校准 | 真机导控件树重写 | 阻塞（arm64） |
| TD-P0-03 | P0 | 一次确认放行整组 | 每条独立 notification/PendingIntent | 未修 |
| TD-P1-01 | P1 | 无真机 E3 | 真机验收脚本 | 阻塞（arm64） |
| TD-P1-03 | P1 | HTTP body 无上限 | ≤64KB + 413（可 E2 覆盖） | 未修 |
| TD-P1-04 | P1 | token 明文/HTTP 明文 | EncryptedPrefs + TLS | 未修 |
| TD-P1-05 | P1 | 关键接线零覆盖 | 补 admit/HTTP/SafetyPolicy 测试 | 部分（inbox 已 E2） |
| TD-P1-06/07 | P1 | 敏感界面白名单窄 / 提示注入无防线 | 正则+默认拒绝 / 数据块隔离 | 未修 |
| TD-P2-19 | P2(险) | 参数编辑器 `TODO()` 崩溃 | 补编辑器分支 | 未修 |

## 5. 交叉覆盖矩阵

`docs/audit/cross-matrix.csv`：69 用例（auto 44：14 路由×2 主题 + 4 关键路由×2 屏×2 主题；manual 25：必测 12 + 高风险 10 + 生命周期 3）。自动用例由 `workflow/cross-test.ps1` 跑（设备态）；手动 25 条需 E3 取证。

## 6. 模拟 / 假设项（SIMULATED）

- 无 A11Y/真机时，运行类用例降级为代码级/E2，标 SIMULATED。
- 历史 G0–G3 的 E3 截图原存 `app/build/ui-evidence/`（已随 build 清理），本报告不重启这些历史证据，仅引用 `PROGRESS.md` 记录。

## 7. 生产就绪检查表

| 项 | 状态 |
|---|---|
| 构建绿 | ✅ |
| 单测全绿 | ✅ 64/0 |
| lint | ✅ 0 错（round-2） |
| connected（真机） | ⛔ 无 arm64 真机（E2 降级） |
| P0 = 0 | ⛔ 3（阻塞 arm64） |
| 综合 ≥ 4.0 | ⛔ 累积中 |
| 必测 12 条全过 | ⛔ 待 E3 |
| 演示可走通 | ✅ 脚本 `docs/DEMO.md` |
| 推送 | ⛔ 权限阻塞 |

## 8. 后续（下一批）

1. 补 E2：HTTP 解析/大小限制（D06）、risk admit 三态、SafetyPolicy 表（D08）→ 提 P1 覆盖。
2. 修 `ArgumentsEditorDialog:141 TODO()`（E3 可复现崩溃）。
3. 设备可用时跑 `cross-test.ps1` 自动 44 条，抓崩溃/回归。
4. 安全 P0/P1 单独立项（引擎/风控层，按 AGENTS.md 不与 UI 混）。
5. 取得仓库写权限后 `git push -u origin main --tags`。
