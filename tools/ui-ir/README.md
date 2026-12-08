# UI IR：HTML 与 Android 的交换语言

## 一句话

不要让 AI 直接“把 HTML 翻译成 Android”。让两边先各自输出同一份 **UI IR（平台无关中间表示）**，再比较 IR，缺什么补什么。

```
HTML 页面 ──extract-html.js──┐
                             ├──> UI IR v1 JSON ──diff-ir.js──> gap report
Android 运行时 ──extract-android-runtime.js──┘
Android 静态 XML（兜底）──extract-android.js──┘
```

IR 不是第二份 UI 规格。规格仍是：

- `design/final/tokens.json`
- `design/final/UI_SPEC.md`
- `design/final/contract/*.contract.json`

IR 只是某一页、某一状态、某一视口的**可比较快照**。

## 为什么需要它

HTML 和 Android 说的不是同一种语言：

| HTML | Android | IR 里的统一字段 |
|---|---|---|
| `div` / class | `LinearLayout` / `MaterialCardView` | `role`、`section.id` |
| CSS `font-size: 9.5px` | `@dimen/autotask_text_body` = 14sp | `fontSizes` |
| CSS 变量 `--accent` | `@color/autotask_accent` | `colors` |
| `onclick="openCreate()"` | `setOnClickListener` | `meta` / 交互契约（下一步） |
| `?state=empty` | `PlatformUiState.tasks.isEmpty()` | `screenState` + `dataFixture` |
| `@media` | `values-w360dp` / 运行时 | `viewport` + responsive contract |
| SVG `<symbol>` | `@drawable/ic_*` | icon-map / `meta` |

没有 IR 时，AI 只能“看着像”地改；有 IR 才能逐字段回答“哪里不一样、谁改”。

## 当前 MVE（只做 home）

已实现：

- `extract-html.js`：用 CDP 在真实 390 视口渲染 HTML，按 contract 的 `htmlSelector` 抽 section。
- `extract-android.js`：解析 `fragment_workbench.xml` + 资源，按 contract 的 `androidIds` 抽 section；`visible:null`，明确“运行时未知”。
- `extract-android-runtime.js`：解析 `uiautomator dump`，按 `androidIds` 抽真实可见节点、bounds、clickable、text/content-desc；字体/颜色明确标 unknown。
- `diff-ir.js`：比较 section 可见性、文本、字号（unknown 不硬判）、触控目标、bounds delta；`screenState`/`dataFixture` 不同就标记“不可比”。
- `workflow/ui-ir-align.ps1`：contract + IR + diff + gate 一条命令跑完。

### 生成快照

```powershell
node tools/ui-ir/extract-html.js `
  --contract design/final/contract/home.contract.json `
  --url "file:///<repo>/design/final/autotask-ui-final-v2.html?screen=home&state=empty&theme=dark&w=390&dev=0" `
  --width 390 --height 844 --state empty --fixture 0-tasks --theme dark `
  --out docs/audit/evidence/1to1/2026-12-04/ir/html-home-empty-390.json

node tools/ui-ir/extract-android.js `
  --contract design/final/contract/home.contract.json `
  --state normal --fixture 0-tasks --theme dark `
  --out docs/audit/evidence/1to1/2026-12-04/ir/android-home-0tasks-390.json

# 运行时版本：先 adb shell uiautomator dump /sdcard/home.xml && adb pull ...
node tools/ui-ir/extract-android-runtime.js `
  --contract design/final/contract/home.contract.json `
  --dump docs/audit/evidence/1to1/2026-12-04/android-home-empty-0tasks.xml `
  --state empty --fixture 0-tasks --theme dark `
  --out docs/audit/evidence/1to1/2026-12-04/ir/android-home-runtime-empty-0tasks-390.json
```

### 比较

```powershell
node tools/ui-ir/diff-ir.js `
  --html docs/audit/evidence/1to1/2026-12-04/ir/html-home-empty-390.json `
  --android docs/audit/evidence/1to1/2026-12-04/ir/android-home-0tasks-390.json `
  --out docs/audit/evidence/1to1/2026-12-04/ir/diff-home-empty-vs-0tasks-390.json
```

当前结果（HTML `empty` vs Android 运行时 `empty` + 0 任务，390×844）：

```text
comparable=true
geometry: mismatch=4 unavailable=6
section      present  visible(html/android)  texts(onlyHtml/onlyAndroid)  fonts(onlyHtml/onlyAndroid)  touchFail(h/a)
brand        true    true /true    1/  0   0/  0   2/  0
hero         true    true /true    4/  3   0/  0   0/  0
metrics      true    true /true    8/  5   0/  0   0/  0
notification false   false/false   0/  0   0/  0   0/  0
empty        true    true /true    2/  2   0/  0   2/  2
running      true    false/true    0/  5   0/  0   0/  2
quick        false   false/false   0/  0   0/  0   0/  0
inbox        false   false/false   0/  0   0/  0   0/  0
recent       false   false/false   0/  0   0/  0   0/  0
checks       false   false/false   0/  0   0/  0   0/  0
```

这是第一对真正可比的 IR。它证明了三件事：

