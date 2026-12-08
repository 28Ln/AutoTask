# C-AUDIT-01 — QT 模板壳封板 · 独立只读交叉审计（第一轮）

> 审计员：独立只读审计 Agent（C 线）。本轮**只跑只读命令**（`--check` / `git` 只读子命令 / Playwright 打开 `file://`），
> **未**修改仓库任何文件、**未** `git add/commit/push`、**未**发布。唯一写入物 = 本报告。
> 审计窗口：2026-12-09 约 00:5x–01:11（UTC+8）。**审计期间工作树仍在被维护者实时修改**（HTML 00:56:45 重生成、
> `SHELL-DIFF.md` 01:04:56 新增、门禁从会话初 FAIL=2 变为 01:06 起 FAIL=0）。本报告以 **01:11:10 最终冻结快照**为准，
> 并在正文保留窗口内的变化留痕；第二轮（C-AUDIT-02/03）须在发布后整体重跑。

---

## 0. 审计时点 / 仓库 HEAD / 工作树是否干净

| 项 | 实测值 | 证据 / 命令 |
|---|---|---|
| 审计时点（最终快照） | **2026-12-09 01:11:10 +08:00** | `Get-Date -Format 'yyyy-MM-dd HH:mm:ss zzz'` |
| 仓库 | `C:\Users\Administrator\Desktop\automation\repos\autotask`（分支 `main`） | `git branch --show-current` |
| HEAD | **`7ecd1f6034ff3e6260fd05d66076604ec537a95f`** | `git rev-parse HEAD` |
| HEAD 提交 | `7ecd1f6` 2026-12-08 16:16:58 +0800 `fix(tools): keep refresh --check out of live snapshots so the drift gate does not chase HEAD` | `git log -1 --format='%h %ci %s'` |
| 工作树是否干净 | **不干净（NOT clean）**：`git status --porcelain=v1` 共 **55** 项 = `M`×12、`RM`×9、`R`×30、`??`×4 | `git status --porcelain=v1`（01:11） |
| 改动性质 | 旧 `docs/board/`→`docs/archive/board-20261208/` 重命名（R/RM）、`docs/board/data/*.json`→`docs/board-data/`（RM）、`prototype/` 与 `EVIDENCE/2026-12-09/` 未跟踪（??）、若干活文件修改（M） | 同上 |
| 审计员写入 | 仅本报告 `EVIDENCE/2026-12-09/audit/C-AUDIT-01.md`；未 `git add` | 只读纪律 |

**最终门禁快照（01:11 复跑）**

| 命令 | 结果 |
|---|---|
| `python prototype/board/tools/board_gate.py --check` | **PASS=11 / WARN=0 / INFO=1 / FAIL=0，exit 0**（INFO=check10 online 未发布 PENDING） |
| `python tools/board/validate_data.py --check` | **PASS 733/733 数值叶子**（surfaces199 / contract207 / governance39 / chain16 / pulse272），exit 0 |
| `node tools/validate-dashboard.js` | **DASHBOARD: PASS**（legacy retired 模式；metrics 22、csv rows 32、weighted_delivery 75.7%、1:1 51.3%），exit 0 |
| `node tools/check_freshness.js` | **FRESHNESS: PASS**（board files=5 inputs=23，docs_stale=0），exit 0 |
| `python tools/board/refresh.py --check` | 约 01:00 运行时因当时 board_gate FAIL=1 而 **exit 1**（其内部 `check_core.py` PASS、`check_governance.js` 23/0/0）；01:11 门禁转绿后未在最终快照重跑本命令 |
| `python scripts/governance/check_core.py --json` | 经 `refresh.py --check` 包装输出 `[check_core.py --json] PASS (exit 0)`；单独管道 `Select-Object -First 5` 曾因提前关管导致 `$LASTEXITCODE=1` 的假象，非真实失败 |

> 说明：会话刚开始（约 00:5x）`board_gate --check` 实测为 **PASS=9 / WARN=0 / INFO=1 / FAIL=2**（FAIL=check1 缺 `SHELL-DIFF.md`、check5 缺 4 张 sheet 截图）；
> 00:58 变为 **PASS=10 / FAIL=1**（4 截图经 assets/evidence 兜底转 PASS，仅剩 check1）；01:04:56 `SHELL-DIFF.md` 落盘后，01:06 起 **PASS=11 / FAIL=0**。
> 本报告结论以 01:11 最终快照为准，窗口内红项演变在第 2 节留痕。

---

## 1. 逐条结论表

> 结论口径：PASS=实测符合；FAIL=实测与验收口径不符；WARN=不阻断但需登记/注意；UNVERIFIED=本轮条件不足无法验证。

