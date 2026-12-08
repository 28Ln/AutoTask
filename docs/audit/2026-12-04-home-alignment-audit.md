# Home 原型 × Android 对齐审计（2026-12-04）

## 结论

当前没有可证明的 1:1。

- `home` 的静态 UI Contract 检查：**18 PASS / 2 WARN / 1 FAIL**，3 个按钮低于 48dp 触控下限。
- 视觉对齐：**未评分**。现有 HTML 与 Android 截图不是同一画布、同一状态、同一 fixture，直接比较没有意义。
- 旧 `51.3/100` 是 2026-12-02 的人工审计分，不是本轮可复现的 1:1 分数；不能拿来当“对齐度已证明”。
- 原型 `home/empty` 已修：保留 Hero 和 4 指标、数字归零、空态卡插在指标之后；但 Android 侧仍保留“正在执行”卡，二者状态机不一致。

## UI IR MVE（本轮新增）

已把“交换语言”落成可执行的最小链路：HTML 和 Android 各自输出 `autotask.ui-ir/v1`，再结构化 diff。入口在 `tools/ui-ir/README.md`。

当前 home 已有第一对 `comparable=true`：HTML `empty` vs Android 运行时 `empty + 0-tasks`，390×844。

```text
comparable=true
missingSections=1        # running：HTML 隐藏，Android 仍显示
geometryMismatch=4       # brand / hero / metrics / empty
touchFailures html=4 android=4
textMismatchSections=5
```

关键几何：

| section | HTML | Android | delta |
|---|---|---|---|
| brand | 0,70 390×57 | 76,104 294×48 | x+76, y+34, w-96, h-9 |
| hero | 16,141 358×114 | 20,176 350×171 | x+4, y+35, w-8, h+57 |
| metrics | 16,267 358×67 | 20,363 350×86 | x+4, y+96, w-8, h+19 |
| empty | — | 20,461 350×128 | Android 多出 running 后整体下移 |

三个直接结论：

- 状态没对齐：contract 的 `empty` 要求隐藏 `running`，Android 运行时仍显示。
- 几何没对齐：内容左边距 HTML 16px vs Android 20dp；metrics 高度 67 vs 86；section 纵向位置整体差 35–96。
- 触控没对齐：HTML 品牌图标 32×32、空态按钮 34 高；Android 空态按钮 40dp、running 内按钮 40dp。
- 这仍是“可比的失败”，不是 1:1；但比之前的 `comparable=false` 前进了一步：现在能逐项说差多少。


## 证据链

| 证据 | 路径 |
|---|---|
| 契约 | `design/final/contract/home.contract.json` |
| 静态检查器 | `tools/audit/check-ui-contract.js` |
| 契约报告 | `docs/audit/evidence/1to1/2026-12-04/home-contract.json` |
| 精确视口截图器 | `tools/audit/capture-html-viewport.js` |
| 证据索引 | `docs/audit/evidence/1to1/2026-12-04/index.json` |
| HTML empty 390 | `docs/audit/evidence/1to1/2026-12-04/html-home-empty-390x844-dark.png` |
| Android home 390 | `EVIDENCE/2026-12-04/task-0002/P4-screens/screens/home-normal-390x844-dark.png` |
| Android runtime empty | `docs/audit/evidence/1to1/2026-12-04/android-home-empty-runtime-390.png` |
| Android UI dump | `docs/audit/evidence/1to1/2026-12-04/android-home-empty-0tasks.xml` |
| 并排图（新） | `docs/audit/evidence/1to1/2026-12-04/home-empty-html-vs-android-runtime-390.png` |
| 并排图（旧） | `docs/audit/evidence/1to1/2026-12-04/home-empty-390-side-by-side.png` |

## 先修了一个“证明方法”错误

Chrome headless 的 `--window-size=390,844` 并不等于 390 CSS 视口。实测：

```json
{"vw":500,"f":{"x":0,"w":500,"right":500},"m":{"x":16,"w":468,"right":484}}
```

页面实际按 **500px** 布局，截图再裁成 390px。于是第 4 个指标卡被裁掉、左侧出现开发导航条；看起来像“390 布局坏了”，实际是截图方法错了。

现在 `capture-html-viewport.js` 用 CDP `Emulation.setDeviceMetricsOverride`，并断言：

```json
{"innerWidth":390,"innerHeight":844,"devicePixelRatio":1}
```

360×800、390×844、420×900 都按真实 CSS 视口重抓。**在此之前的“390 截图”不能作为 390 布局证据。**

## 静态契约检查发现了什么

`home-contract.json` 的 FAIL：

| 资源 | 值 | 问题 |
|---|---|---|
| `workbench_empty_templates` | `40dp` | 低于 48dp 触控下限 |
| `workbench_empty_new_task` | `40dp` | 低于 48dp 触控下限 |
| `workbench_error_retry` | `40dp` | 低于 48dp 触控下限 |

WARN：

- `autotask_workbench_metric_today` 实际是 `RUNS`，契约期望 `TODAY RUNS`。360 允许回退，390/420 不应回退。
- 状态行为无法从 XML 推断，必须截图或运行验证。检查器明确不声称已证明 empty/loading/error/denied。

通过项：资源路径、section 顺序、无硬编码 hex、无字面 `textSize`、ImageButton contentDescription、drawable 引用、12 个语义色双主题存在、39 个 icon-map drawable 存在。

