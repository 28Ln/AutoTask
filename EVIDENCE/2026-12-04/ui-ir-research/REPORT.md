# UI IR 研究：HTML 原型到 Android 生产 UI 的可证明 1:1

- 研究输入：`docs/audit/2026-12-04-ui-ir-research-brief.md`
- 研究对象：AutoTask V2.0-Core，14 页、6 态、390×844 基准、Android Views（XML + Fragment）
- 日期：2026-12-04
- 性质：研究结论，不是实施计划；不改业务代码，不新增第二真值。

## 0. 结论

### 0.1 一句话

不存在能直接买来、把 HTML 原型转成 AutoTask 现有 Views 生产 UI、并证明 1:1 的通用方案；存在可组合的“半成品标准”。建议走 **B-lite：合同优先的 IR + 手工 Views + 自动对账**，把 IR 当验收契约，而不是代码生成器。

### 0.2 五个判断

1. **通用 IR 只在 token 层有标准**（W3C DTCG 2025.10），组件层有事实标准（Figma Code Connect），布局与行为层没有跨端标准。
2. **商业工具的主战场是 Figma→React/Compose，不是 HTML→Views**。Relay 仍是 Alpha 且只出 Compose；Codia、Locofy、Builder、UI2Code 都不生成现有 Views 工程可维护的 XML；公开资料显示 DhiWise 已暂停 Android/iOS 的 Figma 转换。
3. **2026-05 Google 宣布 Compose First**，Views、Fragment、RecyclerView、ViewPager 进入维护模式，Material Views 1.14 是最后一版。为 Views 做深度 codegen 的长期 ROI 会持续下降。
4. **1:1 只能定义成“契约等价”**：语义节点、顺序、边界、字号角色、颜色/圆角 token、图标、状态集合、触达尺寸、关键交互全部在容差内；像素 diff 只做回归诊断，不能单独做验收。
5. **MVE 只做 home×empty×360/390/420**，加一个 `normal + 0 tasks @390` 对照；先让核心维度 0 FAIL，再谈扩页。

### 0.3 推荐路线

- **现在：B-lite**（合同 + 标注抽取 + Android 探针 + 自动对账）。
- **执行纪律：C**（UI 仍由人修，但每次修都有证据）。
- **不选 A**：通用转换器没有可用的 Views 产品，硬做会得到一个比手写更难维护的生成器。
- **不选 D**：A2UI 是运行时 agent UI 协议，不是设计稿交付格式，也没有 Views renderer。
- **E 作为后续加速器**：Figma MCP / Android Studio 的“Match UI to Target Image”只对 Compose 有价值；而且必须先有 B 的 oracle，否则只是让模型猜。

### 0.4 需要拍板的事

| 决策 | 选项 | 建议 | 谁拍板 |
|---|---|---|---|
| empty 的语义 | A. `normal + 0 tasks` 仍是 normal；B. 独立 empty，保留 Quick start、隐藏 Recent、指标归零 | B。否则 6 态里的 empty 没有独立验收对象 | 设计 owner + 产品 |
| 1:1 的定义 | A. 像素级；B. 契约等价 + 像素诊断 | B。像素跨平台永远不可能为 0，字体渲染不同 | 产品 + Android owner + QA |
| Views / Compose | A. 继续只做 Views；B. 新 UI 转 Compose，旧页只修不扩 | B。Views 已进入维护模式，新工具只对 Compose 出 | 技术 owner |
| 自动化边界 | A. 生成布局；B. 只生成 token、契约骨架、fixture、报告 | B。生成布局会引入不可归因的错误 | Android owner + QA |

## 1. 通用 UI IR 到底存不存在

### 1.1 把 IR 拆成四层

| 层 | 需要描述什么 | 现有标准/事实标准 | 成熟度 |
|---|---|---|---|
| L1 token | 颜色、字号、行高、间距、圆角、阴影、动效 | W3C DTCG 2025.10；Style Dictionary；Figma Variables | 成熟，可跨端生成 |
| L2 component | 组件名、anatomy、slots、variants、状态 | Figma Code Connect；A2UI catalog；各设计系统自己的 schema | 半标准，绑定生态 |
| L3 layout | 盒模型、约束、换行、滚动、insets、层级 | 无跨端标准；CSS/Android/Compose 三套引擎；研究用 layout tree/DSL | 不成熟 |
| L4 behavior | 状态机、数据绑定、导航、权限、动效 | 无标准；A2UI 有 action/catalog，但绑定运行时 agent | 不成熟 |

**结论：通用 IR 存在，但只在 L1 是标准；L2 是事实标准；L3/L4 必须项目内定义。**

### 1.2 证据

- **DTCG 2025.10** 是设计 token 格式的第一个稳定版（2025-10-28），vendor-neutral，工具可以导入/导出；Style Dictionary v4 已一等支持，v5 对 2025.10 是部分支持。它解决的是“值”的统一，不解决“布局”和“行为”。<https://www.w3.org/community/design-tokens/2025/10/28/design-tokens-specification-reaches-first-stable-version/>
- **Figma Code Connect** 把 Figma 组件连接到代码片段，支持 React/React Native、HTML/Web Components/Angular/Vue、SwiftUI、Jetpack Compose；**不支持 Android Views XML**。它是“组件映射”，不是“页面生成”。<https://developers.figma.com/docs/code-connect/>
- **A2UI** 是开放的声明式 JSON 协议：catalog 定义允许的组件，surface 表示 agent 控制的 UI 片段；Compose renderer 已到 `1.0.0-alpha03`（2026-12-02），原生 Material 3，不执行任意代码。但它面向“agent 运行时生成 UI”，没有 HTML importer，也没有 Views renderer。它是目前最接近“通用 UI IR”的东西，但不是设计交付标准。<https://developer.android.com/develop/ui/compose/a2ui>
- **FigmaBench**（EMNLP 2026 Findings）用 1,234 个真实 Figma 样本，提出 VCS/SLA/TSF/RQS 四个指标，并发现“保真度-响应式悖论”：视觉还原越好的模型，越容易直接抄绝对坐标，生成不能响应式的代码。这直接说明：**IR 不能是坐标快照，必须是约束和语义**。<https://aclanthology.org/2026.findings-emnlp.2342/>
- **LayoutCoder**（ISSTA 2025）等研究系统各自造 UI layout tree / DSL，而不是复用某个通用标准；这从反面证明没有可复用的跨端布局 IR。<https://dl.acm.org/doi/10.1145/3728925>

