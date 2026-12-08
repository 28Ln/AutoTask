# AutoTask · AI 交接单

> 用途：对话账户迁移后，下一个 AI 只读这一份就能知道项目是什么、现在在哪、什么不能信、下一件事做什么。
> 本文件是**交接索引与当前快照**，不是第二份蓝图/真值/台账/进度。事实冲突时，仍以 `docs/00-canon/` 和代码/命令验证为准。
> 生成时间：2026-12-03；生成锚点：`d54d615`（R2 审计提交）。最新版本以 `git log -1` 为准。
> 当前状态：**R1–R4 完成；UI IR G2.5 home empty、tasks normal、tasks empty 三对 GATE PASS；1:1 仍 0/14，AT-1TO1-009 仍 doing。**

## 0. 新 AI 先读什么

按这个顺序，不要跳：

1. `AGENTS.md`：汇报对象、L0/L1/L2、禁用语、写入边界、停止条件。
2. 本文件：交接快照、根审计结论、下一步。
3. `docs/00-canon/INDEX.md`：唯一事实入口与权威顺序。
4. `docs/00-canon/BLUEPRINT.md`：产品目标与架构边界。
5. `docs/00-canon/TRUTH.md`：已验证事实；当前快照在顶部，历史已归档到 `docs/archive/TRUTH-history-2026-12.md`。
6. `docs/00-canon/LEDGER.md`：债务与决策。
7. `docs/00-canon/PROGRESS.md`：当前 Wave 与任务叙事；只看顶部当前段，下面历史段不要当当前值。
8. `workflow/repo-consolidation-tasks.json`、`workflow/ui-1to1-closeout-tasks.json`：两张唯一活跃任务图。
9. `docs/audit/2026-12-03-root-integrity-audit.md`、`docs/audit/2026-12-03-r2-adversarial-audit.md`：根审计与 R2 反证。
10. `workflow/ui-1to1-closeout.yaml`：G0–G5 验收流程。

## 1. 用户与协作约束

- 用户是**项目验收方**：出目标、定“什么算过”、最后签字；懂技术，但不参与实现，不做细节裁定。
- 只关心三件事：这东西最终干什么用、现在能验收什么、离能交货还差几条。
- 不要给工时、日历排期、百分比工时；用任务数、验收阶段、证据说话。
- 只报实际做完的；“预计、快了、下周应该”不要写。
- 1:1 硬门槛是单页 10/10；0/14 就是 0/14，不能把平均分写成达标。
- 原型只在既有框架内迭代，不推翻重做；仓库只保留一份原型。
- 不要把“页面能看”说成“能改/能跑”；不要把任务图 done 说成验收阶段通过。
- 当前执行模式是完全访问；命令可直接跑，但仍严格围绕用户意图，不主动扩展高风险操作。

## 2. 项目身份与位置

| 项 | 值 |
|---|---|
| 项目 | `PRJ-AUTOTASK-001` / AutoTask |
| 类型 | Android 自动化平台 |
| 版本 | `2.1.0-fusion` / versionCode 19 |
| 包名 | `top.xjunz.tasker` |
| 分支 | `main` |
| 远端 | `ssh://ssh.github.com:443/28Ln/AutoTask.git` |
| 项目根 | 当前仓库根目录（不要写死本机绝对路径） |
| 模块 | app、tasker-engine、shared-library、ui-automator、hidden-apis、coroutine-ui-automator、assists、assists-log、assists-mp、assists-opcv |
| 最小/目标 SDK | 24 / 36 |


## 3. 当前状态快照

> 快照日期 2026-12-04；当前值以 `workflow/metrics.json` 和 `PROGRESS.md` 自动块为准。本表只给交接所需的稳定事实，不复制所有指标。

| 项 | 值 |
|---|---|
| 仓库收口 | C0–C5 PASS；`repo-consolidation` 14/14 done |
| UI 1:1 | G0 PASS、G1 DOING、G2 DOING、G2.5 PASS；22 条 = 3 done / 10 doing / 9 todo |
| UI IR G2.5 | home empty P4b + tasks normal+tasks48 + tasks empty+0-tasks：missing=0 / geometry=0 / touch=0；check-ui-contract home 19/2/0、tasks 21/2/0；textMismatch 2/6/4 非阻断；GATE PASS（各仅 390 dark） |
| 当前可开工 | R4 已过，011/012 可恢复；G2 仍未过，1:1 仍 0/14 |
| 14 页 1:1 | **0/14 达到 10/10**；均值 51.3% |
| 页面功能 | 79.3%；三维折算 75.7% |
| 原型 | 14/14 页、84/84 状态可切；唯一原型 `design/final/autotask-ui-final-v2.html` |
| 图标/组件 | 39/39 映射；15 个组件 12 PASS / 3 PARTIAL |
| 设备证据 | 13/84 生产状态截图；home empty、tasks normal+tasks48、tasks empty+0-tasks 另有 debug fixture IR gate；真机 RPT0220428003767 offline；G2 仍未过；1:1 0/14 |
| 数据链 | `workflow/metrics.json` 唯一当前指标；progress-state / PROGRESS / 看板 / CSV 派生 |
| 证据 | 入库 24/24；构建产物 2 个 E0 本地 |
| 测试/构建 | JVM 129 / 0 失败；lint 0 error / 626 warnings；`assembleDebug` PASS |
| 治理 | 23/23 PASS；标准判定 PARTIAL（29 PASS / 22 PARTIAL / 2 FAIL / 1 BLOCKED） |
| 债务 | 活跃 8 条：D01/D02/D03/D20/D22/D23/D26/D29 |

