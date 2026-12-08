# prototype/board — AutoTask 唯一 active 看板

> 这是 AutoTask V2.0-Core 的**唯一 active 项目看板**。成品是 `PROJECT-BASELINE.html`（双击即可离线打开，数据已注入，不依赖网络）。
> 旧板已归档到 `docs/archive/board-20261208/`，`docs/board/README.md` 只做 redirect 指向本目录。
> 本目录由「QT 脱敏模板壳 + 数据驱动生成器 + 12 项门禁 + 一键刷新器」组成；**发布由 Organizer 收口，本任务不发布、不 commit/push**。

---

## 1. 一句话讲清这套东西（ELI5）

- `PROJECT-BASELINE.qt-original.html`：别人给的 QT 模板原件，**只读基准**，用来证明我们改了哪些结构。
- `PROJECT-BASELINE.template.html`：我们的工作壳（把项目名、数据都改成占位符，运行时填）。
- `tools/generate_baseline.py`：读 `docs/board-data/` 五本 canonical，把数据塞进壳，**生成** `PROJECT-BASELINE.html`。
- `tools/board_gate.py`：12 项自动检查，保证看板和 canonical 对得上、没有第二份看板、没有假截图、没有编造总分。
- `tools/refresh_board.py`：一键链路「刷 canonical → 重建 HTML → 跑门禁」。
- `SHELL-DIFF.md`：登记壳相对 QT 原件的结构差异，最多 3 条机器块，gate check1 逐字符校验。
- `PUBLISH.md`：发布登记（app_id、online/local sha、release_id），**发布动作不在本任务范围**。

---

## 2. 目录结构

```
prototype/board/
├── PROJECT-BASELINE.html            # 生成物（禁止手改；由 generate_baseline.py 重建）
├── PROJECT-BASELINE.template.html    # 工作壳（含 __PROJECT_NAME__ / __BOARD_DATA__ 占位符）
├── PROJECT-BASELINE.qt-original.html# QT 原始只读基准（raw SHA256 C6024AA6…D2316）
├── SHELL-DIFF.md                    # 壳结构差异 + 3 条 ALLOWED-DIFF 机器块（gate check1）
├── PUBLISH.md                       # 唯一发布登记（app_17kk1xmnbmb；发布由 Organizer 执行）
├── README.md                        # 本文件
├── assets/prototypes/               # 18 张本地原型缩略图（14 原始 + 4 补拍 sheet），禁止远程图床
├── data/
│   ├── board-data.sample.json       # 生成器产物（build_artifact:true，六键内存组装的落盘样本）
│   └── source-registry.json         # 来源注册表（A 维护；生成器只读提示，不代写）
└── tools/
    ├── generate_baseline.py          # 五本 canonical → 六键 → 注入壳 → 写 HTML + sample
    ├── board_gate.py                # 12 项门禁（--check 只读，exit 0/1）
    └── refresh_board.py             # 一键刷新：tools/board/refresh.py → generate → gate
```

路由截图（12 张）**不属于看板资产**，放在证据目录 `EVIDENCE/2026-12-09/shell/`（见第 8 节）。

---

## 3. 生成链与常用命令（仓库根执行）

```powershell
# 1) 重建 HTML（读 canonical，写 PROJECT-BASELINE.html 与 data/board-data.sample.json）
python prototype/board/tools/generate_baseline.py

# 1b) 只在内存构建、不写盘（CI/自检用，exit 0 表示可生成）
python prototype/board/tools/generate_baseline.py --check

# 2) 跑 12 项门禁（只读；PASS/WARN/INFO 不阻断，FAIL 时 exit 1）
python prototype/board/tools/board_gate.py --check

# 3) 一键刷新（真实链路，见第 5 节）
python prototype/board/tools/refresh_board.py          # 真写
python prototype/board/tools/refresh_board.py --check   # 只算不写
```

**改了壳之后的固定顺序**（否则 gate check1 会红）：

1. 改 `PROJECT-BASELINE.template.html`；
2. `python prototype/board/tools/generate_baseline.py` 重建 HTML；
3. 重算 `SHELL-DIFF.md`（本 session 复算脚本：`python EVIDENCE/2026-12-09/_build_shelldiff.py`，它复用 `board_gate.normalize_structure`，把差异聚成 ≤3 条机器块并模拟逐字符还原）；
4. `python prototype/board/tools/board_gate.py --check`。

