# C-AUDIT-02 — QT 模板壳封板 · 第二轮独立只读审计（发布后）

- 审计员：C 线独立只读审计员（非产出者）。第一轮：`EVIDENCE/2026-12-09/audit/C-AUDIT-01.md`。
- 审计窗口：2026-12-09 02:12–02:25（UTC+8，`Get-Date` 实测基准 02:12:28 +08）。
- 纪律：未修改任何仓库业务文件；未 `git add/commit/push`；未发布；lark-cli 仅执行 `apps +release-get` 与 `apps +export`（只读/导出）。唯一写入物 = 本报告。`apps +export` 产物落在仓库外 `%TEMP%\c-audit-02-export\`（任务 A 明确授权的临时目录），未写仓库。
- 本轮所有数字均由审计员亲自跑命令/脚本测得，未照抄 RECEIPT/PUBLISH。

---

## 0. 审计时点 / 仓库 HEAD / 工作树是否干净

| 项 | 实测值 | 证据 / 命令 |
|---|---|---|
| 审计时点 | 2026-12-09 02:12:28 +08（UTC+8） | `Get-Date -Format 'yyyy-MM-dd HH:mm:ss zzz'` |
| 分支 | `main` | `git rev-parse --abbrev-ref HEAD` |
| HEAD | `e50ea7c6ee1158cbd6d9d054ad5a147ad244bf62` | `git rev-parse HEAD` |
| origin/main | `e50ea7c6ee1158cbd6d9d054ad5a147ad244bf62`（与 HEAD 相同） | `git rev-parse origin/main` |
| 未推送提交 | 无（`git log origin/main..HEAD` 为空）→ **封板提交已推送属实** | 同上 |
| 工作树 | 已跟踪文件**零改动、零暂存**；仅 1 个未跟踪文件 `?? EVIDENCE/2026-12-09/hourly/0205.md`（维护者小时证据，非审计员产生）。严格意义上工作树非完全 clean（有 `??`），但无 tracked 修改 | `git status --porcelain=v1`（审计前后各跑一次，结果一致） |
| 本地看板 | `prototype/board/PROJECT-BASELINE.html`，157,112 B，mtime 2026-12-09 01:47:01，sha256 `43496E31188715A413503EABF2D7D25AA075C2503999CD3DEEA109A14E685A29` | `Get-FileHash -Algorithm SHA256` |

> 审计期间 HEAD/HTML sha 稳定（写报告前复测仍为 `e50ea7c` / `43496E31…5A29`），未观察到维护者并发改树。

---

## 1. 逐条结论表

结论口径：PASS = 实测与要求一致；FAIL = 不一致且影响验收；WARN = 不阻断但需知悉/补登记；UNVERIFIED = 本轮条件不足无法证实。

### 1.A 发布链三方 SHA / release 状态 / 包完整性

| 编号 | 审计项 | 实测值 | 证据路径或命令 | 结论 |
|---|---|---|---|---|
| A1 | 本地 HTML sha256 | `43496E31188715A413503EABF2D7D25AA075C2503999CD3DEEA109A14E685A29`（与任务给定期望值逐字符一致） | `Get-FileHash prototype/board/PROJECT-BASELINE.html` | **PASS** |
| A2 | 线上导出包 `index.html` sha256 | `43496E31188715A413503EABF2D7D25AA075C2503999CD3DEEA109A14E685A29`（157,112 B，与本地逐字节相同） | `lark-cli apps +export --app-id app_17kk1xmnbmb --output ./c-audit-02.zip`（cwd=`%TEMP%\c-audit-02-export`）→ `Expand-Archive` → `Get-FileHash extracted/index.html` | **PASS** |
| A3 | PUBLISH 登记 local sha256 | `PUBLISH.md:13` = `43496E31…5A29`，与磁盘一致（第一轮 F-1「local 登记过期」已修复） | `prototype/board/PUBLISH.md:13` | **PASS** |
| A4 | PUBLISH 登记 online sha256 | `PUBLISH.md:14` = `43496E31…5A29`，与 export 包内 index.html 一致（无假 hash，已回填真实值） | `prototype/board/PUBLISH.md:14`；export 实测见 A2 | **PASS** |
| A5 | 当前 release_id | `PUBLISH.md:15` = `7716991912502840322`（与任务指定一致） | `prototype/board/PUBLISH.md:15` | **PASS** |
| A6 | release 发布状态 | `release-get` 返回 `ok:true`，`data.status="finished"`，`release_id=7716991912502840322`，`online_url=https://tcnn6hxs2924.doubao.link/app/app_17kk1xmnbmb`；created 01:51:44 / updated 01:51:57（UTC+8，与 PUBLISH 所写 01:51:57 吻合） | `lark-cli apps +release-get --app-id app_17kk1xmnbmb --release-id 7716991912502840322` | **PASS** |
| A7 | 包内 18 张 PNG 逐张比对 | export 解包 `assets/prototypes/` 下 **18 张 PNG**，与本地 `prototype/board/assets/prototypes/` 18 张**逐张字节数 + sha256 全部相等**（01–14 共 14 张 + sheet-delete-confirm/sheet-pack-detail/sheet-signal-test/sheet-task-more 共 4 张），无缺失、无多余 | 临时目录解包后 PowerShell 逐张 `Get-FileHash` 比对（18/18 `shaMatch=True`） | **PASS** |
| A8 | 包文件清单 | export zip 共 **21 个 entry = 19 个文件（index.html + 18 PNG）+ 2 个目录项**（`assets/`、`assets/prototypes/`）；任务 A「缺一张即 FAIL」未触发 | `[System.IO.Compression.ZipFile]::OpenRead(...).Entries` | **PASS** |
| A9 | PUBLISH 登记 `file_count=20`、`zip_size_bytes=4456844` | `release-get` 响应**不返回** file_count/zip_size；独立 `export` 返回 `size_bytes=4456990`，zip 内 19 文件/21 entry。登记值与 export 实测存在计数/压缩字节口径差（20 vs 19 文件；4,456,844 vs 4,456,990，差 146 B）。内容 sha 全一致，判定为 deploy 包 vs export 包的统计口径差，非资产缺失 | `PUBLISH.md:15`；export JSON `data.size_bytes`；zip entry 列表 | **WARN**（见 §2-W1、§3-S2-10） |
| A10 | 缺陷 release `7716989149773695942` 状态与表述 | `release-get` 实测该 release 服务端 `status="finished"`（01:40:20/01:40:32）。文档未把它说成成功：`PUBLISH.md:15,21`、`RECEIPT.md:62`、`EVIDENCE/2026-12-09/hourly/0150.md:35` 均明确标注「缺陷/历史/产物不全、不记为发布成功」。**finished ≠ 包完整**，表述准确 | `lark-cli apps +release-get --app-id app_17kk1xmnbmb --release-id 7716989149773695942`；上述文件行号 | **PASS** |

