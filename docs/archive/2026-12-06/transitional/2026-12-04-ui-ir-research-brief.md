# UI IR 研究任务书：HTML 原型到 Android 生产 UI 的可证明 1:1

- 日期：2026-12-04
- 仓库：当前仓库根（不写本机绝对路径）
- 读者：接手研究的外部 AI / 架构研究者
- 结论先行：**当前 HTML 原型是视觉演示稿，不是可生产规格；当前没有机器可证明的 1:1；通用“HTML → 任意项目”转换器不存在。**
- 仓库已有一个可执行的 home MVE：`tools/ui-ir/README.md`（HTML/Android 各自输出 UI IR v1，再 diff）。研究时请以它为起点，不要从零写 demo。
- 本文件是研究任务书，不是项目进度看板，也不是第二份 `TRUTH.md`。

---

## 0. 给你的任务

研究并回答一个问题：

> 如何把一份 HTML 高保真原型，稳定、可验证、可维护地转换成 AutoTask 这种既有 Android 生产工程的 UI，并让“布局、字号、间距、圆角、颜色、图标、状态、交互、可访问性”逐项可证明？

不要先写一个“HTML 转 Android”的 demo。先评估：**是否存在通用中间表示（UI IR）和适配器架构；如果有，最小可行实现是什么；如果没有，最接近的工程路径是什么。**

最终交付必须包含：

1. 对现有设计到代码工具/标准的调研结论；
2. 推荐架构（IR、生成器、适配器、验证器）；
3. 一个可执行的最小实验设计；
4. 对 AutoTask 的落地建议、风险和边界；
5. 明确说清哪些能力不能自动化。

---

## 1. 项目背景

AutoTask 是 Android 自动化平台。用户把重复点按定义成任务包，导入、触发、执行、回看运行证据。

当前 UI 改造的技术栈是：

- `AppCompat` + Material3 **Views**
- DataBinding / ViewBinding
- `ViewPager2` + Fragment
- `RecyclerView` + `ListAdapter/DiffUtil`
- `BottomSheetDialogFragment`
- 不做全量 Compose 迁移

设计资产在 `design/final/`：

- `autotask-ui-final-v2.html`：14 个路由的高保真原型，带亮暗、状态、宽度、横屏、DEV 面板
- `UI_SPEC.md`：逐页规格、状态、Android 映射
- `tokens.json`：语义色、字阶、间距、圆角、动效
- `ANDROID_1TO1_COMPOSITION.md`：390×844dp 构图契约、组件裁决、10/10 验收
- `icon-map.json` / `ICON_MAP.md`：48 个 symbol、39 个使用点
- `previews/`：14 页 × 亮/暗，600×960 预览
- `android/`：Material3 Views starter 资源，不是生产代码

生产代码在 `app/src/main/java/top/xjunz/tasker/ui/`，其中平台壳与页面在 `ui/platform/`、`ui/home/`。

---

## 2. 当前已验证事实

这些数字用于界定问题，不是本次研究的结论：

- 原型：14/14 路由；14 页 × 6 态 = **84/84 可切换**。
- 原型旧审计：约 **9.0/10**；状态覆盖 86%，截图证据 26%。
- app 侧 1:1：**51.3/100，0/14 页 10/10**（2026-12-02 旧审计基线，不是今天这版的精确值）。
- app 生产态证据：**13/84 normal**。
- `state_coverage=100` 是“原型可切”；`production_state_evidence=13/84` 才是“app 生产证据”。
- 当前 app 没有真实 E2E；`run` normal 仍缺。
- 当前对齐证据主要是人工审计 + 代表性截图；没有自动逐维度对比。

### 2.1 一个具体的证据断点

原型预览是 **600×960**，Android 基准是 **390×844dp**；两者不是同一画布。拿 600×960 的预览和 390dp 的手机截图直接比，天然不可能 1:1。

还有一个截图方法问题：Chrome headless 的 `--window-size=390,844` 实测按 `innerWidth=500` 布局，再裁成 390px。也就是说，旧的“390 截图”可能只是 500px 布局的裁切。2026-12-04 新增的 `tools/audit/capture-html-viewport.js` 用 CDP `Emulation.setDeviceMetricsOverride` 并断言 `innerWidth/innerHeight`，才拿到真实 390 视口。研究时必须以真实 CSS 视口为准。

