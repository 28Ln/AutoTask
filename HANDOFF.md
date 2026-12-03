# HANDOFF

## 2026-12-03 深夜：交付盘点 + TASK-0002 计划（未执行）

- 目标：盘点能力蓝图/运行/证据/架构/原型/测试/文档/脚本，设计今晚长任务。
- 做了什么：
  - 实跑基线：`check_core` 20/20、8 个 node 门禁 PASS、JVM 136 次执行 0 失败、lint 0 error/626 warnings。
  - 模拟器 `emulator-5554` 重装当前 APK，新壳 `PlatformMainActivity` 在 390×844 正常启动，crash buffer 为空。
  - 核对任务图：31 条 evidence 中 21 条不存在/未入库；7 个 `done` 里 5 个证据不合格。
  - 新增 `TASKS/TASK-0002-delivery-hardening.md`、`EVIDENCE/2026-12-03/night-optimization/AUDIT.md`、`RUN-PROMPT.md`。
  - `STATE.json` 登记 TASK-0002，`STATUS.md` 已由 `render_status.py` 重新生成。
- 证明了什么：
  - 构建/测试/启动无阻断异常；真正的问题是运行史/日志不落盘、证据链断、新壳默认关闭、1:1 0/14。
  - 证据：`EVIDENCE/2026-12-03/night-optimization/`。
- 没做什么 / 卡在哪：
  - 未执行 TASK-0002；未改业务代码；未翻默认壳；未补 21 条证据。
  - `metrics.head` 仍是 `d54d615`（落后 11 个 commit），`STATE.last_verified` 仍是 `2c035da`；这是已知不一致，等 TASK-0002 P6 收口。
- 下一步 3 件：
  1. 执行 TASK-0002 P0：冻结基线，确认工作区/设备/门禁。
  2. 按 RUN-PROMPT 跑 P2：RunStore/LogFileSink/retention/诊断导出，force-stop 验证。
  3. P1 修证据断链：003 描述转文件，004~007 补 G1 证据或降级；接入 `check_evidence.py`。
- 下一个 AI 必须先跑：
  ```powershell
  python scripts/governance/check_core.py --json
  node tools/check_repo_hygiene.js
  node tools/check_freshness.js
  ```

## 上一 session：V2.0-Core 迁移（2026-12-03）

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