### 1.3 为什么没有

- **渲染模型不同**：CSS 盒模型/浏览器排版 vs Android View 的 measure/layout vs Compose 的 modifier/measure policy。三者对“宽高、换行、权重、滚动”的语义不一样。
- **文本度量不同**：字体、字重、行高、字距、断行算法、系统字体缩放。同一个 `14px` 在 HTML 和 Android 上不是同一个视觉宽度。
- **组件语义不同**：HTML 的 `div` 没有组件边界；Android 有 View/ViewGroup/Material 组件；Compose 有 slot API。把 DOM 直接映射成 View，会得到一堵没有语义的墙。
- **状态所有权不同**：HTML 原型的 state 是演示脚本；生产 UI 的 state 在 ViewModel、Service、数据库、权限和生命周期里。HTML 里看不出“失败后重试是否保留输入”。
- **因此**：通用 IR 要么退化成 token/组件映射，要么变成一个新的跨端框架。A2UI 走的是后者，但它是运行时协议，不是设计稿转换器。

### 1.4 对 AutoTask 的含义

AutoTask 需要的不是“通用 IR”，而是**项目 IR**：

- token 用 DTCG 表达；
- 组件用一份 `component catalog` 表达（HTML 选择器、Android 类/布局/id、图标、最小触达、a11y role）；
- 页面用 `page contract` 表达（顺序、状态、响应式、断言）；
- 观测（HTML/Android 的实测）只做证据，不做真值。

这三件套足以证明 1:1，也足以让工具替换，而不会把项目锁死在某家产品里。

## 2. 路线对比 A–E

| 路线 | 做法 | 能进现有 Views | 可证明性 | 维护成本 | 结论 |
|---|---|---|---|---|---|
| A 通用 IR 转换器 | HTML/Figma→IR→Android | 理论上；现实中没有产品 | 弱：生成器不解释差异 | 高：要维护生成器和模板 | 放弃 |
| B 合同 IR + 生成 | tokens/contracts/observations/assertions | 能，生成只限 token/骨架/测试 | 强：每个断言可归因 | 中：4 个脚本 + 1 个探针 | **推荐 B-lite** |
| C 人工对齐 + 截图 diff | 人改 UI，截图对比 | 能 | 弱：像素 diff 不能解释原因 | 低 | 作为执行纪律 |
| D A2UI/声明式协议 | JSON + catalog + renderer | 不能直接；需要 Compose interop | 中：运行时状态可验，静态设计不可验 | 高：要接 agent/runtime | 不作为当前路径 |
| E Agent/MCP 修复 | Figma MCP / Match UI to Target Image | Compose 可以，Views 不行 | 弱：没有 oracle 时只是猜 | 中 | B 之后再评估 |

### 2.1 为什么是 B-lite，不是 B-full

B-full 是“HTML→IR→Android 布局生成器”。它要解决：

- 组件边界识别；
- 布局约束求解；
- RecyclerView/ViewType/Adapter；
- 状态机与数据绑定；
- 导航、权限、生命周期；
- 字体/insets/密度；
- 可访问性。

这已经是一个框架，不是脚本。AutoTask 只有 14 页，且 Views 已进入维护模式，做 B-full 的投入产出不成立。

B-lite 只做四件事：

1. 把 token、组件、页面、状态、断言变成机器可读；
2. 把 HTML 和 Android 的实测变成结构化观测；
3. 用同一套 ID 对账；
4. 把差异归因到“契约/HTML/Android”三者之一。

**生成只限**：token 资源、契约骨架、fixture、测试脚手架、报告。**不生成**：业务布局、Adapter、状态机、导航。

### 2.2 为什么 C 不够

C 的问题是“只能看见差异，不能解释差异”。同一个 3dp 偏差，可能是 token 错、字体错、inset 错、布局权重错。截图 diff 不告诉你该改哪。更严重的是，14 页×6 态会产生大量截图，人会疲劳，最后变成“看起来差不多就过”。

C 仍然必要：它是修复动作的执行方式。B 只是把 C 从“肉眼找茬”变成“按报告修”。

## 3. 工具/标准矩阵

| 工具/标准 | 输入 | 输出 | 能进现有 Views | 状态/交互/响应式/a11y | 主要限制 |
|---|---|---|---|---|---|
| Google Relay | Figma UI package | Jetpack Compose | 否 | 布局/样式/部分交互；状态需手写；a11y 不保证 | Alpha；只出 Compose；设计系统映射仍是实验性 |
| Figma Code Connect | Figma 组件 + 代码仓库 | 组件代码片段映射 | 否（无 Views 集成） | 不生成状态/响应式/a11y | 手工映射；是文档/上下文，不是页面生成 |
| Figma MCP Server | Figma 文件/选中 frame | 代码/设计上下文；可 `html_to_figma` | 否 | 取决于客户端；无 Views 目标 | 输出默认 React+Tailwind；agent 非确定性 |
| Figma Make | prompt/Figma | 可交互原型/代码层 | 否 | 原型级交互 | 原型不是生产代码；返工高 |
| Codia | Figma/截图/PDF/PSD | 结构化设计 → Compose/Kotlin/Java/React/Flutter | 否（无 Views XML） | 生成静态结构；状态/响应式/a11y 要手补 | 绿地生成；需替换 token；官方也建议不要直接上生产 |
| Locofy | Figma/Penpot | React/RN/Flutter/Compose/SwiftUI | 否 | 交互可配；状态不完整；a11y 不保证 | 绿地生成；不接现有 style/theme/id |
| Anima | Figma | React/HTML | 否 | Web 交互 | 只适合 Web；生产返工高 |
| Builder.io | Figma | React/Vue/Svelte/Angular/RN/Flutter/SwiftUI/Compose（beta） | 否 | 组件映射；状态/响应式部分 | 绿地生成；有 runtime/Fusion 绑定 |
| v0 | prompt/截图 | React/shadcn | 否 | 前端交互 | 无 Figma 原生；无 Android |
| UI2Code | 截图/Figma | React/Vue/Next/HTML/Flutter/SwiftUI/Compose | 否（没有 XML/Views） | 图像生成；状态/响应式/a11y 要检查 | 绿地生成；间距/层级需人工校对 |
| DhiWise | Figma | Flutter/React/HTML 等 | 否 | 不适用 | 公开资料显示 Android/iOS 的 Figma 转换已暂停；重心转向 Flutter/React/HTML |
| A2UI | agent JSON | Compose/Flutter/Lit/Angular 等 renderer | 否（需 Compose interop） | 运行时状态/交互强；静态设计交付弱 | 协议 alpha；无 HTML/Views；绑定 agent runtime |
| DTCG + Style Dictionary | token JSON | Android XML/Compose/CSS/iOS | 是（只出 token） | 不涉及状态/交互 | 只解决值，不解决布局 |
| Paparazzi / Roborazzi / Shot | Android 布局/Composable | PNG + 结构 | 是（Paparazzi/Roborazzi 支持 Views） | 截图/回归；不生成 | LayoutLib/Robolectric 与真机有差异；不替代真机 |
| Layout Inspector / UIAutomator / Accessibility Scanner | 运行中的 App | 视图树/截图/无障碍报告 | 是 | 检查，不生成 | Layout Inspector 已进入维护模式；UIAutomator dump 不含字号/颜色 |