> 不要手改 `PROJECT-BASELINE.html`（每次生成会被覆盖）；不要手改 `SHELL-DIFF.md` 里的 OLD/NEW 大块（由构建器生成）。

---

## 4. 数据源（只读 canonical + 生成物）

生成器**只读**以下五本 canonical（`docs/board-data/`，维护者所有，本任务不改数值）：

| 文件 | 供给看板的键 |
|---|---|
| `surfaces.json` | 63 面清单、measured/no_prototype/deprecated 计数、每面 prototype_ref/screenshot/evidence |
| `contract.json` | G1–G5 计数、anchors/bound/exempt、G4 覆盖 19/450、bindings |
| `governance.json` | composite 56.4、`formal_release_ready=false`、缺口与证据 |
| `chain.json` | 链路总分 43.7、E0–E5 阶段与证据 |
| `pulse.json` | commits 84、uncommitted 27（dict list）等脉搏 |

- `data/source-registry.json`：来源注册表，**由 A 维护、已存在**；生成器仅提示「可读」，不实际加载映射、更不代写。
- `data/board-data.sample.json`：生成器落盘的六键样本（profile/manifest/alignment/governance/chain/pulse），`build_artifact:true`，用于人工核对注入内容；它是产物，不是第二真值。
- 看板上所有数字都必须能在 sample 里找到同值（gate check4 抽 41 个数字 token 对账）。

---

## 5. 刷新器真实路径与行为（口径对齐）

统一入口是 **`prototype/board/tools/refresh_board.py`**（不是 `tools/refresh_board.py`，也不是归档旧板里的脚本）。它内部按固定顺序执行：

1. **采集/刷新 canonical**：调 `tools/board/refresh.py`（内部复用 `tools/board/collect_git_pulse.py`），只刷 `docs/board-data/*.json`；2026-12-09 起该脚本**只刷 canonical、不再生成 HTML**。
2. **重建 HTML**：调 `prototype/board/tools/generate_baseline.py` 写 `prototype/board/PROJECT-BASELINE.html`。
3. **门禁**：调 `prototype/board/tools/board_gate.py --check`（12 项）。
4. **diff 摘要**：打印刷新前后 HTML sha256、是否变化，以及 `refresh=/generate=/gate=` 退出码；任一步失败容错继续，最后按 gate/generate/refresh 退出码汇总 exit 1。

`--check` 模式下 refresh/generate 都走 `--check`（不写盘），gate 始终只读。

> **禁止反向调用**已归档的 `docs/archive/board-20261208/generate_baseline.py`（旧板只读归档）。也不要先发布再刷新，否则线上是旧快照。

---

## 6. 六个视图（hash 路由）

| 路由 | 视图 | 内容 |
|---|---|---|
| `#board` | 总览 | Not Ready 横幅、KPI、blockers/next-steps（全部数据驱动） |
| `#prototypes` | 原型 | 63 面缩略图墙、状态筛选、本地截图、NO PROTOTYPE / NO CAPTURE 占位 |
| `#contract` | 契约 | G1–G5、锚点/边界/豁免、G4 覆盖矩阵、bindings |
| `#governance` | 治理 | composite、formal_release_ready、缺口表与证据 |
| `#chain` | 链路 | E0–E5 任务包链路、输入/输出/证据 |
| `#pulse` | 脉搏 | commits/uncommitted 等 git 脉搏 |

壳保留 QT 模板的六视图、CSS 变量、布局、inspector 抽屉、过滤器、hash 路由与移动端断点；本轮只做项目名 token 化、QT 叙事数据驱动、占位符保留，以及末尾一段**响应式防溢出补丁**（`min-width:0`、长 mono 换行、`overflow-x:hidden`、表格/侧导航内部滚动），不改配色与既有 900px 断点。

---

## 7. 门禁 12 项与当前结果

最近一次收尾运行（2026-12-09 封板，HTML sha `43496E31…5A29`，157,112 B）：**PASS=12 / WARN=0 / INFO=0 / FAIL=0，exit 0**。

