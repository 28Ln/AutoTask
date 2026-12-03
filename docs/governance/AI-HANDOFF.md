# AutoTask · AI 交接单

> 用途：对话账户迁移后，下一个 AI 只读这一份就能知道项目是什么、现在在哪、什么不能信、下一件事做什么。
> 本文件是**交接索引与当前快照**，不是第二份蓝图/真值/台账/进度。事实冲突时，仍以 `docs/00-canon/` 和代码/命令验证为准。
> 生成时间：2026-12-03；生成锚点：`ec7450c`（本文件提交前的审计基线）。最新版本以 `git log -1` 为准。
> 当前状态：**根完整性审计第一轮 FAIL，技术债暂停。不要直接恢复 011/012。**

## 0. 新 AI 先读什么

按这个顺序，不要跳：

1. `AGENTS.md`：汇报对象、L0/L1/L2、禁用语、写入边界、停止条件。
2. 本文件：交接快照、根审计结论、下一步。
3. `docs/00-canon/INDEX.md`：唯一事实入口与权威顺序。
4. `docs/00-canon/BLUEPRINT.md`：产品目标与架构边界。
5. `docs/00-canon/TRUTH.md`：已验证事实；注意第 1 节说明的旧段落冲突，当前以本文件与根审计为准，R3 会清理。
6. `docs/00-canon/LEDGER.md`：债务与决策。
7. `docs/00-canon/PROGRESS.md`：当前 Wave 与任务叙事；只看顶部当前段，下面历史段不要当当前值。
8. `workflow/repo-consolidation-tasks.json`、`workflow/ui-1to1-closeout-tasks.json`：两张唯一活跃任务图。
9. `docs/audit/2026-12-03-root-integrity-audit.md`：根审计第一轮 6 个硬伤。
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

> 这是 2026-12-03 根审计前的快照；根审计修复后会变，读时先看 `git log -1` 与 `workflow/progress-state.json`。

| 项 | 值 |
|---|---|
| 仓库收口 | C0–C5 PASS；`repo-consolidation` 14/14 done |
| UI 1:1 | G0 PASS、G1 PASS、G2 DOING；22 条 = 7 done / 6 doing / 9 todo |
| 当前可开工 | 无 READY；011–014 在 doing，012/015–022 在 todo |
| 14 页 1:1 | **0/14 达到 10/10**；均值 51.3% |
| 页面功能 | 79.3%（14 页算术平均，2026-12-02 基线，G1/G2 后未逐页重评） |
| 三维折算 | 30% 原型 100 + 35% 实现 79.3 + 35% 1:1 51.3 = 75.7% |
| 原型 | 14/14 页、84/84 状态可切；28 张亮/暗预览；29 色 / 9 字阶 / 12 动效 |
| 图标 | 39/39 使用点映射；4 个底栏图标 app/design 逐字节一致 |
| 组件 | 15 个：12 PASS / 3 PARTIAL（任务列表区、模板列表区、实时状态条） |
| 设备证据 | 5/84 张生产状态截图：templates / tasks / tools / inbox / logs，390 暗色空态或停止态 |
| 受控文件 | 1,282（含本交接单） |
| 测试 | 122 唯一用例（app 108 + engine 14），0 失败、0 跳过 |
| 静态检查 | 0 error / 626 warning |
| 构建 | 安装包 118,658,835 B；SHA256 `34459F7EB445E772205B57B99665B9A70F7CFFC9CF3EEEA5F219D5B4EF4DA8BD`；arm64-v8a + x86_64 |
| 治理机器检查 | 23/23 PASS；标准条目 29 PASS / 22 PARTIAL / 2 FAIL / 1 BLOCKED，折算 74%，标准判定仍 PARTIAL |
| 债务 | 活跃 8 条：D01/D02/D03/D20/D22/D23/D26/D29；已关闭 34 条 |

## 4. 根完整性审计：当前最重要的事

**结论：第一轮 FAIL。** 根目录本身干净，但根数据链有 6 个硬伤；在 R1–R4 完成前，不继续 011/012/015–022。

| 根域 | 结果 | 硬伤 |
|---|---|---|
| 根目录/仓库卫生 | PASS | 根目录 11 个受控入口；无未忽略根级杂物；模块都在构建入口 |
| 事实源唯一性 | PASS | 蓝图/真值/台账/进度各 1 份 |
| 事实源当前值 | FAIL | `TRUTH.md` 同时写 1197 与 1280、607 与 626、G1 DOING 与 G1 PASS |
| 进度/看板 | FAIL | 看板仍是 1197/607/86%/69%；canon 是 1280/626/79.3%/75.7% |
| 证据可追踪 | PARTIAL | 证据 590 个，入库 190，本地保留 400；`ui-qa` 54 个中仅 8 个入库 |
| 自动门禁 | FAIL | 流水线没跑进度、看板、图标、任务图、根完整性检查 |
| AI 冷启动 | FAIL | `PROGRESS.md` 49KB、`TRUTH.md` 37KB，新旧事实混排 |

最严重的两条：

1. 看板组件区仍写底部弹层 1/15、图标 4/39、动效 1/8、生产状态证据 22/84；G1 后实际是 7/15、39/39、7/8、5/84。
2. `tools/progress.js` 把 2026-12-02 的 CSV 当作输入，机器状态不能修正 CSV；所谓单一源是反向依赖。

### 根契约 v0（修复目标）