### 1.1 仓库基线与门禁

| # | 审计项 | 实测值 | 证据路径 / 命令 | 结论 |
|---|---|---|---|---|
| 1 | HEAD 与分支 | main @ `7ecd1f6`（2026-12-08 16:16） | `git rev-parse HEAD` / `git branch --show-current` | PASS（事实记录） |
| 2 | 工作树干净 | **不干净，55 项**（M12/RM9/R30/??4），含未跟踪 `prototype/`、`EVIDENCE/2026-12-09/` | `git status --porcelain=v1` | **WARN**（本轮封板未提交工作区，非审计造成；提交由负责人统一做） |
| 3 | board_gate 12 项 | 最终 **PASS=11 / INFO=1 / FAIL=0，exit 0**；INFO 为 check10 online=PENDING | `python prototype/board/tools/board_gate.py --check` | PASS（门禁自身绿；但见 #23、#31 两个门禁未覆盖的审计级 FAIL） |
| 4 | canonical 数据校验 | **733/733 PASS**（5 文件数值叶子 100% 覆盖 `_provenance`） | `python tools/board/validate_data.py --check` | PASS |
| 5 | 旧看板 dashboard 校验 | `DASHBOARD: PASS`（旧 HTML 归档 retired 模式，CSV↔metrics↔progress 等值仍校验） | `node tools/validate-dashboard.js` | PASS |
| 6 | 数据新鲜度 | `FRESHNESS: PASS`，board inputs=23，docs_stale=0 | `node tools/check_freshness.js` | PASS |
| 7 | refresh 只读 dry-run | 约 01:00 因门禁红 exit1（包装 check_core/check_governance 均 PASS）；门禁 01:06 转绿后未复跑 | `python tools/board/refresh.py --check` | **UNVERIFIED**（最终绿态下的 exit code 未在 01:11 复跑；命令本身只读） |

### 1.2 分母与分数口径（独立统计，不照抄提示数字）

| # | 审计项 | 实测值 | 证据路径 / 命令 | 结论 |
|---|---|---|---|---|
| 8 | 面总数 / 类型分母 | `surfaces[]` 独立计数 **63**；kind = **page23 / dialog21 / sheet16 / system3**（23+21+16+3=63），与 `denominator.by_kind` 完全一致 | `docs/board-data/surfaces.json`（`denominator` 与 `surfaces[]`）；Python `collections.Counter` | PASS |
| 9 | 状态分母 | `status_class` 独立计数 **measured20 / no_prototype41 / deprecated2**（20+41+2=63），与 `denominator.by_state` 一致；`prototype_exists` True22（=20 measured+2 deprecated）/False41 | 同上 | PASS |
| 10 | accepted=0 | 63 条 surface `accepted` **全部 false**；`contract.totals.accepted=0` | `surfaces.json` 遍历；`contract.json#totals` | PASS |
| 11 | 契约 14/63 与 G1–G5 | `contract.totals.surfaces=14`（`rows` 长度=14）；**G1=2 / G2=2 / G3=3 / G4=0 / G5=0** | `docs/board-data/contract.json#totals` | PASS |
| 12 | 锚点 / G4 状态格 | **anchors30 / bound28 / exempt2**；`coverage_state_cells="19/450"`，`coverage_state_cells_ratio=0.0422`（=4.22%，口径 4.2%） | `contract.json#totals`；gate check3 另对 rows.g3/g4 与 bindings 求和复核 PASS | PASS |
| 13 | 治理复合分与三标志 | `governance.composite.score=56.4`；`flags.formal_release_ready=false`、`controlled_handoff_ready=false`、`installer_signed=true`（scope=local_test_keystore） | `docs/board-data/governance.json#composite/#flags` | PASS |
| 14 | 全链路分 | `chain.total.score=43.7`（公式 43.65≈43.7） | `docs/board-data/chain.json#total` | PASS |
| 15 | sample 与 canonical 同值 | 20 项显式断言**全部 PASS**：14、G1–G5、accepted、30/28/2、19/450、0.0422、治理 56.4、链路 43.7、三标志、`profile.scores.total=null`、`shippable=false`；`sample.manifest.apps=63` | `prototype/board/data/board-data.sample.json` vs `docs/board-data/*.json`（Python 深比较） | PASS |
| 16 | 总分 NOT MEASURED / shippable | sample `profile.scores.total=null`、`profile.scores.shippable=false`；页面运行时显示「总分 NOT MEASURED / 100」「可交付 false」 | sample JSON；Playwright `#board` innerText | PASS |

### 1.3 页面产物与唯一入口 / URL / SHA

