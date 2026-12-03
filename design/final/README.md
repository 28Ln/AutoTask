# AutoTask Platform UI — Final Package

这是用户已选定方案 **A（01-workbench）** 的最终高保真版本与 Android 改造包。

> 版本：v2.2.0 · 2026-12-02 唯一化；2026-12-03 完成 starter 与生产资源 53/53 逐字节对账。仓库只保留这一份原型；旧 v1、旧 A/B/C 变体与打包 zip 已从工作树移除，历史在 git。

## 1. 先看什么

1. 打开 `autotask-ui-final-v2.html`（最终状态评审版，建议 Chrome，600×960 视口）。
2. 桌面宽度下左侧有 **评审导航**，可直接点击 14 个页面；窄屏收为左侧抽屉把手。
3. 看 `previews/` 的 28 张亮/暗页面图；当前状态截图在 `docs/audit/evidence/ui-states/`。
4. 读 `UI_SPEC.md` 的 §2（IA）、§3（全局壳）、§4（逐页）、§10（Android）；状态覆盖读 `UI_STATE_MATRIX.md`。
5. 生产对齐按 `workflow/ui-1to1-closeout.yaml` 的 G0–G5 执行，构图裁决读 `ANDROID_1TO1_COMPOSITION.md`。

## 2. 原型怎么用

```text
autotask-ui-final-v2.html?screen=home&theme=dark
autotask-ui-final-v2.html?screen=tasks&theme=light
autotask-ui-final-v2.html?screen=run&theme=dark
```

可用 `screen`：

`home` / `tasks` / `detail` / `editor` / `templates` / `tools` / `inbox` / `logs` / `run` / `settings` / `permissions` / `signal` / `llm` / `system`

可用 `theme`：`dark` / `light`。页面内右下角也可切主题；设置页可切“跟随系统/亮色/暗色”、密度、动效。

## 3. 文件

| 文件/目录 | 说明 |
|---|---|
| `autotask-ui-final-v2.html` | 唯一原型：14 页 × 6 态、360/390/420、横屏、展开、DEV 面板 |
| `UI_STATE_MATRIX.md` | 14 页 × 空/加载/骨架/错误/权限/展开/横屏/长内容 覆盖矩阵 |
| `tokens.json` | 亮/暗 token、字号、间距、圆角、动效、密度 |
| `UI_SPEC.md` | 设计规范 + 逐页规格 + Android 映射 + QA |
| `ANDROID_1TO1_COMPOSITION.md` | Android 1:1 构图、字阶、触控、断点裁决 |
| `../../docs/governance/IMPLEMENTATION-PLAN.md` | 唯一当前治理计划（P0–P4、Gate、风险）；旧 30 任务 UI 计划已归档 |
| `../../workflow/ui-1to1-closeout.yaml` | 唯一当前 UI 1:1 任务图（22 条 `AT-1TO1-*`） |
| `PROTOTYPE_INDEX.md` | 逐页 URL、状态、截图复现命令 |
| `ICON_MAP.md` | 原型图标到 Android 资源的映射 |
| `android/` | Material3 Views starter 资源；2026-12-03 已与生产共享文件 53/53 对账，仍不直接覆盖 app |
| `icons/README.md` | vector + Material Symbols 映射 |
| `previews/` | 14 页 × 亮/暗，600×960 |

## 4. 关键决策

- **定位**：AutoTask 是 AutoJS 类平台；事件合约只是模板第 3 包，不在首页做行情/交易主叙事。
- **IA**：4 个一级入口（工作台 / 任务 / 模板 / 工具）；旧 5 tab 保留回滚。
- **框架**：现有 Material3 Views + DataBinding + ViewPager2 + Fragment；不全量 Compose 迁移。
- **主题**：亮/暗双 token；正文 ≥12sp；触控 ≥48dp；暗色 `#070C10`，亮色 `#EEF4F0`。
- **数据密度**：48 任务首屏 8–14 行；>200 任务 Paging3；2,000 日志分页。
- **安全**：高风险逐条确认、无全选、5 秒撤销、金额“不是模拟金额”。
- **长期运行**：Live Bar、服务卡 UPTIME/QUEUE/TODAY、前台通知、失败步重试、崩溃恢复。

## 5. 边界

- 本包是 **设计基准 + starter**，不是已经改完的 Android app。
- 不包含真实交易执行、任务引擎修改、数据迁移。
- `android/` 资源复制前读 `android/README.md`；不要直接覆盖 `app/src/main`。
- HTML 中的金额、任务、日志均为示例数据；不要当真实记录。
- 原型快照缩略图是抽象占位，不是实际截图；Android 用真实快照图。
