# Android Starter（Material 3 Views）

这是 **资源 starter**，不是直接覆盖到 `app/src/main` 的补丁。复制前先读本文件。

## 1. 当前项目栈

- AppCompat + Material Components `1.10.0`
- DataBinding + ViewPager2 + Fragment
- 主题：`Theme.Material3.Light.NoActionBar` / `Theme.Material3.Dark.NoActionBar`
- 没有 Compose 依赖

因此本包只提供 **Material3 Views** 资源；不做全量 Compose 迁移。

## 2. 复制顺序

```text
android/res/values/colors_autotask.xml        → app/src/main/res/values/
android/res/values/dimens_autotask.xml        → app/src/main/res/values/
android/res/values/motion_autotask.xml        → app/src/main/res/values/
android/res/values/styles_autotask.xml        → app/src/main/res/values/
android/res/values/strings_autotask.xml       → app/src/main/res/values/（合并，不覆盖 app_name）
android/res/values-night/colors_autotask.xml  → app/src/main/res/values-night/
android/res/color/autotask_nav_item.xml       → app/src/main/res/color/
android/res/drawable/ic_autotask_*.xml        → app/src/main/res/drawable/
android/res/drawable/bg_autotask_*.xml        → app/src/main/res/drawable/
android/res/layout/activity_autotask_shell.xml→ app/src/main/res/layout/（示例，不要直接替换 activity_main）
android/res/layout/view_autotask_livebar.xml  → app/src/main/res/layout/
android/res/layout/item_task_row.xml          → app/src/main/res/layout/
android/res/menu/menu_autotask_bottom.xml     → app/src/main/res/menu/
```

## 3. 主题接线

在现有 `values/themes.xml` / `values-night/themes.xml` 里把品牌色指向 token：

```xml
<item name="colorPrimary">@color/autotask_accent</item>
<item name="colorOnPrimary">@color/autotask_accent_on</item>
<item name="colorSurface">@color/autotask_surface</item>
<item name="colorOnSurface">@color/autotask_text</item>
<item name="colorSurfaceVariant">@color/autotask_surface_2</item>
<item name="colorOutline">@color/autotask_line</item>
<item name="android:windowBackground">@color/autotask_bg</item>
```

不要直接替换整个 theme；用 `ThemeOverlay` 或在现有 theme 里逐项覆盖，避免破坏现有页面。

## 4. 壳接入

`activity_autotask_shell.xml` 是 4 tab 示例：

- `ViewPager2` + `BottomNavigationView` 4 item。
- 保留 `autotask_status_spacer`；生产用 `WindowInsets` 处理状态栏，不要硬编码 28dp。
- 子页用 `FragmentContainerView` 替换 `ViewPager2` 的可见区域，或使用 Navigation。
- 旧 `MainActivity` 的 5 tab 先加 `ui_platform_v2` 开关；开关关闭时保留旧壳。

## 5. 组件约定

- 卡片：`MaterialCardView` + `AutoTask.Card`；`cardElevation=0`。
- 按钮：`AutoTask.Button.Primary` / `.Secondary` / `.Danger`；高度 48dp。
- 开关：`MaterialSwitch`；外层触控容器 48dp。
- 底部弹层：`BottomSheetDialogFragment` + `BottomSheetBehavior`；不要自定义 Dialog 动画。
- 列表：`RecyclerView` + `ListAdapter/DiffUtil`；>200 条加 Paging3。
- 正文 ≥12sp；装饰性 mono ≥10sp；触控 ≥48dp。
- 不硬编码 hex；不复制多套字号。

## 6. 编译检查

```powershell
.\gradlew.bat :app:assembleDebug
```

如果资源名冲突：

- 统一前缀 `autotask_`；不要改现有 `colors.xml` 里的旧名字。
- `strings_autotask.xml` 只新增；若与现有 string 重名，改新名而不是覆盖。
- `item_task_row.xml` 是示例；接入时按现有 `TaskStorage` 数据字段改 id，不要直接绑定不存在的字段。

## 7. 图标

见 `../icons/README.md`。4 个 nav 图标已提供 vector；其余 44 个 HTML symbol 用 Material Symbols Rounded 或按同一 24dp/1.5 stroke 规则生成。不要从截图切图。
