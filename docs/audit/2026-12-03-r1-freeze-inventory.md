# AutoTask R1 冻结与盘点（2026-12-03）

> 阶段：根审计 R1（冻结与盘点）。
> 性质：**冻结快照**，不是第二份蓝图/真值/台账/进度；冲突时仍以代码与命令验证 > 真值 > 蓝图 > 台账 > 进度为准。
> 基线：`main` @ `0540203573a43253eb93448101eda72ede33b5b9`（2026-12-03 14:06:29 +0800）。
> 工作区：干净；与 `origin/main` 同步；`TRACKED 1282`（不含本文件）。
> 最近 tag：`consolidation-2026-12-02` → `593220e310ca38872847c1efcc391f402dd45c2b`。
> 范围：根目录、四份事实源 + INDEX、两张任务图、看板、证据、数据来源。
> 边界：R1 未改业务代码、任务图、`tasker-engine`；R4 通过前不恢复 011/012。

## 1. 冻结锚点

> 锚点是 R1 开始时的版本；R1 只允许新增本文件、`PROGRESS.md` 的 R1 段，以及随之重新生成的 `progress-state.json`/自动块（TRACKED 会从 1282 变为 1283）。其余锚点文件如变化，R2 必须解释。
> 以下为 SHA-256 前 12 位，用于变更检测；完整值可用 `Get-FileHash` 复算。

| 文件 | SHA-256 前 12 位 |
|---|---|
| `AGENTS.md` | `26EB2C4ED4A0` |
| `docs/00-canon/BLUEPRINT.md` | `AB2D0ABDA8B5` |
| `docs/00-canon/TRUTH.md` | `54EC69BCC080` |
| `docs/00-canon/LEDGER.md` | `AC85782BBF5D` |
| `docs/00-canon/PROGRESS.md` | `654E47AF0B98` |
| `docs/00-canon/INDEX.md` | `D4AD33119163` |
| `docs/governance/AI-HANDOFF.md` | `877A8A6269D2` |
| `docs/governance/GAP-ANALYSIS.md` | `C2431734E513` |
| `workflow/repo-consolidation-tasks.json` | `35BCD58282A0` |
| `workflow/ui-1to1-closeout-tasks.json` | `E9477414DBF6` |
| `workflow/progress-state.json` | `D0B719DCBE88` |
| `workflow/ui-1to1-closeout-state.json` | `0EAFCA4CFC9D` |
| `docs/PROJECT_STATUS.html` | `FB4AFE52DB57` |
| `docs/exports/AutoTask-progress-2026-12-02.csv` | `E9C7CD111F01` |

## 2. 受控文件清单

### 2.1 顶层分布

`git ls-files` 共 **1282** 个受控文件（不含本文件）。

| 顶层 | 受控文件数 |
|---|---:|
| `app` | 658 |
| `docs` | 229 |
| `design` | 94 |
| `tasker-engine` | 62 |
| `assists` | 59 |
| `ui-automator` | 40 |
| `hidden-apis` | 25 |
| `coroutine-ui-automator` | 19 |
| `tools` | 16 |
| `workflow` | 15 |
| `shared-library` | 14 |
| `assists-log` | 9 |
| `assists-mp` | 9 |
| `assists-opcv` | 8 |
| `registry` | 7 |
| `manifests` | 4 |
| `gradle` | 2 |
| `.github` | 1 |
| 根目录入口 | 11 |

### 2.2 根目录

受控入口 11 个：

```text
.gitignore
AGENTS.md
CHANGELOG.md
CONTRIBUTING.md
LICENSE
README.md
build.gradle
gradle.properties
gradlew
gradlew.bat
settings.gradle
```

本地忽略项 8 个：

```text
.claude/          # 本地 AI 配置；3 个 skills 链接失效
.gradle/          # Gradle 缓存
.idea/            # IDE 配置
.kotlin/          # Kotlin 缓存
build/            # 构建产物；含旧原型校验副本
debug.keystore    # 本地调试签名
local.properties  # 本地 SDK 路径
skills-lock.json  # 本地 AI 配置
```

