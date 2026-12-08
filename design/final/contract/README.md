# UI Contract v1

`design/final/contract/` 是机器可读的页面契约，不是第二份 UI 规格。

- `tokens.json` 仍然是语义 token 的唯一源。
- `UI_SPEC.md` 仍然是逐页规格的人读源。
- 本目录把页面顺序、组件、状态、响应式和验收约束变成可检查 JSON。
- `stateModel` 把“屏幕状态”和“数据 fixture”分开记录：`normal + 0-tasks` 不等于 `empty + 0-tasks`。
- 当前有 `home.contract.json`（XML 布局页）与 `tasks.contract.json`（Kotlin 组装页，用 `source.androidSource` + `ids.xml` 桥接）两份样板，代表两页 vertical slice，不代表 14 页已完成。

## 校验

```powershell
node tools/audit/check-ui-contract.js --contract design/final/contract/home.contract.json --out docs/audit/evidence/1to1/2026-12-04/home-contract.json
```

输出：

- 控制台 PASS/WARN/FAIL 摘要；
- `docs/audit/evidence/1to1/2026-12-04/home-contract.json`。

该 checker 只证明资源/顺序/触控/文案等静态约束，**不证明**状态行为或视觉 1:1。状态行为仍需截图或运行验证。

## 截图

Chrome 的 `--window-size` 在 headless 下最小约 500 CSS px，390 截图可能是 500 布局裁成 390。抓 390/360/420 必须用 CDP：

```powershell
node tools/audit/capture-html-viewport.js --url "file:///.../autotask-ui-final-v2.html?screen=home&state=empty&theme=dark&dev=0" --width 390 --height 844 --out docs/audit/evidence/1to1/2026-12-04/html-home-empty-390x844-dark.png
```

脚本会断言 `innerWidth/innerHeight` 与请求一致，避免“截图尺寸对、布局不对”。

## 契约只记录什么

- 页面内容顺序与组件边界；
- 每节的 `htmlSelector` 与 `androidIds`：这是 HTML/Android 的桥接键；
- 状态适用性与保留/隐藏规则；
- 语义 token、字号、间距、圆角；
- 文案期望；
- 触控、字号、硬编码、可访问性约束；
- 证据矩阵要求。

## 契约不记录什么

- 业务数据（fixture 单独放）；
- 运行语义、`.xtsk` schema、风控；
- 未确认的平板导航模型；
- 任何厂商准确率声明。
