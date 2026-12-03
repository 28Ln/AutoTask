# G0 字阶证据：fragment_workbench.xml 无 raw sp

- 日期：2026-12-04
- 任务：`AT-1TO1-003` 字阶与 micro 语义纠偏
- 文件：`app/src/main/res/layout/fragment_workbench.xml`

## 命令

```powershell
git grep -n "textSize" -- app/src/main/res/layout/fragment_workbench.xml
git grep -nE "[0-9]+sp" -- app/src/main/res/layout/fragment_workbench.xml
```

## 输出

`textSize` 共 11 处，全部引用 token：

```text
app/src/main/res/layout/fragment_workbench.xml:43:  android:textSize="@dimen/autotask_text_h3"
app/src/main/res/layout/fragment_workbench.xml:143: android:textSize="@dimen/autotask_metric_value"
app/src/main/res/layout/fragment_workbench.xml:191: android:textSize="@dimen/autotask_metric_value"
app/src/main/res/layout/fragment_workbench.xml:239: android:textSize="@dimen/autotask_metric_value"
app/src/main/res/layout/fragment_workbench.xml:285: android:textSize="@dimen/autotask_metric_value"
app/src/main/res/layout/fragment_workbench.xml:341: android:textSize="@dimen/autotask_text_icon"
app/src/main/res/layout/fragment_workbench.xml:621: android:textSize="@dimen/autotask_text_body"
app/src/main/res/layout/fragment_workbench.xml:671: android:textSize="@dimen/autotask_text_body"
app/src/main/res/layout/fragment_workbench.xml:721: android:textSize="@dimen/autotask_text_body"
app/src/main/res/layout/fragment_workbench.xml:771: android:textSize="@dimen/autotask_text_body"
app/src/main/res/layout/fragment_workbench.xml:811: android:textSize="@dimen/autotask_text_h1"
```

字面量 `sp` 搜索：**0 处**（`git grep` 退出 1）。

## 结论

- `fragment_workbench.xml` 的 11 处 `textSize` 全部走 `@dimen/autotask_*` token。
- 0 处 `android:textSize="Nsp"` 这种 raw sp。
- token 定义在 `app/src/main/res/values/dimens_autotask.xml`（h1=24sp、h3=16sp、body=14sp、icon=20sp、metric=22sp）。