另外，原型 `home/empty` 原先会把 Hero 和 4 指标一起隐藏；`UI_SPEC.md` 要求“Hero 下方显示空态、数字归零”。也就是说，**原型和自己的规格都不一致**。这类冲突必须先由契约裁决，不能直接拿去生成 Android。该问题已在 2026-12-04 修复（保留 Hero、指标归零、空态卡插在指标后），修复证据见 `docs/audit/2026-12-04-home-alignment-audit.md`。

### 2.2 另一个具体断点

原型 `PAGES` 里 14 页全部 `long: true`，`render()` 对所有页统一插入 40 行 `SUCCESS` 假数据；`skeleton()` 对所有页是同一个 3 卡片骨架；`empty/error/denied` 统一插入 `state-layer` 并隐藏 anchor 后的主内容。

这证明的是“状态能切”，不是“每页状态被设计过”。84/84 是覆盖数字，不是质量结论。

---

## 3. 为什么 HTML 不能直接转生产

HTML/CSS 描述的是浏览器里的绘制结果，不描述 app 的组件、数据、状态、导航和平台约束。

当前原型缺少五层可执行语义：

1. **组件语义**：全是 `div` + class，没有 `Page / Section / MetricRow / TaskRow / Sheet` 的组件边界、props、slots。
2. **数据契约**：文案硬编码，没有 fixture、字段映射、空值/异常/超长数据定义。
3. **状态机**：大量 `onclick="toast(...)"`，没有真实导航、提交、撤销、重试、返回栈、权限请求。
4. **响应式规则**：只有 frame 宽度 360/390/420；CSS `@media` 看浏览器窗口，不看 frame；没有 fontScale、insets、平板/折叠屏。
5. **平台语义**：RecyclerView 虚拟化、Fragment 返回栈、权限、生命周期、TalkBack、触控热区、系统栏，HTML 都没有对应物。

此外，原型字号大量是 5.5–10px；Android 正文最小 12sp。直接按 px 抄会生成不可读的 UI。**1:1 必须是角色映射，不是像素复制。**

---

## 4. 研究目标

### 4.1 必须回答

1. **是否存在通用 UI IR**，能同时描述 HTML、Android Views、Compose、Web？
2. 如果有，IR 的最小 schema 是什么？哪些字段必须机器可读？
3. HTML 如何提取成 IR，而不丢失组件边界、状态、交互和资源映射？
4. Android Views 如何从 IR 生成或校验？哪些部分必须手写？
5. 如何逐项验证布局、字号、间距、圆角、颜色、图标、状态、交互、可访问性？
6. 现有工具（Google Relay、Codia、Locofy、Anima、Builder.io、Figma Make、v0 等）各自能覆盖哪一层，不能覆盖哪一层？
7. 对 AutoTask 这种既有 Views 工程，最小可行路径是什么？
8. 维护成本、漂移风险、团队工作流怎么设计？

### 4.2 非目标

- 不研究“如何用 AI 直接生成一个看起来像的静态 App”。
- 不把厂商宣称的像素准确率当作项目验收。
- 不要求全量 Compose 迁移。
- 不修改 `tasker-engine`、`.xtsk` schema、风控阈值。
- 不把 HTML 里的示例数据写进生产路径。

---

## 5. 候选路线

### 路线 A：通用设计到代码工具

代表：Google Relay（Figma → Compose，Alpha）、Codia、Locofy、Anima、Builder.io、Figma Make、v0、UI2Code、FigmaForge。

需要评估：

- 输入是否只支持 Figma，还是支持 HTML/截图？
- 输出是 Web/React、Compose，还是可插入既有 Views 工程？
- 是否支持设计系统组件映射、内容参数、交互 handler？
- 是否支持状态、响应式、可访问性，还是只生成静态布局？
- 生成物是“起始代码”还是“可维护代码”？
- 是否绑定厂商运行时/组件库？

**已知边界：** Google Relay 是 Figma → Compose，且仍是 Alpha；AutoTask 是 Views 栈，不能直接套用。Codia 等能输出 Kotlin/Compose，但同样面向生成物，不是既有工程的 1:1 适配器。

### 路线 B：平台无关 UI IR + 目标项目 Adapter（建议重点研究）

核心思想：

```text
Authoring source (tokens + component catalog + page contracts + fixtures)
        ↓
   UI IR (platform-neutral)
        ↓
 ┌──────────────┬──────────────┬──────────────┐
 HTML renderer  Android Views  Compose adapter  Web/iOS adapter
```

