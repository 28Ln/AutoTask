# AutoTask 最终原型 · 14 页状态覆盖矩阵

> 日期：2026-12-01 · 修订：2026-12-02 · 分支：`main`
> 原型：`design/final/autotask-ui-final-v2.html`（14 页 × 6 态；旧 v1/变体已移除）
> 截图：`docs/audit/evidence/ui-states/`
> 结论只写代码与截图能证明的事实；E3 未实测的项一律降级，不按“应该没问题”记。
>
> **2026-12-02 复核**：下方第 1 节 3 条结论已被当前 HEAD 推翻——骨架屏实际 3/14；详情最近运行与任务分组已支持展开；壳层已有 `layout-land/activity_autotask_shell.xml`。逐页证据以 `docs/audit/2026-12-02-prototype-1to1-audit.md` 为准。
> **2026-12-03 原型修订**：`PAGES` 14/14 页均支持长内容态切换（14 页 × 6 态 = 84/84 可切换），长内容列改为通用“数据名称”压力测试；这是原型能力，不等于 app 生产侧 84/84 已实现。
> **2026-12-03 设备实测**：390×844dp 暗色取得 5 页生产截图（templates / tasks / tools / inbox / logs，均为空态或停止态）；详情、编辑器、运行详情和设置类子页未取得。环境被 `cn.ln28.eventcontract.testpage` 等测试应用抢占，详见 `docs/audit/2026-12-03-g2-device-verification.md`。**1:1 仍 0/14，5 张截图不等于 5/14 达标。**

## 1. 一句话结论

**14 个路由都实现了，页面不缺；缺的是边界态和横竖屏适配。**

- 空态：8 页有（home / tasks / templates / detail / editor / inbox / logs / run），4 页只有错误态（tools / settings / signal / llm），1 页本身就是授权清单（permissions），1 页是静态规范（system）。
- 错误态：12 页有；permissions 与 system 没有独立错误态。
- 加载：子页有文字“加载中”；**当前实际只有 tasks/detail/editor 3 页有骨架屏，其余 11 页无**。
- 权限/限制态：只有 permissions 页是完整授权流程；home / inbox 只有通知提示；signal / llm 只有字段提示；其余页面把“不可读”并入错误或空态。
- 展开/收起：**详情“最近运行”和任务分组折叠已实现；日志步骤、编辑器节点参数未实现页面内展开**。
- 横屏：`res/layout-land/` 已有平台壳 `activity_autotask_shell.xml` 与 `values-land/dimens_autotask.xml`；**页面级 14 页仍无横屏截图证据**，不能按壳层资源推断页面已适配。
- 长内容：原型 14/14 页可切长内容态；app 任务库有 Paging3 220 条证据，其余列表只做了局部 `ellipsize`，未做超长标题/大数量生产压测。
- 360 / 390 / 420 宽度：原型已逐档截图；app 只有 dp 自适应，无三档实测证据。

## 2. 原型怎么看

打开 `autotask-ui-final-v2.html`，URL 参数：

| 参数 | 取值 | 作用 |
|---|---|---|
| `screen` | `home` `tasks` `templates` `tools` `detail` `editor` `inbox` `logs` `run` `settings` `permissions` `signal` `llm` `system` | 14 页 |
| `theme` | `dark` / `light` | 亮暗 |
| `state` | `normal` `empty` `loading` `error` `denied` `long` | 正常 / 空 / 骨架 / 错误 / 权限限制 / 长内容 |
| `orient` | `land` | 844×390 横屏 |
| `w` | `360` / `390` / `420` | 竖屏宽度 |
| `dev` | `0` | 隐藏右下 DEV 面板 |
| `open` | `1` | 预展开第一条运行记录（详情页） |

页面内右下角 `DEV · 页面状态` 可切页、切状态、切方向、切宽度、切主题，不需要改 URL。

桌面宽度下左侧还有 **评审导航**，可直接点击 14 个页面；窄屏收为左侧抽屉把手。它只做评审跳转，不改页面版式与状态逻辑。

示例：

```
autotask-ui-final-v2.html?screen=tasks&state=empty&theme=dark&w=360&dev=0
autotask-ui-final-v2.html?screen=detail&theme=dark&open=1&dev=0
autotask-ui-final-v2.html?screen=tasks&orient=land&theme=dark&dev=0
```

## 3. 状态覆盖矩阵（app 实现，不是原型）

符号：✅ 有独立实现 · ◐ 部分/仅文案 · ✗ 没有 · — 不适用