### 1.B 导出包本地渲染（不访问线上 URL，按发布规范）

对象：`%TEMP%\c-audit-02-export\extracted\index.html`（= 线上 export 包，sha 同 A2），Playwright + 本机 headless Chrome `C:\Program Files\Google\Chrome\Application\chrome.exe`，视口 1440×1000，file:// 打开，六路由全测。

| 编号 | 审计项 | 实测值 | 证据 / 命令 | 结论 |
|---|---|---|---|---|
| B1 | 裂图数（`document.images` 中 `naturalWidth===0`） | `#board` 18 图、`#prototypes` 36 图、其余路由各 18 图，**natural 状态与强制 eager+decode 后均为 0**（`zeroCount=0`） | Playwright 内联脚本（stdout JSON） | **PASS** |
| B2 | console error / pageerror / requestfailed | 六路由合计 `console_errors=[]`、`page_errors=[]`、`request_failed=[]` | 同上（`page.on("console"/"pageerror"/"requestfailed")`） | **PASS** |
| B3 | 落地页含 `Not Ready` 与 `NOT MEASURED` | 默认 `#board`：`hasNotReady=true`、`hasNotMeasured=true` | 同上（`document.body.innerText.includes(...)`） | **PASS** |
| B4 | 横向溢出 `scrollWidth-clientWidth` | 六路由均为 **0**（1440=clientWidth） | 同上 | **PASS** |
| B5 | 不得出现 `shippable:true` / 独立 `Ready` / 编造总分 | 六路由 `shippable===true` 均为 false；`(?<!Not )Ready` 匹配数=0；`BOARD_DATA.profile.scores.total=null` | 同上 | **PASS** |
| B6 | 路由级文案观察 | `#prototypes/#contract/#governance/#chain` 均含 `NOT MEASURED`；**`#pulse` 路由字面不含 `NOT MEASURED`**（但 `total=null` 且 gate check12 全局 PASS）。任务 B 要求的落地页 `#board` 已满足，此项仅为观察 | Playwright 六路由 JSON | **WARN**（见 §2-W7） |

