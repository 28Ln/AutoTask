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
tools/             # 可复现脚本；不放一次性临时文件
app/               # Android 壳与业务
tasker-engine/     # 任务引擎
shared-library/    # 日志/通用 ktx
...                # 其余 Gradle 模块保持可构建
```

禁止新增：

- 第二份 `BLUEPRINT/TRUTH/LEDGER/PROGRESS`；
- 根目录 `agent.md` / `AGENTS copy.md` / 多份 AI 规则；
- 跟踪 `build/`、`.gradle/`、`.idea/`、`.kotlin/`、`local.properties`、`*.keystore`；
- 把 mock 数据写进生产路径；
- 在 UI 任务里改 `tasker-engine`。

## 6. 当前阶段

- 当前 Wave：**UI 1:1 收口**（G0 PASS / G1 PASS / G2 DOING）
- 分支：**`main`**；远端 `ssh://git@ssh.github.com:443/28Ln/AutoTask.git`；精确 HEAD 以 `git log -1` 为准；tag `consolidation-2026-12-02` 指向 `593220e`
- 治理：**`docs/governance/README.md`**；项目身份 `PRJ-AUTOTASK-001`，`governance_version: 1.0.0`；P0 注册表/清单/检查、P0.5 文档漂移、P1-01–05 数据/接口/证据契约、P2-01 组件登记、P2-02 图标映射已完成，P2 逐页截图/P3 视觉回归/P4 发布仍开放；`check_governance` 23/23 PASS，标准判定仍 `PARTIAL`
- 唯一设计：**`design/final/autotask-ui-final-v2.html`**；旧 v1、A/B/C 变体、设计 zip、MANIFEST 已从工作树移除
- 活跃任务图：**`repo-consolidation` 14 条（14 done / 0 doing / 0 todo）** + **`ui-1to1-closeout` 22 条（7 done / 6 doing / 9 todo）**；旧 34 条图已移除
- 进度单一源：`workflow/progress-state.json`（`node tools/progress.js` 生成；`--check` 门禁）；人读 `PROGRESS.md`；看板/CSV 是派生快照
- 生产对齐：`PlatformSheet` / `PlatformFilterRow` / `PlatformChoiceSheet` / `Motion` 已接生产，39/39 图标映射；14 页 1:1 仍 **0/14 达标**，审计基线平均 51.3%，不能写成已交付
- 可视化：`docs/PROJECT_STATUS.html` + `docs/exports/AutoTask-progress-2026-12-02.csv`；`node tools/validate-dashboard.js` 校验两边一致
- 仓库：**TRACKED 1282（提交前暂存口径，最终提交后重算）**；根目录只保留受控入口文件；`check_repo_hygiene` / `check_repo` / `check_presets` / `validate_xtsk` / 两张 workflow validator PASS
- 测试：JVM **122 唯一（app 108 + engine 14）0 失败**；`assembleDebug` PASS，APK 118,658,835 B；`lintDebug` **0 errors / 626 warnings**，BUILD SUCCESSFUL
- 债务：D01/D02/D03 为 arm64 真机业务阻塞；D20/D22/D23/D26/D29 仍开放；D17/D18 已于 2026-12-03 关闭
- 产品口径：**任务包 + 运行时契约**是核心；目标信息架构 Build / Run / Platform 见 `BLUEPRINT.md` §8
- 任务口径：AI-native，按 Gate 和证据推进；**不做工时估算、不写人工排期**