| # | 审计项 | 实测值 | 证据路径 / 命令 | 结论 |
|---|---|---|---|---|
| 17 | 0 accepted → 显著 Not Ready | 运行时 `#board` 顶部可见红色横幅 **「Not Ready · 未达可交付」**，正文「accepted=0、总分 NOT MEASURED、shippable=false」；静态模板 L560 为横幅模板，JS `notReady=(shippable===false)\|\|(accepted===0)` | Playwright 渲染 `file://…#board`；`prototype/board/PROJECT-BASELINE.html` L555–562 | PASS |
| 18 | 无独立 "Ready" / 无 `shippable:true` | 大小写敏感正则 `(?<![A-Za-z])Ready(?![A-Za-z])` 仅命中 "Not Ready" 内 2 处；`"shippable":true` 字面量 **0**，`"shippable":false` 1 处 | `Select-String` + Python 正则；gate check11 PASS | PASS |
| 19 | 总分 NOT MEASURED 上页 | HTML 源含 `NOT MEASURED` 14 处；`#board` 运行时显示「总分 NOT MEASURED」「加权/原型分 NOT MEASURED」 | `PROJECT-BASELINE.html`；Playwright | PASS |
| 20 | 磁盘唯一 active 看板 HTML | 看板类 HTML 仅 `prototype/board/PROJECT-BASELINE.html`（active 生成物）；另两份 `PROJECT-BASELINE.qt-original.html`、`PROJECT-BASELINE.template.html` 为壳源（gate check8 显式排除）；`app/src/main/assets/*.html`（3 个 Android 资产）、`design/final/autotask-ui-final-v2.html`（原型源）非看板 | 全仓 `Get-ChildItem -Recurse -Filter *.html`（排除 .git/build/node_modules/chrome-qa）；gate check8 PASS | PASS |
| 21 | `docs/` 下无 active 看板 HTML | `docs/` 下 HTML 仅 `docs/archive/board-20261208/AUTOTASK-BASELINE.html` 与 `…/PROJECT_STATUS.html`（归档冻结）；`docs/board/` 现仅 `README.md`（redirect） | 同上；`docs/board/README.md` | PASS |
| 22 | active 唯一 app_id | `prototype/board/PUBLISH.md`（L4/L9/L10/L26/L28/L44）与 `docs/archive/board-20261208/PUBLISH.md`（L7/L8/L18/L20）**均只有 `app_17kk1xmnbmb`**；sample JSON 内无 app_id；gate check9 PASS | 两 PUBLISH.md；`board-data.sample.json` 正则；gate check9 | PASS |
| 23 | 全仓第二 app_id 扫描 | 收紧正则（`app_[0-9a-z]{11,16}`，排除 build/chrome-qa 第三方产物）仅发现 **1 个历史残留**：`docs/audit/2026-12-02-consolidation-verification.md:68` 的 `app_17k5y7ak0y2`（旧看板 `icn55tlljywx.doubao.link`，2026-12-02 历史审计记录，非 active 登记、非 PUBLISH） | 全仓 `Select-String`；上下文见该文件 L66–68 | **WARN**（历史文档残留旧应用 ID；active 唯一 URL 不受影响，建议负责人确认旧 app 状态，勿在新板复用） |
| 24 | 本地 HTML sha = PUBLISH 登记 local sha | **不一致**：磁盘 `PROJECT-BASELINE.html` sha256=`8D2C7FA8C8276712F161C7B2E2A2E92D2C58C37488D8D22DB0243DF7B9C52974`（01:11 复算，mtime 00:56:45）；`PUBLISH.md:13` 仍登记 `8C17C87E7DA55316784C2374951E77A276A2BE3DE76F3826922511A19C5F2E29`（PUBLISH mtime 00:45:59，早于 HTML 重生成）。**gate check10 只校 online，不校 local 登记值，故门禁仍绿** | `Get-FileHash -Algorithm SHA256`；`prototype/board/PUBLISH.md:13`；gate check10 代码 L592–608 | **FAIL**（详见第 2 节 F-1） |
| 25 | online sha 未发布状态（不得写假 hash） | `PUBLISH.md:14` online sha256=`PENDING`（注明发布并 `+release-get` finished 后回填）；gate check10 输出 `NOT_PUBLISHED（online sha256=PENDING）`，INFO 不判红；**未发现伪造 64 位 online hash** | `prototype/board/PUBLISH.md:14`；gate check10 | PASS（online 实测一致性留待第二轮，见第 4 节） |
| 26 | 壳结构 SHA（独立复算，非只信 gate） | 用 `board_gate.normalize_structure` 独立复算：`.qt-original.html` 归一化 SHA=`4EF8C6369D773E9CF8F822211076C8D32178E8FC146170E230012C654AC2F0B5`，产出 HTML 归一化 SHA=`290A6686DD9C4DE652DEDA3EA105ACD0DFBC7B98FD60C1E8BE76A6EFDFA877DE`，与 `SHELL-DIFF.md:15-16` 登记一致；3 条 ALLOWED-DIFF 的 OLD 均在模板中，逐条替换后 `work == 归一化产出` 为 **True**；gate check1 PASS | `prototype/board/SHELL-DIFF.md`；`prototype/board/tools/board_gate.py` check1（L225–281）；Python import 复算 | PASS |
| 27 | 模板来源 SHA 与交接包 | Temp 交接 `…\Temp\qt-board-handoff\PROJECT-BASELINE.template.html` sha=`C6024AA6647DCDB3F2A2CDA731B91793F736C900EA9E2DF0B5D73521564D2316`，与仓库 `PROJECT-BASELINE.qt-original.html` **逐字节相同**；Temp `SCHEMA.json` sha=`630B99BDCB25BBD045E562BA0FE9F29142F29D28BB104451ACF109C7411815C3`（与提示一致）。仓库内另一份 `PROJECT-BASELINE.template.html`（工作壳，约 00:5x 实测 raw sha `4FA90FA2…287CA`）是修改后的工作副本，非 C6024 原件 | `Get-FileHash`（Temp 与 prototype/board）；`SHELL-DIFF.md:3-4` | PASS（命名易混，见第 3 节 S-6） |