**读法：**

- 只有 UI2Code 的“Android”目标看起来接近，但它只到 Jetpack Compose，且是 image-based 绿地生成；没有工具能往 `fragment_workbench.xml` 的现有 style/theme/id 里“插入”。
- 工具矩阵的结论不是“都不好用”，而是“**都不是为 HTML→现有 Views 这个约束设计的**”。
- Relay 的“pixel-perfect”是官方对 Compose 的描述，不是对 Views 的承诺；且它仍是 Alpha。

### 3.1 最接近的替代是什么

| 目标 | 最接近的组合 | 还差什么 |
|---|---|---|
| 现有 Views 工程 | Figma Code Connect（组件映射）+ 人工 XML + Paparazzi/Roborazzi 验证 | Code Connect 不生成 XML；组件映射要手工建；状态/交互仍手写 |
| 新 Compose 页面 | Relay / Figma MCP / Code Connect + Compose + Paparazzi | Relay Alpha；设计系统映射实验性；状态/导航仍手写 |
| HTML 原型输入 | `html_to_figma` → Figma → Relay/Code Connect | 两次有损转换；HTML 的组件边界/状态语义会丢；只适合重建设计稿，不适合证明 1:1 |

**关键限制：所有主流工具的第一输入都是 Figma 或截图，不是 HTML。** AutoTask 的原型是 HTML；如果走工具路线，先要 HTML→Figma，再 Figma→Code，中间会丢掉组件边界、状态和响应式规则。对“可证明 1:1”来说，这是两次不可归因的转换，不如直接从 HTML 抽取观测、和 Android 对账。

## 4. IR schema 草案

> 文件：`EVIDENCE/2026-12-04/ui-ir-research/ui-ir.schema.json`
> 最小示例：`EVIDENCE/2026-12-04/ui-ir-research/home-empty.ui-ir.json`

### 4.1 设计原则

1. **IR 是 contract，不是 scene graph**。它描述“必须为真”，不描述“怎么画”。
2. **一页一文件**；节点 ID 稳定；所有视觉值引用 token，禁止字面量。
3. **三件套分离**：tokens（值）、catalog（词汇）、page contract（句子）。
4. **观测不是 IR**。observations 是可重生成的证据；IR 由 contract 编译，不手写。
5. **没有断言的节点不算契约**。节点存在但不可验，等于没定义。
6. **约束优先于坐标**。记录顺序、gap 范围、锚点、min/max，而不是绝对 x/y；否则会复现 FigmaBench 的 metadata trap（抄坐标→不响应式）。

### 4.2 字段表

**顶层**

| 字段 | 类型 | 必填 | 含义 |
|---|---|---|---|
| `schema` | const `autotask.ui-ir/v1` | 是 | 版本 |
| `route` | enum | 是 | 14 页之一 |
| `title` | string | 否 | 人读标题 |
| `canvas` | object | 是 | 宽/高/density/fontScale/theme/insets |
| `stateModel` | object | 是 | `screenState` + `fixture` + `params` |
| `source` | object | 是 | prototype/screen/uiSpec/tokens/contract |
| `tree` | node | 是 | 语义树根 |
| `states` | stateRule[] | 是 | 状态规则 |
| `responsive` | object | 是 | widths/breakpoints/invariants |
| `a11y` | object | 是 | minTouch/bodyMin/contrast/focusOrder |
| `assertions` | assertion[] | 是 | 机器可检查的断言 |
| `evidence` | object | 否 | 证据路径/说明 |

**node**

| 字段 | 类型 | 必填 | 含义 |
|---|---|---|---|
| `id` | nodeId | 是 | 稳定 ID，如 `home.top_bar` |
| `component` | string | 是 | 组件名，如 `BrandBar` |
| `role` | enum | 是 | page/header/section/row/card/text/icon/action/list/listItem/sheet/banner/nav/empty/metric/chip/input |
| `props` | object | 否 | 数据/文案/变体 |
| `tokens` | map<tokenRef> | 否 | 颜色/字号/间距/圆角引用 |
| `html` | object | 否 | `selector` + `dataUiId` |
| `android` | object | 否 | `status`（bound/missing/manual）+ layout/id/class |
| `a11y` | object | 否 | role/label/description/minTouchDp/order |
| `states` | nodeState[] | 否 | 该节点在各状态下的 keep/show/hide/forbid |
| `actions` | action[] | 否 | click/longClick/swipe/back/system |
| `children` | node[] | 否 | 子节点 |

**stateRule**

| 字段 | 类型 | 必填 | 含义 |
|---|---|---|---|
| `id` | string | 是 | 状态规则 ID |
| `when` | object | 是 | `screenState` + 可选 `fixture`/`params` |
| `apply` | array | 是 | `{target, visibility, reason}` |

**assertion**

