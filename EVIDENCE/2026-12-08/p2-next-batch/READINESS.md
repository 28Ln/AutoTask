# P2「下一批 5 面」前置盘点 READINESS

- 日期：2026-12-08 ｜ 范围：`docs/board/data/contract.json#next_batch[]` 5 条 = **tasks、home、templates、logs、inbox**（正好 5 条且均有 id，**未启用** surfaces.json 补位）。
- 唯一原型：`design/final/autotask-ui-final-v2.html`（203,720 B，2096 行）。产物：`design/final/contract/DRAFT-<route>.sections.json` ×5 + 本文件 + `SUMMARY.json`。
- 性质：**DRAFT_ONLY_NOT_A_CONTRACT**。未写任何正式 `<route>.contract.json`，未改 home/tasks 契约、bindings、thresholds、docs/board，未做 git 写操作。
- 口径：每面原型只有 1 个 `<section id>`；下表「锚点数」= 从该 section 抽出的区块/锚点（含 JS 运行时注入的 `.state-layer`/`.long-block`，已在 note 标注静态 0 命中与源码行）。

## 1. 总表

| 面 | 锚点数 | 声明状态(screenState) | 生产候选存在性 | 主要卡点类型 |
|---|---:|---:|---|---|
| home | 13 | 6（+2 夹具） | 部分 11/13=0.85（fragment_workbench.xml 全套 id） | ①已有契约关系/状态口径；②设备；③已完成 |
| tasks | 12 | 6（+2 夹具） | 部分 10/12=0.83（程序化 R.id + item_task_row/group_header） | ①双空态/批量条归属；②设备；③已完成 |
| templates | 12 | 6（+2 夹具） | 部分 8/12=0.67（TemplatesPage.kt 代码构建） | ①双空态/最近导入缺口；②设备；③已完成 |
| logs | 9 | 6（+2 夹具） | 部分 7/9=0.78（LogsPage.kt 代码构建） | ①跨页导航/骨架口径；②设备；③已完成 |
| inbox | 14 | 6（+2 夹具） | 部分 8/14=0.57（InboxPage.kt 代码构建） | ①生产缺口/TTL 语义；②设备；③已完成 |

> 候选覆盖率 = 该面 `android_candidate` 非 null 的锚点 / 总锚点；仅「类名或 layout id 存在性」标注，**不是 G3 绑定判定**，未编造任何 androidIds。

## 2. 三类卡点

### ① 需要人裁决（本轮未做，共 15 条 per-route 条目，去重为 4 个共性主题 + 各面专属）
1. **状态口径**：原型 6 态（normal/empty/loading/error/denied/long，DEV 面板 HTML:2045）vs home/tasks 正式契约 5 screenState×5 fixture；`long` 算 screenState 还是数据压力；templates/logs/inbox 原型无 0/1/12/48/220 五档 fixture 切换器，dataFixture 枚举需人定。
2. **锚点归属（G3 六分类未定，contract.json G3-TAXONOMY-MISSING）**：跨页共享件 `#sheet`（HTML:1276）、`PlatformFilterRow`、`PlatformPageKit` empty/error、`.subhead` 宿主壳、跨页复用 class `.logrow`、`#batchBar`（HTML:1274，在 section 外）在 direct/component/layout/series/dynamic/exempt 中的归属。
3. **双/三空态边界**：templates `#packEmpty`、logs `#logEmpty`（筛选空）vs 通用 `.state-layer` empty（整页空）；tasks `#taskList` 内筛选空（:1534）vs `renderTasksEmpty` 全空（:1962）vs 通用层。
4. **各面专属缺口**：home/tasks 已有 G2 契约，DRAFT 与既有 order 的关系（复抽核对/不重立）；templates「最近导入」区生产未见、loading 无占位；logs 行点击 openRun 跨面跳 run、无骨架/步骤展开；inbox 的 intro/danger banner/最近 CLOSED 列表生产候选为 null、TTL/5s 撤销/逐条确认语义与 service-flow 归属。

### ② 需要设备（本轮未做，5 条 per-route 同源：DEVICE-BLOCKED）
- 5 面均**无运行时 Android IR**：templates/logs/inbox 仅有 2026-12-03 PNG 截图（非可复现 IR），home/tasks 仅少量 390 dark IR。需真机/干净 AVD 跑 IR 提取与 `bind_anchors.py`；360/420/light/fontScale/RTL/横屏/TalkBack 缺证据（真机 RPT0220428003767 offline、emulator 间歇被抢，见 contract.json blockers）。

### ③ 现在就能做（本轮已完成，5 条）
- selector 抽取 + bs4 唯一性核对（series/运行时节点已在 note 标注命中数与源码行）；screenState/dataFixture 清单（照 UI_STATE_MATRIX 与原型实际，未照抄 home/tasks 5×5）；生产类/布局**存在性**标注（5 个页面 Kotlin 类均存在，布局 id 已核实）。

## 3. G1 状态声明（强制）

**本轮只完成 ③，①②未做，因此这 5 面仍是 G1 未测，不得写成已测。** 本批产物是 G2 起草前置草案（DRAFT_ONLY），不含运行时 IR、不含 G3 合法归属、不含几何/像素证据；home/tasks 虽已有 G2 契约，其 G1 仍以既有 IR 证据为准，本草案不新增测量。

## 4. 下一个 G2 起草对象推荐

**首选 templates**：① 原型结构最规整（pagehead/banner/filters/grid 3 包/筛选空/导入/最近导入），selector 全部静态可命中；② 生产 `TemplatesPage.kt` 已实现 filterRow/packCard/empty/error/import/PlatformSheet，候选覆盖 8/12 且共享件已接；③ 2026-12-03 已有 390 dark 设备截图（templates-filter-daily）；④ `next_batch` why 明确其为「12 个无契约面中成本最低之一」。**logs 次之**（结构清晰、生产 LogsPage 候选 7/9，但跨 run 导航与骨架口径需先裁）。**inbox 暂不推荐**：候选覆盖最低 8/14，且 intro/banner/最近 CLOSED 生产缺口与 TTL/撤销语义裁决点最多。