### 1.4 数字真实性 / 图片 / 运行时

| # | 审计项 | 实测值 | 证据路径 / 命令 | 结论 |
|---|---|---|---|---|
| 28 | 随机抽 10 个页面 KPI/表格数字回溯 canonical | 固定种子 `random.Random(20261209)` 从渲染 DOM 的 `.big-num/.sb-item/.stage-count/.card-title/td` 抽 10 个：**8 个数值 token 全部命中 canonical 叶**（43.7→chain.total.score；56.4→governance.composite.score；41→surfaces.denominator.by_state.no_prototype；2→G1/G2/deprecated；29→governance.standard.pass；7→pulse.window_days；9→contract.task_graph.todo；8→contract.rows[1].bound）；另 2 个为散文中的**标识符/日期片段**（`TASK-0005` 的 `0005`、日期年份 `2026`），本就不是计数叶。未发现凭空 KPI | Playwright 渲染 + Python 遍历 5 个 JSON 叶；明细见 1.5 | PASS（方法与局限见 1.5） |
| 29 | 图片全本地 / 0 远程 `<img>` | `#prototypes` 路由运行时 **18 个 `<img>` 全部为本地 `assets/prototypes/*.png`，remote=0**；HTML 源无 `http(s)` 图片 `src`；gate check6「引用 18 个本地资产、磁盘 18 张 PNG、合计 4327 KB、无 http(s) 图片」PASS | Playwright `#prototypes`；`prototype/board/assets/prototypes/`（18 PNG）；gate check6 | PASS |
| 30 | 18 图可解码 / 0 裂图 / 0 console error | 滚动触发懒加载后 **18/18 `naturalWidth>0`，broken=0**（初次 800ms 采样曾见 1 张 naturalWidth=0，确认为屏外 `loading="lazy"`，滚动后正常）；6 条路由遍历 **console/page error = 0** | Playwright 滚动 + `document.images`；console 监听 | PASS |
| 31 | 41 面无原型显式标注 | `#prototypes` 路由运行时可见 **NO PROTOTYPE 叶子元素 = 41**（与 no_prototype=41 一致）；`NO CAPTURE=0`（4 张 sheet 已实截，未走 NO CAPTURE 兜底）；sample `manifest.apps` 中 `screenshot=="NO PROTOTYPE"` 恰 41 条 | Playwright `#prototypes`；`board-data.sample.json#manifest.apps` | PASS |
| 32 | 远程外部资源（非图片） | 页面 `<link>` 加载远程字体 CSS `https://miaoda.feishu.cn/fonts/css2?...`，运行时另请求 **28 个 `sf3-scmcdn-cn.feishucdn.com` 的 woff2**；均为字体而非图片。PUBLISH.md 仅声明「14 张本地 PNG、禁止远程图床」，**未声明字体 CDN 依赖**；离线时回退系统字体 | Playwright `request` 事件；`PROJECT-BASELINE.html` L7 | **WARN**（不违反"0 远程图片"，但非完全离线自包含，发布环境可达性留待第二轮） |
| 33 | 4 张 sheet 截图的 canonical 回填 | gate check5 最终 PASS（读 **sample.manifest.apps**，4 张 sheet 指向 `assets/prototypes/sheet-*.png`）；但 canonical `docs/board-data/surfaces.json`（mtime 00:49:28）中这 4 面 `screenshot` 仍为 `None`、`evidence` 仅 design/kt/registry 文本，**无本地图片叶**；截图实体在 `prototype/board/assets/prototypes/sheet-*.png` 与 `EVIDENCE/2026-12-09/shell/sheets/*.png`。gate check5 代码 L419–425 明确允许"evidence/派生层兜底、canonical 回填由维护者做" | `surfaces.json` 4 面；`board_gate.py` check5 L398–442；`EVIDENCE/2026-12-09/shell/sheets/` | **WARN**（门禁绿但 canonical 未回填，派生层与唯一数据源原则存在缝隙，建议维护者补 `screenshot` 叶） |
| 34 | 刷新器 `refresh_board.py` 可复现性 | **全仓不存在** `prototype/board/tools/refresh_board.py`（`prototype/board/tools/` 仅 `board_gate.py`、`generate_baseline.py`）；但该路径被 7 处引用（见第 3 节 S-2/S-4/S-5），`PUBLISH.md:35` 发布前刷新步骤 1 命令因此无法执行 | `Get-ChildItem -Recurse -Filter refresh_board.py`（空）；`Test-Path prototype/board/tools/refresh_board.py`=False | **FAIL**（详见第 2 节 F-2） |
| 35 | 生成器 / 门禁 / 字段映射齐备 | `prototype/board/tools/generate_baseline.py`（27,674 B）、`board_gate.py`（32,117 B）存在；`prototype/board/data/source-registry.json`（41,681 B，顶层 `schema/as_of/canonical_root/board_data_keys/rules/coverage_summary/fields`，`fields` 为 dict）存在；HTML 内嵌 `window.BOARD_DATA` 与 sample JSON **深比较完全相等** | 目录列表；Python `embedded == sample` | PASS |