1. 壳结构 SHA：模板 vs 产出归一化 SHA，3 条 ALLOWED-DIFF 全部匹配（≤3）。
2. manifest=磁盘：63 面 prototype_ref/screenshot 与磁盘对账。
3. alignment=契约：G1–G5=[2,2,3,0,0]，anchors/bound/exempt=30/28/2，G4=19/450，bindings=3 份。
4. page=data：41 个数字 token 全部能在 sample 找到同值。
5. 每面 source+screenshot：63 面均有 evidence；截图为存在路径 / NO PROTOTYPE / evidence 本地兜底；4 张补拍 sheet 为 captured。
6. 缩略图本地且不超限：18 张本地 PNG 共 4327 KB，无 http(s) 图片。
7. 无死链：6 个 hash 路由齐全，本地引用可解析。
8. 唯一 active 入口（三态）：`prototype/board/PROJECT-BASELINE.html` 唯一 active；`docs/archive/board-20261208/*.html` 归档（不计 active 但必须存在可追溯）；此外无第三份看板 HTML；`docs/board/README.md` redirect 正常。
9. 唯一 URL：app_id=`app_17kk1xmnbmb`，与归档 `docs/archive/board-20261208/PUBLISH.md` 一致。
10. online SHA=local SHA：**PASS**（已发布）。PUBLISH.md 登记的 local sha256 与磁盘一致、online sha256 与本地一致（`43496E31…5A29`，release `7716991912502840322`）；另加"PUBLISH.md local sha 必须等于磁盘"的登记一致性校验（错值/缺失即 FAIL）。
11. 0 accepted → Not Ready：页面含 Not Ready，无 Ready/shippable:true。
12. 总分 NOT MEASURED：`profile.scores.total=null`，页面显示 NOT MEASURED，无编造总分。

> check10 在**未发布**时会是 INFO（online=PENDING，不判红）；**已发布后必须是 PASS**（local=online=磁盘 sha），登记值过期或缺失即 FAIL。check11/check12 是**刻意的诚实状态**——契约 accepted=0、总分未测，看板不得显示「就绪」或编造分数。

---

## 8. 截图验证（12 路由，0 console / 0 裂图 / 0 横向溢出）

- 脚本：`EVIDENCE/2026-12-09/_capture_routes.py`（Playwright + 本机 Chrome `C:\Program Files\Google\Chrome\Application\chrome.exe`）。
- 视口：桌面 1440×1000、移动 390×844；路由 board/prototypes/contract/governance/chain/pulse，共 12 张。
- 断言（`EVIDENCE/2026-12-09/shell/assertions.json`，`all_passed=true`）：console error=0、`img.naturalWidth>0`（0 裂图）、`documentElement.scrollWidth <= clientWidth+1`（无横向溢出）、page error=0。
- 截图清单（`EVIDENCE/2026-12-09/shell/`）：`board-1440.png`、`prototypes-1440.png`、`contract-1440.png`、`governance-1440.png`、`chain-1440.png`、`pulse-1440.png`，以及对应 `-390.png` 六张。

### 8.1 四张补拍 sheet 留痕（审计项）

以下 4 面在 canonical `surfaces.json` 里是 **measured 但原本无截图**。本轮**没有伪造、没有拿别的图顶替、没有改 canonical 数字**，而是 2026-12-09 从唯一原型源 `design/final/autotask-ui-final-v2.html` 用 Playwright 真实触发 sheet/confirm 后截取（1440 宽，sheet 框约 388px 宽，0 console error）：

| 面 id | 触发方式（原型源全局函数） | 截图 |
|---|---|---|
| `sheet-pack-detail` | `openPack('daily')`（日常效率模板包详情） | `assets/prototypes/sheet-pack-detail.png` |
| `sheet-task-more` | `openTaskMore()`（任务操作更多菜单） | `assets/prototypes/sheet-task-more.png` |
| `sheet-delete-confirm` | `openConfirm('删除任务', …, 'danger', noop)` | `assets/prototypes/sheet-delete-confirm.png` |
| `sheet-signal-test` | `openSignalTest()`（发送测试信号） | `assets/prototypes/sheet-signal-test.png` |