| 字段 | 类型 | 必填 | 含义 |
|---|---|---|---|
| `id` | string | 是 | 断言 ID |
| `kind` | enum | 是 | order/bounds/gap/typeRole/colorToken/radiusToken/icon/minTouch/state/responsive/a11y/text/custom |
| `target` | string | 是 | 节点 ID、逗号列表或通配符 |
| `expected` | any | 否 | 期望值/对象 |
| `tolerance` | object | 否 | dp/sp/deltaE/pct |
| `severity` | enum | 是 | fail/warn/info |

### 4.3 最小示例（节选）

```json
{
  "schema": "autotask.ui-ir/v1",
  "route": "home",
  "canvas": { "widthDp": 390, "heightDp": 844, "densityDpi": 420, "fontScale": 1.0, "theme": "dark", "insets": { "topDp": 0, "bottomDp": 0 } },
  "stateModel": { "screenState": "empty", "fixture": "home-empty", "params": { "runs": 0, "failedRuns": 0 } },
  "tree": {
    "id": "home",
    "component": "Page",
    "role": "page",
    "children": [
      {
        "id": "home.notice",
        "component": "NoticeBanner",
        "role": "banner",
        "tokens": { "background": "color.surface_2", "text": "color.text_2" },
        "html": { "selector": "[data-ui-id='home.notice']", "dataUiId": "home.notice" },
        "android": { "status": "bound", "layout": "fragment_workbench.xml", "id": "workbench_notification_banner" },
        "states": [{ "state": "empty", "visibility": "hide", "reason": "failedRuns=0" }]
      }
    ]
  },
  "states": [
    {
      "id": "empty",
      "when": { "screenState": "empty", "fixture": "home-empty" },
      "apply": [
        { "target": "home.notice", "visibility": "hide", "reason": "failedRuns=0" },
        { "target": "home.recent.list", "visibility": "hide", "reason": "0 条记录" },
        { "target": "home.recent.empty", "visibility": "show", "reason": "0 条记录" }
      ]
    }
  ],
  "assertions": [
    { "id": "order_main", "kind": "order", "target": "home.top_bar,home.heading,home.metrics,home.quick_start,home.recent,home.bottom_nav", "expected": ["home.top_bar", "home.heading", "home.metrics", "home.quick_start", "home.recent", "home.bottom_nav"], "severity": "fail" },
    { "id": "touch_actions", "kind": "minTouch", "target": "home.top_bar,home.quick_start,home.bottom_nav", "expected": 48, "tolerance": { "dp": 0 }, "severity": "fail" }
  ]
}
```

完整示例包含 10 个节点、2 条状态规则、9 条断言，已做结构自检（节点 ID 唯一、状态/断言目标存在）。

### 4.4 为什么不是 A2UI

A2UI 值得借两个概念：**catalog**（允许什么组件）和 **surface**（页面级容器）。但它不适合做 AutoTask 的 IR：

- A2UI 的 catalog 是“运行时组件实现”，不是“设计系统契约”；
- 没有 HTML importer，无法从原型抽取；
- 没有 Android Views renderer，只有 Compose；
- 它的状态是 agent 驱动的，不是“设计稿的 6 个状态”；
- 它是 alpha 协议（Compose renderer 1.0.0-alpha03），不适合作为生产交付的唯一真值。

### 4.5 与现有 contract 的关系

- 现有 `design/final/contract/home.contract.json` 已经是 page contract 的雏形：order、states、responsive、forbidden 都有。
- v1 只补齐四件事：**node 树、token 引用、android binding、断言类型**。
- 不新建第二真值：`tokens.json` 仍是 token 源；`UI_SPEC.md` 仍是文字规范；contract 是机器可读投影；IR 是 contract 的编译产物。
- 迁移时保留 `home.contract.json`，新增 `pages/home.ui-ir.json`，用 `source.contract` 关联；不复制整篇规范。

## 5. 转换管线

### 5.1 全景

```text
tokens.json + UI_SPEC + component catalog + fixtures
        │
        ├─ compile ──────────────→ pages/*.ui-ir.json（契约）
        │
HTML 原型（data-ui-id 标注）──extract──→ observations/html/*.json + PNG
        │
Android Views（fixture 注入）──probe────→ observations/android/*.json + PNG
        │
        └──────────── compare ───────────→ alignment-report.json + Markdown
```

### 5.2 每一步

**Step 0：冻结基线**

- `git status`、`check_core.py`、现有 contract checker、现有截图和 audit 全部落盘。
- 目的：后面每个 FAIL 都能追到“改前/改后”，而不是“感觉”。

**Step 1：给 HTML 做非视觉标注（必须手工）**

在原型上增加：

- `data-ui-id="home.top_bar"`：稳定节点 ID；
- `data-component="BrandBar"`：组件名；
- `data-variant` / `data-state`：变体/状态；
- `data-action="open_signal"`：交互；
- `data-type-role="h1"`：字号角色；
- `data-icon="i-signal"`：图标。

再加 `?embed=1`：隐藏模拟状态栏、设备边框、开发导航，只留页面内容。

为什么必须手工：DOM 里没有组件边界；自动按 div 层级聚类会把 wrapper 当成组件。标注不改变视觉，但让抽取从“猜”变成“读”。

**Step 2：抽取 HTML 观测**

- 用 Playwright/CDP 遍历 `[data-ui-id]`。
- 记录：`getBoundingClientRect()`（CSS px）、`getComputedStyle()`（font-size/line-height/color/background/border-radius/padding/gap）、文本、可见性、`<use href>` 图标、滚动偏移。
- CSS px → dp：当 CSS viewport 与 Android 的 dp 宽度一致时按 1:1 映射；360/390/420 各自对齐，不用截图缩放反推。记录 `devicePixelRatio`。
- 输出：`observations/html/home-empty-390.json` + PNG。
- 重要：观测不是真值；它只回答“原型在 390 宽时是什么样”。

**Step 3：编译 IR**

- 合并 contract + tokens + catalog。
- 解析 token 引用，校验 schema。
- 每个 required 节点必须有 `html.selector` 和 `android.status`（bound/manual/missing）。
- 失败条件：token 缺失、ID 重复、状态目标不存在、断言目标不存在、`missing` 没有 reason。