### 1.5 随机 10 数字回溯明细（对应 #28）

| 页面 token | 页面来源（渲染文本） | canonical 回溯 | 结论 |
|---|---|---|---|
| `43.7` | 全链路 KPI「43.7 分 · 7 段加权」 | `chain.total.score=43.7` | PASS |
| `56.4` | 治理 KPI「56.4 分 · 审计复合」 | `governance.composite.score=56.4` | PASS |
| `41` | 「补无原型面：41 面缺原型」 | `surfaces.denominator.by_state.no_prototype=41` | PASS |
| `2` | 阶段带「到达 2 面 · accepted 0」（G1/G2） | `contract.totals.G1=2`、`G2=2`；`surfaces…deprecated=2` | PASS |
| `29` | 治理历史标准散文「GAP 标准判定 29/22/2/1」 | `governance.standard.pass=29` | PASS（历史标准，页面已标注"历史判断未复评"） |
| `7` | 「43.7 分 · 7 段加权」 | `pulse.window_days=7`（chain 为 7 段） | PASS |
| `9` | 表格/计数 token | `contract.task_graph.todo=9`（另 `pulse.commits[].files=9`） | PASS |
| `8` | 契约表单元格 | `contract.rows[1].bound=8`、`g3.classes.layout=8` 等 | PASS |
| `0005` | 治理阻塞散文「TASK-0005」 | 非数值叶（任务 ID 片段，非 KPI 计数） | N/A（标识符） |
| `2026` | 日期散文「2026-12-03」 | 非数值叶（日期年份片段） | N/A（日期） |

> 方法局限：首轮随机（种子同）曾抽到 commit sha 内的数字段（如 897/6207）与分数分子/分母（19/450），属哈希碎片与分式组成部分；
> 清洗为 KPI/表格选择器并对分式/百分比做组成匹配后，得到上表。结合 gate check4「抽取 41 个数字 token 全部命中 sample」与 #15 的 20 项深比较，
> 未发现页面凭空捏造的 KPI 数值。

---

## 2. FAIL 明细（差在哪、差多少、复现命令）

### F-1【审计级 FAIL，门禁未覆盖】PUBLISH 登记 local sha256 与当前磁盘 HTML 不一致

- **差在哪**：`prototype/board/PUBLISH.md:13` 登记的是 HTML 00:45 前的旧 hash；HTML 在 00:56:45 被重新生成（内容/大小变化），PUBLISH 未回填。
- **差多少**：
  - 磁盘实测 `8D2C7FA8C8276712F161C7B2E2A2E92D2C58C37488D8D22DB0243DF7B9C52974`
  - PUBLISH 登记 `8C17C87E7DA55316784C2374951E77A276A2BE3DE76F3826922511A19C5F2E29`
  - 两者均为 64 位 hex，但**逐字符不同**（HTML 大小也由会话初 152,561 B 变为 154,793 B）。