| 页面 | 空 | 加载 | 骨架 | 错误 | 权限/限制 | 展开 | 横屏 | 长内容 |
|---|---|---|---|---|---|---|---|---|
| home 工作台 | ✅ | ✅ | ✗ | ✅ | ◐ | ✗ | ✗ | ◐ |
| tasks 任务库 | ✅ | ✅ | ✅ | ✅ | ◐ | ✗ | ✗ | ✅ |
| templates 模板包 | ✅ | ✗ | ✗ | ✅ | ✗ | ✗ | ✗ | — |
| tools 工具与服务 | ✗ | ✗ | ✗ | ✅ | ✗ | ✗ | ✗ | — |
| detail 任务详情 | ✅ | ✅ | ✅ | ◐ | ✗ | ✗ | ✗ | ◐ |
| editor 流程编辑器 | ✅ | ✅ | ✅ | ◐ | ✗ | ✗ | ✗ | — |
| inbox 收件箱 | ✅ | ✅ | ✗ | ✅ | ◐ | ✗ | ✗ | ◐ |
| logs 运行日志 | ✅ | ✅ | ✗ | ✅ | ◐ | ✗ | ✗ | ◐ |
| run 运行详情 | ✅ | ✅ | ✗ | ✅ | ◐ | ✗ | ✗ | — |
| settings 平台设置 | ✗ | ✅ | ✗ | ✅ | ✗ | ✗ | ✗ | — |
| permissions 权限与自启动 | — | ✗ | ✗ | ✗ | ✅ | ✗ | ✗ | — |
| signal SignalHub | ✗ | ✅ | ✗ | ✅ | ◐ | ✗ | ✗ | — |
| llm LLM 动作 | ✗ | ✅ | ✗ | ✅ | ◐ | ✗ | ✗ | — |
| system 设计规范 | ✗ | ✗ | ✗ | ✗ | — | ✗ | ✗ | — |

代码依据：

- 空/错误原语：`PlatformPageKit.kt:342`（emptyState）、`:359`（errorState）。
- 工作台：`PlatformWorkbenchSection.kt:171`（empty）、`:181`（loading）、`:208`（error）。
- 任务库：`PlatformTaskListSection.kt:205`（renderLoading）、`:213`（renderError）、`:766`（addEmpty，区分筛选空与全空）；Paging3 220 条证据见 `docs/00-canon/TRUTH.md`。
- 模板：`TemplatesPage.kt:63`（error）、`:75`（empty）；无 loading。
- 工具：`ToolsPage.kt:41`（error）。
- 详情：`PlatformSubpageActivity.kt:209`（addLoading）、`:215`（任务不存在）；解析失败归入“不存在”，没有独立错误页。
- 编辑器：`renderEditor()` 同样 `addLoading` + `autotask_editor_missing`；无独立解析错误。
- 收件箱：`InboxPage.kt:60`（error）、`:74`（empty）。
- 日志：`LogsPage.kt:60`（error）、`:127`（empty）。
- 运行详情：`RunPage.kt:43`（empty）、`:126`（error）。
- 设置：`SettingsPage.kt:47`（error）。
- Signal：`SignalPage.kt:62`（error）。
- LLM：`LlmPage.kt:55`（error）。
- 授权清单：`PermissionsPage.kt:39`（render 全量检查项）。
- 加载指示是纯文字：`PlatformSubpageActivity.addLoading()` 只加一个 `TextView`，不是 skeleton。
- 横屏资源：`res/layout-land/` 仅 `overlay_node_info.xml`、`overlay_node_tree.xml`，平台页无横屏布局。
- 截断：平台内 `ellipsize/maxLines` 共 11 处，集中在任务、收件箱、日志、工具，详情/设置/LLM 未逐项覆盖。

## 4. 逐页缺口（按页看）

1. **home**：空/加载/错误都有，但加载是文字替换，没有骨架；通知权限只在 permissions 页，工作台没有“通知未开”的阻断提示。
2. **tasks**：状态最完整；筛选空与全空分开；220 条分页有证据。缺：横屏列宽、超长标题回归用例。
3. **templates**：有解析错误与空包；没有加载占位，导入大包时首屏是空白。
4. **tools**：只有错误态；服务未启动是正常内容，不算空态；没有权限/自启动受限的阻断页。
5. **detail**：加载 + 不存在；解析失败也显示“任务不存在”，用户无法区分“文件坏了”与“被删了”。
6. **editor**：加载 + 不存在；没有“只读模板需复制”“节点参数缺失”的独立状态。
7. **inbox**：空 + 错误；通知权限只在文案里提，没有“去开通知”的按钮级引导。
8. **logs**：空 + 错误；保留期清理只有说明条，没有“已清理”的独立状态。
9. **run**：空（记录不存在）+ 错误；快照不可用只有局部提示，没有整页状态。
10. **settings**：只有错误；默认值状态没有显式空态；策略锁定（MDM）未实现。
11. **permissions**：本身是授权清单，全部通过即正常；没有“检测失败”的错误态。
12. **signal**：只有错误；未启动/未配 token 属于正常配置过程，没有空态与“去配置”动作。
13. **llm**：只有错误；未配置模型没有空态；Key 缺失只有 hint。
14. **system**：静态规范页，不需要空/错/加载；横屏与窄屏未验证。

## 5. 原型截图证据

