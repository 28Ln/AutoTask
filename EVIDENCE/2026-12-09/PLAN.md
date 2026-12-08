# PLAN — QT 模板壳封板（2026-12-09）

1. **壳差异**：交接模板（54,967 B / SHA `C6024AA6…2316`）在仓库内落地为 `prototype/board/PROJECT-BASELINE.qt-original.html`（逐字节同交接包）；`PROJECT-BASELINE.template.html` 是工作壳（保留同结构、把项目名换成占位、叙事改成数据钩子的副本）。模板结构 = "BOARD_DATA 六键 + 一段 IIFE 渲染"单页壳；QT 专属文本 14 处（title / 侧栏名 / VIEW_META×6 / aging-simulator 叙事×3）替换为数据驱动，其余布局、CSS 变量、inspector、过滤器、hash 路由全部保留。
2. **壳校验**：结构 SHA = 去掉 `window.BOARD_DATA=…` 段 → 项目名归一化 → 空白归一化 → SHA256；模板与产出必须相等，差异只允许 `SHELL-DIFF.md` 登记的那几条（项目名占位、叙事数据化、占位符保留）。
3. **唯一入口**：新建 `prototype/board/PROJECT-BASELINE.html`（生成物）为唯一 active；旧 `docs/board/` 归档到 `docs/archive/board-20261208/`，`docs/PROJECT_STATUS.html` 一并归档，`docs/board/README.md` 只留 redirect。
4. **唯一数据源**：`docs/board-data/*.json` 为 canonical（674 数值叶带 `_provenance`，已从 `docs/board/data` 迁出）；`prototype/board/data/source-registry.json` 逐字段映射到 canonical 路径；生成器在内存里拼 BOARD_DATA，**不复制数字、不落第二套数值 JSON**。
5. **唯一 URL**：复用 `app_17kk1xmnbmb`（`https://tcnn6hxs2924.doubao.link/app/app_17kk1xmnbmb`），不新建应用；`PUBLISH.md` 记 local SHA / online SHA / release id，发布后必须 online SHA = local SHA。
6. **分母与分数**：63 面 = 23 page + 21 dialog + 16 sheet + 3 system；20 两面都在 / 41 无原型 / 2 废弃；5 KPI = 面 20/63、契约 14/63、治理 56.4、全链路 43.7、加权/原型分 NOT MEASURED；总分 NOT MEASURED、shippable=false、accepted 0 → 页面显著 `Not Ready`。
7. **缩略图**：只用 AutoTask 本地资产——源在归档目录 `docs/archive/board-20261208/assets/prototypes/`（14 张），active 副本在 `prototype/board/assets/prototypes/`（18 张 = 14 张原图 + 4 张 2026-12-09 从唯一原型源 `design/final/autotask-ui-final-v2.html` 真实补拍的 sheet）；41 面无原型显式 `NO PROTOTYPE`；PNG 不是原型源。
8. **门禁**：`prototype/board/tools/board_gate.py` 12 项（结构 SHA / manifest=磁盘 / alignment=契约 / page=data / 每面 source+screenshot / 缩略图本地且不超限 / 无死链 / 唯一 active 入口 / 唯一 URL / online=local SHA / 0 accepted→Not Ready / 总分 NOT MEASURED），`--check` 全绿才放行。
9. **测试**：fresh clone 临时目录跑 gate+generate；6 条 hash 路由 × 桌面 1440×1000 + 移动 390×844；断言 0 console error、0 裂图、无横向溢出；12 张截图入 `EVIDENCE/2026-12-09/shell/`。
10. **节奏**：00:30 起每小时交叉审计（写 `EVIDENCE/2026-12-09/hourly/HHMM.md`，只报 gate/红项/已修/下一小时）；8:30 封板、8:45 发布+回执、9:00 最终结果；任一项做不到就写 BLOCKED/NOT_MEASURED，不把红写成绿。