- **为什么 gate 没红**：`board_gate.py` check10（L592–608）只比对 online sha 与 local 实算值，**不校验 PUBLISH 里登记的 local sha**；未发布时 online=PENDING 直接 INFO。
- **复现命令**（仓库根，PowerShell）：
  ```powershell
  (Get-FileHash -Algorithm SHA256 'prototype\board\PROJECT-BASELINE.html').Hash
  Select-String -Path 'prototype\board\PUBLISH.md' -Pattern 'local sha256'
  ```
- **处置建议（仅建议，审计员不改）**：封板定稿后重跑生成器 → 用最终 HTML 的 sha256 回填 `PUBLISH.md:13`，并在发布后由 check10/第二轮审计核对三方一致。

### F-2【审计级 FAIL，发布 runbook 不可复现】`refresh_board.py` 被多处引用但磁盘不存在

- **差在哪**：文档/注释声称存在 `prototype/board/tools/refresh_board.py`（采集→重建→门禁的刷新器），实测 `prototype/board/tools/` 仅有 `board_gate.py`、`generate_baseline.py`。
- **差多少**：`Test-Path prototype/board/tools/refresh_board.py` = **False**；全仓 `Get-ChildItem -Recurse -Filter refresh_board.py` 无结果。引用点 7 处（见第 3 节 S-2/S-4/S-5）。
- **直接影响**：`prototype/board/PUBLISH.md:35` 发布前刷新顺序第 1 步 `python tools/refresh_board.py`（在 `prototype/board` 目录下解析为 `prototype/board/tools/refresh_board.py`）会报 "can't open file"，发布 runbook 第一步即失败。
- **复现命令**：
  ```powershell
  Test-Path 'prototype\board\tools\refresh_board.py'   # False
  python prototype/board/tools/refresh_board.py        # 期望：can't open file ... No such file
  Get-ChildItem -Recurse -File -Filter refresh_board.py | Where-Object { $_.FullName -notmatch '\\\.git\\' }
  ```
- **处置建议**：要么补齐该包装脚本（内部调 `generate_baseline.py` + `board_gate.py`），要么把 7 处引用统一改为实际存在的 `python tools/board/refresh.py`（仅刷 canonical）+ `python prototype/board/tools/generate_baseline.py`（重建 HTML）。

### 审计窗口内已消除的红项（留痕，非最终 FAIL）

- **R1 壳结构 SHA（会话初 FAIL）**：约 00:5x gate check1 报「缺少 `prototype/board/SHELL-DIFF.md`」；01:04:56 该文件落盘（88,608 B，含算法、TEMPLATE/OUTPUT 归一化 SHA、3 条 ALLOWED-DIFF 机器块），01:06 起 check1 PASS。审计员独立复算见 #26。
- **R2 4 张 measured 面缺截图（会话初 FAIL）**：`sheet-pack-detail / sheet-task-more / sheet-delete-confirm / sheet-signal-test`；00:53 前后 Playwright 实截 4 张 PNG 入 `EVIDENCE/2026-12-09/shell/sheets/` 并复制到 `prototype/board/assets/prototypes/`（资产 14→18），sample 回填 thumb/screenshot，check5 转 PASS。**但 canonical `surfaces.json` 未回填**（见 #33 WARN）。
- **check8 路径标签（窗口内修正）**：会话初 gate check9 输出误写「与 `docs/board/PUBLISH.md` 一致」（实际比对 `docs/archive/board-20261208/PUBLISH.md`）；01:06 输出已更正为 archive 路径，check8 亦正确识别「归档 2 个」。

---

## 3. 不实陈述（文档 / README / RECEIPT 声称与实测不符，附文件 + 行号）

> 只列"声称结果与当前实测不符"的条目；历史时点记录（如 `hourly/0100.md` 对 01:05 门禁的记录）若与当时一致则不算不实，见第 4 节。

