# UI 全量实现工作流

> 入口在根 `workflow/`，设计包只保留设计资源。UI 当前为 HOLD，必须等 `repo-hygiene` 的 H4 Gate 通过。

## 文件

| 文件 | 用途 |
|---|---|
| `workflow/ui-platform-v2.yaml` | 6 Gate 编排、文件所有权、停止条件 |
| `workflow/ui-platform-v2-tasks.json` | 30 条任务，含依赖/验收/验证；无工时字段 |
| `workflow/validate-workflow.ps1` | 校验依赖、重复、环，输出 READY |
| `workflow/ui/screenshot-regression.ps1` | 28 张截图对比，容差 2% |
| `workflow/ui/ci-ui.yml` | GitHub Actions starter（复制到 `.github/workflows/`） |
| `design/final/IMPLEMENTATION_PLAN.md` | 架构与 Gate 说明；不再写工时/日期排期 |
| `design/final/UI_SPEC.md` | 逐页规格、Android 映射、QA |
| `design/final/tokens.json` | 亮/暗 token、字号、间距、圆角、动效 |
| `design/final/autotask-ui-final.html` | 14 页高保真原型 |

## 先跑校验

```powershell
& .\workflow\validate-workflow.ps1 `
  -TasksFile .\workflow\ui-platform-v2-tasks.json
```

预期：

```text
TASKS: 30
DUPLICATES: 0
MISSING_DEPENDENCIES: 0
CYCLES: False
READY:
  AT-UI-000  ...
```

## 跑一个任务

1. 从 `d7e5211` 建 `feature/ui-platform-v2`。
2. 从 READY 任务建 `ui/AT-UI-000-baseline`。
3. 只改该任务 `files` 字段列出的文件。
4. 复制 `acceptance` 到 PR；跑 `verify` 字段命令。
5. Gate 通过后合入集成分支，不直接合 main。

## 截图回归

```powershell
# 先生成 previews-actual/（用 Chrome headless 或设备截图）
& .\workflow\ui\screenshot-regression.ps1 `
  -BaselineDir .\design\final\previews `
  -ActualDir .\design\final\previews-actual `
  -Tolerance 0.02
```

## 重要边界

- 一个 task 一个 PR；不要“顺手”改其他 workstream 的文件。
- 页面团队不改 `MainActivity` / manifest / `tasker-engine`。
- G2 起不要用 mock 行；HTML 里的示例数据只用于视觉基线。
- G5 之后旧 5 tab 再保留 1 个 release，然后删除。
- 任务状态只写 `todo / doing / done / blocked`；不做工时估算。