### 1.C 门禁（仓库根，全部只读 `--check`）

| 编号 | 审计项 | 实测值 | 命令 | 结论 |
|---|---|---|---|---|
| C1 | board_gate | **PASS=12 / WARN=0 / INFO=0 / FAIL=0，exit 0**；check1 壳结构 3 条登记差异匹配；check6 18 本地资产/静态索引可打包；check10 本地 sha=磁盘、线上=本地；check11/12 诚实状态 | `python prototype/board/tools/board_gate.py --check` | **PASS** |
| C2 | validate_data | **733/733 PASS**（chain16 + contract207 + governance39 + pulse272 + surfaces199），exit 0 | `python tools/board/validate_data.py --check` | **PASS** |
| C3 | validate-dashboard | `DASHBOARD: PASS`（metrics 22、csv rows 32；weighted_delivery 75.7%、1:1 51.3%），exit 0 | `node tools/validate-dashboard.js` | **PASS** |
| C4 | check_freshness | `FRESHNESS: PASS`（metrics historical as_of=2026-12-06；board files=5 inputs=23；docs_stale=0），exit 0 | `node tools/check_freshness.js` | **PASS** |
| C5 | progress.js | `PROGRESS CHECK: PASS`，exit 0；`ui-1to1-closeout: 3/22 done, 10 doing, 9 todo`（全 22 任务口径） | `node tools/progress.js --check` | **PASS** |
| C6 | check_core | exit 0；尾部条目（handoff/status_name/status_verified/root_clutter/duplicates）均 PASS | `python scripts/governance/check_core.py --json` | **PASS** |
| C7 | refresh_board 一键链（第一轮 F-2 缺失，本轮复测） | `python prototype/board/tools/refresh_board.py --check` **exit 0**，`refresh=0 generate=0 gate=0`，HTML sha 前后均 `43496E31…`（**字节不变，确为只读**）；第一轮「脚本不存在却被 7 处引用」的 F-2 已修复 | 同命令；前后 `Get-FileHash` 比对 | **PASS** |

### 1.D 事实核对（RECEIPT / PUBLISH / README / STATE vs 实测，重点抓红写成绿）