- **S-1｜`prototype/board/PUBLISH.md:13`**：声称 local sha256 = `8C17C87E…2E29`，实测当前 HTML = `8D2C7FA8…52974`（详见 F-1）。**登记值过期**。
- **S-2｜`prototype/board/PUBLISH.md:35`**：发布前刷新步骤写 `python tools/refresh_board.py`，实测该文件不存在（详见 F-2）；同文件 L37「除已知 canonical 缺口外全 PASS」在审计窗口早期（约 00:5x gate FAIL=2）并不成立，01:06 后才真正全绿（措辞为过程性漂移，最终快照已绿）。
- **S-3｜`prototype/board/PUBLISH.md:44`**：称「本文件 app_id 与 `docs/board/PUBLISH.md` 保持一致，gate check9 校验」；实测 `docs/board/PUBLISH.md` **已不存在**（`docs/board/` 仅 `README.md`），check9 实际比对的是 `docs/archive/board-20261208/PUBLISH.md`（gate 01:06 输出可证）。路径陈述过期。
- **S-4｜`docs/board/README.md:13`**：redirect 表声称刷新器为 `prototype/board/tools/refresh_board.py`，实测缺失（F-2）。
- **S-5｜`README.md:352`**：看板说明写「刷新 `refresh_board.py`」（上下文为 `prototype/board/tools`），实测该文件不存在；同段 L351/L353 唯一入口与归档描述本身正确。
- **S-6｜`EVIDENCE/2026-12-09/PLAN.md:3`**：称 `PROJECT-BASELINE.template.html`（1068 行 / 54,967 B / SHA `C6024AA6…2316`）；实测 `C6024AA6…2316`、54,967 B 对应的是 **`PROJECT-BASELINE.qt-original.html`**（与 Temp 交接模板逐字节相同），仓库内 `PROJECT-BASELINE.template.html` 是另一份工作壳（约 00:5x raw sha `4FA90FA2…287CA`）。`SHELL-DIFF.md:3-4` 的命名说明与实测一致，反证 PLAN 该行把两个文件写反。
- **S-7｜`EVIDENCE/2026-12-09/PLAN.md:7`**：称缩略图「只用 `docs/board/assets/prototypes/` 的 14 张本地 PNG（复制进 `prototype/board/assets/prototypes/`）」；实测源目录 `docs/board/assets/` 已随归档移走（`docs/board/` 现仅 README.md），active 资产在 `prototype/board/assets/prototypes/` 且为 **18 张**（14+4 sheet 实截）。
- **S-8｜`prototype/board/PUBLISH.md:42-43`**：称「旧板 `docs/board/AUTOTASK-BASELINE.html` 本轮**不动**；归档完成前 gate check8 报 WARN，归档后自动转 PASS」；实测旧板已 `git mv` 归档到 `docs/archive/board-20261208/`，gate check8 已 PASS（01:06 输出「归档 2 个」）。叙述停留在归档前状态。
- **S-9｜`docs/board-data/README.md:40-41`**：真写刷新步骤称「重建**旧板 HTML** → 跑全部门禁」；实测 `tools/board/refresh.py` 明确不生成 HTML（`tools/board/refresh.py:685-686` 打印 `[skip] 本脚本只刷新 canonical 数据；HTML 由 …refresh_board.py 重建`），HTML 仅由 `prototype/board/tools/generate_baseline.py` 生成；与 `EVIDENCE/2026-12-09/hourly/0100.md:33` 一致。README 该句与现行职责划分不符。
- **S-10｜`tools/board/refresh.py:15-16` 与 `:685-686`**：注释称 HTML「由 `prototype/board/tools/refresh_board.py`（generate_baseline.py + board_gate.py）重建」，实测该包装脚本不存在（F-2）；注释指向空路径，属代码内不实指引。

> 说明：`EVIDENCE/2026-12-09/hourly/0100.md` 记录的 01:05 门禁 **PASS=8/WARN=1/INFO=1/FAIL=2** 与审计窗口初实测演变一致，属时点留痕，**不**列为不实；其 R1–R4 红项在 01:06 前基本消除（R4 未跟踪需 `git add`，仍未提交，见 #2）。

---

## 4. 我无法验证的项（缺什么条件）

1. **线上 HTML sha256 三方一致 + `+release-get` status=finished（第二轮核心）**：当前**未发布**，`PUBLISH.md:14` online=PENDING（符合"不得写假 hash"）。本轮按任务约定**未调用发布链**、无新 release_id；待 Organizer 通知"已发布"后，第二轮用
   `lark-cli apps +release-get --app-id app_17kk1xmnbmb --release-id <new_release_id>` 核对 `status=finished`，并下载/读取线上 HTML 校 sha256 = 本地 `8D2C7FA8…`（或发布时最终值）= `PUBLISH.md` 回填值。