- 落点一（板内资产，gate check6 对账）：`prototype/board/assets/prototypes/sheet-*.png`（4 张，约 413–433 KB/张）。
- 落点二（证据留痕）：`EVIDENCE/2026-12-09/shell/sheets/sheet-*.png`，触发与尺寸元数据见 `EVIDENCE/2026-12-09/shell/sheet-captures.json`（`all_ok=true`）。
- 生成器映射：`tools/generate_baseline.py` 的 `SHEET_CAPTURE_IDS` + `sheet_capture_override()` 把这 4 面 thumb 指向板内相对路径，`capture_status=captured`；若磁盘缺图则显式返回 `NO CAPTURE`（页面显示「NO CAPTURE（measured，无原型截图）」，gate 对该 4 面降 WARN），绝不静默用错图。
- **已知缺口（不算 PASS 之外的额外结论）**：canonical `docs/board-data/surfaces.json` 由维护者所有，本轮**未回填**这 4 面的 screenshot 字段；板内截图与证据已齐，待维护者回填 canonical 后 gate check2/check5 的对账口径会进一步收敛。在此之前 gate check5 对这 4 面按 captured 处理（截图真实存在），canonical 回填是后续维护动作。

---

## 9. 远程资源与离线留痕（审计项）

- 壳保留 QT 模板自带的 1 处远程字体样式表（非图片/非数据），离线时回落系统字体；未新增任何远程图片或图床。
- **除该字体外 0 远程资源、0 远程图**（gate check6 只认 `assets/prototypes/` 本地 PNG；其余脚本/样式均内联或本地相对路径）。
- 该字体 `<link>` 是 QT 原始壳自带，**不得删除**：删除会改变壳结构归一化 SHA 并破坏 check1 的 ALLOWED-DIFF 还原；离线时浏览器自动回退到壳内系统字体栈。详见 `SHELL-DIFF.md` 第 5 节。
- **静态资产索引（发布可打包性）**：18 张 PNG 以隐藏 `<img src="assets/prototypes/...">` 出现在 HTML 里（`#asset-index`，由 `generate_baseline.py` 按 sample 实际引用自动生成、每张一行），专供发布爬虫打包；页面渲染仍用 BOARD_DATA 的路径。发布爬虫只扫静态 `src/url()/link`，只写在 JS 数据字符串里的图片路径不会被打包（2026-12-09 首次发布曾因此 `file_count=2`、线上全裂图）；gate check6 已加断言：剔除 `window.BOARD_DATA` 脚本后，sample 里每张 PNG 必须有静态 `src`/CSS `url()` 引用，否则 FAIL 并列出缺失路径。

---

## 10. 发布与边界

- 唯一发布 app_id：`app_17kk1xmnbmb`（线上 `https://tcnn6hxs2924.doubao.link/app/app_17kk1xmnbmb`），**禁止新建第二个 app**；发布命令、online sha 与 release_id 见 `PUBLISH.md`。
- **当前线上 release**：`7716991912502840322`（2026-12-09 01:51:57 finished，`file_count=20`、zip 4,456,844 B 来自 deploy 返回；`+export` 侧为 19 文件 / 4,456,990 B，两者口径不同、内容 sha 逐张一致）。
- `release_id 7716842910589603002` 是 **2026-12-08 旧板 release（历史）**；`7716989149773695942` 是 **2026-12-09 缺陷 release（历史）**：`file_count=2`、漏打包 18 张资产、线上裂图，已被当前 release 取代。
- 本任务边界：不 commit/push、不发布、不改 `docs/board-data/` 数值、不写 `data/source-registry.json`、不删文件、不动 `docs/archive/` 与 `docs/board/README.md`（Organizer 所有）、不新建第二个 app；`EVIDENCE/` 只增不改。

## 11. 已知缺口 / 后续

1. 4 张补拍 sheet 的 canonical `surfaces.json` screenshot 字段待维护者回填（见 8.1）。
2. 已发布：online sha256 与 release_id 已回填 `PUBLISH.md`（gate check10 = PASS）。后续重发布必须重新回填 local/online 两个 sha，否则 check10 FAIL。
3. `prototype/board/` 已入库（提交 `d363226` + 修复 `1097fee`）；提交后 fresh clone 直接可跑 gate（`EVIDENCE/2026-12-09/fresh-clone-after-commit.md`：12/0/0/0）。
4. 看板是只读快照：`accepted=0`、总分 NOT MEASURED、`formal_release_ready=false` 是当前真实状态，不是缺陷。