**Step 4：Android 探针**

新增 debug-only 的 `UiProbe`（instrumentation 或 Paparazzi JVM test）：

- 从 root view 遍历，按 `android:id` / `tag` 映射到 IR 节点；
- 记录：bounds（dp）、padding、`getTextSize()`（px→sp）、`getCurrentTextColor()`、背景色、圆角（`MaterialCardView.getRadius()` / `GradientDrawable.getCornerRadius()`）、可见性、clickable、contentDescription、icon tag、ellipsis；
- fixture 注入：`normal/empty/loading/error/denied/long`，用 debug intent extra 或 `UiFixture`，不碰生产数据；
- 截图两条路：
  - Paparazzi：JVM、LayoutLib、快、可跑 360/390/420；
  - 真机 `adb exec-out screencap -p`：真 insets、真字体、真 density。
- 输出：`observations/android/home-empty-390.json` + PNG + metadata（wm size/density/font_scale/theme/locale/scrollY）。

为什么两条路都要：Paparazzi 适合日常回归；真机是最终证据。只信 Paparazzi 会在 insets/字体上翻车；只信真机则太慢、太不稳。

**Step 5：对账**

- 按 node ID join HTML/Android 观测。
- 逐维度计算：结构、边界、间距、字号角色、颜色、圆角、图标、状态、触达、响应式、a11y、像素回归。
- 输出 `alignment-report.json` + Markdown：每个节点一行，PASS/WARN/FAIL，附期望/实测/差值。
- 归因规则：
  - contract vs HTML：contract 赢，除非设计在同一 PR 改 contract；
  - contract vs Android：contract 赢，Android 修；
  - HTML vs Android：两个都记录，不取平均；
  - 观测不可读：标 N/A + reason，不猜。

**Step 6：门禁与人工复核**

- 静态：`check-ui-contract.js`（现有）。
- 运行时：`compare-ui-ir.js`（新增）。
- 人工只看 FAIL/WARN 和 `manual/missing` 映射；不再靠肉眼翻几十张图。

### 5.3 生成 vs 手写

| 类别 | 内容 | 谁做 |
|---|---|---|
| 生成 | token → `colors/dimens/type` XML；token 文档；契约 schema 校验；fixture 骨架；对账报告；截图 diff | 脚本 |
| 手写 | layout XML；自定义 View；RecyclerView Adapter/ViewHolder；ViewModel/状态机；导航/返回栈；Sheet/Dialog；权限；动效；contentDescription/焦点顺序；文案 | Android + 设计 |

**边界：自动化只做“测量和管道”，不做“构图和语义”。**

### 5.4 需要的脚本

| 脚本 | 输入 | 输出 | 状态 |
|---|---|---|---|
| `tools/audit/extract-html-ir.js` | HTML URL + contract | `observations/html/*.json` | 新增 |
| `tools/audit/compile-ui-ir.js` | tokens + contract + catalog | `pages/*.ui-ir.json` | 新增（可并入 extractor） |
| `app/src/androidTest/.../UiProbe.kt` | fixture + IR | `observations/android/*.json` | 新增 |
| `tools/audit/compare-ui-ir.js` | 两份 observations + contract | `alignment-report.json/.md` | 新增 |
| `tools/audit/capture-html-viewport.js` | URL + width/height | PNG | 已有 |
| `tools/audit/check-ui-contract.js` | contract | 静态检查报告 | 已有 |
| `tools/audit/check-contrast.js` | colors XML | 对比度 CSV | 已有 |

**必须手工的介入点**：标注、组件映射、fixture 设计、empty 语义、动态列表边界、图标映射、字号角色、a11y 标签/顺序。

## 6. 验证方案

### 6.1 维度与阈值

| 维度 | 测什么 | HTML 侧 | Android 侧 | 阈值 | 失败处理 |
|---|---|---|---|---|---|
| D1 结构顺序 | 节点 ID/顺序 | `[data-ui-id]` 序列 | view tree 映射序列 | 100%，0 缺/0 多 | FAIL |
| D2 边界 | x/y/w/h（dp） | rect | bounds | ±1dp PASS；±2 WARN；>2 FAIL | 按节点 |
| D3 间距 | 兄弟 gap | rect 差 | bounds 差 | 95% 节点 ≤1dp | FAIL |
| D4 字号角色 | type role | `data-type-role` | `getTextSize()`（px→sp）→ role | 角色 exact；body ≥12sp | FAIL |
| D5 颜色 | token | computed color/bg | getCurrentTextColor/bg | token exact；ΔE00 ≤2；0 字面 hex | FAIL |
| D6 圆角 | radius token | border-radius | getRadius/GradientDrawable | token exact | FAIL（无背景可 N/A） |
| D7 图标 | symbol/drawable | `<use href>` | tag + icon-map | 100% 映射 | FAIL |
| D8 状态 | keep/show/hide/forbid | display/visibility | view visibility | 100% | FAIL |
| D9 触达 | ≥48dp | rect | bounds | 100% | FAIL |
| D10 交互 | 关键路径 | 模拟 | Espresso | critical 100% | FAIL |
| D11 响应式 | 360/390/420 | viewport | wm size | 无横向溢出；主操作可见 | FAIL |
| D12 像素回归 | SSIM/changed % | PNG | PNG | 区域 SSIM ≥0.97；全局 ≤2% 仅诊断 | WARN |
| D13 a11y | 标签/对比度/焦点 | DOM role/label | 自定义检查 + Scanner/TalkBack | 0 critical；标签 100% | FAIL |

**关于 a11y 的一个重要事实**：Espresso 的 `AccessibilityChecks` / ATF 已被官方标记为 deprecated；不能再把它当唯一门禁。可行组合是：

- 自定义 instrumentation：遍历 view tree，检查 48dp、contentDescription、文本对比度、字体缩放下的 ellipsis；
- Accessibility Scanner / Play pre-launch report：周期性人工审计；
- TalkBack：焦点顺序、朗读内容，必须人工；
- 如果未来转 Compose：用 Compose UI Check / 新版测试套件。

### 6.2 命令

