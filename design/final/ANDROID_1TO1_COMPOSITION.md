# Android 1:1 构图契约（390×844 基准）

> 2026-12-02 · 用于 `AT-1TO1-001` 和后续 1:1 收口。
> 这份文件回答一个问题：**HTML 原型的 1:1，落到 Android 上到底以什么为准。**
> 结论：不是把 7px 抄成 7sp。Android 正文最低 12sp，照抄会把字缩到不可读。
> 1:1 以**同路由、同信息顺序、同组件解剖、同状态、同颜色角色、可控字阶差**为准；像素差只做辅助。

## 1. 基准视口与硬约束

| 项 | 基准 |
|---|---|
| 参考画布 | 390×844dp，fontScale=1.0，density 420 |
| 次基准 | 360×800dp、420×900dp |
| 横屏 | 844×390dp，页面必须能滚动，不裁切主操作 |
| 字号下限 | 正文 12sp；装饰性 micro 10sp；触控 48dp |
| 颜色 | 只用 `autotask_*` 语义色；禁止 `#RRGGBB` 硬编码 |
| 主题 | 亮/暗都必须过；截图必须标 theme |
| 数据 | 截图必须标数据夹具（0 / 1 / 12 任务，0 / 1 / 2000 日志） |
| 状态 | normal / empty / loading / error / denied / long；long 只要求列表页 |
| 证据 | 同 route + theme + viewport + fontScale + 数据夹具；缺一项不算 1:1 证据 |

## 2. 页面纵向顺序（390×844，首屏）

首屏顺序不可随意调换；超出 844 的内容进入滚动，不压缩字体。

| 页面 | 首屏顺序 |
|---|---|
| home | livebar → brand（主题切换+铃铛）→ hero → 4 指标 → 运行中 → 快速开始 → 待确认收件箱 → 最近运行 → 平台检查 → bottom nav |
| tasks | livebar → 标题/计数/管理/新建 → 搜索 → 4 筛选 → 计数 → 分组头 → 任务行 → 加载更多 → bottom nav |
| templates | livebar → 标题/导入 → 说明 banner → 4 筛选 → 包卡 1..3 → bottom nav |
| tools | livebar → 标题/说明 → 服务卡 → 6 工具网格 → 4 平台服务 → 设计资源 → 数据与运维 → 切换旧版 → bottom nav |
| detail | toolbar → 状态 hero → 操作行 → 指标 → 元数据 → 触发方式 → 执行流程 → 快照回放 → 最近运行 → 底部操作 |
| editor | toolbar → 摘要 → 真实树 → palette → 静态检查 → 保存/试运行 |
| inbox | toolbar → 统计 chips → 筛选 → 队列分组 → 任务行 → 撤销条 |
| logs | toolbar → 保留提示 → 筛选 → 日志行/空态 → 加载更多 |
| run | toolbar → 结果条 → 指标 → 7 步时间线 → 快照 → trace → 重试 |
| settings | toolbar → 外观 → 运行与服务 → 数据与记录 → 关于 |
| permissions | toolbar → 总状态 → 4 项检查 → 重新检查 |
| signal | toolbar → 状态 hero → endpoint → token → 最近信号 → 安全边界 |
| llm | toolbar → 状态 hero → Provider/模型 → 隐私边界 → Applet 用法 → 测试 |
| system | toolbar → 色板 → 字阶 → 间距 → 组件 → 动效 → 图标 → 对比度 |

## 3. 四个必须单独裁决的组件

### 3.1 4 指标卡

- 390/420：4×1，单行；360：仍 4×1，但标签必须短到不换行。
- 指标标签用 `micro` 10sp，tracking 0.04em（不是全局 0.08em），左右内边距 6dp。
- 指标值 22sp，不用 26sp；下方注释 10sp。
- 验收：360/390/420 下 `TODAY RUNS`（或批准后的短标签）不换行、不省略、不裁切。
- 如果 360 仍放不下：把标签改为 `RUNS`，不要缩小字号；语义放 contentDescription。

