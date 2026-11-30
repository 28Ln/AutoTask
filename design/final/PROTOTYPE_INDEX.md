# 原型索引（PROTOTYPE_INDEX）

> 打开 `design/final/autotask-ui-final-v2.html` 即逐页验收。右下 `DEV · 页面状态` 可切页/状态/方向/宽度/主题。
> 证据截图：`docs/audit/evidence/ui-states/`（同时打进 `autotask-ui-kit.zip` 的 `evidence/ui-states/`）。

## 1. URL 参数

| 参数 | 取值 |
|---|---|
| `screen` | home tasks templates tools detail editor inbox logs run settings permissions signal llm system |
| `theme` | `light` / `dark` |
| `state` | `normal` `empty` `loading`(骨架) `error` `denied`(权限限制) `long`(长内容) |
| `orient` | `land`（844×390） |
| `w` | `360` / `390` / `420` |
| `open` | `1`（详情页预展开运行记录） |
| `dev` | `0` 隐藏 DEV 面板 |

## 2. 逐页示例链接（复制到浏览器地址栏或 headless 截图）

| 页面 | 亮/暗 | 示例 |
|---|---|---|
| home | light/dark | `?screen=home&theme=dark&w=390&dev=0` |
| tasks | dark | `?screen=tasks&theme=dark&w=390&dev=0` |
| tasks 空态 360 | dark | `?screen=tasks&state=empty&w=360&theme=dark&dev=0` |
| tasks 骨架 | dark | `?screen=tasks&state=loading&w=390&theme=dark&dev=0` |
| tasks 错误 | dark | `?screen=tasks&state=error&w=390&theme=dark&dev=0` |
| tasks 长内容 | dark | `?screen=tasks&state=long&w=390&theme=dark&dev=0` |
| tasks 横屏 | dark | `?screen=tasks&orient=land&theme=dark&dev=0` |
| tasks 420 | dark | `?screen=tasks&w=420&theme=dark&dev=0` |
| detail | dark | `?screen=detail&theme=dark&dev=0` |
| detail 展开 | dark | `?screen=detail&theme=dark&open=1&dev=0` |
| detail 错误 | dark | `?screen=detail&state=error&theme=dark&dev=0` |
| editor 空态 | dark | `?screen=editor&state=empty&theme=dark&dev=0` |
| inbox 空态 | dark | `?screen=inbox&state=empty&theme=dark&dev=0` |
| settings 受限 | light | `?screen=settings&state=denied&theme=light&dev=0` |

http:// 也可用 `file:///…/design/final/autotask-ui-final-v2.html?...`。

## 3. 状态截图（22 张）

`tasks-empty-360` `tasks-loading-390` `tasks-error-390` `tasks-long-390` `tasks-land` `tasks-420`
`home-normal-390` `home-loading-390` `detail-error-390` `detail-expanded-390` `editor-empty-390`
`inbox-empty-390` `logs-expanded-390` `permissions-empty` `settings-denied-light`
`rail-desktop` `rail-mobile-390` `templates-filter-daily-390` `logs-filter-fail-390`
`run-failed-390` `sheet-create-390` `sheet-retention-390`

复现（PowerShell，headless Chrome）：

```powershell
& "C:\Program Files\Google\Chrome\Application\chrome.exe" --headless=new --disable-gpu `
  --hide-scrollbars --screenshot="docs\audit\evidence\ui-states\tasks-empty-360.png" --window-size=460,960 `
  "file:///C:/Users/Administrator/Desktop/automation/repos/autotask/design/final/autotask-ui-final-v2.html?screen=tasks&state=empty&w=360&theme=dark&dev=0"
```

## 4. 静态预览（28 张，亮/暗成对）

`design/final/previews/`：`01-home-{light,dark}` … `14-system-{light,dark}`。

## 5. 设计包校验

- `design/final/autotask-ui-kit.zip`（80 entries，含 22 张状态/交互截图、android starter、icons、previews、v1+v2 原型）。
- `design/final/MANIFEST.json`：逐文件 SHA256 / bytes + zip SHA256 + entryCount。
- 校验：`entryCount=80`；`Expand-Archive` 后文件数 80；无绝对路径、无 `.DS_Store`。