```bash
# 0. 基线
python scripts/governance/check_core.py --json

# 1. 静态契约
node tools/audit/check-ui-contract.js \
  --contract design/final/contract/home.contract.json \
  --out docs/audit/evidence/1to1/2026-12-04/home-contract.json

# 2. 对比度
node tools/audit/check-contrast.js

# 3. HTML 截图（真实 390 布局，不用 --window-size）
node tools/audit/capture-html-viewport.js \
  --url "file:///C:/Users/Administrator/Desktop/automation/repos/autotask/design/final/autotask-ui-final-v2.html?screen=home&theme=dark&dev=0&embed=1" \
  --width 390 --height 844 --out EVIDENCE/2026-12-04/ui-ir-research/observations/html/home-empty-390.png

# 4. HTML 结构抽取（新增）
node tools/audit/extract-html-ir.js \
  --url "file:///.../autotask-ui-final-v2.html?screen=home&theme=dark&dev=0&embed=1" \
  --contract EVIDENCE/2026-12-04/ui-ir-research/home-empty.ui-ir.json \
  --width 390 --height 844 \
  --out EVIDENCE/2026-12-04/ui-ir-research/observations/html/home-empty-390.json

# 5. Android JVM 单元/截图
./gradlew :app:testDebugUnitTest

# 6. Android 探针（示例类名）
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=top.xjunz.tasker.ui.UiProbeTest

# 7. 字体缩放/宽度复测
adb shell settings put system font_scale 1.3
adb shell wm size 360x800
adb shell wm density 420

# 8. 对账（新增）
node tools/audit/compare-ui-ir.js \
  --contract EVIDENCE/2026-12-04/ui-ir-research/home-empty.ui-ir.json \
  --html EVIDENCE/2026-12-04/ui-ir-research/observations/html \
  --android EVIDENCE/2026-12-04/ui-ir-research/observations/android \
  --out EVIDENCE/2026-12-04/ui-ir-research/alignment-report.json
```

### 6.3 失败归因

| 现象 | 先查 | 不要做 |
|---|---|---|
| 结构少一个节点 | `data-ui-id` 是否标在语义节点上；Android 是否被 `ViewStub`/`include` 隐藏 | 不要给 wrapper 补 ID 蒙混 |
| 边界差 2-4dp | token 是否一致；padding 是否叠加；字体是否撑高 | 不要用负 margin 硬凑 |
| 字号角色不对 | `data-type-role` 是否标错；Android 是否用了 `textSize` 字面量 | 不要按像素反推 role |
| 颜色差一点 | alpha 合成；night theme；背景层级 | 不要放宽到 ΔE 10 |
| 状态不对 | fixture 是否真的注入；空态是否被 `normal` 逻辑覆盖 | 不要用截图证明“看起来是空态” |
| 响应式溢出 | 固定宽度；长文案；字体缩放 | 不要只测 390 |

### 6.4 反作弊

- 截图和观测都带 metadata + hash；不能手改。
- 不允许把 Android 的实测值抄回 contract 当期望；contract 必须从 UI_SPEC/tokens 来。
- 不允许用 `data-ui-id` 标在 wrapper 上；reviewer 检查 selector 是否指向语义节点。
- 不允许为通过检查在原型里加隐藏节点；标注只加属性，不改布局。
- 不允许只报 aggregate；报告必须能追到节点。

## 7. MVE 计划

### 7.1 范围

| 项 | 值 |
|---|---|
| 页面 | `home` |
| 状态 | `empty`（runs=0、failedRuns=0、inbox=0） |
| 对照 | `normal + 0 tasks @390`，证明 state 与 fixture 是两件事 |
| 宽度 | 360 / 390 / 420 |
| 主题 | dark |
| 字号 | 1.0；另跑 1.3 做溢出检查 |
| density | 420 |
| 不做 | 其余 13 页、平板、RTL、动效、性能、完整 TalkBack |

### 7.2 任务

| 编号 | 任务 | 负责 | 产出 | 验收 |
|---|---|---|---|---|
| T1 | 冻结基线 | Android owner + QA | git/check_core/contract/截图 | 基线 JSON + hash |
| T2 | 契约升级 | 设计 owner + Android owner | 把现有 contract 编译为 `home-empty.ui-ir.json`，补 stateModel/assertions；不替换现有 contract | schema 结构自检 + `check-ui-contract` 无新增 FAIL |
| T3 | HTML 标注 | 设计 owner + 原型 owner | `data-ui-id` 等属性 + `embed=1` | 抽取器找到 100% 节点；视觉 0 变化 |
| T4 | HTML 抽取 | 工具 owner | `extract-html-ir.js` + 3 宽度 observations | 3 JSON + 3 PNG；重复跑 hash 稳定 |
| T5 | Android 探针 + fixture | Android owner | `UiProbe` + `UiFixture` | 3 JSON + 3 PNG；required ID 全找到 |
| T6 | 对账器 | 工具 owner + QA | `compare-ui-ir.js` + 报告 | 每节点一行；exit code 0/1/2 明确 |
| T7 | 跑门禁 + 修 | Android owner + 设计 owner | 修复记录 + 复跑 | D1-D9/D11 0 FAIL；D10 critical 100%；D13 0 critical；D12 仅诊断 |
| T8 | 证据/交接 | QA + Android owner | REPORT + observations + 报告 + hash | `check_core` PASS；链接可点；INDEX/HANDOFF 更新 |

### 7.3 完成定义

MVE 只有同时满足以下条件才算 PASS：

1. 3 个宽度、2 个 fixture（empty + normal/0）都有 HTML 和 Android 观测；
2. D1-D9、D11、D13 为 0 FAIL；D10 critical 100%；D12 只记录不阻塞；
3. 每个 FAIL 都有归因和修复记录；每个 WARN 有 owner 和理由；
4. 每个 contract 节点都有 HTML selector + Android binding（bound/manual/missing + reason）；
5. `empty` 与 `normal+0` 的差异完全符合 contract；
6. `check_core.py` PASS；证据在 `EVIDENCE/2026-12-04/ui-ir-research/` 下可复现；
7. 三个决策记录在案：empty 语义、1:1 定义、Views/Compose 政策；
8. 没有新增第二真值：IR 是编译产物，observations 是证据，contract 仍是权威。

### 7.4 停止/回退

