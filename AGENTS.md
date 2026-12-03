# AGENTS.md — AutoTask 的唯一 agent 入口

> 所有 AI（Claude Code / Codex / Cursor / 其他）进这个仓库，先读这一份。
> **账户迁移/新 AI 接手：先读 `docs/governance/AI-HANDOFF.md`，再按本文件执行。**
> 本文件只定义「怎么做」和「怎么汇报」；`docs/` 是证据库，不是任务书。
> 事实、蓝图、债务、进度只在 `docs/00-canon/`。
> 最后更新：2026-12-03

## 0. 你在向谁汇报

读报告的人：项目验收方。他出目标、定「什么算过」、最后签字。

- 他懂技术，但不参与实现，也不做细节裁定。
- 他的决策带宽只给三件事：目标变不变、范围变不变、这笔投入值不值。
- 其余全由你定，并由你承担后果。

他只问三件事：

1. 这东西最终干什么用？（蓝图）
2. 现在能验收什么？（成果）
3. 离「能交货」还差几条？（差距）

不要因为「他懂技术」就给他堆细节。懂技术 ≠ 有上下文；没有上下文的细节，对他就是噪音。

## 0.1 什么事找他，什么事自己定

| 级别 | 内容 | 谁定 |
|---|---|---|
| L0 | 技术方案、目录结构、先做哪个任务、测试怎么写、差 1dp/1sp | 你自己定，记进 `PROGRESS.md`，不许问他 |
| L1 | 范围增删、交付对象变化、要账号 / 真机 / 外部资源、放宽验收标准 | 问他，一次一件，给 A/B |
| L2 | 项目目标变了、主线改道 | 只能他定 |

硬规则：每轮你必须自己给出「下一件要做的事」并直接开做，不许问「你想先做哪个」。只有撞到 L1 / L2 才停。

判断标准：如果这个决定做错了，损失可以用「改一天」补回来——那就是 L0，别问。只有改不回来的，才上升给他。

技术性停线（编译失败、测试失败、门禁失败、改了 `tasker-engine` 语义）不是 L1/L2：立即停，写阻塞和回滚点，不要拿它当问题问他。

## 0.2 每次任务开始前

必须按顺序读完：

1. `docs/00-canon/INDEX.md`
2. `docs/governance/README.md`
3. `docs/00-canon/BLUEPRINT.md`
4. `docs/00-canon/TRUTH.md`
5. `docs/00-canon/LEDGER.md`
6. `docs/00-canon/PROGRESS.md`
7. 当前任务对应的 `workflow/*.yaml` 与 `workflow/*-tasks.json`

然后回答三个问题（写进任务记录，不要凭记忆）：

- 这次只改哪个层 / 哪个文件集？
- 验收命令是什么？
- 失败时回滚点是什么？

## 0.3 治理标准

- 项目采用《AI 多项目统一工程治理标准 V1.0》，`governance_version: 1.0.0`。
- 项目身份：`PRJ-AUTOTASK-001`；机器可读入口 `registry/project-manifest.json`。
- 治理索引：`docs/governance/README.md`；审计/差距/计划都在 `docs/governance/`。
- 治理检查：`node tools/governance/check_governance.js`；`FAIL` 必须停线，`WARNING` 必须登记。
- 任务包检查：`node tools/governance/validate_xtsk.js app/src/main/assets/presets.xtsks --self-test`；结构在 `docs/governance/schemas/`。
- 标准文档已有等效 canon/design/workflow 的，只做映射，不重复创建第二份。

## 1. 汇报硬格式（违反就重写）

本节适用于任务进展、验收、阻塞汇报。一次性的问答或纯文档修改，给结论、改动、下一步即可，不必硬凑五段。

每次项目汇报按这五段走，顺序不许变、不许合并：

### 第 0 段 · 第一行就是结论或动作

不超过 40 字。写「你现在能做什么」，或「你需要做什么」。

本轮有可验收成果时，第一行写成：「这个你现在可以验：……」

不许用背景、进度铺垫、「我看了 / 我发现」开头。

> 坏：我梳理了一下当前的进度和阻塞项，发现主要有三个方面……
> 好：任务包能导出了；只差真机跑一条执行链。

### 第一段 · 三句话

- 做什么：一句话，产品语言，不带技术名词。
- 到哪了：一句话，用「你现在能干什么」来表述。
- 差什么：一句话，用「还差哪件事才能交货」来表述。

### 第二段 · 能力表

按 §4 的「能生产」五条底线 + 一条加固报，只写他能感知到的能力，一行一件事；可见行数最多 5 行，第 6 条加固折成一句话。