1. 根白名单：根目录只允许受控入口和模块目录；未跟踪未忽略文件一律失败。
2. 唯一事实源：四份 canon 各 1 份；`TRUTH` 顶部只放当前快照，历史移入历史。
3. 唯一当前指标：一份 `workflow/metrics.json`，每项带 `as_of`、`head`、`source`、`evidence_tier`；看板/CSV/进度由它生成。
4. 生成物标识：自动生成文件带“不要手改”头；校验器拒绝手改和过期。
5. 证据分级：E0 命令/流水线输出，E1 入库证据，E2 本地证据，E3 合成数据；canon 结论只能用 E0/E1。
6. 进度对齐：任务图、状态文件、进度自动块、真值当前快照计数一致；旧数字只能出现在“历史”标题下。
7. AI 冷启动：干净副本按顺序读完，一条命令得到当前状态与下一任务；不依赖本机缓存、未入库截图或聊天记忆。
8. 自动门禁：根完整性、进度、看板、图标、任务图、证据引用进流水线；主干要求必需检查。

### 修复顺序

- **R1 冻结与盘点**：暂停业务任务；冻结根目录、事实源、任务图、看板、证据；输出受控文件/证据/数据来源清单。
- **R2 二次对抗**：机器重建 + 人工反证 10 个结论 + 干净副本冷启动 + 故障注入（旧数字/缺证据/错任务状态）。
- **R3 根级修复**：`TRUTH` 当前快照置顶、`PROGRESS` 只留当前与最近一轮、建立唯一指标对象、补证据分级、补根门禁、补流水线。
- **R4 复审计**：R2 四种打法全过，0 FAIL、0 未解释 PARTIAL，才恢复技术债。

## 5. 已完成与未完成

### 已完成（有代码/命令/证据）

- G1 共享组件 004/005/006/007 全部 done；G1 PASS。
- `PlatformSheet` 统一底部弹层；`PlatformChoiceSheet` 单选；`PlatformFilterRow` chips；`Motion` 7 类动效有调用点。
- 任务行改为 `item_task_row.xml`，Paging 适配器按 viewType inflate。
- 39 个 `ic_autotask_*` 图标生成并映射；4 个底栏图标逐字节一致；`check_icon_map.js` PASS。
- 设置页前台服务通知接真实 `StandbyForegroundService.start/stop`；详情页“立即运行”确认走 `PlatformSheet`；Inbox 增加“全部/高风险/普通”FilterRow。
- 2026-12-03 设备证据：templates / tasks / tools / inbox / logs 五页 390 暗色空态/停止态；详情、编辑器、运行详情、设置类子页未取得。
- 设计 starter 与生产资源完成 53/53 逐字节对账；6 个生产收口文件已回写设计源。

### 未完成（不要写成完成）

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
| 看板 69% / 86% / 1197 / 607 | 12-02 旧快照；G1 后已变 | 当前用 75.7% / 79.3% / 1280 / 626；R3 会生成新看板 |
| 看板组件区 1/15、4/39、1/8 | G1 前的旧值 | 当前 7/15、39/39、7/8 |
| 看板生产证据 22/84 | 旧代码/截图混合口径 | 当前设备证据 5/84 |
| `TRUTH.md` 第 0 节 1197、607 | 历史时点 | 当前值见本文件第 3 节；R3 会清理 |
| `TRUTH.md` 第 240 行 G1 DOING、005/006/007 todo | 已被 G1 收口推翻 | 当前 G1 PASS、004–007 done |
| `PROGRESS.md` 下半部分 3 done / 1 doing / 18 todo | 12-02 历史段 | 只看顶部自动块/当前段；R3 会移历史 |
| 本地截图但未入库 | 新 AI 看不到 | 只能作 E2 参考；不能支撑 canon “已完成” |

## 8. 新 AI 的第一件事

**不是 011，不是 012，是 R1。**

1. 读 `AGENTS.md`、本文件、`docs/00-canon/INDEX.md`、`docs/audit/2026-12-03-root-integrity-audit.md`。
2. 跑 `git status -sb`、`git log -1`，确认工作区干净和最新版本。
3. 盘点根目录、受控文件、任务图、看板、证据；输出冻结清单。
4. 进入 R2 二次对抗；R2 不过，不写业务代码。
5. 只有 R4 全过，才恢复 011→012→G2→G3→G4→G5。

### 常用校验命令

```powershell
git status -sb
node tools/governance/check_governance.js
node tools/progress.js --check
node tools/check_repo_hygiene.js
node tools/check_repo.js
node tools/validate-dashboard.js
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-1to1-closeout-tasks.json
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test
```

注意：这些检查现在能过，不代表根已经对齐；看板校验只查一致性，不查新鲜度。根审计 R2 必须另做反证。

## 9. 关键阻塞

- `emulator-5554` 只有 `-gpu off -feature -Vulkan` 时间歇可用；`cn.ln28.eventcontract.testpage` 等测试应用会抢前台并把 AutoTask 置为 disabled。
- `PlatformSubpageActivity` 为 `exported=false`，shell 不能直接拉起 settings/permissions/signal/llm/system；从 UI 进入又会被测试页抢占。
- 详情/编辑器/运行详情/设置类子页没有有效设备截图。
- D01/D02/D03 需要 arm64 真机 + 币安测试账号；没有就保持阻塞。
- 1:1 仍 0/14；真实端到端 0 样本。

## 10. 迁移说明

- 聊天窗口会消失，但仓库、任务图、原型、预览、图标、starter、审计报告都已入库。
- 本文件是唯一交接单；不要新建第二份“交接总结”。
- 如果用户在新账户里说“继续做”，先回答：**根审计 R4 是否已过？** 未过就先做 R1–R4，不恢复业务任务。
- 如果用户要“看现在能验收什么”，先给本文件第 3 节和“能生产”五条底线的真实状态，不要重复旧看板的 69%。

## 11. 当前一句话

**仓库和原型素材已保住，但根数据链尚未对齐；下一任 AI 先做根审计 R1–R4，不要先写 011/012。**
