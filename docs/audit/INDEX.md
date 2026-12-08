# Audit 索引（当前 / 历史）

审计文档只增不改。当前结论以 `docs/00-canon/TRUTH.md`、`STATE.json` 和 `workflow/metrics.json` 为准；本目录只回答“当时查了什么、证据在哪”。

## 当前（2026-12-03 至 2026-12-06）

| 文档 | 用途 | 状态 |
|---|---|---|
| `2026-12-03-g2-device-verification.md` | G2 14 页设备/路由/1:1 基线 | 当前基线 |
| `2026-12-04-security-decisions.md` | cleartext / backup / 签名三项决策风险 | 当前，未改行为 |
| `2026-12-04-unused-resources.md` | lint `UnusedResources` 474 条清单（只列不删） | 当前，待分批处置 |
| `2026-12-04-home-alignment-audit.md` | home 原型 × Android 对齐审计；契约、真实视口、状态差异、第一对 runtime IR | 当前，0/1 页完整 1:1 |
| `2026-12-04-ui-alignment-workflow.md` | 当前项目可执行的 UI IR 对齐方案：W0–W4、gate、任务拆分、DoD | 当前方案，不是完成声明 |
| `../../EVIDENCE/2026-12-04/ui-ir-research/REPORT.md` | UI IR 研究结论；工具矩阵、IR schema、MVE、风险与建议 | 研究输出，待决策 |
| `../../EVIDENCE/2026-12-03/night-optimization/AUDIT.md` | 能力蓝图盘点、七层记分卡、P0-P6 计划 | 当前审计 |
| `../../EVIDENCE/2026-12-03/night-optimization/RUN-PROMPT.md` | 夜间长任务提示词 | 当前执行说明 |
| `../../EVIDENCE/2026-12-04/task-0002/REPORT.md` | 本轮交付报告 | 当前收口 |
| `2026-12-06-reverse-proof-audit.md` | 反向证明：`clipped` 误判使 18 个合格触控目标被排除，已修为同 id 兄弟中位数；修正后 tasks 两对仍 PASS | 当前，修正了 TASK-0004 部分数字 |
| `../../EVIDENCE/2026-12-04/task-0003/REPORT.md` | TASK-0003 UI IR：home empty 390 dark GATE PASS；**未用 2026-12-06 修正后工具复跑** | 当前，单状态完成；touch 结论待复核 |
| `../../EVIDENCE/2026-12-05/task-0004/REPORT.md` | TASK-0004 tasks normal/empty 两对 GATE PASS；**touch 数字以 2026-12-06 修正后复跑为准** | 当前，见反向证明审计 |
| `../../EVIDENCE/2026-12-04/task-0002/P4-screens/README.md` | 13 normal + 1 SIMULATED run + 4 fixture 设备截图 | 当前，P4 未满 14 normal |
| `../archive/2026-12-04/example-tests/MANIFEST.md` | 7 个 Example 模板测试归档清单（SHA-256） | 已归档 |

## 历史（只作追溯）

| 文档 | 主题 |
|---|---|
| `2026-12-01-device-verification.md` | 早期设备验证 |
| `2026-12-02-consolidation-verification.md` | 仓库合并验证 |
| `2026-12-02-final-convergence.md` | 收敛收口 |
| `2026-12-02-full-inventory.md` | 全量清单 |
| `2026-12-02-prototype-1to1-audit.md` | 原型 1:1 审计 |
| `2026-12-02-repo-consolidation-inventory.md` | 合并盘点 |
| `2026-12-03-r1-freeze-inventory.md` | R1 冻结清单 |
| `2026-12-03-r2-adversarial-audit.md` | R2 对抗审计 |
| `2026-12-03-root-integrity-audit.md` | 根目录完整性 |

## 证据目录约定

- `EVIDENCE/YYYY-MM-DD/<task>/`：当轮原始输出、截图、zip、报告。
- `docs/audit/evidence/`：跨轮可复用的截图/矩阵；PNG 默认被 `.gitignore` 忽略，只有 `ui-states/`、`1to1/`、`consolidation/` 例外。
- 任何 `done` 证据必须 `git ls-files` 可见；`build/` 不作为交付证据。