## 4. 根审计：R1–R4 完成

**结论：R2 FAIL。** 不是结构全坏，是冷启动和数据新鲜度不过；R4 已通过，该结论已关闭。

| 项 | R2 结果 | R3 修复 |
|---|---|---|
| 冷启动 | FAIL：`progress --check` 缺 2 个 `app/build` 证据；190/590 证据可见 | E0/E1 分级；入库 19/19 必查，构建产物 E0 允许缺失 |
| 根目录 | FAIL：根级未跟踪文件能混过检查 | `check_root_whitelist.js` 接入 `check_repo` G 段与 CI |
| 数据新鲜度 | FAIL：看板/CSV/机器状态三处一致停在 12-02 仍 PASS | `workflow/metrics.json` 单一当前指标 + `check_freshness.js` |
| 下一任务 | FAIL：交接单曾把 R1 写成第一件事 | 本文件改为 R3；R4 通过才恢复业务 |
| 任务状态/缺失证据/单指标漂移 | PASS：能拦住 | 保留 |

**R3 契约**：唯一指标对象；TRUTH 当前快照置顶；PROGRESS 只留当前与最近轮；证据分级；根白名单；新鲜度门禁；流水线跑数据链检查。详见 `docs/audit/2026-12-03-r2-adversarial-audit.md` §5。

## 5. 已完成与未完成

### 已完成（有代码/命令/证据）

- R1 冻结盘点完成（`7f948a6`）；R2 二次对抗完成，结果 FAIL（`d54d615`）；R3 唯一指标 / 证据分级 / 根白名单 / 新鲜度门禁已落地，待 R4 复审计。
- G1 共享组件 004/005/006/007 代码完成，截图证据未齐，状态保持 doing；G1 仍 DOING。
- `PlatformSheet` 统一底部弹层；`PlatformChoiceSheet` 单选；`PlatformFilterRow` chips；`Motion` 7 类动效有调用点。
- 任务行改为 `item_task_row.xml`，Paging 适配器按 viewType inflate。
- 39 个 `ic_autotask_*` 图标生成并映射；4 个底栏图标逐字节一致；`check_icon_map.js` PASS。
- 设置页前台服务通知接真实 `StandbyForegroundService.start/stop`；详情页“立即运行”确认走 `PlatformSheet`；Inbox 增加“全部/高风险/普通”FilterRow。
- 2026-12-03 设备证据：templates / tasks / tools / inbox / logs 五页 390 暗色空态/停止态；详情、编辑器、运行详情、设置类子页未取得。
- 设计 starter 与生产资源完成 53/53 逐字节对账；6 个生产收口文件已回写设计源。

### 未完成（不要写成完成）

- R4 已过；011/012 恢复，但 G2 仍未过，1:1 仍 0/14。
- 012 编辑器：仍是摘要 + 旧弹窗入口；缺页内真实流程树、183 applet 搜索、节点增删改排序、静态检查、保存回读。
- 013/008/009/010/011/014：代码审计过，但缺 390 亮/暗、360/420、状态矩阵、长列表、错误/权限拒绝证据。
- 015–017：14 页六态、三宽度/横屏、1:1 截图回归工具未做。
- 018–020：真实执行、Signal/LLM 安全链路、证据/导出未闭环；真实端到端 0 样本。
- 021–022：14/14 10/10 未签；交付包/标签未重做。
- D01/D02/D03：需 arm64 真机和币安测试账号；当前无。
- D20/D22/D23/D26/D29 仍开放。

## 6. 原型、素材、资源、样式在哪里

**唯一原型**：`design/final/autotask-ui-final-v2.html`

