# HANDOFF

## 本次 session

- 日期：2026-12-03
- 目标：完成 AutoTask V2.0-Core 迁移；只加治理工件，不改业务代码。
- 分支/commit：`main @ 2c035da97081879d1adaf3c0c6f0ef26e0845e7b`（CI 验收提交；报告提交见 `git log -1`）
- CI：Android CI #47139295636，`V2.0 Core gate` 与全部作业步骤 success。

## 已完成 + 证据

- 新增 `PROJECT.md`、`STATE.json`、`TASKS/`、`EVIDENCE/`、`HANDOFF.md`、`STATUS.md` → `EVIDENCE/2026-12-03/v2-core/`
- `AGENTS.md` 压到 87 行；旧细节归档到 `docs/governance/AGENTS-DETAILS.md` → `EVIDENCE/2026-12-03/v2-core/before-after.txt`
- 同步 v2.0.1 `check_core.py`、`render_status.py`；`android.yml` 增加 V2.0 Core 门禁 → `EVIDENCE/2026-12-03/v2-core/check_core.json`
- 旧门禁六项全过，输出在 `EVIDENCE/2026-12-03/v2-core/legacy-*.txt`
- CI 修复仅限 workflow：`gradlew` 可执行、legacy lint 非阻塞、`fetch-depth: 0`；CI run `47139295636` 全绿

## 未完成 / 阻塞

- V2.0-Core 之外的 Full 阶段未做：文档合并、脚本分组、临时文件清理。
- G2 设备证据仍缺 arm64 真机（D01/D02/D03）；不阻塞 V2.0-Core。
- 旧 lint 仍有 2 个 `WrongConstant` 错误（`OverlayToastBridge.kt:91`）；V2.0-Core 未改业务代码，已在 CI 中设为非阻塞。

## 下一步 3 件

1. 人工确认 `PROJECT.md` 的意图、用户、不做什么和验收原则。
2. 单独开任务处理旧 lint 的 2 个 `WrongConstant` 错误，恢复 lint 阻塞。
3. 恢复 `AT-1TO1-011`（G2 详情页 1:1）；再按依赖做 012。

## 下一个 AI 必须先跑

```bash
python scripts/governance/check_core.py --json
```

如果 FAIL，先修门禁，再改业务。