| 编号 | 审计项 | 实测值 | 证据 / 命令 | 结论 |
|---|---|---|---|---|
| D1 | RECEIPT「P0 共 17：done3/doing6/todo8 → 未完成 14」 | 独立解析 `workflow/ui-1to1-closeout-tasks.json`：任务 22 条（P0=17、P1=5）；**P0 子集 `{done:3, doing:6, todo:8}`**，与 RECEIPT `EVIDENCE/2026-12-09/RECEIPT.md:39` 完全一致；全量状态 `{done:3, doing:10, todo:9}` 与 progress.js 一致 | Python 内联 Counter 统计 | **PASS** |
| D2 | RECEIPT「`p0_failed=6` 口径 = governance.blockers 条数」 | `docs/board-data/governance.json` 的 `/blockers` 数组长度=**6**；sample 实际路径 `/profile/scores/gate/p0_failed=6`（值正确；RECEIPT:38 写 `profile.gate.p0_failed` 路径少了 `scores.`，见 §3-S2-8） | Python 递归定位 | **PASS**（路径措辞 WARN） |
| D3 | 「4 个 sheet 截图已补拍但 canonical 未回填」 | `docs/board-data/surfaces.json` 中 `sheet-pack-detail / sheet-task-more / sheet-delete-confirm / sheet-signal-test` 的 `screenshot` 字段均为 **`None`**；板内 4 张 PNG 真实存在且入包（A7）。RECEIPT:72、STATE.json:69 如实披露 | Python 读取四 id | **PASS**（已知缺口，非隐瞒） |
| D4 | accepted=0 未被写成可交付 | `contract.totals.accepted=0`、63 面 accepted 全 false；RECEIPT:32-34 明确「Not Ready，不可交付上线」；STATE.json:71 同；运行时横幅 Not Ready、shippable=false（B5） | `contract.json`；RECEIPT/STATE；Playwright | **PASS** |
| D5 | NOT MEASURED 未被写成有分数 | sample `/profile/scores/total=null`、`weighted_proto.score=null`（display `NOT MEASURED`）；页面 `NOT MEASURED`；gate check12 PASS | sample JSON；Playwright；board_gate | **PASS** |
| D6 | 缺陷 release 未被说成成功 | 见 A10：三处文档均标缺陷/历史；服务端 `finished` 与「包完整成功」被正确区分 | 同 A10 | **PASS** |
| D7 | RECEIPT 门禁计数 `PASS=11/INFO=1` | 终态实测 **12/0/0/0**（C1）。RECEIPT:15 同句已括注「已转 PASS 后为 INFO=0」，11/INFO=1 是发布前 check10=INFO 的快照（与 `fresh-clone-gate.txt` 留存一致），非红写绿；建议终版回执补 12/0/0/0 | RECEIPT.md:15；`EVIDENCE/2026-12-09/fresh-clone-gate.txt` | **WARN**（见 §3-S2-6 同类） |
| D8 | RECEIPT「source-registry 215 条覆盖 sample 203 标量叶 100%」 | `source-registry.json` 的 `fields` 为 dict、**215 键**；`coverage_summary.sample_scalar_leaves=203`、`registry_entries=215`、`sample_targets_covered=203`（203/203） | Python 读 JSON | **PASS** |
| D9 | RECEIPT「线上包 file_count=20、zip 4,456,844、解包 18 PNG、渲染 0 裂」 | 18 PNG + index 内容 sha 全一致、导出包渲染 0 裂（A7/B1）；file_count/zip 字节口径见 A9/W1；B 方自存 `publish/online-bundle-render.json`（total18/broken[]/overflow0/console_errors[]/notReady=true/notMeasured=true）与本轮独立渲染一致 | `EVIDENCE/2026-12-09/publish/online-bundle-render.json`；本轮 A/B | **PASS**（计数口径 WARN） |
| D10 | STATE M-V2.4 状态与 done 一致性 | `STATE.json:56` M-V2.4 `status="in_progress"`，但 `done`（:64）已记「release finished、online sha=local sha」。验收项（:58）含 gate 12 项/online=local/Not Ready/NOT MEASURED 等，实测大多达成；状态未随发布收口为 done | `STATE.json:54-74` | **WARN**（见 §3-S2-6/7） |
| D11 | 分数口径未漂移 | `contract.totals`=14/63、G1–G5=2/2/3/0/0、anchors/bound/exempt=30/28/2、`coverage_state_cells=19/450`（0.0422）；`governance.composite.score=56.4`；`chain.total.score=43.7`；`surfaces.denominator`=63（23 page/21 dialog/16 sheet/3 system；measured20/no_prototype41/deprecated2）；sample 同名值一致 | 五本 canonical + sample Python 断言 | **PASS** |
| D12 | governance canonical 时点 | `governance.json` head=`7ecd1f6`、`as_of=2026-12-06`（check_freshness 标 historical PASS）；`/blockers` 6 条中 b2（CI #35 failed）、b3（52 项未提交）描述的状态已被后续提交与 CI #41 success（STATE.json:110-116）解决，但 canonical 未刷新 | `governance.json`；`check_freshness.js`；`STATE.json:110-116` | **WARN**（见 §2-W4） |

### 1.E 唯一入口 / 唯一 URL 复核

