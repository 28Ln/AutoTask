# 五视角审计 — AutoTask 阶段 3

> 视角：产品 / 设计 / 工程 / 运维 / 安全。每条带 `file:line` 或命令输出。
> 证据等级：E1 静态 / E2 自动测试 / E3 真机。未实测不写「已验证」。

---

## 1. 产品视角（任务闭环与空态）

| # | 结论 | 证据 | 等级 |
|---|---|---|---|
| P-1 | 4 一级入口 + 14 路由齐全，事件合约不是首页主叙事（高风险排模板第 3） | `ui/platform/navigation/PlatformRoute.kt` HOME/TASKS/TEMPLATES/TOOLS + 10 子页；`docs/00-canon/BLUEPRINT.md` §4 | E1 |
| P-2 | 任务库支持分组/搜索防抖/筛选计数/分页（>200 走 Paging3） | `ui/platform/tasks/`（PagingSource pageSize=14）；PROGRESS G2 证据 `g2-005-paging-*.png` | E3（历史） |
| P-3 | 收件箱逐条确认、5 秒撤销、TTL、金额免责 | `ui/platform/pages/InboxPage.kt`；`InboxConfirmController`（延迟提交状态机）+ 7 条 JVM | E2/E1 |
| P-4 | 模板导入冲突三策略（默认保留两者） | `task/import/TaskImporter.kt`（plan/apply）；PROGRESS `g3-008-import-result.png` | E3（历史） |
| P-5 | 日志分页 / 2000 条边界：5 筛选带计数、加载更多 | `ui/platform/pages/LogsPage.kt`；PROGRESS `g3-011-logs.png` | E3（历史） |
| P-6 | 空态均带主动作（去创建/去运行/去任务库） | `ui/platform/pages/*` 空态分支；`DevStateFixtures` 见 `app/src/debug/.../DebugStateFixtures.kt` | E1 |
| P-7 | **缺口**：运行详情「无运行」时只显示占位，真实成功运行时间线未在真机取到 | PROGRESS G3 `g3-012-run.png` = 无运行态 | E1（缺 E3） |

## 2. 设计视角（token / 亮暗 / 48dp / 对比度）

| # | 结论 | 证据 | 等级 |
|---|---|---|---|
| D-1 | 语义 token 全量资源化：29 色 / 11 间距 / 8 圆角 / 8 动效 | `design/final/tokens.json` → `res/values/*_autotask.xml`；`ui/design/DesignSystemView.kt` | E1 |
| D-2 | 触控最小 48dp 统一 token 且落到样式 | `res/values/dimens_autotask.xml:30 autotask_touch_min=48dp`；`res/values/styles_autotask.xml:72,85,98 minHeight` | E1 |
| D-3 | 亮/暗双套资源存在且主题可切（同 ActivityRecord 不重建） | `res/values-night/colors_autotask.xml`、`themes.xml`；PROGRESS G3-013 亮暗同 ActivityRecord | E3（历史） |
| D-4 | BodySmall 对比度 ≥4.5:1（6.47/7.21:1） | `AutoTask.Text.BodySmall`→`autotask_text_2`；PROGRESS G1 对比度证据 | E2（计算） |
| D-5 | 动效可关（animator scale=0 显示最终态） | `DesignSystemView` pulse 读 `@integer/autotask_motion_pulse`；`Preferences.uiMotionEnabled` | E1 |
| D-6 | 密度可切（标准/紧凑） | `Preferences.uiDensityCompact`（`Preferences.kt:44`） | E1 |
| D-7 | **缺口**：14 路由 × 2 主题成对截图未在本阶段全量重取（历史分散在 build/ui-evidence） | `build/ui-evidence/`（历史）；本阶段 `cross-matrix.csv` 待跑 | E1 |

## 3. 工程视角（线程 / 崩溃 / 解耦）

