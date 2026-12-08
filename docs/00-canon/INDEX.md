# 00 Canon — 唯一事实入口

> **任何 AI / 人进入仓库，先读本页。**
> 这里只允许存在一套蓝图、一套真值、一套台账、一套进度。其他文档只能引用，不能复制结论。

## 1. 权威顺序

1. `BLUEPRINT.md` — 目标形态与架构边界（为什么做、做成什么）。
2. `TRUTH.md` — 已经验证的代码/命令/环境事实（现在是什么）。
3. `LEDGER.md` — 决策与技术债务（欠什么、为什么欠、何时关）。
4. `PROGRESS.md` — 当前波次、Gate、下一任务、阻塞（现在做到哪）。
5. `../workflow/` — 机器可执行的任务图；任务必须引用前四份文档，不得另起口径。

冲突时：**代码与命令验证 > TRUTH > BLUEPRINT > LEDGER > PROGRESS > 其他文档**。

## 2. 四份文档的职责

| 文档 | 回答的问题 | 谁可以改 | 更新时机 |
|---|---|---|---|
| `BLUEPRINT.md` | 产品是什么、架构分几层、目录目标、非目标 | 架构 owner + 用户确认 | 只有架构决策变更时 |
| `TRUTH.md` | 当前版本、模块、命令、测试、已知限制 | truth-keeper | 每次 Gate 验证后 |
| `LEDGER.md` | 活跃债务、已关闭债务、架构决策 | ledger-keeper | 新增/关闭债务、ADR |
| `PROGRESS.md` | 当前 Wave、Gate、READY 任务、阻塞 | orchestrator | 每个任务状态变化 |

## 3. 非权威材料

以下材料**不是**事实源，只能作为证据/历史/设计输入：

- `README.md`、`CHANGELOG.md`、`CONTRIBUTING.md`：介绍与操作说明；与 canon 冲突时以 canon 为准。
- `docs/archive/`：旧审计材料的索引；旧正文已从工作树移除，历史在 git；只读，不更新。
- `docs/exports/`：由 canon 生成的表格/导出；只读快照。
- `design/`：UI 设计基准与预览；不是产品架构或当前进度。
- `board/`：项目控制室（六视图静态快照 + 生成器 + data/*.json 副本）；**派生只读**，数字只能来自上游 STATE/metrics/workflow/evidence，重跑 `generate_baseline.py` 即可重建，不得在此手改数字或另立口径。
  - `board/SOURCE-OF-TRUTH.md`：每个当前数字的唯一来源索引（字段/命令 + as_of + status）；**与 canon 冲突时以 canon 为准，与 data JSON 冲突时以 data JSON 为准**。
  - `board/REFRESH.md`：一键刷新用法与 head 语义（head = 数据测量时的 commit，不追 HEAD；新鲜度按 `_inputs` sha256 判定）。
  - `board/PUBLISH.md`：线上看板地址与 app_id（复发布必须复用同一 app_id）。
  - 机器校验：`tools/board/validate_data.py --check`（数值叶 `_provenance` 覆盖 100%）。
- `.claude/`、`.agents/`、`skills-lock.json`：本地 AI 工具配置；不进入版本库，不是项目规则。
- 根目录 `AutoTask-*.xlsx`：已清理；新导出只进 `docs/exports/`。

## 4. AI 必须先读的顺序

```text
AGENTS.md
docs/governance/AI-HANDOFF.md   # 账户迁移/新 AI 交接单
docs/00-canon/INDEX.md
docs/00-canon/BLUEPRINT.md
docs/00-canon/TRUTH.md
docs/00-canon/LEDGER.md
docs/00-canon/PROGRESS.md
当前任务对应的 workflow/*.yaml
```

## 5. 目录收敛规则

```text
docs/
  00-canon/        # 唯一事实源（本目录）
  archive/         # 历史材料，只读
  exports/         # 生成物，只读
workflow/          # 活跃任务图与校验脚本
design/            # UI 设计基准、预览、Android starter
tools/             # 构建/校验/导入导出脚本；不放一次性临时文件
scripts/           # 治理门禁（check_core/check_evidence/check_all）
TASKS/             # 一任务一卡，必须有验收
EVIDENCE/          # 只增不改的验证证据
app/               # Android 壳与业务
tasker-engine/     # 任务引擎
shared-library/    # 日志/通用 ktx
...                # 其余 Gradle 模块保持可构建
```

根入口：`PROJECT.md`（意图）、`AGENTS.md`（AI 入口）、`STATE.json`（机器状态）、`STATUS.md`（生成看板）、`HANDOFF.md`（交接）。五个文件各司其职，不复制整份事实。

禁止新增：

- 第二份 `BLUEPRINT/TRUTH/LEDGER/PROGRESS`；
- 根目录 `agent.md` / `AGENTS copy.md` / 多份 AI 规则；
- 跟踪 `build/`、`.gradle/`、`.idea/`、`.kotlin/`、`local.properties`、`*.keystore`；
- 把 mock 数据写进生产路径；
- 在 UI 任务里改 `tasker-engine`。

## 6. 当前阶段

- 治理入口：`docs/governance/README.md`；项目身份 `PRJ-AUTOTASK-001`，标准判定 `PARTIAL`（29 / 22 / 2 / 1）。
- 当前 Wave / Gate / 任务图：见 `PROGRESS.md` 顶部自动块与 `workflow/progress-state.json`。
- 当前指标（交付度、1:1、JVM、lint、证据分级）：见 `workflow/metrics.json`；看板/CSV 只是派生快照。
- 当前事实（版本、模块、构建、限制）：见 `TRUTH.md`。
- 本页不再复制当前数字；复制即视为漂移，`check_freshness` 会拒绝旧值。