| 编号 | 审计项 | 实测值 | 证据 / 命令 | 结论 |
|---|---|---|---|---|
| E1 | active 看板 HTML 唯一 | 排除 `docs/archive/`、`EVIDENCE/` 后，看板命名（`*BASELINE*.html`/`*PROJECT-STATUS*.html`）仅 `prototype/board/PROJECT-BASELINE.html` 一个；`docs/` 下 HTML 仅归档目录 2 个（`docs/archive/board-20261208/AUTOTASK-BASELINE.html`、`PROJECT_STATUS.html`）。其余 HTML 为构建产物/设计源/壳源：`app/build/**`、`tasker-engine/build/**`、`build/**`（测试报告/Chrome QA/旧 ui-kit 副本）、`app/src/main/assets/*.html`（App 内置资产）、`design/final/autotask-ui-final-v2.html`（原型源）、`prototype/board/PROJECT-BASELINE.qt-original.html`/`.template.html`（壳源，gate check8 明确不计入） | `Get-ChildItem -Recurse -Filter *.html`；gate check8 源码 `board_gate.py:553-620`（`exclude_dirs={.git,build,.gradle,node_modules,app,.idea}`，:559；stray 命名判定 :557） | **PASS** |
| E2 | docs/board redirect | `docs/board/README.md` 为 redirect，明确指向 `prototype/board/PROJECT-BASELINE.html`，并列出 refresh/gate/PUBLISH | `docs/board/README.md` 全文 | **PASS** |
| E3 | 活文件 app_id 唯一 | 排除 archive/EVIDENCE 后，active app_id 仅 `app_17kk1xmnbmb`（出现于 `board_gate.py:625,630,632,684`、`PUBLISH.md:4,9,10,31,33,69`、`README.md:29,133,178`、`HANDOFF.md:11,49`、`STATE.json:58,64,101`）。旧 `app_17k5y7ak0y2` 仅存于历史审计文档 `docs/audit/2026-12-02-consolidation-verification.md:68`（历史、非 active，第一轮已标 WARN，本轮维持） | `Select-String 'app_17k[a-z0-9]+'` 全仓扫描 | **PASS**（旧 id 历史残留 WARN） |
| E4 | 未新建第二个 app | 本轮 release-get/export 均针对 `app_17kk1xmnbmb`；PUBLISH/README/STATE 均声明复用同一 app，未发现第二个 active app_id 或新 URL | lark-cli 调用记录；E3 扫描 | **PASS** |

---

## 2. FAIL 明细（差在哪、差多少、复现命令）

**本轮无硬 FAIL。** 任务 A–E 的核心验收（三方 SHA 一致、release finished、18 PNG 完整、导出包 0 裂图/0 console/0 溢出、全套门禁绿、P0/缺口/诚实状态属实、唯一入口/URL）全部 PASS。

以下为不阻断但需登记的 WARN 级偏差（含最接近「计数不符」的 W1），附复现：

- **W1（登记口径 / 可复核性，非资产缺失）**：`PUBLISH.md:15` 写 `file_count=20`、`zip_size_bytes=4456844`；`release-get` 不回显这两个字段，无法用该命令独立证实；`apps +export` 实测 `size_bytes=4456990`、zip 内 19 个文件 + 2 个目录项（21 entry）。差 146 B 压缩字节、计数口径 20 vs 19 文件。**18 张 PNG + index.html 逐张 sha256 全一致，故不构成「缺图」FAIL。**
  复现：
  ```powershell
  $cli='C:\Users\Administrator\AppData\Local\DoubaoWork\User Data\Profile 3\sandbox_envs_dir\envs\206c4746-d21e-499b-9843-0ba527bb293e\override_dlcs\lark-cli.exe'
  & $cli apps +release-get --app-id app_17kk1xmnbmb --release-id 7716991912502840322   # 无 file_count/zip_size 字段
  Set-Location $env:TEMP; New-Item -ItemType Directory -Force c-audit-02-export | Out-Null; Set-Location c-audit-02-export
  & $cli apps +export --app-id app_17kk1xmnbmb --output ./x.zip                       # data.size_bytes=4456990
  Add-Type -AssemblyName System.IO.Compression.FileSystem
  [System.IO.Compression.ZipFile]::OpenRead("$PWD\x.zip").Entries.Count               # 21
  ```
  建议（仅建议，审计员不改）：在 PUBLISH 注明「file_count/zip 为 deploy 响应口径；export 包为 19 文件/21 entry」，或补 deploy 响应原始 JSON 到 `EVIDENCE/2026-12-09/publish/`。

