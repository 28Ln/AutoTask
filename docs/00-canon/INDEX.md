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
- `docs/archive/`：历史审计、旧 prompt、旧报告；只读，不更新。
- `docs/exports/`：由 canon 生成的表格/导出；只读快照。
- `design/`：UI 设计基准与预览；不是产品架构或当前进度。
- `.claude/`、`.agents/`、`skills-lock.json`：本地 AI 工具配置；不进入版本库，不是项目规则。
- 根目录 `AutoTask-*.xlsx`：已迁到 `docs/exports/`，不再作为台账源。

## 4. AI 必须先读的顺序

```text
AGENTS.md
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

- 当前 Wave：**交付收口（条件可交付）**
- 分支：**`main`**（交付 tag `delivery-2026-12-01` → `ece5f52`；基线 tag `pre-seal-2026-11-29` → `d7e5211`）
- UI 重构：**任务图 34/34 done**；G0–G5 为任务/Gate 口径 PASS，交付结论为**条件通过 / 复验中**；14 路由、亮暗、状态层、展开/横屏均有实现与证据
- 交付验证：JVM **105 唯一（app 91 + engine 14）0 失败**；lint 0 error；交叉矩阵 **90 条 / 48 PASS / 42 ENV-BLOCKED / 0 FAIL**；四门禁 PASS；评分 **4.03/5 为旧收口口径**，不作为当前交付结论
- 债务：**9 活跃 / 31 已关闭**；D01/D02/D03 为 arm64 真机业务阻塞，D17/D18/D20/D22/D23/D26 仍开放
- 产品口径：**任务包 + 运行时契约**是核心；目标信息架构 Build / Run / Platform 见 `BLUEPRINT.md` §8，当前 4 tab 由 D20 收敛
- 任务口径：AI-native，按 Gate 和证据推进；**不做工时估算、不写人工排期**