检查结果：`check_repo.js` 与 `check_repo_hygiene.js` 均通过；未发现受控的 `local.properties`、签名文件、`build/` 产物或硬编码本地路径。

### 2.3 结论

受控文件干净；本地杂物不属于受控范围，但会让“打开文件夹”看起来乱。R3 需要决定哪些保留、哪些移出、哪些在根目录说明中标注为本地缓存，不能把本地缓存当受控资产。

## 3. 证据清单

### 3.1 总量与类型

| 项 | 数量 |
|---|---:|
| 本地文件总数 | 590 |
| 已入库 | 190 |
| 未入库（仅本地） | 400 |
| PNG | 518 |
| TXT | 39 |
| XML | 12 |
| JSON | 8 |
| MD | 5 |
| LOG | 5 |
| CSV | 3 |

### 3.2 目录分布

| 子目录 | 本地 | 入库 |
|---|---:|---:|
| `1to1` | 12 | 12 |
| `a11y` | 2 | 2 |
| `baseline` | 1 | 1 |
| `chain` | 50 | 41 |
| `consolidation` | 2 | 2 |
| `cross-test` | 342 | 0 |
| `device-cycle` | 3 | 3 |
| `e3-home` | 1 | 1 |
| `layout` | 21 | 21 |
| `motion` | 2 | 2 |
| `perf` | 5 | 5 |
| `release` | 5 | 5 |
| `reliability` | 2 | 2 |
| `states` | 6 | 6 |
| `tests` | 2 | 2 |
| `theme` | 33 | 30 |
| `ui-qa` | 54 | 8 |
| `ui-states` | 46 | 46 |
| 根目录 `INDEX.md` | 1 | 1 |

空目录：`cross`、`design`、`security`。

### 3.3 未入库集中在哪里

400 个未入库文件集中在四处：

```text
cross-test 342
ui-qa       46
theme        3
chain        9
```

其中 `cross-test` 全部未入库，`ui-qa` 54 个只有 8 个入库。

### 3.4 重复情况

按内容哈希统计，最多的是：

| 重复 | 数量 | 例子 |
|---|---:|---|
| 同一张截图 | 5 份 | `cross-test/20261201-131325/AUTO-010.png` |
| 同一张截图 | 3 份 | `AUTO-006.png`、`AUTO-086.png` |
| 同一份状态 JSON | 3 份 | `ui-qa/states-final.json` |

按文件名统计，`command.txt` 与 `result.txt` 各有 12 份，`cross-matrix.csv` 2 份，`README.md` 5 份，`INDEX.md` 3 份。`README.md`/`INDEX.md` 是不同目录的入口，不是同一文档的副本；真正需要收的是证据日志和重复截图。

设计 starter 与生产资源是 53/53 逐字节一致的**有意镜像**；`layout-land`、`values-land`、`values-night` 是**有意变体**。这两类不算重复，R3 只在清单里标“镜像/变体”，不要当垃圾删。

### 3.5 保留规则

`.gitignore` 明确忽略 `docs/audit/evidence/**/*.png`，只保留 `ui-states`、`1to1`、`consolidation` 三类；因此 400 个本地 PNG 是“按规则不入库”，不是意外丢失。但当前没有证据清单、没有等级、没有“哪张图支撑哪条结论”的映射，新 AI 无法冷启动判断。

### 3.6 结论

证据不是“没有”，是“堆着但不可追踪”：590 个文件里 400 个新 AI 看不到，重复截图和日志没有去重，canon 结论没有绑定证据等级。R3 必须补证据分级、清单和引用关系，不能继续用“文件存在”代替“证据可签字”。

## 4. 数据来源清单

### 4.1 当前链条

```text
repo-consolidation-tasks.json ─┐
ui-1to1-closeout-tasks.json ───┼─→ ui-1to1-closeout-state.json
                               └─→ progress-state.json ─→ PROGRESS.md 自动块

docs/exports/AutoTask-progress-2026-12-02.csv
  ─→ progress-state.json 的 dashboard.metrics
  ─→ docs/PROJECT_STATUS.html（validate-dashboard 校验三者一致）

AGENTS.md / INDEX.md / TRUTH.md / PROGRESS.md / AI-HANDOFF.md / GAP-ANALYSIS.md
  ─→ 手工维护同一组当前数字
```