- **W2（文档发布后过期，详见 §3-S2-1~S2-5）**：`prototype/board/README.md` 多处仍写发布前状态（旧 sha B874、check10 INFO/PENDING、release 待回填、尚未 commit）。
- **W3（STATE 收口/指针滞后，详见 §3-S2-6/7）**：M-V2.4 仍 `in_progress`；`last_verified.commit=f354709` 滞后 HEAD `e50ea7c`，且 `last_verified.at=2026-12-09T03:00:00+08:00` 晚于本轮审计实测时刻 02:12（疑似预填，需维护者确认）。
- **W4（canonical 时点滞后）**：`governance.json` head=`7ecd1f6`/as_of=2026-12-06，blockers b2（CI #35 failed）、b3（52 项未提交）所述状态已被后续提交与 CI #41 success 解决，未随封板刷新；看板治理分 56.4/6 blockers 为旧快照（check_freshness 以 historical PASS 放行）。复现：`python -c "import json;g=json.load(open('docs/board-data/governance.json',encoding='utf-8'));print(g['head'],g['as_of'],len(g['blockers']))"`。
- **W5（已知缺口，已诚实披露）**：4 张 sheet canonical `screenshot=None`（D3），gate 走 evidence/板内截图兜底 PASS；待维护者回填后需重跑 `validate_data` 与 check2/check5。
- **W6（环境噪音）**：全仓 app_id 扫描时 `Get-ChildItem` 报 3 个失效目录联接 `.claude/skills/code-review`、`limrun-android-emulator`、`limrun-gradle`（Could not find a part of the path），不影响扫描结论；建议维护者清理失效 junction。
- **W7（文案观察）**：`#pulse` 路由字面无 `NOT MEASURED`（B6）；数据层 total=null、gate check12 全局 PASS，非造假，仅提示该路由可补一句未测说明以保持六视图一致。
- **W8（已知远程依赖）**：QT 壳自带 1 处远程字体样式表（README:169 已披露）；本轮导出包渲染 `request_failed=[]`（网络可达/缓存），弱网/离线回落未测（见 §4-U6）。

---

## 3. 不实陈述（文档 / README / RECEIPT / STATE 声称与实测不符，附文件 + 行号）

> 定性说明：本轮**未发现「把红写成绿」的严重不实**——没有把 FAIL 门禁说成 PASS、没有把 `accepted=0` 说成可交付、没有把 `NOT MEASURED` 写成具体分数、没有把缺陷 release `7716989149773695942` 说成发布成功、没有新建第二个 app。下列均为**发布后文档未同步更新（过期快照）或字段路径/口径不精确**，按 WARN 级列出，供维护者订正。

