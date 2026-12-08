# docs/board 已归档（redirect）

> 本目录**不再有 active 看板**。旧看板（`AUTOTASK-BASELINE.html`、`generate_baseline.py`、`SOURCE-OF-TRUTH.md`、`REFRESH.md`、`PUBLISH.md`、`assets/`、`verify/`）与 `docs/PROJECT_STATUS.html` 已整体归档到：
>
> **`docs/archive/board-20261208/`**（只读历史，2026-12-08 封存，不再更新）

## 当前唯一 active 入口

| 项 | 位置 |
|---|---|
| 看板（唯一入口，生成物） | `prototype/board/PROJECT-BASELINE.html` |
| 生成器 | `prototype/board/tools/generate_baseline.py` |
| 刷新（采集→重建→门禁） | `prototype/board/tools/refresh_board.py` |
| 门禁 | `prototype/board/tools/board_gate.py --check` |
| 字段来源注册表 | `prototype/board/data/source-registry.json` |
| 发布登记（唯一 app_id） | `prototype/board/PUBLISH.md` |

## 当前唯一数据源（canonical）

`docs/board-data/*.json`（surfaces / contract / governance / chain / pulse）：

- 每个数值叶带 `_provenance`（source / as_of / status），`_inputs` 记录输入文件 sha256，`_refresh` 记录采集时间。
- 校验：`python tools/board/validate_data.py --check`
- 防漂移：`python tools/board/refresh.py --check`

看板生成器只在内存里把这些 JSON 适配成模板壳需要的六键结构（`profile / surfaces / alignment / governance / chain / pulse`），**不复制数字、不落第二套数值文件**。

## 归档说明

- 归档时点：2026-12-09；归档前最后一次门禁：`generate_baseline.py --check` 42 PASS / 0 FAIL，`validate_data.py --check` 648/648 PASS。
- 归档文件内的相对路径已改为指向 `docs/board-data/`，脚本仍可只读运行（`python docs/archive/board-20261208/generate_baseline.py --check`）。
- 若要再开一个"看板"产物，只允许扩展 `prototype/board/`，不得在 `docs/` 下新建第二份 HTML 看板。