IR 不是 HTML，也不是 Android XML。它描述：

```text
Page
  ├─ order[]
  ├─ sections[]
  │    ├─ component type
  │    ├─ props
  │    ├─ slots[]
  │    ├─ token refs
  │    ├─ states[]
  │    ├─ actions[]
  │    └─ responsive rules
  └─ fixtures[]
```

需要研究：

- IR 的 schema 能否覆盖 AutoTask 的 14 页和 6 态；
- HTML 提取器如何从现有原型生成 IR；
- Android Views adapter 如何生成骨架、如何绑定真实数据；
- 如何用截图 + 结构断言验证 IR 与目标实现；
- 如何避免 IR 变成第三份“真值”。

### 路线 C：原型只做参考，Android 按设计系统重建

- 不做自动转换；
- 以 `tokens.json` + `UI_SPEC.md` + `ANDROID_1TO1_COMPOSITION.md` 为源；
- 组件级重建；
- 用截图/结构断言证明 1:1。

优点：稳、可控、不会产生奇怪生成物。  
缺点：慢，HTML 与 app 仍可能漂移。

### 路线 D：低代码/应用构建器

FlutterFlow、Plasmic、Draftbit 等。需要评估是否锁定运行时、能否接现有任务引擎、是否支持 Views。

---

## 6. 建议的参考架构

### 6.1 单一真值

不要让 HTML、Android XML、`tokens.json` 三份手工同步。建议：

```text
design/final/tokens.json                  # 语义 token 源
design/final/contract/components.yaml     # 组件 anatomy/slots/variants
design/final/contract/pages/*.yaml        # 页面 order/states/responsive
design/final/contract/fixtures/*.json     # 数据夹具
design/final/contract/interactions.yaml   # 动作/状态转换
design/final/contract/a11y.yaml           # 可达性约束
```

用 Style Dictionary 或自写生成器产出：

- CSS variables（给 HTML）
- `colors_autotask.xml` / `dimens_autotask.xml` / `styles_autotask.xml`（给 Views）
- Kotlin token object（给代码）
- `ui-contract.json`（给验证器）

### 6.2 页面契约示例

```yaml
schema: autotask.ui-contract/v1
route: home
canvas: {w: 390, h: 844, unit: dp}
order: [livebar, brand, hero, metrics, running, quick, inbox, recent, checks]

components:
  metrics:
    type: MetricRow
    count: 4
    item: {label: micro, value: metricValue, minTouch: 48}

states:
  empty:
    keep: [livebar, brand, hero, metrics]
    set: {metrics.runs: "0"}
    insert_after: metrics
    component: EmptyState
    actions: [browse_templates, create_task]
    forbid: [hide:hero, hide:metrics]

responsive:
  w320: {metrics: 2x2, livebar: 2x2}
  w360: {metrics: 4x1, livebar: 4x1}
  w600: {contentMax: 600, cards: 2col, nav: bottom}
```

### 6.3 验证器

每个 route/state/viewport 生成一行 `alignment-report.json`：

```json
{
  "route": "home",
  "state": "empty",
  "viewport": {"w": 360, "h": 800, "fontScale": 1.0, "theme": "dark"},
  "structure": {"order": 9, "missing": 0, "extra": 0},
  "bounds": {"maxDeltaDp": 1.2},
  "type": {"roles": 8, "mismatch": 0},
  "color": {"tokens": 29, "hardcodedHex": 0},
  "icons": {"used": 4, "mapped": 4},
  "a11y": {"critical": 0, "minTouchDp": 48},
  "screenshot": {"diff": 0.011}
}
```

验证分三层：

1. **结构**：DOM/View 树的顺序、数量、可见性；
2. **视觉**：bounds、字号、间距、圆角、颜色、图标；
3. **行为**：状态转换、返回栈、动效、可访问性。

像素 diff 只是其中一项，且必须先归一化到同一 dp 画布。

### 6.4 分辨率验证

不是每个宽度截一张图，而是检查不变量：

- 根节点不超出屏幕；
- 关键操作不被 bottom nav 遮挡；
- 可点击节点 ≥48dp；
- 正文 ≥12sp；
- 只有滚动容器可以纵向溢出；
- fontScale 1.0/1.3/2.0 下主操作不截断；
- 横屏可滚动，不裁切。