- 如果 D1-D6 连续两轮修不过：停止，回退到 C（只保留结构/token 静态检查），明确写“几何 1:1 未证明”。
- 如果 Android 探针读不到某个属性：标 N/A + reason，不猜、不补。
- 如果 HTML 标注改变了视觉或页面逻辑：撤销标注，改用稳定 CSS selector；不要把标注变成新逻辑。
- 如果 MVE 需要改业务布局才能过：先改 contract，再改布局；不允许“先改布局让检查过”。

## 8. 不能自动化的部分

| 事项 | 为什么不能 | 谁做 | 留痕 |
|---|---|---|---|
| empty 的语义 | 是产品决策：0 任务时保留什么 | 设计 + 产品 | 决策记录 + contract |
| 组件选择 | card vs section、sheet vs dialog、Material 还是自定义 | 设计 + Android | component catalog |
| 状态所有权 | ViewModel/Service/DB/权限，HTML 看不出来 | Android | 状态矩阵 |
| 动态列表 | ViewType、分页、局部刷新、空/错/加载 | Android | 单独任务卡 |
| 导航/返回栈/深链 | HTML 原型只有点击，没有真实路由 | Android | Espresso 用例 |
| 权限/生命周期/后台 | 原型不模拟系统行为 | Android | 设备测试 |
| 数据绑定/错误映射 | API 字段→UI 文案/状态 | Android + 后端 | fixture + 测试 |
| 动效/时长/减弱动效 | 截图是静态；动效是时间函数 | 设计 + Android | 录屏/规范 |
| a11y 焦点顺序/朗读 | 自动检查只能覆盖一部分 | QA + 设计 | TalkBack 记录 |
| 文案/翻译/复数 | 语言和产品语义 | 产品 + 本地化 | 文案表 |
| 平板/折叠/横屏 | 是布局模型，不是缩放 | 设计 + Android | 独立 MVE |
| 视觉判断 | 光学对齐、字体替换、品牌感 | 设计 | 设计 review |
| 性能 | 虚拟化、overdraw、jank | Android | Macrobenchmark |
| HTML 错了谁说了算 | 需要仲裁 | 设计 owner | contract 变更 |
| 字体/素材授权 | 法律问题 | 产品/法务 | 许可记录 |

**一句话：自动化能证明“实现是否符合契约”，不能证明“契约是否符合用户意图”。**

### 9.1 工具失败模式与替换成本

| 工具 | 典型失败模式 | 换掉它要付什么 |
|---|---|---|
| Relay | Alpha API 变动；Figma 组件映射失败；只出 Compose | 生成的 Compose 要重写；如果只用于原型，成本低 |
| Codia | 组件边界错；token 未替换；状态/响应式缺失 | 生成页要重写；可保留结构和素材 |
| Code Connect | 映射漂移；Views 无集成；props 对不上 | 删除 `.figma.ts` 映射即可，成本低 |
| UI2Code | 截图误读；间距/层级错；只出 Compose | 生成页要重写；不能作为验收依据 |
| A2UI | 协议 alpha；catalog 绑定运行时；无 HTML/Views | renderer/catalog 要重写；不适合当前交付 |

## 9. 风险

| 风险 | 触发条件 | 影响 | 缓解 |
|---|---|---|---|
| 工具锁定 | 采用 Relay/Builder 的生成代码或 runtime | 换工具要重写；代码风格被绑架 | contract 在仓库里；工具只做一次性加速 |
| IR 漂移/第三真值 | 手写 IR、手改 observations | 三份真相，检查失效 | IR 由 contract 编译；observations 自动生成；禁止手改 |
| 维护成本 | 4 个脚本 + 1 个探针 + 每页标注 | 前期投入高，容易半途而废 | 只做 home MVE；脚本复用；不扩页 |
| 字体/inset/密度差异 | HTML 字体 vs Android 系统字体；状态栏/导航栏 | 边界和换行永远差一点 | 裁内容区；按 role/token 比；像素只做诊断 |
| 状态爆炸 | 14×6 全跑 | 截图和报告不可读 | 适用性矩阵；只跑适用状态；empty/normal 对照 |
| a11y 覆盖不足 | 只跑自动检查 | 漏焦点/朗读/对比度 | Scanner + TalkBack + 自定义检查 |
| 性能 | 生成骨架层级深；列表未虚拟化 | 卡顿/内存 | 不生成列表；Macrobenchmark |
| 平台方向 | Views 维护模式；新工具只出 Compose | 投入贬值 | 新 UI 转 Compose；Views 只修不扩 |
| 厂商宣称 | Alpha/营销的“pixel-perfect” | 误判能力 | 只信自己的 MVE 证据 |
| 隐私 | fixture 含真实 token/账号 | 泄漏 | 只用合成数据；截图脱敏 |
| 治理 | 研究报告变成第二份规范 | 与 canon 冲突 | 报告进 EVIDENCE；contract 变更走 UI_SPEC |
| 误用像素 diff | 把全局 diff 当验收 | 永远修不到 0，或掩盖结构错误 | 像素只做回归；验收看结构/ token/状态 |

## 10. 对 AutoTask 的建议

### 10.1 先做

1. **把 1:1 的定义写进 `UI_SPEC.md`**：契约等价，不是像素复制；像素 diff 只做回归诊断。
2. **建 contract bundle**：tokens（DTCG 表达）+ component catalog + page contracts + fixtures。
3. **给 home 做标注、抽取、探针、对账**：按第 7 节 MVE 跑一遍。
4. **先修三个已知问题**：40dp 按钮、empty 语义、390 视口证据；否则 MVE 会被旧问题拖死。
5. **让证据成为副产物**：每次跑门禁自动生成 `alignment-report.json`，不再手工整理截图相册。

### 10.2 不要做

1. **不要为 Views 采购/采用 Relay、Codia、Locofy、Builder**：它们不解决现有 Views 工程，且平台方向已转 Compose。
2. **不要做一个通用 HTML→Android 转换器**：这是框架级工程，不是 14 页项目该做的事。
3. **不要让 LLM 直接生成整页布局**：没有 contract 的生成只是“看起来像”，不可归因、不可维护。
4. **不要拿 600×960 的 HTML 预览和 1080×2400 的真机截图直接比**：先统一到 390dp 内容区，再谈差异。
5. **不要在 home 没过之前扩到 14 页**：MVE 的意义是先证明方法，不是先铺量。
6. **不要新建第二份 `STATE.json` / `STATUS.md` / “v2 规范”**：contract 和 IR 是投影，不是新真值。

