# 看板发布（prototype/board 唯一 active 入口）

> 本文件是 `prototype/board/PROJECT-BASELINE.html` 的唯一发布登记。
> **复用旧应用 `app_17kk1xmnbmb`，禁止新建第二个 app**（apps 无删除接口，新建即孤儿页）。
> 发布动作由 Organizer 收口执行；本任务（壳 + 生成器 + 门禁 + 刷新器 + 截图）**不发布、不 commit/push**。

| 项 | 值 |
|---|---|
| app_id | `app_17kk1xmnbmb` |
| online_url | https://tcnn6hxs2924.doubao.link/app/app_17kk1xmnbmb |
| 入口文件 | `prototype/board/PROJECT-BASELINE.html`（由 `prototype/board/tools/generate_baseline.py` 生成，禁止手改） |
| 随包资源 | `prototype/board/assets/prototypes/`（18 张本地 PNG：14 张原始原型 + 4 张 2026-12-09 补拍 sheet；禁止远程图床） |
| local sha256 | `B874A6205A85877F394B8738ADF0CF83F5D7F0BB781881CB0584296F1E9E5A32` |
| online sha256 | PENDING（Organizer 发布并 `+release-get` 到 finished 后回填；未回填前 gate check10 标 NOT_PUBLISHED，不判红） |
| release_id | `7716842910589603002` —— **旧板 release（历史）**：2026-12-08 finished，对应已归档的 `docs/archive/board-20261208/`；新板发布后由 Organizer 回填新 release_id |
| 可见范围 | 默认仅创建者可见；发飞书群/单聊时自动授予查看权限 |

> **local sha 同步说明**：上表 local sha256 必须等于磁盘 `prototype/board/PROJECT-BASELINE.html` 的实际 SHA256。
> HTML 每次由生成器重建后必须同步此值（`Get-FileHash` 取新值回填本表）；**gate check10 目前只校 online 与 local，不校本文件登记的 local sha 与磁盘是否一致**，因此回填责任在发布前人工/Organizer，过期 sha 不会被门禁判红，但会误导发布核对。

## 发布命令（Organizer 收口时在 prototype/board 目录执行）

```powershell
Set-Location -LiteralPath "<repo>\prototype\board"
# 1) 先确保本地构建与门禁全绿（4 张补拍 sheet 已截到；canonical surfaces.json 未回填属已知缺口，见 README）
python tools/generate_baseline.py
python tools/board_gate.py --check
# 2) 复用同一 app_id 发布（不要新建）
lark-cli apps +deploy --file-path ./PROJECT-BASELINE.html --app-id app_17kk1xmnbmb
# 3) 异步轮询到 finished，取 online sha256 与新 release_id 回填本文件
lark-cli apps +release-get --app-id app_17kk1xmnbmb --release-id <new_release_id>
```

判定：看返回 JSON 的 `ok`，不看 exit code。同一路径复发落回同一应用，但显式带 `--app-id` 更稳。

## 发布前刷新顺序（真实链路，仓库根执行）

统一入口：

```powershell
python prototype/board/tools/refresh_board.py          # 真写：刷 canonical → 重建 HTML → 门禁
python prototype/board/tools/refresh_board.py --check  # 只算不写：refresh/generate 均 --check，门禁只读
```

`refresh_board.py` 内部按固定顺序执行（**不反向调用归档旧板** `docs/archive/board-20261208/generate_baseline.py`）：

1. **采集/刷新 canonical**：调 `tools/board/refresh.py`（内部复用 `tools/board/collect_git_pulse.py`），只刷 `docs/board-data/*.json`；2026-12-09 起该脚本**不再生成 HTML**。
2. **重建 HTML**：调 `prototype/board/tools/generate_baseline.py`，内存组装 profile/manifest/alignment/governance/chain/pulse 六键 → 写 `data/board-data.sample.json` → 二进制唯一替换 `__BOARD_DATA__` 注入壳，写出 `prototype/board/PROJECT-BASELINE.html`。
3. **门禁**：调 `prototype/board/tools/board_gate.py --check`（12 项，exit 0/1）。
4. **diff 摘要**：打印刷新前后 HTML sha256、是否变化，以及 `refresh=/generate=/gate=` 三个退出码；任一步失败容错继续，最后按 gate/generate/refresh 退出码汇总 exit 1。

也可分步手动（仓库根）：

```powershell
python tools/board/refresh.py                            # 只刷 canonical（不生成 HTML）
python prototype/board/tools/generate_baseline.py        # 重建 HTML
python prototype/board/tools/board_gate.py --check       # 12 项门禁
```

不要先发布再刷新，否则线上会是旧快照。

## 与旧板关系（归档已完成）

- 旧板已 `git mv` 到 `docs/archive/board-20261208/`（含 `AUTOTASK-BASELINE.html`、`PROJECT_STATUS.html`、`PUBLISH.md`、`generate_baseline.py`、`README.md`、`assets/`、`verify/` 等），**只读归档、不再维护、不得删除或改动**。
- `docs/board/README.md` 现在只是一个 redirect，指向 `prototype/board/PROJECT-BASELINE.html`。
- gate check8 为三态判定：`prototype/board/PROJECT-BASELINE.html` 为唯一 active；`docs/archive/board-20261208/*.html` 属于归档（不计 active，但必须存在且可追溯）；除这两处外不得有第三份看板 HTML；并校验 `docs/board/README.md` 存在且包含 `prototype/board/PROJECT-BASELINE.html`。
- gate check9 校验本文件 app_id 与归档 `docs/archive/board-20261208/PUBLISH.md` 一致（`app_17kk1xmnbmb`）。