---

## 7. 最小可行实验（MVE）

不要一上来做 14 页。先做 **home × empty × 360/390/420** 一条 vertical slice。

### 7.1 输入

- `design/final/autotask-ui-final-v2.html?screen=home&state=empty&theme=dark&w=360&dev=0`
- `design/final/UI_SPEC.md` §4.1
- `design/final/tokens.json`
- `app/src/main/res/layout/fragment_workbench.xml`
- `app/src/main/java/top/xjunz/tasker/ui/home/PlatformWorkbenchSection.kt`

### 7.2 输出

1. `home.contract.json`：order、components、states、responsive；
2. HTML 提取结果：DOM 树、bounds、文字、颜色、字号、图标；
3. Android 实现或修复：保持 Hero、指标归零、空态插在 metrics 后；
4. `alignment-report.json`：8 个维度的 PASS/FAIL；
5. 三张 390×844/360×800/420×900 截图 + 元数据；
6. 一份“哪些能自动、哪些必须手写”的结论。

### 7.3 通过标准

- 结构顺序 100%；
- 关键 bounds 偏差 ≤1–2dp；
- 字号角色 100%；
- 0 硬编码 hex；
- 图标 100% 映射；
- 48dp 触控 + 12sp 正文；
- 空态不隐藏 Hero/指标；
- 截图 diff 在阈值内；
- 所有证据带 route/state/theme/viewport/fontScale/fixture。

如果这一页过不了，不要扩到 14 页。

---

## 8. 对研究 AI 的交付要求

请按以下格式输出，不要只写泛泛的行业综述：

1. **结论**：是否存在通用方案；推荐 A/B/C/D 哪条路线；为什么。
2. **工具矩阵**：工具/标准、输入、输出、可插入既有 Views 工程、状态/交互/响应式/可达、限制。
3. **IR schema 草案**：字段、类型、最小示例。
4. **转换管线**：HTML → IR → Android 的具体步骤、需要的脚本、人工介入点。
5. **验证方案**：每个维度怎么测、用什么命令、失败阈值。
6. **MVE 计划**：一页、一态、三宽度的具体任务清单。
7. **不能自动化的部分**：明确列出。
8. **风险**：厂商锁定、维护成本、漂移、可访问性、性能。
9. **对 AutoTask 的建议**：先做什么、不做什么、需要谁拍板。

---

## 9. 参考资产

| 资产 | 用途 |
|---|---|
| `design/final/autotask-ui-final-v2.html` | 当前原型；14 路由、6 态、360/390/420、横屏 |
| `design/final/UI_SPEC.md` | 逐页规格与 Android 映射 |
| `design/final/tokens.json` | 29 个语义色、字阶、间距、圆角、动效 |
| `design/final/ANDROID_1TO1_COMPOSITION.md` | 390×844dp 构图、四组件裁决、10/10 验收 |
| `design/final/UI_STATE_MATRIX.md` | 状态矩阵与原型/app 差异 |
| `design/final/icon-map.json` | 48 symbols / 39 使用点 |
| `workflow/ui-1to1-closeout.yaml` | 现有 22 条 1:1 收口任务图 |
| `docs/audit/2026-12-02-prototype-1to1-audit.md` | 旧逐页审计基线 |
| `app/src/main/res/layout/fragment_workbench.xml` | 当前 home 生产布局 |
| `app/src/main/java/top/xjunz/tasker/ui/home/PlatformWorkbenchSection.kt` | 当前 home 逻辑 |
| `workflow/ui/screenshot-regression.ps1` | 现有目录级截图 diff（只比尺寸/像素，不带元数据） |

---

## 10. 红线

- 不把厂商“97% 准确率”当成 AutoTask 的验收证据。
- 不把 HTML 预览图和 Android 截图直接逐像素比较；先归一化到同一 dp 画布。
- 不把 `84/84` 可切换说成 `84/84` 已设计/已验证。
- 不生成一个独立静态 App 冒充“接入生产”。
- 不在 UI 任务里改 `tasker-engine` 或 `.xtsk` schema。
- 不删除现有证据；新证据只增不改。

---

## 11. 一句话

**问题不是“有没有 HTML 转 Android 的工具”，而是“有没有一套 UI IR + 目标项目 adapter + 机器验收，让设计意图在生产工程里可证明地成立”。先研究这个，再谈工具选型。**
