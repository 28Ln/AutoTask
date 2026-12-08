# 2026-12-06 反向证明审计：TASK-0003 / TASK-0004 UI IR 证据复核

- 触发：用户要求“二次检查反向证明，完全推翻掉之前的所有证据结论”。
- 结论：**TASK-0004 的 PASS 曾被自己的工具缺陷部分制造，已修正；修正后两对 gate 仍 PASS，但此前报告里的部分数字不成立。**
- 性质：工具缺陷（measurement bug），不是业务代码回退。

## 1. 反向证明发现了什么

### 1.1 硬缺陷：`clipped` 判定把 18 个合格目标误排除（已修）

`tools/ui-ir/extract-android-runtime.js` 的 `clippedByContainer()` 用“是否接触容器边缘”判断裁剪：

```js
return ... || n.bounds.y + n.bounds.h >= box.y + box.h || n.bounds.x + n.bounds.w >= box.x + box.w;
```

但任务行是全宽卡片，**左右边缘必然等于滚动容器边缘**，于是每一张 77dp 的正常卡片都被判成 “clipped”，从 48dp 判定中排除。

| 项 | 修正前 | 修正后 |
|---|---|---|
| 被排除的 Android 触控目标 | 26 | **9** |
| 其中实际 ≥48dp（误排除） | **18** | **0** |
| 其中实际 <48dp（真实截断） | 8 | 9 |

影响：修正前 `touchFailures android=0` 有一部分是“不算”得来的。修正后 `android=0` 是“真的都 ≥48dp，只有 9 个被视口截断的最后一行/开关不参与判定”。

修正方式：改为**同 id 兄弟中位数**比较——只有明显小于同组兄弟（<80%）才判定为视口截断，不再用边缘接触。

### 1.2 缺陷：HTML 裁剪把 `overflow:hidden` 布局壳当成滚动容器（已修）

`extract-html.js` 的裁剪正则 `/(auto|scroll|hidden)/` 会匹配 `.app` / `body` 的 `overflow:hidden`，把每个 rect 压成 0，导致 **HTML 全部 section 判为不可见**（复跑时 `missingSections=6`）。

修正：只对 `overflow-y: auto|scroll`（X 轴同理）的祖先裁剪，不裁剪纯 `hidden` 布局壳。

### 1.3 缺陷：提取等待 1800ms 不足，empty 状态抓到半渲染帧（已修）

`extract-html.js` 原 `await sleep(1800)`。`state=empty` 下 `renderTasksEmpty()` 在 `go()` 之后执行，1800ms 时评审 rail 仍覆盖页面，抓出的 IR 全是不可见。

证据：同一 URL，1800ms 截图被 rail 覆盖；3000ms 截图正确显示 `0 TASKS · 0 GROUPS` + 空态。

修正：等待改为 3000ms。这不是“给证据加时间”，是修一个会稳定产出错误 IR 的竞态。

### 1.4 被推翻、不需要改的两条怀疑

- **`--eval` 移除评审 rail 是不必要的**：修正等待后，`?screen=tasks&state=normal&theme=dark&dev=0` 在 390×844 下 rail 已自动 `position:fixed; transform:translateX(-280px)`，页面完整可见。此前 TASK-0004 用 `--eval` 移除 rail 是**多余的**，应去掉，改用无 hack 截图。
- **第二个 `<style>` 被解析错误吞掉**：不成立。探针显示它 `parent=BODY`、`hasSheet=true`、`rules=99`、`railPosition=fixed`、`stageDisplay=block`，CSS 正常生效。它位于 body 内但浏览器仍应用，不是缺陷。

## 2. 修正后的复跑结果

| 对 | comparable | missing | geometry | touch h/a | text | exit |
|---|---|---|---|---|---|---|
| `tasks normal + tasks48` | true | **0** | **0** | **0 / 0** | 6 WARN | **0** |
| `tasks empty + 0-tasks` | true | **0** | **0** | **0 / 0** | 4 WARN | **0** |

证据：`EVIDENCE/2026-12-06/recheck/gate-normal/`、`EVIDENCE/2026-12-06/recheck/gate-empty/`。

## 3. 必须写进交付说明的话

1. 此前 TASK-0004 报告中的 `touchFailures android=0` 在**旧工具**下不可信；修正后仍为 0，但依据不同（26→9 排除，误排除 18→0）。
2. 此前 TASK-0003（home empty）的 PASS 已用修正后工具**复跑通过**：`missing=0 / geometry=0 / touch=0/0`，且 `clipped` 排除总数为 **0**——home 空态没有列表卡片，从未触发该误判，其 PASS 不依赖被修的逻辑。证据 `EVIDENCE/2026-12-06/recheck/gate-home-empty/`。
3. 之前的 `--eval` rail 移除属多余操作，不作为标准流程。
4. `textMismatch` 仍是 fixture 内容差异（HTML 样例任务 vs Android「示例任务 N」），非结构差异。

## 4. 待办

- ~~用修正后工具复跑 `home empty`（TASK-0003）~~ 已完成，仍 PASS，clipped 排除 0。
- ~~在 `tools/ui-ir/README.md` 写明 `clipped` 语义~~ 已完成。
- 剩余：把 `--eval` 移除 rail 从标准截图流程删掉（现在不必要）；给 tasks 补 loading/error/denied 与 360/420/light。