| # | 结论 | 证据 | 等级 |
|---|---|---|---|
| E-1 | 无空吞异常（`catch(Throwable){}` 0 命中） | `rg "catch\s*\(\s*(Throwable\|Exception)\s*\)\s*\{\s*\}" app/src/main tasker-engine/src/main` → 无 | E1 |
| E-2 | 无 `runBlocking` 阻塞主线程 | `rg runBlocking app/src/main` → 无 | E1 |
| E-3 | **P1 崩溃隐患**：参数编辑器非集合 INT 分支 `TODO()` → `NotImplementedError` | `ui/task/selector/argument/ArgumentsEditorDialog.kt:141`（调用点 223-229 `showSimpleIntRangeEditor`） | E1 |
| E-4 | 引擎与 UI 解耦：UI 未改 `tasker-engine`（G3 diff 为空） | PROGRESS G3「`git diff tasker-engine` 为空」 | E2 |
| E-5 | 深链契约用 `java.net.URI` 解析，便于 JVM 覆盖 | `PlatformRoute.kt` `PlatformDeepLinks.parse` | E1 |
| E-6 | 任务页 >200 条 Paging3，≤200 保留原路径（避免整表重建） | `ui/platform/tasks/`；logcat `PlatformTasksPaging page=0..3` | E3（历史） |
| E-7 | 返回栈：子页 Toolbar/系统返回回平台壳 | `PlatformSubpageActivity.kt:174,189 finish()` | E1 |

## 4. 运维视角（FGS / 崩溃恢复 / 可观测）

| # | 结论 | 证据 | 等级 |
|---|---|---|---|
| O-1 | 保活 FGS 用 `specialUse` + subtype，API34+ 不再崩 | `AndroidManifest.xml:169-176`；`StandbyForegroundService.kt:104-113` 带 fallback | E1 |
| O-2 | 启动入口 `EntryRouterActivity` 按 `ui_platform_v2` 切换，可回滚旧 5 tab | `ui/EntryRouterActivity`；`Preferences.uiPlatformV2` | E1 |
| O-3 | 重启唯一通道脚本化：`workflow/device-cycle.ps1`（gradle stop→adb reload→冷启→install→force-stop→启动→logcat） | 本阶段新增 | E1 |
| O-4 | **缺口**：无聚合指标/健康查询面板；信号记录仅内存 100 条 | `task/risk/SignalHub.kt:89-121`（records≤100）；DEV D12 | E1 |
| O-5 | **缺口**：保活服务与 A11y 无生命周期联动（假活） | `StandbyForegroundService` 全文无 A11y 引用；DEV D14 | E1 |
| O-6 | 日志保留期可配（7/30 天） | `Preferences.logRetentionDays=7`、`snapshotRetentionDays=30`（`Preferences.kt:50,52`） | E1 |
| O-7 | 无 CI，门禁靠本地四脚本 | 仓库无 `.github/`；`tools/check_*.js` + `workflow/*.ps1` | E1 |

## 5. 安全视角（密钥 / 危险动作 / 风控闸门）

| # | 结论 | 证据 | 等级 |
|---|---|---|---|
| S-1 | **P1**：signal token 明文存 SharedPreferences | `Preferences.kt:78 signalToken by global.string("signal_token","")`；DEV D07 | E1 |
| S-2 | **P1**：HTTP 明文、绑定全网卡；请求体无大小上限 | `task/signal/SignalHub.kt:153-157,244,249-257`；DEV D06/D07 | E1 |
| S-3 | **P0**：一次确认放行整组（≤10），通知被覆盖 | `task/risk/SignalHub.kt:45,188-217,232-255`；DEV D04 | E1 |
| S-4 | 测试信号只入队、绝不直接下单 | `ui/platform/pages/SignalPage.kt:34-35,230-231`（binance 组仅 confirmRequired 排队） | E1 |
| S-5 | 危险动作二次确认：token 复制需二次确认 | `SignalPage.kt:112-113 autotask_sig_token_confirm` | E1 |
| S-6 | 敏感界面判定仅币安白名单 + 6 关键词 | `task/llm/SafetyPolicy.kt:25-48`；DEV D10 | E1 |
| S-7 | 间接提示注入无防线（控件树原文进 prompt） | `task/applet/option/registry/LLMActionRegistry.kt:79-96`；DEV D11 | E1 |
| S-8 | 端点走 `AppConfig`/`Preferences.signalPort`，无业务层硬编码 8765 | `SignalPage.kt:74` 用 `s?.signal?.port ?: Preferences.signalPort` | E1 |

---

## 结论

- 设计/产品侧 21/30 任务有历史 E3（G0–G3）；工程侧基础较干净（无空吞、无 runBlocking、引擎解耦）。
- **安全侧集中了全部 P0/P1**：token 明文、HTTP 明文、确认闸门批量放行、敏感界面白名单窄、提示注入无防线。这些多在 `task/risk`、`task/signal`、`task/llm`，属引擎/风控层；按 `AGENTS.md` 应单独立项，不在 UI 任务内顺手改。
- 工程侧一个可直接修的高杠杆项：`ArgumentsEditorDialog.kt:141 TODO()`（E3 可复现的崩溃）。
- 运维侧缺可观测面板与 A11y 联动（D12/D14）。