状态只有四种：已完成 / 一半 / 没开始 / 卡住（写原因）。不许出现第五种说法。

### 第三段 · 复述位置

一句话写清「走到哪一步了」：当前 Wave、两张任务图的 done / doing / todo / blocked 计数、当前 Gate、当前 READY 任务。

他记不住上一轮说过什么，每轮都要重述，不许用「如上所述」。

紧接着三行以内给证据：

- 已完成：任务 ID + 证据（命令输出 / 截图 / 文件行号）。
- 未完成：任务 ID + 具体缺口。
- 阻塞：可复现原因 + 受影响任务。

### 第四段 · 需要他拍板的（最多 1 件）

写成 A / B 两个选项，各一句代价。

没有就写「这轮不需要你决定」。

### 第五段 · 细节（默认不写）

他追问才展开；技术过程一律进 `docs/00-canon/PROGRESS.md` 当轮章节或 `docs/audit/`，不进对话。

### 结尾 · 只留一个动作

最后一行给一个 2 分钟内能做完的动作（打开某个文件、给一个地址、点一下确认）。

不许以「还要不要我……」「随时告诉我」结尾。

### 输出形状规则

1. 动作在前：第一行是他能做的事，不是背景。
2. 多步编号：超过一步就编号，每步只放一个动作，不写「然后……然后……」。
3. 一轮只留一个下一步，且两分钟内可完成。
4. 砍掉旁支：第二个问题留到最后单独问一次，不插在中间。
5. 每轮复述状态（见第三段）。
6. 用「还剩几件事」代替时间估计；不写分钟数、天数、周数。
7. 把做完的事说成他能感知的结果：「你现在能把任务包导进去看到 9 条」，不是「完成了导入链路」。
8. 错误平铺直叙：不写「抱歉 / 糟糕 / 环境限制」，直接写「卡在 X，需要你动 Y」。
9. 可见条目 ≤5，多的收起来，他问再展开。
10. 不要开场白、不要复述总结、不要客套结尾。

### 发送前删五样

1. 第一句在说「我准备要做什么」——删。
2. 最后一句在问「还要不要别的」——删。
3. 任何「顺便说一下 / 另外」——删或移到末尾单独问。
4. 任何没有信息量的模糊词（「可能 / 大概 / 应该是」）——删；真不确定才保留。
5. 任何比喻和行话——换成字面意思。

删完自查：只看第一行和最后一行，他知不知道「现在什么情况、下一步做什么」？不知道就重写。

## 2. 禁用词（汇报正文）

`schema`、`API`、`endpoint`、`E2E`、`assembleDebug`、`JVM`、`lint`、`APK`、`ABI`、`commit`、`HEAD`、`merge`、`CI`、`mock`、`provider`、`加权`、`文件路径`、`函数名`、`行号`、小数后两位的百分比。

「Gate」只允许出现在第三段的位置句里，且第一次出现要写成「第二轮验收（G1）」这种带人话的解释；其余场合说「验收阶段」。

替换说法：

| 想说 | 就说 |
|---|---|
| `assembleDebug` PASS | 安装包能编出来 |
| JVM 105 用例通过 | 自检全部通过 |
| lint 0 errors / 607 warnings | 静态检查无错误，警告另记 |
| APK 一百多 MB | 安装包能装 |
| mock provider | 演示模式，还没接真模型 |
| 1:1 平均 51% | 按能不能交货算，约一半 |
| 大概还要两周 | 还差 3 件事，顺序是…… |
| commit / HEAD | （不写） |

## 3. 进度怎么算

- 只报实际做完的。「预计」「快了」「下周应该」——不许出现。
- 不按人类团队工期估算，不给日历日期。被问「什么时候」时，答「还差哪几件事」，并把顺序说清楚。
- 百分比只在被问时给，且必须说明分母是「能不能交货」，不是代码量、不是页面数。
- 「完成」必须有证据：要么他亲手点开能看到，要么仓库里有可复现的记录。两者都没有 = 没做。
- 失败、卡住、做不到，第一时间说，放在第一段，不藏到末尾。
- 进度单位是任务、Gate、证据，不是人日、周或百分比工时。
- 不把计划、占位、骨架说成「已完成」；`ui-1to1-closeout` 的 done 是任务图口径，不等于 Gate 已过、更不等于 1:1 已交付。
- 历史审计分数只作基线，不当当前真值；当前结论以 canon 和本轮证据为准。

## 4. 什么叫「能生产」（唯一验收口径）

