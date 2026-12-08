# AutoTask 项目控制室 · 基线快照（docs/board）

单文件、六视图、可点开证据的静态控制室。**唯一入口 `AUTOTASK-BASELINE.html`**（CSS/JS 内联，无外部图表库/外链字体/http 资源；图片走本地相对路径）。数字全部由 `generate_baseline.py` 从 `data/*.json` 生成，**不手改 HTML 数字**。

## 目录

| 路径 | 说明 |
|---|---|
| `AUTOTASK-BASELINE.html` | 唯一入口，hash 路由六视图，右侧 inspector 看证据 |
| `generate_baseline.py` | 纯 stdlib 生成器；`--check` 跑自检，失败退出码 1 |
| `data/surfaces.json` | 63 面账本（20 measured / 41 no_prototype / 2 deprecated） |
| `data/contract.json` | 14 面契约矩阵、G1–G5、G3 绑定/G4 状态格、RULER 规则、next_batch、blockers |
| `data/governance.json` | 治理四子项、复合 56.4、三新标志位+flag_missing、外部证据、漂移、冷启动 |
| `data/chain.json` | 7 段价值流、总分 43.7、“不等于可交付”判词 |
| `data/pulse.json` | 近 7 天 77 提交、方向/模块/日提交、分支、52 未提交 |
| `assets/prototypes/*.png` | 14 张暗色页面预览，生成器从 `../../design/final/previews` 复制 |
| `collect_git_pulse.py` | 上游脉搏采集脚本，**仅留档**；生成器不调用（pulse.json 为冻结副本） |
| `verify/*.png` | 移动端无头截图：`board-390x844.png`、`board-360x800.png`、`contract-390x844.png`、`pulse-390x844.png`；P0 复跑另存 `p0-*.png`（board/contract/governance 390 与 1440、G3 面板、G 阶段带） |

## 六视图 ↔ 六个问题

1. `#board` 进度看板：20/63 面覆盖、14/63 契约账面、**状态格覆盖 16/450（3.6%，账本分母＝锚点×声明状态）**（锚点并集 61.1% 降为同卡诊断小字，不替代账本）、治理 56.4、链路 43.7；**RULER 四因子卡**（structure 100 仅 2/63 面有账 / pixel NOT MEASURED provisional SSIM 0.97 未校准 / coverage 3.6% / assets PARTIAL 2/4，总分 NOT MEASURED，来源 RULER.md）；G1–G5 带 G1 2/G2 2/G3 2/G4 0/G5 0（63 面总账 vs 14 面契约账）、下一批 5 面、三类卡点、最近 8 提交、63 面可过滤账本。
2. `#prototypes` 原型全量：63 面墙 = 14 真图 + 6 个 DESIGN-ONLY（有原型面无独立截图）+ 41 缺原型幽灵卡（生产有入口、原型不存在）+ 2 废弃（划掉、不参与分母、仅存 git 历史）。
3. `#contract` 契约矩阵：14 面 × G1–G5 点阵 + anchors/bound（home 10/10、tasks 8/8）/G3 分类（合计 layout 8/dynamic 6/series 2/direct 1/component 1）/coverage/G4 状态格（home 1/25 态·4/250 格、tasks 2/25 态·12/200 格）/geometry/pixel（仅 PROVISIONAL，不写分数）；G1–G5 过滤；「到 G3、G4 未过」两块含 G4 fail_reasons 与 tasks 裁定原文（normal row y=-4dp 判滚动轴 CLIPPED，只排除 y/h 轴、节点仍计入覆盖，不放宽到 4dp）。**结构 PASS ≠ 几何 PASS ≠ 到 G4 ≠ accepted**。
4. `#governance` 治理账面：四子项各 0.25 权重的分/公式/来源/as_of/tier/历史标记；复合 56.4；三标志新键 `formal_release_ready`/`controlled_handoff_ready`/`installer_signed` **全部 false**（定义 + flag_missing 缺什么清单，规则来源 MEASUREMENT-RULES.md §6）；旧 `flag_prev_notes` 仅在折叠区标“旧口径已废弃”（controlled_handoff 旧 true 已改 false）；外部证据 5 项 have=false 红标；冷启动 R1–R4=4/4、第一个外部 BLOCKED=I1；漂移表含 CI 反向漂移 #35 failed；标准 29/22/2/1 标注 2026-12-03 历史。
5. `#chain` 全链路：7 段输入→输出、权重、分数、verdict、真实证据；底部固定判词“链路 43.7 不等于可交付”。
6. `#pulse` 变更脉搏：77 提交（页面列最新 24，全量在 data/pulse.json）、方向分布、模块 Top、日提交（12-01:28/02:22/03:20/04:07；12-05~07 为 0 因未提交）、分支 main ahead/behind 0/0 upstream origin/main、52 未提交（31 M + 21 ??）按模块归类与入库/丢弃/归档建议。