- 14 页：home / tasks / templates / tools / detail / editor / inbox / logs / run / settings / permissions / signal / llm / system。
- 84/84 状态可切：normal / empty / loading（骨架）/ error / denied / long。
- URL 参数：`?screen=...&theme=dark|light&state=...&w=360|390|420&orient=land&open=1&dev=0`。
- 28 张亮/暗预览：`design/final/previews/`，14 页 × 2。
- 状态截图：`docs/audit/evidence/ui-states/` 当前 46 张（含历史/补充；22 个最初命名状态）。
- 图标：`design/final/ICON_MAP.md`、`design/final/icon-map.json`、`design/final/icons/README.md`。
- 设计 token：`design/final/tokens.json`；29 色 / 9 字阶 / 12 动效。
- 规范：`design/final/UI_SPEC.md`、`UI_STATE_MATRIX.md`、`ANDROID_1TO1_COMPOSITION.md`、`PROTOTYPE_INDEX.md`。
- Android starter：`design/final/android/res/` 53 个文件；2026-12-03 已与 `app/src/main/res/` 共享文件 53/53 逐字节对账，0 mismatch。
- 生产任务行/壳/Live Bar/字号/文案/样式 6 个文件已从生产回写设计源，避免“设计 starter 比生产旧”。
- 机器清单：`manifests/prototype-manifest.json`、`manifests/asset-manifest.json`、`manifests/design-to-code-map.json`、`manifests/design-tokens.json`。
- 设备证据：`docs/audit/evidence/1to1/g2-2026-12-03/390/` 7 个文件已入库；旧 QA 截图目录有本地保留，不能当唯一证据。

**不要找第二份原型、zip、旧 v1、A/B/C 变体；仓库只保留 `autotask-ui-final-v2.html`。**


## 7. 什么不能信

| 不能直接信 | 原因 | 正确做法 |
|---|---|---|
| 任何“当前值”但没有 `source` / `evidence_tier` | 可能是旧快照 | 读 `workflow/metrics.json` |
| 看板 / CSV 的单个数字 | 派生快照，可能未刷新 | 跑 `validate-dashboard` / `check_freshness` |
| TRUTH / PROGRESS 的历史章节 | 已归档 | 只看 TRUTH 当前快照 / PROGRESS 自动块 |
| 本地未入库截图 | 新 AI 看不到 | 只能作 E2 参考，不能支撑 canon 完成 |
| “检查通过” | 不代表标准完成 | 标准判定仍是 PARTIAL（29 / 22 / 2 / 1） |

## 8. 新 AI 的第一件事

**R4 已过；下一件是 011 → 012，不是再重做 R1–R4。**

1. 读 `AGENTS.md`、本文件、`docs/00-canon/INDEX.md`、`TRUTH.md` 当前快照、`docs/audit/2026-12-03-r2-adversarial-audit.md`。
2. 跑 `git status -sb`、`git log -1`，确认工作区干净和最新版本。
3. 跑数据链门禁：`progress --check`、`validate-dashboard`、`check_freshness`、`check_root_whitelist`。
4. 恢复 011（G2 工作台证据）→ 012（编辑器真实流程树）；G2 设备证据仍缺。
5. 不把“检查通过”说成“标准完成”；1:1 仍 0/14。

### 常用校验命令

```powershell
git status -sb
node tools/governance/check_governance.js
node tools/progress.js --check
node tools/check_repo_hygiene.js
node tools/check_repo.js
node tools/check_root_whitelist.js
node tools/validate-dashboard.js
node tools/check_freshness.js
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-1to1-closeout-tasks.json
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
```

这些检查是门禁，不是签收；R4 仍要做冷启动和反证。

## 9. 关键阻塞

- `emulator-5554` 只有 `-gpu off -feature -Vulkan` 时间歇可用；`cn.ln28.eventcontract.testpage` 等测试应用会抢前台并把 AutoTask 置为 disabled。
- `PlatformSubpageActivity` 为 `exported=false`，shell 不能直接拉起 settings/permissions/signal/llm/system；从 UI 进入又会被测试页抢占。
- 详情/编辑器/运行详情/设置类子页没有有效设备截图。
- D01/D02/D03 需要 arm64 真机 + 币安测试账号；没有就保持阻塞。
- 1:1 仍 0/14；真实端到端 0 样本。


## 10. 迁移说明

- 聊天窗口会消失，但仓库、任务图、原型、预览、图标、starter、审计报告都已入库。
- 本文件是唯一交接单；不要新建第二份“交接总结”。
- 如果用户在新账户里说“继续做”，先回答：**R3 是否收尾、R4 是否已过？** 未过就先做 R3–R4，不恢复业务任务。
- 如果用户要“看现在能验收什么”，先给 `workflow/metrics.json`、`PROGRESS.md` 自动块和“能生产”五条底线的真实状态，不要重复旧看板数字。

## 11. 当前一句话

**R1–R4 完成，业务冻结解除；下一件 011 → 012，G2 仍未过。**
