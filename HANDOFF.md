# HANDOFF

## 本次 session

- 日期：2026-12-03
- 目标：完成 AutoTask V2.0-Core 迁移；只加治理工件，不改业务代码。
- 分支/commit：`main @ bf4d0c3a76da82ac548677a1f57f010f2d35f5d1`

## 已完成 + 证据

- 新增 `PROJECT.md`、`STATE.json`、`TASKS/`、`EVIDENCE/`、`HANDOFF.md`、`STATUS.md` → `EVIDENCE/2026-12-03/v2-core/`
- `AGENTS.md` 压到 120 行以内；旧细节归档到 `docs/governance/AGENTS-DETAILS.md` → `EVIDENCE/2026-12-03/v2-core/before-after.txt`
- 复制 `check_core.py`、`render_status.py` 到 `scripts/governance/`；`android.yml` 增加 V2.0 Core 门禁 → `EVIDENCE/2026-12-03/v2-core/check_core.json`

## 未完成 / 阻塞

- 未提交、未推送：按任务要求，等人工确认后再提交。
- V2.0-Core 之外的 Full 阶段未做：文档合并、脚本分组、临时文件清理。
- G2 设备证据仍缺 arm64 真机（D01/D02/D03）；不阻塞 V2.0-Core。

## 下一步 3 件

1. 人工确认 `PROJECT.md` 的意图、用户、不做什么和验收原则。
2. 在干净副本复跑 `python scripts/governance/check_core.py --json`，并跑现有数据链门禁。
3. 恢复 `AT-1TO1-011`（G2 详情页 1:1）；再按依赖做 012。

## 下一个 AI 必须先跑

```bash
python scripts/governance/check_core.py --json
```

如果 FAIL，先修门禁，再改业务。