## 口径（状态语言，不写散文）

- KPI 各带分母；RULER 四因子未齐/未校准 → 总分 NOT MEASURED，**不与治理/链路加权合成一个总分**；锚点并集 61.1% 仅诊断列，账本分母是 16/450 状态格。
- `accepted` 全 false（`contract.totals.accepted=0`）；G1–G5 是契约矩阵门，与任务图 G0–G5 同名不同义。
- `bound/coverage/pixel` 为 null 一律显示 NOT MEASURED 并给原因，**null 不是 0**；pixel 校准前只显示 PROVISIONAL/NOT MEASURED，不写数值分数；GAP 29/22/2/1 是 2026-12-03 历史判断，不写成当前分。
- 63 面分母含 2 个 deprecated 行（不进覆盖分子）；20 measured 是“两面都存在且经审计”的状态计数，不是完成度分数。
- 卡点 = `contract.blockers`(6) + `governance.blockers`(6) + `STATE.json` blockers（生成时**只读** `../../STATE.json`；交付时实际 4 条，任务书“三条”为上游旧口径，如实全量渲染，不删改）。

## 重建方法

```powershell
cd docs\board                       # 仓库根目录下
python generate_baseline.py          # 读 data/*.json + 只读 STATE.json，复制 14 图，重写 HTML
python generate_baseline.py --check  # 生成并自检；失败退出码非 0
```

`--check` 覆盖：6 个 section id、6 个 hash 路由、63 个 tile、无 http(s) 外部资源加载、assets 图片路径全部存在、6 个 KPI 与 data 数字一致、accepted=true 数量与 contract.json 一致（另加 63 个 inspector 入口）；移动端 860px 断点防回归 9 项（`.rightcol{margin-left:0}`、`.topbar`/`.tb-meta`/`.fontswitch` 可换行且 `min-width:0`、`.sidenav` 内部横滚、网格 `minmax(0,1fr)`、`overflow-x:clip` 兜底、blocker 网格单列）；P0 尺子断言 7 项（页面无旧废弃百分比字面量〔拼接 needle 检测，含内嵌 JSON 岛〕、accepted=0、G3=2、16/450、三新 flag 全 false、pixel 列无数值、RULER 总分 NOT MEASURED）。

## 数据源与边界

- `data/*.json` 由上游盘点 staging 直接复制，**不重新计算、不改数字**；如需重采脉搏，手动 `python collect_git_pulse.py`（会重写 pulse.json，须重新核对并复制回 data/）。
- 静态快照非实时；顶部状态条时间取运行时刻，基线提交取 `surfaces.head=8c11463`。
- 只在 `docs/board/` 内新增文件；不改 STATE.json/STATUS.md/docs/00-canon/*、不动 app/ 与 tasker-engine/；不 git add/commit/push；不新建第二份 STATE/STATUS；报表不放仓库根目录。
- 漂移表中的 GitHub URL 作为**证据文本**原样保留（不做可点击外链、不加载外部资源）。

## 验证（2026-12-08 P0 定尺复跑；含 2026-12-07 移动端修复）

- `python generate_baseline.py --check`：**41 PASS / 0 FAIL**（9 条移动端断点 + 7 条 P0 尺子断言）。
- `python scripts/governance/check_core.py --json`：`ok=true`，**20 PASS / 0 WARN / 0 FAIL**。
- 旧废弃百分比字面量：`--check` 用拼接 needle 扫描整份 HTML（含内嵌 inspector JSON 岛）=0 命中；磁盘 `data/contract.json` 仍保留 16 处原文（生成器只在内存副本脱敏，不回写 data）。
- 移动端 390×844 / 360×800：Playwright 实测六视图 `documentElement.scrollWidth == clientWidth`（导航/宽表内部横滚容器除外）；截图见 `verify/`（含 `p0-*.png`）。
- 桌面 1440 截图：KPI 六卡（含 RULER 四因子）、G1–G5 带 G3=2、契约 11 列与「到 G3、G4 未过」、治理三新标志 + 折叠旧口径。