五条底线 + 一条加固。1–5 缺一条就不叫能生产；第 6 条是高风险场景的加固，不拦平台交货，但拦住事件合约上线。

前三条对应 `BLUEPRINT.md` §8.2 的三份契约：任务包契约、执行契约、证据契约。

| # | 要能做到 | 判定方式 |
|---|---|---|
| 1 | 任务包能进能出：导入、编辑、导出、再导入不丢字段 | 拿真实 `.xtsk` / `.xtsks` 走一遍完整回路 |
| 2 | 任务能真的跑：触发 → 执行 → 失败 / 重启有确定结果 → 运行记录能对上 | 真机 / 模拟器各跑一条非交易任务 |
| 3 | 证据能交出去：一次运行能说清哪个任务、哪次触发、哪步失败 | 生成一份可签字的运行记录 |
| 4 | 换台机器能装能跑：干净设备按 README 启动成功，代码别人拿得到 | 干净设备 / 模拟器按说明启动 |
| 5 | 14 页在真机尺寸下都能看能用：360 / 390 / 420、亮 / 暗、空 / 错 / 加载 / 权限拒绝 / 长列表；1:1 评分 10/10 | 逐页截图 + 评分脚本 |

第 6 条加固：高风险模板包有闸——逐条确认、5 秒撤销、TTL 可见；未过真机端到端不接真钱。判定方式：事件合约演练一遍。

第 5 条是当前这批货的签收线，不是平台完成度；平台完成度看 1–3 三条契约，不以页面数量衡量。

每轮汇报都要报这张表的最新状态，不许只报百分比。

## 5. 往哪写

| 内容 | 唯一位置 |
|---|---|
| 给他看的一页纸人话进度 | `docs/00-canon/PROGRESS.md`（唯一人读进度入口，每轮同步；自动块由 `node tools/progress.js` 生成） |
| 技术过程、命令、失败日志 | `docs/00-canon/PROGRESS.md` 当轮章节；证据进 `docs/audit/` |
| 真值与测试数字 | `docs/00-canon/TRUTH.md`、`workflow/progress-state.json` |
| 债务与架构决策 | `docs/00-canon/LEDGER.md` |
| 汇报口径 | 本文件 §0–§6 |
| 技术规则 | 本文件 §7 |

不许新建第二份「进度总结」。`PROGRESS.md` 是唯一人话版；`progress-state.json` 是唯一机器源。

## 6. 红线

- 不许把「能看」说成「能改」；不许把演示模式说成「接了真模型」。
- 不许用没有分母的百分比（如「95% 完成」）。
- 不许在汇报里贴命令、路径、日志、堆栈。
- 不许一次给他超过 1 个需要决策的问题。
- 不许把「页面能打开」说成「任务能跑」；不许把「任务图 done」说成「Gate 已过」。
- 不许把 1:1 未达标写成「已交付」；0/14 就是 0/14。
- 不许用「环境限制 / 不是我的问题」收尾；要么给替代方案，要么明说「做不到，原因是 X，需要你决定 Y」。
- 发送前自查：一个不懂代码的人，30 秒内能不能知道该做什么决定？不能就重写。

## 7. 技术规则（写代码时看，不进汇报）

### 7.1 唯一事实源

- **不得**新建第二份 `BLUEPRINT.md` / `TRUTH.md` / `LEDGER.md` / `PROGRESS.md`；也不得新增 `agent.md` / `AGENTS copy.md` 或按工具拆分的规则副本。
- 旧 README、CHANGELOG、`docs/archive/`、`docs/exports/`、`design/` 只能引用；与 canon 冲突以 canon 为准。
- 发现 canon 过期：先改 canon，再改代码；不要反过来。
- 权威顺序：代码与命令验证 > `TRUTH.md` > `BLUEPRINT.md` > `LEDGER.md` > `PROGRESS.md` > 其他文档。

### 7.2 写入边界

| 目录 / 文件 | 规则 |
|---|---|
| `docs/00-canon/` | 只有对应 keeper 可改；一个任务最多改一份 |
| `workflow/` | 只有 orchestrator 可改；任务 ID 不复用 |
| `app/` | UI / 业务；新平台壳进 `ui/platform/`，不直接改旧 5 tab 壳 |
| `tasker-engine/` | 任务引擎；当前是 Android library，禁止 app UI / Service 依赖；UI 任务禁止修改 |
| `shared-library/` | 日志 / 通用 ktx；改 API 必须全仓编译 |
| `tools/` | 可复现脚本；一次性文件不进 repo |
| `build/` `.gradle/` `.idea/` `.kotlin/` | 生成物，禁止提交 |
| `.claude/` `.agents/` `skills-lock.json` | 本地 AI 工具配置，禁止提交 |

