# G3 锚点绑定证据 · 2026-12-08

- 范围：home(10) + tasks(8) = **18 锚点**；口径：`docs/governance/MEASUREMENT-RULES.md §3`、`design/final/contract/RULER.md §2.1`。
- 产物：`design/final/contract/anchor-binding.schema.json`、`home.bindings.json`、`tasks.bindings.json`、`tools/ui-ir/bind_anchors.py`。脚本只读仓库；未改 `app/`、`tasker-engine/`，无任何 git 写操作。

## 覆盖率

- **bound = 18/18 = 100%**（home 10/10，tasks 8/8）；exempt=0，unknown=0，invalid=0。
- **exempt 不计入 bound、unknown 不计入 bound**；分母恒为契约 `order[]` 的 18，不缩分母。本轮无 exempt、无 unknown。
- 本结果只对应 RULER 的 **structure** 因子；pixel/coverage/assets 未齐，RULER 总分仍为 `NOT MEASURED`，不得据此宣称 1:1 或 G5。

## 18 锚点分类与原因

- **home/brand** `layout`：静态 XML 水平容器 `workbench_brand_row`(57dp)，聚合图标/标题/平台/两按钮，非单一控件。
- **home/hero** `direct`：`.hero` 主标题直接对应静态 TextView `workbench_hero`。
- **home/metrics** `layout`：`workbench_metric_row` 水平容器，内含 4 张指标卡。
- **home/notification** `layout`：`workbench_notification_banner` 是 MaterialCardView 横幅容器（默认 gone）。
- **home/empty** `layout`：`workbench_empty_card` 空态卡容器(minHeight 223dp)，含两个按钮。
- **home/running** `layout`：`workbench_running_card` 执行卡容器，内含计时/进度/步骤/操作。
- **home/quick** `layout`：`workbench_quick_grid` 为 2×2 GridLayout 容器。
- **home/inbox** `layout`：`workbench_inbox_card` 收件箱 MaterialCardView 容器。
- **home/recent** `series`：`bindRecent()` 对每条 Run inflate `item_recent_run.xml` 后 addView，一锚点代表 N 行。
- **home/checks** `layout`：静态容器 `workbench_checks_container`；4 个检查行由 `bindChecks()` 运行时注入。
- **tasks/head** `dynamic`：`buildHeader()` 代码 new LinearLayout 并赋 id（tasks 无 fragment_tasks.xml）。
- **tasks/search** `dynamic`：`buildSearch()` 代码创建搜索卡/输入框/清除按钮。
- **tasks/filters** `component`：复用共享自定义 View `PlatformFilterRow`(HorizontalScrollView)。
- **tasks/meta** `dynamic`：init 中代码创建 `metaText` TextView 并赋 id。
- **tasks/list** `dynamic`：`listHost` FrameLayout 代码创建，内含 legacy ScrollView + Paging RecyclerView。
- **tasks/row** `series`：`inflateTaskRow()`/Adapter inflate `item_task_row.xml`，一锚点代表 N 任务行。
- **tasks/footer** `dynamic`：`rebuild()` 代码创建“加载更多”按钮并赋 id。
- **tasks/empty** `dynamic`：空态分支代码创建容器并赋 id。

## unknown 与 exempt 清单

- **unknown：无。** 18 个 target 均 grep 到真实生产对象；未为凑覆盖率把任何锚点硬写成 direct，也未编造 target。
- **exempt：无。** 无批准人/到期日条目；schema 与脚本已支持 exempt 三字段(reason/approver/expires)+过期校验，负向测试 A/B 验证可拦截。

## 脚本真实输出

命令：`python tools/ui-ir/bind_anchors.py --check`（逐锚点 OK 明细与 `--json` 全量见 `bindings-summary.json`，重跑命令可复现完整 stdout）。

```text
G3 anchor binding check
  target probe: on
[home] anchors=10 bound=10 exempt=0 unknown=0 invalid=0
[tasks] anchors=8 bound=8 exempt=0 unknown=0 invalid=0
------------------------------------------------------------
TOTAL anchors=18 bound=18 exempt=0 unknown=0 invalid=0
CHECK PASSED
EXIT=0
```

`--json` 汇总：`ok=true`，`totals={anchors:18,bound:18,exempt:0,unknown:0,invalid:0}`，`per_anchor` 18 条。
负向自测（仓库外临时驱动，已删）：exempt 缺字段/过期、unknown 缺 note、坏 target、顺序错位、dynamic 缺 note 均 exit 非 0；合法混合 1 exempt+1 unknown 时 bound=8、分母仍 10，证明 exempt/unknown 不进分子。