### 10.3 谁拍板

| 决策 | 参与人 | 时点 |
|---|---|---|
| empty 语义（保留/隐藏哪些模块） | 设计 owner、产品 | MVE T2 前 |
| 1:1 定义与阈值 | 产品、Android owner、QA | MVE T2 前 |
| Views/Compose 政策 | 技术 owner | MVE T1 前 |
| 组件目录与 Android 映射 | 设计、Android | MVE T3 前 |
| 是否采用外部工具 | 技术 owner、产品 | MVE 之后，用证据说话 |

### 10.4 触发条件

- **新 UI 工作超过“修现有页”**：转 Compose，重新评估 Relay / Code Connect / A2UI；不要继续加固 Views 工具链。
- **MVE 两轮修不过 D1-D6**：回退 C，明确写“几何 1:1 未证明”；不要无限期投入。
- **工具厂商发布 Views 支持**：先做 1 页对照 MVE，不直接采购；用同一套 contract/断言验收。
- **设计稿从 HTML 转 Figma**：Code Connect + Relay/Compose 的路径才成立；当前 HTML 原型不适用。

## 附录 A：来源

| 来源 | 用途 | 链接 |
|---|---|---|
| Android Developers：Compose First（2026-05-19） | Views/Fragment/RecyclerView 维护模式；新工具只出 Compose | <https://developer.android.com/blog/posts/android-ui-development-is-compose-first> |
| Material Design：Material Android is Compose-first | Material Views 1.14 最后一版 | <https://m3.material.io/blog/material-is-compose-first> |
| Android Developers：Relay | Figma→Compose；Alpha；设计系统映射实验性 | <https://developer.android.com/develop/ui/compose/tooling/relay> |
| Figma Developer Docs：Code Connect | 组件映射；支持 React/HTML/SwiftUI/Compose；无 Views | <https://developers.figma.com/docs/code-connect/> |
| Figma Help：MCP server | Figma 上下文/代码生成；`html_to_figma` | <https://help.figma.com/hc/en-us/articles/32132100833559-Guide-to-the-Figma-MCP-server> |
| Android Developers：A2UI Compose | JSON 协议 + catalog + Compose renderer；1.0.0-alpha03 | <https://developer.android.com/develop/ui/compose/a2ui> |
| W3C DTCG 2025.10 | token 格式第一个稳定版 | <https://www.w3.org/community/design-tokens/2025/10/28/design-tokens-specification-reaches-first-stable-version/> |
| FigmaBench（EMNLP 2026 Findings） | 1,234 样本；VCS/SLA/TSF/RQS；保真度-响应式悖论 | <https://aclanthology.org/2026.findings-emnlp.2342/> |
| LayoutCoder（ISSTA 2025） | UI layout tree/DSL 研究路线 | <https://dl.acm.org/doi/10.1145/3728925> |
| UI2Code 官网 | 截图/Figma→React/Flutter/SwiftUI/Compose；无 XML/Views | <https://www.ui2code.ai/> |
| Codia 博客：Figma to Android | 结构抽取→代码；官方建议不要直接上生产 | <https://codia.ai/zh-TW/blog/figma-to-android> |
| Paparazzi | JVM/LayoutLib；Views + Compose；a11y snapshot | <https://cashapp.github.io/paparazzi/accessibility/> |
| Roborazzi | Robolectric；Views/Compose；交互截图 | <https://github.com/takahirom/roborazzi> |
| Android Developers：Espresso accessibility checks | ATF 已 deprecated；48dp/对比度检查的参考 | <https://developer.android.com/training/testing/espresso/accessibility-checking> |
| Android Developers：Compose screenshot testing | 独立插件不再维护；AGP 9.5+ 测试套件 | <https://developer.android.com/studio/preview/compose-screenshot-testing> |
| 项目内：`docs/audit/2026-12-04-home-alignment-audit.md` | home 现状、契约、视口/状态差异 | 本地 |
| 项目内：`design/final/contract/home.contract.json` | 现有 page contract 雏形 | 本地 |
| 项目内：`tools/audit/check-ui-contract.js` | 现有静态检查边界 | 本地 |
| 项目内：`tools/audit/capture-html-viewport.js` | CDP 真实视口截图；headless Chrome 最小宽度坑 | 本地 |

## 附录 B：没有验证的部分

- 没有实际安装/试用 Relay、Codia、Locofy、Builder、UI2Code；结论来自官方文档和公开资料，截至 2026-12-04。工具能力变化很快，采购前应重跑 1 页对照。
- 没有 Figma 源文件；AutoTask 的原型是 HTML。因此 Code Connect/Relay 的路径只作为“如果转 Figma/Compose”的备选，不是当前方案。
- 没有在真机上跑 `UiProbe`；第 5、7 节是设计与任务分解，不是已完成的实现。
- 没有做 14 页全量状态审计；第 7 节只覆盖 home×empty×3 宽度。
- A2UI 仍是 alpha；没有生产案例证据。
- 像素阈值（SSIM 0.97、全局 2%）是起始值，必须用 home MVE 的实测分布校准，不能直接当行业标准。

## 附录 C：交付文件

| 文件 | 内容 |
|---|---|
| `EVIDENCE/2026-12-04/ui-ir-research/REPORT.md` | 本报告 |
| `EVIDENCE/2026-12-04/ui-ir-research/ui-ir.schema.json` | IR v1 JSON Schema 草案 |
| `EVIDENCE/2026-12-04/ui-ir-research/home-empty.ui-ir.json` | home/empty 最小示例（10 节点、2 状态规则、9 断言） |
| `EVIDENCE/2026-12-04/ui-ir-research/SELF-CHECK.txt` | schema/示例结构自检与 `check_core` 结果 |
| `docs/audit/2026-12-04-ui-ir-research-brief.md` | 原始任务书 |
| `docs/audit/2026-12-04-home-alignment-audit.md` | home 现状审计 |