| 截图 | 覆盖 |
|---|---|
| `tasks-empty-360.png` | 360 宽 · 任务库空态（保留页头/搜索/筛选） |
| `tasks-loading-390.png` | 390 宽 · 骨架屏 |
| `tasks-error-390.png` | 390 宽 · 错误态 + 重试 |
| `tasks-long-390.png` | 390 宽 · 40 条超长标题截断 + 内部滚动 |
| `tasks-land.png` | 844×390 横屏 · 任务库 |
| `tasks-420.png` | 420 宽 · 任务库 |
| `rail-desktop.png` | 1440 宽 · 左侧评审导航 + 详情页激活态 |
| `rail-mobile-390.png` | 460×960 · 窄屏左侧抽屉把手，页面版式不变 |
| `home-loading-390.png` | 工作台骨架 |
| `detail-error-390.png` | 详情错误（保留子页导航） |
| `detail-expanded-390.png` | 运行记录展开/收起 |
| `editor-empty-390.png` | 编辑器空流程 |
| `inbox-empty-390.png` | 收件箱空态 |
| `settings-denied-light.png` | 亮色 · 设置权限受限 |
| `logs-expanded-390.png` | 日志页（点击进入运行详情，不是展开） |
| `templates-filter-daily-390.png` | 模板包 · 日常效率筛选后仅 1 包 |
| `logs-filter-fail-390.png` | 运行日志 · 失败筛选 + 空结果保护 |
| `run-failed-390.png` | 失败运行详情 · 红色状态卡/失败步/失败快照 |
| `sheet-create-390.png` | 新建任务弹层 · 关闭按钮/焦点/键盘 |
| `sheet-retention-390.png` | 日志保留弹层 · 3/7/14/30 天选项 |

复现命令（PowerShell）：

```powershell
& "C:\Program Files\Google\Chrome\Application\chrome.exe" --headless=new --disable-gpu `
  --hide-scrollbars --screenshot="docs\audit\evidence\ui-states\tasks-empty-360.png" `
  --window-size=460,960 `
  "file:///C:/Users/Administrator/Desktop/automation/repos/autotask/design/final/autotask-ui-final-v2.html?screen=tasks&state=empty&theme=dark&w=360&dev=0"
```

## 6. 结论与推进建议

- 原型侧：v2 已能逐页演示 6 态、3 档宽度、横屏、展开；**后续迭代只改 v2，不再新建 v3**。v1 已从工作树移除，历史在 git；需要追溯时读 git，不再作为基线。
- app 侧：按“页面有、状态不全”立项，不混进 G4 的主题/动效/性能任务。已写入 `workflow/ui-1to1-closeout-tasks.json`：
  - `AT-UI-030` 边界态补齐：骨架屏（14 页统一）、templates/tools 加载占位、detail/editor 解析错误与不存在分离、settings/signal/llm 未配置空态、permissions 检测失败。
  - `AT-UI-031` 横竖屏与三档宽度：`layout-land` 平台布局、360/390/420 截图回归、长标题截断用例。
  - `AT-UI-032` 展开/收起：详情运行记录、日志步骤、编辑器节点参数三处，先做交互契约与截图回归。
- E3 仍受设备环境阻塞（`com.ln28` 测试台抢占前台、system_server ANR），上述状态在补到代码后，至少要用 JVM/Robolectric 或截图回归证明可达，不能只写“已实现”。

## 7. 本轮交互与可访问性回归（v2.2.0）

以下均为原型 DOM 实测，不是 app 实现：

| 项 | 实测结果 |
|---|---|
| 模板筛选 | `daily=1`、`trade=1`、`all=3`，空筛选有 `#packEmpty` |
| 日志筛选 | `fail=2`、`slow=3`、`oneshot=2`、`all=10`，空筛选有 `#logEmpty` |
| 任务筛选 | `48 / 37 / 11 / 2 / 5`；搜索“微信”为 8，有清空按钮 |
| 暂停 | 点击后按钮“继续”、pill `PAUSED`；再点恢复“暂停”、pill `RUNNING` |
| 保留策略 | 日志/快照弹层分别 4/3 个选项，选择后右侧值更新 |
| 失败运行 | `微信朋友圈点赞` 显示 `FAILED`、失败步、失败快照；成功日志恢复 `SUCCESS` |
| 弹层 | 打开后焦点落在首个 `.sheet-option`；Tab 循环、Escape 关闭、关闭后焦点恢复 |
| 键盘 | `Ctrl/⌘+K` 进入任务库并聚焦搜索；开关 Space 可切换；非原生点击项 Enter/Space 可用 |
| 持久化 | 密度/动效刷新后保持；360×800、420×900、844×390 横向溢出均为 0 |
| 受控扫描 | 无重复 `id`、无无名称按钮、无可点击但无 `role/tabindex` 的遗留项 |

证据：`build/qa/new-*.png`、`build/qa/audit2.json`、`build/qa/states.json`、`build/qa/viewports2.json`；其中代表性截图已复制到 `docs/audit/evidence/ui-states/`。
