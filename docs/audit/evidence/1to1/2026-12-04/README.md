# 1:1 evidence — 2026-12-04

## 这组证据证明什么

- HTML 页面在 360×800、390×844、420×900 下按真实 CSS 视口布局，而不是“截图 390、布局 500”。
- `home/empty` 保留 Hero 和 4 指标，指标归零，空态卡在指标之后。
- Android `home` 的静态资源/顺序/触控/文案契约可机器检查。
- Android `home` 在 debug fixture `empty` 下的运行时可见性、bounds、clickable 已抓取（证据标 SIMULATED）。
- HTML empty 与 Android 运行时 empty（0 任务）已产出第一对 `comparable=true` 的 IR diff。

## 这组证据不证明什么

- 不证明整页像素 1:1。两边状态栏、livebar、fixture、空态容器和按钮顺序都不同。
- 不证明 Android 生产路径已有独立 `empty` 屏幕态；运行时证据来自 debug fixture，且 Android 仍显示 `running`。
- 不证明 fontScale 1.3/2.0、RTL、平板/折叠屏、交互或可达性。
- 不证明 48dp 已修；当前仍是 4 个 HTML + 4 个 Android 触控失败。

## 文件

| 文件 | 说明 |
|---|---|
| `html-home-normal-390x844-dark.png` | HTML normal，390 真实视口 |
| `html-home-empty-390x844-dark.png` | HTML empty，390 真实视口 |
| `html-home-normal-360x800-dark.png` / `html-home-empty-360x800-dark.png` | 360 真实视口 |
| `html-home-normal-420x900-dark.png` / `html-home-empty-420x900-dark.png` | 420 真实视口 |
| `home-empty-html-vs-android-runtime-390.png` | HTML empty 与 Android 运行时 empty（debug fixture 0 任务）并排 |
| `home-empty-390-side-by-side.png` | 旧并排图：HTML empty 与 Android 0 任务静态截图 |
| `home-contract.json` | 契约检查报告，18 PASS / 2 WARN / 1 FAIL |
| `android-home-empty-0tasks.xml` | Android 运行时 UIAutomator dump（debug fixture empty） |
| `android-home-empty-runtime-390.png` | Android 运行时 empty 截图，390×844 |
| `ir/html-home-empty-390.json` | HTML 侧 UI IR v1 快照 |
| `ir/html-home-normal-390.json` | HTML normal 快照 |
| `ir/android-home-0tasks-390.json` | Android 侧静态 UI IR v1 快照 |
| `ir/android-home-runtime-empty-0tasks-390.json` | Android 运行时 empty + 0 任务 IR |
| `ir/diff-home-empty-vs-runtime-empty-390.json` | 第一对 `comparable=true`；1 可见性 + 4 几何 + 8 触控缺口 |
| `ir/diff-home-empty-vs-0tasks-390.json` | 旧静态 diff；`comparable=false` |
| `ir/diff-home-normal-vs-0tasks-390.json` | normal vs 0-tasks；`comparable=false` |
| `gate-home-empty-runtime/` | `ui-ir-align.ps1` 的完整 gate 输出 |
| `index.json` | 机器可读的截图元数据与配对说明 |

## 复现

```powershell
node tools/audit/check-ui-contract.js --contract design/final/contract/home.contract.json --out docs/audit/evidence/1to1/2026-12-04/home-contract.json

node tools/audit/capture-html-viewport.js --url "file:///<repo>/design/final/autotask-ui-final-v2.html?screen=home&state=empty&theme=dark&dev=0" --width 390 --height 844 --out docs/audit/evidence/1to1/2026-12-04/html-home-empty-390x844-dark.png

# Android 运行时 empty（debug fixture；抓完删除 files/ui_fixture.mode）
adb shell "run-as top.xjunz.tasker sh -c 'echo empty > files/ui_fixture.mode'"
adb shell am force-stop top.xjunz.tasker
adb shell am start -n top.xjunz.tasker/.ui.EntryRouterActivity
adb shell uiautomator dump /sdcard/home-empty.xml
adb pull /sdcard/home-empty.xml docs/audit/evidence/1to1/2026-12-04/android-home-empty-0tasks.xml

.\workflow\ui-ir-align.ps1 `
  -Screen home -State empty -Fixture 0-tasks `
  -Width 390 -Height 844 -Theme dark `
  -AndroidState empty -AndroidFixture 0-tasks `
  -AndroidDump docs/audit/evidence/1to1/2026-12-04/android-home-empty-0tasks.xml
```

`capture-html-viewport.js` 会断言 `innerWidth/innerHeight`；不一致就失败，不会产出“看起来是 390”的截图。