这些是“代码级契约”，不是“视觉 1:1”。

## 同画布比较：能对上的和不能对上的

`home-empty-390-side-by-side.png` 把 HTML empty 和 Android home（0 任务）放在同一 390×844 画布。可观察到：

| 维度 | HTML | Android | 判断 |
|---|---|---|---|
| 画布 | 自带模拟状态栏 42px | 真实系统状态栏 | 不能整体像素 diff；应只比内容区 |
| 品牌/标题 | 一致 | 一致 | 基本对齐 |
| Hero | 31px 标题；描述 9.5px | 约 30sp 标题；描述 14sp | **字号不一致** |
| 指标 | 4 列；label 7px；值 21px | 4 列；label 10sp；值 22sp | **label 偏小 30%** |
| 指标文案 | `TODAY RUNS` | `RUNS` | 契约 WARN |
| 空态容器 | 平面 section，无卡片底 | 卡片式 `LinearLayout` + `bg_autotask_task_row` | **结构不一致** |
| 空态按钮 | 新建任务（主）/ 去模板包 | 浏览模板 / 新建任务（主） | **顺序和文案不一致** |
| 空态后的内容 | 隐藏 running/quick/inbox/recent/checks | 保留 running；quick/recent 在下方 | **状态机不一致** |
| livebar | ENGINE 运行中 / QUEUE 2 | ENGINE 已停止 / QUEUE 0 | fixture 不同，不是样式差异 |
| 底栏 | 4 项：工作台/任务/模板/工具 | 4 项：工作台/任务/模板/工具 | 数量一致；icon/label 需逐项核 |

结论：结构骨架接近，但**不是 1:1**。差异里有一部分是 fixture，有一部分是真实设计/实现差异；没有元数据就无法区分。

## 状态逐项审查

`84/84 可切换` 只证明 14 页 × 6 态都能切，不证明每态设计过。`home` 的实际情况：

| 状态 | 原型 | Android | 结论 |
|---|---|---|---|
| normal | 12 任务 / 18 次运行 fixture | 截图是 0 任务 | **不可比**；缺 fixture 注入 |
| empty | Hero + 指标归零 + 空态；隐藏 running/quick 等 | 空态卡显示；running 仍显示；quick/recent 仍渲染 | **部分**；需拍板 empty 是否保留 quick/running |
| loading | 全页共用 3 卡片骨架 | `renderLoading()` 无骨架；指标 unknown；running 仍显示 | **未设计**；两边不是同一 loading 模型 |
| error | 通用错误层，插在 anchor 后，隐藏后续内容 | 错误卡在 checks 之后（`fragment_workbench.xml:900`），running/empty 隐藏 | **层级错误**；错误应在首屏可见 |
| denied | 通用权限层，动作统一去 permissions | 通知 banner + 权限页 | **模型不同**；需定义 denied 是 banner 还是整页 |
| long | 所有页统一插 40 行 `SUCCESS` | `tasks48/tasks220/logs2000` 是列表 fixture | **原型 long 不真实**；不能作为长内容设计 |

`home` 原型自身也不是满分：

- 空态卡没有卡片容器，和 Android 的卡片式 `LinearLayout` 不一致。
- 空态按钮顺序与 Android 相反。
- Hero 描述 9.5px、指标 label 7px，低于 Android 正文 12sp / micro 10sp 的可读底线。
- 模拟状态栏、dev rail、livebar 假数据会污染截图；`dev=0` 已隐藏 rail，但状态栏仍是模拟的。
- `home/empty` 原先会隐藏 Hero 和指标，已修；这说明原型之前和自己的 `UI_SPEC` 冲突。

## 现在能证明 / 不能证明

能证明：

- 390/360/420 的 HTML 页面确实按该 CSS 宽度布局；有 `innerWidth` 断言。
- Android home 的 section 顺序、资源引用、语义色、icon-map、无硬编码色/字号符合契约。
- 3 个 40dp 按钮是真实触控问题。
- HTML empty 与 Android 0 任务 home 在同一画布下的结构差异，逐项可指认。

不能证明：

- 整页像素级 1:1；两边状态栏、文案、fixture 不同。
- 字号/间距/圆角/颜色在每个断点都一致；没有 token→像素的 paired measurement。
- 交互、可达性、fontScale 1.3/2.0、RTL、平板/折叠屏；没有证据。
- 14 页全部对齐；当前只做了 home 一页的契约样板。

## 下一步（按顺序）

1. **定义状态语义**：`screenState` 与 `dataFixture` 分开；先拍板 empty 是否保留 quick/running，error 是否置顶。写进 `home.contract.json`，再改实现。
2. **做同 fixture 的 paired capture**：HTML 和 Android 都注入 `0-tasks / 12-tasks / 48-tasks`，同 route/state/theme/viewport/fontScale，再谈视觉分数。
3. **先修 3 个 40dp 按钮**，再跑契约检查到 0 FAIL；然后扩到 `tasks` 页，不要直接铺 14 页。

## 未决

- 底栏 64dp/11sp 与 56dp/12sp 的口径冲突未拍板。
- 断点 412 与 420 未统一。
- `tokens.json` 明确 600dp 不换 tablet-only 导航；平板模型未确认。
- empty 状态下 running/quick 的保留策略未拍板。
- 原型 84/84 是否缩减为“适用状态矩阵”未落文件。
