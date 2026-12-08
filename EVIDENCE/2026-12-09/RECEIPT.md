# RECEIPT — QT 模板壳封板（2026-12-09）

一页回执。所有数字都可点开证据；没有证据的项列在最后一节，不写成结论。

## 1. 唯一入口

| 项 | 值 |
|---|---|
| 唯一 active 看板 | `prototype/board/PROJECT-BASELINE.html`（155→157,112 B，生成物，禁止手改） |
| 生成 / 刷新 / 门禁 | `prototype/board/tools/generate_baseline.py` / `refresh_board.py` / `board_gate.py --check` |
| 旧板 | `docs/board/` 与 `docs/PROJECT_STATUS.html` 已 `git mv` 到 `docs/archive/board-20261208/`；`docs/board/README.md` 仅 redirect |
| 唯一数据源 | `docs/board-data/{surfaces,contract,governance,chain,pulse}.json`（733 数值叶 100% `_provenance`） |
| 字段映射 | `prototype/board/data/source-registry.json`（215 条，覆盖 sample 203 个标量叶 100%） |

门禁实测：`board_gate --check` **PASS=11 / WARN=0 / INFO=1 / FAIL=0**（INFO 是 check10 的发布状态位，已转 PASS 后为 INFO=0）；`validate_data --check` **733/733**；`refresh --check` exit 0；`generate --check` exit 0；`refresh_board --check` exit 0（refresh=0/generate=0/gate=0，HTML 字节一致）。

## 2. 唯一分数（一个总分，五个分项，全部有出处）

| 指标 | 值 | 出处 |
|---|---|---|
| **总分** | **NOT MEASURED** | 四因子未齐（像素未转正、资产/G4 未满）→ `profile.scores.total=null` |
| 面覆盖 | **20 / 63** | `surfaces.json.denominator`（23 page + 21 dialog + 16 sheet + 3 system） |
| 契约覆盖 | **14 / 63** | `contract.json.totals.surfaces`；G1=2 G2=2 G3=3 G4=0 G5=0 |
| 治理复合分 | **56.4** | `governance.composite.score`（0.25×四子项 = 66.3/67.1/61.9/30.25） |
| 全链路 | **43.7** | `chain.json.total.score`（7 段） |
| 加权/原型分 | **NOT MEASURED** | 结构 0.30 / 像素 0.30 / 覆盖 0.20 / 资产 0.20 未齐 |

完成度分子/分母：**面 20/63（31.7%）、契约 14/63（22.2%）、G4 状态格 19/450（4.2%）**；20 两面都在、41 无原型、2 废弃。

## 3. accepted 与交付状态

- **accepted = 0**（`contract.totals.accepted=0`，63 面 `accepted` 全 false）。页面显著显示 **Not Ready**，`shippable=false`，无独立 "Ready" 字样（gate check11 断言）。
- 三标志：`formal_release_ready=false`、`controlled_handoff_ready=false`、`installer_signed=true`（本地测试 keystore，非上架密钥）。
- **结论：本板 Not Ready，不可交付上线；这不是"看板做完了 = 产品做完了"。**

## 4. P0 / 阻塞（按真实口径，不美化）

- `profile.gate.p0_failed = 6`：口径是 **`governance.blockers` 条数**（治理阻塞项），不是 ui-1to1 的 P0 任务数。
- 真正的 P0 任务口径（`workflow/ui-1to1-closeout-tasks.json`）：**P0 共 17，done 3 / doing 6 / todo 8 → 未完成 14**。
- 因此 **"P0≤3" 这条验收标准本轮不成立**（无论按 6 条阻塞还是 14 个未完成 P0 都 >3）。这一条是产品侧现实，不是看板缺陷；看板按事实显示 Not Ready。

## 5. 测试（都是真跑，证据在 `EVIDENCE/2026-12-09/`）

