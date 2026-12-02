# 仓库收口盘点（2026-12-02）

> 唯一执行图：`workflow/repo-consolidation-tasks.json`。
> 口径：只保留最终设计/原型/样式/资源、当前 canon、当前证据与可构建源码；旧版本从工作树移除，历史保留在 git。

## 1. 收口前

| 项 | 值 |
|---|---:|
| 受控文件 | 1258 |
| design 受控文件 | 79 |
| docs 受控文件 | 267 |
| workflow 受控文件 | 23 |
| 根目录受控文件 | 11 |
| 原型 HTML | 2 份（v1 / v2） |
| 设计变体 | 3 套旧 HTML + 3 套归档变体 |
| 设计包 zip | 1 份（7.6MB） |
| UI 任务图 | 2 份（`ui-platform-v2` 34 条 / `ui-1to1-closeout` 22 条） |
| 旧交付状态 | 1 份（`delivery-state.json`） |
| 旧提示词 | 3 份（full delivery / audit / UI 100） |
| docs 证据体积 | 约 158.5MB |

## 2. 保留（唯一版本）

| 类别 | 保留路径 | 理由 |
|---|---|---|
| 最终原型 | `design/final/autotask-ui-final-v2.html` | 14 路由、六态、360/390/420、横屏、DEV 面板 |
| 设计规范 | `design/final/UI_SPEC.md`、`UI_STATE_MATRIX.md`、`ANDROID_1TO1_COMPOSITION.md`、`PROTOTYPE_INDEX.md` | 生产对齐的唯一裁决 |
| Token / 图标 | `design/final/tokens.json`、`ICON_MAP.md`、`icons/` | 颜色、字阶、间距、圆角、动效与图标映射 |
| Android starter | `design/final/android/res/` | 与生产 19 个资源逐项对照 |
| 设计预览 | `design/final/previews/` | 14 页 × 亮/暗静态基线 |
| 当前 canon | `docs/00-canon/` 四件套 + `INDEX.md` | 唯一事实源 |
| 当前审计 | `docs/audit/2026-12-01-device-verification.md`、`2026-12-02-prototype-1to1-audit.md`、`cross-matrix*` | 当前设备与 1:1 证据 |
| 当前证据 | `docs/audit/evidence/1to1/`、`ui-states/`、`theme/`、`layout/`、`a11y/`、`perf/`、`chain/` | 可复核的页面/主题/断点证据 |
| 活跃工作流 | `workflow/repo-consolidation*`、`workflow/ui-1to1-closeout*`、`validate-workflow.ps1` | 仓库收口 + UI 1:1 各一张图 |

## 3. 移除（历史在 git）

| 类别 | 路径 | 原因 |
|---|---|---|
| 旧原型 v1 | `design/final/autotask-ui-final.html` | 与 v2 并存，易误用 |
| 旧设计变体 | `design/archive/`、`design/ui-variants/` | A/B/C 旧稿，不是最终方案 |
| 打包设计包 | `design/final/autotask-ui-kit.zip`、`MANIFEST.json`、`tools/design/package-ui-kit.ps1` | 源文件 + zip 两套版本 |
| 旧 UI 任务图 | `workflow/ui-platform-v2.yaml`、`ui-platform-v2-tasks.json` | 34 条旧口径，已被 22 条 1:1 图取代 |
| 旧卫生图 | `workflow/repo-hygiene.yaml`、`repo-hygiene-tasks.json` | 已被本次 `repo-consolidation` 取代 |
| 旧交付状态 | `workflow/delivery-state.json` | `head=da94c10`、33/33 旧口径 |
| 旧提示词 | `workflow/AUTOTASK_*.md`、`workflow/CLAUDE_CODE_*.md`、`GOAL-20261130.md` | 与新任务图重叠，易产生第二套执行口径 |
| 旧审计报告 | `docs/audit/REPORT.md`、`scorecard.*`、`inventory.csv`、`five-perspective.md`、`tech-debt.md` | 2026-12-01 旧评分，已被 1:1 审计取代 |
| 旧归档 | `docs/archive/2026-11-*` | 历史正文保留在 git |
| 旧导出 | `docs/exports/*2026-11-*`、旧能力盘点 xlsx、bundle/sha256 | 过期报表与 78MB 二进制 |
| 旧证据 | `docs/audit/evidence/cross-test/20261130-*`、旧 `device-cycle`、`round-1/2/3` | 只保留最新一轮 |

## 4. 收口后

| 项 | 值 |
|---|---:|
| 受控文件 | 1165（净减 93；含进度工具 2 个） |
| design 受控文件 | 59 |
| docs 受控文件 | 195 |
| workflow 受控文件 | 12 |
| 根目录受控文件 | 11 |
| 原型 HTML | 1 份 |
| 活跃任务图 | 2 份（仓库收口 + UI 1:1） |

## 5. 未在本轮删除

- `app/src/main/res/drawable/` 中未被引用的旧图标与旧布局：属于生产代码，需逐项确认引用后再删，不能按“看起来没用”处理。
- `docs/audit/evidence/ui-qa/`、`theme/`、`layout/` 等当前 QA 证据：与 1:1 审计仍有对照价值。
- `build/`、`.gradle/`、`.idea/`、`.kotlin/`、`local.properties`、`debug.keystore`：本地生成物/配置，已被 `.gitignore` 排除，不进版本库。
- 旧 5 tab 回滚壳：`ui_platform_v2=false` 的回滚路径，不能在本轮删除。

## 6. 验证命令

```powershell
node tools/check_repo_hygiene.js
node tools/check_repo.js
.\workflow\validate-workflow.ps1 -TasksFile .\workflow\repo-consolidation-tasks.json
```
