# AutoTask Platform UI — Final Package

这是用户已选定方案 **A（01-workbench）** 的最终高保真版本与 Android 改造包。

> 版本：v2.2.0 · 2026-12-01。v2 在 v1 基线上追加状态层、左侧评审导航与交互补全；页面版式、业务口径、DEV 面板未改。

## 0. 本轮补全（二次全量检查）

- 模板包筛选、运行日志筛选、首页暂停/继续、设置页日志/快照保留均从“只有样式”补成可操作状态，并带空态/提示。
- 失败日志进入运行详情时渲染 FAILED 状态卡、失败步与失败快照；成功日志恢复 SUCCESS 展示。
- 任务筛选计数按当前搜索词动态计算；搜索支持 200ms 防抖、清空、⌘/Ctrl+K。
- 密度/动效写入 `localStorage` 并在刷新后恢复；主题“跟随系统”监听系统亮暗变化。
- 弹层增加关闭按钮、`role=dialog`、焦点陷阱/恢复、Escape 关闭；非原生可点击项补 `role=button`/`tabindex`，开关补 `role=switch`/`aria-checked`。
- 360 宽修复 DEV 内联宽度覆盖；14 页 × 6 态、390/420/横屏均无横向溢出。
- QA 证据在本轮工作区 `build/qa/`（不提交）；最终交互截图同步到 `docs/audit/evidence/ui-states/`。

## 1. 先看什么

1. 打开 `autotask-ui-final-v2.html`（最终状态评审版，建议 Chrome，600×960 视口）。
2. 桌面宽度下左侧有 **评审导航**，可直接点击 14 个页面；窄屏收为左侧抽屉把手。页面版式本身未改。
3. 看 `previews/` 的 28 张亮/暗页面图；状态截图在 `docs/audit/evidence/ui-states/`。
4. 读 `UI_SPEC.md` 的 §2（IA）、§3（全局壳）、§4（逐页）、§10（Android）；状态覆盖读 `UI_STATE_MATRIX.md`。
5. 要开始改造，先读 `IMPLEMENTATION_PLAN.md`；任务清单用根 `workflow/ui-platform-v2-tasks.json`（33 条 / 6 Gate）。

## 2. 原型怎么用

```text
autotask-ui-final-v2.html?screen=home&theme=dark
autotask-ui-final-v2.html?screen=tasks&theme=light
autotask-ui-final-v2.html?screen=run&theme=dark
```

可用 `screen`：

`home` / `tasks` / `detail` / `editor` / `templates` / `tools` / `inbox` / `logs` / `run` / `settings` / `permissions` / `signal` / `llm` / `system`

可用 `theme`：`dark` / `light`。
页面内右下角也可切主题；设置页可切“跟随系统/亮色/暗色”、密度、动效。

## 3. 文件

| 文件/目录 | 说明 |
|---|---|
| `autotask-ui-final-v2.html` | 最终原型：14 页 × 6 态、360/390/420、横屏、展开、DEV 面板；后续只改这一份 |
| `autotask-ui-final.html` | v1 基线，保留用于对照，不再扩展 |
| `UI_STATE_MATRIX.md` | 14 页 × 空/加载/骨架/错误/权限/展开/横屏/长内容 覆盖矩阵 |
| `tokens.json` | 亮/暗 token、字号、间距、圆角、动效、密度 |
| `UI_SPEC.md` | 设计规范 + 逐页规格 + Android 映射 + QA |
| `IMPLEMENTATION_PLAN.md` | 全量实现方案：可行性、架构、6 Gate、风险；不写工时/日期排期 |
| `../../workflow/ui-platform-v2-tasks.json` | 33 条全量工程任务（含依赖、acceptance、verify；G4 含 030/031/032） |
| `../../workflow/ui-platform-v2.yaml` | 多角色编排：Gate、所有权、停止条件 |
| `../../workflow/validate-workflow.ps1` | 校验依赖、输出 READY 任务 |
| `../../workflow/ui/screenshot-regression.ps1` | 28 张截图对比，容差 2% |
| `../../workflow/ui/ci-ui.yml` | GitHub Actions starter |
| `../../workflow/ui/README.md` | 工作流执行说明 |
| `android/` | Material3 Views starter 资源（不覆盖 app） |
| `icons/README.md` | 已提供 vector + 其余 Material Symbols 映射 |
| `previews/` | 14 页 × 亮/暗，600×960 |
| `autotask-ui-kit.zip` | 可分发设计包：v2 + v1 + tokens/UI_SPEC/矩阵 + android + icons + previews + 22 张状态/交互截图（含左侧导航与弹层）；`MANIFEST.json` 记录逐文件 SHA256 |
| `MANIFEST.json` | 设计包清单与校验值；由 `tools/design/package-ui-kit.ps1` 生成 |
| `../../tools/design/package-ui-kit.ps1` | 确定性重打包脚本（固定时间戳、逐文件 SHA256） |

## 4. 关键决策

- **定位**：AutoTask 是 AutoJS 类平台；事件合约只是模板第 3 包，不在首页做行情/交易主叙事。
- **IA**：4 个一级入口（工作台 / 任务 / 模板 / 工具）；旧 5 tab（已启用/常驻/单次/智能中心/更多）合并/拆解。
- **框架**：现有 Material3 Views + DataBinding + ViewPager2 + Fragment；**不全量 Compose 迁移**。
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

## 6. 下一步

全量实现不要直接改旧 `MainActivity`。按 `IMPLEMENTATION_PLAN.md` 的 **G0** 开始：先建 `feature/ui-platform-v2`、`ui_platform_v2` 开关、`EntryRouterActivity` 与 `PlatformMainActivity`，再做 4 tab 壳。每个任务一个分支，PR 直接复制根 `workflow/ui-platform-v2-tasks.json` 的 `acceptance` 当验收清单；Gate 未过不合流。