### 4.2 各项数据的实际来源

| 数据 | 当前来源 | 被谁消费 | 问题 |
|---|---|---|---|
| 任务计数 | 两张任务图 + `ui-1to1-closeout-state.json` | `progress-state.json` → `PROGRESS.md` 自动块 | 任务计数基本对齐：仓库图 14/14；UI 图 7 完成 / 6 进行 / 9 待做 |
| 看板指标 | `docs/exports/AutoTask-progress-2026-12-02.csv` | `progress-state.json` 的 `dashboard.metrics`；`docs/PROJECT_STATUS.html` | CSV 是 12-02 旧快照；进度脚本反向读 CSV，机器状态不能修正 CSV |
| 事实数字 | 手工写在 `AGENTS.md`、`INDEX.md`、`TRUTH.md`、`PROGRESS.md`、`AI-HANDOFF.md`、`GAP-ANALYSIS.md` | 人和 AI 直接读 | 同一数字多处手写，没有生成源 |
| 看板一致性 | `tools/validate-dashboard.js` 校验 HTML/CSV/机器状态 | 本地/自动检查 | 只查三者一致，不查是否最新；必需指标不含受控文件数和静态检查警告数 |
| 治理检查 | `tools/governance/check_governance.js` 23 项 | 本地/自动检查 | 结构、存在性检查；`document drift scan` 未发现真值里的数值冲突 |
| 证据 | 各轮直接落盘 `docs/audit/evidence` | 文档/状态引用 | 590 个，400 未入库；无分级、无清单、无去重 |

### 4.3 结论

当前不是“一个源生成所有视图”，而是“多个视图各自维护，再用检查器证明它们互相一致”。`progress.js` 把旧 CSV 当输入，是反向依赖；`validate-dashboard.js` 只比较 HTML/CSV/机器状态，三者一起停在旧值也会通过；`check_governance.js` 的 drift 扫描不比较数值。R3 必须把方向倒过来：一个当前指标对象 → 生成看板、CSV、进度、事实源当前快照。

## 5. 重复与冲突清单

### 5.1 当前数字冲突

| 指标 | 当前口径 | 旧口径 | 冲突位置 |
|---|---|---|---|
| 受控文件 | 1282 | 1197 | `AGENTS`/`INDEX`/`PROGRESS`/`AI-HANDOFF` vs `TRUTH` 前段、CSV、看板、机器状态 |
| 静态检查 | 626 warnings | 607 warnings | `TRUTH` 后段/`AGENTS`/`INDEX`/`PROGRESS`/`AI-HANDOFF` vs `TRUTH` 前段、CSV、看板、机器状态 |
| 页面功能均值 | 79.3% | 86% | `PROGRESS`/`AI-HANDOFF` vs CSV、看板、机器状态 |
| 三维加权 | 75.7% | 69% | `PROGRESS`/`AI-HANDOFF` vs CSV、看板、机器状态 |
| 生产状态证据 | 5/84 | 22/84 | `AI-HANDOFF` vs CSV、看板 |
| 第一轮验收 | PASS | DOING | `TRUTH` 0.3/`AGENTS`/`PROGRESS`/`AI-HANDOFF` vs `TRUTH` 历史段 |
| UI 任务图 | 7 完成 / 6 进行 / 9 待做 | 3 完成 / 1 进行 / 18 待做 | `ui-1to1-closeout-state`/`PROGRESS` 顶部/`AI-HANDOFF` vs `PROGRESS` 12-02 段 |

### 5.2 为什么检查没拦住

- `validate-dashboard.js` 的必需指标只有 9 个：`weighted_delivery`、`page_1to1_avg`、`page_1to1_pass`、`jvm_tests`、`route_coverage`、`state_coverage`、`full_chain`、`real_e2e`、`build_pass`。受控文件数、静态检查警告数不在其中，所以 1197/607 可以留在看板和机器状态里。
- `check_governance.js` 的 `document drift scan` 检查的是文件/入口/声明漂移，不比较同一指标在不同文档里的数值；所以真值里的 1197/1282、607/626 不会触发失败。
- `progress.js --check` 比较的是“机器状态是否与它的输入一致”，输入里包含旧 CSV；它不判断输入本身是否最新。