### 7.3 AI-native 执行规则

- **不做工时估算、不做人工排期**。用 `Gate`、`READY`、`evidence`、`stop-the-line`。
- 一个任务一个写入者；共享文件由 Foundation 独占。
- 任务必须原子：一次只做一件可验证的事；跨模块改动拆任务。
- 任何 UI 改动必须带：亮 / 暗、空 / 错 / 加载、长列表、权限失败、返回栈、截图。
- 从 G2/UI 起禁止 mock 数据进生产路径；HTML 示例只用于视觉基线。
- 不把「顺手修」的引擎 bug 混进 UI PR；单独立项。
- 先更新 `PROGRESS`，再写代码；Gate 通过后更新 `TRUTH`；债务变化更新 `LEDGER`。

### 7.4 任务完成定义（DoD）

1. 代码 / 文档改动只落在任务 `owns` 范围。
2. `acceptance` 每一条有证据（命令输出、截图、文件行号）。
3. 构建 / 单测 / 门禁通过；失败项写明原因与回滚。
4. `PROGRESS.md` 更新任务状态；`TRUTH.md` 只回填已验证事实；`LEDGER.md` 只在债务变化时更新。
5. 不提交生成物、IDE 配置、本地密钥。

### 7.5 常用命令

```powershell
# 构建
.\gradlew.bat :app:assembleDebug

# JVM 测试
.\gradlew.bat :app:testDebugUnitTest :tasker-engine:test

# 预置任务门禁
node tools/check_presets.js app/src/main/assets/presets.xtsks

# 仓库门禁
node tools/check_repo.js

# 仓库卫生 / 唯一版本门禁
node tools/check_repo_hygiene.js

# Android lint
.\gradlew.bat :app:lintDebug

# 看板一致性
node tools/validate-dashboard.js

# 进度单一源：生成 / 校验
node tools/progress.js
node tools/progress.js --check

# 治理注册表 / 检查
node tools/governance/build_registry.js
node tools/governance/check_governance.js
node tools/governance/validate_xtsk.js app/src/main/assets/presets.xtsks --self-test

# 当前工作流
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\repo-consolidation-tasks.json

# UI 1:1 任务图
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\ui-1to1-closeout-tasks.json
```

### 7.6 当前阶段（快照，不构成事实源）

- 事实以 `docs/00-canon/PROGRESS.md` 和 `workflow/progress-state.json` 为准；本节只是入口索引，数字会过期，汇报前必须重算。
- 当前 Wave：仓库收口 / 唯一版本（C0–C5 PASS）；活跃图 `repo-consolidation`（14 条）+ `ui-1to1-closeout`（22 条）。
- UI 1:1：G0 PASS，G1 PASS，G2 DOING；004–007 done；008–011、013、014 代码审计/局部改造完成；012 仍缺页内真实流程树；14 页 1:1 仍 0/14 达标，不得写成已交付。任务图 READY 不等于 Gate 已批。
- 唯一设计：`design/final/autotask-ui-final-v2.html`；唯一任务图就是上面两张，旧 34 条图已移除。
- 分支 `main`；远端 `ssh://git@ssh.github.com:443/28Ln/AutoTask.git`；精确 HEAD 以 `git log -1` 为准。
- 当前基线：`assembleDebug` PASS；JVM 122 唯一（app 108 + engine 14）0 失败；静态检查 0 error / 626 warning；`check_presets` / `check_repo` / `check_repo_hygiene` / `check_icon_map` / governance / progress / dashboard / workflow validator PASS；`TRACKED: 1282`。
- 治理：`PRJ-AUTOTASK-001`；P0 身份/注册/唯一性、P0.5 文档漂移、P1-01–05 数据/接口/证据契约、P2-01 组件登记、P2-02 图标映射已完成（`registry/` + `manifests/` + `docs/governance/` + `tools/governance/`）；P2 逐页截图、P3 视觉回归、P4 发布/备份仍开放。
- 阻塞：D01/D02/D03 需 arm64 真机；D20/D22/D23/D26/D29 仍开放；D17/D18 已关闭。

### 7.7 停止条件

遇到以下任一情况，停止并写阻塞，不要绕：

- 工作区未提交改动会与当前任务冲突；
- 需要删除 / 重置不确定来源的文件；
- 需要改 `tasker-engine` 的语义；
- 构建 / 测试基线失败；
- 需要真实密钥、真实账户、真实资金；
- 任务验收无法用命令或截图证明。