### 3.2 Livebar

- 390/420：4×1；360：4×1，允许 `ellipsize=end`，但禁止整段被父容器裁切。
- 四段等权 `layout_weight=1`，不要用 `Space weight=1` 把文本挤出去。
- 每段 `maxLines=1`、`ellipsize=end`、10sp mono、4dp 内边距。
- 验收：390dp 下四段全部可见；360dp 下最多省略末尾 1–2 字符，不能出现第五段或横向滚动。

### 3.3 Bottom nav

- 高度 56dp；图标 24dp；标签 12sp（Android 下限，不跟 HTML 8px 对齐）。
- 选中态用 `AutoTask` accent soft pill；不要用 Material 默认紫色。
- 验收：4 个标签在 360dp 下不换行；点击区 ≥48dp。

### 3.4 弹层

- 模板包详情、保留策略、任务更多、删除确认、Signal 测试统一走 `PlatformSheet`。
- 底部 sheet：顶部 32dp handle + 标题 + 内容 + 主/次按钮；圆角 24dp 顶部；scrim 55%。
- 禁止 `MaterialAlertDialogBuilder` 默认紫色按钮直接上屏。
- 验收：模板包详情必须是底部 sheet；删除确认可以居中但必须用 AutoTask 色，不得出现默认紫色。

## 4. 字阶映射

HTML px 只作为视觉比例参考；Android 用 token sp。页面标题、区块标题、正文、标签、micro 的角色必须一一对应，不按 px 硬抄。

| 角色 | Android | 允许误差 |
|---|---:|---|
| display | 30sp | 0 |
| h1 | 24sp | ±0 |
| h2 | 18sp | ±0 |
| h3 | 16sp | ±0 |
| body | 14sp | ±0 |
| bodySmall | 12sp | ±0 |
| label | 12sp | ±0 |
| micro | 10sp | 0；仅状态/时间戳/装饰 |
| mono | 12sp | 0 |

如果某页在 390dp 放不下：**改布局/改文案/改分组，不改字号下限**。

## 5. 状态与证据矩阵

每个页面至少四张：`normal / empty / loading / error`；权限相关页加 `denied`；列表页加 `long`。

- loading 必须有骨架或明确 loading 卡，不能空白背景。
- empty 必须保留页面身份（标题/hero/筛选），只把内容区换成空态；不能整页只剩一句话。
- error 必须给 retry 或返回路径。
- denied 必须说明缺哪个权限、影响什么、去哪里开。
- long 只要求 tasks/logs/inbox/templates；但必须有 48/220/2000 边界数据。

截图命名：

```
1to1/{route}-{state}-{theme}-{width}x{height}-{fixture}.png
```

示例：`1to1/home-normal-dark-390x844-12tasks.png`。

## 6. 10/10 验收口径

一页 10 分必须同时满足：

1. 14 页路由与首屏顺序一致；关键区块缺失 = 0。
2. 颜色 100% 语义 token；默认 Material 紫色 = 该项 0。
3. 360/390/420 无横向裁切；关键操作不被 bottom nav 遮挡。
4. normal/empty/loading/error 四态齐全；权限页 denied，列表页 long。
5. 弹层/下拉/展开与原型同解剖；至少模板 sheet、日志展开、详情展开三处。
6. 动效至少 page/tab/sheet/row/pulse 五类；reduced motion 全关。
7. 1:1 截图同 route/theme/viewport/fontScale/fixture；缺一项扣 1 分。
8. 无默认控件色、无硬编码 hex、无 summary-only 冒充编辑器。

**综合 10/10 要求：14 页全部 ≥10，且全链路 E2E 通过；任何一项未过，交付结论保持“不通过”。**

## 7. 不做的事

- 不把 7px 字缩成 7sp 去换像素对齐。
- 不用“功能截图”冒充 1:1 证据。
- 不在 `tasker-engine` 里改 UI 语义。
- 不用假数据、假运行、假截图过 Gate。
- 不在 1:1 未过时把 6.x 写成 10。