| 项 | 结果 | 证据 |
|---|---|---|
| 12 条渲染（6 路由 × 1440×1000 / 390×844） | 全 PASS：console error 0、page error 0、裂图 0、横向溢出 0 | `shell/assertions.json` + `shell/*.png` |
| 移动端 390×844 | 无横向溢出（壳内 6 处 CSS 防溢出补丁，已登记 SHELL-DIFF） | 同上 |
| 壳结构等价 | 去掉 BOARD_DATA + 项目名归一化 + 空白归一化后，模板 vs 产出 **逐字符相等**（3 条 ALLOWED-DIFF 登记） | `prototype/board/SHELL-DIFF.md` |
| fresh clone | HEAD+工作树补丁还原后 `board_gate --check` **11/0/1/0 exit 0**，`generate --check` exit 0 | `fresh-clone-gate.txt` |
| 线上包 | `file_count=20`、zip 4,456,844 B；解包 = index.html + 18 PNG；用导出包渲染 18 图 0 裂 0 console | `publish/online-manifest.json`、`publish/online-bundle-render.json` |
| 独立只读审计 | 分母/分数/唯一入口/唯一 URL/Not Ready/壳 SHA 独立复算；4 个审计级问题已修复 | `audit/C-AUDIT-01.md` |
| 独立只读审计（发布后） | A–E 硬项全 PASS：三方 SHA 一致、导出包 19 文件/18 图逐张 sha 一致、渲染 0 裂 0 console、门禁全绿、事实无夸绿 | `audit/C-AUDIT-02.md` |
| CI（远端） | #40 `c6d9ddb` 4m15s、#41 `1cfea0e` 5m05s、#42 `e50ea7c` 5m00s、#43 `a6000e0` 4m04s —— 全 **success**；board 防漂移 step 在 CI 实跑 | `CI-RUN.md`、https://github.com/28Ln/AutoTask/actions/runs/48129107514 |

## 6. 线上 = 本地（唯一 URL）

| 项 | 值 |
|---|---|
| app_id / URL | `app_17kk1xmnbmb` / `https://tcnn6hxs2924.doubao.link/app/app_17kk1xmnbmb`（未新建第二个 app） |
| release | `7716991912502840322`，2026-12-09 01:51:57（UTC+8）finished |
| local sha256 | `43496E31188715A413503EABF2D7D25AA075C2503999CD3DEEA109A14E685A29` |
| online sha256（导出包内 index.html 实测） | `43496E31188715A413503EABF2D7D25AA075C2503999CD3DEEA109A14E685A29` |

发布过程留痕：首轮 release `7716989149773695942` 只打包 2 个文件（图片路径只在 JS 数据里，爬虫扫不到 → 线上必裂图），已修复为"生成器输出 18 条隐藏静态 `<img src>` 资产索引"，并给 `board_gate` check6 加"发布可打包性"断言（旧 HTML 实测 FAIL=18、新 HTML PASS=0）。缺陷 release 保留为历史，当前线上为修复后 release。

## 7. 下一关（按顺序）

1. 补 fixture 能力（原型任务数 fixture + App loading/denied 持久态）→ 解锁剩余 431 个 G4 状态格，G4 才可能从 4.2% 走向 ≥95%。
2. 统一 chrome/字体/fixture 后重跑像素校准，SSIM ≥0.97 才把 `thresholds.json` 从 `provisional_uncalibrated` 转正 → 原型分才可能测量。
3. logs/inbox 立 G1/G2 契约、templates 补 G4；`formal_release_ready` 还缺上架密钥、release notes、回滚路径、干净设备安装验证。

## 8. 未证据项（明确不当作结论）

- 4 个 measured 面（`sheet-pack-detail` / `sheet-task-more` / `sheet-delete-confirm` / `sheet-signal-test`）的截图是 2026-12-09 从原型源真实补拍并进包，但 **canonical `surfaces.json.screenshot` 字段仍为空**（属维护者权限，本轮不改）。
- 真机（RPT0220428003767）仍未接入，`real_e2e=0`；G4 只由 AVD 测过。
- 壳保留 QT 模板自带的 1 处远程字体样式表（非图片/非数据），离线回落系统字体；未测弱网/离线下的字体表现。
- 线上页面未用浏览器登录态访问（按发布规范不做链接自检）；"线上可渲染"的结论来自**导出包本地渲染**，不是线上 URL 实拍。
- `profile.gate.p0_failed` 的字段名与口径不符（实为 governance blockers 计数），本轮只在回执标注，未改 schema。
