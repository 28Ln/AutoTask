# Android 资源落地映射（AT-UI-023）

> 设计源：`design/final/android/res/`（starter，独立目录，不覆盖 app 源码）。
> 落地：`app/src/main/res/`。逐文件 `source → destination → status`。

## 1. values / night / drawable / layout / menu

| 设计源 | 目标 | 状态 |
|---|---|---|
| `values/colors_autotask.xml` | `app/src/main/res/values/colors_autotask.xml` | ✅ 复制并编译 |
| `values-night/colors_autotask.xml` | `app/src/main/res/values-night/colors_autotask.xml` | ✅ |
| `values/dimens_autotask.xml` | `app/src/main/res/values/dimens_autotask.xml` | ✅（+ `values-land/` 覆盖，AT-UI-031） |
| `values/styles_autotask.xml` | `app/src/main/res/values/styles_autotask.xml` | ✅（+ BottomNav 指示样式） |
| `values/strings_autotask.xml` | `app/src/main/res/values/strings_autotask.xml` | ✅（app 内追加状态文案） |
| `values/motion_autotask.xml` | `app/src/main/res/values/motion_autotask.xml` | ✅ |
| `color/autotask_nav_item.xml` | `app/src/main/res/color/autotask_nav_item.xml` | ✅ |
| `drawable/bg_autotask_dot.xml` | `app/src/main/res/drawable/bg_autotask_dot.xml` | ✅ |
| `drawable/bg_autotask_task_row.xml` | `app/src/main/res/drawable/bg_autotask_task_row.xml` | ✅ |
| `drawable/ic_autotask_bell.xml` | `app/src/main/res/drawable/ic_autotask_bell.xml` | ✅ |
| `drawable/ic_autotask_plus.xml` | `app/src/main/res/drawable/ic_autotask_plus.xml` | ✅ |
| `layout/activity_autotask_shell.xml` | `app/src/main/res/layout/activity_autotask_shell.xml` | ✅（+ `layout-land/` 覆盖） |
| `layout/view_autotask_livebar.xml` | `app/src/main/res/layout/view_autotask_livebar.xml` | ✅ |
| `layout/item_task_row.xml` | `app/src/main/res/layout/item_task_row.xml` | ✅（starter 参考；平台任务行为自绘，未覆盖旧布局） |
| `menu/menu_autotask_bottom.xml` | `app/src/main/res/menu/menu_autotask_bottom.xml` | ✅ |
| 平台子页布局 | `app/src/main/res/layout/activity_autotask_subpage.xml`（app 自有） | ✅ 非 starter，app 实现 |

校验：`cmp` 4 个导航图标与设计源逐字节一致（见下 §3）。

## 2. Material3 组件

平台页统一用 Material3 Views（非 Compose）：

- `MaterialCardView` — `PlatformPageKit.card()` 卡片/状态卡/任务卡。
- `MaterialButton` — `button()/outlineButton()`；任务页筛选 `chipButtons`。
- `MaterialSwitch` — `switchRow()` 开关（主题/动效/前台/保留）。
- `MaterialAlertDialogBuilder` — 模板包详情确认框（当前实现；不是 `BottomSheetDialogFragment`，与原型 sheet 不一致，见 `docs/audit/2026-12-02-prototype-1to1-audit.md`）。
- `MaterialToolbar` — 子页返回栏。

使用文件计数（`ui/platform/**`）：13 处引用四类组件（`grep -l`）。

## 3. nav icon 与 icon-map

| 菜单项 | 图标 | 设计源 = app |
|---|---|---|
| nav_home 工作台 | `ic_autotask_home` | ✅ 逐字节一致 |
| nav_tasks 任务 | `ic_autotask_tasks` | ✅ 逐字节一致 |
| nav_templates 模板 | `ic_autotask_templates` | ✅ 逐字节一致 |
| nav_tools 工具 | `ic_autotask_tools` | ✅ 逐字节一致 |

图标集：`design/final/icons/`、`design/final/android/icons/`。

## 4. 约束

- starter 目录保留为设计源，app 私有追加（子页布局、values-land）记录在本文件；不把 starter 直接当 app 源。
- 未覆盖/删除旧 5 tab 任何资源；旧壳 `res/layout/activity_main.xml` 等保持原状（回滚）。
- 资源名冲突通过新增限定目录/新名解决，未改旧名。