2. **旧 release `7716842910589603002` 的 finished 状态**：仅 `PUBLISH.md:15` 与 `docs/archive/board-20261208/PUBLISH.md:9` 声称 status=finished（2026-12-08 旧板）；本轮未独立 `+release-get` 查询（避免鉴权/交互阻塞，且非本轮发布对象）。
3. **部署环境（doubao.link 域名）实际渲染与字体 CDN 可达性**：本轮仅以 `file://` + 无头 Chrome 桌面 1440×1000 渲染；`#prototypes` 18 图与 0 console error 已验，但线上域名、移动端 390×844 布局、远程字体在发布环境是否被允许/加载，需发布后第二轮验证。`PLAN.md:11` 声称的 6 路由 × 桌面/移动双视口共 12 张截图，`EVIDENCE/2026-12-09/shell/` 目前仅见 4 张 sheet 截图，未独立复跑全部截图。
4. **`docs/board/README.md:30` 的归档前历史门禁值**（`generate_baseline.py --check` 42 PASS/0 FAIL、`validate_data.py` 648/648）：当前工作树已含迁移且改动未提交，无法在不切换提交/不改动工作区的情况下复现"归档前"快照；当前实测为 validate 733/733、board_gate 11/1/0。该句为历史时点声明，本轮标 UNVERIFIED，不判假。
5. **41 面"无原型"在生产 Kotlin 侧是否确无对应实现**：本轮核验了 `surfaces.json`/sample 的标记、`prototype_exists=false` 与 evidence 路径文本存在性，未逐面打开 `app/src/main/java/...kt` 验证生产代码；`docs/audit/2026-12-02-consolidation-verification.md:68` 的旧 app `app_17k5y7ak0y2` 在线状态也未查询（历史应用，非当前发布对象）。
6. **`refresh.py --check` 最终绿态 exit code**：约 01:00 运行时因当时 board_gate FAIL=1 而 exit1（符合其"门禁红则非 0"设计）；01:11 board_gate 已 PASS=0 FAIL，但未在最终快照重跑 `refresh.py --check`，故其在最终绿态下的 exit0 留待第二轮或维护者复跑确认（命令只读，审计员可在第二轮补跑）。
7. **`check_core.py` 单独退出码**：经 `refresh.py --check` 包装观察到 PASS(exit 0)；单独 `python scripts/governance/check_core.py --json | Select-Object -First 5` 因管道提前关闭出现过 `$LASTEXITCODE=1` 的 BrokenPipe 假象，未以无管道方式单独复跑；不影响"check_core 经包装为 PASS"的结论。
8. **canonical 4 张 sheet 截图回填后的数值/证据一致性**：#33 的 WARN 需维护者把 `EVIDENCE/2026-12-09/shell/sheets/*.png` 或 `assets/prototypes/sheet-*.png` 回填进 `docs/board-data/surfaces.json` 的 `screenshot` 叶并过 `validate_data.py`；回填后 `_inputs`/`_provenance` 是否同步，本轮未发生该写入，无法验证。

---

## 附：本轮审计实际执行的只读命令清单（可复现）

```powershell
# 基线
git rev-parse HEAD; git log -1 --format='%h %ci %s'; git status --porcelain=v1; git branch --show-current
# 门禁 / 校验（均 --check 只读）
python prototype/board/tools/board_gate.py --check
python tools/board/validate_data.py --check
node tools/validate-dashboard.js
node tools/check_freshness.js
python tools/board/refresh.py --check
python scripts/governance/check_core.py --json
# 数据独立统计 / 深比较（Python 内联，不写文件）
#   surfaces.json Counter(kind/status_class/prototype_exists/accepted)
#   contract/governance/chain totals；sample↔canonical 20 项断言；HTML 内嵌 BOARD_DATA == sample
# 产物核查
Get-FileHash -Algorithm SHA256 prototype/board/PROJECT-BASELINE.html
Get-FileHash -Algorithm SHA256 prototype/board/PROJECT-BASELINE.qt-original.html
Get-FileHash -Algorithm SHA256 prototype/board/PROJECT-BASELINE.template.html
Get-FileHash -Algorithm SHA256 "$env:TEMP\qt-board-handoff\PROJECT-BASELINE.template.html"
Get-FileHash -Algorithm SHA256 "$env:TEMP\qt-board-handoff\SCHEMA.json"
Get-ChildItem -Recurse -File -Filter refresh_board.py
# 全仓 app_id / docs/board/data 引用扫描（Select-String / Grep）
# 运行时（Playwright + 无头 Chrome，file://，6 路由；图片/console/NO PROTOTYPE/数字回溯）
```

**审计结论一句话**：QT 壳封板的**数据口径、页面状态（Not Ready/shippable=false/NOT MEASURED）、唯一入口与唯一 active URL、壳结构 SHA、图片本地化与 41 面标注均实测通过**，最终 board_gate 11/1/0 绿；但存在 **2 个门禁未覆盖的审计级 FAIL**（PUBLISH local sha 过期、`refresh_board.py` 引用空路径）与若干文档过期/外部字体依赖/canonical 截图未回填 WARN，且**线上 SHA 与 release finished 状态按计划留待第二轮发布后核对**。
