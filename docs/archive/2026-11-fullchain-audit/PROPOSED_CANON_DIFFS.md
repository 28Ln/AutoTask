# PROPOSED_CANON_DIFFS

> 只提议，未落笔。一个任务最多改一份 canon。owner 按各文件表头。

```text
目标文件: docs/00-canon/TRUTH.md
目标章节: §6 已知限制（第 145 行）与 §3（第 67 行）
原文: §3「2026-11-29 实测为 51 个唯一用例（app 37 + engine 14）」；§6「当前 JVM 用例实际 65（app 37 + engine 28）」
问题: 同文件两种口径；均与实测不符
建议替换为: 「2026-11-29 审计实测：63 个唯一用例（app 49 + engine 14），77 次执行（engine debug/release 各 14），0 失败；解析来源 */build/test-results/**/*.xml」
证据: `EVIDENCE/gates/build-test-rerun.log`（283 tasks executed, BUILD SUCCESSFUL）
owner: truth-keeper
```

```text
目标文件: docs/00-canon/TRUTH.md
目标章节: §4 本轮验证（第 100 行）
原文: 「真实 9 任务/2 分组」
问题: 设备与任务页当前为 13 任务 / 2 分组；PROGRESS G3 已记 9→13
建议替换为: 「2026-11-29 审计实测：13 任务 / 2 分组（`p3-tasks-light.png`、`p3-home-light.png`）」并补“PK-01 导入后 9→13”
证据: `EVIDENCE/pages/light/p3-tasks-light.png`、`EVIDENCE/logs/ui-home-light.xml`
owner: truth-keeper
```

```text
目标文件: docs/00-canon/INDEX.md
目标章节: §6 当前阶段
原文: 「G3 READY（`AT-UI-008` / `009` / `013`）」
问题: 与 PROGRESS「G3 PASS（9/9 done）、G4 READY」相反
建议替换为: 「G0–G3 PASS；G4 READY（018/019/020/021/022/028）；以 PROGRESS.md 为准」并删除重复的 READY 列表
证据: docs/00-canon/PROGRESS.md:11-19
owner: orchestrator（INDEX 由 orchestrator 维护）
```

```text
目标文件: AGENTS.md
目标章节: §7 当前阶段
原文: 「005 任务库（9 任务真实页 + Paging3…）」
问题: 设备当前 13 任务；SQ 口径已变
建议替换为: 「任务库真实页面（当前 13 任务 / 2 分组）+ Paging3；9→13 见 PROGRESS G3」
证据: `EVIDENCE/pages/light/p3-tasks-light.png`
owner: 用户 / 架构 owner（AGENTS 是仓库唯一 AI 规则文件）
```

```text
目标文件: docs/00-canon/LEDGER.md
目标章节: §2 D09
原文: 「关键修复全部停留在工作区，长期无提交；git status 248 项（172 staged）」
问题: 低估；`docs/00-canon/`、`AGENTS.md`、`design/`、`workflow/` 全部 untracked，唯一事实源不在版本库；staged 现为 186
建议替换为: 「关键修复 + canon/AGENTS/design/workflow 均未入库；git ls-files docs 仅 2 个文件；check_repo_hygiene 用 existsSync 而非 tracked，故 PASS 是假安全」
证据: `git ls-files docs`、`tools/check_repo_hygiene.js:29-35`、`git status --short`
owner: ledger-keeper
```

```text
目标文件: docs/00-canon/LEDGER.md
目标章节: §2 D06
原文: 「HTTP 请求体无大小上限，Content-Length 直接分配 CharArray」（证据 task/signal/SignalHub.kt:244、249-257）
问题: 状态正确，但 `AppConfig.Signal.MAX_BODY_BYTES=64KB` 已存在且**零消费者**，注释“限制 body ≤64KB”像是已解，容易误关
建议替换为: D06 证据追加「AppConfig.MAX_BODY_BYTES 定义未接线（grep 0 调用），剩余风险不变」
证据: `grep -rn MAX_BODY_BYTES app/src` 仅 `AppConfig.kt:27`
owner: ledger-keeper
```

```text
目标文件: workflow/ui-platform-v2-tasks.json
目标章节: 全部任务（30/30）
原文: 每条含 "estimate": "1.5d" … "2.5d"
问题: 违反 AGENTS §4 / PROGRESS H3“移除 estimate”；validator 未拦截
建议替换为: 删除 30 个 estimate 字段，并在 `workflow/validate-workflow.ps1` 增加“存在 estimate 即 FAIL”
证据: `node -e` 计数 30/30
owner: orchestrator（workflow 唯一写入者）
```

```text
目标文件: workflow/ui-platform-v2.yaml
目标章节: stages.G4.gate.commands
原文: .\design\final\workflow\screenshot-regression.ps1
问题: 文件不存在（实际在 workflow/ui/screenshot-regression.ps1）；G4 Gate 不可执行
建议替换为: .\workflow\ui\screenshot-regression.ps1；同步 `AT-UI-028.files` 里的同路径
证据: `ls design/final/workflow` → No such file
owner: orchestrator
```