| 编号 | 文件:行号 | 声称内容（摘要） | 实测 | 性质 |
|---|---|---|---|---|
| S2-1 | `prototype/board/README.md:123` | 「最近一次收尾运行（2026-12-09，HTML sha `B874A620…5A32`）：PASS=11/WARN=0/INFO=1/FAIL=0」 | 当前磁盘 sha=`43496E31…5A29`（157,112 B，01:47），gate=**12/0/0/0**；B874 是发布前旧构建（`EVIDENCE/2026-12-09/shell/assertions.json` 的 `local_sha256=B874A620…`） | 旧快照被标为「最近一次」，过期 |
| S2-2 | `prototype/board/README.md:134` | check10「INFO，NOT_PUBLISHED（online=PENDING），发布后由 Organizer 回填」 | check10=**PASS**；`PUBLISH.md:13-14` 已登记 local/online=`43496E31…`，release finished | 发布后未更新 |
| S2-3 | `prototype/board/README.md:179` | 「新板 release_id 由 Organizer 发布后回填」（未完成语气） | `PUBLISH.md:15` 已填 `7716991912502840322`（finished） | 发布后未更新 |
| S2-4 | `prototype/board/README.md:185` | 「online sha256 / 新 release_id 待回填（gate check10 当前 INFO）」 | 均已回填，check10=PASS | 发布后未更新 |
| S2-5 | `prototype/board/README.md:186` | 「`prototype/board/` 尚未 commit；提交后 fresh clone…」 | HEAD=`e50ea7c` 已含该目录（提交 `1097fee` 等），`origin/main=HEAD`，tracked 干净 | 与 git 实测相反 |
| S2-6 | `STATE.json:63` | M-V2.4 done：「board_gate.py 12 项加严…PASS=11/WARN=0/FAIL=0」 | 终态 **12/0/0/0**；「12 项」与「PASS=11」在发布后语境并存易误读（11P+1I 是发布前 check10=INFO 时的状态，见 `fresh-clone-gate.txt`） | 计数未更新到终态 |
| S2-7 | `STATE.json:99-101` | `last_verified.commit=f354709`、`at=2026-12-09T03:00:00+08:00`、by 文本「gate 11/0/1/0」 | HEAD=`e50ea7c`（其后 3 个提交）；本轮实测时刻 02:12，`at=03:00` 为未来时间戳（疑似预填）；终态 gate 12/0/0/0 | 指针/时间戳滞后或预填，需维护者确认 |
| S2-8 | `EVIDENCE/2026-12-09/RECEIPT.md:38` | 「`profile.gate.p0_failed = 6`」 | sample 实际路径为 `/profile/scores/gate/p0_failed`（值=6 正确，口径=governance.blockers=6 正确） | 字段路径少 `scores.`，值无误 |
| S2-9 | `EVIDENCE/2026-12-09/RECEIPT.md:46` | 「12 条渲染（6 路由×1440/390）全 PASS」，证据 `shell/assertions.json` | 该文件 `local_sha256=B874A620…`、`online_sha256=PENDING`，对应**发布前构建**；终版 43496E31 的桌面六路由已由本轮导出包独立渲染通过（B 段），但终版移动端 390×844 本轮未复跑（§4-U4） | 证据版本与最终 sha 不同版，建议补终版截图/说明 |
| S2-10 | `prototype/board/PUBLISH.md:15` | `file_count=20`、`zip_size_bytes=4456844` | release-get 不回显；export 实测 19 文件/21 entry、`size_bytes=4456990`（内容 sha 全一致） | 登记口径未标注来源，无法经 release-get 复核（W1） |

**经核对不构成不实陈述的关键点（反向确认）**：

- `RECEIPT.md:32-34` 与 `STATE.json:71` 均明确 `accepted=0 → Not Ready、shippable=false、不可交付`，未把 0 accepted 写成可交付。
- `RECEIPT.md:21,26` 与 sample/页面均为 `NOT MEASURED`/`total=null`，未编造总分。
- `PUBLISH.md:15,21`、`RECEIPT.md:62`、`hourly/0150.md:35` 均把缺陷 release `7716989149773695942` 标为历史缺陷（`file_count=2`、漏打包资产），未声称其成功；本轮 release-get 实测其 `status=finished`，文档未把「finished」等同于「发布成功」。
- `PUBLISH.md:4,9`、`README.md:29`、`STATE.json:58,64` 均声明复用 `app_17kk1xmnbmb`，未新建第二个 app。

---

## 4. 我无法验证的项（说明缺什么条件）

