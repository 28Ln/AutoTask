# docs/board-data — AutoTask 看板唯一 canonical 显示数据

> 本目录是 AutoTask 看板（旧板 `docs/board/AUTOTASK-BASELINE.html` 与新板 `prototype/board/`）**唯一的 canonical 显示数据目录**。
> 五个 JSON（`surfaces.json` / `contract.json` / `governance.json` / `chain.json` / `pulse.json`）是看板上所有数字的唯一来源；
> 生成器只允许**只读**这些文件并在内存里组装 `BOARD_DATA`，**不得复制数字、不得落第二套数值 JSON、不得手改 HTML**。
> 2026-12-09 由旧目录 `docs/board/data/` 整体 `git mv` 迁到此处；旧路径已不存在，**任何新代码 / 新文档必须指向 `docs/board-data/`，不得再写 `docs/board/data`**。

## 1. 五个数据文件

| 文件 | 内容 | 人工审计分 |
|---|---|---|
| `surfaces.json` | 63 面账本（类型 / 状态分母、逐面原型与生产入口、证据） | 20/63 measured 等盘点值 |
| `contract.json` | 14 面契约矩阵、G1–G5、G3 绑定、G4 状态格、任务图 / TASK 卡计数 | 契约门与几何裁决 |
| `governance.json` | 治理四子项、复合分、三交付标志、外部证据、漂移、CI、标准历史 | 复合 56.4 与四子项 |
| `chain.json` | 7 段价值流、全链路加权分、每段输入 / 输出 / 证据 / 边界 | 全链路 43.7 |
| `pulse.json` | git 脉搏冻结快照（分支 / 近 7 天提交 / 未提交 / 远端） | 离线重采，整体 HISTORICAL |

## 2. 三个顶层元数据键（不是显示数值）

每个 JSON 顶层都带以下三个下划线键，校验器与刷新器会跳过它们、不计入数值叶子覆盖率：

- **`_provenance`**：数值叶子 → 来源登记。每个数值叶子（int/float/bool）都必须有一条 `{source, as_of, status}`：
  - `source`：真实文件 + JSON Pointer，或可复现命令（如 `python tools/ui-ir/bind_anchors.py --check`）；
  - `as_of`：`YYYY-MM-DD` 测量 / 采集日期；
  - `status`：`CURRENT`（当前显示值）/ `HISTORICAL`（历史快照，不得当当前值）/ `DIAGNOSTIC`（诊断列，不替代账本分母）/ `NOT_MEASURED`（未测量，null/未测不是 0）。
- **`_inputs`**：该文件显示数字真正派生自的底层事实文件清单，元素为 `{path, sha256}`（相对仓库根）。`refresh.py --check` 逐个重算 sha256，不一致即 STALE，提示跑真写刷新。
- **`_refresh`**：最近一次 `tools/board/refresh.py` 真写的运行痕迹（`generated_at` / `source_head` / `head` / `branch` / `dirty` / `dirty_count` / `tool` / `note`）。`source_head` 是刷新动作发生时的 HEAD，**不代表业务数据重新测量**；业务数据的测量 commit 看文件顶层 `head`（允许落后于当前 HEAD）。

> 说明：`_provenance.source` 是逐叶子的**审计来源文本**，迁移前写入的旧路径字样（如 `docs/board/data/pulse.json（…冻结副本…）`）属于历史出处记录，保留不改；文件的**当前物理位置**以本 README 与 `docs/board-data/` 为准。

## 3. 校验与刷新命令（仓库根目录，PowerShell 7）

```powershell
# 1) provenance 覆盖率：5 个 JSON 的全部数值叶子 100% 登记，exit 0
python tools/board/validate_data.py --check

# 2) 一键刷新（dry-run / CI）：只算不写；无业务漂移、_inputs 一致且门禁全绿才 exit 0
python tools/board/refresh.py --check

# 3) 真写刷新：重采脉搏 → 合并机械派生字段 → 校验（**不生成 HTML**）→ 跑全部门禁
python tools/board/refresh.py

# 4) 重建唯一 active 看板并跑壳门禁（HTML 只能由生成器写）
python prototype/board/tools/refresh_board.py
```

`tools/board/refresh.py` 只导数据（5 个 JSON），**不写 HTML**；`prototype/board/tools/refresh_board.py` 才是"采集→刷数据→重建 `prototype/board/PROJECT-BASELINE.html`→`board_gate.py --check`"的完整链路。旧板生成器已随 `docs/board/` 归档到 `docs/archive/board-20261208/generate_baseline.py`，只供追溯。

`refresh.py` 只机械派生可复现字段（pulse 重采、contract 的 G3/G4/任务图/TASK 卡、governance.drift_auto、五个文件的 `_inputs`/`_refresh`），**绝不重算人工审计分**（surfaces 20/63、governance 56.4、chain 43.7、三标志、accepted、G1/G2/G4/G5 裁决等）。

## 4. 迁移与新代码规则

1. 新代码读取 canonical 一律用 `docs/board-data/<file>.json`；禁止再出现字面量 `docs/board/data`（EVIDENCE/ 历史证据与 `docs/archive/` 归档除外，它们是只读历史）。
2. 新板 `prototype/board/` 的逐字段映射表是 `prototype/board/data/source-registry.json`（`autotask.source-registry/v1`）：每个 `BOARD_DATA` 显示字段都必须能指到本目录某文件的 JSON Pointer，或显式标 `派生：…` / `STATIC`(shell) / `NOT_MEASURED`。
3. 改本目录 JSON 的数值，必须同步改对应 `_provenance`，并先过 `validate_data.py --check`；`_inputs` 因底层输入变化而漂移时，跑一次 `python tools/board/refresh.py` 真写让 digest 自洽。
4. 不删文件、不 `git add/commit/push`（提交由负责人统一做）；EVIDENCE/ 历史正文只增不改。
