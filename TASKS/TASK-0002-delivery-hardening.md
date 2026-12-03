# TASK-0002：M-V2.1 可审计交付硬化

- 状态：`in_progress`
- 基线：`main @ f09348e`（2026-12-03）
- 本轮：`main @ dcde891` 起做 P0-P3；代码/证据提交 `960eaea`、`427ac787`；P4 仍缺 run normal，不标 done。
- 关联：`EVIDENCE/2026-12-03/night-optimization/AUDIT.md`、`EVIDENCE/2026-12-03/night-optimization/RUN-PROMPT.md`

## 目标

在不改任务语义、`tasker-engine`、`.xtsk` schema、风控阈值的前提下，把“运行可追溯、证据可核验、配置可解释”做成可复现事实。完成后，一次运行在进程被杀/重启后仍能回答“哪个任务、哪次触发、哪一步失败、结果如何”，且任务图里任何 `done` 都自动对应可点开的入库证据。

## 验收

- [x] `python scripts/governance/check_core.py --json` 0 FAIL；新增 `python scripts/governance/check_evidence.py --json` 0 FAIL。
- [x] `workflow/*-tasks.json` 中 `done` 任务的 evidence 全部存在且 `git ls-files` 可见；无 `build/` 作为 done 证据；断裂项已补齐或任务已降级（UI done 7→3，G1 PASS→DOING）。
- [ ] 运行史持久化：`filesDir/runs/runs.jsonl` 可读；force-stop + 重启后文件仍在（已用 `run-as cat` 证明）；Logs/Run **页面** 复读未验，因测试 App 抢占前台。
- [x] 日志落盘：`filesDir/logs/autotask-YYYY-MM-DD.log` 存在、按天轮转、保留期由 `Preferences.logRetentionDays` 生效；日志与诊断包不含 token/apiKey 明文。
- [x] 诊断导出：`Tools` 页可导出 zip，含 meta、runs、logs、crashes、脱敏 settings；JVM+instrumented 测试覆盖条目与脱敏。
- [x] LLM apiKey 从普通 prefs 迁到 `EncryptedSharedPreferences`；旧明文被清除；保存/展示均为掩码。
- [ ] 设备证据：390×844 下 14 页 normal 截图入库；关键 fixture 态（empty/error/running/tasks48/tasks220/logs2000）至少 4 个，全部标 `SIMULATED`；1:1 分数不虚增。当前 13/14 normal，`run` 仍为 SIMULATED。
- [x] 测试：7 个 `Example*` 空模板已按 manifest 归档到 `docs/archive/2026-12-04/example-tests/`；新增 RunStore/LogSanitizer/Diagnostics 的 JVM 测试；唯一用例 129（≥122）。
- [x] 文档：`BLUEPRINT`/`INDEX` 目录目标补 `scripts/`、`TASKS/`、`EVIDENCE/`、`STATE.json`、`PROJECT.md`、`HANDOFF.md`、`STATUS.md`；`docs/audit/INDEX.md` 标当前/历史；`README` 已知限制更新。
- [x] 脚本：`scripts/README.md` 说明三处脚本职责；`scripts/governance/check_all.ps1` 可一键跑核心门禁。
- [ ] 收口：`STATE.json`、`STATUS.md`、`HANDOFF.md`、`workflow/metrics.json` 已更新；`metrics.head` 追平实际 HEAD 或明确记录差异；`progress --check`、`validate-dashboard`、`check_freshness` 全 PASS。
- [x] 报告：`EVIDENCE/2026-12-04/task-0002/REPORT.md` 五节齐全（做了什么/证明了什么/没做什么/下一步 3 件/复现命令）。

## 不做

- 不改 `.xtsk`/`.xtsks` schema、`tasker-engine` 语义、风控阈值、预置 BN 任务。
- 不翻 `ui_platform_v2` 默认值；不改 `PROJECT.md` 产品意图；不替用户做发布/签名决策。
- 不做全量 1:1 重构、全量文档合并、`tools/` 搬迁、474 个 unused resources 批量删除。
- 不删除文件；清理必须先写 manifest 再归档。
- 不伪造截图/评分/运行记录；fixture 必须标 SIMULATED；不接真实资金。
- 不重写架构；`PlatformSubpageActivity` 拆分另开任务。

## 证据

- 基线：`EVIDENCE/2026-12-04/task-0002/P0-baseline/`
- 证据门禁：`EVIDENCE/2026-12-04/task-0002/P1-evidence/`（`gate-before.json`、`gate-after.json`、G1 截图）
- 运行/日志：`EVIDENCE/2026-12-04/task-0002/P2-observability/`（run 样本、日志、force-stop 前后对比、单测 XML）
- 密钥：`EVIDENCE/2026-12-04/task-0002/P3-security/`（迁移测试、脱敏证据）
- 设备：`EVIDENCE/2026-12-04/task-0002/screens/390/`（14 页 normal + 元数据；fixture 标 `-sim-`）
- 清理与文档：`EVIDENCE/2026-12-04/task-0002/P5-cleanup/`
- 收口：`EVIDENCE/2026-12-04/task-0002/REPORT.md`

## 阶段清单

- [x] P0 基线冻结（30–45 min）
- [x] P1 证据门禁 + G1 证据补齐/降级（60–90 min）
- [x] P2 RunStore + LogFileSink + retention + crash + 诊断导出（3–4 h）
- [x] P3 LLM key 加密迁移 + 日志脱敏（60–75 min）
- [ ] P4 390×844 设备证据：13 normal + `run` SIMULATED + 4 fixture 已入库；`run` normal 未做。
- [x] P5 Example 归档 + 脚本地图 + 文档索引 + unused 清单：7 个模板归档、474 条清单、BLUEPRINT/INDEX 目录补齐。
- [x] P6 收口：STATE/STATUS/HANDOFF/metrics/REPORT（45 min）

优先级：P0、P2、P6 必做；P1、P3 应做；P4、P5 可做。时间不够按此顺序停，不压缩验收、不伪造证据。