### 5.3 文件重复

| 类型 | 例子 | 判断 |
|---|---|---|
| 证据截图重复 | `AUTO-010.png` 5 份；`AUTO-006.png`、`AUTO-086.png` 各 3 份 | 意外重复；R3 保留最新/最完整一份，其余归档 |
| 证据日志重复 | `command.txt`、`result.txt` 各 12 份；`cross-matrix.csv` 2 份 | 运行日志；R3 建索引，只保留代表轮次 |
| 入口同名 | `README.md` 5 份、`INDEX.md` 3 份 | 不同目录的不同入口，不是副本 |
| 设计镜像 | `design/final/android/res` 与 `app/src/main/res` 53/53 一致 | 有意镜像；保留并标注 |
| 资源变体 | `layout-land`、`values-land`、`values-night` | 有意变体；保留并标注 |

## 6. 根目录与本地杂物

| 类别 | 内容 | 处理建议 |
|---|---|---|
| 受控入口 | 根目录 11 个文件 | 保留；根白名单只允许这些和模块目录 |
| 构建缓存 | `.gradle/`、`.kotlin/`、`build/` | 保留为本地缓存；不进受控清单；`build/` 里的旧原型副本不算第二份版本 |
| IDE 配置 | `.idea/` | 保留为本地配置；不进受控清单 |
| 本地密钥/路径 | `debug.keystore`、`local.properties` | 保留在本地；永不入库 |
| AI 本地配置 | `.claude/`、`skills-lock.json` | 保留在本地；`.claude/skills` 有 3 个失效链接，需修复或清理 |
| 本地证据 | `docs/audit/evidence` 400 个未入库文件 | R3 建证据清单/分级；不能继续“本地有就算有” |
| 旧构建副本 | `build/ui-kit-check/autotask-ui-final*.html` | 构建产物；不是第二份原型；清理构建目录即可 |

结论：**git 口径干净，文件夹口径不干净。** 这不是同一件事。R3 要把“受控资产”和“本地缓存/证据”分开说明，避免审计通过但用户打开目录仍然觉得乱。

## 7. R1 结论与 R2 入口

### 7.1 R1 结论

- 冻结完成：基线、哈希、受控文件、证据、数据来源、冲突六项都有记录。
- 事实源文件唯一：`BLUEPRINT`、`TRUTH`、`LEDGER`、`PROGRESS` 各 1 份；原型 1 份；活跃任务图 2 张。
- 当前值不唯一：受控文件、静态检查、页面功能、三维加权、生产状态证据、第一轮验收、UI 任务图七处存在新旧两套数字。
- 证据不可冷启动：590 个文件里 400 个未入库；重复截图/日志未去重；没有分级和引用清单。
- 数据链方向错误：旧 CSV → 机器状态；检查器只查一致性，不查新鲜度。

### 7.2 R2 必须做的四路审计

1. **机器重建**：根白名单、事实源唯一、任务图计数、进度自动块、看板指标、证据路径。
2. **人工反证**：抽查 10 个当前结论，用仓库内证据尝试推翻。
3. **冷启动**：复制到干净目录，只读仓库，看能否得到同一当前状态和同一下一任务。
4. **故障注入**：故意注入旧数字、删一个证据、改一个任务状态，确认检查会失败。

### 7.3 R3 修复清单（R2 通过后）

- 建立唯一当前指标对象，带 `as_of`、`head`、`source`、`evidence_tier`。
- 真值顶部只放当前快照；历史段移入审计历史。
- 进度只保留当前波次和最近一轮；旧轮次移入历史。
- 证据分级（命令输出/入库证据/本地证据/合成数据），建清单和引用关系。
- 根目录白名单、本地杂物说明、证据去重规则。
- 新鲜度检查进自动检查：旧数字、缺失证据、错误任务状态必须失败。

### 7.4 边界

R1 不改业务代码、不改任务图、不改 `tasker-engine`。R4 未通过前，不恢复 011/012、不继续 015–022。本文件是冻结快照，不原地更新；后续轮次写新文件。