- **U1 线上 URL 真实浏览器渲染**：按发布规范本轮不访问 `https://tcnn6hxs2924.doubao.link/app/app_17kk1xmnbmb`；「线上可渲染」由**服务端 export 包本地 file:// 渲染**替代，非线上域名实拍。若需线上实拍，需授权浏览器登录态/网络访问。
- **U2 `file_count=20` / `zip_size_bytes=4456844` 的发布时原始值**：`+release-get` 响应不含这两个字段；需 deploy 时的原始 JSON 或发布流水线日志才能逐字复核（本轮 export 仅能证明导出包内容完整，见 W1）。
- **U3 线上字节与 export 包完全同源**：本轮以 `apps +export` 下载的 `index.html` sha = 本地 sha 作为「线上发布产物」证据；未直接 HTTPS GET 线上 URL 取字节（规范禁止链接自检）。若托管侧存在边缘转码/压缩/缓存改写，未排除；但 export 是服务端发布包，可信度高。
- **U4 终版移动端 390×844 渲染**：任务 B 指定 1440×1000，本轮仅跑桌面六路由；`shell/assertions.json` 的 390 截图对应发布前 B874 构建（S2-9），终版 43496E31 的移动端未由审计员复跑。
- **U5 真机 E2E**：真机 `RPT0220428003767` 仍 offline（`RECEIPT.md:73`、`STATE.json:84`），`real_e2e=0` 无法验证；G4 仅 AVD 测量。
- **U6 弱网/离线字体与静态资源可达性**：QT 壳自带 1 处远程字体（README:169），本轮渲染 `request_failed=[]`（网络可达），未在断网/弱网下验证字体回落与 `assets/prototypes/` 相对路径在 HTTP 托管下的 MIME/缓存头。
- **U7 旧 release `7716842910589603002`（2026-12-08 旧板）状态**：本轮未对其执行 release-get（第一轮亦未查）；不影响当前线上 release。
- **U8 canonical governance 是否应在封板后刷新**：`governance.json` 仍为 2026-12-06/head `7ecd1f6`，blockers b2/b3 与当前 git/CI 状态不符（W4）；是否刷新属维护者决策，审计员只读不代改，刷新后的 `_provenance/_inputs` 一致性也未验证。
- **U9 4 张 sheet 截图回填 canonical 后的一致性**：当前 `surfaces.json.screenshot=None`（D3）；待维护者回填后，其 `_provenance._inputs` sha 与板内 PNG 的对应关系需另行校验。
- **U10 发布包在 doubao.link 托管环境的 HTTP 静态服务行为**：export 解包 + file:// 已验证相对路径与图片可用，但线上 HTTP 的 Content-Type、相对路径 base、缓存策略未验证（不访问 URL）。

---

## 附录 A：本轮可复现命令（均为只读 / 导出，仓库根执行）

```powershell
# 0. 基线
git rev-parse HEAD; git rev-parse origin/main; git status --porcelain=v1
Get-FileHash -Algorithm SHA256 prototype/board/PROJECT-BASELINE.html

# 1. 门禁（只读 --check）
python prototype/board/tools/board_gate.py --check
python tools/board/validate_data.py --check
node tools/validate-dashboard.js
node tools/check_freshness.js
node tools/progress.js --check
python scripts/governance/check_core.py --json
python prototype/board/tools/refresh_board.py --check   # 前后比对 HTML sha 应不变

# 2. 发布链（lark-cli 仅 release-get / export；export 必须用当前目录相对路径）
$cli='C:\Users\Administrator\AppData\Local\DoubaoWork\User Data\Profile 3\sandbox_envs_dir\envs\206c4746-d21e-499b-9843-0ba527bb293e\override_dlcs\lark-cli.exe'
& $cli apps +release-get --app-id app_17kk1xmnbmb --release-id 7716991912502840322
Set-Location $env:TEMP; New-Item -ItemType Directory -Force c-audit-02-export | Out-Null; Set-Location c-audit-02-export
& $cli apps +export --app-id app_17kk1xmnbmb --output ./c-audit-02.zip
Expand-Archive -LiteralPath .\c-audit-02.zip -DestinationPath .\extracted -Force
Get-FileHash .\extracted\index.html
Get-ChildItem -Recurse -File .\extracted\assets\prototypes -Filter *.png | Measure-Object | Select-Object Count

# 3. 唯一入口 / 唯一 URL
Get-ChildItem -Recurse -File -Filter *.html | Where-Object { $_.FullName -notmatch '\\docs\\archive\\' -and $_.FullName -notmatch '\\EVIDENCE\\' }
Get-ChildItem -Recurse -File -Include *.md,*.json,*.html,*.js,*.py -Path . |
  Where-Object { $_.FullName -notmatch '\\docs\\archive\\' -and $_.FullName -notmatch '\\EVIDENCE\\' } |
  Select-String -Pattern 'app_17k[a-z0-9]+' -AllMatches
```

## 附录 B：审计员纪律声明

- 未修改仓库任何文件；未执行 `git add/commit/push`；未调用任何发布/部署写接口（仅 `release-get` 与 `export`）。
- 唯一写入物为本报告 `EVIDENCE/2026-12-09/audit/C-AUDIT-02.md`；`apps +export` 产物位于仓库外 `%TEMP%\c-audit-02-export\`（任务授权临时目录）。
- 第一轮报告：`EVIDENCE/2026-12-09/audit/C-AUDIT-01.md`（其 F-1 local sha 过期、F-2 refresh_board.py 缺失两项本轮均已复测修复：A3、C7）。