1. **状态没对齐**：contract 的 `empty` 要求隐藏 `running`，Android 运行时仍然 `VISIBLE`。
2. **几何没对齐**：`brand/hero/metrics/empty` 四个 section 的 bounds delta 超过 4dp；例如 HTML 内容左边距 16px，Android 20dp；metrics 高度 67 vs 86。
3. **触控没对齐**：HTML 品牌图标 32×32、空态按钮 34 高；Android 空态按钮 40dp、running 内按钮 40dp。

静态 XML 版本仍会输出 `comparable=false`，因为 `visible:null`；这是它该有的限制，不是回归。

## 怎么读这个结果

1. `comparable=true` 只说明两边状态/fixture 相同，可以开始比；它不代表对了。
2. `touchFail(h/a)` 是硬问题：HTML 品牌图标 32×32、空态按钮 34 高；Android 空态按钮 40dp、running 内按钮 40dp。两边都没到 48。
3. `texts` 差异是文案/组件边界差异，不一定是错；但必须逐条裁决是“设计改”还是“实现改”。
4. `fonts unknown` 是诚实限制：UIAutomator 不暴露字号；不能把“unknown”算成“一致”，也不能算成“不一致”。
5. `visible(android)` 现在来自运行时 dump；`running` 在 HTML `empty` 里 false、Android true，这是真实差异，不是提取错误。

## 缺什么补什么

| 缺口 | 补什么 | 谁负责 |
|---|---|---|
| 组件边界 | contract 增加 `htmlSelector` / `androidIds`；IR 按 section 对齐 | 设计 + Android |
| 状态/数据混淆 | `screenState` 与 `dataFixture` 分开；截图元数据必须两者都记 | 设计 + QA |
| 字号/颜色 | 语义 token 映射；IR 只比 token 解析后的值，不比 class 名 | 设计系统 |
| 响应式 | contract `responsive` + 每个断点 IR；CSS 不能看浏览器窗口冒充 frame | 设计 + Android |
| 交互 | IR 增加 `actions`（动作名、目标、前置条件），HTML `onclick` 与 Android listener 映射 | 设计 + Android |
| 资源 | icon-map 作为 SVG symbol ↔ drawable 的映射；IR 记录引用名 | 设计系统 |
| 验收 | IR diff（结构）+ 精确视口截图（视觉）+ 运行时 visibility（instrumentation） | QA |

## 下一步

1. ~~先补 `empty` 的运行时 IR~~（已做：`extract-android-runtime.js` + `android-home-empty-0tasks.xml`）。
2. 修第一对比较暴露的 4+2 个硬缺口：`running` 在 empty 的可见性、4 个 section 的 bounds、两边 48dp。
3. 给 IR 增加 `actions` 和 `responsive`，再扩到 `tasks`。

## `clipped` 语义（2026-12-06 修正，务必读）

`clipped=true` 表示**该触控目标的尺寸不可信，不参与 48dp 判定**，不是因为“它不合格”。

**错误做法（已废弃）**：用“节点是否接触滚动容器边缘”判断裁剪。
全宽任务卡片左右边缘必然等于滚动容器边缘，于是每张正常的 77dp 卡片都会被误判为 clipped，从 48dp 判定中排除——这会**制造假的 touch=0**。2026-12-06 反向证明发现 26 个被排除目标里有 18 个其实完全 ≥48dp。

**正确做法**：同 id 兄弟中位数比较。只有当一个节点明显小于同组兄弟（`h < 0.8×中位数` 或 `w < 0.8×中位数`）才判定为视口截断。真正被截断的只有滚动到底部那一行（UIAutomator 会把它裁到容器边界）。

复核方式：`diff-ir` 的 `touch.htmlClipped` / `androidClipped` 是计数，不是通过项。要证明 48dp 真的过，必须额外确认“被排除的目标都是截断的最后一行”，见 `docs/audit/2026-12-06-reverse-proof-audit.md`。

HTML 侧同理：只对 `overflow-y: auto|scroll` 的祖先裁剪。**不要**对 `overflow:hidden` 的布局壳（`.app`、`body`）裁剪，否则所有 rect 会被压成 0，整页误判为不可见。

## 限制

- `extract-android-runtime.js` 依赖 `uiautomator dump`；dump 只有可见节点，字体/颜色/圆角拿不到，需要 Android 侧 instrumentation 或截图测量补。
- `extract-html.js` 等待 3000ms。低于这个值，`state=empty` 会抓到 `renderTasksEmpty()` 尚未执行的半渲染帧（评审 rail 仍覆盖页面），产出全 invisible 的假 IR。
- 当前 IR 覆盖 `home` 与 `tasks` 两页；其余 12 页还没有 `htmlSelector`。
- 当前没有 fontScale、RTL、横屏、平板断点；这些要各自生成 IR。
- `diff-ir.js` 不做像素 diff；它回答“结构/几何/ token 哪里不一致”，不回答“看起来差几像素”。
- `empty` 的 Android 运行时证据是用 debug fixture `files/ui_fixture.mode=empty` 抓的，证据必须标 SIMULATED；生产路径不能用它冒充真实用户数据。
